package com.namaplay.app.data.model

import java.util.Locale

/** A quality choice changes which *actual* source link is used for each row/action. */
object MediaSourceSelection {
    /**
     * API quality is optional; a literal "null" may come from older
     * JSON parsers. Round 113, item 2: also embedded («720 null»,
     * "(سرور سریع) null") — judged on the sanitised label, so a
     * label that is only null tokens / "Unknown" is unnamed.
     */
    fun hasNamedQuality(quality: String?): Boolean {
        if (quality.isNullOrBlank()) return false
        val clean = com.namaplay.app.utils.sanitizeSourceQuality(quality)
        return clean.isNotBlank() &&
            !clean.equals("Unknown", ignoreCase = true)
    }

    fun available(sources: List<Source>): List<Source> =
        sources.filter { it.url.isNotBlank() }
            .distinctBy { it.quality.trim().lowercase(Locale.ROOT) to it.url.trim() }

    fun forQuality(sources: List<Source>, quality: String?): List<Source> =
        if (quality == null) emptyList() else available(sources).filter {
            it.quality.trim().equals(quality.trim(), ignoreCase = true)
        }
}
