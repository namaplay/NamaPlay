package com.namaplay.app.utils

import com.namaplay.app.data.model.EpisodeId
import com.namaplay.app.data.model.Season
import com.namaplay.app.data.model.Source
import com.namaplay.app.data.model.isTrailerQuality
import com.namaplay.app.data.repository.episodeNumberFromUrl
import com.namaplay.app.data.repository.isTeaserEpisode
import com.namaplay.app.data.repository.normalizedEpisodeTitle
import com.namaplay.app.data.repository.parseEpisodeNumber
import com.namaplay.app.data.repository.parseLogicalSeasonNumber
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * «مدت میانگین هر قسمت» — the average episode duration shown
 * in a series' details, computed only from real probed (or
 * playback-measured) runtimes of regular episodes. Jason
 * asked for a mean (میانگین), so this is a mean, rounded to
 * the nearest minute — not a median, and never the
 * description's typical-runtime line dressed up as measured.
 *
 * Which episodes count ([logicalRegularEpisodes]): the API
 * returns one season object per quality/track variant of the
 * same logical season, so variants are merged first (same
 * logical season + episode number, or normalised title when
 * unnumbered; their links pool as mirrors of one episode) —
 * otherwise a dubbed/subtitled pair would count one episode
 * twice. Teasers ([isTeaserEpisode], trailer-quality-only
 * links), specials (season 0, episode 0, or a title naming
 * itself ویژه/special/OVA — the model has no special flag,
 * the title is the only marker, as with teasers) and
 * linkless episodes never count.
 *
 * Sampling ([sampleLogicalEpisodes]): at most
 * [AVERAGE_MAX_SAMPLE] episodes are probed, however long
 * the series. A series at or under the cap is sampled
 * whole. Above it, the sample spreads across seasons —
 * every season contributes when there are no more seasons
 * than the cap (one episode each, the rest proportional to
 * season size), otherwise evenly spaced seasons contribute
 * one episode each — and within a season the picks are
 * evenly spaced, so neither the first season nor the first
 * episodes can stand in for the whole run. Probing runs at
 * [ProbePriority.PREFETCH] through [EpisodeDurationProbe],
 * so it reuses (and fills) the same in-memory and persisted
 * caches the episode rows use, and visible rows always
 * queue ahead of it.
 *
 * When the average is shown ([averageEpisodeMinutes]) —
 * exactly: at least 3 distinct regular episodes produced a
 * real duration, those successes cover at least half the
 * sampled episodes (for a small series sampled whole, that
 * is half of all its regular episodes; for a large one, half
 * of the representative sample — requiring half of a
 * 500-episode run would mean probing 250 files to state an
 * average), and when the sample spans two or more seasons
 * the successes span at least two of them, so one season's
 * runtime cannot pose as the series'. Gross outliers only
 * are trimmed before the mean: with at least 5 successes, a
 * value beyond 3x the median or under a third of it (a
 * mis-probed teaser, a feature-length special that slipped
 * the title check) is dropped, and the trimmed set must
 * still satisfy every rule above. A double-length finale
 * (2x) is a real episode and stays in the mean.
 */

/** Episodes probed for one average, at most. */
internal const val AVERAGE_MAX_SAMPLE = 12

/** One logical regular episode, variants merged. */
internal data class LogicalEpisode(
    /** Logical season identity ("s2", or "id<seasonId>"). */
    val seasonKey: String,
    /** Parsed logical season number, when the title names one. */
    val seasonNumber: Int?,
    /** Logical episode identity within the season. */
    val episodeKey: String,
    /** Parsed episode number, when known (orders the season). */
    val episodeNumber: Int?,
    /** Every variant's non-teaser links, pooled as mirrors. */
    val sources: List<Source>,
    /** Catalogue identities, for playback-history lookup. */
    val ids: List<EpisodeId>
)

/**
 * Whether an episode title names a special rather than a
 * regular episode. There is no flag in the model; like
 * [isTeaserEpisode], the title is the marker.
 */
internal fun isSpecialEpisodeTitle(title: String?): Boolean {
    val label = title?.trim()?.lowercase().orEmpty()
    if (label.isEmpty()) return false
    return label.split(Regex("[^\\p{L}\\p{N}]+")).any {
        it == "ویژه" || it == "special" || it == "ova" || it == "oad"
    }
}

/**
 * The series' regular episodes, logical seasons/episodes
 * merged across quality/track variants, in season then
 * episode order. Teasers, specials and linkless episodes
 * are excluded (see the file doc).
 */
internal fun logicalRegularEpisodes(
    seasons: List<Season>
): List<LogicalEpisode> {
    val merged = LinkedHashMap<Pair<String, String>, LogicalEpisode>()
    for (season in seasons) {
        val seasonNumber = parseLogicalSeasonNumber(season.title)
        // Season 0 is the specials season, never regular.
        if (seasonNumber == 0) continue
        val seasonKey = seasonNumber?.let { "s$it" } ?: "id${season.id}"
        for (episode in season.episodes) {
            if (isTeaserEpisode(episode.title)) continue
            if (isSpecialEpisodeTitle(episode.title)) continue
            val episodeNumber = parseEpisodeNumber(episode.title)
                ?: episode.sources.firstNotNullOfOrNull {
                    episodeNumberFromUrl(it.url)
                }
            // Episode 0 is a special/prologue, not a regular.
            if (episodeNumber == 0) continue
            val sources = episode.sources.filter {
                it.url.isNotBlank() && !isTrailerQuality(it.quality)
            }
            if (sources.isEmpty()) continue
            val episodeKey = episodeNumber?.let { "n$it" }
                ?: normalizedEpisodeTitle(episode.title)
                    .takeIf { it.isNotBlank() }
                    ?.let { "t:$it" }
                ?: "id${episode.id}"
            val key = seasonKey to episodeKey
            val existing = merged[key]
            merged[key] = if (existing == null) {
                LogicalEpisode(
                    seasonKey = seasonKey,
                    seasonNumber = seasonNumber,
                    episodeKey = episodeKey,
                    episodeNumber = episodeNumber,
                    sources = sources.distinctBy { it.url.trim() },
                    ids = listOf(EpisodeId(season.id, episode.id))
                )
            } else {
                existing.copy(
                    sources = (existing.sources + sources)
                        .distinctBy { it.url.trim() },
                    ids = existing.ids +
                        EpisodeId(season.id, episode.id)
                )
            }
        }
    }
    // Season order: numbered seasons ascending, unnumbered
    // in catalogue order after them; episodes numbered
    // ascending, unnumbered in catalogue order after them.
    val seasonOrder = merged.values
        .map { it.seasonKey }.distinct()
        .withIndex().associate { it.value to it.index }
    return merged.values.withIndex()
        .sortedWith(
            compareBy<IndexedValue<LogicalEpisode>> {
                it.value.seasonNumber ?: Int.MAX_VALUE
            }.thenBy { seasonOrder[it.value.seasonKey] ?: 0 }
                .thenBy {
                    it.value.episodeNumber ?: Int.MAX_VALUE
                }
                .thenBy { it.index }
        )
        .map { it.value }
}

/**
 * The representative sample to probe (see the file doc):
 * the whole series at or under [maxSample], otherwise a
 * season-spread, evenly spaced subset of exactly
 * [maxSample] episodes (fewer only when the series itself
 * is smaller).
 */
internal fun sampleLogicalEpisodes(
    episodes: List<LogicalEpisode>,
    maxSample: Int = AVERAGE_MAX_SAMPLE
): List<LogicalEpisode> {
    if (episodes.size <= maxSample) return episodes
    val bySeason = episodes.groupBy { it.seasonKey }
        .values.toList()
    if (bySeason.size >= maxSample) {
        // More seasons than slots: evenly spaced seasons,
        // their middle episode each.
        return (0 until maxSample).map { i ->
            val season = bySeason[
                floor((i + 0.5) * bySeason.size / maxSample)
                    .toInt().coerceIn(0, bySeason.lastIndex)
            ]
            season[season.size / 2]
        }
    }
    // Every season contributes; slots beyond one each go
    // proportionally to season size (largest shortfall first).
    val quotas = bySeason.map {
        maxSample.toDouble() * it.size / episodes.size
    }
    val allocation = bySeason.mapIndexed { index, season ->
        floor(quotas[index]).toInt().coerceIn(1, season.size)
    }.toMutableList()
    while (allocation.sum() > maxSample) {
        val index = allocation.indices
            .filter { allocation[it] > 1 }
            .minByOrNull { quotas[it] - allocation[it] }
            ?: break
        allocation[index]--
    }
    while (allocation.sum() < maxSample) {
        val index = allocation.indices
            .filter { allocation[it] < bySeason[it].size }
            .maxByOrNull { quotas[it] - allocation[it] }
            ?: break
        allocation[index]++
    }
    return bySeason.flatMapIndexed { index, season ->
        val picks = allocation[index]
        (0 until picks).map { i ->
            season[
                floor((i + 0.5) * season.size / picks)
                    .toInt().coerceIn(0, season.lastIndex)
            ]
        }
    }
}

/**
 * The mean in whole minutes, or null when the successes do
 * not earn showing one (the exact rule is in the file doc).
 * [successes] pairs each real duration with its episode's
 * season key; [sampleSize] and [sampleSeasonKeys] describe
 * the sample they were drawn from.
 */
internal fun averageEpisodeMinutes(
    successes: List<Pair<Long, String>>,
    sampleSize: Int,
    sampleSeasonKeys: Collection<String>
): Int? {
    val real = successes.filter { it.first > 0 }
    fun earnsShowing(values: List<Pair<Long, String>>): Boolean {
        if (values.size < 3) return false
        if (values.size * 2 < sampleSize) return false
        if (sampleSeasonKeys.distinct().size >= 2 &&
            values.map { it.second }.distinct().size < 2
        ) return false
        return true
    }
    if (!earnsShowing(real)) return null
    var used = real
    if (real.size >= 5) {
        val sorted = real.map { it.first }.sorted()
        val median = if (sorted.size % 2 == 1) {
            sorted[sorted.size / 2].toDouble()
        } else {
            (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2.0
        }
        val trimmed = real.filter {
            it.first >= median / 3.0 && it.first <= median * 3.0
        }
        // Trimming gross outliers must not itself sink the
        // sample below the showing rule; if it would, the
        // untrimmed successes were not a trustworthy average
        // either, so show nothing rather than either number.
        if (trimmed.size != real.size) {
            if (!earnsShowing(trimmed)) return null
            used = trimmed
        }
    }
    val meanMs = used.sumOf { it.first }.toDouble() / used.size
    return (meanMs / 60_000.0).roundToInt().coerceAtLeast(1)
}

/**
 * Computes the average for [seasons], or null when it does
 * not earn showing (see the file doc). [knownDurations]
 * carries playback-measured runtimes by catalogue identity;
 * an episode with one needs no probe. Everything else is
 * probed at background priority through the shared duration
 * cache. [probe] is injectable for tests. Never throws
 * except on caller cancellation; the underlying probes are
 * detached, so cancelling still leaves their results cached
 * for the episode rows.
 */
internal suspend fun computeSeriesAverageDurationMinutes(
    seasons: List<Season>,
    knownDurations: Map<EpisodeId, Long> = emptyMap(),
    probe: suspend (LogicalEpisode) -> Long? = { episode ->
        EpisodeDurationProbe.episodeDurationMs(
            episode.sources,
            priority = ProbePriority.PREFETCH
        )
    }
): Int? {
    val regular = logicalRegularEpisodes(seasons)
    // Fewer than three regular episodes can never earn an
    // average; do not probe at all.
    if (regular.size < 3) return null
    val sample = sampleLogicalEpisodes(regular)
    val successes = coroutineScope {
        sample.map { episode ->
            async {
                val known = episode.ids.firstNotNullOfOrNull {
                    knownDurations[it]?.takeIf { ms -> ms > 0 }
                }
                val durationMs = known ?: try {
                    probe(episode)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                durationMs?.takeIf { it > 0 }
                    ?.let { it to episode.seasonKey }
            }
        }.awaitAll().filterNotNull()
    }
    return averageEpisodeMinutes(
        successes,
        sampleSize = sample.size,
        sampleSeasonKeys = sample.map { it.seasonKey }
    )
}
