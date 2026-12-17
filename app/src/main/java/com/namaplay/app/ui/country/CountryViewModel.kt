package com.namaplay.app.ui.country

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.namaplay.app.R
import com.namaplay.app.data.model.ExploreFilters
import com.namaplay.app.data.model.FilterType
import com.namaplay.app.data.model.sortByYear
import com.namaplay.app.data.model.singleOrEmpty
import com.namaplay.app.data.model.Genre
import com.namaplay.app.data.repository.GenreRepository
import com.namaplay.app.data.repository.GenreTranslations
import com.namaplay.app.data.model.Poster
import com.namaplay.app.data.repository.CountryNames
import com.namaplay.app.data.repository.CountryPostersRepository
import com.namaplay.app.data.repository.CountryRepository
import com.namaplay.app.utils.LanguageUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class CountryViewModel(application: Application) : AndroidViewModel(application) {
    private val postersRepository = CountryPostersRepository(application)
    private val countryRepository = CountryRepository(application)
    private val genreRepository = GenreRepository(application)

    var posters by mutableStateOf<List<Poster>>(emptyList())
        private set
    var countryName by mutableStateOf("")
        private set
    var isLoading by mutableStateOf(false)
        private set
    var isLoadingMore by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    var currentPage by mutableStateOf(0)
        private set
    var canLoadMore by mutableStateOf(true)
        private set
    var needsManualLoadMore by mutableStateOf(false)
        private set
    var countryId by mutableStateOf<Int?>(null)
        private set
    var selectedFilterType by mutableStateOf(FilterType.DEFAULT)
        private set

    var genres by mutableStateOf<List<Genre>>(emptyList())
        private set
    /**
     * Round 13 — multi-select genre (union). The screen's country is
     * the endpoint's country id, not a filter; genre is the only
     * Explore filter here (plus sort). With exactly one genre the
     * poster endpoint narrows server-side; with 2+ the feed is
     * unfiltered by genre (id 0) and the union is applied client-side
     * by [ExploreFilters.matchesPoster] (see its KDoc).
     * [selectedGenreId] stays as a derived getter for existing readers.
     */
    var genreIds by mutableStateOf<Set<Int>>(emptySet())
        private set
    val selectedGenreId: Int get() = genreIds.singleOrNull() ?: 0
    private var genresJob: Job? = null

    fun loadGenres() {
        if (genres.isNotEmpty() || genresJob?.isActive == true) return
        genresJob = viewModelScope.launch {
            try {
                genres = genreRepository.getGenres()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Retain the all-genres option on failure.
            }
        }
    }

    fun selectGenre(id: Int) = selectGenreIds(singleOrEmpty(id))

    fun selectGenreIds(ids: Set<Int>) {
        // Round 85, item 1: drop the UI-removed genre (37) from
        // any stale/restored selection instead of filtering by it.
        val clean = GenreTranslations.sanitizeGenreIds(ids)
        if (genreIds != clean) {
            genreIds = clean
            // Round 65, item 2: keep previous posters visible while
            // reloading / under the inline error on failure.
            refresh()
        }
    }

    /**
     * Round 26 — streaming-platform filter (client-side union over
     * the description's network label line; see
     * [StreamingPlatforms] / [ExploreFilters.matchesPlatforms]).
     * Rides in the [ExploreFilters] built in [loadPosters], like the
     * genre union. Changing it restarts the feed from page 0.
     */
    var platformIds by mutableStateOf<Set<String>>(emptySet())
        private set

    fun selectPlatformIds(ids: Set<String>) {
        if (platformIds != ids) {
            platformIds = ids
            refresh()
        }
    }

    /**
     * Round 45 — actor filter (client-side union over the
     * description text; see [ExploreFilters.matchesActors] via
     * matchesPoster). Rides in the [ExploreFilters] built in
     * [loadPosters], like the platform union. Unlike Explore
     * Movies/Series there is no /api/search filmography switch
     * here: the country feed is the bounded set being browsed, so
     * the predicate narrows its loaded pages (sparse, like
     * platforms — paging keeps fetching raw pages per batch).
     */
    var actors by mutableStateOf<Set<String>>(emptySet())
        private set

    fun selectActors(names: Set<String>) {
        if (actors != names) {
            actors = names
            refresh()
        }
    }

    /** Round 59 item 10 — director filter, mirroring [actors]. */
    var directors by mutableStateOf<Set<String>>(emptySet())
        private set

    fun selectDirectors(names: Set<String>) {
        if (directors != names) {
            directors = names
            refresh()
        }
    }

    private var loadJob: Job? = null
    private var requestId = 0L
    private var failedPage = 0
    /** Round 69 — key of the in-flight load (see MoviesViewModel:
     * a new filter's load supersedes the old one instead of being
     * dropped by the cancelled job). */
    private var activeLoadKey: String? = null

    fun setCountryId(id: Int) {
        if (countryId != id) {
            countryId = id
            posters = emptyList()
            loadCountryName()
            refresh()
        }
    }

    fun selectFilterType(filterType: FilterType) {
        if (selectedFilterType != filterType) {
            selectedFilterType = filterType
            refresh()
        }
    }

    private fun loadCountryName() {
        viewModelScope.launch {
            try {
                val countries = countryRepository.getAllCountries()
                // Round 20: API country titles are Persian only —
                // localise for EN locale like the filter dropdowns
                // and the Search flag row.
                countryName = countries.find { it.id == countryId }?.title?.let {
                    CountryNames.displayCountry(
                        it, LanguageUtils.getSavedLanguage(getApplication())
                    )
                } ?: LanguageUtils.getLocalizedString(
                    getApplication(), R.string.country
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                countryName = LanguageUtils.getLocalizedString(
                    getApplication(), R.string.country
                )
            }
        }
    }

    fun loadPosters(page: Int = 0) {
        val country = countryId ?: return
        val sort = selectedFilterType
        val genre = selectedGenreId
        // Round 69: only an identical in-flight load is skipped; a
        // load for new filters cancels and supersedes the old one
        // (the old isActive guard dropped it — see MoviesViewModel).
        val loadKey = "$country:$sort:$genre:$genreIds:$platformIds:$actors:$directors:$page"
        if (loadJob?.isActive == true && activeLoadKey == loadKey) return
        loadJob?.cancel()
        val id = ++requestId
        activeLoadKey = loadKey
        // Round 13 — the genre union rides in `filters`: with 2+
        // genres the endpoint gets id 0 (all) and matchesPoster keeps
        // the union; with 0/1 genres the predicate stays out of the
        // way and the server-narrowed feed is used as before.
        // Round 26 — the platform union rides here too (client-side,
        // matchesPoster applies it for any non-empty selection).
        val filters = ExploreFilters(
            genreIds = genreIds, platformIds = platformIds, actors = actors,
            directors = directors
        )
        loadJob = viewModelScope.launch {
            if (page == 0) {
                isLoading = true
                canLoadMore = true
            } else isLoadingMore = true
            needsManualLoadMore = false
            errorMessage = null
            try {
                var batch = postersRepository.getPosterBatch(country, page, sort, genre, filters)
                // Round 69: auto-continue empty batches before the
                // empty state (see MoviesViewModel) — platform /
                // actor / director predicates here are sparse.
                var autoBatches = 0
                val autoStartMs = System.currentTimeMillis()
                while (batch.items.isEmpty() && batch.hasMore &&
                    autoBatches < MAX_AUTO_BATCHES &&
                    System.currentTimeMillis() - autoStartMs < MAX_AUTO_SCAN_MS
                ) {
                    autoBatches++
                    batch = postersRepository.getPosterBatch(
                        country, batch.nextPage, sort, genre, filters
                    )
                }
                if (id == requestId) {
                    val previous = if (page == 0) emptyList() else posters
                    val updated = (previous + batch.items).distinctBy { "${it.type}:${it.id}" }
                    posters = sortByYear(updated, { it.year }, sort)
                    currentPage = batch.nextPage - 1
                    canLoadMore = batch.hasMore
                    needsManualLoadMore = batch.hasMore && updated.size == previous.size
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                if (id == requestId) {
                    failedPage = page
                    errorMessage = LanguageUtils.getLocalizedString(
                        getApplication(), R.string.error_check_connection
                    )
                }
            } finally {
                if (id == requestId) {
                    isLoading = false
                    isLoadingMore = false
                    activeLoadKey = null
                }
            }
        }
    }

    companion object {
        /** Round 69 — empty batches auto-fetched before the empty
         * state is shown (see MoviesViewModel). */
        internal const val MAX_AUTO_BATCHES = 6

        /** Round 69 — wall-clock cap on the auto-continue scan, so
         * a genuinely near-empty sparse filter on a slow connection
         * settles on the empty state + manual load-more instead of
         * spinning for minutes. */
        internal const val MAX_AUTO_SCAN_MS = 60_000L
    }

    fun loadMorePosters() {
        if (!isLoading && !isLoadingMore && canLoadMore && errorMessage == null) {
            loadPosters(currentPage + 1)
        }
    }

    fun retry() { loadPosters(failedPage) }

    fun refresh() {
        loadJob?.cancel()
        failedPage = 0
        loadPosters(0)
    }
}
