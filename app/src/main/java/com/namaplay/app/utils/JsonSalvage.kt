package com.namaplay.app.utils

import java.io.File

/**
 * Round 110 — corruption protection for the JSON stores that did
 * not have the favourites guard (watch history / Continue
 * Watching, watched episodes, download records).
 *
 * Favourites (round 60) refuse to overwrite an unreadable
 * favorites.json, so a corrupt file is never replaced by the
 * empty transient the loader reports. The history/downloads
 * loaders had no such guard: a corrupt file decoded as "empty"
 * and the very next save persisted that empty/short list over
 * the real data — one bad write (or a truncated restore) wiped
 * the whole store.
 *
 * The protection here is stronger and does not brick the store:
 * the corrupt bytes are quarantined to a sibling `.corrupt` file
 * (kept for recovery, never silently destroyed), every record
 * that still parses is salvaged, and only then may new writes
 * proceed — building on the salvaged records, not on empty.
 */
object JsonSalvage {

    /**
     * Every complete top-level `{…}` object substring in [text],
     * in order. String literals and escapes are honoured, so a
     * brace inside a title/description never splits a record.
     * An object nested inside another complete object is not
     * returned separately (it belongs to its parent record); an
     * object inside a TRUNCATED wrapper (the downloads store's
     * `{"version":1,"items":[{…},{…` cut mid-write) is returned,
     * because its wrapper never closed. A record cut in half is
     * dropped — it cannot be trusted — while its complete
     * neighbours survive.
     */
    fun salvageJsonObjects(text: String): List<String> {
        val closed = mutableListOf<IntRange>()
        val stack = mutableListOf<Int>()
        var inString = false
        var escaped = false
        for (i in text.indices) {
            val c = text[i]
            if (inString) {
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> inString = false
                }
                continue
            }
            when (c) {
                '"' -> inString = true
                '{' -> stack.add(i)
                '}' -> if (stack.isNotEmpty()) {
                    val start = stack.removeAt(stack.lastIndex)
                    closed.add(start..i)
                }
            }
        }
        if (closed.isEmpty()) return emptyList()
        // Keep only objects not contained in another closed
        // object; sort by start so records keep file order.
        // Linear stack sweep, not a kept.any scan per object:
        // a corrupt store with tens of thousands of nested
        // objects (every source/genre/country in a large
        // favourites file) made the old check quadratic on
        // the startup path. Sorted by start ascending and
        // end descending, a range is contained exactly when
        // the last kept range ends after it.
        val sorted = closed.sortedWith(
            compareBy<IntRange> { it.first }.thenByDescending { it.last }
        )
        val kept = mutableListOf<IntRange>()
        for (range in sorted) {
            val outer = kept.lastOrNull()
            if (outer != null &&
                range.first > outer.first && range.last < outer.last
            ) {
                continue
            }
            kept.add(range)
        }
        return kept.map { text.substring(it.first, it.last + 1) }
    }

    /**
     * Copy [text] (the corrupt bytes) to `<file name>.corrupt`
     * beside [file], unless an identical quarantine already
     * exists — repeated loads of the same corrupt file must not
     * churn the disk, and a NEW corruption replaces the old
     * quarantine so the latest bytes are the ones kept. Returns
     * the quarantine file, or null when nothing was written
     * (blank text carries no data to preserve, or the write
     * failed). Never touches [file] itself.
     */
    fun quarantineCorrupt(file: File, text: String): File? {
        if (text.isBlank()) return null
        return try {
            val quarantine = File(file.parentFile, file.name + ".corrupt")
            if (quarantine.exists() &&
                quarantine.length() == text.toByteArray().size.toLong() &&
                quarantine.readText() == text
            ) {
                return quarantine
            }
            file.parentFile?.mkdirs()
            val temp = File.createTempFile(
                quarantine.name + ".", ".tmp", file.parentFile
            )
            try {
                temp.writeText(text)
                if (!temp.renameTo(quarantine)) {
                    quarantine.delete()
                    if (!temp.renameTo(quarantine)) {
                        quarantine.writeText(text)
                    }
                }
            } finally {
                if (temp.exists()) temp.delete()
            }
            quarantine
        } catch (e: Exception) {
            null
        }
    }
}
