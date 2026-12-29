package com.namaplay.app.utils

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import com.namaplay.app.components.FilterPillOrder

/**
 * Round 105 (Worker B) — long-press drag reorder of the Settings
 * sections: the five front-list cards (Player / Theme / Font /
 * Followed series / Backup, round 112 default order) among
 * themselves, and every card
 * inside «پیشرفته»/Advanced among themselves. The Advanced header
 * itself stays fixed between the two groups, so a front card can
 * never be dragged into Advanced or the other way round.
 *
 * Reuse, not reinvention: the swap math is the shared
 * [FilterPillOrder.chipStep] read vertically (heights where the
 * horizontal rows pass widths, no spacing because each item's
 * 12dp spacer is inside its measured height, no RTL sign flip
 * because up/down is the same in fa and en), the order merge /
 * encoding are [FilterPillOrder]'s, and persistence + live state
 * follow the [HeaderOrderSettings] pattern. Phone-only cards
 * (Followed series, Backup, the hide-on-scroll / scroll-to-top /
 * hide-system-bars toggles) keep their stored slots while hidden
 * on TV — reordering the visible subsequence folds back into the
 * full stored order via [FilterPillOrder.mergeVisibleIntoStored],
 * exactly like the filter pills on screens that offer a subset.
 *
 * Ids are the LazyColumn item keys without the "settings-"
 * prefix, so [itemKey] is the key Settings search scrolls to.
 */
object SettingsSectionOrderLogic {

    /** Which of the two reorderable groups a section belongs to. */
    enum class Group { MAIN, ADVANCED }

    // Front list ids. Round 112 default order: Player, Theme,
    // Font, Followed series, Backup. Defaults only — a saved
    // drag order is preserved exactly by [sanitize].
    const val THEME = "theme"
    const val PLAYER = "player"
    const val FONT = "font"
    const val FOLLOWED_SERIES = "followed-series"
    const val BACKUP = "backup"

    val DEFAULT_MAIN_ORDER: List<String> = listOf(
        PLAYER, THEME, FONT, FOLLOWED_SERIES, BACKUP
    )

    /**
     * Advanced cards, round 112 grouped default order:
     * display (Persian titles, card display, section display),
     * bottom bar + hide-on-scroll / scroll-to-top / system bars
     * / haptics, server + downloads, app lock / hide in recents
     * / panic, search history, auto-cache / clear cache /
     * watched episodes, then About, reset, wipe. Defaults only —
     * [sanitize] preserves a saved drag order's group order and
     * within-group order (round 115 regrouping removes only
     * interleaving between heading groups); no section is added
     * or removed.
     */
    val DEFAULT_ADVANCED_ORDER: List<String> = listOf(
        "title-language",
        "card-display",
        "section-visibility",
        "bottom-bar-custom",
        "hide-bottom-bar-on-scroll",
        "hide-header-on-scroll",
        "scroll-to-top",
        "hide-system-bars",
        "haptic-feedback",
        "server",
        "downloads",
        "app-lock",
        "hide-in-recents",
        "panic-button",
        "search-history",
        "auto-cache-clear",
        "app-cache",
        "episodes",
        "about",
        "reset",
        "wipe-all-data"
    )

    fun defaultOrder(group: Group): List<String> = when (group) {
        Group.MAIN -> DEFAULT_MAIN_ORDER
        Group.ADVANCED -> DEFAULT_ADVANCED_ORDER
    }

    /** Cards with no TV surface; hidden there, slots kept. */
    private val PHONE_ONLY: Set<String> = setOf(
        FOLLOWED_SERIES, BACKUP,
        "hide-bottom-bar-on-scroll", "hide-header-on-scroll",
        "scroll-to-top", "haptic-feedback", "hide-system-bars"
    )

    /** LazyColumn item key for a section id (Settings search). */
    fun itemKey(id: String): String = "settings-$id"

    /**
     * Round 113, item 4 — identifiability headings inside
     * «پیشرفته»/Advanced. The groups are the round-112 default
     * grouping; every Advanced card belongs to exactly one.
     * Round 115 census (21 cards, each under its own heading;
     * the decoder card added later as a 22nd has since moved
     * to Settings -> Video player, back to 21):
     * DISPLAY «نمایش» — title-language (Persian titles),
     * card-display, section-visibility (section display);
     * NAVIGATION «ناوبری و تعامل» — bottom-bar-custom,
     * hide-bottom-bar-on-scroll, hide-header-on-scroll,
     * scroll-to-top, hide-system-bars (status + navigation
     * bars), haptic-feedback; SERVER_DOWNLOADS «سرور و
     * بارگیری‌ها» — server, downloads; PRIVACY_SAFETY «حریم
     * خصوصی و ایمنی» — app-lock, hide-in-recents, panic-button;
     * HISTORY_CACHE «سابقه و حافظهٔ پنهان» — search-history,
     * auto-cache-clear, app-cache, episodes (watched episodes);
     * ABOUT_RESET «درباره و بازنشانی» — about, reset,
     * wipe-all-data.
     */
    enum class AdvancedGroup {
        DISPLAY, NAVIGATION, SERVER_DOWNLOADS,
        PRIVACY_SAFETY, HISTORY_CACHE, ABOUT_RESET
    }

    private val ADVANCED_GROUPS: Map<String, AdvancedGroup> = mapOf(
        "title-language" to AdvancedGroup.DISPLAY,
        "card-display" to AdvancedGroup.DISPLAY,
        "section-visibility" to AdvancedGroup.DISPLAY,
        "bottom-bar-custom" to AdvancedGroup.NAVIGATION,
        "hide-bottom-bar-on-scroll" to AdvancedGroup.NAVIGATION,
        "hide-header-on-scroll" to AdvancedGroup.NAVIGATION,
        "scroll-to-top" to AdvancedGroup.NAVIGATION,
        "hide-system-bars" to AdvancedGroup.NAVIGATION,
        "haptic-feedback" to AdvancedGroup.NAVIGATION,
        "server" to AdvancedGroup.SERVER_DOWNLOADS,
        "downloads" to AdvancedGroup.SERVER_DOWNLOADS,
        // No "decoder" entry: video decoding moved to Settings
        // -> Video player (beside the quality cap, mirrored in
        // the player panel's Quality tab). A saved Advanced
        // order or backup still carrying the old id drops it in
        // sanitize's merge (unknown ids are ignored), so no
        // stale card or heading slot can reappear.
        "app-lock" to AdvancedGroup.PRIVACY_SAFETY,
        "hide-in-recents" to AdvancedGroup.PRIVACY_SAFETY,
        "panic-button" to AdvancedGroup.PRIVACY_SAFETY,
        "search-history" to AdvancedGroup.HISTORY_CACHE,
        "auto-cache-clear" to AdvancedGroup.HISTORY_CACHE,
        "app-cache" to AdvancedGroup.HISTORY_CACHE,
        "episodes" to AdvancedGroup.HISTORY_CACHE,
        "about" to AdvancedGroup.ABOUT_RESET,
        "reset" to AdvancedGroup.ABOUT_RESET,
        "wipe-all-data" to AdvancedGroup.ABOUT_RESET
    )

    /** The heading group an Advanced card belongs to, if known. */
    fun advancedGroupOf(id: String): AdvancedGroup? = ADVANCED_GROUPS[id]

    /**
     * Round 115 — make an Advanced order contiguous by heading
     * group without losing the user's order: groups keep the
     * order in which they first appear in [ids] (a saved order
     * that starts with Server still starts with «سرور و
     * بارگیری‌ها»), and cards keep their relative order inside
     * their group. Only the interleaving is removed. This is
     * what lets each heading appear exactly once AND sit over
     * exactly its own cards: with an interleaved saved order
     * (the pre-round-112 layout Jason still had) the round-114
     * dedupe showed each heading once, so every later card of
     * an already-headed group sat under some other group's
     * heading — Persian titles under History, section display
     * under Navigation, downloads under Display, and so on.
     * Unknown ids (never produced by [sanitize]) keep their
     * relative order at the end.
     */
    fun regroupAdvanced(ids: List<String>): List<String> {
        val groupOrder = mutableListOf<AdvancedGroup>()
        ids.forEach { id ->
            advancedGroupOf(id)?.let { group ->
                if (group !in groupOrder) groupOrder.add(group)
            }
        }
        return groupOrder.flatMap { group ->
            ids.filter { advancedGroupOf(it) == group }
        } + ids.filter { advancedGroupOf(it) == null }
    }

    /**
     * Heading to render above the card at [index] in the visible
     * Advanced order: the card's own group whenever it starts a
     * contiguous run of that group, null inside a run. The
     * composed order comes from [sanitize], which regroups, so
     * in the real list each heading appears exactly once. The
     * run rule (not the round-114 first-appearance dedupe) is
     * the safety net: even a raw interleaved list can never put
     * a card under another group's heading — the heading
     * repeats instead of lying.
     */
    fun advancedHeadingAt(
        visibleIds: List<String>,
        index: Int
    ): AdvancedGroup? {
        if (index !in visibleIds.indices) return null
        val group = advancedGroupOf(visibleIds[index]) ?: return null
        val previous = visibleIds.getOrNull(index - 1)
            ?.let { advancedGroupOf(it) }
        return if (previous == group) null else group
    }

    /**
     * The full order to store/show for a [stored] order: known ids
     * in stored order, missing ones appended in default order,
     * unknown or duplicated ids ignored — a stored order can never
     * drop or duplicate a section (the bottom-bar merge).
     *
     * Round 115: the Advanced result is then regrouped
     * ([regroupAdvanced]) so each heading group is contiguous.
     * Every entry point funnels through here — loading the saved
     * order, a backup import, and a drag drop
     * ([mergeVisible]) — so the composed list, the persisted
     * order and the next backup all agree. Dragging a card into
     * another group's block therefore lands it at that end of
     * its own group (its relative order among its group mates
     * is what the drop position decides); dragging inside a
     * group is unchanged. The main list has no headings and is
     * preserved exactly.
     */
    fun sanitize(stored: List<String>, group: Group): List<String> {
        val merged = FilterPillOrder.merge(stored, defaultOrder(group))
        if (group != Group.ADVANCED) return merged
        // Round 111 migration, round 116 anchor: a stored
        // order from before the haptic-feedback card existed
        // would append it after About; it belongs with the
        // interaction toggles, directly after hide-system-bars
        // (its round-112 default spot, so a fresh install
        // reproduces the default order exactly). A stored
        // position (user dragged it, or a newer backup) is
        // respected. Regrouping afterwards keeps that
        // within-group spot.
        val withHaptics = if ("haptic-feedback" in stored) {
            merged
        } else {
            val without = merged - "haptic-feedback"
            val anchor = without.indexOf("hide-system-bars")
                .takeIf { it >= 0 }
                ?: without.indexOf("scroll-to-top")
            without.toMutableList().apply {
                add(
                    if (anchor >= 0) anchor + 1 else size,
                    "haptic-feedback"
                )
            }
        }
        return regroupAdvanced(withHaptics)
    }

    /** The sections actually composed, in order (TV gating). */
    fun visibleOrder(
        stored: List<String>,
        group: Group,
        isTv: Boolean
    ): List<String> = sanitize(stored, group)
        .filter { !isTv || it !in PHONE_ONLY }

    /**
     * Fold a reordered visible subsequence (a drag on TV, where
     * phone-only cards are hidden) back into the full stored
     * order, preserving the hidden cards' slots.
     */
    fun mergeVisible(
        stored: List<String>,
        visibleOrder: List<String>,
        group: Group
    ): List<String> = sanitize(
        FilterPillOrder.mergeVisibleIntoStored(
            sanitize(stored, group), visibleOrder
        ),
        group
    )

    /**
     * Backup resolution for a present field: sanitized like a
     * stored order. An absent field (null, a backup written
     * before round 105) is not resolved here at all — import
     * leaves the current order untouched, the round-81 rule.
     */
    fun resolveBackup(imported: List<String>, group: Group): List<String> =
        sanitize(imported, group)

    /** Stored form: comma-joined ids (the filter-pill encoding). */
    fun encode(ids: List<String>): String = FilterPillOrder.encode(ids)

    /** Inverse of [encode]; tolerant of blanks and duplicates. */
    fun decode(raw: String?): List<String> = FilterPillOrder.decode(raw)

    /**
     * Height of the drag-pickup zone at the top of a section, in
     * dp: the card header (16dp padding + 40dp icon disc + title /
     * summary). A long press starting here picks the section up;
     * a long press deeper inside an expanded card (sliders,
     * chips, toggle rows) is left to those controls, and a plain
     * tap anywhere still clicks / collapses exactly as before.
     */
    const val HEADER_ZONE_DP = 84f

    /** True when a press at [yPx] from the section top may pick it up. */
    fun isDragStart(yPx: Float, headerZonePx: Float): Boolean =
        yPx >= 0f && yPx <= headerZonePx

    /** One vertical drag event: the (possibly reordered) visible
     *  ids and the offset to keep rendering the dragged section
     *  with, reduced by every slot jump so it stays under the
     *  finger. */
    data class DragStep(val ids: List<String>, val offsetY: Float)

    /**
     * Vertical drag step over the visible [ids] with measured
     * [heightsPx] aligned with them (spacer included, so spacing
     * is 0). [offsetY] is the accumulated physical drag offset;
     * up/down does not mirror in RTL, so fa and en drag the same.
     * Swap thresholds, centre clamping and the anti-oscillation
     * hysteresis are [FilterPillOrder.chipStep]'s, unchanged.
     */
    fun dragStep(
        ids: List<String>,
        draggedId: String,
        offsetY: Float,
        heightsPx: List<Float>
    ): DragStep {
        val step = FilterPillOrder.chipStep(
            ids = ids,
            draggedId = draggedId,
            offsetX = offsetY,
            widths = heightsPx,
            spacing = 0f,
            isRtl = false
        )
        return DragStep(step.ids, step.offsetX)
    }

    /**
     * Round 107 — one in-flight section drag, held transiently
     * by the Settings screen. Swaps rewrite only
     * [transientOrder]; the persisted/global order
     * ([SettingsSectionOrderSettings]) is untouched until the
     * drop, so a swap no longer republishes the whole Settings
     * composition (and rewrites prefs) on every neighbour
     * crossing. [startOrder] is the visible order at pickup.
     */
    data class DragSession(
        val group: Group,
        val startOrder: List<String>,
        val transientOrder: List<String>
    )

    /** Pickup: the transient order starts as the visible order. */
    fun beginDrag(group: Group, visibleOrder: List<String>): DragSession =
        DragSession(group, visibleOrder, visibleOrder)

    /**
     * The order to compose for [group]: the session's transient
     * order while that group is being dragged, the stored
     * visible order otherwise (the other group, and both groups
     * when no drag is in flight, stay live — a backup import
     * mid-drag still lands there).
     */
    fun visibleWithTransient(
        storedVisibleOrder: List<String>,
        group: Group,
        session: DragSession?
    ): List<String> =
        if (session != null && session.group == group) {
            session.transientOrder
        } else {
            storedVisibleOrder
        }

    /** One drag increment against the transient order only. */
    fun dragSessionStep(
        session: DragSession,
        draggedId: String,
        offsetY: Float,
        heightsPx: List<Float>
    ): Pair<DragSession, DragStep> {
        val step = dragStep(
            session.transientOrder, draggedId, offsetY, heightsPx
        )
        return session.copy(transientOrder = step.ids) to step
    }

    /**
     * Drop: the single order to persist, or null when the drag
     * ends where it started (no write at all). Persisting this
     * once, then clearing the session in the same snapshot,
     * keeps the composed order identical across the handover —
     * no flash back to the pickup order.
     */
    fun dropOrder(session: DragSession?): List<String>? =
        session?.transientOrder?.takeIf { it != session.startOrder }

    /**
     * Cancel: never an order to persist. The global order was
     * never touched during the drag, so clearing the session
     * alone reverts the list exactly to the pickup order.
     */
    fun cancelOrder(session: DragSession?): List<String>? = null

    // ---- Round 108: fixed-order visual drag ----
    // The list order never changes during the gesture (that
    // recomposed the whole Settings screen on every swap —
    // stiff/shaky on the phone). The dragged card follows the
    // finger in its graphicsLayer, neighbours glide by one
    // dragged-height, and the order commits once on drop.
    fun slotTops(heightsPx: List<Float>): List<Float> {
        var acc = 0f; return heightsPx.map { val t = acc; acc += it; t }
    }
    fun clampDragOffset(origin: Int, offsetY: Float, heightsPx: List<Float>): Float {
        if (heightsPx.isEmpty() || origin !in heightsPx.indices) return 0f
        val tops = slotTops(heightsPx)
        val min = -tops[origin]
        val max = tops.last() + heightsPx.last() - heightsPx[origin] - tops[origin]
        return offsetY.coerceIn(min, max)
    }
    // Round 109: leading-edge target + continuous neighbour
    // shift. Centre-crossing (round 108) kept neighbours still
    // while the dragged card covered them, then jumped them a
    // full dragged-height with a spring that could still be
    // running at drop/cancel (visible jump, unclear slot).
    // Now a neighbour starts gliding the moment the dragged
    // card's leading edge touches it and finishes exactly when
    // that edge passes its far side; the shift is a smoothstep
    // of the finger offset, read in the draw phase, so motion
    // is continuous, the gap opens gradually, and settle/cancel
    // (which animate the same offset) carry neighbours to their
    // final/origin slots with no residual spring to snap.
    fun targetIndex(origin: Int, offsetY: Float, heightsPx: List<Float>): Int {
        if (heightsPx.isEmpty() || origin !in heightsPx.indices) return origin
        var target = origin
        if (offsetY > 0f) {
            var start = 0f
            for (i in origin + 1 until heightsPx.size) {
                if (offsetY > start + heightsPx[i] / 2f) target = i
                start += heightsPx[i]
            }
        } else if (offsetY < 0f) {
            var start = 0f
            for (i in origin - 1 downTo 0) {
                if (-offsetY > start + heightsPx[i] / 2f) target = i
                start += heightsPx[i]
            }
        }
        return target
    }
    fun neighbourShift(index: Int, origin: Int, target: Int, draggedHeightPx: Float): Float = when {
        target > origin && index in (origin + 1)..target -> -draggedHeightPx
        target < origin && index in target until origin -> draggedHeightPx
        else -> 0f
    }
    /** Continuous shift for neighbour [index] at finger [offsetY]. */
    fun neighbourShiftContinuous(
        index: Int, origin: Int, offsetY: Float, heightsPx: List<Float>
    ): Float {
        if (origin !in heightsPx.indices || index !in heightsPx.indices ||
            index == origin || offsetY == 0f
        ) return 0f
        val draggedHeight = heightsPx[origin]
        val (start, span, sign) = if (index > origin) {
            if (offsetY <= 0f) return 0f
            Triple(
                heightsPx.subList(origin + 1, index).sum(),
                heightsPx[index], -1f
            )
        } else {
            if (offsetY >= 0f) return 0f
            Triple(
                heightsPx.subList(index + 1, origin).sum(),
                heightsPx[index], 1f
            )
        }
        if (span <= 0f) return 0f
        val p = ((kotlin.math.abs(offsetY) - start) / span)
            .coerceIn(0f, 1f)
        val eased = p * p * (3f - 2f * p)
        return sign * draggedHeight * eased
    }
    fun slotDelta(origin: Int, target: Int, heightsPx: List<Float>): Float {
        if (heightsPx.isEmpty()) return 0f
        val tops = slotTops(heightsPx)
        // Top of the target slot in the final order.
        val finalTops = slotTops(heightsPx.toMutableList().apply {
            add(target, removeAt(origin))
        })
        return finalTops[target] - tops[origin]
    }
    fun finalOrder(ids: List<String>, origin: Int, target: Int): List<String> =
        if (origin !in ids.indices || target !in ids.indices || origin == target) ids
        else ids.toMutableList().apply { add(target, removeAt(origin)) }
}

/**
 * Persisted Settings section orders as live state, in their own
 * one-purpose preferences file (the [HeaderOrderSettings]
 * pattern). An absent key means the default order. An update
 * persists and publishes at once, so the Settings list — and a
 * backup import — reacts immediately with no restart. Round
 * 107: a drag does NOT call this per swap; it reorders a
 * transient local session
 * ([SettingsSectionOrderLogic.DragSession]) and calls
 * [updateVisibleOrder] once, on drop.
 */
object SettingsSectionOrderSettings {
    const val PREFS_NAME = "settings_section_order"
    private const val KEY_MAIN_ORDER = "main_order"
    private const val KEY_ADVANCED_ORDER = "advanced_order"

    val mainOrder = mutableStateOf(
        SettingsSectionOrderLogic.DEFAULT_MAIN_ORDER
    )
    val advancedOrder = mutableStateOf(
        SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER
    )

    @Volatile
    private var loaded = false

    fun order(group: SettingsSectionOrderLogic.Group): List<String> =
        when (group) {
            SettingsSectionOrderLogic.Group.MAIN -> mainOrder.value
            SettingsSectionOrderLogic.Group.ADVANCED -> advancedOrder.value
        }

    /** Loads the saved orders once; later calls are no-ops. */
    fun ensureLoaded(context: Context): Boolean {
        if (loaded) return true
        synchronized(this) {
            if (!loaded) {
                try {
                    val prefs = context.getSharedPreferences(
                        PREFS_NAME, Context.MODE_PRIVATE
                    )
                    mainOrder.value = SettingsSectionOrderLogic.sanitize(
                        SettingsSectionOrderLogic.decode(
                            prefs.getString(KEY_MAIN_ORDER, null)
                        ),
                        SettingsSectionOrderLogic.Group.MAIN
                    )
                    advancedOrder.value =
                        SettingsSectionOrderLogic.sanitize(
                            SettingsSectionOrderLogic.decode(
                                prefs.getString(KEY_ADVANCED_ORDER, null)
                            ),
                            SettingsSectionOrderLogic.Group.ADVANCED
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
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(
                    KEY_MAIN_ORDER,
                    SettingsSectionOrderLogic.encode(mainOrder.value)
                )
                .putString(
                    KEY_ADVANCED_ORDER,
                    SettingsSectionOrderLogic.encode(advancedOrder.value)
                )
                .apply()
        } catch (e: Exception) {
            // A failed write keeps the previous persisted order.
        }
        loaded = true
    }

    /**
     * A drag dropped with a new visible order for [group]
     * (round 107: once per drag, never per swap); fold it into
     * the full stored order (hidden phone-only cards keep their
     * slots) and persist.
     */
    fun updateVisibleOrder(
        context: Context,
        group: SettingsSectionOrderLogic.Group,
        visibleOrder: List<String>
    ) {
        when (group) {
            SettingsSectionOrderLogic.Group.MAIN -> mainOrder.value =
                SettingsSectionOrderLogic.mergeVisible(
                    mainOrder.value, visibleOrder, group
                )
            SettingsSectionOrderLogic.Group.ADVANCED ->
                advancedOrder.value =
                    SettingsSectionOrderLogic.mergeVisible(
                        advancedOrder.value, visibleOrder, group
                    )
        }
        persist(context)
    }

    /**
     * Backup import. Each field is nullable in the backup: null
     * (a backup written before round 105) leaves that group's
     * current order untouched — never reset a reorder the user
     * already made (the round-81 rule). A present field replaces
     * the order, sanitized so it can never drop a section.
     */
    fun applyImported(
        context: Context,
        importedMainOrder: List<String>?,
        importedAdvancedOrder: List<String>?
    ) {
        if (importedMainOrder == null && importedAdvancedOrder == null) {
            return
        }
        ensureLoaded(context)
        importedMainOrder?.let {
            mainOrder.value = SettingsSectionOrderLogic.resolveBackup(
                it, SettingsSectionOrderLogic.Group.MAIN
            )
        }
        importedAdvancedOrder?.let {
            advancedOrder.value = SettingsSectionOrderLogic.resolveBackup(
                it, SettingsSectionOrderLogic.Group.ADVANCED
            )
        }
        persist(context)
    }
}
