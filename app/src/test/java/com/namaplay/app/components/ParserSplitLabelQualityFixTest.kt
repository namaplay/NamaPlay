package com.namaplay.app.components

import com.namaplay.app.data.repository.parseDescriptionQualitySizes
import com.namaplay.app.data.repository.parseQualityDisplayTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 42 fix regressions — one test per problem class (P1–P8,
 * P12, P13, P16), synthetic descriptions shaped exactly like the
 * live provider lines the census found (item ids in the comments
 * are the live items; the descriptions are minimal reproductions,
 * not copies of full live text).
 *
 * P1 — plot prose swallowed into a wrong card, plot blank (71 items).
 * P2 — کیفیت line routed to یادداشت (147 items).
 * P3 — unmapped label variants (منبع, سایر عناوین فیلم, زبان فیلم,
 * قسمت ها, روزهای پخش, …).
 * P4 — per-quality / per-episode sizes dropped.
 * P5 — bare Latin lines dropped (cast "X as Y", awards winners,
 * bare titles).
 * P6 — typo labels (کفیت, نام پپارسی, چسبده).
 * P7 — inverted provider rating "۱۰/6٫7" shown verbatim.
 * P8 — فرمت "mp4 , mkv" truncated to mp4.
 * P12 — prose in the زبان card.
 * P13 — detached "+" in age values, doubled separators.
 * P16 — small real cases (size-only کیفیت, split نام فارسی فیلم,
 * colon-less مدت فیلم, English dates, bare-year conflict, …).
 */
class ParserSplitLabelQualityFixTest {

    private fun fieldsOf(parsed: ParsedDescription, label: String): List<String> =
        parsed.fields.filter { it.label == label }.map { it.value }

    private fun anyField(parsed: ParsedDescription, label: String, contains: String): Boolean =
        fieldsOf(parsed, label).any { contains in it }

    // ---- P1: plot prose must survive a split-label trap ----

    @Test
    fun p1LanguageSplitLabelDoesNotEatPlot() {
        // Ghost of Tsushima (15434): "زبان فیلم:" left a pending
        // "زبان" and the plot prose completed it — the plot went
        // blank and the زبان card held the plot.
        val raw = """
            نام پارسی: روح تسوشیما
            زبان فیلم: انگلیسی
            خلاصه داستان:
            داستان سامورایی است که در جزیره تسوشیما زندگی می کند و برای نجات سرزمینش می جنگد.
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue("P1: plot must be non-blank", parsed.plot.isNotBlank())
        assertTrue("P1: plot holds the samurai sentence", "سامورایی" in parsed.plot)
        assertTrue("P1: زبان card holds only the language", anyField(parsed, "زبان", "انگلیسی"))
        assertFalse(
            "P1: no زبان card holds plot prose",
            fieldsOf(parsed, "زبان").any { "سامورایی" in it }
        )
    }

    @Test
    fun p1VolumeSplitLabelDoesNotEatPlot() {
        // Black Widow (12719): "حجم کیفیت 480 و 720 هاردساب:" left
        // a pending "حجم" and the plot completed it.
        val raw = """
            نام پارسی: بیوه سیاه
            حجم کیفیت 480 و 720 هاردساب:
            خلاصه داستان:
            ناتاشا رومانوف با گذشته خود روبرو می شود و به خانواده اش باز می گردد.
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue("P1: plot must be non-blank", parsed.plot.isNotBlank())
        assertTrue("P1: plot holds the Natasha sentence", "ناتاشا" in parsed.plot)
    }

    @Test
    fun p1OtherNameSplitLabelDoesNotEatPlot() {
        // I Am What I Am 2 (31071) / WAR IS OVER (23648): "نام دیگر
        // انیمیشن:" left a pending "نام دیگر" and the plot became
        // the نام value.
        val raw = """
            نام پارسی: من همان چیزی هستم که هستم 2
            نام دیگر انیمیشن: Xiong Mao
            خلاصه داستان:
            پسر جوانی با یک شیر رقصان به مسابقه بزرگ شهر می رود و رویای خود را دنبال می کند.
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue("P1: plot must be non-blank", parsed.plot.isNotBlank())
        assertTrue("P1: plot holds the dancer sentence", "شیر رقصان" in parsed.plot)
        assertFalse(
            "P1: no نام card holds plot prose",
            parsed.fields.filter { it.label.startsWith("نام") }
                .any { "شیر رقصان" in it.value }
        )
    }

    // ---- P2: کیفیت with U+2212 dashes, and WEB-DL ----

    @Test
    fun p2MinusSignQualityRangeHasPills() {
        // Seance (14426): "کیفیت : BluRay ۷۲۰−−−۱۰۸۰" — the dashes
        // are U+2212 MINUS SIGN, so no token matched and the line
        // became a یادداشت.
        val raw = """
            نام پارسی: مراسم
            کیفیت: BluRay ۷۲۰−−−۱۰۸۰
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue("P2: کیفیت card exists", fieldsOf(parsed, "کیفیت").isNotEmpty())
        val tokens = parseQualityDisplayTokens(fieldsOf(parsed, "کیفیت").first())
        assertTrue("P2: 720 pill exists", tokens.any { "720" in it })
        assertTrue("P2: 1080 pill exists", tokens.any { "1080" in it })
        assertFalse(
            "P2: no یادداشت holds the quality numbers",
            fieldsOf(parsed, "یادداشت").any { "720" in it || "1080" in it }
        )
    }

    // ---- P3: label variants map to their canonical card ----

    @Test
    fun p3LabelVariantsMapToCanonicalCards() {
        val raw = """
            نام پارسی: تست
            منبع: promoviez
            سایر عناوین فیلم: عنوان دیگر
            زبان فیلم: انگلیسی
            قسمت ها: 12
            روزهای پخش: شنبه
            فرمت ویدئو: mkv
            کشورها: ژاپن
            محصول سرویس: Netflix
            کیفیت فیلم: 720
            زمان هر قسمت: 45 دقیقه
            امتیاز مستند: 8.5/10
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue("P3: منبع card exists", anyField(parsed, "منبع", "promoviez"))
        assertTrue("P3: سایر عناوین card exists", anyField(parsed, "سایر عناوین", "عنوان دیگر"))
        assertTrue("P3: زبان card holds انگلیسی", anyField(parsed, "زبان", "انگلیسی"))
        assertTrue("P3: تعداد قسمت ها card holds 12", anyField(parsed, "تعداد قسمت ها", "12"))
        assertTrue("P3: روز پخش card holds شنبه", anyField(parsed, "روز پخش", "شنبه"))
        assertTrue("P3: فرمت card holds mkv", anyField(parsed, "فرمت", "mkv"))
        assertTrue(
            "P3: country card holds ژاپن",
            parsed.fields.any { it.label in setOf("کشور", "محصول کشور") && "ژاپن" in it.value }
        )
        assertTrue("P3: شبکه card holds Netflix", anyField(parsed, "شبکه", "Netflix"))
        assertTrue("P3: کیفیت card holds 720", anyField(parsed, "کیفیت", "720"))
        assertTrue("P3: مدت زمان card holds 45", anyField(parsed, "مدت زمان", "45"))
        assertTrue("P3: امتیاز card holds 8.5", anyField(parsed, "امتیاز", "8.5"))
    }

    // ---- P4: per-quality sizes ----

    @Test
    fun p4PerQualityVolumeLineSizesReachVolumeCard() {
        // "حجم کیفیت 720 دوبله: 535 مگابایت--1.6 گیگابایت" — the
        // sizes after the colon belong to حجم, never to a note.
        val raw = """
            نام پارسی: تست
            کیفیت: 720-----1080
            حجم کیفیت 720 دوبله: 535 مگابایت--1.6 گیگابایت
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "P4: حجم card holds the size range",
            anyField(parsed, "حجم", "535") && anyField(parsed, "حجم", "1.6")
        )
        assertFalse(
            "P4: no یادداشت holds the sizes",
            fieldsOf(parsed, "یادداشت").any { "535" in it || "مگابایت" in it }
        )
        val sizes = parseDescriptionQualitySizes(raw)
        assertTrue(
            "P4: the range attaches to the named quality only (720), " +
                "never zipped onto 1080",
            sizes.pairs.any { it.token == "720" && it.size.maxBytes != null } &&
                sizes.pairs.none { it.token == "1080" }
        )
    }

    @Test
    fun p4VolumeFileLineSizesParse() {
        // "حجم فایل: 898 + 480 + 980 مگابایت / 1.75 گیگابایت".
        val raw = """
            نام پارسی: تست
            کیفیت: 480-----720-----1080-----2160
            حجم فایل: 898 + 480 + 980 مگابایت / 1.75 گیگابایت
        """.trimIndent()
        val sizes = parseDescriptionQualitySizes(raw)
        assertEquals("P4: four sizes parse from the حجم فایل line", 4, sizes.pairs.size)
    }

    // ---- P5: bare Latin lines ----

    @Test
    fun p5CastRoleLineGoesToCast() {
        // Backstreet Rookie (7538): "Lee Joon-gi as Kim Hee-woo".
        val raw = """
            نام پارسی: تازه کار خیابان پشتی
            بازیگران: لی جون گی
            Lee Joon-gi as Kim Hee-woo
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "P5: the role line is a cast entry",
            parsed.fields.filter { it.label == "بازیگران" }
                .any { "Lee Joon-gi as Kim Hee-woo" in it.value }
        )
    }

    @Test
    fun p5BareTitleBecomesFilmCard() {
        // 97th Academy Awards (27630): "DUNE: PART TWO" — a bare
        // title line is content, shown as the فیلم card.
        val raw = """
            نام پارسی: نود و هفتمین دوره جوایز اسکار
            ژانر: مستند
            DUNE: PART TWO
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "P5: the bare title is shown as a فیلم card",
            anyField(parsed, "فیلم", "DUNE: PART TWO")
        )
    }

    @Test
    fun p5AwardsWinnerLineGoesToAwards() {
        // Golden Globes (26943): "A COMPLETE UNKNOWN" under a جوایز
        // heading is a ceremony winner, not a new film.
        val raw = """
            نام پارسی: گلدن گلوب
            جوایز: بهترین فیلم
            A COMPLETE UNKNOWN
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "P5: the winner line appends to جوایز",
            anyField(parsed, "جوایز", "A COMPLETE UNKNOWN")
        )
        assertFalse(
            "P5: no فیلم card is created for the winner",
            fieldsOf(parsed, "فیلم").any { "A COMPLETE UNKNOWN" in it }
        )
    }

    // ---- P6: typo labels ----

    @Test
    fun p6TypoLabelsMap() {
        val raw = """
            نام پارسی: پرستیژ
            کفیت: 720-----1080
            نام پپارسی: اتفاق
            زیرنویس چسبده پارسی
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue("P6: کفیت maps to کیفیت", fieldsOf(parsed, "کیفیت").isNotEmpty())
        assertTrue(
            "P6: نام پپارسی maps to نام پارسی",
            parsed.fields.filter { it.label == "نام پارسی" }.any { "اتفاق" in it.value }
        )
        assertTrue(
            "P6: چسبده normalises to چسبیده in the subtitle card",
            fieldsOf(parsed, "زیرنویس و دوبله").any { "چسبیده" in it }
        )
    }

    // ---- P7: inverted / typo ratings ----

    @Test
    fun p7InvertedPersianRatingNormalises() {
        // Malang (6612): "امتیاز: ۱۰/6٫7" shown verbatim as "۱۰/6.7".
        val raw = """
            نام پارسی: ملنگ
            امتیاز: ۱۰/6٫7
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals(
            "P7: the reversed rating reads 6.7/10",
            listOf("6.7/10"), fieldsOf(parsed, "امتیاز")
        )
    }

    @Test
    fun p7DoubledDigitRatingTypoNormalises() {
        // Doctor Strange (15411): "امتیاز فیلم: 77/10".
        val raw = """
            نام پارسی: دکتر استرنج
            امتیاز فیلم: 77/10
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "P7: the doubled-digit typo reads 7.7/10",
            fieldsOf(parsed, "امتیاز").any { it == "7.7/10" } ||
                fieldsOf(parsed, "امتیاز فیلم").any { it == "7.7/10" }
        )
    }

    // ---- P8: فرمت union ----

    @Test
    fun p8FormatUnionKeepsAllFormats() {
        // Makmum (19241): "فرمت: mp4, mkv" truncated to mp4 only.
        val raw = """
            نام پارسی: مکموم
            کیفیت: WEB-DL
            فرمت: mp4, mkv
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "P8: both formats survive",
            fieldsOf(parsed, "فرمت").any { "mp4" in it && "mkv" in it }
        )
    }

    // ---- P12: prose in the زبان card ----

    @Test
    fun p12LanguageCardHoldsNoProse() {
        // Lego Batman (7032): "[سال انتشار]=سال2017 زبان کارتون:
        // انگلیسی" — the year and the language glued into the date
        // card.
        val raw = """
            نام پارسی: لگو بتمن
            سال2017 زبان کارتون: انگلیسی
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue("P12: زبان card holds انگلیسی", anyField(parsed, "زبان", "انگلیسی"))
        assertFalse(
            "P12: no date card holds language text",
            parsed.fields.filter { it.label.startsWith("سال") || it.label.startsWith("تاریخ") }
                .any { "انگلیسی" in it.value || "زبان" in it.value }
        )
        assertTrue(
            "P12: the bare year is a سال انتشار value",
            parsed.fields.any {
                (it.label == "سال انتشار") && "2017" in it.value
            }
        )
    }

    // ---- P13: separators ----

    @Test
    fun p13DetachedPlusAndDoubledSeparatorsCollapse() {
        val raw = """
            نام پارسی: تست
            رده سنی: + 16
            ژانر: اکشن،،،،،، درام
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "P13: the detached plus is gone from the age value",
            fieldsOf(parsed, "رده سنی").any { it.trim() == "16" }
        )
        assertTrue(
            "P13: doubled separators collapse to one",
            fieldsOf(parsed, "ژانر").any { it == "اکشن، درام" }
        )
    }

    // ---- P16: small real cases ----

    @Test
    fun p16SizeOnlyQualityBecomesVolume() {
        // "کیفیت: 837 مگابایت" — a size, not a note.
        val raw = """
            نام پارسی: تست
            کیفیت: 837 مگابایت
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue("P16: the size is a حجم value", anyField(parsed, "حجم", "837"))
        assertFalse(
            "P16: no یادداشت holds the size",
            fieldsOf(parsed, "یادداشت").any { "837" in it }
        )
    }

    @Test
    fun p16PersianNameFilmLabelDoesNotSplit() {
        // Red Beard (9447): "نام فارسی فیلم: ریش قرمز" split into
        // [نام]="نام فارسی" + [فیلم]="ریش قرمز".
        val raw = """
            نام فارسی فیلم: ریش قرمز
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "P16: the Persian title is a نام پارسی value",
            anyField(parsed, "نام پارسی", "ریش قرمز")
        )
        assertFalse(
            "P16: no فیلم card holds the title",
            fieldsOf(parsed, "فیلم").any { "ریش قرمز" in it }
        )
    }

    @Test
    fun p16ColonlessDurationDoesNotGlueIntoGenre() {
        // Indiana Jones and the Last Crusade (5213): "مدت فیلم 128
        // دقیقه" glued into ژانر.
        val raw = """
            نام پارسی: ایندیانا جونز
            ژانر: ماجراجویی
            مدت فیلم 128 دقیقه
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "P16: the duration is a مدت زمان value",
            anyField(parsed, "مدت زمان", "128")
        )
        assertFalse(
            "P16: the ژانر card holds no duration",
            fieldsOf(parsed, "ژانر").any { "128" in it }
        )
    }

    @Test
    fun p16EnglishDateKeepsMonthAndDay() {
        // Goodfellas (7234): "تاریخ اکران: September 21, 1990"
        // reduced to the year 1990.
        val raw = """
            نام پارسی: رفقای خوب
            تاریخ اکران: September 21, 1990
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "P16: the full English date is shown",
            fieldsOf(parsed, "تاریخ انتشار").any {
                "September" in it && "21" in it && "1990" in it
            }
        )
    }

    @Test
    fun p16ProductionAndReleaseYearsBothKept() {
        // Death Note: سال تولید 2006 vs تاریخ انتشار 2007 — the
        // release year was dropped as a "conflict".
        val raw = """
            نام پارسی: دفتر مرگ
            سال تولید: 2006
            تاریخ انتشار: 2007
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue("P16: سال تولید kept", anyField(parsed, "سال تولید", "2006"))
        assertTrue("P16: تاریخ انتشار kept", anyField(parsed, "تاریخ انتشار", "2007"))
    }

    @Test
    fun p16SubtitleHasBecomesPersianSubtitle() {
        // "زیرنویس فارسی: دارد" (76x) — a bare "دارد" under a
        // subtitle label is the statement the card itself makes.
        val raw = """
            نام پارسی: تست
            زیرنویس فارسی: دارد
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "P16: the subtitle card states زیرنویس پارسی",
            fieldsOf(parsed, "زیرنویس و دوبله").any { "زیرنویس پارسی" in it }
        )
    }

    @Test
    fun p16StatusSentenceUnderAirDayGoesToStatus() {
        val raw = """
            نام پارسی: تست
            روزهای پخش: به پایان رسیده است
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "P16: the status sentence is a وضعیت value",
            parsed.fields.any {
                it.label.startsWith("وضعیت") && "به پایان رسیده" in it.value
            }
        )
        assertFalse(
            "P16: no روز card holds the status sentence",
            fieldsOf(parsed, "روز پخش").any { "به پایان رسیده" in it }
        )
    }

    @Test
    fun p16ServiceWordIsNotACountry() {
        // "محصول : سرویس نتفلیکس" (18922): "سرویس" became a bogus
        // country and the platform name was lost.
        val raw = """
            نام پارسی: تست
            محصول: سرویس نتفلیکس
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "P16: Netflix is a شبکه value",
            anyField(parsed, "شبکه", "Netflix")
        )
        assertFalse(
            "P16: no country card holds the word سرویس",
            parsed.fields.filter {
                it.label == "محصول کشور" || it.label == "کشور"
            }.any { "سرویس" in it.value }
        )
    }

    @Test
    fun p16ParenEnglishTitleBecomesOriginalTitle() {
        // "رویال رامبل (به انگلیسی: Royal Rumble)".
        val raw = """
            نام پارسی: رویال رامبل
            رویال رامبل (به انگلیسی: Royal Rumble)
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "P16: the parenthesised English title is the نام اصلی",
            anyField(parsed, "نام اصلی", "Royal Rumble")
        )
    }

    @Test
    fun p3ColonlessLongestLabelWins() {
        // Round 42: the colon-less alternation listed the short
        // label first, so "محصول کمپانی DC" became [محصول کشور]=
        // "کمپانی DC" instead of [شرکت تولید]="DC".
        val raw = """
            نام پارسی: تست
            محصول کمپانی DC
            زبان فیلم انگلیسی
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "P3: محصول کمپانی maps to شرکت تولید",
            anyField(parsed, "شرکت تولید", "DC")
        )
        assertFalse(
            "P3: no محصول کشور card holds the company word",
            parsed.fields.filter {
                it.label == "محصول کشور" || it.label == "کشور"
            }.any { "کمپانی" in it.value }
        )
        assertTrue(
            "P3: زبان فیلم maps to زبان, not زبان='فیلم …'",
            anyField(parsed, "زبان", "انگلیسی")
        )
    }

    @Test
    fun p16ImdbRatingLineBecomesRating() {
        // "IMDb : 7.8/10" — the IMDb tag is the rating's source, not
        // a title; the old code glued the line onto the نام/فیلم card.
        val raw = """
            نام پارسی: تست
            IMDb : 7.8/10
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "P16: the IMDb rating is an امتیاز value",
            anyField(parsed, "امتیاز", "7.8/10")
        )
        assertFalse(
            "P16: no نام card holds the rating line",
            parsed.fields.filter { it.label.startsWith("نام") }
                .any { "7.8" in it.value }
        )
    }

    @Test
    fun p5PlayerPlaybackLineIsANoteNotAName() {
        // "فیلم با vlc , km player ,.... پخش می شود" — playback
        // chrome naming the players, not a title; the old code glued
        // it onto the نام card.
        val raw = """
            نام پارسی: تست
            فیلم با vlc , km player ,.... پخش می شود
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "P5: the playback line is kept once as a یادداشت",
            fieldsOf(parsed, "یادداشت").any { "vlc" in it }
        )
        assertFalse(
            "P5: no نام card holds the playback line",
            parsed.fields.filter { it.label.startsWith("نام") }
                .any { "vlc" in it.value }
        )
    }

    @Test
    fun p16EndOfSeasonIsStatusNotAirDay() {
        // "روز پخش: پایان فصل سوم" — the end of a season is a
        // status, not an airing day.
        val raw = """
            نام پارسی: تست
            روز پخش: پایان فصل سوم
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "P16: پایان فصل سوم is a وضعیت value",
            parsed.fields.any {
                it.label.startsWith("وضعیت") && "پایان فصل سوم" in it.value
            }
        )
        assertFalse(
            "P16: no روز card holds the status sentence",
            fieldsOf(parsed, "روز پخش").any { "پایان فصل" in it }
        )
    }

    @Test
    fun p16BareOriginalTitleWithoutColonIsKept() {
        // The Last Mercenary (12695): "نام اصلی   The Last
        // Mercenary" (no colon, extra spaces) — the title was glued
        // onto the امتیاز field and then dropped by the rating
        // post-process, so only "Mercenary" survived (via the search
        // hint).
        val raw = """
            نام پارسی فیلم: آخرین مزدور
            امتیاز فیلم: 5.4 / 10
            نام اصلی   The Last Mercenary
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "P16: the bare نام اصلی line is a نام اصلی value",
            anyField(parsed, "نام اصلی", "The Last Mercenary")
        )
        assertTrue(
            "P16: the rating survives untouched",
            anyField(parsed, "امتیاز فیلم", "5.4/10")
        )
    }

    @Test
    fun p16ReportTrackIsASubtitlePart() {
        // "زبان : انگلیسی + دوبله پارسی و گزارش پارسی" (15301) —
        // the گزارش track is a Persian audio track, not a word to
        // drop.
        val raw = """
            نام پارسی: تست
            زبان : انگلیسی + دوبله پارسی و گزارش پارسی
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "P16: the گزارش track is a subtitle part",
            fieldsOf(parsed, "زیرنویس و دوبله").any { "گزارش پارسی" in it }
        )
        assertTrue(
            "P16: the language stays in زبان",
            anyField(parsed, "زبان", "انگلیسی")
        )
    }

    @Test
    fun p16StudioNameIsACompanyNotACountry() {
        // "محصول :Amazon Studios" (13461) — "Studios" became a bogus
        // country and "Amazon" became Prime Video.
        val raw = """
            نام پارسی: تست
            محصول :Amazon Studios
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "P16: Amazon Studios is a شرکت تولید value",
            anyField(parsed, "شرکت تولید", "Amazon Studios")
        )
        assertFalse(
            "P16: no country card holds Studios",
            parsed.fields.filter {
                it.label == "محصول کشور" || it.label == "کشور"
            }.any { "Studios" in it.value }
        )
        assertFalse(
            "P16: no شبکه card claims Prime Video for a studio",
            fieldsOf(parsed, "شبکه").any { "Prime Video" in it }
        )
    }

    @Test
    fun p16SizeListQualityBecomesVolume() {
        // "کیفیت : 453 + 673 + 906 مگابایت" — a کیفیت line of bare
        // sizes joined by "+" is حجم data, not a note.
        val raw = """
            نام پارسی: تست
            کیفیت : 453 + 673 + 906 مگابایت
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "P16: the size list is a حجم value",
            anyField(parsed, "حجم", "453") && anyField(parsed, "حجم", "906")
        )
        assertFalse(
            "P16: no یادداشت holds the sizes",
            fieldsOf(parsed, "یادداشت").any { "453" in it || "مگابایت" in it }
        )
    }

    @Test
    fun p6ChesidehTypoNormalises() {
        // "زیرنویس چسیده پارسی" — one more چسبیده typo shape.
        val raw = """
            نام پارسی: تست
            زیرنویس چسیده پارسی
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "P6: چسیده normalises to چسبیده in the subtitle card",
            fieldsOf(parsed, "زیرنویس و دوبله").any { "چسبیده" in it }
        )
    }

    // ---- Batch 2: WF-47 dash-glued کیفیت lines ----

    @Test
    fun wf47DashGluedQualityChainSplits() {
        // "BluRay 1080p-720-480", "480-720-1080" — a single dash
        // between quality numbers is glue, not a range marker, so
        // the whole chain became one یادداشت.
        assertEquals(
            "WF47: dash-glued chain splits into three tokens",
            listOf("1080p BluRay", "720", "480"),
            parseQualityDisplayTokens("BluRay 1080p-720-480")
        )
        assertEquals(
            "WF47: bare dash-glued chain splits",
            listOf("480", "720", "1080"),
            parseQualityDisplayTokens("480-720-1080")
        )
        assertEquals(
            "WF47: U+2212 minus chain splits too",
            listOf("720", "1080"),
            parseQualityDisplayTokens("۷۲۰−۱۰۸۰")
        )
    }

    @Test
    fun wf47CapsPQualityToken() {
        // "WEB-DL 720P" — a capital P made the word miss the token
        // regex and the chunk fell to a note.
        assertEquals(
            "WF47: capital-P quality tokenises",
            listOf("720p WEB-DL"),
            parseQualityDisplayTokens("WEB-DL 720P")
        )
        assertEquals(
            "WF47: slash-joined caps-P list tokenises (the WEB-DL " +
                "descriptor is not inherited across a slash — the " +
                "dash-range rule only, Gran Torino caveat)",
            listOf("720p WEB-DL", "1080p"),
            parseQualityDisplayTokens("WEB-DL 720P/1080P")
        )
    }

    @Test
    fun wf47ParenKindQuality() {
        // "کیفیت: (زیرنویس)720 ----480(دوبله)" (serie 7477) — a
        // parenthesised track kind glued to the number yielded no
        // token at all.
        assertEquals(
            "WF47: parenthesised kind words strip before tokenising",
            listOf("720", "480"),
            parseQualityDisplayTokens("(زیرنویس)720 ----480(دوبله)")
        )
    }

    @Test
    fun wf47DotGlueQuality() {
        // "720p.WEB-DL/ 480p.WEB-DL" — a dot between a quality
        // number and a tag word glued them into one word.
        assertEquals(
            "WF47: dot-glued tag splits from the number",
            listOf("720p WEB-DL", "480p WEB-DL"),
            parseQualityDisplayTokens("720p.WEB-DL/ 480p.WEB-DL")
        )
    }

    @Test
    fun wf47WebHdtvAndBareWeb() {
        // "WEB-HDTV 720P" is a release tag like WEB-DL; a bare
        // "WEB" ("/WEB/480P/720P") is half a tag, not prose.
        assertEquals(
            "WF47: WEB-HDTV is a descriptor word",
            listOf("720p WEB-HDTV"),
            parseQualityDisplayTokens("WEB-HDTV 720P")
        )
        assertEquals(
            "WF47: bare WEB drops, the numbers tokenise",
            listOf("480p", "720p"),
            parseQualityDisplayTokens("/WEB/480P/720P")
        )
    }

    @Test
    fun wf47Quality144IsARealTier() {
        // "144p-240p-360p-480p-720p" (movie 5931) — 144p is a real
        // tier; without it the first token was dropped.
        assertEquals(
            "WF47: 144p tokenises",
            listOf("144p", "240p", "360p", "480p", "720p"),
            parseQualityDisplayTokens("144p-240p-360p-480p-720p")
        )
    }

    @Test
    fun wf47BlurayOnlyQualityRoutesToFormat() {
        // "کیفیت: بلوری BluRay" (movies 1714, 1682) — only
        // release-tag words, so the whole value is the format,
        // not a note.
        val raw = """
            نام پارسی: تست
            کیفیت: بلوری BluRay
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "WF47: بلوری BluRay is a فرمت value (format " +
                "normalisation splits it into comma-joined tags)",
            fieldsOf(parsed, "فرمت").any { "بلوری" in it && "bluray" in it }
        )
        assertFalse(
            "WF47: no یادداشت holds the release tags",
            fieldsOf(parsed, "یادداشت").any { "بلوری" in it || "BluRay" in it }
        )
    }

    // ---- Batch 2: WF-4 امتیاز فیلم lines ----

    @Test
    fun wf4SemicolonColonRating() {
        // "امتیاز فیلم؛: 5.9/10" (movies 16475/16470) — the "؛:"
        // separator glued the rating onto نام اصلی.
        val raw = """
            نام اصلی: تست فیلم
            امتیاز فیلم؛: 5.9/10
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "WF4: ؛: rating lands in its own card",
            anyField(parsed, "امتیاز فیلم", "5.9/10")
        )
        assertEquals(
            "WF4: نام اصلی stays clean",
            listOf("تست فیلم"),
            fieldsOf(parsed, "نام اصلی")
        )
    }

    @Test
    fun wf4ColonlessRatingFilm() {
        // "امتیاز فیلم 6.7/10" (movie 3380) — the colon-less
        // alternation had no امتیاز فیلم/سریال/انیمه/IMDB forms.
        val raw = """
            نام پارسی: تست
            امتیاز فیلم 8.4/10
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "WF4: colon-less امتیاز فیلم lands in its own card",
            anyField(parsed, "امتیاز فیلم", "8.4/10")
        )
    }

    // ---- Batch 2: colon-less "»", زبان اصلی, subtitles ----

    @Test
    fun colonlessGuillemetLanguage() {
        // "زبان »دوبله پارسی + انگلیسی" — the "»" stayed in the
        // value ("»دوبله" is not the kind word "دوبله"), so the
        // subtitle extraction failed and دوبله پارسی leaked into زبان.
        val raw = """
            نام پارسی: تست
            زبان »دوبله پارسی + انگلیسی
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "» separator: زبان holds only the language",
            anyField(parsed, "زبان", "انگلیسی")
        )
        assertFalse(
            "» separator: no زبان card holds the dub track",
            fieldsOf(parsed, "زبان").any { "دوبله" in it }
        )
        assertTrue(
            "» separator: دوبله پارسی is a subtitle track",
            anyField(parsed, "زیرنویس و دوبله", "دوبله پارسی")
        )
    }

    @Test
    fun languageOriginalKept() {
        // "زبان: زبان اصلی (هندی) همراه با دوبله پارسی" (movie
        // 4533) — "زبان اصلی" is the original language, not a
        // placeholder; the old strip deleted it (and left a doubled
        // separator behind).
        val raw = """
            نام پارسی: تست
            زبان: زبان اصلی (هندی) همراه با دوبله پارسی
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "زبان اصلی: the original language stays in زبان",
            anyField(parsed, "زبان", "زبان اصلی (هندی)")
        )
        assertTrue(
            "زبان اصلی: the dub track still classifies",
            anyField(parsed, "زیرنویس و دوبله", "دوبله پارسی")
        )
        assertFalse(
            "زبان اصلی: no doubled separator survives",
            fieldsOf(parsed, "زبان").any { "، ،" in it || ", ," in it }
        )
    }

    @Test
    fun languageOriginalBare() {
        // "زبان: زبان اصلی" (movie 12359) — the bare phrase is the
        // زبان value, not a reason to drop the card.
        val raw = """
            نام پارسی: تست
            زبان: زبان اصلی
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "زبان اصلی: bare phrase is the زبان value",
            anyField(parsed, "زبان", "زبان اصلی")
        )
    }

    @Test
    fun languageLatinNameKept() {
        // "زبان: انگلیسی, Vietnamese دوبله فارسی" (movie 8199
        // Rambo) — the Latin language name was dropped as a title
        // fragment because it was not a known language.
        val raw = """
            نام پارسی: تست
            زبان: انگلیسی, Vietnamese دوبله فارسی
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "Latin language: انگلیسی stays in زبان",
            anyField(parsed, "زبان", "انگلیسی")
        )
        assertTrue(
            "Latin language: Vietnamese is shown, not dropped",
            fieldsOf(parsed, "زیرنویس و دوبله").any { "Vietnamese" in it }
        )
        assertTrue(
            "Latin language: the dub track still classifies",
            anyField(parsed, "زیرنویس و دوبله", "دوبله پارسی")
        )
    }

    @Test
    fun subtitleHardSubQualifier() {
        // "زیرنویس: دارد (HardSub)" — the parenthetical is a
        // qualifier, not a reason to drop the track; HardSub is a
        // burned-in (چسبیده) track.
        val raw = """
            نام پارسی: تست
            زیرنویس: دارد (HardSub)
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "HardSub: دارد (HardSub) is a چسبیده track",
            anyField(parsed, "زیرنویس و دوبله", "زیرنویس چسبیده پارسی")
        )
    }

    @Test
    fun subtitleParenQualifierKept() {
        // "زیرنویس: دارد (با متن ترانه)" — any other qualifier is
        // kept verbatim on the track.
        val raw = """
            نام پارسی: تست
            زیرنویس: دارد (با متن ترانه)
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "qualifier: the parenthetical survives on the track",
            anyField(parsed, "زیرنویس و دوبله", "زیرنویس پارسی (با متن ترانه)")
        )
    }

    @Test
    fun subtitleAddedBecomesNote() {
        // "زیرنویس اضافه شد" — an announcement that subtitles were
        // added, not a subtitle track.
        val raw = """
            نام پارسی: تست
            زیرنویس اضافه شد
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "اضافه شد: the announcement is a note",
            anyField(parsed, "یادداشت", "زیرنویس اضافه شد")
        )
        assertFalse(
            "اضافه شد: no subtitle card claims a track",
            fieldsOf(parsed, "زیرنویس و دوبله").isNotEmpty()
        )
    }

    @Test
    fun subtitleTypoWholeWord() {
        // "زیرنویس چسبید پارسی + دوبله پارس" (serie 7080) — more
        // چسبیده typos and "پارس" for پارسی; whole-word only, so
        // the correct "چسبیده"/"پارسی" are never touched.
        val raw = """
            نام پارسی: تست
            زیرنویس چسبید پارسی + دوبله پارس
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "typos: چسبید/پارس normalise whole-word",
            fieldsOf(parsed, "زیرنویس و دوبله")
                .any { "زیرنویس چسبیده پارسی" in it && "دوبله پارسی" in it }
        )
        assertFalse(
            "typos: no doubled ه survives",
            fieldsOf(parsed, "زیرنویس و دوبله").any { "چسبیدهه" in it }
        )
    }

    // ---- Batch 2: censorship note, role lines, FASIL, labels ----

    @Test
    fun censorshipNoteFromLinkMeta() {
        // "ام کی وی پنجم: کیفیت 720 دوبله بدون سانسور" (movies
        // 6508, 6586) — the link line is chrome, but the censorship
        // note on it is real content about the track.
        val raw = """
            نام پارسی: تست
            ام کی وی پنجم: کیفیت 720 دوبله بدون سانسور
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "censorship: بدون سانسور survives as a note",
            anyField(parsed, "یادداشت", "بدون سانسور")
        )
    }

    @Test
    fun minorRoleLines() {
        // "Kim Ji-seok در نقش drunken man (نقش کوتاه)" (movie
        // 23653), "Jung So-min (نقش کوتاه)" (serie 11804) — minor
        // cast entries that glued onto حجم; a plain "در نقش" line
        // is a cast entry.
        val raw = """
            نام پارسی: تست
            حجم: 500 مگابایت
            Kim Ji-seok در نقش drunken man (نقش کوتاه)
            Cho Seung-woo در نقش Kim Won-bong
            Jung So-min (نقش کوتاه)
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "roles: minor-role lines are سایر بازیگران",
            fieldsOf(parsed, "سایر بازیگران")
                .any { "Kim Ji-seok" in it && "Jung So-min" in it }
        )
        assertTrue(
            "roles: plain در نقش line is بازیگران",
            anyField(parsed, "بازیگران", "Cho Seung-woo در نقش Kim Won-bong")
        )
        assertEquals(
            "roles: حجم stays clean",
            listOf("500 مگابایت"),
            fieldsOf(parsed, "حجم")
        )
    }

    @Test
    fun fasilSeasonListKept() {
        // "کیفیت: فصل اول و سوم و چهارم 720" (serie 7939) — the
        // season list IS the content (which seasons the track
        // covers); the blanket فصل strip deleted the first season.
        val raw = """
            نام پارسی: تست
            کیفیت: فصل اول و سوم و چهارم 720
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "FASIL: the 720 token survives",
            anyField(parsed, "کیفیت", "720")
        )
        assertTrue(
            "FASIL: the season list survives as a note",
            fieldsOf(parsed, "یادداشت").any { "فصل اول" in it && "سوم" in it }
        )
    }

    @Test
    fun newLabelVariants() {
        // "نام های انگلیسی" (10600), "نام های فارسی" (10690),
        // "نام پارسی برنامه" (13047), "محصول سال" (7517), "شبکه
        // پخش دوبله" (10270), "حجم هر قسمت دوبله" (6040),
        // "عوامل دوبله" (2699).
        val raw = """
            نام های انگلیسی: Test Film
            نام های فارسی: فیلم تست
            محصول سال: 2020
            شبکه پخش دوبله: شبکه سه
            حجم هر قسمت دوبله: 400--450 مگابایت
            عوامل دوبله: علی رضایی
            نام پارسی برنامه: برنامه تست
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue("labels: نام های انگلیسی is نام اصلی", anyField(parsed, "نام اصلی", "Test Film"))
        assertTrue("labels: نام های فارسی is نام پارسی", anyField(parsed, "نام پارسی", "فیلم تست"))
        assertTrue("labels: نام پارسی برنامه is نام پارسی", anyField(parsed, "نام پارسی", "برنامه تست"))
        assertTrue("labels: محصول سال is سال تولید", anyField(parsed, "سال تولید", "2020"))
        assertTrue("labels: شبکه پخش دوبله is شبکه", anyField(parsed, "شبکه", "شبکه سه"))
        assertTrue(
            "labels: حجم هر قسمت دوبله is its own card",
            anyField(parsed, "حجم هر قسمت دوبله", "400--450 مگابایت")
        )
        assertTrue("labels: عوامل دوبله is عوامل دوبلاژ", anyField(parsed, "عوامل دوبلاژ", "علی رضایی"))
    }

    @Test
    fun slashBetweenLabelAndColon() {
        // "نام اصلی/" (serie 11275) — a slash may sit between the
        // label and the colon.
        val raw = """
            نام اصلی/: تست فیلم
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "slash: نام اصلی/ is a label",
            anyField(parsed, "نام اصلی", "تست فیلم")
        )
    }

    // ---- Batch 2: rating fixes (P7, 88 از 100, میانگین) ----

    @Test
    fun rating88Of100NotConverted() {
        // "امتیاز: 88 از 100" (serie 5265 Taboo) — the old code
        // matched "10" as a prefix of "100" and wrongly made it
        // "88/10" (88 out of 100 is not 88 out of 10).
        val raw = """
            نام پارسی: تست
            امتیاز: 88 از 100
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "88/100: the rating is not converted to 88/10",
            anyField(parsed, "امتیاز", "88 از 100")
        )
        assertFalse(
            "88/100: no bogus 88/10 card",
            fieldsOf(parsed, "امتیاز").any { it == "88/10" }
        )
    }

    @Test
    fun rating737Preserved() {
        // "امتیاز فیلم: 7.37/10" (movie 14269) — the doubled-digit
        // regex matched the "." before "37/10" and made it "3.7/10".
        val raw = """
            نام پارسی: تست
            امتیاز فیلم: 7.37/10
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "7.37: the rating survives intact",
            anyField(parsed, "امتیاز فیلم", "7.37/10")
        )
    }

    @Test
    fun ratingMeanSuffixKept() {
        // "امتیاز: 8.4 از 10 – میانگین رای 257,970 نفر" (movie
        // 3896) — the vote-count suffix started with a dash, so the
        // میانگین check missed it and the votes were lost.
        val raw = """
            نام پارسی: تست
            امتیاز: 8.4 از 10 – میانگین رای 257,970 نفر
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "میانگین: the vote-count suffix survives",
            anyField(parsed, "امتیاز", "8.4/10 میانگین رای 257,970 نفر")
        )
    }

    // ---- Batch 2: date merge, mid-word label, about fragment ----

    @Test
    fun dateMergeKeepsLonger() {
        // "تاریخ انتشار: 2020" + "تاریخ پخش: Dec 10, 2020" (serie
        // 10091) — one value contains the other, so the longer
        // wins instead of both showing.
        val raw = """
            نام پارسی: تست
            تاریخ انتشار: 2020
            تاریخ پخش: Dec 10, 2020
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals(
            "date merge: one تاریخ انتشار card holds the longer date",
            listOf("Dec 10, 2020"),
            fieldsOf(parsed, "تاریخ انتشار")
        )
    }

    @Test
    fun midWordLabelGuard() {
        // "نام اصلی: آخرالزمان: جنگ جهانی دوم" (serie 4815) —
        // "زمان:" inside "آخرالزمان" split the title (نام =
        // "…، آخرال", مدت زمان = "جنگ جهانی دوم").
        val raw = """
            نام اصلی: آخرالزمان: جنگ جهانی دوم
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "mid-word: the title survives intact",
            anyField(parsed, "نام اصلی", "آخرالزمان: جنگ جهانی دوم")
        )
        assertFalse(
            "mid-word: no bogus مدت زمان card",
            fieldsOf(parsed, "مدت زمان").isNotEmpty()
        )
    }

    @Test
    fun aboutFragmentNotGluedToVolume() {
        // "ترور" split off by the paren rule after a درباره label
        // (movie 18381 Assassination) glued onto حجم; the first
        // null segment after a درباره label is about-text.
        val raw = """
            نام پارسی: ترور
            حجم: 500 مگابایت
            درباره:
            ترور (Assassination) فیلمی درباره یک توطئه سیاسی در کره است که داستان آن در سال 1933 می گذرد.
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "about: the fragment is about-text",
            "ترور" in parsed.about
        )
        assertEquals(
            "about: حجم stays clean",
            listOf("500 مگابایت"),
            fieldsOf(parsed, "حجم")
        )
    }

    // ---- Batch 2: bare rating phrases, mixed-case IMDb label ----

    @Test
    fun bareRatingPhraseRoutesToRating() {
        // " دارای امتیاز 6.2/10 از IMDb |" (movie 3487) — a bare
        // rating statement glued onto نام اصلی; the rating becomes
        // its own امتیاز field.
        val raw = """
            نام اصلی: Underworld: Awakening
            دارای امتیاز 6.2/10 از IMDb |
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "bare rating: the rating is an امتیاز field",
            anyField(parsed, "امتیاز", "6.2/10")
        )
        assertEquals(
            "bare rating: نام اصلی stays clean",
            listOf("Underworld: Awakening"),
            fieldsOf(parsed, "نام اصلی")
        )
    }

    @Test
    fun bareRatingPhraseDuplicateDropped() {
        // "دارای امتیاز 8.0/10 از IMDB" (movie 7130) — the rating
        // is already in امتیاز فیلم, so the line is a duplicate
        // annotation, not a حجم continuation.
        val raw = """
            امتیاز فیلم: 8.0 / 10
            حجم: 793 + 917 مگابایت
            دارای امتیاز 8.0/10 از  IMDB
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals(
            "duplicate rating: حجم stays clean",
            listOf("793 + 917 مگابایت"),
            fieldsOf(parsed, "حجم")
        )
        assertTrue(
            "duplicate rating: امتیاز فیلم still holds the rating",
            anyField(parsed, "امتیاز فیلم", "8.0/10")
        )
    }

    @Test
    fun mixedCaseImdbLabel() {
        // "امتیاز IMDb: 4.7/10" (movie 7828) — the mixed-case IMDb
        // was not a label variant, so the line glued onto تاریخ
        // انتشار.
        val raw = """
            تاریخ انتشار: 27 January 2006
            امتیاز IMDb: 4.7/10
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "IMDb: mixed-case label routes to امتیاز",
            anyField(parsed, "امتیاز", "4.7/10")
        )
        assertEquals(
            "IMDb: تاریخ انتشار stays clean",
            listOf("27 January 2006"),
            fieldsOf(parsed, "تاریخ انتشار")
        )
    }

    @Test
    fun dubbingCreditLineNotSwallowed() {
        // "دوبله شده توسط گروه دوبلاژ آلفا مدیا" (movie 3561),
        // "دوبله شده در امور دوبلاژ سیما" (2989), "دوبله توسط
        // استودیوهای داخلی" (3060) — dubbing-credit lines, not
        // subtitle statements: the bare-subtitle regex swallowed
        // them and kept only the kind word "دوبله", losing the
        // studio names. The "توسز" typo (2830) is the same credit.
        val raw = """
            نام پارسی: تست
            دوبله شده توسط گروه دوبلاژ آلفا مدیا
            دوبله شده در امور دوبلاژ سیما
            دوبله توسط استودیوهای داخلی
            دوبله شده توسز موسسه داخلی
            دوبله دوم توسط شبکه Onyx
            دوبله اول توسط موسسه داخلی معتبر و حرفه ای کوالیما
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "credit: توسط line keeps the studio",
            anyField(parsed, "دوبله شده توسط", "گروه دوبلاژ آلفا مدیا")
        )
        assertTrue(
            "credit: در line canonicalises to توسط",
            anyField(parsed, "دوبله شده توسط", "امور دوبلاژ سیما")
        )
        assertTrue(
            "credit: bare توسط line canonicalises to توسط",
            anyField(parsed, "دوبله شده توسط", "استودیوهای داخلی")
        )
        assertTrue(
            "credit: توسز typo canonicalises to توسط",
            anyField(parsed, "دوبله شده توسط", "موسسه داخلی")
        )
        assertTrue(
            "credit: دوبله دوم توسط keeps the studio",
            anyField(parsed, "دوبله شده توسط", "شبکه Onyx")
        )
        assertTrue(
            "credit: دوبله اول توسط keeps the studio",
            anyField(parsed, "دوبله شده توسط", "موسسه داخلی معتبر و حرفه ای کوالیما")
        )
        assertFalse(
            "credit: no bare دوبله track claims the line",
            fieldsOf(parsed, "زیرنویس و دوبله").any { it == "دوبله" }
        )
    }

    @Test
    fun turkishSeriesNameLabel() {
        // "نام ترکی سریال : Ask Mantik Intikam" (serie 12202) —
        // the three-word label was not a def, so the Turkish title
        // was lost entirely (no نام card held it).
        val raw = """
            نام پارسی: عشق منطق انتقام
            نام ترکی سریال : Ask Mantik Intikam
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        // Round 45: a single-script generic نام card is renamed to
        // its proper field, so the Turkish (original) title lands
        // in نام اصلی, never a bare mixed نام card.
        assertTrue(
            "نام ترکی سریال: the Turkish title is the نام اصلی value",
            anyField(parsed, "نام اصلی", "Ask Mantik Intikam")
        )
    }

    @Test
    fun leadingCheckmarkAndDotStripped() {
        // "✔ دوبله شده توسط موسسه داخلی معتبر و حرفه ای" (movie
        // 2472) — the "✔" bullet hid the label from the colonless
        // scan, so the whole credit line glued onto جوایز; a bare
        // "✔" before a "✔ فیلم:" line glued onto ستارگان. A
        // leading "." (".دوبله فارسی …", movie 4421) did the same.
        val raw = """
            نام پارسی: تست
            ستارگان: A، B
            ✔ فیلم : مبارز 2011
            ✔ دوبله شده توسط موسسه داخلی
            .دوبله فارسی + زیرنویس چسبیده پارسی
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "checkmark: the credit line is a دوبله شده توسط card",
            anyField(parsed, "دوبله شده توسط", "موسسه داخلی")
        )
        assertFalse(
            "checkmark: no bare ✔ glues onto ستارگان",
            fieldsOf(parsed, "ستارگان").any { "✔" in it }
        )
        assertFalse(
            "checkmark: the credit line is not in جوایز",
            fieldsOf(parsed, "جوایز").any { "دوبله شده توسط" in it }
        )
        assertTrue(
            "dot: the subtitle line is a subtitle card",
            anyField(parsed, "زیرنویس و دوبله", "زیرنویس چسبیده پارسی")
        )
    }

    @Test
    fun bareDubSubtitleColonlessLongLine() {
        // "دوبله فارسی فیلم افسانه زورو + زیرنویس چسبیده پارسی"
        // (movie 4402) and "زیرنویس چسبیده پارسی + دوبله فارسی
        // فیلم اسب جنگی" (4641) — the subtitle part was dropped:
        // BARE_SUBTITLE only takes lines <= 40 chars after the
        // kind word, and the colonless alternation had no bare
        // "دوبله"/"زیرنویس". The title fragment is already a نام
        // card, so only the track survives.
        val raw = """
            نام فارسی: افسانه زورو
            دوبله فارسی فیلم افسانه زورو + زیرنویس چسبیده پارسی
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "subtitle+title: the زیرنویس track survives",
            anyField(parsed, "زیرنویس و دوبله", "زیرنویس چسبیده پارسی")
        )
        val raw2 = """
            نام فارسی: اسب جنگی
            زیرنویس چسبیده پارسی + دوبله فارسی فیلم اسب جنگی
        """.trimIndent()
        val parsed2 = parseDescriptionSections(raw2)
        assertTrue(
            "subtitle+title: the kind-less چسبیده part keeps its kind",
            anyField(parsed2, "زیرنویس و دوبله", "زیرنویس چسبیده پارسی")
        )
        assertTrue(
            "subtitle+title: the دوبله track survives too",
            anyField(parsed2, "زیرنویس و دوبله", "دوبله پارسی")
        )
    }

    @Test
    fun bareNetworkLine() {
        // "پخش از NETFLIX" (movie 15021), "پخش از سرویس آمازون
        // پرایم" (12509), "پخش از نتفلیکس NETFLIX" (serie 11191)
        // — a bare network line glued onto whatever card came
        // before it (زبان / فرمت / حجم). It is a شبکه line.
        val raw = """
            نام پارسی: تست
            پخش از NETFLIX
            پخش از سرویس آمازون پرایم
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "network: NETFLIX is a شبکه value",
            anyField(parsed, "شبکه", "NETFLIX")
        )
        assertTrue(
            "network: the سرویس prefix is stripped",
            anyField(parsed, "شبکه", "آمازون پرایم")
        )
    }

    @Test
    fun gluedNumericLabel() {
        // "سال انتشار1991" and "مدت زمان130 دقیقه" (movie 8886),
        // "سال انتشار1985" (serie 9397) — the value glued to the
        // label with no space or colon, so the line glued onto the
        // previous card (ژانر / محصول کشور / شبکه). Only numeric
        // labels split on a digit boundary — a title glued to a
        // year ("نام فیلم2016") is a title, not a field.
        val raw = """
            نام پارسی: تست
            سال انتشار1991
            مدت زمان130 دقیقه
            نام فیلم2016
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "glued: سال انتشار splits on the digit boundary",
            anyField(parsed, "سال انتشار", "1991")
        )
        assertTrue(
            "glued: مدت زمان splits on the digit boundary",
            anyField(parsed, "مدت زمان", "130 دقیقه")
        )
        assertFalse(
            "glued: a title glued to a year is not a field",
            fieldsOf(parsed, "نام فیلم").any { it == "2016" }
        )
    }

    @Test
    fun zwnjBeforeColon() {
        // "تعداد قسمت‌: 6 اپیزود" (serie 16609) — a ZWNJ between
        // the label and the colon hid the label from the label
        // regex, so the line glued onto رده سنی.
        val raw = "نام پارسی: تست\nتعداد قسمت‌: 6 اپیزود"
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "ZWNJ: تعداد قسمت‌: is a تعداد قسمت ها card",
            anyField(parsed, "تعداد قسمت ها", "6 اپیزود")
        )
    }

    @Test
    fun subtitleOriginalLanguagePart() {
        // "زیرنویس چسبیده پارسی +زبان اصلی+ دوبله پارسی" (movie
        // 2869 Titanic) — the "زبان اصلی" part inside a subtitle
        // value was dropped; it names the original language.
        val raw = """
            نام پارسی: تست
            زیرنویس چسبیده پارسی +زبان اصلی+ دوبله پارسی
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "subtitle زبان اصلی: the language is a زبان value",
            anyField(parsed, "زبان", "زبان اصلی")
        )
        assertTrue(
            "subtitle زبان اصلی: both tracks survive",
            anyField(parsed, "زیرنویس و دوبله", "دوبله پارسی")
        )
    }

    @Test
    fun episodeSizeClaimed() {
        // "قسمت 24 (421 مگابایت)" (serie 9411) — the episode-size
        // line was dropped on the claim that the episode's own link
        // list carries the size; when the حجم card does not already
        // hold it, the size is lost.
        val raw = """
            نام پارسی: تست
            حجم: 259 مگابایت
            قسمت 24 (421 مگابایت)
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "episode size: 421 مگابایت is claimed into حجم",
            anyField(parsed, "حجم", "421 مگابایت")
        )
        val raw2 = """
            نام پارسی: تست
            حجم: 421 مگابایت
            قسمت 24 (421 مگابایت)
        """.trimIndent()
        val parsed2 = parseDescriptionSections(raw2)
        assertEquals(
            "episode size: an already-held size is not duplicated",
            1,
            fieldsOf(parsed2, "حجم").sumOf { it.split("421 مگابایت").size - 1 }
        )
    }

    @Test
    fun bareCountryLine() {
        // "ایالات متحده آمریکا" (movie 4313) and "آمریکا" (movie
        // 3994) on their own line — the country, not a continuation
        // of the previous card.
        val raw = """
            نام پارسی: تست
            ایالات متحده آمریکا
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "country: ایالات متحده آمریکا is a محصول کشور value",
            anyField(parsed, "محصول کشور", "ایالات متحده آمریکا")
        )
        val raw2 = """
            نام پارسی: تست
            آمریکا
        """.trimIndent()
        val parsed2 = parseDescriptionSections(raw2)
        assertTrue(
            "country: آمریکا is a محصول کشور value",
            anyField(parsed2, "محصول کشور", "آمریکا")
        )
    }

    @Test
    fun plotUnmatchedParenBecomesSpace() {
        // "کالدر)غول" (movie 10961) — an unmatched ")" between two
        // letters is a provider typo for a space; balanceParens
        // deleted it and glued the words ("کالدرغول").
        val raw = """
            نام پارسی: تست
            خلاصه: سر رابرت کینگ کالدر)غول نفتی است
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "paren: کالدر and غول stay separate words in the plot",
            parsed.plot.contains("کالدر غول")
        )
    }

    @Test
    fun volumeSubstringSizeNotDropped() {
        // Serie 33890 (round 40): the 480 size "50 مگابایت" was
        // dropped by the حجم merge because it is a substring of
        // "150 مگابایت" — a different size, not a duplicate.
        val raw = """
            کیفیت 720----1080---480
            حجم: کیفیت 720 ( 90 مگابایت )
            کیفیت 1080 (150 مگابایت )
            کیفیت 480 ( 50 مگابایت )
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        val volume = fieldsOf(parsed, "حجم").joinToString(" ")
        assertTrue(
            "volume: the 1080 size 150 مگابایت is kept",
            volume.contains("150 مگابایت")
        )
        assertTrue(
            "volume: the 480 size 50 مگابایت is kept (not a substring duplicate of 150)",
            volume.contains("50 مگابایت")
        )
    }

    @Test
    fun qualityBare720NotSwallowedBy720x265() {
        // Serie 17480: a bare "720" tier was dropped by the کیفیت
        // merge because it is a substring of "720x265" — a
        // different quality tier, not a duplicate.
        // Round 43: the کیفیت card stores the extracted tokens
        // ("480 720 x265 ----- 720"), not the raw text, so the
        // assertion is on the display pills
        // (parseQualityDisplayTokens) — the form the user sees —
        // not on the stored string.
        val raw = """
            کیفیت: 480----720x265
            کیفیت 720 ( 449 مگابایت )
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        val qualityTokens = parseQualityDisplayTokens(
            fieldsOf(parsed, "کیفیت").joinToString(" ")
        )
        assertTrue(
            "quality: the bare 720 tier survives alongside 720x265",
            "720" in qualityTokens
        )
        assertTrue(
            "quality: 720x265 is still there",
            "720 x265" in qualityTokens
        )
    }
}
