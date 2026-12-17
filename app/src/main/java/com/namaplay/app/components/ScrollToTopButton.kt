package com.namaplay.app.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.namaplay.app.R
import com.namaplay.app.navigation.bottomBarClearance
import com.namaplay.app.ui.theme.NamaMotion
import com.namaplay.app.ui.theme.chromePillColor
import com.namaplay.app.ui.theme.glassChrome
import com.namaplay.app.ui.theme.pressScale
import com.namaplay.app.ui.theme.rememberReducedMotion
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.ScrollToTopLogic
import com.namaplay.app.utils.ScrollToTopSettings
import kotlinx.coroutines.launch

/**
 * Round 77, item 2 — scroll-to-top button.
 *
 * One small glass disc at the bottom centre of a main section,
 * above the floating bottom pill, appearing once the section is
 * scrolled down (see [ScrollToTopLogic]) and smooth-scrolling
 * back to the top on tap. Wired into Home, Explore (Movies /
 * Series / Live TV, grid and list), Favourites, Last Watched and
 * Search results. Settings -> Advanced can turn it off
 * ([ScrollToTopSettings], default on).
 *
 * Phone only: on TV it never composes — a floating disc
 * appearing mid-grid would be a stray D-pad focus stop fighting
 * the TV focus graph, and D-pad up already returns to the top.
 *
 * The disc is floating chrome, so it takes the pills' fill
 * (chromePillColor, the 0.55 glass floor) and plain faint border
 * (glassChrome), matte, no highlight — the same language as the
 * header/bottom pills it floats beside. 44dp: big enough to tap,
 * small enough to cover at most a sliver of one card, and it sits
 * in the clearance band above the pill where content already
 * scrolls underneath.
 *
 * Each overload reads its scroll state inside derivedStateOf, so
 * scrolling recomposes nothing until the visibility boolean
 * flips. Call inside the Box that stacks the section's scroll
 * container; the button aligns itself.
 *
 * Round 78, item 3 — the glide itself: fast and smooth, not
 * stiff/slow. `animateScrollToItem(0)` (foundation 1.7.2 has
 * no animationSpec overload) used the platform default spec,
 * whose duration grew with distance — deep grids trudged back.
 * The tap now runs [animateToTopFast]: a glide whose
 * duration is distance-aware but capped
 * ([ScrollToTopLogic.durationMs], 180–450ms) on a
 * FastOutSlowIn curve, in every wired section (all of them go
 * through this one component). Reduced motion still jumps.
 *
 * Round 79, item 1 — still laggy/stuttery on Jason's A26: the
 * cap bounded the clock, not the frame cost. One tween over
 * the whole distance means peak velocity of thousands of px
 * per frame deep in a grid: every frame composes a brand-new
 * viewport of poster cards, starts Coil loads for posters
 * flashing past, and re-renders the Haze source layer — missed
 * vsyncs, chunky jumps, then up to two correction legs
 * restarting easing. The animated distance is now bounded
 * ([ScrollToTopLogic.MAX_ANIMATED_DISTANCE_DP]): deep taps
 * jump instantly to an anchor near the top (intermediate
 * posters never compose or load) and glide only the bounded
 * remainder in ONE leg — no correction legs. Round 80,
 * item 8: that leg is velocity-driven off the exact remaining
 * distance once item 0 is visible, because the estimate counts
 * Explore's tall header/carousel span as one poster row and
 * the fixed-distance leg stopped short inside it, then snapped
 * (the carousel bounce). See ScrollToTopLogic.
 */

/** Disc diameter; the glyph inside is 24dp. */
private val ScrollToTopDiscSize = 44.dp

/** Gap between the disc and whatever is below it (pill / nav bar). */
private val ScrollToTopBottomGap = 12.dp

@Composable
fun BoxScope.ScrollToTopButton(state: LazyListState) {
    val context = LocalContext.current
    remember(context) { ScrollToTopSettings.ensureLoaded(context) }
    val enabled = ScrollToTopSettings.enabled.value
    val isTv = remember(context) { DeviceUtils.isTv(context) }
    val density = LocalDensity.current
    val thresholdPx = with(density) {
        ScrollToTopLogic.SHOW_THRESHOLD_DP.dp.roundToPx()
    }
    val visible by remember(state, enabled, isTv, thresholdPx) {
        derivedStateOf {
            ScrollToTopLogic.isVisible(
                enabled = enabled,
                isTv = isTv,
                firstVisibleIndex = state.firstVisibleItemIndex,
                firstVisibleOffsetPx = state.firstVisibleItemScrollOffset,
                thresholdPx = thresholdPx
            )
        }
    }
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    ScrollToTopDisc(visible = visible) {
        scope.launch {
            if (reducedMotion) state.scrollToItem(0)
            else state.animateToTopFast(
                pxPerDp = density.density,
                remainingDistancePx = { state.remainingToTopPx() },
                anchorIndex = { state.anchorIndexOrNull(density.density) },
                jumpTo = { index -> state.scrollToItem(index) },
                atTop = {
                    state.firstVisibleItemIndex == 0 &&
                        state.firstVisibleItemScrollOffset == 0
                },
                snapToTop = { state.scrollToItem(0) }
            )
        }
    }
}

@Composable
fun BoxScope.ScrollToTopButton(state: LazyGridState) {
    val context = LocalContext.current
    remember(context) { ScrollToTopSettings.ensureLoaded(context) }
    val enabled = ScrollToTopSettings.enabled.value
    val isTv = remember(context) { DeviceUtils.isTv(context) }
    val density = LocalDensity.current
    val thresholdPx = with(density) {
        ScrollToTopLogic.SHOW_THRESHOLD_DP.dp.roundToPx()
    }
    val visible by remember(state, enabled, isTv, thresholdPx) {
        derivedStateOf {
            ScrollToTopLogic.isVisible(
                enabled = enabled,
                isTv = isTv,
                firstVisibleIndex = state.firstVisibleItemIndex,
                firstVisibleOffsetPx = state.firstVisibleItemScrollOffset,
                thresholdPx = thresholdPx
            )
        }
    }
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    ScrollToTopDisc(visible = visible) {
        scope.launch {
            if (reducedMotion) state.scrollToItem(0)
            else state.animateToTopFast(
                pxPerDp = density.density,
                remainingDistancePx = { state.remainingToTopPx() },
                anchorIndex = { state.anchorIndexOrNull(density.density) },
                jumpTo = { index -> state.scrollToItem(index) },
                atTop = {
                    state.firstVisibleItemIndex == 0 &&
                        state.firstVisibleItemScrollOffset == 0
                },
                snapToTop = { state.scrollToItem(0) }
            )
        }
    }
}

@Composable
fun BoxScope.ScrollToTopButton(state: ScrollState) {
    val context = LocalContext.current
    remember(context) { ScrollToTopSettings.ensureLoaded(context) }
    val enabled = ScrollToTopSettings.enabled.value
    val isTv = remember(context) { DeviceUtils.isTv(context) }
    val density = LocalDensity.current
    val thresholdPx = with(density) {
        ScrollToTopLogic.SHOW_THRESHOLD_DP.dp.roundToPx()
    }
    val visible by remember(state, enabled, isTv, thresholdPx) {
        derivedStateOf {
            ScrollToTopLogic.isVisible(
                enabled = enabled,
                isTv = isTv,
                scrolledPx = state.value,
                thresholdPx = thresholdPx
            )
        }
    }
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    ScrollToTopDisc(visible = visible) {
        scope.launch {
            if (reducedMotion) state.scrollTo(0)
            else {
                // Round 79, item 1: same bound as the lazy
                // sections — Home's column is not lazy, so a
                // full-distance tween redraws the huge composed
                // column (and the Haze source) every frame.
                // Jump to the anchor first, glide the rest.
                if (ScrollToTopLogic.needsJump(
                        state.value / density.density)) {
                    state.scrollTo(
                        (ScrollToTopLogic.ANCHOR_LEG_DP *
                            density.density).toInt()
                    )
                }
                state.animateScrollTo(
                    0,
                    tween(
                        durationMillis = ScrollToTopLogic.legDurationMs(
                            state.value / density.density
                        ),
                        easing = FastOutSlowInEasing
                    )
                )
            }
        }
    }
}

/**
 * Round 78, item 3 — the fast glide to the top for lazy
 * lists/grids; round 79, item 1 — bounded animated distance;
 * round 80, item 8 — no carousel bounce.
 *
 * Deep: [anchorIndex] gives an item near the top
 * ([ScrollToTopLogic.ANCHOR_LEG_DP] of travel remaining) and
 * [jumpTo] `scrollToItem`s there INSTANTLY — the hundreds of
 * intermediate posters are never composed, measured or
 * image-loaded, which was the per-frame cost that made the
 * round-78 full-distance tween stutter on the A26. Short hops
 * skip the jump. Either way ONE glide leg follows.
 *
 * The leg is velocity-driven off the remaining distance
 * re-read every frame ([remainingDistancePx]: exact once
 * item 0 is visible, pitch estimate before that), on the
 * constant-deceleration profile in [ScrollToTopLogic]. The
 * round-79 fixed-distance tween (1.15x the estimate, then a
 * snap) stopped short inside Explore's tall header/carousel
 * span — the estimate counts that ~850dp span as one ~220dp
 * poster row — eased to rest there, and the snap jumped the
 * rest in one frame: settle down, bounce up. Here, when the
 * exact remaining turns out larger than the estimate the
 * speed rises a little and the same motion continues to the
 * exact top; each step is capped at the remaining distance,
 * so it also cannot overshoot into pull-to-refresh. The
 * whole leg runs inside one scroll mutation, so a user touch
 * (higher priority) cancels it cleanly. [snapToTop] remains
 * only as a safeguard if the leg somehow cannot progress.
 * Nothing here writes snapshot state per frame — visibility
 * is derivedStateOf in the callers and flips once.
 */
private suspend fun ScrollableState.animateToTopFast(
    pxPerDp: Float,
    remainingDistancePx: () -> Float,
    anchorIndex: () -> Int?,
    jumpTo: suspend (Int) -> Unit,
    atTop: () -> Boolean,
    snapToTop: suspend () -> Unit
) {
    if (atTop()) return
    val anchor = anchorIndex()
    if (anchor != null) jumpTo(anchor)
    if (atTop()) return
    val initialRemainingDp = remainingDistancePx() / pxPerDp
    if (initialRemainingDp <= 0f) {
        snapToTop()
        return
    }
    val deceleration =
        ScrollToTopLogic.glideDecelerationDpPerSec2(initialRemainingDp)
    scroll {
        var lastFrameMs: Long? = null
        var elapsedMs = 0L
        while (!atTop()) {
            val frameMs = withFrameMillis { it }
            val frameDeltaMs = lastFrameMs?.let { frameMs - it } ?: 16L
            lastFrameMs = frameMs
            elapsedMs += frameDeltaMs
            val remainingDp = remainingDistancePx() / pxPerDp
            if (remainingDp <= 0f) break
            val stepDp = ScrollToTopLogic.glideStepDp(
                remainingDp, deceleration, frameDeltaMs)
            if (stepDp <= 0f) break
            // scrollBy returns the consumed delta; 0 while not
            // at the top means the list cannot move further —
            // bail to the snap safeguard instead of spinning.
            if (scrollBy(-stepDp * pxPerDp) == 0f) break
            // Hard bound: even if the exact remaining keeps
            // growing (content loading above), the leg ends.
            if (elapsedMs > MAX_GLIDE_MS) break
        }
    }
    if (!atTop()) snapToTop()
}

/** Safeguard bound on one glide leg (see animateToTopFast). */
private const val MAX_GLIDE_MS = 1500L

/**
 * Anchor item for the instant jump, or null when the trip is
 * short enough to animate whole (or already near the top).
 * The anchor sits [ScrollToTopLogic.ANCHOR_LEG_DP] of travel
 * from the top at the visible item pitch, and always strictly
 * above the current first visible item.
 */
private fun LazyListState.anchorIndexOrNull(pxPerDp: Float): Int? {
    if (firstVisibleItemIndex <= 1) return null
    if (!ScrollToTopLogic.needsJump(
            estimatedDistanceToTopPx() / pxPerDp)) return null
    val visible = layoutInfo.visibleItemsInfo
    if (visible.isEmpty()) return null
    val pitchPx = visible.map { it.size }.average().toFloat() +
        layoutInfo.mainAxisItemSpacing
    val anchor = ScrollToTopLogic.anchorUnits(pitchPx, pxPerDp)
    if (anchor <= 0) return null
    return anchor.coerceAtMost(firstVisibleItemIndex - 1)
}

/**
 * Grid form of [LazyListState.anchorIndexOrNull]: anchor row
 * at the visible row pitch, converted to an item index with
 * the visible column count. Span items (header/filters) make
 * row→index approximate — harmless, because the glide leg
 * re-reads the exact remaining distance every frame once
 * item 0 is visible (round 80, item 8).
 */
private fun LazyGridState.anchorIndexOrNull(pxPerDp: Float): Int? {
    if (firstVisibleItemIndex <= 1) return null
    if (!ScrollToTopLogic.needsJump(
            estimatedDistanceToTopPx() / pxPerDp)) return null
    val visible = layoutInfo.visibleItemsInfo
    if (visible.isEmpty()) return null
    val firstRow = visible.minOf { it.row }
    if (firstRow <= 1) return null
    val rows = visible.groupBy { it.row }
    val rowPitchPx = rows.values
        .map { rowItems -> rowItems.maxOf { it.size.height } }
        .average().toFloat() + layoutInfo.mainAxisItemSpacing
    val anchorRow = ScrollToTopLogic.anchorUnits(rowPitchPx, pxPerDp)
    if (anchorRow <= 0) return null
    val columns = rows.values.maxOf { it.size }.coerceAtLeast(1)
    return (anchorRow * columns)
        .coerceAtMost(firstVisibleItemIndex - 1)
}

/**
 * Estimated pixels scrolled in a lazy list: items above the
 * viewport at the average visible pitch (main-axis size +
 * spacing), plus the first item's own offset.
 */
private fun LazyListState.estimatedDistanceToTopPx(): Float {
    val visible = layoutInfo.visibleItemsInfo
    if (visible.isEmpty()) return firstVisibleItemScrollOffset.toFloat()
    val pitchPx = visible.map { it.size }.average().toFloat() +
        layoutInfo.mainAxisItemSpacing
    return firstVisibleItemIndex * pitchPx + firstVisibleItemScrollOffset
}

/**
 * Estimated pixels scrolled in a lazy grid: rows above the
 * viewport at the average visible row pitch (tallest item per
 * row + spacing), plus the first item's own offset. Falls back
 * to the list estimate if row indices are unknown.
 */
private fun LazyGridState.estimatedDistanceToTopPx(): Float {
    val visible = layoutInfo.visibleItemsInfo
    if (visible.isEmpty()) return firstVisibleItemScrollOffset.toFloat()
    val firstRow = visible.minOf { it.row }
    if (firstRow < 0) {
        val pitchPx = visible.map { it.size.height }.average().toFloat() +
            layoutInfo.mainAxisItemSpacing
        return firstVisibleItemIndex * pitchPx + firstVisibleItemScrollOffset
    }
    val rowPitchPx = visible.groupBy { it.row }
        .values
        .map { rowItems -> rowItems.maxOf { it.size.height } }
        .average().toFloat() + layoutInfo.mainAxisItemSpacing
    return firstRow * rowPitchPx + firstVisibleItemScrollOffset
}

/**
 * Round 80, item 8 — pixels still to scroll to the exact top.
 * Exact in the two cases that decide the landing: item 0 is
 * the first visible item (its scroll offset is the remaining
 * distance, read from live scroll state), or item 0 is in the
 * layout at all (its offset against the before-content
 * padding — this is where Explore's tall header/carousel span
 * stops being underestimated as one poster row). Before item 0
 * enters the layout, the pitch estimate is all there is; the
 * velocity profile absorbs its error (ScrollToTopLogic).
 */
private fun LazyListState.remainingToTopPx(): Float {
    if (firstVisibleItemIndex == 0)
        return firstVisibleItemScrollOffset.toFloat()
    val item0 = layoutInfo.visibleItemsInfo
        .firstOrNull { it.index == 0 }
    return ScrollToTopLogic.remainingPx(
        exactPx = item0?.let {
            ScrollToTopLogic.exactRemainingPx(
                it.offset, layoutInfo.beforeContentPadding)
        },
        estimatedPx = estimatedDistanceToTopPx()
    )
}

/** Grid form of [LazyListState.remainingToTopPx]. */
private fun LazyGridState.remainingToTopPx(): Float {
    if (firstVisibleItemIndex == 0)
        return firstVisibleItemScrollOffset.toFloat()
    val item0 = layoutInfo.visibleItemsInfo
        .firstOrNull { it.index == 0 }
    return ScrollToTopLogic.remainingPx(
        exactPx = item0?.let {
            ScrollToTopLogic.exactRemainingPx(
                it.offset.y, layoutInfo.beforeContentPadding)
        },
        estimatedPx = estimatedDistanceToTopPx()
    )
}

/**
 * The disc itself: bottom-centre, lifted by [bottomBarClearance]
 * (floating pill height + margin + nav-bar inset on bar screens,
 * just the inset on bar-less ones like Search) plus a small gap,
 * so it never overlaps the pill or the system buttons.
 */
@Composable
private fun BoxScope.ScrollToTopDisc(visible: Boolean, onClick: () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = bottomBarClearance() + ScrollToTopBottomGap),
        enter = fadeIn(NamaMotion.enter(duration = NamaMotion.Fast)) +
            slideInVertically(NamaMotion.labelSpring()) { it / 2 },
        exit = fadeOut(NamaMotion.exit(duration = NamaMotion.Fast)) +
            slideOutVertically(NamaMotion.labelSpring()) { it / 2 }
    ) {
        val interaction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .size(ScrollToTopDiscSize)
                .pressScale(interaction, pressedScale = 0.92f)
                .clip(CircleShape)
                .background(chromePillColor(), CircleShape)
                .glassChrome(CircleShape)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.KeyboardDoubleArrowUp,
                contentDescription = stringResource(R.string.scroll_to_top),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
