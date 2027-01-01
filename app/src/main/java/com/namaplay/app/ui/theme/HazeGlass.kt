package com.namaplay.app.ui.theme

import android.app.ActivityManager
import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.namaplay.app.utils.DeviceUtils
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild

/** Round 43 (E) — real backdrop blur, via Haze (dev.chrisbanes.haze:haze-android:1.1.1).
 *
 * Version pin, read off the published artifacts (not assumed): Haze >= 1.2.0 ships Kotlin
 * metadata 2.1.0, which this project's Kotlin 2.0.21 compiler cannot read, and Haze 1.7.x
 * needs Compose 1.12 / Kotlin 2.3. Haze 1.1.1 carries metadata 2.0.0 and POM deps Compose
 * 1.7.1 + stdlib 2.0.21, matching this project's BOM (2024.09.00) exactly; minSdk 21, ours 24.
 *
 * What Haze does: `Modifier.haze(state)` on the scrolling content renders it into a separate
 * GraphicsLayer; `Modifier.hazeChild(state, style)` on a surface over it draws that layer
 * back through a GPU RenderEffect blur, clipped to the surface shape. Below SDK 32 the blur
 * is off by default (HazeDefaults.blurEnabled(): SDK 31 has RenderNode invalidation issues)
 * and the effect draws the fallback scrim instead — set here to chromePillColor(), so those
 * devices render exactly the current pill.
 *
 * Scope is deliberately ONE surface — the floating bottom nav pill (BottomNavigationBar.kt,
 * wired in MainActivity.kt). It is the only surface with genuinely scrolling content under
 * it (posters scroll under the floating pill). The header pill is in-flow on every phone
 * screen (it scrolls away with the content; nothing ever passes under it) and sits over the
 * static StyleBackdrop gradient — blurring a smooth static gradient is visually identical
 * to the translucent fill, at the cost of a full-screen offscreen layer. Cards sit over the
 * same static backdrop, so one effect node per card would multiply that cost for zero visible
 * gain. Dialogs sit over scrim-dimmed content. All of those keep the honest approximation
 * (translucent fill + faint border + the strengthened backdrop). Do not claim real blur
 * anywhere except the bottom nav pill.
 *
 * Cost (Haze 1.1.1 architecture): one extra offscreen render pass of the content while it
 * changes (i.e. while scrolling); the blur itself is a GPU RenderEffect applied only to the
 * pill-sized layer, so it is small and bounded. Gated off on low-RAM devices, TV and
 * SDK < 32, and the source layer exists only while the bar is shown (never on details /
 * settings / splash, never in DEFAULT). If scroll jank is ever reported, flip the gate off
 * here: the pill falls back to the plain 0.60 chromePillColor fill with no change elsewhere. */

/** Whether real Haze blur may run on this device: SDK >= 32 (Haze's own default — SDK 31 is
 * excluded for RenderNode invalidation issues), not TV, not low-RAM. Matches the StyleBackdrop
 * blur gate in Theme.kt. DEFAULT style is gated by callers, not here. */
fun isHazeBlurAvailable(context: Context): Boolean {
    if (!HazeDefaults.blurEnabled()) return false
    if (DeviceUtils.isTv(context)) return false
    val lowRam = (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)
        ?.isLowRamDevice == true
    return !lowRam
}

/** The frosted style for the floating chrome pills.
 *
 * Haze draws backgroundColor first, then the source content over it, and blurs the two
 * together, then the tint — so the numbers below ARE the pill fill, and the Surface using
 * this style must use Color.Transparent as its own fill (otherwise its translucent fill
 * would sit over the blur and hide it).
 *
 * backgroundColor surface at 0.55 + tint surface at 0.25 compose to roughly 0.66 effective
 * opacity over a bright poster — at or above the round-24 0.60 floor, and the blur averages
 * bright/dark poster detail, so label legibility should be at least as good as the flat
 * 0.60 composite (inactive ~3:1, active ~2.7:1 over white in dark Glass — the same honest
 * limit round 24 recorded; verify on device with a bright poster). blurRadius 20dp and
 * noiseFactor 0.15 are Haze's defaults. fallbackTint is the current pill fill, so
 * SDK < 32 / low-RAM devices render exactly today's look.
 *
 * Round 48, item 4 — more glass: backgroundColor 0.55 -> 0.45, tint
 * 0.25 -> 0.18 (≈0.55 effective opacity, matching the new 0.55 chrome
 * floor in GlassSurfaces.kt), and blurRadius 20dp -> 28dp so the frost
 * is stronger and bright poster detail is averaged down further —
 * that extra blur is what keeps labels legible at the lower fill.
 * noiseFactor stays at Haze's default (matte grain, no highlight). */
@Composable
fun chromeHazeStyle(): HazeStyle {
    val surface = MaterialTheme.colorScheme.surface
    // Round 59, item 6, softened round 60 item 1: in Neon the frost
    // itself is very faintly coloured — the tint lerps 10% toward
    // primary (was 18%, alpha back to the Glass 0.18), so the floating
    // pill carries soft theme-colour ambience through its blur with no
    // defined edge. Round 59's gradient rim + coloured shadow around
    // the pill are removed centrally in GlassSurfaces.kt (glassBorder
    // is the plain matte border, neonGlow is a no-op). The
    // backgroundColor (the legibility floor) is unchanged, and Glass
    // keeps the neutral tint exactly.
    val tintColor = if (LocalVisualStyle.current == VisualStyle.NEON_GLASS)
        androidx.compose.ui.graphics.lerp(
            surface, MaterialTheme.colorScheme.primary, 0.10f
        ).copy(alpha = 0.18f)
    else surface.copy(alpha = 0.18f)
    return HazeStyle(
        backgroundColor = surface.copy(alpha = 0.45f),
        tint = HazeTint(tintColor),
        blurRadius = 28.dp,
        noiseFactor = HazeDefaults.noiseFactor,
        fallbackTint = HazeTint(chromePillColor())
    )
}

/** Apply the real-blur effect to a floating chrome pill, clipped to its shape.
 * No-op (returns the modifier untouched) when there is no shared HazeState, in DEFAULT
 * style, or on a device where blur is unavailable — the caller keeps its plain fill then. */
@Composable
fun Modifier.chromeHazeEffect(
    state: HazeState?,
    shape: Shape,
    liquid: Boolean = false
): Modifier {
    if (state == null || LocalVisualStyle.current == VisualStyle.DEFAULT) return this
    if (!isHazeBlurAvailable(LocalContext.current)) return this
    // Clip first: Haze 1.1.1 has no shape parameter (the shape overload is deprecated in
    // favour of exactly this: clip(shape).hazeChild(state, style)).
    val style = if (liquid) {
        // Liquid-glass bottom bar (KernelSU / iOS style): light
        // blur and a more transparent fill so the backdrop stays
        // vivid through the pill instead of heavy frost; the
        // specular edge and lens indicator carry the glass read.
        val surface = MaterialTheme.colorScheme.surface
        chromeHazeStyle().copy(
            backgroundColor = surface.copy(alpha = 0.32f),
            tints = listOf(HazeTint(surface.copy(alpha = 0.12f))),
            blurRadius = 8.dp,
            noiseFactor = 0.05f
        )
    } else {
        chromeHazeStyle()
    }
    return this.clip(shape).hazeChild(state, style)
}
