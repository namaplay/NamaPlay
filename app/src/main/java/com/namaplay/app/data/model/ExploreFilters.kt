package com.namaplay.app.data.model

import com.namaplay.app.utils.cachedRegex

/**
 * Round 12 — Explore filter state for Movies / Series screens.
 *
 * Server-side vs client-side (verified live against the catalogue API,
 * base https://server-hi-speed-iran.info):
 *
 * Round 13 (Worker D) — genre, country and language are MULTI-select
 * sets (union: an item matches if it has ANY of the selected values)
 * and year is a RANGE ([yearFrom]..[yearTo], inclusive, either end
 * open). A single selection behaves exactly as the old single value:
 * one genre / country still fetches the server-narrowed feed, one
 * language still matches that language, and from == to is one year.
 *
 * - SERVER-SIDE: genre + country + sort — but only ONE value each. The
 *   movie/series endpoints take only (genreId, sort, page); the poster
 *   endpoint takes (genreId, countryId, sort, page) and returns mixed
 *   movie+series items, split by `type` client-side. Sort tokens:
 *   created | year | imdb | rating. Query params are ignored by the
 *   API. The API has no multi-value form (no comma list / repeated
 *   param was ever observed), so with 2+ countries the ViewModels
 *   fetch the unfiltered feed (country id 0) and the union is
 *   applied client-side by [matchesCountries] on the payload's own
 *   `country` list. With 2+ genres the repositories instead union
 *   EACH selected genre's server feed (round 70 item 4, see
 *   UnionCursorStore in FilteredPaging): client-scanning the
 *   unfiltered feed for the genre union returned nothing for
 *   collections (Oscars), whose membership is near-zero among the
 *   newest-added pages. With exactly one value the server feed is
 *   used and the client predicate stays out of the way (see below).
 * - CLIENT-SIDE (predicates on loaded pages, see [matchesMovie] /
 *   [matchesSeries] / [matchesPoster]): year range, min IMDb, quality
 *   (movies only, from sources[].quality), language union (parsed from
 *   the description's `زبان:` line), series status (parsed from
 *   `وضعیت سریال:` / `وضعیت مینی سریال:`), duration (movies only,
 *   parsed from the normalised duration string). Search results are
 *   always client-side ([matchesSearchPoster]): /api/search takes no
 *   filter parameters, so genre/country/language/year/content-type
 *   all filter the returned posters there, single- and multi-value alike.
 * - NOT POSSIBLE: month. No month/date field exists in any payload and
 *   descriptions carry year-only dates (verified on 300 items), so no
 *   month filter is offered — anything month-shaped would be fake.
 *
 * Search (round 13) reuses this state too — see [matchesSearchPoster] /
 * [applyToSearchResults]: /api/search takes no filter parameters, so
 * genre and country join the client-side predicates there instead of
 * being server-side as they are on the Explore feeds.
 *
 * Paging notes:
 * - Year filtering pages the `year` feed (newest-first) and the
 *   repositories stop fetching once the feed passes the range's
 *   bounded end (only valid on year-ordered feeds; see `yearStopWhen`
 *   in FilteredPaging); `year` <= 0 or > [MAX_YEAR] is treated as
 *   unknown and never matches a year filter.
 * - Duration: when a duration range is active, movies with UNKNOWN
 *   duration (null / "N/A", ~45% of movies) are still SHOWN — hiding
 *   them would remove nearly half the catalogue for a filter about
 *   runtime. Every other client-side filter excludes items whose value
 *   is unknown (language/status are present on ~99% of items, so the
 *   loss there is negligible).
 * - Genre/country union caveat: the client-side union can only see
 *   what the payload carries. An item whose payload `genres` /
 *   `country` list is empty (missing key / unparseable entry) cannot
 *   match a 2+ selection and is dropped from multi-value results.
 *   That is why the predicate is skipped for 0/1 values: with a
 *   single value the server already narrowed the feed, and an item
 *   the server returned for that genre/country must not be dropped
 *   just because its payload list is empty.
 *
 * Round 26 — streaming platform (see [StreamingPlatforms]):
 * client-side, text-based, SPARSE signal. The API has no
 * platform/network field in any payload (verified on 2,400 fresh
 * live items), so the filter reads the description's network label
 * line ("پخش از شبکه:" / "شبکه پخش:" / ...) and matches whole
 * tokens against the 16 platforms in Jason's order. Multi-select
 * union like language: an item matches if its network line names
 * ANY selected platform. Unlike genre/country there is NO server
 * narrowing for platforms, so [matchesPlatforms] applies for ANY
 * selection size (even one — the language precedent, not the
 * genre/country 0/1 skip). Honest signal: only 157/2,400 sampled
 * items name any platform at all (movies 2/1,200 — the platform
 * filter is effectively a series filter in practice), and five
 * platforms (Crunchyroll, RTL+, Discovery+, DAZN, MUBI) had zero
 * genuine hits; all 16 stay in the list regardless. A selected
 * platform can therefore yield few or zero items per loaded page;
 * paging keeps fetching raw pages (up to 5 per batch, see
 * FilteredPaging) until the batch fills or the feed ends, so
 * a sparse platform means slow/empty batches, not a broken filter.
 * Items with no network line (or naming only out-of-list networks
 * such as Tencent Video / iQiyi / tvN / BBC One) never match a
 * platform selection.
 *
 * Round 45 — actors ([actors], see ActorFilter.kt): the API has no
 * actor endpoint, no actor filter parameter and no structured cast
 * field (all probed live 2026-12-11; /api/movie/by/actor/{id}
 * exists but returns [] for every id). Cast names live in the
 * description's ستارگان / بازیگران lines (~87% of items, Latin).
 * /api/search/<name> is a description substring search and returns
 * an actor's filmography (cap 100 posters; full names stay under
 * it), so: Explore Movies/Series load the union of
 * /api/search/<actor> when actors are selected and apply every
 * other filter client-side on that set; Home search / Country /
 * poster feeds apply [matchesActors] (normalised substring over
 * the description — the same signal search uses) to loaded items.
 * Union within the actor set, AND with everything else, like
 * platform/language. Limits: description-wide matching (prose
 * mentions and directors match too), items whose description
 * never names the actor are unreachable, Persian names match
 * fewer items than Latin (prose only), and the 100-poster search
 * cap bounds a single actor's Explore list.
 *
 * Round 59 item 10 — directors ([directors], see
 * DirectorFilter.kt) mirror actors exactly: director names live in
 * the description's کارگردان lines, /api/search/<name> returns the
 * filmography, Explore loads the union of the selected actor AND
 * director name searches and the two predicates AND together (an
 * item must name a selected actor AND a selected director when
 * both are picked). Same description-substring limits as actors.
 * Round 59 items 11/13/14 — the platform filter is labelled
 * «شبکه‌ها» / Networks, its list is reordered by measured
 * popularity with empty entries removed and missing popular
 * networks added, and network names display Persian + English
 * together in the fa UI (round 60 item 7; matching stays on the
 * original names); see
 * [StreamingPlatforms].
 */
data class ExploreFilters(
    /** Selected genre ids, empty = all genres. Genre ids and country
     * ids are DIFFERENT namespaces (genre 35 = ترکی, country 35 =
     * ایران) — never mix them. */
    val genreIds: Set<Int> = emptySet(),
    /** Selected country ids, empty = all countries. Served by the
     * poster endpoint when exactly one is selected. */
    val countryIds: Set<Int> = emptySet(),
    val sort: FilterType = FilterType.DEFAULT,
    /** Round 37 — content type (search only: the picker is offered
     * only where showAllExtraFilters is true, i.e. Home search).
     * ALL = mixed movies+series, the old behaviour. Client-side only:
     * /api/search takes no filter parameters, so the check runs in
     * [matchesPoster] / [matchesSearchPoster] on the poster's `type`
     * ("movie" / "serie", see [Poster.isMovie]/[Poster.isSeries]). */
    val contentType: ContentTypeFilter = ContentTypeFilter.ALL,
    /** Release-year range, inclusive; either end null = open. A single
     * year is from == to. */
    val yearFrom: Int? = null,
    val yearTo: Int? = null,
    /** Minimum IMDb (5/6/7/8/9), null = any. `imdb` 0–10 (0 = missing). */
    val minImdb: Double? = null,
    /** Movies only; series payloads carry no sources. */
    val quality: QualityFilter = QualityFilter.ANY,
    /** Selected Persian language names as they appear in descriptions
     * (e.g. "انگلیسی"), empty = any language. */
    val languages: Set<String> = emptySet(),
    /** Series only. */
    val seriesStatus: SeriesStatusFilter = SeriesStatusFilter.ANY,
    /** Movies only; unknown durations still pass (see class KDoc). */
    val duration: DurationFilter = DurationFilter.ANY,
    /** Selected streaming-platform ids ([StreamingPlatforms.all]),
     * empty = any platform. Client-side union over the description's
     * network line; see [matchesPlatforms]. */
    val platformIds: Set<String> = emptySet(),
    /** Selected actor names (Latin or Persian, as picked/typed),
     * empty = any actor. Union; see [matchesActors]. */
    val actors: Set<String> = emptySet(),
    /** Round 59 item 10 — selected director names, mirroring
     * [actors] exactly (union within the set, AND with actors and
     * every other filter). Empty = any director; see
     * [matchesDirectors] / DirectorFilter.kt. */
    val directors: Set<String> = emptySet()
) {
    /** Single genre for the server-side feed: the API takes one genre
     * id per request, so a multi-genre selection fetches the unfiltered
     * feed (0) and the union is applied client-side. */
    val genreId: Int get() = genreIds.singleOrNull() ?: 0
    /** Single country for the server-side feed, as [genreId]. */
    val countryId: Int get() = countryIds.singleOrNull() ?: 0
    /** Single language (compat): the language when exactly one is
     * selected, null otherwise. */
    val language: String? get() = languages.singleOrNull()
    /** Single year (compat): the year when from == to, null for a
     * wider range or no year filter. */
    val year: Int? get() = if (yearFrom != null && yearFrom == yearTo) yearFrom else null

    /**
     * Round 69 — predicates that can only be applied client-side on
     * loaded pages (everything except the single genre/country/sort
     * the server feed already narrows). When any is active a batch
     * must scan deeper than the ad-only budget: measured live
     * 2026-12-15, the old 5-raw-page (150-item) batch returned ZERO
     * survivors for many ordinary filters on the DEFAULT created
     * feed (movie year 2020/2010/2000, min IMDb 9, language فارسی,
     * most networks on movies, series status تمدید شده, and most
     * combinations), so the UI showed «نتیجه‌ای یافت نشد» for
     * filters with plenty of catalogue matches. Actor/director are
     * included: Explore Movies/Series load them via /api/search and
     * never page with them, but the Country feed applies them as
     * client-side predicates on its loaded pages.
     */
    val hasClientSideFilters: Boolean
        get() = genreIds.size > 1 || countryIds.size > 1 ||
            yearFrom != null || yearTo != null || minImdb != null ||
            quality != QualityFilter.ANY || languages.isNotEmpty() ||
            seriesStatus != SeriesStatusFilter.ANY ||
            duration != DurationFilter.ANY || platformIds.isNotEmpty() ||
            actors.isNotEmpty() || directors.isNotEmpty()

    /**
     * Round 69 — the feed order to actually fetch for [requested]
     * sort. A year range or a min-IMDb threshold under the DEFAULT
     * (created) sort used to filter the newest-added feed page by
     * page, where matches for an older year / high IMDb are so
     * sparse that the first batches came back empty (see
     * [hasClientSideFilters]). Fetching the year feed (with the
     * repositories' year seek + stop) or the IMDb feed (descending,
     * with an IMDb stop) puts the matches at the front instead.
     * An explicitly chosen sort is always respected; presentation
     * ordering still follows the user's sort, not this feed order.
     */
    fun effectiveFeedSort(requested: FilterType): FilterType {
        if (requested != FilterType.DEFAULT) return requested
        if (yearFrom != null || yearTo != null) return FilterType.BY_YEAR
        if (minImdb != null) return FilterType.BY_IMDB
        return FilterType.DEFAULT
    }

    /** Anything the user picked beyond the unfiltered feed. */
    val hasActiveFilters: Boolean
        get() = genreIds.isNotEmpty() || countryIds.isNotEmpty() ||
            sort != FilterType.DEFAULT || contentType != ContentTypeFilter.ALL ||
            yearFrom != null || yearTo != null || minImdb != null ||
            quality != QualityFilter.ANY ||
            languages.isNotEmpty() || seriesStatus != SeriesStatusFilter.ANY ||
            duration != DurationFilter.ANY || platformIds.isNotEmpty() ||
            actors.isNotEmpty() || directors.isNotEmpty()

    fun matchesMovie(movie: Movie): Boolean =
        contentType != ContentTypeFilter.SERIES &&
            matchesGenres(movie.genres) && matchesCountries(movie.country) &&
            matchesCommon(movie.year, movie.imdb, movie.description) &&
            matchesQuality(movie.sources) &&
            matchesDuration(movie.duration) &&
            matchesPlatforms(movie.description) &&
            matchesActors(movie.description, actors) &&
            matchesDirectors(movie.description, directors)

    fun matchesSeries(series: Series): Boolean =
        contentType != ContentTypeFilter.MOVIES &&
            matchesGenres(series.genres) && matchesCountries(series.country) &&
            matchesCommon(series.year, series.imdb, series.description) &&
            matchesStatus(series.description) &&
            matchesPlatforms(series.description) &&
            matchesActors(series.description, actors) &&
            matchesDirectors(series.description, directors)

    /** Poster items carry both shapes: movie rules for movies, series
     * rules for series (poster `type` is "movie" / "serie"). */
    fun matchesPoster(poster: Poster): Boolean =
        matchesContentType(poster) &&
            matchesGenres(poster.genres) && matchesCountries(poster.country) &&
            matchesPlatforms(poster.description) &&
            matchesActors(poster.description, actors) &&
            matchesDirectors(poster.description, directors) &&
            if (poster.isMovie()) {
                matchesCommon(poster.year, poster.imdb, poster.description) &&
                    matchesQuality(poster.sources) &&
                    matchesDuration(poster.duration)
            } else {
                matchesCommon(poster.year, poster.imdb, poster.description) &&
                    matchesStatus(poster.description)
            }

    /**
     * Round 37 — content type over the poster's `type` ("movie" /
     * "serie"). ALL passes everything; MOVIES keeps only movies,
     * SERIES only series. A poster whose type is neither (not
     * observed in live responses) passes only ALL. ANDed with every
     * other predicate by the callers ([matchesPoster] above,
     * [matchesSearchPoster] via [matchesPoster]).
     */
    private fun matchesContentType(poster: Poster): Boolean = when (contentType) {
        ContentTypeFilter.ALL -> true
        ContentTypeFilter.MOVIES -> poster.isMovie()
        ContentTypeFilter.SERIES -> poster.isSeries()
    }

    /**
     * Genre union over the item's own genre list. Applied client-side
     * ONLY when the server could not narrow the feed (2+ genres):
     * with 0/1 values the feed is already server-narrowed (or
     * unfiltered), and an item whose payload genre list is empty must
     * not be dropped from a single-genre feed (see class KDoc).
     */
    private fun matchesGenres(itemGenres: List<Genre>): Boolean =
        genreIds.size <= 1 || itemGenres.any { it.id in genreIds }

    /** Country union, same rule as [matchesGenres]. */
    private fun matchesCountries(itemCountries: List<Country>): Boolean =
        countryIds.size <= 1 || itemCountries.any { it.id in countryIds }

    /**
     * Round 13 — advanced search: [matchesPoster] cannot be reused
     * as-is, because on the Explore screens genre + country are
     * server-side (the feed URL already carries them) while /api/search
     * takes no filter parameters at all — its path is
     * `/api/search/<query>/<key>/` and query params are ignored by the
     * API — so genre and country must ALSO be checked client-side here,
     * against the poster's embedded `genres` / `country` lists (both
     * parsed from the search response by SearchRepository). Genre and
     * country ids are different namespaces; the two lists are never
     * mixed. Everything else reuses [matchesPoster], so quality /
     * duration still apply to movies only and status to series only.
     *
     * Round 13 (Worker D) — multi-select / year range: unlike the
     * Explore feeds, search has NO server narrowing, so the unions
     * apply here for any selection size (even one genre/country:
     * `genreIds.isEmpty() || poster.genres.any { it.id in genreIds }`,
     * countryIds likewise), and language/year go through
     * [matchesCommon] (any-match after [normalizeLanguageToken], year
     * in `yearFrom..yearTo`). Callers pass [ExploreFilters] opaquely,
     * so only this function needed the change — SearchViewModel and
     * the screens need none.
     */
    fun matchesSearchPoster(poster: Poster): Boolean {
        if (genreIds.isNotEmpty() && poster.genres.none { it.id in genreIds }) return false
        if (countryIds.isNotEmpty() && poster.country.none { it.id in countryIds }) return false
        return matchesPoster(poster)
    }

    /**
     * Round 13 — apply the whole filter state to one /api/search
     * response. AND between the text query (already applied
     * server-side by the search endpoint) and every filter; within a
     * multi-select value (Worker D) the values union, as
     * [matchesSearchPoster] defines. Sort is client-side too: the
     * search response has a single server order, so DEFAULT keeps it,
     * BY_YEAR / NEWEST order year-descending, OLDEST year-ascending
     * (both via [sortByYear], unknown years last) and BY_IMDB orders
     * IMDb-descending (missing IMDb is 0, so it sorts last). All sorts
     * are stable, so ties keep the server's order. Search has no
     * paging — one response, no load-more — so filtering cannot break
     * paging; it only narrows the already-loaded list.
     */
    fun applyToSearchResults(posters: List<Poster>): List<Poster> {
        val filtered = posters.filter { matchesSearchPoster(it) }
        return when (sort) {
            FilterType.DEFAULT -> filtered
            FilterType.BY_YEAR, FilterType.NEWEST ->
                sortByYear(filtered, { it.year }, FilterType.NEWEST)
            FilterType.OLDEST -> sortByYear(filtered, { it.year }, FilterType.OLDEST)
            FilterType.BY_IMDB -> filtered.sortedByDescending { it.imdb }
        }
    }

    /** Year range + min-IMDb + language union: shared by movies,
     * series and posters. */
    private fun matchesCommon(itemYear: Int, itemImdb: Double, description: String): Boolean {
        if (yearFrom != null || yearTo != null) {
            if (itemYear <= 0 || itemYear > MAX_YEAR) return false
            if (yearFrom != null && itemYear < yearFrom) return false
            if (yearTo != null && itemYear > yearTo) return false
        }
        minImdb?.let { threshold ->
            if (itemImdb < threshold) return false
        }
        if (languages.isNotEmpty()) {
            val parsed = parseDescriptionLanguages(description)
            if (parsed.none { token ->
                    languages.any { wanted ->
                        languageTokenMatches(token, wanted)
                    }
                }
            ) {
                return false
            }
        }
        return true
    }

    /** Movies only: at least one source of the requested kind. A movie
     * with no sources can never satisfy a quality filter. */
    private fun matchesQuality(sources: List<Source>): Boolean {
        when (quality) {
            QualityFilter.ANY -> return true
            QualityFilter.HAS_1080P ->
                if (sources.any { it.quality.contains("1080") }) return true
            QualityFilter.HAS_720P ->
                if (sources.any { it.quality.contains("720") }) return true
            QualityFilter.HAS_480P ->
                if (sources.any { it.quality.contains("480") }) return true
            QualityFilter.DUBBED ->
                if (sources.any { it.quality.contains("دوبله") }) return true
            QualityFilter.SUBTITLED ->
                if (sources.any { it.quality.contains("زیرنویس") }) return true
        }
        return false
    }

    /** Series only: the parsed status must equal the requested one.
     * Items with no recognisable status line do not pass. */
    private fun matchesStatus(description: String): Boolean {
        if (seriesStatus == SeriesStatusFilter.ANY) return true
        return parseSeriesStatus(description) == seriesStatus
    }

    /**
     * Round 26 — platform union over the description's network line
     * ([StreamingPlatforms.platformsIn]). Applies for ANY selection
     * size when [platformIds] is non-empty (the language precedent):
     * there is no server-side platform narrowing to skip it for a
     * single value, unlike genre/country. Items with no network line
     * — or naming only out-of-list networks — never match a
     * platform selection.
     */
    private fun matchesPlatforms(description: String): Boolean {
        if (platformIds.isEmpty()) return true
        val found = StreamingPlatforms.platformsIn(description)
        return platformIds.any { it in found }
    }

    /** Movies only: unknown runtime still passes (see class KDoc). */
    private fun matchesDuration(durationText: String?): Boolean {
        if (duration == DurationFilter.ANY) return true
        val minutes = parseRuntimeMinutes(durationText) ?: return true
        return when (duration) {
            DurationFilter.UNDER_90 -> minutes < 90
            DurationFilter.FROM_90_TO_120 -> minutes in 90..120
            DurationFilter.OVER_120 -> minutes > 120
            DurationFilter.ANY -> true
        }
    }

    companion object {
        /** Valid catalogue years: movies from 1939, series from 1940
         * (verified live). The upper bound is dynamic — next calendar
         * year, floored at 2026 — so upcoming titles dated next year
         * are not filtered out as invalid once the catalogue moves on,
         * and the year picker keeps offering the new year. */
        const val MIN_MOVIE_YEAR = 1939
        const val MIN_SERIES_YEAR = 1940
        val MAX_YEAR: Int
            get() = maxOf(2026, java.util.Calendar.getInstance()
                .get(java.util.Calendar.YEAR) + 1)

        /** Years for the year picker, newest first. */
        fun yearsFor(isMovieScreen: Boolean): List<Int> =
            (MAX_YEAR downTo if (isMovieScreen) MIN_MOVIE_YEAR else MIN_SERIES_YEAR).toList()

        /** Min-IMDb thresholds offered (denser than `rating`, 0–5). */
        val MIN_IMDB_OPTIONS: List<Double> = listOf(5.0, 6.0, 7.0, 8.0, 9.0)
    }
}

/** A single id as a one-element set, or empty for 0 ("all") — the
 * single-select selectors in the Explore ViewModels. */
internal fun singleOrEmpty(id: Int): Set<Int> = if (id == 0) emptySet() else setOf(id)

/** Round 37 — content-type filter (search only, default ALL). */
enum class ContentTypeFilter { ALL, MOVIES, SERIES }

/** Quality filter (movies only). "Has 1080p / 720p / 480p" and
 * "Dubbed / Subtitled" are read off sources[].quality values such as
 * "720 زیرنویس", "1080 زیرنویس", "720 دوبله پارسی", "480 زیرنویس".
 * Round 39 — HAS_720P / HAS_480P mirror HAS_1080P exactly (plain
 * substring, same as the existing branch): census over 4,720 cached
 * live movies (r39_census.json) shows the resolution is always Latin
 * digits ("720", "720p", "720x265", never Persian "۷۲۰"), 720 matches
 * 4,646 movies, 480 matches 3,065, and the only noise is a trailing
 * "720p" token the site appends to some 1080/480 download links
 * ("00MB دانلود 1080 زیرنویس عادی 720p") — that flips just 6/4,646
 * movies for 720 and 0 for 480, so no smarter parsing is warranted. */
enum class QualityFilter { ANY, HAS_1080P, HAS_720P, HAS_480P, DUBBED, SUBTITLED }

/** Series status filter (series only). ANY doubles as "no status line
 * found" when parsing (see [parseSeriesStatus]). Round 39 — RENEWED
 * ("تمدید شده"): rare but real, 6/2,726 cached live series carry it
 * in the status line (see [parseSeriesStatus]). */
enum class SeriesStatusFilter { ANY, COMPLETED, ONGOING, RENEWED }

/** Movie runtime filter (movies only). */
enum class DurationFilter { ANY, UNDER_90, FROM_90_TO_120, OVER_120 }

/**
 * Languages offered by the language picker.
 *
 * Values are the Persian names as they appear in the description's
 * `زبان:` line (present on 299/300 sampled items); multi-language
 * values are split on ',' / '+'. The list covers the ~30 distinct
 * values seen live, plus فارسی (some entries list it).
 */
object LanguageFilterValues {
    val all: List<String> = listOf(
        "انگلیسی", "فارسی", "چینی", "کره ای", "ژاپنی", "هندی",
        "اسپانیایی", "تایلندی", "فرانسوی", "ترکی", "آلمانی", "عربی",
        "روسی", "ایتالیایی", "پرتغالی", "هلندی", "سوئدی", "دانمارکی",
        "نروژی", "فنلاندی", "لهستانی", "چکی", "مجارستانی", "یونانی",
        "اوکراینی", "اندونزیایی", "مالایی", "ویتنامی", "فیلیپینی",
        "اردو", "بنگالی", "تامیلی"
    )

    private val FA_TO_EN: Map<String, String> = mapOf(
        "انگلیسی" to "English", "فارسی" to "Persian", "چینی" to "Chinese",
        "کره ای" to "Korean", "ژاپنی" to "Japanese", "هندی" to "Hindi",
        "اسپانیایی" to "Spanish", "تایلندی" to "Thai", "فرانسوی" to "French",
        "ترکی" to "Turkish", "آلمانی" to "German", "عربی" to "Arabic",
        "روسی" to "Russian", "ایتالیایی" to "Italian", "پرتغالی" to "Portuguese",
        "هلندی" to "Dutch", "سوئدی" to "Swedish", "دانمارکی" to "Danish",
        "نروژی" to "Norwegian", "فنلاندی" to "Finnish", "لهستانی" to "Polish",
        "چکی" to "Czech", "مجارستانی" to "Hungarian", "یونانی" to "Greek",
        "اوکراینی" to "Ukrainian", "اندونزیایی" to "Indonesian",
        "مالایی" to "Malay", "ویتنامی" to "Vietnamese", "فیلیپینی" to "Filipino",
        "اردو" to "Urdu", "بنگالی" to "Bengali", "تامیلی" to "Tamil"
    )

    /** Display name for a language value in the given app language
     * ("en" / "fa"). FA shows the original Persian name; EN the English
     * name (original as fallback). Round 81, item 6: «کره ای» is the
     * description line's spelling and stays the match value; FA
     * display writes it correctly as «کره‌ای». */
    fun displayName(faName: String, language: String): String =
        if (language == "fa") {
            if (faName == "کره ای") "کره‌ای" else faName
        } else FA_TO_EN[faName] ?: faName
}

/**
 * Round 85 debug: a زبان value is not always a bare language name —
 * real values include "زبان اصلی (هندی) همراه با دوبله پارسی" and
 * "Vietnamese دوبله فارسی", whose exact-token comparison matched
 * neither هندی nor فارسی, so those titles vanished from both
 * language filters. A wanted language matches when it appears in
 * the token as a whole word/phrase (bounded by non-letters), so
 * "ترکی" still does not match inside a longer unrelated word.
 */
internal fun languageTokenMatches(token: String, wanted: String): Boolean {
    val t = normalizeLanguageToken(token)
    val w = normalizeLanguageToken(wanted)
    if (w.isEmpty()) return false
    if (t == w) return true
    var from = 0
    while (true) {
        val at = t.indexOf(w, from)
        if (at < 0) return false
        val beforeOk = at == 0 || !t[at - 1].isLetter()
        val after = at + w.length
        val afterOk = after >= t.length || !t[after].isLetter()
        if (beforeOk && afterOk) return true
        from = at + 1
    }
}

/** Collapse ZWNJ/ZWJ and repeated whitespace so "کره‌ای" and "کره ای"
 * compare equal. */
internal fun normalizeLanguageToken(text: String): String =
    text.replace('\u200C', ' ').replace('\u200D', ' ')
        .trim().split(cachedRegex("\\s+")).joinToString(" ")

/**
 * Languages parsed from a description's `زبان:` line.
 *
 * The line looks like "زبان: انگلیسی" or "زبان: انگلیسی، فارسی" /
 * "زبان: کره ای + انگلیسی". Returns an empty list when the line is
 * absent. Matching is done on [normalizeLanguageToken] forms.
 */
fun parseDescriptionLanguages(description: String?): List<String> {
    if (description.isNullOrBlank()) return emptyList()
    val line = description.lines()
        .firstOrNull { it.contains("زبان") && it.contains(':') } ?: return emptyList()
    val after = line.substringAfter(':', "").trim()
    if (after.isEmpty()) return emptyList()
    return after.split(',', '+', '،')
        .map { normalizeLanguageToken(it) }
        .filter { it.isNotEmpty() }
}

/**
 * Series status parsed from a description's `وضعیت سریال:` /
 * `وضعیت مینی سریال:` line (present on 149/150 sampled series).
 *
 * Ended = "پایان پخش" / "به پایان رسیده است" / "اتمام پخش";
 * airing = "در حال پخش" / "درحال پخش". Returns [SeriesStatusFilter.ANY]
 * when no status line (or no recognisable value) is present.
 *
 * Round 39 — renewed = "تمدید شده" / "تمدید شده است" (6/2,726 cached
 * live series, r39_census.json). "تمدید" is checked BEFORE "پایان":
 * one series ("Narcos Mexico") carries the compound line "پایان فصل
 * سوم و فصل چهارم تمدید شده است" — a past season ended but the show
 * was renewed, so its current state is RENEWED, not COMPLETED.
 * Only the status line is read: three other series mention تمدید in
 * plot text while their status line says ended, and they correctly
 * stay COMPLETED.
 */
fun parseSeriesStatus(description: String?): SeriesStatusFilter {
    if (description.isNullOrBlank()) return SeriesStatusFilter.ANY
    val line = description.lines()
        .firstOrNull { it.contains("وضعیت") && it.contains(':') }
        ?: return SeriesStatusFilter.ANY
    val value = normalizeLanguageToken(line.substringAfter(':', ""))
    if (value.isEmpty()) return SeriesStatusFilter.ANY
    if (value.contains("تمدید")) return SeriesStatusFilter.RENEWED
    if (value.contains("پایان") || value.contains("اتمام")) return SeriesStatusFilter.COMPLETED
    if (value.contains("در حال پخش") || value.contains("درحال پخش")) {
        return SeriesStatusFilter.ONGOING
    }
    return SeriesStatusFilter.ANY
}

private val RUNTIME_H_M_PATTERN = cachedRegex("""^\s*(?:(\d+)\s*h)?\s*(?:(\d+)\s*m)?\s*$""")
private val RUNTIME_MIN_PATTERN = cachedRegex("""^\s*(\d+)\s*mins?\s*$""", RegexOption.IGNORE_CASE)

/**
 * Runtime in minutes from a (normalised) duration string.
 *
 * Repositories store durations normalised by formatDuration, so movies
 * arrive as "1h 27m", "45m" or "1h" (raw "87 min" / bare "100" are
 * normalised to the same shapes first); a defensive "N min" branch
 * covers unnormalised input. Series durations ("1 فصل") and null /
 * "N/A" return null — a series duration is a season count, not a
 * runtime, and an unknown runtime is callers' business (the duration
 * filter deliberately still shows unknown-runtime movies).
 */
fun parseRuntimeMinutes(duration: String?): Int? {
    val value = duration?.trim().orEmpty()
    if (value.isEmpty()) return null
    RUNTIME_MIN_PATTERN.matchEntire(value)?.let { return it.groupValues[1].toIntOrNull() }
    RUNTIME_H_M_PATTERN.matchEntire(value)?.let {
        val hours = it.groupValues[1].toIntOrNull() ?: 0
        val minutes = it.groupValues[2].toIntOrNull() ?: 0
        val total = hours * 60 + minutes
        return total.takeIf { total > 0 }
    }
    return null
}
