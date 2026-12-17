package com.namaplay.app.ui.movies

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.namaplay.app.R
import com.namaplay.app.data.model.Country
import com.namaplay.app.data.model.DurationFilter
import com.namaplay.app.data.model.ExploreFilters
import com.namaplay.app.data.model.FilterType
import com.namaplay.app.data.model.sortByYear
import com.namaplay.app.data.model.singleOrEmpty
import com.namaplay.app.data.model.Genre
import com.namaplay.app.data.model.Movie
import com.namaplay.app.data.model.QualityFilter
import com.namaplay.app.data.repository.CountryPostersRepository
import com.namaplay.app.data.repository.CountryRepository
import com.namaplay.app.data.repository.FilteredPage
import com.namaplay.app.data.repository.GenreRepository
import com.namaplay.app.data.repository.GenreTranslations
import com.namaplay.app.data.repository.MovieRepository
import com.namaplay.app.data.repository.SearchRepository
import com.namaplay.app.utils.LanguageUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class MoviesViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MovieRepository(application)
    private val genreRepository = GenreRepository(application)
    private val countryRepository = CountryRepository(application)
    private val postersRepository = CountryPostersRepository(application)
    private val searchRepository = SearchRepository(application)

    var movies by mutableStateOf<List<Movie>>(emptyList())
        private set
    var isLoading by mutableStateOf(false)
        private set
    var isLoadingMore by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    /** Last raw API page fetched (not the page that happened to contain a survivor). */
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
     * sort are server-side; year / min IMDb / quality / language /
     * duration are client-side predicates (see [ExploreFilters]).
     * Round 13 — genre / country / language are multi-select sets and
     * year is a range: with exactly one country the poster endpoint
     * still serves the feed (see [loadMovies]); with 2+ countries (or
     * 2+ genres) the movie endpoint serves it and the union is applied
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
    /** Round 69 — (filters, page) of the in-flight load, so a
     * duplicate request for the same load is skipped but a load for
     * NEW filters supersedes (cancels) the old one instead of being
     * dropped by it. */
    private var activeLoadKey: Pair<ExploreFilters, Int>? = null

    init {
        loadGenres()
        loadCountries()
        loadMovies()
    }

    fun loadGenres() {
        viewModelScope.launch {
            try {
                genres = genreRepository.getGenres()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Round 65, item 2: the genre list is auxiliary. Its
                // failure degrades the filter to "All Genres" (a list
                // already loaded stays); it must not raise the main
                // feed's error over good content, or as a full error
                // screen while the feed itself is still loading.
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
        // Round 65, item 2: keep the previous list visible while
        // the new filter loads (and under the inline error if it
        // fails) instead of wiping to spinner/full error screen.
        // Page 0 success replaces it wholesale.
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

    fun selectQuality(quality: QualityFilter) = updateFilters(filters.copy(quality = quality))

    fun selectLanguage(language: String?) =
        updateFilters(filters.copy(languages = language?.let { setOf(it) } ?: emptySet()))

    /** Multi-select language (union); empty = any language. */
    fun selectLanguages(languages: Set<String>) =
        updateFilters(filters.copy(languages = languages))

    /** Duration is movies-only; the series ViewModel has no such selector. */
    fun selectDuration(duration: DurationFilter) = updateFilters(filters.copy(duration = duration))

    /** Reset every filter (genre, country, sort, year, IMDb, quality,
     * language, duration) to the unfiltered feed. */
    /** Round 45 — multi-select actors (union); empty = any actor.
     * With actors selected the list comes from /api/search/<actor>
     * (see [loadMovies]), not the paged feed. */
    fun selectActors(actors: Set<String>) = updateFilters(filters.copy(actors = actors))

    /** Round 59 item 10 — multi-select directors (union), mirroring
     * [selectActors]; ANDs with actors when both are selected. */
    fun selectDirectors(directors: Set<String>) =
        updateFilters(filters.copy(directors = directors))

    fun clearFilters() = updateFilters(ExploreFilters())

    fun loadMovies(page: Int = 0) {
        // Round 69: the old guard (`if (loadJob?.isActive) return`)
        // dropped the NEW filter's load whenever the previous load
        // was still in flight — refresh() cancels the old job and
        // immediately calls loadMovies(0), but a cancelled job stays
        // "active" until its network call unwinds, so the new load
        // never started and the screen kept the old (or empty) list
        // with «نتیجه‌ای یافت نشد». Multi-select sheets toggle
        // filters in quick succession, making this likely. Now only
        // an identical in-flight load is skipped; a different one
        // cancels and supersedes it (requestId still guards writes).
        if (loadJob?.isActive == true && activeLoadKey == (filters to page)) return
        loadJob?.cancel()
        val id = ++requestId
        // Capture the filter values before launching: reading them inside
        // the coroutine let a stale in-flight load use the NEW filter (or
        // finish after the new load and overwrite its list), so a filter
        // change could visibly do nothing.
        val active = filters
        activeLoadKey = active to page
        loadJob = viewModelScope.launch {
            if (page == 0) {
                isLoading = true
                canLoadMore = true
            } else isLoadingMore = true
            needsManualLoadMore = false
            errorMessage = null
            try {
                // A single-country filter switches the feed to the
                // poster endpoint (the only one that combines genre+
                // country server-side); only movie-type items are kept.
                // With 2+ countries the poster endpoint cannot serve
                // the union (one country id per request), so the movie
                // endpoint serves the feed and the country union is
                // applied client-side by ExploreFilters (see its KDoc);
                // the same holds for 2+ genres (genre id 0 = all).
                // Round 45 — actor mode: an actor appears in a tiny
                // fraction of feed pages, so paging the feed would
                // yield empty batches for a long scroll. Instead the
                // union of /api/search/<actor> filmographies (cap
                // 100 posters per actor, cached per session) is the
                // whole list, with every other filter applied
                // client-side exactly as in Home search
                // (applyToSearchResults: genre/country unions at any
                // size, year/IMDb/quality/language/duration/platform
                // predicates, client-side sort). No paging: one
                // complete batch, hasMore = false.
                suspend fun fetchBatch(batchPage: Int): FilteredPage<Movie> =
                    if (active.actors.isNotEmpty() || active.directors.isNotEmpty()) {
                        if (batchPage > 0) {
                            FilteredPage(emptyList(), batchPage + 1, false)
                        } else {
                            val posters = searchRepository.searchNames(active.actors + active.directors)
                                .filter { it.isMovie() }
                            FilteredPage(
                                active.applyToSearchResults(posters).map { it.toMovie() },
                                nextPage = 1, hasMore = false
                            )
                        }
                    } else if (active.countryIds.size == 1) {
                        val posters = postersRepository.getPosterBatch(
                            active.countryId, batchPage, active.sort, active.genreId, active
                        )
                        FilteredPage(
                            posters.items.filter { it.isMovie() }.map { it.toMovie() },
                            posters.nextPage, posters.hasMore
                        )
                    } else {
                        repository.getMovieBatch(batchPage, active.genreId, active.sort, filters = active)
                    }
                var batch = fetchBatch(page)
                // Round 69: an empty batch with more feed behind it
                // is not «no results» — sparse client-side filters
                // (and the single-country type split above) can
                // legitimately yield zero survivors from one batch
                // while matches sit deeper. Auto-continue through
                // up to MAX_AUTO_BATCHES batches (each already scans
                // up to 30 raw pages with filters active) before
                // settling on the empty state + manual load-more.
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
                    val previous = if (page == 0) emptyList() else movies
                    val updated = (previous + batch.items).distinctBy { it.id }
                    movies = sortByYear(updated, { it.year }, active.sort)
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
         * state is shown (see loadMovies). */
        internal const val MAX_AUTO_BATCHES = 6

        /** Round 69 — wall-clock cap on the auto-continue scan, so
         * a genuinely near-empty sparse filter on a slow connection
         * settles on the empty state + manual load-more instead of
         * spinning for minutes. */
        internal const val MAX_AUTO_SCAN_MS = 60_000L
    }

    fun loadMoreMovies() {
        if (!isLoading && !isLoadingMore && canLoadMore && errorMessage == null) {
            loadMovies(currentPage + 1)
        }
    }

    fun retry() { loadMovies(failedPage) }

    fun refresh() {
        loadJob?.cancel()
        failedPage = 0
        loadMovies(0)
    }
}
