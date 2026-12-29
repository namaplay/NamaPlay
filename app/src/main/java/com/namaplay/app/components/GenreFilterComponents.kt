package com.namaplay.app.components

import com.namaplay.app.utils.cachedRegex

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FiberNew
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.HourglassFull
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.CrisisAlert
import androidx.compose.material.icons.filled.LocalMovies
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Castle
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Sd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SentimentVerySatisfied
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Stadium
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.platform.LocalConfiguration
import com.namaplay.app.ui.theme.GlassCard as Card
import com.namaplay.app.ui.theme.PillShape
import com.namaplay.app.ui.theme.SmallCardShape
import com.namaplay.app.ui.theme.GlassAlertDialog as AlertDialog
import com.namaplay.app.ui.theme.glassDialogColor
import com.namaplay.app.ui.theme.glassFill
import com.namaplay.app.ui.theme.glassControlChipBorder
import com.namaplay.app.ui.theme.glassFilterChipColors
import com.namaplay.app.ui.theme.LocalVisualStyle
import com.namaplay.app.ui.theme.NamaMotion
import com.namaplay.app.ui.theme.VisualStyle
import androidx.compose.material3.CardDefaults
import com.namaplay.app.ui.theme.GlassDropdownMenu as DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.namaplay.app.data.model.ContentTypeFilter
import com.namaplay.app.data.model.Country
import com.namaplay.app.data.model.DurationFilter
import com.namaplay.app.data.model.ExploreFilters
import com.namaplay.app.data.model.FilterType
import com.namaplay.app.data.model.Genre
import com.namaplay.app.data.model.LanguageFilterValues
import com.namaplay.app.data.model.QualityFilter
import com.namaplay.app.data.model.SeriesStatusFilter
import com.namaplay.app.data.model.PopularActors
import com.namaplay.app.data.model.PopularDirectors
import com.namaplay.app.data.model.StreamingPlatforms
import com.namaplay.app.data.model.normalizeActorText
import com.namaplay.app.data.repository.CountryNames
import com.namaplay.app.data.repository.GenreTranslations
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.localizeDigits
import com.namaplay.app.utils.localizeTitleDigits
import com.namaplay.app.utils.toLatinDigits
import com.namaplay.app.R
import com.namaplay.app.navigation.tvDialogInitialFocus
import com.namaplay.app.navigation.tvFocusItem
import coil.compose.AsyncImage
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.ui.theme.AppModalBottomSheet

/**
 * Round 22 — genre ids that are curated lists / collections rather than
 * genres, shown in the separate "Collections" filter (مجموعه‌ها) in
 * [GenreFilterSection]. Nothing is deleted anywhere: every id here is
 * ALSO still a genre chip on details pages. Round 23: they are NO
 * longer in the All Genres picker either — they live in the
 * Collections filter only, so the picker no longer duplicates them
 * (see [pickerGenres] in [GenreFilterSection]). Ids verified live against
 * /api/genre/all on 2026-12-08 (50 genres); titles are NEVER hardcoded
 * — the picker resolves them from the [genres] list the API returns, so
 * a title spelling change or a new award year shows up automatically
 * (Oscar / Golden Globe years are matched by id, and the generic
 * patterns in [GenreTranslations] already translate any year).
 *
 * Included (17):
 * - Curated lists: 32 "250 برتر تاریخ", 18 "محبوب ترین ها",
 *   22 "پیشنهاد سردبیر", 25 "بیشترین دانلود ها", 27 "سریال های برتر",
 *   31 "سریال های بروز شده", 16 "تازه های باحال" (shown as
 *   «تازه‌های منتخب» / "Fresh Picks" since round 78, item 5),
 *   49 "پیشنهادی هفته", 50 "بهترین ها در 5 ماه گذشته"
 * - Award years (every year present in the genre list):
 *   46/53/54/56/60 اسکار 2021/2023/2024/2025/2026,
 *   55/59 گلدن گلوب 2024/2025
 * - 24 "مسابقات ورزشی" (Sports Competitions)
 * Deliberately NOT here: the country/language rows (35/36/37/38/47/52/
 * 57/58 — already covered by the country and language filters),
 * 40 "آخر الزمانی" (a theme/genre, kept as a genre only),
 * 48 "پخش زنده" and 51 "صوتی" (a medium/format, not a title list).
 */
val COLLECTION_GENRE_IDS: Set<Int> = setOf(
    32, 18, 22, 25, 27, 31, 16, 49, 50,
    46, 53, 54, 56, 60, 55, 59,
    24
)

/** The collection entries present in the live genre list, in API order. */
private fun collectionGenres(genres: List<Genre>): List<Genre> =
    genres.filter { it.id in COLLECTION_GENRE_IDS }

// ---------------------------------------------------------------------------
// Round 68 — filter icons / flags / network logos (Jason: «در بخش
// فیلترها داخل فیلترهای ژانرها و کشورها و وضعیت و مرتب سازی از آیکون
// و پرچم های مناسب استفاده کن برای فیلتر شبکه ها هم از لوگوهای
// خودشان استفاده بشه», plus the Collections filter and then ALL
// remaining filters). Every picker row (phone sheet + TV dropdown),
// All-Filters chip and active-filter chip carries a leading visual:
// a Material icon (material-icons-extended, already a dependency),
// a real country flag, or the network's own logo. Behaviour, order
// and selection semantics are untouched — display only.
// ---------------------------------------------------------------------------

/** Leading visual for one filter option / chip. */
sealed interface FilterLeading {
    /** A Material icon (genre, collection, status, sort, ...). */
    data class Icon(val icon: ImageVector) : FilterLeading

    /** A catalogue country's real flag (server image; Iran is the
     * bundled Lion and Sun — see [CountryFlagVisual]). */
    data class CountryFlag(val country: Country) : FilterLeading

    /** The bundled Lion and Sun flag (Persian language row). */
    data object IranFlag : FilterLeading

    /** An emoji flag (language rows; never Iran — that is [IranFlag]). */
    data class FlagEmoji(val emoji: String) : FilterLeading

    /** A network's own bundled logo (see [NETWORK_LOGO_DRAWABLES]). */
    data class NetworkLogo(val platformId: String) : FilterLeading
}

/**
 * Round 68 — each network's OWN logo, bundled offline as
 * `res/drawable-nodpi/network_<id>.png` (sourced from the networks'
 * logo files on Wikimedia/Wikipedia, trimmed and quantised;
 * 40 logos ≈ 122 KB total, no host dependency — Imgur is filtered
 * in Iran and is not used). Every logo was verified on a labelled
 * contact sheet and reads on the matte light tile
 * [NetworkLogoVisual] draws (most wordmarks are dark/colour on
 * transparent, so the tile keeps them readable in glass + DEFAULT,
 * light + dark). A platform id missing here (a future network)
 * falls back to a clean monogram tile — never a fake logo.
 */
internal val NETWORK_LOGO_DRAWABLES: Map<String, Int> = mapOf(
    "netflix" to R.drawable.network_netflix,
    "tencent-video" to R.drawable.network_tencent_video,
    "iqiyi" to R.drawable.network_iqiyi,
    "amazon-prime-video" to R.drawable.network_amazon_prime_video,
    "mango-tv" to R.drawable.network_mango_tv,
    "youku" to R.drawable.network_youku,
    "bbc" to R.drawable.network_bbc,
    "tvn" to R.drawable.network_tvn,
    "tv-tokyo" to R.drawable.network_tv_tokyo,
    "kbs2" to R.drawable.network_kbs2,
    "abc" to R.drawable.network_abc,
    "hulu" to R.drawable.network_hulu,
    "tbs" to R.drawable.network_tbs,
    "cctv" to R.drawable.network_cctv,
    "sbs" to R.drawable.network_sbs,
    "apple-tv-plus" to R.drawable.network_apple_tv_plus,
    "itv" to R.drawable.network_itv,
    "fuji-tv" to R.drawable.network_fuji_tv,
    "cbs" to R.drawable.network_cbs,
    "nbc" to R.drawable.network_nbc,
    "mbc" to R.drawable.network_mbc,
    "disney-plus" to R.drawable.network_disney_plus,
    "peacock" to R.drawable.network_peacock,
    "jtbc" to R.drawable.network_jtbc,
    "hunan-tv" to R.drawable.network_hunan_tv,
    "hbo-max" to R.drawable.network_hbo_max,
    "nhk" to R.drawable.network_nhk,
    "paramount-plus" to R.drawable.network_paramount_plus,
    "channel-4" to R.drawable.network_channel_4,
    "tving" to R.drawable.network_tving,
    "bilibili" to R.drawable.network_bilibili,
    "youtube" to R.drawable.network_youtube,
    "national-geographic" to R.drawable.network_national_geographic,
    "sky" to R.drawable.network_sky,
    "max" to R.drawable.network_max,
    "showtime" to R.drawable.network_showtime,
    "starz" to R.drawable.network_starz,
    "amc" to R.drawable.network_amc,
    "rtl-plus" to R.drawable.network_rtl_plus,
    "mubi" to R.drawable.network_mubi
)

/** ZWNJ/whitespace-insensitive genre-title key (same rule as
 * GenreTranslations: «سریال‌های برتر» == «سریال های برتر»). */
private fun normalizeGenreTitle(title: String): String =
    title.replace('\u200C', ' ').replace('\u200D', ' ')
        .trim().split(cachedRegex("\\s+")).joinToString(" ")

/**
 * Round 68 — icon per genre / collection, keyed by the API's
 * Persian title (the picker resolves titles from the live list;
 * ids are never hardcoded for display). Covers all 25 real genres
 * in the All Genres picker, all 17 Collections entries (award
 * years via the patterns in [genreIconForTitle], so a future
 * «اسکار 2027» is covered without a code change) and the
 * country/language rows that only appear as details chips.
 * An unknown future title returns null and the UI shows the
 * generic [Icons.Default.Movie] — never a wrong specific icon.
 *
 * Round 71 icon review (Jason: some icons inappropriate, e.g.
 * horror was the DarkMode moon — the same glyph as the theme
 * toggle): horror is now the Dangerous skull-and-crossbones
 * (material-icons-extended has no ghost/skull-named icon), crime
 * a fingerprint (was a police badge), sport the generic Sports
 * whistle (was a football), western Terrain (was the Landscape
 * picture icon), reality show EmojiPeople (was a TV glyph next
 * to Live TV's), weekly pick Today and Golden Globe a medal
 * (were the year calendar / country globe glyphs). Every other
 * mapping was reviewed and kept — see the round-71 census.
 *
 * Round 72 icon review round 2 (Jason's screenshots of the genre
 * and Collections lists): action is now the running figure (the
 * martial-arts pair read as a sport next to ورزشی), historical a
 * castle (the museum building read as a place, not a period),
 * mystery a question mark (the puzzle piece read as a game, not
 * معمایی), sport a football (the whistle was unclear at row size
 * and reads referee, not genre), reality show an eye (the waving
 * person was a generic person next to خانوادگی's people),
 * apocalyptic a crisis-alert triangle (its flame duplicated
 * محبوب ترین ها' flame when both chips share a details page),
 * audio the podcasts glyph (headphones read music-listening next
 * to موزیک), editor's pick a review bubble (the thumb-in-circle
 * was unclear at row size), updated series Autorenew (the
 * clock-arrow duplicated کلاسیک's History glyph), تازه های باحال
 * the FiberNew NEW badge (the seal-with-check read verified /
 * award-like next to the trophy/medal/rosette cluster, and NEW
 * matches the newest-sort glyph) and most-downloaded a
 * cloud-download (plain Download is the app's download-action
 * glyph). Every other genre/collection mapping was reviewed and
 * kept; genres and collection kinds are now pairwise distinct
 * across both lists too (award years share within their award,
 * country/language chip rows share Translate by design).
 *
 * Round 73 icon review round 3 (Jason): horror's Dangerous
 * skull-and-crossbones read as an X/cross and animation/anime's
 * Animation glyph (two overlapping circles) was unsuitable.
 * Icons-extended has no ghost and no fitting anime glyph, so
 * both are now the custom tintable vectors in CustomGenreIcons
 * ([HorrorGhostIcon] sheet ghost, [AnimationAnimeIcon]
 * spiky-haired anime head). All 25 genres stay pairwise
 * distinct, and distinct from every collection kind.
 */
internal val GENRE_ICONS: Map<String, ImageVector> = mapOf(
    // --- 25 real genres ---
    "اکشن" to Icons.Default.DirectionsRun,
    "انیمیشن + انیمه" to AnimationAnimeIcon,
    "انیمیشن و انیمه" to AnimationAnimeIcon,
    "ترسناک" to HorrorGhostIcon,
    "جنگی" to Icons.Default.Shield,
    "خانوادگی" to Icons.Default.Groups,
    "ماجراجویی" to Icons.Default.Explore,
    "کمدی" to Icons.Default.SentimentVerySatisfied,
    "جنایی" to Icons.Default.Fingerprint,
    "معمایی" to Icons.Default.QuestionMark,
    "درام" to Icons.Default.TheaterComedy,
    "زندگی نامه" to Icons.Default.AutoStories,
    "ورزشی" to Icons.Default.SportsSoccer,
    "علمی تخیلی" to Icons.Default.RocketLaunch,
    "فانتزی" to Icons.Default.AutoAwesome,
    "هیجان انگیز" to Icons.Default.Bolt,
    "کلاسیک" to Icons.Default.History,
    "تاریخی" to Icons.Default.Castle,
    "وسترن" to Icons.Default.Terrain,
    "موزیک" to Icons.Default.MusicNote,
    "عاشقانه" to Icons.Default.Favorite,
    "مستند" to Icons.Default.Videocam,
    "رئالیتی شو" to Icons.Default.Visibility,
    "آخر الزمانی" to Icons.Default.CrisisAlert,
    "پخش زنده" to Icons.Default.LiveTv,
    "صوتی" to Icons.Default.Podcasts,
    // --- Collections (17; award years via patterns below) ---
    "250 برتر تاریخ" to Icons.Default.Leaderboard,
    "محبوب ترین ها" to Icons.Default.Whatshot,
    "پیشنهاد سردبیر" to Icons.Default.RateReview,
    "سریال های برتر" to Icons.Default.WorkspacePremium,
    "سریال های بروز شده" to Icons.Default.Autorenew,
    "تازه های باحال" to Icons.Default.FiberNew,
    // Round 78, item 5: display wording of id 16 (same pattern as
    // «انیمیشن و انیمه» above) so the icon resolves under either name.
    "تازه‌های منتخب" to Icons.Default.FiberNew,
    "بهترین ها در 5 ماه گذشته" to Icons.Default.TrendingUp,
    "بیشترین دانلود ها" to Icons.Default.CloudDownload,
    "پیشنهادی هفته" to Icons.Default.Today,
    "مسابقات ورزشی" to Icons.Default.Stadium,
    // --- Country/language rows (details chips only) ---
    "کره ای" to Icons.Default.Translate,
    "ترکی" to Icons.Default.Translate,
    "هندی" to Icons.Default.Translate,
    "چینی" to Icons.Default.Translate,
    "ژاپنی" to Icons.Default.Translate,
    // Round 85, item 1: «چینی ژاپنی» removed from the UI
    // entirely (GenreTranslations.HIDDEN_GENRE_IDS) — no icon.
    "آموزش زبان انگلیسی" to Icons.Default.School,
    "زیر نویس انگلیسی" to Icons.Default.Subtitles
).mapKeys { (title, _) -> normalizeGenreTitle(title) }

private val OSCAR_TITLE = cachedRegex("^اسکار\\s+\\d{4}$")
private val GOLDEN_GLOBE_TITLE = cachedRegex("^گلدن گلوب\\s+\\d{4}$")
private val TOP_N_TITLE = cachedRegex("^\\d+\\s+برتر تاریخ$")
private val BEST_MONTHS_TITLE = cachedRegex("^بهترین ها در\\s+\\d+\\s+ماه گذشته$")

/** Icon for a genre/collection API title, or null when unknown. */
internal fun genreIconForTitle(title: String): ImageVector? {
    val normalised = normalizeGenreTitle(title)
    GENRE_ICONS[normalised]?.let { return it }
    return when {
        OSCAR_TITLE.matches(normalised) -> Icons.Default.EmojiEvents
        GOLDEN_GLOBE_TITLE.matches(normalised) -> Icons.Default.MilitaryTech
        TOP_N_TITLE.matches(normalised) -> Icons.Default.Leaderboard
        BEST_MONTHS_TITLE.matches(normalised) -> Icons.Default.TrendingUp
        else -> null
    }
}

/** Leading visual for a genre/collection row or chip. */
internal fun genreLeading(title: String): FilterLeading =
    FilterLeading.Icon(genreIconForTitle(title) ?: Icons.Default.Movie)

/** Round 68 — series-status icons (وضعیت). */
internal fun statusIcon(status: SeriesStatusFilter): ImageVector = when (status) {
    SeriesStatusFilter.ANY -> Icons.Default.Tune
    SeriesStatusFilter.COMPLETED -> Icons.Default.CheckCircle
    SeriesStatusFilter.ONGOING -> Icons.Default.PlayCircle
    SeriesStatusFilter.RENEWED -> Icons.Default.Autorenew
}

/** Round 68 — sort icons (مرتب‌سازی). */
internal fun sortIcon(sort: FilterType): ImageVector = when (sort) {
    FilterType.DEFAULT -> Icons.Default.Sort
    FilterType.BY_YEAR -> Icons.Default.CalendarMonth
    FilterType.BY_IMDB -> Icons.Default.Star
    FilterType.NEWEST -> Icons.Default.FiberNew
    FilterType.OLDEST -> Icons.Default.History
}

/** Round 68 — quality icons (1080p/720p/480p/dubbed/subtitled). */
internal fun qualityIcon(quality: QualityFilter): ImageVector = when (quality) {
    QualityFilter.ANY -> Icons.Default.Tune
    QualityFilter.HAS_1080P -> Icons.Default.HighQuality
    QualityFilter.HAS_720P -> Icons.Default.Hd
    QualityFilter.HAS_480P -> Icons.Default.Sd
    QualityFilter.DUBBED -> Icons.Default.RecordVoiceOver
    QualityFilter.SUBTITLED -> Icons.Default.Subtitles
}

/** Round 68 — duration icons (hourglass progression); round 71:
 * fill amount now rises with duration (empty < top < full — the
 * old top/empty/full order was not monotonic). */
internal fun durationIcon(duration: DurationFilter): ImageVector = when (duration) {
    DurationFilter.ANY -> Icons.Default.Schedule
    DurationFilter.UNDER_90 -> Icons.Default.HourglassEmpty
    DurationFilter.FROM_90_TO_120 -> Icons.Default.HourglassTop
    DurationFilter.OVER_120 -> Icons.Default.HourglassFull
}

/** Round 68 — content-type icons (all / movies / series). */
internal fun contentTypeIcon(type: ContentTypeFilter): ImageVector = when (type) {
    ContentTypeFilter.ALL -> Icons.Default.VideoLibrary
    ContentTypeFilter.MOVIES -> Icons.Default.LocalMovies
    ContentTypeFilter.SERIES -> Icons.Default.Tv
}

/**
 * Round 68 — flag per language-filter value (زبان), keyed by the
 * Persian language name the filter stores. Persian is NOT here:
 * it renders the bundled Lion and Sun image ([FilterLeading.IranFlag]),
 * never the 🇮🇷 emoji. English uses the US flag (the catalogue's
 * English titles are overwhelmingly US; the country filter keeps
 * انگلستان separate). Arabic -> Saudi Arabia, Tamil -> India,
 * Urdu -> Pakistan, Bengali -> Bangladesh (origin countries).
 */
internal val LANGUAGE_FLAG_EMOJI: Map<String, String> = mapOf(
    "انگلیسی" to "\uD83C\uDDFA\uD83C\uDDF8", // US
    "چینی" to "\uD83C\uDDE8\uD83C\uDDF3", // CN
    "کره ای" to "\uD83C\uDDF0\uD83C\uDDF7", // KR
    "ژاپنی" to "\uD83C\uDDEF\uD83C\uDDF5", // JP
    "هندی" to "\uD83C\uDDEE\uD83C\uDDF3", // IN
    "اسپانیایی" to "\uD83C\uDDEA\uD83C\uDDF8", // ES
    "تایلندی" to "\uD83C\uDDF9\uD83C\uDDED", // TH
    "فرانسوی" to "\uD83C\uDDEB\uD83C\uDDF7", // FR
    "ترکی" to "\uD83C\uDDF9\uD83C\uDDF7", // TR
    "آلمانی" to "\uD83C\uDDE9\uD83C\uDDEA", // DE
    "عربی" to "\uD83C\uDDF8\uD83C\uDDE6", // SA
    "روسی" to "\uD83C\uDDF7\uD83C\uDDFA", // RU
    "ایتالیایی" to "\uD83C\uDDEE\uD83C\uDDF9", // IT
    "پرتغالی" to "\uD83C\uDDF5\uD83C\uDDF9", // PT
    "هلندی" to "\uD83C\uDDF3\uD83C\uDDF1", // NL
    "سوئدی" to "\uD83C\uDDF8\uD83C\uDDEA", // SE
    "دانمارکی" to "\uD83C\uDDE9\uD83C\uDDF0", // DK
    "نروژی" to "\uD83C\uDDF3\uD83C\uDDF4", // NO
    "فنلاندی" to "\uD83C\uDDEB\uD83C\uDDEE", // FI
    "لهستانی" to "\uD83C\uDDF5\uD83C\uDDF1", // PL
    "چکی" to "\uD83C\uDDE8\uD83C\uDDFF", // CZ
    "مجارستانی" to "\uD83C\uDDED\uD83C\uDDFA", // HU
    "یونانی" to "\uD83C\uDDEC\uD83C\uDDF7", // GR
    "اوکراینی" to "\uD83C\uDDFA\uD83C\uDDE6", // UA
    "اندونزیایی" to "\uD83C\uDDEE\uD83C\uDDE9", // ID
    "مالایی" to "\uD83C\uDDF2\uD83C\uDDFE", // MY
    "ویتنامی" to "\uD83C\uDDFB\uD83C\uDDF3", // VN
    "فیلیپینی" to "\uD83C\uDDF5\uD83C\uDDED", // PH
    "اردو" to "\uD83C\uDDF5\uD83C\uDDF0", // PK
    "بنگالی" to "\uD83C\uDDE7\uD83C\uDDE9", // BD
    "تامیلی" to "\uD83C\uDDEE\uD83C\uDDF3" // IN
).mapKeys { (name, _) -> normalizeGenreTitle(name) }

/** Leading visual for a language-filter value. */
internal fun languageLeading(faName: String): FilterLeading =
    if (normalizeGenreTitle(faName) == "فارسی") FilterLeading.IranFlag
    else LANGUAGE_FLAG_EMOJI[normalizeGenreTitle(faName)]
        ?.let { FilterLeading.FlagEmoji(it) }
        ?: FilterLeading.Icon(Icons.Default.Language)

/**
 * Round 68 — Iran first in the country filter (Jason: Iran first
 * instead of Azerbaijan; the rest of the order is unchanged).
 * Iran is the catalogue id 35 / title «ایران» (same test as the
 * Search flag row). Stable partition: every other country keeps
 * its exact relative order.
 */
internal fun iranFirstCountries(countries: List<Country>): List<Country> {
    val (iran, rest) = countries.partition {
        it.id == 35 || isIranCountryName(it.title)
    }
    return iran + rest
}

/** A country's real flag: the bundled Lion and Sun for Iran,
 * otherwise the catalogue server's flag image (the same source
 * the Search flag row uses) over a globe placeholder, so a failed
 * load still shows a flag-shaped affordance, never a blank. */
@Composable
private fun CountryFlagVisual(country: Country, compact: Boolean) {
    val width = if (compact) 20.dp else 26.dp
    val height = width * 2 / 3
    if (country.id == 35 || isIranCountryName(country.title)) {
        IranLionSunFlag(
            modifier = Modifier.width(width).height(height)
                .clip(RoundedCornerShape(3.dp))
        )
        return
    }
    Box(
        modifier = Modifier.width(width).height(height)
            .clip(RoundedCornerShape(3.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Public,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(if (compact) 12.dp else 14.dp)
        )
        if (country.image.isNotBlank()) {
            AsyncImage(
                model = country.image,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
    }
}

/** A network's own logo on a matte light tile (readable in glass
 * + DEFAULT, light + dark; no gloss/highlight). Unknown future
 * networks get a clean monogram tile instead of a fake logo. */
@Composable
private fun NetworkLogoVisual(platformId: String, compact: Boolean) {
    val width = if (compact) 30.dp else 40.dp
    val height = if (compact) 17.dp else 22.dp
    Box(
        modifier = Modifier.width(width).height(height)
            .clip(RoundedCornerShape(4.dp))
            .background(Color.White.copy(alpha = 0.94f))
            .padding(horizontal = 3.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        val drawable = NETWORK_LOGO_DRAWABLES[platformId]
        if (drawable != null) {
            Image(
                painter = painterResource(drawable),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
        } else {
            Text(
                text = StreamingPlatforms.platform(platformId)?.monogram
                    ?: platformId.take(2).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF333333),
                maxLines = 1
            )
        }
    }
}

/** Renders one [FilterLeading] (picker rows, dropdowns, chips). */
@Composable
internal fun FilterLeadingVisual(
    leading: FilterLeading,
    selected: Boolean = false,
    compact: Boolean = false
) {
    when (leading) {
        is FilterLeading.Icon -> Icon(
            imageVector = leading.icon,
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(if (compact) 16.dp else 20.dp)
        )
        is FilterLeading.CountryFlag -> CountryFlagVisual(leading.country, compact)
        FilterLeading.IranFlag -> {
            val flagWidth = if (compact) 20.dp else 26.dp
            IranLionSunFlag(
                modifier = Modifier.width(flagWidth).height(flagWidth * 2 / 3)
                    .clip(RoundedCornerShape(3.dp))
            )
        }
        is FilterLeading.FlagEmoji -> Text(
            text = leading.emoji,
            style = if (compact) MaterialTheme.typography.bodyMedium
                else MaterialTheme.typography.bodyLarge,
            maxLines = 1
        )
        is FilterLeading.NetworkLogo -> NetworkLogoVisual(leading.platformId, compact)
    }
}

/**
 * Round 12 — the Explore filter section, now driven by one
 * [ExploreFilters] state. Round 13 (Worker D) — genre, country and
 * language are MULTI-select (union: any selected value matches) and
 * year is a RANGE (from–to, inclusive; from == to is one year).
 *
 * Layout:
 * - One horizontally scrolling row ([LazyRow], never stacked) of filter
 *   pill buttons: Sort, Genre, Collections, Country, Year — plus, on
 *   phones, a "More filters" button opening [AllFiltersSheet] (grouped
 *   sections for every filter, with Clear all); on TV the extra filters
 *   (min IMDb, quality, language, status, duration) are pill buttons in
 *   the same row instead, because a bottom sheet has no D-pad focus
 *   model (same split as [GenreSelector]).
 * - Round 37 — on search only ([showAllExtraFilters], i.e. Home
 *   search phone + TV) a Content type pill (All / Movies / Series)
 *   sits right after Sort, with a matching first section in
 *   [AllFiltersSheet]; it is never offered on Movies/Series/Country,
 *   where the type is already fixed. It is a single-select picker
 *   (FilterPickerButton, like quality/status/duration) backed by
 *   [ExploreFilters.contentType], ANDed with the rest in
 *   [ExploreFilters.matchesPoster] / [ExploreFilters.matchesSearchPoster].
 * - Round 24 — the Collections pill is a REAL filter, not
 *   navigation: collection ids ARE genre ids, so tapping an entry
 *   toggles that id in [ExploreFilters.genreIds] exactly like the
 *   genre / country / language multi-select pickers (the picker stays
 *   open, selected rows show a check, the pill label shows the first
 *   selection +N, and each selection gets its own removable chip in
 *   [ActiveFilterChips] plus Clear all). The list on the screen
 *   updates in place through the existing filter plumbing; nothing
 *   navigates anywhere. The GenreResults screen stays reachable from
 *   details-page genre chips (`genre/{id}`).
 * - Below the row, one removable chip per active filter value, plus
 *   Clear all — a multi-select value gets one chip per value, so each
 *   can be removed on its own; the year range is one chip.
 *
 * Multi-select pickers (phone sheets, TV dropdowns) TOGGLE: tapping a
 * row adds/removes that value and the picker stays open, with a check
 * on every selected row; the "All" row clears the set. The year picker
 * is a range sheet (phone) / dialog (TV) with From and To columns;
 * picking a bound clamps the other end so from <= to always holds.
 * Search (round 13, Worker C) still narrows the picker lists only.
 *
 * Genre, country and sort are server-side for a single value; year /
 * min IMDb / quality / language / status / duration are client-side
 * predicates on loaded pages, and 2+ genres / 2+ countries fall back
 * to client-side unions on the unfiltered feed (see [ExploreFilters]).
 * There is deliberately NO month filter: no month/date field exists
 * in any API payload.
 */
@Composable
fun GenreFilterSection(
    genres: List<Genre>,
    filters: ExploreFilters,
    countries: List<Country>,
    isMovieScreen: Boolean,
    onFiltersChanged: (ExploreFilters) -> Unit,
    showCountryFilter: Boolean = true,
    showExtraFilters: Boolean = true,
    showYearFilter: Boolean = true,
    // Round 13, advanced search: mixed movies+series results need
    // BOTH the movie-only (quality, duration) and series-only (status)
    // extra filters, not just one side.
    showAllExtraFilters: Boolean = false,
    sortFocusRequester: FocusRequester? = null,
    headerFocusRequester: FocusRequester? = null,
    // Round 137: optional controls opposite the «فیلترها» /
    // Filters heading in the same row (grid/list toggles on
    // Explore Movies/Series). Phone only — TV has no heading.
    headerTrailing: (@Composable () -> Unit)? = null
) {
    val context = LocalContext.current
    val isTv = DeviceUtils.isTv(context)
    // Round 12 only: country/language genre ids are not offered in
    // the All Genres picker (the country filter replaces them there).
    // Round 22: the round-21 denylist that also removed curated rows
    // and award-year rows from this picker is reverted — the picker
    // keeps ONLY the round-12 exclusion, via isDisplayGenre. The
    // details-screen chips show every genre (see isGenreChip;
    // round 85 removes «چینی ژاپنی» everywhere, chips included).
    // Round 23: the Collections ids (COLLECTION_GENRE_IDS) are ALSO
    // out of the All Genres picker — they live in their own
    // Collections filter (مجموعه‌ها) now, so showing them in both
    // pickers was a duplicate. This is picker-only: the Collections
    // filter still offers all 17 (collectionGenres below), the
    // details chips still show every genre, and the round-12
    // exclusion above is untouched. [pickerGenres] feeds the
    // GenreSelector and the All Filters sheet's genre row;
    // [displayGenres] (round-12 only) is kept for ActiveFilterChips
    // so a genre already selected still resolves its removable chip
    // label.
    val displayGenres = remember(genres) { genres.filter { GenreTranslations.isDisplayGenre(it.id) } }
    val pickerGenres = remember(displayGenres) { displayGenres.filter { it.id !in COLLECTION_GENRE_IDS } }
    // Round 85, item 1: «چینی ژاپنی» (37) is removed from the UI
    // entirely. A selection saved/restored from before the removal
    // would otherwise keep filtering invisibly (its active chip
    // cannot resolve in displayGenres) — drop the hidden id from
    // the selection once, gracefully, keeping every other filter.
    LaunchedEffect(filters.genreIds) {
        val clean = GenreTranslations.sanitizeGenreIds(filters.genreIds)
        if (clean != filters.genreIds) {
            onFiltersChanged(filters.copy(genreIds = clean))
        }
    }
    var showAllFilters by remember { mutableStateOf(false) }
    // Picker opened from the All Filters sheet: the sheet dismisses
    // first, then this picker opens — nested bottom sheets are avoided.
    var pendingPicker by remember { mutableStateOf<FilterPickerKind?>(null) }

    // Option lists shared by the row buttons, the sheet and the pending
    // pickers, so all three always offer the same values.
    val countryOptions = countryOptions(countries)
    val years = ExploreFilters.yearsFor(isMovieScreen)
    val languageOptions = languageOptions()
    // Round 22 — Collections: entries resolved from the live genre list
    // by id (see COLLECTION_GENRE_IDS); display names use the existing
    // GenreTranslations, so FA shows Persian titles (digits localised)
    // and EN shows the translated names, exactly like the genre chips.
    val language = LanguageUtils.getSavedLanguage(LocalContext.current)
    val collections = remember(genres) { collectionGenres(genres) }
    val collectionOptions = remember(collections, language) {
        collections.map {
            FilterOption(
                it.id, GenreTranslations.displayGenre(it.title, language),
                genreLeading(it.title)
            )
        }
    }

    // Round 48, item 1 — reorderable filter pills. This section is
    // the ONE filter row shared by Search, Movies, Series, Country
    // and TV search, so the pill order is one shared order for all
    // of them (FilterPillOrder / FilterPillOrderStore): reorder in
    // Search and Explore follows. [availablePillIds] is exactly the
    // old row's if-guards, in default order; the visible row is the
    // stored order restricted to those ids, with any pill missing
    // from the stored order appended at the end (never dropped).
    // Phone: long-press drag (DraggableFilterPill), release persists
    // immediately, cancel reverts. TV: MENU / long-OK opens the
    // «انتقال به قبل/بعد» move menu, like playlists.
    val availablePillIds = buildList {
        add(FilterPillOrder.SORT)
        if (showAllExtraFilters) add(FilterPillOrder.CONTENT_TYPE)
        add(FilterPillOrder.GENRE)
        add(FilterPillOrder.COLLECTIONS)
        add(FilterPillOrder.PLATFORMS)
        add(FilterPillOrder.ACTORS)
        add(FilterPillOrder.DIRECTORS)
        if (showCountryFilter) add(FilterPillOrder.COUNTRY)
        if (showYearFilter) add(FilterPillOrder.YEAR)
        if (showExtraFilters) {
            if (isTv) {
                add(FilterPillOrder.IMDB)
                if (isMovieScreen || showAllExtraFilters) add(FilterPillOrder.QUALITY)
                add(FilterPillOrder.LANGUAGE)
                if (!isMovieScreen || showAllExtraFilters) add(FilterPillOrder.STATUS)
                if (isMovieScreen || showAllExtraFilters) add(FilterPillOrder.DURATION)
            } else {
                if (!isMovieScreen || showAllExtraFilters) add(FilterPillOrder.STATUS)
                add(FilterPillOrder.MORE)
            }
        }
    }
    var storedPillOrder by remember {
        mutableStateOf(FilterPillOrderStore.load(context))
    }
    var draggingPillId by remember { mutableStateOf<String?>(null) }
    var pillDragOffsetX by remember { mutableStateOf(0f) }
    var dragPillOrder by remember { mutableStateOf<List<String>>(emptyList()) }
    val pillWidths = remember { mutableStateMapOf<String, Int>() }
    val isRtlLayout = LocalLayoutDirection.current == LayoutDirection.Rtl
    val pillSpacingPx = with(LocalDensity.current) { 8.dp.toPx() }
    // Every pill in the row is exactly 150dp wide (FilterPillButton,
    // FilterTypeSelector, GenreSelector), so an unmeasured pill —
    // most of the row is off-screen at 150dp a pill — still has an
    // exact width for the drag math. Without this, one never-composed
    // pill would block every swap.
    val pillFallbackWidthPx = with(LocalDensity.current) { 150.dp.toPx() }
    val visiblePillOrder = if (draggingPillId != null) dragPillOrder
        else FilterPillOrder.merge(storedPillOrder, availablePillIds)
    val latestVisiblePillOrder = rememberUpdatedState(visiblePillOrder)
    // Re-read the stored order on resume (same rule as the view
    // mode), so a reorder made on another screen is picked up here
    // even if this section stayed composed in the back stack.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && draggingPillId == null) {
                storedPillOrder = FilterPillOrderStore.load(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // Persist a reordered visible row. The base is first completed
    // to every known pill (a pill added in a future version joins at
    // the end), then the visible order is folded in without moving
    // pills this screen does not show — reordering on Movies never
    // loses where Search's content-type pill sits.
    fun persistPillOrder(visibleOrder: List<String>) {
        val base = FilterPillOrder.merge(storedPillOrder, FilterPillOrder.DEFAULT_ORDER)
        val newStored = FilterPillOrder.mergeVisibleIntoStored(base, visibleOrder)
        storedPillOrder = newStored
        FilterPillOrderStore.save(context, newStored)
    }

    // Round 49, item 2 — edge auto-scroll while dragging a pill.
    // Before this, the row's scroll was locked during a drag with no
    // auto-scroll, so a pill could only travel as far as the finger
    // could move on screen (~2 neighbours at 150dp a pill) and could
    // not be moved quickly to the other end. Now, holding the finger
    // near a row edge scrolls the row continuously under it (see
    // DragEdgeAutoScroll for the sign derivation); the consumed
    // scroll is fed into the same drag-offset path as finger movement,
    // so swaps, clamping and staying under the finger all reuse
    // FilterPillOrder.chipStep. The finger's window x is tracked by
    // integrating drag deltas from its position at drag start (the
    // pill's own layout position moves with slots/scrolling, so it
    // cannot be read back mid-drag). NaN = no drag tracked.
    val pillRowState = rememberLazyListState()
    var pillRowLeftPx by remember { mutableFloatStateOf(0f) }
    var pillRowRightPx by remember { mutableFloatStateOf(0f) }
    var pillDragFingerXPx by remember { mutableFloatStateOf(Float.NaN) }
    // Round 80, item 7: finger x at pickup, for the auto-scroll
    // direction gate (DragEdgeAutoScroll.gatedVelocityPxPerSec).
    var pillDragFingerStartXPx by remember { mutableFloatStateOf(Float.NaN) }
    val pillEdgeZonePx = with(LocalDensity.current) {
        DragEdgeAutoScroll.EDGE_ZONE_DP.dp.toPx()
    }
    val pillAutoScrollMaxPxPerSec = with(LocalDensity.current) {
        DragEdgeAutoScroll.MAX_SPEED_DP_PER_SEC.dp.toPx()
    }
    // One drag-offset step, from the finger or from edge auto-scroll.
    fun applyPillDragDelta(pillId: String, deltaX: Float) {
        val list = dragPillOrder
        val widths = list.map {
            pillWidths[it]?.toFloat() ?: pillFallbackWidthPx
        }
        val step = FilterPillOrder.chipStep(
            ids = list,
            draggedId = pillId,
            offsetX = pillDragOffsetX + deltaX,
            widths = widths,
            spacing = pillSpacingPx,
            isRtl = isRtlLayout
        )
        pillDragOffsetX = step.offsetX
        if (step.ids != list) {
            dragPillOrder = step.ids
            // Round 80, item 7: keep the row still when the swap
            // moves the first visible pill (edge swap) — see
            // DragReorderAnchor.
            pillRowState.pinScrollPositionForReorder()
        }
    }
    LaunchedEffect(draggingPillId) {
        val pillId = draggingPillId ?: return@LaunchedEffect
        var lastFrameNanos = withFrameNanos { it }
        while (true) {
            val frameNanos = withFrameNanos { it }
            // Cap the step so a stalled frame cannot jump the pill.
            val frameSeconds = ((frameNanos - lastFrameNanos) / 1_000_000_000f)
                .coerceIn(0f, 0.05f)
            lastFrameNanos = frameNanos
            if (draggingPillId != pillId) break
            val velocity = DragEdgeAutoScroll.gatedVelocityPxPerSec(
                DragEdgeAutoScroll.velocityPxPerSec(
                    fingerXPx = pillDragFingerXPx,
                    rowLeftPx = pillRowLeftPx,
                    rowRightPx = pillRowRightPx,
                    edgeZonePx = pillEdgeZonePx,
                    maxSpeedPxPerSec = pillAutoScrollMaxPxPerSec
                ),
                // Round 80, item 7: never auto-scroll against the
                // direction the finger has travelled (edge pickup
                // dragged inward must not fight the swap).
                netFingerDisplacementPx =
                    pillDragFingerXPx - pillDragFingerStartXPx
            )
            if (velocity == 0f) continue
            // Programmatic scroll: userScrollEnabled = false (locked
            // while dragging) does not block scrollBy, so the row
            // moves only for this deliberate edge auto-scroll.
            val consumed = pillRowState.scrollBy(
                DragEdgeAutoScroll.scrollDeltaPx(velocity, isRtlLayout, frameSeconds)
            )
            val offsetDelta = DragEdgeAutoScroll.offsetDeltaPx(velocity, consumed)
            if (offsetDelta != 0f) applyPillDragDelta(pillId, offsetDelta)
        }
    }

    // Round 48, item 1 — one pill composable per pill id, so the row
    // below can render them in the user's stored order (long-press
    // drag on phones, MENU / long-OK move menu on TV). The pill
    // bodies are the pre-round-48 row items unchanged; which ids are
    // on offer is decided by availablePillIds above, exactly the old
    // if-guards.
    val filterPill: @Composable (String) -> Unit = { pillId ->
        when (pillId) {
        FilterPillOrder.SORT -> {
            FilterTypeSelector(
                selectedFilterType = filters.sort,
                onFilterTypeSelected = { onFiltersChanged(filters.copy(sort = it)) },
                modifier = (if (isTv && headerFocusRequester != null)
                    Modifier.focusProperties { up = headerFocusRequester } else Modifier)
                    .then(if (isTv && sortFocusRequester != null)
                        Modifier.focusRequester(sortFocusRequester) else Modifier)
            )
        }
        // Round 37 — content type (All / Movies / Series), search
        // only (availablePillIds gates it on showAllExtraFilters):
        // never on Movies/Series/Country, where the type is fixed.
        FilterPillOrder.CONTENT_TYPE -> {
            ContentTypePickerButton(
                selectedContentType = filters.contentType,
                onSelected = { onFiltersChanged(filters.copy(contentType = it)) }
            )
        }
        FilterPillOrder.GENRE -> {
            GenreSelector(
                genres = pickerGenres,
                selectedGenreIds = filters.genreIds,
                onGenreIdsSelected = { onFiltersChanged(filters.copy(genreIds = it)) },
                modifier = if (isTv && headerFocusRequester != null)
                    Modifier.focusProperties { up = headerFocusRequester } else Modifier
            )
        }
        // Round 24 — Collections: a REAL multi-select filter, not
        // navigation. Collection ids ARE genre ids, so tapping a row
        // toggles that id in filters.genreIds; the "All Collections"
        // row (0) clears only the collection ids, never real genres.
        FilterPillOrder.COLLECTIONS -> {
            val selectedCollectionIds = filters.genreIds.intersect(COLLECTION_GENRE_IDS)
            val firstCollectionName = selectedCollectionIds.firstNotNullOfOrNull { id ->
                collections.find { it.id == id }
                    ?.let { GenreTranslations.displayGenre(it.title, language) }
            }
            FilterPickerButton(
                buttonLabel = multiSelectionLabel(
                    firstCollectionName,
                    selectedCollectionIds.size - 1,
                    stringResource(R.string.filter_collections),
                    language
                ),
                leadingIcon = Icons.Default.CollectionsBookmark,
                options = listOf(
                    FilterOption(
                        0, stringResource(R.string.filter_collections_all),
                        FilterLeading.Icon(Icons.Default.CollectionsBookmark)
                    )
                ) + collectionOptions,
                selected = if (selectedCollectionIds.isEmpty()) setOf(0)
                    else selectedCollectionIds,
                onSelected = { id ->
                    onFiltersChanged(filters.copy(
                        genreIds = if (id == 0) filters.genreIds - COLLECTION_GENRE_IDS
                        else filters.genreIds.toggle(id)
                    ))
                },
                focusKey = "filter-collections",
                searchable = true,
                searchPlaceholder = stringResource(R.string.filter_search_collections),
                searchMatcher = { option, query ->
                    collections.find { it.id == option.value }
                        ?.let { genreMatchesSearch(it, query, language) }
                        ?: matchesSearch(option.label, query)
                },
                sheetTitle = stringResource(R.string.filter_collections),
                dismissOnSelect = false
            )
        }
        // Round 26 — Streaming platforms: real multi-select filter
        // mirroring Collections; matching is client-side over the
        // description's network label (StreamingPlatforms). Round 59
        // (items 11/13/14): labelled «شبکه‌ها» / Networks, ordered
        // by measured popularity with empty networks removed and
        // missing popular ones added, and shown with Persian +
        // English names together in the fa UI (round 60 item 7;
        // matching/filtering stays on the original names/ids).
        // The "All Networks" row ("") clears the set.
        FilterPillOrder.PLATFORMS -> {
            val firstPlatformName = filters.platformIds.firstNotNullOfOrNull { id ->
                StreamingPlatforms.platform(id)?.displayName(language)
            }
            FilterPickerButton(
                buttonLabel = multiSelectionLabel(
                    firstPlatformName,
                    filters.platformIds.size - 1,
                    stringResource(R.string.filter_platforms),
                    language
                ),
                leadingIcon = Icons.Default.LiveTv,
                options = listOf(
                    FilterOption(
                        "", stringResource(R.string.filter_platforms_all),
                        FilterLeading.Icon(Icons.Default.LiveTv)
                    )
                ) + StreamingPlatforms.all.map {
                    FilterOption(
                        it.id, it.displayName(language),
                        FilterLeading.NetworkLogo(it.id)
                    )
                },
                selected = if (filters.platformIds.isEmpty()) setOf("")
                    else filters.platformIds,
                onSelected = { id ->
                    onFiltersChanged(filters.copy(
                        platformIds = if (id.isEmpty()) emptySet()
                        else filters.platformIds.toggle(id)
                    ))
                },
                focusKey = "filter-platforms",
                searchable = true,
                searchPlaceholder = stringResource(R.string.filter_search_platforms),
                // Search matches the Latin name, the Persian name
                // and the matched aliases, in either UI language
                // (like genre/language search).
                searchMatcher = { option, query ->
                    val platform = StreamingPlatforms.platform(option.value)
                    if (platform == null) matchesSearch(option.label, query)
                    else (listOf(platform.latinName, platform.persianName) +
                        platform.latinAliases + platform.persianAliases)
                        .any { matchesSearch(it, query) }
                },
                sheetTitle = stringResource(R.string.filter_platforms),
                dismissOnSelect = false
            )
        }
        // Round 45 — Actors: multi-select name filter (union, AND
        // with everything else); popular-actors list plus free-text
        // entry. Phone: bottom sheet; TV: dialog.
        FilterPillOrder.ACTORS -> {
            NamePickerButton(
                ui = ACTOR_FILTER_UI,
                selectedNames = filters.actors,
                onNamesSelected = { onFiltersChanged(filters.copy(actors = it)) }
            )
        }
        // Round 59 item 10 — Directors: exact mirror of Actors
        // (union within the set, AND with actors/everything else).
        FilterPillOrder.DIRECTORS -> {
            NamePickerButton(
                ui = DIRECTOR_FILTER_UI,
                selectedNames = filters.directors,
                onNamesSelected = { onFiltersChanged(filters.copy(directors = it)) }
            )
        }
        FilterPillOrder.COUNTRY -> {
            FilterPickerButton(
                leadingIcon = Icons.Default.Public,
                buttonLabel = countryLabel(countries, filters.countryIds),
                options = countryOptions,
                // Multi-select: the "All" value (0) is shown as
                // selected when the set is empty; tapping it
                // clears, tapping a country toggles it.
                selected = if (filters.countryIds.isEmpty()) setOf(0)
                    else filters.countryIds,
                onSelected = { id ->
                    onFiltersChanged(filters.copy(
                        countryIds = if (id == 0) emptySet()
                        else filters.countryIds.toggle(id)
                    ))
                },
                focusKey = "filter-country",
                searchable = true,
                searchPlaceholder = stringResource(R.string.filter_search_countries),
                sheetTitle = stringResource(R.string.country),
                dismissOnSelect = false
            )
        }
        FilterPillOrder.YEAR -> {
            YearRangePickerButton(
                yearFrom = filters.yearFrom,
                yearTo = filters.yearTo,
                years = years,
                onRangeSelected = { from, to ->
                    onFiltersChanged(filters.copy(yearFrom = from, yearTo = to))
                },
                focusKey = "filter-year"
            )
        }
        FilterPillOrder.IMDB -> {
            MinImdbPickerButton(
                selectedMinImdb = filters.minImdb,
                onSelected = { onFiltersChanged(filters.copy(minImdb = it)) }
            )
        }
        FilterPillOrder.QUALITY -> {
            QualityPickerButton(
                selectedQuality = filters.quality,
                onSelected = { onFiltersChanged(filters.copy(quality = it)) }
            )
        }
        FilterPillOrder.LANGUAGE -> {
            FilterPickerButton(
                leadingIcon = Icons.Default.Language,
                buttonLabel = languageLabel(filters.languages),
                options = languageOptions,
                // Multi-select, as the country button: the
                // "All" value (null) is shown as selected
                // when the set is empty; tapping it clears,
                // tapping a language toggles it.
                selected = if (filters.languages.isEmpty()) setOf<String?>(null)
                    else filters.languages,
                onSelected = { value ->
                    onFiltersChanged(filters.copy(
                        languages = if (value == null) emptySet()
                        else filters.languages.toggle(value)
                    ))
                },
                focusKey = "filter-language",
                searchable = true,
                searchPlaceholder = stringResource(R.string.filter_search_languages),
                searchMatcher = ::languageMatchesSearch,
                sheetTitle = stringResource(R.string.filter_language),
                dismissOnSelect = false
            )
        }
        // Round 40: status pill in the phone row too (series screens
        // and Search only; on TV it is one of the extra pills).
        FilterPillOrder.STATUS -> {
            StatusPickerButton(
                selectedStatus = filters.seriesStatus,
                onSelected = { onFiltersChanged(filters.copy(seriesStatus = it)) }
            )
        }
        FilterPillOrder.DURATION -> {
            DurationPickerButton(
                selectedDuration = filters.duration,
                onSelected = { onFiltersChanged(filters.copy(duration = it)) }
            )
        }
        // Phone only: opens AllFiltersSheet (grouped sections for
        // every filter, with Clear all). On TV the extra filters are
        // pills in this row instead — a bottom sheet has no D-pad
        // focus model.
        FilterPillOrder.MORE -> {
            FilterPillButton(
                label = stringResource(R.string.filter_more),
                onClick = { showAllFilters = true },
                focusKey = "filter-more",
                leadingIcon = Icons.Default.FilterList,
                showDropdownArrow = false
            )
        }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        if (!isTv) Row(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionHeading(
                text = stringResource(R.string.filters_title),
                icon = Icons.Default.FilterList,
                modifier = Modifier.weight(1f)
            )
            headerTrailing?.invoke()
        }

        // Horizontal filter button row — LazyRow, never stacked
        // vertically. Round 48, item 1: pills render in the user's
        // stored order (visiblePillOrder) and are reorderable —
        // long-press drag on phones (row scroll locked while
        // dragging except the round-49 edge auto-scroll, release
        // persists, cancel reverts), MENU / long-OK
        // «انتقال به قبل/بعد» menu on TV. Tapping a pill still opens
        // its picker: only a long press starts a drag.
        LazyRow(
            state = pillRowState,
            modifier = Modifier.fillMaxWidth()
                .onGloballyPositioned { coords ->
                    val left = coords.positionInWindow().x
                    pillRowLeftPx = left
                    pillRowRightPx = left + coords.size.width
                },
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            userScrollEnabled = draggingPillId == null
        ) {
            items(visiblePillOrder, key = { it }) { pillId ->
                val isDraggingPill = draggingPillId == pillId
                DraggableFilterPill(
                    pillId = pillId,
                    isTv = isTv,
                    isDragging = isDraggingPill,
                    dragOffsetX = if (isDraggingPill) pillDragOffsetX else 0f,
                    canMoveEarlier = visiblePillOrder.indexOf(pillId) > 0,
                    canMoveLater = visiblePillOrder.indexOf(pillId) <
                        visiblePillOrder.lastIndex,
                    onMove = { delta ->
                        persistPillOrder(
                            FilterPillOrder.move(visiblePillOrder, pillId, delta)
                        )
                    },
                    onDragStart = { fingerXPx ->
                        dragPillOrder = latestVisiblePillOrder.value
                        pillDragOffsetX = 0f
                        pillDragFingerXPx = fingerXPx
                        pillDragFingerStartXPx = fingerXPx
                        draggingPillId = pillId
                    },
                    onDrag = { dragAmountX ->
                        pillDragFingerXPx += dragAmountX
                        applyPillDragDelta(pillId, dragAmountX)
                    },
                    onDragEnd = {
                        persistPillOrder(dragPillOrder)
                        draggingPillId = null
                        pillDragOffsetX = 0f
                        pillDragFingerXPx = Float.NaN
                        pillDragFingerStartXPx = Float.NaN
                    },
                    onDragCancel = {
                        // visiblePillOrder falls back to the stored
                        // order once draggingPillId clears: revert.
                        draggingPillId = null
                        pillDragOffsetX = 0f
                        pillDragFingerXPx = Float.NaN
                        pillDragFingerStartXPx = Float.NaN
                        // Round 80, item 7: the revert can move the
                        // first visible pill too — pin (see
                        // DragReorderAnchor).
                        pillRowState.pinScrollPositionForReorder()
                    },
                    onWidthMeasured = { pillWidths[pillId] = it },
                    modifier = Modifier.animateItem(
                        fadeInSpec = null,
                        // Round 49: 200ms neighbour glide lagged behind
                        // fast/auto-scrolling swaps (a swap every
                        // ~170ms at full auto-scroll speed).
                        // Round 63: placementSpring (ζ 0.95 / k 1400)
                        // keeps neighbours caught up and retargets
                        // with velocity on the next swap.
                        placementSpec = if (isDraggingPill) null
                            else NamaMotion.placementSpring(),
                        fadeOutSpec = null
                    )
                ) {
                    filterPill(pillId)
                }
            }
        }

        // Active filters, visible and removable: one chip per selection.
        if (filters.hasActiveFilters) {
            ActiveFilterChips(
                genres = displayGenres,
                filters = filters,
                countries = countries,
                onFiltersChanged = onFiltersChanged
            )
        }
    }

    if (showAllFilters) {
        AllFiltersSheet(
            genres = pickerGenres,
            filters = filters,
            countries = countries,
            isMovieScreen = isMovieScreen,
            showAllExtraFilters = showAllExtraFilters,
            onFiltersChanged = onFiltersChanged,
            onOpenPicker = { kind ->
                showAllFilters = false
                pendingPicker = kind
            },
            onDismissRequest = { showAllFilters = false }
        )
    }

    when (pendingPicker) {
        FilterPickerKind.COUNTRY -> FilterPickerSheet(
            title = stringResource(R.string.country),
            options = countryOptions,
            selected = if (filters.countryIds.isEmpty()) setOf(0)
                else filters.countryIds,
            onSelected = { id ->
                onFiltersChanged(filters.copy(
                    countryIds = if (id == 0) emptySet()
                    else filters.countryIds.toggle(id)
                ))
            },
            onDismissRequest = { pendingPicker = null },
            searchable = true,
            searchPlaceholder = stringResource(R.string.filter_search_countries),
            dismissOnSelect = false
        )
        FilterPickerKind.LANGUAGE -> FilterPickerSheet(
            title = stringResource(R.string.filter_language),
            options = languageOptions,
            selected = if (filters.languages.isEmpty()) setOf<String?>(null)
                else filters.languages,
            onSelected = { value ->
                onFiltersChanged(filters.copy(
                    languages = if (value == null) emptySet()
                    else filters.languages.toggle(value)
                ))
            },
            onDismissRequest = { pendingPicker = null },
            searchable = true,
            searchPlaceholder = stringResource(R.string.filter_search_languages),
            searchMatcher = ::languageMatchesSearch,
            dismissOnSelect = false
        )
        FilterPickerKind.ACTORS -> NamePickerSheet(
            ui = ACTOR_FILTER_UI,
            selectedNames = filters.actors,
            onNamesSelected = { onFiltersChanged(filters.copy(actors = it)) },
            onDismissRequest = { pendingPicker = null }
        )
        FilterPickerKind.DIRECTORS -> NamePickerSheet(
            ui = DIRECTOR_FILTER_UI,
            selectedNames = filters.directors,
            onNamesSelected = { onFiltersChanged(filters.copy(directors = it)) },
            onDismissRequest = { pendingPicker = null }
        )
        FilterPickerKind.YEAR -> YearRangeSheet(
            years = years,
            yearFrom = filters.yearFrom,
            yearTo = filters.yearTo,
            onRangeSelected = { from, to ->
                onFiltersChanged(filters.copy(yearFrom = from, yearTo = to))
            },
            onDismissRequest = { pendingPicker = null }
        )
        null -> {}
    }
}

/** Pickers the All Filters sheet opens after dismissing itself. */
private enum class FilterPickerKind { COUNTRY, LANGUAGE, YEAR, ACTORS, DIRECTORS }

/**
 * Backwards-compatible wrapper (CountryScreen): genre + sort only, no
 * country button (already on a country screen), no year button and no
 * extra filters. Round 13 — genre is multi-select here too: the set
 * flows through the main section, so the Country screen gets the same
 * union + per-value chips as Movies/Series. Round 26 — the platform
 * filter rides the same way: [selectedPlatformIds] /
 * [onPlatformIdsSelected] thread through the constructed
 * [ExploreFilters] and the onFiltersChanged bridge, so the platforms
 * pill shows on the Country screen too (the main section always
 * offers it, like genre/sort). Defaulted so existing callers keep
 * compiling unchanged.
 */
@Composable
fun GenreFilterSection(
    genres: List<Genre>,
    selectedGenreIds: Set<Int>,
    selectedFilterType: FilterType,
    onGenreIdsSelected: (Set<Int>) -> Unit,
    onFilterTypeSelected: (FilterType) -> Unit,
    selectedPlatformIds: Set<String> = emptySet(),
    onPlatformIdsSelected: (Set<String>) -> Unit = {},
    selectedActors: Set<String> = emptySet(),
    onActorsSelected: (Set<String>) -> Unit = {},
    selectedDirectors: Set<String> = emptySet(),
    onDirectorsSelected: (Set<String>) -> Unit = {},
    sortFocusRequester: FocusRequester? = null,
    headerFocusRequester: FocusRequester? = null
) {
    GenreFilterSection(
        genres = genres,
        filters = ExploreFilters(
            genreIds = selectedGenreIds, sort = selectedFilterType,
            platformIds = selectedPlatformIds, actors = selectedActors,
            directors = selectedDirectors
        ),
        countries = emptyList(),
        isMovieScreen = true,
        onFiltersChanged = { newFilters ->
            if (newFilters.genreIds != selectedGenreIds) onGenreIdsSelected(newFilters.genreIds)
            if (newFilters.sort != selectedFilterType) onFilterTypeSelected(newFilters.sort)
            if (newFilters.platformIds != selectedPlatformIds) onPlatformIdsSelected(newFilters.platformIds)
            if (newFilters.actors != selectedActors) onActorsSelected(newFilters.actors)
            if (newFilters.directors != selectedDirectors) onDirectorsSelected(newFilters.directors)
        },
        showCountryFilter = false,
        showExtraFilters = false,
        showYearFilter = false,
        sortFocusRequester = sortFocusRequester,
        headerFocusRequester = headerFocusRequester
    )
}

/**
 * Round 48, item 1 — reorder wrapper for one filter pill in the
 * [GenreFilterSection] row, mirroring the round-46/47 playlist-chip
 * drag (FavoritesScreen): on phones a long press picks the pill up
 * (haptic, slight scale + shadow, follows the finger via
 * graphicsLayer) and neighbours swap as its centre enters their slot
 * ([FilterPillOrder.chipStep], RTL-aware); the row's own scroll is
 * locked by the caller while dragging, except the round-49 edge
 * auto-scroll, for which [onDragStart] reports the finger's window x
 * (pill window position + the long-press offset inside the pill, read
 * before any drag translation is applied). A plain tap never starts
 * the drag detector, so tapping still opens the pill's picker.
 * Release persists, cancel reverts — both in the caller, which owns
 * the order state.
 *
 * On TV there is no drag: MENU or long-OK on the focused pill opens
 * the same «انتقال به قبل/بعد» move menu playlists use (round 46),
 * moving the pill one step and persisting immediately. The key
 * handling copies FavoriteItemCard's: the long-OK repeat and its
 * KeyUp are consumed so the pill's picker never opens after the
 * menu, and a short OK still opens the picker as before.
 */
@Composable
internal fun DraggableFilterPill(
    pillId: String,
    isTv: Boolean,
    isDragging: Boolean,
    dragOffsetX: Float,
    canMoveEarlier: Boolean,
    canMoveLater: Boolean,
    onMove: (Int) -> Unit,
    onDragStart: (Float) -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onWidthMeasured: (Int) -> Unit,
    modifier: Modifier = Modifier,
    // Round 76 (Worker C): the Live TV category chips reuse this
    // wrapper; their opaque drag backing must follow the chip shape,
    // not the pill shape. Filter pills keep the PillShape default.
    backingShape: androidx.compose.ui.graphics.Shape = PillShape,
    // Round 77, item 1: a Material FilterChip lays out 48dp (minimum
    // touch target) but draws a 32dp chip centred in it, so a
    // matchParentSize backing + full-box shadow outline paint a 48dp
    // dark slab with ~8dp rims above/below the bordered chip (Jason's
    // screenshot, کسب‌وکار mid-drag). Chip callers pass the 8dp inset
    // (the DraggableDiscoverTab round-57 fix) so backing and shadow
    // hug the visible chip; pill Cards are exactly pill-sized and
    // keep the 0dp default.
    backingVerticalInset: Dp = 0.dp,
    backingCornerRadius: Dp = 18.dp,
    // Round 79, item 4: the Search countries row reuses this
    // wrapper; its item is a flag disc + label with no pill surface,
    // so the opaque matchParentSize backing would paint a slab
    // behind the whole item while dragging. That caller passes
    // false (the disc image itself is opaque and the label needs no
    // backing); pill/chip callers keep the backing.
    showDragBacking: Boolean = true,
    content: @Composable () -> Unit
) {
    val isRtlLayout = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptic = LocalHapticFeedback.current
    var showMoveMenu by remember { mutableStateOf(false) }
    var pillHasFocus by remember { mutableStateOf(false) }
    var consumedLongPress by remember { mutableStateOf(false) }
    // Round 49: pill's window x, for reporting the finger's window x
    // at drag start (edge auto-scroll). Only read at drag start, when
    // no drag translation is applied yet.
    var pillWindowXPx by remember { mutableFloatStateOf(Float.NaN) }
    Box(
        modifier = modifier
            .onGloballyPositioned { pillWindowXPx = it.positionInWindow().x }
            .onSizeChanged { onWidthMeasured(it.width) }
            // Round 50: well above every neighbour (including one
            // mid-glide via animateItem), so the dragged pill always
            // travels ON TOP of the row, never under a neighbour.
            .zIndex(if (isDragging) 10f else 0f)
            .graphicsLayer {
                translationX = if (isDragging) dragOffsetX else 0f
                val scale = if (isDragging) 1.06f else 1f
                scaleX = scale
                scaleY = scale
                shadowElevation = if (isDragging) 12.dp.toPx() else 0f
                // Shadow follows the visible outline, not a rectangle
                // and not the taller touch-target slot (round 77).
                shape = if (backingVerticalInset > 0.dp)
                    VerticalInsetRoundedShape(
                        verticalInset = backingVerticalInset,
                        cornerRadius = backingCornerRadius
                    )
                else backingShape
                clip = false
            }
            .onFocusChanged { pillHasFocus = it.hasFocus }
            .onPreviewKeyEvent { event ->
                if (!isTv) return@onPreviewKeyEvent false
                val code = event.nativeKeyEvent.keyCode
                val isOk = code == android.view.KeyEvent.KEYCODE_DPAD_CENTER ||
                    code == android.view.KeyEvent.KEYCODE_ENTER
                if (event.type == KeyEventType.KeyUp && isOk && consumedLongPress) {
                    consumedLongPress = false
                    return@onPreviewKeyEvent true // Never open the picker after long OK.
                }
                if (!pillHasFocus) return@onPreviewKeyEvent false
                when {
                    code == android.view.KeyEvent.KEYCODE_MENU -> {
                        if (event.type == KeyEventType.KeyDown) showMoveMenu = true
                        true
                    }
                    isOk -> {
                        if (event.type == KeyEventType.KeyDown &&
                            event.nativeKeyEvent.repeatCount > 0) {
                            consumedLongPress = true
                            showMoveMenu = true
                            true
                        } else false
                    }
                    else -> false
                }
            }
            .pointerInput(pillId, isTv, isRtlLayout) {
                // TV reorders from the MENU / long-OK menu above.
                if (isTv) return@pointerInput
                detectDragGesturesAfterLongPress(
                    onDragStart = { offset ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onDragStart(pillWindowXPx + offset.x)
                    },
                    onDragCancel = onDragCancel,
                    onDragEnd = onDragEnd,
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onDrag(dragAmount.x)
                    }
                )
            }
    ) {
        // Round 50, item 2 — ROOT CAUSE of the overlapping/garbled
        // labels in Jason's recording: in glass styles the pill fill
        // is translucent (glassFill alpha ~0.36), so while the dragged
        // pill travelled over a neighbour, the neighbour's label and
        // dropdown arrow showed straight through it and the two
        // labels collided. While dragging, an opaque matte backing
        // (the scheme surface at full alpha — same hue, no highlight)
        // sits exactly behind the pill, so the composite is solid:
        // the dragged pill reads cleanly on top and the neighbour
        // slides out from under it. In DEFAULT the pill is already
        // opaque and the backing is never visible.
        if (isDragging && showDragBacking) {
            Box(
                Modifier
                    .matchParentSize()
                    // Round 77, item 1: inset to the visible chip
                    // (see backingVerticalInset) — no dark rims
                    // above/below the border while dragging.
                    .padding(vertical = backingVerticalInset)
                    .background(
                        MaterialTheme.colorScheme.surface.copy(alpha = 1f),
                        backingShape
                    )
            )
        }
        content()
        if (isTv) {
            DropdownMenu(
                expanded = showMoveMenu,
                onDismissRequest = { showMoveMenu = false }
            ) {
                if (canMoveEarlier) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.playlist_move_earlier)) },
                        leadingIcon = { MenuActionIcon(MoveEarlierIcon) },
                        modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(),
                        onClick = {
                            showMoveMenu = false
                            onMove(-1)
                        }
                    )
                }
                if (canMoveLater) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.playlist_move_later)) },
                        leadingIcon = { MenuActionIcon(MoveLaterIcon) },
                        modifier = (if (canMoveEarlier) Modifier
                            else Modifier.tvDialogInitialFocus()).tvFocusBorder(),
                        onClick = {
                            showMoveMenu = false
                            onMove(1)
                        }
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Option lists + button labels (shared by row, sheet and pending pickers)
// ---------------------------------------------------------------------------

@Composable
private fun countryOptions(countries: List<Country>): List<FilterOption<Int>> {
    val language = LanguageUtils.getSavedLanguage(LocalContext.current)
    // Round 68: Iran first (rest of the order unchanged), and every
    // country row carries its real flag (Lion and Sun for Iran).
    return listOf(
        FilterOption(
            0, stringResource(R.string.filter_country_all),
            FilterLeading.Icon(Icons.Default.Public)
        )
    ) + iranFirstCountries(countries).map {
        FilterOption(
            it.id, CountryNames.displayCountry(it.title, language),
            FilterLeading.CountryFlag(it)
        )
    }
}

/** Round 13 — toggle one value in a multi-select set. */
private fun <T> Set<T>.toggle(value: T): Set<T> =
    if (value in this) this - value else this + value

/**
 * Round 13 — button label for a multi-select value: no selection shows
 * the "all" label, one shows its name, several show the first name
 * plus how many more ("Action +2", digits localised). No new string
 * needed: the "+N" is composed from the first name.
 */
private fun multiSelectionLabel(
    firstName: String?,
    extraCount: Int,
    allLabel: String,
    language: String
): String = when {
    firstName == null -> allLabel
    extraCount <= 0 -> firstName
    else -> "$firstName +${extraCount.toString().localizeDigits(language)}"
}

/**
 * Year search (round 13): the query is digit-normalised, so Latin "20"
 * and Persian "۲۰" both narrow to the 20xx years and a full
 * "2021"/"۲۰۲۱" jumps to that one year. Used by the year-range
 * picker's search box (same match as the old single-year picker).
 */
private fun yearMatchesQuery(year: Int, query: String): Boolean {
    val q = normalizeSearchText(query)
    return q.isEmpty() || year.toString().contains(q)
}

@Composable
private fun languageOptions(): List<FilterOption<String?>> {
    val language = LanguageUtils.getSavedLanguage(LocalContext.current)
    return listOf(
        FilterOption<String?>(
            null, stringResource(R.string.filter_language_all),
            FilterLeading.Icon(Icons.Default.Language)
        )
    ) + LanguageFilterValues.all.map {
        FilterOption<String?>(
            it, LanguageFilterValues.displayName(it, language),
            languageLeading(it)
        )
    }
}

/**
 * Round 13 — normalise free-typed search text so Persian and Latin
 * spellings compare equal: ZWNJ/ZWJ become spaces, repeated whitespace
 * collapses, and Persian/Arabic-Indic digits become Latin digits
 * ("۲۰۲۱" and "2021" match the same year/genre).
 */
private fun normalizeSearchText(text: String): String =
    text.replace('\u200C', ' ').replace('\u200D', ' ')
        .toLatinDigits().trim().split(cachedRegex("\\s+")).joinToString(" ")

/** Case-insensitive substring match after [normalizeSearchText]. */
private fun matchesSearch(candidate: String, query: String): Boolean {
    val q = normalizeSearchText(query)
    if (q.isEmpty()) return true
    return normalizeSearchText(candidate).contains(q, ignoreCase = true)
}

/**
 * Genre search (round 13): the query matches the Persian title, the
 * English translation (round-6 map), or the display name in EITHER
 * language — so "action" and "اکشن" both find اکشن, and a renamed
 * collection (round 78: «تازه‌های منتخب» / "Fresh Picks", API title
 * «تازه های باحال») is findable by its old name, its new Persian
 * name and its English name in either app language.
 */
private fun genreMatchesSearch(genre: Genre, query: String, language: String): Boolean {
    // Round 85, item 1: the removed genre never matches picker
    // search either (defence in depth — it is already out of
    // every picker list via isDisplayGenre).
    if (GenreTranslations.isHiddenGenre(genre)) return false
    val q = normalizeSearchText(query)
    if (q.isEmpty()) return true
    return listOf(
        genre.title,
        GenreTranslations.translateGenre(genre.title),
        GenreTranslations.displayGenre(genre.title, "fa"),
        GenreTranslations.displayGenre(genre.title, "en"),
        GenreTranslations.displayGenre(genre.title, language)
    ).any { normalizeSearchText(it).contains(q, ignoreCase = true) }
}

/**
 * Language search (round 13): matches the Persian name and the English
 * name, so "persian" and "فارسی" both find فارسی, in either locale.
 */
private fun languageMatchesSearch(option: FilterOption<String?>, query: String): Boolean {
    val faName = option.value ?: return matchesSearch(option.label, query)
    return matchesSearch(faName, query) ||
        matchesSearch(LanguageFilterValues.displayName(faName, "en"), query)
}

@Composable
private fun countryLabel(countries: List<Country>, selectedCountryIds: Set<Int>): String {
    val language = LanguageUtils.getSavedLanguage(LocalContext.current)
    val firstName = selectedCountryIds.firstNotNullOfOrNull { id ->
        countries.find { it.id == id }
            ?.let { CountryNames.displayCountry(it.title, language) }
    }
    return multiSelectionLabel(
        firstName, selectedCountryIds.size - 1,
        stringResource(R.string.filter_country_all), language
    )
}

/**
 * Round 13 — year-range button label: "All Years", one year
 * (from == to), or "2010–2020" (digits localised). The picker never
 * produces a one-sided range (picking one end defaults the other to
 * the same year), so a half-open range only shows here defensively.
 */
@Composable
private fun yearRangeLabel(yearFrom: Int?, yearTo: Int?): String {
    val language = LanguageUtils.getSavedLanguage(LocalContext.current)
    if (yearFrom == null && yearTo == null) return stringResource(R.string.filter_year_all)
    if (yearFrom != null && yearFrom == yearTo) {
        return yearFrom.toString().localizeDigits(language)
    }
    val fromText = yearFrom?.toString() ?: ""
    val toText = yearTo?.toString() ?: ""
    return "$fromText–$toText".localizeDigits(language)
}

/**
 * Round 13 — From/To headers for the year-range columns.
 */
@Composable
private fun yearRangeBoundLabel(from: Boolean, language: String): String =
    stringResource(if (from) R.string.filter_year_from else R.string.filter_year_to)

@Composable
private fun languageLabel(selectedLanguages: Set<String>): String {
    val language = LanguageUtils.getSavedLanguage(LocalContext.current)
    val firstName = selectedLanguages.firstOrNull()
        ?.let { LanguageFilterValues.displayName(it, language) }
    return multiSelectionLabel(
        firstName, selectedLanguages.size - 1,
        stringResource(R.string.filter_language), language
    )
}

@Composable
private fun minImdbLabel(selectedMinImdb: Double?): String {
    val language = LanguageUtils.getSavedLanguage(LocalContext.current)
    return selectedMinImdb?.let {
        stringResource(R.string.filter_imdb_min_label, it.toInt().toString().localizeDigits(language))
    } ?: stringResource(R.string.filter_min_imdb)
}

@Composable
private fun minImdbOptions(): List<FilterOption<Double?>> {
    val language = LanguageUtils.getSavedLanguage(LocalContext.current)
    return listOf(
        FilterOption<Double?>(
            null, stringResource(R.string.filter_imdb_any),
            FilterLeading.Icon(Icons.Default.StarBorder)
        )
    ) + ExploreFilters.MIN_IMDB_OPTIONS.map {
        FilterOption<Double?>(
            it,
            stringResource(
                R.string.filter_imdb_min_label,
                it.toInt().toString().localizeDigits(language)
            ),
            FilterLeading.Icon(Icons.Default.Star)
        )
    }
}

@Composable
private fun qualityOptions(): List<FilterOption<QualityFilter>> =
    listOf(
        QualityFilter.ANY to R.string.filter_quality_any,
        QualityFilter.HAS_1080P to R.string.filter_quality_1080p,
        QualityFilter.HAS_720P to R.string.filter_quality_720p,
        QualityFilter.HAS_480P to R.string.filter_quality_480p,
        QualityFilter.DUBBED to R.string.filter_quality_dubbed,
        QualityFilter.SUBTITLED to R.string.filter_quality_subtitled
    ).map { (value, labelRes) ->
        FilterOption(value, stringResource(labelRes),
            FilterLeading.Icon(qualityIcon(value)))
    }

@Composable
private fun qualityLabel(selected: QualityFilter): String = when (selected) {
    QualityFilter.ANY -> stringResource(R.string.filter_quality)
    QualityFilter.HAS_1080P -> stringResource(R.string.filter_quality_1080p)
    QualityFilter.HAS_720P -> stringResource(R.string.filter_quality_720p)
    QualityFilter.HAS_480P -> stringResource(R.string.filter_quality_480p)
    QualityFilter.DUBBED -> stringResource(R.string.filter_quality_dubbed)
    QualityFilter.SUBTITLED -> stringResource(R.string.filter_quality_subtitled)
}

@Composable
private fun statusOptions(): List<FilterOption<SeriesStatusFilter>> =
    listOf(
        SeriesStatusFilter.ANY to R.string.filter_status_any,
        SeriesStatusFilter.COMPLETED to R.string.filter_status_completed,
        SeriesStatusFilter.ONGOING to R.string.filter_status_ongoing,
        SeriesStatusFilter.RENEWED to R.string.filter_status_renewed
    ).map { (value, labelRes) ->
        FilterOption(value, stringResource(labelRes),
            FilterLeading.Icon(statusIcon(value)))
    }

@Composable
private fun statusLabel(selected: SeriesStatusFilter): String = when (selected) {
    SeriesStatusFilter.ANY -> stringResource(R.string.filter_status)
    SeriesStatusFilter.COMPLETED -> stringResource(R.string.filter_status_completed)
    SeriesStatusFilter.ONGOING -> stringResource(R.string.filter_status_ongoing)
    SeriesStatusFilter.RENEWED -> stringResource(R.string.filter_status_renewed)
}

@Composable
private fun durationOptions(): List<FilterOption<DurationFilter>> =
    listOf(
        DurationFilter.ANY to R.string.filter_duration_any,
        DurationFilter.UNDER_90 to R.string.filter_duration_under_90,
        DurationFilter.FROM_90_TO_120 to R.string.filter_duration_90_120,
        DurationFilter.OVER_120 to R.string.filter_duration_over_120
    ).map { (value, labelRes) ->
        FilterOption(value, stringResource(labelRes),
            FilterLeading.Icon(durationIcon(value)))
    }

@Composable
private fun durationLabel(selected: DurationFilter): String = when (selected) {
    DurationFilter.ANY -> stringResource(R.string.filter_duration)
    DurationFilter.UNDER_90 -> stringResource(R.string.filter_duration_under_90)
    DurationFilter.FROM_90_TO_120 -> stringResource(R.string.filter_duration_90_120)
    DurationFilter.OVER_120 -> stringResource(R.string.filter_duration_over_120)
}

/**
 * Round 37 — content-type options (search only): All / Movies /
 * Series. Movies/Series reuse the existing plural strings
 * ([R.string.movies] / [R.string.series]); only the section title and
 * the "All" row are new strings. Single-select, like quality/status/
 * duration: tapping a row selects it and dismisses the picker.
 */
@Composable
private fun contentTypeOptions(): List<FilterOption<ContentTypeFilter>> =
    listOf(
        ContentTypeFilter.ALL to R.string.filter_content_type_any,
        ContentTypeFilter.MOVIES to R.string.movies,
        ContentTypeFilter.SERIES to R.string.series
    ).map { (value, labelRes) ->
        FilterOption(value, stringResource(labelRes),
            FilterLeading.Icon(contentTypeIcon(value)))
    }

@Composable
private fun contentTypeLabel(selected: ContentTypeFilter): String = when (selected) {
    ContentTypeFilter.ALL -> stringResource(R.string.filter_content_type)
    ContentTypeFilter.MOVIES -> stringResource(R.string.movies)
    ContentTypeFilter.SERIES -> stringResource(R.string.series)
}

// ---------------------------------------------------------------------------
// Generic picker: pill button + dropdown (TV) / bottom sheet (phone)
// ---------------------------------------------------------------------------

/** One selectable value in a filter picker. Round 68: [leading]
 * is the row/chip visual (icon, flag or network logo); null keeps
 * the plain text row. Display only — value/label are untouched. */
data class FilterOption<T>(
    val value: T,
    val label: String,
    val leading: FilterLeading? = null
)

/**
 * The pill button every filter in the row uses: same 150x36dp shape and
 * glass-aware colours as the sort/genre buttons. [dropdownContent] is
 * rendered inside the pill's Box so a TV dropdown anchors to it.
 */
@Composable
private fun FilterPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusKey: String? = null,
    leadingIcon: ImageVector? = null,
    showDropdownArrow: Boolean = true,
    dropdownContent: @Composable () -> Unit = {}
) {
    val isTv = DeviceUtils.isTv(LocalContext.current)
    // Round 11 — no highlight fill in glass styles: the uniform glass
    // fill with onSurface text; DEFAULT keeps the solid secondary button.
    val glassStyle = LocalVisualStyle.current != VisualStyle.DEFAULT

    // Round 77, item 1: one clean defined border in glass (the
    // control-cluster matte edge), not GlassCard's faint card border
    // stacked under/over it. DEFAULT keeps the opaque fill with no
    // added border, exactly as before.
    val pillBorder = if (glassStyle) glassControlChipBorder(selected = false) else null
    Card(
        onClick = if (isTv) onClick else null,
        showGlassBorder = false,
        modifier = modifier
            .then(if (focusKey != null) Modifier.tvFocusItem(focusKey) else Modifier)
            .width(150.dp).height(36.dp)
            .tvBringIntoViewOnFocus().tvFocusBorder(PillShape)
            .then(if (pillBorder != null) Modifier.border(pillBorder, PillShape)
                else Modifier)
            .then(if (isTv) Modifier else Modifier.clickable(onClick = onClick)),
        shape = PillShape,
        colors = CardDefaults.cardColors(
            containerColor = if (glassStyle) glassFill(MaterialTheme.colorScheme.surfaceVariant)
                else MaterialTheme.colorScheme.secondary,
            contentColor = if (glassStyle) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSecondary
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = if (glassStyle) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.height(16.dp).padding(end = 4.dp)
                    )
                }
                Text(
                    text = label,
                    style = if (isTv) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                    color = if (glassStyle) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSecondary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f), maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (showDropdownArrow) {
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        tint = if (glassStyle) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.height(16.dp)
                    )
                }
            }

            dropdownContent()
        }
    }
}

/**
 * A filter pill that opens its options as a bottom sheet on phones and
 * a dropdown on TV (same split as [GenreSelector]). [searchable] adds a
 * text field filtering the option labels (country picker: 85 entries).
 * [searchMatcher] overrides the default label-contains match when a
 * list needs bilingual / digit-normalised matching (round 13: language
 * matches FA + EN names, year matches Latin or Persian digits). Search
 * is sheet-only: TV dropdowns keep no search field, because a text
 * field inside a dropdown breaks the D-pad focus flow.
 *
 * Round 13 — [selected] is a SET: single-select callers pass
 * `setOf(value)`. Multi-select callers pass the whole set with
 * [dismissOnSelect] = false: tapping a row toggles that value (the
 * caller's [onSelected] adds/removes it) and the picker stays open so
 * several values can be picked; selected rows show a check (TV) or a
 * check mark (sheet). The "All" option is just another option value
 * (0 / null) — the caller maps it to clearing the set.
 */
@Composable
fun <T> FilterPickerButton(
    buttonLabel: String,
    options: List<FilterOption<T>>,
    selected: Set<T>,
    onSelected: (T) -> Unit,
    focusKey: String,
    leadingIcon: ImageVector? = null,
    searchable: Boolean = false,
    searchPlaceholder: String? = null,
    searchMatcher: ((FilterOption<T>, String) -> Boolean)? = null,
    sheetTitle: String? = null,
    modifier: Modifier = Modifier,
    dismissOnSelect: Boolean = true
) {
    var expanded by remember { mutableStateOf(false) }
    var showSheet by remember { mutableStateOf(false) }
    val isTv = DeviceUtils.isTv(LocalContext.current)
    val openMenu = { if (isTv) expanded = true else showSheet = true }

    FilterPillButton(
        label = buttonLabel,
        onClick = openMenu,
        modifier = modifier,
        focusKey = focusKey,
        leadingIcon = leadingIcon
    ) {
        // TV only: the phone picker is the bottom sheet below, because
        // a bottom sheet has no D-pad focus model.
        if (isTv) {
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { option ->
                    val isSelected = option.value in selected
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                // Multi-select: several rows can be
                                // selected at once, so a check marks
                                // each one (colour alone is ambiguous);
                                // single-select keeps the colour-only
                                // style it always had.
                                if (!dismissOnSelect && isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp).padding(end = 4.dp)
                                    )
                                }
                                // Round 68: icon / flag / logo.
                                option.leading?.let { leading ->
                                    FilterLeadingVisual(leading, isSelected)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(option.label, color = if (isSelected)
                                    MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                            }
                        },
                        modifier = (if (isSelected) Modifier.tvDialogInitialFocus()
                            else Modifier).tvFocusBorder(),
                        onClick = {
                            onSelected(option.value)
                            if (dismissOnSelect) expanded = false
                        }
                    )
                }
            }
        }
    }

    if (showSheet) {
        FilterPickerSheet(
            title = sheetTitle ?: buttonLabel,
            options = options,
            selected = selected,
            onSelected = onSelected,
            onDismissRequest = { showSheet = false },
            searchable = searchable,
            searchPlaceholder = searchPlaceholder,
            searchMatcher = searchMatcher,
            dismissOnSelect = dismissOnSelect
        )
    }
}

/**
 * Phone bottom-sheet picker for one filter: same layout guarantees as
 * [GenreBottomSheet] (ends above the navigation bar, capped at 70% of
 * the screen height, internally scrolling list), plus an optional
 * search field. Round 13 — [selected] is a set and [dismissOnSelect]
 * is false for multi-select pickers: tapping a row toggles that value
 * and the sheet stays open (close with the X), with a check on every
 * selected row; single-select pickers keep the old select-and-dismiss
 * behaviour.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> FilterPickerSheet(
    title: String,
    options: List<FilterOption<T>>,
    selected: Set<T>,
    onSelected: (T) -> Unit,
    onDismissRequest: () -> Unit,
    searchable: Boolean = false,
    searchPlaceholder: String? = null,
    searchMatcher: ((FilterOption<T>, String) -> Boolean)? = null,
    dismissOnSelect: Boolean = true
) {
    var query by remember { mutableStateOf("") }
    val visibleOptions = remember(options, query) {
        if (!searchable || query.isBlank()) options
        else options.filter {
            searchMatcher?.invoke(it, query)
                ?: it.label.contains(query.trim(), ignoreCase = true)
        }
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    AppModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = glassDialogColor(),
        dragHandle = { BottomSheetDefaults.DragHandle() },
        contentWindowInsets = { WindowInsets.navigationBars },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.7f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismissRequest) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (searchable) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(searchPlaceholder ?: "") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                if (visibleOptions.isEmpty()) {
                    item(key = "filter-empty") {
                        NoResultsMessage(
                            stringResource(R.string.no_results_found),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                    }
                }
                items(visibleOptions, key = { it.value.toString() }) { option ->
                    GenreSheetRow(
                        label = option.label,
                        leading = option.leading,
                        selected = option.value in selected,
                        onClick = {
                            onSelected(option.value)
                            if (dismissOnSelect) onDismissRequest()
                        }
                    )
                }
            }
        }
    }
}


// ---------------------------------------------------------------------------
// Name picker (round 45 actors; round 59 item 10 directors mirror
// it exactly): search-by-name + verified popular list + free-text
// add, sheet on phones / dialog on TV. One shared implementation
// parameterised by [NameFilterUi], so the two filters cannot drift.
// ---------------------------------------------------------------------------

/**
 * Strings + popular-list source for one name filter (actors /
 * directors). Names themselves are never transliterated (round 59
 * item 14): they display exactly as picked/typed in both locales.
 */
private class NameFilterUi(
    val titleRes: Int,
    val allRes: Int,
    val searchRes: Int,
    val addRes: Int,
    val popularRes: Int,
    val selectedRes: Int,
    val titlesRes: Int,
    val focusKey: String,
    val keyPrefix: String,
    // Round 68: pill + row icon (actor Person / director
    // MovieCreation since round 71 — Videocam is documentary).
    val icon: ImageVector,
    val suggestions: (String) -> List<Pair<String, Int>>
)

private val ACTOR_FILTER_UI = NameFilterUi(
    titleRes = R.string.filter_actors,
    allRes = R.string.filter_actors_all,
    searchRes = R.string.filter_search_actors,
    addRes = R.string.filter_actor_add,
    popularRes = R.string.filter_actors_popular,
    selectedRes = R.string.filter_actors_selected,
    titlesRes = R.string.filter_actor_titles,
    focusKey = "filter-actors",
    keyPrefix = "actors",
    icon = Icons.Default.Person,
    suggestions = { PopularActors.suggestions(it) }
)

private val DIRECTOR_FILTER_UI = NameFilterUi(
    titleRes = R.string.filter_directors,
    allRes = R.string.filter_directors_all,
    searchRes = R.string.filter_search_directors,
    addRes = R.string.filter_director_add,
    popularRes = R.string.filter_directors_popular,
    selectedRes = R.string.filter_directors_selected,
    titlesRes = R.string.filter_director_titles,
    focusKey = "filter-directors",
    keyPrefix = "directors",
    icon = Icons.Default.MovieCreation,
    suggestions = { PopularDirectors.suggestions(it) }
)

/**
 * The Actors/Directors pill in the filter row. Phone opens
 * [NamePickerSheet], TV [NamePickerDialog] — a dropdown cannot
 * take the text entry name search needs, so TV gets a dialog like
 * the year picker. The pill label is the first selected name
 * (+N), else the filter title ("Actors" / «کارگردان‌ها»).
 */
@Composable
private fun NamePickerButton(
    ui: NameFilterUi,
    selectedNames: Set<String>,
    onNamesSelected: (Set<String>) -> Unit
) {
    val language = LanguageUtils.getSavedLanguage(LocalContext.current)
    val isTv = DeviceUtils.isTv(LocalContext.current)
    var showSheet by remember { mutableStateOf(false) }
    var showDialog by remember { mutableStateOf(false) }
    FilterPillButton(
        label = multiSelectionLabel(
            selectedNames.firstOrNull(),
            selectedNames.size - 1,
            stringResource(ui.titleRes),
            language
        ),
        onClick = { if (isTv) showDialog = true else showSheet = true },
        focusKey = ui.focusKey,
        leadingIcon = ui.icon
    )
    if (showSheet) {
        NamePickerSheet(
            ui = ui,
            selectedNames = selectedNames,
            onNamesSelected = onNamesSelected,
            onDismissRequest = { showSheet = false }
        )
    }
    if (showDialog) {
        NamePickerDialog(
            ui = ui,
            selectedNames = selectedNames,
            onNamesSelected = onNamesSelected,
            onDismissRequest = { showDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NamePickerSheet(
    ui: NameFilterUi,
    selectedNames: Set<String>,
    onNamesSelected: (Set<String>) -> Unit,
    onDismissRequest: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    AppModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = glassDialogColor(),
        dragHandle = { BottomSheetDefaults.DragHandle() },
        contentWindowInsets = { WindowInsets.navigationBars },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.7f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeading(
                    text = stringResource(ui.titleRes),
                    icon = ui.icon,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismissRequest) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            NamePickerContent(
                ui = ui,
                selectedNames = selectedNames,
                onNamesSelected = onNamesSelected,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** TV name picker as a dialog (same content as the sheet). */
@Composable
private fun NamePickerDialog(
    ui: NameFilterUi,
    selectedNames: Set<String>,
    onNamesSelected: (Set<String>) -> Unit,
    onDismissRequest: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            SectionHeading(
                text = stringResource(ui.titleRes),
                icon = ui.icon
            )
        },
        text = {
            NamePickerContent(
                ui = ui,
                selectedNames = selectedNames,
                onNamesSelected = onNamesSelected,
                modifier = Modifier.height(420.dp)
            )
        },
        confirmButton = {
            TextButton(onClick = { onNamesSelected(emptySet()) }) {
                Text(stringResource(ui.allRes))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(R.string.close))
            }
        }
    )
}

/**
 * Shared name-picker content: a name search field, the selected
 * names (tap to remove), an "add typed name" row for anyone not
 * in the popular list (Latin or Persian — matching is by name in
 * the description / search filmography, see ActorFilter.kt /
 * DirectorFilter.kt), and the verified popular list with each
 * person's measured
 * title count (digits localised). Tapping a row toggles it and
 * the picker stays open, like the other multi-select pickers.
 */
@Composable
private fun NamePickerContent(
    ui: NameFilterUi,
    selectedNames: Set<String>,
    onNamesSelected: (Set<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val language = LanguageUtils.getSavedLanguage(LocalContext.current)
    var query by remember { mutableStateOf("") }
    val trimmed = query.trim()
    val suggestions = remember(trimmed) { ui.suggestions(trimmed) }
    val selectedNormalised = remember(selectedNames) {
        selectedNames.map { normalizeActorText(it) }.toSet()
    }
    // Free-text add: offered for any typed name that is not already
    // selected and not an exact popular-list entry (that row
    // already toggles it).
    val showAddRow = trimmed.isNotEmpty() &&
        normalizeActorText(trimmed) !in selectedNormalised &&
        suggestions.none { normalizeActorText(it.first) == normalizeActorText(trimmed) }
    val titlesLabel = { count: Int ->
        // Resolved below via stringResource in row scope instead;
        // this lambda only formats the localised count.
        count.toString().localizeDigits(language)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(ui.searchRes)) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            if (selectedNames.isNotEmpty()) {
                item(key = "${ui.keyPrefix}-selected-title") {
                    Text(
                        text = stringResource(ui.selectedRes),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(
                            start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp
                        )
                    )
                }
                items(selectedNames.toList(), key = { "sel:$it" }) { person ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNamesSelected(selectedNames - person) }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .tvFocusBorder(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = ui.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        // Round 69, item 2: a selected long name wraps
                        // to a second line instead of ellipsising.
                        Text(
                            text = person,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                item(key = "${ui.keyPrefix}-all") {
                    GenreSheetRow(
                        label = stringResource(ui.allRes),
                        leading = FilterLeading.Icon(ui.icon),
                        selected = false,
                        onClick = { onNamesSelected(emptySet()) },
                        modifier = Modifier.tvFocusBorder()
                    )
                }
            }
            if (showAddRow) {
                item(key = "${ui.keyPrefix}-add") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onNamesSelected(selectedNames + trimmed)
                                query = ""
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .tvFocusBorder(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = stringResource(ui.addRes, trimmed),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            // Round 69, item 2: wrap, never cut the
                            // typed name the user is about to add.
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            item(key = "${ui.keyPrefix}-popular-title") {
                Text(
                    text = stringResource(ui.popularRes),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(
                        start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp
                    )
                )
            }
            if (suggestions.isEmpty() && !showAddRow) {
                item(key = "${ui.keyPrefix}-empty") {
                    NoResultsMessage(
                        stringResource(R.string.no_results_found),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                }
            }
            items(suggestions, key = { "pop:${it.first}" }) { (name, count) ->
                val isSelected = normalizeActorText(name) in selectedNormalised
                // Round 47 (Jason's screenshot): name and count are
                // separate texts, never one mixed-direction string.
                // "Akshay Kumar · ۸۸ عنوان" as a single Text bidi-
                // reordered in the Persian layout to «عنوان» at the
                // far side of the name, detached from its count
                // (visual: عنوان | Akshay Kumar | · ۸۸). As two
                // texts the count phrase stays together next to
                // the name in both directions.
                GenreSheetRow(
                    label = name,
                    leading = FilterLeading.Icon(ui.icon),
                    // Round 69, item 2: count alone at the far end
                    // (muted), no " · " joining it to the name's line.
                    trailingLabel = stringResource(
                        ui.titlesRes, titlesLabel(count)
                    ),
                    selected = isSelected,
                    onClick = {
                        // Toggle by normalised identity so a typed
                        // variant ("tom cruise") and the list entry
                        // ("Tom Cruise") are the same selection.
                        onNamesSelected(
                            if (isSelected) selectedNames.filter {
                                normalizeActorText(it) != normalizeActorText(name)
                            }.toSet()
                            else selectedNames + name
                        )
                    },
                    modifier = Modifier.tvFocusBorder()
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Year-range picker (round 13): From / To columns, sheet on phones,
// dialog on TV
// ---------------------------------------------------------------------------

/**
 * The year pill in the filter row: the label is the range ("All Years",
 * one year, or "2010–2020") and tapping opens the range picker — a
 * bottom sheet on phones, a dialog on TV (a bottom sheet has no D-pad
 * focus model, and two dropdowns cannot express a range).
 */
@Composable
private fun YearRangePickerButton(
    yearFrom: Int?,
    yearTo: Int?,
    years: List<Int>,
    onRangeSelected: (Int?, Int?) -> Unit,
    focusKey: String,
    modifier: Modifier = Modifier
) {
    var showSheet by remember { mutableStateOf(false) }
    var showDialog by remember { mutableStateOf(false) }
    val isTv = DeviceUtils.isTv(LocalContext.current)

    FilterPillButton(
        label = yearRangeLabel(yearFrom, yearTo),
        onClick = { if (isTv) showDialog = true else showSheet = true },
        modifier = modifier,
        focusKey = focusKey,
        leadingIcon = Icons.Default.CalendarMonth
    )

    if (showSheet) {
        YearRangeSheet(
            years = years,
            yearFrom = yearFrom,
            yearTo = yearTo,
            onRangeSelected = onRangeSelected,
            onDismissRequest = { showSheet = false }
        )
    }
    if (showDialog) {
        YearRangeDialog(
            years = years,
            yearFrom = yearFrom,
            yearTo = yearTo,
            onRangeSelected = onRangeSelected,
            onDismissRequest = { showDialog = false }
        )
    }
}

/** Phone year-range picker as a bottom sheet (same layout guarantees
 * as [GenreBottomSheet]: ends above the navigation bar, capped at 70%
 * of the screen height, internally scrolling lists). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun YearRangeSheet(
    years: List<Int>,
    yearFrom: Int?,
    yearTo: Int?,
    onRangeSelected: (Int?, Int?) -> Unit,
    onDismissRequest: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    AppModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = glassDialogColor(),
        dragHandle = { BottomSheetDefaults.DragHandle() },
        contentWindowInsets = { WindowInsets.navigationBars },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.7f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeading(
                    text = stringResource(R.string.filter_year),
                    icon = Icons.Default.CalendarMonth,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismissRequest) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            YearRangePickerContent(
                years = years,
                yearFrom = yearFrom,
                yearTo = yearTo,
                onRangeSelected = onRangeSelected,
                searchable = true,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** TV year-range picker as a dialog: the sheet has no D-pad focus
 * model, so TV gets the same two columns in a [AlertDialog] (fixed
 * height, each column scrolling internally). "All Years" clears the
 * range; Close dismisses. Initial focus lands on the selected From
 * year (else the selected To year, else "All Years"). */
@Composable
private fun YearRangeDialog(
    years: List<Int>,
    yearFrom: Int?,
    yearTo: Int?,
    onRangeSelected: (Int?, Int?) -> Unit,
    onDismissRequest: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            SectionHeading(
                text = stringResource(R.string.filter_year),
                icon = Icons.Default.CalendarMonth
            )
        },
        text = {
            YearRangePickerContent(
                years = years,
                yearFrom = yearFrom,
                yearTo = yearTo,
                onRangeSelected = onRangeSelected,
                searchable = false,
                modifier = Modifier.height(360.dp)
            )
        },
        confirmButton = {
            TextButton(onClick = { onRangeSelected(null, null) }) {
                Text(stringResource(R.string.filter_year_all))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(R.string.close))
            }
        }
    )
}

/**
 * The year-range picker's shared content (sheet + dialog): an optional
 * search box, an "All Years" row, and two side-by-side year columns
 * (From / To). Picking a From year clamps To up to it when To is
 * earlier (and vice versa); picking one end while the other is unset
 * defaults the other end to the same year, so a range is always
 * closed — from == to is the single-year choice. Selections apply
 * immediately; the container stays open so both ends can be picked.
 * The search box (phone only) narrows both columns by digit —
 * Latin "20" and Persian "۲۰" both match the 20xx years.
 *
 * The From/To column headers come from [yearRangeBoundLabel]
 * (R.string.filter_year_from / filter_year_to).
 */
@Composable
private fun YearRangePickerContent(
    years: List<Int>,
    yearFrom: Int?,
    yearTo: Int?,
    onRangeSelected: (Int?, Int?) -> Unit,
    searchable: Boolean,
    modifier: Modifier = Modifier
) {
    val language = LanguageUtils.getSavedLanguage(LocalContext.current)
    var query by remember { mutableStateOf("") }
    val visibleYears = remember(years, query) {
        if (!searchable || query.isBlank()) years
        else years.filter { yearMatchesQuery(it, query) }
    }
    val allYearsLabel = stringResource(R.string.filter_year_all)
    val showAllRow = !searchable || query.isBlank() || matchesSearch(allYearsLabel, query)
    // One initial-focus target only (TV): the selected From year, else
    // the selected To year, else "All Years". tvDialogInitialFocus is
    // a no-op on phones.
    val initialFocusKey = when {
        yearFrom != null -> "year-from-$yearFrom"
        yearTo != null -> "year-to-$yearTo"
        else -> "year-all"
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (searchable) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.filter_search_years)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        if (showAllRow) {
            GenreSheetRow(
                label = allYearsLabel,
                leading = FilterLeading.Icon(Icons.Default.CalendarMonth),
                selected = yearFrom == null && yearTo == null,
                onClick = { onRangeSelected(null, null) },
                modifier = Modifier.tvFocusItem("year-all")
                    .tvFocusBorder()
                    .then(if (initialFocusKey == "year-all") Modifier.tvDialogInitialFocus()
                        else Modifier)
            )
        } else if (visibleYears.isEmpty()) {
            NoResultsMessage(
                stringResource(R.string.no_results_found),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            YearRangeColumn(
                title = yearRangeBoundLabel(from = true, language),
                years = visibleYears,
                selectedYear = yearFrom,
                focusKeyPrefix = "year-from",
                initialFocusKey = initialFocusKey,
                language = language,
                onYearSelected = { picked ->
                    onRangeSelected(
                        picked,
                        yearTo?.let { if (it < picked) picked else it } ?: picked
                    )
                },
                modifier = Modifier.weight(1f)
            )
            YearRangeColumn(
                title = yearRangeBoundLabel(from = false, language),
                years = visibleYears,
                selectedYear = yearTo,
                focusKeyPrefix = "year-to",
                initialFocusKey = initialFocusKey,
                language = language,
                onYearSelected = { picked ->
                    onRangeSelected(
                        yearFrom?.let { if (it > picked) picked else it } ?: picked,
                        picked
                    )
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** One side of the year-range picker: a header + a scrolling year
 * list with a check on the selected year. */
@Composable
private fun YearRangeColumn(
    title: String,
    years: List<Int>,
    selectedYear: Int?,
    focusKeyPrefix: String,
    initialFocusKey: String,
    language: String,
    onYearSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp)
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(years, key = { it }) { year ->
                val focusKey = "$focusKeyPrefix-$year"
                GenreSheetRow(
                    label = year.toString().localizeDigits(language),
                    leading = FilterLeading.Icon(Icons.Default.CalendarMonth),
                    selected = year == selectedYear,
                    onClick = { onYearSelected(year) },
                    modifier = Modifier.tvFocusItem(focusKey)
                        .tvFocusBorder()
                        .then(if (focusKey == initialFocusKey) Modifier.tvDialogInitialFocus()
                            else Modifier)
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Single-filter picker buttons used in the TV row
// ---------------------------------------------------------------------------

@Composable
private fun MinImdbPickerButton(
    selectedMinImdb: Double?,
    onSelected: (Double?) -> Unit,
    modifier: Modifier = Modifier
) {
    FilterPickerButton(
        leadingIcon = Icons.Default.Star,
        buttonLabel = minImdbLabel(selectedMinImdb),
        options = minImdbOptions(),
        selected = setOf(selectedMinImdb),
        onSelected = onSelected,
        focusKey = "filter-imdb",
        sheetTitle = stringResource(R.string.filter_min_imdb),
        modifier = modifier
    )
}

@Composable
private fun QualityPickerButton(
    selectedQuality: QualityFilter,
    onSelected: (QualityFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    FilterPickerButton(
        leadingIcon = Icons.Default.HighQuality,
        buttonLabel = qualityLabel(selectedQuality),
        options = qualityOptions(),
        selected = setOf(selectedQuality),
        onSelected = onSelected,
        focusKey = "filter-quality",
        sheetTitle = stringResource(R.string.filter_quality),
        modifier = modifier
    )
}

@Composable
private fun StatusPickerButton(
    selectedStatus: SeriesStatusFilter,
    onSelected: (SeriesStatusFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    FilterPickerButton(
        // Round 71: PendingActions, not PlayCircle — that glyph is
        // the ONGOING option itself and read as a selection.
        leadingIcon = Icons.Default.PendingActions,
        buttonLabel = statusLabel(selectedStatus),
        options = statusOptions(),
        selected = setOf(selectedStatus),
        onSelected = onSelected,
        focusKey = "filter-status",
        sheetTitle = stringResource(R.string.filter_status),
        modifier = modifier
    )
}

@Composable
private fun DurationPickerButton(
    selectedDuration: DurationFilter,
    onSelected: (DurationFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    FilterPickerButton(
        leadingIcon = Icons.Default.Timer,
        buttonLabel = durationLabel(selectedDuration),
        options = durationOptions(),
        selected = setOf(selectedDuration),
        onSelected = onSelected,
        focusKey = "filter-duration",
        sheetTitle = stringResource(R.string.filter_duration),
        modifier = modifier
    )
}

@Composable
private fun ContentTypePickerButton(
    selectedContentType: ContentTypeFilter,
    onSelected: (ContentTypeFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    FilterPickerButton(
        leadingIcon = Icons.Default.VideoLibrary,
        buttonLabel = contentTypeLabel(selectedContentType),
        options = contentTypeOptions(),
        selected = setOf(selectedContentType),
        onSelected = onSelected,
        focusKey = "filter-content-type",
        sheetTitle = stringResource(R.string.filter_content_type),
        modifier = modifier
    )
}

// ---------------------------------------------------------------------------
// Active-filter chips (visible selections, each removable) + Clear all
// ---------------------------------------------------------------------------

@Composable
private fun ActiveFilterChips(
    genres: List<Genre>,
    filters: ExploreFilters,
    countries: List<Country>,
    onFiltersChanged: (ExploreFilters) -> Unit
) {
    val language = LanguageUtils.getSavedLanguage(LocalContext.current)
    // All labels are resolved here, in the composable body: the
    // buildList below is not a @Composable scope, so no stringResource /
    // label helper may be called inside it.
    val sortLabel = if (filters.sort != FilterType.DEFAULT) sortChipLabel(filters.sort) else null
    // Round 37 — one chip for a non-All content type ("Movies" /
    // "Series"); tapping it resets to All. ALL shows no chip.
    val contentTypeLabelText =
        if (filters.contentType != ContentTypeFilter.ALL) contentTypeLabel(filters.contentType)
        else null
    // Round 13 — one chip per selected value, so each genre / country /
    // language can be removed on its own; the year range is one chip.
    val genreTitles = filters.genreIds.mapNotNull { id ->
        genres.find { it.id == id }
            ?.let {
                Triple(id, GenreTranslations.displayGenre(it.title, language),
                    genreLeading(it.title))
            }
    }
    val countryTitles = filters.countryIds.mapNotNull { id ->
        countries.find { it.id == id }
            ?.let {
                Triple(id, CountryNames.displayCountry(it.title, language),
                    FilterLeading.CountryFlag(it) as FilterLeading)
            }
    }
    // Round 26 — one chip per selected network; round 60 item 7:
    // Persian + English together in the fa UI, original in en.
    // Chips sit in a LazyRow and size to their label, so the
    // longer fa+en text widens the chip; the × (leading icon)
    // is never clipped.
    val platformTitles = filters.platformIds.mapNotNull { id ->
        StreamingPlatforms.platform(id)?.let { id to it.displayName(language) }
    }
    val yearLabelText = if (filters.yearFrom != null || filters.yearTo != null)
        yearRangeLabel(filters.yearFrom, filters.yearTo) else null
    val imdbLabel = filters.minImdb?.let { minImdbChipLabel(it) }
    val qualityLabelText =
        if (filters.quality != QualityFilter.ANY) qualityLabel(filters.quality) else null
    val languageTitles = filters.languages.map { value ->
        value to LanguageFilterValues.displayName(value, language)
    }
    val statusLabelText =
        if (filters.seriesStatus != SeriesStatusFilter.ANY) statusLabel(filters.seriesStatus) else null
    val durationLabelText =
        if (filters.duration != DurationFilter.ANY) durationLabel(filters.duration) else null

    // (label, leading visual, clear-this-filter) triples, in
    // filter order. Round 68: every chip shows its icon / flag /
    // network logo; the x (leading icon slot) still removes it.
    val chips = buildList<Triple<String, FilterLeading?, () -> Unit>> {
        sortLabel?.let {
            add(Triple(it, FilterLeading.Icon(sortIcon(filters.sort))) {
                onFiltersChanged(filters.copy(sort = FilterType.DEFAULT))
            })
        }
        contentTypeLabelText?.let {
            add(Triple(it, FilterLeading.Icon(contentTypeIcon(filters.contentType))) {
                onFiltersChanged(filters.copy(contentType = ContentTypeFilter.ALL))
            })
        }
        genreTitles.forEach { (id, title, leading) ->
            add(Triple(title, leading) {
                onFiltersChanged(filters.copy(genreIds = filters.genreIds - id))
            })
        }
        platformTitles.forEach { (id, title) ->
            add(Triple(title, FilterLeading.NetworkLogo(id)) {
                onFiltersChanged(filters.copy(platformIds = filters.platformIds - id))
            })
        }
        // Round 45 — one removable chip per selected actor.
        filters.actors.forEach { actor ->
            add(Triple(actor.localizeTitleDigits(language), FilterLeading.Icon(Icons.Default.Person)) {
                onFiltersChanged(filters.copy(actors = filters.actors - actor))
            })
        }
        // Round 59 item 10 — one removable chip per selected director.
        filters.directors.forEach { director ->
            add(Triple(director.localizeTitleDigits(language), FilterLeading.Icon(Icons.Default.MovieCreation)) {
                onFiltersChanged(filters.copy(directors = filters.directors - director))
            })
        }
        countryTitles.forEach { (id, title, leading) ->
            add(Triple(title, leading) {
                onFiltersChanged(filters.copy(countryIds = filters.countryIds - id))
            })
        }
        yearLabelText?.let {
            add(Triple(it, FilterLeading.Icon(Icons.Default.CalendarMonth)) {
                onFiltersChanged(filters.copy(yearFrom = null, yearTo = null))
            })
        }
        imdbLabel?.let {
            add(Triple(it, FilterLeading.Icon(Icons.Default.Star)) {
                onFiltersChanged(filters.copy(minImdb = null))
            })
        }
        qualityLabelText?.let {
            add(Triple(it, FilterLeading.Icon(qualityIcon(filters.quality))) {
                onFiltersChanged(filters.copy(quality = QualityFilter.ANY))
            })
        }
        languageTitles.forEach { (value, title) ->
            add(Triple(title, languageLeading(value)) {
                onFiltersChanged(filters.copy(languages = filters.languages - value))
            })
        }
        statusLabelText?.let {
            add(Triple(it, FilterLeading.Icon(statusIcon(filters.seriesStatus))) {
                onFiltersChanged(filters.copy(seriesStatus = SeriesStatusFilter.ANY))
            })
        }
        durationLabelText?.let {
            add(Triple(it, FilterLeading.Icon(durationIcon(filters.duration))) {
                onFiltersChanged(filters.copy(duration = DurationFilter.ANY))
            })
        }
    }

    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(chips, key = { index, _ -> index }) { _, (label, leading, clear) ->
            FilterChip(
                colors = glassFilterChipColors(),
                // Round 77, item 1: the shared matte chip border, not
                // the brighter Material default outline in glass
                // (DEFAULT: glassControlChipBorder is that default).
                border = glassControlChipBorder(selected = true),
                selected = true,
                onClick = clear,
                label = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        leading?.let {
                            FilterLeadingVisual(it, selected = true, compact = true)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(label, maxLines = 1)
                    }
                },
                leadingIcon = {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.tvFocusBorder(SmallCardShape)
            )
        }
        item(key = "clear-all") {
            TextButton(onClick = { onFiltersChanged(ExploreFilters()) }) {
                Text(stringResource(R.string.clear_all))
            }
        }
    }
}

@Composable
private fun sortChipLabel(sort: FilterType): String = stringResource(when (sort) {
    FilterType.DEFAULT -> R.string.sort_default
    FilterType.BY_YEAR -> R.string.sort_by_year
    FilterType.BY_IMDB -> R.string.sort_by_imdb
    FilterType.NEWEST -> R.string.sort_newest
    FilterType.OLDEST -> R.string.sort_oldest
})

@Composable
private fun minImdbChipLabel(threshold: Double): String {
    val language = LanguageUtils.getSavedLanguage(LocalContext.current)
    return stringResource(
        R.string.filter_imdb_min_label,
        threshold.toInt().toString().localizeDigits(language)
    )
}

// ---------------------------------------------------------------------------
// All Filters sheet (phone): grouped sections + Clear all
// ---------------------------------------------------------------------------

/**
 * Phone "More filters" sheet: every filter in grouped sections, so the
 * full filter state is editable in one place. Country / language open
 * their pickers via [onOpenPicker] after this sheet dismisses (see
 * [GenreFilterSection]). TV never opens this sheet — its extra filters
 * are pill buttons in the row instead.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AllFiltersSheet(
    genres: List<Genre>,
    filters: ExploreFilters,
    countries: List<Country>,
    isMovieScreen: Boolean,
    showAllExtraFilters: Boolean = false,
    onFiltersChanged: (ExploreFilters) -> Unit,
    onOpenPicker: (FilterPickerKind) -> Unit,
    onDismissRequest: () -> Unit
) {
    val language = LanguageUtils.getSavedLanguage(LocalContext.current)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    AppModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = glassDialogColor(),
        dragHandle = { BottomSheetDefaults.DragHandle() },
        contentWindowInsets = { WindowInsets.navigationBars },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.7f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeading(
                    text = stringResource(R.string.filters_title),
                    icon = Icons.Default.FilterList,
                    modifier = Modifier.weight(1f)
                )
                if (filters.hasActiveFilters) {
                    TextButton(onClick = { onFiltersChanged(ExploreFilters()) }) {
                        Icon(Icons.Default.Clear, contentDescription = null,
                            modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.clear_all))
                    }
                }
                IconButton(onClick = onDismissRequest) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 16.dp)
            ) {
                // Round 37 — content type, first section: All / Movies /
                // Series, search only (showAllExtraFilters is true only
                // on Home search). Same state as the row pill above, so
                // both stay in sync through onFiltersChanged.
                if (showAllExtraFilters) {
                    FilterSheetSection(title = stringResource(R.string.filter_content_type), icon = Icons.Default.VideoLibrary) {
                        FilterChipOptionsRow(
                            options = contentTypeOptions(),
                            selected = setOf(filters.contentType),
                            onSelect = { onFiltersChanged(filters.copy(contentType = it)) }
                        )
                    }
                }
                FilterSheetSection(title = stringResource(R.string.genres_label), icon = Icons.Default.MovieFilter) {
                    FilterChipOptionsRow(
                        options = listOf(
                            FilterOption(
                                0, stringResource(R.string.genre_all),
                                FilterLeading.Icon(Icons.Default.MovieFilter)
                            )
                        ) + genres.map {
                            FilterOption(
                                it.id,
                                GenreTranslations.displayGenre(it.title, language),
                                genreLeading(it.title)
                            )
                        },
                        // Multi-select: the "All" chip (0) is shown as
                        // selected when the set is empty; tapping it
                        // clears, tapping a genre toggles it.
                        selected = if (filters.genreIds.isEmpty()) setOf(0)
                            else filters.genreIds,
                        onSelect = { id ->
                            onFiltersChanged(filters.copy(
                                genreIds = if (id == 0) emptySet()
                                else filters.genreIds.toggle(id)
                            ))
                        }
                    )
                }
                FilterSheetSection(title = stringResource(R.string.filter_platforms), icon = Icons.Default.LiveTv) {
                    FilterChipOptionsRow(
                        options = listOf(
                            FilterOption(
                                "", stringResource(R.string.filter_platforms_all),
                                FilterLeading.Icon(Icons.Default.LiveTv)
                            )
                        ) + StreamingPlatforms.all.map {
                            FilterOption(
                                it.id, it.displayName(language),
                                FilterLeading.NetworkLogo(it.id)
                            )
                        },
                        // Multi-select: the "All" chip ("") is shown as
                        // selected when the set is empty; tapping it
                        // clears, tapping a network toggles it.
                        // Round 60 item 7: Persian + English
                        // together in fa, original in en;
                        // matching stays on ids. Chips size to
                        // their label inside the LazyRow.
                        // Client-side only — see
                        // ExploreFilters.matchesPlatforms.
                        selected = if (filters.platformIds.isEmpty()) setOf("")
                            else filters.platformIds,
                        onSelect = { id ->
                            onFiltersChanged(filters.copy(
                                platformIds = if (id.isEmpty()) emptySet()
                                else filters.platformIds.toggle(id)
                            ))
                        }
                    )
                }
                // Round 45 — actors: value row opening the actor
                // picker (search + popular list + free-text add),
                // like country/language.
                FilterSheetSection(title = stringResource(R.string.filter_actors), icon = Icons.Default.Person) {
                    FilterSheetValueRow(
                        icon = Icons.Default.Person,
                        value = multiSelectionLabel(
                            filters.actors.firstOrNull(),
                            filters.actors.size - 1,
                            stringResource(R.string.filter_actors_all),
                            language
                        ),
                        onClick = { onOpenPicker(FilterPickerKind.ACTORS) }
                    )
                }
                // Round 59 item 10 — directors: value row opening
                // the director picker, mirroring actors exactly.
                FilterSheetSection(title = stringResource(R.string.filter_directors), icon = Icons.Default.MovieCreation) {
                    FilterSheetValueRow(
                        icon = Icons.Default.MovieCreation,
                        value = multiSelectionLabel(
                            filters.directors.firstOrNull(),
                            filters.directors.size - 1,
                            stringResource(R.string.filter_directors_all),
                            language
                        ),
                        onClick = { onOpenPicker(FilterPickerKind.DIRECTORS) }
                    )
                }
                FilterSheetSection(title = stringResource(R.string.country), icon = Icons.Default.Public) {
                    FilterSheetValueRow(
                        icon = Icons.Default.Public,
                        value = countryLabel(countries, filters.countryIds),
                        onClick = { onOpenPicker(FilterPickerKind.COUNTRY) }
                    )
                }
                FilterSheetSection(title = stringResource(R.string.filter_year), icon = Icons.Default.CalendarMonth) {
                    FilterSheetValueRow(
                        icon = Icons.Default.CalendarMonth,
                        value = yearRangeLabel(filters.yearFrom, filters.yearTo),
                        onClick = { onOpenPicker(FilterPickerKind.YEAR) }
                    )
                }
                FilterSheetSection(title = stringResource(R.string.filter_min_imdb), icon = Icons.Default.Star) {
                    FilterChipOptionsRow(
                        options = minImdbOptions(),
                        selected = setOf(filters.minImdb),
                        onSelect = { onFiltersChanged(filters.copy(minImdb = it)) }
                    )
                }
                if (isMovieScreen || showAllExtraFilters) {
                    FilterSheetSection(title = stringResource(R.string.filter_quality), icon = Icons.Default.HighQuality) {
                        FilterChipOptionsRow(
                            options = qualityOptions(),
                            selected = setOf(filters.quality),
                            onSelect = { onFiltersChanged(filters.copy(quality = it)) }
                        )
                    }
                }
                FilterSheetSection(title = stringResource(R.string.filter_language), icon = Icons.Default.Language) {
                    FilterSheetValueRow(
                        icon = Icons.Default.Language,
                        value = languageLabel(filters.languages),
                        onClick = { onOpenPicker(FilterPickerKind.LANGUAGE) }
                    )
                }
                if (!isMovieScreen || showAllExtraFilters) {
                    FilterSheetSection(title = stringResource(R.string.filter_status), icon = Icons.Default.PendingActions) {
                        FilterChipOptionsRow(
                            options = statusOptions(),
                            selected = setOf(filters.seriesStatus),
                            onSelect = { onFiltersChanged(filters.copy(seriesStatus = it)) }
                        )
                    }
                }
                if (isMovieScreen || showAllExtraFilters) {
                    FilterSheetSection(title = stringResource(R.string.filter_duration), icon = Icons.Default.Timer) {
                        FilterChipOptionsRow(
                            options = durationOptions(),
                            selected = setOf(filters.duration),
                            onSelect = { onFiltersChanged(filters.copy(duration = it)) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterSheetSection(
    title: String,
    icon: ImageVector? = null,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Round 68: section icon beside the title.
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp).padding(end = 6.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        content()
    }
}

/** Horizontal chip row for one filter's options (selected chip checked).
 * Round 13 — [selected] is a set: single-select callers pass
 * `setOf(value)`, multi-select callers the whole set (with the "All"
 * value included when the set is empty, so it reads as selected). */
@Composable
private fun <T> FilterChipOptionsRow(
    options: List<FilterOption<T>>,
    selected: Set<T>,
    onSelect: (T) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 4.dp)
    ) {
        itemsIndexed(options, key = { index, _ -> index }) { _, option ->
            val isSelected = option.value in selected
            FilterChip(
                colors = glassFilterChipColors(),
                // Round 77, item 1: shared matte chip border (see
                // ActiveFilterChips); selected keeps its primary edge.
                border = glassControlChipBorder(selected = isSelected),
                selected = isSelected,
                onClick = { onSelect(option.value) },
                label = {
                    // Round 68: icon / flag / logo inside the chip
                    // label; the selected check stays the leading
                    // icon slot, so selection reads as before.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        option.leading?.let { leading ->
                            FilterLeadingVisual(leading, isSelected, compact = true)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(option.label, maxLines = 1)
                    }
                },
                leadingIcon = if (isSelected) {
                    {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else null,
                modifier = Modifier.tvFocusBorder(SmallCardShape)
            )
        }
    }
}

/** One-line current-value row (country / language): tap opens the picker. */
@Composable
private fun FilterSheetValueRow(
    value: String,
    onClick: () -> Unit,
    icon: ImageVector? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp).padding(end = 10.dp)
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.Default.ArrowDropDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun FilterTypeSelector(
    selectedFilterType: FilterType,
    onFilterTypeSelected: (FilterType) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val openMenu = { expanded = true }
    val isTv = DeviceUtils.isTv(LocalContext.current)
    // Round 11 — no highlight fill in glass styles: the sort button was a
    // solid primary slab. In glass it is the uniform glass fill with
    // onSurface text; DEFAULT keeps the solid primary button.
    val glassStyle = LocalVisualStyle.current != VisualStyle.DEFAULT

    // Round 77, item 1: single defined matte border in glass, no
    // stacked faint GlassCard border (see FilterPillButton).
    val pillBorder = if (glassStyle) glassControlChipBorder(selected = false) else null
    Card(
        onClick = if (isTv) openMenu else null,
        showGlassBorder = false,
        modifier = modifier.tvFocusItem("filter-sort")
            .width(150.dp).height(36.dp)
            .tvBringIntoViewOnFocus().tvFocusBorder(PillShape)
            .then(if (pillBorder != null) Modifier.border(pillBorder, PillShape)
                else Modifier)
            .then(if (isTv) Modifier else Modifier.clickable(onClick = openMenu)),
        shape = PillShape,
        colors = CardDefaults.cardColors(
            containerColor = if (glassStyle) glassFill(MaterialTheme.colorScheme.surfaceVariant)
                else MaterialTheme.colorScheme.primary,
            contentColor = if (glassStyle) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onPrimary
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Sort,
                    contentDescription = null,
                    tint = if (glassStyle) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp).padding(end = 4.dp)
                )
                Text(
                    text = stringResource(R.string.sort_label, stringResource(when (selectedFilterType) {
                        FilterType.DEFAULT -> R.string.sort_default
                        FilterType.BY_YEAR -> R.string.sort_by_year
                        FilterType.BY_IMDB -> R.string.sort_by_imdb
                        FilterType.NEWEST -> R.string.sort_newest
                        FilterType.OLDEST -> R.string.sort_oldest
                    })),
                    style = if (isTv) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                    color = if (glassStyle) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f), maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = stringResource(R.string.filters_sort_options),
                    tint = if (glassStyle) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.height(16.dp)
                )
            }
            
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                // Round 68: each sort option carries its icon
                // (same order/labels/selection as before).
                listOf(
                    FilterType.DEFAULT to R.string.sort_default,
                    FilterType.BY_YEAR to R.string.sort_by_year,
                    FilterType.BY_IMDB to R.string.sort_by_imdb,
                    FilterType.NEWEST to R.string.sort_newest,
                    FilterType.OLDEST to R.string.sort_oldest
                ).forEach { (sort, labelRes) ->
                    val isSelected = selectedFilterType == sort
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                FilterLeadingVisual(
                                    FilterLeading.Icon(sortIcon(sort)), isSelected
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    stringResource(labelRes),
                                    color = if (isSelected)
                                        MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        },
                        modifier = (if (isSelected)
                            Modifier.tvDialogInitialFocus() else Modifier).tvFocusBorder(),
                        onClick = {
                            onFilterTypeSelected(sort)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenreSelector(
    genres: List<Genre>,
    selectedGenreIds: Set<Int>,
    onGenreIdsSelected: (Set<Int>) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    // Phone: the ~50-genre list opens as a bottom sheet (see
    // GenreBottomSheet below). TV keeps the dropdown: a bottom sheet has
    // no D-pad focus model and TV has no navigation bar to collide with.
    var showSheet by remember { mutableStateOf(false) }
    val isTv = DeviceUtils.isTv(LocalContext.current)
    val openMenu = { if (isTv) expanded = true else showSheet = true }
    // Genre names come from the API in Persian only; translate for display
    // in EN locale. Filtering still uses the genre id, so this is display-only.
    val language = LanguageUtils.getSavedLanguage(LocalContext.current)
    // Round 11 — same as the sort button above: no solid secondary slab
    // in glass styles, just the uniform glass fill with onSurface text.
    val glassStyle = LocalVisualStyle.current != VisualStyle.DEFAULT

    // Round 13 — button label for the multi-select: no genre shows
    // "All Genres", one shows its name, several show the first name
    // plus how many more ("Action +2").
    val firstGenreName = selectedGenreIds.firstNotNullOfOrNull { id ->
        genres.find { it.id == id }
            ?.let { GenreTranslations.displayGenre(it.title, language) }
    }
    val selectedGenreTitle = multiSelectionLabel(
        firstGenreName, selectedGenreIds.size - 1,
        stringResource(R.string.genre_all), language
    )
    
    // Round 77, item 1: single defined matte border in glass, no
    // stacked faint GlassCard border (see FilterPillButton).
    val pillBorder = if (glassStyle) glassControlChipBorder(selected = false) else null
    Card(
        onClick = if (isTv) openMenu else null,
        showGlassBorder = false,
        modifier = modifier.tvFocusItem("filter-genre")
            .width(150.dp).height(36.dp)
            .tvBringIntoViewOnFocus().tvFocusBorder(PillShape)
            .then(if (pillBorder != null) Modifier.border(pillBorder, PillShape)
                else Modifier)
            .then(if (isTv) Modifier else Modifier.clickable(onClick = openMenu)),
        shape = PillShape,
        colors = CardDefaults.cardColors(
            containerColor = if (glassStyle) glassFill(MaterialTheme.colorScheme.surfaceVariant)
                else MaterialTheme.colorScheme.secondary,
            contentColor = if (glassStyle) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSecondary
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.MovieFilter,
                    contentDescription = null,
                    tint = if (glassStyle) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSecondary,
                    modifier = Modifier.size(16.dp).padding(end = 4.dp)
                )
                Text(
                    text = selectedGenreTitle,
                    style = if (isTv) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                    color = if (glassStyle) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSecondary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f), maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = stringResource(R.string.filters_genre_options),
                    tint = if (glassStyle) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSecondary,
                    modifier = Modifier.height(16.dp)
                )
            }
            
            // TV only: the phone picker is the bottom sheet below, because
            // this 51-item dropdown is what used to run past the bottom of
            // the screen and over the navigation bar.
            // Round 13 — multi-select: genre rows TOGGLE and the menu
            // stays open so several genres can be picked (a check marks
            // each selected row); "All Genres" clears the set and closes.
            if (isTv) {
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                FilterLeadingVisual(
                                    FilterLeading.Icon(Icons.Default.MovieFilter),
                                    selectedGenreIds.isEmpty()
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.genre_all), color = if (selectedGenreIds.isEmpty())
                                    MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                            }
                        },
                        modifier = (if (selectedGenreIds.isEmpty()) Modifier.tvDialogInitialFocus()
                            else Modifier).tvFocusBorder(),
                        onClick = {
                            onGenreIdsSelected(emptySet())
                            expanded = false
                        }
                    )

                    genres.forEach { genre ->
                        val isSelected = genre.id in selectedGenreIds
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp).padding(end = 4.dp)
                                        )
                                    }
                                    FilterLeadingVisual(genreLeading(genre.title), isSelected)
                                    Spacer(Modifier.width(8.dp))
                                    Text(GenreTranslations.displayGenre(genre.title, language), color = if (isSelected)
                                        MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                                }
                            },
                            modifier = (if (isSelected) Modifier.tvDialogInitialFocus()
                                else Modifier).tvFocusBorder(),
                            onClick = {
                                onGenreIdsSelected(selectedGenreIds.toggle(genre.id))
                            }
                        )
                    }
                }
            }
        }
    }

    if (showSheet) {
        GenreBottomSheet(
            genres = genres,
            selectedGenreIds = selectedGenreIds,
            onGenreIdsSelected = onGenreIdsSelected,
            onDismissRequest = { showSheet = false }
        )
    }
}

/**
 * Phone "All Genres" picker as a bottom sheet.
 *
 * Why not the old dropdown: the genre list is "All Genres" + ~50 genres,
 * and a Material dropdown sizes to its content, so the menu ran the full
 * height of the screen and its last rows sat underneath the system
 * navigation bar (and the app's bottom nav), with no usable scroll.
 *
 * Layout guarantees, verified against a 360dp-wide phone (~360x800dp):
 * - The sheet ends ABOVE the navigation bar: [ModalBottomSheet] is given
 *   `contentWindowInsets = { WindowInsets.navigationBars }`, so the system
 *   bar's height (~16dp gesture bar, ~48dp 3-button bar) is reserved as
 *   bottom inset instead of being drawn over.
 * - Sensible height, not full-screen: the content is capped at 70% of the
 *   screen height (0.7 x ~800dp = ~560dp). Header (~56dp incl. close
 *   button) + drag handle (~22dp) leave ~480dp of list, i.e. ~10 rows of
 *   48dp visible at once.
 * - The list scrolls internally: the rows live in a [LazyColumn] with
 *   weight(1f) inside the capped column, plus 16dp bottom content
 *   padding, so all 51 rows are reachable and the last one never sits
 *   under the nav bar or the bottom nav (the sheet is modal, drawn above
 *   the app's bottom nav, with a scrim over it).
 * - Rows are full-width 48dp touch targets; every selected genre
 *   shows a check mark. Round 13 — tapping a row TOGGLES that genre
 *   (union with the others) and the sheet stays open so several can
 *   be picked; "All Genres" clears the set. Tapping a row filters by
 *   genre id exactly as the old dropdown did — display names are
 *   translated, ids are untouched. Close with the X.
 * - Round 13: a search box sits above the list (same field as the
 *   round-12 country sheet). It matches the Persian title and the
 *   English translation, narrows the displayed rows only, and shows
 *   the "no results" empty state when nothing matches.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GenreBottomSheet(
    genres: List<Genre>,
    selectedGenreIds: Set<Int>,
    onGenreIdsSelected: (Set<Int>) -> Unit,
    onDismissRequest: () -> Unit
) {
    val language = LanguageUtils.getSavedLanguage(LocalContext.current)
    // Open at the capped height, not half-expanded: with ~50 rows a
    // half-height sheet would show only ~4 genres before scrolling.
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    // Round 13 — search box, same OutlinedTextField pattern as the
    // round-12 country sheet: narrows the list only, selection still
    // filters by genre id. Matches the Persian title and the English
    // translation (round-6 map), so "action" and "اکشن" both work.
    var query by remember { mutableStateOf("") }
    val allGenresLabel = stringResource(R.string.genre_all)
    val visibleGenres = remember(genres, query, language) {
        if (query.isBlank()) genres
        else genres.filter { genreMatchesSearch(it, query, language) }
    }
    val showAllRow = query.isBlank() || matchesSearch(allGenresLabel, query)
    AppModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        // Round 10: same rule as dialogs — the sheet is one uniform glass
        // surface (0.78 floor in glass styles so the ~50 rows stay
        // readable over the scrim), the plain scheme surface in DEFAULT.
        containerColor = glassDialogColor(),
        dragHandle = { BottomSheetDefaults.DragHandle() },
        contentWindowInsets = { WindowInsets.navigationBars },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.7f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeading(
                    text = stringResource(R.string.genre_all),
                    icon = Icons.Default.MovieFilter,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismissRequest) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.filter_search_genres)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                if (!showAllRow && visibleGenres.isEmpty()) {
                    item(key = "genre-empty") {
                        NoResultsMessage(
                            stringResource(R.string.no_results_found),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                    }
                }
                if (showAllRow) {
                    item(key = "genre-all") {
                        GenreSheetRow(
                            label = allGenresLabel,
                            leading = FilterLeading.Icon(Icons.Default.MovieFilter),
                            selected = selectedGenreIds.isEmpty(),
                            onClick = { onGenreIdsSelected(emptySet()) }
                        )
                    }
                }
                items(visibleGenres, key = { it.id }) { genre ->
                    GenreSheetRow(
                        label = GenreTranslations.displayGenre(genre.title, language),
                        leading = genreLeading(genre.title),
                        selected = genre.id in selectedGenreIds,
                        onClick = { onGenreIdsSelected(selectedGenreIds.toggle(genre.id)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun GenreSheetRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingLabel: String? = null,
    leading: FilterLeading? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .then(modifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Round 68: icon / flag / network logo before the label.
        if (leading != null) {
            FilterLeadingVisual(leading, selected)
            Spacer(Modifier.width(10.dp))
        }
        // Round 69, item 2 — actor/director names were truncated
        // («Clint Eastwo…», «Akshay Kum…»): the name had
        // weight(1f, fill = false) AND a Spacer(weight(1f)) after
        // the count, so name and spacer split the row's free width
        // equally and the name got only ~half the row. Now the name
        // takes all the width the count and check leave (weight 1f,
        // no spacer) and may wrap to a second line, so a normal
        // name never ellipsises; the count is a muted trailing
        // label at the far end instead of competing with the name
        // on its line. Rows without a trailing label (genres,
        // countries, networks) keep their single-line look.
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = if (trailingLabel != null) 2 else 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (trailingLabel != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = trailingLabel.trim(),
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1
            )
        }
        if (selected) {
            if (trailingLabel != null) Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}
