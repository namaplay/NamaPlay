package com.namaplay.app.components

import android.content.Context
import android.view.KeyEvent
import android.widget.Toast
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.namaplay.app.R
import com.namaplay.app.data.model.Country
import com.namaplay.app.data.model.FavoriteItem
import com.namaplay.app.data.model.Movie
import com.namaplay.app.data.model.Poster
import com.namaplay.app.data.model.Series
import com.namaplay.app.data.model.canonicalFavoriteType
import com.namaplay.app.data.model.toFavoriteItem
import com.namaplay.app.data.repository.CountryNames
import com.namaplay.app.navigation.tvDialogInitialFocus
import com.namaplay.app.notifications.FollowSeriesMenuItem
import com.namaplay.app.notifications.SeriesFollowTarget
import com.namaplay.app.notifications.rememberSeriesFollowToggle
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.ui.theme.GlassAlertDialog as AlertDialog
import com.namaplay.app.ui.theme.GlassDropdownMenu
import com.namaplay.app.ui.theme.LargeCardCornerRadius
import com.namaplay.app.ui.theme.PillShape
import com.namaplay.app.ui.theme.pressScale
import com.namaplay.app.ui.theme.staggeredAppear
import com.namaplay.app.utils.formatRating
import com.namaplay.app.utils.CardCountryDisplay
import com.namaplay.app.utils.CardDisplayLogic
import com.namaplay.app.utils.CardDisplaySettings
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.utils.TitleLanguage
import com.namaplay.app.utils.formatYear
import com.namaplay.app.utils.localizeDigits
import java.util.Locale
import kotlin.math.sqrt
import androidx.compose.material.icons.filled.Delete

/**
 * One poster (grid card or list row) that the favourite long-press menu /
 * heart can act on. [toFavoriteItem] is a lambda so the FavoriteItem — and
 * its addedAt timestamp — is built at the moment the user saves, not at
 * composition time.
 */
data class PosterFavoriteTarget(
    val id: Int,
    val type: String, // "movie" or "series"
    val title: String,
    val faTitle: String? = null,
    val toFavoriteItem: () -> FavoriteItem
)

/**
 * Long-press menu for one poster (round 9, item 6): a favourite toggle
 * item — "Add to Favorites" when the item is not favourited, "Remove
 * from Favorites" when it is — plus, for series only, the round-49
 * follow/unfollow item ([followTarget], null for movies so they never
 * show it; the item itself renders nothing on TV). The card owns the
 * menu (it must live inside the card's Box to anchor to the card); the
 * screen owns the actions.
 */
data class PosterFavoriteMenu(
    val isFavorite: Boolean,
    val onAdd: () -> Unit,
    val onRemove: () -> Unit,
    val followTarget: SeriesFollowTarget? = null
)

/**
 * Screen-level state for the poster favourite menu + heart (round 9).
 *
 * Favourite state is the set of "type:id" keys from the favourites store,
 * read once and re-read on ON_RESUME — the same rule as the view mode, so
 * a favourite added/removed on the details screen (or another screen) is
 * picked up when coming back here. Every add/remove through this state
 * refreshes the keys immediately, so the heart appears/disappears without
 * leaving the screen.
 *
 * Add reuses the detail-screen heart flow exactly: saveFavorite, toast,
 * then the playlist chooser (the item must already be saved before the
 * chooser opens). Remove reuses the detail-screen removal: removeFavorite
 * plus dropping the item from every playlist, behind the shared
 * remove-confirmation dialog rendered by [PosterFavoriteDialogs].
 */
class PosterFavoriteState(
    private val context: Context,
    private val scope: CoroutineScope
) {
    var favoriteKeys by mutableStateOf(loadKeys())
        private set
    var removeTarget by mutableStateOf<PosterFavoriteTarget?>(null)
        private set
    var chooserTarget by mutableStateOf<PosterFavoriteTarget?>(null)
        private set

    fun refresh() {
        favoriteKeys = loadKeys()
    }

    // Keys are canonical («series:id»): catalogue posters say
    // «serie», the details screen saves «series» — both must
    // hit the same key or the bookmark badge never shows for
    // a series bookmarked from its details page.
    private fun loadKeys(): Set<String> =
        StorageUtils.loadAllFavorites(context)
            .map { "${canonicalFavoriteType(it.type)}:${it.id}" }.toSet()

    fun isFavorite(target: PosterFavoriteTarget): Boolean =
        "${canonicalFavoriteType(target.type)}:${target.id}" in favoriteKeys

    // Bookmarked flag without the menu (TV surfaces show the
    // badge but have no long-press menu).
    fun isFavorite(movie: Movie): Boolean =
        "${canonicalFavoriteType(movie.type)}:${movie.id}" in favoriteKeys

    fun isFavorite(series: Series): Boolean =
        "${canonicalFavoriteType(series.type)}:${series.id}" in favoriteKeys

    fun isFavorite(poster: Poster): Boolean =
        "${canonicalFavoriteType(poster.type)}:${poster.id}" in favoriteKeys

    // Round 49 (item 4): series menus also carry the follow target;
    // movies pass null and never show the follow option. Poster type
    // is "movie"/"serie", so the poster overload asks isSeries().
    fun menuFor(movie: Movie): PosterFavoriteMenu = menuFor(
        PosterFavoriteTarget(movie.id, movie.type, movie.title, movie.faTitle) {
            movie.toFavoriteItem()
        },
        followTarget = null
    )

    fun menuFor(series: Series): PosterFavoriteMenu = menuFor(
        PosterFavoriteTarget(series.id, series.type, series.title, series.faTitle) {
            series.toFavoriteItem()
        },
        followTarget = SeriesFollowTarget.fromSeries(series)
    )

    fun menuFor(poster: Poster): PosterFavoriteMenu = menuFor(
        PosterFavoriteTarget(poster.id, poster.type, poster.title, poster.faTitle) {
            poster.toFavoriteItem()
        },
        followTarget = SeriesFollowTarget.fromPoster(poster)
    )

    fun menuFor(
        target: PosterFavoriteTarget,
        followTarget: SeriesFollowTarget? = null
    ): PosterFavoriteMenu =
        PosterFavoriteMenu(
            isFavorite = isFavorite(target),
            onAdd = { addToFavorites(target) },
            onRemove = { removeTarget = target },
            followTarget = followTarget
        )

    /**
     * Save + toast + open the playlist chooser, as the detail
     * heart does. Round 65 (item 4): the heart state flips at
     * once and the favourites file write runs on IO — it used to
     * encode + atomically write the whole favourites file
     * synchronously inside the menu tap. The chooser still opens
     * only after the save, exactly as before.
     */
    private fun addToFavorites(target: PosterFavoriteTarget) {
        favoriteKeys = favoriteKeys +
            "${canonicalFavoriteType(target.type)}:${target.id}"
        scope.launch {
            withContext(Dispatchers.IO) {
                StorageUtils.saveFavorite(context, target.toFavoriteItem())
            }
            refresh()
            Toast.makeText(context, context.getString(R.string.added_to_favorites),
                Toast.LENGTH_SHORT).show()
            chooserTarget = target
        }
    }

    /**
     * Confirmed removal: favourites file + every playlist, then
     * refresh. Round 65 (item 4): UI first, one batched playlist
     * write on IO instead of one full write per playlist on the
     * tap.
     */
    fun confirmRemove(target: PosterFavoriteTarget) {
        favoriteKeys = favoriteKeys -
            "${canonicalFavoriteType(target.type)}:${target.id}"
        removeTarget = null
        Toast.makeText(context, context.getString(R.string.removed_from_favorites),
            Toast.LENGTH_SHORT).show()
        scope.launch {
            withContext(Dispatchers.IO) {
                StorageUtils.removeFavorite(context, target.id, target.type)
                StorageUtils.removeFavoriteFromAllGroups(context, target.id, target.type)
            }
            refresh()
        }
    }

    fun dismissRemove() {
        removeTarget = null
    }

    fun dismissChooser() {
        chooserTarget = null
    }
}

/**
 * One [PosterFavoriteState] per screen. Re-reads the favourites store on
 * resume, so a favourite changed on the details screen is picked up here.
 */
@Composable
fun rememberPosterFavorites(): PosterFavoriteState {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val state = remember(context) {
        PosterFavoriteState(context.applicationContext, scope)
    }

    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) state.refresh()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return state
}

/**
 * The two dialogs the poster favourite menu / heart need, shared by every
 * screen that shows posters: the remove-confirmation (same strings as the
 * detail-screen and Favorites-screen removals) and the playlist chooser
 * that follows an add. Render once per screen, next to the state.
 */
@Composable
fun PosterFavoriteDialogs(state: PosterFavoriteState) {
    val removeTarget = state.removeTarget
    if (removeTarget != null) {
        val displayTitle = TitleLanguage.displayTitle(
            TitleLanguage.usePersianTitles(), removeTarget.title, removeTarget.faTitle
        )
        AlertDialog(
            onDismissRequest = { state.dismissRemove() },
            title = { DialogTitle(stringResource(R.string.favorite_delete), Icons.Default.Delete, destructive = true) },
            text = { Text(stringResource(R.string.remove_favorite_confirm, displayTitle)) },
            confirmButton = {
                TextButton(
                    onClick = { state.confirmRemove(removeTarget) },
                    modifier = Modifier.tvFocusBorder(PillShape)
                ) { Text(stringResource(R.string.remove)) }
            },
            dismissButton = {
                TextButton(
                    onClick = { state.dismissRemove() },
                    modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(PillShape)
                ) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
    val chooserTarget = state.chooserTarget
    if (chooserTarget != null) {
        PlaylistChooserDialog(
            itemId = chooserTarget.id,
            itemType = chooserTarget.type,
            onDismiss = { state.dismissChooser() },
            onSaved = { state.dismissChooser() }
        )
    }
}

/** Round 128, items 2/7/8 — shared poster-card metrics, one place
 * so grid, Home rows, Similar, Bookmarks and Continue Watching can
 * never drift: frameless poster, 16dp grid row gap (applied by
 * the grid screens).
 *
 * Round 130 — year/country sit in a small meta line ABOVE the
 * poster (Jason's Similar Titles screenshot) and the two-line
 * title below it. The gaps are NOMINAL box gaps, chosen so the
 * VISUAL glyph gaps are ~6dp poster->title and ~4dp
 * meta->poster: the title/meta line boxes carry ~2dp of font
 * leading above/below the glyphs (ascent/descent space, even
 * with font padding off), so the old nominal 6dp/4dp read as
 * ~8dp/~6dp on Jason's Home screenshot, on top of the reserved
 * second title line. Nominal 4dp/2dp + that leading lands on
 * the visual targets at fontScale 1.0 and stays proportional
 * at larger scales (the leading grows with the font). */
object PosterCardMetrics {
    val posterTitleGap = 4.dp
    val titleMetaGap = 2.dp
    /** Nominal gap between the above-poster meta line and poster. */
    val metaPosterGap = 2.dp
    val gridRowGap = 16.dp
    /** Bookmarks ⋮ on poster: 35dp visual disc, 40dp touch. */
    val bookmarksMenuVisual = 35.dp
    val bookmarksMenuTouch = 40.dp
    /** Round 129: gap between the year line and a wrapped country
     * line inside the fixed meta slot. */
    val metaInterLineGap = 2.dp
    /** Round 131, item 7: year/country meta line inset from BOTH
     * card edges (it sat flush edge-to-edge under the single-line
     * title — Jason's screenshot). 4dp matches the poster badges'
     * own 4dp inset, so the meta aligns with them; year stays at
     * the logical start and country at the logical end inside the
     * inset, fa and en alike, at every font size (dp, not sp, so
     * the inset itself never balloons with the font slider). The
     * title and poster stay edge-to-edge, and the slot height is
     * untouched, so uniform card height is preserved. Shared by
     * CompactPosterCard (grid/Home/Similar/Bookmarks/Search/…),
     * its placeholder and Continue Watching's country line. */
    val metaHorizontalInset = 4.dp
}

/**
 * Round 128, item 7 — poster badge text (rating / type) must not
 * balloon with the font-size slider / system font scale: on a
 * 3-column card the 10sp badge rendered 13dp at extra-large and
 * covered the poster. Growth is dampened (square root), not
 * frozen: at scale 1.3 the badge renders ~11.4dp instead of 13dp,
 * at 1.69 ~13dp instead of 16.9dp; at or below 1.0 it is the
 * original size. Pure, so the curve is unit-testable.
 */
fun posterBadgeFontSizeSp(baseSp: Float, fontScale: Float): Float =
    if (fontScale <= 1f) baseSp else baseSp / sqrt(fontScale)

/**
 * Round 128, item 7 — compact card line height: the typography
 * lineHeight (20sp on 14sp bodyMedium = 1.43x) leaves a loose
 * two-line title and a tall meta line, worst at extra-large font.
 * Round 130: at most 1.28x fontSize (was 1.36x — Jason's Home
 * screenshot still read loose: the reserved two-line title slot
 * pushed a one-line title's meta far below the title, and the
 * meta slot reserved a second line most cards never use).
 * Never above the typography value when that is already
 * tighter; the bundled fonts' glyph overflow (~1.62x natural
 * line, see CardTitleText) is absorbed by the gaps around the
 * fixed title slot, never by stretching a line. Pure.
 */
fun compactCardLineHeightSp(fontSizeSp: Float, lineHeightSp: Float): Float =
    minOf(lineHeightSp, fontSizeSp * 1.28f)

/**
 * [compactCardLineHeightSp] applied to a whole style. Round 130:
 * font padding is off too — the meta/country/genre texts kept
 * the platform font padding the title already dropped (round
 * 78), which added leading above/below their glyphs inside the
 * line box and inflated every visual gap around them.
 */
fun TextStyle.compactCardLineHeight(): TextStyle =
    if (fontSize.isSp && lineHeight.isSp) copy(
        lineHeight = compactCardLineHeightSp(fontSize.value, lineHeight.value).sp,
        platformStyle = androidx.compose.ui.text.PlatformTextStyle(
            includeFontPadding = false
        )
    ) else this

/**
 * Round 128, item 7 — does the country take its own full-width
 * line under the year instead of ellipsising beside it? True only
 * when year + guaranteed gap + the country's natural width do not
 * fit the card; a country that fits stays on the year line
 * (round 69/70 layout), and with no year there is nothing to wrap
 * away from. Pure.
 */
fun countryWrapsToOwnLine(
    yearWidthDp: Float,
    countryWidthDp: Float,
    availableWidthDp: Float,
    gapDp: Float
): Boolean = yearWidthDp > 0f &&
    yearWidthDp + gapDp + countryWidthDp > availableWidthDp

/**
 * Round 129/130 — lines RESERVED in the poster meta slot, from
 * the card-display settings alone: one line whenever year or
 * country is shown, none when neither is. Round 129 reserved
 * two lines (year + possibly-wrapped country) on every card,
 * so the common one-line meta sat above a full empty line of
 * dead space (Jason's round-130 Home screenshot). The reserve
 * only has to pin the meta's TOP — that is already guaranteed
 * by the fixed title slot above it — while a country that
 * actually wraps grows its own card (CardTextSlot is a minimum
 * height, round 130) instead of truncating; no card carries
 * the empty line unused. An item missing its year/country
 * data still reserves the one line. Pure.
 */
fun posterMetaSlotLines(
    showYear: Boolean,
    countryDisplay: CardCountryDisplay
): Int =
    if (showYear || countryDisplay != CardCountryDisplay.NONE) 1 else 0

/**
 * Round 58, item 10 — slightly wider poster cards in horizontal rows
 * (Home popular rows, details "similar titles"): 140 -> 152dp on
 * phones, 170 -> 184dp on TV (~+8%). One shared pair of widths so the
 * rows can never drift apart again; the card itself (2:3 poster,
 * uniform-slot info area, round 129) is unchanged, only
 * the row cell is wider, so titles get more room
 * per line instead of clipping sooner.
 */
val PosterRowCardWidthPhone: Dp = 152.dp
val PosterRowCardWidthTv: Dp = 184.dp

/**
 * Discovery bookmark mark gate: the surface must opt in
 * ([showBookmarkBadge], discovery surfaces only) AND the title must
 * already be bookmarked. Bookmarks / Last Watched / Continue
 * Watching / Downloads never opt in; unbookmarked titles show no
 * outline placeholder.
 */
internal fun shouldShowBookmarkBadge(
    showBookmarkBadge: Boolean,
    isBookmarked: Boolean
): Boolean = showBookmarkBadge && isBookmarked

/**
 * The filled bookmark mark itself: a matte dark disc sized to
 * read clearly on the poster (30dp on phone, 36dp on TV where
 * posters are larger and viewed from farther away). Purely
 * visual — no clickable, no focus stop; shared by the grid
 * card and the list row.
 */
@Composable
internal fun BookmarkBadge(modifier: Modifier = Modifier) {
    val isTv = DeviceUtils.isTv(LocalContext.current)
    Box(
        modifier
            .background(Color.Black.copy(alpha = 0.72f), CircleShape)
            .padding(if (isTv) 7.dp else 6.dp)
    ) {
        Icon(
            Icons.Default.Bookmark,
            contentDescription = stringResource(R.string.content_favorite),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(if (isTv) 22.dp else 18.dp)
        )
    }
}

/** Same compact, 2:3 poster in movies, series, search, favorites (and country results). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CompactPosterCard(
    title: String, image: String, imdb: Double, year: Int, typeLabel: String,
    onClick: () -> Unit, modifier: Modifier = Modifier, focusKey: String? = null,
    thinTvFocus: Boolean = true,
    overlay: @Composable BoxScope.() -> Unit = {},
    faTitle: String? = null,
    // Round 9, item 6 — long-press favourite menu (Explore / Home / Search,
    // phone only: callers pass null on TV, where there is no long-press
    // gesture). When non-null the card takes the single-gesture path below
    // (tap = details, long-press = menu) and the filled heart is shown
    // when the item is favourited; the heart tap runs onRemove, i.e. the
    // caller opens the remove-confirmation dialog.
    favoriteMenu: PosterFavoriteMenu? = null,
    // Bookmarked flag without the long-press menu (Favorites screen
    // passes it; the badge stays off there — see [showBookmarkBadge]).
    // [onFavoriteClick] is kept for call-site compatibility only: the
    // old tappable poster disc is gone, removal is menu-only now.
    isFavorite: Boolean = false,
    @Suppress("UNUSED_PARAMETER") onFavoriteClick: (() -> Unit)? = null,
    // Discovery surfaces only (Home rows, Explore, Search, Countries,
    // genre/person/network results, Similar Titles): a small filled
    // bookmark mark on already-bookmarked posters. Default off, so
    // Bookmarks / Last Watched / Continue Watching / Downloads (which
    // never pass it) show no mark; unbookmarked titles never show one
    // either. Purely visual — removal stays in the long-press menu.
    showBookmarkBadge: Boolean = false,
    // Round 47, item 3 — one geometry for every poster card (Home
    // included; HomePosterCard below no longer passes larger values).
    // Frameless card (Jason's screenshots: poster clean edge-to-edge,
    // title below on the page background, no transparent glass frame
    // around the whole card): there is NO card surface at all — no
    // GlassCard fill/border/elevation in any visual style (glass,
    // light, dark, DEFAULT; GlassCard could not do this truly: even
    // with a transparent container + showGlassBorder=false it still
    // paints the Neon diagonal tint behind the whole card). The
    // poster fills the full card width and carries the shared
    // LargeCardCornerRadius (16dp) itself; the title/year/country sit
    // directly on the page background below it. [cardCornerRadius]
    // is that poster radius (and the TV gold-focus / press-indication
    // outline shape). [innerPadding] is kept only for source
    // compatibility with existing call sites and is no longer used:
    // there is no inset left to pad.
    cardCornerRadius: Dp = LargeCardCornerRadius,
    @Suppress("UNUSED_PARAMETER") innerPadding: Dp = 6.dp,
    titleStyle: TextStyle? = null,
    // Round 59, item 5 — staggered appearance in carousel rows: the
    // row passes the card's index and the card fades/rises in once
    // (Motion.kt staggeredAppear; saveable, so scrolling the row
    // does not replay it). Null (grids, search, favourites) = no
    // entrance animation, exactly as before.
    entranceIndex: Int? = null,
    // Round 69, item 3 — production country on the card: opposite
    // the year on the meta line when it fits, its own full-width
    // line under the year when it would truncate (round 128,
    // item 7). Empty (default) shows no country.
    countries: List<Country> = emptyList()

) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    // Round 59, item 5: entrance (rows only, see entranceIndex) +
    // tactile press scale 0.98 on every card, transform/alpha only.
    val motionModifier = Modifier
        .staggeredAppear(entranceIndex ?: 0, enabled = entranceIndex != null)
        .pressScale(interaction, pressedScale = 0.98f)
    // Round 129/130 — uniform compact slots. Year/country are a
    // small meta line above the poster (reserved one line from
    // the display settings, so posters align in a row even when
    // an item has no year/country data; a wrapped country grows
    // only its own card), and the title below the poster takes
    // the fixed two-line slot, so card height is uniform fa/en
    // at every font-size slider step. Compact
    // line heights (see compactCardLineHeightSp) and no extra
    // padding keep the slots tight — not the round-125 balloon.
    val typography = MaterialTheme.typography
    val resolvedTitleStyle = (titleStyle ?: typography.bodyMedium)
        .compactCardLineHeight()
    val metaStyle = typography.labelSmall.compactCardLineHeight()
    // Round 128, item 7: badge text growth dampened at large font.
    val badgeFontSize = posterBadgeFontSizeSp(
        10f, LocalDensity.current.fontScale).sp
    // Title language (Settings): Persian title when the provider supplies one.
    val displayTitle = TitleLanguage.displayTitle(TitleLanguage.usePersianTitles(), title, faTitle)
    // Frameless outline shape for the press indication + TV gold
    // focus ring. Meta text now sits above the poster and the
    // title below it, so a modest uniform radius outlines the
    // whole card without clipping glyphs at either text edge;
    // the poster keeps its own larger radius inside.
    val shape = RoundedCornerShape(8.dp)
    // Frameless: the poster is edge-to-edge, so its corners take the
    // full card radius (no concentric inset derivation any more).
    val posterCornerRadius = cardCornerRadius
    // Bookmarked state: the menu's when a menu is present, otherwise
    // the caller's own flag (Favorites screen). Only the discovery
    // badge below reads it; removal lives in the long-press menu /
    // the Favorites ⋮ menu, never on the badge itself.
    val heartFavorite = favoriteMenu?.isFavorite ?: isFavorite
    var menuOpen by remember { mutableStateOf(false) }
    // Round 42, item 4 — TV equivalent of the long-press (same
    // convention as ContinueWatchingCard / FavoritesScreen): MENU or a
    // held OK opens the menu; the key-up after a held OK is swallowed
    // so it never navigates. Only used in the menu branch below.
    var isFocused by remember { mutableStateOf(false) }
    var consumedLongPress by remember { mutableStateOf(false) }
    val isTv = DeviceUtils.isTv(LocalContext.current)
    // Round 70, item 2 — card display settings (Advanced): country
    // mode, year / rating / type visibility. Live state, loaded
    // once; defaults are the pre-round-70 look. Read here so every
    // grid / Home row / Similar / Favourites / search / Genre /
    // Country card follows the same choice.
    val cardContext = LocalContext.current
    remember(cardContext) { CardDisplaySettings.ensureLoaded(cardContext) }
    val countryDisplay = CardDisplaySettings.countryDisplay.value
    val showCardYear = CardDisplaySettings.showYear.value
    val showCardRating = CardDisplaySettings.showRating.value
    val showCardType = CardDisplaySettings.showType.value
    // Round 49 (item 4): follow toggle for the menu item below, hoisted
    // to card level so its permission launcher outlives the menu.
    val followToggle = rememberSeriesFollowToggle()

    // Round 129 slot heights, from the compact styles above.
    val titleSlotHeight = cardTextSlotHeight(resolvedTitleStyle, CARD_TITLE_LINES)
    val metaSlotLines = posterMetaSlotLines(showCardYear, countryDisplay)
    val metaSlotHeight = cardTextSlotHeight(
        metaStyle, metaSlotLines, PosterCardMetrics.metaInterLineGap)

    // The poster body, shared by both gesture paths below so the two never drift.
    val cardContent: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(posterCornerRadius))) {
                AsyncImage(model = image, contentDescription = displayTitle, contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize())
                if (imdb > 0.0 && showCardRating) {
                    Row(modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)
                        .clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.78f))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Star, contentDescription = null,
                            tint = Color(0xFFFFCA28), modifier = Modifier.size(11.dp))
                        Text(formatRating(imdb, LanguageUtils.getSavedLanguage(LocalContext.current)),
                            color = Color.White, fontSize = badgeFontSize, maxLines = 1)
                    }
                }
                if (showCardType) {
                    Text(typeLabel, modifier = Modifier.align(Alignment.BottomStart).padding(4.dp)
                        .clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.76f))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                        color = Color.White, fontSize = badgeFontSize, maxLines = 1)
                }
                // Filled bookmark mark, top-start (rating is
                // top-end, type bottom-start, the Favorites ⋮ menu
                // bottom-end — and Bookmarks never enables the badge,
                // so no collision there). Discovery surfaces only via
                // [showBookmarkBadge], bookmarked titles only, purely
                // visual: not clickable, so card tap / long-press are
                // untouched and it adds no TV focus stop. Phone and
                // TV alike; TV surfaces pass the bookmarked flag
                // without the long-press menu.
                if (shouldShowBookmarkBadge(showBookmarkBadge, heartFavorite)) {
                    BookmarkBadge(
                        modifier = Modifier.align(Alignment.TopStart).padding(4.dp)
                    )
                }
                overlay()
            }
            Spacer(Modifier.height(PosterCardMetrics.posterTitleGap))
            // Plain text: tapping the title behaves exactly like tapping
            // the card (opens details). It never copies (round 5).
            // Round 130: fixed compact TWO-line title slot below
            // the poster (year/country moved above it), so every
            // card in a row is the same height.
            // Frameless:
            // text sits directly on the page background under the
            // poster.
            // Round 73, item 4 — explicit primary text colour (see
            // git history: inheriting the old Card content colour put
            // titles in the secondary role, grey under a white
            // font-colour pick). Round 78: script-direction title.
                CardTitleReserve(reserveHeight = titleSlotHeight) { slotModifier ->
                    CardTitleText(displayTitle, style = resolvedTitleStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = CARD_TITLE_LINES,
                        modifier = slotModifier.then(
                            if (focusKey != null)
                                Modifier.tvFocusItem("$focusKey-title")
                            else Modifier))
                }
            if (metaSlotLines > 0) {
                Spacer(Modifier.height(PosterCardMetrics.titleMetaGap))
            }
            // Year/country below title (Jason final): year at the start, country
            // at the far end of the same line when it fits (rounds 69/70); when the
            // country's natural width would force it to ellipsise
            // beside the year, it wraps to its own full-width
            // line under the year instead (round 128, item 7) —
            // the full name shows, ellipsising only if it is
            // longer than the whole card. Widths are measured
            // with the real text measurer at the current font
            // scale, so the decision follows the font slider and
            // the 2/3-column card width.
            val language = LanguageUtils.getSavedLanguage(LocalContext.current)
            val yearVisible = year > 0 && showCardYear
            val countryVisible = countries.isNotEmpty() &&
                countryDisplay != CardCountryDisplay.NONE
            // One meta line is reserved from the settings
            // alone (metaSlotLines), even when this item has
            // no year/country data, so posters align across
            // the row; a wrapped country line grows this
            // card past the reserve instead of truncating.
            if (metaSlotLines > 0) {
              CardTextSlot(slotHeight = metaSlotHeight) { slotModifier ->
                if (yearVisible || countryVisible) {
                val yearText = if (yearVisible) formatYear(year, language) else ""
                // Round 131, item 7: inset from both card edges
                // (see PosterCardMetrics.metaHorizontalInset). The
                // padding is inside BoxWithConstraints, so maxWidth
                // below is the INSET width and the country-wrap
                // decision measures against the room the meta
                // actually has; year (start) / country (end)
                // alignment inside is unchanged, fa and en.
                BoxWithConstraints(
                    slotModifier.fillMaxWidth()
                        .padding(horizontal = PosterCardMetrics.metaHorizontalInset)
                ) {
                    val density = LocalDensity.current
                    val measurer = rememberTextMeasurer()
                    val countryNaturalWidth = if (countryVisible) {
                        val first = countries.first()
                        val label = when {
                            countryDisplay.showsName ->
                                CountryNames.displayCountry(first.title, language) +
                                    extraCountriesSuffix(countries.size, language)
                            countries.size > 1 ->
                                extraCountriesSuffix(countries.size, language).trim()
                            else -> ""
                        }
                        val textWidth = if (label.isEmpty()) 0f else with(density) {
                            measurer.measure(label, metaStyle).size.width.toDp().value
                        }
                        val flagWidth = if (countryDisplay.showsFlag) 16f else 0f
                        val innerGap = if (flagWidth > 0f && label.isNotEmpty()) 4f else 0f
                        flagWidth + innerGap + textWidth
                    } else 0f
                    val yearWidth = if (yearVisible) with(density) {
                        measurer.measure(yearText, metaStyle).size.width.toDp().value
                    } else 0f
                    val wraps = false && countryVisible && countryWrapsToOwnLine(
                        yearWidthDp = yearWidth,
                        countryWidthDp = countryNaturalWidth,
                        availableWidthDp = maxWidth.value,
                        gapDp = CardDisplayLogic.YEAR_COUNTRY_GAP_DP.toFloat()
                    )
                    if (wraps) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(
                                PosterCardMetrics.metaInterLineGap)
                        ) {
                            Text(yearText, style = metaStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1)
                            CardCountryLabel(
                                countries = countries,
                                language = language,
                                style = metaStyle,
                                display = countryDisplay,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (yearVisible) {
                                Text(yearText, style = metaStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1)
                            }
                            if (countryVisible) {
                                if (yearVisible) {
                                    Spacer(Modifier.width(
                                        CardDisplayLogic.YEAR_COUNTRY_GAP_DP.dp))
                                }
                                CardCountryLabel(
                                    countries = countries,
                                    language = language,
                                    style = metaStyle,
                                    display = countryDisplay,
                                    alignEnd = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                }
              }
            }
        }
    }

    if (favoriteMenu != null) {
        // Single-gesture path (same structural fix as ContinueWatchingCard,
        // round 3): exactly ONE gesture detector — a combinedClickable on
        // the frameless card column itself (tap = details, long-press =
        // favourite menu). Wrapping a clickable inner surface in an
        // outer combinedClickable would silently break the long-press
        // again: the inner clickable consumes the down first and
        // detectTapGestures never sees it. So nothing inside is
        // clickable (except the bookmark disc, as before); the
        // combinedClickable carries the tap, the long-press, the focus
        // interaction source and the press indication, clipped to the
        // frameless outline shape above.
        // Round 42, item 4 — TV: the key handler opens the same menu
        // (MENU key or held OK, mirroring ContinueWatchingCard); the
        // combinedClickable alone cannot see a held OK on TV.
        Box(modifier = modifier.then(motionModifier)) {
            Column(
                modifier = (if (focusKey != null) Modifier.tvFocusItem(focusKey) else Modifier)
                    .fillMaxWidth()
                    .tvBringIntoViewOnFocus(margin = 4.dp, horizontalMargin = 0.dp)
                    .goldFocus(focused, shape, scaleOnFocus = true,
                        thin = thinTvFocus && DeviceUtils.isTv(LocalContext.current))
                    .onFocusChanged { isFocused = it.hasFocus }
                    .then(
                        if (isTv) {
                            Modifier.onPreviewKeyEvent { event ->
                                if (!isFocused) return@onPreviewKeyEvent false
                                val code = event.nativeKeyEvent.keyCode
                                val isOk = code == KeyEvent.KEYCODE_DPAD_CENTER ||
                                    code == KeyEvent.KEYCODE_ENTER
                                if (event.nativeKeyEvent.action == KeyEvent.ACTION_UP &&
                                    isOk && consumedLongPress
                                ) {
                                    consumedLongPress = false
                                    return@onPreviewKeyEvent true // Never navigate after opening the menu with long OK.
                                }
                                when {
                                    code == KeyEvent.KEYCODE_MENU -> {
                                        if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                                            menuOpen = true
                                        }
                                        true
                                    }
                                    isOk -> {
                                        if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                                            event.nativeKeyEvent.repeatCount > 0
                                        ) {
                                            consumedLongPress = true
                                            menuOpen = true
                                            true
                                        } else false
                                    }
                                    else -> false
                                }
                            }
                        } else Modifier
                    )
                    .clip(shape)
                    .combinedClickable(
                        interactionSource = interaction,
                        indication = LocalIndication.current,
                        onClick = onClick,
                        onLongClick = { menuOpen = true }
                    )
            ) { cardContent() }
            GlassDropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false }
            ) {
                DropdownMenuItem(
                    text = {
                        Text(stringResource(
                            if (favoriteMenu.isFavorite) R.string.favorite_delete
                            else R.string.favorite_add
                        ))
                    },
                    // Round 69 (item 9): action icon per menu row.
                    leadingIcon = {
                        MenuActionIcon(
                            if (favoriteMenu.isFavorite) Icons.Default.Delete
                            else Icons.Default.Bookmark,
                            destructive = favoriteMenu.isFavorite
                        )
                    },
                    modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(),
                    onClick = {
                        menuOpen = false
                        if (favoriteMenu.isFavorite) favoriteMenu.onRemove()
                        else favoriteMenu.onAdd()
                    }
                )
                // Round 49 (item 4): follow/unfollow for series (null
                // target for movies; renders nothing on TV).
                favoriteMenu.followTarget?.let { target ->
                    FollowSeriesMenuItem(
                        target = target,
                        toggle = followToggle,
                        onDone = { menuOpen = false },
                        modifier = Modifier.tvFocusBorder()
                    )
                }
            }
        }
    } else {
        // Plain path: the frameless column itself is clickable (tap =
        // details), with the same interaction source (press scale +
        // TV focus state), the same press indication clipped to the
        // frameless outline shape, and the Button role the old
        // clickable Card provided.
        Column(
            modifier = (if (focusKey != null) modifier.tvFocusItem(focusKey) else modifier)
                .then(motionModifier)
                .fillMaxWidth().tvBringIntoViewOnFocus(margin = 4.dp, horizontalMargin = 0.dp)
                .goldFocus(focused, shape, scaleOnFocus = true,
                    thin = thinTvFocus && DeviceUtils.isTv(LocalContext.current))
                .clip(shape)
                .clickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClick = onClick
                )
        ) { cardContent() }
    }
}

/** Home carousel variant of [CompactPosterCard]. Round 47, item 3: the
 * Home card no longer has its own larger geometry (20dp card / 14dp
 * poster) — its bottom corners were visibly rounder than the poster and
 * than every grid card, which is what Jason arrowed. It renders the
 * exact same frameless card as the grids (poster edge-to-edge at the
 * 16dp radius, title/year on the background below, bodyMedium title,
 * same compact info area); the wrapper stays so Home call sites keep
 * their name. */
@Composable
fun HomePosterCard(
    title: String, image: String, imdb: Double, year: Int, typeLabel: String,
    onClick: () -> Unit, modifier: Modifier = Modifier, focusKey: String? = null,
    faTitle: String? = null,
    favoriteMenu: PosterFavoriteMenu? = null,
    isFavorite: Boolean = false,
    entranceIndex: Int? = null,
    countries: List<Country> = emptyList(),
    // Home rows are a discovery surface; HomeScreen opts in.
    showBookmarkBadge: Boolean = false
) {
    CompactPosterCard(
        title = title, image = image, imdb = imdb, year = year, typeLabel = typeLabel,
        onClick = onClick, modifier = modifier, focusKey = focusKey,
        faTitle = faTitle, favoriteMenu = favoriteMenu, countries = countries,
        isFavorite = isFavorite,
        showBookmarkBadge = showBookmarkBadge,
        titleStyle = MaterialTheme.typography.bodyMedium,
        entranceIndex = entranceIndex
    )
}

/** Placeholder mirrors the frameless real card: meta bar above
 * the poster shimmer, two-line title slot below it, no
 * frame/fill/border — loading rows are as tall as loaded
 * ones, same gaps. */
@Composable
fun CompactPosterPlaceholder(
    modifier: Modifier = Modifier,
    // Kept for source compatibility with the Home call sites that
    // still pass them, but no longer used — the placeholder derives
    // the real card's exact frameless geometry itself (poster at
    // LargeCardCornerRadius, no inset).
    @Suppress("UNUSED_PARAMETER") posterCornerRadius: Dp = LargeCardCornerRadius,
    @Suppress("UNUSED_PARAMETER") innerPadding: Dp = 6.dp
) {
    val transition = rememberInfiniteTransition(label = "posterShimmer")
    val offset by transition.animateFloat(-280f, 280f,
        infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "posterGradient")
    val colors = MaterialTheme.colorScheme
    val brush = Brush.linearGradient(listOf(colors.surfaceVariant,
        colors.onSurface.copy(alpha = 0.16f), colors.surfaceVariant),
        start = Offset(offset, 0f), end = Offset(offset + 220f, 240f))
    val typography = MaterialTheme.typography
    val density = LocalDensity.current
    val titleStyle = typography.bodyMedium.compactCardLineHeight()
    val metaStyle = typography.labelSmall.compactCardLineHeight()
    val titleBarHeight = with(density) { titleStyle.lineHeight.toDp() }
    val metaBarHeight = with(density) { metaStyle.lineHeight.toDp() }
    // Same settings-sized meta slot as the real card.
    val placeholderContext = LocalContext.current
    remember(placeholderContext) {
        CardDisplaySettings.ensureLoaded(placeholderContext)
    }
    val metaSlotLines = posterMetaSlotLines(
        CardDisplaySettings.showYear.value,
        CardDisplaySettings.countryDisplay.value
    )
    val posterShape = RoundedCornerShape(LargeCardCornerRadius)
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f)
            .clip(posterShape).background(brush))
        Spacer(Modifier.height(PosterCardMetrics.posterTitleGap))
        CardTextSlot(
            slotHeight = cardTextSlotHeight(titleStyle, CARD_TITLE_LINES)
        ) { slotModifier ->
            Spacer(slotModifier.fillMaxWidth(0.85f).height(titleBarHeight)
                .clip(RoundedCornerShape(6.dp)).background(brush))
        }
        if (metaSlotLines > 0) {
            Spacer(Modifier.height(PosterCardMetrics.titleMetaGap))
            CardTextSlot(
                slotHeight = cardTextSlotHeight(
                    metaStyle, metaSlotLines,
                    PosterCardMetrics.metaInterLineGap)
            ) { slotModifier ->
                // Same both-edges meta inset as the real card
                // (round 131, item 7), so the bar does not jump
                // sideways when the real meta replaces it.
                Box(slotModifier.fillMaxWidth()
                    .padding(horizontal = PosterCardMetrics.metaHorizontalInset)) {
                    Spacer(Modifier.fillMaxWidth(0.45f).height(metaBarHeight)
                        .clip(RoundedCornerShape(6.dp)).background(brush))
                }
            }
        }
    }
}
