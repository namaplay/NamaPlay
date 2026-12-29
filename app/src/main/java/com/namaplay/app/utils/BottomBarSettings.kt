package com.namaplay.app.utils

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import com.namaplay.app.components.FilterPillOrder

/**
 * Round 57, items 1–3 — bottom-bar customisation: label mode, shape,
 * height and tab order (Settings → Advanced). The TV sidebar follows
 * the same tab order; label mode / shape / height are phone-bar only
 * (the sidebar keeps its own geometry).
 *
 * Live state follows the [BottomBarAutoHide] pattern: [BottomBarSettings]
 * holds snapshot state, every update persists and publishes at once, so
 * the bar over the Settings screen itself — and the scroll clearance
 * every bar screen adds via bottomBarClearance() — react the moment a
 * chip or the slider moves, with no restart. Backup import writes
 * through the same object for the same reason.
 *
 * Defaults reproduce the pre-round-57 bar exactly (labels always
 * shown, fully rounded pill, 58dp,
 * Home/Discover/Favorites/Downloads/Settings since round 100),
 * so an upgrade changes nothing until the user opts in.
 *
 * The first section in the stored order is also the section the
 * app opens on (see [BottomBarLogic.startupRoute]): reordering
 * another section to the front makes that section the startup
 * section on the next launch, on the phone bar and the TV rail
 * alike. The order itself — persisted here and carried in
 * backups — is the only input, so a restored backup's first
 * section opens first too, with no separate setting to keep in
 * sync.
 */

/** Which tabs show their text label under the icon. */
enum class BottomBarLabelMode {
    /**
     * Width-aware: all labels when each tab is wide enough to carry
     * one comfortably (tablet / landscape / wide bar), only the
     * selected tab's label on a narrow phone bar. See
     * [BottomBarLogic.resolveLabels].
     */
    AUTO,

    /** Only the selected tab shows its label. */
    SELECTED,

    /** Every tab shows its label (the pre-round-57 behaviour). */
    LABELED,

    /** No labels; icons only. */
    UNLABELED;

    companion object {
        /** Stored/backup form is the enum name; anything else is the default. */
        fun fromStored(raw: String?): BottomBarLabelMode =
            entries.firstOrNull { it.name == raw } ?: BottomBarSettings.DEFAULT_LABEL_MODE
    }
}

/** The label behaviour a [BottomBarLabelMode] resolves to at a given width. */
enum class BottomBarEffectiveLabels { ALL, SELECTED_ONLY, NONE }

/** Bar outline presets. All keep the same matte glass fill + faint border. */
enum class BottomBarShape {
    /** Fully rounded ends (the pre-round-57 pill). */
    PILL,

    /** Generously rounded rectangle. */
    ROUNDED,

    /** Slightly rounded rectangle. */
    SQUARER,

    // Round 58, item 4 — distinct silhouettes beyond the rounded
    // family. The outline is built in BottomNavigation (GenericShape
    // polygons / asymmetric corners); the matte glass fill, Haze
    // clip and selected disc are unchanged.
    /** Sharp-cornered rectangle. */
    SQUARE,

    /** All four corners cut diagonally (octagon-ish). */
    CUT,

    /** Asymmetric leaf: two opposite corners fully rounded. */
    LEAF,

    /** Pointed ends (elongated hexagon). */
    HEXAGON,

    /** Parallelogram with slanted ends. */
    SLANTED;

    companion object {
        fun fromStored(raw: String?): BottomBarShape =
            entries.firstOrNull { it.name == raw } ?: BottomBarSettings.DEFAULT_SHAPE
    }
}

/**
 * Pure bottom-bar logic, free of Compose/Android types so it is
 * unit-testable (BottomBarSettingsTest).
 */
object BottomBarLogic {

    /** Bar height bounds (dp). 48 keeps a full touch target and fits
     *  icon + label; 150 (round 76, item 2; 100 in round 60, 88 in
     *  round 58, 72 before) is the tallest Jason asked to allow. The
     *  slider steps by 2dp. Clearance follows the chosen height live
     *  (bottomBarClearance), so content clears even a 150dp bar;
     *  persisted values from older builds (≤100) stay valid, and the
     *  default is unchanged. */
    const val MIN_HEIGHT_DP = 48
    // Round 76, item 2: raised from 100 — Jason asked for taller.
    const val MAX_HEIGHT_DP = 150
    const val DEFAULT_HEIGHT_DP = 58
    const val HEIGHT_STEP_DP = 2

    /** Tab routes in default order: the pre-round-57 order with
     *  Downloads (round 100) directly before Settings. Must match
     *  AppScreens.screens routes (asserted in the unit test; kept as
     *  plain strings here so utils does not depend on navigation). */
    val DEFAULT_ORDER: List<String> =
        listOf("home", "discover", "favorites", "downloads", "settings")

    /** Per-tab width (dp) at/above which AUTO shows every label:
     *  the 5-tab bar (round 100) needs ~500dp of pill — tablet and
     *  landscape phones qualify, portrait phones (~328dp pill) do
     *  not. */
    const val AUTO_LABELED_MIN_TAB_WIDTH_DP = 100f

    /** Bar width bounds (round 58, item 3): percent of the width
     *  available inside the 16dp screen-edge margins, centred.
     *  100 reproduces the pre-round-58 full-width pill exactly;
     *  50 (round 76, item 2; 70 before) keeps each tab ~30dp on a
     *  360dp phone (five tabs since round 100), so labels shrink
     *  (AUTO drops to the selected label) but icons/touch targets
     *  stay usable and
     *  scrub/reorder math (which reads the real row width) is
     *  unaffected. The slider steps by 2%; default unchanged. */
    const val MIN_WIDTH_PERCENT = 50
    const val MAX_WIDTH_PERCENT = 100
    const val DEFAULT_WIDTH_PERCENT = 100
    const val WIDTH_STEP_PERCENT = 2

    /** Gap between neighbouring tabs in the inner row (dp). */
    const val TAB_SPACING_DP = 2f

    /**
     * Width (dp) of one tab in an inner row [innerWidthDp] wide
     * holding [count] equal tabs separated by [TAB_SPACING_DP]
     * gaps: the gaps come off first, so count tabs + (count - 1)
     * gaps fill the row exactly. (Round 100: the bar hard-coded
     * the old 4-tab 6dp of gaps; with five tabs the row overflowed
     * its inner width by 2dp and the last tab/disc sat 2dp past
     * the pill's inner edge. One function now feeds the row, the
     * disc, the reorder widths and the lens diameter.)
     */
    fun tabWidthDp(innerWidthDp: Float, count: Int): Float {
        if (count <= 0 || innerWidthDp <= 0f) return 0f
        val gaps = TAB_SPACING_DP * (count - 1).coerceAtLeast(0)
        return ((innerWidthDp - gaps) / count).coerceAtLeast(0f)
    }

    fun clampWidthPercent(percent: Int): Int =
        percent.coerceIn(MIN_WIDTH_PERCENT, MAX_WIDTH_PERCENT)

    /** Slider values arrive as Float; snap to the step grid, then clamp. */
    fun snapWidthPercent(percent: Float): Int {
        val steps = Math.round((percent - MIN_WIDTH_PERCENT) / WIDTH_STEP_PERCENT)
        return clampWidthPercent(MIN_WIDTH_PERCENT + steps * WIDTH_STEP_PERCENT)
    }

    fun clampHeightDp(heightDp: Int): Int =
        heightDp.coerceIn(MIN_HEIGHT_DP, MAX_HEIGHT_DP)

    /** Slider values arrive as Float; snap to the step grid, then clamp. */
    fun snapHeightDp(heightDp: Float): Int {
        val steps = Math.round((heightDp - MIN_HEIGHT_DP) / HEIGHT_STEP_DP)
        return clampHeightDp(MIN_HEIGHT_DP + steps * HEIGHT_STEP_DP)
    }

    /**
     * Resolve [mode] at the bar's current inner [barWidthDp] for
     * [tabCount] tabs. Only AUTO depends on the width.
     */
    /**
     * Tab width below which five labels cannot physically fit
     * side by side even auto-fitted (50% bar width on a phone is
     * ~30dp per tab; «علاقه‌مندی‌ها» needs ~55dp at the 9sp
     * floor). LABELED then resolves to the selected label only —
     * shown full-width over its slot — instead of five truncated
     * labels. At every width where labels can fit, LABELED is
     * honoured exactly.
     */
    const val LABELED_MIN_TAB_WIDTH_DP = 48f

    fun resolveLabels(
        mode: BottomBarLabelMode,
        barWidthDp: Float,
        tabCount: Int
    ): BottomBarEffectiveLabels = when (mode) {
        BottomBarLabelMode.LABELED ->
            if (tabCount > 0 &&
                barWidthDp / tabCount < LABELED_MIN_TAB_WIDTH_DP
            ) {
                BottomBarEffectiveLabels.SELECTED_ONLY
            } else {
                BottomBarEffectiveLabels.ALL
            }
        BottomBarLabelMode.SELECTED -> BottomBarEffectiveLabels.SELECTED_ONLY
        BottomBarLabelMode.UNLABELED -> BottomBarEffectiveLabels.NONE
        BottomBarLabelMode.AUTO ->
            if (tabCount > 0 && barWidthDp / tabCount >= AUTO_LABELED_MIN_TAB_WIDTH_DP) {
                BottomBarEffectiveLabels.ALL
            } else {
                BottomBarEffectiveLabels.SELECTED_ONLY
            }
    }

    /** Whether the tab at [selected] shows its label under [effective]. */
    fun labelVisible(effective: BottomBarEffectiveLabels, selected: Boolean): Boolean =
        when (effective) {
            BottomBarEffectiveLabels.ALL -> true
            BottomBarEffectiveLabels.SELECTED_ONLY -> selected
            BottomBarEffectiveLabels.NONE -> false
        }

    /**
     * Corner radius (dp) for [shape] at [heightDp]. PILL is always
     * half the height (fully rounded ends at any height); the other
     * presets cap at their radius but never exceed half the height,
     * so the outline can never self-intersect at the minimum height.
     */
    fun cornerRadiusDp(shape: BottomBarShape, heightDp: Int): Float {
        val half = clampHeightDp(heightDp) / 2f
        return when (shape) {
            BottomBarShape.PILL -> half
            BottomBarShape.ROUNDED -> minOf(24f, half)
            BottomBarShape.SQUARER -> minOf(12f, half)
            // Round 58 shapes are polygons / asymmetric corners,
            // not a uniform radius; LEAF's rounded corners use half.
            BottomBarShape.LEAF -> half
            BottomBarShape.SQUARE,
            BottomBarShape.CUT,
            BottomBarShape.HEXAGON,
            BottomBarShape.SLANTED -> 0f
        }
    }

    /**
     * Corner radius (dp) of the selected/pressed disc. Unchanged
     * for the round-57 shapes (concentric with the bar outline,
     * inset 4dp); the round-58 polygon shapes keep the same matte
     * pill disc (half height minus the inset) instead of inheriting
     * sharp/pointed corners.
     */
    fun discCornerRadiusDp(shape: BottomBarShape, heightDp: Int): Float =
        when (shape) {
            BottomBarShape.PILL,
            BottomBarShape.ROUNDED,
            BottomBarShape.SQUARER ->
                (cornerRadiusDp(shape, heightDp) - 4f).coerceAtLeast(0f)
            else -> (clampHeightDp(heightDp) / 2f - 4f).coerceAtLeast(0f)
        }

    /** Icon size (dp) for a bar height: a touch smaller at the
     *  minimum (icon + label must fit), a touch larger when tall. */
    fun iconSizeDp(heightDp: Int): Int = when {
        heightDp <= 52 -> 22
        heightDp >= 78 -> 28
        heightDp >= 66 -> 26
        else -> 24
    }

    /**
     * The tabs to show for a [stored] order: known routes in stored
     * order, missing ones appended in default order, unknown or
     * duplicated ids ignored — a stored order can never drop or
     * duplicate a tab (same merge as the filter pills / Explore tabs).
     *
     * Round 100 migration: a stored/backup order written before the
     * Downloads tab existed has no "downloads" entry, and the plain
     * merge would append it AFTER Settings. Downloads belongs
     * directly before Settings, so when it is missing from [stored]
     * it is inserted immediately before "settings" wherever the user
     * had put Settings — their existing order is otherwise kept
     * exactly. Once "downloads" is in the stored order (the user
     * reordered the bar, or a newer backup is imported) its stored
     * position is respected like every other tab's, even if that is
     * after Settings.
     */
    fun sanitizeOrder(stored: List<String>): List<String> {
        val merged = FilterPillOrder.merge(stored, DEFAULT_ORDER)
        if ("downloads" in stored) return merged
        val withoutDownloads = merged - "downloads"
        val settingsIndex = withoutDownloads.indexOf("settings")
        return withoutDownloads.toMutableList().apply {
            add(if (settingsIndex >= 0) settingsIndex else size, "downloads")
        }
    }

    /**
     * The section the app opens on for a [stored] tab order: the
     * first tab of the bar / rail exactly as the user sees it.
     * Going through [sanitizeOrder] means every stored form is
     * safe — empty, unknown or duplicated ids fall back towards
     * the default order (Home first), a pre-Downloads order opens
     * on whatever the round-100 migration puts first, and a full
     * reordered order (the persisted form and the backup form
     * alike) opens on its first section, whichever of the five
     * that is.
     */
    fun startupRoute(stored: List<String>): String =
        sanitizeOrder(stored).first()

    /**
     * Scrub math (item 4): the logical tab index under a finger at
     * physical [xPx] inside a bar row [widthPx] wide holding [count]
     * equal tabs. In RTL the first logical tab sits at the physical
     * right, so the slot is mirrored. Positions outside the row clamp
     * to the end tabs, so dragging past either edge keeps the end tab
     * selected instead of losing the scrub.
     */
    fun scrubIndex(xPx: Float, widthPx: Float, count: Int, isRtl: Boolean): Int {
        if (count <= 0 || widthPx <= 0f) return 0
        val slot = (xPx / (widthPx / count)).toInt().coerceIn(0, count - 1)
        return if (isRtl) count - 1 - slot else slot
    }

    // ---- Round 81, item 10: liquid-glass lens -------------------------
    // Optional style (default off): a magnifying glass lens follows the
    // finger across the tabs, the tab under it enlarges/highlights, and
    // selection happens on RELEASE (unlike scrub's select-on-entry).
    // All geometry here is physical x inside the inner row (the same
    // coordinate space as scrubIndex); logical indices mirror in RTL.

    /** Lens diameter cap (dp): a very tall bar (up to 150dp) or a wide
     *  tablet tab must not grow a dinner plate over the content. */
    const val LENS_MAX_DIAMETER_DP = 104f

    /** Icon/label magnification of the tab centred under the lens. */
    const val LENS_MAX_MAGNIFICATION = 1.30f

    /**
     * Lens diameter (dp) for a bar [barHeightDp] tall with tabs
     * [tabWidthDp] wide: ~1.45× the bar height (the reference lens
     * overflows the pill top and bottom), but never much wider than
     * one tab and never past [LENS_MAX_DIAMETER_DP]. On a narrow bar
     * (50% width) the tab bound wins and the lens is smaller than the
     * bar is tall — magnification still reads, nothing covers the
     * neighbouring tabs whole.
     */
    fun lensDiameterDp(barHeightDp: Int, tabWidthDp: Float): Float {
        val byHeight = clampHeightDp(barHeightDp) * 1.45f
        val byTab = if (tabWidthDp > 0f) tabWidthDp * 1.08f else byHeight
        return minOf(byHeight, byTab, LENS_MAX_DIAMETER_DP)
            .coerceAtLeast(1f)
    }

    /**
     * Where the lens centre may sit for a finger at physical [xPx] in
     * a row [widthPx] wide holding [count] equal tabs: clamped to the
     * end tabs' centres, so dragging past either edge parks the lens
     * on the end tab (the release still selects it) instead of the
     * lens sliding off the pill.
     */
    fun lensCenterClamped(xPx: Float, widthPx: Float, count: Int): Float {
        if (count <= 0 || widthPx <= 0f) return 0f
        val slot = widthPx / count
        return xPx.coerceIn(slot / 2f, widthPx - slot / 2f)
    }

    /** Physical centre x of the logical tab [index] (mirrored in RTL). */
    fun lensTabCenterPx(
        index: Int,
        widthPx: Float,
        count: Int,
        isRtl: Boolean
    ): Float {
        if (count <= 0 || widthPx <= 0f) return 0f
        val slot = widthPx / count
        val physical = if (isRtl) count - 1 - index.coerceIn(0, count - 1)
            else index.coerceIn(0, count - 1)
        return physical * slot + slot / 2f
    }

    /**
     * Magnification for a tab whose centre is [distancePx] from the
     * lens centre, tabs [tabWidthPx] apart: [LENS_MAX_MAGNIFICATION]
     * centred under the lens, easing quadratically to 1 one tab away
     * (so neighbours swell slightly as the lens approaches, then hand
     * over — continuous, no pop when the candidate flips).
     */
    fun lensMagnification(distancePx: Float, tabWidthPx: Float): Float {
        if (tabWidthPx <= 0f) return 1f
        val proximity = (1f - kotlin.math.abs(distancePx) / tabWidthPx)
            .coerceIn(0f, 1f)
        return 1f + (LENS_MAX_MAGNIFICATION - 1f) * proximity * proximity
    }

    /**
     * The tab a lens release at physical [xPx] selects: plain
     * [scrubIndex] with NO boundary hysteresis — the release position
     * is the final intent, exactly like the scrub release (round 60).
     * Hysteresis is only for the during-drag candidate highlight.
     */
    fun lensReleaseIndex(
        xPx: Float,
        widthPx: Float,
        count: Int,
        isRtl: Boolean
    ): Int = scrubIndex(xPx, widthPx, count, isRtl)
}

/**
 * Persisted bottom-bar customisation as live state. One-purpose
 * values in the existing "bottom_bar" preferences file (shared with
 * the hide-on-scroll toggle in StorageUtils, which owns that key).
 * An absent key means the default.
 */
object BottomBarSettings {
    val DEFAULT_LABEL_MODE = BottomBarLabelMode.LABELED
    val DEFAULT_SHAPE = BottomBarShape.PILL

    const val PREFS_NAME = "bottom_bar"
    private const val KEY_LABEL_MODE = "label_mode"
    private const val KEY_SHAPE = "shape"
    private const val KEY_HEIGHT_DP = "height_dp"
    private const val KEY_TAB_ORDER = "tab_order"
    private const val KEY_WIDTH_PERCENT = "width_percent"
    private const val KEY_LIQUID_GLASS_LENS = "liquid_glass_lens"

    val labelMode = mutableStateOf(DEFAULT_LABEL_MODE)
    val shape = mutableStateOf(DEFAULT_SHAPE)
    val heightDp = mutableStateOf(BottomBarLogic.DEFAULT_HEIGHT_DP)
    val order = mutableStateOf(BottomBarLogic.DEFAULT_ORDER)
    val widthPercent = mutableStateOf(BottomBarLogic.DEFAULT_WIDTH_PERCENT)

    /** Round 81, item 10: liquid-glass lens style. Default OFF —
     *  the bar behaves exactly as before until the user opts in.
     *  Phone bar only; the TV sidebar never reads it. */
    val liquidGlassLens = mutableStateOf(false)

    /** Round 58, item 5: whether the «نوار پایین» card in Settings
     *  → Advanced is expanded. Round 84, item 3: in-memory only,
     *  closed by default, reset when Settings is left — expanded
     *  sections no longer stay open across section switches.
     *  Not persisted, not in backups. */
    val settingsCardExpanded = mutableStateOf(false)

    @Volatile
    private var loaded = false

    /** Loads the saved values once; later calls are no-ops. */
    fun ensureLoaded(context: Context): Boolean {
        if (loaded) return true
        synchronized(this) {
            if (!loaded) {
                try {
                    val prefs = context.getSharedPreferences(
                        PREFS_NAME, Context.MODE_PRIVATE
                    )
                    labelMode.value =
                        BottomBarLabelMode.fromStored(prefs.getString(KEY_LABEL_MODE, null))
                    shape.value =
                        BottomBarShape.fromStored(prefs.getString(KEY_SHAPE, null))
                    heightDp.value = BottomBarLogic.clampHeightDp(
                        prefs.getInt(KEY_HEIGHT_DP, BottomBarLogic.DEFAULT_HEIGHT_DP)
                    )
                    order.value = BottomBarLogic.sanitizeOrder(
                        FilterPillOrder.decode(prefs.getString(KEY_TAB_ORDER, null))
                    )
                    widthPercent.value = BottomBarLogic.clampWidthPercent(
                        prefs.getInt(
                            KEY_WIDTH_PERCENT,
                            BottomBarLogic.DEFAULT_WIDTH_PERCENT
                        )
                    )
                    liquidGlassLens.value =
                        prefs.getBoolean(KEY_LIQUID_GLASS_LENS, false)
                } catch (e: Exception) {
                    // Defaults stand; customisation is a convenience.
                }
                loaded = true
            }
        }
        return true
    }

    /**
     * The section a launch opens on: the first section of the
     * current order (see [BottomBarLogic.startupRoute]). Read at
     * splash timeout, so the persisted order is loaded before the
     * landing section is chosen even though the bar / rail itself
     * only composes after splash. Reorder, reset and backup
     * import all publish through [order], so the next launch —
     * including a relaunch in the same process — reads the new
     * first section; the running session's back stack is never
     * moved by this (its anchor is the section it started on,
     * see AppScreens.sectionNavigationPlan).
     */
    fun startupRoute(context: Context): String {
        ensureLoaded(context)
        return BottomBarLogic.startupRoute(order.value)
    }

    private fun persist(context: Context) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(KEY_LABEL_MODE, labelMode.value.name)
                .putString(KEY_SHAPE, shape.value.name)
                .putInt(KEY_HEIGHT_DP, heightDp.value)
                .putString(KEY_TAB_ORDER, FilterPillOrder.encode(order.value))
                .putInt(KEY_WIDTH_PERCENT, widthPercent.value)
                .putBoolean(KEY_LIQUID_GLASS_LENS, liquidGlassLens.value)
                .apply()
        } catch (e: Exception) {
            // A failed write keeps the previous persisted values.
        }
        loaded = true
    }

    fun updateLabelMode(context: Context, mode: BottomBarLabelMode) {
        labelMode.value = mode
        persist(context)
    }

    fun updateShape(context: Context, newShape: BottomBarShape) {
        shape.value = newShape
        persist(context)
    }

    /** Live height from the slider; snapped + clamped before publishing. */
    fun updateHeightDp(context: Context, newHeightDp: Float) {
        heightDp.value = BottomBarLogic.snapHeightDp(newHeightDp)
        persist(context)
    }

    /** Live width from the slider; snapped + clamped before publishing. */
    fun updateWidthPercent(context: Context, newPercent: Float) {
        widthPercent.value = BottomBarLogic.snapWidthPercent(newPercent)
        persist(context)
    }

    fun updateLiquidGlassLens(context: Context, enabled: Boolean) {
        liquidGlassLens.value = enabled
        persist(context)
    }

    /** Round 84, item 3: in-memory only (see [settingsCardExpanded]);
     *  the context parameter stays for the existing call sites. */
    fun updateSettingsCardExpanded(context: Context, expanded: Boolean) {
        settingsCardExpanded.value = expanded
    }

    /** Round 84, item 3: leaving Settings closes the card again. */
    fun resetSettingsCardExpanded() {
        settingsCardExpanded.value = false
    }

    fun updateOrder(context: Context, routes: List<String>) {
        order.value = BottomBarLogic.sanitizeOrder(routes)
        persist(context)
    }

    /** Settings reset button: label mode, shape, height, order,
     *  width and the lens style back to the defaults. Hide-on-scroll
     *  is a separate toggle and is left alone. */
    fun resetAll(context: Context) {
        labelMode.value = DEFAULT_LABEL_MODE
        shape.value = DEFAULT_SHAPE
        heightDp.value = BottomBarLogic.DEFAULT_HEIGHT_DP
        order.value = BottomBarLogic.DEFAULT_ORDER
        widthPercent.value = BottomBarLogic.DEFAULT_WIDTH_PERCENT
        liquidGlassLens.value = false
        persist(context)
    }

    /**
     * Backup import. Every field is nullable in the backup: a backup
     * written before round 57 carries none of them, and null restores
     * the default for that field (the hide-system-bars / auto-cache
     * pattern), so a restore lands exactly as the backup describes.
     */
    fun applyImported(
        context: Context,
        importedLabelMode: String?,
        importedShape: String?,
        importedHeightDp: Int?,
        importedOrder: List<String>?,
        // Round 58, item 3: nullable like the rest — a backup
        // written before round 58 restores the full-width default.
        importedWidthPercent: Int? = null,
        // Round 81, item 10: nullable like the rest — a backup
        // written before round 81 restores the lens OFF default.
        importedLiquidGlassLens: Boolean? = null
    ) {
        labelMode.value = BottomBarLabelMode.fromStored(importedLabelMode)
        shape.value = BottomBarShape.fromStored(importedShape)
        heightDp.value = BottomBarLogic.clampHeightDp(
            importedHeightDp ?: BottomBarLogic.DEFAULT_HEIGHT_DP
        )
        order.value = BottomBarLogic.sanitizeOrder(importedOrder.orEmpty())
        widthPercent.value = BottomBarLogic.clampWidthPercent(
            importedWidthPercent ?: BottomBarLogic.DEFAULT_WIDTH_PERCENT
        )
        liquidGlassLens.value = importedLiquidGlassLens ?: false
        persist(context)
    }
}
