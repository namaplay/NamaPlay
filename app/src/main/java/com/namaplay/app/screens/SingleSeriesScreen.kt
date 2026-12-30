package com.namaplay.app.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.PlayArrow
import com.namaplay.app.downloads.DownloadCatalogueRef
import com.namaplay.app.downloads.episodeDownloadTitle
import com.namaplay.app.downloads.MEDIA_TYPE_SERIES
import com.namaplay.app.ui.theme.GlassAlertDialog as AlertDialog
import androidx.compose.material3.Button
import com.namaplay.app.ui.theme.GlassCard as Card
import com.namaplay.app.ui.theme.DialogShape
import com.namaplay.app.ui.theme.NamaMotion
import com.namaplay.app.ui.theme.rememberReducedMotion
import com.namaplay.app.ui.theme.PillShape
import com.namaplay.app.ui.theme.LocalVisualStyle
import com.namaplay.app.ui.theme.VisualStyle
import com.namaplay.app.ui.theme.glassBorder
import com.namaplay.app.ui.theme.glassFill
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.namaplay.app.R
import com.namaplay.app.navigation.AppScreens
import com.namaplay.app.navigation.personResultsRoute
import com.namaplay.app.navigation.bottomBarClearance
import com.namaplay.app.navigation.LocalTvFocusEntry
import com.namaplay.app.notifications.FollowSeriesButton
import com.namaplay.app.notifications.FollowedSeriesStore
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
import com.namaplay.app.components.settingsFocusBorder
import com.namaplay.app.components.DescriptionDetailsSection
import com.namaplay.app.components.DetailsChipSurface
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.data.model.FavoriteItem
import com.namaplay.app.data.model.formatDuration
import com.namaplay.app.data.model.Episode
import com.namaplay.app.data.model.EpisodeId
import com.namaplay.app.data.model.PlaybackRecord
import com.namaplay.app.data.model.Season
import com.namaplay.app.data.model.SeriesLinkSelector
import com.namaplay.app.data.model.SeriesLinkSelection
import com.namaplay.app.data.model.Series
import com.namaplay.app.data.repository.CountryNames
import com.namaplay.app.data.repository.EpisodeLinkGroups
import com.namaplay.app.data.repository.GenreTranslations
import com.namaplay.app.data.repository.GenreRepository
import com.namaplay.app.components.descriptionGenreTitles
import com.namaplay.app.components.genreTitleKey
import com.namaplay.app.data.model.Genre
import com.namaplay.app.data.model.PlaybackMetadataHint
import com.namaplay.app.data.model.detailsSearchQueries
import com.namaplay.app.data.model.detailsTypeMatches
import com.namaplay.app.data.model.downloadSeriesStub
import com.namaplay.app.data.model.healFavoriteDetails
import com.namaplay.app.data.model.healedWithDetails
import com.namaplay.app.data.model.isDetailsStub
import com.namaplay.app.data.model.matchDetailsPoster
import com.namaplay.app.data.model.mergedWithDetails
import com.namaplay.app.data.model.toSeries
import com.namaplay.app.data.model.toSeriesStub
import com.namaplay.app.downloads.DownloadManager
import com.namaplay.app.data.repository.SearchRepository
import com.namaplay.app.data.repository.SeriesRepository
import com.namaplay.app.data.repository.countLogicalSeasonsAndEpisodes
import com.namaplay.app.data.repository.embeddedQualitySizePairs
import com.namaplay.app.data.repository.formatFromSources
import com.namaplay.app.data.model.Source
import com.namaplay.app.ui.series.SeasonsViewModel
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
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.utils.TitleLanguage
import com.namaplay.app.utils.formatDurationText
import com.namaplay.app.utils.resolveDurationText
import com.namaplay.app.utils.formatYear
import com.namaplay.app.utils.appendSourceFormat
import com.namaplay.app.utils.formatSourceQualityLabel
import com.namaplay.app.utils.rememberTeaserVideoDimensions
import com.namaplay.app.utils.rememberExactSourceSize
import com.namaplay.app.utils.shouldProbeExactSize
import com.namaplay.app.utils.computeSeriesAverageDurationMinutes
import com.namaplay.app.utils.rememberEpisodeProbePrefetch
import com.namaplay.app.data.model.isTrailerQuality
import com.namaplay.app.utils.isNullLiteral
import com.namaplay.app.utils.localizeDigits
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.filled.VideoLibrary
import com.namaplay.app.components.SectionHeading
import com.namaplay.app.components.genreChipIcon
import com.namaplay.app.components.DialogTitle
import androidx.compose.material.icons.filled.Link

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SingleSeriesScreen(
    seriesId: Int,
    navController: NavController
) {
    // Round 60, item 5: content on the first frame (see
    // SingleMovieScreen) — a card tap publishes the series to
    // StorageUtils' in-memory cache before navigating; peek it
    // synchronously (memory only) instead of sliding in a
    // "not found" box that popped into content mid-transition.
    var series by remember(seriesId) {
        mutableStateOf(StorageUtils.peekCachedSeries(seriesId))
    }
    var isLoadingSeries by remember(seriesId) { mutableStateOf(series == null) }
    val context = LocalContext.current
    val seasonsViewModel: SeasonsViewModel = viewModel()
    var selectedEpisode by remember { mutableStateOf<Episode?>(null) }
    var selectedEpisodeSeason by remember { mutableStateOf<Season?>(null) }
    var showSourceDialog by remember { mutableStateOf(false) }
    // Round 34 (item 4): the resolved single source for the episode play
    // dialog — the movie-style SourceOptionsDialog (Play in NamaPlay +
    // Play options, no Download options / Copy link).
    var selectedEpisodeSource by remember { mutableStateOf<Source?>(null) }
    var showEpisodeSourceDialog by remember { mutableStateOf(false) }
    var showDownloadMenu by remember { mutableStateOf(false) }
    var downloadSources by remember { mutableStateOf<List<Source>>(emptyList()) }
    // Round 100: the episode being downloaded, for the Downloads
    // section (series + season/episode title, episode/series poster).
    var downloadTitle by remember { mutableStateOf("") }
    var downloadPosterUrl by remember { mutableStateOf<String?>(null) }
    var downloadCatalogueRef by remember {
        mutableStateOf<DownloadCatalogueRef?>(null)
    }
    var linkSelection by remember(seriesId) {
        mutableStateOf(StorageUtils.loadSeriesLinkSelection(context, seriesId))
    }
    val selection = remember(seasonsViewModel.seasons, linkSelection) {
        SeriesLinkSelector.normalize(seasonsViewModel.seasons, linkSelection)
    }
    var episodeHistory by remember(seriesId) { mutableStateOf<Map<EpisodeId, PlaybackRecord>>(emptyMap()) }
    var startedEpisodeIds by remember(seriesId) { mutableStateOf<Set<EpisodeId>>(emptySet()) }

    LaunchedEffect(seriesId) {
        // Round 48 (item 5): a notification / followed-list tap can land
        // here after the bounded details cache evicted this series.
        // Fall back to the followed-series record (title/poster) so the
        // page still opens and seasons load by id, instead of
        // "series not found".
        // Round 60, item 5: the file/followed reads run on IO, never
        // synchronously on the main thread inside the enter
        // transition; a cache hit skips them entirely.
        // Same general fallback as SingleMovieScreen — id-only
        // entries (Continue Watching / Last Watched, downloads,
        // followed list, notifications) publish nothing, and the
        // bounded details cache prunes. Every local record that
        // knows the id (file, favourite, playback history, the
        // followed record, a download's catalogue identity) is
        // merged richest-first and shown at once; an incomplete
        // record (no description/genres — e.g. a backup-restored
        // Continue Watching stub) is then refreshed from the
        // catalogue by title (same id), merged without losing
        // local state, re-seeding the cache and healing the
        // bookmark/history metadata. No stub is saved to the
        // details file: saved, it shadowed the real record
        // forever (empty description, no sizes).
        // A complete record published by a catalogue card tap
        // needs no local merge and no refresh.
        var loaded = series?.takeIf { !it.isDetailsStub() }
            ?: withContext(Dispatchers.IO) {
                val candidates = listOfNotNull(
                    series
                        ?: StorageUtils.loadSeriesFromFile(
                            context, seriesId
                        ),
                    StorageUtils.loadAllFavorites(context)
                        .firstOrNull {
                            it.id == seriesId &&
                                detailsTypeMatches(it.type, "series")
                        }
                        ?.toSeries(),
                    StorageUtils.loadPlaybackHistory(context)
                        .filter {
                            it.type == "series" &&
                                it.contentId == seriesId
                        }
                        .maxByOrNull { it.updatedAt }
                        ?.toSeriesStub(),
                    FollowedSeriesStore.loadAll(context)
                        .firstOrNull { it.seriesId == seriesId }
                        ?.let { followed ->
                            Series(
                                id = followed.seriesId,
                                type = "series",
                                title = followed.title,
                                year = followed.year,
                                image = followed.posterUrl,
                                cover = followed.posterUrl,
                                country = followed.countries,
                                faTitle = followed.faTitle
                            )
                        },
                    DownloadManager.recordsSnapshot()
                        .firstOrNull { record ->
                            record.catalogueRef?.let { ref ->
                                ref.mediaType == MEDIA_TYPE_SERIES &&
                                    ref.contentId == seriesId
                            } == true
                        }
                        ?.let { record ->
                            val ref = record.catalogueRef!!
                            downloadSeriesStub(
                                contentId = seriesId,
                                title = ref.title,
                                faTitle = ref.faTitle,
                                image = record.posterUrl.orEmpty()
                            )
                        }
                )
                // Fold lowest-priority first (see
                // SingleMovieScreen): the file / published
                // record wins scalars last.
                candidates.asReversed().reduceOrNull { merged, next ->
                    merged.mergedWithDetails(next)
                }
            }
        series = loaded
        if (loaded != null) isLoadingSeries = false
        // Round 13: the series description carries the per-quality file
        // sizes ("حجم:" line) that episode sources get.
        seasonsViewModel.loadSeasons(seriesId, loaded?.description)
        if (loaded == null || loaded.isDetailsStub()) {
            for (query in detailsSearchQueries(loaded?.title, loaded?.faTitle)) {
                val found = try {
                    matchDetailsPoster(
                        SearchRepository(context).search(query).posters,
                        seriesId, "series"
                    )?.toSeries()
                } catch (_: Exception) {
                    null // Offline / server down: keep the stub.
                }
                if (found != null) {
                    val merged = loaded?.mergedWithDetails(found) ?: found
                    withContext(Dispatchers.IO) {
                        StorageUtils.saveSeriesToFile(context, merged)
                        // Heal the bookmark/history metadata in
                        // place: order, pin, addedAt, progress
                        // and downloads are never touched.
                        val favorites =
                            StorageUtils.loadAllFavorites(context)
                        val bookmark = favorites.firstOrNull {
                            it.id == seriesId &&
                                detailsTypeMatches(it.type, "series")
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
                                    type = "series",
                                    contentId = seriesId,
                                    faTitle = merged.faTitle,
                                    year = merged.year,
                                    countries = merged.country
                                )
                            )
                        )
                    }
                    loaded = merged
                    series = merged
                    // Reload with the real description so episode
                    // sizes attach (round 13 line above).
                    seasonsViewModel.loadSeasons(
                        seriesId, merged.description
                    )
                    break
                }
            }
        }
        isLoadingSeries = false
    }
    // Focus the new back control when the initial loading layout is replaced.
    val focusRegistry = LocalTvFocusRegistry.current
    val focusEntry = LocalTvFocusEntry.current
    LaunchedEffect(series?.id, focusEntry) {
        if (series != null && DeviceUtils.isTv(context)) {
            withFrameNanos { }
            focusRegistry?.restore(focusEntry)
        }
    }

    LaunchedEffect(seasonsViewModel.loadedSeriesId, selection) {
        if (seasonsViewModel.loadedSeriesId == seriesId && selection != linkSelection) {
            linkSelection = selection // Keep a valid choice after season/quality data changes.
            StorageUtils.saveSeriesLinkSelection(context, seriesId, selection)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val progressScope = rememberCoroutineScope()
    DisposableEffect(lifecycleOwner, context, seriesId) {
        fun refreshProgress() {
            // Round 60, item 5: history/watched files are read +
            // decoded on IO; doing it synchronously here stalled the
            // enter transition's first frames on every series open.
            progressScope.launch {
                val history = withContext(Dispatchers.IO) {
                    StorageUtils.loadPlaybackHistory(context)
                }
                val watched = withContext(Dispatchers.IO) {
                    StorageUtils.loadAllWatchedEpisodes(context)
                }
                episodeHistory = history
                    .filter { it.type == "series" && it.contentId == seriesId &&
                        it.seasonId != null && it.episodeId != null }
                    .associateBy { EpisodeId(it.seasonId!!, it.episodeId!!) }
                startedEpisodeIds = watched
                    .filter { it.seriesId == seriesId }
                    .map { EpisodeId(it.seasonId, it.episodeId) }.toSet()
            }
        }
        refreshProgress()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshProgress()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun chooseSeason(seasonId: Int) {
        linkSelection = SeriesLinkSelector.chooseSeason(seasonsViewModel.seasons, linkSelection, seasonId)
        StorageUtils.saveSeriesLinkSelection(context, seriesId, linkSelection)
    }

    fun chooseQuality(quality: String) {
        linkSelection = SeriesLinkSelector.chooseQuality(seasonsViewModel.seasons, linkSelection, quality)
        StorageUtils.saveSeriesLinkSelection(context, seriesId, linkSelection)
    }
    
    // Source selection dialog
    if (showSourceDialog && selectedEpisode != null && series != null && selectedEpisodeSeason != null) {
        val selectedSeason = selectedEpisodeSeason!!
        SourceOptionsDialog(
            episode = selectedEpisode!!,
            // Round 36: the episode's position in its season, for the
            // dialog-title fallback when the episode title is the literal
            // "null" (see SourceOptionsDialog). The episode came from this
            // season's list, so the index is always found.
            episodeIndex = selectedEpisodeSeason!!.episodes
                .indexOfFirst { it.id == selectedEpisode!!.id },
            onDismiss = { showSourceDialog = false },
            onPlay = { source ->
                showSourceDialog = false
                // Round 34 (item 4): the picked source opens the episode
                // play dialog instead of playing directly.
                selectedEpisodeSource = source
                showEpisodeSourceDialog = true
            }
        )
    }

    // Round 34 (item 4, corrected): the episode play dialog — the
    // movie-style SourceOptionsDialog (SingleMovieScreen.kt) for the
    // resolved source: "Play in NamaPlay" + Play options (VLC / MX /
    // KM) + Cancel, with NO Download options button and NO Copy link
    // (showDownloadAndCopy = false). The named `source =` argument
    // resolves this call to the movie overload, not the episode
    // overload above.
    if (showEpisodeSourceDialog && selectedEpisodeSource != null &&
        selectedEpisode != null && series != null && selectedEpisodeSeason != null) {
        val selectedSeason = selectedEpisodeSeason!!
        SourceOptionsDialog(
            source = selectedEpisodeSource!!,
            onDismiss = { showEpisodeSourceDialog = false },
            onPlay = { source ->
                showEpisodeSourceDialog = false
                // Play the episode in NamaPlay, exactly as the old
                // direct-play path did.
                VideoPlayerActivity.startWithEpisodeInfo(
                    context,
                    source.url,
                    series!!.id,
                    selectedSeason.id,
                    selectedEpisode!!.id,
                    source.type,
                    seriesTitle = series!!.title, seasonTitle = selectedSeason.title,
                    episodeTitle = selectedEpisode!!.title,
                    image = selectedEpisode!!.image.ifBlank { series!!.image },
                    quality = source.quality, seriesFaTitle = series!!.faTitle,
                    countries = series!!.country, year = series!!.year
                )
            },
            showDownloadAndCopy = false,
            showPlayOptions = true,
            // Round 122: episode source — refine the approximate
            // per-quality size to this episode's exact size.
            probeExactSize = true,
            // The episode's known duration beside the size:
            // API value, else history's measured duration;
            // null lets the dialog probe this exact link
            // (the row's probe is URL-cached, so usually free).
            knownDurationText = resolveDurationText(
                selectedEpisode!!.duration,
                episodeHistory[
                    EpisodeId(selectedSeason.id, selectedEpisode!!.id)
                ]?.durationMs,
                null
            ),
            downloadTitle = episodeDownloadTitle(
                seriesTitle = TitleLanguage.rawTitle(
                    TitleLanguage.usePersianTitles(),
                    series!!.title, series!!.faTitle
                ),
                seasonTitle = selectedSeason.title,
                episodeTitle = selectedEpisode!!.title
            ),
            downloadPosterUrl = selectedEpisode!!.image
                .ifBlank { series!!.image },
            downloadCatalogueRef = DownloadCatalogueRef(
                mediaType = MEDIA_TYPE_SERIES,
                contentId = series!!.id,
                seasonId = selectedSeason.id,
                episodeId = selectedEpisode!!.id,
                title = series!!.title,
                faTitle = series!!.faTitle,
                seasonTitle = selectedSeason.title,
                episodeTitle = selectedEpisode!!.title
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

    // Download menu
    if (showDownloadMenu && downloadSources.isNotEmpty()) {
        DownloadMenu(
            sources = downloadSources,
            // Round 122: episode sources refine to exact sizes.
            episodeContext = true,
            title = downloadTitle,
            posterUrl = downloadPosterUrl,
            catalogueRef = downloadCatalogueRef,
            onOpenDownloads = {
                navController?.let {
                    AppScreens.navigateToSection(
                        it, AppScreens.Downloads.route
                    )
                }
            },
            onDismiss = { showDownloadMenu = false }
        )
    }
    
    // Directly render content without Scaffold since it's already in MainScreen's Scaffold.
    // Round 60, item 5: crossfade loading → content on the
    // cache-miss path; a cache hit starts on content.
    val reducedMotion = rememberReducedMotion()
    Crossfade(
        targetState = series,
        // Round 63: critically-damped spring crossfade;
        // duration 0 = snap under reduced motion.
        animationSpec = NamaMotion.enter(
            duration = if (reducedMotion) 0 else NamaMotion.Standard),
        label = "series-details-load"
    ) { loadedSeries ->
    if (loadedSeries != null) {
        SeriesDetailsContent(
            series = loadedSeries,
            navController = navController,
            seasonsViewModel = seasonsViewModel,
            selection = selection,
            episodeHistory = episodeHistory,
            startedEpisodeIds = startedEpisodeIds,
            onSeasonSelected = ::chooseSeason,
            onQualitySelected = ::chooseQuality,
            onCopyLinks = { links ->
                if (links.isNotEmpty()) {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText(
                        context.getString(R.string.episode_links_clipboard), links.joinToString("\n")
                    ))
                    Toast.makeText(
                        context,
                        context.resources.getQuantityString(
                            R.plurals.episode_links_copied, links.size, links.size
                        ).localizeDigits(LanguageUtils.getSavedLanguage(context)),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onBackClick = { navController.popBackStack() },
            onEpisodeClick = { season, episode ->
                val playable = episode.copy(sources = episode.sources.filter { it.url.isNotBlank() })
                if (playable.sources.isNotEmpty()) {
                    if (playable.sources.size > 1) {
                        selectedEpisode = playable
                        selectedEpisodeSeason = season
                        showSourceDialog = true
                    } else {
                        // Round 34 (item 4): a single resolved source
                        // opens the episode play dialog instead of
                        // playing directly.
                        selectedEpisode = playable
                        selectedEpisodeSeason = season
                        selectedEpisodeSource = playable.sources.first()
                        showEpisodeSourceDialog = true
                    }
                }
            },
            onDownloadClick = { season, episode ->
                val links = episode.sources.filter { it.url.isNotBlank() }
                if (links.isNotEmpty()) {
                    downloadSources = links
                    // Round 100: identify the episode in Downloads.
                    downloadTitle = episodeDownloadTitle(
                        seriesTitle = TitleLanguage.rawTitle(
                            // Non-Compose read: this is a click callback.
                            TitleLanguage.isPersianTitlesEnabled(context),
                            loadedSeries.title, loadedSeries.faTitle
                        ),
                        seasonTitle = season.title,
                        episodeTitle = episode.title
                    )
                    downloadPosterUrl = episode.image
                        .ifBlank { loadedSeries.image }
                    downloadCatalogueRef = DownloadCatalogueRef(
                        mediaType = MEDIA_TYPE_SERIES,
                        contentId = loadedSeries.id,
                        seasonId = season.id,
                        episodeId = episode.id,
                        title = loadedSeries.title,
                        faTitle = loadedSeries.faTitle,
                        seasonTitle = season.title,
                        episodeTitle = episode.title
                    )
                    showDownloadMenu = true
                }
            },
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
                    modifier = Modifier.tvFocusItem("series-back", initial = true)
                        .tvFocusBorder(CircleShape)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back)
                    )
                }
                Text(
                    // Round 60, item 5: while the cache-miss load is
                    // still running this is a loading state, not
                    // "not found" flashing before the page arrives.
                    text = stringResource(
                        if (isLoadingSeries) R.string.loading_movies
                        else R.string.series_not_found),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 24.dp)
                )
            }
        }
    }
    }
}

@Composable
fun SourceOptionsDialog(
    episode: Episode,
    onDismiss: () -> Unit,
    onPlay: (Source) -> Unit,
    /**
     * Round 36: the episode's position in its season (0-based), for the
     * title fallback when the episode has no real title (see below).
     * -1 keeps the old behaviour (title as-is) for callers with no index.
     */
    episodeIndex: Int = -1
) {
    // Quality numbers render in Persian digits in FA locale.
    val language = LanguageUtils.getSavedLanguage(LocalContext.current)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(
            // Round 36: the literal "null" (a JSON null through optString,
            // see isNullLiteral) is no title — show the episode's position
            // in its season ("قسمت: N") instead, like the episode rows do.
            (if (episodeIndex >= 0 && episode.title.isNullLiteral())
                stringResource(R.string.episode_label, (episodeIndex + 1).toString())
            else stringResource(R.string.episode_label, episode.title))
            // Round 13: episode numbers in Persian digits in FA locale.
            .localizeDigits(language),
            // Compact title: a long episode title ellipsises
            // at two lines instead of a huge headline block;
            // the hint below is the subtitle.
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = { Text(stringResource(R.string.choose_quality_play),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant) },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                episode.sources.forEachIndexed { index, source ->
                    val interaction = remember(source.url) { MutableInteractionSource() }
                    val focused by interaction.collectIsFocusedAsState()
                    // Same neutral treatment as the download
                    // picker / DownloadMenu: glass fill +
                    // onSurface in glass styles, never the
                    // bright primary-filled card; DEFAULT
                    // keeps primaryContainer.
                    val glass = LocalVisualStyle.current !=
                        VisualStyle.DEFAULT
                    Button(onClick = { onPlay(source) }, interactionSource = interaction,
                        modifier = (if (index == 0) Modifier.tvDialogInitialFocus() else Modifier)
                            .fillMaxWidth().settingsFocusBorder(focused, RoundedCornerShape(16.dp))
                            .glassBorder(RoundedCornerShape(16.dp)),
                        shape = RoundedCornerShape(16.dp),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = if (glass)
                                glassFill(MaterialTheme.colorScheme.surfaceVariant)
                            else MaterialTheme.colorScheme.primaryContainer,
                            contentColor = if (glass)
                                MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onPrimaryContainer
                        )) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null,
                            modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        // Round 13: file size from the series description's
                        // "حجم:" line, when known. Round 122: that is a
                        // per-quality value, labelled approximate (≈,
                        // range kept) until this source's exact size
                        // is probed; failure keeps the fallback.
                        val exactSize = rememberExactSourceSize(
                            source, shouldProbeExactSize(source, episodeContext = true)
                        )
                        val sizeText = formatLocalizedSizeText(
                            CacheUtils.formatSourceSize(
                                source, language, exactSize
                            ),
                            language
                        )
                        // Round 113, item 2: formatted, never raw —
                        // an embedded "null" token showed verbatim.
                        // Quality/type plus the real container
                        // format («پخش با کیفیت ۷۲۰ · MKV»); an
                        // unlabelled link keeps the plain play
                        // wording with its format beside it. A
                        // numberless teaser's quality comes from
                        // its probed file header, as on its card.
                        val teaserDimensions =
                            rememberTeaserVideoDimensions(source)
                        val qualityLabel = formatSourceQualityLabel(
                            source, language, teaserDimensions
                        )
                        val formatLabel = appendSourceFormat("", source, language)
                        // Bidi-isolated segments: quality ·
                        // format · size keep their order in
                        // FA and EN (no «۵۶۵ MKV مگابایت»).
                        Text(joinBidiMetadataSegments(listOf(
                            (if (qualityLabel.isNotBlank())
                                stringResource(R.string.play_quality,
                                    appendSourceFormat(qualityLabel, source, language))
                                else if (formatLabel.isNotBlank())
                                    joinBidiMetadataSegments(listOf(
                                        stringResource(R.string.play_episode),
                                        formatLabel
                                    ))
                                else stringResource(R.string.play_episode))
                                .localizeDigits(language),
                            sizeText
                        )),
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis)
                    }
                }
                TextButton(onClick = onDismiss,
                    modifier = (if (episode.sources.isEmpty()) Modifier.tvDialogInitialFocus()
                        else Modifier).fillMaxWidth().tvFocusBorder(CircleShape)) {
                    Text(stringResource(R.string.cancel))
                }
            }
        },
        // Round 10: no explicit fill — GlassAlertDialog's defaults apply
        // (glassDialogColor in glass, surface in DEFAULT) and its tonal
        // elevation is forced to 0 in glass styles.
        shape = DialogShape
    )
}

/** Pick one real link; the next step keeps the existing browser/ADM/external-player actions. */
@Composable
fun DownloadMenu(
    sources: List<Source>,
    // Round 122: true when [sources] are one episode's links,
    // so their approximate per-quality sizes refine to exact.
    episodeContext: Boolean = false,
    // The duration already resolved by the caller («1h 27m»
    // shape), shown beside the size in the download options.
    // A teaser link never inherits it — its own duration is
    // probed there instead.
    knownDurationText: String? = null,
    // Round 100: title/poster for the Downloads section, threaded
    // from the movie / series caller through to the download options.
    title: String,
    posterUrl: String?,
    // Round 100 (addition): catalogue identity from the caller,
    // for the Downloads tabs + View details.
    catalogueRef: DownloadCatalogueRef? = null,
    onOpenDownloads: () -> Unit = {},
    onDismiss: () -> Unit
) {
    if (sources.isEmpty()) return
    // Quality/link numbers render in Persian digits in FA locale.
    val language = LanguageUtils.getSavedLanguage(LocalContext.current)
    var selectedSource by remember(sources) {
        mutableStateOf(if (sources.size == 1) sources.first() else null)
    }
    selectedSource?.let { source ->
        SourceDownloadOptions(
            source = source,
            episodeContext = episodeContext,
            knownDurationText = knownDurationText?.takeUnless {
                isTrailerQuality(source.quality)
            },
            title = title,
            posterUrl = posterUrl,
            catalogueRef = catalogueRef,
            onOpenDownloads = onOpenDownloads,
            onDismiss = onDismiss
        )
    } ?: AlertDialog(
        onDismissRequest = onDismiss,
        title = { DialogTitle(stringResource(R.string.media_pick_link),
            Icons.Default.Link) },
        text = { Text(stringResource(R.string.choose_download_link),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant) },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sources.forEachIndexed { index, source ->
                    val interaction = remember(source.url) { MutableInteractionSource() }
                    val focused by interaction.collectIsFocusedAsState()
                    // Round 78, item 7 sweep: primaryContainer is
                    // transparent in glass, so these link rows were
                    // bare text; glass gets the neutral glass fill +
                    // faint border, DEFAULT keeps primaryContainer.
                    val glass = LocalVisualStyle.current != VisualStyle.DEFAULT
                    Button(
                        onClick = { selectedSource = source }, interactionSource = interaction,
                        modifier = (if (index == 0) Modifier.tvDialogInitialFocus() else Modifier)
                            .fillMaxWidth().settingsFocusBorder(focused, RoundedCornerShape(16.dp))
                            .glassBorder(RoundedCornerShape(16.dp)),
                        shape = RoundedCornerShape(16.dp),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = if (glass)
                                glassFill(MaterialTheme.colorScheme.surfaceVariant)
                            else MaterialTheme.colorScheme.primaryContainer,
                            contentColor = if (glass)
                                MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onPrimaryContainer)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null,
                            modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        // Round 13: file size from the description's
                        // "حجم:" line, when known. Round 122: episode
                        // sizes are per-quality approximations (≈,
                        // range kept) until the exact probed size
                        // lands; a teaser probes its exact size too.
                        val exactSize = rememberExactSourceSize(
                            source, shouldProbeExactSize(source, episodeContext)
                        )
                        val sizeText = formatLocalizedSizeText(
                            CacheUtils.formatSourceSize(
                                source, language, exactSize
                            ),
                            language
                        )
                        // Quality/type and real format only —
                        // no redundant «پیوند ۱» / "Link 1".
                        // An unlabelled link names just its
                        // format, and nothing when even that
                        // is unknown (size still shows). A
                        // numberless teaser's quality comes from
                        // its probed file header, as on its card.
                        val teaserDimensions =
                            rememberTeaserVideoDimensions(source)
                        val qualityLabel = formatSourceQualityLabel(
                            source, language, teaserDimensions
                        )
                        Text(joinBidiMetadataSegments(listOf(
                                appendSourceFormat(qualityLabel, source, language)
                                    .localizeDigits(language),
                                sizeText
                            )),
                            modifier = Modifier.weight(1f), maxLines = 2,
                            overflow = TextOverflow.Ellipsis)
                    }
                }
                TextButton(onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().tvFocusBorder(CircleShape)) {
                    Text(stringResource(R.string.cancel))
                }
            }
        },
        // Round 10: no explicit fill — GlassAlertDialog's defaults apply
        // (glassDialogColor in glass, surface in DEFAULT) and its tonal
        // elevation is forced to 0 in glass styles.
        shape = DialogShape
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeriesDetailsContent(
    series: Series,
    seasonsViewModel: SeasonsViewModel,
    selection: SeriesLinkSelection,
    episodeHistory: Map<EpisodeId, PlaybackRecord>,
    startedEpisodeIds: Set<EpisodeId>,
    onSeasonSelected: (Int) -> Unit,
    onQualitySelected: (String) -> Unit,
    onCopyLinks: (List<String>) -> Unit,
    onBackClick: () -> Unit,
    onEpisodeClick: (Season, Episode) -> Unit,
    onDownloadClick: (Season, Episode) -> Unit,
    modifier: Modifier = Modifier,
    navController: NavController? = null
) {
    val context = LocalContext.current
    val selectedSeason = seasonsViewModel.seasons.firstOrNull { it.id == selection.seasonId }
    val episodeRows = remember(selectedSeason) {
        selectedSeason?.let { EpisodeLinkGroups.orderedEpisodes(it.episodes) }.orEmpty()
    }

    // Round 25: the episode links live in a bottom sheet opened from
    // the two action buttons above Genres (phone/tablet). TV keeps
    // the episode list inline — a bottom sheet has no D-pad focus
    // model (same reason GenreSelector keeps the dropdown on TV).
    var linksSheetMode by remember(series.id) { mutableStateOf<LinksSheetMode?>(null) }
    val isTv = DeviceUtils.isTv(context)

    // «مدت میانگین هر قسمت»: mean of real probed/measured
    // regular-episode runtimes (SeriesAverageDuration),
    // computed at background priority once the seasons land
    // and shown in the description details only when the
    // sample earns it; null until then and when it does not.
    var averageDurationMinutes by remember(series.id) {
        mutableStateOf<Int?>(null)
    }
    val seasonsReadyForAverage =
        seasonsViewModel.loadedSeriesId == series.id &&
            !seasonsViewModel.isLoading &&
            seasonsViewModel.errorMessage == null
    LaunchedEffect(
        series.id, seasonsReadyForAverage,
        seasonsViewModel.seasons, episodeHistory
    ) {
        if (seasonsReadyForAverage &&
            seasonsViewModel.seasons.isNotEmpty()
        ) {
            averageDurationMinutes = try {
                computeSeriesAverageDurationMinutes(
                    seasonsViewModel.seasons,
                    knownDurations = episodeHistory.mapValues {
                        it.value.durationMs
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }
    }
    // TV keeps the episode list inline: pre-read its first
    // rows at background priority, as the sheet does on phone.
    rememberEpisodeProbePrefetch(
        episodeRows, selection.quality,
        enabled = isTv && seasonsReadyForAverage
    )

    // Round 25 (F): similar titles, from the item's own genres via the
    // existing genre endpoint (/api/serie/by/filtres). Round 43
    // (item 4): all of the item's genres (at most 5) are pooled and
    // the pool is ranked by SimilarTitlesRanking (round 59: rarity-
    // weighted genres, franchise kinship, shared director/cast,
    // network/country/language, quality/year closeness, diversity
    // re-rank — see utils/SimilarTitlesRanking.kt). The ranker
    // excludes the current item, dedupes, and caps at 10.
    // Round 61 (item 3): the fetch used to run sequentially inside
    // one catch-all, so ONE failing genre request discarded the
    // whole pool and the section vanished as if deleted. Pool
    // fetching is failure-isolated, parallel and self-widening now
    // (utils/SimilarTitlesPool.kt) — including for the followed-
    // series fallback object, which carries no genres and could
    // never show the section before — and the ranking is guarded
    // (rankSimilarSeriesSafely). The section hides only when the
    // catalogue returns nothing at all. Null while loading.
    var similarSeries by remember(series.id) { mutableStateOf<List<Series>?>(null) }
    // Round 71, item 7: user can hide Similar titles in Settings →
    // Advanced → Section display (default shown). Read here, in
    // composable scope, not inside the LazyColumn DSL below.
    remember(context) { SectionVisibilitySettings.ensureLoaded(context) }
    val showSimilarTitles = SectionVisibilitySettings.showSimilarTitles.value
    LaunchedEffect(series.id) {
        val repository = SeriesRepository(context.applicationContext)
        // Genres carried only by the description («موضوع: …»,
        // Game Night) resolve to catalogue genre ids, so the
        // pool fetches those genres and the ranker sees the
        // shared-genre signal instead of gating every
        // unfiltered candidate out and hiding the section.
        val descriptionTitles = descriptionGenreTitles(series.description)
            .filter { title ->
                series.genres.none {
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
        val effectiveSeries = if (resolvedGenres.isEmpty()) series
            else series.copy(genres = series.genres + resolvedGenres)
        val pool = SimilarTitlesPool.fetchPool(
            genreIds = effectiveSeries.genres.map { it.id },
            sourceId = series.id,
            idOf = { it.id }
        ) { genreId ->
            repository.getSeriesBatch(
                page = 0, genreId = genreId, minItems = 12
            ).items
        }
        // Round 65 (item 4): ranking on Default, not the main
        // thread (see SingleMovieScreen).
        similarSeries = withContext(Dispatchers.Default) {
            SimilarTitlesRanking.rankSimilarSeriesSafely(effectiveSeries, pool)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize(),
        // Round 54, item 1: navigation-bar clearance, so the last
        // section scrolls clear of the system buttons while content
        // draws behind the colourless bar (see bottomBarClearance).
        contentPadding = PaddingValues(bottom = bottomBarClearance())
    ) {
        item {
            // Series header: backdrop + foreground poster.
            // Portrait phone: poster backdrop, height =
            // width x 1.0 (a third less than the old 1.5;
            // poster whole/uncropped, centred, faded);
            // tablet/TV: horizontal cover if available.
            // Shared spec/backdrop with movie (DetailsHeader).
            val backdropSpec = currentDetailsBackdropSpec(
                posterUrl = series.image,
                coverUrl = series.cover
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(backdropSpec.height)
            ) {
                // density: poster decode at display size
                // (round 65, item 4; see SingleMovieScreen).
                val density = LocalDensity.current
                DetailsBackdrop(
                    spec = backdropSpec,
                    modifier = Modifier.fillMaxSize()
                )
                
                // Row to contain poster and series details side by side
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    // Foreground series poster: tap opens the full-screen
                    // viewer (Worker A adds Download/Copy buttons at the top
                    // of the viewer). Long-press used to open an Image Options
                    // dialog here; removed in round 5, item 1.
                    // Round 59, item 3 — fixed 2:3 poster box (200dp
                    // tall, ~133dp wide) with centre crop, whatever the
                    // source image's own dimensions: before, only the
                    // height was set and ContentScale.Fit let a
                    // square/wide source render squarer/wider than a
                    // natural portrait poster, squeezing the title
                    // column beside it. Crop fills the box with no
                    // distortion; the surfaceVariant fill shows while
                    // loading / on error instead of an empty gap. Same
                    // fix as the movie details header.
                    var showFullscreenImage by remember { mutableStateOf(false) }

                    Image(
                        painter = rememberAsyncImagePainter(
                            ImageRequest.Builder(LocalContext.current)
                                .data(series.image)
                                .size(
                                    with(density) { 134.dp.roundToPx() },
                                    with(density) { 200.dp.roundToPx() }
                                )
                                .crossfade(NamaMotion.Fast) // round 62: poster lands fast, no lingering fade
                                .build()
                        ),
                        contentDescription = TitleLanguage.displayTitle(TitleLanguage.usePersianTitles(), series.title, series.faTitle),
                        modifier = Modifier
                            .height(200.dp)
                            .aspectRatio(2f / 3f)
                            .tvFocusItem("series-poster")
                            .tvFocusBorder(DetailsPosterShape)
                            .detailsPosterFrame()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { showFullscreenImage = true },
                        contentScale = ContentScale.Crop
                    )

                    if (showFullscreenImage) {
                        FullscreenImageViewer(
                            imageUrl = series.image,
                            title = TitleLanguage.displayTitle(
                                TitleLanguage.usePersianTitles(), series.title, series.faTitle
                            ),
                            onClose = { showFullscreenImage = false }
                        )
                    }

                    // Series details to the right of the poster
                    Column(
                        modifier = Modifier
                            .padding(start = 16.dp)
                            .weight(1f)
                    ) {
                        // Series title. Round 53 (item 7): tapping it
                        // copies the title (the Persian one when
                        // Persian titles are on) in its raw provider
                        // form — the header localises a Persian
                        // title's digits for display, the clipboard
                        // keeps the original digits so it still
                        // matches/searches — with the same Toast
                        // feedback as
                        // the description/link copy actions. Supersedes
                        // round 5's plain, non-copying text. Layout is
                        // unchanged: no padding added, the ripple/focus
                        // border clip to the text bounds. On TV the
                        // title joins the focus order where it sits
                        // (after the poster); the existing
                        // "series-title" focus key now has a real
                        // focusable target.
                        val displayTitle = TitleLanguage.displayTitle(
                            TitleLanguage.usePersianTitles(), series.title, series.faTitle
                        )
                        val rawCopyTitle = TitleLanguage.rawTitle(
                            TitleLanguage.usePersianTitles(), series.title, series.faTitle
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
                                .tvFocusItem("series-title")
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
                        
                        // Round 95: meta with NO box/container
                        // at all — flag + country and year on one
                        // aligned row, seasons/episodes and
                        // rating on the next, text/icons directly
                        // over the backdrop gradient (round 94's
                        // flowing glass bar stranded its dots at
                        // wrapped line starts). Same data/rules:
                        // year 0 omitted, flag toggle honoured,
                        // logical season/episode counting, API
                        // season string fallback while loading,
                        // IMDb stated, zero rating hidden instead of "0.0".
                        val language = LanguageUtils.getSavedLanguage(context)
                        remember(context) { CardDisplaySettings.ensureLoaded(context) }
                        val seasonsLoaded =
                            seasonsViewModel.loadedSeriesId == series.id &&
                                !seasonsViewModel.isLoading &&
                                seasonsViewModel.errorMessage == null
                        val (seasonCount, totalEpisodes) =
                            remember(seasonsViewModel.seasons) {
                                countLogicalSeasonsAndEpisodes(
                                    seasonsViewModel.seasons)
                            }
                        // Round 132: catalogue IMDb rating only —
                        // voter counts, Rotten Tomatoes and the
                        // dataset download are removed (Jason's
                        // order); no lookup, no progress/retry row.
                        val shownRating = series.imdb
                        val showFlag = series.country.isNotEmpty() &&
                            CardDisplaySettings.showDetailsFlag.value
                        val metaSegments = buildList {
                            if (series.country.isNotEmpty()) {
                                add(DetailsMetaSegmentData(
                                    kind = DetailsMetaKind.Country,
                                    text = series.country.joinToString(", ") {
                                        CountryNames.displayCountry(
                                            it.title, language)
                                    },
                                    // The flag itself marks the
                                    // country; the globe only stands
                                    // in when the flag toggle hides it.
                                    icon = if (showFlag) null
                                        else Icons.Default.Public
                                ))
                            }
                            if (series.year > 0) {
                                add(DetailsMetaSegmentData(
                                    kind = DetailsMetaKind.Year,
                                    text = formatYear(series.year, language),
                                    icon = Icons.Default.CalendarMonth
                                ))
                            }
                            if (seasonsLoaded && seasonCount > 0) {
                                add(DetailsMetaSegmentData(
                                    kind = DetailsMetaKind.SeasonsOrDuration,
                                    text = (context.resources.getQuantityString(
                                        R.plurals.series_season_count,
                                        seasonCount, seasonCount
                                    ) + " · " +
                                        context.resources.getQuantityString(
                                            R.plurals.series_episode_count,
                                            totalEpisodes, totalEpisodes
                                        )).localizeDigits(language),
                                    icon = Icons.Default.VideoLibrary
                                ))
                            } else {
                                formatDuration(series.duration)?.let { formatted ->
                                    add(DetailsMetaSegmentData(
                                        kind = DetailsMetaKind.SeasonsOrDuration,
                                        text = formatDurationText(
                                            formatted, language),
                                        icon = Icons.Default.AccessTime
                                    ))
                                }
                            }
                            if (shownRating > 0) {
                                add(DetailsMetaSegmentData(
                                    kind = DetailsMetaKind.Rating,
                                    text = formatRatingOutOf10(
                                        shownRating, language),
                                    // Round 130: no star beside
                                    // the IMDb badge — the badge
                                    // itself marks the rating.
                                    emphasized = true,
                                    isRating = true
                                ))
                            }
                        }
                        val flagContent: @Composable (() -> Unit)? =
                            if (showFlag) {
                                {
                                    DetailsCountryFlags(
                                        countries = series.country,
                                        language = language
                                    )
                                }
                            } else null
                        DetailsMetaBar(
                            segments = metaSegments,
                            flagContent = flagContent)
                    }
                }
                
                // Back button
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .tvFocusItem("series-back", initial = true)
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
                val seriesId = series.id
                
                // Check if series is already favorite. Round 65
                // (item 4): on IO (see SingleMovieScreen).
                LaunchedEffect(seriesId) {
                    isFavorite = withContext(Dispatchers.IO) {
                        StorageUtils.isFavorite(context, seriesId, "series")
                    }
                }
                val favoriteScope = rememberCoroutineScope()
                
                var showRemoveFavoriteDialog by remember { mutableStateOf(false) }
                // Playlist chooser shown right after the heart saves the item.
                var showPlaylistChooser by remember { mutableStateOf(false) }

                if (showPlaylistChooser) {
                    PlaylistChooserDialog(
                        itemId = series.id,
                        itemType = "series",
                        onDismiss = { showPlaylistChooser = false },
                        onSaved = { showPlaylistChooser = false }
                    )
                }

                // Confirmation dialog for removing from favorites
                if (showRemoveFavoriteDialog) {
                    AlertDialog(
                        onDismissRequest = { showRemoveFavoriteDialog = false },
                        title = { DialogTitle(stringResource(R.string.favorite_delete), Icons.Default.Delete, destructive = true) },
                        text = { Text(stringResource(R.string.remove_favorite_confirm_series)) },
                        confirmButton = {
                            TextButton(
                                modifier = Modifier.tvFocusBorder(CircleShape),
                                onClick = {
                                    // Round 65 (item 4): UI first,
                                    // file work on IO, one batched
                                    // playlist write.
                                    isFavorite = false
                                    showRemoveFavoriteDialog = false
                                    android.widget.Toast.makeText(context, context.getString(R.string.removed_from_favorites), android.widget.Toast.LENGTH_SHORT).show()
                                    favoriteScope.launch(Dispatchers.IO) {
                                        StorageUtils.removeFavorite(context, seriesId, "series")
                                        // Also drop it from every playlist, so no stale
                                        // membership survives the un-heart.
                                        StorageUtils.removeFavoriteFromAllGroups(
                                            context, seriesId, "series"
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
                            // Convert series to favorite item
                            val favoriteItem = FavoriteItem(
                                id = series.id,
                                type = "series",
                                title = series.title,
                                description = series.description,
                                year = series.year,
                                imdb = series.imdb,
                                rating = series.rating,
                                duration = series.duration,
                                image = series.image,
                                cover = series.cover,
                                genres = series.genres,
                                country = series.country,
                                faTitle = series.faTitle,
                                addedAt = System.currentTimeMillis()
                            )
                            // Round 65 (item 4): heart flips at
                            // once; write on IO, toast + chooser
                            // follow (see SingleMovieScreen).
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
                    modifier = Modifier.tvFocusItem("series-favorite")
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

                // Round 48 (item 5): follow bell for new-episode
                // notifications, next to the favourite heart. Hidden
                // on TV inside FollowSeriesButton. The baseline comes
                // from the already-loaded seasons so existing episodes
                // never notify.
                FollowSeriesButton(
                    series = series,
                    seasons = seasonsViewModel.seasons,
                    seasonsLoaded = seasonsViewModel.loadedSeriesId == series.id &&
                        !seasonsViewModel.isLoading &&
                        seasonsViewModel.errorMessage == null,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 56.dp)
                )
            }
        }
        
        // Round 25: Watch / Download live here now, above Genres, as
        // two labelled icon buttons — Play opens the episode list in
        // watch mode (a row tap plays), Download opens it in download
        // mode (a row tap downloads). The big inline episode list
        // further down is gone on phone/tablet; the sheet keeps the
        // season/quality selectors, copy-all, season download picker
        // and every episode row with its play / copy / download icons.
        if (!isTv) {
            item {
                WatchDownloadActionsRow(
                    onWatchClick = { linksSheetMode = LinksSheetMode.Watch },
                    onDownloadClick = { linksSheetMode = LinksSheetMode.Download },
                    watchLabel = stringResource(R.string.play_episode),
                    downloadLabel = stringResource(R.string.download_episode),
                    modifier = Modifier.padding(top = 16.dp)
                )
            }
        }

        item {
            // Genres (round 22): see SingleMovieScreen — the chips
            // show every genre; the round-21 denylist is reverted.
            // Round 85, item 1 exception: «چینی ژاپنی» (37) removed
            // UI-wide at Jason's explicit request.
            val apiChipGenres = series.genres.filter { GenreTranslations.isGenreChip(it) }
            // Genres the API payload lacks but the description
            // carries («موضوع: …», hidden in the card, kept in
            // copy) join the chips above the plot summary
            // (Game Night). They have no genre id, so their
            // chips are display-only.
            val chipGenres = apiChipGenres + descriptionGenreTitles(
                series.description
            ).filter { title ->
                apiChipGenres.none {
                    genreTitleKey(it.title) == genreTitleKey(title)
                }
            }.mapIndexed { index, title ->
                Genre(id = -1 - index, title = title)
            }
            if (chipGenres.isNotEmpty()) {
                // Round 128 (item 9): small genre chips, no heading.

                // Genre chips scroll horizontally (round 19): see
                // SingleMovieScreen — round 18's FlowRow stacked
                // the chips one per row because each chip's inner
                // Box used fillMaxSize(). LazyRow again, chips
                // sized by content, end contentPadding so the last
                // chip is never clipped mid-text.
                val genreRowState = rememberLazyListState()
                LazyRow(
                    state = genreRowState,
                    // Edge fade where more genres lie, so a
                    // cut-off chip reads as scrollable.
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
                        .horizontalScrollEdgeFade(
                            genreRowState, fadeWidth = 36.dp
                        ),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(chipGenres) { genre ->
                        // Tapping a genre opens its results screen (round 9):
                        // the route carries the genre id, filtering is by id.
                        // Round 129: one chip surface, one border
                        // (see SingleMovieScreen / DetailsChipSurface).
                        DetailsChipSurface(
                            onClick = if (genre.id > 0) {
                                { navController?.navigate("genre/${genre.id}") }
                            } else null,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier
                                .height(32.dp) // Round 128: small genre chips, uniform movie+series
                                .tvFocusItem("series-genre-${genre.id}")
                                .tvFocusBorder(PillShape)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                // Round 69 (item 1): same genre/
                                // collection icon as the round-68
                                // filter (see movie twin).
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
        }
        
        item {
            // Description (round 14): labelled fields as cards, ordered
            // by importance, with the plot in its own expandable card.
            // The copy button stays pinned at the top of the section and
            // copies it as clean ordered text (round 58). Format fallback (round
            // 16): items whose description has no "فرمت:" line still
            // show their container format, derived from the episode
            // source URLs (recomputed when the seasons load).
            // Set layout direction to RTL for the description text
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                DescriptionDetailsSection(
                    description = series.description,
                    fallbackFormat = remember(seasonsViewModel.seasons) {
                        formatFromSources(
                            seasonsViewModel.seasons.flatMap { season ->
                                season.episodes.flatMap { episode -> episode.sources }
                            }
                        )
                    },
                    fallbackPairs = remember(seasonsViewModel.seasons) {
                        seasonsViewModel.seasons
                            .flatMap { season -> season.episodes.flatMap { episode -> episode.sources } }
                            .embeddedQualitySizePairs()
                    },
                    sourceQualities = remember(seasonsViewModel.seasons) {
                        seasonsViewModel.seasons.flatMap { season ->
                            season.episodes.flatMap { episode ->
                                episode.sources.map { it.quality }
                            }
                        }
                    },
                    headerRating = series.imdb,
                    headerShowsCountry = series.country.isNotEmpty(),
                    headerShowsYear = series.year > 0,
                    // Series header shows seasons/episodes, not
                    // duration, so a مدت زمان row is no duplicate.
                    headerShowsDuration = false,
                    averageDurationMinutes = averageDurationMinutes,
                    // Round 58, item 8: «خلاصه سریال» plot heading.
                    isSeries = true,
                    // Round 58, item 7: heads the copied description
                    // with the raw title (clipboard form, above).
                    copyTitle = TitleLanguage.rawTitle(
                        TitleLanguage.usePersianTitles(), series.title, series.faTitle
                    ),
                    // Round 130: cast/crew card tap opens the
                    // dedicated person-results screen (same
                    // filtered-grid screen type as a genre tap,
                    // Series tab first), pushed over this details
                    // page so Back returns here (see the movie
                    // twin). Explore is not opened.
                    onCreditClick = { name, kind ->
                        navController?.navigate(
                            personResultsRoute(name, kind, isSeries = true)
                        )
                    },
                    modifier = Modifier
                        .padding(start = 16.dp, end = 16.dp, top = 24.dp)
                        .fillMaxWidth()
                )
            }
        }
        
        // Round 25 (F): similar titles sit below Description. The
        // section hides while loading, and after loading only when
        // the catalogue returned nothing at all (round 61, item 3:
        // the pool fetch is failure-isolated and self-widening, so
        // a single failed genre request can no longer hide it).
        if (showSimilarTitles && !similarSeries.isNullOrEmpty()) {
            item {
                SimilarSeriesSection(
                    seriesList = similarSeries!!,
                    navController = navController
                )
            }
        }

        // Round 25: the episode list moved to the bottom sheet above
        // (phone/tablet). TV keeps it inline — a bottom sheet has no
        // D-pad focus model.
        if (isTv) {
            item(key = "episode-header") {
                SeriesEpisodeHeader(
                    seasons = seasonsViewModel.seasons,
                    isLoading = seasonsViewModel.isLoading,
                    errorMessage = seasonsViewModel.errorMessage,
                    selection = selection,
                    onRetry = { seasonsViewModel.loadSeasons(series.id, series.description) },
                    onSeasonSelected = onSeasonSelected,
                    onQualitySelected = onQualitySelected,
                    onCopyLinks = onCopyLinks,
                    onDownloadClick = onDownloadClick,
                    posterUrl = series.image,
                    seriesId = series.id,
                    seriesTitle = series.title,
                    seriesFaTitle = series.faTitle
                )
            }
            if (selectedSeason != null && seasonsViewModel.loadedSeriesId == series.id &&
                !seasonsViewModel.isLoading && seasonsViewModel.errorMessage == null) {
                itemsIndexed(episodeRows,
                    key = { index, episode -> "episode-${selectedSeason.id}-${episode.id}-$index" }
                ) { index, episode ->
                    val episodeId = EpisodeId(selectedSeason.id, episode.id)
                    SeriesEpisodeRow(
                        episode = episode,
                        posterUrl = series.image,
                        focusKey = "episode-${selectedSeason.id}-${episode.id}-$index",
                        episodeIndex = index,
                        selectedQuality = selection.quality,
                        history = episodeHistory[episodeId],
                        legacyStarted = episodeId in startedEpisodeIds,
                        onPlay = { chosen -> onEpisodeClick(selectedSeason, chosen) },
                        onDownload = { chosen -> onDownloadClick(selectedSeason, chosen) },
                        onCopyLinks = onCopyLinks
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    linksSheetMode?.let { mode ->
        SeriesLinksBottomSheet(
            series = series,
            seasonsViewModel = seasonsViewModel,
            selection = selection,
            selectedSeason = selectedSeason,
            episodeRows = episodeRows,
            episodeHistory = episodeHistory,
            startedEpisodeIds = startedEpisodeIds,
            mode = mode,
            onSeasonSelected = onSeasonSelected,
            onQualitySelected = onQualitySelected,
            onCopyLinks = onCopyLinks,
            onEpisodeClick = onEpisodeClick,
            onDownloadClick = onDownloadClick,
            onRetry = { seasonsViewModel.loadSeasons(series.id, series.description) },
            onDismissRequest = { linksSheetMode = null }
        )
    }
}

fun openUrlSeries(context: Context, url: String) {
    DownloadUtils.openUrl(context, url)
}

// Round 25 (F): "Similar titles" carousel below Description — the
// series twin of SingleMovieScreen's SimilarMoviesSection. Same rules:
// header text is R.string.similar_titles, same
// CompactPosterCard as the grids and rows, same save-to-file-first
// then navigate order (details screens load only from file).
@Composable
private fun SimilarSeriesSection(
    seriesList: List<Series>,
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
    // Round 61, item 3: one root Column for header + row. This
    // section is a LazyColumn item, where two top-level roots are
    // placed overlapping instead of stacked — the header sat on
    // top of the cards' upper edge.
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    // Round 69 (item 8): «عناوین مشابه» heading icon.
    SectionHeading(
        text = title,
        icon = Icons.Default.VideoLibrary,
        modifier = Modifier.padding(start = 16.dp, top = 24.dp, end = 16.dp)
    )
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(seriesList, key = { it.id }) { similar ->
            Box(Modifier.width(posterWidth)) {
                CompactPosterCard(
                    title = similar.title, image = similar.image,
                    imdb = similar.imdb, year = similar.year,
                    typeLabel = stringResource(R.string.card_series),
                    focusKey = "similar-series-${similar.id}",
                    faTitle = similar.faTitle, countries = similar.country,
                    favoriteMenu = posterFavorites.menuFor(similar),
                    showBookmarkBadge = true,
                    onClick = {
                        StorageUtils.saveSeriesToFile(context, similar)
                        navController?.navigate("single_series/${similar.id}")
                    }
                )
            }
        }
    }
    }
}

