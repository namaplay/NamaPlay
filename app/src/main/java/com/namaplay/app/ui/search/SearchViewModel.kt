package com.namaplay.app.ui.search

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.namaplay.app.R
import com.namaplay.app.data.model.Country
import com.namaplay.app.data.model.ExploreFilters
import com.namaplay.app.data.model.Genre
import com.namaplay.app.data.model.Poster
import com.namaplay.app.data.repository.CountryRepository
import com.namaplay.app.data.repository.GenreRepository
import com.namaplay.app.data.repository.GenreTranslations
import com.namaplay.app.data.repository.SearchRepository
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.utils.LanguageUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Pure decision logic for «جستجوی هم‌زمان» / Instant search, kept
 * free of Android types so it is unit-testable. The setting
 * defaults ON (StorageUtils.INSTANT_SEARCH_DEFAULT), which is the
 * behaviour the Search screen always had: a debounced search while
 * typing. OFF means typing never searches — only an explicit
 * submit (Enter, the search button, a recent-search chip) does.
 */
internal object InstantSearchLogic {

    /** Typing pause before an instant search fires (unchanged). */
    const val DEBOUNCE_MS = 300L

    enum class QueryChangeAction {
        /** Query cleared: back to history / country stories. */
        CLEAR,

        /** Instant on: search after [DEBOUNCE_MS] of no typing. */
        DEBOUNCED_SEARCH,

        /** Instant off: keep the text, wait for an explicit submit. */
        WAIT_FOR_SUBMIT
    }

    fun onQueryChanged(
        instantSearchEnabled: Boolean,
        trimmedQuery: String
    ): QueryChangeAction = when {
        trimmedQuery.isEmpty() -> QueryChangeAction.CLEAR
        instantSearchEnabled -> QueryChangeAction.DEBOUNCED_SEARCH
        else -> QueryChangeAction.WAIT_FOR_SUBMIT
    }

    /**
     * Whether a filter change may re-run the network search for a
     * query whose response is not cached. With instant search off
     * it may not: the typed-but-unsubmitted text must not be
     * searched until the user submits it (the filters then apply
     * to that submit). Cached responses are re-filtered locally in
     * either mode and never reach this check.
     */
    fun filterChangeMaySearch(
        instantSearchEnabled: Boolean,
        hasSearched: Boolean
    ): Boolean = instantSearchEnabled && hasSearched

    /** Backup import: an absent field keeps the current choice. */
    fun resolveBackup(imported: Boolean?, current: Boolean): Boolean =
        imported ?: current
}

class SearchViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = SearchRepository(application)
    private val countryRepository = CountryRepository(application)
    private val genreRepository = GenreRepository(application)
    
    var searchResults by mutableStateOf<List<Poster>>(emptyList())
        private set
    
    var countries by mutableStateOf<List<Country>>(emptyList())
        private set

    /** Genre list for the genre filter (same /api/genre/all source as
     * the Explore screens). A failed load degrades silently to an
     * empty list: the genre picker still opens and offers "All Genres". */
    var genres by mutableStateOf<List<Genre>>(emptyList())
        private set

    /**
     * Round 13 — advanced search: the Explore filter state, shared
     * with Movies/Series screens ([ExploreFilters]). The text query
     * and these filters combine with AND: the server matches the
     * query, then [ExploreFilters.applyToSearchResults] narrows and
     * sorts that response client-side (see [ExploreFilters] — the
     * search endpoint takes no filter parameters). With no filters
     * active this is exactly the old behaviour.
     */
    var filters by mutableStateOf(ExploreFilters())
        private set

    /** Last raw (unfiltered) /api/search response, and the query it
     * belongs to. Filter changes re-filter this cache instead of
     * re-hitting the network. */
    private var rawSearchResults: List<Poster> = emptyList()
    private var lastFetchedQuery: String? = null
    
    var isLoading by mutableStateOf(false)
        private set
    
    var isCountriesLoading by mutableStateOf(false)
        private set
    
    var errorMessage by mutableStateOf<String?>(null)
        private set
    
    var searchQuery by mutableStateOf("")
        private set
    
    // New state to track if a search has been performed
    var hasSearched by mutableStateOf(false)
        private set

    // Recent searches, shown under the search bar while the query is empty.
    var searchHistory by mutableStateOf<List<String>>(emptyList())
        private set

    var isSearchHistoryEnabled by mutableStateOf(true)
        private set

    /** «جستجوی هم‌زمان» — default on (see [InstantSearchLogic]).
     * Re-read on Search entry and on every keystroke, so flipping
     * it in Settings applies without a restart. */
    var isInstantSearchEnabled by mutableStateOf(true)
        private set

    private var searchJob: Job? = null
    private var debounceJob: Job? = null
    private var genresJob: Job? = null
    private var countriesJob: Job? = null

    init {
        loadCountries()
        loadGenres()
        refreshSearchHistory()
    }

    private fun loadGenres() {
        genresJob?.cancel()
        genresJob = viewModelScope.launch {
            val self = currentCoroutineContext()[Job]
            try {
                val result = genreRepository.getGenres()
                if (genresJob === self) genres = result
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Genre filter degrades to "All Genres" only; a list
                // already loaded stays (round 65, item 2).
            }
        }
    }

    /**
     * Round 13 — any filter change re-applies the filters to the
     * current search. No-op when the new state equals the current one.
     * With no query typed yet the filters are just stored and apply
     * to the next search. With results already loaded for this query
     * they are re-filtered from the cached raw response — no network
     * call, so tapping chips is instant and cannot disturb paging
     * (search has none). Only when the cached response belongs to a
     * different query (or none was fetched) is the search re-run.
     * Clearing the query text does NOT clear the filters: they stay
     * visible as chips until the user clears them (chip × / Clear all).
     */
    fun updateFilters(newFilters: ExploreFilters) {
        // Round 85, item 1: drop the UI-removed genre (37) from
        // any stale/restored selection instead of filtering by it.
        val clean = newFilters.copy(
            genreIds = GenreTranslations.sanitizeGenreIds(newFilters.genreIds)
        )
        if (filters == clean) return
        filters = clean
        val query = searchQuery.trim()
        if (query.isEmpty()) return
        if (lastFetchedQuery == query) {
            // Response for this query is cached: re-filter it locally.
            // If a search is still in flight, its completion applies
            // the new filters anyway — no second fetch, no flash.
            if (!isLoading) applyFiltersToResults()
            return
        }
        // Instant search off: never search unsubmitted text from a
        // filter tap; the filters apply when the user submits.
        if (InstantSearchLogic.filterChangeMaySearch(
                instantSearchEnabled(), hasSearched)) {
            debounceJob?.cancel()
            search(query)
        }
    }

    fun clearFilters() = updateFilters(ExploreFilters())

    /** Apply [filters] to the cached raw response. */
    private fun applyFiltersToResults() {
        searchResults = filters.applyToSearchResults(rawSearchResults)
    }

    /** Re-read the history toggle and list (e.g. after the Settings screen changed them). */
    fun refreshSearchHistory() {
        val app = getApplication<Application>()
        isSearchHistoryEnabled = StorageUtils.isSearchHistoryEnabled(app)
        isInstantSearchEnabled = StorageUtils.isInstantSearchEnabled(app)
        searchHistory = if (isSearchHistoryEnabled) StorageUtils.getSearchHistory(app) else emptyList()
    }

    /** Current instant-search choice, re-read so a Settings flip
     * applies to the very next keystroke/filter tap. */
    private fun instantSearchEnabled(): Boolean =
        StorageUtils.isInstantSearchEnabled(getApplication())
            .also { isInstantSearchEnabled = it }

    /**
     * Record the current query as a recent search. Called on explicit submit and
     * when the user opens a result — not on every debounced keystroke, so
     * half-typed queries ("ava" before "avatar") do not pollute the history.
     */
    fun recordSearchHistory() {
        val query = searchQuery.trim()
        if (query.isEmpty()) return
        val app = getApplication<Application>()
        StorageUtils.addSearchHistory(app, query)
        searchHistory = StorageUtils.getSearchHistory(app)
    }

    fun clearSearchHistory() {
        StorageUtils.clearSearchHistory(getApplication())
        searchHistory = emptyList()
    }

    fun updateSearchQuery(query: String) {
        if (query == searchQuery) return
        // A late response to the old query must not surface (the
        // in-flight job is cancelled below), in either mode.
        searchJob?.cancel()
        debounceJob?.cancel()
        searchQuery = query
        errorMessage = null
        val trimmed = query.trim()
        when (InstantSearchLogic.onQueryChanged(
            instantSearchEnabled(), trimmed)) {
            InstantSearchLogic.QueryChangeAction.CLEAR -> {
                // Explicit empty query: back to history / country stories.
                searchResults = emptyList()
                rawSearchResults = emptyList()
                lastFetchedQuery = null
                hasSearched = false
                isLoading = false
            }
            InstantSearchLogic.QueryChangeAction.WAIT_FOR_SUBMIT -> {
                // Instant search off: typing only edits the text.
                // Previous results (if any) stay until the user
                // submits; hasSearched is left as-is so a never-
                // submitted query still shows the initial state,
                // not "no results". No debounce, no network.
                isLoading = false
            }
            InstantSearchLogic.QueryChangeAction.DEBOUNCED_SEARCH -> {
                // Round 21 (K): do NOT clear searchResults on every
                // keystroke. Clearing flipped the screen between its
                // two lazy layouts and destroyed the focused
                // TextField, so the keyboard closed on every
                // keystroke. The previous results stay visible until
                // the new response arrives (the screen is hoisted so
                // the field survives either way).
                hasSearched = true
                // Wait for a typing pause before searching; a new
                // keystroke cancels this.
                debounceJob = viewModelScope.launch {
                    delay(InstantSearchLogic.DEBOUNCE_MS)
                    search(trimmed)
                }
            }
        }
    }

    fun triggerSearch() {
        val query = searchQuery.trim()
        if (query.isNotEmpty()) {
            debounceJob?.cancel()
            hasSearched = true
            recordSearchHistory()
            search(query)
        }
    }
    
    private fun search(query: String) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val self = currentCoroutineContext()[Job]
            try {
                isLoading = true
                errorMessage = null

                val result = repository.search(query)
                // Superseded while fetching: the newer query owns
                // the state; this result must not overwrite it.
                if (searchJob !== self) return@launch
                
                // The repository removes promotional movies; series stay untouched.
                // Round 13: the query already matched server-side; the active
                // filters narrow + sort that response client-side (AND).
                rawSearchResults = result.posters
                lastFetchedQuery = query
                applyFiltersToResults()
            } catch (e: CancellationException) {
                throw e // A later query must not surface as an error or overwrite results.
            } catch (e: Exception) {
                if (searchJob === self) {
                    errorMessage = LanguageUtils.getLocalizedString(
                        getApplication(), R.string.error_check_connection
                    )
                    // Round 65, item 2: keep the previous results on
                    // screen under an inline error instead of wiping
                    // them into the full error screen. The raw cache
                    // still belongs to its own (previous) query, so a
                    // filter change re-runs this query rather than
                    // resurrecting the old response as this query's.
                    if (lastFetchedQuery == query) {
                        rawSearchResults = emptyList()
                        lastFetchedQuery = null
                    }
                }
            } finally {
                if (searchJob === self && currentCoroutineContext().isActive) {
                    isLoading = false
                }
            }
        }
    }
    
    private fun loadCountries() {
        countriesJob?.cancel()
        countriesJob = viewModelScope.launch {
            val self = currentCoroutineContext()[Job]
            try {
                isCountriesLoading = true
                val result = countryRepository.getAllCountries()
                if (countriesJob === self) countries = result
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                // Handle error silently for countries; a list already
                // loaded stays (round 65, item 2).
            } finally {
                if (countriesJob === self) isCountriesLoading = false
            }
        }
    }
    
    fun clearSearch() {
        searchJob?.cancel()
        debounceJob?.cancel()
        searchQuery = ""
        searchResults = emptyList()
        rawSearchResults = emptyList()
        lastFetchedQuery = null
        errorMessage = null
        hasSearched = false
        isLoading = false
        // Filters deliberately survive clearing the query: they stay
        // visible as chips and apply to the next query. Clear all in
        // the filter section resets them (see updateFilters).
    }

    /**
     * Round 74 (item 5) — the Search visit ended (back, bottom-bar
     * / sidebar switch, or any other exit; see
     * AppScreens.clearsSearchState). Query, results, error and
     * in-flight work reset exactly like the × button, and the
     * filters reset too: returning to Search is a fresh screen,
     * not the previous visit with its chips silently narrowing the
     * next query. Search history is deliberately untouched — it
     * stays intact and is what the fresh screen offers.
     */
    fun clearSearchOnExit() {
        clearSearch()
        filters = ExploreFilters()
    }
}