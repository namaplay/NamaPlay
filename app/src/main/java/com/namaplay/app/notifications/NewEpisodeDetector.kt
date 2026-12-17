package com.namaplay.app.notifications

import com.namaplay.app.utils.cachedRegex

import com.namaplay.app.data.model.Season
import com.namaplay.app.data.repository.countLogicalSeasonsAndEpisodes
import com.namaplay.app.data.repository.isTeaserEpisode
import com.namaplay.app.data.repository.parseLogicalSeasonNumber

/**
 * Round 48 (item 5) — pure new-episode detection. No Android, no I/O:
 * the worker fetches seasons, this object decides what changed, so the
 * whole contract is unit-testable (NewEpisodeDetectorTest).
 *
 * Counting reuses the catalogue's logical counting
 * ([countLogicalSeasonsAndEpisodes]): the API returns one season object
 * per quality/dub variant of the same logical season, so a raw
 * `sumOf { episodes.size }` would double-count and a newly added 1080
 * track of an old season would look like new episodes. Logical
 * counting de-duplicates by (logical season, episode number) and
 * excludes teasers, so only genuinely new episodes raise the total.
 */
object NewEpisodeDetector {

    /** What the catalogue currently holds for one series. */
    data class EpisodeSnapshot(
        val totalEpisodes: Int,
        val latestSeason: Int?,
        val latestEpisode: Int?
    )

    sealed interface Result {
        /** No baseline yet: store [snapshot], never notify. */
        data class Baseline(val snapshot: EpisodeSnapshot) : Result

        /** [newCount] episodes appeared since the baseline. */
        data class NewEpisodes(val newCount: Int, val snapshot: EpisodeSnapshot) : Result

        /** Same total as the baseline. */
        data class NoChange(val snapshot: EpisodeSnapshot) : Result

        /**
         * Fewer episodes than the baseline (provider removed episodes /
         * re-cut a season). Never notify; silently re-baseline to the
         * smaller total so a later re-add is not reported as new twice
         * over — the next genuine increase is measured from here.
         */
        data class Decreased(val snapshot: EpisodeSnapshot) : Result

        /**
         * The catalogue returned no real episodes at all while a
         * baseline exists (series removed, or a transient empty
         * response). Keep the old baseline untouched: if the series
         * comes back, its episodes must not all look new.
         */
        data object Unavailable : Result
    }

    fun snapshotOf(seasons: List<Season>): EpisodeSnapshot {
        val (_, total) = countLogicalSeasonsAndEpisodes(seasons)
        // Latest (logical season, episode) pair, for the notification
        // text ("season 2, episode 5"). Unparseable season titles fall
        // back to no season number rather than guessing from raw ids.
        var latestSeason: Int? = null
        var latestEpisode: Int? = null
        for (season in seasons) {
            val seasonNumber = parseLogicalSeasonNumber(season.title) ?: continue
            for (episode in season.episodes) {
                if (isTeaserEpisode(episode.title)) continue
                val episodeNumber = episodeNumberOf(episode.title) ?: continue
                val better = latestSeason == null ||
                    seasonNumber > latestSeason!! ||
                    (seasonNumber == latestSeason && episodeNumber > (latestEpisode ?: 0))
                if (better) {
                    latestSeason = seasonNumber
                    latestEpisode = episodeNumber
                }
            }
        }
        return EpisodeSnapshot(total, latestSeason, latestEpisode)
    }

    fun evaluate(previousTotal: Int?, current: EpisodeSnapshot): Result = when {
        previousTotal == null -> Result.Baseline(current)
        current.totalEpisodes == 0 && previousTotal > 0 -> Result.Unavailable
        current.totalEpisodes > previousTotal ->
            Result.NewEpisodes(current.totalEpisodes - previousTotal, current)
        current.totalEpisodes < previousTotal -> Result.Decreased(current)
        else -> Result.NoChange(current)
    }

    /** Episode number from a title ("قسمت 12", "S01E12"); null when unnumbered. */
    internal fun episodeNumberOf(title: String): Int? {
        val digits = cachedRegex("""(?i)s[0-9۰-۹٠-٩]+e([0-9۰-۹٠-٩]+)""").find(title)?.groupValues?.get(1)
            ?: cachedRegex("""قسمت\s*[:#-]?[ ]*([0-9۰-۹٠-٩]+)""").find(title)?.groupValues?.get(1)
            // Round 85 debug: word-boundary the Latin forms — the
            // bare "ep" matched inside "Step 12" / "Deep 2" and
            // invented an episode number for unnumbered titles.
            ?: cachedRegex("""(?i)(?:^|[\s._-])(?:episode|ep)\s*[:#-]?[ ]*([0-9۰-۹٠-٩]+)""").find(title)?.groupValues?.get(1)
            ?: return null
        return digits.map { Character.digit(it, 10) }.joinToString("").toIntOrNull()
    }
}
