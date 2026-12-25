package com.namaplay.app.data.model

import com.namaplay.app.utils.cachedRegex

import java.util.Locale

/** Display order for every real movie link, independent of Compose. */
data class MovieSourceGroup(val quality: String?, val sources: List<Source>)

object MovieSourceGroups {
    private val resolution = cachedRegex("""(?<![a-zA-Z\d])(\d{3,4})\s*p?(?!\d)""", RegexOption.IGNORE_CASE)

    /** Canonical group key: the sanitised quality (leading sizes,
     * "دانلود"/"حجم:" fragments stripped), the "( سرور دوم )" server
     * suffix ignored, and sub/dub kind kept — so "1080 FULLHD
     * زیرنویس", "1080 FULLHD زیرنویس ( سرور دوم )", "1080 زیرنویس"
     * and "1080 زیرنویس ( سرور دوم )" (Avatar: Fire and Ash) are
     * one group, not four. The display quality is the first source's
     * sanitised string. */
    fun groupKey(quality: String): String {
        val clean = com.namaplay.app.utils.sanitizeSourceQuality(quality)
            .replace(cachedRegex("""\(\s*سرور[^)]*\)"""), "")
            .replace(cachedRegex("""\(\s*server[^)]*\)""", RegexOption.IGNORE_CASE), "")
            .trim()
        val number = cachedRegex("""(\d{3,4})""").find(clean)?.groupValues?.get(1) ?: ""
        val variant = when {
            "x265" in clean.lowercase(Locale.ROOT) -> "x265"
            "x264" in clean.lowercase(Locale.ROOT) -> "x264"
            else -> ""
        }
        val kind = when {
            // Round 122: a teaser is its own kind — «تیزر 720»
            // must never merge into the real plain-720 group
            // (same number, no sub/dub word), which hid the
            // teaser inside the film's links and vice versa.
            isTrailerQuality(clean) -> "teaser"
            "دوبله" in clean -> "dub"
            "زیرنویس" in clean -> "sub"
            else -> ""
        }
        // Release tags (FULLHD / BluRay / WEB-DL) are NOT a distinct
        // quality: "1080 FULLHD زیرنویس" and "1080 زیرنویس" are the
        // same 1080 subtitled track, so they share a group. Only
        // the codec (x265 vs plain) splits a group — it is a
        // different encode with a different size.
        return listOf(number, variant, kind).filter { it.isNotEmpty() }.joinToString("|")
    }

    fun forMovie(sources: List<Source>): List<MovieSourceGroup> {
        val named = linkedMapOf<String, MutableList<Source>>()
        val direct = mutableListOf<Source>()
        val directUrls = mutableSetOf<String>()
        for (source in MediaSourceSelection.available(sources)) {
            val quality = source.quality.trim()
            if (MediaSourceSelection.hasNamedQuality(quality)) {
                named.getOrPut(groupKey(quality).ifEmpty { quality.lowercase(Locale.ROOT) }) { mutableListOf() }.add(source)
            } else if (directUrls.add(source.url.trim())) {
                direct.add(source)
            }
        }
        val groups = named.values.map { group ->
            // Round 21 (M): the same file offered twice under one
            // group (same URL — the provider lists it once as
            // "720 دوبله نیم بها" and once as "720 دوبله عادی")
            // is ONE link, not two rows. Dedupe by URL inside the
            // group, keeping the most descriptive label ("720 دوبله
            // عادی" wins over the stripped "720 دوبله"); the kept
            // source keeps its first-occurrence position.
            val bestByUrl = linkedMapOf<String, Pair<Int, Source>>()
            group.forEachIndexed { index, source ->
                val url = source.url.trim()
                val prev = bestByUrl[url]
                val labelLen = com.namaplay.app.utils
                    .sanitizeSourceQuality(source.quality).length
                if (prev == null) {
                    bestByUrl[url] = index to source
                } else if (labelLen > com.namaplay.app.utils
                        .sanitizeSourceQuality(prev.second.quality).length
                ) {
                    bestByUrl[url] = prev.first to source
                }
            }
            val deduped = bestByUrl.values.sortedBy { it.first }.map { it.second }
            MovieSourceGroup(
                com.namaplay.app.utils.sanitizeSourceQuality(deduped.first().quality.trim()),
                deduped.toList()
            )
        }.sortedWith(compareByDescending<MovieSourceGroup> { qualityRank(it.quality.orEmpty()) }
            .thenBy { it.quality?.lowercase(Locale.ROOT) })
        return groups + if (direct.isEmpty()) emptyList()
            else listOf(MovieSourceGroup(null, direct))
    }

    fun allSources(groups: List<MovieSourceGroup>): List<Source> = groups.flatMap { it.sources }

    private fun qualityRank(quality: String): Int {
        val label = quality.lowercase(Locale.ROOT)
        return when {
            "8k" in label -> 4320
            "4k" in label || "uhd" in label -> 2160
            else -> resolution.findAll(label).mapNotNull { it.groupValues[1].toIntOrNull() }
                .maxOrNull() ?: when {
                "fhd" in label || "full hd" in label -> 1080
                "hd" in label -> 720
                "sd" in label -> 480
                else -> 0 // Other named qualities still precede the unlabeled group.
            }
        }
    }
}
