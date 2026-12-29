package com.namaplay.app.utils

import com.namaplay.app.data.model.Episode
import com.namaplay.app.data.model.EpisodeId
import com.namaplay.app.data.model.Season
import com.namaplay.app.data.model.Source
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * «مدت میانگین هر قسمت»: mean of real regular-episode
 * runtimes only — variants merged, teasers/specials out,
 * bounded representative sampling, and the exact showing
 * rule (>=3 successes, >=half the sample, >=2 seasons when
 * the sample spans them, gross outliers trimmed).
 */
class SeriesAverageDurationTest {

    private fun source(url: String, quality: String = "720") =
        Source(quality = quality, type = "mkv", url = url)

    private fun episode(
        id: Int,
        title: String,
        sources: List<Source> = listOf(
            source("https://cdn.example.com/ep$id.mkv")
        )
    ) = Episode(
        id = id, title = title, description = "",
        duration = null, image = "", sources = sources
    )

    private fun season(
        id: Int,
        title: String,
        episodes: List<Episode>
    ) = Season(id = id, title = title, episodes = episodes)

    private fun numberedSeason(
        seasonId: Int,
        seasonNumber: Int,
        count: Int,
        firstEpisodeId: Int = seasonId * 1000
    ) = season(
        seasonId, "فصل $seasonNumber",
        (1..count).map { n ->
            episode(
                firstEpisodeId + n, "قسمت $n",
                listOf(
                    source(
                        "https://cdn.example.com/s$seasonNumber/e$n.mkv"
                    )
                )
            )
        }
    )

    private fun minutes(value: Long) = value * 60_000L

    // ---- logical episodes: merge + exclusions ----

    @Test fun variantsMergeAndTeasersSpecialsExcluded() {
        val seasons = listOf(
            season(
                1, "فصل اول 720 زیرنویس",
                listOf(
                    episode(11, "قسمت 1"),
                    episode(12, "قسمت 2"),
                    episode(13, "تیزر"),
                    episode(14, "قسمت ویژه"),
                    episode(15, "قسمت 0")
                )
            ),
            season(
                2, "فصل اول 1080 زیرنویس",
                listOf(
                    episode(
                        21, "قسمت 1",
                        listOf(source("https://cdn.example.com/ep1-1080.mkv", "1080"))
                    ),
                    episode(22, "قسمت 2")
                )
            ),
            season(
                3, "فصل 0",
                listOf(episode(31, "قسمت 1"))
            ),
            season(
                4, "فصل دوم",
                listOf(
                    // Trailer-quality links only: not a regular.
                    episode(
                        41, "قسمت 1",
                        listOf(source("https://cdn.example.com/t.mkv", "تیزر"))
                    ),
                    episode(42, "قسمت 2")
                )
            )
        )
        val logical = logicalRegularEpisodes(seasons)
        assertEquals(3, logical.size)
        // Episode 1 of season 1 pooled both variants' links.
        val first = logical.first {
            it.seasonKey == "s1" && it.episodeKey == "n1"
        }
        assertEquals(2, first.sources.size)
        assertEquals(
            listOf(EpisodeId(1, 11), EpisodeId(2, 21)), first.ids
        )
        assertTrue(logical.none { it.seasonKey == "s0" })
    }

    // ---- sampling ----

    @Test fun smallSeriesSampledWhole() {
        val logical = logicalRegularEpisodes(
            listOf(numberedSeason(1, 1, 5), numberedSeason(2, 2, 4))
        )
        assertEquals(9, logical.size)
        assertEquals(logical, sampleLogicalEpisodes(logical))
    }

    @Test fun hugeSeriesSampleCappedAndSpreadAcrossSeasons() {
        val logical = logicalRegularEpisodes(
            (1..5).map { numberedSeason(it, it, 20) }
        )
        assertEquals(100, logical.size)
        val sample = sampleLogicalEpisodes(logical)
        assertEquals(AVERAGE_MAX_SAMPLE, sample.size)
        // Every season contributes, and picks are not just
        // each season's opening episodes.
        assertEquals(
            setOf("s1", "s2", "s3", "s4", "s5"),
            sample.map { it.seasonKey }.toSet()
        )
        assertTrue(sample.any { (it.episodeNumber ?: 0) > 10 })
        assertEquals(
            sample.size,
            sample.map { it.seasonKey to it.episodeKey }.distinct().size
        )
    }

    @Test fun moreSeasonsThanSlotsPicksEvenlySpacedSeasons() {
        val logical = logicalRegularEpisodes(
            (1..20).map { numberedSeason(it, it, 10) }
        )
        val sample = sampleLogicalEpisodes(logical)
        assertEquals(AVERAGE_MAX_SAMPLE, sample.size)
        assertEquals(
            AVERAGE_MAX_SAMPLE,
            sample.map { it.seasonKey }.distinct().size
        )
        // Spread over the whole run, not seasons 1..12.
        assertTrue(sample.any { (it.seasonNumber ?: 0) > 12 })
    }

    // ---- showing rule + mean ----

    @Test fun meanRoundedToNearestMinute() {
        // 44 + 45 + 47 = 136 / 3 = 45.33 -> 45.
        assertEquals(
            45,
            averageEpisodeMinutes(
                listOf(
                    minutes(44) to "s1",
                    minutes(45) to "s1",
                    minutes(47) to "s1"
                ),
                sampleSize = 3,
                sampleSeasonKeys = listOf("s1", "s1", "s1")
            )
        )
    }

    @Test fun fewerThanThreeSuccessesShowsNothing() {
        assertNull(
            averageEpisodeMinutes(
                listOf(minutes(45) to "s1", minutes(46) to "s1"),
                sampleSize = 2,
                sampleSeasonKeys = listOf("s1", "s1")
            )
        )
    }

    @Test fun coverageBelowHalfTheSampleShowsNothing() {
        val five = (1..5).map { minutes(45) to "s1" }
        assertNull(
            averageEpisodeMinutes(
                five, sampleSize = 12,
                sampleSeasonKeys = List(12) { "s1" }
            )
        )
        val six = (1..6).map { minutes(45) to "s1" }
        assertEquals(
            45,
            averageEpisodeMinutes(
                six, sampleSize = 12,
                sampleSeasonKeys = List(12) { "s1" }
            )
        )
    }

    @Test fun successesFromOneSeasonOnlyShowNothing() {
        val successes = (1..6).map { minutes(45) to "s1" }
        assertNull(
            averageEpisodeMinutes(
                successes, sampleSize = 12,
                sampleSeasonKeys = List(6) { "s1" } + List(6) { "s2" }
            )
        )
    }

    @Test fun grossOutlierTrimmedDoubleFinaleKept() {
        // A 2-minute mis-probe among 45-minute episodes.
        assertEquals(
            45,
            averageEpisodeMinutes(
                listOf(45L, 45L, 46L, 44L, 45L, 2L)
                    .map { minutes(it) to "s1" },
                sampleSize = 6,
                sampleSeasonKeys = List(6) { "s1" }
            )
        )
        // A double-length finale is a real episode: mean of
        // 45x5 + 90 = 52.5 -> 53.
        assertEquals(
            53,
            averageEpisodeMinutes(
                listOf(45L, 45L, 45L, 45L, 45L, 90L)
                    .map { minutes(it) to "s1" },
                sampleSize = 6,
                sampleSeasonKeys = List(6) { "s1" }
            )
        )
    }

    // ---- compute: bounded probing, known durations ----

    @Test fun computeProbesAtMostTheSampleCap() = runBlocking {
        val seasons = (1..10).map { numberedSeason(it, it, 30) }
        val probes = AtomicInteger(0)
        val average = computeSeriesAverageDurationMinutes(seasons) {
            probes.incrementAndGet()
            minutes(42)
        }
        assertEquals(42, average)
        assertEquals(AVERAGE_MAX_SAMPLE, probes.get())
    }

    @Test fun computeUsesKnownDurationsWithoutProbing() = runBlocking {
        val seasons = listOf(numberedSeason(1, 1, 3))
        val known = (1..3).associate {
            EpisodeId(1, 1000 + it) to minutes(30)
        }
        val probes = AtomicInteger(0)
        val average = computeSeriesAverageDurationMinutes(
            seasons, knownDurations = known
        ) {
            probes.incrementAndGet()
            null
        }
        assertEquals(30, average)
        assertEquals(0, probes.get())
    }

    @Test fun computeBelowThreeRegularEpisodesProbesNothing() = runBlocking {
        val seasons = listOf(
            season(
                1, "فصل اول",
                listOf(
                    episode(1, "قسمت 1"),
                    episode(2, "قسمت 2"),
                    episode(3, "تیزر")
                )
            )
        )
        val probes = AtomicInteger(0)
        assertNull(
            computeSeriesAverageDurationMinutes(seasons) {
                probes.incrementAndGet()
                minutes(45)
            }
        )
        assertEquals(0, probes.get())
    }
}
