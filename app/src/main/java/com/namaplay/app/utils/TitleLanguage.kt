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

    /**
     * The chosen title exactly as the provider wrote it — for
     * storage (a download's stored title), the clipboard and
     * anything that must match/search the original text. Never
     * digit-localised: «شکار 2012» stays «شکار 2012» here.
     */
    fun rawTitle(usePersian: Boolean, title: String, faTitle: String?): String =
        // Round 36 follow-up: a literal-"null" faTitle (JSON null through
        // optString, see isMeaningful) falls back to the original title,
        // and a literal-"null" original title falls back to "" — blank is
        // better than showing the word "null".
        if (usePersian) faTitle.takeIf { isPersianTitle(it) }
            ?: title.takeIfMeaningful() ?: ""
        else title.takeIfMeaningful() ?: ""

    /**
     * Plain helper for non-Compose code (player, notifications, etc.).
     *
     * Display form of [rawTitle]: a Persian-script title renders
     * its digits in Persian («شب خشونت آمیز 2» -> «شب خشونت آمیز ۲»,
     * «حافظه 2000» -> «حافظه ۲۰۰۰», «شکار 2012» -> «شکار ۲۰۱۲» —
     * the header/cards used to keep Latin digits while the
     * نام پارسی description row already showed ۲۰۱۲), on every
     * surface that resolves through here (cards, list rows,
     * details, search, bookmarks, history, carousel, player,
     * dialogs, notifications). A Latin original title is shown
     * untouched ("1917" stays "1917"), whether it is the chosen
     * title or the no-Persian-title fallback. See
     * [localizeTitleDigits].
     */
    fun displayTitle(usePersian: Boolean, title: String, faTitle: String?): String =
        rawTitle(usePersian, title, faTitle).localizeTitleDigits()

    /** Reads the current Settings choice; re-read on every recomposition. */
    @Composable
    fun usePersianTitles(): Boolean =
        StorageUtils.isPersianTitlesEnabled(LocalContext.current)

    /** Non-Compose convenience. */
    fun isPersianTitlesEnabled(context: Context): Boolean =
        StorageUtils.isPersianTitlesEnabled(context)
}
