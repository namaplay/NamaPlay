package com.namaplay.app.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 47 item 1 — missing commas between actors (Jason's
 * screenshot: Six Feet Under بازیگران card read "Peter Krause
 * Michael C. Hall Frances Conroy Lauren Ambrose" with no
 * separators). The provider writes people lists in several
 * separator-less shapes; each is normalised to «، »-joined names,
 * and a part with no reliable boundary stays as written.
 *
 * Descriptions are minimal reproductions shaped like the live
 * provider lines (round-42/43 census corpus), not copies of the
 * full live text.
 */
class ParserRound47CastCommasTest {

    private fun fieldsOf(parsed: ParsedDescription, label: String): List<String> =
        parsed.fields.filter { it.label == label }.map { it.value }

    private fun castOf(raw: String, label: String): String =
        fieldsOf(parseDescriptionSections(raw), label).single()

    // ---- The screenshot: plain space-separated names ----

    @Test
    fun spaceSeparatedCastGetsCommas() {
        val raw = """
            نام اصلی: Six Feet Under
            بازیگران : Peter Krause Michael C. Hall Frances Conroy Lauren Ambrose
            وضعیت سریال: به پایان رسیده است
        """.trimIndent()
        assertEquals(
            "Peter Krause، Michael C. Hall، Frances Conroy، Lauren Ambrose",
            castOf(raw, "بازیگران")
        )
    }

    @Test
    fun spaceSeparatedCastWithInitialAndPopularNames() {
        val raw = "بازیگران: Chadwick Boseman Michael B. Jordan Lupita Nyongo Danai Gurira"
        assertEquals(
            "Chadwick Boseman، Michael B. Jordan، Lupita Nyongo، Danai Gurira",
            castOf(raw, "بازیگران")
        )
    }

    @Test
    fun ambiguousThreeTokenNameStaysRunTogether() {
        // "Helena Bonham Carter" is one 3-token name with no
        // initial/particle tell — no reliable boundary, so the
        // value is left exactly as written rather than inventing
        // "Helena Bonham، Carter Matthew، …".
        val raw = "ستارگان : Helena Bonham Carter Matthew Goode Paul Kaye"
        assertEquals(
            "Helena Bonham Carter Matthew Goode Paul Kaye",
            castOf(raw, "ستارگان")
        )
    }

    @Test
    fun singleLongNameIsNotSplit() {
        assertEquals(
            "Swinton O. Scott III",
            castOf("کارگردان: Swinton O. Scott III", "کارگردان")
        )
        assertEquals(
            "Matthijs van Heijningen Jr.",
            castOf("کارگردان: Matthijs van Heijningen Jr.", "کارگردان")
        )
    }

    @Test
    fun koreanSurnameFirstListSegments() {
        val raw = "نویسندگان: Jang Young Chul Jung Kyung Soon"
        assertEquals(
            "Jang Young Chul، Jung Kyung Soon",
            castOf(raw, "نویسندگان")
        )
    }

    // ---- Spaced dash (the separator stripSeparatorRuns ate) ----

    @Test
    fun spacedDashCastGetsCommas() {
        val raw = "ستارگان :  Kaylee Hottle   - Dan Stevens   - Brian Tyree Henry   - Rebecca Hall  -  Alex Ferns -  Fala Chen"
        assertEquals(
            "Kaylee Hottle، Dan Stevens، Brian Tyree Henry، Rebecca Hall، Alex Ferns، Fala Chen",
            castOf(raw, "ستارگان")
        )
    }

    @Test
    fun oneSidedDashCastGetsCommas() {
        assertEquals(
            "Zahiril Adzim، Joyce Harn، Nabila Huda، Aaron Aziz، A.R. Badul",
            castOf(
                "بازیگران : Zahiril Adzim   - Joyce Harn   - Nabila Huda   -Aaron Aziz  - A.R. Badul",
                "بازیگران"
            )
        )
        assertEquals(
            "James Glancy، Tristan Guttridge",
            castOf("بازیگران: James Glancy –Tristan Guttridge", "بازیگران")
        )
        assertEquals(
            "Ahn Sang Hoon، Shin Dong Seon، Kim Dong Won",
            castOf(
                "نویسندگان: Ahn Sang Hoon- Shin Dong Seon- Kim Dong Won",
                "نویسندگان"
            )
        )
    }

    @Test
    fun hyphenInsideNameNeverSplits() {
        assertEquals(
            "Jean-Claude Van Damme، Dolph Lundgren",
            castOf("بازیگران: Jean-Claude Van Damme، Dolph Lundgren", "بازیگران")
        )
    }

    // ---- Glued names ----

    @Test
    fun gluedCastGetsCommas() {
        assertEquals(
            "Brie Larson، Samuel L. Jackson، Ben Mendelsohn، Jude Law",
            castOf(
                "بازیگران »Brie LarsonSamuel L. JacksonBen MendelsohnJude Law",
                "بازیگران"
            )
        )
        assertEquals(
            "Mary Elizabeth Winstead، Woody Harrelson، Michiel Huisman",
            castOf(
                "بازیگران: Mary Elizabeth WinsteadWoody HarrelsonMichiel Huisman",
                "بازیگران"
            )
        )
        assertEquals(
            "Kiana Madeira، Olivia Scott Welch، Benjamin Flores Jr.، Maya Hawke",
            castOf(
                "بازیگران :Kiana MadeiraOlivia Scott WelchBenjamin Flores Jr.Maya Hawke",
                "بازیگران"
            )
        )
    }

    @Test
    fun gluedBoundaryPlusSpaceRunSegments() {
        assertEquals(
            "Jason Statham، Bingbing Li، Rainn Wilson، Cliff Curtis",
            castOf(
                "بازیگران: Jason Statham Bingbing LiRainn Wilson Cliff Curtis",
                "بازیگران"
            )
        )
    }

    @Test
    fun mcNameIsNotGluedSplit() {
        assertEquals(
            "James McDonald، John Smith",
            castOf("بازیگران: James McDonald، John Smith", "بازیگران")
        )
    }

    // ---- و / ve / dot / slash / numbered ----

    @Test
    fun vaJoinedCastGetsCommas() {
        assertEquals(
            "Burcu Biricik، Feyyaz Şerifoğlu، Hande Ataizi، Tamer Levent",
            castOf(
                "بازیگران : Burcu Biricik و Feyyaz Şerifoğlu و Hande Ataizi و Tamer Levent",
                "بازیگران"
            )
        )
        // Trailing «و …» drops the ellipsis.
        assertEquals(
            "Cansel Elçin، Özge Yağız، Emre Bey",
            castOf(
                "بازیگران: Cansel Elçin و Özge Yağız و Emre Bey و …",
                "بازیگران"
            )
        )
        assertEquals(
            "Yelda Eroğlu، Yeşim Çıtak",
            castOf("نویسندگان: Yelda Eroğlu و Yeşim Çıtak", "نویسندگان")
        )
        assertEquals(
            "Gökhan Korkusuz، Redife Zerener",
            castOf("نویسنده: Gökhan Korkusuz ve Redife Zerener", "نویسنده")
        )
    }

    @Test
    fun proseWithVaStaysWhole() {
        val raw = "کارگردان: Ava DuVernay برنده اسکار بهترین ترانه و کاندیدای اسکار بهترین فیلم"
        val value = castOf(raw, "کارگردان")
        assertTrue(value.contains("برنده اسکار بهترین ترانه و کاندیدای"))
    }

    @Test
    fun spacedDotAndSlashGetCommas() {
        assertEquals(
            "James Cromwell، Katherine LaVictoire",
            castOf("ستارگان : James Cromwell  . Katherine LaVictoire", "ستارگان")
        )
        assertEquals(
            "Hilal Saral، Barış Yöş",
            castOf("کارگردان: Hilal Saral .Barış Yöş", "کارگردان")
        )
        assertEquals(
            "Sky Films، Emre Oskay",
            castOf("تهیه کننده: Sky Films / Emre Oskay", "تهیه کننده")
        )
    }

    @Test
    fun numberedCastGetsCommas() {
        assertEquals(
            "مارگو رابی، جرنی اسمالت، مری الیزابت وینستد، رزی پرز",
            castOf(
                "بازیگران: 1-مارگو رابی 2-جرنی اسمالت 3-مری الیزابت وینستد 4-رزی پرز",
                "بازیگران"
            )
        )
    }

    // ---- Role entries, one per line ----

    @Test
    fun roleEntryLinesJoinWithCommasUnderTheirHeading() {
        val raw = """
            لیست بازیگران:
            نقش های اصلی :
                Kim Woo bin درنقش Chi-ho
                Lee Junho درنقش Dong woo
                Kang Ha neul درنقش Kyung jae
            سایر بازیگران :
                Jung So-min درنقش So-min
                Jung Joo-yeon درنقش Eun-hye
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals(
            listOf(
                "Kim Woo bin درنقش Chi-ho، Lee Junho درنقش Dong woo، " +
                    "Kang Ha neul درنقش Kyung jae"
            ),
            fieldsOf(parsed, "نقش های اصلی")
        )
        assertEquals(
            listOf("Jung So-min درنقش So-min، Jung Joo-yeon درنقش Eun-hye"),
            fieldsOf(parsed, "سایر بازیگران")
        )
    }

    @Test
    fun singleRoleEntryStaysWhole() {
        assertEquals(
            "Hyun Bin در نقش An Jung Geun",
            castOf("نقش های اصلی: Hyun Bin در نقش An Jung Geun", "نقش های اصلی")
        )
    }

    // ---- Well-formed lists are untouched ----

    @Test
    fun commaCastUnchanged() {
        assertEquals(
            "Christian Bale، Steve Carell، Ryan Gosling",
            castOf(
                "ستارگان: Christian Bale، Steve Carell، Ryan Gosling",
                "ستارگان"
            )
        )
        // Voice cast keeps its name — role dash.
        assertEquals(
            "Peyton Elizabeth Lee — Prue McKeel، Jacob Tremblay — Curtis",
            castOf(
                "صداپیشگان: Peyton Elizabeth Lee — Prue McKeel، Jacob Tremblay — Curtis",
                "صداپیشگان"
            )
        )
    }

    @Test
    fun producerCompanyNotSpaceSegmented() {
        assertEquals(
            "Walt Disney Pictures",
            castOf("تهیه کننده: Walt Disney Pictures", "تهیه کننده")
        )
    }

    @Test
    fun numberedWithSpacesAfterHyphen() {
        // The dash separator must not split at the number marker.
        assertEquals(
            "بنی چان، جکی چان، ویلی چان",
            castOf(
                "تهیه کننده: 1- بنی چان 2- جکی چان 3- ویلی چان",
                "تهیه کننده"
            )
        )
    }

    @Test
    fun gluedSingleNameBecomesSpaceNotComma() {
        // One glued name, not two people.
        assertEquals(
            "Sung Won Cho",
            castOf(
                "ستارگان: Ashe Wagner, Jason Marnocha, SungWon Cho",
                "ستارگان"
            ).substringAfterLast("، ")
        )
        assertEquals(
            "Jero Point",
            castOf("کارگردان: JeroPoint", "کارگردان")
        )
    }

    @Test
    fun supportingRoleBlockStaysUnderItsHeading() {
        val raw = """
            نقش های مکمل:
            Choi Jin Hyuk در نقش Jang Bong Hwan
            Yoo Min-Kyu در نقش Prince Youngpyeong
            Na In-Woo در نقش Kim Byeong-In
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals(
            listOf(
                "Choi Jin Hyuk در نقش Jang Bong Hwan، " +
                    "Yoo Min-Kyu در نقش Prince Youngpyeong، " +
                    "Na In-Woo در نقش Kim Byeong-In"
            ),
            fieldsOf(parsed, "سایر بازیگران")
        )
        assertTrue(fieldsOf(parsed, "بازیگران").isEmpty())
    }

    @Test
    fun allCapsAwardsTitlesNotSegmented() {
        val raw = "بازیگران: ALL WE IMAGINE AS LIGHT EMILIA PÉREZ"
        assertEquals(
            "ALL WE IMAGINE AS LIGHT EMILIA PÉREZ",
            castOf(raw, "بازیگران")
        )
    }
}
