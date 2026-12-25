package com.namaplay.app.utils

import com.namaplay.app.data.model.Episode
import com.namaplay.app.data.model.Season
import com.namaplay.app.data.model.Source

/** Round 102: next-episode resolution for autoplay. */
object AutoplayNextEpisode {
    data class Next(val season: Season, val episode: Episode, val source: Source)

    fun find(
        seasons: List<Season>, seasonId: Int, episodeId: Int,
        preferredQuality: String?, preferredType: String?
    ): Next? {
        val flat = seasons.flatMap { s -> s.episodes.map { s to it } }
        val index = flat.indexOfFirst { (s, e) -> s.id == seasonId && e.id == episodeId }
        if (index < 0) return null
        for ((season, episode) in flat.drop(index + 1)) {
            val playable = episode.sources.filter { it.url.isNotBlank() }
            if (playable.isEmpty()) continue
            val source = playable.firstOrNull {
                it.quality == preferredQuality && it.type == preferredType
            } ?: playable.firstOrNull { it.quality == preferredQuality }
                ?: playable.firstOrNull { it.type == preferredType }
                ?: playable.first()
            return Next(season, episode, source)
        }
        return null
    }
}
