package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 85, item 4 — About («درباره») GitHub update logic:
 * version parsing/comparison, release JSON parsing + APK asset
 * choice, the one-time notice rule and the app-start throttle.
 * The repository constant is still empty (upload is a future
 * step), so the unconfigured state is pinned here too: checks
 * must fail honestly, never invent an update.
 */
class AppUpdateRound85Test {

    // ---- Version parsing / comparison ----

    @Test
    fun parsesTagsAndVersions() {
        assertEquals(listOf(2, 85, 0), AppUpdateLogic.parseVersion("v2.85.0"))
        assertEquals(listOf(1, 0, 0), AppUpdateLogic.parseVersion("1.0.0"))
        assertEquals(listOf(1, 0), AppUpdateLogic.parseVersion("V1.0"))
        assertEquals(
            listOf(1, 2, 3),
            AppUpdateLogic.parseVersion("v1.2.3-beta.1+build5")
        )
        // Persian digits fold to Latin.
        assertEquals(listOf(1, 2), AppUpdateLogic.parseVersion("۱.۲"))
        assertNull(AppUpdateLogic.parseVersion(null))
        assertNull(AppUpdateLogic.parseVersion(""))
        assertNull(AppUpdateLogic.parseVersion("latest"))
        assertNull(AppUpdateLogic.parseVersion("v1.x"))
    }

    @Test
    fun displayVersionStripsTheV() {
        assertEquals("1.2.0", AppUpdateLogic.displayVersion("v1.2.0"))
        assertEquals("2.85.0", AppUpdateLogic.displayVersion("2.85.0"))
        assertEquals("nightly", AppUpdateLogic.displayVersion("nightly"))
    }

    @Test
    fun comparesNumericallyNotLexically() {
        assertTrue(AppUpdateLogic.compareVersions("2.85.0", "2.9.9") > 0)
        assertTrue(AppUpdateLogic.compareVersions("1.0.1", "1.0.0") > 0)
        assertTrue(AppUpdateLogic.compareVersions("1.0.0", "1.0.1") < 0)
        assertEquals(0, AppUpdateLogic.compareVersions("1.0", "1.0.0"))
        assertEquals(0, AppUpdateLogic.compareVersions("v1.2.0", "1.2.0"))
        assertTrue(AppUpdateLogic.isNewer("2.86.0", "2.85.0"))
        assertFalse(AppUpdateLogic.isNewer("2.85.0", "2.85.0"))
        assertFalse(AppUpdateLogic.isNewer("2.84.0", "2.85.0"))
        // Unparseable latest is never an update.
        assertFalse(AppUpdateLogic.isNewer("nightly", "2.85.0"))
        assertFalse(AppUpdateLogic.isNewer(null, "2.85.0"))
    }

    // ---- One-time notice ----

    @Test
    fun noticeShowsOncePerVersion() {
        // Newer and never announced: show.
        assertTrue(
            AppUpdateLogic.shouldShowNotice("2.86.0", "2.85.0", null)
        )
        assertTrue(
            AppUpdateLogic.shouldShowNotice("2.86.0", "2.85.0", "")
        )
        // Same version already announced: never again.
        assertFalse(
            AppUpdateLogic.shouldShowNotice("2.86.0", "2.85.0", "2.86.0")
        )
        // An older release than the announced one: no re-notice.
        assertFalse(
            AppUpdateLogic.shouldShowNotice("2.86.0", "2.85.0", "2.87.0")
        )
        // The next newer release announces again.
        assertTrue(
            AppUpdateLogic.shouldShowNotice("2.87.0", "2.85.0", "2.86.0")
        )
        // Not newer than installed: no notice, announced or not.
        assertFalse(
            AppUpdateLogic.shouldShowNotice("2.85.0", "2.85.0", null)
        )
        assertFalse(
            AppUpdateLogic.shouldShowNotice("2.84.0", "2.85.0", null)
        )
        // Once installed, the announced version stops mattering.
        assertFalse(
            AppUpdateLogic.shouldShowNotice("2.86.0", "2.86.0", "2.86.0")
        )
    }

    // ---- App-start throttle ----

    @Test
    fun startCheckIsThrottled() {
        val now = 1_000_000_000L
        val interval = AppUpdateLogic.START_CHECK_INTERVAL_MS
        assertTrue(AppUpdateLogic.isStartCheckDue(now, 0L))
        assertFalse(AppUpdateLogic.isStartCheckDue(now, now))
        assertFalse(
            AppUpdateLogic.isStartCheckDue(now, now - interval + 1)
        )
        assertTrue(
            AppUpdateLogic.isStartCheckDue(now, now - interval)
        )
        // Clock moved backwards: check rather than never check.
        assertTrue(AppUpdateLogic.isStartCheckDue(now, now + 60_000L))
    }

    // ---- APK asset choice ----

    private fun asset(name: String) = AppUpdateLogic.ReleaseAsset(
        name = name,
        downloadUrl = "https://example.invalid/$name",
        sizeBytes = 123L
    )

    @Test
    fun picksThePhoneApk() {
        assertEquals(
            "NamaPlay-v1.0.0.apk",
            AppUpdateLogic.selectApkAsset(
                listOf(
                    asset("notes.txt"),
                    asset("NamaPlay-TV-v1.0.0.apk"),
                    asset("NamaPlay-v1.0.0.apk")
                )
            )?.name
        )
        // Only a TV build: still the APK (never a non-APK).
        assertEquals(
            "NamaPlay-TV.apk",
            AppUpdateLogic.selectApkAsset(
                listOf(asset("NamaPlay-TV.apk"), asset("readme.md"))
            )?.name
        )
        assertNull(
            AppUpdateLogic.selectApkAsset(listOf(asset("source.zip")))
        )
        assertNull(AppUpdateLogic.selectApkAsset(emptyList()))
    }

    @Test
    fun cacheFileNameIsSafe() {
        assertEquals(
            "NamaPlay-v1.0.0.apk",
            AppUpdateLogic.apkCacheFileName("NamaPlay-v1.0.0.apk")
        )
        assertEquals(
            "NamaPlay_update_.apk",
            AppUpdateLogic.apkCacheFileName("NamaPlay update!.apk")
        )
        assertEquals(
            "NamaPlay-update.apk",
            AppUpdateLogic.apkCacheFileName(null)
        )
        assertEquals(
            "NamaPlay-update.apk",
            AppUpdateLogic.apkCacheFileName("not-an-apk.zip")
        )
    }

    // ---- Release JSON ----

    @Test
    fun parsesLatestReleaseJson() {
        val release = AppUpdateLogic.parseLatestRelease(
            """
            {
              "tag_name": "v2.86.0",
              "name": "NamaPlay 2.86.0",
              "html_url": "https://github.com/x/y/releases/v2.86.0",
              "draft": false,
              "prerelease": false,
              "assets": [
                {"name": "NamaPlay-TV-2.86.0.apk",
                 "browser_download_url": "https://example.invalid/tv.apk",
                 "size": 111},
                {"name": "NamaPlay-2.86.0.apk",
                 "browser_download_url": "https://example.invalid/phone.apk",
                 "size": 222}
              ]
            }
            """.trimIndent()
        )
        assertEquals("2.86.0", release?.versionName)
        assertEquals("v2.86.0", release?.tagName)
        assertEquals("NamaPlay-2.86.0.apk", release?.apkAssetName)
        assertEquals(
            "https://example.invalid/phone.apk",
            release?.apkDownloadUrl
        )
        assertEquals(222L, release?.apkSizeBytes)
    }

    @Test
    fun releaseWithoutApkParsesWithNoDownload() {
        val release = AppUpdateLogic.parseLatestRelease(
            """{"tag_name":"v2.86.0","assets":[]}"""
        )
        assertEquals("2.86.0", release?.versionName)
        assertNull(release?.apkDownloadUrl)
        assertNull(release?.apkAssetName)
    }

    @Test
    fun draftsPrereleasesAndGarbageNeverParse() {
        assertNull(
            AppUpdateLogic.parseLatestRelease(
                """{"tag_name":"v9.9.9","draft":true,"assets":[]}"""
            )
        )
        assertNull(
            AppUpdateLogic.parseLatestRelease(
                """{"tag_name":"v9.9.9","prerelease":true,"assets":[]}"""
            )
        )
        assertNull(AppUpdateLogic.parseLatestRelease("not json"))
        assertNull(AppUpdateLogic.parseLatestRelease("{}"))
        assertNull(
            AppUpdateLogic.parseLatestRelease(
                """{"tag_name":"nightly","assets":[]}"""
            )
        )
    }

    // ---- Version code from the release body (public 1.x) ----
    //
    // Public releases restart at v1.0.0 with versionCode 40000
    // (30000 offset, see app/build.gradle.kts) so they install
    // over local 2.85.0 / 28500. The workflow writes a plain
    // "Version code: N" line into the release body; these pin
    // parsing it and comparing codes instead of names.

    private fun release(version: String, code: Int?) = GitHubRelease(
        versionName = version,
        tagName = "v$version",
        name = "NamaPlay $version",
        htmlUrl = "",
        apkAssetName = "NamaPlay-v$version.apk",
        apkDownloadUrl = "https://example.invalid/app.apk",
        apkSizeBytes = 123L,
        versionCode = code
    )

    @Test
    fun parsesVersionCodeLineFromBody() {
        assertEquals(
            40000,
            AppUpdateLogic.parseVersionCode(
                "## NamaPlay Release v1.0.0\n\n" +
                    "**App version:** 1.0.0\n\n" +
                    "Version code: 40000\n\n### What's New\n"
            )
        )
        // Bold / spacing variants and Persian digits still parse.
        assertEquals(
            40001,
            AppUpdateLogic.parseVersionCode("**Version code:** 40001")
        )
        assertEquals(
            40203,
            AppUpdateLogic.parseVersionCode("  Version code:۴۰۲۰۳  ")
        )
        // Absent, inline-only, or non-positive: no code.
        assertNull(AppUpdateLogic.parseVersionCode(null))
        assertNull(AppUpdateLogic.parseVersionCode(""))
        assertNull(AppUpdateLogic.parseVersionCode("What's new: stuff"))
        assertNull(
            AppUpdateLogic.parseVersionCode(
                "The Version code: 40000 line is mentioned inline."
            )
        )
        assertNull(AppUpdateLogic.parseVersionCode("Version code: 0"))
        assertNull(AppUpdateLogic.parseVersionCode("Version code: abc"))
    }

    @Test
    fun releaseJsonCarriesBodyVersionCode() {
        val withCode = AppUpdateLogic.parseLatestRelease(
            """{"tag_name":"v1.0.0","body":"Notes\n\nVersion code: 40000\n","assets":[]}"""
        )
        assertEquals("1.0.0", withCode?.versionName)
        assertEquals(40000, withCode?.versionCode)
        val withoutCode = AppUpdateLogic.parseLatestRelease(
            """{"tag_name":"v1.0.0","assets":[]}"""
        )
        assertNull(withoutCode?.versionCode)
    }

    @Test
    fun codeComparisonOffersV1OverLocal285() {
        // The renumbering case: name sorts lower, code is higher.
        assertTrue(
            AppUpdateLogic.isNewerRelease(
                release("1.0.0", 40000), "2.85.0", 28500
            )
        )
        // Same / lower code is never an update, whatever the name.
        assertFalse(
            AppUpdateLogic.isNewerRelease(
                release("1.0.0", 40000), "1.0.0", 40000
            )
        )
        assertFalse(
            AppUpdateLogic.isNewerRelease(
                release("2.86.0", 28600), "1.0.0", 40000
            )
        )
        // Monotonic within the public 1.x line.
        assertTrue(
            AppUpdateLogic.isNewerRelease(
                release("1.0.1", 40001), "1.0.0", 40000
            )
        )
        assertTrue(
            AppUpdateLogic.isNewerRelease(
                release("1.2.3", 40203), "1.0.1", 40001
            )
        )
        // No code in the body: name comparison fallback (which is
        // why the workflow must always write the line).
        assertTrue(
            AppUpdateLogic.isNewerRelease(
                release("2.86.0", null), "2.85.0", 28500
            )
        )
        assertFalse(
            AppUpdateLogic.isNewerRelease(
                release("1.0.0", null), "2.85.0", 28500
            )
        )
    }

    @Test
    fun noticeRuleComparesCodesWhenPresent() {
        val v100 = release("1.0.0", 40000)
        // Announces over local 2.85.0 when never announced.
        assertTrue(
            AppUpdateLogic.shouldShowNotice(
                v100, "2.85.0", 28500, null, null
            )
        )
        // Same code already announced: never again.
        assertFalse(
            AppUpdateLogic.shouldShowNotice(
                v100, "2.85.0", 28500, "1.0.0", 40000
            )
        )
        // The next public release announces again.
        assertTrue(
            AppUpdateLogic.shouldShowNotice(
                release("1.0.1", 40001), "2.85.0", 28500,
                "1.0.0", 40000
            )
        )
        // Already installed: no notice.
        assertFalse(
            AppUpdateLogic.shouldShowNotice(
                v100, "1.0.0", 40000, null, null
            )
        )
        // Legacy notice without a code: same version suppresses,
        // a different-major code-carrying release still announces,
        // an older same-major release does not re-announce.
        assertFalse(
            AppUpdateLogic.shouldShowNotice(
                v100, "2.85.0", 28500, "1.0.0", null
            )
        )
        assertTrue(
            AppUpdateLogic.shouldShowNotice(
                v100, "2.85.0", 28500, "2.86.0", null
            )
        )
        assertFalse(
            AppUpdateLogic.shouldShowNotice(
                v100, "2.85.0", 28500, "1.1.0", null
            )
        )
        // No code on the release: the plain name rule applies.
        assertTrue(
            AppUpdateLogic.shouldShowNotice(
                release("2.86.0", null), "2.85.0", 28500, null, null
            )
        )
        assertFalse(
            AppUpdateLogic.shouldShowNotice(
                release("2.86.0", null), "2.85.0", 28500,
                "2.86.0", null
            )
        )
    }

    // ---- Unconfigured repository (until upload) ----

    @Test
    fun repositoryConstantIsTheSingleFillInPoint() {
        // Published 2026-12-18: the single fill-in point now
        // points at the real public repository.
        assertTrue(AppUpdateConfig.isConfigured)
        assertEquals("namaplay1", AppUpdateConfig.GITHUB_OWNER)
        assertEquals("NamaPlay", AppUpdateConfig.GITHUB_REPO)
        assertEquals(
            "https://api.github.com/repos/owner/repo/releases/latest",
            AppUpdateConfig.latestReleaseApiUrl("owner", "repo")
        )
    }
}
