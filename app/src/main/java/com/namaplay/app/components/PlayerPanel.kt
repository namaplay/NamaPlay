package com.namaplay.app.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.namaplay.app.R
import com.namaplay.app.data.model.BufferPreset
import com.namaplay.app.data.model.EnglishFontType
import com.namaplay.app.data.model.FontSettings
import com.namaplay.app.data.model.FontType
import com.namaplay.app.data.model.SubtitleEncoding
import com.namaplay.app.data.model.SubtitlePreset
import com.namaplay.app.data.model.SubtitleSettings
import com.namaplay.app.data.model.VideoPlayerSettings
import com.namaplay.app.ui.theme.FontManager
import com.namaplay.app.ui.theme.glassBorder
import com.namaplay.app.ui.theme.glassFill
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.PlaybackInfoSnapshot
import com.namaplay.app.utils.QUALITY_CAP_OPTIONS
import com.namaplay.app.utils.SleepTimerOption
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.utils.audioTrackLabel
import com.namaplay.app.utils.bitrateLabel
import com.namaplay.app.utils.codecLabel
import com.namaplay.app.utils.formatAudioDelaySeconds
import com.namaplay.app.utils.formatPercentText
import com.namaplay.app.utils.formatPlaybackSpeed
import com.namaplay.app.utils.frameRateLabel
import com.namaplay.app.utils.formatQuality
import com.namaplay.app.utils.livePlayerVisibility
import com.namaplay.app.utils.showAdaptiveQualityCap
import com.namaplay.app.utils.showAutoplayNextEpisode
import com.namaplay.app.utils.localizeDigits
import com.namaplay.app.utils.rememberAppFontSize
import com.namaplay.app.utils.resolutionLabel
import com.namaplay.app.utils.stepAudioDelayMs
import com.namaplay.app.utils.videoTrackLabel
import java.util.Locale
import kotlin.math.roundToInt

/** Round 112 panel tabs: quality / audio / subtitle / playback. */
enum class PlayerPanelTab { QUALITY, AUDIO, SUBTITLE, PLAYBACK }

/**
 * Round 112 — the in-player settings surface, replacing the old
 * centred dialog: a side panel in landscape/TV (the way the video
 * keeps playing beside it) and a bottom sheet in portrait. Four
 * tabs — Quality, Audio, Subtitle, Playback — hold everything the
 * dialog held (audio/subtitle tracks, upload, speed, subtitle
 * styling) plus video quality selection, subtitle presets / delay /
 * file encoding, volume boost, night mode, sleep timer, autoplay,
 * seek amount, buffer preset and playback info. Round 113: the
 * episode list left these tabs — it is a bottom-up sheet from the
 * bottom bar now, same season only. Every control writes through
 * the same persisted settings the Settings screen uses; nothing
 * here is decorative.
 */
@Composable
fun PlayerPanel(
    tracks: Tracks,
    trackSelector: DefaultTrackSelector?,
    subtitleSettings: SubtitleSettings,
    onSubtitleSettingsChanged: (SubtitleSettings) -> Unit,
    videoPlayerSettings: VideoPlayerSettings,
    onVideoPlayerSettingsChanged: (VideoPlayerSettings) -> Unit,
    playbackSpeed: Float,
    speedOptions: List<Float>,
    onPlaybackSpeedChanged: (Float) -> Unit,
    onUploadSubtitleClick: () -> Unit,
    uploadedSubtitleName: String?,
    onRemoveUploadedSubtitle: () -> Unit,
    sleepOption: SleepTimerOption,
    sleepRemainingMinutes: Int,
    onSleepOptionChanged: (SleepTimerOption) -> Unit,
    playbackInfo: PlaybackInfoSnapshot,
    // Round 122: Live TV hides inapplicable tabs/controls.
    isLiveTv: Boolean = false,
    // Round 128, item 1: autoplay-next-episode shows only for
    // a series episode, never for a movie (Live TV already hid
    // it). Item 12: the adaptive quality cap shows in VOD only
    // for an adaptive (HLS/DASH) stream; Live TV keeps it.
    isSeriesEpisode: Boolean = false,
    isAdaptiveStream: Boolean = false,
    onDismiss: () -> Unit,
    onInteraction: () -> Unit = {}
) {
    val context = LocalContext.current
    val isTv = remember(context) { DeviceUtils.isTv(context) }
    val appLanguage = LanguageUtils.getSavedLanguage(context)
    // Round 122: quality only with >1 video track on Live TV,
    // subtitle never on Live TV; Audio/Playback always stay
    // (boost/night, sleep/opacity/PiP live there).
    val visibility = livePlayerVisibility(
        isLiveTv = isLiveTv,
        videoTrackCount = tracks.groups
            .filter { it.type == C.TRACK_TYPE_VIDEO }
            .sumOf { it.length },
        audioTrackCount = tracks.groups
            .filter { it.type == C.TRACK_TYPE_AUDIO }
            .sumOf { it.length }
    )
    val visibleTabs = buildList {
        if (visibility.showQualityTab) add(PlayerPanelTab.QUALITY)
        add(PlayerPanelTab.AUDIO)
        if (visibility.showSubtitleTab) add(PlayerPanelTab.SUBTITLE)
        add(PlayerPanelTab.PLAYBACK)
    }
    var tab by remember {
        mutableStateOf(
            if (isLiveTv) PlayerPanelTab.AUDIO
            else PlayerPanelTab.QUALITY
        )
    }
    // Tracks arrive after the panel opens: if the current tab
    // turns out hidden (single-quality live stream), fall back
    // to the first visible tab instead of an empty panel.
    LaunchedEffect(visibleTabs) {
        if (tab !in visibleTabs) tab = visibleTabs.first()
    }
    // Round 119: one scroll state PER TAB. A single shared
    // state carried the offset across tabs, so opening e.g.
    // Playback after scrolling Subtitle landed mid-list (or
    // clamped at its end) instead of at its top. Each tab now
    // keeps its own position while the panel is open and every
    // tab starts at the top on a fresh panel open.
    val tabScrollStates = remember {
        PlayerPanelTab.entries.associateWith { ScrollState(0) }
    }
    val firstTabFocus = remember { FocusRequester() }
    LaunchedEffect(isTv) {
        if (isTv) {
            withFrameNanos { }
            try { firstTabFocus.requestFocus() } catch (_: IllegalStateException) { }
        }
    }
    BackHandler { onInteraction(); onDismiss() }

    val configuration = LocalConfiguration.current
    val sidePanel = configuration.screenWidthDp >= configuration.screenHeightDp

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // Scrim: tap outside closes, video stays visible behind it.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onInteraction(); onDismiss() }
        )
        // Adaptive side-panel width (round 112 design judgment):
        // not a fixed fraction — a phone in landscape keeps most
        // of the video, a TV gets a readable column, and the
        // panel never grows past what its rows need.
        val panelWidth = when {
            maxWidth >= 1200.dp -> 480.dp
            maxWidth >= 900.dp -> 440.dp
            maxWidth >= 700.dp -> 400.dp
            else -> (maxWidth * 0.55f).coerceIn(320.dp, 400.dp)
        }
        // Round 113: flush to the edge, no gap — the side panel
        // touches the end/top/bottom edges, the portrait sheet the
        // start/end/bottom edges. Only the inner corners stay
        // rounded (start corners for the side panel, which are the
        // inner edge in both RTL and LTR; top corners for the
        // sheet), so no sliver of video shows at the flush edge.
        val panelShape = if (sidePanel) {
            RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp)
        } else {
            RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        }
        val panelModifier = if (sidePanel) {
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(panelWidth)
        } else {
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = (configuration.screenHeightDp * 0.80f).dp)
        }
        Column(
            modifier = panelModifier
                .glassBorder(panelShape)
                .clip(panelShape)
                // Round 128: fully opaque under the glass tint.
                // glassFill alone is 0.45 alpha in glass styles,
                // so the seek bar, title and play disc ghosted
                // through the panel. The opaque page background
                // underneath keeps the glass look with no
                // see-through overlap, fa/en, both orientations.
                .background(MaterialTheme.colorScheme.background)
                .background(glassFill(MaterialTheme.colorScheme.surface))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onInteraction() }
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.player_settings_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onInteraction(); onDismiss() }) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (visibility.showQualityTab) {
                    PanelTabChip(
                        label = stringResource(R.string.player_panel_quality),
                        icon = Icons.Default.HighQuality,
                        selected = tab == PlayerPanelTab.QUALITY,
                        modifier = Modifier.focusRequester(firstTabFocus)
                    ) { onInteraction(); tab = PlayerPanelTab.QUALITY }
                }
                PanelTabChip(
                    label = stringResource(R.string.player_panel_audio),
                    icon = Icons.Default.Audiotrack,
                    selected = tab == PlayerPanelTab.AUDIO,
                    modifier = if (visibility.showQualityTab) {
                        Modifier
                    } else {
                        Modifier.focusRequester(firstTabFocus)
                    }
                ) { onInteraction(); tab = PlayerPanelTab.AUDIO }
                if (visibility.showSubtitleTab) {
                    PanelTabChip(
                        label = stringResource(R.string.player_panel_subtitle),
                        icon = Icons.Default.Subtitles,
                        selected = tab == PlayerPanelTab.SUBTITLE
                    ) { onInteraction(); tab = PlayerPanelTab.SUBTITLE }
                }
                PanelTabChip(
                    label = stringResource(R.string.player_panel_playback),
                    icon = Icons.Default.PlayCircle,
                    selected = tab == PlayerPanelTab.PLAYBACK
                ) { onInteraction(); tab = PlayerPanelTab.PLAYBACK }
            }
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(tabScrollStates.getValue(tab))
            ) {
                when (tab) {
                    PlayerPanelTab.QUALITY -> QualityTab(
                        tracks, trackSelector, playbackInfo,
                        videoPlayerSettings, onVideoPlayerSettingsChanged,
                        appLanguage, onInteraction,
                        showQualityCap = showAdaptiveQualityCap(
                            isLiveTv = isLiveTv,
                            isAdaptiveStream = isAdaptiveStream,
                            hasMultiRenditionVideoGroup =
                                tracks.groups.any {
                                    it.type == C.TRACK_TYPE_VIDEO &&
                                        it.length > 1
                                }
                        )
                    )
                    PlayerPanelTab.AUDIO -> AudioTab(
                        tracks, trackSelector, videoPlayerSettings,
                        onVideoPlayerSettingsChanged, appLanguage, onInteraction,
                        showTrackSelector =
                            visibility.showAudioTrackSelector
                    )
                    PlayerPanelTab.SUBTITLE -> SubtitleTab(
                        tracks, trackSelector, subtitleSettings,
                        onSubtitleSettingsChanged, videoPlayerSettings,
                        onVideoPlayerSettingsChanged, onUploadSubtitleClick,
                        uploadedSubtitleName, onRemoveUploadedSubtitle,
                        appLanguage, onInteraction
                    )
                    PlayerPanelTab.PLAYBACK -> PlaybackTab(
                        videoPlayerSettings, onVideoPlayerSettingsChanged,
                        playbackSpeed, speedOptions, onPlaybackSpeedChanged,
                        sleepOption,
                        sleepRemainingMinutes, onSleepOptionChanged,
                        playbackInfo, appLanguage, onInteraction,
                        isLiveTv = isLiveTv,
                        showQualityInfo = visibility.showQualityTab,
                        showAutoplay = showAutoplayNextEpisode(
                            isLiveTv = isLiveTv,
                            isSeriesEpisode = isSeriesEpisode
                        )
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

// ---------------------------------------------------------------------
// Shared panel rows
// ---------------------------------------------------------------------

@Composable
private fun PanelTabChip(
    label: String, icon: ImageVector, selected: Boolean,
    modifier: Modifier = Modifier, onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    Row(
        modifier = modifier
            .tvBringIntoViewOnFocus()
            .settingsFocusBorder(isFocused, CircleShape)
            .clip(CircleShape)
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else glassFill(MaterialTheme.colorScheme.surfaceVariant)
            )
            .semantics { this.selected = selected; role = Role.Tab }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon, contentDescription = null, modifier = Modifier.size(18.dp),
            tint = if (selected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PanelSectionLabel(text: String, icon: ImageVector? = null) {
    Row(
        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                icon, contentDescription = null, modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PanelCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassBorder(RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(glassFill(MaterialTheme.colorScheme.surfaceVariant))
            .padding(vertical = 4.dp)
    ) { content() }
}

@Composable
private fun PanelSelectRow(
    label: String, selected: Boolean, enabled: Boolean = true,
    subtitle: String? = null, onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .tvBringIntoViewOnFocus()
            .settingsFocusBorder(isFocused, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    selected && isPressed -> MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
                    selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                    isPressed || isFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                    else -> Color.Transparent
                }
            )
            .semantics { this.selected = selected; role = Role.RadioButton }
            .clickable(
                interactionSource = interactionSource, indication = null,
                enabled = enabled, onClick = onClick
            )
            .heightIn(min = 52.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (selected) {
            Icon(
                Icons.Default.Check, contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun PanelActionRow(
    icon: ImageVector, label: String, value: String? = null,
    enabled: Boolean = true, onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .tvBringIntoViewOnFocus()
            .settingsFocusBorder(isFocused, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isFocused) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                else Color.Transparent
            )
            .clickable(
                interactionSource = interactionSource, indication = null,
                enabled = enabled, onClick = onClick
            )
            .heightIn(min = 56.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon, contentDescription = null, modifier = Modifier.size(19.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                label, style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
            if (value != null) {
                Text(
                    value, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PanelToggleRow(
    icon: ImageVector, label: String, description: String?,
    checked: Boolean, enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .tvBringIntoViewOnFocus()
            .settingsFocusBorder(isFocused, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interactionSource, indication = null,
                enabled = enabled
            ) {
                onCheckedChange(!checked)
            }
            .heightIn(min = 56.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon, contentDescription = null, modifier = Modifier.size(19.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                label, style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
            )
            if (description != null) {
                Text(
                    description, style = MaterialTheme.typography.bodyMedium,
                    color = if (enabled) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                            .copy(alpha = 0.45f)
                    }
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
private fun PanelStepperRow(
    label: String, valueText: String,
    canDecrease: Boolean, canIncrease: Boolean,
    enabled: Boolean = true,
    onDecrease: () -> Unit, onIncrease: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label, style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        PanelStepButton("−", canDecrease && enabled, onDecrease)
        Text(
            valueText,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .widthIn(min = 76.dp)
                .padding(horizontal = 6.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        PanelStepButton("+", canIncrease && enabled, onIncrease)
    }
}

@Composable
private fun PanelStepButton(symbol: String, enabled: Boolean, onClick: () -> Unit) {
    // Round 114: hold-to-repeat exactly like the app Settings
    // steppers (same modifier/state), so holding − / + in the
    // player panel steps repeatedly with acceleration; a tap is
    // still one step and the hold's release click adds none.
    val holdState = rememberStepperHoldRepeatState()
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .size(44.dp)
            .tvBringIntoViewOnFocus()
            .settingsFocusBorder(isFocused, CircleShape)
            .clip(CircleShape)
            .background(
                when {
                    !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                    isPressed || isFocused -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.primaryContainer
                }
            )
            .semantics { contentDescription = symbol }
            .clickable(
                interactionSource = interactionSource, indication = null,
                enabled = enabled
            ) {
                if (!holdState.consumeReleaseClick()) onClick()
            }
            .stepperHoldRepeat(
                holdState, enabled = enabled,
                canStep = enabled, onStep = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            symbol, style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = when {
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                isPressed || isFocused -> MaterialTheme.colorScheme.onPrimary
                else -> MaterialTheme.colorScheme.onPrimaryContainer
            }
        )
    }
}

@Composable
private fun PanelChipRow(
    // Round 115: long chip rows (16 speed presets to 4.0x) open
    // scrolled to the selected chip instead of hiding it off the
    // end. Chip pitch is approximate (label widths vary); landing
    // within one chip of the selection is enough to reveal it.
    initialScrollIndex: Int = 0,
    content: @Composable () -> Unit
) {
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    LaunchedEffect(initialScrollIndex) {
        if (initialScrollIndex > 0) {
            val pitchPx = with(density) { 76.dp.roundToPx() }
            scrollState.scrollTo(
                ((initialScrollIndex - 1) * pitchPx)
                    .coerceAtLeast(0)
            )
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) { content() }
}

@Composable
private fun PanelChoiceChip(
    label: String, selected: Boolean,
    enabled: Boolean = true, onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    Box(
        modifier = Modifier
            .tvBringIntoViewOnFocus()
            .settingsFocusBorder(isFocused, CircleShape)
            .clip(CircleShape)
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .semantics { this.selected = selected; role = Role.RadioButton }
            .clickable(
                interactionSource = interactionSource, indication = null,
                enabled = enabled, onClick = onClick
            )
            .heightIn(min = 42.dp)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label, style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PanelInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        // Auto-fit single line: the Persian playback-info value
        // («۱۹۲۰×۱۰۸۰ · H.264 · ۲٫۵ مگابیت بر ثانیه · ۲۴ فریم بر
        // ثانیه») is longer than the Latin one and must shrink a
        // touch instead of wrapping the row taller or squeezing
        // the label away.
        AutoFitSingleLineText(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.6f)
        )
    }
}

@Composable
private fun PanelHint(text: String) {
    Text(
        text, style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

/** Human name for a track format: label, else language, else fallback. */
private fun panelTrackName(format: Format, fallback: String): String {
    val label = format.label
    if (!label.isNullOrBlank()) return label
    val language = format.language
    if (!language.isNullOrBlank()) {
        return try {
            Locale(language).displayLanguage.ifBlank { language }
        } catch (_: Exception) {
            language
        }
    }
    return fallback
}

// ---------------------------------------------------------------------
// Quality tab
// ---------------------------------------------------------------------

@Composable
private fun QualityTab(
    tracks: Tracks,
    trackSelector: DefaultTrackSelector?,
    playbackInfo: PlaybackInfoSnapshot,
    videoPlayerSettings: VideoPlayerSettings,
    onVideoPlayerSettingsChanged: (VideoPlayerSettings) -> Unit,
    appLanguage: String,
    onInteraction: () -> Unit,
    // Round 128, item 12: cap card only where a stream can
    // actually adapt (Live TV / HLS / DASH).
    showQualityCap: Boolean = true
) {
    val videoGroups = remember(tracks) {
        tracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }
    }
    // Overrides are keyed by TrackGroup in media3 1.4.1.
    val override = trackSelector?.parameters?.overrides?.values
        ?.firstOrNull { candidate ->
            videoGroups.any { it.mediaTrackGroup == candidate.mediaTrackGroup }
        }

    // Round 113, item 2: through formatQuality, never raw — a
    // literal/embedded "null" quality showed verbatim here.
    playbackInfo.sourceQuality
        ?.let { formatQuality(it, appLanguage) }
        ?.takeIf { it.isNotBlank() }?.let { quality ->
        PanelHint(
            stringResource(R.string.player_quality_source, quality)
                .localizeDigits(appLanguage)
        )
    }
    PanelCard {
        PanelSelectRow(
            label = stringResource(R.string.player_quality_auto),
            selected = override == null && videoGroups.isNotEmpty(),
            enabled = videoGroups.isNotEmpty()
        ) {
            onInteraction()
            trackSelector?.setParameters(
                trackSelector.buildUponParameters()
                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
                    .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            )
        }
        videoGroups.forEach { group ->
            for (i in 0 until group.length) {
                val format = group.getTrackFormat(i)
                val isOverride = override != null &&
                    override.mediaTrackGroup == group.mediaTrackGroup &&
                    i in override.trackIndices
                PanelSelectRow(
                    label = videoTrackLabel(
                        format.width, format.height, format.bitrate,
                        format.frameRate, format.sampleMimeType,
                        format.label, appLanguage
                    ).localizeDigits(appLanguage),
                    selected = isOverride,
                    enabled = group.isTrackSupported(i)
                ) {
                    onInteraction()
                    trackSelector?.setParameters(
                        trackSelector.buildUponParameters()
                            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
                            .setOverrideForType(
                                TrackSelectionOverride(group.mediaTrackGroup, i)
                            )
                    )
                }
            }
        }
        if (videoGroups.isEmpty()) {
            PanelHint(stringResource(R.string.player_quality_none))
        }
    }

    // Adaptive quality cap: its own titled card, separate from
    // the Auto/track selection above. Round 128, item 12:
    // hidden for a single-quality progressive VOD stream,
    // where there is nothing to cap; the stored cap and the
    // app Settings row are untouched.
    if (showQualityCap) {
    PanelSectionLabel(
        stringResource(R.string.player_quality_cap),
        Icons.Default.HighQuality
    )
    PanelCard {
        PanelHint(stringResource(R.string.player_quality_cap_hint))
        PanelChipRow {
            QUALITY_CAP_OPTIONS.forEach { capHeight ->
                PanelChoiceChip(
                    label = if (capHeight == 0) {
                        stringResource(R.string.player_quality_cap_auto)
                    } else {
                        "${capHeight}p".localizeDigits(appLanguage)
                    },
                    selected =
                        videoPlayerSettings.adaptiveQualityCapHeight ==
                            capHeight
                ) {
                    onInteraction()
                    onVideoPlayerSettingsChanged(
                        videoPlayerSettings.copy(
                            adaptiveQualityCapHeight = capHeight
                        )
                    )
                }
            }
        }
    }
    }

    // Video decoding: its own titled card after the quality
    // cap, always shown (a garbled picture is exactly when the
    // user opens this tab, Live TV and single-quality files
    // included). Same VideoPlayerSettings.preferSoftwareDecoder
    // field as Settings -> Video player; the hint states it
    // applies from the next playback, so changing it here never
    // pretends to fix the stream already playing.
    PanelSectionLabel(
        stringResource(R.string.player_decoder),
        Icons.Default.Memory
    )
    PanelCard {
        PanelHint(stringResource(R.string.player_decoder_hint))
        PanelChipRow {
            PanelChoiceChip(
                label = stringResource(
                    R.string.player_decoder_hardware
                ),
                selected = !videoPlayerSettings.preferSoftwareDecoder
            ) {
                onInteraction()
                onVideoPlayerSettingsChanged(
                    videoPlayerSettings.copy(
                        preferSoftwareDecoder = false
                    )
                )
            }
            PanelChoiceChip(
                label = stringResource(
                    R.string.player_decoder_software
                ),
                selected = videoPlayerSettings.preferSoftwareDecoder
            ) {
                onInteraction()
                onVideoPlayerSettingsChanged(
                    videoPlayerSettings.copy(
                        preferSoftwareDecoder = true
                    )
                )
            }
        }
    }
}

// ---------------------------------------------------------------------
// Audio tab
// ---------------------------------------------------------------------

@Composable
private fun AudioTab(
    tracks: Tracks,
    trackSelector: DefaultTrackSelector?,
    videoPlayerSettings: VideoPlayerSettings,
    onVideoPlayerSettingsChanged: (VideoPlayerSettings) -> Unit,
    appLanguage: String,
    onInteraction: () -> Unit,
    // Round 122: single-track live stream = no selector;
    // boost/night below stay.
    showTrackSelector: Boolean = true
) {
    val context = LocalContext.current
    val audioGroups = remember(tracks) {
        tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
    }
    if (showTrackSelector) {
        PanelSectionLabel(stringResource(R.string.audio_tracks), Icons.Default.Audiotrack)
        PanelCard {
            PanelSelectRow(
                label = stringResource(R.string.none),
                selected = audioGroups.none { it.isSelected }
            ) {
                onInteraction()
                trackSelector?.setParameters(
                    trackSelector.buildUponParameters()
                        .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                )
            }
            audioGroups.forEachIndexed { groupIndex, group ->
                for (i in 0 until group.length) {
                    val format = group.getTrackFormat(i)
                    val fallback = LanguageUtils.wrapContext(context).getString(
                        R.string.player_track_number,
                        "${groupIndex + 1}.${i + 1}".localizeDigits(appLanguage)
                    )
                    PanelSelectRow(
                        label = audioTrackLabel(
                            panelTrackName(format, fallback),
                            format.sampleMimeType, format.channelCount,
                            format.sampleRate
                        ).localizeDigits(appLanguage),
                        selected = group.isTrackSelected(i),
                        enabled = group.isTrackSupported(i)
                    ) {
                        onInteraction()
                        trackSelector?.setParameters(
                            trackSelector.buildUponParameters()
                                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                                .setOverrideForType(
                                    TrackSelectionOverride(group.mediaTrackGroup, i)
                                )
                        )
                    }
                }
            }
        }
    }

    PanelSectionLabel(stringResource(R.string.player_volume_boost), Icons.Default.VolumeUp)
    PanelCard {
        PanelStepperRow(
            label = stringResource(R.string.player_volume_boost),
            valueText = if (videoPlayerSettings.volumeBoostDb <= 0) {
                stringResource(R.string.player_volume_boost_off)
            } else {
                stringResource(
                    R.string.player_volume_boost_value,
                    videoPlayerSettings.volumeBoostDb
                ).localizeDigits(appLanguage)
            },
            canDecrease = videoPlayerSettings.volumeBoostDb > 0,
            canIncrease = videoPlayerSettings.volumeBoostDb <
                VideoPlayerSettings.VOLUME_BOOST_MAX_DB,
            onDecrease = {
                onInteraction()
                onVideoPlayerSettingsChanged(
                    videoPlayerSettings.copy(
                        volumeBoostDb = (videoPlayerSettings.volumeBoostDb - 1)
                            .coerceAtLeast(0)
                    )
                )
            },
            onIncrease = {
                onInteraction()
                onVideoPlayerSettingsChanged(
                    videoPlayerSettings.copy(
                        volumeBoostDb = (videoPlayerSettings.volumeBoostDb + 1)
                            .coerceAtMost(VideoPlayerSettings.VOLUME_BOOST_MAX_DB)
                    )
                )
            }
        )
    }

    // Round 125 (Jason): night mode gets its own card, not a
    // row inside the volume-boost card.
    PanelSectionLabel(
        stringResource(R.string.player_night_mode),
        Icons.Default.DarkMode
    )
    PanelCard {
        PanelToggleRow(
            icon = Icons.Default.DarkMode,
            label = stringResource(R.string.player_night_mode),
            description = stringResource(R.string.player_night_mode_desc),
            checked = videoPlayerSettings.nightMode
        ) { checked ->
            onInteraction()
            onVideoPlayerSettingsChanged(
                videoPlayerSettings.copy(nightMode = checked)
            )
        }
    }

    // Audio delay: its own titled card, same stepper pattern
    // as subtitle delay.
    PanelSectionLabel(
        stringResource(R.string.player_audio_delay), Icons.Default.Timer
    )
    PanelCard {
        PanelStepperRow(
            label = stringResource(R.string.player_audio_delay),
            valueText = stringResource(
                R.string.player_subtitle_delay_value,
                formatAudioDelaySeconds(videoPlayerSettings.audioDelayMs)
            ).localizeDigits(appLanguage),
            canDecrease = videoPlayerSettings.audioDelayMs >
                VideoPlayerSettings.AUDIO_DELAY_MIN_MS,
            canIncrease = videoPlayerSettings.audioDelayMs <
                VideoPlayerSettings.AUDIO_DELAY_MAX_MS,
            onDecrease = {
                onInteraction()
                onVideoPlayerSettingsChanged(
                    videoPlayerSettings.copy(
                        audioDelayMs = stepAudioDelayMs(
                            videoPlayerSettings.audioDelayMs, -1
                        )
                    )
                )
            },
            onIncrease = {
                onInteraction()
                onVideoPlayerSettingsChanged(
                    videoPlayerSettings.copy(
                        audioDelayMs = stepAudioDelayMs(
                            videoPlayerSettings.audioDelayMs, 1
                        )
                    )
                )
            }
        )
        PanelHint(stringResource(R.string.player_audio_delay_hint))
        if (videoPlayerSettings.audioDelayMs != 0) {
            PanelChipRow {
                PanelChoiceChip(
                    label = stringResource(R.string.player_subtitle_sync_reset),
                    selected = false
                ) {
                    onInteraction()
                    onVideoPlayerSettingsChanged(
                        videoPlayerSettings.copy(audioDelayMs = 0)
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------
// Subtitle tab
// ---------------------------------------------------------------------

@Composable
private fun SubtitleTab(
    tracks: Tracks,
    trackSelector: DefaultTrackSelector?,
    subtitleSettings: SubtitleSettings,
    onSubtitleSettingsChanged: (SubtitleSettings) -> Unit,
    videoPlayerSettings: VideoPlayerSettings,
    onVideoPlayerSettingsChanged: (VideoPlayerSettings) -> Unit,
    onUploadSubtitleClick: () -> Unit,
    uploadedSubtitleName: String?,
    onRemoveUploadedSubtitle: () -> Unit,
    appLanguage: String,
    onInteraction: () -> Unit
) {
    val context = LocalContext.current
    val textGroups = remember(tracks) {
        tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
    }
    var showTextColorSheet by remember { mutableStateOf(false) }
    var showBackgroundColorSheet by remember { mutableStateOf(false) }
    var showOutlineColorSheet by remember { mutableStateOf(false) }
    var showTextColorPicker by remember { mutableStateOf(false) }
    var showBackgroundColorPicker by remember { mutableStateOf(false) }
    var showOutlineColorPicker by remember { mutableStateOf(false) }

    val previewFontFamily = remember(context, subtitleSettings, appLanguage) {
        val appFontSettings = try {
            StorageUtils.loadFontSettings(context)
        } catch (_: Exception) {
            FontSettings.DEFAULT
        }
        FontManager.loadFontFamily(
            context, subtitleSettings, appFontSettings, appLanguage
        ) ?: FontFamily.Default
    }

    // Subtitle-controls lock (round 112): while locked, every
    // subtitle choice below is disabled; only this toggle works.
    val subtitleLocked = videoPlayerSettings.subtitleControlsLocked
    PanelCard {
        PanelToggleRow(
            icon = Icons.Default.Lock,
            label = stringResource(R.string.player_subtitle_lock),
            description = stringResource(R.string.player_subtitle_lock_desc),
            checked = subtitleLocked
        ) { checked ->
            onInteraction()
            onVideoPlayerSettingsChanged(
                videoPlayerSettings.copy(subtitleControlsLocked = checked)
            )
        }
    }
    PanelSectionLabel(stringResource(R.string.subtitles), Icons.Default.Subtitles)
    PanelCard {
        if (textGroups.isEmpty()) {
            PanelHint(stringResource(R.string.no_subtitles_available))
        } else {
            PanelSelectRow(
                label = stringResource(R.string.none),
                selected = textGroups.none { it.isSelected },
                enabled = !subtitleLocked
            ) {
                onInteraction()
                trackSelector?.setParameters(
                    trackSelector.buildUponParameters()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                )
            }
            textGroups.forEachIndexed { groupIndex, group ->
                for (i in 0 until group.length) {
                    val format = group.getTrackFormat(i)
                    val fallback = LanguageUtils.wrapContext(context).getString(
                        R.string.player_subtitle_number,
                        "${groupIndex + 1}.${i + 1}".localizeDigits(appLanguage)
                    )
                    PanelSelectRow(
                        label = panelTrackName(format, fallback),
                        selected = group.isTrackSelected(i),
                        enabled = group.isTrackSupported(i) && !subtitleLocked
                    ) {
                        onInteraction()
                        trackSelector?.setParameters(
                            trackSelector.buildUponParameters()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                .setOverrideForType(
                                    TrackSelectionOverride(group.mediaTrackGroup, i)
                                )
                        )
                    }
                }
            }
        }
        PanelActionRow(
            enabled = !subtitleLocked,
            icon = Icons.Default.Upload,
            label = stringResource(R.string.subtitle_upload),
            value = uploadedSubtitleName
                ?: stringResource(R.string.subtitle_upload_hint)
        ) { onInteraction(); onUploadSubtitleClick() }
        if (uploadedSubtitleName != null) {
            PanelHint(stringResource(R.string.subtitle_upload_saved_hint))
            PanelActionRow(
                enabled = !subtitleLocked,
                icon = Icons.Default.Delete,
                label = stringResource(R.string.subtitle_upload_remove)
            ) { onInteraction(); onRemoveUploadedSubtitle() }
        }
    }

    // Presets: one tap writes the ordinary style fields.
    PanelSectionLabel(stringResource(R.string.player_subtitle_preset), Icons.Default.Subtitles)
    PanelCard {
        val matching = SubtitlePreset.matching(subtitleSettings)
        PanelChipRow {
            SubtitlePreset.entries.forEach { preset ->
                PanelChoiceChip(
                    label = stringResource(
                        when (preset) {
                            SubtitlePreset.CLASSIC -> R.string.player_preset_classic
                            SubtitlePreset.CINEMA -> R.string.player_preset_cinema
                            SubtitlePreset.LARGE -> R.string.player_preset_large
                            SubtitlePreset.MINIMAL -> R.string.player_preset_minimal
                            SubtitlePreset.HIGH_CONTRAST -> R.string.player_preset_high_contrast
                        }
                    ),
                    selected = preset == matching,
                    enabled = !subtitleLocked
                ) {
                    onInteraction()
                    onSubtitleSettingsChanged(preset.applyTo(subtitleSettings))
                }
            }
        }
    }

    // Delay and file encoding are separate titled cards (player
    // settings census): each is its own setting, so neither sits
    // as an untitled row inside the other's card. Order, bounds,
    // step, lock gating and writes are unchanged.
    PanelSectionLabel(
        stringResource(R.string.player_subtitle_delay), Icons.Default.Timer
    )
    PanelCard {
        PanelStepperRow(
            label = stringResource(R.string.player_subtitle_delay),
            valueText = stringResource(
                R.string.player_subtitle_delay_value,
                formatDelaySeconds(subtitleSettings.delayMs)
            ).localizeDigits(appLanguage),
            canDecrease = subtitleSettings.delayMs > SubtitleSettings.DELAY_MIN_MS,
            canIncrease = subtitleSettings.delayMs < SubtitleSettings.DELAY_MAX_MS,
            enabled = !subtitleLocked,
            onDecrease = {
                onInteraction()
                onSubtitleSettingsChanged(
                    subtitleSettings.copy(
                        delayMs = (subtitleSettings.delayMs -
                            SubtitleSettings.DELAY_STEP_MS)
                            .coerceAtLeast(SubtitleSettings.DELAY_MIN_MS)
                    )
                )
            },
            onIncrease = {
                onInteraction()
                onSubtitleSettingsChanged(
                    subtitleSettings.copy(
                        delayMs = (subtitleSettings.delayMs +
                            SubtitleSettings.DELAY_STEP_MS)
                            .coerceAtMost(SubtitleSettings.DELAY_MAX_MS)
                    )
                )
            }
        )
        PanelHint(stringResource(R.string.player_subtitle_delay_hint))
        if (subtitleSettings.delayMs != 0) {
            PanelChipRow {
                PanelChoiceChip(
                    label = stringResource(R.string.player_subtitle_sync_reset),
                    selected = false,
                    enabled = !subtitleLocked
                ) {
                    onInteraction()
                    onSubtitleSettingsChanged(
                        subtitleSettings.copy(delayMs = 0)
                    )
                }
            }
        }
    }
    PanelSectionLabel(
        stringResource(R.string.player_subtitle_encoding),
        Icons.Default.Subtitles
    )
    PanelCard {
        PanelChipRow {
            SubtitleEncoding.entries.forEach { encoding ->
                PanelChoiceChip(
                    label = stringResource(
                        when (encoding) {
                            SubtitleEncoding.AUTO -> R.string.player_encoding_auto
                            SubtitleEncoding.UTF_8 -> R.string.player_encoding_utf8
                            SubtitleEncoding.WINDOWS_1256 -> R.string.player_encoding_1256
                            SubtitleEncoding.WINDOWS_1252 -> R.string.player_encoding_1252
                        }
                    ).localizeDigits(appLanguage),
                    selected = subtitleSettings.encoding == encoding,
                    enabled = !subtitleLocked
                ) {
                    onInteraction()
                    onSubtitleSettingsChanged(
                        subtitleSettings.copy(encoding = encoding)
                    )
                }
            }
        }
    }

    // Styling: preview + the same rows the old dialog had.
    PanelSectionLabel(stringResource(R.string.subtitle_settings), Icons.Default.Subtitles)
    PanelCard {
        // Drag position (round 112): drag the preview vertically;
        // the offset commits (persisted) on release, the preview
        // follows the finger live. Stepper below stays for TV.
        var dragOffsetDp by remember { mutableStateOf<Float?>(null) }
        val previewDensity = LocalDensity.current.density
        val effectiveOffsetDp = dragOffsetDp?.toInt()
            ?: subtitleSettings.verticalOffsetDp
        val previewStrokeWidth = subtitleSettings
            .outlineStrokeWidthPx(LocalDensity.current.density)
        val previewStrokeInset = (subtitleSettings.clampedOutlineThicknessDp / 2f).dp
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(glassFill(MaterialTheme.colorScheme.surfaceVariant))
                .background(
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                )
                .glassBorder(RoundedCornerShape(14.dp))
                .pointerInput(subtitleLocked) {
                    if (!subtitleLocked) {
                        detectVerticalDragGestures(
                            onDragStart = {
                                dragOffsetDp =
                                    subtitleSettings.verticalOffsetDp.toFloat()
                            },
                            onDragEnd = {
                                val committed = (dragOffsetDp?.toInt()
                                    ?: subtitleSettings.verticalOffsetDp)
                                    .coerceIn(
                                        SubtitleSettings.VERTICAL_OFFSET_MIN_DP,
                                        SubtitleSettings.VERTICAL_OFFSET_MAX_DP
                                    )
                                dragOffsetDp = null
                                onInteraction()
                                onSubtitleSettingsChanged(
                                    subtitleSettings.copy(
                                        verticalOffsetDp = committed
                                    )
                                )
                            },
                            onDragCancel = { dragOffsetDp = null }
                        ) { change, dragAmount ->
                            change.consume()
                            val current = dragOffsetDp
                                ?: subtitleSettings.verticalOffsetDp.toFloat()
                            dragOffsetDp = (current - dragAmount / previewDensity)
                                .coerceIn(
                                    SubtitleSettings.VERTICAL_OFFSET_MIN_DP.toFloat(),
                                    SubtitleSettings.VERTICAL_OFFSET_MAX_DP.toFloat()
                                )
                        }
                    }
                }
                .padding(vertical = 18.dp, horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .offset(y = (-effectiveOffsetDp).dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(subtitleSettings.effectiveBackgroundColor))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                if (subtitleSettings.clampedOutlineThicknessDp > 0f) {
                    Text(
                        text = stringResource(R.string.subtitle_preview_text),
                        modifier = Modifier.padding(previewStrokeInset),
                        color = Color(subtitleSettings.effectiveOutlineColor),
                        fontSize = (subtitleSettings.textSize /
                            rememberAppFontSize().value.scale).sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = previewFontFamily,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            drawStyle = Stroke(
                                width = previewStrokeWidth, join = StrokeJoin.Round
                            )
                        )
                    )
                }
                Text(
                    text = stringResource(R.string.subtitle_preview_text),
                    modifier = Modifier.padding(previewStrokeInset),
                    color = Color(subtitleSettings.effectiveTextColor),
                    fontSize = (subtitleSettings.textSize /
                        rememberAppFontSize().value.scale).sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = previewFontFamily
                )
            }
        }
        PanelHint(stringResource(R.string.player_subtitle_drag_hint))
        PanelStepperRow(
            label = stringResource(R.string.player_settings_text_size_label),
            valueText = "${subtitleSettings.textSize.toInt()} sp"
                .localizeDigits(appLanguage),
            canDecrease = subtitleSettings.textSize > SubtitleSettings.TEXT_SIZE_MIN_SP,
            canIncrease = subtitleSettings.textSize < SubtitleSettings.TEXT_SIZE_MAX_SP,
            enabled = !subtitleLocked,
            onDecrease = {
                onInteraction()
                onSubtitleSettingsChanged(
                    subtitleSettings.copy(
                        textSize = (subtitleSettings.textSize - 1f)
                            .coerceIn(
                                SubtitleSettings.TEXT_SIZE_MIN_SP,
                                SubtitleSettings.TEXT_SIZE_MAX_SP
                            )
                    )
                )
            },
            onIncrease = {
                onInteraction()
                onSubtitleSettingsChanged(
                    subtitleSettings.copy(
                        textSize = (subtitleSettings.textSize + 1f)
                            .coerceIn(
                                SubtitleSettings.TEXT_SIZE_MIN_SP,
                                SubtitleSettings.TEXT_SIZE_MAX_SP
                            )
                    )
                )
            }
        )
        PanelActionRow(
            enabled = !subtitleLocked,
            icon = Icons.Default.Subtitles,
            label = stringResource(R.string.subtitle_text_color)
        ) { onInteraction(); showTextColorSheet = true }
        PanelActionRow(
            enabled = !subtitleLocked,
            icon = Icons.Default.Subtitles,
            label = stringResource(R.string.subtitle_background_color)
        ) { onInteraction(); showBackgroundColorSheet = true }
        PanelActionRow(
            enabled = !subtitleLocked,
            icon = Icons.Default.Subtitles,
            label = stringResource(R.string.subtitle_outline_color)
        ) { onInteraction(); showOutlineColorSheet = true }
        PanelStepperRow(
            label = stringResource(R.string.subtitle_vertical_offset),
            valueText = stringResource(
                R.string.player_settings_dp_value,
                subtitleSettings.verticalOffsetDp
            ).localizeDigits(appLanguage),
            canDecrease = subtitleSettings.verticalOffsetDp >
                SubtitleSettings.VERTICAL_OFFSET_MIN_DP,
            canIncrease = subtitleSettings.verticalOffsetDp <
                SubtitleSettings.VERTICAL_OFFSET_MAX_DP,
            enabled = !subtitleLocked,
            onDecrease = {
                onInteraction()
                onSubtitleSettingsChanged(
                    subtitleSettings.copy(
                        verticalOffsetDp = (subtitleSettings.verticalOffsetDp - 1)
                            .coerceIn(
                                SubtitleSettings.VERTICAL_OFFSET_MIN_DP,
                                SubtitleSettings.VERTICAL_OFFSET_MAX_DP
                            )
                    )
                )
            },
            onIncrease = {
                onInteraction()
                onSubtitleSettingsChanged(
                    subtitleSettings.copy(
                        verticalOffsetDp = (subtitleSettings.verticalOffsetDp + 1)
                            .coerceIn(
                                SubtitleSettings.VERTICAL_OFFSET_MIN_DP,
                                SubtitleSettings.VERTICAL_OFFSET_MAX_DP
                            )
                    )
                )
            }
        )
        PanelStepperRow(
            label = stringResource(R.string.subtitle_outline_thickness),
            valueText = stringResource(
                R.string.player_settings_dp_value,
                subtitleSettings.outlineThicknessDp.roundToInt()
            ).localizeDigits(appLanguage),
            canDecrease = subtitleSettings.outlineThicknessDp >
                SubtitleSettings.OUTLINE_THICKNESS_MIN_DP,
            canIncrease = subtitleSettings.outlineThicknessDp <
                SubtitleSettings.OUTLINE_THICKNESS_MAX_DP,
            enabled = !subtitleLocked,
            onDecrease = {
                onInteraction()
                onSubtitleSettingsChanged(
                    subtitleSettings.copy(
                        outlineThicknessDp = (subtitleSettings.outlineThicknessDp - 1f)
                            .coerceIn(
                                SubtitleSettings.OUTLINE_THICKNESS_MIN_DP,
                                SubtitleSettings.OUTLINE_THICKNESS_MAX_DP
                            )
                    )
                )
            },
            onIncrease = {
                onInteraction()
                onSubtitleSettingsChanged(
                    subtitleSettings.copy(
                        outlineThicknessDp = (subtitleSettings.outlineThicknessDp + 1f)
                            .coerceIn(
                                SubtitleSettings.OUTLINE_THICKNESS_MIN_DP,
                                SubtitleSettings.OUTLINE_THICKNESS_MAX_DP
                            )
                    )
                )
            }
        )
        PanelHint(stringResource(R.string.subtitle_outline_thickness_hint))
        Text(
            stringResource(R.string.subtitle_font),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
        PanelHint(stringResource(R.string.font_persian_section))
        PanelChipRow {
            FontType.entries.forEach { type ->
                PanelChoiceChip(
                    label = stringResource(
                        when (type) {
                            FontType.DEFAULT -> R.string.subtitle_font_follow_app
                            FontType.VAZIRMATN -> R.string.font_vazirmatn
                            FontType.SAMIM -> R.string.font_samim
                            FontType.SHABNAM -> R.string.font_shabnam
                            FontType.SAHEL -> R.string.font_sahel
                            FontType.GANDOM -> R.string.font_gandom
                        }
                    ),
                    selected = subtitleSettings.subtitleFontType == type,
                    enabled = !subtitleLocked
                ) {
                    onInteraction()
                    onSubtitleSettingsChanged(
                        subtitleSettings.copy(subtitleFontType = type)
                    )
                }
            }
        }
        PanelHint(stringResource(R.string.font_english_section))
        PanelChipRow {
            EnglishFontType.entries.forEach { type ->
                PanelChoiceChip(
                    label = stringResource(
                        when (type) {
                            EnglishFontType.DEFAULT ->
                                R.string.subtitle_font_follow_app
                            EnglishFontType.INTER -> R.string.font_inter
                            EnglishFontType.POPPINS -> R.string.font_poppins
                            EnglishFontType.MONTSERRAT -> R.string.font_montserrat
                            EnglishFontType.NUNITO -> R.string.font_nunito
                            EnglishFontType.LATO -> R.string.font_lato
                        }
                    ),
                    selected = subtitleSettings.subtitleEnglishFontType == type,
                    enabled = !subtitleLocked
                ) {
                    onInteraction()
                    onSubtitleSettingsChanged(
                        subtitleSettings.copy(subtitleEnglishFontType = type)
                    )
                }
            }
        }
    }

    val textColorChoices = listOf(
        SubtitleColorChoice(Color.Yellow.toArgb(), stringResource(R.string.color_yellow)),
        SubtitleColorChoice(Color.White.toArgb(), stringResource(R.string.color_white)),
        SubtitleColorChoice(Color.Black.toArgb(), stringResource(R.string.color_black)),
        SubtitleColorChoice(Color.Red.toArgb(), stringResource(R.string.color_red)),
        SubtitleColorChoice(Color.Blue.toArgb(), stringResource(R.string.color_blue)),
        SubtitleColorChoice(Color.Green.toArgb(), stringResource(R.string.color_green)),
        SubtitleColorChoice(Color.Cyan.toArgb(), stringResource(R.string.color_cyan))
    )
    val backgroundColorChoices = listOf(
        SubtitleColorChoice(
            Color.Transparent.toArgb(), stringResource(R.string.color_empty),
            showEmptyIndicator = true
        ),
        SubtitleColorChoice(
            Color.Black.copy(alpha = 0.5f).toArgb(),
            stringResource(R.string.color_glass)
        ),
        SubtitleColorChoice(Color.Black.toArgb(), stringResource(R.string.color_black)),
        SubtitleColorChoice(Color.White.toArgb(), stringResource(R.string.color_white)),
        SubtitleColorChoice(Color.Red.toArgb(), stringResource(R.string.color_red)),
        SubtitleColorChoice(Color.Blue.toArgb(), stringResource(R.string.color_blue))
    )
    val outlineColorChoices = textColorChoices

    if (showTextColorSheet) {
        SubtitleColorSheet(
            title = stringResource(R.string.subtitle_text_color),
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
                showTextColorSheet = false; showTextColorPicker = true
            },
            onDismiss = { onInteraction(); showTextColorSheet = false }
        )
    }
    if (showBackgroundColorSheet) {
        SubtitleColorSheet(
            title = stringResource(R.string.subtitle_background_color),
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
                showBackgroundColorSheet = false; showBackgroundColorPicker = true
            },
            onDismiss = { onInteraction(); showBackgroundColorSheet = false }
        )
    }
    if (showOutlineColorSheet) {
        SubtitleColorSheet(
            title = stringResource(R.string.subtitle_outline_color),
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
                showOutlineColorSheet = false; showOutlineColorPicker = true
            },
            onDismiss = { onInteraction(); showOutlineColorSheet = false }
        )
    }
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
}

/** "+1.25" / "-0.5" / "0" seconds for the delay stepper. */
private fun formatDelaySeconds(delayMs: Int): String {
    if (delayMs == 0) return "0"
    val text = String.format(Locale.US, "%+.2f", delayMs / 1000.0)
    return text.trimEnd('0').trimEnd('.')
}

// ---------------------------------------------------------------------
// Playback tab
// ---------------------------------------------------------------------

@Composable
private fun PlaybackTab(
    videoPlayerSettings: VideoPlayerSettings,
    onVideoPlayerSettingsChanged: (VideoPlayerSettings) -> Unit,
    playbackSpeed: Float,
    speedOptions: List<Float>,
    onPlaybackSpeedChanged: (Float) -> Unit,
    sleepOption: SleepTimerOption,
    sleepRemainingMinutes: Int,
    onSleepOptionChanged: (SleepTimerOption) -> Unit,
    playbackInfo: PlaybackInfoSnapshot,
    appLanguage: String,
    onInteraction: () -> Unit,
    // Round 122 Live TV: no speed/autoplay/seek/subtitle-rise.
    isLiveTv: Boolean = false,
    showQualityInfo: Boolean = true,
    // Round 128, item 1: autoplay card only for series
    // episodes; a movie keeps speed + repeat-one, no autoplay.
    showAutoplay: Boolean = false
) {
    if (!isLiveTv) {
    PanelSectionLabel(stringResource(R.string.playback_speed), Icons.Default.Speed)
    PanelCard {
        // Round 115: same 0.25x..4.0x presets as the speed
        // dialog, one horizontally scrollable row opening at the
        // current speed.
        PanelChipRow(
            initialScrollIndex = speedOptions.indexOf(playbackSpeed)
                .coerceAtLeast(0)
        ) {
            speedOptions.forEach { speed ->
                PanelChoiceChip(
                    label = formatPlaybackSpeed(speed, appLanguage),
                    selected = speed == playbackSpeed
                ) { onInteraction(); onPlaybackSpeedChanged(speed) }
            }
        }
    }

    // Round 118: autoplay has its own card, not the speed card.
    // Round 128, item 1: series episodes only.
    if (showAutoplay) {
    PanelSectionLabel(
        stringResource(R.string.autoplay_next_episode), Icons.Default.SkipNext
    )
    PanelCard {
        PanelToggleRow(
            icon = Icons.Default.SkipNext,
            label = stringResource(R.string.autoplay_next_episode),
            description = stringResource(R.string.autoplay_next_episode_desc),
            checked = videoPlayerSettings.autoplayNextEpisode
        ) { checked ->
            onInteraction()
            onVideoPlayerSettingsChanged(
                videoPlayerSettings.copy(autoplayNextEpisode = checked)
            )
        }
    }
    }

    // Repeat one: its own titled card, right after autoplay.
    PanelSectionLabel(
        stringResource(R.string.player_repeat_one),
        Icons.Default.RepeatOne
    )
    PanelCard {
        PanelToggleRow(
            icon = Icons.Default.RepeatOne,
            label = stringResource(R.string.player_repeat_one),
            description = stringResource(R.string.player_repeat_one_hint),
            checked = videoPlayerSettings.repeatOneEnabled
        ) { checked ->
            onInteraction()
            onVideoPlayerSettingsChanged(
                videoPlayerSettings.copy(repeatOneEnabled = checked)
            )
        }
    }

    // Resume from last position: its own titled card, after
    // repeat-one; same field as app Settings.
    PanelSectionLabel(
        stringResource(R.string.resume_from_last_position),
        Icons.Default.History
    )
    PanelCard {
        PanelToggleRow(
            icon = Icons.Default.History,
            label = stringResource(R.string.resume_from_last_position),
            description = stringResource(
                R.string.resume_from_last_position_desc
            ),
            checked = videoPlayerSettings.resumeFromLastPosition
        ) { checked ->
            onInteraction()
            onVideoPlayerSettingsChanged(
                videoPlayerSettings.copy(
                    resumeFromLastPosition = checked
                )
            )
        }
    }

    }

    PanelSectionLabel(stringResource(R.string.player_sleep_timer), Icons.Default.Timer)
    PanelCard {
        PanelChipRow {
            SleepTimerOption.entries
                .filter { !isLiveTv || !it.isEndOfEpisode }
                .forEach { option ->
                PanelChoiceChip(
                    label = when {
                        option == SleepTimerOption.OFF ->
                            stringResource(R.string.player_sleep_off)
                        option.isEndOfEpisode ->
                            stringResource(R.string.player_sleep_end_episode)
                        else -> stringResource(
                            R.string.player_sleep_minutes, option.minutes ?: 0
                        ).localizeDigits(appLanguage)
                    },
                    selected = option == sleepOption
                ) { onInteraction(); onSleepOptionChanged(option) }
            }
        }
        if (sleepRemainingMinutes > 0) {
            PanelHint(
                stringResource(R.string.player_sleep_remaining, sleepRemainingMinutes)
                    .localizeDigits(appLanguage)
            )
        }
    }

    if (!isLiveTv) {
        PanelSectionLabel(stringResource(R.string.player_seek_amount), Icons.Default.FastForward)
        PanelCard {
            PanelStepperRow(
                label = stringResource(R.string.player_seek_amount),
                valueText = stringResource(
                    R.string.player_seek_seconds_value,
                    videoPlayerSettings.seekTimeSeconds
                ).localizeDigits(appLanguage),
                canDecrease = videoPlayerSettings.seekTimeSeconds >
                    VideoPlayerSettings.SEEK_MIN_SECONDS,
                canIncrease = videoPlayerSettings.seekTimeSeconds <
                    VideoPlayerSettings.SEEK_MAX_SECONDS,
                onDecrease = {
                    onInteraction()
                    onVideoPlayerSettingsChanged(
                        videoPlayerSettings.copy(
                            seekTimeSeconds = (videoPlayerSettings.seekTimeSeconds - 1)
                                .coerceAtLeast(VideoPlayerSettings.SEEK_MIN_SECONDS),
                            quickSeekSeconds = (videoPlayerSettings.seekTimeSeconds - 1)
                                .coerceAtLeast(VideoPlayerSettings.SEEK_MIN_SECONDS)
                        )
                    )
                },
                onIncrease = {
                    onInteraction()
                    onVideoPlayerSettingsChanged(
                        videoPlayerSettings.copy(
                            seekTimeSeconds = (videoPlayerSettings.seekTimeSeconds + 1)
                                .coerceAtMost(VideoPlayerSettings.SEEK_MAX_SECONDS),
                            quickSeekSeconds = (videoPlayerSettings.seekTimeSeconds + 1)
                                .coerceAtMost(VideoPlayerSettings.SEEK_MAX_SECONDS)
                        )
                    )
                }
            )
        }
    }

    // Player controls (round 112, own design; split by the
    // player settings census): quick seek (+ its icons toggle,
    // the one related pair), controls opacity, long-press speed,
    // subtitle rise and PiP lock each get their own titled card,
    // in the original order — all persisted in
    // VideoPlayerSettings. Live TV hiding is unchanged: quick
    // seek/icons, long-press speed and subtitle rise stay hidden;
    // opacity and PiP lock stay shown.
    if (!isLiveTv) {
        PanelSectionLabel(
            stringResource(R.string.player_quick_seek),
            Icons.Default.FastForward
        )
        PanelCard {
            PanelToggleRow(
                icon = Icons.Default.FastForward,
                label = stringResource(R.string.player_quick_seek),
                description = stringResource(R.string.player_quick_seek_desc),
                checked = videoPlayerSettings.quickSeekEnabled
            ) { checked ->
                onInteraction()
                onVideoPlayerSettingsChanged(
                    videoPlayerSettings.copy(quickSeekEnabled = checked)
                )
            }
            // Round 119: no second "quick seek time" stepper —
            // the seek amount above is the one amount for the
            // seek bar, TV keys and double-tap/icons alike (both
            // stored fields are still written together there).
            // Round 113: directly under the double-tap quick-seek
            // setting — show/hide the back/forward seek icons after a
            // double tap (one tap on the video hides them again).
            PanelToggleRow(
                icon = Icons.Default.FastForward,
                label = stringResource(R.string.player_quick_seek_icons),
                description = stringResource(
                    R.string.player_quick_seek_icons_desc
                ),
                checked = videoPlayerSettings.quickSeekShowIcons,
                enabled = videoPlayerSettings.quickSeekEnabled
            ) { checked ->
                onInteraction()
                onVideoPlayerSettingsChanged(
                    videoPlayerSettings.copy(quickSeekShowIcons = checked)
                )
            }
        }
    }
    PanelSectionLabel(
        stringResource(R.string.player_controls_opacity), Icons.Default.Tune
    )
    PanelCard {
        PanelStepperRow(
            label = stringResource(R.string.player_controls_opacity),
            valueText = formatPercentText(
                (videoPlayerSettings.controlsOpacity * 100).roundToInt(),
                appLanguage
            ),
            canDecrease = videoPlayerSettings.controlsOpacity >
                VideoPlayerSettings.CONTROLS_OPACITY_MIN,
            canIncrease = videoPlayerSettings.controlsOpacity < 1f,
            onDecrease = {
                onInteraction()
                onVideoPlayerSettingsChanged(
                    videoPlayerSettings.copy(
                        controlsOpacity = (videoPlayerSettings.controlsOpacity - 0.1f)
                            .coerceAtLeast(VideoPlayerSettings.CONTROLS_OPACITY_MIN)
                    )
                )
            },
            onIncrease = {
                onInteraction()
                onVideoPlayerSettingsChanged(
                    videoPlayerSettings.copy(
                        controlsOpacity = (videoPlayerSettings.controlsOpacity + 0.1f)
                            .coerceAtMost(1f)
                    )
                )
            }
        )
    }
    if (!isLiveTv) {
        PanelSectionLabel(
            stringResource(R.string.player_long_press_speed),
            Icons.Default.Speed
        )
        PanelCard {
            PanelStepperRow(
                label = stringResource(R.string.player_long_press_speed),
                valueText = formatPlaybackSpeed(
                    videoPlayerSettings.longPressSpeed, appLanguage
                ),
                canDecrease = videoPlayerSettings.longPressSpeed >
                    VideoPlayerSettings.LONG_PRESS_SPEED_MIN,
                canIncrease = videoPlayerSettings.longPressSpeed <
                    VideoPlayerSettings.LONG_PRESS_SPEED_MAX,
                onDecrease = {
                    onInteraction()
                    onVideoPlayerSettingsChanged(
                        videoPlayerSettings.copy(
                            longPressSpeed = (videoPlayerSettings.longPressSpeed - 0.25f)
                                .coerceAtLeast(VideoPlayerSettings.LONG_PRESS_SPEED_MIN)
                        )
                    )
                },
                onIncrease = {
                    onInteraction()
                    onVideoPlayerSettingsChanged(
                        videoPlayerSettings.copy(
                            longPressSpeed = (videoPlayerSettings.longPressSpeed + 0.25f)
                                .coerceAtMost(VideoPlayerSettings.LONG_PRESS_SPEED_MAX)
                        )
                    )
                }
            )
        }
        PanelSectionLabel(
            stringResource(R.string.player_subtitle_rise),
            Icons.Default.Subtitles
        )
        PanelCard {
            PanelToggleRow(
                icon = Icons.Default.Subtitles,
                label = stringResource(R.string.player_subtitle_rise),
                description = stringResource(R.string.player_subtitle_rise_desc),
                checked = videoPlayerSettings.subtitleRiseWithControls
            ) { checked ->
                onInteraction()
                onVideoPlayerSettingsChanged(
                    videoPlayerSettings.copy(subtitleRiseWithControls = checked)
                )
            }
        }
    }
    PanelSectionLabel(
        stringResource(R.string.player_pip_lock), Icons.Default.Lock
    )
    PanelCard {
        PanelToggleRow(
            icon = Icons.Default.Lock,
            label = stringResource(R.string.player_pip_lock),
            description = stringResource(R.string.player_pip_lock_desc),
            checked = videoPlayerSettings.pipLockEnabled
        ) { checked ->
            onInteraction()
            onVideoPlayerSettingsChanged(
                videoPlayerSettings.copy(pipLockEnabled = checked)
            )
        }
    }

    PanelSectionLabel(stringResource(R.string.player_buffer_preset), Icons.Default.Storage)
    PanelCard {
        BufferPreset.entries
            .filter { !isLiveTv || it != BufferPreset.FREQUENT_SEEKING }
            .forEach { preset ->
            PanelSelectRow(
                label = stringResource(
                    when (preset) {
                        BufferPreset.DEFAULT -> R.string.buffer_preset_default_name
                        BufferPreset.BALANCED -> R.string.buffer_preset_balanced_name
                        BufferPreset.WEAK -> R.string.buffer_preset_weak_name
                        BufferPreset.DATA_SAVING -> R.string.buffer_preset_data_saving_name
                        BufferPreset.HIGH_SPEED -> R.string.buffer_preset_high_speed_name
                        BufferPreset.FREQUENT_SEEKING ->
                            R.string.buffer_preset_frequent_seeking_name
                    }
                ),
                selected = videoPlayerSettings.bufferPreset == preset
            ) {
                onInteraction()
                onVideoPlayerSettingsChanged(
                    videoPlayerSettings.copy(bufferPreset = preset)
                )
            }
        }
        PanelHint(stringResource(R.string.buffer_preset_hint))
    }

    PanelSectionLabel(stringResource(R.string.player_playback_info), Icons.Default.Info)
    PanelCard {
        val unknown = stringResource(R.string.player_info_unknown)
        val videoParts = listOfNotNull(
            resolutionLabel(playbackInfo.videoWidth, playbackInfo.videoHeight),
            codecLabel(playbackInfo.videoMimeType),
            bitrateLabel(playbackInfo.videoBitrateBps, appLanguage),
            frameRateLabel(playbackInfo.frameRate, appLanguage)
        )
        PanelInfoRow(
            stringResource(R.string.player_info_video),
            (videoParts.joinToString(" · ").ifBlank { unknown })
                .localizeDigits(appLanguage)
        )
        val audioParts = listOfNotNull(
            codecLabel(playbackInfo.audioMimeType),
            when {
                playbackInfo.audioChannels == 1 -> "Mono"
                playbackInfo.audioChannels == 2 -> "Stereo"
                playbackInfo.audioChannels > 2 -> "${playbackInfo.audioChannels} ch"
                else -> null
            },
            if (playbackInfo.audioSampleRateHz > 0) {
                "${playbackInfo.audioSampleRateHz / 1000} kHz"
            } else {
                null
            }
        )
        PanelInfoRow(
            stringResource(R.string.player_info_audio),
            (audioParts.joinToString(" · ").ifBlank { unknown })
                .localizeDigits(appLanguage)
        )
        PanelInfoRow(
            stringResource(R.string.player_info_buffered),
            formatPercentText(playbackInfo.bufferedPercent, appLanguage)
        )
        if (!isLiveTv) {
            PanelInfoRow(
                stringResource(R.string.player_info_position),
                (formatPanelTime(playbackInfo.positionMs) + " / " +
                    formatPanelTime(playbackInfo.durationMs))
                    .localizeDigits(appLanguage)
            )
            PanelInfoRow(
                stringResource(R.string.player_info_speed),
                formatPlaybackSpeed(playbackInfo.speed, appLanguage)
            )
        }
        playbackInfo.sourceQuality
            ?.takeIf { showQualityInfo }
            ?.let { formatQuality(it, appLanguage) }
            ?.takeIf { it.isNotBlank() }?.let { quality ->
            PanelInfoRow(
                stringResource(R.string.player_panel_quality),
                quality
            )
        }
    }
}

private fun formatPanelTime(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
