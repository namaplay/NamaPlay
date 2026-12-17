package com.namaplay.app.ui.series

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.namaplay.app.R
import com.namaplay.app.data.model.Country
import com.namaplay.app.data.model.ExploreFilters
import com.namaplay.app.data.model.FilterType
import com.namaplay.app.data.model.sortByYear
import com.namaplay.app.data.model.singleOrEmpty
import com.namaplay.app.data.model.Genre
import com.namaplay.app.data.model.Series
import com.namaplay.app.data.model.SeriesStatusFilter
import com.namaplay.app.data.repository.CountryPostersRepository
import com.namaplay.app.data.repository.CountryRepository
import com.namaplay.app.data.repository.FilteredPage
import com.namaplay.app.data.repository.GenreRepository
import com.namaplay.app.data.repository.GenreTranslations
import com.namaplay.app.data.repository.SearchRepository
import com.namaplay.app.data.repository.SeriesRepository
import com.namaplay.app.utils.LanguageUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class SeriesViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = SeriesRepository(application)
    private val genreRepository = GenreRepository(application)
    private val countryRepository = CountryRepository(application)
    private val postersRepository = CountryPostersRepository(application)
    private val searchRepository = SearchRepository(application)
    
    var series by mutableStateOf<List<Series>>(emptyList())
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

    /** A bounded batch yielded no new items; offer an explicit next-batch action. */
    var needsManualLoadMore by mutableStateOf(false)
        private set
    
    var genres by mutableStateOf<List<Genre>>(emptyList())
        private set

    /** Country list for the country filter (cached in the repository;
     * dead duplicate id 37 skipped, duplicate titles de-duplicated). */
    var countries by mutableStateOf<List<Country>>(emptyList())
        private set

    /**
     * Round 12 — the single Explore filter state. Genre, country and
     * sort are server-side; year / min IMDb / language / series status
     * are client-side predicates (see [ExploreFilters]). Quality and
     * duration are movies-only and are not offered for series.
     * Round 13 — genre / country / language are multi-select sets and
     * year is a range: with exactly one country the poster endpoint
     * still serves the feed (see [loadSeries]); with 2+ countries (or
     * 2+ genres) the series endpoint serves it and the union is applied
     * client-side. [selectedGenreId] / [selectedFilterType] stay as
     * derived getters so existing readers (screens,
     * GenreResultsScreen) keep working.
     */
    var filters by mutableStateOf(ExploreFilters())
        private set
    val selectedGenreId: Int get() = filters.genreId
    val selectedFilterType: FilterType get() = filters.sort

    private var loadJob: Job? = null
    private var requestId = 0L
    private var failedPage = 0
    /** Round 69 — (filters, page) of the in-flight load (see
     * MoviesViewModel: a new filter's load supersedes the old one
     * instead of being dropped by the cancelled job). */
    private var activeLoadKey: Pair<ExploreFilters, Int>? = null

    init {
        loadGenres()
        loadCountries()
        loadSeries()
    }

    fun loadGenres() {
        viewModelScope.launch {
            try {
                genres = genreRepository.getGenres()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Round 65, item 2: auxiliary genre list — degrade
                // silently, keep any loaded list, never raise the
                // main feed's error (see MoviesViewModel).
            }
        }
    }

    fun loadCountries() {
        viewModelScope.launch {
            try {
                countries = countryRepository.getAllCountries()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Country filter degrades to "All Countries" only;
                // a list already loaded stays (round 65, item 2).
            }
        }
    }

    /** Any filter change restarts the feed from page 0. No-op when the
     * new state equals the current one. */
    fun updateFilters(newFilters: ExploreFilters) {
        // Round 85, item 1: drop the UI-removed genre (37) from
        // any stale/restored selection instead of filtering by it.
        val clean = newFilters.copy(
            genreIds = GenreTranslations.sanitizeGenreIds(newFilters.genreIds)
        )
        if (filters == clean) return
        filters = clean
        // Round 65, item 2: keep previous list visible while the
        // new filter loads / if it fails (see MoviesViewModel).
        refresh()
    }

    fun selectGenre(genreId: Int) =
        updateFilters(filters.copy(genreIds = singleOrEmpty(genreId)))

    /** Multi-select genre (union); empty = all genres. */
    fun selectGenres(genreIds: Set<Int>) = updateFilters(filters.copy(genreIds = genreIds))

    fun selectFilterType(filterType: FilterType) = updateFilters(filters.copy(sort = filterType))

    fun selectCountry(countryId: Int) =
        updateFilters(filters.copy(countryIds = singleOrEmpty(countryId)))

    /** Multi-select country (union); empty = all countries. */
    fun selectCountries(countryIds: Set<Int>) =
        updateFilters(filters.copy(countryIds = countryIds))

    /** Single year: a range where from == to. */
    fun selectYear(year: Int?) =
        updateFilters(filters.copy(yearFrom = year, yearTo = year))

    /** Year range, inclusive; either end null = open. */
    fun selectYearRange(yearFrom: Int?, yearTo: Int?) =
        updateFilters(filters.copy(yearFrom = yearFrom, yearTo = yearTo))

    fun selectMinImdb(minImdb: Double?) = updateFilters(filters.copy(minImdb = minImdb))

    fun selectLanguage(language: String?) =
        updateFilters(filters.copy(languages = language?.let { setOf(it) } ?: emptySet()))

    /** Multi-select language (union); empty = any language. */
    fun selectLanguages(languages: Set<String>) =
        updateFilters(filters.copy(languages = languages))

    /** Series status is series-only; the movies ViewModel has no such selector. */
    fun selectSeriesStatus(status: SeriesStatusFilter) =
        updateFilters(filters.copy(seriesStatus = status))

    /** Reset every filter (genre, country, sort, year, IMDb, language,
     * status) to the unfiltered feed. */
    /** Round 45 — multi-select actors (union); empty = any actor.
     * With actors selected the list comes from /api/search/<actor>
     * (see [loadSeries]), not the paged feed. */
    fun selectActors(actors: Set<String>) = updateFilters(filters.copy(actors = actors))

    /** Round 59 item 10 — multi-select directors (union), mirroring
     * [selectActors]; ANDs with actors when both are selected. */
    fun selectDirectors(directors: Set<String>) =
        updateFilters(filters.copy(directors = directors))

    fun clearFilters() = updateFilters(ExploreFilters())

    fun loadSeries(page: Int = 0) {
        // Round 69: only an identical in-flight load is skipped; a
        // load for new filters cancels and supersedes the old one
        // (the old isActive guard dropped it — see MoviesViewModel).
        if (loadJob?.isActive == true && activeLoadKey == (filters to page)) return
        loadJob?.cancel()
        val id = ++requestId
        // Capture the filter values before launching: reading them inside
        // the coroutine let a stale in-flight load use the NEW filter (or
        // finish after the new load and overwrite its sorted list), so a
        // sort change could visibly do nothing.
        val active = filters
        activeLoadKey = active to page
        loadJob = viewModelScope.launch {
            try {
                if (page == 0) {
                    isLoading = true
                    canLoadMore = true
                } else {
                    isLoadingMore = true
                }
                needsManualLoadMore = false
                errorMessage = null

                // A single-country filter switches the feed to the
                // poster endpoint (the only one that combines genre+
                // country server-side); only series-type items are kept,
                // still excluding Farsi-titled entries as the genre feed
                // does. With 2+ countries the poster endpoint cannot
                // serve the union (one country id per request), so the
                // series endpoint serves the feed and the country union
                // is applied client-side by ExploreFilters (see its
                // KDoc); the same holds for 2+ genres (genre id 0).
                // Otherwise the batched genre feed (getSeriesBatch) fills
                // each batch to minItems survivors across filter and
                // Farsi-title exclusions.
                // Round 45 — actor mode, as in MoviesViewModel: the
                // union of /api/search/<actor> filmographies (cap
                // 100 posters per actor, cached per session) is the
                // whole list, every other filter applied client-side
                // (applyToSearchResults), no paging. The Farsi-title
                // exclusion the series feed applies is kept here too.
                suspend fun fetchBatch(batchPage: Int): FilteredPage<Series> =
                    if (active.actors.isNotEmpty() || active.directors.isNotEmpty()) {
                        if (batchPage > 0) {
                            FilteredPage(emptyList(), batchPage + 1, false)
                        } else {
                            val posters = searchRepository.searchNames(active.actors + active.directors)
                                .filter {
                                    it.isSeries() &&
                                        LanguageUtils.shouldDisplayTitle(it.title)
                                }
                            FilteredPage(
                                active.applyToSearchResults(posters).map { it.toSeries() },
                                nextPage = 1, hasMore = false
                            )
                        }
                    } else if (active.countryIds.size == 1) {
                        val posters = postersRepository.getPosterBatch(
                            active.countryId, batchPage, active.sort, active.genreId, active
                        )
                        FilteredPage(
                            posters.items
                                .filter { it.isSeries() && LanguageUtils.shouldDisplayTitle(it.title) }
                                .map { it.toSeries() },
                            posters.nextPage, posters.hasMore
                        )
                    } else {
                        repository.getSeriesBatch(batchPage, active.genreId, active.sort, filters = active)
                    }
                var batch = fetchBatch(page)
                // Round 69: auto-continue empty batches before the
                // empty state (see MoviesViewModel).
                var autoBatches = 0
                val autoStartMs = System.currentTimeMillis()
                while (batch.items.isEmpty() && batch.hasMore &&
                    autoBatches < MAX_AUTO_BATCHES &&
                    System.currentTimeMillis() - autoStartMs < MAX_AUTO_SCAN_MS
                ) {
                    autoBatches++
                    batch = fetchBatch(batch.nextPage)
                }

                if (id == requestId) {
                    val previous = if (page == 0) emptyList() else series
                    val updated = (previous + batch.items).distinctBy { it.id }
                    series = sortByYear(updated, { it.year }, active.sort)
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

    fun loadMoreSeries() {
        if (!isLoading && !isLoadingMore && canLoadMore && errorMessage == null) {
            loadSeries(currentPage + 1)
        }
    }

    fun retry() {
        loadSeries(failedPage)
    }

    fun refresh() {
        loadJob?.cancel()
        failedPage = 0
        loadSeries(0)
    }
}
