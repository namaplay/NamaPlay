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
 *  - COUNTRY : channels of a selected country (index.country.m3u) — with flags
 *  - CATEGORY: channels of a selected category (index.m3u)
 *  - FAVORITES: channels the user starred (stored on device)
 */
class LiveTvViewModel(application: Application) : AndroidViewModel(application) {
    companion object {
        /**
         * Round 123: the spinner budget. A cold country/category
         * playlist is a multi-megabyte download whose call
         * timeout alone is 90s, so a slow network left the
         * loading spinner up for over a minute with no way out
         * (Bahrain report). After this long the load surfaces
         * the error/retry state instead; the shared fetch keeps
         * running in the background and fills the cache, so
         * Retry (or reopening the picker) is then instant.
         */
        internal const val LOAD_TIMEOUT_MS = 30_000L
    }

    private val repository = IptvRepository()
    private var loadJob: Job? = null
    private var loadGeneration = 0

    /** Mode [allChannels] belongs to; a refresh failure keeps its
     * channels, a mode change must not show the old playlist. */
    private var loadedMode: TvBrowseMode? = null
    private var countryListJob: Job? = null
    private var categoryListJob: Job? = null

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
            (allChannels.isNotEmpty() || isLoading)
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
            (allChannels.isNotEmpty() || isLoading)
        ) {
            selectedGroup = country
            applyFilters()
            return
        }
        browseMode = TvBrowseMode.COUNTRY
        selectedCountry = country
        selectedGroup = country
        selectedPersianCategory = null
        loadChannels()
    }

    /** Select a category from the category picker */
    fun selectCategory(category: String) {
        if (browseMode == TvBrowseMode.CATEGORY &&
            selectedCategory == category &&
            (allChannels.isNotEmpty() || isLoading)
        ) {
            selectedGroup = category
            applyFilters()
            return
        }
        browseMode = TvBrowseMode.CATEGORY
        selectedCategory = category
        selectedGroup = category
        selectedPersianCategory = null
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

    /** Loads country names for the picker (cached playlist reused for channels) */
    fun ensureCountryListLoaded() {
        if (countryList.isNotEmpty() || isCountryListLoading) return
        isCountryListLoading = true
        countryListJob = viewModelScope.launch {
            val self = currentCoroutineContext()[Job]
            try {
                val list = withTimeoutOrNull(LOAD_TIMEOUT_MS) {
                    repository.getChannels(IptvRepository.COUNTRY_PLAYLIST_URL)
                } ?: return@launch
                if (countryListJob !== self) return@launch
                // Round 68, item 2: Iran heads the picker list
                // (stable partition over the existing alphabetical
                // order — every other country keeps its place,
                // "International"/"Undefined" included).
                countryList = CountryNames.iranFirst(
                    list.asSequence()
                        .map { it.group.trim() }
                        .filter { it.isNotEmpty() }
                        .distinct()
                        .sorted()
                        .toList()
                ) { it }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Picker will show an error/retry state via empty list
            } finally {
                if (countryListJob === self) isCountryListLoading = false
            }
        }
    }

    /** Loads category names for the picker (cached playlist reused for channels) */
    fun ensureCategoryListLoaded() {
        if (categoryList.isNotEmpty() || isCategoryListLoading) return
        isCategoryListLoading = true
        categoryListJob = viewModelScope.launch {
            val self = currentCoroutineContext()[Job]
            try {
                val list = withTimeoutOrNull(LOAD_TIMEOUT_MS) {
                    repository.getChannels(IptvRepository.CATEGORY_PLAYLIST_URL)
                } ?: return@launch
                if (categoryListJob !== self) return@launch
                categoryList = list.asSequence()
                    .flatMap { it.group.split(';').asSequence() }
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .sorted()
                    .toList()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Picker will show an error/retry state via empty list
            } finally {
                if (categoryListJob === self) isCategoryListLoading = false
            }
        }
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
            allChannels = emptyList()
            channels = emptyList()
        }
        loadJob = viewModelScope.launch {
            val self = currentCoroutineContext()[Job]
            val mode = browseMode
            try {
                val url = when (mode) {
                    TvBrowseMode.PERSIAN -> IptvRepository.PERSIAN_PLAYLIST_URL
                    TvBrowseMode.COUNTRY -> IptvRepository.COUNTRY_PLAYLIST_URL
                    TvBrowseMode.CATEGORY -> IptvRepository.CATEGORY_PLAYLIST_URL
                    TvBrowseMode.FAVORITES -> IptvRepository.PERSIAN_PLAYLIST_URL // unreachable
                }
                val result = withTimeoutOrNull(LOAD_TIMEOUT_MS) {
                    repository.getChannels(url, forceRefresh)
                } ?: throw java.io.IOException("Playlist load timed out")
                // Superseded (mode switch / retry) while fetching: the
                // newer job owns the state now.
                if (loadJob !== self || generation != loadGeneration) return@launch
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
                if (mode == TvBrowseMode.PERSIAN) {
                    persianCategories = result.asSequence()
                        .flatMap { it.group.split(';').asSequence() }
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .distinct()
                        .sorted()
                        .toList()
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
