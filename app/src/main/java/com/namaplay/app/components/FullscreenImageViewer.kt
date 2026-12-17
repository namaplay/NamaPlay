package com.namaplay.app.components

import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import coil.Coil
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.namaplay.app.R
import com.namaplay.app.navigation.tvDialogInitialFocus
import com.namaplay.app.ui.theme.GlassAlertDialog
import com.namaplay.app.ui.theme.LocalVisualStyle
import com.namaplay.app.ui.theme.VisualStyle
import com.namaplay.app.ui.theme.glassBorder
import com.namaplay.app.ui.theme.CustomBackgroundLayer
import com.namaplay.app.ui.theme.glassDialogColor
import com.namaplay.app.utils.CacheUtils
import com.namaplay.app.utils.CustomBackgroundSettings
import com.namaplay.app.utils.DownloadUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.PosterAmbientBlur
import com.namaplay.app.utils.PosterAmbientCache
import com.namaplay.app.utils.PosterAmbientColor
import com.namaplay.app.utils.PosterDownloadQuality
import com.namaplay.app.utils.PosterSwipeDismiss
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.sign

/**
 * Full-screen image viewer used by the movie/series detail posters.
 * Pinch to zoom (1x–4x) with panning while zoomed, double-tap to toggle
 * 1x/2.5x, tap to close (only when not zoomed — while zoomed a tap does
 * nothing so panning never closes the viewer by accident), an X button,
 * and the system Back button. Three action buttons sit at the top:
 * "Download", "Copy link" and "Share" for the shown image — Share sends
 * the image file itself via the share sheet (DownloadUtils.shareImage),
 * not just the URL. The tap detector sits on the outer Box while the
 * pinch detector is on the image itself: a pure tap crosses no touch
 * slop, so the pinch detector consumes nothing and the tap reaches the
 * Box; a pinch/drag is consumed by the image and never becomes a tap.
 * The top buttons consume their own taps, so tapping one never closes
 * the viewer.
 *
 * Round 51, item 4: the bars above/below the poster are no longer plain
 * black — they take a darkened tone of the poster's own dominant colour
 * (PosterAmbientColor), as a vertical gradient that is darkest at the
 * screen edges (behind the white toolbar) and rises to the poster tone
 * where it meets the poster. The poster image itself is untouched. The
 * colour is extracted off the main thread from a 96px Coil decode of the
 * same URL (normally a disk-cache hit — the details poster already loaded
 * it), cached per URL, and faded in over 600ms; until it arrives, and if
 * extraction fails for any reason, the background is the old plain black.
 *
 * Round 52, item 1: Jason asked for the background to become properly
 * ambient and modern. The same 96px decode is now also heavily blurred,
 * saturation-lifted and darkened (PosterAmbientBlur) and stretched over
 * the whole screen behind the sharp poster, under a soft dark veil that
 * is strongest at the edges — light spilling from the artwork itself,
 * with the artwork's own colour layout, instead of one flat tone. The
 * round-51 gradient stays underneath as the loading/failure fallback,
 * and the blurred layer fades in over it. Pre-blurring a tiny bitmap
 * (instead of a RenderEffect blur) keeps it smooth on every API level
 * and free of jank.
 *
 * Round 52, item 2: swipe to exit. Dragging vertically — top-to-bottom
 * or bottom-to-top, Jason confirmed both — pulls the poster with the
 * finger while the ambient background and toolbar fade and the poster
 * shrinks slightly; releasing past the threshold (or flicking) flies it
 * off and closes, releasing early springs back. The detector observes
 * in the Initial pointer pass and only engages (and starts consuming)
 * for a predominantly vertical drag while not zoomed, so pinch zoom,
 * panning while zoomed, double-tap, tap-to-close and the toolbar
 * buttons are all untouched; a second finger landing mid-drag cancels
 * it and hands the gesture to pinch. TV has no touch: Back and the X
 * button exit exactly as before.
 *
 * Round 52, item 3: download quality. The shown poster is a
 * thumbnail (<=480x720); the server also holds the original file
 * (PosterDownloadQuality has the live-server evidence). Tapping
 * دانلود probes both real sizes and offers «کیفیت اصلی» vs «حجم
 * کمتر» only when the original is genuinely bigger — when both are
 * the same file it downloads directly, never presenting a fake
 * choice.
 *
 * Round 53, item 3: a finished poster download is announced
 * («پوستر دانلود شد» toast, honest failure toast too) — see
 * DownloadUtils.downloadImage, which listens for the DownloadManager
 * completion of exactly the download it enqueued.
 *
 * Round 53, item 4: اشتراک and کپی offer the same real quality
 * choice as دانلود, through the same probe and the same picker
 * dialog. Copy puts the chosen quality's link on the clipboard;
 * share sends the chosen quality's image file (the existing share
 * mechanism — original quality shares the exact original bytes).
 * Identical files act directly with no picker; a failed probe shows
 * both rows without the unknown sizes, exactly like download.
 */
@Composable
fun FullscreenImageViewer(
    imageUrl: String,
    title: String,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    var isSharing by remember { mutableStateOf(false) }
    // Poster quality (round 52, item 3; extended to share/copy in
    // round 53, item 4): the shown image is a thumbnail (<=480x720)
    // and the server also holds the original file
    // (PosterDownloadQuality). Tapping دانلود, اشتراک or کپی probes
    // both sizes; the picker only appears when the original is
    // genuinely bigger (or the probe failed), so identical files
    // never present a fake choice — the action just runs on the
    // shown image. One shared probe + picker serves all three
    // actions; only the dialog title and the final action differ.
    val originalImageUrl = remember(imageUrl) {
        PosterDownloadQuality.originalUrlFor(imageUrl)
    }
    var showQualityDialog by remember { mutableStateOf(false) }
    var qualityProbe by remember { mutableStateOf<QualityProbe>(QualityProbe.Probing) }
    var pendingAction by remember { mutableStateOf(PosterAction.DOWNLOAD) }
    fun downloadPoster(url: String, original: Boolean) {
        // Enqueue feedback now; completion/failure is announced by
        // DownloadUtils when DownloadManager actually finishes
        // (round 53, item 3).
        val downloaded = DownloadUtils.downloadImage(
            context,
            url,
            PosterDownloadQuality.downloadFileName(url, original)
        )
        Toast.makeText(
            context,
            context.getString(
                if (downloaded) R.string.image_downloading
                else R.string.image_download_failed
            ),
            Toast.LENGTH_SHORT
        ).show()
    }
    fun sharePoster(url: String, original: Boolean) {
        if (isSharing) return
        isSharing = true
        scope.launch {
            // Share sends the image file itself (round 13); original
            // quality shares the exact original bytes under a
            // `-original` name, smaller quality the shown thumbnail
            // exactly as before (round 53, item 4).
            val shared = DownloadUtils.shareImage(
                context,
                url,
                preferRawDownload = original,
                fileName = PosterDownloadQuality.downloadFileName(url, original)
            )
            isSharing = false
            if (!shared) {
                Toast.makeText(
                    context,
                    context.getString(R.string.image_share_failed),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    fun performPosterAction(action: PosterAction, url: String, original: Boolean) {
        when (action) {
            PosterAction.DOWNLOAD -> downloadPoster(url, original)
            // Copy puts the chosen quality's link on the clipboard
            // (copyToClipboard toasts «پیوند کپی شد» itself).
            PosterAction.COPY -> DownloadUtils.copyToClipboard(context, url)
            PosterAction.SHARE -> sharePoster(url, original)
        }
    }
    fun startPosterAction(action: PosterAction) {
        if (action == PosterAction.SHARE && isSharing) return
        val originalUrl = originalImageUrl
        if (originalUrl == null) {
            // No second quality exists for this URL.
            performPosterAction(action, imageUrl, original = false)
            return
        }
        pendingAction = action
        qualityProbe = QualityProbe.Probing
        showQualityDialog = true
        scope.launch {
            val (originalBytes, thumbBytes) =
                withContext(Dispatchers.IO) {
                    probeContentLength(originalUrl) to
                        probeContentLength(imageUrl)
                }
            // Picker dismissed while probing: the user changed their
            // mind, so do not fire the action behind their back.
            if (!showQualityDialog) return@launch
            if (!PosterDownloadQuality.shouldOfferQualityChoice(
                    originalBytes, thumbBytes
                )
            ) {
                // Same file both ways (small source artwork): no
                // choice to offer, act on the shown image directly.
                showQualityDialog = false
                performPosterAction(action, imageUrl, original = false)
            } else {
                qualityProbe = QualityProbe.Options(
                    originalBytes = originalBytes,
                    thumbBytes = thumbBytes
                )
            }
        }
    }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(1f, 4f)
        offset = if (scale > 1f) offset + panChange else Offset.Zero
    }
    // Swipe-to-dismiss state (round 52, item 2): signed vertical drag
    // offset in px, driven by the gesture detector below and animated
    // on release (spring back, or fly off-screen then close).
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var releaseJob by remember { mutableStateOf<Job?>(null) }
    var isDismissing by remember { mutableStateOf(false) }
    var containerHeightPx by remember { mutableFloatStateOf(0f) }
    // Ambient background (rounds 51+52). Seeded from the per-URL caches
    // so a reopened poster is coloured immediately; otherwise extracted
    // once below and faded in. Null = plain black / no blur layer,
    // which is also the permanent fallback if extraction fails.
    var ambientTones by remember(imageUrl) {
        mutableStateOf(PosterAmbientCache.get(imageUrl))
    }
    var ambientBitmap by remember(imageUrl) {
        mutableStateOf(PosterAmbientBitmapCache.get(imageUrl))
    }
    // Round 75, item 6: while a custom background image is on it
    // replaces the poster ambient background (drawn below instead,
    // extraction skipped); removing the image restores ambient.
    remember(context) { CustomBackgroundSettings.ensureLoaded(context) }
    val customBackgroundActive = CustomBackgroundSettings.isActive
    LaunchedEffect(imageUrl, customBackgroundActive) {
        if (customBackgroundActive) return@LaunchedEffect
        if (ambientTones != null && ambientBitmap != null) return@LaunchedEffect
        val extracted = withContext(Dispatchers.Default) {
            extractAmbient(context, imageUrl)
        }
        if (extracted != null) {
            extracted.tones?.let {
                PosterAmbientCache.put(imageUrl, it)
                ambientTones = it
            }
            extracted.bitmap?.let {
                PosterAmbientBitmapCache.put(imageUrl, it)
                ambientBitmap = it
            }
        }
    }
    val edgeColor by animateColorAsState(
        targetValue = ambientTones?.let { Color(it.edgeArgb) } ?: Color.Black,
        animationSpec = tween(durationMillis = 600),
        label = "posterAmbientEdge"
    )
    val nearColor by animateColorAsState(
        targetValue = ambientTones?.let { Color(it.nearArgb) } ?: Color.Black,
        animationSpec = tween(durationMillis = 600),
        label = "posterAmbientNear"
    )
    val ambientAlpha by animateFloatAsState(
        targetValue = if (ambientBitmap != null) 1f else 0f,
        animationSpec = tween(durationMillis = 600),
        label = "posterAmbientBlur"
    )
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onClose)
        Box(
            modifier = Modifier.fillMaxSize()
                .onSizeChanged { containerHeightPx = it.height.toFloat() }
                // Swipe-to-dismiss detector (round 52, item 2). Initial
                // pass so it sees every event before the image's pinch
                // detector and the tap detector; it consumes nothing
                // until a vertical drag actually engages, so taps,
                // double-taps, pinches and button clicks pass through
                // exactly as before.
                .pointerInput(Unit) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitPointerEventScope {
                        while (true) {
                            val downEvent = awaitPointerEvent(PointerEventPass.Initial)
                            val down = downEvent.changes
                                .firstOrNull { it.changedToDown() } ?: continue
                            if (isDismissing || scale > 1f) continue
                            val pointerId = down.id
                            val start = down.position
                            val velocityTracker = VelocityTracker()
                            velocityTracker.addPosition(down.uptimeMillis, down.position)
                            var engaged = false
                            var engageDy = 0f
                            var aborted = false
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.size > 1) {
                                    // Second finger: pinch owns the
                                    // gesture. Cancel any dismiss drag.
                                    aborted = true
                                    break
                                }
                                val change = event.changes
                                    .firstOrNull { it.id == pointerId } ?: break
                                if (!change.pressed) {
                                    if (engaged) {
                                        val velocityY =
                                            velocityTracker.calculateVelocity().y
                                        if (PosterSwipeDismiss.shouldDismiss(
                                                dragOffsetY, velocityY, density
                                            )
                                        ) {
                                            isDismissing = true
                                            val direction = sign(dragOffsetY)
                                                .takeIf { it != 0f }
                                                ?: sign(velocityY).takeIf { it != 0f }
                                                ?: 1f
                                            val target = direction *
                                                maxOf(containerHeightPx, 1f)
                                            releaseJob?.cancel()
                                            releaseJob = scope.launch {
                                                animate(
                                                    dragOffsetY, target,
                                                    animationSpec = tween(
                                                        durationMillis = 220
                                                    )
                                                ) { value, _ -> dragOffsetY = value }
                                                onClose()
                                            }
                                        } else {
                                            releaseJob?.cancel()
                                            releaseJob = scope.launch {
                                                animate(
                                                    dragOffsetY, 0f,
                                                    animationSpec = spring(
                                                        dampingRatio = 0.8f,
                                                        stiffness = 350f
                                                    )
                                                ) { value, _ -> dragOffsetY = value }
                                            }
                                        }
                                    }
                                    break
                                }
                                velocityTracker.addPosition(
                                    change.uptimeMillis, change.position
                                )
                                val dx = change.position.x - start.x
                                val dy = change.position.y - start.y
                                if (!engaged) {
                                    if (scale > 1f) {
                                        aborted = true
                                        break
                                    }
                                    if (abs(dy) > touchSlop &&
                                        PosterSwipeDismiss.isVerticalSwipe(dx, dy)
                                    ) {
                                        engaged = true
                                        engageDy = dy
                                        releaseJob?.cancel()
                                    } else if (abs(dx) > touchSlop &&
                                        !PosterSwipeDismiss.isVerticalSwipe(dx, dy)
                                    ) {
                                        // Horizontal-dominant: never ours.
                                        aborted = true
                                        break
                                    }
                                }
                                if (engaged) {
                                    change.consume()
                                    // Follow the finger from the engage
                                    // point, so crossing the slop does
                                    // not make the poster jump. Writing
                                    // the state directly (the pointer
                                    // scope is restricted, so no
                                    // Animatable here); any release
                                    // animation still running is
                                    // cancelled at engage time below.
                                    dragOffsetY = dy - engageDy
                                }
                            }
                            if (aborted && engaged) {
                                releaseJob?.cancel()
                                releaseJob = scope.launch {
                                    animate(
                                        dragOffsetY, 0f,
                                        animationSpec = spring(
                                            dampingRatio = 0.8f, stiffness = 350f
                                        )
                                    ) { value, _ -> dragOffsetY = value }
                                }
                            }
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { if (scale <= 1f && !isDismissing) onClose() },
                        onDoubleTap = {
                            if (!isDismissing) {
                                scale = if (scale > 1f) 1f else 2.5f
                                offset = Offset.Zero
                            }
                        }
                    )
                }
        ) {
            // Base layer: round-51 dominant-colour gradient (black
            // until extracted). Fades out as the poster is swiped away,
            // revealing the dimmed details screen behind the dialog.
            Box(
                modifier = Modifier.fillMaxSize()
                    .graphicsLayer {
                        alpha = PosterSwipeDismiss.backgroundAlpha(
                            dragOffsetY, density
                        )
                    }
                    .background(
                        // Stops mirror PosterAmbientColor.gradientStops,
                        // with the animated colours substituted for the
                        // raw ARGB tones.
                        Brush.verticalGradient(
                            0f to edgeColor,
                            0.5f to nearColor,
                            1f to edgeColor
                        )
                    )
            )
            // Round 75, item 6: custom background image instead of
            // the ambient layers, dimmed at least half so the white
            // toolbar stays readable over any photo.
            if (customBackgroundActive) {
                Box(
                    modifier = Modifier.fillMaxSize()
                        .graphicsLayer {
                            alpha = PosterSwipeDismiss.backgroundAlpha(
                                dragOffsetY, density
                            )
                        }
                ) {
                    CustomBackgroundLayer(
                        scrimColor = Color.Black,
                        minDimPercent = 50
                    )
                }
            }
            // Ambient glow layer (round 52, item 1): the poster itself,
            // pre-blurred and darkened, filling the screen. Scaled up
            // slightly so the blur's edge falloff never shows.
            if (!customBackgroundActive) ambientBitmap?.let { bitmap ->
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.15f
                            scaleY = 1.15f
                            alpha = ambientAlpha *
                                PosterSwipeDismiss.backgroundAlpha(
                                    dragOffsetY, density
                                )
                        }
                )
                // Veil: strongest at the screen edges (behind the
                // toolbar), lightest where it meets the poster, so
                // the glow reads as light spilling from the artwork
                // while white toolbar text stays readable even over
                // a very light poster.
                Box(
                    modifier = Modifier.fillMaxSize()
                        .graphicsLayer {
                            alpha = ambientAlpha *
                                PosterSwipeDismiss.backgroundAlpha(
                                    dragOffsetY, density
                                )
                        }
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.50f),
                                0.5f to Color.Black.copy(alpha = 0.18f),
                                1f to Color.Black.copy(alpha = 0.50f)
                            )
                        )
                )
            }
            AsyncImage(
                model = imageUrl,
                contentDescription = title,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
                    .graphicsLayer {
                        val dismissScale = PosterSwipeDismiss.posterScale(
                            dragOffsetY, density
                        )
                        scaleX = scale * dismissScale
                        scaleY = scale * dismissScale
                        translationX = offset.x
                        translationY = offset.y + dragOffsetY
                    }
                    .transformable(transformState)
            )
            // Download / copy-link / share actions at the top (round 5):
            // the old poster long-press Image Options dialog is gone, so
            // the viewer itself is where these actions live now.
            // Single full-width top bar (round 6, extended round 13):
            // the old layout was two separate overlays — an unconstrained
            // TopStart row for the actions and a TopEnd X — so in English
            // the row grew right under the X ("Copy Image URL" ran into
            // it). Now one Row owns the whole width: the X has its own
            // fixed 48dp slot at the layout-direction end, and the three
            // action buttons share the remaining width equally (weight
            // 1f each), shrinking with an ellipsis instead of ever
            // overlapping the X.
            //
            // Layout math, narrowest phone (360dp):
            //   row width after outer padding: 360 - 2*8 = 344dp
            //   X slot + gaps: 48 + 3*6 = 66dp
            //   buttons share: 344 - 66 = 278dp -> ~92.7dp each
            //   text budget per button: 92.7 - 2*6 padding - 16 icon
            //     - 4 gap = 60.7dp at 12sp (~9 Latin chars, ~6 Persian
            //     chars). That is why the labels are short on purpose:
            //     EN "Download" (8) / "Copy link" (9) / "Share" (5) and
            //     FA "دانلود" (6) / "کپی" (3) / "اشتراک" (6) all fit;
            //     the old full labels ("Download image" / "Copy Image
            //     URL" / "کپی پیوند تصویر") would ellipsize hard at
            //     three-across. At larger app font scales the weights
            //     shrink all three buttons the same way and the X stays
            //     put. In RTL the Row mirrors, so the X stays at the end
            //     (top-left) and the actions start from the right.
            //
            // Round 58, item 6: in the glass styles the four buttons
            // are matte frosted glass like the other glass surfaces
            // (glassDialogColor fill — the 0.68-floor dialog/menus
            // level, not the 0.36 card / 0.55 pill floors, because
            // these sit directly over an arbitrary poster with no
            // scrim or backdrop: at 0.68 dark-glass white text over a
            // pure-white poster is still ~4.3:1 and light-glass dark
            // text over a pure-black poster stays high-contrast;
            // glassBorder's plain faint 1dp edge, no highlight/sheen)
            // with onSurface icon/label. DEFAULT is unchanged: the
            // black 0.5 pill with white content (glassBorder is a
            // no-op there). The quality picker already is a
            // GlassAlertDialog, so it needed no change.
            val glassButtons = LocalVisualStyle.current != VisualStyle.DEFAULT
            val posterButtonFill = if (glassButtons) glassDialogColor()
                else Color.Black.copy(alpha = 0.5f)
            val posterButtonContent = if (glassButtons)
                MaterialTheme.colorScheme.onSurface else Color.White
            Row(
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth()
                    .graphicsLayer {
                        alpha = PosterSwipeDismiss.backgroundAlpha(
                            dragOffsetY, density
                        )
                    }
                    .padding(horizontal = 8.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { startPosterAction(PosterAction.DOWNLOAD) },
                    modifier = Modifier.weight(1f)
                        .tvDialogInitialFocus().tvFocusBorder(RoundedCornerShape(20.dp))
                        .background(posterButtonFill, RoundedCornerShape(20.dp))
                        .glassBorder(RoundedCornerShape(20.dp)),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                ) {
                    Icon(
                        Icons.Default.Download,
                        contentDescription = null,
                        tint = posterButtonContent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        stringResource(R.string.image_download_short),
                        color = posterButtonContent,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
                TextButton(
                    // Copy the chosen quality's link (round 53, item 4):
                    // same probe/picker as download.
                    onClick = { startPosterAction(PosterAction.COPY) },
                    modifier = Modifier.weight(1f)
                        .tvFocusBorder(RoundedCornerShape(20.dp))
                        .background(posterButtonFill, RoundedCornerShape(20.dp))
                        .glassBorder(RoundedCornerShape(20.dp)),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                ) {
                    Icon(
                        Icons.Default.ContentCopy,
                        contentDescription = null,
                        tint = posterButtonContent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        stringResource(R.string.copy_image_url_short),
                        color = posterButtonContent,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
                TextButton(
                    // Share the image file itself (round 13), of the
                    // quality picked in the shared picker (round 53,
                    // item 4). The share prepares a cache file first
                    // (Coil cache / raw download for original quality),
                    // so it is async: the button is disabled while a
                    // share is in flight, and a failure only shows a
                    // toast — never a crash, never an empty share.
                    onClick = { startPosterAction(PosterAction.SHARE) },
                    enabled = !isSharing,
                    modifier = Modifier.weight(1f)
                        .tvFocusBorder(RoundedCornerShape(20.dp))
                        .background(posterButtonFill, RoundedCornerShape(20.dp))
                        .glassBorder(RoundedCornerShape(20.dp)),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                ) {
                    Icon(
                        Icons.Default.Share,
                        contentDescription = null,
                        tint = posterButtonContent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        stringResource(R.string.image_share),
                        color = posterButtonContent,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(48.dp)
                        .tvFocusBorder(CircleShape)
                        .background(posterButtonFill, CircleShape)
                        .glassBorder(CircleShape)
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = posterButtonContent
                    )
                }
            }
        }
        // Quality picker (round 52, item 3 for download; round 53,
        // item 4 extends the same dialog to share and copy). Only
        // reachable when an original file genuinely exists beside the
        // shown thumbnail; sizes are the real probed Content-Lengths.
        if (showQualityDialog && originalImageUrl != null) {
            val language = LanguageUtils.getSavedLanguage(context)
            GlassAlertDialog(
                onDismissRequest = { showQualityDialog = false },
                title = {
                    Text(
                        stringResource(
                            when (pendingAction) {
                                PosterAction.DOWNLOAD ->
                                    R.string.select_download_quality
                                PosterAction.SHARE ->
                                    R.string.poster_select_share_quality
                                PosterAction.COPY ->
                                    R.string.poster_select_copy_quality
                            }
                        )
                    )
                },
                text = {
                    when (val probe = qualityProbe) {
                        QualityProbe.Probing -> Box(
                            modifier = Modifier.fillMaxWidth()
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                        is QualityProbe.Options -> Column {
                            QualityOptionRow(
                                label = stringResource(
                                    R.string.poster_quality_original
                                ),
                                sizeText = probe.originalBytes?.let {
                                    CacheUtils.formatSize(it, language)
                                },
                                onClick = {
                                    showQualityDialog = false
                                    performPosterAction(
                                        pendingAction,
                                        originalImageUrl,
                                        original = true
                                    )
                                }
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            QualityOptionRow(
                                label = stringResource(
                                    R.string.poster_quality_smaller
                                ),
                                sizeText = probe.thumbBytes?.let {
                                    CacheUtils.formatSize(it, language)
                                },
                                onClick = {
                                    showQualityDialog = false
                                    performPosterAction(
                                        pendingAction,
                                        imageUrl,
                                        original = false
                                    )
                                }
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showQualityDialog = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            )
        }
    }
}

/** Poster viewer action waiting on / using the quality choice. */
private enum class PosterAction { DOWNLOAD, COPY, SHARE }

/** Quality probe state for the poster viewer dialog. */
private sealed interface QualityProbe {
    data object Probing : QualityProbe
    data class Options(val originalBytes: Long?, val thumbBytes: Long?) : QualityProbe
}

/** One whole-row quality choice: name at the start, real size at the end. */
@Composable
private fun QualityOptionRow(
    label: String,
    sizeText: String?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        if (sizeText != null) {
            Text(
                text = sizeText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private val probeClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()
}

/**
 * Real file size of [url] via a HEAD request, or null when the server
 * does not answer with a Content-Length. Runs on the caller's IO
 * dispatcher.
 */
private fun probeContentLength(url: String): Long? {
    return try {
        val request = Request.Builder().url(url).head().build()
        probeClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            response.header("Content-Length")?.toLongOrNull()
                ?.takeIf { it > 0 }
        }
    } catch (e: Exception) {
        null
    }
}

/** Ambient extraction result: gradient tones and/or blurred bitmap. */
private class ExtractedAmbient(
    val tones: PosterAmbientColor.Tones?,
    val bitmap: Bitmap?
)

/**
 * Tiny per-poster-URL cache of blurred ambient bitmaps (each at most
 * ~96px on its long side, so a few dozen cost almost nothing), so
 * reopening the same poster shows the glow immediately. Bounded;
 * oldest entries drop out.
 */
private object PosterAmbientBitmapCache {
    private const val MAX_ENTRIES = 24

    private val entries = object : LinkedHashMap<String, Bitmap>(
        MAX_ENTRIES, 0.75f, true
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, Bitmap>?
        ): Boolean = size > MAX_ENTRIES
    }

    @Synchronized
    fun get(url: String): Bitmap? = entries[url]

    @Synchronized
    fun put(url: String, bitmap: Bitmap) {
        entries[url] = bitmap
    }
}

/**
 * Extract the ambient background for [imageUrl] from a tiny software
 * decode of the poster (96px is plenty for a dominant colour and for a
 * heavily blurred glow, and keeps the pixel loops trivial). Runs on the
 * caller's background dispatcher; Coil serves the bytes from its disk
 * cache in the normal case, since the details screen poster already
 * loaded this URL. Any failure — network, decode, a hardware bitmap
 * that cannot be read, a fully transparent image — returns null (or a
 * partial result) and the viewer simply keeps its plainer background.
 */
private suspend fun extractAmbient(
    context: Context,
    imageUrl: String
): ExtractedAmbient? {
    return try {
        val request = ImageRequest.Builder(context)
            .data(imageUrl)
            .size(96, 96)
            .allowHardware(false)
            .build()
        val result = Coil.imageLoader(context).execute(request)
        val drawable = (result as? SuccessResult)?.drawable ?: return null
        val raw = drawable.toBitmap()
        // A hardware bitmap's pixels cannot be read; copy to software.
        // (allowHardware(false) should already prevent this.)
        val bitmap = if (raw.config == Bitmap.Config.HARDWARE) {
            raw.copy(Bitmap.Config.ARGB_8888, false) ?: return null
        } else {
            raw
        }
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return null
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val tones = PosterAmbientColor.extractDominantArgb(pixels)
            ?.let { PosterAmbientColor.tonesFor(it) }
        val blurred = try {
            val ambient = PosterAmbientBlur.ambientPixels(pixels, width, height)
            Bitmap.createBitmap(ambient, width, height, Bitmap.Config.ARGB_8888)
        } catch (e: Exception) {
            null
        }
        if (tones == null && blurred == null) null
        else ExtractedAmbient(tones, blurred)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }
}
