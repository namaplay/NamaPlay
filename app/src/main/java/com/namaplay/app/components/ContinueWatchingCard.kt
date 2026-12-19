package com.namaplay.app.components

import android.view.KeyEvent
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.namaplay.app.R
import com.namaplay.app.data.model.PlaybackDeleteOrigin
import com.namaplay.app.data.model.PlaybackRecord
import com.namaplay.app.navigation.tvDialogInitialFocus
import com.namaplay.app.notifications.FollowSeriesMenuItem
import com.namaplay.app.notifications.SeriesFollowTarget
import com.namaplay.app.notifications.rememberSeriesFollowToggle
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.ui.theme.GlassAlertDialog as AlertDialog
import com.namaplay.app.ui.theme.GlassCard
import com.namaplay.app.ui.theme.LargeCardCornerRadius
import com.namaplay.app.ui.theme.LargeCardShape
import com.namaplay.app.ui.theme.concentricInnerRadius
import com.namaplay.app.ui.theme.LocalVisualStyle
import com.namaplay.app.ui.theme.VisualStyle
import com.namaplay.app.ui.theme.glassFill
import com.namaplay.app.ui.theme.GlassDropdownMenu
import com.namaplay.app.utils.CardCountryDisplay
import com.namaplay.app.utils.CardDisplaySettings
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.utils.TitleLanguage
import com.namaplay.app.utils.localizeDigits
import androidx.compose.material.icons.filled.PlaylistRemove
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info

/**
 * The one Continue Watching card, shared by Movies, Series and Home.
 *
 * ROOT CAUSE of the round-2 long-press bug (MoviesScreen.kt ~617): the
 * `combinedClickable` sat on an outer Box WRAPPING [CompactPosterCard],
 * whose inner [GlassCard] (a clickable Material Card) and title (then a
 * copy-on-tap title, another clickable) consume the down event first.
 * `detectTapGestures` requires an *unconsumed* down (`awaitFirstDown`),
 * so the outer `combinedClickable` never saw the press at all and
 * `onLongClick` could never fire — while taps still worked, because the
 * inner card handled them. The fix is structural, not a timing tweak:
 * this card has exactly ONE gesture detector — a `combinedClickable` on
 * the card itself (tap = resume, long-press = menu) — and no nested
 * clickables inside it. The title is plain text here on purpose: the
 * copy-on-tap title was a second nested clickable that would break the
 * long-press again.
 *
 * TV: MENU or a held OK opens the same menu; the key-up after a held OK
 * is swallowed so it never resumes playback. The key handler lives on
 * the focused card itself (per-card `isFocused` state), not on a shared
 * wrapper with a section-wide `focusedEntry`.
 *
 * The menu and its remove confirmation are owned by the card, so any
 * screen can drop it in with just the three callbacks.
 *
 * Round 80, items 1/3/4/5 — the standard tap targets, same as
 * آخرین تماشاها: poster tap opens details, the ادامهٔ پخش pill
 * plays directly (resume episode + position), card body/title tap
 * does nothing on phone, long-press opens the menu. On TV the
 * focused card's OK still plays (the pill is not a second focus
 * stop there) and MENU / held OK opens the menu. Delete offers a
 * per-episode checkbox choice when the series has several
 * episodes in the history.
 *
 * Round 81, item 1: long-press ON THE ادامهٔ پخش PILL is a
 * deliberate no-op (see ContinueWatchingCardDesign.kt) — it no
 * longer opens the details/delete menu and does not fall through
 * to the card's long-press either. Card/poster long-press, TV
 * MENU / held OK on the focused card, poster tap, pill tap and
 * the heart are all unchanged.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContinueWatchingCard(
    entry: PlaybackRecord,
    // Round 79, item 7: every episode behind this consolidated
    // card. Round 80, item 1: the delete dialog lets the user
    // tick which of them go; the rest stay.
    groupEpisodes: List<PlaybackRecord> = listOf(entry),
    onResume: () -> Unit,
    onOpenDetails: () -> Unit,
    onRemoved: (PlaybackRecord) -> Unit,
    modifier: Modifier = Modifier,
    focusKey: String? = null
) {
    val context = LocalContext.current
    val isTv = DeviceUtils.isTv(context)
    // Round 70, item 2 — card display settings (Advanced): this
    // card carries the type badge and the country chip (no year /
    // rating row), and both follow the same live choice as the
    // poster cards.
    remember(context) { CardDisplaySettings.ensureLoaded(context) }
    val countryDisplay = CardDisplaySettings.countryDisplay.value
    val showCardType = CardDisplaySettings.showType.value
    val displayTitle = TitleLanguage.displayTitle(
        TitleLanguage.usePersianTitles(), entry.title, entry.faTitle
    )
    // Round 11 — uniform title area, same rule as CompactPosterCard: the
    // title reserves exactly two bodySmall lines (16sp line height × 2 =
    // 32dp at fontScale 1.0, via the typography line height so it scales
    // with the font scale), so one-line and two-line Continue Watching
    // cards have identical height. There is no year row on this card, so
    // no year spacer is added — the reserve is the title only.
    val titleLineHeight = with(LocalDensity.current) {
        MaterialTheme.typography.bodySmall.lineHeight.toDp()
    }
    val favoriteScope = rememberCoroutineScope()
    var menuOpen by remember(entry.key) { mutableStateOf(false) }
    var confirmRemove by remember(entry.key) { mutableStateOf(false) }
    // Round 9, items 5 + 7: "Remove from Favorites" in this menu and the
    // filled heart on the poster. Re-read when the menu opens (below) so
    // the entry is never stale.
    var confirmRemoveFavorite by remember(entry.key) { mutableStateOf(false) }
    var isFavoriteEntry by remember(entry.key) {
        mutableStateOf(StorageUtils.isFavorite(context, entry.contentId, entry.type))
    }
    // TV: a held OK already opened the menu, so its key-up must not resume.
    var consumedLongPress by remember(entry.key) { mutableStateOf(false) }
    var isFocused by remember { mutableStateOf(false) }
    // Round 49 (item 4): follow toggle for the menu item below, hoisted
    // to card level so its permission launcher outlives the menu.
    val followToggle = rememberSeriesFollowToggle()
    val interaction = remember { MutableInteractionSource() }
    val pillInteraction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    // Round 47 cleanup: same poster-card geometry as CompactPosterCard
    // (16dp card, 6dp inset, concentric 10dp poster) instead of the old
    // non-concentric 12/5/8. Title reserve/info area unchanged.
    val shape = LargeCardShape

    if (confirmRemove) {
        PlaybackDeleteDialog(
            title = stringResource(R.string.continue_watching_remove),
            icon = Icons.Default.PlaylistRemove,
            displayTitle = displayTitle,
            // ادامه تماشا: unfinished records preselected (item 8).
            origin = PlaybackDeleteOrigin.UNFINISHED,
            episodes = groupEpisodes.sortedWith(
                compareBy<PlaybackRecord> { it.seasonId ?: 0 }
                    .thenBy { it.episodeId ?: 0 }
                    .thenBy { it.updatedAt }
            ),
            simpleConfirmText = stringResource(
                R.string.continue_watching_remove_confirm, displayTitle
            ),
            onDismiss = { confirmRemove = false },
            onConfirm = { keys ->
                // Persisted removal of exactly the ticked episodes,
                // so they cannot come back on resume/reopen; any
                // unticked episode keeps its progress.
                StorageUtils.removePlaybackGroup(context, keys)
                confirmRemove = false
                onRemoved(entry)
            }
        )
    }

    if (confirmRemoveFavorite) {
        AlertDialog(
            onDismissRequest = { confirmRemoveFavorite = false },
            title = { DialogTitle(stringResource(R.string.favorite_delete), Icons.Default.Delete, destructive = true) },
            text = {
                Text(stringResource(R.string.remove_favorite_confirm, displayTitle))
            },
            confirmButton = {
                TextButton(onClick = {
                    // Same removal as the detail-screen heart: favourites
                    // file + every playlist the item is in. Round 65
                    // (item 4): UI first, one batched write on IO.
                    isFavoriteEntry = false
                    confirmRemoveFavorite = false
                    Toast.makeText(
                        context, context.getString(R.string.removed_from_favorites),
                        Toast.LENGTH_SHORT
                    ).show()
                    favoriteScope.launch(Dispatchers.IO) {
                        StorageUtils.removeFavorite(context, entry.contentId, entry.type)
                        StorageUtils.removeFavoriteFromAllGroups(
                            context, entry.contentId, entry.type
                        )
                    }
                }) { Text(stringResource(R.string.remove)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemoveFavorite = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    Box(modifier = modifier) {
        GlassCard(
            modifier = (if (focusKey != null) Modifier.tvFocusItem(focusKey) else Modifier)
                .fillMaxWidth()
                .tvBringIntoViewOnFocus(margin = 4.dp, horizontalMargin = 0.dp)
                .goldFocus(focused, shape, scaleOnFocus = true, thin = isTv)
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
                                return@onPreviewKeyEvent true // Never resume after opening the menu with long OK.
                            }
                            when {
                                code == KeyEvent.KEYCODE_MENU -> {
                                    if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                                        isFavoriteEntry = StorageUtils.isFavorite(context, entry.contentId, entry.type)
                                        menuOpen = true
                                    }
                                    true
                                }
                                isOk -> {
                                    if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                                        event.nativeKeyEvent.repeatCount > 0
                                    ) {
                                        consumedLongPress = true
                                        isFavoriteEntry = StorageUtils.isFavorite(context, entry.contentId, entry.type)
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
                    // Round 80, item 4: phone body/title tap is a
                    // no-op (poster = details, pill = play), so no
                    // ripple either; TV OK on the focused card plays.
                    indication = if (isTv) LocalIndication.current else null,
                    onClick = { if (isTv) onResume() },
                    onLongClick = {
                        isFavoriteEntry = StorageUtils.isFavorite(context, entry.contentId, entry.type)
                        menuOpen = true
                    }
                ),
            shape = shape,
            colors = CardDefaults.cardColors(
                containerColor = glassFill(MaterialTheme.colorScheme.surfaceVariant)
            )
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(concentricInnerRadius(LargeCardCornerRadius, 6.dp)))
                        .background(if (LocalVisualStyle.current == VisualStyle.DEFAULT) MaterialTheme.colorScheme.surface else Color.Transparent)
                        // Round 80, item 4: poster tap opens details;
                        // long-press still opens the menu. The heart
                        // disc nested in the corner keeps its own tap.
                        // TV has no pointer; details stays in the menu.
                        .then(
                            if (!isTv) Modifier.pointerInput(entry.key) {
                                detectTapGestures(
                                    onTap = { onOpenDetails() },
                                    onLongPress = {
                                        isFavoriteEntry = StorageUtils.isFavorite(context, entry.contentId, entry.type)
                                        menuOpen = true
                                    }
                                )
                            } else Modifier
                        )
                ) {
                    AsyncImage(
                        model = entry.image,
                        contentDescription = displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    if (showCardType) {
                        Text(
                            stringResource(
                                // A trailer resume card says تیزر, not فیلم.
                                if (entry.isTrailer) R.string.playback_trailer_label
                                else if (entry.type == "movie") R.string.card_movie
                                else R.string.card_series
                            ),
                            // Lifted above the progress pill when one is shown.
                            modifier = Modifier.align(Alignment.BottomStart)
                                .padding(start = 4.dp, end = 4.dp, top = 4.dp,
                                    bottom = if (entry.durationMs > 0L) 15.dp else 4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = 0.76f))
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            color = Color.White, fontSize = 10.sp, maxLines = 1
                        )
                    }
                    // Round 9, item 7: filled heart on the poster for
                    // favourites (same 32dp disc as CompactPosterCard). A
                    // nested clickable covering only this corner: tapping it
                    // asks for removal confirmation, never resumes playback;
                    // presses elsewhere still reach tap / long-press. Hidden
                    // on TV so D-pad navigation gains no extra focus stop.
                    // Round 66, item 3 (same class as the poster card):
                    // minimumInteractiveComponentSize off, so the disc
                    // is exactly 32dp instead of a 48dp disc centred in
                    // the 32dp slot and clipped at the poster corner.
                    if (isFavoriteEntry && !isTv) {
                        CompositionLocalProvider(
                            LocalMinimumInteractiveComponentSize provides Dp.Unspecified
                        ) {
                            IconButton(
                                onClick = { confirmRemoveFavorite = true },
                                modifier = Modifier.align(Alignment.TopStart).padding(4.dp)
                                    .size(32.dp)
                                    .background(Color.Black.copy(alpha = 0.72f), CircleShape)
                            ) {
                                Icon(Icons.Default.Favorite,
                                    contentDescription = stringResource(R.string.content_favorite),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    // Round 69, item 3 — production country chip,
                    // top-end of the poster (the free corner: heart
                    // top-start, type bottom-start, progress bottom).
                    // This card has no year row and its title reserve
                    // is uniform, so the country rides on the poster
                    // like the grid card's rating chip instead of
                    // growing the card. Old records without country
                    // data show no chip (never a guess).
                    if (entry.countries.isNotEmpty() &&
                        countryDisplay != CardCountryDisplay.NONE
                    ) {
                        CardCountryLabel(
                            countries = entry.countries,
                            language = LanguageUtils.getSavedLanguage(context),
                            color = Color.White,
                            display = countryDisplay,
                            // Round 70, item 1: bound the chip so a
                            // long country name ellipsises inside it
                            // instead of growing across the poster
                            // into the heart disc opposite.
                            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)
                                .widthIn(max = 104.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = 0.76f))
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    if (entry.durationMs > 0L) {
                        // Round 47, item 5: modern inset pill (rounded
                        // caps, dark track) instead of the stock square
                        // Material bar flush with the poster edge.
                        ModernProgressBar(
                            progress = entry.progress,
                            onPoster = true,
                            modifier = Modifier.align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                        )
                    }
                }
                // Plain text on purpose: a copy-on-tap title would be a
                // nested clickable and would swallow the long-press again.
                // Uniform title area (round 11, same fix as
                // CompactPosterCard): the title reserves exactly two
                // bodySmall lines instead of taking only the lines it
                // needs, so a one-line title no longer makes its card
                // shorter than a two-line card. The progress bar (when
                // present) sits on the poster, and the title is the last
                // element — there is no year row here.
                // Round 73, item 4 — explicit primary text colour,
                // same fix as CompactPosterCard: inheriting the
                // Card's default content colour put the title in the
                // secondary onSurfaceVariant role, which a white
                // font-colour pick softens to grey. onSurface is the
                // pick's readable shade (exact white on dark
                // DEFAULT/glass).
                // Round 78, items 2 + 6: script-direction title in
                // the uniform two-line reserve, same as
                // CompactPosterCard (see CardTitleText.kt) — a
                // Persian title in English UI wraps to two lines
                // instead of ellipsising on one with its start
                // clipped.
                CardTitleReserve(lineHeight = titleLineHeight) { titleModifier ->
                    CardTitleText(
                        displayTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        modifier = titleModifier
                    )
                }
                // Round 80, item 3: ادامهٔ پخش plays directly —
                // resume episode + saved position, no details page
                // or dialog in between (same pill language as
                // آخرین تماشاها). Phone: the pill is the play tap
                // target. TV: rendered identically but not a focus
                // stop; OK on the focused card plays.
                // Round 81, items 1/7: long-press on the pill is a
                // no-op — consumed here so neither the menu nor
                // the card body's long-press fires (the menu stays
                // on card/poster long-press). The pill itself is
                // the modern matte treatment: soft primary wash
                // with a defined primary edge, one step tighter.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                            CircleShape
                        )
                        .then(
                            if (!isTv) Modifier.combinedClickable(
                                interactionSource = pillInteraction,
                                indication = LocalIndication.current,
                                onClick = onResume,
                                onLongClick = {
                                    onCwLongPress(CwPressTarget.PLAY_BUTTON) {
                                        menuOpen = true
                                    }
                                }
                            ) else Modifier
                        )
                        .padding(
                            horizontal = 10.dp,
                            vertical = CwCardMetrics.homePlayPillVerticalPadding
                        )
                ) {
                    Icon(
                        Icons.Default.PlayArrow, contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        stringResource(R.string.history_resume),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold, maxLines = 1
                    )
                }
            }
        }
        // Round 8: the long-press menu is glass too (translucent fill +
        // border + sheen via GlassDropdownMenu). DEFAULT keeps the Material
        // default container exactly.
        GlassDropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false }
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.continue_watching_remove)) },
                leadingIcon = {
                    MenuActionIcon(Icons.Default.PlaylistRemove, destructive = true)
                },
                modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(),
                onClick = {
                    menuOpen = false
                    confirmRemove = true
                }
            )
            if (isFavoriteEntry) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.favorite_delete)) },
                    leadingIcon = {
                        MenuActionIcon(Icons.Default.Delete, destructive = true)
                    },
                    modifier = Modifier.tvFocusBorder(),
                    onClick = {
                        menuOpen = false
                        confirmRemoveFavorite = true
                    }
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.continue_watching_open_details)) },
                leadingIcon = { MenuActionIcon(Icons.Default.Info) },
                modifier = Modifier.tvFocusBorder(),
                onClick = {
                    menuOpen = false
                    onOpenDetails()
                }
            )
            // Round 49 (item 4): follow/unfollow, series entries only
            // (null target for movies; renders nothing on TV). Existing
            // items keep their order; this one comes last.
            SeriesFollowTarget.fromPlayback(entry)?.let { target ->
                FollowSeriesMenuItem(
                    target = target,
                    toggle = followToggle,
                    onDone = { menuOpen = false },
                    modifier = Modifier.tvFocusBorder()
                )
            }
        }
    }
}
