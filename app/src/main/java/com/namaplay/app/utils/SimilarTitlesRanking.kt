package com.namaplay.app.utils

import com.namaplay.app.data.model.Movie
import com.namaplay.app.data.model.Series
import com.namaplay.app.data.model.StreamingPlatforms
import com.namaplay.app.data.model.normalizeActorText
import com.namaplay.app.data.model.parseCastNames
import com.namaplay.app.data.model.parseDescriptionLanguages
import com.namaplay.app.data.model.parseDirectorNames
import com.namaplay.app.data.model.parseRuntimeMinutes
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * Similar Titles ranking for SingleMovieScreen / SingleSeriesScreen.
 *
 * Round 43 pooled every genre page (up to 5 genres × 12) and scored
 * shared-genre count + country + quality + year + type. Round 59
 * item 9 keeps that pool (the fetch is unchanged) but ranks it much
 * better with every signal the payloads already carry — no new
 * endpoint, no new network data:
 *
 *  1. Shared genres, weighted by RARITY inside the pool (IDF): a
 *     shared rare genre (Animation, Western, War in a mostly-Drama
 *     pool) says far more than a shared ubiquitous one (Drama).
 *     Weight 0.55–1.45 per genre × 10, mildly damped when the
 *     candidate carries many extra genres the source lacks.
 *     Collection ids (curated lists / award years, see
 *     COLLECTION_GENRE_IDS in GenreFilterComponents — duplicated
 *     here to keep utils free of a components dependency) are NOT
 *     genres: sharing "250 برتر" is a quality hint, not similarity,
 *     so they earn only a small capped bonus instead of a genre
 *     step. (Before round 59 a shared collection counted as a full
 *     shared genre.)
 *  2. Franchise / title kinship: shared distinctive title tokens
 *     (sequels, remakes, same series of films — "John Wick" →
 *     "John Wick: Chapter 4"), rarity-weighted inside the pool so
 *     a shared "Love" counts for little and a shared "Wick" for a
 *     lot. Up to ~7 points.
 *  3. Shared director (parsed from the کارگردان line, up to 7) and
 *     shared cast (ستارگان / بازیگران lines, 2.2 each up to 6.6).
 *     A same-director title is one of the strongest "more like
 *     this" signals the catalogue offers.
 *  4. Same network (شبکه line via [StreamingPlatforms], 1.2) —
 *     mostly series: another Netflix/HBO original feels closer
 *     than a random same-genre title.
 *  5. Country overlap (0.9), shared description language (0.7),
 *     year proximity (0.5, decaying over 25 years), candidate
 *     quality (0.6 × IMDb/10, app-rating fallback), IMDb closeness
 *     to the source (0.5), source-quality tier closeness for movies
 *     (0.3, from sources[].quality resolutions), runtime closeness
 *     for movies (0.3), same type (0.1).
 *
 * After scoring, a light diversity re-rank (greedy MMR-style)
 * penalises a candidate whose distinctive title tokens largely
 * duplicate an already-picked title, so the row is not ten
 * sequels of one franchise when other strong matches exist. The
 * first franchise entries still surface first — they are usually
 * the most similar titles of all.
 *
 * Deliberately NOT used: votes (the API sends none), `classification`
 * / `comment` (undocumented semantics), plot-text similarity (the
 * Persian plot prose is formulaic and would mostly match the
 * provider's boilerplate).
 *
 * Round 93 strengthens every signal and adds a relevance gate:
 * source-genre coverage, proportional country overlap, distinct
 * shared people, Persian-title kinship, same-decade, a real type
 * signal (movie ≠ series) and a weak-rating penalty — then
 * [isRelevant] drops weak filler outright, so the row is honest
 * short/empty instead of padded with collection-only or
 * rating-only titles from the widened pool. Same title+year+type
 * catalogue duplicates collapse to one entry.
 *
 * Ordering is deterministic: score descending, then IMDb
 * descending, then id ascending. The current item is excluded and
 * duplicate ids are dropped (first occurrence wins) inside
 * [rankSimilar]; at most [limit] (default 10) titles return.
 */
object SimilarTitlesRanking {

    /** Curated-list / award genre ids — keep in sync with
     * COLLECTION_GENRE_IDS in GenreFilterComponents.kt. */
    internal val COLLECTION_GENRE_IDS: Set<Int> = setOf(
        32, 18, 22, 25, 27, 31, 16, 49, 50,
        46, 53, 54, 56, 60, 55, 59,
        24
    )

    /** One candidate, reduced to the fields the ranking reads.
     * [title], [description] and [sourceQualities] default empty so
     * pool-less callers/tests keep the round-43 behaviour. */
    data class Candidate(
        val id: Int,
        val type: String,
        val year: Int,
        val imdb: Double,
        val rating: Double,
        val genreIds: Set<Int>,
        val countryIds: Set<Int>,
        val title: String = "",
        val faTitle: String? = null,
        val description: String = "",
        val sourceQualities: List<String> = emptyList(),
        val duration: String? = null
    )

    fun Movie.toCandidate() = Candidate(
        id = id,
        type = type,
        year = year,
        imdb = imdb,
        rating = rating,
        genreIds = genres.map { it.id }.toSet(),
        countryIds = country.map { it.id }.toSet(),
        title = title,
        faTitle = faTitle,
        description = description,
        sourceQualities = sources.map { it.quality },
        duration = duration
    )

    fun Series.toCandidate() = Candidate(
        id = id,
        type = type,
        year = year,
        imdb = imdb,
        rating = rating,
        genreIds = genres.map { it.id }.toSet(),
        countryIds = country.map { it.id }.toSet(),
        title = title,
        faTitle = faTitle,
        description = description,
        duration = duration
    )

    /** Everything known about the source item, parsed once. */
    internal class SourceProfile(
        val id: Int,
        val genreIds: Set<Int>,
        val countryIds: Set<Int>,
        val year: Int,
        val type: String,
        val imdb: Double,
        val rating: Double,
        val title: String,
        val faTitle: String? = null,
        val description: String,
        val sourceQualities: List<String>,
        val duration: String?
    ) {
        val cast: Set<String> by lazy {
            parseCastNames(description).map { normalizeActorText(it) }.toSet()
        }
        val directors: Set<String> by lazy {
            parseDirectorNames(description).map { normalizeActorText(it) }.toSet()
        }
        val networks: Set<String> by lazy {
            StreamingPlatforms.platformsIn(description)
        }
        val languages: Set<String> by lazy {
            parseDescriptionLanguages(description)
                .map { normalizeActorText(it) }.toSet()
        }
        val titleTokens: Set<String> by lazy {
            distinctiveTitleTokens(title) +
                distinctiveTitleTokens(faTitle.orEmpty())
        }
    }

    /** Number of real genres shared (collection ids excluded). */
    fun sharedGenreCount(sourceGenreIds: Set<Int>, candidate: Candidate): Int =
        (sourceGenreIds - COLLECTION_GENRE_IDS)
            .intersect(candidate.genreIds - COLLECTION_GENRE_IDS).size

    /** 1.0 when the candidate shares at least one country, else 0.0. */
    fun hasCountryOverlap(sourceCountryIds: Set<Int>, candidate: Candidate): Boolean =
        sourceCountryIds.intersect(candidate.countryIds).isNotEmpty()

    /** 0–1 quality: IMDb / 10, or the app rating × 2 / 10 when IMDb is 0. */
    fun qualityScore(candidate: Candidate): Double {
        val raw = if (candidate.imdb > 0) candidate.imdb else candidate.rating * 2.0
        return (raw / 10.0).coerceIn(0.0, 1.0)
    }

    /** 0–1 year closeness: 1 at the same year, 0 at a >= 25-year gap,
     *  0.5 when either year is unknown. */
    fun yearProximity(sourceYear: Int, candidateYear: Int): Double {
        if (sourceYear <= 0 || candidateYear <= 0) return 0.5
        val gap = abs(sourceYear - candidateYear).coerceAtMost(25)
        return 1.0 - gap / 25.0
    }

    private val TITLE_STOPWORDS = setOf(
        "the", "and", "of", "a", "an", "in", "on", "to", "for", "with",
        "part", "chapter", "episode", "season", "volume", "vol",
        "movie", "film", "series", "story", "tales", "tale",
        "return", "returns", "revenge", "rising", "origins", "origin",
        "final", "last", "new", "one", "two", "three", "four", "five",
        "ii", "iii", "iv", "vi", "vii", "viii", "ix", "x"
    )

    /**
     * Distinctive title tokens for franchise matching: normalised
     * words of length ≥ 3 that are not stopwords, sequel markers or
     * pure numbers. "John Wick: Chapter 4" → {john, wick};
     * "The Lord of the Rings: The Two Towers" → {lord, rings, towers}.
     */
    internal fun distinctiveTitleTokens(title: String): Set<String> =
        normalizeActorText(title).split(' ')
            .filter { it.length >= 3 && it !in TITLE_STOPWORDS && it.any { c -> c.isLetter() } }
            .toSet()

    /** IDF-style rarity in [0,1]: 1 when a value is unique in the
     * pool, 0 when every pool item has it. */
    private fun rarity(df: Int, poolSize: Int): Double {
        if (poolSize <= 1) return 0.5
        return (ln((poolSize + 1).toDouble() / (df + 1)) / ln(poolSize + 1.0))
            .coerceIn(0.0, 1.0)
    }

    /** Highest resolution tier in source qualities (2160/1080/720/480), 0 unknown. */
    internal fun qualityTier(qualities: List<String>): Int {
        var tier = 0
        for (q in qualities) {
            tier = max(
                tier, when {
                    "2160" in q || "4k" in q.lowercase() -> 2160
                    "1080" in q -> 1080
                    "720" in q -> 720
                    "480" in q -> 480
                    else -> 0
                }
            )
        }
        return tier
    }

    /** Round 93 — the similarity evidence behind one score, for
     * the relevance gate: a candidate must show a real signal,
     * not merely a good rating in the widened pool. */
    internal data class Evidence(
        val sharedGenres: Int,
        val sharedCollections: Int,
        val titleScore: Double,
        val sharedDirectors: Int,
        val sharedCast: Int,
        val sameNetwork: Boolean,
        val sameCountry: Boolean
    )

    /** "movie" / "serie" / "series" / "tv" → one canonical type. */
    internal fun normalizeType(type: String): String = when {
        type.contains("mov", ignoreCase = true) -> "movie"
        type.contains("ser", ignoreCase = true) ||
            type.equals("tv", ignoreCase = true) -> "series"
        else -> type.lowercase()
    }

    /**
     * Round 93 relevance gate — honest short/empty over weak
     * filler. A candidate needs at least one strong signal
     * (a shared real genre, a shared director, two shared cast,
     * franchise title kinship, or a shared collection backed by
     * network/country/cast) AND a score that is not dwarfed by
     * the best match. Collection-only, rating-only, year-only
     * and country-only titles from the widened unfiltered pool
     * no longer fill the row.
     */
    internal fun isRelevant(
        evidence: Evidence,
        score: Double,
        bestScore: Double
    ): Boolean {
        val strong = evidence.sharedGenres >= 1 ||
            evidence.sharedDirectors >= 1 ||
            evidence.sharedCast >= 2 ||
            evidence.titleScore >= 2.5 ||
            (evidence.sharedCollections >= 1 &&
                (evidence.sameNetwork || evidence.sameCountry ||
                    evidence.sharedCast >= 1))
        if (!strong) return false
        return score >= max(5.0, bestScore * 0.25)
    }

    /**
     * Pool-less score (round-43 signature): uniform genre weights,
     * no rarity/franchise pool statistics. [rankSimilar] uses the
     * full pool-aware scoring; this stays for callers/tests that
     * score one candidate in isolation.
     */
    fun score(
        sourceGenreIds: Set<Int>,
        sourceCountryIds: Set<Int>,
        sourceYear: Int,
        sourceType: String,
        candidate: Candidate
    ): Double = scoreWithEvidence(
        SourceProfile(
            id = -1, genreIds = sourceGenreIds, countryIds = sourceCountryIds,
            year = sourceYear, type = sourceType, imdb = 0.0, rating = 0.0,
            title = "", description = "", sourceQualities = emptyList(),
            duration = null
        ),
        candidate, genreWeights = null, titleTokenRarity = null
    ).first

    internal fun scoreWithEvidence(
        source: SourceProfile,
        candidate: Candidate,
        genreWeights: Map<Int, Double>?,
        titleTokenRarity: Map<String, Double>?
    ): Pair<Double, Evidence> {
        val sourceGenres = source.genreIds - COLLECTION_GENRE_IDS
        val candidateGenres = candidate.genreIds - COLLECTION_GENRE_IDS
        val sharedGenres = sourceGenres.intersect(candidateGenres)
        var genreScore = 10.0 * sharedGenres.sumOf { genreWeights?.get(it) ?: 1.0 }
        // Mild damping for candidate genres the source lacks: a
        // candidate that is also three other things is a weaker
        // match than a focused one with the same shared genres.
        val extraGenres = (candidateGenres - sourceGenres).size
        genreScore /= (1.0 + 0.12 * extraGenres)
        // Round 93: source-genre COVERAGE. Sharing both of the
        // source's two genres is a much closer match than sharing
        // one of its five; the extra-genre damping above only
        // measured candidate precision.
        if (sourceGenres.isNotEmpty() && sharedGenres.isNotEmpty()) {
            val coverage = sharedGenres.size.toDouble() / sourceGenres.size
            genreScore *= 0.75 + 0.45 * coverage
        }

        val sharedCollections = (source.genreIds intersect candidate.genreIds)
            .intersect(COLLECTION_GENRE_IDS).size
        val collectionScore = min(sharedCollections, 2) * 1.4

        // Franchise / title kinship.
        val candidateTokens = distinctiveTitleTokens(candidate.title) +
            distinctiveTitleTokens(candidate.faTitle.orEmpty())
        val sharedTokens = source.titleTokens.intersect(candidateTokens)
        val titleScore = if (sharedTokens.isEmpty()) 0.0 else {
            val raritySum = sharedTokens.sumOf {
                0.35 + 0.65 * (titleTokenRarity?.get(it) ?: 0.5)
            }
            val coverage = sharedTokens.size.toDouble() /
                max(1, min(source.titleTokens.size, candidateTokens.size))
            min(7.0, 3.2 * raritySum * (0.45 + 0.55 * coverage))
        }

        // Shared people. Round 93: distinct normalised names —
        // a description listing the same person twice (dub +
        // original lines) must not count them twice.
        val sharedDirectors = if (source.directors.isEmpty()) 0 else {
            parseDirectorNames(candidate.description)
                .map { normalizeActorText(it) }.toSet()
                .count { it in source.directors }
        }
        val directorScore = min(sharedDirectors, 2) * 5.5
        val sharedCast = if (source.cast.isEmpty()) 0 else {
            parseCastNames(candidate.description)
                .map { normalizeActorText(it) }.toSet()
                .count { it in source.cast }
        }
        val castScore = min(sharedCast, 3) * 3.4

        val sameNetwork = source.networks.isNotEmpty() &&
            StreamingPlatforms.platformsIn(candidate.description)
                .intersect(source.networks).isNotEmpty()
        val networkScore = if (sameNetwork) 1.2 else 0.0
        // Round 93: country overlap proportional to the source's
        // countries shared, not a flat binary.
        val sharedCountries = source.countryIds.intersect(candidate.countryIds)
        val countryScore = if (sharedCountries.isEmpty()) 0.0 else {
            0.7 + 0.5 * sharedCountries.size /
                max(1, source.countryIds.size)
        }
        val languageScore = if (source.languages.isNotEmpty() &&
            parseDescriptionLanguages(candidate.description)
                .any { normalizeActorText(it) in source.languages }
        ) 0.7 else 0.0

        val sourceImdb = if (source.imdb > 0) source.imdb else source.rating * 2.0
        val candidateImdb =
            if (candidate.imdb > 0) candidate.imdb else candidate.rating * 2.0
        val imdbCloseness = if (sourceImdb > 0 && candidateImdb > 0) {
            0.5 * (1.0 - min(abs(sourceImdb - candidateImdb), 5.0) / 5.0)
        } else 0.25

        val sourceTier = qualityTier(source.sourceQualities)
        val candidateTier = qualityTier(candidate.sourceQualities)
        val tierScore = if (sourceTier > 0 && candidateTier > 0) {
            val tiers = listOf(480, 720, 1080, 2160)
            val distance = abs(tiers.indexOf(sourceTier) - tiers.indexOf(candidateTier))
            0.3 * (1.0 - min(distance, 3) / 3.0)
        } else 0.0

        val sourceRuntime = parseRuntimeMinutes(source.duration)
        val candidateRuntime = parseRuntimeMinutes(candidate.duration)
        val runtimeScore = if (sourceRuntime != null && candidateRuntime != null) {
            0.3 * (1.0 - min(abs(sourceRuntime - candidateRuntime), 90) / 90.0)
        } else 0.0

        // Round 93: type is a real signal now — a series is not
        // a similar title for a movie (and vice versa), however
        // many genres they share. Unknown types stay neutral.
        val sourceType = normalizeType(source.type)
        val candidateType = normalizeType(candidate.type)
        val typeScore = when {
            sourceType.isEmpty() || candidateType.isEmpty() -> 0.0
            sourceType == candidateType -> 0.4
            else -> -8.0
        }
        // Round 93: a much weaker-rated candidate is a poorer
        // recommendation for a highly rated source.
        val ratingPenalty = if (sourceImdb >= 7.0 && candidateImdb in 0.1..5.0) {
            -min(1.5, (7.0 - candidateImdb) * 0.4)
        } else 0.0
        val sameDecade = if (source.year > 0 && candidate.year > 0 &&
            source.year / 10 == candidate.year / 10) 0.2 else 0.0

        val total = genreScore + collectionScore + titleScore +
            directorScore + castScore + networkScore + countryScore +
            languageScore +
            0.9 * qualityScore(candidate) + imdbCloseness +
            0.7 * yearProximity(source.year, candidate.year) +
            sameDecade + tierScore + runtimeScore + typeScore +
            ratingPenalty
        return total to Evidence(
            sharedGenres = sharedGenres.size,
            sharedCollections = sharedCollections,
            titleScore = titleScore,
            sharedDirectors = sharedDirectors,
            sharedCast = sharedCast,
            sameNetwork = sameNetwork,
            sameCountry = sharedCountries.isNotEmpty()
        )
    }

    /**
     * Rank [candidates] for the item described by the source fields.
     * Excludes [sourceId] and duplicate ids, sorts best-first with a
     * light diversity re-rank, and returns at most [limit] items.
     * Pure — no I/O, no Android APIs. The optional source
     * title/description/qualities enable the round-59 signals;
     * without them the ranking is genre/country/quality/year only.
     */
    fun rankSimilar(
        sourceId: Int,
        sourceGenreIds: Set<Int>,
        sourceCountryIds: Set<Int>,
        sourceYear: Int,
        sourceType: String,
        candidates: List<Candidate>,
        limit: Int = 10,
        sourceTitle: String = "",
        sourceFaTitle: String? = null,
        sourceDescription: String = "",
        sourceImdb: Double = 0.0,
        sourceRating: Double = 0.0,
        sourceQualities: List<String> = emptyList(),
        sourceDuration: String? = null
    ): List<Candidate> {
        val seen = mutableSetOf(sourceId)
        val deduped = candidates.filter { seen.add(it.id) }
        if (deduped.isEmpty() || limit <= 0) return emptyList()

        val source = SourceProfile(
            id = sourceId, genreIds = sourceGenreIds,
            countryIds = sourceCountryIds, year = sourceYear,
            type = sourceType, imdb = sourceImdb, rating = sourceRating,
            title = sourceTitle, faTitle = sourceFaTitle,
            description = sourceDescription,
            sourceQualities = sourceQualities, duration = sourceDuration
        )

        // Pool statistics for rarity weighting.
        val genreDf = HashMap<Int, Int>()
        val tokenDf = HashMap<String, Int>()
        val candidateTokens = HashMap<Int, Set<String>>()
        for (candidate in deduped) {
            for (g in candidate.genreIds - COLLECTION_GENRE_IDS) {
                genreDf[g] = (genreDf[g] ?: 0) + 1
            }
            val tokens = distinctiveTitleTokens(candidate.title) +
                distinctiveTitleTokens(candidate.faTitle.orEmpty())
            candidateTokens[candidate.id] = tokens
            for (t in tokens) tokenDf[t] = (tokenDf[t] ?: 0) + 1
        }
        val genreWeights = genreDf.mapValues { (_, df) ->
            0.55 + 0.9 * rarity(df, deduped.size)
        }
        val tokenRarity = tokenDf.mapValues { (_, df) -> rarity(df, deduped.size) }

        val scoredAll = deduped.map { candidate ->
            val (score, evidence) =
                scoreWithEvidence(source, candidate, genreWeights, tokenRarity)
            Triple(candidate, score, evidence)
        }
        // Round 93: known type mismatch never recommends, and
        // the relevance gate drops weak filler (honest short /
        // empty over irrelevant). Duplicate catalogue entries of
        // the same title+year+type (quality variants under
        // different ids) collapse to their best-scored entry.
        val bestScore = scoredAll.maxOfOrNull { it.second } ?: 0.0
        val sourceType = normalizeType(sourceType)
        val seenTitleKeys = mutableSetOf<String>()
        val scored = scoredAll
            .filter { (candidate, score, evidence) ->
                val candidateType = normalizeType(candidate.type)
                val typeOk = sourceType.isEmpty() ||
                    candidateType.isEmpty() || sourceType == candidateType
                typeOk && isRelevant(evidence, score, bestScore)
            }
            .sortedWith(
                compareByDescending<Triple<Candidate, Double, Evidence>> { it.second }
                    .thenByDescending { it.first.imdb }
                    .thenBy { it.first.id }
            )
            .filter { (candidate, _, _) ->
                val key = normalizeActorText(candidate.title)
                if (key.isEmpty()) true else {
                    seenTitleKeys.add(
                        "$key|${candidate.year}|${normalizeType(candidate.type)}"
                    )
                }
            }
            .map { it.first to it.second }

        // Diversity re-rank: greedy pick, penalising title-token
        // duplication with already-picked titles so one franchise
        // cannot fill the whole row when alternatives score close.
        val picked = mutableListOf<Candidate>()
        val remaining = scored.toMutableList()
        while (picked.size < limit && remaining.isNotEmpty()) {
            var bestIndex = 0
            var bestAdjusted = Double.NEGATIVE_INFINITY
            for ((index, entry) in remaining.withIndex()) {
                val tokens = candidateTokens[entry.first.id].orEmpty()
                // Cumulative, not max: each already-picked title
                // sharing tokens adds its penalty, so the third+
                // sequel of one franchise (title-kinship bonus up
                // to ~7) actually yields slots to strong
                // non-franchise matches instead of filling the row.
                var penalty = 0.0
                if (tokens.isNotEmpty()) {
                    for (already in picked) {
                        val other = candidateTokens[already.id].orEmpty()
                        if (other.isEmpty()) continue
                        val jaccard = tokens.intersect(other).size.toDouble() /
                            tokens.union(other).size
                        penalty += 2.4 * jaccard
                    }
                }
                val adjusted = entry.second - penalty
                if (adjusted > bestAdjusted) {
                    bestAdjusted = adjusted
                    bestIndex = index
                }
            }
            picked.add(remaining.removeAt(bestIndex).first)
        }
        return picked
    }

    /** Convenience overloads for the two details screens. */
    fun rankSimilarMovies(source: Movie, candidates: List<Movie>, limit: Int = 10): List<Movie> {
        val unique = candidates.distinctBy { it.id }
        val byId = unique.associateBy { it.id }
        return rankSimilar(
            sourceId = source.id,
            sourceGenreIds = source.genres.map { it.id }.toSet(),
            sourceCountryIds = source.country.map { it.id }.toSet(),
            sourceYear = source.year,
            sourceType = source.type,
            candidates = unique.map { it.toCandidate() },
            limit = limit,
            sourceTitle = source.title,
            sourceFaTitle = source.faTitle,
            sourceDescription = source.description,
            sourceImdb = source.imdb,
            sourceRating = source.rating,
            sourceQualities = source.sources.map { it.quality },
            sourceDuration = source.duration
        ).mapNotNull { byId[it.id] }
    }

    fun rankSimilarSeries(source: Series, candidates: List<Series>, limit: Int = 10): List<Series> {
        val unique = candidates.distinctBy { it.id }
        val byId = unique.associateBy { it.id }
        return rankSimilar(
            sourceId = source.id,
            sourceGenreIds = source.genres.map { it.id }.toSet(),
            sourceCountryIds = source.country.map { it.id }.toSet(),
            sourceYear = source.year,
            sourceType = source.type,
            candidates = unique.map { it.toCandidate() },
            limit = limit,
            sourceTitle = source.title,
            sourceFaTitle = source.faTitle,
            sourceDescription = source.description,
            sourceImdb = source.imdb,
            sourceRating = source.rating,
            sourceDuration = source.duration
        ).mapNotNull { byId[it.id] }
    }

    /**
     * Round 61, item 3 — ranking guard for the details screens.
     * The screens used to run fetch + ranking inside one catch-all
     * that mapped ANY failure to an empty list, hiding the
     * «عناوین مشابه» section as if it were deleted. The fetch is
     * failure-isolated in [SimilarTitlesPool] now; this guard does
     * the same for the ranking itself: if scoring ever throws on
     * some payload shape, the section still shows the pool in a
     * plain quality order instead of vanishing. Cancellation is
     * not a failure and always propagates.
     */
    fun rankSimilarMoviesSafely(
        source: Movie,
        candidates: List<Movie>,
        limit: Int = 10
    ): List<Movie> = try {
        rankSimilarMovies(source, candidates, limit)
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        // Round 93: even the failure fallback shows only titles
        // sharing a real genre — never rating-only filler.
        val sourceGenres = source.genres.map { it.id }.toSet()
        fallbackOrder(
            candidates.filter { sharedGenreCount(sourceGenres, it.toCandidate()) > 0 },
            source.id, limit
        ) { it.id to it.imdb }
    }

    /** Series twin of [rankSimilarMoviesSafely]. */
    fun rankSimilarSeriesSafely(
        source: Series,
        candidates: List<Series>,
        limit: Int = 10
    ): List<Series> = try {
        rankSimilarSeries(source, candidates, limit)
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        val sourceGenres = source.genres.map { it.id }.toSet()
        fallbackOrder(
            candidates.filter { sharedGenreCount(sourceGenres, it.toCandidate()) > 0 },
            source.id, limit
        ) { it.id to it.imdb }
    }

    /** Plain fallback order: deduped, source excluded, IMDb
     * descending then id ascending, capped at [limit]. */
    internal fun <T> fallbackOrder(
        candidates: List<T>,
        sourceId: Int,
        limit: Int,
        idAndImdb: (T) -> Pair<Int, Double>
    ): List<T> {
        if (limit <= 0) return emptyList()
        val seen = mutableSetOf(sourceId)
        return candidates
            .filter { seen.add(idAndImdb(it).first) }
            .sortedWith(
                compareByDescending<T> { idAndImdb(it).second }
                    .thenBy { idAndImdb(it).first }
            )
            .take(limit)
    }
}
