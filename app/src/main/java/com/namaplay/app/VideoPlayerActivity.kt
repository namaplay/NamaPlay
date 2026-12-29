package com.namaplay.app

import android.Manifest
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
import androidx.core.content.ContextCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.snapshotFlow
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.namaplay.app.screens.AppLockGate
import com.namaplay.app.utils.formatPercentText
import com.namaplay.app.utils.formatPlaybackSpeed
import com.namaplay.app.utils.AppLock
import com.namaplay.app.utils.AppLockKeyAction
import com.namaplay.app.utils.appLockKeyAction
import com.namaplay.app.utils.PanicButton
import com.namaplay.app.utils.ProvideHapticFeedback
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
import androidx.compose.foundation.layout.absoluteOffset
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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.draw.alpha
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
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.ForwardingRenderer
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import com.namaplay.app.utils.BUFFERING_WATCHDOG_TIMEOUT_MS
import com.namaplay.app.utils.RETRY_WATCHDOG_TIMEOUT_MS
import com.namaplay.app.utils.bufferingProgressed
import com.namaplay.app.utils.bufferingWatchdogExpired
import com.namaplay.app.utils.isAdaptiveStream
import com.namaplay.app.utils.qualityCapMaxHeight
import com.namaplay.app.utils.repeatModeFor
import com.namaplay.app.utils.sortDecodersSoftwareFirst
import java.util.concurrent.atomic.AtomicInteger
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.namaplay.app.data.model.SubtitleSettings
import com.namaplay.app.data.model.Country
import com.namaplay.app.data.model.PlaybackRecord
import com.namaplay.app.data.model.TvChannel
import com.namaplay.app.data.model.decodePlaybackCountries
import com.namaplay.app.data.model.encodePlaybackCountries
import com.namaplay.app.data.model.WatchedEpisode
import com.namaplay.app.downloads.DownloadManager
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.PlaybackSupport
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.utils.TitleLanguage
import com.namaplay.app.utils.formatQuality
import com.namaplay.app.utils.isMeaningful
import com.namaplay.app.utils.localizeDigits
import com.namaplay.app.utils.localizeDigitsPreservingCodeTokens
import com.namaplay.app.utils.localizeTitleDigits
import com.namaplay.app.utils.takeIfMeaningful
import com.namaplay.app.utils.rememberAppFontSize
import com.namaplay.app.ui.theme.FontManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.namaplay.app.data.repository.SeasonsRepository
import com.namaplay.app.utils.AutoplayNextEpisode
import com.namaplay.app.components.PlayerPanel
import com.namaplay.app.utils.EpisodeListEntry
import com.namaplay.app.utils.PlaybackInfoSnapshot
import com.namaplay.app.utils.PlayerAudioEffects
import com.namaplay.app.utils.PlayerMediaSession
import com.namaplay.app.utils.PlayerSessionCarryover
import com.namaplay.app.utils.SleepTimerOption
import com.namaplay.app.utils.SubtitleFileSupport
import com.namaplay.app.utils.UploadedSubtitleStore
import com.namaplay.app.utils.episodeListEntries
import com.namaplay.app.utils.nextPlayableEntry
import com.namaplay.app.utils.previousPlayableEntry
import com.namaplay.app.utils.sleepMinutesRemaining
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Remove
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Slider
import androidx.compose.material3.rememberModalBottomSheetState
import com.namaplay.app.ui.theme.AppModalBottomSheet
import com.namaplay.app.utils.PLAYER_SPEED_DEFAULT
import com.namaplay.app.utils.PLAYER_SPEED_MAX
import com.namaplay.app.utils.PLAYER_SPEED_MIN
import com.namaplay.app.utils.PLAYER_SPEED_PRESETS
import com.namaplay.app.utils.clampPlayerSpeed
import com.namaplay.app.utils.holdDragSpeed
import com.namaplay.app.utils.longPressHoldBase
import com.namaplay.app.utils.pipButtonEnabled
import com.namaplay.app.utils.sameSeasonEntries
import com.namaplay.app.utils.seekIconSides
import com.namaplay.app.utils.steppedPlayerSpeed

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
        const val EXTRA_YEAR = "content_year"
        // Round 103: playing a downloaded file passes ONLY the
        // download id + the resume position stored on its record.
        // No catalogue ids / history URL travel with it, so
        // playbackEntry stays null and download playback never
        // creates or moves a Continue Watching / Home entry.
        // Round 122: Live TV session — inapplicable player
        // controls (subtitles, episodes, speed, seeking) hide.
        const val EXTRA_IS_LIVE_TV = "is_live_tv"
        const val EXTRA_LIVE_CHANNEL_INDEX = "live_channel_index"

        // Round 124: the visible channel list for prev/next
        // surfing. It can hold thousands of channels, far too
        // much for Intent extras (Binder limit), so it travels
        // in memory; only the index is in the Intent. Process
        // death loses surfing, never the playing channel.
        @Volatile
        private var liveChannelSession: List<TvChannel> = emptyList()
        const val EXTRA_DOWNLOAD_ID = "download_id"
        const val EXTRA_DOWNLOAD_RESUME_MS = "download_resume_ms"
        // Round 119: session carryover to the next/previous
        // episode (sleep timer option + deadline, playback
        // speed, resize/aspect mode) — see
        // PlayerSessionCarryover. Absent = fresh defaults.
        const val EXTRA_CARRY_SLEEP_OPTION = "carry_sleep_option"
        const val EXTRA_CARRY_SLEEP_DEADLINE_MS =
            "carry_sleep_deadline_ms"
        const val EXTRA_CARRY_SPEED = "carry_speed"
        const val EXTRA_CARRY_RESIZE_MODE = "carry_resize_mode"
        const val REQUEST_WRITE_SETTINGS = 1001

        fun start(
            context: Context, videoUrl: String, sourceType: String? = null,
            movieId: Int? = null, title: String? = null, image: String? = null,
            quality: String? = null, faTitle: String? = null,
            countries: List<Country> = emptyList(), year: Int = 0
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
                if (year > 0) putExtra(EXTRA_YEAR, year)
            }
            context.startActivity(intent)
        }
        
        /**
         * Starts the player for a live TV stream, optionally with the custom
         * HTTP User-Agent / Referer headers required by some IPTV streams.
         */
        fun startLiveTv(
            context: Context, videoUrl: String,
            userAgent: String? = null, referer: String? = null,
            channelName: String? = null,
            channels: List<TvChannel> = emptyList(),
            channelIndex: Int = -1
        ) {
            liveChannelSession = channels
            val intent = Intent(context, VideoPlayerActivity::class.java).apply {
                putExtra(EXTRA_VIDEO_URL, videoUrl)
                putExtra(EXTRA_IS_LIVE_TV, true)
                putExtra(EXTRA_LIVE_CHANNEL_INDEX, channelIndex)
                // Round 123: the channel name is the player
                // header title (displayTitle), like a movie or
                // series title. Display only — no playbackEntry
                // is created for Live TV, so no history record.
                if (!channelName.isNullOrBlank())
                    putExtra(EXTRA_TITLE, channelName)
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
            countries: List<Country> = emptyList(), year: Int = 0,
            carryover: PlayerSessionCarryover? = null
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
                if (year > 0) putExtra(EXTRA_YEAR, year)
                carryover?.let { carry ->
                    putExtra(
                        EXTRA_CARRY_SLEEP_OPTION, carry.sleepOption.name
                    )
                    putExtra(
                        EXTRA_CARRY_SLEEP_DEADLINE_MS,
                        carry.sleepDeadlineMs ?: 0L
                    )
                    putExtra(EXTRA_CARRY_SPEED, carry.playbackSpeed)
                    putExtra(EXTRA_CARRY_RESIZE_MODE, carry.resizeMode)
                }
            }
            context.startActivity(intent)
        }

        /**
         * Round 103 — play a downloaded file. [downloadId] +
         * [resumePositionMs] (null = from the start, incl. a
         * finished download replaying) are the whole playback
         * identity: no movie/series ids, so no Continue Watching
         * record, no watched-episode mark and no streamed next
         * episode can come out of it. Titles/quality are display
         * only. Position/finished save back onto the download
         * record (DownloadManager.updateWatchedProgress).
         */
        fun startDownload(
            context: Context, videoUrl: String, downloadId: String,
            resumePositionMs: Long? = null,
            title: String? = null, faTitle: String? = null,
            seasonTitle: String? = null, episodeTitle: String? = null,
            image: String? = null, quality: String? = null
        ) {
            val intent = Intent(context, VideoPlayerActivity::class.java).apply {
                putExtra(EXTRA_VIDEO_URL, videoUrl)
                putExtra(EXTRA_DOWNLOAD_ID, downloadId)
                resumePositionMs?.takeIf { it > 0L }?.let {
                    putExtra(EXTRA_DOWNLOAD_RESUME_MS, it)
                }
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_FA_TITLE, faTitle)
                putExtra(EXTRA_SEASON_TITLE, seasonTitle)
                putExtra(EXTRA_EPISODE_TITLE, episodeTitle)
                putExtra(EXTRA_IMAGE, image)
                putExtra(EXTRA_QUALITY, quality)
            }
            context.startActivity(intent)
        }

        fun startFromHistory(context: Context, entry: PlaybackRecord) {
            if (entry.type == "movie") {
                start(context, entry.url, entry.sourceType, entry.contentId, entry.title,
                    entry.image, entry.quality, faTitle = entry.faTitle,
                    countries = entry.countries, year = entry.year)
            } else if (entry.type == "series" && entry.seasonId != null && entry.episodeId != null) {
                startWithEpisodeInfo(context, entry.url, entry.contentId, entry.seasonId,
                    entry.episodeId, entry.sourceType, entry.title, entry.seasonTitle,
                    entry.episodeTitle, entry.image, entry.quality, seriesFaTitle = entry.faTitle,
                    countries = entry.countries, year = entry.year)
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
    // Round 103: non-null only for download playback, which has
    // no playbackEntry and saves onto the download record only.
    private var downloadId: String? = null
    private var isLiveTv: Boolean = false
    private var hasPlayedMedia = false
    private var playerInitialized = false

    private fun persistPlayback(player: ExoPlayer?, ended: Boolean = false) {
        if (!hasPlayedMedia || player == null) return
        val isEnded = ended || player.playbackState == Player.STATE_ENDED
        try {
            val download = downloadId
            if (download != null) {
                // Round 103: download playback writes ONLY its
                // own record — never playback history, so it
                // cannot appear in Continue Watching / Home.
                DownloadManager.updateWatchedProgress(
                    this, download, player.currentPosition,
                    player.duration, isEnded
                )
                return
            }
            val entry = playbackEntry ?: return
            StorageUtils.savePlaybackProgress(this, entry, player.currentPosition, player.duration,
                isEnded)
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
     *      through the EXISTING persist path: [persistPlayback]
     *      -> [StorageUtils.savePlaybackProgress], a synchronous file
     *      write to playback_history.json (temp file + atomic rename;
     *      StorageUtils.kt:858-883, 900-910) — or, for a download
     *      (round 103), a committed save onto its record only. It
     *      returns only after the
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
     *  (4) NO process kill, and downloads are NOT stopped.
     *      The delayed killProcess() backstop (round 10) had
     *      two faults once in-app downloads existed: it
     *      interrupted active transfers mid-write, and
     *      DownloadService is START_STICKY, so the system
     *      restarted it in a fresh process. Round 112 then
     *      parked downloads as PAUSED, stopped the service
     *      and cleared its notifications on panic — Jason
     *      reported exactly that as the bug (round 113):
     *      download started, film watched, panic pressed,
     *      notification gone, download stopped/paused on
     *      reopen. Panic now only closes the UI task:
     *      before finishing, while still foreground,
     *      DownloadManager.ensureDownloadsKeepRunning
     *      pumps the queue and force-re-asserts the
     *      foreground download service + its progress
     *      notification; then the task is finished/removed
     *      as in (2)/(3). The service is stopWithTask=false
     *      and answers onTaskRemoved by keeping active work
     *      running and re-asserting the notification (same
     *      as a Recents swipe), so transfers continue in
     *      their DOWNLOADING/QUEUED state behind the
     *      removed task, notification up, process alive.
     *      With no downloads, nothing is raised and the
     *      empty process may linger or be reaped; the task
     *      is gone from recents because finishAndRemoveTask
     *      removed it, not because the process died.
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
        try { exoPlayer?.playWhenReady = false } catch (_: Exception) { /* Player may already be released. */ }
        persistPlayback(exoPlayer)
        // Round 113: downloads keep running through the
        // panic close. Re-assert their foreground service +
        // notification BEFORE the task goes, while this
        // activity is still foreground (exempt FGS start);
        // onTaskRemoved then keeps/re-asserts them like a
        // Recents swipe. Never pause/stop/clear downloads
        // here, and never kill the process (see doc above).
        try {
            DownloadManager.ensureDownloadsKeepRunning(
                this, forceServiceReassert = true
            )
        } catch (_: Exception) { /* Panic close must continue regardless. */ }
        try { finishAffinity() } catch (_: Exception) { /* Panic close must continue regardless. */ }
        try {
            val activityManager =
                getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            for (appTask in activityManager.appTasks) {
                try { appTask.finishAndRemoveTask() } catch (_: Exception) { /* Panic close must continue regardless. */ }
            }
        } catch (_: Exception) { /* Panic close must continue regardless. */ }
        try { finishAndRemoveTask() } catch (_: Exception) { /* Last-resort close; nothing else to try. */ }
        // Deliberately no killProcess backstop — the task
        // removal above is the close; killing the process
        // would interrupt downloads the panic must leave
        // running (round 113).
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
    // Round 110: true while the player window is actually in
    // front of the user — resumed fullscreen or visible in PiP.
    // False once stopped (PiP dismissed, app backgrounded): the
    // auto-retry effect must not resurrect audio behind the
    // window, and onStop pauses playback (see below).
    private val playerForegroundState = mutableStateOf(true)
    // Round 119: true while the window is in Picture-in-Picture.
    // Shared with the composable so a pause / error / sleep
    // timer firing inside PiP can never raise the full controls
    // overlay (or the error panel) in the small window.
    private val isInPictureInPictureState = mutableStateOf(false)
    // A monotonic timestamp, shared with Compose. +1 guarantees that two events
    // in the same clock tick still restart LaunchedEffect(lastInteraction).
    private val lastInteractionState = mutableLongStateOf(SystemClock.elapsedRealtimeNanos())
    private var swallowedRevealKey: Int? = null
    private var swallowedBackKey = false
    private var remoteSeekTimeSeconds = 10

    /**
     * Round 119: the TV/remote seek amount is read LIVE on
     * every seek key. It used to be loaded once in onCreate,
     * so changing the seek amount in the in-player panel (or
     * app settings) never reached the remote until the player
     * was reopened.
     */
    private fun liveRemoteSeekTimeSeconds(): Int {
        remoteSeekTimeSeconds = try {
            StorageUtils.loadVideoPlayerSettings(this).seekTimeSeconds
        } catch (_: Exception) {
            remoteSeekTimeSeconds
        }
        return remoteSeekTimeSeconds
    }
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

    // super.dispatchKeyEvent is ComponentActivity's own override;
    // calling super from the subclass is the intended use.
    @android.annotation.SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // Called BEFORE focused Compose controls can consume a key, unlike
        // onKeyDown. In particular the first OK from a hidden overlay may not
        // reach onKeyDown if an exiting button still has focus for one frame.
        // Round 112: while the APP lock is engaged, no key may reach
        // the player behind it — before, a TV remote could play/pause,
        // seek and open the settings dialog behind the lock screen,
        // and D-pad focus stayed on the covered controls. Only the
        // lock screen's own focus/activate keys pass (content focus
        // is disabled by AppLockGate, Unlock holds focus); Back and
        // media/menu keys are swallowed; volume stays the system's.
        if (AppLock.isLocked) {
            return when (appLockKeyAction(event.keyCode)) {
                AppLockKeyAction.LOCK_UI,
                AppLockKeyAction.PASS_THROUGH ->
                    super.dispatchKeyEvent(event)
                AppLockKeyAction.SWALLOW -> true
            }
        }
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
                    try { exoPlayer?.playWhenReady = false } catch (_: Exception) { /* Player may already be released. */ }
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
        // Round 103: a download id makes this download playback —
        // catalogue ids are dropped even if somehow present, so
        // no Continue Watching record, watched-episode mark or
        // streamed next episode can come out of it.
        downloadId = intent.getStringExtra(EXTRA_DOWNLOAD_ID)
            ?.takeIf { it.isNotBlank() }
        isLiveTv = intent.getBooleanExtra(EXTRA_IS_LIVE_TV, false)
        val isDownload = downloadId != null
        seriesId = if (isDownload) null else
            intent.getIntExtra(EXTRA_SERIES_ID, -1).takeIf { it != -1 }
        seasonId = if (isDownload) null else
            intent.getIntExtra(EXTRA_SEASON_ID, -1).takeIf { it != -1 }
        episodeId = if (isDownload) null else
            intent.getIntExtra(EXTRA_EPISODE_ID, -1).takeIf { it != -1 }
        streamUserAgent = intent.getStringExtra(EXTRA_USER_AGENT)
        streamReferer = intent.getStringExtra(EXTRA_REFERER)
        sourceType = intent.getStringExtra(EXTRA_SOURCE_TYPE)

        // A catalogue identity is required: live TV, bare URLs
        // and downloads (round 103) are not history items.
        val streamUrl = videoUrl.orEmpty()
        val movieId = if (isDownload) null else
            intent.getIntExtra(EXTRA_MOVIE_ID, -1).takeIf { it > 0 }
        playbackEntry = when {
            movieId != null -> PlaybackRecord(
                type = "movie", contentId = movieId,
                title = intent.getStringExtra(EXTRA_TITLE).orEmpty(),
                faTitle = intent.getStringExtra(EXTRA_FA_TITLE),
                image = intent.getStringExtra(EXTRA_IMAGE).orEmpty(),
                url = streamUrl, quality = intent.getStringExtra(EXTRA_QUALITY).orEmpty(),
                sourceType = sourceType,
                countries = decodePlaybackCountries(intent.getStringExtra(EXTRA_COUNTRIES)),
                year = intent.getIntExtra(EXTRA_YEAR, 0)
            )
            seriesId != null && seasonId != null && episodeId != null -> PlaybackRecord(
                type = "series", contentId = seriesId!!,
                title = intent.getStringExtra(EXTRA_TITLE).orEmpty(),
                faTitle = intent.getStringExtra(EXTRA_FA_TITLE),
                image = intent.getStringExtra(EXTRA_IMAGE).orEmpty(),
                url = streamUrl, quality = intent.getStringExtra(EXTRA_QUALITY).orEmpty(),
                sourceType = sourceType, seasonId = seasonId,
                seasonTitle = intent.getStringExtra(EXTRA_SEASON_TITLE),
                episodeId = episodeId, episodeTitle = intent.getStringExtra(EXTRA_EPISODE_TITLE),
                countries = decodePlaybackCountries(intent.getStringExtra(EXTRA_COUNTRIES)),
                year = intent.getIntExtra(EXTRA_YEAR, 0)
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
              // Round 111: same haptic gate as MainActivity.
              ProvideHapticFeedback {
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
                                isLiveTv = isLiveTv,
                                liveChannels = if (isLiveTv) {
                                    liveChannelSession
                                } else {
                                    emptyList()
                                },
                                liveChannelIndex = intent.getIntExtra(
                                    EXTRA_LIVE_CHANNEL_INDEX, -1
                                ),
                                downloadPlayback = downloadId != null,
                                downloadResumeMs = intent.getLongExtra(
                                    EXTRA_DOWNLOAD_RESUME_MS, 0L
                                ).takeIf { it > 0L },
                                displayTitle =
                                    intent.getStringExtra(EXTRA_TITLE),
                                displayFaTitle =
                                    intent.getStringExtra(EXTRA_FA_TITLE),
                                displaySeasonTitle =
                                    intent.getStringExtra(EXTRA_SEASON_TITLE),
                                displayEpisodeTitle =
                                    intent.getStringExtra(EXTRA_EPISODE_TITLE),
                                displayQuality =
                                    intent.getStringExtra(EXTRA_QUALITY),
                                externalShowControls = showControlsState,
                                externalShowSettingsDialog = showSettingsDialogState,
                                externalShowSpeedDialog = showSpeedDialogState,
                                externalShowPlaybackError = showPlaybackErrorState,
                                externalIsLocked = isPlayerLockedState,
                                externalPlayerForeground = playerForegroundState,
                                externalIsInPictureInPicture =
                                    isInPictureInPictureState,
                                carryover = PlayerSessionCarryover
                                    .fromIntentValues(
                                        intent.getStringExtra(
                                            EXTRA_CARRY_SLEEP_OPTION
                                        ),
                                        intent.getLongExtra(
                                            EXTRA_CARRY_SLEEP_DEADLINE_MS,
                                            0L
                                        ),
                                        intent.getFloatExtra(
                                            EXTRA_CARRY_SPEED, 1.0f
                                        ),
                                        intent.getIntExtra(
                                            EXTRA_CARRY_RESIZE_MODE, 0
                                        )
                                    ),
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
                        // Round 119: replay from the start when
                        // ended — playWhenReady alone never
                        // restarts an ended player.
                        if (!player.playWhenReady &&
                            player.playbackState == Player.STATE_ENDED
                        ) {
                            player.seekTo(0L)
                        }
                        player.playWhenReady = !player.playWhenReady
                        showControlsState.value = true
                        return true
                    }
                    KeyEvent.KEYCODE_MEDIA_PLAY -> {
                        if (player.playbackState == Player.STATE_ENDED) {
                            player.seekTo(0L)
                        }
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
                        // Round 122: no seeking on Live TV.
                        if (isLiveTv || !player.isCurrentMediaItemSeekable) {
                            showControlsState.value = true
                            return true
                        }
                        if (!isTv) {
                            // Keep the existing phone key behavior unchanged.
                            val seekMs = liveRemoteSeekTimeSeconds() * 1000L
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
                                val seekMs = holdSeekStep(liveRemoteSeekTimeSeconds() * 1000L, repeatCount)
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
        playerForegroundState.value = true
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
        // Round 119: entering PiP also calls onPause (with
        // isInPictureInPictureMode already true) — raising the
        // controls here flashed the full overlay in the small
        // window; only a real backgrounding raises them.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N ||
            !isInPictureInPictureMode) {
            showControlsState.value = true
        }
        swallowedRevealKey = null
        swallowedBackKey = false
        try {
            if (playerInitialized && exoPlayer != null) {
                persistPlayback(exoPlayer)
                // Round 29 — entering PiP also calls onPause(): keep the
                // video playing in the small window instead of pausing it.
                // isInPictureInPictureMode is already true here during a
                // PiP entry (API 24+, same as minSdk).
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N ||
            !isInPictureInPictureMode) {
                    playerForegroundState.value = false
                    exoPlayer?.playWhenReady = false
                }
            }
        } catch (_: Exception) {
            // The player may already have been released.
        }
        super.onPause()
    }

    override fun onStop() {
        // Round 110: onStop means the window is no longer
        // visible at all — crucially including PiP being
        // dismissed/closed, where onPause already ran (and
        // deliberately did not pause) when PiP was ENTERED.
        // Without this, dismissing PiP left the audio playing
        // behind the window indefinitely (live TV forever: it
        // never ends), because a stopped activity is not
        // necessarily destroyed, so the player's
        // DisposableEffect release may never run. Expanding PiP
        // back to fullscreen does not call onStop, so this
        // cannot pause a PiP the user is still watching.
        playerForegroundState.value = false
        try {
            if (playerInitialized && exoPlayer != null) {
                persistPlayback(exoPlayer)
                exoPlayer?.playWhenReady = false
            }
        } catch (_: Exception) {
            // The player may already have been released.
        }
        super.onStop()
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
        isInPictureInPictureState.value = isInPictureInPictureMode
        showControlsState.value = !isInPictureInPictureMode
        // Round 110: visible in PiP counts as foreground (retry
        // may run, audio is wanted). Leaving PiP does not clear
        // it here: expanding back resumes (onResume), dismissing
        // stops (onStop clears + pauses) — this callback alone
        // cannot tell the two apart.
        if (isInPictureInPictureMode) {
            playerForegroundState.value = true
        }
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
    // Round 123: a live item never resumes at the paused
    // position on re-prepare — after a long pause that point
    // is behind the live window and fails again; TIME_UNSET
    // rejoins at the live edge. Short pauses never reach
    // here: they just flip playWhenReady and continue from
    // the paused point inside the window.
    val resumeAt = player.currentPosition.takeIf {
        it > 0L && player.isCurrentMediaItemSeekable &&
            !player.isCurrentMediaItemLive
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

/**
 * Round 112: the panic (quick-exit) button, deliberately
 * separate and distinct from the black-circle back/lock/
 * settings neighbours — its own gradient disc with a white X
 * and a brighter edge. Callers add PanicButton.EXTRA_SEPARATION_DP
 * of extra space between it and the neighbouring group.
 *
 * Round 119: the rendered disc is 42dp with a 22dp X, in the
 * top bar and beside unlock alike (48dp was too big, 36dp read
 * too small); the touch target stays 48dp.
 */
@Composable
private fun PanicCloseButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    discSize: androidx.compose.ui.unit.Dp = 42.dp
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .tvFocusBorder(CircleShape)
            .semantics(mergeDescendants = true) {
                role = Role.Button
            }
            .clickable(
                interactionSource = remember {
                    MutableInteractionSource()
                },
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(discSize)
                // Solid readable disc with a gradient ring, not
                // gradient-only: white on the orange gradient end
                // was low-contrast over bright video (round 112
                // design judgment), while the ring keeps the
                // quick-exit identity distinct from neighbours.
                .background(Color(0xFFB71C1C), CircleShape)
                .border(
                    BorderStroke(
                        1.5.dp,
                        Brush.linearGradient(
                            PanicButton.GRADIENT_COLORS_ARGB
                                .map { Color(it) }
                        )
                    ),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = androidx.compose.ui.res
                    .stringResource(R.string.panic_button_close_app),
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/** Round 124: red LIVE pill beside the channel name. */
@Composable
private fun LiveBadge() {
    Box(
        modifier = Modifier
            .background(Color(0xFFD32F2F), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = androidx.compose.ui.res.stringResource(
                R.string.player_live_badge
            ),
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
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
    // Round 122: Live TV hides inapplicable controls.
    isLiveTv: Boolean = false,
    // Round 124: visible channels for prev/next surfing.
    liveChannels: List<TvChannel> = emptyList(),
    liveChannelIndex: Int = -1,
    // Round 103 download playback: [playbackEntry] is null, the
    // resume position comes from the download record (null =
    // from the start / finished replay), periodic saves still
    // run (they land on the download record), and the header
    // title comes from the display fields below.
    downloadPlayback: Boolean = false,
    downloadResumeMs: Long? = null,
    displayTitle: String? = null,
    displayFaTitle: String? = null,
    displaySeasonTitle: String? = null,
    displayEpisodeTitle: String? = null,
    displayQuality: String? = null,
    externalShowControls: androidx.compose.runtime.MutableState<Boolean>? = null,
    externalShowSettingsDialog: androidx.compose.runtime.MutableState<Boolean>? = null,
    externalShowSpeedDialog: androidx.compose.runtime.MutableState<Boolean>? = null,
    externalShowPlaybackError: androidx.compose.runtime.MutableState<Boolean>? = null,
    externalIsLocked: MutableState<Boolean>? = null,
    externalPlayerForeground: MutableState<Boolean>? = null,
    externalIsInPictureInPicture: MutableState<Boolean>? = null,
    // Round 119: sleep timer / speed / resize mode carried
    // over from the previous episode of this session.
    carryover: PlayerSessionCarryover = PlayerSessionCarryover.NONE,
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
    // Round 124: channel surfing swaps the effective source
    // in place, so orientation, resize mode and player
    // settings survive; the player itself is recreated by
    // the remember keys below and the old one released.
    var liveIndex by remember(liveChannels, liveChannelIndex) {
        mutableStateOf(
            liveChannelIndex.takeIf { it in liveChannels.indices }
                ?: liveChannels.indexOfFirst { it.url == videoUrl }
        )
    }
    val liveChannel = if (isLiveTv) {
        liveChannels.getOrNull(liveIndex)
    } else {
        null
    }
    val effectiveVideoUrl = liveChannel?.url ?: videoUrl
    val effectiveUserAgent = liveChannel?.userAgent ?: userAgent
    val effectiveReferer = liveChannel?.referer ?: referer
    val effectiveDisplayTitle = liveChannel?.name ?: displayTitle
    // Only unfinished items resume. Finished items replay from
    // the beginning. A download resumes from its own record's
    // position (round 103), never from playback history.
    var pendingResumeMs by remember(
        playbackEntry?.key, effectiveVideoUrl, downloadResumeMs
    ) {
        // «ادامه از آخرین موقعیت» off: every internal path
        // (history, Continue Watching, downloads) starts from
        // the beginning. History recording is untouched.
        val resumeEnabled = try {
            StorageUtils.loadVideoPlayerSettings(context)
                .resumeFromLastPosition
        } catch (_: Exception) {
            true
        }
        mutableStateOf(
            if (!resumeEnabled) null
            else downloadResumeMs?.takeIf { it > 0L }
                ?: playbackEntry?.let {
                    StorageUtils.playbackFor(context, it.key)
                }?.takeUnless { it.isFinished }
                    ?.positionMs?.takeIf { it > 0L }
        )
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
    // Round 110: a new source starts with a fresh auto-retry
    // budget; sustained playing earns it back (effect below).
    var autoRetryCount by remember(effectiveVideoUrl, sourceType) {
        mutableStateOf(0)
    }
    val playerForegroundHolder = externalPlayerForeground
        ?: remember { mutableStateOf(true) }
    val playerForeground by playerForegroundHolder
    val retryFocusRequester = remember { FocusRequester() }
    // Round 115: back/forward seek icons have their OWN
    // visibility, independent of the controls overlay — a
    // double-tap seek shows only the icons, never the progress
    // bar/buttons/full UI (round 114 raised the whole overlay;
    // reverted). Neither side is highlighted — no coloured ring
    // on click. They auto-hide 3s after the last seek tap.
    var showSeekIcons by remember { mutableStateOf(false) }
    // Round 117: which side the transient double-tap feedback
    // belongs to (false = back, true = forward). Null whenever
    // no transient feedback is up.
    var transientSeekForward by remember {
        mutableStateOf<Boolean?>(null)
    }
    var seekIconsInteraction by remember { mutableLongStateOf(0L) }
    // Round 113: episodes bottom-up sheet (same season only).
    var showEpisodesSheet by remember { mutableStateOf(false) }
    // Round 29 — the three new player buttons. The PlayerView reference is
    // a plain holder (not Compose state): the screenshot action only reads
    // it on tap, so no recomposition is needed when the view attaches.
    val playerViewHolder = remember {
        object {
            var view: PlayerView? = null
            // Round 128, item 4: last subtitle styling actually
            // applied to the PlayerView, so the AndroidView
            // update block (which runs on every recomposition,
            // e.g. the 250 ms position poll) does not rebuild
            // CaptionStyleCompat / re-set sizes on the main
            // thread for the whole film.
            var appliedSubtitleSettings: SubtitleSettings? = null
            var appliedTypeface: android.graphics.Typeface? = null
        }
    }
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
        // Round 119: the aspect/resize choice carries to the
        // next episode instead of resetting to Fit.
        mutableStateOf(carryover.sanitized().resizeMode)
    }
    var wasPlayingBeforeSeek by remember { mutableStateOf(false) }
    var playbackSpeed by remember {
        // Round 119: speed carries to the next episode too.
        // Round 122: Live TV always plays at 1x.
        mutableStateOf(
            if (isLiveTv) 1.0f
            else carryover.sanitized().playbackSpeed
        )
    }
    var speedBeforeHold by remember { mutableStateOf(1.0f) }
    // Round 119: the hold's floor — max(current, long-press
    // target), so holding never slows playback down.
    var holdSpeedBase by remember { mutableStateOf(1.0f) }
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
    var autoplayNextStarted by remember { mutableStateOf(false) }

    // Track selection state
    val showTrackSelectionDialogHolder = externalShowSettingsDialog ?: remember { mutableStateOf(false) }
    var showTrackSelectionDialog by showTrackSelectionDialogHolder
    var currentTracks by remember { mutableStateOf(Tracks.EMPTY) }
    var trackSelector by remember { mutableStateOf<DefaultTrackSelector?>(null) }
    val isInPictureInPictureHolder = externalIsInPictureInPicture
        ?: remember { mutableStateOf(false) }
    val isInPictureInPicture by isInPictureInPictureHolder
    // Round 119: in PiP the full controls never render, whatever
    // raised showControls (pause, error, sleep timer, headset).
    // Leaving PiP restores them via onPictureInPictureModeChanged.
    // Round 128: while the settings panel is open the
    // underlying controls (title, play disc, seek bar, bottom
    // buttons) are hidden outright instead of ghosting around
    // and through the panel; closing the panel restores them
    // (onDismiss below sets showControls again). showControls
    // itself is untouched, so Back/auto-hide semantics stay.
    val controlsInteractive = showControls && !isInPictureInPicture &&
        (!isTv || playerError == null || isRetrying) && !isLocked &&
        !showTrackSelectionDialog

    // On phones and predictive-back devices too: Back hides first, then exits.
    // Dialogs handle their own Back; the error panel retains its Back action.
    // While locked, Back unlocks instead of hiding or exiting.
    BackHandler(enabled = isLocked) {
        markInteraction()
        isLocked = false
        showControls = true
    }
    BackHandler(enabled = showControls && !isLocked && !showTrackSelectionDialog &&
        !showSpeedDropdown && !showEpisodesSheet && playerError == null) {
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
            !showTrackSelectionDialog && !showSpeedDropdown &&
            !showEpisodesSheet) {
            withFrameNanos { }
            try { playFocusRequester.requestFocus() } catch (_: IllegalStateException) { /* Focus target not attached yet; ignore. */ }
        }
    }
    fun restorePlayerControl(requester: FocusRequester) {
        if (isTv) scope.launch {
            withFrameNanos { }
            try { requester.requestFocus() } catch (_: IllegalStateException) { /* Focus target not attached yet; ignore. */ }
        }
    }

    // Round 115: one preset list (0.25x..4.0x, the original
    // range) shared by the speed dialog chips and the panel's
    // speed row; the dialog slider covers the same range in
    // 0.25x steps. Hold-for-speed keeps its own range.
    val speedOptions = PLAYER_SPEED_PRESETS
    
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
    
    // Load video player settings (without affecting playback speed).
    // Round 112: mutable — the in-player panel edits seek amount,
    // buffer preset, autoplay, volume boost and night mode, and
    // every change persists through the same store Settings uses.
    var videoPlayerSettings by remember(context) {
        mutableStateOf(
            try {
                StorageUtils.loadVideoPlayerSettings(context)
            } catch (e: Exception) {
                com.namaplay.app.data.model.VideoPlayerSettings.DEFAULT
            }
        )
    }
    fun updateVideoPlayerSettings(
        newSettings: com.namaplay.app.data.model.VideoPlayerSettings
    ) {
        markInteraction()
        val clean = newSettings.sanitized()
        videoPlayerSettings = clean
        try {
            StorageUtils.saveVideoPlayerSettings(context, clean)
        } catch (_: Exception) {
            // Ignore storage errors; the in-memory value still applies.
        }
    }
    // The player listener is remembered once; it must read the
    // latest autoplay/sleep choices, not the ones from first play.
    val latestVideoPlayerSettings by rememberUpdatedState(videoPlayerSettings)

    val adjustHoldSpeed by rememberUpdatedState { x: Float, pressX: Float, width: Float ->
        // Round 112: the hold starts at the persisted long-press
        // speed and dragging right raises it toward 4x. Round
        // 119: the floor is holdSpeedBase (never below the
        // speed playback was already at when the hold began).
        playbackSpeed = holdDragSpeed(holdSpeedBase, x, pressX, width)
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
    
    val uri = remember(effectiveVideoUrl) { Uri.parse(effectiveVideoUrl.trim()) }
    // Round 100: downloaded files play from their content/file URI
    // (DefaultDataSource handles both); online streams keep the
    // http(s)-with-host rule.
    val validUrl = ((uri.scheme.equals("https", ignoreCase = true) ||
        uri.scheme.equals("http", ignoreCase = true)) &&
        !uri.host.isNullOrBlank()) ||
        ((uri.scheme.equals("content", ignoreCase = true) ||
            uri.scheme.equals("file", ignoreCase = true)) &&
            !uri.path.isNullOrBlank())
    val mediaItem = remember(effectiveVideoUrl, sourceType) {
        if (validUrl) MediaItem.Builder().setUri(uri).apply {
            PlaybackSupport.mimeType(sourceType)?.let { setMimeType(it) }
        }.build() else null
    }

    fun mediaItemWithSubtitle(): MediaItem? {
        val base = mediaItem ?: return null
        val config = uploadedSubtitleConfig ?: return base
        return base.buildUpon().setSubtitleConfigurations(listOf(config)).build()
    }

    // Audio delay (ms), shared with the video renderer's
    // ForwardingRenderer below: the renderer reads it on the
    // playback thread while the panel edits it on the main
    // thread, so it lives in an AtomicInteger the
    // LaunchedEffect further down keeps in sync — a delay
    // change applies live, without rebuilding the player.
    val audioDelayMsHolder = remember {
        AtomicInteger(videoPlayerSettings.audioDelayMs)
    }

    // Round 128, items 4+12: an adaptive (HLS/DASH) stream is
    // known from the source type / URL up front, and from a
    // multi-rendition video group once tracks arrive (covers
    // extensionless adaptive URLs). The quality cap applies
    // only to Live TV / adaptive streams — a cap chosen for a
    // channel no longer constrains a progressive movie or
    // episode, and the panel hides the cap there (item 12).
    val adaptiveStream = isLiveTv ||
        isAdaptiveStream(effectiveVideoUrl, sourceType) ||
        currentTracks.groups.any {
            it.type == C.TRACK_TYPE_VIDEO && it.length > 1
        }

    // Round 128, item 4: one bandwidth meter for the whole
    // screen. The player is recreated on every channel zap /
    // source change, and a fresh meter each time made adaptive
    // selection re-probe from a conservative estimate on every
    // switch (low start, switch up, rebuffer). The estimate
    // now survives zaps within this player screen.
    val bandwidthMeter = remember(context) {
        DefaultBandwidthMeter.Builder(context).build()
    }

    val exoPlayer = remember(context, effectiveVideoUrl, sourceType, effectiveUserAgent, effectiveReferer) {
        if (mediaItem == null) null else try {
            val selector = DefaultTrackSelector(context)
            trackSelector = selector
            // Adaptive quality cap from the saved setting
            // (0 = auto), applied at creation so the first
            // selection already respects it; the
            // LaunchedEffect below re-applies it live.
            val capHeight = qualityCapMaxHeight(
                videoPlayerSettings.adaptiveQualityCapHeight
            ).takeIf { adaptiveStream }
            if (isLiveTv || capHeight != null) {
                selector.setParameters(
                    selector.buildUponParameters().apply {
                        if (isLiveTv) {
                            // Round 122: no subtitles at all on
                            // Live TV — embedded text tracks
                            // never render either.
                            setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        }
                        if (capHeight != null) {
                            setMaxVideoSize(Int.MAX_VALUE, capHeight)
                        }
                    }
                )
            }

            // Use the same headers for the stream, redirects and HLS segments.
            val httpDataSourceFactory = androidx.media3.datasource.DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(30000)
                .setReadTimeoutMs(30000)
            if (!effectiveUserAgent.isNullOrBlank()) {
                httpDataSourceFactory.setUserAgent(effectiveUserAgent)
            }
            if (!effectiveReferer.isNullOrBlank()) {
                httpDataSourceFactory.setDefaultRequestProperties(mapOf("Referer" to effectiveReferer))
            }
            val dataSourceFactory = androidx.media3.datasource.DefaultDataSource.Factory(context, httpDataSourceFactory)
            val mediaSourceFactory = androidx.media3.exoplayer.source.DefaultMediaSourceFactory(dataSourceFactory)

            // One renderers factory carrying both decoder
            // choices and the audio delay. Decoder fallback is
            // always on; preferring software decoders only
            // reorders the codec selector's list, and because
            // the factory is fixed when the player is built it
            // applies from the next playback. The audio delay
            // wraps ONLY the video renderer: a positive delay
            // means the sound is heard later, so video frames
            // are shown earlier by rendering them against a
            // position shifted forward by the delay. Audio and
            // text renderers stay untouched, so subtitles keep
            // following the audio timeline.
            audioDelayMsHolder.set(videoPlayerSettings.audioDelayMs)
            val defaultRenderersFactory = DefaultRenderersFactory(context)
                .setEnableDecoderFallback(true)
                .apply {
                    if (videoPlayerSettings.preferSoftwareDecoder) {
                        setMediaCodecSelector {
                                mimeType,
                                requiresSecureDecoder,
                                requiresTunnelingDecoder ->
                            sortDecodersSoftwareFirst(
                                MediaCodecSelector.DEFAULT.getDecoderInfos(
                                    mimeType,
                                    requiresSecureDecoder,
                                    requiresTunnelingDecoder
                                )
                            ) { it.softwareOnly }
                        }
                    }
                }
            val renderersFactory = RenderersFactory {
                    eventHandler,
                    videoRendererEventListener,
                    audioRendererEventListener,
                    textRendererOutput,
                    metadataRendererOutput ->
                defaultRenderersFactory.createRenderers(
                    eventHandler,
                    videoRendererEventListener,
                    audioRendererEventListener,
                    textRendererOutput,
                    metadataRendererOutput
                ).map { renderer ->
                    if (renderer.trackType == C.TRACK_TYPE_VIDEO) {
                        object : ForwardingRenderer(renderer) {
                            override fun render(
                                positionUs: Long,
                                elapsedRealtimeUs: Long
                            ) {
                                super.render(
                                    positionUs +
                                        audioDelayMsHolder.get() * 1000L,
                                    elapsedRealtimeUs
                                )
                            }
                        }
                    } else {
                        renderer
                    }
                }.toTypedArray()
            }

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
                .setBandwidthMeter(bandwidthMeter)
                .setRenderersFactory(renderersFactory)
                .setMediaSourceFactory(mediaSourceFactory)
                // Round 24 — the saved buffer preset really tunes buffering:
                // DefaultLoadControl built from the preset's durations, so a
                // weak-connection preset buffers much further ahead and a
                // data-saving one stops downloading ahead early. The player
                // is (re)created with the preset saved at that moment, so a
                // change applies from the next video played.
                .setLoadControl(videoPlayerSettings.bufferPreset.createLoadControl())
                .build()
                .also { player ->
                    // Repeat-one from the saved setting, set
                    // before prepare so the first playback
                    // already respects it; never on Live TV.
                    // The LaunchedEffect below keeps it live.
                    player.repeatMode = repeatModeFor(
                        videoPlayerSettings.repeatOneEnabled && !isLiveTv
                    )
                }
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


    // ---- Round 112: panel state (sleep timer, episodes, info) ----
    // Subtitle delay for an embedded track: cues are held back by
    // the delay. An uploaded subtitle is re-timed in its file
    // instead (both signs), so it must not be held again here.
    var displayCues by remember(exoPlayer) { mutableStateOf<List<Cue>>(emptyList()) }
    // Round 119: internal-track delay must not DROP lines. The
    // old LaunchedEffect(currentCues) was cancelled by the next
    // cue change, so any line shorter than the delay (or
    // followed quickly by another) never appeared at all. Each
    // cue group is now scheduled independently in the screen
    // scope: it shows after the delay and stays until the next
    // scheduled group (including the empty clear) lands, in
    // order. A sequence guard drops only a group that a newer
    // group has already overtaken (delay changed mid-flight).
    var cueScheduleSequence by remember(exoPlayer) {
        mutableLongStateOf(0L)
    }
    var cueAppliedSequence by remember(exoPlayer) {
        mutableLongStateOf(0L)
    }
    val latestSubtitleDelayMs by rememberUpdatedState(
        subtitleSettings.delayMs
    )
    val latestUploadedSubtitleConfig by rememberUpdatedState(
        uploadedSubtitleConfig
    )
    LaunchedEffect(currentCues) {
        val cues = currentCues
        val holdMs = if (latestUploadedSubtitleConfig != null) 0
            else latestSubtitleDelayMs.coerceAtLeast(0)
        val sequence = ++cueScheduleSequence
        if (holdMs <= 0) {
            cueAppliedSequence = sequence
            displayCues = cues
        } else {
            scope.launch {
                delay(holdMs.toLong())
                if (sequence > cueAppliedSequence) {
                    cueAppliedSequence = sequence
                    displayCues = cues
                }
            }
        }
    }

    // Round 119: a sleep timer set on the previous episode
    // keeps running here (same absolute deadline; the
    // end-of-episode option now ends THIS episode).
    var sleepOption by remember {
        mutableStateOf(carryover.sanitized().sleepOption)
    }
    var sleepDeadlineMs by remember {
        mutableStateOf(carryover.sanitized().sleepDeadlineMs)
    }
    var sleepRemainingMinutes by remember {
        mutableStateOf(
            sleepMinutesRemaining(
                carryover.sanitized().sleepDeadlineMs,
                System.currentTimeMillis()
            )
        )
    }
    fun currentCarryover(): PlayerSessionCarryover =
        PlayerSessionCarryover(
            sleepOption = sleepOption,
            sleepDeadlineMs = sleepDeadlineMs,
            playbackSpeed = if (isHoldingForSpeed) {
                speedBeforeHold
            } else {
                playbackSpeed
            },
            resizeMode = resizeMode
        ).sanitized()
    val latestSleepOption by rememberUpdatedState(sleepOption)
    fun updateSleepOption(option: SleepTimerOption) {
        markInteraction()
        sleepOption = option
        sleepDeadlineMs = option.deadlineFrom(System.currentTimeMillis())
        sleepRemainingMinutes = sleepMinutesRemaining(
            sleepDeadlineMs, System.currentTimeMillis())
    }
    LaunchedEffect(sleepDeadlineMs) {
        val deadline = sleepDeadlineMs ?: return@LaunchedEffect
        while (true) {
            val now = System.currentTimeMillis()
            sleepRemainingMinutes = sleepMinutesRemaining(deadline, now)
            if (now >= deadline) {
                sleepOption = SleepTimerOption.OFF
                sleepDeadlineMs = null
                sleepRemainingMinutes = 0
                isPlaying = false
                showControls = true
                Toast.makeText(
                    context, context.getString(R.string.player_sleep_done),
                    Toast.LENGTH_SHORT
                ).show()
                break
            }
            delay(1_000L)
        }
    }

    var episodeEntries by remember {
        mutableStateOf<List<EpisodeListEntry>>(emptyList())
    }
    var episodesLoading by remember { mutableStateOf(false) }
    // The episode list loads with the player (series only) so the
    // bottom-bar prev/next buttons and the panel list share one
    // real state; a failed fetch leaves the honest empty state
    // and opening the panel retries.
    LaunchedEffect(showTrackSelectionDialog, showEpisodesSheet, seriesId) {
        if (seriesId == null ||
            episodeEntries.isNotEmpty() || episodesLoading) {
            return@LaunchedEffect
        }
        episodesLoading = true
        try {
            val seasons = withContext(Dispatchers.IO) {
                SeasonsRepository(context).getSeasons(seriesId)
            }
            episodeEntries = episodeListEntries(
                seasons, seasonId, episodeId,
                playbackEntry?.quality ?: displayQuality, sourceType
            )
        } catch (_: Exception) {
            // Offline etc.: panel shows "no episode list".
        } finally {
            episodesLoading = false
        }
    }
    fun playEpisodeEntry(entry: EpisodeListEntry) {
        val source = entry.source ?: return
        val sid = seriesId ?: return
        markInteraction()
        exoPlayer?.let { onSavePlayback(it, false) }
        VideoPlayerActivity.startWithEpisodeInfo(
            context, source.url, sid, entry.season.id, entry.episode.id,
            source.type,
            seriesTitle = playbackEntry?.title ?: effectiveDisplayTitle,
            seasonTitle = entry.season.title,
            episodeTitle = entry.episode.title,
            image = entry.episode.image.ifBlank { playbackEntry?.image },
            quality = source.quality,
            seriesFaTitle = playbackEntry?.faTitle ?: displayFaTitle,
            countries = playbackEntry?.countries ?: emptyList(),
            year = playbackEntry?.year ?: 0,
            // Round 119: sleep timer / speed / aspect survive.
            carryover = currentCarryover()
        )
        (context as? Activity)?.finish()
    }
    fun playPreviousEpisode() {
        markInteraction()
        val previous = previousPlayableEntry(episodeEntries)
        if (previous != null) {
            playEpisodeEntry(previous)
            return
        }
        // Round 119: list not loaded yet (e.g. headset previous
        // button) — resolve it the same way next/autoplay do,
        // instead of doing nothing.
        val sid = seriesId ?: return
        val season = seasonId ?: return
        val episode = episodeId ?: return
        scope.launch {
            try {
                val seasons = withContext(Dispatchers.IO) {
                    SeasonsRepository(context).getSeasons(sid)
                }
                val entries = episodeListEntries(
                    seasons, season, episode,
                    playbackEntry?.quality ?: displayQuality, sourceType
                )
                episodeEntries = entries
                previousPlayableEntry(entries)?.let {
                    playEpisodeEntry(it)
                }
            } catch (_: Exception) { /* Stay in the player. */ }
        }
    }
    fun playNextEpisode() {
        markInteraction()
        val next = nextPlayableEntry(episodeEntries)
        if (next != null) {
            playEpisodeEntry(next)
            return
        }
        // List not loaded yet (e.g. headset next button): resolve
        // the same way autoplay does.
        val sid = seriesId ?: return
        val season = seasonId ?: return
        val episode = episodeId ?: return
        scope.launch {
            try {
                val seasons = withContext(Dispatchers.IO) {
                    SeasonsRepository(context).getSeasons(sid)
                }
                val entries = episodeListEntries(
                    seasons, season, episode,
                    playbackEntry?.quality ?: displayQuality, sourceType
                )
                episodeEntries = entries
                nextPlayableEntry(entries)?.let { playEpisodeEntry(it) }
            } catch (_: Exception) { /* Stay in the player. */ }
        }
    }

    var playbackInfo by remember {
        mutableStateOf(
            PlaybackInfoSnapshot(
                sourceQuality = playbackEntry?.quality ?: displayQuality
            )
        )
    }
    // Refresh the info snapshot while the panel is open.
    LaunchedEffect(showTrackSelectionDialog, exoPlayer) {
        if (!showTrackSelectionDialog) return@LaunchedEffect
        while (true) {
            val player = exoPlayer
            if (player != null) {
                try {
                    val video = player.videoFormat
                    val audio = player.audioFormat
                    playbackInfo = PlaybackInfoSnapshot(
                        videoWidth = video?.width ?: player.videoSize.width,
                        videoHeight = video?.height ?: player.videoSize.height,
                        videoMimeType = video?.sampleMimeType,
                        videoBitrateBps = video?.bitrate ?: 0,
                        frameRate = video?.frameRate ?: 0f,
                        audioMimeType = audio?.sampleMimeType,
                        audioChannels = audio?.channelCount ?: 0,
                        audioSampleRateHz = audio?.sampleRate ?: 0,
                        bufferedPercent = player.bufferedPercentage,
                        positionMs = player.currentPosition.coerceAtLeast(0L),
                        durationMs = player.duration.coerceAtLeast(0L),
                        speed = playbackSpeed,
                        sourceQuality = playbackEntry?.quality ?: displayQuality
                    )
                } catch (_: Exception) { /* Player released mid-read. */ }
            }
            delay(500L)
        }
    }

    // Volume boost / night mode on the player's audio session.
    val audioEffects = remember { PlayerAudioEffects() }
    DisposableEffect(audioEffects) {
        onDispose { audioEffects.release() }
    }
    LaunchedEffect(
        exoPlayer, videoPlayerSettings.volumeBoostDb, videoPlayerSettings.nightMode
    ) {
        val player = exoPlayer ?: return@LaunchedEffect
        // The session id is only valid once the audio sink exists.
        var sessionId = 0
        var attempts = 0
        while (sessionId == 0 && attempts < 20) {
            sessionId = try { player.audioSessionId } catch (_: Exception) { 0 }
            if (sessionId == 0) delay(500L)
            attempts++
        }
        audioEffects.apply(
            sessionId, videoPlayerSettings.volumeBoostDb,
            videoPlayerSettings.nightMode
        )
        try {
            player.volume = if (videoPlayerSettings.nightMode &&
                PlayerAudioEffects.nightModeUsesVolumeCap()
            ) {
                PlayerAudioEffects.NIGHT_VOLUME_CAP
            } else {
                1f
            }
        } catch (_: Exception) { /* Player released. */ }
    }

    // Adaptive quality cap, live: buildUponParameters keeps
    // manual track overrides and every other parameter (the
    // Live TV text disable included); auto clears the max
    // size back to unbounded.
    LaunchedEffect(
        exoPlayer, trackSelector,
        videoPlayerSettings.adaptiveQualityCapHeight,
        adaptiveStream
    ) {
        val selector = trackSelector ?: return@LaunchedEffect
        // Round 128, item 4: no cap constraint at all on a
        // progressive VOD stream (clears back to unbounded).
        val capHeight = qualityCapMaxHeight(
            videoPlayerSettings.adaptiveQualityCapHeight
        ).takeIf { adaptiveStream }
        try {
            selector.setParameters(
                selector.buildUponParameters().setMaxVideoSize(
                    Int.MAX_VALUE, capHeight ?: Int.MAX_VALUE
                )
            )
        } catch (_: Exception) { /* Player released. */ }
    }

    // Audio delay, live: the video renderer's
    // ForwardingRenderer reads this holder on every frame.
    LaunchedEffect(videoPlayerSettings.audioDelayMs) {
        audioDelayMsHolder.set(videoPlayerSettings.audioDelayMs)
    }

    // Repeat-one, live (never on Live TV). With
    // REPEAT_MODE_ONE the player loops instead of reaching
    // STATE_ENDED, so autoplay-next and sleep-at-end are
    // naturally suppressed while it is on.
    LaunchedEffect(
        exoPlayer, videoPlayerSettings.repeatOneEnabled, isLiveTv
    ) {
        try {
            exoPlayer?.repeatMode = repeatModeFor(
                videoPlayerSettings.repeatOneEnabled && !isLiveTv
            )
        } catch (_: Exception) { /* Player released. */ }
    }

    /**
     * Round 119: pressing play on an ENDED player replays from
     * 0. playWhenReady alone never restarts ended playback, so
     * the centre button / headset play looked dead at the end
     * of a film or the last episode.
     */
    fun playFromEndedIfNeeded() {
        try {
            if (exoPlayer?.playbackState == Player.STATE_ENDED) {
                exoPlayer?.seekTo(0L)
                currentPosition = 0L
            }
        } catch (_: Exception) { /* Player may be closing. */ }
    }
    fun togglePlayPause() {
        markInteraction()
        if (!isPlaying) playFromEndedIfNeeded()
        isPlaying = !isPlaying
    }

    // Round 124: prev/next channel, wrapping around the
    // visible list. A fresh channel starts playing at the
    // live edge with a clean error/buffering state.
    fun switchLiveChannel(delta: Int) {
        if (!isLiveTv || liveChannels.size < 2) return
        markInteraction()
        liveIndex = Math.floorMod(liveIndex + delta, liveChannels.size)
        playerError = null
        isRetrying = false
        isBuffering = true
        actuallyPlaying = false
        currentPosition = 0L
        duration = 0L
        isPlaying = true
        showControls = true
    }

    // MediaSession: headset/Bluetooth buttons + system media UI.
    val mediaSession = remember(context, exoPlayer, liveIndex) {
        PlayerMediaSession(
            context = context,
            onPlay = { playFromEndedIfNeeded(); isPlaying = true },
            onPause = { isPlaying = false },
            onSeekTo = { pos ->
                if (!isLiveTv) {
                    try { exoPlayer?.seekTo(pos.coerceAtLeast(0L)) } catch (_: Exception) { }
                }
            },
            onNext = { if (isLiveTv) switchLiveChannel(1) else playNextEpisode() },
            onPrevious = { if (isLiveTv) switchLiveChannel(-1) else playPreviousEpisode() },
            onStop = { isPlaying = false }
        )
    }
    DisposableEffect(mediaSession) {
        onDispose { mediaSession.release() }
    }
    LaunchedEffect(
        mediaSession, isPlaying, playbackSpeed, currentPosition, duration,
        episodeEntries
    ) {
        mediaSession.setTitle(
            effectiveDisplayTitle ?: playbackEntry?.title,
            listOfNotNull(displaySeasonTitle, displayEpisodeTitle)
                .joinToString(" · ").ifBlank { null },
            duration
        )
        mediaSession.updateState(
            playing = isPlaying,
            positionMs = currentPosition,
            speed = playbackSpeed,
            hasNext = if (isLiveTv) liveChannels.size > 1 else
                seriesId != null &&
                (episodeEntries.isEmpty() || nextPlayableEntry(episodeEntries) != null),
            // Round 119: previous is its own gate — enabled on
            // the last episode (and while the list loads).
            hasPrevious = if (isLiveTv) liveChannels.size > 1 else
                seriesId != null &&
                (episodeEntries.isEmpty() ||
                    previousPlayableEntry(episodeEntries) != null)
        )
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
            isPanelOrDialogOpen = showTrackSelectionDialog || showSpeedDropdown ||
                showEpisodesSheet,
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
                                showSpeedDropdown || showEpisodesSheet,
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

            // Round 124 (Claude): Live TV resume always jumps
            // to the live edge, however short the pause and
            // whichever control paused (centre button, headset
            // / MediaSession, PiP action, TV remote, sleep
            // timer, audio focus) — they all funnel through
            // playWhenReady, so this one hook covers them all
            // and supersedes round 123's short-pause resume
            // from the paused point.
            private var livePaused = false

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (isLiveTv) {
                    if (!playWhenReady) {
                        livePaused = true
                    } else if (livePaused) {
                        livePaused = false
                        try {
                            exoPlayer?.let { player ->
                                if (player.isCurrentMediaItemLive) {
                                    player.seekToDefaultPosition()
                                } else if (player.playbackState !=
                                    Player.STATE_IDLE
                                ) {
                                    // Unmarked live stream (raw
                                    // TS etc.): reconnect to drop
                                    // the old buffer. An idle /
                                    // errored player is left to
                                    // the retry path, which also
                                    // rejoins the live edge.
                                    player.stop()
                                    player.seekToDefaultPosition()
                                    player.prepare()
                                }
                            }
                        } catch (_: Exception) {
                            // A failed jump must not break resume;
                            // behind-live-window recovery retries.
                        }
                    }
                }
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
                                        // Round 128, item 4: the
                                        // initial setMediaItem now
                                        // starts AT the resume point,
                                        // so this is normally already
                                        // there — no second seek and
                                        // no rebuffer. Only seek when
                                        // the player really is
                                        // elsewhere (e.g. the start
                                        // position was clamped).
                                        if (kotlin.math.abs(
                                                player.currentPosition - target
                                            ) > 2_000L
                                        ) {
                                            player.seekTo(target)
                                        }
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
                        // Round 112: sleep timer "end of episode"
                        // stops here instead of autoplaying on.
                        val sleepAtEnd = !isLiveTv &&
                            latestSleepOption.isEndOfEpisode
                        if (sleepAtEnd) {
                            sleepOption = SleepTimerOption.OFF
                            Toast.makeText(
                                context,
                                context.getString(R.string.player_sleep_done),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        // Round 102: autoplay next episode.
                        if (!isLiveTv && !sleepAtEnd && latestVideoPlayerSettings.autoplayNextEpisode &&
                            seriesId != null && seasonId != null &&
                            episodeId != null && !autoplayNextStarted) {
                            autoplayNextStarted = true
                            scope.launch {
                                try {
                                    val seasons = SeasonsRepository(context)
                                        .getSeasons(seriesId)
                                    val next = AutoplayNextEpisode.find(
                                        seasons, seasonId, episodeId,
                                        playbackEntry?.quality, sourceType)
                                    if (next != null) {
                                        VideoPlayerActivity.startWithEpisodeInfo(
                                            context, next.source.url,
                                            seriesId, next.season.id,
                                            next.episode.id,
                                            next.source.type,
                                            seriesTitle = playbackEntry?.title,
                                            seasonTitle = next.season.title,
                                            episodeTitle = next.episode.title,
                                            image = next.episode.image.ifBlank {
                                                playbackEntry?.image },
                                            quality = next.source.quality,
                                            seriesFaTitle = playbackEntry?.faTitle,
                                            countries = playbackEntry?.countries
                                                ?: emptyList(),
                                            year = playbackEntry?.year ?: 0,
                                            // Round 119: sleep
                                            // timer / speed /
                                            // aspect survive
                                            // autoplay too.
                                            carryover =
                                                currentCarryover())
                                        (context as? Activity)?.finish()
                                    }
                                } catch (_: Exception) { /* Next-episode launch failed; stay in the player. */ }
                            }
                        }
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
                // Round 128, item 4: start AT the resume point
                // instead of buffering the beginning of a long
                // movie/episode first and only seeking to the
                // resume point on STATE_READY (two downloads,
                // two buffering phases). Live TV always joins
                // at the live edge; the READY handler above
                // still toasts and corrects if clamped.
                val startAtMs = if (isLiveTv) {
                    C.TIME_UNSET
                } else {
                    pendingResumeMs?.takeIf { it > 0L }
                        ?: C.TIME_UNSET
                }
                player.setMediaItem(item, startAtMs)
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
    LaunchedEffect(playerError, exoPlayer, mediaItem, playerForeground) {
        // Round 110: never auto-retry (and thereby restart audio)
        // while the window is stopped behind another app / a
        // dismissed PiP. Returning to the player re-runs this
        // effect and the retry proceeds then.
        if (!playerForeground) return@LaunchedEffect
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

    // Round 110: earn the auto-retry budget back after sustained
    // actual playing (see PlaybackSupport.shouldResetAutoRetry).
    // Keyed on actuallyPlaying, so a pause/stall/error cancels
    // the countdown — only continuous playing counts.
    LaunchedEffect(actuallyPlaying, autoRetryCount) {
        if (actuallyPlaying && autoRetryCount > 0) {
            delay(PlaybackSupport.AUTO_RETRY_RESET_PLAYING_MS)
            if (PlaybackSupport.shouldResetAutoRetry(
                    autoRetryCount,
                    PlaybackSupport.AUTO_RETRY_RESET_PLAYING_MS
                )
            ) {
                autoRetryCount = 0
            }
        }
    }

    // The TV remote must focus a real button when automatic retries are exhausted.
    LaunchedEffect(playerError, isRetrying) {
        val showError = playerError != null && !isRetrying
        externalShowPlaybackError?.value = showError
        if (showError && exoPlayer != null) {
            withFrameNanos { }
            try { retryFocusRequester.requestFocus() } catch (_: IllegalStateException) { /* Focus target not attached yet; ignore. */ }
        }
    }

    // A server that accepts a connection but never supplies playable media must not
    // leave "Retrying" on screen indefinitely either.
    LaunchedEffect(playerError, isRetrying, exoPlayer, playerForeground) {
        val player = exoPlayer ?: return@LaunchedEffect
        if (playerError != null && isRetrying && playerForeground) {
            // Round 128, item 4: progress-aware — a retry of a
            // long title that is still downloading (buffered
            // position advancing) is not dead and must not be
            // stopped at a flat 45 s, discarding its buffer.
            var lastProgressAtMs = SystemClock.elapsedRealtime()
            var lastBufferedMs = try {
                player.bufferedPosition
            } catch (_: Exception) { 0L }
            var lastPositionMs = try {
                player.currentPosition
            } catch (_: Exception) { 0L }
            while (isRetrying &&
                player.playbackState != Player.STATE_READY
            ) {
                delay(1_000L)
                val bufferedMs = try {
                    player.bufferedPosition
                } catch (_: Exception) { lastBufferedMs }
                val positionMs = try {
                    player.currentPosition
                } catch (_: Exception) { lastPositionMs }
                if (bufferingProgressed(
                        lastBufferedMs, lastPositionMs,
                        bufferedMs, positionMs
                    )
                ) {
                    lastBufferedMs = bufferedMs
                    lastPositionMs = positionMs
                    lastProgressAtMs = SystemClock.elapsedRealtime()
                } else if (bufferingWatchdogExpired(
                        lastProgressAtMs,
                        SystemClock.elapsedRealtime(),
                        RETRY_WATCHDOG_TIMEOUT_MS
                    ) && isRetrying &&
                    player.playbackState != Player.STATE_READY
                ) {
                    autoRetryCount = PlaybackSupport.MAX_AUTO_RETRIES
                    isRetrying = false
                    showControls = true
                    player.stop()
                    break
                }
            }
        }
    }

    // Round 123: a stream that connects but never delivers
    // playable media (dead Live TV channel) sat in
    // STATE_BUFFERING forever — no error ever fired, so the
    // spinner never gave way to retry. Continuous buffering
    // with play intent for 30s becomes a timeout error,
    // which the bounded auto-retry above then handles; when
    // retries are exhausted the error panel shows instead.
    LaunchedEffect(
        isBuffering, playerError, isPlaying, playerForeground,
        exoPlayer
    ) {
        if (!isBuffering || playerError != null || !isPlaying ||
            !playerForeground
        ) {
            return@LaunchedEffect
        }
        // Round 128, item 4: progress-aware (see
        // PlayerPanelLogic). The flat 30 s kill also hit long
        // movies/episodes whose buffer was still advancing on
        // a slow connection; the retry then discarded that
        // buffer and downloaded again. Only a stream with NO
        // buffered/position progress for the whole window —
        // the dead Live TV channel round 123 targeted — is
        // declared timed out.
        val player = exoPlayer
        var lastProgressAtMs = SystemClock.elapsedRealtime()
        var lastBufferedMs = try {
            player?.bufferedPosition ?: 0L
        } catch (_: Exception) { 0L }
        var lastPositionMs = try {
            player?.currentPosition ?: 0L
        } catch (_: Exception) { 0L }
        while (isBuffering && playerError == null && isPlaying &&
            playerForeground
        ) {
            delay(1_000L)
            val bufferedMs = try {
                player?.bufferedPosition ?: lastBufferedMs
            } catch (_: Exception) { lastBufferedMs }
            val positionMs = try {
                player?.currentPosition ?: lastPositionMs
            } catch (_: Exception) { lastPositionMs }
            if (bufferingProgressed(
                    lastBufferedMs, lastPositionMs,
                    bufferedMs, positionMs
                )
            ) {
                lastBufferedMs = bufferedMs
                lastPositionMs = positionMs
                lastProgressAtMs = SystemClock.elapsedRealtime()
            } else if (bufferingWatchdogExpired(
                    lastProgressAtMs,
                    SystemClock.elapsedRealtime(),
                    BUFFERING_WATCHDOG_TIMEOUT_MS
                )
            ) {
                break
            }
        }
        if (isBuffering && playerError == null && isPlaying &&
            bufferingWatchdogExpired(
                lastProgressAtMs,
                SystemClock.elapsedRealtime(),
                BUFFERING_WATCHDOG_TIMEOUT_MS
            )
        ) {
            isBuffering = false
            isRetrying =
                autoRetryCount < PlaybackSupport.MAX_AUTO_RETRIES
            playerError = PlaybackException(
                "Buffering timed out", null,
                PlaybackException.ERROR_CODE_TIMEOUT
            )
            showControls = true
            if (!isRetrying) {
                try { exoPlayer?.stop() } catch (_: Exception) { }
            }
        }
    }

    // Persist the actual player position periodically; never
    // persist a scrubbing preview. Downloads persist too
    // (round 103) — onto their record, via onSavePlayback.
    LaunchedEffect(exoPlayer, playbackEntry, downloadPlayback) {
        val player = exoPlayer ?: return@LaunchedEffect
        if (playbackEntry == null && !downloadPlayback) {
            return@LaunchedEffect
        }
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
        showEpisodesSheet, playerError, isRetrying) {
        awaitControlsAutoHide(
            lastInteractionNanos = { lastInteraction },
            isActive = {
                showControls && isPlaying && !isSeeking && !isHoldingForSpeed &&
                    !showTrackSelectionDialog && !showSpeedDropdown &&
                    !showEpisodesSheet &&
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
            hide = {
                showControls = false
                showSeekIcons = false
                transientSeekForward = null
            },
            nowNanos = { SystemClock.elapsedRealtimeNanos() }
        )
    }
    
    // Each gesture indicator has its own countdown; revealing or fading the
    // playback controls never cancels either brightness or volume feedback.
    LaunchedEffect(brightnessInteraction) {
        if (showBrightnessIndicator && !isInPictureInPicture) {
            delay(1_200L)
            showBrightnessIndicator = false
        }
    }
    LaunchedEffect(volumeInteraction) {
        if (showVolumeIndicator && !isInPictureInPicture) {
            delay(1_200L)
            showVolumeIndicator = false
        }
    }
    // Transient seek feedback fades on its own 1.5s countdown,
    // whether or not the controls are up; each seek tap
    // restarts it. When it ends, the standing pair returns if
    // the controls and the icons option are both on.
    LaunchedEffect(seekIconsInteraction) {
        if (showSeekIcons) {
            delay(1_500L)
            showSeekIcons = false
            transientSeekForward = null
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

    // Round 112: the uploaded subtitle is persisted per title
    // (original bytes in app-private storage), decoded with the
    // chosen encoding (Windows-1256 Persian files included) and
    // re-timed by the delay before media3 ever sees it.
    val uploadedSubtitleKey = remember(
        seriesId, seasonId, episodeId, playbackEntry?.key?.toString(), effectiveVideoUrl
    ) {
        SubtitleFileSupport.storageKey(
            seriesId, seasonId, episodeId, playbackEntry?.key?.toString(), effectiveVideoUrl
        )
    }

    /** Applies the stored subtitle (decoded + re-timed) to the player. */
    fun applyStoredSubtitle(showToast: Boolean) {
        if (isLiveTv) return
        val player = exoPlayer ?: return
        scope.launch {
            val prepared = withContext(Dispatchers.IO) {
                UploadedSubtitleStore.prepare(
                    context, uploadedSubtitleKey,
                    subtitleSettings.encoding, subtitleSettings.delayMs
                )
            }
            if (prepared == null) {
                if (showToast) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.subtitle_upload_failed),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                return@launch
            }
            val (stored, readyFile) = prepared
            try {
                val mime = if (stored.extension == "vtt") {
                    MimeTypes.TEXT_VTT
                } else {
                    MimeTypes.APPLICATION_SUBRIP
                }
                val config = MediaItem.SubtitleConfiguration.Builder(
                    Uri.fromFile(readyFile)
                )
                    .setMimeType(mime)
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
                uploadedSubtitleConfig = config
                // Round 119: the uploaded subtitle REPLACES the
                // internal selection. Re-enable the text track
                // (in case None was picked) AND clear any
                // internal text override — before, a manually
                // picked internal track kept winning and the
                // uploaded file silently never showed.
                val selector = trackSelector
                selector?.setParameters(
                    selector.buildUponParameters()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                )
                val item = mediaItem?.buildUpon()
                    ?.setSubtitleConfigurations(listOf(config))?.build()
                    ?: return@launch
                // Round 128, item 4: restoring/removing an
                // uploaded subtitle re-prepares the media;
                // while the first load is still buffering
                // currentPosition is 0, so fall back to the
                // pending resume point instead of restarting
                // a long title from the beginning.
                val resumeAt = player.currentPosition.takeIf {
                    it > 0L && player.isCurrentMediaItemSeekable
                } ?: pendingResumeMs?.takeIf { it > 0L }
                    ?: C.TIME_UNSET
                player.setMediaItem(item, resumeAt)
                player.prepare()
                player.playWhenReady = isPlaying
                uploadedSubtitleName = stored.displayName
                if (showToast) {
                    Toast.makeText(
                        context,
                        context.getString(
                            R.string.subtitle_upload_loaded, stored.displayName
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } catch (e: Exception) {
                Log.e(
                    "VideoPlayerActivity",
                    "Unable to load subtitle: ${e.javaClass.simpleName}"
                )
                if (showToast) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.subtitle_upload_failed),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    /** Loads an uploaded .srt/.vtt file, persists it for this title. */
    fun loadUploadedSubtitle(uri: Uri) {
        markInteraction()
        if (isLiveTv || exoPlayer == null) return
        val name = subtitleFileName(uri)
        val mime = subtitleMimeFor(uri, name)
        if (mime == null) {
            Toast.makeText(context, context.getString(R.string.subtitle_upload_failed),
                Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                } catch (_: Exception) {
                    null
                }
            }
            if (bytes == null || bytes.isEmpty()) {
                Toast.makeText(
                    context,
                    context.getString(R.string.subtitle_upload_failed),
                    Toast.LENGTH_SHORT
                ).show()
                return@launch
            }
            withContext(Dispatchers.IO) {
                UploadedSubtitleStore.save(
                    context, uploadedSubtitleKey,
                    name.ifBlank { "subtitle" },
                    if (mime == MimeTypes.TEXT_VTT) "vtt" else "srt",
                    bytes
                )
            }
            applyStoredSubtitle(showToast = true)
        }
    }

    fun removeUploadedSubtitle() {
        markInteraction()
        scope.launch(Dispatchers.IO) {
            UploadedSubtitleStore.remove(context, uploadedSubtitleKey)
        }
        uploadedSubtitleConfig = null
        uploadedSubtitleName = null
        val player = exoPlayer ?: return
        val item = mediaItem ?: return
        try {
            // Round 128, item 4: restoring/removing an
            // uploaded subtitle re-prepares the media;
            // while the first load is still buffering
            // currentPosition is 0, so fall back to the
            // pending resume point instead of restarting
            // a long title from the beginning.
            val resumeAt = player.currentPosition.takeIf {
                it > 0L && player.isCurrentMediaItemSeekable
            } ?: pendingResumeMs?.takeIf { it > 0L }
                ?: C.TIME_UNSET
            player.setMediaItem(item, resumeAt)
            player.prepare()
            player.playWhenReady = isPlaying
        } catch (_: Exception) { /* Player released. */ }
    }

    val subtitlePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> if (uri != null) loadUploadedSubtitle(uri) }

    // Restore this title's saved subtitle on open, and re-prepare
    // it when delay/encoding changes (from the original bytes, so
    // shifts never stack). The first run is the restore; later
    // runs only fire while an uploaded subtitle is active.
    var subtitleRestoreDone by remember { mutableStateOf(false) }
    LaunchedEffect(
        exoPlayer, subtitleSettings.delayMs, subtitleSettings.encoding
    ) {
        if (isLiveTv || exoPlayer == null) return@LaunchedEffect
        if (!subtitleRestoreDone) {
            subtitleRestoreDone = true
            val stored = withContext(Dispatchers.IO) {
                UploadedSubtitleStore.load(context, uploadedSubtitleKey)
            }
            if (stored != null) applyStoredSubtitle(showToast = false)
        } else if (uploadedSubtitleConfig != null) {
            // Debounce stepper taps: one reload, not one per tap.
            delay(450L)
            applyStoredSubtitle(showToast = false)
        }
    }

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
    // Round 119: on Android 9 and below (API <= 28) the legacy
    // MediaStore save needs WRITE_EXTERNAL_STORAGE (declared
    // maxSdkVersion 28) — request it in context on the first
    // screenshot tap and capture right after a grant; a denial
    // is the same plain failure toast. API 29+ never asks.
    fun captureScreenshotNow() {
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

    var captureAfterPermissionGrant by remember {
        mutableStateOf(false)
    }
    val screenshotPermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted && captureAfterPermissionGrant) {
                captureAfterPermissionGrant = false
                captureScreenshotNow()
            } else {
                captureAfterPermissionGrant = false
                Toast.makeText(
                    context,
                    context.getString(
                        R.string.player_screenshot_failed
                    ),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    fun captureScreenshot() {
        markInteraction()
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            captureAfterPermissionGrant = true
            screenshotPermissionLauncher.launch(
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            )
            return
        }
        captureScreenshotNow()
    }
    // Round 29 — Picture-in-Picture. The aspect ratio comes from the
    // playing video; extreme ratios fall back to 16:9 (PiP only accepts
    // roughly 0.42-2.39). Guarded: no PiP on API < 26, on devices without
    // the PiP feature (e.g. TV), or while the activity is finishing.
    fun enterPictureInPicture() {
        markInteraction()
        // Round 113: PiP lock dims + disables the PiP button; this
        // guard is the same rule at the entry point, so no path
        // (remote, stale click) can enter PiP while locked.
        if (videoPlayerSettings.pipLockEnabled) return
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
            // Round 113: no lock-on-entry any more — with the PiP
            // lock on, PiP is never entered (button dimmed/disabled
            // above); with it off, PiP behaves as before.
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

    // Round 113: one quick-seek path for the double tap and for the
    // back/forward icons it raises, so both seek by the same step
    // and keep the same no-controls-pop / rebuffer rules (round 31/32
    // comments in the double-tap handler below).
    fun quickSeekBy(forward: Boolean) {
        if (isLiveTv || isLocked) return
        val player = exoPlayer ?: return
        if (!player.isCurrentMediaItemSeekable) {
            // No seek possible: nothing to show. A double-tap
            // never opens the full controls UI (round 115).
            return
        }
        wasPlayingBeforeSeek = isPlaying
        isSeeking = true
        doubleTapSeekActive = true
        // Round 119: the one seek amount (both stored fields
        // are mirrored; seekTimeSeconds is canonical here).
        val stepMs = videoPlayerSettings.seekTimeSeconds * 1000L
        val target = if (forward) {
            val end = player.duration.takeIf { it > 0L }
            (player.currentPosition.coerceAtLeast(0L) + stepMs)
                .let { if (end != null) it.coerceAtMost(end) else it }
        } else {
            (player.currentPosition - stepMs).coerceAtLeast(0L)
        }
        try {
            player.seekTo(target)
            currentPosition = target
            if (wasPlayingBeforeSeek) player.playWhenReady = true
        } catch (_: Exception) {
            // Ignore seek errors (stream went unseekable).
        }
        // Round 120: with controls hidden ONLY the tapped
        // side's icon appears as feedback; with controls up
        // and the icons option on both stay (seekIconSides).
        // Never the progress bar,
        // buttons or full controls UI. This holds whether the
        // standing-icons option is on or off: off removes the
        // pair that rides with the controls, not the one-icon
        // double-tap feedback.
        if (videoPlayerSettings.quickSeekEnabled) {
            transientSeekForward = forward
            showSeekIcons = true
            seekIconsInteraction = maxOf(
                SystemClock.elapsedRealtimeNanos(),
                seekIconsInteraction + 1L
            )
        }
        scope.launch {
            try {
                delay(500)
                isSeeking = false
                doubleTapSeekActive = false
                try {
                    exoPlayer?.playWhenReady = wasPlayingBeforeSeek
                    isPlaying = wasPlayingBeforeSeek
                } catch (_: Exception) {
                    // Player may be closing.
                }
            } catch (_: Exception) {
                // Ignore delay errors.
            }
        }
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
                            if (!isLiveTv && exoPlayer?.isPlaying == true && !isSeeking && !isLocked &&
                                !showTrackSelectionDialog && !showSpeedDropdown &&
                                !showEpisodesSheet && !isHoldingForSpeed) {
                                speedBeforeHold = playbackSpeed
                                isHoldingForSpeed = true
                                // Round 119: never lower than the
                                // current speed (3x + hold target
                                // 2x stays 3x, drag raises to 4x).
                                holdSpeedBase = longPressHoldBase(
                                    playbackSpeed,
                                    videoPlayerSettings.longPressSpeed
                                )
                                playbackSpeed = holdSpeedBase
                            }
                        },
                        onDoubleTap = { offset ->
                            if (isLiveTv || isLocked) return@detectTapGestures
                            // Round 112: quick seek can be turned off.
                            if (!videoPlayerSettings.quickSeekEnabled) {
                                return@detectTapGestures
                            }
                            // Round 31: no markInteraction() here. A
                            // double-tap seek must not show the controls
                            // and must not reset the auto-hide timer:
                            // hidden stays hidden, visible hides on its
                            // original schedule. Round 113: the
                            // back/forward seek icons (when their
                            // setting is on) are the only feedback.
                            // Physical sides in both languages: left
                            // rewinds, right forwards.
                            quickSeekBy(forward = offset.x >= size.width / 2)
                        },
                        onTap = {
                            // Single tap keeps its behaviour:
                            // reveal/hide the controls. The one
                            // exception (round 113/115): when only
                            // the seek icons are up, one tap hides
                            // just them instead of opening the
                            // full UI over the video.
                            markInteraction()
                            if (showSeekIcons && !showControls) {
                                showSeekIcons = false
                                transientSeekForward = null
                            } else {
                                showControls = !showControls
                                if (!showControls) {
                                    showSeekIcons = false
                                    transientSeekForward = null
                                }
                            }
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
                            if (isHoldingForSpeed && !isInPictureInPicture) {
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
                                        } catch (_: Exception) { /* Volume read failed; the indicator still shows. */ }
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
                                } catch (_: Exception) { /* Brightness write failed; the gesture level still shows. */ }
                                brightnessInteraction = lastInteraction
                            } else {
                                volumeLevel = (volumeLevel - step).coerceIn(0f, 1f)
                                try {
                                    audioManager?.let { manager ->
                                        val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                        manager.setStreamVolume(AudioManager.STREAM_MUSIC,
                                            (volumeLevel * max).roundToInt(), 0)
                                    }
                                } catch (_: Exception) { /* Volume write failed; the gesture level still shows. */ }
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
                    try { backFocusRequester.requestFocus() } catch (_: IllegalStateException) { /* Focus target not attached yet; ignore. */ }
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
                        resizeMode = carryover.sanitized().resizeMode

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
                        // Round 125: channel surfing recreates
                        // exoPlayer (remember keys on the URL)
                        // and releases the old one, but the
                        // AndroidView factory runs once — without
                        // rebinding here the view stayed attached
                        // to the released player, so prev/next
                        // only paused the current channel and
                        // never showed the new one.
                        if (playerView.player !== exoPlayer) {
                            playerView.player = exoPlayer
                        }
                        playerViewHolder.view = playerView
                        // Round 31: keep the chosen resize mode applied
                        // across recompositions (the factory only runs once).
                        playerView.resizeMode = resizeMode
                        // Round 128, item 4: only when it changed.
                        if (playerViewHolder.appliedSubtitleSettings !=
                                subtitleSettings ||
                            playerViewHolder.appliedTypeface !==
                                customTypeface
                        ) {
                            playerViewHolder.appliedSubtitleSettings =
                                subtitleSettings
                            playerViewHolder.appliedTypeface =
                                customTypeface
                            playerView.applySubtitleSettings(
                                subtitleSettings, customTypeface
                            )
                        }
                    }
                } catch (e: Exception) {
                    // Ignore update errors
                }
            }
        )
        
        // Round 76, item 11: subtitles above the video, below every
        // control/indicator, rendered at the exact outline thickness.
        SubtitleOverlay(
            cues = if (isLiveTv) emptyList() else displayCues,
            settings = subtitleSettings,
            fontFamily = subtitleFontFamily,
            // Round 112 census: 8% bottom padding put subtitles
            // behind the footer whenever controls were visible.
            extraBottomPadding = if (!isLiveTv && controlsInteractive &&
                videoPlayerSettings.subtitleRiseWithControls) {
                // Round 116: portrait prev/next sit above the
                // progress bar (one extra 48dp row), so portrait
                // subtitles rise by that much more.
                if (isPortrait) 164.dp else 110.dp
            } else {
                0.dp
            }
        )

        // Round 115: original brightness/volume gesture UI
        // restored exactly as it was before the round-112
        // top-centre redesign (Jason: that redesign was not
        // asked for) — separate 120dp glass side cards at the
        // start/end edges, icon over percent over level bar.
        // Gesture behaviour and 1.2s hide timing unchanged.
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
                    formatPercentText(
                        (brightnessLevel * 100).roundToInt(), appLanguage
                    ),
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
                    formatPercentText(
                        (volumeLevel * 100).roundToInt(), appLanguage
                    ),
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
                Modifier.align(Alignment.TopCenter).padding(top = if (isPortrait) 124.dp else 76.dp)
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
        Box(
            modifier = Modifier.fillMaxSize()
                // Round 112: persisted controls opacity.
                .alpha(videoPlayerSettings.controlsOpacity)
        ) {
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
                    // match that group (176dp with panic on, 112dp with
                    // it off: buttons + spacing + the round-112 extra
                    // separation + 8dp air), while the Start side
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
                    // Round 103: a download has no playbackEntry;
                    // its header title is the display title.
                    (playbackEntry?.title ?: effectiveDisplayTitle)
                        ?.takeIf { it.isNotBlank() }?.let { rawTitle ->
                        val entryFaTitle =
                            playbackEntry?.faTitle ?: displayFaTitle
                        val entrySeasonTitle = playbackEntry?.seasonTitle
                            ?: displaySeasonTitle
                        val entryEpisodeTitle =
                            playbackEntry?.episodeTitle
                                ?: displayEpisodeTitle
                        val entryQuality =
                            playbackEntry?.quality ?: displayQuality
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
                            TitleLanguage.usePersianTitles(), rawTitle, entryFaTitle
                        ).takeIfMeaningful()
                            ?: entryFaTitle.takeIfMeaningful()?.localizeTitleDigits(appLanguage)
                            ?: rawTitle.takeIfMeaningful()
                            ?: ""
                        val detail = buildList {
                            entrySeasonTitle.takeIfMeaningful()?.let { add(it) }
                            entryEpisodeTitle.takeIfMeaningful()?.let { add(it) }
                            entryQuality.takeIfMeaningful()?.let { add(formatQuality(it, appLanguage)) }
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
                                // Round 112 census: beside the buttons
                                // only ~80dp was left for the title at
                                // 360dp (and the 176dp clearance exactly
                                // touched the button group). Portrait
                                // title now sits below the button row,
                                // full width, in both RTL and LTR.
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .fillMaxWidth()
                                        .padding(top = 56.dp, start = 4.dp, end = 4.dp)
                                ) {
                                    Row(
                                        verticalAlignment =
                                            Alignment.CenterVertically,
                                        horizontalArrangement =
                                            Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (isLiveTv) LiveBadge()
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
                                        modifier = Modifier.weight(1f)
                                    )
                                    }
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
                                            // Round 115: +56dp when
                                            // the episodes button
                                            // joins the top group.
                                            end = (if (panicEnabled) {
                                                184.dp
                                            } else {
                                                112.dp
                                            }) + if (seriesId != null) {
                                                56.dp
                                            } else {
                                                0.dp
                                            }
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
                                      Row(
                                        verticalAlignment =
                                            Alignment.CenterVertically,
                                        horizontalArrangement =
                                            Arrangement.spacedBy(8.dp)
                                      ) {
                                        if (isLiveTv) LiveBadge()
                                        Text(
                                            text = titleText,
                                            color = Color.White,
                                            style = titleStyle.copy(fontSize = titleSize),
                                            textAlign = titleAlign,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                      }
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
                        // Panic button (round 8, item 5; round 112:
                        // separate + distinct): gradient disc, set
                        // apart from the lock/settings group by extra
                        // space, so quick-exit is recognisable at a
                        // glance and never mistaken for close/back.
                        // Saves the position and closes the app
                        // completely (removes it from recents);
                        // hidden when the Settings toggle is off.
                        if (panicEnabled) {
                            // Round 119: 42dp disc / 22dp X.
                            PanicCloseButton(
                                onClick = { markInteraction(); onPanic() },
                                enabled = controlsInteractive
                            )
                            Spacer(
                                modifier = Modifier.width(
                                    PanicButton.EXTRA_SEPARATION_DP.dp
                                )
                            )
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
                        // Round 116: episodes sits between the
                        // lock and settings buttons in this top
                        // group (series only). Same 48dp target /
                        // 36dp disc as its neighbours; the
                        // same-season bottom-up sheet it opens
                        // is unchanged.
                        if (!isLiveTv && seriesId != null) {
                            IconButton(
                                onClick = {
                                    markInteraction()
                                    showEpisodesSheet = true
                                },
                                enabled = controlsInteractive,
                                modifier = Modifier
                                    .size(48.dp)
                                    .padding(6.dp)
                                    .tvFocusBorder(CircleShape)
                                    .background(
                                        Color.Black.copy(alpha = 0.45f),
                                        CircleShape
                                    )
                                    .border(
                                        BorderStroke(
                                            1.dp,
                                            Color.White.copy(alpha = 0.12f)
                                        ),
                                        CircleShape
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.List,
                                    contentDescription = androidx.compose.ui.res
                                        .stringResource(
                                            R.string.player_episode_list
                                        ),
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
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
            // Middle play/pause button — round 129: 84dp disc /
            // 46dp icon, slightly larger than the 76dp seek
            // discs so the centre control is the most prominent
            // (it was 72/40 and read smaller than seek). Place
            // and function unchanged. Safe at the narrowest
            // portrait width: seek-disc centres sit at 22%/78%,
            // so at 320dp the seek disc's inner edge is ~52dp
            // from centre and the 84dp play disc reaches 42dp —
            // a ~10dp gap remains; landscape has far more room.
            AnimatedVisibility(
                // Round 112: the error panel owns the centre; the
                // play disc must not sit under it.
                visible = controlsInteractive && playerError == null,
                enter = fadeIn(animationSpec = tween(durationMillis = 220)) +
                    scaleIn(animationSpec = tween(durationMillis = 220), initialScale = 0.85f),
                exit = fadeOut(animationSpec = tween(durationMillis = 200)) +
                    scaleOut(animationSpec = tween(durationMillis = 200), targetScale = 0.85f),
                modifier = Modifier.align(Alignment.Center)
            ) {
              // Round 124: Live TV prev/next channel flank the
              // centre play disc (physical left/right in both
              // languages, like the seek row). Round 129: the
              // flank discs grow 56->60dp (icon 30->32dp) with
              // the centre disc, keeping the same hierarchy and
              // 28dp spacing — 260dp total, fits 320dp portrait.
              CompositionLocalProvider(
                  LocalLayoutDirection provides LayoutDirection.Ltr
              ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(28.dp)
                ) {
                  if (isLiveTv && liveChannels.size > 1) {
                    IconButton(
                        onClick = { switchLiveChannel(-1) },
                        enabled = controlsInteractive,
                        modifier = Modifier
                            .size(60.dp)
                            .tvFocusBorder(CircleShape)
                            .background(
                                Color.Black.copy(alpha = 0.45f),
                                CircleShape
                            )
                            .border(
                                BorderStroke(
                                    1.dp,
                                    Color.White.copy(alpha = 0.12f)
                                ),
                                CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipPrevious,
                            contentDescription = androidx.compose.ui.res
                                .stringResource(
                                    R.string.player_previous_channel
                                ),
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                  }
                IconButton(
                    onClick = { togglePlayPause() },
                    enabled = controlsInteractive,
                    modifier = Modifier
                        .focusRequester(playFocusRequester)
                        .size(84.dp)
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
                        modifier = Modifier.size(46.dp)
                    )
                }
                  if (isLiveTv && liveChannels.size > 1) {
                    IconButton(
                        onClick = { switchLiveChannel(1) },
                        enabled = controlsInteractive,
                        modifier = Modifier
                            .size(60.dp)
                            .tvFocusBorder(CircleShape)
                            .background(
                                Color.Black.copy(alpha = 0.45f),
                                CircleShape
                            )
                            .border(
                                BorderStroke(
                                    1.dp,
                                    Color.White.copy(alpha = 0.12f)
                                ),
                                CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = androidx.compose.ui.res
                                .stringResource(
                                    R.string.player_next_channel
                                ),
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                  }
                }
              }
                }
                
            // Footer — slides up from the bottom edge and fades.
            AnimatedVisibility(
                // Round 112: footer hides under the error panel
                // (they touched in landscape); top bar stays.
                visible = controlsInteractive && playerError == null,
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
                val narrowPortrait = isPortrait &&
                    LocalConfiguration.current.screenWidthDp < 360
                // Round 115: prev/next are back in this bottom
                // control row in both orientations. Landscape and
                // movies keep the 48dp targets untouched; a series
                // in portrait must fit pill + prev + next + 4
                // action buttons in one row, so only there the
                // targets compact (40dp, 36dp under 360dp wide;
                // discs 30/26dp) instead of overlapping or
                // pushing a button off-screen. Fit at 360dp:
                // pill ~76 + 6x40 + gaps ~22 = ~338 of 344dp;
                // at 320dp: pill ~72 + 6x36 + gaps ~12 = ~300
                // of 304dp. Same in fa and en (speed text is the
                // only label and its width is digit-count fixed).
                // Round 116: portrait prev/next moved above
                // the progress bar, so the bottom row (pill + 4 action
                // buttons) keeps full 48dp targets and real
                // gaps in portrait too — nothing sticks
                // together. Landscape sizes unchanged.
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
                // Round 112 census: at 320dp portrait the pill +
                // 4 buttons overflowed the row; narrow screens get
                // tighter pill padding/gaps.
                // Round 115: narrow landscape carries prev/next in
                // this row too, so gaps/pill padding tighten there
                // (targets stay 48dp) instead of overflowing.
                val narrowLandscape = !isPortrait &&
                    LocalConfiguration.current.screenWidthDp < 700
                val footerButtonGap = when {
                    narrowPortrait -> 4.dp
                    narrowLandscape -> 2.dp
                    isPortrait -> 8.dp
                    else -> footerGap
                }
                val speedPillHPad = when {
                    narrowPortrait -> 10.dp
                    narrowLandscape -> 8.dp
                    isPortrait -> 20.dp
                    else -> 12.dp
                }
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
                            // Round 113: PiP lock dims AND disables
                            // this icon (same honest disabled look
                            // as prev/next at a series end).
                            val pipEnabled = pipButtonEnabled(
                                videoPlayerSettings.pipLockEnabled,
                                controlsInteractive
                            )
                            IconButton(
                                onClick = { enterPictureInPicture() },
                                enabled = pipEnabled,
                                modifier = Modifier
                                    .size(footerButtonSize)
                                    .padding(footerButtonPadding)
                                    .tvFocusBorder(CircleShape)
                                    .background(
                                        Color.Black.copy(
                                            alpha = if (pipEnabled) 0.45f else 0.20f
                                        ),
                                        CircleShape
                                    )
                                    .border(
                                        BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                        CircleShape
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureInPicture,
                                    contentDescription = androidx.compose.ui.res.stringResource(R.string.player_picture_in_picture),
                                    tint = Color.White.copy(
                                        alpha = if (pipEnabled) 1f else 0.4f
                                    ),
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
                // Round 116: landscape prev/next live in this
                // bottom control row (after the speed pill);
                // portrait prev/next sit left/right above the
                // progress bar. Ends of the series disable
                // honestly (dimmed).
                val hasPreviousEpisode =
                    previousPlayableEntry(episodeEntries) != null
                val hasNextEpisode =
                    nextPlayableEntry(episodeEntries) != null
                val episodeNavButton: @Composable (
                    Boolean, Boolean, Int, () -> Unit
                ) -> Unit = { forward, enabled, labelRes, onClick ->
                    IconButton(
                        onClick = onClick,
                        enabled = controlsInteractive && enabled,
                        modifier = Modifier
                            .size(footerButtonSize)
                            .padding(footerButtonPadding)
                            .tvFocusBorder(CircleShape)
                            .background(
                                Color.Black.copy(
                                    alpha = if (enabled) 0.45f else 0.20f
                                ),
                                CircleShape
                            )
                            .border(
                                BorderStroke(
                                    1.dp, Color.White.copy(alpha = 0.12f)
                                ),
                                CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = if (forward) {
                                Icons.Default.SkipNext
                            } else {
                                Icons.Default.SkipPrevious
                            },
                            contentDescription = androidx.compose.ui.res
                                .stringResource(labelRes),
                            tint = Color.White.copy(
                                alpha = if (enabled) 1f else 0.4f
                            ),
                            modifier = Modifier.size(22.dp)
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
                                // Round 114: the bottom bar read too
                                // faint even at 100% controls opacity.
                                0f to Color.Black.copy(alpha = 0.35f),
                                0.4f to Color.Black.copy(alpha = 0.65f),
                                1f to Color.Black.copy(alpha = 0.88f)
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
                    // Round 116: portrait prev/next sit above
                    // this bar (row just above); landscape
                    // prev/next are in the control row below.
                    // Round 116: portrait only — prev/next
                    // episode sit left/right directly above the
                    // progress bar (prev physically left, next
                    // right, fa and en alike), not in the bottom
                    // button row and not at the top of the
                    // screen. Landscape unchanged: prev/next in
                    // the bottom control row. Ends disable
                    // honestly (dimmed).
                    if (!isLiveTv && isPortrait && seriesId != null) {
                        CompositionLocalProvider(
                            LocalLayoutDirection provides LayoutDirection.Ltr
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement =
                                    Arrangement.SpaceBetween,
                                verticalAlignment =
                                    Alignment.CenterVertically
                            ) {
                                episodeNavButton(
                                    false, hasPreviousEpisode,
                                    R.string.player_previous_episode
                                ) { playPreviousEpisode() }
                                episodeNavButton(
                                    true, hasNextEpisode,
                                    R.string.player_next_episode
                                ) { playNextEpisode() }
                            }
                        }
                    }
                    // Round 122: no seek bar / times on Live TV.
                    if (!isLiveTv) {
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
                        if (!isLiveTv && !isPortrait) {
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

                        // Round 122: no speed pill on Live TV.
                        if (!isLiveTv) {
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
                        }

                        // Round 116: prev/next in this bottom
                        // control row, right after the speed pill,
                        // in LANDSCAPE only (series only); portrait
                        // prev/next sit above the progress bar.
                        // The pair is pinned LTR so prev is
                        // physically left of next in fa and en,
                        // matching the seek bar's direction; the
                        // cluster itself follows the row (beside
                        // the pill in both languages).
                        if (!isLiveTv && seriesId != null && !isPortrait) {
                            Spacer(
                                modifier = Modifier.width(footerButtonGap)
                            )
                            CompositionLocalProvider(
                                LocalLayoutDirection provides
                                    LayoutDirection.Ltr
                            ) {
                                Row(
                                    horizontalArrangement =
                                        Arrangement.spacedBy(
                                            footerButtonGap
                                        ),
                                    verticalAlignment =
                                        Alignment.CenterVertically
                                ) {
                                    episodeNavButton(
                                        false, hasPreviousEpisode,
                                        R.string.player_previous_episode
                                    ) { playPreviousEpisode() }
                                    episodeNavButton(
                                        true, hasNextEpisode,
                                        R.string.player_next_episode
                                    ) { playNextEpisode() }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        actionButtonsRow()

                        if (!isLiveTv && !isPortrait) {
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

        // Round 128, item 3 (Claude screenshot claim VERIFIED
        // in code): the seek discs used to be composed BEFORE
        // the controls Box, so the controls' full-screen dim
        // (Black 0.4) was drawn OVER them — icon, "10s" text
        // and ring all darkened — while the pause disc sits
        // inside the controls Box, above the dim, at full
        // white. Tint/alpha/disabled were already identical
        // (Color.White, controlsOpacity, always enabled).
        // The discs now compose AFTER the controls Box, so
        // they render at the same full white as pause; size,
        // position and function are unchanged, and the
        // panel/speed/episodes/error gates below still hide
        // them (those surfaces compose after this block).
        // Round 120: with the icons option on and controls
        // up, both seek icons stay together — tapping one
        // never hides the other. Controls hidden, a
        // double-tap shows ONLY the tapped side for 1.5s.
        // With the option off there is no standing
        // pair, but a double-tap still shows that one icon.
        // One tap hides transient feedback shown alone (onTap);
        // tapping an icon seeks again by the same step.
        // Physical left = back, right = forward in fa and en
        // alike (pinned LTR, like the seek bar). Disc centres
        // sit at 22% / 78% of the width — the reference app's
        // distance from the centre play button — instead of
        // hugging the screen edges; at 320dp portrait the
        // centre offset is ~90dp, clearing the 84dp centre
        // disc (round 129) by ~10dp at 320dp wide.
        val seekSides = if (isLiveTv || isLocked || isInPictureInPicture) {
            emptySet()
        } else {
            seekIconSides(
                transientForward = if (showSeekIcons) {
                    transientSeekForward
                } else {
                    null
                },
                controlsShown = controlsInteractive,
                quickSeekEnabled =
                    videoPlayerSettings.quickSeekEnabled,
                showIconsEnabled =
                    videoPlayerSettings.quickSeekShowIcons
            )
        }
        if (seekSides.isNotEmpty() &&
            !showTrackSelectionDialog &&
            !showSpeedDropdown && !showEpisodesSheet &&
            playerError == null
        ) {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Ltr
            ) {
                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize()
                ) {
                    listOf(false, true)
                        .filter { it in seekSides }
                        .forEach { forward ->
                        // Round 115: no coloured ring/highlight
                        // border on click — both discs are
                        // identical (neutral white edge, same
                        // fill) and the press indication is off,
                        // so tapping one never paints a primary-
                        // coloured ring around it. TV/keyboard
                        // focus still draws its gold border.
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .absoluteOffset(
                                    x = maxWidth *
                                        (if (forward) 0.78f else 0.22f) -
                                        38.dp,
                                    y = (maxHeight - 76.dp) / 2
                                )
                                .size(76.dp)
                                // Round 119: the seek discs dim
                                // WITH the controls-opacity
                                // setting (they live outside the
                                // controls Box, so they used to
                                // stay at full opacity while
                                // everything else dimmed), and
                                // the disc/border themselves are
                                // brighter so the icons read
                                // over bright video.
                                .alpha(
                                    videoPlayerSettings.controlsOpacity
                                )
                                .tvFocusBorder(CircleShape)
                                .background(
                                    Color.Black.copy(alpha = 0.62f),
                                    CircleShape
                                )
                                .border(
                                    BorderStroke(
                                        1.5.dp,
                                        Color.White.copy(alpha = 0.42f)
                                    ),
                                    CircleShape
                                )
                                .semantics(mergeDescendants = true) {
                                    role = Role.Button
                                }
                                .clickable(
                                    interactionSource = remember {
                                        MutableInteractionSource()
                                    },
                                    indication = null
                                ) { quickSeekBy(forward) },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment =
                                    Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = if (forward) {
                                        Icons.Default.RotateRight
                                    } else {
                                        Icons.Default.RotateLeft
                                    },
                                    contentDescription =
                                        androidx.compose.ui.res.stringResource(
                                            if (forward) {
                                                R.string.player_forward_seconds
                                            } else {
                                                R.string.player_rewind_seconds
                                            },
                                            videoPlayerSettings.seekTimeSeconds
                                        ).localizeDigits(appLanguage),
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    text = "${videoPlayerSettings.seekTimeSeconds}s"
                                        .localizeDigits(appLanguage),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = playerFontFamily
                                )
                            }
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
            visible = isLocked && showControls &&
                !isInPictureInPicture,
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
                // Panic button next to the small lock icon: same
                // round-112 gradient disc as the top bar, set
                // apart by the same extra space. It stays
                // clickable while locked (unlike the main
                // controls, it is NOT gated on
                // controlsInteractive, which is false here) and
                // uses the same onPanic handler: save position,
                // close the app.
                if (panicEnabled) {
                    Spacer(
                        modifier = Modifier.width(
                            PanicButton.EXTRA_SEPARATION_DP.dp
                        )
                    )
                    // Round 119: same 42dp disc / 22dp X as
                    // the top bar (no locked-only 48dp).
                    PanicCloseButton(
                        onClick = { markInteraction(); onPanic() }
                    )
                }
            }
        }

        // Persistent, focusable error panel (also reachable with an Android TV remote).
        // Round 119: no error panel inside PiP either — the
        // error (and its retry) is waiting on return to
        // fullscreen; the small window shows only the video.
        playerError?.takeUnless {
            isRetrying || isInPictureInPicture
        }?.let { error ->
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

        // Round 113: redesigned speed dialog (reference concept,
        // NamaPlay design) — big current speed, - slider +, preset
        // chips 0.5x..3.0x, reset to 1.00x. Changes apply live.
        if (!isLiveTv && showSpeedDropdown && !isInPictureInPicture) {
            PlayerSpeedDialog(
                speed = playbackSpeed,
                appLanguage = appLanguage,
                fontFamily = playerFontFamily,
                onSpeedChanged = { markInteraction(); playbackSpeed = it },
                onInteraction = ::markInteraction,
                onDismiss = {
                    markInteraction()
                    showSpeedDropdown = false
                    restorePlayerControl(speedFocusRequester)
                }
            )
        }

        // Round 113: episodes bottom-up sheet, same season only.
        if (!isLiveTv && showEpisodesSheet && !isInPictureInPicture) {
            EpisodesBottomSheet(
                entries = sameSeasonEntries(episodeEntries, seasonId),
                loading = episodesLoading,
                seasonTitle = displaySeasonTitle
                    ?: playbackEntry?.seasonTitle
                    ?: episodeEntries.firstOrNull { it.isCurrent }
                        ?.season?.title,
                appLanguage = appLanguage,
                fontFamily = playerFontFamily,
                onEpisodeClick = { entry ->
                    markInteraction()
                    showEpisodesSheet = false
                    playEpisodeEntry(entry)
                },
                onDismiss = {
                    markInteraction()
                    showEpisodesSheet = false
                }
            )
        }

        // Player settings panel (round 112)
        if (showTrackSelectionDialog && !isInPictureInPicture) {
            // Round 112: side panel (landscape/TV) / bottom sheet
            // (portrait) with quality/audio/subtitle/playback tabs.
            PlayerPanel(
                tracks = currentTracks,
                trackSelector = trackSelector,
                subtitleSettings = subtitleSettings,
                onSubtitleSettingsChanged = { updateSubtitleSettings(it) },
                videoPlayerSettings = videoPlayerSettings,
                onVideoPlayerSettingsChanged = { updateVideoPlayerSettings(it) },
                playbackSpeed = playbackSpeed,
                speedOptions = speedOptions,
                onPlaybackSpeedChanged = { markInteraction(); playbackSpeed = it },
                onUploadSubtitleClick = { subtitlePickerLauncher.launch("*/*") },
                uploadedSubtitleName = uploadedSubtitleName,
                onRemoveUploadedSubtitle = { removeUploadedSubtitle() },
                sleepOption = sleepOption,
                sleepRemainingMinutes = sleepRemainingMinutes,
                onSleepOptionChanged = { updateSleepOption(it) },
                playbackInfo = playbackInfo,
                isLiveTv = isLiveTv,
                // Round 128, item 1: autoplay only for a series
                // episode. Item 12: cap only for adaptive VOD
                // (Live TV keeps it inside the panel).
                isSeriesEpisode = seriesId != null &&
                    episodeId != null,
                isAdaptiveStream = adaptiveStream,
                onInteraction = ::markInteraction,
                onDismiss = {
                    markInteraction()
                    showTrackSelectionDialog = false
                    // Round 128: controls were hidden under the
                    // panel; closing it restores them (the
                    // auto-hide deadline restarts from here via
                    // markInteraction).
                    showControls = true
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
            try { initialFocus.requestFocus() } catch (_: IllegalStateException) { /* Focus target not attached yet; ignore. */ }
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
/**
 * Speed dialog (round 113 UI, round 115 logic): the current speed
 * large in the centre, a - slider + row and ONE horizontally
 * scrollable row of preset chips, all on the original
 * 0.25x..4.0x / 0.25x-step grid, plus a reset to 1.00x. Every
 * change applies live; Close/back just dismisses. The
 * slider/preset rows are pinned LTR (numbers grow rightward) in
 * fa and en alike, like the seek bar.
 */
@Composable
private fun PlayerSpeedDialog(
    speed: Float,
    appLanguage: String,
    fontFamily: FontFamily?,
    onSpeedChanged: (Float) -> Unit,
    onInteraction: () -> Unit,
    onDismiss: () -> Unit
) {
    val isTv = DeviceUtils.isTv(LocalContext.current)
    val sliderFocus = remember { FocusRequester() }
    LaunchedEffect(isTv) {
        if (isTv) {
            withFrameNanos { }
            try {
                sliderFocus.requestFocus()
            } catch (_: IllegalStateException) {
                // Focus target not attached yet; ignore.
            }
        }
    }
    val shownSpeed = clampPlayerSpeed(speed)
    AlertDialog(
        onDismissRequest = onDismiss,
        onInteraction = onInteraction,
        wide = true,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Speed, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = androidx.compose.ui.res.stringResource(
                        R.string.playback_speed
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontFamily = fontFamily
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = formatPlaybackSpeed(shownSpeed, appLanguage),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    color = if (shownSpeed == PLAYER_SPEED_DEFAULT) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(2.dp))
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Ltr
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            IconButton(
                                onClick = {
                                    onInteraction()
                                    onSpeedChanged(
                                        steppedPlayerSpeed(shownSpeed, -1)
                                    )
                                },
                                enabled = shownSpeed > PLAYER_SPEED_MIN,
                                modifier = Modifier
                                    .size(42.dp)
                                    .tvFocusBorder(CircleShape)
                                    .background(
                                        glassFill(
                                            MaterialTheme.colorScheme
                                                .surfaceVariant
                                        ),
                                        CircleShape
                                    )
                                    .glassBorder(CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.Remove,
                                    contentDescription =
                                        androidx.compose.ui.res.stringResource(
                                            R.string.player_speed_decrease
                                        ),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Slider(
                                value = shownSpeed,
                                onValueChange = { value ->
                                    onInteraction()
                                    onSpeedChanged(clampPlayerSpeed(value))
                                },
                                valueRange = PLAYER_SPEED_MIN..PLAYER_SPEED_MAX,
                                // 0.25..4.0 in 0.25 steps = 15
                                // intervals (the original speed
                                // logic, restored round 115).
                                steps = 14,
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(sliderFocus)
                                    .padding(horizontal = 8.dp)
                            )
                            IconButton(
                                onClick = {
                                    onInteraction()
                                    onSpeedChanged(
                                        steppedPlayerSpeed(shownSpeed, +1)
                                    )
                                },
                                enabled = shownSpeed < PLAYER_SPEED_MAX,
                                modifier = Modifier
                                    .size(42.dp)
                                    .tvFocusBorder(CircleShape)
                                    .background(
                                        glassFill(
                                            MaterialTheme.colorScheme
                                                .surfaceVariant
                                        ),
                                        CircleShape
                                    )
                                    .glassBorder(CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription =
                                        androidx.compose.ui.res.stringResource(
                                            R.string.player_speed_increase
                                        ),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 50.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                formatPlaybackSpeed(
                                    PLAYER_SPEED_MIN, appLanguage
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant,
                                fontFamily = fontFamily
                            )
                            Text(
                                formatPlaybackSpeed(
                                    PLAYER_SPEED_MAX, appLanguage
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant,
                                fontFamily = fontFamily
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        // Round 115: presets in ONE horizontally
                        // scrollable row (16 chips on the
                        // 0.25..4.0 grid cannot fit a dialog
                        // width). Fixed 64dp chips so fa/en labels
                        // never overlap or wrap; the row opens
                        // scrolled to the current speed.
                        val presetScroll = rememberScrollState()
                        val presetDensity = LocalDensity.current
                        LaunchedEffect(Unit) {
                            val index = PLAYER_SPEED_PRESETS
                                .indexOf(shownSpeed)
                            if (index > 0) {
                                val chipPx = with(presetDensity) {
                                    (64.dp + 8.dp).roundToPx()
                                }
                                presetScroll.scrollTo(
                                    (index * chipPx - chipPx)
                                        .coerceAtLeast(0)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(presetScroll),
                            horizontalArrangement =
                                Arrangement.spacedBy(8.dp)
                        ) {
                            PLAYER_SPEED_PRESETS.forEach { preset ->
                                val selected = preset == shownSpeed
                                Box(
                                    modifier = Modifier
                                        .width(64.dp)
                                        .tvFocusBorder(CircleShape)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) {
                                                MaterialTheme.colorScheme
                                                    .primary
                                            } else {
                                                glassFill(
                                                    MaterialTheme
                                                        .colorScheme
                                                        .surfaceVariant
                                                )
                                            }
                                        )
                                        .glassBorder(CircleShape)
                                        .semantics {
                                            this.selected = selected
                                            role = Role.RadioButton
                                        }
                                        .clickable {
                                            onInteraction()
                                            onSpeedChanged(preset)
                                        }
                                        .heightIn(min = 34.dp)
                                        .padding(vertical = 5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = formatPlaybackSpeed(
                                            preset, appLanguage
                                        ),
                                        style = MaterialTheme.typography
                                            .labelLarge,
                                        fontWeight = if (selected) {
                                            FontWeight.Bold
                                        } else {
                                            FontWeight.Normal
                                        },
                                        fontFamily = fontFamily,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme
                                                .onPrimary
                                        } else {
                                            MaterialTheme.colorScheme
                                                .onSurface
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onInteraction()
                    onSpeedChanged(PLAYER_SPEED_DEFAULT)
                },
                enabled = shownSpeed != PLAYER_SPEED_DEFAULT,
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .tvFocusBorder(CircleShape)
            ) {
                Icon(
                    Icons.Default.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    androidx.compose.ui.res.stringResource(
                        R.string.reset
                    ),
                    fontFamily = fontFamily
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.tvFocusBorder(CircleShape)
            ) {
                Text(
                    androidx.compose.ui.res.stringResource(R.string.close),
                    fontFamily = fontFamily
                )
            }
        }
    )
}

/**
 * Round 113 episodes sheet: bottom-up in portrait AND landscape
 * (never the side settings panel), listing only the current
 * season's episodes. The playing episode is highlighted and
 * scrolled into view; episodes without a playable link stay
 * listed, dimmed and honest.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EpisodesBottomSheet(
    entries: List<EpisodeListEntry>,
    loading: Boolean,
    seasonTitle: String?,
    appLanguage: String,
    fontFamily: FontFamily?,
    onEpisodeClick: (EpisodeListEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true
    )
    val listState = rememberLazyListState()
    val currentIndex = entries.indexOfFirst { it.isCurrent }
    LaunchedEffect(entries) {
        if (currentIndex > 0) {
            try {
                listState.scrollToItem(currentIndex)
            } catch (_: Exception) {
                // List not laid out yet; the highlight still shows.
            }
        }
    }
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = glassFill(MaterialTheme.colorScheme.surface),
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = androidx.compose.ui.res.stringResource(
                        R.string.player_episode_list
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    color = MaterialTheme.colorScheme.onSurface
                )
                seasonTitle?.takeIf { it.isNotBlank() }?.let { season ->
                    Text(
                        text = season.localizeDigits(appLanguage),
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = fontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.tvFocusBorder(CircleShape)
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = androidx.compose.ui.res
                        .stringResource(R.string.close),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        when {
            loading -> Text(
                text = androidx.compose.ui.res.stringResource(
                    R.string.player_episodes_loading
                ),
                style = MaterialTheme.typography.bodyLarge,
                fontFamily = fontFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(
                    horizontal = 20.dp, vertical = 24.dp
                )
            )
            entries.isEmpty() -> Text(
                text = androidx.compose.ui.res.stringResource(
                    R.string.player_episodes_none
                ),
                style = MaterialTheme.typography.bodyLarge,
                fontFamily = fontFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(
                    horizontal = 20.dp, vertical = 24.dp
                )
            )
            else -> LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(
                        max = (LocalConfiguration.current.screenHeightDp *
                            0.62f).dp
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                itemsIndexed(
                    entries,
                    key = { _, entry ->
                        "${entry.season.id}-${entry.episode.id}"
                    }
                ) { index, entry ->
                    val enabled = entry.source != null && !entry.isCurrent
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .tvBringIntoViewOnFocus()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (entry.isCurrent) {
                                    MaterialTheme.colorScheme.primary
                                        .copy(alpha = 0.18f)
                                } else {
                                    Color.Transparent
                                }
                            )
                            .semantics {
                                selected = entry.isCurrent
                                role = Role.RadioButton
                            }
                            .clickable(enabled = enabled) {
                                onEpisodeClick(entry)
                            }
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.episode.title
                                    .ifBlank { "${index + 1}" }
                                    .localizeDigits(appLanguage),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (entry.isCurrent) {
                                    FontWeight.Bold
                                } else {
                                    FontWeight.Normal
                                },
                                fontFamily = fontFamily,
                                color = if (enabled || entry.isCurrent) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme
                                        .onSurfaceVariant.copy(alpha = 0.6f)
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subtitle = when {
                                entry.isCurrent ->
                                    androidx.compose.ui.res.stringResource(
                                        R.string.player_now_playing
                                    )
                                entry.source == null ->
                                    androidx.compose.ui.res.stringResource(
                                        R.string.player_episode_no_source
                                    )
                                else -> entry.source.quality
                                    .takeIf { it.isNotBlank() }
                                    ?.localizeDigits(appLanguage)
                            }
                            if (subtitle != null) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography
                                        .bodyMedium,
                                    fontFamily = fontFamily,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (entry.isCurrent) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
