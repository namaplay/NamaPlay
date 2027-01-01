package com.namaplay.app.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.namaplay.app.components.AutoFitSingleLineText
import com.namaplay.app.components.FilterPillOrder
import com.namaplay.app.components.pinScrollPositionForReorder
import com.namaplay.app.components.settingsFocusBorder
import com.namaplay.app.ui.theme.LocalVisualStyle
import com.namaplay.app.ui.theme.NamaMotion
import com.namaplay.app.ui.theme.rememberReducedMotion
import com.namaplay.app.ui.theme.neonGlow
import com.namaplay.app.ui.theme.VisualStyle
import com.namaplay.app.ui.theme.chromeHazeEffect
import com.namaplay.app.ui.theme.chromePillColor
import com.namaplay.app.ui.theme.glassChrome
import com.namaplay.app.ui.theme.isHazeBlurAvailable
import com.namaplay.app.utils.BottomBarEffectiveLabels
import com.namaplay.app.utils.BottomBarLogic
import com.namaplay.app.utils.BottomBarShape
import com.namaplay.app.utils.BottomBarSettings
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Round 22 — Telegram-style floating pill bar, customised in round 57.
 *
 * Reference: the Telegram bar in the round-22 screenshot — a pill-shaped
 * bar (fully rounded, detached from the screen edges) floating above the
 * content, dark translucent, icon + label per tab, the active tab in the
 * accent colour (blue icon + blue label) and inactive tabs in muted
 * light grey/white. Jason's glass reference adds a darker matte disc
 * behind the selected tab; round 57 draws that disc (flat black-alpha,
 * no highlight, no shadow) in every style.
 *
 * The bar no longer occupies a Scaffold `bottomBar` slot: MainActivity
 * overlays it on the content (aligned to the bottom of the screen), so
 * lists scroll underneath it. Content clearance is
 * [bottomBarClearance] — but it lives INSIDE the scrolling content
 * (each bar screen adds it to its own list's bottom content padding,
 * gated on [LocalBottomBarVisible]), never as a viewport clip. Round 23
 * root cause of the "footer band" Jason reported: round 22 put the
 * clearance on the content viewport in MainActivity, so content ended
 * exactly at the pill's top edge and the bottom 70dp+ of every screen
 * was a permanent empty dark strip with the pill sitting in it. Now the
 * viewport runs to the screen edge and the pill floats directly over
 * scrolling content, while the last item still scrolls fully clear of
 * the pill.
 *
 * Round 57 (items 1–4, 8) — Settings → Advanced customisation, all
 * persisted in [BottomBarSettings] and backed up:
 *  - label mode Auto / Selected / Labeled / Unlabeled (Auto = all
 *    labels on a wide bar, selected-only on a narrow phone bar);
 *  - shape presets + height 48–88dp (round 58), with
 *    [bottomBarClearance] following the chosen height live;
 *  - tab order by long-press drag (RTL-aware, same centre-entry swap
 *    math as the Explore tabs / filter pills);
 *  - iOS-style scrubbing: a quick horizontal drag across the bar
 *    switches sections, selection following the finger;
 *  - the Home tap is never a dead tap any more (see [selectTab]).
 * Defaults reproduce the pre-round-57 bar exactly.
 *
 * Gesture design (items 3 + 4 share ONE pointer owner, the tab row):
 *  - tap: navigate to the pressed tab on touch DOWN (round 66,
 *    item 1 — release-only navigation was the perceived delay);
 *    holding still still becomes a reorder drag and a quick
 *    horizontal drag still scrubs, exactly as below;
 *  - quick horizontal drag (past touch slop before the deadline):
 *    scrub — navigate whenever the finger enters another tab;
 *  - hold still ~380ms: reorder drag picks the tab up (haptic),
 *    neighbours glide aside, release persists, cancel reverts;
 *  - vertical-dominant drag: no further (scrub) navigation; the
 *    touch-down switch to the pressed tab has already happened.
 * The per-tab `selectable` remains for semantics, focus and keyboard /
 * D-pad activation; touch is consumed by the row gesture, so a tap can
 * never fire twice.
 *
 * Round 130 — tap reliability (Bookmarks sometimes needed many
 * taps): a vertical-drift tap and a slow tap released unmoved
 * after reorder pickup now still select the pressed tab on
 * release inside the bar (bottomBarReleaseSelectsDownTab), a
 * fresh touch-down abandons a gesture whose pointer up/cancel
 * was lost instead of being swallowed, and a throwing
 * navigation can no longer kill this gesture owner.
 *
 * Round 81, item 10 — optional liquid-glass lens (Settings → Advanced
 * bottom-bar card, default OFF; lens OFF = the behaviour above,
 * unchanged). Lens ON reuses the same single pointer owner:
 *  - touch down: the lens grows in on the finger; NO navigation yet;
 *  - horizontal drag: the lens follows the finger continuously, the
 *    tab under it magnifies/highlights — this replaces scrub's
 *    select-on-entry (same motion, deferred selection);
 *  - release inside the bar's vertical tolerance: select the tab
 *    under the finger, lens settles onto it and shrinks away;
 *  - release far outside / vertical-dominant drag / cancel: no
 *    selection, lens shrinks away;
 *  - hold still ~380ms before moving: reorder pickup exactly as
 *    before (lens shrinks away at pickup); release persists the
 *    order and does not navigate.
 *
 * Round 82, item 4 — the lens felt laggy. Code-path profile:
 * every pointer move wrote a lensTargetXPx snapshot state,
 * which recomposed the whole bar and relaunched a
 * LaunchedEffect that cancelled and restarted the lens spring;
 * each tab item read the animated lens x in composition, so
 * every animation frame recomposed all four tabs; and the
 * critically-damped k=1600 spring itself trails a moving
 * finger by design (~50px at 1000px/s). Now the gesture drives
 * the Animatable directly — finger-locked snapTo while
 * dragging, no state write per move (candidate/pressed still
 * write only on a real tab change), a spring settle onto the
 * tab centre on release — and tab magnification is computed
 * inside the graphicsLayer lambda (draw phase), so a drag
 * frame invalidates drawing only, never composition. */

/** Default pill height (user-adjustable 48–150dp, round 76 item 2). */
val FloatingNavBarContentHeight: Dp = BottomBarLogic.DEFAULT_HEIGHT_DP.dp

/** Horizontal detachment from the screen edges (the pill floats). */
val FloatingNavBarHorizontalMargin: Dp = 16.dp

/** Gap between the pill and the system gesture/navigation bar. */
val FloatingNavBarBottomMargin: Dp = 12.dp

/** Extra bottom padding content needs so its last item clears the pill
 * at the DEFAULT height: pill height + bottom margin. Round 57:
 * [bottomBarClearance] computes this from the user's chosen height;
 * this constant remains the default-height value. The system
 * navigation-bar inset is NOT part of it — [bottomBarClearance] adds
 * it (round 54: the Scaffold no longer reserves it, see MainActivity),
 * and the pill itself applies `navigationBarsPadding()`, so both sides
 * count the inset exactly once. */
val FloatingNavBarClearance: Dp = FloatingNavBarContentHeight + FloatingNavBarBottomMargin

/** Whether the floating pill bar is currently overlaid on this screen.
 *
 * Provided by MainActivity (mobile branch only, true exactly when the
 * bar is shown). Bar screens read it through [bottomBarClearance] to
 * put the clearance inside their scrolling content; every other screen
 * (details, lists, settings pages, splash, all of TV) reads the
 * default `false` and adds nothing. This is what makes the clearance
 * follow the bar instead of the route: the Movies / Series / Live TV
 * screens are hosted both inside Discover (bar shown) and on their own
 * routes (bar hidden), and the same code is correct in both. */
val LocalBottomBarVisible = compositionLocalOf { false }

/**
 * Bottom scroll clearance for a screen whose viewport now runs behind
 * the system navigation bar (round 54, item 1 — MainActivity's Scaffold
 * no longer reserves the navigation-bar inset in `innerPadding`, so
 * content/posters draw behind the colourless bar exactly like the
 * home-screen wallpaper). The clearance is therefore ALWAYS the
 * navigation-bar inset itself (so the last item can scroll fully
 * clear of the system buttons on screens without the pill: details,
 * search, settings sub-pages, …), plus the pill height + bottom
 * margin while the pill bar is overlaid. Round 57: the pill height is
 * the user's chosen height ([BottomBarSettings.heightDp], live state),
 * so growing the bar in Settings immediately grows every screen's
 * clearance and content is never obscured. Add it to the bottom of
 * the list's content padding (or as a trailing spacer / bottom
 * padding inside a scrolling Column) — this padding is scrollable
 * space, not a viewport clip, so content still flows underneath the
 * pill and the system bar (see the file header: the round-22 viewport
 * clip is what created the footer band). When the hide-system-bars
 * setting hides the bar, the inset is 0 and the clearance shrinks to
 * match. */
@Composable
fun bottomBarClearance(): Dp {
    val density = LocalDensity.current
    val navigationBarInset = with(density) {
        WindowInsets.navigationBars.getBottom(density).toDp()
    }
    val context = LocalContext.current
    remember(context) { BottomBarSettings.ensureLoaded(context) }
    val barHeight = BottomBarSettings.heightDp.value.dp
    return navigationBarInset +
        if (LocalBottomBarVisible.current) barHeight + FloatingNavBarBottomMargin else 0.dp
}

/** Hold-still time that turns a press into a reorder drag (item 3).
 *  Longer than a tap, shorter than the system long-press feel, and
 *  scrubbing (item 4) wins whenever the finger moves first. */
private const val REORDER_LONG_PRESS_MS = 380L

/**
 * Round 60, item 2 — scrub target with boundary hysteresis.
 *
 * Plain [BottomBarLogic.scrubIndex] switches the moment the finger
 * crosses a tab boundary, so dragging on/near the selected tab (the
 * home icon in Jason's recording) with any wobble across the edge
 * navigated away and straight back, each hop a full NavHost
 * transition — the content flashed blank. Here a neighbouring tab
 * only becomes the target once the finger is [hysteresisFraction]
 * of a tab width INTO it; wobble within that band of the boundary
 * keeps the current tab. A jump of more than one tab (fast flick
 * across the bar) switches immediately, and the release position is
 * handled by the caller without hysteresis, so a deliberate drag
 * still lands exactly where the finger lifts. Pure math, unit
 * tested (ScrubHysteresisTest).
 */
internal fun scrubTargetIndex(
    xPx: Float,
    widthPx: Float,
    count: Int,
    isRtl: Boolean,
    currentIndex: Int,
    hysteresisFraction: Float = 0.28f
): Int {
    if (count <= 0 || widthPx <= 0f) return 0
    val current = currentIndex.coerceIn(0, count - 1)
    val candidate = BottomBarLogic.scrubIndex(xPx, widthPx, count, isRtl)
    if (candidate == current) return current
    if (kotlin.math.abs(candidate - current) > 1) return candidate
    val slotWidth = widthPx / count
    // Physical slots run left→right; logical indices mirror in RTL.
    val candidateSlot = if (isRtl) count - 1 - candidate else candidate
    val currentSlot = if (isRtl) count - 1 - current else current
    val slotStart = candidateSlot * slotWidth
    // How far into the candidate slot the finger has travelled,
    // measured from the edge it entered through.
    val depth = if (candidateSlot > currentSlot) xPx - slotStart
        else slotStart + slotWidth - xPx
    return if (depth >= slotWidth * hysteresisFraction) candidate else current
}

/**
 * Round 130 — does releasing the finger select the tab it
 * pressed, for the gesture modes that are not scrub (1) or
 * lens-drag (4), which select by release position instead?
 *
 * Jason: Bookmarks (and by class every section) sometimes
 * needs many taps / does not open. With the liquid lens on,
 * selection is deferred to release, and two ordinary tap
 * shapes silently ate it: a tap whose finger drifted
 * vertical-dominant past touch slop (mode 3, "cancelled")
 * never selected even when it lifted inside the same tab,
 * and a slightly slow tap held past the 380ms reorder
 * deadline (mode 2) picked the tab up and, released without
 * moving, persisted the unchanged order instead of opening
 * the section. A release inside the bar's vertical tolerance
 * is a tap on the pressed tab in both shapes; a reorder that
 * actually moved (order changed or dragged past slop) keeps
 * its release-to-persist meaning and never navigates. Pure.
 */
internal fun bottomBarReleaseSelectsDownTab(
    mode: Int,
    insideBar: Boolean,
    reorderMoved: Boolean
): Boolean = insideBar && when (mode) {
    0, 3 -> true
    2 -> !reorderMoved
    else -> false
}

/**
 * Round 103 — bottom-bar label style: the theme's label style
 * (which carries the user's app font family, per-weight chain
 * included — see appTypography) at the bar's exact historical
 * 11sp/13sp metrics. Deriving from [base] instead of building a
 * bare TextStyle is the whole point: a bare style has no
 * fontFamily, so the labels rendered in the system font and
 * ignored the app font setting. letterSpacing is pinned to 0:
 * labelSmall's 0.5sp tracking would disconnect Persian letters
 * and widen every label. Weight is applied by the caller
 * (SemiBold selected / Normal otherwise, as before).
 */
internal fun bottomBarLabelStyle(base: TextStyle): TextStyle =
    base.copy(fontSize = 11.sp, lineHeight = 13.sp, letterSpacing = 0.sp)

/**
 * Round 58, item 4 — bar outline for [preset] at [heightDp].
 * PILL/ROUNDED/SQUARER keep their uniform corner radius; SQUARE is
 * sharp; CUT chamfers all four corners (octagon-ish); LEAF rounds
 * two opposite corners fully and barely rounds the other two;
 * HEXAGON points both ends; SLANTED is a parallelogram. Every
 * outline is the one shape handed to the Surface, glassChrome
 * border and chromeHazeEffect clip, so matte fill + real blur
 * follow the silhouette exactly. Chamfer/point/slant depth scales
 * with height but is capped so a tall bar does not eat the end
 * tabs' touch area.
 */
private fun bottomBarOutline(
    preset: BottomBarShape,
    heightDp: Int,
    isRtl: Boolean
): Shape {
    val half = BottomBarLogic.clampHeightDp(heightDp) / 2f
    return when (preset) {
        BottomBarShape.PILL,
        BottomBarShape.ROUNDED,
        BottomBarShape.SQUARER -> RoundedCornerShape(
            BottomBarLogic.cornerRadiusDp(preset, heightDp).dp
        )
        BottomBarShape.SQUARE -> RectangleShape
        BottomBarShape.LEAF -> RoundedCornerShape(
            topStart = half.dp, topEnd = 6.dp,
            bottomEnd = half.dp, bottomStart = 6.dp
        )
        BottomBarShape.CUT -> GenericShape { size: Size, _ ->
            val c = minOf(size.height * 0.38f, size.width * 0.12f)
            moveTo(c, 0f); lineTo(size.width - c, 0f)
            lineTo(size.width, c); lineTo(size.width, size.height - c)
            lineTo(size.width - c, size.height); lineTo(c, size.height)
            lineTo(0f, size.height - c); lineTo(0f, c); close()
        }
        BottomBarShape.HEXAGON -> GenericShape { size: Size, _ ->
            val c = minOf(size.height * 0.42f, size.width * 0.14f)
            moveTo(c, 0f); lineTo(size.width - c, 0f)
            lineTo(size.width, size.height / 2f)
            lineTo(size.width - c, size.height); lineTo(c, size.height)
            lineTo(0f, size.height / 2f); close()
        }
        BottomBarShape.SLANTED -> GenericShape { size: Size, _ ->
            // Slant leans with reading direction (mirrored in RTL).
            val c = minOf(size.height * 0.34f, size.width * 0.10f)
            if (isRtl) {
                moveTo(0f, 0f); lineTo(size.width - c, 0f)
                lineTo(size.width, size.height); lineTo(c, size.height)
            } else {
                moveTo(c, 0f); lineTo(size.width, 0f)
                lineTo(size.width - c, size.height); lineTo(0f, size.height)
            }
            close()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BottomNavigationBar(
    navController: NavController,
    modifier: Modifier = Modifier,
    // Round 43 (E) — the shared HazeState from MainActivity (null = no real blur:
    // DEFAULT style, blur-incapable device, or a screen without the bar). When
    // non-null the pill gets a real backdrop blur (chromeHazeEffect) and its own
    // fill goes Transparent, because Haze draws the fill itself (backgroundColor +
    // tint, blurred together with the content scrolling underneath).
    hazeState: HazeState? = null
) {
    val context = LocalContext.current
    remember(context) { BottomBarSettings.ensureLoaded(context) }
    val entry by navController.currentBackStackEntryAsState()
    // Round 62, item 4: seed the route synchronously. This bar is
    // disposed while hidden (hide-on-scroll AnimatedVisibility), and
    // currentBackStackEntryAsState starts null on the fresh
    // composition — sectionForRoute(null) is Home, so on reveal the
    // selected disc sat on Home for a frame then glided to the real
    // section (Jason: disc jumps from Home to Explore). The
    // synchronous currentBackStackEntry gives the true route on
    // frame one; the flow takes over from there.
    val seededRoute = remember {
        navController.currentBackStackEntry?.destination?.route
    }
    val currentRoute = entry?.destination?.route ?: seededRoute
    // Round 66, item 6: the entry underneath the current one is
    // Search's origin — Search opened from Home keeps Home
    // selected, from Discover keeps Discover (see
    // AppScreens.sectionForRoute). Read alongside [entry] so it
    // refreshes on the same recomposition that moves the route;
    // seeded like [seededRoute] for the bar's first frame after
    // a hide-on-scroll reveal.
    val seededOriginRoute = remember {
        navController.previousBackStackEntry?.destination?.route
    }
    val originRoute = if (entry != null)
        navController.previousBackStackEntry?.destination?.route
    else seededOriginRoute
    val colors = MaterialTheme.colorScheme
    val style = LocalVisualStyle.current
    val haptic = LocalHapticFeedback.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    // Round 57 customisation (live state; defaults = pre-57 bar).
    val labelMode = BottomBarSettings.labelMode.value
    val barShapePreset = BottomBarSettings.shape.value
    val barHeightDp = BottomBarSettings.heightDp.value
    val barHeight = barHeightDp.dp
    val storedOrder = BottomBarSettings.order.value
    val widthPercent = BottomBarSettings.widthPercent.value

    val screensByRoute = remember { AppScreens.screens.associateBy { it.route } }
    // While a reorder drag is in flight the row renders dragOrder
    // (release persists it, cancel falls back to the stored order) —
    // the Explore-tab pattern.
    var draggingRoute by remember { mutableStateOf<String?>(null) }
    var dragOrder by remember { mutableStateOf(storedOrder) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    // Round 80, item 7: explicit state only so an edge swap can
    // pin the scroll position (DragReorderAnchor); the bar row
    // still never scrolls.
    val tabRowState = rememberLazyListState()
    val currentTabRowState by rememberUpdatedState(tabRowState)
    // Tab under the finger during a press/scrub, for the pressed disc.
    var pressedRoute by remember { mutableStateOf<String?>(null) }
    val visibleOrder = if (draggingRoute != null) dragOrder else storedOrder
    val tabs = visibleOrder.mapNotNull { screensByRoute[it] }

    // Round 57, item 8 — «بیشتر اوقات دکمه خانه کلیک میشه ولی کار
    // نمیکنه» (the Home button is tapped but often does nothing).
    // Root causes found in the pre-57 code:
    //  1. Dead tap on the selected tab: the click handler was
    //     `if (!selected) navigate(...)` with `indication = null`, so
    //     tapping Home while on Home (the most-tapped state) gave no
    //     navigation AND no visual feedback at all.
    //  2. Selection was exact-route only, while the bar is also shown
    //     on Home-section routes (genre results) and Discover-section
    //     routes (movies/series/search/live TV — MainActivity falls
    //     back to Home for them): no tab looked selected there, and
    //     tapping Home ran navigate(home, restoreState = true), which
    //     can resurrect a previously saved back stack instead of
    //     landing on Home (a saved stack keyed "home" exists as soon
    //     as a duplicate Home entry — e.g. from the header logo's
    //     launchSingleTop-only navigate — has been popped with
    //     saveState by a later tab tap).
    //  3. The touch target was shrunk by vertical padding (50dp of
    //     the 58dp pill) with no pressed state.
    // Fix: selection follows the section (like the TV sidebar), every
    // tap/scrub navigates through here, the startup section (first
    // in the user's order, Home by default) never restores a saved
    // stack (it is the anchor — popping to it IS landing on it),
    // the target is the full bar height, and the pressed/selected
    // disc shows the tap registered. Sibling tabs share the path.
    fun selectTab(route: String) {
        // Round 111: always land on the tapped section root.
        // From a bar-visible sub-route (Search / full lists /
        // genre / Followed series) the old save/restore
        // navigate resurrected that sub-page on a later tap of
        // its section, so Explore etc. read as dead clicks.
        // AppScreens.navigateToSection keeps tab-to-tab
        // save/restore (and this synchronous already-there
        // guard) exactly, and pops only the sub-route first.
        // Gesture, scrub, reorder and lens paths are untouched:
        // they all funnel through here as before.
        // Round 130: a navigation that throws (stale graph /
        // saved-stack state) must never kill the bar's single
        // pointerInput coroutine — the per-tab selectable is
        // consumed by that gesture, so a dead loop means every
        // tab stops responding until the bar recomposes. The
        // tap is dropped, the next tap retries from live state.
        try {
            AppScreens.navigateToSection(navController, route)
        } catch (_: IllegalStateException) {
            // See above: keep the gesture owner alive.
        } catch (_: IllegalArgumentException) {
            // See above: keep the gesture owner alive.
        }
    }
    // The gesture below runs in one pointerInput(Unit); it reads the
    // latest values through these so a route/order change mid-scrub
    // never restarts (and cancels) the gesture.
    val currentSelectTab by rememberUpdatedState(::selectTab)
    val currentVisibleOrder by rememberUpdatedState(visibleOrder)
    val currentStoredOrder by rememberUpdatedState(storedOrder)
    val currentIsRtl by rememberUpdatedState(isRtl)

    val barShape = bottomBarOutline(barShapePreset, barHeightDp, isRtl)
    // Selected/pressed disc: unchanged matte pill disc (concentric
    // for the round-57 shapes; see BottomBarLogic.discCornerRadiusDp).
    val discShape = RoundedCornerShape(
        BottomBarLogic.discCornerRadiusDp(barShapePreset, barHeightDp).dp
    )
    // Real blur is on exactly when a state was handed in, the style is glass,
    // and this device can blur (SDK >= 32, non-low-RAM, non-TV — the same gate
    // MainActivity used; re-checked here so a Transparent fill can never
    // outlive the effect that is supposed to paint it).
    val hazeActive = hazeState != null && style != VisualStyle.DEFAULT &&
        isHazeBlurAvailable(context)
    // Matte darker disc behind the selected tab (Jason's glass
    // reference): flat black-alpha, stronger on a dark bar, gentler
    // on a light one. No gradient, no sheen, no shadow.
    val darkBar = colors.surface.luminance() < 0.5f
    // Round 59, item 6: in Neon the selected/pressed disc is a faint
    // primary wash instead of the matte black disc, so the selected
    // tab glows with the theme colour (with the pill's gradient rim
    // and coloured shadow). Alpha stays low (0.18 dark / 0.14 light)
    // so the primary icon+label keep their contrast on it. Glass and
    // DEFAULT keep Jason's matte darker disc exactly.
    val neon = style == VisualStyle.NEON_GLASS
    val liquidGlass = style != VisualStyle.DEFAULT
    // Liquid-glass indicator (KernelSU / iOS style): a translucent
    // white/black lens pill (0.10 at rest) with a specular edge,
    // instead of the matte darker disc; DEFAULT keeps the disc.
    val selectedDisc = when {
        neon -> colors.primary.copy(alpha = if (darkBar) 0.18f else 0.14f)
        liquidGlass && darkBar -> Color.White.copy(alpha = 0.10f)
        liquidGlass -> Color.Black.copy(alpha = 0.10f)
        else -> Color.Black.copy(alpha = if (darkBar) 0.22f else 0.07f)
    }
    val pressedDisc = when {
        neon -> colors.primary.copy(alpha = if (darkBar) 0.26f else 0.20f)
        liquidGlass && darkBar -> Color.White.copy(alpha = 0.16f)
        liquidGlass -> Color.Black.copy(alpha = 0.14f)
        else -> Color.Black.copy(alpha = if (darkBar) 0.30f else 0.12f)
    }
    // Specular edge: bright at the top rim, fading down — the
    // liquid-glass light catch on the bar and its lens indicator.
    val specularBrush = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (darkBar) 0.35f else 0.55f),
            Color.White.copy(alpha = 0.08f),
            Color.Black.copy(alpha = if (darkBar) 0.18f else 0.06f)
        )
    )

    // Round 81, item 10 — liquid-glass lens state. lensActive = a
    // finger is down and the lens is following it; lensVisible also
    // covers the settle/shrink exit after release, pickup or cancel.
    // The overlay is composed (alpha 0) even while hidden so the
    // grow-in animation has a starting value to animate from.
    val lensEnabled = BottomBarSettings.liquidGlassLens.value
    val currentLensEnabled by rememberUpdatedState(lensEnabled)
    var lensVisible by remember { mutableStateOf(false) }
    var lensActive by remember { mutableStateOf(false) }
    var lensCandidateRoute by remember { mutableStateOf<String?>(null) }
    // Round 82, item 4: lens x is driven by the gesture coroutine
    // directly (snapTo = finger-locked while dragging, spring
    // settle on release), never through snapshot state — a state
    // write per pointer move recomposed the whole bar and
    // relaunched the spring every move, which was the lag.
    // Readers (lens overlay, tab magnification) read the
    // Animatable inside graphicsLayer lambdas, draw phase only.
    val lensXAnim = remember { Animatable(0f) }
    val lensScope = rememberCoroutineScope()
    val lensReducedMotion = rememberReducedMotion()
    val currentLensReducedMotion by rememberUpdatedState(lensReducedMotion)
    // Exit: after release/pickup/cancel the lens settles and shrinks
    // (scale/alpha below), then leaves composition state. A new
    // touch-down flips lensActive and cancels this.
    LaunchedEffect(lensVisible, lensActive) {
        if (lensVisible && !lensActive) {
            delay(240)
            lensVisible = false
            lensCandidateRoute = null
        }
    }
    val lensScale by animateFloatAsState(
        if (lensActive) 1.18f else 0.72f,
        animationSpec = if (lensReducedMotion) NamaMotion.state(duration = 0)
            else NamaMotion.discSpring(),
        label = "nav-lens-scale"
    )
    val lensAlpha by animateFloatAsState(
        if (lensActive) 1f else 0f,
        animationSpec = NamaMotion.state(),
        label = "nav-lens-alpha"
    )
    // The gliding disc yields while the lens is the indicator (no
    // double highlight travelling under the lens).
    val discAlpha by animateFloatAsState(
        if (lensActive) 0f else 1f,
        animationSpec = NamaMotion.state(),
        label = "nav-disc-alpha"
    )
    // Matte lens fill per style: translucent white glass on Glass
    // and DEFAULT (a touch stronger + outlined on DEFAULT, whose bar
    // is opaque — the lens still reads as a glass disc and the
    // magnified tab underneath stays visible through it), primary
    // wash on Neon. Flat fill + faint border only — no sheen, no
    // gradient. The fill must stay translucent in every style: the
    // lens is drawn over the tab it magnifies.
    val lensFill = when {
        neon -> colors.primary.copy(alpha = if (darkBar) 0.22f else 0.16f)
        style == VisualStyle.DEFAULT ->
            Color.White.copy(alpha = if (darkBar) 0.18f else 0.45f)
        darkBar -> Color.White.copy(alpha = 0.16f)
        else -> Color.White.copy(alpha = 0.38f)
    }
    val lensBorder = when {
        neon -> colors.primary.copy(alpha = 0.45f)
        style == VisualStyle.DEFAULT ->
            colors.outlineVariant.copy(alpha = 0.55f)
        darkBar -> Color.White.copy(alpha = 0.28f)
        else -> Color.Black.copy(alpha = 0.10f)
    }

    // Round 58, item 3: width is a percent of the space inside the
    // 16dp edge margins, centred; 100% is the pre-round-58 pill
    // exactly. The inner row/scrub/reorder math reads the real
    // (possibly narrower) width, so every gesture keeps working.
    Box(
        modifier = modifier.fillMaxWidth()
            // Respect the system gesture/navigation bar, then float 12dp
            // above it and 16dp in from each screen edge.
            .navigationBarsPadding()
            .padding(horizontal = FloatingNavBarHorizontalMargin)
            .padding(bottom = FloatingNavBarBottomMargin),
        contentAlignment = Alignment.Center
    ) {
    Surface(
        modifier = Modifier.fillMaxWidth(widthPercent / 100f)
            // Round 59, item 6: Neon coloured glow around the floating
            // pill. Outermost, before the Haze clip below, so the
            // shadow is never clipped by it. No-op in other styles.
            .neonGlow(barShape)
            // Round 43 (E) — real backdrop blur, clipped to the bar
            // shape, BEFORE the border, so the faint 1dp border still
            // draws on top of the blur. No-op when hazeActive is false.
            .chromeHazeEffect(
                if (hazeActive) hazeState else null, barShape,
                liquid = liquidGlass
            )
            .glassChrome(barShape)
            .then(
                if (liquidGlass) Modifier.border(1.dp, specularBrush, barShape)
                else Modifier
            ),
        shape = barShape,
        // Round 43 (E) — with real blur active the fill is Transparent: Haze
        // draws the pill fill itself (chromeHazeStyle: backgroundColor + tint,
        // blurred together with the scrolling content underneath), and the
        // Surface's own translucent fill would sit over the blur and hide it.
        // Without blur the fill is chromePillColor() exactly as before
        // (round 24: glass surface with the shared alpha floor, so the
        // pill reads as a frosted slab over bright posters while the
        // backdrop still shows through; DEFAULT is the opaque surface).
        color = if (hazeActive) Color.Transparent else chromePillColor(),
        // DEFAULT keeps a tonal elevation + shadow so the opaque pill
        // separates from the content scrolling under it. Glass gets
        // its edge from glassBorder's plain faint border (round 11:
        // no highlight, no shadow) — elevation is forced to 0 there.
        tonalElevation = if (style == VisualStyle.DEFAULT) 3.dp else 0.dp,
        shadowElevation = if (style == VisualStyle.DEFAULT) 6.dp else 0.dp
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Inner row geometry: 6dp side padding, 2dp between tabs,
            // five equal tabs (round 100: Downloads before Settings).
            // Computed (not weight) so the scrub /
            // reorder math and the LazyRow agree on exact widths:
            // tabWidthDp takes the (count - 1) gaps off first, so
            // the row fills the inner width exactly at any count.
            val innerWidth = maxWidth - 12.dp
            val tabWidth = BottomBarLogic.tabWidthDp(
                innerWidth.value, tabs.size
            ).dp
            val density = LocalDensity.current
            val tabWidthPx = with(density) { tabWidth.toPx() }
            val spacingPx = with(density) { 2.dp.toPx() }
            // Inner-row width in px — the pointer/lens coordinate space.
            val innerWidthPx = with(density) { innerWidth.toPx() }
            val currentTabWidthPx by rememberUpdatedState(tabWidthPx)
            val currentSpacingPx by rememberUpdatedState(spacingPx)
            val effectiveLabels = BottomBarLogic.resolveLabels(
                labelMode, innerWidth.value, tabs.size
            )
            val iconSize = BottomBarLogic.iconSizeDp(barHeightDp).dp
            // Section selection (item 8): genre results highlight
            // Home, the full lists highlight Discover, exactly like
            // the TV sidebar — never "nothing selected" under the bar.
            val selectedSection =
                AppScreens.sectionForRoute(currentRoute, originRoute)

            Box(
                Modifier.fillMaxWidth().height(barHeight)
                    .padding(horizontal = 6.dp)
                    .pointerInput(Unit) {
                        // ONE gesture owner for tap + scrub + reorder
                        // (see the file header). Coordinates are
                        // relative to this inner box, matching the
                        // LazyRow below.
                        awaitPointerEventScope {
                            val slop = viewConfiguration.touchSlop
                            // Round 130: a fresh touch-down that
                            // arrives while the previous gesture
                            // is still waiting for its pointer
                            // (its up/cancel was lost — system
                            // gesture takeover, window focus
                            // change, a second finger) abandons
                            // that gesture and is processed here
                            // instead of being swallowed by the
                            // inner loop forever, which left
                            // every tab dead until the bar
                            // happened to recompose.
                            var pendingDown: PointerInputChange? = null
                            while (true) {
                                val down = pendingDown ?: awaitPointerEvent(
                                    PointerEventPass.Initial
                                ).changes.firstOrNull { it.changedToDown() }
                                    ?: continue
                                pendingDown = null
                                val orderAtDown = currentVisibleOrder
                                if (orderAtDown.isEmpty()) continue
                                val downIndex = BottomBarLogic.scrubIndex(
                                    down.position.x, size.width.toFloat(),
                                    orderAtDown.size, currentIsRtl
                                )
                                val downRoute = orderAtDown[downIndex]
                                pressedRoute = downRoute
                                down.consume()
                                // Round 81, item 10: with the lens
                                // on, touch-down only grows the lens
                                // in on the finger — selection waits
                                // for release (lensEnd below).
                                val lensOn = currentLensEnabled
                                if (lensOn) {
                                    lensVisible = true
                                    lensActive = true
                                    lensCandidateRoute = downRoute
                                    // Grow in on the finger: snap
                                    // (also cancels any settle
                                    // still running from the last
                                    // release), never glide in
                                    // from the previous tab.
                                    lensScope.launch(
                                        start = CoroutineStart.UNDISPATCHED
                                    ) {
                                        lensXAnim.snapTo(
                                            BottomBarLogic.lensCenterClamped(
                                                down.position.x,
                                                size.width.toFloat(),
                                                orderAtDown.size
                                            )
                                        )
                                    }
                                }
                                // Round 66, item 1: switch on
                                // touch DOWN, not on release.
                                // Before, the disc glided to the
                                // pressed tab immediately but the
                                // section only changed when the
                                // finger lifted — the whole tap
                                // duration (plus the destination's
                                // first composition) read as the
                                // slight delay Jason reported.
                                // selectTab's synchronous guard
                                // makes a down on the current
                                // section a no-op, scrubbing still
                                // switches as the finger enters
                                // each tab, and holding still still
                                // picks the tab up for reorder
                                // (the section has simply already
                                // switched to it). What is given
                                // up: sliding off / vertical-drag
                                // cancelling a switch that has not
                                // happened yet — the switch is
                                // instant now, like the disc.
                                // (Lens on: deferred to release.)
                                if (!lensOn) currentSelectTab(downRoute)

                                // 0 undecided, 1 scrub, 2 reorder,
                                // 3 cancelled, 4 lens drag (round 81)
                                var mode = 0
                                var scrubRoute = downRoute
                                var lensRoute = downRoute
                                // Lens follows the finger; the
                                // candidate highlight uses the round-60
                                // hysteresis so wobbling on a boundary
                                // does not flicker it, and each real
                                // candidate change ticks. No navigation
                                // here — that is release-only.
                                fun lensFollow(xPx: Float) {
                                    // Finger-locked: no state
                                    // write, no spring restart —
                                    // the draw phase follows the
                                    // Animatable (round 82).
                                    lensScope.launch(
                                        start = CoroutineStart.UNDISPATCHED
                                    ) {
                                        lensXAnim.snapTo(
                                            BottomBarLogic.lensCenterClamped(
                                                xPx, size.width.toFloat(),
                                                orderAtDown.size
                                            )
                                        )
                                    }
                                    val index = scrubTargetIndex(
                                        xPx, size.width.toFloat(),
                                        orderAtDown.size, currentIsRtl,
                                        currentIndex = orderAtDown
                                            .indexOf(lensRoute)
                                            .coerceAtLeast(0)
                                    )
                                    val route = orderAtDown[index]
                                    if (route != lensRoute) {
                                        lensRoute = route
                                        lensCandidateRoute = route
                                        pressedRoute = route
                                        haptic.performHapticFeedback(
                                            HapticFeedbackType.TextHandleMove
                                        )
                                    }
                                }
                                // Lens release/cancel: select the tab
                                // under the finger (plain index, no
                                // hysteresis — release is final intent)
                                // and settle the lens onto its centre,
                                // or shrink away with no selection.
                                fun lensEnd(select: Boolean, xPx: Float) {
                                    if (!lensOn) return
                                    lensActive = false
                                    if (select) {
                                        val index =
                                            BottomBarLogic.lensReleaseIndex(
                                                xPx, size.width.toFloat(),
                                                orderAtDown.size, currentIsRtl
                                            )
                                        val route = orderAtDown[index]
                                        lensCandidateRoute = route
                                        // Settle onto the tab centre
                                        // while shrinking away. Launched,
                                        // not awaited: the gesture loop
                                        // must be free for the next
                                        // touch-down, whose snapTo
                                        // cancels this settle.
                                        val settleXPx =
                                            BottomBarLogic.lensTabCenterPx(
                                                index, size.width.toFloat(),
                                                orderAtDown.size, currentIsRtl
                                            )
                                        lensScope.launch {
                                            if (currentLensReducedMotion) {
                                                lensXAnim.snapTo(settleXPx)
                                            } else {
                                                lensXAnim.animateTo(
                                                    settleXPx,
                                                    spring(
                                                        dampingRatio = 1f,
                                                        stiffness = 1200f
                                                    )
                                                )
                                            }
                                        }
                                        currentSelectTab(route)
                                    } else {
                                        lensCandidateRoute = null
                                    }
                                }
                                var lastX = down.position.x
                                val downTime = System.currentTimeMillis()
                                var released = false
                                // Round 130: did a reorder pickup
                                // actually move? A pickup released
                                // unmoved is a slow tap, not a
                                // reorder (see
                                // bottomBarReleaseSelectsDownTab).
                                var reorderMoved = false

                                while (!released) {
                                    // While undecided, wake at the
                                    // long-press deadline even if the
                                    // finger never moves.
                                    val event = if (mode == 0) {
                                        val remaining = REORDER_LONG_PRESS_MS -
                                            (System.currentTimeMillis() - downTime)
                                        if (remaining <= 0) null else withTimeoutOrNull(remaining) {
                                            awaitPointerEvent(PointerEventPass.Initial)
                                        }
                                    } else {
                                        awaitPointerEvent(PointerEventPass.Initial)
                                    }
                                    if (event == null) {
                                        // Held still: pick the tab up
                                        // for reorder (item 3).
                                        mode = 2
                                        // Round 81: reorder pickup
                                        // ends the lens (it shrinks
                                        // away; no navigation).
                                        if (lensOn) {
                                            lensActive = false
                                            lensCandidateRoute = null
                                        }
                                        dragOrder = currentStoredOrder
                                        dragOffsetX = 0f
                                        draggingRoute = downRoute
                                        haptic.performHapticFeedback(
                                            HapticFeedbackType.LongPress
                                        )
                                        continue
                                    }
                                    val change = event.changes
                                        .firstOrNull { it.id == down.id }
                                    if (change == null) {
                                        // Round 130: our pointer is
                                        // gone from the event. If a
                                        // NEW finger went down, the
                                        // old gesture's up/cancel
                                        // was lost — abandon it
                                        // (revert any reorder/lens
                                        // state) and hand the new
                                        // down to the outer loop
                                        // instead of swallowing
                                        // every later tap.
                                        val newDown = event.changes
                                            .firstOrNull {
                                                it.changedToDown()
                                            }
                                        if (newDown != null) {
                                            if (mode == 2) {
                                                draggingRoute = null
                                                dragOffsetX = 0f
                                                currentTabRowState
                                                    .pinScrollPositionForReorder()
                                            }
                                            if (lensOn) {
                                                lensActive = false
                                                lensCandidateRoute = null
                                            }
                                            pendingDown = newDown
                                            released = true
                                        }
                                        continue
                                    }
                                    when {
                                        change.changedToUp() -> {
                                            change.consume()
                                            released = true
                                            when (mode) {
                                                // Tap shapes (round
                                                // 130): plain tap (0),
                                                // vertical-drift tap
                                                // (3) and slow tap
                                                // picked up for
                                                // reorder but released
                                                // unmoved (2) all
                                                // select the pressed
                                                // tab when the finger
                                                // lifts inside the
                                                // bar's tolerance;
                                                // far outside cancels.
                                                // Lens on: selection
                                                // happens here, on
                                                // release, at the
                                                // pressed tab. Lens
                                                // off already
                                                // navigated on down,
                                                // so this is the
                                                // guarded no-op retry.
                                                0, 2, 3 -> {
                                                    val inside =
                                                        change.position.y in
                                                        -24.dp.toPx()..(size.height + 24.dp.toPx())
                                                    if (mode == 2) {
                                                        draggingRoute = null
                                                        dragOffsetX = 0f
                                                        if (reorderMoved) {
                                                            // Real
                                                            // reorder:
                                                            // persist,
                                                            // never
                                                            // navigate.
                                                            BottomBarSettings
                                                                .updateOrder(
                                                                    context,
                                                                    dragOrder
                                                                )
                                                        }
                                                    }
                                                    if (bottomBarReleaseSelectsDownTab(
                                                            mode, inside,
                                                            reorderMoved
                                                        )
                                                    ) {
                                                        if (lensOn) lensEnd(
                                                            true,
                                                            down.position.x
                                                        ) else currentSelectTab(
                                                            downRoute
                                                        )
                                                    } else if (lensOn &&
                                                        mode != 2
                                                    ) {
                                                        lensEnd(
                                                            false,
                                                            change.position.x
                                                        )
                                                    }
                                                }
                                                // Scrub already navigated
                                                // on entry; land on the
                                                // tab under the finger at
                                                // release (round 60: the
                                                // release position is the
                                                // final intent, so no
                                                // hysteresis here — a
                                                // deliberate drag ending
                                                // just inside the next
                                                // tab still switches).
                                                1 -> {
                                                    val releaseIndex =
                                                        BottomBarLogic.scrubIndex(
                                                            change.position.x,
                                                            size.width.toFloat(),
                                                            orderAtDown.size,
                                                            currentIsRtl
                                                        )
                                                    currentSelectTab(
                                                        orderAtDown[releaseIndex]
                                                    )
                                                }
                                                // Lens drag: select on
                                                // release where the lens
                                                // sits; far-outside
                                                // vertical release
                                                // cancels (round 81).
                                                4 -> lensEnd(
                                                    change.position.y in
                                                        -24.dp.toPx()..(size.height + 24.dp.toPx()),
                                                    change.position.x
                                                )
                                            }
                                        }
                                        !change.pressed -> {
                                            // Pointer cancelled by the system.
                                            released = true
                                            if (lensOn) {
                                                lensActive = false
                                                lensCandidateRoute = null
                                            }
                                            if (mode == 2) {
                                                draggingRoute = null
                                                dragOffsetX = 0f
                                                // Round 80, item 7: pin
                                                // through the revert too
                                                // (DragReorderAnchor).
                                                currentTabRowState
                                                    .pinScrollPositionForReorder()
                                            }
                                        }
                                        else -> {
                                            val dx = change.position.x - down.position.x
                                            val dy = change.position.y - down.position.y
                                            when (mode) {
                                                0 -> when {
                                                    // Vertical-dominant: a
                                                    // scroll starting on
                                                    // the bar; no scrub
                                                    // switch. Round 130:
                                                    // lifting back
                                                    // inside the bar
                                                    // still selects the
                                                    // pressed tab (a
                                                    // drifted tap).
                                                    kotlin.math.abs(dy) > slop &&
                                                        kotlin.math.abs(dy) >
                                                        kotlin.math.abs(dx) -> {
                                                        mode = 3
                                                        lensEnd(
                                                            false,
                                                            change.position.x
                                                        )
                                                    }
                                                    // Quick horizontal
                                                    // drag: scrub (item 4),
                                                    // or the lens drag
                                                    // (round 81 — same
                                                    // motion, selection
                                                    // deferred to release).
                                                    kotlin.math.abs(dx) > slop &&
                                                        lensOn -> {
                                                        mode = 4
                                                        lensFollow(
                                                            change.position.x
                                                        )
                                                    }
                                                    kotlin.math.abs(dx) > slop -> {
                                                        mode = 1
                                                        // Round 60, item 2:
                                                        // hysteresis — see
                                                        // [scrubTargetIndex].
                                                        val index = scrubTargetIndex(
                                                            change.position.x,
                                                            size.width.toFloat(),
                                                            orderAtDown.size,
                                                            currentIsRtl,
                                                            currentIndex = downIndex
                                                        )
                                                        scrubRoute = orderAtDown[index]
                                                        pressedRoute = scrubRoute
                                                        currentSelectTab(scrubRoute)
                                                    }
                                                    // Still undecided:
                                                    // the lens already
                                                    // tracks small moves.
                                                    else -> if (lensOn) {
                                                        lensFollow(
                                                            change.position.x
                                                        )
                                                    }
                                                }
                                                1 -> {
                                                    // Round 60, item 2:
                                                    // hysteresis around the
                                                    // tab already selected,
                                                    // so a finger wobbling
                                                    // on a tab boundary (the
                                                    // usual case when
                                                    // dragging ON the home
                                                    // icon) cannot bounce
                                                    // navigation away and
                                                    // back — each bounce was
                                                    // a full screen
                                                    // transition and read as
                                                    // flashing.
                                                    val index = scrubTargetIndex(
                                                        change.position.x,
                                                        size.width.toFloat(),
                                                        orderAtDown.size,
                                                        currentIsRtl,
                                                        currentIndex = orderAtDown
                                                            .indexOf(scrubRoute)
                                                            .coerceAtLeast(0)
                                                    )
                                                    val route = orderAtDown[index]
                                                    if (route != scrubRoute) {
                                                        scrubRoute = route
                                                        pressedRoute = route
                                                        currentSelectTab(route)
                                                    }
                                                }
                                                4 -> lensFollow(
                                                    change.position.x
                                                )
                                                2 -> {
                                                    // Reorder drag: same
                                                    // centre-entry swaps as
                                                    // the Explore tabs,
                                                    // RTL-aware; equal tab
                                                    // widths, 2dp spacing.
                                                    val step = FilterPillOrder.chipStep(
                                                        ids = dragOrder,
                                                        draggedId = downRoute,
                                                        offsetX = dragOffsetX +
                                                            (change.position.x - lastX),
                                                        widths = List(dragOrder.size) {
                                                            currentTabWidthPx
                                                        },
                                                        spacing = currentSpacingPx,
                                                        isRtl = currentIsRtl
                                                    )
                                                    val orderChanged =
                                                        step.ids != dragOrder
                                                    // Round 130: any
                                                    // real drag (past
                                                    // slop, or an
                                                    // actual swap)
                                                    // makes the
                                                    // release a
                                                    // reorder, not a
                                                    // slow tap.
                                                    if (orderChanged ||
                                                        kotlin.math.abs(dx) > slop
                                                    ) {
                                                        reorderMoved = true
                                                    }
                                                    dragOrder = step.ids
                                                    dragOffsetX = step.offsetX
                                                    // Round 80, item 7:
                                                    // swapping the edge tab
                                                    // must not let the
                                                    // LazyRow follow it and
                                                    // jump the bar
                                                    // (DragReorderAnchor).
                                                    if (orderChanged) {
                                                        currentTabRowState
                                                            .pinScrollPositionForReorder()
                                                    }
                                                }
                                            }
                                            lastX = change.position.x
                                            change.consume()
                                        }
                                    }
                                }
                                pressedRoute = null
                            }
                        }
                    }
            ) {
                // Round 61, item 2 — ONE disc that glides between tabs.
                // Before, every tab owned a disc that crossfaded/scaled
                // in place (old disc fading out while the new one faded
                // in = two discs, muddy, and no sense of travel). Now a
                // single matte disc sits behind the row and translates
                // to the pressed/selected tab on a settle spring
                // (round 63: discSpring ζ 0.85 / k 950 — retargets
                // with velocity while scrubbing, stops on the slot);
                // colour (pressed vs selected) morphs on the
                // critically-damped state spring. The
                // signed slot mirrors for RTL (Alignment.TopStart is
                // the right edge there, so travel is negative), and
                // key(isRtl) restarts the animation at the mirrored
                // slot on a language switch instead of gliding across
                // the bar. Reduced motion: instant placement.
                val discRoute = pressedRoute ?: selectedSection.route
                val discIndex = tabs.indexOfFirst { it.route == discRoute }
                    .coerceAtLeast(0)
                val discReducedMotion = rememberReducedMotion()
                val discSlot by key(isRtl) {
                    animateFloatAsState(
                        targetValue = (if (isRtl) -discIndex else discIndex).toFloat(),
                        animationSpec = if (discReducedMotion)
                            NamaMotion.state(duration = 0)
                        else NamaMotion.discSpring(),
                        label = "nav-disc-glide"
                    )
                }
                val discColor by animateColorAsState(
                    if (pressedRoute != null && pressedRoute != selectedSection.route)
                        pressedDisc else selectedDisc,
                    animationSpec = NamaMotion.state(),
                    label = "nav-disc-color"
                )
                if (tabs.isNotEmpty()) Box(
                    Modifier.width(tabWidth).fillMaxHeight()
                        .padding(vertical = 4.dp)
                        .graphicsLayer {
                            translationX = discSlot * (tabWidthPx + spacingPx)
                            // Liquid stretch: the disc elongates
                            // along its travel in proportion to
                            // the remaining distance and settles
                            // back to round on the slot, so it
                            // reads as glass/morphing rather than
                            // a rigid puck sliding.
                            val remaining = kotlin.math.abs(
                                (if (isRtl) -discIndex else discIndex) -
                                    discSlot
                            )
                            scaleX = 1f + (remaining * 0.22f)
                                .coerceAtMost(0.4f)
                            scaleY = 1f - (remaining * 0.05f)
                                .coerceAtMost(0.08f)
                            // Round 81: disc yields to the lens.
                            alpha = discAlpha
                        }
                        .background(discColor, discShape)
                        .then(
                            if (liquidGlass) Modifier.border(
                                1.dp, specularBrush, discShape
                            ) else Modifier
                        )
                )
                LazyRow(
                    state = tabRowState,
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    userScrollEnabled = false
                ) {
                    items(tabs, key = { it.route }) { screen ->
                        val selected = selectedSection == screen
                        val isDragging = draggingRoute == screen.route
                        val isPressed = pressedRoute == screen.route
                        // Round 81 lens: candidate highlight +
                        // proximity magnification (continuous in the
                        // lens centre, so neighbours swell and hand
                        // over without a pop). Round 82, item 4:
                        // magnification is computed in the
                        // graphicsLayer lambda below (draw phase);
                        // only the static tab centre is resolved
                        // here, so a lens drag frame recomposes
                        // nothing.
                        val isLensCandidate = lensVisible &&
                            lensCandidateRoute == screen.route
                        val tabCenterPx = BottomBarLogic.lensTabCenterPx(
                            tabs.indexOfFirst { it.route == screen.route }
                                .coerceAtLeast(0),
                            innerWidthPx, tabs.size, isRtl
                        )
                        val slotWidthPx =
                            innerWidthPx / tabs.size.coerceAtLeast(1)
                        val interaction = remember(screen.route) {
                            MutableInteractionSource()
                        }
                        val focused by interaction.collectIsFocusedAsState()
                        val scale by animateFloatAsState(
                            when {
                                isDragging -> 1.04f
                                selected -> 1.06f
                                else -> 1f
                            },
                            animationSpec = NamaMotion.state(), label = "nav-scale"
                        )
                        // Active = scheme.primary (readableAccent,
                        // >= 4.5:1 on the bar fill); inactive =
                        // onSurfaceVariant. Same as pre-57.
                        val foreground by animateColorAsState(
                            if (selected || isLensCandidate) colors.primary
                            else colors.onSurfaceVariant,
                            animationSpec = NamaMotion.state(), label = "nav-content"
                        )
                        // Lens candidate shows its label while the
                        // lens is up (the reference magnifies icon +
                        // label), unless labels are off entirely.
                        val showLabel = BottomBarLogic.labelVisible(
                            effectiveLabels, selected
                        ) || (lensActive && isLensCandidate &&
                            effectiveLabels != BottomBarEffectiveLabels.NONE)
                        val label = stringResource(screen.resourceId)
                        Box(
                            Modifier.width(tabWidth).fillMaxHeight()
                                .animateItem(
                                    fadeInSpec = null,
                                    placementSpec = if (isDragging) null else NamaMotion.placementSpring(),
                                    fadeOutSpec = null
                                )
                                .zIndex(
                                    when {
                                        isDragging -> 10f
                                        isLensCandidate -> 5f
                                        else -> 0f
                                    }
                                )
                                .graphicsLayer {
                                    translationX =
                                        if (isDragging) dragOffsetX else 0f
                                }
                                .settingsFocusBorder(focused, discShape)
                                // Lens candidate is magnified past
                                // its slot; clipping would cut the
                                // enlarged label at the slot edges.
                                .then(
                                    // Lens candidate and a lone
                                    // selected label on a narrow
                                    // bar draw past the slot;
                                    // clipping would cut them.
                                    if (isLensCandidate ||
                                        (showLabel &&
                                            effectiveLabels ==
                                            BottomBarEffectiveLabels
                                                .SELECTED_ONLY)
                                    ) Modifier
                                    else Modifier.clip(discShape)
                                )
                                // Semantics + focus + keyboard/D-pad
                                // activation. Touch is owned by the
                                // row gesture above (consumed in the
                                // Initial pass), so this never
                                // double-fires on a tap.
                                .selectable(
                                    selected = selected,
                                    interactionSource = interaction,
                                    indication = null,
                                    role = Role.Tab
                                ) { selectTab(screen.route) },
                            contentAlignment = Alignment.Center
                        ) {
                            // Round 61, item 2: the selected/pressed
                            // disc is the single gliding disc behind
                            // the row (above), not a per-tab crossfade.
                            // Only the reorder-drag backing stays
                            // per-tab: instant and opaque (round-50
                            // lesson: neighbours must never show
                            // through the dragged tab).
                            if (isDragging) {
                                Box(
                                    Modifier.fillMaxSize()
                                        .padding(vertical = 4.dp)
                                        .background(
                                            colors.surface.copy(alpha = 1f),
                                            discShape
                                        )
                                )
                            }
                            // Round 62: the label fades/slides (transform
                            // only) instead of expanding layout height.
                            // Its 15dp (2dp spacer + 13dp line) entering
                            // layout would jump the centred icon up 7.5dp
                            // in one frame, so the column starts offset
                            // by that half-height and springs to rest —
                            // the icon glides instead of jumping.
                            val labelHalfPx = with(LocalDensity.current) {
                                7.5.dp.toPx()
                            }
                            val labelOffset = remember(screen.route) {
                                Animatable(0f)
                            }
                            var labelSeen by remember(screen.route) {
                                mutableStateOf(false)
                            }
                            LaunchedEffect(showLabel) {
                                if (!labelSeen) {
                                    labelSeen = true
                                } else if (discReducedMotion) {
                                    labelOffset.snapTo(0f)
                                } else {
                                    labelOffset.snapTo(
                                        if (showLabel) labelHalfPx
                                        else -labelHalfPx
                                    )
                                    labelOffset.animateTo(
                                        0f, NamaMotion.discSpring()
                                    )
                                }
                            }
                            Column(
                                Modifier.fillMaxSize()
                                    .graphicsLayer {
                                        // Draw-phase reads only
                                        // (round 82): lens x,
                                        // lensActive and the
                                        // selected/drag scale
                                        // animate without
                                        // recomposing the tab.
                                        val s = if (lensActive) {
                                            BottomBarLogic
                                                .lensMagnification(
                                                    lensXAnim.value -
                                                        tabCenterPx,
                                                    slotWidthPx
                                                )
                                        } else scale
                                        scaleX = s
                                        scaleY = s
                                        translationY = labelOffset.value
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    screen.icon ?: Icons.Default.Movie,
                                    // The label text carries the name
                                    // when shown; when hidden the icon
                                    // must, or the tab is unnamed.
                                    contentDescription = if (showLabel) null else label,
                                    tint = foreground,
                                    modifier = Modifier.size(iconSize)
                                )
                                AnimatedVisibility(
                                    visible = showLabel,
                                    // Round 63: label fade (critically-
                                    // damped spring) + slide on
                                    // labelSpring, icon glide compensated
                                    // above — no layout animation.
                                    enter = fadeIn(NamaMotion.enter(duration = NamaMotion.Fast)) +
                                        slideInVertically(
                                            NamaMotion.labelSpring()
                                        ) { it / 2 },
                                    exit = fadeOut(NamaMotion.exit(duration = NamaMotion.Fast)) +
                                        slideOutVertically(
                                            NamaMotion.labelSpring()
                                        ) { it / 2 }
                                ) {
                                    Column(
                                        horizontalAlignment =
                                            Alignment.CenterHorizontally
                                    ) {
                                        Spacer(Modifier.height(2.dp))
                                        // Round 100: five tabs make
                                        // each slot ~65dp on a phone,
                                        // so a fixed 11sp label
                                        // ellipsised («Downloads» /
                                        // «علاقه‌مندی‌ها»). Auto-fit
                                        // shrinks just enough instead
                                        // of truncating, fa and en
                                        // alike.
                                        // Round 103: the style is
                                        // derived from the theme's
                                        // labelSmall, NOT a bare
                                        // TextStyle — a bare style
                                        // has no fontFamily, so the
                                        // labels alone rendered in
                                        // the system font and ignored
                                        // the app font setting while
                                        // every other text followed
                                        // it. Size/line-height stay
                                        // the exact 11/13sp as
                                        // before; letterSpacing is
                                        // pinned to 0 (labelSmall's
                                        // 0.5sp would disconnect
                                        // Persian letters).
                                        AutoFitSingleLineText(
                                            text = label,
                                            style = bottomBarLabelStyle(
                                                MaterialTheme.typography
                                                    .labelSmall
                                            ),
                                            color = foreground,
                                            fontWeight = if (selected ||
                                                isLensCandidate)
                                                FontWeight.SemiBold
                                            else FontWeight.Normal,
                                            // Round 103: floor
                                            // 9sp → 8sp — the app
                                            // font can be wider
                                            // than the system font
                                            // the 9sp floor was
                                            // tuned against, and a
                                            // label must shrink
                                            // rather than clip.
                                            minFontSizeSp = 8f,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier
                                                .requiredWidth(
                                                    if (effectiveLabels ==
                                                        BottomBarEffectiveLabels
                                                            .ALL
                                                    ) {
                                                        tabWidth
                                                    } else {
                                                        // Lone label may
                                                        // use up to 96dp
                                                        // centred over
                                                        // its slot, so
                                                        // it fits whole
                                                        // at 50% width.
                                                        minOf(
                                                            96.dp,
                                                            innerWidth
                                                        )
                                                    }
                                                )
                                                .padding(horizontal = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    // Round 81, item 10 — the lens itself, a sibling ABOVE the pill
    // Surface so its circle can overflow the bar top/bottom (the
    // Surface would clip it to the bar outline). Same width fraction
    // and height as the pill, centred by the outer Box; the lens
    // centre x is in inner-row coordinates (see lensXAnim), so
    // translation from this box's centre is x - innerWidth/2 in both
    // layout directions. No pointer input here: touches fall through
    // to the row gesture under it. Composed while hidden (alpha 0)
    // so grow/shrink animations have a starting value.
    BoxWithConstraints(
        Modifier.fillMaxWidth(widthPercent / 100f).height(barHeight)
    ) {
        val lensInnerWidth = maxWidth - 12.dp
        val lensTabWidthDp = BottomBarLogic.tabWidthDp(
            lensInnerWidth.value, tabs.size
        )
        val lensDiameter = BottomBarLogic.lensDiameterDp(
            barHeightDp, lensTabWidthDp
        ).dp
        val lensInnerWidthPx = with(LocalDensity.current) {
            lensInnerWidth.toPx()
        }
        Box(
            // requiredSize: plain size would coerce the diameter to
            // this box's bar-height constraint and squash the circle.
            Modifier.align(Alignment.Center).requiredSize(lensDiameter)
                .graphicsLayer {
                    translationX = lensXAnim.value - lensInnerWidthPx / 2f
                    scaleX = lensScale
                    scaleY = lensScale
                    alpha = lensAlpha
                    shadowElevation = 3.dp.toPx()
                    shape = CircleShape
                }
                .background(lensFill, CircleShape)
                .border(
                    1.dp,
                    if (liquidGlass) specularBrush
                    else Brush.verticalGradient(
                        listOf(lensBorder, lensBorder)
                    ),
                    CircleShape
                )
        )
    }
}
}
