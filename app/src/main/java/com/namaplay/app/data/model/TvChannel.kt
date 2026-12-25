package com.namaplay.app.data.model

/**
 * Represents a live TV channel parsed from an M3U playlist (iptv-org).
 *
 * @param id        Unique id of the channel (tvg-id or generated).
 * @param name      Display name of the channel.
 * @param logo      Channel logo URL (may be empty).
 * @param group     Group title from the playlist (country name or category list).
 * @param url       Stream URL (usually HLS .m3u8).
 * @param userAgent Optional custom HTTP User-Agent required by the stream.
 * @param referer   Optional HTTP Referer required by the stream.
 */
data class TvChannel(
    val id: String,
    val name: String,
    val logo: String,
    val group: String,
    val url: String,
    val userAgent: String? = null,
    val referer: String? = null
)

/**
 * Round 112: stream schemes the bundled player can actually
 * play. Only the Media3 core + DASH + HLS modules are bundled;
 * the RTSP (media3-exoplayer-rtsp) and RTMP
 * (media3-exoplayer-rtmp) modules are not in the offline
 * dependency cache, so they cannot be added and verified in
 * this round. Channels on rtmp/rtmps/rtsp (or udp/rtp) used
 * to be listed and then failed in the player; they are now
 * filtered out honestly instead of shown as playable.
 * Stored favourites are never deleted by this filter — they
 * are only hidden from the playable lists, so they return if
 * support is added later or a playlist refresh moves the
 * channel to an http(s) URL.
 */
fun isSupportedLiveStreamUrl(url: String): Boolean {
    val lower = url.trim().lowercase()
    return lower.startsWith("http://") || lower.startsWith("https://")
}

/**
 * Browsing modes for the Live TV section.
 */
enum class TvBrowseMode {
    PERSIAN,   // Default: Persian channels (languages/fas.m3u)
    COUNTRY,   // Browse by country (index.country.m3u)
    CATEGORY,  // Browse by category (index.m3u)
    FAVORITES  // User's starred channels (stored locally)
}
