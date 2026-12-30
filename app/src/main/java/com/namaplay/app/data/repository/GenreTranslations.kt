package com.namaplay.app.data.repository

import com.namaplay.app.utils.cachedRegex

import com.namaplay.app.data.model.Genre
import com.namaplay.app.utils.localizeDigits

/**
 * Static Persian -> English translations for the genre list returned by the
 * catalogue API (`/api/genre/all`, base https://server-hi-speed-iran.info).
 *
 * The API returns genre objects with only `{id, title}` and every title is
 * Persian-only — there is no English field (verified live 2026-12-07:
 * 50 genres, see [FA_TO_EN]). Jason asked for the translation to happen
 * in the app, so this map is the single source of truth for it.
 *
 * Translation is display-only: filtering always uses the original Persian
 * title / genre id, so nothing here may change a genre's identity.
 *
 * Rules:
 * - In EN locale the English name is shown; in FA locale the original
 *   Persian title is shown with Latin digits localised to Persian digits
 *   (round 13, display-time only via [localizeDigits]).
 * - Any title not in the map falls back to the original Persian title
 *   (never blank, never a guess).
 * - Years / numbers are kept as-is.
 * - Lookup is tolerant of ZWNJ / spacing differences between the
 *   `/api/genre/all` list and the genre objects embedded in movie/series
 *   payloads (e.g. "سریال‌های برتر" vs "سریال های برتر"): keys are matched
 *   after normalising ZWNJ and collapsing whitespace.
 * - Generic patterns cover future years so a new "اسکار 2027" or
 *   "گلدن گلوب 2026" maps without a code change.
 */
object GenreTranslations {

    /** Full genre list as returned live by /api/genre/all on 2026-12-07 (50). */
    private val FA_TO_EN: Map<String, String> = mapOf(
        // --- Core genres ---
        "اکشن" to "Action",
        // Round 59, item 12 — displayed as «انیمیشن و انیمه» /
        // "Animation & Anime" (see FA_DISPLAY_OVERRIDES); the key
        // stays the API's own title so lookup/filtering are unchanged.
        "انیمیشن + انیمه" to "Animation & Anime",
        "ترسناک" to "Horror",
        "جنگی" to "War",
        "خانوادگی" to "Family",
        "ماجراجویی" to "Adventure",
        "کمدی" to "Comedy",
        "جنایی" to "Crime",
        "معمایی" to "Mystery",
        "درام" to "Drama",
        "زندگی نامه" to "Biography",
        "ورزشی" to "Sports",
        "علمی تخیلی" to "Sci-Fi",
        "فانتزی" to "Fantasy",
        "هیجان انگیز" to "Thriller",
        "کلاسیک" to "Classic",
        "تاریخی" to "Historical",
        "وسترن" to "Western",
        "موزیک" to "Music",
        "عاشقانه" to "Romance",
        "مستند" to "Documentary",
        "رئالیتی شو" to "Reality Show",
        "مسابقات ورزشی" to "Sports Competitions",
        // --- Language / origin ---
        "کره ای" to "Korean",
        "ترکی" to "Turkish",
        "هندی" to "Indian",
        "چینی" to "Chinese",
        "ژاپنی" to "Japanese",
        // Round 85, item 1: «چینی ژاپنی» (id 37) removed from the
        // UI entirely at Jason's explicit request — its display
        // entry is gone with the chip/picker/icon (see
        // HIDDEN_GENRE_IDS). «چینی» and «ژاپنی» stay.
        "آموزش زبان انگلیسی" to "English Language Learning",
        "زیر نویس انگلیسی" to "English Subtitles",
        // --- Curated collections ---
        "سریال های برتر" to "Top Series",
        // Round 78, item 5 — shown as «تازه‌های منتخب» / "Fresh
        // Picks" (see FA_DISPLAY_OVERRIDES); the key stays the
        // API's own title (id 16) so lookup/filtering are unchanged.
        "تازه های باحال" to "Fresh Picks",
        "پیشنهاد سردبیر" to "Editor's Picks",
        "سریال های بروز شده" to "Updated Series",
        "بهترین ها در 5 ماه گذشته" to "Best of the Last 5 Months",
        "بیشترین دانلود ها" to "Most Downloaded",
        "محبوب ترین ها" to "Most Popular",
        "پیشنهادی هفته" to "Pick of the Week",
        "250 برتر تاریخ" to "Top 250 of All Time",
        "آخر الزمانی" to "Post-Apocalyptic",
        "پخش زنده" to "Live Broadcast",
        "صوتی" to "Audio",
        // --- Awards (explicit entries; the regex patterns below cover future years) ---
        "اسکار 2021" to "Oscar 2021",
        "اسکار 2023" to "Oscar 2023",
        "اسکار 2024" to "Oscar 2024",
        "اسکار 2025" to "Oscar 2025",
        "اسکار 2026" to "Oscar 2026",
        "گلدن گلوب 2024" to "Golden Globe 2024",
        "گلدن گلوب 2025" to "Golden Globe 2025"
    )

    /** Normalised (ZWNJ/whitespace-insensitive) view of [FA_TO_EN]. */
    private val FA_TO_EN_NORMALIZED: Map<String, String> by lazy {
        FA_TO_EN.entries.associate { (fa, en) -> normalize(fa) to en }
    }

    /**
     * Persian display overrides: API titles whose wording Jason
     * asked to show differently in FA («انیمیشن + انیمه» ->
     * «انیمیشن و انیمه», round 59 item 12; «تازه های باحال» ->
     * «تازه‌های منتخب», round 78 item 5). Display-side only, applied in
     * [displayGenre]: the stored/API title and the genre id are never
     * changed, so filter matching by id (and by original title) is
     * untouched. Keys are the API titles exactly as [FA_TO_EN] keys.
     */
    private val FA_DISPLAY_OVERRIDES: Map<String, String> = mapOf(
        "انیمیشن + انیمه" to "انیمیشن و انیمه",
        // Round 78, item 5: collection id 16. The API title/id are
        // untouched; every display surface goes through
        // displayGenre, and translateGenre accepts the new wording
        // as an alias, so search finds it under either name.
        "تازه های باحال" to "تازه‌های منتخب",
        // Round 81, item 6 — spelling census: the API titles below
        // carry spacing/wording errors («زندگی نامه» for
        // «زندگی‌نامه», «بروز شده» — بروز means "appearance", the
        // word for updated is به‌روز). Display-side only, same as
        // the two entries above: keys stay the API titles exactly,
        // so filtering/search by id and original title are
        // untouched, and translateGenre accepts the corrected
        // wording as an alias.
        "زندگی نامه" to "زندگی‌نامه",
        "علمی تخیلی" to "علمی‌تخیلی",
        "هیجان انگیز" to "هیجان‌انگیز",
        "رئالیتی شو" to "رئالیتی‌شو",
        "کره ای" to "کره‌ای",
        "زیر نویس انگلیسی" to "زیرنویس انگلیسی",
        "سریال های برتر" to "سریال‌های برتر",
        "سریال های بروز شده" to "سریال‌های به‌روز شده",
        "بهترین ها در 5 ماه گذشته" to "بهترین‌ها در 5 ماه گذشته",
        "بیشترین دانلود ها" to "بیشترین دانلودها",
        "محبوب ترین ها" to "محبوب‌ترین‌ها",
        "آخر الزمانی" to "آخرالزمانی"
    )

    /** Normalised view of [FA_DISPLAY_OVERRIDES]. */
    private val FA_DISPLAY_OVERRIDES_NORMALIZED: Map<String, String> by lazy {
        FA_DISPLAY_OVERRIDES.entries.associate { (fa, shown) -> normalize(fa) to shown }
    }

    /** "اسکار YYYY" -> "Oscar YYYY" (any year). */
    private val OSCAR_PATTERN = cachedRegex("^اسکار\\s+(\\d{4})$")

    /** "گلدن گلوب YYYY" -> "Golden Globe YYYY" (any year). */
    private val GOLDEN_GLOBE_PATTERN = cachedRegex("^گلدن گلوب\\s+(\\d{4})$")

    /** "N برتر تاریخ" -> "Top N of All Time" (any N). */
    private val TOP_N_PATTERN = cachedRegex("^(\\d+)\\s+برتر تاریخ$")

    /** "بهترین ها در N ماه گذشته" -> "Best of the Last N Months" (any N). */
    private val BEST_LAST_MONTHS_PATTERN = cachedRegex("^بهترین ها در\\s+(\\d+)\\s+ماه گذشته$")

    /** Number of genres covered by the static map. */
    val size: Int get() = FA_TO_EN.size

    /**
     * Round 12 — genre ids that are countries/languages, not genres, and
     * are REMOVED from the All Genres picker (the country filter replaces
     * the country ones): 36 کره ای (Korean), 35 ترکی (Turkish),
     * 38 هندی (Indian), 37 چینی ژاپنی (Chinese & Japanese), 57 چینی
     * (Chinese), 58 ژاپنی (Japanese), 47 آموزش زبان انگلیسی (English
     * Language Learning), 52 زیر نویس انگلیسی (English Subtitles).
     * 42 real genres remain. This is display-time filtering only — the
     * translation map entries above are kept, and filtering by one of
     * these ids (e.g. a genre chip on a details page) still works.
     */
    val REMOVED_GENRE_IDS: Set<Int> = setOf(35, 36, 37, 38, 47, 52, 57, 58)

    /**
     * Round 85, item 1 — genre removed from the UI ENTIRELY at
     * Jason's explicit request: 37 «چینی ژاپنی». Unlike the
     * round-12 picker exclusion above (those rows still show as
     * details chips and still filter), this one is nowhere shown
     * or selectable: no details chip, no picker row, no picker
     * search hit, no icon, no display-table entry, and a stale
     * saved/restored selection referencing it is dropped by
     * [sanitizeGenreIds] instead of filtering invisibly. The API
     * data itself is untouched — items keep the genre in their
     * payload; only the UI surfaces hide it. «چینی» (57) and
     * «ژاپنی» (58) are NOT hidden and stay exactly as before.
     * Matched by id AND by exact normalised title, so a future
     * API renumbering cannot resurrect it under a new id.
     */
    val HIDDEN_GENRE_IDS: Set<Int> = setOf(37)

    /** Normalised titles of [HIDDEN_GENRE_IDS] (see above). */
    private val HIDDEN_GENRE_TITLES: Set<String> = setOf("چینی ژاپنی")

    /** Whether this genre id is hidden from every UI surface. */
    fun isHiddenGenreId(id: Int): Boolean = id in HIDDEN_GENRE_IDS

    /** Whether this genre (id or exact title) is hidden UI-wide. */
    fun isHiddenGenre(genre: Genre): Boolean =
        isHiddenGenreId(genre.id) || normalize(genre.title) in HIDDEN_GENRE_TITLES

    /**
     * Drops hidden genre ids from a selection (round 85, item 1):
     * a filter selection saved/restored from before the removal —
     * or any other stale state — loses the hidden id gracefully
     * instead of crashing or filtering by a genre the UI no
     * longer shows. Every other id is kept, order preserved.
     */
    fun sanitizeGenreIds(ids: Set<Int>): Set<Int> =
        if (ids.none { isHiddenGenreId(it) }) ids
        else ids.filterNot { isHiddenGenreId(it) }.toSet()

    /** Whether a genre id belongs in the All Genres picker. */
    fun isDisplayGenre(id: Int): Boolean =
        id !in REMOVED_GENRE_IDS && !isHiddenGenreId(id)

    /**
     * Round 22 revert — the round-21 denylist is GONE. Round 21 added
     * `NON_GENRE_CHIP_IDS` (16 تازه های باحال, 22 پیشنهاد سردبیر,
     * 18 محبوب ترین ها, 25 بیشترین دانلود ها, 31 سریال های بروز شده,
     * 27 سریال های برتر, 56 اسکار 2025, 60 اسکار 2026, 59 گلدن گلوب
     * 2025, 24 مسابقات ورزشی, 32 "250 برتر تاریخ", 52 زیر نویس
     * انگلیسی) and `NON_GENRE_TITLE_PATTERNS` (row/collection titles,
     * award years, country/language titles) and used them to delete
     * genres from the details-screen chips AND the All Genres picker.
     * Nobody asked for that — Jason wants every genre the API sends
     * shown as a chip. Both the ids set and the title patterns were
     * deleted in round 22, and [isGenreChip] no longer excludes
     * anything (including the round-12 [REMOVED_GENRE_IDS]: those
     * country/language rows are restored on the details chips too).
     * The round-12 picker exclusion lives on separately in
     * [isDisplayGenre] and is untouched.
     *
     * Round 85, item 1 adds the ONE exception Jason explicitly
     * asked for: «چینی ژاپنی» (37, [HIDDEN_GENRE_IDS]) is removed
     * from the UI entirely, chips included. That is his explicit
     * removal, not a return of the round-21 denylist — every
     * other genre still chips exactly as round 22 restored.
     */
    /** Whether this genre belongs on a details-screen chip: every
     * genre the API returns (round 22), except the one genre
     * Jason explicitly removed UI-wide in round 85
     * ([HIDDEN_GENRE_IDS]). */
    fun isGenreChip(genre: Genre): Boolean = !isHiddenGenre(genre)

    /**
     * English display name for a Persian genre title.
     * Falls back to the original title for any unmapped genre.
     */
    fun translateGenre(title: String): String {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return title
        FA_TO_EN[trimmed]?.let { return it }
        FA_TO_EN_NORMALIZED[normalize(trimmed)]?.let { return it }
        // Round 59, item 12 — if the API ever sends the «و» wording
        // itself, it still translates (the override value is an alias
        // for its key).
        FA_DISPLAY_OVERRIDES.entries.firstOrNull { (_, shown) ->
            normalize(shown) == normalize(trimmed)
        }?.let { (apiTitle, _) -> FA_TO_EN[apiTitle]?.let { en -> return en } }
        OSCAR_PATTERN.matchEntire(trimmed)?.let { return "Oscar ${it.groupValues[1]}" }
        GOLDEN_GLOBE_PATTERN.matchEntire(trimmed)?.let { return "Golden Globe ${it.groupValues[1]}" }
        TOP_N_PATTERN.matchEntire(trimmed)?.let { return "Top ${it.groupValues[1]} of All Time" }
        BEST_LAST_MONTHS_PATTERN.matchEntire(trimmed)?.let { return "Best of the Last ${it.groupValues[1]} Months" }
        return title
    }

    /**
     * Display name for a genre title in the given app language ("en" / "fa").
     * EN locale -> English translation (original title as fallback);
     * FA locale -> original Persian title with any Latin digits localised
     * to Persian digits (round 13: "250 برتر تاریخ" -> "۲۵۰ برتر تاریخ",
     * "اسکار 2021" -> "اسکار ۲۰۲۱"). The EN translation path is
     * untouched, so translated titles keep Latin digits.
     *
     * FA display first passes through [FA_DISPLAY_OVERRIDES]
     * («انیمیشن + انیمه» shows as «انیمیشن و انیمه»,
     * «تازه های باحال» as «تازه‌های منتخب»); every caller (filter
     * picker, Collections, active chips, details chips, genre
     * results title) goes through here, so the wording changes
     * everywhere it is displayed while the API title/id used for
     * filtering stay exactly as sent.
     */
    fun displayGenre(title: String, language: String): String =
        if (language == "fa") {
            val shown = FA_DISPLAY_OVERRIDES[title.trim()]
                ?: FA_DISPLAY_OVERRIDES_NORMALIZED[normalize(title)]
                ?: title
            shown.localizeDigits(language)
        } else translateGenre(title)

    /** Convenience overload for a [Genre] object. */
    fun displayGenre(genre: Genre, language: String): String =
        displayGenre(genre.title, language)

    /**
     * Resolve genre titles carried only by a description
     * («موضوع: اکشن، کمدی، جنایی» — Game Night, whose API
     * payload has no genres) to catalogue genres, so the
     * similar-titles pool can fetch by those genre ids and
     * the ranker sees shared genres. Matches the Persian
     * title (ZWNJ/spacing-insensitive), its display
     * override, or its English translation. Unknown titles
     * resolve to nothing; hidden genres never resolve.
     */
    fun resolveGenres(
        titles: List<String>,
        allGenres: List<Genre>
    ): List<Genre> {
        if (titles.isEmpty() || allGenres.isEmpty()) return emptyList()
        val resolved = mutableListOf<Genre>()
        for (title in titles) {
            val key = normalize(title)
            val match = allGenres.firstOrNull { genre ->
                genre.id > 0 && !isHiddenGenre(genre) &&
                    (normalize(genre.title) == key ||
                        normalize(displayGenre(genre.title, "fa")) == key ||
                        translateGenre(genre.title)
                            .equals(title.trim(), ignoreCase = true))
            }
            if (match != null && resolved.none { it.id == match.id }) {
                resolved += match
            }
        }
        return resolved
    }

    /** Collapse ZWNJ/ZWJ and repeated whitespace so spelling variants match. */
    private fun normalize(text: String): String =
        text.replace('\u200C', ' ').replace('\u200D', ' ')
            .trim().split(cachedRegex("\\s+")).joinToString(" ")
}
