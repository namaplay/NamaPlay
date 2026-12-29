package com.namaplay.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class Movie(
    val id: Int,
    val type: String,
    val title: String,
    // Non-identity defaults, as FavoriteItem: a legacy
    // details-cache file missing a field (or carrying null
    // for it) decodes with the field absent instead of
    // failing the whole details screen open.
    val description: String = "",
    val year: Int = 0,
    val imdb: Double = 0.0,
    val rating: Double = 0.0,
    val duration: String? = null,
    val image: String = "",
    val cover: String = "",
    val genres: List<Genre> = emptyList(),
    val sources: List<Source> = emptyList(),
    val country: List<Country> = emptyList(),
    // Persian title parsed from the description's "نام پارسی:" line
    // (see parseFaTitle); null when the API does not supply one.
    val faTitle: String? = null
)

@Serializable
data class Genre(
    val id: Int = 0,
    val title: String = ""
)

@Serializable
data class Source(
    val id: Int = 0,
    val quality: String = "",
    val type: String = "",
    // The URL is the source's identity and stays required;
    // a stored source without one is dropped by salvage
    // instead of rendering as a dead link row.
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
    val id: Int = 0,
    val title: String = "",
    val image: String = ""
)