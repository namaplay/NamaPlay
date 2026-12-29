package com.namaplay.app.components

import com.namaplay.app.utils.formatLocalizedSizeText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Download-options dialog: no duplicate heading, actions
 * scroll under the fixed header with cancel fixed below,
 * equal-height single-line auto-fit buttons, Persian size
 * units in FA. Shared by movie/series/teaser.
 */
class DownloadOptionsDialogLayoutTest {

    private fun mainSource(rel: String): String {
        val candidates = listOf(
            File("src/main/java/com/namaplay/app/$rel"),
            File("app/src/main/java/com/namaplay/app/$rel")
        )
        return candidates.first { it.exists() }.readText()
    }

    @Test
    fun noDuplicateHeadingAndScrollStructure() {
        val dialog = mainSource(
            "components/DownloadOptionsDialog.kt"
        )
        val body = dialog.substringAfter(
            "fun DownloadOptionsDialog("
        )
        // Title once; the old mid-list heading repeated it.
        assertFalse(body.contains("SectionHeading"))
        assertEquals(
            1,
            body.split("download_options_title").size - 1
        )
        // Actions scroll in the text slot; cancel is the
        // fixed confirm button below the scroll.
        val textAt = body.indexOf("text = {")
        val scrollAt = body.indexOf(".verticalScroll(")
        val confirmAt = body.indexOf("confirmButton = {")
        val cancelAt = body.indexOf("R.string.cancel")
        assertTrue(textAt in 0 until scrollAt)
        assertTrue(scrollAt < confirmAt)
        assertTrue(confirmAt < cancelAt)
        // Copy link is the first scrolling action.
        assertTrue(
            body.indexOf("download_options_copy_link") >
                scrollAt
        )
    }

    @Test
    fun equalHeightSingleLineAutoFitButtons() {
        val dialog = mainSource(
            "components/DownloadOptionsDialog.kt"
        )
        val action = dialog.substringAfter(
            "private fun DownloadAction("
        )
        // Equal height for every action, growing with the
        // font scale so large fonts are never clipped by a
        // fixed height.
        assertTrue(action.contains(".height(actionHeight)"))
        assertTrue(action.contains("fontScale"))
        assertTrue(action.contains("coerceAtLeast(52.dp)"))
        assertFalse(action.contains(".height(52.dp)"))
        assertTrue(action.contains("maxLines = 1"))
        assertTrue(action.contains("softWrap = false"))
        assertTrue(action.contains("hasVisualOverflow"))
        assertTrue(action.contains("11.sp"))
        // Auto-fit resets on label/text/language/scale/
        // width change, never sticking shrunk.
        assertTrue(
            action.contains(
                "label, labelText, language, fontScale, " +
                    "screenWidthDp"
            )
        )
    }

    @Test
    fun detailSizePersianUnitsInFa() {
        assertEquals(
            "۲۵۴٫۳ مگابایت",
            formatLocalizedSizeText("۲۵۴.۳ MB", "fa")
        )
        assertEquals(
            "254.3 MB",
            formatLocalizedSizeText("254.3 MB", "en")
        )
        val dialog = mainSource(
            "components/DownloadOptionsDialog.kt"
        )
        assertTrue(
            dialog.contains(
                "formatLocalizedSizeText(\n" +
                    "        CacheUtils.formatSourceSize"
            )
        )
    }
}
