package com.namaplay.app.utils

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import android.view.PixelCopy
import android.view.SurfaceView
import androidx.media3.ui.PlayerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Round 29 — save the current video frame as a JPEG in Pictures/NamaPlay.
 *
 * The player is a media3 PlayerView on its default surface type, i.e. a
 * SurfaceView (no setVideoSurfaceType call anywhere in the app), so the
 * frame cannot be read with a plain view bitmap: PixelCopy is the
 * supported way to copy a SurfaceView's surface. It needs a live, visible
 * surface — a not-yet-laid-out or destroyed surface reports an error
 * instead of a frame, and DRM / FLAG_SECURE content copies as black or
 * fails, so every failure path just reports false to the caller.
 *
 * Saving uses MediaStore: RELATIVE_PATH + IS_PENDING on API 29+
 * (scoped storage, no permission), the legacy insertImage() on
 * API 24-28, which needs WRITE_EXTERNAL_STORAGE (declared with
 * maxSdkVersion 28; the player requests it in context before
 * capturing on those versions — round 119). Any failure is
 * reported as a plain false, never a crash. The result callback
 * always runs on the main thread so callers can show a Toast
 * directly.
 */
fun capturePlayerFrame(context: Context, playerView: PlayerView, onResult: (Boolean) -> Unit) {
    val mainHandler = Handler(Looper.getMainLooper())
    fun finish(success: Boolean) {
        if (Looper.myLooper() == Looper.getMainLooper()) onResult(success)
        else mainHandler.post { onResult(success) }
    }
    try {
        // PixelCopy is API 26+; on Android 6/7 the screenshot
        // honestly fails instead of crashing.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            finish(false)
            return
        }
        val surfaceView = playerView.videoSurfaceView as? SurfaceView
        if (surfaceView == null || !surfaceView.isAttachedToWindow) {
            finish(false)
            return
        }
        val videoSize = try { playerView.player?.videoSize } catch (_: Exception) { null }
        // Prefer the real video resolution; fall back to the view size.
        var width = videoSize?.width?.takeIf { it > 0 } ?: surfaceView.width
        var height = videoSize?.height?.takeIf { it > 0 } ?: surfaceView.height
        if (width <= 0 || height <= 0) {
            finish(false)
            return
        }
        // Cap the long edge at 1920 so a 4K frame does not allocate ~33 MB.
        val scale = 1920f / maxOf(width, height)
        if (scale < 1f) {
            width = (width * scale).toInt().coerceAtLeast(1)
            height = (height * scale).toInt().coerceAtLeast(1)
        }
        val bitmap = try {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        } catch (_: Exception) {
            finish(false)
            return
        }
        PixelCopy.request(surfaceView, bitmap, { result ->
            if (result != PixelCopy.SUCCESS) {
                bitmap.recycle()
                finish(false)
                return@request
            }
            // JPEG encode + MediaStore write off the main thread.
            Thread {
                val saved = saveBitmapToPictures(context, bitmap)
                bitmap.recycle()
                finish(saved)
            }.start()
        }, mainHandler)
    } catch (e: Exception) {
        Log.e("PlayerScreenshot", "Frame capture failed: ${e.javaClass.simpleName}")
        finish(false)
    }
}

private fun saveBitmapToPictures(context: Context, bitmap: Bitmap): Boolean {
    // Millis + a nano-time suffix: two captures in the same second must
    // not collide on one display name.
    val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
    val unique = (System.nanoTime() % 100_000).toString().padStart(5, '0')
    val displayName = "NamaPlay_${timeStamp}_$unique.jpg"
    return try {
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_PICTURES + "/NamaPlay"
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return false
            // Every failure after the insert must delete the pending row:
            // returning false directly (compress failure / no stream)
            // used to leave an invisible IS_PENDING orphan behind.
            val saved = try {
                val stream = resolver.openOutputStream(uri)
                if (stream == null) {
                    false
                } else {
                    stream.use { out ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                    }
                }
            } catch (_: Exception) {
                false
            }
            if (!saved) {
                try { resolver.delete(uri, null, null) } catch (_: Exception) { /* Best-effort cleanup of the failed screenshot row. */ }
                return false
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        } else {
            // API 24-28: legacy insert. May fail without the storage
            // permission on those versions; the caller reports the failure.
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.insertImage(resolver, bitmap, displayName, null) != null
        }
    } catch (e: Exception) {
        Log.e("PlayerScreenshot", "Saving frame failed: ${e.javaClass.simpleName}")
        false
    }
}
