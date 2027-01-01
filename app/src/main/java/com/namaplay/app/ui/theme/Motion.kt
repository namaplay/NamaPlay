package com.namaplay.app.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/**
 * Round 65 — full-screen transitions: NO overlap, NO header pulse.
 * Round 64's fade-through still overlapped: exit 90ms with the
 * enter starting 40ms in left a crossover where the old screen
 * sat at ~20% alpha while the new one was already past 50% —
 * Jason still saw the sections lying over each other
 * («هنوز کمی صفحات روی هم می افتند»), and because each section
 * carries its own header pill inside the NavHost destination,
 * the two identical pills crossfaded too: fill and glyphs dipped
 * to ~65% mid-switch and doubled their shadows, which read as
 * the header trembling («header کمی لرزش دارد») on every tap and
 * every bottom-bar scrub step. Any alpha crossfade of two full
 * screens ghosts, and any sequenced fade pulses the in-screen
 * header out and back in — so same-level switches no longer
 * fade at all:
 *
 *  - Section switch (bottom-bar tabs / TV sidebar, in either
 *    direction, push or pop) and Explore tab switch
 *    (فیلم‌ها/سریال‌ها/تلویزیون): the swap itself is still an
 *    instant cut (EnterTransition.None / ExitTransition.None
 *    in AppNavigation, plain swap in DiscoverScreen, leaving
 *    destination at alpha 0), so there are zero
 *    both-screens-visible frames and the header pill is drawn
 *    exactly once. Round 82 (item 2) softened only the
 *    entering side with a fade + small rise because the bare
 *    cut felt too fast/dry/flashy; round 83 (items 3+4)
 *    removes the fade half — Jason's screenshot/recording
 *    show the entering section washed grey/dim at the fade's
 *    start alpha over the near-black backdrop, every pill,
 *    card, carousel and filter inside it greyed with it.
 *    The entering side now softens with the rise ONLY
 *    ([SectionEnterGate], alpha exactly 1 on every frame);
 *    the gate's continuity rule keeps rapid taps and
 *    scrubbing from ever jumping the rise back down. The
 *    bottom-bar disc glide and the Explore chip
 *    selection still animate, so the switch keeps its motion
 *    feedback where the finger is.
 *  - Forward to details/settings/search and back/pop: fully
 *    SEQUENCED fade-through. The outgoing screen fades to zero
 *    first ([screenExit] 50ms / [popExit] 80ms with the 3% sink);
 *    only then does the incoming screen start
 *    ([screenEnter] delay = the exit duration, fade + 3% rise;
 *    [popEnter] likewise). The two screens are never visible in
 *    the same frame — the enter delay equals the exit duration
 *    by construction (pinned by TransitionSequencingTest)
 *    — and the backdrop-only instant between them is a single
 *    trough the front-loaded enter easing climbs out of fast.
 *    Totals: 170ms forward, 160ms back.
 *  - Splash → startup section (first in the user's bar order):
 *    splash cuts out, the section fades in (no logo ghost over
 *    the arriving rows). TV forward/pop keep the same
 *    sequenced fades without the rise/sink, so D-pad focus never
 *    chases a moving target; TV section switches cut like the
 *    phone's. Reduced motion is an instant cut everywhere.
 *
 * Tweens, not springs, for these full-screen fades on purpose:
 * sequencing needs a guaranteed end time — a spring's asymptotic
 * tail is exactly what kept both screens composed and visible.
 *
 * Everything SMALLER than a screen keeps round 63's spring
 * physics, which Jason had no complaint about: press, bottom-bar
 * disc/labels, header glyph morphs, dialog appear, reorder
 * glide, pager snap. Those are near-critically damped (ζ
 * 0.92–0.95 for spatial, ζ = 1 for alpha/colour so nothing
 * overshoots past opaque), start moving on frame one, and
 * retarget with their current velocity when interrupted instead
 * of restarting from zero like a tween. Small touched elements
 * are slightly underdamped (ζ 0.8–0.9) — the overshoot is a
 * fraction of a dp and reads as softness, not bounce.
 *
 * The duration tokens survive only as nominal settle budgets:
 * they pick a stiffness in [enter]/[exit]/[state], and a few
 * non-animation callers still read them as milliseconds (Coil
 * crossfade, the Haze grace delay). The only other tweens in
 * the app are continuous/ambient loops (shimmer, spinner
 * rotation, progress, breathing backdrop) and the player/
 * expandable-text surfaces, where a spring would be wrong or
 * risky.
 *
 * Everything here is transform/alpha only (graphicsLayer), never
 * layout (the one expand/shrink pair in PlayerSettings keeps its
 * existing layout animation, now spring-driven), never blur, and
 * nothing blocks input while it runs. Reduced motion collapses
 * everything to an instant cut; TV navigation stays fade-only
 * (AppNavigation) so D-pad focus never chases a moving target.
 */
object NamaMotion {
    /** Nominal settle budgets (ms), mapped to stiffness below. */
    const val Fast = 100
    const val Standard = 200
    const val Screen = 230
    const val Exit = 190
    const val Dialog = 200

    // ---- Round 65 full-screen transitions (see header).
    // Section and Explore-tab switches swap instantly (no
    // NavHost enter/exit spec — the round-64 sectionEnter/
    // sectionExit fade-through pair stays deleted; its
    // crossover was the residual overlap and header pulse
    // Jason reported). Rounds 82/83 soften the entering side
    // only, via SectionEnterGate below (rise only since
    // round 83 — no alpha dim).
    // Forward/pop are sequenced fade-through tweens whose
    // timings live in these constants so the no-overlap
    // invariant (enter delay >= exit duration) is testable. ----

    /** Forward: outgoing screen gone in 50ms (3 frames). */
    const val ScreenExitMs = 50

    /** Forward: incoming starts only once the outgoing is gone. */
    const val ScreenEnterDelayMs = ScreenExitMs

    /** Forward: incoming fade + 3% rise, 120ms. Total 170ms. */
    const val ScreenEnterMs = 120

    /** Back/pop: top screen fade + 3% sink, 80ms. */
    const val PopExitMs = 80

    /** Back/pop: underneath starts only once the top is gone. */
    const val PopEnterDelayMs = PopExitMs

    /** Back/pop: underneath plain fade-in, 80ms. Total 160ms. */
    const val PopEnterMs = 80

    // ---- Round 82, item 2 / round 83, items 3+4 — section
    // switch softened, then un-dimmed. The round-65/78/81
    // instant cut (Enter/Exit None + leaving destination
    // drawn at alpha 0) removed every overlap and header
    // double-draw, but Jason reported the switch itself too
    // fast/dry/flashy, so round 82 faded the entering
    // section from alpha 0.40 while it rose. Round 83's
    // screenshot and recording reject that fade: at 0.40
    // over the near-black backdrop the whole entering
    // section — pills, cards, carousel, filters, header —
    // reads washed grey/dim for the first frames of every
    // switch (measured ~0.46x settled brightness on the
    // filter/carousel pills, chrome outside the layer at
    // full). The cut stays and the entering section now
    // softens with the RISE ONLY: alpha is exactly 1 on
    // every frame, content at full opacity from the swap
    // frame, and the small decelerating rise is the whole
    // softening. The leaving section is still alpha 0 once
    // the entering one is composed (AppNavigation registry,
    // round 83 — before that exactly one section stays
    // visible, so no blank/black flash frame either), the
    // header pill is drawn exactly once and never dims, and
    // mid-flight switches (rapid taps, scrub hops) continue
    // from the current progress so the rise offset never
    // jumps back down while the finger crosses tabs. TV
    // section switches and reduced motion stay instant cuts
    // (D-pad focus never chases a moving target). Explore
    // tab switches use the same gate on the tab-content
    // layer only, header and chips still throughout. ----

    /** Section enter rise duration from progress 0. */
    const val SectionEnterMs = 200

    /** Entering section rise, dp, scaled by (1 - progress).
     *  Round 82's effective peak offset was 0.6 x 8dp = 4.8dp
     *  (alpha 0.40 start); 6dp rise-only keeps the same
     *  order of softness with no dim. */
    const val SectionEnterRiseDp = 4f

    /** Round 111: NO section-enter fade at all. Round 92's
     *  0.88 start alpha still dimmed the whole entering
     *  destination — header pill included, since the header
     *  lives inside the destination layer — on every bottom-
     *  bar switch. The softening is the 4dp rise only, at
     *  alpha exactly 1 on every frame (the round-83 rule,
     *  restored); the leaving section is alpha 0 once the
     *  entering one is composed, so nothing ghosts through. */
    const val SectionEnterStartAlpha = 1f

    fun sectionEnterAlpha(progress: Float): Float = 1f

    /**
     * Progress a section enter starts from, given the gate's
     * current [current] progress. Settled (1) starts at 0 on
     * the swap frame — full rise, alpha 1 regardless.
     * Mid-flight (rapid tap / scrub hop) continues from
     * [current] itself: progress never decreases across a
     * switch, so the rise offset cannot jump back down and
     * scrubbing cannot pulse.
     */
    fun sectionEnterStartProgress(current: Float): Float =
        if (current >= 0.99f) 0f
        else current.coerceIn(0f, 1f)

    /**
     * Enter duration from [startProgress]: scaled by the
     * remaining distance so a mid-flight continuation keeps
     * roughly the same velocity instead of crawling the last
     * stretch over the full [SectionEnterMs].
     */
    fun sectionEnterDurationMs(startProgress: Float): Int {
        val remaining = 1f - startProgress.coerceIn(0f, 1f)
        return (SectionEnterMs * remaining).toInt().coerceAtLeast(50)
    }

    /** Section enter spec: front-loaded, no overshoot. */
    fun sectionEnterSpec(startProgress: Float): FiniteAnimationSpec<Float> =
        tween(durationMillis = sectionEnterDurationMs(startProgress),
            easing = LinearOutSlowInEasing)

    /**
     * Round 84, item 1 — the entering section's rise offset in
     * px for gate [progress]: full [SectionEnterRiseDp] at
     * progress 0, exactly 0 at rest. The destination layer
     * (AppNavigation) translates by this; a section header
     * inside that layer counter-translates by its exact
     * negative ([sectionRiseCounter]), so the header's net
     * offset is 0 on every frame while the content below it
     * still rises. Before this, the rise wrapped the whole
     * destination including its header pill, so the pill was
     * displaced down by the full 6dp on every switch and
     * travelled back up — measured in Jason's recording: pill
     * top edge resting at y=52 (480-wide frames), y=59 on
     * switch frames, y=55 mid-rise. That travel, repeated on
     * rapid taps/scrubbing, is the header shake/vibration.
     * Discover's tab gate already excluded its header (content
     * layer only); this brings the section gate to the same
     * rule without hoisting per-section header state (title,
     * help action, TV focus graph) out of the NavHost.
     */
    fun sectionRiseOffsetPx(progress: Float, risePx: Float): Float =
        (1f - progress.coerceIn(0f, 1f)) * risePx

    /**
     * Forward to details/settings/search: fade and the slight
     * 3%-of-height rise share this one spec so alpha and offset
     * stay in sync. The delay equals [ScreenExitMs], so the
     * incoming screen's first frame is the outgoing screen's
     * first absent frame — never both visible. Generic because
     * it drives both the Float alpha leg and the IntOffset rise.
     */
    fun <T> screenEnter(): FiniteAnimationSpec<T> =
        tween(durationMillis = ScreenEnterMs,
            delayMillis = ScreenEnterDelayMs,
            easing = LinearOutSlowInEasing)

    /**
     * The screen underneath a forward navigation: fades out in
     * [ScreenExitMs] and does not move — no parallax. Fast
     * enough that the tap still feels answered on frame one
     * (the list starts leaving immediately) while the details
     * arrive without ghosting over it.
     */
    fun screenExit(): FiniteAnimationSpec<Float> =
        tween(durationMillis = ScreenExitMs,
            easing = FastOutLinearInEasing)

    /**
     * Back/pop, screen underneath: plain fade-in starting only
     * once the top screen has fully left ([PopEnterDelayMs] =
     * [PopExitMs]), so the list never shows through the sinking
     * details page.
     */
    fun popEnter(): FiniteAnimationSpec<Float> =
        tween(durationMillis = PopEnterMs,
            delayMillis = PopEnterDelayMs,
            easing = LinearOutSlowInEasing)

    /**
     * Back/pop, leaving top screen: fade and slight 3% sink
     * share this spec, the exact reverse of the forward rise.
     * Generic for alpha + IntOffset legs.
     */
    fun <T> popExit(): FiniteAnimationSpec<T> =
        tween(durationMillis = PopExitMs,
            easing = FastOutLinearInEasing)

    // ---- Spatial springs (typed, 1px visibility threshold so the
    // animation truly finishes when the eye says it has — a
    // default-threshold spring would keep both screens composed
    // through an invisible sub-pixel tail). ----

    /**
     * Bottom pill show/hide (full pill-height travel below the
     * screen edge, both directions on one clock). ζ 0.95 / k 800.
     */
    fun barSpring(): FiniteAnimationSpec<IntOffset> =
        spring(dampingRatio = 0.95f, stiffness = 800f,
            visibilityThreshold = IntOffset(1, 1))

    /**
     * Header glyph morph (language + theme buttons): small
     * travel, slightly underdamped so it feels alive in the
     * hand. ζ 0.85 / k 900 (overshoot <0.5dp). The section
     * title no longer slides (round 65: fade only, in place —
     * a moving title was part of the header-tremble class).
     */
    fun headerSpring(): FiniteAnimationSpec<IntOffset> =
        spring(dampingRatio = 0.85f, stiffness = 900f,
            visibilityThreshold = IntOffset(1, 1))

    /** Bottom-bar tab label slide. ζ 0.9 / k 1200. */
    fun labelSpring(): FiniteAnimationSpec<IntOffset> =
        spring(dampingRatio = 0.9f, stiffness = 1200f,
            visibilityThreshold = IntOffset(1, 1))

    /**
     * Reorder neighbour glide (bottom-bar tabs, Explore tabs,
     * genre pills): stiff enough to keep up with centre-entry
     * swaps during a fast drag, and it retargets with velocity
     * when the next swap lands mid-glide. ζ 0.95 / k 1400.
     */
    fun placementSpring(): FiniteAnimationSpec<IntOffset> =
        spring(dampingRatio = 0.95f, stiffness = 1400f,
            visibilityThreshold = IntOffset(1, 1))

    /** Settings expand (PlayerSettings buffer section). ζ 0.95 / k 850. */
    fun expandSpring(): FiniteAnimationSpec<IntSize> =
        spring(dampingRatio = 0.95f, stiffness = 850f,
            visibilityThreshold = IntSize(1, 1))

    /** Settings shrink — quicker than expand, like Back. ζ 0.95 / k 1150. */
    fun shrinkSpring(): FiniteAnimationSpec<IntSize> =
        spring(dampingRatio = 0.95f, stiffness = 1150f,
            visibilityThreshold = IntSize(1, 1))

    // ---- Alpha/colour springs (critically damped: no overshoot
    // past opaque, no out-of-gamut colour). ----

    /** Fade in (TV/splash). ζ 1 / k 850. */
    fun fadeSpring(): FiniteAnimationSpec<Float> =
        spring(dampingRatio = 1f, stiffness = 850f,
            visibilityThreshold = 0.002f)

    /** Fade out (TV/splash) — quicker than in. ζ 1 / k 1150. */
    fun fadeOutSpring(): FiniteAnimationSpec<Float> =
        spring(dampingRatio = 1f, stiffness = 1150f,
            visibilityThreshold = 0.002f)

    /**
     * Generic entrance spec for alpha/colour/pager callers, keyed
     * by the old duration token so every existing call site became
     * a spring without churn. Spatial (IntOffset/IntSize) callers
     * use the typed springs above for their 1px threshold.
     * duration 0 = instant cut (reduced motion).
     */
    fun <T> enter(duration: Int = Standard): FiniteAnimationSpec<T> = when {
        duration <= 0 -> snap()
        duration <= Fast -> spring(dampingRatio = 1f, stiffness = 1400f)
        duration <= Exit -> spring(dampingRatio = 1f, stiffness = 1050f)
        duration <= Standard -> spring(dampingRatio = 1f, stiffness = 950f)
        duration <= Screen -> spring(dampingRatio = 1f, stiffness = 850f)
        // Full-page pager travel (HomeBanner auto-advance, 400):
        // a soft glide across a whole page, settled ~320ms.
        else -> spring(dampingRatio = 0.95f, stiffness = 380f)
    }

    /** Generic exit spec — always stiffer than the matching enter. */
    fun <T> exit(duration: Int = Exit): FiniteAnimationSpec<T> = when {
        duration <= 0 -> snap()
        duration <= Fast -> spring(dampingRatio = 1f, stiffness = 1500f)
        duration <= Standard -> spring(dampingRatio = 1f, stiffness = 1150f)
        duration <= Screen -> spring(dampingRatio = 1f, stiffness = 950f)
        else -> spring(dampingRatio = 1f, stiffness = 500f)
    }

    /** State-change spec (colour/scale on a control that stays). */
    fun <T> state(duration: Int = Fast): FiniteAnimationSpec<T> = when {
        duration <= 0 -> snap()
        duration <= Fast -> spring(dampingRatio = 1f, stiffness = 1600f)
        duration <= Standard -> spring(dampingRatio = 1f, stiffness = 850f)
        else -> spring(dampingRatio = 1f, stiffness = 600f)
    }

    /**
     * Press feedback spring: lands inside the tap (~90% by 80ms),
     * tiny underdamp so release feels soft, not snapped.
     * ζ 0.8 / k 1400 (was 0.85 / 900).
     */
    fun pressSpring() = spring<Float>(dampingRatio = 0.8f, stiffness = 1400f)

    /**
     * Bottom-bar disc glide (+ tab label icon compensation):
     * retargets with velocity while scrubbing, stops on the slot
     * with sub-pixel overshoot. ζ 0.9 / k 700 (was 0.85 / 950):
     * softer and calmer, matching the disc's liquid stretch
     * while it travels (BottomNavigation).
     */
    fun discSpring() = spring<Float>(dampingRatio = 0.9f, stiffness = 700f)

    /**
     * Section-enter depth scale for gate [progress]: the
     * entering section settles from 98.5% to full size along
     * the rise, so a section switch reads as fade-through
     * depth without any alpha change (alpha stays exactly 1 —
     * the round-65 header-pulse rule).
     */
    fun sectionEnterScale(progress: Float): Float =
        0.985f + 0.015f * progress.coerceIn(0f, 1f)

    /**
     * Dialog rise spring: settles ~170ms, slight underdamp
     * absorbed by the alpha clamp in [dialogAppear].
     * ζ 0.85 / k 900 (was 0.88 / 650).
     */
    fun dialogSpring() = spring<Float>(dampingRatio = 0.85f, stiffness = 900f)

    /**
     * Snap settle for carousels (banner pager, Home rows): the
     * fling hands over real velocity and the spring carries it
     * onto the card edge. ζ 0.9 / k 550 (was 0.92 / 400) — rows
     * stop sooner without bouncing past the edge.
     */
    fun snapSpring() = spring<Float>(dampingRatio = 0.9f, stiffness = 550f)
}

/**
 * Round 82, item 2 / round 83, items 3+4 — drives the
 * entering section's rise (see [NamaMotion.SectionEnterMs]).
 * Round 82 also faded from alpha 0.40; round 83 deletes the
 * fade — the entering section was washed grey/dim over the
 * dark backdrop — so progress now drives ONLY the rise
 * offset and callers draw at alpha exactly 1.
 *
 * Why not a NavHost enterTransition: AnimatedContent
 * restarts the entering animation at its initial value on
 * every hop, so scrubbing across the bottom bar would jump
 * the rise back to full at each tab — a pulse. Why not a
 * plain Animatable set from LaunchedEffect: the effect runs
 * after the swap frame has composed, so the new section
 * would draw one frame at rest and then jump down to the
 * rise start. The gate is therefore updated SYNCHRONOUSLY
 * during composition ([onEntry], a plain-holder write, no
 * snapshot state) before the destination below it composes,
 * and the destination's graphicsLayer reads [progressFor]
 * in the draw phase: on the swap frame the entering section
 * already draws at the start progress, then [run] (from
 * LaunchedEffect) snaps the Animatable to that same value —
 * no visual change — and animates it to 1, each frame
 * invalidating only the draw.
 *
 * One gate per switch surface: AppNavigation (keyed by
 * back-stack entry id, section switches only) and
 * DiscoverScreen (keyed by tab, content layer only). Forward/
 * pop/splash navigations never arm the gate; their sequenced
 * NavHost fades own the motion and [run] just settles any
 * leftover rise so no layer rests offset.
 */
class SectionEnterGate {
    /** Animated progress; read in the draw phase via [progressFor]. */
    val progress: Animatable<Float, AnimationVector1D> = Animatable(1f)

    private var entryKey: String? = null
    private var entryRoute: String? = null
    private var pending = false
    private var started = false
    private var startProgress = 1f

    /**
     * Observe the current destination/tab. Call synchronously
     * in composition, above the layer that reads [progressFor],
     * on every recomposition; only a changed [key] arms the
     * gate. [isSectionSwitch] decides from the previous and
     * new route whether this change is a same-level switch
     * (the first observation, with no previous route, never
     * is). [enabled] is false for TV / reduced motion, which
     * keep the instant cut. Returns true when [key] changed.
     * Callers must draw at alpha 1 regardless of progress —
     * progress is the rise only (round 83).
     */
    fun onEntry(
        key: String?,
        route: String?,
        enabled: Boolean,
        isSectionSwitch: (previousRoute: String?, route: String?) -> Boolean
    ): Boolean {
        if (key == entryKey) return false
        val previousRoute = entryRoute
        entryKey = key
        entryRoute = route
        pending = enabled && previousRoute != null &&
            isSectionSwitch(previousRoute, route)
        started = false
        startProgress = if (pending)
            NamaMotion.sectionEnterStartProgress(progress.value)
        else 1f
        return true
    }

    /**
     * Rise progress for the layer of destination/tab [key]
     * right now. Before [run] has snapped the Animatable
     * (the swap frame) the armed start progress is reported
     * directly, so the entering section never draws a
     * resting frame and then jumps down. Other keys (the
     * leaving destination, hidden at alpha 0 by the caller
     * anyway) read the animated progress.
     */
    fun progressFor(key: String?): Float =
        if (pending && !started && key == entryKey) startProgress
        else progress.value

    /**
     * Run the armed enter (call from LaunchedEffect keyed by
     * the same key passed to [onEntry]; a new switch cancels
     * and re-arms). Unarmed: settle leftover progress quickly
     * so a forward navigation tapped mid-enter does not leave
     * the destination layer resting offset under the NavHost
     * fade.
     */
    suspend fun run() {
        if (pending) {
            val start = startProgress
            started = true
            progress.snapTo(start)
            progress.animateTo(1f, NamaMotion.sectionEnterSpec(start))
            pending = false
        } else if (progress.value < 1f) {
            progress.animateTo(1f, tween(durationMillis = 90,
                easing = LinearOutSlowInEasing))
        }
    }
}

/**
 * Round 84, item 1 — the current destination's section-enter
 * rise offset in px, as a draw-phase reader. AppNavigation's
 * destination layer provides the SAME lambda it translates
 * itself by, so a header counter-translating with
 * [sectionRiseCounter] cancels the rise exactly, frame for
 * frame, including mid-flight rapid taps/scrub hops (the gate
 * continuity rule is untouched). Outside a destination
 * (previews, dialogs) the offset is 0 and the counter is a
 * no-op; TV and reduced motion never arm the gate, so it is
 * 0 there too. The lambda identity changes only when the
 * current entry changes, so readers recompose once per switch,
 * never per animation frame — the progress itself is read
 * inside the graphicsLayer block, in the draw phase.
 */
val LocalSectionEnterRisePx = compositionLocalOf<() -> Float> { { 0f } }

/**
 * Round 84, item 1 — pin a section header pixel-stable while
 * the section content under it rises (see
 * [NamaMotion.sectionRiseOffsetPx]). Apply to the header's
 * root, outside its padding/glow/shadow, so the whole pill —
 * fill, border, discs, shadow — sits at its resting position
 * on every frame of a switch, identical in every section,
 * theme and language. Hit testing follows the layer
 * transform, so the tap target is at the resting position
 * too. Alpha is never touched: the header draws at alpha 1
 * exactly as before, and the content rise keeps round 83's
 * alpha-1 softening.
 */
@Composable
fun Modifier.sectionRiseCounter(): Modifier {
    val risePx = LocalSectionEnterRisePx.current
    return graphicsLayer { translationY = -risePx() }
}

/**
 * True when the user turned system animations off (animator duration
 * scale 0). Read once per composition tree entry; toggling the system
 * setting while the app is open takes effect on the next screen.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }
}

/**
 * Round 62: the staggered card entrance is DELETED. Cards appear
 * instantly; only their poster images crossfade. The stagger was a
 * large part of the perceived lag — every screen arrived, then its
 * cards rippled in from alpha 0.4 as if still loading.
 *
 * The function stays as an identity no-op so call sites outside
 * this round's file ownership (CompactPosterCard's entranceIndex
 * path) compile and behave correctly without being edited here;
 * the parameters are intentionally unused. New code must not call
 * it — compose the card directly.
 */
@Composable
fun Modifier.staggeredAppear(
    @Suppress("UNUSED_PARAMETER") index: Int,
    @Suppress("UNUSED_PARAMETER") enabled: Boolean = true
): Modifier = this

/**
 * Dialog entrance: rises 28dp into place on
 * [NamaMotion.dialogSpring] while fading in — no scale (the old
 * scale+fade+rise triple read as mush). Applied by GlassAlertDialog,
 * so every shared dialog arrives the same way. There is deliberately
 * no exit half: callers remove dialogs from composition instantly,
 * so an exit animation would need every call site restructured.
 * Sheets keep Material's own spring slide-up, which already matches
 * this language. Reduced motion: at rest immediately.
 */
@Composable
fun Modifier.dialogAppear(): Modifier {
    val reducedMotion = rememberReducedMotion()
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val progress by animateFloatAsState(
        targetValue = if (shown || reducedMotion) 1f else 0f,
        animationSpec = if (reducedMotion) snap()
            else NamaMotion.dialogSpring(),
        label = "dialogAppear"
    )
    return this.graphicsLayer {
        alpha = progress.coerceIn(0f, 1f)
        translationY = (1f - progress) * 28.dp.toPx()
    }
}

/**
 * Press feedback: scale to 0.97 while pressed on
 * [NamaMotion.pressSpring] — transform only; the touch target and
 * layout never move. Small icon buttons pass a deeper scale.
 */
@Composable
fun Modifier.pressScale(interactionSource: InteractionSource, pressedScale: Float = 0.97f): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = rememberReducedMotion()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) pressedScale else 1f,
        animationSpec = NamaMotion.pressSpring(),
        label = "pressScale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
