package com.namaplay.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class SearchResult(
    val posters: List<Poster>
)

@Serializable
data class Poster(
    val id: Int,
    val title: String,
    val type: String,
    val description: String,
    val year: Int,
    val imdb: Double,
    val rating: Double,
    val duration: String?,
    val image: String,
    val cover: String,
    val genres: List<Genre>,
    val sources: List<Source>,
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
    // Convert Poster to Movie for compatibility with existing UI components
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
            sources = sources,
            country = country,
            votes = votes,
            faTitle = faTitle
        )
    }

    // Convert Poster to Series for compatibility with existing UI components
    fun toSeries(): Series {
        return Series(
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
            country = country,
            votes = votes,
            faTitle = faTitle
        )
    }
    
    // Check if this is a movie
    fun isMovie(): Boolean {
        return type == "movie"
    }
    
    // Check if this is a series
    fun isSeries(): Boolean {
        return type == "serie"
    }
}