package com.namaplay.app.data.model

import kotlinx.serialization.Serializable

/**
 * A live TV channel saved by the user as a favorite.
 *
 * Stored on disk (favorite_channels.json) so the channel can be played
 * again from the "Favorites" chip in the Live TV screen even if the
 * original playlist is not currently loaded.
 */
@Serializable
data class FavoriteChannel(
    val id: String,
    val name: String,
    val logo: String = "",
    val group: String = "",
    val url: String,
    val userAgent: String? = null,
    val referer: String? = null
) {
    /** Stable key used to compare channels (playlist ids are not always unique). */
    val key: String get() = "$id|$url"

    fun toTvChannel(): TvChannel = TvChannel(
        id = id,
        name = name,
        logo = logo,
        group = group,
        url = url,
        userAgent = userAgent,
        referer = referer
    )

    companion object {
        fun from(channel: TvChannel): FavoriteChannel = FavoriteChannel(
            id = channel.id,
            name = channel.name,
            logo = channel.logo,
            group = channel.group,
            url = channel.url,
            userAgent = channel.userAgent,
            referer = channel.referer
        )
    }
}

/** Stable key for a [TvChannel] matching [FavoriteChannel.key]. */
val TvChannel.favoriteKey: String get() = "$id|$url"

/**
 * Round 110 — refresh stale favourite-channel stream URLs from a
 * freshly loaded playlist, the live-TV counterpart of the
 * favourites-download stale-link refresh. A favourite stored the
 * stream URL at star time; when the playlist later moves the
 * channel to a new host/token, the favourite kept playing the
 * dead URL forever and (key = id|url) the refreshed channel no
 * longer even recognised as favourited.
 *
 * Matching is deliberately strict so a refresh can never point a
 * favourite at a different channel: the playlist must contain
 * exactly one channel with the favourite's non-blank id AND the
 * same normalised name, and no other favourite may share that
 * id. Ambiguous or unmatched favourites are returned unchanged.
 * Order and identity are preserved; only the stream fields
 * (url/userAgent/referer, plus logo/group when the playlist has
 * them) move to the fresh values.
 */
fun refreshFavoriteChannels(
    favorites: List<FavoriteChannel>,
    playlist: List<TvChannel>
): List<FavoriteChannel> {
    if (favorites.isEmpty() || playlist.isEmpty()) return favorites
    val favoriteIdCounts = favorites
        .filter { it.id.isNotBlank() }
        .groupingBy { it.id }
        .eachCount()
    val playlistById = playlist
        .filter { it.id.isNotBlank() }
        .groupBy { it.id }
    fun normalize(name: String): String =
        name.trim().lowercase().replace(Regex("\\s+"), " ")
    return favorites.map { favorite ->
        if (favorite.id.isBlank() ||
            favoriteIdCounts[favorite.id] != 1
        ) {
            return@map favorite
        }
        val candidates = playlistById[favorite.id].orEmpty()
            .filter { normalize(it.name) == normalize(favorite.name) }
        val fresh = candidates.singleOrNull() ?: return@map favorite
        if (fresh.url.isBlank() || fresh.url == favorite.url &&
            fresh.userAgent == favorite.userAgent &&
            fresh.referer == favorite.referer
        ) {
            favorite
        } else {
            favorite.copy(
                url = fresh.url,
                userAgent = fresh.userAgent,
                referer = fresh.referer,
                logo = fresh.logo.ifBlank { favorite.logo },
                group = fresh.group.ifBlank { favorite.group }
            )
        }
    }
}
