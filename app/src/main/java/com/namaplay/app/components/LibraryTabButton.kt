package com.namaplay.app.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.namaplay.app.ui.theme.LocalVisualStyle
import com.namaplay.app.ui.theme.VisualStyle
import com.namaplay.app.ui.theme.glassControlColor
import com.namaplay.app.ui.theme.glassSelectedControlColor
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.ui.theme.PillShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector

/** A full-width, single-focus-target switcher button for mobile and TV. */
@Composable
fun LibraryTabButton(
    text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier,
    // Round 69 (item 10): tab icon («علاقه‌مندی‌ها» heart /
    // «آخرین تماشاها» history), tinted by the button content colour.
    icon: ImageVector? = null
) {
    val isTv = DeviceUtils.isTv(LocalContext.current)
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    // Round 11 — no highlight fill in glass styles: the selected tab was
    // a solid primary slab. In glass both states share the uniform
    // surfaceVariant fill and selection is shown by primary bold text
    // only. DEFAULT keeps the solid primary / surfaceVariant buttons.
    val glassStyle = LocalVisualStyle.current != VisualStyle.DEFAULT
    Button(
        onClick = onClick,
        interactionSource = interaction,
        modifier = modifier.heightIn(min = if (isTv) 40.dp else 56.dp)
            .settingsFocusBorder(focused, PillShape),
        shape = PillShape,
        // Round 61 — same faint-in-glass class as the Live TV chips:
        // bare surfaceVariant (alpha 0.32/0.36) with variant text read
        // as washed out over the backdrop. Glass tabs sat on the 0.68
        // dialog-floor fill with onSurface text and a neutral border
        // (primary when selected); DEFAULT unchanged.
        // Round 62 — Jason: the cluster read opaque, not glass. The
        // fill drops to the shared control floor (glassControlColor,
        // 0.45 — 55% of the backdrop through, GlassSurfaces.kt), the
        // unselected border rises 0.35 -> 0.45 to compensate, and the
        // onSurface/primary labels that fixed the faintness stay.
        // DEFAULT is unchanged.
        border = if (glassStyle) BorderStroke(
            if (selected) 1.5.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
        ) else null,
        colors = ButtonDefaults.buttonColors(
            containerColor = when {
                selected && glassStyle -> glassSelectedControlColor()
                selected -> MaterialTheme.colorScheme.primary
                glassStyle -> glassControlColor()
                else -> MaterialTheme.colorScheme.surfaceVariant
            },
            contentColor = if (selected) {
                MaterialTheme.colorScheme.onPrimary
            } else if (glassStyle) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, maxLines = if (isTv) 1 else 2, textAlign = TextAlign.Center,
            style = if (isTv) MaterialTheme.typography.labelLarge else LocalTextStyle.current)
    }
}
