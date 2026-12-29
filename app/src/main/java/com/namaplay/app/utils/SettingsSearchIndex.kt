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
 * (SettingsSearchTest); only the entry table references R.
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
    fun itemOrder(
        isTv: Boolean,
        advancedExpanded: Boolean,
        // Round 105 (Worker B): the user's long-press drag order
        // of the front cards and the Advanced cards. Defaults are
        // the pre-round-105 composition order, so existing calls
        // (and a fresh install) are unchanged; SettingsScreen
        // passes the live orders so a search result still scrolls
        // to its card wherever the user moved it.
        mainOrder: List<String> =
            SettingsSectionOrderLogic.DEFAULT_MAIN_ORDER,
        advancedOrder: List<String> =
            SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER
    ): List<String> {
        // Round 76, item 3: font + followed series are front-list
        // cards again; card personalisation lives in Advanced.
        // Phone-only cards are absent on TV, exactly as composed
        // (SettingsSectionOrderLogic.visibleOrder gates them).
        val keys = mutableListOf(
            "settings-header",
            "settings-search"
        )
        keys += SettingsSectionOrderLogic.visibleOrder(
            mainOrder, SettingsSectionOrderLogic.Group.MAIN, isTv
        ).map { SettingsSectionOrderLogic.itemKey(it) }
        keys += "settings-advanced-header"
        if (advancedExpanded) {
            keys += SettingsSectionOrderLogic.visibleOrder(
                advancedOrder,
                SettingsSectionOrderLogic.Group.ADVANCED,
                isTv
            ).map { SettingsSectionOrderLogic.itemKey(it) }
        }
        keys += "settings-bottom-space"
        return keys
    }

    /** Index of [itemKey] in the composed list, or -1 when absent. */
    fun itemIndex(
        itemKey: String,
        isTv: Boolean,
        advancedExpanded: Boolean,
        mainOrder: List<String> =
            SettingsSectionOrderLogic.DEFAULT_MAIN_ORDER,
        advancedOrder: List<String> =
            SettingsSectionOrderLogic.DEFAULT_ADVANCED_ORDER
    ): Int = itemOrder(
        isTv, advancedExpanded, mainOrder, advancedOrder
    ).indexOf(itemKey)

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
            "instant-search", R.string.instant_search, R.string.instant_search_hint,
            SettingsDestination.ADVANCED, "settings-search-history",
            "جستجوی هم‌زمان جستجو تایپ اینتر instant search typing enter submit live"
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
            "haptic-feedback", R.string.haptic_feedback_title,
            R.string.haptic_feedback_hint,
            SettingsDestination.ADVANCED, "settings-haptic-feedback",
            "بازخورد لمسی لرزش ویبره haptic feedback vibration vibrate touch"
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
            "downloads", R.string.settings_downloads_title,
            R.string.settings_downloads_summary,
            SettingsDestination.ADVANCED, "settings-downloads",
            "بارگیری دانلود پوشه وای‌فای هم‌زمان اتصال سرعت اعلان ادامه خودکار حذف downloads folder wifi concurrent connections speed notifications auto resume delete"
        ),
        SettingsSearchEntry(
            "downloads-folder", R.string.settings_downloads_folder_title,
            R.string.settings_downloads_folder_hint,
            SettingsDestination.ADVANCED, "settings-downloads",
            "پوشه بارگیری دانلود مسیر ذخیره folder path destination save"
        ),
        SettingsSearchEntry(
            "downloads-concurrent",
            R.string.settings_downloads_concurrent_title,
            R.string.settings_downloads_concurrent_hint,
            SettingsDestination.ADVANCED, "settings-downloads",
            "هم‌زمان تعداد بارگیری دانلود concurrent simultaneous limit"
        ),
        SettingsSearchEntry(
            "downloads-connections",
            R.string.settings_downloads_connections_title,
            R.string.settings_downloads_connections_hint,
            SettingsDestination.ADVANCED, "settings-downloads",
            "اتصال سرعت بارگیری دانلود تکه‌ای چنداتصاله connections speed segmented parallel range"
        ),
        SettingsSearchEntry(
            "downloads-wifi", R.string.settings_downloads_wifi_title,
            R.string.settings_downloads_wifi_hint,
            SettingsDestination.ADVANCED, "settings-downloads",
            "فقط وای‌فای اینترنت همراه wifi only mobile data"
        ),
        SettingsSearchEntry(
            "downloads-notifications",
            R.string.settings_downloads_notifications_title,
            R.string.settings_downloads_notifications_hint,
            SettingsDestination.ADVANCED, "settings-downloads",
            "اعلان بارگیری دانلود پیشرفت پایان notifications progress finished"
        ),
        SettingsSearchEntry(
            "downloads-auto-resume",
            R.string.settings_downloads_auto_resume_title,
            R.string.settings_downloads_auto_resume_hint,
            SettingsDestination.ADVANCED, "settings-downloads",
            "ادامه خودکار شبکه باز شدن auto resume network launch"
        ),
        SettingsSearchEntry(
            "downloads-confirm-delete",
            R.string.settings_downloads_confirm_delete_title,
            R.string.settings_downloads_confirm_delete_hint,
            SettingsDestination.ADVANCED, "settings-downloads",
            "تأیید حذف بارگیری دانلود confirm delete"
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
            "بازنشانی پیش‌فرض تم فونت پخش‌کننده سرور reset defaults theme font player server"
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
            "autoplay-next", R.string.autoplay_next_episode,
            R.string.autoplay_next_episode_desc,
            SettingsDestination.PLAYER, null,
            "پخش خودکار قسمت بعدی autoplay next episode"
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
        // Round 113, item 5: panel settings mirrored into app
        // Player settings are searchable like the rest.
        SettingsSearchEntry(
            "quick-seek", R.string.player_quick_seek,
            R.string.player_quick_seek_desc,
            SettingsDestination.PLAYER, null,
            "پرش سریع دوبار ضربه quick seek double tap"
        ),
        SettingsSearchEntry(
            "resume-last-position", R.string.resume_from_last_position,
            R.string.resume_from_last_position_desc,
            SettingsDestination.PLAYER, null,
            "ادامه از آخرین موقعیت ادامه تماشا از اول شروع resume last position continue"
        ),
        SettingsSearchEntry(
            "quick-seek-icons", R.string.player_quick_seek_icons,
            R.string.player_quick_seek_icons_desc,
            SettingsDestination.PLAYER, null,
            "نمایش آیکون‌های جلو و عقب سریع آیکون عقب جلو quick seek icons back forward"
        ),
        SettingsSearchEntry(
            "controls-opacity", R.string.player_controls_opacity, null,
            SettingsDestination.PLAYER, null,
            "شفافیت کنترل‌ها opacity controls"
        ),
        SettingsSearchEntry(
            "long-press-speed", R.string.player_long_press_speed, null,
            SettingsDestination.PLAYER, null,
            "سرعت نگه داشتن long press speed"
        ),
        SettingsSearchEntry(
            "subtitle-rise", R.string.player_subtitle_rise,
            R.string.player_subtitle_rise_desc,
            SettingsDestination.PLAYER, null,
            "بالا آمدن زیرنویس subtitle rise controls"
        ),
        SettingsSearchEntry(
            "pip-lock", R.string.player_pip_lock,
            R.string.player_pip_lock_desc,
            SettingsDestination.PLAYER, null,
            "قفل تصویر در تصویر pip picture in picture lock"
        ),
        SettingsSearchEntry(
            "volume-boost", R.string.player_volume_boost, null,
            SettingsDestination.PLAYER, null,
            "تقویت صدا volume boost loudness"
        ),
        SettingsSearchEntry(
            "night-mode", R.string.player_night_mode,
            R.string.player_night_mode_desc,
            SettingsDestination.PLAYER, null,
            "حالت شب صدا night mode audio"
        ),
        SettingsSearchEntry(
            "subtitle-preset", R.string.player_subtitle_preset, null,
            SettingsDestination.PLAYER, null,
            "ظاهر زیرنویس subtitle look preset classic cinema"
        ),
        SettingsSearchEntry(
            "subtitle-delay", R.string.player_subtitle_delay,
            R.string.player_subtitle_delay_hint,
            SettingsDestination.PLAYER, null,
            "تأخیر همگام‌سازی زیرنویس subtitle delay sync"
        ),
        SettingsSearchEntry(
            "subtitle-encoding", R.string.player_subtitle_encoding, null,
            SettingsDestination.PLAYER, null,
            "رمزگذاری زیرنویس encoding windows-1256 utf-8"
        ),
        SettingsSearchEntry(
            "subtitle-lock", R.string.player_subtitle_lock,
            R.string.player_subtitle_lock_desc,
            SettingsDestination.PLAYER, null,
            "قفل زیرنویس subtitle lock"
        ),
        SettingsSearchEntry(
            "player-quality-cap", R.string.player_quality_cap,
            R.string.player_quality_cap_hint,
            SettingsDestination.PLAYER, null,
            "سقف کیفیت تطبیقی حداکثر رزولوشن پخش زنده adaptive quality cap maximum resolution live 480 720 1080 2160"
        ),
        SettingsSearchEntry(
            "player-audio-delay", R.string.player_audio_delay,
            R.string.player_audio_delay_hint,
            SettingsDestination.PLAYER, null,
            "تأخیر صدا همگام‌سازی جلو عقب audio delay sync lip"
        ),
        SettingsSearchEntry(
            "player-decoder", R.string.player_decoder,
            R.string.player_decoder_hint,
            SettingsDestination.PLAYER, null,
            "رمزگشایی ویدیو سخت‌افزاری نرم‌افزاری تصویر خراب decoder decoding hardware software garbled"
        ),
        SettingsSearchEntry(
            "player-repeat-one", R.string.player_repeat_one,
            R.string.player_repeat_one_hint,
            SettingsDestination.PLAYER, null,
            "تکرار ویدیو پخش دوباره loop repeat one replay"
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
