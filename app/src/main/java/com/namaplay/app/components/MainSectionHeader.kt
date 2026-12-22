package com.namaplay.app.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.navigation.NavController
import com.namaplay.app.R
import com.namaplay.app.navigation.AppScreens
import com.namaplay.app.navigation.tvDialogInitialFocus
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.ui.theme.LocalVisualStyle
import com.namaplay.app.ui.theme.sectionRiseCounter
import com.namaplay.app.ui.theme.VisualStyle
import com.namaplay.app.ui.theme.chromePillColor
import com.namaplay.app.ui.theme.glassChrome
import com.namaplay.app.ui.theme.neonGlow
import com.namaplay.app.ui.theme.PillShape
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.HeaderOrderLogic
import com.namaplay.app.utils.HeaderOrderSettings
import com.namaplay.app.utils.LocalHeaderVisible
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Shared main-page header pill: four reorderable elements
 * (title, logo, language, theme) resting in the ORIGINAL
 * fixed slots — title flush at the start edge, logo
 * centred in the pill, language+theme clustered at the
 * end edge with the original 8dp spacing (RTL mirrored) —
 * in whatever order the user put them (round 90).
 *
 * Round 22 — Telegram-style floating pill, designed as a set with the
 * floating pill bottom navigation (BottomNavigation.kt): the same fully
 * rounded pill (RoundedCornerShape(50)), the same 58dp height, the same
 * 16dp detachment from the screen edges, the same fill
 * (chromePillColor — round 24: the glass surface with a shared 0.60
 * alpha floor in glass styles (0.65 before round 41); the round-23 bare
 * floor washed out over bright posters in v2.24.0, and the round-22
 * 0.85 floor made the pill read as solid navy), the same edge treatment
 * (glassChrome's plain faint 1dp border in glass, tonal 3dp + shadow
 * 6dp elevation in DEFAULT) and the same accent language (title and
 * the language/theme icons in primary, no fill highlight anywhere —
 * state is colour only, like the bar's active tab).
 *
 * The pill floats: 8dp above and below it, so it reads as detached
 * chrome at the top the way the bar is detached at the bottom. It stays
 * in-flow (it scrolls away with the content on Home / the lists, and
 * stays pinned where TvPosterGrid pins it) — nothing scrolls underneath
 * it, so no content padding changes were needed anywhere.
 *
 * The four elements: title (app name / section name), the logo
 * (tap goes Home), language switch + theme-cycle button (round
 * 57, item 9 put the theme button where the settings gear was;
 * round 81, item 4 swapped it with a heart/favourites button
 * and round 82, item 5 removed the header heart entirely and
 * restored the theme button here), plus each screen's own extra
 * actions (e.g. the TV refresh button).
 * One component serves Home, Discover (through the Movies / Series /
 * Live TV screens it embeds) and Favorites — and the TV pinned
 * headers too.
 *
 * Round 72 — the four elements can be reordered by long-press
 * drag (phone) or the MENU / long-OK move menu (TV); the order
 * persists (HeaderOrderSettings) and round-trips through
 * backups. The order is stored logically (start → end: title,
 * logo, language, theme — "favorites" in stored orders from
 * v2.81.0, mapped in place) and mirrored physically in RTL.
 *
 * Round 88's packed LazyRow dragged smoothly but its
 * slot-pitch boxes carried dead space with the title/logo
 * in non-default orders; round 89's equal gaps fixed the
 * bunching by changing the arrangement itself (logo
 * off-centre, buttons unclustered) and Jason rejected it.
 * Round 90: the positions are the original fixed slot
 * anchors (HeaderOrderLogic.slotStarts) in every
 * permutation — whichever element is dragged into a slot
 * sits where the original element sat, default order
 * pixel-identical to the pre-round-89 pill. Each element
 * is absolutely positioned at its slot anchor and glides
 * there on the placement spring when a swap (or a TV
 * move) retargets it; the dragged element follows the
 * finger 1:1, clamped wholly inside the pill, and swaps
 * by HeaderOrderLogic.dragStep. Absolute positioning
 * means a swap never moves the dragged element, so there
 * is no offset absorption and no teleport frame. Slot
 * animation only runs while dragging/settling or on a TV
 * move — at rest and across section switches positions
 * snap, keeping the header pixel-stable.
 */
@Composable
fun MainSectionHeader(
    title: String,
    navController: NavController?,
    modifier: Modifier = Modifier,
    titleIcon: ImageVector? = null,
    logoFocusRequester: FocusRequester? = null,
    actions: @Composable RowScope.() -> Unit = {},
    // Round 65 (item 3): an action that must appear/disappear
    // WITHOUT moving the four elements. In a row it would
    // shift everything sideways — Discover's Live TV help
    // button did exactly that: switching to the تلویزیون tab
    // (or back to Home from it) jumped both header icons
    // 40dp, part of the header-tremble Jason reported. The
    // overlay action takes no layout space, so every
    // element's position is identical whether it is shown or
    // not. Use it instead of [actions] for conditional
    // buttons.
    // Round 90: both forms are measured (onSizeChanged, the
    // filter-pill measured-width pattern) and drawn as
    // overlays at their original spot ending 8dp before
    // the original button cluster ([actions] nearest the
    // cluster, the overlay form stacked toward the centre
    // when actions are present), above the resting
    // elements and below a dragged element. Anchored to
    // the original cluster, never to the current order,
    // so they never hop mid-drag. Showing/hiding one
    // never moves the four elements.
    endOverlayAction: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val style = LocalVisualStyle.current
    val isTv = DeviceUtils.isTv(context)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // Round 67, item 5: pill fill and accent are read directly, no
    // animateColorAsState. Round 61 animated them so the header
    // chrome morphed with the theme, but since round 64 the rest of
    // the UI recolours instantly in one recomposition (the wash
    // overlay is deleted), so the pill/accent were the only elements
    // still travelling after a theme/language change — and a colour
    // animation restarting around a section switch is exactly the
    // dim/bright flash Jason reported on the header buttons. The
    // header now swaps in place at its final colours, every frame.
    val pillColor = chromePillColor()
    val accent = MaterialTheme.colorScheme.primary
    // Round 67, item 5: the opaque colour the language/theme discs
    // sit on, so the discs can be drawn as stable opaque
    // composites that the section-cut overlap cannot brighten —
    // see glassIconDisc in SettingsIconButton.kt. Round 79,
    // item 2: the pill body itself takes this same opaque shade
    // (see the Surface colour below), so discs, drag backing and
    // pill are one invariant shade in glass styles. Round 80,
    // item 6: the composite base is the backdrop gradient band
    // (background lerped toward the primary), not the flat page
    // background round 79 used — flat made the pill a shade too
    // dark/matte against the bluish backdrop (headerGlassPillColor).
    val discBacking = headerGlassPillColor(
        pillColor, MaterialTheme.colorScheme.background,
        accent, style)
    // Fully rounded pill: 50% of the 58dp height rounds both ends
    // completely — the same shape and height as the bottom pill.
    val pillShape = PillShape

    // Round 72: element order (live state; default = pre-72 pill).
    // While a reorder drag is in flight the pill renders dragOrder
    // (release persists it, cancel falls back to the stored order)
    // — the bottom-bar / Explore-tab pattern.
    remember(context) { HeaderOrderSettings.ensureLoaded(context) }
    val storedOrder = HeaderOrderSettings.order.value
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOrder by remember { mutableStateOf(storedOrder) }
    // Physical x of the dragged element under the finger.
    var dragPhysicalX by remember { mutableFloatStateOf(0f) }
    // Slot glides run only while dragging/settling or on a
    // TV move; otherwise positions snap (section switches
    // and title changes must not move the header).
    var animateSlots by remember { mutableStateOf(false) }
    val visibleOrder = if (draggingId != null) dragOrder else storedOrder
    // The title box is its measured text width,
    // so the text is measured up front (same style the
    // Text below renders with) instead of read back from
    // layout a frame later.
    val textMeasurer = rememberTextMeasurer()
    val titleStyle = MaterialTheme.typography.titleLarge
        .copy(fontWeight = FontWeight.Bold)
    val measuredTitlePx = remember(title, titleStyle, textMeasurer) {
        textMeasurer.measure(
            AnnotatedString(title), titleStyle,
            maxLines = 1, softWrap = false
        ).size.width.toFloat()
    }
    // Extra-action widths, kept at their measured maximum so a
    // help button reappearing (Live TV tab) is at its final x
    // on the first frame instead of jumping in from an
    // unmeasured x; alpha 0 until first measured (see below).
    var actionsWidthPx by remember { mutableIntStateOf(0) }
    var overlayWidthPx by remember { mutableIntStateOf(0) }
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    fun onMove(id: String, delta: Int) {
        animateSlots = true
        HeaderOrderSettings.updateOrder(
            context,
            HeaderOrderLogic.move(HeaderOrderSettings.order.value, id, delta)
        )
    }

    AnimatedVisibility(visible = LocalHeaderVisible.current, enter = slideInVertically { -it } + expandVertically(), exit = slideOutVertically { -it } + shrinkVertically()) {
    Surface(
        modifier = modifier.fillMaxWidth()
            // Round 84, item 1: counter-translate the section
            // enter rise exactly, so the pill (padding, glow,
            // shadow, discs) is pixel-stable on every frame of
            // a section switch while the content below rises —
            // the rise wrapping the whole destination was
            // shaking the header up/down on every tap/scrub.
            .sectionRiseCounter()
            // Detached from the screen edges and from the status bar /
            // content. Round 93: the phone side margin is halved
            // (16dp → 8dp, not removed; TV keeps 16dp) — only the
            // pill's outer margin changes, the original arrangement
            // inside (title spot, centred logo, language/theme
            // cluster, 8dp inner padding) is exactly as before, in
            // every order, RTL and LTR.
            .padding(
                horizontal = HeaderOrderLogic.sideMarginDp(isTv).dp,
                vertical = HeaderOrderLogic.VERTICAL_MARGIN_DP.dp
            )
            // Round 94, item 5: the pill height itself is
            // pinned on the Surface (58dp, HeaderOrderLogic),
            // not just implied by the content box below, so
            // no section/order/title can change the header's
            // occupied height (58 + 8 + 8 = 74dp). Side
            // margins (8dp phone / 16dp TV) and drag are
            // exactly as before.
            .height(HeaderOrderLogic.PILL_HEIGHT_DP.dp)
            .neonGlow(pillShape)
            .glassChrome(pillShape),
        shape = pillShape,
        // Round 79, item 2 — the pill body is an OPAQUE shade:
        // chromePillColor() (glass surface at the 0.55 chrome
        // floor, round 48) composited over a fixed base
        // ([discBacking], shared with the discs since round 67
        // and the drag backing since round 77; round 80 item 6
        // lightened the base from flat background to the backdrop
        // gradient band — see headerGlassPillColor). The pill was
        // the last translucent layer of
        // the header, and Jason's dim/bright/white flash on
        // bottom-bar switches survived every transition change
        // (rounds 65-78) because of it: each section composes its
        // own header, so any frame where two pills overlap (or
        // the arriving pill sits over different content) double-
        // composites two 0.55 layers into a brighter/whiter pill,
        // and in Neon the StyleBackdrop glow pulse (alpha
        // 0.16-0.30 behind the pill) continuously modulated the
        // 45% showing through. The opaque shade is matte with the
        // same faint border, and NO frame sequence — double-draw,
        // backdrop pulse, arriving content, Haze source swap —
        // can change it. DEFAULT is unchanged: headerGlassPillColor
        // returns the opaque pillColor exactly there.
        color = discBacking,
        // DEFAULT keeps a tonal elevation + shadow so the opaque pill
        // separates from the content scrolling under it. Glass gets its
        // edge from glassBorder's plain faint border (round 11: no
        // highlight, no shadow) — elevation is forced to 0 there.
        // Same split as BottomNavigationBar.
        tonalElevation = if (style == VisualStyle.DEFAULT) 3.dp else 0.dp,
        shadowElevation = if (style == VisualStyle.DEFAULT) 6.dp else 0.dp
    ) {
        BoxWithConstraints(
            Modifier.fillMaxWidth()
                .height(HeaderOrderLogic.PILL_HEIGHT_DP.dp)
                .padding(
                    horizontal =
                        HeaderOrderLogic.INNER_HORIZONTAL_PADDING_DP.dp
                )
        ) {
            val widthPx = with(density) { maxWidth.toPx() }
            val logoPx = with(density) { 48.dp.toPx() }
            val buttonPx = with(density) {
                (if (isTv) headerIconButtonSizeTv
                else headerIconButtonSizePhone).toPx()
            }
            // Original resting geometry (round 90): content
            // widths in the fixed original slots. The title
            // box is the measured text (+ the 24dp icon and
            // its 6dp spacer when present), capped at 38%
            // of the pill interior, 180dp, and whatever
            // leaves the logo, both buttons and three 8dp
            // minimum gaps their room — past the cap the
            // text ellipsizes inside its box, as before.
            val titleIconPx = if (titleIcon != null)
                with(density) { 30.dp.toPx() } else 0f
            val titleCapPx = minOf(
                widthPx * 0.38f,
                with(density) { 180.dp.toPx() },
                widthPx - logoPx - buttonPx * 2f -
                    with(density) { 24.dp.toPx() }
            ).coerceAtLeast(1f)
            val titlePx = (measuredTitlePx + titleIconPx)
                .coerceIn(1f, titleCapPx)
            val elementWidths = HeaderOrderLogic.elementWidths(
                titlePx, logoPx, buttonPx)
            val clusterGapPx = with(density) {
                headerIconButtonSpacing.toPx()
            }
            val titleMaxWidth = with(density) { titlePx.toDp() }
            // Fixed slot anchors for the visible order,
            // mirrored to physical x in RTL.
            val slotLogicalX = HeaderOrderLogic.slotStarts(
                visibleOrder, elementWidths, clusterGapPx, widthPx)
            fun slotPhysicalX(id: String): Float =
                HeaderOrderLogic.physicalX(
                    slotLogicalX[id] ?: 0f,
                    elementWidths[id] ?: buttonPx, widthPx, isRtl)

            // After a drag/TV move settles, slot animation
            // switches off so later title/section changes
            // snap instead of gliding.
            LaunchedEffect(draggingId, animateSlots) {
                if (draggingId == null && animateSlots) {
                    delay(700)
                    animateSlots = false
                }
            }

            fun applyDragDelta(id: String, deltaX: Float) {
                val elementWidth = elementWidths[id] ?: buttonPx
                // The dragged element follows the finger 1:1,
                // clamped wholly inside the pill.
                val newPhysicalX = (dragPhysicalX + deltaX)
                    .coerceIn(0f, (widthPx - elementWidth)
                        .coerceAtLeast(0f))
                dragPhysicalX = newPhysicalX
                val logicalX = if (isRtl)
                    widthPx - newPhysicalX - elementWidth
                else newPhysicalX
                dragOrder = HeaderOrderLogic.dragStep(
                    order = dragOrder,
                    draggedId = id,
                    draggedLogicalXPx = logicalX,
                    widths = elementWidths,
                    clusterGapPx = clusterGapPx,
                    widthPx = widthPx,
                    hysteresisPx = with(density) { 16.dp.toPx() }
                ).ids
            }

            Box(Modifier.fillMaxSize()) {
                // Fixed composition order (default order):
                // swaps retarget slot anchors, they never
                // remount an element.
                for (id in HeaderOrderLogic.DEFAULT_ORDER) {
                    key(id) {
                        val isDragging = draggingId == id
                        HeaderDraggableElement(
                            id = id,
                            isTv = isTv,
                            isDragging = isDragging,
                            targetPhysicalX = slotPhysicalX(id),
                            dragPhysicalX = if (isDragging)
                                dragPhysicalX else slotPhysicalX(id),
                            animateSlots = animateSlots,
                            boxWidthPx = elementWidths[id] ?: buttonPx,
                            discBacking = discBacking,
                            canMoveEarlier = visibleOrder.indexOf(id) > 0,
                            canMoveLater = visibleOrder.indexOf(id) <
                                visibleOrder.lastIndex,
                            onMove = { delta -> onMove(id, delta) },
                            onDragStart = {
                                haptic.performHapticFeedback(
                                    HapticFeedbackType.LongPress)
                                dragOrder = HeaderOrderSettings.order.value
                                // Start exactly at the element's
                                // current slot (stored order).
                                val storedSlots =
                                    HeaderOrderLogic.slotStarts(
                                        dragOrder, elementWidths,
                                        clusterGapPx, widthPx)
                                dragPhysicalX =
                                    HeaderOrderLogic.physicalX(
                                        storedSlots[id] ?: 0f,
                                        elementWidths[id] ?: buttonPx,
                                        widthPx, isRtl)
                                animateSlots = true
                                draggingId = id
                            },
                            onDrag = { deltaX -> applyDragDelta(id, deltaX) },
                            onDragEnd = {
                                HeaderOrderSettings.updateOrder(
                                    context, dragOrder)
                                draggingId = null
                            },
                            onDragCancel = {
                                // visibleOrder falls back to the
                                // stored order once draggingId
                                // clears: elements glide back.
                                draggingId = null
                            }
                        ) {
                            when (id) {
                                HeaderOrderLogic.TITLE -> Row(
                                    Modifier.widthIn(max = titleMaxWidth),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (titleIcon != null) {
                                        Icon(titleIcon, contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(24.dp))
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    // Round 79, item 2: title swaps
                                    // INSTANTLY — no AnimatedContent
                                    // crossfade on the header path.
                                    // The round-61 sequenced fade
                                    // (old title out 60ms, new in
                                    // 120ms delayed) was animated
                                    // alpha in the pill on every
                                    // Favourites group/history
                                    // change, one of the dim/bright
                                    // layers Jason reports; section
                                    // switches compose a fresh header
                                    // and never animated it, but the
                                    // header must be pixel-stable as
                                    // a whole. Same text, style and
                                    // box — only the fade is gone.
                                    Text(title,
                                        style = titleStyle, color = accent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis)
                                }
                                HeaderOrderLogic.LOGO -> NetworkLogoButton(
                                    modifier = (if (logoFocusRequester != null)
                                        Modifier.focusRequester(logoFocusRequester)
                                    else Modifier)
                                        .tvFocusItem("main-logo", initial = true),
                                    onClick = {
                                        // Logo tap goes Home; it must never open the old website promo dialog.
                                        // popUpTo Home (round 57): launchSingleTop alone stacked a
                                        // duplicate Home entry from other sections, whose saved
                                        // stack later broke bottom-bar Home navigation.
                                        // Round 60, item 2: already on Home = no-op. The
                                        // navigate below is NOT a no-op in that state —
                                        // popUpTo(Home) + launchSingleTop still ran a
                                        // full NavHost transition to a fresh Home entry,
                                        // so repeated logo taps flashed the whole
                                        // content blank (Jason's recording). The check
                                        // reads the controller synchronously, not a
                                        // captured route, so rapid taps can never race
                                        // a stale value. From a Home-section sub-route
                                        // (genre results) this still navigates Home.
                                        if (navController?.currentDestination?.route ==
                                            AppScreens.Home.route) return@NetworkLogoButton
                                        navController?.navigate(AppScreens.Home.route) {
                                            popUpTo(AppScreens.Home.route) {
                                                inclusive = false
                                            }
                                            launchSingleTop = true
                                        }
                                    })
                                HeaderOrderLogic.LANGUAGE -> LanguageIconButton(
                                    modifier = Modifier.tvFocusItem("header-language"),
                                    discBacking = discBacking)
                                // Round 82, item 5: theme button
                                // restored here, undoing the round-81
                                // swap that put a heart/favourites
                                // button in this element; there is no
                                // heart button in any header now. Same
                                // element and saved reorder position (a
                                // stored "favorites" id maps to
                                // "theme" in place). Tap cycles
                                // light → dark → system through
                                // LocalThemeModeControl, as before
                                // round 81.
                                else -> ThemeModeIconButton(
                                    modifier = Modifier.tvFocusItem("header-theme"),
                                    discBacking = discBacking)
                            }
                        }
                    }
                }

                // Fixed extra actions (TV refresh / Live TV
                // help) at their original spot ending 8dp
                // before the original button cluster (round
                // 90): [actions] nearest the cluster, the
                // overlay form stacked toward the centre
                // when actions are present, so the two never
                // share a spot. Anchored to the original
                // cluster — mid-drag they stay put while
                // elements glide. Measured widths only — the
                // four elements never move for them. Alpha 0
                // until first measured so a first appearance
                // cannot flash one frame at the unmeasured x
                // overlapping a neighbour.
                run {
                    val logicalX = HeaderOrderLogic.extraActionLogicalX(
                        widthPx, buttonPx, clusterGapPx,
                        actionsWidthPx.toFloat())
                    Row(
                        Modifier.align(AbsoluteAlignment.CenterLeft)
                            .zIndex(1f)
                            .graphicsLayer {
                                alpha = if (actionsWidthPx > 0) 1f else 0f
                            }
                            .absoluteOffset {
                                IntOffset(
                                    HeaderOrderLogic.physicalX(
                                        logicalX,
                                        actionsWidthPx.toFloat(),
                                        widthPx, isRtl
                                    ).roundToInt(), 0)
                            }
                            .onSizeChanged {
                                if (it.width > actionsWidthPx) {
                                    actionsWidthPx = it.width
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) { actions() }
                }
                val overlayLogicalX = HeaderOrderLogic.extraActionLogicalX(
                    widthPx, buttonPx, clusterGapPx,
                    overlayWidthPx.toFloat(),
                    offsetFromClusterPx = if (actionsWidthPx > 0)
                        actionsWidthPx + clusterGapPx else 0f)
                Box(
                    Modifier.align(AbsoluteAlignment.CenterLeft)
                        .zIndex(1f)
                        .graphicsLayer {
                            alpha = if (overlayWidthPx > 0) 1f else 0f
                        }
                        .absoluteOffset {
                            IntOffset(
                                HeaderOrderLogic.physicalX(
                                    overlayLogicalX,
                                    overlayWidthPx.toFloat(),
                                    widthPx, isRtl
                                ).roundToInt(), 0)
                        }
                        .onSizeChanged {
                            if (it.width > overlayWidthPx) {
                                overlayWidthPx = it.width
                            }
                        }
                ) { endOverlayAction() }
            }
        }
    }
    }
}

/**
 * One reorderable header element in its fixed original
 * slot (round 90): absolutely positioned at the slot
 * anchor, gliding there on the placement spring
 * (ζ 0.95 / k 1400, NamaMotion.placementSpring's values)
 * when a swap or TV move retargets it while
 * [animateSlots] is on, snapping otherwise so section
 * switches stay pixel-stable. While dragging it snaps to
 * the finger x every event (1:1 tracking, zIndex 10,
 * the bottom bar's 1.04 pickup scale, opaque backing in
 * the pill's own shade hugging the content so a neighbour
 * gliding out from under it is never sliced by
 * transparent title/logo pixels — the round-50 pill
 * lesson; invisible against the opaque pill, round 79).
 * No shadow: round 77 showed a shadow patch dimming the
 * pill around the dragged element. Pickup is the shared
 * detectDragGesturesAfterLongPress on the whole content
 * box; a plain tap never starts it, so the element's own
 * clickable (logo Home, language, theme) fires as before.
 *
 * On TV there is no touch drag: MENU / long-OK opens the
 * «انتقال به قبل/بعد» move menu (the filter-pill pattern). The
 * title has no other action, so on TV it is focusable and a plain
 * OK opens its menu directly; on phones it stays non-clickable,
 * as before.
 */
@Composable
private fun BoxScope.HeaderDraggableElement(
    id: String,
    isTv: Boolean,
    isDragging: Boolean,
    targetPhysicalX: Float,
    dragPhysicalX: Float,
    animateSlots: Boolean,
    boxWidthPx: Float,
    discBacking: androidx.compose.ui.graphics.Color,
    canMoveEarlier: Boolean,
    canMoveLater: Boolean,
    onMove: (Int) -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    content: @Composable () -> Unit
) {
    var showMoveMenu by remember { mutableStateOf(false) }
    var hasFocus by remember { mutableStateOf(false) }
    var consumedLongPress by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val titleInteraction = remember { MutableInteractionSource() }
    // Rendered physical x: starts exactly at the slot
    // anchor (no entrance glide), snaps to the finger
    // while dragging, glides to the slot on release/swap.
    val animatedX = remember(id) { Animatable(targetPhysicalX) }
    LaunchedEffect(targetPhysicalX, isDragging, dragPhysicalX,
        animateSlots) {
        when {
            isDragging -> animatedX.snapTo(dragPhysicalX)
            animateSlots -> animatedX.animateTo(
                targetPhysicalX,
                spring(dampingRatio = 0.95f, stiffness = 1400f,
                    visibilityThreshold = 0.5f)
            )
            else -> animatedX.snapTo(targetPhysicalX)
        }
    }
    Box(
        modifier = Modifier
            .align(AbsoluteAlignment.CenterLeft)
            // Round 91: animatedX is already PHYSICAL x
            // (HeaderOrderLogic.physicalX mirrored it for
            // RTL). Modifier.offset is layout-direction
            // aware and mirrored it a second time in RTL,
            // pushing title/logo/theme off the pill and
            // leaving only the element at physical x=0
            // (Jason's screenshot). absoluteOffset applies
            // the physical x verbatim in both languages.
            .absoluteOffset {
                IntOffset(animatedX.value.roundToInt(), 0)
            }
            .width(with(density) { boxWidthPx.toDp() })
            .fillMaxHeight()
            // Well above every neighbour (including one
            // mid-glide to its slot), so the dragged
            // element always travels ON TOP of the row.
            .zIndex(if (isDragging) 10f else 0f)
            .onFocusChanged { hasFocus = it.hasFocus }
            .onPreviewKeyEvent { event ->
                if (!isTv) return@onPreviewKeyEvent false
                val code = event.nativeKeyEvent.keyCode
                val isOk = code == android.view.KeyEvent.KEYCODE_DPAD_CENTER ||
                    code == android.view.KeyEvent.KEYCODE_ENTER
                if (event.type == KeyEventType.KeyUp && isOk &&
                    consumedLongPress) {
                    consumedLongPress = false
                    return@onPreviewKeyEvent true // Never activate after long OK.
                }
                if (!hasFocus) return@onPreviewKeyEvent false
                when {
                    code == android.view.KeyEvent.KEYCODE_MENU -> {
                        if (event.type == KeyEventType.KeyDown) {
                            showMoveMenu = true
                        }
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
            .pointerInput(id, isTv) {
                // TV reorders from the MENU / long-OK menu above.
                if (isTv) return@pointerInput
                detectDragGesturesAfterLongPress(
                    onDragStart = { onDragStart() },
                    onDragCancel = onDragCancel,
                    onDragEnd = onDragEnd,
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onDrag(dragAmount.x)
                    }
                )
            }
    ) {
        Box(
            // Absolute, like the outer box: the content box
            // is the element width, and its content must
            // start at the physical left of that box in
            // both languages (CenterStart would flip to
            // the physical right in RTL).
            modifier = Modifier.align(AbsoluteAlignment.CenterLeft)
                .graphicsLayer {
                    // The bottom bar's 1.04 pickup scale, no
                    // shadow (round 77); translation is the
                    // slot/finger offset on the outer box.
                    val scale = if (isDragging) 1.04f else 1f
                    scaleX = scale
                    scaleY = scale
                }
                .then(
                    // TV title: focusable, OK opens the move menu (it
                    // has no tap action to preserve). The focus border
                    // is the title's own; logo/language/theme already
                    // draw theirs inside.
                    if (isTv && id == HeaderOrderLogic.TITLE) {
                        Modifier
                            .settingsFocusBorder(hasFocus, PillShape)
                            .clickable(
                                interactionSource = titleInteraction,
                                indication = null
                            ) { showMoveMenu = true }
                    } else Modifier
                )
        ) {
            if (isDragging) {
                Box(
                    Modifier.matchParentSize()
                        .background(discBacking, PillShape)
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
                            text = {
                                Text(stringResource(R.string.playlist_move_earlier))
                            },
                            leadingIcon = { MenuActionIcon(MoveEarlierIcon) },
                            modifier = Modifier.tvDialogInitialFocus()
                                .tvFocusBorder(),
                            onClick = {
                                showMoveMenu = false
                                onMove(-1)
                            }
                        )
                    }
                    if (canMoveLater) {
                        DropdownMenuItem(
                            text = {
                                Text(stringResource(R.string.playlist_move_later))
                            },
                            leadingIcon = { MenuActionIcon(MoveLaterIcon) },
                            modifier = (if (canMoveEarlier) Modifier
                                else Modifier.tvDialogInitialFocus())
                                .tvFocusBorder(),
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
}

/** Round 24 — the header fill is chromePillColor() (GlassSurfaces.kt):
 * the glass surface with the shared 0.60 alpha floor (0.65 before round
 * 41), same as the bottom pill in BottomNavigation.kt. The round-23 bare
 * fill (no floor) washed out over bright posters in v2.24.0; the round-22
 * 0.85 floor read as solid navy. */
