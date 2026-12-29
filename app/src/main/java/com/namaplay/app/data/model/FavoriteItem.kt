package com.namaplay.app.data.model

import com.namaplay.app.utils.toLatinDigits
import kotlinx.serialization.Serializable

@Serializable
data class FavoriteItem(
    val id: Int,
    val type: String, // "movie" or "series"
    val title: String,
    // Non-identity fields default so a record written by an
    // older build (or a hand-edited backup) that lacks one —
    // or carries null for it, see coerceInputValues in
    // StorageUtils.savedJson — still decodes instead of
    // making the whole favorites.json unreadable. Identity
    // (id/type/title) stays required: a record without it
    // cannot be shown or opened and must not be invented.
    val description: String = "",
    val year: Int = 0,
    val imdb: Double = 0.0,
    val rating: Double = 0.0,
    val duration: String? = null,
    val image: String = "",
    val cover: String = "",
    val genres: List<Genre> = emptyList(),
    val country: List<Country> = emptyList(),
    val sources: List<Source> = emptyList(), // Add sources for movies
    // Persian title parsed from the description's "نام پارسی:" line
    // (see parseFaTitle); null when the API does not supply one.
    val faTitle: String? = null,
    // Epoch millis when the item was added to Favorites. 0 for favorites
    // saved before timestamps existed — they keep file order in sorts.
    val addedAt: Long = 0L,
    // Round 65 (item 5) — pin/unpin in Favourites. Epoch millis when the
    // title was pinned; 0 = not pinned. The pin lives ON the favourite
    // itself, so it persists in favorites.json, rides along in backup
    // export/import (the same JSON, plain and encrypted) and disappears
    // with the title when it is unfavourited — an orphan pin for a title
    // that is no longer a favourite cannot exist. Favorites saved before
    // pins existed (and backups written by older versions) have no such
    // field and decode as 0 = unpinned.
    val pinnedAt: Long = 0L
) {
    /** True while this favourite is pinned to the top of Favourites. */
    val isPinned: Boolean get() = pinnedAt > 0L
}

/**
 * The one stored spelling of a favourite's type. The catalogue
 * calls a series «serie» (search/country posters) while the
 * details screen saves it as «series»; without canonicalising,
 * a series bookmarked from its details page never matched its
 * poster card («serie:id» vs the stored «series:id»), so the
 * bookmark badge never showed and the poster menu offered to
 * add it again. Every favourite key, save, lookup and removal
 * goes through here.
 */
fun canonicalFavoriteType(type: String): String =
    when (type.trim().lowercase()) {
        "serie", "series" -> "series"
        else -> type.trim().lowercase()
    }

/**
 * Favorites display order: CUSTOM is the manual (drag) order = file
 * order. Round 59 (item 8) adds the two rating directions; the
 * stored names of the older values are unchanged, so a persisted
 * choice or an old backup still reads back identically.
 */
enum class FavoritesSort {
    CUSTOM, NEWEST, OLDEST, RATING_LOW, RATING_HIGH
}

/**
 * Display order for Favorites. Sorting only reorders the displayed
 * list — the stored manual order is never rewritten, so returning
 * to CUSTOM always shows the drag order exactly as it was left.
 *
 * NEWEST/OLDEST sort by the real [FavoriteItem.addedAt] moment;
 * items without a timestamp (addedAt == 0, saved before timestamps
 * existed) keep their file order after the timestamped ones — a
 * stable fallback from their existing position, never an invented
 * date. RATING_LOW/RATING_HIGH sort by [FavoriteItem.imdb], the
 * rating the cards actually display; items with no rating
 * (imdb <= 0) sort last in both directions, keeping file order.
 * Stable throughout: equal keys keep file order.
 *
 * Round 65 (item 5) — pinned titles always come first, in every
 * view («همه» and each playlist, since this runs on whatever subset
 * the screen shows) and under every sort. The active sort still
 * orders EACH group: the whole list is sorted first, then stably
 * partitioned pinned-before-unpinned, so within the pinned group
 * the order is the active sort's order (manual/file order in
 * CUSTOM — multiple pins keep their existing relative order, pin
 * time is recorded in [FavoriteItem.pinnedAt] but is not an
 * ordering key), and likewise within the unpinned group.
 */
fun sortFavorites(
    favorites: List<FavoriteItem>,
    sort: FavoritesSort
): List<FavoriteItem> {
    val sorted = when (sort) {
        FavoritesSort.CUSTOM -> favorites
        FavoritesSort.NEWEST -> favorites.sortedWith(
            compareBy<FavoriteItem> { it.addedAt == 0L }.thenByDescending { it.addedAt })
        FavoritesSort.OLDEST -> favorites.sortedWith(
            compareBy<FavoriteItem> { it.addedAt == 0L }.thenBy { it.addedAt })
        FavoritesSort.RATING_LOW -> favorites.sortedWith(
            compareBy<FavoriteItem> { it.imdb <= 0.0 }
                .thenBy { if (it.imdb <= 0.0) 0.0 else it.imdb })
        FavoritesSort.RATING_HIGH -> favorites.sortedWith(
            compareBy<FavoriteItem> { it.imdb <= 0.0 }
                .thenByDescending { if (it.imdb <= 0.0) 0.0 else it.imdb })
    }
    if (sorted.none { it.isPinned }) return sorted
    // Stable partition: pinned first, each group keeping the order
    // the active sort just produced.
    return sorted.filter { it.isPinned } + sorted.filter { !it.isPinned }
}

/**
 * Round 75 (item 2) — Favourites title search normalisation.
 * Reuses the actor filter's folding ([normalizeActorText]:
 * lowercase, diacritics stripped — Björn = Bjorn — Arabic-script
 * variants folded ي→ی / ك→ک / ة→ه, ZWNJ and punctuation to
 * spaces) and additionally folds Persian/Arabic-Indic digits to
 * Latin, so «۲۰۲۱» and "2021" in a title compare equal.
 */
fun normalizeFavoriteSearchText(text: String): String =
    normalizeActorText(text.toLatinDigits())

/**
 * Round 75 (item 2) — does [item] match a Favourites search
 * [query]? The original title and the Persian title are searched
 * together, so either spelling finds the title in either app
 * language, and a mixed query («شوالیه knight») can draw one word
 * from each. Every query word must appear (substring, so partial
 * words match while typing); word order does not matter. A blank
 * (or punctuation-only) query matches everything.
 */
fun favoriteMatchesSearch(item: FavoriteItem, query: String): Boolean {
    val words = normalizeFavoriteSearchText(query)
        .split(' ').filter { it.isNotEmpty() }
    if (words.isEmpty()) return true
    val haystack = normalizeFavoriteSearchText(
        listOfNotNull(item.title, item.faTitle).joinToString(" ")
    )
    return words.all { it in haystack }
}

/**
 * Round 75 (item 2) — the favourites matching [query], in the
 * order given. Callers pass the already-sorted list
 * ([sortFavorites] output for the selected playlist / «همه»), so
 * the active sort and pinned-first order survive filtering
 * exactly; filtering only ever removes rows, never reorders.
 * A blank query returns the list itself.
 */
fun filterFavoritesByTitle(
    favorites: List<FavoriteItem>,
    query: String
): List<FavoriteItem> {
    if (normalizeFavoriteSearchText(query).isEmpty()) return favorites
    return favorites.filter { favoriteMatchesSearch(it, query) }
}

/** Stable identity of a favourite: the same id can exist as a movie and a series. */
fun favoriteItemKey(item: FavoriteItem): String = "${item.type}:${item.id}"

/**
 * Round 63 (item 1) — a whole-file favourites write must never
 * silently drop titles, the favourites.json twin of
 * [FavoriteGroupOrder.preserveMissing].
 *
 * The drag-reorder save persists the screen's in-memory list. If
 * that list is a playlist subset at save time (the chip was switched
 * mid-drag, or the view state raced the gesture), writing it as the
 * whole file would truncate favorites.json to that subset and every
 * other playlist would come up empty/۰ on the next switch. So
 * before writing, any on-disk favourite missing from [incoming] is
 * preserved (appended in its on-disk relative order, after the
 * incoming order) — unless its key is in [allowDroppingKeys], which
 * only the explicit bulk-remove path passes. Reorder and backup
 * import therefore cannot lose a title even from a subset/stale
 * in-memory list.
 */
fun preserveMissingFavorites(
    existing: List<FavoriteItem>,
    incoming: List<FavoriteItem>,
    allowDroppingKeys: Set<String> = emptySet()
): List<FavoriteItem> {
    val incomingKeys = incoming.map { favoriteItemKey(it) }.toSet()
    val preserved = existing.filter { item ->
        favoriteItemKey(item) !in incomingKeys &&
            favoriteItemKey(item) !in allowDroppingKeys
    }
    return incoming + preserved
}

/**
 * Round 65 (item 5) — flip one favourite's pin, pure so the storage
 * write and the tests share exactly one rule. Pinning stamps
 * [FavoriteItem.pinnedAt] with [now]; unpinning clears it to 0. The
 * list order is NOT rewritten: pinned-first is a display rule
 * ([sortFavorites]), so unpinning returns the title to its existing
 * manual slot. A [key] that is not in the list (title unfavourited
 * meanwhile) changes nothing — a pin can never resurrect or attach
 * to a title that is not a favourite.
 */
fun toggleFavoritePinned(
    favorites: List<FavoriteItem>,
    key: String,
    now: Long
): List<FavoriteItem> = favorites.map { item ->
    if (favoriteItemKey(item) != key) item
    else item.copy(pinnedAt = if (item.isPinned) 0L else now)
}

/**
 * Round 65 (item 5) — re-saving a title that is already a favourite
 * (detail-screen / poster heart builds a fresh item with
 * pinnedAt = 0) must not drop its pin: the stored item keeps the
 * later pin stamp of the incoming and existing copies.
 */
fun resavedFavorite(incoming: FavoriteItem, existing: FavoriteItem?): FavoriteItem =
    incoming.copy(
        pinnedAt = maxOf(incoming.pinnedAt, existing?.pinnedAt ?: 0L),
        // Round 94 (item 2): a re-save built from an item whose
        // faTitle was lost must not erase the stored Persian title
        // (same rule as the pin above).
        faTitle = incoming.faTitle ?: existing?.faTitle
    )

/**
 * Round 65 (item 5) — the list without one favourite. Unfavouriting
 * removes the whole item, pin included, so the pin is gone with the
 * title and re-favouriting the same title later starts unpinned.
 */
fun withoutFavorite(
    favorites: List<FavoriteItem>,
    id: Int,
    type: String
): List<FavoriteItem> = favorites.filterNot {
    it.id == id &&
        canonicalFavoriteType(it.type) == canonicalFavoriteType(type)
}

/**
 * Round 65 (item 5) — one manual drag-reorder step, in DISPLAYED
 * indices (CUSTOM sort, «همه» view — the only place drag is enabled).
 *
 * The displayed list is pinned-first ([sortFavorites]), which is not
 * necessarily the stored order, so the move is applied to the
 * displayed list and that becomes the new stored order (pinned
 * titles first in the file too, each group keeping its manual
 * relative order). The target is clamped inside the dragged title's
 * own group: a pinned title can be dragged among the pinned titles
 * but never down among the unpinned, and an unpinned title can
 * never be dragged up into the pinned block — pinned-first can
 * therefore never be broken by a drag. At the group boundary the
 * card simply stays (the drag offset is consumed, like hitting the
 * end of the list).
 */
fun reorderFavoritesForDrag(
    favorites: List<FavoriteItem>,
    fromIndex: Int,
    toIndex: Int
): List<FavoriteItem> {
    val displayed = sortFavorites(favorites, FavoritesSort.CUSTOM)
    if (fromIndex !in displayed.indices) return favorites
    val pinnedCount = displayed.count { it.isPinned }
    val clampedTo = if (displayed[fromIndex].isPinned) {
        toIndex.coerceIn(0, pinnedCount - 1)
    } else {
        toIndex.coerceIn(pinnedCount, displayed.lastIndex)
    }
    if (clampedTo == fromIndex) return displayed
    return displayed.toMutableList().apply { add(clampedTo, removeAt(fromIndex)) }
}

/** Result of [mergeFavoritesForBackup]: the merged list plus how many titles were new. */
data class FavoriteBackupMerge(val favorites: List<FavoriteItem>, val added: Int)

/**
 * Round 65 (item 5) — backup-import merge for favourites, the
 * [FavoriteGroupOrder.mergeForBackup] twin. Import never deletes:
 *
 * - Titles already present keep their local data and position, and
 *   gain the imported pin when the backup has one
 *   (pinnedAt = the later of the two). A backup written before pins
 *   existed carries pinnedAt = 0 for everything, so importing it can
 *   never clear a local pin.
 * - Titles only in the backup are appended in backup order, pin
 *   included — restoring a pinned title brings its pin back with it.
 * - Duplicate keys inside the backup itself collapse to the first
 *   occurrence, keeping the latest pin stamp among the duplicates.
 */
fun mergeFavoritesForBackup(
    existing: List<FavoriteItem>,
    imported: List<FavoriteItem>
): FavoriteBackupMerge {
    val importedByKey = LinkedHashMap<String, FavoriteItem>()
    for (item in imported) {
        val key = favoriteItemKey(item)
        val previous = importedByKey[key]
        importedByKey[key] = when {
            previous == null -> item
            item.pinnedAt > previous.pinnedAt ->
                previous.copy(
                    pinnedAt = item.pinnedAt,
                    // Round 94 (item 2): never drop a Persian title
                    // one of the copies carries.
                    faTitle = previous.faTitle ?: item.faTitle
                )
            previous.faTitle == null && item.faTitle != null ->
                previous.copy(faTitle = item.faTitle)
            else -> previous
        }
    }
    val existingKeys = existing.map { favoriteItemKey(it) }.toSet()
    val mergedExisting = existing.map { item ->
        val incoming = importedByKey[favoriteItemKey(item)] ?: return@map item
        // Round 94 (item 2): a local copy saved before faTitle
        // existed gains the backup's Persian title (and vice versa
        // the local one is never cleared by an older backup).
        val withFaTitle = if (item.faTitle == null && incoming.faTitle != null)
            item.copy(faTitle = incoming.faTitle) else item
        if (incoming.pinnedAt > withFaTitle.pinnedAt) {
            withFaTitle.copy(pinnedAt = incoming.pinnedAt)
        } else withFaTitle
    }
    val fresh = importedByKey.values.filter { favoriteItemKey(it) !in existingKeys }
    return FavoriteBackupMerge(mergedExisting + fresh, fresh.size)
}

/** Favorite series can also be tracked for updates before their detail page is visited. */
fun FavoriteItem.toSeries(): Series = Series(
    id = id, type = type, title = title, description = description, year = year,
    imdb = imdb, rating = rating, duration = duration, image = image, cover = cover,
    genres = genres, country = country, faTitle = faTitle
)

/**
 * Build the FavoriteItem the detail-screen heart saves, from a catalogue
 * item — same fields the heart in SingleMovieScreen / SingleSeriesScreen
 * saves (addedAt = now, so "Newest added" sorts by the save moment).
 * Used by the poster long-press menu / heart (round 9): the grid and list
 * rows favourite without opening the details screen first.
 */
fun Movie.toFavoriteItem(): FavoriteItem = FavoriteItem(
    id = id, type = canonicalFavoriteType(type), title = title, description = description, year = year,
    imdb = imdb, rating = rating, duration = duration, image = image, cover = cover,
    genres = genres, country = country, sources = sources, faTitle = faTitle,
    addedAt = System.currentTimeMillis()
)

/** Series carry no sources in this model (same as SingleSeriesScreen). */
fun Series.toFavoriteItem(): FavoriteItem = FavoriteItem(
    id = id, type = canonicalFavoriteType(type), title = title, description = description, year = year,
    imdb = imdb, rating = rating, duration = duration, image = image, cover = cover,
    genres = genres, country = country, faTitle = faTitle,
    addedAt = System.currentTimeMillis()
)

/** Search-result poster: a movie keeps its sources, a series does not. */
fun Poster.toFavoriteItem(): FavoriteItem =
    if (isMovie()) toMovie().toFavoriteItem() else toSeries().toFavoriteItem()
