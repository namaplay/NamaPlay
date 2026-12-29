package com.namaplay.app.components

/**
 * توضیحات info-card layout rules: field order inside the
 * one info card, which fields take a full-width row vs.
 * pair up two-to-a-row, and which facts the collapsed
 * card shows. Pure functions over [DescriptionField] so
 * the ordering/collapsed selection is unit-testable
 * without Compose; the section composable only renders
 * what these return.
 *
 * Expanded order: names first (full-width), then the
 * important short facts up front in pair order — episode
 * count | average episode duration (series) or duration |
 * date (movie), date | network, language | age rating,
 * status | format — then rating/rank/awards, subtitle/dub,
 * other titles, leftover credit text rows, misc, notes
 * last. Quality+size is not an info field at all: it
 * stays at the very end of the card, expand-only.
 *
 * Collapsed: THREE rows preferred — the original and
 * Persian names in the first row (paired in one row when
 * both are short; a long name takes its own full row
 * instead of being squeezed beside the other), then at
 * most FOUR facts in two paired rows, chosen by type
 * priority, never by source position — series: episode
 * count, average episode duration, network, status;
 * movie: duration, date, language, age rating. A missing
 * priority fact fills from the next priorities in
 * [collapsedDescriptionInfoPriority]'s full order, still
 * at most four, one fact per category (two date rows
 * never both take collapsed slots). Other titles, rank,
 * format, awards, subtitle/dub and quality/size are
 * expanded-only: they never fill a collapsed slot. The
 * collapsed rows stay composed as the card's head and
 * the rest appears below them on expand, so nothing
 * already visible moves — no jump, no overlap.
 */

/** Canonical labels of the computed series average fact. The
 * displayed label comes from string resources (fa/en); these
 * are the two spellings the layout rules recognise. */
internal const val AVERAGE_EPISODE_DURATION_LABEL_FA =
    "مدت میانگین هر قسمت"
internal const val AVERAGE_EPISODE_DURATION_LABEL_EN =
    "Average episode duration"

/** Facts shown collapsed at most (see header). */
internal const val COLLAPSED_INFO_FACT_COUNT = 4

internal fun isAverageEpisodeDurationLabel(label: String): Boolean =
    label == AVERAGE_EPISODE_DURATION_LABEL_FA ||
        label == AVERAGE_EPISODE_DURATION_LABEL_EN

/** A title field (نام اصلی / نام پارسی / نام …): always a
 * full-width row at the top, never counted in the six. */
internal fun isDescriptionNameField(field: DescriptionField): Boolean {
    val label = field.label.trim()
    // نام دیگر / سایر عناوین are alternative titles, not the
    // head names: they pair beside a lone fact (language)
    // instead of wasting a full row alone.
    if (isOtherTitleField(field)) return false
    return label.startsWith("نام") || label.startsWith("عنوان") ||
        label == "فیلم"
}

internal fun isOtherTitleField(field: DescriptionField): Boolean {
    val label = field.label.trim()
    return label.startsWith("نام دیگر") ||
        label.startsWith("عنوان دیگر") ||
        label.startsWith("سایر عناوین") ||
        label.startsWith("دیگر نام")
}

/**
 * Display priority inside توضیحات (lower = earlier). Stable
 * within one priority, so source order survives among equals
 * (e.g. the two name rows keep the parser's order).
 */
internal fun descriptionInfoPriority(label: String): Int {
    val l = label.trim()
    return when {
        // Names: original first, then Persian/other names.
        l.startsWith("نام اصلی") || l.startsWith("عنوان اصلی") -> 0
        isDescriptionNameField(DescriptionField(l, "")) -> 1
        // Series shape first: seasons | episodes | average.
        l.startsWith("تعداد فصل") -> 10
        l.startsWith("تعداد قسمت") || l == "تعداد" -> 11
        isAverageEpisodeDurationLabel(l) ||
            l.startsWith("مدت") || l == "زمان" -> 12
        // date | network, then country.
        l.startsWith("تاریخ") || l.startsWith("سال") -> 13
        l.contains("شبکه") || l.startsWith("کانال") -> 14
        l.startsWith("محصول کشور") || l.startsWith("کشور") -> 15
        // language | age rating.
        l.startsWith("زبان") -> 16
        l.startsWith("رده") -> 17
        // status | broadcast day | format.
        l.startsWith("وضعیت") -> 18
        l.startsWith("روز") && l.contains("پخش") -> 19
        l.startsWith("فرمت") -> 20
        // Rating family, then subtitle/dub and other titles.
        l.startsWith("امتیاز") -> 21
        l == "رتبه" -> 22
        l == "جوایز" -> 23
        l.startsWith("زیرنویس") || l.startsWith("دوبله") ||
            l.startsWith("صوت دوبله") -> 24
        l.startsWith("سایر عناوین") || l.startsWith("نام دیگر") ||
            l.startsWith("عنوان دیگر") ||
            l.startsWith("دیگر نام") -> 25
        l.startsWith("ژانر") || l.startsWith("موضوع") -> 26
        // Credit text rows that did not split into people.
        l.startsWith("کارگردان") -> 30
        l.startsWith("بازیگران") || l.startsWith("ستارگان") ||
            l.startsWith("صداپیشگان") || l.startsWith("نویسنده") ||
            l.startsWith("تهیه") || l.startsWith("موسیقی") ||
            l.startsWith("تدوین") || l.startsWith("عوامل") ||
            l.startsWith("مترجم") || l.startsWith("مدیر") ||
            l.startsWith("سازندگان") || l.startsWith("هنرمندان") ||
            l.startsWith("نقش") || l.startsWith("سایر بازیگران") ||
            l.startsWith("شرکت") || l.startsWith("استودیو") ||
            l.startsWith("توزیع") -> 31
        l.startsWith("کیفیت") || l.startsWith("حجم") -> 60
        l == "یادداشت" || l.startsWith("توضیحات") -> 50
        else -> 40
    }
}

/** Info fields in توضیحات display order (stable sort). */
internal fun orderDescriptionInfoFields(
    fields: List<DescriptionField>
): List<DescriptionField> =
    fields.sortedBy { descriptionInfoPriority(it.label) }

/** Credit text rows, notes and genre/topic: never a
 * collapsed fact, never a format row partner. */
internal fun isDescriptionCreditOrNoteLabel(label: String): Boolean {
    val l = label.trim()
    return l == "یادداشت" || l.startsWith("توضیحات") ||
        l.startsWith("ژانر") || l.startsWith("موضوع") ||
        l.startsWith("کارگردان") || l.startsWith("بازیگران") ||
        l.startsWith("ستارگان") || l.startsWith("صداپیشگان") ||
        l.startsWith("نویسنده") || l.startsWith("تهیه") ||
        l.startsWith("موسیقی") || l.startsWith("تدوین") ||
        l.startsWith("عوامل") || l.startsWith("مترجم") ||
        l.startsWith("مدیر") || l.startsWith("سازندگان") ||
        l.startsWith("هنرمندان") || l.startsWith("نقش") ||
        l.startsWith("سایر بازیگران") || l.startsWith("شرکت") ||
        l.startsWith("استودیو") || l.startsWith("توزیع") ||
        l.startsWith("راوی")
}

/**
 * Expanded-only facts: names, other titles, rank, format,
 * awards, subtitle/dub, age rating and quality/size. They
 * appear behind «نمایش کامل توضیحات» and never fill a
 * collapsed slot while priority facts fill the card;
 * only a card that would collapse below three rows
 * pulls them up (see splitDescriptionInfoFields). Age
 * rating sits expanded so it pairs with
 * subtitle/dub in one row instead of stranding alone at
 * the collapsed card's edge.
 */
internal fun isExpandedOnlyDescriptionField(
    field: DescriptionField
): Boolean {
    val label = field.label.trim()
    return isDescriptionNameField(field) ||
        label.startsWith("رده") ||
        isOtherTitleField(field) || label == "رتبه" ||
        label.startsWith("فرمت") || label == "جوایز" ||
        label.startsWith("زیرنویس") || label.startsWith("دوبله") ||
        label.startsWith("صوت دوبله") ||
        label.startsWith("کیفیت") || label.startsWith("حجم")
}

/**
 * Collapsed-card priority of one fact (lower = shown
 * first), or null when the fact can never show collapsed
 * (expanded-only, credit text, notes). The full fill
 * order is deterministic:
 * - series: episode count, average episode duration (a
 *   provider مدت زمان row is that same per-episode fact),
 *   network, status, then date, language, rating,
 *   country, season count, broadcast day, misc.
 * - movie: duration, date, language, rating, then
 *   country, network, status, episode/season count,
 *   broadcast day, misc. (Age rating is expanded-only:
 *   it pairs with subtitle/dub there.)
 * Misc (any other short fact) ranks last; the caller only
 * lets it fill when its value fits a half card.
 */
internal fun collapsedDescriptionInfoPriority(
    label: String,
    isSeries: Boolean
): Int? {
    val l = label.trim()
    if (isExpandedOnlyDescriptionField(DescriptionField(l, "")) ||
        isDescriptionCreditOrNoteLabel(l)
    ) return null
    val episode = l.startsWith("تعداد قسمت") || l == "تعداد"
    val seasons = l.startsWith("تعداد فصل")
    val duration = isAverageEpisodeDurationLabel(l) ||
        l.startsWith("مدت") || l == "زمان"
    val date = l.startsWith("تاریخ") || l.startsWith("سال")
    val network = l.contains("شبکه") || l.startsWith("کانال")
    val status = l.startsWith("وضعیت")
    val language = l.startsWith("زبان")
    val age = l.startsWith("رده")
    val rating = l.startsWith("امتیاز")
    val country = l.startsWith("محصول کشور") ||
        l.startsWith("کشور")
    val broadcastDay = l.startsWith("روز") && l.contains("پخش")
    return if (isSeries) {
        when {
            episode -> 0
            duration -> 1
            network -> 2
            status -> 3
            date -> 4
            language -> 5
            age -> 6
            rating -> 7
            country -> 8
            seasons -> 9
            broadcastDay -> 10
            else -> 90
        }
    } else {
        when {
            duration -> 0
            date -> 1
            language -> 2
            age -> 3
            rating -> 4
            country -> 5
            network -> 6
            status -> 7
            episode || seasons -> 8
            broadcastDay -> 9
            else -> 90
        }
    }
}

/**
 * Split the ordered info [fields] into the collapsed head
 * (the original + Persian names first, then at most
 * [COLLAPSED_INFO_FACT_COUNT] priority facts, in priority
 * order so they pair episode|average, network|status /
 * duration|date, language|age) and the extra block behind
 * the expand toggle (everything else, in display order).
 * One fact per
 * priority category; a misc fact fills only when short
 * enough for a half card, so an unknown long prose row
 * never towers over the collapsed card.
 */
internal fun splitDescriptionInfoFields(
    fields: List<DescriptionField>,
    isSeries: Boolean,
    fontScale: Float = 1f
): Pair<List<DescriptionField>, List<DescriptionField>> {
    val ranked = fields.withIndex().mapNotNull { (index, field) ->
        val priority = collapsedDescriptionInfoPriority(
            field.label, isSeries
        ) ?: return@mapNotNull null
        if (priority == 90 &&
            descriptionInfoFieldIsFullWidth(field, fontScale)
        ) return@mapNotNull null
        Triple(priority, index, field)
    }.sortedWith(
        compareBy({ it.first }, { it.second })
    ).distinctBy { it.first }
        .take(COLLAPSED_INFO_FACT_COUNT)
    // Names head the collapsed card (original + Persian,
    // at most two); any further name rows stay expanded.
    val nameIndices = fields.withIndex()
        .filter { isDescriptionNameField(it.value) }
        .take(2).map { it.index }
    val collapsedIndices =
        ranked.map { it.second }.toSet() + nameIndices
    var collapsed = nameIndices.map { fields[it] } +
        ranked.map { it.third }
    // Fill picker for a card below three rows: the next
    // display-order field that actually adds a row (a
    // full-width expanded fact), or an age/format fact
    // that pairs with a lone short fact already collapsed.
    // A second fact of a collapsed category (the other
    // date row) and credits/notes/hidden rows never fill.
    fun fillCandidate(
        head: List<DescriptionField>,
        extra: List<DescriptionField>
    ): DescriptionField? {
        val headPriorities = head.mapNotNull {
            collapsedDescriptionInfoPriority(it.label, isSeries)
        }.toSet()
        val loneShort = descriptionInfoRows(head, fontScale)
            .lastOrNull()?.singleOrNull()
            ?.takeIf {
                !isDescriptionNameField(it) &&
                    !descriptionInfoFieldIsFullWidth(it, fontScale)
            }
        return extra.firstOrNull { field ->
            val label = field.label.trim()
            val priority =
                collapsedDescriptionInfoPriority(label, isSeries)
            !isDescriptionNameField(field) &&
                !isDescriptionCreditOrNoteLabel(label) &&
                !label.startsWith("موضوع") &&
                !label.startsWith("کیفیت") &&
                !label.startsWith("حجم") &&
                (priority == null || priority !in headPriorities) &&
                (descriptionInfoFieldIsFullWidth(field, fontScale) ||
                    ((label.startsWith("رده") ||
                        label.startsWith("فرمت")) &&
                        loneShort != null))
        }
    }
    // A description with almost no priority facts (Before
    // Sunrise: every fact is expanded-only, the year sits in
    // the header) must not collapse to a single name row
    // behind the toggle. Fill the collapsed card up to
    // three rows with the next display-order fields
    // (rank, awards, subtitle/dub, other titles, age
    // rating); credits, notes and hidden topic/format/
    // quality rows never fill.
    if (descriptionInfoRows(collapsed, fontScale).size < 3) {
        var extra = fields.filterIndexed { index, _ ->
            index !in collapsedIndices
        }
        var pulledAny = false
        while (descriptionInfoRows(collapsed, fontScale).size < 3) {
            val fill = fillCandidate(collapsed, extra) ?: break
            collapsed = collapsed + fill
            extra = extra - fill
            pulledAny = true
        }
        if (pulledAny) return collapsed to extra
    }
    // A lone short fact at the collapsed card's edge (e.g.
    // language with no fourth priority fact) pulls the
    // first pairable extra field up beside it instead of
    // wasting a row alone. Age/subtitle keep their own
    // expanded pairing; names/credits/notes never move.
    val headRows = descriptionInfoRows(collapsed, fontScale)
    val lone = headRows.lastOrNull()?.singleOrNull()
    if (lone != null && !isDescriptionNameField(lone) &&
        !descriptionInfoFieldIsFullWidth(lone, fontScale)
    ) {
        val partnerAt = fields.indices.firstOrNull { index ->
            index !in collapsedIndices &&
                !isDescriptionNameField(fields[index]) &&
                !isDescriptionCreditOrNoteLabel(fields[index].label) &&
                !fields[index].label.trim().startsWith("رده") &&
                !fields[index].label.trim().startsWith("زیرنویس") &&
                !fields[index].label.trim().startsWith("دوبله") &&
                // Not a second fact of a category already
                // collapsed (e.g. the other date row).
                collapsedDescriptionInfoPriority(
                    fields[index].label, isSeries
                ) !in ranked.map { it.first } &&
                descriptionValueFitsHalfCard(
                    fields[index].value, fontScale
                )
        }
        if (partnerAt != null) {
            collapsed = collapsed + fields[partnerAt]
            return collapsed to fields.filterIndexed { index, _ ->
                index !in collapsedIndices && index != partnerAt
            }
        }
        // Language stranded as the only lone row, with no
        // partner anywhere: it moves to the end of the
        // description instead of sitting alone mid-card.
        if (lone.label.trim().startsWith("زبان")) {
            var head = collapsed - lone
            var extra = fields.filterIndexed { index, _ ->
                index !in collapsedIndices
            }
            // Moving the lone language out must not drop the
            // card below three rows (Sherlock: names,
            // average|status, then the toggle): pull the
            // next display-order field up in its place.
            if (descriptionInfoRows(head, fontScale).size < 3) {
                val fill = fillCandidate(head, extra)
                if (fill != null) {
                    head = head + fill
                    extra = extra - fill
                }
            }
            return head to (extra + lone)
        }
    }
    val extra = fields.filterIndexed { index, _ ->
        index !in collapsedIndices
    }
    return collapsed to extra
}

/** True when [value] sits comfortably in a half card:
 * ~38 chars (two lines) at the default font size, the
 * budget shrinking with the font scale, and no single
 * unbreakable token wider than the half card. */
private fun descriptionValueFitsHalfCard(
    value: String,
    fontScale: Float
): Boolean {
    val scale = fontScale.coerceIn(0.85f, 1.6f)
    val trimmed = value.trim()
    val charBudget = (38f / scale).toInt().coerceAtLeast(20)
    if (trimmed.length > charBudget) return false
    val tokenBudget = (24f / scale).toInt().coerceAtLeast(14)
    return trimmed.split(' ', '\u200C')
        .none { it.length > tokenBudget }
}

/**
 * Full-width row (own line) vs. short fact that pairs
 * two-to-a-row. Names, rank/awards, subtitle/dub, other
 * titles, notes and credit lists are full-width (a short
 * one can still partner the format row — see
 * [descriptionInfoRows]). Any other value degrades to
 * full-width when it is too long for a half card; the
 * character budget shrinks with the font scale so
 * large-font settings pair fewer, taller values instead
 * of squeezing them. Format is the exception: a container
 * list («mkv, mp4, avi») wraps fine in a half cell at any
 * length, so it is never full-width — it never takes a
 * whole row alone while a partner exists (see
 * [descriptionInfoRows]).
 */
internal fun descriptionInfoFieldIsFullWidth(
    field: DescriptionField,
    fontScale: Float = 1f
): Boolean {
    val label = field.label.trim()
    // Format and age rating never take a full row alone:
    // both wrap fine in a half cell (see descriptionInfoRows).
    if (label.startsWith("فرمت") || label.startsWith("رده")) {
        return false
    }
    if (isDescriptionNameField(field)) return true
    if (label == "رتبه" || label == "جوایز" ||
        label.startsWith("زیرنویس") || label.startsWith("دوبله") ||
        label.startsWith("صوت دوبله") ||
        label.startsWith("سایر عناوین") || label == "یادداشت" ||
        label.startsWith("ژانر") || label.startsWith("موضوع") ||
        label.startsWith("کیفیت") || label.startsWith("حجم") ||
        label.startsWith("بازیگران") || label.startsWith("ستارگان") ||
        label.startsWith("صداپیشگان") || label.startsWith("عوامل") ||
        label.startsWith("سایر")
    ) return true
    return !descriptionValueFitsHalfCard(field.value, fontScale)
}

/**
 * Group ordered info fields into display rows: full-width
 * fields alone, short facts paired greedily with the next
 * short fact (episode|average, date|network, language|age
 * fall out of the priority order). The original + Persian
 * names pair in one row only when both fit a half card;
 * a long name keeps its own full row. Age rating pairs
 * with subtitle/dub in one row (half + half), pulling it
 * forward past format/rank/awards. Format and age rating
 * never waste a row alone when a partner exists: a
 * full-width field pairs with a following format/age
 * (its value wraps in the half cell), and format/age
 * look ahead through the remaining fields for a fact
 * whose value fits a half card (subtitle/dub always
 * qualifies — it wraps), the skipped full-width rows
 * following the pair. Names, credit rows and notes
 * never partner them.
 */
internal fun descriptionInfoRows(
    fields: List<DescriptionField>,
    fontScale: Float = 1f
): List<List<DescriptionField>> {
    val remaining = fields.toMutableList()
    val rows = mutableListOf<List<DescriptionField>>()
    fun isFormatOrAge(field: DescriptionField): Boolean {
        val label = field.label.trim()
        return label.startsWith("فرمت") || label.startsWith("رده")
    }
    fun isSubtitleDub(field: DescriptionField): Boolean {
        val label = field.label.trim()
        return label.startsWith("زیرنویس") ||
            label.startsWith("دوبله") ||
            label.startsWith("صوت دوبله")
    }
    while (remaining.isNotEmpty()) {
        val field = remaining.removeAt(0)
        if (descriptionInfoFieldIsFullWidth(field, fontScale)) {
            val next = remaining.firstOrNull()
            when {
                // Original + Persian names share the first
                // row only when both fit a half card; a long
                // name is never squeezed beside the other.
                isDescriptionNameField(field) && next != null &&
                    isDescriptionNameField(next) &&
                    descriptionValueFitsHalfCard(
                        field.value, fontScale
                    ) && descriptionValueFitsHalfCard(
                        next.value, fontScale
                    ) -> rows += listOf(field, remaining.removeAt(0))
                // A long value (e.g. a language list) pairs
                // with a following format/age instead of
                // leaving it alone on the next row.
                next != null && isFormatOrAge(next) &&
                    !isDescriptionNameField(field) &&
                    !isDescriptionCreditOrNoteLabel(field.label) ->
                    rows += listOf(field, remaining.removeAt(0))
                else -> rows += listOf(field)
            }
            continue
        }
        val next = remaining.firstOrNull()
        val partner = when {
            next == null -> null
            // Age rating + subtitle/dub share one row,
            // half and half, wherever subtitle/dub sits in
            // the remaining fields.
            field.label.trim().startsWith("رده") &&
                remaining.any { isSubtitleDub(it) } ->
                remaining.removeAt(
                    remaining.indexOfFirst { isSubtitleDub(it) }
                )
            !descriptionInfoFieldIsFullWidth(next, fontScale) ->
                remaining.removeAt(0)
            // A short fact pairs with a following
            // full-width-labelled fact whose value fits a
            // half card (other titles, rank, awards).
            !isDescriptionNameField(next) &&
                !isDescriptionCreditOrNoteLabel(next.label) &&
                descriptionValueFitsHalfCard(
                    next.value, fontScale
                ) -> remaining.removeAt(0)
            // A short fact whose next neighbour is a long
            // full-width value (Jumanji: تاریخ انتشار alone
            // before a long زبان list) looks ahead for a
            // pairable partner instead of wasting its row;
            // format/age may also take subtitle/dub, which
            // wraps in a half cell at any length.
            else -> {
                val at = remaining.indexOfFirst {
                    !isDescriptionNameField(it) &&
                        !isDescriptionCreditOrNoteLabel(it.label) &&
                        ((isFormatOrAge(field) &&
                            isSubtitleDub(it)) ||
                            descriptionValueFitsHalfCard(
                                it.value, fontScale
                            ))
                }
                if (at >= 0) remaining.removeAt(at) else null
            }
        }
        rows += if (partner != null) {
            listOf(field, partner)
        } else {
            listOf(field)
        }
    }
    return rows
}

/**
 * Fold the computed average episode duration into the
 * parsed [fields] as one fact labelled [label] with the
 * already-formatted [formattedValue]. A provider مدت زمان
 * row for the series is that same fact stated by the
 * catalogue, so it is relabelled/revalued in place rather
 * than duplicated; otherwise the fact is inserted right
 * after the episode count (after the names when there is
 * no episode-count row), which is also its copy-text
 * position. Null/non-positive minutes change nothing.
 */
internal fun withAverageEpisodeDuration(
    fields: List<DescriptionField>,
    averageDurationMinutes: Int?,
    label: String,
    formattedValue: String
): List<DescriptionField> {
    if (averageDurationMinutes == null ||
        averageDurationMinutes <= 0
    ) return fields
    val average = DescriptionField(label, formattedValue)
    val withoutDuration = fields.filterNot {
        it.label.trim() == "مدت زمان" ||
            isAverageEpisodeDurationLabel(it.label.trim())
    }
    val episodeAt = withoutDuration.indexOfLast {
        it.label.trim().startsWith("تعداد قسمت")
    }
    val insertAt = if (episodeAt >= 0) {
        episodeAt + 1
    } else {
        withoutDuration.indexOfLast { isDescriptionNameField(it) } + 1
    }
    return withoutDuration.toMutableList().apply {
        add(insertAt.coerceIn(0, size), average)
    }
}

/**
 * Break guard for the subtitle/dub value: «زیرنویس چسبیده
 * پارسی + دوبله پارسی» must not orphan the last «پارسی» on
 * its own line. The last two words of each «+» segment are
 * joined with a non-breaking space, so a wrap can only fall
 * before «چسبیده پارسی» / «دوبله پارسی» as a unit (or at
 * the «+»). Display only — the copy text keeps plain spaces.
 */
internal fun subtitleDubBreakGuard(value: String): String =
    value.split('+').joinToString("+") { segment ->
        val trimmed = segment.trim()
        val lastSpace = trimmed.lastIndexOf(' ')
        if (lastSpace <= 0) segment else {
            val head = trimmed.substring(0, lastSpace)
            val tail = trimmed.substring(lastSpace + 1)
            val lead = segment.takeWhile { it == ' ' }
            val trail = segment.takeLastWhile { it == ' ' }
            "$lead$head\u00A0$tail$trail"
        }
    }
