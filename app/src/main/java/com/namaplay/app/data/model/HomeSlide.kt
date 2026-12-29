package com.namaplay.app.data.model

/** Page-zero catalogue items are sorted by creation time *within* each feed. */
sealed interface HomeSlide {
    val key: String
    val title: String
    /** Persian title parsed from the description's "نام پارسی:" line, or null. */
    val faTitle: String?
    /** Wide cover for TV/tablet banners. */
    val backdrop: String
    /** Portrait poster for the phone carousel (round 136:
     *  the cover's mixed aspect ratios letterboxed there). */
    val poster: String
    val imdb: Double

    data class MovieSlide(val movie: Movie) : HomeSlide {
        override val key = "movie:${movie.id}"
        override val title = movie.title
        override val faTitle = movie.faTitle
        override val backdrop = movie.cover.ifBlank { movie.image }
        override val poster = movie.image.ifBlank { movie.cover }
        override val imdb = movie.imdb
    }

    data class SeriesSlide(val series: Series) : HomeSlide {
        override val key = "series:${series.id}"
        override val title = series.title
        override val faTitle = series.faTitle
        override val backdrop = series.cover.ifBlank { series.image }
        override val poster = series.image.ifBlank { series.cover }
        override val imdb = series.imdb
    }
}

object HomeSlideOrder {
    /** Both feeds have no shared timestamp; preserve each one's newest-first order. */
    fun interleave(movies: List<Movie>, series: List<Series>, perType: Int = 8): List<HomeSlide> =
        buildList {
            repeat(perType) { index ->
                movies.getOrNull(index)?.let { add(HomeSlide.MovieSlide(it)) }
                series.getOrNull(index)?.let { add(HomeSlide.SeriesSlide(it)) }
            }
        }.distinctBy { it.key }
}
