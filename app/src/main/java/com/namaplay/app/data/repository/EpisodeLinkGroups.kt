package com.namaplay.app.data.repository

import com.namaplay.app.data.model.Episode
import com.namaplay.app.data.model.EpisodeQualityLinks
import com.namaplay.app.data.model.Season
import java.util.Locale

/** Keeps download-link grouping/order independent of the clipboard and Compose UI. */
object EpisodeLinkGroups {
    fun forSeason(season: Season): List<EpisodeQualityLinks> {
        val groups = linkedMapOf<String, MutableGroup>()
        for (episode in orderedEpisodes(season.episodes)) {
            // Several sources of the same quality can exist; ignore only identical links
            // within one episode, not across different episodes.
            val seenInEpisode = mutableSetOf<Pair<String, String>>()
            for (source in episode.sources) {
                val url = source.url.trim()
                if (url.isEmpty()) continue
                // Same canonical key as movie groups: sanitised
                // quality, "( سرور دوم )" ignored, so one quality
                // is one group, not one per server suffix.
                val quality = com.namaplay.app.utils.sanitizeSourceQuality(source.quality.trim())
                val key = com.namaplay.app.data.model.MovieSourceGroups.groupKey(source.quality)
                    .ifEmpty { quality.lowercase(Locale.ROOT) }
                if (!seenInEpisode.add(key to url)) continue
                groups.getOrPut(key) { MutableGroup(quality) }.links.add(url)
            }
        }
        return groups.values.map { EpisodeQualityLinks(it.quality, it.links.toList()) }
    }

    /**
     * Shared display/download order (round 110): numbered
     * episodes ascending (stable for duplicates), then
     * unnumbered episodes (teaser/specials) in their API
     * order. Before, ONE unnumbered episode disabled sorting
     * for the whole season, leaving a reversed numbered list
     * reversed. With no numbered episodes the API order is
     * preserved exactly.
     */
    fun orderedEpisodes(episodes: List<Episode>): List<Episode> =
        episodes.withIndex()
            .sortedWith(
                compareBy<IndexedValue<Episode>> {
                    parseEpisodeNumber(it.value.title) ?: Int.MAX_VALUE
                }.thenBy { it.index }
            )
            .map { it.value }

    private class MutableGroup(val quality: String, val links: MutableList<String> = mutableListOf())
}
