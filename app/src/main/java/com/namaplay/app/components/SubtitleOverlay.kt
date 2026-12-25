package com.namaplay.app.components

import android.text.Layout
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.text.Cue
import com.namaplay.app.data.model.SubtitleSettings
import com.namaplay.app.utils.rememberAppFontSize

/**
 * Round 76, item 11 — the player's real subtitle rendering.
 *
 * media3 1.4.1's SubtitlePainter draws its outline at a hard-coded
 * 2dp and CaptionStyleCompat has no width control, so a 0–8 thickness
 * setting could only ever be on/off through the built-in SubtitleView.
 * The player therefore hides that view and renders the cues ExoPlayer
 * reports (Player.Listener.onCues — same timing source) here instead:
 * a stroked underlay at exactly [SubtitleSettings.outlineStrokeWidthPx]
 * (the formula both settings previews use) under the filled text.
 *
 * Everything else keeps the previous behaviour: embedded cue styles
 * and sizes stay ignored (as with setApplyEmbeddedStyles(false)), so
 * colours/opacities, text size, font and vertical offset all come from
 * [SubtitleSettings]; the cue still decides its text/bitmap, line and
 * horizontal position, width fraction and text alignment.
 */
@Composable
fun SubtitleOverlay(
    cues: List<Cue>,
    settings: SubtitleSettings,
    fontFamily: FontFamily,
    modifier: Modifier = Modifier,
    // Round 112: extra clearance above the player footer while
    // the controls are visible, so cues never hide behind it.
    extraBottomPadding: Dp = 0.dp
) {
    if (cues.isEmpty()) return
    val strokeWidthPx = with(LocalDensity.current) {
        settings.outlineStrokeWidthPx(density)
    }
    // Real subtitle size: the app font-size scale is removed, exactly
    // like the previews (the old fixed-px sizing ignored it too).
    val fontSize = (settings.textSize / rememberAppFontSize().value.scale).sp
    // Half the stroke sits outside the glyphs; keep it inside the
    // background box so a thick outline is never clipped by it.
    val strokeInset = (settings.clampedOutlineThicknessDp / 2f).dp

    BoxWithConstraints(modifier.fillMaxSize()) {
        // media3's SubtitleView default bottom padding fraction,
        // raised past the footer while controls are up (round 112).
        val bottomPadding = maxOf(maxHeight * 0.08f, extraBottomPadding)
        for (cue in cues) {
            val placement = cuePlacement(cue)
            val cueModifier = Modifier
                .align(placement.alignment)
                .offset(y = (-settings.verticalOffsetDp).dp)
                .then(
                    if (placement.bottomAnchored) Modifier.padding(bottom = bottomPadding)
                    else Modifier
                )
            val bitmap = cue.bitmap
            val text = cue.text?.toString()?.trim('\n', '\r')?.takeIf { it.isNotBlank() }
            when {
                bitmap != null -> Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = cueModifier.width(maxWidth * placement.widthFraction)
                )
                text != null -> Box(
                    // Max width, not fixed: the background hugs short
                    // lines like the built-in view (and the preview).
                    modifier = cueModifier
                        .widthIn(max = maxWidth * placement.widthFraction)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(settings.effectiveBackgroundColor))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(modifier = Modifier.padding(strokeInset)) {
                        if (strokeWidthPx > 0f) {
                            Text(
                                text = text,
                                color = Color(settings.effectiveOutlineColor),
                                fontSize = fontSize,
                                lineHeight = fontSize * 1.3f,
                                fontWeight = FontWeight.Normal,
                                fontFamily = fontFamily,
                                textAlign = placement.textAlign,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    drawStyle = Stroke(
                                        width = strokeWidthPx,
                                        join = StrokeJoin.Round
                                    )
                                )
                            )
                        }
                        Text(
                            text = text,
                            color = Color(settings.effectiveTextColor),
                            fontSize = fontSize,
                            lineHeight = fontSize * 1.3f,
                            fontWeight = FontWeight.Normal,
                            fontFamily = fontFamily,
                            textAlign = placement.textAlign
                        )
                    }
                }
            }
        }
    }
}

internal data class CuePlacement(
    val alignment: Alignment,
    val widthFraction: Float,
    val textAlign: TextAlign,
    val bottomAnchored: Boolean
)

/**
 * Where a cue sits. Unpositioned cues (the common case) are bottom
 * centre at 92% width, like the built-in view. A fractional line /
 * position from the track maps to a bias alignment (anchor point at
 * that fraction of the viewport, approximated for the box size);
 * a numbered line counts from the top when >= 0 and from the bottom
 * when < 0, approximated with the bottom anchor for negatives.
 */
internal fun cuePlacement(cue: Cue): CuePlacement {
    val hasLineFraction = cue.lineType == Cue.LINE_TYPE_FRACTION &&
        cue.line != Cue.DIMEN_UNSET
    val hasLineNumber = cue.lineType == Cue.LINE_TYPE_NUMBER &&
        cue.line != Cue.DIMEN_UNSET
    val hasPosition = cue.position != Cue.DIMEN_UNSET

    val horizontalBias = if (hasPosition) fractionToBias(cue.position) else 0f
    val verticalBias: Float
    val bottomAnchored: Boolean
    when {
        hasLineFraction -> {
            verticalBias = fractionToBias(cue.line)
            bottomAnchored = false
        }
        hasLineNumber && cue.line >= 0f -> {
            // Each numbered line is roughly a twentieth of the height.
            verticalBias = fractionToBias((cue.line / 20f).coerceIn(0f, 1f))
            bottomAnchored = false
        }
        else -> {
            verticalBias = 1f
            bottomAnchored = true
        }
    }
    val widthFraction = if (cue.size != Cue.DIMEN_UNSET)
        cue.size.coerceIn(0.1f, 1f) else 0.92f
    val textAlign = when (cue.textAlignment) {
        Layout.Alignment.ALIGN_NORMAL -> TextAlign.Start
        Layout.Alignment.ALIGN_OPPOSITE -> TextAlign.End
        else -> TextAlign.Center
    }
    return CuePlacement(
        alignment = BiasAlignment(horizontalBias, verticalBias),
        widthFraction = widthFraction,
        textAlign = textAlign,
        bottomAnchored = bottomAnchored
    )
}

/** Viewport fraction (0 = start edge, 1 = end edge) to bias (-1..1). */
internal fun fractionToBias(fraction: Float): Float =
    (fraction.coerceIn(0f, 1f) * 2f - 1f)
