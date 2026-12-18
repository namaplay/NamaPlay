package com.namaplay.app.components

import android.os.SystemClock
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.namaplay.app.R
import com.namaplay.app.formatTime
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.localizeDigits
import kotlin.math.roundToInt

/** Round 30 — a thicker, clearly visible track with a rounded played
 * portion in the progress colour, a visible buffered portion and an
 * animated circular handle, inside a full-width, invisible 40dp touch
 * target; seek/drag behaviour and labels unchanged.
 *
 * Round 47, item 5 — modernised to match [ModernProgressBar]: a slimmer
 * pill track (4dp at rest, 6dp while scrubbing) inset so the handle is
 * never clipped at either end, a subtle translucent track over a faint
 * dark underlay (readable over bright video in every theme), a lighter
 * buffered segment, an accent-gradient played segment with rounded
 * caps, and a clean white-ringed handle with an accent core that grows
 * with a soft accent halo while scrubbing (handle restyled round 74).
 * Presentation only — the
 * gesture detectors, seek math and TV key handling are untouched.
 *
 * Round 50, item 1 — the bar is always left-to-right, in every UI
 * language: the canvas, pointer mapping and TV left/right keys are
 * physical (left edge = 0, progress grows rightward), so the whole
 * bar is pinned to LTR layout direction. That keeps the scrub
 * bubble's offset tracking the thumb in RTL (Persian) UI too, and
 * matches the footer times (current left, total right).
 *
 * Round 74, item 3 — the handle's white ring is gone: the thumb is a
 * solid disc in the progress colour itself ([color], the user's
 * chosen progress colour — never hardcoded), with a soft translucent
 * outline in that same colour, and slightly larger (see
 * [SEEK_THUMB_REST_RADIUS_DP] / [SEEK_THUMB_DRAGGING_RADIUS_DP]).
 * Scrub behaviour, the time bubble and the LTR row are unchanged,
 * and the canvas stays 40dp so the footer does not grow. */

/** Thumb radius at rest, dp (round 74: 6dp → 7.5dp, i.e. a 15dp disc). */
internal const val SEEK_THUMB_REST_RADIUS_DP = 7.5f

/** Thumb radius while scrubbing, dp (round 74: 8.5dp → 10dp, a 20dp disc). */
internal const val SEEK_THUMB_DRAGGING_RADIUS_DP = 10f
@Composable
fun PlayerSeekBar(
    positionMs: Long,
    bufferedPositionMs: Long,
    durationMs: Long,
    color: Color,
    onSeekStart: () -> Unit,
    onSeekPreview: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekFinished: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    seekStepMs: Long = 10_000L
) {
    val isTv = DeviceUtils.isTv(LocalContext.current)
    val holdSeekThrottle = remember { HoldSeekThrottle() }
    var dragging by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableLongStateOf(0L) }
    val onStart by rememberUpdatedState(onSeekStart)
    val onPreview by rememberUpdatedState(onSeekPreview)
    val onSeek by rememberUpdatedState(onSeekTo)
    val onFinish by rememberUpdatedState(onSeekFinished)
    val canSeek = enabled && durationMs > 0L
    val played = fraction(if (dragging) dragPosition else positionMs, durationMs)
    val buffered = fraction(bufferedPositionMs, durationMs)
    val description = stringResource(R.string.player_progress)

    // A stream can become unseekable (or the overlay can disappear) mid-drag.
    // Always release the player's scrubbing state in that case.
    LaunchedEffect(canSeek) {
        if (!canSeek && dragging) {
            dragging = false
            onFinish()
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            if (dragging) {
                dragging = false
                onFinish()
            }
        }
    }

    val gestures = if (canSeek) Modifier
        .pointerInput(durationMs) {
            detectDragGestures(
                onDragStart = { offset ->
                    dragging = true
                    dragPosition = seekPosition(offset.x, size.width.toFloat(), durationMs)
                    onStart()
                    onPreview(dragPosition)
                },
                onDrag = { change, _ ->
                    change.consume()
                    dragPosition = seekPosition(change.position.x, size.width.toFloat(), durationMs)
                    onPreview(dragPosition)
                },
                onDragEnd = {
                    if (dragging) {
                        dragging = false
                        onSeek(dragPosition)
                        onFinish()
                    }
                },
                onDragCancel = {
                    if (dragging) {
                        dragging = false
                        onFinish()
                    }
                }
            )
        }
        .pointerInput(durationMs) {
            detectTapGestures(onTap = { offset ->
                onStart()
                onSeek(seekPosition(offset.x, size.width.toFloat(), durationMs))
                onFinish()
            })
        }
    else Modifier

    // TV: the track itself is a focus target. Left/right seek by the configured
    // step; up/down can still leave it for the other player controls. Phone
    // gestures and accessibility setProgress keep their original behavior.
    val dpad = if (isTv && canSeek) Modifier
        .tvFocusBorder(RoundedCornerShape(12.dp))
        .onKeyEvent { event ->
            val native = event.nativeKeyEvent
            val forward = when (native.keyCode) {
                AndroidKeyEvent.KEYCODE_DPAD_LEFT, AndroidKeyEvent.KEYCODE_MEDIA_REWIND -> false
                AndroidKeyEvent.KEYCODE_DPAD_RIGHT, AndroidKeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> true
                else -> null
            }
            when {
                forward == null -> false
                event.type == KeyEventType.KeyUp -> {
                    holdSeekThrottle.reset(native.keyCode)
                    true
                }
                event.type == KeyEventType.KeyDown -> {
                    if (holdSeekThrottle.shouldSeek(native.keyCode, native.repeatCount,
                            SystemClock.uptimeMillis())) {
                        onStart()
                        onSeek(steppedSeekPosition(positionMs, durationMs,
                            holdSeekStep(seekStepMs, native.repeatCount), forward))
                        onFinish()
                    }
                    true
                }
                else -> false
            }
        }
        .focusable()
    else Modifier

    // The bubble floats above the bar while dragging; true frame thumbnails
    // are not feasible (no thumbnail track, remote HLS), so the target
    // timestamp is the preview.
    var barWidthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    // The track thickens and the handle grows while scrubbing and
    // settles back at rest — pure presentation, drag math untouched.
    // Round 86, item 2: short tween, not spring(): spring overshoot
    // made the thumb/track bounce while scrubbing.
    val trackWidthPx by animateFloatAsState(
        targetValue = with(density) { (if (dragging) 6.dp else 4.dp).toPx() },
        animationSpec = tween(durationMillis = 120), label = "seekTrackWidth"
    )
    val thumbRadiusPx by animateFloatAsState(
        targetValue = with(density) {
            (if (dragging) SEEK_THUMB_DRAGGING_RADIUS_DP else SEEK_THUMB_REST_RADIUS_DP).dp.toPx()
        },
        animationSpec = tween(durationMillis = 120), label = "seekThumbRadius"
    )
    // Round 50, item 1: pin LTR (see class doc) so the bubble offset
    // and any start/end alignment stay physical-left based in RTL UI.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .onSizeChanged { barWidthPx = it.width }
                .then(dpad)
                .semantics {
                    contentDescription = description
                    progressBarRangeInfo = ProgressBarRangeInfo(played, 0f..1f)
                    if (canSeek) setProgress { value ->
                        onStart()
                        onSeek((value.coerceIn(0f, 1f).toDouble() * durationMs.toDouble()).toLong())
                        onFinish()
                        true
                    }
                }
                .then(gestures)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
            ) {
                val center = size.height / 2f
                // Inset the track by the handle + halo so neither is clipped
                // at 0% / 100%; seek mapping still uses the full width.
                val inset = thumbRadiusPx + 3.dp.toPx()
                val trackStart = inset
                val trackEnd = (size.width - inset).coerceAtLeast(trackStart)
                val trackLength = trackEnd - trackStart
                val playedX = trackStart + trackLength * played
                val bufferedX = trackStart + trackLength * buffered
                // Faint dark underlay first: keeps the translucent track
                // readable over bright video without a heavy outline.
                drawLine(
                    color = Color.Black.copy(alpha = 0.22f),
                    start = Offset(trackStart, center), end = Offset(trackEnd, center),
                    strokeWidth = trackWidthPx + 2.dp.toPx(), cap = StrokeCap.Round
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.28f),
                    start = Offset(trackStart, center), end = Offset(trackEnd, center),
                    strokeWidth = trackWidthPx, cap = StrokeCap.Round
                )
                if (buffered > 0f) drawLine(
                    color = Color.White.copy(alpha = 0.50f),
                    start = Offset(trackStart, center), end = Offset(bufferedX, center),
                    strokeWidth = trackWidthPx, cap = StrokeCap.Round
                )
                if (played > 0f) drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(color, lerp(color, Color.White, 0.28f)),
                        startX = trackStart, endX = trackEnd
                    ),
                    start = Offset(trackStart, center), end = Offset(playedX, center),
                    strokeWidth = trackWidthPx, cap = StrokeCap.Round
                )
                // Handle (round 74, item 3): soft halo while scrubbing,
                // then a solid disc in the progress colour with a soft
                // outline in that same colour — no white ring. [color]
                // is the user's progress colour, so ring, disc and the
                // played segment always match.
                if (dragging) drawCircle(
                    color = color.copy(alpha = 0.30f),
                    radius = thumbRadiusPx + 5.dp.toPx(),
                    center = Offset(playedX, center)
                )
                drawCircle(
                    color = color.copy(alpha = 0.35f),
                    radius = thumbRadiusPx + 1.dp.toPx(),
                    center = Offset(playedX, center)
                )
                drawCircle(
                    color = color,
                    radius = thumbRadiusPx,
                    center = Offset(playedX, center)
                )
            }
            if (dragging && barWidthPx > 0) {
                val bubbleHalfWidthPx = with(density) { 44.dp.toPx() }
                val maxShift = (barWidthPx / 2f - bubbleHalfWidthPx).coerceAtLeast(0f)
                val bubbleX = ((played - 0.5f) * barWidthPx).coerceIn(-maxShift, maxShift).roundToInt()
                val bubbleYOffset = with(density) { 34.dp.toPx() }.roundToInt()
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset { IntOffset(bubbleX, -bubbleYOffset) }
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.85f))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = formatTime(dragPosition).localizeDigits(
                            LanguageUtils.getSavedLanguage(LocalContext.current)
                        ),
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/** Step a seekable track without overflowing or moving outside its duration. */
internal fun steppedSeekPosition(positionMs: Long, durationMs: Long, stepMs: Long,
                                 forward: Boolean): Long {
    val end = durationMs.coerceAtLeast(0L)
    val position = positionMs.coerceIn(0L, end)
    val step = stepMs.coerceIn(0L, end)
    return if (forward) {
        if (end - position <= step) end else position + step
    } else (position - step).coerceAtLeast(0L)
}

private fun fraction(position: Long, duration: Long): Float =
    if (duration > 0L) (position.toDouble() / duration.toDouble()).coerceIn(0.0, 1.0).toFloat() else 0f

/** Map a physical x within the bar to a position: left edge = 0,
 * right edge = [duration], in every UI language (round 50, item 1). */
internal fun seekPosition(x: Float, width: Float, duration: Long): Long =
    if (width > 0f && duration > 0L)
        (x.coerceIn(0f, width).toDouble() / width.toDouble() * duration.toDouble())
            .toLong().coerceIn(0L, duration)
    else 0L
