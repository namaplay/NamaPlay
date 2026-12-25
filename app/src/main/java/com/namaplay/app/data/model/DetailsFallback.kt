package com.namaplay.app.data.model

/**
 * Round 113, item 1 — Continue Watching / Last Watched (and every
 * other id-only entry: downloads "view details", followed series,
 * notification deep links) navigated to `single_movie/{id}` /
 * `single_series/{id}` without publishing the title first, while the
 * details screens only read the bounded details cache/file (newest
 * ~20 per type, pruned) plus, for series, the followed record. Once
 * that file was pruned — or the title only ever existed in playback
 * history / a restored backup — the tap landed on "movie/series not
 * found" even though the card itself carried the title, poster and
 * (for a movie) the played link.
 *
 * The general fix lives in the details screens, not at each tap
 * site: cache/file first, then the richest local record that knows
 * the id (favourite, then playback history, then followed series),
 * shown immediately as a stub, and a catalogue search by title that
 * replaces the stub with the full record (sources, description,
 * genres) and re-seeds the details cache when it finds the same id.
 * These are the pure pieces of that chain.
 */

/** Catalogue type equivalence: series arrive as "serie" or "series". */
fun detailsTypeMatches(catalogueType: String, wantedType: String): Boolean {
    fun normalise(type: String): String = when (type.trim().lowercase()) {
        "serie", "series" -> "series"
        else -> type.trim().lowercase()
    }
    return normalise(catalogueType) == normalise(wantedType)
}

/** The search hit that IS this title (same id, same kind), if any. */
fun matchDetailsPoster(
    posters: List<Poster>,
    contentId: Int,
    type: String
): Poster? = posters.firstOrNull {
    it.id == contentId && detailsTypeMatches(it.type, type)
}

/**
 * Titles worth searching for, best first: the original title, then
 * the Persian one. Blank / literal-"null" titles are skipped, and a
 * duplicate (faTitle == title) is searched once.
 */
fun detailsSearchQueries(title: String?, faTitle: String?): List<String> =
    listOfNotNull(title, faTitle)
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
        .distinctBy { it.lowercase() }

/**
 * A details page built from a playback record alone. The played
 * source is kept (when it has a real URL) so play/download still
 * work offline; everything the record never carried (description,
 * year, genres) stays honestly empty until the catalogue refresh
 * replaces this stub — see [isDetailsStub].
 */
fun PlaybackRecord.toMovieStub(): Movie = Movie(
    id = contentId,
    type = "movie",
    title = title,
    description = "",
    year = 0,
    imdb = 0.0,
    rating = 0.0,
    duration = null,
    image = image,
    cover = image,
    genres = emptyList(),
    sources = if (url.isNotBlank()) {
        listOf(
            Source(
                id = 0,
                quality = quality,
                type = sourceType.orEmpty(),
                url = url
            )
        )
    } else {
        emptyList()
    },
    country = countries,
    faTitle = faTitle
)

/** Series twin of [toMovieStub]; episodes load by id regardless. */
fun PlaybackRecord.toSeriesStub(): Series = Series(
    id = contentId,
    type = "series",
    title = title,
    description = "",
    year = 0,
    imdb = 0.0,
    rating = 0.0,
    duration = null,
    image = image,
    cover = image,
    genres = emptyList(),
    country = countries,
    faTitle = faTitle
)

/** Favourite → full movie details (the favourite carries sources). */
fun FavoriteItem.toMovieDetails(): Movie = Movie(
    id = id,
    type = type,
    title = title,
    description = description,
    year = year,
    imdb = imdb,
    rating = rating,
    duration = duration,
    image = image,
    cover = cover,
    genres = genres,
    sources = sources,
    country = country,
    faTitle = faTitle
)

/**
 * True when this record is only a stub (no description, no year,
 * no genres — nothing a real catalogue record looks like), so the
 * details screen should still try the catalogue refresh. A real
 * record that merely lacks a description keeps its year/genres and
 * is not re-searched on every open.
 */
fun Movie.isDetailsStub(): Boolean =
    description.isBlank() && year <= 0 && genres.isEmpty()

fun Series.isDetailsStub(): Boolean =
    description.isBlank() && year <= 0 && genres.isEmpty()
