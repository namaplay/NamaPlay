package com.namaplay.app.utils

import android.content.Context
import android.util.Log
import coil.Coil
import java.io.File
import java.util.Locale

/**
 * App-cache size + clearing.
 *
 * What is counted: everything under [Context.getCacheDir] and
 * EVERY [Context.getExternalCacheDirs] entry (round 78: the old
 * singular getExternalCacheDir missed secondary-storage cache
 * dirs, so those bytes were neither measured nor cleared while
 * Android's storage screen counted them), which includes Coil's
 * disk cache (`cacheDir/image_cache` — see NamaPlayApp).
 * codeCacheDir is deliberately excluded: it holds system-managed
 * compiled code, not disposable app cache, and deleting it under a
 * running app is not safe. Nothing outside the
 * app's own cache dirs is ever touched: favorites, history, watched
 * episodes and settings live in filesDir / SharedPreferences,
 * downloads go to the public Pictures folder, and backups are
 * user-chosen files — none of that is cache and none of it is
 * deleted here. Used by the manual "Clear Cache" card and by
 * automatic cache clearing ([AutoCacheClear], round 55 item 6).
 */
object CacheUtils {
    private const val TAG = "CacheUtils"

    /** Coil's disk-cache dir name under cacheDir (see NamaPlayApp). */
    private const val IMAGE_CACHE_DIR = "image_cache"

    /**
     * The cache dirs that are measured and cleared: internal plus
     * every external cache dir, de-duplicated (the singular
     * externalCacheDir is externalCacheDirs[0], and a volume can
     * repeat). Pure and unit-tested (round 78).
     */
    internal fun cacheDirectories(
        internal: File?,
        external: Array<out File?>
    ): List<File> {
        val seen = mutableSetOf<String>()
        return (listOf(internal) + external.toList()).filterNotNull().filter { dir ->
            val key = try {
                dir.canonicalPath
            } catch (e: Exception) {
                dir.absolutePath
            }
            seen.add(key)
        }
    }

    internal fun cacheDirectories(context: Context): List<File> =
        cacheDirectories(context.cacheDir, context.externalCacheDirs)

    /**
     * Round 79, item 3 — THE one cache measurement. The Settings UI
     * size, the auto-clear decision and the after-clear verification
     * all sum exactly these directories through exactly this
     * function, so the number Jason sees (10.4 MB) is the number the
     * enforcer compares with the limit (5 MB) — there is no second
     * measurement that could disagree. Pure over [directories] so
     * unit tests simulate the over-limit state on real temp dirs.
     */
    internal fun totalSizeBytes(directories: List<File>): Long =
        directories.sumOf { directorySize(it) }

    /** Total size in bytes of the internal + external app cache dirs. */
    fun getCacheSizeBytes(context: Context): Long =
        totalSizeBytes(cacheDirectories(context))

    /**
     * Deletes the CONTENTS of every directory in [directories]
     * (the dirs themselves are kept), except [preserve] — Coil's
     * image_cache dir when Coil already cleared it through its own
     * API, whose journal must not be deleted behind its back.
     * Round 79: extracted from [clearCache] so the auto-clear unit
     * tests exercise the real deletion code on temp dirs, not a
     * copy of it. Returns false if anything failed to delete.
     */
    internal fun clearCacheDirectories(
        directories: List<File>,
        preserve: File? = null
    ): Boolean {
        var ok = true
        directories.forEach { dir ->
            try {
                dir.listFiles()?.forEach { child ->
                    if (preserve != null && child == preserve) return@forEach
                    if (!deleteRecursivelyQuietly(child)) ok = false
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error clearing cache dir: ${dir.path}", e)
                ok = false
            }
        }
        return ok
    }

    /**
     * Clears ONLY cache: Coil's disk cache (through Coil's own API, so
     * its journal stays consistent), every other entry in the internal
     * cache dir, and the contents of every external cache dir. The cache
     * dirs themselves are kept. Returns false if anything failed;
     * partial deletion is still possible in that case.
     *
     * [clearMemoryCache] also drops Coil's in-memory bitmaps (manual
     * clear: stale bitmaps must not be served after the disk files are
     * gone). The automatic background clear passes false so posters
     * already on screen do not flicker/re-download if the app is in
     * the foreground when an automatic check fires.
     */
    fun clearCache(context: Context, clearMemoryCache: Boolean = true): Boolean {
        var ok = true
        // Coil first, through its own API: deleting image_cache files
        // behind a live DiskLruCache leaves its journal/size accounting
        // pointing at files that no longer exist.
        var coilDiskCleared = false
        try {
            val imageLoader = Coil.imageLoader(context)
            imageLoader.diskCache?.clear()
            coilDiskCleared = imageLoader.diskCache != null
            if (clearMemoryCache) imageLoader.memoryCache?.clear()
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing Coil caches", e)
            ok = false
        }
        // Every measured dir is cleared (internal + every external,
        // round 78), through the same directory list the size UI
        // and the auto-clear decision measure (round 79).
        // image_cache is Coil's; it was cleared above. Only delete
        // it by hand when Coil could not clear it (no disk cache /
        // clear failed), preserving the manual-clear guarantee that
        // everything goes.
        val preserve = if (coilDiskCleared)
            context.cacheDir?.let { File(it, IMAGE_CACHE_DIR) } else null
        if (!clearCacheDirectories(cacheDirectories(context), preserve)) ok = false
        return ok
    }

    /**
     * Human-readable size, e.g. "850 B", "12.5 KB", "3.2 MB", "1.1 GB".
     * Digits are localised for display only ([language] "fa" -> Persian
     * digits); the unit letters stay Latin and the decimal point stays "."
     * per the existing digits-only convention. Stored byte counts are
     * untouched. A whole value drops the ".0" so a description size reads
     * exactly as the provider wrote it ("751 MB", not "751.0 MB").
     *
     * Round 22 (E) — the "." is deliberate, not an oversight, and is
     * the same rule as ratings (round 21): the Persian-correct
     * separator U+066B "٫" renders as a diagonal slash in every
     * bundled Persian font (Vazirmatn, Sahel, Samim, Shabnam —
     * verified by rendering the actual font files: "۷٫۹" is visually
     * identical to "۷/۹", while "۷.۹" is an unmistakable dot), so
     * "۷٫۹ GB" would read as "۷/۹ GB" — a fraction, not a decimal.
     * The "." is the decimal point: "۷.۹ GB" means 7.9 GB. It is
     * used consistently by every size surface (quality pills, link
     * group headers, link rows, episode rows, cache size) because
     * they all format through here; there is no second size path
     * that could emit "٫". The "%.1f %s" shape plus the ".0 " strip
     * can never emit a trailing dot.
     */
    fun formatSize(bytes: Long, language: String = LanguageUtils.LANGUAGE_ENGLISH): String =
        formatSizeUs(bytes).localizeDigits(language)

    /** Unlocalised [formatSize]: "751 MB", "1.3 GB", "850 B". */
    private fun formatSizeUs(bytes: Long): String {
        // Round 85 debug: a negative size (corrupt record) reads 0 B.
        if (bytes < 1024) return "${bytes.coerceAtLeast(0L)} B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unitIndex = -1
        while (value >= 1024 && unitIndex < units.lastIndex) {
            value /= 1024
            unitIndex++
        }
        return String.format(Locale.US, "%.1f %s", value, units[unitIndex])
            .replace(".0 ", " ")
    }

    /**
     * Display text for a source's file size (round 13): a single size
     * ("1.3 GB"), or a provider-stated per-episode range ("187–211 MB"
     * — one unit when both bounds land in it, otherwise each bound with
     * its own, e.g. "881 MB–1.2 GB"). Null when the size is unknown, so
     * callers show nothing extra.
     */
    fun formatSourceSize(source: com.namaplay.app.data.model.Source,
                         language: String = LanguageUtils.LANGUAGE_ENGLISH): String? {
        val size = source.size ?: return null
        val max = source.sizeMax
        val text = if (max == null || max <= size) formatSize(size, language)
            else formatSizeRange(size, max, language)
        // Round 122: a per-quality description size copied onto
        // every episode is approximate for this episode — the
        // "≈" says so wherever it renders, and the size/range
        // itself stays visible as the fallback until the exact
        // probed size replaces it.
        return if (source.sizeIsApproximate) "≈$text" else text
    }

    /**
     * Round 122: [formatSourceSize] refined by an exact probed
     * size ([SourceSizeProbe]) when one has landed — the exact
     * value with no approximate mark. Until then (and on probe
     * failure) the existing size/range renders unchanged,
     * approximate mark included: the fallback is never hidden
     * while waiting.
     */
    fun formatSourceSize(source: com.namaplay.app.data.model.Source,
                         language: String, exactBytes: Long?): String? =
        if (exactBytes != null && exactBytes > 0) formatSize(exactBytes, language)
        else formatSourceSize(source, language)

    /** "187–211 MB" / "881 MB–1.2 GB" (see [formatSourceSize]). */
    fun formatSizeRange(minBytes: Long, maxBytes: Long,
                        language: String = LanguageUtils.LANGUAGE_ENGLISH): String {
        val lo = formatSizeUs(minBytes)
        val hi = formatSizeUs(maxBytes)
        val loUnit = lo.substringAfterLast(' ')
        val hiUnit = hi.substringAfterLast(' ')
        val merged = if (loUnit == hiUnit)
            "${lo.substringBeforeLast(' ')}–${hi.substringBeforeLast(' ')} $hiUnit"
        else "$lo–$hi"
        return merged.localizeDigits(language)
    }

    /**
     * Recursive size of [dir]. Round 78: one unreadable or
     * vanishing entry must not abort the whole measurement — the
     * old walkTopDown threw out of the loop and returned a partial
     * undercount, which could read as "below the limit" and skip
     * a clear that was due. Each entry is handled on its own;
     * symlinks are not followed (their target is outside the
     * cache or counted at its real path).
     */
    internal fun directorySize(dir: File?): Long {
        if (dir == null) return 0L
        var size = 0L
        val stack = ArrayDeque<File>()
        stack.add(dir)
        while (stack.isNotEmpty()) {
            val current = stack.removeLast()
            try {
                if (current != dir && isSymlink(current)) continue
                if (current.isDirectory) {
                    current.listFiles()?.forEach { stack.add(it) }
                } else if (current.isFile) {
                    size += current.length()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error measuring cache entry: ${current.path}", e)
            }
        }
        return size
    }

    /** True when [file]'s canonical path differs from its literal one. */
    private fun isSymlink(file: File): Boolean = try {
        val parent = file.parentFile
        val canonicalParent = parent?.canonicalFile ?: parent
        File(canonicalParent, file.name).canonicalPath != file.canonicalPath
    } catch (e: Exception) {
        false
    }

    private fun deleteRecursivelyQuietly(file: File): Boolean {
        return try {
            file.deleteRecursively()
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting cached file: ${file.path}", e)
            false
        }
    }
}
