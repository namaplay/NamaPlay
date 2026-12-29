package com.namaplay.app.utils

import android.content.Context
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred

/**
 * Persistent cache of exact probe successes — file sizes
 * ([SourceSizeProbe]), durations ([EpisodeDurationProbe])
 * and teaser video dimensions ([TeaserQualityProbe])
 * — so reopening the app does not re-probe every episode
 * row Jason already waited for once. Before this, both
 * probes cached successes for the process only and every
 * cold start started from zero.
 *
 * Identity is the full normalised URL ([normalizeProbeUrl]:
 * trimmed, scheme/host lower-cased, path and query kept
 * byte-for-byte), plus the User-Agent for size verdicts
 * reached under a non-default one — exactly the in-memory
 * cache keys, so a changed link (new path, new signed
 * query, another mirror) can never inherit a stale answer.
 * Only successes are persisted: a failure is a statement
 * about the network at that moment, and persisting it would
 * keep rows sizeless/durationless across restarts long
 * after the stall or VPN toggle passed; failures keep
 * their existing in-memory TTLs. A success expires after
 * [SUCCESS_TTL_MS] so a file replaced behind the very same
 * URL is eventually re-read instead of trusted forever.
 *
 * Bounded ([MAX_ENTRIES_PER_KIND] per kind, least recently
 * used evicted) and corrupt-entry tolerant: the file is one
 * entry per line, and a malformed, expired or nonsensical
 * line is skipped without discarding its neighbours. It
 * lives in filesDir beside the details cache (not cacheDir,
 * whose auto-clear would wipe it; not in backups — it is
 * re-derivable probe data, and AppDataWipe removes it with
 * the rest of the app data).
 *
 * Loading is asynchronous from [init] (Application start);
 * the probes' synchronous peeks simply miss until it lands,
 * and their suspend entry points [awaitLoaded] before any
 * network work, so a row composed during load still gets
 * the persisted answer without a request. When never
 * initialised (unit tests), every call is a no-op miss.
 */
object ProbeResultCache {

    private const val FILE_NAME = "probe_results_cache.tsv"

    /** Entries kept per kind (sizes, durations, dimensions). */
    internal const val MAX_ENTRIES_PER_KIND = 512

    /** A persisted success older than this is re-probed. */
    internal const val SUCCESS_TTL_MS = 30L * 24 * 60 * 60 * 1000

    @Volatile
    private var store: ProbeResultStore? = null

    /** Starts the asynchronous load; safe to call twice. */
    fun init(context: Context) {
        synchronized(this) {
            if (store != null) return
            val created = ProbeResultStore(
                File(context.applicationContext.filesDir, FILE_NAME)
            )
            store = created
            created.loadAsync()
        }
    }

    /** Test seam: a store over [file], as a fresh process sees it. */
    internal fun initWithFile(
        file: File,
        maxEntriesPerKind: Int = MAX_ENTRIES_PER_KIND
    ) {
        synchronized(this) {
            val created = ProbeResultStore(file, maxEntriesPerKind)
            store = created
            created.loadAsync()
        }
    }

    /** Test seam: forget the store entirely (process death). */
    internal fun resetForTest() {
        synchronized(this) { store = null }
    }

    /** Suspends until the initial load landed (or no store). */
    internal suspend fun awaitLoaded() {
        store?.loadDeferred?.await()
    }

    /** Persisted exact size for a size-cache [key], or null. */
    fun sizeFor(key: String): Long? =
        store?.get(ProbeResultStore.Kind.SIZE, key)

    /** Persisted duration for a normalised [urlKey], or null. */
    fun durationFor(urlKey: String): Long? =
        store?.get(ProbeResultStore.Kind.DURATION, urlKey)

    /** Records an exact-size success under its cache [key]. */
    fun recordSize(key: String, bytes: Long) {
        if (bytes > 0) store?.put(ProbeResultStore.Kind.SIZE, key, bytes)
    }

    /** Records a duration success under its normalised [urlKey]. */
    fun recordDuration(urlKey: String, durationMs: Long) {
        if (durationMs > 0) {
            store?.put(ProbeResultStore.Kind.DURATION, urlKey, durationMs)
        }
    }

    /**
     * Persisted video dimensions for a normalised [urlKey],
     * or null. Stored packed into the value Long
     * (width in the high half, height in the low); a packed
     * value that unpacks to no sane frame is a corrupt
     * entry and reads as a miss.
     */
    fun dimensionsFor(urlKey: String): VideoDimensions? {
        val packed = store?.get(
            ProbeResultStore.Kind.DIMENSIONS, urlKey
        ) ?: return null
        return saneVideoDimensions(
            (packed shr 32).toInt(), packed.toInt()
        )
    }

    /** Records a dimensions success under its normalised [urlKey]. */
    fun recordDimensions(
        urlKey: String,
        dimensions: VideoDimensions
    ) {
        val sane = saneVideoDimensions(
            dimensions.width, dimensions.height
        ) ?: return
        store?.put(
            ProbeResultStore.Kind.DIMENSIONS, urlKey,
            (sane.width.toLong() shl 32) or sane.height.toLong()
        )
    }

    /** Test seam: wait for queued file writes to land. */
    internal fun flushForTest() {
        store?.flushForTest()
    }
}

/**
 * The URL identity both probes cache by: trimmed, scheme
 * and host lower-cased (they are case-insensitive), and
 * everything else — userinfo, port, path, query, fragment —
 * kept byte-for-byte, so two links that differ anywhere
 * that can name a different file never share a verdict.
 * Anything without a `scheme://` authority is returned
 * trimmed, unchanged.
 */
internal fun normalizeProbeUrl(url: String): String {
    val trimmed = url.trim()
    val schemeEnd = trimmed.indexOf("://")
    if (schemeEnd <= 0) return trimmed
    val rest = trimmed.substring(schemeEnd + 3)
    val authorityEnd = rest.indexOfFirst {
        it == '/' || it == '?' || it == '#'
    }.let { if (it < 0) rest.length else it }
    val authority = rest.substring(0, authorityEnd)
    val at = authority.lastIndexOf('@')
    val userinfo = if (at >= 0) authority.substring(0, at + 1) else ""
    val hostPort = if (at >= 0) authority.substring(at + 1) else authority
    return trimmed.substring(0, schemeEnd).lowercase() + "://" +
        userinfo + hostPort.lowercase() + rest.substring(authorityEnd)
}

/**
 * The file-backed store behind [ProbeResultCache]:
 * access-ordered bounded maps, one tab-separated entry per
 * line (`S`/`D`/`V`, escaped key, value, stored-at epoch ms),
 * written atomically (the StorageUtils pattern) on a single
 * background thread, coalesced so a burst of probe landings
 * writes the file once. Pure over [file] and [clock] so
 * unit tests simulate restarts, corruption and eviction on
 * temp files.
 */
internal class ProbeResultStore(
    private val file: File?,
    private val maxEntriesPerKind: Int = ProbeResultCache.MAX_ENTRIES_PER_KIND,
    private val clock: () -> Long = System::currentTimeMillis
) {
    enum class Kind { SIZE, DURATION, DIMENSIONS }

    private class Entry(val value: Long, val storedAtMs: Long)

    private val lock = Any()
    private val sizes = LinkedHashMap<String, Entry>(64, 0.75f, true)
    private val durations = LinkedHashMap<String, Entry>(64, 0.75f, true)
    private val dimensions =
        LinkedHashMap<String, Entry>(64, 0.75f, true)
    private var writeQueued = false

    /** Completed when the initial load finished, however it went. */
    val loadDeferred = CompletableDeferred<Unit>()

    private val writer = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "probe-cache-writer").apply { isDaemon = true }
    }

    fun loadAsync() {
        writer.execute { loadNow() }
    }

    /**
     * Reads the file into memory. Every line stands alone:
     * a corrupt, expired or nonsensical entry is skipped and
     * its neighbours survive; an unreadable file is simply
     * an empty cache. Entries already recorded in memory
     * (a probe that landed during load) win over the file.
     */
    internal fun loadNow() {
        try {
            val lines = file?.takeIf { it.isFile }?.readLines().orEmpty()
            val now = clock()
            synchronized(lock) {
                for (line in lines) {
                    val parsed = parseLine(line, now) ?: continue
                    val (kind, key, entry) = parsed
                    val map = mapFor(kind)
                    if (key !in map) map[key] = entry
                }
                evictLocked(sizes)
                evictLocked(durations)
                evictLocked(dimensions)
            }
        } catch (e: Exception) {
            // An unreadable cache file must never break startup
            // or probing: it is re-derivable data.
        } finally {
            loadDeferred.complete(Unit)
        }
    }

    /** A live persisted value for [key], or null. */
    fun get(kind: Kind, key: String): Long? {
        synchronized(lock) {
            val map = mapFor(kind)
            val entry = map[key] ?: return null
            if (isExpired(entry, clock())) {
                map.remove(key)
                scheduleWriteLocked()
                return null
            }
            return entry.value
        }
    }

    /** Records a success; failures are never persisted. */
    fun put(kind: Kind, key: String, value: Long) {
        if (value <= 0 || key.isEmpty()) return
        synchronized(lock) {
            val map = mapFor(kind)
            val existing = map[key]
            if (existing != null && existing.value == value &&
                !isExpired(existing, clock())
            ) {
                // Same verdict re-noted (the duration probe
                // records the size from every window it
                // reads): the access above already refreshed
                // its LRU place; no file write is owed.
                return
            }
            map[key] = Entry(value, clock())
            evictLocked(map)
            scheduleWriteLocked()
        }
    }

    /** Test seam: wait until queued loads/writes have run. */
    internal fun flushForTest() {
        val latch = CountDownLatch(1)
        writer.execute { latch.countDown() }
        latch.await(10, TimeUnit.SECONDS)
    }

    private fun mapFor(kind: Kind): LinkedHashMap<String, Entry> =
        when (kind) {
            Kind.SIZE -> sizes
            Kind.DURATION -> durations
            Kind.DIMENSIONS -> dimensions
        }

    private fun isExpired(entry: Entry, nowMs: Long): Boolean =
        nowMs - entry.storedAtMs > ProbeResultCache.SUCCESS_TTL_MS

    /** Drops least-recently-used entries beyond the bound. */
    private fun evictLocked(map: LinkedHashMap<String, Entry>) {
        while (map.size > maxEntriesPerKind) {
            val eldest = map.keys.firstOrNull() ?: break
            map.remove(eldest)
        }
    }

    /**
     * Queues one coalesced atomic write. The snapshot is
     * taken when the write runs, so landings that arrive
     * while it is queued ride along instead of each writing
     * the file again.
     */
    private fun scheduleWriteLocked() {
        val target = file ?: return
        if (writeQueued) return
        writeQueued = true
        writer.execute {
            val snapshot = synchronized(lock) {
                writeQueued = false
                encodeLocked()
            }
            try {
                StorageUtils.atomicWrite(target, snapshot)
            } catch (e: Exception) {
                // A failed cache write only costs a re-probe
                // next start; it must never surface.
            }
        }
    }

    private fun encodeLocked(): String = buildString {
        append("# namaplay probe results v1\n")
        appendEntries('S', sizes)
        appendEntries('D', durations)
        appendEntries('V', dimensions)
    }

    private fun StringBuilder.appendEntries(
        marker: Char,
        map: LinkedHashMap<String, Entry>
    ) {
        for ((key, entry) in map) {
            append(marker).append('\t')
                .append(escapeKey(key)).append('\t')
                .append(entry.value).append('\t')
                .append(entry.storedAtMs).append('\n')
        }
    }

    /**
     * One line to an entry, or null when the line is a
     * header, corrupt, expired, or carries a value no probe
     * could have produced (non-positive, or stamped more
     * than a day in the future).
     */
    private fun parseLine(
        line: String,
        nowMs: Long
    ): Triple<Kind, String, Entry>? {
        if (line.isBlank() || line.startsWith("#")) return null
        val parts = line.split('\t')
        if (parts.size != 4) return null
        val kind = when (parts[0]) {
            "S" -> Kind.SIZE
            "D" -> Kind.DURATION
            "V" -> Kind.DIMENSIONS
            else -> return null
        }
        val key = unescapeKey(parts[1])?.takeIf { it.isNotEmpty() }
            ?: return null
        val value = parts[2].toLongOrNull()?.takeIf { it > 0 }
            ?: return null
        val storedAt = parts[3].toLongOrNull() ?: return null
        if (storedAt > nowMs + 24L * 60 * 60 * 1000) return null
        val entry = Entry(value, storedAt)
        if (isExpired(entry, nowMs)) return null
        return Triple(kind, key, entry)
    }

    // Keys are URLs (plus a User-Agent for some sizes): they
    // can carry the separator characters only as data, so
    // backslash-escaping keeps one entry on one line.
    private fun escapeKey(key: String): String = buildString(key.length) {
        for (c in key) {
            when (c) {
                '\\' -> append("\\\\")
                '\t' -> append("\\t")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                else -> append(c)
            }
        }
    }

    private fun unescapeKey(text: String): String? {
        if ('\\' !in text) return text
        val out = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c != '\\') {
                out.append(c)
                i++
                continue
            }
            if (i + 1 >= text.length) return null
            when (text[i + 1]) {
                '\\' -> out.append('\\')
                't' -> out.append('\t')
                'n' -> out.append('\n')
                'r' -> out.append('\r')
                else -> return null
            }
            i += 2
        }
        return out.toString()
    }
}
