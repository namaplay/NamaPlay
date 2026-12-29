package com.namaplay.app.ui.tv

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.namaplay.app.R
import com.namaplay.app.data.model.FavoriteChannel
import com.namaplay.app.data.model.TvBrowseMode
import com.namaplay.app.data.model.TvChannel
import com.namaplay.app.data.model.favoriteKey
import com.namaplay.app.data.model.isSupportedLiveStreamUrl
import com.namaplay.app.data.model.refreshFavoriteChannels
import com.namaplay.app.data.repository.CountryNames
import com.namaplay.app.data.repository.IptvRepository
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.utils.LanguageUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * ViewModel for the Live TV section.
 *
 * Browse modes:
 *  - PERSIAN  (default): Persian language channels (languages/fas.m3u)
 *  - COUNTRY : channels of a selected country (countries/xx.m3u) — with flags
 *  - CATEGORY: channels of a selected category (categories/xx.m3u)
 *  - FAVORITES: channels the user starred (stored on device)
 */
class LiveTvViewModel(application: Application) : AndroidViewModel(application) {
    companion object {
        /**
         * Round 123/124: the spinner budget. Country/category
         * loads now fetch only their small playlist and the
         * HTTP call itself times out at 25s; this 30s cap is
         * the outer bound before the error/retry state shows
         * instead of an endless spinner (Bahrain report).
         */
        internal const val LOAD_TIMEOUT_MS = 15_000L

        /**
         * Round 134, item 7: identity of one retained
         * playlist. Persian is one list; country/category
         * lists are per selection, so returning to a mode
         * restores exactly the list that was loaded for it
         * (never another country's channels).
         */
        internal fun playlistCacheKey(
            mode: TvBrowseMode,
            country: String?,
            category: String?
        ): String = when (mode) {
            TvBrowseMode.PERSIAN -> "persian"
            TvBrowseMode.COUNTRY -> "country:" + (country ?: "")
            TvBrowseMode.CATEGORY -> "category:" + (category ?: "")
            TvBrowseMode.FAVORITES -> "favorites"
        }
    }

    private val repository = IptvRepository()
    private var loadJob: Job? = null
    private var loadGeneration = 0

    /** Mode [allChannels] belongs to; a refresh failure keeps its
     * channels, a mode change must not show the old playlist. */
    private var loadedMode: TvBrowseMode? = null

    /**
     * Round 134, item 7: playlists already loaded this
     * session, kept per mode/selection. Bookmarks replace
     * [allChannels] wholesale, so before this, returning
     * Bookmarks -> Persian cleared the list and showed the
     * loading spinner again for channels that were on
     * screen a moment earlier (and on a slow network that
     * spinner sat there — Jason's stuck-loading report).
     * Now the retained list is restored at once and the
     * refresh runs behind it; a failed refresh keeps the
     * channels with the inline error, never a bare spinner.
     */
    private val retainedPlaylists =
        mutableMapOf<String, List<TvChannel>>()
    private var retainedPersianCategories: List<String> =
        emptyList()

    var browseMode by mutableStateOf(TvBrowseMode.PERSIAN)
        private set

    /** All channels of the currently loaded playlist */
    var allChannels by mutableStateOf<List<TvChannel>>(emptyList())
        private set

    /** Channels currently shown (after group + search filters) */
    var channels by mutableStateOf<List<TvChannel>>(emptyList())
        private set

    /** Selected country (COUNTRY mode) or category (CATEGORY mode); null = none */
    var selectedGroup by mutableStateOf<String?>(null)
        private set

    /**
     * Round 110: country and category selections are remembered
     * distinctly. They used to share [selectedGroup], so picking
     * a category erased the country (and vice versa) and either
     * picker reopened with nothing selected after a mode switch.
     * The pickers read these; [selectedGroup] remains the active
     * mode's filter.
     */
    var selectedCountry by mutableStateOf<String?>(null)
        private set
    var selectedCategory by mutableStateOf<String?>(null)
        private set

    /** Category chips inside the Persian (default) playlist */
    var persianCategories by mutableStateOf<List<String>>(emptyList())
        private set

    /** Selected Persian category chip; null = All */
    var selectedPersianCategory by mutableStateOf<String?>(null)
        private set

    /** List of all countries for the country picker dialog */
    var countryList by mutableStateOf<List<String>>(emptyList())
        private set

    /** List of all categories for the category picker dialog */
    var categoryList by mutableStateOf<List<String>>(emptyList())
        private set

    var isCountryListLoading by mutableStateOf(false)
        private set

    var isCategoryListLoading by mutableStateOf(false)
        private set

    var searchQuery by mutableStateOf("")
        private set

    var isLoading by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    /** Keys (id|url) of all favorite channels - used to render the star state */
    var favoriteKeys by mutableStateOf<Set<String>>(emptySet())
        private set

    /**
     * The user's favorite channels (newest first), playable
     * ones only. Round 112: a stored favourite on an
     * unsupported scheme (rtmp/rtsp/udp/rtp — see
     * isSupportedLiveStreamUrl) is hidden here and from the
     * favourites count, but never deleted from storage:
     * [storedFavoriteChannels] keeps the full list for
     * refresh/persist, and backup export reads storage
     * directly.
     */
    var favoriteChannels by mutableStateOf<List<FavoriteChannel>>(emptyList())
        private set

    /** Every stored favourite, unsupported schemes included. */
    private var storedFavoriteChannels: List<FavoriteChannel> = emptyList()

    init {
        reloadFavorites()
        loadChannels()
    }

    // ------------------------------------------------------------------
    // Favorites
    // ------------------------------------------------------------------

    /** Re-reads favorites from disk into memory */
    fun reloadFavorites() {
        val stored = StorageUtils.loadFavoriteChannels(getApplication())
        storedFavoriteChannels = stored
        favoriteChannels = stored.filter {
            isSupportedLiveStreamUrl(it.url)
        }
        favoriteKeys = stored.map { it.key }.toSet()
    }

    fun isFavorite(channel: TvChannel): Boolean = favoriteKeys.contains(channel.favoriteKey)

    /** Adds/removes a channel from the favorites list */
    fun toggleFavorite(channel: TvChannel) {
        // Round 112: never star a channel the player cannot
        // play (playlist channels are already filtered; this
        // guards any other entry point). Un-starring a stored
        // unsupported favourite still works.
        if (!isFavorite(channel) &&
            !isSupportedLiveStreamUrl(channel.url)
        ) {
            return
        }
        StorageUtils.toggleFavoriteChannel(getApplication(), FavoriteChannel.from(channel))
        reloadFavorites()
        // Keep the favorites view in sync while the user is browsing it
        if (browseMode == TvBrowseMode.FAVORITES) {
            allChannels = favoriteChannels.map { it.toTvChannel() }
            applyFilters()
        }
    }

    /** Show only the favorite channels */
    fun selectFavorites() {
        // Round 134, item 7: keep the playlist being left
        // (e.g. Persian) so coming back restores it
        // instantly instead of reloading from a spinner.
        val leavingMode = loadedMode
        if (leavingMode != null &&
            leavingMode != TvBrowseMode.FAVORITES &&
            allChannels.isNotEmpty()
        ) {
            retainedPlaylists[playlistCacheKey(
                leavingMode, selectedCountry, selectedCategory
            )] = allChannels
        }
        loadGeneration++
        loadJob?.cancel()
        browseMode = TvBrowseMode.FAVORITES
        selectedGroup = null
        selectedPersianCategory = null
        errorMessage = null
        isLoading = false
        reloadFavorites()
        loadedMode = TvBrowseMode.FAVORITES
        allChannels = favoriteChannels.map { it.toTvChannel() }
        applyFilters()
    }

    // ------------------------------------------------------------------
    // Browse modes
    // ------------------------------------------------------------------

    /** Reset to the default Persian channel list */
    fun selectPersianDefault() {
        if (browseMode == TvBrowseMode.PERSIAN &&
            (allChannels.isNotEmpty() ||
                (isLoading && loadJob?.isActive == true))
        ) {
            selectedPersianCategory = null
            applyFilters()
            return
        }
        browseMode = TvBrowseMode.PERSIAN
        selectedGroup = null
        selectedPersianCategory = null
        searchQuery = ""
        loadChannels()
    }

    /** Select a country from the country picker */
    fun selectCountry(country: String) {
        if (browseMode == TvBrowseMode.COUNTRY &&
            selectedCountry == country &&
            (allChannels.isNotEmpty() ||
                (isLoading && loadJob?.isActive == true))
        ) {
            selectedGroup = country
            applyFilters()
            return
        }
        browseMode = TvBrowseMode.COUNTRY
        selectedCountry = country
        selectedGroup = country
        selectedPersianCategory = null
        loadedMode = null
        loadChannels()
    }

    /** Select a category from the category picker */
    fun selectCategory(category: String) {
        if (browseMode == TvBrowseMode.CATEGORY &&
            selectedCategory == category &&
            (allChannels.isNotEmpty() ||
                (isLoading && loadJob?.isActive == true))
        ) {
            selectedGroup = category
            applyFilters()
            return
        }
        browseMode = TvBrowseMode.CATEGORY
        selectedCategory = category
        selectedGroup = category
        selectedPersianCategory = null
        loadedMode = null
        loadChannels()
    }

    /** Select a category chip within the Persian playlist (null = All) */
    fun selectPersianCategory(category: String?) {
        selectedPersianCategory = category
        applyFilters()
    }

    fun updateSearchQuery(query: String) {
        searchQuery = query
        applyFilters()
    }

    fun retry() {
        if (browseMode == TvBrowseMode.FAVORITES) {
            selectFavorites()
        } else {
            loadChannels(forceRefresh = true)
        }
    }

    /** Country picker names are built in — no network (round 124).
     * Round 125: fill synchronously. The old viewModelScope.launch
     * body ran immediately on Main before the assignment to
     * countryListJob, so its "am I still current?" check always
     * failed, the list stayed empty and isCountryListLoading
     * stayed true forever — the picker spinner Jason filmed. */
    fun ensureCountryListLoaded() {
        if (countryList.isNotEmpty()) return
        isCountryListLoading = false
        countryList = CountryNames.iranFirst(
            IptvRepository.countryNames
        ) { it }
    }

    /** Category picker names are built in — no network (round 124).
     * Synchronous for the same reason as [ensureCountryListLoaded]. */
    fun ensureCategoryListLoaded() {
        if (categoryList.isNotEmpty()) return
        isCategoryListLoading = false
        categoryList = IptvRepository.categoryNames
    }

    fun loadChannels(forceRefresh: Boolean = false) {
        if (browseMode == TvBrowseMode.FAVORITES) {
            selectFavorites()
            return
        }
        val generation = ++loadGeneration
        loadJob?.cancel()
        isLoading = true
        errorMessage = null
        // Round 65, item 2: refreshing the loaded playlist keeps
        // its channels visible (and under an inline error if the
        // refresh fails); switching mode clears the old playlist.
        if (loadedMode != browseMode) {
            // Round 134, item 7: restore this mode's
            // retained playlist at once (Bookmarks ->
            // Persian shows its channels immediately, no
            // spinner); the fetch below refreshes behind
            // them. Only a mode never loaded this session
            // starts from an empty list + spinner.
            val retained = retainedPlaylists[playlistCacheKey(
                browseMode, selectedCountry, selectedCategory
            )]
            if (retained != null) {
                allChannels = retained
                loadedMode = browseMode
                if (browseMode == TvBrowseMode.PERSIAN) {
                    persianCategories =
                        retainedPersianCategories
                }
                applyFilters()
            } else {
                allChannels = emptyList()
                channels = emptyList()
            }
        }
        loadJob = viewModelScope.launch {
            val self = currentCoroutineContext()[Job]
            val mode = browseMode
            val country = selectedCountry
            val category = selectedCategory
            try {
                val url = when (mode) {
                    TvBrowseMode.PERSIAN -> IptvRepository.PERSIAN_PLAYLIST_URL
                    TvBrowseMode.COUNTRY ->
                        country?.let { IptvRepository.countryPlaylistUrl(it) }
                            ?: throw java.io.IOException("Unknown country")
                    TvBrowseMode.CATEGORY ->
                        category?.let { IptvRepository.categoryPlaylistUrl(it) }
                            ?: throw java.io.IOException("No category")
                    TvBrowseMode.FAVORITES -> IptvRepository.PERSIAN_PLAYLIST_URL // unreachable
                }
                val fetched = withTimeoutOrNull(LOAD_TIMEOUT_MS) {
                    repository.getChannels(url, forceRefresh)
                } ?: throw java.io.IOException("Playlist load timed out")
                // Superseded (mode switch / retry) while fetching: the
                // newer job owns the state now.
                if (loadJob !== self || generation != loadGeneration) return@launch
                // countries/xx.m3u carries the category in
                // group-title; the list filters by country name.
                val result = if (mode == TvBrowseMode.COUNTRY && country != null) {
                    fetched.map { it.copy(group = country) }
                } else {
                    fetched
                }
                loadedMode = mode
                // Round 110: a fresh playlist heals stale
                // favourite stream URLs (strict id+name match,
                // see refreshFavoriteChannels) so a channel the
                // provider moved does not stay dead in
                // Favourites and its star state follows the new
                // URL. Persisted only when something changed.
                // Refresh against the FULL stored list, so
                // persisting can never drop a hidden
                // unsupported favourite (round 112).
                val refreshedFavorites = refreshFavoriteChannels(
                    storedFavoriteChannels, result
                )
                if (refreshedFavorites != storedFavoriteChannels) {
                    StorageUtils.saveAllFavoriteChannels(
                        getApplication(), refreshedFavorites
                    )
                    reloadFavorites()
                }
                allChannels = result
                retainedPlaylists[playlistCacheKey(
                    mode, country, category
                )] = result
                if (mode == TvBrowseMode.PERSIAN) {
                    persianCategories = result.asSequence()
                        .flatMap { it.group.split(';').asSequence() }
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .distinct()
                        .sorted()
                        .toList()
                    retainedPersianCategories = persianCategories
                }
                applyFilters()
            } catch (cancelled: CancellationException) {
                // Cancellation is not a load failure: no error message,
                // and the current channels stay as they are.
                throw cancelled
            } catch (e: Exception) {
                if (loadJob === self && generation == loadGeneration) {
                    errorMessage = LanguageUtils.getLocalizedString(
                        getApplication(), R.string.error_check_connection
                    )
                    // Keep the loaded playlist on a refresh failure
                    // (round 65, item 2); the screens show this as an
                    // inline error above the channels. A mode switch
                    // already cleared the old playlist above.
                }
            } finally {
                // A stale job must not clear a newer load's spinner.
                if (loadJob === self && generation == loadGeneration) isLoading = false
            }
        }
    }

    private fun applyFilters() {
        val query = searchQuery.trim()
        var filtered = allChannels

        when (browseMode) {
            TvBrowseMode.PERSIAN -> {
                val category = selectedPersianCategory
                if (category != null) {
                    filtered = filtered.filter { channel ->
                        channel.group.split(';').any { it.trim() == category }
                    }
                }
            }
            TvBrowseMode.COUNTRY -> {
                val country = selectedGroup
                if (country != null) {
                    filtered = filtered.filter { it.group == country }
                }
            }
            TvBrowseMode.CATEGORY -> {
                val category = selectedGroup
                if (category != null) {
                    filtered = filtered.filter { channel ->
                        channel.group.split(';').any { it.trim() == category }
                    }
                }
            }
            TvBrowseMode.FAVORITES -> {
                // Favorites are already the full working set
            }
        }

        if (query.isNotEmpty()) {
            filtered = filtered.filter { it.name.contains(query, ignoreCase = true) }
        }
        channels = filtered
    }
}
