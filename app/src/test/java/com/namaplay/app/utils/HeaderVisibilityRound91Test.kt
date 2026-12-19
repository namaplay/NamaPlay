package com.namaplay.app.utils

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 91 — Jason's screenshot: the header pill was
 * almost empty in Persian, only the language button
 * visible; title, logo and theme were gone.
 *
 * Root cause: round 90 positioned each element with
 * Modifier.offset { IntOffset(physicalX, 0) }.
 * physicalX was already mirrored for RTL by
 * [HeaderOrderLogic.physicalX], but Modifier.offset is
 * layout-direction aware — in RTL it mirrors the x a
 * second time. Every element with physical x > 0 was
 * pushed left off the pill; only the element sitting
 * at physical x = 0 (the language button in Jason's
 * order) stayed. The pure-geometry tests all passed
 * because they never modelled the modifier's own
 * mirroring.
 *
 * Fix: Modifier.absoluteOffset, which applies the
 * physical x verbatim in both languages (the extra
 * actions already used it), and the inner content box
 * aligned AbsoluteAlignment.CenterLeft.
 *
 * These tests pin: (1) for ALL 24 permutations, RTL
 * and LTR, phone and TV widths, every element's
 * physical rect lies wholly inside the pill and all
 * four are present and distinct; (2) the default
 * order's physical rects are the original arrangement;
 * (3) a source guard so the direction-aware offset
 * can never return to the header element.
 */
class HeaderVisibilityRound91Test {

    private val eps = 0.01f
    private val clusterGap = 8f

    private fun permutations(): List<List<String>> {
        val result = mutableListOf<List<String>>()
        fun permute(prefix: List<String>, rest: List<String>) {
            if (rest.isEmpty()) {
                result.add(prefix)
                return
            }
            for (id in rest) permute(prefix + id, rest - id)
        }
        permute(emptyList(), HeaderOrderLogic.DEFAULT_ORDER)
        return result
    }

    @Test
    fun everyElementVisibleInsidePillAllPermutations() {
        assertEquals(24, permutations().size)
        for ((width, button) in listOf(
            364f to 40f, 312f to 40f, 880f to 48f)) {
            val widths = HeaderOrderLogic.elementWidths(75f, 48f, button)
            for (order in permutations()) {
                val starts = HeaderOrderLogic.slotStarts(
                    order, widths, clusterGap, width)
                for (isRtl in listOf(true, false)) {
                    val rects = order.map { id ->
                        val x = HeaderOrderLogic.physicalX(
                            starts.getValue(id),
                            widths.getValue(id), width, isRtl)
                        id to (x to x + widths.getValue(id))
                    }
                    assertEquals(
                        "elements missing: $order rtl=$isRtl",
                        HeaderOrderLogic.DEFAULT_ORDER.toSet(),
                        rects.map { it.first }.toSet())
                    for ((id, rect) in rects) {
                        assertTrue(
                            "$id off-pill left: $order rtl=$isRtl $rect",
                            rect.first >= -eps)
                        assertTrue(
                            "$id off-pill right: $order rtl=$isRtl $rect",
                            rect.second <= width + eps)
                        assertTrue(
                            "$id zero width: $order rtl=$isRtl",
                            rect.second > rect.first)
                    }
                    // Distinct slots: no two elements share
                    // the exact same physical rect.
                    assertEquals(
                        "duplicate rects: $order rtl=$isRtl",
                        rects.size,
                        rects.map { it.second }.toSet().size)
                }
            }
        }
    }

    @Test
    fun defaultOrderOriginalArrangementBothLanguages() {
        val width = 364f
        val widths = HeaderOrderLogic.elementWidths(75f, 48f, 40f)
        val starts = HeaderOrderLogic.slotStarts(
            HeaderOrderLogic.DEFAULT_ORDER, widths, clusterGap, width)
        fun physical(id: String, isRtl: Boolean) =
            HeaderOrderLogic.physicalX(
                starts.getValue(id), widths.getValue(id), width, isRtl)
        // Persian (RTL): title flush right, logo centred,
        // language+theme cluster at the left, theme flush.
        assertEquals(width - 75f, physical("title", true), eps)
        assertEquals((width - 48f) / 2f, physical("logo", true), eps)
        assertEquals(48f, physical("language", true), eps)
        assertEquals(0f, physical("theme", true), eps)
        // English (LTR): title flush left, logo centred,
        // language+theme cluster at the right, theme flush.
        assertEquals(0f, physical("title", false), eps)
        assertEquals((width - 48f) / 2f, physical("logo", false), eps)
        assertEquals(width - 88f, physical("language", false), eps)
        assertEquals(width - 40f, physical("theme", false), eps)
    }

    @Test
    fun headerElementUsesAbsoluteOffsetNotDirectionAwareOffset() {
        // Source guard for the exact round-90 defect: the
        // element's physical x must be applied with
        // absoluteOffset. Modifier.offset mirrors x in
        // RTL and pushed title/logo/theme off the pill.
        val relative = "app/src/main/java/com/namaplay/app/" +
            "components/MainSectionHeader.kt"
        var dir: File? = File("").absoluteFile
        var source: File? = null
        while (dir != null && source == null) {
            val candidate = File(dir, relative)
            if (candidate.isFile) source = candidate
            dir = dir.parentFile
        }
        assertTrue(
            "MainSectionHeader.kt not found from ${File("").absolutePath}",
            source != null)
        val text = source!!.readText()
        assertTrue(
            "header element must use absoluteOffset for physical x",
            text.contains(".absoluteOffset {\n" +
                "                IntOffset(animatedX.value.roundToInt(), 0)"))
        assertTrue(
            "direction-aware Modifier.offset must not return",
            !text.contains(".offset {"))
        assertTrue(
            "offset import must not return",
            !text.contains(
                "import androidx.compose.foundation.layout.offset"))
    }
}
