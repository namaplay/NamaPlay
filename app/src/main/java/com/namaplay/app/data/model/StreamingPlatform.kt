package com.namaplay.app.data.model

import com.namaplay.app.utils.cachedRegex

/**
 * Streaming-network filter data model (round 26; redesigned round
 * 59 items 11/13/14 — labelled «شبکه‌ها» / Networks).
 *
 * The catalogue API has NO server-side platform/network field: the
 * only signal is the description's network label line ("پخش از
 * شبکه:" / "شبکه پخش:" / "شبکه پخش کننده:" / "شبکه :"). Matching
 * is CLIENT-SIDE and TEXT-BASED, over that line only — see
 * [platformsIn].
 *
 * Round 59 census (2026-12-14): fresh sample of 2,400 live items
 * (1,200 movies + 1,200 series, /api/movie|serie/by/filtres
 * created feed) with the exact [platformsIn] rule, plus
 * /api/search verification for emptiness. Sample counts (movies
 * almost never name a network — 7 Netflix movies, everything else
 * series): Netflix 95, Tencent Video 77, iQiyi 61, Amazon Prime
 * Video 27, Mango TV 25, Youku 22, BBC 20, tvN 17, TV Tokyo 12,
 * KBS2 12, ABC 11, Hulu 10, TBS 10, CCTV 9, SBS 9, Apple TV+ 8,
 * ITV 8, Fuji TV 8, CBS 7, NBC 7, MBC 7, Disney+ 6, Peacock 6,
 * JTBC 6, Hunan TV 6, HBO Max 5, NHK 5, Paramount+ 4,
 * Channel 4 4, TVING 4, Bilibili 3, YouTube 3, National
 * Geographic 3, Sky 2, Max 2, AMC 1, Showtime 1, Starz 1,
 * Crunchyroll 0, RTL+ 0, Discovery+ 0, DAZN 0, MUBI 0.
 * Search verification: Crunchyroll / Discovery+ / DAZN have ZERO
 * network-line tokens in the whole catalogue search (removed —
 * Jason explicitly asked for empty networks to go); RTL+ and MUBI
 * have exactly one title each (kept, at the end); Showtime (32
 * network tokens in search) and Starz (30) are real but rare in
 * the newest-first sample (added). فیلیمو / نماوا never appear as
 * network values (search 3 / 0, no network tokens), so they are
 * NOT added. The list below is ordered by the measured sample
 * popularity; additions are the missing popular networks present
 * in the data (Asian streamers/broadcasters dominate the
 * catalogue's series side).
 *
 * Matching rule (label-line-only, whole-token equality), designed
 * against the census false positives:
 * - Only network label lines count: a line whose text BEFORE its
 *   first ':' contains شبکه / پخش / سرویس / پلتفرم.
 * - The value after ':' is split on ',' / '،' / '/' and each token
 *   must EQUAL an alias (case-insensitive Latin, ZWNJ-normalised
 *   Persian, one leading '+' stripped for the "+Apple TV" data
 *   typo). No substring matching anywhere: "Max" never matches
 *   cast names, "HBO Max" matches hbo-max only, bare "paramount"
 *   / "disney" are distinct networks and are NOT aliases, bare
 *   "آمازون" is the jungle (only compound forms count; bare Latin
 *   "amazon" inside a network line is unambiguous and IS an
 *   alias, observed live).
 * - Alias policy: an alias is either observed in a network line
 *   ("Prime Video", "tencent", "bbc one", "itv1", "hbomax",
 *   "disney+ hotstar", "amc+") or the brand's canonical name form
 *   ("hbo", "sky"). Persian aliases are kept even where the
 *   corpus writes Latin: a "پخش از شبکه: نتفلیکس" line is
 *   unambiguous inside a network line (نتفلیکس and نشنال
 *   جئوگرافیک are in fact observed).
 *
 * Round 59 item 14 — Persian display names: [persianName] is shown
 * in the fa UI (filter picker/chips/sheet and the details شبکه
 * field); the en UI keeps [latinName]. Matching/filtering always
 * uses the original names/ids internally. Actor/director names
 * are never transliterated.
 *
 * Round 60 item 7 — Jason's decision: the fa UI shows Persian AND
 * English together («نتفلیکس · Netflix») so the network stays
 * recognisable and unambiguous; en is unchanged (English only).
 */
data class StreamingPlatform(
    /** Stable id, e.g. "netflix", "amazon-prime-video", "amc". */
    val id: String,
    /** Original brand name, e.g. "Netflix", "Disney+", "AMC". */
    val latinName: String,
    /** Persian display name for the fa UI, e.g. "نتفلیکس". */
    val persianName: String,
    /** Latin spellings matched in network lines, e.g. "prime video". */
    val latinAliases: List<String>,
    /** Persian spellings matched in network lines, e.g. "نتفلیکس". */
    val persianAliases: List<String>
) {
    /**
     * Display name in the given app language ("fa" / "en").
     * Round 60 item 7: fa shows both names together
     * («نتفلیکس · Netflix»); en shows the original name only.
     * Every fa surface (filter picker, pill, selected chips,
     * All-Filters sheet) goes through here, so they stay
     * consistent; matching/filtering never uses this string.
     */
    fun displayName(language: String): String =
        if (language == "fa") "$persianName · $latinName" else latinName

    /**
     * Round 68 — clean monogram for the logo tile, used ONLY as a
     * fallback when no bundled logo exists for this id (all 40
     * current networks have their own real logo bundled as
     * `res/drawable-nodpi/network_<id>.png`, mapped in
     * GenreFilterComponents' NETWORK_LOGO_DRAWABLES). Initials of
     * the Latin brand name, e.g. "Amazon Prime Video" -> "AP",
     * "Netflix" -> "N", "tvN" -> "T". Never a fake logo.
     */
    val monogram: String
        get() = latinName.split(' ', '-', '+')
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
}

object StreamingPlatforms {
    /**
     * Networks offered by the filter, ordered by measured
     * catalogue popularity (round-59 census, see file KDoc).
     * Removed as empty (zero network-line tokens catalogue-wide):
     * Crunchyroll, Discovery+, DAZN.
     */
    val all: List<StreamingPlatform> = listOf(
        StreamingPlatform(
            id = "netflix", latinName = "Netflix", persianName = "نتفلیکس",
            latinAliases = listOf("netflix"),
            persianAliases = listOf("نتفلیکس")
        ),
        StreamingPlatform(
            id = "tencent-video", latinName = "Tencent Video",
            persianName = "تنسنت ویدیو",
            latinAliases = listOf("tencent video", "tencent"),
            persianAliases = listOf("تنسنت ویدیو", "تنسنت")
        ),
        StreamingPlatform(
            id = "iqiyi", latinName = "iQiyi", persianName = "آی‌کیوآیی",
            latinAliases = listOf("iqiyi"),
            persianAliases = listOf("آی‌کیوآیی", "آیچی‌یی")
        ),
        StreamingPlatform(
            id = "amazon-prime-video", latinName = "Amazon Prime Video",
            persianName = "آمازون پرایم ویدیو",
            latinAliases = listOf(
                "amazon prime video", "prime video", "amazon prime", "amazon"
            ),
            persianAliases = listOf(
                "آمازون پرایم ویدیو", "آمازون پرایم", "پرایم ویدیو", "پرایم ویدئو"
            )
        ),
        StreamingPlatform(
            id = "mango-tv", latinName = "Mango TV", persianName = "منگو تی‌وی",
            latinAliases = listOf("mango tv"),
            persianAliases = listOf("منگو تی‌وی")
        ),
        StreamingPlatform(
            id = "youku", latinName = "Youku", persianName = "یوکو",
            latinAliases = listOf("youku"),
            persianAliases = listOf("یوکو")
        ),
        StreamingPlatform(
            id = "bbc", latinName = "BBC", persianName = "بی‌بی‌سی",
            latinAliases = listOf(
                "bbc", "bbc one", "bbc two", "bbc three", "bbc four",
                "bbc america"
            ),
            persianAliases = listOf("بی‌بی‌سی")
        ),
        StreamingPlatform(
            id = "tvn", latinName = "tvN", persianName = "تی‌وی‌ان",
            latinAliases = listOf("tvn"),
            persianAliases = listOf("تی‌وی‌ان")
        ),
        StreamingPlatform(
            id = "tv-tokyo", latinName = "TV Tokyo", persianName = "تی‌وی توکیو",
            latinAliases = listOf("tv tokyo", "bs tv tokyo"),
            persianAliases = listOf("تی‌وی توکیو")
        ),
        StreamingPlatform(
            id = "kbs2", latinName = "KBS2", persianName = "کی‌بی‌اس ۲",
            latinAliases = listOf("kbs2", "kbs"),
            persianAliases = listOf("کی‌بی‌اس")
        ),
        StreamingPlatform(
            id = "abc", latinName = "ABC", persianName = "ای‌بی‌سی",
            latinAliases = listOf("abc", "abc family"),
            persianAliases = listOf("ای‌بی‌سی")
        ),
        StreamingPlatform(
            id = "hulu", latinName = "Hulu", persianName = "هولو",
            latinAliases = listOf("hulu"),
            persianAliases = listOf("هولو")
        ),
        StreamingPlatform(
            id = "tbs", latinName = "TBS", persianName = "تی‌بی‌اس",
            latinAliases = listOf("tbs"),
            persianAliases = listOf("تی‌بی‌اس")
        ),
        StreamingPlatform(
            id = "cctv", latinName = "CCTV", persianName = "سی‌سی‌تی‌وی",
            latinAliases = listOf("cctv"),
            persianAliases = listOf("سی‌سی‌تی‌وی")
        ),
        StreamingPlatform(
            id = "sbs", latinName = "SBS", persianName = "اس‌بی‌اس",
            latinAliases = listOf("sbs"),
            persianAliases = listOf("اس‌بی‌اس")
        ),
        StreamingPlatform(
            id = "apple-tv-plus", latinName = "Apple TV+",
            persianName = "اپل تی‌وی پلاس",
            latinAliases = listOf("apple tv+", "apple tv plus", "apple tv"),
            persianAliases = listOf("اپل تی‌وی پلاس", "اپل تی‌وی")
        ),
        StreamingPlatform(
            id = "itv", latinName = "ITV", persianName = "آی‌تی‌وی",
            latinAliases = listOf("itv", "itv1", "itv2", "itv3", "itv4"),
            persianAliases = listOf("آی‌تی‌وی")
        ),
        StreamingPlatform(
            id = "fuji-tv", latinName = "Fuji TV", persianName = "فوجی تی‌وی",
            latinAliases = listOf("fuji tv"),
            persianAliases = listOf("فوجی تی‌وی")
        ),
        StreamingPlatform(
            id = "cbs", latinName = "CBS", persianName = "سی‌بی‌اس",
            latinAliases = listOf("cbs", "cbs all access"),
            persianAliases = listOf("سی‌بی‌اس")
        ),
        StreamingPlatform(
            id = "nbc", latinName = "NBC", persianName = "ان‌بی‌سی",
            latinAliases = listOf("nbc"),
            persianAliases = listOf("ان‌بی‌سی")
        ),
        StreamingPlatform(
            id = "mbc", latinName = "MBC", persianName = "ام‌بی‌سی",
            latinAliases = listOf("mbc", "mbc persia"),
            persianAliases = listOf("ام‌بی‌سی", "ام‌بی‌سی پرشیا")
        ),
        StreamingPlatform(
            id = "disney-plus", latinName = "Disney+",
            persianName = "دیزنی پلاس",
            latinAliases = listOf("disney+", "disney plus", "disney+ hotstar"),
            persianAliases = listOf("دیزنی پلاس")
        ),
        StreamingPlatform(
            id = "peacock", latinName = "Peacock", persianName = "پیکاک",
            latinAliases = listOf("peacock"),
            persianAliases = listOf("پیکاک")
        ),
        StreamingPlatform(
            id = "jtbc", latinName = "JTBC", persianName = "جی‌تی‌بی‌سی",
            latinAliases = listOf("jtbc"),
            persianAliases = listOf("جی‌تی‌بی‌سی")
        ),
        StreamingPlatform(
            id = "hunan-tv", latinName = "Hunan TV",
            persianName = "هونان تی‌وی",
            latinAliases = listOf("hunan tv"),
            persianAliases = listOf("هونان تی‌وی")
        ),
        StreamingPlatform(
            id = "hbo-max", latinName = "HBO Max",
            persianName = "اچ‌بی‌او مکس",
            latinAliases = listOf("hbo max", "hbomax", "hbo"),
            persianAliases = listOf("اچ‌بی‌او مکس", "اچ‌بی‌او")
        ),
        StreamingPlatform(
            id = "nhk", latinName = "NHK", persianName = "ان‌اچ‌کی",
            latinAliases = listOf("nhk", "nhk g", "nhk educational tv", "nhk bsp"),
            persianAliases = listOf("ان‌اچ‌کی")
        ),
        StreamingPlatform(
            id = "paramount-plus", latinName = "Paramount+",
            persianName = "پارامونت پلاس",
            latinAliases = listOf("paramount+", "paramount plus"),
            persianAliases = listOf("پارامونت پلاس")
        ),
        StreamingPlatform(
            id = "channel-4", latinName = "Channel 4",
            persianName = "کانال ۴",
            latinAliases = listOf("channel 4"),
            persianAliases = listOf("کانال ۴", "کانال چهار")
        ),
        StreamingPlatform(
            id = "tving", latinName = "TVING", persianName = "تی‌وینگ",
            latinAliases = listOf("tving"),
            persianAliases = listOf("تی‌وینگ")
        ),
        StreamingPlatform(
            id = "bilibili", latinName = "Bilibili",
            persianName = "بیلی‌بیلی",
            latinAliases = listOf("bilibili"),
            persianAliases = listOf("بیلی‌بیلی")
        ),
        StreamingPlatform(
            id = "youtube", latinName = "YouTube", persianName = "یوتیوب",
            latinAliases = listOf("youtube", "youtube premium", "youtube red"),
            persianAliases = listOf("یوتیوب")
        ),
        StreamingPlatform(
            id = "national-geographic", latinName = "National Geographic",
            persianName = "نشنال جئوگرافیک",
            latinAliases = listOf(
                "national geographic", "national geographic channel", "nat geo"
            ),
            persianAliases = listOf("نشنال جئوگرافیک")
        ),
        StreamingPlatform(
            id = "sky", latinName = "Sky", persianName = "اسکای",
            latinAliases = listOf("sky", "sky atlantic"),
            persianAliases = listOf("اسکای")
        ),
        StreamingPlatform(
            id = "max", latinName = "Max", persianName = "مکس",
            latinAliases = listOf("max"),
            persianAliases = listOf("مکس")
        ),
        StreamingPlatform(
            id = "showtime", latinName = "Showtime", persianName = "شوتایم",
            latinAliases = listOf("showtime", "show time"),
            persianAliases = listOf("شوتایم")
        ),
        StreamingPlatform(
            id = "starz", latinName = "Starz", persianName = "استارز",
            latinAliases = listOf("starz"),
            persianAliases = listOf("استارز")
        ),
        StreamingPlatform(
            id = "amc", latinName = "AMC", persianName = "ای‌ام‌سی",
            latinAliases = listOf("amc", "amc+"),
            persianAliases = listOf("ای‌ام‌سی")
        ),
        StreamingPlatform(
            id = "rtl-plus", latinName = "RTL+", persianName = "آر‌تی‌ال پلاس",
            latinAliases = listOf("rtl+", "rtl plus", "rtl"),
            persianAliases = listOf("آرت‌ال", "آر تی ال")
        ),
        StreamingPlatform(
            id = "mubi", latinName = "MUBI", persianName = "موبی",
            latinAliases = listOf("mubi"),
            persianAliases = listOf("موبی")
        )
    )

    private val byId: Map<String, StreamingPlatform> =
        all.associateBy { it.id }

    /** Normalised alias -> platform id (whole-token equality only). */
    private val aliasToId: Map<String, String> =
        all.flatMap { platform ->
            (platform.latinAliases + platform.persianAliases)
                .map { normalizeToken(it) to platform.id }
        }.toMap()

    fun platform(id: String): StreamingPlatform? = byId[id]

    /** True when the description's network line names [platformId]. */
    fun matchesPlatform(description: String?, platformId: String): Boolean =
        platformId in platformsIn(description)

    /**
     * Platform ids named by the description's network label lines.
     * Empty when the description is null/blank, has no network line,
     * or names only networks outside the list.
     */
    fun platformsIn(description: String?): Set<String> {
        if (description.isNullOrBlank()) return emptySet()
        val found = mutableSetOf<String>()
        for (token in networkTokens(description)) {
            aliasToId[token]?.let { found.add(it) }
        }
        return found
    }

    /**
     * Raw tokens from the description's network label lines, in
     * order: the value after ':' of each line whose label (before
     * ':') contains شبکه / پخش / سرویس / پلتفرم, split on ',' / '،'
     * / '/'. A line such as "پخش از شبکه: Prime Video , Apple TV+"
     * yields ["prime video", "apple tv+"].
     */
    fun networkTokens(description: String?): List<String> {
        if (description.isNullOrBlank()) return emptyList()
        val tokens = mutableListOf<String>()
        for (line in description.lines()) {
            if (':' !in line) continue
            val label = normalizeToken(line.substringBefore(':'))
            if (NETWORK_WORDS.none { it in label }) continue
            val value = line.substringAfter(':')
            for (raw in value.split(',', '،', '/')) {
                var token = normalizeToken(raw)
                // Data typo: "+Apple TV" (leading '+', no trailing one).
                if (token.startsWith("+")) token = token.trimStart('+').trim()
                if (token.isNotEmpty()) tokens.add(token)
            }
        }
        return tokens
    }

    /**
     * Token-level Persian display overrides for the details شبکه
     * field, where the exact token says more than the platform
     * name (a bare "HBO" line is اچ‌بی‌او, not اچ‌بی‌او مکس;
     * "BBC One" is بی‌بی‌سی وان). Keys are normalised tokens.
     */
    private val FA_TOKEN_DISPLAY: Map<String, String> = mapOf(
        "hbo" to "اچ‌بی‌او",
        "bbc one" to "بی‌بی‌سی وان",
        "bbc two" to "بی‌بی‌سی تو",
        "bbc three" to "بی‌بی‌سی تری",
        "bbc four" to "بی‌بی‌سی فور",
        "bbc america" to "بی‌بی‌سی آمریکا",
        "itv1" to "آی‌تی‌وی ۱",
        "apple tv" to "اپل تی‌وی",
        "amazon" to "آمازون",
        "prime video" to "پرایم ویدیو",
        "amazon prime" to "آمازون پرایم",
        "tencent" to "تنسنت",
        "disney+ hotstar" to "دیزنی پلاس هات‌استار",
        "amc+" to "ای‌ام‌سی پلاس",
        "cbs all access" to "سی‌بی‌اس آل اکسس",
        "youtube premium" to "یوتیوب پریمیوم",
        "youtube red" to "یوتیوب رد",
        "abc family" to "ای‌بی‌سی فمیلی",
        "sky atlantic" to "اسکای آتلانتیک",
        "mbc persia" to "ام‌بی‌سی پرشیا",
        "kbs" to "کی‌بی‌اس"
    )

    /**
     * Details-field display for a شبکه value such as
     * "Netflix، HBO Max": in the fa UI each known network token is
     * shown with its Persian AND English names together (round 60
     * item 7, «نتفلیکس · Netflix، اچ‌بی‌او · HBO»); unknown tokens
     * pass through unchanged, never dropped. In en the original
     * value is returned untouched. Display only —
     * matching/filtering stays on the original names.
     *
     * The English half is the token as written where
     * [FA_TOKEN_DISPLAY] says the token is more specific than the
     * platform name ("BBC One", "HBO", "Prime Video"); otherwise
     * the canonical [StreamingPlatform.latinName] (so "hbomax"
     * reads "HBO Max" and a Persian-written token still gains its
     * English name).
     */
    fun displayNetworkList(value: String, language: String): String {
        if (language != "fa" || value.isBlank()) return value
        val parts = value.split(',', '،', '/')
            .map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return value
        return parts.joinToString("، ") { part ->
            val token = normalizeToken(part).trimStart('+').trim()
            val faOverride = FA_TOKEN_DISPLAY[token]
            val platform = aliasToId[token]?.let { byId[it] }
            when {
                faOverride != null -> "$faOverride · $part"
                platform != null -> platform.displayName(language)
                else -> part
            }
        }
    }

    private val NETWORK_WORDS = listOf("شبکه", "پخش", "سرویس", "پلتفرم")

    /**
     * ZWNJ/ZWJ-tolerant, case-insensitive token form: ZWNJ/ZWJ become
     * spaces (so "اچ‌بی‌او" == "اچ بی او"), whitespace collapses,
     * Latin lower-cased.
     */
    internal fun normalizeToken(text: String): String =
        text.replace('\u200C', ' ').replace('\u200D', ' ')
            .trim().split(cachedRegex("\\s+")).joinToString(" ")
            .lowercase()
}
