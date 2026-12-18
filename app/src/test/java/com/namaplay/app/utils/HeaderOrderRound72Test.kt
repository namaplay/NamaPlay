package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 72 (Worker B) — header pill element reorder: order
 * sanitising, the slot-anchor layout solver, drag-step math
 * (including RTL sign), TV move steps and backup resolution.
 *
 * Geometry below is in dp-as-px for a 312dp-wide pill interior
 * (360dp phone − 16dp pill margins − 8dp inner padding): title
 * reserved 38% = 118.56, logo 48, discs 40, cluster gap 8.
 */
class HeaderOrderRound72Test {

    private val width = 312f
    private val titleReserved = width * 0.38f
    private val logo = 48f
    private val button = 40f
    private val gap = 8f
    private val eps = 0.01f

    private fun layout(
        order: List<String>,
        extraWidth: Float = 0f,
        extraPreferredX: Float = 0f,
        pillWidth: Float = width,
        buttonSize: Float = button
    ) = HeaderOrderLogic.layout(
        order = order,
        widthPx = pillWidth,
        titleReservedPx = pillWidth * 0.38f,
        logoPx = logo,
        buttonPx = buttonSize,
        extraWidthPx = extraWidth,
        extraPreferredXPx = extraPreferredX,
        gapPx = gap
    )

    private fun drag(
        order: List<String>,
        dragged: String,
        offset: Float,
        deltaPhysical: Float,
        isRtl: Boolean = false,
        extraWidth: Float = 0f,
        extraPreferredX: Float = 0f
    ) = HeaderOrderLogic.dragStep(
        order = order,
        draggedId = dragged,
        offsetLogicalPx = offset,
        deltaPhysicalPx = deltaPhysical,
        isRtl = isRtl,
        widthPx = width,
        titleReservedPx = titleReserved,
        logoPx = logo,
        buttonPx = button,
        extraWidthPx = extraWidth,
        extraPreferredXPx = extraPreferredX,
        gapPx = gap
    )

    // ---- order sanitising / backup resolution ----

    @Test
    fun defaultOrderIsPreRound72Pill() {
        assertEquals(
            listOf("title", "logo", "language", "theme"),
            HeaderOrderLogic.DEFAULT_ORDER
        )
    }

    @Test
    fun sanitizeNeverDropsOrDuplicates() {
        assertEquals(
            HeaderOrderLogic.DEFAULT_ORDER,
            HeaderOrderLogic.sanitize(emptyList())
        )
        assertEquals(
            listOf("theme", "title", "logo", "language"),
            HeaderOrderLogic.sanitize(listOf("theme", "theme", "bogus", "title"))
        )
        assertEquals(
            listOf("logo", "theme", "title", "language"),
            HeaderOrderLogic.sanitize(listOf("logo", "theme", "title", "language"))
        )
    }

    @Test
    fun oldBackupNullRestoresDefaultOrder() {
        assertEquals(
            HeaderOrderLogic.DEFAULT_ORDER,
            HeaderOrderLogic.resolveBackup(null)
        )
        assertEquals(
            listOf("theme", "language", "logo", "title"),
            HeaderOrderLogic.resolveBackup(
                listOf("theme", "language", "logo", "title"))
        )
    }

    @Test
    fun encodeDecodeRoundTrip() {
        val order = listOf("theme", "title", "logo", "language")
        assertEquals(order, HeaderOrderLogic.decode(HeaderOrderLogic.encode(order)))
        assertEquals(emptyList<String>(), HeaderOrderLogic.decode(null))
        assertEquals(
            listOf("logo", "title"),
            HeaderOrderLogic.decode(" logo, title ,logo,")
        )
    }

    @Test
    fun backupJsonRoundTripCarriesHeaderOrder() {
        val data = BackupUtils.BackupData(
            preferences = BackupUtils.BackupPreferences(
                headerElementOrder = listOf("theme", "language", "logo", "title")
            )
        )
        val parsed = BackupUtils.parseBackupData(BackupUtils.encodeBackupData(data))
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        val restored = (parsed as BackupUtils.BackupParseResult.Ok)
            .data.preferences?.headerElementOrder
        assertEquals(listOf("theme", "language", "logo", "title"), restored)
    }

    @Test
    fun backupJsonWithoutHeaderOrderDecodesNull() {
        // A pre-round-72 backup has no headerElementOrder key at all.
        val parsed = BackupUtils.parseBackupData(
            """{"formatVersion":1,"preferences":{}}"""
        )
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        val restored = (parsed as BackupUtils.BackupParseResult.Ok)
            .data.preferences?.headerElementOrder
        assertEquals(null, restored)
        assertEquals(
            HeaderOrderLogic.DEFAULT_ORDER,
            HeaderOrderLogic.resolveBackup(restored)
        )
    }

    // ---- TV move menu steps ----

    @Test
    fun moveStepsAndEnds() {
        val order = HeaderOrderLogic.DEFAULT_ORDER
        assertEquals(
            listOf("logo", "title", "language", "theme"),
            HeaderOrderLogic.move(order, "title", 1)
        )
        assertEquals(
            listOf("title", "language", "logo", "theme"),
            HeaderOrderLogic.move(order, "logo", 1)
        )
        assertEquals(order, HeaderOrderLogic.move(order, "title", -1))
        assertEquals(order, HeaderOrderLogic.move(order, "theme", 1))
        assertEquals(order, HeaderOrderLogic.move(order, "bogus", 1))
    }

    // ---- layout solver: default pill exact in fa and en ----

    @Test
    fun defaultLayoutMatchesPreRound72Pill() {
        val result = layout(HeaderOrderLogic.DEFAULT_ORDER)
        // Title at the start edge, logo centred in the whole
        // width, language inner, theme flush at the end edge with
        // the 8dp cluster gap — the old pill, pixel for pixel.
        assertEquals(0f, result.positions.getValue("title"), eps)
        assertEquals(132f, result.positions.getValue("logo"), eps)
        assertEquals(
            width / 2f,
            result.positions.getValue("logo") + logo / 2f, eps
        )
        assertEquals(224f, result.positions.getValue("language"), eps)
        assertEquals(272f, result.positions.getValue("theme"), eps)
        assertEquals(
            gap,
            result.positions.getValue("theme") -
                (result.positions.getValue("language") + button),
            eps
        )
        assertEquals(null, result.extraX)
    }

    @Test
    fun defaultLayoutMirrorsInRtl() {
        val result = layout(HeaderOrderLogic.DEFAULT_ORDER)
        fun physical(id: String, isRtl: Boolean) = HeaderOrderLogic.physicalX(
            result.positions.getValue(id),
            result.widths.getValue(id), width, isRtl
        )
        // English (LTR): title left, theme at the right edge.
        assertEquals(0f, physical("title", false), eps)
        assertEquals(width - button, physical("theme", false), eps)
        // Persian (RTL): same logical order mirrored — title at
        // the right, logo still centred, theme at the left edge,
        // language inner (to its right).
        assertEquals(
            width - titleReserved, physical("title", true), eps)
        assertEquals(132f, physical("logo", true), eps)
        assertEquals(48f, physical("language", true), eps)
        assertEquals(0f, physical("theme", true), eps)
    }

    @Test
    fun defaultLayoutWithExtraActionMatchesOldPill() {
        // Live TV phone: 40dp help flush against the cluster.
        val withActions = layout(
            HeaderOrderLogic.DEFAULT_ORDER,
            extraWidth = 40f,
            extraPreferredX = width - (button * 2 + gap) - 40f
        )
        assertEquals(184f, withActions.extraX!!, eps)
        assertEquals(0f, withActions.positions.getValue("title"), eps)
        assertEquals(132f, withActions.positions.getValue("logo"), eps)
        assertEquals(224f, withActions.positions.getValue("language"), eps)
        assertEquals(272f, withActions.positions.getValue("theme"), eps)
        // Discover Live TV tab: 40dp overlay one gap before the cluster.
        val withOverlay = layout(
            HeaderOrderLogic.DEFAULT_ORDER,
            extraWidth = 40f,
            extraPreferredX = width - (button * 2 + gap) - gap - 40f
        )
        assertEquals(176f, withOverlay.extraX!!, eps)
        assertEquals(132f, withOverlay.positions.getValue("logo"), eps)
        assertEquals(224f, withOverlay.positions.getValue("language"), eps)
    }

    @Test
    fun tvDefaultLayoutMatchesOldPill() {
        // TV: 880dp interior, 48dp discs, 48dp refresh action.
        val tvWidth = 880f
        val result = layout(
            HeaderOrderLogic.DEFAULT_ORDER,
            extraWidth = 48f,
            extraPreferredX = tvWidth - (48f * 2 + gap) - 48f,
            pillWidth = tvWidth,
            buttonSize = 48f
        )
        assertEquals(0f, result.positions.getValue("title"), eps)
        assertEquals(tvWidth / 2f - logo / 2f,
            result.positions.getValue("logo"), eps)
        assertEquals(728f, result.extraX!!, eps)
        assertEquals(776f, result.positions.getValue("language"), eps)
        assertEquals(832f, result.positions.getValue("theme"), eps)
    }

    @Test
    fun everyPermutationFitsWithoutOverlap() {
        val ids = HeaderOrderLogic.DEFAULT_ORDER
        val permutations = ArrayList<List<String>>()
        fun permute(prefix: List<String>, rest: List<String>) {
            if (rest.isEmpty()) {
                permutations.add(prefix)
                return
            }
            for (id in rest) permute(prefix + id, rest - id)
        }
        permute(emptyList(), ids)
        assertEquals(24, permutations.size)
        for (order in permutations) {
            for (extra in listOf(0f, 40f)) {
                val result = layout(
                    order,
                    extraWidth = extra,
                    extraPreferredX = width - (button * 2 + gap) - extra
                )
                // First flush at start, last flush at end.
                assertEquals(
                    "$order extra=$extra first",
                    0f, result.positions.getValue(order.first()), eps
                )
                assertEquals(
                    "$order extra=$extra last",
                    width,
                    result.positions.getValue(order.last()) +
                        result.widths.getValue(order.last()),
                    eps
                )
                // Sequence (with the extra between slots 1 and 2)
                // is strictly non-overlapping inside the pill, and
                // the title keeps its full reserved width.
                val sequence = ArrayList<Pair<Float, Float>>()
                sequence.add(result.positions.getValue(order[0]) to
                    result.widths.getValue(order[0]))
                sequence.add(result.positions.getValue(order[1]) to
                    result.widths.getValue(order[1]))
                if (extra > 0f) sequence.add(result.extraX!! to extra)
                sequence.add(result.positions.getValue(order[2]) to
                    result.widths.getValue(order[2]))
                sequence.add(result.positions.getValue(order[3]) to
                    result.widths.getValue(order[3]))
                for (i in 0 until sequence.lastIndex) {
                    val (x, w) = sequence[i]
                    // Beside the extra action a 4dp transparent
                    // box-edge overlap is allowed (the round-65
                    // overlay position); elements never overlap
                    // each other.
                    val allowance = if (extra > 0f && (i == 1 || i == 2))
                        gap / 2f else 0f
                    assertTrue(
                        "$order extra=$extra overlap at $i",
                        x + w <= sequence[i + 1].first + allowance + eps
                    )
                }
                assertEquals(
                    "$order extra=$extra title width",
                    titleReserved, result.widths.getValue("title"), eps
                )
            }
        }
    }

    @Test
    fun titleInEndSlotKeepsFullWidth() {
        // Name dragged to the end: it keeps its 38% span flush at
        // the end edge and the discs/logo pack toward the start
        // instead of the title ellipsising to disc width.
        val order = listOf("theme", "logo", "language", "title")
        val result = layout(order)
        assertEquals(
            width - titleReserved,
            result.positions.getValue("title"), eps
        )
        assertEquals(titleReserved, result.widths.getValue("title"), eps)
        assertEquals(0f, result.positions.getValue("theme"), eps)
    }

    @Test
    fun narrowPillShrinksTitleReservedWidthOnly() {
        val narrow = 220f
        val result = layout(
            HeaderOrderLogic.DEFAULT_ORDER, pillWidth = narrow)
        val total = result.widths.values.sum()
        assertTrue(total <= narrow)
        assertTrue(result.widths.getValue("title") < narrow * 0.38f)
        assertEquals(logo, result.widths.getValue("logo"), eps)
        assertEquals(button, result.widths.getValue("theme"), eps)
    }

    // ---- drag math ----

    @Test
    fun dragLogoPastLanguageSwapsOnce() {
        // Logo centre 156; language span starts 224, entry
        // threshold 224 + 10% of 40 = 228. A 60dp drag (centre
        // 216) has not entered; 80dp (centre 236) swaps.
        val small = drag(HeaderOrderLogic.DEFAULT_ORDER, "logo", 0f, 60f)
        assertEquals(HeaderOrderLogic.DEFAULT_ORDER, small.order)
        assertEquals(60f, small.offsetLogicalPx, eps)
        val big = drag(HeaderOrderLogic.DEFAULT_ORDER, "logo", 0f, 80f)
        assertEquals(
            listOf("title", "language", "logo", "theme"), big.order)
        // Visual position is continuous across the swap: laid-out
        // x (216 in the new order) + offset = old x (132) + 80.
        val newLayout = layout(big.order)
        assertEquals(
            212f,
            newLayout.positions.getValue("logo") + big.offsetLogicalPx,
            eps
        )
    }

    @Test
    fun dragThemePastLanguageSwapsCluster() {
        val step = drag(HeaderOrderLogic.DEFAULT_ORDER, "theme", 0f, -60f)
        assertEquals(
            listOf("title", "logo", "theme", "language"), step.order)
        // Cluster gap survives the swap.
        val result = layout(step.order)
        assertEquals(
            gap,
            result.positions.getValue("language") -
                (result.positions.getValue("theme") + button),
            eps
        )
    }

    @Test
    fun dragTitlePastLogoSwaps() {
        val step = drag(HeaderOrderLogic.DEFAULT_ORDER, "title", 0f, 90f)
        assertEquals(
            listOf("logo", "title", "language", "theme"), step.order)
    }

    @Test
    fun fastDragCrossesMultipleSlots() {
        val step = drag(HeaderOrderLogic.DEFAULT_ORDER, "title", 0f, 400f)
        assertEquals("title", step.order.last())
        // The dragged centre is clamped inside the pill (the
        // wide title itself may overshoot the edge mid-drag).
        val result = layout(step.order)
        val visualCenter = result.positions.getValue("title") +
            titleReserved / 2f + step.offsetLogicalPx
        assertTrue(visualCenter >= 0f)
        assertTrue(visualCenter <= width + eps)
    }

    @Test
    fun swapDoesNotOscillateOnSmallReverse() {
        val swapped = drag(HeaderOrderLogic.DEFAULT_ORDER, "logo", 0f, 80f)
        assertEquals(
            listOf("title", "language", "logo", "theme"), swapped.order)
        // A small drag back must not swap straight back.
        val back = drag(swapped.order, "logo", swapped.offsetLogicalPx, -10f)
        assertEquals(swapped.order, back.order)
        // A deliberate drag back across the language span does.
        val farBack = drag(swapped.order, "logo", swapped.offsetLogicalPx, -90f)
        assertEquals(HeaderOrderLogic.DEFAULT_ORDER, farBack.order)
    }

    @Test
    fun rtlDragSignIsMirrored() {
        // In RTL the end edge is on the physical left: dragging
        // the logo physically left moves it logically later, past
        // the language button (which sits to its physical left).
        val left = drag(
            HeaderOrderLogic.DEFAULT_ORDER, "logo", 0f, -80f, isRtl = true)
        assertEquals(
            listOf("title", "language", "logo", "theme"), left.order)
        // Dragging physically right moves it logically earlier,
        // past the title.
        // Round 87: swap fires when the trailing edge passes the
        // title's centre, so this needs a longer drag than the old
        // reserved-span centre threshold did.
        val right = drag(
            HeaderOrderLogic.DEFAULT_ORDER, "logo", 0f, 110f, isRtl = true)
        assertEquals(
            listOf("logo", "title", "language", "theme"), right.order)
    }

    @Test
    fun dragWithExtraActionNeverOverlapsIt() {
        // Title dragged to the end on a screen with the 40dp help
        // action: final layout keeps every span disjoint.
        val step = drag(
            HeaderOrderLogic.DEFAULT_ORDER, "title", 0f, 400f,
            extraWidth = 40f,
            extraPreferredX = width - (button * 2 + gap) - 40f
        )
        assertEquals("title", step.order.last())
        val result = layout(
            step.order, extraWidth = 40f,
            extraPreferredX = width - (button * 2 + gap) - 40f
        )
        val spans = result.positions.map { (id, x) ->
            x to x + result.widths.getValue(id)
        }
        val sorted = spans.sortedBy { it.first }
        for (i in 0 until sorted.lastIndex) {
            assertTrue(sorted[i].second <= sorted[i + 1].first + eps)
        }
        // The extra action overlaps no element by more than the
        // 4dp transparent box-edge allowance.
        for ((start, end) in spans) {
            val overlap = minOf(end, result.extraX!! + 40f) -
                maxOf(start, result.extraX!!)
            assertTrue(overlap <= gap / 2f + eps)
        }
    }

    @Test
    fun dragUnknownIdIsNoOp() {
        val step = drag(HeaderOrderLogic.DEFAULT_ORDER, "bogus", 5f, 50f)
        assertEquals(HeaderOrderLogic.DEFAULT_ORDER, step.order)
        assertEquals(5f, step.offsetLogicalPx, eps)
    }
}
