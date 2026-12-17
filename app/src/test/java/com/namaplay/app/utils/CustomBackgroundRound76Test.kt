package com.namaplay.app.utils

import android.media.ExifInterface
import com.namaplay.app.utils.CustomBackgroundLogic.DecodeStrategy
import com.namaplay.app.utils.CustomBackgroundLogic.ImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 76, item 1 — custom background import: every gallery pick
 * failed on Jason's A26 («استفاده از آن تصویر ممکن نشد»). The
 * import now copies the pick once to a local file and tries
 * decoders in order; these tests pin the pure decisions behind
 * that (format sniffing, strategy order per API level, EXIF
 * rotation+flip mapping, decode-size retries, copy size cap).
 */
class CustomBackgroundRound76Test {

    private fun header(vararg bytes: Int): ByteArray =
        ByteArray(16) { i -> if (i < bytes.size) bytes[i].toByte() else 0 }

    private fun asciiHeader(text: String): ByteArray =
        text.toByteArray(Charsets.US_ASCII).copyOf(16)

    @Test
    fun sniffRecognisesGalleryFormats() {
        assertEquals(
            ImageFormat.JPEG,
            CustomBackgroundLogic.sniffImageFormat(header(0xFF, 0xD8, 0xFF, 0xE0))
        )
        assertEquals(
            ImageFormat.PNG,
            CustomBackgroundLogic.sniffImageFormat(
                header(0x89, 'P'.code, 'N'.code, 'G'.code)
            )
        )
        assertEquals(
            ImageFormat.WEBP,
            CustomBackgroundLogic.sniffImageFormat(asciiHeader("RIFFxxxxWEBP"))
        )
        assertEquals(
            ImageFormat.GIF,
            CustomBackgroundLogic.sniffImageFormat(asciiHeader("GIF89a"))
        )
        assertEquals(
            ImageFormat.BMP,
            CustomBackgroundLogic.sniffImageFormat(asciiHeader("BM"))
        )
        // ISO-BMFF brands: Samsung HEIC and AVIF.
        assertEquals(
            ImageFormat.HEIF,
            CustomBackgroundLogic.sniffImageFormat(asciiHeader("xxxxftypheic"))
        )
        assertEquals(
            ImageFormat.HEIF,
            CustomBackgroundLogic.sniffImageFormat(asciiHeader("xxxxftypmif1"))
        )
        assertEquals(
            ImageFormat.AVIF,
            CustomBackgroundLogic.sniffImageFormat(asciiHeader("xxxxftypavif"))
        )
        assertEquals(
            ImageFormat.UNKNOWN,
            CustomBackgroundLogic.sniffImageFormat(asciiHeader("xxxxftypmp42"))
        )
        assertEquals(
            ImageFormat.UNKNOWN,
            CustomBackgroundLogic.sniffImageFormat(ByteArray(0))
        )
        assertEquals(
            ImageFormat.UNKNOWN,
            CustomBackgroundLogic.sniffImageFormat(header(1, 2, 3))
        )
    }

    @Test
    fun strategyOrderFollowsApiLevel() {
        // Modern phone (A26): ImageDecoder first (HEIC/AVIF/EXIF),
        // BitmapFactory second, provider thumbnail last resort.
        assertEquals(
            listOf(
                DecodeStrategy.IMAGE_DECODER,
                DecodeStrategy.BITMAP_FACTORY,
                DecodeStrategy.THUMBNAIL
            ),
            CustomBackgroundLogic.decodeStrategyOrder(35, ImageFormat.HEIF)
        )
        // API 28: ImageDecoder exists, loadThumbnail does not.
        assertEquals(
            listOf(DecodeStrategy.IMAGE_DECODER, DecodeStrategy.BITMAP_FACTORY),
            CustomBackgroundLogic.decodeStrategyOrder(28, ImageFormat.JPEG)
        )
        // API 24-27 (minSdk floor): BitmapFactory only.
        assertEquals(
            listOf(DecodeStrategy.BITMAP_FACTORY),
            CustomBackgroundLogic.decodeStrategyOrder(24, ImageFormat.JPEG)
        )
        // Unknown format still gets every strategy — sniffing
        // never gates a pick out.
        assertEquals(
            3,
            CustomBackgroundLogic.decodeStrategyOrder(35, ImageFormat.UNKNOWN).size
        )
    }

    @Test
    fun exifTransformCoversRotationsAndFlips() {
        assertEquals(
            0f to false,
            CustomBackgroundLogic.exifTransform(ExifInterface.ORIENTATION_NORMAL)
        )
        assertEquals(
            90f to false,
            CustomBackgroundLogic.exifTransform(ExifInterface.ORIENTATION_ROTATE_90)
        )
        assertEquals(
            180f to false,
            CustomBackgroundLogic.exifTransform(ExifInterface.ORIENTATION_ROTATE_180)
        )
        assertEquals(
            270f to false,
            CustomBackgroundLogic.exifTransform(ExifInterface.ORIENTATION_ROTATE_270)
        )
        // Mirrored orientations (front-camera selfies) round 75
        // dropped: flip must survive.
        assertEquals(
            0f to true,
            CustomBackgroundLogic.exifTransform(
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL
            )
        )
        assertEquals(
            180f to true,
            CustomBackgroundLogic.exifTransform(ExifInterface.ORIENTATION_FLIP_VERTICAL)
        )
        assertEquals(
            90f to true,
            CustomBackgroundLogic.exifTransform(ExifInterface.ORIENTATION_TRANSPOSE)
        )
        assertEquals(
            270f to true,
            CustomBackgroundLogic.exifTransform(ExifInterface.ORIENTATION_TRANSVERSE)
        )
        assertEquals(0f to false, CustomBackgroundLogic.exifTransform(0))
        assertEquals(0f to false, CustomBackgroundLogic.exifTransform(999))
    }

    @Test
    fun sampleRetriesShrinkAfterFailure() {
        // 4000x3000 normally samples by 2; retries go smaller
        // instead of failing the pick outright.
        assertEquals(
            listOf(2, 4, 8),
            CustomBackgroundLogic.sampleSizeRetries(4000, 3000)
        )
        assertEquals(
            listOf(1, 2, 4),
            CustomBackgroundLogic.sampleSizeRetries(800, 600)
        )
        assertEquals(
            listOf(1, 2, 4),
            CustomBackgroundLogic.sampleSizeRetries(0, 0)
        )
    }

    @Test
    fun copySizeCapRejectsEmptyAndAbsurdPicks() {
        assertFalse(CustomBackgroundLogic.isUsableCopySize(0))
        assertFalse(CustomBackgroundLogic.isUsableCopySize(-1))
        assertTrue(CustomBackgroundLogic.isUsableCopySize(1))
        assertTrue(
            CustomBackgroundLogic.isUsableCopySize(
                CustomBackgroundLogic.MAX_IMPORT_BYTES
            )
        )
        assertFalse(
            CustomBackgroundLogic.isUsableCopySize(
                CustomBackgroundLogic.MAX_IMPORT_BYTES + 1
            )
        )
    }
}
