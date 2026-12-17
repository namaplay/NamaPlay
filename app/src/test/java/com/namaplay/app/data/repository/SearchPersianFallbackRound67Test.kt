package com.namaplay.app.data.repository

import com.namaplay.app.data.model.Poster
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Round 67, item 3 — Persian search showed the connection-error
 * screen while English search worked via the round-66 title-feed
 * fallback. `/api/search` still returns HTTP 500 for every query
 * shape on all three servers (re-verified live 2026-12-15), and
 * the healthy poster feeds carry no Persian-title field: the
 * Persian title is the description's «نام پارسی:» line, already
 * parsed into [Poster.faTitle]. The fix scans the imdb/created
 * priority feeds in phases ([PersianSearchFallback]), matching
 * the normalised query against the Persian title first and the
 * description second, with the server still probed first so its
 * recovery restores full search.
 */
class SearchPersianFallbackRound67Test {

    private fun poster(
        id: Int,
        title: String,
        faTitle: String? = null,
        year: Int = 2000,
        imdb: Double = 8.0,
        description: String = ""
    ) = Poster(
        id = id, title = title, type = "movie", description = description,
        year = year, imdb = imdb, rating = 4.0, duration = null,
        image = "", cover = "", genres = emptyList(), sources = emptyList(),
        country = emptyList(), faTitle = faTitle
    )

    private val godfather = poster(
        1, "The Godfather", faTitle = "پدرخوانده", year = 1972, imdb = 8.6,
        description = "نام پارسی: پدرخوانده\nداستان خانواده کورلئونه"
    )
    private val godfather2 = poster(
        2, "The Godfather: Part II", faTitle = "پدرخوانده ۲", year = 1974, imdb = 9.2,
        description = "نام پارسی: پدرخوانده ۲"
    )
    private val breakingBad = poster(
        3, "Breaking Bad", faTitle = "افسار گسیخته", year = 2008, imdb = 9.5,
        description = "نام پارسی سریال : افسار گسیخته\nبریکینگ بد"
    )
    private val friends = poster(
        4, "Friends", faTitle = "دوستان", year = 1994, imdb = 8.9,
        description = "نام پارسی: دوستان"
    )
    private val proseFriends = poster(
        5, "Some Drama", faTitle = "درام نمونه", year = 2020, imdb = 9.9,
        description = "داستان دوستان قدیمی که دوباره به هم می‌رسند"
    )

    // ---- routing / applicability -------------------------------------

    @Test
    fun `persian and mixed queries route to the persian fallback only`() {
        assertTrue(PersianSearchFallback.isApplicable("پدرخوانده"))
        assertTrue(PersianSearchFallback.isApplicable("بریکینگ bad"))
        assertTrue(PersianSearchFallback.isApplicable("پدرخوانده ۱۹۷۲"))
        assertTrue(PersianSearchFallback.isApplicable("۱۹۷۲"))
        // Arabic-script variants are still Persian-path queries.
        assertTrue(PersianSearchFallback.isApplicable("بريكينگ بد"))
        // Pure Latin/digit queries stay on the round-66 title path.
        assertFalse(PersianSearchFallback.isApplicable("breaking bad"))
        assertFalse(PersianSearchFallback.isApplicable("1917"))
        assertTrue(TitleSearchFallback.isApplicable("breaking bad"))
        // No matchable content at all: neither fallback claims it.
        assertFalse(PersianSearchFallback.isApplicable("؟؟؟"))
        assertFalse(PersianSearchFallback.isApplicable(""))
    }

    // ---- normalisation ------------------------------------------------

    @Test
    fun `normalisation folds arabic variants digits and tatweel`() {
        // ي/ك (Arabic) = ی/ک (Persian), ة = ه, ى/ئ = ی, آ = ا.
        assertEquals(
            PersianSearchFallback.normalizeFa("بریکینگ بد"),
            PersianSearchFallback.normalizeFa("بريكينگ بد")
        )
        assertEquals("مدرسه", PersianSearchFallback.normalizeFa("مدرسة"))
        assertEquals("موسی", PersianSearchFallback.normalizeFa("موسى"))
        assertEquals("رییس", PersianSearchFallback.normalizeFa("رئیس"))
        assertEquals("رییس", PersianSearchFallback.normalizeFa("رئيس"))
        assertEquals("املی", PersianSearchFallback.normalizeFa("آملی"))
        // Persian and Arabic digits become ASCII.
        assertEquals("1972", PersianSearchFallback.normalizeFa("۱۹۷۲"))
        assertEquals("1972", PersianSearchFallback.normalizeFa("١٩٧٢"))
        // Tatweel and ZWNJ do not break matching.
        assertEquals("پدرخوانده", PersianSearchFallback.normalizeFa("پدرخــوانده"))
        assertEquals("می خواهم", PersianSearchFallback.normalizeFa("می‌خواهم"))
    }

    @Test
    fun `query parsing extracts the year token`() {
        val parsed = PersianSearchFallback.parseQuery("پدرخوانده ۱۹۷۲")
        assertEquals("پدرخوانده", parsed.needle)
        assertEquals(1972, parsed.year)
        val noYear = PersianSearchFallback.parseQuery("افسار گسیخته")
        assertEquals("افسار گسیخته", noYear.needle)
        assertNull(noYear.year)
        assertEquals(listOf("افسار", "گسیخته"), noYear.tokens)
    }

    // ---- matching / ranking -------------------------------------------

    @Test
    fun `exact persian title ranks first and suppresses prose matches`() {
        val results = PersianSearchFallback.select(
            listOf(proseFriends, friends),
            PersianSearchFallback.parseQuery("دوستان")
        )
        // Friends (exact faTitle) only: the prose mention of
        // «دوستان» must not bury it, despite the higher imdb.
        assertEquals(listOf("Friends"), results.map { it.title })
    }

    @Test
    fun `spacing and zwnj variants match the persian title`() {
        val spaced = poster(6, "X", faTitle = "پدر خوانده")
        val joined = PersianSearchFallback.select(
            listOf(spaced), PersianSearchFallback.parseQuery("پدرخوانده")
        )
        assertEquals(1, joined.size)
        val split = PersianSearchFallback.select(
            listOf(godfather), PersianSearchFallback.parseQuery("پدر خوانده")
        )
        assertEquals(listOf("The Godfather"), split.map { it.title })
    }

    @Test
    fun `rank order is exact then prefix then contains then description`() {
        val query = PersianSearchFallback.parseQuery("پدرخوانده")
        assertEquals(0, PersianSearchFallback.rank(godfather, query))
        assertEquals(1, PersianSearchFallback.rank(godfather2, query))
        val contains = poster(7, "Y", faTitle = "بازگشت پدرخوانده بزرگ")
        assertEquals(2, PersianSearchFallback.rank(contains, query))
        val prose = poster(8, "Z", faTitle = "دیگر", description = "شبیه پدرخوانده است")
        assertEquals(4, PersianSearchFallback.rank(prose, query))
        assertNull(PersianSearchFallback.rank(friends, query))
    }

    @Test
    fun `reordered words match by tokens and description serves actor names`() {
        val reordered = PersianSearchFallback.select(
            listOf(breakingBad), PersianSearchFallback.parseQuery("گسیخته افسار")
        )
        assertEquals(listOf("Breaking Bad"), reordered.map { it.title })

        val cruise = poster(
            9, "Mission Impossible", faTitle = "ماموریت غیرممکن",
            description = "ستارگان: Tom Cruise\nتام کروز در نقش ایتن هانت"
        )
        val byActor = PersianSearchFallback.select(
            listOf(cruise, friends), PersianSearchFallback.parseQuery("تام کروز")
        )
        assertEquals(listOf("Mission Impossible"), byActor.map { it.title })
    }

    @Test
    fun `mixed persian latin and year queries narrow correctly`() {
        val mixed = PersianSearchFallback.select(
            listOf(breakingBad, friends),
            PersianSearchFallback.parseQuery("بریکینگ bad")
        )
        assertEquals(listOf("Breaking Bad"), mixed.map { it.title })

        val byYear = PersianSearchFallback.select(
            listOf(godfather, godfather2),
            PersianSearchFallback.parseQuery("پدرخوانده ۱۹۷۴")
        )
        assertEquals(listOf("The Godfather: Part II"), byYear.map { it.title })

        // A year no title match has does not empty the results.
        val wrongYear = PersianSearchFallback.select(
            listOf(godfather), PersianSearchFallback.parseQuery("پدرخوانده ۱۹۹۹")
        )
        assertEquals(listOf("The Godfather"), wrongYear.map { it.title })
    }

    @Test
    fun `results are deduplicated and capped at one hundred`() {
        val many = (1..150).map {
            poster(it, "Title $it", faTitle = "پدرخوانده $it", imdb = 7.0)
        } + godfather + godfather
        val results = PersianSearchFallback.select(
            many, PersianSearchFallback.parseQuery("پدرخوانده")
        )
        assertEquals(100, results.size)
        assertEquals("The Godfather", results.first().title) // exact first
        assertEquals(results.size, results.distinctBy { it.id }.size)
    }

    // ---- scan phases ---------------------------------------------------

    private fun plan(
        a: List<PersianSearchFallback.FeedPage>,
        b: List<PersianSearchFallback.FeedPage> = emptyList(),
        c: List<PersianSearchFallback.FeedPage> = emptyList(),
        waveSize: Int = 2,
        timeBudgetMs: Long = 90_000L
    ) = PersianSearchFallback.ScanPlan(a, b, c, waveSize, timeBudgetMs)

    private fun page(sort: String, n: Int) = PersianSearchFallback.FeedPage(sort, n)

    @Test
    fun `phase A completes even after an exact hit so sequels are found`() = runBlocking {
        // Godfather II on the first page, Godfather on the last
        // phase-A page (the live catalogue shape): no early exit.
        val fetched = AtomicInteger(0)
        val pages = mapOf(
            page("imdb", 0) to listOf(godfather2),
            page("imdb", 1) to listOf(friends),
            page("created", 0) to emptyList(),
            page("imdb", 28) to listOf(godfather)
        )
        val results = PersianSearchFallback.search(
            "پدرخوانده",
            plan(pages.keys.toList(), b = listOf(page("imdb", 32)))
        ) { fetched.incrementAndGet(); pages[it].orEmpty() }!!
        assertEquals(
            setOf("The Godfather", "The Godfather: Part II"),
            results.map { it.title }.toSet()
        )
        assertEquals(pages.size, fetched.get()) // phase B never fetched
    }

    @Test
    fun `scan extends to phase B only without a title match`() = runBlocking {
        val prisonBreak = poster(10, "Prison Break", faTitle = "فرار از زندان")
        val fetchedPages = mutableListOf<PersianSearchFallback.FeedPage>()
        val pages = mapOf(
            page("imdb", 0) to listOf(friends),
            page("imdb", 60) to listOf(prisonBreak),
            page("imdb", 61) to emptyList(),
            page("imdb", 62) to listOf(godfather),
            page("imdb", 96) to listOf(breakingBad)
        )
        val results = PersianSearchFallback.search(
            "فرار از زندان",
            plan(
                a = listOf(page("imdb", 0)),
                b = listOf(page("imdb", 60), page("imdb", 61), page("imdb", 62)),
                c = listOf(page("imdb", 96)),
                waveSize = 1
            )
        ) { fetchedPages += it; pages[it].orEmpty() }!!
        assertEquals(listOf("Prison Break"), results.map { it.title })
        // Exact hit on imdb:60, one more wave (61) for sequels,
        // then stop: 62 and phase C are never fetched.
        assertEquals(
            listOf(page("imdb", 0), page("imdb", 60), page("imdb", 61)),
            fetchedPages
        )
    }

    @Test
    fun `description-only matches still extend to phase C for a title match`() = runBlocking {
        // Live shape of «فرار از زندان»: plot-prose matches in
        // phase A, first title match deep in phase C. The title
        // match must win and suppress the prose matches.
        val prose = poster(
            11, "Kingdom", faTitle = "پادشاه",
            description = "داستان فرار از زندان و بازگشت به قدرت"
        )
        val finalBreak = poster(
            12, "Prison Break The Final Break", faTitle = "فرار از زندان فرار نهایی"
        )
        val pages = mapOf(
            page("imdb", 0) to listOf(prose),
            page("imdb", 32) to listOf(friends),
            page("imdb", 165) to listOf(finalBreak)
        )
        val results = PersianSearchFallback.search(
            "فرار از زندان",
            plan(
                a = listOf(page("imdb", 0)),
                b = listOf(page("imdb", 32)),
                c = listOf(page("imdb", 165))
            )
        ) { pages[it].orEmpty() }!!
        assertEquals(listOf("Prison Break The Final Break"), results.map { it.title })
    }

    @Test
    fun `no match anywhere returns empty not an error`() = runBlocking {
        val results = PersianSearchFallback.search(
            "عنوان ناموجود xyzzy",
            plan(
                a = listOf(page("imdb", 0)),
                b = listOf(page("imdb", 32)),
                c = listOf(page("imdb", 96))
            )
        ) { listOf(friends, godfather) }!!
        assertTrue(results.isEmpty())
    }

    @Test
    fun `failed pages are skipped but total failure returns null`() = runBlocking {
        val partial = PersianSearchFallback.search(
            "پدرخوانده",
            plan(a = listOf(page("imdb", 0), page("imdb", 1)))
        ) { if (it.page == 0) throw IOException("boom") else listOf(godfather) }!!
        assertEquals(listOf("The Godfather"), partial.map { it.title })

        val total = PersianSearchFallback.search(
            "پدرخوانده",
            plan(a = listOf(page("imdb", 0), page("imdb", 1)))
        ) { throw IOException("boom") }
        assertNull(total) // caller surfaces the original server error
    }

    @Test
    fun `time budget stops phase B waves`() = runBlocking {
        var clock = 0L
        val fetched = AtomicInteger(0)
        val results = PersianSearchFallback.search(
            "فرار از زندان",
            plan(
                a = listOf(page("imdb", 0)),
                b = (32..40).map { page("imdb", it) },
                waveSize = 1,
                timeBudgetMs = 1_000L
            ),
            nowMs = { clock }
        ) {
            fetched.incrementAndGet()
            clock += 600 // each page fetch burns 600 ms of budget
            listOf(friends)
        }!!
        assertTrue(results.isEmpty())
        // Phase A (1 page) + phase B waves while elapsed <= 1000:
        // B starts at 600, fetches one page (1200), then stops.
        assertEquals(2, fetched.get())
    }

    @Test
    fun `cancellation during scan propagates`() = runBlocking {
        val job = async {
            PersianSearchFallback.search(
                "پدرخوانده",
                plan(a = listOf(page("imdb", 0)))
            ) {
                delay(10_000)
                emptyList()
            }
        }
        delay(100)
        job.cancel()
        try {
            job.await()
            fail("expected CancellationException")
        } catch (expected: CancellationException) {
            // expected: superseded query, not a connection error
        }
    }
}
