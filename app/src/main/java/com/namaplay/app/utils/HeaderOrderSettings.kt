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
 * [HeaderOrderLogic.DEFAULT_ORDER] is title, logo, language,
 * theme, which is the pre-round-72 pill's positions in both
 * languages — in Persian (RTL) the title sits at the right, the
 * logo in the centre, language inner and the theme button at
 * the left edge; in English (LTR) the same logical sequence
 * runs left → right with the theme button at the right edge.
 * Switching language mirrors the user's order instead of
 * scrambling it. (Round 81, item 4 had swapped the theme button
 * with a heart/favourites button; round 82, item 5 removed the
 * header heart entirely and restored the theme button here.)
 *
 * Live state follows the [BottomBarSettings] pattern: snapshot
 * state here, every update persists and publishes at once, so
 * every screen's header (and a backup import) reacts immediately
 * with no restart.
 */

/**
 * Pure header-order logic, free of Compose/Android types so it is
 * unit-testable (HeaderOrderRound72Test). All geometry is in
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

    /** Round-81 (v2.81.0) id of the [THEME] element (see there). */
    const val LEGACY_FAVORITES = "favorites"

    /** Start → end order of the pill's positions (see file doc). */
    val DEFAULT_ORDER: List<String> = listOf(TITLE, LOGO, LANGUAGE, THEME)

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
     * Physical (screen) offset for a logical drag offset: in RTL
     * logical travel toward the end edge is physical travel to the
     * left, so the sign flips; in LTR it passes through. This is
     * the ONLY mirroring the rendered offset may get — it must be
     * applied with a layout-direction-agnostic modifier
     * (`Modifier.absoluteOffset`), never `Modifier.offset`, which
     * flips x again in RTL (round 73: that double mirror made the
     * dragged header element, and gliding neighbours, move
     * opposite the finger in Persian while the swap math — pure
     * logical coordinates — was already correct).
     */
    fun visualOffsetPhysicalPx(
        offsetLogicalPx: Float,
        isRtl: Boolean
    ): Float = if (isRtl) -offsetLogicalPx else offsetLogicalPx

    /**
     * Rendered physical x of the dragged element: its laid-out
     * slot mirrored to physical coordinates, plus the physical
     * drag offset. For a finger travel of D physical px (before
     * the centre clamp) this moves by exactly D in BOTH layout
     * directions — the element stays under the finger — while the
     * persisted order stays logical (see file doc).
     */
    fun renderedPhysicalX(
        logicalX: Float,
        elementWidthPx: Float,
        totalWidthPx: Float,
        offsetLogicalPx: Float,
        isRtl: Boolean
    ): Float = physicalX(logicalX, elementWidthPx, totalWidthPx, isRtl) +
        visualOffsetPhysicalPx(offsetLogicalPx, isRtl)

    /** One laid-out header: logical x and reserved width per element. */
    data class HeaderLayout(
        /** Logical x of each element's reserved span, by element id. */
        val positions: Map<String, Float>,
        /** Reserved width of each element, by element id. The title's
         *  reserved width is its cap; its text may be narrower and is
         *  aligned inside the span by slot (see MainSectionHeader). */
        val widths: Map<String, Float>,
        /** Logical x of the fixed extra action (refresh/help), or
         *  null when the screen shows none. */
        val extraX: Float?
    )

    /**
     * Slot-anchor layout for the four elements in [order] (logical,
     * start → end) inside a pill [widthPx] wide.
     *
     * The elements are heterogeneous (a wide title, a 48dp logo,
     * two icon discs) and the pre-round-72 pill is NOT a packed
     * row: the title hugs the start, the logo is centred in the
     * whole width (independent of title length — rounds 65–68
     * header stability), and language+theme form a cluster at the
     * end. A packed-row layout would move the logo whenever the
     * title changed between sections, so each SLOT keeps a fixed
     * anchor instead, whichever element occupies it:
     *
     *  - slot 0: the start edge;
     *  - slot 1: centred in the whole width;
     *  - slot 2: the inner cluster position (its centre where the
     *    language disc sits by default);
     *  - slot 3: the end edge.
     *
     * The screen's extra action (TV refresh / help), when present,
     * is a fixed fifth item between slots 1 and 2 at its current
     * preferred x ([extraPreferredXPx]), so it never overlaps a
     * reordered element and the default pill is unchanged.
     *
     * Preferred positions are then clamped left-to-right so items
     * keep their minimum gaps and the last element ends flush at
     * the end edge: a wide title in slot 2/3 pushes its inner
     * neighbours toward the start instead of overlapping them or
     * ellipsising to disc width. The title's reserved width is
     * [titleReservedPx] (38% of the pill, as before) and only
     * shrinks when everything cannot fit at all (narrow split
     * screen), never because the title text is short — positions
     * are identical on every section, so switching sections cannot
     * shake the header.
     *
     * Minimum gaps: [gapPx] (8dp) between language and theme in
     * either order (the cluster gap, round 44), half of it between
     * other element pairs, and minus half of it beside the extra
     * action: the round-65 overlay form sits one gap before the
     * cluster, which overlaps the centred logo's transparent box
     * edge by 4dp, and the default pill must stay pixel-exact.
     * (The overlap is of transparent box edges only — the logo
     * image and the help glyph never touch.)
     */
    fun layout(
        order: List<String>,
        widthPx: Float,
        titleReservedPx: Float,
        logoPx: Float,
        buttonPx: Float,
        extraWidthPx: Float,
        extraPreferredXPx: Float,
        gapPx: Float
    ): HeaderLayout {
        val ids = sanitize(order)
        val hasExtra = extraWidthPx > 0f
        // Sequence of items to place: the four elements with the
        // extra action fixed between slots 1 and 2.
        val sequence = ArrayList<String>(5)
        sequence.add(ids[0])
        sequence.add(ids[1])
        if (hasExtra) sequence.add(EXTRA)
        sequence.add(ids[2])
        sequence.add(ids[3])

        fun minGapBetween(a: String, b: String): Float = when {
            a == EXTRA || b == EXTRA -> -gapPx / 2f
            (a == LANGUAGE && b == THEME) ||
                (a == THEME && b == LANGUAGE) -> gapPx
            else -> gapPx / 2f
        }

        val fixedWidths = HashMap<String, Float>()
        fixedWidths[LOGO] = logoPx
        fixedWidths[LANGUAGE] = buttonPx
        fixedWidths[THEME] = buttonPx
        if (hasExtra) fixedWidths[EXTRA] = extraWidthPx
        val minGapsTotal = (0 until sequence.lastIndex).sumOf {
            minGapBetween(sequence[it], sequence[it + 1]).toDouble()
        }.toFloat()
        // The title cap shrinks only when the fixed items plus the
        // minimum gaps leave it less room than its reserved width.
        val titleWidth = minOf(
            titleReservedPx,
            (widthPx - fixedWidths.values.sum() - minGapsTotal)
                .coerceAtLeast(0f)
        )
        val widths = HashMap(fixedWidths)
        widths[TITLE] = titleWidth

        // Preferred x per slot anchor (see doc). The slot-2 anchor
        // centre is where the language disc sits by default: one
        // disc + the cluster gap + half a disc from the end edge.
        val slot2Center = widthPx - (buttonPx + gapPx + buttonPx / 2f)
        fun preferredX(item: String): Float {
            val w = widths.getValue(item)
            return when (item) {
                EXTRA -> extraPreferredXPx
                ids[0] -> 0f
                ids[1] -> widthPx / 2f - w / 2f
                ids[2] -> slot2Center - w / 2f
                else -> widthPx - w
            }
        }

        val positions = HashMap<String, Float>()
        var previousEnd = 0f
        for (index in sequence.indices) {
            val item = sequence[index]
            val w = widths.getValue(item)
            val x = when {
                index == 0 -> 0f
                index == sequence.lastIndex -> widthPx - w
                else -> {
                    val low = previousEnd +
                        minGapBetween(sequence[index - 1], item)
                    // Reserve room for every later item and the
                    // minimum gaps between them.
                    var suffix = 0f
                    for (later in index..sequence.lastIndex) {
                        suffix += widths.getValue(sequence[later])
                        if (later < sequence.lastIndex) {
                            suffix += minGapBetween(
                                sequence[later], sequence[later + 1])
                        }
                    }
                    val high = maxOf(low, widthPx - suffix)
                    preferredX(item).coerceIn(low, high)
                }
            }
            positions[item] = x
            previousEnd = x + w
        }
        return HeaderLayout(
            positions = ids.associateWith { positions.getValue(it) },
            widths = ids.associateWith { widths.getValue(it) },
            extraX = if (hasExtra) positions[EXTRA] else null
        )
    }

    private const val EXTRA = "extra"

    /**
     * Round 82, item 7 — header drag was difficult to start:
     * the old per-element detectDragGesturesAfterLongPress
     * needed a ~500ms perfectly-still hold (any drift past
     * touch slop cancelled it) on the element's own small
     * bounds only (40dp discs, the title's text width and
     * line height). Pickup is now pill-level (see
     * MainSectionHeader): a hold of [PICKUP_MS] anywhere on
     * the pill — full height, gaps included — picks up the
     * nearest element, tolerating finger drift up to
     * [PICKUP_SLOP_FACTOR] × touch slop before giving up to
     * scroll/tap. 300ms stays well clear of a tap, and
     * nothing is consumed before pickup, so taps and page
     * scroll starting on the pill behave exactly as before.
     */
    const val PICKUP_MS = 300L

    /** Drift tolerance before pickup, × touch slop. */
    const val PICKUP_SLOP_FACTOR = 1.5f

    /**
     * The element a pill-level long press at physical [xPx]
     * picks up: the one whose physical centre is nearest.
     * Physical coordinates make this identical in RTL and LTR
     * (centres are already mirrored by the layout), including
     * at both pill edges — a press in the gap beyond the end
     * element still grabs that element. Ties resolve in
     * [DEFAULT_ORDER] so the result is deterministic. Null
     * when no centres are known yet (before first layout).
     */
    fun nearestElementId(
        centersPhysicalPx: Map<String, Float>,
        xPx: Float
    ): String? {
        var best: String? = null
        var bestDistance = Float.MAX_VALUE
        for (id in DEFAULT_ORDER) {
            val center = centersPhysicalPx[id] ?: continue
            val distance = kotlin.math.abs(center - xPx)
            if (distance < bestDistance) {
                bestDistance = distance
                best = id
            }
        }
        return best
    }

    /**
     * True when physical [xPx] is inside the fixed extra
     * action's slot (help/refresh button): a long press there
     * belongs to that button, never to reorder pickup. A
     * zero width means no extra action is shown.
     */
    fun isInExtraSlot(
        xPx: Float,
        extraLeftPhysicalPx: Float,
        extraWidthPx: Float
    ): Boolean = extraWidthPx > 0f &&
        xPx >= extraLeftPhysicalPx &&
        xPx <= extraLeftPhysicalPx + extraWidthPx

    /** One drag event: the (possibly reordered) ids and the logical
     *  offset to keep rendering the dragged element with. */
    data class DragStep(val order: List<String>, val offsetLogicalPx: Float)

    /**
     * Drag step in logical coordinates. [offsetLogicalPx] is the
     * dragged element's current visual offset from its laid-out
     * position; [deltaPhysicalPx] is the finger's physical travel
     * since the last event (negated into logical travel in RTL,
     * where the end edge is on the physical left).
     *
     * Round 87 — Jason's recording showed elements covering each
     * other, a neighbour sliced into a ghost crescent, and the
     * title/logo clipped outside the pill at the edges. Causes:
     * the math used the title's RESERVED span (38% of the pill)
     * instead of its measured text width, so its centre/thresholds
     * were far from the visible text; the centre-only clamp let
     * half an element leave the pill; and a centre-entry swap
     * threshold let a wide title cover a disc completely before
     * the disc glided aside. Now [titleContentPx] (measured text
     * width, 0 = reserved) drives the title's effective span —
     * aligned inside its reserved span exactly as MainSectionHeader
     * aligns it — the whole effective element is clamped inside
     * the pill, and a swap fires when the dragged element's
     * leading edge passes the neighbour's effective centre, so
     * the neighbour moves before it is covered. Full-element
     * clamping still reaches every swap: the leading edge can
     * touch the pill edge, past any neighbour centre. After each
     * swap the offset absorbs the element's effective layout
     * jump, so it stays exactly under the finger.
     */
    fun dragStep(
        order: List<String>,
        draggedId: String,
        offsetLogicalPx: Float,
        deltaPhysicalPx: Float,
        isRtl: Boolean,
        widthPx: Float,
        titleReservedPx: Float,
        logoPx: Float,
        buttonPx: Float,
        extraWidthPx: Float,
        extraPreferredXPx: Float,
        gapPx: Float,
        titleContentPx: Float = 0f
    ): DragStep {
        var currentOrder = sanitize(order)
        if (draggedId !in currentOrder || widthPx <= 0f) {
            return DragStep(currentOrder, offsetLogicalPx)
        }
        fun layoutFor(ids: List<String>): HeaderLayout = layout(
            ids, widthPx, titleReservedPx, logoPx, buttonPx,
            extraWidthPx, extraPreferredXPx, gapPx
        )
        var currentLayout = layoutFor(currentOrder)
        // Effective (visible) width/x: only the title differs from
        // its reserved span, aligned by slot as in the composable.
        fun effWidth(id: String): Float {
            val reserved = currentLayout.widths.getValue(id)
            return if (id == TITLE && titleContentPx > 0f)
                minOf(reserved, titleContentPx) else reserved
        }
        fun effX(id: String): Float {
            val reserved = currentLayout.widths.getValue(id)
            val eff = effWidth(id)
            val slot = currentOrder.indexOf(id)
            val align = when (slot) {
                0 -> 0f
                3 -> reserved - eff
                else -> (reserved - eff) / 2f
            }
            return currentLayout.positions.getValue(id) + align
        }
        val draggedWidth = effWidth(draggedId)
        var offset = offsetLogicalPx +
            (if (isRtl) -deltaPhysicalPx else deltaPhysicalPx)
        // Whole element inside the pill: never clipped at an edge.
        val baseX = effX(draggedId)
        offset = offset.coerceIn(-baseX, widthPx - baseX - draggedWidth)

        while (true) {
            val index = currentOrder.indexOf(draggedId)
            val visualX = effX(draggedId) + offset
            val later = currentOrder.getOrNull(index + 1)
            val earlier = currentOrder.getOrNull(index - 1)
            val swapWith = when {
                later != null && visualX + draggedWidth >
                    effX(later) + effWidth(later) / 2f -> later
                earlier != null && visualX <
                    effX(earlier) + effWidth(earlier) / 2f -> earlier
                else -> null
            } ?: break
            val oldBaseX = effX(draggedId)
            currentOrder = move(
                currentOrder, draggedId,
                if (swapWith == later) 1 else -1
            )
            currentLayout = layoutFor(currentOrder)
            // Stay under the finger: absorb the layout jump.
            offset -= effX(draggedId) - oldBaseX
        }
        return DragStep(currentOrder, offset)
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
    fun ensureLoaded(context: Context) {
        if (loaded) return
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
