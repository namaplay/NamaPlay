package com.namaplay.app.data.repository

import android.content.Context

import com.namaplay.app.data.model.Country
import com.namaplay.app.data.model.ExploreFilters
import com.namaplay.app.data.model.FilterType
import com.namaplay.app.data.model.Genre
import com.namaplay.app.data.model.Movie
import com.namaplay.app.data.model.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

class MovieRepository(context: Context) : BaseRepository(context) {
    private val BASE_URL = "${com.namaplay.app.data.model.ServerSettings.DEFAULT_SERVER_1}/api/movie/by/filtres"

    /** Oldest-first paging state, per genre: the `year` feed has no
     * ascending endpoint, so OLDEST starts at the feed's last raw page
     * ([findLastPage]) and walks down. The last page is cached per genre
     * for the session; the cursor is the next raw page to fetch. Only the
     * OLDEST path touches this state, and only on a successful batch, so a
     * failed page can be retried from the same raw cursor. */
    private val oldestLastPageByGenre = java.util.concurrent.ConcurrentHashMap<Int, Int>()
    private val oldestCursorByGenre = java.util.concurrent.ConcurrentHashMap<Int, Int>()

    /** Round 69 — cached year-seek boundary pages per "genre:bound"
     * (see [findFirstPageWithMinYearAtMost]); the feed only grows at
     * the front, so a cached boundary stays within a page or two of
     * exact for the session and the predicate filters any spill. */
    private val yearSeekByGenreBound = java.util.concurrent.ConcurrentHashMap<String, Int>()

    private suspend fun yearSeekPage(genreId: Int, boundYear: Int): Int {
        val key = "$genreId:$boundYear"
        yearSeekByGenreBound[key]?.let { return it }
        return findFirstPageWithMinYearAtMost(
            boundYear,
            fetchPage = { rawPage -> fetchMoviePage(rawPage, genreId, FilterType.BY_YEAR) },
            yearOf = { it.year }
        ).also { yearSeekByGenreBound[key] = it }
    }

    /** Banner callers need a list; the repository still filters it before returning. */
    suspend fun getMovies(page: Int = 0, genreId: Int = 0,
                          filterType: FilterType = FilterType.DEFAULT): List<Movie> =
        getMovieBatch(page, genreId, filterType, minItems = 5).items

    /** Retain the raw paging cursor even when an entire page contains ads.
     * Round 12 — [filters] applies the client-side Explore predicates
     * (year / min IMDb / quality / language / duration) inside the batch
     * loop, so a batch keeps fetching raw pages until it holds [minItems]
     * survivors (or the feed ends); on a year-ordered feed a year filter
     * also stops the feed once it passes the target year. Genre, country
     * and sort stay server-side (see [ExploreFilters]). */
    suspend fun getMovieBatch(page: Int = 0, genreId: Int = 0,
                              filterType: FilterType = FilterType.DEFAULT,
                              minItems: Int = 20,
                              filters: ExploreFilters = ExploreFilters()): FilteredPage<Movie> = withContext(Dispatchers.IO) {
        try {
            // Round 70 item 4: 2+ genres/collections union their own
            // server feeds (see UnionCursorStore) instead of
            // client-scanning the unfiltered feed, where collection
            // membership is too sparse to ever surface.
            if (filters.genreIds.size > 1) {
                return@withContext getUnionMovieBatch(page, filterType, minItems, filters)
            }
            if (filterType == FilterType.OLDEST) return@withContext getOldestMovieBatch(page, genreId, minItems, filters)
            // Round 69: a year range / min-IMDb under DEFAULT fetches
            // the year/IMDb feed instead of filtering the created
            // feed (see ExploreFilters.effectiveFeedSort), a bounded
            // year range seeks straight to its boundary page, and a
            // client-side-filter batch scans deeper (30 raw pages).
            val effective = filters.effectiveFeedSort(filterType)
            val startPage = if (page == 0 && effective == FilterType.BY_YEAR &&
                filters.yearTo != null
            ) {
                val seek = yearSeekPage(genreId, filters.yearTo)
                if (seek < 0) return@withContext FilteredPage(emptyList(), 1, false)
                seek
            } else {
                page
            }
            fetchFilteredPages(
                startPage = startPage, minItems = minItems,
                maxRequests = filterBatchMaxRequests(filters),
                fetchPage = { nextPage -> fetchMoviePage(nextPage, genreId, effective) },
                isExcluded = { isPromotional(it) || !filters.matchesMovie(it) },
                onExcluded = { if (isPromotional(it)) logSkippedPromotionalTitle(it.title) },
                stopWhen = filterStopWhen(filters, effective, { it.year }, { it.imdb })
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            throw IOException("Error fetching movies", e)
        }
    }

    /** Round 70 item 4 — per-feed cursors for multi-genre unions. */
    private val unionCursors = UnionCursorStore()

    private suspend fun getUnionMovieBatch(
        page: Int, filterType: FilterType, minItems: Int, filters: ExploreFilters
    ): FilteredPage<Movie> {
        val genreIds = filters.genreIds.sorted()
        val effective = filters.effectiveFeedSort(filterType)
        val descending = filterType == FilterType.OLDEST
        // Genre union is server-narrowed per feed; every other
        // predicate still applies client-side.
        val predicate = filters.copy(genreIds = emptySet())
        return unionCursors.batch(
            key = "movie:${genreIds.joinToString(",")}:$effective:" +
                "${filters.yearFrom}:${filters.yearTo}",
            logicalPage = page,
            descending = descending,
            minItems = minItems,
            maxRequests = filterBatchMaxRequests(filters),
            startPages = {
                kotlinx.coroutines.coroutineScope {
                    genreIds.map { genreId ->
                        async {
                            when {
                                descending -> {
                                    val last = oldestLastPageByGenre[genreId]
                                        ?: findLastPage { rawPage ->
                                            fetchMoviePage(rawPage, genreId, FilterType.OLDEST)
                                        }.also {
                                            if (it >= 0) oldestLastPageByGenre[genreId] = it
                                        }
                                    val seek = when {
                                        filters.yearTo != null ->
                                            yearSeekPage(genreId, filters.yearTo)
                                        filters.yearFrom != null ->
                                            yearSeekPage(genreId, filters.yearFrom - 1)
                                        else -> null
                                    }
                                    when {
                                        last < 0 || (seek != null && seek < 0) -> -1
                                        seek != null -> minOf(seek, last)
                                        else -> last
                                    }
                                }
                                effective == FilterType.BY_YEAR && filters.yearTo != null ->
                                    yearSeekPage(genreId, filters.yearTo)
                                else -> 0
                            }
                        }
                    }.awaitAll().toIntArray()
                }
            },
            feeds = genreIds.map { genreId ->
                val feed: suspend (Int) -> FeedPage<Movie> =
                    { rawPage -> fetchMoviePage(rawPage, genreId, effective) }
                feed
            },
            idOf = { it.id },
            isExcluded = { isPromotional(it) || !predicate.matchesMovie(it) },
            onExcluded = { if (isPromotional(it)) logSkippedPromotionalTitle(it.title) }
        )
    }

    private suspend fun fetchMoviePage(page: Int, genreId: Int, filterType: FilterType): FeedPage<Movie> {
        val url = buildUrl(BASE_URL, genreId, filterType, page)
        return parseMovies(executeRequest(url) { Request.Builder().url(it).build() })
    }

    /**
     * OLDEST: fetch from the END of the `year` feed backwards.
     *
     * Sorting only the loaded pages could never show an old item first:
     * the `year` feed is newest-first and its first ~11 pages are all
     * 2026 (verified live 2026-12-06), so sortByYear() on page 0 was a
     * no-op in both directions. [page] is the caller's logical page
     * (0-based); the raw cursor is tracked here because one logical batch
     * can consume a variable number of raw pages (ad filtering).
     */
    private suspend fun getOldestMovieBatch(page: Int, genreId: Int, minItems: Int,
                                           filters: ExploreFilters = ExploreFilters()): FilteredPage<Movie> {
        val lastPage = oldestLastPageByGenre[genreId]
            ?: findLastPage { rawPage -> fetchMoviePage(rawPage, genreId, FilterType.OLDEST) }
                .also { if (it >= 0) oldestLastPageByGenre[genreId] = it }
        if (lastPage < 0) return FilteredPage(emptyList(), page + 1, false)
        // Round 69: with a year bound the descending walk starts at
        // the range's boundary page instead of the feed's end —
        // otherwise OLDEST + year 2020 pages through every older
        // year first (hundreds of raw pages of non-matches). The
        // boundary for yearTo is the first page that can contain
        // year <= yearTo; for a from-only range it is the first page
        // that can contain year < yearFrom (its older items are
        // filtered by the predicate, newer pages all match).
        val seekStart = if (page == 0) {
            when {
                filters.yearTo != null -> yearSeekPage(genreId, filters.yearTo)
                filters.yearFrom != null -> yearSeekPage(genreId, filters.yearFrom - 1)
                else -> null
            }
        } else {
            null
        }
        if (seekStart != null && seekStart < 0) {
            return FilteredPage(emptyList(), page + 1, false)
        }
        val startRaw = when {
            page > 0 -> oldestCursorByGenre[genreId] ?: lastPage
            seekStart != null -> minOf(seekStart, lastPage)
            else -> lastPage
        }
        val batch = fetchFilteredPagesDescending(
            startPage = startRaw, minItems = minItems,
            maxRequests = filterBatchMaxRequests(filters),
            fetchPage = { rawPage -> fetchMoviePage(rawPage, genreId, FilterType.OLDEST) },
            isExcluded = { isPromotional(it) || !filters.matchesMovie(it) },
            onExcluded = { if (isPromotional(it)) logSkippedPromotionalTitle(it.title) },
            // Descending walk: the feed passes the target year upwards.
            stopWhen = yearStopWhen(filters, FilterType.OLDEST, { it.year }, descending = true)
        )
        oldestCursorByGenre[genreId] = batch.nextPage
        return FilteredPage(batch.items, nextPage = page + 1, hasMore = batch.hasMore)
    }

    private fun buildUrl(baseUrl: String, genreId: Int, filterType: FilterType, page: Int): String {
        return when (filterType) {
            FilterType.DEFAULT -> "$baseUrl/$genreId/created/$page/$API_KEY"
            FilterType.BY_YEAR -> "$baseUrl/$genreId/year/$page/$API_KEY"
            FilterType.BY_IMDB -> "$baseUrl/$genreId/imdb/$page/$API_KEY"
            // No ascending-year feed exists: NEWEST/OLDEST both use the
            // newest-first `year` feed. NEWEST is that feed in order;
            // OLDEST pages it from the last raw page backwards (see the
            // getOldest*Batch path), then the ViewModel orders the items.
            FilterType.NEWEST, FilterType.OLDEST -> "$baseUrl/$genreId/year/$page/$API_KEY"
        }
    }
    
    private fun parseMovies(jsonData: String): FeedPage<Movie> {
        val movies = mutableListOf<Movie>()
        val jsonArray = JSONArray(jsonData)

        for (i in 0 until jsonArray.length()) {
            try {
                movies.add(parseMovie(jsonArray.getJSONObject(i)))
            } catch (_: Exception) {
                // An invalid entry does not imply the API has run out of pages.
            }
        }
        return FeedPage(movies, hasMore = jsonArray.length() > 0)
    }
    
    private fun parseMovie(movieObj: JSONObject): Movie {
        val description = movieObj.optString("description", "")
        return Movie(
            id = movieObj.optInt("id", 0),
            type = movieObj.optString("type", ""),
            title = movieObj.optString("title", "Unknown Title"),
            description = description,
            year = movieObj.optInt("year", 0),
            imdb = movieObj.optDouble("imdb", 0.0),
            rating = movieObj.optDouble("rating", 0.0),
            duration = parseDuration(movieObj),
            image = movieObj.optString("image", ""),
            cover = movieObj.optString("cover", ""),
            genres = try {
                parseGenres(movieObj.getJSONArray("genres"))
            } catch (e: Exception) {
                emptyList()
            },
            sources = try {
                // Round 13: sizes from the description's "حجم:" line
                // (see parseDescriptionQualitySizePairs); sources with no
                // confidently matched size keep whatever the API sent.
                parseSources(movieObj.getJSONArray("sources"))
                    .withDescriptionSizes(description)
            } catch (e: Exception) {
                emptyList()
            },
            country = try {
                parseCountries(movieObj.getJSONArray("country"))
            } catch (e: Exception) {
                emptyList()
            },
            votes = parseVotes(movieObj),
            faTitle = parseFaTitle(description)
        )
    }

    private fun parseGenres(genresArray: JSONArray): List<Genre> {
        val genres = mutableListOf<Genre>()
        for (i in 0 until genresArray.length()) {
            try {
                val genreObj = genresArray.getJSONObject(i)
                genres.add(
                    Genre(
                        id = genreObj.optInt("id", 0),
                        title = genreObj.optString("title", "Unknown")
                    )
                )
            } catch (e: Exception) {
                // Skip genres that fail to parse
                continue
            }
        }
        return genres
    }
    
    private fun parseSources(sourcesArray: JSONArray): List<Source> {
        val sources = mutableListOf<Source>()
        for (i in 0 until sourcesArray.length()) {
            try {
                val sourceObj = sourcesArray.getJSONObject(i)
                sources.add(MediaSourceParser.parse(sourceObj))
            } catch (e: Exception) {
                // Skip sources that fail to parse
                continue
            }
        }
        return sources
    }
    
    private fun parseCountries(countriesArray: JSONArray): List<Country> {
        val countries = mutableListOf<Country>()
        for (i in 0 until countriesArray.length()) {
            try {
                val countryObj = countriesArray.getJSONObject(i)
                countries.add(
                    Country(
                        id = countryObj.optInt("id", 0),
                        title = countryObj.optString("title", "Unknown"),
                        image = countryObj.optString("image", "")
                    )
                )
            } catch (e: Exception) {
                // Skip countries that fail to parse
                continue
            }
        }
        return countries
    }
}
