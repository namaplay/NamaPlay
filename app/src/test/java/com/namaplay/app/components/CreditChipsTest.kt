package com.namaplay.app.components

import com.namaplay.app.data.model.ExploreFilters
import com.namaplay.app.navigation.CreditKind
import com.namaplay.app.navigation.personResultsFilters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Cast/crew credit chips: a credit field whose value splits
 * cleanly into person names renders one tappable pill per name
 * (Jason's screenshot — بازیگران / نویسنده label over a scrollable
 * chip row); anything else keeps the old text card. These tests
 * pin the pure splitting/classification logic and the
 * person-results filter a card tap applies (round 130: the
 * dedicated results screen, not Explore).
 */
class CreditChipsTest {

    private fun displays(label: String, value: String): List<String>? =
        splitCreditNames(label, value)?.map { it.display }

    private fun searches(label: String, value: String): List<String>? =
        splitCreditNames(label, value)?.map { it.searchName }

    // ---- Splitting: the screenshots ----

    @Test
    fun castSplitsOnPersianComma() {
        // Jason's current screenshot: ستارگان comma-joined in a card.
        assertEquals(
            listOf("C Alastair Stout", "Arabella Stanton", "Dominic McLaughlin"),
            displays(
                "ستارگان",
                "C Alastair Stout، Arabella Stanton، Dominic McLaughlin"
            )
        )
    }

    @Test
    fun singleWriterStillChips() {
        // Jason's desired screenshot: one نویسنده pill.
        assertEquals(
            listOf("Clyde Phillips"),
            displays("نویسنده", "Clyde Phillips")
        )
        assertEquals(
            listOf("Francesca Gardiner"),
            displays("کارگردان", "Francesca Gardiner")
        )
    }

    @Test
    fun latinCommaAndSemicolonAndSlashSplit() {
        assertEquals(
            listOf("Michael C. Hall", "Uma Thurman", "Jack Alcott"),
            displays("بازیگران", "Michael C. Hall, Uma Thurman, Jack Alcott")
        )
        assertEquals(
            listOf("Ann Actor", "Bob Actor"),
            displays("بازیگران", "Ann Actor؛ Bob Actor")
        )
        assertEquals(
            listOf("Ann Actor", "Bob Actor"),
            displays("بازیگران", "Ann Actor / Bob Actor")
        )
    }

    @Test
    fun guardedConjunctionsSplit() {
        assertEquals(
            listOf("Burcu Biricik", "Feyyaz Şerifoğlu"),
            displays("بازیگران اصلی", "Burcu Biricik و Feyyaz Şerifoğlu")
        )
        assertEquals(
            listOf("John Smith", "Jane Doe"),
            displays("نویسندگان", "John Smith and Jane Doe")
        )
        assertEquals(
            listOf("John Smith", "Jane Doe"),
            displays("کارگردانان", "John Smith & Jane Doe")
        )
    }

    @Test
    fun persianNamesChip() {
        assertEquals(
            listOf("بنی چان", "جکی چان", "ویلی چان"),
            displays("تهیه کننده", "بنی چان، جکی چان، ویلی چان")
        )
    }

    @Test
    fun duplicatesCollapse() {
        assertEquals(
            listOf("Ann Actor", "Bob Actor"),
            displays("ستارگان", "Ann Actor، Bob Actor، Ann Actor")
        )
    }

    // ---- Search name: role side is display-only ----

    @Test
    fun voiceRoleStaysOnChipButSearchIsPerson() {
        val value = "Peyton Elizabeth Lee — Prue McKeel، Jacob Tremblay — Curtis"
        assertEquals(
            listOf("Peyton Elizabeth Lee — Prue McKeel", "Jacob Tremblay — Curtis"),
            displays("صداپیشگان", value)
        )
        assertEquals(
            listOf("Peyton Elizabeth Lee", "Jacob Tremblay"),
            searches("صداپیشگان", value)
        )
    }

    @Test
    fun persianRoleJoinerSearchIsPerson() {
        assertEquals(
            listOf("تام کروز"),
            searches("بازیگران به فارسی", "تام کروز در نقش ماوریک")
        )
    }

    @Test
    fun mixedScriptSearchesByLatinRun() {
        assertEquals(
            listOf("Tom Cruise"),
            searches("ستارگان", "تام کروز Tom Cruise")
        )
    }

    // ---- Round 132 census: list shapes that used to poison ----

    @Test
    fun newlineAndBulletListsSplit() {
        assertEquals(
            listOf("Ann Actor", "Bob Actor"),
            displays("ستارگان", "Ann Actor\nBob Actor")
        )
        assertEquals(
            listOf("Ann Actor", "Bob Actor"),
            displays("ستارگان", "Ann Actor • Bob Actor")
        )
        assertEquals(
            listOf("Ann Actor", "Bob Actor"),
            displays("ستارگان", "- Ann Actor\n- Bob Actor")
        )
        // Multiline prose still falls back whole.
        assertNull(
            displays(
                "ستارگان",
                "در این فیلم بازیگران زیادی حضور دارند\n" +
                    "و داستان آن درباره زندگی یک مرد است"
            )
        )
    }

    @Test
    fun numberedAndQuotedEntriesClean() {
        assertEquals(
            listOf("Ann Actor", "Bob Actor"),
            displays("بازیگران اصلی", "1- Ann Actor، 2- Bob Actor")
        )
        assertEquals(
            listOf("مارگو رابی", "جرنی اسمالت"),
            displays("بازیگران اصلی", "۱- مارگو رابی، ۲- جرنی اسمالت")
        )
        assertEquals(
            listOf("Tom Cruise", "Miles Teller"),
            displays("ستارگان", "«Tom Cruise»، Miles Teller")
        )
    }

    @Test
    fun unspacedAmpersandAndCapitalAndSplit() {
        assertEquals(
            listOf("Ann Actor", "Bob Actor"),
            displays("نویسندگان", "Ann Actor&Bob Actor")
        )
        assertEquals(
            listOf("Ann Actor", "Bob Actor"),
            displays("نویسندگان", "Ann Actor And Bob Actor")
        )
    }

    @Test
    fun alternateScriptNameChipsAndSearchesLatin() {
        // One person written in both scripts, with and
        // without the parenthetical: 6 tokens used to poison.
        assertEquals(
            listOf("Mohammad Reza Golzar"),
            searches(
                "بازیگران",
                "محمد رضا گلزار (Mohammad Reza Golzar)"
            )
        )
        assertEquals(
            listOf("Mohammad Reza Golzar"),
            searches(
                "بازیگران",
                "محمد رضا گلزار Mohammad Reza Golzar"
            )
        )
        // Alternating scripts are a run-together list of two
        // people, not one alternate-script name.
        assertNull(
            displays(
                "بازیگران",
                "تام کروز Tom Cruise مایلز تلر Miles Teller"
            )
        )
    }

    @Test
    fun stageNameDigitsChipButYearsDoNot() {
        assertEquals(
            listOf("50 Cent", "2Pac"),
            displays("موسیقی", "50 Cent، 2Pac")
        )
        assertNull(displays("ستارگان", "Ann Actor 2024"))
        assertNull(displays("ستارگان", "Ann Actor، 2024"))
    }

    // ---- Fallback to text: nothing lost or garbled ----

    @Test
    fun proseFallsBack() {
        assertNull(
            displays(
                "بازیگران",
                "در این فیلم بازیگران زیادی حضور دارند و داستان آن درباره زندگی یک مرد است"
            )
        )
        assertNull(
            displays("کارگردان", "این فیلم توسط یک کارگردان جوان ساخته شده است")
        )
    }

    @Test
    fun runTogetherCastFallsBack() {
        // The parser's ambiguous no-boundary cast stays one text
        // value; it must not become one giant chip.
        assertNull(
            displays(
                "ستارگان",
                "Helena Bonham Carter Matthew Goode Paul Kaye"
            )
        )
    }

    @Test
    fun companyProducerFallsBack() {
        assertNull(displays("تهیه کننده", "Walt Disney Pictures"))
        assertNull(displays("تهیه کننده", "Sky Films / Emre Oskay"))
    }

    @Test
    fun oneBadPartPoisonsWholeField() {
        assertNull(
            displays(
                "ستارگان",
                "Ann Actor، این بخش یک جمله توضیحی طولانی درباره فیلم است"
            )
        )
        assertNull(displays("ستارگان", "Ann Actor، …"))
        assertNull(displays("ستارگان", ""))
        // A trailing etc. still poisons: dropping it would
        // lose information the text card keeps.
        assertNull(displays("ستارگان", "Ann Actor, Bob Actor, etc."))
    }

    @Test
    fun nonCreditLabelsNeverChip() {
        assertNull(displays("ژانر", "درام، جنایی"))
        assertNull(displays("کشور", "آمریکا، انگلستان"))
        assertNull(displays("عوامل دوبلاژ", "Ann Actor / Hero / Bob Dubber"))
        assertNull(displays("استودیو سازنده", "Pixar, Disney"))
        assertNull(displays("شرکت تولید", "A24, Neon"))
        assertNull(displays("هنرمندان", "Ann Artist, Bob Artist"))
    }

    // ---- Classification ----

    @Test
    fun creditKinds() {
        assertEquals(CreditKind.ACTOR, creditKindForLabel("ستارگان"))
        assertEquals(CreditKind.ACTOR, creditKindForLabel("بازیگران"))
        assertEquals(CreditKind.ACTOR, creditKindForLabel("بازیگران اصلی فصل پنجم"))
        assertEquals(CreditKind.ACTOR, creditKindForLabel("سایر بازیگران"))
        assertEquals(CreditKind.ACTOR, creditKindForLabel("صداپیشگان"))
        assertEquals(CreditKind.ACTOR, creditKindForLabel("نقش های اصلی"))
        assertEquals(CreditKind.ACTOR, creditKindForLabel("نقش‌های اصلی"))
        assertEquals(CreditKind.DIRECTOR, creditKindForLabel("کارگردان"))
        assertEquals(CreditKind.DIRECTOR, creditKindForLabel("کارگردانان"))
        assertEquals(CreditKind.DIRECTOR, creditKindForLabel("سازندگان سریال"))
        assertEquals(CreditKind.CREW, creditKindForLabel("نویسنده"))
        assertEquals(CreditKind.CREW, creditKindForLabel("نویسندگان"))
        assertEquals(CreditKind.CREW, creditKindForLabel("تهیه کننده"))
        assertEquals(CreditKind.CREW, creditKindForLabel("تهیه‌کنندگان"))
        assertEquals(CreditKind.CREW, creditKindForLabel("موسیقی متن"))
        assertEquals(CreditKind.CREW, creditKindForLabel("تدوینگر"))
        assertEquals(CreditKind.CREW, creditKindForLabel("مترجم"))
        assertEquals(CreditKind.CREW, creditKindForLabel("مدیر دوبلاژ"))
        // Mixed roles are not all directors.
        assertEquals(CreditKind.CREW, creditKindForLabel("نویسنده و کارگردان"))
        assertNull(creditKindForLabel("عوامل دوبلاژ"))
        assertNull(creditKindForLabel("ژانر"))
        assertNull(creditKindForLabel("تهیه و پخش از"))
    }

    // ---- Tap plumbing: holder + applied filter ----

    @Test
    fun personResultsFilterAppliesExactlyThePerson() {
        assertEquals(
            ExploreFilters(actors = setOf("Uma Thurman")),
            personResultsFilters("Uma Thurman", CreditKind.ACTOR)
        )
        assertEquals(
            ExploreFilters(directors = setOf("Christopher Nolan")),
            personResultsFilters("Christopher Nolan", CreditKind.DIRECTOR)
        )
        // Crew has no dedicated filter; behind-camera names use
        // the director-name search (same description substring).
        assertEquals(
            ExploreFilters(directors = setOf("Clyde Phillips")),
            personResultsFilters("Clyde Phillips", CreditKind.CREW)
        )
    }
}
