package com.namaplay.app.components

import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.namaplay.app.R
import com.namaplay.app.navigation.AppScreens
import com.namaplay.app.navigation.tvDialogInitialFocus
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.ui.theme.LocalVisualStyle
import com.namaplay.app.ui.theme.NamaMotion
import com.namaplay.app.ui.theme.sectionRiseCounter
import com.namaplay.app.ui.theme.rememberReducedMotion
import com.namaplay.app.ui.theme.VisualStyle
import com.namaplay.app.ui.theme.chromePillColor
import com.namaplay.app.ui.theme.glassChrome
import com.namaplay.app.ui.theme.neonGlow
import com.namaplay.app.ui.theme.PillShape
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.HeaderOrderLogic
import com.namaplay.app.utils.HeaderOrderSettings
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.coroutines.withTimeoutOrNull

/** Shared main-page header: the logo is centered in the *whole* width, not a weighted row.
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
 * Round 72 (Worker B) — the four elements can be reordered by
 * long-press drag (phone) or the MENU / long-OK move menu (TV),
 * like the bottom-bar tabs and filter pills; the order persists
 * (HeaderOrderSettings) and round-trips through backups. The
 * default order keeps the pre-round-72 pill's positions, in both
 * languages: the order is stored logically (start → end: title,
 * logo, language, theme — "favorites" in stored orders from
 * v2.81.0, mapped in place) and mirrored physically in RTL. Layout is
 * the slot-anchor solver in HeaderOrderLogic — first element at
 * the start edge, second centred, third at the inner cluster
 * anchor, last at the end edge, the screen's extra action fixed
 * between the second and third — so positions never depend on
 * title length and a section switch cannot shake the header
 * (rounds 65–68). Tap actions are untouched: since round 82
 * (item 7) one pill-level detector owns pickup (300ms hold
 * anywhere on the pill grabs the nearest element; nothing is
 * consumed before pickup), so a tap still cycles the theme,
 * switches the language and sends the logo Home with their
 * usual press feedback.
 *
 * Round 73 — the drag/glide offset is applied with
 * absoluteOffset: the values are already physical, and
 * Modifier.offset's own RTL flip double-mirrored them, so in
 * Persian the element moved reversed to the finger.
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
    // WITHOUT moving the language/theme cluster. [actions] sits
    // in the end row, so adding a button there shifts the
    // cluster sideways — Discover's Live TV help button did
    // exactly that: switching to the تلویزیون tab (or back to
    // Home from it) jumped both header icons 40dp, part of the
    // header-tremble Jason reported. The overlay action is
    // drawn in the empty gap between the centred logo and the
    // cluster, takes no layout space in the row, and the
    // cluster's position is identical whether it is shown or
    // not. Use it instead of [actions] for conditional buttons;
    // combining both would overlap them.
    // Round 72: both forms are measured and placed as the fixed
    // extra item in the slot-anchor layout (HeaderOrderLogic), at
    // the same preferred x as before, so reordering the four
    // elements can never slide one underneath the extra button.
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
    val draggingIdState = remember { mutableStateOf<String?>(null) }
    val dragOrderState = remember { mutableStateOf(storedOrder) }
    val dragOffsetState = remember { mutableFloatStateOf(0f) }
    val draggingId = draggingIdState.value
    val visibleOrder = if (draggingId != null) dragOrderState.value
        else storedOrder
    // Latest layout geometry, written by the measure policy below
    // (plain holder, not snapshot state: writing it during layout
    // must not trigger recomposition). Drag callbacks read it to
    // run HeaderOrderLogic.dragStep against the real pill width.
    val geometry = remember { HeaderGeometry() }
    // Per-element resting-x state for the glide animation, written
    // by the measure policy (see HeaderElementState).
    val elementStates = remember {
        HeaderOrderLogic.DEFAULT_ORDER.associateWith { HeaderElementState() }
    }

    fun onDragStart(id: String) {
        dragOrderState.value = HeaderOrderSettings.order.value
        dragOffsetState.floatValue = 0f
        draggingIdState.value = id
    }
    fun onDragDelta(id: String, deltaPhysicalPx: Float) {
        if (draggingIdState.value != id) return
        val step = HeaderOrderLogic.dragStep(
            order = dragOrderState.value,
            draggedId = id,
            offsetLogicalPx = dragOffsetState.floatValue,
            deltaPhysicalPx = deltaPhysicalPx,
            isRtl = isRtl,
            widthPx = geometry.widthPx,
            titleReservedPx = geometry.titleReservedPx,
            logoPx = geometry.logoPx,
            buttonPx = geometry.buttonPx,
            extraWidthPx = geometry.extraWidthPx,
            extraPreferredXPx = geometry.extraPreferredXPx,
            gapPx = geometry.gapPx
        )
        dragOrderState.value = step.order
        dragOffsetState.floatValue = step.offsetLogicalPx
    }
    fun onDragEnd() {
        HeaderOrderSettings.updateOrder(context, dragOrderState.value)
        draggingIdState.value = null
        dragOffsetState.floatValue = 0f
    }
    fun onDragCancel() {
        dragOrderState.value = HeaderOrderSettings.order.value
        draggingIdState.value = null
        dragOffsetState.floatValue = 0f
    }
    val haptic = LocalHapticFeedback.current
    fun onMove(id: String, delta: Int) {
        HeaderOrderSettings.updateOrder(
            context,
            HeaderOrderLogic.move(HeaderOrderSettings.order.value, id, delta)
        )
    }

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
            // content, exactly like the bottom pill (16dp sides there).
            .padding(horizontal = 16.dp, vertical = 8.dp)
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
            Modifier.fillMaxWidth().height(58.dp)
                .padding(horizontal = 8.dp)
                // Round 82, item 7 — ONE pill-level drag owner.
                // Before, each element owned a
                // detectDragGesturesAfterLongPress: pickup needed
                // a ~500ms perfectly-still hold on the element's
                // own small bounds (40dp discs, title text width
                // × line height), and any drift past touch slop
                // cancelled it — Jason found the header drag
                // difficult to start. Now a 300ms hold ANYWHERE
                // on the pill (full 58dp height, gaps and empty
                // segments included) picks up the nearest element
                // (HeaderOrderLogic.nearestElementId, physical x
                // so RTL/LTR behave identically at both edges),
                // tolerating 1.5× touch-slop drift. Nothing is
                // consumed before pickup, so taps on the buttons
                // and page scroll starting on the pill are
                // exactly as before; a move past the tolerance,
                // a consumed change (scroll took over), a second
                // finger or release before the deadline all abort
                // silently. From pickup the changes are consumed
                // in the Initial pass, so the element's own
                // clickable sees a consumed up and never fires,
                // and the page cannot scroll mid-drag. The extra
                // action's slot (help/refresh) is excluded: a
                // long press there belongs to that button. TV
                // keeps the MENU / long-OK move menu.
                .pointerInput(isTv, isRtl) {
                    if (isTv) return@pointerInput
                    awaitPointerEventScope {
                        val pickupSlop = viewConfiguration.touchSlop *
                            HeaderOrderLogic.PICKUP_SLOP_FACTOR
                        while (true) {
                            val downEvent = awaitPointerEvent(
                                PointerEventPass.Initial
                            )
                            val down = downEvent.changes
                                .firstOrNull { it.changedToDown() }
                                ?: continue
                            if (HeaderOrderLogic.isInExtraSlot(
                                    down.position.x,
                                    geometry.extraPhysicalLeftPx,
                                    geometry.extraPhysicalWidthPx
                                )
                            ) continue
                            val downPosition = down.position
                            val downTime = System.currentTimeMillis()
                            var lastX = downPosition.x
                            var dragId: String? = null
                            var finished = false
                            while (!finished) {
                                val event = if (dragId == null) {
                                    val remaining =
                                        HeaderOrderLogic.PICKUP_MS -
                                            (System.currentTimeMillis() -
                                                downTime)
                                    if (remaining <= 0) null
                                    else withTimeoutOrNull(remaining) {
                                        awaitPointerEvent(
                                            PointerEventPass.Initial
                                        )
                                    }
                                } else {
                                    awaitPointerEvent(
                                        PointerEventPass.Initial
                                    )
                                }
                                if (event == null) {
                                    // Held long enough: pick up
                                    // the nearest element.
                                    val centers = elementStates
                                        .mapValues { (_, state) ->
                                            state.basePhysicalXPx +
                                                state.contentWidthPx / 2f
                                        }
                                    dragId = HeaderOrderLogic
                                        .nearestElementId(centers, lastX)
                                    if (dragId == null) {
                                        finished = true
                                    } else {
                                        haptic.performHapticFeedback(
                                            HapticFeedbackType.LongPress
                                        )
                                        onDragStart(dragId!!)
                                    }
                                    continue
                                }
                                val change = event.changes
                                    .firstOrNull { it.id == down.id }
                                if (change == null) {
                                    // A second finger aborts.
                                    if (event.changes.any {
                                            it.changedToDown()
                                        }
                                    ) {
                                        if (dragId != null) onDragCancel()
                                        finished = true
                                    }
                                    continue
                                }
                                when {
                                    change.changedToUp() -> {
                                        if (dragId != null) {
                                            change.consume()
                                            onDragEnd()
                                        }
                                        finished = true
                                    }
                                    !change.pressed -> {
                                        if (dragId != null) {
                                            onDragCancel()
                                        }
                                        finished = true
                                    }
                                    dragId == null -> {
                                        // Pre-pickup: consume
                                        // nothing. Drift past the
                                        // tolerance (scroll/tap
                                        // intent) or a change the
                                        // page scroll already
                                        // consumed aborts pickup.
                                        val drift = hypot(
                                            change.position.x -
                                                downPosition.x,
                                            change.position.y -
                                                downPosition.y
                                        )
                                        if (drift > pickupSlop ||
                                            change.isConsumed
                                        ) {
                                            finished = true
                                        } else {
                                            lastX = change.position.x
                                        }
                                    }
                                    else -> {
                                        change.consume()
                                        onDragDelta(
                                            dragId!!,
                                            change.position.x - lastX
                                        )
                                        lastX = change.position.x
                                    }
                                }
                            }
                        }
                    }
                }
        ) {
            val titleMaxWidth = maxWidth * 0.38f
            // Subcompose so the extra action is measured first and
            // the slot-anchor layout (which needs its width) is
            // exact on the first frame — measuring it after
            // composition would shift reordered elements a frame
            // late, the header shake rounds 65–68 removed.
            SubcomposeLayout(Modifier.fillMaxSize()) { constraints ->
                val widthPx = constraints.maxWidth.toFloat()
                val heightPx = constraints.maxHeight
                val logoPx = 48.dp.toPx()
                val buttonPx = (if (isTv) headerIconButtonSizeTv
                    else headerIconButtonSizePhone).toPx()
                val gapPx = headerIconButtonSpacing.toPx()
                val titleReservedPx = widthPx * 0.38f
                val clusterWidthPx = buttonPx * 2 + gapPx

                val extraConstraints = Constraints(
                    maxWidth = constraints.maxWidth,
                    maxHeight = heightPx
                )
                val actionsPlaceable = subcompose("extra-actions") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        actions()
                    }
                }.first().measure(extraConstraints)
                val overlayPlaceable = subcompose("extra-overlay") {
                    Box { endOverlayAction() }
                }.first().measure(extraConstraints)
                // The two extra forms are alternatives (combining
                // them overlapped before round 72 too); the wider
                // one reserves the fixed extra slot. Preferred x
                // matches each form's pre-round-72 spot: [actions]
                // flush against the cluster, the overlay one gap
                // before it (round 65).
                val extraWidthPx = maxOf(
                    actionsPlaceable.width, overlayPlaceable.width
                ).toFloat()
                val extraPreferredXPx = if (actionsPlaceable.width > 0)
                    widthPx - clusterWidthPx - extraWidthPx
                else
                    widthPx - clusterWidthPx - gapPx - extraWidthPx

                geometry.widthPx = widthPx
                geometry.titleReservedPx = titleReservedPx
                geometry.logoPx = logoPx
                geometry.buttonPx = buttonPx
                geometry.extraWidthPx = extraWidthPx
                geometry.extraPreferredXPx = extraPreferredXPx
                geometry.gapPx = gapPx

                val layout = HeaderOrderLogic.layout(
                    order = visibleOrder,
                    widthPx = widthPx,
                    titleReservedPx = titleReservedPx,
                    logoPx = logoPx,
                    buttonPx = buttonPx,
                    extraWidthPx = extraWidthPx,
                    extraPreferredXPx = extraPreferredXPx,
                    gapPx = gapPx
                )

                // Fixed composition order (title, logo, language,
                // theme) whatever the visual order, so focus and
                // remembered state never jump between elements.
                val elementPlaceables = HeaderOrderLogic.DEFAULT_ORDER.map { id ->
                    val slotIndex = visibleOrder.indexOf(id)
                    val reservedPx = layout.widths.getValue(id)
                    val placeable = subcompose(id) {
                        HeaderDraggableElement(
                            id = id,
                            isTv = isTv,
                            isRtl = isRtl,
                            isDragging = draggingId == id,
                            dragBacking = discBacking,
                            state = elementStates.getValue(id),
                            canMoveEarlier = slotIndex > 0,
                            canMoveLater = slotIndex < visibleOrder.lastIndex,
                            dragOffsetState = dragOffsetState,
                            onMove = { delta -> onMove(id, delta) }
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
                                    // slot — only the fade is gone.
                                    Text(title,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold, color = accent,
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
                                // slot and saved reorder position (a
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
                    }.first().measure(
                        Constraints(
                            maxWidth = reservedPx.roundToInt()
                                .coerceAtLeast(0),
                            maxHeight = heightPx
                        )
                    )
                    Triple(id, slotIndex, placeable)
                }

                layout(constraints.maxWidth, heightPx) {
                    // Extra action first (below a dragged element,
                    // above the resting ones). Its physical bounds
                    // are published for the pill-level pickup
                    // exclusion (round 82, item 7).
                    geometry.extraPhysicalWidthPx = 0f
                    layout.extraX?.let { extraLogicalX ->
                        if (actionsPlaceable.width > 0) {
                            val x = HeaderOrderLogic.physicalX(
                                extraLogicalX,
                                actionsPlaceable.width.toFloat(),
                                widthPx, isRtl
                            ).roundToInt()
                            actionsPlaceable.place(
                                x, (heightPx - actionsPlaceable.height) / 2,
                                zIndex = 1f
                            )
                            geometry.extraPhysicalLeftPx = x.toFloat()
                            geometry.extraPhysicalWidthPx =
                                actionsPlaceable.width.toFloat()
                        }
                        if (overlayPlaceable.width > 0) {
                            // With [actions] also present the overlay
                            // keeps its old spot one gap before it;
                            // alone it takes the extra slot itself.
                            val overlayLogicalX = if (actionsPlaceable.width > 0)
                                extraLogicalX - gapPx -
                                    overlayPlaceable.width
                            else extraLogicalX
                            val x = HeaderOrderLogic.physicalX(
                                overlayLogicalX,
                                overlayPlaceable.width.toFloat(),
                                widthPx, isRtl
                            ).roundToInt()
                            overlayPlaceable.place(
                                x, (heightPx - overlayPlaceable.height) / 2,
                                zIndex = 1f
                            )
                            if (geometry.extraPhysicalWidthPx > 0f) {
                                // Both forms: exclude the union.
                                val left = minOf(
                                    geometry.extraPhysicalLeftPx,
                                    x.toFloat()
                                )
                                val right = maxOf(
                                    geometry.extraPhysicalLeftPx +
                                        geometry.extraPhysicalWidthPx,
                                    x + overlayPlaceable.width.toFloat()
                                )
                                geometry.extraPhysicalLeftPx = left
                                geometry.extraPhysicalWidthPx = right - left
                            } else {
                                geometry.extraPhysicalLeftPx = x.toFloat()
                                geometry.extraPhysicalWidthPx =
                                    overlayPlaceable.width.toFloat()
                            }
                        }
                    }
                    for ((id, slotIndex, placeable) in elementPlaceables) {
                        val reservedPx = layout.widths.getValue(id)
                        // The title text may be narrower than its
                        // reserved span; align it inside the span by
                        // slot (start slot hugs the start edge, end
                        // slot the end edge, inner slots centre it).
                        val alignOffset = when (slotIndex) {
                            0 -> 0f
                            3 -> reservedPx - placeable.width
                            else -> (reservedPx - placeable.width) / 2f
                        }
                        val logicalX = layout.positions.getValue(id) +
                            alignOffset
                        val physicalX = HeaderOrderLogic.physicalX(
                            logicalX, placeable.width.toFloat(),
                            widthPx, isRtl
                        ).roundToInt()
                        // Publish the resting physical x + content
                        // width so the element wrapper can animate
                        // its offset delta (see HeaderElementState).
                        elementStates.getValue(id).apply {
                            basePhysicalXPx = physicalX
                            contentWidthPx = placeable.width
                            ready = true
                        }
                        placeable.place(
                            physicalX,
                            (heightPx - placeable.height) / 2,
                            zIndex = if (draggingId == id) 10f else 0f
                        )
                    }
                }
            }
        }
    }
}

/** Latest pill geometry for drag math (see MainSectionHeader). */
private class HeaderGeometry {
    var widthPx = 0f
    var titleReservedPx = 0f
    var logoPx = 0f
    var buttonPx = 0f
    var extraWidthPx = 0f
    var extraPreferredXPx = 0f
    var gapPx = 0f
    /** Physical bounds of the placed extra action (pickup
     *  exclusion, round 82 item 7); width 0 = none shown. */
    var extraPhysicalLeftPx = 0f
    var extraPhysicalWidthPx = 0f
}

/**
 * Resting physical x / content width / drag offset of one header
 * element, written by the measure policy and read by
 * [HeaderDraggableElement] to animate its offset delta. Snapshot
 * state, but only written when a value actually changes (the
 * setters below), so a steady layout never recomposes.
 */
private class HeaderElementState {
    private val baseState = mutableStateOf(0)
    private val widthState = mutableStateOf(0)
    private val readyState = mutableStateOf(false)
    /** True once the measure policy has written a real resting x. */
    var ready: Boolean
        get() = readyState.value
        set(value) { if (readyState.value != value) readyState.value = value }
    var basePhysicalXPx: Int
        get() = baseState.value
        set(value) { if (baseState.value != value) baseState.value = value }
    var contentWidthPx: Int
        get() = widthState.value
        set(value) { if (widthState.value != value) widthState.value = value }
}

/**
 * One reorderable header element (round 72): the glide wrapper
 * around the element's own clickable/IconButton, so tap
 * actions and press feedback are exactly as before; pickup is
 * owned by the pill-level detector in MainSectionHeader
 * (round 82, item 7). Neighbours glide to their new
 * slot on the shared placement spring; the dragged element follows
 * the finger directly (snap) and glides home on release. The
 * animated value is the element's absolute physical x, restarted
 * (key) on a layout-direction flip or a content-width change so
 * neither mirrors nor slides the header (rounds 65–68); a fresh
 * composition (section switch) starts at the resting x, so
 * nothing travels.
 *
 * On TV there is no touch drag: MENU / long-OK opens the
 * «انتقال به قبل/بعد» move menu (the filter-pill pattern). The
 * title has no other action, so on TV it is focusable and a plain
 * OK opens its menu directly; on phones it stays non-clickable,
 * as before.
 */
@Composable
private fun HeaderDraggableElement(
    id: String,
    isTv: Boolean,
    isRtl: Boolean,
    isDragging: Boolean,
    dragBacking: Color,
    state: HeaderElementState,
    canMoveEarlier: Boolean,
    canMoveLater: Boolean,
    dragOffsetState: MutableFloatState,
    onMove: (Int) -> Unit,
    content: @Composable () -> Unit
) {
    var showMoveMenu by remember { mutableStateOf(false) }
    var hasFocus by remember { mutableStateOf(false) }
    var consumedLongPress by remember { mutableStateOf(false) }
    val basePhysicalXPx = state.basePhysicalXPx
    // Round 82, item 7 (smoothness): the drag offset is read
    // here, only by the dragged element, so a move event
    // recomposes this element alone. Before, the measure
    // policy read it to publish a visual offset, so every move
    // recomposed and remeasured the whole pill.
    val targetXPx = basePhysicalXPx + if (isDragging) {
        HeaderOrderLogic.visualOffsetPhysicalPx(
            dragOffsetState.floatValue, isRtl
        ).roundToInt()
    } else 0
    val reducedMotion = rememberReducedMotion()
    // Glide animation on the element's absolute physical x. The
    // resting x is only known after the first measure (the extra
    // action is measured in the same pass), so the animation is
    // snapped to the first real target instead of travelling to
    // it — a fresh header (section switch) never slides, and a
    // layout-direction flip or content-width change (title text
    // change in RTL) snaps rather than gliding across the pill.
    // Until settled, the offset delta is forced to 0 and the
    // element sits exactly where the measure policy placed it.
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(state.ready) {
        if (state.ready) settled = true
    }
    val directionKey = isRtl to state.contentWidthPx
    // key() restarts the animation AT the current target when the
    // first real resting x arrives, on a layout-direction flip,
    // or on a content-width change — snap, never a glide across
    // the pill. Between restarts the spring keeps its velocity
    // when a neighbour's target changes mid-glide.
    val animatedX by key(settled, directionKey) {
        animateIntOffsetAsState(
            targetValue = IntOffset(targetXPx, 0),
            animationSpec = if (isDragging || reducedMotion) snap()
                else NamaMotion.placementSpring(),
            label = "header-element-$id"
        )
    }
    val titleInteraction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            // Round 73 — absoluteOffset, NOT offset: animatedX and
            // basePhysicalXPx are already PHYSICAL x (mirrored by
            // HeaderOrderLogic.physicalX / visualOffsetPhysicalPx),
            // but Modifier.offset flips its x again in RTL, so in
            // Persian the dragged element and gliding neighbours
            // moved opposite the finger (double mirror) while the
            // logical swap math was correct. absoluteOffset applies
            // the physical delta as-is in both directions; LTR is
            // unchanged (offset and absoluteOffset agree there).
            .absoluteOffset {
                IntOffset(
                    if (settled) animatedX.x - basePhysicalXPx else 0,
                    0
                )
            }
            .graphicsLayer {
                // Round 77, item 3: scale only — NO shadowElevation
                // toggle. The old 0 -> 12dp shadow at pickup cast a
                // soft dim patch over the translucent glass pill
                // beyond the element's bounds (toward the
                // neighbouring disc), appearing and vanishing with
                // the drag: part of the left-segment dim/bright
                // Jason reported. The bottom bar's dragged tab has
                // no shadow either; scale + zIndex + the opaque
                // backing below are the pickup cue, and opacity
                // now stays stable for the whole drag.
                val scale = if (isDragging) 1.05f else 1f
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { hasFocus = it.hasFocus }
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
    ) {
        // While dragging, an opaque matte backing behind the
        // element (the filter-pill round-50 pattern): in glass
        // styles the pill fill is translucent, so a dragged title
        // or disc travelling over a neighbour would otherwise show
        // it through and the two would collide visually. In
        // DEFAULT the pill is already opaque and the backing is
        // never visible. It exists only during the user's own
        // drag, so it cannot flash on section switches.
        // Round 77, item 3: the backing colour is [dragBacking] —
        // the pill body's exact opaque shade (headerGlassPillColor
        // since round 80) — NOT the
        // raw opaque surface it was before. Raw surface against
        // the 0.55-alpha glass pill was a visibly different shade
        // patch that appeared at pickup, travelled with the
        // element and vanished on release (glass-only dim/bright
        // of the segment under it). Resting-shade backing keeps
        // the neighbour hidden with no opacity step at all.
        if (isDragging) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(dragBacking, PillShape)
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

/** Round 24 — the header fill is chromePillColor() (GlassSurfaces.kt):
 * the glass surface with the shared 0.60 alpha floor (0.65 before round
 * 41), same as the bottom pill in BottomNavigation.kt. The round-23 bare
 * fill (no floor) washed out over bright posters in v2.24.0; the round-22
 * 0.85 floor read as solid navy. */
