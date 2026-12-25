package com.namaplay.app.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.namaplay.app.R
import com.namaplay.app.data.model.Country
import com.namaplay.app.navigation.tvDialogInitialFocus
import com.namaplay.app.notifications.FollowSeriesMenuItem
import com.namaplay.app.notifications.rememberSeriesFollowToggle
import com.namaplay.app.ui.theme.GlassCard
import com.namaplay.app.ui.theme.glassFill
import com.namaplay.app.ui.theme.GlassDropdownMenu
import com.namaplay.app.ui.theme.LargeCardShape
import com.namaplay.app.ui.theme.PillShape
import com.namaplay.app.utils.formatRating
import com.namaplay.app.utils.CardCountryDisplay
import com.namaplay.app.utils.CardDisplaySettings
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.utils.TitleLanguage
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.GRID_COLUMN_CHOICES
import com.namaplay.app.utils.GridColumnsStore
import com.namaplay.app.utils.GridSection
import com.namaplay.app.utils.ViewMode
import com.namaplay.app.utils.gridColumnsControlVisible
import com.namaplay.app.utils.resolveGridColumns
import com.namaplay.app.utils.toggledGridColumns
import com.namaplay.app.utils.formatDurationText
import com.namaplay.app.utils.toggled
import com.namaplay.app.utils.formatYear
import com.namaplay.app.utils.localizeDigits
import java.util.Locale
import androidx.compose.material.icons.filled.Delete

/**
 * Grid/list presentation state for a poster screen, backed by the
 * persisted view mode of its [GridSection] (round 59, item 1:
 * Favourites and Explore each remember their own; Movies, Series,
 * Search, Country and Genre results share the Explore choice, which
 * is why [GridSection.EXPLORE] is the default). Reads the saved mode
 * on composition and re-reads it on resume, so a choice made on
 * another screen of the same section is picked up when coming back
 * here. Changing the mode persists it immediately for this section
 * only.
 */
@Composable
fun rememberViewMode(
    section: GridSection = GridSection.EXPLORE
): Pair<ViewMode, (ViewMode) -> Unit> {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var mode by remember(section) {
        mutableStateOf(StorageUtils.getViewMode(context, section))
    }

    DisposableEffect(owner, context, section) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME)
                mode = StorageUtils.getViewMode(context, section)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    val onChange: (ViewMode) -> Unit = { newMode ->
        StorageUtils.setViewMode(context, section, newMode)
        mode = newMode
    }
    return mode to onChange
}

/**
 * One poster as a horizontal row: small poster on the start side, title and
 * metadata next to it. Same data as [CompactPosterCard] (title, rating,
 * year, duration when present, type label) and the same onClick navigation.
 *
 * [duration] is a runtime string (e.g. "2h 5m"); pass null for series, whose
 * duration field is a season count, not a runtime.
 *
 * [favoriteMenu] is the round-9 long-press favourite menu (Explore / Home /
 * Search, phone only): when non-null the row takes the single-gesture path
 * (tap = details, long-press = menu) and shows the filled heart when the
 * item is favourited. [isFavorite]/[onFavoriteClick] show the heart without
 * the menu (Favorites screen, where drag reorder owns long-press).
 *
 * Round 65 (item 5): [pinned] shows the matte pin badge on the poster
 * thumb (top-end corner, opposite the heart) and [trailingMenu] renders
 * the Favourites ⋮ button at the row's end — the list view gets the same
 * card menu the grid has (pin/unpin, move to playlist, delete). Both
 * default off, so Explore/Search rows are unchanged.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PosterListRow(
    title: String, image: String, imdb: Double, year: Int,
    duration: String? = null, typeLabel: String,
    onClick: () -> Unit, modifier: Modifier = Modifier,
    faTitle: String? = null,
    favoriteMenu: PosterFavoriteMenu? = null,
    isFavorite: Boolean = false,
    onFavoriteClick: (() -> Unit)? = null,
    pinned: Boolean = false,
    trailingMenu: (@Composable () -> Unit)? = null,
    // Round 69, item 3 — production country beside the type label
    // on the same line (flag + name + «+N»); empty renders the
    // pre-round-69 row exactly.
    countries: List<Country> = emptyList()
) {
    val language = LanguageUtils.getSavedLanguage(LocalContext.current)
    // Round 70, item 2 — card display settings (Advanced), same
    // live state as the grid card: country mode and year / rating /
    // type visibility apply to list rows too. Duration is not a
    // card-display toggle and always stays.
    val cardContext = LocalContext.current
    remember(cardContext) { CardDisplaySettings.ensureLoaded(cardContext) }
    val countryDisplay = CardDisplaySettings.countryDisplay.value
    val showCardYear = CardDisplaySettings.showYear.value
    val showCardRating = CardDisplaySettings.showRating.value
    val showCardType = CardDisplaySettings.showType.value
    val displayTitle = TitleLanguage.displayTitle(TitleLanguage.usePersianTitles(), title, faTitle)
    val metaParts = buildList {
        if (imdb > 0.0 && showCardRating) add("★ " + formatRating(imdb, language))
        if (year > 0 && showCardYear) add(formatYear(year, language))
        if (!duration.isNullOrBlank()) add(formatDurationText(duration, language))
    }
    val heartFavorite = favoriteMenu?.isFavorite ?: isFavorite
    val onHeartClick = favoriteMenu?.onRemove ?: onFavoriteClick
    val showHeart = heartFavorite && onHeartClick != null
    var menuOpen by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    // Round 49 (item 4): follow toggle for the menu item below, hoisted
    // to row level so its permission launcher outlives the menu.
    val followToggle = rememberSeriesFollowToggle()

    val rowContent: @Composable ColumnScope.() -> Unit = {
        Row(Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(76.dp).aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp))) {
                AsyncImage(model = image, contentDescription = displayTitle,
                    contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                // Filled heart on the poster thumb (same corner and disc
                // as the grid card). A nested clickable covering only
                // this corner: tapping it removes via the confirm dialog
                // and never opens details.
                // Round 66, item 3: minimumInteractiveComponentSize
                // off, exactly as on the grid card — the 48dp minimum
                // inflated this 28dp disc to 48dp centred in its slot,
                // so on the 76dp thumb it reached across and touched
                // the pin badge in the opposite corner (Jason's list
                // screenshot). The disc is now exactly 28dp at 3dp
                // padding; the 21dp pin badge opposite it keeps a
                // clear ~21dp gap on the thumb.
                if (showHeart) {
                    CompositionLocalProvider(
                        LocalMinimumInteractiveComponentSize provides Dp.Unspecified
                    ) {
                        IconButton(
                            onClick = { onHeartClick?.invoke() },
                            modifier = Modifier.align(Alignment.TopStart).padding(3.dp)
                                .size(28.dp)
                                .background(Color.Black.copy(alpha = 0.72f), CircleShape)
                        ) {
                            Icon(Icons.Default.Bookmark,
                                contentDescription = stringResource(R.string.content_favorite),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp))
                        }
                    }
                }
                // Pin badge (round 65, item 5): same matte dark disc
                // as the heart, top-end of the thumb. Not clickable —
                // pin/unpin lives in the row's ⋮ menu.
                if (pinned) {
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(3.dp)
                            .background(Color.Black.copy(alpha = 0.72f), CircleShape)
                            .padding(4.dp)
                    ) {
                        Icon(Icons.Default.PushPin,
                            contentDescription = stringResource(R.string.favorite_pinned),
                            tint = Color.White,
                            modifier = Modifier.size(13.dp))
                    }
                }
            }
            Column(Modifier.weight(1f).padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // Round 73, item 4 — explicit primary text colour,
                // same fix as CompactPosterCard: inheriting the
                // Card's default content colour put the title in the
                // secondary onSurfaceVariant role, which a white
                // font-colour pick softens to grey. onSurface is the
                // pick's readable shade (exact white on dark
                // DEFAULT/glass); meta/type lines stay secondary.
                // Round 78, items 2 + 6: script-direction title
                // (Persian title in English UI keeps its start and
                // wraps) in a uniform two-line reserve, so the
                // meta/type lines sit on the same baseline in every
                // row whether the title takes one line or two. The
                // 76dp poster's 114dp height still drives the row:
                // compact reserve (42.7dp) + meta + type + gaps
                // stays under it at fontScale 1.0; at large font
                // sizes the column grows only by the real text
                // height, with no glyph overlap. See
                // CardTitleText.kt.
                val titleReserveHeight = cardTitleReserveHeight(MaterialTheme.typography.titleSmall)
                CardTitleReserve(reserveHeight = titleReserveHeight) { titleModifier ->
                    CardTitleText(displayTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold, maxLines = 2,
                        modifier = titleModifier)
                }
                if (metaParts.isNotEmpty()) {
                    Text(metaParts.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                // Type label + country (round 70, item 2: either
                // can be hidden from Advanced; the separator only
                // shows between two visible parts). The country
                // group is weighted to the width the type label
                // leaves and ellipsises its name inside it, so a
                // long country name never pushes into the type
                // label or the trailing menu (round 70, item 1).
                val countryVisible = countries.isNotEmpty() &&
                    countryDisplay != CardCountryDisplay.NONE
                if (showCardType || countryVisible) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (showCardType) {
                            Text(typeLabel, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary, maxLines = 1)
                        }
                        if (countryVisible) {
                            if (showCardType) {
                                Text("  ·  ", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1)
                            }
                            CardCountryLabel(
                                countries = countries,
                                language = language,
                                display = countryDisplay,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                    }
                }
            }
            // Favourites ⋮ menu button (round 65, item 5); null on
            // every other screen, so their rows keep the exact
            // pre-round-65 layout.
            trailingMenu?.invoke()
        }
    }

    if (favoriteMenu != null) {
        // Single-gesture path (same structural fix as CompactPosterCard /
        // ContinueWatchingCard): one combinedClickable on the card itself,
        // never an outer detector around a clickable card.
        Box(modifier = modifier) {
            GlassCard(
                onClick = null,
                modifier = Modifier.fillMaxWidth().clip(LargeCardShape)
                    .combinedClickable(
                        interactionSource = interaction,
                        indication = LocalIndication.current,
                        onClick = onClick,
                        onLongClick = { menuOpen = true }
                    ),
                shape = LargeCardShape,
                colors = CardDefaults.cardColors(
                    containerColor = glassFill(MaterialTheme.colorScheme.surfaceVariant)),
                content = rowContent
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
        GlassCard(
            onClick = onClick, modifier = modifier.fillMaxWidth(),
            shape = LargeCardShape,
            colors = CardDefaults.cardColors(
                containerColor = glassFill(MaterialTheme.colorScheme.surfaceVariant)),
            content = rowContent
        )
    }
}

/**
 * Grid/list switch (round 46): ONE icon button instead of the old
 * side-by-side grid + list pair, so the toolbars are less crowded. The
 * button keeps the 40dp footprint of one old button and shows the
 * CURRENT mode's icon in the theme primary (grid icon in GRID, list
 * icon in LIST), so the active presentation is unambiguous; tapping
 * switches to the other mode. For screen readers the content
 * description names the mode a tap switches to and the state
 * description names the current mode.
 */
@Composable
fun ViewModeToggle(
    current: ViewMode, onChange: (ViewMode) -> Unit, modifier: Modifier = Modifier
) {
    val target = current.toggled()
    val currentLabel = stringResource(
        if (current == ViewMode.GRID) R.string.view_grid else R.string.view_list)
    val targetLabel = stringResource(
        if (target == ViewMode.GRID) R.string.view_grid else R.string.view_list)
    IconButton(
        onClick = { onChange(target) },
        modifier = modifier.size(40.dp)
            .semantics { stateDescription = currentLabel }
    ) {
        Icon(
            if (current == ViewMode.GRID) Icons.Default.GridView else Icons.Default.List,
            contentDescription = targetLabel,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )
    }
}

/**
 * Grid column-count state for a poster screen (round 58, item 9;
 * per-section since round 59, item 1), backed by this section's
 * persisted choice ([GridColumnsStore]) exactly like
 * [rememberViewMode]: read on composition, re-read on resume so a
 * pick made on another screen of the same section applies here,
 * persisted immediately on change. A pick here never changes the
 * other section.
 *
 * Returns the EFFECTIVE column count for this section: the section's
 * pick when one exists, otherwise [sectionDefault] (Favourites 2,
 * Explore 3 — each section's pre-round-58 phone look); TV/tablet
 * keep their existing counts ([wideColumns] on wide screens, 6 on
 * TV).
 *
 * Tapping the count already in effect is a no-op and stores nothing:
 * while no pick exists, "confirming" this section's default must not
 * turn the never-picked state into a stored pick (it would still
 * show the same count, but a later backup/restore would carry a
 * choice the user never made).
 */
@Composable
fun rememberGridColumns(
    section: GridSection,
    sectionDefault: Int,
    wideColumns: Int
): Pair<Int, (Int) -> Unit> {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val widthDp = LocalConfiguration.current.screenWidthDp
    val isTv = DeviceUtils.isTv(context)
    var chosen by remember(section) {
        mutableStateOf(GridColumnsStore.load(context, section))
    }

    DisposableEffect(owner, context, section) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME)
                chosen = GridColumnsStore.load(context, section)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    val effective = resolveGridColumns(chosen, sectionDefault, widthDp, isTv, wideColumns)
    val onChange: (Int) -> Unit = { columns ->
        if (columns in GRID_COLUMN_CHOICES && columns != effective) {
            GridColumnsStore.save(context, section, columns)
            chosen = columns
        }
    }
    return effective to onChange
}

/**
 * Grid column-count switch (round 58, item 9; ONE button since
 * round 76, item 10, like [ViewModeToggle] instead of the old 2|3
 * segmented pair, so the toolbars are less crowded). Placed next
 * to [ViewModeToggle] and shown only in grid view on phones — on
 * TV/tablet the existing column counts stay, so the control
 * renders nothing there instead of being decorative.
 *
 * The button shows the CURRENT count unambiguously — grid icon +
 * the current digit (۲/۳ in fa, digits follow the app language)
 * in the theme primary on the same matte pill surface as the
 * neighbouring toolbar discs (glassFill keeps DEFAULT opaque) —
 * and each tap flips 2 ↔ 3 through the same persisted per-section
 * pick as before ([rememberGridColumns] / [GridColumnsStore]), so
 * existing choices carry over untouched. Same 40dp height as the
 * grid/list toggle. For screen readers the content description
 * names the count a tap switches to and the state description
 * names the current count (the [ViewModeToggle] pattern).
 */
@Composable
fun GridColumnsToggle(
    current: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    if (!gridColumnsControlVisible(
            LocalConfiguration.current.screenWidthDp, DeviceUtils.isTv(context))) return
    val language = LanguageUtils.getSavedLanguage(context)
    val target = toggledGridColumns(current)
    val currentLabel = stringResource(
        R.string.grid_columns_count, current.toString().localizeDigits(language))
    val targetLabel = stringResource(
        R.string.grid_columns_count, target.toString().localizeDigits(language))
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier.size(width = 48.dp, height = 40.dp)
            .clip(PillShape)
            .background(glassFill(MaterialTheme.colorScheme.surfaceVariant))
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button
            ) { onChange(target) }
            .semantics {
                contentDescription = targetLabel
                stateDescription = currentLabel
            },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.GridView,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            current.toString().localizeDigits(language),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
