package com.namaplay.app.utils

import com.namaplay.app.downloads.downloadSpeedText
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Jason's hybrid-unit rule: in the Persian UI every size, speed,
 * bitrate, frame-rate and percent unit is Persian («۱٫۲ مگابایت
 * بر ثانیه», «۲٫۵ مگابیت بر ثانیه», «۲۴ فریم بر ثانیه», «۴۵٪»),
 * while short technical tokens (1080p, sp, dp, playback x,
 * codecs) and the whole English UI stay unchanged. The size
 * formatter is the single path behind Downloads
 * cards/groups/details/storage/notifications, Settings cache
 * and auto-cache chips and poster/cast quality sizes, so its
 * output is pinned here for every unit.
 */
class PersianUnitsTest {

    private val kb = 1024L
    private val mb = 1024L * 1024
    private val gb = 1024L * 1024 * 1024
    private val tb = 1024L * 1024 * 1024 * 1024

    @Test
    fun `size units are Persian in fa and Latin in en`() {
        assertEquals("۸۵۰ بایت", CacheUtils.formatSize(850, "fa"))
        assertEquals("850 B", CacheUtils.formatSize(850, "en"))
        assertEquals(
            "۵۱۲ کیلوبایت", CacheUtils.formatSize(512 * kb, "fa")
        )
        assertEquals("512 KB", CacheUtils.formatSize(512 * kb, "en"))
        assertEquals(
            "۷۵۱ مگابایت", CacheUtils.formatSize(751 * mb, "fa")
        )
        assertEquals("751 MB", CacheUtils.formatSize(751 * mb, "en"))
        // Decimal separator is «٫» in fa, "." in en.
        assertEquals(
            "۱٫۵ گیگابایت",
            CacheUtils.formatSize(3 * gb / 2, "fa")
        )
        assertEquals(
            "1.5 GB", CacheUtils.formatSize(3 * gb / 2, "en")
        )
        assertEquals(
            "۲ ترابایت", CacheUtils.formatSize(2 * tb, "fa")
        )
        assertEquals("2 TB", CacheUtils.formatSize(2 * tb, "en"))
        // A corrupt negative size still reads as zero.
        assertEquals("۰ بایت", CacheUtils.formatSize(-42, "fa"))
    }

    @Test
    fun `size ranges keep one Persian unit or carry both`() {
        assertEquals(
            "۱۸۷–۲۱۱ مگابایت",
            CacheUtils.formatSizeRange(187 * mb, 211 * mb, "fa")
        )
        assertEquals(
            "187–211 MB",
            CacheUtils.formatSizeRange(187 * mb, 211 * mb, "en")
        )
        assertEquals(
            "۸۸۱ مگابایت–۱٫۲ گیگابایت",
            CacheUtils.formatSizeRange(
                881 * mb, 1288490189L, "fa"
            )
        )
    }

    @Test
    fun `custom auto-cache amount is exact Persian megabytes`() {
        assertEquals(
            "۹۸۰۰ مگابایت", AutoCacheClear.formatCustomMb(9800, "fa")
        )
        assertEquals(
            "9800 MB", AutoCacheClear.formatCustomMb(9800, "en")
        )
    }

    @Test
    fun `download speed is per-second in words in fa`() {
        assertEquals(
            "⁨۱٫۲ مگابایت بر ثانیه⁩",
            downloadSpeedText(
                CacheUtils.formatSize(1258291L, "fa"), "fa"
            )
        )
        assertEquals(
            "⁦1.2 MB/s⁩",
            downloadSpeedText(
                CacheUtils.formatSize(1258291L, "en"), "en"
            )
        )
    }

    @Test
    fun `bitrate and frame rate are Persian in fa`() {
        assertEquals(
            "۲٫۵ مگابیت بر ثانیه", bitrateLabel(2_500_000, "fa")
        )
        assertEquals(
            "۳ مگابیت بر ثانیه", bitrateLabel(3_000_000, "fa")
        )
        assertEquals(
            "۸۰۰ کیلوبیت بر ثانیه", bitrateLabel(800_000, "fa")
        )
        assertEquals("2.5 Mbps", bitrateLabel(2_500_000, "en"))
        assertEquals("800 kbps", bitrateLabel(800_000, "en"))
        assertEquals("۲۴ فریم بر ثانیه", frameRateLabel(24f, "fa"))
        assertEquals("24 fps", frameRateLabel(24f, "en"))
    }

    @Test
    fun `percent sign is Persian in fa`() {
        assertEquals("۴۵٪", formatPercentText(45, "fa"))
        assertEquals("۱۰۰٪", formatPercentText(100, "fa"))
        assertEquals("45%", formatPercentText(45, "en"))
    }

    @Test
    fun `no percent surface keeps a Latin sign in code`() {
        // Brightness/volume indicators, controls opacity (panel
        // and Settings) and buffered percent all format through
        // formatPercentText; a raw "}%" template would put a
        // Latin sign back into the Persian UI.
        for (rel in listOf(
            "VideoPlayerActivity.kt",
            "components/PlayerPanel.kt",
            "screens/settings/PlayerSettingsScreen.kt"
        )) {
            val source = listOf(
                File("src/main/java/com/namaplay/app/$rel"),
                File("app/src/main/java/com/namaplay/app/$rel")
            ).firstOrNull { it.isFile }?.readText()
            assertTrue("source found: $rel", source != null)
            assertFalse(rel, source!!.contains("}%\""))
            assertTrue(rel, source.contains("formatPercentText("))
        }
    }

    @Test
    fun `persian strings carry no Latin size unit`() {
        val strings = listOf(
            File("src/main/res/values-fa/strings.xml"),
            File("app/src/main/res/values-fa/strings.xml")
        ).firstOrNull { it.isFile }?.readText()
        assertTrue("fa strings found", strings != null)
        assertFalse(strings!!.contains("(MB)"))
        assertTrue(strings.contains("حجم (مگابایت)"))
    }
}
