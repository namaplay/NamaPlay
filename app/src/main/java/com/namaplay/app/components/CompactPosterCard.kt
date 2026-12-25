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
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import com.namaplay.app.data.model.toFavoriteItem
import com.namaplay.app.navigation.tvDialogInitialFocus
import com.namaplay.app.notifications.FollowSeriesMenuItem
import com.namaplay.app.notifications.SeriesFollowTarget
import com.namaplay.app.notifications.rememberSeriesFollowToggle
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.ui.theme.GlassAlertDialog as AlertDialog
import com.namaplay.app.ui.theme.GlassCard
import com.namaplay.app.ui.theme.glassFill
import com.namaplay.app.ui.theme.GlassDropdownMenu
import com.namaplay.app.ui.theme.LargeCardCornerRadius
import com.namaplay.app.ui.theme.PillShape
import com.namaplay.app.ui.theme.concentricInnerRadius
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

    private fun loadKeys(): Set<String> =
        StorageUtils.loadAllFavorites(context).map { "${it.type}:${it.id}" }.toSet()

    fun isFavorite(target: PosterFavoriteTarget): Boolean =
        "${target.type}:${target.id}" in favoriteKeys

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
        favoriteKeys = favoriteKeys + "${target.type}:${target.id}"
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
        favoriteKeys = favoriteKeys - "${target.type}:${target.id}"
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

/**
 * Round 58, item 10 — slightly wider poster cards in horizontal rows
 * (Home popular rows, details "similar titles"): 140 -> 152dp on
 * phones, 170 -> 184dp on TV (~+8%). One shared pair of widths so the
 * rows can never drift apart again; the card itself (2:3 poster,
 * fixed 58dp info area at fontScale 1.0, year pinned to the bottom)
 * is unchanged, only the row cell is wider, so titles get more room
 * per line instead of clipping sooner.
 */
val PosterRowCardWidthPhone: Dp = 152.dp
val PosterRowCardWidthTv: Dp = 184.dp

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
    // Round 9, item 7 — filled heart on the poster, without the long-press
    // menu (Favorites screen: drag reorder owns long-press there, and the
    // card's own ⋮ menu already covers the actions). Shown only when
    // [isFavorite] and [onFavoriteClick] are both set, so non-favourites
    // never show a heart.
    isFavorite: Boolean = false,
    onFavoriteClick: (() -> Unit)? = null,
    // Round 47, item 3 — one geometry for every poster card (Home
    // included; HomePosterCard below no longer passes larger values).
    // The card radius is the shared LargeCardCornerRadius (16dp, same as
    // the Home search field and the popup menu) and the poster radius is
    // DERIVED concentrically (card - inset = 10dp) instead of picked
    // separately: the old pairs were 16/12 on grids (frame thicker at
    // the corners than on the edges) and 20/14 on Home (bottom corners
    // far rounder than the poster above them — the corners Jason
    // arrowed). Radii/inset only — card widths and the fixed info area
    // below are unchanged.
    cardCornerRadius: Dp = LargeCardCornerRadius,
    innerPadding: Dp = 6.dp,
    titleStyle: TextStyle? = null,
    // Round 59, item 5 — staggered appearance in carousel rows: the
    // row passes the card's index and the card fades/rises in once
    // (Motion.kt staggeredAppear; saveable, so scrolling the row
    // does not replay it). Null (grids, search, favourites) = no
    // entrance animation, exactly as before.
    entranceIndex: Int? = null,
    // Round 69, item 3 — production country on the card, on the
    // existing year line (opposite end from the year), so the
    // uniform 58dp info area and the year pin are unchanged.
    // Empty (default) renders exactly the pre-round-69 line.
    countries: List<Country> = emptyList()
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    // Round 59, item 5: entrance (rows only, see entranceIndex) +
    // tactile press scale 0.98 on every card, transform/alpha only.
    val motionModifier = Modifier
        .staggeredAppear(entranceIndex ?: 0, enabled = entranceIndex != null)
        .pressScale(interaction, pressedScale = 0.98f)
    // Round 11 — uniform info area (screenshots 54792/54794: ragged rows).
    // Round 10 removed the fixed 2-line title height (32dp) and the
    // always-present year slot to kill the dead gap under one-line titles,
    // and its own log warned cards would then differ by up to one title
    // line — which is exactly the ragged look Jason reported. The uniform
    // height is restored, but with the reserve computed from the real
    // typography line heights (bodyMedium 20sp × 2 + 2dp + labelSmall 16sp
    // = 58dp at fontScale 1.0), not a loose guess: the title takes a
    // 2-line-high box (top-aligned, so a one-line title sits at the top)
    // and the year is pinned to the bottom edge of the info area, with
    // an empty year-height spacer when the year is unknown. One-line
    // titles therefore have no floating gap in the middle — the only gap
    // is the unused second title line, directly under the title, and the
    // year always sits on the same baseline. Total card height is
    // constant per column width (fixed 2:3 poster + fixed info area).
    val typography = MaterialTheme.typography
    // Round 27: the default title steps up to bodyMedium (was bodySmall),
    // so a grid card reads at a glance like the Home rows do — Home
    // already used bodyMedium since round 25, and now both variants share
    // the same 58dp info area. The reserve is still derived from the real
    // line heights, so the uniform-height guarantee of round 11 holds for
    // either style (a caller-passed titleStyle still drives the reserve).
    val resolvedTitleStyle = titleStyle ?: typography.bodyMedium
    val titleLineHeight = with(LocalDensity.current) { resolvedTitleStyle.lineHeight.toDp() }
    val yearLineHeight = with(LocalDensity.current) { typography.labelSmall.lineHeight.toDp() }
    val infoHeight = titleLineHeight * 2 + 2.dp + yearLineHeight
    // Title language (Settings): Persian title when the provider supplies one.
    val displayTitle = TitleLanguage.displayTitle(TitleLanguage.usePersianTitles(), title, faTitle)
    val shape = RoundedCornerShape(cardCornerRadius)
    val posterCornerRadius = concentricInnerRadius(cardCornerRadius, innerPadding)
    // The heart is the menu's remove action when a menu is present,
    // otherwise the caller's own tap handler (Favorites screen dialog).
    val heartFavorite = favoriteMenu?.isFavorite ?: isFavorite
    val onHeartClick = favoriteMenu?.onRemove ?: onFavoriteClick
    val showHeart = heartFavorite && onHeartClick != null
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

    // The poster body, shared by both gesture paths below so the two never drift.
    val cardContent: @Composable ColumnScope.() -> Unit = {
        Column(modifier = Modifier.fillMaxWidth().padding(innerPadding),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            color = Color.White, fontSize = 10.sp, maxLines = 1)
                    }
                }
                if (showCardType) {
                    Text(typeLabel, modifier = Modifier.align(Alignment.BottomStart).padding(4.dp)
                        .clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.76f))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                        color = Color.White, fontSize = 10.sp, maxLines = 1)
                }
                // Filled heart, top-start (rating is top-end, type is
                // bottom-start, the Favorites ⋮ menu is bottom-end). A
                // small dark disc behind it so it reads on any poster.
                // It is a nested clickable covering only this corner: a
                // tap on it removes (via the confirm dialog) and never
                // opens details; presses elsewhere still reach the card's
                // own tap / long-press detector.
                // Round 42, item 4 — hidden on TV, same rule as
                // ContinueWatchingCard: the heart would be a spurious
                // focus stop inside every card, and the menu (MENU key /
                // held OK) already offers Remove from Favorites there.
                // Round 66, item 3 — the disc really is 32dp now.
                // IconButton applies minimumInteractiveComponentSize()
                // (48dp) between the caller's modifier and its content,
                // so the black disc rendered 48dp centred in the 32dp
                // slot: clipped flat at the poster's top/start corner
                // and reaching 8dp past the slot's bottom edge, into
                // the pin badge below it (Jason's screenshot: pin
                // touching the heart disc). Same root cause as the
                // round-63 playlist chips. Enforcement off here, so
                // bounds, disc and touch target are one exact 32dp
                // circle at 4dp padding (occupies 4–36dp); the pin
                // badge below it (FavoritesScreen) is placed against
                // these exact numbers.
                if (showHeart && !isTv) {
                    CompositionLocalProvider(
                        LocalMinimumInteractiveComponentSize provides Dp.Unspecified
                    ) {
                        IconButton(
                            onClick = { onHeartClick?.invoke() },
                            modifier = Modifier.align(Alignment.TopStart).padding(4.dp)
                                .size(32.dp)
                                .background(Color.Black.copy(alpha = 0.72f), CircleShape)
                        ) {
                            Icon(Icons.Default.Bookmark,
                                contentDescription = stringResource(R.string.content_favorite),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp))
                        }
                    }
                }
                overlay()
            }
            // Plain text: tapping the title behaves exactly like tapping
            // the card (opens details). It never copies (round 5).
            // Uniform info area (round 11): fixed height (see the
            // computation above the card body), title top-aligned in its
            // two-line box, year pinned to the bottom edge — an empty
            // year-height spacer when the year is unknown, so the height
            // still matches. The info area is the same single glass
            // surface as the rest of the card: there is no inner panel
            // here, just text on the card fill (the poster Box above is
            // Transparent in glass styles).
            Column(Modifier.fillMaxWidth().height(infoHeight),
                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // Round 73, item 4 — explicit primary text colour. The
                // title used to inherit the Card's default content
                // colour (onSurfaceVariant, the SECONDARY role): with
                // no font-colour pick that is near-white in dark mode
                // and masked the mistake, but a white font-colour pick
                // softens the variant role toward the background
                // (FontManager.fontColorVariant), so titles rendered
                // grey (#B8B8B8 on dark DEFAULT) instead of the picked
                // white. A card title is primary text, like the
                // history/followed rows that already pass onSurface:
                // onSurface is the pick's readable shade (exact white
                // on dark surfaces; darkened only where white would
                // be illegible, e.g. light DEFAULT). The year/country
                // line below stays onSurfaceVariant (secondary).
                // Round 78, items 2 + 6: the title lays out in its
                // own script's direction (a Persian title in English
                // UI no longer loses its first letters to the card's
                // right edge) and wraps to the reserved second line
                // before ellipsising — the reserve box keeps the
                // uniform two-line height (year pinned below) while
                // the text measures unbounded inside it. See
                // CardTitleText.kt.
                CardTitleReserve(lineHeight = titleLineHeight) { titleModifier ->
                    CardTitleText(displayTitle, style = resolvedTitleStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        modifier = (if (focusKey != null)
                            Modifier.tvFocusItem("$focusKey-title") else Modifier)
                            .then(titleModifier))
                }
                // Year pinned at the start of the bottom line (round
                // 11), country at the far end of the SAME line
                // (round 69, item 3) — the empty half Jason arrowed.
                // Round 70, item 1: long country names stuck to the
                // year (fa + en). The old SpaceBetween row had no
                // weights, so year and country were each measured
                // against the FULL row width — a long name fit on
                // its own, never ellipsised, and the two together
                // closed up with no gap. Now the year keeps its
                // intrinsic width, a guaranteed
                // YEAR_COUNTRY_GAP_DP spacer is reserved beside it,
                // and the country group takes only the remaining
                // width (weight) pinned to the far end, ellipsising
                // its name inside it: truncation priority is country
                // name first, then nothing — year and gap never
                // shrink, the flag keeps its size at the group's
                // start side, and the 58dp info area / year pin are
                // unchanged. With the year hidden (round 70,
                // item 2) or unknown, no gap is reserved and the
                // country still sits at the same far end; with the
                // country hidden the year stays pinned at the start.
                Row(
                    modifier = Modifier.fillMaxWidth().height(yearLineHeight),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val yearVisible = year > 0 && showCardYear
                    val countryVisible = countries.isNotEmpty() &&
                        countryDisplay != CardCountryDisplay.NONE
                    if (yearVisible) {
                        Text(formatYear(year, LanguageUtils.getSavedLanguage(LocalContext.current)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    } else if (!countryVisible) {
                        Spacer(Modifier.width(1.dp))
                    }
                    if (countryVisible) {
                        if (yearVisible) {
                            Spacer(Modifier.width(
                                CardDisplayLogic.YEAR_COUNTRY_GAP_DP.dp))
                        }
                        CardCountryLabel(
                            countries = countries,
                            language = LanguageUtils.getSavedLanguage(LocalContext.current),
                            display = countryDisplay,
                            alignEnd = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (favoriteMenu != null) {
        // Single-gesture path (same structural fix as ContinueWatchingCard,
        // round 3): exactly ONE gesture detector — a combinedClickable on
        // the card itself (tap = details, long-press = favourite menu).
        // Wrapping a clickable GlassCard in an outer combinedClickable
        // would silently break the long-press again: the inner card
        // consumes the down first and detectTapGestures never sees it.
        // So the GlassCard itself is not clickable here; the
        // combinedClickable carries the tap, the long-press, the focus
        // interaction source and the ripple indication.
        // Round 42, item 4 — TV: the key handler opens the same menu
        // (MENU key or held OK, mirroring ContinueWatchingCard); the
        // combinedClickable alone cannot see a held OK on TV.
        Box(modifier = modifier.then(motionModifier)) {
            GlassCard(
                onClick = null, interactionSource = interaction,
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
                    ),
                shape = shape,
                colors = CardDefaults.cardColors(containerColor = glassFill(MaterialTheme.colorScheme.surfaceVariant)),
                content = cardContent
            )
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
        // Original path, unchanged: the clickable GlassCard handles the tap.
        GlassCard(
            onClick = onClick, interactionSource = interaction,
            modifier = (if (focusKey != null) modifier.tvFocusItem(focusKey) else modifier)
                .then(motionModifier)
                .fillMaxWidth().tvBringIntoViewOnFocus(margin = 4.dp, horizontalMargin = 0.dp)
                .goldFocus(focused, shape, scaleOnFocus = true,
                    thin = thinTvFocus && DeviceUtils.isTv(LocalContext.current)),
            shape = shape, colors = CardDefaults.cardColors(containerColor = glassFill(MaterialTheme.colorScheme.surfaceVariant)),
            content = cardContent
        )
    }
}

/** Home carousel variant of [CompactPosterCard]. Round 47, item 3: the
 * Home card no longer has its own larger geometry (20dp card / 14dp
 * poster) — its bottom corners were visibly rounder than the poster and
 * than every grid card, which is what Jason arrowed. It now renders the
 * exact same card as the grids (16dp card, concentric 10dp poster, 6dp
 * inset, bodyMedium title, 58dp info area at fontScale 1.0); the wrapper
 * stays so Home call sites keep their name. */
@Composable
fun HomePosterCard(
    title: String, image: String, imdb: Double, year: Int, typeLabel: String,
    onClick: () -> Unit, modifier: Modifier = Modifier, focusKey: String? = null,
    faTitle: String? = null,
    favoriteMenu: PosterFavoriteMenu? = null,
    entranceIndex: Int? = null,
    countries: List<Country> = emptyList()
) {
    CompactPosterCard(
        title = title, image = image, imdb = imdb, year = year, typeLabel = typeLabel,
        onClick = onClick, modifier = modifier, focusKey = focusKey,
        faTitle = faTitle, favoriteMenu = favoriteMenu, countries = countries,
        titleStyle = MaterialTheme.typography.bodyMedium,
        entranceIndex = entranceIndex
    )
}

/** Placeholder shares the same poster ratio, padding and text dimensions as the real card. */
@Composable
fun CompactPosterPlaceholder(
    modifier: Modifier = Modifier,
    // Round 47, item 3: kept for source compatibility with the Home call
    // sites that still pass it, but no longer used — the placeholder now
    // derives the real card's exact geometry (16dp card, concentric 10dp
    // poster). Before, the card took GlassCard's 12dp default while the
    // poster block was 12/14dp, so a loading row's corners matched
    // neither the card that replaced it nor themselves.
    @Suppress("UNUSED_PARAMETER") posterCornerRadius: Dp = 10.dp,
    innerPadding: Dp = 6.dp
) {
    val transition = rememberInfiniteTransition(label = "posterShimmer")
    val offset by transition.animateFloat(-280f, 280f,
        infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "posterGradient")
    val colors = MaterialTheme.colorScheme
    val brush = Brush.linearGradient(listOf(colors.surfaceVariant,
        colors.onSurface.copy(alpha = 0.16f), colors.surfaceVariant),
        start = Offset(offset, 0f), end = Offset(offset + 220f, 240f))
    // Round 11: the placeholder mirrors the real card's info area
    // exactly (same typography-derived heights: two title lines + 2dp +
    // year line, 58dp at fontScale 1.0 with the round-27 bodyMedium
    // title), so the grid does not jump when a card loads — for
    // one-line and two-line titles alike.
    val typography = MaterialTheme.typography
    val titleLineHeight = with(LocalDensity.current) { typography.bodyMedium.lineHeight.toDp() }
    val yearLineHeight = with(LocalDensity.current) { typography.labelSmall.lineHeight.toDp() }
    val infoHeight = titleLineHeight * 2 + 2.dp + yearLineHeight
    val cardShape = RoundedCornerShape(LargeCardCornerRadius)
    val posterShape = RoundedCornerShape(
        concentricInnerRadius(LargeCardCornerRadius, innerPadding))
    GlassCard(modifier = modifier.fillMaxWidth(), shape = cardShape) {
        Column(Modifier.fillMaxWidth().padding(innerPadding), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f)
                .clip(posterShape).background(brush))
            Column(Modifier.fillMaxWidth().height(infoHeight),
                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // Shimmer bars take a small radius too — square bars inside
                // a rounded card were the placeholder's own corner step.
                Spacer(Modifier.fillMaxWidth(0.85f).height(titleLineHeight * 2)
                    .clip(RoundedCornerShape(6.dp)).background(brush))
                Spacer(Modifier.fillMaxWidth(0.45f).height(yearLineHeight)
                    .clip(RoundedCornerShape(6.dp)).background(brush))
            }
        }
    }
}
