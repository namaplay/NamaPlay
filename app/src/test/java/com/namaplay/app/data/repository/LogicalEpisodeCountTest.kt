package com.namaplay.app.data.repository

import com.namaplay.app.data.model.Episode
import com.namaplay.app.data.model.Season
import com.namaplay.app.data.model.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Season/episode counting must de-duplicate the variant
 * tracks the catalogue returns for one logical season
 * (quality, subtitle/dub, server), however those tracks
 * number or name their episodes. Fixtures are known series:
 * Breaking Bad (62), Game of Thrones (73), Friends (236).
 */
class LogicalEpisodeCountTest {

    private var nextId = 1

    private fun episode(
        title: String,
        url: String = "https://files.example/movie.mkv"
    ): Episode = Episode(
        id = nextId++,
        title = title,
        description = "",
        duration = null,
        image = "",
        sources = listOf(Source(nextId, "720", "mkv", url))
    )

    private fun season(title: String, episodes: List<Episode>): Season =
        Season(nextId++, title, episodes)

    private val persianOrdinals = listOf(
        "اول", "دوم", "سوم", "چهارم", "پنجم", "ششم", "هفتم", "هشتم",
        "نهم", "دهم", "یازدهم", "دوازدهم", "سیزدهم", "چهاردهم",
        "پانزدهم", "شانزدهم", "هفدهم", "هجدهم", "نوزدهم", "بیستم",
        "بیست و یکم", "بیست و دوم", "بیست و سوم", "بیست و چهارم",
        "بیست و پنجم"
    )

    /** One variant track per entry in [trackSuffixes], each
     * listing the season's episodes with ordinal-word titles. */
    private fun variantSeasons(
        seasonCounts: List<Int>,
        trackSuffixes: List<String>
    ): List<Season> {
        val seasons = mutableListOf<Season>()
        seasonCounts.forEachIndexed { seasonIndex, count ->
            for (suffix in trackSuffixes) {
                seasons += season(
                    "فصل ${persianOrdinals[seasonIndex]} $suffix",
                    (1..count).map { episodeNumber ->
                        episode(
                            "قسمت ${persianOrdinals[episodeNumber - 1]} $suffix"
                        )
                    }
                )
            }
        }
        return seasons
    }

    @Test
    fun breakingBadOrdinalVariantTracksCountOnce() {
        // 7+13+13+13+16 = 62, subtitled and dubbed tracks with
        // ordinal-word episode titles: the shape that showed
        // «۵ فصل · ۱۲۴ قسمت».
        val seasons = variantSeasons(
            listOf(7, 13, 13, 13, 16),
            listOf("720 زیرنویس", "720 دوبله")
        )
        assertEquals(
            5 to 62, countLogicalSeasonsAndEpisodes(seasons)
        )
    }

    @Test
    fun gameOfThronesQualityVariantTracksCountOnce() {
        val seasons = variantSeasons(
            listOf(10, 10, 10, 10, 10, 10, 7, 6),
            listOf("720 زیرنویس", "1080 زیرنویس", "1080 دوبله")
        )
        assertEquals(
            8 to 73, countLogicalSeasonsAndEpisodes(seasons)
        )
    }

    @Test
    fun friendsNumberedVariantTracksCountOnce() {
        val counts = listOf(24, 24, 25, 24, 24, 25, 24, 24, 24, 18)
        val seasons = mutableListOf<Season>()
        counts.forEachIndexed { seasonIndex, count ->
            for (quality in listOf("480", "720")) {
                seasons += season(
                    "Season ${seasonIndex + 1} $quality",
                    (1..count).map { episode("Episode $it") }
                )
            }
        }
        assertEquals(
            10 to 236, countLogicalSeasonsAndEpisodes(seasons)
        )
    }

    @Test
    fun unnumberedTracksInDifferentLanguagesCountOnce() {
        // No numbers anywhere: Persian names beside English
        // names are still one season's tracks, not two lists.
        val seasons = listOf(
            season(
                "فصل اول زیرنویس",
                listOf("آغاز", "میانه", "پایان").map { episode(it) }
            ),
            season(
                "فصل اول دوبله",
                listOf("Beginning", "Middle", "End").map { episode(it) }
            )
        )
        assertEquals(1 to 3, countLogicalSeasonsAndEpisodes(seasons))
    }

    @Test
    fun urlNumberedTracksCountOnce() {
        val seasons = listOf(
            season(
                "فصل اول 720",
                (1..4).map {
                    episode("نام قسمت", "https://x/BB.S01E0$it.720p.mkv")
                }
            ),
            season(
                "فصل اول 1080",
                (1..4).map {
                    episode("Episode name", "https://x/BB.S01E0$it.1080p.mkv")
                }
            )
        )
        assertEquals(1 to 4, countLogicalSeasonsAndEpisodes(seasons))
    }

    @Test
    fun absoluteNumberedTrackCountsOnce() {
        // Season 5 listed as 1–16 on one track and by its
        // absolute numbers 47–62 on the other.
        val seasons = listOf(
            season(
                "فصل پنجم زیرنویس",
                (1..16).map { episode("قسمت $it") }
            ),
            season(
                "فصل پنجم دوبله",
                (47..62).map { episode("قسمت $it") }
            )
        )
        assertEquals(1 to 16, countLogicalSeasonsAndEpisodes(seasons))
    }

    @Test
    fun adjacentComplementaryTracksStillUnion() {
        // Genuinely complementary ranges stay unioned.
        val seasons = listOf(
            season("فصل اول زیرنویس", (1..5).map { episode("قسمت $it") }),
            season("فصل اول دوبله", (6..10).map { episode("قسمت $it") })
        )
        assertEquals(1 to 10, countLogicalSeasonsAndEpisodes(seasons))
    }

    @Test
    fun partialVariantTrackNeverShrinksTotal() {
        // A lagging 1080 track with only the first episodes.
        val seasons = listOf(
            season("فصل اول 720", (1..10).map { episode("قسمت $it") }),
            season("فصل اول 1080", (1..4).map { episode("قسمت $it") })
        )
        assertEquals(1 to 10, countLogicalSeasonsAndEpisodes(seasons))
    }

    @Test
    fun teaserOnlySeasonAndTeaserEpisodesExcluded() {
        val seasons = listOf(
            season(
                "فصل اول",
                listOf(episode("تیزر")) +
                    (1..3).map { episode("قسمت $it") }
            ),
            season("فصل دوم", listOf(episode("تیزر")))
        )
        assertEquals(1 to 3, countLogicalSeasonsAndEpisodes(seasons))
    }

    @Test
    fun episodeNumberOrdinalAndUrlForms() {
        assertEquals(1, parseEpisodeNumber("قسمت اول زیرنویس"))
        assertEquals(21, parseEpisodeNumber("قسمت بیست و یکم دوبله"))
        assertEquals(2, parseEpisodeNumber("قسمت دو"))
        assertEquals(3, parseEpisodeNumber("Episode Three"))
        assertEquals(12, parseEpisodeNumber("1x12"))
        assertNull(parseEpisodeNumber("1280x720"))
        assertNull(parseEpisodeNumber("Deep 2"))
        assertEquals(
            12, episodeNumberFromUrl("https://x/show.S02E12.720p.mkv")
        )
        assertEquals(
            5, episodeNumberFromUrl("https://x/show-episode-5.mkv")
        )
        assertNull(
            episodeNumberFromUrl("https://x/1280x720/poster.jpg")
        )
    }

    @Test
    fun sherlockGluedParenthesisVariantsCountOnce() {
        // Sherlock: 4 seasons, each as a subtitled track with
        // the parenthesis glued to the ordinal («فصل
        // اول(زیرنویس چسبیده)») plus a dubbed 720 track. The
        // glued parenthesis hid the ordinal, so the header
        // showed «۸ فصل · ۲۶ قسمت» for 4 seasons.
        val ordinals = listOf("اول", "دوم", "سوم", "چهارم")
        val seasons = mutableListOf<Season>()
        for (ordinal in ordinals) {
            seasons += season(
                "فصل $ordinal(زیرنویس چسبیده)",
                (1..3).map { episode("قسمت $it") }
            )
        }
        for (ordinal in ordinals) {
            seasons += season(
                "فصل $ordinal ۷۲۰ دوبله پارسی",
                (1..3).map { episode("قسمت $it") }
            )
        }
        assertEquals(4 to 12, countLogicalSeasonsAndEpisodes(seasons))
        assertEquals(
            1, parseLogicalSeasonNumber("فصل اول(زیرنویس چسبیده)")
        )
    }
}
