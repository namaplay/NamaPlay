package com.namaplay.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class Series(
    val id: Int,
    val type: String,
    val title: String,
    // Non-identity defaults, as Movie/FavoriteItem.
    val description: String = "",
    val year: Int = 0,
    val imdb: Double = 0.0,
    val rating: Double = 0.0,
    /** Season count in Persian, e.g. "1 فصل" — NOT a runtime (see DurationFormat). */
    val duration: String? = null,
    val image: String = "",
    val cover: String = "",
    val genres: List<Genre> = emptyList(),
    val country: List<Country> = emptyList(),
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