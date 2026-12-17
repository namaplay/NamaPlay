package com.namaplay.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class Series(
    val id: Int,
    val type: String,
    val title: String,
    val description: String,
    val year: Int,
    val imdb: Double,
    val rating: Double,
    /** Season count in Persian, e.g. "1 فصل" — NOT a runtime (see DurationFormat). */
    val duration: String?,
    val image: String,
    val cover: String,
    val genres: List<Genre>,
    val country: List<Country>,
    // Verified 2026-12-06 against live responses from the app's own API
    // (https://server-hi-speed-iran.info): no vote-count field exists in any
    // endpoint (rating/imdb only), so this is 0 and hidden in the UI; parsed
    // from votes/vote_count/imdbVotes if the API ever sends one.
    val votes: Int = 0,
    // Persian title parsed from the description's "نام پارسی:" line
    // (see parseFaTitle); null when the API does not supply one.
    val faTitle: String? = null
) {
    // Convert Series to Movie for compatibility with existing UI components
    fun toMovie(): Movie {
        return Movie(
            id = id,
            type = type,
            title = title,
            description = description,
            year = year,
            imdb = imdb,
            rating = rating,
            duration = duration,
            image = image,
            cover = cover,
            genres = genres,
            sources = emptyList(), // Series don't have sources in this model
            country = country,
            votes = votes,
            faTitle = faTitle
        )
    }
}

@Serializable
data class Season(
    val id: Int,
    val title: String,
    val episodes: List<Episode>
)

@Serializable
data class Episode(
    val id: Int,
    val title: String,
    val description: String,
    /** No runtime exists for episodes in the API data (always null, see DurationFormat). */
    val duration: String?,
    val image: String,
    val sources: List<Source>
)

@Serializable
data class WatchedEpisode(
    val seriesId: Int,
    val seasonId: Int,
    val episodeId: Int,
    val watchedAt: Long = System.currentTimeMillis()
)