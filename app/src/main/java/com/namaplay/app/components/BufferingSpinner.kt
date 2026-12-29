package com.namaplay.app.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.pow
import com.namaplay.app.ui.theme.NamaMotion

/**
 * Round 51, item 1 — the centre-of-player buffering spinner Jason
 * asked for («یک آیکون چرخان مدرن در وسط پخش کننده به هنگام قطع و
 * وصلی ویدیو به خاطر مشکلات اینترنت»).
 *
 * Design, matched to the player's existing centre furniture: a matte
 * dark disc (black 0.38, hairline white 0.12 edge — the same language
 * as the 84dp play/pause disc, the speed pill and the footer buttons,
 * so it reads identically in DEFAULT and both glass modes and over
 * bright frames) with a spinning accent arc on it. The arc is not the
 * stock CircularProgressIndicator: it is a ~270° ring whose tail
 * tapers in both alpha and stroke width into the track, with a fully
 * opaque rounded head, rotating smoothly and continuously (linear,
 * one turn per [ROTATION_MS]) in the user's seek-bar colour — the
 * colour the old retrying bar used. No gradient sheen, no highlight
 * (standing glass rule); the only gradient is the arc's own fade.
 *
 * Round 129: sized so the arc ring clears the 84dp play/pause disc
 * (ring inner edge 85.2dp across, matte disc 102dp, box 112dp):
 * the spinner sits UNDER the controls in z-order, so while the
 * controls are up (a stall pops them) the pause button stays visible
 * and tappable inside the spinning ring, and while they are hidden
 * (double-tap-seek rebuffer, initial load with controls faded) the
 * ring spins around an empty centre. Purely visual: no pointer input
 * at all, so taps pass straight through to the player's gesture
 * detectors and the play button, and nothing here is focusable, so TV
 * focus is untouched.
 *
 * Anti-flicker: the spinner only appears once [visible] has held for
 * [SHOW_DELAY_MS], so a sub-300ms rebuffer (a quick seek, a momentary
 * dip) never flashes it; hiding is immediate (a 150ms fade) the
 * moment playback resumes, so it never lingers over moving video.
 */

/** How long buffering must last before the spinner appears. */
const val BUFFERING_SPINNER_SHOW_DELAY_MS: Long = 300L

/** Round 129 spinner geometry, matched to the 84dp centre disc. */
const val BUFFERING_SPINNER_BOX_DP: Int = 112
const val BUFFERING_SPINNER_DISC_RADIUS_DP: Int = 51
const val BUFFERING_SPINNER_RING_RADIUS_DP: Int = 45

/** One full turn of the arc. */
private const val ROTATION_MS: Int = 900

/** Arc length in degrees; the remaining quarter is the open gap. */
private const val ARC_SWEEP_DEGREES: Float = 270f

/** Segments the tapered arc is drawn in (overlap hides the joints). */
private const val ARC_SEGMENTS: Int = 48

/**
 * Whether the centre spinner should be up: while the player is
 * buffering (initial load, network stall, seek rebuffer) or while an
 * automatic retry is in flight (the retry wait + re-prepare is the
 * same قطع و وصلی to the viewer, and the spinner replaces the old
 * footer retrying bar). A terminal error (not retrying) shows the
 * error panel instead, never the spinner.
 */
fun shouldShowBufferingSpinner(
    isBuffering: Boolean,
    isRetrying: Boolean,
    hasPlayerError: Boolean
): Boolean = isRetrying || (isBuffering && !hasPlayerError)

/**
 * Alpha of the arc at [fraction] along it (0 = tail tip, 1 = head).
 * Eased so most of the tail stays faint and the head reads solid.
 */
fun bufferingArcAlpha(fraction: Float): Float =
    fraction.coerceIn(0f, 1f).toDouble().pow(1.6).toFloat()

/**
 * Stroke width (dp) of the arc at [fraction] along it: a slim tail
 * swelling to the full head width, which is what makes the ring read
 * as a comet rather than a stock progress arc.
 */
fun bufferingArcStrokeDp(fraction: Float): Float =
    2.0f + 2.8f * fraction.coerceIn(0f, 1f)

@Composable
fun BufferingSpinner(
    visible: Boolean,
    accentColor: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    // Anti-flicker gate: appear only after buffering has held for
    // BUFFERING_SPINNER_SHOW_DELAY_MS; disappear at once on resume.
    // A visible flip mid-delay cancels the pending appearance.
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) {
            delay(BUFFERING_SPINNER_SHOW_DELAY_MS)
            shown = true
        } else {
            shown = false
        }
    }
    AnimatedVisibility(
        visible = shown,
        // Round 63: spring fade+scale (critically damped).
        enter = fadeIn(animationSpec = NamaMotion.fadeSpring()) +
            scaleIn(animationSpec = NamaMotion.enter(duration = NamaMotion.Exit),
                initialScale = 0.9f),
        exit = fadeOut(animationSpec = NamaMotion.fadeOutSpring()) +
            scaleOut(animationSpec = NamaMotion.exit(),
                targetScale = 0.92f),
        modifier = modifier
    ) {
        val transition = rememberInfiniteTransition(label = "bufferingSpinner")
        val rotation by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = ROTATION_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "bufferingSpinnerRotation"
        )
        Box(
            modifier = Modifier
                .size(BUFFERING_SPINNER_BOX_DP.dp)
                .semantics {
                    if (contentDescription != null) {
                        this.contentDescription = contentDescription
                    }
                    progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                }
        ) {
            Canvas(modifier = Modifier.size(BUFFERING_SPINNER_BOX_DP.dp)) {
                val centre = Offset(size.width / 2f, size.height / 2f)
                // Matte disc + hairline edge (play-disc language).
                drawCircle(
                    color = Color.Black.copy(alpha = 0.38f),
                    radius = BUFFERING_SPINNER_DISC_RADIUS_DP.dp.toPx(),
                    center = centre
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.12f),
                    radius = BUFFERING_SPINNER_DISC_RADIUS_DP.dp.toPx(),
                    center = centre,
                    style = Stroke(width = 1.dp.toPx())
                )
                // Faint full track ring under the arc, so the gap
                // quarter still reads as part of the ring.
                val ringRadius = BUFFERING_SPINNER_RING_RADIUS_DP.dp.toPx()
                val arcTopLeft = Offset(centre.x - ringRadius, centre.y - ringRadius)
                val arcSize = Size(ringRadius * 2f, ringRadius * 2f)
                drawArc(
                    color = Color.White.copy(alpha = 0.14f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 4.8.dp.toPx(), cap = StrokeCap.Round)
                )
                // Tapered accent arc: head at the rotation angle,
                // tail trailing behind it (counter-clockwise), each
                // segment slightly overlapping the next so the taper
                // is continuous. Drawn tail-first so the head's round
                // cap sits on top.
                val segmentSweep = ARC_SWEEP_DEGREES / ARC_SEGMENTS
                for (segment in 0 until ARC_SEGMENTS) {
                    val fraction = (segment + 1).toFloat() / ARC_SEGMENTS
                    val segmentStart =
                        rotation - ARC_SWEEP_DEGREES + segment * segmentSweep
                    drawArc(
                        color = accentColor.copy(alpha = bufferingArcAlpha(fraction)),
                        startAngle = segmentStart,
                        sweepAngle = segmentSweep + 1.5f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(
                            width = bufferingArcStrokeDp(fraction).dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    )
                }
            }
        }
    }
}
