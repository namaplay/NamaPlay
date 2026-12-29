package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 72 (Worker B) — header pill element reorder: order
 * sanitising, TV move steps and backup resolution. Round 90
 * restored the original arrangement as fixed slot anchors
 * in every permutation (all-24 layout + drag:
 * HeaderFixedSlotsTest); the geometry tests below
 * pin the default pill.
 *
 * Geometry below is in dp-as-px for a 312dp-wide pill
 * interior (360dp phone − 16dp pill margins − 8dp inner
 * padding): app-name title 75, logo 48, discs 40,
 * cluster gap 8.
 */
class HeaderOrderTest {

    private val width = 312f
    private val title = 75f
    private val logo = 48f
    private val button = 40f
    private val clusterGap = 8f
    private val eps = 0.01f

    // ---- order sanitising / backup resolution ----

    @Test
    fun defaultOrderIsLegacyPill() {
        assertEquals(
            listOf("logo", "title", "language", "theme"),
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
            listOf("logo", "language", "title", "theme"),
            HeaderOrderLogic.move(order, "title", 1)
        )
        assertEquals(
            listOf("title", "logo", "language", "theme"),
            HeaderOrderLogic.move(order, "logo", 1)
        )
        assertEquals(order, HeaderOrderLogic.move(order, "logo", -1))
        assertEquals(order, HeaderOrderLogic.move(order, "theme", 1))
        assertEquals(order, HeaderOrderLogic.move(order, "bogus", 1))
    }

    // ---- fixed original slots (round 90) ----

    private fun widths(buttonSize: Float = button) =
        HeaderOrderLogic.elementWidths(title, logo, buttonSize)

    @Test
    fun defaultLayoutOriginalArrangement() {
        val starts = HeaderOrderLogic.slotStarts(
            HeaderOrderLogic.DEFAULT_ORDER, widths(), clusterGap, width)
        // Title flush start, logo centred, language+theme
        // clustered at the end with 8dp between them.
        assertEquals(0f, starts.getValue("logo"), eps)
        assertEquals(logo + clusterGap, starts.getValue("title"), eps)
        assertEquals(
            width - button * 2f - clusterGap,
            starts.getValue("language"), eps)
        assertEquals(width - button, starts.getValue("theme"), eps)
    }

    @Test
    fun defaultLayoutMirrorsInRtl() {
        val widths = widths()
        val starts = HeaderOrderLogic.slotStarts(
            HeaderOrderLogic.DEFAULT_ORDER, widths, clusterGap, width)
        fun physical(id: String, isRtl: Boolean) = HeaderOrderLogic.physicalX(
            starts.getValue(id), widths.getValue(id), width, isRtl
        )
        // English (LTR): title at the left edge, theme at
        // the right edge.
        assertEquals(logo + clusterGap, physical("title", false), eps)
        assertEquals(0f, physical("logo", false), eps)
        assertEquals(width - button, physical("theme", false), eps)
        // Persian (RTL): title flush right, logo centred,
        // theme flush left, language 8dp inside it.
        assertEquals(width - logo - clusterGap - title, physical("title", true), eps)
        assertEquals(width - logo, physical("logo", true), eps)
        assertEquals(0f, physical("theme", true), eps)
        assertEquals(button + clusterGap, physical("language", true), eps)
    }

    @Test
    fun extraActionAtOriginalSpotBeforeCluster() {
        // 364dp interior: help (40) ends 8dp before the
        // original cluster, clearing the centred logo; a
        // stacked overlay sits 8dp further toward centre.
        val pillWidth = 364f
        val helpX = HeaderOrderLogic.extraActionLogicalX(
            pillWidth, button, clusterGap, 40f)
        assertEquals(pillWidth - 88f - 8f - 40f, helpX, eps)
        assertTrue(helpX >= logo + clusterGap + title)
        val overlayX = HeaderOrderLogic.extraActionLogicalX(
            pillWidth, button, clusterGap, 40f,
            offsetFromClusterPx = 48f)
        assertEquals(helpX - 48f, overlayX, eps)
    }

    @Test
    fun tvLayoutOriginalArrangementWidePill() {
        // 880dp TV interior, 48dp discs: same original
        // arrangement at any width — title flush start,
        // logo centred, cluster flush end (no centring of
        // the whole group, no stretched gaps).
        val tvWidth = 880f
        val starts = HeaderOrderLogic.slotStarts(
            HeaderOrderLogic.DEFAULT_ORDER, widths(48f),
            clusterGap, tvWidth)
        assertEquals(0f, starts.getValue("logo"), eps)
        assertEquals(logo + clusterGap, starts.getValue("title"), eps)
        assertEquals(
            tvWidth - 48f * 2f - clusterGap,
            starts.getValue("language"), eps)
        assertEquals(tvWidth - 48f, starts.getValue("theme"), eps)
    }

    @Test
    fun everyPermutationOccupiesFixedSlotsWithoutOverlap() {
        val widths = widths()
        fun permute(prefix: List<String>, rest: List<String>) {
            if (rest.isEmpty()) {
                val starts = HeaderOrderLogic.slotStarts(
                    prefix, widths, clusterGap, width)
                assertEquals(0f, starts.getValue(prefix[0]), eps)
                assertEquals(
                    widths.getValue(prefix[0]) + clusterGap,
                    starts.getValue(prefix[1]), eps)
                assertEquals(
                    width - widths.getValue(prefix[3]),
                    starts.getValue(prefix[3]), eps)
                assertEquals(
                    clusterGap,
                    starts.getValue(prefix[3]) -
                        (starts.getValue(prefix[2]) +
                            widths.getValue(prefix[2])),
                    eps)
                val intervals = prefix.map {
                    starts.getValue(it) to
                        starts.getValue(it) + widths.getValue(it)
                }.sortedBy { it.first }
                for (i in 0 until intervals.lastIndex) {
                    assertTrue(intervals[i].second <= intervals[i + 1].first + eps)
                }
                return
            }
            for (id in rest) permute(prefix + id, rest - id)
        }
        permute(emptyList(), HeaderOrderLogic.DEFAULT_ORDER)
    }
}

/** Round 100: header title auto-fit (no truncation). */
class HeaderTitleFitTest {
    @org.junit.Test
    fun `short title keeps full size, long title scales to fit`() {
        org.junit.Assert.assertEquals(
            1f, HeaderOrderLogic.titleFitScale(100f, 130f), 0.001f
        )
        // «آخرین تماشاها» wider than its slot: scales to fit
        // with the round-101 safety margin (exact fit still
        // ellipsised «دانلودها» on the phone).
        org.junit.Assert.assertEquals(
            130f * HeaderOrderLogic.TITLE_FIT_SAFETY / 160f,
            HeaderOrderLogic.titleFitScale(160f, 130f), 0.001f
        )
        // A title at 95% of the slot also scales a touch
        // instead of risking the ellipsis.
        org.junit.Assert.assertTrue(
            HeaderOrderLogic.titleFitScale(123.5f, 130f) < 1f
        )
        // Floor keeps pathological titles readable.
        org.junit.Assert.assertEquals(
            HeaderOrderLogic.TITLE_MIN_FIT_SCALE,
            HeaderOrderLogic.titleFitScale(400f, 130f), 0.001f
        )
        org.junit.Assert.assertEquals(
            1f, HeaderOrderLogic.titleFitScale(0f, 130f), 0.001f
        )
    }
}
