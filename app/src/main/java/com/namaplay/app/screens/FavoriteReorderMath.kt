package com.namaplay.app.screens

import kotlin.math.roundToInt

/**
 * Round 47, item 4 — pure drag-reorder math for Favourites, extracted so
 * the RTL behaviour is unit-testable without Compose.
 *
 * ROOT CAUSE of the grid + Persian bug: [DraggableFavoriteItem] computed
 * the column delta straight from the physical drag offset
 * (`colDelta = (dragOffset.x / itemWidth).roundToInt()`). In an RTL
 * LazyVerticalGrid the first item sits at the TOP-RIGHT and indices grow
 * right-to-left, so dragging a card physically LEFT moves it toward the
 * NEXT index (+1 column logically), and dragging physically RIGHT moves
 * it toward the PREVIOUS index. The old code did the opposite: a leftward
 * drag from index 0 produced target -1 (rejected, card stuck), and a
 * rightward drag swapped the card with its left-hand neighbour while the
 * card itself travelled right, off the grid edge. List view (columns = 1,
 * vertical drag) and LTR grid were unaffected, which is why the problem
 * only showed in grid view with Persian. The fix is one sign flip: the
 * logical column delta is the negated physical delta in RTL, and the
 * offset consumed by a swap is the physical slot displacement (also
 * negated in RTL) so the card stays under the finger.
 */
internal object FavoriteReorderMath {

    /** One grid/list swap: move [fromIndex] to [targetIndex], then subtract
     *  ([consumedX], [consumedY]) — the physical displacement of the slot
     *  jump — from the accumulated drag offset. */
    data class GridStep(
        val targetIndex: Int,
        val consumedX: Float,
        val consumedY: Float
    )

    /**
     * Target for a favourites card dragged by ([dragOffsetX], [dragOffsetY])
     * physical pixels from its current slot. A swap happens once the drag
     * crosses half a slot pitch (item size + arrangement spacing) in either
     * direction. Returns null when no swap is due yet, or the target would
     * leave the list.
     *
     * In list view ([columns] == 1) horizontal drag is ignored entirely:
     * rows only swap vertically, so a sideways wobble can never reorder.
     */
    fun gridStep(
        fromIndex: Int,
        itemCount: Int,
        columns: Int,
        dragOffsetX: Float,
        dragOffsetY: Float,
        itemWidth: Float,
        itemHeight: Float,
        horizontalSpacing: Float,
        verticalSpacing: Float,
        isRtl: Boolean
    ): GridStep? {
        if (itemCount <= 1 || columns <= 0) return null
        if (fromIndex !in 0 until itemCount) return null
        if (itemWidth <= 0f || itemHeight <= 0f) return null
        val pitchX = itemWidth + horizontalSpacing.coerceAtLeast(0f)
        val pitchY = itemHeight + verticalSpacing.coerceAtLeast(0f)
        // Logical columns grow toward the physical left in RTL.
        val logicalDragX = if (isRtl) -dragOffsetX else dragOffsetX
        val colDelta = if (columns == 1) 0 else (logicalDragX / pitchX).roundToInt()
        val rowDelta = (dragOffsetY / pitchY).roundToInt()
        if (colDelta == 0 && rowDelta == 0) return null
        val target = fromIndex + rowDelta * columns + colDelta
        if (target == fromIndex || target !in 0 until itemCount) return null
        // Physical displacement of the slot jump: in RTL a +1 logical
        // column is one pitch to the physical left.
        val consumedX = (if (isRtl) -colDelta else colDelta) * pitchX
        return GridStep(
            targetIndex = target,
            consumedX = consumedX,
            consumedY = rowDelta * pitchY
        )
    }

    /**
     * Fraction of a neighbour's width the dragged centre must enter
     * its slot by before they swap — earlier than the old
     * centre-crossing (0.5, round 49: 0.30, round 50: 0.10; at 0.30
     * the dragged chip covered most of its neighbour before the
     * neighbour glided aside and the translucent fills let both
     * labels show through each other). The reverse threshold sits
     * spacing + 2*0.10*width behind the swap point, so swaps cannot
     * oscillate. Keep in sync with FilterPillOrder.chipStep.
     */
    private const val SWAP_FRACTION = 0.10f

    /** Result of one playlist-chip drag event: the (possibly reordered)
     *  chip ids and the physical offset to keep rendering the dragged chip
     *  with, reduced by every slot jump so it stays under the finger. */
    data class ChipStep(val ids: List<String>, val offsetX: Float)

    /**
     * Playlist-chip drag (round 46, extracted unchanged in behaviour):
     * [ids] is the current order with the pinned «همه» first, [widths] the
     * measured chip widths aligned with [ids], [offsetX] the accumulated
     * PHYSICAL drag offset. Slot positions are computed in logical (index)
     * order; in RTL a later index sits further left, so the logical offset
     * is the negated physical one. Neighbours swap one at a time as the
     * dragged chip's centre enters their slot by [SWAP_FRACTION] of
     * their width (earlier than centre-crossing); the pinned
     * first chip can
     * never be swapped with or displaced (the offset is clamped so the
     * dragged chip cannot even be pulled in front of it).
     */
    fun playlistChipStep(
        ids: List<String>,
        draggedId: String,
        offsetX: Float,
        widths: List<Float>,
        spacing: Float,
        isRtl: Boolean
    ): ChipStep {
        var index = ids.indexOf(draggedId)
        if (index <= 0 || widths.size != ids.size || widths.any { it <= 0f }) {
            return ChipStep(ids, offsetX)
        }
        val order = ids.toMutableList()
        val slotWidths = widths.toMutableList()
        fun starts(): List<Float> {
            val result = ArrayList<Float>(order.size)
            var x = 0f
            for (w in slotWidths) {
                result.add(x)
                x += w + spacing
            }
            return result
        }
        var starts = starts()
        // Clamp the dragged centre to the row's extent. The round-46
        // clamp stopped the centre exactly AT the first/last slot's
        // centre, but a swap needs the centre to pass the neighbour's
        // swap threshold — so a chip as wide as (or wider than) the
        // chip in slot 1 could never be dragged into slot 1, likewise
        // the last slot (found by the round-47 tests). Bounding by the
        // row extent lets the centre cross, while the swap loop below
        // still never swaps with or displaces pinned «همه» (index > 1).
        val logical = if (isRtl) -offsetX else offsetX
        val centerAtSlot = starts[index] + slotWidths[index] / 2f
        val rowEnd = starts[order.lastIndex] + slotWidths[order.lastIndex]
        val clampedCenter = (centerAtSlot + logical).coerceIn(0f, rowEnd)
        val clamped = clampedCenter - centerAtSlot
        var offset = if (isRtl) -clamped else clamped
        while (true) {
            val width = slotWidths[index]
            val center = starts[index] + width / 2f + (if (isRtl) -offset else offset)
            when {
                index < order.lastIndex &&
                    center > starts[index + 1] +
                    slotWidths[index + 1] * SWAP_FRACTION -> {
                    // Round 88: the slot jump is the NEIGHBOUR's
                    // width + spacing (the dragged slot start
                    // moves by exactly that), not the dragged
                    // width. Equal-width rows (filter pills,
                    // bottom bar) never noticed; unequal rows
                    // (header slot pitches, countries, tabs)
                    // jumped by the width difference on every
                    // later swap.
                    val shift = slotWidths[index + 1] + spacing
                    order.add(index + 1, order.removeAt(index))
                    slotWidths.add(index + 1, slotWidths.removeAt(index))
                    index++
                    offset += if (isRtl) shift else -shift
                    starts = starts()
                }
                index > 1 &&
                    center < starts[index - 1] + minOf(
                        slotWidths[index - 1] * (1f - SWAP_FRACTION),
                        // Round 88: cap so a small item dragged
                        // over a much wider neighbour can swap
                        // at all without oscillating — uncapped,
                        // the reverse threshold sat behind the
                        // swap point and the pair swapped back
                        // and forth, cancelling the finger
                        // travel (header disc over the title
                        // slot). Equal widths: the cap never
                        // binds (width + 0.10w − 0.05w > 0.90w).
                        width + slotWidths[index - 1] * SWAP_FRACTION -
                            slotWidths[index - 1] * 0.05f
                    ) -> {
                    val shift = starts[index] - starts[index - 1]
                    order.add(index - 1, order.removeAt(index))
                    slotWidths.add(index - 1, slotWidths.removeAt(index))
                    index--
                    offset += if (isRtl) -shift else shift
                    starts = starts()
                }
                else -> break
            }
        }
        return ChipStep(order.toList(), offset)
    }
}
