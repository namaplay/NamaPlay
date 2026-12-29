package com.namaplay.app.components

import androidx.compose.ui.unit.dp
import com.namaplay.app.ui.theme.LargeCardCornerRadius
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Frameless grid/poster cards (Jason's screenshots: current glass
 * frame around the whole card with the poster inset, desired poster
 * clean edge-to-edge with the title below on the page background).
 *
 * CompactPosterCard must not wrap the poster + title + year/country
 * in any card surface — no GlassCard fill/border/elevation in any
 * visual style (glass/light/dark/DEFAULT; GlassCard with a
 * transparent container would still paint the Neon diagonal tint).
 * The poster fills the full card width at LargeCardCornerRadius,
 * the text sits directly on the background, and everything else —
 * both gesture paths, badges, bookmark, overlay, motion, TV gold
 * focus, CardDisplaySettings toggles, the uniform info height — is
 * preserved. The placeholder mirrors the same frameless geometry.
 */
class FramelessPosterCardTest {

    private fun source(): String {
        val path =
            "src/main/java/com/namaplay/app/components/CompactPosterCard.kt"
        val candidates = listOf(File(path), File("app/$path"), File("../$path"))
        return candidates.first { it.exists() }.readText()
    }

    @Test
    fun posterRadiusIsTheFullCardRadius() {
        assertEquals(16.dp, LargeCardCornerRadius)
        val card = source()
        assertTrue(card.contains("cardCornerRadius: Dp = LargeCardCornerRadius"))
        // Edge-to-edge poster: full radius, no concentric inset maths.
        assertTrue(card.contains("val posterCornerRadius = cardCornerRadius"))
        assertFalse(card.contains("concentricInnerRadius"))
    }

    @Test
    fun noCardSurfaceOrInsetFrame() {
        val card = source()
        assertFalse(card.contains("GlassCard("))
        assertFalse(card.contains("glassFill("))
        assertFalse(card.contains("CardDefaults"))
        // No inner padding insetting the poster inside a frame; the
        // parameter survives only for call-site compatibility.
        assertFalse(card.contains(".padding(innerPadding)"))
        assertTrue(card.contains("Column(modifier = Modifier.fillMaxWidth())"))
    }

    @Test
    fun bothGesturePathsAndFocusPreserved() {
        val card = source()
        // Long-press favourite menu path.
        assertTrue(card.contains(".combinedClickable("))
        assertTrue(card.contains("onLongClick = { menuOpen = true }"))
        // Plain tap path, with the Button role the old Card gave it.
        assertTrue(card.contains(".clickable("))
        assertTrue(card.contains("role = Role.Button"))
        // Press indication on both paths, clipped to the outline.
        assertEquals(2, card.split("indication = LocalIndication.current").size - 1)
        assertEquals(2, card.split(".clip(shape)").size - 1)
        // TV gold focus on both paths.
        assertEquals(2, card.split("goldFocus(focused, shape").size - 1)
        // Entrance/press motion and focus keys untouched.
        assertTrue(card.contains(".pressScale(interaction, pressedScale = 0.98f)"))
        assertTrue(card.contains("Modifier.tvFocusItem(focusKey)"))
    }

    @Test
    fun badgesSettingsAndUniformInfoPreserved() {
        val card = source()
        assertTrue(card.contains("CardDisplaySettings.showYear"))
        assertTrue(card.contains("CardDisplaySettings.showRating"))
        assertTrue(card.contains("CardDisplaySettings.showType"))
        assertTrue(card.contains("CardDisplaySettings.countryDisplay"))
        assertFalse(card.contains("val infoHeight"))
        assertTrue(card.contains("val titleMetaGap = 2.dp"))
        assertTrue(card.contains("color = MaterialTheme.colorScheme.onSurface,"))
        assertTrue(card.contains("color = MaterialTheme.colorScheme.onSurfaceVariant"))
    }

    @Test
    fun placeholderMirrorsFramelessGeometry() {
        val placeholder = source().substringAfter("fun CompactPosterPlaceholder")
        assertFalse(placeholder.contains("GlassCard("))
        assertFalse(placeholder.contains(".padding(innerPadding)"))
        assertTrue(
            placeholder.contains("RoundedCornerShape(LargeCardCornerRadius)")
        )
        assertTrue(placeholder.contains(".aspectRatio(2f / 3f)"))
        assertFalse(placeholder.contains("val infoHeight"))
    }
}
