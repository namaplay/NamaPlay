package com.namaplay.app.downloads

import android.content.Context
import com.namaplay.app.data.model.Poster
import com.namaplay.app.data.model.Season
import com.namaplay.app.data.model.Source
import com.namaplay.app.data.repository.SearchRepository
import com.namaplay.app.data.repository.SeasonsRepository
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Round 106 (Worker C) — fresh download links.
 *
 * A favourite movie carries the sources it had when it was
 * favourited ([com.namaplay.app.data.model.FavoriteItem.sources]),
 * and opening it from Favourites hands exactly those stored links
 * to the details page. Catalogue file links rotate, so a stored
 * link can be dead (HTTP 404) long after the title itself gained
 * a working replacement. Series never had this problem: their
 * seasons/episodes are fetched fresh by id on every open.
 *
 * So the download entry probes the chosen link before it is
 * used — in-app download, browser, ADM and copy alike — and
 * only a link the server calls gone (404/410) is re-resolved
 * against the catalogue, so a fresh link from Explore pays one
 * HEAD request, never a catalogue search. A failed download
 * whose error is HTTP 404
 * re-resolves before its retry instead of hammering the same
 * dead URL. There is no single-item catalogue endpoint, so a
 * movie is re-found by searching its catalogue title and matching
 * the exact id + type (never a same-titled different title); an
 * episode is re-found in the fresh seasons by season/episode id.
 *
 * Every failure here is soft: no match, a network error or a
 * timeout returns null and the caller keeps the original link
 * and its existing behaviour. A refresh error must never break
 * the Favourites tab, navigation, or the download dialog itself.
 */

/** How long a pre-download refresh may hold the dialog. */
internal const val FreshLinkRefreshTimeoutMs = 12_000L

/**
 * True when a failed download's error is the dead-link verdict
 * (HTTP 404) rather than a transient/network failure — only
 * then does a retry re-resolve the link first. "404" must be a
 * standalone token so a byte count or an id containing it does
 * not count.
 */
internal fun isStaleDownloadLinkError(errorMessage: String?): Boolean =
    errorMessage != null &&
        // Round 110: 410 Gone is the same dead-link verdict
        // as 404 (probeSaysLinkGone already treated both);
        // a 410-failed retry kept hammering the dead URL.
        Regex("""(?<!\d)(?:404|410)(?!\d)""")
            .containsMatchIn(errorMessage)

/**
 * The resolution a quality label names ("720p", "BluRay 1080",
 * «۷۲۰» -> 720/1080), or null when it names none. Only real
 * video resolutions count, so a year or a size in the label is
 * never mistaken for the quality.
 */
internal fun qualityResolution(quality: String?): Int? {
    val label = downloadQualityLabel(quality) ?: return null
    val latin = label.map { c ->
        when (c) {
            in '۰'..'۹' -> '0' + (c - '۰')
            in '٠'..'٩' -> '0' + (c - '٠')
            else -> c
        }
    }.joinToString("")
    return Regex("""(?<!\d)(240|360|480|540|720|1080|1440|2160)(?!\d)""")
        .find(latin)?.value?.toIntOrNull()
}

/** True for a teaser/trailer label (never a real quality). */
internal fun isPreviewQuality(quality: String?): Boolean {
    val label = downloadQualityLabel(quality)?.lowercase()
        ?: return false
    return "teaser" in label || "trailer" in label ||
        "تیزر" in label || "تریلر" in label
}

/**
 * The fresh counterpart of a chosen link among [sources]: same
 * quality (the shared [normalizeDownloadQuality] identity, so
 * "1080p" == "1080P" and Persian digits fold) and, when several
 * links share that quality, the same source type when one
 * matches. A different quality is never substituted silently —
 * the user picked this quality — and blank-URL entries are not
 * links. With no quality named, a single usable link is the
 * match; several unnamed links stay ambiguous (null) unless the
 * type narrows them to one.
 */
internal fun pickFreshSource(
    sources: List<Source>,
    quality: String?,
    sourceType: String?
): Source? {
    val usable = sources.filter { it.url.isNotBlank() }
    if (usable.isEmpty()) return null
    val wantedQuality = normalizeDownloadQuality(quality)
    var sameQuality = usable.filter {
        normalizeDownloadQuality(it.quality) == wantedQuality
    }
    if (sameQuality.isEmpty()) {
        // The catalogue sometimes re-labels a quality between
        // the stored favourite link and today's search result
        // ("720p" then, "720" now — The Hunt 2012, round 106:
        // the favourite link 404s, searching the same quality
        // works). Fall back to the same resolution number,
        // never a different one, and never across the
        // teaser/trailer line: a preview is not the quality.
        val wantedResolution = qualityResolution(quality)
            ?: return null
        val wantedPreview = isPreviewQuality(quality)
        sameQuality = usable.filter {
            qualityResolution(it.quality) == wantedResolution &&
                isPreviewQuality(it.quality) == wantedPreview
        }
        if (sameQuality.isEmpty()) return null
    }
    if (sameQuality.size == 1) return sameQuality.first()
    val wantedType = sourceType?.trim().orEmpty()
    if (wantedType.isNotEmpty()) {
        sameQuality.firstOrNull {
            it.type.trim().equals(wantedType, ignoreCase = true)
        }?.let { return it }
    }
    // Several links, same quality, no type to tell them apart:
    // they are interchangeable mirrors of the picked quality, so
    // the first fresh one is the replacement.
    return if (wantedQuality.isNotEmpty()) sameQuality.first() else null
}

/**
 * The fresh link for movie [contentId] among search [posters]:
 * the exact id + movie type only, then [pickFreshSource].
 */
internal fun freshMovieSource(
    posters: List<Poster>,
    contentId: Int,
    quality: String?,
    sourceType: String?
): Source? {
    if (contentId <= 0) return null
    val poster = posters.firstOrNull {
        it.id == contentId && normalizeMediaType(it.type) == MEDIA_TYPE_MOVIE
    } ?: return null
    return pickFreshSource(poster.sources, quality, sourceType)
}

/**
 * The fresh link for one episode among freshly fetched
 * [seasons]: exact season + episode id, then [pickFreshSource].
 */
internal fun freshEpisodeSource(
    seasons: List<Season>,
    seasonId: Int?,
    episodeId: Int?,
    quality: String?,
    sourceType: String?
): Source? {
    if (seasonId == null || episodeId == null) return null
    val episode = seasons.firstOrNull { it.id == seasonId }
        ?.episodes?.firstOrNull { it.id == episodeId }
        ?: return null
    return pickFreshSource(episode.sources, quality, sourceType)
}

/**
 * True when a probe verdict means the stored link is gone and
 * must be re-resolved. Anything else (200/206 alive, 403/405
 * probe refused, 5xx, no verdict) keeps the original link: the
 * probe must never block a download it cannot prove is dead.
 */
internal fun probeSaysLinkGone(httpCode: Int?): Boolean =
    httpCode == 404 || httpCode == 410

private val probeClient = OkHttpClient.Builder()
    .connectTimeout(4, TimeUnit.SECONDS)
    .readTimeout(4, TimeUnit.SECONDS)
    .callTimeout(5, TimeUnit.SECONDS)
    .followRedirects(true)
    .build()

/**
 * HEAD [url] (a 1-byte Range GET when the server refuses HEAD),
 * returning the HTTP status or null when no verdict arrived.
 * Never throws except on caller cancellation.
 */
internal suspend fun probeDownloadLink(url: String): Int? {
    if (url.isBlank()) return null
    return withContext(Dispatchers.IO) {
        try {
            // Same UA the download engine sends, so the probe
            // verdict matches the download's own verdict.
            val userAgent = com.namaplay.app.utils.browserAppUserAgent
            probeClient.newCall(
                Request.Builder().url(url).head()
                    .header("User-Agent", userAgent).build()
            ).execute().use { response ->
                if (response.code == 405 || response.code == 501) {
                    probeClient.newCall(
                        Request.Builder().url(url)
                            .header("User-Agent", userAgent)
                            .header("Range", "bytes=0-0")
                            .build()
                    ).execute().use { it.code }
                } else {
                    response.code
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }
}

/**
 * Re-resolve the link identified by [ref] + [quality] +
 * [sourceType] against the catalogue. Null on any failure
 * (offline, search down, title gone, quality gone, timeout) —
 * the caller then keeps its original link. Cancellation of the
 * caller still cancels.
 */
internal suspend fun refreshDownloadSource(
    context: Context,
    ref: DownloadCatalogueRef?,
    quality: String?,
    sourceType: String?
): Source? {
    if (ref == null || ref.contentId <= 0) return null
    return try {
        withTimeoutOrNull(FreshLinkRefreshTimeoutMs) {
            when (normalizeMediaType(ref.mediaType)) {
                MEDIA_TYPE_MOVIE -> {
                    val title = ref.title.trim()
                    if (title.isEmpty()) {
                        null
                    } else {
                        val posters = SearchRepository(
                            context.applicationContext
                        ).search(title).posters
                        freshMovieSource(
                            posters, ref.contentId, quality, sourceType
                        )
                    }
                }
                MEDIA_TYPE_SERIES -> {
                    val seasons = SeasonsRepository(
                        context.applicationContext
                    ).getSeasons(ref.contentId)
                    freshEpisodeSource(
                        seasons, ref.seasonId, ref.episodeId,
                        quality, sourceType
                    )
                }
                else -> null
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        // Soft by design (see file header): the original link
        // and the caller's flow survive a failed refresh.
        null
    }
}

/**
 * [source] with its URL (and quality/type labels) replaced by
 * the catalogue's fresh counterpart, or [source] itself when
 * the refresh found nothing. Used by the download entry before
 * any of its actions consume the link.
 */
internal suspend fun refreshSourceBeforeDownload(
    context: Context,
    source: Source,
    ref: DownloadCatalogueRef?
): Source {
    if (ref == null) return source
    if (!probeSaysLinkGone(probeDownloadLink(source.url))) {
        return source
    }
    val fresh = refreshDownloadSource(
        context, ref, source.quality, source.type
    ) ?: return source
    return if (fresh.url.isBlank()) source else fresh
}
