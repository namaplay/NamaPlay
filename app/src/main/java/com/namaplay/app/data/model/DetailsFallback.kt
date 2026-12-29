package com.namaplay.app.data.model

/**
 * Round 113, item 1 — Continue Watching / Last Watched (and every
 * other id-only entry: downloads "view details", followed series,
 * notification deep links) navigated to `single_movie/{id}` /
 * `single_series/{id}` without publishing the title first, while the
 * details screens only read the bounded details cache/file (newest
 * ~20 per type, pruned) plus, for series, the followed record. Once
 * that file was pruned — or the title only ever existed in playback
 * history / a restored backup — the tap landed on "movie/series not
 * found" even though the card itself carried the title, poster and
 * (for a movie) the played link.
 *
 * The general fix lives in the details screens, not at each tap
 * site: every local record that knows the id (cache/file,
 * favourite, playback history, followed series, a download's
 * catalogue identity) merged richest-first and shown immediately,
 * then — whenever the merged record is still incomplete (see
 * [Movie.isDetailsStub]) — a catalogue search by title that merges
 * the full record in (sources, description, genres) without
 * losing the local link/state, re-seeds the details cache and
 * heals the bookmark/history metadata when it finds the same id.
 * Offline, the local record stays as it is. These are the pure
 * pieces of that chain.
 */

/** Catalogue type equivalence: series arrive as "serie" or "series". */
fun detailsTypeMatches(catalogueType: String, wantedType: String): Boolean {
    fun normalise(type: String): String = when (type.trim().lowercase()) {
        "serie", "series" -> "series"
        else -> type.trim().lowercase()
    }
    return normalise(catalogueType) == normalise(wantedType)
}

/** The search hit that IS this title (same id, same kind), if any. */
fun matchDetailsPoster(
    posters: List<Poster>,
    contentId: Int,
    type: String
): Poster? = posters.firstOrNull {
    it.id == contentId && detailsTypeMatches(it.type, type)
}

/**
 * Titles worth searching for, best first: the original title, then
 * the Persian one. Blank / literal-"null" titles are skipped, and a
 * duplicate (faTitle == title) is searched once.
 */
fun detailsSearchQueries(title: String?, faTitle: String?): List<String> =
    listOfNotNull(title, faTitle)
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
        .distinctBy { it.lowercase() }

/**
 * A details page built from a playback record alone. The played
 * source is kept (when it has a real URL) so play/download still
 * work offline; everything the record never carried (description,
 * genres) stays honestly empty until the catalogue refresh
 * replaces this stub — see [isDetailsStub].
 */
fun PlaybackRecord.toMovieStub(): Movie = Movie(
    id = contentId,
    type = "movie",
    title = title,
    description = "",
    year = year,
    imdb = 0.0,
    rating = 0.0,
    duration = null,
    image = image,
    cover = image,
    genres = emptyList(),
    sources = if (url.isNotBlank()) {
        listOf(
            Source(
                id = 0,
                quality = quality,
                type = sourceType.orEmpty(),
                url = url
            )
        )
    } else {
        emptyList()
    },
    country = countries,
    faTitle = faTitle
)

/** Series twin of [toMovieStub]; episodes load by id regardless. */
fun PlaybackRecord.toSeriesStub(): Series = Series(
    id = contentId,
    type = "series",
    title = title,
    description = "",
    year = year,
    imdb = 0.0,
    rating = 0.0,
    duration = null,
    image = image,
    cover = image,
    genres = emptyList(),
    country = countries,
    faTitle = faTitle
)

/** Favourite → full movie details (the favourite carries sources). */
fun FavoriteItem.toMovieDetails(): Movie = Movie(
    id = id,
    type = type,
    title = title,
    description = description,
    year = year,
    imdb = imdb,
    rating = rating,
    duration = duration,
    image = image,
    cover = cover,
    genres = genres,
    sources = sources,
    country = country,
    faTitle = faTitle
)

/**
 * True when this record is incomplete enough that the details
 * screen should still try the catalogue refresh: the summary /
 * cast / full description all live in [Movie.description], and
 * the genre chips in [Movie.genres], so missing either one is
 * exactly the half-empty page Jason saw after a backup import
 * («After Silence» from Continue Watching: title, year/country,
 * play/download and the played mkv link, but no summary, genres,
 * cast or description). The old rule additionally required
 * year <= 0, but playback records now carry (and heal) the year
 * and countries for the Continue Watching card, so that stub
 * looked "real" and the refresh never ran. A movie with no
 * sources at all is likewise incomplete (an old-backup bookmark
 * can carry none); series episodes load by id separately.
 *
 * A catalogue record that genuinely has no description/genres
 * re-runs the bounded title search on open and keeps showing
 * what it has — honest, never faked.
 */
fun Movie.isDetailsStub(): Boolean =
    description.isBlank() || genres.isEmpty() || sources.isEmpty()

fun Series.isDetailsStub(): Boolean =
    description.isBlank() || genres.isEmpty()

/** The fuller of two descriptions (blank never wins). */
private fun fullerDescription(local: String, other: String): String =
    if (other.length > local.length) other else local

/**
 * Merge [other] (a catalogue record, or another local record of
 * the same title) into this one without losing anything either
 * side knows: the fuller description wins, non-empty
 * genres/countries win, present scalars win, and sources are
 * unioned by URL — catalogue order first, local-only links
 * (the played/downloaded file a stub carried) appended, a
 * known size filling a missing one. A different id never
 * merges: the local record is returned untouched, so a wrong
 * search hit can never overwrite a title. Playback progress,
 * bookmarks and downloads live in their own stores and are
 * not touched by this merge at all.
 */
fun Movie.mergedWithDetails(other: Movie): Movie {
    if (other.id != id) return this
    val localByUrl = sources.associateBy { it.url }
    val mergedSources = other.sources.map { source ->
        val local = localByUrl[source.url]
        if (local != null && source.size == null && local.size != null) {
            source.copy(
                size = local.size,
                sizeMax = source.sizeMax ?: local.sizeMax,
                sizeIsApproximate = local.sizeIsApproximate
            )
        } else {
            source
        }
    } + sources.filter { local ->
        other.sources.none { it.url == local.url }
    }
    return copy(
        title = other.title.ifBlank { title },
        description = fullerDescription(description, other.description),
        year = other.year.takeIf { it > 0 } ?: year,
        imdb = other.imdb.takeIf { it > 0.0 } ?: imdb,
        rating = other.rating.takeIf { it > 0.0 } ?: rating,
        duration = other.duration?.takeIf { it.isNotBlank() } ?: duration,
        image = other.image.ifBlank { image },
        cover = other.cover.ifBlank { cover },
        genres = other.genres.ifEmpty { genres },
        sources = mergedSources,
        country = other.country.ifEmpty { country },
        faTitle = other.faTitle ?: faTitle
    )
}

/** Series twin of [Movie.mergedWithDetails] (no sources here). */
fun Series.mergedWithDetails(other: Series): Series {
    if (other.id != id) return this
    return copy(
        title = other.title.ifBlank { title },
        description = fullerDescription(description, other.description),
        year = other.year.takeIf { it > 0 } ?: year,
        imdb = other.imdb.takeIf { it > 0.0 } ?: imdb,
        rating = other.rating.takeIf { it > 0.0 } ?: rating,
        duration = other.duration?.takeIf { it.isNotBlank() } ?: duration,
        image = other.image.ifBlank { image },
        cover = other.cover.ifBlank { cover },
        genres = other.genres.ifEmpty { genres },
        country = other.country.ifEmpty { country },
        faTitle = other.faTitle ?: faTitle
    )
}

/**
 * This bookmark healed with refreshed [details]: catalogue
 * fields fill/refresh, but the bookmark's own identity and
 * state — type spelling, [FavoriteItem.addedAt],
 * [FavoriteItem.pinnedAt] — are exactly as stored, so healing
 * never reorders, re-dates or unpins it. A different id (or
 * kind) heals nothing.
 */
fun FavoriteItem.healedWithDetails(details: Movie): FavoriteItem {
    if (details.id != id || !detailsTypeMatches(details.type, type)) {
        return this
    }
    val merged = toMovieDetails().mergedWithDetails(details)
    return copy(
        title = merged.title,
        description = merged.description,
        year = merged.year,
        imdb = merged.imdb,
        rating = merged.rating,
        duration = merged.duration,
        image = merged.image,
        cover = merged.cover,
        genres = merged.genres,
        country = merged.country,
        sources = merged.sources,
        faTitle = merged.faTitle ?: faTitle
    )
}

/** Series twin of [healedWithDetails]; bookmark sources stay. */
fun FavoriteItem.healedWithDetails(details: Series): FavoriteItem {
    if (details.id != id || !detailsTypeMatches(details.type, type)) {
        return this
    }
    val merged = toSeries().mergedWithDetails(details)
    return copy(
        title = merged.title,
        description = merged.description,
        year = merged.year,
        imdb = merged.imdb,
        rating = merged.rating,
        duration = merged.duration,
        image = merged.image,
        cover = merged.cover,
        genres = merged.genres,
        country = merged.country,
        faTitle = merged.faTitle ?: faTitle
    )
}

/**
 * [favorites] with the matching bookmark healed in place —
 * same order, same list when nothing matches or nothing
 * changed (callers write only on a real change, through the
 * order-preserving whole-file save, never the move-to-front
 * single save).
 */
fun healFavoriteDetails(
    favorites: List<FavoriteItem>,
    healed: FavoriteItem
): List<FavoriteItem> {
    var changed = false
    val updated = favorites.map { item ->
        if (item.id == healed.id && item.type == healed.type &&
            item != healed
        ) {
            changed = true
            healed
        } else {
            item
        }
    }
    return if (changed) updated else favorites
}

/**
 * A details stub from a download's catalogue identity alone —
 * the last local candidate, for a downloaded title that was
 * never played or bookmarked and whose details file was
 * pruned: without it the page had no title to search the
 * catalogue by and landed on "not found". The downloaded
 * link is kept as its source, like the playback stub.
 */
fun downloadMovieStub(
    contentId: Int,
    title: String,
    faTitle: String?,
    image: String,
    url: String,
    quality: String,
    sourceType: String?
): Movie = Movie(
    id = contentId,
    type = "movie",
    title = title,
    image = image,
    cover = image,
    sources = if (url.isNotBlank()) {
        listOf(
            Source(
                id = 0,
                quality = quality,
                type = sourceType.orEmpty(),
                url = url
            )
        )
    } else {
        emptyList()
    },
    faTitle = faTitle
)

/** Series twin of [downloadMovieStub]; episodes load by id. */
fun downloadSeriesStub(
    contentId: Int,
    title: String,
    faTitle: String?,
    image: String
): Series = Series(
    id = contentId,
    type = "series",
    title = title,
    image = image,
    cover = image,
    faTitle = faTitle
)
