package com.namaplay.app.data.repository

import android.util.Log
import com.namaplay.app.BuildConfig
import com.namaplay.app.data.model.Movie
import com.namaplay.app.data.model.Poster
import com.namaplay.app.utils.containsPersian

/**
 * One permanent rule for promotional *movie* entries in
 * API-loaded lists: a Persian title is promotional.
 *
 * Round 135 precision: a legitimate Latin title carrying a
 * Persian parenthetical note — e.g. "Movie (نسخه پرده‌ای)" —
 * is NOT promotional. Only the title core outside (…) / […]
 * segments decides; Persian in the core (or no core at all)
 * still counts as promotional, on every surface using this
 * filter (movies, country, search).
 */
internal fun isPromotionalTitle(title: String): Boolean {
    val core = title
        .replace(Regex("""\([^)]*\)"""), " ")
        .replace(Regex("""\[[^\]]*]"""), " ")
        .trim()
    return core.isEmpty() || core.containsPersian()
}

fun isPromotional(movie: Movie): Boolean =
    isPromotionalTitle(movie.title)

/** Country and search feeds also contain series: never suppress those here. */
fun isPromotional(poster: Poster): Boolean =
    poster.isMovie() && isPromotionalTitle(poster.title)

internal fun logSkippedPromotionalTitle(title: String) {
    if (BuildConfig.DEBUG) Log.d("AdFilter", "Skipping '$title': movie title contains Persian characters")
}
