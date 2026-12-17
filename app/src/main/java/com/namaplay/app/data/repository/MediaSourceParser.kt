package com.namaplay.app.data.repository

import com.namaplay.app.utils.cachedRegex

import com.namaplay.app.data.model.Source
import org.json.JSONObject

/** Shared source parser for movie, search, country and season APIs. */
object MediaSourceParser {
    fun parse(obj: JSONObject): Source = Source(
        id = obj.optInt("id", 0),
        quality = obj.optString("quality", "Unknown"),
        type = obj.optString("type", "Unknown"),
        url = obj.optString("url", ""),
        size = parseSize(obj)
    )

    /**
     * Optional file size in bytes (round 12).
     *
     * The API currently sends no size field for sources (verified: 885
     * sources sampled, 0 with one), so this returns null in practice.
     * Accepts a JSON number (bytes), a digit string, or a human string
     * ("1.2 GB", "850 MB", "700 KB") under `size` / `fileSize`, so a
     * future API field lights the value up without code changes.
     */
    private fun parseSize(obj: JSONObject): Long? {
        for (key in listOf("size", "fileSize", "filesize")) {
            if (!obj.has(key) || obj.isNull(key)) continue
            val raw = obj.opt(key) ?: continue
            if (raw is Number) {
                raw.toLong().takeIf { it > 0 }?.let { return it }
                continue
            }
            val text = raw.toString().trim()
            if (text.isEmpty()) continue
            text.map { c ->
                val digit = Character.digit(c, 10)
                if (digit in 0..9 && c !in '0'..'9') '0' + digit else c
            }.joinToString("").toLongOrNull()?.takeIf { it > 0 }?.let { return it }
            parseHumanSize(text)?.let { return it }
        }
        return null
    }

    private fun parseHumanSize(text: String): Long? {
        // Round 85 debug: Persian/Arabic digits, and a comma is a
        // thousands separator in "1,200 MB" (was read as 1.2 MB)
        // but a decimal mark in "1,2 GB".
        val latin = text.map { c ->
            val digit = Character.digit(c, 10)
            if (digit in 0..9 && c !in '0'..'9') '0' + digit else c
        }.joinToString("")
        val match = cachedRegex("""^([\d.,]+)\s*([KMGT]B?)$""", RegexOption.IGNORE_CASE)
            .matchEntire(latin) ?: return null
        val rawNumber = match.groupValues[1]
        val normalised = when {
            Regex("""^\d{1,3}(,\d{3})+(\.\d+)?$""").matches(rawNumber) ->
                rawNumber.replace(",", "")
            else -> rawNumber.replace(",", ".")
        }
        val value = normalised.toDoubleOrNull() ?: return null
        val multiplier = when (match.groupValues[2].uppercase().first()) {
            'K' -> 1024L
            'M' -> 1024L * 1024L
            'G' -> 1024L * 1024L * 1024L
            'T' -> 1024L * 1024L * 1024L * 1024L
            else -> return null
        }
        return (value * multiplier).toLong().takeIf { it > 0 }
    }
}
