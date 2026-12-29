package com.namaplay.app.data.model

import kotlinx.serialization.Serializable

/** A stable catalogue identity; changing quality must not create another history entry. */
data class PlaybackKey(
    val type: String,
    val contentId: Int,
    val seasonId: Int? = null,
    val episodeId: Int? = null,
    // Round 82, item 9: a movie's trailer is its own record, not
    // the movie's. Before this, both shared one key, so watching
    // one overwrote the other (the overwritten record was
    // invisible) and deleting the trailer alone removed the movie
    // record too (same key in the delete set).
    val trailer: Boolean = false
)

/** A movie source is the trailer when its quality label carries
 * تیزر/تریلر/teaser/trailer as a word (e.g. «تیزر», «تیزر 720»).
 * There is no type/flag field on sources — the label is the
 * marker, same as teaser episodes (isTeaserEpisode). */
fun isTrailerQuality(quality: String?): Boolean {
    val label = quality?.trim()?.lowercase().orEmpty()
    if (label.isEmpty()) return false
    return label.split(Regex("[^\\p{L}]+")).any {
        it == "تیزر" || it == "تریلر" || it == "teaser" || it == "trailer"
    }
}

/**
 * Title metadata known from somewhere other than a playback
 * record itself — a bookmark, a followed series, the details
 * cache, or a catalogue lookup — used to heal records saved
 * before year/countries were captured at playback launch, so
 * Continue Watching shows the year beside the country without
 * replaying the title. Every field is optional; a missing
 * field heals nothing and is never guessed.
 */
data class PlaybackMetadataHint(
    val type: String, // "movie" or "series"
    val contentId: Int,
    val faTitle: String? = null,
    val year: Int = 0,
    val countries: List<Country> = emptyList()
)

/** Live TV has no catalogue identity and is intentionally excluded from playback history. */
@Serializable
data class PlaybackRecord(
    val type: String, // "movie" or "series"
    val contentId: Int,
    val title: String,
    // Persian title parsed from the description's "نام پارسی:" line
    // (see parseFaTitle); null for records saved before it existed.
    val faTitle: String? = null,
    val image: String = "",
    val url: String,
    val quality: String = "",
    val sourceType: String? = null,
    val seasonId: Int? = null,
    val seasonTitle: String? = null,
    val episodeId: Int? = null,
    val episodeTitle: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAt: Long = 0L,
    val ended: Boolean = false,
    // Round 69, item 3 — production country for the Continue
    // Watching / history cards, captured when playback starts from
    // the details screens (the only launch sites with catalogue
    // data). Records saved before this field existed decode as
    // empty and show no country until replayed — never a guess.
    val countries: List<Country> = emptyList(),
    // Release year for the Continue Watching card, captured
    // with the countries at playback launch. Records saved
    // before this field existed decode as 0 and heal on read
    // from a sibling record, bookmark, followed series,
    // details cache or catalogue lookup (PlaybackMetadataHint)
    // — no replay needed, and never a guess.
    val year: Int = 0
) {
    val isTrailer: Boolean get() = type == "movie" && isTrailerQuality(quality)
    val key: PlaybackKey get() = PlaybackKey(type, contentId, seasonId, episodeId, isTrailer)
    val isFinished: Boolean get() = PlaybackProgress.isFinished(positionMs, durationMs, ended)
    val progress: Float get() = if (durationMs > 0L)
        (positionMs.toDouble() / durationMs).toFloat().coerceIn(0f, 1f) else 0f
    val remainingMs: Long get() = (durationMs - positionMs.coerceAtLeast(0L)).coerceAtLeast(0L)
}

/** A completed replay becomes unfinished again as soon as it is stopped before the end. */
object PlaybackProgress {
    /** Below this, only the 95% rule decides "finished" (see below). */
    const val LONG_FORM_MIN_MS = 10 * 60_000L

    /**
     * Duration to store for a progress save (round 85 debug): a
     * player reporting an unknown duration (C.TIME_UNSET, coerced
     * to 0 by the caller — common while an HLS stream re-buffers)
     * must not erase a duration already known from the stored
     * record or the launch entry, or progress/remaining/finished
     * all reset until the next known-duration save.
     */
    fun resolvedDurationMs(reportedMs: Long, storedMs: Long, entryMs: Long): Long =
        when {
            reportedMs > 0L -> reportedMs
            storedMs > 0L -> storedMs
            else -> entryMs.coerceAtLeast(0L)
        }

    fun isFinished(positionMs: Long, durationMs: Long, ended: Boolean = false): Boolean {
        if (ended) return true // Also handles streams whose duration was unknown at the end.
        if (positionMs <= 0L || durationMs <= 0L) return false
        // Round 85 debug: the last-60-seconds (credits) rule only
        // applies to long-form video. Ungated it marked a 90 s
        // trailer finished at 30 s and a 2-minute trailer at its
        // halfway point, so Continue Watching dropped it and
        // Replay replaced Resume. Short videos use the 95% rule.
        return positionMs >= durationMs - durationMs / 20L ||
            (durationMs >= LONG_FORM_MIN_MS && durationMs - positionMs <= 60_000L)
    }
}


/** Intent-extra encoding for a record's countries (round 69, item
 * 3): one `id<TAB>title<TAB>image` line per country. Catalogue
 * titles/images never contain tabs or newlines; decoding skips any
 * malformed line instead of failing playback. Pure, unit-tested. */
fun encodePlaybackCountries(countries: List<Country>): String =
    countries.joinToString("\n") { "${it.id}\t${it.title}\t${it.image}" }

fun decodePlaybackCountries(encoded: String?): List<Country> {
    if (encoded.isNullOrBlank()) return emptyList()
    return encoded.lineSequence().mapNotNull { line ->
        val parts = line.split("\t")
        if (parts.size < 2) return@mapNotNull null
        val title = parts[1].trim()
        if (title.isEmpty()) return@mapNotNull null
        Country(
            id = parts[0].trim().toIntOrNull() ?: 0,
            title = title,
            image = parts.getOrNull(2)?.trim().orEmpty()
        )
    }.toList()
}
