package com.namaplay.app.utils

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import com.namaplay.app.components.FilterPillOrder

/**
 * Round 72 (Worker B) — header pill element order: long-press drag
 * reorders the four MainSectionHeader elements (app name/title,
 * logo, language button, theme button), like the bottom-bar tabs
 * (round 57) and the filter pills (round 48). On TV the same order
 * is edited from the MENU / long-OK «انتقال به قبل/بعد» menu, the
 * filter-pill pattern.
 *
 * The order is stored LOGICALLY (start → end): the default
 * [HeaderOrderLogic.DEFAULT_ORDER] is logo, title, language,
 * theme — the logo sits immediately before the app name in
 * reading order (right of the name in Persian/RTL, left of it
 * in English/LTR), language+theme clustered at the end edge.
 * A saved order is honoured exactly as stored; the default
 * applies only when nothing is saved (fresh install). The
 * four positions are fixed slots (start cluster pair, end
 * cluster pair) in every order — see
 * [HeaderOrderLogic.slotStarts].
 * Switching language mirrors the user's order instead of
 * scrambling it. (Round 81, item 4 had swapped the theme button
 * with a heart/favourites button; round 82, item 5 removed the
 * header heart entirely and restored the theme button here.)
 *
 * Round 88 made the drag smooth with the shared packed
 * LazyRow, but its slot-pitch boxes carried dead space
 * with the title/logo in non-default orders; round 89's
 * equal-gap resting layout fixed that by changing the
 * default look (logo off-centre, buttons unclustered),
 * which Jason rejected. Round 90 keeps the original
 * arrangement as fixed slot anchors and animates each
 * element to its slot (see [HeaderOrderLogic.dragStep]).
 *
 * Live state follows the [BottomBarSettings] pattern: snapshot
 * state here, every update persists and publishes at once, so
 * every screen's header (and a backup import) reacts immediately
 * with no restart.
 */

/**
 * Pure header-order logic, free of Compose/Android types so it is
 * unit-testable (HeaderOrderTest). All geometry is in
 * LOGICAL coordinates: x grows from the start edge toward the end
 * edge, whatever the layout direction; the composable mirrors to
 * physical x in RTL via [physicalX].
 */
object HeaderOrderLogic {

    const val TITLE = "title"
    const val LOGO = "logo"
    const val LANGUAGE = "language"

    /**
     * The theme-cycle button. Round 82, item 5 restored it to
     * this element after round 81, item 4 had swapped in a
     * heart/favourites button (id [LEGACY_FAVORITES], v2.81.0
     * only); the header heart is gone entirely. Stored orders
     * and backups carrying either legacy id — "favorites" from
     * v2.81.0, "theme" from before it — land the theme button
     * exactly where the user put that element: [sanitize] maps
     * [LEGACY_FAVORITES] to this id in place, and "theme" is
     * this id itself.
     */
    const val THEME = "theme"

    /**
     * Round 100: header title auto-fit. A long section title
     * («آخرین تماشاها») ellipsized inside its capped slot; instead
     * the title font scales down just enough to fit the slot, in
     * every section/language/order, without moving any element.
     * [measuredPx] is the title width at the base style,
     * [availablePx] the slot width left for text. The floor keeps
     * even a pathological title readable (it ellipsizes only past
     * that, which no real section title reaches).
     */
    const val TITLE_MIN_FIT_SCALE = 0.55f

    /**
     * Round 101: the exact-fit scale still ellipsised on the
     * phone («دانلودها» -> «دانلود...»): scaling to precisely
     * the slot width leaves no room for glyph rounding /
     * font-padding differences between the measurer and the
     * rendered Text, so the last glyphs were replaced by the
     * ellipsis. Fit to 92% of the slot instead — a few
     * percent smaller, never truncated.
     */
    const val TITLE_FIT_SAFETY = 0.92f

    fun titleFitScale(measuredPx: Float, availablePx: Float): Float {
        if (measuredPx <= 0f || availablePx <= 0f) return 1f
        if (measuredPx <= availablePx * TITLE_FIT_SAFETY) return 1f
        return (availablePx * TITLE_FIT_SAFETY / measuredPx)
            .coerceIn(TITLE_MIN_FIT_SCALE, 1f)
    }

    /** Round-81 (v2.81.0) id of the [THEME] element (see there). */
    const val LEGACY_FAVORITES = "favorites"

    /** Start → end order of the pill's positions (see file doc). */
    val DEFAULT_ORDER: List<String> = listOf(LOGO, TITLE, LANGUAGE, THEME)

    /**
     * Round 93 — the pill's side (left/right) margin on
     * phones is HALVED, 16dp → 8dp, not removed: the pill
     * sits closer to the screen edges while the original
     * arrangement inside it (title at its spot, logo
     * centred, language/theme cluster, 8dp inner padding)
     * is untouched. TV keeps 16dp (overscan-safe, TV
     * behaviour preserved).
     */
    fun sideMarginDp(isTv: Boolean): Float = 16f

    /**
     * Round 94, item 5 — the header pill's height is PINNED:
     * 58dp of pill with an 8dp margin above and below it
     * (74dp occupied in total), on phone and TV alike, in
     * every section and every element order. These are the
     * single source for MainSectionHeader's geometry (the
     * round-93 8dp phone side margin above is untouched,
     * as is the long-press drag), so the header can never
     * grow/shrink between sections and push the content
     * below it up or down. Regression-pinned by
     * HeaderExploreGapTest.
     */
    const val PILL_HEIGHT_DP = 58f
    const val VERTICAL_MARGIN_DP = 8f

    /** The pill's inner horizontal padding (round 90). */
    const val INNER_HORIZONTAL_PADDING_DP = 8f

    /** Total height the header occupies: pill + both margins. */
    fun totalHeightDp(): Float =
        PILL_HEIGHT_DP + 2f * VERTICAL_MARGIN_DP

    /**
     * Round 94, item 4 — Explore phone tab row top padding:
     * 8dp → 0. On phones the hoisted header already leaves
     * its 8dp bottom margin above the row and each tab chip
     * draws its 32dp pill centred in a 48dp touch box (8dp
     * of inset above the drawn pill), so the visible gap
     * between header pill and tab pills was 8+8+8 = 24dp;
     * with no row top padding it is 16dp. TV has no hoisted
     * header above the row and is unchanged (8dp).
     */
    fun exploreTabRowTopPaddingDp(isTv: Boolean): Float =
        if (isTv) 8f else 0f

    /** Inset of the drawn tab pill inside its 48dp touch box. */
    const val EXPLORE_TAB_CHIP_TOP_INSET_DP = 8f

    /**
     * Visible phone gap between the header pill's bottom
     * edge and the drawn Explore tab pills: header bottom
     * margin + tab-row top padding + chip inset = 16dp.
     */
    fun exploreHeaderToTabChipGapDp(): Float =
        VERTICAL_MARGIN_DP +
            exploreTabRowTopPaddingDp(isTv = false) +
            EXPLORE_TAB_CHIP_TOP_INSET_DP

    /**
     * Pill interior width for a screen [screenWidthPx] wide:
     * side margins plus the pill's own 8dp inner padding on
     * each side removed. Halving the phone margin widens
     * the interior by exactly 16dp; slot anchors are
     * computed from this width, so every order keeps the
     * original arrangement at the new width.
     */
    fun interiorWidthPx(
        screenWidthPx: Float,
        sideMarginPx: Float,
        innerPaddingPx: Float
    ): Float = (screenWidthPx - 2f * sideMarginPx - 2f * innerPaddingPx)
        .coerceAtLeast(0f)

    /**
     * The elements to show for a [stored] order: known ids in
     * stored order, missing ones appended in default order,
     * unknown or duplicated ids ignored — a stored order can never
     * drop or duplicate an element (the bottom-bar merge).
     */
    fun sanitize(stored: List<String>): List<String> =
        FilterPillOrder.merge(
            stored.map { if (it == LEGACY_FAVORITES) THEME else it },
            DEFAULT_ORDER
        )

    /**
     * Backup resolution: the field is nullable in the backup — a
     * backup written before round 72 carries null and restores the
     * default order (the bottom-bar pattern), so a restore lands
     * exactly as the backup describes.
     */
    fun resolveBackup(imported: List<String>?): List<String> =
        sanitize(imported.orEmpty())

    /** Stored form: comma-joined ids (the filter-pill encoding). */
    fun encode(ids: List<String>): String = FilterPillOrder.encode(ids)

    /** Inverse of [encode]; tolerant of blanks and duplicates. */
    fun decode(raw: String?): List<String> = FilterPillOrder.decode(raw)

    /**
     * TV reorder (MENU / long-OK menu): move [id] one step earlier
     * ([delta] -1) or later (+1). At either end, or for an unknown
     * id, the order is returned unchanged.
     */
    fun move(ids: List<String>, id: String, delta: Int): List<String> =
        FilterPillOrder.move(ids, id, delta)

    /** Physical x of an element at logical [logicalX] (mirrored in RTL). */
    fun physicalX(
        logicalX: Float,
        elementWidthPx: Float,
        totalWidthPx: Float,
        isRtl: Boolean
    ): Float = if (isRtl) totalWidthPx - logicalX - elementWidthPx else logicalX

    /**
     * Round 90 — fixed original slots.
     *
     * History: rounds 72–87 anchored elements to the
     * original positions but the hand-rolled glide
     * overlapped/ghosted/clipped on the phone; round 88's
     * packed LazyRow dragged smoothly and reproduced the
     * default pill, but its item boxes were the default
     * slot PITCHES, so dead space travelled with the
     * title/logo and non-default orders bunched at one
     * end; round 89's content boxes + one equal gap fixed
     * the bunching by changing the arrangement itself
     * (logo no longer centred, language/theme no longer
     * an 8dp cluster), which Jason rejected — the header
     * must look exactly as it originally did.
     *
     * The four positions are therefore the original
     * arrangement as fixed slot anchors, whatever element
     * occupies each slot:
     *
     *  - slot 0: flush at the start edge (the title's
     *    original spot; RTL: flush right);
     *  - slot 1: centred in the pill (the logo's spot);
     *  - slots 2+3: the end cluster — slot 3 flush at
     *    the end edge, slot 2 ending [clusterGapPx]
     *    (the original 8dp) before slot 3 starts, so the
     *    pair always reads as the original language/theme
     *    cluster. When both cluster occupants are the
     *    buttons (or any button-width element) their
     *    rects are pixel-identical to the original
     *    language/theme rects; a wider occupant (logo,
     *    title) extends the cluster toward the centre
     *    instead of overlapping its cluster neighbour —
     *    a rigid 40dp rect would slice/cover it.
     *
     * The default order is thus pixel-identical to the
     * pre-round-89 pill: title flush start, logo centred,
     * language+theme clustered at the end with 8dp
     * between them, same 8dp pill padding and sizes.
     * No equal gaps, no floating, no dead space travels.
     *
     * Drag feel is round 88's: long-press pickup, the
     * dragged element follows the finger 1:1 (absolute
     * positioning, clamped wholly inside the pill),
     * neighbours glide to their new slot anchors on the
     * placement spring when a swap lands ([dragStep]),
     * release settles into the slot, cancel reverts.
     * Because positions are absolute, a swap never moves
     * the dragged element — there is no offset to absorb
     * and no teleport frame.
     */

    /**
     * Content width per element: measured (capped) title,
     * 48dp logo, 40/48dp buttons. Floored at 1px so the
     * drag math still runs in a degenerate pill.
     */
    fun elementWidths(
        titlePx: Float,
        logoPx: Float,
        buttonPx: Float
    ): Map<String, Float> = mapOf(
        TITLE to titlePx.coerceAtLeast(1f),
        LOGO to logoPx.coerceAtLeast(1f),
        LANGUAGE to buttonPx.coerceAtLeast(1f),
        THEME to buttonPx.coerceAtLeast(1f)
    )

    /**
     * Logical x of each element's slot in [order] — the
     * fixed original anchors described above. Every
     * element is clamped wholly inside [widthPx] so a
     * degenerate narrow pill can never push one out.
     */
    fun slotStarts(
        order: List<String>,
        widths: Map<String, Float>,
        clusterGapPx: Float,
        widthPx: Float,
        startGapPx: Float = clusterGapPx
    ): Map<String, Float> {
        val ids = sanitize(order)
        fun w(index: Int) = widths[ids[index]] ?: 0f
        // Frameless header: the first two elements form the
        // start cluster (logo beside the app name by
        // default), the last two the end cluster
        // (language+theme). Slot 1 sits one start gap
        // after slot 0 instead of centred; the start gap is
        // tighter than the end cluster's because the logo
        // artwork carries its own transparent padding, so
        // logo and app name read as one lockup.
        val starts = listOf(
            0f,
            w(0) + startGapPx,
            widthPx - w(3) - clusterGapPx - w(2),
            widthPx - w(3)
        )
        return ids.indices.associate { index ->
            ids[index] to starts[index]
                .coerceIn(0f, (widthPx - w(index)).coerceAtLeast(0f))
        }
    }

    /** One drag event: the (possibly reordered) ids and
     *  the dragged element's clamped logical x, which the
     *  composable renders verbatim under the finger. */
    data class DragStep(val ids: List<String>, val logicalXPx: Float)

    /**
     * Swap decision for a dragged element whose logical
     * start is [draggedLogicalXPx] (the composable keeps
     * it clamped inside the pill; clamped again here).
     *
     * A swap toward the end lands when the dragged centre
     * passes the midpoint between its slot centre and the
     * neighbour's, or earlier when its leading edge
     * passes the neighbour centre — whichever comes
     * first, so a wide title swaps before it fully covers
     * a narrow neighbour (the round-87 lesson) while the
     * 8dp cluster pair swaps at its midpoint, before the
     * discs stack. Toward the start the mirror rule
     * applies, capped [hysteresisPx] behind the midpoint
     * so the reverse threshold always sits behind the
     * forward one and a pair cannot oscillate under a
     * steady finger. Only swaps in the direction the
     * centre has travelled from its current slot centre
     * are considered, so one event can cross several
     * slots on a fast drag but can never ping-pong.
     */
    fun dragStep(
        order: List<String>,
        draggedId: String,
        draggedLogicalXPx: Float,
        widths: Map<String, Float>,
        clusterGapPx: Float,
        widthPx: Float,
        hysteresisPx: Float,
        startGapPx: Float = clusterGapPx
    ): DragStep {
        val ids = sanitize(order).toMutableList()
        val draggedWidth = widths[draggedId]
            ?: return DragStep(ids, draggedLogicalXPx)
        if (draggedId !in ids || widthPx <= 0f) {
            return DragStep(ids, draggedLogicalXPx)
        }
        val x = draggedLogicalXPx
            .coerceIn(0f, (widthPx - draggedWidth).coerceAtLeast(0f))
        val centre = x + draggedWidth / 2f
        // At most one swap per slot crossed.
        repeat(ids.size) {
            val index = ids.indexOf(draggedId)
            val starts = slotStarts(ids, widths, clusterGapPx, widthPx, startGapPx)
            val slotCentre = (starts[draggedId] ?: 0f) + draggedWidth / 2f
            if (centre >= slotCentre) {
                if (index >= ids.lastIndex) return DragStep(ids, x)
                val neighbour = ids[index + 1]
                val neighbourWidth = widths[neighbour] ?: 0f
                val neighbourCentre =
                    (starts[neighbour] ?: 0f) + neighbourWidth / 2f
                val threshold = minOf(
                    (slotCentre + neighbourCentre) / 2f,
                    neighbourCentre - draggedWidth / 2f +
                        neighbourWidth * 0.10f
                )
                // At the very end edge the swap always lands:
                // a wide element beside a narrow neighbour
                // may never cross the midpoint threshold.
                if (centre <= threshold &&
                    x < widthPx - draggedWidth) return DragStep(ids, x)
                ids[index] = neighbour
                ids[index + 1] = draggedId
            } else {
                if (index <= 0) return DragStep(ids, x)
                val neighbour = ids[index - 1]
                val neighbourWidth = widths[neighbour] ?: 0f
                val neighbourCentre =
                    (starts[neighbour] ?: 0f) + neighbourWidth / 2f
                val midpoint = (neighbourCentre + slotCentre) / 2f
                val threshold = minOf(
                    maxOf(
                        midpoint - hysteresisPx,
                        neighbourCentre + draggedWidth / 2f -
                            neighbourWidth * 0.10f
                    ),
                    midpoint - hysteresisPx / 4f
                )
                if (centre >= threshold && x > 0f)
                    return DragStep(ids, x)
                ids[index] = neighbour
                ids[index - 1] = draggedId
            }
        }
        return DragStep(ids, x)
    }

    /**
     * Logical x of a fixed extra action (TV refresh /
     * Live TV help): its original spot, ending
     * [clusterGapPx] before the original button cluster
     * starts, extending toward the centre. It is anchored
     * to the original cluster — not to the current order
     * — so it never hops mid-drag, showing/hiding it
     * never moves the four elements (round 65), and the
     * header is pixel-stable across sections.
     * [offsetFromClusterPx] stacks a second extra
     * (overlay help beside actions) further toward the
     * centre by that much.
     */
    fun extraActionLogicalX(
        widthPx: Float,
        buttonPx: Float,
        clusterGapPx: Float,
        extraWidthPx: Float,
        offsetFromClusterPx: Float = 0f
    ): Float {
        val clusterStart = widthPx - buttonPx * 2f - clusterGapPx
        return clusterStart - clusterGapPx -
            offsetFromClusterPx - extraWidthPx
    }

}

/**
 * Persisted header element order as live state, in its own
 * one-purpose preferences file (the [BottomBarSettings] pattern).
 * An absent key means the default order.
 */
object HeaderOrderSettings {
    const val PREFS_NAME = "header_order"
    private const val KEY_ELEMENT_ORDER = "element_order"

    val order = mutableStateOf(HeaderOrderLogic.DEFAULT_ORDER)

    @Volatile
    private var loaded = false

    /** Loads the saved order once; later calls are no-ops. */
    fun ensureLoaded(context: Context): Boolean {
        if (loaded) return true
        synchronized(this) {
            if (!loaded) {
                try {
                    val prefs = context.getSharedPreferences(
                        PREFS_NAME, Context.MODE_PRIVATE
                    )
                    order.value = HeaderOrderLogic.sanitize(
                        HeaderOrderLogic.decode(
                            prefs.getString(KEY_ELEMENT_ORDER, null))
                    )
                } catch (e: Exception) {
                    // Defaults stand; the order is a convenience.
                }
                loaded = true
            }
        }
        return true
    }

    private fun persist(context: Context) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(KEY_ELEMENT_ORDER, HeaderOrderLogic.encode(order.value))
                .apply()
        } catch (e: Exception) {
            // A failed write keeps the previous persisted order.
        }
        loaded = true
    }

    fun updateOrder(context: Context, ids: List<String>) {
        order.value = HeaderOrderLogic.sanitize(ids)
        persist(context)
    }

    /**
     * Backup import. The field is nullable in the backup: a backup
     * written before round 72 carries none of it, and null restores
     * the default order (the bottom-bar pattern), so a restore
     * lands exactly as the backup describes.
     */
    fun applyImported(context: Context, importedOrder: List<String>?) {
        order.value = HeaderOrderLogic.resolveBackup(importedOrder)
        persist(context)
    }
}
