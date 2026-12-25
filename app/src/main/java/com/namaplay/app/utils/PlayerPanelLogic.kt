package com.namaplay.app.utils

import com.namaplay.app.data.model.Episode
import com.namaplay.app.data.model.Season
import com.namaplay.app.data.model.Source

/**
 * Round 112 — pure decisions behind the in-player panel
 * (components/PlayerPanel.kt): sleep timer, quality/track labels,
 * playback-info formatting and the episode list. Kept Android-free
 * so every rule is unit-tested.
 */

/** Sleep-timer choices; [minutes] null = off, -1 = end of episode. */
enum class SleepTimerOption(val minutes: Int?) {
    OFF(null), MIN_15(15), MIN_30(30), MIN_45(45), MIN_60(60),
    END_OF_EPISODE(-1);

    val isEndOfEpisode: Boolean get() = this == END_OF_EPISODE

    /** Wall-clock deadline for a timed option, else null. */
    fun deadlineFrom(nowMs: Long): Long? =
        minutes?.takeIf { it > 0 }?.let { nowMs + it * 60_000L }
}

/**
 * Signed subtitle-delay seconds ("0", "+0.25", "-1.5") — the one
 * format shared by the in-player panel and app Player settings
 * (round 113, item 5 mirror).
 */
fun formatSubtitleDelaySeconds(delayMs: Int): String {
    if (delayMs == 0) return "0"
    val text = String.format(
        java.util.Locale.US, "%+.2f", delayMs / 1000.0
    )
    return text.trimEnd('0').trimEnd('.')
}

/**
 * Round 119 — session choices that survive moving to the next
 * (or previous) episode: the sleep timer (option + its absolute
 * wall-clock deadline, so a 30-minute timer keeps counting from
 * when it was set, not from the new episode), the playback
 * speed and the resize/aspect mode. Moving episodes starts a
 * fresh player activity, so without this carryover all three
 * silently reset (timer off, 1.0x, Fit) on every episode change
 * and on autoplay-next.
 */
data class PlayerSessionCarryover(
    val sleepOption: SleepTimerOption = SleepTimerOption.OFF,
    val sleepDeadlineMs: Long? = null,
    val playbackSpeed: Float = PLAYER_SPEED_DEFAULT,
    /** AspectRatioFrameLayout resize mode (0 Fit, 1 Fill, 2 Zoom). */
    val resizeMode: Int = 0
) {
    /** Clamp anything a stale/hand-edited intent could carry. */
    fun sanitized(): PlayerSessionCarryover = copy(
        playbackSpeed = if (playbackSpeed.isFinite()) {
            playbackSpeed.coerceIn(PLAYER_SPEED_MIN, PLAYER_SPEED_MAX)
        } else {
            PLAYER_SPEED_DEFAULT
        },
        resizeMode = resizeMode.takeIf { it in 0..2 } ?: 0,
        // A timed option without a deadline (or a deadline with
        // no timed option) is inconsistent: keep the option and
        // drop the orphan deadline; the end-of-episode option
        // legitimately has no deadline.
        sleepDeadlineMs = sleepDeadlineMs?.takeIf {
            sleepOption.minutes?.let { minutes -> minutes > 0 } == true
        }
    )

    companion object {
        val NONE = PlayerSessionCarryover()

        fun fromIntentValues(
            sleepOptionName: String?,
            sleepDeadlineMs: Long,
            playbackSpeed: Float,
            resizeMode: Int
        ): PlayerSessionCarryover = PlayerSessionCarryover(
            sleepOption = SleepTimerOption.entries
                .firstOrNull { it.name == sleepOptionName }
                ?: SleepTimerOption.OFF,
            sleepDeadlineMs = sleepDeadlineMs.takeIf { it > 0L },
            playbackSpeed = playbackSpeed,
            resizeMode = resizeMode
        ).sanitized()
    }
}

/** Whole minutes left until [deadlineMs] (ceil), 0 when passed. */
fun sleepMinutesRemaining(deadlineMs: Long?, nowMs: Long): Int {
    if (deadlineMs == null) return 0
    val left = deadlineMs - nowMs
    if (left <= 0) return 0
    return ((left + 59_999L) / 60_000L).toInt()
}

/** "1920×1080" or null when the size is unknown. */
fun resolutionLabel(width: Int, height: Int): String? =
    if (width > 0 && height > 0) "$width×$height" else null

/** Short quality name from height: 2160p/1440p/1080p/720p/480p/360p. */
fun qualityNameForHeight(height: Int): String? = when {
    height <= 0 -> null
    height >= 2000 -> "2160p"
    height >= 1300 -> "1440p"
    height >= 1000 -> "1080p"
    height >= 700 -> "720p"
    height >= 460 -> "480p"
    height >= 340 -> "360p"
    else -> "${height}p"
}

/** "2.5 Mbps" / "800 kbps" from a bitrate, null when unknown. */
fun bitrateLabel(bitrateBps: Int): String? = when {
    bitrateBps <= 0 -> null
    bitrateBps >= 1_000_000 ->
        "%.1f Mbps".format(bitrateBps / 1_000_000.0).replace(".0 ", " ")
    else -> "${bitrateBps / 1_000} kbps"
}

/** Friendly codec name from a media3 mime type, else the mime tail. */
fun codecLabel(mimeType: String?): String? {
    val mime = mimeType?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
    return when {
        mime.contains("avc") || mime.contains("h264") -> "H.264"
        mime.contains("hevc") || mime.contains("h265") -> "H.265"
        mime.contains("av01") -> "AV1"
        mime.contains("vp9") -> "VP9"
        mime.contains("vp8") -> "VP8"
        mime.contains("mp4a") || mime.contains("aac") -> "AAC"
        mime.contains("ac3") -> "AC-3"
        mime.contains("eac3") -> "E-AC-3"
        mime.contains("dts") -> "DTS"
        mime.contains("opus") -> "Opus"
        mime.contains("vorbis") -> "Vorbis"
        mime.contains("mpeg") && mime.startsWith("audio") -> "MP3"
        else -> mime.substringAfter('/').uppercase()
    }
}

/**
 * One selectable video quality: everything the panel row shows,
 * built from a media3 Format's plain values.
 */
fun videoTrackLabel(
    width: Int, height: Int, bitrateBps: Int,
    frameRate: Float, mimeType: String?, label: String?
): String {
    val parts = mutableListOf<String>()
    qualityNameForHeight(height)?.let { parts += it }
    resolutionLabel(width, height)?.let { if (it !in parts) parts += it }
    bitrateLabel(bitrateBps)?.let { parts += it }
    if (frameRate > 0f) parts += "${frameRate.toInt()} fps"
    codecLabel(mimeType)?.let { parts += it }
    if (parts.isEmpty()) return label?.takeIf { it.isNotBlank() } ?: "—"
    return parts.joinToString(" · ")
}

/** One audio track row: language/label plus codec/channels/rate. */
fun audioTrackLabel(
    name: String, mimeType: String?, channelCount: Int, sampleRateHz: Int
): String {
    val parts = mutableListOf(name)
    codecLabel(mimeType)?.let { parts += it }
    when {
        channelCount == 1 -> parts += "Mono"
        channelCount == 2 -> parts += "Stereo"
        channelCount > 2 -> parts += "$channelCount ch"
    }
    if (sampleRateHz > 0) parts += "${sampleRateHz / 1000} kHz"
    return parts.joinToString(" · ")
}

/** Snapshot the panel's playback-info rows are built from. */
data class PlaybackInfoSnapshot(
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val videoMimeType: String? = null,
    val videoBitrateBps: Int = 0,
    val frameRate: Float = 0f,
    val audioMimeType: String? = null,
    val audioChannels: Int = 0,
    val audioSampleRateHz: Int = 0,
    val bufferedPercent: Int = 0,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1f,
    val sourceQuality: String? = null
)

/** One row of the panel's episode list. */
data class EpisodeListEntry(
    val season: Season,
    val episode: Episode,
    val source: Source?,
    val isCurrent: Boolean
)

/**
 * Flattens seasons into the panel's episode list, picking each
 * episode's source the same way autoplay does (same quality/type
 * first). Episodes with no playable source stay listed with a null
 * source so the panel can show them honestly instead of hiding
 * them; tapping one does nothing.
 */
fun episodeListEntries(
    seasons: List<Season>, seasonId: Int?, episodeId: Int?,
    preferredQuality: String?, preferredType: String?
): List<EpisodeListEntry> = seasons.flatMap { season ->
    season.episodes.map { episode ->
        val playable = episode.sources.filter { it.url.isNotBlank() }
        val source = playable.firstOrNull {
            it.quality == preferredQuality && it.type == preferredType
        } ?: playable.firstOrNull { it.quality == preferredQuality }
            ?: playable.firstOrNull { it.type == preferredType }
            ?: playable.firstOrNull()
        EpisodeListEntry(
            season = season,
            episode = episode,
            source = source,
            isCurrent = season.id == seasonId && episode.id == episodeId
        )
    }
}

/** The entry after the current one that can actually play. */
fun nextPlayableEntry(entries: List<EpisodeListEntry>): EpisodeListEntry? {
    val index = entries.indexOfFirst { it.isCurrent }
    if (index < 0) return null
    return entries.drop(index + 1).firstOrNull { it.source != null }
}

/** The playable entry before the current one, if any. */
fun previousPlayableEntry(entries: List<EpisodeListEntry>): EpisodeListEntry? {
    val index = entries.indexOfFirst { it.isCurrent }
    if (index <= 0) return null
    return entries.take(index).lastOrNull { it.source != null }
}

// ---------------------------------------------------------------------
// Round 113 — speed dialog, quick-seek icons, PiP lock, episodes sheet
// ---------------------------------------------------------------------

/**
 * Speed-dialog range: the ORIGINAL logic (round 115 — Jason: the
 * original ran to 4x; round 114's 2.0x cap was wrong, only the UI
 * changed): 0.25x..4.0x in 0.25x steps. Slider, +/- steppers,
 * preset chips and the panel's speed row all share this grid, so
 * every surface offers exactly the same speeds.
 */
const val PLAYER_SPEED_MIN = 0.25f
const val PLAYER_SPEED_MAX = 4.0f
const val PLAYER_SPEED_STEP = 0.25f
const val PLAYER_SPEED_DEFAULT = 1.0f

/** Preset chips in the speed dialog (and the panel's speed row). */
val PLAYER_SPEED_PRESETS: List<Float> = listOf(
    0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f,
    2.25f, 2.5f, 2.75f, 3.0f, 3.25f, 3.5f, 3.75f, 4.0f
)

/**
 * Clamps a speed into the dialog range and snaps it to the 0.25x
 * grid, so slider, +/- buttons and presets always agree and float
 * drift (0.15000001) never reaches the player or the label.
 */
fun clampPlayerSpeed(speed: Float): Float {
    if (!speed.isFinite()) return PLAYER_SPEED_DEFAULT
    val snapped = kotlin.math.round(speed / PLAYER_SPEED_STEP) *
        PLAYER_SPEED_STEP
    // Re-round to 2 decimals so float drift never shows.
    val clean = kotlin.math.round(snapped * 100f) / 100f
    return clean.coerceIn(PLAYER_SPEED_MIN, PLAYER_SPEED_MAX)
}

/**
 * Round 119 long-press hold: holding must never SLOW playback
 * down. If the current speed is already above the configured
 * long-press speed (e.g. watching at 3x, hold target 2x), the
 * hold starts at the current speed and dragging right raises
 * it toward 4x from there; dragging back left returns to that
 * same floor, never below the speed the hold started from.
 */
fun longPressHoldBase(currentSpeed: Float, targetSpeed: Float): Float {
    val current = if (currentSpeed.isFinite()) currentSpeed
        else PLAYER_SPEED_DEFAULT
    val target = if (targetSpeed.isFinite()) targetSpeed
        else PLAYER_SPEED_DEFAULT
    return maxOf(current, target)
        .coerceIn(PLAYER_SPEED_MIN, PLAYER_SPEED_MAX)
}

/**
 * Hold-drag speed: [base] at the press point, 4x at the right
 * edge, clamped to [base]..4x so a leftward drag can never go
 * below the hold's starting speed.
 */
fun holdDragSpeed(
    base: Float, x: Float, pressX: Float, width: Float
): Float {
    val run = (width - pressX).coerceAtLeast(1f)
    val floor = base.coerceIn(PLAYER_SPEED_MIN, PLAYER_SPEED_MAX)
    return (floor + (x - pressX) / run * (PLAYER_SPEED_MAX - floor))
        .coerceIn(floor, PLAYER_SPEED_MAX)
}

/** One +/- tap in the speed dialog: [direction] is -1 or +1. */
fun steppedPlayerSpeed(current: Float, direction: Int): Float =
    clampPlayerSpeed(
        clampPlayerSpeed(current) +
            direction.coerceIn(-1, 1) * PLAYER_SPEED_STEP
    )

/**
 * Round 113 PiP lock: while the lock is on the PiP button is dimmed
 * AND disabled (PiP cannot be entered at all); it is never merely
 * "locked after entering". Controls visibility still gates it too.
 */
fun pipButtonEnabled(pipLockEnabled: Boolean, controlsInteractive: Boolean): Boolean =
    controlsInteractive && !pipLockEnabled

/**
 * Round 120 seek-icon sides (false = back/left, true =
 * forward/right). With the icons option ON and the controls
 * up, both icons stay up together — tapping one (or a
 * double-tap) never hides the other. With the controls
 * hidden, a double-tap shows only the tapped side briefly
 * and never opens the full UI. With the icons option OFF
 * there are no standing icons with the controls, but a
 * double-tap still shows that one tapped-side icon briefly
 * instead of showing nothing. Quick seek itself off means
 * no icons at all.
 */
fun seekIconSides(
    transientForward: Boolean?,
    controlsShown: Boolean,
    quickSeekEnabled: Boolean,
    showIconsEnabled: Boolean
): Set<Boolean> = when {
    !quickSeekEnabled -> emptySet()
    controlsShown && showIconsEnabled -> setOf(false, true)
    transientForward != null -> setOf(transientForward)
    else -> emptySet()
}

/**
 * Round 113 episodes sheet: only the current season's episodes.
 * [seasonId] wins when known; otherwise the playing entry's season
 * decides. No current entry and no season = honestly empty, never
 * the whole series dumped into the sheet.
 */
fun sameSeasonEntries(
    entries: List<EpisodeListEntry>, seasonId: Int?
): List<EpisodeListEntry> {
    val target = seasonId
        ?: entries.firstOrNull { it.isCurrent }?.season?.id
        ?: return emptyList()
    return entries.filter { it.season.id == target }
}

/**
 * Round 122 — what the player shows for a Live TV stream.
 * Subtitles, episodes, speed and seeking do not apply to a
 * live channel, so their tabs/controls/gestures are hidden
 * outright (not merely disabled). Quality/link selection only
 * appears when the stream really offers more than one video
 * track, and the audio-track selector only with more than one
 * audio track; the Audio tab itself stays for volume boost /
 * night mode. Sleep timer, boost, night mode, controls
 * opacity, aspect, PiP, lock, panic, screenshot and
 * brightness/volume are untouched. Non-live playback keeps
 * every surface exactly as before.
 */
data class LivePlayerVisibility(
    val showSubtitleTab: Boolean,
    val showQualityTab: Boolean,
    val showAudioTrackSelector: Boolean,
    val showSpeedControls: Boolean,
    val showSeekControls: Boolean,
    val showEpisodeControls: Boolean,
    val showAutoplay: Boolean,
    val showSubtitleLockAndRise: Boolean
)

fun livePlayerVisibility(
    isLiveTv: Boolean,
    videoTrackCount: Int,
    audioTrackCount: Int
): LivePlayerVisibility = if (!isLiveTv) {
    LivePlayerVisibility(
        showSubtitleTab = true,
        showQualityTab = true,
        showAudioTrackSelector = true,
        showSpeedControls = true,
        showSeekControls = true,
        showEpisodeControls = true,
        showAutoplay = true,
        showSubtitleLockAndRise = true
    )
} else {
    LivePlayerVisibility(
        showSubtitleTab = false,
        showQualityTab = videoTrackCount > 1,
        showAudioTrackSelector = audioTrackCount > 1,
        showSpeedControls = false,
        showSeekControls = false,
        showEpisodeControls = false,
        showAutoplay = false,
        showSubtitleLockAndRise = false
    )
}
