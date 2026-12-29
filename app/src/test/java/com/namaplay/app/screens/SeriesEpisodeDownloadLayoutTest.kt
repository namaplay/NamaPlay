package com.namaplay.app.screens

import com.namaplay.app.data.model.Episode
import com.namaplay.app.data.model.Source
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Series download-sheet episode rows: no duplicate far
 * download button beside the poster's download overlay —
 * the poster thumbnail sits at that outer position with
 * copy beside it and is itself the labelled download
 * action. Watch mode and the TV inline list keep their
 * distinct actions; movie/teaser cards never had the
 * duplicate. Episode sizes carry Persian digits and
 * units in FA, clean Latin in EN.
 */
class SeriesEpisodeDownloadLayoutTest {

    private fun mainSource(rel: String): String {
        val candidates = listOf(
            File("src/main/java/com/namaplay/app/$rel"),
            File("app/src/main/java/com/namaplay/app/$rel")
        )
        return candidates.first { it.exists() }.readText()
    }

    @Test
    fun downloadSheetPosterIsOuterDownloadActionCopyBesideIt() {
        val section = mainSource("screens/SeriesEpisodeSection.kt")
        val row = section.substringAfter("fun SeriesEpisodeRow(")
        val downloadBranch = row.substringAfter(
            "// Download sheet: copy beside the poster"
        ).substringAfter(
            "if (mode == LinksSheetMode.Download) {"
        ).substringBefore("} else {")
        // Copy first, poster after it: in composition order
        // the poster is outermost, mirroring with layout
        // direction (FA left, EN right).
        val copyAt = downloadBranch.indexOf("Icons.Default.ContentCopy")
        val posterAt = downloadBranch.indexOf("EpisodePosterThumbnail(")
        assertTrue(copyAt in 0 until posterAt)
        // The card is the one download action; the poster
        // is decorative (clear overlay, no nested button),
        // and no far download icon in this branch at all.
        assertTrue(
            downloadBranch.contains("emphasizedOverlay = true")
        )
        assertFalse(
            downloadBranch.contains("onDownloadClick")
        )
        assertFalse(
            downloadBranch.contains(
                "EpisodeActionIcon(Icons.Default.Download"
            )
        )
        // Exactly one download action icon remains in the
        // row: the TV inline list's, where it is distinct
        // from the poster's play overlay.
        assertEquals(
            1,
            row.split("EpisodeActionIcon(Icons.Default.Download")
                .size - 1
        )
        // Watch mode stays play-only, TV keeps copy+download.
        assertTrue(row.contains("mode != LinksSheetMode.Watch"))
    }

    @Test
    fun cardIsOneClearDownloadActionPosterDecorative() {
        val section = mainSource("screens/SeriesEpisodeSection.kt")
        val thumbnail = section.substringAfter(
            "private fun EpisodePosterThumbnail("
        )
        // Poster keeps its size and larger clearer overlay
        // in download contexts, but no caller nests it as a
        // second button for the card's own download action.
        assertTrue(thumbnail.contains(".size(width = 72.dp, height = 54.dp)"))
        assertTrue(thumbnail.contains("if (clearOverlay) 32.dp else 28.dp"))
        assertTrue(section.contains("emphasizedOverlay = true"))
        assertFalse(
            section.contains("onDownloadClick = { onDownload")
        )
        assertFalse(
            section.contains("focusKey = \"\$focusKey-download\"")
        )
        // One clear action semantics on the card itself:
        // row (mode-aware label) and picker (download
        // label), with the card's touch/TV focus preserved.
        assertTrue(
            section.contains(
                "contentDescription = playDescription"
            )
        )
        assertTrue(
            section.contains("contentDescription =\n" +
                "                                        downloadLabel")
        )
        assertTrue(section.contains("R.string.episode_download_title"))
        assertTrue(section.contains("tvFocusItem(\"$" + "focusKey-card\")"))
    }

    @Test
    fun pickerSubtitleNamesSelectedQualityWhenAbsent() {
        assertEquals(
            "فصل اول · ۷۲۰",
            seasonPickerSubtitle("فصل اول", "۷۲۰")
        )
        // Already named (either digit script): unchanged.
        assertEquals(
            "فصل اول ۷۲۰ زیرنویس",
            seasonPickerSubtitle("فصل اول ۷۲۰ زیرنویس", "720")
        )
        assertEquals(
            "Season 1 720",
            seasonPickerSubtitle("Season 1 720", "۷۲۰")
        )
        // Server label: its number is what must be named.
        assertEquals(
            "فصل اول · (سرور سریع) · ۷۲۰",
            seasonPickerSubtitle(
                "فصل اول", "(سرور سریع) · ۷۲۰"
            )
        )
        assertEquals(
            "فصل اول ۷۲۰",
            seasonPickerSubtitle(
                "فصل اول ۷۲۰", "(سرور سریع) · ۷۲۰"
            )
        )
        assertEquals(
            "فصل اول", seasonPickerSubtitle("فصل اول", null)
        )
        assertEquals(
            "۷۲۰", seasonPickerSubtitle(null, "۷۲۰")
        )
        assertNull(seasonPickerSubtitle(null, null))
    }

    @Test
    fun movieAndTeaserCardsHaveNoDuplicateDownloadButton() {
        val movie = mainSource("screens/MovieLinksSection.kt")
        // One poster thumbnail with the mode overlay; the
        // only other download icon is the distinct
        // choose-a-link (all sources) action above the cards.
        assertEquals(
            1, movie.split("MoviePosterThumbnail(movie.image").size - 1
        )
        assertTrue(movie.contains("R.string.choose_download_link"))
        assertFalse(movie.contains("EpisodeActionIcon"))
    }

    @Test
    fun episodeSizePersianDigitsAndUnitInFa() {
        assertEquals(
            "۳۸۲٫۷ مگابایت", episodeSizeText("382.7 MB", "fa")
        )
        // CacheUtils output already carries Persian digits.
        assertEquals(
            "۳۸۲٫۷ مگابایت", episodeSizeText("۳۸۲.۷ MB", "fa")
        )
        assertEquals(
            "≈۶۲۷ مگابایت", episodeSizeText("≈627 MB", "fa")
        )
        assertEquals(
            "۱۸۷–۲۱۱ مگابایت", episodeSizeText("187–211 MB", "fa")
        )
        assertEquals(
            "۱٫۹ گیگابایت", episodeSizeText("1.9 GB", "fa")
        )
        assertNull(episodeSizeText(null, "fa"))
    }

    @Test
    fun episodeSizeCleanLatinInEn() {
        // No embedding here: the metadata line isolates
        // each segment (joinBidiMetadataSegments).
        assertEquals(
            "382.7 MB", episodeSizeText("382.7 MB", "en")
        )
        assertEquals(
            "1.9 GB", episodeSizeText("۱٫۹ GB", "en")
        )
        assertNull(episodeSizeText("  ", "en"))
    }

    // ---- selected-season download button ----

    private fun episode(id: Int, vararg sources: Source) = Episode(
        id = id, title = "Episode $id", description = "",
        duration = null, image = "", sources = sources.toList()
    )

    private fun source(
        url: String,
        size: Long? = null,
        sizeMax: Long? = null,
        approximate: Boolean = false
    ) = Source(
        quality = "720", url = url, size = size,
        sizeMax = sizeMax, sizeIsApproximate = approximate
    )

    @Test
    fun buttonOpensBatchConfirmationAndQueuesAll() {
        val section = mainSource("screens/SeriesEpisodeSection.kt")
        // Button opens the batch confirmation; confirm
        // queues every plan in NamaPlay via DownloadManager
        // (settings/gates apply in the engine), with clear
        // queued/skipped/failed result counts.
        assertTrue(
            section.contains(
                "onDownloadClick = { showDownloads = true }"
            )
        )
        assertTrue(section.contains("planSeasonBatch("))
        // Confirmation count/total cover queued episodes
        // only; skipped/unplannable are separate notes.
        assertTrue(section.contains("seasonBatchQueuedPlans("))
        assertTrue(section.contains("queuedPlans.size"))
        assertTrue(section.contains("runSeasonBatch("))
        assertTrue(section.contains(".enqueueResult("))
        assertTrue(section.contains("season_batch_summary_partial"))
        assertTrue(section.contains("season_batch_skipped_note"))
        assertTrue(section.contains("season_batch_result"))
        // Single-episode tap keeps the external flow.
        assertTrue(
            section.contains("onDownloadClick(season, episode)")
        )
        assertFalse(
            section.contains("selectedSeasonExactTotalBytes")
        )
    }

    @Test
    fun selectedSeasonButtonLabelAndSublineCensus() {
        val section = mainSource("screens/SeriesEpisodeSection.kt")
        // Label names the whole selected season; subline is
        // the reliable downloadable count plus the exact
        // total only when known (cached peek, no new probe).
        assertTrue(section.contains("R.string.download_selected_episodes"))
        assertTrue(section.contains("R.plurals.series_episode_count"))
        assertTrue(section.contains("seasonBatchSizeSummary("))
        assertTrue(section.contains("SourceSizeProbe.peek"))
        assertFalse(section.contains("SourceSizeProbe.exactSize"))
        val fa = File(
            "src/main/res/values-fa/strings.xml"
        ).takeIf { it.exists() }?.readText()
            ?: File("app/src/main/res/values-fa/strings.xml").readText()
        assertTrue(
            fa.contains(
                "دانلود همهٔ قسمت‌های فصل انتخاب‌شده"
            )
        )
        val en = File(
            "src/main/res/values/strings.xml"
        ).takeIf { it.exists() }?.readText()
            ?: File("app/src/main/res/values/strings.xml").readText()
        assertTrue(
            en.contains(
                "Download all episodes of the selected season"
            )
        )
    }

    @Test
    fun batchCardGapAtLeastEpisodeCardGap() {
        val section = mainSource("screens/SeriesEpisodeSection.kt")
        // Episode cards: 4dp vertical padding each (8dp
        // gap). Batch button carries 8dp bottom padding,
        // so its gap to episode 1 is at least that, in
        // download sheet and TV list (play sheet hides
        // the batch card; selector row keeps its gap).
        assertTrue(
            section.contains(
                ".padding(horizontal = 16.dp, vertical = 4.dp)"
            )
        )
        assertTrue(
            section.contains(
                ".padding(start = 16.dp, end = 16.dp, bottom = 8.dp)"
            )
        )
        assertTrue(
            section.contains("mode != LinksSheetMode.Watch")
        )
    }

    @Test
    fun seasonDownloadPickerRedesignCensus() {
        val section = mainSource("screens/SeriesEpisodeSection.kt")
        val picker = section.substringAfter(
            "private fun SeasonDownloadPicker("
        ).substringBefore("/** Called only for visible episodes")
        // Neutral glass cards like the episode rows, never
        // bright primary-filled buttons.
        assertTrue(picker.contains("glassFill("))
        assertTrue(picker.contains("surfaceVariant"))
        assertFalse(picker.contains("Button(onClick = { onDownload"))
        // Poster thumbnail outer, itself the download
        // action; episode still first, series poster fallback.
        assertTrue(picker.contains("EpisodePosterThumbnail("))
        assertTrue(picker.contains("episode.image"))
        assertTrue(picker.contains("posterUrl.orEmpty()"))
        // Comfortable scroll: one lazy list (subtitle and
        // summary scroll with the episodes), capped by
        // window height for landscape/large fonts, cancel
        // fixed in the confirm slot below it.
        assertTrue(picker.contains("LazyColumn("))
        assertTrue(picker.contains("heightIn(max = listMaxHeight)"))
        assertTrue(picker.contains("420.dp"))
        assertTrue(picker.contains("screenHeightDp"))
        assertTrue(picker.contains("season-download-header"))
        // Subtitle names the selected quality when absent;
        // metadata wraps instead of ellipsising.
        assertTrue(picker.contains("seasonPickerSubtitle("))
        assertTrue(picker.contains("selectedQualityLabel"))
        assertFalse(picker.contains("maxLines = 1"))
        val cancelAt = picker.indexOf("R.string.cancel")
        val confirmAt = picker.indexOf("confirmButton = {")
        assertTrue(confirmAt in 0 until cancelAt)
        assertFalse(picker.contains("verticalScroll"))
        // Clean subtitle: season/track title alone, no
        // «فصل / مسیر:» path prefix in the picker.
        assertFalse(picker.contains("season_track_value"))
        // Metadata: format, Persian-unit size, localised
        // duration — each only when known.
        assertTrue(picker.contains("episodeSizeText("))
        assertTrue(picker.contains("formatDurationText(it, language)"))
        // Poster threaded from sheet and TV list alike.
        assertTrue(
            mainSource("screens/MediaLinksSheet.kt")
                .contains("posterUrl = series.image")
        )
        assertTrue(
            mainSource("screens/SingleSeriesScreen.kt")
                .contains("posterUrl = series.image")
        )
        // Title in both locales.
        val fa = File(
            "src/main/res/values-fa/strings.xml"
        ).takeIf { it.exists() }?.readText()
            ?: File("app/src/main/res/values-fa/strings.xml").readText()
        assertTrue(fa.contains("انتخاب قسمت برای دانلود"))
        val en = File(
            "src/main/res/values/strings.xml"
        ).takeIf { it.exists() }?.readText()
            ?: File("app/src/main/res/values/strings.xml").readText()
        assertTrue(en.contains("Choose an episode to download"))
    }
}
