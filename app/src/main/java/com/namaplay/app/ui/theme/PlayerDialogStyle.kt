package com.namaplay.app.ui.theme

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.namaplay.app.utils.DeviceUtils

/** Over moving video the glass must stay translucent *and* sufficiently opaque for
 * theme onSurface text. Default retains its original Material surface exactly.
 * Round 8: Glass 0.94 -> 0.88, Neon 0.96 -> 0.90 — the video now shows
 * faintly through the dialog (plus the glass border + top sheen from
 * glassBorder), but the fill stays far more opaque than cards (0.35–0.45):
 * a bright scene behind a 0.40 dialog would wash the text out.
 * Round 48, item 4 — Glass 0.88 -> 0.80, Neon 0.90 -> 0.82 (more glass
 * everywhere): the moving video now shows through a fifth of the fill,
 * while white text over a pure-white frame is still ~7.9:1 in dark
 * Glass — player dialogs stay the most opaque glass surface, above the
 * 0.68 dialog floor, because their backdrop moves. */
fun playerDialogSurface(style: VisualStyle, surface: Color): Color = when (style) {
    VisualStyle.DEFAULT -> surface
    VisualStyle.GLASS -> surface.copy(alpha = 0.80f)
    VisualStyle.NEON_GLASS -> surface.copy(alpha = 0.82f)
}

/** Shared visual-style wrapper for the main player settings and audio/subtitle/speed pickers. */
@Composable
fun PlayerAlertDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    onInteraction: () -> Unit = {},
    wide: Boolean = false
) {
    val isTv = DeviceUtils.isTv(LocalContext.current)
    val style = LocalVisualStyle.current
    val interaction by rememberUpdatedState(onInteraction)
    GlassAlertDialog(
        onDismissRequest = { interaction(); onDismissRequest() },
        title = title, text = text, confirmButton = confirmButton,
        dismissButton = dismissButton,
        modifier = (when {
            isTv -> Modifier.widthIn(max = 720.dp).fillMaxWidth(0.88f)
            // Round 120: speed card stays horizontal/elongated
            // but narrower than round 118's 620dp / 94%.
            wide -> Modifier.widthIn(max = 500.dp).fillMaxWidth(0.86f)
            else -> Modifier
        })
            .onPreviewKeyEvent { interaction(); false }
            // Dialogs have their own window: Activity.dispatchTouchEvent cannot see
            // their swipes, button presses or D-pad focus navigation.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        interaction()
                    }
                }
            },
        containerColor = playerDialogSurface(style, MaterialTheme.colorScheme.surface),
        tonalElevation = if (style == VisualStyle.DEFAULT) 6.dp else 0.dp,
        shape = DialogShape,
        properties = DialogProperties(usePlatformDefaultWidth = !isTv && !wide)
    )
}
