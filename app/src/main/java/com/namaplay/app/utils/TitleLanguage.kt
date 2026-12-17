package com.namaplay.app.utils

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * Movie/series title language (Settings toggle, round 2).
 *
 * Persian titles are the provider's own titles, parsed from each item's
 * description ("نام پارسی:" line — see parseFaTitle). Nothing is translated
 * locally and nothing is invented: when Persian is on but an item has no
 * Persian title, its original (English) title is shown instead.
 */
object TitleLanguage {

    /** Plain helper for non-Compose code (player, notifications, etc.). */
    fun displayTitle(usePersian: Boolean, title: String, faTitle: String?): String =
        // Round 36 follow-up: a literal-"null" faTitle (JSON null through
        // optString, see isMeaningful) falls back to the original title,
        // and a literal-"null" original title falls back to "" — blank is
        // better than showing the word "null".
        if (usePersian) faTitle.takeIfMeaningful() ?: title.takeIfMeaningful() ?: ""
        else title.takeIfMeaningful() ?: ""

    /** Reads the current Settings choice; re-read on every recomposition. */
    @Composable
    fun usePersianTitles(): Boolean =
        StorageUtils.isPersianTitlesEnabled(LocalContext.current)

    /** Non-Compose convenience. */
    fun isPersianTitlesEnabled(context: Context): Boolean =
        StorageUtils.isPersianTitlesEnabled(context)
}
