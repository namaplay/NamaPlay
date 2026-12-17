package com.namaplay.app.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 65 (item 4) — card-tap delay. The description parser runs
 * during the details screen's first composition, so its cost is
 * paid on the main thread between the tap and the first details
 * frame. These tests pin the two fixes:
 *
 * 1. The parser must not recompile its regexes per line (the
 *    trailing-label scan used to build up to ~350 fresh [Regex]
 *    objects for every description line). The timing test is a
 *    coarse regression guard, not a benchmark: the bound is set
 *    far above the fixed cost and far below the old one.
 * 2. [parseDescriptionSectionsCached] memoises by description
 *    text, so re-opening a title (Back, then tap again; Similar
 *    round-trips) never re-parses, and the tap handler can
 *    prewarm the cache off the main thread before navigation.
 *    The cached result must be identical to a fresh parse.
 */
class DescriptionParsePerfRound65Test {

    // A realistic provider block: labelled lines, a trailing-label
    // line, quality/size lines, cast, plot, subtitle line.
    private val description = """
        نام اصلی: The Shawshank Redemption
        نام پارسی: رستگاری در شاوشنک
        امتیاز فیلم: 9.3/10
        ژانر: درام
        محصول کشور: امریکا
        زبان: انگلیسی
        رده سنی: R
        تاریخ انتشار: 1994
        مدت زمان: 142 دقیقه
        کارگردان: Frank Darabont
        ستارگان: Tim Robbins, Morgan Freeman, Bob Gunton, William Sadler, Clancy Brown
        کیفیت: 480-----720-----1080
        حجم: 450 مگابایت + 900 مگابایت + 1.8 گیگابایت
        فرمت: mkv
        8.4/10 امتیاز منتقدین:
        خلاصه داستان: اندی دوفرین، بانکداری جوان، به اتهام قتل همسرش به حبس ابد در زندان شاوشنک محکوم می‌شود. او در زندان با رد، زندانی قدیمی، دوست می‌شود و در طول سال‌ها با امید و صبر راهی برای آزادی پیدا می‌کند. این فیلم داستان امید، دوستی و رستگاری است و سال‌هاست در صدر فهرست بهترین فیلم‌های تاریخ سینما قرار دارد.
        زیرنویس چسبیده پارسی
    """.trimIndent()

    @Test
    fun cachedParseMatchesFreshParseAndIsMemoised() {
        val fresh = parseDescriptionSections(description)
        val cached = parseDescriptionSectionsCached(description)
        assertEquals(fresh, cached)
        // Second call returns the very same instance (no re-parse).
        assertSame(cached, parseDescriptionSectionsCached(description))
    }

    @Test
    fun cachedParseKeepsEveryField() {
        val parsed = parseDescriptionSectionsCached(description)
        val labels = parsed.fields.map { it.label }
        assertTrue("نام اصلی" in labels)
        assertTrue("نام پارسی" in labels)
        assertTrue(parsed.plot.contains("اندی دوفرین"))
    }

    @Test
    fun parseIsFastEnoughForFirstFrame() {
        // Warm up class loading / JIT, then time distinct parses
        // (suffix varies so the memo cache cannot help).
        repeat(3) { parseDescriptionSections(description + it) }
        val runs = 20
        val start = System.nanoTime()
        repeat(runs) { parseDescriptionSections(description + "x" + it) }
        val perParseMs = (System.nanoTime() - start) / 1_000_000.0 / runs
        println("parseDescriptionSections: $perParseMs ms/parse")
        assertTrue(
            "parse took $perParseMs ms — too slow for the details first frame",
            perParseMs < 25.0
        )
    }
}
