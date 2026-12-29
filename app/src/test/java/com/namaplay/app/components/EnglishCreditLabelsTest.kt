package com.namaplay.app.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Slice B — English credit labels (Cast/Starring/Director/
 * Creator/Writer/Producer …) and the missing Persian
 * variants were absent from DESCRIPTION_LABEL_DEFS, so a
 * Game of Thrones description carrying English credit lines
 * glued them onto the previous card/plot and the unified
 * Cast & Crew section never saw those people. These tests
 * pin the census (every label folds onto its Persian credit
 * field, any case), the GoT fixture end to end, colon-less
 * and tab forms, and the mid-word/title-line guards.
 */
class EnglishCreditLabelsTest {

    private fun fieldsOf(
        description: String,
        label: String
    ): List<String> = parseDescriptionSections(description).fields
        .filter { it.label == label }.map { it.value }

    private fun peopleOf(description: String): List<CastCrewPerson> {
        val fields = parseDescriptionSections(description).fields
        return mergeCastCrew(
            fields.mapNotNull { field ->
                splitCreditNames(field.label, field.value)
                    ?.let { field.label to it }
            }
        )
    }

    // ---- Census: label -> canonical Persian credit field ----

    @Test
    fun englishCreditLabelCensus() {
        val census = mapOf(
            "Cast" to "بازیگران", "Starring" to "بازیگران",
            "Actor" to "بازیگران", "Actors" to "بازیگران",
            "Actress" to "بازیگران", "Actresses" to "بازیگران",
            "Main Cast" to "بازیگران", "Lead Cast" to "بازیگران",
            "Cast Members" to "بازیگران",
            "Guest Star" to "بازیگران", "Guest Stars" to "بازیگران",
            "Supporting Cast" to "سایر بازیگران",
            "Voice Cast" to "صداپیشگان",
            "Voice Actor" to "صداپیشگان",
            "Voice Actors" to "صداپیشگان",
            "Voice Actress" to "صداپیشگان",
            "Voices" to "صداپیشگان",
            "Director" to "کارگردان", "Directors" to "کارگردان",
            "Directed by" to "کارگردان",
            "Creator" to "سازندگان سریال",
            "Creators" to "سازندگان سریال",
            "Created by" to "سازندگان سریال",
            "Showrunner" to "سازندگان سریال",
            "Developed by" to "سازندگان سریال",
            "Writer" to "نویسنده", "Writers" to "نویسنده",
            "Screenwriter" to "نویسنده",
            "Screenwriters" to "نویسنده",
            "Screenplay" to "نویسنده",
            "Screenplay by" to "نویسنده",
            "Story by" to "نویسنده", "Written by" to "نویسنده",
            "Producer" to "تهیه کننده",
            "Producers" to "تهیه کننده",
            "Produced by" to "تهیه کننده",
            "Executive Producer" to "تهیه کننده",
            "Executive Producers" to "تهیه کننده",
            "Co-Producer" to "تهیه کننده",
            "Composer" to "موسیقی", "Composers" to "موسیقی",
            "Music" to "موسیقی", "Music by" to "موسیقی",
            "Original Music" to "موسیقی",
            "Editor" to "تدوین", "Editors" to "تدوین",
            "Edited by" to "تدوین", "Film Editor" to "تدوین",
            "Translator" to "مترجم", "Translators" to "مترجم",
            "Dubbing Director" to "مدیر دوبلاژ",
            "Narrator" to "راوی",
            "Cast & Crew" to "عوامل", "Cast and Crew" to "عوامل",
            "Writer & Director" to "نویسنده و کارگردان",
            "Directed and Written by" to "نویسنده و کارگردان",
            "Producer & Director" to "تهیه کننده و کارگردان",
            "Writer and Producer" to "نویسنده و تهیه کننده",
            "Creator & Writer" to "سازندگان و نویسنده"
        )
        for ((label, canonical) in census) {
            val description =
                "نام اصلی: Fixture Title\n$label: Alpha One, Beta Two"
            assertEquals(
                "$label -> $canonical",
                listOf("Alpha One، Beta Two"),
                fieldsOf(description, canonical)
            )
        }
    }

    @Test
    fun persianCreditVariantCensus() {
        val census = mapOf(
            "بازیگر" to "بازیگران", "بازیگر اصلی" to "بازیگران",
            "هنرپیشه" to "بازیگران", "هنرپیشگان" to "بازیگران",
            "با بازی" to "بازیگران", "با هنرنمایی" to "بازیگران",
            "نقش آفرینان" to "بازیگران",
            "بازیگران سریال" to "بازیگران",
            "بازيگران" to "بازیگران",
            "ستاره" to "ستارگان", "ستارگان فیلم" to "ستارگان",
            "صداپیشه" to "صداپیشگان", "دوبلورها" to "صداپیشگان",
            "صداپيشگان" to "صداپیشگان",
            "گوینده" to "عوامل دوبلاژ",
            "کارگردانی" to "کارگردان",
            "کارگردان فیلم" to "کارگردان", "كارگردان" to "کارگردان",
            "خالق" to "سازندگان سریال",
            "خالقان" to "سازندگان سریال",
            "سازنده سریال" to "سازندگان سریال",
            "نویسندگی" to "نویسنده", "نويسنده" to "نویسنده",
            "تهیه کنندگی" to "تهیه کننده",
            "تهيه كننده" to "تهیه کننده",
            "آهنگساز" to "موسیقی", "آهنگسازان" to "موسیقی",
            "تدوینگران" to "تدوین", "مترجمان" to "مترجم",
            "مدیران دوبلاژ" to "مدیر دوبلاژ",
            "عوامل فیلم" to "عوامل", "عوامل سریال" to "عوامل",
            "نویسنده و کارگردان" to "نویسنده و کارگردان",
            "کارگردان و نویسنده" to "نویسنده و کارگردان",
            "تهیه کننده و کارگردان" to "تهیه کننده و کارگردان",
            "نویسنده و تهیه کننده" to "نویسنده و تهیه کننده",
            "سازندگان و نویسنده" to "سازندگان و نویسنده"
        )
        for ((label, canonical) in census) {
            val description =
                "نام اصلی: Fixture Title\n$label: Alpha One, Beta Two"
            assertEquals(
                "$label -> $canonical",
                listOf("Alpha One، Beta Two"),
                fieldsOf(description, canonical)
            )
        }
    }

    @Test
    fun englishLabelsMatchAnyCase() {
        val description = """
            نام اصلی: Fixture Title
            cast: Alpha One, Beta Two
            DIRECTOR: Gamma Three
            Directed By: Delta Four
            executive producer: Epsilon Five
        """.trimIndent()
        // cast + the two director spellings fold/merge.
        assertEquals(
            listOf("Alpha One، Beta Two"),
            fieldsOf(description, "بازیگران")
        )
        assertEquals(
            listOf("Gamma Three، Delta Four"),
            fieldsOf(description, "کارگردان")
        )
        assertEquals(
            listOf("Epsilon Five"),
            fieldsOf(description, "تهیه کننده")
        )
    }

    // ---- Game of Thrones fixture, end to end ----

    @Test
    fun gameOfThronesEnglishCreditsReachCastCrew() {
        val description = """
            نام پارسی سریال: بازی تاج و تخت
            نام اصلی سریال: Game of Thrones
            ژانر: درام، فانتزی
            Creator: David Benioff, D. B. Weiss
            Cast: Emilia Clarke, Kit Harington, Peter Dinklage
            بازیگران: Emilia Clarke, Lena Headey
            Director: Alan Taylor
            Writer: David Benioff, George R. R. Martin
            Executive Producer: David Benioff, D. B. Weiss
            Music: Ramin Djawadi
            خلاصه داستان: نه خاندان اشرافی برای کنترل سرزمین وستروس می‌جنگند.
        """.trimIndent()
        val people = peopleOf(description)
        val byName = people.associateBy { it.name }
        // English + Persian cast lines merge; Emilia once.
        assertEquals(
            listOf(PersonRole.ACTOR),
            byName.getValue("Emilia Clarke").roles
        )
        assertEquals(
            1, people.count { it.name == "Emilia Clarke" }
        )
        assertTrue("Kit Harington" in byName)
        assertTrue("Lena Headey" in byName)
        // Benioff: creator + writer + producer on one card.
        assertEquals(
            listOf(
                PersonRole.CREATOR, PersonRole.WRITER,
                PersonRole.PRODUCER
            ),
            byName.getValue("David Benioff").roles
        )
        assertEquals(
            listOf(PersonRole.CREATOR, PersonRole.PRODUCER),
            byName.getValue("D. B. Weiss").roles
        )
        assertEquals(
            listOf(PersonRole.DIRECTOR),
            byName.getValue("Alan Taylor").roles
        )
        assertEquals(
            listOf(PersonRole.WRITER),
            byName.getValue("George R. R. Martin").roles
        )
        assertEquals(
            listOf(PersonRole.COMPOSER),
            byName.getValue("Ramin Djawadi").roles
        )
        // No English label text leaks into any field/plot.
        val parsed = parseDescriptionSections(description)
        assertFalse(
            parsed.fields.any { "Creator:" in it.value }
        )
        assertFalse("Cast:" in parsed.plot)
    }

    // ---- Colon-less / tab forms + guards ----

    @Test
    fun colonlessAndTabCreditLabels() {
        val colonless = """
            نام اصلی: The Hunt
            Director Thomas Vinterberg
            Cast Mads Mikkelsen, Thomas Bo Larsen
        """.trimIndent()
        assertEquals(
            listOf("Thomas Vinterberg"),
            fieldsOf(colonless, "کارگردان")
        )
        assertEquals(
            listOf("Mads Mikkelsen، Thomas Bo Larsen"),
            fieldsOf(colonless, "بازیگران")
        )
        val tabbed = "نام اصلی: The Hunt\nDirector\tThomas Vinterberg"
        assertEquals(
            listOf("Thomas Vinterberg"),
            fieldsOf(tabbed, "کارگردان")
        )
        val persian = "نام اصلی: Game of Thrones\nخالق David Benioff, D. B. Weiss"
        assertEquals(
            listOf("David Benioff، D. B. Weiss"),
            fieldsOf(persian, "سازندگان سریال")
        )
    }

    @Test
    fun creditWordsInsideProseAndTitlesDoNotSplit() {
        // Mid-word: "Broadcast:" is not "cast:".
        val broadcast = parseDescriptionSections(
            "نام اصلی: Fixture\nBroadcast: nightly at nine"
        )
        assertTrue(
            broadcast.fields.none { it.label == "بازیگران" }
        )
        // Bare title lines ending in a credit word stay titles.
        val title = parseDescriptionSections(
            "The Hunt Cast\nنام اصلی: The Hunt"
        )
        assertTrue(title.fields.none { it.label == "بازیگران" })
        // Colon-less prose starting with a credit word: the
        // value is not a clean person list, so no split.
        val prose = parseDescriptionSections(
            "نام اصلی: Fixture\n" +
                "Cast away on an island, he waits for rescue"
        )
        assertTrue(prose.fields.none { it.label == "بازیگران" })
        // Reversed English credit with its colon still splits.
        val reversed = parseDescriptionSections(
            "نام اصلی: Game of Thrones\n" +
                "Emilia Clarke, Kit Harington Cast:"
        )
        assertEquals(
            listOf("Emilia Clarke، Kit Harington"),
            reversed.fields.filter { it.label == "بازیگران" }
                .map { it.value }
        )
    }

    @Test
    fun rolesForNewRawLabels() {
        assertEquals(
            listOf(PersonRole.ACTOR),
            personRolesForLabel("Supporting Cast")
        )
        assertEquals(
            listOf(PersonRole.VOICE_ACTOR),
            personRolesForLabel("Voices")
        )
        assertEquals(
            listOf(PersonRole.CREATOR),
            personRolesForLabel("Showrunner")
        )
        assertEquals(
            listOf(PersonRole.WRITER),
            personRolesForLabel("Screenplay by")
        )
        assertEquals(
            listOf(PersonRole.DIRECTOR),
            personRolesForLabel("Directed by")
        )
        assertEquals(
            listOf(PersonRole.ACTOR),
            personRolesForLabel("هنرپیشه")
        )
        assertEquals(
            listOf(PersonRole.CREATOR, PersonRole.WRITER),
            personRolesForLabel("سازندگان و نویسنده")
        )
    }
}
