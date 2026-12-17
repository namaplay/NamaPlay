package com.namaplay.app.data.repository

import com.namaplay.app.data.model.Poster
import com.namaplay.app.data.model.normalizeActorText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * Round 67, item 3 — Persian search fallback while `/api/search`
 * is down server-side (HTTP 500 on all three servers, re-verified
 * live 2026-12-15 for Persian and English queries alike; round 66
 * fixed English via [TitleSearchFallback] but Persian queries kept
 * the connection-error screen, which Jason reported).
 *
 * Live API findings (2026-12-15, this machine): the healthy feeds
 * (`/api/poster/by/filtres/0/0/<sort>/<page>/<key>`, 30 posters per
 * page, ~1,030 pages title-sorted) carry NO separate Persian-title
 * field — items are id/title/type/description/year/imdb/rating/
 * duration/image/cover/genres/sources/country (+ classification/
 * comment/downloadas/playas the app ignores). The Persian title
 * lives in the description's «نام پارسی:» line (present on
 * 1,384/1,440 sampled imdb/created-feed items) and is already
 * parsed into [Poster.faTitle] by `parseFaTitle`. Sorts that
 * answer: title, imdb, created, year, rating, views (unknown sorts
 * 500). One page is ~15–22 KB gzipped; a single request took
 * ~3 s from the build machine, 8-way parallel waves ~1 page/s, so
 * scanning the whole ~31k catalogue per query is not viable.
 *
 * Design: scan the feeds where a searched title most likely sits,
 * in priority phases, matching the normalised query against the
 * Persian title first and the description second (the server's own
 * semantics were description substring):
 *
 * - Phase A (always): imdb pages 0–31 (top-rated ~960) + created
 *   pages 0–15 (newest ~480). No early exit: related titles sit
 *   at very different depths (The Godfather Part II on imdb
 *   page 3, The Godfather itself on page 28 — its catalogue
 *   imdb value is 8.6), so stopping at the first hit would hide
 *   the rest of phase A.
 * - Phase B (only when phase A found no title match): imdb 32–95 +
 *   created 16–47. An exact/prefix title hit ends the scan after
 *   one more wave, for sequels.
 * - Phase C (only when still no title match): imdb 96–191 +
 *   created 48–95, bounded by a time budget so a typo query does
 *   not spin forever. Description-only matches do not stop the
 *   extension: «فرار از زندان» prose-matches other titles in
 *   phase A, while the first title match (Prison Break: The Final
 *   Break, catalogue imdb 7.9) sits on imdb page 165.
 *
 * Description matching matters as much as the Persian title:
 * some famous items have no «نام پارسی» line at all (both
 * Godfather films, verified live — «پدرخوانده» appears only in
 * their plot prose), so they rank by description within phase A.
 *
 * Pages are cached for the session by the caller, so the first
 * Persian query pays the scan and later ones reuse it (phase A
 * becomes instant). Ranking: exact Persian/English title, prefix,
 * contains, all-tokens-in-title, then description matches — and
 * description-only matches are dropped when any title matched, so
 * a common word («دوستان») does not bury Friends under plot prose
 * that merely mentions friends. A Persian actor name still works
 * through the description rank when no title matches. Cap 100,
 * the server's own cap.
 *
 * Honest limit: this covers the top-rated ~5,760 and newest
 * ~2,880 catalogue entries (with overlap), not all ~31k, and
 * the time budget may cut phases B/C short on a slow network
 * (best-so-far results are returned, never an error). A title
 * whose catalogue imdb value is low or missing sorts deep in
 * the imdb feed — the Prison Break series itself was not in
 * imdb pages 0–191 when probed — and can be missed. Such a
 * query returns whatever description matches were found, or
 * the honest empty state instead of the old error screen. The
 * moment `/api/search` recovers the repository's re-probe restores full
 * server search (see SearchRepository's endpoint-down memo).
 */
internal object PersianSearchFallback {

    /** One feed page to scan: poster feed [sort], 0-based [page]. */
    internal data class FeedPage(val sort: String, val page: Int)

    /**
     * Scan budget. Phase A always runs to completion; phases B/C
     * start no new wave once [timeBudgetMs] has elapsed (a wave in
     * flight finishes). Injectable so tests can use tiny plans.
     */
    internal data class ScanPlan(
        val phaseA: List<FeedPage>,
        val phaseB: List<FeedPage>,
        val phaseC: List<FeedPage>,
        val waveSize: Int = 8,
        val timeBudgetMs: Long = 120_000L
    )

    internal val DEFAULT_PLAN = ScanPlan(
        phaseA = (0..31).map { FeedPage("imdb", it) } +
            (0..15).map { FeedPage("created", it) },
        phaseB = (32..95).map { FeedPage("imdb", it) } +
            (16..47).map { FeedPage("created", it) },
        phaseC = (96..191).map { FeedPage("imdb", it) } +
            (48..95).map { FeedPage("created", it) }
    )

    /** Same result cap the server search applied. */
    private const val MAX_RESULTS = 100

    /**
     * True when this fallback should serve [query]: it contains an
     * Arabic-script letter (Persian/Arabic) or a Persian/Arabic
     * digit, including mixed Persian+Latin and Persian+digits
     * queries. Pure Latin/digit queries stay on the round-66 title
     * fallback, untouched.
     */
    internal fun isApplicable(query: String): Boolean {
        val hasScript = query.any {
            it in '\u0620'..'\u064A' || it in '\u066E'..'\u06D3' ||
                it in '\uFB50'..'\uFDFF' || it in '\uFE70'..'\uFEFF' ||
                it in '\u06F0'..'\u06F9' || it in '\u0660'..'\u0669'
        }
        if (!hasScript) return false
        val parsed = parseQuery(query)
        return parsed.needle.isNotEmpty() || parsed.year != null
    }

    /**
     * Normalise Persian/Arabic text for matching, on top of
     * [normalizeActorText] (lowercase, ي→ی, ك→ک, ة→ه, diacritics
     * stripped — which also folds آ→ا — punctuation and ZWNJ/ZWJ
     * to spaces, whitespace collapsed). Added here: Persian/Arabic
     * digits to ASCII («۱۹۷۲» = "1972"), ى/ئ to ی, and tatweel
     * removal. Spacing variants («پدر خوانده» vs «پدرخوانده»,
     * «می‌خواهم» vs «میخواهم») are handled by also matching the
     * space-free compact form in [rank].
     */
    internal fun normalizeFa(text: String): String {
        val folded = buildString(text.length) {
            for (ch in text) {
                when (ch) {
                    in '\u06F0'..'\u06F9' -> append('0' + (ch - '\u06F0'))
                    in '\u0660'..'\u0669' -> append('0' + (ch - '\u0660'))
                    '\u0649', '\u0626' -> append('\u06CC') // ى/ئ -> ی
                    '\u0640' -> Unit // tatweel: drop
                    else -> append(ch)
                }
            }
        }
        return normalizeActorText(folded)
    }

    /** A query split into its matchable parts. */
    internal data class ParsedQuery(
        /** Normalised query with any year token removed. */
        val needle: String,
        /** [needle] without spaces, for ZWNJ/spacing variants. */
        val compact: String,
        /** Tokens of length >= 2, for reordered-word matching. */
        val tokens: List<String>,
        /** A 19xx/20xx year token («پدرخوانده ۱۹۷۲»), if present. */
        val year: Int?
    )

    internal fun parseQuery(query: String): ParsedQuery {
        val normalized = normalizeFa(query)
        val parts = normalized.split(' ').filter { it.isNotEmpty() }
        val yearToken = parts.firstOrNull {
            it.length == 4 && (it.startsWith("19") || it.startsWith("20")) &&
                it.all { c -> c.isDigit() }
        }
        val needleParts = if (yearToken == null) parts else parts - yearToken
        val needle = needleParts.joinToString(" ")
        return ParsedQuery(
            needle = needle,
            compact = needle.replace(" ", ""),
            tokens = needleParts.filter { it.length >= 2 },
            year = yearToken?.toIntOrNull()
        )
    }

    /**
     * Match rank for [poster], or null when it does not match:
     * 0 exact Persian/English title, 1 title prefix, 2 title
     * contains (spaced or compact), 3 every query token in the
     * combined titles, 4 description contains, 5 every token in
     * the description. A year-only query matches that year at
     * rank 2 (the caller then orders by imdb).
     */
    internal fun rank(poster: Poster, query: ParsedQuery): Int? {
        if (query.needle.isEmpty()) {
            return if (query.year != null && poster.year == query.year) 2 else null
        }
        val faTitle = normalizeFa(poster.faTitle ?: "")
        val title = normalizeFa(poster.title)
        val titles = listOf(faTitle, title).filter { it.isNotEmpty() }
        if (titles.any { it == query.needle || it.replace(" ", "") == query.compact }) return 0
        if (titles.any {
                it.startsWith(query.needle) ||
                    it.replace(" ", "").startsWith(query.compact)
            }
        ) return 1
        if (titles.any {
                it.contains(query.needle) ||
                    it.replace(" ", "").contains(query.compact)
            }
        ) return 2
        val description = normalizeFa(poster.description)
        if (query.tokens.size >= 2) {
            val combinedTitles = "$faTitle $title"
            if (query.tokens.all { combinedTitles.contains(it) }) return 3
            // Mixed-script queries split their tokens across
            // fields («بریکینگ bad»: بریکینگ is in the description,
            // bad in the English title). Every token must appear
            // somewhere and at least one in a title, so pure
            // prose co-occurrence stays at description rank.
            val everywhere = "$combinedTitles $description"
            if (query.tokens.all { everywhere.contains(it) } &&
                query.tokens.any { combinedTitles.contains(it) }
            ) return 3
        }
        if (description.contains(query.needle) ||
            description.replace(" ", "").contains(query.compact)
        ) return 4
        if (query.tokens.size >= 2 &&
            query.tokens.all { description.contains(it) }
        ) return 5
        return null
    }

    /**
     * Ranked, de-duplicated results from [posters]: best rank per
     * poster, title matches (rank <= 3) suppress description-only
     * matches, a year token narrows title matches to that year
     * when any of them has it, then rank / imdb / year ordering,
     * capped at [MAX_RESULTS].
     */
    internal fun select(posters: List<Poster>, query: ParsedQuery): List<Poster> {
        val best = LinkedHashMap<String, Pair<Int, Poster>>()
        for (poster in posters) {
            val rank = rank(poster, query) ?: continue
            val key = "${poster.type}:${poster.id}"
            val existing = best[key]
            if (existing == null || rank < existing.first) best[key] = rank to poster
        }
        return selectRanked(best.values.toList(), query)
    }

    /** [select] over posters already ranked by [rank]. */
    internal fun selectRanked(
        rankedInput: List<Pair<Int, Poster>>,
        query: ParsedQuery
    ): List<Poster> {
        var ranked = rankedInput
        if (ranked.any { it.first <= 3 }) ranked = ranked.filter { it.first <= 3 }
        val year = query.year
        if (year != null && query.needle.isNotEmpty() &&
            ranked.any { it.second.year == year }
        ) {
            ranked = ranked.filter { it.second.year == year }
        }
        return ranked
            .sortedWith(
                compareBy<Pair<Int, Poster>> { it.first }
                    .thenByDescending { it.second.imdb }
                    .thenByDescending { it.second.year }
            )
            .take(MAX_RESULTS)
            .map { it.second }
    }

    /**
     * Scan the priority feeds for [query]. [fetchPage] returns one
     * feed page (empty past the end) and may throw on network
     * failure: a failed page is skipped and the scan continues
     * with the pages that did answer. Returns null only when
     * every attempted page failed, so the caller can surface the
     * original server-search error; otherwise the ranked results
     * (possibly empty — the honest no-results state, never an
     * error screen for a normal Persian query).
     */
    internal suspend fun search(
        query: String,
        plan: ScanPlan = DEFAULT_PLAN,
        nowMs: () -> Long = System::currentTimeMillis,
        fetchPage: suspend (FeedPage) -> List<Poster>
    ): List<Poster>? {
        if (!isApplicable(query)) return null
        val parsed = parseQuery(query)
        val startedAt = nowMs()
        // Best rank per poster, updated wave by wave so each
        // poster is ranked once (ranking normalises its whole
        // description; re-ranking the accumulated scan per wave
        // would repeat that thousands of times).
        val best = LinkedHashMap<String, Pair<Int, Poster>>()
        var succeeded = 0

        suspend fun scanPhase(pages: List<FeedPage>, stopAfterExact: Boolean) {
            var wavesAfterExact = -1
            for (wave in pages.chunked(plan.waveSize.coerceAtLeast(1))) {
                if (wavesAfterExact == 1) break
                // Phase A passes stopAfterExact=false and always
                // completes; B/C respect the time budget.
                if (stopAfterExact && nowMs() - startedAt > plan.timeBudgetMs) break
                val results = coroutineScope {
                    wave.map { page ->
                        async {
                            try {
                                fetchPage(page)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                null // page failed: skip it, keep scanning
                            }
                        }
                    }.awaitAll()
                }
                succeeded += results.count { it != null }
                for (page in results) {
                    for (poster in page.orEmpty()) {
                        val rank = rank(poster, parsed) ?: continue
                        val key = "${poster.type}:${poster.id}"
                        val existing = best[key]
                        if (existing == null || rank < existing.first) {
                            best[key] = rank to poster
                        }
                    }
                }
                if (stopAfterExact) {
                    if (wavesAfterExact >= 0) wavesAfterExact++
                    else if (best.values.any { it.first <= 1 }) wavesAfterExact = 0
                }
            }
        }

        scanPhase(plan.phaseA, stopAfterExact = false)
        if (succeeded == 0) return null
        if (best.values.none { it.first <= 3 }) {
            scanPhase(plan.phaseB, stopAfterExact = true)
        }
        if (best.values.none { it.first <= 3 }) {
            scanPhase(plan.phaseC, stopAfterExact = true)
        }
        return selectRanked(best.values.toList(), parsed)
    }
}
