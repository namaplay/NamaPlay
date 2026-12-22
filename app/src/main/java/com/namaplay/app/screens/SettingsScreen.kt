@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.namaplay.app.screens

import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.fragment.app.FragmentActivity
import com.namaplay.app.ui.theme.GlassAlertDialog as AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.navigation.NavController
import androidx.lifecycle.viewmodel.compose.viewModel
import com.namaplay.app.R
import com.namaplay.app.BuildConfig
import com.namaplay.app.components.SettingsCardHeader
import com.namaplay.app.components.SettingsCardShape
import com.namaplay.app.components.SettingsChoiceChip
import com.namaplay.app.components.SettingsGroupCard
import com.namaplay.app.components.SettingsNavigationCard
import com.namaplay.app.components.SettingsSubSectionLabel
import com.namaplay.app.components.SettingsToggleCard
import com.namaplay.app.components.SettingsToggleRow
import com.namaplay.app.components.LocalLanguageControl
import com.namaplay.app.components.ThemeModeIconButton
import com.namaplay.app.components.headerIconButtonSpacing
import com.namaplay.app.components.tvBringIntoViewOnFocus
import com.namaplay.app.components.settingsFocusBorder
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.ui.theme.GlassCard as Card
import com.namaplay.app.ui.theme.chromePillColor
import com.namaplay.app.ui.theme.glassFill
import com.namaplay.app.data.model.AppFont
import com.namaplay.app.data.model.EnglishFontType
import com.namaplay.app.data.model.FontSettings
import com.namaplay.app.data.model.FontType
import com.namaplay.app.data.model.SubtitleSettings
import com.namaplay.app.data.model.VideoPlayerSettings
import com.namaplay.app.navigation.AppScreens
import com.namaplay.app.notifications.FollowedSeriesStore
import com.namaplay.app.navigation.bottomBarClearance
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.navigation.tvDialogInitialFocus
import com.namaplay.app.ui.settings.ServerSettingsViewModel
import com.namaplay.app.ui.theme.ThemeManager
import com.namaplay.app.ui.theme.LocalThemeModeControl
import com.namaplay.app.ui.theme.sectionRiseCounter
import com.namaplay.app.ui.theme.ThemeMode
import com.namaplay.app.ui.theme.ThemeSettings
import com.namaplay.app.ui.theme.VisualStyle
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.AppDataWipe
import com.namaplay.app.utils.AppFontSize
import com.namaplay.app.utils.AppFontSizeState
import com.namaplay.app.utils.AppLock
import com.namaplay.app.utils.AppUpdateChecker
import com.namaplay.app.utils.AppUpdateConfig
import com.namaplay.app.utils.AppUpdateResult
import com.namaplay.app.utils.AppUpdateStore
import com.namaplay.app.utils.GitHubRelease
import java.io.File
import com.namaplay.app.utils.AutoBackup
import com.namaplay.app.utils.AutoCacheClear
import com.namaplay.app.utils.BackupCrypto
import com.namaplay.app.utils.BackupPasswordRules
import com.namaplay.app.utils.BackupUtils
import com.namaplay.app.utils.BottomBarAutoHide
import com.namaplay.app.utils.HeaderAutoHide
import com.namaplay.app.utils.BottomBarLabelMode
import com.namaplay.app.utils.BottomBarLogic
import com.namaplay.app.utils.BottomBarSettings
import com.namaplay.app.utils.BottomBarShape
import com.namaplay.app.utils.CacheUtils
import com.namaplay.app.utils.CardCountryDisplay
import com.namaplay.app.utils.CardDisplaySettings
import com.namaplay.app.utils.ScrollToTopSettings
import com.namaplay.app.utils.SectionVisibilitySettings
import com.namaplay.app.utils.SettingsDestination
import com.namaplay.app.utils.SettingsSearchIndex
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.PanicButton
import com.namaplay.app.utils.PlayerSettingsUiState
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.utils.SystemBars
import com.namaplay.app.utils.formatDisplayDateTime
import com.namaplay.app.utils.localizeDigits
import com.namaplay.app.utils.rememberAppFontSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ViewCarousel
import com.namaplay.app.components.DialogTitle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Interests
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Recommend
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.Title
import androidx.compose.ui.text.font.FontWeight

/**
 * Settings hub.
 *
 * Every category (Theme / Player+Subtitles / Font) opens as its own
 * full page instead of an inline drop-down, which is far easier to use
 * with an Android TV remote.
 */
@Composable
fun SettingsScreen(
    onThemeSettingsChanged: (ThemeSettings) -> Unit = {},
    onFontSettingsChanged: (FontSettings) -> Unit = {},
    navController: NavController? = null
) {
    val context = LocalContext.current
    val language = LanguageUtils.getSavedLanguage(context)
    val themeManager = remember { ThemeManager(context) }
    val serverViewModel: ServerSettingsViewModel = viewModel()
    val serverSettings by serverViewModel.settings.collectAsState()

    // Search history is opt-in storage; the toggle below reads/writes it directly.
    var searchHistoryEnabled by remember { mutableStateOf(StorageUtils.isSearchHistoryEnabled(context)) }

    // Title language: Persian titles come from the API data itself.
    var persianTitlesEnabled by remember { mutableStateOf(StorageUtils.isPersianTitlesEnabled(context)) }

    // Hide the bottom pill while scrolling down (round 51, item 5):
    // phone only, default OFF. Written through BottomBarAutoHide so the
    // pill over this very screen reacts immediately.
    var hideBottomBarOnScrollEnabled by remember {
        mutableStateOf(StorageUtils.isHideBottomBarOnScrollEnabled(context))
    }
    var hideHeaderOnScrollEnabled by remember {
        mutableStateOf(StorageUtils.isHideHeaderOnScrollEnabled(context))
    }

    // App security: both default OFF (see StorageUtils). App lock only turns
    // on when the phone itself has a usable lock; otherwise the dialog below
    // explains that a device lock must be set first.
    var appLockEnabled by remember { mutableStateOf(StorageUtils.isAppLockEnabled(context)) }
    var hideInRecentsEnabled by remember { mutableStateOf(StorageUtils.isHideInRecentsEnabled(context)) }
    // Panic button in the player (round 8, item 5): default ON (see PanicButton).
    var panicButtonEnabled by remember { mutableStateOf(PanicButton.isPanicButtonEnabled(context)) }

    // Automatic cache clearing (round 55, item 6; custom amount
    // round 56, item 2): default ON at 500 MB (see AutoCacheClear).
    // Written through AutoCacheClear so the daily background
    // schedule follows the toggle immediately.
    var autoCacheClearEnabled by remember { mutableStateOf(AutoCacheClear.isEnabled(context)) }
    var autoCacheClearChoice by remember { mutableStateOf(AutoCacheClear.choice(context)) }
    var showAutoCacheCustomDialog by remember { mutableStateOf(false) }
    var showNoDeviceLockDialog by remember { mutableStateOf(false) }

    // Re-read the persisted settings on every recomposition of this screen so
    // the summary lines stay correct after returning from a sub-page.
    var refreshKey by remember { mutableStateOf(0) }
    val themeSettings = remember(refreshKey) { themeManager.loadThemeSettings() }
    val subtitleSettings = remember(refreshKey) { StorageUtils.loadSubtitleSettings(context) }
    val videoPlayerSettings = remember(refreshKey) { StorageUtils.loadVideoPlayerSettings(context) }
    val fontSettings = remember(refreshKey) { StorageUtils.loadFontSettings(context) }

    var showResetDialog by remember { mutableStateOf(false) }
    // Round 74, item 2 — erase all app data: two-step confirmation
    // (explain, then a final explicit confirm) so it can never be a
    // single accidental tap. See AppDataWipe.
    var showWipeDataDialog by remember { mutableStateOf(false) }
    var showWipeDataFinalDialog by remember { mutableStateOf(false) }

    // Round 56, item 5 — declutter: rarely-used settings live under
    // a collapsible «پیشرفته»/Advanced section at the bottom of the
    // list (collapsed by default; nothing removed, every card below
    // is the same card as before, just grouped).
    // Round 75, item 5 — audit: the front list keeps only the
    // everyday settings (search, theme/style/colours, player +
    // subtitles, backup; language is the header button); server
    // and the three cache cards moved into Advanced with the
    // rest. Round 76, item 3 — Jason swapped three of them back:
    // font and followed series return to the front list, and
    // card personalisation («شخصی‌سازی کارت‌ها») moves into
    // Advanced. Settings search (round 75, item 2b) still finds
    // every one of them by name in fa/en, expanding Advanced
    // when the card lives there.
    // Round 84, item 3: plain remember (not rememberSaveable), so
    // leaving Settings — another section, or a sub-page — closes
    // Advanced again; it no longer stays open on return. A search
    // result inside Advanced still expands it on arrival below.
    var advancedExpanded by remember { mutableStateOf(false) }

    // Round 75, item 2b — Settings search: transient query (never
    // persisted); while non-blank the list shows matching entries
    // instead of the cards. A tapped main-list result clears the
    // query and parks its item key here; the effect scrolls to it
    // once the full list is composed again (Advanced auto-expanded
    // by the tap when the card lives there).
    var settingsQuery by rememberSaveable { mutableStateOf("") }
    var pendingScrollKey by remember { mutableStateOf<String?>(null) }
    val settingsListState = rememberLazyListState()
    LaunchedEffect(pendingScrollKey, settingsQuery, advancedExpanded) {
        val key = pendingScrollKey ?: return@LaunchedEffect
        if (settingsQuery.isNotBlank()) return@LaunchedEffect
        // Let the restored list (and Advanced, if just expanded)
        // compose before measuring indices.
        repeat(2) { withFrameNanos { } }
        val index = SettingsSearchIndex.itemIndex(
            key, DeviceUtils.isTv(context), advancedExpanded
        )
        if (index >= 0) {
            try {
                settingsListState.animateScrollToItem(index)
            } catch (e: Exception) {
                // A shorter list than expected (TV gating) must
                // never crash Settings; the card is still there.
            }
        }
        pendingScrollKey = null
    }
    var showClearWatchedEpisodesDialog by remember { mutableStateOf(false) }
    var showClearCacheDialog by remember { mutableStateOf(false) }

    // ---------- Backup: export / import (round 37) ----------
    // SAF create/open-document; the file work runs on Dispatchers.IO and
    // the toasts + state updates back on Main (the scope's dispatcher).
    var isBackupBusy by remember { mutableStateOf(false) }
    val backupScope = rememberCoroutineScope()

    // Encrypted backup (round 53, item 6): the password lives only in
    // these in-memory states for the duration of one export/import and
    // is cleared as soon as it is consumed or the dialog is dismissed.
    // It is never persisted (deliberately not rememberSaveable either).
    var showEncryptedExportDialog by remember { mutableStateOf(false) }
    var pendingExportPassword by remember { mutableStateOf<String?>(null) }
    var showEncryptedImportDialog by remember { mutableStateOf(false) }
    var pendingEncryptedImportText by remember { mutableStateOf<String?>(null) }

    // Automatic backup (round 81, item 8): schedule choice + last
    // success, re-read after an import (the file may carry a
    // schedule) and after "Back up now".
    var autoBackupSettings by remember { mutableStateOf(AutoBackup.settings(context)) }
    var autoBackupLastAt by remember { mutableStateOf(AutoBackup.lastSuccessAt(context)) }
    var showAutoBackupCustomDialog by remember { mutableStateOf(false) }
    var showAutoBackupTimeDialog by remember { mutableStateOf(false) }

    // Round 83, item 2 — the Backup card is collapsible like the
    // other Settings group cards (header + chevron always show,
    // collapsed hides only the controls below; every backup /
    // auto-backup control is preserved inside). Round 84, item 3:
    // in-memory only and closed on entry (the round-83 persisted
    // expanded state is gone), so leaving Settings and returning
    // finds it closed again. A search result for backup still
    // expands it on arrival below.
    var backupExpanded by remember { mutableStateOf(false) }

    // Round 85, item 4 — About («درباره») collapsible at the end
    // of Advanced, holding the app version (moved from the
    // round-82 read-only card) and the GitHub update check.
    // Plain remember like Advanced/Backup (round 84, item 3):
    // closed on entry, resets when Settings is left. A settings-
    // search result for About/version/update expands it on
    // arrival, and so does the one-time update-notice tap
    // (AppUpdateStore.aboutOpenRequested, consumed just below).
    var aboutExpanded by remember { mutableStateOf(false) }
    val aboutOpenRequested by AppUpdateStore.aboutOpenRequested
    LaunchedEffect(aboutOpenRequested) {
        if (aboutOpenRequested) {
            AppUpdateStore.aboutOpenRequested.value = false
            advancedExpanded = true
            aboutExpanded = true
            settingsQuery = ""
            pendingScrollKey = "settings-about"
        }
    }

    // Update-check state (round 85, item 4; phone only — the
    // button is hidden on TV like Backup). Every state is the
    // real outcome of AppUpdateChecker: not-configured until
    // Jason's GitHub repo constant is filled in, never a fake
    // update. The downloaded APK path survives the unknown-
    // sources permission trip so Install can be tapped again.
    var updateChecking by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<AppUpdateResult?>(null) }
    var updateDownloading by remember { mutableStateOf(false) }
    var updateDownloadPercent by remember { mutableStateOf<Int?>(null) }
    var downloadedApkPath by remember { mutableStateOf<String?>(null) }
    var updateDownloadFailed by remember { mutableStateOf(false) }
    var updateInstallFailed by remember { mutableStateOf(false) }
    var showInstallPermissionDialog by remember { mutableStateOf(false) }
    val updateScope = rememberCoroutineScope()

    fun installDownloadedApk() {
        val path = downloadedApkPath ?: return
        updateInstallFailed = false
        if (!AppUpdateChecker.canInstallPackages(context)) {
            // Android 8+ per-app grant missing: explain, then
            // send the user to the system screen; the file is
            // kept and Install works on return.
            showInstallPermissionDialog = true
            return
        }
        if (!AppUpdateChecker.launchInstall(context, File(path))) {
            updateInstallFailed = true
        }
    }

    fun downloadAndInstall(release: GitHubRelease) {
        if (updateDownloading) return
        updateScope.launch {
            updateDownloading = true
            updateDownloadFailed = false
            updateInstallFailed = false
            updateDownloadPercent = null
            val file = AppUpdateChecker.downloadApk(context, release) { percent ->
                updateDownloadPercent = percent.takeIf { it >= 0 }
            }
            updateDownloading = false
            if (file == null) {
                updateDownloadFailed = true
            } else {
                downloadedApkPath = file.absolutePath
                installDownloadedApk()
            }
        }
    }

    fun checkForUpdate() {
        if (updateChecking || updateDownloading) return
        updateScope.launch {
            updateChecking = true
            updateDownloadFailed = false
            updateInstallFailed = false
            // A fresh check may name a newer release than the
            // file downloaded earlier; never install the stale one.
            downloadedApkPath = null
            updateResult = AppUpdateChecker.check(context)
            updateChecking = false
        }
    }

    // Round 84, item 3: the singleton-backed collapsible cards
    // (card personalisation, bottom bar, section visibility, all
    // inside Advanced) reset to closed when Settings leaves the
    // composition — switching section or opening a sub-page.
    // Advanced and Backup above are plain remember, so they reset
    // by disposal themselves.
    DisposableEffect(Unit) {
        onDispose {
            CardDisplaySettings.resetSettingsCardExpanded()
            BottomBarSettings.resetSettingsCardExpanded()
            SectionVisibilitySettings.resetSettingsCardExpanded()
        }
    }

    fun applyImportedToggles() {
        // The toggle rows below read their `remember` state, not the
        // persisted value, so re-read them after a restore or they show
        // the pre-import choice until the screen is re-entered.
        searchHistoryEnabled = StorageUtils.isSearchHistoryEnabled(context)
        persianTitlesEnabled = StorageUtils.isPersianTitlesEnabled(context)
        hideBottomBarOnScrollEnabled = StorageUtils.isHideBottomBarOnScrollEnabled(context)
        hideHeaderOnScrollEnabled = StorageUtils.isHideHeaderOnScrollEnabled(context)
        appLockEnabled = StorageUtils.isAppLockEnabled(context)
        hideInRecentsEnabled = StorageUtils.isHideInRecentsEnabled(context)
        // Round 93 audit: an imported hide-in-recents choice must
        // reach this window now, not only at the next cold start.
        (context as? android.app.Activity)?.let { AppLock.applyHideInRecents(it) }
        panicButtonEnabled = PanicButton.isPanicButtonEnabled(context)
        autoCacheClearEnabled = AutoCacheClear.isEnabled(context)
        autoCacheClearChoice = AutoCacheClear.choice(context)
        autoBackupSettings = AutoBackup.settings(context)
        autoBackupLastAt = AutoBackup.lastSuccessAt(context)
    }

    fun showImportResult(result: BackupUtils.BackupImportResult) {
        when (result) {
            is BackupUtils.BackupImportResult.Success -> {
                result.restoredTheme?.let { onThemeSettingsChanged(it) }
                result.restoredFont?.let { onFontSettingsChanged(it) }
                applyImportedToggles()
                refreshKey++
                Toast.makeText(
                    context,
                    context.getString(
                        R.string.backup_import_success, result.counts.totalAdded
                    ),
                    Toast.LENGTH_SHORT
                ).show()
                // Round 55 (Worker F): the backup restored a different
                // app language (already saved by BackupUtils). Recreate
                // so every string re-resolves in it and every other
                // restored setting is re-read from prefs (the language
                // toggle above switches in place since round 84, but a
                // restore changes far more than the language). Null
                // (old backup without the field, or same language)
                // leaves the UI as-is.
                if (result.restoredLanguage != null) {
                    (context as? android.app.Activity)?.recreate()
                }
            }
            is BackupUtils.BackupImportResult.Failure -> {
                Toast.makeText(
                    context, context.getString(result.messageRes), Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    // The one existing import path: plain files come here directly, an
    // encrypted file comes here with its decrypted JSON, so validation,
    // merging and settings overwrite are identical either way.
    fun importPlainText(text: String) {
        backupScope.launch {
            isBackupBusy = true
            val result = try {
                withContext(Dispatchers.IO) { BackupUtils.importBackupJson(context, text) }
            } catch (e: Exception) {
                Log.e("SettingsScreen", "Backup import failed", e)
                BackupUtils.BackupImportResult.Failure(R.string.backup_import_failed)
            }
            isBackupBusy = false
            showImportResult(result)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        backupScope.launch {
            isBackupBusy = true
            val ok = try {
                val json = withContext(Dispatchers.IO) { BackupUtils.buildBackupJson(context) }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } != null
                }
            } catch (e: Exception) {
                Log.e("SettingsScreen", "Backup export failed", e)
                false
            }
            isBackupBusy = false
            Toast.makeText(
                context,
                context.getString(
                    if (ok) R.string.backup_export_success else R.string.backup_export_failed
                ),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // Encrypted export: the password dialog runs first (so cancelling
    // it leaves no empty file behind), then this SAF launcher writes
    // the encrypted envelope. The pending password is consumed and
    // cleared here whatever happens, including a cancelled picker.
    val encryptedExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val password = pendingExportPassword
        pendingExportPassword = null
        if (uri == null) return@rememberLauncherForActivityResult
        if (password == null) {
            // Process was recreated while the picker was open and the
            // in-memory password is gone; say so instead of silently
            // leaving the empty file the picker created.
            Toast.makeText(
                context,
                context.getString(R.string.backup_export_failed),
                Toast.LENGTH_SHORT
            ).show()
            return@rememberLauncherForActivityResult
        }
        backupScope.launch {
            isBackupBusy = true
            val ok = try {
                val envelope = withContext(Dispatchers.IO) {
                    BackupUtils.buildEncryptedBackupJson(context, password)
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                        out.write(envelope.toByteArray(Charsets.UTF_8))
                    } != null
                }
            } catch (e: Exception) {
                Log.e("SettingsScreen", "Encrypted backup export failed", e)
                false
            }
            isBackupBusy = false
            Toast.makeText(
                context,
                context.getString(
                    if (ok) R.string.backup_export_success else R.string.backup_export_failed
                ),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        backupScope.launch {
            isBackupBusy = true
            val text = try {
                withContext(Dispatchers.IO) {
                    // Bounded read (round 81, item 9): a huge
                    // wrong file fails cleanly instead of OOM.
                    context.contentResolver.openInputStream(uri)
                        ?.use { BackupUtils.readBackupTextBounded(it) }
                }
            } catch (e: Exception) {
                Log.e("SettingsScreen", "Backup import failed", e)
                null
            }
            // Encrypted files stop here and ask for the password first;
            // nothing is imported until decryption succeeds. Plain
            // files go straight to the existing import path as before.
            val encrypted = text != null && withContext(Dispatchers.IO) {
                BackupUtils.isEncryptedBackup(text)
            }
            isBackupBusy = false
            when {
                text == null -> showImportResult(
                    BackupUtils.BackupImportResult.Failure(R.string.backup_import_failed)
                )
                encrypted -> {
                    pendingEncryptedImportText = text
                    showEncryptedImportDialog = true
                }
                else -> importPlainText(text)
            }
        }
    }

    // App cache size (images + temp files); re-read with refreshKey like the
    // other summaries, and updated again right after a clear.
    var cacheSizeBytes by remember(refreshKey) {
        mutableStateOf(CacheUtils.getCacheSizeBytes(context))
    }

    fun clearCache() {
        try {
            if (CacheUtils.clearCache(context)) {
                Toast.makeText(context, context.getString(R.string.cache_cleared), Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, context.getString(R.string.error_clearing_cache), Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Log.e("SettingsScreen", "Error clearing cache", e)
            Toast.makeText(context, context.getString(R.string.error_clearing_cache), Toast.LENGTH_SHORT).show()
        }
        cacheSizeBytes = CacheUtils.getCacheSizeBytes(context)
    }

    // Round 79, item 3: opening Settings enforces the auto-cache
    // limit at once and then re-reads the size, so the card can
    // never sit showing "10.4 MB" over a 5 MB limit (the size was
    // a stale remember value a background clear never refreshed,
    // and no check ran while the process stayed alive). The same
    // refresh runs after the toggle / a threshold chip / a custom
    // amount, so lowering the limit visibly clears right there.
    val autoCacheScope = rememberCoroutineScope()
    fun enforceAutoCacheAndRefreshSize() {
        autoCacheScope.launch {
            AutoCacheClear.enforce(context)
            cacheSizeBytes = withContext(Dispatchers.IO) {
                CacheUtils.getCacheSizeBytes(context)
            }
        }
    }
    LaunchedEffect(Unit) { enforceAutoCacheAndRefreshSize() }

    // Reset all settings to defaults
    fun resetToDefaults() {
        val defaultTheme = ThemeSettings()
        themeManager.saveThemeSettings(defaultTheme)
        onThemeSettingsChanged(defaultTheme)

        StorageUtils.saveSubtitleSettings(context, SubtitleSettings.getDefaultSettings(context))
        StorageUtils.saveVideoPlayerSettings(context, VideoPlayerSettings.DEFAULT)
        serverViewModel.reset()

        val defaultFont = FontSettings.DEFAULT
        StorageUtils.saveFontSettings(context, defaultFont)
        onFontSettingsChanged(defaultFont)

        // App font size back to Default (100%).
        AppFontSizeState.update(context, AppFontSize.DEFAULT)

        // Force the summaries to reload
        refreshKey++
    }

    fun clearWatchedEpisodes() {
        try {
            StorageUtils.clearAllWatchedEpisodes(context)
            Toast.makeText(context, context.getString(R.string.watched_cache_cleared), Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Log.e("SettingsScreen", "Error clearing watched episodes", e)
            Toast.makeText(context, context.getString(R.string.error_clearing_cache), Toast.LENGTH_SHORT).show()
        }
    }

    // ---- Summary lines shown under each category ----
    // Read the live mode from the control when present — the
    // main headers' theme button cycles it, and the
    // remember(refreshKey) snapshot would keep naming the old mode.
    val themeModeLabel = when (
        LocalThemeModeControl.current?.mode ?: themeSettings.themeMode
    ) {
        ThemeMode.LIGHT -> stringResource(R.string.theme_light)
        ThemeMode.DARK -> stringResource(R.string.theme_dark)
        ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
    }
    // The summary describes the choice actually applied to the app's language.
    val fontLabel = stringResource(when (val active =
        fontSettings.forLanguage(LanguageUtils.getSavedLanguage(context))) {
        is AppFont.Persian -> when (active.type) {
            FontType.DEFAULT -> R.string.font_system_default
            FontType.VAZIRMATN -> R.string.font_vazirmatn
            FontType.SAMIM -> R.string.font_samim
            FontType.SHABNAM -> R.string.font_shabnam
            FontType.SAHEL -> R.string.font_sahel
            FontType.GANDOM -> R.string.font_gandom
        }
        is AppFont.English -> when (active.type) {
            EnglishFontType.DEFAULT -> R.string.font_system_default
            EnglishFontType.INTER -> R.string.font_inter
            EnglishFontType.POPPINS -> R.string.font_poppins
            EnglishFontType.MONTSERRAT -> R.string.font_montserrat
            EnglishFontType.NUNITO -> R.string.font_nunito
            EnglishFontType.LATO -> R.string.font_lato
        }
    })
    // App font size, read reactively so the summary updates after returning
    // from Font settings without waiting for a refresh.
    val appFontSize by rememberAppFontSize()
    val fontSizeLabel = stringResource(when (appFontSize) {
        AppFontSize.SMALL -> R.string.font_size_small
        AppFontSize.DEFAULT -> R.string.font_size_default
        AppFontSize.LARGE -> R.string.font_size_large
        AppFontSize.EXTRA_LARGE -> R.string.font_size_extra_large
    })
    val fontSummary = "$fontLabel · $fontSizeLabel"
    val playerSummary = stringResource(
        R.string.player_settings_summary,
        videoPlayerSettings.seekTimeSeconds,
        subtitleSettings.textSize.toInt()
    ).localizeDigits(language)
    val serverLabel = stringResource(when (serverSettings.currentServer) {
        2 -> R.string.server_2
        3 -> R.string.server_3
        else -> R.string.server_1
    })
    val serverSummary = if (serverSettings.automatic)
        stringResource(R.string.server_auto_summary, serverLabel)
    else serverLabel

    LazyColumn(
        // Round 55, item 4 — the 16dp inset lives in contentPadding,
        // NOT in a modifier padding on the LazyColumn itself. The old
        // Modifier.fillMaxSize().padding(16.dp) shrank the scroll
        // viewport on every side, so Settings content was clipped
        // 16dp above the screen's bottom edge: cards never scrolled
        // behind the floating pill / colourless system navigation
        // bar to the edge like every other screen, and the flat
        // backdrop strip left behind the bar read as a solid band
        // («نوار ناوبری در بخش تنظیمات هنوز کاملا شفاف نیست»). The
        // viewport is now full-bleed; start/top/end keep the same
        // 16dp, and bottom keeps the same total rest clearance
        // (16dp + pill/nav-bar clearance on phones, 16+32dp on TV,
        // where the sidebar layout has no pill) as scrollable space,
        // so the last card still scrolls fully clear of the pill.
        state = settingsListState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp, top = 16.dp, end = 16.dp,
            bottom = 16.dp + if (DeviceUtils.isTv(context)) 32.dp
                else bottomBarClearance()
        )
    ) {
        // ---------- Header ----------
        item(key = "settings-header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    // Round 84, item 1: header pixel-stable
                    // during the section-enter rise, like the
                    // main header pill (sectionRiseCounter).
                    .sectionRiseCounter()
                    .padding(bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.settings),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )

                // Language toggle (English <-> Farsi) — Translate icon
                // (round 14), same glyph as the header LanguageIconButton.
                // Round 84, item 2: switch IN PLACE through
                // LocalLanguageControl, exactly like the header
                // button since round 60. This button still did
                // toggle + Activity.recreate(): the teardown reset
                // the nav route transiently (splash/null on
                // restore), flipping showBottomBar false->true so
                // the bottom pill's AnimatedVisibility re-ran its
                // slide-in enter — the bar jumping up/down once,
                // only from Settings. In place, nothing recreates:
                // route, bar, insets, scroll and collapsible state
                // all survive, and the language flips fa<->en in
                // the same composition with no blank frame. The
                // recreate fallback remains only with no live
                // control (previews), mirroring LanguageIconButton.
                val languageControl = LocalLanguageControl.current
                val langInteraction = remember { MutableInteractionSource() }
                val isLangFocused by langInteraction.collectIsFocusedAsState()
                IconButton(
                    onClick = {
                        if (languageControl != null) {
                            languageControl.toggle()
                        } else {
                            LanguageUtils.toggleLanguage(context)
                            (context as? android.app.Activity)?.recreate()
                        }
                    },
                    interactionSource = langInteraction,
                    modifier = Modifier.tvFocusItem("settings-language")
                        .size(48.dp).tvBringIntoViewOnFocus().tvFocusBorder(CircleShape)
                        .clip(CircleShape).background(chromePillColor())
                ) {
                    Icon(
                        imageVector = Icons.Default.Translate,
                        contentDescription = stringResource(R.string.change_language),
                        tint = if (isLangFocused)
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Round 83, item 1: theme-cycle button beside the
                // language button in the Settings header only
                // (Jason explicit: no other button changed or
                // removed anywhere, no heart in any header, and
                // the theme buttons in the Home / Explore /
                // Favourites headers stay exactly as they are).
                // Same ThemeModeIconButton — cycle logic, icons,
                // morph, focus ring — with the Settings disc
                // variant so it matches the 48dp language disc
                // beside it. Logical order language → theme, like
                // the main headers, so the theme button sits at
                // the end edge in both languages. This header is
                // not part of the main-header drag reorder
                // (HeaderOrderLogic), which is untouched.
                Spacer(modifier = Modifier.width(headerIconButtonSpacing))
                ThemeModeIconButton(
                    modifier = Modifier.tvFocusItem("settings-theme-cycle")
                        .tvBringIntoViewOnFocus(),
                    settingsDisc = true
                )
            }
        }

        // ---------- Settings search (round 75, item 2b) ----------
        // Compact field under the header. While a query is typed
        // the normal list is replaced by matching entries from
        // SettingsSearchIndex (main list + Advanced + sub-pages,
        // fa/en titles, hints and keywords); tapping one scrolls
        // to its card here (expanding «پیشرفته» when needed) or
        // opens its sub-page. Clearing the field restores the list.
        item(key = "settings-search") {
          Column(Modifier.fillMaxWidth()) {
            val searchResults = if (settingsQuery.isBlank()) emptyList()
                else SettingsSearchIndex.search(
                    settingsQuery,
                    // Phone-only settings have no card/page on TV.
                    entries = if (DeviceUtils.isTv(context))
                        SettingsSearchIndex.ENTRIES.filter {
                            it.id !in setOf(
                                "backup", "followed", "followed-list",
                                "hide-bottom-bar", "hide-system-bars",
                                // No photo picker on TV (item 6).
                                "custom-background"
                            )
                        }
                    else SettingsSearchIndex.ENTRIES
                ) { res -> context.getString(res) }
            OutlinedTextField(
                value = settingsQuery,
                onValueChange = { settingsQuery = it },
                singleLine = true,
                placeholder = {
                    Text(stringResource(R.string.settings_search_hint))
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = if (settingsQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { settingsQuery = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(
                                    R.string.search_clear
                                ),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else null,
                shape = RoundedCornerShape(28.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor =
                        glassFill(MaterialTheme.colorScheme.surface),
                    unfocusedContainerColor =
                        glassFill(MaterialTheme.colorScheme.surface),
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor =
                        MaterialTheme.colorScheme.outlineVariant
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth()
                    .tvFocusItem("settings-search")
                    .tvFocusBorder(RoundedCornerShape(28.dp))
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (settingsQuery.isNotBlank()) {
                if (searchResults.isEmpty()) {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.SearchOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                .copy(alpha = 0.6f),
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            stringResource(R.string.settings_search_empty_title),
                            modifier = Modifier.padding(top = 10.dp),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            stringResource(R.string.settings_search_empty_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                } else {
                    searchResults.forEach { entry ->
                        SettingsNavigationCard(
                            // Round 75 (Worker D): each result wears
                            // its destination's icon, not a generic
                            // magnifier on every row.
                            icon = when (entry.destination) {
                                SettingsDestination.FRONT -> Icons.Default.Settings
                                SettingsDestination.ADVANCED -> Icons.Default.Tune
                                SettingsDestination.THEME ->
                                    Icons.Default.FormatColorFill
                                SettingsDestination.PLAYER ->
                                    Icons.Default.SmartDisplay
                                SettingsDestination.FONT ->
                                    Icons.Default.TextFields
                                SettingsDestination.SERVER -> Icons.Default.Dns
                                SettingsDestination.FOLLOWED ->
                                    Icons.Default.Notifications
                            },
                            title = stringResource(entry.titleRes),
                            summary = stringResource(when (entry.destination) {
                                SettingsDestination.FRONT -> R.string.settings
                                SettingsDestination.ADVANCED ->
                                    R.string.settings_advanced_title
                                SettingsDestination.THEME -> R.string.theme_settings
                                SettingsDestination.PLAYER ->
                                    R.string.video_player_settings
                                SettingsDestination.FONT -> R.string.font_settings
                                SettingsDestination.SERVER ->
                                    R.string.server_settings
                                SettingsDestination.FOLLOWED ->
                                    R.string.followed_series_title
                            }),
                            onClick = {
                                when (entry.destination) {
                                    SettingsDestination.FRONT,
                                    SettingsDestination.ADVANCED -> {
                                        if (entry.destination ==
                                            SettingsDestination.ADVANCED
                                        ) advancedExpanded = true
                                        if (entry.itemKey ==
                                            "settings-card-display"
                                        ) CardDisplaySettings
                                            .updateSettingsCardExpanded(
                                                context, true
                                            )
                                        // Round 84, item 3: same for
                                        // the other collapsible cards
                                        // inside Advanced, so a search
                                        // result shows the controls it
                                        // names even though every card
                                        // now starts closed.
                                        if (entry.itemKey ==
                                            "settings-bottom-bar-custom"
                                        ) BottomBarSettings
                                            .updateSettingsCardExpanded(
                                                context, true
                                            )
                                        if (entry.itemKey ==
                                            "settings-section-visibility"
                                        ) SectionVisibilitySettings
                                            .updateSettingsCardExpanded(
                                                context, true
                                            )
                                        // Round 83, item 2: same for
                                        // the collapsible Backup card.
                                        if (entry.itemKey ==
                                            "settings-backup"
                                        ) backupExpanded = true
                                        // Round 85, item 4: same for
                                        // the About collapsible.
                                        if (entry.itemKey ==
                                            "settings-about"
                                        ) aboutExpanded = true
                                        settingsQuery = ""
                                        pendingScrollKey = entry.itemKey
                                    }
                                    SettingsDestination.THEME -> {
                                        settingsQuery = ""
                                        navController?.navigate(
                                            AppScreens.ThemeSettings.route
                                        )
                                    }
                                    SettingsDestination.PLAYER -> {
                                        settingsQuery = ""
                                        // Round 84, item 3: the buffer
                                        // section starts closed, so a
                                        // search result naming it
                                        // expands it on arrival;
                                        // leaving player settings
                                        // closes it again.
                                        if (entry.id == "buffer") {
                                            PlayerSettingsUiState
                                                .updateBufferSectionExpanded(
                                                    context, true
                                                )
                                        }
                                        navController?.navigate(
                                            AppScreens.PlayerSettings.route
                                        )
                                    }
                                    SettingsDestination.FONT -> {
                                        settingsQuery = ""
                                        navController?.navigate(
                                            AppScreens.FontSettings.route
                                        )
                                    }
                                    SettingsDestination.SERVER -> {
                                        settingsQuery = ""
                                        navController?.navigate(
                                            AppScreens.ServerSettings.route
                                        )
                                    }
                                    SettingsDestination.FOLLOWED -> {
                                        settingsQuery = ""
                                        navController?.navigate(
                                            AppScreens.FollowedSeries.route
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.tvFocusItem(
                                "settings-search-result-${entry.id}"
                            )
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
          }
        }

        if (settingsQuery.isBlank()) {
        // ---------- Theme settings -> own page ----------
        item(key = "settings-theme") {
            SettingsNavigationCard(
                icon = Icons.Default.FormatColorFill,
                title = stringResource(R.string.theme_settings),
                summary = stringResource(R.string.theme_summary, themeModeLabel,
                    stringResource(when (themeSettings.style) {
                        VisualStyle.DEFAULT -> R.string.style_default
                        VisualStyle.GLASS -> R.string.style_glass
                        VisualStyle.NEON_GLASS -> R.string.style_neon_glass
                    })),
                onClick = { navController?.navigate(AppScreens.ThemeSettings.route) },
                modifier = Modifier.tvFocusItem("settings-theme", initial = true)
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        // ---------- Player & subtitle settings -> own page ----------
        item(key = "settings-player") {
            SettingsNavigationCard(
                icon = Icons.Default.SmartDisplay,
                title = stringResource(R.string.video_player_settings),
                summary = playerSummary,
                onClick = { navController?.navigate(AppScreens.PlayerSettings.route) },
                modifier = Modifier.tvFocusItem("settings-player")
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        // ---------- Font settings -> own page (front since round 76) ----------
        item(key = "settings-font") {
            SettingsNavigationCard(
                icon = Icons.Default.TextFields,
                title = stringResource(R.string.font_settings),
                summary = fontSummary,
                onClick = { navController?.navigate(AppScreens.FontSettings.route) },
                modifier = Modifier.tvFocusItem("settings-font")
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        // ---------- Followed series / new-episode notifications (round 48, phone only) ----------
        // Front list since round 76 (item 3; Advanced in
        // round 75). TV has no notification surface, so the
        // entry is hidden there (same pattern as Backup).
        if (!DeviceUtils.isTv(context)) {
            item(key = "settings-followed-series") {
                val followedCount = remember(refreshKey) {
                    FollowedSeriesStore.loadAll(context).size
                }
                SettingsNavigationCard(
                    icon = Icons.Default.Notifications,
                    title = stringResource(R.string.followed_series_title),
                    summary = if (followedCount == 0) {
                        stringResource(R.string.followed_series_summary_none)
                    } else {
                        stringResource(
                            R.string.followed_series_summary_count, followedCount
                        ).localizeDigits(language)
                    },
                    onClick = { navController?.navigate(AppScreens.FollowedSeries.route) },
                    modifier = Modifier.tvFocusItem("settings-followed-series")
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        // ---------- Backup: export / import (round 37, phone only) ----------
        // Android TV has no system file picker (DocumentsUI), so the SAF
        // create/open-document contracts have nothing to launch there —
        // the section is hidden on TV instead of offering dead buttons.
        // Round 83, item 2: collapsible like the other group cards —
        // header (title + summary + chevron) always shows, collapsed
        // hides only the controls below. Round 84, item 3: closed
        // on entry, resets when Settings is left.
        if (!DeviceUtils.isTv(context)) {
            item(key = "settings-backup") {
                val interaction = remember { MutableInteractionSource() }
                val focused by interaction.collectIsFocusedAsState()
                SettingsGroupCard(
                    modifier = Modifier.tvFocusItem("settings-backup")
                        .tvBringIntoViewOnFocus().settingsFocusBorder(focused)
                ) {
                        SettingsCardHeader(
                            icon = Icons.Default.Backup,
                            title = stringResource(R.string.backup_title),
                            summary = stringResource(R.string.backup_description),
                            focusKey = "settings-backup-header",
                            expanded = backupExpanded,
                            onClick = {
                                backupExpanded = !backupExpanded
                            }
                        )
                        if (backupExpanded) {
                            // Round 55, item 4 — «دکمه خروجی گرفتن نیز گنده
                            // شده»: with the Material default 24dp horizontal
                            // content padding, the half-width export button
                            // had too little room for icon + «خروجی گرفتن»,
                            // so the label wrapped to two lines and the pill
                            // grew oversized next to «وارد کردن». Both
                            // buttons now use a compact 12dp horizontal
                            // content padding, a 6dp icon gap and a
                            // single-line label (wording unchanged), and the
                            // row's intrinsic height + fillMaxHeight keeps
                            // them exactly equal height at the normal 48dp
                            // minimum, like the other buttons.
                            Row(
                                Modifier.fillMaxWidth().padding(top = 12.dp)
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { exportLauncher.launch(BackupUtils.backupFileName()) },
                                    enabled = !isBackupBusy,
                                    contentPadding = PaddingValues(
                                        horizontal = 12.dp, vertical = 8.dp
                                    ),
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                        .heightIn(min = 48.dp).tvFocusBorder(CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Upload,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.backup_export),
                                        maxLines = 1, softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(start = 6.dp)
                                    )
                                }
                                OutlinedButton(
                                    // octet-stream so encrypted .npbak files are
                                    // selectable too; plain .json as before.
                                    // text/plain as well (round 54): a backup
                                    // that travelled through a file manager or
                                    // messenger can carry that type instead.
                                    // The file is fully validated on read, so
                                    // a wider picker cannot import garbage.
                                    onClick = {
                                        importLauncher.launch(
                                            arrayOf(
                                                "application/json",
                                                "application/octet-stream",
                                                "text/plain"
                                            )
                                        )
                                    },
                                    enabled = !isBackupBusy,
                                    contentPadding = PaddingValues(
                                        horizontal = 12.dp, vertical = 8.dp
                                    ),
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                        .heightIn(min = 48.dp).tvFocusBorder(CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.backup_import),
                                        maxLines = 1, softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(start = 6.dp)
                                    )
                                }
                            }
                            // Encrypted export (round 53, item 6): same backup,
                            // protected with a password. Import above accepts
                            // both kinds of file.
                            OutlinedButton(
                                onClick = { showEncryptedExportDialog = true },
                                enabled = !isBackupBusy,
                                // Same normal sizing as the pair above
                                // (round 55, item 4): 48dp minimum, one line.
                                contentPadding = PaddingValues(
                                    horizontal = 12.dp, vertical = 8.dp
                                ),
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                                    .heightIn(min = 48.dp).tvFocusBorder(CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.backup_encrypted_export),
                                    maxLines = 1, softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 6.dp)
                                )
                            }
                            Text(
                                text = stringResource(R.string.backup_encrypted_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp)
                            )

                            // Automatic backup (round 81, item 8): preset
                            // intervals + custom hours + preferred time
                            // of day, plain files in Downloads/NamaPlay
                            // (see AutoBackup for why plain, never a
                            // stored password).
                            Spacer(modifier = Modifier.height(12.dp))
                            SettingsToggleRow(
                                title = stringResource(R.string.auto_backup_title),
                                hint = stringResource(R.string.auto_backup_hint),
                                checked = autoBackupSettings.enabled,
                                focusKey = "settings-auto-backup",
                                icon = Icons.Default.Schedule
                            ) { enabled ->
                                autoBackupSettings =
                                    autoBackupSettings.copy(enabled = enabled)
                                AutoBackup.update(context, autoBackupSettings)
                            }
                            if (autoBackupSettings.enabled) {
                                val presetLabels = listOf(
                                    24 to R.string.auto_backup_interval_daily,
                                    72 to R.string.auto_backup_interval_3_days,
                                    168 to R.string.auto_backup_interval_weekly,
                                    720 to R.string.auto_backup_interval_monthly
                                )
                                Row(
                                    Modifier.fillMaxWidth().padding(top = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    presetLabels.forEach { (hours, labelRes) ->
                                        SettingsChoiceChip(
                                            label = stringResource(labelRes),
                                            selected =
                                                autoBackupSettings.intervalHours == hours,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            autoBackupSettings = autoBackupSettings
                                                .copy(intervalHours = hours)
                                            AutoBackup.update(context, autoBackupSettings)
                                        }
                                    }
                                }
                                Row(
                                    Modifier.fillMaxWidth().padding(top = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SettingsChoiceChip(
                                        label = if (autoBackupSettings.isPreset) {
                                            stringResource(
                                                R.string.auto_backup_interval_custom
                                            )
                                        } else {
                                            stringResource(
                                                R.string.auto_backup_interval_custom_value,
                                                autoBackupSettings.intervalHours
                                                    .toString().localizeDigits(language)
                                            )
                                        },
                                        selected = !autoBackupSettings.isPreset,
                                        modifier = Modifier.weight(1f)
                                    ) { showAutoBackupCustomDialog = true }
                                    SettingsChoiceChip(
                                        label = stringResource(
                                            R.string.auto_backup_time_pick
                                        ) + " " + "%02d:%02d".format(
                                            autoBackupSettings.timeMinutes / 60,
                                            autoBackupSettings.timeMinutes % 60
                                        ).localizeDigits(language),
                                        selected = false,
                                        modifier = Modifier.weight(1f)
                                    ) { showAutoBackupTimeDialog = true }
                                }
                                Text(
                                    text = stringResource(
                                        R.string.auto_backup_time_hint,
                                        "%02d:%02d".format(
                                            autoBackupSettings.timeMinutes / 60,
                                            autoBackupSettings.timeMinutes % 60
                                        ).localizeDigits(language)
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                                OutlinedButton(
                                    onClick = {
                                        backupScope.launch {
                                            isBackupBusy = true
                                            val name = try {
                                                withContext(Dispatchers.IO) {
                                                    AutoBackup.runBackupNow(context)
                                                }
                                            } catch (e: Exception) {
                                                Log.e(
                                                    "SettingsScreen",
                                                    "Automatic backup failed", e
                                                )
                                                null
                                            }
                                            isBackupBusy = false
                                            autoBackupLastAt =
                                                AutoBackup.lastSuccessAt(context)
                                            Toast.makeText(
                                                context,
                                                context.getString(
                                                    if (name != null) {
                                                        R.string.auto_backup_done
                                                    } else {
                                                        R.string.auto_backup_failed
                                                    }
                                                ),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    },
                                    enabled = !isBackupBusy,
                                    contentPadding = PaddingValues(
                                        horizontal = 12.dp, vertical = 8.dp
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                        .padding(top = 8.dp)
                                        .heightIn(min = 48.dp)
                                        .tvFocusBorder(CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.auto_backup_now),
                                        maxLines = 1, softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(start = 6.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (autoBackupLastAt > 0L) {
                                    stringResource(
                                        R.string.auto_backup_last,
                                        formatDisplayDateTime(
                                            autoBackupLastAt,
                                            language,
                                            android.text.format.DateFormat
                                                .is24HourFormat(context)
                                        )
                                    )
                                } else {
                                    stringResource(R.string.auto_backup_never)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                            Text(
                                text = stringResource(R.string.auto_backup_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        // ---------- Advanced section header (round 56, item 5) ----------
        // Collapsible group for the rarely-used settings below.
        // Round 75, item 5 audit moved server and the cache cards
        // in here too; round 76, item 3 moved card
        // personalisation in and font/followed back out (see the
        // state comment above). Collapsed by default so the front list
        // stays short; expanding shows the exact same cards (same
        // tvFocusItem ids, so TV D-pad order follows list order).
        item(key = "settings-advanced-header") {
            val interaction = remember { MutableInteractionSource() }
            val focused by interaction.collectIsFocusedAsState()
            Card(onClick = {
                    advancedExpanded = !advancedExpanded },
                interactionSource = interaction,
                modifier = Modifier.tvFocusItem("settings-advanced")
                    .fillMaxWidth().tvBringIntoViewOnFocus().settingsFocusBorder(focused),
                shape = SettingsCardShape,
                colors = CardDefaults.cardColors(
                    containerColor = glassFill(
                        if (focused) MaterialTheme.colorScheme.surfaceVariant
                        else MaterialTheme.colorScheme.surface
                    )
            )) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    SettingsCardHeader(
                        icon = Icons.Default.Tune,
                        title = stringResource(R.string.settings_advanced_title),
                        summary = stringResource(R.string.settings_advanced_summary),
                        expanded = advancedExpanded
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        if (advancedExpanded) {
            // ---------- Server settings -> own page (Advanced since round 75) ----------
            item(key = "settings-server") {
                SettingsNavigationCard(
                    icon = Icons.Default.Dns,
                    title = stringResource(R.string.server_settings),
                    summary = serverSummary,
                    onClick = { navController?.navigate(AppScreens.ServerSettings.route) },
                    modifier = Modifier.tvFocusItem("settings-server")
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            // ---------- Card personalisation (Advanced since round 76) ----------
            // «شخصی‌سازی کارت‌ها»: the round-70 card-display options,
            // consolidated in round 75 and extended with the Live TV
            // channel-card parts; round 76 (item 3) moved the card
            // from the front list into «پیشرفته»/Advanced, with Font
            // and Followed series returning to the front in its
            // place. Same persisted state, same defaults — nothing
            // was lost in the move, and Settings search still finds
            // every toggle (it expands Advanced + this card).
            // Country mode + year / rating / type / details-flag
            // visibility for poster cards, bound directly to the live
            // CardDisplaySettings state (not a remember copy) so cards
            // behind this screen — and a backup import — update at
            // once, exactly like the bottom-bar card below. Defaults
            // reproduce the pre-round-70 look (flag + name, all shown).
            // Shown on TV too: the same cards render there.
            item(key = "settings-card-display") {
                remember(context) { CardDisplaySettings.ensureLoaded(context) }
                val cardCountryDisplay = CardDisplaySettings.countryDisplay.value
                val cardShowYear = CardDisplaySettings.showYear.value
                val cardShowRating = CardDisplaySettings.showRating.value
                val cardShowType = CardDisplaySettings.showType.value
                val cardShowDetailsFlag = CardDisplaySettings.showDetailsFlag.value
                val cardShowChannelLogo = CardDisplaySettings.showChannelLogo.value
                val cardShowChannelName = CardDisplaySettings.showChannelName.value
                val cardShowChannelCategory =
                    CardDisplaySettings.showChannelCategory.value
                val cardDisplayCardExpanded = CardDisplaySettings.settingsCardExpanded.value

                // Round 75 (Worker D): chips/toggles are the shared
                // settings components now (same selection model, same
                // focus keys) — these wrappers only adapt res ids.
                @Composable
                fun CardDisplayChip(
                    label: String,
                    selected: Boolean,
                    modifier: Modifier,
                    onClick: () -> Unit
                ) = SettingsChoiceChip(label, selected, modifier, onClick)

                @Composable
                fun CardDisplayToggle(
                    titleRes: Int,
                    hintRes: Int,
                    checked: Boolean,
                    focusKey: String,
                    icon: androidx.compose.ui.graphics.vector.ImageVector,
                    onToggle: (Boolean) -> Unit
                ) = SettingsToggleRow(
                    title = stringResource(titleRes),
                    hint = stringResource(hintRes),
                    checked = checked,
                    focusKey = focusKey,
                    icon = icon,
                    onToggle = onToggle
                )

                SettingsGroupCard {
                        // Round 71, item 5: collapsible card, like the
                        // bottom-bar card — header (title + hint +
                        // chevron) always shows, collapsed hides only
                        // the controls below. Round 84, item 3:
                        // closed on entry, resets on leaving Settings.
                        SettingsCardHeader(
                            icon = Icons.Default.GridView,
                            title = stringResource(R.string.card_personalisation_title),
                            summary = stringResource(R.string.card_personalisation_hint),
                            focusKey = "settings-card-display-header",
                            expanded = cardDisplayCardExpanded,
                            onClick = {
                                CardDisplaySettings.updateSettingsCardExpanded(
                                    context, !cardDisplayCardExpanded
                                )
                            }
                        )
                        if (cardDisplayCardExpanded) {
                            SettingsSubSectionLabel(
                                stringResource(R.string.card_movie_series_section),
                                Icons.Default.Movie,
                                Modifier.padding(top = 16.dp)
                            )
                            Text(stringResource(R.string.card_country_title),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(top = 10.dp))
                            Text(stringResource(R.string.card_country_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 8.dp))
                            Row(Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CardDisplayChip(
                                    label = stringResource(R.string.card_country_flag_and_name),
                                    selected = cardCountryDisplay == CardCountryDisplay.FLAG_AND_NAME,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    CardDisplaySettings.updateCountryDisplay(
                                        context, CardCountryDisplay.FLAG_AND_NAME)
                                }
                                CardDisplayChip(
                                    label = stringResource(R.string.card_country_flag_only),
                                    selected = cardCountryDisplay == CardCountryDisplay.FLAG_ONLY,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    CardDisplaySettings.updateCountryDisplay(
                                        context, CardCountryDisplay.FLAG_ONLY)
                                }
                            }
                            Row(Modifier.fillMaxWidth().padding(top = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CardDisplayChip(
                                    label = stringResource(R.string.card_country_name_only),
                                    selected = cardCountryDisplay == CardCountryDisplay.NAME_ONLY,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    CardDisplaySettings.updateCountryDisplay(
                                        context, CardCountryDisplay.NAME_ONLY)
                                }
                                CardDisplayChip(
                                    label = stringResource(R.string.card_country_hidden),
                                    selected = cardCountryDisplay == CardCountryDisplay.NONE,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    CardDisplaySettings.updateCountryDisplay(
                                        context, CardCountryDisplay.NONE)
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            CardDisplayToggle(
                                titleRes = R.string.card_show_year_title,
                                hintRes = R.string.card_show_year_hint,
                                checked = cardShowYear,
                                focusKey = "settings-card-show-year",
                                icon = Icons.Default.CalendarMonth
                            ) { CardDisplaySettings.updateShowYear(context, it) }
                            CardDisplayToggle(
                                titleRes = R.string.card_show_rating_title,
                                hintRes = R.string.card_show_rating_hint,
                                checked = cardShowRating,
                                focusKey = "settings-card-show-rating",
                                icon = Icons.Default.Star
                            ) { CardDisplaySettings.updateShowRating(context, it) }
                            CardDisplayToggle(
                                titleRes = R.string.card_show_type_title,
                                hintRes = R.string.card_show_type_hint,
                                checked = cardShowType,
                                focusKey = "settings-card-show-type",
                                icon = Icons.Default.Movie
                            ) { CardDisplaySettings.updateShowType(context, it) }
                            CardDisplayToggle(
                                titleRes = R.string.card_details_flag_title,
                                hintRes = R.string.card_details_flag_hint,
                                checked = cardShowDetailsFlag,
                                focusKey = "settings-card-details-flag",
                                icon = Icons.Default.Flag
                            ) { CardDisplaySettings.updateShowDetailsFlag(context, it) }
                            // Round 75, item 4: Live TV channel cards.
                            SettingsSubSectionLabel(
                                stringResource(R.string.card_channel_section),
                                Icons.Default.LiveTv,
                                Modifier.padding(top = 16.dp, bottom = 4.dp)
                            )
                            CardDisplayToggle(
                                titleRes = R.string.card_channel_logo_title,
                                hintRes = R.string.card_channel_logo_hint,
                                checked = cardShowChannelLogo,
                                focusKey = "settings-card-channel-logo",
                                icon = Icons.Default.Image
                            ) { CardDisplaySettings.updateShowChannelLogo(context, it) }
                            CardDisplayToggle(
                                titleRes = R.string.card_channel_name_title,
                                hintRes = R.string.card_channel_name_hint,
                                checked = cardShowChannelName,
                                focusKey = "settings-card-channel-name",
                                icon = Icons.Default.Title
                            ) { CardDisplaySettings.updateShowChannelName(context, it) }
                            CardDisplayToggle(
                                titleRes = R.string.card_channel_category_title,
                                hintRes = R.string.card_channel_category_hint,
                                checked = cardShowChannelCategory,
                                focusKey = "settings-card-channel-category",
                                icon = Icons.Default.Category
                            ) {
                                CardDisplaySettings.updateShowChannelCategory(
                                    context, it
                                )
                            }
                        }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // ---------- Episode marks cache ----------
            item(key = "settings-episodes") {
                SettingsNavigationCard(
                    icon = Icons.Default.DoneAll,
                    title = stringResource(R.string.episodes_cache),
                    summary = stringResource(R.string.cache_clear_hint),
                    onClick = { showClearWatchedEpisodesDialog = true },
                    modifier = Modifier.tvFocusItem("settings-episodes-cache")
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            // ---------- App cache (images + temp files) ----------
            item(key = "settings-app-cache") {
                SettingsNavigationCard(
                    icon = Icons.Default.CleaningServices,
                    title = stringResource(R.string.cache_clear_title),
                    summary = stringResource(
                        R.string.cache_size,
                        CacheUtils.formatSize(cacheSizeBytes, language)
                    ),
                    onClick = { showClearCacheDialog = true },
                    modifier = Modifier.tvFocusItem("settings-app-cache")
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            // ---------- Automatic cache clearing (round 55, item 6) ----------
            // Directly under the manual clear card, phone and TV alike
            // (the manual card above is shown on both). Default ON at
            // 500 MB; the chips pick the size ceiling and only show
            // while the feature is on. Preset chip labels reuse
            // CacheUtils size formatting, so digits localise like the
            // size above; the Custom chip shows its exact typed MB
            // (round 57, item 5 — see AutoCacheClear.formatCustomMb).
            // Round 56 (item 2): a Custom chip (typed MB amount) joins
            // the presets, and the chips are compact single-line pills
            // — the old equal-weight FilterChips wrapped "100 MB" onto
            // two lines and made the card heavy. Unselected pills use
            // the matte chrome-pill fill (opaque surface in DEFAULT),
            // the selected one is solid primary so the choice is
            // unmistakable; a selected Custom pill shows its amount.
            item(key = "settings-auto-cache-clear") {
                @Composable
                fun AutoCacheChip(
                    label: String,
                    selected: Boolean,
                    modifier: Modifier,
                    onClick: () -> Unit
                ) {
                    // Round 58, item 1: a 5-digit custom amount
                    // («۱۰۲۴۰ MB») clipped in its equal-weight chip.
                    // The label now auto-shrinks (measured, 0.5sp steps
                    // down to an 8sp floor — same idiom as the player
                    // title shrink) to the chip's real inner width, and
                    // the selected Custom chip also takes extra Row
                    // weight below, so the exact value always shows in
                    // full; preset labels are short and stay at the
                    // base size. Value and presets are unchanged.
                    BoxWithConstraints(
                        modifier.height(38.dp)
                            .clip(CircleShape)
                            .background(
                            if (selected) MaterialTheme.colorScheme.primary
                            else chromePillColor()
                        )
                            .border(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant,
                            CircleShape
                        )
                            .selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = onClick
                        )
                            .tvFocusBorder(CircleShape)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val baseStyle = MaterialTheme.typography.labelMedium
                        val textMeasurer = rememberTextMeasurer()
                        val density = LocalDensity.current
                        // Inner width = chip width minus the 4dp padding
                        // on each side (and 2dp slack for the border).
                        val labelFontSize = remember(
                            label, baseStyle, maxWidth, textMeasurer, density
                        ) {
                            val maxWidthPx = with(density) {
                                (maxWidth - 10.dp).toPx()
                            }.roundToInt().coerceAtLeast(0)
                            var sizeSp = baseStyle.fontSize.value
                            while (sizeSp > 8f) {
                                val result = textMeasurer.measure(
                                    text = AnnotatedString(label),
                                    style = baseStyle.copy(fontSize = sizeSp.sp),
                                    maxLines = 1,
                                    softWrap = false,
                                    constraints = Constraints(maxWidth = maxWidthPx)
                                )
                                if (!result.hasVisualOverflow) break
                                sizeSp -= 0.5f
                            }
                            sizeSp.sp
                        }
                        Text(
                            label,
                            style = baseStyle.copy(
                                fontSize = labelFontSize,
                                fontWeight = if (selected) FontWeight.SemiBold
                                else FontWeight.Normal
                            ),
                            color = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                val interaction = remember { MutableInteractionSource() }
                val focused by interaction.collectIsFocusedAsState()
                Card(onClick = {
                        autoCacheClearEnabled = !autoCacheClearEnabled
                        AutoCacheClear.update(
                            context, autoCacheClearEnabled, autoCacheClearChoice
                        )
                        enforceAutoCacheAndRefreshSize()
                    },
                    interactionSource = interaction,
                    modifier = Modifier.tvFocusItem("settings-auto-cache-clear")
                        .fillMaxWidth().tvBringIntoViewOnFocus().settingsFocusBorder(focused),
                    shape = SettingsCardShape,
                    colors = CardDefaults.cardColors(containerColor = glassFill(MaterialTheme.colorScheme.surface))) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        SettingsCardHeader(
                            icon = Icons.Default.DeleteSweep,
                            title = stringResource(R.string.auto_cache_clear_title),
                            summary = stringResource(R.string.auto_cache_clear_hint),
                            trailing = {
                                Switch(checked = autoCacheClearEnabled, onCheckedChange = null)
                            }
                        )
                        if (autoCacheClearEnabled) {
                            // Round 71, item 6: 5/10/50 MB presets join
                            // the ladder (floor was 50 MB), so the seven
                            // presets + Custom wrap into two rows of
                            // four chips instead of one crowded row.
                            // A null option is the Custom chip.
                            val chipOptions: List<AutoCacheClear.Threshold?> =
                            AutoCacheClear.Threshold.entries + listOf(null)
                            chipOptions.chunked(4).forEach { rowOptions ->
                                Row(
                                    Modifier.fillMaxWidth().padding(top = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    rowOptions.forEach { option ->
                                        if (option != null) {
                                            AutoCacheChip(
                                                label = CacheUtils.formatSize(option.bytes, language),
                                                selected = !autoCacheClearChoice.isCustom &&
                                                autoCacheClearChoice.threshold == option,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                autoCacheClearChoice = autoCacheClearChoice.copy(
                                                    threshold = option, customSelected = false
                                                )
                                                AutoCacheClear.update(
                                                    context, true, autoCacheClearChoice
                                                )
                                                enforceAutoCacheAndRefreshSize()
                                            }
                                        } else {
                                            AutoCacheChip(
                                                // Round 57 (item 5): exact typed MB,
                                                // never formatSize(effectiveBytes) —
                                                // that showed 9800 MB as "9.6 GB"
                                                // (read back as 9600). isCustom
                                                // guarantees a valid customMb.
                                                label = if (autoCacheClearChoice.isCustom)
                                                AutoCacheClear.formatCustomMb(
                                                    autoCacheClearChoice.customMb!!, language
                                                )
                                                else stringResource(R.string.auto_cache_clear_custom),
                                                selected = autoCacheClearChoice.isCustom,
                                                // Round 58, item 1: the selected
                                                // Custom chip shows a typed amount
                                                // (up to «۱۰۲۴۰ MB»), longer than any
                                                // preset label, so it takes extra
                                                // width; the chip label auto-shrinks
                                                // on top of that (see AutoCacheChip).
                                                modifier = Modifier.weight(
                                                    if (autoCacheClearChoice.isCustom) 1.5f
                                                    else 1f
                                                )
                                            ) { showAutoCacheCustomDialog = true }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                // Custom amount entry: whole MB within the bounds
                // AutoCacheClear enforces; Persian digits accepted and
                // prefilled in the Persian UI. Confirm stays disabled
                // until the value parses, so an invalid amount can
                // never be saved.
                if (showAutoCacheCustomDialog) {
                    var customInput by remember {
                        mutableStateOf(
                            (autoCacheClearChoice.customMb
                                ?: (autoCacheClearChoice.effectiveBytes /
                                    (1024L * 1024)).toInt())
                                .toString().localizeDigits(language)
                        )
                    }
                    val parsedCustomMb = AutoCacheClear.parseCustomMb(customInput)
                    // Bounds in the field's own unit (round 57, item
                    // 5): "5 MB".."10240 MB" — formatSize called the
                    // ceiling "10 GB", a different number from the
                    // 10240 the field actually accepts.
                    val minLabel = AutoCacheClear.formatCustomMb(
                        AutoCacheClear.MIN_CUSTOM_MB, language
                    )
                    val maxLabel = AutoCacheClear.formatCustomMb(
                        AutoCacheClear.MAX_CUSTOM_MB, language
                    )
                    val customInputError =
                    customInput.isNotBlank() && parsedCustomMb == null
                    AlertDialog(
                        onDismissRequest = { showAutoCacheCustomDialog = false },
                        title = {
                            DialogTitle(stringResource(R.string.auto_cache_clear_custom_title), Icons.Default.DeleteSweep)
                        },
                        text = {
                            OutlinedTextField(
                                value = customInput,
                                onValueChange = { customInput = it },
                                label = {
                                    Text(stringResource(
                                            R.string.auto_cache_clear_custom_label
                                    ))
                                },
                                singleLine = true,
                                isError = customInputError,
                                supportingText = {
                                    Text(stringResource(
                                            if (customInputError)
                                            R.string.auto_cache_clear_custom_error
                                            else R.string.auto_cache_clear_custom_hint,
                                            minLabel, maxLabel
                                    ))
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    parsedCustomMb?.let { mb ->
                                        autoCacheClearChoice =
                                        autoCacheClearChoice.copy(
                                            customMb = mb, customSelected = true
                                        )
                                        AutoCacheClear.update(
                                            context, true, autoCacheClearChoice
                                        )
                                        enforceAutoCacheAndRefreshSize()
                                    }
                                    showAutoCacheCustomDialog = false
                                },
                                enabled = parsedCustomMb != null,
                                modifier = Modifier.tvFocusBorder(CircleShape)
                            ) {
                                Text(stringResource(R.string.save))
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = { showAutoCacheCustomDialog = false },
                                modifier = Modifier.tvDialogInitialFocus()
                                    .tvFocusBorder(CircleShape)
                            ) {
                                Text(stringResource(R.string.cancel))
                            }
                        }
                    )
                }
            }

            // ---------- Search history ----------
            item(key = "settings-search-history") {
                SettingsToggleCard(
                    icon = Icons.Default.History,
                    title = stringResource(R.string.search_history),
                    summary = stringResource(R.string.search_history_hint),
                    checked = searchHistoryEnabled,
                    focusKey = "settings-search-history",
                    onToggle = {
                    searchHistoryEnabled = !searchHistoryEnabled
                    StorageUtils.setSearchHistoryEnabled(context, searchHistoryEnabled)
                    }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            // ---------- Title language (English / Persian) ----------
            item(key = "settings-title-language") {
                SettingsToggleCard(
                    icon = Icons.Default.Translate,
                    title = stringResource(R.string.titles_persian),
                    summary = stringResource(R.string.titles_persian_hint),
                    checked = persianTitlesEnabled,
                    focusKey = "settings-title-language",
                    onToggle = {
                    persianTitlesEnabled = !persianTitlesEnabled
                    StorageUtils.setPersianTitlesEnabled(context, persianTitlesEnabled)
                    }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            // ---------- Hide bottom bar while scrolling (round 51, item 5) ----------
            // Phone only: TV navigates with the sidebar, there is no bottom
            // pill to hide, so the toggle is not shown there (same pattern
            // as Backup / Followed series above). Default OFF.
            if (!DeviceUtils.isTv(context)) {
                item(key = "settings-hide-bottom-bar-on-scroll") {
                SettingsToggleCard(
                    icon = Icons.Default.KeyboardDoubleArrowDown,
                    title = stringResource(R.string.hide_bottom_bar_on_scroll_title),
                    summary = stringResource(R.string.hide_bottom_bar_on_scroll_hint),
                    checked = hideBottomBarOnScrollEnabled,
                    focusKey = "settings-hide-bottom-bar-on-scroll",
                    onToggle = {
                    hideBottomBarOnScrollEnabled = !hideBottomBarOnScrollEnabled
                    BottomBarAutoHide.update(context, hideBottomBarOnScrollEnabled)
                    }
                )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            if (!DeviceUtils.isTv(context)) {
                item(key = "settings-hide-header-on-scroll") {
                SettingsToggleCard(
                    icon = Icons.Default.KeyboardDoubleArrowUp,
                    title = stringResource(R.string.hide_header_on_scroll_title),
                    summary = stringResource(R.string.hide_header_on_scroll_hint),
                    checked = hideHeaderOnScrollEnabled,
                    focusKey = "settings-hide-header-on-scroll",
                    onToggle = {
                    hideHeaderOnScrollEnabled = !hideHeaderOnScrollEnabled
                    HeaderAutoHide.update(context, hideHeaderOnScrollEnabled)
                    }
                )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // ---------- Scroll-to-top button (round 77, item 2) ----------
            // Phone only, like hide-bottom-bar above: the button
            // never shows on TV (D-pad up already returns to the
            // top), so no toggle there either. Default ON. Bound
            // directly to the live ScrollToTopSettings state (not
            // a remember copy) so every section — and a backup
            // import — updates at once.
            if (!DeviceUtils.isTv(context)) {
                item(key = "settings-scroll-to-top") {
                remember(context) { ScrollToTopSettings.ensureLoaded(context) }
                SettingsToggleCard(
                    icon = Icons.Default.KeyboardDoubleArrowUp,
                    title = stringResource(R.string.scroll_to_top_title),
                    summary = stringResource(R.string.scroll_to_top_hint),
                    checked = ScrollToTopSettings.enabled.value,
                    focusKey = "settings-scroll-to-top",
                    onToggle = {
                    ScrollToTopSettings.update(
                        context, !ScrollToTopSettings.enabled.value
                    )
                    }
                )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // ---------- Bottom bar customisation (round 57, items 1-3) ----------
            // Label mode, shape and height for the floating pill, bound
            // directly to the live BottomBarSettings state (not a remember
            // copy) so the bar over this very screen — and a backup
            // import — update at once. Tab order is changed on the bar
            // itself (long-press drag; MENU / long-OK menu on the TV
            // rail, which follows the same order). On TV only the reset
            // shows: label/shape/height are phone-bar geometry, the rail
            // keeps its own. Defaults reproduce the pre-round-57 bar.
            item(key = "settings-bottom-bar-custom") {
                val isTv = DeviceUtils.isTv(context)
                remember(context) { BottomBarSettings.ensureLoaded(context) }
                val bottomBarLabelMode = BottomBarSettings.labelMode.value
                val bottomBarShape = BottomBarSettings.shape.value
                val bottomBarHeightDp = BottomBarSettings.heightDp.value
                val bottomBarWidthPercent = BottomBarSettings.widthPercent.value
                val bottomBarCardExpanded = BottomBarSettings.settingsCardExpanded.value

                @Composable
                fun BottomBarChip(
                    label: String,
                    selected: Boolean,
                    modifier: Modifier,
                    onClick: () -> Unit
                ) = SettingsChoiceChip(label, selected, modifier, onClick)

                SettingsGroupCard {
                        // Round 58, item 5: collapsible card, like the
                        // Advanced section — header (title + hint +
                        // chevron) always shows, collapsed hides only
                        // the controls below. Round 84, item 3:
                        // closed on entry, resets on leaving Settings.
                        SettingsCardHeader(
                            icon = Icons.Default.DashboardCustomize,
                            title = stringResource(R.string.bottom_bar_custom_title),
                            summary = stringResource(
                                if (isTv) R.string.bottom_bar_custom_hint_tv
                                else R.string.bottom_bar_custom_hint),
                            focusKey = "settings-bottom-bar-header",
                            expanded = bottomBarCardExpanded,
                            onClick = {
                                BottomBarSettings.updateSettingsCardExpanded(
                                    context, !bottomBarCardExpanded
                                )
                            }
                        )
                        if (bottomBarCardExpanded && !isTv) {
                            SettingsSubSectionLabel(
                                stringResource(R.string.bottom_bar_labels_title),
                                Icons.Default.Label,
                                Modifier.padding(top = 16.dp, bottom = 8.dp))
                            // Round 76, item 9: chip widths follow
                            // label length (+ padding allowance) —
                            // four equal quarters clipped
                            // «بدون برچسب» to «دون برچسب» while
                            // «همه» sat in spare room. Works for
                            // fa and en labels alike; the chip's
                            // auto-fit text is the safety net.
                            val labelChips = listOf(
                                BottomBarLabelMode.AUTO to
                                    stringResource(R.string.bottom_bar_label_auto),
                                BottomBarLabelMode.SELECTED to
                                    stringResource(R.string.bottom_bar_label_selected),
                                BottomBarLabelMode.LABELED to
                                    stringResource(R.string.bottom_bar_label_labeled),
                                BottomBarLabelMode.UNLABELED to
                                    stringResource(R.string.bottom_bar_label_unlabeled)
                            )
                            Row(Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                labelChips.forEach { (mode, label) ->
                                    BottomBarChip(
                                        label = label,
                                        selected = bottomBarLabelMode == mode,
                                        modifier = Modifier.weight(
                                            (label.length + 4).toFloat()
                                        )
                                    ) {
                                        BottomBarSettings.updateLabelMode(
                                            context, mode
                                        )
                                    }
                                }
                            }
                            SettingsSubSectionLabel(
                                stringResource(R.string.bottom_bar_shape_title),
                                Icons.Default.Interests,
                                Modifier.padding(top = 16.dp, bottom = 8.dp))
                            Row(Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                BottomBarChip(
                                    label = stringResource(R.string.bottom_bar_shape_pill),
                                    selected = bottomBarShape == BottomBarShape.PILL,
                                    modifier = Modifier.weight(1f)
                                ) { BottomBarSettings.updateShape(context, BottomBarShape.PILL) }
                                BottomBarChip(
                                    label = stringResource(R.string.bottom_bar_shape_rounded),
                                    selected = bottomBarShape == BottomBarShape.ROUNDED,
                                    modifier = Modifier.weight(1f)
                                ) { BottomBarSettings.updateShape(context, BottomBarShape.ROUNDED) }
                                BottomBarChip(
                                    label = stringResource(R.string.bottom_bar_shape_squarer),
                                    selected = bottomBarShape == BottomBarShape.SQUARER,
                                    modifier = Modifier.weight(1f)
                                ) { BottomBarSettings.updateShape(context, BottomBarShape.SQUARER) }
                                BottomBarChip(
                                    label = stringResource(R.string.bottom_bar_shape_square),
                                    selected = bottomBarShape == BottomBarShape.SQUARE,
                                    modifier = Modifier.weight(1f)
                                ) { BottomBarSettings.updateShape(context, BottomBarShape.SQUARE) }
                            }
                            Row(Modifier.fillMaxWidth().padding(top = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                BottomBarChip(
                                    label = stringResource(R.string.bottom_bar_shape_cut),
                                    selected = bottomBarShape == BottomBarShape.CUT,
                                    modifier = Modifier.weight(1f)
                                ) { BottomBarSettings.updateShape(context, BottomBarShape.CUT) }
                                BottomBarChip(
                                    label = stringResource(R.string.bottom_bar_shape_leaf),
                                    selected = bottomBarShape == BottomBarShape.LEAF,
                                    modifier = Modifier.weight(1f)
                                ) { BottomBarSettings.updateShape(context, BottomBarShape.LEAF) }
                                BottomBarChip(
                                    label = stringResource(R.string.bottom_bar_shape_hexagon),
                                    selected = bottomBarShape == BottomBarShape.HEXAGON,
                                    modifier = Modifier.weight(1f)
                                ) { BottomBarSettings.updateShape(context, BottomBarShape.HEXAGON) }
                                BottomBarChip(
                                    label = stringResource(R.string.bottom_bar_shape_slanted),
                                    selected = bottomBarShape == BottomBarShape.SLANTED,
                                    modifier = Modifier.weight(1f)
                                ) { BottomBarSettings.updateShape(context, BottomBarShape.SLANTED) }
                            }
                            Row(Modifier.fillMaxWidth().padding(top = 14.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                SettingsSubSectionLabel(
                                    stringResource(R.string.bottom_bar_height_title),
                                    Icons.Default.Height,
                                    Modifier.weight(1f))
                                Text(bottomBarHeightDp.toString().localizeDigits(language),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clip(CircleShape)
                                        .background(chromePillColor())
                                        .padding(horizontal = 10.dp, vertical = 3.dp))
                            }
                            Slider(
                                value = bottomBarHeightDp.toFloat(),
                                onValueChange = {
                                    BottomBarSettings.updateHeightDp(context, it)
                                },
                                valueRange = BottomBarLogic.MIN_HEIGHT_DP.toFloat()..
                                BottomBarLogic.MAX_HEIGHT_DP.toFloat(),
                                steps = (BottomBarLogic.MAX_HEIGHT_DP -
                                    BottomBarLogic.MIN_HEIGHT_DP) /
                                BottomBarLogic.HEIGHT_STEP_DP - 1,
                                modifier = Modifier.fillMaxWidth()
                            )
                            // Round 58, item 3: width as a percent of
                            // the space inside the edge margins,
                            // centred; 100% is the full-width pill.
                            Row(Modifier.fillMaxWidth().padding(top = 14.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                SettingsSubSectionLabel(
                                    stringResource(R.string.bottom_bar_width_title),
                                    Icons.Default.SwapHoriz,
                                    Modifier.weight(1f))
                                Text(
                                    (if (language == "fa")
                                        "$bottomBarWidthPercent٪"
                                        else "$bottomBarWidthPercent%")
                                        .localizeDigits(language),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clip(CircleShape)
                                        .background(chromePillColor())
                                        .padding(horizontal = 10.dp, vertical = 3.dp))
                            }
                            Slider(
                                value = bottomBarWidthPercent.toFloat(),
                                onValueChange = {
                                    BottomBarSettings.updateWidthPercent(context, it)
                                },
                                valueRange = BottomBarLogic.MIN_WIDTH_PERCENT.toFloat()..
                                BottomBarLogic.MAX_WIDTH_PERCENT.toFloat(),
                                steps = (BottomBarLogic.MAX_WIDTH_PERCENT -
                                    BottomBarLogic.MIN_WIDTH_PERCENT) /
                                BottomBarLogic.WIDTH_STEP_PERCENT - 1,
                                modifier = Modifier.fillMaxWidth()
                            )
                            // Round 81, item 10: liquid-glass lens
                            // style, default OFF. Phone bar only
                            // (this whole block is !isTv); bound to
                            // the live BottomBarSettings state like
                            // the controls above, so the bar over
                            // this screen updates at once.
                            Spacer(Modifier.height(8.dp))
                            SettingsToggleRow(
                                title = stringResource(
                                    R.string.bottom_bar_lens_title
                                ),
                                hint = stringResource(
                                    R.string.bottom_bar_lens_hint
                                ),
                                checked =
                                    BottomBarSettings.liquidGlassLens.value,
                                focusKey = "settings-bottom-bar-lens",
                                icon = Icons.Default.ZoomIn
                            ) {
                                BottomBarSettings.updateLiquidGlassLens(
                                    context, it
                                )
                            }
                        }
                        if (bottomBarCardExpanded) Row(Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End) {
                            TextButton(
                                onClick = { BottomBarSettings.resetAll(context) },
                                modifier = Modifier.tvFocusItem("settings-bottom-bar-reset")
                                    .tvFocusBorder(CircleShape)
                            ) {
                                Text(stringResource(R.string.reset_defaults))
                            }
                        }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // ---------- Section visibility (round 71, item 7; round 72) ----------
            // Hide/show Similar titles (details), the Search
            // countries row, the Explore carousel and the Live TV
            // categories surfaces (main button + chips under the
            // network search), bound directly to the live
            // SectionVisibilitySettings state (not a remember copy) so
            // the gated surfaces — and a backup import — update at
            // once, exactly like the card-display card above. Defaults
            // reproduce the previous look (all shown); hiding a
            // section never removes the feature. Shown on TV too:
            // these surfaces exist there. Round 72: the card itself is
            // collapsible like the card-display card (header + chevron
            // always show, collapsed hides only the toggles; round 84,
            // item 3: closed on entry, resets on leaving Settings).
            item(key = "settings-section-visibility") {
                remember(context) { SectionVisibilitySettings.ensureLoaded(context) }
                val showSimilarTitles = SectionVisibilitySettings.showSimilarTitles.value
                val showSearchCountries = SectionVisibilitySettings.showSearchCountries.value
                val showExploreCarousel = SectionVisibilitySettings.showExploreCarousel.value
                val showLiveTvCategoryButton = SectionVisibilitySettings.showLiveTvCategoryButton.value
                val showLiveTvCategoryChips = SectionVisibilitySettings.showLiveTvCategoryChips.value
                val sectionVisibilityCardExpanded =
                SectionVisibilitySettings.settingsCardExpanded.value

                @Composable
                fun SectionVisibilityToggle(
                    titleRes: Int,
                    hintRes: Int,
                    checked: Boolean,
                    focusKey: String,
                    icon: androidx.compose.ui.graphics.vector.ImageVector,
                    onToggle: (Boolean) -> Unit
                ) = SettingsToggleRow(
                    title = stringResource(titleRes),
                    hint = stringResource(hintRes),
                    checked = checked,
                    focusKey = focusKey,
                    icon = icon,
                    onToggle = onToggle
                )

                SettingsGroupCard {
                        SettingsCardHeader(
                            icon = Icons.Default.Visibility,
                            title = stringResource(R.string.section_display_title),
                            summary = stringResource(R.string.section_display_hint),
                            focusKey = "settings-section-visibility-header",
                            expanded = sectionVisibilityCardExpanded,
                            onClick = {
                                SectionVisibilitySettings.updateSettingsCardExpanded(
                                    context, !sectionVisibilityCardExpanded
                                )
                            }
                        )
                        if (sectionVisibilityCardExpanded) {
                            Spacer(modifier = Modifier.height(6.dp))
                            SectionVisibilityToggle(
                                titleRes = R.string.show_similar_titles_title,
                                hintRes = R.string.show_similar_titles_hint,
                                checked = showSimilarTitles,
                                focusKey = "settings-show-similar-titles",
                                icon = Icons.Default.Recommend
                            ) { SectionVisibilitySettings.updateShowSimilarTitles(context, it) }
                            SectionVisibilityToggle(
                                titleRes = R.string.show_search_countries_title,
                                hintRes = R.string.show_search_countries_hint,
                                checked = showSearchCountries,
                                focusKey = "settings-show-search-countries",
                                icon = Icons.Default.Public
                            ) { SectionVisibilitySettings.updateShowSearchCountries(context, it) }
                            SectionVisibilityToggle(
                                titleRes = R.string.show_explore_carousel_title,
                                hintRes = R.string.show_explore_carousel_hint,
                                checked = showExploreCarousel,
                                focusKey = "settings-show-explore-carousel",
                                icon = Icons.Default.ViewCarousel
                            ) { SectionVisibilitySettings.updateShowExploreCarousel(context, it) }
                            SectionVisibilityToggle(
                                titleRes = R.string.show_live_tv_category_button_title,
                                hintRes = R.string.show_live_tv_category_button_hint,
                                checked = showLiveTvCategoryButton,
                                focusKey = "settings-show-live-tv-category-button",
                                icon = Icons.Default.LiveTv
                            ) { SectionVisibilitySettings.updateShowLiveTvCategoryButton(context, it) }
                            SectionVisibilityToggle(
                                titleRes = R.string.show_live_tv_category_chips_title,
                                hintRes = R.string.show_live_tv_category_chips_hint,
                                checked = showLiveTvCategoryChips,
                                focusKey = "settings-show-live-tv-category-chips",
                                icon = Icons.Default.PlaylistPlay
                            ) { SectionVisibilitySettings.updateShowLiveTvCategoryChips(context, it) }
                        }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // ---------- Hide status + navigation bar (round 53, item 2) ----------
            // Phone only, default OFF: immersive app-wide, edge swipe
            // reveals the bars transiently (see SystemBars). Bound directly
            // to the live SystemBars state (not a remember copy) so a backup
            // import flips this switch too, and MainActivity applies the
            // change the moment it is toggled here. Hidden on TV, where
            // SystemBars.apply is a no-op.
            if (!DeviceUtils.isTv(context)) {
                item(key = "settings-hide-system-bars") {
                remember(context) { SystemBars.ensureLoaded(context) }
                val hideSystemBarsEnabled by SystemBars.hidden
                SettingsToggleCard(
                    icon = Icons.Default.Fullscreen,
                    title = stringResource(R.string.hide_system_bars_title),
                    summary = stringResource(R.string.hide_system_bars_hint),
                    checked = hideSystemBarsEnabled,
                    focusKey = "settings-hide-system-bars",
                    onToggle = {
                    SystemBars.update(context, !hideSystemBarsEnabled)
                    }
                )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // ---------- App lock (phone's own fingerprint / face / PIN) ----------
            item(key = "settings-app-lock") {
                // Round 93 audit: with no device lock the summary
                // says so up front (the toggle still explains on
                // tap and stays off — never a fake lock). Re-read
                // on every Settings entry/refresh, so setting a
                // PIN in phone Settings and coming back updates it.
                val appLockAvailable = remember(refreshKey, appLockEnabled) {
                    AppLock.canAuthenticate(context)
                }
                SettingsToggleCard(
                    icon = Icons.Default.Lock,
                    title = stringResource(R.string.app_lock_title),
                    summary = stringResource(
                        if (appLockAvailable || appLockEnabled) {
                            R.string.app_lock_hint
                        } else {
                            R.string.app_lock_hint_no_device_lock
                        }
                    ),
                    checked = appLockEnabled,
                    focusKey = "settings-app-lock",
                    onToggle = {
                    if (appLockEnabled) {
                        appLockEnabled = false
                        StorageUtils.setAppLockEnabled(context, false)
                    } else {
                        // Only enable when the phone can actually authenticate;
                        // otherwise explain that a device lock must be set first
                        // and leave the toggle off (never lock the user out).
                        val activity = context as? FragmentActivity
                        if (activity != null && AppLock.canAuthenticate(activity)) {
                            appLockEnabled = true
                            StorageUtils.setAppLockEnabled(context, true)
                        } else {
                            showNoDeviceLockDialog = true
                        }
                    }
                    }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            // ---------- Hide in recent apps (blank thumbnail, no screenshots) ----------
            item(key = "settings-hide-in-recents") {
                SettingsToggleCard(
                    icon = Icons.Default.VisibilityOff,
                    title = stringResource(R.string.hide_in_recents_title),
                    summary = stringResource(R.string.hide_in_recents_hint),
                    checked = hideInRecentsEnabled,
                    focusKey = "settings-hide-in-recents",
                    onToggle = {
                    hideInRecentsEnabled = !hideInRecentsEnabled
                    StorageUtils.setHideInRecentsEnabled(context, hideInRecentsEnabled)
                    // Apply immediately to this activity; the player applies the
                    // persisted setting in its own onCreate.
                    (context as? android.app.Activity)?.let { AppLock.applyHideInRecents(it) }
                    }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            // ---------- Panic button in the player (round 8, item 5) ----------
            // Saves the current position and closes the app completely (removes
            // it from recents). The player re-reads this pref on resume, so
            // turning it off hides the icon the next time the player is
            // foregrounded; turning it on shows it again.
            item(key = "settings-panic-button") {
                SettingsToggleCard(
                    icon = Icons.Default.ExitToApp,
                    title = stringResource(R.string.panic_button_title),
                    summary = stringResource(R.string.panic_button_hint),
                    checked = panicButtonEnabled,
                    focusKey = "settings-panic-button",
                    onToggle = {
                        panicButtonEnabled = !panicButtonEnabled
                        PanicButton.setPanicButtonEnabled(context, panicButtonEnabled)
                    }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            // ---------- Reset to defaults ----------
            item(key = "settings-reset") {
                SettingsNavigationCard(
                    icon = Icons.Default.Refresh,
                    title = stringResource(R.string.reset_defaults),
                    summary = stringResource(R.string.reset_defaults_hint),
                    onClick = { showResetDialog = true },
                    modifier = Modifier.tvFocusItem("settings-reset")
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            // ---------- Erase all app data (round 74, item 2) ----------
            // Right after reset-to-defaults: the strongest action
            // sits deepest, and its two-step confirmation (below)
            // spells out exactly what goes.
            item(key = "settings-wipe-all-data") {
                SettingsNavigationCard(
                    icon = Icons.Default.DeleteForever,
                    title = stringResource(R.string.wipe_all_data),
                    summary = stringResource(R.string.wipe_all_data_hint),
                    onClick = { showWipeDataDialog = true },
                    modifier = Modifier.tvFocusItem("settings-wipe-all-data"),
                    destructive = true
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            // ---------- About (round 85, item 4) ----------
            // Collapsible card closing Advanced: the installed
            // version (moved here from the round-82 read-only
            // card, Persian digits in the Persian UI) plus the
            // GitHub update check (phone only, like Backup — TV
            // keeps the version display). Closed on entry and
            // reset on leaving Settings, like the other
            // collapsibles; search/notice arrival expands it.
            item(key = "settings-about") {
                SettingsGroupCard {
                    SettingsCardHeader(
                        icon = Icons.Default.Info,
                        title = stringResource(
                            R.string.settings_about_title
                        ),
                        summary = stringResource(
                            R.string.settings_about_summary
                        ),
                        focusKey = "settings-about-header",
                        expanded = aboutExpanded,
                        onClick = { aboutExpanded = !aboutExpanded }
                    )
                    if (aboutExpanded) {
                        Spacer(modifier = Modifier.height(6.dp))
                        SettingsCardHeader(
                            icon = Icons.Default.Info,
                            title = stringResource(
                                R.string.settings_version_title
                            ),
                            summary = BuildConfig.VERSION_NAME
                                .localizeDigits(language)
                        )
                        if (!DeviceUtils.isTv(context)) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { checkForUpdate() },
                                enabled = !updateChecking &&
                                    !updateDownloading,
                                modifier = Modifier.fillMaxWidth()
                                    .tvFocusItem("settings-update-check")
                                    .tvFocusBorder(CircleShape)
                            ) {
                                if (updateChecking) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(
                                        modifier = Modifier.width(8.dp)
                                    )
                                    Text(
                                        stringResource(
                                            R.string.update_checking
                                        )
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(
                                        modifier = Modifier.width(8.dp)
                                    )
                                    Text(
                                        stringResource(
                                            R.string.update_check_button
                                        )
                                    )
                                }
                            }
                            Spacer(
                                modifier = Modifier.height(10.dp)
                            )
                            // View project on GitHub: opens the
                            // public repository page once the
                            // owner/repo constant is filled in;
                            // until then disabled with an honest
                            // hint, never a fake link.
                            OutlinedButton(
                                onClick = {
                                    AppUpdateChecker
                                        .openRepository(context)
                                },
                                enabled = AppUpdateConfig
                                    .isConfigured,
                                modifier = Modifier.fillMaxWidth()
                                    .tvFocusItem(
                                        "settings-about-github"
                                    )
                                    .tvFocusBorder(CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default
                                        .OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(
                                    modifier = Modifier.width(8.dp)
                                )
                                Text(
                                    stringResource(
                                        R.string
                                            .about_view_github_button
                                    )
                                )
                            }
                            if (!AppUpdateConfig.isConfigured) {
                                Text(
                                    text = stringResource(
                                        R.string
                                            .about_github_not_configured
                                    ),
                                    style = MaterialTheme.typography
                                        .bodyMedium,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant,
                                    modifier = Modifier
                                        .padding(top = 10.dp)
                                )
                            }
                            val result = updateResult
                            val statusText = when {
                                updateDownloading -> {
                                    val percent =
                                        updateDownloadPercent
                                    if (percent != null) {
                                        stringResource(
                                            R.string.about_update_downloading_percent,
                                            percent.toString()
                                                .localizeDigits(language)
                                        )
                                    } else {
                                        stringResource(
                                            R.string
                                                .update_downloading_unknown
                                        )
                                    }
                                }
                                updateDownloadFailed -> stringResource(
                                    R.string.about_update_download_failed
                                )
                                updateInstallFailed -> stringResource(
                                    R.string.about_update_install_failed
                                )
                                result is AppUpdateResult
                                    .NotConfigured -> stringResource(
                                    R.string.update_not_configured
                                )
                                result is AppUpdateResult.Failed ->
                                    stringResource(
                                        R.string.update_check_failed
                                    )
                                result is AppUpdateResult.UpToDate ->
                                    stringResource(
                                        R.string.update_up_to_date,
                                        result.latestVersion
                                            .localizeDigits(language)
                                    )
                                result is AppUpdateResult
                                    .UpdateAvailable ->
                                    if (result.release
                                            .apkDownloadUrl == null
                                    ) {
                                        stringResource(
                                            R.string.about_update_no_apk,
                                            result.release.versionName
                                                .localizeDigits(language)
                                        )
                                    } else {
                                        stringResource(
                                            R.string.update_available,
                                            result.release.versionName
                                                .localizeDigits(language)
                                        )
                                    }
                                else -> null
                            }
                            if (statusText != null) {
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography
                                        .bodyMedium,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant,
                                    modifier = Modifier
                                        .padding(top = 10.dp)
                                )
                            }
                            if (result is AppUpdateResult
                                    .UpdateAvailable &&
                                result.release.apkDownloadUrl != null
                            ) {
                                Spacer(
                                    modifier = Modifier.height(10.dp)
                                )
                                Button(
                                    onClick = {
                                        if (downloadedApkPath != null) {
                                            installDownloadedApk()
                                        } else {
                                            downloadAndInstall(
                                                result.release
                                            )
                                        }
                                    },
                                    enabled = !updateDownloading &&
                                        !updateChecking,
                                    modifier = Modifier.fillMaxWidth()
                                        .tvFocusItem(
                                            "settings-update-install"
                                        )
                                        .tvFocusBorder(CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default
                                            .Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(
                                        modifier = Modifier.width(8.dp)
                                    )
                                    Text(
                                        stringResource(
                                            if (downloadedApkPath != null) {
                                                R.string
                                                    .update_install_button
                                            } else {
                                                R.string
                                                    .update_download_install_button
                                            }
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } // end Advanced section (round 56, item 5; round 75 audit)

        item(key = "settings-bottom-space") { Spacer(modifier = Modifier.height(24.dp)) }
        } // end blank-query list (round 75 search)
    }

    // ---------- Dialogs ----------

    // Round 85, item 4: unknown-sources grant for installing the
    // downloaded update. Confirm opens the system screen; the
    // downloaded file is kept, so Install works on return.
    if (showInstallPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showInstallPermissionDialog = false },
            title = {
                DialogTitle(
                    stringResource(R.string.update_permission_title),
                    Icons.Default.Download
                )
            },
            text = {
                Text(stringResource(R.string.update_permission_text))
            },
            confirmButton = {
                TextButton(onClick = {
                    showInstallPermissionDialog = false
                    if (!AppUpdateChecker
                            .openInstallPermissionSettings(context)
                    ) {
                        updateInstallFailed = true
                    }
                }) {
                    Text(
                        stringResource(
                            R.string.update_permission_open_button
                        )
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showInstallPermissionDialog = false
                }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Automatic backup custom interval (round 81, item 8): whole
    // hours within AutoBackup's bounds; Persian digits accepted.
    if (showAutoBackupCustomDialog) {
        var customInput by remember {
            mutableStateOf(
                autoBackupSettings.intervalHours.toString().localizeDigits(language)
            )
        }
        val parsedHours = AutoBackup.parseCustomIntervalHours(customInput)
        val minLabel = AutoBackup.MIN_INTERVAL_HOURS.toString().localizeDigits(language)
        val maxLabel = AutoBackup.MAX_INTERVAL_HOURS.toString().localizeDigits(language)
        val customInputError = customInput.isNotBlank() && parsedHours == null
        AlertDialog(
            onDismissRequest = { showAutoBackupCustomDialog = false },
            title = {
                DialogTitle(
                    stringResource(R.string.auto_backup_custom_title),
                    Icons.Default.Schedule
                )
            },
            text = {
                OutlinedTextField(
                    value = customInput,
                    onValueChange = { customInput = it },
                    label = {
                        Text(stringResource(R.string.auto_backup_custom_label))
                    },
                    singleLine = true,
                    isError = customInputError,
                    supportingText = {
                        Text(
                            stringResource(
                                if (customInputError) {
                                    R.string.auto_backup_custom_error
                                } else {
                                    R.string.auto_backup_custom_hint
                                },
                                minLabel, maxLabel
                            )
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    )
                )
            },
            confirmButton = {
                TextButton(
                    enabled = parsedHours != null,
                    onClick = {
                        autoBackupSettings =
                            autoBackupSettings.copy(intervalHours = parsedHours!!)
                        AutoBackup.update(context, autoBackupSettings)
                        showAutoBackupCustomDialog = false
                    }
                ) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showAutoBackupCustomDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }

    // Automatic backup time of day (round 81, item 8).
    if (showAutoBackupTimeDialog) {
        val timeState = rememberTimePickerState(
            initialHour = autoBackupSettings.timeMinutes / 60,
            initialMinute = autoBackupSettings.timeMinutes % 60,
            is24Hour = android.text.format.DateFormat.is24HourFormat(context)
        )
        AlertDialog(
            onDismissRequest = { showAutoBackupTimeDialog = false },
            title = {
                DialogTitle(
                    stringResource(R.string.auto_backup_time_title),
                    Icons.Default.Schedule
                )
            },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        autoBackupSettings = autoBackupSettings.copy(
                            timeMinutes = timeState.hour * 60 + timeState.minute
                        )
                        AutoBackup.update(context, autoBackupSettings)
                        showAutoBackupTimeDialog = false
                    }
                ) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showAutoBackupTimeDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }

    // Encrypted backup export (round 53, item 6): set + confirm the
    // password first, then the SAF picker chooses where the .npbak
    // file goes. The fields are masked; the password is handed to
    // pendingExportPassword and cleared by the launcher callback.
    if (showEncryptedExportDialog) {
        var password by remember { mutableStateOf("") }
        var confirmPassword by remember { mutableStateOf("") }
        // Round 54, item 3: strength rules for a NEW encrypted backup,
        // shown met/unmet live; Export stays disabled until every rule
        // passes AND the confirmation matches, so a weak password
        // cannot be chosen at all. (Import has no rules — an existing
        // file opens with whatever password it was created with.)
        val metRules = BackupPasswordRules.metRules(password)
        val allRulesMet = metRules.size == BackupPasswordRules.ALL.size
        val passwordsMatch = password.isNotEmpty() && password == confirmPassword
        AlertDialog(
            onDismissRequest = { showEncryptedExportDialog = false },
            title = { DialogTitle(stringResource(R.string.backup_encrypted_title), Icons.Default.Lock) },
            text = {
                Column {
                    Text(stringResource(R.string.backup_encrypted_export_message))
                    Spacer(modifier = Modifier.height(12.dp))
                    BackupPasswordField(
                        value = password,
                        onValueChange = { password = it },
                        labelRes = R.string.backup_password_label,
                        imeAction = ImeAction.Next
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.backup_password_rules_title),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    BackupPasswordRules.ALL.forEach { rule ->
                        val met = rule in metRules
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Icon(
                                imageVector = if (met) Icons.Default.Check
                                    else Icons.Default.Close,
                                contentDescription = null,
                                tint = if (met) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = when (rule) {
                                    BackupPasswordRules.Rule.LENGTH -> stringResource(
                                        R.string.backup_password_rule_length,
                                        BackupCrypto.MIN_PASSWORD_LENGTH
                                    ).localizeDigits(language)
                                    BackupPasswordRules.Rule.LETTER ->
                                        stringResource(R.string.backup_password_rule_letter)
                                    BackupPasswordRules.Rule.DIGIT ->
                                        stringResource(R.string.backup_password_rule_digit)
                                    BackupPasswordRules.Rule.SYMBOL ->
                                        stringResource(R.string.backup_password_rule_symbol)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (met) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    BackupPasswordField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        labelRes = R.string.backup_password_confirm_label,
                        imeAction = ImeAction.Done,
                        isError = confirmPassword.isNotEmpty() && !passwordsMatch
                    )
                    if (confirmPassword.isNotEmpty() && !passwordsMatch) {
                        Text(
                            text = stringResource(R.string.backup_password_mismatch),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingExportPassword = password
                        showEncryptedExportDialog = false
                        encryptedExportLauncher.launch(
                            BackupUtils.encryptedBackupFileName()
                        )
                    },
                    enabled = allRulesMet && passwordsMatch,
                    modifier = Modifier.tvFocusBorder(CircleShape)
                ) {
                    Text(stringResource(R.string.backup_export))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEncryptedExportDialog = false },
                    modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(CircleShape)) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Encrypted backup import (round 53, item 6): the picked file was
    // detected as encrypted, so ask for its password and decrypt
    // before anything is imported. A wrong password keeps the dialog
    // open for another try and touches no data. No strength rules
    // here (round 54, item 3): the file must open with whatever
    // password it was created with, even a pre-rules 6-character one.
    if (showEncryptedImportDialog) {
        var password by remember { mutableStateOf("") }
        var wrongPassword by remember { mutableStateOf(false) }
        var isDecrypting by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = {
                if (!isDecrypting) {
                    showEncryptedImportDialog = false
                    pendingEncryptedImportText = null
                }
            },
            title = { DialogTitle(stringResource(R.string.backup_encrypted_title), Icons.Default.Lock) },
            text = {
                Column {
                    Text(stringResource(R.string.backup_encrypted_import_message))
                    Spacer(modifier = Modifier.height(12.dp))
                    BackupPasswordField(
                        value = password,
                        onValueChange = { password = it; wrongPassword = false },
                        labelRes = R.string.backup_password_label,
                        imeAction = ImeAction.Done,
                        enabled = !isDecrypting,
                        isError = wrongPassword
                    )
                    if (wrongPassword) {
                        Text(
                            text = stringResource(R.string.backup_password_wrong),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    if (isDecrypting) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(top = 12.dp).size(24.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val envelopeText = pendingEncryptedImportText
                        if (envelopeText == null) {
                            showEncryptedImportDialog = false
                            return@TextButton
                        }
                        isDecrypting = true
                        backupScope.launch {
                            val result = withContext(Dispatchers.IO) {
                                BackupUtils.decryptBackupJson(envelopeText, password)
                            }
                            isDecrypting = false
                            when (result) {
                                is BackupCrypto.DecryptResult.Success -> {
                                    showEncryptedImportDialog = false
                                    pendingEncryptedImportText = null
                                    importPlainText(result.plainJson)
                                }
                                BackupCrypto.DecryptResult.WrongPassword ->
                                    wrongPassword = true
                                BackupCrypto.DecryptResult.UnsupportedVersion -> {
                                    showEncryptedImportDialog = false
                                    pendingEncryptedImportText = null
                                    Toast.makeText(
                                        context,
                                        context.getString(
                                            R.string.backup_encrypted_unsupported
                                        ),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                                BackupCrypto.DecryptResult.Malformed -> {
                                    showEncryptedImportDialog = false
                                    pendingEncryptedImportText = null
                                    showImportResult(
                                        BackupUtils.BackupImportResult.Failure(
                                            R.string.backup_import_failed
                                        )
                                    )
                                }
                            }
                        }
                    },
                    enabled = !isDecrypting && password.isNotEmpty(),
                    modifier = Modifier.tvFocusBorder(CircleShape)
                ) {
                    Text(stringResource(R.string.backup_import))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showEncryptedImportDialog = false
                        pendingEncryptedImportText = null
                    },
                    enabled = !isDecrypting,
                    modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(CircleShape)
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { DialogTitle(stringResource(R.string.reset_settings_title), Icons.Default.Refresh) },
            text = { Text(stringResource(R.string.reset_settings_message)) },
            confirmButton = {
                TextButton(onClick = {
                    resetToDefaults()
                    showResetDialog = false
                }, modifier = Modifier.tvFocusBorder(CircleShape)) {
                    Text(stringResource(R.string.reset))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false },
                    modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(CircleShape)) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Round 74, item 2 — erase all app data, step 1 of 2: exactly
    // what is erased, that the app restarts as a fresh install, and
    // that exported backup files stay. «ادامه»/Continue only moves
    // to the final confirmation; cancel changes nothing.
    if (showWipeDataDialog) {
        AlertDialog(
            onDismissRequest = { showWipeDataDialog = false },
            title = { DialogTitle(stringResource(R.string.wipe_all_data), Icons.Default.DeleteForever, destructive = true) },
            text = { Text(stringResource(R.string.wipe_all_data_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showWipeDataDialog = false
                    showWipeDataFinalDialog = true
                }, modifier = Modifier.tvFocusBorder(CircleShape)) {
                    Text(stringResource(R.string.wipe_all_data_continue))
                }
            },
            dismissButton = {
                TextButton(onClick = { showWipeDataDialog = false },
                    modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(CircleShape)) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Step 2 of 2: the final, explicit confirm. Only this button
    // erases; on success the system kills/restarts the app fresh
    // (see AppDataWipe), so there is no success toast to show — a
    // toast appears only when the wipe could not run at all.
    if (showWipeDataFinalDialog) {
        AlertDialog(
            onDismissRequest = { showWipeDataFinalDialog = false },
            title = { DialogTitle(stringResource(R.string.wipe_all_data_final_title), Icons.Default.DeleteForever, destructive = true) },
            text = { Text(stringResource(R.string.wipe_all_data_final_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showWipeDataFinalDialog = false
                    if (!AppDataWipe.wipeAllAppData(context)) {
                        Toast.makeText(
                            context,
                            context.getString(R.string.wipe_all_data_failed),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }, modifier = Modifier.tvFocusBorder(CircleShape)) {
                    Text(stringResource(R.string.wipe_all_data_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showWipeDataFinalDialog = false },
                    modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(CircleShape)) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showClearCacheDialog) {
        AlertDialog(
            onDismissRequest = { showClearCacheDialog = false },
            title = { DialogTitle(stringResource(R.string.clear_cache_dialog_title), Icons.Default.DeleteSweep, destructive = true) },
            text = { Text(stringResource(R.string.clear_cache_dialog_message)) },
            confirmButton = {
                TextButton(onClick = {
                    clearCache()
                    showClearCacheDialog = false
                }, modifier = Modifier.tvFocusBorder(CircleShape)) {
                    Text(stringResource(R.string.clear_all))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheDialog = false },
                    modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(CircleShape)) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showClearWatchedEpisodesDialog) {
        AlertDialog(
            onDismissRequest = { showClearWatchedEpisodesDialog = false },
            title = { DialogTitle(stringResource(R.string.clear_watched_title), Icons.Default.CheckCircle) },
            text = { Text(stringResource(R.string.clear_watched_message)) },
            confirmButton = {
                TextButton(onClick = {
                    clearWatchedEpisodes()
                    showClearWatchedEpisodesDialog = false
                }, modifier = Modifier.tvFocusBorder(CircleShape)) {
                    Text(stringResource(R.string.clear_all))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearWatchedEpisodesDialog = false },
                    modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(CircleShape)) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // No device lock: App lock cannot be enabled until the phone itself has
    // a screen lock (PIN / pattern / password / fingerprint).
    if (showNoDeviceLockDialog) {
        AlertDialog(
            onDismissRequest = { showNoDeviceLockDialog = false },
            title = { DialogTitle(stringResource(R.string.app_lock_no_device_lock_title), Icons.Default.Lock) },
            text = { Text(stringResource(R.string.app_lock_no_device_lock_message)) },
            confirmButton = {
                TextButton(onClick = { showNoDeviceLockDialog = false },
                    modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(CircleShape)) {
                    Text(stringResource(R.string.ok))
                }
            }
        )
    }

}

/**
 * Masked password field for the encrypted-backup dialogs (round 53,
 * item 6), with a show/hide eye. The value is plain dialog state —
 * never persisted anywhere.
 */
@Composable
private fun BackupPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    labelRes: Int,
    imeAction: ImeAction,
    enabled: Boolean = true,
    isError: Boolean = false
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(labelRes)) },
        singleLine = true,
        enabled = enabled,
        isError = isError,
        visualTransformation = if (visible) VisualTransformation.None
            else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction
        ),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    imageVector = if (visible) Icons.Default.VisibilityOff
                        else Icons.Default.Visibility,
                    contentDescription = null
                )
            }
        },
        modifier = Modifier.fillMaxWidth()
    )
}
