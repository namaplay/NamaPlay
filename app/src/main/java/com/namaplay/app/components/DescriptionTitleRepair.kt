package com.namaplay.app.components

import com.namaplay.app.utils.cachedRegex

/**
 * Repair the trilogy shape (Before Sunrise/Sunset/Midnight):
 * the provider writes the Persian title inside a «فیلم:» list
 * of the parts («؛ پیش از غروب ۲۰۰۴ Before Midnight؛ پیش از
 * نیمه‌شب ۲۰۱۳؛ Before Sunrise 1995») and sometimes glues the
 * synopsis into «نام پارسی:». The entry whose year is this
 * film's own year becomes نام پارسی (year stripped); the
 * remaining entries stay as سایر عناوین. A synopsis-length
 * نام پارسی is not a title: it is dropped when the plot
 * already carries it, else relabelled خلاصه داستان. Note
 * punctuation is harmonised with the rest of the app
 * (no trailing «؛», ZWNJ plurals, tidy parentheses).
 */
internal fun repairFilmTitleFields(
    fields: MutableList<DescriptionField>,
    plot: String
): String {
    fun ascii(text: String): String = text.map { ch ->
        when (ch) {
            in '۰'..'۹' -> '0' + (ch - '۰')
            in '٠'..'٩' -> '0' + (ch - '٠')
            else -> ch
        }
    }.joinToString("")
    fun yearOf(text: String): String? =
        cachedRegex("""(19|20)[0-9]{2}""").find(ascii(text))?.value
    val ownYear = fields.firstOrNull {
        it.label.trim().startsWith("نام اصلی")
    }?.let { yearOf(it.value) } ?: fields.firstOrNull {
        it.label.trim().startsWith("تاریخ") ||
            it.label.trim().startsWith("سال")
    }?.let { yearOf(it.value) }
    fun isTitleLike(value: String): Boolean =
        value.length <= 60 &&
            !cachedRegex("""می‌?(کند|شود|شوند|باشد)|است\.|می‌باشد""")
                .containsMatchIn(value)
    // Duplicated original name («The Mentalist، The
    // Mentalist») and a value repeating its own label
    // («شبکه: شبکه CBS») show once.
    for (i in fields.indices) {
        val field = fields[i]
        var value = field.value.trim()
        val label = field.label.trim()
        if (label.startsWith("نام") || label.startsWith("عنوان")) {
            val parts = value.split('،', ',', '؛', ';')
                .map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.size >= 2 &&
                parts.distinctBy { it.lowercase() }.size == 1
            ) {
                value = parts.first()
            }
        }
        // Only network labels: «رتبه 85 از 250…» and
        // «زبان اصلی» are legitimate value shapes.
        // «شبکه سه» is a real network name; only a Latin
        // remainder («شبکه CBS») is the repeated label.
        if (label in setOf("شبکه", "کانال") &&
            value.startsWith("$label ") &&
            value.removePrefix("$label ").let { rest ->
                rest.isNotBlank() &&
                    rest.none { it.code in 0x0600..0x06FF }
            }
        ) {
            value = value.removePrefix("$label ").trim()
        }
        if (value != field.value) {
            fields[i] = field.copy(value = value)
        }
    }
    // A bare Latin title line heading the plot («Sherlock
    // Gnomes» above the Persian synopsis) is the original
    // name when no نام اصلی card exists; it leaves the
    // plot text.
    var cleanPlot = plot
    val hasOriginal = fields.any {
        it.label.trim().startsWith("نام اصلی") ||
            it.label.trim().startsWith("عنوان اصلی")
    }
    if (!hasOriginal) {
        val firstLine = plot.lineSequence().firstOrNull()?.trim()
        if (!firstLine.isNullOrEmpty() && firstLine.length <= 60 &&
            firstLine.none { it.code in 0x0600..0x06FF } &&
            firstLine.any { it.isLetter() } &&
            !firstLine.endsWith('.') &&
            fields.any { it.label.trim() == "نام پارسی" }
        ) {
            fields += DescriptionField("نام اصلی", firstLine)
            cleanPlot = plot.substringAfter(firstLine, plot)
                .trimStart('\n', ' ')
        }
    }
    // A bare Latin title parked in a فیلم card («فیلم:
    // Sherlock Gnomes») is the original name when no
    // نام اصلی card exists.
    if (cleanPlot.isNotBlank() && fields.none {
            it.label.trim().startsWith("نام اصلی") ||
                it.label.trim().startsWith("عنوان اصلی")
        }
    ) {
        val filmTitleIdx = fields.indexOfFirst { field ->
            field.label.trim() == "فیلم" &&
                field.value.length <= 60 &&
                field.value.none { it.code in 0x0600..0x06FF } &&
                field.value.any { it.isLetter() }
        }
        if (filmTitleIdx >= 0) {
            fields[filmTitleIdx] =
                fields[filmTitleIdx].copy(label = "نام اصلی")
        }
    }
    // Synopsis glued into نام پارسی.
    val faIdx = fields.indexOfFirst { it.label.trim() == "نام پارسی" }
    if (faIdx >= 0 && !isTitleLike(fields[faIdx].value)) {
        val value = fields[faIdx].value.trim()
        val plotNorm = plot.replace(cachedRegex("""\s+"""), " ")
        val valueNorm = value.replace(cachedRegex("""\s+"""), " ")
            .trimEnd('…', '.', ' ')
        if (valueNorm.length > 30 && valueNorm in plotNorm) {
            fields.removeAt(faIdx)
        } else {
            fields[faIdx] = fields[faIdx].copy(label = "خلاصه داستان")
        }
    }
    val hasFaTitle = fields.any {
        it.label.trim() == "نام پارسی" && isTitleLike(it.value)
    }
    // «فیلم:» part list -> نام پارسی + سایر عناوین.
    val filmIdx = fields.indexOfFirst { it.label.trim() == "فیلم" }
    var ownFaTitle: String? = fields.firstOrNull {
        it.label.trim() == "نام پارسی" && isTitleLike(it.value)
    }?.value?.trim()
    if (filmIdx >= 0) {
        val entries = fields[filmIdx].value
            .split('؛', ';').map { it.trim() }
            .filter { it.isNotEmpty() }
        // Each entry: Persian head + year, plus a Latin tail glued
        // after the year that is really the next part's English
        // title («پیش از غروب ۲۰۰۴ Before Midnight»).
        data class Entry(
            val raw: String,
            val faTitle: String?,
            val year: String?,
            val latinTail: String?
        )
        fun parseEntry(entry: String): Entry {
            val year = yearOf(entry)
            if (year == null) return Entry(entry, null, null, null)
            val idx = ascii(entry).indexOf(year)
            val head = entry.substring(0, idx)
                .trim().trim('،', ',', ':', ' ')
            val tail = entry.substring(idx + year.length)
                .trim().trim('،', ',', ':', ' ')
                .takeIf { it.isNotEmpty() }
            val fa = head.takeIf {
                it.isNotEmpty() &&
                    it.any { ch -> ch.code in 0x0600..0x06FF } &&
                    isTitleLike(it)
            }
            return Entry(entry, fa, year, tail)
        }
        val parsed = entries.map(::parseEntry)
        val ownEnglish = fields.firstOrNull {
            it.label.trim().startsWith("نام اصلی")
        }?.value?.let {
            it.replace(cachedRegex("""(19|20)[0-9]{2}"""), "")
                .trim().trim('،', ',', ':', ' ')
        }?.takeIf { it.isNotEmpty() }
        // Own entry by year when the year is known. The real
        // trilogy data carries no year field at all (نام اصلی
        // has no year, no تاریخ/سال card), so then: the list
        // enumerates the parts, this film's own part is the
        // first Persian entry and its English title is absent
        // from the list (the other parts are named in English
        // or Persian) — that shape identifies it. A single
        // entry with a mismatched known year (Sunrise listing
        // only the sequel) is never this film's title.
        val own = parsed.firstOrNull {
            it.faTitle != null && ownYear != null && it.year == ownYear
        } ?: parsed.firstOrNull()?.takeIf {
            it.faTitle != null && ownYear == null &&
                parsed.size >= 2 && ownEnglish != null &&
                parsed.none { e ->
                    e.raw.contains(ownEnglish, ignoreCase = true)
                }
        } ?: parsed.singleOrNull()?.takeIf {
            it.faTitle != null && ownYear == null
        }
        if (own != null || parsed.any { it.faTitle != null }) {
            val rest = mutableListOf<String>()
            fun addRest(value: String?) {
                val v = value?.trim()?.takeIf { it.isNotEmpty() }
                    ?: return
                if (v == own?.faTitle) return
                if (ownEnglish != null &&
                    v.equals(ownEnglish, ignoreCase = true)
                ) return
                if (rest.none { it.equals(v, ignoreCase = true) }) {
                    rest += v
                }
            }
            for (e in parsed) {
                if (e !== own) {
                    if (e.faTitle != null) {
                        addRest(
                            e.faTitle + e.year?.let { " $it" }.orEmpty()
                                .let { suffix ->
                                    // Keep the provider's own
                                    // digit form from the raw entry.
                                    val rawYear = e.raw
                                        .substringAfter(e.faTitle)
                                        .trim().takeWhile {
                                            it.isDigit() ||
                                                it.code in 0x06F0..0x06F9
                                        }
                                    if (rawYear.isNotEmpty()) {
                                        " $rawYear"
                                    } else suffix
                                }
                        )
                    } else {
                        addRest(e.raw)
                    }
                }
                addRest(e.latinTail)
            }
            fields.removeAt(filmIdx)
            if (own != null && !hasFaTitle) {
                fields += DescriptionField("نام پارسی", own.faTitle!!)
                ownFaTitle = own.faTitle
            } else if (own != null) {
                addRest(own.faTitle)
            }
            if (rest.isNotEmpty()) {
                // Bidi-isolate each title so mixed Persian /
                // English entries keep their order on screen.
                fields += DescriptionField(
                    "سایر عناوین",
                    rest.joinToString("؛ ") { "\u2068$it\u2069" }
                )
            }
        }
    }
    // Awards of another part, tagged with its Persian title
    // («… (پیش از نیمه‌شب)»), do not belong to this film;
    // identical segments are kept once.
    if (ownFaTitle != null) {
        for (i in fields.indices) {
            if (fields[i].label.trim() != "جوایز") continue
            val segments = fields[i].value.split('؛', ';')
                .map { it.trim() }.filter { it.isNotEmpty() }
            val kept = segments.filter { segment ->
                // The tag may not end the segment: the parser
                // can glue the next label's first words after
                // it («… (پیش از نیمه‌شب) زیرنویس و»).
                val tags = cachedRegex("""\(([^)]+)\)""")
                    .findAll(segment)
                    .map { it.groupValues[1].trim() }
                tags.none { tag ->
                    tag != ownFaTitle &&
                        tag.any { it.code in 0x0600..0x06FF }
                }
            }.distinct()
            if (kept.isNotEmpty() && kept != segments) {
                fields[i] = fields[i].copy(
                    value = kept.joinToString("؛ ")
                )
            }
        }
    }
    // Note punctuation harmonised with the rest of the app.
    for (i in fields.indices) {
        if (fields[i].label.trim() != "یادداشت") continue
        var value = fields[i].value.trim()
        value = value.replace(
            cachedRegex("""(\S)\s+(های|هایی)(?=\s|$)"""), "$1‌$2"
        )
        // «سرچ کنید؛ (Before Midnight)» -> «سرچ کنید: Before
        // Midnight», the same shape as every other search hint.
        value = value.replace(
            cachedRegex(
                """(سرچ|جستجو)\s*کنید\s*[؛:]?\s*\(([^)]+)\)\s*$"""
            ), "$1 کنید: $2"
        ).replace(
            cachedRegex("""(سرچ|جستجو)\s*کنید\s*؛\s*"""),
            "$1 کنید: "
        )
        value = value.replace(cachedRegex("""\s+\)"""), ")")
            .replace(cachedRegex("""\(\s+"""), "(")
            .replace(cachedRegex("""\s+"""), " ")
            .trim().trimEnd('؛', ';', '،', ',').trim()
        fields[i] = fields[i].copy(value = value)
    }
    // A خلاصه card inside توضیحات («خلاصه داستان: …» as a
    // labelled field, or the synopsis relabelled above)
    // belongs to the plot summary section, not the info
    // card: move it into the plot text, dropping it when
    // the plot already carries it.
    val summaryLabels = setOf(
        "خلاصه", "خلاصه داستان", "خلاصه فیلم", "خلاصه سریال",
        "خلاصه انیمیشن", "خلاصه انیمه", "خلاصه مستند",
        "داستان", "داستان فیلم", "داستان سریال"
    )
    val summaryFields = fields.filter {
        it.label.trim() in summaryLabels
    }
    if (summaryFields.isNotEmpty()) {
        fields.removeAll(summaryFields)
        fun norm(text: String): String =
            text.replace(cachedRegex("""\s+"""), " ").trim()
                .trimEnd('…', '.', ' ')
        for (field in summaryFields) {
            val value = field.value.trim()
            if (value.isEmpty()) continue
            val valueNorm = norm(value)
            val plotNorm = norm(cleanPlot)
            cleanPlot = when {
                cleanPlot.isBlank() -> value
                valueNorm.length > 30 && valueNorm in plotNorm ->
                    cleanPlot
                plotNorm.length > 30 && plotNorm in valueNorm ->
                    value
                else -> cleanPlot.trimEnd() + "\n" + value
            }
        }
    }
    return cleanPlot
}

/**
 * Genre/topic titles carried only by the description text
 * («موضوع: اکشن، کمدی، جنایی» — Game Night): the field is
 * hidden in the description card (copy keeps it), so the
 * details genre chips collect it from here and show it
 * above the plot summary, next to any API genres.
 * Separators are commas, pipes, slashes and semicolons;
 * «و» stays inside a title («انیمیشن و انیمه» is one
 * genre). Prose-length values are not genres.
 */
internal fun descriptionGenreTitles(description: String): List<String> {
    if (description.isBlank()) return emptyList()
    fun norm(text: String): String = text
        .replace('\u200c', ' ')
        .replace(cachedRegex("""\s+"""), " ")
        .trim().lowercase()
    val titles = mutableListOf<String>()
    val seen = mutableSetOf<String>()
    for (field in parseDescriptionSections(description).fields) {
        val label = field.label.trim()
        if (!label.startsWith("ژانر") && !label.startsWith("موضوع")) {
            continue
        }
        for (part in field.value.split(
            ',', '،', '|', '/', '؛', ';', '•', '\n'
        )) {
            val title = part.trim()
                .trim('.', ':', '-', '–', '«', '»', '(', ')')
                .removePrefix("ژانر ").removePrefix("موضوع ")
                .trim()
            if (title.isEmpty() || title.length > 30) continue
            if (title.none { it.isLetter() }) continue
            if (norm(title) == norm("چینی ژاپنی")) continue
            if (seen.add(norm(title))) titles += title
        }
    }
    return titles
}

/** Normalised genre title for chip de-duplication. */
internal fun genreTitleKey(title: String): String = title
    .replace('\u200c', ' ')
    .replace(cachedRegex("""\s+"""), " ")
    .trim().lowercase()
