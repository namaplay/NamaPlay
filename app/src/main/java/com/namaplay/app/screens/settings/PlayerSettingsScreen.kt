package com.namaplay.app.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.lifecycle.viewmodel.compose.viewModel
import com.namaplay.app.R
import com.namaplay.app.components.ColorPickerDialog
import com.namaplay.app.components.ColorPickerSheet
import com.namaplay.app.components.PlayerSeekBar
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import com.namaplay.app.components.SettingsCardShape
import com.namaplay.app.components.SettingsChoiceChip
import com.namaplay.app.components.SettingsRowShape
import com.namaplay.app.components.SettingsSectionTitle
import com.namaplay.app.components.SettingsToggleCard
import com.namaplay.app.components.SettingsStepperRow
import com.namaplay.app.components.SettingsSubPage
import com.namaplay.app.components.SubtitleColorChoice
import com.namaplay.app.components.SubtitleColorSheet
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.navigation.bottomBarClearance
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.data.model.BufferPreset
import com.namaplay.app.data.model.EnglishFontType
import com.namaplay.app.data.model.FontType
import com.namaplay.app.data.model.SubtitleEncoding
import com.namaplay.app.data.model.SubtitlePreset
import com.namaplay.app.data.model.SubtitleSettings
import com.namaplay.app.data.model.VideoPlayerSettings
import com.namaplay.app.ui.settings.PlayerSettingsViewModel
import com.namaplay.app.ui.theme.FontManager
import com.namaplay.app.ui.theme.NamaMotion
import com.namaplay.app.ui.theme.colorOptions
import com.namaplay.app.ui.theme.colorOptionNames
import com.namaplay.app.ui.theme.glassBorder
import com.namaplay.app.ui.theme.glassDialogColor
import com.namaplay.app.ui.theme.chromePillColor
import com.namaplay.app.ui.theme.glassFill
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.QUALITY_CAP_OPTIONS
import com.namaplay.app.utils.PlayerSettingsUiState
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.utils.formatPercentText
import com.namaplay.app.utils.formatPlaybackSpeed
import com.namaplay.app.utils.formatAudioDelaySeconds
import com.namaplay.app.utils.formatSubtitleDelaySeconds
import com.namaplay.app.utils.stepAudioDelayMs
import com.namaplay.app.utils.localizeDigits
import com.namaplay.app.utils.rememberAppFontSize
import kotlin.math.roundToInt
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Visibility
import com.namaplay.app.ui.theme.AppModalBottomSheet

/** Subtitle text size bounds shared with the in-player settings dialog. */
const val SUBTITLE_TEXT_SIZE_MIN = 10f
const val SUBTITLE_TEXT_SIZE_MAX = 60f
const val SUBTITLE_TEXT_SIZE_STEP = 1f

/** Subtitle outline thickness bounds (dp). 0 = no outline. See SubtitleSettings.outlineThicknessDp. */
const val SUBTITLE_OUTLINE_THICKNESS_MIN = 0f
const val SUBTITLE_OUTLINE_THICKNESS_MAX = 8f
const val SUBTITLE_OUTLINE_THICKNESS_STEP = 1f

/** Seek-time bounds for the double-tap / D-pad seek. */
private const val SEEK_MIN = 5
private const val SEEK_MAX = 60
private const val SEEK_STEP = 1

/** Subtitle vertical-offset bounds (dp) and the stepper step for its row. */
private const val SUBTITLE_VERTICAL_OFFSET_MIN = -100
private const val SUBTITLE_VERTICAL_OFFSET_MAX = 100
private const val SUBTITLE_VERTICAL_OFFSET_STEP = 1

/**
 * Full-page Video player & subtitle settings.
 *
 * Uses +/- steppers instead of sliders so it can be adjusted precisely
 * with an Android TV remote, and shows a live subtitle preview so the
 * chosen size/colour is immediately visible.
 */
@Composable
fun PlayerSettingsScreen(navController: NavController?) {
    val context = LocalContext.current
    val language = LanguageUtils.getSavedLanguage(context)
    var subtitleSettings by remember { mutableStateOf(StorageUtils.loadSubtitleSettings(context)) }
    var showTextColorPicker by remember { mutableStateOf(false) }
    var showBackgroundColorPicker by remember { mutableStateOf(false) }
    var showOutlineColorPicker by remember { mutableStateOf(false) }
    var showTextColorSheet by remember { mutableStateOf(false) }
    var showBackgroundColorSheet by remember { mutableStateOf(false) }
    var showOutlineColorSheet by remember { mutableStateOf(false) }
    var showProgressColorPicker by remember { mutableStateOf(false) }
    var showProgressColorSheet by remember { mutableStateOf(false) }
    var showPersianFontSheet by remember { mutableStateOf(false) }
    var showEnglishFontSheet by remember { mutableStateOf(false) }
    // App font, only as the fallback when no dedicated subtitle font is
    // set (see SubtitleSettings.subtitleFontType); re-read on entry.
    val fontSettings = remember { StorageUtils.loadFontSettings(context) }
    val playerViewModel: PlayerSettingsViewModel = viewModel()
    val playerSettings = playerViewModel.settings
    // Round 58, item 11: expanded/collapsed state of the Buffer &
    // network section below. Round 84, item 3: in-memory only and
    // closed on entry (a Settings-search result for the buffer
    // section expands it before navigating here), and leaving this
    // screen closes it again.
    DisposableEffect(Unit) {
        onDispose { PlayerSettingsUiState.resetBufferSectionExpanded() }
    }
    val bufferSectionExpanded = PlayerSettingsUiState.bufferSectionExpanded.value
    // Name of the chosen preset, shown under the section header while
    // the section is collapsed so the current choice stays visible.
    val selectedBufferPresetNameRes = when (playerSettings.bufferPreset) {
        BufferPreset.DEFAULT -> R.string.buffer_preset_default_name
        BufferPreset.BALANCED -> R.string.buffer_preset_balanced_name
        BufferPreset.WEAK -> R.string.buffer_preset_weak_name
        BufferPreset.DATA_SAVING -> R.string.buffer_preset_data_saving_name
        BufferPreset.HIGH_SPEED -> R.string.buffer_preset_high_speed_name
        BufferPreset.FREQUENT_SEEKING -> R.string.buffer_preset_frequent_seeking_name
    }
    // Colour presets offered in the subtitle colour sheets (round 27):
    // the same swatches the section used to show inline, now in a sheet
    // with a transparency slider. Labels are spoken names for the sheet.
    val textColorChoices = listOf(
        SubtitleColorChoice(Color.Yellow.toArgb(), stringResource(R.string.color_yellow)),
        SubtitleColorChoice(Color.White.toArgb(), stringResource(R.string.color_white)),
        SubtitleColorChoice(Color.Black.toArgb(), stringResource(R.string.color_black)),
        SubtitleColorChoice(Color.Red.toArgb(), stringResource(R.string.color_red)),
        SubtitleColorChoice(Color.Blue.toArgb(), stringResource(R.string.color_blue)),
        SubtitleColorChoice(Color.Green.toArgb(), stringResource(R.string.color_green)),
        SubtitleColorChoice(Color.Cyan.toArgb(), stringResource(R.string.color_cyan))
    )
    val glassBackground = Color.Black.copy(alpha = 0.5f)
    val backgroundColorChoices = listOf(
        SubtitleColorChoice(
            Color.Transparent.toArgb(), stringResource(R.string.color_empty),
            showEmptyIndicator = true
        ),
        SubtitleColorChoice(glassBackground.toArgb(), stringResource(R.string.color_glass)),
        SubtitleColorChoice(Color.Black.toArgb(), stringResource(R.string.color_black)),
        SubtitleColorChoice(Color.White.toArgb(), stringResource(R.string.color_white)),
        SubtitleColorChoice(Color.Red.toArgb(), stringResource(R.string.color_red)),
        SubtitleColorChoice(Color.Blue.toArgb(), stringResource(R.string.color_blue))
    )
    val outlineColorChoices = listOf(
        SubtitleColorChoice(Color.Black.toArgb(), stringResource(R.string.color_black)),
        SubtitleColorChoice(Color.White.toArgb(), stringResource(R.string.color_white)),
        SubtitleColorChoice(Color.Yellow.toArgb(), stringResource(R.string.color_yellow)),
        SubtitleColorChoice(Color.Red.toArgb(), stringResource(R.string.color_red)),
        SubtitleColorChoice(Color.Blue.toArgb(), stringResource(R.string.color_blue)),
        SubtitleColorChoice(Color.Green.toArgb(), stringResource(R.string.color_green)),
        SubtitleColorChoice(Color.Cyan.toArgb(), stringResource(R.string.color_cyan))
    )
    // Progress-bar colour choices for the sheet (round 30): the same 10
    // palette colours the section used to show inline, plus the Default
    // swatch (the app's #FF6650A4 bar colour, which is not in the
    // palette). No transparency slider: the progress colour is stored
    // as an opaque ARGB value, like the theme colours.
    val progressColorChoices = listOf(
        SubtitleColorChoice(
            VideoPlayerSettings.DEFAULT_PROGRESS_COLOR,
            stringResource(R.string.theme_use_default_color)
        )
    ) + colorOptions.withIndex().map { (index, color) ->
        SubtitleColorChoice(color.toArgb(), stringResource(colorOptionNames[index]))
    }
    // Spoken name of the current bar colour, shown in the tap row.
    val progressColorName = when (playerSettings.progressColor) {
        VideoPlayerSettings.DEFAULT_PROGRESS_COLOR ->
            stringResource(R.string.theme_use_default_color)
        else -> {
            val paletteIndex = colorOptions.indexOfFirst {
                it.toArgb() == playerSettings.progressColor
            }
            if (paletteIndex >= 0) stringResource(colorOptionNames[paletteIndex])
            else stringResource(R.string.color_custom)
        }
    }

    // Round 119: the subtitle-controls lock works in app
    // settings too, not only in the player panel. While locked,
    // every subtitle control below is disabled (preset, size,
    // offset, colours, outline, delay, encoding, fonts) and
    // this guard refuses the write itself, so a sheet opened
    // before locking can never sneak a change through. Only
    // the lock toggle itself stays usable.
    val subtitleLocked = playerSettings.subtitleControlsLocked

    fun updateSubtitle(newSettings: SubtitleSettings) {
        if (subtitleLocked) return
        subtitleSettings = newSettings
        StorageUtils.saveSubtitleSettings(context, newSettings)
    }

    fun updatePlayer(newSettings: VideoPlayerSettings) {
        playerViewModel.update(newSettings)
    }

    SettingsSubPage(
        title = stringResource(R.string.video_player_settings),
        navController = navController,
        icon = Icons.Default.Subtitles
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                // Round 54, item 1: + navigation-bar clearance inside
                // the scroll (see bottomBarClearance).
                .padding(start = 16.dp, end = 16.dp, bottom = bottomBarClearance())
        ) {
            SettingsToggleCard(
                icon = Icons.Default.SkipNext,
                title = stringResource(R.string.autoplay_next_episode),
                summary = stringResource(R.string.autoplay_next_episode_desc),
                checked = playerSettings.autoplayNextEpisode,
                focusKey = "player-autoplay-next",
                onToggle = {
                    updatePlayer(playerSettings.copy(
                        autoplayNextEpisode = !playerSettings.autoplayNextEpisode))
                }
            )
            Spacer(modifier = Modifier.height(12.dp))
            // Repeat-one, mirrored from the in-player panel: same
            // VideoPlayerSettings.repeatOneEnabled field.
            SettingsToggleCard(
                icon = Icons.Default.Repeat,
                title = stringResource(R.string.player_repeat_one),
                summary = stringResource(R.string.player_repeat_one_hint),
                checked = playerSettings.repeatOneEnabled,
                focusKey = "player-repeat-one",
                onToggle = {
                    updatePlayer(playerSettings.copy(
                        repeatOneEnabled = !playerSettings.repeatOneEnabled))
                }
            )
            Spacer(modifier = Modifier.height(12.dp))
            // Resume from last position, mirrored from the
            // in-player panel: same field, default on.
            SettingsToggleCard(
                icon = Icons.Default.History,
                title = stringResource(R.string.resume_from_last_position),
                summary = stringResource(
                    R.string.resume_from_last_position_desc
                ),
                checked = playerSettings.resumeFromLastPosition,
                focusKey = "player-resume-last-position",
                onToggle = {
                    updatePlayer(playerSettings.copy(
                        resumeFromLastPosition =
                            !playerSettings.resumeFromLastPosition))
                }
            )
            Spacer(modifier = Modifier.height(28.dp))

            // ---------- Buffer & network (round 24, cards in round 30) ----------
            // One selectable card per buffer preset: name + short
            // description, with the advantage and drawback as two small
            // muted lines and a check on the selected card — same 6
            // presets, same texts, same selection model, no radio-list
            // look. The choice is saved in VideoPlayerSettings and the
            // player builds its DefaultLoadControl from it, so it
            // genuinely changes buffering from the next video played
            // (see the hint below).
            // Round 58, item 11: the section is collapsible, like the
            // «نوار پایین» card in Settings -> Advanced — header row
            // (title + chevron) always shows, tapping it expands or
            // collapses the preset cards and hint below with an
            // animation. Nothing is removed; collapsed, the chosen
            // preset's name shows under the title. Round 84, item 3:
            // closed on entry, resets when this screen is left.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .tvFocusItem("player-buffer-header")
                    .tvFocusBorder(RoundedCornerShape(8.dp))
                    .clickable {
                        PlayerSettingsUiState.updateBufferSectionExpanded(
                            context, !bufferSectionExpanded
                        )
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    // Same style SettingsSectionTitle gave this title
                    // before, so the expanded page looks unchanged
                    // apart from the chevron.
                    Text(
                        text = stringResource(R.string.buffer_preset_section),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (!bufferSectionExpanded) {
                        Text(
                            text = stringResource(selectedBufferPresetNameRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = if (bufferSectionExpanded)
                        Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
            }
            AnimatedVisibility(
                visible = bufferSectionExpanded,
                // Round 61, item 2: was the library default
                // (300ms expand+fade both ways) — the slowest
                // toggle in Settings. Shared tokens now.
                // Round 63: spring-driven expand/shrink
                // (ζ 0.95, k 850 in / k 1150 out).
                enter = expandVertically(NamaMotion.expandSpring()) +
                    fadeIn(NamaMotion.enter(), initialAlpha = 0.85f),
                exit = shrinkVertically(NamaMotion.shrinkSpring()) +
                    fadeOut(NamaMotion.exit())
            ) {
                Column {
                    // The 8dp the old section title kept below itself.
                    Spacer(modifier = Modifier.height(8.dp))
                    BufferPreset.entries.forEach { preset ->
                        val nameRes = when (preset) {
                            BufferPreset.DEFAULT -> R.string.buffer_preset_default_name
                            BufferPreset.BALANCED -> R.string.buffer_preset_balanced_name
                            BufferPreset.WEAK -> R.string.buffer_preset_weak_name
                            BufferPreset.DATA_SAVING -> R.string.buffer_preset_data_saving_name
                            BufferPreset.HIGH_SPEED -> R.string.buffer_preset_high_speed_name
                            BufferPreset.FREQUENT_SEEKING -> R.string.buffer_preset_frequent_seeking_name
                        }
                        val descriptionRes = when (preset) {
                            BufferPreset.DEFAULT -> R.string.buffer_preset_default_desc
                            BufferPreset.BALANCED -> R.string.buffer_preset_balanced_desc
                            BufferPreset.WEAK -> R.string.buffer_preset_weak_desc
                            BufferPreset.DATA_SAVING -> R.string.buffer_preset_data_saving_desc
                            BufferPreset.HIGH_SPEED -> R.string.buffer_preset_high_speed_desc
                            BufferPreset.FREQUENT_SEEKING -> R.string.buffer_preset_frequent_seeking_desc
                        }
                        val proRes = when (preset) {
                            BufferPreset.DEFAULT -> R.string.buffer_preset_default_pro
                            BufferPreset.BALANCED -> R.string.buffer_preset_balanced_pro
                            BufferPreset.WEAK -> R.string.buffer_preset_weak_pro
                            BufferPreset.DATA_SAVING -> R.string.buffer_preset_data_saving_pro
                            BufferPreset.HIGH_SPEED -> R.string.buffer_preset_high_speed_pro
                            BufferPreset.FREQUENT_SEEKING -> R.string.buffer_preset_frequent_seeking_pro
                        }
                        val conRes = when (preset) {
                            BufferPreset.DEFAULT -> R.string.buffer_preset_default_con
                            BufferPreset.BALANCED -> R.string.buffer_preset_balanced_con
                            BufferPreset.WEAK -> R.string.buffer_preset_weak_con
                            BufferPreset.DATA_SAVING -> R.string.buffer_preset_data_saving_con
                            BufferPreset.HIGH_SPEED -> R.string.buffer_preset_high_speed_con
                            BufferPreset.FREQUENT_SEEKING -> R.string.buffer_preset_frequent_seeking_con
                        }
                        BufferPresetCard(
                            name = stringResource(nameRes),
                            description = stringResource(descriptionRes),
                            pro = stringResource(proRes),
                            con = stringResource(conRes),
                            isSelected = playerSettings.bufferPreset == preset,
                            onSelect = { updatePlayer(playerSettings.copy(bufferPreset = preset)) },
                            focusKey = "player-buffer-preset-${preset.name}"
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Text(
                        text = stringResource(R.string.buffer_preset_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // ---------- Adaptive quality cap ----------
            // Mirrored from the in-player panel's Quality tab: same
            // VideoPlayerSettings.adaptiveQualityCapHeight field and
            // the same QUALITY_CAP_OPTIONS (0 = Auto, no cap).
            SettingsSectionTitle(
                stringResource(R.string.player_quality_cap),
                Icons.Default.HighQuality
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QUALITY_CAP_OPTIONS.forEach { capHeight ->
                    SettingsChoiceChip(
                        label = if (capHeight == 0) {
                            stringResource(R.string.player_quality_cap_auto)
                        } else {
                            "${capHeight}p".localizeDigits(language)
                        },
                        selected =
                            playerSettings.adaptiveQualityCapHeight == capHeight,
                        modifier = Modifier.weight(1f).tvFocusItem(
                            "player-quality-cap-$capHeight"
                        )
                    ) {
                        updatePlayer(playerSettings.copy(
                            adaptiveQualityCapHeight = capHeight))
                    }
                }
            }
            Text(
                text = stringResource(R.string.player_quality_cap_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )

            Spacer(modifier = Modifier.height(28.dp))

            // ---------- Video decoding ----------
            // Moved here from Settings -> Advanced: decoding is a
            // video-player choice, beside the quality cap above,
            // not a server/downloads one. Same
            // VideoPlayerSettings.preferSoftwareDecoder field the
            // in-player panel's Quality tab writes, so the two
            // surfaces are one setting (and one backup field).
            SettingsSectionTitle(
                stringResource(R.string.player_decoder),
                Icons.Default.Memory
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SettingsChoiceChip(
                    label = stringResource(
                        R.string.player_decoder_hardware
                    ),
                    selected = !playerSettings.preferSoftwareDecoder,
                    modifier = Modifier.weight(1f).tvFocusItem(
                        "player-decoder-hardware"
                    )
                ) {
                    updatePlayer(playerSettings.copy(
                        preferSoftwareDecoder = false))
                }
                SettingsChoiceChip(
                    label = stringResource(
                        R.string.player_decoder_software
                    ),
                    selected = playerSettings.preferSoftwareDecoder,
                    modifier = Modifier.weight(1f).tvFocusItem(
                        "player-decoder-software"
                    )
                ) {
                    updatePlayer(playerSettings.copy(
                        preferSoftwareDecoder = true))
                }
            }
            Text(
                text = stringResource(R.string.player_decoder_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )

            Spacer(modifier = Modifier.height(28.dp))

            // ---------- Seek time ----------
            SettingsSectionTitle(stringResource(R.string.player_seek_section), Icons.Default.FastForward)
            SettingsStepperRow(
                // Round 71, item 4: plain label — the value lives
                // only in the stepper pill (was shown twice).
                label = stringResource(R.string.seek_time),
                valueText = "${playerSettings.seekTimeSeconds}s".localizeDigits(language),
                focusKey = "player-seek-step",
                canDecrease = playerSettings.seekTimeSeconds > SEEK_MIN,
                canIncrease = playerSettings.seekTimeSeconds < SEEK_MAX,
                onDecrease = {
                    updatePlayer(
                        playerSettings.copy(
                            seekTimeSeconds = (playerSettings.seekTimeSeconds - SEEK_STEP)
                                .coerceIn(SEEK_MIN, SEEK_MAX),
                            quickSeekSeconds = (playerSettings.seekTimeSeconds - SEEK_STEP)
                                .coerceIn(SEEK_MIN, SEEK_MAX)
                        )
                    )
                },
                onIncrease = {
                    updatePlayer(
                        playerSettings.copy(
                            seekTimeSeconds = (playerSettings.seekTimeSeconds + SEEK_STEP)
                                .coerceIn(SEEK_MIN, SEEK_MAX),
                            quickSeekSeconds = (playerSettings.seekTimeSeconds + SEEK_STEP)
                                .coerceIn(SEEK_MIN, SEEK_MAX)
                        )
                    )
                }
            )

            Spacer(modifier = Modifier.height(28.dp))

            // ---------- Player controls (round 113, item 5) ----------
            // Mirrored from the in-player panel: same
            // VideoPlayerSettings fields, same ranges/steps, so a
            // change here and a change in the player are one
            // setting. Session-only panel items (speed, sleep
            // timer, track/episode choice, uploaded subtitle) have
            // no persisted pref and stay in the player.
            SettingsSectionTitle(
                stringResource(R.string.player_controls_section),
                Icons.Default.Tune
            )
            SettingsToggleCard(
                icon = Icons.Default.FastForward,
                title = stringResource(R.string.player_quick_seek),
                summary = stringResource(R.string.player_quick_seek_desc),
                checked = playerSettings.quickSeekEnabled,
                focusKey = "player-quick-seek",
                onToggle = {
                    updatePlayer(playerSettings.copy(
                        quickSeekEnabled = !playerSettings.quickSeekEnabled))
                }
            )
            // Round 119: no duplicate "quick seek time" stepper
            // here either — the seek-time stepper above is the
            // one amount (it writes both stored fields).
            Spacer(modifier = Modifier.height(12.dp))
            // Mirrored from the player panel: same
            // quickSeekShowIcons field, so this toggle and the
            // in-player one are one setting.
            SettingsToggleCard(
                icon = Icons.Default.FastForward,
                title = stringResource(R.string.player_quick_seek_icons),
                summary = stringResource(R.string.player_quick_seek_icons_desc),
                checked = playerSettings.quickSeekShowIcons,
                focusKey = "player-quick-seek-icons",
                onToggle = {
                    updatePlayer(playerSettings.copy(
                        quickSeekShowIcons = !playerSettings.quickSeekShowIcons))
                }
            )
            Spacer(modifier = Modifier.height(20.dp))
            SettingsStepperRow(
                label = stringResource(R.string.player_controls_opacity),
                valueText = formatPercentText(
                    (playerSettings.controlsOpacity * 100).roundToInt(),
                    language
                ),
                focusKey = "player-controls-opacity-step",
                canDecrease = playerSettings.controlsOpacity >
                    VideoPlayerSettings.CONTROLS_OPACITY_MIN,
                canIncrease = playerSettings.controlsOpacity < 1f,
                onDecrease = {
                    updatePlayer(playerSettings.copy(
                        controlsOpacity = (playerSettings.controlsOpacity - 0.1f)
                            .coerceAtLeast(
                                VideoPlayerSettings.CONTROLS_OPACITY_MIN)))
                },
                onIncrease = {
                    updatePlayer(playerSettings.copy(
                        controlsOpacity = (playerSettings.controlsOpacity + 0.1f)
                            .coerceAtMost(1f)))
                }
            )
            Spacer(modifier = Modifier.height(20.dp))
            SettingsStepperRow(
                label = stringResource(R.string.player_long_press_speed),
                valueText = formatPlaybackSpeed(
                    playerSettings.longPressSpeed, language
                ),
                focusKey = "player-long-press-speed-step",
                canDecrease = playerSettings.longPressSpeed >
                    VideoPlayerSettings.LONG_PRESS_SPEED_MIN,
                canIncrease = playerSettings.longPressSpeed <
                    VideoPlayerSettings.LONG_PRESS_SPEED_MAX,
                onDecrease = {
                    updatePlayer(playerSettings.copy(
                        longPressSpeed = (playerSettings.longPressSpeed - 0.25f)
                            .coerceAtLeast(
                                VideoPlayerSettings.LONG_PRESS_SPEED_MIN)))
                },
                onIncrease = {
                    updatePlayer(playerSettings.copy(
                        longPressSpeed = (playerSettings.longPressSpeed + 0.25f)
                            .coerceAtMost(
                                VideoPlayerSettings.LONG_PRESS_SPEED_MAX)))
                }
            )
            Spacer(modifier = Modifier.height(12.dp))
            SettingsToggleCard(
                icon = Icons.Default.Subtitles,
                title = stringResource(R.string.player_subtitle_rise),
                summary = stringResource(R.string.player_subtitle_rise_desc),
                checked = playerSettings.subtitleRiseWithControls,
                focusKey = "player-subtitle-rise",
                onToggle = {
                    updatePlayer(playerSettings.copy(
                        subtitleRiseWithControls =
                            !playerSettings.subtitleRiseWithControls))
                }
            )
            Spacer(modifier = Modifier.height(12.dp))
            SettingsToggleCard(
                icon = Icons.Default.Lock,
                title = stringResource(R.string.player_pip_lock),
                summary = stringResource(R.string.player_pip_lock_desc),
                checked = playerSettings.pipLockEnabled,
                focusKey = "player-pip-lock",
                onToggle = {
                    updatePlayer(playerSettings.copy(
                        pipLockEnabled = !playerSettings.pipLockEnabled))
                }
            )

            Spacer(modifier = Modifier.height(28.dp))

            // ---------- Audio (round 113, item 5) ----------
            // Volume boost + night mode, mirrored from the panel's
            // audio tab (same VideoPlayerSettings fields).
            SettingsSectionTitle(
                stringResource(R.string.player_audio_section),
                Icons.Default.VolumeUp
            )
            SettingsStepperRow(
                label = stringResource(R.string.player_volume_boost),
                valueText = if (playerSettings.volumeBoostDb <= 0) {
                    stringResource(R.string.player_volume_boost_off)
                } else {
                    stringResource(
                        R.string.player_volume_boost_value,
                        playerSettings.volumeBoostDb
                    ).localizeDigits(language)
                },
                focusKey = "player-volume-boost-step",
                canDecrease = playerSettings.volumeBoostDb > 0,
                canIncrease = playerSettings.volumeBoostDb <
                    VideoPlayerSettings.VOLUME_BOOST_MAX_DB,
                onDecrease = {
                    updatePlayer(playerSettings.copy(
                        volumeBoostDb = (playerSettings.volumeBoostDb - 1)
                            .coerceAtLeast(0)))
                },
                onIncrease = {
                    updatePlayer(playerSettings.copy(
                        volumeBoostDb = (playerSettings.volumeBoostDb + 1)
                            .coerceAtMost(
                                VideoPlayerSettings.VOLUME_BOOST_MAX_DB)))
                }
            )
            Spacer(modifier = Modifier.height(12.dp))
            SettingsToggleCard(
                icon = Icons.Default.DarkMode,
                title = stringResource(R.string.player_night_mode),
                summary = stringResource(R.string.player_night_mode_desc),
                checked = playerSettings.nightMode,
                focusKey = "player-night-mode",
                onToggle = {
                    updatePlayer(playerSettings.copy(
                        nightMode = !playerSettings.nightMode))
                }
            )
            Spacer(modifier = Modifier.height(12.dp))
            // Audio delay, mirrored from the panel's Audio tab: same
            // VideoPlayerSettings.audioDelayMs field, 250ms steps
            // over -10000..10000 via stepAudioDelayMs, exactly like
            // the subtitle-delay stepper below.
            SettingsStepperRow(
                label = stringResource(R.string.player_audio_delay),
                valueText = stringResource(
                    R.string.player_subtitle_delay_value,
                    formatAudioDelaySeconds(playerSettings.audioDelayMs)
                ).localizeDigits(language),
                focusKey = "player-audio-delay-step",
                canDecrease = playerSettings.audioDelayMs > -10_000,
                canIncrease = playerSettings.audioDelayMs < 10_000,
                onDecrease = {
                    updatePlayer(playerSettings.copy(
                        audioDelayMs = stepAudioDelayMs(
                            playerSettings.audioDelayMs, -1)))
                },
                onIncrease = {
                    updatePlayer(playerSettings.copy(
                        audioDelayMs = stepAudioDelayMs(
                            playerSettings.audioDelayMs, 1)))
                }
            )
            Text(
                text = stringResource(R.string.player_audio_delay_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (playerSettings.audioDelayMs != 0) {
                TextButton(
                    onClick = {
                        updatePlayer(playerSettings.copy(audioDelayMs = 0))
                    },
                    modifier = Modifier.tvFocusItem("player-audio-delay-reset")
                        .tvFocusBorder(CircleShape)
                ) {
                    Text(stringResource(R.string.reset))
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // ---------- Normal progress bar color (round 30) ----------
            // One tap row like the subtitle colour rows: label + current
            // colour name on the left, the colour as a circle plus a
            // chevron on the right. Tapping opens the shared colour-grid
            // sheet (same 10 palette colours + the Default swatch, custom
            // colour inside the sheet); the stored value, the reset
            // button and the preview below are unchanged.
            SettingsSectionTitle(stringResource(R.string.progress_color), Icons.Default.Palette)
            SubtitleColorRow(
                label = stringResource(R.string.progress_color),
                valueText = progressColorName,
                colorArgb = playerSettings.progressColor,
                onClick = { showProgressColorSheet = true },
                focusKey = "player-progress-color-row"
            )
            TextButton(onClick = playerViewModel::resetProgressBar,
                modifier = Modifier.tvFocusItem("player-progress-reset").tvFocusBorder(CircleShape)) {
                Text(stringResource(R.string.reset_progress_settings))
            }
            SettingsSectionTitle(stringResource(R.string.progress_preview), Icons.Default.Visibility)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .previewPanelBackground()
                    .padding(horizontal = 12.dp)
            ) {
                PlayerSeekBar(
                    positionMs = 35_000L,
                    bufferedPositionMs = 68_000L,
                    durationMs = 100_000L,
                    color = Color(playerSettings.progressColor),
                    onSeekStart = {},
                    onSeekPreview = {},
                    onSeekTo = {},
                    onSeekFinished = {},
                    enabled = false
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            // ---------- Subtitle settings (round 27 redesign) ----------
            // Preview first: the sample line renders in the chosen font
            // and colours at the real subtitle size, so every row below
            // shows its effect immediately. One row per setting follows:
            // steppers for size and vertical offset, one tap row per
            // colour opening a colour-grid + transparency sheet.
            SettingsSectionTitle(stringResource(R.string.subtitle_settings), Icons.Default.Subtitles)
            // The preview renders in the chosen subtitle font (or the app
            // font when "Follow app font" is set), at the real subtitle
            // size — the same resolution the player uses.
            val subtitlePreviewFontFamily =
                FontManager.loadFontFamily(context, subtitleSettings, fontSettings, language)
                    ?: FontFamily.Default
            // The outline shows with or without a background, matching
            // the real player (SubtitleOverlay draws both together).
            val previewShowOutline =
                subtitleSettings.clampedOutlineThicknessDp > 0f
            // Same mapping as the player overlay, so the preview shows
            // exactly the thickness playback will draw (round 76).
            val previewStrokeWidth =
                subtitleSettings.outlineStrokeWidthPx(LocalDensity.current.density)
            val previewStrokeInset =
                (subtitleSettings.clampedOutlineThicknessDp / 2f).dp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .previewPanelBackground()
                    .padding(vertical = 24.dp, horizontal = 12.dp),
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
                    if (previewShowOutline) {
                        Text(
                            text = stringResource(R.string.subtitle_preview_text),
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
                        text = stringResource(R.string.subtitle_preview_text),
                        modifier = Modifier.padding(previewStrokeInset),
                        color = Color(subtitleSettings.effectiveTextColor),
                        // Preview must show the real subtitle size (see outline Text above).
                        fontSize = (subtitleSettings.textSize / rememberAppFontSize().value.scale).sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = subtitlePreviewFontFamily
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.subtitle_size_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(20.dp))

            // ---------- Subtitle look preset (round 113, item 5) ----------
            // Mirrored from the panel: applying a preset writes the
            // ordinary SubtitleSettings style fields (preview above
            // updates at once); the chip stays lit while the current
            // style still matches that preset.
            Text(
                text = stringResource(R.string.player_subtitle_preset),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SubtitlePreset.entries.forEach { preset ->
                    SettingsChoiceChip(
                        label = stringResource(
                            when (preset) {
                                SubtitlePreset.CLASSIC ->
                                    R.string.player_preset_classic
                                SubtitlePreset.CINEMA ->
                                    R.string.player_preset_cinema
                                SubtitlePreset.LARGE ->
                                    R.string.player_preset_large
                                SubtitlePreset.MINIMAL ->
                                    R.string.player_preset_minimal
                                SubtitlePreset.HIGH_CONTRAST ->
                                    R.string.player_preset_high_contrast
                            }
                        ),
                        selected = preset.matches(subtitleSettings),
                        enabled = !subtitleLocked,
                        modifier = Modifier.weight(1f).tvFocusItem(
                            "subtitle-preset-${preset.name}"
                        )
                    ) {
                        updateSubtitle(preset.applyTo(subtitleSettings))
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // ---------- Subtitle size ----------
            SettingsStepperRow(
                // Round 71, item 4: plain label — the value lives
                // only in the stepper pill (was shown twice).
                label = stringResource(R.string.subtitle_text_size),
                valueText = "${subtitleSettings.textSize.toInt()} sp".localizeDigits(language),
                focusKey = "subtitle-size-step",
                canDecrease = !subtitleLocked &&
                    subtitleSettings.textSize > SUBTITLE_TEXT_SIZE_MIN,
                canIncrease = !subtitleLocked &&
                    subtitleSettings.textSize < SUBTITLE_TEXT_SIZE_MAX,
                onDecrease = {
                    updateSubtitle(
                        subtitleSettings.copy(
                            textSize = (subtitleSettings.textSize - SUBTITLE_TEXT_SIZE_STEP)
                                .coerceIn(SUBTITLE_TEXT_SIZE_MIN, SUBTITLE_TEXT_SIZE_MAX)
                        )
                    )
                },
                onIncrease = {
                    updateSubtitle(
                        subtitleSettings.copy(
                            textSize = (subtitleSettings.textSize + SUBTITLE_TEXT_SIZE_STEP)
                                .coerceIn(SUBTITLE_TEXT_SIZE_MIN, SUBTITLE_TEXT_SIZE_MAX)
                        )
                    )
                }
            )

            Spacer(modifier = Modifier.height(20.dp))

            // ---------- Subtitle vertical offset (positive moves the subtitles up) ----------
            // A stepper in 1 dp steps instead of the old slider, so a TV
            // remote can adjust it precisely (round 28: back to 1 dp
            // from the round-27 5 dp steps).
            SettingsStepperRow(
                label = stringResource(R.string.subtitle_vertical_offset),
                valueText = stringResource(
                    R.string.subtitle_vertical_offset_value,
                    subtitleSettings.verticalOffsetDp
                ).localizeDigits(language),
                focusKey = "subtitle-offset-step",
                canDecrease = !subtitleLocked &&
                    subtitleSettings.verticalOffsetDp > SUBTITLE_VERTICAL_OFFSET_MIN,
                canIncrease = !subtitleLocked &&
                    subtitleSettings.verticalOffsetDp < SUBTITLE_VERTICAL_OFFSET_MAX,
                onDecrease = {
                    updateSubtitle(
                        subtitleSettings.copy(
                            verticalOffsetDp = (subtitleSettings.verticalOffsetDp - SUBTITLE_VERTICAL_OFFSET_STEP)
                                .coerceIn(SUBTITLE_VERTICAL_OFFSET_MIN, SUBTITLE_VERTICAL_OFFSET_MAX)
                        )
                    )
                },
                onIncrease = {
                    updateSubtitle(
                        subtitleSettings.copy(
                            verticalOffsetDp = (subtitleSettings.verticalOffsetDp + SUBTITLE_VERTICAL_OFFSET_STEP)
                                .coerceIn(SUBTITLE_VERTICAL_OFFSET_MIN, SUBTITLE_VERTICAL_OFFSET_MAX)
                        )
                    )
                }
            )

            Spacer(modifier = Modifier.height(20.dp))

            // ---------- Subtitle text colour ----------
            // One tap row: the current colour as a circle on the right.
            // Tapping opens the colour grid + transparency sheet; the
            // full hex/RGB picker is reached from inside that sheet.
            SubtitleColorRow(
                label = stringResource(R.string.subtitle_text_color),
                colorArgb = subtitleSettings.textColor,
                onClick = { showTextColorSheet = true },
                enabled = !subtitleLocked,
                focusKey = "subtitle-text-color-row"
            )

            Spacer(modifier = Modifier.height(12.dp))

            // ---------- Subtitle background colour ----------
            SubtitleColorRow(
                label = stringResource(R.string.subtitle_background_color),
                colorArgb = subtitleSettings.borderColor,
                onClick = { showBackgroundColorSheet = true },
                enabled = !subtitleLocked,
                focusKey = "subtitle-background-color-row"
            )

            Spacer(modifier = Modifier.height(12.dp))

            // ---------- Subtitle outline colour (drawn with or without a background) ----------
            SubtitleColorRow(
                label = stringResource(R.string.subtitle_outline_color),
                colorArgb = subtitleSettings.outlineColor,
                onClick = { showOutlineColorSheet = true },
                enabled = !subtitleLocked,
                focusKey = "subtitle-outline-color-row"
            )

            Spacer(modifier = Modifier.height(20.dp))

            // ---------- Subtitle outline thickness (0 = no outline) ----------
            // The stepper stores 0..8 dp in 1 dp steps; the player
            // overlay and the preview above both draw the exact value
            // (round 76).
            SettingsStepperRow(
                label = stringResource(R.string.subtitle_outline_thickness),
                valueText = stringResource(
                    R.string.subtitle_outline_thickness_value,
                    subtitleSettings.outlineThicknessDp.roundToInt()
                ).localizeDigits(language),
                focusKey = "subtitle-outline-thickness-step",
                canDecrease = !subtitleLocked &&
                    subtitleSettings.outlineThicknessDp > SUBTITLE_OUTLINE_THICKNESS_MIN,
                canIncrease = !subtitleLocked &&
                    subtitleSettings.outlineThicknessDp < SUBTITLE_OUTLINE_THICKNESS_MAX,
                onDecrease = {
                    updateSubtitle(
                        subtitleSettings.copy(
                            outlineThicknessDp = (subtitleSettings.outlineThicknessDp - SUBTITLE_OUTLINE_THICKNESS_STEP)
                                .coerceIn(SUBTITLE_OUTLINE_THICKNESS_MIN, SUBTITLE_OUTLINE_THICKNESS_MAX)
                        )
                    )
                },
                onIncrease = {
                    updateSubtitle(
                        subtitleSettings.copy(
                            outlineThicknessDp = (subtitleSettings.outlineThicknessDp + SUBTITLE_OUTLINE_THICKNESS_STEP)
                                .coerceIn(SUBTITLE_OUTLINE_THICKNESS_MIN, SUBTITLE_OUTLINE_THICKNESS_MAX)
                        )
                    )
                }
            )
            Text(
                text = stringResource(R.string.subtitle_outline_thickness_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(20.dp))

            // ---------- Subtitle delay / encoding / lock ----------
            // Round 113, item 5: mirrored from the panel's subtitle
            // tab — same SubtitleSettings.delayMs / encoding and
            // VideoPlayerSettings.subtitleControlsLocked, same
            // step and bounds.
            SettingsStepperRow(
                label = stringResource(R.string.player_subtitle_delay),
                valueText = stringResource(
                    R.string.player_subtitle_delay_value,
                    formatSubtitleDelaySeconds(subtitleSettings.delayMs)
                ).localizeDigits(language),
                focusKey = "subtitle-delay-step",
                canDecrease = !subtitleLocked &&
                    subtitleSettings.delayMs >
                    SubtitleSettings.DELAY_MIN_MS,
                canIncrease = !subtitleLocked &&
                    subtitleSettings.delayMs <
                    SubtitleSettings.DELAY_MAX_MS,
                onDecrease = {
                    updateSubtitle(subtitleSettings.copy(
                        delayMs = (subtitleSettings.delayMs -
                            SubtitleSettings.DELAY_STEP_MS)
                            .coerceAtLeast(SubtitleSettings.DELAY_MIN_MS)))
                },
                onIncrease = {
                    updateSubtitle(subtitleSettings.copy(
                        delayMs = (subtitleSettings.delayMs +
                            SubtitleSettings.DELAY_STEP_MS)
                            .coerceAtMost(SubtitleSettings.DELAY_MAX_MS)))
                }
            )
            Text(
                text = stringResource(R.string.player_subtitle_delay_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (subtitleSettings.delayMs != 0) {
                TextButton(
                    onClick = {
                        updateSubtitle(subtitleSettings.copy(delayMs = 0))
                    },
                    enabled = !subtitleLocked,
                    modifier = Modifier.tvFocusItem("subtitle-delay-reset")
                        .tvFocusBorder(CircleShape)
                ) {
                    Text(stringResource(R.string.player_subtitle_sync_reset))
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = stringResource(R.string.player_subtitle_encoding),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            SubtitleEncoding.entries.chunked(2).forEach { rowEncodings ->
            Row(
                modifier = Modifier.fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowEncodings.forEach { encoding ->
                    SettingsChoiceChip(
                        label = stringResource(
                            when (encoding) {
                                SubtitleEncoding.AUTO ->
                                    R.string.player_encoding_auto
                                SubtitleEncoding.UTF_8 ->
                                    R.string.player_encoding_utf8
                                SubtitleEncoding.WINDOWS_1256 ->
                                    R.string.player_encoding_1256
                                SubtitleEncoding.WINDOWS_1252 ->
                                    R.string.player_encoding_1252
                            }
                        ),
                        selected = subtitleSettings.encoding == encoding,
                        enabled = !subtitleLocked,
                        modifier = Modifier.weight(1f).tvFocusItem(
                            "subtitle-encoding-${encoding.name}"
                        )
                    ) {
                        updateSubtitle(
                            subtitleSettings.copy(encoding = encoding)
                        )
                    }
                }
            }
            }

            Spacer(modifier = Modifier.height(12.dp))

            SettingsToggleCard(
                icon = Icons.Default.Lock,
                title = stringResource(R.string.player_subtitle_lock),
                summary = stringResource(R.string.player_subtitle_lock_desc),
                checked = playerSettings.subtitleControlsLocked,
                focusKey = "player-subtitle-lock",
                onToggle = {
                    updatePlayer(playerSettings.copy(
                        subtitleControlsLocked =
                            !playerSettings.subtitleControlsLocked))
                }
            )

            // The three opacities (text / background / outline) now live in
            // their colour's sheet, on the transparency slider there —
            // same values, same storage, no separate rows here.
            Spacer(modifier = Modifier.height(24.dp))

            // ---------- Subtitle font (round 14, tap rows + sheets in round 30) ----------
            // Two independent choices, one per script, from the fonts
            // already bundled in the app (see FontManager / FontSettings
            // screen). "Follow app font" keeps the pre-round-14
            // behaviour: subtitles use the app UI font for that language.
            // One tap row per script shows the current font (name + sample
            // in that font) and opens a bottom sheet with every font,
            // each rendered in its own face with a check on the selected
            // one. Persisted in subtitle_settings.json via SubtitleSettings
            // (subtitleFontType / subtitleEnglishFontType) and applied to
            // real subtitles through CaptionStyleCompat's typeface
            // (VideoPlayerActivity) and to the preview above.
            SettingsSectionTitle(stringResource(R.string.subtitle_font), Icons.Default.TextFields)
            val subtitlePersianSample = stringResource(R.string.font_preview_fa)
            val subtitleEnglishSample = stringResource(R.string.font_preview_en)
            SubtitleFontRow(
                label = stringResource(R.string.font_persian_section),
                currentFontName = stringResource(when (subtitleSettings.subtitleFontType) {
                    FontType.DEFAULT -> R.string.subtitle_font_follow_app
                    FontType.VAZIRMATN -> R.string.font_vazirmatn
                    FontType.SAMIM -> R.string.font_samim
                    FontType.SHABNAM -> R.string.font_shabnam
                    FontType.SAHEL -> R.string.font_sahel
                    FontType.GANDOM -> R.string.font_gandom
                }),
                currentFontFamily = FontManager.loadFontFamily(context, subtitleSettings.subtitleFontType),
                sampleText = subtitlePersianSample,
                onClick = { showPersianFontSheet = true },
                enabled = !subtitleLocked,
                focusKey = "subtitle-font-fa-row"
            )

            Spacer(modifier = Modifier.height(12.dp))

            SubtitleFontRow(
                label = stringResource(R.string.font_english_section),
                currentFontName = stringResource(when (subtitleSettings.subtitleEnglishFontType) {
                    EnglishFontType.DEFAULT -> R.string.subtitle_font_follow_app
                    EnglishFontType.INTER -> R.string.font_inter
                    EnglishFontType.POPPINS -> R.string.font_poppins
                    EnglishFontType.MONTSERRAT -> R.string.font_montserrat
                    EnglishFontType.NUNITO -> R.string.font_nunito
                    EnglishFontType.LATO -> R.string.font_lato
                }),
                currentFontFamily = FontManager.loadFontFamily(context, subtitleSettings.subtitleEnglishFontType),
                sampleText = subtitleEnglishSample,
                onClick = { showEnglishFontSheet = true },
                enabled = !subtitleLocked,
                focusKey = "subtitle-font-en-row"
            )

            Spacer(modifier = Modifier.height(24.dp))

            Spacer(modifier = Modifier.height(32.dp))

            if (showProgressColorSheet) {
                ColorPickerSheet(
                    title = stringResource(R.string.progress_color),
                    colors = progressColorChoices,
                    selectedColor = playerSettings.progressColor,
                    onColorSelected = { updatePlayer(playerSettings.copy(progressColor = it)) },
                    onCustomColorClick = {
                        showProgressColorSheet = false
                        showProgressColorPicker = true
                    },
                    onDismiss = { showProgressColorSheet = false }
                )
            }
            if (showProgressColorPicker) {
                ColorPickerDialog(
                    initialColor = playerSettings.progressColor,
                    onDismiss = { showProgressColorPicker = false },
                    onColorSelected = { updatePlayer(playerSettings.copy(progressColor = it)) }
                )
            }
            if (showTextColorPicker) {
                ColorPickerDialog(
                    initialColor = subtitleSettings.textColor,
                    onDismiss = { showTextColorPicker = false },
                    onColorSelected = { updateSubtitle(subtitleSettings.copy(textColor = it)) }
                )
            }
            if (showBackgroundColorPicker) {
                ColorPickerDialog(
                    initialColor = subtitleSettings.borderColor,
                    onDismiss = { showBackgroundColorPicker = false },
                    onColorSelected = { updateSubtitle(subtitleSettings.copy(borderColor = it)) }
                )
            }
            if (showOutlineColorPicker) {
                ColorPickerDialog(
                    initialColor = subtitleSettings.outlineColor,
                    onDismiss = { showOutlineColorPicker = false },
                    onColorSelected = { updateSubtitle(subtitleSettings.copy(outlineColor = it)) }
                )
            }
            if (showTextColorSheet) {
                SubtitleColorSheet(
                    title = stringResource(R.string.subtitle_text_color),
                    colors = textColorChoices,
                    selectedColor = subtitleSettings.textColor,
                    onColorSelected = { updateSubtitle(subtitleSettings.copy(textColor = it)) },
                    opacity = subtitleSettings.textOpacity,
                    onOpacityChange = { updateSubtitle(subtitleSettings.copy(textOpacity = it)) },
                    onCustomColorClick = {
                        showTextColorSheet = false
                        showTextColorPicker = true
                    },
                    onDismiss = { showTextColorSheet = false }
                )
            }
            if (showBackgroundColorSheet) {
                SubtitleColorSheet(
                    title = stringResource(R.string.subtitle_background_color),
                    colors = backgroundColorChoices,
                    selectedColor = subtitleSettings.borderColor,
                    onColorSelected = { updateSubtitle(subtitleSettings.copy(borderColor = it)) },
                    opacity = subtitleSettings.backgroundOpacity,
                    onOpacityChange = { updateSubtitle(subtitleSettings.copy(backgroundOpacity = it)) },
                    onCustomColorClick = {
                        showBackgroundColorSheet = false
                        showBackgroundColorPicker = true
                    },
                    onDismiss = { showBackgroundColorSheet = false }
                )
            }
            if (showOutlineColorSheet) {
                SubtitleColorSheet(
                    title = stringResource(R.string.subtitle_outline_color),
                    colors = outlineColorChoices,
                    selectedColor = subtitleSettings.outlineColor,
                    onColorSelected = { updateSubtitle(subtitleSettings.copy(outlineColor = it)) },
                    opacity = subtitleSettings.outlineOpacity,
                    onOpacityChange = { updateSubtitle(subtitleSettings.copy(outlineOpacity = it)) },
                    onCustomColorClick = {
                        showOutlineColorSheet = false
                        showOutlineColorPicker = true
                    },
                    onDismiss = { showOutlineColorSheet = false }
                )
            }
            if (showPersianFontSheet) {
                SubtitleFontSheet(
                    title = stringResource(R.string.font_persian_section),
                    sampleText = subtitlePersianSample,
                    previewPersianText = subtitlePersianSample,
                    previewEnglishText = subtitleEnglishSample,
                    options = FontType.entries.map { type ->
                        FontSheetOption(
                            name = stringResource(when (type) {
                                FontType.DEFAULT -> R.string.subtitle_font_follow_app
                                FontType.VAZIRMATN -> R.string.font_vazirmatn
                                FontType.SAMIM -> R.string.font_samim
                                FontType.SHABNAM -> R.string.font_shabnam
                                FontType.SAHEL -> R.string.font_sahel
                                FontType.GANDOM -> R.string.font_gandom
                            }),
                            description = if (type == FontType.VAZIRMATN)
                                stringResource(R.string.font_vazirmatn_desc) else null,
                            fontFamily = FontManager.loadFontFamily(context, type),
                            isSelected = subtitleSettings.subtitleFontType == type,
                            onSelect = { updateSubtitle(subtitleSettings.copy(subtitleFontType = type)) }
                        )
                    },
                    onDismiss = { showPersianFontSheet = false }
                )
            }
            if (showEnglishFontSheet) {
                SubtitleFontSheet(
                    title = stringResource(R.string.font_english_section),
                    sampleText = subtitleEnglishSample,
                    previewPersianText = subtitlePersianSample,
                    previewEnglishText = subtitleEnglishSample,
                    options = EnglishFontType.entries
                        .filter { FontManager.isAvailable(context, it) }
                        .map { type ->
                            FontSheetOption(
                                name = stringResource(when (type) {
                                    EnglishFontType.DEFAULT -> R.string.subtitle_font_follow_app
                                    EnglishFontType.INTER -> R.string.font_inter
                                    EnglishFontType.POPPINS -> R.string.font_poppins
                                    EnglishFontType.MONTSERRAT -> R.string.font_montserrat
                                    EnglishFontType.NUNITO -> R.string.font_nunito
                                    EnglishFontType.LATO -> R.string.font_lato
                                }),
                                fontFamily = FontManager.loadFontFamily(context, type),
                                isSelected = subtitleSettings.subtitleEnglishFontType == type,
                                onSelect = { updateSubtitle(subtitleSettings.copy(subtitleEnglishFontType = type)) }
                            )
                        },
                    onDismiss = { showEnglishFontSheet = false }
                )
            }
        }
    }
}

/**
 * One subtitle colour setting as a single row: label on the left, the
 * current colour as a circle on the right. Tapping opens the colour
 * grid + transparency sheet for that colour.
 */
@Composable
private fun SubtitleColorRow(
    label: String,
    colorArgb: Int,
    onClick: () -> Unit,
    focusKey: String? = null,
    valueText: String? = null,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(SettingsRowShape)
            .background(chromePillColor())
            .then(if (focusKey != null) Modifier.tvFocusItem(focusKey) else Modifier)
            .tvFocusBorder(SettingsRowShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Round 76, item 8: label + value share a weighted column
        // (value under the label, like the toggle rows) instead
        // of competing for one line — «رنگ نوار پیشرفت» +
        // «استفاده از رنگ پیش‌فرض» ran together into the swatch
        // circle. Rows without a value look exactly as before.
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (valueText != null) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 1.dp)
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (colorArgb == Color.Transparent.toArgb())
                            Color.Gray.copy(alpha = 0.3f)
                        else Color(colorArgb)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (colorArgb == Color.Transparent.toArgb()) {
                    Text(
                        text = "—",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * One buffer preset as a selectable card (round 30): name + short
 * description, the advantage and drawback as two small muted lines,
 * and a check on the selected card. Same 6 presets, same texts and
 * same selection model as the old radio rows — only the layout
 * changed, so the dense radio-list look is gone.
 */
@Composable
private fun BufferPresetCard(
    name: String,
    description: String,
    pro: String,
    con: String,
    isSelected: Boolean,
    onSelect: () -> Unit,
    focusKey: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(SettingsRowShape)
            .background(
                if (isSelected)
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                else chromePillColor()
            )
            .then(if (focusKey != null) Modifier.tvFocusItem(focusKey) else Modifier)
            .tvFocusBorder(SettingsRowShape)
            .border(
                width = 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary
                else Color.Transparent,
                shape = SettingsRowShape
            )
            .clickable(onClick = onSelect)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (isSelected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
            Text(
                text = stringResource(R.string.buffer_preset_pro_label) + " " + pro,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
            Text(
                text = stringResource(R.string.buffer_preset_con_label) + " " + con,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

/**
 * One subtitle font setting as a single row: the script label on the
 * left, the current font (name + sample in that font) and a chevron on
 * the right. Tapping opens the font sheet for that script. Same row
 * language as [SubtitleColorRow].
 *
 * The font name + sample group is weight-constrained and both lines
 * are single-line ellipsised: the English sample ("NamaPlay — watch
 * movies & series") is wide enough that, unconstrained, the row's
 * intrinsic width exceeded the screen — in EN the font name ran off
 * the right edge and the sample's start ("N") was pushed off the
 * left edge, and in FA it overflowed the left edge the same way.
 * The chevron sits outside the shrinking column so it never clips.
 */
@Composable
private fun SubtitleFontRow(
    label: String,
    currentFontName: String,
    currentFontFamily: FontFamily?,
    sampleText: String,
    onClick: () -> Unit,
    focusKey: String? = null,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(SettingsRowShape)
            .background(chromePillColor())
            .then(if (focusKey != null) Modifier.tvFocusItem(focusKey) else Modifier)
            .tvFocusBorder(SettingsRowShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(end = 8.dp)
        )
        Row(
            modifier = Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f, fill = false),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = currentFontName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontFamily = currentFontFamily ?: FontFamily.Default,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = sampleText,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = currentFontFamily ?: FontFamily.Default,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** One font offered in a [SubtitleFontSheet]. */
private data class FontSheetOption(
    val name: String,
    val description: String? = null,
    val fontFamily: FontFamily?,
    val isSelected: Boolean,
    val onSelect: () -> Unit
)

/**
 * Bottom sheet for picking one subtitle font: every bundled font for
 * the script, each rendered in its own face with the sample line (and
 * the Vazirmatn note, where it applies), and a check on the selected
 * one. The choice applies live — the preview behind the sheet updates
 * — because onSelect saves immediately, like the colour sheets.
 * There was no existing font-picker sheet to reuse (fonts were inline
 * radio rows in this screen and in FontSettingsScreen), so this one
 * lives here, next to its only caller, and mirrors [ColorPickerSheet]
 * (glass dialog colour, drag handle, navigation-bars inset).
 *
 * Round 31 — a live preview panel sits at the top of the sheet,
 * outside the scrollable option list, so it never scrolls away: it
 * shows the Persian + English samples in the currently selected font
 * (with that font's name), and updates on every tap because it reads
 * the selected option from the same live state the rows write. The
 * user sees the result the moment they tap, without closing the
 * sheet or scrolling back up to the page preview. To pin the panel
 * the list is now a bounded scroll region (weight 1f), which needs
 * the 70% height cap — the same cap the app-font picker sheet
 * already has — where this sheet previously sized to its content.
 * The sheet stays open on selection, focus keys, close behaviour
 * and per-row samples are unchanged.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubtitleFontSheet(
    title: String,
    sampleText: String,
    previewPersianText: String,
    previewEnglishText: String,
    options: List<FontSheetOption>,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    // The selected option is derived from the same live state the rows
    // write (subtitleSettings), so this panel recomposes on every tap.
    val selectedOption = options.firstOrNull { it.isSelected }
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = glassDialogColor(),
        dragHandle = { BottomSheetDefaults.DragHandle() },
        contentWindowInsets = { WindowInsets.navigationBars }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.7f)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(16.dp))
            // Sticky live preview — outside the scrollable list below,
            // so it stays pinned at the top while options scroll under it.
            SubtitleFontSheetPreview(
                fontName = selectedOption?.name,
                family = selectedOption?.fontFamily,
                persianText = previewPersianText,
                englishText = previewEnglishText
            )
            Spacer(modifier = Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(SettingsRowShape)
                            .background(
                                if (option.isSelected)
                                    MaterialTheme.colorScheme.primary
                                        .copy(alpha = 0.10f)
                                else chromePillColor()
                            )
                            .tvFocusItem("subtitle-font-sheet-${option.name}")
                            .tvFocusBorder(SettingsRowShape)
                            .clickable(onClick = option.onSelect)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (option.isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontFamily = option.fontFamily ?: FontFamily.Default,
                                color = if (option.isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            )
                            if (option.description != null) {
                                Text(
                                    text = option.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = sampleText,
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = option.fontFamily ?: FontFamily.Default,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                        if (option.isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.close))
                }
            }
        }
    }
}

/**
 * Round 31 — live preview panel for a subtitle font picker sheet:
 * the selected font's name plus the Persian and English samples
 * rendered in that font (same samples as the page subtitle preview).
 * The panel is a plain composable; it is the caller that keeps it
 * outside the sheet's scrollable list, so it stays visible while
 * the option list scrolls. It shows the font face only — the real
 * subtitle size/colours/outline keep living in the page preview
 * behind the sheet, which also updates live. Null family ("Follow
 * app font") falls back to FontFamily.Default, like the rows do.
 */
@Composable
private fun SubtitleFontSheetPreview(
    fontName: String?,
    family: FontFamily?,
    persianText: String,
    englishText: String
) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(SettingsCardShape)
            .background(glassFill(MaterialTheme.colorScheme.surfaceVariant)).padding(16.dp)
    ) {
        if (fontName != null) {
            Text(
                text = fontName,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        Text(
            text = persianText,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontFamily = family ?: FontFamily.Default
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = englishText,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontFamily = family ?: FontFamily.Default
        )
    }
}

/**
 * Round 51, item 6 — background for the two live preview panels
 * (progress bar and subtitle sample). Both used to sit on a solid
 * near-black box (0xFF101010) in every theme, which Jason flagged as
 * far too strong against the light glass page.
 *
 * The panel is now the settings glass fill — glassFill(surfaceVariant),
 * the same fill as the font preview panels, opaque surfaceVariant in
 * DEFAULT — washed with onSurfaceVariant so the composite lands on a
 * muted mid-tone in BOTH modes instead of flipping pale/dark with the
 * theme. The wash is a dark slate in light themes, so it takes the
 * stronger alpha over the pale fill; in dark themes it is near-white,
 * so a weaker alpha over the dark fill reaches the same mid-tone.
 * Hand-computed composites for light/dark x DEFAULT/Glass/Neon land at
 * luminance 0.16–0.23 (sRGB roughly 107–128 per channel, far lighter
 * than the old 16): white subtitle text with no outline reads at
 * 3.8–4.9:1, black text at 4.3–5.5:1 and the default yellow at
 * 3.6–4.6:1. No inner scrim is added behind the sample text, so the
 * chosen subtitle background and outline still show exactly as set.
 * The seek bar keeps its own faint dark underlay and white-ringed
 * thumb, which stay visible on the mid-tone, as do light and dark
 * progress colours. glassBorder adds the plain faint glass edge and
 * is a no-op in DEFAULT, so DEFAULT stays a clean flat panel.
 */
@Composable
private fun Modifier.previewPanelBackground(
    shape: Shape = SettingsCardShape
): Modifier {
    val scheme = MaterialTheme.colorScheme
    val wash = scheme.onSurfaceVariant
    val washAlpha = if (wash.luminance() < 0.5f) 0.65f else 0.45f
    return this
        .clip(shape)
        .background(glassFill(scheme.surfaceVariant))
        .background(wash.copy(alpha = washAlpha))
        .glassBorder(shape)
}
