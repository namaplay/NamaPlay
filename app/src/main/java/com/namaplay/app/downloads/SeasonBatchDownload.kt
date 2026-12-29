package com.namaplay.app.downloads

import com.namaplay.app.data.model.Episode
import com.namaplay.app.data.model.Source
import com.namaplay.app.utils.isNullLiteral

/**
 * Batch download of every episode of the selected
 * season/quality in NamaPlay (the selected-season button).
 * Pure planning/counting here; the screen only renders the
 * confirmation/result and calls DownloadManager per plan,
 * so concurrent limit, Wi-Fi-only gate, destination
 * folder/storage, connections and notifications all keep
 * applying exactly as for a single in-app download.
 * External download managers stay a single-episode flow —
 * a batch is never handed to them.
 */

/** One episode's chosen link for the batch. */
data class SeasonBatchPlan(
    val episode: Episode,
    val source: Source,
    /** Exact bytes of the chosen link when already known
     *  (probed, or stated exactly on the source); null when
     *  unknown or only approximate. */
    val exactBytes: Long?
)

/**
 * Plans for [episodes] (already filtered to the selected
 * season/quality): the first downloadable link of each
 * episode is the batch's link — deterministic, and the
 * exact size (when known) is that link's, so a total over
 * mirrors is still exact for what will actually download.
 * Episodes with no downloadable link (e.g. playlist-only)
 * get no plan and count as failed in the result.
 */
fun planSeasonBatch(
    episodes: List<Episode>,
    exactSizeForUrl: (String) -> Long?
): List<SeasonBatchPlan> = episodes.mapNotNull { episode ->
    val source = episode.sources.firstOrNull {
        DownloadLogic.isDownloadableUrl(it.url)
    } ?: return@mapNotNull null
    val exact = exactSizeForUrl(source.url)
        ?.takeIf { it > 0 }
        ?: source.size?.takeIf {
            it > 0 && !source.sizeIsApproximate &&
                source.sizeMax == null
        }
    SeasonBatchPlan(episode, source, exact)
}

/** Honest size summary over a batch plan. */
data class SeasonBatchSizeSummary(
    val episodeCount: Int,
    val exactKnownCount: Int,
    /** Sum of the known exact sizes (partial when
     *  [exactKnownCount] < [episodeCount]). */
    val exactKnownBytes: Long
) {
    /** The exact total, only when every size is known. */
    val exactTotalBytes: Long?
        get() = if (episodeCount > 0 &&
            exactKnownCount == episodeCount
        ) {
            exactKnownBytes
        } else {
            null
        }
}

fun seasonBatchSizeSummary(
    plans: List<SeasonBatchPlan>
): SeasonBatchSizeSummary = SeasonBatchSizeSummary(
    episodeCount = plans.size,
    exactKnownCount = plans.count { it.exactBytes != null },
    exactKnownBytes = plans.sumOf { it.exactBytes ?: 0L }
)

/**
 * The plans that will actually be queued: [plans] minus the
 * ones [isSkipped] (already downloaded/downloading at this
 * quality). Confirmation count/total must describe these
 * only — a skipped episode's size never inflates the exact
 * total, its unknown size never blocks one, and unplannable
 * episodes (no plan at all) are likewise outside both.
 * Skipped/unplannable counts are stated separately.
 */
fun seasonBatchQueuedPlans(
    plans: List<SeasonBatchPlan>,
    isSkipped: (SeasonBatchPlan) -> Boolean
): List<SeasonBatchPlan> = plans.filterNot(isSkipped)

/**
 * True when [items] already holds this episode at this
 * quality in a state that blocks re-downloading (queued,
 * downloading, paused or completed) — the same rule
 * DownloadManager's duplicate guard applies at enqueue,
 * so the confirmation's skipped count matches the result.
 * A different quality, or a failed/cancelled entry, never
 * blocks.
 */
fun seasonBatchAlreadyDownloaded(
    items: List<DownloadItem>,
    title: String,
    quality: String?,
    catalogueRef: DownloadCatalogueRef?
): Boolean {
    val wantedQuality = normalizeDownloadQuality(quality)
    val wantedTitle = normalizeDownloadSearchText(title)
    return items.any { item ->
        if (item.status != DownloadStatus.QUEUED &&
            item.status != DownloadStatus.DOWNLOADING &&
            item.status != DownloadStatus.PAUSED &&
            item.status != DownloadStatus.COMPLETED
        ) {
            return@any false
        }
        if (normalizeDownloadQuality(item.quality) != wantedQuality) {
            return@any false
        }
        val existingRef = item.catalogueRef
        if (catalogueRef != null && existingRef != null) {
            catalogueRef.mediaType == existingRef.mediaType &&
                catalogueRef.contentId == existingRef.contentId &&
                catalogueRef.seasonId == existingRef.seasonId &&
                catalogueRef.episodeId == existingRef.episodeId
        } else {
            normalizeDownloadSearchText(item.title) == wantedTitle
        }
    }
}

/** Outcome of one plan's enqueue attempt. */
enum class SeasonBatchOutcome { QUEUED, SKIPPED, FAILED }

/** Clear result counts for a finished batch. */
data class SeasonBatchResult(
    val queued: Int,
    val skipped: Int,
    val failed: Int
)

/**
 * Queues every plan through [enqueue] (DownloadManager in
 * the app) and counts the outcomes. [unplannable] episodes
 * (no downloadable link) count as failed. One plan's
 * failure never stops the rest of the batch.
 */
fun runSeasonBatch(
    plans: List<SeasonBatchPlan>,
    unplannable: Int,
    enqueue: (SeasonBatchPlan) -> SeasonBatchOutcome
): SeasonBatchResult {
    var queued = 0
    var skipped = 0
    var failed = unplannable.coerceAtLeast(0)
    for (plan in plans) {
        when (enqueue(plan)) {
            SeasonBatchOutcome.QUEUED -> queued++
            SeasonBatchOutcome.SKIPPED -> skipped++
            SeasonBatchOutcome.FAILED -> failed++
        }
    }
    return SeasonBatchResult(queued, skipped, failed)
}

/**
 * Downloads-list title for an episode — series, season and
 * episode joined, skipping blank / literal-"null" parts so
 * the row never reads "Series · null". Shared by the
 * single-episode and batch flows so duplicate detection
 * sees identical titles.
 */
fun episodeDownloadTitle(
    seriesTitle: String,
    seasonTitle: String,
    episodeTitle: String
): String = listOf(seriesTitle, seasonTitle, episodeTitle)
    .map { it.trim() }
    .filter { it.isNotEmpty() && !it.isNullLiteral() }
    .joinToString(" · ")
