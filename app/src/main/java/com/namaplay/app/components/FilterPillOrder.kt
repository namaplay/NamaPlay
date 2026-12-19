package com.namaplay.app.components

import android.content.Context

/**
 * Round 48, item 1 — reorderable filter pills in Search and Explore.
 *
 * Every screen that shows filter pills (Search, Movies, Series,
 * Country, TV search) renders the ONE shared GenreFilterSection
 * row, so there is ONE shared pill order for all of them: reorder in
 * Search and Explore follows, and vice versa. The set of pills on
 * offer differs per screen (content type only on Search, country /
 * year hidden on Country, the extra filters as pills on TV vs the
 * "More filters" pill on phones, ...), so the stored order holds
 * every known pill id and each screen shows the subsequence it
 * offers — see [FilterPillOrder.merge] and
 * [FilterPillOrder.mergeVisibleIntoStored], which never drop a pill:
 * a pill missing from the stored order (added in a future version)
 * is appended at the end, and reordering on one screen never loses
 * the position of a pill that screen does not show.
 *
 * The drag math is FavoriteReorderMath.playlistChipStep adapted:
 * same centre-crossing swaps, same RTL sign flip (a later index sits
 * further LEFT in RTL, so the logical offset is the negated physical
 * one — the round-47 lesson), but NO pinned first pill: every filter
 * pill, Sort included, can be dragged to either end.
 */
internal object FilterPillOrder {

    const val SORT = "sort"
    const val CONTENT_TYPE = "content-type"
    const val GENRE = "genre"
    const val COLLECTIONS = "collections"
    const val PLATFORMS = "platforms"
    const val ACTORS = "actors"
    /** Round 59 item 10 — director filter pill, after Actors. A
     * stored order from before round 59 has no "directors" entry;
     * [merge] appends it (never dropped), and reordering persists
     * it like every other pill. */
    const val DIRECTORS = "directors"
    const val COUNTRY = "country"
    const val YEAR = "year"
    const val IMDB = "imdb"
    const val QUALITY = "quality"
    const val LANGUAGE = "language"
    const val STATUS = "status"
    const val DURATION = "duration"
    const val MORE = "more"

    /**
     * Every known pill id in the pre-round-48 row order. This is the
     * order a fresh install shows on every screen: each screen's
     * offered subsequence of this list is exactly its old row (phone
     * Search: sort, content-type, genre, collections, platforms,
     * actors, country, year, status, more; TV Movies: sort, genre,
     * collections, platforms, actors, country, year, imdb, quality,
     * language, duration; and so on).
     */
    val DEFAULT_ORDER: List<String> = listOf(
        SORT, CONTENT_TYPE, GENRE, COLLECTIONS, PLATFORMS, ACTORS,
        DIRECTORS,
        COUNTRY, YEAR, IMDB, QUALITY, LANGUAGE, STATUS, DURATION, MORE
    )

    /**
     * The pills to show: [stored] order restricted to the [available]
     * ids this screen offers, then any available id missing from
     * [stored] appended in [available] (default) order. Unknown or
     * duplicated stored ids are ignored, so a stored order from a
     * newer version, or a corrupted one, can never drop or duplicate
     * a pill.
     */
    fun merge(stored: List<String>, available: List<String>): List<String> {
        val availableSet = available.toSet()
        val kept = stored.distinct().filter { it in availableSet }
        return kept + available.filter { it !in kept }
    }

    /**
     * Fold a reordered visible subsequence back into the full stored
     * order. Ids in [stored] that are not visible on this screen keep
     * their slots; the visible slots are refilled left-to-right with
     * [visibleOrder]; visible ids that were not in [stored] at all
     * are appended at the end. Reordering on Movies therefore never
     * loses where Search's content-type pill sits.
     */
    fun mergeVisibleIntoStored(
        stored: List<String>,
        visibleOrder: List<String>
    ): List<String> {
        val visibleSet = visibleOrder.toSet()
        val queue = ArrayDeque(visibleOrder)
        val result = ArrayList<String>(stored.size + visibleOrder.size)
        for (id in stored.distinct()) {
            if (id in visibleSet) {
                if (queue.isNotEmpty()) result.add(queue.removeFirst())
            } else {
                result.add(id)
            }
        }
        result.addAll(queue)
        return result
    }

    /** Stored form: comma-joined ids, e.g. "genre,sort,actors,...". */
    fun encode(ids: List<String>): String = ids.distinct().joinToString(",")

    /** Inverse of [encode]; tolerant of blanks, spaces and duplicates. */
    fun decode(raw: String?): List<String> =
        raw.orEmpty().split(',').map { it.trim() }
            .filter { it.isNotEmpty() }.distinct()

    /**
     * Fraction of a neighbour's width the dragged centre must enter
     * its slot by before they swap (see [chipStep]). Centre-crossing
     * (0.5) before round 49, 0.30 in round 49, 0.10 since round 50:
     * at 0.30 a 150dp pill covered ~80% of its neighbour before the
     * neighbour glided aside, so the two translucent glass pills sat
     * on top of each other with both labels showing through
     * (Jason's round-50 recording). At 0.10 the neighbour starts
     * gliding after ~98dp of travel instead of ~128dp, and the
     * reverse threshold still sits spacing + 2*0.10*width (~38dp
     * for filter pills) behind the swap point, so swaps cannot
     * oscillate. Keep in sync with
     * FavoriteReorderMath.playlistChipStep.
     */
    private const val SWAP_FRACTION = 0.10f

    /** One pill-drag event: the (possibly reordered) ids and the
     *  physical offset to keep rendering the dragged pill with,
     *  reduced by every slot jump so it stays under the finger. */
    data class ChipStep(val ids: List<String>, val offsetX: Float)

    /**
     * Pill drag step, adapted from
     * FavoriteReorderMath.playlistChipStep with no pinned pill:
     * [ids] is the current visible order, [widths] the measured pill
     * widths aligned with [ids], [offsetX] the accumulated PHYSICAL
     * drag offset. Slot positions are computed in logical (index)
     * order; in RTL a later index sits further left, so the logical
     * offset is the negated physical one. The centre is clamped to
     * the row extent so the first and last slots are reachable but
     * the pill cannot be pulled past the row.
     *
     * Neighbours swap EARLIER than centre-crossing (round 49, earlier
     * still in round 50 — see [SWAP_FRACTION]). Every pill is 150dp
     * wide, so centre-crossing needed a full 158dp pitch of finger
     * travel per swap and the drag felt sluggish
     * («کشیدن دکمه‌ها نیاز به اصلاح داره»), and even round 49's
     * threshold left the dragged pill covering most of its neighbour
     * before the neighbour moved. A swap now happens once the dragged
     * centre has entered the neighbour's slot by [SWAP_FRACTION] of
     * the neighbour's width (~98dp of travel for filter pills). The
     * offset is still reduced by the full slot shift, so the pill
     * stays under the finger, and the reverse threshold sits ~38dp
     * back, so swaps cannot oscillate. Keep in sync with
     * FavoriteReorderMath.playlistChipStep.
     */
    fun chipStep(
        ids: List<String>,
        draggedId: String,
        offsetX: Float,
        widths: List<Float>,
        spacing: Float,
        isRtl: Boolean
    ): ChipStep {
        var index = ids.indexOf(draggedId)
        if (index < 0 || widths.size != ids.size || widths.any { it <= 0f }) {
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
                index > 0 &&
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

    /**
     * TV reorder (MENU / long-OK menu, like the playlist
     * «انتقال به قبل/بعد»): move [id] one step earlier ([delta] -1)
     * or later (+1) in the visible order. At either end, or for an
     * unknown id, the order is returned unchanged.
     */
    fun move(ids: List<String>, id: String, delta: Int): List<String> {
        val index = ids.indexOf(id)
        val target = index + delta
        if (index < 0 || target !in ids.indices) return ids
        return ids.toMutableList().apply { add(target, removeAt(index)) }
    }
}

/**
 * Persistence for the shared filter-pill order, following the
 * existing one-purpose-SharedPreferences-file pattern (view mode,
 * favourites sort in StorageUtils). Coordinator: backup integration
 * reads/writes exactly this — preferences file [PREFS_NAME], key
 * [KEY], a String of comma-joined pill ids in [FilterPillOrder]
 * encoding (see [FilterPillOrder.encode] / [FilterPillOrder.decode]
 * and [FilterPillOrder.DEFAULT_ORDER] for the id vocabulary). An
 * absent key means the default order.
 */
internal object FilterPillOrderStore {
    const val PREFS_NAME = "filter_pill_order"
    const val KEY = "filter_pill_order"

    fun load(context: Context): List<String> = try {
        FilterPillOrder.decode(
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY, null)
        )
    } catch (e: Exception) {
        emptyList()
    }

    fun save(context: Context, ids: List<String>) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(KEY, FilterPillOrder.encode(ids)).apply()
        } catch (e: Exception) {
            // Order is a convenience; a failed write keeps the old one.
        }
    }
}
