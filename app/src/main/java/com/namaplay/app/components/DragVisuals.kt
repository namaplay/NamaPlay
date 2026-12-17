package com.namaplay.app.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection

/**
 * Round 57, item 7 — drag-shadow outline for a dragged item whose
 * visible surface is shorter than its layout box.
 *
 * A graphicsLayer shadow is cast from the layer's outline, so
 * when the wrapper box is taller than the button inside it (the
 * Explore tab chip: Material's FilterChip measures 48dp for the
 * minimum touch target but draws a 32dp pill centred in it; the
 * favourites playlist chip: 4dp of vertical padding around the
 * card), a plain rounded-rect shape casts the shadow of the
 * whole slot — a taller dark frame above and below the button,
 * which is exactly the extra frame boxes in Jason's screenshot.
 * This shape insets the outline by [verticalInset] top and
 * bottom so the shadow hugs the visible surface instead. The
 * opaque matte backing behind a dragged item needs the same
 * inset (matchParentSize + padding(vertical = inset)); see
 * DraggableDiscoverTab in HomeScreen.
 *
 * Pattern for any future reorder wrapper (e.g. the bottom bar):
 * backing and shadow must match the VISIBLE item outline, not
 * the slot/layout box — if the two differ by padding or a
 * minimum touch target, inset both by that difference.
 */
internal class VerticalInsetRoundedShape(
    private val verticalInset: Dp,
    private val cornerRadius: Dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val insetPx = with(density) { verticalInset.toPx() }
            .coerceIn(0f, size.height / 2f)
        val radiusPx = with(density) { cornerRadius.toPx() }
            .coerceAtMost((size.height - 2f * insetPx) / 2f)
            .coerceAtLeast(0f)
        return Outline.Rounded(
            RoundRect(
                rect = Rect(
                    left = 0f,
                    top = insetPx,
                    right = size.width,
                    bottom = size.height - insetPx
                ),
                cornerRadius = CornerRadius(radiusPx, radiusPx)
            )
        )
    }
}
