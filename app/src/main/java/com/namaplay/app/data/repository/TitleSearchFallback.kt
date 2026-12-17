package com.namaplay.app.data.repository

import com.namaplay.app.data.model.Poster
import com.namaplay.app.data.model.normalizeActorText
import com.namaplay.app.utils.cachedRegex
import java.text.Normalizer
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * Round 66, item 2 — client-side title search fallback.
 *
 * Verified live 2026-12-15: `/api/search/<query>/<key>/` returns
 * HTTP 500 (an HTML 404 page) on all three catalogue servers, for
 * every query shape (single word, %20, +, Persian, numeric, with
 * or without trailing slash, browser or OkHttp user agent), while
 * `/api/genre/all`, `/api/movie|serie|poster/by/filtres` and
 * `/api/country/all` all return 200. The search route exists
 * (wrong shapes return 404, the app shape returns 500) but its
 * handler is broken server-side, so no client encoding, timeout
 * or retry change can make it answer. Search therefore falls back
 * to the working poster feed sorted by title
 * (`/api/poster/by/filtres/0/0/title/<page>/<key>`, 30 posters per
 * page, ~1,030 pages, alphabetical by raw title): a binary search
 * over page boundaries finds the pages whose titles start with
 * the query, those pages (plus the leading-space title pages at
 * the front of the feed, whose titles sort before "a") are
 * scanned with the same normalised substring matching the server
 * used, and exact/prefix title matches rank first.
 *
 * Limits of the fallback, by construction: it finds titles that
 * start with the query (or with "the " + query), plus any
 * description match on the scanned pages. A title that merely
 * contains the query mid-title, an actor/director name, or a
 * Persian query cannot be located this way — for those the
 * caller keeps the honest connection error instead of showing a
 * misleading "no results". The moment `/api/search` answers
 * again it is used as before; this is only a fallback.
 */
internal object TitleSearchFallback {

    /** One measured page boundary of the title-sorted feed. */
    internal data class Anchor(val page: Int, val firstKey: String, val lastKey: String)

    /**
     * Page boundaries measured live 2026-12-15 (every 20th page).
     * Anchors only choose the starting bracket — the search
     * verifies and expands the bracket against live pages, so a
     * stale anchor (the catalogue grows) costs a few extra page
     * fetches, never a wrong result.
     */
    internal val MEASURED_ANCHORS: List<Anchor> = listOf(
        Anchor(0, "", ""),
        Anchor(20, "a company man", "a death in the gunj"),
        Anchor(40, "adile nasit", "adventure boyz"),
        Anchor(60, "american woman", "amrutha ramam"),
        Anchor(80, "assassins creed", "asura"),
        Anchor(100, "baskalarinin hayati", "batman returns"),
        Anchor(120, "billionaires bunker", "bir ihtimal daha var"),
        Anchor(140, "borrowed time", "bowling for columbine"),
        Anchor(160, "cartels", "castle falls"),
        Anchor(180, "coast guard malaysia ops hel", "code black"),
        Anchor(200, "daemons of the shadow", "damons revenge"),
        Anchor(220, "desierto", "destined to be phoenix"),
        Anchor(240, "doya doya moda", "dracula untold"),
        Anchor(260, "enys men", "erkenci kus"),
        Anchor(280, "field of lost shoes", "fighting for love"),
        Anchor(300, "funny face", "future man"),
        Anchor(320, "gonul dagi", "good luck algeria"),
        Anchor(340, "harry potter hogwarts tourna", "haunted house for sale"),
        Anchor(360, "honey", "hope"),
        Anchor(380, "ill see you in my dreams", "im quitting heroing"),
        Anchor(400, "izombie", "jack and the beanstalk the r"),
        Anchor(420, "kanjoos makhichoos", "karakomik filmler 2 arada"),
        Anchor(440, "kung fu yoga", "kusursuz kiraci"),
        Anchor(460, "like flowers in sand", "line of fire"),
        Anchor(480, "lowriders", "lucky luke"),
        Anchor(500, "master of none", "matchstick men"),
        Anchor(520, "mitti de putt", "mobile suit gundam thunderbo"),
        Anchor(540, "my divine envoy", "my foxfoe queen"),
        Anchor(560, "nina the starry bride", "nirvana in fire"),
        Anchor(580, "one week", "only yesterday"),
        Anchor(600, "pearson", "penny dreadful"),
        Anchor(620, "prodigy healer", "promare"),
        Anchor(640, "redeemer", "reign of assassins"),
        Anchor(660, "run all night", "running with the devil 2019"),
        Anchor(680, "secuestro", "seeking justice"),
        Anchor(700, "singham", "sirat"),
        Anchor(720, "spiderhead", "splendor in the grass"),
        Anchor(740, "supercop", "supernatural academy"),
        Anchor(760, "the 15:17 to paris", "the 77th annual golden globe"),
        Anchor(780, "the call up", "the cat and the dragon"),
        Anchor(800, "the emperors sword", "the engineer"),
        Anchor(820, "the hand of god", "the haunting of bly manor"),
        Anchor(840, "the last survivors", "the lazarus project"),
        Anchor(860, "the neverending story", "the next karate kid"),
        Anchor(880, "the rewrite", "the ritual killer"),
        Anchor(900, "the terminal list dark wolf", "the things you kill"),
        Anchor(920, "the zone survival mission", "they call him og"),
        Anchor(940, "transpecos", "treasure island"),
        Anchor(960, "until dawn", "uptown girls"),
        Anchor(980, "we were the lucky ones", "welcome 2 life"),
        Anchor(1000, "woody woodpecker goes to cam", "world trigger"),
        Anchor(1020, "zombillenium", "zombillenium")
    )

    /** Hard stop for bracket expansion; the feed ends ~page 1030. */
    private const val MAX_PAGE = 1600

    /** Pages scanned per query range (common prefixes stay bounded). */
    private const val MAX_SCAN_PAGES = 8

    /** Same result cap the server search applied. */
    private const val MAX_RESULTS = 100

    /**
     * Titles with a leading space sort before everything else in
     * the feed (pages 0–5 measured 2026-12-15, e.g. "  Polar
     * 2019"); they are scanned directly so those titles stay
     * findable.
     */
    private val LEADING_SPACE_PAGES = 0..5

    /**
     * Sort key matching the feed's ordering: raw title, trimmed,
     * lowercased, diacritics stripped (the server collation sorts
     * "Amélie" under "a"). A leading-space title sorts before
     * "a", so its key is empty.
     */
    internal fun sortKey(title: String): String {
        if (title.firstOrNull()?.isWhitespace() == true) return ""
        val lowered = title.trim().lowercase()
        return Normalizer.normalize(lowered, Normalizer.Form.NFD)
            .replace(cachedRegex("\\p{Mn}+"), "")
    }

    /** True when the fallback can locate this query at all. */
    internal fun isApplicable(query: String): Boolean {
        val needle = normalizeActorText(query)
        return needle.any { it in 'a'..'z' || it in '0'..'9' }
    }

    /**
     * Search the title-sorted feed for [query]. [fetchPage]
     * returns one page of posters (empty past the end). Returns
     * null when the fallback cannot help with this query (the
     * caller then surfaces the original server error).
     */
    internal suspend fun search(
        query: String,
        anchors: List<Anchor> = MEASURED_ANCHORS,
        fetchPage: suspend (Int) -> List<Poster>
    ): List<Poster>? {
        if (!isApplicable(query)) return null
        val needle = normalizeActorText(query)
        // "dark knight" must also find "The Dark Knight", and
        // "the dark knight" must find it without the article.
        val variants = linkedSetOf(needle)
        if (needle.startsWith("the ")) variants += needle.removePrefix("the ")
        else variants += "the $needle"

        val found = coroutineScope {
            val ranges = variants.map { variant ->
                async { scanRange(variant, anchors, fetchPage) }
            }
            val spacePages = LEADING_SPACE_PAGES.map { page ->
                async { fetchPage(page) }
            }
            (ranges.flatMap { it.await() } + spacePages.flatMap { it.await() })
        }

        return found
            .distinctBy { "${it.type}:${it.id}" }
            .mapNotNull { poster -> rank(poster, needle)?.let { it to poster } }
            .sortedWith(compareBy({ it.first }, { -it.second.year }))
            .take(MAX_RESULTS)
            .map { it.second }
    }

    /** 0 exact title, 1 title prefix, 2 title contains, 3 description/faTitle. */
    private fun rank(poster: Poster, needle: String): Int? {
        val title = normalizeActorText(poster.title)
        val bareTitle = title.removePrefix("the ")
        val bareNeedle = needle.removePrefix("the ")
        return when {
            title == needle || bareTitle == bareNeedle -> 0
            title.startsWith(needle) || bareTitle.startsWith(bareNeedle) -> 1
            title.contains(needle) || bareTitle.contains(bareNeedle) -> 2
            normalizeActorText(poster.faTitle ?: "").contains(needle) -> 3
            normalizeActorText(poster.description).contains(needle) -> 3
            else -> null
        }
    }

    /**
     * Posters on the pages whose titles can start with [needle]:
     * binary-search the first page whose last title is >= needle,
     * then scan forward while titles can still start with it.
     * The previous page is included for boundary/description
     * matches.
     */
    private suspend fun scanRange(
        needle: String,
        anchors: List<Anchor>,
        fetchPage: suspend (Int) -> List<Poster>
    ): List<Poster> {
        // Starting bracket from anchors: lo is a page known (when
        // measured) to end before the needle, hi a page known to
        // start after it. Both are verified against live pages.
        var lo = anchors.lastOrNull { it.lastKey < needle }?.page ?: 0
        var hi = anchors.firstOrNull { it.firstKey > needle }?.page
            ?: ((anchors.lastOrNull()?.page ?: 0) + 40).coerceAtMost(MAX_PAGE)
        if (hi <= lo) hi = (lo + 1).coerceAtMost(MAX_PAGE)

        suspend fun pageMax(page: Int): String? =
            fetchPage(page).lastOrNull()?.let { sortKey(it.title) }

        // Verify/expand: lo must end before the needle (or be 0),
        // hi must reach it (or be empty / the hard stop). This is
        // what makes stale anchors harmless.
        var step = 20
        while (lo > 0) {
            val max = pageMax(lo) ?: break
            if (max < needle) break
            lo = (lo - step).coerceAtLeast(0)
            step *= 2
        }
        step = 20
        while (hi < MAX_PAGE) {
            val max = pageMax(hi)
            if (max == null || max >= needle) break
            hi = (hi + step).coerceAtMost(MAX_PAGE)
            step *= 2
        }

        // First page in (lo, hi] whose last title reaches needle.
        var low = lo
        var high = hi
        while (low < high) {
            val mid = (low + high) / 2
            val max = pageMax(mid)
            if (max == null || max >= needle) high = mid else low = mid + 1
        }

        val posters = mutableListOf<Poster>()
        var page = (low - 1).coerceAtLeast(0)
        var scanned = 0
        while (scanned < MAX_SCAN_PAGES + 1) {
            val items = fetchPage(page)
            if (items.isEmpty()) break
            posters += items
            scanned++
            val firstKey = sortKey(items.first().title)
            // Stop once titles have moved past the needle prefix.
            if (page >= low && firstKey > needle && !firstKey.startsWith(needle)) break
            page++
        }
        return posters
    }
}
