package com.namaplay.app.notifications

import com.namaplay.app.data.model.FavoriteItem
import com.namaplay.app.data.model.PlaybackRecord
import com.namaplay.app.data.model.Poster
import com.namaplay.app.data.model.Series
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Round 49 (item 4): the long-press follow option exists for series
 * only. The menu item is rendered from a [SeriesFollowTarget], and the
 * factories are the gate — a movie must produce null on every surface
 * (poster grids/search/country, favourites, Continue Watching/history),
 * a series must carry id/title/faTitle/poster (and the full series to
 * cache, where the surface has it).
 */
class SeriesFollowTargetRound49Test {

    private fun series() = Series(
        id = 42, type = "serie", title = "Example Series",
        description = "", year = 2024, imdb = 8.0, rating = 4.0,
        duration = null, image = "poster.jpg", cover = "cover.jpg",
        genres = emptyList(), country = emptyList(), faTitle = "سریال نمونه"
    )

    private fun poster(type: String) = Poster(
        id = 7, title = "Poster Title", type = type, description = "",
        year = 2023, imdb = 7.5, rating = 3.5, duration = null,
        image = "poster.jpg", cover = "cover.jpg",
        genres = emptyList(), sources = emptyList(), country = emptyList(),
        faTitle = "عنوان نمونه"
    )

    private fun favorite(type: String) = FavoriteItem(
        id = 9, type = type, title = "Favorite Title", description = "",
        year = 2022, imdb = 7.0, rating = 3.0, duration = null,
        image = "fav.jpg", cover = "cover.jpg",
        genres = emptyList(), country = emptyList(), faTitle = null
    )

    private fun playback(type: String) = PlaybackRecord(
        type = type, contentId = 11, title = "Watched Title",
        faTitle = "عنوان دیده‌شده", image = "watched.jpg",
        url = "", quality = "", sourceType = null
    )

    @Test
    fun `series target carries identity and cacheable series`() {
        val target = SeriesFollowTarget.fromSeries(series())
        assertEquals(42, target.seriesId)
        assertEquals("Example Series", target.title)
        assertEquals("سریال نمونه", target.faTitle)
        assertEquals("poster.jpg", target.posterUrl)
        assertEquals(42, target.cacheSeries?.invoke()?.id)
    }

    @Test
    fun `poster target only for serie posters, never movies`() {
        assertNull(SeriesFollowTarget.fromPoster(poster("movie")))
        val target = SeriesFollowTarget.fromPoster(poster("serie"))
        assertNotNull(target)
        assertEquals(7, target!!.seriesId)
        assertEquals("عنوان نمونه", target.faTitle)
        assertEquals(7, target.cacheSeries?.invoke()?.id)
    }

    @Test
    fun `favorite target only for series favorites`() {
        assertNull(SeriesFollowTarget.fromFavorite(favorite("movie")))
        val target = SeriesFollowTarget.fromFavorite(favorite("series"))
        assertNotNull(target)
        assertEquals(9, target!!.seriesId)
        assertEquals("fav.jpg", target.posterUrl)
        assertEquals(9, target.cacheSeries?.invoke()?.id)
    }

    @Test
    fun `playback target only for series entries and has no cache series`() {
        assertNull(SeriesFollowTarget.fromPlayback(playback("movie")))
        val target = SeriesFollowTarget.fromPlayback(playback("series"))
        assertNotNull(target)
        assertEquals(11, target!!.seriesId)
        assertEquals("watched.jpg", target.posterUrl)
        // History/CW carry no full series; details falls back to the
        // followed record on a notification tap.
        assertNull(target.cacheSeries)
    }
}
