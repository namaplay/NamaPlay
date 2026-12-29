package com.namaplay.app.components

import com.namaplay.app.data.repository.isExactPersonTitle
import com.namaplay.app.data.repository.isPersianScriptName
import com.namaplay.app.data.repository.isPersonDescription
import com.namaplay.app.data.repository.normalizePersonName
import com.namaplay.app.data.repository.tvmazePersonSearchUrl
import com.namaplay.app.data.repository.tvmazePhotoFromJson
import com.namaplay.app.data.repository.wikipediaPersonPhotoUrl
import com.namaplay.app.data.repository.wikipediaPhotosFromJson
import com.namaplay.app.navigation.CreditKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round 129 (addition) — unified «دست‌اندرکاران» / Cast & Crew:
 * merge/dedupe of the per-field credit chips into one person
 * list with combined roles, the photo-source URL building and
 * wrong-match guards (exact title, disambiguation/list
 * rejection, person-description check, TVMaze exact name), and
 * the section wiring (one section in the shared description
 * block both details screens render, fa/en labels, repo-only
 * attribution).
 */
class CastCrewUnifiedTest {

    private fun source(path: String): String {
        val candidates = listOf(File(path), File("app/$path"), File("../$path"))
        return candidates.first { it.exists() }.readText()
    }

    private fun chips(vararg names: String): List<CreditChip> =
        names.map { CreditChip(display = it, searchName = it) }

    // ---- Merge / dedupe / roles ----

    @Test
    fun mergeDedupesPersonAcrossFieldsCombiningRoles() {
        val people = mergeCastCrew(
            listOf(
                "کارگردان" to chips("Christopher Nolan"),
                "بازیگران" to chips("Cillian Murphy", "Emily Blunt"),
                "نویسنده" to chips("Christopher Nolan", "Kai Bird"),
                "تهیه کننده" to chips("Emma Thomas", "Christopher Nolan")
            )
        )
        // One Nolan card, roles combined in display order.
        val nolan = people.single { it.name == "Christopher Nolan" }
        assertEquals(
            listOf(
                PersonRole.DIRECTOR, PersonRole.WRITER,
                PersonRole.PRODUCER
            ),
            nolan.roles
        )
        assertEquals(5, people.size)
        // Cast first (billing order kept), then director, then
        // writer/producer-only people.
        assertEquals(
            listOf(
                "Cillian Murphy", "Emily Blunt",
                "Christopher Nolan", "Kai Bird", "Emma Thomas"
            ),
            people.map { it.name }
        )
    }

    @Test
    fun mergeActorKindWinsForResultsFilter() {
        val people = mergeCastCrew(
            listOf(
                "کارگردان" to chips("Ben Affleck"),
                "ستارگان" to chips("Ben Affleck")
            )
        )
        assertEquals(1, people.size)
        assertEquals(CreditKind.ACTOR, people[0].kind)
        assertEquals(
            listOf(PersonRole.ACTOR, PersonRole.DIRECTOR),
            people[0].roles
        )
    }

    @Test
    fun mergeKeepsCharacterFromVoiceCredit() {
        val people = mergeCastCrew(
            listOf(
                "صداپیشگان" to listOf(
                    CreditChip(
                        display = "Peyton Elizabeth Lee — Prue McKeel",
                        searchName = "Peyton Elizabeth Lee"
                    ),
                    CreditChip(
                        display = "تام هنکس در نقش وودی",
                        searchName = "تام هنکس"
                    )
                )
            )
        )
        assertEquals(PersonRole.VOICE_ACTOR, people[0].roles.single())
        assertEquals("Prue McKeel", people[0].character)
        assertEquals("وودی", people[1].character)
        assertNull(creditCharacter("Tom Cruise"))
    }

    @Test
    fun rolesForEveryCreditLabel() {
        assertEquals(
            listOf(PersonRole.ACTOR), personRolesForLabel("بازیگران اصلی")
        )
        assertEquals(
            listOf(PersonRole.VOICE_ACTOR),
            personRolesForLabel("صدا‌پیشگان")
        )
        assertEquals(
            listOf(PersonRole.DIRECTOR), personRolesForLabel("کارگردانان")
        )
        assertEquals(
            listOf(PersonRole.CREATOR),
            personRolesForLabel("سازندگان سریال")
        )
        assertEquals(
            listOf(PersonRole.WRITER), personRolesForLabel("نویسندگان")
        )
        assertEquals(
            listOf(PersonRole.PRODUCER),
            personRolesForLabel("تهیه‌کنندگان")
        )
        assertEquals(
            listOf(PersonRole.COMPOSER), personRolesForLabel("آهنگساز")
        )
        assertEquals(
            listOf(PersonRole.EDITOR), personRolesForLabel("تدوینگر")
        )
        assertEquals(
            listOf(PersonRole.TRANSLATOR), personRolesForLabel("مترجم")
        )
        assertEquals(
            listOf(PersonRole.DUBBING_DIRECTOR),
            personRolesForLabel("مدیر دوبلاژ")
        )
        // Mixed label carries both roles.
        assertEquals(
            listOf(PersonRole.DIRECTOR, PersonRole.WRITER),
            personRolesForLabel("نویسنده و کارگردان")
        )
    }

    @Test
    fun mergeFromRealSplitCreditNames() {
        // End to end over the existing parser output: separate
        // fields in, one deduped list out, nothing dropped.
        val fields = listOf(
            "ستارگان" to "Tom Cruise، Miles Teller",
            "کارگردان" to "Joseph Kosinski",
            "نویسنده" to "Jim Cash، Jack Epps Jr."
        ).map { (label, value) -> label to splitCreditNames(label, value)!! }
        val people = mergeCastCrew(fields)
        assertEquals(
            listOf(
                "Tom Cruise", "Miles Teller", "Joseph Kosinski",
                "Jim Cash", "Jack Epps Jr."
            ),
            people.map { it.name }
        )
    }

    // ---- Name normalisation / script routing ----

    @Test
    fun normalizePersonNameExactMatchBasis() {
        assertEquals(
            normalizePersonName("Renée Zellweger"),
            normalizePersonName("renee  zellweger")
        )
        assertEquals(
            normalizePersonName("اصغر فرهادی"),
            normalizePersonName("اصغر فرهادي")
        )
        assertEquals("jean claude", normalizePersonName("Jean-Claude"))
        assertTrue(isPersianScriptName("اصغر فرهادی"))
        assertFalse(isPersianScriptName("Asghar Farhadi"))
        assertFalse(isPersianScriptName("تام Cruise"))
    }

    // ---- URL building ----

    @Test
    fun photoUrlsAreKeylessExactTitleQueries() {
        val wiki = wikipediaPersonPhotoUrl(
            "en", listOf("Tom Cruise", "Emily Blunt")
        )
        assertTrue(wiki.startsWith("https://en.wikipedia.org/w/api.php?"))
        assertTrue(wiki.contains("prop=pageimages%7Cpageprops%7Cdescription"))
        assertTrue(wiki.contains("titles=Tom+Cruise|Emily+Blunt"))
        assertFalse(wiki.contains("api_key"))
        assertFalse(wiki.contains("token"))
        val fa = wikipediaPersonPhotoUrl("fa", listOf("اصغر فرهادی"))
        assertTrue(fa.startsWith("https://fa.wikipedia.org/w/api.php?"))
        assertEquals(
            "https://api.tvmaze.com/search/people?q=Tom+Cruise",
            tvmazePersonSearchUrl("Tom Cruise")
        )
    }

    // ---- Wrong-match guards ----

    @Test
    fun exactTitleGuardRejectsListsAndQualifiedPages() {
        assertTrue(isExactPersonTitle("Tom Cruise", "Tom Cruise"))
        assertTrue(isExactPersonTitle("tom cruise", "Tom Cruise"))
        assertFalse(isExactPersonTitle("John Smith", "John Smith (actor)"))
        assertFalse(
            isExactPersonTitle("Tom Cruise", "List of Tom Cruise films")
        )
        assertFalse(
            isExactPersonTitle("اصغر فرهادی", "فهرست آثار اصغر فرهادی")
        )
        assertFalse(
            isExactPersonTitle("John Smith", "John Smith (disambiguation)")
        )
        // A redirect to a differently-titled page is not exact.
        assertFalse(
            isExactPersonTitle("Tom Cruise", "Thomas Cruise Mapother IV")
        )
    }

    @Test
    fun personDescriptionCheck() {
        assertTrue(
            isPersonDescription(
                "American actor and film producer (born 1962)"
            )
        )
        assertTrue(
            isPersonDescription("کارگردان و فیلم‌نامه‌نویس ایرانی (زادهٔ ۱۳۵۱)")
        )
        assertFalse(isPersonDescription("Capital and largest city of France"))
        assertFalse(isPersonDescription("2022 American action film"))
        assertFalse(isPersonDescription(""))
        assertFalse(isPersonDescription(null))
    }

    @Test
    fun wikipediaBatchParsingAppliesEveryGuard() {
        // formatversion=2 shape, as probed live 2026-12-27.
        val json = """
        {"batchcomplete":true,"query":{
          "normalized":[{"from":"tom cruise","to":"Tom cruise"}],
          "redirects":[{"from":"Tom cruise","to":"Tom Cruise"}],
          "pages":[
            {"pageid":31460,"ns":0,"title":"Tom Cruise",
             "thumbnail":{"source":"https://thumb.wikimedia.org/tom.jpg"},
             "pageprops":{"wikibase_item":"Q37079"},
             "description":"American actor and film producer (born 1962)"},
            {"pageid":20605753,"ns":0,"title":"John Smith",
             "thumbnail":{"source":"https://thumb.wikimedia.org/john.jpg"},
             "pageprops":{"disambiguation":""},
             "description":"Topics referred to by the same term"},
            {"pageid":22989,"ns":0,"title":"Paris",
             "thumbnail":{"source":"https://thumb.wikimedia.org/paris.jpg"},
             "description":"Capital and largest city of France"},
            {"ns":0,"title":"Nobody Famous","missing":true},
            {"pageid":1,"ns":0,"title":"Off Host",
             "thumbnail":{"source":"https://example.com/x.jpg"},
             "description":"American actress (born 1990)"}
          ]}}
        """.trimIndent()
        val photos = wikipediaPhotosFromJson(
            json,
            listOf(
                "tom cruise", "John Smith", "Paris",
                "Nobody Famous", "Off Host"
            )
        )
        // Only the exact, person-described, Wikimedia-hosted
        // photo survives; disambiguation, place, missing and
        // off-host pages are all rejected.
        assertEquals(
            mapOf("tom cruise" to "https://thumb.wikimedia.org/tom.jpg"),
            photos
        )
    }

    @Test
    fun tvmazeParsingRequiresExactName() {
        val json = """
        [{"score":0.9,"person":{"name":"Tom Cruises",
           "image":{"medium":"https://static.tvmaze.com/uploads/images/medium_portrait/1/wrong.jpg"}}},
         {"score":1.0,"person":{"name":"Tom Cruise",
           "image":{"medium":"https://static.tvmaze.com/uploads/images/medium_portrait/1/right.jpg",
                    "original":"https://static.tvmaze.com/uploads/images/original_untouched/1/right.jpg"}}}]
        """.trimIndent()
        assertEquals(
            "https://static.tvmaze.com/uploads/images/medium_portrait/1/right.jpg",
            tvmazePhotoFromJson(json, "Tom Cruise")
        )
        assertNull(tvmazePhotoFromJson(json, "Emily Blunt"))
        assertNull(tvmazePhotoFromJson("not json", "Tom Cruise"))
        // Exact name but no image: no photo, no fuzzy fallback.
        assertNull(
            tvmazePhotoFromJson(
                """[{"person":{"name":"Tom Cruise","image":null}}]""",
                "Tom Cruise"
            )
        )
    }

    // ---- Wiring: one section, labels, attribution ----

    @Test
    fun unifiedSectionReplacesChipRowsOnBothDetailsScreens() {
        val expandable = source(
            "src/main/java/com/namaplay/app/components/" +
                "ExpandableTextComponent.kt"
        )
        // The shared description block (movie + series both
        // render it) shows exactly one unified section; the
        // per-field chip rows are gone, parsing is kept.
        assertTrue(expandable.contains("mergeCastCrew("))
        assertTrue(expandable.contains("CastCrewSection("))
        assertFalse(expandable.contains("DescriptionCreditChipsCard"))
        assertTrue(expandable.contains("splitCreditNames(it.label, it.value)"))
        for (screen in listOf("SingleMovieScreen", "SingleSeriesScreen")) {
            val text = source(
                "src/main/java/com/namaplay/app/screens/$screen.kt"
            )
            assertTrue(text.contains("DescriptionDetailsSection("))
            assertTrue(text.contains("personResultsRoute(name, kind"))
        }
    }

    @Test
    fun castCrewLabelsFaEnAndRepoOnlyAttribution() {
        val en = source("src/main/res/values/strings.xml")
        val fa = source("src/main/res/values-fa/strings.xml")
        assertTrue(en.contains(">Cast &amp; Crew<"))
        assertTrue(fa.contains(">دست‌اندرکاران<"))
        for ((res, enLabel, faLabel) in listOf(
            Triple("person_role_actor", "Actor", "بازیگر"),
            Triple("person_role_director", "Director", "کارگردان"),
            Triple("person_role_writer", "Writer", "نویسنده"),
            Triple("person_role_producer", "Producer", "تهیه‌کننده"),
            Triple("person_role_voice_actor", "Voice actor", "صداپیشه")
        )) {
            assertTrue(en.contains("name=\"$res\">$enLabel<"))
            assertTrue(fa.contains("name=\"$res\">$faLabel<"))
        }
        // Attribution lives in the repo notices only — the
        // section itself carries no licence text.
        val notices = source("../THIRD_PARTY_NOTICES.md")
        assertTrue(notices.contains("Cast & Crew photos"))
        assertTrue(notices.contains("Wikipedia / Wikimedia"))
        assertTrue(notices.contains("TVMaze"))
        // IMDb is not a photo source any more (round 132):
        // no Amazon/suggestion credit remains.
        assertFalse(notices.contains("m.media-amazon.com"))
        assertFalse(notices.contains("media-imdb"))
        val section = source(
            "src/main/java/com/namaplay/app/components/" +
                "CastCrewSection.kt"
        )
        assertFalse(section.contains("CC BY"))
        assertFalse(section.contains("licence", ignoreCase = true))
    }

    @Test
    fun photoRepositoryCachesAndCapsTvmaze() {
        val repo = source(
            "src/main/java/com/namaplay/app/data/repository/" +
                "PersonPhoto.kt"
        )
        // Memory + disk cache, sequential capped TVMaze, and no
        // keyed/scraped source sneaks in.
        assertTrue(repo.contains("person-photo-cache-v5.json"))
        assertTrue(repo.contains("TVMAZE_LOOKUP_CAP"))
        assertFalse(repo.contains("themoviedb"))
        assertFalse(repo.contains("imdb.com"))
        assertFalse(repo.contains("rottentomatoes"))
        assertFalse(repo.contains("api_key"))
    }
}
