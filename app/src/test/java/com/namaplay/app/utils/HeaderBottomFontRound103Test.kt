package com.namaplay.app.utils

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import com.namaplay.app.components.HEADER_TITLE_MIN_FIT_SCALE
import com.namaplay.app.components.headerTitleCapPx
import com.namaplay.app.components.headerTitleNextFitScale
import com.namaplay.app.navigation.bottomBarLabelStyle
import java.io.File
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 103 — (1) bottom-bar labels ignored the app font
 * setting (bare TextStyle, no fontFamily → system font);
 * (2) header title «دانلودها» still truncated to «دانلود...»
 * after rounds 100/102: the title box was exactly the
 * measured width (zero slack) while the fit check compared
 * against the cap, the 40% cap was narrower than the space
 * before the centred logo, and the 0.55 fit floor could stop
 * the shrink while still too wide.
 */
class HeaderBottomFontRound103Test {

    @Test
    fun bottomBarLabelStyleKeepsAppFontFamily() {
        // The theme label style carries the user's app font;
        // deriving from it must preserve the family exactly,
        // at the bar's historical 11sp/13sp metrics and with
        // no letter tracking (0.5sp would disconnect Persian).
        val base = TextStyle(
            fontFamily = FontFamily.Serif,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.5.sp
        )
        val style = bottomBarLabelStyle(base)
        assertEquals(FontFamily.Serif, style.fontFamily)
        assertEquals(11.sp, style.fontSize)
        assertEquals(13.sp, style.lineHeight)
        assertEquals(0.sp, style.letterSpacing)
    }

    @Test
    fun titleCapIsWiderThanRound101ButNeverReachesLogo() {
        // A26-class phone: ~363dp pill interior, 48dp logo,
        // 40dp buttons (density 1 in this pure test).
        val cap = headerTitleCapPx(363f, 48f, 40f) { it }
        assertEquals(153.5f, cap, 0.01f)
        assertTrue("wider than round 101's 40%", cap > 363f * 0.40f)
        // Title box ends before the centred logo starts.
        assertTrue(cap < (363f - 48f) / 2f)
        // With the 30dp icon, «دانلودها» gets 123.5dp of text
        // room instead of round 101's ~115dp.
        assertEquals(123.5f, cap - 30f, 0.01f)

        // Narrow phone: still ends before the logo.
        val narrow = headerTitleCapPx(280f, 48f, 40f) { it }
        assertTrue(narrow < (280f - 48f) / 2f)
        // TV: absolute cap binds, arrangement unchanged.
        assertEquals(220f, headerTitleCapPx(1800f, 48f, 48f) { it }, 0.01f)
        // Degenerate width never returns a non-positive cap.
        assertTrue(headerTitleCapPx(10f, 48f, 40f) { it } >= 1f)
    }

    @Test
    fun fitStepShrinksBelowOldFloorAndConverges() {
        // Already fits: scale untouched (full-size titles).
        assertEquals(1f, headerTitleNextFitScale(1f, 300f, 304f), 0f)
        // The old 0.55 floor is no longer a stop: a title
        // still too wide at 0.55 keeps shrinking.
        val below = headerTitleNextFitScale(0.55f, 200f, 150f)
        assertTrue(below < 0.55f)
        assertTrue(below >= HEADER_TITLE_MIN_FIT_SCALE)
        assertEquals(0.40f, HEADER_TITLE_MIN_FIT_SCALE, 0f)

        // Simulate non-linear Persian shaping (width grows
        // slower than scale): iterating the step against
        // fresh measurements converges to a fit even when
        // the title starts 2.2x too wide for its box.
        val measured = 660f
        val target = 300f
        var scale = 1f
        repeat(16) {
            val fitted = measured * scale.toDouble().pow(0.95).toFloat()
            scale = headerTitleNextFitScale(scale, fitted, target)
        }
        val finalFitted = measured * scale.toDouble().pow(0.95).toFloat()
        assertTrue(
            "fitted $finalFitted must fit target $target",
            finalFitted <= target
        )
        assertTrue(scale >= HEADER_TITLE_MIN_FIT_SCALE)
    }

    private fun sourceText(relative: String): String {
        var dir: File? = File("").absoluteFile
        var source: File? = null
        while (dir != null && source == null) {
            val candidate = File(dir, relative)
            if (candidate.isFile) source = candidate
            dir = dir.parentFile
        }
        assertTrue("$relative not found", source != null)
        return source!!.readText()
    }

    @Test
    fun headerTitleNeverEllipsisesAndBottomLabelsUseThemeFont() {
        val header = sourceText(
            "app/src/main/java/com/namaplay/app/components/" +
                "MainSectionHeader.kt"
        )
        // No ellipsis anywhere in the header: section titles
        // draw whole (fit + Visible), fa and en.
        assertFalse(header.contains("TextOverflow.Ellipsis"))
        assertTrue(header.contains("overflow = TextOverflow.Visible"))
        // Fresh measurement each composition (no remembered
        // width to go stale when the app font loads/changes).
        assertFalse(header.contains("remember(title, titleStyle"))

        val bottom = sourceText(
            "app/src/main/java/com/namaplay/app/navigation/" +
                "BottomNavigation.kt"
        )
        // Labels derive from the theme typography (app font),
        // never a bare TextStyle again.
        assertTrue(bottom.contains("bottomBarLabelStyle("))
        assertTrue(bottom.contains("MaterialTheme.typography"))
        assertFalse(
            bottom.contains(
                "style = TextStyle(\n" +
                    "                                                fontSize = 11.sp"
            )
        )
    }
}
