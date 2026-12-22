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

    /**
     * Round 94 (item 2) — a stored faTitle only counts as the Persian
     * title when it actually carries Persian/Arabic script. Records
     * saved by older parsers can hold the Latin original duplicated
     * under the نام پارسی label ("نام پارسی: Breeder" before the real
     * line); showing that with the Persian-titles option ON is an
     * English leak, and it also hid a genuinely Persian [title]
     * (Iranian titles) behind the Latin duplicate. Such a value is
     * treated as absent here; the storage layer re-derives the real
     * Persian name from the description (see resolvedFaTitle).
     */
    fun isPersianTitle(faTitle: String?): Boolean =
        faTitle.isMeaningful() && faTitle!!.any {
            it in '\u0600'..'\u06FF' || it in '\uFB50'..'\uFDFF' ||
                it in '\uFE70'..'\uFEFF'
        }

    /** Plain helper for non-Compose code (player, notifications, etc.). */
    fun displayTitle(usePersian: Boolean, title: String, faTitle: String?): String =
        // Round 36 follow-up: a literal-"null" faTitle (JSON null through
        // optString, see isMeaningful) falls back to the original title,
        // and a literal-"null" original title falls back to "" — blank is
        // better than showing the word "null".
        if (usePersian) faTitle.takeIf { isPersianTitle(it) }
            ?: title.takeIfMeaningful() ?: ""
        else title.takeIfMeaningful() ?: ""

    /** Reads the current Settings choice; re-read on every recomposition. */
    @Composable
    fun usePersianTitles(): Boolean =
        StorageUtils.isPersianTitlesEnabled(LocalContext.current)

    /** Non-Compose convenience. */
    fun isPersianTitlesEnabled(context: Context): Boolean =
        StorageUtils.isPersianTitlesEnabled(context)
}
