package com.namaplay.app.utils

import com.namaplay.app.R

/**
 * Round 75, item 2b — Settings search.
 *
 * A hand-maintained index of every setting the Settings hub and its
 * sub-pages (Theme / Player+Subtitles / Font / Server / Followed
 * series) expose. Each entry carries its title/hint string resources
 * (resolved in the current UI language at search time) plus fa+en
 * keywords, so a setting is findable in either language whichever
 * language the UI is in («کش» finds Clear Cache in the English UI,
 * "cache" finds «پاک کردن کش» in the Persian UI).
 *
 * A result either scrolls to the setting's card on the Settings list
 * itself (FRONT, or ADVANCED — which auto-expands «پیشرفته» first)
 * or opens the sub-page that holds it. Sub-page entries open the
 * page; they do not scroll inside it (the pages are short and their
 * section titles are visible on entry) — that limit is stated in
 * the round report rather than faked.
 *
 * Matching/scoring and the Settings list order are pure functions
 * (SettingsSearchRound75Test); only the entry table references R.
 */

/** Where a search result takes the user. */
enum class SettingsDestination {
    /** A card on the front Settings list; scroll to [SettingsSearchEntry.itemKey]. */
    FRONT,

    /** A card inside «پیشرفته»/Advanced; expand it, then scroll. */
    ADVANCED,

    /** Theme sub-page. */
    THEME,

    /** Player & subtitles sub-page. */
    PLAYER,

    /** Font sub-page. */
    FONT,

    /** Server sub-page. */
    SERVER,

    /** Followed-series sub-page. */
    FOLLOWED
}

/** One searchable setting. */
data class SettingsSearchEntry(
    val id: String,
    val titleRes: Int,
    val hintRes: Int? = null,
    val destination: SettingsDestination,
    /** LazyColumn item key for FRONT/ADVANCED entries, else null. */
    val itemKey: String? = null,
    /** Extra fa+en search terms (synonyms), space separated. */
    val keywords: String = ""
)

object SettingsSearchIndex {

    /**
     * The LazyColumn item keys of the Settings list in composition
     * order (round 75 layout), so a search result can scroll to its
     * card by index. Phone-only cards (backup, followed series,
     * hide-bottom-bar, hide-system-bars) are absent on TV, exactly
     * as composed. Keep in sync with SettingsScreen.
     */
    fun itemOrder(isTv: Boolean, advancedExpanded: Boolean): List<String> {
        // Round 76, item 3: font + followed series are front-list
        // cards again; card personalisation lives in Advanced.
        val keys = mutableListOf(
            "settings-header",
            "settings-search",
            "settings-theme",
            "settings-player",
            "settings-font"
        )
        if (!isTv) keys += "settings-followed-series"
        if (!isTv) keys += "settings-backup"
        keys += "settings-advanced-header"
        if (advancedExpanded) {
            keys += "settings-server"
            keys += "settings-card-display"
            keys += "settings-episodes"
            keys += "settings-app-cache"
            keys += "settings-auto-cache-clear"
            keys += "settings-search-history"
            keys += "settings-title-language"
            if (!isTv) keys += "settings-hide-bottom-bar-on-scroll"
            // Round 77, item 2: scroll-to-top toggle, phone-only
            // like hide-bottom-bar (the button never shows on TV).
            if (!isTv) keys += "settings-hide-header-on-scroll"
            if (!isTv) keys += "settings-scroll-to-top"
            keys += "settings-bottom-bar-custom"
            keys += "settings-section-visibility"
            if (!isTv) keys += "settings-hide-system-bars"
            keys += "settings-app-lock"
            keys += "settings-hide-in-recents"
            keys += "settings-panic-button"
            keys += "settings-reset"
            keys += "settings-wipe-all-data"
            // Round 85, item 4: About card (version + update),
            // replacing the round-82 read-only version card.
            keys += "settings-about"
        }
        keys += "settings-bottom-space"
        return keys
    }

    /** Index of [itemKey] in the composed list, or -1 when absent. */
    fun itemIndex(itemKey: String, isTv: Boolean, advancedExpanded: Boolean): Int =
        itemOrder(isTv, advancedExpanded).indexOf(itemKey)

    /**
     * Normalises text for matching: lower-case, Arabic-script
     * variants folded to their Persian forms (ي/ك/ة/ؤ), diacritics
     * and tatweel dropped, ZWNJ treated as a space, Persian/Arabic
     * digits folded to Latin, whitespace collapsed. Applied to the
     * query and to every searched text alike.
     */
    fun normalize(raw: String): String {
        val out = StringBuilder(raw.length)
        for (ch in raw.lowercase()) {
            when (ch) {
                'ي', 'ى' -> out.append('ی')
                'ك' -> out.append('ک')
                'ة' -> out.append('ه')
                'ؤ' -> out.append('و')
                'إ', 'أ', 'آ' -> out.append('ا')
                '‌', ' ' -> out.append(' ')
                in 'ً'..'ٟ', 'ٰ', 'ـ' -> Unit // diacritics / tatweel
                in '۰'..'۹' -> out.append('0' + (ch - '۰'))
                in '٠'..'٩' -> out.append('0' + (ch - '٠'))
                else -> out.append(ch)
            }
        }
        return out.toString().replace(Regex("\\s+"), " ").trim()
    }

    /**
     * Entries matching [query], best first. Every query token must
     * appear in the entry's title, hint or keywords (AND matching,
     * so «رنگ پس‌زمینه» and "background color" both narrow). Score:
     * title-prefix > title-contains > hint/keyword, per token.
     * [resolve] turns a string resource into its current-language
     * text. A blank query matches nothing (the full list shows).
     */
    fun search(
        query: String,
        entries: List<SettingsSearchEntry> = ENTRIES,
        resolve: (Int) -> String
    ): List<SettingsSearchEntry> {
        val tokens = normalize(query).split(' ').filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()
        return entries.mapNotNull { entry ->
            val title = normalize(resolve(entry.titleRes))
            val hint = entry.hintRes?.let { normalize(resolve(it)) } ?: ""
            val keywords = normalize(entry.keywords)
            var score = 0
            for (token in tokens) {
                score += when {
                    title.startsWith(token) -> 4
                    title.contains(token) -> 3
                    hint.contains(token) -> 2
                    keywords.contains(token) -> 1
                    else -> return@mapNotNull null
                }
            }
            entry to score
        }.sortedByDescending { it.second }.map { it.first }
    }

    /** Every searchable setting (see class doc). */
    val ENTRIES: List<SettingsSearchEntry> = listOf(
        // ---- Front list ----
        SettingsSearchEntry(
            "language", R.string.change_language, null,
            SettingsDestination.FRONT, "settings-header",
            "زبان language فارسی english english persian"
        ),
        SettingsSearchEntry(
            "theme", R.string.theme_settings, null,
            SettingsDestination.FRONT, "settings-theme",
            "تم پوسته ظاهر رنگ theme appearance color colour style glass شیشه"
        ),
        SettingsSearchEntry(
            "player", R.string.video_player_settings, null,
            SettingsDestination.FRONT, "settings-player",
            "پخش‌کننده پخش زیرنویس player subtitle video ویدیو"
        ),
        SettingsSearchEntry(
            "font", R.string.font_settings, null,
            SettingsDestination.FRONT, "settings-font",
            "فونت قلم font typeface اندازه size"
        ),
        SettingsSearchEntry(
            "followed", R.string.followed_series_title, null,
            SettingsDestination.FRONT, "settings-followed-series",
            "دنبال‌شده اعلان قسمت جدید followed notification new episode"
        ),
        SettingsSearchEntry(
            "backup", R.string.backup_title, R.string.backup_description,
            SettingsDestination.FRONT, "settings-backup",
            "پشتیبان خروجی وارد کردن backup export import فایل رمز password خودکار automatic زمان‌بندی schedule"
        ),

        // ---- Advanced («پیشرفته») ----
        SettingsSearchEntry(
            "server", R.string.server_settings, null,
            SettingsDestination.ADVANCED, "settings-server",
            "سرور اتصال server connection"
        ),
        SettingsSearchEntry(
            "card-personalisation", R.string.card_personalisation_title,
            R.string.card_personalisation_hint,
            SettingsDestination.ADVANCED, "settings-card-display",
            "کارت پوستر شخصی‌سازی نمایش card poster display personalisation customization"
        ),
        SettingsSearchEntry(
            "card-country", R.string.card_country_title, R.string.card_country_hint,
            SettingsDestination.ADVANCED, "settings-card-display",
            "کشور پرچم country flag کارت"
        ),
        SettingsSearchEntry(
            "card-year", R.string.card_show_year_title, R.string.card_show_year_hint,
            SettingsDestination.ADVANCED, "settings-card-display",
            "سال year کارت"
        ),
        SettingsSearchEntry(
            "card-rating", R.string.card_show_rating_title, R.string.card_show_rating_hint,
            SettingsDestination.ADVANCED, "settings-card-display",
            "امتیاز ستاره rating star کارت"
        ),
        SettingsSearchEntry(
            "card-type", R.string.card_show_type_title, R.string.card_show_type_hint,
            SettingsDestination.ADVANCED, "settings-card-display",
            "نوع فیلم سریال type badge کارت movie series"
        ),
        SettingsSearchEntry(
            "card-details-flag", R.string.card_details_flag_title,
            R.string.card_details_flag_hint,
            SettingsDestination.ADVANCED, "settings-card-display",
            "پرچم جزئیات flag details کشور"
        ),
        SettingsSearchEntry(
            "card-channel-logo", R.string.card_channel_logo_title,
            R.string.card_channel_logo_hint,
            SettingsDestination.ADVANCED, "settings-card-display",
            "لوگو شبکه تلویزیون logo channel tv کارت"
        ),
        SettingsSearchEntry(
            "card-channel-name", R.string.card_channel_name_title,
            R.string.card_channel_name_hint,
            SettingsDestination.ADVANCED, "settings-card-display",
            "نام شبکه تلویزیون name channel tv کارت"
        ),
        SettingsSearchEntry(
            "card-channel-category", R.string.card_channel_category_title,
            R.string.card_channel_category_hint,
            SettingsDestination.ADVANCED, "settings-card-display",
            "دسته‌بندی گروه شبکه تلویزیون category group channel tv کارت"
        ),
        SettingsSearchEntry(
            "episodes-cache", R.string.episodes_cache, R.string.cache_clear_hint,
            SettingsDestination.ADVANCED, "settings-episodes",
            "قسمت دیده‌شده watched episodes پاک"
        ),
        SettingsSearchEntry(
            "app-cache", R.string.cache_clear_title, null,
            SettingsDestination.ADVANCED, "settings-app-cache",
            "کش حافظه cache storage فضا پاک"
        ),
        SettingsSearchEntry(
            "auto-cache", R.string.auto_cache_clear_title,
            R.string.auto_cache_clear_hint,
            SettingsDestination.ADVANCED, "settings-auto-cache-clear",
            "کش خودکار cache automatic حافظه"
        ),
        SettingsSearchEntry(
            "search-history", R.string.search_history, R.string.search_history_hint,
            SettingsDestination.ADVANCED, "settings-search-history",
            "تاریخچه جستجو history recent"
        ),
        SettingsSearchEntry(
            "title-language", R.string.titles_persian, R.string.titles_persian_hint,
            SettingsDestination.ADVANCED, "settings-title-language",
            "عنوان نام فارسی انگلیسی title persian english"
        ),
        SettingsSearchEntry(
            "hide-bottom-bar", R.string.hide_bottom_bar_on_scroll_title,
            R.string.hide_bottom_bar_on_scroll_hint,
            SettingsDestination.ADVANCED, "settings-hide-bottom-bar-on-scroll",
            "نوار پایین مخفی اسکرول bottom bar hide scroll"
        ),
        SettingsSearchEntry(
            "hide-header", R.string.hide_header_on_scroll_title,
            R.string.hide_header_on_scroll_hint,
            SettingsDestination.ADVANCED, "settings-hide-header-on-scroll",
            "هدر مخفی اسکرول header hide scroll"
        ),
        SettingsSearchEntry(
            "scroll-to-top", R.string.scroll_to_top_title,
            R.string.scroll_to_top_hint,
            SettingsDestination.ADVANCED, "settings-scroll-to-top",
            "بازگشت بالا دکمه اسکرول scroll top button up"
        ),
        SettingsSearchEntry(
            "bottom-bar", R.string.bottom_bar_custom_title, null,
            SettingsDestination.ADVANCED, "settings-bottom-bar-custom",
            "نوار پایین برچسب شکل ارتفاع پهنا bottom bar label shape height width"
        ),
        SettingsSearchEntry(
            "section-visibility", R.string.section_display_title,
            R.string.section_display_hint,
            SettingsDestination.ADVANCED, "settings-section-visibility",
            "نمایش بخش مشابه چرخ‌وفلک دسته‌بندی section similar carousel categories"
        ),
        SettingsSearchEntry(
            "hide-system-bars", R.string.hide_system_bars_title,
            R.string.hide_system_bars_hint,
            SettingsDestination.ADVANCED, "settings-hide-system-bars",
            "نوار وضعیت ناوبری مخفی تمام‌صفحه status navigation bar hide fullscreen"
        ),
        SettingsSearchEntry(
            "app-lock", R.string.app_lock_title, R.string.app_lock_hint,
            SettingsDestination.ADVANCED, "settings-app-lock",
            "قفل اثر انگشت چهره رمز lock fingerprint face pin امنیت"
        ),
        SettingsSearchEntry(
            "hide-recents", R.string.hide_in_recents_title,
            R.string.hide_in_recents_hint,
            SettingsDestination.ADVANCED, "settings-hide-in-recents",
            "برنامه‌های اخیر اسکرین‌شات حریم recents screenshot privacy"
        ),
        SettingsSearchEntry(
            "panic", R.string.panic_button_title, R.string.panic_button_hint,
            SettingsDestination.ADVANCED, "settings-panic-button",
            "خروج سریع دکمه panic quick exit"
        ),
        SettingsSearchEntry(
            "reset", R.string.reset_defaults, R.string.reset_defaults_hint,
            SettingsDestination.ADVANCED, "settings-reset",
            "بازنشانی پیش‌فرض reset defaults"
        ),
        SettingsSearchEntry(
            "wipe", R.string.wipe_all_data, R.string.wipe_all_data_hint,
            SettingsDestination.ADVANCED, "settings-wipe-all-data",
            "پاک کردن همه داده حذف erase delete all data"
        ),
        SettingsSearchEntry(
            "about", R.string.settings_about_title,
            R.string.settings_about_summary,
            SettingsDestination.ADVANCED, "settings-about",
            "درباره نسخه برنامه ورژن به‌روزرسانی آپدیت گیت‌هاب about version app update github"
        ),
        SettingsSearchEntry(
            "version", R.string.settings_version_title, null,
            SettingsDestination.ADVANCED, "settings-about",
            "نسخه برنامه ورژن version app about درباره"
        ),
        SettingsSearchEntry(
            "update", R.string.update_check_button, null,
            SettingsDestination.ADVANCED, "settings-about",
            "به‌روزرسانی آپدیت دانلود نصب گیت‌هاب update download install github release"
        ),

        // ---- Theme sub-page ----
        SettingsSearchEntry(
            "theme-mode", R.string.theme_mode, null,
            SettingsDestination.THEME, null,
            "روشن تاریک سیستم light dark system حالت"
        ),
        SettingsSearchEntry(
            "theme-style", R.string.theme_style, null,
            SettingsDestination.THEME, null,
            "سبک شیشه نئون style glass neon پیش‌فرض"
        ),
        SettingsSearchEntry(
            "primary-color", R.string.primary_color, null,
            SettingsDestination.THEME, null,
            "رنگ اصلی primary color"
        ),
        SettingsSearchEntry(
            "secondary-color", R.string.secondary_color, null,
            SettingsDestination.THEME, null,
            "رنگ دوم درخشش secondary accent glow color"
        ),
        SettingsSearchEntry(
            "background-color", R.string.background_color, null,
            SettingsDestination.THEME, null,
            "رنگ پس‌زمینه background color"
        ),
        SettingsSearchEntry(
            "surface-color", R.string.surface_color, null,
            SettingsDestination.THEME, null,
            "رنگ کارت دکمه surface card button color"
        ),
        SettingsSearchEntry(
            "custom-background", R.string.custom_background_title,
            R.string.custom_background_hint,
            SettingsDestination.THEME, null,
            "تصویر عکس پس‌زمینه گالری والپیپر image photo background wallpaper gallery"
        ),

        // ---- Player & subtitles sub-page ----
        SettingsSearchEntry(
            "seek", R.string.seek_time, null,
            SettingsDestination.PLAYER, null,
            "جلو عقب ثانیه seek seconds پرش"
        ),
        SettingsSearchEntry(
            "subtitle", R.string.subtitle_settings, null,
            SettingsDestination.PLAYER, null,
            "زیرنویس subtitle"
        ),
        SettingsSearchEntry(
            "subtitle-size", R.string.subtitle_text_size, R.string.subtitle_size_hint,
            SettingsDestination.PLAYER, null,
            "اندازه زیرنویس size subtitle"
        ),
        SettingsSearchEntry(
            "subtitle-color", R.string.subtitle_text_color, null,
            SettingsDestination.PLAYER, null,
            "رنگ متن زیرنویس color subtitle text"
        ),
        SettingsSearchEntry(
            "subtitle-background", R.string.subtitle_background_color, null,
            SettingsDestination.PLAYER, null,
            "رنگ پس‌زمینه زیرنویس background subtitle"
        ),
        SettingsSearchEntry(
            "subtitle-outline", R.string.subtitle_outline_color, null,
            SettingsDestination.PLAYER, null,
            "حاشیه دورخط زیرنویس outline subtitle ضخامت thickness"
        ),
        SettingsSearchEntry(
            "subtitle-position", R.string.subtitle_vertical_offset, null,
            SettingsDestination.PLAYER, null,
            "جایگاه ارتفاع زیرنویس position vertical subtitle"
        ),
        SettingsSearchEntry(
            "subtitle-font", R.string.subtitle_font, null,
            SettingsDestination.PLAYER, null,
            "فونت زیرنویس font subtitle"
        ),
        SettingsSearchEntry(
            "buffer", R.string.buffer_preset_section, R.string.buffer_preset_hint,
            SettingsDestination.PLAYER, null,
            "بافر شبکه اینترنت buffer network سرعت"
        ),
        SettingsSearchEntry(
            "progress-color", R.string.progress_color, null,
            SettingsDestination.PLAYER, null,
            "رنگ نوار پیشرفت progress bar color"
        ),

        // ---- Font sub-page ----
        SettingsSearchEntry(
            "font-choice", R.string.font_settings, null,
            SettingsDestination.FONT, null,
            "فونت وزیرمتن صمیم شبنم ساحل گندم font vazirmatn"
        ),
        SettingsSearchEntry(
            "font-size", R.string.font_size_section, null,
            SettingsDestination.FONT, null,
            "اندازه فونت متن font size text"
        ),
        SettingsSearchEntry(
            "font-color", R.string.font_color, R.string.font_color_desc,
            SettingsDestination.FONT, null,
            "رنگ فونت متن font color text"
        ),

        // ---- Server sub-page ----
        SettingsSearchEntry(
            "server-choice", R.string.server_choice, null,
            SettingsDestination.SERVER, null,
            "انتخاب سرور choose server"
        ),
        SettingsSearchEntry(
            "server-auto", R.string.server_auto, R.string.server_auto_hint,
            SettingsDestination.SERVER, null,
            "سرور خودکار automatic server"
        ),
        SettingsSearchEntry(
            "server-timeout", R.string.server_timeout, R.string.server_timeout_hint,
            SettingsDestination.SERVER, null,
            "مهلت اتصال timeout connection"
        ),
        SettingsSearchEntry(
            "server-test", R.string.server_test_connection, null,
            SettingsDestination.SERVER, null,
            "آزمایش تست اتصال test connection"
        ),

        // ---- Followed sub-page ----
        SettingsSearchEntry(
            "followed-list", R.string.followed_series_title,
            R.string.followed_series_hint,
            SettingsDestination.FOLLOWED, null,
            "دنبال‌شده اعلان قسمت جدید followed notification"
        )
    )
}
