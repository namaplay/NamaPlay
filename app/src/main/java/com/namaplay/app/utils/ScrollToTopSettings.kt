package com.namaplay.app.utils

import android.content.Context
import androidx.compose.runtime.mutableStateOf

/**
 * Round 77, item 2 — scroll-to-top button (Settings -> Advanced,
 * next to hide-bottom-bar-on-scroll).
 *
 * A small glass disc at the bottom centre of a main section,
 * shown once the section is scrolled down, tapping it smooth-
 * scrolls back to the top. Default ON; the toggle turns it off
 * everywhere. Phone only: on TV the button is never shown (a
 * floating disc appearing mid-grid would be a stray D-pad focus
 * stop fighting the TV focus graph — D-pad up already returns to
 * the top), so the Settings toggle is phone-only too, the
 * hide-bottom-bar pattern.
 *
 * Live state follows the [SectionVisibilitySettings] pattern:
 * snapshot state here, every update persists and publishes at
 * once, so every section (and a backup import) reacts immediately
 * with no restart. Each gated surface reads this state directly
 * after [ensureLoaded].
 */

/**
 * Pure scroll-to-top logic, free of Compose/Android types so it
 * is unit-testable (ScrollToTopVisibilityTest).
 */
object ScrollToTopLogic {

    /** Default: the button is on until the user turns it off. */
    const val DEFAULT_ENABLED = true

    /**
     * How far (dp) a section must be scrolled before the button
     * appears, while its first item is still partly visible. Past
     * the first item it always shows. 320dp is about a third of a
     * phone screen: deep enough that the button never pops up over
     * a barely-moved list, shallow enough to be there for the
     * long grids it exists for.
     */
    const val SHOW_THRESHOLD_DP = 320

    /**
     * Whether the button shows for a lazy list/grid: the setting
     * is on, this is not a TV, and the section is scrolled past
     * [thresholdPx] (or past its first item entirely, which for
     * the header-first Explore grids means the banner + filters
     * are gone, and for Favourites one full poster row).
     */
    fun isVisible(
        enabled: Boolean,
        isTv: Boolean,
        firstVisibleIndex: Int,
        firstVisibleOffsetPx: Int,
        thresholdPx: Int
    ): Boolean = enabled && !isTv &&
        (firstVisibleIndex > 0 || firstVisibleOffsetPx > thresholdPx)

    /**
     * Whether the button shows for a plain scroll column (Home):
     * same gates, scrolled past [thresholdPx].
     */
    fun isVisible(
        enabled: Boolean,
        isTv: Boolean,
        scrolledPx: Int,
        thresholdPx: Int
    ): Boolean = enabled && !isTv && scrolledPx > thresholdPx

    /** Shortest scroll-to-top glide (ms), for a short hop. */
    const val MIN_DURATION_MS = 180

    /**
     * Longest scroll-to-top glide (ms), however deep the
     * section is scrolled. Round 78 (item 3): the old
     * `animateScrollToItem(0)` default spec took noticeably
     * longer the deeper the list was and felt stiff; the trip
     * back to the top is now capped under half a second.
     */
    const val MAX_DURATION_MS = 450

    /**
     * Distance-aware glide duration: grows gently with the
     * distance so a short hop is quick and a long one still
     * reads as a smooth sweep, but never past [MAX_DURATION_MS]
     * — deep grids fly back instead of trudging. Pure, so the
     * curve is unit-tested (ScrollToTopGlideDurationTest).
     */
    fun durationMs(distanceDp: Float): Int {
        if (distanceDp <= 0f) return MIN_DURATION_MS
        val grown = MIN_DURATION_MS + distanceDp * 0.09f
        return grown.toInt().coerceIn(MIN_DURATION_MS, MAX_DURATION_MS)
    }

    /**
     * Round 79, item 1 — the longest distance (dp) the glide may
     * ANIMATE over. Round 78 capped only the duration: one tween
     * over the whole estimated distance, however deep. The frame
     * cost is what stuttered, not the clock — deep in a grid the
     * peak velocity is thousands of px per frame, so every frame
     * composes/measures a completely new viewport of poster cards
     * and starts Coil loads for posters flashing past (plus the
     * Haze source re-render for the bottom pill). Missed vsyncs
     * make the time-based tween jump in chunks: lag/stutter even
     * though the nominal duration was ≤450ms, and estimate error
     * added up to two easing-restart correction legs on top.
     *
     * The animated leg is therefore bounded to about two phone
     * screens. Deeper than that, the tap first JUMPS instantly
     * (`scrollToItem`) to an anchor [ANCHOR_LEG_DP] from the top —
     * the intermediate posters are never composed or loaded at
     * all — then glides the bounded remainder in one leg. Short
     * hops animate whole, exactly as round 78.
     */
    const val MAX_ANIMATED_DISTANCE_DP = 1500f

    /** Remainder (dp) left for the glide after the instant jump:
     * about 1.6 screens — long enough to read as a smooth sweep
     * into the top, short enough that each frame only composes
     * the usual scrolling slice of new cards. */
    const val ANCHOR_LEG_DP = 1200f

    /**
     * Round 80, item 8 — the carousel bounce. Round 79's leg
     * scrolled 1.15× the ESTIMATED remaining distance and then
     * snapped to the top if it stopped short. In Explore the
     * estimate is wrong by far more than 15%: item 0 is one
     * huge span (header pill + 296dp carousel + Continue
     * Watching + filters, ~750–950dp), but the estimate counts
     * it as one poster row (~220dp pitch). From the anchor the
     * estimate says ~1100dp while ~1600dp actually remain, so
     * the glide eased to a stop inside the header/carousel
     * area and the snap then jumped the last ~300–500dp in one
     * frame — the page visibly dropped/settled, then bounced
     * up once. (Where the estimate overshoots instead, the
     * 1.15× leg also scrolled past the top into the
     * PullToRefreshBox nested-scroll, pushing content down
     * before it sprang back.)
     *
     * The leg is therefore no longer a fixed-distance tween.
     * It is velocity-driven off the CURRENT remaining distance,
     * re-read every frame: exact once item 0 is visible (its
     * offset / first-visible offset), estimated before that.
     * Speed follows a constant-deceleration profile
     * v = sqrt(2·a·remaining), capped at
     * [MAX_GLIDE_SPEED_DP_PER_SEC], and each frame's step is
     * capped at the remaining distance, so the glide can
     * neither stop short (when the exact remaining turns out
     * larger than the estimate, speed simply rises a little
     * and the same motion continues) nor overshoot past the
     * top into pull-to-refresh. It lands exactly at offset 0
     * in one continuous motion; the snap remains only as a
     * never-in-practice safeguard.
     */
    const val MAX_GLIDE_SPEED_DP_PER_SEC = 6000f

    /** Frame-time clamp for the glide (ms): a hitch frame must
     * not turn into a double-size step. */
    const val MAX_GLIDE_FRAME_MS = 34L

    /**
     * Deceleration (dp/s²) for a glide starting
     * [initialRemainingDp] from the top, chosen so the
     * constant-deceleration profile covers it in
     * [legDurationMs] — the round-78/79 trip time, unchanged.
     */
    fun glideDecelerationDpPerSec2(initialRemainingDp: Float): Float {
        if (initialRemainingDp <= 0f) return 0f
        val seconds = legDurationMs(initialRemainingDp) / 1000f
        return 2f * initialRemainingDp / (seconds * seconds)
    }

    /** Glide speed (dp/s) at [remainingDp] from the top. */
    fun glideSpeedDpPerSec(
        remainingDp: Float,
        decelerationDpPerSec2: Float
    ): Float {
        if (remainingDp <= 0f || decelerationDpPerSec2 <= 0f) return 0f
        return minOf(
            MAX_GLIDE_SPEED_DP_PER_SEC,
            kotlin.math.sqrt(2f * decelerationDpPerSec2 * remainingDp)
        )
    }

    /**
     * One frame's glide step (dp): speed × frame time, never
     * more than [remainingDp] — the cap is what makes
     * overshoot past the top (and the pull-to-refresh push
     * down) impossible on the exact final approach.
     */
    fun glideStepDp(
        remainingDp: Float,
        decelerationDpPerSec2: Float,
        frameMs: Long
    ): Float {
        if (remainingDp <= 0f) return 0f
        val step = glideSpeedDpPerSec(remainingDp, decelerationDpPerSec2) *
            frameMs.coerceIn(0L, MAX_GLIDE_FRAME_MS) / 1000f
        return minOf(step, remainingDp)
    }

    /**
     * Exact pixels still to scroll when item 0 is in the layout:
     * at the top its offset equals the before-content padding;
     * scrolled down it sits that far above it.
     */
    fun exactRemainingPx(
        item0OffsetPx: Int,
        beforeContentPaddingPx: Int
    ): Float = (beforeContentPaddingPx - item0OffsetPx)
        .coerceAtLeast(0).toFloat()

    /** Exact remaining when known, the pitch estimate otherwise. */
    fun remainingPx(exactPx: Float?, estimatedPx: Float): Float =
        exactPx ?: estimatedPx

    /** True when [distanceDp] is deep enough to jump first and
     * glide only the bounded remainder (see above). */
    fun needsJump(distanceDp: Float): Boolean =
        distanceDp > MAX_ANIMATED_DISTANCE_DP

    /**
     * Anchor distance from the top in whole items/rows: how many
     * [pitchPx]-tall units make up [ANCHOR_LEG_DP]. At least 1
     * (never anchor ON the top item — the glide must have
     * somewhere to travel), 0 when the pitch is unknown.
     */
    fun anchorUnits(pitchPx: Float, pxPerDp: Float): Int {
        if (pitchPx <= 0f || pxPerDp <= 0f) return 0
        return (ANCHOR_LEG_DP * pxPerDp / pitchPx).toInt()
            .coerceAtLeast(1)
    }

    /**
     * Duration (ms) of the glide leg for a trip of [distanceDp]:
     * after a jump the leg is [ANCHOR_LEG_DP], so the whole trip
     * (instant jump + one leg) never exceeds the leg duration —
     * no correction legs, no easing restarts.
     */
    fun legDurationMs(distanceDp: Float): Int =
        durationMs(minOf(distanceDp, ANCHOR_LEG_DP))

    /**
     * Backup resolution: the field is nullable in the backup — a
     * backup written before round 77 carries null, and null
     * restores the default (on), the section-visibility pattern,
     * so a restore lands exactly as the backup describes.
     */
    fun enabledFromBackup(imported: Boolean?): Boolean =
        imported ?: DEFAULT_ENABLED
}

/**
 * Persisted scroll-to-top toggle as live state, in its own
 * one-purpose preferences file (the [SectionVisibilitySettings]
 * pattern). An absent key means the default (on).
 */
object ScrollToTopSettings {
    const val PREFS_NAME = "scroll_to_top"
    private const val KEY_ENABLED = "enabled"

    val enabled = mutableStateOf(ScrollToTopLogic.DEFAULT_ENABLED)

    @Volatile
    private var loaded = false

    /** Loads the saved value once; later calls are no-ops. */
    fun ensureLoaded(context: Context): Boolean {
        if (loaded) return true
        synchronized(this) {
            if (!loaded) {
                try {
                    val prefs = context.getSharedPreferences(
                        PREFS_NAME, Context.MODE_PRIVATE
                    )
                    enabled.value = prefs.getBoolean(
                        KEY_ENABLED, ScrollToTopLogic.DEFAULT_ENABLED
                    )
                } catch (e: Exception) {
                    // Default stands; the button is a convenience.
                }
                loaded = true
            }
        }
        return true
    }

    private fun persist(context: Context) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_ENABLED, enabled.value)
                .apply()
        } catch (e: Exception) {
            // A failed write keeps the previous persisted value.
        }
        loaded = true
    }

    fun update(context: Context, show: Boolean) {
        enabled.value = show
        persist(context)
    }

    /**
     * Backup import. Null (a backup from before round 77)
     * restores the default (on); see
     * [ScrollToTopLogic.enabledFromBackup].
     */
    fun applyImported(context: Context, importedEnabled: Boolean?) {
        enabled.value = ScrollToTopLogic.enabledFromBackup(importedEnabled)
        persist(context)
    }
}
