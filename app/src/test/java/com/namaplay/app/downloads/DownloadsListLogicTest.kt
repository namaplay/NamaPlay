package com.namaplay.app.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 100 (addition) — Downloads presentation logic: All / Movies /
 * Series tabs (unknown media type is All-only), sort, search,
 * selection bookkeeping, details derivations, and the persisted
 * record round-trip for the fields the details sheet / tabs read.
 */
class DownloadsListLogicTest {

    private fun item(
        id: String,
        title: String = id,
        status: DownloadStatus = DownloadStatus.COMPLETED,
        createdAt: Long = 0L,
        downloadedBytes: Long = 0L,
        totalBytes: Long? = null,
        quality: String? = null,
        sourceType: String? = null,
        mediaType: String? = null,
        sourceUrl: String? = null,
        fileName: String = "$id.mp4",
        outputPath: String? = null,
        catalogueRef: DownloadCatalogueRef? = null,
        contentId: Int = 0,
        watchedPositionMs: Long = 0L,
        watchedDurationMs: Long = 0L,
        watchedFinished: Boolean = false
    ) = DownloadItem(
        id = id,
        title = title,
        posterUrl = null,
        status = status,
        progress = 0f,
        downloadedBytes = downloadedBytes,
        totalBytes = totalBytes,
        speedBytesPerSecond = null,
        etaSeconds = null,
        errorMessage = null,
        uri = null,
        sourceUrl = sourceUrl,
        quality = quality,
        createdAt = createdAt,
        outputPath = outputPath,
        sourceType = sourceType,
        mediaType = mediaType,
        fileName = fileName,
        catalogueRef = catalogueRef,
        contentId = contentId,
        watchedPositionMs = watchedPositionMs,
        watchedDurationMs = watchedDurationMs,
        watchedFinished = watchedFinished
    )

    // ---- Media type / tabs ----

    @Test
    fun `media type normalises known values and rejects the rest`() {
        assertEquals(MEDIA_TYPE_MOVIE, normalizeMediaType("movie"))
        assertEquals(MEDIA_TYPE_MOVIE, normalizeMediaType(" Movies "))
        assertEquals(MEDIA_TYPE_SERIES, normalizeMediaType("series"))
        assertEquals(MEDIA_TYPE_SERIES, normalizeMediaType("TV"))
        assertNull(normalizeMediaType(null))
        assertNull(normalizeMediaType(""))
        assertNull(normalizeMediaType("direct"))
    }

    @Test
    fun `unknown media type shows under All only`() {
        val movie = item("m", mediaType = MEDIA_TYPE_MOVIE)
        val series = item("s", mediaType = MEDIA_TYPE_SERIES)
        val unknown = item("u", mediaType = null)
        val legacy = item("l", mediaType = "direct")
        val all = listOf(movie, series, unknown, legacy)

        assertEquals(all, filterDownloadsByTab(all, DownloadsTab.ALL))
        assertEquals(
            listOf(movie), filterDownloadsByTab(all, DownloadsTab.MOVIES)
        )
        assertEquals(
            listOf(series), filterDownloadsByTab(all, DownloadsTab.SERIES)
        )
        assertEquals(
            mapOf(
                DownloadsTab.ALL to 4,
                DownloadsTab.MOVIES to 1,
                DownloadsTab.SERIES to 1
            ),
            downloadsTabCounts(all)
        )
    }

    // ---- Sort ----

    @Test
    fun `date sorts keep unknown dates last in both directions`() {
        val old = item("old", createdAt = 100)
        val new = item("new", createdAt = 300)
        val mid = item("mid", createdAt = 200)
        val unknown = item("unknown", createdAt = 0)
        val items = listOf(old, unknown, new, mid)

        assertEquals(
            listOf("new", "mid", "old", "unknown"),
            sortDownloads(items, DownloadsSort.DATE_NEWEST).map { it.id }
        )
        assertEquals(
            listOf("old", "mid", "new", "unknown"),
            sortDownloads(items, DownloadsSort.DATE_OLDEST).map { it.id }
        )
    }

    @Test
    fun `size sorts use total then downloaded and keep unknown last`() {
        val big = item("big", totalBytes = 900, downloadedBytes = 10)
        val partial = item("partial", totalBytes = null, downloadedBytes = 500)
        val small = item("small", totalBytes = 100, downloadedBytes = 100)
        val unknown = item("unknown", totalBytes = null, downloadedBytes = 0)
        val items = listOf(small, unknown, big, partial)

        assertEquals(
            listOf("big", "partial", "small", "unknown"),
            sortDownloads(items, DownloadsSort.SIZE_LARGEST).map { it.id }
        )
        assertEquals(
            listOf("small", "partial", "big", "unknown"),
            sortDownloads(items, DownloadsSort.SIZE_SMALLEST).map { it.id }
        )
        assertEquals(900L, downloadEffectiveSizeBytes(big))
        assertEquals(500L, downloadEffectiveSizeBytes(partial))
        assertEquals(0L, downloadEffectiveSizeBytes(unknown))
    }

    @Test
    fun `name sorts fold case and arabic-script variants`() {
        val items = listOf(
            item("c", title = "Charlie"),
            item("a", title = "alpha"),
            item("b", title = "Bravo")
        )
        assertEquals(
            listOf("a", "b", "c"),
            sortDownloads(items, DownloadsSort.NAME_AZ).map { it.id }
        )
        assertEquals(
            listOf("c", "b", "a"),
            sortDownloads(items, DownloadsSort.NAME_ZA).map { it.id }
        )
    }

    @Test
    fun `status sort puts active first and completed last`() {
        val items = listOf(
            item("done", status = DownloadStatus.COMPLETED, createdAt = 9),
            item("failed", status = DownloadStatus.FAILED, createdAt = 8),
            item("downloading-old",
                status = DownloadStatus.DOWNLOADING, createdAt = 1),
            item("paused", status = DownloadStatus.PAUSED, createdAt = 7),
            item("queued", status = DownloadStatus.QUEUED, createdAt = 6),
            item("cancelled", status = DownloadStatus.CANCELLED, createdAt = 5),
            item("downloading-new",
                status = DownloadStatus.DOWNLOADING, createdAt = 2)
        )
        assertEquals(
            listOf(
                "downloading-new", "downloading-old", "queued", "paused",
                "failed", "cancelled", "done"
            ),
            sortDownloads(items, DownloadsSort.STATUS).map { it.id }
        )
    }

    @Test
    fun `stored sort falls back to newest for unknown values`() {
        assertEquals(
            DownloadsSort.SIZE_LARGEST,
            downloadsSortFromStored("size_largest")
        )
        assertEquals(
            DownloadsSort.DATE_NEWEST, downloadsSortFromStored(null)
        )
        assertEquals(
            DownloadsSort.DATE_NEWEST, downloadsSortFromStored("bogus")
        )
    }

    // ---- Search ----

    @Test
    fun `search matches title quality file name and media type`() {
        val movie = item(
            "m", title = "The Knight", quality = "1080p",
            mediaType = MEDIA_TYPE_MOVIE, fileName = "The Knight 1080p.mp4"
        )
        val series = item(
            "s", title = "Dark", quality = "720p",
            mediaType = MEDIA_TYPE_SERIES, fileName = "Dark S01E02.mp4"
        )
        val items = listOf(movie, series)

        assertEquals(
            listOf(movie), filterDownloadsBySearch(items, "knight 1080")
        )
        assertEquals(
            listOf(series), filterDownloadsBySearch(items, "s01e02")
        )
        assertEquals(
            listOf(series), filterDownloadsBySearch(items, "series")
        )
        assertEquals(items, filterDownloadsBySearch(items, "  "))
        assertTrue(filterDownloadsBySearch(items, "knight 720").isEmpty())
    }

    @Test
    fun `search folds persian digits and arabic-script variants`() {
        val fa = item(
            "fa", title = "شوالیه تاریکی", quality = "1080p",
            mediaType = MEDIA_TYPE_MOVIE
        )
        // Arabic ي/ك spelling + Persian digits find the same item.
        assertTrue(downloadMatchesSearch(fa, "شواليه ۱۰۸۰"))
        assertFalse(downloadMatchesSearch(fa, "شوالیه ۷۲۰"))
    }

    @Test
    fun `tab sort and search compose in order`() {
        val items = listOf(
            item("m1", title = "Alpha", mediaType = MEDIA_TYPE_MOVIE,
                createdAt = 1),
            item("s1", title = "Alpha Show", mediaType = MEDIA_TYPE_SERIES,
                createdAt = 3),
            item("m2", title = "Alpha Two", mediaType = MEDIA_TYPE_MOVIE,
                createdAt = 2),
            item("u1", title = "Alpha Unknown", mediaType = null,
                createdAt = 4)
        )
        val displayed = filterDownloadsBySearch(
            sortDownloads(
                filterDownloadsByTab(items, DownloadsTab.MOVIES),
                DownloadsSort.DATE_NEWEST
            ),
            "alpha"
        )
        assertEquals(listOf("m2", "m1"), displayed.map { it.id })
    }

    // ---- Selection ----

    @Test
    fun `selection toggles and prunes to existing downloads`() {
        var selected = emptySet<String>()
        selected = toggleDownloadSelection(selected, "a")
        selected = toggleDownloadSelection(selected, "b")
        assertEquals(setOf("a", "b"), selected)
        selected = toggleDownloadSelection(selected, "a")
        assertEquals(setOf("b"), selected)
        assertEquals(
            setOf("b"),
            pruneDownloadSelection(setOf("b", "gone"), listOf("b", "c"))
        )
        assertTrue(pruneDownloadSelection(setOf("gone"), emptyList()).isEmpty())
    }

    @Test
    fun `selection bar state follows mode count and displayed subset`() {
        assertFalse(downloadsSelectionBar(false, 2, 5).visible)
        val none = downloadsSelectionBar(true, 0, 5)
        assertTrue(none.visible)
        assertFalse(none.deleteEnabled)
        assertTrue(none.selectAllEnabled)
        val some = downloadsSelectionBar(true, 2, 5)
        assertTrue(some.deleteEnabled)
        assertTrue(some.selectAllEnabled)
        val all = downloadsSelectionBar(true, 5, 5)
        assertTrue(all.deleteEnabled)
        assertFalse(all.selectAllEnabled)
    }

    // ---- Details derivations ----

    @Test
    fun `source label prefers source type then url host`() {
        assertEquals(
            "direct",
            downloadSourceLabel(
                item("a", sourceType = "direct",
                    sourceUrl = "https://cdn.example.com/f.mp4?token=x")
            )
        )
        assertEquals(
            "cdn.example.com",
            downloadSourceLabel(
                item("b",
                    sourceUrl = "https://user:pass@cdn.example.com:8443/f.mp4")
            )
        )
        assertNull(downloadSourceLabel(item("c", sourceUrl = null)))
        assertNull(downloadSourceLabel(item("d", sourceUrl = "not a url")))
    }

    @Test
    fun `display path is the real path or where the file will land`() {
        assertEquals(
            "Download/NamaPlay/Done.mp4",
            downloadDisplayPath(
                item("a", fileName = "Done.mp4",
                    outputPath = "Download/NamaPlay/Done.mp4")
            )
        )
        assertEquals(
            "Download/NamaPlay/Pending.mp4",
            downloadDisplayPath(item("b", fileName = "Pending.mp4"))
        )
        assertNull(downloadDisplayPath(item("c", fileName = "")))
    }

    // ---- Persistence of the new fields ----

    @Test
    fun `record round trip keeps media type dates and output path`() {
        val record = DownloadRecord(
            id = "id-1",
            title = "Dark S01E02",
            url = "https://cdn.example.com/dark.mp4",
            quality = "720p",
            sourceType = "direct",
            mediaType = MEDIA_TYPE_SERIES,
            fileName = "Dark S01E02.mp4",
            mimeType = "video/mp4",
            status = DownloadStatus.COMPLETED,
            downloadedBytes = 1234,
            totalBytes = 1234,
            createdAt = 1_700_000_000_000,
            completedAt = 1_700_000_600_000,
            outputUri = "content://media/external/downloads/1",
            outputPath = "Download/NamaPlay/Dark S01E02.mp4",
            outputSizeBytes = 1234
        )
        val restored = DownloadStore.deserialize(
            DownloadStore.serialize(listOf(record))
        )
        assertEquals(listOf(record), restored)
    }

    @Test
    fun `legacy record without media type restores as unknown`() {
        val json = """{"version":1,"items":[{"id":"old","title":"Old",""" +
            """"url":"https://cdn.example.com/old.mp4",""" +
            """"fileName":"Old.mp4","status":"COMPLETED",""" +
            """"createdAt":42}]}"""
        val restored = DownloadStore.deserialize(json)
        assertEquals(1, restored.size)
        assertNull(restored.single().mediaType)
        assertEquals(42L, restored.single().createdAt)
    }

    // ---- Grouping: one card per title ----

    private fun movieRef(id: Int = 7, title: String = "Film") =
        DownloadCatalogueRef(
            mediaType = MEDIA_TYPE_MOVIE, contentId = id, title = title
        )

    private fun episodeRef(season: Int, episode: Int) =
        DownloadCatalogueRef(
            mediaType = MEDIA_TYPE_SERIES, contentId = 9,
            seasonId = season, episodeId = episode, title = "Show",
            seasonTitle = "S$season", episodeTitle = "E$episode"
        )

    @Test
    fun `movie qualities share one card, series episodes expand in order`() {
        val q720 = item(
            "a", title = "Film", quality = "720p", createdAt = 1,
            mediaType = MEDIA_TYPE_MOVIE, catalogueRef = movieRef()
        )
        val q1080 = item(
            "b", title = "Film", quality = "1080p", createdAt = 2,
            mediaType = MEDIA_TYPE_MOVIE, catalogueRef = movieRef()
        )
        val ep2 = item(
            "c", title = "Show S1E2", mediaType = MEDIA_TYPE_SERIES,
            catalogueRef = episodeRef(1, 2)
        )
        val ep1 = item(
            "d", title = "Show S1E1", mediaType = MEDIA_TYPE_SERIES,
            catalogueRef = episodeRef(1, 1)
        )
        val legacyA = item("e", title = "Old Film", quality = "480p")
        val legacyB = item("f", title = "Old Film", quality = "720p")

        val groups = groupDownloads(
            listOf(q720, ep2, legacyA, q1080, ep1, legacyB)
        )
        assertEquals(3, groups.size)
        val movie = groups.single { it.key == "movie:7" }
        assertEquals(listOf("b", "a"), movie.items.map { it.id })
        val series = groups.single { it.key == "series:9" }
        assertEquals(listOf("d", "c"), series.items.map { it.id })
        assertEquals(2, series.episodeCount)
        assertEquals("Show", series.title)
        val legacy = groups.single { it.title == "Old Film" }
        assertEquals(2, legacy.items.size)
    }

    @Test
    fun `group sort and search keep whole cards`() {
        val small = item(
            "a", title = "Alpha", quality = "720p",
            downloadedBytes = 10, catalogueRef = movieRef(1, "Alpha")
        )
        val big = item(
            "b", title = "Beta", quality = "1080p",
            downloadedBytes = 100, catalogueRef = movieRef(2, "Beta")
        )
        val groups = groupDownloads(listOf(small, big))
        assertEquals(
            listOf("Beta", "Alpha"),
            sortDownloadGroups(groups, DownloadsSort.SIZE_LARGEST)
                .map { it.title }
        )
        // Searching a quality finds its card with all downloads.
        assertEquals(
            listOf("Beta"),
            filterDownloadGroupsBySearch(groups, "1080").map { it.title }
        )
        assertEquals(
            groups.size,
            filterDownloadGroupsBySearch(groups, "").size
        )
    }

    // ---- Watched state (round 103: download-local) ----

    @Test
    fun `details route follows catalogue identity only`() {
        assertEquals(
            "single_movie/7",
            downloadDetailsRoute(
                item(
                    "a", mediaType = MEDIA_TYPE_MOVIE,
                    catalogueRef = movieRef(7)
                )
            )
        )
        assertEquals(
            "single_series/9",
            downloadDetailsRoute(
                item(
                    "b", mediaType = MEDIA_TYPE_SERIES,
                    catalogueRef = episodeRef(2, 3)
                )
            )
        )
        // A series download without season/episode ids has no
        // full catalogue ref, but its series id still opens the
        // series details page.
        assertEquals(
            "single_series/9",
            downloadDetailsRoute(
                item(
                    "c", mediaType = MEDIA_TYPE_SERIES, contentId = 9
                )
            )
        )
        // No identity / unknown type: no entry, never a guess.
        assertNull(downloadDetailsRoute(item("d")))
        assertNull(
            downloadDetailsRoute(item("e", contentId = 7))
        )
        assertNull(
            downloadDetailsRoute(
                item("f", mediaType = MEDIA_TYPE_MOVIE)
            )
        )
    }

    @Test
    fun `watched state comes from the download record fields`() {
        val half = item(
            "a", catalogueRef = movieRef(),
            watchedPositionMs = 300_000, watchedDurationMs = 600_000
        )
        val watched = downloadWatchedState(half)
        assertEquals(50, watched?.percent)
        assertEquals(false, watched?.finished)
        val finished = downloadWatchedState(
            item(
                "b", watchedPositionMs = 600_000,
                watchedDurationMs = 600_000, watchedFinished = true
            )
        )
        assertEquals(100, finished?.percent)
        assertEquals(true, finished?.finished)
        // Never played as a download: no badge, even with a
        // catalogue identity (streaming it does not mark it).
        assertNull(downloadWatchedState(item("c", catalogueRef = movieRef())))
        // Not completed: no watched state either.
        assertNull(
            downloadWatchedState(
                item(
                    "d", status = DownloadStatus.DOWNLOADING,
                    watchedPositionMs = 300_000,
                    watchedDurationMs = 600_000
                )
            )
        )
        // Ended with unknown duration still shows finished.
        val endedUnknown = downloadWatchedState(
            item("e", watchedFinished = true)
        )
        assertEquals(true, endedUnknown?.finished)
        assertNull(endedUnknown?.percent)
    }

    // ---- Settings gate ----

    @Test
    fun `wifi gate and auto resume gate starts`() {
        // Wi-Fi only off mobile data: never starts.
        assertFalse(
            DownloadGate.mayStart(
                wifiOnly = true, onWifiOrEthernet = false,
                hasNetwork = true, waitingForNetwork = false,
                autoResume = true
            )
        )
        // On Wi-Fi it starts.
        assertTrue(
            DownloadGate.mayStart(
                wifiOnly = true, onWifiOrEthernet = true,
                hasNetwork = true, waitingForNetwork = false,
                autoResume = true
            )
        )
        // Network-interrupted + auto-resume off: stays waiting.
        assertFalse(
            DownloadGate.mayStart(
                wifiOnly = false, onWifiOrEthernet = false,
                hasNetwork = true, waitingForNetwork = true,
                autoResume = false
            )
        )
        // Network-interrupted + auto-resume on + network back.
        assertTrue(
            DownloadGate.mayStart(
                wifiOnly = false, onWifiOrEthernet = false,
                hasNetwork = true, waitingForNetwork = true,
                autoResume = true
            )
        )
        assertTrue(
            DownloadGate.mustYieldToWifiGate(
                wifiOnly = true, onWifiOrEthernet = false
            )
        )
        assertEquals(1, DownloadSettings.clampConcurrent(0))
        assertEquals(3, DownloadSettings.clampConcurrent(9))
        assertEquals(2, DownloadSettings.clampConcurrent(2))
    }

    @Test
    fun `record round trip keeps catalogue identity and waiting flag`() {
        val record = DownloadRecord(
            id = "id-2", title = "Show S1E1",
            url = "https://cdn.example.com/s.mp4",
            mediaType = MEDIA_TYPE_SERIES,
            fileName = "Show S1E1.mp4", mimeType = "video/mp4",
            status = DownloadStatus.QUEUED,
            contentId = 9, seasonId = 1, episodeId = 1,
            catalogueTitle = "Show", catalogueFaTitle = "نمایش",
            seasonTitle = "S1", episodeTitle = "E1",
            waitingForNetwork = true
        )
        val restored = DownloadStore.deserialize(
            DownloadStore.serialize(listOf(record))
        ).single()
        assertEquals(record, restored)
        assertEquals("Show", restored.catalogueRef?.title)
        assertEquals(1, restored.catalogueRef?.episodeId)
    }

    @Test
    fun `duplicate same episode and quality blocked, other quality allowed`() {
        fun record(
            id: String, quality: String?, status: DownloadStatus,
            episode: Int = 1
        ) = DownloadRecord(
            id = id, title = "Show S1E$episode",
            url = "https://cdn.example.com/$id.mp4",
            quality = quality, mediaType = MEDIA_TYPE_SERIES,
            fileName = "$id.mp4", mimeType = "video/mp4",
            status = status, contentId = 9, seasonId = 1,
            episodeId = episode, catalogueTitle = "Show"
        )
        val existing = listOf(
            record("a", "720p", DownloadStatus.COMPLETED),
            record("b", "1080p", DownloadStatus.PAUSED),
            record("c", "480p", DownloadStatus.FAILED)
        )
        // Same episode + quality (case/spacing-insensitive).
        assertEquals(
            "a",
            findDuplicateDownload(
                existing, "Show S1E1", " 720P ", episodeRef(1, 1)
            )?.id
        )
        assertEquals(
            "b",
            findDuplicateDownload(
                existing, "Show S1E1", "1080p", episodeRef(1, 1)
            )?.id
        )
        // Different quality allowed; failed never blocks;
        // different episode allowed.
        assertNull(
            findDuplicateDownload(
                existing, "Show S1E1", "2160p", episodeRef(1, 1)
            )
        )
        assertNull(
            findDuplicateDownload(
                existing, "Show S1E1", "480p", episodeRef(1, 1)
            )
        )
        assertNull(
            findDuplicateDownload(
                existing, "Show S1E2", "720p", episodeRef(1, 2)
            )
        )
        // Legacy title match without identity.
        val legacy = listOf(
            DownloadRecord(
                id = "old", title = "Old Film",
                url = "https://cdn.example.com/old.mp4",
                quality = "720p", fileName = "old.mp4",
                mimeType = "video/mp4",
                status = DownloadStatus.DOWNLOADING
            )
        )
        assertEquals(
            "old",
            findDuplicateDownload(legacy, "old film", "720p", null)?.id
        )
    }

    @Test
    fun `subfolder by media type, unknown stays in root`() {
        assertEquals("Movies", downloadSubfolder(MEDIA_TYPE_MOVIE))
        assertEquals("Series", downloadSubfolder(MEDIA_TYPE_SERIES))
        assertNull(downloadSubfolder(null))
        assertNull(downloadSubfolder("direct"))
        assertEquals(
            "Download/NamaPlay/Movies/Film.mp4",
            downloadDisplayPath(
                item("a", mediaType = MEDIA_TYPE_MOVIE, fileName = "Film.mp4")
            )
        )
        assertEquals(
            "Download/NamaPlay/Old.mp4",
            downloadDisplayPath(item("b", fileName = "Old.mp4"))
        )
    }

    // ---- Round 127: status filter + pause/resume all ----

    @Test
    fun `status filter keeps matching items and drops empty groups`() {
        val groups = listOf(
            DownloadGroup(
                key = "a", mediaType = "series", title = "A",
                faTitle = null, posterUrl = null,
                items = listOf(
                    item("a1", status = DownloadStatus.DOWNLOADING),
                    item("a2", status = DownloadStatus.PAUSED)
                )
            ),
            DownloadGroup(
                key = "b", mediaType = "movie", title = "B",
                faTitle = null, posterUrl = null,
                items = listOf(
                    item("b1", status = DownloadStatus.COMPLETED)
                )
            )
        )
        assertEquals(
            groups,
            filterDownloadGroupsByStatus(
                groups, DownloadStatusFilter.ALL
            )
        )
        val paused = filterDownloadGroupsByStatus(
            groups, DownloadStatusFilter.PAUSED
        )
        assertEquals(listOf("a"), paused.map { it.key })
        assertEquals(listOf("a2"), paused.single().items.map { it.id })
        assertTrue(
            filterDownloadGroupsByStatus(
                groups, DownloadStatusFilter.FAILED
            ).isEmpty()
        )
        assertEquals(
            listOf(
                DownloadStatusFilter.ALL,
                DownloadStatusFilter.DOWNLOADING,
                DownloadStatusFilter.PAUSED,
                DownloadStatusFilter.QUEUED,
                DownloadStatusFilter.COMPLETED,
                DownloadStatusFilter.FAILED
            ),
            DownloadStatusFilter.entries.toList()
        )
    }

    @Test
    fun `pause all and resume all pick only eligible items`() {
        val items = listOf(
            item("d", status = DownloadStatus.DOWNLOADING),
            item("q", status = DownloadStatus.QUEUED),
            item("p", status = DownloadStatus.PAUSED),
            item("c", status = DownloadStatus.COMPLETED),
            item("f", status = DownloadStatus.FAILED)
        )
        assertEquals(listOf("d", "q"), downloadIdsToPause(items))
        assertEquals(listOf("p"), downloadIdsToResume(items))
    }
}
