package com.namaplay.app.components

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sign

/**
 * Round 49, item 2 — edge auto-scroll for horizontal drag-reorder rows
 * (the Search/Explore filter pills, and the Favourites playlist chips,
 * which share the same chip-drag mechanism).
 *
 * ROOT CAUSE of "a pill cannot be moved quickly / far": while dragging,
 * the row's own scroll was locked (`userScrollEnabled = false`) and
 * there was no edge auto-scroll, so the dragged pill could only travel
 * as far as the finger could move inside the viewport. Filter pills are
 * 150dp wide, so barely two and a half are visible on a phone: one
 * gesture could swap a pill past at most ~2 neighbours, and reaching
 * the other end of the row took several pick-up-drag-drop cycles. The
 * swap threshold made it feel slower still (see
 * [FilterPillOrder.chipStep]).
 *
 * Mechanism: while a drag is active and the finger is held inside an
 * edge zone of the row, the row scrolls continuously under the
 * stationary finger (programmatic `scrollBy`, which the locked
 * `userScrollEnabled` does not block), faster the closer the finger is
 * to the edge. The consumed scroll is fed back into the drag offset so
 * the dragged pill stays under the finger while its slot travels, and
 * the existing chip-step math swaps neighbours as the slot passes
 * them — so one held gesture can carry a pill the full row.
 *
 * Signs (the round-47 RTL lesson, applied to scrolling):
 * - Velocity here is PHYSICAL: negative near the left edge (reveal
 *   content on the left), positive near the right edge.
 * - `LazyListState.scrollBy` takes a LOGICAL delta: positive scrolls
 *   toward the end of the list. In LTR the end is on the right, in RTL
 *   on the left, so the scroll delta is the physical velocity negated
 *   in RTL ([scrollDeltaPx]).
 * - As the row scrolls, the dragged pill's slot moves physically
 *   opposite to the revealed content; to keep the pill under the
 *   stationary finger the drag offset must grow in the PHYSICAL
 *   direction of the finger's edge by the amount actually consumed
 *   ([offsetDeltaPx]). Using the consumed amount (not the requested
 *   one) means hitting the row end feeds no phantom offset, so the
 *   pill neither drifts from the finger nor swaps past the end.
 */
internal object DragEdgeAutoScroll {

    /** Width of the edge zone at each end of the row, in dp. */
    const val EDGE_ZONE_DP = 72f

    /**
     * Scroll speed with the finger right at (or beyond) the edge, in
     * dp per second. A filter-pill pitch is 158dp, so at full speed a
     * pill crosses ~6 neighbours a second and the whole row in about
     * a second and a half; easing the finger inward slows it smoothly
     * for a precise stop.
     */
    const val MAX_SPEED_DP_PER_SEC = 950f

    /**
     * Signed physical auto-scroll velocity in px/sec for a finger at
     * [fingerXPx] (window coordinates) over a row spanning
     * [rowLeftPx]..[rowRightPx]. Zero outside the edge zones (and for
     * a NaN finger position, i.e. no drag tracked); ramps from 0 at
     * the inner boundary of a zone to [maxSpeedPxPerSec] at the edge,
     * clamped there if the finger goes past the edge. If the row is
     * narrower than two zones, the nearer edge wins.
     */
    fun velocityPxPerSec(
        fingerXPx: Float,
        rowLeftPx: Float,
        rowRightPx: Float,
        edgeZonePx: Float,
        maxSpeedPxPerSec: Float
    ): Float {
        if (edgeZonePx <= 0f || maxSpeedPxPerSec <= 0f ||
            rowRightPx <= rowLeftPx || fingerXPx.isNaN()
        ) {
            return 0f
        }
        val distToLeft = fingerXPx - rowLeftPx
        val distToRight = rowRightPx - fingerXPx
        fun speed(distToEdge: Float): Float {
            // 0 at the zone boundary, 1 at (or past) the edge. The
            // exponent keeps the inner half of the zone slow and
            // controllable, with the speed near the edge.
            val penetration = (1f - distToEdge / edgeZonePx).coerceIn(0f, 1f)
            return maxSpeedPxPerSec * penetration.pow(1.25f)
        }
        return when {
            distToLeft < edgeZonePx && distToLeft <= distToRight ->
                -speed(distToLeft)
            distToRight < edgeZonePx -> speed(distToRight)
            else -> 0f
        }
    }

    /**
     * Round 80, item 7 — direction gate on [velocityPxPerSec].
     *
     * The velocity above is a function of finger POSITION only, so
     * picking up the item at a row edge starts the drag with the
     * finger already deep inside that edge's zone: dragging it
     * INWARD toward its neighbour (Iran toward Azerbaijan in
     * Persian) auto-scrolled the row back toward the start edge
     * whenever the row was not exactly at its start, feeding an
     * offset opposite the finger — the item lagged, fought the
     * swap, and could be pushed back over the reverse threshold.
     * The whole edge swap happens inside the 72dp zone (a country
     * swaps after ~54dp of travel), so the fight covered the
     * entire gesture.
     *
     * Auto-scroll may only amplify the direction the finger has
     * actually travelled since pickup: [netFingerDisplacementPx]
     * is the finger's physical displacement from its drag-start x
     * (current finger x − start finger x, both window
     * coordinates). A velocity toward the edge the finger has
     * moved toward passes unchanged — including holding still at
     * that edge after dragging there, where the displacement
     * stays pointed at it — while a velocity toward the opposite
     * edge, or any velocity before the finger has moved at all,
     * is suppressed. Reversing the drag across the pickup point
     * flips the gate, so carrying an item back the other way
     * still auto-scrolls once the finger has genuinely travelled
     * that way.
     */
    fun gatedVelocityPxPerSec(
        velocityPxPerSec: Float,
        netFingerDisplacementPx: Float
    ): Float = if (
        velocityPxPerSec == 0f ||
        netFingerDisplacementPx.isNaN() ||
        sign(velocityPxPerSec) != sign(netFingerDisplacementPx)
    ) {
        0f
    } else {
        velocityPxPerSec
    }

    /**
     * The `scrollBy` delta for one frame: logical (positive = toward
     * the end of the list), so the physical [velocityPxPerSec] is
     * negated in RTL, where the end of the row is on the left.
     */
    fun scrollDeltaPx(
        velocityPxPerSec: Float,
        isRtl: Boolean,
        frameSeconds: Float
    ): Float = (if (isRtl) -velocityPxPerSec else velocityPxPerSec) *
        frameSeconds.coerceAtLeast(0f)

    /**
     * Drag-offset delta to apply after the row actually consumed
     * [consumedScrollDeltaPx] of a scroll requested in the physical
     * direction of [velocityPxPerSec]: same magnitude, physical sign,
     * so the dragged pill stays under the stationary finger while its
     * slot moves with the scrolling row. Zero consumed (row end
     * reached) feeds zero offset.
     */
    fun offsetDeltaPx(
        velocityPxPerSec: Float,
        consumedScrollDeltaPx: Float
    ): Float = if (consumedScrollDeltaPx == 0f) 0f
        else sign(velocityPxPerSec) * abs(consumedScrollDeltaPx)
}
