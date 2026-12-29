package com.namaplay.app.downloads

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.namaplay.app.VideoPlayerActivity
import com.namaplay.app.downloads.DownloadLogic.DownloadFailed
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** Lifecycle of one in-app download. */
enum class DownloadStatus {
    /** Accepted, waiting for a free slot / network. */
    QUEUED,

    /** Bytes are moving right now. */
    DOWNLOADING,

    /** Stopped by the user; [DownloadManager.resume] continues it. */
    PAUSED,

    /** Finished; [DownloadItem.uri] points at the file. */
    COMPLETED,

    /** Stopped by an error; see [DownloadItem.errorMessage]. */
    FAILED,

    /** Cancelled by the user; retry starts it again. */
    CANCELLED
}

/**
 * One row of the Downloads section (the UI projection of the
 * engine's persisted [DownloadRecord]).
 *
 * @property id stable unique id (also the action key).
 * @property title display title (movie, or series + season/episode).
 * @property posterUrl poster image URL, or null when none is known.
 * @property status current [DownloadStatus].
 * @property progress 0f..1f; 1f exactly when COMPLETED, 0f while
 *   [totalBytes] is null (the UI shows an indeterminate bar then).
 * @property downloadedBytes bytes received so far.
 * @property totalBytes full size when known, else null.
 * @property speedBytesPerSecond current speed while DOWNLOADING,
 *   else null.
 * @property etaSeconds estimated seconds remaining while
 *   DOWNLOADING, else null.
 * @property errorMessage user-readable failure reason for FAILED,
 *   else null.
 * @property uri the downloaded file once COMPLETED, else null.
 * @property sourceUrl the original link (for retry / diagnostics).
 * @property quality quality label of the chosen link, when known.
 * @property createdAt when the download was added (epoch millis,
 *   0 when unknown — records from before the field existed).
 * @property completedAt when it finished (epoch millis, 0 while
 *   unfinished / unknown).
 * @property outputPath display path of the finished file
 *   ("Download/NamaPlay/<name>"), null until completion.
 * @property sourceType the chosen link's source type label, when
 *   the catalogue provided one.
 * @property mediaType [MEDIA_TYPE_MOVIE] / [MEDIA_TYPE_SERIES]
 *   from the enqueue caller, null when unknown (All tab only).
 * @property fileName the on-device file name.
 */
data class DownloadItem(
    val id: String,
    val title: String,
    val posterUrl: String?,
    val status: DownloadStatus,
    val progress: Float,
    val downloadedBytes: Long,
    val totalBytes: Long?,
    val speedBytesPerSecond: Long?,
    val etaSeconds: Long?,
    val errorMessage: String?,
    val uri: Uri?,
    val sourceUrl: String? = null,
    val quality: String? = null,
    val createdAt: Long = 0L,
    val completedAt: Long = 0L,
    val outputPath: String? = null,
    val sourceType: String? = null,
    val mediaType: String? = null,
    val fileName: String = "",
    /** Catalogue identity for grouping / View details, when known. */
    val catalogueRef: DownloadCatalogueRef? = null,
    /** Catalogue content id even when the full ref is incomplete
     *  (a series download without season/episode ids still opens
     *  its series details page); 0 = unknown. */
    val contentId: Int = 0,
    /** Round 103 download-local watched state (see
     *  [DownloadRecord.watchedPositionMs]); never Continue
     *  Watching. */
    val watchedPositionMs: Long = 0L,
    val watchedDurationMs: Long = 0L,
    val watchedFinished: Boolean = false,
    /** Interrupted by network loss, waiting for auto-resume. */
    val waitingForNetwork: Boolean = false,
    /** Round 101: QUEUED but held by the Wi-Fi-only gate (not on
     *  Wi-Fi/ethernet). UI labels it "waiting for Wi-Fi"
     *  (R.string.downloads_status_waiting_wifi), never bare 0%. */
    val waitingForWifi: Boolean = false,
    /** Locally cached poster path; UI prefers it (offline). */
    val posterLocalPath: String? = null,
    /**
     * Round 110: true while this download is running/queued under
     * the manual-resume Wi-Fi-gate override AND actually off
     * Wi-Fi — i.e. it is (or will be) using mobile data despite
     * Wi-Fi-only being on. The UI labels it as such; the override
     * is never silent.
     */
    val wifiOverrideActive: Boolean = false,
    /** Round 110: earliest next automatic retry (epoch millis)
     *  while QUEUED in retry backoff; 0 when none is scheduled. */
    val retryAtMs: Long = 0L
)

/**
 * Round 100 — the in-app download engine (public API).
 *
 * UI contract: observe [items] (newest first; [downloads] is the
 * same flow), call [ensureLoaded] on entry (NamaPlayApp also calls
 * it at start), [enqueue] returns the id or "" when the URL was
 * rejected (non-http(s), or an adaptive .m3u8/.mpd playlist, which
 * is not a single file). Enqueueing a URL already queued /
 * downloading / paused returns that download's id instead of a copy.
 * pause/resume/cancel/retry/delete report whether anything
 * happened; cancel keeps the row as CANCELLED (partial discarded,
 * retry restarts from zero), pause keeps the partial for resume.
 *
 * How a download runs: bytes land in a private partial file
 * (filesDir/download-partials/<id>.part) so resume offsets are
 * exact and never depend on MediaStore append support. Resume
 * sends `Range: bytes=<offset>-` (+ If-Range when the server gave
 * a validator) and validates the reply strictly — see
 * [DownloadLogic.decideRange]: a 206 must start exactly at the
 * offset, a 200 restarts from zero rather than appending, a 416 at
 * the known total publishes what we already hold. On completion
 * the file is published to Downloads/NamaPlay through MediaStore
 * (API 29+, no storage permission) or the app-specific
 * Downloads/NamaPlay folder on API 24–28, and the record keeps the
 * resulting uri/path/size. Work runs under [DownloadService]
 * (foreground, dataSync) with pause/resume/cancel notification
 * actions; at most [MAX_CONCURRENT] downloads run at once, the
 * rest stay QUEUED. Records persist as JSON in SharedPreferences
 * ([DownloadStore]), so everything survives process death.
 */
object DownloadManager {

    private const val TAG = "DownloadManager"

    /** Round 107: minimum gap between unforced service raises. */
    private const val SERVICE_RAISE_MIN_INTERVAL_MS = 10_000L

    /** Default concurrent limit; the setting allows 1..3. */
    const val MAX_CONCURRENT = DownloadSettings.DEFAULT_CONCURRENT
    private const val MAX_POSTER_BYTES = 3L * 1024 * 1024
    const val FOLDER_NAME = "NamaPlay"

    // Round 112: versioned from BuildConfig (was a bare token).
    private val USER_AGENT: String
        get() = com.namaplay.app.utils.browserAppUserAgent

    private val lock = Any()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<String, Job>()

    /** Round 111: every live HTTP call of a download — one for
     *  single-stream, up to the connections setting for segmented.
     *  Pause/cancel/delete/Wi-Fi-yield cancel the whole set, which
     *  is what unblocks the segment workers' socket reads. */
    private val calls =
        ConcurrentHashMap<String, MutableSet<Call>>()

    private fun registerCall(id: String, call: Call) {
        // API 23: no computeIfAbsent/newKeySet on
        // ConcurrentHashMap; putIfAbsent on the map itself is
        // API 1 via ConcurrentMap.
        val set = calls[id] ?: run {
            val fresh = java.util.Collections.newSetFromMap(
                ConcurrentHashMap<Call, Boolean>()
            )
            calls.putIfAbsent(id, fresh) ?: fresh
        }
        set.add(call)
    }

    private fun unregisterCall(id: String, call: Call) {
        calls[id]?.remove(call)
    }

    private fun cancelCalls(id: String) {
        calls[id]?.forEach { it.cancel() }
    }

    private enum class Control {
        PAUSE, CANCEL, DELETE, WAIT,

        /**
         * Round 110: resume/retry tapped while the previous job
         * is still landing (pause/cancel in flight, or a failure
         * being recorded). The landing job must leave the record
         * QUEUED — never PAUSED/CANCELLED/FAILED over the user's
         * latest tap — and the finally-block pump then starts
         * exactly one fresh job. No duplicate/overlapping job:
         * pump still refuses while the old job is in the map.
         */
        REQUEUE
    }

    private val control = ConcurrentHashMap<String, Control>()

    @Volatile
    private var appContext: Context? = null

    /**
     * Round 104: true while the foreground-service start was
     * refused and the progress notification is being posted
     * directly (postProgressFallback). That post used to
     * happen once, at start, so it froze at its first percent
     * for the whole download; it is now re-posted from
     * updateRecord (round 105) on the same 500ms cadence as
     * the service path, transitions included.
     */
    @Volatile
    private var progressFallbackActive = false

    @Volatile
    private var lastFallbackPostAtMs = 0L

    @Volatile
    private var lastFallbackKey: String? = null

    /** Round 106: trailing fallback post, mirroring the
     *  service's, so a throttled tick is never the last
     *  word when the engine then goes quiet. */
    @Volatile
    private var trailingFallbackJob: Job? = null

    /**
     * Round 106: true while [DownloadService] is created.
     * Decides who owns the progress set on an immediate
     * transitional push: the service (direct push updates
     * its posts in place), the fallback, or — service gone
     * while work continues — a freshly activated fallback,
     * so the shade never freezes ownerless.
     */
    @Volatile
    private var downloadServiceRunning = false

    /**
     * Round 107: last foreground-service raise attempt.
     * Re-raises after a refusal/destroy are throttled to
     * [SERVICE_RAISE_MIN_INTERVAL_MS] so a service the
     * system keeps refusing cannot loop create/destroy,
     * while a user action (notification tap, enqueue,
     * resume) always forces an immediate attempt under
     * its exemption.
     */
    @Volatile
    private var lastServiceRaiseAtMs = 0L

    internal fun onDownloadServiceCreated() {
        downloadServiceRunning = true
    }

    internal fun onDownloadServiceDestroyed() {
        downloadServiceRunning = false
    }

    /**
     * Round 113: panic (quick-exit) / task removal must NOT
     * stop downloads. Round 112 parked every active download
     * as PAUSED, stopped [DownloadService] explicitly and
     * cleared its notifications on panic — Jason: started a
     * download, watched a film, pressed panic, and the
     * notification was gone and the download stopped/paused
     * on reopen. That parking is removed entirely: there is
     * no panic-shutdown flag any more, so nothing in the
     * pump, the service re-raise, the progress fallback or
     * the paused alerts can be gated by a panic close.
     *
     * Instead, before the task is finished/removed (panic)
     * and when the app is opened again, this re-asserts the
     * downloads exactly as a Recents swipe is answered:
     * records loaded, queue pumped (runnable QUEUED work
     * starts/continues, DOWNLOADING jobs are untouched —
     * never paused, never cancelled), and the foreground
     * service force-raised while the app is still in the
     * foreground, so its start is exempt and
     * [DownloadService.onStartCommand] re-posts the progress
     * notification set as the foreground primary before the
     * task goes. The service is declared stopWithTask=false
     * and answers onTaskRemoved with KEEP_RUNNING +
     * re-assert, so finishAndRemoveTask / a Recents swipe
     * removes only the task, not the service, the process,
     * the transfers or their notification. If the raise is
     * refused anyway, [raiseDownloadService] hands the same
     * notification set to the directly-posted fallback and
     * the work keeps running in-process. Waiting-only work
     * (Wi-Fi/network gate, retry backoff) raises no service
     * but keeps its waiting notification post.
     *
     * [forceServiceReassert] is true for panic (re-post the
     * foreground notification even if the service is
     * already running, before task teardown) and false on
     * app open (only re-raise a service that is down).
     */
    fun ensureDownloadsKeepRunning(
        context: Context,
        forceServiceReassert: Boolean
    ) {
        ensureLoaded(context)
        pump()
        when {
            hasActiveWork() -> {
                if (forceServiceReassert ||
                    !downloadServiceRunning
                ) {
                    ensureDownloadServiceRunning(force = true)
                }
            }
            hasWaitingWork() ->
                // Gated/backoff queue: no service, but the
                // waiting notification set stays posted.
                clearProgressNotificationIfIdle()
            else -> Unit
        }
    }

    /**
     * Round 107: the service asserted its foreground post
     * — shade ownership hands back from the directly
     * posted fallback to the service (same ids/content,
     * so nothing visibly changes).
     */
    internal fun onDownloadServiceForegroundAsserted() {
        if (progressFallbackActive) {
            progressFallbackActive = false
            trailingFallbackJob?.cancel()
            trailingFallbackJob = null
            lastFallbackKey = null
        }
    }

    private val _records = MutableStateFlow<List<DownloadRecord>>(emptyList())
    private val _items = MutableStateFlow<List<DownloadItem>>(emptyList())

    /** All downloads, newest first. Collected by the Downloads UI. */
    val items: StateFlow<List<DownloadItem>> = _items.asStateFlow()

    /** Same flow as [items]. */
    val downloads: StateFlow<List<DownloadItem>> get() = items

    private val _pendingFocusId = MutableStateFlow<String?>(null)

    /**
     * Round 101 — "show this download" request for the Downloads
     * UI. Set by [enqueueResult] on Started/Duplicate (and by
     * [requestDownloadFocus]); the entry points navigate to the
     * Downloads section right after enqueueing, and the screen
     * collects this flow to expand/scroll to/highlight that title,
     * then calls [consumeDownloadFocus]. Null when nothing pending.
     */
    val pendingFocusId: StateFlow<String?> = _pendingFocusId.asStateFlow()

    /** Ask the Downloads UI to show download [id] (see [pendingFocusId]). */
    fun requestDownloadFocus(id: String) {
        _pendingFocusId.value = id
    }

    /** Clear the pending focus (UI calls this once it has shown it). */
    fun consumeDownloadFocus(id: String? = null) {
        if (id == null || _pendingFocusId.value == id) {
            _pendingFocusId.value = null
        }
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            // Round 111: a socket that delivers nothing for 30s
            // is stalled, not slow — fail it (resumable, bounded
            // retry / segment retry) instead of holding the
            // foreground service behind a dead connection for a
            // minute. Slow-but-moving transfers are unaffected:
            // the timeout is between packets, not overall.
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            // Round 111: keep segment connections warm for reuse
            // across segment retries and queued downloads.
            .connectionPool(
                okhttp3.ConnectionPool(16, 5, TimeUnit.MINUTES)
            )
            .build()
    }

    /**
     * Round 111: segmented downloads run on HTTP/1.1 so each
     * segment is a real separate TCP connection. Over HTTP/2 the
     * segments would multiplex onto one connection and share its
     * congestion window — exactly the per-connection cap
     * segmentation exists to defeat. A server that refuses
     * HTTP/1.1 fails the segment request, and the download falls
     * back through the normal bounded-retry / connections=1 path.
     */
    private val segmentedClient: OkHttpClient by lazy {
        client.newBuilder()
            .protocols(listOf(okhttp3.Protocol.HTTP_1_1))
            .build()
    }


    // ---- Lifecycle ----

    /**
     * Load persisted downloads into [items] (idempotent). Downloads
     * that were running when the process died are re-queued and
     * started again (in-process at once, foreground service raised
     * for background survival; round 101).
     */
    fun ensureLoaded(context: Context) {
        val ctx = context.applicationContext
        DownloadSettings.ensureLoaded(ctx)
        // Round 107: downloads parked as PAUSED by this load
        // (process died mid-transfer, auto-resume off) get
        // their paused Resume/Cancel alert below — before,
        // recovery silently parked them with no shade trace,
        // so after a Recents/process kill there was nothing
        // to resume from outside the app.
        val parkedOnLoad = mutableListOf<String>()
        synchronized(lock) {
            if (appContext != null) return
            appContext = ctx
            setRecords(
                DownloadLogic.reconcileOnLoad(DownloadStore.load(ctx))
                    .map { record ->
                        val withPartial =
                            if (record.status == DownloadStatus.COMPLETED ||
                                record.status == DownloadStatus.CANCELLED
                            ) {
                                record
                            } else {
                                // The partial file is the truth
                                // about progress. Round 111: a
                                // segmented download's truth is
                                // its prefix plus the segment
                                // part files (the .part alone is
                                // only the pre-segmentation
                                // prefix).
                                val partial = partialFile(ctx, record.id)
                                val plan = SegmentedDownload
                                    .readPlan(partial)
                                if (plan != null) {
                                    record.copy(
                                        downloadedBytes =
                                            SegmentedDownload
                                                .downloadedBytes(
                                                    plan,
                                                    SegmentedDownload
                                                        .partLengths(
                                                            partial, plan
                                                        )
                                                ),
                                        totalBytes = plan.totalBytes
                                    )
                                } else {
                                    record.copy(
                                        downloadedBytes =
                                            if (partial.exists()) {
                                                partial.length()
                                            } else {
                                                0L
                                            }
                                    )
                                }
                            }
                        // Auto-resume off: work that was queued /
                        // running when the process died parks as
                        // PAUSED on launch instead of restarting
                        // itself; the user resumes it manually.
                        if (!DownloadSettings.autoResume.value &&
                            withPartial.status == DownloadStatus.QUEUED
                        ) {
                            parkedOnLoad += withPartial.id
                            withPartial.copy(
                                status = DownloadStatus.PAUSED,
                                waitingForNetwork = false
                            )
                        } else {
                            withPartial
                        }
                    }
            )
            DownloadStore.save(ctx, _records.value, commit = true)
        }
        registerNetworkCallback(ctx)
        parkedOnLoad.forEach { postPausedNotification(it) }
        // Offline posters: backfill any download whose poster was
        // never cached (legacy entries, earlier fetch failure).
        _records.value.forEach { cachePoster(it.id) }
        if (_records.value.any { it.status == DownloadStatus.QUEUED }) {
            startWorkAndService()
        }
        // Round 110: a persisted retry backoff (process died
        // during it) still gets its timer.
        scheduleRetryPump()
    }

    /**
     * Settings changed (concurrent limit / Wi-Fi-only / auto-resume
     * / folder): enforce the Wi-Fi gate on active work at once and
     * pump whatever may now start.
     */
    fun onSettingsChanged(context: Context) {
        ensureLoaded(context)
        val ctx = appContext ?: return
        if (!onWifiOrEthernet(ctx) && DownloadSettings.wifiOnly.value) {
            yieldActiveToWifiGate()
        }
        refreshItems()
        if (_records.value.any { it.status == DownloadStatus.QUEUED }) {
            startWorkAndService()
        }
        pump()
        // Round 106: a notifications-toggle / concurrent-limit
        // change applies to the shade set at once — children
        // appear/disappear now, not at the next tick.
        if (_records.value.any { it.isActive }) {
            pushProgressNotificationsNow(
                activateFallbackIfNoService = false
            )
        }
    }

    // ---- Network gate / auto-resume ----

    @Volatile
    private var networkCallbackRegistered = false

    private fun registerNetworkCallback(ctx: Context) {
        if (networkCallbackRegistered) return
        networkCallbackRegistered = true
        try {
            val connectivity =
                ctx.getSystemService(ConnectivityManager::class.java)
                    ?: return
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivity.registerNetworkCallback(
                request,
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        // Network (back): gated queue and, when
                        // auto-resume is on, network-interrupted
                        // downloads may start again.
                        refreshItems()
                        if (_records.value.any {
                                it.status == DownloadStatus.QUEUED
                            }
                        ) {
                            startWorkAndService()
                        }
                        pump()
                    }

                    override fun onCapabilitiesChanged(
                        network: Network,
                        capabilities: NetworkCapabilities
                    ) {
                        // Round 101: never judge Wi-Fi from this one
                        // network — a VPN network reports TRANSPORT_VPN
                        // even over Wi-Fi. Recompute from all networks.
                        refreshItems()
                        if (DownloadSettings.wifiOnly.value &&
                            !onWifiOrEthernet(ctx)
                        ) {
                            yieldActiveToWifiGate()
                        } else {
                            pump()
                        }
                    }

                    override fun onLost(network: Network) {
                        refreshItems()
                        if (DownloadSettings.wifiOnly.value &&
                            !onWifiOrEthernet(ctx)
                        ) {
                            yieldActiveToWifiGate()
                        } else {
                            pump()
                        }
                    }
                }
            )
        } catch (e: Exception) {
            Log.w(TAG, "Could not register network callback", e)
            networkCallbackRegistered = false
        }
    }

    /** Active downloads yield to the Wi-Fi gate: back to QUEUED
     *  (partial kept), they restart when Wi-Fi returns. */
    private fun yieldActiveToWifiGate() {
        for (record in _records.value.filter {
            it.status == DownloadStatus.DOWNLOADING &&
                !it.wifiGateOverride
        }) {
            // Round 110: never overwrite a pending user
            // pause/cancel/delete with the gate's WAIT — that
            // would resurrect a download the user just stopped
            // back to QUEUED when Wi-Fi returns.
            val claimed = synchronized(lock) {
                if (control[record.id] != null) {
                    false
                } else {
                    control[record.id] = Control.WAIT
                    true
                }
            }
            if (!claimed) continue
            // Round 106: the gate, not the user, is stopping
            // this one — no pausing/cancelling overlay may
            // outlive the yield and mislabel the queued
            // download it lands as.
            DownloadNotifications.clearTransitional(record.id)
            cancelCalls(record.id)
            jobs[record.id]?.cancel()
        }
    }

    /**
     * Every network the device has, as gate snapshots. Round 101:
     * the active network alone lies under a VPN (transport VPN
     * even over Wi-Fi), which held Wi-Fi-only downloads at 0%
     * forever; the underlying Wi-Fi network is in this list.
     */
    private fun networkSnapshots(
        ctx: Context
    ): List<DownloadGate.NetworkSnapshot> = try {
        val connectivity =
            ctx.getSystemService(ConnectivityManager::class.java)
        connectivity?.allNetworks?.mapNotNull { network ->
            connectivity.getNetworkCapabilities(network)?.let { caps ->
                DownloadGate.NetworkSnapshot(
                    transports = buildSet {
                        if (caps.hasTransport(
                                NetworkCapabilities.TRANSPORT_WIFI
                            )
                        ) add(DownloadGate.Transport.WIFI)
                        if (caps.hasTransport(
                                NetworkCapabilities.TRANSPORT_ETHERNET
                            )
                        ) add(DownloadGate.Transport.ETHERNET)
                        if (caps.hasTransport(
                                NetworkCapabilities.TRANSPORT_CELLULAR
                            )
                        ) add(DownloadGate.Transport.CELLULAR)
                        if (caps.hasTransport(
                                NetworkCapabilities.TRANSPORT_VPN
                            )
                        ) add(DownloadGate.Transport.VPN)
                    },
                    hasInternet = caps.hasCapability(
                        NetworkCapabilities.NET_CAPABILITY_INTERNET
                    )
                )
            }
        }.orEmpty()
    } catch (e: Exception) {
        emptyList()
    }

    private fun onWifiOrEthernet(ctx: Context): Boolean =
        DownloadGate.isOnWifiOrEthernet(networkSnapshots(ctx))

    private fun hasNetwork(ctx: Context): Boolean =
        DownloadGate.hasInternet(networkSnapshots(ctx))

    /** Alias of [ensureLoaded]. */
    fun init(context: Context) = ensureLoaded(context)

    /** True when the API 33+ POST_NOTIFICATIONS grant is held. */
    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true
        }
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * True when a notification may actually be shown: the
     * grant AND the phone's per-app notifications switch
     * (round 102 — the grant alone said yes while the system
     * switch silently dropped every post).
     */
    fun canPostNotifications(context: Context): Boolean =
        hasNotificationPermission(context) &&
            androidx.core.app.NotificationManagerCompat
                .from(context).areNotificationsEnabled()

    // ---- Public API ----

    /**
     * Start downloading [url] in the app. [title] / [posterUrl] /
     * [quality] / [sourceType] describe the chosen link for the
     * Downloads list; [catalogueRef] files it under the Movies /
     * Series tab and enables View details (null = unknown, All
     * only). Watched state is download-local either way.
     * Returns the download's id, or "" when the request was
     * rejected. Never blocks the caller.
     */
    fun enqueue(
        context: Context,
        url: String,
        title: String,
        posterUrl: String?,
        quality: String? = null,
        sourceType: String? = null,
        catalogueRef: DownloadCatalogueRef? = null
    ): String = when (
        val result = enqueueResult(
            context, url, title, posterUrl, quality, sourceType,
            catalogueRef
        )
    ) {
        is EnqueueResult.Started -> result.id
        else -> ""
    }

    /** Outcome of an enqueue attempt (duplicate-aware). */
    sealed interface EnqueueResult {
        data class Started(val id: String) : EnqueueResult
        /** Same title/episode + quality already active, paused or
         *  completed; [existing] is that download. */
        data class Duplicate(val existing: DownloadItem) : EnqueueResult
        data object Rejected : EnqueueResult
    }

    fun enqueueResult(
        context: Context,
        url: String,
        title: String,
        posterUrl: String?,
        quality: String? = null,
        sourceType: String? = null,
        catalogueRef: DownloadCatalogueRef? = null
    ): EnqueueResult {
        ensureLoaded(context)
        return enqueueInternal(
            title, url, posterUrl, quality, sourceType, catalogueRef
        )
    }

    /** Context-free form (after [ensureLoaded]); null when rejected
     *  or a duplicate. */
    fun enqueue(title: String, url: String, posterUrl: String? = null): String? =
        (enqueueInternal(title, url, posterUrl, null, null, null)
            as? EnqueueResult.Started)?.id

    private fun enqueueInternal(
        title: String,
        url: String,
        posterUrl: String?,
        quality: String?,
        sourceType: String?,
        catalogueRef: DownloadCatalogueRef?
    ): EnqueueResult {
        val ctx = appContext ?: return EnqueueResult.Rejected
        val cleanUrl = url.trim()
        if (!DownloadLogic.isDownloadableUrl(cleanUrl)) {
            return EnqueueResult.Rejected
        }
        val cleanTitle = title.trim().ifBlank { cleanUrl }
        // Round 105: an unnamed quality arrives as the literal
        // "null" / "Unknown" — never store (or print) that word.
        val cleanQuality = downloadQualityLabel(quality)
        val record: DownloadRecord
        synchronized(lock) {
            // Duplicate guard: same title/episode + same quality
            // already active, paused or completed is blocked (a
            // different quality is allowed; failed/cancelled never
            // blocks). The existing entry first gains any catalogue
            // identity this caller knows, so a legacy entry gains
            // its tab / View-details identity too.
            findDuplicateDownload(
                _records.value, cleanTitle, cleanQuality, catalogueRef
            )?.let { existing ->
                var current = existing
                if (existing.catalogueRef == null &&
                    catalogueRef != null
                ) {
                    current = existing.withCatalogueRef(catalogueRef)
                    setRecords(_records.value.map {
                        if (it.id == existing.id) current else it
                    })
                    DownloadStore.save(ctx, _records.value, commit = true)
                }
                requestDownloadFocus(current.id)
                return EnqueueResult.Duplicate(current.toItem())
            }
            // Keep different qualities of one title apart on disk.
            val nameTitle = if (cleanQuality != null &&
                !cleanTitle.contains(cleanQuality, ignoreCase = true)
            ) {
                "$cleanTitle $cleanQuality"
            } else {
                cleanTitle
            }
            val fileName = DownloadLogic.dedupeFileName(
                DownloadLogic.fileNameFor(nameTitle, cleanUrl),
                _records.value.map { it.fileName }
            )
            val now = System.currentTimeMillis()
            record = DownloadRecord(
                id = UUID.randomUUID().toString(),
                title = cleanTitle,
                url = cleanUrl,
                posterUrl = posterUrl?.trim()?.takeIf { it.isNotBlank() },
                quality = cleanQuality,
                sourceType = sourceType?.trim()?.takeIf { it.isNotBlank() },
                mediaType = normalizeMediaType(catalogueRef?.mediaType),
                contentId = catalogueRef?.contentId ?: 0,
                seasonId = catalogueRef?.seasonId ?: 0,
                episodeId = catalogueRef?.episodeId ?: 0,
                catalogueTitle = catalogueRef?.title,
                catalogueFaTitle = catalogueRef?.faTitle,
                seasonTitle = catalogueRef?.seasonTitle,
                episodeTitle = catalogueRef?.episodeTitle,
                fileName = fileName,
                mimeType = DownloadLogic.mimeTypeFor(fileName),
                status = DownloadStatus.QUEUED,
                createdAt = now,
                updatedAt = now
            )
            setRecords(listOf(record) + _records.value)
            DownloadStore.save(ctx, _records.value, commit = true)
        }
        cachePoster(record.id)
        requestDownloadFocus(record.id)
        startWorkAndService()
        return EnqueueResult.Started(record.id)
    }

    /** Pause a QUEUED/DOWNLOADING item. True when it paused. */
    fun pause(context: Context, id: String): Boolean {
        ensureLoaded(context); return pause(id)
    }

    fun pause(id: String): Boolean {
        // Round 110: status check + control set are atomic with
        // the publish completion commit (same lock), so a pause
        // can neither be lost behind a COMPLETED it raced nor
        // leave a stale PAUSE control behind a download that had
        // already finished.
        val job: Job?
        synchronized(lock) {
            val record = record(id) ?: return false
            if (!DownloadLogic.canPause(record.status)) return false
            job = jobs[id]
            if (job != null) control[id] = Control.PAUSE
        }
        if (job == null) {
            control.remove(id)
            updateRecord(id, commit = true) {
                it.copy(
                    status = DownloadStatus.PAUSED, speedBytesPerSec = 0L,
                    etaSeconds = -1L, waitingForNetwork = false,
                    wifiGateOverride = false
                )
            }
            // Round 105: keep a Resume notification visible
            // for an in-app pause too (before, only a shade
            // pause left one; the progress notification just
            // vanished with the service).
            postPausedNotification(id)
            // Round 106: the remaining downloads' set (if
            // any) re-syncs at once; idle cleanup follows.
            pushProgressNotificationsNow(
                activateFallbackIfNoService = false
            )
            clearProgressNotificationIfIdle()
        } else {
            // Round 106: show the paused state NOW, not when
            // the job happens to land — until then the shade
            // kept saying "Downloading…" with a live Pause.
            // The transitional post carries Cancel only; the
            // landing replaces it with the paused Resume
            // alert (handleControl), same id discipline.
            DownloadNotifications.markTransitional(
                id, DownloadTransitionalState.PAUSING
            )
            pushProgressNotificationsNow(
                activateFallbackIfNoService = true
            )
            cancelCalls(id)
            job.cancel()
        }
        return true
    }

    /**
     * Round 105: leave the paused Resume/Cancel notification
     * behind for [id] once it is actually PAUSED, wherever
     * the pause came from — in-app, shade, or pause-all on
     * the FGS timeout. Its id differs from the progress
     * notification's, so the service stopping (or the
     * fallback progress post being cleared) cannot take it
     * down; resume/cancel/delete clear it explicitly.
     */
    private fun postPausedNotification(id: String) {
        val ctx = appContext ?: return
        record(id)?.takeIf { it.status == DownloadStatus.PAUSED }
            ?.let { DownloadNotifications.postPaused(ctx, it) }
    }

    /** Resume a PAUSED (or FAILED) item. True when it resumed. */
    fun resume(context: Context, id: String): Boolean {
        ensureLoaded(context); return resume(id)
    }

    fun resume(id: String): Boolean {
        // Round 110: resume tapped while a pause/cancel is still
        // landing (status still DOWNLOADING, job cancelling) used
        // to be a dead tap — canResume said no, then the pause
        // landed PAUSED. The latest tap now wins: the pending
        // control becomes REQUEUE, the landing job leaves the
        // record QUEUED, and the finally pump starts one fresh
        // job (pump refuses while the old job is in the map, so
        // the two never overlap).
        synchronized(lock) {
            val record = record(id) ?: return false
            val pending = control[id]
            val landing = jobs[id] != null &&
                (pending == Control.PAUSE ||
                    pending == Control.CANCEL)
            if (!landing && !DownloadLogic.canResume(record.status)) {
                return false
            }
            control[id] = if (jobs[id] != null) {
                Control.REQUEUE
            } else {
                control.remove(id)
                return@synchronized
            }
        }
        return requeue(id)
    }

    /** Ids whose stale link a notification resume is
     *  refreshing right now (repeat taps wait). */
    private val refreshingNotificationResumes =
        java.util.Collections.newSetFromMap(
            java.util.concurrent.ConcurrentHashMap<String, Boolean>()
        )

    /**
     * Round 110 — Resume tapped on a download notification.
     * A download that FAILED on a dead link (HTTP 404/410)
     * re-resolves its link against the catalogue first,
     * exactly like the in-app retry (DownloadsScreen
     * retryDownload, round 106): before, the notification
     * Resume retried the same dead URL forever. A fresh
     * link starts as a new download with the same identity
     * and only then is the dead entry removed; no fresh
     * link (offline, title/quality gone) falls back to the
     * plain resume, so the tap is never dead. Every other
     * state is the plain [resume] (waiting downloads
     * included: requeue bypasses gate/backoff).
     */
    fun resumeFromNotification(context: Context, id: String): Boolean {
        ensureLoaded(context)
        val record = record(id) ?: return false
        val ref = record.catalogueRef
        if (record.status != DownloadStatus.FAILED ||
            !isStaleDownloadLinkError(record.errorMessage) ||
            ref == null
        ) {
            return resume(id)
        }
        if (!refreshingNotificationResumes.add(id)) return true
        val ctx = appContext ?: run {
            refreshingNotificationResumes.remove(id)
            return resume(id)
        }
        scope.launch {
            try {
                val fresh = refreshDownloadSource(
                    ctx, ref, record.quality, record.sourceType
                )
                if (fresh == null || fresh.url.isBlank() ||
                    fresh.url == record.url
                ) {
                    resume(id)
                } else {
                    when (enqueueResult(
                        context = ctx,
                        url = fresh.url,
                        title = record.title,
                        posterUrl = record.posterUrl,
                        quality = downloadQualityLabel(fresh.quality)
                            ?: record.quality,
                        sourceType = fresh.type
                            .takeIf { it.isNotBlank() }
                            ?: record.sourceType,
                        catalogueRef = ref
                    )) {
                        is EnqueueResult.Started ->
                            delete(ctx, id, deleteFile = true)
                        // Duplicate/refused: keep the failed
                        // row and its Resume alert.
                        else -> Unit
                    }
                }
            } finally {
                refreshingNotificationResumes.remove(id)
            }
        }
        return true
    }

    /** Cancel a QUEUED/DOWNLOADING/PAUSED item (keeps the row). */
    fun cancel(context: Context, id: String): Boolean {
        ensureLoaded(context); return cancel(id)
    }

    fun cancel(id: String): Boolean {
        // Round 110: atomic with the publish completion commit
        // (see pause) — a cancel that wins the lock aborts the
        // publish; one that loses sees COMPLETED and refuses
        // instead of leaving a stale CANCEL control.
        val job: Job?
        synchronized(lock) {
            val record = record(id) ?: return false
            if (!DownloadLogic.canCancel(record.status)) return false
            job = jobs[id]
            if (job != null) control[id] = Control.CANCEL
        }
        // Round 104: clear its paused shade alert (see requeue).
        appContext?.let { DownloadNotifications.cancelRecordAlert(it, id) }
        if (job == null) {
            control.remove(id)
            finalizeCancel(id)
            // Round 106: a queued/paused cancel lands at
            // once; its progress post (if it had one) and
            // the rest of the set sync immediately, not at
            // the next tick of another download.
            pushProgressNotificationsNow(
                activateFallbackIfNoService = false
            )
            clearProgressNotificationIfIdle()
        } else {
            // Round 106: cancelled state from the tap, no
            // actions left to tap, until the job lands and
            // finalizeCancel removes the post outright.
            DownloadNotifications.markTransitional(
                id, DownloadTransitionalState.CANCELLING
            )
            pushProgressNotificationsNow(
                activateFallbackIfNoService = true
            )
            cancelCalls(id)
            job.cancel()
        }
        return true
    }

    /** Start a FAILED/CANCELLED (or PAUSED) item again. */
    fun retry(context: Context, id: String): Boolean {
        ensureLoaded(context); return retry(id)
    }

    fun retry(id: String): Boolean {
        synchronized(lock) {
            val record = record(id) ?: return false
            if (!DownloadLogic.canRetry(record.status)) return false
            // Round 110: if the failed/paused job is still
            // landing, REQUEUE makes its finally pump start the
            // fresh job exactly once (see resume).
            if (jobs[id] != null) {
                control[id] = Control.REQUEUE
            } else {
                control.remove(id)
            }
        }
        return requeue(id)
    }

    /**
     * Remove an item from the list; with [deleteFile] its
     * downloaded/partial file is deleted too. The partial is always
     * discarded either way.
     */
    fun delete(context: Context, id: String, deleteFile: Boolean = true): Boolean {
        ensureLoaded(context); return delete(id, deleteFile)
    }

    fun delete(id: String, deleteFile: Boolean): Boolean {
        val ctx = appContext ?: return false
        val existing: DownloadRecord
        synchronized(lock) {
            existing = _records.value.firstOrNull { it.id == id }
                ?: return false
            setRecords(_records.value.filterNot { it.id == id })
            DownloadStore.save(ctx, _records.value, commit = true)
            // Round 110: DELETE is set atomically with the record
            // removal, so a publish in flight sees it and aborts
            // instead of resurrecting the file (see
            // publishAndComplete).
            control[id] = Control.DELETE
        }
        // Round 104: no shade alert for a deleted download.
        DownloadNotifications.cancelRecordAlert(ctx, id)
        // Round 106: nor a progress post — deleting one of
        // several concurrent downloads removes exactly its
        // notification; the rest of the set re-syncs now.
        DownloadNotifications.cancelProgressFor(ctx, id)
        val job = jobs[id]
        cancelCalls(id)
        job?.cancel()
        scope.launch {
            // Wait for the writer to actually stop before unlinking.
            job?.join()
            SegmentedDownload.deleteSegmentFiles(partialFile(ctx, id))
            partialFile(ctx, id).delete()
            posterFile(ctx, id).delete()
            if (deleteFile) deleteOutputFile(ctx, existing)
            control.remove(id)
        }
        pushProgressNotificationsNow(
            activateFallbackIfNoService = false
        )
        clearProgressNotificationIfIdle()
        return true
    }

    /**
     * Bulk [delete] for selection mode: removes every id in [ids]
     * in one records update (one persisted save, not one per item),
     * cancelling any running jobs and discarding partials; with
     * [deleteFile] the finished files are deleted too. Unknown ids
     * are ignored. Returns how many entries were removed.
     */
    fun deleteMany(
        context: Context,
        ids: Collection<String>,
        deleteFile: Boolean = true
    ): Int {
        ensureLoaded(context)
        val ctx = appContext ?: return 0
        val wanted = ids.toSet()
        if (wanted.isEmpty()) return 0
        val removed: List<DownloadRecord>
        synchronized(lock) {
            removed = _records.value.filter { it.id in wanted }
            if (removed.isEmpty()) return 0
            setRecords(_records.value.filterNot { it.id in wanted })
            DownloadStore.save(ctx, _records.value, commit = true)
            // Round 110: as delete() — abort any publish in flight.
            removed.forEach { control[it.id] = Control.DELETE }
        }
        for (record in removed) {
            // Round 105: no standing paused/finished shade
            // alert for a bulk-deleted download (single delete
            // already cleared its own; this path did not).
            DownloadNotifications.cancelRecordAlert(ctx, record.id)
            // Round 106: progress posts go with their rows.
            DownloadNotifications.cancelProgressFor(ctx, record.id)
            val job = jobs[record.id]
            cancelCalls(record.id)
            job?.cancel()
            scope.launch {
                // Wait for the writer to actually stop before unlinking.
                job?.join()
                SegmentedDownload.deleteSegmentFiles(
                    partialFile(ctx, record.id)
                )
                partialFile(ctx, record.id).delete()
                posterFile(ctx, record.id).delete()
                if (deleteFile) deleteOutputFile(ctx, record)
                control.remove(record.id)
            }
        }
        pushProgressNotificationsNow(
            activateFallbackIfNoService = false
        )
        clearProgressNotificationIfIdle()
        return removed.size
    }

    /**
     * Remove every COMPLETED item from the list. Files stay on the
     * device. Returns how many entries were cleared.
     */
    fun clearCompleted(context: Context): Int {
        ensureLoaded(context)
        val ctx = appContext ?: return 0
        synchronized(lock) {
            val clearedRecords = _records.value.filter {
                it.status == DownloadStatus.COMPLETED
            }
            val cleared = clearedRecords.size
            if (cleared == 0) return 0
            clearedRecords.forEach {
                posterFile(ctx, it.id).delete()
                // Round 105: clearing the row clears its
                // finished shade alert with it.
                DownloadNotifications.cancelRecordAlert(ctx, it.id)
                // Round 106: and any progress post it held.
                DownloadNotifications.cancelProgressFor(ctx, it.id)
            }
            setRecords(
                _records.value.filterNot {
                    it.status == DownloadStatus.COMPLETED
                }
            )
            DownloadStore.save(ctx, _records.value, commit = true)
            return cleared
        }
    }

    /**
     * Play a COMPLETED item's file in NamaPlay's own player.
     * Round 103: the player gets the download id + the resume
     * position stored on the record — and NO catalogue identity
     * or history URL — so playbackEntry stays null there and
     * watching a download never creates or moves a Continue
     * Watching / Home entry (nor a watched-episode mark, nor a
     * streamed next episode). Position/finished save back onto
     * this record only ([updateWatchedProgress]); a finished
     * download passes no resume and replays from the start.
     * False when nothing to play.
     */
    fun play(context: Context, id: String): Boolean {
        ensureLoaded(context)
        val record = record(id) ?: return false
        val uri = record.outputUri?.let { Uri.parse(it) } ?: return false
        if (record.status != DownloadStatus.COMPLETED) return false
        val ref = record.catalogueRef
        return try {
            VideoPlayerActivity.startDownload(
                context = context,
                videoUrl = uri.toString(),
                downloadId = record.id,
                resumePositionMs = record.watchedResumePositionMs,
                title = ref?.title ?: record.title,
                faTitle = ref?.faTitle ?: record.catalogueFaTitle,
                seasonTitle = ref?.seasonTitle ?: record.seasonTitle,
                episodeTitle = ref?.episodeTitle ?: record.episodeTitle,
                image = record.posterUrl,
                quality = record.quality
            )
            true
        } catch (e: Exception) {
            Log.w(TAG, "Could not play download $id in player", e)
            false
        }
    }

    /**
     * Save a download-playback position onto the download record
     * — the only store download playback writes (round 103).
     * Called by the player periodically, on pause/close and at
     * the end; committed, so the position survives an immediate
     * process death. A record
     * deleted while playing is never resurrected. False when
     * the download no longer exists.
     */
    fun updateWatchedProgress(
        context: Context,
        id: String,
        positionMs: Long,
        durationMs: Long,
        ended: Boolean
    ): Boolean {
        ensureLoaded(context)
        if (record(id) == null) return false
        updateRecord(id, commit = true) { record ->
            DownloadLogic.withWatchedProgress(
                record, positionMs, durationMs, ended
            )
        }
        return true
    }

    /** External players offered for downloaded files: always
     *  shown; an absent tap toasts app_not_installed with
     *  [displayName], exactly like the streaming options. */
    enum class ExternalPlayer(
        val displayName: String,
        val packages: List<String>
    ) {
        VLC("VLC Player", listOf("org.videolan.vlc")),
        MX("MX Player", listOf(
            "com.mxtech.videoplayer.ad", "com.mxtech.videoplayer.pro"
        )),
        KM("KM Player", listOf(
            "com.kmplayer", "com.kmplayerpro",
            "com.kmplayer.google", "com.kmplayer.d"
        ))
    }

    /** Installed package for [player], or null when not installed. */
    fun installedPackage(
        context: Context, player: ExternalPlayer
    ): String? = player.packages.firstOrNull { pkg ->
        try {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(pkg, 0)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** External players actually installed (detection helper;
     *  the play-options UI always shows every player). */
    fun installedExternalPlayers(
        context: Context
    ): List<ExternalPlayer> =
        ExternalPlayer.entries.filter {
            installedPackage(context, it) != null
        }

    /**
     * Play a COMPLETED download in an external player. The file is
     * handed over as its content URI (MediaStore / SAF tree /
     * FileProvider for app-folder files) with a read grant — never
     * a raw file:// path. False when the player vanished or the
     * intent was refused.
     */
    fun playExternal(
        context: Context, id: String, player: ExternalPlayer
    ): Boolean {
        ensureLoaded(context)
        val record = record(id) ?: return false
        if (record.status != DownloadStatus.COMPLETED) return false
        val pkg = installedPackage(context, player) ?: return false
        var uri = record.outputUri?.let { Uri.parse(it) } ?: return false
        if (uri.scheme == "file") {
            uri = try {
                FileProvider.getUriForFile(
                    context, "${context.packageName}.fileprovider",
                    File(uri.path ?: return false)
                )
            } catch (e: Exception) {
                Log.w(TAG, "No FileProvider URI for download $id", e)
                return false
            }
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, record.mimeType)
            setPackage(pkg)
            clipData = ClipData.newUri(
                context.contentResolver, record.fileName, uri
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return try {
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Could not play download $id in $player", e)
            false
        }
    }

    /** Share a COMPLETED item's file. False when nothing to share. */
    fun share(context: Context, id: String): Boolean {
        ensureLoaded(context)
        val record = record(id) ?: return false
        val uri = record.outputUri?.let { Uri.parse(it) } ?: return false
        if (record.status != DownloadStatus.COMPLETED) return false
        val send = Intent(Intent.ACTION_SEND).apply {
            type = record.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(context.contentResolver, record.fileName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, record.title).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Could not share download $id", e)
            false
        }
    }

    /**
     * Round 102: open the exact downloads folder — the storage
     * card opens Download/NamaPlay itself, one download opens
     * the Movies/Series subfolder holding its file (a chosen SAF
     * tree opens the same subfolder inside that tree). Never
     * the phone's Downloads root: the old
     * ACTION_VIEW_DOWNLOADS fallback landed there, so it is
     * gone; when no file manager accepts the folder document,
     * the system folder picker is opened AT that folder
     * (EXTRA_INITIAL_URI), and if even that is refused this
     * returns false and the screen says so honestly.
     */
    fun openFolder(context: Context, id: String? = null): Boolean {
        ensureLoaded(context)
        val record = id?.let { record(it) }
        // Where this download's file really is decides the
        // folder: a file published to Download/NamaPlay opens
        // that subfolder even if a SAF tree was chosen later,
        // and a SAF file opens inside its tree.
        val recordedParent = record?.let {
            downloadParentRelativePath(it.outputPath)
        }
        val tree = DownloadSettings.folderTreeUri.value
        if (recordedParent == null && tree != null &&
            (record == null || isInChosenTree(context, record, tree))
        ) {
            if (openSafFolder(context, tree, record)) return true
            // A chosen tree that no longer opens must not fall
            // through to a different folder than the file's.
            if (record != null) return false
        }
        val relativePath = recordedParent
            ?: downloadFolderRelativePath(
                record?.mediaType, itemSpecific = record != null
            )
        // Best effort: an empty Download/NamaPlay may not exist
        // yet (nothing downloaded); creating it lets the
        // document intent land in it instead of erroring.
        try {
            val downloadsDir = Environment
                .getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_DOWNLOADS
                )
            if (downloadsDir != null) {
                File(downloadsDir, relativePath.removePrefix(
                    "${Environment.DIRECTORY_DOWNLOADS}/"
                )).mkdirs()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not create $relativePath", e)
        }
        val docId = downloadFolderDocumentId(relativePath)
        val authority = "com.android.externalstorage.documents"
        val documentUri = DocumentsContract
            .buildDocumentUri(authority, docId)
        val treeUri = DocumentsContract
            .buildTreeDocumentUri(authority, docId)
        return startFolderIntent(context, listOf(
            folderViewIntent(documentUri),
            folderViewIntent(treeUri),
            // Last resort, still AT the folder: the system
            // picker opened on Download/NamaPlay[/Movies].
            Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    putExtra(
                        DocumentsContract.EXTRA_INITIAL_URI,
                        DocumentsContract.buildDocumentUriUsingTree(
                            treeUri, docId
                        )
                    )
                }
            }
        ))
    }

    /** True when [record]'s file lives in the chosen SAF tree. */
    private fun isInChosenTree(
        context: Context, record: DownloadRecord, tree: String
    ): Boolean {
        val uri = record.outputUri?.let { Uri.parse(it) }
            ?: return true // not published yet: chosen tree it is
        if (!DocumentsContract.isDocumentUri(context, uri)) {
            return false
        }
        val treeUri = Uri.parse(tree)
        if (uri.authority != treeUri.authority) return false
        return try {
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val docId = DocumentsContract.getDocumentId(uri)
            docId == treeDocId || docId.startsWith("$treeDocId/")
        } catch (e: Exception) {
            Log.w(TAG, "Could not match download to chosen tree", e)
            false
        }
    }

    /**
     * Open the chosen SAF tree, or the Movies/Series subfolder
     * inside it for one download. The file's own parent
     * document wins when its id is path-like (external
     * storage); otherwise the named subfolder is looked up,
     * and the tree root is used only when the subfolder truly
     * is not there (publish fell back to the root, so that is
     * where the file is).
     */
    private fun openSafFolder(
        context: Context, tree: String, record: DownloadRecord?
    ): Boolean {
        val treeUri = Uri.parse(tree)
        val treeDocId = try {
            DocumentsContract.getTreeDocumentId(treeUri)
        } catch (e: Exception) {
            Log.w(TAG, "Chosen folder tree is unreadable", e)
            return false
        }
        var targetDocId = treeDocId
        if (record != null) {
            val parentDocId = record.outputUri
                ?.let { Uri.parse(it) }
                ?.takeIf {
                    DocumentsContract.isDocumentUri(context, it)
                }
                ?.let {
                    try {
                        DocumentsContract.getDocumentId(it)
                    } catch (e: Exception) {
                        null
                    }
                }
                ?.substringBeforeLast('/', "")
                ?.takeIf {
                    it == treeDocId || it.startsWith("$treeDocId/")
                }
            val subfolder = downloadSubfolder(record.mediaType)
            targetDocId = parentDocId
                ?: subfolder?.let {
                    safFindChildDir(context, treeUri, treeDocId, it)
                }
                ?: treeDocId
        }
        val documentUri = DocumentsContract
            .buildDocumentUriUsingTree(treeUri, targetDocId)
        return startFolderIntent(context, listOf(
            folderViewIntent(documentUri),
            Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    putExtra(
                        DocumentsContract.EXTRA_INITIAL_URI, documentUri
                    )
                }
            }
        ))
    }

    /** ACTION_VIEW on a folder document, with uri grants. */
    private fun folderViewIntent(uri: Uri): Intent =
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "vnd.android.document/directory")
            clipData = ClipData.newRawUri("NamaPlay", uri)
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
            )
        }

    /** First candidate a handler accepts wins; false if none. */
    private fun startFolderIntent(
        context: Context, candidates: List<Intent>
    ): Boolean {
        for (intent in candidates) {
            if (context !is Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(intent)
                return true
            } catch (e: Exception) {
                Log.w(TAG, "Open-folder candidate failed", e)
            }
        }
        return false
    }

    fun item(id: String): DownloadItem? =
        _items.value.firstOrNull { it.id == id }

    // ---- Service plumbing (internal) ----

    internal fun recordsSnapshot(): List<DownloadRecord> = _records.value

    internal fun hasActiveWork(): Boolean {
        if (jobs.isNotEmpty()) return true
        val ctx = appContext ?: return false
        // Queued-but-gated work (Wi-Fi-only / waiting for network)
        // is not active: the service stops and the network
        // callback restarts it when the gate opens.
        return _records.value.any {
            it.status == DownloadStatus.DOWNLOADING ||
                (it.status == DownloadStatus.QUEUED && mayStartNow(ctx, it))
        }
    }

    /**
     * Round 110: QUEUED downloads held only by the Wi-Fi-only
     * gate (for their notification's waiting-for-Wi-Fi
     * wording). Empty when the gate is off / on Wi-Fi.
     */
    internal fun wifiWaitingIds(
        records: List<DownloadRecord>
    ): Set<String> {
        val ctx = appContext ?: return emptySet()
        DownloadSettings.ensureLoaded(ctx)
        if (!DownloadSettings.wifiOnly.value ||
            onWifiOrEthernet(ctx)
        ) {
            return emptySet()
        }
        return records.filter {
            it.status == DownloadStatus.QUEUED &&
                !it.wifiGateOverride && !it.waitingForNetwork
        }.map { it.id }.toSet()
    }

    /**
     * Round 110: waiting work — QUEUED records the gate /
     * backoff / concurrent limit is holding. The service
     * stops for these (nothing is transferring), but their
     * notification must stay in the shade with Resume, so
     * idle cleanup posts the waiting set instead of
     * cancelling it.
     */
    internal fun hasWaitingWork(): Boolean =
        _records.value.any { it.status == DownloadStatus.QUEUED }

    private fun mayStartNow(ctx: Context, record: DownloadRecord): Boolean =
        // Round 110: a download in retry backoff is not runnable
        // yet — the service must not stay up for it and pump
        // must not relaunch it early (the old tight loop).
        record.nextRetryAtMs <= System.currentTimeMillis() &&
            DownloadGate.mayStart(
                wifiOnly = DownloadSettings.wifiOnly.value,
                onWifiOrEthernet = onWifiOrEthernet(ctx),
                hasNetwork = hasNetwork(ctx),
                waitingForNetwork = record.waitingForNetwork,
                autoResume = DownloadSettings.autoResume.value,
                wifiGateOverride = record.wifiGateOverride
            )

    /** Round 110: one timer that pumps when the earliest retry
     *  backoff expires. */
    @Volatile
    private var retryPumpJob: Job? = null

    private fun scheduleRetryPump() {
        val now = System.currentTimeMillis()
        val earliest = _records.value
            .filter {
                it.status == DownloadStatus.QUEUED &&
                    it.nextRetryAtMs > now
            }
            .minOfOrNull { it.nextRetryAtMs } ?: return
        retryPumpJob?.cancel()
        retryPumpJob = scope.launch {
            delay((earliest - now).coerceAtLeast(1L) + 50L)
            // Backoff over: start whatever may run now (the
            // Wi-Fi/network gates still apply inside pump).
            startWorkAndService()
            scheduleRetryPump()
        }
    }

    /**
     * Starts QUEUED downloads up to the concurrent-limit setting,
     * honouring the Wi-Fi-only / auto-resume network gate
     * ([DownloadGate.mayStart]).
     */
    internal fun pump() {
        // Round 113: no panic gate — network callback, retry
        // timer, task-removed (panic or Recents swipe) and
        // landing-job finally blocks all funnel through here
        // and must keep runnable work moving.
        val ctx = appContext ?: return
        DownloadSettings.ensureLoaded(ctx)
        val wifi = onWifiOrEthernet(ctx)
        val network = hasNetwork(ctx)
        synchronized(lock) {
            val queued = _records.value
                .filter { it.status == DownloadStatus.QUEUED }
                .sortedBy { it.createdAt }
            for (next in queued) {
                if (jobs.size >= DownloadSettings.maxConcurrent.value) break
                if (jobs.containsKey(next.id)) continue
                // Round 110: a pending user stop wins over the
                // queue — never launch a download whose pause/
                // cancel/delete is still being settled, and never
                // clear that control here (the old pump erased
                // it, resurrecting stopped downloads).
                val pending = control[next.id]
                if (pending == Control.PAUSE ||
                    pending == Control.CANCEL ||
                    pending == Control.DELETE
                ) {
                    continue
                }
                // Round 110: retry backoff still running.
                if (next.nextRetryAtMs >
                    System.currentTimeMillis()
                ) {
                    continue
                }
                if (!DownloadGate.mayStart(
                        wifiOnly = DownloadSettings.wifiOnly.value,
                        onWifiOrEthernet = wifi,
                        hasNetwork = network,
                        waitingForNetwork = next.waitingForNetwork,
                        autoResume = DownloadSettings.autoResume.value,
                        wifiGateOverride = next.wifiGateOverride
                    )
                ) {
                    continue
                }
                // Only REQUEUE/WAIT can be pending here (stops
                // were skipped above); starting the job consumes
                // them.
                control.remove(next.id)
                if (next.waitingForNetwork || next.nextRetryAtMs != 0L) {
                    updateRecord(next.id, commit = true) {
                        it.copy(
                            waitingForNetwork = false,
                            nextRetryAtMs = 0L
                        )
                    }
                }
                jobs[next.id] = scope.launch { runDownload(next.id) }
            }
        }
        // Round 110: arm the backoff timer for anything still
        // waiting out its retry delay.
        scheduleRetryPump()
    }

    /**
     * Round 103: clear the fallback progress set (posted
     * when the foreground-service start was refused) once
     * nothing is running or runnable, so it cannot go stale
     * in the shade. Round 106: the whole per-download set
     * goes, not one post; paused/finished alerts are
     * separate ids and survive. A live foreground service
     * owns and removes its primary via stopSelf, and its
     * stop paths cancel the children.
     */
    private fun clearProgressNotificationIfIdle() {
        if (hasActiveWork()) return
        val ctx = appContext
        if (ctx != null && hasWaitingWork()) {
            // Round 110: only waiting downloads remain. Their
            // posts stay (directly posted, no service) with
            // Resume/Cancel, instead of vanishing with the
            // service — before, a Wi-Fi-gated or backoff
            // download had no shade presence at all and
            // could only be started from inside the app.
            progressFallbackActive = true
            DownloadNotifications.postProgressFallback(
                ctx, recordsSnapshot()
            )
            return
        }
        progressFallbackActive = false
        lastFallbackKey = null
        trailingFallbackJob?.cancel()
        trailingFallbackJob = null
        appContext?.let { DownloadNotifications.cancelProgress(it) }
    }

    /**
     * Round 106: hand the progress set to the directly
     * posted fallback — foreground-service start refused,
     * startForeground refused inside the service, or the
     * service destroyed while work continues (background /
     * Recents / timeout paths). The fallback posts exactly
     * the service's set (same per-download ids, contents
     * and actions), keeps it live from [updateRecord], and
     * [clearProgressNotificationIfIdle] removes it when the
     * work lands. Safe to call when already active: it
     * simply re-posts the current set at once.
     */
    internal fun activateProgressFallback() {
        val ctx = appContext ?: return
        progressFallbackActive = true
        trailingFallbackJob?.cancel()
        trailingFallbackJob = null
        lastFallbackPostAtMs = System.currentTimeMillis()
        lastFallbackKey = downloadNotificationRefreshKey(
            recordsSnapshot(),
            DownloadNotifications.transitionalSnapshot()
        )
        DownloadNotifications.postProgressFallback(
            ctx, recordsSnapshot()
        )
    }

    /**
     * Round 106: push the progress set to the shade NOW —
     * a pause/cancel/resume tap, a delete, a landing —
     * instead of waiting for the next record emission or
     * progress tick (a running job's pause produces no
     * emission until it lands, which is exactly when the
     * transitional state must already be visible). The
     * direct post updates the service's posts in place
     * under the same ids when the service is running, and
     * is the fallback post when it is not; with
     * [activateFallbackIfNoService] and no owner at all,
     * the fallback takes ownership so the set cannot
     * freeze ownerless. Resume passes false: its service
     * start is already in flight and will own the set.
     */
    private fun pushProgressNotificationsNow(
        activateFallbackIfNoService: Boolean
    ) {
        val ctx = appContext ?: return
        if (!progressFallbackActive && !downloadServiceRunning &&
            activateFallbackIfNoService && hasActiveWork()
        ) {
            activateProgressFallback()
            return
        }
        if (progressFallbackActive) {
            trailingFallbackJob?.cancel()
            trailingFallbackJob = null
            lastFallbackPostAtMs = System.currentTimeMillis()
            lastFallbackKey = downloadNotificationRefreshKey(
                recordsSnapshot(),
                DownloadNotifications.transitionalSnapshot()
            )
        }
        // Round 107: when the service is foreground it owns
        // the primary post — sync children directly, but
        // never direct-notify/cancel over the foreground id;
        // re-raise the service so it re-asserts the primary
        // (transitional state included) itself, at once.
        val serviceOwnsPrimary = downloadServiceRunning &&
            !progressFallbackActive &&
            DownloadNotifications
                .foregroundPrimaryNotificationId() != null
        DownloadNotifications.postProgressFallback(
            ctx, recordsSnapshot(),
            serviceOwnsPrimary = serviceOwnsPrimary
        )
        if (serviceOwnsPrimary && hasActiveWork()) {
            ensureDownloadServiceRunning(force = true)
        }
    }

    /**
     * Round 107: a notification button whose action no
     * longer applies (record deleted, already resumed /
     * cancelled / finished by another path). Re-sync the
     * shade to reality: clear a standing alert that no
     * longer matches the record, and push the progress set
     * so no dead-looking button is left behind.
     */
    internal fun refreshNotificationStateAfterStaleAction(
        context: Context,
        id: String
    ) {
        ensureLoaded(context)
        val ctx = appContext ?: return
        val record = record(id)
        if (record == null ||
            (record.status != DownloadStatus.PAUSED &&
                record.status != DownloadStatus.FAILED)
        ) {
            DownloadNotifications.cancelRecordAlert(ctx, id)
        }
        DownloadNotifications.cancelProgressFor(ctx, id)
        pushProgressNotificationsNow(
            activateFallbackIfNoService = false
        )
        clearProgressNotificationIfIdle()
    }

    /**
     * Round 105: keep the directly-posted fallback progress
     * notification live on EVERY record change, not only on
     * writeBody ticks of one download. Before, a status
     * change / next download taking over / a pause of the
     * shown download while another ran left the fallback
     * frozen on the old title/percent until (unless) the
     * next write tick happened to pass the throttle. Same
     * throttle contract as the service path: key changes
     * post at once, progress churn at most every 500ms.
     * Called after [updateRecord]'s lock is released.
     *
     * Round 106: the key covers every active record and
     * transitional state, the post syncs the whole
     * per-download set, and a throttled tick schedules a
     * trailing post (like the service) so the last tick
     * before a stall is never lost.
     */
    private fun maybePostFallbackProgress() {
        if (!progressFallbackActive) return
        val ctx = appContext ?: return
        // Round 107: the fallback is a bridge, not a home —
        // periodically retry raising the foreground service
        // (throttled inside) so background survival is
        // regained when the refusal reason passes (app
        // foregrounded, task teardown settled). Success
        // hands the shade back via
        // onDownloadServiceForegroundAsserted; the post
        // below still runs this tick either way.
        if (!downloadServiceRunning) {
            ensureDownloadServiceRunning(force = false)
        }
        val records = recordsSnapshot()
        if (records.none { it.isActive }) return
        val key = downloadNotificationRefreshKey(
            records, DownloadNotifications.transitionalSnapshot()
        )
        val now = System.currentTimeMillis()
        if (!shouldRefreshDownloadNotification(
                lastFallbackPostAtMs, now, lastFallbackKey, key
            )
        ) {
            if (trailingFallbackJob?.isActive != true) {
                val waitMs = (lastFallbackPostAtMs +
                    DOWNLOAD_NOTIFICATION_MIN_INTERVAL_MS - now)
                    .coerceAtLeast(1L)
                trailingFallbackJob = scope.launch {
                    delay(waitMs)
                    if (progressFallbackActive &&
                        recordsSnapshot().any { it.isActive }
                    ) {
                        lastFallbackPostAtMs =
                            System.currentTimeMillis()
                        lastFallbackKey =
                            downloadNotificationRefreshKey(
                                recordsSnapshot(),
                                DownloadNotifications
                                    .transitionalSnapshot()
                            )
                        DownloadNotifications.postProgressFallback(
                            ctx, recordsSnapshot()
                        )
                    }
                }
            }
            return
        }
        trailingFallbackJob?.cancel()
        trailingFallbackJob = null
        lastFallbackPostAtMs = now
        lastFallbackKey = key
        DownloadNotifications.postProgressFallback(ctx, records)
    }

    /** FGS timeout / service teardown: park everything resumably. */
    internal fun pauseAllActive() {
        _records.value.filter { it.isActive }.forEach { pause(it.id) }
    }

    private fun requeue(id: String): Boolean {
        // Round 110: the caller (resume/retry) has already set
        // the control atomically — REQUEUE while the previous
        // job is still landing, cleared otherwise. Clearing it
        // here would lose that and let the landing job overwrite
        // this QUEUED with PAUSED/CANCELLED.
        // Round 106: resuming state from the tap. Marked
        // before the QUEUED update so every sync from here
        // on — including one queued behind the concurrent
        // limit, which previously had no notification at
        // all — shows this download as queued with
        // Pause/Cancel until it starts downloading.
        DownloadNotifications.markTransitional(
            id, DownloadTransitionalState.RESUMING
        )
        // Round 104: a resumed/retried download's standing
        // paused/failed shade alert is stale the moment it
        // re-queues, wherever the resume came from.
        appContext?.let { DownloadNotifications.cancelRecordAlert(it, id) }
        // Round 110: the Wi-Fi override is only armed when the
        // gate would actually hold this download (Wi-Fi-only on
        // and currently off Wi-Fi). Before, every resume armed
        // it — including one tapped on Wi-Fi — so leaving Wi-Fi
        // later kept the download running on mobile data with no
        // indication. When armed, the UI labels the download as
        // using mobile data (wifiOverrideActive), and the
        // override is spent when this run ends (pause/cancel/
        // complete/failure/network-loss requeue), so an
        // automatic restart never inherits it silently.
        val ctx = appContext
        val gatedOffWifi = ctx != null &&
            DownloadSettings.wifiOnly.value && !onWifiOrEthernet(ctx)
        updateRecord(id, commit = true) {
            it.copy(
                status = DownloadStatus.QUEUED, errorMessage = null,
                speedBytesPerSec = 0L, etaSeconds = -1L,
                waitingForNetwork = false,
                // Round 101: resume/retry is an explicit user order
                // to start THIS download now; it bypasses the
                // Wi-Fi-only gate so resume is never a dead tap
                // (the gate still governs fresh enqueues).
                wifiGateOverride = gatedOffWifi,
                // Round 110: a manual order gets a fresh bounded
                // auto-retry budget and no backoff wait.
                retryAttempts = 0,
                nextRetryAtMs = 0L
            )
        }
        startWorkAndService()
        // Immediate shade state, whichever owner (service
        // start in flight / running service / fallback)
        // ends up keeping the set live.
        pushProgressNotificationsNow(
            activateFallbackIfNoService = false
        )
        return true
    }

    /**
     * Start queued work NOW in-process, then raise the foreground
     * service so Android keeps the process alive in the
     * background. Round 101: the old order (service first, pump
     * only from its onStartCommand, park as PAUSED when the FGS
     * start was refused) made enqueue/resume look dead — PAUSED
     * at 0%, resume re-parking instantly. The jobs live in this
     * manager's scope, so they run regardless; a refused FGS
     * start only loses background survival, and process death
     * re-queues from the persisted records/partials. Gated queue
     * (Wi-Fi-only / waiting for network) starts nothing and
     * raises no service; the network callback retries later.
     */
    private fun startWorkAndService() {
        val ctx = appContext ?: return
        pump()
        val anyRunnable = jobs.isNotEmpty() || _records.value.any {
            it.status == DownloadStatus.DOWNLOADING ||
                (it.status == DownloadStatus.QUEUED && mayStartNow(ctx, it))
        }
        if (!anyRunnable) {
            // Round 110: gated/backoff work raises no
            // service, but its waiting notification (with
            // Resume) still posts.
            clearProgressNotificationIfIdle()
            return
        }
        raiseDownloadService(ctx)
    }

    /**
     * Round 107: raise (or re-assert) the foreground
     * service for currently active work. Called after the
     * engine has already been pumped in-process, from the
     * notification-action receiver after it acts, from the
     * service's own destroy/task-removed paths, and
     * periodically while the fallback owns the shade.
     * [force] (user action: tap/enqueue/resume) always
     * attempts at once; unforced attempts are throttled so
     * a refused service cannot loop. A refused start never
     * parks or stops the work — the fallback notification
     * set (identical buttons, round 107 receiver) owns the
     * shade until a later raise succeeds. No active work:
     * nothing to raise; a paused download's alert stands
     * on its own. True when the start was accepted (the
     * service may still refuse foreground itself, which
     * hands back to the fallback).
     */
    internal fun ensureDownloadServiceRunning(
        force: Boolean
    ): Boolean {
        // Round 113: re-raising after panic/task removal is
        // the point — downloads continue behind the removed
        // task with their notification asserted.
        val ctx = appContext ?: return false
        if (!hasActiveWork()) return false
        val now = System.currentTimeMillis()
        if (!force &&
            now - lastServiceRaiseAtMs <
            SERVICE_RAISE_MIN_INTERVAL_MS
        ) {
            return downloadServiceRunning
        }
        return raiseDownloadService(ctx)
    }

    private fun raiseDownloadService(ctx: Context): Boolean {
        lastServiceRaiseAtMs = System.currentTimeMillis()
        return try {
            ContextCompat.startForegroundService(
                ctx,
                Intent(ctx, DownloadService::class.java)
                    .setAction(DownloadService.ACTION_START)
            )
            progressFallbackActive = false
            true
        } catch (e: Exception) {
            // ForegroundServiceStartNotAllowedException (API 31+)
            // from the background etc. Work already pumped
            // keeps running in-process; never park it as PAUSED.
            Log.w(TAG, "Download service start refused; running in-process", e)
            // Round 103: no service means no foreground
            // notification either, so this path downloaded with
            // nothing in the shade at all. Post the progress
            // set directly (toggle + grant permitting); it is
            // cancelled when no work remains. Round 106: the
            // fallback set is the service's set verbatim —
            // per-download ids, contents and actions (round
            // 107: buttons broadcast to the receiver, so they
            // work with no service running at all).
            activateProgressFallback()
            false
        }
    }

    // ---- Engine ----

    private suspend fun runDownload(id: String) {
        val ctx = appContext ?: return
        val myJob = kotlinx.coroutines.currentCoroutineContext()[
            kotlinx.coroutines.Job
        ]
        // Round 110: bytes held when this attempt started, so a
        // failure after real progress resets the retry budget
        // instead of counting a progressing download as looping.
        var attemptStartBytes = record(id)?.downloadedBytes ?: 0L
        try {
            val start = record(id) ?: return
            attemptStartBytes = start.downloadedBytes
            if (control[id] != null) {
                handleControl(id)
                return
            }
            if (start.status != DownloadStatus.QUEUED &&
                start.status != DownloadStatus.DOWNLOADING
            ) {
                return
            }
            updateRecord(id, commit = true) {
                it.copy(
                    status = DownloadStatus.DOWNLOADING, errorMessage = null,
                    speedBytesPerSec = 0L, etaSeconds = -1L
                )
            }
            downloadLoop(ctx, id)
        } catch (e: DownloadLogic.DownloadInterrupted) {
            handleControlOrPause(id)
        } catch (e: CancellationException) {
            handleControlOrPause(id)
        } catch (e: Exception) {
            if (control[id] != null) {
                handleControl(id)
            } else {
                // Round 110: classify before deciding. Storage
                // failures (full disk, unwritable publish target)
                // fail fast — the old code treated every
                // IOException as a network loss, re-queued it,
                // and the finally pump relaunched it immediately
                // and forever while the network was up. Network
                // failures retry a bounded number of times with
                // exponential backoff; the partial is kept and
                // Range resume continues it.
                val kind = DownloadLogic.classifyFailure(e)
                val current = record(id)
                val attempts = DownloadLogic.DownloadRetryPolicy
                    .attemptsAfterFailure(
                        attemptsSoFar = current?.retryAttempts ?: 0,
                        bytesAtAttemptStart = attemptStartBytes,
                        bytesNow = current?.downloadedBytes ?: 0L
                    )
                if (DownloadLogic.DownloadRetryPolicy.shouldAutoRetry(
                        kind = kind,
                        attemptsSoFar = attempts - 1,
                        autoResume = DownloadSettings.autoResume.value
                    )
                ) {
                    val backoff = DownloadLogic.DownloadRetryPolicy
                        .backoffMs(attempts)
                    Log.w(
                        TAG,
                        "Download $id network failure, retry " +
                            "$attempts/" +
                            DownloadLogic.DownloadRetryPolicy
                                .MAX_AUTO_RETRIES +
                            " in ${backoff}ms",
                        e
                    )
                    // Round 106: no transitional overlay may
                    // mislabel the waiting landing.
                    DownloadNotifications.clearTransitional(id)
                    updateRecord(id, commit = true) {
                        it.copy(
                            status = DownloadStatus.QUEUED,
                            errorMessage = null,
                            speedBytesPerSec = 0L, etaSeconds = -1L,
                            waitingForNetwork = true,
                            retryAttempts = attempts,
                            nextRetryAtMs =
                                System.currentTimeMillis() + backoff,
                            // Round 110: an automatic restart must
                            // respect the Wi-Fi gate again — the
                            // manual override was for the run the
                            // user ordered, not for silent retries
                            // on mobile data later.
                            wifiGateOverride = false
                        )
                    }
                    scheduleRetryPump()
                } else {
                    Log.w(TAG, "Download $id failed ($kind)", e)
                    val message = when {
                        kind == DownloadLogic.FailureKind.STORAGE &&
                            DownloadLogic.isStorageFull(e) ->
                            "Not enough storage space on the device"
                        kind == DownloadLogic.FailureKind.STORAGE ->
                            "Storage error — could not save the file" +
                                ((e as? DownloadFailed)?.message
                                    ?.let { " ($it)" } ?: "")
                        else -> (e as? DownloadFailed)?.message
                            ?: e.message?.takeIf { it.isNotBlank() }
                            ?: e.javaClass.simpleName
                    }
                    updateRecord(id, commit = true) {
                        it.copy(
                            status = DownloadStatus.FAILED,
                            errorMessage = message,
                            speedBytesPerSec = 0L, etaSeconds = -1L,
                            waitingForNetwork = false,
                            retryAttempts = attempts,
                            nextRetryAtMs = 0L,
                            wifiGateOverride = false
                        )
                    }
                    record(id)?.let {
                        DownloadNotifications.postFinished(ctx, it)
                    }
                }
            }
        } finally {
            calls.remove(id)
            // Round 110: only remove OUR job entry, then settle
            // any control that arrived after handleControl ran
            // (e.g. pause tapped on the QUEUED record a resume
            // had just produced, while this job was landing).
            // The old finally blanket-cleared the control and
            // pumped, resurrecting exactly that pause/cancel.
            synchronized(lock) {
                if (jobs[id] == myJob) jobs.remove(id)
            }
            settlePendingControl(id)
            pump()
            clearProgressNotificationIfIdle()
        }
    }

    /**
     * Round 110: apply a control that arrived too late for
     * [handleControl] (the job was already landing). REQUEUE
     * leaves the record QUEUED for the finally pump; PAUSE /
     * CANCEL land their states now; WAIT is spent (the gate in
     * pump still applies); DELETE stays for the delete
     * coroutine that owns the cleanup.
     */
    private fun settlePendingControl(id: String) {
        when (control[id]) {
            Control.PAUSE -> {
                control.remove(id)
                val current = record(id) ?: return
                if (current.status == DownloadStatus.QUEUED ||
                    current.status == DownloadStatus.DOWNLOADING
                ) {
                    updateRecord(id, commit = true) {
                        it.copy(
                            status = DownloadStatus.PAUSED,
                            speedBytesPerSec = 0L, etaSeconds = -1L,
                            waitingForNetwork = false,
                            wifiGateOverride = false,
                            nextRetryAtMs = 0L
                        )
                    }
                    postPausedNotification(id)
                }
            }
            Control.CANCEL -> {
                control.remove(id)
                val current = record(id) ?: return
                if (current.status != DownloadStatus.COMPLETED) {
                    finalizeCancel(id)
                }
            }
            Control.REQUEUE -> {
                control.remove(id)
                val current = record(id) ?: return
                if (current.status != DownloadStatus.COMPLETED &&
                    current.status != DownloadStatus.QUEUED
                ) {
                    updateRecord(id, commit = true) {
                        it.copy(
                            status = DownloadStatus.QUEUED,
                            speedBytesPerSec = 0L, etaSeconds = -1L,
                            waitingForNetwork = false
                        )
                    }
                }
            }
            Control.WAIT -> control.remove(id)
            Control.DELETE, null -> Unit
        }
    }

    private fun handleControlOrPause(id: String) {
        if (control[id] != null) {
            handleControl(id)
        } else if (record(id) != null) {
            updateRecord(id, commit = true) {
                it.copy(
                    status = DownloadStatus.PAUSED, speedBytesPerSec = 0L,
                    etaSeconds = -1L
                )
            }
            // Round 106: an uncommanded stop lands as PAUSED;
            // leave the same Resume alert (and progress-post
            // cleanup) as a commanded pause instead of the
            // notification simply vanishing.
            postPausedNotification(id)
        }
    }

    private fun handleControl(id: String) {
        // Round 110: consume the control atomically (DELETE
        // stays for the delete coroutine). A control set after
        // this point is a NEW user order and is settled by
        // settlePendingControl in the finally block — it must
        // not be mistaken for the one handled here.
        val pending = synchronized(lock) {
            val current = control[id]
            if (current != null && current != Control.DELETE) {
                control.remove(id)
            }
            current
        }
        when (pending) {
            Control.PAUSE -> {
                updateRecord(id, commit = true) {
                    it.copy(
                        status = DownloadStatus.PAUSED,
                        speedBytesPerSec = 0L,
                        etaSeconds = -1L, waitingForNetwork = false,
                        wifiGateOverride = false, nextRetryAtMs = 0L
                    )
                }
                // Round 105: a running job's pause lands here —
                // leave the Resume notification behind now,
                // before the finally-block pumps / the service
                // stops and takes the progress one away.
                postPausedNotification(id)
            }
            // Wi-Fi gate: back to QUEUED, partial kept; the
            // network callback restarts it when Wi-Fi returns.
            Control.WAIT -> updateRecord(id, commit = true) {
                it.copy(
                    status = DownloadStatus.QUEUED, speedBytesPerSec = 0L,
                    etaSeconds = -1L
                )
            }
            Control.CANCEL -> finalizeCancel(id)
            // Round 110: resume/retry won over the landing
            // pause/cancel/failure — stay QUEUED; the finally
            // pump starts exactly one fresh job.
            Control.REQUEUE -> updateRecord(id, commit = true) {
                if (it.status == DownloadStatus.COMPLETED) {
                    it
                } else {
                    it.copy(
                        status = DownloadStatus.QUEUED,
                        speedBytesPerSec = 0L, etaSeconds = -1L,
                        waitingForNetwork = false
                    )
                }
            }
            Control.DELETE, null -> Unit // record already gone / no-op
        }
    }

    private fun finalizeCancel(id: String) {
        val ctx = appContext ?: return
        // Round 111: cancel discards segment parts too — a later
        // retry starts from zero, exactly like single-stream.
        SegmentedDownload.deleteSegmentFiles(partialFile(ctx, id))
        partialFile(ctx, id).delete()
        updateRecord(id, commit = true) {
            it.copy(
                status = DownloadStatus.CANCELLED, downloadedBytes = 0L,
                speedBytesPerSec = 0L, etaSeconds = -1L, errorMessage = null,
                waitingForNetwork = false, wifiGateOverride = false,
                retryAttempts = 0, nextRetryAtMs = 0L
            )
        }
        // Round 106: cancel landed — transitional post and
        // any standing alert come down outright; other
        // concurrent downloads keep their own posts (the
        // set re-syncs on this record change / finally).
        DownloadNotifications.cancelProgressFor(ctx, id)
        DownloadNotifications.cancelRecordAlert(ctx, id)
    }

    /**
     * Round 111 — the transfer loop. Single-stream exactly as
     * before when connections = 1, the file is small, or the
     * server does not honour Range; segmented (several Range
     * connections, [SegmentedDownload]) for large files on
     * Range-capable servers. Every segmented exit that is not
     * completion or a user control either falls back to
     * single-stream with the contiguous prefix kept, or restarts
     * cleanly when the file changed under the parts — never a
     * silently corrupt file, never a dead download.
     */
    private fun downloadLoop(ctx: Context, id: String) {
        val partial = partialFile(ctx, id)
        var restarts = 0
        // Set when this run learned the server will not segment
        // (200 to a Range request / not enough free space for
        // assembly): the rest of the run stays single-stream
        // instead of probing again in a loop.
        var segmentedRefused = false
        while (true) {
            val current = record(id)
                ?: throw DownloadLogic.DownloadInterrupted()
            val connections =
                DownloadSettings.connectionsPerDownload.value

            // A segmented download from an earlier run (pause /
            // process death / bounded retry): resume its parts.
            val existingPlan = SegmentedDownload.readPlan(partial)
            if (existingPlan != null) {
                if (connections <= 1 || segmentedRefused ||
                    !hasAssemblySpace(partial, existingPlan)
                ) {
                    // Connections turned down to 1 (or assembly
                    // space ran out): keep the contiguous prefix
                    // and continue single-stream from it.
                    consolidateSegmentedPrefix(id, partial, existingPlan)
                    segmentedRefused = true
                    // Re-read the record: consolidation updated
                    // downloaded/total, and a fully-held prefix
                    // must publish, not resume past the end.
                    continue
                } else {
                    when (runSegmented(
                        ctx, id, partial, existingPlan, connections
                    )) {
                        SegmentedOutcome.DONE -> return
                        SegmentedOutcome.FALLBACK_SINGLE -> {
                            consolidateSegmentedPrefix(
                                id, partial, existingPlan
                            )
                            segmentedRefused = true
                            continue
                        }
                        SegmentedOutcome.RESTART_CLEAN -> {
                            if (++restarts > 2) {
                                throw DownloadFailed(
                                    "Server file changed repeatedly " +
                                        "during download"
                                )
                            }
                            restartClean(id, partial)
                            continue
                        }
                    }
                }
            }

            var offset = if (partial.exists()) partial.length() else 0L
            if (current.totalBytes > 0 && offset == current.totalBytes) {
                publishAndComplete(ctx, current, partial)
                return
            }
            if (current.totalBytes > 0 && offset > current.totalBytes) {
                // Stale partial from a different (larger) response.
                partial.delete()
                offset = 0L
                updateRecord(id, commit = true) {
                    it.copy(
                        downloadedBytes = 0L, totalBytes = -1L,
                        etag = null, lastModified = null
                    )
                }
            }

            // Known total + a held prefix + room to segment: go
            // straight to segmented; the segment requests
            // themselves prove Range support (a 200 falls back).
            if (!segmentedRefused && offset > 0L &&
                current.totalBytes > 0L
            ) {
                val plan = segmentPlanIfWorthIt(
                    partial, offset, current.totalBytes, connections
                )
                if (plan != null) {
                    SegmentedDownload.writePlan(partial, plan)
                    continue
                }
            }

            // Fresh download with connections > 1: probe with a
            // bounded Range request. 206 + large total segments
            // (probe bytes become segment 0's head); 206 + small
            // total writes the probe to the partial and continues
            // single-stream; 200 is the whole body, written
            // single-stream — no bytes wasted either way.
            val probing = !segmentedRefused && connections > 1 &&
                offset == 0L &&
                (current.totalBytes <= 0L ||
                    current.totalBytes >=
                    SegmentedDownload.MIN_SEGMENTED_BYTES)
            val request = Request.Builder()
                .url(current.url)
                .header("User-Agent", USER_AGENT)
                // Range offsets are only meaningful on the identity
                // encoding; a gzip body would corrupt resume math.
                .header("Accept-Encoding", "identity")
                .apply {
                    when {
                        probing -> header(
                            "Range",
                            "bytes=0-" +
                                (SegmentedDownload.PROBE_BYTES - 1)
                        )
                        offset > 0 -> {
                            header("Range", "bytes=$offset-")
                            (current.etag ?: current.lastModified)
                                ?.let { header("If-Range", it) }
                        }
                    }
                }
                .build()
            val call = client.newCall(request)
            registerCall(id, call)
            var restartRequest = false
            try {
                call.execute().use { response ->
                    val body = response.body
                        ?: throw DownloadFailed(
                            "Empty response (HTTP ${response.code})",
                            // Round 110: 429/5xx are transient.
                            if (response.code == 429 ||
                                response.code >= 500
                            ) {
                                DownloadLogic.FailureKind.NETWORK
                            } else {
                                DownloadLogic.FailureKind.FATAL
                            }
                        )
                    val plan = DownloadLogic.decideRange(
                        httpCode = response.code,
                        requestedOffset = offset,
                        contentRangeHeader =
                            response.header("Content-Range"),
                        contentLength = body.contentLength(),
                        knownTotal = current.totalBytes
                    )
                    // Refresh validators/total from whatever the
                    // server actually said, even on a restart.
                    updateRecord(id, commit = false) {
                        it.copy(
                            totalBytes = plan.totalBytes,
                            etag = response.header("ETag") ?: it.etag,
                            lastModified =
                                response.header("Last-Modified")
                                    ?: it.lastModified
                        )
                    }
                    when (plan.decision) {
                        DownloadLogic.RangeDecision.FAIL -> {
                            if (probing && response.code == 416) {
                                segmentedRefused = true
                                restartRequest = true
                            } else throw DownloadFailed(
                                plan.error ?: "HTTP ${response.code}",
                                // Round 110: rate-limit / server
                                // errors retry (bounded); 4xx and
                                // protocol violations do not.
                                if (response.code == 429 ||
                                    response.code >= 500
                                ) {
                                    DownloadLogic.FailureKind.NETWORK
                                } else {
                                    DownloadLogic.FailureKind.FATAL
                                }
                            )
                        }
                        DownloadLogic.RangeDecision.ALREADY_COMPLETE -> {
                            val latest = record(id) ?: current
                            publishAndComplete(ctx, latest, partial)
                        }
                        DownloadLogic.RangeDecision.RESTART_REQUEST -> {
                            if (++restarts > 2) {
                                throw DownloadFailed(
                                    "Server refused the resume " +
                                        "offset repeatedly"
                                )
                            }
                            partial.delete()
                            updateRecord(id, commit = true) {
                                it.copy(
                                    downloadedBytes = 0L,
                                    totalBytes = -1L,
                                    etag = null, lastModified = null
                                )
                            }
                            restartRequest = true
                        }
                        DownloadLogic.RangeDecision.APPEND_BODY,
                        DownloadLogic.RangeDecision
                            .WRITE_BODY_FROM_START -> {
                            val startOffset =
                                if (plan.decision ==
                                    DownloadLogic.RangeDecision
                                        .APPEND_BODY
                                ) {
                                    offset
                                } else {
                                    0L
                                }
                            // Round 111: a 206 proving Range on a
                            // large file starts segmentation. On
                            // a fresh probe the probed bytes are
                            // written into segment 0 first; on a
                            // resume the body is left unread and
                            // the segment workers fetch the rest.
                            val segmentPlan =
                                if (plan.decision ==
                                    DownloadLogic.RangeDecision
                                        .APPEND_BODY &&
                                    !segmentedRefused
                                ) {
                                    segmentPlanIfWorthIt(
                                        partial, startOffset,
                                        plan.totalBytes, connections
                                    )
                                } else {
                                    null
                                }
                            if (segmentPlan != null) {
                                SegmentedDownload.writePlan(
                                    partial, segmentPlan
                                )
                                if (probing) {
                                    val part0 = SegmentedDownload
                                        .partFile(partial, 0)
                                    DownloadLogic.writeStream(
                                        input = body.byteStream(),
                                        file = part0,
                                        startOffset = 0L,
                                        totalBytes = segmentPlan
                                            .segmentLength(0),
                                        isInterrupted = {
                                            control[id] != null
                                        }
                                    ) { position ->
                                        updateRecord(
                                            id, commit = null
                                        ) {
                                            it.copy(
                                                downloadedBytes =
                                                    position,
                                                totalBytes =
                                                    segmentPlan
                                                        .totalBytes
                                            )
                                        }
                                    }
                                }
                                // Next loop iteration runs the
                                // segmented engine off the plan.
                                restartRequest = true
                            } else {
                                if (probing && plan.decision ==
                                    DownloadLogic.RangeDecision
                                        .WRITE_BODY_FROM_START
                                ) {
                                    // 200 to the probe: this
                                    // server ignores Range.
                                    segmentedRefused = true
                                }
                                val probeContentLength =
                                    body.contentLength()
                                val finalLength = try {
                                    writeBody(
                                        id, body.byteStream(), partial,
                                        startOffset, plan.totalBytes
                                    )
                                } catch (
                                    e: DownloadLogic.SizeMismatch
                                ) {
                                    // More bytes than announced:
                                    // the partial can never be
                                    // trusted, start clean.
                                    partial.delete()
                                    updateRecord(id, commit = true) {
                                        it.copy(
                                            downloadedBytes = 0L,
                                            totalBytes = -1L
                                        )
                                    }
                                    throw DownloadFailed(
                                        e.message ?: "Size mismatch"
                                    )
                                }
                                when {
                                    finalLength == 0L ->
                                        throw DownloadFailed(
                                            "Server sent an empty file"
                                        )
                                    probing && plan.decision ==
                                        DownloadLogic.RangeDecision
                                            .APPEND_BODY &&
                                        plan.totalBytes <= 0L &&
                                        probeContentLength in
                                        1 until
                                        SegmentedDownload
                                            .PROBE_BYTES &&
                                        finalLength ==
                                        probeContentLength ->
                                        // Server gave less than
                                        // the probe asked for and
                                        // states no total: that
                                        // was the whole file.
                                        publishAndComplete(
                                            ctx,
                                            (record(id) ?: current)
                                                .copy(
                                                    totalBytes =
                                                        finalLength
                                                ),
                                            partial
                                        )
                                    probing && plan.decision ==
                                        DownloadLogic.RangeDecision
                                            .APPEND_BODY &&
                                        (plan.totalBytes <= 0L ||
                                            finalLength <
                                            plan.totalBytes) ->
                                        // Probe of a small /
                                        // unknown-size file: the
                                        // head is in the partial,
                                        // continue single-stream
                                        // from it next iteration.
                                        restartRequest = true
                                    plan.totalBytes > 0 &&
                                        finalLength < plan.totalBytes ->
                                        // Round 110: a dropped body
                                        // is a network failure —
                                        // bounded retry resumes
                                        // from the partial.
                                        throw DownloadFailed(
                                            "Connection ended early " +
                                                "($finalLength of " +
                                                "${plan.totalBytes} " +
                                                "bytes)",
                                            DownloadLogic.FailureKind
                                                .NETWORK
                                        )
                                    else -> {
                                        val latest =
                                            record(id) ?: current
                                        publishAndComplete(
                                            ctx,
                                            latest.copy(
                                                totalBytes = finalLength
                                            ),
                                            partial
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } finally {
                unregisterCall(id, call)
            }
            if (!restartRequest) return
        }
    }

    /** Plan when segmentation is worthwhile AND assembly space
     *  exists; null keeps the download single-stream. */
    private fun segmentPlanIfWorthIt(
        partial: File,
        baseOffset: Long,
        totalBytes: Long,
        connections: Int
    ): SegmentedDownload.SegmentPlan? {
        val plan = SegmentedDownload.planFor(
            baseOffset, totalBytes, connections
        ) ?: return null
        return if (hasAssemblySpace(partial, plan)) plan else null
    }

    /**
     * Assembly appends the parts onto the prefix before publish,
     * so the volume needs the remaining bytes free once more.
     * Without it the download stays single-stream (which needs no
     * such headroom) instead of failing at the very end.
     */
    private fun hasAssemblySpace(
        partial: File,
        plan: SegmentedDownload.SegmentPlan
    ): Boolean = try {
        val dir = partial.parentFile
        dir == null ||
            dir.usableSpace >= plan.totalBytes - plan.baseOffset
    } catch (e: Exception) {
        true
    }

    /** Discard partial + parts and reset the record to a clean
     *  slate (the file changed under us). */
    private fun restartClean(id: String, partial: File) {
        SegmentedDownload.deleteSegmentFiles(partial)
        partial.delete()
        updateRecord(id, commit = true) {
            it.copy(
                downloadedBytes = 0L, totalBytes = -1L,
                etag = null, lastModified = null
            )
        }
    }

    /**
     * Fold a segmented download back into the single-stream
     * partial: truncate the prefix file to the plan's base (an
     * interrupted assembly may have appended beyond it — those
     * bytes are still in the parts), append the leading parts up
     * to the contiguous prefix, then drop the plan and parts.
     * Interrupted mid-fold, everything needed to redo it is still
     * on disk (plan + parts untouched until the end).
     */
    private fun consolidateSegmentedPrefix(
        id: String,
        partial: File,
        plan: SegmentedDownload.SegmentPlan
    ) {
        val prefixLength = if (partial.exists()) partial.length() else 0L
        if (prefixLength < plan.baseOffset) {
            // The held prefix itself is gone; nothing the parts
            // contain can be trusted to line up. Start clean.
            restartClean(id, partial)
            return
        }
        val lengths = SegmentedDownload.partLengths(partial, plan)
        val prefix = SegmentedDownload.contiguousPrefixBytes(
            plan, lengths
        )
        try {
            java.io.RandomAccessFile(partial, "rw").use {
                it.setLength(plan.baseOffset)
            }
            var held = plan.baseOffset
            var index = 0
            while (held < prefix && index < plan.segmentCount) {
                val take = minOf(
                    lengths[index].coerceIn(
                        0L, plan.segmentLength(index)
                    ),
                    prefix - held
                )
                if (take > 0L) {
                    appendFileBytes(
                        id,
                        SegmentedDownload.partFile(partial, index),
                        partial, take
                    )
                    held += take
                }
                index++
            }
        } catch (e: DownloadLogic.DownloadInterrupted) {
            throw e
        } catch (e: java.io.IOException) {
            throw DownloadLogic.StorageWriteException(e)
        }
        SegmentedDownload.deleteSegmentFiles(partial)
        updateRecord(id, commit = true) {
            it.copy(
                downloadedBytes = prefix,
                totalBytes = plan.totalBytes
            )
        }
    }

    /** Append the first [bytes] of [source] onto [target],
     *  aborting between chunks on a user control. */
    private fun appendFileBytes(
        id: String,
        source: File,
        target: File,
        bytes: Long
    ) {
        var remaining = bytes
        source.inputStream().use { input ->
            java.io.FileOutputStream(target, true).use { out ->
                val buffer = ByteArray(256 * 1024)
                while (remaining > 0L) {
                    if (control[id] != null) {
                        throw DownloadLogic.DownloadInterrupted()
                    }
                    val read = input.read(
                        buffer, 0,
                        minOf(buffer.size.toLong(), remaining).toInt()
                    )
                    if (read < 0) break
                    out.write(buffer, 0, read)
                    remaining -= read
                }
                out.flush()
            }
        }
    }

    private enum class SegmentedOutcome {
        DONE, FALLBACK_SINGLE, RESTART_CLEAN
    }

    /**
     * Run the segment workers for [plan] to completion, then
     * assemble and publish. Pause/cancel/delete cancel every
     * segment call (see [cancelCalls]) and land here as
     * [DownloadLogic.DownloadInterrupted] with the parts kept for
     * resume; a segment drop retries in place, and only a segment
     * that exhausts its retries fails the download into the
     * job-level bounded retry — parts kept either way.
     */
    private fun runSegmented(
        ctx: Context,
        id: String,
        partial: File,
        plan: SegmentedDownload.SegmentPlan,
        connections: Int
    ): SegmentedOutcome {
        val current = record(id)
            ?: throw DownloadLogic.DownloadInterrupted()
        val prefixLength = if (partial.exists()) partial.length() else 0L
        if (prefixLength < plan.baseOffset) {
            return SegmentedOutcome.RESTART_CLEAN
        }
        if (prefixLength > plan.baseOffset) {
            // Interrupted assembly appended past the base; the
            // parts still hold those bytes, so cut back.
            try {
                java.io.RandomAccessFile(partial, "rw").use {
                    it.setLength(plan.baseOffset)
                }
            } catch (e: java.io.IOException) {
                throw DownloadLogic.StorageWriteException(e)
            }
        }
        // Truncate corrupt overlong parts to their segment length.
        for (index in 0 until plan.segmentCount) {
            val part = SegmentedDownload.partFile(partial, index)
            if (part.exists() &&
                part.length() > plan.segmentLength(index)
            ) {
                try {
                    java.io.RandomAccessFile(part, "rw").use {
                        it.setLength(plan.segmentLength(index))
                    }
                } catch (e: java.io.IOException) {
                    throw DownloadLogic.StorageWriteException(e)
                }
            }
        }

        val progress = SegmentProgress(id, partial, plan)
        progress.publish(force = true)

        val incomplete = (0 until plan.segmentCount).filter { index ->
            val part = SegmentedDownload.partFile(partial, index)
            !part.exists() ||
                part.length() < plan.segmentLength(index)
        }
        if (incomplete.isNotEmpty()) {
            val cursor = java.util.concurrent.atomic.AtomicInteger(0)
            val failure =
                java.util.concurrent.atomic.AtomicReference<Throwable?>(
                    null
                )
            val fallback =
                java.util.concurrent.atomic.AtomicBoolean(false)
            val restart =
                java.util.concurrent.atomic.AtomicBoolean(false)
            val workers = minOf(connections, incomplete.size)
                .coerceAtLeast(1)
            val pool = java.util.concurrent.Executors
                .newFixedThreadPool(workers) { runnable ->
                    Thread(runnable, "namaplay-segment-$id").apply {
                        isDaemon = true
                    }
                }
            try {
                val futures = (0 until workers).map {
                    pool.submit {
                        while (failure.get() == null &&
                            !fallback.get() && !restart.get() &&
                            control[id] == null
                        ) {
                            val next = cursor.getAndIncrement()
                            if (next >= incomplete.size) break
                            try {
                                when (downloadSegment(
                                    id, current, partial, plan,
                                    incomplete[next], progress
                                ) {
                                    failure.get() != null ||
                                        fallback.get() ||
                                        restart.get()
                                }) {
                                    SegmentedOutcome.FALLBACK_SINGLE -> {
                                        fallback.set(true)
                                        cancelCalls(id)
                                    }
                                    SegmentedOutcome.RESTART_CLEAN -> {
                                        restart.set(true)
                                        cancelCalls(id)
                                    }
                                    SegmentedOutcome.DONE -> Unit
                                }
                            } catch (
                                e: DownloadLogic.DownloadInterrupted
                            ) {
                                // User control or a sibling's
                                // failure cancelled our call; the
                                // landing logic decides.
                                break
                            } catch (e: Throwable) {
                                if (control[id] == null) {
                                    failure.compareAndSet(null, e)
                                }
                                cancelCalls(id)
                                break
                            }
                        }
                    }
                }
                futures.forEach { it.get() }
            } finally {
                pool.shutdownNow()
            }
            progress.publish(force = true)
            if (control[id] != null) {
                throw DownloadLogic.DownloadInterrupted()
            }
            if (fallback.get()) return SegmentedOutcome.FALLBACK_SINGLE
            if (restart.get()) return SegmentedOutcome.RESTART_CLEAN
            failure.get()?.let { throw it }
        }

        val lengths = SegmentedDownload.partLengths(partial, plan)
        if (!SegmentedDownload.isComplete(plan, lengths)) {
            // Workers reported success but the disk disagrees:
            // retryable, parts kept.
            throw DownloadFailed(
                "Download ended with missing segments",
                DownloadLogic.FailureKind.NETWORK
            )
        }

        // Assemble: append every part onto the prefix, verify,
        // then hand the whole file to the existing publish path.
        // Interrupted here, the plan + parts survive and the next
        // run cuts the partial back to the base and redoes it.
        try {
            for (index in 0 until plan.segmentCount) {
                appendFileBytes(
                    id,
                    SegmentedDownload.partFile(partial, index),
                    partial,
                    plan.segmentLength(index)
                )
            }
        } catch (e: DownloadLogic.DownloadInterrupted) {
            throw e
        } catch (e: java.io.IOException) {
            throw DownloadLogic.StorageWriteException(e)
        }
        if (partial.length() != plan.totalBytes) {
            return SegmentedOutcome.RESTART_CLEAN
        }
        SegmentedDownload.deleteSegmentFiles(partial)
        val latest = record(id) ?: current
        publishAndComplete(
            ctx, latest.copy(totalBytes = plan.totalBytes), partial
        )
        return SegmentedOutcome.DONE
    }

    /** Aggregate progress of the segment workers: one throttled
     *  record update (500ms, like single-stream) with smoothed
     *  speed, fed by per-chunk deltas from every worker. */
    private class SegmentProgress(
        private val id: String,
        partial: File,
        private val plan: SegmentedDownload.SegmentPlan
    ) {
        private val downloaded = java.util.concurrent.atomic
            .AtomicLong(
                SegmentedDownload.downloadedBytes(
                    plan,
                    SegmentedDownload.partLengths(partial, plan)
                )
            )
        private var lastUiAt = System.currentTimeMillis() - 500L
        private var lastPersistAt = 0L
        private var lastBytes = downloaded.get()
        private var speed = 0L

        fun add(bytes: Long) {
            downloaded.addAndGet(bytes)
            publish(force = false)
        }

        @Synchronized
        fun publish(force: Boolean) {
            val now = System.currentTimeMillis()
            val position = downloaded.get()
            if (!force && now - lastUiAt < 500L &&
                position < plan.totalBytes
            ) {
                return
            }
            speed = DownloadLogic.smoothedSpeed(
                speed, position - lastBytes, now - lastUiAt
            )
            lastUiAt = now
            lastBytes = position
            val persist = now - lastPersistAt >= 2_000L
            if (persist) lastPersistAt = now
            DownloadManager.updateRecord(
                id, commit = if (persist) false else null
            ) {
                it.copy(
                    downloadedBytes = position,
                    totalBytes = plan.totalBytes,
                    speedBytesPerSec = speed,
                    etaSeconds = DownloadLogic.etaSeconds(
                        plan.totalBytes, position, speed
                    )
                )
            }
        }
    }

    /**
     * Fetch one segment into its part file, Range-resuming from
     * the part's current length. Drops / 429 / 5xx retry in place
     * with a short backoff ([SegmentedDownload.MAX_SEGMENT_ATTEMPTS]
     * attempts) so one flaky connection neither stalls nor fails
     * the whole download; exhausting them throws a NETWORK
     * [DownloadFailed] into the job-level bounded retry.
     * [siblingStopped] turns true when another worker already
     * decided the outcome — this worker then stops quietly.
     */
    private fun downloadSegment(
        id: String,
        record: DownloadRecord,
        partial: File,
        plan: SegmentedDownload.SegmentPlan,
        index: Int,
        progress: SegmentProgress,
        siblingStopped: () -> Boolean
    ): SegmentedOutcome {
        val part = SegmentedDownload.partFile(partial, index)
        val segmentLength = plan.segmentLength(index)
        var attempt = 0
        while (true) {
            if (control[id] != null || siblingStopped()) {
                throw DownloadLogic.DownloadInterrupted()
            }
            attempt++
            val have = if (part.exists()) {
                part.length().coerceIn(0L, segmentLength)
            } else {
                0L
            }
            if (have >= segmentLength) return SegmentedOutcome.DONE
            val start = plan.segmentStart(index) + have
            val endExclusive = plan.segmentEnd(index)
            val request = Request.Builder()
                .url(record.url)
                .header("User-Agent", USER_AGENT)
                .header("Accept-Encoding", "identity")
                .header("Range", "bytes=$start-${endExclusive - 1}")
                .apply {
                    (record.etag ?: record.lastModified)?.let {
                        header("If-Range", it)
                    }
                }
                .build()
            val call = segmentedClient.newCall(request)
            registerCall(id, call)
            var retryReason: String? = null
            var writtenPosition = have
            try {
                call.execute().use { response ->
                    val body = response.body
                    val decision =
                        SegmentedDownload.decideSegmentResponse(
                            httpCode = response.code,
                            requestedStart = start,
                            segmentEndExclusive = endExclusive,
                            contentRangeHeader =
                                response.header("Content-Range"),
                            contentLength =
                                body?.contentLength() ?: -1L,
                            planTotalBytes = plan.totalBytes
                        )
                    when (decision) {
                        SegmentedDownload.SegmentDecision.ACCEPT -> {
                            if (body == null) {
                                retryReason = "Empty segment response"
                            } else {
                                var lastPosition = have
                                writtenPosition = have
                                DownloadLogic.writeStream(
                                    input = body.byteStream(),
                                    file = part,
                                    startOffset = have,
                                    totalBytes = segmentLength,
                                    isInterrupted = {
                                        control[id] != null ||
                                            siblingStopped()
                                    }
                                ) { position ->
                                    progress.add(
                                        position - lastPosition
                                    )
                                    lastPosition = position
                                    writtenPosition = position
                                }
                                if (part.length() >= segmentLength) {
                                    return SegmentedOutcome.DONE
                                }
                                // Body ended before the segment
                                // did: a drop, retry from the
                                // part's new length.
                                retryReason =
                                    "Connection ended early in " +
                                        "segment ${index + 1}"
                            }
                        }
                        SegmentedDownload.SegmentDecision
                            .FALLBACK_SINGLE ->
                            return SegmentedOutcome.FALLBACK_SINGLE
                        SegmentedDownload.SegmentDecision
                            .RESTART_CLEAN ->
                            return SegmentedOutcome.RESTART_CLEAN
                        SegmentedDownload.SegmentDecision.RETRY ->
                            retryReason = "HTTP ${response.code}"
                        SegmentedDownload.SegmentDecision.FAIL ->
                            throw DownloadFailed(
                                "HTTP ${response.code}",
                                DownloadLogic.FailureKind.FATAL
                            )
                    }
                }
            } catch (e: DownloadLogic.DownloadInterrupted) {
                throw e
            } catch (e: DownloadFailed) {
                throw e
            } catch (e: DownloadLogic.StorageWriteException) {
                throw e
            } catch (e: DownloadLogic.SizeMismatch) {
                // More bytes than the segment allows: this part
                // cannot be trusted.
                part.delete()
                progress.add(-writtenPosition)
                throw DownloadFailed(
                    e.message ?: "Size mismatch",
                    DownloadLogic.FailureKind.FATAL
                )
            } catch (e: java.io.IOException) {
                if (control[id] != null || siblingStopped()) {
                    throw DownloadLogic.DownloadInterrupted()
                }
                retryReason = e.message ?: "Connection dropped"
            } finally {
                unregisterCall(id, call)
            }
            if (attempt >= SegmentedDownload.MAX_SEGMENT_ATTEMPTS) {
                throw DownloadFailed(
                    retryReason ?: "Segment download failed",
                    DownloadLogic.FailureKind.NETWORK
                )
            }
            // Short interruptible backoff before the next attempt.
            var slept = 0L
            val delay = SegmentedDownload.segmentRetryDelayMs(attempt)
            while (slept < delay) {
                if (control[id] != null || siblingStopped()) {
                    throw DownloadLogic.DownloadInterrupted()
                }
                Thread.sleep(100L)
                slept += 100L
            }
        }
    }

    /** Streams the body, throttling flow/persist progress updates. */
    private fun writeBody(
        id: String,
        input: java.io.InputStream,
        partial: File,
        startOffset: Long,
        totalBytes: Long
    ): Long {
        // Round 104: first chunk publishes immediately (Jason:
        // notification sat on "preparing"/queued long after MBs
        // had downloaded, percent arriving late). Seeding
        // lastUiAt in the past makes the first write tick pass
        // the 500ms gate at once; speed smoothing then uses
        // the real elapsed window from stream start.
        val streamStartedAt = System.currentTimeMillis()
        var lastUiAt = streamStartedAt - 500L
        var lastPersistAt = 0L
        var lastBytes = startOffset
        var speed = 0L
        return DownloadLogic.writeStream(
            input = input,
            file = partial,
            startOffset = startOffset,
            totalBytes = totalBytes,
            isInterrupted = { control[id] != null }
        ) { position ->
            val now = System.currentTimeMillis()
            if (now - lastUiAt >= 500L || position == totalBytes) {
                speed = DownloadLogic.smoothedSpeed(
                    speed, position - lastBytes, now - lastUiAt
                )
                lastUiAt = now
                lastBytes = position
                val persist = now - lastPersistAt >= 2_000L
                if (persist) lastPersistAt = now
                updateRecord(id, commit = if (persist) false else null) {
                    it.copy(
                        downloadedBytes = position,
                        totalBytes = totalBytes,
                        speedBytesPerSec = speed,
                        etaSeconds = DownloadLogic.etaSeconds(
                            totalBytes, position, speed
                        )
                    )
                }
                // Round 105: the fallback (no foreground
                // service) progress post now rides updateRecord
                // itself (maybePostFallbackProgress), so this
                // tick — and every status transition — keeps
                // the shade live; no separate post here.
            }
        }
    }

    // ---- Publishing / output files ----

    private data class Published(
        val uri: String, val path: String,
        val displayName: String, val sizeBytes: Long
    )

    private fun publishAndComplete(
        ctx: Context, record: DownloadRecord, partial: File
    ) {
        // Round 110: cancel/pause/delete during publish used to
        // be ignored — the blocking copy ran to the end, the
        // record was marked COMPLETED and a finished alert
        // posted (delete left an orphan file its cleanup could
        // not see). Now: refuse to start publishing under a
        // pending control, abort the copy between chunks (the
        // publish targets delete their half-made document/row),
        // and commit COMPLETED atomically under the same lock
        // pause/cancel/delete set their control with. If a
        // control wins that race, the just-published file is
        // deleted and the partial kept, so cancel finalizes
        // cleanly and pause/resume republishes — never a
        // corrupt or complete-marked file, never a resurrection.
        if (control[record.id] != null) {
            throw DownloadLogic.DownloadInterrupted()
        }
        val published = try {
            publishFile(ctx, record, partial)
        } catch (e: DownloadLogic.DownloadInterrupted) {
            throw e
        } catch (e: DownloadFailed) {
            throw e
        } catch (e: Exception) {
            // Publish-phase IO/security failures are storage
            // failures: fail fast, never auto-retry (round 110).
            throw DownloadFailed(
                e.message ?: "Could not save the downloaded file",
                DownloadLogic.FailureKind.STORAGE
            )
        }
        val committed = synchronized(lock) {
            if (control[record.id] != null ||
                record(record.id) == null
            ) {
                false
            } else {
                updateRecord(record.id, commit = true) {
                    it.copy(
                        status = DownloadStatus.COMPLETED,
                        fileName = published.displayName,
                        mimeType = DownloadLogic.mimeTypeFor(
                            published.displayName
                        ),
                        downloadedBytes = published.sizeBytes,
                        totalBytes = published.sizeBytes,
                        speedBytesPerSec = 0L, etaSeconds = 0L,
                        errorMessage = null,
                        outputUri = published.uri,
                        outputPath = published.path,
                        outputSizeBytes = published.sizeBytes,
                        wifiGateOverride = false,
                        retryAttempts = 0, nextRetryAtMs = 0L,
                        completedAt = System.currentTimeMillis()
                    )
                }
                true
            }
        }
        if (!committed) {
            deleteOutputFile(
                ctx,
                record.copy(
                    outputUri = published.uri,
                    outputPath = published.path
                )
            )
            throw DownloadLogic.DownloadInterrupted()
        }
        partial.delete()
        record(record.id)?.let { DownloadNotifications.postFinished(ctx, it) }
        cachePoster(record.id)
    }

    /**
     * Round 110: copy [partial] to [out] in chunks, aborting
     * between chunks when a pause/cancel/delete lands. The
     * caller deletes its half-made target on the throw.
     */
    private fun copyPartialInterruptibly(
        id: String,
        partial: File,
        out: java.io.OutputStream
    ): Long {
        var copied = 0L
        partial.inputStream().use { input ->
            val buffer = ByteArray(256 * 1024)
            while (true) {
                if (control[id] != null) {
                    throw DownloadLogic.DownloadInterrupted()
                }
                val read = input.read(buffer)
                if (read < 0) break
                if (read == 0) continue
                out.write(buffer, 0, read)
                copied += read
            }
        }
        out.flush()
        return copied
    }

    private fun publishFile(
        ctx: Context, record: DownloadRecord, partial: File
    ): Published {
        val size = partial.length()
        if (size <= 0L) throw DownloadFailed("Downloaded file is empty")
        // A chosen SAF folder wins; if its permission was lost the
        // setting clears itself and the default folder takes over
        // (honest fallback, the download still completes).
        DownloadSettings.folderTreeUri.value?.let { tree ->
            try {
                return publishToSafFolder(ctx, record, partial, size, tree)
            } catch (e: SecurityException) {
                Log.w(TAG, "Chosen downloads folder permission lost", e)
                DownloadSettings.updateFolder(ctx, null, null)
            }
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            publishToMediaStore(ctx, record, partial, size)
        } else {
            publishToAppDownloads(ctx, record, partial, size)
        }
    }

    /**
     * Publish into the user-chosen SAF tree: create the document
     * (deduped against the tree's children), copy the partial in,
     * verify the byte count. A copy failure deletes the half-made
     * document and fails the download with the partial kept, so
     * retry republishes instead of leaving a corrupt file.
     */
    private fun publishToSafFolder(
        ctx: Context,
        record: DownloadRecord,
        partial: File,
        size: Long,
        treeUriString: String
    ): Published {
        val resolver = ctx.contentResolver
        val treeUri = Uri.parse(treeUriString)
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootUri = DocumentsContract.buildDocumentUriUsingTree(
            treeUri, treeDocId
        )
        // Movies/Series subfolder inside the chosen tree too;
        // unknown type stays at its root. A tree that refuses
        // subfolder creation falls back to the root honestly
        // (the recorded path says where the file really is).
        val subfolder = downloadSubfolder(record.mediaType)
        var parentUri = rootUri
        var parentDocId = treeDocId
        var usedSubfolder: String? = null
        if (subfolder != null) {
            val childId = safFindChildDir(ctx, treeUri, treeDocId, subfolder)
                ?: try {
                    DocumentsContract.createDocument(
                        resolver, rootUri,
                        DocumentsContract.Document.MIME_TYPE_DIR, subfolder
                    )?.let { DocumentsContract.getDocumentId(it) }
                } catch (e: Exception) {
                    Log.w(TAG, "Could not create $subfolder subfolder", e)
                    null
                }
            if (childId != null) {
                parentDocId = childId
                parentUri = DocumentsContract.buildDocumentUriUsingTree(
                    treeUri, childId
                )
                usedSubfolder = subfolder
            }
        }
        val finalName = DownloadLogic.dedupeFileName(
            record.fileName, safChildNames(ctx, treeUri, parentDocId)
        )
        val documentUri = DocumentsContract.createDocument(
            resolver, parentUri, record.mimeType, finalName
        ) ?: throw DownloadFailed(
            "Could not create the file in the chosen folder",
            DownloadLogic.FailureKind.STORAGE
        )
        try {
            val copied = resolver.openOutputStream(documentUri, "wt")
                ?.use { out ->
                    copyPartialInterruptibly(record.id, partial, out)
                } ?: throw DownloadFailed(
                    "Could not open the chosen folder file",
                    DownloadLogic.FailureKind.STORAGE
                )
            if (copied != size) {
                throw DownloadFailed(
                    "Saved file is incomplete ($copied of $size)",
                    DownloadLogic.FailureKind.STORAGE
                )
            }
        } catch (e: Exception) {
            try {
                DocumentsContract.deleteDocument(resolver, documentUri)
            } catch (_: Exception) {
                // Best effort; a half-made document may remain.
            }
            throw e
        }
        val actualName = queryDisplayName(ctx, documentUri) ?: finalName
        val folderLabel = DownloadSettings.folderName.value
            ?.takeIf { it.isNotBlank() }
            ?: safFolderLabel(treeDocId)
        return Published(
            uri = documentUri.toString(),
            path = if (usedSubfolder == null) {
                "$folderLabel/$actualName"
            } else {
                "$folderLabel/$usedSubfolder/$actualName"
            },
            displayName = actualName,
            sizeBytes = size
        )
    }

    /** Document id of a named child directory, or null. */
    private fun safFindChildDir(
        ctx: Context, treeUri: Uri, treeDocId: String, name: String
    ): String? {
        try {
            val childrenUri =
                DocumentsContract.buildChildDocumentsUriUsingTree(
                    treeUri, treeDocId
                )
            ctx.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    OpenableColumns.DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE
                ),
                null, null, null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    if (cursor.getString(1) == name &&
                        cursor.getString(2) ==
                        DocumentsContract.Document.MIME_TYPE_DIR
                    ) {
                        return cursor.getString(0)
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not list chosen folder dirs", e)
        }
        return null
    }

    /** Child display names of a SAF tree (publish-time dedupe). */
    private fun safChildNames(
        ctx: Context, treeUri: Uri, treeDocId: String
    ): List<String> {
        val names = mutableListOf<String>()
        try {
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                treeUri, treeDocId
            )
            ctx.contentResolver.query(
                childrenUri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null, null, null
            )?.use { cursor ->
                val col = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (col >= 0) {
                    while (cursor.moveToNext()) {
                        cursor.getString(col)?.let { names += it }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not list chosen folder", e)
        }
        return names
    }

    /** "primary:Movies/NamaPlay" -> "Movies/NamaPlay" for display. */
    private fun safFolderLabel(treeDocId: String): String =
        treeDocId.substringAfter(':', treeDocId)
            .trim('/').ifBlank { treeDocId }

    /** API 29+: Downloads/NamaPlay via MediaStore, no permission. */
    @SuppressLint("NewApi") // callers guard API 29+
    private fun publishToMediaStore(
        ctx: Context, record: DownloadRecord, partial: File, size: Long
    ): Published {
        val resolver = ctx.contentResolver
        val finalName = DownloadLogic.dedupeFileName(
            record.fileName, existingOutputNames(ctx)
        )
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, finalName)
            put(MediaStore.Downloads.MIME_TYPE, record.mimeType)
            put(
                MediaStore.Downloads.RELATIVE_PATH,
                relativeFolderPath(record)
            )
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI, values
        ) ?: throw DownloadFailed(
            "Could not create the file in Downloads",
            DownloadLogic.FailureKind.STORAGE
        )
        try {
            val copied = resolver.openOutputStream(uri, "wt")?.use { out ->
                copyPartialInterruptibly(record.id, partial, out)
            } ?: throw DownloadFailed(
                "Could not open the Downloads file",
                DownloadLogic.FailureKind.STORAGE
            )
            if (copied != size) {
                throw DownloadFailed(
                    "Saved file is incomplete ($copied of $size)",
                    DownloadLogic.FailureKind.STORAGE
                )
            }
            val done = ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }
            resolver.update(uri, done, null, null)
        } catch (e: Exception) {
            try {
                resolver.delete(uri, null, null)
            } catch (_: Exception) {
                // Pending rows are invisible; nothing else to do.
            }
            throw e
        }
        // MediaStore may still have renamed on a race; record reality.
        val actualName = queryDisplayName(ctx, uri) ?: finalName
        return Published(
            uri = uri.toString(),
            path = "${relativeFolderPath(record)}/$actualName",
            displayName = actualName,
            sizeBytes = size
        )
    }

    /** API 24–28: app-specific Downloads/NamaPlay (no permission). */
    private fun publishToAppDownloads(
        ctx: Context, record: DownloadRecord, partial: File, size: Long
    ): Published {
        val baseDir = appDownloadsDir(ctx)
        val dir = downloadSubfolder(record.mediaType)
            ?.let { File(baseDir, it) } ?: baseDir
        if (!dir.exists() && !dir.mkdirs()) {
            throw DownloadFailed(
                "Could not create the downloads folder",
                DownloadLogic.FailureKind.STORAGE
            )
        }
        val finalName = DownloadLogic.dedupeFileName(
            record.fileName,
            dir.list()?.toList().orEmpty()
        )
        val target = File(dir, finalName)
        val tmp = File(dir, "$finalName.tmp-${record.id.take(8)}")
        val copied = try {
            tmp.outputStream().use { out ->
                copyPartialInterruptibly(record.id, partial, out)
            }
        } catch (e: Exception) {
            // Round 110: an aborted/failed copy leaves no tmp.
            tmp.delete()
            throw e
        }
        if (copied != size || !tmp.renameTo(target)) {
            tmp.delete()
            throw DownloadFailed(
                "Could not save the downloaded file",
                DownloadLogic.FailureKind.STORAGE
            )
        }
        val uri = try {
            FileProvider.getUriForFile(
                ctx, "${ctx.packageName}.fileprovider", target
            ).toString()
        } catch (e: Exception) {
            Uri.fromFile(target).toString()
        }
        return Published(uri, target.absolutePath, finalName, size)
    }

    /** Download/NamaPlay[/Movies|/Series] for [record]. */
    private fun relativeFolderPath(record: DownloadRecord): String {
        val sub = downloadSubfolder(record.mediaType)
        return if (sub == null) {
            "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER_NAME"
        } else {
            "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER_NAME/$sub"
        }
    }

    private fun appDownloadsDir(ctx: Context): File {
        val external = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        return if (external != null) {
            File(external, FOLDER_NAME)
        } else {
            File(File(ctx.filesDir, "Downloads"), FOLDER_NAME)
        }
    }

    /** Display names already taken (publish-time dedupe). */
    private fun existingOutputNames(ctx: Context): List<String> {
        val recordNames = _records.value.map { it.fileName }
        val onDisk = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                queryMediaStoreNames(ctx)
            } else {
                appDownloadsDir(ctx).walkTopDown()
                    .filter { it.isFile }.map { it.name }.toList()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not list existing downloads", e)
            emptyList()
        }
        return recordNames + onDisk
    }

    @SuppressLint("NewApi") // callers guard API 29+
    private fun queryMediaStoreNames(ctx: Context): List<String> {
        val names = mutableListOf<String>()
        ctx.contentResolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Downloads.DISPLAY_NAME),
            "${MediaStore.Downloads.RELATIVE_PATH} LIKE ?",
            arrayOf("${Environment.DIRECTORY_DOWNLOADS}/$FOLDER_NAME%"),
            null
        )?.use { cursor ->
            val col = cursor.getColumnIndexOrThrow(
                MediaStore.Downloads.DISPLAY_NAME
            )
            while (cursor.moveToNext()) {
                cursor.getString(col)?.let { names += it }
            }
        }
        return names
    }

    @SuppressLint("NewApi") // callers guard API 29+
    private fun queryDisplayName(ctx: Context, uri: Uri): String? = try {
        ctx.contentResolver.query(
            uri, arrayOf(MediaStore.Downloads.DISPLAY_NAME), null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    } catch (_: Exception) {
        null
    }

    private fun deleteOutputFile(ctx: Context, record: DownloadRecord) {
        try {
            val uri = record.outputUri?.let { Uri.parse(it) }
            val deleted = when {
                uri == null -> 0
                uri.scheme == "content" &&
                    DocumentsContract.isDocumentUri(ctx, uri) ->
                    if (DocumentsContract.deleteDocument(
                            ctx.contentResolver, uri
                        )
                    ) 1 else 0
                uri.scheme == "content" ->
                    ctx.contentResolver.delete(uri, null, null)
                uri.scheme == "file" ->
                    if (File(uri.path ?: "").delete()) 1 else 0
                else -> 0
            }
            if (deleted == 0) {
                // Fallback record path (API 24–28 absolute path).
                record.outputPath?.let { path ->
                    val file = File(path)
                    if (file.isAbsolute && file.exists()) file.delete()
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not delete downloaded file for ${record.id}", e)
        }
    }

    // ---- Helpers ----

    private fun record(id: String): DownloadRecord? =
        _records.value.firstOrNull { it.id == id }

    /** Caller holds [lock] (or is init); keeps [items] in sync. */
    private fun setRecords(records: List<DownloadRecord>) {
        _records.value = records
        // Derived gate state, computed once per publish (only when
        // the Wi-Fi gate is on — no network IPC otherwise).
        val wifiOnly = DownloadSettings.wifiOnly.value
        val onWifi = if (wifiOnly) {
            appContext?.let { onWifiOrEthernet(it) } ?: false
        } else {
            true
        }
        _items.value = records.map { record ->
            record.toItem(
                waitingForWifi = DownloadGate.isWaitingForWifi(
                    record.status, wifiOnly, onWifi,
                    record.wifiGateOverride
                ),
                // Round 110: the override is only "active" (and
                // labelled mobile-data use) while actually off
                // Wi-Fi with Wi-Fi-only on.
                wifiOverrideActive = record.wifiGateOverride &&
                    wifiOnly && !onWifi &&
                    (record.status == DownloadStatus.QUEUED ||
                        record.status == DownloadStatus.DOWNLOADING)
            )
        }
    }

    /** Re-project [items] after network/settings changes so the
     *  derived waitingForWifi flag stays honest. */
    private fun refreshItems() {
        synchronized(lock) { setRecords(_records.value) }
    }

    private fun DownloadRecord.toItem(
        waitingForWifi: Boolean = false,
        wifiOverrideActive: Boolean = false
    ): DownloadItem = DownloadItem(
        id = id,
        title = title,
        posterUrl = posterUrl,
        status = status,
        progress = progressFraction ?: 0f,
        downloadedBytes = downloadedBytes,
        totalBytes = totalBytes.takeIf { it > 0 },
        speedBytesPerSecond = speedBytesPerSec.takeIf {
            status == DownloadStatus.DOWNLOADING && it > 0
        },
        etaSeconds = etaSeconds.takeIf {
            status == DownloadStatus.DOWNLOADING && it >= 0
        },
        errorMessage = errorMessage,
        uri = outputUri?.let { Uri.parse(it) },
        sourceUrl = url,
        quality = quality,
        createdAt = createdAt,
        completedAt = completedAt,
        outputPath = outputPath,
        sourceType = sourceType,
        mediaType = mediaType,
        fileName = fileName,
        catalogueRef = catalogueRef,
        contentId = contentId,
        watchedPositionMs = watchedPositionMs,
        watchedDurationMs = watchedDurationMs,
        watchedFinished = watchedFinished,
        waitingForNetwork = waitingForNetwork,
        waitingForWifi = waitingForWifi,
        posterLocalPath = posterLocalPath,
        wifiOverrideActive = wifiOverrideActive,
        retryAtMs = nextRetryAtMs
    )

    private fun DownloadRecord.withCatalogueRef(
        ref: DownloadCatalogueRef
    ): DownloadRecord = copy(
        mediaType = normalizeMediaType(ref.mediaType),
        contentId = ref.contentId,
        seasonId = ref.seasonId ?: 0,
        episodeId = ref.episodeId ?: 0,
        catalogueTitle = ref.title,
        catalogueFaTitle = ref.faTitle,
        seasonTitle = ref.seasonTitle,
        episodeTitle = ref.episodeTitle
    )

    internal fun partialFile(ctx: Context, id: String): File {
        val safeId = id.filter { it.isLetterOrDigit() || it == '-' }
        return File(File(ctx.filesDir, "download-partials"), "$safeId.part")
    }

    internal fun posterFile(ctx: Context, id: String): File {
        val safeId = id.filter { it.isLetterOrDigit() || it == '-' }
        return File(File(ctx.filesDir, "download-posters"), "$safeId.img")
    }

    private val posterCaching = java.util.Collections.newSetFromMap(
        java.util.concurrent.ConcurrentHashMap<String, Boolean>()
    )

    /**
     * Cache the poster locally (at enqueue, retried at completion
     * and on load for legacy entries) so the Downloads list and
     * details sheet render fully offline; all metadata already
     * lives in the persisted record. Best-effort: a failed fetch
     * leaves the remote URL as the fallback and retries later.
     * Capped at 3 MB; written via a temp file + rename.
     */
    private fun cachePoster(id: String) {
        val ctx = appContext ?: return
        val record = record(id) ?: return
        val url = record.posterUrl?.takeIf { it.isNotBlank() } ?: return
        val target = posterFile(ctx, id)
        if (target.exists() && target.length() > 0L) {
            if (record.posterLocalPath != target.absolutePath) {
                updateRecord(id, commit = true) {
                    it.copy(posterLocalPath = target.absolutePath)
                }
            }
            return
        }
        if (!posterCaching.add(id)) return
        scope.launch {
            try {
                val request = okhttp3.Request.Builder().url(url).build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    val body = response.body ?: return@use
                    if (body.contentLength() > MAX_POSTER_BYTES) {
                        return@use
                    }
                    target.parentFile?.mkdirs()
                    val temp = File(target.parentFile, target.name + ".tmp")
                    var copied = 0L
                    body.byteStream().use { input ->
                        temp.outputStream().use { out ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                copied += read
                                if (copied > MAX_POSTER_BYTES) break
                                out.write(buffer, 0, read)
                            }
                        }
                    }
                    if (copied in 1..MAX_POSTER_BYTES &&
                        temp.renameTo(target)
                    ) {
                        updateRecord(id, commit = true) {
                            it.copy(posterLocalPath = target.absolutePath)
                        }
                    } else {
                        temp.delete()
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not cache poster for $id", e)
            } finally {
                posterCaching.remove(id)
            }
        }
    }

    /**
     * Applies [transform] to one record. [commit] true/false persists
     * with commit/apply; null updates the flows only (progress
     * ticks). A record deleted mid-flight is never resurrected.
     */
    private fun updateRecord(
        id: String,
        commit: Boolean?,
        transform: (DownloadRecord) -> DownloadRecord
    ) {
        val ctx = appContext ?: return
        synchronized(lock) {
            if (_records.value.none { it.id == id }) return
            setRecords(_records.value.map {
                if (it.id == id) {
                    transform(it).copy(
                        updatedAt = System.currentTimeMillis()
                    )
                } else {
                    it
                }
            })
            if (commit != null) {
                DownloadStore.save(ctx, _records.value, commit)
            }
        }
        // Round 105: fallback (no foreground service) shade
        // stays live on transitions as well as progress ticks.
        maybePostFallbackProgress()
    }
}
