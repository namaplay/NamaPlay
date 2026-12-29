package com.namaplay.app.downloads

import android.content.Context
import android.util.Log
import com.namaplay.app.utils.JsonSalvage
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Round 100 — persistent download records.
 *
 * Same shape as the rest of the app: one SharedPreferences file
 * holding one JSON document (cf. FollowedSeriesStore / AutoBackup).
 * The partial files themselves live in filesDir/download-partials
 * (see [DownloadManager]); this store only keeps the records, so a
 * download survives process death and app restart with its progress,
 * validators and completion record intact.
 */
object DownloadStore {

    private const val TAG = "DownloadStore"
    private const val PREFS_NAME = "in_app_downloads"
    private const val KEY_DOWNLOADS_JSON = "downloads_json_v1"

    /** Round 110: where the corrupt bytes are quarantined (prefs
     *  copy + filesDir copy) before any save may replace them. */
    private const val KEY_DOWNLOADS_JSON_CORRUPT =
        "downloads_json_v1_corrupt"
    private const val CORRUPT_FILE_NAME = "download-records.json"

    fun load(context: Context): List<DownloadRecord> = try {
        val prefs = context.getSharedPreferences(
            PREFS_NAME, Context.MODE_PRIVATE
        )
        val json = prefs.all[KEY_DOWNLOADS_JSON] as? String
        if (json.isNullOrBlank()) {
            emptyList()
        } else {
            val (records, corrupted) = deserializeWithSalvage(json)
            if (corrupted) {
                // Round 110: never let the next save silently
                // replace corrupt bytes with the salvaged/empty
                // transient (the favourites round-60 rule,
                // applied here). Quarantine the original first —
                // a prefs copy that survives even if filesDir is
                // unavailable, plus a file copy beside the other
                // stores — then hand back every record that
                // still parsed.
                Log.e(
                    TAG,
                    "Download records JSON corrupt; quarantined, " +
                        "${records.size} record(s) salvaged"
                )
                runCatching {
                    if (prefs.all[KEY_DOWNLOADS_JSON_CORRUPT] != json) {
                        prefs.edit()
                            .putString(KEY_DOWNLOADS_JSON_CORRUPT, json)
                            .commit()
                    }
                }
                runCatching {
                    JsonSalvage.quarantineCorrupt(
                        File(context.filesDir, CORRUPT_FILE_NAME), json
                    )
                }
            }
            records
        }
    } catch (e: Exception) {
        Log.e(TAG, "Could not load download records", e)
        emptyList()
    }

    /**
     * Persists [items]. [commit] for state changes that must survive
     * an immediate process death (enqueue/pause/complete/…); plain
     * progress ticks pass false and ride apply().
     */
    fun save(context: Context, items: List<DownloadRecord>, commit: Boolean) {
        try {
            val editor = context
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_DOWNLOADS_JSON, serialize(items))
            if (commit) editor.commit() else editor.apply()
        } catch (e: Exception) {
            Log.e(TAG, "Could not save download records", e)
        }
    }

    // ---- Pure (de)serialisation, unit-tested ----

    fun serialize(items: List<DownloadRecord>): String {
        val array = JSONArray()
        for (item in items) {
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("url", item.url)
                    .put("posterUrl", item.posterUrl ?: JSONObject.NULL)
                    .put("quality", item.quality ?: JSONObject.NULL)
                    .put("sourceType", item.sourceType ?: JSONObject.NULL)
                    .put("mediaType", item.mediaType ?: JSONObject.NULL)
                    .put("fileName", item.fileName)
                    .put("mimeType", item.mimeType)
                    .put("status", item.status.name)
                    .put("downloadedBytes", item.downloadedBytes)
                    .put("totalBytes", item.totalBytes)
                    .put("createdAt", item.createdAt)
                    .put("updatedAt", item.updatedAt)
                    .put("completedAt", item.completedAt)
                    .put("errorMessage", item.errorMessage ?: JSONObject.NULL)
                    .put("outputUri", item.outputUri ?: JSONObject.NULL)
                    .put("outputPath", item.outputPath ?: JSONObject.NULL)
                    .put("outputSizeBytes", item.outputSizeBytes)
                    .put("etag", item.etag ?: JSONObject.NULL)
                    .put("lastModified", item.lastModified ?: JSONObject.NULL)
                    .put("contentId", item.contentId)
                    .put("seasonId", item.seasonId)
                    .put("episodeId", item.episodeId)
                    .put("catalogueTitle", item.catalogueTitle ?: JSONObject.NULL)
                    .put(
                        "catalogueFaTitle",
                        item.catalogueFaTitle ?: JSONObject.NULL
                    )
                    .put("seasonTitle", item.seasonTitle ?: JSONObject.NULL)
                    .put("episodeTitle", item.episodeTitle ?: JSONObject.NULL)
                    .put("waitingForNetwork", item.waitingForNetwork)
                    .put("wifiGateOverride", item.wifiGateOverride)
                    .put(
                        "posterLocalPath",
                        item.posterLocalPath ?: JSONObject.NULL
                    )
                    // Round 103: download-local watched state.
                    .put("watchedPositionMs", item.watchedPositionMs)
                    .put("watchedDurationMs", item.watchedDurationMs)
                    .put("watchedFinished", item.watchedFinished)
                    // Round 110: bounded auto-retry state.
                    .put("retryAttempts", item.retryAttempts)
                    .put("nextRetryAtMs", item.nextRetryAtMs)
            )
        }
        return JSONObject().put("version", 1).put("items", array).toString()
    }

    /**
     * Corrupt/foreign JSON never crashes; individually broken
     * rows are skipped, the rest survive. Round 110: when the
     * document itself no longer parses (truncated write/restore),
     * every complete record object inside it is salvaged instead
     * of the whole store reading as empty — the next save then
     * builds on the salvaged records, not on nothing.
     */
    fun deserialize(json: String): List<DownloadRecord> =
        deserializeWithSalvage(json).first

    /**
     * [deserialize] plus whether the stored bytes were corrupt
     * (unparseable document, or rows that had to be dropped), so
     * [load] can quarantine the original before it is replaced.
     */
    internal fun deserializeWithSalvage(
        json: String
    ): Pair<List<DownloadRecord>, Boolean> {
        try {
            val root = JSONObject(json)
            val array = root.optJSONArray("items")
                ?: return emptyList<DownloadRecord>() to
                    (json.isNotBlank() && json.trim() != "{}")
            val parsed = buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    parseItem(obj)?.let { add(it) }
                }
            }
            // Duplicate ids (old double-write, hand-edited
            // store) crash the Downloads lazy list, whose
            // group keys derive from record identity, and
            // make every id-addressed action ambiguous.
            // First occurrence wins, as in the salvage path.
            val records = parsed.distinctBy { it.id }
            return records to (records.size != array.length())
        } catch (e: Exception) {
            runCatching { Log.e(TAG, "Corrupt download records JSON", e) }
            val salvaged = JsonSalvage.salvageJsonObjects(json)
                .mapNotNull { text ->
                    runCatching { parseItem(JSONObject(text)) }
                        .getOrNull()
                }
                // The wrapper object itself (when it closed but
                // held no items array) parses as no record and
                // is dropped by parseItem; duplicate ids from a
                // doubly-written document keep the first.
                .distinctBy { it.id }
            return salvaged to true
        }
    }

    private fun parseItem(obj: JSONObject): DownloadRecord? {
        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
        val url = obj.optString("url").takeIf { it.isNotBlank() } ?: return null
        val fileName = obj.optString("fileName").takeIf { it.isNotBlank() }
            ?: return null
        val status = runCatching {
            DownloadStatus.valueOf(obj.optString("status"))
        }.getOrDefault(DownloadStatus.PAUSED)
        return DownloadRecord(
            id = id,
            title = obj.optString("title").ifBlank { fileName },
            url = url,
            posterUrl = obj.optNullableString("posterUrl"),
            // Round 105: heal records stored with the literal
            // "null" / "Unknown" quality word (any case/spacing).
            quality = downloadQualityLabel(
                obj.optNullableString("quality")
            ),
            sourceType = obj.optNullableString("sourceType"),
            // Records saved before the Movies/Series tabs have no
            // mediaType: unknown, All tab only (never guessed).
            mediaType = normalizeMediaType(obj.optNullableString("mediaType")),
            fileName = fileName,
            mimeType = obj.optString("mimeType")
                .ifBlank { DownloadLogic.mimeTypeFor(fileName) },
            status = status,
            downloadedBytes = obj.optLong("downloadedBytes", 0L).coerceAtLeast(0L),
            totalBytes = obj.optLong("totalBytes", -1L).coerceAtLeast(-1L),
            createdAt = obj.optLong("createdAt", 0L),
            updatedAt = obj.optLong("updatedAt", 0L),
            completedAt = obj.optLong("completedAt", 0L),
            errorMessage = obj.optNullableString("errorMessage"),
            outputUri = obj.optNullableString("outputUri"),
            outputPath = obj.optNullableString("outputPath"),
            outputSizeBytes = obj.optLong("outputSizeBytes", 0L).coerceAtLeast(0L),
            etag = obj.optNullableString("etag"),
            lastModified = obj.optNullableString("lastModified"),
            // Records saved before catalogue identity / network
            // waiting existed decode as unknown / not waiting.
            contentId = obj.optInt("contentId", 0),
            seasonId = obj.optInt("seasonId", 0),
            episodeId = obj.optInt("episodeId", 0),
            catalogueTitle = obj.optNullableString("catalogueTitle"),
            catalogueFaTitle = obj.optNullableString("catalogueFaTitle"),
            seasonTitle = obj.optNullableString("seasonTitle"),
            episodeTitle = obj.optNullableString("episodeTitle"),
            waitingForNetwork = obj.optBoolean("waitingForNetwork", false),
            wifiGateOverride = obj.optBoolean("wifiGateOverride", false),
            posterLocalPath = obj.optNullableString("posterLocalPath"),
            // Records saved before round 103 have no watched
            // state: never played as a download (their old
            // Continue Watching entry, if any, is left alone —
            // it cannot be told apart from a streamed one).
            watchedPositionMs = obj.optLong("watchedPositionMs", 0L)
                .coerceAtLeast(0L),
            watchedDurationMs = obj.optLong("watchedDurationMs", 0L)
                .coerceAtLeast(0L),
            watchedFinished = obj.optBoolean("watchedFinished", false),
            // Records saved before round 110 have no retry state.
            // Bounded: an absurd stored count must not
            // overflow the retry arithmetic on failure.
            retryAttempts = obj.optInt("retryAttempts", 0)
                .coerceIn(0, 1000),
            nextRetryAtMs = obj.optLong("nextRetryAtMs", 0L)
                .coerceAtLeast(0L)
        )
    }

    /** optString returns the literal "null" for JSON null (round 36). */
    private fun JSONObject.optNullableString(key: String): String? {
        if (isNull(key)) return null
        return optString(key).takeIf { it.isNotBlank() && it != "null" }
    }
}
