package com.namaplay.app.utils

import android.content.Context
import com.namaplay.app.data.model.SubtitleEncoding
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest

/**
 * Round 112 — uploaded subtitle files: decoding (incl. Persian
 * Windows-1256 .srt), re-timing for the delay setting, and
 * persistence per title.
 *
 * Why this exists: media3's SubRip/WebVTT parsers decode as UTF-8.
 * A Windows-1256 Persian subtitle handed to the player as-is renders
 * as mojibake, and a subtitle picked once was forgotten when the
 * player closed. Now the picked file's original bytes are copied
 * into app-private storage keyed by the title being played, and
 * every load decodes them with the chosen [SubtitleEncoding],
 * shifts cue timestamps by the delay, and writes a UTF-8 copy for
 * media3. Changing encoding/delay re-prepares from the original
 * bytes, so nothing is ever double-shifted or double-decoded.
 */
object SubtitleFileSupport {

    /** Identity a persisted subtitle belongs to (one per title). */
    fun storageKey(
        seriesId: Int?, seasonId: Int?, episodeId: Int?,
        movieKey: String?, videoUrl: String
    ): String {
        val identity = when {
            seriesId != null && seasonId != null && episodeId != null ->
                "series:$seriesId:$seasonId:$episodeId"
            !movieKey.isNullOrBlank() -> "title:$movieKey"
            else -> "url:$videoUrl"
        }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(identity.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    /**
     * Decodes subtitle [bytes] with [encoding]. AUTO: a BOM wins,
     * then strict UTF-8, then Windows-1256 (the common Persian
     * legacy encoding — its byte range also covers the Arabic
     * letters Persian subtitles use). An explicit encoding is used
     * as-is, except a matching BOM is still stripped.
     */
    fun decode(bytes: ByteArray, encoding: SubtitleEncoding): String {
        if (bytes.isEmpty()) return ""
        // BOMs first, whatever was chosen: UTF-8 / UTF-16LE / BE.
        when {
            bytes.size >= 3 && bytes[0] == 0xEF.toByte() &&
                bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() ->
                return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
                return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
                return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        val explicit = encoding.charsetName
        if (explicit != null) {
            return String(bytes, charsetOrUtf8(explicit))
        }
        decodeStrictUtf8(bytes)?.let { return it }
        return String(bytes, charsetOrUtf8("windows-1256"))
    }

    private fun charsetOrUtf8(name: String): Charset =
        try { Charset.forName(name) } catch (_: Exception) { Charsets.UTF_8 }

    /** Strict UTF-8 decode, or null when the bytes are not UTF-8. */
    fun decodeStrictUtf8(bytes: ByteArray): String? = try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
    } catch (_: Exception) {
        null
    }

    // SRT `HH:MM:SS,mmm`, WebVTT `HH:MM:SS.mmm` and the short
    // WebVTT form `MM:SS.mmm` (hours optional — round 119: the
    // short form was never matched, so the delay silently did
    // nothing for those files).
    private val CUE_TIME = Regex(
        """(?:(\d{1,2}):)?(\d{2}):(\d{2})[,.](\d{1,3})"""
    )

    /**
     * Shifts every cue timestamp in SRT/WebVTT [text] by [delayMs]
     * (positive = subtitles later). Timestamps never go below zero;
     * a cue shifted entirely before zero collapses to 0..0 and the
     * parser simply never shows it. Only timing lines (the ones
     * carrying `-->`) are rewritten, so a time-shaped string in
     * dialogue text is never touched. Short `MM:SS.mmm` WebVTT
     * stamps come back in the full `HH:MM:SS.mmm` shape, which
     * media3 parses the same.
     */
    fun shiftTimestamps(text: String, delayMs: Int): String {
        if (delayMs == 0) return text
        return text.split("\n").joinToString("\n") { line ->
            if ("-->" !in line) {
                line
            } else {
                CUE_TIME.replace(line) { match ->
                    val (h, m, s, ms) = match.destructured
                    val hours = h.toLongOrNull() ?: 0L
                    val total = ((hours * 60 + m.toLong()) * 60 +
                        s.toLong()) * 1000 +
                        ms.padEnd(3, '0').toLong() + delayMs
                    val clamped = total.coerceAtLeast(0L)
                    val separator =
                        if (match.value.contains(',')) ',' else '.'
                    "%02d:%02d:%02d%c%03d".format(
                        clamped / 3_600_000,
                        (clamped / 60_000) % 60,
                        (clamped / 1_000) % 60,
                        separator,
                        clamped % 1_000
                    )
                }
            }
        }
    }

    /** Full prepare pipeline: bytes -> decoded, re-timed UTF-8 text. */
    fun prepareText(bytes: ByteArray, encoding: SubtitleEncoding, delayMs: Int): String =
        shiftTimestamps(decode(bytes, encoding), delayMs)
}

/**
 * App-private store for the uploaded subtitle of each title
 * (round 112). Layout under filesDir/uploaded-subtitles/:
 * `<key>.orig` (the picked file's bytes, untouched),
 * `<key>.meta` (display name + extension, one per line) and
 * `<key>.ready.srt|.vtt` (the decoded/re-timed UTF-8 copy media3
 * actually reads, regenerated whenever encoding/delay changes).
 * Erase-all-data clears it with the rest of the app data.
 */
object UploadedSubtitleStore {

    data class Stored(val displayName: String, val extension: String)

    private fun dir(context: Context): File =
        File(context.filesDir, "uploaded-subtitles").apply { mkdirs() }

    private fun originalFile(context: Context, key: String) =
        File(dir(context), "$key.orig")

    private fun metaFile(context: Context, key: String) =
        File(dir(context), "$key.meta")

    private fun readyFile(context: Context, key: String, extension: String) =
        File(dir(context), "$key.ready.$extension")

    /** Copies a freshly picked subtitle into the store. */
    fun save(context: Context, key: String, displayName: String,
             extension: String, bytes: ByteArray) {
        originalFile(context, key).writeBytes(bytes)
        metaFile(context, key).writeText(
            displayName.replace('\n', ' ') + "\n" + extension.lowercase(),
            Charsets.UTF_8
        )
    }

    fun load(context: Context, key: String): Stored? {
        val meta = metaFile(context, key)
        if (!meta.exists() || !originalFile(context, key).exists()) return null
        val lines = try { meta.readText(Charsets.UTF_8).lines() } catch (_: Exception) {
            return null
        }
        val name = lines.getOrNull(0)?.takeIf { it.isNotBlank() } ?: return null
        val extension = lines.getOrNull(1)?.trim()?.lowercase()
            ?.takeIf { it == "srt" || it == "vtt" } ?: return null
        return Stored(name, extension)
    }

    /**
     * (Re)builds the UTF-8, re-timed copy for the stored subtitle
     * and returns it, or null when nothing is stored / unreadable.
     */
    fun prepare(
        context: Context, key: String,
        encoding: SubtitleEncoding, delayMs: Int
    ): Pair<Stored, File>? {
        val stored = load(context, key) ?: return null
        val bytes = try { originalFile(context, key).readBytes() } catch (_: Exception) {
            return null
        }
        if (bytes.isEmpty()) return null
        val ready = readyFile(context, key, stored.extension)
        return try {
            ready.writeText(
                SubtitleFileSupport.prepareText(bytes, encoding, delayMs),
                Charsets.UTF_8
            )
            stored to ready
        } catch (_: Exception) {
            null
        }
    }

    /** Forgets the stored subtitle for [key] (all three files). */
    fun remove(context: Context, key: String) {
        val stored = load(context, key)
        originalFile(context, key).delete()
        metaFile(context, key).delete()
        if (stored != null) readyFile(context, key, stored.extension).delete()
        else {
            readyFile(context, key, "srt").delete()
            readyFile(context, key, "vtt").delete()
        }
    }
}
