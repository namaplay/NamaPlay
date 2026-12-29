package com.namaplay.app.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.namaplay.app.R
import com.namaplay.app.data.repository.PersonPhotoRepository
import com.namaplay.app.data.repository.personPhotoThumbnailUrl
import com.namaplay.app.data.repository.normalizePersonName
import com.namaplay.app.navigation.CreditKind
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.localizeTitleDigits

/**
 * Round 129 (addition, Jason's video) — ONE unified
 * «دست‌اندرکاران» / Cast & Crew section on the movie and series
 * details screens, replacing the separate per-field credit chip
 * rows (بازیگران / کارگردان / نویسنده … each with its own label
 * and pill slider). Every person parsed from the description
 * appears once, in a horizontally scrolling frameless item:
 * photo (Wikipedia, then TVMaze — see PersonPhoto.kt; the
 * initial placeholder until/if a photo resolves — never a
 * fake face), name in its
 * original script, and the role label(s) underneath
 * (بازیگر/کارگردان/نویسنده… / Actor/Director/Writer…). A person
 * credited in several fields (director + writer, actor +
 * producer) is one card with the roles combined. Round 130:
 * tapping a card opens the dedicated person-results screen
 * (same filtered-grid screen type as a genre tap), NOT Explore.
 *
 * Fields whose value does not split cleanly into people keep
 * their old text row in the info card — the merge only ever
 * consumes the fields [splitCreditNames] already accepted, so
 * no credit is lost or garbled by the unification.
 */

/** The role one credit field names, finer than [CreditKind]
 * (which only picks the results filter). Declaration order is
 * the display order when a person holds several roles, and the
 * section order (cast first, then director, creator, writer…). */
internal enum class PersonRole {
    ACTOR, VOICE_ACTOR, DIRECTOR, CREATOR, WRITER,
    PRODUCER, COMPOSER, EDITOR, TRANSLATOR, DUBBING_DIRECTOR
}

/**
 * Roles named by a credit field [label] — usually one, several
 * for a mixed label («نویسنده و کارگردان», «تهیه‌کننده و
 * نویسنده», "Writer & Director"): EVERY role the label names is
 * returned, in [PersonRole] order, so a mixed label never drops
 * a role or invents one (round 130 census: the old first-match
 * chain labelled «تهیه‌کننده و کارگردان» writer+director and
 * dropped the producer from «نویسنده و تهیه‌کننده»). Persian
 * labels are the catalogue's own; English labels ("Cast",
 * "Director", "Screenwriter" …) classify the same way for the
 * descriptions that carry them. This is the ONE classification:
 * [creditKindForLabel] derives the filter kind from it, so the
 * role shown on the card and the filter a tap applies can never
 * disagree. Empty for a non-credit label.
 */
internal fun personRolesForLabel(label: String): List<PersonRole> {
    val normalized = normalizedCreditLabel(label)
    val compact = normalized.replace(" ", "")
    val lower = normalized.lowercase()
    val words = lower.split(Regex("[^a-z]+")).filter { it.isNotEmpty() }
    fun startsWithAny(vararg prefixes: String): Boolean =
        prefixes.any {
            normalized.startsWith(it) ||
                compact.startsWith(it.replace(" ", ""))
        }
    fun containsAny(vararg parts: String): Boolean =
        parts.any { it in normalized || it.replace(" ", "") in compact }
    fun hasWord(vararg wanted: String): Boolean =
        wanted.any { it in words }

    val dubbingDirector = startsWithAny("مدیر دوبلاژ", "مدیران دوبلاژ") ||
        ("dubbing" in words && "director" in words)
    val voice = !dubbingDirector && (
        startsWithAny("صداپیشگان", "صدا پیشگان", "گویند", "دوبلور") ||
            hasWord("voice", "voices")
        )
    val roles = mutableListOf<PersonRole>()
    if (!voice && (
            startsWithAny(
                "ستارگان", "ستاره", "بازیگر", "سایر بازیگران",
                "هنرپیشه", "هنرپیشگان", "لیست بازیگران", "نام ستارگان",
                "نقش های اصلی", "نقش اصلی", "با بازی", "با هنرنمایی",
                "نقش آفرینان"
            ) || hasWord(
                "cast", "starring", "actor", "actors",
                "actress", "actresses", "star", "stars",
                "guest", "supporting"
            )
            )
    ) roles += PersonRole.ACTOR
    if (voice) roles += PersonRole.VOICE_ACTOR
    if (!dubbingDirector && (
            containsAny("کارگردان") ||
                hasWord("director", "directors", "directed")
            )
    ) roles += PersonRole.DIRECTOR
    if (containsAny("سازند", "خالق") ||
        hasWord(
            "creator", "creators", "created",
            "showrunner", "showrunners", "developed"
        )
    ) roles += PersonRole.CREATOR
    if (containsAny("نویس") ||
        hasWord(
            "writer", "writers", "screenwriter",
            "screenwriters", "screenplay", "written"
        )
    ) roles += PersonRole.WRITER
    if (containsAny("تهیه کنند") ||
        hasWord("producer", "producers", "produced")
    ) roles += PersonRole.PRODUCER
    if (containsAny("موسیقی", "آهنگساز") ||
        hasWord("composer", "composers", "music")
    ) roles += PersonRole.COMPOSER
    if (containsAny("تدوین") || hasWord("editor", "editors", "edited")) {
        roles += PersonRole.EDITOR
    }
    if (containsAny("مترجم") ||
        hasWord("translator", "translators")
    ) roles += PersonRole.TRANSLATOR
    if (dubbingDirector) roles += PersonRole.DUBBING_DIRECTOR
    return roles
}

/** One person in the unified section. [name] is shown and
 * searched (original script, never transliterated); [character]
 * is the played role from a "Name — Role" / «Name در نقش Role»
 * credit, shown after the role label. */
internal data class CastCrewPerson(
    val name: String,
    val roles: List<PersonRole>,
    val kind: CreditKind,
    val character: String? = null
)

/** Qualifiers that follow a name without being its character
 * (fa/en role words and the like). */
private val NON_CHARACTER_QUALIFIERS = setOf(
    "actor", "actress", "voice actor", "voice actress", "director",
    "creator", "writer", "screenwriter", "producer", "composer",
    "editor", "translator", "dubbing director",
    "بازیگر", "صداپیشه", "کارگردان", "سازنده", "نویسنده",
    "تهیه کننده", "تهیه‌کننده", "آهنگساز", "تدوینگر", "مترجم",
    "مدیر دوبلاژ"
)

/** The character side of a credit chip's display text, or null
 * when the chip is a plain name. */
internal fun creditCharacter(display: String): String? {
    val character = when {
        " — " in display -> display.substringAfter(" — ")
        " – " in display -> display.substringAfter(" – ")
        " در نقش " in display -> display.substringAfter(" در نقش ")
        display.endsWith(")") && " (" in display ->
            display.substringAfterLast(" (").removeSuffix(")")
        else -> return null
    }.trim().trimEnd(',', '،', ';', '؛')
    if (character.isEmpty()) return null
    // Round 130 census: a parenthetical qualifier is not a
    // character — "Name (actor)", «Name (کارگردان)»,
    // "Name (born 1962)" must not render as the played role.
    // The same guard covers a dash-joined role word.
    val bare = character.lowercase().trim('(', ')')
    if (bare in NON_CHARACTER_QUALIFIERS) return null
    // A parenthetical in the OTHER script with 2+ words is the
    // person's alternate-script name («تام کروز (Tom Cruise)»),
    // not a character — creditSearchName already searches by it.
    if (display.trimEnd().endsWith(")") && " (" in display) {
        val base = display.substringBefore(" (")
        fun script(text: String): Int = when {
            text.any { it in '؀'..'ۿ' } -> 1
            text.any { it in 'A'..'Z' || it in 'a'..'z' } -> 2
            else -> 0
        }
        if (character.split(' ').size >= 2 &&
            script(base) != 0 && script(character) != 0 &&
            script(base) != script(character)
        ) return null
    }
    if (bare.startsWith("born ") || bare.startsWith("زاده")) return null
    return character
}

/**
 * Display/search cleaning for one person's name (round 130
 * census): surrounding quotes/brackets/bullets and trailing
 * list punctuation are not part of the name — left in, they
 * become the card's initial, break the exact-title photo match
 * and pollute the filmography search. The name itself (script,
 * spelling, internal punctuation like "Michael C. Hall" /
 * "Jack Epps Jr.") is never touched.
 */
internal fun cleanPersonName(name: String): String =
    name.trim()
        .trim('"', '\'', '«', '»', '“', '”', '(', ')', '[', ']',
            '-', '•', '·', '*', ',', '،', ';', '؛')
        .trim()
        .replace(Regex("\\s+"), " ")
        .trim()

/**
 * The better spelling when the same person (same normalised
 * key) is credited twice: a capitalised Latin spelling beats an
 * all-lowercase one ("tom cruise" in one field, "Tom Cruise" in
 * another — the card and the photo lookup use the clean one);
 * otherwise the first spelling stands.
 */
internal fun preferredPersonName(first: String, later: String): String {
    fun allLowerLatin(name: String): Boolean =
        name.any { it in 'a'..'z' } && name.none { it in 'A'..'Z' }
    return if (allLowerLatin(first) && !allLowerLatin(later)) later else first
}

/**
 * Merge the per-field credit chips into one deduped person
 * list. [fields] is (field label, chips) in description order.
 * The same person in several fields (matched on the normalised
 * search name) becomes one card: roles union in [PersonRole]
 * order, the results-filter kind prefers ACTOR over DIRECTOR
 * over CREW, and the first character wins. The list is then
 * ordered cast-first by each person's highest role, stable
 * within a role, so billing order inside the cast is kept.
 */
internal fun mergeCastCrew(
    fields: List<Pair<String, List<CreditChip>>>
): List<CastCrewPerson> {
    val byKey = LinkedHashMap<String, CastCrewPerson>()
    for ((label, chips) in fields) {
        val roles = personRolesForLabel(label)
        val kind = creditKindForLabel(label) ?: continue
        for (chip in chips) {
            val key = normalizePersonName(chip.searchName)
            if (key.isEmpty()) continue
            val existing = byKey[key]
            byKey[key] = if (existing == null) {
                CastCrewPerson(
                    name = cleanPersonName(chip.searchName),
                    roles = roles,
                    kind = kind,
                    character = creditCharacter(chip.display)
                )
            } else {
                existing.copy(
                    name = preferredPersonName(
                        existing.name, cleanPersonName(chip.searchName)
                    ),
                    roles = (existing.roles + roles)
                        .distinct().sortedBy { it.ordinal },
                    kind = when {
                        CreditKind.ACTOR in listOf(existing.kind, kind) ->
                            CreditKind.ACTOR
                        CreditKind.DIRECTOR in listOf(existing.kind, kind) ->
                            CreditKind.DIRECTOR
                        else -> CreditKind.CREW
                    },
                    character = existing.character
                        ?: creditCharacter(chip.display)
                )
            }
        }
    }
    return byKey.values.sortedBy { person ->
        person.roles.minOfOrNull { it.ordinal } ?: Int.MAX_VALUE
    }
}

/** Role label resource (fa بازیگر/کارگردان/نویسنده…,
 * en Actor/Director/Writer…). */
private fun personRoleLabelRes(role: PersonRole): Int = when (role) {
    PersonRole.ACTOR -> R.string.person_role_actor
    PersonRole.VOICE_ACTOR -> R.string.person_role_voice_actor
    PersonRole.DIRECTOR -> R.string.person_role_director
    PersonRole.CREATOR -> R.string.person_role_creator
    PersonRole.WRITER -> R.string.person_role_writer
    PersonRole.PRODUCER -> R.string.person_role_producer
    PersonRole.COMPOSER -> R.string.person_role_composer
    PersonRole.EDITOR -> R.string.person_role_editor
    PersonRole.TRANSLATOR -> R.string.person_role_translator
    PersonRole.DUBBING_DIRECTOR -> R.string.person_role_dubbing_director
}

/**
 * The unified section: heading + horizontal frameless row.
 * The row follows the ambient layout direction — in the RTL
 * description section the first person sits at the right and
 * the row scrolls left; in English it starts at the left.
 * Photos resolve once per person list (memory/disk cached in
 * [PersonPhotoRepository], image bytes in Coil's caches) and
 * fade in over the initial placeholder.
 */
@Composable
internal fun CastCrewSection(
    people: List<CastCrewPerson>,
    onCreditClick: ((String, CreditKind) -> Unit)?,
    modifier: Modifier = Modifier
) {
    if (people.isEmpty()) return
    val context = LocalContext.current
    var photos by remember(people) {
        mutableStateOf<Map<String, String>>(emptyMap())
    }
    LaunchedEffect(people) {
        // Round 137: progressive — Wikipedia hits show at
        // once; TVMaze stragglers fade in one by one instead
        // of every photo waiting for the slowest lookup.
        photos = PersonPhotoRepository.resolve(
            context, people.map { it.name }
        ) { partial -> photos = partial }
    }
    Column(
        modifier = modifier,
        // Round 130: tighter gaps (heading→row and between
        // people) and smaller name/role fonts below.
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SectionHeading(
            text = stringResource(R.string.cast_crew_label),
            icon = Icons.Default.Groups
        )
        val rowState = rememberLazyListState()
        LazyRow(
            state = rowState,
            // Edge fade on the side(s) with more people, so
            // a cut-off card reads as scrollable, not clipped.
            modifier = Modifier.fillMaxWidth()
                .horizontalScrollEdgeFade(rowState),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(people, key = { normalizePersonName(it.name) }) { person ->
                CastCrewCard(
                    person = person,
                    photoUrl = photos[person.name],
                    onClick = onCreditClick?.let { handler ->
                        { handler(person.name, person.kind) }
                    }
                )
            }
        }
    }
}

/**
 * Round 130: cast/crew photo shape — rectangular portrait
 * (3:4) with soft, modest corners (Jason: «گوشه‌های نرم»,
 * ~12dp), never a circle and never wide/large corners.
 */
internal val CastCrewPhotoShape = RoundedCornerShape(12.dp)

@Composable
private fun CastCrewCard(
    person: CastCrewPerson,
    photoUrl: String?,
    onClick: (() -> Unit)?
) {
    // Round 130: frameless — no card frame, no glass/solid
    // background behind the person (the old DetailsChipSurface
    // box is gone in every glass style and in DEFAULT). Just
    // the rectangular photo with name + role below it, on the
    // page backdrop. The tap (person-results screen), its
    // button role and the TV focus item/border are preserved
    // on the whole item.
    val language = LanguageUtils.getSavedLanguage(LocalContext.current)
    // Display form only (Persian-script name/character digits
    // localise, a Latin name stays original); the raw name still
    // drives the photo lookup, the results filter and the key.
    val displayName = person.name.localizeTitleDigits(language)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(96.dp)
            .then(
                if (onClick != null) {
                    Modifier
                        .tvFocusItem("cast-crew-${person.name}")
                        .tvFocusBorder(CastCrewPhotoShape)
                        .clickable(role = Role.Button) { onClick() }
                } else Modifier
            )
    ) {
        // Rectangular 3:4 portrait photo, soft 12dp
        // corners; the initial placeholder sits underneath
        // and is what shows until a photo resolves (and
        // forever when none exists — never a fake face).
        // The faint placeholder fill is the photo area
        // itself, not a card background.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth()
                .aspectRatio(3f / 4f)
                .clip(CastCrewPhotoShape)
                .background(
                    MaterialTheme.colorScheme
                        .onSurfaceVariant.copy(alpha = 0.18f)
                )
        ) {
            Text(
                text = person.name.trim()
                    .firstOrNull()?.uppercase() ?: "",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            if (photoUrl != null) {
                // Round 132 (slice C), low volume like the
                // details poster: the shared bounded thumbnail
                // variant (never a full-size original) through
                // a Coil request sized to this card's box in
                // px (96×128dp), so neither the download nor
                // the decode/memory-cache entry is full-size.
                // Memory + disk caching stay on (the app-wide
                // loader's bounded caches, NamaPlayApp).
                val density = LocalDensity.current
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(personPhotoThumbnailUrl(photoUrl))
                        .size(
                            with(density) { 96.dp.roundToPx() },
                            with(density) { 128.dp.roundToPx() }
                        )
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .crossfade(true)
                        .build(),
                    contentDescription = displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                        .clip(CastCrewPhotoShape)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        // Name in its original script: a Latin name reads
        // LTR under the photo even in the RTL section; a
        // Persian name keeps the ambient direction. Two
        // lines reserved by the text itself (maxLines), so
        // long names wrap instead of clipping mid-word.
        // Reserved 2-line name + role slots (scaled with
        // the font size) so every item in the row is the
        // same height whatever its name/role length.
        val fontScale = LocalDensity.current.fontScale
        val nameText = @Composable {
            Text(
                modifier = Modifier.heightIn(min = (32 * fontScale).dp),
                text = displayName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        val hasLatin = person.name.any {
            it in 'A'..'Z' || it in 'a'..'z'
        }
        val hasPersian = person.name.any { it in '؀'..'ۿ' }
        if (hasLatin && !hasPersian) {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Ltr
            ) { nameText() }
        } else {
            nameText()
        }
        val roleLabels = person.roles.map {
            stringResource(personRoleLabelRes(it))
        }
        val roleLine = (roleLabels + listOfNotNull(person.character))
            .joinToString(" · ").localizeTitleDigits(language)
        if (roleLine.isNotEmpty()) {
            Spacer(Modifier.height(1.dp))
            Text(
                modifier = Modifier.heightIn(min = (28 * fontScale).dp),
                text = roleLine,
                style = MaterialTheme.typography.labelSmall.copy(
                    lineHeight = 14.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
