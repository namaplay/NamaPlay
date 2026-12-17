package com.namaplay.app.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.FileProvider
import com.namaplay.app.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Round 85, item 4 — About («درباره») update check from GitHub.
 *
 * Jason's GitHub repository does not exist yet (the upload is a
 * future, separate step), so the owner/repo below are intentionally
 * EMPTY. Until they are filled in at upload time every check ends
 * in the honest [AppUpdateResult.NotConfigured] state — the UI
 * says update checking is not set up yet; it never invents a
 * release, a version or a download. The whole path behind the
 * constant is complete and real: GitHub Releases API (latest),
 * version comparison, APK asset download to the app cache, and
 * the system install intent through the existing FileProvider,
 * with the unknown-sources permission handled gracefully.
 *
 * Phone only: the Settings check button and the one-time notice
 * are hidden on TV (same pattern as Backup); the version display
 * in About shows everywhere.
 */
object AppUpdateConfig {

    /** Jason's GitHub account (display name NamaPlay). */
    const val GITHUB_OWNER: String = "namaplay1"

    /** The public NamaPlay repository name. */
    const val GITHUB_REPO: String = "NamaPlay"

    /** True once both halves of the repository are filled in. */
    val isConfigured: Boolean
        get() = GITHUB_OWNER.isNotBlank() && GITHUB_REPO.isNotBlank()

    /** GitHub REST endpoint for the latest published release. */
    fun latestReleaseApiUrl(
        owner: String = GITHUB_OWNER,
        repo: String = GITHUB_REPO
    ): String = "https://api.github.com/repos/$owner/$repo/releases/latest"

    /**
     * Public repository page for the About «نمایش پروژه در
     * گیت‌هاب» button, or null until the owner/repo above are
     * filled in — the button stays disabled with an honest
     * not-configured hint, never a fake link.
     */
    fun repositoryUrl(
        owner: String = GITHUB_OWNER,
        repo: String = GITHUB_REPO
    ): String? = if (owner.isNotBlank() && repo.isNotBlank()) {
        "https://github.com/$owner/$repo"
    } else {
        null
    }
}

/** One published GitHub release with its phone APK asset. */
data class GitHubRelease(
    /** Version parsed from the tag ("v1.2.0" -> "1.2.0"). */
    val versionName: String,
    val tagName: String,
    /** Release title, may be blank. */
    val name: String,
    /** Release page on GitHub, may be blank. */
    val htmlUrl: String,
    /** APK asset file name, null when the release has no APK. */
    val apkAssetName: String?,
    /** Direct APK download URL, null when there is no APK asset. */
    val apkDownloadUrl: String?,
    /** APK size in bytes from the API, 0 when unknown. */
    val apkSizeBytes: Long,
    /**
     * versionCode parsed from the release body's
     * "Version code: N" line (written by the release workflow),
     * null when the body carries no such line. Public releases
     * restart numbering at v1.0.0 with code 40000, above local
     * 2.85.0's 28500 — so when present, codes (not names) decide
     * whether a release is an update. See app/build.gradle.kts.
     */
    val versionCode: Int? = null
)

/** Outcome of one update check (manual or on app start). */
sealed interface AppUpdateResult {
    /** Owner/repo not filled in yet — no check was attempted. */
    data object NotConfigured : AppUpdateResult

    /** Latest release is not newer than the installed version. */
    data class UpToDate(val latestVersion: String) : AppUpdateResult

    /** A newer release exists; [release] carries its APK asset. */
    data class UpdateAvailable(val release: GitHubRelease) : AppUpdateResult

    /** Network/API failure — honest failure, never a fake update. */
    data object Failed : AppUpdateResult
}

/**
 * Pure update logic, free of Android types so it is unit-tested
 * directly (AppUpdateRound85Test): version parsing/comparison,
 * release JSON parsing, APK asset choice, notice-once and the
 * app-start check throttle.
 */
object AppUpdateLogic {

    /** App-start checks run at most this often (manual checks
     * from About always run immediately). */
    const val START_CHECK_INTERVAL_MS: Long = 12L * 60 * 60 * 1000

    /**
     * Parses a version/tag into numeric parts: a leading "v"/"V"
     * is dropped, Persian/Arabic digits fold to Latin, and any
     * "-beta"/"+build" suffix is ignored ("v2.85.0" -> [2,85,0],
     * "1.0" -> [1,0]). Null when nothing numeric remains.
     */
    fun parseVersion(raw: String?): List<Int>? {
        val cleaned = raw?.trim()?.toLatinDigits()
            ?.removePrefix("v")?.removePrefix("V")
            ?.substringBefore('-')?.substringBefore('+')
            ?.trim()
            ?: return null
        if (cleaned.isEmpty()) return null
        val parts = cleaned.split('.').map { part ->
            part.trim().toIntOrNull() ?: return null
        }
        return parts.takeIf { it.isNotEmpty() }
    }

    /** Display form of a tag: "v1.2.0" -> "1.2.0" (unchanged
     * when the tag carries no parseable version). */
    fun displayVersion(tag: String): String {
        val parts = parseVersion(tag) ?: return tag.trim()
        return parts.joinToString(".")
    }

    /**
     * Numeric version comparison, missing parts counting as 0
     * ("1.0" == "1.0.0", "2.85.0" > "2.9.9"). Unparseable input
     * compares as the empty version (never newer than a real one).
     */
    fun compareVersions(a: String?, b: String?): Int {
        val left = parseVersion(a) ?: emptyList()
        val right = parseVersion(b) ?: emptyList()
        val size = maxOf(left.size, right.size)
        for (i in 0 until size) {
            val l = left.getOrElse(i) { 0 }
            val r = right.getOrElse(i) { 0 }
            if (l != r) return if (l < r) -1 else 1
        }
        return 0
    }

    /** True when [latest] is strictly newer than [current]. */
    fun isNewer(latest: String?, current: String?): Boolean =
        parseVersion(latest) != null && compareVersions(latest, current) > 0

    /**
     * Parses the "Version code: N" line the release workflow
     * writes into the release body. The line must stand on its
     * own (optional surrounding markdown bold / whitespace is
     * tolerated, Persian/Arabic digits fold to Latin); a mention
     * inside a sentence does not count. Null when absent or not
     * a positive number — callers then fall back to comparing
     * version names.
     */
    fun parseVersionCode(body: String?): Int? {
        if (body.isNullOrBlank()) return null
        val match = VERSION_CODE_LINE.find(body.toLatinDigits())
            ?: return null
        return match.groupValues[1].toIntOrNull()?.takeIf { it > 0 }
    }

    private val VERSION_CODE_LINE = Regex(
        """(?im)^[ \t]*(?:\*\*)?Version code(?:\*\*)?[ \t]*:[ \t]*(?:\*\*)?[ \t]*(\d+)[ \t]*(?:\*\*)?[ \t]*\r?$"""
    )

    /**
     * True when [release] is an update over the installed build.
     * When the release carries a versionCode (parsed from its
     * body) and the installed code is known, CODES decide —
     * public v1.0.0 (40000) is an update over local 2.85.0
     * (28500) even though its name sorts lower, and a same/lower
     * code is never offered. Without a release code, falls back
     * to the version-name comparison.
     */
    fun isNewerRelease(
        release: GitHubRelease,
        currentVersion: String?,
        currentVersionCode: Int
    ): Boolean {
        val releaseCode = release.versionCode
        if (releaseCode != null && currentVersionCode > 0) {
            return releaseCode > currentVersionCode
        }
        return isNewer(release.versionName, currentVersion)
    }

    /**
     * One-time notice rule: show when a newer release exists and
     * this exact version was not already announced. A version
     * older than (or equal to) the last announced one never
     * re-announces; the next newer release announces again.
     */
    fun shouldShowNotice(
        latestVersion: String?,
        currentVersion: String?,
        lastNotifiedVersion: String?
    ): Boolean {
        if (!isNewer(latestVersion, currentVersion)) return false
        val last = lastNotifiedVersion?.takeIf { it.isNotBlank() } ?: return true
        return compareVersions(latestVersion, last) > 0
    }

    /**
     * Code-aware one-time notice rule for a parsed [release]:
     * whether it is an update at all follows [isNewerRelease]
     * (codes when present, so v1.0.0/40000 announces over
     * 2.85.0/28500), and whether it was already announced
     * compares codes when both the release and the last notice
     * carry one. A legacy last-notified version recorded without
     * a code (pre-renumbering) still suppresses re-announcing
     * the same version, and same-major comparisons stay on
     * names; a code-carrying release from a different major
     * than a codeless legacy notice is a new numbering era and
     * announces. Without a release code this is exactly the
     * name-based rule above.
     */
    fun shouldShowNotice(
        release: GitHubRelease,
        currentVersion: String?,
        currentVersionCode: Int,
        lastNotifiedVersion: String?,
        lastNotifiedVersionCode: Int?
    ): Boolean {
        if (!isNewerRelease(release, currentVersion, currentVersionCode)) {
            return false
        }
        val last = lastNotifiedVersion?.takeIf { it.isNotBlank() }
        val lastCode = lastNotifiedVersionCode?.takeIf { it > 0 }
        if (last == null && lastCode == null) return true
        val releaseCode = release.versionCode
        if (releaseCode != null && lastCode != null) {
            return releaseCode > lastCode
        }
        if (last == null) return true
        if (compareVersions(release.versionName, last) == 0) return false
        if (releaseCode != null && lastCode == null) {
            val releaseMajor = parseVersion(release.versionName)?.firstOrNull()
            val lastMajor = parseVersion(last)?.firstOrNull()
            if (releaseMajor != null && lastMajor != null &&
                releaseMajor != lastMajor
            ) {
                return true
            }
        }
        return compareVersions(release.versionName, last) > 0
    }

    /** App-start throttle: due when never checked, when the
     * interval has passed, or when the clock moved backwards. */
    fun isStartCheckDue(nowMs: Long, lastCheckMs: Long): Boolean =
        lastCheckMs <= 0L || nowMs < lastCheckMs ||
            nowMs - lastCheckMs >= START_CHECK_INTERVAL_MS

    /** One release asset as the API lists it. */
    data class ReleaseAsset(
        val name: String,
        val downloadUrl: String,
        val sizeBytes: Long
    )

    /**
     * Picks the phone APK from a release's assets: `.apk` files
     * only, preferring one that is not a TV build (name without
     * "tv"/"television"), then a NamaPlay-named one, then the
     * first APK. Null when the release carries no APK at all —
     * the UI then says so honestly instead of downloading
     * something else.
     */
    fun selectApkAsset(assets: List<ReleaseAsset>): ReleaseAsset? {
        val apks = assets.filter {
            it.name.endsWith(".apk", ignoreCase = true) &&
                it.downloadUrl.isNotBlank()
        }
        if (apks.isEmpty()) return null
        val phone = apks.filter {
            val lower = it.name.lowercase()
            "tv" !in lower && "television" !in lower
        }
        val pool = phone.ifEmpty { apks }
        return pool.firstOrNull { "namaplay" in it.name.lowercase() }
            ?: pool.first()
    }

    /**
     * Parses the GitHub `releases/latest` JSON. Drafts and
     * prereleases never count as an update (the endpoint already
     * excludes them; this is defence in depth). Null on any
     * malformed payload — callers report an honest failure.
     */
    fun parseLatestRelease(json: String): GitHubRelease? {
        return try {
            val root = JSONObject(json)
            if (root.optBoolean("draft", false)) return null
            if (root.optBoolean("prerelease", false)) return null
            val tag = root.optString("tag_name").trim()
            if (tag.isEmpty() || parseVersion(tag) == null) return null
            val assetsJson = root.optJSONArray("assets")
            val assets = buildList {
                if (assetsJson != null) {
                    for (i in 0 until assetsJson.length()) {
                        val asset = assetsJson.optJSONObject(i) ?: continue
                        add(
                            ReleaseAsset(
                                name = asset.optString("name"),
                                downloadUrl =
                                    asset.optString("browser_download_url"),
                                sizeBytes = asset.optLong("size", 0L)
                            )
                        )
                    }
                }
            }
            val apk = selectApkAsset(assets)
            GitHubRelease(
                versionName = displayVersion(tag),
                tagName = tag,
                name = root.optString("name").trim(),
                htmlUrl = root.optString("html_url").trim(),
                apkAssetName = apk?.name,
                apkDownloadUrl = apk?.downloadUrl,
                apkSizeBytes = apk?.sizeBytes ?: 0L,
                // "Version code: N" line from the release body;
                // null (name comparison) when the body lacks it.
                versionCode = parseVersionCode(root.optString("body"))
            )
        } catch (e: Exception) {
            null
        }
    }

    /** Safe cache file name for a downloaded APK asset. */
    fun apkCacheFileName(assetName: String?): String {
        val cleaned = assetName?.trim()
            ?.replace(Regex("[^A-Za-z0-9._-]"), "_")
            ?.takeIf { it.endsWith(".apk", ignoreCase = true) }
        return cleaned ?: "NamaPlay-update.apk"
    }
}

/**
 * Persisted update state + the live one-time-notice state, in
 * its own one-purpose preferences file (the ScrollToTopSettings
 * pattern). [pendingNoticeVersion] is what MainActivity's notice
 * dialog observes; it is set only by a successful app-start
 * check that found a newer, not-yet-announced release, and the
 * version is marked notified the moment the notice is queued —
 * so it shows once per version even if the app is killed with
 * the dialog up.
 */
object AppUpdateStore {
    const val PREFS_NAME = "app_update"
    private const val KEY_LAST_CHECK_AT = "last_check_at"
    private const val KEY_LAST_NOTIFIED = "last_notified_version"
    private const val KEY_LAST_NOTIFIED_CODE = "last_notified_version_code"

    /** Version awaiting its one-time notice, null when none. */
    val pendingNoticeVersion = mutableStateOf<String?>(null)

    /**
     * Set by the notice tap (MainActivity) and consumed by
     * SettingsScreen, which expands Advanced + About and scrolls
     * to it on arrival.
     */
    val aboutOpenRequested = mutableStateOf(false)

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun lastCheckAt(context: Context): Long = try {
        prefs(context).getLong(KEY_LAST_CHECK_AT, 0L)
    } catch (e: Exception) {
        0L
    }

    fun recordCheck(context: Context, nowMs: Long) {
        try {
            prefs(context).edit().putLong(KEY_LAST_CHECK_AT, nowMs).apply()
        } catch (e: Exception) {
            // A failed write only means the next start re-checks.
        }
    }

    fun lastNotifiedVersion(context: Context): String? = try {
        prefs(context).getString(KEY_LAST_NOTIFIED, null)
    } catch (e: Exception) {
        null
    }

    fun markNotified(context: Context, version: String) =
        markNotified(context, version, null)

    /**
     * Records the announced version and, when the release
     * carried one, its versionCode — the pair the code-aware
     * notice rule compares against. A null code clears any
     * stored code so a stale code never pairs with a new name.
     */
    fun markNotified(context: Context, version: String, versionCode: Int?) {
        try {
            val editor = prefs(context).edit()
                .putString(KEY_LAST_NOTIFIED, version)
            if (versionCode != null && versionCode > 0) {
                editor.putInt(KEY_LAST_NOTIFIED_CODE, versionCode)
            } else {
                editor.remove(KEY_LAST_NOTIFIED_CODE)
            }
            editor.apply()
        } catch (e: Exception) {
            // Worst case the notice shows once more next start.
        }
    }

    /** versionCode of the last announced release, null when the
     * notice predates code recording or carried no code. */
    fun lastNotifiedVersionCode(context: Context): Int? = try {
        prefs(context).getInt(KEY_LAST_NOTIFIED_CODE, 0).takeIf { it > 0 }
    } catch (e: Exception) {
        null
    }

    /** Queues the one-time notice and marks the version notified. */
    fun queueNotice(context: Context, version: String) =
        queueNotice(context, version, null)

    /** Queues the one-time notice, recording its versionCode too. */
    fun queueNotice(context: Context, version: String, versionCode: Int?) {
        markNotified(context, version, versionCode)
        pendingNoticeVersion.value = version
    }

    fun dismissNotice() {
        pendingNoticeVersion.value = null
    }
}

/**
 * The network + install side of the update flow. Every entry
 * point is honest about the unconfigured state: with the
 * owner/repo constant empty, [check] returns
 * [AppUpdateResult.NotConfigured] without touching the network.
 */
object AppUpdateChecker {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    /** Installed versionName (the About display + compare base). */
    val currentVersion: String get() = BuildConfig.VERSION_NAME

    /** Installed versionCode — the primary compare base when a
     * release body carries its code (public 1.x renumbering). */
    val currentVersionCode: Int get() = BuildConfig.VERSION_CODE

    /**
     * One manual check (About button): always runs, records the
     * attempt for the app-start throttle, and reports the real
     * outcome. Never throws (cancellation aside).
     */
    suspend fun check(context: Context): AppUpdateResult {
        if (!AppUpdateConfig.isConfigured) {
            return AppUpdateResult.NotConfigured
        }
        AppUpdateStore.recordCheck(context, System.currentTimeMillis())
        val release = fetchLatestRelease() ?: return AppUpdateResult.Failed
        return if (AppUpdateLogic.isNewerRelease(
                release, currentVersion, currentVersionCode
            )
        ) {
            AppUpdateResult.UpdateAvailable(release)
        } else {
            AppUpdateResult.UpToDate(release.versionName)
        }
    }

    /**
     * App-start check (MainActivity, phone only): throttled to
     * [AppUpdateLogic.START_CHECK_INTERVAL_MS], silent on every
     * failure, and queues the one-time notice only for a newer
     * release that was not announced before. A no-op until the
     * repository constant is filled in.
     */
    suspend fun checkOnStart(context: Context) {
        if (!AppUpdateConfig.isConfigured) return
        val now = System.currentTimeMillis()
        if (!AppUpdateLogic.isStartCheckDue(
                now, AppUpdateStore.lastCheckAt(context)
            )
        ) return
        // Record before fetching so a hanging/failing network
        // cannot retry on every cold start.
        AppUpdateStore.recordCheck(context, now)
        val release = fetchLatestRelease() ?: return
        if (AppUpdateLogic.shouldShowNotice(
                release,
                currentVersion,
                currentVersionCode,
                AppUpdateStore.lastNotifiedVersion(context),
                AppUpdateStore.lastNotifiedVersionCode(context)
            )
        ) {
            AppUpdateStore.queueNotice(
                context, release.versionName, release.versionCode
            )
        }
    }

    private suspend fun fetchLatestRelease(): GitHubRelease? =
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url(AppUpdateConfig.latestReleaseApiUrl())
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "NamaPlay/$currentVersion")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val body = response.body?.string()
                        ?: return@withContext null
                    AppUpdateLogic.parseLatestRelease(body)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                null
            }
        }

    /**
     * Downloads the release APK into the app cache
     * (`cache/updates/`, served by the FileProvider — see
     * res/xml/share_file_paths.xml), reporting 0..100 progress
     * (-1 when the size is unknown). Returns the file, or null
     * on any failure (partial files are deleted, never handed
     * to the installer). A complete file from an earlier
     * attempt of the same asset/size is reused.
     */
    suspend fun downloadApk(
        context: Context,
        release: GitHubRelease,
        onProgress: (Int) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        val url = release.apkDownloadUrl ?: return@withContext null
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val target = File(
            dir, AppUpdateLogic.apkCacheFileName(release.apkAssetName)
        )
        if (target.isFile && target.length() > 0 &&
            (release.apkSizeBytes <= 0 ||
                target.length() == release.apkSizeBytes)
        ) {
            onProgress(100)
            return@withContext target
        }
        val partial = File(dir, target.name + ".part")
        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "NamaPlay/$currentVersion")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body ?: return@withContext null
                val total = body.contentLength().takeIf { it > 0 }
                    ?: release.apkSizeBytes.takeIf { it > 0 }
                var downloaded = 0L
                var lastPercent = -1
                body.byteStream().use { input ->
                    partial.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val percent = if (total != null) {
                                (downloaded * 100 / total).toInt()
                                    .coerceIn(0, 100)
                            } else -1
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(percent)
                            }
                        }
                    }
                }
                if (downloaded <= 0 ||
                    (release.apkSizeBytes > 0 &&
                        downloaded != release.apkSizeBytes)
                ) {
                    partial.delete()
                    return@withContext null
                }
            }
            if (target.exists()) target.delete()
            if (!partial.renameTo(target)) {
                partial.copyTo(target, overwrite = true)
                partial.delete()
            }
            onProgress(100)
            target
        } catch (cancelled: CancellationException) {
            partial.delete()
            throw cancelled
        } catch (e: Exception) {
            partial.delete()
            null
        }
    }

    /**
     * Whether the system will let NamaPlay hand an APK to the
     * installer (Android 8+ per-app unknown-sources grant).
     * Pre-Oreo installs need no grant.
     */
    fun canInstallPackages(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    /**
     * Opens the system unknown-sources grant screen for NamaPlay
     * so the user can allow installs; they return and tap
     * install again (the downloaded file is kept). False when
     * no settings screen could be opened.
     */
    fun openInstallPermissionSettings(context: Context): Boolean = try {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    } catch (e: Exception) {
        false
    }

    /**
     * Launches the system installer for a downloaded APK via the
     * FileProvider. Callers check [canInstallPackages] first and
     * route to [openInstallPermissionSettings] when it is false.
     * False when the installer could not be opened.
     */
    fun launchInstall(context: Context, apk: File): Boolean = try {
        val uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", apk
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_ACTIVITY_NEW_TASK
            )
        }
        context.startActivity(intent)
        true
    } catch (e: Exception) {
        false
    }

    /**
     * Opens the public GitHub repository page (About «نمایش
     * پروژه در گیت‌هاب») in the browser. False when the
     * repository is not configured yet or no browser could be
     * opened — the button is disabled in that state, so this
     * is defence in depth, never a fake link.
     */
    fun openRepository(context: Context): Boolean {
        val url = AppUpdateConfig.repositoryUrl() ?: return false
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }
}
