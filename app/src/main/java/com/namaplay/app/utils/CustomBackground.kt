package com.namaplay.app.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Log
import android.util.Size
import androidx.compose.runtime.mutableStateOf
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream

/**
 * Round 75, item 6 — optional custom background image.
 *
 * The user picks a photo with the system photo picker (no storage
 * permission); it is decoded, EXIF-rotated, downscaled to at most
 * [MAX_DIMENSION] px on its long edge and copied as JPEG into
 * app-private storage (`filesDir/custom_background/background.jpg`),
 * so it survives the original being moved/deleted and is erased
 * with the app data (round-74 wipe-all-data clears the whole data
 * dir, this file and its prefs included).
 *
 * Default is OFF with no image: the app looks exactly as before.
 * While the image is on it replaces the custom background colour
 * and the poster ambient background (clarification, round 75):
 * neither is erased — the saved background colour stays saved and
 * both return when the image is removed/switched off. The Theme
 * settings show the background-colour row disabled with a note
 * while the image is on.
 *
 * Backups store only the setting (enabled / dim / blur, nullable —
 * an older backup restores off/defaults), never the image bytes:
 * the image is device-only, and the settings description says so.
 * Restoring a backup with the image enabled on a device that has
 * no copied image leaves it enabled-but-inactive (plain background,
 * pick again in Theme settings) instead of breaking.
 *
 * Live state follows the [CardDisplaySettings] pattern: snapshot
 * state here, every update persists and publishes at once, so the
 * backdrop behind Settings reacts immediately.
 */

/** One resolved set of custom-background values (pure, testable). */
data class CustomBackgroundValues(
    val enabled: Boolean = false,
    val dimPercent: Int = CustomBackgroundLogic.DEFAULT_DIM_PERCENT,
    val blurEnabled: Boolean = true
)

/** Pure custom-background logic (CustomBackgroundSettingsTest). */
object CustomBackgroundLogic {
    /** Dim range: 0 = image as-is, 80 = mostly the theme background. */
    const val MIN_DIM_PERCENT = 0
    const val MAX_DIM_PERCENT = 80
    const val DEFAULT_DIM_PERCENT = 45

    /** Long-edge cap for the copied image (downscale on import). */
    const val MAX_DIMENSION = 1600

    fun clampDim(percent: Int): Int =
        percent.coerceIn(MIN_DIM_PERCENT, MAX_DIM_PERCENT)

    /** The image actually shows only when on AND a copy exists. */
    fun isActive(enabled: Boolean, hasImage: Boolean): Boolean =
        enabled && hasImage

    /**
     * Backup resolution: every field is nullable — a backup from
     * before round 75 carries none of them and restores the
     * defaults (off, default dim, blur on). The image itself is
     * never in a backup (device-only).
     */
    fun valuesFromBackup(
        enabled: Boolean?,
        dimPercent: Int?,
        blurEnabled: Boolean?
    ): CustomBackgroundValues = CustomBackgroundValues(
        enabled = enabled ?: false,
        dimPercent = clampDim(dimPercent ?: DEFAULT_DIM_PERCENT),
        blurEnabled = blurEnabled ?: true
    )

    /**
     * BitmapFactory sample size (power of two) bringing a
     * [width]x[height] image to roughly [maxDimension] on its long
     * edge without going under it, so a huge photo never decodes
     * at full size. Invalid dimensions sample by 1.
     */
    fun sampleSizeFor(
        width: Int,
        height: Int,
        maxDimension: Int = MAX_DIMENSION
    ): Int {
        if (width <= 0 || height <= 0 || maxDimension <= 0) return 1
        var sample = 1
        var w = width
        var h = height
        while (maxOf(w, h) / 2 >= maxDimension) {
            w /= 2
            h /= 2
            sample *= 2
        }
        return sample
    }

    /**
     * Exact scaled size with the long edge capped at
     * [maxDimension], aspect kept, never upscaled, never zero.
     */
    fun scaledDimensions(
        width: Int,
        height: Int,
        maxDimension: Int = MAX_DIMENSION
    ): Pair<Int, Int> {
        if (width <= 0 || height <= 0) return 1 to 1
        val longest = maxOf(width, height)
        if (longest <= maxDimension) return width to height
        val scale = maxDimension.toFloat() / longest
        return maxOf(1, (width * scale).toInt()) to
            maxOf(1, (height * scale).toInt())
    }

    // ---- Round 76, item 1: import robustness ----
    // Round 75 opened the picker URI three times (bounds, decode,
    // EXIF) and decoded with BitmapFactory only; on Jason's A26
    // every pick failed with «استفاده از آن تصویر ممکن نشد».
    // Re-opening a picker/cloud-provider URI is not reliable, and
    // BitmapFactory cannot decode every gallery format (AVIF,
    // some HEIC/animated WebP). The import now copies the pick to
    // a temp file with ONE open, then tries decoders in order
    // against that local file. The pure pieces live here so they
    // are unit-tested (CustomBackgroundImportTest).

    /** Refuse absurd picks instead of filling the cache. */
    const val MAX_IMPORT_BYTES = 64L * 1024 * 1024

    /** Image container sniffed from the first bytes of the pick. */
    enum class ImageFormat { JPEG, PNG, WEBP, GIF, HEIF, AVIF, BMP, UNKNOWN }

    /**
     * Sniffs [header] (the first >=16 bytes when available).
     * HEIF/AVIF are ISO-BMFF: bytes 4-7 are "ftyp", 8-11 the
     * major brand (heic/heix/mif1/hevc... vs avif/avis).
     */
    fun sniffImageFormat(header: ByteArray): ImageFormat {
        fun ascii(from: Int, len: Int): String =
            if (header.size >= from + len)
                String(header, from, len, Charsets.US_ASCII) else ""
        fun byteAt(i: Int): Int =
            if (i < header.size) header[i].toInt() and 0xFF else -1
        return when {
            byteAt(0) == 0xFF && byteAt(1) == 0xD8 -> ImageFormat.JPEG
            byteAt(0) == 0x89 && ascii(1, 3) == "PNG" -> ImageFormat.PNG
            ascii(0, 4) == "RIFF" && ascii(8, 4) == "WEBP" -> ImageFormat.WEBP
            ascii(0, 3) == "GIF" -> ImageFormat.GIF
            ascii(0, 2) == "BM" -> ImageFormat.BMP
            ascii(4, 4) == "ftyp" -> when (ascii(8, 4)) {
                "avif", "avis" -> ImageFormat.AVIF
                "heic", "heix", "hevc", "hevx", "mif1", "mif2",
                "msf1", "heim", "heis", "hevm", "hevs" -> ImageFormat.HEIF
                else -> ImageFormat.UNKNOWN
            }
            else -> ImageFormat.UNKNOWN
        }
    }

    /** One decode strategy for the copied pick, in try order. */
    enum class DecodeStrategy { IMAGE_DECODER, BITMAP_FACTORY, THUMBNAIL }

    /**
     * Decoder order for [sdkInt]/[format]: ImageDecoder first
     * where it exists (API 28+: HEIC/HEIF, animated WebP/GIF first
     * frame, EXIF orientation applied by the platform; AVIF from
     * API 31), BitmapFactory next (every legacy format, manual
     * EXIF), and the provider thumbnail (API 29+) last — it can
     * rescue cloud picks whose bytes never materialised. Below
     * API 28 BitmapFactory leads. The thumbnail is always last:
     * it is the lowest fidelity of the three.
     */
    fun decodeStrategyOrder(sdkInt: Int, format: ImageFormat): List<DecodeStrategy> {
        val order = mutableListOf<DecodeStrategy>()
        if (sdkInt >= 28) order += DecodeStrategy.IMAGE_DECODER
        order += DecodeStrategy.BITMAP_FACTORY
        if (sdkInt >= 29) order += DecodeStrategy.THUMBNAIL
        return order
    }

    /**
     * EXIF orientation -> (rotation degrees clockwise, flip
     * horizontally after rotation). Round 75 handled only the
     * three pure rotations; mirrored orientations (front-camera
     * selfies) landed flipped. Unknown/normal = no transform.
     */
    fun exifTransform(orientation: Int): Pair<Float, Boolean> = when (orientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> 0f to true
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f to false
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> 180f to true
        ExifInterface.ORIENTATION_TRANSPOSE -> 90f to true
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f to false
        ExifInterface.ORIENTATION_TRANSVERSE -> 270f to true
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f to false
        else -> 0f to false
    }

    /**
     * Sample sizes to try for a [width]x[height] decode: the
     * normal downscale first, then doubling — a decode that
     * returns null / runs out of memory at one size (huge or
     * oddly-encoded photos) often succeeds one step smaller
     * instead of failing the whole pick.
     */
    fun sampleSizeRetries(width: Int, height: Int): List<Int> {
        val first = sampleSizeFor(width, height)
        return listOf(first, first * 2, first * 4)
    }

    /** A copied pick is usable only inside the size cap and non-empty. */
    fun isUsableCopySize(bytes: Long): Boolean =
        bytes in 1..MAX_IMPORT_BYTES
}

/**
 * Persisted custom-background setting + the copied image file, as
 * live state in its own preferences file (the [CardDisplaySettings]
 * pattern). An absent key means the default (off).
 */
object CustomBackgroundSettings {
    const val PREFS_NAME = "custom_background"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_DIM_PERCENT = "dim_percent"
    private const val KEY_BLUR = "blur_enabled"

    private const val DIR_NAME = "custom_background"
    private const val FILE_NAME = "background.jpg"

    val enabled = mutableStateOf(false)
    val dimPercent = mutableStateOf(CustomBackgroundLogic.DEFAULT_DIM_PERCENT)
    val blurEnabled = mutableStateOf(true)

    /** Whether a copied image file exists on this device. */
    val hasImage = mutableStateOf(false)

    /** Bumped whenever the copied image changes (cache-busts decode). */
    val imageVersion = mutableStateOf(0)

    /** True only when the image should actually be drawn. */
    val isActive: Boolean
        get() = CustomBackgroundLogic.isActive(enabled.value, hasImage.value)

    @Volatile
    private var loaded = false

    fun imageFile(context: Context): File =
        File(File(context.filesDir, DIR_NAME), FILE_NAME)

    /** Loads the saved values once; later calls are no-ops. */
    fun ensureLoaded(context: Context): Boolean {
        if (loaded) return true
        synchronized(this) {
            if (!loaded) {
                try {
                    val prefs = context.getSharedPreferences(
                        PREFS_NAME, Context.MODE_PRIVATE
                    )
                    enabled.value = prefs.getBoolean(KEY_ENABLED, false)
                    dimPercent.value = CustomBackgroundLogic.clampDim(
                        prefs.getInt(
                            KEY_DIM_PERCENT,
                            CustomBackgroundLogic.DEFAULT_DIM_PERCENT
                        )
                    )
                    blurEnabled.value = prefs.getBoolean(KEY_BLUR, true)
                    hasImage.value = imageFile(context).isFile
                } catch (e: Exception) {
                    // Defaults stand (off); background is a convenience.
                }
                loaded = true
            }
        }
        return true
    }

    private fun persist(context: Context) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_ENABLED, enabled.value)
                .putInt(KEY_DIM_PERCENT, dimPercent.value)
                .putBoolean(KEY_BLUR, blurEnabled.value)
                .apply()
        } catch (e: Exception) {
            // A failed write keeps the previous persisted values.
        }
        loaded = true
    }

    fun updateEnabled(context: Context, value: Boolean) {
        enabled.value = value
        persist(context)
    }

    fun updateDimPercent(context: Context, value: Int) {
        dimPercent.value = CustomBackgroundLogic.clampDim(value)
        persist(context)
    }

    fun updateBlurEnabled(context: Context, value: Boolean) {
        blurEnabled.value = value
        persist(context)
    }

    /**
     * Copies the picked image into app storage (downscaled, see
     * class doc) and switches it on. Blocking file/decode work —
     * call off the main thread. Returns false (previous image and
     * setting untouched) only when the pick genuinely cannot be
     * read or decoded by any strategy; the failing stage is
     * logged (round 76, item 1) instead of failing silently.
     */
    fun importImage(context: Context, uri: Uri): Boolean {
        val copied = copyPickToTemp(context, uri)
        val bitmap = try {
            decodePicked(context, uri, copied)
        } catch (e: Exception) {
            Log.e(TAG, "custom background decode failed", e)
            null
        } finally {
            copied?.delete()
        } ?: return false
        return try {
            val file = imageFile(context)
            file.parentFile?.mkdirs()
            // Write beside the target, then rename over it, so a
            // failed write never leaves a half image behind.
            val tmp = File(file.parentFile, "$FILE_NAME.tmp")
            val compressed = FileOutputStream(tmp).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            // Verify before committing: a failed compress or a
            // truncated write must not replace a working image.
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tmp.absolutePath, bounds)
            if (!compressed || tmp.length() <= 0L ||
                bounds.outWidth <= 0 || bounds.outHeight <= 0
            ) {
                Log.e(TAG, "custom background write verify failed " +
                    "(compressed=$compressed bytes=${tmp.length()})")
                tmp.delete()
                return false
            }
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
            hasImage.value = true
            imageVersion.value++
            enabled.value = true
            persist(context)
            true
        } catch (e: Exception) {
            Log.e(TAG, "custom background store failed", e)
            false
        } finally {
            bitmap.recycle()
        }
    }

    private const val TAG = "CustomBackground"

    /**
     * Removes the copied image and switches the setting off, so
     * the saved background colour and poster ambient return.
     * Dim/blur choices are kept for a future pick.
     */
    fun removeImage(context: Context) {
        try {
            imageFile(context).delete()
        } catch (e: Exception) {
            // State below still switches it off either way.
        }
        hasImage.value = false
        imageVersion.value++
        enabled.value = false
        persist(context)
    }

    /**
     * Decodes the stored copy for drawing, or null when it is
     * missing/corrupt (callers fall back to the plain background).
     * Blocking — call off the main thread.
     */
    fun decodeStored(context: Context): Bitmap? = try {
        val file = imageFile(context)
        if (!file.isFile) null
        else BitmapFactory.decodeFile(file.absolutePath)
    } catch (e: Exception) {
        null
    }

    /**
     * Backup import. Null fields (pre-round-75 backup) restore the
     * defaults; the image file itself is never touched (it is
     * device-only and not in the backup).
     */
    fun applyImported(
        context: Context,
        importedEnabled: Boolean?,
        importedDimPercent: Int?,
        importedBlurEnabled: Boolean?
    ) {
        val values = CustomBackgroundLogic.valuesFromBackup(
            importedEnabled, importedDimPercent, importedBlurEnabled
        )
        enabled.value = values.enabled
        dimPercent.value = values.dimPercent
        blurEnabled.value = values.blurEnabled
        hasImage.value = imageFile(context).isFile
        persist(context)
    }

    /**
     * Round 76, item 1 — copies the pick to a cache temp file with
     * a single open of the picker URI (stream first, file
     * descriptor second), so every decoder below works on a local
     * file and no provider is asked to re-open. Null when the URI
     * cannot be read at all or exceeds the size cap; the
     * thumbnail strategy can still rescue the pick then.
     */
    private fun copyPickToTemp(context: Context, uri: Uri): File? {
        val resolver = context.contentResolver
        val tmp = File(context.cacheDir, "custom_background_pick.tmp")
        fun copyFrom(input: InputStream): Boolean {
            var total = 0L
            FileOutputStream(tmp).use { out ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > CustomBackgroundLogic.MAX_IMPORT_BYTES) return false
                    out.write(buffer, 0, read)
                }
            }
            return CustomBackgroundLogic.isUsableCopySize(total)
        }
        try {
            resolver.openInputStream(uri)?.use { input ->
                if (copyFrom(input)) return tmp
            }
        } catch (e: Exception) {
            Log.e(TAG, "custom background pick stream unreadable", e)
        }
        try {
            resolver.openFileDescriptor(uri, "r")?.use { descriptor ->
                FileInputStream(descriptor.fileDescriptor).use { input ->
                    if (copyFrom(input)) return tmp
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "custom background pick descriptor unreadable", e)
        }
        tmp.delete()
        return null
    }

    /**
     * Decodes the copied pick (or, failing that, the provider
     * thumbnail) trying each strategy in
     * [CustomBackgroundLogic.decodeStrategyOrder]; the first
     * success is exact-scaled to the long-edge cap. Null only
     * when every strategy genuinely fails.
     */
    private fun decodePicked(context: Context, uri: Uri, copied: File?): Bitmap? {
        val header = copied?.let { file ->
            try {
                FileInputStream(file).use { input ->
                    val bytes = ByteArray(16)
                    val read = input.read(bytes)
                    if (read > 0) bytes.copyOf(read) else ByteArray(0)
                }
            } catch (e: Exception) {
                ByteArray(0)
            }
        } ?: ByteArray(0)
        val format = CustomBackgroundLogic.sniffImageFormat(header)
        for (strategy in CustomBackgroundLogic.decodeStrategyOrder(
            Build.VERSION.SDK_INT, format
        )) {
            val decoded = try {
                when (strategy) {
                    CustomBackgroundLogic.DecodeStrategy.IMAGE_DECODER ->
                        copied?.let { decodeWithImageDecoder(it) }
                    CustomBackgroundLogic.DecodeStrategy.BITMAP_FACTORY ->
                        copied?.let { decodeWithBitmapFactory(it) }
                    CustomBackgroundLogic.DecodeStrategy.THUMBNAIL ->
                        decodeThumbnail(context, uri)
                }
            } catch (e: Exception) {
                Log.e(TAG, "custom background $strategy failed ($format)", e)
                null
            } catch (e: OutOfMemoryError) {
                Log.e(TAG, "custom background $strategy out of memory ($format)", e)
                null
            }
            if (decoded != null) return exactScale(decoded)
            Log.w(TAG, "custom background $strategy could not decode $format pick")
        }
        return null
    }

    /**
     * ImageDecoder (API 28+): HEIC/HEIF, AVIF (31+), animated
     * WebP/GIF first frame, EXIF orientation applied by the
     * platform. Software allocator + exact target size, so the
     * result can be JPEG-compressed and a huge photo never
     * decodes at full size.
     */
    private fun decodeWithImageDecoder(file: File): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        val source = ImageDecoder.createSource(file)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val (targetW, targetH) = CustomBackgroundLogic.scaledDimensions(
                info.size.width, info.size.height
            )
            decoder.setTargetSize(targetW, targetH)
        }
    }

    /**
     * BitmapFactory from the local copy: bounds -> sampled decode
     * (retrying smaller on null/OOM) -> EXIF rotation/flip.
     */
    private fun decodeWithBitmapFactory(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var bitmap: Bitmap? = null
        for (sample in CustomBackgroundLogic.sampleSizeRetries(
            bounds.outWidth, bounds.outHeight
        )) {
            bitmap = try {
                BitmapFactory.decodeFile(
                    file.absolutePath,
                    BitmapFactory.Options().apply { inSampleSize = sample }
                )
            } catch (e: OutOfMemoryError) {
                Log.w(TAG, "custom background decode OOM at sample $sample")
                null
            }
            if (bitmap != null) break
        }
        var result = bitmap ?: return null

        // Gallery images commonly carry EXIF orientation; apply
        // it (rotation and mirroring) so a portrait photo does
        // not land sideways. Any EXIF failure keeps the decode.
        try {
            // Filename ctor (API 5+): the InputStream ctor is
            // API 24+, and this file is on disk either way.
            val orientation = ExifInterface(file.absolutePath)
                .getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            val (rotation, flip) = CustomBackgroundLogic.exifTransform(orientation)
            if (rotation != 0f || flip) {
                val matrix = Matrix().apply {
                    if (flip) postScale(-1f, 1f)
                    if (rotation != 0f) postRotate(rotation)
                }
                val transformed = Bitmap.createBitmap(
                    result, 0, 0, result.width, result.height, matrix, true
                )
                if (transformed !== result) result.recycle()
                result = transformed
            }
        } catch (e: Exception) {
            // Keep the unrotated decode.
        }
        return result
    }

    /**
     * Last resort (API 29+): the provider's own thumbnail at
     * background size — rescues cloud picks whose bytes could
     * not be copied/decoded directly.
     */
    private fun decodeThumbnail(context: Context, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return context.contentResolver.loadThumbnail(
            uri,
            Size(
                CustomBackgroundLogic.MAX_DIMENSION,
                CustomBackgroundLogic.MAX_DIMENSION
            ),
            null
        )
    }

    /** Exact long-edge cap, aspect kept, never upscaled. */
    private fun exactScale(bitmap: Bitmap): Bitmap {
        val (targetW, targetH) = CustomBackgroundLogic.scaledDimensions(
            bitmap.width, bitmap.height
        )
        if (targetW == bitmap.width && targetH == bitmap.height) return bitmap
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }
}
