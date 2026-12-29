package com.namaplay.app.utils

import com.namaplay.app.BuildConfig

/**
 * Round 112 — the one place the app names itself to servers.
 *
 * Two call sites still sent `NamaPlay/2.56.0` long after the
 * public renumbering, and the download engine sent a bare
 * `NamaPlay` with no version at all. Every User-Agent now derives
 * from [BuildConfig.VERSION_NAME], so a release can never ship a
 * stale version token again. (The Wikia logo host keeps its proven
 * exact `NamaPlay (Android)` UA in ChannelLogo — that one is a
 * host-specific workaround, not a version claim.)
 */
val appUserAgent: String
    get() = "NamaPlay/${BuildConfig.VERSION_NAME}"

/** Browser-like UA with the app token appended (image/download hosts). */
val browserAppUserAgent: String
    get() = "Mozilla/5.0 (Linux; Android 10; Mobile) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36 $appUserAgent"

/**
 * Descriptive UA for cast/crew photo hosts (round 138):
 * Wikimedia requires a UA naming the app with a contact/info
 * URL and 403s generic ones; TVMaze accepts the same header
 * (the PersonPhoto fetch already sends this shape). Derived
 * from the real version like every other UA here.
 */
val descriptiveAppUserAgent: String
    get() = "$appUserAgent (Android; https://github.com/namaplay/NamaPlay)"
