package com.namaplay.app.downloads

import com.namaplay.app.data.model.normalizeActorText
import com.namaplay.app.utils.toLatinDigits
import com.namaplay.app.utils.toPersianDigits
import java.util.Locale

/**
 * Round 100 (addition) — pure presentation logic for the Downloads
 * section: All / Movies / Series tabs, sorting, search, selection
 * bookkeeping and the details-sheet derivations. Android-free (the
 * [DownloadItem] projection is only read), so every rule here is
 * unit-tested directly (DownloadsListLogicTest); the screen only
 * renders what these functions return.
 */

// ---- Media type (Movies / Series tabs) ----

/** Stored [DownloadRecord.mediaType] value for a movie download. */
const val MEDIA_TYPE_MOVIE = "movie"

/** Stored [DownloadRecord.mediaType] value for a series episode. */
const val MEDIA_TYPE_SERIES = "series"

/**
 * Canonical media type for a caller-supplied value, or null when it
 * does not name one. Callers pass [MEDIA_TYPE_MOVIE] /
 * [MEDIA_TYPE_SERIES]; a few obvious synonyms fold onto them so a
 * future caller spelling it differently still lands in a tab.
 * Anything else (including records saved before the field existed)
 * is unknown and shows under All only — never guessed from the
 * title, which would misfile movies named like episodes.
 */
fun normalizeMediaType(value: String?): String? =
    when (value?.trim()?.lowercase()) {
        MEDIA_TYPE_MOVIE, "movies", "film" -> MEDIA_TYPE_MOVIE
        MEDIA_TYPE_SERIES, "tv", "show", "episode" -> MEDIA_TYPE_SERIES
        else -> null
    }

/** The Downloads tabs, in display order. */
enum class DownloadsTab { ALL, MOVIES, SERIES }

/** True when [item] belongs under [tab]; unknown types are All-only. */
fun downloadMatchesTab(item: DownloadItem, tab: DownloadsTab): Boolean =
    when (tab) {
        DownloadsTab.ALL -> true
        DownloadsTab.MOVIES ->
            normalizeMediaType(item.mediaType) == MEDIA_TYPE_MOVIE
        DownloadsTab.SERIES ->
            normalizeMediaType(item.mediaType) == MEDIA_TYPE_SERIES
    }

/** [items] under [tab], order preserved. */
fun filterDownloadsByTab(
    items: List<DownloadItem>,
    tab: DownloadsTab
): List<DownloadItem> =
    if (tab == DownloadsTab.ALL) items
    else items.filter { downloadMatchesTab(it, tab) }

/** Item count per tab (All counts unknowns too), for the tab labels. */
fun downloadsTabCounts(items: List<DownloadItem>): Map<DownloadsTab, Int> =
    DownloadsTab.entries.associateWith { tab ->
        items.count { downloadMatchesTab(it, tab) }
    }

/** Round 127: download-status filter options, in sheet order. */
enum class DownloadStatusFilter {
    ALL, DOWNLOADING, PAUSED, QUEUED, COMPLETED, FAILED;

    /** Engine status this option keeps, or null for [ALL]. */
    val status: DownloadStatus?
        get() = when (this) {
            ALL -> null
            DOWNLOADING -> DownloadStatus.DOWNLOADING
            PAUSED -> DownloadStatus.PAUSED
            QUEUED -> DownloadStatus.QUEUED
            COMPLETED -> DownloadStatus.COMPLETED
            FAILED -> DownloadStatus.FAILED
        }
}

/**
 * Groups under [filter]: items inside a group are filtered too and
 * groups left empty drop out. [DownloadStatusFilter.ALL] is identity.
 */
fun filterDownloadGroupsByStatus(
    groups: List<DownloadGroup>,
    filter: DownloadStatusFilter
): List<DownloadGroup> {
    val status = filter.status ?: return groups
    return groups.mapNotNull { group ->
        val kept = group.items.filter { it.status == status }
        if (kept.isEmpty()) null else group.copy(items = kept)
    }
}

/** Ids «مکث همه» acts on: actively downloading or queued. */
fun downloadIdsToPause(items: List<DownloadItem>): List<String> =
    items.filter {
        it.status == DownloadStatus.DOWNLOADING ||
            it.status == DownloadStatus.QUEUED
    }.map { it.id }

/** Ids «ادامهٔ همه» acts on: paused only (failed keeps its retry path). */
fun downloadIdsToResume(items: List<DownloadItem>): List<String> =
    items.filter { it.status == DownloadStatus.PAUSED }.map { it.id }

// ---- Sorting ----

/**
 * Downloads display order. DATE_NEWEST is the default and matches
 * the engine's own newest-first publishing; the choice is persisted
 * (StorageUtils.getDownloadsSort) and only reorders the display.
 */
enum class DownloadsSort {
    DATE_NEWEST, DATE_OLDEST,
    SIZE_LARGEST, SIZE_SMALLEST,
    NAME_AZ, NAME_ZA,
    STATUS
}

/** Unknown/missing stored sort safely becomes the default. */
fun downloadsSortFromStored(value: String?): DownloadsSort =
    DownloadsSort.entries.firstOrNull {
        it.name.equals(value?.trim(), ignoreCase = true)
    } ?: DownloadsSort.DATE_NEWEST

/**
 * The size a download sorts / displays by: the full size when the
 * server told us, otherwise the bytes already on disk. 0 means
 * "nothing known yet" (queued, size unknown).
 */
fun downloadEffectiveSizeBytes(item: DownloadItem): Long =
    (item.totalBytes ?: item.downloadedBytes).coerceAtLeast(0L)

/**
 * Status rank for [DownloadsSort.STATUS]: what needs attention
 * first — downloading, queued, paused, failed, cancelled — with
 * completed last. Within one status, newest first.
 */
fun downloadStatusRank(status: DownloadStatus): Int = when (status) {
    DownloadStatus.DOWNLOADING -> 0
    DownloadStatus.QUEUED -> 1
    DownloadStatus.PAUSED -> 2
    DownloadStatus.FAILED -> 3
    DownloadStatus.CANCELLED -> 4
    DownloadStatus.COMPLETED -> 5
}

/**
 * [items] in [sort] order. Stable throughout (equal keys keep the
 * incoming order, which is newest-first). Unknown values never
 * invent a position at the top: items with no [DownloadItem.createdAt]
 * sort after timestamped ones in both date directions, and items
 * with no known size sort after sized ones in both size directions
 * (the Favourites sort rule). Names compare on the same folded text
 * search uses, so Persian titles order by their letters, not by
 * Arabic-script variant code points.
 */
fun sortDownloads(
    items: List<DownloadItem>,
    sort: DownloadsSort
): List<DownloadItem> = when (sort) {
    DownloadsSort.DATE_NEWEST -> items.sortedWith(
        compareBy<DownloadItem> { it.createdAt <= 0L }
            .thenByDescending { it.createdAt }
    )
    DownloadsSort.DATE_OLDEST -> items.sortedWith(
        compareBy<DownloadItem> { it.createdAt <= 0L }
            .thenBy { it.createdAt }
    )
    DownloadsSort.SIZE_LARGEST -> items.sortedWith(
        compareBy<DownloadItem> { downloadEffectiveSizeBytes(it) <= 0L }
            .thenByDescending { downloadEffectiveSizeBytes(it) }
    )
    DownloadsSort.SIZE_SMALLEST -> items.sortedWith(
        compareBy<DownloadItem> { downloadEffectiveSizeBytes(it) <= 0L }
            .thenBy { downloadEffectiveSizeBytes(it) }
    )
    DownloadsSort.NAME_AZ -> items.sortedBy {
        normalizeDownloadSearchText(it.title)
    }
    DownloadsSort.NAME_ZA -> items.sortedByDescending {
        normalizeDownloadSearchText(it.title)
    }
    DownloadsSort.STATUS -> items.sortedWith(
        compareBy<DownloadItem> { downloadStatusRank(it.status) }
            .thenByDescending { it.createdAt }
    )
}

// ---- Search ----

/**
 * Search folding, the Favourites rule (round 75): lowercase,
 * diacritics stripped, Arabic-script variants folded (ي→ی / ك→ک),
 * Persian/Arabic-Indic digits folded to Latin, punctuation and
 * ZWNJ to spaces — so «۱۰۸۰» finds "1080p" and either spelling of
 * a Persian title finds it.
 */
fun normalizeDownloadSearchText(text: String): String =
    normalizeActorText(text.toLatinDigits())

/**
 * True when [item] matches [query]: every query word must appear
 * (substring, partial words match while typing) in the title, file
 * name, quality, source type or media type searched together, so
 * "1080", an episode file name or "series" all narrow the list.
 * A blank / punctuation-only query matches everything.
 */
fun downloadMatchesSearch(item: DownloadItem, query: String): Boolean {
    val words = normalizeDownloadSearchText(query)
        .split(' ').filter { it.isNotEmpty() }
    if (words.isEmpty()) return true
    val haystack = normalizeDownloadSearchText(
        listOfNotNull(
            item.title,
            item.fileName.takeIf { it.isNotBlank() },
            downloadQualityLabel(item.quality),
            item.sourceType,
            normalizeMediaType(item.mediaType),
            // Round 102: a preview is findable by either word in
            // either language, whichever label the source used.
            if (isDownloadTrailer(item)) {
                "تیزر تریلر teaser trailer"
            } else {
                null
            }
        ).joinToString(" ")
    )
    return words.all { it in haystack }
}

/**
 * The downloads matching [query], in the order given. Callers pass
 * the already tab-filtered, already-sorted list, so tab + sort
 * survive filtering exactly; search only removes rows.
 */
fun filterDownloadsBySearch(
    items: List<DownloadItem>,
    query: String
): List<DownloadItem> {
    if (normalizeDownloadSearchText(query).isEmpty()) return items
    return items.filter { downloadMatchesSearch(it, query) }
}

// ---- Selection ----

/** [selected] with [id] toggled in/out; the input set is untouched. */
fun toggleDownloadSelection(selected: Set<String>, id: String): Set<String> =
    if (id in selected) selected - id else selected + id

/**
 * [selected] restricted to downloads that still exist — a deleted /
 * cleared item must not keep counting in the selection bar or be
 * bulk-deleted twice.
 */
fun pruneDownloadSelection(
    selected: Set<String>,
    existingIds: Collection<String>
): Set<String> = selected.intersect(existingIds.toSet())

/** Bottom selection bar state (the Favourites selection-bar rule). */
data class DownloadsSelectionBar(
    val visible: Boolean,
    val selectedCount: Int,
    val deleteEnabled: Boolean,
    val selectAllEnabled: Boolean
)

/**
 * The bar shows only in selection mode; delete needs at least one
 * pick; select-all is offered while some displayed item is still
 * unpicked (it selects the displayed tab/search subset, never
 * hidden items).
 */
fun downloadsSelectionBar(
    selectionMode: Boolean,
    selectedCount: Int,
    displayedCount: Int
): DownloadsSelectionBar = DownloadsSelectionBar(
    visible = selectionMode,
    selectedCount = selectedCount.coerceAtLeast(0),
    deleteEnabled = selectionMode && selectedCount > 0,
    selectAllEnabled = selectionMode && displayedCount > selectedCount
)

// ---- Details sheet derivations ----

/**
 * Where the download came from, for the details sheet: the link's
 * source type when the catalogue gave one, otherwise the host of
 * the source URL (never the full URL — it can carry tokens, and
 * the host is the readable part). Null when neither is known.
 */
fun downloadSourceLabel(item: DownloadItem): String? {
    item.sourceType?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
    val url = item.sourceUrl?.trim().orEmpty()
    if (url.isEmpty()) return null
    val afterScheme = url.substringAfter("://", "")
    if (afterScheme.isEmpty()) return null
    val host = afterScheme
        .substringBefore('/').substringBefore('?').substringBefore('#')
        .substringAfterLast('@')
        .substringBefore(':')
        .trim()
    return host.takeIf { it.isNotBlank() }
}

/**
 * The path shown in the details sheet: the finished file's real
 * display path once completed; before that, where it will land
 * (Download/NamaPlay/<file name>, the folder every download is
 * published to). Null only when even the file name is unknown.
 */
fun downloadDisplayPath(item: DownloadItem): String? {
    item.outputPath?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
    val fileName = item.fileName.trim()
    if (fileName.isEmpty()) return null
    val sub = downloadSubfolder(item.mediaType)
    return if (sub == null) {
        "Download/${DownloadManager.FOLDER_NAME}/$fileName"
    } else {
        "Download/${DownloadManager.FOLDER_NAME}/$sub/$fileName"
    }
}

// ---- Watched state (round 103: download-local, never Continue Watching) ----

/** Watched state of a completed download, from its own record. */
data class DownloadWatchedState(
    /** 0f..1f watched fraction, null when duration is unknown. */
    val progress: Float?,
    val finished: Boolean,
    val positionMs: Long,
    val durationMs: Long
) {
    /** Percent watched (0..100), null when [progress] is unknown. */
    val percent: Int? get() = progress?.let {
        (it.coerceIn(0f, 1f) * 100).toInt()
    }
}

/**
 * Watched state for [item] from the watched fields stored on the
 * download record itself (projected onto [DownloadItem]).
 * Playback history is deliberately not consulted: watching a
 * download must not create or move a Continue Watching entry,
 * and streaming a title must not mark its download watched.
 * Not completed / never played as a download = null (no badge
 * or bar). [DownloadItem.watchedFinished] was computed at save
 * time with the shared PlaybackProgress rule (95% /
 * last-60-seconds / ended), exactly like Continue Watching.
 */
fun downloadWatchedState(item: DownloadItem): DownloadWatchedState? {
    if (item.status != DownloadStatus.COMPLETED) return null
    if (item.watchedPositionMs <= 0L && !item.watchedFinished) {
        return null
    }
    return DownloadWatchedState(
        progress = if (item.watchedDurationMs > 0L) {
            (item.watchedPositionMs.toDouble() /
                item.watchedDurationMs.toDouble())
                .toFloat().coerceIn(0f, 1f)
        } else {
            null
        },
        finished = item.watchedFinished,
        positionMs = item.watchedPositionMs,
        durationMs = item.watchedDurationMs
    )
}

/**
 * Navigation route of the title details page («نمایش جزئیات»:
 * genre, description, links — the existing SingleMovie /
 * SingleSeries screens, which read their offline details cache
 * first), or null when the download has no catalogue identity
 * to open. A series needs only its series id here, not the
 * season/episode a full catalogue ref requires. Null means the
 * overflow entry is hidden — never a guessed title.
 */
fun downloadDetailsRoute(item: DownloadItem): String? {
    val contentId = item.catalogueRef?.contentId
        ?: item.contentId.takeIf { it > 0 }
        ?: return null
    return when (normalizeMediaType(item.mediaType)) {
        MEDIA_TYPE_MOVIE -> "single_movie/$contentId"
        MEDIA_TYPE_SERIES -> "single_series/$contentId"
        else -> null
    }
}

// ---- Grouping: one card per title (list only) ----

/**
 * One Downloads card: a movie with its quality downloads, or a
 * series with its episode downloads (each episode may itself have
 * several qualities). [key] is stable for expansion state.
 */
data class DownloadGroup(
    val key: String,
    val mediaType: String?,
    val title: String,
    val faTitle: String?,
    val posterUrl: String?,
    val posterLocalPath: String? = null,
    val items: List<DownloadItem>
) {
    val latestCreatedAt: Long get() = items.maxOfOrNull { it.createdAt } ?: 0L
    val totalSizeBytes: Long get() = items.sumOf { downloadEffectiveSizeBytes(it) }
    val completedCount: Int
        get() = items.count { it.status == DownloadStatus.COMPLETED }
    val activeCount: Int
        get() = items.count {
            it.status == DownloadStatus.DOWNLOADING ||
                it.status == DownloadStatus.QUEUED
        }
    /** Distinct episodes in a series group (by season/episode). */
    val episodeCount: Int
        get() = items.mapNotNull { item ->
            item.catalogueRef?.let { it.seasonId to it.episodeId }
        }.distinct().size
    val isSeries: Boolean get() = mediaType == MEDIA_TYPE_SERIES

    /**
     * Round 102: real quality downloads only. A teaser/trailer is
     * its own kind of download, never one of the movie's
     * qualities, so it is counted (and labelled) separately —
     * "2 qualities · 1 teaser", never "3 qualities".
     */
    val qualityCount: Int
        get() = items.count { downloadTrailerKind(it.quality) == null }
    val teaserCount: Int
        get() = items.count {
            downloadTrailerKind(it.quality) == DownloadTrailerKind.TEASER
        }
    val trailerCount: Int
        get() = items.count {
            downloadTrailerKind(it.quality) == DownloadTrailerKind.TRAILER
        }
}

/**
 * Group key: catalogue identity when known (movie id / series id),
 * else the folded exact title — legacy downloads of one title in
 * several qualities still share a card, while legacy episodes with
 * distinct composite titles stay separate rather than guessed.
 */
fun downloadGroupKey(item: DownloadItem): String {
    val ref = item.catalogueRef
    if (ref != null) return "${ref.mediaType}:${ref.contentId}"
    return "title:${normalizeDownloadSearchText(item.title)}"
}

/**
 * Groups [items] into title cards. Inside a series, episodes order
 * by season then episode (unknown last, then newest); movie
 * qualities order newest first. Group order itself is the caller's
 * sort ([sortDownloadGroups]).
 */
fun groupDownloads(items: List<DownloadItem>): List<DownloadGroup> =
    items.groupBy { downloadGroupKey(it) }.map { (key, groupItems) ->
        val ref = groupItems.firstNotNullOfOrNull { it.catalogueRef }
        val sorted = groupItems.sortedWith(
            compareBy<DownloadItem>(
                { it.catalogueRef?.seasonId ?: Int.MAX_VALUE },
                { it.catalogueRef?.episodeId ?: Int.MAX_VALUE }
            ).thenByDescending { it.createdAt }
        )
        DownloadGroup(
            key = key,
            mediaType = ref?.mediaType
                ?: groupItems.firstNotNullOfOrNull {
                    normalizeMediaType(it.mediaType)
                },
            title = ref?.title ?: sorted.first().title,
            faTitle = ref?.faTitle,
            posterUrl = sorted.firstNotNullOfOrNull { it.posterUrl },
            posterLocalPath = sorted.firstNotNullOfOrNull {
                it.posterLocalPath
            },
            items = sorted
        )
    }

/** Sorts title cards with the same choices as the flat list. */
fun sortDownloadGroups(
    groups: List<DownloadGroup>,
    sort: DownloadsSort
): List<DownloadGroup> = when (sort) {
    DownloadsSort.DATE_NEWEST ->
        groups.sortedWith(
            compareByDescending<DownloadGroup> {
                if (it.latestCreatedAt > 0L) it.latestCreatedAt else Long.MIN_VALUE
            }.thenBy { normalizeDownloadSearchText(it.title) }
        )
    DownloadsSort.DATE_OLDEST ->
        groups.sortedWith(
            compareBy<DownloadGroup> {
                if (it.latestCreatedAt > 0L) it.latestCreatedAt else Long.MAX_VALUE
            }.thenBy { normalizeDownloadSearchText(it.title) }
        )
    DownloadsSort.SIZE_LARGEST ->
        groups.sortedWith(
            compareByDescending<DownloadGroup> { it.totalSizeBytes }
                .thenBy { normalizeDownloadSearchText(it.title) }
        )
    DownloadsSort.SIZE_SMALLEST ->
        groups.sortedWith(
            compareBy<DownloadGroup> {
                if (it.totalSizeBytes > 0L) it.totalSizeBytes else Long.MAX_VALUE
            }.thenBy { normalizeDownloadSearchText(it.title) }
        )
    DownloadsSort.NAME_AZ ->
        groups.sortedBy { normalizeDownloadSearchText(it.title) }
    DownloadsSort.NAME_ZA ->
        groups.sortedByDescending { normalizeDownloadSearchText(it.title) }
    DownloadsSort.STATUS ->
        groups.sortedWith(
            compareBy<DownloadGroup> { group ->
                group.items.minOfOrNull { downloadStatusRank(it.status) }
                    ?: Int.MAX_VALUE
            }.thenByDescending { it.latestCreatedAt }
        )
}

/**
 * Search at group level: a card stays when its title or any of its
 * downloads matches; the card keeps ALL its downloads (searching
 * "1080" finds the movie card with its other qualities too, so
 * nothing is hidden inside an expanded card).
 */
fun filterDownloadGroupsBySearch(
    groups: List<DownloadGroup>,
    query: String
): List<DownloadGroup> {
    val words = normalizeDownloadSearchText(query)
        .split(' ').filter { it.isNotBlank() }
    if (words.isEmpty()) return groups
    return groups.filter { group ->
        val groupHaystack = normalizeDownloadSearchText(
            listOfNotNull(group.title, group.faTitle).joinToString(" ")
        )
        words.all { word ->
            groupHaystack.contains(word) || group.items.any { item ->
                downloadMatchesSearch(item, word)
            }
        }
    }
}

// ---- Duplicate downloads ----

/**
 * Round 105: the quality label worth showing/storing, or null
 * when the source named none. The API's unnamed quality arrives
 * as the literal text "null" (older JSON parsers) or "Unknown"
 * — the same words MediaSourceSelection.hasNamedQuality rejects
 * for link picking — and it was printed verbatim on episode
 * cards («null» under the episode title). Blank, "null" and
 * "Unknown" (any case, stray spaces) are all unnamed here, so
 * enqueue, stored-record healing, duplicate identity, search
 * and every display site agree; a real label is trimmed only.
 */
fun downloadQualityLabel(quality: String?): String? =
    // Round 113, item 2: strip an embedded literal "null" token
    // («720 (سرور سریع) null») as well as the whole-string case, so
    // a stored download label never displays the word.
    quality?.let {
        com.namaplay.app.utils.sanitizeSourceQuality(it)
    }?.takeIf {
        it.isNotEmpty() &&
            !it.equals("Unknown", ignoreCase = true)
    }

/**
 * Display form of a stored download quality: the label, plus
 * its numeric quality when the label names only a server
 * track («(سرور سریع) · ۷۲۰») and the source URL reliably
 * states one. Display only — the stored label and duplicate
 * identity ([normalizeDownloadQuality]) are untouched. Null
 * when the quality is unnamed, like [downloadQualityLabel].
 */
fun downloadQualityDisplayLabel(
    quality: String?,
    url: String?,
    language: String
): String? {
    val label = downloadQualityLabel(quality) ?: return null
    return com.namaplay.app.utils.formatSourceQualityLabel(
        com.namaplay.app.data.model.Source(
            id = 0, quality = label, type = "", url = url.orEmpty()
        ),
        language
    ).takeIf { it.isNotBlank() }
}

/** Quality identity: "1080p" == " 1080P ", Persian digits folded.
 * An unnamed quality ("null" / "Unknown" / blank) is "" on both
 * sides, so it duplicates only another unnamed download. */
fun normalizeDownloadQuality(quality: String?): String =
    normalizeDownloadSearchText(
        downloadQualityLabel(quality).orEmpty()
    ).replace(" ", "")

/**
 * The existing download that blocks a new one: same title/episode
 * (catalogue identity when both sides know it, else the folded
 * exact title) AND same quality, in an active / paused / completed
 * state. A different quality is allowed; a failed/cancelled entry
 * never blocks re-downloading.
 */
fun findDuplicateDownload(
    existing: List<DownloadRecord>,
    title: String,
    quality: String?,
    catalogueRef: DownloadCatalogueRef?
): DownloadRecord? {
    val wantedQuality = normalizeDownloadQuality(quality)
    val wantedTitle = normalizeDownloadSearchText(title)
    return existing.firstOrNull { record ->
        if (record.status != DownloadStatus.QUEUED &&
            record.status != DownloadStatus.DOWNLOADING &&
            record.status != DownloadStatus.PAUSED &&
            record.status != DownloadStatus.COMPLETED
        ) {
            return@firstOrNull false
        }
        if (normalizeDownloadQuality(record.quality) != wantedQuality) {
            return@firstOrNull false
        }
        val existingRef = record.catalogueRef
        if (catalogueRef != null && existingRef != null) {
            catalogueRef.mediaType == existingRef.mediaType &&
                catalogueRef.contentId == existingRef.contentId &&
                catalogueRef.seasonId == existingRef.seasonId &&
                catalogueRef.episodeId == existingRef.episodeId
        } else {
            normalizeDownloadSearchText(record.title) == wantedTitle
        }
    }
}

/**
 * Destination subfolder by media type: Download/NamaPlay/Movies
 * and Download/NamaPlay/Series; unknown type stays in the
 * NamaPlay root (never guessed).
 */
fun downloadSubfolder(mediaType: String?): String? =
    when (normalizeMediaType(mediaType)) {
        MEDIA_TYPE_MOVIE -> "Movies"
        MEDIA_TYPE_SERIES -> "Series"
        else -> null
    }

// ---- Round 102: teaser/trailer is not a quality ----

/** Which preview a download is, from its quality label. */
enum class DownloadTrailerKind { TEASER, TRAILER }

private val TRAILER_WORDS = setOf("تریلر", "trailer")
private val TEASER_WORDS = setOf("تیزر", "teaser")

/**
 * Teaser/trailer kind named by a quality label («تیزر»,
 * «تیزر 720», "Trailer 1080p"), or null for a real quality.
 * Same word rule as playback's isTrailerQuality, split by kind
 * so the UI can label each preview with its own word instead of
 * counting it as a quality.
 */
fun downloadTrailerKind(quality: String?): DownloadTrailerKind? {
    val words = quality?.trim()?.lowercase().orEmpty()
        .split(Regex("[^\\p{L}]+")).filter { it.isNotEmpty() }
    return when {
        words.any { it in TRAILER_WORDS } -> DownloadTrailerKind.TRAILER
        words.any { it in TEASER_WORDS } -> DownloadTrailerKind.TEASER
        else -> null
    }
}

/** True when [item] is a teaser/trailer download, not a quality. */
fun isDownloadTrailer(item: DownloadItem): Boolean =
    downloadTrailerKind(item.quality) != null

/**
 * The quality text with the teaser/trailer word removed
 * ("تیزر 720" -> "720", "Trailer" -> null): the preview label
 * carries the kind, this keeps any resolution the source named
 * without presenting the preview as a quality.
 */
fun downloadQualityWithoutTrailerWord(quality: String?): String? {
    val label = downloadQualityLabel(quality).orEmpty()
    if (label.isEmpty() || downloadTrailerKind(label) == null) {
        return label.takeIf { it.isNotEmpty() }
    }
    val kept = label.split(Regex("\\s+")).filter { token ->
        token.lowercase().trim { !it.isLetter() } !in
            TRAILER_WORDS + TEASER_WORDS
    }
    return downloadQualityLabel(
        kept.joinToString(" ").trim().trim('-', '·', '|', ' ')
    )
}

// ---- Round 102: bidi-safe meta lines ----

/**
 * One meta segment wrapped in a Unicode first-strong isolate
 * (FSI U+2068 … PDI U+2069). Joining a Persian count phrase
 * («۳ بارگیری») after a Latin size ("1.3 GB") in one string let
 * the bidi algorithm pull the count away from its word;
 * isolated, each segment keeps its internal order and the
 * segments keep theirs. First-strong (not LRI) so a Persian
 * segment («در حال بارگیری · ۳۵٪») keeps an RTL base — under an
 * LTR base the percent sign jumped to the wrong side of its
 * digits («٪۳۵», round 103) — while an English segment keeps
 * an LTR base.
 */
fun bidiIsolate(text: String): String = "\u2068$text\u2069"

/** Meta parts joined with " · ", each bidi-isolated (above). */
fun joinDownloadMetaParts(parts: List<String>): String =
    parts.filter { it.isNotBlank() }
        .joinToString(" · ") { bidiIsolate(it) }

// ---- Round 103: mixed fa/en numbers, live meta, poster tap ----

/**
 * [text] in a Unicode LTR isolate (LRI U+2066 … PDI U+2069).
 * A Latin size token dropped bare into a Persian sentence or
 * fact value was reordered by the RTL paragraph (Jason's
 * round-103 screenshot); LTR-isolated, it always reads
 * number-then-unit, left to right.
 */
fun ltrIsolate(text: String): String = "\u2066$text\u2069"

/**
 * Isolate for a size/speed token in [language]: the Persian
 * token («۵٫۸ مگابایت») is first-strong isolated so it keeps an
 * RTL base and reads number-then-unit in Persian order inside
 * any surrounding line; the English token ("5.8 MB") keeps the
 * LTR isolate above.
 */
private fun sizeTokenIsolate(text: String, language: String): String =
    if (language == "fa") bidiIsolate(text) else ltrIsolate(text)

/** One formatted size («۵٫۸ مگابایت» / "5.8 MB"), isolated. */
fun isolatedDownloadSizeText(
    sizeText: String,
    language: String
): String = sizeTokenIsolate(sizeText, language)

/**
 * Round 113, item 3 — storage-card bar: used share of the volume,
 * 0f..1f. Unknown/zero total or a free value outside the volume
 * (StatFs races, removable media) clamps instead of drawing a
 * negative or over-full bar.
 */
fun storageUsedFraction(freeBytes: Long, totalBytes: Long): Float {
    if (totalBytes <= 0L) return 0f
    val used = (totalBytes - freeBytes).coerceIn(0L, totalBytes)
    return (used.toDouble() / totalBytes.toDouble()).toFloat()
        .coerceIn(0f, 1f)
}

/** Used bytes of a volume, clamped to 0..total (see above). */
fun storageUsedBytes(freeBytes: Long, totalBytes: Long): Long =
    if (totalBytes <= 0L) 0L
    else (totalBytes - freeBytes).coerceIn(0L, totalBytes)

/**
 * Downloaded-of-total size («۵٫۸ مگابایت / ۱۶٫۶ مگابایت» /
 * "5.8 MB / 16.6 MB"), or the single downloaded size when the
 * total is unknown — the whole token isolated (see
 * [sizeTokenIsolate]) so the slash and both units keep their
 * places inside a Persian line.
 */
fun downloadSizePairText(
    downloadedSizeText: String,
    totalSizeText: String?,
    language: String
): String = sizeTokenIsolate(
    if (totalSizeText.isNullOrBlank()) {
        downloadedSizeText
    } else {
        "$downloadedSizeText / $totalSizeText"
    },
    language
)

/**
 * Download speed token: FA «۱٫۲ مگابایت بر ثانیه» (never "/s"),
 * EN "1.2 MB/s" — isolated like the size tokens above. Cards,
 * the details sheet and notifications all share this.
 */
fun downloadSpeedText(
    sizeText: String,
    language: String
): String = sizeTokenIsolate(
    if (language == "fa") "$sizeText بر ثانیه" else "$sizeText/s",
    language
)

/**
 * Percent in the app language's digits and sign («۳۵٪» /
 * "35%"), clamped to 0..100. Callers embed it in a
 * first-strong-isolated or RTL segment (see [bidiIsolate]) so
 * the sign stays after the digits in reading order.
 */
fun formatDownloadPercent(percent: Int, farsi: Boolean): String {
    val clamped = percent.coerceIn(0, 100)
    return if (farsi) {
        clamped.toString().toPersianDigits() + "٪"
    } else {
        "$clamped%"
    }
}

/** ETA as a clock: "2:30" under an hour, "1:02:30" above it. */
fun formatDownloadEtaClock(totalSeconds: Long): String {
    val seconds = totalSeconds.coerceAtLeast(0L)
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val rest = seconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(Locale.US, hours, minutes, rest)
    } else {
        "%d:%02d".format(Locale.US, minutes, rest)
    }
}

/**
 * True while a download is actually running and the engine
 * knows a speed and/or an ETA — the details sheet's live
 * speed/ETA block and the card row's second meta line show
 * exactly then (never a fake 0 speed / 0:00 ETA, never stale
 * numbers on a paused/completed download).
 */
fun downloadShowsLiveSpeedEta(item: DownloadItem): Boolean =
    item.status == DownloadStatus.DOWNLOADING &&
        ((item.speedBytesPerSecond ?: 0L) > 0L ||
            (item.etaSeconds ?: 0L) > 0L)

/**
 * The poster URL a poster tap opens fullscreen, or null when
 * the tap must fall through to the card (selection mode —
 * tapping toggles the pick — or no remote poster: the
 * fullscreen viewer downloads/shares/copies by URL, so a
 * local-only cached poster has nothing honest to open).
 */
fun downloadPosterPreviewUrl(
    posterUrl: String?,
    selectionMode: Boolean
): String? = if (selectionMode) {
    null
} else {
    posterUrl?.trim()?.takeIf { it.isNotEmpty() }
}

// ---- Round 102: open-folder targets ----

/**
 * The folder "open folder" must land in, as a path relative to
 * the primary storage root: the storage card opens
 * Download/NamaPlay itself; one download opens its
 * Movies/Series subfolder inside it (unknown type: the
 * NamaPlay root, where its file really is). Never the phone's
 * Downloads root.
 */
fun downloadFolderRelativePath(
    mediaType: String?,
    itemSpecific: Boolean
): String {
    val root = "Download/${DownloadManager.FOLDER_NAME}"
    if (!itemSpecific) return root
    val sub = downloadSubfolder(mediaType) ?: return root
    return "$root/$sub"
}

/** External-storage document id for a relative folder path. */
fun downloadFolderDocumentId(relativePath: String): String =
    "primary:${relativePath.trim('/')}"

/**
 * The parent folder of a finished file, when [outputPath] is a
 * relative path inside Download/NamaPlay (the MediaStore
 * publish form) — the folder that download's open-folder must
 * show, exactly as recorded. Null for SAF labels, absolute
 * app-folder paths and anything outside NamaPlay: the caller
 * then uses [downloadFolderRelativePath] (or the SAF tree),
 * never a guessed folder.
 */
/**
 * Round 102: when to ask for POST_NOTIFICATIONS. The download
 * engine never asked — the permission was only requested on
 * first Follow Series — so with notifications enabled in the
 * app, Android still hid every download notification for
 * anyone who had never followed a series. Ask contextually:
 * notifications on in the app, a download actually active
 * (just started / resumed), Android 13+, grant missing.
 * Never on cold start, never when the user turned download
 * notifications off in the app.
 */
fun shouldRequestDownloadNotificationPermission(
    sdkInt: Int,
    notificationsEnabledInApp: Boolean,
    permissionGranted: Boolean,
    hasActiveDownload: Boolean
): Boolean =
    sdkInt >= 33 &&
        notificationsEnabledInApp &&
        !permissionGranted &&
        hasActiveDownload

fun downloadParentRelativePath(outputPath: String?): String? {
    val path = outputPath?.trim()?.trim('/') ?: return null
    val root = "Download/${DownloadManager.FOLDER_NAME}"
    if (!path.startsWith("$root/")) return null
    val parent = path.substringBeforeLast('/', "")
    return parent.takeIf {
        it == root || it == "$root/Movies" || it == "$root/Series"
    }
}
