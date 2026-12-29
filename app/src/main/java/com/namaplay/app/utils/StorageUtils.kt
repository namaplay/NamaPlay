package com.namaplay.app.utils

import android.content.Context
import android.util.Log
import com.namaplay.app.data.model.FavoriteChannel
import com.namaplay.app.data.model.FavoriteGroup
import com.namaplay.app.data.model.FavoriteGroupOrder
import com.namaplay.app.data.model.FavoriteItem
import com.namaplay.app.data.model.FavoritesSort
import com.namaplay.app.data.model.preserveMissingFavorites
import com.namaplay.app.data.model.toggleFavoritePinned as togglePinnedInList
import com.namaplay.app.data.model.resavedFavorite
import com.namaplay.app.data.model.canonicalFavoriteType
import com.namaplay.app.data.model.withoutFavorite
import com.namaplay.app.data.model.Country
import com.namaplay.app.data.model.Movie
import com.namaplay.app.data.model.PlaybackKey
import com.namaplay.app.data.model.PlaybackMetadataHint
import com.namaplay.app.data.model.PlaybackRecord
import com.namaplay.app.data.model.Series
import com.namaplay.app.data.model.SeriesLinkSelection
import com.namaplay.app.data.model.toSeries
import com.namaplay.app.data.model.SubtitleSettings
import com.namaplay.app.data.model.VideoPlayerSettings
import com.namaplay.app.data.model.FontSettings
import com.namaplay.app.data.model.FontType
import com.namaplay.app.data.model.WatchedEpisode
import com.namaplay.app.data.repository.withResolvedFaTitle
import com.namaplay.app.notifications.FollowedSeriesStore
import com.namaplay.app.downloads.DownloadsSort
import com.namaplay.app.downloads.downloadsSortFromStored
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.Date
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

object StorageUtils {
    private const val TAG = "StorageUtils"
    // Older saved media and player preferences may contain fields retired by newer builds.
    // coerceInputValues: a legacy/hand-edited null for a
    // field that now has a default decodes as that default
    // instead of failing the whole store file (one null
    // description used to make every bookmark unreadable).
    internal val savedJson = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    /**
     * Read caps for stored files. Every store read used to
     * be an unbounded readText(): a corrupt, foreign or
     * runaway file (truncated restore, a video renamed
     * .json, a store that grew without bound in an old
     * build) was loaded whole into memory on the startup/
     * composition path, where an OutOfMemoryError is not
     * caught by the loaders' Exception guards and crashes
     * the app on every launch until data is cleared. Real
     * stores are far below these caps (history is capped
     * at 200 records on write; a details file is one title;
     * settings files are a few hundred bytes), and the
     * backup import already refuses files over 64 MB.
     */
    internal const val MAX_STORE_FILE_BYTES = 64L * 1024 * 1024
    internal const val MAX_DETAILS_FILE_BYTES = 16L * 1024 * 1024
    internal const val MAX_SETTINGS_FILE_BYTES = 4L * 1024 * 1024

    /** [file]'s text, or null when missing/oversized/unreadable. */
    internal fun readFileTextBounded(file: File, maxBytes: Long): String? =
        try {
            if (!file.isFile || file.length() > maxBytes) null
            else file.readText()
        } catch (_: Exception) {
            null
        }

    /**
     * Atomic file replace: write a temp file in the same directory, then
     * rename over the target. A crash / process kill mid-write can no
     * longer truncate favorites, groups, channels, settings or watched
     * episodes into unreadable JSON (which the loaders then treated as
     * "empty"). Falls back to a direct write only if the rename fails.
     */
    internal fun atomicWrite(file: File, text: String) {
        val dir = file.parentFile
        dir?.mkdirs()
        val temp = File.createTempFile(file.name + ".", ".tmp", dir)
        try {
            // Round 110: fsync before the rename, so a power loss
            // right after the rename cannot leave the new name
            // pointing at unwritten (zero/truncated) content.
            java.io.FileOutputStream(temp).use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
                out.flush()
                out.fd.sync()
            }
            if (!temp.renameTo(file)) {
                // Some filesystems refuse to rename over an existing file.
                file.delete()
                if (!temp.renameTo(file)) {
                    file.writeText(text)
                }
            }
        } finally {
            if (temp.exists()) temp.delete()
        }
    }
    
    /**
     * Round 65 (item 4) — in-memory favourites cache. Every
     * favourites read used to re-read and re-decode the whole
     * favorites.json (each item embeds its description and
     * sources, so the file grows to hundreds of KB): the details
     * screen's heart check inside the enter transition, one
     * decode per Continue Watching card, one per screen that
     * shows poster menus, plus two extra full decodes inside
     * every save (the unreadable check + the read-modify-write
     * load). The list now loads once per process; every writer
     * below updates the cache with exactly what it wrote, so
     * reads always see the latest state. Writes stay
     * synchronous (durability unchanged) — only the redundant
     * re-reads are gone. Callers get a copy, so nobody can
     * mutate the cached list.
     */
    /**
     * Round 110 — decode a JSON-array store file with the
     * favourites level of corruption protection, adapted so the
     * store does not brick: a strict decode first; on failure
     * the corrupt bytes are quarantined to `<name>.corrupt`
     * (never silently destroyed) and every record that still
     * parses is salvaged. Callers cache the salvaged list, so
     * the next read-modify-write builds on the survivors instead
     * of persisting an empty transient over the real data (the
     * pre-round-110 history/watched behaviour). A missing file
     * is a genuine first run: empty, nothing quarantined.
     */
    internal inline fun <reified T> decodeStoreFileSalvaging(
        file: File
    ): List<T> {
        if (!file.exists()) return emptyList()
        // Oversized = corrupt/foreign, never read whole
        // (see MAX_STORE_FILE_BYTES). Not quarantined: copying
        // a runaway file would double the damage. The empty
        // result is the salvage outcome for a file no record
        // could be trusted from.
        val text = readFileTextBounded(file, MAX_STORE_FILE_BYTES)
            ?: return emptyList()
        if (text.isBlank()) return emptyList()
        return try {
            savedJson.decodeFromString<List<T>>(text)
        } catch (e: Exception) {
            runCatching {
                Log.e(
                    TAG,
                    "${file.name} is corrupt; quarantining and salvaging",
                    e
                )
            }
            JsonSalvage.quarantineCorrupt(file, text)
            JsonSalvage.salvageJsonObjects(text).mapNotNull { obj ->
                runCatching { savedJson.decodeFromString<T>(obj) }
                    .getOrNull()
            }
        }
    }

    @Volatile
    private var favoritesCache: List<FavoriteItem>? = null

    /** Cached [favoritesFileUnreadable] verdict; null = not checked yet. */
    @Volatile
    private var favoritesUnreadable: Boolean? = null

    /**
     * Round 60 (item 4): true when favorites.json exists but cannot be
     * decoded. The loaders report that as "empty", and a following
     * read-modify-write would then persist the empty transient over
     * the real data. Writers refuse instead, leaving the bytes on
     * disk for recovery; only the explicit delete-all
     * ([clearAllFavorites]) may remove an unreadable file.
     * Round 65: the verdict is cached — the file only changes
     * through this object, and every write through it is
     * readable by construction.
     */
    @Synchronized
    private fun favoritesFileUnreadable(context: Context): Boolean {
        favoritesUnreadable?.let { return it }
        val file = File(context.filesDir, "favorites.json")
        if (!file.exists()) {
            favoritesUnreadable = false
            return false
        }
        val unreadable = try {
            // Oversized counts as unreadable (writers keep
            // refusing, bytes preserved) without reading it.
            val text = readFileTextBounded(file, MAX_STORE_FILE_BYTES)
                ?: return true.also { favoritesUnreadable = it }
            if (text.isBlank()) true
            else {
                savedJson.decodeFromString<List<FavoriteItem>>(text)
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "favorites.json exists but is unreadable", e)
            // Round 110: quarantine a copy of the corrupt bytes
            // (the file itself stays untouched and writers keep
            // refusing, as before — this only preserves a second
            // copy for recovery).
            runCatching {
                readFileTextBounded(file, MAX_STORE_FILE_BYTES)?.let {
                    JsonSalvage.quarantineCorrupt(file, it)
                }
            }
            true
        }
        favoritesUnreadable = unreadable
        return unreadable
    }

    /**
     * Round 65 (item 4): warm the in-memory store caches on a
     * background thread at app start, so the first screen's
     * composition (poster hearts, Continue Watching, Last
     * Watched) never pays the first favorites/history decode on
     * the main thread. Safe to call repeatedly: cached loads
     * return immediately.
     */
    fun prewarmCaches(context: Context) {
        val appContext = context.applicationContext
        detailsCacheWriter.execute {
            loadAllFavorites(appContext)
            loadPlaybackHistory(appContext)
            loadAllWatchedEpisodes(appContext)
            loadAllFavoriteGroups(appContext)
        }
    }

    // Favorites functions - using a single JSON file for all favorites
    @Synchronized
    fun saveFavorite(context: Context, favorite: FavoriteItem) {
        if (favoritesFileUnreadable(context)) {
            Log.e(TAG, "Refusing to overwrite unreadable favorites.json")
            return
        }
        try {
            val favorites = loadAllFavorites(context).toMutableList()
            // One stored spelling («series», never the catalogue's
            // «serie»), so a poster save and a details save of the
            // same series are the same favourite, not two.
            val canonicalType = canonicalFavoriteType(favorite.type)

            // Round 65 (item 5): re-saving a title that is already a
            // favourite (detail-screen / poster heart) must not drop
            // its pin — the incoming item is built fresh from the
            // catalogue and carries pinnedAt = 0.
            val existing = favorites.firstOrNull {
                it.id == favorite.id &&
                    canonicalFavoriteType(it.type) == canonicalType
            }

            // Remove existing favorite with same id and type if it exists
            favorites.removeAll {
                it.id == favorite.id &&
                    canonicalFavoriteType(it.type) == canonicalType
            }

            // Real favourited-at moment (round 59, item 8): every
            // caller already stamps addedAt, but a 0 must never be
            // stored going forward — 0 means "saved before
            // timestamps existed" and sorts after timestamped items.
            val resolvedFavorite = favorite
                .copy(type = canonicalType)
                .withResolvedFaTitle()
            val stamped = resavedFavorite(
                if (resolvedFavorite.addedAt == 0L)
                    resolvedFavorite.copy(addedAt = System.currentTimeMillis())
                else resolvedFavorite,
                existing
            )

            // Add the new favorite at the beginning of the list (newest first)
            favorites.add(0, stamped)
            
            // Save all favorites to a single file
            val jsonString = savedJson.encodeToString(favorites)
            val file = File(context.filesDir, "favorites.json")
            atomicWrite(file, jsonString)
            favoritesCache = favorites.toList()
            Log.d(TAG, "Favorite saved: ${favorite.title}")
        } catch (e: Exception) {
            Log.e(TAG, "Error saving favorite", e)
        }
    }
    
    @Synchronized
    fun removeFavorite(context: Context, id: Int, type: String) {
        if (favoritesFileUnreadable(context)) {
            Log.e(TAG, "Refusing to overwrite unreadable favorites.json")
            return
        }
        try {
            // Remove the favorite with matching id and type. The pin
            // lives on the item (round 65, item 5), so unfavouriting
            // removes the pin with the title.
            val favorites = withoutFavorite(loadAllFavorites(context), id, type)

            // Save updated favorites list
            val jsonString = savedJson.encodeToString(favorites)
            val file = File(context.filesDir, "favorites.json")
            atomicWrite(file, jsonString)
            favoritesCache = favorites.toList()
            // Round 74 (item 1): unfavouriting also ends the
            // title's playlist membership, here in the one place
            // every removal passes through. The Favourites/TV
            // single remove and (via saveAllFavorites) bulk remove
            // used to leave the id in favorite_groups.json, so the
            // chip kept counting a title that no longer exists;
            // callers that also call removeFavoriteFromAllGroups
            // now simply find nothing left to remove.
            pruneFavoriteMembersFromGroups(
                context,
                setOf("${canonicalFavoriteType(type)}:$id", "$type:$id")
            )
            Log.d(TAG, "Favorite removed: $id ($type)")
        } catch (e: Exception) {
            Log.e(TAG, "Error removing favorite", e)
        }
    }

    /**
     * Rewrites the whole favorites file in the given order (drag
     * reorder, bulk remove, backup import). Round 63 (item 1): the
     * write is guarded by preserveMissingFavorites — on-disk titles
     * missing from [favorites] survive, so a playlist-subset or
     * stale in-memory list can never truncate the file and empty
     * the other playlists. Only explicit bulk remove passes
     * [allowDroppingKeys] (the "type:id" keys being removed).
     */
    @Synchronized
    fun saveAllFavorites(
        context: Context,
        favorites: List<FavoriteItem>,
        allowDroppingKeys: Set<String> = emptySet()
    ) {
        if (favoritesFileUnreadable(context)) {
            Log.e(TAG, "Refusing to overwrite unreadable favorites.json")
            return
        }
        try {
            val safe = preserveMissingFavorites(
                loadAllFavorites(context),
                // Round 94 (item 2): imported/reordered favourites
                // heal their Persian title from the description.
                favorites.map { it.withResolvedFaTitle() },
                allowDroppingKeys
            )
            val file = File(context.filesDir, "favorites.json")
            atomicWrite(file, savedJson.encodeToString(safe))
            favoritesCache = safe.toList()
            // Round 74 (item 1): an explicit bulk remove also ends
            // the removed titles' playlist membership, so chip
            // counts reset with the list. Only the keys the caller
            // explicitly allowed dropping are pruned — a reorder,
            // a backup import or any subset/stale write passes no
            // keys and can never shrink a playlist through here.
            pruneFavoriteMembersFromGroups(context, allowDroppingKeys)
        } catch (e: Exception) {
            Log.e(TAG, "Error saving favorites list", e)
        }
    }

    /**
     * Round 65 (item 5) — pin/unpin one favourite from its card ⋮
     * menu. Read-modify-write of the FULL file (the screen may be
     * showing a playlist subset), persisted through
     * [saveAllFavorites] so the round-60/63 guards apply unchanged:
     * an unreadable favorites.json is never overwritten and no title
     * can be dropped by this write. A title that is no longer a
     * favourite is a no-op (see toggleFavoritePinned).
     */
    @Synchronized
    fun toggleFavoritePinned(context: Context, id: Int, type: String) {
        val updated = togglePinnedInList(
            loadAllFavorites(context), "$type:$id", System.currentTimeMillis()
        )
        saveAllFavorites(context, updated)
    }

    // Favorites sort choice (manual / newest / oldest / rating), persisted.
    // One global choice for the whole Favourites section (round 59,
    // item 8): it applies to «همه» and every playlist alike, so
    // switching playlists never silently changes the ordering rule.
    // Sorting only reorders the display (see sortFavorites); the
    // stored manual order is never rewritten by a sort choice.
    private const val FAVORITES_SORT_PREFS = "favorites_sort"
    private const val FAVORITES_SORT_KEY = "favorites_sort"

    fun getFavoritesSort(context: Context): FavoritesSort = try {
        val name = context.getSharedPreferences(FAVORITES_SORT_PREFS, Context.MODE_PRIVATE)
            .getString(FAVORITES_SORT_KEY, null)
        runCatching { FavoritesSort.valueOf(name ?: "") }.getOrDefault(FavoritesSort.CUSTOM)
    } catch (e: Exception) {
        Log.e(TAG, "Error loading favorites sort", e)
        FavoritesSort.CUSTOM
    }

    fun setFavoritesSort(context: Context, sort: FavoritesSort) {
        try {
            context.getSharedPreferences(FAVORITES_SORT_PREFS, Context.MODE_PRIVATE).edit()
                .putString(FAVORITES_SORT_KEY, sort.name).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error saving favorites sort", e)
        }
    }

    // Downloads sort choice (date / size / name / status),
    // persisted like the Favourites sort (round 100 addition).
    // Sorting only reorders the display (see sortDownloads); the
    // engine's newest-first record order is never rewritten.
    private const val DOWNLOADS_SORT_PREFS = "downloads_sort"
    private const val DOWNLOADS_SORT_KEY = "downloads_sort"

    fun getDownloadsSort(context: Context): DownloadsSort = try {
        downloadsSortFromStored(
            context.getSharedPreferences(DOWNLOADS_SORT_PREFS, Context.MODE_PRIVATE)
                .getString(DOWNLOADS_SORT_KEY, null)
        )
    } catch (e: Exception) {
        Log.e(TAG, "Error loading downloads sort", e)
        DownloadsSort.DATE_NEWEST
    }

    fun setDownloadsSort(context: Context, sort: DownloadsSort) {
        try {
            context.getSharedPreferences(DOWNLOADS_SORT_PREFS, Context.MODE_PRIVATE).edit()
                .putString(DOWNLOADS_SORT_KEY, sort.name).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error saving downloads sort", e)
        }
    }

    // Poster view mode (grid / list), one choice per GridSection
    // (round 59, item 1): Favourites remembers its own, Explore
    // (Movies, Series, Search, Country, Genre results) shares one.
    // The pre-round-59 shared key is only read as the migration
    // seed for a section that has not stored its own mode yet, so
    // upgrading keeps both sections exactly as the user left them.
    private const val VIEW_MODE_PREFS = "view_mode"
    private const val VIEW_MODE_KEY = "view_mode"

    private fun viewModeKey(section: GridSection): String = when (section) {
        GridSection.FAVORITES -> "view_mode_favorites"
        GridSection.EXPLORE -> "view_mode_explore"
    }

    fun getViewMode(context: Context, section: GridSection): ViewMode = try {
        val prefs = context.getSharedPreferences(VIEW_MODE_PREFS, Context.MODE_PRIVATE)
        resolveSectionViewMode(
            sectionStored = prefs.getString(viewModeKey(section), null),
            legacyStored = prefs.getString(VIEW_MODE_KEY, null)
        )
    } catch (e: Exception) {
        Log.e(TAG, "Error loading view mode", e)
        ViewMode.GRID
    }

    /** Explore mode — the value the legacy shared key used to hold. */
    fun getViewMode(context: Context): ViewMode = getViewMode(context, GridSection.EXPLORE)

    fun setViewMode(context: Context, section: GridSection, mode: ViewMode) {
        try {
            context.getSharedPreferences(VIEW_MODE_PREFS, Context.MODE_PRIVATE).edit()
                .putString(viewModeKey(section), mode.storedValue()).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error saving view mode", e)
        }
    }

    /** Explore mode — kept for callers that predate the split. */
    fun setViewMode(context: Context, mode: ViewMode) =
        setViewMode(context, GridSection.EXPLORE, mode)
    
    @Synchronized
    fun clearAllFavorites(context: Context) {
        try {
            val file = File(context.filesDir, "favorites.json")
            if (file.exists()) {
                file.delete()
            }
            favoritesCache = emptyList()
            favoritesUnreadable = false
            // Round 74 (item 1): delete-all also empties every
            // playlist's membership (the playlists themselves stay,
            // «همه» pinned first), so the chips reset to ۰ with the
            // empty list instead of still counting «فیلم ۲» /
            // «سریال ۲». The write goes through the guarded path:
            // if favorite_groups.json is unreadable it is refused
            // and the playlists survive on disk untouched — the
            // live-derived chip counts still read ۰ because no
            // favourite exists any more.
            val groups = loadAllFavoriteGroups(context)
            val cleared = FavoriteGroupOrder.withClearedMembers(groups)
            if (cleared != groups) {
                writeFavoriteGroups(
                    context, cleared,
                    allowShrinkingIds = groups.map { it.id }.toSet()
                )
            }
            Log.d(TAG, "All favorites cleared")
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing all favorites", e)
        }
    }
    
    fun isFavorite(context: Context, id: Int, type: String): Boolean {
        return try {
            val favorites = loadAllFavorites(context)
            favorites.any {
                it.id == id &&
                    canonicalFavoriteType(it.type) ==
                    canonicalFavoriteType(type)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error checking if favorite exists", e)
            false
        }
    }
    
    @Synchronized
    fun loadAllFavorites(context: Context): List<FavoriteItem> {
        // Round 65 (item 4): memory after the first load (see
        // favoritesCache). A copy, so callers cannot mutate the
        // cached list.
        favoritesCache?.let { return it.toList() }
        return try {
            val file = File(context.filesDir, "favorites.json")
            val loaded = if (file.exists()) {
                val jsonString = readFileTextBounded(
                    file, MAX_STORE_FILE_BYTES
                ) ?: run {
                    favoritesUnreadable = true
                    return emptyList()
                }
                if (jsonString.isBlank()) {
                    // Round 60: a blank file is "unreadable", not
                    // "empty" — report empty for display but never
                    // cache it as the real state, and writers keep
                    // refusing via favoritesFileUnreadable.
                    favoritesUnreadable = true
                    return emptyList()
                }
                savedJson.decodeFromString<List<FavoriteItem>>(jsonString)
                    // Round 94 (item 2): favourites saved before
                    // faTitle existed (or through a path that
                    // dropped it) re-derive the Persian title from
                    // the description they already carry, so the
                    // Persian-titles option shows Persian on every
                    // card/dialog instead of leaking English.
                    .map { it.withResolvedFaTitle() }
                    // A duplicated identity (old double-save,
                    // hand-edited file) must not reach the
                    // lazy lists, whose item keys are exactly
                    // this identity — Compose throws on a
                    // duplicate key and Bookmarks crashes on
                    // open. First occurrence wins: the file
                    // is newest-first.
                    .distinctBy { "${it.type}:${it.id}" }
            } else {
                emptyList()
            }
            favoritesCache = loaded
            favoritesUnreadable = false
            loaded.toList()
        } catch (e: Exception) {
            Log.e(TAG, "Error loading all favorites", e)
            favoritesUnreadable = true
            // Display salvage (history/downloads rule): one
            // corrupt record must not blank every bookmark.
            // Writers still refuse via favoritesFileUnreadable,
            // so the corrupt bytes are preserved untouched;
            // only the complete records are shown/exported.
            val salvaged = runCatching {
                val text = readFileTextBounded(
                    File(context.filesDir, "favorites.json"),
                    MAX_STORE_FILE_BYTES
                ) ?: return@runCatching emptyList()
                JsonSalvage.salvageJsonObjects(text)
                    .mapNotNull { obj ->
                        runCatching {
                            savedJson.decodeFromString<FavoriteItem>(obj)
                        }.getOrNull()
                    }
                    .map { it.withResolvedFaTitle() }
                    .distinctBy { "${it.type}:${it.id}" }
            }.getOrDefault(emptyList())
            if (salvaged.isNotEmpty()) favoritesCache = salvaged
            salvaged
        }
    }
    
    // Function to save favorite to movie or series database when navigating to it
    fun saveFavoriteToDatabase(context: Context, favorite: FavoriteItem) {
        try {
            when (favorite.type) {
                "movie" -> {
                    // Convert FavoriteItem to Movie
                    val movie = Movie(
                        id = favorite.id,
                        type = favorite.type,
                        title = favorite.title,
                        description = favorite.description,
                        year = favorite.year,
                        imdb = favorite.imdb,
                        rating = favorite.rating,
                        duration = favorite.duration,
                        image = favorite.image,
                        cover = favorite.cover,
                        genres = favorite.genres,
                        sources = favorite.sources, // Include sources from favorites
                        country = favorite.country,
                        // Round 94 (item 2): this conversion dropped
                        // faTitle, so a movie opened from Favourites
                        // showed its English title in the details
                        // header, dialogs and player even with
                        // Persian titles ON (and re-favouriting it
                        // saved the loss back).
                        faTitle = favorite.faTitle
                    )
                    saveMovieToFile(context, movie)
                }
                "series" -> saveSeriesToFile(context, favorite.toSeries())
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error saving favorite to database", e)
        }
    }
    
    // Round 60, item 5 — details hand-off without main-thread IO.
    // Every card tap used to JSON-encode + atomically write the
    // movie/series file synchronously on the main thread BEFORE
    // navigating, then the details screen read + decoded that same
    // file synchronously inside its enter transition: two main-
    // thread stalls bracketing the animation, plus a loading box
    // that popped into full content mid-slide — the card-tap jank
    // Jason reported. Now save* publishes the object to this
    // in-memory cache immediately and writes the file on a single
    // background thread (serialised, same atomic write + prune);
    // load* answers from memory when present, so the details screen
    // has its content on the first frame. The file remains the
    // durable copy (Back after process death, notification deep
    // links), and a load that misses memory still reads it.
    private val movieCache = ConcurrentHashMap<Int, Movie>()
    private val seriesCache = ConcurrentHashMap<Int, Series>()
    private val detailsCacheWriter = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "namaplay-details-cache").apply { isDaemon = true }
    }

    private fun <T> trimDetailsCache(cache: ConcurrentHashMap<Int, T>) {
        // Bounded like the on-disk cache; eviction order does not
        // matter because the file is still there to re-read.
        while (cache.size > MAX_CACHED_DETAIL_FILES) {
            val eldest = cache.keys.firstOrNull() ?: break
            cache.remove(eldest)
        }
    }

    // Round 26 (bug 2): saving used to delete EVERY cached movie
    // file first (clearAllMovies), so opening a Similar title deleted
    // the item the user came from — pressing Back then reloaded it
    // from file, found nothing and showed "movie not found". Now
    // only this item's own file is written; a bounded prune below
    // keeps the cache from growing forever instead of wiping it.
    fun saveMovieToFile(context: Context, movieIn: Movie) {
        // Round 94 (item 2): heal a lost faTitle from the
        // description before it reaches the details cache/file.
        val movie = movieIn.withResolvedFaTitle()
        // Round 60, item 5: publish to memory first (the details
        // screen reads it on its first frame), write the durable
        // file off the main thread. See the cache note above.
        // Round 65 (item 4): also prewarm the description parse
        // off the main thread, so the details first frame does
        // not pay for it inside the enter transition.
        com.namaplay.app.components.prewarmDescriptionParse(movie.description)
        movieCache[movie.id] = movie
        trimDetailsCache(movieCache)
        val appContext = context.applicationContext
        detailsCacheWriter.execute {
            try {
                val jsonString = savedJson.encodeToString(movie)
                val fileName = "movie_${movie.id}.json"
                val file = File(appContext.filesDir, fileName)
                atomicWrite(file, jsonString)
                pruneCachedMovies(appContext)
                Log.d(TAG, "Movie saved to file: $fileName")
            } catch (e: Exception) {
                Log.e(TAG, "Error saving movie to file", e)
            }
        }
    }

    /** Round 60, item 5: memory-only lookup for the details
     * screen's first frame — never touches disk, so it is safe to
     * call during composition. Null means "load from file (off the
     * main thread) or not cached". */
    fun peekCachedMovie(movieId: Int): Movie? = movieCache[movieId]

    fun loadMovieFromFile(context: Context, movieId: Int): Movie? {
        movieCache[movieId]?.let { return it }
        return try {
            val fileName = "movie_$movieId.json"
            val file = File(context.filesDir, fileName)
            if (file.exists()) {
                val jsonString = readFileTextBounded(
                    file, MAX_DETAILS_FILE_BYTES
                ) ?: return null
                savedJson.decodeFromString<Movie>(jsonString)
                    .withResolvedFaTitle().also {
                    // Round 110: prewarm like saveMovieToFile —
                    // a cold-start / evicted-cache open parsed
                    // the description on the main thread in
                    // the details screen's first composition.
                    com.namaplay.app.components
                        .prewarmDescriptionParse(it.description)
                    movieCache[movieId] = it
                    trimDetailsCache(movieCache)
                }
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading movie from file", e)
            null
        }
    }
    
    /**
     * Delete all movie files from storage.
     * Round 26: no longer called by saveMovieToFile (see bug 2
     * above) — kept for an explicit cache clear if one is ever added.
     */
    fun clearAllMovies(context: Context) {
        movieCache.clear()
        try {
            val filesDir = context.filesDir
            val movieFiles = filesDir.listFiles { file ->
                file.name.startsWith("movie_") && file.name.endsWith(".json")
            }
            
            movieFiles?.forEach { file ->
                file.delete()
                Log.d(TAG, "Deleted movie file: ${file.name}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing all movies", e)
        }
    }
    
    // Series functions
    // Round 26 (bug 2): same as saveMovieToFile — saving used to
    // delete EVERY cached series file first (clearAllSeries), so
    // opening a Similar title deleted the item the user came from
    // and Back showed "series not found". Only this item's own file
    // is written now; the bounded prune keeps the cache in check.
    fun saveSeriesToFile(context: Context, seriesIn: Series) {
        // Round 94 (item 2): see saveMovieToFile.
        val series = seriesIn.withResolvedFaTitle()
        // Round 60, item 5: same in-memory hand-off as movies.
        // Round 65 (item 4): description-parse prewarm, as movies.
        com.namaplay.app.components.prewarmDescriptionParse(series.description)
        seriesCache[series.id] = series
        trimDetailsCache(seriesCache)
        val appContext = context.applicationContext
        detailsCacheWriter.execute {
            try {
                val jsonString = savedJson.encodeToString(series)
                val fileName = "series_${series.id}.json"
                val file = File(appContext.filesDir, fileName)
                atomicWrite(file, jsonString)
                pruneCachedSeries(appContext)
                Log.d(TAG, "Series saved to file: $fileName")
            } catch (e: Exception) {
                Log.e(TAG, "Error saving series to file", e)
            }
        }
    }

    /** Round 60, item 5: see [peekCachedMovie]. */
    fun peekCachedSeries(seriesId: Int): Series? = seriesCache[seriesId]

    fun loadSeriesFromFile(context: Context, seriesId: Int): Series? {
        seriesCache[seriesId]?.let { return it }
        return try {
            val fileName = "series_$seriesId.json"
            val file = File(context.filesDir, fileName)
            if (file.exists()) {
                val jsonString = readFileTextBounded(
                    file, MAX_DETAILS_FILE_BYTES
                ) ?: return null
                savedJson.decodeFromString<Series>(jsonString)
                    .withResolvedFaTitle().also {
                    com.namaplay.app.components
                        .prewarmDescriptionParse(it.description)
                    seriesCache[seriesId] = it
                    trimDetailsCache(seriesCache)
                }
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading series from file", e)
            null
        }
    }
    
    /**
     * Delete all series files from storage.
     * Round 26: no longer called by saveSeriesToFile (see bug 2
     * above) — kept for an explicit cache clear if one is ever added.
     */
    fun clearAllSeries(context: Context) {
        seriesCache.clear()
        try {
            val filesDir = context.filesDir
            val seriesFiles = filesDir.listFiles { file ->
                file.name.startsWith("series_") && file.name.endsWith(".json")
            }
            
            seriesFiles?.forEach { file ->
                file.delete()
                Log.d(TAG, "Deleted series file: ${file.name}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing all series", e)
        }
    }
    
    // Bounded cache for the per-item detail files (round 26, bug 2):
    // keep the newest ~20 of each type (by lastModified) so the back
    // stack — e.g. Similar title B opened from A, then Back to A —
    // always finds its file, while the files dir cannot grow without
    // bound. Runs AFTER the new file is written, so the just-saved
    // item (newest lastModified) is never pruned.
    private const val MAX_CACHED_DETAIL_FILES = 20

    private fun pruneCachedMovies(context: Context) {
        try {
            val files = context.filesDir.listFiles { file ->
                file.name.startsWith("movie_") && file.name.endsWith(".json")
            }?.sortedByDescending { it.lastModified() }.orEmpty()
            files.drop(MAX_CACHED_DETAIL_FILES).forEach { it.delete() }
        } catch (e: Exception) {
            Log.e(TAG, "Error pruning cached movie files", e)
        }
    }

    private fun pruneCachedSeries(context: Context) {
        try {
            val files = context.filesDir.listFiles { file ->
                file.name.startsWith("series_") && file.name.endsWith(".json")
            }?.sortedByDescending { it.lastModified() }.orEmpty()
            files.drop(MAX_CACHED_DETAIL_FILES).forEach { it.delete() }
        } catch (e: Exception) {
            Log.e(TAG, "Error pruning cached series files", e)
        }
    }

    // Group functions. Playlist order is the list order in
    // favorite_groups.json (round 46): the default group («همه») is pinned
    // first and every write goes through FavoriteGroupOrder.normalize, so
    // a user-arranged order survives renames, member changes and restarts.
    /**
     * Round 60 (item 4): the on-disk playlists, or null when
     * favorite_groups.json exists but cannot be decoded. Null is NOT
     * "no playlists" — treating it as empty and writing back is how
     * playlists vanished. A missing file is a genuine first run and
     * yields just the default group.
     */
    @Synchronized
    private fun readFavoriteGroupsFile(context: Context): List<FavoriteGroup>? {
        val file = File(context.filesDir, "favorite_groups.json")
        if (!file.exists()) return listOf(FavoriteGroupOrder.newDefaultGroup())
        return try {
            val text = readFileTextBounded(file, MAX_STORE_FILE_BYTES)
                ?: return null
            if (text.isBlank()) null
            else FavoriteGroupOrder.normalize(
                savedJson.decodeFromString<List<FavoriteGroup>>(text)
            )
        } catch (e: Exception) {
            Log.e(TAG, "favorite_groups.json exists but is unreadable", e)
            // Round 110: quarantine copy, as favorites.json.
            runCatching {
                readFileTextBounded(file, MAX_STORE_FILE_BYTES)?.let {
                    JsonSalvage.quarantineCorrupt(file, it)
                }
            }
            null
        }
    }

    /**
     * The single write path for playlists. Refuses to overwrite an
     * unreadable file, and preserves any on-disk playlist missing
     * from [groups] (see FavoriteGroupOrder.preserveMissing) so an
     * empty/transient read can never be persisted back over real
     * playlists. Only explicit deletion passes [allowDroppingIds];
     * only explicit remove-from-playlist passes [allowShrinkingIds]
     * (round 63: membership is otherwise unioned with disk, so a
     * stale copy cannot wipe a playlist's count to ۰).
     */
    @Synchronized
    private fun writeFavoriteGroups(
        context: Context,
        groups: List<FavoriteGroup>,
        allowDroppingIds: Set<String> = emptySet(),
        allowShrinkingIds: Set<String> = emptySet()
    ) {
        val existing = readFavoriteGroupsFile(context)
        if (existing == null) {
            Log.e(TAG, "Refusing to overwrite unreadable favorite_groups.json")
            return
        }
        val safe = FavoriteGroupOrder.preserveMissing(
            existing, groups, allowDroppingIds, allowShrinkingIds
        )
        val jsonString = savedJson.encodeToString(safe)
        val file = File(context.filesDir, "favorite_groups.json")
        atomicWrite(file, jsonString)
    }

    @Synchronized
    fun saveFavoriteGroup(context: Context, group: FavoriteGroup) {
        try {
            // Replace in place (rename/member update keeps its position);
            // a new playlist appends at the end.
            writeFavoriteGroups(
                context,
                FavoriteGroupOrder.upsert(loadAllFavoriteGroups(context), group)
            )
            Log.d(TAG, "Favorite group saved: ${group.name}")
        } catch (e: Exception) {
            Log.e(TAG, "Error saving favorite group", e)
        }
    }

    /** Persist a whole playlist list (drag reorder, backup import merge). */
    @Synchronized
    fun saveAllFavoriteGroups(context: Context, groups: List<FavoriteGroup>) {
        try {
            writeFavoriteGroups(context, groups)
            Log.d(TAG, "Favorite groups saved: ${groups.size}")
        } catch (e: Exception) {
            Log.e(TAG, "Error saving favorite groups", e)
        }
    }

    @Synchronized
    fun removeFavoriteGroup(context: Context, groupId: String) {
        try {
            // Remove the group with matching id (but don't allow removing default group)
            val groups = loadAllFavoriteGroups(context)
                .filterNot { it.id == groupId && !it.isDefault }
            // The one write allowed to drop a playlist: this delete.
            writeFavoriteGroups(context, groups, allowDroppingIds = setOf(groupId))
            Log.d(TAG, "Favorite group removed: $groupId")
        } catch (e: Exception) {
            Log.e(TAG, "Error removing favorite group", e)
        }
    }

    @Synchronized
    fun loadAllFavoriteGroups(context: Context): List<FavoriteGroup> {
        // Normalize on load too (inside readFavoriteGroupsFile): a file
        // written before round 46 may hold the default group anywhere.
        // An unreadable file displays as just «همه» but is never
        // overwritten (writeFavoriteGroups refuses), so the playlists
        // are not lost. The result always holds at least the default
        // group — a count of 0 is impossible from here.
        return readFavoriteGroupsFile(context)
            ?: listOf(FavoriteGroupOrder.newDefaultGroup())
    }
    
    fun getDefaultGroup(context: Context): FavoriteGroup {
        val groups = loadAllFavoriteGroups(context)
        return groups.find { it.isDefault } ?: FavoriteGroupOrder.newDefaultGroup()
    }
    
    @Synchronized
    fun addFavoriteToGroup(context: Context, groupId: String, favoriteId: Int, type: String) {
        try {
            val groups = loadAllFavoriteGroups(context).toMutableList()
            val group = groups.find { it.id == groupId }
            
            if (group != null) {
                // Add to the specified group (allowing multiple groups)
                if (type == "movie") {
                    group.addMovie(favoriteId)
                } else if (type == "series") {
                    group.addSeries(favoriteId)
                }
                
                // Save updated groups (order preserved)
                writeFavoriteGroups(context, groups)
                Log.d(TAG, "Favorite added to group: $groupId")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error adding favorite to group", e)
        }
    }
    
    @Synchronized
    fun removeFavoriteFromGroup(context: Context, groupId: String, favoriteId: Int, type: String) {
        try {
            val groups = loadAllFavoriteGroups(context).toMutableList()
            val group = groups.find { it.id == groupId }
            
            if (group != null) {
                if (type == "movie") {
                    group.removeMovie(favoriteId)
                } else if (type == "series") {
                    group.removeSeries(favoriteId)
                }
                
                // Save updated groups (order preserved). This is the
                // one write allowed to shrink a playlist's membership
                // (round 63): every other write unions member ids
                // with disk so a stale copy cannot zero a playlist.
                writeFavoriteGroups(
                    context, groups, allowShrinkingIds = setOf(groupId)
                )
                Log.d(TAG, "Favorite removed from group: $groupId")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error removing favorite from group", e)
        }
    }
    
    /**
     * Round 65 (item 4) — drop a title from EVERY playlist in one
     * read-modify-write. Unfavouriting (details heart, poster
     * menu) used to loop [removeFavoriteFromGroup] over all
     * groups: N full file reads + decodes + encodes + atomic
     * writes, synchronously on the tap. Same end state, one
     * write; every group is in allowShrinkingIds because this
     * removal is exactly the shrink round 63 guards.
     */
    /**
     * Round 74 (item 1) — end the playlist membership of titles
     * the user explicitly deleted ([removedKeys], "type:id"), in
     * one guarded read-modify-write. This is the ONLY membership
     * shrink besides the chooser/move dialogs: it is fed explicit
     * delete keys, never "ids missing from a loaded list", so a
     * failed decode (favorites or groups) or a subset write can
     * never wipe a playlist or its members through here — the
     * write itself still refuses an unreadable groups file and
     * preserves every on-disk playlist (preserveMissing), with
     * all ids in allowShrinkingIds because this explicit removal
     * is exactly the shrink round 63 guards. No-op (and no write)
     * when no playlist held any of the titles.
     */
    @Synchronized
    private fun pruneFavoriteMembersFromGroups(
        context: Context,
        removedKeys: Set<String>
    ) {
        if (removedKeys.isEmpty()) return
        val groups = loadAllFavoriteGroups(context)
        val pruned = FavoriteGroupOrder.withoutMembers(groups, removedKeys)
        if (pruned == groups) return
        writeFavoriteGroups(
            context, pruned,
            allowShrinkingIds = groups.map { it.id }.toSet()
        )
    }

    @Synchronized
    fun removeFavoriteFromAllGroups(context: Context, favoriteId: Int, type: String) {
        try {
            // Round 74 (item 1): same prune removeFavorite now
            // performs itself; kept for the callers that pair the
            // two, where it finds nothing left and writes nothing.
            pruneFavoriteMembersFromGroups(context, setOf("$type:$favoriteId"))
            Log.d(TAG, "Favorite removed from all groups: $favoriteId ($type)")
        } catch (e: Exception) {
            Log.e(TAG, "Error removing favorite from all groups", e)
        }
    }

    /**
     * Round 65 (item 4) — apply playlist-chooser membership in
     * one read-modify-write: playlists in [selectedGroupIds]
     * gain the title, every other playlist loses it. The
     * chooser's Save used to run a full groups-file decode per
     * playlist plus a full encode + atomic write per changed
     * playlist, synchronously on the tap. The default group is
     * never touched (it is the all-favourites view).
     */
    @Synchronized
    fun setFavoriteGroupMemberships(
        context: Context,
        favoriteId: Int,
        type: String,
        selectedGroupIds: Set<String>
    ) {
        try {
            val groups = loadAllFavoriteGroups(context)
            groups.forEach { group ->
                if (group.isDefault) return@forEach
                if (group.id in selectedGroupIds) {
                    if (type == "movie") group.addMovie(favoriteId)
                    else if (type == "series") group.addSeries(favoriteId)
                } else {
                    if (type == "movie") group.removeMovie(favoriteId)
                    else if (type == "series") group.removeSeries(favoriteId)
                }
            }
            writeFavoriteGroups(
                context, groups,
                allowShrinkingIds = groups.map { it.id }.toSet()
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error setting favorite group memberships", e)
        }
    }

    // New function to get all groups for a specific favorite
    fun getGroupsForFavorite(context: Context, favoriteId: Int, type: String): List<FavoriteGroup> {
        return try {
            val groups = loadAllFavoriteGroups(context)
            groups.filter { group ->
                if (type == "movie") {
                    group.containsMovie(favoriteId)
                } else if (type == "series") {
                    group.containsSeries(favoriteId)
                } else {
                    false
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting groups for favorite", e)
            emptyList()
        }
    }
    
    // New function to check if a favorite is in a specific group
    fun isFavoriteInGroup(context: Context, groupId: String, favoriteId: Int, type: String): Boolean {
        return try {
            val groups = loadAllFavoriteGroups(context)
            val group = groups.find { it.id == groupId }
            if (group != null) {
                if (type == "movie") {
                    group.containsMovie(favoriteId)
                } else if (type == "series") {
                    group.containsSeries(favoriteId)
                } else {
                    false
                }
            } else {
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error checking if favorite is in group", e)
            false
        }
    }
    
    fun getFavoritesInGroup(context: Context, groupId: String): List<FavoriteItem> {
        return try {
            val allFavorites = loadAllFavorites(context)
            val groups = loadAllFavoriteGroups(context)
            val group = groups.find { it.id == groupId }
            
            if (group != null) {
                val movieFavorites = allFavorites.filter { favorite ->
                    favorite.type == "movie" && group.movieIds.contains(favorite.id)
                }
                
                val seriesFavorites = allFavorites.filter { favorite ->
                    favorite.type == "series" && group.seriesIds.contains(favorite.id)
                }
                
                // Combine and sort by insertion order (newest first)
                (movieFavorites + seriesFavorites).sortedByDescending { favorite ->
                    // We don't have timestamps, so we'll just return them as is
                    favorite.id
                }
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting favorites in group", e)
            emptyList()
        }
    }
    
    // Subtitle settings functions
    @Synchronized
    fun saveSubtitleSettings(context: Context, settings: SubtitleSettings) {
        try {
            // Round 76: never persist an out-of-range outline thickness
            // (e.g. from a hand-edited backup import).
            val jsonString = savedJson.encodeToString(settings.withClampedOutlineThickness())
            val file = File(context.filesDir, "subtitle_settings.json")
            atomicWrite(file, jsonString)
            Log.d(TAG, "Subtitle settings saved to file")
        } catch (e: Exception) {
            Log.e(TAG, "Error saving subtitle settings to file", e)
        }
    }
    
    @Synchronized
    fun loadSubtitleSettings(context: Context): SubtitleSettings {
        return try {
            val file = File(context.filesDir, "subtitle_settings.json")
            if (file.exists()) {
                val jsonString = readFileTextBounded(
                    file, MAX_SETTINGS_FILE_BYTES
                ) ?: throw IllegalStateException("oversized settings file")
                savedJson.decodeFromString<SubtitleSettings>(jsonString)
                    .withClampedOutlineThickness()
            } else {
                SubtitleSettings.getDefaultSettings(context)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading subtitle settings from file", e)
            SubtitleSettings.getDefaultSettings(context)
        }
    }
    
    // Video player settings functions
    @Synchronized
    fun saveVideoPlayerSettings(context: Context, settings: VideoPlayerSettings) {
        try {
            val jsonString = savedJson.encodeToString(settings.sanitized())
            val file = File(context.filesDir, "video_player_settings.json")
            atomicWrite(file, jsonString)
            Log.d(TAG, "Video player settings saved to file")
        } catch (e: Exception) {
            Log.e(TAG, "Error saving video player settings to file", e)
        }
    }
    
    @Synchronized
    fun loadVideoPlayerSettings(context: Context): VideoPlayerSettings {
        return try {
            val file = File(context.filesDir, "video_player_settings.json")
            if (file.exists()) {
                val jsonString = readFileTextBounded(
                    file, MAX_SETTINGS_FILE_BYTES
                ) ?: throw IllegalStateException("oversized settings file")
                savedJson.decodeFromString<VideoPlayerSettings>(jsonString).sanitized()
            } else {
                VideoPlayerSettings.DEFAULT
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading video player settings from file", e)
            VideoPlayerSettings.DEFAULT
        }
    }
    
    // Font settings functions
    @Synchronized
    fun saveFontSettings(context: Context, settings: FontSettings) {
        try {
            val jsonString = savedJson.encodeToString(settings)
            val file = File(context.filesDir, "font_settings.json")
            atomicWrite(file, jsonString)
            Log.d(TAG, "Font settings saved to file")
        } catch (e: Exception) {
            Log.e(TAG, "Error saving font settings to file", e)
        }
    }
    
    @Synchronized
    fun loadFontSettings(context: Context): FontSettings {
        return try {
            val file = File(context.filesDir, "font_settings.json")
            if (file.exists()) readFontSettingsFile(file) else FontSettings.DEFAULT
        } catch (e: Exception) {
            Log.e(TAG, "Error loading font settings from file", e)
            FontSettings.DEFAULT
        }
    }

    /** Normalize retired Persian selections on disk, retaining the English choice and future keys. */
    internal fun readFontSettingsFile(file: File): FontSettings {
        val jsonString = readFileTextBounded(file, MAX_SETTINGS_FILE_BYTES)
            ?: throw IllegalStateException("oversized font settings file")
        val settings = savedJson.decodeFromString<FontSettings>(jsonString)
        if (settings.fontType == FontType.DEFAULT) {
            val saved = savedJson.parseToJsonElement(jsonString).jsonObject
            val name = saved["fontType"]?.jsonPrimitive?.contentOrNull
            if (name != null && !name.equals(FontType.DEFAULT.name, ignoreCase = true)) {
                atomicWrite(file, savedJson.encodeToString(
                    JsonObject(saved + ("fontType" to JsonPrimitive(FontType.DEFAULT.name)))
                ))
            }
        }
        return settings
    }

    // --- App font size (UI text scale; independent of font family and subtitles) ---
    // Stored as the enum name so an unknown value degrades to DEFAULT on load.
    private const val APP_FONT_SIZE_PREFS = "app_font_size"
    private const val APP_FONT_SIZE_KEY = "app_font_size"

    fun getAppFontSize(context: Context): AppFontSize = try {
        val name = context.getSharedPreferences(APP_FONT_SIZE_PREFS, Context.MODE_PRIVATE)
            .getString(APP_FONT_SIZE_KEY, null)
        AppFontSize.fromStoredValue(name)
    } catch (e: Exception) {
        Log.e(TAG, "Error loading app font size", e)
        AppFontSize.DEFAULT
    }

    fun setAppFontSize(context: Context, size: AppFontSize) {
        try {
            context.getSharedPreferences(APP_FONT_SIZE_PREFS, Context.MODE_PRIVATE).edit()
                .putString(APP_FONT_SIZE_KEY, size.name).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error saving app font size", e)
        }
    }
    
    // ---------------------------------------------------------------
    // Live TV favorite channels
    // ---------------------------------------------------------------
    private const val FAVORITE_CHANNELS_FILE = "favorite_channels.json"

    @Synchronized
    fun loadFavoriteChannels(context: Context): List<FavoriteChannel> {
        return try {
            // Round 110: quarantine + salvage on corruption, as
            // watch history — a corrupt file used to read as
            // empty and the next star toggle overwrote every
            // favourite channel with just the new one.
            // Duplicate channel keys crash the Live TV lazy
            // lists (key = id|url); first occurrence wins.
            decodeStoreFileSalvaging<FavoriteChannel>(
                File(context.filesDir, FAVORITE_CHANNELS_FILE)
            ).distinctBy { it.key }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading favorite channels", e)
            emptyList()
        }
    }

    @Synchronized
    private fun writeFavoriteChannels(context: Context, channels: List<FavoriteChannel>) {
        try {
            val jsonString = savedJson.encodeToString(channels)
            atomicWrite(File(context.filesDir, FAVORITE_CHANNELS_FILE), jsonString)
        } catch (e: Exception) {
            Log.e(TAG, "Error saving favorite channels", e)
        }
    }

    /** Round 81 (item 9) — bulk restore for backup import: one write, order kept. */
    @Synchronized
    fun saveAllFavoriteChannels(context: Context, channels: List<FavoriteChannel>) {
        writeFavoriteChannels(context, channels)
    }

    fun isFavoriteChannel(context: Context, key: String): Boolean {
        return loadFavoriteChannels(context).any { it.key == key }
    }

    @Synchronized
    fun addFavoriteChannel(context: Context, channel: FavoriteChannel) {
        val channels = loadFavoriteChannels(context).toMutableList()
        channels.removeAll { it.key == channel.key }
        // Newest first
        channels.add(0, channel)
        writeFavoriteChannels(context, channels)
        Log.d(TAG, "Favorite channel added: ${channel.name}")
    }

    @Synchronized
    fun removeFavoriteChannel(context: Context, key: String) {
        val channels = loadFavoriteChannels(context).toMutableList()
        channels.removeAll { it.key == key }
        writeFavoriteChannels(context, channels)
        Log.d(TAG, "Favorite channel removed: $key")
    }

    /**
     * Toggles the favorite state of a channel.
     * @return true if the channel is now a favorite, false if it was removed.
     */
    @Synchronized
    fun toggleFavoriteChannel(context: Context, channel: FavoriteChannel): Boolean {
        return if (isFavoriteChannel(context, channel.key)) {
            removeFavoriteChannel(context, channel.key)
            false
        } else {
            addFavoriteChannel(context, channel)
            true
        }
    }

    @Synchronized
    fun clearFavoriteChannels(context: Context) {
        try {
            val file = File(context.filesDir, FAVORITE_CHANNELS_FILE)
            if (file.exists()) file.delete()
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing favorite channels", e)
        }
    }

    // ---------------------------------------------------------------
    // Search history
    // ---------------------------------------------------------------
    // Stored as one JSON string (not a string set) so most-recent-first order survives.
    private const val SEARCH_HISTORY_PREFS = "search_history"
    private const val SEARCH_HISTORY_ENABLED_KEY = "search_history_enabled"
    private const val SEARCH_HISTORY_QUERIES_KEY = "search_history_queries"
    private const val SEARCH_HISTORY_MAX = 20

    /** Same cap, exposed so backup import can count what survives it. */
    const val SEARCH_HISTORY_CAP = SEARCH_HISTORY_MAX

    fun isSearchHistoryEnabled(context: Context): Boolean = try {
        context.getSharedPreferences(SEARCH_HISTORY_PREFS, Context.MODE_PRIVATE)
            .getBoolean(SEARCH_HISTORY_ENABLED_KEY, true)
    } catch (e: Exception) {
        Log.e(TAG, "Error checking search history setting", e)
        true
    }

    fun setSearchHistoryEnabled(context: Context, enabled: Boolean) {
        try {
            context.getSharedPreferences(SEARCH_HISTORY_PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(SEARCH_HISTORY_ENABLED_KEY, enabled).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error saving search history setting", e)
        }
    }

    // --- Instant search («جستجوی هم‌زمان») --------------------------------
    // Default ON: the main Search screen has always searched while
    // typing (debounced), so an absent key preserves that behaviour
    // exactly. Off = submit only (Enter / search button / recent
    // chip); typing then never hits the network. Same prefs file as
    // search history, so data wipe already covers it.
    private const val INSTANT_SEARCH_ENABLED_KEY = "instant_search_enabled"

    /** The default when nothing is saved: search while typing. */
    const val INSTANT_SEARCH_DEFAULT = true

    fun isInstantSearchEnabled(context: Context): Boolean = try {
        context.getSharedPreferences(SEARCH_HISTORY_PREFS, Context.MODE_PRIVATE)
            .getBoolean(INSTANT_SEARCH_ENABLED_KEY, INSTANT_SEARCH_DEFAULT)
    } catch (e: Exception) {
        Log.e(TAG, "Error checking instant search setting", e)
        INSTANT_SEARCH_DEFAULT
    }

    fun setInstantSearchEnabled(context: Context, enabled: Boolean) {
        try {
            context.getSharedPreferences(SEARCH_HISTORY_PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(INSTANT_SEARCH_ENABLED_KEY, enabled).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error saving instant search setting", e)
        }
    }

    // --- Title language: Persian by default on a Persian device --------
    // Persian titles come from the API data itself (the "نام پارسی:" line in
    // each item's description, see parseFaTitle) — never translated locally.
    // When Persian is on and an item has no Persian title, its English title
    // is shown instead (see TitleLanguage.displayTitle).
    private const val TITLE_LANGUAGE_PREFS = "title_language"
    private const val PERSIAN_TITLES_KEY = "persian_titles_enabled"

    // Round 65 (item 4): cached after first read — this is
    // checked during composition for every poster card title.
    // Only setPersianTitlesEnabled changes it (same process).
    @Volatile
    private var persianTitlesCache: Boolean? = null

    fun isPersianTitlesEnabled(context: Context): Boolean {
        persianTitlesCache?.let { return it }
        val enabled = try {
            val prefs = context.getSharedPreferences(
                TITLE_LANGUAGE_PREFS, Context.MODE_PRIVATE
            )
            if (prefs.contains(PERSIAN_TITLES_KEY)) {
                prefs.getBoolean(PERSIAN_TITLES_KEY, false)
            } else {
                LanguageUtils.deviceLanguage() == LanguageUtils.LANGUAGE_FARSI
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error checking Persian titles setting", e)
            false
        }
        persianTitlesCache = enabled
        return enabled
    }

    fun setPersianTitlesEnabled(context: Context, enabled: Boolean) {
        persianTitlesCache = enabled
        try {
            context.getSharedPreferences(TITLE_LANGUAGE_PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(PERSIAN_TITLES_KEY, enabled).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error saving Persian titles setting", e)
        }
    }

    // --- Bottom bar: hide while scrolling down (round 51, item 5) ----------
    // Phone only (TV has the sidebar, no pill) and default OFF: the pill
    // behaves exactly as before until the user opts in. The live value is
    // published through BottomBarAutoHide so MainActivity reacts at once.
    private const val BOTTOM_BAR_PREFS = "bottom_bar"
    private const val HIDE_BOTTOM_BAR_ON_SCROLL_KEY = "hide_bottom_bar_on_scroll_enabled"

    fun isHideBottomBarOnScrollEnabled(context: Context): Boolean = try {
        context.getSharedPreferences(BOTTOM_BAR_PREFS, Context.MODE_PRIVATE)
            .getBoolean(HIDE_BOTTOM_BAR_ON_SCROLL_KEY, false)
    } catch (e: Exception) {
        Log.e(TAG, "Error checking hide-bottom-bar setting", e)
        false
    }

    fun setHideBottomBarOnScrollEnabled(context: Context, enabled: Boolean) {
        try {
            context.getSharedPreferences(BOTTOM_BAR_PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(HIDE_BOTTOM_BAR_ON_SCROLL_KEY, enabled).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error saving hide-bottom-bar setting", e)
        }
    }

    private const val HIDE_HEADER_ON_SCROLL_KEY = "hide_header_on_scroll_enabled"
    fun isHideHeaderOnScrollEnabled(context: Context): Boolean = try {
        context.getSharedPreferences(BOTTOM_BAR_PREFS, Context.MODE_PRIVATE)
            .getBoolean(HIDE_HEADER_ON_SCROLL_KEY, false)
    } catch (e: Exception) { false }
    fun setHideHeaderOnScrollEnabled(context: Context, enabled: Boolean) {
        try { context.getSharedPreferences(BOTTOM_BAR_PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(HIDE_HEADER_ON_SCROLL_KEY, enabled).apply() } catch (_: Exception) { /* Failed write keeps the previous value. */ }
    }

    // --- App security: App lock + Hide in recents ---------------------------
    // Both default OFF. App lock is opt-in and only engages when the phone
    // itself has a usable lock (see AppLock.canAuthenticate); Hide in recents
    // is FLAG_SECURE on the activity windows (see AppLock.applyHideInRecents).
    private const val SECURITY_PREFS = "app_security"
    private const val APP_LOCK_ENABLED_KEY = "app_lock_enabled"
    private const val HIDE_IN_RECENTS_KEY = "hide_in_recents_enabled"

    fun isAppLockEnabled(context: Context): Boolean = try {
        context.getSharedPreferences(SECURITY_PREFS, Context.MODE_PRIVATE)
            .getBoolean(APP_LOCK_ENABLED_KEY, false)
    } catch (e: Exception) {
        Log.e(TAG, "Error checking app lock setting", e)
        false
    }

    fun setAppLockEnabled(context: Context, enabled: Boolean) {
        try {
            context.getSharedPreferences(SECURITY_PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(APP_LOCK_ENABLED_KEY, enabled).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error saving app lock setting", e)
        }
    }

    fun isHideInRecentsEnabled(context: Context): Boolean = try {
        context.getSharedPreferences(SECURITY_PREFS, Context.MODE_PRIVATE)
            .getBoolean(HIDE_IN_RECENTS_KEY, false)
    } catch (e: Exception) {
        Log.e(TAG, "Error checking hide-in-recents setting", e)
        false
    }

    fun setHideInRecentsEnabled(context: Context, enabled: Boolean) {
        try {
            context.getSharedPreferences(SECURITY_PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(HIDE_IN_RECENTS_KEY, enabled).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error saving hide-in-recents setting", e)
        }
    }

    // Round 84, item 3: the Backup card's expanded state is no
    // longer persisted (round 83 stored it here). Like every other
    // in-page collapsible it is in-memory only, closed on entry to
    // Settings, and resets when Settings is left; a stale
    // "backup_card" preference from round 83 is simply ignored.

    /**
     * Stored queries as the UI may safely key a lazy list by
     * them: trimmed, non-blank, de-duplicated (the search
     * chips use the query itself as the item key, so a
     * duplicated stored query crashed Search on open) and
     * capped at the same maximum the writer enforces — a
     * legacy store written before the cap, or a hand-edited
     * one, must not hand composition an unbounded list.
     * Pure, so the rule is unit-tested without a Context.
     */
    internal fun sanitizeSearchHistory(queries: List<String>): List<String> =
        queries.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .take(SEARCH_HISTORY_MAX)

    fun getSearchHistory(context: Context): List<String> = try {
        val json = context.getSharedPreferences(SEARCH_HISTORY_PREFS, Context.MODE_PRIVATE)
            .all[SEARCH_HISTORY_QUERIES_KEY] as? String
            ?: return emptyList()
        sanitizeSearchHistory(
            savedJson.decodeFromString<List<String>>(json)
        )
    } catch (e: Exception) {
        Log.e(TAG, "Error loading search history", e)
        emptyList()
    }

    @Synchronized
    fun addSearchHistory(context: Context, query: String) {
        if (!isSearchHistoryEnabled(context)) return
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        try {
            val updated = (listOf(trimmed) +
                getSearchHistory(context).filterNot { it.equals(trimmed, ignoreCase = true) })
                .take(SEARCH_HISTORY_MAX)
            context.getSharedPreferences(SEARCH_HISTORY_PREFS, Context.MODE_PRIVATE).edit()
                .putString(SEARCH_HISTORY_QUERIES_KEY, savedJson.encodeToString(updated)).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error saving search history", e)
        }
    }

    fun clearSearchHistory(context: Context) {
        try {
            context.getSharedPreferences(SEARCH_HISTORY_PREFS, Context.MODE_PRIVATE).edit()
                .remove(SEARCH_HISTORY_QUERIES_KEY).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing search history", e)
        }
    }

    /**
     * Round 37 — bulk restore for backup import (see BackupUtils). Writes
     * the list as-is (most-recent-first), trimming blanks, dropping
     * case-insensitive duplicates and enforcing the same 20-item cap as
     * [addSearchHistory].
     */
    @Synchronized
    fun saveSearchHistory(context: Context, queries: List<String>) {
        try {
            val cleaned = queries.map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
                .take(SEARCH_HISTORY_MAX)
            context.getSharedPreferences(SEARCH_HISTORY_PREFS, Context.MODE_PRIVATE).edit()
                .putString(SEARCH_HISTORY_QUERIES_KEY, savedJson.encodeToString(cleaned)).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error saving search history", e)
        }
    }

    @Synchronized
    fun removeSearchHistory(context: Context, query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        try {
            val updated = getSearchHistory(context)
                .filterNot { it.equals(trimmed, ignoreCase = true) }
            context.getSharedPreferences(SEARCH_HISTORY_PREFS, Context.MODE_PRIVATE).edit()
                .putString(SEARCH_HISTORY_QUERIES_KEY, savedJson.encodeToString(updated)).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error removing search history entry", e)
        }
    }

    // Welcome screen state functions
    fun saveWelcomeCompleted(context: Context) {
        try {
            val file = File(context.filesDir, "welcome_completed.flag")
            atomicWrite(file, "completed")
            Log.d(TAG, "Welcome screen marked as completed")
        } catch (e: Exception) {
            Log.e(TAG, "Error saving welcome completed state", e)
        }
    }
    
    fun isWelcomeCompleted(context: Context): Boolean {
        return try {
            val file = File(context.filesDir, "welcome_completed.flag")
            file.exists()
        } catch (e: Exception) {
            Log.e(TAG, "Error checking welcome completed state", e)
            false
        }
    }
    
    // Persist the series link selector independently from the one-item detail cache.
    private const val SERIES_LINK_PREFS = "series_link_selections"

    fun loadSeriesLinkSelection(context: Context, seriesId: Int): SeriesLinkSelection = try {
        val json = context.getSharedPreferences(SERIES_LINK_PREFS, Context.MODE_PRIVATE)
            .getString(seriesId.toString(), null)
        if (json == null) SeriesLinkSelection() else savedJson.decodeFromString<SeriesLinkSelection>(json)
    } catch (e: Exception) {
        Log.e(TAG, "Error loading series link selection", e)
        SeriesLinkSelection()
    }

    fun saveSeriesLinkSelection(context: Context, seriesId: Int, selection: SeriesLinkSelection) {
        try {
            context.getSharedPreferences(SERIES_LINK_PREFS, Context.MODE_PRIVATE).edit()
                .putString(seriesId.toString(), savedJson.encodeToString(selection)).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error saving series link selection", e)
        }
    }

    /**
     * Every stored series link selection, keyed by series id (round 55,
     * backup export). Entries whose key is not a series id or whose JSON
     * no longer decodes are skipped, never fatal — same tolerance as
     * [loadSeriesLinkSelection].
     */
    fun loadAllSeriesLinkSelections(context: Context): Map<Int, SeriesLinkSelection> = try {
        context.getSharedPreferences(SERIES_LINK_PREFS, Context.MODE_PRIVATE)
            .all.entries.mapNotNull { (key, value) ->
                val seriesId = key.toIntOrNull() ?: return@mapNotNull null
                val json = value as? String ?: return@mapNotNull null
                runCatching { savedJson.decodeFromString<SeriesLinkSelection>(json) }
                    .getOrNull()?.let { seriesId to it }
            }.toMap()
    } catch (e: Exception) {
        Log.e(TAG, "Error loading series link selections", e)
        emptyMap()
    }

    // Playback history is independent of favorites. It is NOT fully
    // independent of the legacy "episode started" marks (watched
    // episodes, below): playing an episode writes both stores, so
    // removing an episode from Continue Watching / Last Watched must
    // clear its started mark too — otherwise the episode sheet falls
    // back to the mark and shows «شروع‌شده» for an entry the user just
    // removed (round 55, item 3).
    private const val PLAYBACK_HISTORY_FILE = "playback_history.json"

    // Round 65 (item 4): in-memory history cache, same pattern
    // as favoritesCache — Last Watched / Continue Watching read
    // this on composition and on every ON_RESUME, and every
    // periodic progress save re-read + re-decoded it first.
    // writePlaybackHistory (the single write path) and
    // clearPlaybackHistory keep the cache exact; writes stay
    // synchronous (the panic-close path relies on the position
    // being on disk before the process exits).
    @Volatile
    private var playbackHistoryCache: List<PlaybackRecord>? = null

    @Synchronized
    fun loadPlaybackHistory(context: Context): List<PlaybackRecord> {
        val raw = playbackHistoryCache ?: try {
            val file = File(context.filesDir, PLAYBACK_HISTORY_FILE)
            // Round 110: corrupt history quarantines + salvages
            // (decodeStoreFileSalvaging) and the salvaged list
            // is cached, so the next progress save can no longer
            // overwrite the whole history with one record.
            val loaded = decodeStoreFileSalvaging<PlaybackRecord>(file)
                .sortedByDescending { it.updatedAt }
                // One record per playback key, newest first:
                // a duplicated key crashes the delete-choice
                // lazy list (keyed by PlaybackKey) and would
                // resurrect after removal. The writer already
                // maintains this; a legacy/corrupt file may not.
                .distinctBy { it.key }
            playbackHistoryCache = loaded
            loaded
        } catch (e: Exception) {
            Log.e(TAG, "Error loading playback history", e)
            emptyList()
        }
        // History records carry no description, so a record
        // saved before faTitle/year/countries were captured at
        // launch can only heal from somewhere else the title is
        // known: a sibling record, its bookmark, a followed
        // series, or the details cache. That was the missing
        // Continue Watching year: the card rendered year only
        // from the record, old records decode year = 0, and the
        // only healing path was replaying the title. Applied
        // on every read (a bookmark may be added after the
        // history first loaded); the next history write — or
        // an explicit catalogue backfill — persists the healed
        // records. Positions and timestamps are never touched.
        if (raw.none { it.needsMetadataBackfill() }) return raw.toList()
        // Healing is best-effort decoration on the read path
        // (composition, prewarm, progress saves): a failure
        // in a hint source must return the history as stored,
        // never throw into the caller.
        return try {
            backfillPlaybackMetadata(
                raw, localPlaybackMetadataHints(context, raw)
            )
        } catch (e: Exception) {
            Log.e(TAG, "Playback metadata backfill failed", e)
            raw.toList()
        }
    }

    private fun PlaybackRecord.needsMetadataBackfill(): Boolean =
        faTitle == null || year <= 0 || countries.isEmpty()

    /**
     * Every locally known metadata hint for the titles in
     * [records] that still miss a field: bookmarks first, then
     * followed series, then the details cache (in-memory, then
     * its file — read at most once per title per process, see
     * [detailsCacheHint]). No network here; the catalogue
     * lookup for titles known nowhere locally lives in the
     * Continue Watching section and persists through
     * [applyPlaybackMetadataHints].
     */
    private fun localPlaybackMetadataHints(
        context: Context,
        records: List<PlaybackRecord>
    ): List<PlaybackMetadataHint> {
        val hints = mutableListOf<PlaybackMetadataHint>()
        for (favorite in loadAllFavorites(context)) {
            // Favourite types are "movie"/"series"; a series
            // favourite may be stored as "serie" from search.
            hints += PlaybackMetadataHint(
                type = if (favorite.type == "movie") "movie" else "series",
                contentId = favorite.id,
                faTitle = favorite.faTitle,
                year = favorite.year,
                countries = favorite.country
            )
        }
        val missingSeries = records
            .filter { it.type == "series" && it.needsMetadataBackfill() }
            .map { it.contentId }.toSet()
        if (missingSeries.isNotEmpty()) {
            for (followed in FollowedSeriesStore.loadAll(context)) {
                if (followed.seriesId !in missingSeries) continue
                hints += PlaybackMetadataHint(
                    type = "series",
                    contentId = followed.seriesId,
                    faTitle = followed.faTitle,
                    year = followed.year,
                    countries = followed.countries
                )
            }
        }
        val missingKeys = records
            .filter { it.needsMetadataBackfill() }
            .map { it.type to it.contentId }.distinct()
        for ((type, contentId) in missingKeys) {
            detailsCacheHint(context, type, contentId)
                ?.let { hints += it }
        }
        return hints
    }

    // Details-cache hints already resolved this process, and
    // titles whose cache file was absent/unreadable (so a
    // history read during playback never re-decodes detail
    // files). A title opened later publishes to the in-memory
    // details cache first, which is checked before either.
    private val playbackHintCache =
        ConcurrentHashMap<Pair<String, Int>, PlaybackMetadataHint>()
    private val playbackHintMisses: MutableSet<Pair<String, Int>> =
        java.util.Collections.newSetFromMap(
            ConcurrentHashMap<Pair<String, Int>, Boolean>()
        )

    private fun detailsCacheHint(
        context: Context,
        type: String,
        contentId: Int
    ): PlaybackMetadataHint? {
        val key = type to contentId
        val cached = if (type == "movie") {
            peekCachedMovie(contentId)?.let {
                PlaybackMetadataHint(
                    type, contentId, it.faTitle, it.year, it.country
                )
            }
        } else {
            peekCachedSeries(contentId)?.let {
                PlaybackMetadataHint(
                    type, contentId, it.faTitle, it.year, it.country
                )
            }
        }
        if (cached != null) {
            playbackHintCache[key] = cached
            return cached
        }
        playbackHintCache[key]?.let { return it }
        if (key in playbackHintMisses) return null
        val hint = try {
            val file = File(
                context.filesDir,
                if (type == "movie") "movie_$contentId.json"
                else "series_$contentId.json"
            )
            val text = readFileTextBounded(file, MAX_DETAILS_FILE_BYTES)
            if (text == null) null
            else if (type == "movie") {
                savedJson.decodeFromString<Movie>(text).let {
                    PlaybackMetadataHint(
                        type, contentId, it.faTitle, it.year, it.country
                    )
                }
            } else {
                savedJson.decodeFromString<Series>(text).let {
                    PlaybackMetadataHint(
                        type, contentId, it.faTitle, it.year, it.country
                    )
                }
            }
        } catch (_: Exception) {
            null
        }
        if (hint == null) playbackHintMisses += key
        else playbackHintCache[key] = hint
        return hint
    }

    /**
     * Persist catalogue-found [hints] into the stored history
     * (the Continue Watching year backfill for titles known
     * nowhere locally). Only missing faTitle/year/countries
     * fill in; position, duration, order and updatedAt are
     * exactly as stored, so healing never moves a card or
     * looks like a replay. Returns true when a record changed.
     */
    @Synchronized
    fun applyPlaybackMetadataHints(
        context: Context,
        hints: List<PlaybackMetadataHint>
    ): Boolean {
        if (hints.isEmpty()) return false
        for (hint in hints) {
            playbackHintCache[hint.type to hint.contentId] = hint
            playbackHintMisses.remove(hint.type to hint.contentId)
        }
        val current = loadPlaybackHistory(context)
        val healed = backfillPlaybackMetadata(current, hints)
        if (healed == current) return false
        writePlaybackHistory(context, healed)
        return true
    }

    /**
     * Fill each record's missing faTitle/year/countries from
     * any sibling record of the same title (type + contentId,
     * so a series' episodes and a movie's trailer share them)
     * or from [hints], in order. A record's own values always
     * win; nothing is invented for a title known nowhere.
     * Pure, so the rule is unit-tested without a Context.
     */
    internal fun backfillPlaybackMetadata(
        records: List<PlaybackRecord>,
        hints: List<PlaybackMetadataHint>
    ): List<PlaybackRecord> {
        if (records.none { it.needsMetadataBackfill() }) {
            return records.toList()
        }
        val knownFaTitles = HashMap<Pair<String, Int>, String>()
        val knownYears = HashMap<Pair<String, Int>, Int>()
        val knownCountries =
            HashMap<Pair<String, Int>, List<Country>>()
        fun learn(
            type: String, contentId: Int, faTitle: String?,
            year: Int, countries: List<Country>
        ) {
            val key = type to contentId
            if (faTitle != null && key !in knownFaTitles) {
                knownFaTitles[key] = faTitle
            }
            if (year > 0 && key !in knownYears) knownYears[key] = year
            if (countries.isNotEmpty() && key !in knownCountries) {
                knownCountries[key] = countries
            }
        }
        for (record in records) {
            learn(
                record.type, record.contentId, record.faTitle,
                record.year, record.countries
            )
        }
        for (hint in hints) {
            learn(
                hint.type, hint.contentId, hint.faTitle,
                hint.year, hint.countries
            )
        }
        return records.map { record ->
            val key = record.type to record.contentId
            record.copy(
                faTitle = record.faTitle ?: knownFaTitles[key],
                year = record.year.takeIf { it > 0 }
                    ?: knownYears[key] ?: 0,
                countries = record.countries.ifEmpty {
                    knownCountries[key] ?: emptyList()
                }
            )
        }
    }

    /** Bookmark-hint form of [backfillPlaybackMetadata]. */
    internal fun backfillPlaybackFaTitles(
        records: List<PlaybackRecord>,
        favorites: List<FavoriteItem>
    ): List<PlaybackRecord> = backfillPlaybackMetadata(
        records,
        favorites.map { favorite ->
            PlaybackMetadataHint(
                type = if (favorite.type == "movie") "movie" else "series",
                contentId = favorite.id,
                faTitle = favorite.faTitle,
                year = favorite.year,
                countries = favorite.country
            )
        }
    )

    fun playbackFor(context: Context, key: PlaybackKey): PlaybackRecord? =
        loadPlaybackHistory(context).firstOrNull { it.key == key }

    /** Called periodically while playing, when paused/closed and at end of media. */
    @Synchronized
    fun savePlaybackProgress(
        context: Context,
        entry: PlaybackRecord,
        positionMs: Long,
        durationMs: Long,
        ended: Boolean = false
    ) {
        if (entry.contentId <= 0 || entry.url.isBlank() ||
            (entry.type != "movie" && entry.type != "series") ||
            (entry.type == "series" && (entry.seasonId == null || entry.episodeId == null))
        ) return
        try {
            val position = positionMs.coerceAtLeast(0L)
            val existing = loadPlaybackHistory(context)
            val duration = com.namaplay.app.data.model.PlaybackProgress
                .resolvedDurationMs(
                    reportedMs = durationMs,
                    storedMs = existing.firstOrNull { it.key == entry.key }
                        ?.durationMs ?: 0L,
                    entryMs = entry.durationMs
                )
            val updated = entry.copy(
                positionMs = if (duration > 0L) position.coerceAtMost(duration) else position,
                durationMs = duration,
                updatedAt = System.currentTimeMillis(),
                ended = ended,
                // Round 94 (item 2): a launch that carried no
                // faTitle must not erase the Persian title already
                // known for this title (existing is backfilled).
                faTitle = entry.faTitle ?: existing
                    .firstOrNull {
                        it.type == entry.type && it.contentId == entry.contentId &&
                            it.faTitle != null
                    }?.faTitle,
                // A launch that carried no year/countries (old
                // record, history resume) must not erase the
                // ones already known for this title.
                year = entry.year.takeIf { it > 0 } ?: existing
                    .firstOrNull {
                        it.type == entry.type &&
                            it.contentId == entry.contentId && it.year > 0
                    }?.year ?: 0,
                countries = entry.countries.ifEmpty {
                    existing.firstOrNull {
                        it.type == entry.type &&
                            it.contentId == entry.contentId &&
                            it.countries.isNotEmpty()
                    }?.countries ?: emptyList()
                }
            )
            val records = existing.filterNot { it.key == entry.key }
            writePlaybackHistory(context, (listOf(updated) + records).sortedByDescending { it.updatedAt })
        } catch (e: Exception) {
            Log.e(TAG, "Error saving playback progress", e)
        }
    }

    /**
     * Round 55, item 3 — the started marks that survive removing one
     * Continue Watching / Last Watched entry. Only that entry's own
     * episode loses its mark: other episodes of the same series keep
     * theirs, and a movie (which has no started mark) changes nothing.
     * Pure, so the state logic is unit-tested without a Context.
     */
    internal fun watchedEpisodesAfterPlaybackRemoval(
        key: PlaybackKey,
        watched: List<WatchedEpisode>
    ): List<WatchedEpisode> {
        val seasonId = key.seasonId
        val episodeId = key.episodeId
        if (key.type != "series" || seasonId == null || episodeId == null) return watched
        return watched.filterNot {
            it.seriesId == key.contentId && it.seasonId == seasonId && it.episodeId == episodeId
        }
    }

    /**
     * Round 55, item 3 — the started marks that survive clearing all
     * of Last Watched: exactly the marks of the history entries being
     * cleared go. A mark with no history entry (a legacy mark from
     * before playback history existed, or one restored from a backup
     * without its history entry) is not part of what was cleared and
     * stays; Settings' clear-watched-episodes action removes those.
     */
    internal fun watchedEpisodesAfterPlaybackClear(
        cleared: List<PlaybackRecord>,
        watched: List<WatchedEpisode>
    ): List<WatchedEpisode> {
        val clearedEpisodes = cleared
            .filter { it.type == "series" && it.seasonId != null && it.episodeId != null }
            .map { Triple(it.contentId, it.seasonId, it.episodeId) }
            .toSet()
        if (clearedEpisodes.isEmpty()) return watched
        return watched.filterNot {
            Triple(it.seriesId, it.seasonId, it.episodeId) in clearedEpisodes
        }
    }

    @Synchronized
    fun removePlayback(context: Context, key: PlaybackKey) =
        removePlaybackGroup(context, listOf(key))

    /**
     * Round 79, item 7 — deleting a consolidated series card deletes
     * the whole series from the history: every episode record behind
     * the card, in one write, plus each episode's started mark (the
     * round-55 rule below, applied per episode). Deleting only the
     * shown episode would resurrect the next episode as a fresh card
     * and read as "delete didn't work"; the confirm dialogs name the
     * series and its episode count before this runs. A single key
     * (movie / one-episode series) is exactly the old removePlayback.
     */
    @Synchronized
    fun removePlaybackGroup(context: Context, keys: List<PlaybackKey>) {
        if (keys.isEmpty()) return
        val keySet = keys.toSet()
        try {
            writePlaybackHistory(context, loadPlaybackHistory(context).filterNot { it.key in keySet })
        } catch (e: Exception) {
            Log.e(TAG, "Error removing playback history entry", e)
        }
        // Round 55, item 3: the same removal clears each episode's
        // «شروع‌شده» mark, so it cannot resurface on the episode sheet
        // once the history entry (which masked the mark behind its
        // progress/finished label) is gone. Attempted even if the
        // history write above failed; removeWatchedEpisode logs its
        // own failures. This is the single removal path behind the
        // Continue Watching card and both Last Watched lists (phone
        // and TV), so every surface stays consistent.
        for (key in keys) {
            val seasonId = key.seasonId
            val episodeId = key.episodeId
            if (key.type == "series" && seasonId != null && episodeId != null) {
                removeWatchedEpisode(context, key.contentId, seasonId, episodeId)
            }
        }
    }

    /**
     * Round 37 — bulk restore for backup import (see BackupUtils). Replaces
     * the whole history; callers merge first so nothing is lost.
     */
    @Synchronized
    fun saveAllPlaybackHistory(context: Context, records: List<PlaybackRecord>) {
        try {
            writePlaybackHistory(
                context,
                backfillPlaybackMetadata(
                    records, localPlaybackMetadataHints(context, records)
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error saving playback history", e)
        }
    }

    @Synchronized
    fun clearPlaybackHistory(context: Context) {
        // Round 55, item 3: read the entries first so their episodes'
        // «شروع‌شده» marks are cleared with them (same rule as
        // removePlayback, in bulk). Marks without a history entry
        // survive — see watchedEpisodesAfterPlaybackClear.
        val cleared = loadPlaybackHistory(context)
        playbackHistoryCache = emptyList()
        File(context.filesDir, PLAYBACK_HISTORY_FILE).delete()
        File(context.filesDir, "$PLAYBACK_HISTORY_FILE.tmp").delete()
        val watched = loadAllWatchedEpisodes(context)
        val remaining = watchedEpisodesAfterPlaybackClear(cleared, watched)
        if (remaining.size != watched.size) saveAllWatchedEpisodes(context, remaining)
    }

    /** Newest entries kept on disk; older history is dropped at write. */
    private const val MAX_PLAYBACK_HISTORY = 200

    private fun writePlaybackHistory(context: Context, records: List<PlaybackRecord>) {
        // Cap at write time so the file (and every load of it) stays
        // bounded however the records arrived (playback, backup import).
        val capped = records.sortedByDescending { it.updatedAt }
            .take(MAX_PLAYBACK_HISTORY)
        atomicWrite(
            File(context.filesDir, PLAYBACK_HISTORY_FILE),
            savedJson.encodeToString(capped)
        )
        playbackHistoryCache = capped
    }

    // Watched episodes functions
    @Volatile
    private var watchedEpisodesCache: List<WatchedEpisode>? = null

    @Synchronized
    fun saveWatchedEpisode(context: Context, watchedEpisode: WatchedEpisode) {
        try {
            val watchedEpisodes = loadAllWatchedEpisodes(context).toMutableList()
            
            // Remove existing entry for the same episode if it exists
            watchedEpisodes.removeAll { 
                it.seriesId == watchedEpisode.seriesId && 
                it.seasonId == watchedEpisode.seasonId && 
                it.episodeId == watchedEpisode.episodeId 
            }
            
            // Add the new watched episode
            watchedEpisodes.add(watchedEpisode)
            
            // Save all watched episodes to a single file
            val jsonString = savedJson.encodeToString(watchedEpisodes)
            val file = File(context.filesDir, "watched_episodes.json")
            atomicWrite(file, jsonString)
            watchedEpisodesCache = watchedEpisodes.toList()
            Log.d(TAG, "Watched episode saved: Series ${watchedEpisode.seriesId}, Season ${watchedEpisode.seasonId}, Episode ${watchedEpisode.episodeId}")
        } catch (e: Exception) {
            Log.e(TAG, "Error saving watched episode", e)
        }
    }
    
    @Synchronized
    fun removeWatchedEpisode(context: Context, seriesId: Int, seasonId: Int, episodeId: Int) {
        try {
            // Same pure rule removePlayback relies on (round 55, item 3).
            val watchedEpisodes = watchedEpisodesAfterPlaybackRemoval(
                PlaybackKey("series", seriesId, seasonId, episodeId),
                loadAllWatchedEpisodes(context)
            )

            // Save updated watched episodes list
            val jsonString = savedJson.encodeToString(watchedEpisodes)
            val file = File(context.filesDir, "watched_episodes.json")
            atomicWrite(file, jsonString)
            watchedEpisodesCache = watchedEpisodes.toList()
            Log.d(TAG, "Watched episode removed: Series $seriesId, Season $seasonId, Episode $episodeId")
        } catch (e: Exception) {
            Log.e(TAG, "Error removing watched episode", e)
        }
    }

    /**
     * Round 37 — bulk restore for backup import (see BackupUtils). Replaces
     * the whole list; callers merge first so nothing is lost.
     */
    @Synchronized
    fun saveAllWatchedEpisodes(context: Context, episodes: List<WatchedEpisode>) {
        try {
            val jsonString = savedJson.encodeToString(episodes)
            val file = File(context.filesDir, "watched_episodes.json")
            atomicWrite(file, jsonString)
            watchedEpisodesCache = episodes.toList()
            Log.d(TAG, "Watched episodes saved: ${episodes.size}")
        } catch (e: Exception) {
            Log.e(TAG, "Error saving watched episodes", e)
        }
    }
    
    fun isEpisodeWatched(context: Context, seriesId: Int, seasonId: Int, episodeId: Int): Boolean {
        return try {
            val watchedEpisodes = loadAllWatchedEpisodes(context)
            watchedEpisodes.any { 
                it.seriesId == seriesId && 
                it.seasonId == seasonId && 
                it.episodeId == episodeId 
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error checking if episode is watched", e)
            false
        }
    }
    
    @Synchronized
    fun loadAllWatchedEpisodes(context: Context): List<WatchedEpisode> {
        // Round 65 (item 4): in-memory cache, same pattern as
        // favoritesCache; every writer below updates it.
        watchedEpisodesCache?.let { return it.toList() }
        return try {
            val file = File(context.filesDir, "watched_episodes.json")
            // Round 110: quarantine + salvage, as playback
            // history; the salvaged list is cached so the next
            // save builds on it instead of wiping the marks.
            val loaded = decodeStoreFileSalvaging<WatchedEpisode>(file)
                .distinctBy { Triple(it.seriesId, it.seasonId, it.episodeId) }
            watchedEpisodesCache = loaded
            loaded.toList()
        } catch (e: Exception) {
            Log.e(TAG, "Error loading all watched episodes", e)
            emptyList()
        }
    }
    
    @Synchronized
    fun clearAllWatchedEpisodes(context: Context) {
        try {
            val file = File(context.filesDir, "watched_episodes.json")
            if (file.exists()) {
                file.delete()
            }
            watchedEpisodesCache = emptyList()
            Log.d(TAG, "All watched episodes cleared")
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing all watched episodes", e)
        }
    }
}