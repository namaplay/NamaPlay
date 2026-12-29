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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import coil.Coil
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Scale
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
import com.namaplay.app.utils.DownloadImageKind
import com.namaplay.app.utils.DownloadUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.PosterAmbientBlur
import com.namaplay.app.utils.PosterAmbientCache
import com.namaplay.app.utils.PosterAmbientColor
import com.namaplay.app.utils.PosterDownloadQuality
import com.namaplay.app.utils.PosterSwipeDismiss
import com.namaplay.app.utils.SourceSizeProbe
import com.namaplay.app.utils.descriptiveAppUserAgent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.sign
import com.namaplay.app.ui.theme.AppDialog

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
 * Identical files act directly with no picker; a failed probe
 * shows both rows (round 138: with the honest unknown-size
 * text), exactly like download.
 *
 * Round 132, items 3–4: the same viewer also shows a cast/crew
 * person photo (person-header tap, [kind] = CAST_CREW, fed a
 * bounded display thumbnail only on that explicit tap — the
 * card/header themselves stay on the small shared thumbnail,
 * and the original file is never a display URL). Every
 * download/share/copy text then names تصویر دست‌اندرکاران /
 * cast & crew image, never پوستر / poster: the short top-bar
 * buttons (دانلود/کپی/اشتراک — Download/Copy link/Share) are
 * already kind-neutral, and the enqueue toast, share-failure
 * toast, quality-dialog titles, system download title,
 * completion toast, share-chooser title and copy label/toast
 * all branch on [kind] (DownloadUtils). Round 137: download/
 * copy/share offer «حجم کمتر» ([smallerImageUrl], the shared
 * thumbnail) vs «کیفیت بالاتر» ([largerImageUrl], a bounded
 * 960px Wikimedia file or TVMaze's original_untouched — the
 * one place an original may be fetched, only on that
 * explicit choice, with both real sizes probed first). The
 * fullscreen decode itself is sized to the screen (below), so
 * the display file never decodes above screen size either.
 *
 * Round 138, item 1: the quality dialog shows the REAL size
 * of BOTH options for download, copy and share alike. The
 * old local HEAD-only probe sent no User-Agent (cast hosts
 * Wikimedia/TVMaze 403 that) and ran the two probes one
 * after another, so sizes silently vanished. Both options
 * are now probed in parallel through SourceSizeProbe
 * (HEAD, then bounded 1-byte Range), with the descriptive
 * app UA for cast/crew hosts; a size that still cannot be
 * derived reads honestly as «حجم نامشخص» / "Size unknown"
 * instead of disappearing, and the size text is always LTR
 * so "1.2 MB" never reorders inside the Persian dialog.
 */
@Composable
fun FullscreenImageViewer(
    imageUrl: String,
    title: String,
    onClose: () -> Unit,
    kind: DownloadImageKind = DownloadImageKind.POSTER,
    // Round 137 (cast/crew): bounded quality choices beside
    // the shown display image — smaller thumbnail and higher
    // (still bounded) variant. Null = poster behaviour
    // (original derived from the thumbnail-cache URL).
    smallerImageUrl: String? = null,
    largerImageUrl: String? = null
) {
    val isCastCrewImage = kind == DownloadImageKind.CAST_CREW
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
    val originalImageUrl = remember(imageUrl, largerImageUrl) {
        largerImageUrl?.takeIf { it.isNotBlank() }
            ?: PosterDownloadQuality.originalUrlFor(imageUrl)
    }
    val smallerQualityUrl = smallerImageUrl
        ?.takeIf { it.isNotBlank() } ?: imageUrl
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
            PosterDownloadQuality.downloadFileName(url, original),
            kind = kind
        )
        Toast.makeText(
            context,
            context.getString(
                when {
                    downloaded && isCastCrewImage ->
                        R.string.person_image_downloading
                    downloaded -> R.string.image_downloading
                    isCastCrewImage ->
                        R.string.person_image_download_failed
                    else -> R.string.image_download_failed
                }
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
                fileName = PosterDownloadQuality.downloadFileName(url, original),
                kind = kind
            )
            isSharing = false
            if (!shared) {
                Toast.makeText(
                    context,
                    context.getString(
                        if (isCastCrewImage) {
                            R.string.person_image_share_failed
                        } else {
                            R.string.image_share_failed
                        }
                    ),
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
            PosterAction.COPY ->
                DownloadUtils.copyToClipboard(context, url, kind)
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
            // Round 138: both real sizes in parallel via
            // SourceSizeProbe (HEAD + bounded Range fallback,
            // cached, concurrency-bounded). Cast/crew hosts
            // (Wikimedia/TVMaze) get the descriptive app UA
            // they require; posters keep the default UA.
            val probeUserAgent = if (isCastCrewImage) {
                descriptiveAppUserAgent
            } else {
                null
            }
            val (originalBytes, thumbBytes) = coroutineScope {
                val original = async {
                    SourceSizeProbe.exactSize(originalUrl, probeUserAgent)
                }
                val smaller = async {
                    SourceSizeProbe.exactSize(
                        smallerQualityUrl, probeUserAgent
                    )
                }
                original.await() to smaller.await()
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
    // Low-volume audit: the ambient glow needs only a 96px
    // decode, so extract it from the smaller variant when
    // one exists (cast/crew: the 250px/120px thumbnail or
    // TVMaze medium the header already put in Coil's disk
    // cache — a guaranteed cache hit, zero new bytes).
    // Extracting from the display URL instead raced the
    // AsyncImage fetch of that same file at a different
    // decode size, which could download the fullscreen
    // file twice. Posters pass no smaller variant and keep
    // extracting from the shown thumbnail, as before.
    val ambientSourceUrl = smallerImageUrl
        ?.takeIf { it.isNotBlank() } ?: imageUrl
    LaunchedEffect(ambientSourceUrl, customBackgroundActive) {
        if (customBackgroundActive) return@LaunchedEffect
        if (ambientTones != null && ambientBitmap != null) return@LaunchedEffect
        val extracted = withContext(Dispatchers.Default) {
            extractAmbient(context, ambientSourceUrl)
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
    AppDialog(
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
            // Round 132: explicit screen-sized decode (Fit,
            // memory + disk cache on) instead of a bare URL —
            // the bounded display file (cast/crew 330px JPEG /
            // 500px converted / TVMaze medium, poster
            // thumbnail) is never decoded above screen size
            // just to fill the screen. Coil's disk cache
            // stores that bounded file's bytes, keyed by its
            // URL, so a reopen fetches nothing.
            val viewerDensity = LocalDensity.current
            val viewerConfig = LocalConfiguration.current
            val viewerWidthPx = with(viewerDensity) {
                viewerConfig.screenWidthDp.dp.roundToPx()
            }
            val viewerHeightPx = with(viewerDensity) {
                viewerConfig.screenHeightDp.dp.roundToPx()
            }
            val viewerRequest = remember(
                imageUrl, viewerWidthPx, viewerHeightPx
            ) {
                ImageRequest.Builder(context)
                    .data(imageUrl)
                    .size(viewerWidthPx, viewerHeightPx)
                    .scale(Scale.FIT)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .build()
            }
            AsyncImage(
                model = viewerRequest,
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
            // action buttons share the remaining width, never
            // overlapping the X.
            //
            // Round 100: the FA share label was the full
            // «اشتراک‌گذاری» (11 chars) in an equal-weight button, so it
            // ellipsised («اشتراک‌گذا…», Jason's screenshot) while
            // «دانلود» / «کپی» sat in mostly-empty pills. The label is
            // now the short «اشتراک» (image_share_short, EN "Share" —
            // the short form this layout always assumed), the button
            // weights follow the label lengths (the Settings-chip
            // pattern: longer label, wider pill, in fa and en alike),
            // and the label itself is AutoFitSingleLineText, shrinking
            // just enough instead of truncating at larger font scales.
            // Layout math, narrowest phone (360dp): row 344dp after
            // padding, X + gaps 66dp, buttons share 278dp split by
            // label length + 5 (icon/padding allowance) — FA
            // دانلود/کپی/اشتراک = 11/8/11, EN Download/Copy link/Share
            // = 13/14/10 — so every label gets width in proportion to
            // what it needs. In RTL the Row mirrors, so the X stays at
            // the end (top-left) and the actions start from the right.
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
            val downloadLabel = stringResource(R.string.image_download_short)
            val copyLabel = stringResource(R.string.copy_image_url_short)
            val shareLabel = stringResource(R.string.image_share_short)
            Row(
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth()
                    .graphicsLayer {
                        alpha = PosterSwipeDismiss.backgroundAlpha(
                            dragOffsetY, density
                        )
                    }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PosterActionButton(
                    label = downloadLabel,
                    icon = Icons.Default.Download,
                    fill = posterButtonFill,
                    content = posterButtonContent,
                    onClick = { startPosterAction(PosterAction.DOWNLOAD) },
                    modifier = Modifier.weight(downloadLabel.length + 5f)
                        .tvDialogInitialFocus()
                )
                PosterActionButton(
                    // Copy the chosen quality's link (round 53, item 4):
                    // same probe/picker as download.
                    label = copyLabel,
                    icon = Icons.Default.ContentCopy,
                    fill = posterButtonFill,
                    content = posterButtonContent,
                    onClick = { startPosterAction(PosterAction.COPY) },
                    modifier = Modifier.weight(copyLabel.length + 5f)
                )
                PosterActionButton(
                    // Share the image file itself (round 13), of the
                    // quality picked in the shared picker (round 53,
                    // item 4). The share prepares a cache file first
                    // (Coil cache / raw download for original quality),
                    // so it is async: the button is disabled while a
                    // share is in flight, and a failure only shows a
                    // toast — never a crash, never an empty share.
                    label = shareLabel,
                    icon = Icons.Default.Share,
                    fill = posterButtonFill,
                    content = posterButtonContent,
                    onClick = { startPosterAction(PosterAction.SHARE) },
                    enabled = !isSharing,
                    modifier = Modifier.weight(shareLabel.length + 5f)
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(44.dp)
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
                                    if (isCastCrewImage) {
                                        R.string
                                            .person_image_select_download_quality
                                    } else {
                                        R.string.select_download_quality
                                    }
                                PosterAction.SHARE ->
                                    if (isCastCrewImage) {
                                        R.string
                                            .person_image_select_share_quality
                                    } else {
                                        R.string.poster_select_share_quality
                                    }
                                PosterAction.COPY ->
                                    if (isCastCrewImage) {
                                        R.string
                                            .person_image_select_copy_quality
                                    } else {
                                        R.string.poster_select_copy_quality
                                    }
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
                            // Round 138: an underivable size is
                            // stated honestly, never hidden and
                            // never invented.
                            val unknownSizeText = stringResource(
                                R.string.image_size_unknown
                            )
                            QualityOptionRow(
                                label = stringResource(
                                    if (isCastCrewImage) {
                                        R.string
                                            .person_image_quality_higher
                                    } else {
                                        R.string.poster_quality_original
                                    }
                                ),
                                sizeText = probe.originalBytes?.let {
                                    CacheUtils.formatSize(it, language)
                                } ?: unknownSizeText,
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
                                } ?: unknownSizeText,
                                onClick = {
                                    showQualityDialog = false
                                    performPosterAction(
                                        pendingAction,
                                        smallerQualityUrl,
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

/**
 * One top-bar action pill of the poster viewer: icon + label
 * centred as one group, in the app font
 * (MaterialTheme.typography.labelLarge — round 101 restores it:
 * the round-100 AutoFit label used a bare
 * TextStyle(fontSize = 12.sp) with no fontFamily, so the buttons
 * rendered in the system font, small, with the icon pushed to
 * one edge and the label centred in the leftover width).
 * The caller sizes the pill by label length (weight), so the
 * label fits in fa and en; ellipsis is only the safety net at
 * very large font scales.
 */
@Composable
private fun PosterActionButton(
    label: String,
    icon: ImageVector,
    fill: Color,
    content: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(44.dp)
            .tvFocusBorder(RoundedCornerShape(22.dp))
            .background(fill, RoundedCornerShape(22.dp))
            .glassBorder(RoundedCornerShape(22.dp)),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** One whole-row quality choice: name at the start, real size at the end. */
@Composable
private fun QualityOptionRow(
    label: String,
    sizeText: String,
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
            modifier = Modifier.weight(1f),
            maxLines = 1
        )
        // Round 138: the size is always present (real bytes
        // or the honest unknown text). It renders in the
        // dialog's own direction: the Persian size
        // («۱٫۲ مگابایت») reads number-then-unit in RTL order,
        // the English one ("1.2 MB") in LTR order — forcing
        // LTR would flip the Persian unit. Single line, so
        // the longer Persian unit never makes the row taller.
        Text(
            text = sizeText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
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
        val bitmap = if (android.os.Build.VERSION.SDK_INT >= 26 &&
            raw.config == Bitmap.Config.HARDWARE) {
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
