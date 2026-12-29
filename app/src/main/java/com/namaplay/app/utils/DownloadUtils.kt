package com.namaplay.app.utils

import android.app.Activity
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import coil.Coil
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Scale
import com.namaplay.app.R
import com.namaplay.app.VideoPlayerActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File
import java.io.FileOutputStream

/**
 * Round 132, items 3–4 — what an image download/share/copy is OF,
 * so its user-visible text names the right thing in fa and en.
 * [POSTER] keeps every existing poster string; [CAST_CREW] (a
 * person photo from the «دست‌اندرکاران» section / person header)
 * uses the تصویر دست‌اندرکاران / cast & crew image strings —
 * never «پوستر» / poster — in the system download title, the
 * enqueue/completion/failure toasts, the share chooser title
 * and failure toast, and the copy label/toast.
 */
enum class DownloadImageKind { POSTER, CAST_CREW }

object DownloadUtils {

    /** System DownloadManager title for [kind]. */
    internal fun downloadTitleRes(kind: DownloadImageKind): Int =
        when (kind) {
            DownloadImageKind.POSTER -> R.string.poster_download_title
            DownloadImageKind.CAST_CREW ->
                R.string.person_image_download_title
        }

    /** Completion toast for [kind] (success / failure). */
    internal fun downloadCompletionRes(
        kind: DownloadImageKind,
        success: Boolean
    ): Int = when (kind) {
        DownloadImageKind.POSTER ->
            if (success) R.string.poster_downloaded
            else R.string.poster_download_failed
        DownloadImageKind.CAST_CREW ->
            if (success) R.string.person_image_downloaded
            else R.string.person_image_download_completion_failed
    }

    /** Share-chooser title for [kind]. */
    internal fun shareTitleRes(kind: DownloadImageKind): Int =
        when (kind) {
            DownloadImageKind.POSTER -> R.string.image_share
            DownloadImageKind.CAST_CREW -> R.string.person_image_share
        }

    /** Clipboard label for a copied image link of [kind]. */
    internal fun copyLabelRes(kind: DownloadImageKind): Int =
        when (kind) {
            DownloadImageKind.POSTER -> R.string.link_label
            DownloadImageKind.CAST_CREW ->
                R.string.person_image_link_label
        }

    /** Copy-confirmation toast for an image link of [kind]. */
    internal fun copyToastRes(kind: DownloadImageKind): Int =
        when (kind) {
            DownloadImageKind.POSTER -> R.string.link_copied
            DownloadImageKind.CAST_CREW ->
                R.string.person_image_link_copied
        }

    /**
     * Download an image with the system DownloadManager into the public
     * Pictures/NamaPlay folder, so it shows up in the gallery. Returns true
     * when the download was enqueued, false when the URL could not be queued.
     *
     * Round 53, item 3: completion is announced. Before this, the only
     * feedback was the caller's "downloading…" toast at enqueue time
     * (plus the system notification); Jason asked for the finished
     * download to be announced. A one-shot receiver for
     * ACTION_DOWNLOAD_COMPLETE, registered on the application context
     * before enqueueing (so a fast download cannot finish before it is
     * listening, and closing the poster viewer does not cancel the
     * announcement), matches this download's id, reads its real final
     * status from DownloadManager, and toasts «پوستر دانلود شد» on
     * success or an honest failure message on STATUS_FAILED, then
     * unregisters itself. Each download gets its own receiver/id, so
     * both qualities and the direct-download path are all covered.
     * Honest limit: the toast needs the app process alive when the
     * download finishes; if the process was killed meanwhile, the
     * Round 135: VISIBILITY_VISIBLE (progress only) — the
     * system's own completion notification reads "Download
     * complete" in the system language even in the Persian
     * UI; the app's localized toast announces completion.
     *
     * Round 54, item 2: Jason reported "Poster downloaded" in
     * English in the Persian UI. Two sources, both fixed here. (1) The
     * DownloadManager request title was the raw (Latin) file name
     * with no description, so the system download notification /
     * Downloads list had no localized label — the title is now
     * R.string.poster_download_title («دانلود پوستر» / "Poster
     * download") and the file name moved to the description.
     * (2) The completion toast resolved its string through
     * applicationContext, which is never locale-wrapped (only the
     * activities wrap via LanguageUtils in attachBaseContext), so
     * on an English-system phone it toasted "Poster downloaded" /
     * "Poster download failed" even in the Persian UI. Strings are
     * now resolved through a LanguageUtils-wrapped context, so they
     * follow the app language, not the system language. Toast text,
     * timing, destination and file naming are unchanged.
     */
    fun downloadImage(
        context: Context,
        url: String,
        fileName: String? = null,
        kind: DownloadImageKind = DownloadImageKind.POSTER
    ): Boolean {
        val appContext = context.applicationContext
        // App-language context for user-visible strings (round 54,
        // item 2): applicationContext alone resolves in the system
        // locale, not the app's saved language.
        val localizedContext = LanguageUtils.wrapContext(appContext)
        var receiver: BroadcastReceiver? = null
        return try {
            val trimmedUrl = url.trim()
            if (trimmedUrl.isEmpty() || !isWebUrl(trimmedUrl)) return false
            val name = sanitisePosterFileName(
                fileName?.trim()?.takeIf { it.isNotBlank() }
                    ?: Uri.parse(trimmedUrl).lastPathSegment
            )
            val request = DownloadManager.Request(Uri.parse(trimmedUrl))
                .setTitle(localizedContext.getString(downloadTitleRes(kind)))
                .setDescription(name)
                .setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE
                )
                .setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_PICTURES, "NamaPlay/$name"
                )
            val manager = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            // Set right after enqueue; the completion broadcast for
            // this download cannot arrive before it exists.
            var downloadId = -1L
            val completionReceiver = object : BroadcastReceiver() {
                override fun onReceive(receiverContext: Context, intent: Intent) {
                    val completedId = intent.getLongExtra(
                        DownloadManager.EXTRA_DOWNLOAD_ID, -1L
                    )
                    if (completedId != downloadId) return
                    try {
                        appContext.unregisterReceiver(this)
                    } catch (e: Exception) {
                        // Already unregistered; the toast still matters.
                    }
                    val status = try {
                        manager.query(
                            DownloadManager.Query().setFilterById(completedId)
                        )?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                cursor.getInt(
                                    cursor.getColumnIndexOrThrow(
                                        DownloadManager.COLUMN_STATUS
                                    )
                                )
                            } else {
                                null
                            }
                        }
                    } catch (e: Exception) {
                        null
                    }
                    // No row (download removed) or an unexpected status:
                    // say nothing rather than guess success or failure.
                    val messageRes = when (status) {
                        DownloadManager.STATUS_SUCCESSFUL ->
                            downloadCompletionRes(kind, success = true)
                        DownloadManager.STATUS_FAILED ->
                            downloadCompletionRes(kind, success = false)
                        else -> null
                    }
                    if (messageRes != null) {
                        android.widget.Toast.makeText(
                            appContext,
                            localizedContext.getString(messageRes),
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
            receiver = completionReceiver
            ContextCompat.registerReceiver(
                appContext,
                completionReceiver,
                IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
                ContextCompat.RECEIVER_EXPORTED
            )
            downloadId = manager.enqueue(request)
            true
        } catch (e: Exception) {
            receiver?.let {
                try {
                    appContext.unregisterReceiver(it)
                } catch (ignored: Exception) {
                    // Never registered or already gone.
                }
            }
            false
        }
    }

    /**
     * Round 55, item 1 (sweep): every user-visible string in this file
     * is resolved through the app language, never through the raw
     * caller context. Callers today pass the (locale-wrapped) activity
     * context, but these helpers take an arbitrary Context — the same
     * shape that produced the round-54 "Poster downloaded" bug when
     * an applicationContext slipped in. Wrapping here makes the whole
     * class immune regardless of caller. The Toast/chooser still use
     * the original context; only string resolution is wrapped.
     */
    private fun localizedString(context: Context, resId: Int, vararg args: Any): String =
        LanguageUtils.wrapContext(context).getString(resId, *args)

    /** Only web URLs may leave the app through VIEW intents: catalogue /
     * playlist data must not be able to fire file://, intent:// or other
     * schemes at other apps. */
    private fun isWebUrl(url: String): Boolean {
        val scheme = try {
            Uri.parse(url.trim()).scheme?.lowercase()
        } catch (_: Exception) {
            null
        }
        return scheme == "http" || scheme == "https"
    }

    private fun rejectNonWebUrl(context: Context) {
        android.widget.Toast.makeText(
            context, localizedString(context, R.string.unable_to_open_url),
            android.widget.Toast.LENGTH_LONG
        ).show()
    }

    /**
     * A poster file name safe to use as one path segment: no directory
     * separators or traversal ("../../x.jpg" from a hostile URL/title
     * must stay inside Pictures/NamaPlay / the share cache), no leading
     * dots, bounded length, always non-blank.
     */
    internal fun sanitisePosterFileName(raw: String?): String {
        val segment = raw?.trim()
            ?.substringAfterLast('/')
            ?.substringAfterLast('\\')
            .orEmpty()
        val cleaned = segment.filter {
            it.isLetterOrDigit() || it == '.' || it == '-' || it == '_'
        }.trim('.')
        return cleaned.take(120).takeIf { it.isNotBlank() } ?: "image.jpg"
    }

    fun openUrl(context: Context, url: String) {
        if (!isWebUrl(url)) {
            rejectNonWebUrl(context)
            return
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url.trim()))
            context.startActivity(intent)
        } catch (e: Exception) {
            // Show error message when URL cannot be opened
            android.widget.Toast.makeText(context, localizedString(context, R.string.unable_to_open_url), android.widget.Toast.LENGTH_LONG).show()
        }
    }

    fun copyToClipboard(
        context: Context,
        text: String,
        kind: DownloadImageKind = DownloadImageKind.POSTER
    ) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        val clip = android.content.ClipData.newPlainText(localizedString(context, copyLabelRes(kind)), text)
        clipboard.setPrimaryClip(clip)
        
        // Show a toast or snackbar to indicate success
        android.widget.Toast.makeText(context, localizedString(context, copyToastRes(kind)), android.widget.Toast.LENGTH_SHORT).show()
    }

    fun openWithADM(context: Context, url: String) {
        if (!isWebUrl(url)) {
            rejectNonWebUrl(context)
            return
        }
        try {
            // Try multiple common ADM package names and intent actions
            val packages = arrayOf(
                "com.dv.adm",
                "com.dv.adm.pay",
                "com.dv.get",
                "com.dv.adm.old"
            )
            
            var success = false
            for (pkg in packages) {
                try {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    intent.`package` = pkg
                    context.startActivity(intent)
                    success = true
                    break
                } catch (e: Exception) {
                    // Try next package
                }
            }
            
            // If none of the specific packages work, try the general approach
            if (!success) {
                try {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("adm://$url"))
                    context.startActivity(intent)
                    success = true
                } catch (e: Exception) {
                    // Continue to fallback
                }
            }
            
            // If all else fails, show error message
            if (!success) {
                android.widget.Toast.makeText(context, localizedString(context, R.string.app_not_installed, "ADM"), android.widget.Toast.LENGTH_LONG).show()
            }
        } catch (e: Exception) {
            // If ADM is not installed, show error message
            android.widget.Toast.makeText(context, localizedString(context, R.string.app_not_installed, "ADM"), android.widget.Toast.LENGTH_LONG).show()
        }
    }

    /** True when [packageName] is installed and visible to us
     *  (declared in the manifest <queries>). Same shape as the
     *  downloaded-file external-player detection. */
    fun isPackageInstalled(context: Context, packageName: String): Boolean =
        try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (_: Exception) {
            false
        }

    /**
     * Hand [url] to an external download manager (Gopeed /
     * AB Download Manager, round 127 item 2). The dialog always
     * offers both, like ADM; when the app is absent (or the launch
     * still fails), the honest fallback is the same
     * "not installed" toast ADM uses — never a silent no-op.
     */
    fun openWithDownloadManager(
        context: Context,
        manager: ExternalDownloadManager,
        url: String
    ) {
        if (!isWebUrl(url)) {
            rejectNonWebUrl(context)
            return
        }
        val pkg = ExternalDownloadManagers.installedPackage(manager) {
            isPackageInstalled(context, it)
        }
        val spec = pkg?.let {
            ExternalDownloadManagers.intentSpec(manager, it, url)
        }
        val launched = spec != null && try {
            val intent = Intent(spec.action).apply {
                setPackage(spec.packageName)
                spec.dataUri?.let { data = Uri.parse(it) }
                spec.mimeType?.let { type = it }
                spec.extraText?.let { putExtra(Intent.EXTRA_TEXT, it) }
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
        if (!launched) {
            android.widget.Toast.makeText(
                context,
                localizedString(
                    context, R.string.app_not_installed, manager.displayName
                ),
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }

    fun openWithVLC(context: Context, url: String) {
        if (!isWebUrl(url)) {
            rejectNonWebUrl(context)
            return
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW)
            intent.setDataAndType(Uri.parse(url), "video/*")
            intent.setPackage("org.videolan.vlc")
            context.startActivity(intent)
        } catch (e: Exception) {
            // If VLC is not installed, show a message
            android.widget.Toast.makeText(context, localizedString(context, R.string.app_not_installed, "VLC Player"), android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    
    fun openWithMXPlayer(context: Context, url: String) {
        if (!isWebUrl(url)) {
            rejectNonWebUrl(context)
            return
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW)
            intent.setDataAndType(Uri.parse(url), "video/*")
            intent.setPackage("com.mxtech.videoplayer.ad") // MX Player Free
            context.startActivity(intent)
        } catch (e: Exception) {
            try {
                // Try pro version
                val intent = Intent(Intent.ACTION_VIEW)
                intent.setDataAndType(Uri.parse(url), "video/*")
                intent.setPackage("com.mxtech.videoplayer.pro") // MX Player Pro
                context.startActivity(intent)
            } catch (e2: Exception) {
                // If MX Player is not installed, show a message
                android.widget.Toast.makeText(context, localizedString(context, R.string.app_not_installed, "MX Player"), android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
    
    fun openWithKMPlayer(context: Context, url: String) {
        if (!isWebUrl(url)) {
            rejectNonWebUrl(context)
            return
        }
        // Try multiple KM Player package names
        val packages = arrayOf(
            "com.kmplayer", // KM Player
            "com.kmplayerpro",
            "com.kmplayer.google",
            "com.kmplayer.d"
        )
        
        var success = false
        for (pkg in packages) {
            try {
                val intent = Intent(Intent.ACTION_VIEW)
                intent.setDataAndType(Uri.parse(url), "video/*")
                intent.setPackage(pkg)
                context.startActivity(intent)
                success = true
                break
            } catch (e: Exception) {
                // Try next package
            }
        }
        
        // No generic ACTION_VIEW fallback: absent KM Player says
        // so, exactly like VLC (never opens some other player).
        if (!success) {
            android.widget.Toast.makeText(context, localizedString(context, R.string.app_not_installed, "KM Player"), android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    // ---- Round 13: share poster image from the fullscreen viewer ----

    private const val TAG = "DownloadUtils"
    private const val SHARE_FILE_PROVIDER_SUFFIX = ".fileprovider"
    private const val SHARE_CACHE_DIR = "shared-images"
    private val shareHttpClient by lazy { OkHttpClient() }

    /**
     * Share the poster image itself (not just its URL) via the Android
     * share sheet, so it can be sent to other apps as an image file.
     * Returns true when the chooser was shown, false when no usable
     * image file could be produced (the caller shows a toast).
     *
     * How the file is obtained, in order:
     * 1. Coil cache: the fullscreen viewer already loaded this URL with
     *    AsyncImage, so the image is in Coil's disk cache (default
     *    ImageLoader, cacheDir/image_cache — see CacheUtils). Re-running
     *    the request with allowHardware(false) decodes from that cache
     *    without re-downloading; the bitmap is written to a cache file.
     * 2. Direct download: if Coil has nothing usable (e.g. the image
     *    never finished loading), the bytes are downloaded with OkHttp
     *    straight into the same cache file.
     * The file is served with the app's FileProvider
     * ("<package>.fileprovider", res/xml/share_file_paths.xml,
     * cache-path shared-images/) as an ACTION_SEND intent with an image
     * MIME type and FLAG_GRANT_READ_URI_PERMISSION, so receiving apps can read it.
     * Nothing is written to public storage, and no file is shared until
     * it exists and is non-empty — a broken/empty file is never sent.
     * Works for movie and series posters alike: the viewer only passes
     * the image URL, so the source screen does not matter.
     *
     * Round 53, item 4: share honours the quality the user picked in
     * the poster viewer. For «کیفیت اصلی» the viewer passes the
     * original URL with [preferRawDownload] = true and a `-original`
     * [fileName], so the exact original file bytes are shared (raw
     * download first; the Coil decode/recompress path stays as the
     * fallback if that download fails). For «حجم کمتر» — and whenever
     * no choice exists — the shown thumbnail is shared exactly as
     * before (Coil cache first).
     */
    suspend fun shareImage(
        context: Context,
        imageUrl: String,
        preferRawDownload: Boolean = false,
        fileName: String? = null,
        kind: DownloadImageKind = DownloadImageKind.POSTER
    ): Boolean {
        return try {
            val file = withContext(Dispatchers.IO) {
                getShareableImageFile(context, imageUrl, preferRawDownload, fileName)
            } ?: return false
            val uri = FileProvider.getUriForFile(
                context, "${context.packageName}$SHARE_FILE_PROVIDER_SUFFIX", file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeTypeForFile(file)
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newUri(context.contentResolver, file.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, localizedString(context, shareTitleRes(kind)))
            chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) {
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Log.w(TAG, "Could not share image: $imageUrl", e)
            false
        }
    }

    /**
     * Produce the share file, or null when no path worked. Default
     * order is Coil cache first, OkHttp download second (round 13);
     * with [preferRawDownload] (original quality, round 53) the raw
     * bytes come first so the shared file is the untouched original,
     * with the Coil path as fallback. A caller-supplied [fileName]
     * (already sanitised by PosterDownloadQuality.downloadFileName)
     * keeps the two qualities from overwriting each other in cache.
     */
    private suspend fun getShareableImageFile(
        context: Context,
        imageUrl: String,
        preferRawDownload: Boolean = false,
        fileName: String? = null
    ): File? {
        val trimmed = imageUrl.trim()
        if (trimmed.isEmpty()) return null
        val dir = File(context.cacheDir, SHARE_CACHE_DIR).apply { mkdirs() }
        // Sanitise here too, not only in callers: the name becomes a
        // cache path segment and must never traverse out of the dir.
        val file = File(
            dir,
            fileName?.takeIf { it.isNotBlank() }?.let { sanitisePosterFileName(it) }
                ?: shareFileName(trimmed)
        )
        if (preferRawDownload) {
            if (downloadToFile(trimmed, file)) return file
            if (writeBitmapFromCoil(context, trimmed, file)) return file
        } else {
            if (writeBitmapFromCoil(context, trimmed, file)) return file
            if (downloadToFile(trimmed, file)) return file
        }
        file.delete()
        return null
    }

    /** Decode the (already cached) image with Coil and write it as a file. */
    private suspend fun writeBitmapFromCoil(context: Context, url: String, file: File): Boolean {
        return try {
            // Round 132: bounded decode — a cast/crew original
            // (or a large poster original) must not decode at
            // full size into memory just to be re-encoded for
            // sharing; 2048px on the long side stays generous
            // for a shared image. (The raw-download path, used
            // for original quality, is untouched.)
            val request = ImageRequest.Builder(context)
                .data(url)
                .size(2048, 2048)
                .scale(Scale.FIT)
                .allowHardware(false)
                .diskCachePolicy(CachePolicy.ENABLED)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .build()
            val result = Coil.imageLoader(context).execute(request)
            val drawable = (result as? SuccessResult)?.drawable ?: return false
            val raw = drawable.toBitmap()
            // A hardware bitmap cannot be compressed; copy to software first.
            val bitmap = if (android.os.Build.VERSION.SDK_INT >= 26 &&
                raw.config == Bitmap.Config.HARDWARE) {
                raw.copy(Bitmap.Config.ARGB_8888, false) ?: return false
            } else {
                raw
            }
            val format = if (file.extension.equals("png", ignoreCase = true)) {
                Bitmap.CompressFormat.PNG
            } else {
                Bitmap.CompressFormat.JPEG
            }
            file.parentFile?.mkdirs()
            FileOutputStream(file).use { out ->
                if (!bitmap.compress(format, 92, out)) return false
            }
            file.exists() && file.length() > 0
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Log.w(TAG, "Coil share path failed for $url", e)
            false
        }
    }

    /** Fallback: download the raw bytes straight into the cache file. */
    private fun downloadToFile(url: String, file: File): Boolean {
        return try {
            val request = okhttp3.Request.Builder().url(url).build()
            shareHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return false
                val body = response.body ?: return false
                file.parentFile?.mkdirs()
                body.byteStream().use { input ->
                    FileOutputStream(file).use { output -> input.copyTo(output) }
                }
            }
            file.exists() && file.length() > 0
        } catch (e: Exception) {
            Log.w(TAG, "Share download failed for $url", e)
            false
        }
    }

    /** File name from the URL's last segment, sanitised, with a kept/known extension. */
    private fun shareFileName(url: String): String {
        val rawName = Uri.parse(url).lastPathSegment
            ?.substringBefore('?')
            ?.substringAfterLast('/')
            ?.takeIf { it.isNotBlank() }
            ?: "poster"
        val sanitized = rawName.filter { it.isLetterOrDigit() || it == '.' || it == '-' || it == '_' }
            .takeIf { it.isNotBlank() } ?: "poster"
        val ext = when (sanitized.substringAfterLast('.', "").lowercase()) {
            "png", "jpg", "jpeg", "webp", "gif" ->
                "." + sanitized.substringAfterLast('.').lowercase()
            else -> ".jpg"
        }
        val base = sanitized.substringBeforeLast('.').takeIf { it.isNotBlank() } ?: "poster"
        return "$base$ext"
    }

    private fun mimeTypeForFile(file: File): String = when (file.extension.lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        else -> "image/*"
    }
}