package com.namaplay.app.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.unit.dp

/**
 * Round 73 (items 2+3) — custom genre icons for the two genres
 * Material icons-extended cannot represent:
 *
 * - Horror (ترسناک) was [androidx.compose.material.icons.filled.Dangerous]
 *   (skull-and-crossbones); Jason said it reads as an X/cross at
 *   row size. There is no ghost in icons-extended, so
 *   [HorrorGhostIcon] is a hand-drawn sheet ghost: domed head,
 *   zigzag hem, two oval eyes and an open oval mouth cut out of
 *   the silhouette (even-odd fill, so the holes show whatever is
 *   behind the icon).
 * - Animation/anime (انیمیشن + انیمه) was
 *   [androidx.compose.material.icons.filled.Animation] (two
 *   overlapping circles), which Jason found unsuitable.
 *   [AnimationAnimeIcon] is a spiky-haired anime character head:
 *   filled spiky hair with a zigzag fringe, the face cut out of
 *   the silhouette and the tall oval eyes / small mouth filled
 *   back in.
 *
 * Both are plain filled [ImageVector]s on the same 24dp / 24-unit
 * grid as the Material icons around them, filled black like the
 * Material glyphs so `Icon(..., tint = ...)` tints them exactly
 * like every other genre icon. Bold silhouettes with no thin
 * strokes, so both read clearly at the 16–20dp chip/row sizes.
 * They are wired in through the shared [GENRE_ICONS] mapping, so
 * filter rows, details chips and the genre header all agree.
 */

/** One filled ellipse sub-path (eyes / mouths). */
private fun PathBuilder.ellipse(cx: Float, cy: Float, rx: Float, ry: Float) {
    moveTo(cx - rx, cy)
    arcTo(rx, ry, 0f, true, true, cx + rx, cy)
    arcTo(rx, ry, 0f, true, true, cx - rx, cy)
    close()
}

/** Horror genre icon: sheet ghost (round 73, item 2). */
internal val HorrorGhostIcon: ImageVector = ImageVector.Builder(
    name = "NamaPlay.HorrorGhost",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).addPath(
    pathData = PathBuilder().apply {
        // Domed sheet with a zigzag hem.
        moveTo(4f, 21.5f)
        curveTo(4f, 12f, 4f, 2.5f, 12f, 2.5f)
        curveTo(20f, 2.5f, 20f, 12f, 20f, 21.5f)
        lineTo(17.33f, 19.2f)
        lineTo(14.67f, 21.5f)
        lineTo(12f, 19.2f)
        lineTo(9.33f, 21.5f)
        lineTo(6.67f, 19.2f)
        close()
        // Eyes and open mouth, cut out by the even-odd fill.
        ellipse(cx = 9.2f, cy = 10f, rx = 1.15f, ry = 1.5f)
        ellipse(cx = 14.8f, cy = 10f, rx = 1.15f, ry = 1.5f)
        ellipse(cx = 12f, cy = 13.9f, rx = 1f, ry = 1.35f)
    }.nodes,
    pathFillType = PathFillType.EvenOdd,
    fill = SolidColor(Color.Black)
).build()

/** Animation/anime genre icon: spiky-haired anime head (round 73, item 3). */
internal val AnimationAnimeIcon: ImageVector = ImageVector.Builder(
    name = "NamaPlay.AnimationAnime",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).addPath(
    pathData = PathBuilder().apply {
        // Spiky hair silhouette flowing into the jaw/chin outline.
        moveTo(6f, 13.5f)
        lineTo(3.5f, 10f)
        lineTo(6.2f, 10.8f)
        lineTo(5.2f, 5.5f)
        lineTo(8.3f, 8.2f)
        lineTo(10f, 3f)
        lineTo(11.8f, 7.6f)
        lineTo(15.5f, 3.8f)
        lineTo(15.2f, 8f)
        lineTo(20f, 6.5f)
        lineTo(17.6f, 10.2f)
        lineTo(20.5f, 11.5f)
        lineTo(18f, 13.5f)
        curveTo(17.6f, 17.8f, 15.5f, 20.6f, 12f, 21.8f)
        curveTo(8.5f, 20.6f, 6.4f, 17.8f, 6f, 13.5f)
        close()
        // Face, cut out by the even-odd fill; its top edge is the
        // zigzag fringe under the hair.
        moveTo(6.9f, 13f)
        lineTo(8.7f, 11f)
        lineTo(10.5f, 13.2f)
        lineTo(12f, 10.8f)
        lineTo(13.5f, 13.2f)
        lineTo(15.3f, 11.2f)
        lineTo(17.1f, 13f)
        curveTo(16.9f, 17f, 14.9f, 20f, 12f, 20.9f)
        curveTo(9.1f, 20f, 7.1f, 17f, 6.9f, 13f)
        close()
    }.nodes,
    pathFillType = PathFillType.EvenOdd,
    fill = SolidColor(Color.Black)
).addPath(
    pathData = PathBuilder().apply {
        // Tall oval anime eyes and a small mouth, filled back in
        // over the cut-out face.
        ellipse(cx = 9.2f, cy = 15.4f, rx = 0.85f, ry = 1.45f)
        ellipse(cx = 14.8f, cy = 15.4f, rx = 0.85f, ry = 1.45f)
        ellipse(cx = 12f, cy = 18.6f, rx = 0.9f, ry = 0.5f)
    }.nodes,
    fill = SolidColor(Color.Black)
).build()
