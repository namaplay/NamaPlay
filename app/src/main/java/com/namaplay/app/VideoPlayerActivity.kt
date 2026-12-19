package com.namaplay.app

import android.app.Activity
import android.app.ActivityManager
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Typeface
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.Log
import android.util.Rational
import android.util.TypedValue
import android.widget.Toast
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.FrameLayout
import kotlin.math.roundToInt
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.snapshotFlow
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.namaplay.app.screens.AppLockGate
import com.namaplay.app.utils.formatPlaybackSpeed
import com.namaplay.app.utils.AppLock
import com.namaplay.app.utils.PanicButton
import com.namaplay.app.utils.capturePlayerFrame
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.Button
import com.namaplay.app.components.ColorPickerDialog
import com.namaplay.app.components.SubtitleOverlay
import com.namaplay.app.components.SubtitleColorChoice
import com.namaplay.app.components.SubtitleColorSheet
import com.namaplay.app.components.HoldSeekThrottle
import com.namaplay.app.components.holdSeekStep
import com.namaplay.app.components.steppedSeekPosition
import com.namaplay.app.components.BufferingSpinner
import com.namaplay.app.components.shouldShowBufferingSpinner
import com.namaplay.app.components.PlayerSeekBar
import com.namaplay.app.components.tvBringIntoViewOnFocus
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.components.settingsFocusBorder
import com.namaplay.app.components.rememberStepperHoldRepeatState
import com.namaplay.app.components.stepperHoldRepeat
import com.namaplay.app.ui.theme.NamaPlayTheme
import com.namaplay.app.ui.theme.glassBorder
import com.namaplay.app.ui.theme.glassFill
import com.namaplay.app.ui.theme.ThemeManager
import androidx.compose.material3.Text
import com.namaplay.app.ui.theme.PlayerAlertDialog as AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.datasource.HttpDataSource
import androidx.media3.common.Player
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.Tracks
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.namaplay.app.data.model.SubtitleSettings
import com.namaplay.app.data.model.Country
import com.namaplay.app.data.model.PlaybackRecord
import com.namaplay.app.data.model.decodePlaybackCountries
import com.namaplay.app.data.model.encodePlaybackCountries
import com.namaplay.app.data.model.WatchedEpisode
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.PlaybackSupport
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.utils.TitleLanguage
import com.namaplay.app.utils.formatQuality
import com.namaplay.app.utils.isMeaningful
import com.namaplay.app.utils.localizeDigits
import com.namaplay.app.utils.localizeDigitsPreservingCodeTokens
import com.namaplay.app.utils.takeIfMeaningful
import com.namaplay.app.utils.rememberAppFontSize
import com.namaplay.app.ui.theme.FontManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.PlayCircle

/**
 * Keeps the PlayerView's built-in SubtitleView styled but hidden.
 *
 * Round 76, item 11: the visible subtitles are rendered by
 * [SubtitleOverlay] from the player's cues, because media3's
 * SubtitlePainter hard-codes a 2dp outline and CaptionStyleCompat has
 * no width control — the 0–8 outline thickness could only be on/off
 * here. The built-in view stays configured (embedded styles/sizes
 * off, colours, size, font) as a fallback, but GONE so subtitles are
 * never drawn twice.
 */
fun PlayerView.applySubtitleSettings(settings: SubtitleSettings, typeface: Typeface? = null) {
    val sv = subtitleView ?: return
    sv.visibility = View.GONE

    // 1) Stop the track's own styling from overriding ours.
    sv.setApplyEmbeddedStyles(false)
    sv.setApplyEmbeddedFontSizes(false)

    // 2) Size - convert sp to px against the current display metrics.
    val pixels = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP,
        settings.textSize,
        context.resources.displayMetrics
    )
    sv.setFixedTextSize(TypedValue.COMPLEX_UNIT_PX, pixels)

    // 3) Colours + typeface, with each opacity already folded into its
    // colour (fallback styling only; SubtitleOverlay draws for real).
    val background = settings.effectiveBackgroundColor
    val style = CaptionStyleCompat(
        settings.effectiveTextColor,
        background,
        android.graphics.Color.TRANSPARENT, // window colour
        settings.outlineEdgeType(),
        settings.effectiveOutlineColor,
        typeface
    )
    sv.setStyle(style)

    // 4) Vertical offset - positive moves the subtitles up.
    val offsetPx = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        settings.verticalOffsetDp.toFloat(),
        context.resources.displayMetrics
    )
    sv.translationY = -offsetPx
}

// Kept for backwards compatibility with existing call sites.
fun PlayerView.setSubtitleTextSize(spSize: Float) {
    val pixels = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP,
        spSize,
        context.resources.displayMetrics
    )
    subtitleView?.apply {
        setApplyEmbeddedStyles(false)
        setApplyEmbeddedFontSizes(false)
        setFixedTextSize(TypedValue.COMPLEX_UNIT_PX, pixels)
    }
}

// FragmentActivity (not plain ComponentActivity): androidx BiometricPrompt
// needs a FragmentActivity host for the app lock (see AppLock).
class VideoPlayerActivity : FragmentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(com.namaplay.app.utils.LanguageUtils.wrapContext(newBase))
    }

    companion object {
        const val EXTRA_VIDEO_URL = "video_url"
        const val EXTRA_SERIES_ID = "series_id"
        const val EXTRA_SEASON_ID = "season_id"
        const val EXTRA_EPISODE_ID = "episode_id"
        const val EXTRA_USER_AGENT = "user_agent"
        const val EXTRA_REFERER = "referer"
        const val EXTRA_SOURCE_TYPE = "source_type"
        const val EXTRA_MOVIE_ID = "movie_id"
        const val EXTRA_TITLE = "content_title"
        const val EXTRA_FA_TITLE = "content_fa_title"
        const val EXTRA_IMAGE = "content_image"
        const val EXTRA_QUALITY = "source_quality"
        const val EXTRA_SEASON_TITLE = "season_title"
        const val EXTRA_EPISODE_TITLE = "episode_title"
        // Round 69, item 3: production countries for the Continue
        // Watching card (encodePlaybackCountries format).
        const val EXTRA_COUNTRIES = "content_countries"
        const val REQUEST_WRITE_SETTINGS = 1001

        /**
         * Round 10: delay between asking the system to remove the task and
         * killing the process (see panicClose). Long enough for
         * ActivityManager to process the finish + task-removal after the
         * activities are destroyed (normally well under 200 ms), short
         * enough that the window in which a relaunch could be caught by
         * the delayed kill is negligible — and there is no relaunch path
         * in this app anyway (verified round 10).
         */
        private const val PANIC_KILL_DELAY_MS = 750L

        fun start(
            context: Context, videoUrl: String, sourceType: String? = null,
            movieId: Int? = null, title: String? = null, image: String? = null,
            quality: String? = null, faTitle: String? = null,
            countries: List<Country> = emptyList()
        ) {
            val intent = Intent(context, VideoPlayerActivity::class.java).apply {
                putExtra(EXTRA_VIDEO_URL, videoUrl)
                putExtra(EXTRA_SOURCE_TYPE, sourceType)
                movieId?.let { putExtra(EXTRA_MOVIE_ID, it) }
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_FA_TITLE, faTitle)
                putExtra(EXTRA_IMAGE, image)
                putExtra(EXTRA_QUALITY, quality)
                if (countries.isNotEmpty())
                    putExtra(EXTRA_COUNTRIES, encodePlaybackCountries(countries))
            }
            context.startActivity(intent)
        }
        
        /**
         * Starts the player for a live TV stream, optionally with the custom
         * HTTP User-Agent / Referer headers required by some IPTV streams.
         */
        fun startLiveTv(context: Context, videoUrl: String, userAgent: String? = null, referer: String? = null) {
            val intent = Intent(context, VideoPlayerActivity::class.java).apply {
                putExtra(EXTRA_VIDEO_URL, videoUrl)
                if (!userAgent.isNullOrBlank()) putExtra(EXTRA_USER_AGENT, userAgent)
                if (!referer.isNullOrBlank()) putExtra(EXTRA_REFERER, referer)
            }
            context.startActivity(intent)
        }
        
        fun startWithEpisodeInfo(
            context: Context, videoUrl: String, seriesId: Int, seasonId: Int, episodeId: Int,
            sourceType: String? = null, seriesTitle: String? = null, seasonTitle: String? = null,
            episodeTitle: String? = null, image: String? = null, quality: String? = null,
            seriesFaTitle: String? = null,
            countries: List<Country> = emptyList()
        ) {
            val intent = Intent(context, VideoPlayerActivity::class.java).apply {
                putExtra(EXTRA_VIDEO_URL, videoUrl)
                putExtra(EXTRA_SOURCE_TYPE, sourceType)
                putExtra(EXTRA_SERIES_ID, seriesId)
                putExtra(EXTRA_SEASON_ID, seasonId)
                putExtra(EXTRA_EPISODE_ID, episodeId)
                putExtra(EXTRA_TITLE, seriesTitle)
                putExtra(EXTRA_FA_TITLE, seriesFaTitle)
                putExtra(EXTRA_SEASON_TITLE, seasonTitle)
                putExtra(EXTRA_EPISODE_TITLE, episodeTitle)
                putExtra(EXTRA_IMAGE, image)
                putExtra(EXTRA_QUALITY, quality)
                if (countries.isNotEmpty())
                    putExtra(EXTRA_COUNTRIES, encodePlaybackCountries(countries))
            }
            context.startActivity(intent)
        }

        fun startFromHistory(context: Context, entry: PlaybackRecord) {
            if (entry.type == "movie") {
                start(context, entry.url, entry.sourceType, entry.contentId, entry.title,
                    entry.image, entry.quality, faTitle = entry.faTitle,
                    countries = entry.countries)
            } else if (entry.type == "series" && entry.seasonId != null && entry.episodeId != null) {
                startWithEpisodeInfo(context, entry.url, entry.contentId, entry.seasonId,
                    entry.episodeId, entry.sourceType, entry.title, entry.seasonTitle,
                    entry.episodeTitle, entry.image, entry.quality, seriesFaTitle = entry.faTitle,
                    countries = entry.countries)
            }
        }
    }
    
    private var exoPlayer: ExoPlayer? = null
    private var videoUrl: String? = null
    private var seriesId: Int? = null
    private var seasonId: Int? = null
    private var episodeId: Int? = null
    private var streamUserAgent: String? = null
    private var streamReferer: String? = null
    private var sourceType: String? = null
    private var playbackEntry: PlaybackRecord? = null
    private var hasPlayedMedia = false
    private var playerInitialized = false

    private fun persistPlayback(player: ExoPlayer?, ended: Boolean = false) {
        val entry = playbackEntry ?: return
        if (!hasPlayedMedia || player == null) return
        try {
            StorageUtils.savePlaybackProgress(this, entry, player.currentPosition, player.duration,
                ended || player.playbackState == Player.STATE_ENDED)
        } catch (_: Exception) {
            // History storage must never interrupt playback or closing the activity.
        }
    }

    /**
     * Panic button (round 8, item 5 — updated behaviour, Jason 2026-12-07):
     * close the app completely and remove it from the recent-apps list.
     * No web page is opened.
     *
     * Round 10 root cause (Jason tested 2.10.0: the app still closes but
     * STAYS VISIBLE in recents): the round 9 sequence in panicClose()
     * was playWhenReady=false, persistPlayback(), finishAffinity(),
     * finishAndRemoveTask(), Process.killProcess(myPid()) — all on one
     * call stack, with the kill running IMMEDIATELY after the finish
     * calls (VideoPlayerActivity.kt:391-397 in 2.10.0). That is the
     * fault, not a relaunch and not the wiring:
     *
     * - finishAffinity() / finishAndRemoveTask() are NOT synchronous
     *   removals. They are requests delivered to ActivityManagerService;
     *   the task is only dropped from recents once the system has
     *   actually processed the activities finishing/destroying, which
     *   needs this process alive to run onPause/onDestroy. The round 9
     *   comment claiming the binder calls were "already delivered" was
     *   wrong: delivery of the request is not completion of the removal.
     * - Process.killProcess() is an immediate SIGKILL on the same call
     *   stack, so the process died before the system had processed the
     *   removal. ActivityManager then sees a dead process, not a clean
     *   finish, and preserves the task's RecentTasks entry (with its
     *   snapshot) so the user can relaunch it — exactly the reported
     *   symptom: the app is gone (process dead) but its card stays in
     *   recents. The kill, added in round 9 as the "final guarantee",
     *   was actively defeating the removal it was meant to guarantee.
     *
     * Secondary factor (kept as a fix, not the root cause):
     * finishAndRemoveTask() is documented for completing the ROOT
     * activity of a task, and this call came from the NON-ROOT
     * VideoPlayerActivity (MainActivity is the root; the manifest sets
     * no launchMode / taskAffinity split — AndroidManifest.xml:36-66 —
     * so both activities share one default-affinity task, and the
     * player is launched with a plain startActivity, no flags:
     * VideoPlayerActivity.kt:267-311). Addressing the task itself
     * through ActivityManager.getAppTasks() removes that doubt.
     *
     * Hypothesis (d), a relaunch restoring the task, was checked and
     * RULED OUT: MainActivity.onResume() only calls
     * AppLock.promptIfLocked() (MainActivity.kt:119-125); onPause/
     * onDestroy in the player only re-persist playback
     * (VideoPlayerActivity.kt:761-808); AppLock's ProcessLifecycleOwner
     * observer only records backgrounding and locks on the NEXT
     * foregrounding — it starts no activity (AppLock.kt:96-124);
     * AppLockScreen Exit is a plain activity.finish()
     * (AppLockScreen.kt:43); no service, alarm, WorkManager or
     * MainActivity intent exists anywhere on this path.
     *
     * Exact sequence now:
     *  (1) Pause so audio stops at once, then flush the current position
     *      through the EXISTING continue-watching path: [persistPlayback]
     *      -> [StorageUtils.savePlaybackProgress], a synchronous file
     *      write to playback_history.json (temp file + atomic rename;
     *      StorageUtils.kt:858-883, 900-910). It returns only after the
     *      new position is on disk, so the position is there when the
     *      app is next opened. Nothing else is written: no new store,
     *      no new file. The save completes on this call stack BEFORE
     *      any exit call below; nothing async sits between. (onPause/
     *      onDestroy re-persist the same paused position while the
     *      activities finish — harmless, same value.)
     *  (2) [finishAffinity] finishes every activity in this task that
     *      shares this activity's affinity — MainActivity included,
     *      since both use the default affinity.
     *  (3) Remove the task from recents addressed as a task, not via
     *      this non-root activity: ActivityManager.getAppTasks(), and
     *      AppTask.finishAndRemoveTask() on each (there is only one —
     *      this app's single task), plus this activity's own
     *      [finishAndRemoveTask] as a belt-and-braces repeat.
     *  (4) Only AFTER the removal has had a chance to be processed,
     *      kill the process — posted with [PANIC_KILL_DELAY_MS] on the
     *      main looper (Handler(Looper.getMainLooper()), which is NOT
     *      tied to the finishing activities, so it still fires after
     *      they are destroyed while the process is alive as an empty
     *      process). The kill is now a backstop for a removal that
     *      somehow did not take, not a race against it. If even posting
     *      the delayed kill fails, kill immediately as a last resort.
     * A second tap while a close is already in flight is ignored.
     *
     * Deliberately NOT used: android:excludeFromRecents in the manifest
     * would hide the app from recents on EVERY launch (on MainActivity)
     * or do nothing for the task (on the non-root player activity) —
     * the panic close must be a one-off removal, not a permanent one.
     */
    private var panicClosing = false

    private fun panicClose() {
        if (panicClosing) return
        panicClosing = true
        try { exoPlayer?.playWhenReady = false } catch (_: Exception) { }
        persistPlayback(exoPlayer)
        try { finishAffinity() } catch (_: Exception) { }
        try {
            val activityManager =
                getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            for (appTask in activityManager.appTasks) {
                try { appTask.finishAndRemoveTask() } catch (_: Exception) { }
            }
        } catch (_: Exception) { }
        try { finishAndRemoveTask() } catch (_: Exception) { }
        try {
            Handler(Looper.getMainLooper()).postDelayed({
                try {
                    android.os.Process.killProcess(android.os.Process.myPid())
                } catch (_: Exception) { }
            }, PANIC_KILL_DELAY_MS)
        } catch (_: Exception) {
            android.os.Process.killProcess(android.os.Process.myPid())
        }
    }
    
    // Compose-observable states shared with the composable so that
    // an Android TV remote can show controls / open the settings dialog.
    private val showControlsState = mutableStateOf(true)
    private val showSettingsDialogState = mutableStateOf(false)
    private val showSpeedDialogState = mutableStateOf(false)
    private val showPlaybackErrorState = mutableStateOf(false)
    // Player lock, shared with the composable: while locked, remote keys
    // must not seek or open dialogs (only Back unlocks).
    private val isPlayerLockedState = mutableStateOf(false)
    // Panic button (round 8, item 5): whether its icon is shown. Read from
    // PanicButton's own prefs; refreshed in onResume so flipping the
    // Settings toggle hides/shows the icon the next time the player is
    // foregrounded (and immediately on the next player open).
    private val panicEnabledState = mutableStateOf(true)
    // A monotonic timestamp, shared with Compose. +1 guarantees that two events
    // in the same clock tick still restart LaunchedEffect(lastInteraction).
    private val lastInteractionState = mutableLongStateOf(SystemClock.elapsedRealtimeNanos())
    private var swallowedRevealKey: Int? = null
    private var swallowedBackKey = false
    private var remoteSeekTimeSeconds = 10
    private val isTv by lazy { DeviceUtils.isTv(this) }
    private val holdSeekThrottle = HoldSeekThrottle()
    private var activeRemoteSeekKey: Int? = null

    private fun markPlayerInteraction() {
        lastInteractionState.longValue = maxOf(
            SystemClock.elapsedRealtimeNanos(), lastInteractionState.longValue + 1L
        )
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        // Also sees touches on child controls and the seek bar, not just
        // video taps. Round 51, item 3: mark press/release only. Marking
        // every MotionEvent let the MOVE stream of a resting or dragging
        // finger keep pushing the auto-hide deadline out; the drag
        // handlers that should keep the controls alive (seek bar,
        // brightness/volume, hold-speed) mark the interaction themselves.
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN,
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP,
            MotionEvent.ACTION_CANCEL -> markPlayerInteraction()
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun isRevealOnlyKey(keyCode: Int): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_DPAD_UP,
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_MENU,
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY,
        KeyEvent.KEYCODE_MEDIA_PAUSE -> true
        else -> false
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // Called BEFORE focused Compose controls can consume a key, unlike
        // onKeyDown. In particular the first OK from a hidden overlay may not
        // reach onKeyDown if an exiting button still has focus for one frame.
        markPlayerInteraction()
        if (isPlayerLockedState.value) {
            // Only Back unlocks. Media and D-pad keys are swallowed so a TV
            // remote cannot seek, pause or open dialogs while locked; volume
            // and other keys keep their normal behaviour.
            if (event.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_BACK) {
                isPlayerLockedState.value = false
                // Swallow the matching key-up or the activity would exit.
                swallowedBackKey = true
                return true
            }
            return when (event.keyCode) {
                KeyEvent.KEYCODE_BACK,
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_DPAD_UP,
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT,
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MENU,
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY,
                KeyEvent.KEYCODE_MEDIA_PAUSE, KeyEvent.KEYCODE_MEDIA_REWIND,
                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> true
                else -> super.dispatchKeyEvent(event)
            }
        }
        if (isTv && event.action == KeyEvent.ACTION_UP) {
            holdSeekThrottle.reset(event.keyCode)
            if (activeRemoteSeekKey == event.keyCode) activeRemoteSeekKey = null
        }
        // A hidden-overlay seek reveals the controls, but the same held key must
        // continue seeking instead of being redirected to the newly focused UI.
        if (isTv && event.action == KeyEvent.ACTION_DOWN && event.repeatCount > 0 &&
            activeRemoteSeekKey == event.keyCode) return onKeyDown(event.keyCode, event)
        if (swallowedRevealKey == event.keyCode) {
            if (event.action == KeyEvent.ACTION_UP) swallowedRevealKey = null
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN && isTv && !showControlsState.value &&
            !showSettingsDialogState.value && !showSpeedDialogState.value &&
            !showPlaybackErrorState.value && exoPlayer != null && isRevealOnlyKey(event.keyCode)
        ) {
            showControlsState.value = true
            swallowedRevealKey = event.keyCode
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // App lock observer (no-op if MainActivity already registered it) and
        // Hide in recents: FLAG_SECURE from the persisted setting.
        AppLock.registerAppForegroundObserver(this)
        AppLock.applyHideInRecents(this)

        // When the app lock engages while a video is playing, pause it so
        // audio does not keep playing behind the lock screen.
        lifecycleScope.launch {
            snapshotFlow { AppLock.isLocked }.collect { locked ->
                if (locked) {
                    try { exoPlayer?.playWhenReady = false } catch (_: Exception) { }
                }
            }
        }

        // Set fullscreen landscape mode
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        
        // Enable immersive full-screen mode
        enableFullScreenMode()
        
        // Keep screen on while in video player
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        
        // Load the user-configured seek time so the TV remote uses the same value
        remoteSeekTimeSeconds = try {
            StorageUtils.loadVideoPlayerSettings(this).seekTimeSeconds
        } catch (e: Exception) {
            10
        }
        
        videoUrl = intent.getStringExtra(EXTRA_VIDEO_URL)
        seriesId = intent.getIntExtra(EXTRA_SERIES_ID, -1).takeIf { it != -1 }
        seasonId = intent.getIntExtra(EXTRA_SEASON_ID, -1).takeIf { it != -1 }
        episodeId = intent.getIntExtra(EXTRA_EPISODE_ID, -1).takeIf { it != -1 }
        streamUserAgent = intent.getStringExtra(EXTRA_USER_AGENT)
        streamReferer = intent.getStringExtra(EXTRA_REFERER)
        sourceType = intent.getStringExtra(EXTRA_SOURCE_TYPE)

        // A catalogue identity is required: live TV and bare URLs are not history items.
        val movieId = intent.getIntExtra(EXTRA_MOVIE_ID, -1).takeIf { it > 0 }
        playbackEntry = when {
            movieId != null -> PlaybackRecord(
                type = "movie", contentId = movieId,
                title = intent.getStringExtra(EXTRA_TITLE).orEmpty(),
                faTitle = intent.getStringExtra(EXTRA_FA_TITLE),
                image = intent.getStringExtra(EXTRA_IMAGE).orEmpty(),
                url = videoUrl.orEmpty(), quality = intent.getStringExtra(EXTRA_QUALITY).orEmpty(),
                sourceType = sourceType,
                countries = decodePlaybackCountries(intent.getStringExtra(EXTRA_COUNTRIES))
            )
            seriesId != null && seasonId != null && episodeId != null -> PlaybackRecord(
                type = "series", contentId = seriesId!!,
                title = intent.getStringExtra(EXTRA_TITLE).orEmpty(),
                faTitle = intent.getStringExtra(EXTRA_FA_TITLE),
                image = intent.getStringExtra(EXTRA_IMAGE).orEmpty(),
                url = videoUrl.orEmpty(), quality = intent.getStringExtra(EXTRA_QUALITY).orEmpty(),
                sourceType = sourceType, seasonId = seasonId,
                seasonTitle = intent.getStringExtra(EXTRA_SEASON_TITLE),
                episodeId = episodeId, episodeTitle = intent.getStringExtra(EXTRA_EPISODE_TITLE),
                countries = decodePlaybackCountries(intent.getStringExtra(EXTRA_COUNTRIES))
            )
            else -> null
        }

        if (videoUrl != null) {
            // Panic button visibility for this player session (default ON).
            panicEnabledState.value = PanicButton.isPanicButtonEnabled(this)
            // The player runs in a separate Activity: pass the user's saved theme into
            // its Compose tree so dialogs/pickers inherit the same Material/glass/neon layer.
            val themeSettings = ThemeManager(this).loadThemeSettings()
            val fontSettings = StorageUtils.loadFontSettings(this)
            setContent {
                NamaPlayTheme(themeSettings, fontSettings, showStyleBackdrop = false) {
                    // App lock overlay covers the player too: returning from
                    // the background while a video is open must lock as well.
                    // Round 33 — the tap that shows/hides the controls
                    // felt late: detectTapGestures only calls onTap after
                    // the double-tap timeout expires (system 300ms), so
                    // every tap waited ~300ms before anything happened.
                    // This subtree uses a 200ms double-tap window
                    // instead; long-press timeout, minimum double-tap
                    // interval and touch slop are copied unchanged, so
                    // hold-speed, double-tap seek and drags behave as
                    // before. Only the single-tap wait shortens.
                    val baseViewConfiguration = LocalViewConfiguration.current
                    val playerViewConfiguration = remember(baseViewConfiguration) {
                        object : ViewConfiguration {
                            override val longPressTimeoutMillis =
                                baseViewConfiguration.longPressTimeoutMillis
                            override val doubleTapTimeoutMillis = 200L
                            override val doubleTapMinTimeMillis =
                                baseViewConfiguration.doubleTapMinTimeMillis
                            override val touchSlop = baseViewConfiguration.touchSlop
                        }
                    }
                    AppLockGate(activity = this) {
                        CompositionLocalProvider(
                            LocalViewConfiguration provides playerViewConfiguration
                        ) {
                            VideoPlayerScreen(
                                videoUrl = videoUrl!!,
                                seriesId = seriesId,
                                seasonId = seasonId,
                                episodeId = episodeId,
                                userAgent = streamUserAgent,
                                referer = streamReferer,
                                sourceType = sourceType,
                                playbackEntry = playbackEntry,
                                externalShowControls = showControlsState,
                                externalShowSettingsDialog = showSettingsDialogState,
                                externalShowSpeedDialog = showSpeedDialogState,
                                externalShowPlaybackError = showPlaybackErrorState,
                                externalIsLocked = isPlayerLockedState,
                                externalLastInteraction = lastInteractionState,
                                onPlaybackStarted = { hasPlayedMedia = true },
                                onSavePlayback = { player, ended -> persistPlayback(player, ended) },
                                panicEnabled = panicEnabledState.value,
                                onPanic = { panicClose() },
                                onBack = this::finish
                            ) { player ->
                                exoPlayer = player
                                playerInitialized = true
                            }
                        }
                    }
                }
            }
        } else {
            finish()
        }
    }
    
    // Handle remote keys even when the Compose controls have left the focus tree.
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        markPlayerInteraction()
        if (swallowedRevealKey == keyCode) return true // A held reveal key must not click.
        try {
            if (showSettingsDialogState.value || showSpeedDialogState.value) {
                return super.onKeyDown(keyCode, event)
            }
            if (showPlaybackErrorState.value) {
                // Keep Retry / Back focusable; an error is never auto-hidden.
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
                    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
                    KeyEvent.KEYCODE_DPAD_CENTER -> return super.onKeyDown(keyCode, event)
                    KeyEvent.KEYCODE_BACK -> {
                        swallowedBackKey = true
                        finish()
                        return true
                    }
                }
            }
            if (keyCode == KeyEvent.KEYCODE_BACK) {
                swallowedBackKey = true
                if (showControlsState.value && exoPlayer != null) showControlsState.value = false
                else finish()
                return true
            }
            exoPlayer?.let { player ->
                if (isTv) {
                    // The first key from a hidden overlay only reveals it. Left/right
                    // and the dedicated rewind/forward keys are deliberate seek gestures.
                    // Consume the corresponding key-up too (Compose clicks on key-up).
                    if (!showControlsState.value && isRevealOnlyKey(keyCode)) {
                        showControlsState.value = true
                        swallowedRevealKey = keyCode
                        return true
                    }
                    when (keyCode) {
                        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_DPAD_UP,
                        KeyEvent.KEYCODE_DPAD_DOWN -> return super.onKeyDown(keyCode, event)
                        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT ->
                            if (showControlsState.value && activeRemoteSeekKey != keyCode)
                                return super.onKeyDown(keyCode, event)
                    }
                }
                when (keyCode) {
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_DPAD_CENTER -> {
                        player.playWhenReady = !player.playWhenReady
                        showControlsState.value = true
                        return true
                    }
                    KeyEvent.KEYCODE_MEDIA_PLAY -> {
                        player.playWhenReady = true
                        showControlsState.value = true
                        return true
                    }
                    KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                        player.playWhenReady = false
                        showControlsState.value = true
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_REWIND,
                    KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        if (!player.isCurrentMediaItemSeekable) {
                            showControlsState.value = true
                            return true
                        }
                        if (!isTv) {
                            // Keep the existing phone key behavior unchanged.
                            val seekMs = remoteSeekTimeSeconds * 1000L
                            val position = player.currentPosition.coerceAtLeast(0L)
                            val newPosition = if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT ||
                                keyCode == KeyEvent.KEYCODE_MEDIA_REWIND) {
                                (position - seekMs).coerceAtLeast(0L)
                            } else {
                                val end = player.duration.takeIf { it > 0L }
                                (position + seekMs).let { if (end != null) it.coerceAtMost(end) else it }
                            }
                            player.seekTo(newPosition)
                        } else {
                            activeRemoteSeekKey = keyCode
                            val forward = keyCode == KeyEvent.KEYCODE_DPAD_RIGHT ||
                                keyCode == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD
                            val repeatCount = event?.repeatCount ?: 0
                            val duration = player.duration.takeIf { it > 0L }
                            if (duration != null && holdSeekThrottle.shouldSeek(keyCode, repeatCount,
                                    SystemClock.uptimeMillis())) {
                                val seekMs = holdSeekStep(remoteSeekTimeSeconds * 1000L, repeatCount)
                                player.seekTo(steppedSeekPosition(player.currentPosition, duration, seekMs, forward))
                            }
                        }
                        showControlsState.value = true
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_MENU -> {
                        showControlsState.value = true
                        showSettingsDialogState.value = true
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        showControlsState.value = !showControlsState.value
                        return true
                    }
                }
            }
        } catch (_: Exception) {
            // The player may have been released as the activity closes.
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        markPlayerInteraction()
        if (keyCode == KeyEvent.KEYCODE_BACK && swallowedBackKey) {
            swallowedBackKey = false
            return true
        }
        if (swallowedRevealKey == keyCode) {
            swallowedRevealKey = null
            return true
        }
        return super.onKeyUp(keyCode, event)
    }
    
    private fun enableFullScreenMode() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                // For Android 11 and above
                window.insetsController?.let { controller ->
                    controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                    controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                // For Android 4.4 to Android 10
                @Suppress("DEPRECATION")
                window.decorView.systemUiVisibility = (
                    View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                )
            } else {
                // For even older versions
                @Suppress("DEPRECATION")
                window.addFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN)
            }
        } catch (e: Exception) {
            // Fallback to basic fullscreen if there's an issue
            try {
                @Suppress("DEPRECATION")
                window.addFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN)
            } catch (e2: Exception) {
                // Ignore fullscreen errors
            }
        }
    }
    
    override fun onDestroy() {
        persistPlayback(exoPlayer)
        super.onDestroy()
        // VideoPlayerScreen's DisposableEffect owns and releases the player.
        exoPlayer = null
        playerInitialized = false
        
        // Remove keep screen on flag to conserve battery
        try {
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } catch (e: Exception) {
            // Ignore flag clear errors
        }
    }
    
    override fun onResume() {
        super.onResume()
        // Panic button: re-read the toggle so flipping it in Settings
        // hides/shows the player icon when coming back here.
        panicEnabledState.value = PanicButton.isPanicButtonEnabled(this)
        enableFullScreenMode()
        markPlayerInteraction() // Start a fresh countdown if playback resumes.
        // Do not pause on the initial resume: it races with the player's autoplay.
        // onPause() already pauses playback when returning from the background.
        // App lock: auto-show the system unlock prompt if the app locked
        // while backgrounded (only fires once per lock engagement).
        AppLock.promptIfLocked(this)
    }

    override fun onPause() {
        // Save the real player position before pausing (including when the app backgrounds).
        showControlsState.value = true
        swallowedRevealKey = null
        swallowedBackKey = false
        try {
            if (playerInitialized && exoPlayer != null) {
                persistPlayback(exoPlayer)
                // Round 29 — entering PiP also calls onPause(): keep the
                // video playing in the small window instead of pausing it.
                // isInPictureInPictureMode is already true here during a
                // PiP entry (API 24+, same as minSdk).
                if (!isInPictureInPictureMode) {
                    exoPlayer?.playWhenReady = false
                }
            }
        } catch (_: Exception) {
            // The player may already have been released.
        }
        super.onPause()
    }

    // Round 29 — Picture-in-Picture: entering PiP calls onPause() first
    // and this right after it; exiting calls this before onResume().
    // Hide the whole overlay in the small window (only the video shows)
    // and bring the controls back when the player returns to fullscreen.
    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        showControlsState.value = !isInPictureInPictureMode
    }
}

private fun playbackHttpStatus(error: Throwable): Int? {
    var cause: Throwable? = error
    while (cause != null) {
        if (cause is HttpDataSource.InvalidResponseCodeException) return cause.responseCode
        cause = cause.cause
    }
    return null
}

private fun playbackErrorMessage(context: Context, error: PlaybackException): String {
    val status = playbackHttpStatus(error)
    val language = LanguageUtils.getSavedLanguage(context)
    return when {
        status != null -> context.getString(R.string.player_http_error, status)
            .localizeDigits(language)
        error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
            error.errorCode == PlaybackException.ERROR_CODE_TIMEOUT ->
            context.getString(R.string.player_network_error)
        error.errorCode == PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED ->
            context.getString(R.string.player_cleartext_error)
        error.errorCode == PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE ->
            context.getString(R.string.player_invalid_content_error)
        error.errorCode in 3000..4999 -> context.getString(R.string.player_format_error)
        else -> context.getString(R.string.player_unknown_error, error.errorCode)
            .localizeDigits(language)
    }
}

private fun prepareMediaAgain(player: ExoPlayer, item: MediaItem) {
    // Do not seek into an unseekable live stream, or into a failed initial load.
    val resumeAt = player.currentPosition.takeIf {
        it > 0L && player.isCurrentMediaItemSeekable
    } ?: C.TIME_UNSET
    player.setMediaItem(item, resumeAt)
    player.prepare()
}

// Round 36, item 8 — landscape title auto-shrink. Exact screen-centring,
// Round 35, item 9 — content-based direction: the title/detail render
// in their OWN script direction (Latin LTR, Persian RTL), not the UI
// locale's direction, so numbers and mixed-direction detail text land on
// the correct side. The first strong directional character decides;
// neutrals and digits are skipped.
private fun isRtlText(text: String): Boolean {
    for (c in text) {
        when (Character.getDirectionality(c)) {
            Character.DIRECTIONALITY_RIGHT_TO_LEFT,
            Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC,
            Character.DIRECTIONALITY_RIGHT_TO_LEFT_EMBEDDING,
            Character.DIRECTIONALITY_RIGHT_TO_LEFT_OVERRIDE -> return true
            Character.DIRECTIONALITY_LEFT_TO_RIGHT,
            Character.DIRECTIONALITY_LEFT_TO_RIGHT_EMBEDDING,
            Character.DIRECTIONALITY_LEFT_TO_RIGHT_OVERRIDE -> return false
            else -> { /* neutral — keep scanning */ }
        }
    }
    return false
}

// Round 35, item 8 — auto-shrink helper for the LANDSCAPE title (item 10
// keeps the shrink rule, only the centring was superseded by start
// alignment). Measures the single-line text with TextMeasurer and returns
// the largest size from the base size down to minFontSize (1sp steps) that
// fits maxWidth; if even the floor size overflows, the caller still
// keeps TextOverflow.Ellipsis as an absolute last resort.
@Composable
private fun rememberAutoShrinkFontSize(
    text: String,
    baseStyle: TextStyle,
    maxWidth: Dp,
    minFontSize: TextUnit = 12.sp
): TextUnit {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(text, baseStyle, maxWidth, minFontSize, textMeasurer, density) {
        val maxWidthPx = with(density) { maxWidth.toPx() }.roundToInt().coerceAtLeast(0)
        // TextUnit has no minus operator in this Compose version, so step
        // in raw sp floats instead (base sizes here are always sp).
        var sizeSp = baseStyle.fontSize.value
        while (sizeSp > minFontSize.value) {
            val result = textMeasurer.measure(
                text = AnnotatedString(text),
                style = baseStyle.copy(fontSize = sizeSp.sp),
                maxLines = 1,
                constraints = Constraints(maxWidth = maxWidthPx)
            )
            if (!result.hasVisualOverflow) break
            sizeSp -= 1f
        }
        sizeSp.sp
    }
}

@Composable
fun VideoPlayerScreen(
    videoUrl: String,
    seriesId: Int?,
    seasonId: Int?,
    episodeId: Int?,
    userAgent: String? = null,
    referer: String? = null,
    sourceType: String? = null,
    playbackEntry: PlaybackRecord? = null,
    externalShowControls: androidx.compose.runtime.MutableState<Boolean>? = null,
    externalShowSettingsDialog: androidx.compose.runtime.MutableState<Boolean>? = null,
    externalShowSpeedDialog: androidx.compose.runtime.MutableState<Boolean>? = null,
    externalShowPlaybackError: androidx.compose.runtime.MutableState<Boolean>? = null,
    externalIsLocked: MutableState<Boolean>? = null,
    externalLastInteraction: MutableLongState? = null,
    onPlaybackStarted: () -> Unit = {},
    onSavePlayback: (ExoPlayer, Boolean) -> Unit = { _, _ -> },
    // Panic button (round 8, item 5): shown when true; onPanic saves the
    // position and closes the app (see VideoPlayerActivity.panicClose).
    panicEnabled: Boolean = true,
    onPanic: () -> Unit = {},
    onBack: () -> Unit,
    onPlayerReady: (ExoPlayer) -> Unit
) {
    val context = LocalContext.current
    val isTv = remember(context) { DeviceUtils.isTv(context) }
    val scope = rememberCoroutineScope()
    val playFocusRequester = remember { FocusRequester() }
    val settingsFocusRequester = remember { FocusRequester() }
    val speedFocusRequester = remember { FocusRequester() }
    val backFocusRequester = remember { FocusRequester() }
    // Only unfinished items resume. Finished items replay from the beginning.
    var pendingResumeMs by remember(playbackEntry?.key, videoUrl) {
        mutableStateOf(playbackEntry?.let { StorageUtils.playbackFor(context, it.key) }
            ?.takeUnless { it.isFinished }?.positionMs?.takeIf { it > 0L })
    }
    var isPlaying by remember { mutableStateOf(true) } // Desired playWhenReady state
    var currentPosition by remember { mutableStateOf(0L) }
    var bufferedPosition by remember { mutableStateOf(0L) }
    var duration by remember { mutableStateOf(0L) }
    val showControlsHolder = externalShowControls ?: remember { mutableStateOf(true) }
    var showControls by showControlsHolder
    val isLockedHolder = externalIsLocked ?: remember { mutableStateOf(false) }
    var isLocked by isLockedHolder
    val interactionHolder = externalLastInteraction ?: remember {
        mutableLongStateOf(SystemClock.elapsedRealtimeNanos())
    }
    var lastInteraction by interactionHolder
    fun markInteraction() {
        lastInteraction = maxOf(SystemClock.elapsedRealtimeNanos(), lastInteraction + 1L)
    }
    var isSeeking by remember { mutableStateOf(false) }
    // Round 32 — double-tap seek must not pop the controls (Item D).
    // A seek on a remote stream rebuffers: the player flips to
    // STATE_BUFFERING and Player.isPlaying goes false. Round 88 made
    // a genuine stall hide the controls on both transitions (see
    // bufferingControlsDecision), but a double-tap seek must do
    // neither — hidden stays hidden, visible keeps its auto-hide
    // schedule. While a double-tap seek is in flight, both listener
    // paths keep the current visibility; the flag clears when
    // playback resumes, or in the 500ms delayed reset below, so
    // it can never stick.
    var doubleTapSeekActive by remember { mutableStateOf(false) }
    var actuallyPlaying by remember { mutableStateOf(false) } // Player.isPlaying, not playWhenReady
    var playerError by remember { mutableStateOf<PlaybackException?>(null) }
    var isRetrying by remember { mutableStateOf(false) }
    // Round 51, item 1: STATE_BUFFERING, for the centre buffering
    // spinner. Starts true — the player is prepared right after this
    // composes, so the initial load is buffering until STATE_READY;
    // the spinner's own 300ms anti-flicker delay means a fast start
    // never flashes it. Kept in sync by onPlaybackStateChanged below.
    var isBuffering by remember { mutableStateOf(true) }
    var autoRetryCount by remember { mutableStateOf(0) }
    val retryFocusRequester = remember { FocusRequester() }
    var showForwardIndicator by remember { mutableStateOf(false) }
    var showRewindIndicator by remember { mutableStateOf(false) }
    // Round 29 — the three new player buttons. The PlayerView reference is
    // a plain holder (not Compose state): the screenshot action only reads
    // it on tap, so no recomposition is needed when the view attaches.
    val playerViewHolder = remember { object { var view: PlayerView? = null } }
    // Round 30 — orientation toggle state. The toggle must read state
    // that the previous tap actually updated, so the forced orientation
    // is tracked in explicit Compose state, NOT read from
    // LocalConfiguration.current.orientation: that value is snapshotted
    // at composition time and nothing in this activity refreshes it
    // after a programmatic setRequestedOrientation — the activity never
    // recreates (manifest configChanges + the onCreate landscape lock)
    // and there is no onConfigurationChanged override, so the composition
    // kept the first frame's isPortrait = false forever and every tap
    // after the first re-issued SCREEN_ORIENTATION_PORTRAIT, a no-op.
    // The forced orientation can only change here (a fixed
    // requestedOrientation ignores the sensor), so this state cannot
    // drift; it is initialised from the activity's requestedOrientation,
    // which onCreate already set to LANDSCAPE.
    var isPortrait by remember {
        mutableStateOf(
            (context as? Activity)?.requestedOrientation ==
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        )
    }
    // Round 31: screen-size (resize mode) cycle — Fit / Fill / Zoom.
    // PlayerView.resizeMode is a plain View property, not Compose
    // state, so the mode lives here and is pushed to the view on
    // every tap (cycleResizeMode, next to toggleOrientation) and in
    // the AndroidView update block below, which re-runs on every
    // recomposition. Session-only: not persisted; a new playback
    // starts at Fit. Changing it never seeks or recreates anything,
    // so the playback position is untouched.
    var resizeMode by remember {
        mutableStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT)
    }
    var wasPlayingBeforeSeek by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableStateOf(1.0f) }
    var speedBeforeHold by remember { mutableStateOf(1.0f) }
    var isHoldingForSpeed by remember { mutableStateOf(false) }
    // While a long-press hold is speeding playback, a horizontal drag adjusts
    // the hold speed continuously from 2x to 4x. The 2x range is the run from
    // the press point to the right edge of the screen — NOT the full screen
    // width. The old mapping added dragAmount / width * 2f per move, so
    // reaching 4x needed a full screen width of rightward drag, but the
    // finger starts at the press point and can only travel width - pressX
    // to the right (a press at 65% width capped at 2.7x). Anchoring the
    // range at the press point makes dragging to the right edge 4x from
    // any press point; dragging back left lowers the speed toward 2x.
    // Applied by the passive hold observer below, never by a drag detector:
    // a detector that consumes moves cancels the tap detector's press scope,
    // which used to restore the speed mid-gesture (see onPress below).
    val adjustHoldSpeed by rememberUpdatedState { x: Float, pressX: Float, width: Float ->
        // Guard against a press exactly on the right edge (run would be 0).
        val run = (width - pressX).coerceAtLeast(1f)
        playbackSpeed = (2f + (x - pressX) / run * 2f).coerceIn(2f, 4f)
    }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    var brightnessLevel by remember(context) {
        mutableStateOf(try {
            (context as? Activity)?.window?.attributes?.screenBrightness?.takeIf { it >= 0f }
                ?: Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
        } catch (_: Exception) { 0.5f })
    }
    var volumeLevel by remember(audioManager) {
        mutableStateOf(try {
            val max = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 1
            (audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0).toFloat() / max
        } catch (_: Exception) { 0.5f })
    }
    var showBrightnessIndicator by remember { mutableStateOf(false) }
    var showVolumeIndicator by remember { mutableStateOf(false) }
    var brightnessInteraction by remember { mutableLongStateOf(0L) }
    var volumeInteraction by remember { mutableLongStateOf(0L) }
    val showSpeedDropdownHolder = externalShowSpeedDialog ?: remember { mutableStateOf(false) }
    var showSpeedDropdown by showSpeedDropdownHolder
    var hasMarkedAsWatched by remember { mutableStateOf(false) }

    // Track selection state
    val showTrackSelectionDialogHolder = externalShowSettingsDialog ?: remember { mutableStateOf(false) }
    var showTrackSelectionDialog by showTrackSelectionDialogHolder
    var currentTracks by remember { mutableStateOf(Tracks.EMPTY) }
    var trackSelector by remember { mutableStateOf<DefaultTrackSelector?>(null) }
    val controlsInteractive = showControls && (!isTv || playerError == null || isRetrying) && !isLocked

    // On phones and predictive-back devices too: Back hides first, then exits.
    // Dialogs handle their own Back; the error panel retains its Back action.
    // While locked, Back unlocks instead of hiding or exiting.
    BackHandler(enabled = isLocked) {
        markInteraction()
        isLocked = false
        showControls = true
    }
    BackHandler(enabled = showControls && !isLocked && !showTrackSelectionDialog &&
        !showSpeedDropdown && playerError == null) {
        markInteraction()
        showControls = false
    }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(isTv, controlsInteractive) {
        if (isTv && !controlsInteractive) focusManager.clearFocus(force = true)
    }

    // The player is a separate activity: enter the overlay on a real OK-action, and
    // restore the launching button when a popup is dismissed with Back or OK.
    LaunchedEffect(isTv, showControls, playerError) {
        if (isTv && showControls && playerError == null &&
            !showTrackSelectionDialog && !showSpeedDropdown) {
            withFrameNanos { }
            try { playFocusRequester.requestFocus() } catch (_: IllegalStateException) { }
        }
    }
    fun restorePlayerControl(requester: FocusRequester) {
        if (isTv) scope.launch {
            withFrameNanos { }
            try { requester.requestFocus() } catch (_: IllegalStateException) { }
        }
    }

    // Predefined playback speed options — round 31 adds 2.25x, 2.75x
    // and 3.25x; 4.0x stays the maximum.
    val speedOptions = remember {
        listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.25f,
            2.5f, 2.75f, 3.0f, 3.25f, 3.5f, 3.75f, 4.0f)
    }
    
    // Load font settings
    val fontSettings = remember(context) {
        try {
            StorageUtils.loadFontSettings(context)
        } catch (e: Exception) {
            com.namaplay.app.data.model.FontSettings.DEFAULT
        }
    }
    
    // Media3 subtitles and the Compose player labels use the same locale-aware
    // family as the app. A missing optional TTF safely uses system glyph fallback.
    val appLanguage = LanguageUtils.getSavedLanguage(context)
    val playerFontFamily = FontManager.loadFontFamily(context, fontSettings, appLanguage)
    
    // Load video player settings (without affecting playback speed)
    val videoPlayerSettings = remember(context) {
        try {
            StorageUtils.loadVideoPlayerSettings(context)
        } catch (e: Exception) {
            com.namaplay.app.data.model.VideoPlayerSettings.DEFAULT
        }
    }
    
    // Load subtitle settings (mutable so they can be changed from the in-player settings dialog)
    var subtitleSettings by remember(context) {
        mutableStateOf(
            try {
                StorageUtils.loadSubtitleSettings(context)
            } catch (e: Exception) {
                SubtitleSettings.getDefaultSettings(context)
            }
        )
    }
    
    // Update and persist subtitle settings so the change is shared with the Settings screen
    fun updateSubtitleSettings(newSettings: SubtitleSettings) {
        markInteraction()
        subtitleSettings = newSettings
        try {
            StorageUtils.saveSubtitleSettings(context, newSettings)
        } catch (e: Exception) {
            // Ignore storage errors
        }
    }

    // Round 14 — the typeface for real subtitles (CaptionStyleCompat,
    // via applySubtitleSettings). A dedicated subtitle font set in
    // Player settings wins; otherwise it falls back to the app font
    // (the pre-round-14 behaviour). Keyed on subtitleSettings so a
    // change made in the in-player dialog re-resolves at once; the
    // PlayerView update block below re-applies it on every change.
    val customTypeface = remember(context, subtitleSettings, fontSettings, appLanguage) {
        FontManager.loadSubtitleTypeface(context, subtitleSettings, fontSettings, appLanguage)
    }
    // Round 76, item 11: Compose family for the same resolution, used by
    // SubtitleOverlay (the visible renderer; see applySubtitleSettings).
    val subtitleFontFamily = remember(context, subtitleSettings, fontSettings, appLanguage) {
        FontManager.loadFontFamily(context, subtitleSettings, fontSettings, appLanguage)
            ?: FontFamily.Default
    }

    // Uploaded external subtitle (.srt/.vtt), applied to the current media item
    // without rebuilding it (rebuilding the remembered media item would release
    // the player in the DisposableEffect below).
    var uploadedSubtitleName by remember { mutableStateOf<String?>(null) }
    var uploadedSubtitleConfig by remember { mutableStateOf<MediaItem.SubtitleConfiguration?>(null) }
    
    val uri = remember(videoUrl) { Uri.parse(videoUrl.trim()) }
    val validUrl = (uri.scheme.equals("https", ignoreCase = true) ||
        uri.scheme.equals("http", ignoreCase = true)) && !uri.host.isNullOrBlank()
    val mediaItem = remember(videoUrl, sourceType) {
        if (validUrl) MediaItem.Builder().setUri(uri).apply {
            PlaybackSupport.mimeType(sourceType)?.let { setMimeType(it) }
        }.build() else null
    }

    fun mediaItemWithSubtitle(): MediaItem? {
        val base = mediaItem ?: return null
        val config = uploadedSubtitleConfig ?: return base
        return base.buildUpon().setSubtitleConfigurations(listOf(config)).build()
    }

    val exoPlayer = remember(context, videoUrl, sourceType, userAgent, referer, videoPlayerSettings.bufferPreset) {
        if (mediaItem == null) null else try {
            val selector = DefaultTrackSelector(context)
            trackSelector = selector

            // Use the same headers for the stream, redirects and HLS segments.
            val httpDataSourceFactory = androidx.media3.datasource.DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(30000)
                .setReadTimeoutMs(30000)
            if (!userAgent.isNullOrBlank()) {
                httpDataSourceFactory.setUserAgent(userAgent)
            }
            if (!referer.isNullOrBlank()) {
                httpDataSourceFactory.setDefaultRequestProperties(mapOf("Referer" to referer))
            }
            val dataSourceFactory = androidx.media3.datasource.DefaultDataSource.Factory(context, httpDataSourceFactory)
            val mediaSourceFactory = androidx.media3.exoplayer.source.DefaultMediaSourceFactory(dataSourceFactory)

            ExoPlayer.Builder(context)
                // Take audio focus (duck/pause for calls and other apps)
                // and pause when headphones are unplugged instead of
                // blasting through the speaker.
                .setAudioAttributes(
                    androidx.media3.common.AudioAttributes.Builder()
                        .setUsage(androidx.media3.common.C.USAGE_MEDIA)
                        .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MOVIE)
                        .build(),
                    /* handleAudioFocus = */ true
                )
                .setHandleAudioBecomingNoisy(true)
                .setTrackSelector(selector)
                .setMediaSourceFactory(mediaSourceFactory)
                // Round 24 — the saved buffer preset really tunes buffering:
                // DefaultLoadControl built from the preset's durations, so a
                // weak-connection preset buffers much further ahead and a
                // data-saving one stops downloading ahead early. The player
                // is (re)created with the preset saved at that moment, so a
                // change applies from the next video played.
                .setLoadControl(videoPlayerSettings.bufferPreset.createLoadControl())
                .build()
        } catch (e: Exception) {
            Log.e("VideoPlayerActivity", "Unable to create player: ${e.javaClass.simpleName}")
            null
        }
    }

    val trackListener = remember(exoPlayer) {
        object : Player.Listener {
            override fun onTracksChanged(tracks: Tracks) {
                currentTracks = tracks
            }
        }
    }

    // Round 76, item 11: current cues for SubtitleOverlay, fed by the
    // player itself so timing/track selection are unchanged.
    var currentCues by remember(exoPlayer) { mutableStateOf<List<Cue>>(emptyList()) }
    val cueListener = remember(exoPlayer) {
        object : Player.Listener {
            override fun onCues(cueGroup: CueGroup) {
                currentCues = cueGroup.cues
            }
        }
    }

    // Keep the desired play/pause state in sync (including TV media keys).
    LaunchedEffect(isPlaying, exoPlayer) {
        try {
            exoPlayer?.playWhenReady = isPlaying
        } catch (_: Exception) {
            // The player may have been released while leaving the activity.
        }
    }
    
    // Update playback speed when it changes
    LaunchedEffect(playbackSpeed, exoPlayer) {
        try {
            exoPlayer?.setPlaybackSpeed(playbackSpeed)
        } catch (e: Exception) {
            // Ignore playback speed errors
        }
    }
    
    // Round 88 — one place that turns the pure decisions in
    // PlayerControlsAutoHide.kt into overlay visibility, reading the
    // live player/state at event time. Buffering with playWhenReady
    // true hides the controls (spinner only) unless locked, a
    // panel/dialog is open, scrubbing, a double-tap seek or a
    // hold-for-speed gesture is in flight, or an error/retry owns
    // the overlay; a genuine pause shows them. Tap-to-show is the
    // gesture handler below, untouched.
    fun currentPlaybackPhase(): ControlsPlaybackPhase =
        when (exoPlayer?.playbackState) {
            Player.STATE_BUFFERING -> ControlsPlaybackPhase.BUFFERING
            Player.STATE_READY -> ControlsPlaybackPhase.READY
            Player.STATE_ENDED -> ControlsPlaybackPhase.ENDED
            else -> ControlsPlaybackPhase.IDLE
        }
    fun applyControlsDecision(decision: ControlsVisibilityDecision) {
        when (decision) {
            ControlsVisibilityDecision.SHOW -> showControls = true
            ControlsVisibilityDecision.HIDE -> showControls = false
            ControlsVisibilityDecision.KEEP -> Unit
        }
    }
    fun bufferingDecision(): ControlsVisibilityDecision =
        bufferingControlsDecision(
            playWhenReady = exoPlayer?.playWhenReady ?: isPlaying,
            isLocked = isLocked,
            isPanelOrDialogOpen = showTrackSelectionDialog || showSpeedDropdown,
            isScrubbing = isSeeking,
            isDoubleTapSeekActive = doubleTapSeekActive,
            isHoldingForSpeed = isHoldingForSpeed,
            hasPlayerError = playerError != null,
            isRetrying = isRetrying
        )

    // Listen to player events and handle cleanup
    val playerListener = remember(exoPlayer) {
        object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                // playWhenReady alone stays true during buffering, so
                // this callback alone cannot tell a stall from a
                // genuine pause — stoppedPlayingControlsDecision
                // checks playWhenReady + phase (round 88).
                actuallyPlaying = playing
                if (playing) {
                    // Playback resumed after a double-tap seek: the
                    // suppression window ends here (Item D).
                    doubleTapSeekActive = false
                    markInteraction()
                    onPlaybackStarted()
                    exoPlayer?.let { onSavePlayback(it, false) }
                } else {
                    // Round 88: a buffering stall (playWhenReady true)
                    // hides the controls instead of popping them for
                    // the whole stall; a genuine pause, ended, idle
                    // or a suppression still shows them, and a
                    // double-tap seek / error / retry / open panel /
                    // locked / scrubbing keeps visibility as it is.
                    applyControlsDecision(
                        stoppedPlayingControlsDecision(
                            playWhenReady = exoPlayer?.playWhenReady ?: isPlaying,
                            phase = currentPlaybackPhase(),
                            isLocked = isLocked,
                            isPanelOrDialogOpen = showTrackSelectionDialog ||
                                showSpeedDropdown,
                            isScrubbing = isSeeking,
                            isDoubleTapSeekActive = doubleTapSeekActive,
                            isHoldingForSpeed = isHoldingForSpeed,
                            hasPlayerError = playerError != null,
                            isRetrying = isRetrying
                        )
                    )
                }
                // Only mark an episode watched after media actually starts playing.
                if (playing && !hasMarkedAsWatched && seriesId != null && seasonId != null && episodeId != null) {
                    try {
                        StorageUtils.saveWatchedEpisode(context, WatchedEpisode(seriesId, seasonId, episodeId))
                        hasMarkedAsWatched = true
                    } catch (_: Exception) {
                        // A storage failure must not interrupt playback.
                    }
                }
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                // Also reflect TV/media-key changes made directly on the ExoPlayer.
                if (!isSeeking) isPlaying = playWhenReady
                if (!playWhenReady) {
                    showControls = true
                    exoPlayer?.let { onSavePlayback(it, false) }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                // Round 51, item 1: the centre spinner tracks
                // STATE_BUFFERING exactly — up on initial load, a
                // network stall or a seek rebuffer, down the moment
                // STATE_READY (or ENDED/IDLE) arrives.
                isBuffering = playbackState == Player.STATE_BUFFERING
                try {
                    if (playbackState == Player.STATE_READY) {
                        duration = exoPlayer?.duration?.takeIf { it > 0L } ?: 0L
                        bufferedPosition = exoPlayer?.bufferedPosition?.coerceAtLeast(0L) ?: 0L
                        // Seek only once the media is ready and known to be seekable.
                        val resumeAt = pendingResumeMs
                        if (resumeAt != null) {
                            pendingResumeMs = null
                            exoPlayer?.let { player ->
                                if (player.isCurrentMediaItemSeekable) {
                                    val target = if (duration > 0L)
                                        resumeAt.coerceAtMost((duration - 1_000L).coerceAtLeast(0L))
                                    else resumeAt
                                    if (target > 0L) {
                                        player.seekTo(target)
                                        currentPosition = target
                                        Toast.makeText(context, context.getString(R.string.resuming_at,
                                            formatTime(target).localizeDigits(appLanguage)), Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        }
                        // Keep the error visible until Media3 actually loads a playable stream.
                        isRetrying = false
                        playerError = null
                    } else if (playbackState == Player.STATE_ENDED) {
                        exoPlayer?.let { onSavePlayback(it, true) }
                        isPlaying = false
                        showControls = true
                    } else if (playbackState == Player.STATE_BUFFERING) {
                        // Round 88: buffering with playWhenReady true
                        // hides the controls (centre spinner only) —
                        // it used to force-show them for the whole
                        // stall. Locked, an open panel/dialog,
                        // scrubbing, a double-tap seek, hold-for-speed
                        // and an error/retry in flight keep the
                        // current visibility; buffering while paused
                        // shows them. A tap during the stall shows
                        // them again and auto-hide hides them again.
                        applyControlsDecision(bufferingDecision())
                    }
                } catch (e: Exception) {
                    // Ignore duration errors
                }
            }
            
            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                try {
                    if (!isSeeking) {
                        currentPosition = exoPlayer?.currentPosition ?: 0L
                    }
                } catch (e: Exception) {
                    // Ignore position errors
                }
            }
            
            override fun onPlayerError(error: PlaybackException) {
                val status = playbackHttpStatus(error)
                Log.w("VideoPlayerActivity", "Playback failed: code=${error.errorCode}, HTTP=$status")
                playerError = error
                // Round 51, item 1: an error ends buffering; the
                // spinner then follows isRetrying (retry in flight)
                // or gives way to the error panel (retries exhausted).
                isBuffering = false
                isRetrying = autoRetryCount < PlaybackSupport.MAX_AUTO_RETRIES &&
                    PlaybackSupport.shouldAutoRetry(error.errorCode, status)
                showControls = true
            }
        }
    }
    
    // Register listeners before prepare(), so even a fast media failure is reported.
    DisposableEffect(exoPlayer, mediaItem) {
        val player = exoPlayer
        val item = mediaItem
        if (player != null && item != null) {
            player.addListener(trackListener)
            player.addListener(playerListener)
            player.addListener(cueListener)
            currentCues = player.currentCues.cues
            try {
                onPlayerReady(player)
                player.setMediaItem(item)
                player.playWhenReady = isPlaying
                player.setPlaybackSpeed(playbackSpeed)
                player.prepare()
            } catch (e: Exception) {
                Log.e("VideoPlayerActivity", "Unable to prepare player: ${e.javaClass.simpleName}")
                playerError = PlaybackException("Unable to prepare player", e, PlaybackException.ERROR_CODE_UNSPECIFIED)
                showControls = true
            }
        }
        onDispose {
            player?.let { onSavePlayback(it, false) }
            player?.removeListener(trackListener)
            player?.removeListener(playerListener)
            player?.removeListener(cueListener)
            player?.release()
        }
    }

    // A failed load is retried at most twice. This effect is canceled on a new error,
    // successful load, source change or when the player screen is closed.
    LaunchedEffect(playerError, exoPlayer, mediaItem) {
        val error = playerError ?: return@LaunchedEffect
        val player = exoPlayer ?: return@LaunchedEffect
        val item = mediaItemWithSubtitle() ?: return@LaunchedEffect
        if (autoRetryCount >= PlaybackSupport.MAX_AUTO_RETRIES ||
            !PlaybackSupport.shouldAutoRetry(error.errorCode, playbackHttpStatus(error))
        ) {
            isRetrying = false
            return@LaunchedEffect
        }
        isRetrying = true
        delay(2000L * (autoRetryCount + 1))
        autoRetryCount++
        try {
            prepareMediaAgain(player, item)
            player.playWhenReady = isPlaying
            // Keep showing "Retrying" until STATE_READY or the next failure.
        } catch (e: Exception) {
            Log.e("VideoPlayerActivity", "Unable to retry player: ${e.javaClass.simpleName}")
            autoRetryCount = PlaybackSupport.MAX_AUTO_RETRIES
            isRetrying = false
        }
    }

    // The TV remote must focus a real button when automatic retries are exhausted.
    LaunchedEffect(playerError, isRetrying) {
        val showError = playerError != null && !isRetrying
        externalShowPlaybackError?.value = showError
        if (showError && exoPlayer != null) {
            withFrameNanos { }
            try { retryFocusRequester.requestFocus() } catch (_: IllegalStateException) { }
        }
    }

    // A server that accepts a connection but never supplies playable media must not
    // leave "Retrying" on screen indefinitely either.
    LaunchedEffect(playerError, isRetrying, exoPlayer) {
        val player = exoPlayer ?: return@LaunchedEffect
        if (playerError != null && isRetrying) {
            delay(45_000L)
            if (isRetrying && player.playbackState != Player.STATE_READY) {
                autoRetryCount = PlaybackSupport.MAX_AUTO_RETRIES
                isRetrying = false
                showControls = true
                player.stop()
            }
        }
    }

    // Persist the actual player position periodically; never persist a scrubbing preview.
    LaunchedEffect(exoPlayer, playbackEntry) {
        val player = exoPlayer ?: return@LaunchedEffect
        if (playbackEntry == null) return@LaunchedEffect
        while (true) {
            delay(5_000L)
            if (player.isPlaying) onSavePlayback(player, false)
        }
    }

    // Keep position and buffered progress in sync, including when paused or buffering.
    // Poll less often when controls are hidden; scrubbing owns the preview position.
    LaunchedEffect(exoPlayer, showControls, isSeeking) {
        val player = exoPlayer ?: return@LaunchedEffect
        while (true) {
            delay(if (showControls) 250L else 1000L)
            if (!isSeeking) {
                try {
                    currentPosition = player.currentPosition.coerceAtLeast(0L)
                    bufferedPosition = player.bufferedPosition.coerceAtLeast(0L)
                    duration = player.duration.takeIf { it > 0L } ?: 0L
                } catch (_: IllegalStateException) {
                    // The player may have been released while leaving the activity.
                }
            }
        }
    }
    
    // Round 51, item 3 — auto-hide is a deadline loop (see
    // PlayerControlsAutoHide.kt), not a one-shot timer. Every isActive
    // input is a key below, so the effect relaunches the moment a
    // blocking condition clears (unpause, dialog closed, seek/hold
    // finished, error gone); the player's live playWhenReady/phase
    // and the last-interaction deadline are polled inside the loop
    // instead of being sampled once at launch. Round 88: buffering
    // with playWhenReady true may hide, so controls a tap showed
    // during a stall hide again after the delay instead of staying
    // up for the whole stall. While paused/ended, a panel or the
    // speed dropdown is open, or an error/retry is showing,
    // isActive is false and the controls stay. Locked is not a
    // blocker here: the lock icon keeps its show/auto-hide cycle.
    LaunchedEffect(exoPlayer, showControls, isPlaying, isSeeking,
        isHoldingForSpeed, showTrackSelectionDialog, showSpeedDropdown,
        playerError, isRetrying) {
        awaitControlsAutoHide(
            lastInteractionNanos = { lastInteraction },
            isActive = {
                showControls && isPlaying && !isSeeking && !isHoldingForSpeed &&
                    !showTrackSelectionDialog && !showSpeedDropdown &&
                    playerError == null && !isRetrying
            },
            // Read straight from the player, not the listener-fed
            // actuallyPlaying flag. Round 88: buffering with
            // playWhenReady true can hide (tap during a stall
            // auto-hides again); pause/ended/idle/error/retry cannot.
            canHide = {
                canAutoHideControls(
                    playWhenReady = exoPlayer?.playWhenReady == true,
                    phase = currentPlaybackPhase(),
                    hasPlayerError = playerError != null,
                    isRetrying = isRetrying
                )
            },
            hide = { showControls = false },
            nowNanos = { SystemClock.elapsedRealtimeNanos() }
        )
    }
    
    // Hide forward/rewind indicators after a delay
    LaunchedEffect(showForwardIndicator) {
        try {
            if (showForwardIndicator) {
                delay(500) // Hide after 500ms
                showForwardIndicator = false
            }
        } catch (e: Exception) {
            // Ignore delay errors
        }
    }
    
    LaunchedEffect(showRewindIndicator) {
        try {
            if (showRewindIndicator) {
                delay(500) // Hide after 500ms
                showRewindIndicator = false
            }
        } catch (e: Exception) {
            // Ignore delay errors
        }
    }

    // Each gesture indicator has its own countdown; revealing or fading the
    // playback controls never cancels either brightness or volume feedback.
    LaunchedEffect(brightnessInteraction) {
        if (showBrightnessIndicator) {
            delay(1_200L)
            showBrightnessIndicator = false
        }
    }
    LaunchedEffect(volumeInteraction) {
        if (showVolumeIndicator) {
            delay(1_200L)
            showVolumeIndicator = false
        }
    }

    fun subtitleFileName(uri: Uri): String {
        return try {
            context.contentResolver.query(
                uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) cursor.getString(index) else null
                } else null
            } ?: uri.lastPathSegment.orEmpty()
        } catch (_: Exception) {
            uri.lastPathSegment.orEmpty()
        }
    }

    fun subtitleMimeFor(uri: Uri, name: String): String? {
        return when {
            name.endsWith(".srt", ignoreCase = true) -> MimeTypes.APPLICATION_SUBRIP
            name.endsWith(".vtt", ignoreCase = true) -> MimeTypes.TEXT_VTT
            else -> when (context.contentResolver.getType(uri)) {
                "application/x-subrip", "text/plain" -> MimeTypes.APPLICATION_SUBRIP
                "text/vtt" -> MimeTypes.TEXT_VTT
                else -> null
            }
        }
    }

    /** Loads an uploaded .srt/.vtt file as an external subtitle track, keeping the position. */
    fun loadUploadedSubtitle(uri: Uri) {
        markInteraction()
        val player = exoPlayer ?: return
        val name = subtitleFileName(uri)
        val mime = subtitleMimeFor(uri, name)
        if (mime == null) {
            Toast.makeText(context, context.getString(R.string.subtitle_upload_failed),
                Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val config = MediaItem.SubtitleConfiguration.Builder(uri)
                .setMimeType(mime)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            uploadedSubtitleConfig = config
            // Re-enable the text track in case the user had previously picked None.
            val selector = trackSelector
            selector?.setParameters(
                selector.buildUponParameters().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            )
            val item = mediaItem?.buildUpon()?.setSubtitleConfigurations(listOf(config))?.build()
                ?: return
            val resumeAt = player.currentPosition.takeIf {
                it > 0L && player.isCurrentMediaItemSeekable
            } ?: C.TIME_UNSET
            player.setMediaItem(item, resumeAt)
            player.prepare()
            player.playWhenReady = isPlaying
            uploadedSubtitleName = name
            Toast.makeText(context, context.getString(R.string.subtitle_upload_loaded, name),
                Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Log.e("VideoPlayerActivity", "Unable to load subtitle: ${e.javaClass.simpleName}")
            Toast.makeText(context, context.getString(R.string.subtitle_upload_failed),
                Toast.LENGTH_SHORT).show()
        }
    }

    val subtitlePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> if (uri != null) loadUploadedSubtitle(uri) }

    fun retryPlayback() {
        markInteraction()
        val player = exoPlayer ?: return
        val item = mediaItemWithSubtitle() ?: return
        autoRetryCount = 0 // A deliberate tap starts a fresh, bounded attempt.
        isRetrying = true
        isPlaying = true
        try {
            prepareMediaAgain(player, item)
            player.playWhenReady = true
        } catch (e: Exception) {
            Log.e("VideoPlayerActivity", "Unable to retry player: ${e.javaClass.simpleName}")
            isRetrying = false
        }
    }

    // Round 29 — save the current frame (PixelCopy off the PlayerView's
    // SurfaceView; see utils/PlayerScreenshot.kt). Never crashes: a
    // missing surface or a failed copy/save just shows a toast.
    fun captureScreenshot() {
        markInteraction()
        val view = playerViewHolder.view
        if (view == null) {
            Toast.makeText(
                context,
                context.getString(R.string.player_screenshot_unavailable),
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        capturePlayerFrame(context, view) { success ->
            Toast.makeText(
                context,
                context.getString(
                    if (success) R.string.player_screenshot_saved
                    else R.string.player_screenshot_failed
                ),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // Round 29 — Picture-in-Picture. The aspect ratio comes from the
    // playing video; extreme ratios fall back to 16:9 (PiP only accepts
    // roughly 0.42-2.39). Guarded: no PiP on API < 26, on devices without
    // the PiP feature (e.g. TV), or while the activity is finishing.
    fun enterPictureInPicture() {
        markInteraction()
        val activity = context as? Activity
        if (activity == null) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            Toast.makeText(
                context,
                context.getString(R.string.player_pip_unsupported),
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        if (activity.isFinishing || activity.isDestroyed ||
            !activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            Toast.makeText(
                context,
                context.getString(R.string.player_pip_unsupported),
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        val videoSize = try { exoPlayer?.videoSize } catch (_: Exception) { null }
        val aspectRatio = if (videoSize != null && videoSize.width > 0 && videoSize.height > 0) {
            val ratio = videoSize.width.toFloat() / videoSize.height
            if (ratio in 0.42f..2.39f) Rational(videoSize.width, videoSize.height)
            else Rational(16, 9)
        } else {
            Rational(16, 9)
        }
        try {
            val entered = activity.enterPictureInPictureMode(
                PictureInPictureParams.Builder().setAspectRatio(aspectRatio).build()
            )
            if (!entered) {
                Toast.makeText(
                    context,
                    context.getString(R.string.player_pip_unsupported),
                    Toast.LENGTH_SHORT
                ).show()
            }
        } catch (_: Exception) {
            Toast.makeText(
                context,
                context.getString(R.string.player_pip_unsupported),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // Round 29 — orientation toggle (round 30: state fix). The manifest
    // already declares orientation|screenSize|screenLayout|smallestScreenSize
    // in configChanges, so changing requestedOrientation does NOT recreate
    // the activity, and the remembered ExoPlayer (keyed on url/source,
    // never on orientation) keeps playing from the same position.
    // Round 30: the toggle reads isPortrait from the explicit state above
    // and updates it on the same tap, so the next tap sees what this tap
    // did — every tap toggles, in both directions, repeatedly.
    fun toggleOrientation() {
        markInteraction()
        val activity = context as? Activity ?: return
        val toPortrait = !isPortrait
        activity.requestedOrientation = if (toPortrait) {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
        isPortrait = toPortrait
    }

    // Round 31: cycle the video resize mode Fit -> Fill -> Zoom -> Fit.
    // Fit shows the whole frame (black bars possible); Fill stretches
    // the frame to the screen (aspect may distort); Zoom scales the
    // frame to fill the screen and crops the overflow (aspect kept).
    // The mode is applied to the PlayerView directly and announced
    // with a toast, so the current mode is always visible; the icon
    // in the actions row changes with the mode too.
    fun resizeModeLabel(mode: Int): String = context.getString(
        when (mode) {
            AspectRatioFrameLayout.RESIZE_MODE_FILL -> R.string.player_resize_fill
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> R.string.player_resize_zoom
            else -> R.string.player_resize_fit
        }
    )

    fun cycleResizeMode() {
        markInteraction()
        val next = when (resizeMode) {
            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
        resizeMode = next
        try {
            (playerViewHolder.view as? PlayerView)?.resizeMode = next
        } catch (_: Exception) {
            // The AndroidView update block below re-applies the mode.
        }
        Toast.makeText(
            context,
            context.getString(R.string.player_resize_toast, resizeModeLabel(next)),
            Toast.LENGTH_SHORT
        ).show()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                try {
                    detectTapGestures(
                        // NOTE: this intentionally does NOT restore the hold
                        // speed. The press scope is cancelled as soon as any
                        // other detector consumes a move, so a restore here
                        // fired mid-gesture and killed hold-drag speed. The
                        // passive hold observer below owns the whole hold
                        // lifecycle and restores exactly once, on release.
                        // Round 31: no markInteraction() here. The press
                        // fires on every down, so the two downs of a
                        // double-tap seek reset the auto-hide timer and the
                        // controls kept re-appearing / staying up while
                        // seeking. Every gesture that should keep the
                        // controls alive resets the timer in its own
                        // handler instead: onTap (single tap), onLongPress
                        // (hold speed), the drag detectors, the seek bar.
                        onPress = {
                        },
                        onLongPress = {
                            markInteraction()
                            // Holding the video temporarily plays at 2x; release
                            // restores the user's previous speed, even on cancel.
                            // A horizontal drag while holding adjusts 2x..4x.
                            if (exoPlayer?.isPlaying == true && !isSeeking && !isLocked &&
                                !showTrackSelectionDialog && !showSpeedDropdown && !isHoldingForSpeed) {
                                speedBeforeHold = playbackSpeed
                                isHoldingForSpeed = true
                                playbackSpeed = 2.0f
                            }
                        },
                        onDoubleTap = { offset ->
                            if (isLocked) return@detectTapGestures
                            // Round 31: no markInteraction() here (and none
                            // in the delayed reset below). A double-tap seek
                            // must not show the controls and must not reset
                            // the auto-hide timer: hidden stays hidden,
                            // visible hides on its original schedule. The
                            // seek discs are the only feedback. The
                            // non-seekable fallback below still shows the
                            // controls, because then there is no seek at all.
                            // Calculate if the tap is on the left or right side
                            val screenWidth = size.width
                            val tapX = offset.x
                            
                            // Store the playing state before seeking
                            wasPlayingBeforeSeek = isPlaying
                            isSeeking = true
                            // Round 32: the seek below rebuffers on remote
                            // streams — suppress the listener's show-controls
                            // paths until playback resumes (Item D).
                            doubleTapSeekActive = true
                            
                            if (tapX < screenWidth / 2) {
                                // Left side - rewind specified seconds
                                try {
                                    exoPlayer?.let { player ->
                                        val seekTimeMs = videoPlayerSettings.seekTimeSeconds * 1000L
                                        val newPosition = (player.currentPosition - seekTimeMs).coerceAtLeast(0L)
                                        if (player.isCurrentMediaItemSeekable) {
                                            player.seekTo(newPosition)
                                            currentPosition = newPosition
                                            showRewindIndicator = true
                                            // Keep playing if playback was active before seeking.
                                            if (wasPlayingBeforeSeek) player.playWhenReady = true
                                        } else {
                                            showControls = true
                                        }
                                    }
                                } catch (e: Exception) {
                                    // Ignore seek errors
                                }
                            } else {
                                // Right side - forward specified seconds
                                try {
                                    exoPlayer?.let { player ->
                                        val seekTimeMs = videoPlayerSettings.seekTimeSeconds * 1000L
                                        val end = player.duration.takeIf { it > 0L }
                                        val newPosition = (player.currentPosition.coerceAtLeast(0L) + seekTimeMs)
                                            .let { if (end != null) it.coerceAtMost(end) else it }
                                        if (player.isCurrentMediaItemSeekable) {
                                            player.seekTo(newPosition)
                                            currentPosition = newPosition
                                            showForwardIndicator = true
                                            if (wasPlayingBeforeSeek) player.playWhenReady = true
                                        } else {
                                            showControls = true
                                        }
                                    }
                                } catch (e: Exception) {
                                    // Ignore seek errors
                                }
                            }
                            
                            // Reset seeking state after a short delay using a coroutine scope
                            scope.launch {
                                try {
                                    delay(500) // Reset after 500ms
                                    isSeeking = false
                                    // Round 32: the seek-triggered buffering
                                    // has fired by now if it was going to —
                                    // end the suppression window (Item D).
                                    doubleTapSeekActive = false
                                    // Round 31: no markInteraction() here —
                                    // the double-tap seek must not reset the
                                    // auto-hide timer (see onDoubleTap above).
                                    // Restore the playing state after seeking is finished
                                    try {
                                        exoPlayer?.playWhenReady = wasPlayingBeforeSeek
                                        // Update isPlaying state to match the player's actual state
                                        isPlaying = wasPlayingBeforeSeek
                                    } catch (e: Exception) {
                                        // Ignore errors
                                    }
                                } catch (e: Exception) {
                                    // Ignore delay errors
                                }
                            }
                        },
                        onTap = {
                            // While locked a tap only reveals/hides the controls
                            // (including the small lock icon). Seeking, dialogs
                            // and gestures stay disabled by their own guards.
                            markInteraction()
                            showControls = !showControls
                        }
                    )
                } catch (e: Exception) {
                    // Ignore gesture detection errors
                }
            }
            .pointerInput(Unit) {
                // Passive observer that owns the long-press hold-speed
                // lifecycle: press -> hold (2x) -> horizontal drag (2x..4x)
                // -> release (restore the pre-hold speed exactly once).
                //
                // Why not detectTapGestures.onPress + a drag detector (round 1)?
                // When the drag detector consumed a move, detectTapGestures
                // treated the gesture as cancelled and its onPress finally
                // block ran mid-gesture, restoring the speed and clearing
                // isHoldingForSpeed, so later drags did nothing. This observer
                // never consumes anything and reads events in the Initial pass
                // (before any Main-pass consumption), so no other detector can
                // cancel it or hide a move from it. The live speed is shown by
                // the "%.2fx" indicator at the top while holding.
                awaitEachGesture {
                    val down = awaitFirstDown(pass = PointerEventPass.Initial)
                    val pressX = down.position.x
                    var lastX = pressX
                    var event: PointerEvent
                    do {
                        event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change != null) {
                            if (isHoldingForSpeed) {
                                // Absolute position anchored at the press point:
                                // the 2x range is pressX -> right edge, so
                                // dragging to the edge always reaches 4x.
                                if (change.position.x != lastX) {
                                    markInteraction()
                                    adjustHoldSpeed(change.position.x, pressX, size.width.toFloat())
                                }
                            }
                            lastX = change.position.x
                        }
                    } while (event.changes.any { it.id == down.id && it.pressed })
                    // Pointer up (or cancelled): restore the pre-hold speed
                    // exactly once. The flag is cleared here, so a restore
                    // from anywhere else would be a no-op.
                    if (isHoldingForSpeed) {
                        playbackSpeed = speedBeforeHold
                        isHoldingForSpeed = false
                        markInteraction()
                    }
                }
            }
            .pointerInput(showControls) {
                // Vertical swipes adjust brightness (left) or music volume
                // (right). While the controls are up they only start in the
                // top ~72% of the screen, so seek-bar drags and button taps
                // below are never stolen; taps are unaffected either way.
                // Drags starting on the seek bar are consumed by the bar itself.
                //
                // Direction lock (round 29): the old detectVerticalDragGestures
                // fired as soon as the VERTICAL displacement alone passed
                // touch slop, with no regard for the horizontal displacement,
                // so the vertical drift of an ordinary horizontal swipe
                // claimed the gesture and changed the volume. This detector
                // stays undecided until one axis clearly dominates: a drag is
                // vertical only when |dy| > 1.5 * |dx| (steeper than ~56 deg
                // from horizontal); anything else locks to horizontal and is
                // never consumed here, so it can only seek (seek bar) and can
                // never leak into volume/brightness. Once locked, the
                // direction never changes for the rest of the gesture.
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val dragAllowed = !isLocked &&
                        (!showControls || down.position.y < size.height * 0.72f)
                    if (!dragAllowed) {
                        // Ignore the gesture without consuming anything.
                        var event: PointerEvent
                        do {
                            event = awaitPointerEvent()
                        } while (event.changes.any { it.id == down.id && it.pressed })
                        return@awaitEachGesture
                    }
                    val touchSlop = viewConfiguration.touchSlop
                    var totalX = 0f
                    var totalY = 0f
                    // 0 = undecided, 1 = vertical (brightness/volume),
                    // -1 = horizontal (seek only, never consumed here).
                    var direction = 0
                    var adjustingBrightness = true
                    var adjusting = false
                    fun finishAdjustment() {
                        markInteraction()
                        if (adjustingBrightness) brightnessInteraction = lastInteraction
                        else volumeInteraction = lastInteraction
                    }
                    var event: PointerEvent
                    do {
                        event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: continue
                        if (!change.pressed) break
                        val dx = change.position.x - change.previousPosition.x
                        val dy = change.position.y - change.previousPosition.y
                        totalX += dx
                        totalY += dy
                        if (direction == 0) {
                            val absX = kotlin.math.abs(totalX)
                            val absY = kotlin.math.abs(totalY)
                            if (maxOf(absX, absY) > touchSlop) {
                                direction = if (absY > absX * 1.5f) 1 else -1
                                if (direction == 1) {
                                    adjusting = true
                                    adjustingBrightness = down.position.x < size.width / 2f
                                    markInteraction()
                                    if (adjustingBrightness) {
                                        showBrightnessIndicator = true
                                        brightnessInteraction = lastInteraction
                                    } else {
                                        try {
                                            val max = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                                ?.coerceAtLeast(1) ?: 1
                                            volumeLevel = (audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC)
                                                ?: 0).toFloat() / max
                                        } catch (_: Exception) { }
                                        showVolumeIndicator = true
                                        volumeInteraction = lastInteraction
                                    }
                                }
                                // Horizontal lock: deliberately do nothing and
                                // consume nothing for the rest of the gesture.
                            }
                        } else if (direction == 1) {
                            change.consume()
                            markInteraction()
                            val step = dy / size.height.coerceAtLeast(1)
                            if (adjustingBrightness) {
                                brightnessLevel = (brightnessLevel - step).coerceIn(0f, 1f)
                                try {
                                    (context as? Activity)?.window?.let { window ->
                                        val attributes = window.attributes
                                        attributes.screenBrightness = brightnessLevel.coerceAtLeast(0.01f)
                                        window.attributes = attributes
                                    }
                                } catch (_: Exception) { }
                                brightnessInteraction = lastInteraction
                            } else {
                                volumeLevel = (volumeLevel - step).coerceIn(0f, 1f)
                                try {
                                    audioManager?.let { manager ->
                                        val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                        manager.setStreamVolume(AudioManager.STREAM_MUSIC,
                                            (volumeLevel * max).roundToInt(), 0)
                                    }
                                } catch (_: Exception) { }
                                volumeInteraction = lastInteraction
                            }
                        }
                    } while (event.changes.any { it.id == down.id && it.pressed })
                    if (adjusting) finishAdjustment()
                }
            }
    ) {
        if (exoPlayer == null) {
            LaunchedEffect(isTv) {
                if (isTv) {
                    withFrameNanos { }
                    try { backFocusRequester.requestFocus() } catch (_: IllegalStateException) { }
                }
            }
            Column(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(androidx.compose.ui.res.stringResource(R.string.player_playback_failed), color = Color.White)
                Text(
                    text = androidx.compose.ui.res.stringResource(
                        if (validUrl) R.string.player_init_error else R.string.player_invalid_url
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(12.dp)
                )
                Button(onClick = onBack, modifier = Modifier.focusRequester(backFocusRequester)
                    .heightIn(min = 48.dp).tvFocusBorder(CircleShape)) {
                    Text(androidx.compose.ui.res.stringResource(R.string.back))
                }
            }
            return@Box
        }
        
        // Video player
        AndroidView(
            factory = { ctx ->
                try {
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false // We're using our own controls
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        // Make the player view fill the entire screen
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        
                        // Apply subtitle settings (size + colours + font) to the player view
                        applySubtitleSettings(subtitleSettings, customTypeface)
                        // Round 29: keep the view for frame capture.
                        playerViewHolder.view = this
                    }
                } catch (e: Exception) {
                    // Return a simple view if PlayerView fails to initialize
                    View(ctx).apply {
                        setBackgroundColor(android.graphics.Color.BLACK)
                    }
                }
            },
            modifier = Modifier.fillMaxSize(),
            update = { playerView ->
                try {
                    // Re-apply subtitle styling whenever the settings change so
                    // changes made in the in-player dialog are visible instantly.
                    if (playerView is PlayerView) {
                        playerViewHolder.view = playerView
                        // Round 31: keep the chosen resize mode applied
                        // across recompositions (the factory only runs once).
                        playerView.resizeMode = resizeMode
                        playerView.applySubtitleSettings(subtitleSettings, customTypeface)
                    }
                } catch (e: Exception) {
                    // Ignore update errors
                }
            }
        )
        
        // Round 76, item 11: subtitles above the video, below every
        // control/indicator, rendered at the exact outline thickness.
        SubtitleOverlay(
            cues = currentCues,
            settings = subtitleSettings,
            fontFamily = subtitleFontFamily
        )

        // Rewind indicator — modern glass disc + seconds pill.
        // Round 31, item F: RotateLeft, the exact mirror of the
        // forward RotateRight below — both circular arrows, same
        // style. Was Icons.Default.Replay (circular retry-like
        // arrow) while forward used a plain arrow, so the pair
        // did not match.
        if (showRewindIndicator) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(glassFill(MaterialTheme.colorScheme.surfaceVariant))
                            .glassBorder(CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.RotateLeft,
                            contentDescription = androidx.compose.ui.res.stringResource(
                                R.string.player_rewind_seconds, videoPlayerSettings.seekTimeSeconds
                            ).localizeDigits(appLanguage),
                            tint = Color.White,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(glassFill(MaterialTheme.colorScheme.surfaceVariant))
                            .glassBorder(RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${videoPlayerSettings.seekTimeSeconds}s".localizeDigits(appLanguage),
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
        
        // Forward indicator — modern glass disc + seconds pill.
        // Round 31, item F: RotateRight, the exact mirror of the
        // rewind RotateLeft above. Was Icons.Default.Forward (a
        // plain straight arrow), which did not match the rewind
        // side's circular arrow.
        if (showForwardIndicator) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(glassFill(MaterialTheme.colorScheme.surfaceVariant))
                            .glassBorder(CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.RotateRight,
                            contentDescription = androidx.compose.ui.res.stringResource(
                                R.string.player_forward_seconds, videoPlayerSettings.seekTimeSeconds
                            ).localizeDigits(appLanguage),
                            tint = Color.White,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(glassFill(MaterialTheme.colorScheme.surfaceVariant))
                            .glassBorder(RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${videoPlayerSettings.seekTimeSeconds}s".localizeDigits(appLanguage),
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
        
        // Brightness indicator — modern glass card with level track bar.
        if (showBrightnessIndicator) {
            Column(
                Modifier.align(Alignment.CenterStart).padding(start = 24.dp)
                    .width(120.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(glassFill(MaterialTheme.colorScheme.surfaceVariant))
                    .glassBorder(RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.BrightnessMedium,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    "${(brightnessLevel * 100).roundToInt()}%".localizeDigits(appLanguage),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Box(
                    Modifier.fillMaxWidth().height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.White.copy(alpha = 0.25f))
                ) {
                    Box(
                        Modifier.fillMaxWidth(brightnessLevel.coerceIn(0f, 1f)).height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(videoPlayerSettings.progressColor))
                    )
                }
            }
        }
        // Volume indicator — modern glass card with level track bar.
        if (showVolumeIndicator) {
            Column(
                Modifier.align(Alignment.CenterEnd).padding(end = 24.dp)
                    .width(120.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(glassFill(MaterialTheme.colorScheme.surfaceVariant))
                    .glassBorder(RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.VolumeUp,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    "${(volumeLevel * 100).roundToInt()}%".localizeDigits(appLanguage),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Box(
                    Modifier.fillMaxWidth().height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.White.copy(alpha = 0.25f))
                ) {
                    Box(
                        Modifier.fillMaxWidth(volumeLevel.coerceIn(0f, 1f)).height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(videoPlayerSettings.progressColor))
                    )
                }
            }
        }
        if (isHoldingForSpeed) {
            Box(
                Modifier.align(Alignment.TopCenter).padding(top = 24.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    formatPlaybackSpeed(playbackSpeed, appLanguage),
                    color = Color.White, style = MaterialTheme.typography.titleMedium
                )
            }
        }

        // Round 51, item 1: the modern spinning buffering icon in
        // the centre of the player while the video buffers or
        // reconnects (initial load, network stall, seek rebuffer,
        // automatic retry). It sits under the controls Box below, so
        // the play/pause disc stays visible and tappable inside the
        // ring while the controls are up, and it consumes no touches
        // and takes no focus (phone and TV alike). It replaces the
        // footer retrying bar, which is deleted below.
        BufferingSpinner(
            visible = shouldShowBufferingSpinner(
                isBuffering = isBuffering,
                isRetrying = isRetrying,
                hasPlayerError = playerError != null
            ),
            accentColor = Color(videoPlayerSettings.progressColor),
            contentDescription = androidx.compose.ui.res.stringResource(
                R.string.player_buffering
            ),
            modifier = Modifier.align(Alignment.Center)
        )

        // Round 31: the passive thin silver progress line that used
        // to remain at the bottom when the controls faded is deleted.
        // When the controls are hidden for watching, the video must be
        // completely clean — no progress trace may stay visible.

        // Round 33 — the controls used to fade as one flat block
        // (fadeIn 150ms / fadeOut 350ms): stiff, and the fade-out
        // lingered. Each region now animates on its own — the dim
        // fades, the top bar slides down, the play disc fades and
        // scales, the footer slides up — enter 220ms, exit 200ms.
        // The auto-hide timing is unchanged; only the animation
        // changed. During exit the controls stay drawn but their
        // handlers are disabled (controlsInteractive is false as
        // soon as showControls flips); after exit each subtree is
        // removed (no invisible touch or focus targets).
        Box(modifier = Modifier.fillMaxSize()) {
            // Dim — fades on its own.
            AnimatedVisibility(
                visible = controlsInteractive,
                enter = fadeIn(animationSpec = tween(durationMillis = 220)),
                exit = fadeOut(animationSpec = tween(durationMillis = 200)),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.4f))
                )
            }
            // Top bar — slides down from the top edge and fades.
            AnimatedVisibility(
                visible = controlsInteractive,
                enter = fadeIn(animationSpec = tween(durationMillis = 220)) +
                    slideInVertically(animationSpec = tween(durationMillis = 220)) { -it / 4 },
                exit = fadeOut(animationSpec = tween(durationMillis = 200)) +
                    slideOutVertically(animationSpec = tween(durationMillis = 200)) { -it / 4 },
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth()
            ) {
                // Top bar with back button, title and settings.
                // Round 30 — the buttons are circular glass discs (the
                // same treatment as the footer speed pill and the
                // round-29/30 action buttons) so they read over video in
                // every style, dark/light and glass/DEFAULT alike.
                // Round 33: lighter and smaller-looking — black 0.45 fill
                // (was 0.7) with a 36dp visual circle inside the same
                // 48dp touch target (6dp padding). Same actions, same
                // order, same gating; title untouched.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    IconButton(
                        onClick = { markInteraction(); onBack() },
                        enabled = controlsInteractive,
                        modifier = Modifier
                            .size(48.dp)
                            .padding(6.dp)
                            .tvFocusBorder(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                            .border(
                                BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = androidx.compose.ui.res.stringResource(R.string.back),
                            tint = Color.White
                        )
                    }

                    // Title, season/episode and quality.
                    // Round 32 — the End group is NOT one button wide: it
                    // holds the panic, lock and settings buttons (3 x 48dp
                    // + 2 x 8dp spacing = 160dp), so the old symmetric
                    // 64dp clearance let the centred title run underneath
                    // the panic button in portrait ("Unholy Night" sat
                    // under the X). The clearance on the End side must
                    // match that group (168dp with panic on, 112dp with
                    // it off: buttons + 8dp air), while the Start side
                    // keeps 64dp for the single back button. start/end
                    // are layout-direction aware, so this holds in both
                    // RTL and LTR.
                    // Round 35, items 8–10 — the title is START-aligned
                    // in its OWN script direction in BOTH orientations
                    // (Stremio-style: Latin left, Persian right; reference
                    // screenshots 56116_23 / 56118_24 landscape and
                    // Screenshot_20261209_020147_Stremio_25 portrait).
                    // The item-8 exact screen-centring was superseded and
                    // the round-32 free-space centring is gone — never
                    // centred on screen, never centred in the free space.
                    // Item 9: TextDirection.Content, so the paragraph
                    // follows the title's own script, and the physical
                    // alignment (Left for Latin, Right for Persian) comes
                    // from the first strong character; the detail line
                    // follows the title's alignment. LANDSCAPE: long
                    // titles auto-shrink to a 12sp floor (detail 10sp)
                    // and stay fully visible; ellipsis only as a last
                    // resort. PORTRAIT: NO shrink — long titles truncate
                    // with "…" exactly like Stremio's portrait (only
                    // ~128dp is free next to the 3 buttons, no room to
                    // shrink to a readable size).
                    playbackEntry?.takeIf { it.title.isNotBlank() }?.let { entry ->
                        // Round 36 — the literal string "null" is not a
                        // title and not a detail: a JSON null for the
                        // title, season title, episode title or quality
                        // arrives as the four-character string "null"
                        // (Android optString stringifies JSONObject.NULL
                        // instead of returning the fallback), which
                        // passes isNullOrBlank()/isNotBlank() and was
                        // displayed verbatim under the title. Each field
                        // is treated as absent when it is the literal
                        // "null" (any case, surrounding whitespace
                        // ignored — see isMeaningful). A "null" title
                        // falls back to the Persian title when there is
                        // one, and the whole block is hidden when there
                        // is no real title at all; the detail parts are
                        // dropped individually, so a real season or
                        // episode still shows next to a real quality.
                        val titleText = TitleLanguage.displayTitle(
                            TitleLanguage.usePersianTitles(), entry.title, entry.faTitle
                        ).takeIfMeaningful()
                            ?: entry.faTitle.takeIfMeaningful()
                            ?: entry.title.takeIfMeaningful()
                            ?: ""
                        val detail = buildList {
                            entry.seasonTitle.takeIfMeaningful()?.let { add(it) }
                            entry.episodeTitle.takeIfMeaningful()?.let { add(it) }
                            entry.quality.takeIfMeaningful()?.let { add(formatQuality(it, appLanguage)) }
                            // Round 25: the token-aware pass localises
                            // digits inside codec tokens too
                            // ("1080 x265" -> "۱۰۸۰ x۲۶۵").
                        }.joinToString(" • ").localizeDigitsPreservingCodeTokens(appLanguage)
                        if (titleText.isNotBlank()) {
                            // Round 35, items 9–10: physical alignment from
                            // the title's own script (Left for Latin, Right
                            // for Persian); the detail line follows it.
                            val titleAlign = if (isRtlText(titleText)) TextAlign.Right else TextAlign.Left
                            if (isPortrait) {
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .fillMaxWidth()
                                        .padding(
                                            start = 64.dp,
                                            end = if (panicEnabled) 168.dp else 112.dp
                                        )
                                ) {
                                    Text(
                                        text = titleText,
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            textDirection = TextDirection.Content
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = playerFontFamily,
                                        textAlign = titleAlign,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (detail.isNotEmpty()) {
                                        Text(
                                            text = detail,
                                            color = Color.White.copy(alpha = 0.85f),
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                textDirection = TextDirection.Content
                                            ),
                                            fontFamily = playerFontFamily,
                                            textAlign = titleAlign,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            } else {
                                // Landscape: start-aligned in the title's own
                                // direction (item 10, Stremio-style — the
                                // item-8 exact screen-centring is superseded),
                                // same clearance as portrait: from the back
                                // button to the right button group. Long titles
                                // still auto-shrink to the floor instead of
                                // ellipsising (plenty of width here).
                                // BoxWithConstraints supplies the width the
                                // text has to fit into.
                                BoxWithConstraints(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .fillMaxWidth()
                                        .padding(
                                            start = 64.dp,
                                            end = if (panicEnabled) 168.dp else 112.dp
                                        )
                                ) {
                                    val titleStyle = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = playerFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        textDirection = TextDirection.Content
                                    )
                                    val titleSize = rememberAutoShrinkFontSize(
                                        text = titleText,
                                        baseStyle = titleStyle,
                                        maxWidth = maxWidth
                                    )
                                    val detailStyle = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = playerFontFamily,
                                        textDirection = TextDirection.Content
                                    )
                                    val detailSize = rememberAutoShrinkFontSize(
                                        text = detail,
                                        baseStyle = detailStyle,
                                        maxWidth = maxWidth,
                                        minFontSize = 10.sp
                                    )
                                    Column(
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = titleText,
                                            color = Color.White,
                                            style = titleStyle.copy(fontSize = titleSize),
                                            textAlign = titleAlign,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        if (detail.isNotEmpty()) {
                                            Text(
                                                text = detail,
                                                color = Color.White.copy(alpha = 0.85f),
                                                style = detailStyle.copy(fontSize = detailSize),
                                                textAlign = titleAlign,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Lock and settings buttons in the top right corner
                    Row(
                        modifier = Modifier.align(Alignment.TopEnd),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Panic button (round 8, item 5): same discreet
                        // 48dp black-circle style as its neighbours — a
                        // plain white Close icon, nothing warning-coloured.
                        // Saves the position and closes the app completely
                        // (removes it from recents); hidden when the
                        // Settings toggle is off.
                        if (panicEnabled) {
                            IconButton(
                                onClick = { markInteraction(); onPanic() },
                                enabled = controlsInteractive,
                                modifier = Modifier
                                    .size(48.dp)
                                    .padding(6.dp)
                                    .tvFocusBorder(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                                    .border(
                                        BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                        CircleShape
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = androidx.compose.ui.res.stringResource(R.string.panic_button_close_app),
                                    tint = Color.White
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                markInteraction()
                                isLocked = true
                                showControls = false
                                Toast.makeText(context,
                                    context.getString(R.string.player_locked),
                                    Toast.LENGTH_SHORT).show()
                            },
                            enabled = controlsInteractive,
                            modifier = Modifier
                                .size(48.dp)
                                .padding(6.dp)
                                .tvFocusBorder(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                                .border(
                                    BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                    CircleShape
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = androidx.compose.ui.res.stringResource(R.string.player_lock),
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = { markInteraction(); showTrackSelectionDialog = true },
                            enabled = controlsInteractive,
                            modifier = Modifier
                                .focusRequester(settingsFocusRequester)
                                .size(48.dp)
                                .padding(6.dp)
                                .tvFocusBorder(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                                .border(
                                    BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                    CircleShape
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = androidx.compose.ui.res.stringResource(R.string.settings),
                                tint = Color.White
                            )
                        }
                    }
                }
            } // closes the top-bar AnimatedVisibility (round 33)
            // Round 32 — the screenshot / resize / PiP / orientation
            // row moved to the footer (below the time/speed row),
            // so the top area holds only the top bar and the title
            // is never crowded in portrait (Items A + F).
            // Middle play/pause button — round 30: a larger circular
            // glass disc behind the icon, so the primary control reads
            // clearly over video in every style. Round 33: lighter
            // and smaller — 64dp disc (was 72dp), black 0.45 fill
            // (was 0.7), 32dp icon (was 36dp). Same tap action,
            // same show/hide behaviour. It also fades and scales
            // gently now instead of appearing with the flat fade.
            AnimatedVisibility(
                visible = controlsInteractive,
                enter = fadeIn(animationSpec = tween(durationMillis = 220)) +
                    scaleIn(animationSpec = tween(durationMillis = 220), initialScale = 0.85f),
                exit = fadeOut(animationSpec = tween(durationMillis = 200)) +
                    scaleOut(animationSpec = tween(durationMillis = 200), targetScale = 0.85f),
                modifier = Modifier.align(Alignment.Center)
            ) {
                IconButton(
                    onClick = { markInteraction(); isPlaying = !isPlaying },
                    enabled = controlsInteractive,
                    modifier = Modifier
                        .focusRequester(playFocusRequester)
                        .size(64.dp)
                        .tvFocusBorder(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                        .border(
                            BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                            CircleShape
                        )
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = androidx.compose.ui.res.stringResource(
                            if (isPlaying) R.string.player_pause else R.string.player_play),
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
                }
                
            // Footer — slides up from the bottom edge and fades.
            AnimatedVisibility(
                visible = controlsInteractive,
                enter = fadeIn(animationSpec = tween(durationMillis = 220)) +
                    slideInVertically(animationSpec = tween(durationMillis = 220)) { it / 4 },
                exit = fadeOut(animationSpec = tween(durationMillis = 200)) +
                    slideOutVertically(animationSpec = tween(durationMillis = 200)) { it / 4 },
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            ) {
                // Bottom controls — round 33: the footer was 168dp tall
                // (seek 48 + time row 48 + action row 48 + 16 padding),
                // ~41% of a landscape screen — "only half the screen is
                // left for the video". It is now slim: the seek bar
                // (40dp) plus ONE row in landscape (current time, speed
                // pill, duration and the 4 action buttons together).
                // Footer height: 98dp in landscape (4 + 40 + 48 + 6),
                // 104dp in portrait (4 + 40 + 48 + 12) — down from
                // 148dp. Round 36 (item 7): portrait is one controls
                // row too — current time, speed pill and the 4 action
                // buttons, all level. The duration could not stay in
                // that row (time + speed + duration + 4x48dp buttons
                // cannot fit at ~360dp), so in portrait it sits at the
                // far right end of the seek-bar row above, with the
                // seek bar shortened to make room; in landscape it
                // stays in the controls row, after the buttons
                // (item 6). The portrait second buttons row is gone,
                // which is what makes the footer shorter. Round 36
                // (item A): in portrait the current time moved out of
                // that controls row into the seek row (left end, the
                // duration at the right end, the bar between them),
                // so the controls row is the speed pill — wider now,
                // 20dp side padding — plus the 4 buttons with 8dp
                // gaps; the footer stays 104dp. Landscape is
                // untouched: time / pill / buttons / duration in one
                // 98dp row. The title is
                // unaffected — it stays centred in the top bar; the
                // footer buttons live at the bottom of the screen and
                // can never reach it (no, the title does NOT move to
                // a corner). Same actions, same order, same gating;
                // 48dp touch targets in both orientations; the scrim
                // is lighter too (0.15/0.40/0.65).
                // Round 34 — portrait bottom clearance: Jason tested
                // v2.34.0 ("El laberinto", screenshot 56069_1) and the
                // 4 buttons hugged the very bottom edge, detached
                // below the time/speed row. Measured on that
                // screenshot (945x2048, ~2.6px/dp): footer 142dp
                // exactly as coded — seek centre y1737, time row
                // centre y1843, button circles y1906-2031, screen
                // bottom y2048. There was NO hidden bug: no Spacer,
                // no weight, no fill-height and no extra padding in
                // the footer Column — the gap above the buttons was
                // already the coded 4dp and the footer height already
                // equalled its content height. The cause was the
                // design itself: the buttons row is the last child
                // of a bottom-anchored footer with only 6dp of
                // bottom clearance, so it read as glued to the
                // screen edge (the faint 0.12-alpha circles on a
                // black frame look as if they bleed off it),
                // detached from the seek + time group above. Fix,
                // portrait only: bottom clearance 6dp -> 12dp, so
                // the buttons sit as part of the footer under the
                // time row instead of on the screen edge. The 4dp
                // gap above the buttons row is unchanged, and the
                // footer is still exactly its content height (now
                // 148dp in portrait) — no filler, no Spacer, no
                // weight added. Landscape keeps bottom 6dp / 98dp.
                // Round 36 (item 7): the second buttons row this fix
                // sat under is gone — the buttons moved into the time
                // row itself and the duration moved to the seek-bar
                // row, so the portrait footer is now 104dp (the 12dp
                // bottom clearance above is kept).
                val footerButtonSize = 48.dp
                val footerButtonPadding = 6.dp
                val speedPillHeight = if (isPortrait) 40.dp else 48.dp
                val footerGap = if (isPortrait) 6.dp else 8.dp
                // Round 35, item 7 follow-up (coordinator): at narrow
                // 360dp portrait widths the controls row overflowed by
                // up to ~25dp (time + pill + 4×48dp buttons). The button
                // gaps alone are tightened 6→2dp in portrait only — the
                // 36dp visuals inside the 48dp targets still read 14dp
                // apart — and the footer side padding 12→8dp; together
                // ~20dp, covering the worst case. Landscape untouched.
                // Round 36 (item A): the time left the portrait
                // controls row for the seek row, so the 2dp gaps are
                // no longer needed to fit — the buttons get 8dp gaps
                // again (20dp between the 36dp visuals, no longer
                // stuck together), portrait only. The speed pill is
                // wider in portrait too (20dp side padding, was 12dp).
                // Measured fit at 360dp, worst case (4.00x pill
                // ~106dp + 3×8dp gaps + 4×48dp buttons = ~323dp of
                // 344dp content): ~21dp slack. Landscape keeps 8dp
                // gaps and 12dp pill padding, exactly as before.
                val footerButtonGap = if (isPortrait) 8.dp else footerGap
                val speedPillHPad = if (isPortrait) 20.dp else 12.dp
                val footerHPad = if (isPortrait) 8.dp else 16.dp
                // Round 50, item 1: the player times and seek bar are
                // always left-to-right, matching English in Persian
                // too — current time at the left end, total duration
                // at the right end, progress growing rightward. The
                // seek row below is pinned LTR outright; the landscape
                // controls row keeps its RTL arrangement for the speed
                // pill and action buttons and only swaps which time
                // label is emitted at each end (see that row).
                val isRtlLayout = LocalLayoutDirection.current == LayoutDirection.Rtl
                // The four action buttons as one reusable row: in the
                // time row in both orientations (round 36, item 7 —
                // portrait used to have its own slim row below it).
                val actionButtonsRow: @Composable () -> Unit = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(footerButtonGap),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { captureScreenshot() },
                            enabled = controlsInteractive,
                            modifier = Modifier
                                .size(footerButtonSize)
                                .padding(footerButtonPadding)
                                .tvFocusBorder(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                                .border(
                                    BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                    CircleShape
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoCamera,
                                contentDescription = androidx.compose.ui.res.stringResource(R.string.player_screenshot),
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { cycleResizeMode() },
                            enabled = controlsInteractive,
                            modifier = Modifier
                                .size(footerButtonSize)
                                .padding(footerButtonPadding)
                                .tvFocusBorder(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                                .border(
                                    BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                    CircleShape
                                )
                        ) {
                            Icon(
                                imageVector = when (resizeMode) {
                                    AspectRatioFrameLayout.RESIZE_MODE_FILL -> Icons.Default.Crop
                                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> Icons.Default.ZoomIn
                                    else -> Icons.Default.FitScreen
                                },
                                contentDescription = androidx.compose.ui.res.stringResource(
                                    R.string.player_resize_toast, resizeModeLabel(resizeMode)
                                ),
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        if (!isTv) {
                            IconButton(
                                onClick = { enterPictureInPicture() },
                                enabled = controlsInteractive,
                                modifier = Modifier
                                    .size(footerButtonSize)
                                    .padding(footerButtonPadding)
                                    .tvFocusBorder(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                                    .border(
                                        BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                        CircleShape
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureInPicture,
                                    contentDescription = androidx.compose.ui.res.stringResource(R.string.player_picture_in_picture),
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { toggleOrientation() },
                                enabled = controlsInteractive,
                                modifier = Modifier
                                    .size(footerButtonSize)
                                    .padding(footerButtonPadding)
                                    .tvFocusBorder(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                                    .border(
                                        BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                        CircleShape
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ScreenRotation,
                                    contentDescription = androidx.compose.ui.res.stringResource(
                                        if (isPortrait) R.string.player_rotate_to_landscape
                                        else R.string.player_rotate_to_portrait
                                    ),
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
                // Round 36 (item A): the current time, shared by its
                // two homes — the left end of the seek-bar row in
                // portrait, the start of the controls row in
                // landscape (same pattern as durationAndRetryingText
                // below). Same text, same style as before; maxLines 1
                // so it can never wrap and grow the footer.
                // Round 86, item 2: FIXED width for both times. While
                // scrubbing the preview time changes every frame and
                // its proportional digits changed the text width,
                // shoving the action buttons sideways (violent shake
                // in Jason's recording). A width reserved from the
                // duration's format keeps every footer control still.
                val timeTextWidth = if (duration >= 3_600_000L) 80.dp else 56.dp
                val currentTimeText: @Composable () -> Unit = {
                    Text(
                        text = formatTime(currentPosition).localizeDigits(appLanguage),
                        modifier = Modifier.width(timeTextWidth),
                        textAlign = TextAlign.Center,
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.6f),
                                offset = Offset(0f, 1f),
                                blurRadius = 4f
                            )
                        ),
                        fontFamily = playerFontFamily,
                        maxLines = 1
                    )
                }
                // Round 36 (item 7): the total duration (with the
                // "retrying" label next to it while a retry is in
                // flight), shared by its two homes — the far right
                // end of the seek-bar row in portrait, the far right
                // end of the controls row in landscape. Same text,
                // same style, same place relative to the duration.
                val durationAndRetryingText: @Composable () -> Unit = {
                    Text(
                        text = formatTime(duration).localizeDigits(appLanguage),
                        modifier = Modifier.width(timeTextWidth),
                        textAlign = TextAlign.Center,
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.6f),
                                offset = Offset(0f, 1f),
                                blurRadius = 4f
                            )
                        ),
                        fontFamily = playerFontFamily
                    )

                    if (isRetrying) {
                        Text(
                            text = androidx.compose.ui.res.stringResource(R.string.retrying),
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        // Round 86, item 2: shape on the background, NOT
                        // clip() — clip cut the scrub time bubble that
                        // floats above the footer down to a thin black
                        // line trailing the thumb. Background shape
                        // keeps the rounded gradient and lets the
                        // bubble draw whole.
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.15f),
                                0.4f to Color.Black.copy(alpha = 0.40f),
                                1f to Color.Black.copy(alpha = 0.65f)
                            ),
                            RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                        )
                        // Round 34 — portrait bottom clearance is 12dp
                        // (was the shared 6dp): the buttons sit in the
                        // last row of a bottom-anchored footer, so 6dp
                        // left them glued to the screen edge. Round 36
                        // (item 7) keeps the 12dp — the freed height
                        // from removing the second buttons row is not
                        // spent on padding; the portrait footer is
                        // 104dp, down from 148dp. Landscape keeps
                        // 6dp / 98dp, untouched.
                        .padding(start = footerHPad, end = footerHPad, top = 4.dp, bottom = if (isPortrait) 12.dp else 6.dp)
                ) {
                    // Round 36 (item 7): the seek bar shares its row
                    // with the duration in portrait — the duration
                    // sits at the far right end of this row, so the
                    // controls row below has room for the 4 action
                    // buttons next to the speed pill. Round 36
                    // (item A): the current time joins this row too,
                    // at the left end, so both times flank the bar
                    // (00:01 left, 54:32 right). The seek bar takes
                    // the remaining width (weight 1f); at ~360dp
                    // that still leaves it ~257dp wide (worst case
                    // ~220dp for an hours-long "09:59:59"), and its
                    // 40dp height, scrubbing and thumb are untouched.
                    // In landscape this row holds only the seek bar,
                    // exactly as before.
                    // Round 50, item 1: pinned LTR in both
                    // orientations — portrait times flank the bar
                    // current-left / duration-right in Persian too.
                    // Landscape holds only the bar,
                    // which already drew left-to-right.
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isPortrait) {
                                currentTimeText()
                                Spacer(modifier = Modifier.width(footerGap))
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                // Canvas draws a slim track in a 40dp touch target.
                                // Round 51, item 1: the indeterminate retrying bar
                                // that used to replace the seek bar here is deleted
                                // — the centre BufferingSpinner is the buffering /
                                // reconnecting indicator now (the «Retrying…» label
                                // by the duration stays). The seek bar is disabled
                                // while a retry is in flight, as it was unreachable
                                // behind that bar before.
                                PlayerSeekBar(
                                    positionMs = currentPosition,
                                    bufferedPositionMs = bufferedPosition,
                                    durationMs = duration,
                                    color = Color(videoPlayerSettings.progressColor),
                                    enabled = controlsInteractive && !isRetrying && duration > 0L &&
                                        exoPlayer?.isCurrentMediaItemSeekable == true,
                                    seekStepMs = videoPlayerSettings.seekTimeSeconds * 1000L,
                                    onSeekStart = {
                                        markInteraction()
                                        wasPlayingBeforeSeek = isPlaying
                                        isSeeking = true
                                    },
                                    onSeekPreview = { markInteraction(); currentPosition = it },
                                    onSeekTo = { position ->
                                        markInteraction()
                                        try {
                                            exoPlayer?.seekTo(position)
                                            currentPosition = position
                                        } catch (_: Exception) {
                                            // A live stream can become unseekable while dragging.
                                        }
                                    },
                                    onSeekFinished = {
                                        markInteraction()
                                        isSeeking = false
                                        try {
                                            exoPlayer?.playWhenReady = wasPlayingBeforeSeek
                                            isPlaying = wasPlayingBeforeSeek
                                        } catch (_: Exception) {
                                            // The player may be closing.
                                        }
                                    }
                                )
                            }

                            if (isPortrait) {
                                Spacer(modifier = Modifier.width(footerGap))
                                durationAndRetryingText()
                            }
                        }
                    }

                    // Time, speed and actions — one row (round 33).
                    // Round 36 (item 7): the four action buttons sit
                    // in this row in portrait too, level with the
                    // speed pill — the duration moved out of it to the
                    // far right end of the seek-bar row above, so the
                    // footer stays a single slim band in both
                    // orientations (98dp landscape, 104dp portrait).
                    // Round 36 (item A): in portrait the current time
                    // moved out of this row into the seek row above,
                    // so this row starts with the (wider) speed pill;
                    // in landscape the time stays here, first, exactly
                    // as before.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Round 36 (item A): portrait only — the time
                        // is in the seek row now, so this row starts
                        // with the speed pill. Landscape keeps the
                        // time here, first, exactly as before.
                        if (!isPortrait) {
                            // Round 50, item 1: in RTL this row lays
                            // out right-to-left, so emitting the
                            // duration first puts it at the right end
                            // and the current time (emitted last,
                            // below) at the left end — matching
                            // English and the seek bar. The pill and
                            // buttons between them keep their RTL
                            // places. LTR emission is unchanged.
                            if (isRtlLayout) durationAndRetryingText() else currentTimeText()

                            Spacer(modifier = Modifier.width(footerGap))
                        }

                        // Video speed controls — round 30: a real pill
                        // (fully rounded, faint white 0.12 edge like the
                        // glass 1dp border, black fill so it reads over
                        // video in every style). Round 31: the pill was
                        // made 48dp tall; round 33: its height follows
                        // the footer button size (48dp landscape,
                        // 40dp portrait) and the fill is lighter (0.40).
                        // Round 36 (item A): wider in portrait only —
                        // 20dp side padding (was 12dp); landscape
                        // keeps 12dp.
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .heightIn(min = speedPillHeight)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.Black.copy(alpha = 0.40f))
                                .border(
                                    BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                    RoundedCornerShape(20.dp)
                                )
                                .padding(horizontal = speedPillHPad)
                        ) {
                            // Tapping the speed chip opens a small popup dialog
                            // listing every speed option (a DropdownMenu did not
                            // show reliably above the full-screen player, and was
                            // unreachable with a TV remote).
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .focusRequester(speedFocusRequester)
                                    .heightIn(min = speedPillHeight)
                                    .tvFocusBorder(RoundedCornerShape(8.dp))
                                    .clickable(enabled = controlsInteractive) {
                                        markInteraction()
                                        showSpeedDropdown = true
                                    }
                                    .padding(if (isTv) 8.dp else 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Speed,
                                    contentDescription = androidx.compose.ui.res.stringResource(R.string.playback_speed),
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )

                                Text(
                                    text = formatPlaybackSpeed(playbackSpeed, appLanguage),
                                    // Round 32: no "Normal" pill any more —
                                    // at exactly 1.00x the speed value itself
                                    // is primary-coloured (and bold), marking
                                    // it as the normal/default speed; every
                                    // other speed stays white (Item E).
                                    color = if (playbackSpeed == 1.0f) MaterialTheme.colorScheme.primary else Color.White,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (playbackSpeed == 1.0f) FontWeight.Bold else FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                    fontFamily = playerFontFamily
                                )
                            }

                            // Round 32: the "Normal" mini-pill and its
                            // divider are removed (Item E) — the 1.00x
                            // speed value itself is primary-coloured now.
                            // The 1x quick-reset tap went with the pill;
                            // 1.00x stays selectable in the speed list.
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        // Round 36 (item 7): the four action buttons sit
                        // in this row in BOTH orientations now, level
                        // with the speed pill (in landscape, with the
                        // current time too) — the portrait second row
                        // below is gone. The duration left this row in
                        // portrait (time + speed + duration + 4x48dp
                        // buttons cannot fit at ~360dp) and moved to
                        // the far right end of the seek-bar row above;
                        // in landscape it stays here, after the buttons
                        // (item 6).
                        actionButtonsRow()

                        if (!isPortrait) {
                            Spacer(modifier = Modifier.width(footerGap))
                            // Round 50, item 1: the other end of the
                            // swap above — current time last in RTL
                            // lands at the left end.
                            if (isRtlLayout) currentTimeText() else durationAndRetryingText()
                        }
                    }
                }
            }
        }

        // While locked, only a small lock icon is shown, at the top-left where
        // the top bar's first item sits. It shares the controls' show/hide
        // cycle: visible exactly when showControls is true, so it fades out
        // with the 2s auto-hide timeout and fades back in on tap. Round 33:
        // same 220ms in / 200ms out fade as the main overlay.
        AnimatedVisibility(
            visible = isLocked && showControls,
            enter = fadeIn(animationSpec = tween(durationMillis = 220)),
            exit = fadeOut(animationSpec = tween(durationMillis = 200)),
            modifier = Modifier.align(Alignment.TopStart).padding(16.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Round 31 UX pass: 48dp touch target like the top bar
                // (visual circle stays 40dp, via 4dp padding) with the
                // same faint white 0.12 edge — the old 40dp borderless
                // circles were the smallest, hardest-to-hit buttons in
                // the player.
                IconButton(
                    onClick = { markInteraction(); isLocked = false; showControls = true },
                    modifier = Modifier
                        .size(48.dp)
                        .padding(4.dp)
                        .tvFocusBorder(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                        .border(
                            BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                            CircleShape
                        )
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = androidx.compose.ui.res.stringResource(R.string.player_unlock),
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                // Panic button, next to the small lock icon: same 40dp
                // black-circle style. It stays clickable while locked
                // (unlike the main controls, it is NOT gated on
                // controlsInteractive, which is false here) and uses the
                // same onPanic handler: save position, close the app.
                if (panicEnabled) {
                    IconButton(
                        onClick = { markInteraction(); onPanic() },
                        modifier = Modifier
                            .size(48.dp)
                            .padding(4.dp)
                            .tvFocusBorder(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                            .border(
                                BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = androidx.compose.ui.res.stringResource(R.string.panic_button_close_app),
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }

        // Persistent, focusable error panel (also reachable with an Android TV remote).
        playerError?.takeUnless { isRetrying }?.let { error ->
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .widthIn(max = 480.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.92f))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = androidx.compose.ui.res.stringResource(R.string.player_playback_failed),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = playbackErrorMessage(context, error),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = { retryPlayback() },
                        modifier = Modifier.focusRequester(retryFocusRequester).heightIn(min = 48.dp).tvFocusBorder(CircleShape)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null,
                            modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(androidx.compose.ui.res.stringResource(R.string.retry))
                    }
                    TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp).tvFocusBorder(CircleShape)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null,
                            modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(androidx.compose.ui.res.stringResource(R.string.back))
                    }
                }
            }
        }

        // Quick playback-speed popup opened from the bottom control bar
        if (showSpeedDropdown) {
            OptionPickerDialog(
                title = androidx.compose.ui.res.stringResource(R.string.playback_speed),
                icon = Icons.Default.Speed,
                options = speedOptions.map { speed ->
                    PickerOption(
                        label = formatPlaybackSpeed(speed, appLanguage),
                        isSelected = speed == playbackSpeed,
                        onSelect = { markInteraction(); playbackSpeed = speed }
                    )
                },
                onInteraction = ::markInteraction,
                onDismiss = {
                    markInteraction()
                    showSpeedDropdown = false
                    restorePlayerControl(speedFocusRequester)
                }
            )
        }

        // Player settings dialog (tracks + subtitle style + speed)
        if (showTrackSelectionDialog) {
            TrackSelectionDialog(
                tracks = currentTracks,
                trackSelector = trackSelector,
                subtitleSettings = subtitleSettings,
                onSubtitleSettingsChanged = { updateSubtitleSettings(it) },
                playbackSpeed = playbackSpeed,
                speedOptions = speedOptions,
                onPlaybackSpeedChanged = { markInteraction(); playbackSpeed = it },
                onUploadSubtitleClick = { subtitlePickerLauncher.launch("*/*") },
                uploadedSubtitleName = uploadedSubtitleName,
                onInteraction = ::markInteraction,
                onDismiss = {
                    markInteraction()
                    showTrackSelectionDialog = false
                    restorePlayerControl(settingsFocusRequester)
                }
            )
        }
    }
}

/** A single row inside [OptionPickerDialog]. */
data class PickerOption(
    val label: String,
    val isSelected: Boolean,
    val onSelect: () -> Unit
)

/**
 * A small popup dialog listing selectable options.
 *
 * Replaces the `DropdownMenu`s that were used for playback speed /
 * audio track / subtitle track: those did not render reliably on top of the
 * full-screen player and could not be focused with an Android TV remote.
 */
@Composable
fun OptionPickerDialog(
    title: String,
    options: List<PickerOption>,
    icon: ImageVector? = null,
    onDismiss: () -> Unit,
    onInteraction: () -> Unit = {}
) {
    val initialFocus = remember { FocusRequester() }
    val isTv = DeviceUtils.isTv(LocalContext.current)
    LaunchedEffect(isTv) {
        if (isTv) {
            withFrameNanos { }
            try { initialFocus.requestFocus() } catch (_: IllegalStateException) { }
        }
    }
    val initialIndex = options.indexOfFirst { it.isSelected }.takeIf { it >= 0 } ?: 0
    val pickerMaxHeight = (LocalConfiguration.current.screenHeightDp * 0.60f).dp.coerceAtMost(
        if (isTv) 520.dp else 380.dp)
    AlertDialog(
        onDismissRequest = onDismiss,
        onInteraction = onInteraction,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = pickerMaxHeight)
                    .verticalScroll(rememberScrollState())
            ) {
                options.forEachIndexed { index, option ->
                    OptionPickerRow(
                        label = option.label,
                        isSelected = option.isSelected,
                        onClick = {
                            onInteraction()
                            option.onSelect()
                            onDismiss()
                        },
                        modifier = if (index == initialIndex) Modifier.focusRequester(initialFocus)
                            else Modifier
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss,
                modifier = (if (options.isEmpty()) Modifier.focusRequester(initialFocus) else Modifier)
                    .tvFocusBorder(CircleShape)) {
                Text(androidx.compose.ui.res.stringResource(R.string.close))
            }
        }
    )
}

@Composable
private fun OptionPickerRow(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    // Round 31 UX pass: pressed feedback — the old row had
    // indication = null and no pressed state, so a tap showed nothing.
    val isPressed by interactionSource.collectIsPressedAsState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .tvBringIntoViewOnFocus()
            .settingsFocusBorder(isFocused, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .background(
                when {
                    isSelected && isPressed -> MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
                    isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                    isPressed -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    isFocused -> glassFill(MaterialTheme.colorScheme.surfaceVariant)
                    else -> Color.Transparent
                }
            )
            .semantics { selected = isSelected; role = Role.RadioButton }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            // On the translucent selected fill, onSurface remains legible on both
            // light and dark themes; the checkmark still carries the accent.
            color = if (isFocused && !isSelected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (isSelected) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Player settings dialog: audio track, subtitle track, playback speed and
 * subtitle styling.
 *
 * Each selectable list opens as its own small popup ([OptionPickerDialog])
 * instead of an inline DropdownMenu, so the options actually appear over the
 * full-screen player and can be reached with an Android TV remote.
 */
@Composable
fun TrackSelectionDialog(
    tracks: Tracks,
    trackSelector: DefaultTrackSelector?,
    subtitleSettings: SubtitleSettings = SubtitleSettings.DEFAULT,
    onSubtitleSettingsChanged: (SubtitleSettings) -> Unit = {},
    playbackSpeed: Float = 1.0f,
    // Round 31: 2.25x, 2.75x and 3.25x added, same as the main list;
    // 4.0x stays the maximum.
    speedOptions: List<Float> = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f,
        2.25f, 2.5f, 2.75f, 3.0f, 3.25f, 3.5f, 3.75f, 4.0f),
    onPlaybackSpeedChanged: (Float) -> Unit = {},
    onUploadSubtitleClick: () -> Unit = {},
    uploadedSubtitleName: String? = null,
    onDismiss: () -> Unit,
    onInteraction: () -> Unit = {}
) {
    val noneLabel = androidx.compose.ui.res.stringResource(R.string.none)
    val dialogContext = LocalContext.current
    // Localised fallback labels for tracks with no label/language.
    fun trackFallback(number: String): String =
        LanguageUtils.wrapContext(dialogContext)
            .getString(R.string.player_track_number, number)
    fun subtitleFallback(number: String): String =
        LanguageUtils.wrapContext(dialogContext)
            .getString(R.string.player_subtitle_number, number)
    val appLanguage = LanguageUtils.getSavedLanguage(dialogContext)
    // Round 14 — this preview renders in the chosen subtitle font (or
    // the app font when none is set), like the Player settings preview.
    val subtitlePreviewFontFamily = remember(dialogContext, subtitleSettings, appLanguage) {
        val appFontSettings = try {
            StorageUtils.loadFontSettings(dialogContext)
        } catch (_: Exception) {
            com.namaplay.app.data.model.FontSettings.DEFAULT
        }
        FontManager.loadFontFamily(
            dialogContext, subtitleSettings, appFontSettings, appLanguage
        ) ?: FontFamily.Default
    }
    // Colour presets offered in the subtitle colour sheets (round 27):
    // the same swatches the dialog used to show inline, now in a sheet
    // with a transparency slider.
    val textColorChoices = listOf(
        SubtitleColorChoice(Color.Yellow.toArgb(), androidx.compose.ui.res.stringResource(R.string.color_yellow)),
        SubtitleColorChoice(Color.White.toArgb(), androidx.compose.ui.res.stringResource(R.string.color_white)),
        SubtitleColorChoice(Color.Black.toArgb(), androidx.compose.ui.res.stringResource(R.string.color_black)),
        SubtitleColorChoice(Color.Red.toArgb(), androidx.compose.ui.res.stringResource(R.string.color_red)),
        SubtitleColorChoice(Color.Blue.toArgb(), androidx.compose.ui.res.stringResource(R.string.color_blue)),
        SubtitleColorChoice(Color.Green.toArgb(), androidx.compose.ui.res.stringResource(R.string.color_green)),
        SubtitleColorChoice(Color.Cyan.toArgb(), androidx.compose.ui.res.stringResource(R.string.color_cyan))
    )
    val glassBackground = Color.Black.copy(alpha = 0.5f)
    val backgroundColorChoices = listOf(
        SubtitleColorChoice(
            Color.Transparent.toArgb(), androidx.compose.ui.res.stringResource(R.string.color_empty),
            showEmptyIndicator = true
        ),
        SubtitleColorChoice(glassBackground.toArgb(), androidx.compose.ui.res.stringResource(R.string.color_glass)),
        SubtitleColorChoice(Color.Black.toArgb(), androidx.compose.ui.res.stringResource(R.string.color_black)),
        SubtitleColorChoice(Color.White.toArgb(), androidx.compose.ui.res.stringResource(R.string.color_white)),
        SubtitleColorChoice(Color.Red.toArgb(), androidx.compose.ui.res.stringResource(R.string.color_red)),
        SubtitleColorChoice(Color.Blue.toArgb(), androidx.compose.ui.res.stringResource(R.string.color_blue))
    )
    val outlineColorChoices = listOf(
        SubtitleColorChoice(Color.Black.toArgb(), androidx.compose.ui.res.stringResource(R.string.color_black)),
        SubtitleColorChoice(Color.White.toArgb(), androidx.compose.ui.res.stringResource(R.string.color_white)),
        SubtitleColorChoice(Color.Yellow.toArgb(), androidx.compose.ui.res.stringResource(R.string.color_yellow)),
        SubtitleColorChoice(Color.Red.toArgb(), androidx.compose.ui.res.stringResource(R.string.color_red)),
        SubtitleColorChoice(Color.Blue.toArgb(), androidx.compose.ui.res.stringResource(R.string.color_blue)),
        SubtitleColorChoice(Color.Green.toArgb(), androidx.compose.ui.res.stringResource(R.string.color_green)),
        SubtitleColorChoice(Color.Cyan.toArgb(), androidx.compose.ui.res.stringResource(R.string.color_cyan))
    )

    val audioTrackGroups = remember(tracks) {
        tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
    }

    val textTrackGroups = remember(tracks) {
        tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
    }

    // Which sub-popup is currently open
    var showAudioPicker by remember { mutableStateOf(false) }
    var showSubtitlePicker by remember { mutableStateOf(false) }
    var showSpeedPicker by remember { mutableStateOf(false) }
    var showTextColorPicker by remember { mutableStateOf(false) }
    var showBackgroundColorPicker by remember { mutableStateOf(false) }
    var showOutlineColorPicker by remember { mutableStateOf(false) }
    var showTextColorSheet by remember { mutableStateOf(false) }
    var showBackgroundColorSheet by remember { mutableStateOf(false) }
    var showOutlineColorSheet by remember { mutableStateOf(false) }
    val isTv = DeviceUtils.isTv(LocalContext.current)
    // Round 51: a little more of the screen than the old 0.68 (landscape
    // phones were very cramped), capped so portrait/TV dialogs stay a
    // dialog instead of filling the screen. The column scrolls past it.
    val settingsMaxHeight = (LocalConfiguration.current.screenHeightDp * 0.72f).dp
        .coerceAtMost(if (isTv) 640.dp else 620.dp)
    val audioFocus = remember { FocusRequester() }
    val subtitleFocus = remember { FocusRequester() }
    val speedFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(isTv) {
        if (isTv) {
            withFrameNanos { }
            val first = when {
                audioTrackGroups.isNotEmpty() -> audioFocus
                textTrackGroups.isNotEmpty() -> subtitleFocus
                else -> speedFocus
            }
            try { first.requestFocus() } catch (_: IllegalStateException) { }
        }
    }
    fun returnTo(requester: FocusRequester) {
        if (isTv) scope.launch {
            withFrameNanos { }
            try { requester.requestFocus() } catch (_: IllegalStateException) { }
        }
    }

    /** Human readable name for a track format. */
    fun trackName(format: androidx.media3.common.Format, fallback: String): String {
        val label = format.label
        if (!label.isNullOrBlank()) return label
        val language = format.language
        if (!language.isNullOrBlank()) {
            return try {
                val locale = java.util.Locale(language)
                locale.displayLanguage.ifBlank { language }
            } catch (e: Exception) {
                language
            }
        }
        return fallback
    }

    val currentAudioSelection = remember(audioTrackGroups) {
        audioTrackGroups.firstOrNull { it.isSelected }?.let { group ->
            (0 until group.length).firstOrNull { group.isTrackSelected(it) }?.let { index ->
                trackName(group.getTrackFormat(index), trackFallback("${index + 1}".localizeDigits(appLanguage)))
            }
        } ?: noneLabel
    }

    val currentSubtitleSelection = remember(textTrackGroups) {
        textTrackGroups.firstOrNull { it.isSelected }?.let { group ->
            (0 until group.length).firstOrNull { group.isTrackSelected(it) }?.let { index ->
                trackName(group.getTrackFormat(index), subtitleFallback("${index + 1}".localizeDigits(appLanguage)))
            }
        } ?: noneLabel
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        onInteraction = onInteraction,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(glassFill(MaterialTheme.colorScheme.surfaceVariant)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = androidx.compose.ui.res.stringResource(R.string.player_settings_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = settingsMaxHeight)
                    .verticalScroll(rememberScrollState())
            ) {
                // Round 51 redesign: the panel is two grouped sections —
                // Playback (tracks / upload / speed) and Subtitle Settings
                // (preview + styling) — each a matte card of full-width
                // rows, instead of a stack of separate title-over-value
                // boxes. Every option and its behaviour is unchanged.
                PlayerSettingsSectionHeader(
                    text = androidx.compose.ui.res.stringResource(
                        R.string.player_settings_playback_section),
                    icon = Icons.Default.PlayCircle
                )
                PlayerSettingsCard {
                    // ---------- Audio track ----------
                    if (audioTrackGroups.isNotEmpty()) {
                        PlayerSettingRow(
                            icon = Icons.Default.Audiotrack,
                            title = androidx.compose.ui.res.stringResource(R.string.audio_tracks),
                            value = currentAudioSelection,
                            onClick = { showAudioPicker = true },
                            modifier = Modifier.focusRequester(audioFocus)
                        )
                        PlayerSettingsDivider()
                    }

                    // ---------- Subtitle track ----------
                    if (textTrackGroups.isNotEmpty()) {
                        PlayerSettingRow(
                            icon = Icons.Default.Subtitles,
                            title = androidx.compose.ui.res.stringResource(R.string.subtitles),
                            value = currentSubtitleSelection,
                            onClick = { showSubtitlePicker = true },
                            modifier = Modifier.focusRequester(subtitleFocus)
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlayerSettingIcon(Icons.Default.Subtitles)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(
                                        R.string.subtitles),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = androidx.compose.ui.res.stringResource(
                                        R.string.no_subtitles_available),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    PlayerSettingsDivider()

                    // ---------- Upload an external subtitle file ----------
                    PlayerSettingRow(
                        icon = Icons.Default.Upload,
                        title = androidx.compose.ui.res.stringResource(R.string.subtitle_upload),
                        value = uploadedSubtitleName
                            ?: androidx.compose.ui.res.stringResource(R.string.subtitle_upload_hint),
                        onClick = onUploadSubtitleClick
                    )
                    PlayerSettingsDivider()

                    // ---------- Playback speed ----------
                    PlayerSettingRow(
                        icon = Icons.Default.Speed,
                        title = androidx.compose.ui.res.stringResource(R.string.playback_speed),
                        value = formatPlaybackSpeed(playbackSpeed, appLanguage),
                        onClick = { showSpeedPicker = true },
                        modifier = Modifier.focusRequester(speedFocus)
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                // ---------- Subtitle styling (round 27; grouped in round 51) ----------
                // Preview first, then one row per setting: steppers for
                // size, vertical offset and outline thickness, one tap row
                // per colour opening a colour-grid + transparency sheet.
                PlayerSettingsSectionHeader(
                    text = androidx.compose.ui.res.stringResource(R.string.subtitle_settings),
                    icon = Icons.Default.Subtitles
                )
                PlayerSettingsCard {
                    Text(
                        text = androidx.compose.ui.res.stringResource(R.string.subtitle_preview),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 8.dp)
                    )

                    // Live preview so the chosen size/colours are visible
                    // instantly. The stroked underlay uses the same
                    // mapping as the player overlay (round 76), with or
                    // without a background.
                    val previewStrokeWidth = subtitleSettings
                        .outlineStrokeWidthPx(LocalDensity.current.density)
                    val previewStrokeInset =
                        (subtitleSettings.clampedOutlineThicknessDp / 2f).dp
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .clip(RoundedCornerShape(14.dp))
                            // Round 51: softened preview panel (same treatment as
                            // PlayerSettingsScreen) — muted mid-tone in light/dark.
                            .background(glassFill(MaterialTheme.colorScheme.surfaceVariant))
                            .background(
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                    alpha = if (MaterialTheme.colorScheme.onSurfaceVariant.luminance() < 0.5f) 0.65f else 0.45f
                                )
                            )
                            .glassBorder(RoundedCornerShape(14.dp))
                            .padding(vertical = 20.dp, horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .offset(y = (-subtitleSettings.verticalOffsetDp).dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(subtitleSettings.effectiveBackgroundColor))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (subtitleSettings.clampedOutlineThicknessDp > 0f) {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(R.string.subtitle_preview_text),
                                    modifier = Modifier.padding(previewStrokeInset),
                                    color = Color(subtitleSettings.effectiveOutlineColor),
                                    // Preview must show the real subtitle size: the app font-size
                                    // scale is removed here (real subtitles use fixed px sizing).
                                    fontSize = (subtitleSettings.textSize / rememberAppFontSize().value.scale).sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = subtitlePreviewFontFamily,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        drawStyle = Stroke(
                                            width = previewStrokeWidth,
                                            join = StrokeJoin.Round
                                        )
                                    )
                                )
                            }
                            Text(
                                text = androidx.compose.ui.res.stringResource(R.string.subtitle_preview_text),
                                modifier = Modifier.padding(previewStrokeInset),
                                color = Color(subtitleSettings.effectiveTextColor),
                                // Preview must show the real subtitle size (see outline Text above).
                                fontSize = (subtitleSettings.textSize / rememberAppFontSize().value.scale).sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = subtitlePreviewFontFamily
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    PlayerSettingsDivider()

                    // Subtitle text size, adjusted with +/- so a TV remote works
                    SubtitleStepperRow(
                        // Round 51: plain label — the value lives in the
                        // stepper pill ("20 sp"), it was shown twice before.
                        label = androidx.compose.ui.res.stringResource(
                            R.string.player_settings_text_size_label),
                        valueText = "${subtitleSettings.textSize.toInt()} sp".localizeDigits(appLanguage),
                        canDecrease = subtitleSettings.textSize > 10f,
                        canIncrease = subtitleSettings.textSize < 60f,
                        decreaseLabel = R.string.player_subtitle_smaller,
                        increaseLabel = R.string.player_subtitle_larger,
                        onDecrease = {
                            onSubtitleSettingsChanged(
                                subtitleSettings.copy(
                                    textSize = (subtitleSettings.textSize - 1f).coerceIn(10f, 60f)
                                )
                            )
                        },
                        onIncrease = {
                            onSubtitleSettingsChanged(
                                subtitleSettings.copy(
                                    textSize = (subtitleSettings.textSize + 1f).coerceIn(10f, 60f)
                                )
                            )
                        }
                    )

                    PlayerSettingsDivider()

                    // Subtitle text colour: one tap row, opening the colour
                    // grid + transparency sheet.
                    SubtitleColorRow(
                        label = androidx.compose.ui.res.stringResource(R.string.subtitle_text_color),
                        colorArgb = subtitleSettings.textColor,
                        onClick = { showTextColorSheet = true }
                    )

                    PlayerSettingsDivider()

                    // Subtitle background colour: one tap row, opening the colour
                    // grid + transparency sheet.
                    SubtitleColorRow(
                        label = androidx.compose.ui.res.stringResource(R.string.subtitle_background_color),
                        colorArgb = subtitleSettings.borderColor,
                        onClick = { showBackgroundColorSheet = true }
                    )

                    PlayerSettingsDivider()

                    // Subtitle outline colour (drawn with or without a
                    // background): one tap row, opening the colour grid +
                    // transparency sheet.
                    SubtitleColorRow(
                        label = androidx.compose.ui.res.stringResource(R.string.subtitle_outline_color),
                        colorArgb = subtitleSettings.outlineColor,
                        onClick = { showOutlineColorSheet = true }
                    )

                    PlayerSettingsDivider()

                    // Vertical offset (positive moves the subtitles up), in
                    // 1 dp steps like the Settings screen (round 28: was 5 dp;
                    // the step mirrors SUBTITLE_VERTICAL_OFFSET_STEP in
                    // PlayerSettingsScreen.kt, which is private, so it is kept
                    // in sync here by hand). Hold − / + to move faster.
                    SubtitleStepperRow(
                        label = androidx.compose.ui.res.stringResource(R.string.subtitle_vertical_offset),
                        valueText = androidx.compose.ui.res.stringResource(
                            R.string.player_settings_dp_value,
                            subtitleSettings.verticalOffsetDp
                        ).localizeDigits(appLanguage),
                        canDecrease = subtitleSettings.verticalOffsetDp > -100,
                        canIncrease = subtitleSettings.verticalOffsetDp < 100,
                        decreaseLabel = R.string.player_subtitle_offset_down,
                        increaseLabel = R.string.player_subtitle_offset_up,
                        onDecrease = {
                            onSubtitleSettingsChanged(
                                subtitleSettings.copy(
                                    verticalOffsetDp = (subtitleSettings.verticalOffsetDp - 1).coerceIn(-100, 100)
                                )
                            )
                        },
                        onIncrease = {
                            onSubtitleSettingsChanged(
                                subtitleSettings.copy(
                                    verticalOffsetDp = (subtitleSettings.verticalOffsetDp + 1).coerceIn(-100, 100)
                                )
                            )
                        }
                    )

                    PlayerSettingsDivider()

                    // Outline thickness 0–8 (0 = off), in 1 dp steps;
                    // the overlay draws the exact value (round 76).
                    SubtitleStepperRow(
                        label = androidx.compose.ui.res.stringResource(R.string.subtitle_outline_thickness),
                        valueText = androidx.compose.ui.res.stringResource(
                            R.string.player_settings_dp_value,
                            subtitleSettings.outlineThicknessDp.roundToInt()
                        ).localizeDigits(appLanguage),
                        canDecrease = subtitleSettings.outlineThicknessDp > 0f,
                        canIncrease = subtitleSettings.outlineThicknessDp < 8f,
                        decreaseLabel = R.string.player_subtitle_outline_thinner,
                        increaseLabel = R.string.player_subtitle_outline_thicker,
                        onDecrease = {
                            onSubtitleSettingsChanged(
                                subtitleSettings.copy(
                                    outlineThicknessDp = (subtitleSettings.outlineThicknessDp - 1f).coerceIn(0f, 8f)
                                )
                            )
                        },
                        onIncrease = {
                            onSubtitleSettingsChanged(
                                subtitleSettings.copy(
                                    outlineThicknessDp = (subtitleSettings.outlineThicknessDp + 1f).coerceIn(0f, 8f)
                                )
                            )
                        }
                    )
                    Text(
                        text = androidx.compose.ui.res.stringResource(R.string.subtitle_outline_thickness_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(
                            start = 14.dp, end = 14.dp, top = 2.dp, bottom = 14.dp)
                    )
                    // The three opacities (text / background / outline) now live
                    // in their colour's sheet, on the transparency slider there.
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp).tvFocusBorder(CircleShape)
            ) {
                Text(
                    androidx.compose.ui.res.stringResource(R.string.close),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    )

    // ---------- Custom colour pickers ----------
    if (showTextColorPicker) {
        ColorPickerDialog(
            initialColor = subtitleSettings.textColor,
            onDismiss = { showTextColorPicker = false },
            onColorSelected = {
                onSubtitleSettingsChanged(subtitleSettings.copy(textColor = it))
            }
        )
    }
    if (showBackgroundColorPicker) {
        ColorPickerDialog(
            initialColor = subtitleSettings.borderColor,
            onDismiss = { showBackgroundColorPicker = false },
            onColorSelected = {
                onSubtitleSettingsChanged(subtitleSettings.copy(borderColor = it))
            }
        )
    }
    if (showOutlineColorPicker) {
        ColorPickerDialog(
            initialColor = subtitleSettings.outlineColor,
            onDismiss = { showOutlineColorPicker = false },
            onColorSelected = {
                onSubtitleSettingsChanged(subtitleSettings.copy(outlineColor = it))
            }
        )
    }

    // ---------- Subtitle colour sheets ----------
    if (showTextColorSheet) {
        SubtitleColorSheet(
            title = androidx.compose.ui.res.stringResource(R.string.subtitle_text_color),
            colors = textColorChoices,
            selectedColor = subtitleSettings.textColor,
            onColorSelected = {
                onSubtitleSettingsChanged(subtitleSettings.copy(textColor = it))
            },
            opacity = subtitleSettings.textOpacity,
            onOpacityChange = {
                onSubtitleSettingsChanged(subtitleSettings.copy(textOpacity = it))
            },
            onCustomColorClick = {
                showTextColorSheet = false
                showTextColorPicker = true
            },
            onDismiss = {
                onInteraction()
                showTextColorSheet = false
            }
        )
    }
    if (showBackgroundColorSheet) {
        SubtitleColorSheet(
            title = androidx.compose.ui.res.stringResource(R.string.subtitle_background_color),
            colors = backgroundColorChoices,
            selectedColor = subtitleSettings.borderColor,
            onColorSelected = {
                onSubtitleSettingsChanged(subtitleSettings.copy(borderColor = it))
            },
            opacity = subtitleSettings.backgroundOpacity,
            onOpacityChange = {
                onSubtitleSettingsChanged(subtitleSettings.copy(backgroundOpacity = it))
            },
            onCustomColorClick = {
                showBackgroundColorSheet = false
                showBackgroundColorPicker = true
            },
            onDismiss = {
                onInteraction()
                showBackgroundColorSheet = false
            }
        )
    }
    if (showOutlineColorSheet) {
        SubtitleColorSheet(
            title = androidx.compose.ui.res.stringResource(R.string.subtitle_outline_color),
            colors = outlineColorChoices,
            selectedColor = subtitleSettings.outlineColor,
            onColorSelected = {
                onSubtitleSettingsChanged(subtitleSettings.copy(outlineColor = it))
            },
            opacity = subtitleSettings.outlineOpacity,
            onOpacityChange = {
                onSubtitleSettingsChanged(subtitleSettings.copy(outlineOpacity = it))
            },
            onCustomColorClick = {
                showOutlineColorSheet = false
                showOutlineColorPicker = true
            },
            onDismiss = {
                onInteraction()
                showOutlineColorSheet = false
            }
        )
    }

    // ---------- Sub-popups ----------
    if (showAudioPicker) {
        val options = mutableListOf<PickerOption>()
        options += PickerOption(
            label = noneLabel,
            isSelected = audioTrackGroups.none { it.isSelected },
            onSelect = {
                trackSelector?.setParameters(
                    trackSelector.buildUponParameters()
                        .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                )
            }
        )
        audioTrackGroups.forEachIndexed { groupIndex, trackGroup ->
            for (i in 0 until trackGroup.length) {
                val format = trackGroup.getTrackFormat(i)
                options += PickerOption(
                    label = trackName(format, trackFallback("${groupIndex + 1}.${i + 1}".localizeDigits(appLanguage))),
                    isSelected = trackGroup.isTrackSelected(i),
                    onSelect = {
                        trackSelector?.setParameters(
                            trackSelector.buildUponParameters()
                                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                                .setOverrideForType(
                                    TrackSelectionOverride(trackGroup.mediaTrackGroup, i)
                                )
                        )
                    }
                )
            }
        }
        OptionPickerDialog(
            title = androidx.compose.ui.res.stringResource(R.string.audio_tracks),
            icon = Icons.Default.Audiotrack,
            options = options,
            onInteraction = onInteraction,
            onDismiss = {
                onInteraction()
                showAudioPicker = false
                returnTo(audioFocus)
            }
        )
    }

    if (showSubtitlePicker) {
        val options = mutableListOf<PickerOption>()
        options += PickerOption(
            label = noneLabel,
            isSelected = textTrackGroups.none { it.isSelected },
            onSelect = {
                trackSelector?.setParameters(
                    trackSelector.buildUponParameters()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                )
            }
        )
        textTrackGroups.forEachIndexed { groupIndex, trackGroup ->
            for (i in 0 until trackGroup.length) {
                val format = trackGroup.getTrackFormat(i)
                options += PickerOption(
                    label = trackName(format, subtitleFallback("${groupIndex + 1}.${i + 1}".localizeDigits(appLanguage))),
                    isSelected = trackGroup.isTrackSelected(i),
                    onSelect = {
                        trackSelector?.setParameters(
                            trackSelector.buildUponParameters()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                .setOverrideForType(
                                    TrackSelectionOverride(trackGroup.mediaTrackGroup, i)
                                )
                        )
                    }
                )
            }
        }
        OptionPickerDialog(
            title = androidx.compose.ui.res.stringResource(R.string.subtitles),
            icon = Icons.Default.Subtitles,
            options = options,
            onInteraction = onInteraction,
            onDismiss = {
                onInteraction()
                showSubtitlePicker = false
                returnTo(subtitleFocus)
            }
        )
    }

    if (showSpeedPicker) {
        OptionPickerDialog(
            title = androidx.compose.ui.res.stringResource(R.string.playback_speed),
            icon = Icons.Default.Speed,
            options = speedOptions.map { speed ->
                PickerOption(
                    label = formatPlaybackSpeed(speed, appLanguage),
                    isSelected = speed == playbackSpeed,
                    onSelect = { onPlaybackSpeedChanged(speed) }
                )
            },
            onInteraction = onInteraction,
            onDismiss = {
                onInteraction()
                showSpeedPicker = false
                returnTo(speedFocus)
            }
        )
    }
}

/**
 * Round 51 — grouped player-settings panel building blocks.
 *
 * The gear panel used to be a stack of separate "title over value" boxes
 * with the subtitle rows floating ungrouped underneath. It is now two
 * matte cards (Playback / Subtitle Settings): each row is one full-width
 * target with a small icon disc, the setting name and its current value
 * under it, and a chevron — the same reading order as the app's settings
 * screens. Fills go through [glassFill] and edges through [glassBorder],
 * so glass modes stay translucent/matte (no highlight layers) and
 * DEFAULT stays the plain opaque surfaceVariant, exactly as before.
 */

/** Small section label above a [PlayerSettingsCard]. */
@Composable
private fun PlayerSettingsSectionHeader(text: String, icon: ImageVector? = null) {
    Row(
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** One grouped section of the panel: a matte rounded card of rows. */
@Composable
private fun PlayerSettingsCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassBorder(RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(glassFill(MaterialTheme.colorScheme.surfaceVariant))
    ) {
        content()
    }
}

/** Hairline between rows inside a [PlayerSettingsCard], inset past the icon. */
@Composable
private fun PlayerSettingsDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 64.dp, end = 14.dp)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
    )
}

/** The matte icon disc at the start of a settings row. */
@Composable
private fun PlayerSettingIcon(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * One tappable row inside the player settings panel: icon disc, setting
 * name with its current value beneath it, chevron at the end. Tapping it
 * (or pressing OK on a remote) opens the matching option popup. The whole
 * row is the target (min 64dp tall) instead of only the old value box.
 */
@Composable
private fun PlayerSettingRow(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .tvBringIntoViewOnFocus()
            .settingsFocusBorder(isFocused, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (isPressed || isFocused)
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                else Color.Transparent
            )
            .semantics { contentDescription = "$title: $value" }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .heightIn(min = 64.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlayerSettingIcon(icon)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isFocused)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
    }
}

/** Focusable +/- button for the in-player subtitle steppers. */
@Composable
private fun SubtitleSizeButton(
    symbol: String,
    label: Int,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val actionDescription = androidx.compose.ui.res.stringResource(label)
    // Round 28: hold-to-repeat state, shared with stepperHoldRepeat below.
    val holdState = rememberStepperHoldRepeatState()

    Box(
        modifier = Modifier
            // 48dp target (round 31), with pressed feedback.
            .size(48.dp)
            .tvBringIntoViewOnFocus()
            .settingsFocusBorder(isFocused, CircleShape)
            .clip(CircleShape)
            .background(
                if (enabled)
                    MaterialTheme.colorScheme.primary.copy(alpha = if (isPressed || isFocused) 0.9f else 0.18f)
                else
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
            )
            .semantics { contentDescription = actionDescription }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = {
                    // The release click of a hold already stepped via the
                    // repeat loop; it must not add one more step.
                    if (!holdState.consumeReleaseClick()) onClick()
                }
            )
            // Round 28: holding − / + repeats with acceleration (same
            // behaviour as the Settings steppers). After clickable so the
            // pointer input sees the down first.
            .stepperHoldRepeat(holdState, enabled = enabled, canStep = enabled, onStep = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = when {
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                isPressed || isFocused -> MaterialTheme.colorScheme.onPrimary
                else -> MaterialTheme.colorScheme.onSurface
            }
        )
    }
}

/**
 * A numeric subtitle setting: label plus a − / value / + stepper, so a
 * TV remote can adjust it precisely. Wide dialogs (TV, landscape) get
 * label and stepper on one line; a narrow portrait dialog stacks the
 * label over a full-width stepper instead of squeezing both.
 */
@Composable
private fun SubtitleStepperRow(
    label: String,
    valueText: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    decreaseLabel: Int,
    increaseLabel: Int,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (maxWidth >= 360.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                SubtitleStepperControls(
                    valueText = valueText,
                    canDecrease = canDecrease,
                    canIncrease = canIncrease,
                    decreaseLabel = decreaseLabel,
                    increaseLabel = increaseLabel,
                    onDecrease = onDecrease,
                    onIncrease = onIncrease,
                    pillModifier = Modifier.widthIn(min = 72.dp)
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SubtitleStepperControls(
                        valueText = valueText,
                        canDecrease = canDecrease,
                        canIncrease = canIncrease,
                        decreaseLabel = decreaseLabel,
                        increaseLabel = increaseLabel,
                        onDecrease = onDecrease,
                        onIncrease = onIncrease,
                        pillModifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/** The − / value pill / + controls shared by both stepper layouts. */
@Composable
private fun SubtitleStepperControls(
    valueText: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    decreaseLabel: Int,
    increaseLabel: Int,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    pillModifier: Modifier = Modifier
) {
    SubtitleSizeButton(
        symbol = "−", label = decreaseLabel,
        enabled = canDecrease,
        onClick = onDecrease
    )
    Box(
        modifier = pillModifier
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = valueText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
    SubtitleSizeButton(
        symbol = "+", label = increaseLabel,
        enabled = canIncrease,
        onClick = onIncrease
    )
}

/**
 * One subtitle colour setting as a single row: label at the start, the
 * current colour as a ringed circle and a chevron at the end. Tapping
 * opens the colour grid + transparency sheet for that colour. The whole
 * row (min 60dp) is the target; before, only the bare text row was.
 */
@Composable
private fun SubtitleColorRow(
    label: String,
    colorArgb: Int,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvBringIntoViewOnFocus()
            .settingsFocusBorder(isFocused, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (isPressed || isFocused)
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                else Color.Transparent
            )
            .semantics { contentDescription = label }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .heightIn(min = 60.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(
                    if (colorArgb == Color.Transparent.toArgb())
                        Color.Gray.copy(alpha = 0.35f)
                    else Color(colorArgb)
                )
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (colorArgb == Color.Transparent.toArgb()) {
                Text(text = "—", color = MaterialTheme.colorScheme.onSurface)
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
    }
}

fun formatTime(milliseconds: Long): String {
    // Round 85 debug: clamp unknown/negative values (C.TIME_UNSET
    // from a live stream, a hand-edited history record) instead of
    // rendering "-1:-5"-style text, and format in Locale.US so the
    // digits are Latin before callers localise them — the JVM
    // default locale follows the app language, so a bare
    // String.format could emit Persian digits into English UI.
    val seconds = (milliseconds.coerceAtLeast(0L) / 1000)
        .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    val minutes = seconds / 60
    val remainingSeconds = seconds % 60
    val hours = minutes / 60
    val remainingMinutes = minutes % 60
    
    return if (hours > 0) {
        String.format(java.util.Locale.US, "%02d:%02d:%02d", hours, remainingMinutes, remainingSeconds)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", remainingMinutes, remainingSeconds)
    }
}