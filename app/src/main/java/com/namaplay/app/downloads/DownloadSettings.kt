package com.namaplay.app.downloads

import android.content.Context
import androidx.compose.runtime.mutableStateOf

/**
 * Round 100 (addition) — Downloads settings (Settings → Advanced →
 * Downloads): destination folder (SAF tree, default
 * Downloads/NamaPlay), Wi-Fi-only, concurrent limit, notifications,
 * auto-resume and delete confirmation. Round 111 adds the
 * connections-per-download count (segmented Range downloading).
 *
 * Live state follows the BottomBarSettings pattern: snapshot state,
 * every update persists and publishes at once, so the engine (which
 * reads these values at pump / publish / notify time) and the
 * Settings card react immediately. Backup import writes through
 * [applyImported] for the same reason.
 *
 * Defaults reproduce the pre-settings engine exactly: default
 * folder, any network, 2 concurrent, notifications on, auto-resume
 * on, delete confirmation on. The one deliberate exception is
 * connections per download (round 111): it defaults to 4 so large
 * files stop crawling behind per-connection throttling; 1 restores
 * the exact single-stream engine, and servers without Range
 * support fall back to it automatically either way.
 */
object DownloadSettings {

    const val PREFS_NAME = "download_settings"
    private const val KEY_WIFI_ONLY = "wifi_only"
    private const val KEY_MAX_CONCURRENT = "max_concurrent"
    private const val KEY_CONNECTIONS = "connections_per_download"
    private const val KEY_NOTIFICATIONS = "notifications"
    private const val KEY_AUTO_RESUME = "auto_resume"
    private const val KEY_CONFIRM_DELETE = "confirm_delete"
    private const val KEY_FOLDER_TREE_URI = "folder_tree_uri"
    private const val KEY_FOLDER_NAME = "folder_name"

    const val MIN_CONCURRENT = 1
    const val MAX_CONCURRENT = 3
    const val DEFAULT_CONCURRENT = 2

    const val MIN_CONNECTIONS = 1
    const val MAX_CONNECTIONS = 8
    const val DEFAULT_CONNECTIONS = 4

    /** Choices offered in Settings (1 = single-stream). */
    val CONNECTION_CHOICES = listOf(1, 2, 4, 6, 8)

    /** Only download on Wi-Fi (ethernet counts, for TV). */
    val wifiOnly = mutableStateOf(false)

    /** Simultaneous downloads, [MIN_CONCURRENT]..[MAX_CONCURRENT]. */
    val maxConcurrent = mutableStateOf(DEFAULT_CONCURRENT)

    /**
     * Round 111: connections used for ONE download (segmented
     * Range fetching, [SegmentedDownload]). 1 is the classic
     * single stream; more defeats per-connection throttling on
     * large files. Read when a download (re)starts, so changing it
     * never disturbs a transfer already running; a paused
     * segmented download resumed at 1 keeps its contiguous prefix
     * and continues single-stream.
     */
    val connectionsPerDownload = mutableStateOf(DEFAULT_CONNECTIONS)

    /**
     * Finished/failed notifications + progress detail. Off still
     * leaves Android's mandatory ongoing foreground-service
     * notification while downloading (minimal, no actions) — the
     * Settings hint says so rather than faking a full off.
     */
    val notifications = mutableStateOf(true)

    /** Resume queued/interrupted downloads on launch + network return. */
    val autoResume = mutableStateOf(true)

    /** Ask before deleting a download (single + bulk). */
    val confirmDelete = mutableStateOf(true)

    /**
     * SAF tree URI of the chosen destination folder, null for the
     * default Downloads/NamaPlay. The persistable permission is
     * taken when the user picks it; if it is ever lost the engine
     * falls back to the default folder and clears this.
     */
    val folderTreeUri = mutableStateOf<String?>(null)

    /** Display name of [folderTreeUri] for Settings / details. */
    val folderName = mutableStateOf<String?>(null)

    /** Collapsible Settings card state (in-memory, closed on entry). */
    val settingsCardExpanded = mutableStateOf(false)

    @Volatile
    private var loaded = false

    fun clampConcurrent(value: Int): Int =
        value.coerceIn(MIN_CONCURRENT, MAX_CONCURRENT)

    fun clampConnections(value: Int): Int =
        value.coerceIn(MIN_CONNECTIONS, MAX_CONNECTIONS)

    fun ensureLoaded(context: Context): Boolean {
        if (loaded) return true
        synchronized(this) {
            if (!loaded) {
                try {
                    val prefs = context.getSharedPreferences(
                        PREFS_NAME, Context.MODE_PRIVATE
                    )
                    wifiOnly.value = prefs.getBoolean(KEY_WIFI_ONLY, false)
                    maxConcurrent.value = clampConcurrent(
                        prefs.getInt(KEY_MAX_CONCURRENT, DEFAULT_CONCURRENT)
                    )
                    connectionsPerDownload.value = clampConnections(
                        prefs.getInt(
                            KEY_CONNECTIONS, DEFAULT_CONNECTIONS
                        )
                    )
                    notifications.value =
                        prefs.getBoolean(KEY_NOTIFICATIONS, true)
                    autoResume.value = prefs.getBoolean(KEY_AUTO_RESUME, true)
                    confirmDelete.value =
                        prefs.getBoolean(KEY_CONFIRM_DELETE, true)
                    folderTreeUri.value =
                        prefs.getString(KEY_FOLDER_TREE_URI, null)
                            ?.takeIf { it.isNotBlank() }
                    folderName.value =
                        prefs.getString(KEY_FOLDER_NAME, null)
                            ?.takeIf { it.isNotBlank() }
                } catch (e: Exception) {
                    // Defaults stand; settings are a convenience.
                }
                loaded = true
            }
        }
        return true
    }

    private fun persist(context: Context) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_WIFI_ONLY, wifiOnly.value)
                .putInt(KEY_MAX_CONCURRENT, maxConcurrent.value)
                .putInt(KEY_CONNECTIONS, connectionsPerDownload.value)
                .putBoolean(KEY_NOTIFICATIONS, notifications.value)
                .putBoolean(KEY_AUTO_RESUME, autoResume.value)
                .putBoolean(KEY_CONFIRM_DELETE, confirmDelete.value)
                .putString(KEY_FOLDER_TREE_URI, folderTreeUri.value)
                .putString(KEY_FOLDER_NAME, folderName.value)
                .apply()
        } catch (e: Exception) {
            // A failed write keeps the previous persisted values.
        }
        loaded = true
    }

    fun updateWifiOnly(context: Context, enabled: Boolean) {
        wifiOnly.value = enabled
        persist(context)
        DownloadManager.onSettingsChanged(context)
    }

    fun updateMaxConcurrent(context: Context, value: Int) {
        maxConcurrent.value = clampConcurrent(value)
        persist(context)
        DownloadManager.onSettingsChanged(context)
    }

    fun updateConnectionsPerDownload(context: Context, value: Int) {
        connectionsPerDownload.value = clampConnections(value)
        persist(context)
        // No onSettingsChanged: running transfers keep the count
        // they started with; queued ones read it when they start.
    }

    fun updateNotifications(context: Context, enabled: Boolean) {
        notifications.value = enabled
        persist(context)
    }

    fun updateAutoResume(context: Context, enabled: Boolean) {
        autoResume.value = enabled
        persist(context)
        DownloadManager.onSettingsChanged(context)
    }

    fun updateConfirmDelete(context: Context, enabled: Boolean) {
        confirmDelete.value = enabled
        persist(context)
    }

    /** [treeUri] null restores the default Downloads/NamaPlay. */
    fun updateFolder(context: Context, treeUri: String?, name: String?) {
        folderTreeUri.value = treeUri?.takeIf { it.isNotBlank() }
        folderName.value = if (folderTreeUri.value == null) null
        else name?.takeIf { it.isNotBlank() }
        persist(context)
    }

    fun updateSettingsCardExpanded(expanded: Boolean) {
        settingsCardExpanded.value = expanded
    }

    fun resetSettingsCardExpanded() {
        settingsCardExpanded.value = false
    }

    /**
     * Backup import. Every field is nullable: a backup written
     * before these settings existed carries none of them and leaves
     * the current values unchanged (the round-81 backup rule). The
     * folder tree URI is only restored when its persistable
     * permission is actually held on this device — a URI from
     * another device would point nowhere writable, so it falls
     * back to the default folder instead of failing downloads.
     */
    fun applyImported(
        context: Context,
        importedWifiOnly: Boolean?,
        importedMaxConcurrent: Int?,
        importedConnections: Int? = null,
        importedNotifications: Boolean?,
        importedAutoResume: Boolean?,
        importedConfirmDelete: Boolean?,
        importedFolderTreeUri: String?,
        importedFolderName: String?
    ) {
        ensureLoaded(context)
        importedWifiOnly?.let { wifiOnly.value = it }
        importedMaxConcurrent?.let {
            maxConcurrent.value = clampConcurrent(it)
        }
        importedConnections?.let {
            connectionsPerDownload.value = clampConnections(it)
        }
        importedNotifications?.let { notifications.value = it }
        importedAutoResume?.let { autoResume.value = it }
        importedConfirmDelete?.let { confirmDelete.value = it }
        if (importedFolderTreeUri != null) {
            val held = try {
                context.contentResolver.persistedUriPermissions.any {
                    it.uri.toString() == importedFolderTreeUri &&
                        it.isWritePermission
                }
            } catch (e: Exception) {
                false
            }
            if (held) {
                folderTreeUri.value = importedFolderTreeUri
                folderName.value =
                    importedFolderName?.takeIf { it.isNotBlank() }
            } else {
                folderTreeUri.value = null
                folderName.value = null
            }
        }
        persist(context)
        DownloadManager.onSettingsChanged(context)
    }
}

/**
 * Pure download-gate logic (unit-tested): whether a queued download
 * may start given the settings and the current network.
 */
object DownloadGate {

    /** Transport of one network, mapped from NetworkCapabilities. */
    enum class Transport { WIFI, ETHERNET, CELLULAR, VPN, OTHER }

    /**
     * One network as the gate sees it. Round 101: the gate reads
     * EVERY network, not just the active one — with a VPN up the
     * active network's transport is VPN even when the tunnel runs
     * over Wi-Fi, so an active-network-only check read "not Wi-Fi"
     * forever and Wi-Fi-only downloads sat at 0% (Jason's phone).
     * The underlying Wi-Fi network is still present in the full
     * list with its own WIFI transport.
     */
    data class NetworkSnapshot(
        val transports: Set<Transport>,
        val hasInternet: Boolean
    )

    /**
     * True when some internet-capable network is Wi-Fi/ethernet.
     * A Wi-Fi network without internet (captive/local-only) does
     * not count: the bytes would really travel over mobile data.
     */
    fun isOnWifiOrEthernet(networks: List<NetworkSnapshot>): Boolean =
        networks.any {
            it.hasInternet &&
                (Transport.WIFI in it.transports ||
                    Transport.ETHERNET in it.transports)
        }

    /** True when any network offers internet. */
    fun hasInternet(networks: List<NetworkSnapshot>): Boolean =
        networks.any { it.hasInternet }

    /**
     * @param wifiOnly the Wi-Fi-only setting.
     * @param onWifiOrEthernet current network is Wi-Fi/ethernet.
     * @param hasNetwork any validated network is up.
     * @param waitingForNetwork the download was interrupted by a
     *   network loss (auto-resume governs its restart).
     * @param autoResume the auto-resume setting.
     * @param wifiGateOverride the user explicitly resumed this one
     *   download (round 101): a manual resume is a "start now"
     *   order for that item and bypasses the Wi-Fi gate, so resume
     *   can never look dead. New enqueues never carry it.
     */
    fun mayStart(
        wifiOnly: Boolean,
        onWifiOrEthernet: Boolean,
        hasNetwork: Boolean,
        waitingForNetwork: Boolean,
        autoResume: Boolean,
        wifiGateOverride: Boolean = false
    ): Boolean {
        if (wifiOnly && !onWifiOrEthernet && !wifiGateOverride) {
            return false
        }
        if (waitingForNetwork && !autoResume && !wifiGateOverride) {
            return false
        }
        if (waitingForNetwork && !hasNetwork) return false
        return true
    }

    /** True when an active download must yield to the Wi-Fi-only gate. */
    fun mustYieldToWifiGate(
        wifiOnly: Boolean,
        onWifiOrEthernet: Boolean,
        wifiGateOverride: Boolean = false
    ): Boolean = wifiOnly && !onWifiOrEthernet && !wifiGateOverride

    /**
     * True when a queued download is held only by the Wi-Fi gate —
     * the UI labels it "waiting for Wi-Fi" instead of a bare
     * queued/paused 0% that looks broken.
     */
    fun isWaitingForWifi(
        status: DownloadStatus,
        wifiOnly: Boolean,
        onWifiOrEthernet: Boolean,
        wifiGateOverride: Boolean = false
    ): Boolean =
        status == DownloadStatus.QUEUED &&
            mustYieldToWifiGate(wifiOnly, onWifiOrEthernet, wifiGateOverride)
}
