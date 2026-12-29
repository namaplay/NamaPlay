package com.namaplay.app.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.namaplay.app.data.model.Episode
import com.namaplay.app.data.model.MediaSourceSelection
import com.namaplay.app.data.model.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * Pre-reading nearby episodes: when an episode list/sheet
 * shows, the first [PREFETCH_EPISODE_COUNT] rows' exact
 * sizes and durations are probed at [ProbePriority.PREFETCH]
 * so scrolling a few rows down lands on answers instead of
 * starting probes then. Bounded to those rows — never the
 * whole season — and background priority means the visible
 * rows' own probes (which dedupe onto these and promote
 * them) and any other on-screen work always queue first.
 *
 * Each target mirrors its row exactly (the selected
 * quality's links, other qualities as duration fallback, the
 * row's size link), so prefetch fills the very cache entries
 * the rows read. Duration runs before size for an episode:
 * the duration probe's headers record the exact total, and
 * the size probe then only runs when that total is still
 * unknown — one request set per file, not two. Leaving the
 * sheet cancels the waiting, not the probes: they are
 * detached and complete into the (persisted) cache.
 */

/** Rows pre-read when an episode list/sheet shows, at most. */
internal const val PREFETCH_EPISODE_COUNT = 12

/** One row's probe inputs, mirroring SeriesEpisodeRow. */
internal data class EpisodeProbeTarget(
    val durationSources: List<Source>,
    val fallbackSources: List<Source>,
    val sizeSource: Source?
)

/**
 * The prefetch plan for [episodes] in display order: the
 * first [maxEpisodes] rows, each resolved exactly as its
 * row resolves them. A row whose links are not the chosen
 * quality's (the "other qualities" state, which probes
 * nothing) and a linkless row contribute no target.
 */
internal fun episodeProbeTargets(
    episodes: List<Episode>,
    selectedQuality: String?,
    maxEpisodes: Int = PREFETCH_EPISODE_COUNT
): List<EpisodeProbeTarget> =
    episodes.take(maxEpisodes).mapNotNull { episode ->
        val selected = MediaSourceSelection.forQuality(
            episode.sources, selectedQuality
        )
        val all = MediaSourceSelection.available(episode.sources)
        val direct = selectedQuality == null ||
            episode.sources.none { it.quality.isNotBlank() }
        val sourcesForAction = if (direct) all
        else selected.ifEmpty { all }
        val rowLinksAreChosen = all.isNotEmpty() &&
            (direct || selected.isNotEmpty())
        if (!rowLinksAreChosen) return@mapNotNull null
        EpisodeProbeTarget(
            durationSources = sourcesForAction,
            fallbackSources = episode.sources,
            sizeSource = sourcesForAction.firstOrNull {
                EpisodeDurationProbe.canProbe(it)
            } ?: sourcesForAction.firstOrNull()
        )
    }

/**
 * Runs [targets] at background priority, concurrently
 * across episodes (the probes' own gates bound the real
 * concurrency) and duration-before-size within one (see
 * the file doc). Probe functions are injectable for tests.
 * Never throws except on caller cancellation.
 */
internal suspend fun prefetchEpisodeProbes(
    targets: List<EpisodeProbeTarget>,
    probeDuration: suspend (EpisodeProbeTarget) -> Long? = { target ->
        EpisodeDurationProbe.episodeDurationMs(
            target.durationSources,
            target.fallbackSources,
            priority = ProbePriority.PREFETCH
        )
    },
    probeSize: suspend (Source) -> Long? = { source ->
        SourceSizeProbe.exactSize(
            source.url, priority = ProbePriority.PREFETCH
        )
    },
    peekSize: (String) -> Long? = { SourceSizeProbe.peek(it) }
) {
    if (targets.isEmpty()) return
    coroutineScope {
        targets.map { target ->
            async {
                try {
                    probeDuration(target)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                val sizeSource = target.sizeSource ?: return@async
                // The duration probe's headers may already
                // have recorded the exact total; only a still
                // unknown size earns its own probe.
                if (!shouldProbeExactSize(sizeSource, episodeContext = true)) {
                    return@async
                }
                if (peekSize(sizeSource.url) != null) return@async
                try {
                    probeSize(sizeSource)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
            }
        }.awaitAll()
    }
}

/**
 * Prefetches the first rows of [episodes] (display order)
 * while composed. Keyed by the targets' URLs, so a
 * recomposition with the same rows does not restart it and
 * a season/quality change pre-reads the new rows.
 */
@Composable
fun rememberEpisodeProbePrefetch(
    episodes: List<Episode>,
    selectedQuality: String?,
    enabled: Boolean = true
) {
    val targets = remember(episodes, selectedQuality) {
        episodeProbeTargets(episodes, selectedQuality)
    }
    val signature = remember(targets) {
        targets.joinToString("\n") { target ->
            target.durationSources.joinToString(",") { it.url.trim() }
        }
    }
    LaunchedEffect(signature, enabled) {
        if (enabled && targets.isNotEmpty()) {
            prefetchEpisodeProbes(targets)
        }
    }
}
