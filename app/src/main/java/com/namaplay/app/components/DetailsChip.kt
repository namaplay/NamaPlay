package com.namaplay.app.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.namaplay.app.ui.theme.LocalVisualStyle
import com.namaplay.app.ui.theme.PillShape
import com.namaplay.app.ui.theme.VisualStyle
import com.namaplay.app.ui.theme.glassFill

/**
 * Round 129 — the ONE details-page chip surface (genre chips on
 * the movie/series screens and quality chips in the
 * description section; round 130 cast/crew items are
 * frameless and no longer use this surface).
 *
 * These chips used to be GlassCards: the card's own surface
 * edge/elevation shadow sat outside the glass border GlassCard
 * stacks on the same bounds, so every chip read as a pill
 * inside a second outer frame (Jason's screenshot arrows).
 * This surface is deliberately not a card: no elevation, no
 * shadow, no neon tint and no wrapper padding — exactly one
 * fill ([glassFill] of surfaceVariant: the frosted glass fill
 * in glass styles, the plain surfaceVariant in DEFAULT, light
 * and dark alike) and exactly one 1dp border on that same
 * edge, so the chip stays readable with a single outline.
 * Size, focus ring and content padding stay with the caller;
 * [onClick] keeps the chip's tap (genre results, cast/director
 * Explore filter) and its button role, and a null [onClick]
 * (credits without a handler) is inert.
 *
 * [informational] is the flat tag variant (quality chips in
 * «توضیحات»): no fill at all and a softer border, so a
 * purely informational chip never reads as a tappable
 * button next to the card's real controls. It carries no
 * click handler or ripple by construction at the call site.
 */
@Composable
fun DetailsChipSurface(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    informational: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    shape: Shape = PillShape,
    content: @Composable () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val borderColor = when {
        informational -> scheme.outlineVariant.copy(alpha = 0.7f)
        LocalVisualStyle.current == VisualStyle.DEFAULT ->
            scheme.outlineVariant
        else -> scheme.onSurface.copy(alpha = 0.18f)
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (informational) {
                    Color.Transparent
                } else {
                    glassFill(scheme.surfaceVariant)
                }
            )
            .border(1.dp, borderColor, shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
