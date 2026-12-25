package com.namaplay.app.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.namaplay.app.R
import com.namaplay.app.components.AutoFitSingleLineText
import com.namaplay.app.components.FilterPillOrder
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.utils.BottomBarSettings
import com.namaplay.app.ui.theme.LocalVisualStyle
import com.namaplay.app.ui.theme.NamaMotion
import com.namaplay.app.ui.theme.VisualStyle
import com.namaplay.app.ui.theme.chromeContainerColor
import com.namaplay.app.ui.theme.glassChrome
import com.namaplay.app.components.MenuActionIcon
import com.namaplay.app.components.MoveEarlierIcon
import com.namaplay.app.components.MoveLaterIcon
import com.namaplay.app.ui.theme.AppDropdownMenu

/** D-pad edge navigation enters this rail; pressing toward content returns to the last control. */
@Composable
fun SidebarNavigation(
    navController: NavController,
    selectedItemRequester: FocusRequester,
    onEnterContent: () -> Unit
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    // Round 66, item 6: Search keeps its origin section selected
    // on TV too (the entry underneath it in the back stack).
    val originRoute =
        navController.previousBackStackEntry?.destination?.route
    val selectedSection =
        AppScreens.sectionForRoute(currentRoute, originRoute)
    // Round 11 — the selected icon's translucent primary disc (0.17) is a
    // highlight fill: removed in glass styles (no disc at all; selection
    // is the primary icon tint + bold label). DEFAULT keeps the disc.
    val glassStyle = LocalVisualStyle.current != VisualStyle.DEFAULT
    val neonStyle = LocalVisualStyle.current == VisualStyle.NEON_GLASS
    // Round 57, item 3 — the rail follows the same section order as
    // the phone bottom bar (one stored order, BottomBarSettings).
    // Label mode / shape / height are phone-bar only; the rail keeps
    // its geometry and always shows labels. Reorder on TV is the
    // MENU / long-OK «انتقال به قبل/بعد» menu, like the Explore tabs.
    val context = LocalContext.current
    remember(context) { BottomBarSettings.ensureLoaded(context) }
    val order = BottomBarSettings.order.value
    val screensByRoute = remember { AppScreens.screens.associateBy { it.route } }
    val orderedScreens = order.mapNotNull { screensByRoute[it] }
        .ifEmpty { AppScreens.sidebarScreens }
    val towardsContent = if (LocalLayoutDirection.current == LayoutDirection.Ltr)
        Key.DirectionRight else Key.DirectionLeft

    // Round 47 cleanup: the rail surface was square while its glass
    // border was rounded on the content side, so in glass styles the
    // border arc cut across the square corners (notched double corner).
    // Clip the rail itself to the border's shape so they match.
    val railShape = RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp)
    NavigationRail(
        modifier = Modifier.fillMaxHeight().width(112.dp)
            .padding(top = 24.dp, bottom = 24.dp)
            .clip(railShape)
            .glassChrome(railShape),
        containerColor = chromeContainerColor(),
        header = { Spacer(Modifier.height(8.dp)) }
    ) {
        Column(Modifier.fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            orderedScreens.forEach { screen ->
              key(screen.route) {
                val selected = selectedSection == screen
                var showMoveMenu by remember { mutableStateOf(false) }
                var itemHasFocus by remember { mutableStateOf(false) }
                var consumedLongPress by remember { mutableStateOf(false) }
                val canMoveEarlier = order.indexOf(screen.route) > 0
                val canMoveLater = order.indexOf(screen.route) < order.lastIndex
                val scale by animateFloatAsState(if (selected) 1.06f else 1f,
                    animationSpec = NamaMotion.state(), label = "tvRailScale")
                val tint by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = NamaMotion.state(), label = "tvRailTint")
                NavigationRailItem(
                    modifier = (if (selected) Modifier.focusRequester(selectedItemRequester) else Modifier)
                        .onFocusChanged { itemHasFocus = it.hasFocus }
                        .onPreviewKeyEvent { event ->
                            val code = event.nativeKeyEvent.keyCode
                            val isOk = code == android.view.KeyEvent.KEYCODE_DPAD_CENTER ||
                                code == android.view.KeyEvent.KEYCODE_ENTER
                            when {
                                event.type == KeyEventType.KeyDown &&
                                    event.key == towardsContent -> {
                                    onEnterContent()
                                    true
                                }
                                // Round 57: MENU / long-OK opens the
                                // reorder menu; the long-OK repeat
                                // and its KeyUp are consumed so the
                                // section never switches after it.
                                event.type == KeyEventType.KeyUp && isOk &&
                                    consumedLongPress -> {
                                    consumedLongPress = false
                                    true
                                }
                                !itemHasFocus -> false
                                code == android.view.KeyEvent.KEYCODE_MENU -> {
                                    if (event.type == KeyEventType.KeyDown) {
                                        showMoveMenu = true
                                    }
                                    true
                                }
                                isOk && event.type == KeyEventType.KeyDown &&
                                    event.nativeKeyEvent.repeatCount > 0 -> {
                                    consumedLongPress = true
                                    showMoveMenu = true
                                    true
                                }
                                else -> false
                            }
                        }
                        .tvFocusBorder(RoundedCornerShape(16.dp)),
                    selected = selected,
                    onClick = {
                        // Round 60, item 2 (same fix as the phone bar):
                        // read the controller synchronously so a fast
                        // repeat activation can never re-navigate to
                        // the section already showing and flash it.
                        if (navController.currentDestination?.route == screen.route) {
                            onEnterContent()
                        } else {
                            // Round 111: same land-on-root rule
                            // as the phone bar (see AppScreens).
                            AppScreens.navigateToSection(
                                navController, screen.route)
                        }
                    },
                    icon = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(100.dp).scale(scale)) {
                            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                if (selected && !glassStyle) Surface(Modifier.size(44.dp), shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.17f)) {}
                                // Round 59, item 6: Neon selected item
                                // gets the same faint primary disc the
                                // phone bar uses, so the selected state
                                // glows on TV too. Plain Glass keeps no
                                // disc (round 11), DEFAULT as before.
                                if (selected && neonStyle) Surface(Modifier.size(44.dp), shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)) {}
                                // The selected icon sits on a translucent accent disc in
                                // DEFAULT; primary-on-primary loses contrast for dark
                                // palette choices, so the icon is onSurface there. In
                                // glass styles there is no disc and the icon keeps the
                                // primary tint (the `tint` state below).
                                Icon(screen.icon ?: Icons.Default.Movie,
                                    contentDescription = null,
                                    tint = if (selected && !glassStyle) MaterialTheme.colorScheme.onSurface else tint,
                                    modifier = Modifier.size(28.dp))
                                AppDropdownMenu(
                                    expanded = showMoveMenu,
                                    onDismissRequest = { showMoveMenu = false }
                                ) {
                                    if (canMoveEarlier) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(
                                                R.string.playlist_move_earlier)) },
                                            leadingIcon = { MenuActionIcon(MoveEarlierIcon) },
                                            modifier = Modifier.tvDialogInitialFocus()
                                                .tvFocusBorder(),
                                            onClick = {
                                                showMoveMenu = false
                                                BottomBarSettings.updateOrder(
                                                    context,
                                                    FilterPillOrder.move(
                                                        order, screen.route, -1))
                                            }
                                        )
                                    }
                                    if (canMoveLater) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(
                                                R.string.playlist_move_later)) },
                                            leadingIcon = { MenuActionIcon(MoveLaterIcon) },
                                            modifier = (if (canMoveEarlier) Modifier
                                                else Modifier.tvDialogInitialFocus())
                                                .tvFocusBorder(),
                                            onClick = {
                                                showMoveMenu = false
                                                BottomBarSettings.updateOrder(
                                                    context,
                                                    FilterPillOrder.move(
                                                        order, screen.route, 1))
                                            }
                                        )
                                    }
                                }
                            }
                            // Auto-fit (round 100): the five
                            // sections include Downloads; a long
                            // label («علاقه‌مندی‌ها») shrinks just
                            // enough instead of clipping in the
                            // 100dp rail slot.
                            AutoFitSingleLineText(
                                text = stringResource(screen.resourceId),
                                style = TextStyle(fontSize = 14.sp),
                                color = tint,
                                fontWeight = if (selected) FontWeight.Bold
                                    else FontWeight.Medium,
                                minFontSizeSp = 11f,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                                    .padding(horizontal = 2.dp)
                            )
                        }
                    },
                    label = null,
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        indicatorColor = Color.Transparent)
                )
              }
            }
        }
    }
}
