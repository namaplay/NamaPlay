package com.namaplay.app.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Round 47, item 5 — the one modern progress bar for Continue Watching /
 * آخرین تماشاها cards (the player seek bar shares the same visual
 * language: rounded caps, subtle track, accent gradient fill).
 *
 * Replaces the stock Material LinearProgressIndicator, whose square
 * ends, stop dot and flat track read dated and, on a poster, washed out
 * over bright artwork. This is a slim pill: a translucent track with a
 * hairline edge, and an accent-gradient fill with fully rounded caps
 * that grows from the layout start (right in RTL, like the Material
 * bar it replaces). [onPoster] darkens the track and adds a light edge
 * so it stays readable over any artwork in DEFAULT and both glass
 * modes; off-poster it uses the theme's onSurface at low alpha, which
 * reads on the glass card fill and the DEFAULT surface alike.
 *
 * Presentation only — no gestures, so it can never compete with the
 * card's own tap / long-press detector.
 *
 * Round 47 cleanup: [indeterminate] adds the sliding-segment variant
 * (the player's retrying state, which was the last stock Material bar)
 * and [accentColor] lets that call site keep the user's seek-bar
 * colour instead of the theme primary. Determinate rendering is
 * unchanged.
 */
@Composable
fun ModernProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 5.dp,
    onPoster: Boolean = false,
    indeterminate: Boolean = false,
    accentColor: Color? = null
) {
    val target = progress.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 350),
        label = "modernProgress"
    )
    val accent = accentColor ?: MaterialTheme.colorScheme.primary
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // Gradient runs from the layout start toward the fill's leading edge.
    val fillBrush = Brush.horizontalGradient(
        colors = if (isRtl) listOf(accent.copy(alpha = 0.72f), accent)
            else listOf(accent, accent.copy(alpha = 0.72f))
    )
    val trackColor = if (onPoster) Color.Black.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
    val edgeColor = if (onPoster) Color.White.copy(alpha = 0.28f)
        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val shape = RoundedCornerShape(percent = 50)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics {
                if (!indeterminate) {
                    progressBarRangeInfo = ProgressBarRangeInfo(target, 0f..1f)
                }
            }
            .clip(shape)
            .background(trackColor)
            .border(0.5.dp, edgeColor, shape)
    ) {
        if (indeterminate) {
            // A 35%-wide segment sliding from just off the start edge to
            // just off the end edge (mirrored in RTL, so it travels in
            // the reading direction like the determinate fill grows).
            val transition = rememberInfiniteTransition(label = "modernProgressIndeterminate")
            val slide by transition.animateFloat(
                initialValue = -0.35f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1100, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "modernProgressSlide"
            )
            val segmentFraction = 0.35f
            val startFraction = if (isRtl) 1f - segmentFraction - slide else slide
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = maxWidth * startFraction)
                    .fillMaxWidth(segmentFraction)
                    .fillMaxHeight()
                    .clip(shape)
                    .background(fillBrush)
            )
        } else if (animated > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(animated.coerceAtLeast(0.02f))
                    .fillMaxHeight()
                    .clip(shape)
                    .background(fillBrush)
            )
        }
    }
}
