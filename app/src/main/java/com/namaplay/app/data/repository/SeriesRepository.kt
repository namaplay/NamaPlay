package com.namaplay.app.data.repository

import android.content.Context

import com.namaplay.app.data.model.Country
import com.namaplay.app.data.model.ExploreFilters
import com.namaplay.app.data.model.FilterType
import com.namaplay.app.data.model.Genre
import com.namaplay.app.data.model.Series
import com.namaplay.app.utils.LanguageUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class SeriesRepository(context: Context) : BaseRepository(context) {
    private val BASE_URL = "${com.namaplay.app.data.model.ServerSettings.DEFAULT_SERVER_1}/api/serie/by/filtres"

    /** Oldest-first paging state, per genre — see MovieRepository: the
     * `year` feed has no ascending endpoint, so OLDEST starts at the
     * feed's last raw page and walks down. Shared by the single-page
     * [getOldestSeries] and the batched [getOldestSeriesBatch] paths. */
    private val oldestLastPageByGenre = java.util.concurrent.ConcurrentHashMap<Int, Int>()
    private val oldestCursorByGenre = java.util.concurrent.ConcurrentHashMap<Int, Int>()

    /** Round 69 — cached year-seek boundary pages per "genre:bound"
     * (see MovieRepository / [findFirstPageWithMinYearAtMost]). */
    private val yearSeekByGenreBound = java.util.concurrent.ConcurrentHashMap<String, Int>()

    private suspend fun yearSeekPage(genreId: Int, boundYear: Int): Int {
        val key = "$genreId:$boundYear"
        yearSeekByGenreBound[key]?.let { return it }
        return findFirstPageWithMinYearAtMost(
            boundYear,
            fetchPage = { rawPage -> fetchSeriesPage(rawPage, genreId, FilterType.BY_YEAR) },
            yearOf = { it.year }
        ).also { yearSeekByGenreBound[key] = it }
    }

    suspend fun getSeries(page: Int = 0, genreId: Int = 0, filterType: FilterType = FilterType.DEFAULT): List<Series> {
        return withContext(Dispatchers.IO) {
            try {
                if (filterType == FilterType.OLDEST) getOldestSeries(page, genreId)
                else fetchSeriesPage(page, genreId, filterType).items
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                throw Exception("Error fetching series: ${e.message}")
            }
        }
    }

    /**
     * Round 12 — batched series fetch, mirroring
     * [MovieRepository.getMovieBatch]: up to [minItems] survivors per
     * batch, so a client-side filter (or a page of Farsi-titled entries)
     * cannot end paging with an empty batch. The Farsi-title exclusion
     * the SeriesViewModel used to apply after the fetch now lives here
     * inside the batch loop, so it counts towards [minItems] exactly
     * like the movie ad filter; [filters] adds the Explore predicates
     * (year / min IMDb / language / series status).
     */
    suspend fun getSeriesBatch(page: Int = 0, genreId: Int = 0,
                               filterType: FilterType = FilterType.DEFAULT,
                               minItems: Int = 20,
                               filters: ExploreFilters = ExploreFilters()): FilteredPage<Series> =
        withContext(Dispatchers.IO) {
            try {
                // Round 70 item 4: multi-genre/collection union of
                // per-genre server feeds (see MovieRepository).
                if (filters.genreIds.size > 1) {
                    return@withContext getUnionSeriesBatch(page, filterType, minItems, filters)
                }
                if (filterType == FilterType.OLDEST)
                    return@withContext getOldestSeriesBatch(page, genreId, minItems, filters)
                // Round 69: effective feed + year seek + deeper
                // client-filter batches (see MovieRepository).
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
                    fetchPage = { nextPage -> fetchSeriesPage(nextPage, genreId, effective) },
                    isExcluded = {
                        !LanguageUtils.shouldDisplayTitle(it.title) ||
                            !filters.matchesSeries(it)
                    },
                    stopWhen = filterStopWhen(filters, effective, { it.year }, { it.imdb })
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                throw IOException("Error fetching series", e)
            }
        }

    /** Batched OLDEST path (see [getOldestSeries]): starts at the feed's
     * last raw page and walks down, applying the same exclusions. */
    private suspend fun getOldestSeriesBatch(page: Int, genreId: Int, minItems: Int,
                                             filters: ExploreFilters): FilteredPage<Series> {
        val lastPage = oldestLastPageByGenre[genreId]
            ?: findLastPage { rawPage -> fetchSeriesPage(rawPage, genreId, FilterType.OLDEST) }
                .also { if (it >= 0) oldestLastPageByGenre[genreId] = it }
        if (lastPage < 0) return FilteredPage(emptyList(), page + 1, false)
        // Round 69: year-bound seek start (see MovieRepository).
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
            fetchPage = { rawPage -> fetchSeriesPage(rawPage, genreId, FilterType.OLDEST) },
            isExcluded = {
                !LanguageUtils.shouldDisplayTitle(it.title) ||
                    !filters.matchesSeries(it)
            },
            // Descending walk: the feed passes the target year upwards.
            stopWhen = yearStopWhen(filters, FilterType.OLDEST, { it.year }, descending = true)
        )
        oldestCursorByGenre[genreId] = batch.nextPage
        return FilteredPage(batch.items, nextPage = page + 1, hasMore = batch.hasMore)
    }

    /** Round 70 item 4 — per-feed cursors for multi-genre unions. */
    private val unionCursors = UnionCursorStore()

    private suspend fun getUnionSeriesBatch(
        page: Int, filterType: FilterType, minItems: Int, filters: ExploreFilters
    ): FilteredPage<Series> {
        val genreIds = filters.genreIds.sorted()
        val effective = filters.effectiveFeedSort(filterType)
        val descending = filterType == FilterType.OLDEST
        val predicate = filters.copy(genreIds = emptySet())
        return unionCursors.batch(
            key = "serie:${genreIds.joinToString(",")}:$effective:" +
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
                                            fetchSeriesPage(rawPage, genreId, FilterType.OLDEST)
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
                val feed: suspend (Int) -> FeedPage<Series> =
                    { rawPage -> fetchSeriesPage(rawPage, genreId, effective) }
                feed
            },
            idOf = { it.id },
            isExcluded = {
                !LanguageUtils.shouldDisplayTitle(it.title) ||
                    !predicate.matchesSeries(it)
            }
        )
    }

    private suspend fun fetchSeriesPage(page: Int, genreId: Int, filterType: FilterType): FeedPage<Series> {
        val url = buildUrl(BASE_URL, genreId, filterType, page)
        val jsonData = executeRequest(url) { Request.Builder().url(it).build() }
        return parseSeries(jsonData)
    }

    /**
     * OLDEST: fetch from the END of the `year` feed backwards, one raw
     * page per call (matching this repository's paging rhythm). Sorting
     * only the loaded pages could never show an old item first: the
     * `year` feed is newest-first and its first pages are all 2026
     * (verified live 2026-12-06), so sortByYear() on page 0 was a no-op
     * in both directions.
     */
    private suspend fun getOldestSeries(page: Int, genreId: Int): List<Series> {
        val lastPage = oldestLastPageByGenre[genreId]
            ?: findLastPage { rawPage -> fetchSeriesPage(rawPage, genreId, FilterType.OLDEST) }
                .also { if (it >= 0) oldestLastPageByGenre[genreId] = it }
        if (lastPage < 0) return emptyList()
        val startRaw = if (page == 0) lastPage else oldestCursorByGenre[genreId] ?: lastPage
        if (startRaw < 0) return emptyList()
        val batch = fetchSeriesPage(startRaw, genreId, FilterType.OLDEST)
        oldestCursorByGenre[genreId] = startRaw - 1
        return batch.items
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
    
    private fun parseSeries(jsonData: String): FeedPage<Series> {
        val seriesList = mutableListOf<Series>()
        val jsonArray = JSONArray(jsonData)
        
        for (i in 0 until jsonArray.length()) {
            try {
                val seriesObj = jsonArray.getJSONObject(i)
                val series = parseSeriesItem(seriesObj)
                seriesList.add(series)
            } catch (e: Exception) {
                // Skip items that fail to parse
                continue
            }
        }
        
        // Only the feed's own end marker (an empty raw page), not an empty
        // parsed result, ends paging — a page of unparseable items is not
        // the end of the feed.
        return FeedPage(seriesList, hasMore = jsonArray.length() > 0)
    }
    
    private fun parseSeriesItem(seriesObj: JSONObject): Series {
        return Series(
            id = seriesObj.optInt("id", 0),
            type = seriesObj.optString("type", ""),
            title = seriesObj.optString("title", "Unknown Title"),
            description = seriesObj.optString("description", ""),
            year = seriesObj.optInt("year", 0),
            imdb = seriesObj.optDouble("imdb", 0.0),
            rating = seriesObj.optDouble("rating", 0.0),
            duration = parseDuration(seriesObj),
            image = seriesObj.optString("image", ""),
            cover = seriesObj.optString("cover", ""),
            genres = try {
                parseGenres(seriesObj.getJSONArray("genres"))
            } catch (e: Exception) {
                emptyList()
            },
            country = try {
                parseCountries(seriesObj.getJSONArray("country"))
            } catch (e: Exception) {
                emptyList()
            },
            votes = parseVotes(seriesObj),
            faTitle = parseFaTitle(seriesObj.optString("description", ""))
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
