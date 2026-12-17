package com.namaplay.app.ui.theme

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.namaplay.app.utils.CustomBackgroundSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Round 75, item 6 — draws the custom background image (when on)
 * with its readability layer: optional blur (API 31+, the same
 * floor as the glass backdrop blur; below that the dim alone
 * carries readability) plus a scrim of [scrimColor] at the user's
 * dim percent. Glass surfaces above stay translucent/matte as
 * before; DEFAULT cards stay opaque.
 *
 * A missing/corrupt stored image decodes to null and this draws
 * nothing, so whatever plain background the caller put behind it
 * shows — the fallback is the current look, never a blank/crash.
 */
@Composable
fun CustomBackgroundLayer(
    scrimColor: Color,
    modifier: Modifier = Modifier,
    minDimPercent: Int = 0
) {
    val context = LocalContext.current
    remember(context) { CustomBackgroundSettings.ensureLoaded(context) }
    val active = CustomBackgroundSettings.isActive
    val version = CustomBackgroundSettings.imageVersion.value
    val dimPercent = maxOf(CustomBackgroundSettings.dimPercent.value, minDimPercent)
    val blurEnabled = CustomBackgroundSettings.blurEnabled.value

    var bitmap by remember(version) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(active, version) {
        bitmap = if (!active) null else withContext(Dispatchers.IO) {
            CustomBackgroundSettings.decodeStored(context)?.asImageBitmap()
        }
    }

    val image = bitmap ?: return
    if (!active) return
    val canBlur = blurEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    Box(modifier.fillMaxSize()) {
        Image(
            bitmap = image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
                // Slight overscale so the blur's edge falloff
                // never shows a pale frame.
                .graphicsLayer {
                    if (canBlur) {
                        scaleX = 1.08f
                        scaleY = 1.08f
                    }
                }
                .then(if (canBlur) Modifier.blur(24.dp) else Modifier)
        )
        // Dim/readability scrim over the image, under all content.
        Box(
            Modifier.fillMaxSize()
                .background(scrimColor.copy(alpha = dimPercent / 100f))
        )
    }
}
