package com.namaplay.app.components

import com.namaplay.app.utils.SourceSizeProbe
import com.namaplay.app.utils.browserAppUserAgent
import com.namaplay.app.utils.descriptiveAppUserAgent
import java.io.File
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Round 138, item 1 — the fullscreen image quality dialog
 * shows the real size of BOTH options for download, copy
 * and share. The old local HEAD-only probe sent no
 * User-Agent (cast hosts Wikimedia/TVMaze 403 that) and
 * probed sequentially, so sizes silently vanished. Now both
 * options probe in parallel through SourceSizeProbe with
 * the descriptive app UA for cast/crew hosts, an
 * underivable size reads «حجم نامشخص» / "Size unknown",
 * and the size text renders in the dialog's own direction
 * (Persian unit reads number-then-unit in RTL order; a
 * forced LTR would flip it).
 */
class CastQualitySizeTest {

    private lateinit var server: MockWebServer

    @Before fun setUp() {
        SourceSizeProbe.clearCacheForTest()
        server = MockWebServer()
        server.start()
    }

    @After fun tearDown() {
        server.shutdown()
        SourceSizeProbe.clearCacheForTest()
    }

    private fun url(path: String) = server.url(path).toString()

    private fun source(path: String): String {
        val candidates = listOf(File(path), File("app/$path"), File("../$path"))
        return candidates.first { it.exists() }.readText()
    }

    // ---- descriptive UA: shape and wire behaviour ----

    @Test fun descriptiveUserAgentNamesAppAndInfoUrl() {
        assertTrue(descriptiveAppUserAgent.startsWith("NamaPlay/"))
        assertTrue(
            descriptiveAppUserAgent.contains(
                "(Android; https://github.com/namaplay/NamaPlay)"
            )
        )
    }

    @Test fun exactSizeSendsDescriptiveUaOnHeadAndRange() = runBlocking {
        // HEAD refused -> bounded Range fallback; the named
        // UA must ride on both requests.
        server.enqueue(MockResponse().setResponseCode(403))
        server.enqueue(
            MockResponse().setResponseCode(206)
                .setHeader("Content-Range", "bytes 0-0/31337")
                .setBody("x")
        )
        assertEquals(
            31337L,
            SourceSizeProbe.exactSize(
                url("/actor.jpg"), descriptiveAppUserAgent
            )
        )
        assertEquals(
            descriptiveAppUserAgent,
            server.takeRequest().getHeader("User-Agent")
        )
        val range = server.takeRequest()
        assertEquals("bytes=0-0", range.getHeader("Range"))
        assertEquals(
            descriptiveAppUserAgent, range.getHeader("User-Agent")
        )
    }

    @Test fun exactSizeDefaultUaUnchanged() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("Content-Length", "4242")
        )
        assertEquals(4242L, SourceSizeProbe.exactSize(url("/poster.jpg")))
        assertEquals(
            browserAppUserAgent,
            server.takeRequest().getHeader("User-Agent")
        )
    }

    @Test fun verdictUnderOneUaDoesNotAnswerForAnother() = runBlocking {
        // Descriptive UA refused outright (HEAD + Range + plain GET).
        server.enqueue(MockResponse().setResponseCode(403))
        server.enqueue(MockResponse().setResponseCode(403))
        server.enqueue(MockResponse().setResponseCode(403))
        assertNull(
            SourceSizeProbe.exactSize(
                url("/actor.jpg"), descriptiveAppUserAgent
            )
        )
        // The cached failure must not poison the default-UA
        // probe of the same URL.
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("Content-Length", "777")
        )
        assertEquals(777L, SourceSizeProbe.exactSize(url("/actor.jpg")))
        assertEquals(4, server.requestCount)
    }

    @Test fun bothOptionsProbeInParallel() = runBlocking {
        // Two slow HEADs: parallel probing finishes well
        // under twice the single delay.
        repeat(2) {
            server.enqueue(
                MockResponse().setResponseCode(200)
                    .setHeader("Content-Length", "1000")
                    .setBodyDelay(600, java.util.concurrent.TimeUnit.MILLISECONDS)
            )
        }
        val started = System.currentTimeMillis()
        val higher = async {
            SourceSizeProbe.exactSize(
                url("/higher.jpg"), descriptiveAppUserAgent
            )
        }
        val smaller = async {
            SourceSizeProbe.exactSize(
                url("/smaller.jpg"), descriptiveAppUserAgent
            )
        }
        assertEquals(1000L, higher.await())
        assertEquals(1000L, smaller.await())
        assertTrue(
            "took ${System.currentTimeMillis() - started}ms",
            System.currentTimeMillis() - started < 1100
        )
    }

    // ---- viewer wiring: all three actions, honest fallback ----

    @Test fun viewerProbesBothOptionsInParallelForAllActions() {
        val viewer = source(
            "src/main/java/com/namaplay/app/components/" +
                "FullscreenImageViewer.kt"
        )
        // Old sequential no-UA probe is gone.
        assertFalse(viewer.contains("probeContentLength"))
        // Both options through SourceSizeProbe, in parallel.
        assertEquals(
            2, viewer.split("SourceSizeProbe.exactSize(").size - 1
        )
        assertTrue(viewer.contains("coroutineScope {"))
        assertTrue(viewer.contains("val original = async {"))
        assertTrue(viewer.contains("val smaller = async {"))
        // Descriptive UA only for cast/crew hosts.
        assertTrue(viewer.contains("if (isCastCrewImage) {"))
        assertTrue(viewer.contains("descriptiveAppUserAgent"))
        // Download, copy and share all enter through the
        // same probed quality dialog.
        assertTrue(
            viewer.contains("startPosterAction(PosterAction.DOWNLOAD)")
        )
        assertTrue(
            viewer.contains("startPosterAction(PosterAction.COPY)")
        )
        assertTrue(
            viewer.contains("startPosterAction(PosterAction.SHARE)")
        )
    }

    @Test fun unknownSizeIsHonestAndSizeTextKeepsDialogDirection() {
        val viewer = source(
            "src/main/java/com/namaplay/app/components/" +
                "FullscreenImageViewer.kt"
        )
        // Both rows fall back to the unknown text; the row
        // always renders its size (non-null).
        assertEquals(
            2, viewer.split("?: unknownSizeText").size - 1
        )
        assertTrue(viewer.contains("R.string.image_size_unknown"))
        assertTrue(viewer.contains("sizeText: String,"))
        assertFalse(viewer.contains("sizeText: String?"))
        // Hybrid Persian units: the size («۱٫۲ مگابایت») must
        // NOT be forced LTR (that flips the unit ahead of
        // its number); it renders in the dialog's direction,
        // single-line so the longer unit never grows the row.
        assertFalse(
            viewer.contains(
                "LocalLayoutDirection provides LayoutDirection.Ltr"
            )
        )
        assertTrue(viewer.contains("softWrap = false"))
        val fa = source("src/main/res/values-fa/strings.xml")
        val en = source("src/main/res/values/strings.xml")
        assertTrue(
            fa.contains(
                "<string name=\"image_size_unknown\">حجم نامشخص</string>"
            )
        )
        assertTrue(
            en.contains(
                "<string name=\"image_size_unknown\">Size unknown</string>"
            )
        )
    }
}
