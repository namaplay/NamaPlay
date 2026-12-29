package com.namaplay.app.downloads

import java.io.File

/**
 * Round 111 — segmented (multi-connection) downloading, pure logic.
 *
 * A download the server allows Range requests on is split into
 * fixed-size segments fetched by several connections at once, which
 * defeats per-connection throttling (the usual reason a single
 * stream crawls while the line itself is fast) and localises drops:
 * a dead connection only loses its own segment's tail, and that
 * segment resumes from its part file instead of the whole download
 * stalling behind one socket.
 *
 * On disk (all inside the existing download-partials folder):
 *  - `<id>.part`     the contiguous prefix downloaded before
 *                    segmentation started (empty for a fresh
 *                    segmented download),
 *  - `<id>.seg<N>`   segment N's bytes, contiguous from its start,
 *  - `<id>.segments` the plan (see [SegmentPlan.encode]).
 * Part-file lengths are the progress truth, exactly like the
 * single-stream partial's length, so pause / process death / resume
 * need no extra bookkeeping: every segment Range-resumes from its
 * own length. When all segments land they are appended onto the
 * prefix and the existing publish path takes over unchanged.
 *
 * Fallback is a first-class outcome, never an error: a server that
 * answers a segment Range request with 200 (Range ignored) sends
 * the download back to the single-stream engine with the contiguous
 * prefix kept ([contiguousPrefixBytes]), and small files / unknown
 * sizes / connections = 1 never segment at all.
 */
object SegmentedDownload {

    /** Files smaller than this download single-stream: segmenting
     *  them buys nothing and only adds requests. */
    const val MIN_SEGMENTED_BYTES = 8L * 1024 * 1024

    /** Segment size bounds. Segments outnumber connections (about
     *  four per connection) so a slow connection's tail cannot hold
     *  the whole download hostage — fast workers simply pull more
     *  segments from the queue. */
    const val MIN_SEGMENT_BYTES = 4L * 1024 * 1024
    const val MAX_SEGMENT_BYTES = 32L * 1024 * 1024

    /** First probe: ask for this many bytes from the resume offset.
     *  A 206 answer proves Range support and reveals the total; the
     *  probed bytes themselves become the head of segment 0 (or of
     *  the single-stream partial when segmentation does not apply),
     *  so the probe never wastes the bytes it fetched. Smaller than
     *  [MIN_SEGMENT_BYTES], so it always fits inside segment 0. */
    const val PROBE_BYTES = 1024L * 1024

    /** In-place retries of one segment before the whole download
     *  falls back to the job-level bounded retry (round 110). */
    const val MAX_SEGMENT_ATTEMPTS = 4

    /** Delay before segment retry number [attempt] (1-based). */
    fun segmentRetryDelayMs(attempt: Int): Long = when {
        attempt <= 1 -> 1_000L
        attempt == 2 -> 2_000L
        else -> 4_000L
    }

    /**
     * The persisted plan. [baseOffset] is the contiguous prefix
     * already held in `<id>.part` when segmentation began (0 for a
     * fresh download); segments cover `[baseOffset, totalBytes)`.
     * The plan is stored rather than re-derived because the user may
     * change the connections setting between pause and resume, and
     * the part files on disk only match the original split.
     */
    data class SegmentPlan(
        val baseOffset: Long,
        val totalBytes: Long,
        val segmentBytes: Long
    ) {
        val segmentCount: Int
            get() {
                val remaining = totalBytes - baseOffset
                if (remaining <= 0L || segmentBytes <= 0L) return 0
                return ((remaining + segmentBytes - 1) / segmentBytes)
                    .toInt()
            }

        fun segmentStart(index: Int): Long =
            baseOffset + index * segmentBytes

        /** Exclusive end of segment [index]. */
        fun segmentEnd(index: Int): Long =
            minOf(segmentStart(index) + segmentBytes, totalBytes)

        fun segmentLength(index: Int): Long =
            segmentEnd(index) - segmentStart(index)

        /** Sidecar text form: `v1 <base> <total> <segmentBytes>`. */
        fun encode(): String =
            "v1 $baseOffset $totalBytes $segmentBytes"

        companion object {
            /** Null on anything malformed — a corrupt sidecar must
             *  degrade to single-stream, never crash or corrupt. */
            fun decode(text: String?): SegmentPlan? {
                val parts = text?.trim()?.split(Regex("\\s+"))
                    ?: return null
                if (parts.size != 4 || parts[0] != "v1") return null
                val base = parts[1].toLongOrNull() ?: return null
                val total = parts[2].toLongOrNull() ?: return null
                val segment = parts[3].toLongOrNull() ?: return null
                if (base < 0L || total <= base || segment <= 0L) {
                    return null
                }
                // Sanity: refuse plans that would mean an absurd
                // number of part files.
                val plan = SegmentPlan(base, total, segment)
                if (plan.segmentCount !in 1..4096) return null
                return plan
            }
        }
    }

    /** True when [totalBytes] is worth segmenting at all. */
    fun shouldSegment(totalBytes: Long, connections: Int): Boolean =
        connections > 1 && totalBytes >= MIN_SEGMENTED_BYTES

    /**
     * Plan for the remaining `[baseOffset, totalBytes)` range, or
     * null when segmentation does not apply (single connection,
     * small/unknown total, nothing left worth splitting).
     */
    fun planFor(
        baseOffset: Long,
        totalBytes: Long,
        connections: Int
    ): SegmentPlan? {
        if (!shouldSegment(totalBytes, connections)) return null
        val remaining = totalBytes - baseOffset
        if (remaining < MIN_SEGMENTED_BYTES) return null
        // ~4 segments per connection, clamped to the size bounds.
        val target = remaining / (connections * 4L)
        val segmentBytes = target.coerceIn(
            MIN_SEGMENT_BYTES, MAX_SEGMENT_BYTES
        )
        val plan = SegmentPlan(baseOffset, totalBytes, segmentBytes)
        // A single segment is just the single-stream engine with
        // extra steps; only segment when it really splits.
        return if (plan.segmentCount >= 2) plan else null
    }

    /**
     * Bytes held in total: the prefix plus every part file, each
     * part clamped to its segment length (a part longer than its
     * segment is corrupt and only its valid head counts).
     */
    fun downloadedBytes(plan: SegmentPlan, partLengths: List<Long>): Long {
        var total = plan.baseOffset
        for (index in 0 until plan.segmentCount) {
            val length = partLengths.getOrElse(index) { 0L }
            total += length.coerceIn(0L, plan.segmentLength(index))
        }
        return total
    }

    /** True when every segment is fully on disk. */
    fun isComplete(plan: SegmentPlan, partLengths: List<Long>): Boolean =
        (0 until plan.segmentCount).all { index ->
            (partLengths.getOrElse(index) { 0L }) >=
                plan.segmentLength(index)
        }

    /**
     * Length of the contiguous prefix the parts form together with
     * the base prefix — what single-stream resume can keep when
     * segmentation is abandoned (connections set to 1, or the
     * server stopped honouring Range). Leading complete segments
     * extend the prefix; the first incomplete one contributes its
     * partial length and ends it.
     */
    fun contiguousPrefixBytes(
        plan: SegmentPlan,
        partLengths: List<Long>
    ): Long {
        var prefix = plan.baseOffset
        for (index in 0 until plan.segmentCount) {
            val length = partLengths.getOrElse(index) { 0L }
                .coerceIn(0L, plan.segmentLength(index))
            prefix += length
            if (length < plan.segmentLength(index)) break
        }
        return prefix
    }

    /** What to do with one segment response. */
    enum class SegmentDecision {
        /** 206 starting exactly at the requested offset, ending
         *  inside the segment, same total: write the body. */
        ACCEPT,

        /** 200: the server ignored Range. Segmentation cannot work
         *  against it — fall back to single-stream (prefix kept). */
        FALLBACK_SINGLE,

        /** 429 / 5xx: transient, retry the segment. */
        RETRY,

        /** The file changed under us (416, or a 206 whose total no
         *  longer matches the plan): the parts cannot be trusted
         *  against the new file — restart the download cleanly. */
        RESTART_CLEAN,

        /** Anything else inconsistent: fail honestly, write nothing. */
        FAIL
    }

    /**
     * Strict validation of a segment response, same principle as
     * [DownloadLogic.decideRange]: the unforgivable outcome is
     * writing bytes at the wrong offset. [requestedStart] is the
     * absolute offset asked for (segment start + part length),
     * [segmentEndExclusive] the segment's end; a 206 must start
     * exactly at [requestedStart], end before the segment end, and
     * agree on the plan's total when it states one.
     */
    fun decideSegmentResponse(
        httpCode: Int,
        requestedStart: Long,
        segmentEndExclusive: Long,
        contentRangeHeader: String?,
        contentLength: Long,
        planTotalBytes: Long
    ): SegmentDecision = when (httpCode) {
        200 -> SegmentDecision.FALLBACK_SINGLE
        206 -> {
            val range = DownloadLogic.parseContentRange(contentRangeHeader)
            when {
                range == null -> SegmentDecision.FAIL
                range.start != requestedStart -> SegmentDecision.FAIL
                range.end >= segmentEndExclusive ->
                    SegmentDecision.FAIL
                range.total != null && range.total != planTotalBytes ->
                    SegmentDecision.RESTART_CLEAN
                contentLength >= 0 &&
                    contentLength != range.end - range.start + 1 ->
                    SegmentDecision.FAIL
                else -> SegmentDecision.ACCEPT
            }
        }
        416 -> SegmentDecision.RESTART_CLEAN
        429 -> SegmentDecision.RETRY
        in 500..599 -> SegmentDecision.RETRY
        else -> SegmentDecision.FAIL
    }

    // ---- On-disk layout ----

    /** Sidecar plan file beside the partial. */
    fun planFile(partial: File): File =
        File(partial.parentFile, partial.name.removeSuffix(".part") +
            ".segments")

    /** Part file for segment [index] beside the partial. */
    fun partFile(partial: File, index: Int): File =
        File(partial.parentFile, partial.name.removeSuffix(".part") +
            ".seg$index")

    /** Read the persisted plan, null when absent/corrupt. */
    fun readPlan(partial: File): SegmentPlan? = try {
        val file = planFile(partial)
        // The plan is one short line; anything larger is
        // corrupt and degrades to single-stream unread.
        if (file.isFile && file.length() <= 1024L) {
            SegmentPlan.decode(file.readText())
        } else {
            null
        }
    } catch (e: Exception) {
        null
    }

    /** Persist [plan] (temp file + rename, like the poster cache). */
    fun writePlan(partial: File, plan: SegmentPlan) {
        val target = planFile(partial)
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, target.name + ".tmp")
        temp.writeText(plan.encode())
        if (!temp.renameTo(target)) {
            temp.delete()
            target.writeText(plan.encode())
        }
    }

    /** Lengths of all part files for [plan] (0 when absent). */
    fun partLengths(partial: File, plan: SegmentPlan): List<Long> =
        (0 until plan.segmentCount).map { index ->
            val file = partFile(partial, index)
            if (file.exists()) file.length() else 0L
        }

    /** Delete the plan and every part file (cancel/delete/restart,
     *  and after successful assembly). Sweeps by name prefix so
     *  parts from an older, larger plan cannot linger. */
    fun deleteSegmentFiles(partial: File) {
        val dir = partial.parentFile ?: return
        val prefix = partial.name.removeSuffix(".part") + ".seg"
        try {
            dir.listFiles()?.forEach { file ->
                if (file.name.startsWith(prefix) ||
                    file.name == planFile(partial).name ||
                    file.name == planFile(partial).name + ".tmp"
                ) {
                    file.delete()
                }
            }
        } catch (e: Exception) {
            // Best effort; a leftover part is inert (no plan = the
            // single-stream engine ignores it, and the next
            // segmented run overwrites from its own plan).
        }
    }
}
