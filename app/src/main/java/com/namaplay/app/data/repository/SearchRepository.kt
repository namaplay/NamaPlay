package com.namaplay.app.data.repository

import android.content.Context

import com.namaplay.app.data.model.Country
import com.namaplay.app.data.model.Genre
import com.namaplay.app.data.model.Poster
import com.namaplay.app.data.model.SearchResult
import com.namaplay.app.data.model.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class SearchRepository(context: Context) : BaseRepository(context) {
    private val BASE_URL = "${com.namaplay.app.data.model.ServerSettings.DEFAULT_SERVER_1}/api/search"

    /**
     * Round 45 — actor filmographies via /api/search/<name> (the
     * endpoint is a description substring search, so a full actor
     * name returns their films/series; cap 100 posters per name —
     * see ActorFilter.kt). Results are cached per normalised name
     * for the session in a companion map shared by every
     * SearchRepository instance (Movies / Series ViewModels each
     * own one), so re-selecting an actor or switching tabs does
     * not re-hit the network. The catalogue only grows at the
     * front, so a session-stale filmography can miss at most a
     * just-added title until the app restarts.
     */
    /** Round 59 item 10 — same filmography union for director
     * names (and actor+director combined: the caller passes the
     * union of both sets and ExploreFilters' two predicates AND
     * them, so an item must name a selected actor AND a selected
     * director when both are picked). */
    suspend fun searchNames(names: Set<String>): List<Poster> {
        val merged = LinkedHashMap<String, Poster>()
        for (person in names) {
            val name = person.trim()
            if (name.isEmpty()) continue
            val key = com.namaplay.app.data.model.normalizeActorText(name)
            val posters = actorCache[key] ?: try {
                search(name, allowTitleFallback = false).posters.also {
                    actorCache[key] = it
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                // Round 69: /api/search was down server-side (HTTP
                // 500 on every server, rounds 66-68; answering again
                // when re-verified 2026-12-15), which left the
                // actor/director filters with only an error. Fall
                // back to scanning the priority feeds' descriptions
                // for the name — the same signal the server search
                // matches. Found titles are real; the scan is
                // budget-limited, so its result is NEVER cached as a
                // filmography, and an empty scan rethrows the
                // original failure (honest error + retry) instead
                // of faking a «no results» empty state.
                val scanned = scanNamesFallback(setOf(name))
                if (scanned.isEmpty()) throw e
                scanned
            }
            for (poster in posters) {
                val key = "${poster.type}:${poster.id}"
                if (!merged.containsKey(key)) merged[key] = poster
            }
        }
        return merged.values.toList()
    }

    /**
     * Round 69 — description scan for actor/director names over the
     * priority poster feeds (the round-67 Persian-search plan's
     * phases A, then B when A found nothing), matching
     * [com.namaplay.app.data.model.matchesActors] — the same
     * normalised description-substring signal /api/search uses.
     * Pages that fail are skipped; returns what was found (possibly
     * empty). Session-cached feed pages are reused via
     * [fetchFeedPage].
     */
    private suspend fun scanNamesFallback(names: Set<String>): List<Poster> {
        val found = LinkedHashMap<String, Poster>()
        suspend fun scanPhase(pages: List<PersianSearchFallback.FeedPage>) {
            for (wave in pages.chunked(8)) {
                val results = coroutineScope {
                    wave.map { page ->
                        async {
                            try {
                                fetchFeedPage(page.sort, page.page)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                null
                            }
                        }
                    }.awaitAll()
                }
                for (poster in selectNameMatches(results.filterNotNull().flatten(), names)) {
                    val key = "${poster.type}:${poster.id}"
                    if (!found.containsKey(key)) found[key] = poster
                }
            }
        }
        scanPhase(PersianSearchFallback.DEFAULT_PLAN.phaseA)
        if (found.isEmpty()) {
            scanPhase(PersianSearchFallback.DEFAULT_PLAN.phaseB)
        }
        return found.values.toList()
    }

    suspend fun searchActors(actors: Set<String>): List<Poster> =
        searchNames(actors)

    companion object {
        private val actorCache =
            java.util.concurrent.ConcurrentHashMap<String, List<Poster>>()

        /**
         * Round 66 — title-feed pages fetched by the search
         * fallback, shared by every SearchRepository instance for
         * the session, so repeat searches in the same letter range
         * re-use page boundaries instead of re-fetching them.
         */
        private val titlePageCache =
            java.util.concurrent.ConcurrentHashMap<Int, List<Poster>>()

        /**
         * Round 67 — imdb/created feed pages fetched by the
         * Persian search fallback, keyed "sort:page", shared for
         * the session like [titlePageCache]: the first Persian
         * query pays the priority scan, later ones reuse it.
         */
        private val feedPageCache =
            java.util.concurrent.ConcurrentHashMap<String, List<Poster>>()

        /**
         * Round 66 — when `/api/search` last failed server-side
         * (HTTP 5xx on every server; verified live 2026-12-15,
         * while every other catalogue endpoint answers). While
         * this is fresh, screen searches go straight to the
         * title-feed fallback instead of paying a doomed failover
         * chain per keystroke; after [SEARCH_DOWN_TTL_MS] the
         * endpoint is probed again, so its recovery is picked up
         * without an app restart.
         */
        @Volatile private var searchDownUntilMs: Long = 0L
        private const val SEARCH_DOWN_TTL_MS = 10 * 60 * 1000L

        internal fun encodeQuery(query: String): String =
            URLEncoder.encode(query, StandardCharsets.UTF_8.toString())
                .replace("+", "%20")

        /** True while a fresh server-side search failure is memoised. */
        internal fun isSearchEndpointDown(nowMs: Long): Boolean =
            nowMs < searchDownUntilMs

        internal fun markSearchEndpointDown(nowMs: Long) {
            searchDownUntilMs = nowMs + SEARCH_DOWN_TTL_MS
        }

        internal fun markSearchEndpointUp() {
            searchDownUntilMs = 0L
        }
    }

    /**
     * Server search, with the client-side fallbacks: round 66's
     * title-feed fallback for Latin/digit queries and round 67's
     * Persian priority-feed scan ([PersianSearchFallback]) for
     * queries containing Persian/Arabic script (including mixed
     * Persian+Latin/digits, which the title feed cannot locate).
     *
     * One failover chain only ([executeRequest] maxAttempts = 1):
     * the chain already tries every server, and repeating it
     * against a handler that 500s everywhere only delays the
     * fallback. The server is still tried first whenever the
     * endpoint-down memo has expired, so its recovery restores
     * full search for both scripts without an app restart.
     * [allowTitleFallback] is false for actor/director
     * filmographies ([searchNames]): those need the server's
     * description substring match over the whole catalogue, and
     * caching a budget-limited fallback scan as a filmography
     * would poison the session cache.
     */
    suspend fun search(query: String, allowTitleFallback: Boolean = true): SearchResult {
        return withContext(Dispatchers.IO) {
            val persianFallback =
                allowTitleFallback && PersianSearchFallback.isApplicable(query)
            val fallbackApplicable = persianFallback ||
                (allowTitleFallback && TitleSearchFallback.isApplicable(query))
            if (fallbackApplicable &&
                isSearchEndpointDown(System.currentTimeMillis())
            ) {
                return@withContext SearchResult(fallback(query, persianFallback))
            }
            try {
                val url = "$BASE_URL/${encodeQuery(query)}/$API_KEY/"
                val jsonData = executeRequest(url, maxAttempts = 1) {
                    Request.Builder().url(it).build()
                }
                markSearchEndpointUp()
                parseSearchResult(jsonData)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                if (isServerSideFailure(e)) {
                    markSearchEndpointDown(System.currentTimeMillis())
                }
                if (!fallbackApplicable) throw IOException("Error searching", e)
                try {
                    SearchResult(fallback(query, persianFallback))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Fallback failed too: surface the original
                    // failure, not a secondary one.
                    throw IOException("Error searching", e)
                }
            }
        }
    }

    /** HTTP 5xx from the search handler (possibly wrapped). */
    private fun isServerSideFailure(error: Throwable): Boolean {
        var current: Throwable? = error
        while (current != null) {
            if (current is HttpStatusException && current.code >= 500) return true
            current = current.cause
        }
        return false
    }

    private suspend fun fallback(query: String, persian: Boolean): List<Poster> =
        if (persian) {
            PersianSearchFallback.search(query) { page ->
                fetchFeedPage(page.sort, page.page)
            } ?: throw IOException("Persian fallback cannot serve this query")
        } else {
            titleFallback(query)
        }

    private suspend fun titleFallback(query: String): List<Poster> =
        TitleSearchFallback.search(query) { page -> fetchTitlePage(page) }
            ?: throw IOException("Title fallback cannot serve this query")

    /**
     * One imdb/created poster-feed page for the Persian fallback
     * scan, session-cached. One attempt only: the failover chain
     * already tries every server, and a page that still fails is
     * skipped by the scan rather than retried at the cost of the
     * whole query's latency.
     */
    private suspend fun fetchFeedPage(sort: String, page: Int): List<Poster> {
        val cacheKey = "$sort:$page"
        feedPageCache[cacheKey]?.let { return it }
        val base = com.namaplay.app.data.model.ServerSettings.DEFAULT_SERVER_1
        val url = "$base/api/poster/by/filtres/0/0/$sort/$page/$API_KEY"
        val jsonData = executeRequest(url, maxAttempts = 1) {
            Request.Builder().url(it).build()
        }
        val posters = parsePosters(JSONArray(jsonData))
        // 320 pages covers a full A+B+C scan (288) with room to
        // spare, so the session cache is not wiped mid-scan.
        if (feedPageCache.size > 320) feedPageCache.clear()
        feedPageCache[cacheKey] = posters
        return posters
    }

    private suspend fun fetchTitlePage(page: Int): List<Poster> {
        titlePageCache[page]?.let { return it }
        val base = com.namaplay.app.data.model.ServerSettings.DEFAULT_SERVER_1
        val url = "$base/api/poster/by/filtres/0/0/title/$page/$API_KEY"
        // The poster feed is healthy; two attempts cover a
        // transient blip without stacking failover chains.
        val jsonData = executeRequest(url, maxAttempts = 2) {
            Request.Builder().url(it).build()
        }
        val posters = parsePosters(JSONArray(jsonData))
        if (titlePageCache.size > 96) titlePageCache.clear()
        titlePageCache[page] = posters
        return posters
    }
    
    private fun parseSearchResult(jsonData: String): SearchResult {
        val jsonObject = JSONObject(jsonData)
        val postersArray = jsonObject.getJSONArray("posters")
        val posters = parsePosters(postersArray)
        
        return SearchResult(
            posters = posters
        )
    }
    
    private fun parsePosters(postersArray: JSONArray): List<Poster> {
        val posters = mutableListOf<Poster>()
        for (i in 0 until postersArray.length()) {
            try {
                val poster = parsePoster(postersArray.getJSONObject(i))
                if (isPromotional(poster)) logSkippedPromotionalTitle(poster.title)
                else posters.add(poster)
            } catch (e: Exception) {
                // Skip posters that fail to parse
                continue
            }
        }
        return posters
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
            image = posterObj.optString("image", ""),
            cover = posterObj.optString("cover", ""),
            genres = try {
                parseGenres(posterObj.getJSONArray("genres"))
            } catch (e: Exception) {
                emptyList()
            },
            sources = try {
                // Round 13: sizes from the description's "حجم:" line.
                parseSources(posterObj.getJSONArray("sources"))
                    .withDescriptionSizes(description)
            } catch (e: Exception) {
                emptyList()
            },
            country = try {
                parseCountries(posterObj.getJSONArray("country"))
            } catch (e: Exception) {
                emptyList()
            },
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

/**
 * Round 69 — posters whose description names any of [names]
 * (actor/director fallback scan selection; de-duplicated by
 * type:id, order preserved). Pure so it is unit-testable without
 * the network.
 */
internal fun selectNameMatches(posters: List<Poster>, names: Set<String>): List<Poster> {
    if (names.isEmpty()) return emptyList()
    val seen = LinkedHashMap<String, Poster>()
    for (poster in posters) {
        if (com.namaplay.app.data.model.matchesActors(poster.description, names)) {
            val key = "${poster.type}:${poster.id}"
            if (!seen.containsKey(key)) seen[key] = poster
        }
    }
    return seen.values.toList()
}
