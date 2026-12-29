package com.namaplay.app.components

import com.namaplay.app.data.model.ExploreFilters
import com.namaplay.app.data.repository.isPersonDescription
import com.namaplay.app.data.repository.normalizePersonName
import com.namaplay.app.data.repository.tvmazePhotoFromJson
import com.namaplay.app.data.repository.wikipediaPhotosFromJson
import com.namaplay.app.navigation.AppScreens
import com.namaplay.app.navigation.CreditKind
import com.namaplay.app.navigation.personResultsFilters
import com.namaplay.app.navigation.personResultsRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.URLDecoder

/**
 * Round 130 (slice D) — cast/crew tap opens the dedicated
 * person-results screen (genre-results screen type: title/back,
 * Movies+Series tabs, sorts), NOT Explore; plus the cast
 * photo/name/role correctness census: mixed fa/en role labels,
 * dedupe, name cleaning, and the Wikipedia/TVMaze
 * wrong-photo guards. (IMDb left the photo chain in
 * round 132; its guard test went with it.)
 */
class CastCrewPersonResultsTest {

    private fun source(path: String): String {
        val candidates = listOf(File(path), File("app/$path"), File("../$path"))
        return candidates.first { it.exists() }.readText()
    }

    // ---- Person-results route / filter ----

    @Test
    fun personRouteEncodesNameAndCarriesKindAndTab() {
        val route = personResultsRoute("تام کروز", CreditKind.ACTOR, false)
        assertTrue(route.startsWith("person/ACTOR/false/"))
        assertFalse(route.contains(" "))
        assertEquals(
            "تام کروز",
            URLDecoder.decode(route.substringAfterLast('/'), "UTF-8")
        )
        assertEquals(
            "person/DIRECTOR/true/Christopher%20Nolan",
            personResultsRoute("Christopher Nolan", CreditKind.DIRECTOR, true)
        )
        // Route pattern registered like genre results: bar
        // overlaid, section-level (instant cut).
        assertEquals(
            "person/{kind}/{isSeries}/{name}",
            AppScreens.PersonResults.route
        )
        assertTrue(AppScreens.PersonResults.showBottomBar)
        assertTrue(
            AppScreens.isSectionLevelRoute(AppScreens.PersonResults.route)
        )
        assertEquals(
            AppScreens.PersonResults,
            AppScreens.forRoute(AppScreens.PersonResults.route)
        )
    }

    @Test
    fun personResultsFilterIsExactlyThePerson() {
        assertEquals(
            ExploreFilters(actors = setOf("Uma Thurman")),
            personResultsFilters("Uma Thurman", CreditKind.ACTOR)
        )
        assertEquals(
            ExploreFilters(directors = setOf("Christopher Nolan")),
            personResultsFilters("Christopher Nolan", CreditKind.DIRECTOR)
        )
        assertEquals(
            ExploreFilters(directors = setOf("Clyde Phillips")),
            personResultsFilters("Clyde Phillips", CreditKind.CREW)
        )
    }

    @Test
    fun tapWiringNeverOpensExplore() {
        for (screen in listOf("SingleMovieScreen", "SingleSeriesScreen")) {
            val text = source(
                "src/main/java/com/namaplay/app/screens/$screen.kt"
            )
            assertTrue(text.contains("personResultsRoute(name, kind"))
            assertFalse(text.contains("PendingExplorePersonFilter"))
        }
        val nav = source(
            "src/main/java/com/namaplay/app/navigation/AppNavigation.kt"
        )
        assertTrue(nav.contains("AppScreens.PersonResults.route"))
        assertTrue(nav.contains("PersonResultsScreen("))
        assertFalse(nav.contains("PendingExplorePersonFilter"))
        // The shared screen: both tabs person-filtered, sorts
        // applied to both view models.
        val results = source(
            "src/main/java/com/namaplay/app/screens/GenreResultsScreen.kt"
        )
        assertTrue(results.contains("fun PersonResultsScreen("))
        assertTrue(results.contains("personResultsFilters(filter.name"))
        assertTrue(results.contains("moviesViewModel.updateFilters(filters)"))
        assertTrue(results.contains("seriesViewModel.updateFilters(filters)"))
        // Whitespace-insensitive: the calls are line-wrapped.
        val compact = results.replace(Regex("\\s+"), "")
        assertTrue(compact.contains("moviesViewModel.selectFilterType(sort)"))
        assertTrue(compact.contains("seriesViewModel.selectFilterType(sort)"))
        for (sort in listOf(
            "DEFAULT", "BY_YEAR", "BY_IMDB",
            "NEWEST", "OLDEST"
        )) {
            assertTrue(results.contains("FilterType.$sort"))
        }
    }

    // ---- Role labels: mixed + fa/en ----

    @Test
    fun mixedLabelsKeepEveryRoleAndInventNone() {
        assertEquals(
            listOf(PersonRole.DIRECTOR, PersonRole.PRODUCER),
            personRolesForLabel("تهیه‌کننده و کارگردان")
        )
        assertEquals(
            listOf(PersonRole.WRITER, PersonRole.PRODUCER),
            personRolesForLabel("نویسنده و تهیه‌کننده")
        )
        assertEquals(
            listOf(PersonRole.DIRECTOR, PersonRole.WRITER),
            personRolesForLabel("کارگردان و نویسنده")
        )
        assertEquals(
            listOf(PersonRole.COMPOSER, PersonRole.EDITOR),
            personRolesForLabel("موسیقی و تدوین")
        )
        assertEquals(
            listOf(PersonRole.WRITER, PersonRole.PRODUCER),
            personRolesForLabel("Producer & Writer")
        )
    }

    @Test
    fun englishAndVariantLabelsClassify() {
        assertEquals(
            listOf(PersonRole.ACTOR), personRolesForLabel("Cast")
        )
        assertEquals(
            listOf(PersonRole.ACTOR), personRolesForLabel("Starring")
        )
        assertEquals(
            listOf(PersonRole.VOICE_ACTOR),
            personRolesForLabel("Voice cast")
        )
        assertEquals(
            listOf(PersonRole.DIRECTOR), personRolesForLabel("Directors")
        )
        assertEquals(
            listOf(PersonRole.CREATOR), personRolesForLabel("Created by")
        )
        assertEquals(
            listOf(PersonRole.WRITER),
            personRolesForLabel("Screenwriter")
        )
        assertEquals(
            listOf(PersonRole.DUBBING_DIRECTOR),
            personRolesForLabel("Dubbing director")
        )
        assertEquals(
            listOf(PersonRole.ACTOR), personRolesForLabel("هنرپیشگان")
        )
        assertEquals(
            listOf(PersonRole.WRITER),
            personRolesForLabel("فیلم‌نامه‌نویس")
        )
        assertEquals(
            listOf(PersonRole.DUBBING_DIRECTOR),
            personRolesForLabel("مدیران دوبلاژ")
        )
        assertEquals(emptyList<PersonRole>(), personRolesForLabel("ژانر"))
    }

    @Test
    fun creditKindDerivesFromRoles() {
        assertEquals(CreditKind.ACTOR, creditKindForLabel("هنرپیشگان"))
        assertEquals(CreditKind.ACTOR, creditKindForLabel("Cast"))
        assertEquals(CreditKind.DIRECTOR, creditKindForLabel("Director"))
        assertEquals(CreditKind.CREW, creditKindForLabel("Writer"))
        assertEquals(
            CreditKind.CREW, creditKindForLabel("نویسنده و کارگردان")
        )
        assertEquals(
            CreditKind.CREW, creditKindForLabel("تهیه‌کننده و کارگردان")
        )
        assertNull(creditKindForLabel("Studio"))
        assertNull(creditKindForLabel("استودیو سازنده"))
        assertNull(creditKindForLabel("عوامل دوبلاژ"))
        assertNull(creditKindForLabel("تهیه و پخش از"))
    }

    // ---- Name cleaning / dedupe / character ----

    @Test
    fun splitDedupesNormalisedPerson() {
        val chips = splitCreditNames(
            "ستارگان", "Tom Cruise، tom cruise، Tom  Cruise، Miles Teller"
        )!!
        assertEquals(
            listOf("Tom Cruise", "Miles Teller"),
            chips.map { it.searchName }
        )
    }

    @Test
    fun parentheticalLatinNameSearchesByLatin() {
        val chips = splitCreditNames(
            "بازیگران", "تام کروز (Tom Cruise)، مایلز تلر"
        )!!
        assertEquals("Tom Cruise", chips[0].searchName)
        // The alternate-script name is not shown as a character.
        assertNull(creditCharacter(chips[0].display))
    }

    @Test
    fun quotedNameCleansForCardAndSearch() {
        val chips = splitCreditNames(
            "ستارگان", "\"Tom Cruise\"، Miles Teller"
        )!!
        assertEquals("Tom Cruise", chips[0].searchName)
        assertEquals("Tom Cruise", cleanPersonName("«Tom Cruise»،"))
        assertEquals(
            "Michael C. Hall", cleanPersonName(" Michael  C. Hall ")
        )
    }

    @Test
    fun qualifierIsNotACharacter() {
        assertNull(creditCharacter("John Smith (actor)"))
        assertNull(creditCharacter("اصغر فرهادی (کارگردان)"))
        assertNull(creditCharacter("John Smith (born 1962)"))
        assertEquals("Maverick", creditCharacter("Tom Cruise (Maverick)"))
        assertEquals(
            "Prue McKeel",
            creditCharacter("Peyton Elizabeth Lee — Prue McKeel")
        )
    }

    @Test
    fun mergePrefersCapitalisedSpelling() {
        val people = mergeCastCrew(
            listOf(
                "نویسنده" to listOf(
                    CreditChip("tom cruise", "tom cruise")
                ),
                "ستارگان" to listOf(
                    CreditChip("Tom Cruise", "Tom Cruise")
                )
            )
        )
        assertEquals(1, people.size)
        assertEquals("Tom Cruise", people[0].name)
        assertEquals(CreditKind.ACTOR, people[0].kind)
    }

    // ---- Photo wrong-match guards ----

    @Test
    fun tvmazeSameNamedPeopleAreAmbiguous() {
        val twoPeople = """
        [{"person":{"id":1,"name":"John Smith",
           "image":{"medium":"https://static.tvmaze.com/uploads/images/medium_portrait/1/a.jpg"}}},
         {"person":{"id":2,"name":"John Smith",
           "image":{"medium":"https://static.tvmaze.com/uploads/images/medium_portrait/1/b.jpg"}}}]
        """.trimIndent()
        assertNull(tvmazePhotoFromJson(twoPeople, "John Smith"))
        // The same person listed twice is still one person.
        val samePerson = """
        [{"person":{"id":1,"name":"John Smith","image":null}},
         {"person":{"id":1,"name":"John Smith",
           "image":{"medium":"https://static.tvmaze.com/uploads/images/medium_portrait/1/a.jpg"}}}]
        """.trimIndent()
        assertEquals(
            "https://static.tvmaze.com/uploads/images/medium_portrait/1/a.jpg",
            tvmazePhotoFromJson(samePerson, "John Smith")
        )
    }

    @Test
    fun wikipediaSignatureIsNotAPhoto() {
        val json = """
        {"query":{"pages":[
          {"pageid":1,"title":"Tom Cruise",
           "thumbnail":{"source":"https://thumb.wikimedia.org/Tom_Cruise_signature.svg.png"},
           "description":"American actor (born 1962)"}
        ]}}
        """.trimIndent()
        assertTrue(
            wikipediaPhotosFromJson(json, listOf("Tom Cruise")).isEmpty()
        )
    }

    @Test
    fun personDescriptionNeedsWholeWords() {
        assertFalse(
            isPersonDescription(
                "2024 film featuring the voices of Tom Cruise"
            )
        )
        assertTrue(
            isPersonDescription("American voice actor (born 1962)")
        )
        assertTrue(isPersonDescription("American actress (born 1990)"))
        assertFalse(isPersonDescription("2022 American action film"))
    }

    @Test
    fun normalizeFoldsArabicScriptVariants() {
        assertEquals(
            normalizePersonName("فاطمه معتمدآریا"),
            normalizePersonName("فاطمة معتمدآريا")
        )
        assertEquals(
            normalizePersonName("موسى"),
            normalizePersonName("موسی")
        )
    }
}
