package com.namaplay.app.data.model

/**
 * Round 79, item 7 — one Continue Watching / Last Watched card per
 * series, however many episodes of it are in the history.
 *
 * Round 80, items 1/2/5 — the standard logic on top of that:
 * consolidation is still presentation-only, applied on read; the
 * stored history keeps every episode record (per-episode progress
 * on the episode sheet, backups and started marks are untouched),
 * so no data is lost and old backups stay compatible.
 *
 * - Resume point ([ConsolidatedPlayback.representative]): the most
 *   recently active UNFINISHED episode when the series has any,
 *   otherwise the most recently active finished one (پخش دوباره
 *   replays it from the start — the player already does that for
 *   finished records). The next unwatched episode's stream is not
 *   in the history data, so it is never invented here.
 * - Finished episodes stay visible: a title with any finished
 *   episode also appears in تمام‌شده (see [splitHistorySections]),
 *   even while another episode is unfinished. Before round 80 the
 *   single representative decided the section, so finished
 *   episodes of a partly-watched series were nowhere in
 *   آخرین تماشاها (Jason's Dexter case: ep1+ep3 at 100%, ep2 at
 *   57% — only the ep2 card existed).
 * - Delete is per-episode choice (checkbox dialog over
 *   [ConsolidatedPlayback.episodesSorted]); deleting a subset
 *   keeps the rest. Nothing leaves the history except by the
 *   user's own delete / clear-all.
 *
 * Cards are ordered by their section entry's
 * [PlaybackRecord.updatedAt] so the date printed on the card stays
 * monotonic down the list. Ties break deterministically on
 * season/episode id.
 *
 * Round 82, items 8/9 — delete preselection follows the section
 * the card was opened from ([preselectedDeleteKeys]), and a movie
 * plus its trailer form one group of two records (distinct keys,
 * see PlaybackKey.trailer). State matrix for that group, exactly
 * like a two-episode series: both unfinished -> one ناتمام/CW
 * card; both finished -> one تمام‌شده card; one of each -> one
 * card in each section; trailer only -> its own card, labelled
 * تیزر. The delete dialog lists both records with checkboxes
 * (فیلم / تیزر) whenever both exist, so neither record is ever
 * invisible or deleted only as a side effect of the other.
 */
data class ConsolidatedPlayback(
    /** The episode the resume card shows and plays. */
    val representative: PlaybackRecord,
    /** Every record behind the card, representative first. */
    val episodes: List<PlaybackRecord>
) {
    /** Stable list/focus identity: one per series, survives the
     * representative episode changing after playback or removal. */
    val groupKey: String get() = playbackGroupKey(representative)

    val episodeCount: Int get() = episodes.size

    /** Every episode in season/episode order — the delete-choice
     * list and the finished-episodes line read from this. */
    val episodesSorted: List<PlaybackRecord>
        get() = episodes.sortedWith(
            compareBy<PlaybackRecord> { it.seasonId ?: 0 }
                .thenBy { it.episodeId ?: 0 }
                // Movie before its trailer in the delete list.
                .thenBy { it.isTrailer }
                .thenBy { it.updatedAt }
        )

    val unfinishedEpisodes: List<PlaybackRecord>
        get() = episodesSorted.filterNot { it.isFinished }

    val finishedEpisodes: List<PlaybackRecord>
        get() = episodesSorted.filter { it.isFinished }

    val hasUnfinished: Boolean get() = episodes.any { !it.isFinished }
    val hasFinished: Boolean get() = episodes.any { it.isFinished }

    /** True only when every episode is finished (the representative
     * is unfinished whenever any episode is, so this matches the
     * round-79 meaning). */
    val isFinished: Boolean get() = !hasUnfinished

    /** Most recently active finished episode — the تمام‌شده card's
     * entry (shown + replayed), or null when none is finished. */
    val finishedEntry: PlaybackRecord?
        get() = episodes.filter { it.isFinished }.maxWithOrNull(playbackActivityOrder)
            ?.withGroupFaTitle(episodes)
}

/** Most-recent-activity order with a deterministic tie-break. */
internal val playbackActivityOrder: Comparator<PlaybackRecord> =
    compareBy<PlaybackRecord> { it.updatedAt }
        .thenBy { it.seasonId ?: 0 }
        .thenBy { it.episodeId ?: 0 }

/** Series group by catalogue id; a movie is its own group. */
fun playbackGroupKey(entry: PlaybackRecord): String =
    if (entry.type == "series") "series-${entry.contentId}"
    else "${entry.type}-${entry.contentId}-${entry.seasonId}-${entry.episodeId}"

fun consolidatePlaybackHistory(records: List<PlaybackRecord>): List<ConsolidatedPlayback> {
    if (records.isEmpty()) return emptyList()
    val byGroup = LinkedHashMap<String, MutableList<PlaybackRecord>>()
    for (record in records) {
        byGroup.getOrPut(playbackGroupKey(record)) { mutableListOf() }.add(record)
    }
    return byGroup.values
        .map { group ->
            val representative = group
                .filterNot { it.isFinished }
                .ifEmpty { group }
                .maxWithOrNull(playbackActivityOrder)!!
            // Round 94 (item 2): the card shows the representative,
            // whose own record may predate faTitle while another
            // episode of the same series carries it — the Persian
            // title belongs to the series, not the episode record.
            val shown = representative.withGroupFaTitle(group)
            ConsolidatedPlayback(
                representative = shown,
                episodes = listOf(shown) + group.filterNot { it.key == representative.key }
            )
        }
        .sortedByDescending { it.representative.updatedAt }
}

/**
 * Round 80, item 2/5 — آخرین تماشاها sections. ناتمام: titles with
 * at least one unfinished episode (resume card, newest resume
 * activity first). تمام‌شده: titles with at least one finished
 * episode (finished card, newest finished activity first) — a
 * partly-watched series appears once in each section with
 * different content, so its finished episodes never vanish and
 * neither section ever holds a duplicate title. A fully finished
 * title appears only in تمام‌شده; a title with nothing finished
 * only in ناتمام.
 */
fun splitHistorySections(
    groups: List<ConsolidatedPlayback>
): Pair<List<ConsolidatedPlayback>, List<ConsolidatedPlayback>> {
    val unfinished = groups.filter { it.hasUnfinished }
        .sortedByDescending { it.representative.updatedAt }
    val finished = groups.filter { it.hasFinished }
        .sortedByDescending { it.finishedEntry?.updatedAt ?: Long.MIN_VALUE }
    return unfinished to finished
}

/**
 * Round 80, item 5 — Home Continue Watching eligibility: started
 * (position > 0), unfinished resume point, one card per title.
 * Consolidation runs over ALL records of the type first, so the
 * card still knows its finished episodes (the delete-choice dialog
 * lists them; before round 80 they were filtered out first and
 * could neither be seen nor chosen there).
 */
fun continueWatchingGroups(
    records: List<PlaybackRecord>,
    type: String
): List<ConsolidatedPlayback> =
    consolidatePlaybackHistory(records.filter { it.type == type })
        .filter { group -> group.unfinishedEpisodes.any { it.positionMs > 0L } }

/** Which section a delete was opened from (round 82, item 8). */
enum class PlaybackDeleteOrigin { UNFINISHED, FINISHED }

/**
 * Round 82, item 8 — the delete dialog's initial ticks: opened
 * from ادامه تماشا / ناتمام only the unfinished records start
 * ticked, from تمام‌شده only the finished ones, so confirming
 * straight away clears exactly what that section showed and
 * never silently takes the other state with it. The user can
 * still tick/untick any record before confirming. A section
 * card always holds at least one record of its own state, so
 * the preselection is never empty in practice.
 */
fun preselectedDeleteKeys(
    records: List<PlaybackRecord>,
    origin: PlaybackDeleteOrigin
): Set<PlaybackKey> = records
    .filter { it.isFinished == (origin == PlaybackDeleteOrigin.FINISHED) }
    .map { it.key }
    .toSet()

/**
 * Fill a record's missing Persian title, year and countries
 * from any sibling record of the same title; never overwrite
 * its own. The representative episode may predate year
 * capture while a later episode of the same series carries
 * it — the year belongs to the series, not the episode
 * record, and the card must show it beside the country
 * without replaying the representative.
 */
internal fun PlaybackRecord.withGroupFaTitle(group: List<PlaybackRecord>): PlaybackRecord =
    copy(
        faTitle = faTitle ?: group.firstNotNullOfOrNull { it.faTitle },
        year = year.takeIf { it > 0 }
            ?: group.firstOrNull { it.year > 0 }?.year ?: 0,
        countries = countries.ifEmpty {
            group.firstOrNull { it.countries.isNotEmpty() }
                ?.countries ?: emptyList()
        }
    )
