package com.namaplay.app.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.namaplay.app.R
import com.namaplay.app.components.BookmarkBadge
import com.namaplay.app.components.PosterFavoriteState
import com.namaplay.app.components.rememberPosterFavorites
import com.namaplay.app.components.settingsFocusBorder
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.data.model.HomeSlide
import com.namaplay.app.ui.home.HomeBannerViewModel
import com.namaplay.app.ui.theme.NamaMotion
import com.namaplay.app.ui.theme.glassBorder
import com.namaplay.app.ui.theme.pressScale
import com.namaplay.app.ui.theme.glassFill
import com.namaplay.app.utils.formatRating
import com.namaplay.app.utils.CardDisplaySettings
import com.namaplay.app.utils.SectionVisibilitySettings
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.utils.localizeDigits
import com.namaplay.app.utils.TitleLanguage
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import androidx.compose.material.icons.filled.Refresh

/**
 * Round 59, item 4 — banner page transform. Neighbouring pages sit
 * slightly smaller (scale 0.96 at a full page away) and grow as
 * they settle into place, so the peek at the row edge reads as
 * depth, not as a cropped second banner. Round 83, items 3+4:
 * the alpha dim that went with it (0.72 at a full page away) is
 * removed — washed/dim content is the defect class Jason
 * rejects, and the carousel must sit at full opacity at rest and
 * through the swipe/auto-advance; scale + parallax carry the
 * depth alone. The offset is read inside the graphicsLayer
 * block, so scrolling invalidates only the page layers — no
 * recomposition, no layout.
 */
private fun Modifier.bannerPageTransform(pagerState: PagerState, page: Int): Modifier =
    graphicsLayer {
        val offset = ((pagerState.currentPage - page) +
            pagerState.currentPageOffsetFraction).coerceIn(-1f, 1f)
        val distance = abs(offset)
        val scale = 1f - 0.04f * distance
        scaleX = scale
        scaleY = scale
        alpha = 1f
    }

/**
 * Round 59, item 4 — backdrop parallax: the image is scaled 1.08 and
 * drifts against the page motion (±18dp), so the photo lags the card
 * as it slides — the modern carousel depth cue. The 1.08 scale is
 * what keeps the drift from ever exposing the card edge. Transform
 * only, read in the layer block like [bannerPageTransform].
 */
private fun Modifier.bannerImageParallax(pagerState: PagerState, page: Int): Modifier =
    graphicsLayer {
        val offset = ((pagerState.currentPage - page) +
            pagerState.currentPageOffsetFraction).coerceIn(-1f, 1f)
        // Round 135: no parallax crop — backdrop complete.
        scaleX = 1f
        scaleY = 1f
        translationX = 0f
    }

/** Round 59, item 4: title/meta sink slightly as their page
 *  leaves. Round 83, items 3+4: no alpha fade with it (was
 *  0.45 at a full page away) — text stays full opacity, the
 *  sink alone carries the motion. */
private fun Modifier.bannerTextTransform(pagerState: PagerState, page: Int): Modifier =
    graphicsLayer {
        val offset = ((pagerState.currentPage - page) +
            pagerState.currentPageOffsetFraction).coerceIn(-1f, 1f)
        alpha = 1f
        translationY = abs(offset) * 8.dp.toPx()
    }

/**
 * Round 81, item 5 — phone carousel geometry, pure values so the
 * wider/modern proportions are unit-testable
 * (HomeBannerTest).
 *
 * The banner sits inside the Explore grid, whose content padding
 * is already 16dp; the pager's own 16dp content padding stacked
 * on top, so the card was inset 32dp from the screen edge while
 * the header pill and poster grid sit at 16dp — the narrow,
 * tall card in Jason's screenshot (296dp high on a ~328dp width,
 * almost square for a backdrop). The pager padding is now 10dp
 * (card 12dp wider, 26dp total inset — still detached from the
 * grid edge, slightly wider as asked, not full-bleed), the
 * height 272dp (a cinematic ~1.3:1 instead of ~1.1:1, backdrop
 * crops wider), page spacing 6dp so the neighbouring slide still
 * peeks 4dp past the padding, and the corner radius 28dp to
 * match the softer modern chrome. Title, type chip, rating,
 * details action, indicators, auto-advance and the TV banner are
 * unchanged.
 */
internal object HomeBannerGeometry {
    // Round 136: the fixed 380dp box + Fit letterboxed every
    // slide (landscape covers got black bands top/bottom,
    // portrait posters pillarboxed at the sides — Jason's
    // screenshots). Like the reference hero, the phone card
    // height follows the screen width and draws the POSTER
    // with Crop anchored to the top, so the image always
    // fills the card — no black bands at any aspect ratio,
    // heads stay, only the gradient/title/button-covered
    // bottom strip crops.
    // Round 138, item 3: height reduced ~10% from round 136's
    // 1.15x width to 1.035x (1.15 x 0.90), clamp likewise
    // 345..520 -> 311..468. Crop + TopCenter unchanged, so
    // the shorter card still fills edge to edge.
    const val PHONE_PADDING_DP = 0
    const val PHONE_PAGE_SPACING_DP = 8
    const val CORNER_RADIUS_DP = 28

    /** Phone card height for a [screenWidthDp]-wide screen. */
    fun phoneHeightDp(screenWidthDp: Int): Int =
        (screenWidthDp * 1.035f).roundToInt().coerceIn(311, 468)

    /** Neighbour peek past the pager padding, dp. */
    val peekDp: Int get() = PHONE_PADDING_DP - PHONE_PAGE_SPACING_DP

    /** Card width for a pager viewport [viewportWidthDp] wide. */
    fun cardWidthDp(viewportWidthDp: Int): Int =
        viewportWidthDp - PHONE_PADDING_DP * 2
}

/**
 * Round 59, item 4 — pill indicators that morph continuously with
 * the scroll position instead of jumping on page change: the active
 * pill stretches to 22dp and takes the primary colour in proportion
 * to how settled its page is, the incoming pill grows as you swipe.
 * Reading the pager offset here recomposes only this small row.
 * [wrap] is the TV infinite pager (position taken modulo the slide
 * count, distance measured the short way around).
 */
@Composable
private fun BannerIndicators(pagerState: PagerState, count: Int, wrap: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    val inactive = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val rawPosition = pagerState.currentPage + pagerState.currentPageOffsetFraction
    val position = if (wrap && count > 0) {
        ((rawPosition % count) + count) % count
    } else rawPosition.coerceIn(0f, (count - 1).coerceAtLeast(0).toFloat())
    Row(verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { index ->
            val linear = abs(index - position)
            val distance = if (wrap) minOf(linear, count - linear) else linear
            val closeness = (1f - distance).coerceIn(0f, 1f)
            Box(Modifier.padding(horizontal = 3.dp)
                .width((6f + 16f * closeness).dp).height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(lerp(inactive, primary, closeness)))
        }
    }
}

/**
 * Featured carousel above the catalogue.
 *
 * @param typeFilter "movie" shows movie slides only, "series" series slides
 * only, null (default) keeps the mixed feed. The repository still fetches
 * both feeds; filtering here keeps each section's carousel on-type.
 */
@Composable
fun HomeBanner(navController: NavController?, viewModel: HomeBannerViewModel = viewModel(),
    typeFilter: String? = null) {
    val posterFavorites = rememberPosterFavorites()
    val context = LocalContext.current
    val isTv = remember(context) { DeviceUtils.isTv(context) }
    // Round 71, item 7: user can hide the Explore carousel in
    // Settings → Advanced → Section display (default shown).
    // Gating here covers Movies + Series, phone and TV alike.
    remember(context) { SectionVisibilitySettings.ensureLoaded(context) }
    if (!SectionVisibilitySettings.showExploreCarousel.value) return
    // Filter at the carousel, not in the shared ViewModel: Movies and Series
    // each use their own HomeBannerViewModel instance.
    val slides = remember(viewModel.slides, typeFilter) {
        when (typeFilter) {
            "movie" -> viewModel.slides.filterIsInstance<HomeSlide.MovieSlide>()
            "series" -> viewModel.slides.filterIsInstance<HomeSlide.SeriesSlide>()
            else -> viewModel.slides
        }
    }
    if (isTv) {
        TvHomeBanner(viewModel, slides)
        return
    }
    Box(Modifier.fillMaxWidth()) {
        // Phone only (TV returned above): round-81 geometry, see
        // HomeBannerGeometry. The old isTv branches here were dead
        // code since the TvHomeBanner split.
        val bannerPadding = HomeBannerGeometry.PHONE_PADDING_DP.dp
        // Round 136 (gemini-helium review): on wide screens
        // (tablet/landscape) a portrait poster in a capped
        // tall box crops severely — use the wide cover with
        // a banner height instead.
        val screenWidthDp = LocalConfiguration.current.screenWidthDp
        val wideBanner = screenWidthDp >= 600
        val bannerHeight = if (wideBanner) {
            (screenWidthDp * 0.5f).roundToInt().coerceIn(300, 520).dp
        } else {
            HomeBannerGeometry.phoneHeightDp(screenWidthDp).dp
        }
        when {
            viewModel.isLoading && slides.isEmpty() -> BannerShimmer(
                bannerHeight, bannerPadding,
                HomeBannerGeometry.CORNER_RADIUS_DP.dp)
            viewModel.hasError && slides.isEmpty() -> {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.home_banner_error),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f))
                    Button(onClick = viewModel::load,
                        modifier = Modifier.tvFocusItem("banner-retry").tvFocusBorder(CircleShape)) {
                        Icon(Icons.Default.Refresh, contentDescription = null,
                            modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.retry))
                    }
                }
            }
            slides.isEmpty() -> Text(stringResource(R.string.home_banner_empty),
                modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> {
                val pagerState = rememberPagerState(pageCount = { slides.size })
                val scope = rememberCoroutineScope()
                var touching by remember { mutableStateOf(false) }
                var prevFocused by remember { mutableStateOf(false) }
                var nextFocused by remember { mutableStateOf(false) }
                // Several pager pages may be composed at once. Track the focused slide,
                // not a shared Boolean that an offscreen page can clear.
                var focusedSlideKey by remember { mutableStateOf<String?>(null) }
                val paused = touching || prevFocused || nextFocused || focusedSlideKey != null
                LaunchedEffect(pagerState, slides.size, paused) {
                    if (slides.size > 1 && !paused) {
                        while (true) {
                            // Round 30 — 5s per slide was too slow, but not
                            // too fast either (Jason): 3.5s is noticeably
                            // faster yet leaves each title readable.
                            delay(3_500)
                            if (!pagerState.isScrollInProgress) {
                                pagerState.animateScrollToPage(
                                    (pagerState.currentPage + 1) % slides.size,
                                    animationSpec = NamaMotion.enter(duration = 400) // round 63: soft full-page spring glide (ζ 0.95 / k 380)
                                )
                            }
                        }
                    }
                }
                Column(modifier = Modifier.fillMaxWidth().pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        touching = true
                        try { waitForUpOrCancellation() } finally { touching = false }
                    }
                }) {
                    // Round 59, item 4: snap settle on the shared
                    // spring with a lower positional threshold (0.35
                    // of a page commits the swipe, was the 0.5
                    // default). Round 81, item 5: pageSpacing 6dp
                    // against the 10dp padding, so the neighbour
                    // still peeks 4dp — with the scale/alpha
                    // transform below, the peek reads as the next
                    // slide waiting (see HomeBannerGeometry).
                    HorizontalPager(state = pagerState, contentPadding = PaddingValues(horizontal = bannerPadding),
                        pageSpacing = HomeBannerGeometry.PHONE_PAGE_SPACING_DP.dp,
                        flingBehavior = PagerDefaults.flingBehavior(
                            state = pagerState,
                            snapAnimationSpec = NamaMotion.snapSpring(),
                            snapPositionalThreshold = 0.35f
                        ),
                        modifier = Modifier.fillMaxWidth().height(bannerHeight)) { page ->
                        val slide = slides[page]
                        val shape = RoundedCornerShape(
                            HomeBannerGeometry.CORNER_RADIUS_DP.dp)
                        Box(modifier = Modifier.fillMaxSize()
                            .bannerPageTransform(pagerState, page)
                            .clip(shape).glassBorder(shape)) {
                            // Round 136: poster (not the mixed-aspect
                            // cover), Crop anchored top — fills the
                            // card at every aspect ratio, heads stay,
                            // only the gradient-covered bottom crops.
                            AsyncImage(
                                model = if (wideBanner) slide.backdrop
                                    else slide.poster,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                alignment = if (wideBanner) Alignment.Center
                                    else Alignment.TopCenter,
                                modifier = Modifier.fillMaxSize()
                                    .bannerImageParallax(pagerState, page)
                                    .background(glassFill(MaterialTheme.colorScheme.surfaceVariant)))
                            // Round 25 — three-stop scrim: the old two-stop
                            // gradient (0.14 → 0.86) darkened the top of the
                            // backdrop for no reason and jumped straight to
                            // near-black at the bottom. The mid stop keeps
                            // the backdrop visible longer and eases into the
                            // text zone, so the title sits on a smooth fade
                            // instead of a hard dark band. This is a scrim
                            // over a photo, not a glass highlight.
                            Box(Modifier.fillMaxSize().background(
                                Brush.verticalGradient(
                                    0f to MaterialTheme.colorScheme.background.copy(alpha = 0.05f),
                                    0.55f to MaterialTheme.colorScheme.background.copy(alpha = 0.35f),
                                    1f to MaterialTheme.colorScheme.background.copy(alpha = 0.92f)
                                )))
                            BannerBookmarkBadge(
                                slide, posterFavorites,
                                Modifier.align(Alignment.TopStart)
                                    .padding(12.dp)
                            )
                            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth()
                                .bannerTextTransform(pagerState, page)
                                .padding(horizontal = 20.dp, vertical = 18.dp)) {
                                Text(TitleLanguage.displayTitle(TitleLanguage.usePersianTitles(), slide.title, slide.faTitle), style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold, maxLines = 2,
                                    overflow = TextOverflow.Ellipsis, color = Color.White)
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    // Round 25 — the type is a small
                                    // translucent pill now, not bare text on
                                    // the photo: it reads at a glance and
                                    // matches the rating chip language.
                                    // Round 70, item 2: type pill + rating follow the
                                    // Advanced card-display toggles, like poster cards.
                                    remember(context) { CardDisplaySettings.ensureLoaded(context) }
                                    if (CardDisplaySettings.showType.value) {
                                        Text(stringResource(if (slide is HomeSlide.MovieSlide) R.string.movies else R.string.series),
                                            style = MaterialTheme.typography.labelMedium, color = Color.White,
                                            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                                .background(Color.White.copy(alpha = 0.16f))
                                                .padding(horizontal = 8.dp, vertical = 3.dp))
                                    }
                                    if (slide.imdb > 0 && CardDisplaySettings.showRating.value) {
                                        // Round 81, item 5: rating in
                                        // the same glass chip as the
                                        // type pill (star + value),
                                        // instead of bare text on the
                                        // photo. Value and Persian
                                        // digits unchanged
                                        // (formatRating localises).
                                        Row(verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                                .background(Color.White.copy(alpha = 0.16f))
                                                .padding(horizontal = 8.dp, vertical = 3.dp)) {
                                            Icon(Icons.Default.Star, contentDescription = null,
                                                tint = Color(0xFFFFCA28), modifier = Modifier.size(16.dp))
                                            Text(formatRating(slide.imdb, LanguageUtils.getSavedLanguage(context)),
                                                style = MaterialTheme.typography.labelMedium, color = Color.White)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                val detailsInteraction = remember { MutableInteractionSource() }
                                Button(onClick = {
                                    when (slide) {
                                        is HomeSlide.MovieSlide -> {
                                            StorageUtils.saveMovieToFile(context, slide.movie)
                                            navController?.navigate("single_movie/${slide.movie.id}")
                                        }
                                        is HomeSlide.SeriesSlide -> {
                                            StorageUtils.saveSeriesToFile(context, slide.series)
                                            navController?.navigate("single_series/${slide.series.id}")
                                        }
                                    }
                                }, interactionSource = detailsInteraction,
                                    modifier = Modifier.tvFocusItem("banner-details-${slide.key}")
                                    .pressScale(detailsInteraction)
                                    .onFocusChanged {
                                        if (it.isFocused) focusedSlideKey = slide.key
                                        else if (focusedSlideKey == slide.key) focusedSlideKey = null
                                    }
                                    .settingsFocusBorder(focusedSlideKey == slide.key, CircleShape)) {
                                    Text(stringResource(R.string.home_banner_details))
                                }
                            }
                        }
                    }
                    // Round 25 — pill indicators: the active dot stretches
                    // into a 22dp pill (the modern carousel cue), inactive
                    // dots stay 6dp but dimmer, so the current slide is
                    // unmistakable without the dots growing.
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        if (isTv && slides.size > 1) {
                            IconButton(onClick = { scope.launch {
                                pagerState.animateScrollToPage((pagerState.currentPage - 1 + slides.size) % slides.size)
                            } }, modifier = Modifier.tvFocusItem("banner-previous")
                                .onFocusChanged { prevFocused = it.isFocused }
                                .settingsFocusBorder(prevFocused, CircleShape)) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.home_banner_previous),
                                    tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        BannerIndicators(pagerState, slides.size, wrap = false)
                        if (isTv && slides.size > 1) {
                            IconButton(onClick = { scope.launch {
                                pagerState.animateScrollToPage((pagerState.currentPage + 1) % slides.size)
                            } }, modifier = Modifier.tvFocusItem("banner-next")
                                .onFocusChanged { nextFocused = it.isFocused }
                                .settingsFocusBorder(nextFocused, CircleShape)) {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = stringResource(R.string.home_banner_next),
                                    tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Bookmark mark on a banner slide, only when bookmarked. */
@Composable
private fun BannerBookmarkBadge(
    slide: HomeSlide,
    posterFavorites: PosterFavoriteState,
    modifier: Modifier = Modifier
) {
    val bookmarked = when (slide) {
        is HomeSlide.MovieSlide -> posterFavorites.isFavorite(slide.movie)
        is HomeSlide.SeriesSlide -> posterFavorites.isFavorite(slide.series)
    }
    if (bookmarked) BookmarkBadge(modifier)
}

/** Decorative TV carousel: it never enters the D-pad focus tree. */
@Composable
private fun TvHomeBanner(viewModel: HomeBannerViewModel, slides: List<HomeSlide>) {
    val posterFavorites = rememberPosterFavorites()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val padding = maxOf(maxWidth * 0.14f, (maxWidth - 850.dp) / 2)
        val height = (maxWidth - padding * 2) * (7f / 16f)
        val edgeFadeWidth = maxWidth * 0.12f
        when {
            viewModel.isLoading && slides.isEmpty() -> BannerShimmer(height, padding)
            viewModel.hasError && slides.isEmpty() -> Text(stringResource(R.string.home_banner_error),
                modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            slides.isEmpty() -> Text(stringResource(R.string.home_banner_empty),
                modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> {
                val initialPage = remember(slides.size) { (Int.MAX_VALUE / 2 / slides.size) * slides.size }
                val pager = androidx.compose.runtime.key(slides.size) {
                    rememberPagerState(initialPage = initialPage, pageCount = { Int.MAX_VALUE })
                }
                LaunchedEffect(pager, slides.size) {
                    if (slides.size > 1) while (true) {
                        // Round 30 — 5s per slide was too slow, but not
                        // too fast either (Jason): 3.5s is noticeably
                        // faster yet leaves each title readable.
                        delay(3_500)
                        if (pager.currentPage == Int.MAX_VALUE - 1) pager.scrollToPage(initialPage)
                        else pager.animateScrollToPage(pager.currentPage + 1,
                            animationSpec = NamaMotion.enter(duration = 400)) // round 63: soft full-page spring glide
                    }
                }
                Column {
                    Box(Modifier.fillMaxWidth().height(height)) {
                        HorizontalPager(state = pager, userScrollEnabled = false,
                            contentPadding = PaddingValues(horizontal = padding), pageSpacing = 10.dp,
                            modifier = Modifier.fillMaxSize().focusProperties { canFocus = false }) { page ->
                            val slide = slides[page % slides.size]
                            val shape = RoundedCornerShape(24.dp)
                            Box(Modifier.fillMaxSize()
                                .bannerPageTransform(pager, page)
                                .clip(shape).glassBorder(shape)) {
                                AsyncImage(model = slide.backdrop, contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                        .bannerImageParallax(pager, page)
                                        .background(glassFill(MaterialTheme.colorScheme.surfaceVariant)))
                                // Round 25 — same three-stop scrim as the
                                // phone banner (see the note there).
                                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.06f),
                                    0.55f to Color.Black.copy(alpha = 0.32f),
                                    1f to Color.Black.copy(alpha = 0.88f)
                                )))
                                BannerBookmarkBadge(
                                    slide, posterFavorites,
                                    Modifier.align(Alignment.TopStart)
                                        .padding(16.dp)
                                )
                                Column(Modifier.align(Alignment.BottomStart).fillMaxWidth()
                                    .bannerTextTransform(pager, page)
                                    .padding(horizontal = 20.dp, vertical = 18.dp)) {
                                    Text(TitleLanguage.displayTitle(TitleLanguage.usePersianTitles(), slide.title, slide.faTitle), style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold, maxLines = 2,
                                        overflow = TextOverflow.Ellipsis, color = Color.White)
                                    Spacer(Modifier.height(8.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        // Round 70, item 2: type pill + rating
                                        // follow the Advanced card-display
                                        // toggles, like poster cards.
                                        val bannerContext = LocalContext.current
                                        remember(bannerContext) {
                                            CardDisplaySettings.ensureLoaded(bannerContext)
                                        }
                                        if (CardDisplaySettings.showType.value) {
                                            Text(stringResource(if (slide is HomeSlide.MovieSlide) R.string.movies else R.string.series),
                                                style = MaterialTheme.typography.labelMedium, color = Color.White,
                                                modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                                    .background(Color.White.copy(alpha = 0.16f))
                                                    .padding(horizontal = 8.dp, vertical = 3.dp))
                                        }
                                        if (slide.imdb > 0 && CardDisplaySettings.showRating.value) {
                                            Icon(Icons.Default.Star, contentDescription = null,
                                                tint = Color(0xFFFFCA28), modifier = Modifier.size(16.dp))
                                            Text(formatRating(slide.imdb, LanguageUtils.getSavedLanguage(LocalContext.current)),
                                                style = MaterialTheme.typography.labelMedium, color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                        val background = MaterialTheme.colorScheme.background.copy(alpha = 1f)
                        Box(Modifier.align(Alignment.CenterStart).width(edgeFadeWidth).height(height)
                            .background(Brush.horizontalGradient(listOf(background, Color.Transparent))))
                        Box(Modifier.align(Alignment.CenterEnd).width(edgeFadeWidth).height(height)
                            .background(Brush.horizontalGradient(listOf(Color.Transparent, background))))
                    }
                    // Round 25 — pill indicators, same as the phone banner.
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center) {
                        BannerIndicators(pager, slides.size, wrap = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun BannerShimmer(
    height: Dp,
    horizontalPadding: Dp,
    // Phone card radius (round 81); TV keeps its 24dp card.
    cornerRadius: Dp = 24.dp
) {
    val scheme = MaterialTheme.colorScheme
    val transition = rememberInfiniteTransition(label = "bannerShimmer")
    val offset by transition.animateFloat(-350f, 350f,
        infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "gradient")
    // Round 10: the shimmer is a loading placeholder over the glass
    // backdrop — its stops use the single glass fill, not solid variant.
    Box(Modifier.fillMaxWidth().padding(horizontal = horizontalPadding)
        .height(height).clip(RoundedCornerShape(cornerRadius))
        .background(Brush.linearGradient(listOf(glassFill(scheme.surfaceVariant),
            scheme.onSurface.copy(alpha = 0.16f), glassFill(scheme.surfaceVariant)),
            start = Offset(offset, 0f), end = Offset(offset + 340f, 320f))))
}
