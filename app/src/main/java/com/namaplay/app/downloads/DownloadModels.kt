package com.namaplay.app.downloads

import com.namaplay.app.data.model.PlaybackProgress
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile

/**
 * Round 100 — in-app download engine: model + pure logic.
 *
 * Everything in this file is Android-free so the range/filename/state
 * rules are unit-tested directly (DownloadLogicTest). The Android
 * parts (service, MediaStore, notifications, persistence) live in
 * [DownloadManager], DownloadService and DownloadStore.
 */

/**
 * The engine's full persisted record for one download. The UI sees
 * the slimmer [DownloadItem] projection (DownloadManager.items);
 * [DownloadStatus] is defined with that contract in
 * DownloadManager.kt. [totalBytes] is -1 while the server has not
 * told us a size; [etaSeconds] is -1 when it cannot be estimated.
 * [outputUri]/[outputPath]/[outputSizeBytes] are the completion
 * record: on API 29+ the uri is the MediaStore content uri and the
 * path is the display path ("Download/NamaPlay/<name>"); on older
 * Android both point at the app-specific Downloads/NamaPlay file.
 */
/**
 * Catalogue identity of a download (round 100 addition), threaded
 * from the movie / series enqueue callers for grouping and for
 * opening the title's details page: [mediaType] is
 * [MEDIA_TYPE_MOVIE] / [MEDIA_TYPE_SERIES], [contentId] the
 * catalogue id, [seasonId]/[episodeId] for series, and the titles
 * the details page carries (series title, not the composite
 * episode download title). Null/absent for downloads enqueued
 * without a catalogue identity — those show no View-details entry,
 * never a guessed match. Round 103: identity is NOT a playback
 * sync key any more; watching a download never touches Continue
 * Watching (see the watched fields on [DownloadRecord]).
 */
data class DownloadCatalogueRef(
    val mediaType: String,
    val contentId: Int,
    val seasonId: Int? = null,
    val episodeId: Int? = null,
    val title: String,
    val faTitle: String? = null,
    val seasonTitle: String? = null,
    val episodeTitle: String? = null
)

data class DownloadRecord(
    val id: String,
    val title: String,
    val url: String,
    val posterUrl: String? = null,
    val quality: String? = null,
    val sourceType: String? = null,
    /** [MEDIA_TYPE_MOVIE] / [MEDIA_TYPE_SERIES] from the enqueue
     *  caller, null when unknown (All tab only). */
    val mediaType: String? = null,
    val fileName: String,
    val mimeType: String,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Long = -1L,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val completedAt: Long = 0L,
    val errorMessage: String? = null,
    val outputUri: String? = null,
    val outputPath: String? = null,
    val outputSizeBytes: Long = 0L,
    /** Validators for If-Range resume; refreshed on every response. */
    val etag: String? = null,
    val lastModified: String? = null,
    /** Catalogue identity (see [DownloadCatalogueRef]); 0 = unknown. */
    val contentId: Int = 0,
    val seasonId: Int = 0,
    val episodeId: Int = 0,
    val catalogueTitle: String? = null,
    val catalogueFaTitle: String? = null,
    val seasonTitle: String? = null,
    val episodeTitle: String? = null,
    /** Interrupted by a network loss; auto-resume restarts it when
     *  the network returns (status stays QUEUED meanwhile). */
    val waitingForNetwork: Boolean = false,
    /** Round 101: the user explicitly resumed this download, so it
     *  bypasses the Wi-Fi-only gate (manual resume = start now).
     *  Cleared on pause/cancel/complete; enqueues never set it. */
    val wifiGateOverride: Boolean = false,
    /** Locally cached poster file (filesDir/download-posters),
     *  fetched at enqueue so list/details work fully offline. */
    val posterLocalPath: String? = null,
    /**
     * Round 103 — watched state of THIS download, kept on the
     * record itself and nowhere else. Playing a downloaded file
     * in NamaPlay's player updates only these fields: it creates
     * no PlaybackRecord, so the title never appears in Continue
     * Watching / Home from download playback, and a streamed
     * title's Continue Watching entry is never moved by it.
     * [watchedFinished] uses the shared PlaybackProgress rule
     * (95% / last-60-seconds / ended) at save time.
     */
    val watchedPositionMs: Long = 0L,
    val watchedDurationMs: Long = 0L,
    val watchedFinished: Boolean = false,
    /**
     * Round 110 — bounded auto-retry state. [retryAttempts] counts
     * consecutive network failures since the last real progress (or
     * manual resume); [nextRetryAtMs] is the earliest moment the
     * next automatic attempt may start (exponential backoff), 0
     * when no retry is scheduled. Persisted so a process death
     * during backoff cannot restart the tight loop.
     */
    val retryAttempts: Int = 0,
    val nextRetryAtMs: Long = 0L
) {
    /** The catalogue ref, or null when identity is incomplete. */
    val catalogueRef: DownloadCatalogueRef?
        get() {
            val type = normalizeMediaType(mediaType) ?: return null
            if (contentId <= 0) return null
            if (type == MEDIA_TYPE_SERIES &&
                (seasonId <= 0 || episodeId <= 0)
            ) {
                return null
            }
            return DownloadCatalogueRef(
                mediaType = type,
                contentId = contentId,
                seasonId = seasonId.takeIf { it > 0 },
                episodeId = episodeId.takeIf { it > 0 },
                title = catalogueTitle?.takeIf { it.isNotBlank() } ?: title,
                faTitle = catalogueFaTitle,
                seasonTitle = seasonTitle,
                episodeTitle = episodeTitle
            )
        }

    /** 0f..1f, or null while the total size is unknown. */
    val progressFraction: Float?
        get() = when {
            status == DownloadStatus.COMPLETED -> 1f
            totalBytes > 0L ->
                (downloadedBytes.toDouble() / totalBytes.toDouble())
                    .coerceIn(0.0, 1.0).toFloat()
            else -> null
        }

    val isActive: Boolean
        get() = status == DownloadStatus.QUEUED ||
            status == DownloadStatus.DOWNLOADING

    /**
     * Where playing this download resumes, or null to start from
     * the beginning: never played, position 0, or finished
     * (a finished download replays from the start, exactly like
     * a finished Continue Watching entry).
     */
    val watchedResumePositionMs: Long?
        get() = if (watchedFinished) {
            null
        } else {
            watchedPositionMs.takeIf { it > 0L }
        }
}

object DownloadLogic {

    // ---- URL / filename ----

    /** Only plain http(s) file URLs are downloadable. */
    fun isDownloadableUrl(url: String): Boolean {
        val trimmed = url.trim()
        val lower = trimmed.lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            return false
        }
        // Adaptive playlists are not single files; downloading the
        // playlist text would produce a useless "completed" file, so
        // the engine refuses them instead of faking a download.
        val ext = extensionFromUrl(trimmed)
        return ext != "m3u8" && ext != "mpd"
    }

    /**
     * Lowercase extension of the URL path (query/fragment stripped,
     * percent-escapes in the last segment decoded), or null when the
     * path has no plausible extension.
     */
    fun extensionFromUrl(url: String): String? {
        val path = url.trim()
            .substringBefore('#')
            .substringBefore('?')
            .substringAfter("://", "")
        val segment = percentDecode(path.substringAfterLast('/'))
        val ext = segment.substringAfterLast('.', "")
            .lowercase()
            .takeIf { it.length in 2..5 && it.all { c -> c.isLetterOrDigit() } }
        return ext
    }

    private fun percentDecode(value: String): String {
        if (!value.contains('%')) return value
        val bytes = mutableListOf<Byte>()
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (c == '%' && i + 2 < value.length) {
                val hex = value.substring(i + 1, i + 3).toIntOrNull(16)
                if (hex != null) {
                    bytes.add(hex.toByte())
                    i += 3
                    continue
                }
            }
            c.toString().toByteArray(Charsets.UTF_8).forEach { bytes.add(it) }
            i++
        }
        return bytes.toByteArray().toString(Charsets.UTF_8)
    }

    private val KNOWN_EXTENSIONS = setOf(
        "mp4", "mkv", "webm", "mov", "avi", "m4v", "ts", "mpg", "mpeg",
        "3gp", "wmv", "flv", "mp3", "m4a", "aac", "ogg", "flac", "wav",
        "srt", "vtt", "ass", "zip", "rar", "7z", "pdf"
    )

    /**
     * Safe single-segment file name for [title] + the extension of
     * [url] (default .mp4 for extensionless/unknown links, which is
     * what the catalogue's direct links are). Persian titles keep
     * their letters; path separators and other unsafe characters are
     * removed, so a hostile title can never traverse out of
     * Downloads/NamaPlay.
     */
    fun fileNameFor(title: String, url: String): String {
        val ext = extensionFromUrl(url)
            ?.takeIf { it in KNOWN_EXTENSIONS } ?: "mp4"
        var base = title.trim()
        // A title that already ends with the same extension should
        // not become "name.mp4.mp4".
        if (base.lowercase().endsWith(".$ext")) {
            base = base.dropLast(ext.length + 1)
        }
        val cleaned = sanitizeBaseName(base)
        return "$cleaned.$ext"
    }

    fun sanitizeBaseName(raw: String): String {
        val replaced = raw.map { c ->
            when {
                c.isLetterOrDigit() -> c
                c == ' ' || c == '-' || c == '_' || c == '.' ||
                    c == '(' || c == ')' || c == '[' || c == ']' -> c
                // ZWNJ keeps Persian words readable in the file name.
                c == '‌' -> c
                else -> ' '
            }
        }.joinToString("")
        val collapsed = replaced
            .replace(Regex("\\s+"), " ")
            .trim(' ', '.', '-', '_')
        return collapsed.take(100).trim(' ', '.')
            .ifBlank { "NamaPlay download" }
    }

    /**
     * [fileName] made unique against [existing] (case-insensitive,
     * like the filesystems/MediaStore it lands on) by appending
     * " (1)", " (2)", … before the extension.
     */
    fun dedupeFileName(fileName: String, existing: Collection<String>): String {
        val taken = existing.map { it.lowercase() }.toSet()
        if (fileName.lowercase() !in taken) return fileName
        val dot = fileName.lastIndexOf('.')
        val base = if (dot > 0) fileName.substring(0, dot) else fileName
        val ext = if (dot > 0) fileName.substring(dot) else ""
        var n = 1
        while (true) {
            val candidate = "$base ($n)$ext"
            if (candidate.lowercase() !in taken) return candidate
            n++
        }
    }

    fun mimeTypeFor(fileName: String): String =
        when (fileName.substringAfterLast('.', "").lowercase()) {
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "mov" -> "video/quicktime"
            "avi" -> "video/x-msvideo"
            "ts" -> "video/mp2t"
            "mpg", "mpeg" -> "video/mpeg"
            "3gp" -> "video/3gpp"
            "wmv" -> "video/x-ms-wmv"
            "flv" -> "video/x-flv"
            "mp3" -> "audio/mpeg"
            "m4a", "aac" -> "audio/mp4"
            "ogg" -> "audio/ogg"
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "srt" -> "application/x-subrip"
            "vtt" -> "text/vtt"
            "ass" -> "text/x-ssa"
            "zip" -> "application/zip"
            "rar" -> "application/vnd.rar"
            "7z" -> "application/x-7z-compressed"
            "pdf" -> "application/pdf"
            else -> "application/octet-stream"
        }

    // ---- HTTP Range validation ----

    data class ContentRange(val start: Long, val end: Long, val total: Long?)

    /** Parses "bytes <start>-<end>/<total|*>"; null when malformed. */
    fun parseContentRange(header: String?): ContentRange? {
        val match = header?.trim()?.let {
            Regex("""bytes\s+(\d+)-(\d+)/(\d+|\*)""", RegexOption.IGNORE_CASE)
                .matchEntire(it)
        } ?: return null
        val start = match.groupValues[1].toLongOrNull() ?: return null
        val end = match.groupValues[2].toLongOrNull() ?: return null
        val total = match.groupValues[3].takeIf { it != "*" }?.toLongOrNull()
        if (end < start) return null
        if (total != null && total <= end) return null
        return ContentRange(start, end, total)
    }

    /** Total from a 416 unsatisfiable-range header. */
    fun parseUnsatisfiableTotal(header: String?): Long? =
        header?.trim()?.let {
            Regex(
                """bytes\s+\*/(\d+)""", RegexOption.IGNORE_CASE
            ).matchEntire(it)
        }?.groupValues?.get(1)?.toLongOrNull()

    enum class RangeDecision {
        /** 206 starting exactly at the requested offset: append. */
        APPEND_BODY,

        /** 200 (fresh download, or server ignored Range/If-Range):
         *  truncate the partial and write this body from byte 0. */
        WRITE_BODY_FROM_START,

        /** 416 with a stale offset: discard this response and make a
         *  fresh request from byte 0. */
        RESTART_REQUEST,

        /** 416 and we already hold every byte: publish as complete. */
        ALREADY_COMPLETE,

        /** Anything inconsistent: write nothing, fail honestly. */
        FAIL
    }

    data class RangePlan(
        val decision: RangeDecision,
        /** Best known total size after this response; -1 unknown. */
        val totalBytes: Long,
        val error: String? = null
    )

    /**
     * Strict resume validation. The one unforgivable outcome is
     * appending bytes at the wrong offset (a silently corrupt file),
     * so a 206 is only accepted when its Content-Range starts exactly
     * at [requestedOffset] and its length agrees with the header; a
     * 200 to a Range request restarts from zero instead of appending.
     */
    fun decideRange(
        httpCode: Int,
        requestedOffset: Long,
        contentRangeHeader: String?,
        contentLength: Long,
        knownTotal: Long
    ): RangePlan = when (httpCode) {
        200 -> RangePlan(
            RangeDecision.WRITE_BODY_FROM_START,
            totalBytes = if (contentLength > 0) contentLength else -1L
        )
        206 -> {
            val range = parseContentRange(contentRangeHeader)
            when {
                range == null -> RangePlan(
                    RangeDecision.FAIL, knownTotal,
                    "Server sent an invalid Content-Range"
                )
                range.start != requestedOffset -> RangePlan(
                    RangeDecision.FAIL, knownTotal,
                    "Server resumed at the wrong offset " +
                        "(${range.start} instead of $requestedOffset)"
                )
                contentLength >= 0 &&
                    contentLength != range.end - range.start + 1 -> RangePlan(
                    RangeDecision.FAIL, knownTotal,
                    "Server sent a mismatched Content-Length"
                )
                else -> RangePlan(
                    RangeDecision.APPEND_BODY,
                    totalBytes = range.total
                        ?: if (contentLength > 0) requestedOffset + contentLength
                        else knownTotal
                )
            }
        }
        416 -> when {
            knownTotal > 0 && requestedOffset == knownTotal ->
                RangePlan(RangeDecision.ALREADY_COMPLETE, knownTotal)
            // Round 111: a 416 may state the total in its
            // Content-Range; holding exactly that many bytes
            // is complete even if the total was unknown before.
            parseUnsatisfiableTotal(contentRangeHeader)
                ?.takeIf { it > 0 && it == requestedOffset } != null ->
                RangePlan(
                    RangeDecision.ALREADY_COMPLETE, requestedOffset
                )
            requestedOffset > 0 ->
                RangePlan(RangeDecision.RESTART_REQUEST, -1L)
            else -> RangePlan(
                RangeDecision.FAIL, knownTotal, "HTTP 416"
            )
        }
        else -> RangePlan(
            RangeDecision.FAIL, knownTotal, "HTTP $httpCode"
        )
    }

    // ---- State transitions ----

    fun canPause(status: DownloadStatus): Boolean =
        status == DownloadStatus.QUEUED || status == DownloadStatus.DOWNLOADING

    fun canResume(status: DownloadStatus): Boolean =
        status == DownloadStatus.PAUSED || status == DownloadStatus.FAILED ||
            // Round 101: a QUEUED item held by the Wi-Fi/network
            // gate can be resumed too — that explicit tap is the
            // "start now" override, never a dead button.
            status == DownloadStatus.QUEUED

    fun canCancel(status: DownloadStatus): Boolean =
        status == DownloadStatus.QUEUED || status == DownloadStatus.DOWNLOADING ||
            status == DownloadStatus.PAUSED

    fun canRetry(status: DownloadStatus): Boolean =
        status == DownloadStatus.FAILED || status == DownloadStatus.CANCELLED ||
            status == DownloadStatus.PAUSED

    /**
     * Records as they should look after a process restart: a download
     * that was DOWNLOADING when the process died becomes QUEUED again
     * (the manager restarts it in-process and raises the service;
     * round 101). Transient speed/eta never
     * survive.
     */
    fun reconcileOnLoad(items: List<DownloadRecord>): List<DownloadRecord> =
        items.map { item ->
            val status = if (item.status == DownloadStatus.DOWNLOADING) {
                DownloadStatus.QUEUED
            } else {
                item.status
            }
            item.copy(status = status, speedBytesPerSec = 0L, etaSeconds = -1L)
        }

    // ---- Watched state (round 103, download-local) ----

    /**
     * [record] with a download-playback position saved onto it —
     * the ONLY store download playback writes. Duration follows
     * the shared rule (an unknown reported duration never erases
     * a known one), position is clamped into the duration, an
     * ended playback lands exactly on the duration, and finished
     * is recomputed every save, so replaying a finished download
     * and stopping early makes it unfinished (resumable) again.
     */
    fun withWatchedProgress(
        record: DownloadRecord,
        positionMs: Long,
        durationMs: Long,
        ended: Boolean
    ): DownloadRecord {
        val duration = PlaybackProgress.resolvedDurationMs(
            reportedMs = durationMs,
            storedMs = record.watchedDurationMs,
            entryMs = 0L
        )
        val position = when {
            ended && duration > 0L -> duration
            duration > 0L ->
                positionMs.coerceIn(0L, duration)
            else -> positionMs.coerceAtLeast(0L)
        }
        return record.copy(
            watchedPositionMs = position,
            watchedDurationMs = duration,
            watchedFinished = PlaybackProgress.isFinished(
                position, duration, ended
            )
        )
    }

    // ---- Speed / ETA ----

    /** Exponentially smoothed speed; keeps the needle steady. */
    fun smoothedSpeed(previous: Long, bytesDelta: Long, elapsedMs: Long): Long {
        if (elapsedMs <= 0 || bytesDelta < 0) return previous
        val instant = bytesDelta * 1000L / elapsedMs
        return if (previous <= 0) instant
        else (previous * 7 + instant * 3) / 10
    }

    /** Seconds remaining, 0 when complete, -1 when unknowable. */
    fun etaSeconds(totalBytes: Long, downloadedBytes: Long, speed: Long): Long =
        when {
            totalBytes > 0 && downloadedBytes >= totalBytes -> 0L
            totalBytes <= 0 || speed <= 0 -> -1L
            else -> (totalBytes - downloadedBytes + speed - 1) / speed
        }

    // ---- Failure classification / bounded auto-retry (round 110) ----

    /**
     * Why a download stopped, for the retry decision. Before round
     * 110 every [java.io.IOException] — including "No space left on
     * device" from the partial-file write and publish copy — was
     * treated as a network loss: with auto-resume on and the
     * network up, the record went back to QUEUED and the engine's
     * finally-block pump relaunched it immediately, forever, with
     * no backoff. Storage failures now fail fast as FAILED and
     * network failures retry a bounded number of times with
     * exponential backoff (see [DownloadRetryPolicy]).
     */
    enum class FailureKind {
        /** Transport failure (DNS/connect/timeout/socket/SSL, a
         *  dropped body, HTTP 429/5xx): worth a bounded retry. */
        NETWORK,

        /** The device could not store the bytes (full disk,
         *  unwritable folder, lost SAF permission): retrying
         *  without the user freeing space / fixing the folder
         *  cannot succeed, so fail fast with a clear state. */
        STORAGE,

        /** Anything else (HTTP 4xx, empty/corrupt body, size
         *  mismatch): retrying the same request cannot help. */
        FATAL
    }

    /** A download failure with its [FailureKind] decided at the
     *  throw site, where the phase (transfer vs publish) is known. */
    class DownloadFailed(
        message: String,
        val kind: FailureKind = FailureKind.FATAL
    ) : Exception(message)

    /** Writing the partial file failed (full disk / IO error on
     *  the local file), as opposed to reading the network body. */
    class StorageWriteException(cause: Throwable) :
        Exception(cause.message, cause)

    /**
     * Classify a failure that was not already typed at its throw
     * site. The cause chain is walked because OkHttp / the
     * filesystem wrap the real reason (e.g. an ErrnoException
     * "No space left on device" inside an IOException).
     */
    fun classifyFailure(e: Throwable): FailureKind {
        var current: Throwable? = e
        while (current != null) {
            when (current) {
                is DownloadFailed -> return current.kind
                is StorageWriteException -> return FailureKind.STORAGE
                is SizeMismatch -> return FailureKind.FATAL
                is DownloadInterrupted -> return FailureKind.FATAL
                is SecurityException -> return FailureKind.STORAGE
                is java.io.FileNotFoundException ->
                    return FailureKind.STORAGE
            }
            val message = current.message.orEmpty()
            if (message.contains("No space left", ignoreCase = true) ||
                message.contains("ENOSPC", ignoreCase = true) ||
                message.contains("not enough space", ignoreCase = true) ||
                message.contains("Disk quota", ignoreCase = true)
            ) {
                return FailureKind.STORAGE
            }
            current = current.cause
        }
        return if (e is java.io.IOException) {
            FailureKind.NETWORK
        } else {
            FailureKind.FATAL
        }
    }

    /** True when [message] chain says the disk is full. */
    fun isStorageFull(e: Throwable): Boolean {
        var current: Throwable? = e
        while (current != null) {
            val message = current.message.orEmpty()
            if (message.contains("No space left", ignoreCase = true) ||
                message.contains("ENOSPC", ignoreCase = true) ||
                message.contains("not enough space", ignoreCase = true)
            ) {
                return true
            }
            current = current.cause
        }
        return false
    }

    object DownloadRetryPolicy {
        /** Automatic retries after the first failure. */
        const val MAX_AUTO_RETRIES = 5
        const val BASE_BACKOFF_MS = 5_000L
        const val MAX_BACKOFF_MS = 300_000L

        /** Bytes of real progress that reset the attempt counter:
         *  a download that keeps advancing between drops is
         *  making progress, not looping. */
        const val PROGRESS_RESET_BYTES = 1024L * 1024L

        /**
         * Delay before automatic retry number [attempt] (1-based):
         * 5s, 10s, 20s, 40s, 80s, … capped at [MAX_BACKOFF_MS].
         */
        fun backoffMs(attempt: Int): Long {
            if (attempt <= 1) return BASE_BACKOFF_MS
            var delay = BASE_BACKOFF_MS
            // Capped iterations: the delay saturates at
            // MAX_BACKOFF_MS within a few doublings, so a
            // corrupt huge attempt count must not spin here.
            repeat(minOf(attempt - 1, 16)) {
                delay = (delay * 2).coerceAtMost(MAX_BACKOFF_MS)
            }
            return delay.coerceAtMost(MAX_BACKOFF_MS)
        }

        /**
         * Whether a failure may auto-retry. Only network failures,
         * only with auto-resume on (the user's setting), and only
         * until the bounded budget is spent. [attemptsSoFar] is the
         * count BEFORE this failure.
         */
        fun shouldAutoRetry(
            kind: FailureKind,
            attemptsSoFar: Int,
            autoResume: Boolean
        ): Boolean = kind == FailureKind.NETWORK && autoResume &&
            attemptsSoFar < MAX_AUTO_RETRIES

        /**
         * Attempt count to store after a failure: real progress
         * since the attempt started resets the budget first.
         */
        fun attemptsAfterFailure(
            attemptsSoFar: Int,
            bytesAtAttemptStart: Long,
            bytesNow: Long
        ): Int {
            val base = if (bytesNow - bytesAtAttemptStart >=
                PROGRESS_RESET_BYTES
            ) {
                0
            } else {
                attemptsSoFar.coerceAtLeast(0)
            }
            return base + 1
        }
    }

    // ---- Partial-file writing ----

    class DownloadInterrupted : Exception("interrupted")

    class SizeMismatch(message: String) : Exception(message)

    /**
     * Writes [input] into [file] at [startOffset] (truncating first
     * when the offset is 0), reporting the absolute position through
     * [onProgress]. Returns the final file length. Throws
     * [DownloadInterrupted] when [isInterrupted] turns true between
     * chunks (pause/cancel — the bytes written so far stay valid for
     * resume), and [SizeMismatch] if the server sends more than the
     * announced [totalBytes].
     */
    fun writeStream(
        input: InputStream,
        file: File,
        startOffset: Long,
        totalBytes: Long,
        isInterrupted: () -> Boolean,
        onProgress: (Long) -> Unit
    ): Long {
        file.parentFile?.mkdirs()
        // Round 110: local-file failures (open/truncate/seek/
        // write/sync — e.g. a full disk) are wrapped as
        // StorageWriteException so the engine fails fast instead
        // of mistaking them for a network loss and retrying
        // forever. Input-read failures stay plain IOExceptions
        // (network class).
        val raf = try {
            RandomAccessFile(file, "rw")
        } catch (e: java.io.IOException) {
            throw StorageWriteException(e)
        }
        raf.use {
            try {
                if (startOffset == 0L) raf.setLength(0L)
                raf.seek(startOffset)
            } catch (e: java.io.IOException) {
                throw StorageWriteException(e)
            }
            var position = startOffset
            // Round 111: 256KB chunks (was 64KB) — fewer read/write
            // syscalls and less per-chunk overhead on fast links,
            // for both the single-stream and segment writers.
            val buffer = ByteArray(256 * 1024)
            while (true) {
                if (isInterrupted()) throw DownloadInterrupted()
                val read = input.read(buffer)
                if (read < 0) break
                if (read == 0) continue
                try {
                    raf.write(buffer, 0, read)
                } catch (e: java.io.IOException) {
                    throw StorageWriteException(e)
                }
                position += read
                if (totalBytes > 0 && position > totalBytes) {
                    throw SizeMismatch(
                        "Server sent more bytes than announced " +
                            "($position > $totalBytes)"
                    )
                }
                onProgress(position)
            }
            try {
                raf.fd.sync()
            } catch (e: java.io.IOException) {
                throw StorageWriteException(e)
            }
            return position
        }
    }
}
