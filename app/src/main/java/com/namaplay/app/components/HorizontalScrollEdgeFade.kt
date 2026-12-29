package com.namaplay.app.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Scroll-edge clarity for horizontal rows (genre chips,
 * cast & crew): the physical edge towards which more
 * content lies fades out, so a cut-off chip/card reads as
 * "scroll for more" instead of clipped. Both edges fade
 * while scrolled into the middle; an edge with nothing
 * beyond it stays crisp. RTL-correct: in RTL the forward
 * direction is the physical left, in LTR the physical
 * right. The fade masks the row's own content (DstIn over
 * an offscreen layer, the FavoritesScreen playlist pattern)
 * rather than painting a background-coloured gradient, so
 * it works over the backdrop/glass in light and dark alike
 * and never intercepts touches, focus or clicks.
 */
@Composable
internal fun Modifier.horizontalScrollEdgeFade(
    state: LazyListState,
    fadeWidth: Dp = 28.dp
): Modifier {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val fadeWidthPx = with(LocalDensity.current) { fadeWidth.toPx() }
    val canScrollForward by remember(state) {
        derivedStateOf { state.canScrollForward }
    }
    val canScrollBackward by remember(state) {
        derivedStateOf { state.canScrollBackward }
    }
    // Physical left edge: forward content in RTL, already
    // scrolled-past content in LTR. Physical right: mirror.
    val fadeLeft = if (isRtl) canScrollForward else canScrollBackward
    val fadeRight = if (isRtl) canScrollBackward else canScrollForward
    if (!fadeLeft && !fadeRight) return this
    return this
        .graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
        }
        .drawWithContent {
            drawContent()
            if (fadeWidthPx <= 0f || size.width <= 0f) {
                return@drawWithContent
            }
            val width = fadeWidthPx.coerceAtMost(size.width)
            if (fadeLeft) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, Color.Black),
                        startX = 0f,
                        endX = width
                    ),
                    size = Size(width, size.height),
                    blendMode = BlendMode.DstIn
                )
            }
            if (fadeRight) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Black, Color.Transparent),
                        startX = size.width - width,
                        endX = size.width
                    ),
                    topLeft = Offset(size.width - width, 0f),
                    size = Size(width, size.height),
                    blendMode = BlendMode.DstIn
                )
            }
        }
}
