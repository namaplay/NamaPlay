package com.namaplay.app.utils

import android.content.Context
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.namaplay.app.BuildConfig
import com.namaplay.app.components.ExploreTabOrderStore
import com.namaplay.app.components.FilterPillOrderStore
import com.namaplay.app.components.LiveTvFilterOrderStore
import com.namaplay.app.components.SearchCountryOrderStore
import com.namaplay.app.R
import com.namaplay.app.data.model.ConnectionTimeoutPreset
import com.namaplay.app.data.model.FavoriteChannel
import com.namaplay.app.data.model.FavoriteGroup
import com.namaplay.app.data.model.FavoriteGroupOrder
import com.namaplay.app.data.model.FavoriteItem
import com.namaplay.app.data.model.FavoritesSort
import com.namaplay.app.data.model.mergeFavoritesForBackup
import com.namaplay.app.data.model.FontSettings
import com.namaplay.app.data.model.PlaybackRecord
import com.namaplay.app.data.model.SeriesLinkSelection
import com.namaplay.app.data.model.SubtitleSettings
import com.namaplay.app.data.model.VideoPlayerSettings
import com.namaplay.app.data.model.WatchedEpisode
import com.namaplay.app.data.repository.ServerSettingsRepository
import com.namaplay.app.notifications.FollowedSeries
import com.namaplay.app.notifications.FollowedSeriesStore
import com.namaplay.app.notifications.NewEpisodeNotifications
import com.namaplay.app.ui.theme.ThemeManager
import com.namaplay.app.ui.theme.ThemeMode
import com.namaplay.app.ui.theme.ThemeSettings
import com.namaplay.app.ui.theme.VisualStyle
import com.namaplay.app.ui.theme.supportedThemeColor
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale

/**
 * Round 37 — full local backup (device-only, no account).
 *
 * One plain, human-readable JSON file, written/read through the Storage
 * Access Framework (the Settings screen launches CreateDocument /
 * OpenDocument). The file carries [BACKUP_FORMAT_VERSION] plus the app
 * version that wrote it, so a future format can be rejected cleanly
 * instead of decoded into garbage.
 *
 * Import rules (see [importBackupJson]):
 * - Validate FIRST: the whole file is parsed and decoded before a single
 *   byte of local data is touched, so a bad / corrupt / wrong-version
 *   file can never wipe or half-replace anything.
 * - Collections MERGE: missing items are added, existing items are kept,
 *   duplicates are dropped by the natural key each store already uses.
 * - Settings OVERWRITE: an imported settings section replaces the local
 *   one (a section absent from the file is left alone).
 * - No secrets: the only server data in the file is the catalogue server
 *   choice + timeout preset + the two server origin URLs, and
 *   [ServerSettings.normalizeEditableUrl] forbids userinfo / paths /
 *   queries in those URLs by construction — there are no API keys,
 *   tokens or credentials anywhere in this app's persisted state.
 */
object BackupUtils {
    private const val TAG = "BackupUtils"

    /** Bump when the file layout changes; older files are then rejected, never guessed at. */
    const val BACKUP_FORMAT_VERSION = 1

    // encodeDefaults MUST stay true (round 54, item 4 — the import
    // regression): BackupData.formatVersion's default IS the current
    // version, so with the Json default (encodeDefaults = false) every
    // export silently omitted "formatVersion" and import then rejected
    // its own file as unreadable — plain and encrypted alike, since the
    // encrypted file wraps this same JSON. Writing every field also
    // keeps the file self-describing for hand inspection.
    private val backupJson = Json {
        ignoreUnknownKeys = true
        // A legacy/hand-edited null for a defaulted field
        // decodes as the default instead of rejecting the
        // whole backup (same rule as StorageUtils.savedJson).
        coerceInputValues = true
        prettyPrint = true
        encodeDefaults = true
    }

    // ThemeSettings is not @Serializable (it holds Compose Colors), so the
    // backup stores plain ARGB ints + enum names and converts on the way
    // in/out. A missing colour key means "no custom colour" / "style default",
    // exactly like ThemeManager's own storage.
    @Serializable
    // Round 81 (item 9): nullable like BackupPreferences — a field
    // absent from an old/partial file keeps the current value
    // instead of resetting to SYSTEM/DEFAULT/black (primary 0).
    data class BackupThemeSettings(
        val themeMode: String? = null,
        val style: String? = null,
        val primaryColorArgb: Int? = null,
        val secondaryColorArgb: Int? = null,
        val customPrimaryColorArgb: Int? = null,
        val customSecondaryColorArgb: Int? = null,
        val backgroundColorArgb: Int? = null,
        val customBackgroundColorArgb: Int? = null,
        // Round 48: fourth theme colour (card & button surface); null = unset.
        val surfaceColorArgb: Int? = null,
        val customSurfaceColorArgb: Int? = null
    )

    // Server settings: choice + timeout preset + the two editable origin
    // URLs. No credentials exist in this model (see the class KDoc above);
    // URLs are re-validated through normalizeEditableUrl on import and any
    // value that fails it falls back to the built-in default.
    @Serializable
    data class BackupServerSettings(
        val automatic: Boolean? = null,
        val currentServer: Int? = null,
        val server2Url: String? = null,
        val server3Url: String? = null,
        val timeoutPreset: String? = null
    )

    // Small SharedPreferences toggles, kept together so a restore brings
    // the app back the way the user left it.
    // Round 81 (item 9, backup audit): every field is nullable and
    // null means "absent from the file — leave the current value
    // unchanged". The non-nullable fields used to decode a missing
    // field as its default and import then OVERWROTE the current
    // choice with that default: restoring an old backup (written
    // before e.g. app lock existed) silently turned app lock, hide
    // in recents and Persian titles off and reset the view mode,
    // font size and auto-cache choice. Export always writes every
    // field (encodeDefaults), so a current backup restores exactly
    // as before; only a field the file does not carry is left alone
    // — the appLanguage rule, applied to the whole section.
    @Serializable
    data class BackupPreferences(
        val favoritesSort: String? = null,
        // Round 59 (item 1): grid/list mode and the 2/3 column
        // choice are per section now (Favourites vs Explore).
        // The per-section fields are nullable so a backup written
        // before the split (both null) is recognised and its old
        // shared viewMode/gridColumns seed both sections; export
        // always writes the per-section fields (columns as 2/3, or
        // 0 = never picked in that section) and keeps the legacy
        // fields carrying the Explore values, so an older app
        // version importing a new backup still restores a sensible
        // shared choice instead of defaults.
        val viewMode: String? = null,
        val favoritesViewMode: String? = null,
        val exploreViewMode: String? = null,
        val gridColumns: Int? = null,
        val favoritesGridColumns: Int? = null,
        val exploreGridColumns: Int? = null,
        val appFontSize: String? = null,
        val searchHistoryEnabled: Boolean? = null,
        // Instant search («جستجوی هم‌زمان», default on). Nullable:
        // a backup written before this field existed leaves the
        // current choice unchanged on import.
        val instantSearchEnabled: Boolean? = null,
        val persianTitlesEnabled: Boolean? = null,
        val appLockEnabled: Boolean? = null,
        val hideInRecentsEnabled: Boolean? = null,
        val panicButtonEnabled: Boolean? = null,
        // Round 51: hide the bottom pill while scrolling down (default off).
        val hideBottomBarOnScrollEnabled: Boolean? = null,
        val hideHeaderOnScrollEnabled: Boolean? = null,
        // Round 53 (Worker A): hide status + navigation bar (default off).
        val hideSystemBarsEnabled: Boolean? = null,
        // Round 55 (item 6): automatic cache clearing (default ON,
        // 500 MB threshold — the app defaults, so a backup written
        // before this field existed restores exactly the default).
        val autoCacheClearEnabled: Boolean? = null,
        val autoCacheClearThreshold: String? = null,
        // Round 56 (item 2): custom threshold amount in MB, kept
        // even while a preset is selected. The threshold field
        // carries "CUSTOM" when the custom amount is in effect.
        // Nullable: a preset-only backup from before this field
        // decodes it as null and restores exactly its preset.
        val autoCacheClearCustomMb: Int? = null,
        // Round 57 (Worker A): bottom-bar customisation — label
        // mode / shape (enum names, BottomBarSettings), height in
        // dp, and tab order (route ids). All nullable: a backup
        // written before round 57 carries none of them and restores
        // the defaults (labels shown, pill, 58dp, default order),
        // the hide-system-bars / auto-cache pattern. Unknown values
        // fall back to defaults on import; the order is sanitized
        // so it can never drop or duplicate a tab.
        val bottomBarLabelMode: String? = null,
        val bottomBarShape: String? = null,
        val bottomBarHeightDp: Int? = null,
        val bottomBarTabOrder: List<String>? = null,
        // Round 58 (Worker A): bar width percent; nullable, a
        // pre-round-58 backup restores the full-width default.
        val bottomBarWidthPercent: Int? = null,
        // Round 81 (Worker E): liquid-glass lens style; nullable, a
        // pre-round-81 backup restores the OFF default.
        val bottomBarLiquidGlassLens: Boolean? = null,
        // Round 70 (Worker A): card display settings — country
        // display mode (enum name, CardDisplaySettings) and the
        // year / rating / type / details-flag toggles. All
        // nullable: a backup written before round 70 carries none
        // of them and restores the defaults (flag + name, all
        // shown — the pre-round-70 look), the bottom-bar pattern.
        val cardCountryDisplay: String? = null,
        val cardShowYear: Boolean? = null,
        val cardShowRating: Boolean? = null,
        val cardShowType: Boolean? = null,
        val cardShowDetailsFlag: Boolean? = null,
        // Round 75 (Worker C): Live TV channel-card parts (logo /
        // name / category). All nullable: a backup written before
        // round 75 carries none of them and restores all shown.
        val cardShowChannelLogo: Boolean? = null,
        val cardShowChannelName: Boolean? = null,
        val cardShowChannelCategory: Boolean? = null,
        // Round 75 (Worker C): custom background image setting
        // (enabled / dim percent / blur). All nullable: a backup
        // written before round 75 restores off/defaults. The image
        // itself is device-only and is NEVER in the backup.
        val customBackgroundEnabled: Boolean? = null,
        val customBackgroundDimPercent: Int? = null,
        val customBackgroundBlur: Boolean? = null,
        // Round 71 (Worker C): section visibility toggles —
        // Similar titles (details), Search countries row, Explore
        // carousel (SectionVisibilitySettings). All nullable: a
        // backup written before round 71 carries none of them and
        // restores the defaults (all shown — the pre-round-71
        // look), the card-display pattern.
        val showSimilarTitles: Boolean? = null,
        val showSearchCountries: Boolean? = null,
        val showExploreCarousel: Boolean? = null,
        // Round 72 (Worker A): Live TV categories visibility
        // (main button + chips under the network search). All
        // nullable like the
        // round-71 fields above: a backup written before round 72
        // carries none of them and restores all shown.
        val showLiveTvCategoryButton: Boolean? = null,
        val showLiveTvCategoryChips: Boolean? = null,
        // Round 72 (Worker B): header pill element order
        // (HeaderOrderSettings element ids, logical start -> end).
        // Nullable: a backup written before round 72 carries none
        // of it and restores the default order (title, logo,
        // language, theme), the bottom-bar tab-order pattern.
        val headerElementOrder: List<String>? = null,
        // Round 77 (Worker B): scroll-to-top button toggle
        // (ScrollToTopSettings, default on). Nullable: a backup
        // written before round 77 carries none of it and restores
        // the default (on), the section-visibility pattern.
        val scrollToTopEnabled: Boolean? = null,
        // Round 111 (Worker A): haptic feedback toggle
        // (HapticFeedbackSettings, default on). Nullable: a
        // backup written before round 111 carries none of it
        // and leaves the current choice unchanged.
        val hapticFeedbackEnabled: Boolean? = null,
        // Round 55 (Worker F): app language ("en"/"fa", LanguageUtils).
        // Nullable on purpose, unlike the toggles above: a backup
        // written before this field existed (e.g. the installed
        // v2.54.0 migration export) decodes it as null, and null means
        // "leave the current language unchanged" — never reset it to
        // the English default over a language the user already chose
        // in the new install.
        val appLanguage: String? = null,
        // Round 81 (item 9): welcome-screen completion. Export
        // writes it; import only ever SETS it (a restored backup
        // means the user already went through the welcome screen —
        // showing it again on the new install was a restore wart).
        // Null (older backup) / false leaves the flag untouched,
        // never un-completes it.
        val welcomeCompleted: Boolean? = null,
        // Round 100 (addition): Downloads settings
        // (DownloadSettings). All nullable: a backup written
        // before them leaves the current values unchanged. The
        // folder tree URI only restores when its SAF permission
        // is held on this device, else the default folder.
        val downloadsWifiOnly: Boolean? = null,
        val downloadsMaxConcurrent: Int? = null,
        // Round 111: connections per download (segmented Range).
        val downloadsConnections: Int? = null,
        val downloadsNotifications: Boolean? = null,
        val downloadsAutoResume: Boolean? = null,
        val downloadsConfirmDelete: Boolean? = null,
        val downloadsFolderTreeUri: String? = null,
        val downloadsFolderName: String? = null,
        // Round 105 (Worker B): Settings section orders — the
        // five front cards and the Advanced cards, long-press
        // drag reorder (SettingsSectionOrderSettings section
        // ids). All nullable: a backup written before round 105
        // carries neither and leaves the current orders
        // untouched (the round-81 rule); a present order is
        // sanitized on import so it can never drop a section.
        val settingsMainSectionOrder: List<String>? = null,
        val settingsAdvancedSectionOrder: List<String>? = null
    )

    // Round 81 (item 8): automatic-backup settings. Only the
    // schedule choice travels — never the last-success stamp or
    // file name (device state; importing must not fake a fresh
    // backup) and never any password (none exists for automatic
    // backups; see AutoBackup). Null section (older backup) leaves
    // the current schedule untouched; null fields inside keep the
    // current value for that field.
    @Serializable
    data class BackupAutoBackupSettings(
        val enabled: Boolean? = null,
        val intervalHours: Int? = null,
        val timeMinutes: Int? = null
    )

    // Every section is nullable: a missing section decodes as null and is
    // skipped on import, so a hand-edited or older file that drops a
    // section restores the rest instead of failing outright.
    @Serializable
    data class BackupData(
        val formatVersion: Int = BACKUP_FORMAT_VERSION,
        val appVersion: String = "",
        val exportedAt: Long = 0L,
        val favorites: List<FavoriteItem>? = null,
        val favoriteGroups: List<FavoriteGroup>? = null,
        val playbackHistory: List<PlaybackRecord>? = null,
        val watchedEpisodes: List<WatchedEpisode>? = null,
        val favoriteChannels: List<FavoriteChannel>? = null,
        // Recent searches, most-recent-first (see StorageUtils.getSearchHistory).
        val searchHistory: List<String>? = null,
        val subtitleSettings: SubtitleSettings? = null,
        val videoPlayerSettings: VideoPlayerSettings? = null,
        val fontSettings: FontSettings? = null,
        val themeSettings: BackupThemeSettings? = null,
        val serverSettings: BackupServerSettings? = null,
        val preferences: BackupPreferences? = null,
        // Round 48: series followed for new-episode notifications
        // (device-only; baselines restore verbatim, null = baseline on
        // first check without notifying).
        val followedSeries: List<FollowedSeries>? = null,
        // Round 48: shared Search/Explore filter-pill order (pill ids);
        // null/empty = default order. Unknown ids are ignored on read.
        val filterPillOrder: List<String>? = null,
        // Round 56 (Worker C): Explore Movies/Series/Live TV tab
        // order (tab ids); null/empty = default order. Unknown ids
        // are ignored on read, missing tabs appended (sanitize).
        // Absent in older backups — import then leaves the current
        // order untouched.
        val exploreTabOrder: List<String>? = null,
        // Round 76 (Worker C): Live TV browse-button order
        // (علاقه‌مندی‌ها/فارسی/کشور/دسته‌بندی ids) and Persian
        // category-chip order («همه» = "all" + raw category names);
        // null/empty = default order. Unknown ids are ignored on
        // read, missing ones appended. Absent in older backups —
        // import then leaves the current orders untouched.
        val liveTvFilterOrder: List<String>? = null,
        val liveTvCategoryOrder: List<String>? = null,
        // Round 79, item 4 (Worker C): Search countries-row order
        // (catalogue country ids as strings, "35" = Iran);
        // null/empty = default order (Iran first, then catalogue
        // order). Unknown ids are ignored on read, missing ones
        // appended. Absent in older backups — import then leaves
        // the current order untouched.
        val searchCountryOrder: List<String>? = null,
        // Round 55 (Worker F): per-series link selections (chosen
        // season/quality), keyed by series id — the exact contents of
        // StorageUtils' series_link_selections store. Null in backups
        // written before this field existed; import then leaves the
        // current selections untouched.
        val seriesLinkSelections: Map<Int, SeriesLinkSelection>? = null,
        // Round 81 (item 8): automatic-backup schedule choice.
        // Absent in older backups — import leaves the schedule alone.
        val autoBackupSettings: BackupAutoBackupSettings? = null
    )

    /** Per-collection "new items added" counts, for the success toast. */
    data class BackupImportCounts(
        val favoritesAdded: Int = 0,
        val favoriteGroupsAdded: Int = 0,
        val playbackAdded: Int = 0,
        val watchedEpisodesAdded: Int = 0,
        val favoriteChannelsAdded: Int = 0,
        val searchHistoryAdded: Int = 0,
        val followedSeriesAdded: Int = 0,
        val seriesLinkSelectionsAdded: Int = 0
    ) {
        val totalAdded: Int get() = favoritesAdded + favoriteGroupsAdded +
            playbackAdded + watchedEpisodesAdded + favoriteChannelsAdded + searchHistoryAdded +
            followedSeriesAdded + seriesLinkSelectionsAdded
    }

    sealed class BackupImportResult {
        /**
         * Theme/font are returned so the UI can notify the live theme +
         * font state. [restoredLanguage] is non-null only when the
         * backup carried a valid app language DIFFERENT from the one
         * in effect before import (already saved by then): the UI
         * recreates the activity, exactly like the language toggle,
         * so every string re-resolves in the restored language.
         */
        data class Success(
            val counts: BackupImportCounts,
            val restoredTheme: ThemeSettings? = null,
            val restoredFont: FontSettings? = null,
            val restoredLanguage: String? = null,
            // Round 112: true when the backup tried to switch App
            // lock OFF but no authentication backed that change, so
            // the current lock was kept (see appLockToApply). The
            // UI tells the user instead of silently diverging from
            // the file.
            val appLockKept: Boolean = false
        ) : BackupImportResult()

        data class Failure(@StringRes val messageRes: Int) : BackupImportResult()
    }

    /**
     * Suggested SAF filename. The stamp follows the app language's
     * calendar (round 56, item 3): Jalali in fa
     * (namaplay-backup-1405-09-22.json), Gregorian in en
     * (namaplay-backup-2026-12-13.json), Latin digits either way so
     * the filename stays sortable and filesystem-safe. The no-arg
     * form reads the app language from the default locale, which
     * [LanguageUtils.wrapContext] sets to the saved app language;
     * callers that already hold the language can pass it explicitly.
     */
    fun backupFileName(): String = backupFileName(Locale.getDefault().language)

    fun backupFileName(
        language: String,
        nowMillis: Long = System.currentTimeMillis()
    ): String = "namaplay-backup-${formatFileDateStamp(nowMillis, language)}.json"

    /**
     * Largest backup file import will read (round 81, item 9).
     * Real backups are well under a few MB even with thousands of
     * favourites; the old unbounded readText() let a huge picked
     * file (wrong file, video renamed .json) exhaust memory and
     * crash instead of failing cleanly.
     */
    const val MAX_BACKUP_FILE_BYTES = 64L * 1024 * 1024

    /** Reads [input] as UTF-8 text, or null when it exceeds the cap. */
    fun readBackupTextBounded(input: java.io.InputStream): String? {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > MAX_BACKUP_FILE_BYTES) return null
            out.write(buffer, 0, read)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    /** Reads every backed-up store and encodes the whole file. Never throws. */
    fun buildBackupJson(context: Context): String {
        val theme = ThemeManager(context).loadThemeSettings()
        val server = ServerSettingsRepository.get(context).snapshot()
        val autoCacheChoice = AutoCacheClear.choice(context)
        BottomBarSettings.ensureLoaded(context)
        com.namaplay.app.downloads.DownloadSettings.ensureLoaded(context)
        CardDisplaySettings.ensureLoaded(context)
        CustomBackgroundSettings.ensureLoaded(context)
        SectionVisibilitySettings.ensureLoaded(context)
        HeaderOrderSettings.ensureLoaded(context)
        ScrollToTopSettings.ensureLoaded(context)
        HapticFeedbackSettings.ensureLoaded(context)
        SettingsSectionOrderSettings.ensureLoaded(context)
        val data = BackupData(
            formatVersion = BACKUP_FORMAT_VERSION,
            appVersion = BuildConfig.VERSION_NAME,
            exportedAt = System.currentTimeMillis(),
            favorites = StorageUtils.loadAllFavorites(context),
            favoriteGroups = StorageUtils.loadAllFavoriteGroups(context),
            playbackHistory = StorageUtils.loadPlaybackHistory(context),
            watchedEpisodes = StorageUtils.loadAllWatchedEpisodes(context),
            favoriteChannels = StorageUtils.loadFavoriteChannels(context),
            searchHistory = StorageUtils.getSearchHistory(context),
            subtitleSettings = StorageUtils.loadSubtitleSettings(context),
            videoPlayerSettings = StorageUtils.loadVideoPlayerSettings(context),
            fontSettings = StorageUtils.loadFontSettings(context),
            themeSettings = BackupThemeSettings(
                themeMode = theme.themeMode.name,
                style = theme.style.name,
                primaryColorArgb = theme.primaryColor.toArgb(),
                secondaryColorArgb = theme.secondaryColor.toArgb(),
                customPrimaryColorArgb = theme.customPrimaryColor?.toArgb(),
                customSecondaryColorArgb = theme.customSecondaryColor?.toArgb(),
                backgroundColorArgb = theme.backgroundColor?.toArgb(),
                customBackgroundColorArgb = theme.customBackgroundColor?.toArgb(),
                surfaceColorArgb = theme.surfaceColor?.toArgb(),
                customSurfaceColorArgb = theme.customSurfaceColor?.toArgb()
            ),
            serverSettings = BackupServerSettings(
                automatic = server.automatic,
                currentServer = server.currentServer,
                server2Url = server.server2Url,
                server3Url = server.server3Url,
                timeoutPreset = server.timeoutPreset.name
            ),
            preferences = BackupPreferences(
                favoritesSort = StorageUtils.getFavoritesSort(context).name,
                // Round 59 (item 1): per-section presentation; the
                // legacy fields carry Explore for older versions.
                viewMode = StorageUtils.getViewMode(context, GridSection.EXPLORE).storedValue(),
                favoritesViewMode =
                    StorageUtils.getViewMode(context, GridSection.FAVORITES).storedValue(),
                exploreViewMode =
                    StorageUtils.getViewMode(context, GridSection.EXPLORE).storedValue(),
                gridColumns = GridColumnsStore.load(context, GridSection.EXPLORE),
                // 0 = never picked in that section (see the
                // BackupPreferences comment): keeps "absent" (old
                // backup) distinct from "never picked".
                favoritesGridColumns =
                    GridColumnsStore.load(context, GridSection.FAVORITES) ?: 0,
                exploreGridColumns =
                    GridColumnsStore.load(context, GridSection.EXPLORE) ?: 0,
                // Round 81 (item 9): read the PERSISTED size, not the
                // live state — in a fresh process (automatic-backup
                // worker) the state may never have loaded and would
                // export DEFAULT over the user's real choice.
                appFontSize = StorageUtils.getAppFontSize(context).name,
                searchHistoryEnabled = StorageUtils.isSearchHistoryEnabled(context),
                instantSearchEnabled = StorageUtils.isInstantSearchEnabled(context),
                persianTitlesEnabled = StorageUtils.isPersianTitlesEnabled(context),
                appLockEnabled = StorageUtils.isAppLockEnabled(context),
                hideInRecentsEnabled = StorageUtils.isHideInRecentsEnabled(context),
                panicButtonEnabled = PanicButton.isPanicButtonEnabled(context),
                hideBottomBarOnScrollEnabled =
                    StorageUtils.isHideBottomBarOnScrollEnabled(context),
                hideHeaderOnScrollEnabled =
                    StorageUtils.isHideHeaderOnScrollEnabled(context),
                // Round 53 (Worker A): hide status + navigation bar.
                hideSystemBarsEnabled = SystemBars.isEnabled(context),
                // Round 55 (item 6) + round 56 custom amount:
                // automatic cache clearing.
                autoCacheClearEnabled = AutoCacheClear.isEnabled(context),
                autoCacheClearThreshold = autoCacheChoice.storedValue,
                autoCacheClearCustomMb = autoCacheChoice.customMb,
                // Round 57 (Worker A): bottom-bar customisation,
                // read through the live state (loaded first so a
                // backup taken before the bar ever composed still
                // carries the persisted values).
                bottomBarLabelMode = BottomBarSettings.labelMode.value.name,
                bottomBarShape = BottomBarSettings.shape.value.name,
                bottomBarHeightDp = BottomBarSettings.heightDp.value,
                bottomBarTabOrder = BottomBarSettings.order.value,
                bottomBarWidthPercent = BottomBarSettings.widthPercent.value,
                bottomBarLiquidGlassLens =
                    BottomBarSettings.liquidGlassLens.value,
                // Round 70 (Worker A): card display settings, read
                // through the live state (loaded above).
                cardCountryDisplay = CardDisplaySettings.countryDisplay.value.name,
                cardShowYear = CardDisplaySettings.showYear.value,
                cardShowRating = CardDisplaySettings.showRating.value,
                cardShowType = CardDisplaySettings.showType.value,
                cardShowDetailsFlag = CardDisplaySettings.showDetailsFlag.value,
                // Round 75 (Worker C): channel-card parts + custom
                // background setting (never the image bytes).
                cardShowChannelLogo = CardDisplaySettings.showChannelLogo.value,
                cardShowChannelName = CardDisplaySettings.showChannelName.value,
                cardShowChannelCategory = CardDisplaySettings.showChannelCategory.value,
                customBackgroundEnabled = CustomBackgroundSettings.enabled.value,
                customBackgroundDimPercent = CustomBackgroundSettings.dimPercent.value,
                customBackgroundBlur = CustomBackgroundSettings.blurEnabled.value,
                // Round 71 (Worker C): section visibility, read
                // through the live state (loaded above).
                showSimilarTitles = SectionVisibilitySettings.showSimilarTitles.value,
                showSearchCountries = SectionVisibilitySettings.showSearchCountries.value,
                showExploreCarousel = SectionVisibilitySettings.showExploreCarousel.value,
                // Round 72 (Worker A): Live TV categories
                // visibility, read through the live state.
                showLiveTvCategoryButton = SectionVisibilitySettings.showLiveTvCategoryButton.value,
                showLiveTvCategoryChips = SectionVisibilitySettings.showLiveTvCategoryChips.value,
                // Round 72 (Worker B): header element order, read
                // through the live state (loaded above).
                headerElementOrder = HeaderOrderSettings.order.value,
                // Round 77 (Worker B): scroll-to-top toggle, read
                // through the live state (loaded above).
                scrollToTopEnabled = ScrollToTopSettings.enabled.value,
                // Round 111 (Worker A): haptic feedback toggle,
                // read through the live state (loaded above).
                hapticFeedbackEnabled = HapticFeedbackSettings.enabled.value,
                // Round 55 (Worker F): app language.
                appLanguage = LanguageUtils.getSavedLanguage(context),
                // Round 81 (item 9): welcome completion.
                welcomeCompleted = StorageUtils.isWelcomeCompleted(context),
                // Round 100 (addition): Downloads settings.
                downloadsWifiOnly =
                    com.namaplay.app.downloads.DownloadSettings.wifiOnly.value,
                downloadsMaxConcurrent =
                    com.namaplay.app.downloads.DownloadSettings
                        .maxConcurrent.value,
                downloadsConnections =
                    com.namaplay.app.downloads.DownloadSettings
                        .connectionsPerDownload.value,
                downloadsNotifications =
                    com.namaplay.app.downloads.DownloadSettings
                        .notifications.value,
                downloadsAutoResume =
                    com.namaplay.app.downloads.DownloadSettings
                        .autoResume.value,
                downloadsConfirmDelete =
                    com.namaplay.app.downloads.DownloadSettings
                        .confirmDelete.value,
                downloadsFolderTreeUri =
                    com.namaplay.app.downloads.DownloadSettings
                        .folderTreeUri.value,
                downloadsFolderName =
                    com.namaplay.app.downloads.DownloadSettings
                        .folderName.value,
                // Round 105 (Worker B): Settings section orders,
                // read through the live state (loaded above).
                settingsMainSectionOrder =
                    SettingsSectionOrderSettings.mainOrder.value,
                settingsAdvancedSectionOrder =
                    SettingsSectionOrderSettings.advancedOrder.value
            ),
            followedSeries = FollowedSeriesStore.loadAll(context),
            filterPillOrder = FilterPillOrderStore.load(context).ifEmpty { null },
            // Round 56 (Worker C): Explore tab order.
            exploreTabOrder = ExploreTabOrderStore.load(context).ifEmpty { null },
            // Round 76 (Worker C): Live TV filter orders.
            liveTvFilterOrder = LiveTvFilterOrderStore.loadBrowse(context).ifEmpty { null },
            liveTvCategoryOrder =
                LiveTvFilterOrderStore.loadCategories(context).ifEmpty { null },
            // Round 79, item 4 (Worker C): Search countries order.
            searchCountryOrder =
                SearchCountryOrderStore.load(context).ifEmpty { null },
            // Round 55 (Worker F): per-series link selections.
            seriesLinkSelections =
                StorageUtils.loadAllSeriesLinkSelections(context).ifEmpty { null },
            // Round 81 (item 8): automatic-backup schedule choice
            // (never the last-success stamp — see the DTO comment).
            autoBackupSettings = AutoBackup.settings(context).let { auto ->
                BackupAutoBackupSettings(
                    enabled = auto.enabled,
                    intervalHours = auto.intervalHours,
                    timeMinutes = auto.timeMinutes
                )
            }
        )
        return encodeBackupData(data)
    }

    /** Encodes [data] exactly as plain export writes it (unit-testable). */
    internal fun encodeBackupData(data: BackupData): String =
        backupJson.encodeToString(data)

    /** Outcome of validating a backup file's text; nothing is written yet. */
    internal sealed class BackupParseResult {
        data class Ok(val data: BackupData) : BackupParseResult()
        object Invalid : BackupParseResult()
        object WrongVersion : BackupParseResult()
    }

    // Top-level keys a real backup file carries. Used to recognise a
    // backup whose formatVersion is missing (see parseBackupData).
    private val KNOWN_BACKUP_KEYS = setOf(
        "appVersion", "exportedAt", "favorites", "favoriteGroups",
        "playbackHistory", "watchedEpisodes", "favoriteChannels",
        "searchHistory", "subtitleSettings", "videoPlayerSettings",
        "fontSettings", "themeSettings", "serverSettings", "preferences",
        "followedSeries", "filterPillOrder", "seriesLinkSelections",
        "exploreTabOrder", "liveTvFilterOrder", "liveTvCategoryOrder",
        "searchCountryOrder", "autoBackupSettings"
    )

    /**
     * Parses + validates backup [text] without touching local data
     * (pure JVM, unit-tested). A present formatVersion must equal
     * [BACKUP_FORMAT_VERSION]. A MISSING formatVersion is accepted as
     * version 1 when the file otherwise carries known backup sections:
     * exports written before round 54 omitted it (see [backupJson]),
     * and those files — plain and encrypted — must still restore
     * instead of being stranded. A JSON object with no known backup
     * key at all is not a backup and is rejected, as is any decode
     * error. A leading UTF-8 BOM (some editors/file managers add one)
     * is tolerated.
     */
    internal fun parseBackupData(text: String): BackupParseResult {
        val cleaned = text.trim().removePrefix("\uFEFF").trim()
        if (cleaned.isBlank()) return BackupParseResult.Invalid
        return try {
            val root = backupJson.parseToJsonElement(cleaned).jsonObject
            // Round 81 (item 9): a PRESENT formatVersion must be an
            // integer; "1" / 1.5 used to decode as null and slip
            // through the missing-version path below.
            val versionElement = root["formatVersion"]
            // intOrNull alone would accept the string "1" (it parses
            // the content), so a string version is rejected first.
            val version = versionElement?.jsonPrimitive
                ?.takeIf { !it.isString }?.intOrNull
            when {
                versionElement != null && version == null ->
                    BackupParseResult.Invalid
                version != null && version != BACKUP_FORMAT_VERSION ->
                    BackupParseResult.WrongVersion
                version == null && root.keys.none { it in KNOWN_BACKUP_KEYS } ->
                    BackupParseResult.Invalid
                else -> BackupParseResult.Ok(
                    backupJson.decodeFromJsonElement(BackupData.serializer(), root)
                )
            }
        } catch (e: Exception) {
            BackupParseResult.Invalid
        }
    }

    /**
     * The app language an import should switch to, or null for "leave
     * the current language unchanged" (pure JVM, unit-tested). Null
     * covers all three no-change cases: the backup predates the
     * appLanguage field (missing decodes as null — the v2.54.0
     * migration export), the value is not a language this app has, or
     * it already equals [current] (no activity recreate needed).
     */
    internal fun languageToApply(current: String, imported: String?): String? =
        imported?.takeIf {
            it == LanguageUtils.LANGUAGE_ENGLISH || it == LanguageUtils.LANGUAGE_FARSI
        }?.takeIf { it != current }

    /**
     * The App lock value an import may apply (round 93, tightened
     * round 112). Pure, unit-tested.
     *
     * - Same value as now: unchanged, no authentication needed.
     * - Disabling (current on, backup off) applies ONLY when the
     *   user just authenticated for this import
     *   ([authenticated]): a backup file alone must never switch
     *   the lock off — anyone holding the unlocked phone (or a
     *   crafted / old backup) could otherwise remove the
     *   protection with one import. Without authentication the
     *   current lock state is preserved and the rest of the
     *   backup still imports.
     * - Enabling (current off, backup on) requires a usable
     *   device lock on THIS phone (round 93: never a fake lock
     *   that cannot prompt); without one the current state is
     *   preserved. Enabling needs no authentication — it only
     *   ever strengthens protection, and it is the restore path
     *   on a fresh install.
     */
    internal fun appLockToApply(
        current: Boolean,
        imported: Boolean,
        canAuthenticate: Boolean,
        authenticated: Boolean
    ): Boolean = when {
        imported == current -> current
        // current is on here: authenticated -> off, otherwise keep on.
        !imported -> !authenticated
        else -> canAuthenticate
    }

    /**
     * True when importing [imported] would switch a currently-on
     * App lock off, so the UI must authenticate first (round 112).
     * A backup that does not carry the field (null) never changes
     * the lock and never prompts. Pure, unit-tested.
     */
    internal fun appLockDisableNeedsAuthentication(
        current: Boolean,
        imported: Boolean?
    ): Boolean = current && imported == false

    /**
     * True when [text] is a readable backup whose App lock value
     * would disable the lock currently on this device — the
     * Settings import flow peeks with this (off the main thread)
     * and shows the device prompt before importing. An unreadable
     * file returns false: the import itself then fails cleanly
     * without a pointless prompt. Never writes anything.
     */
    fun importWouldDisableAppLock(context: Context, text: String): Boolean {
        if (!StorageUtils.isAppLockEnabled(context)) return false
        val parsed = parseBackupData(text) as? BackupParseResult.Ok ?: return false
        return appLockDisableNeedsAuthentication(
            current = true,
            imported = parsed.data.preferences?.appLockEnabled
        )
    }

    /**
     * Series link selections from [imported] that are not already
     * stored locally (pure JVM, unit-tested). Merge, like every other
     * collection here: a series that already has a local selection
     * keeps it (the local choice is the fresher one, same rule as
     * followed-series baselines); missing series are added. Nothing
     * is ever deleted.
     */
    internal fun freshSeriesLinkSelections(
        existingIds: Set<Int>,
        imported: Map<Int, SeriesLinkSelection>
    ): Map<Int, SeriesLinkSelection> = imported.filterKeys { it !in existingIds }

    /**
     * Playback-history merge (round 81, item 9): per key the NEWER
     * record wins. The old merge kept the local record and dropped
     * the imported one outright, so restoring a newer backup onto a
     * device with an older position for the same title silently
     * lost the newer progress (and a finished episode came back
     * unfinished). Returns the merged list (newest first) and how
     * many keys were genuinely new, for the success toast.
     * Duplicates inside either side collapse to their newest.
     */
    internal fun mergePlaybackForBackup(
        existing: List<PlaybackRecord>,
        imported: List<PlaybackRecord>
    ): Pair<List<PlaybackRecord>, Int> {
        val byKey = LinkedHashMap<Any, PlaybackRecord>()
        for (record in existing) {
            val current = byKey[record.key]
            if (current == null || record.updatedAt > current.updatedAt) {
                byKey[record.key] = record
            }
        }
        val existingKeys = byKey.keys.toSet()
        var added = 0
        for (record in imported) {
            val current = byKey[record.key]
            when {
                current == null -> {
                    byKey[record.key] = record
                    if (record.key !in existingKeys) added++
                }
                record.updatedAt > current.updatedAt ->
                    // The newer record wins the progress, but
                    // metadata only the older copy carries
                    // (Persian title, year, countries) is never
                    // dropped — an old backup must not un-heal
                    // the Continue Watching year.
                    byKey[record.key] = record.copy(
                        faTitle = record.faTitle ?: current.faTitle,
                        year = record.year.takeIf { it > 0 }
                            ?: current.year,
                        countries = record.countries.ifEmpty {
                            current.countries
                        }
                    )
                else ->
                    byKey[record.key] = current.copy(
                        faTitle = current.faTitle ?: record.faTitle,
                        year = current.year.takeIf { it > 0 }
                            ?: record.year,
                        countries = current.countries.ifEmpty {
                            record.countries
                        }
                    )
            }
        }
        return byKey.values.sortedByDescending { it.updatedAt } to added
    }

    /**
     * Watched-episode merge (round 81, item 9): union by
     * (seriesId, seasonId, episodeId), keeping the later watchedAt;
     * duplicates inside the backup collapse instead of being stored
     * (and counted) twice. Returns merged list + genuinely new count.
     */
    internal fun mergeWatchedForBackup(
        existing: List<WatchedEpisode>,
        imported: List<WatchedEpisode>
    ): Pair<List<WatchedEpisode>, Int> {
        fun keyOf(e: WatchedEpisode) = Triple(e.seriesId, e.seasonId, e.episodeId)
        val byKey = LinkedHashMap<Triple<Int, Int, Int>, WatchedEpisode>()
        for (episode in existing) {
            val current = byKey[keyOf(episode)]
            if (current == null || episode.watchedAt > current.watchedAt) {
                byKey[keyOf(episode)] = episode
            }
        }
        val existingKeys = byKey.keys.toSet()
        var added = 0
        for (episode in imported) {
            val current = byKey[keyOf(episode)]
            when {
                current == null -> {
                    byKey[keyOf(episode)] = episode
                    if (keyOf(episode) !in existingKeys) added++
                }
                episode.watchedAt > current.watchedAt -> byKey[keyOf(episode)] = episode
            }
        }
        return byKey.values.toList() to added
    }

    /**
     * Search-history merge (round 81, item 9): existing order kept,
     * missing imported queries appended, duplicates (inside the
     * backup or against existing, case-insensitive) dropped, and
     * the stored cap applied BEFORE counting — the old merge
     * counted every fresh query even when the 20-entry cap then
     * truncated most of them away, so the toast over-reported.
     * Returns merged list + how many imported queries survived.
     */
    internal fun mergeSearchHistoryForBackup(
        existing: List<String>,
        imported: List<String>,
        cap: Int = StorageUtils.SEARCH_HISTORY_CAP
    ): Pair<List<String>, Int> {
        val known = existing.map { it.lowercase() }.toMutableSet()
        val fresh = mutableListOf<String>()
        for (query in imported) {
            val trimmed = query.trim()
            if (trimmed.isNotEmpty() && known.add(trimmed.lowercase())) {
                fresh += trimmed
            }
        }
        val merged = (existing + fresh).take(cap)
        val added = merged.size - existing.take(cap).size
        return merged to added.coerceAtLeast(0)
    }

    /**
     * Validates and applies a backup file.
     *
     * The file is fully parsed + decoded before anything is written, so a
     * corrupt file, a non-JSON file, a file without our format version, or
     * a file from a newer format version fails here with local data
     * untouched. A file that passes validation can still only ADD
     * collection items and OVERWRITE settings — nothing is ever deleted.
     *
     * [appLockChangeAuthenticated] (round 112): true only when the
     * user just passed the device prompt for THIS import. Without
     * it an import can never switch App lock off (the current lock
     * state is preserved, [BackupImportResult.Success.appLockKept]
     * reports it); everything else imports as usual. Callers that
     * cannot prompt leave it false — the safe default.
     */
    fun importBackupJson(
        context: Context,
        text: String,
        appLockChangeAuthenticated: Boolean = false
    ): BackupImportResult {
        val data = when (val parsed = parseBackupData(text)) {
            is BackupParseResult.Ok -> parsed.data
            BackupParseResult.WrongVersion ->
                return BackupImportResult.Failure(R.string.backup_import_wrong_version)
            BackupParseResult.Invalid -> {
                Log.e(TAG, "Backup import rejected: not a readable backup file")
                return BackupImportResult.Failure(R.string.backup_import_failed)
            }
        }

        // Round 81 (item 9): which keys each settings section
        // actually carries. A section written by an older version
        // lacks newer fields; those decode as defaults and must
        // NOT overwrite the current values (e.g. a pre-round-76
        // subtitle section resetting outline thickness). The file
        // already validated above, so this re-parse cannot fail
        // in a way that matters — empty map = apply whole section.
        val sectionKeys: Map<String, Set<String>> = try {
            val root = backupJson.parseToJsonElement(
                text.trim().removePrefix("\uFEFF").trim()
            ).jsonObject
            root.mapValues { (_, value) ->
                (value as? kotlinx.serialization.json.JsonObject)?.keys ?: emptySet()
            }
        } catch (e: Exception) {
            emptyMap()
        }

        var counts = BackupImportCounts()
        var appLockKept = false
        var restoredTheme: ThemeSettings? = null
        var restoredFont: FontSettings? = null
        var restoredLanguage: String? = null

        try {
            // ---- Favorites: dedupe by (id, type) — the key saveFavorite uses.
            // Round 65 (item 5): the pin rides on the FavoriteItem itself,
            // so export needs no new section (plain and encrypted share
            // this JSON) and mergeFavoritesForBackup also applies an
            // imported pin to a title that already exists locally —
            // while a pre-pin backup (pinnedAt = 0 everywhere) can never
            // clear a local pin. Write when titles were added OR a pin
            // changed; saveAllFavorites keeps its preserve-missing guard.
            data.favorites?.let { imported ->
                val existing = StorageUtils.loadAllFavorites(context)
                val result = mergeFavoritesForBackup(existing, imported)
                if (result.favorites != existing) {
                    StorageUtils.saveAllFavorites(context, result.favorites)
                }
                if (result.added > 0) {
                    counts = counts.copy(favoritesAdded = result.added)
                }
            }

            // ---- Favorite groups: dedupe by id; a group that already exists
            // keeps its name/isDefault and gains any missing member ids.
            // Round 46: one merge + one write, so the playlist ORDER in the
            // backup round-trips (saving group-by-group used to push every
            // existing playlist to the end). Imported relative order wins;
            // local-only playlists are kept after them, never deleted. ----
            data.favoriteGroups?.let { imported ->
                val result = FavoriteGroupOrder.mergeForBackup(
                    existing = StorageUtils.loadAllFavoriteGroups(context),
                    imported = imported
                )
                StorageUtils.saveAllFavoriteGroups(context, result.groups)
                if (result.added > 0) {
                    counts = counts.copy(favoriteGroupsAdded = result.added)
                }
            }

            // ---- Playback history (Continue Watching): dedupe by PlaybackKey. ----
            data.playbackHistory?.let { imported ->
                // Round 81 (item 9): newer record per key wins
                // (see mergePlaybackForBackup).
                val existing = StorageUtils.loadPlaybackHistory(context)
                val (merged, added) = mergePlaybackForBackup(existing, imported)
                if (merged != existing) {
                    StorageUtils.saveAllPlaybackHistory(context, merged)
                }
                if (added > 0) counts = counts.copy(playbackAdded = added)
            }

            // ---- Watched episodes: dedupe by (seriesId, seasonId, episodeId). ----
            data.watchedEpisodes?.let { imported ->
                val existing = StorageUtils.loadAllWatchedEpisodes(context)
                val (merged, added) = mergeWatchedForBackup(existing, imported)
                if (merged != existing) {
                    StorageUtils.saveAllWatchedEpisodes(context, merged)
                }
                if (added > 0) {
                    counts = counts.copy(watchedEpisodesAdded = added)
                }
            }

            // ---- Favorite channels: dedupe by FavoriteChannel.key ("id|url"). ----
            data.favoriteChannels?.let { imported ->
                // Round 81 (item 9): one merge + one write. The old
                // addFavoriteChannel loop prepended each channel, so
                // the imported order came back reversed, and a
                // channel duplicated inside the file was counted
                // twice. Existing channels keep their place; new
                // ones append in backup order.
                val existing = StorageUtils.loadFavoriteChannels(context)
                val keys = existing.map { it.key }.toMutableSet()
                val fresh = imported.filter { keys.add(it.key) }
                if (fresh.isNotEmpty()) {
                    StorageUtils.saveAllFavoriteChannels(context, existing + fresh)
                    counts = counts.copy(favoriteChannelsAdded = fresh.size)
                }
            }

            // ---- Search history: existing order (most-recent-first) is kept;
            // missing imported queries are appended after it, cap enforced
            // by saveSearchHistory (20, like addSearchHistory). ----
            data.searchHistory?.let { imported ->
                val existing = StorageUtils.getSearchHistory(context)
                val (merged, added) =
                    mergeSearchHistoryForBackup(existing, imported)
                if (merged != existing) {
                    StorageUtils.saveSearchHistory(context, merged)
                }
                if (added > 0) counts = counts.copy(searchHistoryAdded = added)
            }

            // ---- Settings: overwrite with the imported values. ----
            data.subtitleSettings?.let { imported ->
                val keys = sectionKeys["subtitleSettings"]
                val current = StorageUtils.loadSubtitleSettings(context)
                StorageUtils.saveSubtitleSettings(
                    context,
                    if (keys == null) imported else current.copy(
                        textColor = if ("textColor" in keys.orEmpty()) imported.textColor else current.textColor,
                        borderColor = if ("borderColor" in keys.orEmpty()) imported.borderColor else current.borderColor,
                        textSize = if ("textSize" in keys.orEmpty()) imported.textSize else current.textSize,
                        outlineColor = if ("outlineColor" in keys.orEmpty()) imported.outlineColor else current.outlineColor,
                        textOpacity = if ("textOpacity" in keys.orEmpty()) imported.textOpacity else current.textOpacity,
                        backgroundOpacity = if ("backgroundOpacity" in keys.orEmpty()) imported.backgroundOpacity else current.backgroundOpacity,
                        outlineOpacity = if ("outlineOpacity" in keys.orEmpty()) imported.outlineOpacity else current.outlineOpacity,
                        verticalOffsetDp = if ("verticalOffsetDp" in keys.orEmpty()) imported.verticalOffsetDp else current.verticalOffsetDp,
                        outlineThicknessDp = if ("outlineThicknessDp" in keys.orEmpty()) imported.outlineThicknessDp else current.outlineThicknessDp,
                        subtitleFontType = if ("subtitleFontType" in keys.orEmpty()) imported.subtitleFontType else current.subtitleFontType,
                        subtitleEnglishFontType = if ("subtitleEnglishFontType" in keys.orEmpty()) imported.subtitleEnglishFontType else current.subtitleEnglishFontType,
                        delayMs = if ("delayMs" in keys.orEmpty()) imported.delayMs else current.delayMs,
                        encoding = if ("encoding" in keys.orEmpty()) imported.encoding else current.encoding
                    )
                )
            }
            data.videoPlayerSettings?.let { imported ->
                val keys = sectionKeys["videoPlayerSettings"]
                val current = StorageUtils.loadVideoPlayerSettings(context)
                // Round 119: seekTimeSeconds / quickSeekSeconds are
                // ONE amount stored in two fields. Presence decides:
                // a backup carrying only one of them (e.g. an old
                // backup with seekTimeSeconds = 5 from before the
                // quick-seek field existed) restores exactly that
                // value to both fields — filling the absent field
                // from the current settings (or the old default 10)
                // turned the user's 5 into 10/15. Both present
                // keeps the larger (round 118); neither present
                // keeps the current amount untouched.
                val importedSeekSeconds = when {
                    keys == null -> null
                    "seekTimeSeconds" in keys &&
                        "quickSeekSeconds" in keys ->
                        VideoPlayerSettings.resolveUnifiedSeekSeconds(
                            imported.seekTimeSeconds,
                            imported.quickSeekSeconds
                        )
                    "seekTimeSeconds" in keys ->
                        imported.seekTimeSeconds
                    "quickSeekSeconds" in keys ->
                        imported.quickSeekSeconds
                    else -> current.seekTimeSeconds
                }
                val merged = if (keys == null) imported else current.copy(
                    seekTimeSeconds = importedSeekSeconds
                        ?: current.seekTimeSeconds,
                    progressColor = if ("progressColor" in keys.orEmpty()) {
                        imported.progressColor
                    } else {
                        current.progressColor
                    },
                    bufferPreset = if ("bufferPreset" in keys.orEmpty()) {
                        imported.bufferPreset
                    } else {
                        current.bufferPreset
                    },
                    autoplayNextEpisode = if ("autoplayNextEpisode" in keys.orEmpty()) {
                        imported.autoplayNextEpisode
                    } else {
                        current.autoplayNextEpisode
                    },
                    volumeBoostDb = if ("volumeBoostDb" in keys.orEmpty()) {
                        imported.volumeBoostDb
                    } else {
                        current.volumeBoostDb
                    },
                    nightMode = if ("nightMode" in keys.orEmpty()) {
                        imported.nightMode
                    } else {
                        current.nightMode
                    },
                    quickSeekEnabled = if ("quickSeekEnabled" in keys.orEmpty()) imported.quickSeekEnabled else current.quickSeekEnabled,
                    quickSeekSeconds = importedSeekSeconds
                        ?: current.quickSeekSeconds,
                    quickSeekShowIcons = if ("quickSeekShowIcons" in keys.orEmpty()) imported.quickSeekShowIcons else current.quickSeekShowIcons,
                    controlsOpacity = if ("controlsOpacity" in keys.orEmpty()) imported.controlsOpacity else current.controlsOpacity,
                    longPressSpeed = if ("longPressSpeed" in keys.orEmpty()) imported.longPressSpeed else current.longPressSpeed,
                    subtitleControlsLocked = if ("subtitleControlsLocked" in keys.orEmpty()) imported.subtitleControlsLocked else current.subtitleControlsLocked,
                    subtitleRiseWithControls = if ("subtitleRiseWithControls" in keys.orEmpty()) imported.subtitleRiseWithControls else current.subtitleRiseWithControls,
                    pipLockEnabled = if ("pipLockEnabled" in keys.orEmpty()) imported.pipLockEnabled else current.pipLockEnabled,
                    adaptiveQualityCapHeight = if ("adaptiveQualityCapHeight" in keys.orEmpty()) imported.adaptiveQualityCapHeight else current.adaptiveQualityCapHeight,
                    audioDelayMs = if ("audioDelayMs" in keys.orEmpty()) imported.audioDelayMs else current.audioDelayMs,
                    preferSoftwareDecoder = if ("preferSoftwareDecoder" in keys.orEmpty()) imported.preferSoftwareDecoder else current.preferSoftwareDecoder,
                    repeatOneEnabled = if ("repeatOneEnabled" in keys.orEmpty()) imported.repeatOneEnabled else current.repeatOneEnabled,
                    resumeFromLastPosition = if ("resumeFromLastPosition" in keys.orEmpty()) imported.resumeFromLastPosition else current.resumeFromLastPosition
                )
                // Round 81 (item 9): clamp a hand-edited / future
                // seek step into the range the settings UI offers
                // (5..60 s) instead of persisting e.g. 0 or 9999.
                StorageUtils.saveVideoPlayerSettings(
                    context,
                    merged.sanitized()
                )
            }
            data.fontSettings?.let { imported ->
                val keys = sectionKeys["fontSettings"]
                val current = StorageUtils.loadFontSettings(context)
                val merged = if (keys == null) imported else current.copy(
                    fontType = if ("fontType" in keys.orEmpty()) imported.fontType else current.fontType,
                    englishFontType = if ("englishFontType" in keys.orEmpty()) {
                        imported.englishFontType
                    } else {
                        current.englishFontType
                    },
                    fontColorArgb = if ("fontColorArgb" in keys.orEmpty()) {
                        imported.fontColorArgb
                    } else {
                        current.fontColorArgb
                    }
                )
                StorageUtils.saveFontSettings(context, merged)
                restoredFont = merged
            }
            data.themeSettings?.let { dto ->
                // Round 81 (item 9): absent fields keep the current
                // theme instead of resetting to defaults.
                val currentTheme = ThemeManager(context).loadThemeSettings()
                val theme = ThemeSettings(
                    themeMode = dto.themeMode?.let { name ->
                        runCatching { ThemeMode.valueOf(name) }.getOrNull()
                    } ?: currentTheme.themeMode,
                    primaryColor = dto.primaryColorArgb
                        ?.let { supportedThemeColor(Color(it)) }
                        ?: currentTheme.primaryColor,
                    secondaryColor = dto.secondaryColorArgb
                        ?.let { supportedThemeColor(Color(it)) }
                        ?: currentTheme.secondaryColor,
                    style = dto.style?.let { VisualStyle.fromStored(it) }
                        ?: currentTheme.style,
                    // Nullable colours: an explicit null in the
                    // file means "no custom colour" and clears it;
                    // a MISSING key (old backup) keeps current.
                    customPrimaryColor = if ("customPrimaryColorArgb" in
                        sectionKeys["themeSettings"].orEmpty()
                    ) {
                        dto.customPrimaryColorArgb?.let { supportedThemeColor(Color(it)) }
                    } else {
                        currentTheme.customPrimaryColor
                    },
                    customSecondaryColor = if ("customSecondaryColorArgb" in
                        sectionKeys["themeSettings"].orEmpty()
                    ) {
                        dto.customSecondaryColorArgb?.let { supportedThemeColor(Color(it)) }
                    } else {
                        currentTheme.customSecondaryColor
                    },
                    backgroundColor = if ("backgroundColorArgb" in
                        sectionKeys["themeSettings"].orEmpty()
                    ) {
                        dto.backgroundColorArgb?.let { supportedThemeColor(Color(it)) }
                    } else {
                        currentTheme.backgroundColor
                    },
                    customBackgroundColor = if ("customBackgroundColorArgb" in
                        sectionKeys["themeSettings"].orEmpty()
                    ) {
                        dto.customBackgroundColorArgb?.let { supportedThemeColor(Color(it)) }
                    } else {
                        currentTheme.customBackgroundColor
                    },
                    surfaceColor = if ("surfaceColorArgb" in
                        sectionKeys["themeSettings"].orEmpty()
                    ) {
                        dto.surfaceColorArgb?.let { supportedThemeColor(Color(it)) }
                    } else {
                        currentTheme.surfaceColor
                    },
                    customSurfaceColor = if ("customSurfaceColorArgb" in
                        sectionKeys["themeSettings"].orEmpty()
                    ) {
                        dto.customSurfaceColorArgb?.let { supportedThemeColor(Color(it)) }
                    } else {
                        currentTheme.customSurfaceColor
                    }
                )
                ThemeManager(context).saveThemeSettings(theme)
                restoredTheme = theme
            }
            data.serverSettings?.let { dto ->
                // Round 81 (item 9): absent fields keep current.
                val repository = ServerSettingsRepository.get(context)
                val currentServer = repository.snapshot()
                dto.automatic?.let { repository.setAutomatic(it) }
                dto.currentServer?.let { repository.selectServer(it.coerceIn(1, 3)) }
                if (dto.server2Url != null || dto.server3Url != null) {
                    repository.setServerUrls(
                        dto.server2Url ?: currentServer.server2Url,
                        dto.server3Url ?: currentServer.server3Url
                    )
                }
                dto.timeoutPreset?.let {
                    repository.setTimeoutPreset(ConnectionTimeoutPreset.fromName(it))
                }
            }
            // ---- Followed series (round 48): merge by seriesId; an
            // already-followed series keeps its local baseline (it is the
            // fresher one). Then re-sync the periodic check schedule. ----
            data.followedSeries?.let { imported ->
                val existingIds = FollowedSeriesStore.loadAll(context)
                    .map { it.seriesId }.toSet()
                val fresh = imported.filter { it.seriesId !in existingIds }
                    .distinctBy { it.seriesId }
                fresh.forEach { FollowedSeriesStore.follow(context, it) }
                if (fresh.isNotEmpty()) {
                    counts = counts.copy(followedSeriesAdded = fresh.size)
                }
                NewEpisodeNotifications.syncSchedule(context)
            }
            // ---- Filter-pill order (round 48): settings-style overwrite;
            // merge rules on read ignore unknown ids and append new pills.
            data.filterPillOrder?.takeIf { it.isNotEmpty() }?.let {
                FilterPillOrderStore.save(context, it)
            }
            // ---- Explore tab order (round 56, Worker C): same
            // settings-style overwrite; sanitize on read ignores
            // unknown ids and appends missing tabs. A backup
            // without the section leaves the current order alone.
            data.exploreTabOrder?.takeIf { it.isNotEmpty() }?.let {
                ExploreTabOrderStore.save(context, it)
            }
            // ---- Live TV filter orders (round 76, Worker C): same
            // settings-style overwrite; merge rules on read ignore
            // unknown ids and append missing buttons/chips. A backup
            // without the sections (pre-round-76) leaves the current
            // orders alone, so an old backup restores the default
            // order only on a fresh install, never clobbers a
            // reorder the user already made.
            data.liveTvFilterOrder?.takeIf { it.isNotEmpty() }?.let {
                LiveTvFilterOrderStore.saveBrowse(context, it)
            }
            data.liveTvCategoryOrder?.takeIf { it.isNotEmpty() }?.let {
                LiveTvFilterOrderStore.saveCategories(context, it)
            }
            // ---- Search countries order (round 79, item 4, Worker
            // C): same settings-style overwrite; merge rules on read
            // ignore unknown ids, append missing countries and keep
            // Iran first while it is absent from the stored order.
            // A backup without the section (pre-round-79) leaves the
            // current order alone, so an old backup restores the
            // default order only on a fresh install, never clobbers
            // a reorder the user already made.
            data.searchCountryOrder?.takeIf { it.isNotEmpty() }?.let {
                SearchCountryOrderStore.save(context, it)
            }
            // ---- Series link selections (round 55, Worker F): merge by
            // series id, local selection wins (see
            // freshSeriesLinkSelections). A backup without the section
            // (pre-round-55) leaves current selections untouched.
            data.seriesLinkSelections?.let { imported ->
                val fresh = freshSeriesLinkSelections(
                    existingIds = StorageUtils.loadAllSeriesLinkSelections(context).keys,
                    imported = imported
                )
                fresh.forEach { (seriesId, selection) ->
                    StorageUtils.saveSeriesLinkSelection(context, seriesId, selection)
                }
                if (fresh.isNotEmpty()) {
                    counts = counts.copy(seriesLinkSelectionsAdded = fresh.size)
                }
            }
            data.preferences?.let { prefs ->
                // Round 81 (item 9): a field absent from the file
                // (null) leaves the current value unchanged — an
                // old backup must not reset choices that did not
                // exist when it was written (app lock above all).
                prefs.favoritesSort?.let { name ->
                    runCatching { FavoritesSort.valueOf(name) }
                        .onSuccess { StorageUtils.setFavoritesSort(context, it) }
                }
                // Round 59 (item 1): per-section presentation. An
                // old backup (per-section fields absent) seeds both
                // sections from its shared values; a new backup
                // restores each section's own choice, including a
                // never-picked section (0) back to its default.
                if (prefs.favoritesViewMode != null ||
                    prefs.exploreViewMode != null || prefs.viewMode != null
                ) {
                    val (favoritesMode, exploreMode) = sectionViewModesFromBackup(
                        favorites = prefs.favoritesViewMode,
                        explore = prefs.exploreViewMode,
                        legacy = prefs.viewMode
                    )
                    StorageUtils.setViewMode(context, GridSection.FAVORITES, favoritesMode)
                    StorageUtils.setViewMode(context, GridSection.EXPLORE, exploreMode)
                }
                if (prefs.favoritesGridColumns != null ||
                    prefs.exploreGridColumns != null || prefs.gridColumns != null
                ) {
                    val (favoritesColumns, exploreColumns) =
                        sectionGridColumnsFromBackup(
                            favorites = prefs.favoritesGridColumns,
                            explore = prefs.exploreGridColumns,
                            legacy = prefs.gridColumns
                        )
                    GridColumnsStore.save(context, GridSection.FAVORITES, favoritesColumns)
                    GridColumnsStore.save(context, GridSection.EXPLORE, exploreColumns)
                }
                prefs.appFontSize?.let {
                    AppFontSizeState.update(context, AppFontSize.fromStoredValue(it))
                }
                prefs.searchHistoryEnabled?.let {
                    StorageUtils.setSearchHistoryEnabled(context, it)
                }
                // Absent (older backup) keeps the current choice.
                prefs.instantSearchEnabled?.let {
                    StorageUtils.setInstantSearchEnabled(
                        context,
                        com.namaplay.app.ui.search.InstantSearchLogic
                            .resolveBackup(it, StorageUtils.isInstantSearchEnabled(context))
                    )
                }
                prefs.persianTitlesEnabled?.let {
                    StorageUtils.setPersianTitlesEnabled(context, it)
                }
                prefs.appLockEnabled?.let { imported ->
                    // Round 93 audit: never enable a lock this
                    // device cannot pass. Round 112: never DISABLE
                    // the current lock on a file's say-so either —
                    // that needs the user to have just authenticated
                    // for this import; otherwise the current lock
                    // state is preserved (and reported), while the
                    // rest of the backup still imports.
                    val current = StorageUtils.isAppLockEnabled(context)
                    appLockKept = appLockDisableNeedsAuthentication(
                        current, imported
                    ) && !appLockChangeAuthenticated
                    StorageUtils.setAppLockEnabled(
                        context,
                        appLockToApply(
                            current = current,
                            imported = imported,
                            canAuthenticate = AppLock.canAuthenticate(context),
                            authenticated = appLockChangeAuthenticated
                        )
                    )
                }
                prefs.hideInRecentsEnabled?.let {
                    StorageUtils.setHideInRecentsEnabled(context, it)
                }
                prefs.panicButtonEnabled?.let {
                    PanicButton.setPanicButtonEnabled(context, it)
                }
                // Through BottomBarAutoHide (not StorageUtils directly) so
                // the live pill behaviour updates without a restart.
                prefs.hideBottomBarOnScrollEnabled?.let {
                    BottomBarAutoHide.update(context, it)
                }
                prefs.hideHeaderOnScrollEnabled?.let {
                    HeaderAutoHide.update(context, it)
                }
                // Round 53 (Worker A): through SystemBars so the live bar
                // visibility (and the Settings switch) update at once.
                prefs.hideSystemBarsEnabled?.let { SystemBars.update(context, it) }
                // Round 55 (item 6): through AutoCacheClear so the
                // daily schedule matches the restored choice at once
                // (and an oversized cache is checked immediately).
                if (prefs.autoCacheClearEnabled != null ||
                    prefs.autoCacheClearThreshold != null ||
                    prefs.autoCacheClearCustomMb != null
                ) {
                    AutoCacheClear.update(
                        context,
                        prefs.autoCacheClearEnabled
                            ?: AutoCacheClear.isEnabled(context),
                        // Round 56: preset or custom amount; an old
                        // preset-only backup has no custom field and
                        // restores exactly its preset. No threshold
                        // field at all keeps the current choice.
                        if (prefs.autoCacheClearThreshold != null) {
                            AutoCacheClear.Choice.fromStored(
                                prefs.autoCacheClearThreshold,
                                prefs.autoCacheClearCustomMb
                            )
                        } else {
                            AutoCacheClear.choice(context)
                        }
                    )
                }
                // Round 57 (Worker A): bottom-bar customisation,
                // through BottomBarSettings so the live bar (and
                // every screen's clearance) updates at once. All-null (pre-round-57 backup) leaves the current
                // bar alone (round 81); a present group applies whole.
                if (prefs.bottomBarLabelMode != null ||
                    prefs.bottomBarShape != null ||
                    prefs.bottomBarHeightDp != null ||
                    prefs.bottomBarTabOrder != null ||
                    prefs.bottomBarWidthPercent != null ||
                    prefs.bottomBarLiquidGlassLens != null
                ) {
                BottomBarSettings.applyImported(
                    context,
                    prefs.bottomBarLabelMode,
                    prefs.bottomBarShape,
                    prefs.bottomBarHeightDp,
                    prefs.bottomBarTabOrder,
                    prefs.bottomBarWidthPercent,
                    prefs.bottomBarLiquidGlassLens
                )
                }
                // Round 72 (Worker B): header element order,
                // through HeaderOrderSettings so every screen's
                // header updates at once. Null (pre-round-72
                // backup) restores the default order.
                if (prefs.headerElementOrder != null) {
                HeaderOrderSettings.applyImported(
                    context,
                    prefs.headerElementOrder
                )
                }
                // Round 70 (Worker A): card display settings,
                // through CardDisplaySettings so every card (and
                // the Settings card) updates at once. Null fields
                // (pre-round-70 backup) restore the defaults.
                if (prefs.cardCountryDisplay != null ||
                    prefs.cardShowYear != null ||
                    prefs.cardShowRating != null ||
                    prefs.cardShowType != null ||
                    prefs.cardShowDetailsFlag != null ||
                    prefs.cardShowChannelLogo != null ||
                    prefs.cardShowChannelName != null ||
                    prefs.cardShowChannelCategory != null) {
                CardDisplaySettings.applyImported(
                    context,
                    prefs.cardCountryDisplay,
                    prefs.cardShowYear,
                    prefs.cardShowRating,
                    prefs.cardShowType,
                    prefs.cardShowDetailsFlag,
                    // Round 75: null (pre-round-75 backup) restores
                    // channel logo/name/category shown.
                    prefs.cardShowChannelLogo,
                    prefs.cardShowChannelName,
                    prefs.cardShowChannelCategory
                )
                }
                // Round 75 (Worker C): custom background setting,
                // through CustomBackgroundSettings so the backdrop
                // updates at once. Null fields restore off/defaults;
                // the image file is device-only, never imported.
                if (prefs.customBackgroundEnabled != null ||
                    prefs.customBackgroundDimPercent != null ||
                    prefs.customBackgroundBlur != null) {
                CustomBackgroundSettings.applyImported(
                    context,
                    prefs.customBackgroundEnabled,
                    prefs.customBackgroundDimPercent,
                    prefs.customBackgroundBlur
                )
                }
                // Round 71 (Worker C): section visibility, through
                // SectionVisibilitySettings so the gated surfaces
                // (and the Settings card) update at once. Null
                // fields (pre-round-71 backup) restore all shown.
                if (prefs.showSimilarTitles != null ||
                    prefs.showSearchCountries != null ||
                    prefs.showExploreCarousel != null ||
                    prefs.showLiveTvCategoryButton != null ||
                    prefs.showLiveTvCategoryChips != null) {
                SectionVisibilitySettings.applyImported(
                    context,
                    prefs.showSimilarTitles,
                    prefs.showSearchCountries,
                    prefs.showExploreCarousel,
                    // Round 72 (Worker A): null (pre-round-72
                    // backup) restores each new section shown.
                    prefs.showLiveTvCategoryButton,
                    prefs.showLiveTvCategoryChips
                )
                }
                // Round 77 (Worker B): scroll-to-top toggle,
                // through ScrollToTopSettings so every section
                // updates at once. Null (pre-round-77 backup)
                // restores the default (on).
                if (prefs.scrollToTopEnabled != null) {
                ScrollToTopSettings.applyImported(
                    context,
                    prefs.scrollToTopEnabled
                )
                }
                // Round 111 (Worker A): haptic feedback toggle,
                // through HapticFeedbackSettings so the root
                // gate updates at once. Absent (pre-round-111
                // backup) leaves the current choice unchanged.
                if (prefs.hapticFeedbackEnabled != null) {
                HapticFeedbackSettings.applyImported(
                    context,
                    prefs.hapticFeedbackEnabled
                )
                }
                // Round 55 (Worker F): app language. Missing/invalid/
                // unchanged leaves the current language alone (see
                // languageToApply); a real change is saved here and
                // reported via restoredLanguage so Settings recreates
                // the activity, exactly like the language toggle.
                languageToApply(
                    current = LanguageUtils.getSavedLanguage(context),
                    imported = prefs.appLanguage
                )?.let { language ->
                    LanguageUtils.saveLanguage(context, language)
                    restoredLanguage = language
                }
                // Round 81 (item 9): a restored backup means the
                // welcome screen was already completed; set the
                // flag, never clear it.
                if (prefs.welcomeCompleted == true) {
                    StorageUtils.saveWelcomeCompleted(context)
                }
                // Round 100 (addition): Downloads settings;
                // absent fields keep current values, the folder
                // URI only restores with its SAF permission held.
                com.namaplay.app.downloads.DownloadSettings.applyImported(
                    context = context,
                    importedWifiOnly = prefs.downloadsWifiOnly,
                    importedMaxConcurrent = prefs.downloadsMaxConcurrent,
                    importedConnections = prefs.downloadsConnections,
                    importedNotifications = prefs.downloadsNotifications,
                    importedAutoResume = prefs.downloadsAutoResume,
                    importedConfirmDelete = prefs.downloadsConfirmDelete,
                    importedFolderTreeUri = prefs.downloadsFolderTreeUri,
                    importedFolderName = prefs.downloadsFolderName
                )
                // Round 105 (Worker B): Settings section orders,
                // through SettingsSectionOrderSettings so the
                // Settings list updates at once. Null fields
                // (pre-round-105 backup) leave the current
                // orders untouched.
                SettingsSectionOrderSettings.applyImported(
                    context,
                    prefs.settingsMainSectionOrder,
                    prefs.settingsAdvancedSectionOrder
                )
            }
            // ---- Automatic backup (round 81, item 8): schedule
            // choice only; absent section/fields keep current.
            // Applying it reschedules at once (and creates the
            // first file soon when none exists on this device) —
            // one file, no recursion: the automatic file itself
            // carries these settings like any other backup.
            data.autoBackupSettings?.let { dto ->
                val current = AutoBackup.settings(context)
                AutoBackup.update(
                    context,
                    AutoBackup.Settings(
                        enabled = dto.enabled ?: current.enabled,
                        intervalHours = dto.intervalHours
                            ?.let { AutoBackup.sanitizeIntervalHours(it) }
                            ?: current.intervalHours,
                        timeMinutes = dto.timeMinutes
                            ?.let { AutoBackup.sanitizeTimeMinutes(it) }
                            ?: current.timeMinutes
                    )
                )
            }
        } catch (e: Exception) {
            // A write failed midway: collections merged so far stay merged
            // (merge never deletes), and the failure is reported instead of
            // crashing. The file itself was already fully validated above.
            Log.e(TAG, "Backup import failed while applying: ${e.javaClass.simpleName}", e)
            return BackupImportResult.Failure(R.string.backup_import_failed)
        }

        return BackupImportResult.Success(
            counts, restoredTheme, restoredFont, restoredLanguage,
            appLockKept = appLockKept
        )
    }

    // ---- Encrypted backup (round 53, item 6) ----
    // Thin wrappers over BackupCrypto: the encrypted file carries the
    // exact same JSON buildBackupJson produces, and a decrypted file
    // goes through importBackupJson above unchanged. Plain export /
    // import behaviour is untouched.

    /**
     * Suggested SAF filename for an encrypted backup; same
     * language-calendar stamp as [backupFileName], e.g.
     * namaplay-backup-1405-09-22.npbak in fa,
     * namaplay-backup-2026-12-13.npbak in en.
     */
    fun encryptedBackupFileName(): String =
        encryptedBackupFileName(Locale.getDefault().language)

    fun encryptedBackupFileName(
        language: String,
        nowMillis: Long = System.currentTimeMillis()
    ): String = "namaplay-backup-${formatFileDateStamp(nowMillis, language)}.npbak"

    /**
     * Builds the plain backup JSON and encrypts it under [password]
     * (PBKDF2-HMAC-SHA256 + AES-256-GCM, see BackupCrypto). Slow by
     * design (key derivation) — call off the main thread. The password
     * is used for this call only and never stored.
     */
    fun buildEncryptedBackupJson(context: Context, password: String): String =
        BackupCrypto.encryptBackupJson(buildBackupJson(context), password)

    /** True when [text] is an encrypted-backup envelope rather than plain backup JSON. */
    fun isEncryptedBackup(text: String): Boolean = BackupCrypto.isEncryptedBackup(text)

    /**
     * Decrypts an encrypted backup back to plain backup JSON. On
     * success the caller feeds the JSON to [importBackupJson]; on any
     * failure nothing has been read into or written to local data.
     */
    fun decryptBackupJson(
        envelopeText: String,
        password: String
    ): BackupCrypto.DecryptResult = BackupCrypto.decryptBackupJson(envelopeText, password)
}
