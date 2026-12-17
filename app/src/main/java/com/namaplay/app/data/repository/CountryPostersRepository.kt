package com.namaplay.app.data.repository

import android.content.Context

import com.namaplay.app.data.model.ExploreFilters
import com.namaplay.app.data.model.FilterType
import com.namaplay.app.data.model.Poster
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

class CountryPostersRepository(context: Context) : BaseRepository(context) {
    private val BASE_URL = "${com.namaplay.app.data.model.ServerSettings.DEFAULT_SERVER_1}/api/poster/by/filtres"

    /** Oldest-first paging state, per (country, genre) — see
     * MovieRepository: the `year` feed has no ascending endpoint, so
     * OLDEST starts at the feed's last raw page and walks down. */
    private val oldestLastPageByFeed = java.util.concurrent.ConcurrentHashMap<String, Int>()
    private val oldestCursorByFeed = java.util.concurrent.ConcurrentHashMap<String, Int>()

    private fun oldestFeedKey(countryId: Int, genreId: Int) = "$countryId:$genreId"

    /** Round 69 — cached year-seek boundary pages per
     * "country:genre:bound" (see [findFirstPageWithMinYearAtMost]). */
    private val yearSeekByFeedBound = java.util.concurrent.ConcurrentHashMap<String, Int>()

    private suspend fun yearSeekPage(countryId: Int, genreId: Int, boundYear: Int): Int {
        val key = "$countryId:$genreId:$boundYear"
        yearSeekByFeedBound[key]?.let { return it }
        return findFirstPageWithMinYearAtMost(
            boundYear,
            fetchPage = { rawPage ->
                fetchPosterPage(countryId, rawPage, FilterType.BY_YEAR, genreId)
            },
            yearOf = { it.year }
        ).also { yearSeekByFeedBound[key] = it }
    }

    suspend fun getPostersByCountry(countryId: Int, page: Int = 0,
                                    filterType: FilterType = FilterType.DEFAULT,
                                    filters: ExploreFilters = ExploreFilters()): List<Poster> =
        getPosterBatch(countryId, page, filterType, filters = filters).items

    /**
     * Round 12 — [filters] applies the client-side Explore predicates
     * inside the batch loop (see MovieRepository): year / min IMDb /
     * quality / language / status / duration via
     * [ExploreFilters.matchesPoster]. Genre + country + sort stay
     * server-side on the poster endpoint; the mixed movie+series items
     * are split by `type` by the caller.
     */
    suspend fun getPosterBatch(countryId: Int, page: Int = 0,
                               filterType: FilterType = FilterType.DEFAULT,
                               genreId: Int = 0,
                               filters: ExploreFilters = ExploreFilters()): FilteredPage<Poster> =
        withContext(Dispatchers.IO) {
            try {
                // Round 70 item 4: multi-genre/collection union of
                // per-genre poster feeds for this country (see
                // MovieRepository / UnionCursorStore).
                if (filters.genreIds.size > 1) {
                    return@withContext getUnionPosterBatch(countryId, page, filterType, filters)
                }
                if (filterType == FilterType.OLDEST)
                    return@withContext getOldestPosterBatch(countryId, page, genreId, filters)
                // Round 69: effective feed + year seek + deeper
                // client-filter batches (see MovieRepository). This
                // is also the single-country Explore feed, where the
                // caller splits posters by type afterwards — the
                // ViewModels auto-continue empty post-split batches.
                val effective = filters.effectiveFeedSort(filterType)
                val startPage = if (page == 0 && effective == FilterType.BY_YEAR &&
                    filters.yearTo != null
                ) {
                    val seek = yearSeekPage(countryId, genreId, filters.yearTo)
                    if (seek < 0) return@withContext FilteredPage(emptyList(), 1, false)
                    seek
                } else {
                    page
                }
                fetchFilteredPages(
                    startPage = startPage,
                    maxRequests = filterBatchMaxRequests(filters),
                    fetchPage = { nextPage -> fetchPosterPage(countryId, nextPage, effective, genreId) },
                    isExcluded = { isPromotional(it) || !filters.matchesPoster(it) },
                    onExcluded = { if (isPromotional(it)) logSkippedPromotionalTitle(it.title) },
                    stopWhen = filterStopWhen(filters, effective, { it.year }, { it.imdb })
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                throw IOException("Error fetching posters for country $countryId", e)
            }
        }

    /** Round 70 item 4 — per-feed cursors for multi-genre unions. */
    private val unionCursors = UnionCursorStore()

    private suspend fun getUnionPosterBatch(
        countryId: Int, page: Int, filterType: FilterType, filters: ExploreFilters
    ): FilteredPage<Poster> {
        val genreIds = filters.genreIds.sorted()
        val effective = filters.effectiveFeedSort(filterType)
        val descending = filterType == FilterType.OLDEST
        val predicate = filters.copy(genreIds = emptySet())
        return unionCursors.batch(
            key = "poster:$countryId:${genreIds.joinToString(",")}:$effective:" +
                "${filters.yearFrom}:${filters.yearTo}",
            logicalPage = page,
            descending = descending,
            maxRequests = filterBatchMaxRequests(filters),
            startPages = {
                kotlinx.coroutines.coroutineScope {
                    genreIds.map { genreId ->
                        async {
                            when {
                                descending -> {
                                    val feedKey = oldestFeedKey(countryId, genreId)
                                    val last = oldestLastPageByFeed[feedKey]
                                        ?: findLastPage { rawPage ->
                                            fetchPosterPage(
                                                countryId, rawPage, FilterType.OLDEST, genreId
                                            )
                                        }.also {
                                            if (it >= 0) oldestLastPageByFeed[feedKey] = it
                                        }
                                    val seek = when {
                                        filters.yearTo != null ->
                                            yearSeekPage(countryId, genreId, filters.yearTo)
                                        filters.yearFrom != null ->
                                            yearSeekPage(countryId, genreId, filters.yearFrom - 1)
                                        else -> null
                                    }
                                    when {
                                        last < 0 || (seek != null && seek < 0) -> -1
                                        seek != null -> minOf(seek, last)
                                        else -> last
                                    }
                                }
                                effective == FilterType.BY_YEAR && filters.yearTo != null ->
                                    yearSeekPage(countryId, genreId, filters.yearTo)
                                else -> 0
                            }
                        }
                    }.awaitAll().toIntArray()
                }
            },
            feeds = genreIds.map { genreId ->
                val feed: suspend (Int) -> FeedPage<Poster> =
                    { rawPage -> fetchPosterPage(countryId, rawPage, effective, genreId) }
                feed
            },
            idOf = { "${it.type}:${it.id}" },
            isExcluded = { isPromotional(it) || !predicate.matchesPoster(it) },
            onExcluded = { if (isPromotional(it)) logSkippedPromotionalTitle(it.title) }
        )
    }

    private suspend fun fetchPosterPage(
        countryId: Int, page: Int, filterType: FilterType, genreId: Int
    ): FeedPage<Poster> {
        val url = buildUrl(countryId, filterType, page, genreId)
        return parsePosters(executeRequest(url) { Request.Builder().url(it).build() })
    }

    /**
     * OLDEST: fetch from the END of the `year` feed backwards. Sorting
     * only the loaded pages could never show an old item first — the
     * `year` feed is newest-first with its first pages all the newest
     * year (verified live 2026-12-06), so sortByYear() on page 0 was a
     * no-op in both directions. [page] is the caller's logical page;
     * the raw cursor is tracked here because one logical batch can
     * consume a variable number of raw pages (ad filtering).
     */
    private suspend fun getOldestPosterBatch(
        countryId: Int, page: Int, genreId: Int,
        filters: ExploreFilters = ExploreFilters()
    ): FilteredPage<Poster> {
        val key = oldestFeedKey(countryId, genreId)
        val lastPage = oldestLastPageByFeed[key]
            ?: findLastPage { rawPage -> fetchPosterPage(countryId, rawPage, FilterType.OLDEST, genreId) }
                .also { if (it >= 0) oldestLastPageByFeed[key] = it }
        if (lastPage < 0) return FilteredPage(emptyList(), page + 1, false)
        // Round 69: year-bound seek start (see MovieRepository).
        val seekStart = if (page == 0) {
            when {
                filters.yearTo != null -> yearSeekPage(countryId, genreId, filters.yearTo)
                filters.yearFrom != null ->
                    yearSeekPage(countryId, genreId, filters.yearFrom - 1)
                else -> null
            }
        } else {
            null
        }
        if (seekStart != null && seekStart < 0) {
            return FilteredPage(emptyList(), page + 1, false)
        }
        val startRaw = when {
            page > 0 -> oldestCursorByFeed[key] ?: lastPage
            seekStart != null -> minOf(seekStart, lastPage)
            else -> lastPage
        }
        val batch = fetchFilteredPagesDescending(
            startPage = startRaw,
            maxRequests = filterBatchMaxRequests(filters),
            fetchPage = { rawPage -> fetchPosterPage(countryId, rawPage, FilterType.OLDEST, genreId) },
            isExcluded = { isPromotional(it) || !filters.matchesPoster(it) },
            onExcluded = { if (isPromotional(it)) logSkippedPromotionalTitle(it.title) },
            // Descending walk: the feed passes the target year upwards.
            stopWhen = yearStopWhen(filters, FilterType.OLDEST, { it.year }, descending = true)
        )
        oldestCursorByFeed[key] = batch.nextPage
        return FilteredPage(batch.items, nextPage = page + 1, hasMore = batch.hasMore)
    }
    
    private fun buildUrl(countryId: Int, filterType: FilterType, page: Int, genreId: Int): String {
        return when (filterType) {
            FilterType.DEFAULT -> "$BASE_URL/$genreId/$countryId/created/$page/$API_KEY"
            FilterType.BY_YEAR -> "$BASE_URL/$genreId/$countryId/year/$page/$API_KEY"
            FilterType.BY_IMDB -> "$BASE_URL/$genreId/$countryId/imdb/$page/$API_KEY"
            // No ascending-year feed exists: NEWEST/OLDEST both use the
            // newest-first `year` feed. NEWEST is that feed in order;
            // OLDEST pages it from the last raw page backwards (see the
            // getOldest*Batch path), then the ViewModel orders the items.
            FilterType.NEWEST, FilterType.OLDEST -> "$BASE_URL/$genreId/$countryId/year/$page/$API_KEY"
        }
    }
    
    private fun parsePosters(jsonData: String): FeedPage<Poster> {
        val posters = mutableListOf<Poster>()
        val jsonArray = JSONArray(jsonData)

        for (i in 0 until jsonArray.length()) {
            try {
                posters.add(parsePoster(jsonArray.getJSONObject(i)))
            } catch (_: Exception) {
                // An invalid entry does not mark the end of the raw API feed.
            }
        }
        return FeedPage(posters, hasMore = jsonArray.length() > 0)
    }
    
    private fun parsePoster(posterObj: JSONObject): Poster {
        val description = posterObj.optString("description", "")
        return Poster(
            id = posterObj.optInt("id", 0),
            title = posterObj.optString("title", "Unknown Title"),
            type = posterObj.optString("type", ""),
            description = description,
            year = posterObj.optInt("year", 0),
            imdb = posterObj.optDouble("imdb", 0.0),
            rating = posterObj.optDouble("rating", 0.0),
            duration = parseDuration(posterObj),
            votes = parseVotes(posterObj),
            faTitle = parseFaTitle(description),
            image = posterObj.optString("image", ""),
            cover = posterObj.optString("cover", ""),
            genres = try {
                val genresArray = posterObj.getJSONArray("genres")
                val genres = mutableListOf<com.namaplay.app.data.model.Genre>()
                for (j in 0 until genresArray.length()) {
                    val genreObj = genresArray.getJSONObject(j)
                    genres.add(
                        com.namaplay.app.data.model.Genre(
                            id = genreObj.optInt("id", 0),
                            title = genreObj.optString("title", "Unknown")
                        )
                    )
                }
                genres
            } catch (e: Exception) {
                emptyList()
            },
            sources = try {
                val sourcesArray = posterObj.getJSONArray("sources")
                val sources = mutableListOf<com.namaplay.app.data.model.Source>()
                for (j in 0 until sourcesArray.length()) {
                    val sourceObj = sourcesArray.getJSONObject(j)
                    sources.add(MediaSourceParser.parse(sourceObj))
                }
                // Round 13: sizes from the description's "حجم:" line.
                sources.withDescriptionSizes(description)
            } catch (e: Exception) {
                emptyList()
            },
            country = try {
                val countriesArray = posterObj.getJSONArray("country")
                val countries = mutableListOf<com.namaplay.app.data.model.Country>()
                for (j in 0 until countriesArray.length()) {
                    val countryObj = countriesArray.getJSONObject(j)
                    countries.add(
                        com.namaplay.app.data.model.Country(
                            id = countryObj.optInt("id", 0),
                            title = countryObj.optString("title", "Unknown"),
                            image = countryObj.optString("image", "")
                        )
                    )
                }
                countries
            } catch (e: Exception) {
                emptyList()
            }
        )
    }
}
