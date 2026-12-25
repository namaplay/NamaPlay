package com.namaplay.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class Movie(
    val id: Int,
    val type: String,
    val title: String,
    val description: String,
    val year: Int,
    val imdb: Double,
    val rating: Double,
    val duration: String?,
    val image: String,
    val cover: String,
    val genres: List<Genre>,
    val sources: List<Source>,
    val country: List<Country>,
    // Verified 2026-12-06 against live responses from the app's own API
    // (https://server-hi-speed-iran.info): no vote-count field exists in any
    // endpoint (rating/imdb only), so this is 0 and hidden in the UI; parsed
    // from votes/vote_count/imdbVotes if the API ever sends one.
    val votes: Int = 0,
    // Persian title parsed from the description's "نام پارسی:" line
    // (see parseFaTitle); null when the API does not supply one.
    val faTitle: String? = null
)

@Serializable
data class Genre(
    val id: Int,
    val title: String
)

@Serializable
data class Source(
    val id: Int,
    val quality: String,
    val type: String,
    val url: String,
    // Round 12 (optional, future-proofing): the API currently sends NO
    // file-size field for sources (verified: 885 sources sampled, 0 with
    // a size field), so this is null in practice and the UI hides it.
    // Parsed from `size` / `fileSize` if the API ever sends one, in
    // bytes; render with CacheUtils.formatSize when present.
    // Round 13: sizes ALSO come from the description's "حجم:" line (see
    // parseDescriptionQualitySizePairs) and are written here by the
    // repositories; an API-provided size still wins and is never
    // overwritten by a description-derived one.
    val size: Long? = null,
    // Round 13: upper bound of a provider-stated per-episode size range
    // ("کیفیت 480 ( 187-----211 مگابایت )"); null for a single size.
    // Rendered as a range by CacheUtils.formatSourceSize.
    val sizeMax: Long? = null,
    // Round 122: true when [size]/[sizeMax] is the series
    // description's ONE per-quality value copied onto every
    // episode (see withSeriesDescriptionSizes) — an approximate
    // size, labelled as such until the exact per-episode size
    // is probed from the file server (SourceSizeProbe). An
    // API/embedded size is the source's own and stays false.
    val sizeIsApproximate: Boolean = false
)

@Serializable
data class Country(
    val id: Int,
    val title: String,
    val image: String
)