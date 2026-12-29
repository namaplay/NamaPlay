package com.namaplay.app.utils

import com.namaplay.app.data.model.Episode
import com.namaplay.app.data.model.Source
import java.util.Collections
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Nearby-episode pre-reads: the plan mirrors the rows
 * (selected quality, other-quality fallback, bounded to the
 * first rows) and the executor merges size into duration —
 * the size probe only runs when the duration probe's
 * headers did not already record the exact total.
 */
class EpisodeProbePrefetchTest {

    private fun source(url: String, quality: String = "720") =
        Source(quality = quality, type = "mkv", url = url)

    private fun episode(id: Int, sources: List<Source>) = Episode(
        id = id, title = "قسمت $id", description = "",
        duration = null, image = "", sources = sources
    )

    @Test fun planMirrorsRowSelectionAndIsBounded() {
        val episodes = (1..20).map { n ->
            episode(
                n,
                listOf(
                    source("https://cdn.example.com/e$n-480.mkv", "480"),
                    source("https://cdn.example.com/e$n-720.mkv", "720")
                )
            )
        }
        val targets = episodeProbeTargets(episodes, selectedQuality = "720")
        assertEquals(PREFETCH_EPISODE_COUNT, targets.size)
        assertEquals(
            listOf("https://cdn.example.com/e1-720.mkv"),
            targets.first().durationSources.map { it.url }
        )
        // Other qualities remain the duration fallback, as on the row.
        assertEquals(2, targets.first().fallbackSources.size)
        assertEquals(
            "https://cdn.example.com/e1-720.mkv",
            targets.first().sizeSource?.url
        )
    }

    @Test fun planSkipsOtherQualityAndLinklessRows() {
        val episodes = listOf(
            // Not in the selected quality: the row probes nothing.
            episode(
                1,
                listOf(source("https://cdn.example.com/e1-480.mkv", "480"))
            ),
            episode(2, emptyList()),
            episode(
                3,
                listOf(source("https://cdn.example.com/e3-720.mkv", "720"))
            )
        )
        val targets = episodeProbeTargets(episodes, selectedQuality = "720")
        assertEquals(1, targets.size)
        assertEquals(
            "https://cdn.example.com/e3-720.mkv",
            targets.single().sizeSource?.url
        )
    }

    @Test fun sizeProbeSkippedWhenDurationSeededIt() = runBlocking {
        val target = EpisodeProbeTarget(
            durationSources = listOf(
                source("https://cdn.example.com/e1.mkv")
            ),
            fallbackSources = emptyList(),
            sizeSource = source("https://cdn.example.com/e1.mkv")
        )
        val events = Collections.synchronizedList(mutableListOf<String>())
        prefetchEpisodeProbes(
            listOf(target),
            probeDuration = {
                events.add("duration")
                2_700_000L
            },
            probeSize = {
                events.add("size")
                123L
            },
            // The duration probe's headers recorded the total.
            peekSize = { 123L }
        )
        assertEquals(listOf("duration"), events)
    }

    @Test fun sizeProbeRunsAfterDurationWhenStillUnknown() = runBlocking {
        val target = EpisodeProbeTarget(
            durationSources = listOf(
                source("https://cdn.example.com/e1.mkv")
            ),
            fallbackSources = emptyList(),
            sizeSource = source(
                "https://cdn.example.com/e1.mkv"
            ).copy(size = 100L, sizeIsApproximate = true)
        )
        val events = Collections.synchronizedList(mutableListOf<String>())
        prefetchEpisodeProbes(
            listOf(target),
            probeDuration = {
                events.add("duration")
                null
            },
            probeSize = {
                events.add("size")
                123L
            },
            peekSize = { null }
        )
        assertEquals(listOf("duration", "size"), events)
        assertTrue(events.isNotEmpty())
    }
}
