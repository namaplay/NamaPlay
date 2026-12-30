package com.namaplay.app.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.PlayArrow
import com.namaplay.app.downloads.DownloadCatalogueRef
import com.namaplay.app.downloads.MEDIA_TYPE_MOVIE
import com.namaplay.app.ui.theme.GlassAlertDialog as AlertDialog
import androidx.compose.material3.Button
import com.namaplay.app.ui.theme.GlassCard as Card
import com.namaplay.app.ui.theme.DialogShape
import com.namaplay.app.ui.theme.PillShape
import com.namaplay.app.ui.theme.NamaMotion
import com.namaplay.app.ui.theme.LocalVisualStyle
import com.namaplay.app.ui.theme.VisualStyle
import com.namaplay.app.ui.theme.glassBorder
import com.namaplay.app.ui.theme.glassFill
import com.namaplay.app.ui.theme.rememberReducedMotion
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.namaplay.app.R
import com.namaplay.app.navigation.AppScreens
import com.namaplay.app.navigation.personResultsRoute
import com.namaplay.app.navigation.bottomBarClearance
import com.namaplay.app.navigation.LocalTvFocusEntry
import com.namaplay.app.navigation.LocalTvFocusRegistry
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.navigation.tvDialogInitialFocus
import com.namaplay.app.VideoPlayerActivity
import com.namaplay.app.components.horizontalScrollEdgeFade
import com.namaplay.app.components.CompactPosterCard
import com.namaplay.app.components.DetailsBackdrop
import com.namaplay.app.components.currentDetailsBackdropSpec
import com.namaplay.app.components.DetailsMetaBar
import com.namaplay.app.components.DetailsMetaKind
import com.namaplay.app.components.DetailsMetaSegmentData
import com.namaplay.app.components.DetailsPosterShape
import com.namaplay.app.components.detailsGlassDisc
import com.namaplay.app.components.detailsPosterFrame
import com.namaplay.app.components.DetailsCountryFlags
import com.namaplay.app.components.PosterRowCardWidthPhone
import com.namaplay.app.components.PosterRowCardWidthTv
import com.namaplay.app.components.FullscreenImageViewer
import com.namaplay.app.components.PlaylistChooserDialog
import com.namaplay.app.components.PosterFavoriteDialogs
import com.namaplay.app.components.rememberPosterFavorites
import com.namaplay.app.components.SourceDownloadOptions
import com.namaplay.app.components.DescriptionDetailsSection
import com.namaplay.app.components.DetailsChipSurface
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.data.model.FavoriteItem
import com.namaplay.app.data.model.MediaSourceSelection
import com.namaplay.app.data.model.MovieSourceGroups
import com.namaplay.app.data.model.Movie
import com.namaplay.app.data.model.Source
import com.namaplay.app.utils.formatRatingOutOf10
import com.namaplay.app.utils.CardDisplaySettings
import com.namaplay.app.utils.SectionVisibilitySettings
import com.namaplay.app.utils.CacheUtils
import com.namaplay.app.utils.formatLocalizedSizeText
import com.namaplay.app.utils.joinBidiMetadataSegments
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.DownloadUtils
import com.namaplay.app.utils.SimilarTitlesPool
import com.namaplay.app.utils.SimilarTitlesRanking
import com.namaplay.app.data.repository.CountryNames
import com.namaplay.app.data.repository.GenreTranslations
import com.namaplay.app.data.repository.GenreRepository
import com.namaplay.app.components.descriptionGenreTitles
import com.namaplay.app.components.genreTitleKey
import com.namaplay.app.data.model.Genre
import com.namaplay.app.data.model.PlaybackMetadataHint
import com.namaplay.app.data.model.detailsSearchQueries
import com.namaplay.app.data.model.detailsTypeMatches
import com.namaplay.app.data.model.downloadMovieStub
import com.namaplay.app.data.model.healFavoriteDetails
import com.namaplay.app.data.model.healedWithDetails
import com.namaplay.app.data.model.isDetailsStub
import com.namaplay.app.data.model.matchDetailsPoster
import com.namaplay.app.data.model.mergedWithDetails
import com.namaplay.app.data.model.toMovieDetails
import com.namaplay.app.data.model.toMovieStub
import com.namaplay.app.downloads.DownloadManager
import com.namaplay.app.data.repository.MovieRepository
import com.namaplay.app.data.repository.SearchRepository
import com.namaplay.app.data.repository.embeddedQualitySizePairs
import com.namaplay.app.data.repository.exactProbedQualitySizePairs
import com.namaplay.app.utils.SourceSizeProbe
import com.namaplay.app.data.repository.formatFromSources
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.utils.TitleLanguage
import com.namaplay.app.data.model.isTrailerQuality
import com.namaplay.app.utils.formatDurationText
import com.namaplay.app.utils.rememberMovieDurationMs
import com.namaplay.app.utils.rememberSourceDurationMs
import com.namaplay.app.utils.formatProbedDurationMs
import com.namaplay.app.utils.resolveDurationText
import com.namaplay.app.utils.appendSourceFormat
import com.namaplay.app.utils.formatSourceQualityLabel
import com.namaplay.app.utils.rememberTeaserVideoDimensions
import com.namaplay.app.utils.rememberExactSourceSize
import com.namaplay.app.utils.shouldProbeExactSize
import com.namaplay.app.utils.formatYear
import com.namaplay.app.utils.localizeDigits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.VideoLibrary
import com.namaplay.app.components.SectionHeading
import com.namaplay.app.components.genreChipIcon
import com.namaplay.app.components.DialogTitle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SingleMovieScreen(
    movieId: Int,
    navController: NavController
) {
    // Round 60, item 5: content on the first frame. A card tap
    // publishes the movie to StorageUtils' in-memory cache before
    // navigating, so peek it synchronously here (memory only, no
    // disk) and the enter transition slides in the real page
    // instead of a loading box that popped into content mid-slide.
    // A cache miss (deep link, process death) loads the file on IO
    // — never synchronously on the main thread inside the
    // transition, as before — and crossfades in below.
    var movie by remember(movieId) {
        mutableStateOf(StorageUtils.peekCachedMovie(movieId))
    }
    var isLoading by remember(movieId) { mutableStateOf(movie == null) }
    val context = LocalContext.current

    LaunchedEffect(movieId) {
        // Id-only entries (Continue Watching / Last Watched poster
        // tap, downloads, deep links) publish nothing before
        // navigating, and the details cache/file is bounded (~20,
        // pruned) — a pruned or backup-restored title landed on
        // "movie not found" while its card knew the
        // title/poster/link. Fall back generally: merge every
        // local record that knows the id (file, favourite,
        // playback stub, a download's catalogue identity)
        // richest-first and show it at once, then — whenever it
        // is still incomplete (no description/genres/sources,
        // e.g. a backup-restored Continue Watching stub carrying
        // only title/year/country/played link) — a catalogue
        // search by title merges the full record in without
        // losing the local link, re-seeds the cache and heals
        // the bookmark/history metadata. Offline the local
        // record stays. Only a title unknown everywhere (and
        // not findable in the catalogue) is "not found".
        // A complete record published by a catalogue card tap
        // needs no local merge and no refresh.
        var loaded = movie?.takeIf { !it.isDetailsStub() }
            ?: withContext(Dispatchers.IO) {
                val candidates = listOfNotNull(
                    movie ?: StorageUtils.loadMovieFromFile(context, movieId),
                    StorageUtils.loadAllFavorites(context)
                        .firstOrNull {
                            it.id == movieId &&
                                detailsTypeMatches(it.type, "movie")
                        }
                        ?.toMovieDetails(),
                    StorageUtils.loadPlaybackHistory(context)
                        .filter { it.type == "movie" && it.contentId == movieId }
                        .maxByOrNull { it.updatedAt }
                        ?.toMovieStub(),
                    DownloadManager.recordsSnapshot()
                        .firstOrNull { record ->
                            record.catalogueRef?.let { ref ->
                                ref.mediaType == MEDIA_TYPE_MOVIE &&
                                    ref.contentId == movieId
                            } == true
                        }
                        ?.let { record ->
                            val ref = record.catalogueRef!!
                            downloadMovieStub(
                                contentId = movieId,
                                title = ref.title,
                                faTitle = ref.faTitle,
                                image = record.posterUrl.orEmpty(),
                                url = record.url,
                                quality = record.quality.orEmpty(),
                                sourceType = record.sourceType
                            )
                        }
                )
                // Fold lowest-priority first: in mergedWithDetails
                // the incoming record wins scalars, so the file /
                // published record (first candidate) wins last,
                // while every side's unique links/description stay.
                candidates.asReversed().reduceOrNull { merged, next ->
                    merged.mergedWithDetails(next)
                }
            }
        if (loaded != null) {
            movie = loaded
            isLoading = false
        }
        if (loaded == null || loaded.isDetailsStub()) {
            val queries = detailsSearchQueries(loaded?.title, loaded?.faTitle)
            // No local record at all means no title to search by;
            // that stays the honest not-found below.
            for (query in queries) {
                val found = try {
                    matchDetailsPoster(
                        SearchRepository(context).search(query).posters,
                        movieId, "movie"
                    )?.toMovie()
                } catch (_: Exception) {
                    null // Offline / server down: keep the stub.
                }
                if (found != null) {
                    val merged = loaded?.mergedWithDetails(found) ?: found
                    withContext(Dispatchers.IO) {
                        StorageUtils.saveMovieToFile(context, merged)
                        // Heal the bookmark/history metadata in
                        // place: order, pin, addedAt, progress
                        // and downloads are never touched.
                        val favorites =
                            StorageUtils.loadAllFavorites(context)
                        val bookmark = favorites.firstOrNull {
                            it.id == movieId &&
                                detailsTypeMatches(it.type, "movie")
                        }
                        if (bookmark != null) {
                            val healed = healFavoriteDetails(
                                favorites,
                                bookmark.healedWithDetails(merged)
                            )
                            if (healed !== favorites) {
                                StorageUtils.saveAllFavorites(
                                    context, healed
                                )
                            }
                        }
                        StorageUtils.applyPlaybackMetadataHints(
                            context,
                            listOf(
                                PlaybackMetadataHint(
                                    type = "movie",
                                    contentId = movieId,
                                    faTitle = merged.faTitle,
                                    year = merged.year,
                                    countries = merged.country
                                )
                            )
                        )
                    }
                    loaded = merged
                    movie = merged
                    break
                }
            }
        }
        isLoading = false
    }
    // The loading back button is replaced with a new one when the file arrives.
    // Re-attach the remembered focus after that replacement on TV.
    val focusRegistry = LocalTvFocusRegistry.current
    val focusEntry = LocalTvFocusEntry.current
    LaunchedEffect(movie?.id, focusEntry) {
        if (movie != null && DeviceUtils.isTv(context)) {
            withFrameNanos { }
            focusRegistry?.restore(focusEntry)
        }
    }

    // Directly render content without Scaffold since it's already in MainScreen's Scaffold.
    // Round 60, item 5: crossfade loading → content (cache-miss
    // path only; a cache hit starts on content, so no fade runs).
    val reducedMotion = rememberReducedMotion()
    Crossfade(
        targetState = movie,
        // Round 63: critically-damped spring crossfade;
        // duration 0 = snap under reduced motion.
        animationSpec = NamaMotion.enter(
            duration = if (reducedMotion) 0 else NamaMotion.Standard),
        label = "movie-details-load"
    ) { loadedMovie ->
    if (loadedMovie != null) {
        MovieDetailsContent(
            movie = loadedMovie,
            navController = navController,
            onBackClick = { navController.popBackStack() },
            onPlayClick = { source ->
                // Launch video player activity
                VideoPlayerActivity.start(
                    context, source.url, source.type,
                    movieId = loadedMovie.id, title = loadedMovie.title,
                    image = loadedMovie.image,
                    quality = source.quality, faTitle = loadedMovie.faTitle,
                    countries = loadedMovie.country, year = loadedMovie.year
                )
            },
            // Remove any padding from parent Scaffold to use full screen
            modifier = Modifier.fillMaxSize()
        )
    } else {
        // Show loading or error state
        Box(
            modifier = Modifier
                .fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                IconButton(onClick = { navController.popBackStack() },
                    modifier = Modifier.tvFocusItem("movie-back", initial = true)
                        .tvFocusBorder(CircleShape)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back)
                    )
                }
                Text(
                    text = stringResource(if (isLoading) R.string.loading_movies else R.string.movie_not_found),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 16.dp)
                )
            }
        }
    }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
fun MovieDetailsContent(
    movie: Movie,
    onBackClick: () -> Unit,
    onPlayClick: (Source) -> Unit,
    modifier: Modifier = Modifier,
    navController: NavController? = null
) {
    val context = LocalContext.current
    var selectedSource by remember(movie.id) { mutableStateOf<Source?>(null) }
    var showSourceDialog by remember(movie.id) { mutableStateOf(false) }
    var downloadSource by remember(movie.id) { mutableStateOf<Source?>(null) }
    var downloadSources by remember(movie.id) { mutableStateOf<List<Source>>(emptyList()) }

    // The watch/download links live in a bottom sheet opened
    // from the two action buttons above Genres (phone/tablet).
    // TV keeps the inline section — a bottom sheet has no
    // D-pad focus model (same reason GenreSelector keeps the
    // dropdown on TV).
    var linksSheetMode by remember(movie.id) { mutableStateOf<LinksSheetMode?>(null) }
    // Latest non-trailer playback record of this movie, for the
    // watched percent / finished line in the links sheet (and the
    // TV inline section) — episodes already show theirs per row.
    // Reloaded whenever the sheet opens, so returning from the
    // player shows the fresh position.
    var movieHistory by remember(movie.id) {
        mutableStateOf<com.namaplay.app.data.model.PlaybackRecord?>(null)
    }
    // The teaser's own record, for the watched line inside
    // the teaser card (separate key).
    var trailerHistory by remember(movie.id) {
        mutableStateOf<com.namaplay.app.data.model.PlaybackRecord?>(null)
    }
    var historyLoaded by remember(movie.id) { mutableStateOf(false) }
    LaunchedEffect(movie.id, linksSheetMode) {
        val records = withContext(Dispatchers.IO) {
            StorageUtils.loadPlaybackHistory(context)
                .filter { it.type == "movie" && it.contentId == movie.id }
        }
        movieHistory = records.filter { !it.isTrailer }
            .maxByOrNull { it.updatedAt }
        trailerHistory = records.filter { it.isTrailer }
            .maxByOrNull { it.updatedAt }
        historyLoaded = true
    }
    // The movie's duration for the header meta and the
    // play/download dialogs (never the link cards), resolved
    // once here:
    // catalogue/description runtime first, then playback
    // history's measured duration, then the bounded container
    // probe of a representative non-teaser link — only when
    // neither of the first two knows, and only once history
    // has actually loaded so a measured duration is never
    // probed past. Absent everywhere shows nothing.
    val apiDurationText = resolveDurationText(movie.duration, null, null)
    val probedMovieDurationMs = rememberMovieDurationMs(
        titleKey = "movie:${movie.id}",
        sources = movie.sources,
        enabled = apiDurationText == null && historyLoaded &&
            (movieHistory?.durationMs ?: 0L) <= 0L,
        knownDurationMs = movieHistory?.durationMs
    )
    val movieDurationText = resolveDurationText(
        movie.duration, movieHistory?.durationMs,
        probedMovieDurationMs
    )

    if (showSourceDialog && selectedSource != null) {
        SourceOptionsDialog(
            source = selectedSource!!,
            onDismiss = { showSourceDialog = false },
            onPlay = { source ->
                showSourceDialog = false
                onPlayClick(source)
            },
            showDownloadAndCopy = false,
            showPlayOptions = true,
            // The film's resolved duration beside the size in
            // the dialog title; a teaser link keeps its own
            // (probed in the dialog), never the film's.
            knownDurationText = movieDurationText?.takeUnless {
                isTrailerQuality(selectedSource!!.quality)
            },
            // Round 100: title/poster for the Downloads section.
            downloadTitle = TitleLanguage.rawTitle(
                TitleLanguage.usePersianTitles(), movie.title, movie.faTitle
            ),
            downloadPosterUrl = movie.image,
            downloadCatalogueRef = DownloadCatalogueRef(
                mediaType = MEDIA_TYPE_MOVIE,
                contentId = movie.id,
                title = movie.title,
                faTitle = movie.faTitle
            ),
            onOpenDownloads = {
                navController?.let {
                    AppScreens.navigateToSection(
                        it, AppScreens.Downloads.route
                    )
                }
            }
        )
    }
    downloadSource?.let { source ->
        SourceDownloadOptions(
            source = source,
            knownDurationText = movieDurationText?.takeUnless {
                isTrailerQuality(source.quality)
            },
            title = TitleLanguage.rawTitle(
                TitleLanguage.usePersianTitles(), movie.title, movie.faTitle
            ),
            posterUrl = movie.image,
            catalogueRef = DownloadCatalogueRef(
                mediaType = MEDIA_TYPE_MOVIE,
                contentId = movie.id,
                title = movie.title,
                faTitle = movie.faTitle
            ),
            onOpenDownloads = {
                navController?.let {
                    AppScreens.navigateToSection(
                        it, AppScreens.Downloads.route
                    )
                }
            }
        ) {
            downloadSource = null
        }
    }
    if (downloadSources.isNotEmpty()) {
        DownloadMenu(
            sources = downloadSources,
            knownDurationText = movieDurationText,
            title = TitleLanguage.rawTitle(
                TitleLanguage.usePersianTitles(), movie.title, movie.faTitle
            ),
            posterUrl = movie.image,
            catalogueRef = DownloadCatalogueRef(
                mediaType = MEDIA_TYPE_MOVIE,
                contentId = movie.id,
                title = movie.title,
                faTitle = movie.faTitle
            ),
            onOpenDownloads = {
                navController?.let {
                    AppScreens.navigateToSection(
                        it, AppScreens.Downloads.route
                    )
                }
            },
            onDismiss = { downloadSources = emptyList() }
        )
    }

    val isTv = DeviceUtils.isTv(context)
    val hasLinks = remember(movie.sources) {
        MovieSourceGroups.allSources(MovieSourceGroups.forMovie(movie.sources)).isNotEmpty()
    }
    linksSheetMode?.let { mode ->
        MovieLinksBottomSheet(
            movie = movie,
            mode = mode,
            history = movieHistory,
            trailerHistory = trailerHistory,
            onSourceClick = { source ->
                selectedSource = source
                showSourceDialog = true
            },
            onDownloadSources = { sources ->
                if (sources.size == 1) downloadSource = sources.first()
                else downloadSources = sources
            },
            onDismissRequest = { linksSheetMode = null }
        )
    }

    // Round 25 (F): similar titles, from the item's own genres via the
    // existing genre endpoint (/api/movie/by/filtres). Round 43
    // (item 4): all of the item's genres (at most 5) are pooled and
    // the pool is ranked by SimilarTitlesRanking (round 59: rarity-
    // weighted genres, franchise kinship, shared director/cast,
    // network/country/language, quality/year/runtime closeness,
    // diversity re-rank — see utils/SimilarTitlesRanking.kt). The
    // ranker excludes the current item, dedupes, and caps at 10.
    // Round 61 (item 3): the fetch used to run sequentially inside
    // one catch-all, so ONE failing genre request discarded the
    // whole pool and the section vanished as if deleted. Pool
    // fetching is failure-isolated, parallel and self-widening now
    // (utils/SimilarTitlesPool.kt), and the ranking is guarded
    // (rankSimilarMoviesSafely) — the section hides only when the
    // catalogue returns nothing at all. Null while loading.
    var similarMovies by remember(movie.id) { mutableStateOf<List<Movie>?>(null) }
    LaunchedEffect(movie.id) {
        val repository = MovieRepository(context.applicationContext)
        // Genres carried only by the description («موضوع: …»,
        // Game Night) resolve to catalogue genre ids, so the
        // pool fetches those genres and the ranker sees the
        // shared-genre signal instead of gating every
        // unfiltered candidate out and hiding the section.
        val descriptionTitles = descriptionGenreTitles(movie.description)
            .filter { title ->
                movie.genres.none {
                    genreTitleKey(it.title) == genreTitleKey(title)
                }
            }
        val resolvedGenres = if (descriptionTitles.isEmpty()) {
            emptyList()
        } else try {
            GenreTranslations.resolveGenres(
                descriptionTitles,
                GenreRepository(context.applicationContext).getGenres()
            )
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
        val effectiveMovie = if (resolvedGenres.isEmpty()) movie
            else movie.copy(genres = movie.genres + resolvedGenres)
        val pool = SimilarTitlesPool.fetchPool(
            genreIds = effectiveMovie.genres.map { it.id },
            sourceId = movie.id,
            idOf = { it.id }
        ) { genreId ->
            repository.getMovieBatch(
                page = 0, genreId = genreId, minItems = 12
            ).items
        }
        // Round 65 (item 4): ranking is CPU work over the whole
        // pool — it ran on the main thread when the fetch landed,
        // stalling whatever frame/scroll was in flight.
        similarMovies = withContext(Dispatchers.Default) {
            SimilarTitlesRanking.rankSimilarMoviesSafely(effectiveMovie, pool)
        }
    }

    // Exact probed sizes already known for this movie's
    // sources (cached peek only — opening details starts no
    // new probe), for the quality chips: a probed byte count
    // outranks the description's stated size there. Re-peeked
    // on recomposition, so sizes probed in the links sheet
    // land on the chips when it closes.
    val exactSourceSizes = movie.sources.map {
        SourceSizeProbe.peek(it.url)
    }
    val exactQualityPairs = remember(movie.sources, exactSourceSizes) {
        val byUrl = movie.sources.map { it.url }
            .zip(exactSourceSizes).toMap()
        movie.sources.exactProbedQualitySizePairs { byUrl[it] }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            // Round 54, item 1: navigation-bar clearance inside the
            // scroll (padding after verticalScroll is scrollable
            // space), so the last section clears the system buttons
            // while content draws behind the colourless bar.
            .padding(bottom = bottomBarClearance()),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Movie header: backdrop + foreground poster.
        // Portrait phone: poster backdrop, height =
        // width x 1.0 (a third less than the old 1.5;
        // poster whole/uncropped, centred, faded);
        // tablet/TV: horizontal cover if available.
        // Shared spec/backdrop with series (DetailsHeader).
        val backdropSpec = currentDetailsBackdropSpec(
            posterUrl = movie.image,
            coverUrl = movie.cover
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(backdropSpec.height)
        ) {
            // density: poster decode at display size
            // (round 65, item 4).
            val density = LocalDensity.current
            DetailsBackdrop(
                spec = backdropSpec,
                modifier = Modifier.fillMaxSize()
            )
            
            // Row to contain poster and movie details side by side
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                // Foreground movie poster
                // Tap = full-screen viewer. Long-press no longer shows the
                // Image Options dialog (round 5): Download image / Copy image
                // link now live at the top of the viewer itself.
                // Round 59, item 3 — fixed 2:3 poster box (200dp tall,
                // ~133dp wide) with centre crop, whatever the source
                // image's own dimensions: before, only the height was
                // set and ContentScale.Fit let a square/wide source
                // render squarer/wider than a natural portrait poster,
                // squeezing the title column beside it. Crop fills the
                // box with no distortion; the surfaceVariant fill shows
                // while loading / on error instead of an empty gap.
                var showFullscreenImage by remember { mutableStateOf(false) }

                Image(
                    painter = rememberAsyncImagePainter(
                        ImageRequest.Builder(LocalContext.current)
                            .data(movie.image)
                            .size(
                                with(density) { 134.dp.roundToPx() },
                                with(density) { 200.dp.roundToPx() }
                            )
                            .crossfade(NamaMotion.Fast) // round 62: poster lands fast, no lingering fade
                            .build()
                    ),
                    contentDescription = TitleLanguage.displayTitle(TitleLanguage.usePersianTitles(), movie.title, movie.faTitle),
                    modifier = Modifier
                        .height(200.dp)
                        .aspectRatio(2f / 3f)
                        .tvFocusItem("movie-poster")
                        .tvFocusBorder(DetailsPosterShape)
                        .detailsPosterFrame()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .combinedClickable(
                            onClick = { showFullscreenImage = true }
                        ),
                    contentScale = ContentScale.Crop
                )

                if (showFullscreenImage) {
                    FullscreenImageViewer(
                        imageUrl = movie.image,
                        title = TitleLanguage.displayTitle(
                            TitleLanguage.usePersianTitles(), movie.title, movie.faTitle
                        ),
                        onClose = { showFullscreenImage = false }
                    )
                }
                
                // Movie details to the right of the poster
                Column(
                    modifier = Modifier
                        .padding(start = 16.dp)
                        .weight(1f)
                ) {
                    // Movie title. Round 53 (item 7): tapping it copies
                    // the title (the Persian one when Persian titles
                    // are on, e.g. «جوهر») in its raw provider form —
                    // the header localises a Persian title's digits
                    // for display («شکار ۲۰۱۲»), the clipboard keeps
                    // «شکار 2012» so it still matches/searches — with
                    // the same Toast feedback as the
                    // description/link copy actions. Supersedes round
                    // 5's plain, non-copying text. Layout is unchanged:
                    // no padding added, the ripple/focus border clip to
                    // the text bounds. On TV the title joins the focus
                    // order where it sits (after the poster); the
                    // existing "movie-title" focus key now has a real
                    // focusable target.
                    val displayTitle = TitleLanguage.displayTitle(
                        TitleLanguage.usePersianTitles(), movie.title, movie.faTitle
                    )
                    val rawCopyTitle = TitleLanguage.rawTitle(
                        TitleLanguage.usePersianTitles(), movie.title, movie.faTitle
                    )
                    val copyTitleLabel =
                        stringResource(R.string.details_header_title_copy_action)
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier
                            .tvFocusItem("movie-title")
                            .tvFocusBorder(RoundedCornerShape(8.dp))
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(
                                onClickLabel = copyTitleLabel,
                                role = Role.Button
                            ) {
                                val clipboard = context.getSystemService(
                                    Context.CLIPBOARD_SERVICE
                                ) as ClipboardManager
                                clipboard.setPrimaryClip(
                                    ClipData.newPlainText(
                                        context.getString(
                                            R.string.details_header_title_clipboard_label
                                        ),
                                        rawCopyTitle
                                    )
                                )
                                Toast.makeText(
                                    context,
                                    R.string.details_header_title_copied,
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                    )
                    
                    // Round 95: meta with NO box/container at
                    // all — flag + country and year on one
                    // aligned row, duration and rating on the
                    // next, text/icons directly over the
                    // backdrop gradient (round 94's flowing
                    // glass bar stranded its dots at wrapped
                    // line starts). Same data
                    // and rules as before: year 0 omitted, flag
                    // toggle honoured, IMDb stated, a zero rating hidden instead
                    // of "0.0".
                    val language = LanguageUtils.getSavedLanguage(context)
                    remember(context) { CardDisplaySettings.ensureLoaded(context) }
                    // Round 132: catalogue IMDb rating only —
                    // voter counts, Rotten Tomatoes and the
                    // dataset download are removed (Jason's
                    // order); no lookup, no progress/retry row.
                    val shownRating = movie.imdb
                    val showFlag = movie.country.isNotEmpty() &&
                        CardDisplaySettings.showDetailsFlag.value
                    val metaSegments = buildList {
                        if (movie.country.isNotEmpty()) {
                            add(DetailsMetaSegmentData(
                                kind = DetailsMetaKind.Country,
                                text = movie.country.joinToString(", ") {
                                    CountryNames.displayCountry(it.title, language)
                                },
                                // The flag itself marks the country;
                                // the globe only stands in when the
                                // flag toggle hides it.
                                icon = if (showFlag) null
                                    else Icons.Default.Public
                            ))
                        }
                        if (movie.year > 0) {
                            add(DetailsMetaSegmentData(
                                kind = DetailsMetaKind.Year,
                                text = formatYear(movie.year, language),
                                icon = Icons.Default.CalendarMonth
                            ))
                        }
                        // Catalogue runtime, else history's
                        // measured duration, else the probed
                        // container duration (resolved above);
                        // absent everywhere, no segment.
                        movieDurationText?.let { formatted ->
                            add(DetailsMetaSegmentData(
                                kind = DetailsMetaKind.SeasonsOrDuration,
                                text = formatDurationText(formatted, language),
                                icon = Icons.Default.AccessTime
                            ))
                        }
                        if (shownRating > 0) {
                            add(DetailsMetaSegmentData(
                                kind = DetailsMetaKind.Rating,
                                text = formatRatingOutOf10(
                                    shownRating, language),
                                // Round 130: no star beside the
                                // IMDb badge — the badge itself
                                // marks the rating.
                                emphasized = true,
                                isRating = true
                            ))
                        }
                    }
                    val flagContent: @Composable (() -> Unit)? =
                        if (showFlag) {
                            {
                                DetailsCountryFlags(
                                    countries = movie.country,
                                    language = language
                                )
                            }
                        } else null
                    DetailsMetaBar(
                        segments = metaSegments, flagContent = flagContent)
                }
            }
            // Back button
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .tvFocusItem("movie-back", initial = true)
                    .padding(16.dp)
                    .align(Alignment.TopStart)
                    .detailsGlassDisc()
                    .tvFocusBorder(CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            
            // Favorite button
            var isFavorite by remember { mutableStateOf(false) }
            val context = LocalContext.current
            val movieId = movie.id
            
            // Check if movie is already favorite. Round 65
            // (item 4): on IO — the first favourites load decodes
            // favorites.json, and this effect runs inside the
            // enter transition. Later opens hit the in-memory
            // cache and answer immediately.
            LaunchedEffect(movieId) {
                isFavorite = withContext(Dispatchers.IO) {
                    StorageUtils.isFavorite(context, movieId, "movie")
                }
            }
            val favoriteScope = rememberCoroutineScope()
            
            var showRemoveFavoriteDialog by remember { mutableStateOf(false) }
            // Playlist chooser shown right after the heart saves the item.
            var showPlaylistChooser by remember { mutableStateOf(false) }

            if (showPlaylistChooser) {
                PlaylistChooserDialog(
                    itemId = movie.id,
                    itemType = "movie",
                    onDismiss = { showPlaylistChooser = false },
                    onSaved = { showPlaylistChooser = false }
                )
            }

            // Confirmation dialog for removing from favorites
            if (showRemoveFavoriteDialog) {
                AlertDialog(
                    onDismissRequest = { showRemoveFavoriteDialog = false },
                    title = { DialogTitle(stringResource(R.string.favorite_delete), Icons.Default.Delete, destructive = true) },
                    text = { Text(stringResource(R.string.remove_favorite_confirm_movie)) },
                    confirmButton = {
                        TextButton(
                            modifier = Modifier.tvFocusBorder(CircleShape),
                            onClick = {
                                // Round 65 (item 4): UI first, file
                                // work on IO (one batched playlist
                                // write instead of one per playlist).
                                isFavorite = false
                                showRemoveFavoriteDialog = false
                                android.widget.Toast.makeText(context, context.getString(R.string.removed_from_favorites), android.widget.Toast.LENGTH_SHORT).show()
                                favoriteScope.launch(Dispatchers.IO) {
                                    StorageUtils.removeFavorite(context, movieId, "movie")
                                    // Also drop it from every playlist, so no stale
                                    // membership survives the un-heart.
                                    StorageUtils.removeFavoriteFromAllGroups(
                                        context, movieId, "movie"
                                    )
                                }
                            }
                        ) {
                            Text(stringResource(R.string.remove))
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { showRemoveFavoriteDialog = false },
                            modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(CircleShape)
                        ) {
                            Text(stringResource(R.string.cancel))
                        }
                    }
                )
            }

            IconButton(
                onClick = {
                    if (isFavorite) {
                        // Show confirmation dialog instead of directly removing
                        showRemoveFavoriteDialog = true
                    } else {
                        // Convert movie to favorite item with sources
                        val favoriteItem = FavoriteItem(
                            id = movie.id,
                            type = "movie",
                            title = movie.title,
                            description = movie.description,
                            year = movie.year,
                            imdb = movie.imdb,
                            rating = movie.rating,
                            duration = movie.duration,
                            image = movie.image,
                            cover = movie.cover,
                            genres = movie.genres,
                            country = movie.country,
                            sources = movie.sources, // Include sources in favorites
                            faTitle = movie.faTitle,
                            addedAt = System.currentTimeMillis()
                        )
                        // Round 65 (item 4): heart flips at once;
                        // the favourites file write runs on IO and
                        // the toast + playlist chooser follow it
                        // (the chooser needs the item saved first).
                        isFavorite = true
                        favoriteScope.launch {
                            withContext(Dispatchers.IO) {
                                StorageUtils.saveFavorite(context, favoriteItem)
                            }
                            android.widget.Toast.makeText(context, context.getString(R.string.added_to_favorites), android.widget.Toast.LENGTH_SHORT).show()
                            // Ask which playlist(s) to save it in, instead of
                            // silently adding it to Favorites only.
                            showPlaylistChooser = true
                        }
                    }
                },
                modifier = Modifier.tvFocusItem("movie-favorite")
                    .padding(16.dp)
                    .align(Alignment.TopEnd)
                    .detailsGlassDisc()
                    .tvFocusBorder(CircleShape)
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = stringResource(R.string.content_favorite),
                    tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            }
        }
        
        // Round 25: Watch / Download live here now, above Genres, as
        // two labelled icon buttons — Play opens the watch links,
        // Download opens the download links, both in a bottom sheet
        // with the full link list (quality groups, sizes, per-link
        // rows). The big inline links section further down is gone on
        // phone/tablet. Disabled when the movie has no links at all.
        if (!isTv) {
            WatchDownloadActionsRow(
                onWatchClick = { linksSheetMode = LinksSheetMode.Watch },
                onDownloadClick = { linksSheetMode = LinksSheetMode.Download },
                watchLabel = stringResource(R.string.player_play),
                downloadLabel = stringResource(R.string.download), // Round 96: short label, long one truncated
                watchEnabled = hasLinks,
                downloadEnabled = hasLinks
            )
        }

        // Genres (round 22): the chips show EVERY genre the API
        // returns for the item — the round-21 denylist that removed
        // curated rows/collections and country/language rows is
        // reverted. Round 85, item 1: the one exception is
        // «چینی ژاپنی» (37), removed UI-wide at Jason's explicit
        // request (isGenreChip). The section hides entirely when
        // nothing is left.
        val apiChipGenres = movie.genres.filter { GenreTranslations.isGenreChip(it) }
            // Genres the API payload lacks but the description
            // carries («موضوع: …», hidden in the card, kept in
            // copy) join the chips above the plot summary
            // (Game Night). They have no genre id, so their
            // chips are display-only.
            val chipGenres = apiChipGenres + descriptionGenreTitles(
                movie.description
            ).filter { title ->
                apiChipGenres.none {
                    genreTitleKey(it.title) == genreTitleKey(title)
                }
            }.mapIndexed { index, title ->
                Genre(id = -1 - index, title = title)
            }
        if (chipGenres.isNotEmpty()) {
            // Round 128 (item 9): small genre chips, no heading.
            // Genre chips scroll horizontally (round 19): round 18
            // switched this to a FlowRow, but each chip's inner
            // Box used fillMaxSize() — inside a FlowRow that makes
            // every chip measure at the full row width, so the
            // chips stacked one per row on a real phone. The fix
            // is a LazyRow again (as before round 18) with the
            // chip sized by its content (no fillMaxSize Box) and
            // contentPadding at the end, so the last chip is never
            // clipped mid-text ("Most P") and is always reachable
            // by scrolling.
            val genreRowState = rememberLazyListState()
            LazyRow(
                state = genreRowState,
                // Edge fade where more genres lie, so a
                // cut-off chip reads as scrollable.
                modifier = Modifier.fillMaxWidth()
                    .horizontalScrollEdgeFade(
                        genreRowState, fadeWidth = 36.dp
                    ),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(chipGenres) { genre ->
                    // Tapping a genre opens its results screen (round 9):
                    // the route carries the genre id, filtering is by id.
                    // Round 129: one chip surface, one border —
                    // the GlassCard's outer frame/shadow around
                    // the chip is gone (see DetailsChipSurface).
                    DetailsChipSurface(
                        onClick = if (genre.id > 0) {
                                { navController?.navigate("genre/${genre.id}") }
                            } else null,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .height(32.dp) // Round 128: small genre chips, uniform movie+series
                            .tvFocusItem("movie-genre-${genre.id}")
                            .tvFocusBorder(PillShape)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            // Round 69 (item 1): the chip carries the
                            // same genre/collection icon as the
                            // round-68 filter (genreChipIcon), tinted
                            // to the chip's own content colour.
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = genreChipIcon(genre.title),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    // Genre titles come from the API in Persian
                                    // only; translate for display in EN locale.
                                    text = GenreTranslations.displayGenre(
                                        genre.title,
                                        LanguageUtils.getSavedLanguage(LocalContext.current)
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
        
        // Description (round 14): labelled fields as cards, ordered by
        // importance, with the plot in its own expandable card. The copy
        // button stays pinned at the top of the section and copies
        // the full description as clean ordered text (round 58). Format fallback (round 16): items whose
        // description has no "فرمت:" line still show their container
        // format, derived from the source URLs.
        // Set layout direction to RTL for the description text
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            DescriptionDetailsSection(
                description = movie.description,
                fallbackFormat = remember(movie.sources) {
                    formatFromSources(movie.sources)
                },
                fallbackPairs = remember(movie.sources) {
                    movie.sources.embeddedQualitySizePairs()
                },
                sourceQualities = remember(movie.sources) {
                    movie.sources.map { it.quality }
                },
                exactPairs = exactQualityPairs,
                headerRating = movie.imdb,
                headerShowsCountry = movie.country.isNotEmpty(),
                headerShowsYear = movie.year > 0,
                // A probed/history duration in the header
                // dedupes the description's مدت row exactly
                // as a catalogue runtime always has.
                headerShowsDuration = movieDurationText != null,
                // Round 58, item 8: «خلاصه فیلم» plot heading.
                isSeries = false,
                // Round 58, item 7: heads the copied description
                // with the raw title (clipboard form, above).
                copyTitle = TitleLanguage.rawTitle(
                    TitleLanguage.usePersianTitles(), movie.title, movie.faTitle
                ),
                // Round 130: cast/crew card tap opens the dedicated
                // person-results screen (same filtered-grid screen
                // type as a genre tap, Movies tab first), pushed
                // over this details page so Back returns here.
                // Explore is not opened and its filters are untouched.
                onCreditClick = { name, kind ->
                    navController?.navigate(
                        personResultsRoute(name, kind, isSeries = false)
                    )
                },
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp)
                    .fillMaxWidth()
            )
        }
        // Round 25 (F): similar titles sit below Description. The
        // section hides while loading, and after loading only when
        // the catalogue returned nothing at all (round 61, item 3:
        // the pool fetch is failure-isolated and self-widening, so
        // a single failed genre request can no longer hide it).
        // Round 71, item 7: user can hide Similar titles in
        // Settings → Advanced → Section display (default shown).
        remember(context) { SectionVisibilitySettings.ensureLoaded(context) }
        if (SectionVisibilitySettings.showSimilarTitles.value &&
            !similarMovies.isNullOrEmpty()) {
            SimilarMoviesSection(
                movies = similarMovies!!,
                navController = navController
            )
        }

        // Round 25: the inline links section moved to the bottom
        // sheet above (phone/tablet). TV keeps it inline — a bottom
        // sheet has no D-pad focus model.
        if (isTv) {
            MovieLinksSection(
                movie = movie,
                history = movieHistory,
                trailerHistory = trailerHistory,
                    onSourceClick = { source ->
                    selectedSource = source
                    showSourceDialog = true
                },
                onDownloadSources = { sources ->
                    if (sources.size == 1) downloadSource = sources.first()
                    else downloadSources = sources
                }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

/**
 * Round 78, item 7 — one option row of [SourceOptionsDialog]
 * (shared by movie and series). In glass styles primaryContainer
 * is transparent (round 11) and secondaryContainer only has a
 * fill when a card colour is picked, so «پخش در نماپلی» was bare
 * text with no frame next to the framed VLC/MX/KM pills in
 * Jason's screenshot. Glass now gives every option the same
 * neutral glass fill + faint border as DownloadOptionsDialog's
 * actions (round 48); DEFAULT keeps each option's legacy
 * container/content colours exactly. [emphasised] (Play in
 * NamaPlay) only bolds the label — same pill, primary emphasis.
 */
@Composable
private fun SourceOptionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconDescription: String?,
    label: String,
    legacyContainer: androidx.compose.ui.graphics.Color,
    legacyContent: androidx.compose.ui.graphics.Color,
    emphasised: Boolean = false,
    elevation: androidx.compose.material3.ButtonElevation? = null,
    // The Download option's solid primary fill is already framed
    // in every style, so it keeps it in glass too; only the
    // container-coloured options (transparent in glass) go neutral.
    neutralInGlass: Boolean = true
) {
    val glass = LocalVisualStyle.current != VisualStyle.DEFAULT && neutralInGlass
    val shape = RoundedCornerShape(16.dp)
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().tvFocusBorder(shape)
            .then(if (glass) Modifier.glassBorder(shape) else Modifier),
        shape = shape,
        elevation = elevation,
        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
            containerColor = if (glass)
                glassFill(MaterialTheme.colorScheme.surfaceVariant)
            else legacyContainer,
            contentColor = if (glass) MaterialTheme.colorScheme.onSurface
            else legacyContent
        )
    ) {
        Icon(imageVector = icon, contentDescription = iconDescription,
            modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(label, fontWeight = if (emphasised) FontWeight.Bold else null)
    }
}

@Composable
fun SourceOptionsDialog(
    source: Source,
    onDismiss: () -> Unit,
    onPlay: (Source) -> Unit,
    showDownloadAndCopy: Boolean = true,
    showPlayOptions: Boolean = false,
    // Round 100: title/poster threaded to the download options so
    // «دانلود در نما‌پلی» lands in Downloads identified (movie title,
    // or series + season/episode from the series caller).
    downloadTitle: String = "",
    downloadPosterUrl: String? = null,
    // Round 100 (addition): catalogue identity for the
    // Downloads tabs + View details (the series episode dialog
    // reuses this overload and passes the episode ref).
    downloadCatalogueRef: DownloadCatalogueRef? = null,
    onOpenDownloads: () -> Unit = {},
    // Round 122: true when [source] is one episode's link (the
    // series caller), so its approximate per-quality size
    // refines to the exact probed size. A teaser probes its
    // exact size either way (it has no description size).
    probeExactSize: Boolean = false,
    // The duration already resolved by the caller (catalogue,
    // history or probe — «1h 27m» shape), shown beside the
    // size in the title. Null probes this exact link's
    // container instead (a teaser, an episode whose caller
    // resolved nothing); failure shows no duration.
    knownDurationText: String? = null
) {
    var showDownloadOptions by remember(source.url) { mutableStateOf(false) }
    val context = LocalContext.current
    val language = LanguageUtils.getSavedLanguage(context)
    // Round 13: file size from the description's "حجم:" line, when known.
    // Round 122: exact probed size replaces the approximate
    // per-quality fallback when it lands; failure keeps it.
    val probedDurationMs = rememberSourceDurationMs(
        source, enabled = knownDurationText == null,
        // A teaser's extensionless/signed link is sniffed
        // like on its card, or the dialog shows no duration.
        allowUnknownFormat = isTrailerQuality(source.quality)
    )
    val exactSize = rememberExactSourceSize(
        source, shouldProbeExactSize(source, probeExactSize),
        refreshKey = probedDurationMs
    )
    // A numberless teaser's real quality from its file
    // header, probed here too — the dialog must not depend
    // on the card behind it having finished probing first.
    val teaserDimensions = rememberTeaserVideoDimensions(source)
    val sizeText = formatLocalizedSizeText(
        CacheUtils.formatSourceSize(source, language, exactSize),
        language
    )
    val durationText = (knownDurationText
        ?: formatProbedDurationMs(probedDurationMs))
        ?.let { formatDurationText(it, language) }
    // Compact dialog header: quality/format is the title,
    // duration · size a subtitle line under it. Cramming all
    // four into one headlineSmall title made a huge,
    // bidi-scrambled multi-line block on Jason's phone; the
    // subtitle segments are bidi-isolated so their order is
    // clean in FA and EN alike.
    val detailText = joinBidiMetadataSegments(
        listOf(durationText, sizeText)
    ).takeIf { it.isNotBlank() }
    if (showDownloadOptions) {
        SourceDownloadOptions(
            source = source,
            episodeContext = probeExactSize,
            knownDurationText = knownDurationText,
            title = downloadTitle,
            posterUrl = downloadPosterUrl,
            catalogueRef = downloadCatalogueRef,
            onOpenDownloads = onOpenDownloads,
            onDismiss = onDismiss
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                // Quality/type and real format only
                // («۱۰۸۰ زیرنویس · MKV»); a teaser title
                // carries its numeric quality when label/URL
                // reliably name one («تیزر · ۷۲۰ · MP۴»).
                // «پیوند مستقیم» / "Direct link" survives only
                // when neither quality nor format is known
                // and the title would otherwise be empty.
                // Duration/size are the subtitle below, never
                // part of this title.
                text = appendSourceFormat(
                    source.quality.trim()
                        .takeIf { MediaSourceSelection.hasNamedQuality(it) }
                        ?.let {
                            formatSourceQualityLabel(
                                source, language, teaserDimensions
                            )
                        }
                        .orEmpty(),
                    source, language
                ).ifBlank {
                    stringResource(R.string.movie_direct_link_title)
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (detailText != null) {
                    Text(detailText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface)
                }
                Text(stringResource(R.string.movie_quality_action_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (showDownloadAndCopy) {
                    SourceOptionButton(
                        onClick = { showDownloadOptions = true },
                        modifier = Modifier.tvDialogInitialFocus(),
                        icon = Icons.Default.Download,
                        iconDescription = stringResource(R.string.download),
                        label = stringResource(R.string.movie_download_options),
                        legacyContainer = MaterialTheme.colorScheme.primary,
                        legacyContent = MaterialTheme.colorScheme.onPrimary,
                        elevation = androidx.compose.material3.ButtonDefaults
                            .elevatedButtonElevation(),
                        neutralInGlass = false
                    )
                }
                
                SourceOptionButton(
                    onClick = { onPlay(source) },
                    modifier = if (!showDownloadAndCopy)
                        Modifier.tvDialogInitialFocus() else Modifier,
                    icon = Icons.Default.PlayArrow,
                    iconDescription = stringResource(R.string.movie_play_in_app),
                    label = stringResource(R.string.movie_play_in_app),
                    legacyContainer = MaterialTheme.colorScheme.primaryContainer,
                    legacyContent = MaterialTheme.colorScheme.onPrimaryContainer,
                    emphasised = true
                )

                if (showPlayOptions) {
                    SectionHeading(
                        text = stringResource(R.string.download_options_play),
                        icon = Icons.Default.PlayCircle
                    )
                    SourceOptionButton(
                        onClick = { DownloadUtils.openWithVLC(context, source.url); onDismiss() },
                        icon = Icons.Default.PlayArrow,
                        iconDescription = null,
                        label = stringResource(R.string.download_options_vlc),
                        legacyContainer = MaterialTheme.colorScheme.secondaryContainer,
                        legacyContent = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    SourceOptionButton(
                        onClick = { DownloadUtils.openWithMXPlayer(context, source.url); onDismiss() },
                        icon = Icons.Default.PlayArrow,
                        iconDescription = null,
                        label = stringResource(R.string.download_options_mx),
                        legacyContainer = MaterialTheme.colorScheme.secondaryContainer,
                        legacyContent = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    SourceOptionButton(
                        onClick = { DownloadUtils.openWithKMPlayer(context, source.url); onDismiss() },
                        icon = Icons.Default.PlayArrow,
                        iconDescription = null,
                        label = stringResource(R.string.download_options_km),
                        legacyContainer = MaterialTheme.colorScheme.secondaryContainer,
                        legacyContent = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }

                if (showDownloadAndCopy) {
                TextButton(onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText(
                        context.getString(R.string.movie_links_clipboard), source.url.trim()))
                    Toast.makeText(context, context.resources.getQuantityString(
                        R.plurals.movie_links_copied, 1, 1)
                        .localizeDigits(LanguageUtils.getSavedLanguage(context)),
                        Toast.LENGTH_SHORT).show()
                    onDismiss()
                }, modifier = Modifier.fillMaxWidth()
                    .tvFocusBorder(RoundedCornerShape(16.dp))
                    .glassBorder(RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    // Round 78, item 7 sweep: framed like the other
                    // options in glass; DEFAULT keeps the plain
                    // text-button look (transparent container).
                    colors = androidx.compose.material3.ButtonDefaults
                        .textButtonColors(
                            containerColor =
                                if (LocalVisualStyle.current != VisualStyle.DEFAULT)
                                    glassFill(
                                        MaterialTheme.colorScheme.surfaceVariant
                                    )
                                else androidx.compose.ui.graphics.Color.Transparent,
                            contentColor =
                                if (LocalVisualStyle.current != VisualStyle.DEFAULT)
                                    MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.primary
                        )) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null,
                        modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.download_options_copy_link))
                }
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().tvFocusBorder(RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        },
        // Round 10: no explicit fill — GlassAlertDialog's defaults apply
        // (glassDialogColor: 0.78 floor in glass, surface in DEFAULT) and
        // its tonal elevation is forced to 0 in glass styles, so the
        // dialog is one uniform glass surface, not a solid panel with an
        // accent tint wash on top.
        shape = DialogShape
    )
}


fun openUrl(context: Context, url: String) {
    DownloadUtils.openUrl(context, url)
}

// Round 25 (F): "Similar titles" carousel below Description. The
// header uses R.string.similar_titles. The cards are the same
// CompactPosterCard the grids and rows use (same size as the Home
// carousel rows), and tapping one saves it to
// file first, then navigates — details screens load only from file
// (round-14 lesson, same order as GenreResultsScreen).
@Composable
private fun SimilarMoviesSection(
    movies: List<Movie>,
    navController: NavController?
) {
    val context = LocalContext.current
    val title = stringResource(R.string.similar_titles)
    // Round 58, item 10: wider row cards, same as Home (was 170/140dp).
    val posterWidth = if (DeviceUtils.isTv(context)) PosterRowCardWidthTv
        else PosterRowCardWidthPhone
    // Round 42, item 4 — long-press favourite menu on the similar
    // cards, the same round-9 behaviour as Home / Explore (same menu,
    // same strings, same dialogs, no new strings). Phone: long-press;
    // TV: MENU key or held OK (CompactPosterCard's TV key handler,
    // same convention as ContinueWatchingCard). The dialogs render
    // unconditionally — on TV too — so the remove-confirm and the
    // playlist chooser exist wherever the menu can open.
    val posterFavorites = rememberPosterFavorites()
    PosterFavoriteDialogs(posterFavorites)
    // Round 61, item 3: one root Column for header + row (the
    // series twin sits in a LazyColumn item, where two roots
    // overlap; both sections share the same shape now).
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    // Round 69 (item 8): «عناوین مشابه» heading icon.
    SectionHeading(
        text = title,
        icon = Icons.Default.VideoLibrary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp)
    )
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(movies, key = { it.id }) { similar ->
            Box(Modifier.width(posterWidth)) {
                CompactPosterCard(
                    title = similar.title, image = similar.image,
                    imdb = similar.imdb, year = similar.year,
                    typeLabel = stringResource(R.string.card_movie),
                    focusKey = "similar-movie-${similar.id}",
                    faTitle = similar.faTitle, countries = similar.country,
                    favoriteMenu = posterFavorites.menuFor(similar),
                    showBookmarkBadge = true,
                    onClick = {
                        StorageUtils.saveMovieToFile(context, similar)
                        navController?.navigate("single_movie/${similar.id}")
                    }
                )
            }
        }
    }
    }
}

