package com.namaplay.app.utils

/**
 * External download managers offered beside ADM in the download
 * options dialog (round 127, item 2). Like ADM, both are always
 * shown; tapping one that is not installed shows the same
 * app_not_installed toast ADM shows (package visibility for the
 * installed check is declared in the manifest <queries>).
 *
 * Intent shapes: Gopeed takes a plain ACTION_VIEW on the URL in its
 * own package; AB Download Manager takes ACTION_SEND text/plain
 * with the URL as EXTRA_TEXT in its package.
 */
enum class ExternalDownloadManager(
    val displayName: String,
    val packages: List<String>,
    val sendAsText: Boolean
) {
    GOPEED("Gopeed", listOf("com.gopeed.gopeed"), sendAsText = false),
    AB_DOWNLOAD_MANAGER(
        "AB Download Manager",
        listOf("com.abdownloadmanager"),
        sendAsText = true
    )
}

/** A pure description of the intent to fire, so it is unit-testable
 *  without Android. Exactly one of [dataUri] / [extraText] is set. */
data class ExternalDownloadIntentSpec(
    val action: String,
    val packageName: String,
    val dataUri: String?,
    val mimeType: String?,
    val extraText: String?
)

object ExternalDownloadManagers {
    const val ACTION_VIEW = "android.intent.action.VIEW"
    const val ACTION_SEND = "android.intent.action.SEND"

    /** Every manager, in menu order — always shown, like ADM. */
    fun offered(): List<ExternalDownloadManager> =
        ExternalDownloadManager.entries.toList()

    /** First installed package of [manager], or null. */
    fun installedPackage(
        manager: ExternalDownloadManager,
        isInstalled: (String) -> Boolean
    ): String? = manager.packages.firstOrNull(isInstalled)

    /**
     * Intent for handing [url] to [manager]'s [packageName], or null
     * when the URL is not http(s) — catalogue data must never fire
     * file://, intent:// or other schemes at another app (the same
     * rule DownloadUtils applies to every outbound VIEW intent).
     */
    fun intentSpec(
        manager: ExternalDownloadManager,
        packageName: String,
        url: String
    ): ExternalDownloadIntentSpec? {
        val trimmed = url.trim()
        val scheme = trimmed.substringBefore("://", "")
            .lowercase()
            .takeIf { trimmed.contains("://") }
        if (scheme != "http" && scheme != "https") return null
        return if (manager.sendAsText) {
            ExternalDownloadIntentSpec(
                action = ACTION_SEND,
                packageName = packageName,
                dataUri = null,
                mimeType = "text/plain",
                extraText = trimmed
            )
        } else {
            ExternalDownloadIntentSpec(
                action = ACTION_VIEW,
                packageName = packageName,
                dataUri = trimmed,
                mimeType = null,
                extraText = null
            )
        }
    }
}
