package com.namaplay.app.utils

import com.namaplay.app.data.model.FavoriteItem
import com.namaplay.app.data.model.Movie
import com.namaplay.app.data.model.PlaybackRecord
import com.namaplay.app.data.model.consolidatePlaybackHistory
import com.namaplay.app.data.model.mergeFavoritesForBackup
import com.namaplay.app.data.model.resavedFavorite
import com.namaplay.app.data.repository.resolvedFaTitle
import com.namaplay.app.data.repository.withResolvedFaTitle
import com.namaplay.app.notifications.FollowedSeries
import com.namaplay.app.notifications.FollowedSeriesStore
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 94 (item 2) — Persian titles ON must show the Persian name
 * everywhere a title has one. Sweep result: every display surface
 * (cards, list rows, details header, search, continue watching,
 * favourites, similar, dialogs, player, notifications) already
 * resolves through [TitleLanguage.displayTitle] with the item's
 * faTitle — the English leaks were records whose faTitle was
 * missing or had been overwritten with null:
 *
 * - StorageUtils.saveFavoriteToDatabase converted a favourite
 *   movie to the details Movie WITHOUT faTitle (details header /
 *   dialogs / player English, and the loss re-saved on re-heart).
 * - Favourites/details-cache files saved before faTitle existed
 *   were never healed, although they carry the description with
 *   the نام پارسی line.
 * - Playback/followed records carry no description, so pre-faTitle
 *   records stayed English forever; merges (playback save, backup
 *   import, favourite re-save, re-follow) could also overwrite a
 *   known faTitle with null.
 * - A stored Latin-only faTitle (old parser's duplicated original)
 *   was shown as-is with the option ON.
 *
 * Fix is at the title-resolution/storage layer: re-derive from the
 * description at every ingress, backfill description-less records
 * from siblings/favourites, and never let a merge drop a known
 * Persian title.
 */
class PersianTitlesRound94Test {

    private val description = "نام پارسی: پرورش‌دهنده\nژانر: درام"

    private fun favorite(
        id: Int = 1, type: String = "movie", faTitle: String? = null,
        description: String = this.description, pinnedAt: Long = 0L
    ) = FavoriteItem(
        id = id, type = type, title = "Breeder", description = description,
        year = 2020, imdb = 6.0, rating = 3.0, duration = null,
        image = "", cover = "", genres = emptyList(), country = emptyList(),
        faTitle = faTitle, pinnedAt = pinnedAt
    )

    private fun record(
        type: String = "series", contentId: Int = 7, episodeId: Int? = 1,
        faTitle: String? = null, updatedAt: Long = 0L, ended: Boolean = false
    ) = PlaybackRecord(
        type = type, contentId = contentId, title = "Breeder",
        faTitle = faTitle, image = "", url = "u", quality = "720",
        sourceType = null, seasonId = if (type == "series") 1 else null,
        episodeId = episodeId, updatedAt = updatedAt, ended = ended
    )

    // ---- displayTitle resolution ----

    @Test
    fun persianOnShowsPersianOffShowsOriginal() {
        assertEquals("پرورش‌دهنده",
            TitleLanguage.displayTitle(true, "Breeder", "پرورش‌دهنده"))
        assertEquals("Breeder",
            TitleLanguage.displayTitle(false, "Breeder", "پرورش‌دهنده"))
    }

    @Test
    fun latinOnlyStoredFaTitleIsNotAPersianTitle() {
        // Old parser stored the duplicated original; with the
        // option ON it must not shadow a Persian original title.
        assertEquals("پرورش‌دهنده",
            TitleLanguage.displayTitle(true, "پرورش‌دهنده", "Breeder"))
        assertEquals("Breeder",
            TitleLanguage.displayTitle(true, "Breeder", "Breeder"))
        assertEquals("Breeder",
            TitleLanguage.displayTitle(true, "Breeder", "null"))
        assertEquals("Breeder",
            TitleLanguage.displayTitle(true, "Breeder", null))
    }

    // ---- description re-derivation ----

    @Test
    fun resolvedFaTitleHealsMissingAndLatinStoredValues() {
        assertEquals("پرورش‌دهنده", resolvedFaTitle(null, description))
        assertEquals("پرورش‌دهنده", resolvedFaTitle("Breeder", description))
        // Stored Persian value survives a description with no name.
        assertEquals("پرورش‌دهنده", resolvedFaTitle("پرورش‌دهنده", "ژانر: درام"))
        assertEquals("پرورش‌دهنده", resolvedFaTitle("پرورش‌دهنده", ""))
        // No Persian name anywhere: honest null, never invented.
        assertNull(resolvedFaTitle(null, "ژانر: درام"))
        assertNull(resolvedFaTitle("Breeder", "ژانر: درام"))
        assertNull(resolvedFaTitle(null, null))
    }

    @Test
    fun withResolvedFaTitleHealsStoredCopies() {
        val healedFavorite = favorite(faTitle = null).withResolvedFaTitle()
        assertEquals("پرورش‌دهنده", healedFavorite.faTitle)

        val movie = Movie(
            id = 1, type = "movie", title = "Breeder",
            description = description, year = 2020, imdb = 6.0,
            rating = 3.0, duration = null, image = "", cover = "",
            genres = emptyList(), sources = emptyList(),
            country = emptyList(), faTitle = null
        )
        assertEquals("پرورش‌دهنده", movie.withResolvedFaTitle().faTitle)
        // Already-correct items pass through untouched (same instance).
        val correct = movie.copy(faTitle = "پرورش‌دهنده")
        assertSame(correct, correct.withResolvedFaTitle())
    }

    // ---- merges never drop a known Persian title ----

    @Test
    fun resavedFavoriteKeepsStoredFaTitle() {
        val existing = favorite(faTitle = "پرورش‌دهنده", pinnedAt = 5L)
        val resaved = resavedFavorite(favorite(faTitle = null), existing)
        assertEquals("پرورش‌دهنده", resaved.faTitle)
        assertEquals(5L, resaved.pinnedAt)
        // A fresh faTitle still wins over the stored one.
        assertEquals("نام تازه",
            resavedFavorite(favorite(faTitle = "نام تازه"), existing).faTitle)
    }

    @Test
    fun backupFavoriteMergeFillsFaTitleBothWays() {
        val localNoFa = listOf(favorite(faTitle = null))
        val importedFa = listOf(favorite(faTitle = "پرورش‌دهنده"))
        assertEquals("پرورش‌دهنده",
            mergeFavoritesForBackup(localNoFa, importedFa).favorites[0].faTitle)
        assertEquals("پرورش‌دهنده",
            mergeFavoritesForBackup(importedFa, localNoFa).favorites[0].faTitle)
    }

    @Test
    fun backupPlaybackMergeKeepsFaTitleFromEitherSide() {
        val older = record(faTitle = "پرورش‌دهنده", updatedAt = 1L)
        val newerNoFa = record(faTitle = null, updatedAt = 2L)
        val (merged, _) = BackupUtils.mergePlaybackForBackup(
            listOf(older), listOf(newerNoFa))
        assertEquals("پرورش‌دهنده", merged[0].faTitle)
        assertEquals(2L, merged[0].updatedAt)

        val (merged2, _) = BackupUtils.mergePlaybackForBackup(
            listOf(newerNoFa), listOf(older))
        assertEquals("پرورش‌دهنده", merged2[0].faTitle)
    }

    // ---- description-less records backfill ----

    @Test
    fun playbackBackfillFromSiblingAndFavorite() {
        val records = listOf(
            record(episodeId = 2, faTitle = null),
            record(episodeId = 1, faTitle = "پرورش‌دهنده"),
            record(type = "movie", contentId = 9, episodeId = null, faTitle = null),
            record(type = "movie", contentId = 10, episodeId = null, faTitle = null)
        )
        val favorites = listOf(
            favorite(id = 9, type = "movie", faTitle = "فیلم نه"),
            // A series favourite stored with the search type "serie"
            // still heals the series record of the same id.
            favorite(id = 7, type = "serie", faTitle = "سریال هفت")
        )
        val healed = StorageUtils.backfillPlaybackFaTitles(records, favorites)
        // Sibling record wins over the favourite for the series.
        assertEquals("پرورش‌دهنده", healed[0].faTitle)
        assertEquals("پرورش‌دهنده", healed[1].faTitle)
        assertEquals("فیلم نه", healed[2].faTitle)
        // Unknown everywhere stays null — never invented.
        assertNull(healed[3].faTitle)
    }

    @Test
    fun consolidatedCardShowsGroupFaTitle() {
        val groups = consolidatePlaybackHistory(listOf(
            record(episodeId = 2, faTitle = null, updatedAt = 10L),
            record(episodeId = 1, faTitle = "پرورش‌دهنده", updatedAt = 1L,
                ended = true)
        ))
        assertEquals(1, groups.size)
        // Representative (newest unfinished) and finished entry both
        // carry the series' Persian title.
        assertEquals("پرورش‌دهنده", groups[0].representative.faTitle)
        assertEquals("پرورش‌دهنده", groups[0].finishedEntry?.faTitle)
    }

    @Test
    fun followedBackfillFromFavorite() {
        val followed = listOf(
            FollowedSeries(seriesId = 7, title = "Breeder", faTitle = null),
            FollowedSeries(seriesId = 8, title = "Other", faTitle = "دیگر"),
            FollowedSeries(seriesId = 9, title = "Unknown", faTitle = null)
        )
        val favorites = listOf(
            favorite(id = 7, type = "serie", faTitle = "پرورش‌دهنده"),
            favorite(id = 8, type = "series", faTitle = "نباید جایگزین شود")
        )
        val healed = FollowedSeriesStore.backfillFollowedFaTitles(followed, favorites)
        assertEquals("پرورش‌دهنده", healed[0].faTitle)
        assertEquals("دیگر", healed[1].faTitle)
        assertNull(healed[2].faTitle)
    }

    // ---- regression guard for the conversion that dropped it ----

    @Test
    fun favoriteToDetailsMovieConversionKeepsFaTitle() {
        val storage = listOf(
            File("src/main/java/com/namaplay/app/utils/StorageUtils.kt"),
            File("app/src/main/java/com/namaplay/app/utils/StorageUtils.kt")
        ).firstOrNull { it.exists() } ?: return
        assertTrue(
            "saveFavoriteToDatabase must carry faTitle into the details Movie",
            storage.readText().contains("faTitle = favorite.faTitle")
        )
    }
}
