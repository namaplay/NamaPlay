package com.namaplay.app.data.repository

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.text.Normalizer
import java.util.concurrent.TimeUnit

/**
 * Round 129 (addition) — cast & crew photos for the unified
 * «دست‌اندرکاران» / Cast & Crew section on the details screens.
 *
 * The catalogue carries names only (parsed from the description
 * text), so photos come from keyless public APIs, in this order:
 *
 * 1. Wikipedia (en for Latin names, fa for Persian names) —
 *    `action=query&prop=pageimages|pageprops|description`, up to
 *    50 exact titles per request, no key. Verified live
 *    2026-12-27: Tom Cruise (en) and اصغر فرهادی (fa) both return
 *    a `thumb.wikimedia.org` thumbnail plus a short description;
 *    «John Smith» returns `pageprops.disambiguation`.
 * 2. Persian names fa Wikipedia cannot photo: the fa article's
 *    English langlink (`prop=langlinks&lllang=en`) names the
 *    same person in Latin script, and that exact en title is
 *    queried on en Wikipedia under the same guards. The fa
 *    page itself must be the exact requested title and not a
 *    disambiguation page; the en page must still read as a
 *    person. No transliteration is ever guessed — a Persian
 *    name with no fa article (or no en langlink) stops here.
 * 3. TVMaze `search/people` (one request per person, no key;
 *    verified live the same day) for Latin names, and for
 *    Persian names under their English langlink title (a
 *    parenthetical qualifier is dropped for the query, so the
 *    exact-match + single-person guards decide). TVMaze asks
 *    for at most 20 calls / 10 s per IP, so one details visit
 *    spends at most [TVMAZE_LOOKUP_CAP] lookups, sequentially;
 *    names past the cap are left uncached for the next visit
 *    instead of being negative-cached.
 *
 * 4. Wikidata, 5. Wikimedia Commons and 6. Open Library as
 *    alternative fallbacks (see their parsers below).
 *
 * IMDb is NOT a photo source (removed round 132, slice B):
 * its unofficial suggestion endpoint and Amazon-hosted images
 * are gone from this chain entirely — the sources above are
 * the only ones, credited in THIRD_PARTY_NOTICES.md / NOTICE.
 *
 * Deliberately NOT used: TMDB / TheTVDB / Fanart (API keys)
 * and Openverse —
 * its anonymous quota was already throttled from a shared egress
 * when probed (2026-12-27, "expected available in 9706 seconds")
 * and its CC images need per-image photographer credit, which
 * the no-in-app-licence rule cannot carry. Attribution for the
 * sources used lives in THIRD_PARTY_NOTICES.md / NOTICE only.
 *
 * Wrong-match guards (a wrong face is worse than the initial
 * circle): the returned page title must equal the requested
 * name after normalisation (redirects to a differently-titled
 * page are rejected), disambiguation / list pages are rejected,
 * and the page's short description must read as a person
 * (profession keyword or "(born …" / «زادهٔ»). A categories-based
 * person check is not feasible in the batch request — MediaWiki
 * shares `cllimit` across all titles in one query (probed: a
 * 2-title query spent the whole limit on the first page), so
 * the description is the person check. TVMaze results must
 * match the name exactly too. Anything that fails a guard
 * falls through to the next source, then to the initial circle.
 *
 * Caching: resolved URLs (and definitive no-photo answers) are
 * kept in memory and in `cacheDir/person-photo-cache-v6.json`
 * (v6 since the Wikidata/Commons/Open Library fallbacks:
 * older negatives were recorded before those sources existed
 * and must not keep hiding photos they can now find)
 * (30 days positive / 7 days negative, at most
 * [PERSON_PHOTO_CACHE_MAX_ENTRIES] entries, oldest dropped);
 * the image bytes themselves ride Coil's existing memory +
 * disk cache (the app-wide loader's bounded caches in
 * NamaPlayApp, same as posters). A network failure is never
 * negative-cached.
 *
 * Round 132 (slices B+C) — low volume, like posters: the card
 * (96×128dp) and the person header's round photo (40dp) never
 * download or decode a full-size photo. Both display
 * [personPhotoThumbnailUrl] — the 250px Wikimedia thumbnail
 * exactly as the API returned it, so the header reuses the
 * card's cached bytes instead of fetching a second size —
 * through a Coil request sized to the display box in px,
 * exactly as the details poster does. Only an explicit tap
 * on the header photo opens the shared fullscreen viewer,
 * and even then only on [personPhotoDisplayUrl] — a bounded
 * standard-width thumbnail, never the original file (the
 * original is not a display or default-download URL at all;
 * see the round-137 size table at [personPhotoThumbnailUrl]).
 *
 * Wikimedia serves thumbnails ONLY at its standard widths
 * (20/40/60/120/250/330/500/960/1280/1920/3840); a
 * hand-rewritten width such as 320px or 800px is answered
 * HTTP 400 (verified against MediaWiki's common-thumbnail-
 * sizes list, round 132 — Claude's diagnosis, confirmed).
 * So the lookup asks for `pithumbsize=250` and every other
 * size below is likewise a standard width rebuilt from the
 * file path, never an invented width and never the
 * `upload.wikimedia.org` original.
 */

/** One details visit spends at most this many TVMaze lookups. */
internal const val TVMAZE_LOOKUP_CAP = 20

/**
 * Round 132 (slice B): width of the person-photo thumbnail
 * every small display shares (cast card 96dp wide, person
 * header 40dp round photo). 250 is a Wikimedia standard
 * thumbnail width (320 is not — a rewritten 320px URL is
 * HTTP 400); it is the `pithumbsize` the Wikipedia lookup
 * requests, so card/header share one Coil disk entry.
 */
internal const val PERSON_PHOTO_THUMB_WIDTH_PX = 250

/**
 * Fullscreen display width for a Wikimedia JPEG (round 137,
 * tightened after Jason reported fullscreen still did not
 * feel low-volume): 330px, the next standard width above
 * the 250px thumbnail. The 250px JPEGs HEAD-sampled
 * 2026-12-28 ran 16-31 KB (20 actors); at equal aspect and
 * quality bytes scale roughly with pixel area, so 330px
 * estimates ~28-54 KB — the poster-thumbnail volume
 * (<=480x720, 43-49 KB in the round-52 live sample) —
 * where the old 500px display estimated ~64-124 KB, about
 * 2.3x the 330px file. Estimates, not a byte guarantee:
 * the width is the cap, and no larger file is fetched for
 * display however the photo compresses.
 */
internal const val PERSON_PHOTO_DISPLAY_WIDTH_PX = 330

/**
 * Fullscreen display width when the source is not JPEG
 * (PNG/GIF/TIFF/SVG/WebP converted to JPEG): the
 * `.png.jpg`-style conversion answers HTTP 400 at 250/330px
 * and serves only at 120/500/960px (verified live, round
 * 137), so 500px is the smallest serving converted width
 * above the 120px thumbnail — there is no 330px option to
 * pick for these files.
 */
internal const val PERSON_PHOTO_DISPLAY_CONVERTED_WIDTH_PX = 500

/**
 * Higher-quality width, ONLY the explicit «کیفیت بالاتر»
 * download/share/copy choice (its real size is probed and
 * shown before it is fetched): 960px Wikimedia.
 */
internal const val PERSON_PHOTO_LARGER_WIDTH_PX = 960

/** Cap on resolved-URL cache entries (memory + disk JSON). */
internal const val PERSON_PHOTO_CACHE_MAX_ENTRIES = 500

/** Largest person-photo cache file read back (500 short URLs). */
internal const val PERSON_PHOTO_CACHE_MAX_FILE_BYTES = 4L * 1024 * 1024

private const val POSITIVE_TTL_MS = 30L * 24 * 60 * 60 * 1000
private const val NEGATIVE_TTL_MS = 7L * 24 * 60 * 60 * 1000

/**
 * Name normalisation for exact-match comparisons only (never
 * for display): case, diacritics, Arabic-script letter variants
 * and ZWNJ differences must not split one person into two, and
 * punctuation/extra spaces are ignored. «تام کروز» vs a Latin
 * spelling still differ — scripts are never transliterated.
 */
internal fun normalizePersonName(name: String): String {
    val decomposed = Normalizer.normalize(name, Normalizer.Form.NFD)
    val sb = StringBuilder()
    for (ch in decomposed) {
        when {
            Character.getType(ch) == Character.NON_SPACING_MARK.toInt() -> Unit
            ch == 'ي' || ch == 'ى' -> sb.append('ی')
            ch == 'ك' -> sb.append('ک')
            ch == 'ة' -> sb.append('ه')
            ch == 'ؤ' -> sb.append('و')
            ch == 'إ' || ch == 'أ' -> sb.append('ا')
            ch == '‌' || ch == ' ' -> sb.append(' ')
            ch.isLetterOrDigit() || ch == ' ' -> sb.append(ch.lowercaseChar())
            ch == '-' || ch == '\'' || ch == '’' -> sb.append(' ')
            else -> Unit
        }
    }
    return sb.toString().replace(Regex("""\s+"""), " ").trim()
}

/** True when [name] is written in Persian/Arabic script (its
 * photo lookup goes to fa.wikipedia; TVMaze names are Latin). */
internal fun isPersianScriptName(name: String): Boolean =
    name.any { it in '؀'..'ۿ' } &&
        name.none { it in 'A'..'Z' || it in 'a'..'z' }

/**
 * Exact-title guard: the page [title] must be the requested
 * [name] itself — not a list, not a disambiguation page, and
 * not a parenthetically-qualified different topic («John Smith
 * (actor)» is rejected unless the credit itself carries the
 * qualifier: guessing which John Smith would risk a wrong face).
 */
internal fun isExactPersonTitle(name: String, title: String): Boolean {
    val t = title.trim()
    if (t.isEmpty()) return false
    val lower = t.lowercase()
    if (lower.startsWith("list of ") || lower.startsWith("فهرست ") ||
        "(disambiguation)" in lower || "ابهام‌زدایی" in t ||
        "ابهام زدایی" in t
    ) return false
    if ('(' in t && '(' !in name) return false
    return normalizePersonName(t) == normalizePersonName(name)
}

private val PERSON_DESCRIPTION_KEYWORDS = listOf(
    // English short descriptions ("American actor and film
    // producer (born 1962)").
    "actor", "actress", "director", "filmmaker", "screenwriter",
    "writer", "producer", "composer", "editor", "singer",
    "voice actor", "voice actress", "voice artist", "animator",
    "cinematographer", "presenter",
    "comedian", "musician", "artist", "(born",
    // Persian short descriptions («کارگردان و فیلم‌نامه‌نویس
    // ایرانی (زادهٔ ۱۳۵۱)»); ZWNJ variants collapse below.
    "بازیگر", "کارگردان", "نویسنده", "تهیه‌کننده", "تهیه کننده",
    "آهنگساز", "خواننده", "صداپیشه", "تدوینگر", "فیلم‌ساز",
    "فیلمساز", "زاده", "هنرمند", "مجری", "گوینده"
)

/**
 * Person check on a Wikipedia short description. An empty
 * description does NOT pass: the name falls through to TVMaze
 * and then to the initial circle rather than risking a
 * same-titled film/place page's poster as a "photo".
 */
internal fun isPersonDescription(description: String?): Boolean {
    if (description.isNullOrBlank()) return false
    val d = description.lowercase().replace('‌', ' ')
    // Round 130 census: Latin keywords match on word boundaries
    // only — a bare substring let "voice" pass a film page
    // ("…featuring the voices of…") and "actor" hide inside
    // unrelated words. Persian keywords keep substring matching
    // (suffixes attach: بازیگران، کارگردانی).
    val words = d.split(Regex("[^a-z]+")).filter { it.isNotEmpty() }
    return PERSON_DESCRIPTION_KEYWORDS.any { keyword ->
        val k = keyword.replace('‌', ' ')
        if (k.all { it in 'a'..'z' || it == ' ' }) {
            val parts = k.split(' ')
            if (parts.size == 1) {
                parts[0] in words
            } else {
                words.windowed(parts.size).any { it == parts }
            }
        } else {
            k in d
        }
    }
}

/** Wikipedia batch query for [names] (≤50 titles) on [lang]. */
internal fun wikipediaPersonPhotoUrl(lang: String, names: List<String>): String {
    val titles = names.joinToString("|") {
        URLEncoder.encode(it.trim(), "UTF-8")
    }
    return "https://$lang.wikipedia.org/w/api.php?action=query" +
        "&format=json&formatversion=2&redirects=1" +
        "&prop=pageimages%7Cpageprops%7Cdescription" +
        "&piprop=thumbnail&pithumbsize=$PERSON_PHOTO_THUMB_WIDTH_PX" +
        "&titles=$titles"
}

/** TVMaze people search for one [name]. */
internal fun tvmazePersonSearchUrl(name: String): String =
    "https://api.tvmaze.com/search/people?q=" +
        URLEncoder.encode(name.trim(), "UTF-8")

/**
 * Map each final page title back to the name that asked for
 * it, following MediaWiki's normalised + redirect chains.
 */
private fun wikipediaTitleAliases(
    query: JSONObject,
    requested: List<String>
): Map<String, String> {
    val alias = HashMap<String, String>()
    requested.forEach { alias[it.trim()] = it }
    for (key in listOf("normalized", "redirects")) {
        query.optJSONArray(key)?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val from = o.optString("from")
                val to = o.optString("to")
                alias[from]?.let { alias[to] = it }
            }
        }
    }
    return alias
}

/**
 * fa.wikipedia langlink query for Persian [names] (at most 50
 * titles): each article's English counterpart title, the
 * bridge to en Wikipedia and TVMaze for a name fa Wikipedia
 * could not photo. `lllimit=500` because the limit is shared
 * across titles in one query; with `lllang=en` each page
 * contributes at most one link, so 50 titles stay far under.
 */
internal fun wikipediaEnglishLanglinkUrl(names: List<String>): String {
    val titles = names.joinToString("|") {
        URLEncoder.encode(it.trim(), "UTF-8")
    }
    return "https://fa.wikipedia.org/w/api.php?action=query" +
        "&format=json&formatversion=2&redirects=1" +
        "&prop=langlinks%7Cpageprops&lllang=en&lllimit=500" +
        "&titles=$titles"
}

/**
 * Parse a fa langlink response into requested Persian name to
 * English article title. Guards mirror the photo lookup: the
 * fa page must exist, must be the exact requested title (a
 * redirect to a differently-titled page is a different topic)
 * and must not be a disambiguation page. The English title
 * may carry a parenthetical qualifier (John Smith (actor)) —
 * that is the fa article itself disambiguating, so it is kept
 * for the en Wikipedia query; whether that en page is a
 * person is the photo parser's description guard. Names with
 * no fa article / no en langlink are absent.
 */
internal fun wikipediaEnglishTitlesFromJson(
    json: String,
    requested: List<String>
): Map<String, String> {
    val query = runCatching { JSONObject(json).optJSONObject("query") }
        .getOrNull() ?: return emptyMap()
    val alias = wikipediaTitleAliases(query, requested)
    val out = LinkedHashMap<String, String>()
    val pages = query.optJSONArray("pages") ?: return out
    for (i in 0 until pages.length()) {
        val page = pages.optJSONObject(i) ?: continue
        if (page.has("missing")) continue
        val title = page.optString("title")
        val name = alias[title] ?: continue
        if (page.optJSONObject("pageprops")
                ?.has("disambiguation") == true
        ) continue
        if (!isExactPersonTitle(name, title)) continue
        val links = page.optJSONArray("langlinks") ?: continue
        for (j in 0 until links.length()) {
            val link = links.optJSONObject(j) ?: continue
            if (link.optString("lang") != "en") continue
            // formatversion=2 carries "title"; the v1 "*" key
            // is accepted too so a format change cannot
            // silently drop the fallback.
            val english = link.optString("title").trim()
                .ifEmpty { link.optString("*").trim() }
            if (english.isNotEmpty()) out[name] = english
        }
    }
    return out
}

/**
 * The name TVMaze is queried with for a person whose English
 * title came from a langlink: a trailing parenthetical
 * qualifier (John Smith (actor)) is not part of the person's
 * name, and TVMaze's exact-name + single-person guards decide
 * whether the unqualified name is unambiguous. Returns null
 * when nothing Latin-script remains to query.
 */
internal fun tvmazeCandidateName(englishTitle: String): String? {
    val base = englishTitle.trim()
        .replace(Regex("""\s*\([^)]*\)\s*$"""), "").trim()
    val hasLatin = base.any { it in 'A'..'Z' || it in 'a'..'z' }
    return if (base.isNotEmpty() && hasLatin &&
        !isPersianScriptName(base)
    ) {
        base
    } else {
        null
    }
}

/**
 * Parse a Wikipedia batch response into requested-name → photo
 * URL, applying every guard. [requested] names that resolve to
 * a missing / disambiguation / differently-titled / non-person
 * page are simply absent from the result.
 */
internal fun wikipediaPhotosFromJson(
    json: String,
    requested: List<String>
): Map<String, String> {
    val query = runCatching { JSONObject(json).optJSONObject("query") }
        .getOrNull() ?: return emptyMap()
    val alias = wikipediaTitleAliases(query, requested)
    val out = LinkedHashMap<String, String>()
    val pages = query.optJSONArray("pages") ?: return out
    for (i in 0 until pages.length()) {
        val page = pages.optJSONObject(i) ?: continue
        if (page.has("missing")) continue
        val title = page.optString("title")
        val name = alias[title] ?: continue
        if (page.optJSONObject("pageprops")?.has("disambiguation") == true) {
            continue
        }
        if (!isExactPersonTitle(name, title)) continue
        if (!isPersonDescription(page.optString("description"))) continue
        val thumb = page.optJSONObject("thumbnail")
            ?.optString("source")?.trim().orEmpty()
        // Only Wikimedia's own thumbnail host: a page image
        // served from anywhere else is not the free page image
        // this lookup promises.
        // Round 130 census: some person pages lead with a
        // signature/autograph/logo file, not a face — that is
        // not a photo of the person; fall through instead.
        val thumbFile = thumb.substringAfterLast('/').lowercase()
        val notAFace = listOf(
            "signature", "autograph", "logo", "wordmark"
        ).any { it in thumbFile }
        if (!notAFace &&
            (thumb.startsWith("https://thumb.wikimedia.org/") ||
                thumb.startsWith("https://upload.wikimedia.org/"))
        ) {
            out[name] = thumb
        }
    }
    return out
}

/**
 * Parse a TVMaze people-search response: the image of the ONE
 * person whose name matches [name] exactly (normalised).
 * Fuzzy near-names are never accepted, and round 130: several
 * distinct exact-named people are ambiguous — no photo, never
 * the first same-named face (TVMaze used to take the
 * first exact match). The same person listed
 * twice (same id) is still one person.
 */
internal fun tvmazePhotoFromJson(json: String, name: String): String? {
    val arr = runCatching { org.json.JSONArray(json) }.getOrNull()
        ?: return null
    val exactIds = HashSet<Int>()
    var found: String? = null
    for (i in 0 until arr.length()) {
        val person = arr.optJSONObject(i)?.optJSONObject("person")
            ?: continue
        if (normalizePersonName(person.optString("name")) !=
            normalizePersonName(name)
        ) continue
        exactIds += person.optInt("id", -i - 1)
        val image = person.optJSONObject("image") ?: continue
        // Round 137: only the bounded medium_portrait variant
        // is ever resolved for display. TVMaze's "original" is
        // original_untouched (sampled up to ~1 MB and beyond);
        // it is derived later ONLY as the explicit higher-
        // quality download/share/copy choice, never displayed
        // or downloaded by default. A medium URL of any other
        // shape is rejected rather than trusted.
        val url = image.optString("medium").trim()
        if (url.startsWith(
                "https://static.tvmaze.com/uploads/images/" +
                    "medium_portrait/"
            )
        ) {
            found = url
        }
    }
    return if (exactIds.size == 1) found else null
}

/**
 * Alternative fallback sources (keyless, verified live
 * 2027-01-01), tried after Wikipedia/Wikimedia and TVMaze:
 *
 * 4. Wikidata — `wbsearchentities` for the exact label, then
 *    the entity's claims: it must be a human (P31 = Q5) with
 *    an image (P18); the file's bounded thumbnail comes from
 *    the Commons imageinfo query below. Covers people whose
 *    Wikipedia article has no pageimage but whose Wikidata
 *    item carries a photo.
 * 5. Wikimedia Commons — file search restricted to the exact
 *    name at the start of the file title (`intitle:"Name"`),
 *    JPEG/PNG only, first such file; its 250px thumbnail.
 *    Covers photos that exist on Commons without being any
 *    article's pageimage.
 * 6. Open Library — author search (writers/screenwriters);
 *    exactly one exact-name author with a photo id, served
 *    as the bounded `-M` cover image. Several exact-named
 *    authors are ambiguous and yield no photo.
 *
 * The same wrong-face guards apply throughout: exact name,
 * single candidate, person check where the source offers one.
 */

/** Wikidata entity search for [name] (exact label preferred). */
internal fun wikidataSearchUrl(name: String, lang: String): String =
    "https://www.wikidata.org/w/api.php?action=wbsearchentities" +
        "&search=" + URLEncoder.encode(name.trim(), "UTF-8") +
        "&language=$lang&format=json&limit=5"

/** The ONE exact-label entity id in a Wikidata search, or null. */
internal fun wikidataEntityIdFromJson(json: String, name: String): String? {
    val arr = runCatching {
        JSONObject(json).optJSONArray("search")
    }.getOrNull() ?: return null
    val ids = HashSet<String>()
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val label = o.optString("label")
        if (normalizePersonName(label) != normalizePersonName(name)) {
            continue
        }
        // The description must also read as a person when present.
        val description = o.optString("description")
        if (description.isNotBlank() &&
            !isPersonDescription(description)
        ) continue
        o.optString("id").takeIf { it.isNotBlank() }?.let { ids += it }
    }
    return ids.singleOrNull()
}

/** Wikidata claims (instance-of + image) for entity [id]. */
internal fun wikidataClaimsUrl(id: String): String =
    "https://www.wikidata.org/w/api.php?action=wbgetclaims" +
        "&entity=" + URLEncoder.encode(id, "UTF-8") +
        "&property=P31%7CP18&format=json"

/**
 * The P18 image file name from Wikidata claims, only when the
 * entity is a human (P31 contains Q5); otherwise null.
 */
internal fun wikidataImageFileFromJson(json: String): String? {
    val claims = runCatching {
        JSONObject(json).optJSONObject("claims")
    }.getOrNull() ?: return null
    val p31 = claims.optJSONArray("P31") ?: return null
    var human = false
    for (i in 0 until p31.length()) {
        val id = p31.optJSONObject(i)
            ?.optJSONObject("mainsnak")
            ?.optJSONObject("datavalue")
            ?.optJSONObject("value")
            ?.optString("id")
        if (id == "Q5") human = true
    }
    if (!human) return null
    val p18 = claims.optJSONArray("P18") ?: return null
    for (i in 0 until p18.length()) {
        val file = p18.optJSONObject(i)
            ?.optJSONObject("mainsnak")
            ?.optJSONObject("datavalue")
            ?.optString("value")
            ?.trim()
        if (!file.isNullOrBlank()) return file
    }
    return null
}

/** Commons imageinfo (bounded thumbnail) for one file [title]. */
internal fun commonsImageInfoUrl(fileTitle: String): String =
    "https://commons.wikimedia.org/w/api.php?action=query" +
        "&format=json&formatversion=2&prop=imageinfo" +
        "&iiprop=url%7Cmime&iiurlwidth=$PERSON_PHOTO_THUMB_WIDTH_PX" +
        "&titles=" + URLEncoder.encode(fileTitle, "UTF-8")

/** Commons file search: exact [name] at the file title's start. */
internal fun commonsSearchUrl(name: String): String =
    "https://commons.wikimedia.org/w/api.php?action=query" +
        "&format=json&formatversion=2&generator=search" +
        "&gsrnamespace=6&gsrlimit=10&prop=imageinfo" +
        "&iiprop=url%7Cmime&iiurlwidth=$PERSON_PHOTO_THUMB_WIDTH_PX" +
        "&gsrsearch=" + URLEncoder.encode(
            "intitle:\"${name.trim()}\" filetype:bitmap", "UTF-8"
        )

/**
 * The bounded thumbnail from a Commons imageinfo/search
 * response. With [name] given (search), the file title must
 * start with the exact name followed by a separator, so a
 * group/event photo merely mentioning the person later in
 * its title is not taken; JPEG/PNG only.
 */
internal fun commonsPhotoFromJson(json: String, name: String? = null): String? {
    val pages = runCatching {
        JSONObject(json).optJSONObject("query")
            ?.optJSONArray("pages")
    }.getOrNull() ?: return null
    var best: Pair<Int, String>? = null
    for (i in 0 until pages.length()) {
        val page = pages.optJSONObject(i) ?: continue
        if (name != null) {
            val title = page.optString("title")
                .removePrefix("File:").trim()
            val base = title.substringBeforeLast('.')
            val normalizedBase = normalizePersonName(base)
            val normalizedName = normalizePersonName(name)
            if (normalizedBase != normalizedName &&
                !normalizedBase.startsWith("$normalizedName ")
            ) continue
        }
        val info = page.optJSONArray("imageinfo")
            ?.optJSONObject(0) ?: continue
        val mime = info.optString("mime")
        if (mime != "image/jpeg" && mime != "image/png") continue
        val thumb = info.optString("thumburl").trim()
            .substringBefore('?')
        if (!thumb.startsWith("https://thumb.wikimedia.org/")) continue
        val index = page.optInt("index", i)
        if (best == null || index < best.first) best = index to thumb
    }
    return best?.second
}

/** Open Library author search for [name]. */
internal fun openLibraryAuthorSearchUrl(name: String): String =
    "https://openlibrary.org/search/authors.json?fields=name,key,photos&q=" +
        URLEncoder.encode(name.trim(), "UTF-8")

/**
 * The bounded author photo from an Open Library search:
 * exactly one exact-name author carrying a photo id.
 */
internal fun openLibraryPhotoFromJson(json: String, name: String): String? {
    val docs = runCatching {
        JSONObject(json).optJSONArray("docs")
    }.getOrNull() ?: return null
    val keys = HashSet<String>()
    var found: String? = null
    for (i in 0 until docs.length()) {
        val doc = docs.optJSONObject(i) ?: continue
        if (normalizePersonName(doc.optString("name")) !=
            normalizePersonName(name)
        ) continue
        keys += doc.optString("key").ifBlank { "doc-$i" }
        val photos = doc.optJSONArray("photos") ?: continue
        for (j in 0 until photos.length()) {
            val id = photos.optLong(j, -1L)
            if (id > 0) {
                found = "https://covers.openlibrary.org/a/id/$id-M.jpg"
                break
            }
        }
    }
    return if (keys.size == 1) found else null
}

/**
 * Round 137 — every person-photo size is bounded BEFORE any
 * download, like posters (whose shown file is a <=480x720
 * thumbnail, never the original):
 *
 * - [personPhotoThumbnailUrl]: cast card + person header.
 *   Wikimedia JPEG 250px (HEAD-sampled 2026-12-28, 20 actors:
 *   16-31 KB); PNG/GIF/TIFF/SVG/WebP converted to JPEG at
 *   120px — the `.png.jpg` conversion answers HTTP 400 at
 *   250/330px but serves a small JPEG at 120/500/960px
 *   (verified live), so the old round-135 250px conversion
 *   was a broken image, not a small one. TVMaze
 *   medium_portrait (sampled 9-14 KB).
 * - [personPhotoDisplayUrl]: fullscreen display, 330px
 *   Wikimedia JPEG ([PERSON_PHOTO_DISPLAY_WIDTH_PX],
 *   estimated ~28-54 KB from the sampled 250px sizes —
 *   poster-thumbnail volume), 500px for a non-JPEG source
 *   (the conversion serves no 330px, see
 *   [PERSON_PHOTO_DISPLAY_CONVERTED_WIDTH_PX]), or TVMaze
 *   medium_portrait (its only bounded variant, and the
 *   same URL the card/header already cached, so TVMaze
 *   fullscreen fetches nothing new). Never the original.
 * - [personPhotoLargerUrl]: ONLY the explicit higher-quality
 *   download/share/copy choice in the fullscreen viewer,
 *   with its real size probed and shown first: 960px
 *   Wikimedia, or TVMaze original_untouched (TVMaze serves
 *   no intermediate size; original_portrait is HTTP 404,
 *   verified live — the old fullscreen URL was broken).
 *
 * Leaks closed (the ~3 MB reports): a Wikimedia original URL
 * the API handed back was displayed as-is — now a standard
 * thumbnail is constructed from it; TVMaze's
 * original_untouched fallback passed through unchanged — now
 * rejected at parse time; any unrecognised URL returns ""
 * (no photo) instead of being downloaded unbounded.
 */
internal fun personPhotoThumbnailUrl(url: String): String =
    personPhotoSizedUrl(url, thumb = true)

internal fun personPhotoDisplayUrl(url: String): String =
    personPhotoSizedUrl(url, thumb = false, larger = false)

internal fun personPhotoLargerUrl(url: String): String =
    personPhotoSizedUrl(url, thumb = false, larger = true)

private fun personPhotoSizedUrl(
    url: String,
    thumb: Boolean,
    larger: Boolean = false
): String {
    val trimmed = url.trim().substringBefore('?').substringBefore('#')
    if (trimmed.startsWith("https://covers.openlibrary.org/a/id/") &&
        trimmed.endsWith("-M.jpg")
    ) {
        // Already the bounded medium author photo; Open
        // Library serves no larger bounded variant we trust.
        return trimmed
    }
    if (trimmed.startsWith("https://static.tvmaze.com/")) {
        val medium = trimmed.replace(
            "/original_untouched/", "/medium_portrait/"
        ).replace("/original_portrait/", "/medium_portrait/")
        if ("/uploads/images/medium_portrait/" !in medium) return ""
        return if (larger) {
            medium.replace(
                "/medium_portrait/", "/original_untouched/"
            )
        } else {
            medium
        }
    }
    val parts = wikimediaFileParts(trimmed) ?: return ""
    val (wiki, a, ab, file) = parts
    val lower = file.lowercase()
    val isJpeg = lower.endsWith(".jpg") || lower.endsWith(".jpeg")
    val convertible = isJpeg || lower.endsWith(".png") ||
        lower.endsWith(".gif") || lower.endsWith(".tif") ||
        lower.endsWith(".tiff") || lower.endsWith(".svg") ||
        lower.endsWith(".webp")
    if (!convertible) return ""
    val width = when {
        thumb && isJpeg -> PERSON_PHOTO_THUMB_WIDTH_PX
        thumb -> 120
        larger -> PERSON_PHOTO_LARGER_WIDTH_PX
        isJpeg -> PERSON_PHOTO_DISPLAY_WIDTH_PX
        else -> PERSON_PHOTO_DISPLAY_CONVERTED_WIDTH_PX
    }
    val thumbName = if (isJpeg) {
        "${width}px-$file"
    } else {
        "${width}px-$file.jpg"
    }
    return "https://thumb.wikimedia.org/wikipedia/$wiki/thumb/" +
        "$a/$ab/$file/$thumbName"
}

/**
 * Wiki, hash dirs and file name behind any Wikimedia person
 * URL — thumbnail (`.../thumb/a/ab/File.jpg/250px-File.jpg`,
 * either host) or original (`upload.../a/ab/File.jpg`) — or
 * null for anything else. Percent-encoding is preserved
 * byte-identical; only the size segment is ever rebuilt.
 */
private fun wikimediaFileParts(
    url: String
): List<String>? {
    val path = when {
        url.startsWith("https://thumb.wikimedia.org/") ->
            url.removePrefix("https://thumb.wikimedia.org/")
        url.startsWith("https://upload.wikimedia.org/") ->
            url.removePrefix("https://upload.wikimedia.org/")
        else -> return null
    }
    val segments = path.split('/').filter { it.isNotEmpty() }
    if (segments.size < 5 || segments[0] != "wikipedia") return null
    val wiki = segments[1]
    val rest = if (segments[2] == "thumb") {
        segments.drop(3)
    } else {
        segments.drop(2)
    }
    // rest = a/ab/File[/<width>px-...]
    if (rest.size !in 3..4) return null
    if (rest.size == 4 &&
        !Regex("""\d+px-.*""").matches(rest[3])
    ) return null
    return listOf(wiki, rest[0], rest[1], rest[2])
}

/**
 * Resolves person photos with the memory + disk cache described
 * above. One resolve at a time (a second details screen opening
 * mid-flight waits, then reads the warm cache).
 */
object PersonPhotoRepository {

    private data class Entry(val url: String?, val atMs: Long)

    private val memory = HashMap<String, Entry>()
    private var diskLoaded = false
    private val mutex = Mutex()

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    /**
     * Photo URLs for [names] (only the names that have one).
     * Never throws: any failure leaves that name on its initial
     * circle.
     */
    suspend fun resolve(
        context: Context,
        names: List<String>,
        onPartial: (Map<String, String>) -> Unit = {}
    ): Map<String, String> {
        val wanted = names.map { it.trim() }
            .filter { it.isNotEmpty() }.distinct()
        if (wanted.isEmpty()) return emptyMap()
        return mutex.withLock {
            withContext(Dispatchers.IO) {
                resolveLocked(context, wanted, onPartial)
            }
        }
    }

    private fun resolveLocked(
        context: Context,
        wanted: List<String>,
        onPartial: (Map<String, String>) -> Unit = {}
    ): Map<String, String> {
        loadDisk(context)
        val now = System.currentTimeMillis()
        val out = LinkedHashMap<String, String>()
        val pending = ArrayList<String>()
        for (name in wanted) {
            val entry = memory[name]
            val fresh = entry != null && now - entry.atMs <
                if (entry.url != null) POSITIVE_TTL_MS else NEGATIVE_TTL_MS
            if (fresh) {
                entry?.url?.let { out[name] = it }
            } else {
                pending += name
            }
        }
        if (out.isNotEmpty()) onPartial(LinkedHashMap(out))
        if (pending.isEmpty()) return out

        // 1) Wikipedia, batched by script/language.
        val wikiAnswered = HashSet<String>()
        var dirty = false
        val byLang = pending.groupBy {
            if (isPersianScriptName(it)) "fa" else "en"
        }
        for ((lang, names) in byLang) {
            for (chunk in names.chunked(50)) {
                val body = fetch(wikipediaPersonPhotoUrl(lang, chunk))
                    ?: continue
                wikiAnswered += chunk
                dirty = true
                val found = wikipediaPhotosFromJson(body, chunk)
                for ((name, url) in found) {
                    memory[name] = Entry(url, now)
                    out[name] = url
                }
            }
        }

        // Round 137: show what Wikipedia already resolved
        // instead of waiting for every TVMaze lookup below.
        if (out.isNotEmpty()) onPartial(LinkedHashMap(out))

        // 2) Persian names fa Wikipedia could not photo: the
        //    fa article's English langlink, then that exact
        //    title on en Wikipedia under the same guards.
        //    englishTitles also feeds the TVMaze step below.
        val englishTitles = HashMap<String, String>()
        val langlinkAnswered = HashSet<String>()
        val englishWikiAnswered = HashSet<String>()
        val persianPending = pending.filter {
            it !in out && isPersianScriptName(it)
        }
        for (chunk in persianPending.chunked(50)) {
            val body = fetch(wikipediaEnglishLanglinkUrl(chunk))
                ?: continue
            langlinkAnswered += chunk
            dirty = true
            englishTitles +=
                wikipediaEnglishTitlesFromJson(body, chunk)
        }
        val englishWanted = persianPending
            .mapNotNull { englishTitles[it] }.distinct()
        for (chunk in englishWanted.chunked(50)) {
            val body = fetch(wikipediaPersonPhotoUrl("en", chunk))
                ?: continue
            englishWikiAnswered += chunk
            dirty = true
            val found = wikipediaPhotosFromJson(body, chunk)
            for (name in persianPending) {
                val url = englishTitles[name]?.let { found[it] }
                    ?: continue
                memory[name] = Entry(url, now)
                out[name] = url
            }
        }

        if (out.isNotEmpty()) onPartial(LinkedHashMap(out))

        // 3) TVMaze for the names still photo-less,
        //    sequentially and capped: Latin names as written,
        //    Persian names under their English langlink title.
        var tvmazeSpent = 0
        val tvmazeAnswered = HashSet<String>()
        for (name in pending) {
            if (name in out) continue
            val candidate = if (isPersianScriptName(name)) {
                englishTitles[name]?.let { tvmazeCandidateName(it) }
            } else {
                name
            } ?: continue
            if (tvmazeSpent >= TVMAZE_LOOKUP_CAP) continue
            tvmazeSpent++
            val body = fetch(tvmazePersonSearchUrl(candidate))
                ?: continue
            tvmazeAnswered += name
            val url = tvmazePhotoFromJson(body, candidate)
            if (url != null) {
                memory[name] = Entry(url, now)
                dirty = true
                out[name] = url
                onPartial(LinkedHashMap(out))
            }
        }

        // 4-6) Alternative fallbacks for the names still
        // photo-less: Wikidata (P18 of a human entity),
        // Wikimedia Commons (exact-name file), Open Library
        // (authors). Sequential and capped like TVMaze; the
        // candidate is the Latin name (English langlink title
        // for Persian names), except Wikidata/Commons which
        // also answer Persian labels directly.
        val altAnswered = HashSet<String>()
        var altSpent = 0
        for (name in pending) {
            if (name in out) continue
            if (altSpent >= TVMAZE_LOOKUP_CAP) continue
            val persian = isPersianScriptName(name)
            val candidate = if (persian) {
                englishTitles[name]?.let { tvmazeCandidateName(it) }
            } else {
                name
            }
            altSpent++
            var answered = true
            var url: String? = null

            // 4) Wikidata.
            val wdName = candidate ?: name
            val wdLang = if (persian && candidate == null) "fa" else "en"
            val searchBody = fetch(wikidataSearchUrl(wdName, wdLang))
            if (searchBody == null) {
                answered = false
            } else {
                val entityId = wikidataEntityIdFromJson(searchBody, wdName)
                if (entityId != null) {
                    val claimsBody = fetch(wikidataClaimsUrl(entityId))
                    if (claimsBody == null) {
                        answered = false
                    } else {
                        val file = wikidataImageFileFromJson(claimsBody)
                        if (file != null) {
                            val infoBody = fetch(
                                commonsImageInfoUrl("File:$file")
                            )
                            if (infoBody == null) {
                                answered = false
                            } else {
                                url = commonsPhotoFromJson(infoBody)
                            }
                        }
                    }
                }
            }

            // 5) Wikimedia Commons exact-name file.
            if (url == null && candidate != null) {
                val body = fetch(commonsSearchUrl(candidate))
                if (body == null) {
                    answered = false
                } else {
                    url = commonsPhotoFromJson(body, candidate)
                }
            }

            // 6) Open Library author photo.
            if (url == null && candidate != null) {
                val body = fetch(openLibraryAuthorSearchUrl(candidate))
                if (body == null) {
                    answered = false
                } else {
                    url = openLibraryPhotoFromJson(body, candidate)
                }
            }

            if (answered) altAnswered += name
            if (url != null) {
                memory[name] = Entry(url, now)
                dirty = true
                out[name] = url
                onPartial(LinkedHashMap(out))
            }
        }

        // Negative-cache only when every applicable source
        // definitively answered — a capped or failed source
        // leaves the name for the next visit instead of
        // hiding its photo for the negative TTL. For a
        // Persian name that means fa Wikipedia, the langlink
        // query, en Wikipedia when a langlink title exists,
        // and TVMaze when a Latin candidate exists.
        for (name in pending) {
            if (name in out || name !in wikiAnswered) continue
            val answered = name in altAnswered && if (isPersianScriptName(name)) {
                val english = englishTitles[name]
                name in langlinkAnswered &&
                    (english == null ||
                        english in englishWikiAnswered) &&
                    (english == null ||
                        tvmazeCandidateName(english) == null ||
                        name in tvmazeAnswered)
            } else {
                name in tvmazeAnswered
            }
            if (answered) {
                memory[name] = Entry(null, now)
                dirty = true
            }
        }
        if (dirty) saveDisk(context)
        return out
    }

    private fun fetch(url: String): String? = runCatching {
        val request = Request.Builder()
            .url(url)
            // Wikimedia requires a descriptive User-Agent and
            // 403s generic ones (see NamaPlayApp); TVMaze is
            // happy with the same header.
            .header(
                "User-Agent",
                "NamaPlay/1.0 (Android; https://github.com/namaplay/NamaPlay)"
            )
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            if (response.isSuccessful) response.body?.string() else null
        }
    }.getOrNull()

    /**
     * Round 132 (slice C): the URL cache is bounded — past
     * [PERSON_PHOTO_CACHE_MAX_ENTRIES] the oldest entries
     * (positive or negative) drop out, so the in-memory map
     * and the disk JSON never grow without limit.
     */
    private fun pruneCache() {
        if (memory.size <= PERSON_PHOTO_CACHE_MAX_ENTRIES) return
        val oldest = memory.entries
            .sortedBy { it.value.atMs }
            .take(memory.size - PERSON_PHOTO_CACHE_MAX_ENTRIES)
            .map { it.key }
        oldest.forEach { memory.remove(it) }
    }

    private fun cacheFile(context: Context): File =
        File(context.cacheDir, "person-photo-cache-v6.json")

    /**
     * One cached entry as it may be trusted: a blank URL is
     * the stored negative answer; a non-blank one must be a
     * bounded-size photo URL this repository itself could
     * have resolved (Wikimedia/TVMaze hosts — a legacy v5
     * file from before a source was removed, or a corrupt
     * entry like the literal "null" optString returns for
     * JSON null, must not be served as a photo). A missing/
     * future timestamp is not fresh evidence either.
     * Null = drop the entry and re-resolve. Pure.
     */
    internal fun validatedCacheEntry(
        url: String?,
        atMs: Long,
        nowMs: Long
    ): Pair<String?, Long>? {
        if (atMs <= 0L || atMs > nowMs) return null
        val clean = url?.trim().orEmpty()
        if (clean.isEmpty()) return null to atMs
        val trusted = clean.startsWith("https://thumb.wikimedia.org/") ||
            clean.startsWith("https://upload.wikimedia.org/") ||
            clean.startsWith("https://static.tvmaze.com/") ||
            clean.startsWith("https://covers.openlibrary.org/")
        return if (trusted) clean to atMs else null
    }

    private fun loadDisk(context: Context) {
        if (diskLoaded) return
        diskLoaded = true
        runCatching {
            val file = cacheFile(context)
            if (!file.isFile) return
            // Bounded read: the cache holds at most
            // PERSON_PHOTO_CACHE_MAX_ENTRIES short URLs, so
            // anything larger is corrupt/foreign and is
            // dropped (cacheDir is disposable) instead of
            // being read whole into memory on a details open.
            if (file.length() > PERSON_PHOTO_CACHE_MAX_FILE_BYTES) {
                file.delete()
                return
            }
            val root = JSONObject(file.readText())
            val now = System.currentTimeMillis()
            val keys = root.keys()
            while (keys.hasNext()) {
                val name = keys.next()
                if (name.isBlank()) continue
                val o = root.optJSONObject(name) ?: continue
                val validated = validatedCacheEntry(
                    if (o.isNull("u")) null else o.optString("u"),
                    o.optLong("t"),
                    now
                ) ?: continue
                memory[name] = Entry(validated.first, validated.second)
            }
            pruneCache()
        }
    }

    private fun saveDisk(context: Context) {
        pruneCache()
        runCatching {
            val root = JSONObject()
            for ((name, entry) in memory) {
                root.put(
                    name,
                    JSONObject()
                        .put("u", entry.url ?: "")
                        .put("t", entry.atMs)
                )
            }
            // Temp + rename: a process kill mid-write used
            // to truncate the cache file (next load then
            // discarded every entry and re-resolved).
            val file = cacheFile(context)
            val temp = File(file.parentFile, file.name + ".tmp")
            temp.writeText(root.toString())
            if (!temp.renameTo(file)) {
                temp.delete()
                file.writeText(root.toString())
            }
        }
    }
}
