package com.namaplay.app

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import com.namaplay.app.ui.theme.GlassAlertDialog
import com.namaplay.app.ui.theme.NamaMotion
import com.namaplay.app.navigation.LocalSidebarFocusRequester
import com.namaplay.app.navigation.LocalTvFocusRegistry
import com.namaplay.app.navigation.TvFocusRegistry
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import com.namaplay.app.components.LanguageControl
import com.namaplay.app.components.LocalLanguageControl
import com.namaplay.app.components.tvFocusBorder
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.namaplay.app.navigation.AppNavigation
import com.namaplay.app.navigation.AppScreens
import com.namaplay.app.navigation.BottomNavigationBar
import com.namaplay.app.navigation.LocalBottomBarVisible
import com.namaplay.app.navigation.SidebarNavigation
import com.namaplay.app.screens.AppLockGate
import com.namaplay.app.ui.theme.NamaPlayTheme
import com.namaplay.app.ui.theme.LocalVisualStyle
import com.namaplay.app.ui.theme.VisualStyle
import com.namaplay.app.ui.theme.isHazeBlurAvailable
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import com.namaplay.app.ui.theme.LocalThemeModeControl
import com.namaplay.app.ui.theme.ThemeManager
import com.namaplay.app.ui.theme.ThemeModeControl
import com.namaplay.app.ui.theme.ThemeSettings
import com.namaplay.app.ui.theme.next
import com.namaplay.app.utils.BottomBarAutoHide
import com.namaplay.app.utils.HeaderAutoHide
import com.namaplay.app.utils.ProvideHapticFeedback
import com.namaplay.app.utils.LocalHeaderVisible
import com.namaplay.app.utils.rememberHeaderAutoHideController
import com.namaplay.app.utils.CustomBackgroundSettings
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.utils.SystemBars
import com.namaplay.app.utils.rememberBottomBarAutoHideController
import com.namaplay.app.utils.AppLock
import com.namaplay.app.utils.AppUpdateChecker
import com.namaplay.app.utils.AppUpdateStore
import com.namaplay.app.utils.localizeDigits
import com.namaplay.app.utils.AutoCacheClear
import com.namaplay.app.data.model.FontSettings
import com.namaplay.app.data.repository.ServerSwitchEvents
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.downloads.DownloadManager
import com.namaplay.app.downloads.DownloadNotifications
import com.namaplay.app.downloads.DownloadsDeepLink
import com.namaplay.app.notifications.NewEpisodeNotifications
import com.namaplay.app.notifications.SeriesDeepLink
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.flow.collect
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Download
import com.namaplay.app.components.DialogTitle

// FragmentActivity (not plain ComponentActivity): androidx BiometricPrompt
// needs a FragmentActivity host for the app lock (see AppLock).
class MainActivity : FragmentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.namaplay.app.utils.LanguageUtils.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // App lock: cold-start lock (before the first frame) + lock when the
        // whole app returns from the background (ProcessLifecycleOwner).
        AppLock.registerAppForegroundObserver(this)
        // Round 113: opening the app again re-asserts any
        // downloads that kept running behind a panic close /
        // Recents swipe — pump runnable work and re-raise
        // the foreground service if it is down (foreground
        // exemption), so state and notification are live on
        // reopen instead of stopped/paused. No-op when idle.
        DownloadManager.ensureDownloadsKeepRunning(
            this, forceServiceReassert = false
        )
        // Hide in recents: FLAG_SECURE from the persisted setting.
        AppLock.applyHideInRecents(this)
        // Set default orientation to portrait for mobile/tablet
        // For TV, we don't set orientation as it's typically fixed
        if (!DeviceUtils.isTv(this)) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }

        // Only use edge-to-edge on supported versions.
        // Round 53, item 1: the navigation bar is colourless — a
        // transparent style here (instead of the default translucent
        // scrim) so no coloured strip flashes before NamaPlayTheme's
        // SideEffect paints the bars; the theme keeps it transparent
        // with contrast enforcement off and owns icon contrast.
        // The status-bar style stays the enableEdgeToEdge default;
        // the theme paints it with the resolved background (round 39).
        // Round 54, item 1: Jason's A26 still showed a coloured strip.
        // One cause is hiding inside SystemBarStyle.auto(): in
        // activity 1.10.1 auto() carries nightMode == 0, and
        // enableEdgeToEdge's API-29+ setup translates that into
        // setNavigationBarContrastEnforced(true) — the system then
        // paints its own translucent scrim behind the 3-button bar no
        // matter how transparent the bar colour is. The theme's
        // SideEffect switched it back off, but only once composition
        // ran; it is now forced off (and the colour forced
        // transparent) right here, before the first frame, and
        // SystemBars.apply re-asserts both on resume/focus/route.
        // The other cause — content stopping above the bar — is fixed
        // at the Scaffold below.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            enableEdgeToEdge(
                navigationBarStyle = SystemBarStyle.auto(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT
                )
            )
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
        }
        // Round 53, item 2: hide status + navigation bar if the user
        // opted in (default OFF; no-op on TV — see SystemBars). Applied
        // before setContent so a cold start is immersive from frame one.
        SystemBars.apply(this)

        // Round 48 (item 5): keep the new-episode periodic check in
        // sync with the followed list, and route a notification tap
        // to its series (consumed in MainScreen after splash).
        NewEpisodeNotifications.syncSchedule(this)
        // Round 55 (item 6): keep the daily auto-cache-clear check in
        // sync with its setting (default ON, so the schedule exists
        // after an update without opening Settings).
        AutoCacheClear.syncSchedule(this)
        // Round 110: consume the tap extras from the intent
        // itself, not only from the deep-link state. The
        // launch intent survives activity recreation (config
        // change, process-death restore), so leaving the
        // extras in place re-opened the series / Downloads
        // on every recreation long after the tap.
        SeriesDeepLink.request(
            intent?.getIntExtra(NewEpisodeNotifications.EXTRA_OPEN_SERIES_ID, 0) ?: 0
        )
        intent?.removeExtra(NewEpisodeNotifications.EXTRA_OPEN_SERIES_ID)
        // Round 104: a download-notification tap opens Downloads
        // (consumed in MainScreen after splash, like the series
        // deep link above).
        if (intent?.getBooleanExtra(
                DownloadNotifications.EXTRA_OPEN_DOWNLOADS, false
            ) == true
        ) {
            DownloadsDeepLink.request()
        }
        intent?.removeExtra(DownloadNotifications.EXTRA_OPEN_DOWNLOADS)

        setContent {
            // Round 111: one haptic gate for the whole tree
            // (Settings -> Advanced toggle, default on).
            ProvideHapticFeedback {
                MainApp(lockHost = this)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Round 53, item 2: re-apply the hide-system-bars setting —
        // returning from the player (which hides bars in its own
        // window) or from the background must restore this window's
        // bars to the setting, whichever way it is set.
        SystemBars.apply(this)
        // Auto-show the system unlock prompt if the app lock engaged
        // (cold start or return from background). Safe point for the
        // BiometricPrompt fragment transaction; only fires once per lock.
        AppLock.promptIfLocked(this)
        // Round 79, item 3: auto-cache enforcement on every return
        // to the foreground (reopening from recents is onResume
        // with the process alive — the old onCreate-only check
        // never ran then, so an over-limit cache stayed over),
        // plus a once-a-minute re-measure while foreground, since
        // browsing posters is what pushes a small limit over.
        AutoCacheClear.onAppForeground(this)
        AutoCacheClear.startForegroundChecks(this)
    }

    override fun onPause() {
        super.onPause()
        // Round 79, item 3: no cache measuring in the background;
        // the WorkManager periodic is the background backstop.
        AutoCacheClear.stopForegroundChecks()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Round 53, item 2: dialogs, the keyboard and system UI can
        // temporarily reveal the bars; when this window regains focus,
        // put them back the way the setting says.
        if (hasFocus) SystemBars.apply(this)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Round 48 (item 5): notification tap while the app is running.
        SeriesDeepLink.request(
            intent.getIntExtra(NewEpisodeNotifications.EXTRA_OPEN_SERIES_ID, 0)
        )
        intent.removeExtra(NewEpisodeNotifications.EXTRA_OPEN_SERIES_ID)
        if (intent.getBooleanExtra(
                DownloadNotifications.EXTRA_OPEN_DOWNLOADS, false
            )
        ) {
            DownloadsDeepLink.request()
        }
        intent.removeExtra(DownloadNotifications.EXTRA_OPEN_DOWNLOADS)
    }

    companion object {
        // Update-check intent removed with the update feature.
    }
}

@Composable
fun MainApp(lockHost: FragmentActivity) {
    val themeManager = ThemeManager(androidx.compose.ui.platform.LocalContext.current)
    var themeSettings by remember { mutableStateOf(themeManager.loadThemeSettings()) }
    val context = androidx.compose.ui.platform.LocalContext.current
    var fontSettings by remember { mutableStateOf(StorageUtils.loadFontSettings(context)) }

    LaunchedEffect(context) {
        ServerSwitchEvents.switches.collect { number ->
            Toast.makeText(
                context, context.getString(R.string.switched_to_server, number), Toast.LENGTH_SHORT
            ).show()
        }
    }

    // Save theme settings when they change
    LaunchedEffect(themeSettings) {
        themeManager.saveThemeSettings(themeSettings)
    }

    // Round 60, item 5 — language switches in place, no recreate.
    // The header language button used to toggle the pref and
    // recreate() the activity: the whole composition (lists, images,
    // scroll) was torn down and rebuilt behind a blank window frame
    // — the flash/hitch Jason reported. Now MainApp owns the
    // language as state (like themeSettings above): toggling saves
    // the pref, applies the locale to the activity resources BEFORE
    // the state change recomposes anything (so stringResource reads
    // the new language on the first pass), then provides the new
    // LocalConfiguration + layout direction. LocalContext stays the
    // activity itself, so every `as? Activity` cast and
    // startActivity call keeps working exactly as before; the
    // composition tree, nav stack and scroll positions survive.
    // attachBaseContext still wraps the saved language on cold
    // start, and the Settings screen's language button toggles
    // through this same control (round 84, item 2 — its old
    // recreate path made the bottom bar jump once), so all
    // three stay consistent.
    var language by remember { mutableStateOf(LanguageUtils.getSavedLanguage(context)) }
    // Derived from the SYSTEM configuration (not a snapshot) so a
    // rotation / resize / font-scale change — this activity handles
    // configChanges without recreating — still reaches every
    // LocalConfiguration reader with the app locale applied on top.
    val systemConfiguration = LocalConfiguration.current
    val languageConfiguration = remember(systemConfiguration, language) {
        val locale = Locale(language)
        Configuration(systemConfiguration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
    }
    CompositionLocalProvider(
        LocalConfiguration provides languageConfiguration,
        LocalLayoutDirection provides
            if (language == LanguageUtils.LANGUAGE_FARSI) LayoutDirection.Rtl
            else LayoutDirection.Ltr,
        LocalLanguageControl provides LanguageControl(language) {
            val next = LanguageUtils.toggleLanguage(context)
            val locale = Locale(next)
            Locale.setDefault(locale)
            val config = Configuration(context.resources.configuration).apply {
                setLocale(locale)
                setLayoutDirection(locale)
            }
            @Suppress("DEPRECATION")
            context.resources.updateConfiguration(
                config, context.resources.displayMetrics)
            language = next
        }
    ) {
    // Subscribe this scope to the configuration so the theme and
    // every string below re-read on a language change even where a
    // composable only reads prefs (getSavedLanguage) directly.
    LocalConfiguration.current
    NamaPlayTheme(themeSettings, fontSettings) {
        // Round 57, item 9: the header theme button cycles the mode
        // through this control — the same themeSettings state (and
        // ThemeManager save) ThemeSettingsScreen drives via
        // onThemeSettingsChanged, so header, applied theme and Theme
        // settings stay in sync both ways and the change recomposes
        // in place instead of recreating the activity.
        CompositionLocalProvider(
            LocalThemeModeControl provides ThemeModeControl(themeSettings.themeMode) {
                val updated = themeSettings.copy(themeMode = themeSettings.themeMode.next())
                themeSettings = updated
                themeManager.saveThemeSettings(updated)
            }
        ) {
            // App lock overlay covers the whole app (including splash) while locked.
            AppLockGate(activity = lockHost) {
                // Round 64: NO appearance-change overlay. Rounds
                // 60–63 melted the previous background over the
                // already-recoloured UI (peak alpha 0.6) on a theme
                // change; with a blue-teal background that frame
                // read as the whole screen flashing blue for a
                // moment (Jason). Theme and language now recolour /
                // mirror instantly and cleanly in one recomposition
                // — backdrop, content and system bars all read the
                // same colorScheme in the same frame, so nothing
                // lags or washes — and the header glyph morph
                // (SettingsIconButton) is the tap feedback. Do not
                // re-add a coloured wash here. Colour/style picks
                // in Settings likewise update live via
                // themeSettings, as before.
                MainScreen(
                    onThemeSettingsChanged = { themeSettings = it },
                    onFontSettingsChanged = { fontSettings = it }
                )
            }
        }
    }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    onThemeSettingsChanged: (ThemeSettings) -> Unit = {},
    onFontSettingsChanged: (FontSettings) -> Unit = {}
) {
    val navController = rememberNavController()
    val context = androidx.compose.ui.platform.LocalContext.current
    // Round 66, item 1: no StorageUtils.loadFontSettings() here —
    // it was an unused value re-read from prefs on EVERY
    // MainScreen recomposition, including every section switch,
    // adding to the destination's first-frame cost. MainApp owns
    // the real fontSettings state.
    val configuration = LocalConfiguration.current
    val isTv = remember(context, configuration) { DeviceUtils.isTv(context) }
    val tvFocusRegistry = remember { TvFocusRegistry() }
    val sidebarFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val direction = LocalLayoutDirection.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var showExitDialog by remember { mutableStateOf(false) }
    var exitDialogOpened by remember { mutableStateOf(false) }

    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route

    // Round 48 (item 5): open the series a new-episode notification
    // pointed at, once past splash (its timeout pop would otherwise
    // remove the details page again).
    val pendingSeriesId by SeriesDeepLink.pendingSeriesId.collectAsState()

    // Round 85, item 4: one-time new-release notice. The check
    // runs once per cold start (throttled inside AppUpdateChecker
    // to 12h, phone only, silent on failure, and a no-op until
    // Jason's GitHub repo constant is filled in). A newer release
    // queues exactly one notice per version; the dialog below
    // waits until past splash, and its confirm tap opens
    // Settings -> Advanced -> About.
    val pendingUpdateNotice by AppUpdateStore.pendingNoticeVersion
    LaunchedEffect(Unit) {
        if (!isTv) AppUpdateChecker.checkOnStart(context)
    }
    LaunchedEffect(pendingSeriesId, currentRoute) {
        val target = pendingSeriesId ?: return@LaunchedEffect
        if (currentRoute == null || currentRoute == AppScreens.Splash.route) {
            return@LaunchedEffect
        }
        if (currentRoute != AppScreens.SingleSeries.route ||
            navController.currentBackStackEntry?.arguments
                ?.getString("seriesId")?.toIntOrNull() != target
        ) {
            // Consume only after navigation succeeds: consuming first
            // lost the deep link entirely if navigate() threw.
            try {
                navController.navigate("single_series/$target") {
                    launchSingleTop = true
                }
            } catch (_: Exception) {
                return@LaunchedEffect
            }
        }
        SeriesDeepLink.consume()
    }
    // Round 104: download-notification tap -> Downloads tab,
    // with the bottom bar's own tab-navigation shape (pop to
    // the startup section saving state, restore Downloads'
    // saved stack — Downloads itself when it is first in the
    // user's order, landing on its root).
    val pendingOpenDownloads by
        DownloadsDeepLink.pendingOpenDownloads.collectAsState()
    LaunchedEffect(pendingOpenDownloads, currentRoute) {
        if (!pendingOpenDownloads) return@LaunchedEffect
        if (currentRoute == null || currentRoute == AppScreens.Splash.route) {
            return@LaunchedEffect
        }
        if (currentRoute != AppScreens.Downloads.route) {
            try {
                // Round 121: same section navigation as a tab
                // tap — from a detail sub-route the raw
                // save/restore navigate saved the whole
                // sub-stack under its section, and later taps
                // on that section restored the detail page
                // instead of opening the section.
                AppScreens.navigateToSection(
                    navController, AppScreens.Downloads.route
                )
            } catch (_: Exception) {
                return@LaunchedEffect
            }
        }
        DownloadsDeepLink.consume()
    }
    val entryId = currentBackStackEntry?.id

    // Wait for the destination's real controls to attach before restoring its last focused item.
    LaunchedEffect(entryId, isTv) {
        if (isTv) repeat(4) {
            withFrameNanos { }
            if (tvFocusRegistry.restore(entryId)) return@LaunchedEffect
        }
    }
    DisposableEffect(lifecycleOwner, entryId, isTv) {
        val observer = LifecycleEventObserver { _, event ->
            if (isTv && event == Lifecycle.Event.ON_RESUME) scope.launch {
                withFrameNanos { }
                tvFocusRegistry.restore(entryId) // Returning from the separate player activity.
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    BackHandler(enabled = isTv && !showExitDialog &&
        entryId != null && currentRoute != AppScreens.Splash.route &&
        navController.previousBackStackEntry == null) { showExitDialog = true }
    BackHandler(enabled = isTv && showExitDialog) { showExitDialog = false }
    LaunchedEffect(showExitDialog) {
        if (showExitDialog) exitDialogOpened = true
        else if (exitDialogOpened && isTv) {
            exitDialogOpened = false
            withFrameNanos { }
            tvFocusRegistry.restore(entryId)
        }
    }

    // Round 66: the current screen is resolved through
    // AppScreens.forRoute — the hand-written when-block that lived
    // here fell back to Home for every route it forgot (search,
    // the full lists, genre results, followed series), which is
    // how the bar's visibility/selection drifted from what the
    // screens declare. Unknown routes resolve to null (no bar).
    val currentScreen = AppScreens.forRoute(currentRoute)

    // Round 39, Bug 1 — the system bars are owned solely by NamaPlayTheme
    // (Theme.kt SideEffect), driven by the resolved dark/light state. The
    // Accompanist writer that lived here is removed: it set both bars
    // transparent with dark icons whenever themeMode != DARK, so in SYSTEM
    // mode on a dark phone the status icons were dark-on-dark, and the
    // transparent nav bar showed the Light parent theme's white window
    // background as a white strip. Nothing here replaces it.
    // Round 53: bar *colour* is still the theme's (status = resolved
    // background, navigation = transparent/colourless, item 1); bar
    // *visibility* is the opt-in hide-system-bars setting (item 2),
    // applied here the moment it flips — including from the Settings
    // toggle on this very screen and from a backup import — and on
    // every route change, so immersive mode can never be left behind
    // by navigation. Turning it off shows both bars immediately.
    // No-op on TV (SystemBars.apply gates on DeviceUtils.isTv).
    val hideSystemBars by SystemBars.hidden
    LaunchedEffect(hideSystemBars, currentRoute) {
        (context as? android.app.Activity)?.let { SystemBars.apply(it) }
    }

    // Round 22 — no Scaffold bottomBar slot any more: the Telegram-style
    // floating pill is overlaid on the content in the mobile branch
    // below, so lists scroll underneath it. The Scaffold still provides
    // the status-bar inset via innerPadding.
    //
    // Round 54, item 1 — the navigation-bar inset is deliberately NOT
    // in innerPadding any more. Round 53 made the bar transparent, but
    // the Scaffold's default contentWindowInsets (the full systemBars)
    // still clipped every screen's viewport at the bar's top edge, so
    // the only thing behind the transparent bar was the flat Scaffold
    // container / backdrop bottom edge — pixel-identical to the old
    // painted strip, which is exactly what Jason reported on his A26
    // («نوار ناوبری هنوز بدون رنگ نمیشه»). Content now draws behind
    // the bar like the home-screen wallpaper behind its buttons:
    // posters and lists scroll underneath it, and the inset lives
    // where it belongs — inside each screen's scrolling content as
    // bottom clearance (bottomBarClearance() = navigation-bar inset +
    // pill clearance while the pill is shown), so the last item still
    // scrolls fully clear of the system buttons and the pill. The
    // pill itself keeps its own navigationBarsPadding(). Top (status
    // bar) and horizontal (landscape side bar / cutout) insets stay in
    // innerPadding exactly as before.
    //
    // Round 23 — the footer band is gone: round 22 added
    // FloatingNavBarClearance as bottom padding on the content viewport
    // here, so content ended exactly at the pill's top edge and the
    // bottom 70dp+ of every bar screen was a permanent empty dark strip
    // with the pill sitting in it (screenshot 55754: the pill surrounded
    // by a dark footer). The viewport now runs to the screen edge
    // (innerPadding only) and the pill floats directly over scrolling
    // content. The 70dp clearance is NOT dropped — it moved inside the
    // scrolling content: bar screens add it to their own list's bottom
    // content padding via bottomBarClearance(), gated on
    // LocalBottomBarVisible (provided below), so the last item still
    // scrolls fully clear of the pill while content flows underneath it.
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        // Round 75, item 6: with a custom background image on, the
        // container must not paint over it in DEFAULT either (the
        // image + dim layer is drawn by NamaPlayTheme behind this).
        containerColor = if (LocalVisualStyle.current == VisualStyle.DEFAULT &&
            !CustomBackgroundSettings.isActive
        ) MaterialTheme.colorScheme.background else Color.Transparent,
        // Round 54, item 1: system-bar insets WITHOUT the bottom edge —
        // see the comment above. Nothing may re-add the navigation-bar
        // inset to the viewport; screens take it as scroll clearance.
        contentWindowInsets = WindowInsets.systemBars.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
        )
    ) { innerPadding ->
        if (isTv) {
            // TV layout with sidebar navigation
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (currentRoute != AppScreens.Splash.route && currentRoute != null) {
                    SidebarNavigation(navController, sidebarFocus,
                        onEnterContent = { tvFocusRegistry.restore(entryId) })
                }

                // Unhandled horizontal keys move through content, then reach the rail at its edge.
                // In RTL the rail is on the right; keep phone key behavior untouched.
                val towardRail = if (direction == LayoutDirection.Ltr) Key.DirectionLeft else Key.DirectionRight
                val focusDirection = if (direction == LayoutDirection.Ltr) FocusDirection.Left else FocusDirection.Right
                Box(
                    modifier = Modifier.weight(1f)
                        .padding(start = 16.dp, end = 24.dp)
                        // Scrolling TV sections own their vertical safe area; detail and
                        // settings screens retain the original inset.
                        .padding(vertical = if (currentRoute in listOf(
                            AppScreens.Home.route, AppScreens.Discover.route,
                            AppScreens.Movies.route, AppScreens.Series.route,
                            AppScreens.Search.route, AppScreens.LiveTv.route,
                            AppScreens.Favorites.route, AppScreens.Country.route
                        )) 0.dp else 24.dp)
                        .onKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown && event.key == towardRail &&
                                currentRoute != null && currentRoute != AppScreens.Splash.route) {
                                if (!focusManager.moveFocus(focusDirection)) {
                                    try { sidebarFocus.requestFocus() } catch (_: IllegalStateException) { /* Focus target not attached yet; ignore. */ }
                                }
                                true
                            } else false
                        }
                ) {
                    CompositionLocalProvider(
                        LocalTvFocusRegistry provides tvFocusRegistry,
                        LocalSidebarFocusRequester provides sidebarFocus
                    ) {
                        AppNavigation(navController, onThemeSettingsChanged, onFontSettingsChanged)
                    }
                }
            }
        } else {
            // Mobile/tablet layout with the floating Telegram-style bottom
            // navigation (round 22). The outer Box is the full screen, so
            // the pill aligns to the screen bottom (it applies its own
            // navigationBarsPadding + margins); the content Box keeps the
            // Scaffold innerPadding (status-bar + horizontal insets only
            // since round 54 — the navigation-bar inset is scroll
            // clearance inside each screen via bottomBarClearance(), so
            // content draws behind the colourless system bar) and
            // NOTHING else — round 23 removed the
            // FloatingNavBarClearance viewport padding that created the
            // footer band (see the Scaffold comment above). The clearance
            // now lives inside each bar screen's scrolling content via
            // bottomBarClearance() / LocalBottomBarVisible, so the last
            // item still scrolls clear of the pill while posters scroll
            // underneath it to the screen edge. Screens without the bar
            // (details, lists, settings pages, splash) read the local's
            // default false and add nothing. TV is untouched (sidebar).
            val showBottomBar = !isTv &&
                currentScreen?.showBottomBar == true
            // Round 43 (E) — real backdrop blur for the floating bottom pill (Haze).
            // One shared HazeState: the content Box below is the haze *source*, the
            // pill in BottomNavigationBar is the *effect*. Gated to glass styles on
            // blur-capable devices (SDK >= 32, non-low-RAM — see isHazeBlurAvailable)
            // and to screens that actually show the bar: with no bar there is no
            // effect, so no source layer is created at all (details / settings /
            // splash pay nothing). TV never reaches this branch (sidebar instead).
            val hazeState = remember { HazeState() }
            // Round 60, item 5: keep the haze source/effect alive
            // through the bar's exit (and the screen transition
            // under it) instead of cutting the blur — and the pill's
            // fill — in the same frame navigation starts. It still
            // turns fully off on bar-less screens once settled, so
            // details/settings pay nothing while reading/scrolling.
            var hazeGrace by remember { mutableStateOf(showBottomBar) }
            LaunchedEffect(showBottomBar) {
                if (showBottomBar) hazeGrace = true
                else {
                    delay(NamaMotion.Screen.toLong())
                    hazeGrace = false
                }
            }
            val hazeOn = (showBottomBar || hazeGrace) &&
                LocalVisualStyle.current != VisualStyle.DEFAULT &&
                isHazeBlurAvailable(context)
            // Round 51 (item 5) — hide the pill while scrolling down,
            // opt-in from Settings, default OFF. While off, no
            // nested-scroll connection is attached and the pill below is
            // pinned visible: behaviour is pixel-identical to before.
            // While on, ONE observe-only connection on the content Box
            // sees every vertical scroll delta from the bar screens
            // (Home / Discover incl. its embedded lists / Favourites /
            // Settings) — see BottomBarAutoHide.kt. Content padding is
            // untouched either way (the pill overlays; clearance lives
            // inside the scrolling content), so nothing jumps.
            remember(context) { BottomBarAutoHide.ensureLoaded(context) }
            val hideBottomBarOnScroll by BottomBarAutoHide.enabled
            val bottomBarAutoHide =
                rememberBottomBarAutoHideController(hideBottomBarOnScroll)
            // Switching tabs (or any route change) always brings the
            // pill back — it can never be left hidden on a fresh screen.
            LaunchedEffect(currentRoute) { bottomBarAutoHide.show() }
            remember(context) { HeaderAutoHide.ensureLoaded(context) }
            val hideHeaderOnScroll by HeaderAutoHide.enabled
            val headerAutoHide = rememberHeaderAutoHideController(hideHeaderOnScroll)
            LaunchedEffect(currentRoute) { headerAutoHide.show() }
            Box(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)
                    .then(if (hazeOn) Modifier.haze(hazeState) else Modifier)
                    .then(
                        if (hideBottomBarOnScroll && showBottomBar)
                            Modifier.nestedScroll(bottomBarAutoHide.connection)
                        else Modifier
                    )
                    .then(
                        if (hideHeaderOnScroll && showBottomBar)
                            Modifier.nestedScroll(headerAutoHide.connection)
                        else Modifier
                    )) {
                    // Pass theme settings and font settings callback to navigation
                    CompositionLocalProvider(LocalBottomBarVisible provides showBottomBar, LocalHeaderVisible provides (!hideHeaderOnScroll || headerAutoHide.visible)) {
                        AppNavigation(navController, onThemeSettingsChanged, onFontSettingsChanged)
                    }
                }
                // Round 51 (item 5): slide + fade the glass pill out
                // below the screen edge while scrolling down (only
                // when the opt-in setting is on). Round 60, item 5:
                // the AnimatedVisibility is ALWAYS composed and
                // showBottomBar is part of `visible` — before, an
                // `if (showBottomBar)` around it meant leaving for a
                // detail page cut the bar out instantly (exit never
                // ran) while returning slid it back in, an asymmetric
                // pop on every card tap. Now both directions animate
                // on the same tokens. Hidden (after exit) means not
                // composed: no invisible tap target, no semantics.
                AnimatedVisibility(
                        visible = showBottomBar &&
                            (!hideBottomBarOnScroll || bottomBarAutoHide.visible),
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                        // Round 62: opaque slide only — the pill
                        // travels below the edge solid, no fade
                        // ghosting over the content it leaves.
                        // Round 63: both directions on barSpring
                        // (ζ 0.95 / k 800), so hide-on-scroll
                        // reversals retarget with velocity instead
                        // of restarting a tween.
                        enter = slideInVertically(NamaMotion.barSpring()) { it },
                        exit = slideOutVertically(NamaMotion.barSpring()) { it }
                ) {
                    BottomNavigationBar(navController,
                        hazeState = if (hazeOn) hazeState else null)
                }
            }
        }
    }
    if (isTv && showExitDialog) {
        val cancelFocus = remember { FocusRequester() }
        LaunchedEffect(showExitDialog) {
            withFrameNanos { }
            try { cancelFocus.requestFocus() } catch (_: IllegalStateException) { /* Focus target not attached yet; ignore. */ }
        }
        GlassAlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { DialogTitle(stringResource(R.string.tv_exit_title),
                Icons.AutoMirrored.Filled.Logout) },
            text = { Text(stringResource(R.string.tv_exit_message)) },
            confirmButton = {
                TextButton(onClick = { (context as? ComponentActivity)?.finish() },
                    modifier = Modifier.tvFocusBorder(CircleShape)) {
                    Text(stringResource(R.string.tv_exit_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false },
                    modifier = Modifier.focusRequester(cancelFocus).tvFocusBorder(CircleShape)) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
    // Round 85, item 4: the one-time update notice (see the
    // check above). Dismissing is final for this version — it
    // was marked notified when queued — and View update lands
    // in Settings with Advanced + About expanded.
    val noticeVersion = pendingUpdateNotice
    if (!isTv && noticeVersion != null &&
        currentRoute != null && currentRoute != AppScreens.Splash.route
    ) {
        val language = LanguageUtils.getSavedLanguage(context)
        GlassAlertDialog(
            onDismissRequest = { AppUpdateStore.dismissNotice() },
            title = {
                DialogTitle(
                    stringResource(R.string.update_notice_title),
                    Icons.Default.Download
                )
            },
            text = {
                Text(
                    stringResource(
                        R.string.update_notice_text,
                        noticeVersion.localizeDigits(language)
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    AppUpdateStore.dismissNotice()
                    AppUpdateStore.aboutOpenRequested.value = true
                    if (currentRoute != AppScreens.Settings.route) {
                        try {
                            // Section navigation, not a plain
                            // push: Settings may be the startup
                            // section or already sit in the
                            // stack, and a stacked duplicate
                            // section could later be saved and
                            // restored onto the wrong section
                            // (the Downloads deep-link rule).
                            AppScreens.navigateToSection(
                                navController,
                                AppScreens.Settings.route
                            )
                        } catch (_: Exception) {
                            // Already there or mid-transition; the
                            // About request stays queued for the
                            // next Settings entry.
                        }
                    }
                }) {
                    Text(
                        stringResource(
                            R.string.update_notice_view_button
                        )
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { AppUpdateStore.dismissNotice() }
                ) {
                    Text(
                        stringResource(
                            R.string.update_notice_later_button
                        )
                    )
                }
            }
        )
    }
}

@Preview(showBackground = true)
@Composable
fun MainScreenPreview() {
    val themeManager = ThemeManager(androidx.compose.ui.platform.LocalContext.current)
    val themeSettings = themeManager.loadThemeSettings()
    
    NamaPlayTheme(themeSettings) {
        MainScreen()
    }
}