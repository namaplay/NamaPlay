package com.namaplay.app.data.repository

import android.util.Log
import com.namaplay.app.BuildConfig
import com.namaplay.app.data.model.Movie
import com.namaplay.app.data.model.Poster
import com.namaplay.app.utils.containsPersian

/** One permanent rule for promotional *movie* entries in API-loaded lists. */
fun isPromotional(movie: Movie): Boolean = movie.title.containsPersian()

/** Country and search feeds also contain series: never suppress those here. */
fun isPromotional(poster: Poster): Boolean = poster.isMovie() && poster.title.containsPersian()

internal fun logSkippedPromotionalTitle(title: String) {
    if (BuildConfig.DEBUG) Log.d("AdFilter", "Skipping '$title': movie title contains Persian characters")
}
