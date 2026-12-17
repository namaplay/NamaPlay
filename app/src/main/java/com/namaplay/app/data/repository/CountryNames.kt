package com.namaplay.app.data.repository

import com.namaplay.app.utils.cachedRegex

/**
 * Localised display names for the catalogue country list
 * (`/api/country/all`: 85 entries, Persian titles only).
 *
 * In FA locale the API's Persian title is shown unchanged. In EN locale
 * the English name is resolved through [java.util.Locale] display names
 * (CLDR data, same approach as [IptvRepository.displayCountryName] for
 * TV countries): the Persian title is matched against every ISO
 * country's Persian display name to find its ISO code, then the English
 * display name for that code is shown. A small override map covers the
 * titles whose Persian form differs from CLDR's (e.g. the API says
 * "آمریکا" where CLDR says "ایالات متحده"). Unknown titles fall back to
 * the raw Persian title (never blank, never a guess).
 */
object CountryNames {

    /** API Persian title -> English name, for titles CLDR would miss. */
    private val FA_TO_EN_OVERRIDE: Map<String, String> = mapOf(
        "آمریکا" to "United States",
        "ایالات متحده آمریکا" to "United States",
        "ایالات متحده" to "United States",
        "انگلستان" to "United Kingdom",
        "بریتانیا" to "United Kingdom",
        "کره" to "South Korea",
        "کره شمالی" to "North Korea",
        "آفریقای جنوبی" to "South Africa",
        "امارات" to "United Arab Emirates",
        "امارات متحده عربی" to "United Arab Emirates",
        "عربستان" to "Saudi Arabia",
        "عربستان سعودی" to "Saudi Arabia",
        "چک" to "Czechia",
        "هلند" to "Netherlands",
        "روسیه" to "Russia",
        "ویتنام" to "Vietnam",
        "تایوان" to "Taiwan",
        // --- Round 13: live audit of /api/country/all (2026-12-07, 84
        // entries after the round-12 cleanup). 8/84 titles showed
        // Persian in EN locale before; 0 after. Root causes:
        // - "امریکا": the API spells the US with plain ا, the old
        //   override only had "آمریکا" (with آ), so it never matched
        //   and CLDR has no "امریکا" for any ISO country.
        // - "کره جنوبی": CLDR fa is "کرهٔ جنوبی" (U+0654 hamza above),
        //   which normalize() does not strip, so it never matched.
        // - "جمهوری چک": CLDR fa is just "چک"; "دومینیکن": CLDR fa is
        //   "جمهوری دومینیکن"; "آذربایجان": CLDR fa is "جمهوری
        //   آذربایجان"; "هنگ کنگ": CLDR fa is "هنگ‌کنگ، منطقهٔ ویژهٔ
        //   اداری چین" — all differ from the API title.
        // - "اسکاتلند": not an ISO country (GB subdivision), no CLDR
        //   entry at all. "ایسند": API typo for ایسلند (Iceland).
        "امریکا" to "United States",
        "کره جنوبی" to "South Korea",
        "جمهوری چک" to "Czechia",
        "آذربایجان" to "Azerbaijan",
        "اسکاتلند" to "Scotland",
        "ایسند" to "Iceland",
        "دومینیکن" to "Dominican Republic",
        "هنگ کنگ" to "Hong Kong"
    )

    /** Normalised Persian display name -> ISO 3166 code, from Locale data. */
    private val FA_TO_ISO: Map<String, String> by lazy {
        java.util.Locale.getISOCountries().mapNotNull { code ->
            try {
                val faName = java.util.Locale("", code)
                    .getDisplayCountry(java.util.Locale("fa"))
                val normalised = normalize(faName)
                if (normalised.isBlank()) null else normalised to code
            } catch (_: Exception) {
                null
            }
        }.toMap()
    }

    /** Round 40: the API spells the US "امریکا" (plain ا) in many
     * descriptions and in the /api/country/all title itself, while
     * standard Persian writes "آمریکا" (آ). FA display canonicalises
     * the spelling everywhere a country name is shown; EN is
     * untouched (both spellings already map to "United States"
     * above). Census (2026-12-09): /api/country/all has exactly one
     * such title ("امریکا"); description country values in a
     * 240-item live sample spell it "آمریکا" 71× and "امریکا" 5×,
     * and no other country name carries the same plain-ا-for-آ
     * misspelling (آلمان، آذربایجان، آفریقای جنوبی all spelled
     * correctly). One entry, one fix — add a row here if the
     * provider ever misspells another country the same way. */
    private val FA_CANONICAL_COUNTRY: Map<String, String> = mapOf(
        "امریکا" to "آمریکا",
        // Round 81, item 6 — spelling census: «ایسند» is the API's
        // typo for ایسلند (Iceland, noted at FA_TO_EN_OVERRIDE
        // above) and was shown as-is in FA; «هنگ کنگ» takes the
        // ZWNJ (هنگ‌کنگ). Display-side only — the API titles stay
        // the lookup/ISO keys everywhere.
        "ایسند" to "ایسلند",
        "هنگ کنگ" to "هنگ‌کنگ"
    )

    /** Canonicalise a misspelled country name in a Persian display
     * string. Exact match only: the whole (trimmed) value must be
     * the misspelling ("امریکا" -> "آمریکا"). A longer name that
     * merely contains the word ("ایالات متحده امریکا") is a
     * different catalogue title and is left untouched, and a word
     * that merely contains the spelling is never touched.
     * [displayCountryList] splits lists on their separators first,
     * so each token still canonicalises on its own. */
    fun canonicalFaCountry(text: String): String {
        val trimmed = text.trim()
        return FA_CANONICAL_COUNTRY[trimmed] ?: text
    }

    /** Round 67, item 1: whether a country name is Iran, in any form
     * the app receives it — the catalogue Persian title «ایران»
     * (/api/country/all, id 35), the iptv-org English group-title
     * "Iran", or a CLDR long form. Iran's flag is always the bundled
     * Lion and Sun image (components/CountryFlag.kt), never the
     * server flag image or the 🇮🇷 emoji, both of which carry the
     * Islamic Republic emblem Jason asked to replace everywhere. */
    fun isIranName(name: String): Boolean =
        when (normalize(name.trim()).lowercase()) {
            "ایران", "iran", "iran (islamic republic of)",
            "islamic republic of iran", "جمهوری اسلامی ایران" -> true
            else -> false
        }

    /** Round 68, item 2 — Jason: «در همه قسمت های مربوطه به جای
     * آذربایجان، میتونه ایران اول نمایش داده بشه؟» (in all the
     * relevant places, can Iran be shown first instead of
     * Azerbaijan?). The catalogue country list arrives in Persian
     * alphabetical order, so آذربایجان (آ) headed every country
     * list. Iran now heads every displayed country list instead:
     * this is a stable partition — Iran entries (matched by
     * [isIranName], so «ایران» and "Iran" both work) move to the
     * front in their existing relative order and every other entry
     * keeps its exact previous order after them. No entry is added,
     * removed or renamed; a list without Iran is returned in its
     * original order. Applied at the two list sources
     * (CountryRepository.getAllCountries for the catalogue lists,
     * LiveTvViewModel's country picker list), so the Search flag
     * rows, the filter country options and the Live TV picker all
     * agree. */
    fun <T> iranFirst(items: List<T>, name: (T) -> String): List<T> {
        val (iran, rest) = items.partition { isIranName(name(it)) }
        return if (iran.isEmpty()) items else iran + rest
    }

    /** Round 69, item 3 — catalogue Persian title -> ISO code for the
     * titles CLDR's Persian display names do not match (the same set
     * [FA_TO_EN_OVERRIDE] covers, plus the census titles whose CLDR
     * spelling differs: نیوزیلند, سنت کیتس و نویس). Everything else
     * resolves through [FA_TO_ISO]. اسکاتلند is a GB subdivision, so
     * its flag is GB's; ایسند is the API's typo for ایسلند. */
    private val FA_TO_ISO_OVERRIDE: Map<String, String> = mapOf(
        "ایران" to "IR",
        "امریکا" to "US", "آمریکا" to "US",
        "ایالات متحده آمریکا" to "US", "ایالات متحده" to "US",
        "انگلستان" to "GB", "بریتانیا" to "GB", "اسکاتلند" to "GB",
        "کره" to "KR", "کره جنوبی" to "KR", "کره شمالی" to "KP",
        "آفریقای جنوبی" to "ZA",
        "امارات" to "AE", "امارات متحده عربی" to "AE",
        "عربستان" to "SA", "عربستان سعودی" to "SA",
        "چک" to "CZ", "جمهوری چک" to "CZ",
        "هلند" to "NL", "روسیه" to "RU", "ویتنام" to "VN",
        "تایوان" to "TW", "آذربایجان" to "AZ", "ایسند" to "IS",
        "دومینیکن" to "DO", "هنگ کنگ" to "HK",
        "نیوزیلند" to "NZ", "سنت کیتس و نویس" to "KN"
    )

    /** ISO 3166 code for a catalogue country title, or null when the
     * title is not a known country (never a guess). Round 69: cards
     * and the details header derive the flag from this, because the
     * feed's flag `image` is blank for every series entry (measured
     * on the round-21 census raw: 6,600/6,600 titles carry a country,
     * all 2,400 series entries have a blank flag image). */
    fun isoCodeFor(title: String): String? {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return null
        FA_TO_ISO_OVERRIDE[trimmed]?.let { return it }
        FA_TO_ISO_OVERRIDE[normalize(trimmed)]?.let { return it }
        return FA_TO_ISO[normalize(trimmed)]
    }

    /** Regional-indicator flag emoji for an ISO code, or null for a
     * malformed code. Iran's emoji is deliberately never produced
     * here — its flag is the bundled Lion and Sun image (round 67),
     * rendered by components/CountryFlag.kt. */
    fun flagEmojiForIso(code: String?): String? {
        if (code == null || code.length != 2) return null
        val upper = code.uppercase()
        if (upper == "IR") return null
        if (!upper.all { it in 'A'..'Z' }) return null
        return buildString {
            for (letter in upper) {
                appendCodePoint(0x1F1E6 + (letter - 'A'))
            }
        }
    }

    /** Flag emoji for a catalogue country title (null for Iran —
     * image instead — and for unknown titles). */
    fun flagEmojiFor(title: String): String? = flagEmojiForIso(isoCodeFor(title))

    /** Whether the text is exactly a known Persian country title
     * (an override entry or a CLDR Persian display name). Used by
     * the description parser for bare country lines ("ایالات متحده
     * آمریکا" on its own line is the country, not a continuation
     * of the previous card). Round 42 (batch 2b). */
    fun isCountryName(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        if (FA_TO_EN_OVERRIDE.containsKey(trimmed)) return true
        return FA_TO_ISO.containsKey(normalize(trimmed))
    }

    /** English display name for a catalogue country title.
     * FA locale -> the title, canonicalised (round 40: "امریکا" ->
     * "آمریکا"); EN locale -> the English name
     * (original title as fallback). */
    fun displayCountry(title: String, language: String): String {
        if (language == "fa") return canonicalFaCountry(title)
        val trimmed = title.trim()
        FA_TO_EN_OVERRIDE[trimmed]?.let { return it }
        FA_TO_EN_OVERRIDE[normalize(trimmed)]?.let { return it }
        val code = FA_TO_ISO[normalize(trimmed)] ?: return title
        return try {
            java.util.Locale("", code).getDisplayCountry(java.util.Locale.ENGLISH)
                .takeIf { it.isNotBlank() } ?: title
        } catch (_: Exception) {
            title
        }
    }

    /** English display names for a comma- / " و "-joined list of Persian
     * country titles (e.g. a محصول کشور value "آمریکا، انگلستان", or the
     * header's join of the API country list). FA locale -> unchanged; EN
     * locale -> each token translated via [displayCountry], unknown
     * tokens passed through unchanged, separators kept (", " in EN,
     * " و " becomes " and "). */
    fun displayCountryList(value: String, language: String): String {
        if (language == "fa") {
            // Round 40: canonicalise the spelling per token
            // ("امریکا" -> "آمریکا"); separators are kept as-is.
            val separator = cachedRegex("،|,|\\sو\\s")
            val out = StringBuilder()
            var rest = value
            while (true) {
                val match = separator.find(rest) ?: break
                out.append(canonicalFaCountry(rest.substring(0, match.range.first)))
                out.append(match.value)
                rest = rest.substring(match.range.last + 1)
            }
            out.append(canonicalFaCountry(rest))
            return out.toString()
        }
        val separator = cachedRegex("،|,|\\sو\\s")
        val out = StringBuilder()
        var rest = value
        while (true) {
            val match = separator.find(rest) ?: break
            out.append(displayCountry(rest.substring(0, match.range.first), language))
            out.append(if (match.value.trim() == "و") " and " else ", ")
            rest = rest.substring(match.range.last + 1)
        }
        out.append(displayCountry(rest, language))
        return out.toString()
    }

    /** Collapse ZWNJ/ZWJ and repeated whitespace for matching.
     * Note: this does NOT strip U+0654 (hamza above), so CLDR's
     * "کرهٔ جنوبی" still does not match the API's "کره جنوبی" — that
     * title is covered by the override map instead (round 13). */
    private fun normalize(text: String): String =
        text.replace('\u200C', ' ').replace('\u200D', ' ')
            .trim().split(cachedRegex("\\s+")).joinToString(" ")
}
