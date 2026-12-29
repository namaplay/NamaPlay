package com.namaplay.app.components

import com.namaplay.app.data.repository.parseQualityDisplayTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 43 fix regressions — one test per problem class, synthetic
 * descriptions shaped exactly like the live provider lines the
 * round-42 census left residual (item ids in the comments are the
 * live items; the descriptions are minimal reproductions, not copies
 * of full live text).
 *
 * - Diacritic Latin names shredded by ASCII-only regexes (11358,
 *   8524).
 * - "X یا Y" alt-title line dropped (8524).
 * - Dub-title fragments dropped (4750, 3850, 3994, 4008) and
 *   quoted dub titles dropped (2480, 3874).
 * - Download line glued onto a rating and deleted (1102).
 * - Rank-prose remainder glued onto the رتبه card (11543).
 * - کیفیت prose stored as the value (8691, 11358), بلوری as a note
 *   (13399), کیفیت merge duplicating tokens (9549, 824).
 * - حجم unbalanced parens from glued values (9443).
 * - Status sentence in a مدت-family label (11358).
 * - Plot prose glued onto مدت (3994).
 * - About block broken by a one-shot flag (6068).
 * - امتیاز-glue data loss (6068, 1102, 824).
 * - "دوبله 45 دقیقه" dropped (9549).
 * - Subtitle فصل phrases dropped (5827).
 * - Colonless "درباره" heading glued onto نام (12398).
 * - Transliterated brand line dropped (16675).
 * - Quality prefix before an empty کیفیت segment (824).
 * - LINK_META ordinals beyond پنجم leaked into the plot (13399).
 */
class ParserNameTitleFixTest {

    private fun fieldsOf(parsed: ParsedDescription, label: String): List<String> =
        parsed.fields.filter { it.label == label }.map { it.value }

    private fun anyField(parsed: ParsedDescription, label: String, contains: String): Boolean =
        fieldsOf(parsed, label).any { contains in it }

    // ---- Diacritics: Latin names with accents must survive ----

    @Test
    fun diacriticLatinAuthorNameNotShredded() {
        // Camdaki Kiz (11358): "اقتباس شده از کتاب Camdaki Kiz اثر
        // Gülseren Budayıcıoğlu" — the old ASCII-only split turned
        // the author into "Gü ıcıoğlu" / "lseren Buday".
        val raw = """
            نام سریال: Camdaki Kiz
            نام پارسی: دختری در شیشه اقتباس شده از کتاب Camdaki Kiz اثر Gülseren Budayıcıoğlu
            امتیاز سریال: 5.6/10
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "diacritics: نام اصلی holds the full author name",
            anyField(parsed, "نام اصلی", "Gülseren Budayıcıoğlu") ||
                anyField(parsed, "نام اصلی سریال", "Gülseren Budayıcıoğlu")
        )
        assertFalse(
            "diacritics: no shredded fragment survives",
            // The old shreds were "Gü ıcıoğlu" (a space after Gü)
            // and a نام اصلی ending in "Buday" — both are absent
            // from the correct "Gülseren Budayıcıoğlu".
            parsed.fields.any { "Gü " in it.value || it.value.trimEnd().endsWith("Buday") }
        )
        assertTrue(
            "diacritics: نام پارسی keeps the Persian part",
            anyField(parsed, "نام پارسی", "دختری در شیشه اقتباس شده از کتاب اثر")
        )
    }

    @Test
    fun altTitleOrLineKeepsBothNames() {
        // Magnificent Century (8524): "Magnificent Century یا
        // Muhteşem Yüzyıl" — both sides are titles, with diacritics.
        val raw = """
            نام پارسی: حریم سلطان
            Magnificent Century یا Muhteşem Yüzyıl
            امتیاز سریال: 7.4/10
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "or-branch: نام holds the Latin title",
            anyField(parsed, "نام", "Magnificent Century")
        )
        assertTrue(
            "or-branch: نام holds the Turkish title with diacritics",
            anyField(parsed, "نام", "Muhteşem Yüzyıl")
        )
    }

    // ---- Dub-title fragments ----

    @Test
    fun dubTitleFragmentKeptAsPersianName() {
        // Life (4750): "دوبله فارسی مستند زندگی" — the title word
        // "زندگی" was dropped by normalizeSubtitlePart.
        val raw = """
            نام اصلی: Life
            دوبله فارسی مستند زندگی
            امتیاز: 7.8/10
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "dub-fragment: نام پارسی holds زندگی",
            anyField(parsed, "نام پارسی", "زندگی")
        )
    }

    @Test
    fun dubTitleFragmentSeriesKept() {
        // Fearless (3850): "دوبله فارسی سریال بیباک".
        val raw = """
            نام اصلی سریال: Fearless
            دوبله فارسی سریال بیباک
            امتیاز سریال: 8.1/10
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "dub-fragment: نام پارسی holds بیباک",
            anyField(parsed, "نام پارسی", "بیباک")
        )
    }

    @Test
    fun dubVersionQuotedTitleKept() {
        // Creed (2480): "نسخه دوبله پارسی “مُبارز”" — the quoted
        // title was dropped with the dub-version marker.
        val raw = """
            نام اصلی: Creed
            نسخه دوبله پارسی “مُبارز”
            امتیاز: 7.2/10
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "dub-version: نام پارسی holds مُبارز",
            anyField(parsed, "نام پارسی", "مُبارز")
        )
    }

    @Test
    fun dubVersionQuotedTitleKeptNoor() {
        // Hope (3874): "نسخه دوبله پارسی “نور اُمید”".
        val raw = """
            نام اصلی: Hope
            نسخه دوبله پارسی “نور اُمید”
            امتیاز: 8.0/10
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "dub-version: نام پارسی holds نور اُمید",
            anyField(parsed, "نام پارسی", "نور اُمید")
        )
    }

    // ---- Download line harvest ----

    @Test
    fun downloadLineHarvestsSubtitle() {
        // City of God (1102): "دانلود رايگان فيلم City of God 2002
        // با زيرنويس فارسی چسبيده" — the subtitle clause was glued
        // onto the (امتیاز: 5 از 11 کاربر) field and deleted by the
        // rating truncation.
        val raw = """
            نام: City of God 2002
            امتیاز: 8.7/10
            (امتیاز: 5 از 11 کاربر)
            دانلود رايگان فيلم City of God 2002 با زيرنويس فارسی چسبيده
            خلاصه داستان:
            داستان دو پسر در محله فقیرنشین ریو است که مسیر زندگی شان از هم جدا می شود.
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "download-harvest: زیرنویس و دوبله holds the subtitle",
            anyField(parsed, "زیرنویس و دوبله", "زیرنویس چسبیده پارسی")
        )
        assertTrue("download-harvest: plot survives", parsed.plot.isNotBlank())
    }

    // ---- Rank-prose remainder ----

    @Test
    fun rankProseRemainderGoesToAbout() {
        // Endeavour (11543): the rank clause "در رده ۱۹۷ بایستد"
        // was extracted, but the rest of the sentence glued onto
        // the رتبه card.
        val raw = """
            نام سریال: Endeavour
            امتیاز سریال: 8.6/10
            خلاصه سریال:
            داستان این سریال که در دهه 1960 میلادی روایت می شود ماجرای شروع زندگی حرفه ای اندرو مورس را به تصویر می کشد.
            درباره سریال:
            سریال اندرو موفق شده است تا از سایت آی ام دی بی امتیاز ۸.۶ را دریافت کند و در لیست برترین سریال های آی ام دی بی در رده ۱۹۷ بایستد.
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "rank: رتبه holds only the rank",
            fieldsOf(parsed, "رتبه").any { it.trim() == "رتبه 197" }
        )
        assertTrue(
            "rank: the remainder is in the about card",
            "سریال اندرو موفق شده است" in parsed.about
        )
        assertFalse(
            "rank: no رتبه card holds prose",
            fieldsOf(parsed, "رتبه").any { "اندرو" in it }
        )
    }

    // ---- کیفیت tokens, بلوری, merge dedupe ----

    @Test
    fun qualityProseNotStoredAsValue() {
        // Iron Giant (8691): "کیفیت 480 این فیلم دارای فرمت ام پی
        // فور است و با 30 ثانیه لود پخش می شود ----- 480---720" —
        // the prose was stored as the کیفیت value.
        val raw = """
            نام پارسی: غول آهنی
            کیفیت 480 این فیلم دارای فرمت ام پی فور است و با 30 ثانیه لود پخش می شود ----- 480---720
            لینک اول از سمت راست: کیفیت 720
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue("quality-prose: کیفیت card exists", fieldsOf(parsed, "کیفیت").isNotEmpty())
        val tokens = parseQualityDisplayTokens(fieldsOf(parsed, "کیفیت").first())
        assertTrue("quality-prose: 480 pill exists", tokens.any { "480" in it })
        assertTrue("quality-prose: 720 pill exists", tokens.any { "720" in it })
        assertFalse(
            "quality-prose: no کیفیت value holds prose",
            fieldsOf(parsed, "کیفیت").any { "این فیلم" in it }
        )
        assertTrue(
            "quality-prose: فرمت holds mp4",
            anyField(parsed, "فرمت", "mp4")
        )
    }

    @Test
    fun blurayProseGoesToFormatNotNote() {
        // Chaplin (13399): "کیفیت: بلوری 720p" — "بلوری" became a
        // یادداشت instead of the فرمت card.
        val raw = """
            نام پارسی: چاپلین
            کیفیت: بلوری 720p
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "bluray: کیفیت holds 720p",
            fieldsOf(parsed, "کیفیت").any { "720p" in it }
        )
        assertTrue(
            "bluray: فرمت holds بلوری",
            anyField(parsed, "فرمت", "بلوری")
        )
        assertFalse(
            "bluray: no یادداشت holds بلوری",
            fieldsOf(parsed, "یادداشت").any { "بلوری" in it }
        )
    }

    @Test
    fun qualityMergeDedupesTokens() {
        // A کیفیت line merged with a second کیفیت line must not
        // duplicate tokens ("720-480 720" / "480 ----- 480---720").
        val raw = """
            نام پارسی: تست
            کیفیت: 720-480
            کیفیت: 720
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        val values = fieldsOf(parsed, "کیفیت")
        assertTrue("merge-dedupe: کیفیت card exists", values.isNotEmpty())
        val joined = values.joinToString(" ")
        assertTrue("merge-dedupe: 720 shown once per card", joined.split("720").size <= 2)
        assertTrue("merge-dedupe: 480 shown", "480" in joined)
    }

    // ---- حجم parens ----

    @Test
    fun volumeUnbalancedParensBalanced() {
        // Kurulus Osman (9443): "حجم: 331---674 مگابایت قسمت
        // اول)874 مگابایت) + 535 مگابایت--1.6 گیگابایت" — the
        // provider's unbalanced ")" survived in the حجم value.
        val raw = """
            نام پارسی: قیام عثمان
            حجم: 331---674 مگابایت قسمت اول)874 مگابایت) + 535 مگابایت--1.6 گیگابایت
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue("volume-parens: حجم card exists", fieldsOf(parsed, "حجم").isNotEmpty())
        assertFalse(
            "volume-parens: no stray paren in the حجم value",
            fieldsOf(parsed, "حجم").any { ")" in it || "(" in it }
        )
        assertTrue(
            "volume-parens: sizes survive",
            anyField(parsed, "حجم", "874 مگابایت")
        )
    }

    // ---- مدت redirect, sentence markers, persistent about ----

    @Test
    fun statusSentenceRedirectedFromDuration() {
        // Camdaki Kiz (11358): "زمان پخش : پایان فصل سوم" — a status
        // sentence in a مدت-family label belongs in وضعیت سریال.
        val raw = """
            نام سریال: Camdaki Kiz
            زمان پخش: پایان فصل سوم
            امتیاز سریال: 5.6/10
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "status-redirect: وضعیت سریال holds پایان فصل سوم",
            anyField(parsed, "وضعیت سریال", "پایان فصل سوم")
        )
        assertTrue(
            "status-redirect: no مدت-family card holds the status",
            parsed.fields.none { it.label.startsWith("مدت") || it.label.startsWith("زمان") }
        )
    }

    @Test
    fun plotProseNotGluedOntoDuration() {
        // Never Back Down: No Surrender (3994): the plot prose
        // ("... برای پیروزی باز میگردد…") was glued onto the مدت
        // card because hasSentenceMarkers missed "میگردد".
        val raw = """
            نام: Never Back Down: No Surrender
            مدت: 101 دقیقه
            کیس واکر قهرمان سابق UFC که در قسمت قبل، از سری مسابقات کناره گیری کرده بود، برای پیروزی باز میگردد…
            کارگردان: Michael Jai White
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "sentence-markers: مدت holds only the duration",
            fieldsOf(parsed, "مدت").any { it.trim() == "101 دقیقه" }
        )
        assertTrue(
            "sentence-markers: plot holds the prose",
            "کیس واکر" in parsed.plot
        )
        assertFalse(
            "sentence-markers: no مدت card holds plot prose",
            fieldsOf(parsed, "مدت").any { "کیس واکر" in it }
        )
    }

    @Test
    fun consecutiveAboutLinesStayInAbout() {
        // My Brother (6068): the about block's Latin awards line +
        // tail were lost because the about flag was one-shot — the
        // second about-routed null segment fell through to the glue
        // arm and onto the امتیاز card, where the rating truncation
        // deleted it.
        val raw = """
            نام پارسی: بخاطر برادرم
            امتیاز: 7.4 از 10
            خلاصه داستان:
            “دو-شیک” فردی کلاهبردار است که پس از 15 سال زندان، آزادی مشروط دریافت میکند.
            درباره فیلم:
            بخاطر برادرم یک فیلم کره ای به کارگردانی کوان سو کیونگ است که در ژانر کمدی ساخته شده است. در این فیلم بازیگرانی چون دو کیونگ-سو به ایفای نقش پرداخته اند. این فیلم در جشنواره های
            Baek Sang Art Awards و Blue Dragon Awards و Korean Film Actor’s Association
            موفق به دریافت جایزه شده است.
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "persistent-about: about holds the Latin awards line",
            "Baek Sang Art Awards" in parsed.about
        )
        assertTrue(
            "persistent-about: about holds the tail",
            "موفق به دریافت جایزه شده است" in parsed.about
        )
        assertTrue(
            "persistent-about: plot holds the خلاصه prose",
            "دو-شیک" in parsed.plot
        )
    }

    @Test
    fun ratingGlueGuardKeepsProse() {
        // A prose null segment glued onto an امتیاز card must not be
        // deleted by the rating truncation — it goes to plot/about.
        val raw = """
            نام پارسی: تست
            امتیاز: 7.4/10
            خلاصه داستان:
            داستان یک قهرمان است که برای نجات شهر خود می جنگد و در پایان پیروز می شود.
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals("rating-glue: امتیاز holds only the rating", "7.4/10", fieldsOf(parsed, "امتیاز").firstOrNull())
        assertTrue("rating-glue: plot survives", "قهرمان" in parsed.plot)
    }

    // ---- دوبله duration, subtitle فصل phrases ----

    @Test
    fun dubDurationGoesToDuration() {
        // (9549): "دوبله 45 دقیقه" — the duration was dropped by
        // normalizeSubtitlePart (only the kind word survived).
        val raw = """
            نام پارسی: تست
            دوبله 45 دقیقه
            کیفیت: 720-480
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "dub-duration: مدت زمان holds دوبله 45 دقیقه",
            anyField(parsed, "مدت زمان", "دوبله 45 دقیقه")
        )
        assertFalse(
            "dub-duration: no bare دوبله in the subtitle card",
            fieldsOf(parsed, "زیرنویس و دوبله").any { it.trim() == "دوبله" }
        )
    }

    @Test
    fun subtitleSeasonPhrasesKept() {
        // 24 (5827): "زبان: پنج فصل اول دوبله و 3 فصل اخر زیرنویس
        // چسبیده پارسی" — the فصل phrases were dropped and "اخر"
        // stayed misspelled.
        val raw = """
            نام سریال: 24
            زبان: پنج فصل اول دوبله و 3 فصل اخر زیرنویس چسبیده پارسی
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        val sub = fieldsOf(parsed, "زیرنویس و دوبله").joinToString(" ")
        assertTrue("season-phrases: پنج فصل اول دوبله kept", "پنج فصل اول دوبله" in sub)
        assertTrue("season-phrases: 3 فصل آخر زیرنویس kept", "3 فصل آخر زیرنویس چسبیده پارسی" in sub)
        assertFalse("season-phrases: اخر fixed to آخر", "اخر" in sub)
    }

    // ---- درباره heading, brand, quality prefix, link ordinals ----

    @Test
    fun colonlessAboutHeadingStartsAbout() {
        // The Forever Purge (12398): "درباره پاکسازی ابدی" (no
        // colon) glued onto نام; the prose that followed went to
        // the plot instead of the about card.
        val raw = """
            نام اصلی فیلم: The Forever Purge
            نام پارسی: پاکسازی ابدی
            کیفیت: 480---720
            درباره پاکسازی ابدی
            فیلم سینمایی جذاب و دیدنی ، فیلمی اکشن که در سال 2021 به کارگردانی اوراردو گوت در کشور امریکا به زبان انگلیسی ساخته و تولید شده و قرار هست در تاریخ July 2 سال 2021 به صورت رسمی اکران و منتشر بشه.
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "about-heading: about holds the prose",
            "فیلم سینمایی جذاب و دیدنی" in parsed.about
        )
        assertFalse(
            "about-heading: no نام card holds درباره",
            parsed.fields.filter { it.label.startsWith("نام") }.any { "درباره" in it.value }
        )
    }

    @Test
    fun transliteratedBrandGoesToStudio() {
        // Batman (16675): a bare "دی سی" line — the transliterated
        // DC brand — was dropped entirely.
        val raw = """
            نام پارسی: بتمن و سوپرمن نبرد پسران شگفت انگیز
            دی سی
            امتیاز: 7.5/10
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "brand: شرکت تولید holds دی سی",
            anyField(parsed, "شرکت تولید", "دی سی")
        )
    }

    @Test
    fun qualityPrefixBeforeEmptyQuality() {
        // Dolls (824): "480-- کیفیت »کیفیت 720" — the "480--" prefix
        // became a null segment, glued onto امتیاز and was deleted.
        val raw = """
            نام: Dolls 2019
            امتیاز: 3.8/10
            480-- کیفیت »کیفیت 720
            مدت زمان: 85 دقیقه
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        val tokens = fieldsOf(parsed, "کیفیت").flatMap { parseQualityDisplayTokens(it) }
        assertTrue("quality-prefix: 480 pill exists", tokens.any { "480" in it })
        assertTrue("quality-prefix: 720 pill exists", tokens.any { "720" in it })
        assertFalse(
            "quality-prefix: nothing glued onto نام",
            fieldsOf(parsed, "نام").any { "480" in it }
        )
    }

    @Test
    fun bareSizeInQualityGoesToVolume() {
        // Her Yerde Sen (7698): "کیفیت 480 زیرنویس 587------740
        // مگابایت" — the bare size range inside a کیفیت value was
        // dropped (the size matcher drops same-token collisions:
        // the 480 pill already claimed another range), and the old
        // raw کیفیت value had spuriously accounted for it.
        val raw = """
            نام سریال: Her Yerde Sen
            حجم: کیفیت 480 دوبله: 178------232 مگابایت
            کیفیت 480 زیرنویس 587------740 مگابایت
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "bare-size: حجم holds 587",
            anyField(parsed, "حجم", "587")
        )
        assertTrue(
            "bare-size: حجم holds 740",
            anyField(parsed, "حجم", "740")
        )
        assertTrue(
            "bare-size: the other range survives too",
            anyField(parsed, "حجم", "178")
        )
    }

    @Test
    fun bareSizeInVolumeQualityLineGoesToVolume() {
        // Hercai (7517): "حجم:کیفیت 480 دوبله 187---200 مگابایت" —
        // the splitter puts the size under کیفیت, so the حجم card
        // never saw it.
        val raw = """
            نام سریال: Hercai
            کیفیت فیلم: 480 دوبله ---720 زیرنویس
            حجم:کیفیت 480 دوبله 187---200 مگابایت
            کیفیت 480 دوبله 2 ساعتی (821 مگابایت-----1.5 گیگابایت)
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "bare-size-volume: حجم holds 187",
            anyField(parsed, "حجم", "187")
        )
        assertTrue(
            "bare-size-volume: حجم holds 200",
            anyField(parsed, "حجم", "200")
        )
        assertTrue(
            "bare-size-volume: the parenthesised size survives too",
            anyField(parsed, "حجم", "821")
        )
    }

    @Test
    fun castAndConjunctionSplitsNameLists() {
        // 24 (5827): "ستارگان: Kiefer Sutherland, Mary Lynn Rajskub
        // and Carlos Bernard" — the "and" paired with the surname
        // before it ("Rajskub and").
        val raw = """
            نام سریال: 24
            ستارگان: Kiefer Sutherland, Mary Lynn Rajskub and Carlos Bernard
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "cast-and: ستارگان holds Mary Lynn Rajskub whole",
            anyField(parsed, "ستارگان", "Mary Lynn Rajskub")
        )
        assertFalse(
            "cast-and: no 'Rajskub and' fragment",
            fieldsOf(parsed, "ستارگان").any { "Rajskub and" in it }
        )
        assertTrue(
            "cast-and: ستارگان holds Carlos Bernard",
            anyField(parsed, "ستارگان", "Carlos Bernard")
        )
    }

    @Test
    fun embeddedStarsLabelBecomesCastCard() {
        // The Forever Purge (12398): "نویسندگان: James DeMonaco,
        // James DeMonaco (characters) Stars:Josh Lucas, Ana de la
        // Reguera, Cassidy Freeman" — the embedded English "Stars:"
        // label left the cast list inside the نویسنده value.
        val raw = """
            نام اصلی فیلم: The Forever Purge
            نویسندگان: James DeMonaco, James DeMonaco (characters) Stars:Josh Lucas, Ana de la Reguera, Cassidy Freeman
            ستارگان: Josh Lucas, Ana de la Reguera, Cassidy Freeman
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertFalse(
            "stars-label: no نویسنده value holds Stars:",
            fieldsOf(parsed, "نویسندگان").any { "Stars" in it }
        )
        assertTrue(
            "stars-label: نویسنده holds only the writers",
            fieldsOf(parsed, "نویسندگان").any { "James DeMonaco" in it }
        )
        assertTrue(
            "stars-label: ستارگان holds the cast",
            anyField(parsed, "ستارگان", "Josh Lucas")
        )
    }

    @Test
    fun linkMetaOrdinalsBeyondFifthDropped() {
        // Chaplin (13399): 16 link lines ("لینک اول:" … "لینک
        // شانزدهم:") — LINK_META_REGEX only covered اول–پنجم, so
        // "لینک ششم:" and later leaked into the plot.
        val raw = """
            نام پارسی: چاپلین
            توضیحات:
            فیلم زندگی چارلی چاپلین را روایت می کند و داستان او از کودکی تا شهرت را نشان می دهد.
            لینک اول:
            خلاصه داستان:
            داستان فیلم درباره زندگی چارلی چاپلین است که از فقر به شهرت رسید.
            لینک ششم:
            لینک شانزدهم:
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertFalse(
            "link-ordinals: no link line in the plot",
            "لینک ششم" in parsed.plot || "لینک شانزدهم" in parsed.plot
        )
        assertTrue("link-ordinals: plot holds the story", "چارلی چاپلین" in parsed.plot)
    }

    // ---- Duration side-fragments (Worker C's 7 genuine losses) ----
    // A non-duration fragment glued onto a مدت value (the segmenter
    // takes everything up to the next recognised label as the value)
    // was dropped by the duration normalisation. Each fragment is
    // now routed to its own card instead.

    @Test
    fun durationAwardsFragmentGoesToAwards() {
        // The Punisher (2230): the bare awards line "نامزد 1
        // Primetime Emmy" glued onto the مدت value.
        val raw = """
            نام اصلی سریال: The Punisher
            مدت زمان: 53 دقیقه نامزد 1 Primetime Emmy
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals("awards-fragment: مدت is clean", listOf("53 دقیقه"), fieldsOf(parsed, "مدت زمان"))
        assertTrue(
            "awards-fragment: جوایز holds the Emmy nomination",
            anyField(parsed, "جوایز", "Primetime Emmy")
        )
    }

    @Test
    fun durationAwardsLineWithCheckmarkGoesToAwards() {
        // Gomorrah (2671): "✔ برنده 9 جايزه و نامزد 2 جايزه ديگر"
        // (Arabic yeh, checkmark chrome) glued onto the مدت value.
        val raw = """
            نام اصلی: Gomorrah
            مدت زمان: 55 دقیقه ✔ برنده 9 جايزه و نامزد 2 جايزه ديگر
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals("awards-checkmark: مدت is clean", listOf("55 دقیقه"), fieldsOf(parsed, "مدت زمان"))
        assertTrue(
            "awards-checkmark: جوایز holds the wins",
            anyField(parsed, "جوایز", "برنده 9 جایزه")
        )
        assertFalse(
            "awards-checkmark: no Arabic yeh survives in جوایز",
            fieldsOf(parsed, "جوایز").any { "جايزه" in it }
        )
    }

    @Test
    fun durationTypoDateYearGoesToReleaseDate() {
        // Reign of Fire (2640): the typo label "اتشار: 2002" glued
        // onto the مدت value.
        val raw = """
            نام پارسی: سلطنت آتش
            مدت زمان: 102 دقیقه اتشار: 2002
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals("year-typo: مدت is clean", listOf("102 دقیقه"), fieldsOf(parsed, "مدت زمان"))
        assertTrue(
            "year-typo: تاریخ انتشار holds 2002",
            anyField(parsed, "تاریخ انتشار", "2002")
        )
    }

    @Test
    fun durationTypoDateLabelYearGoesToReleaseDate() {
        // Edge of Tomorrow (2742): "تاریخ اننتشار: 2014" glued
        // onto the مدت value.
        val raw = """
            نام پارسی: لبه ی فردا
            مدت زمان: 113 دقیقه تاریخ اننتشار: 2014
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals("year-typo-label: مدت is clean", listOf("113 دقیقه"), fieldsOf(parsed, "مدت زمان"))
        assertTrue(
            "year-typo-label: تاریخ انتشار holds 2014",
            anyField(parsed, "تاریخ انتشار", "2014")
        )
    }

    @Test
    fun durationQualityInParensGoesToQuality() {
        // Sacred Games (5095): "کیفیت پخش: (720)" glued onto the
        // مدت value ("پخش" is a duration label word, so the
        // segmenter put the quality under مدت).
        val raw = """
            نام: بازی های مقدس
            مدت زمان: 43 دقیقه کیفیت پخش: (720)
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals("quality-parens: مدت is clean", listOf("43 دقیقه"), fieldsOf(parsed, "مدت زمان"))
        assertTrue(
            "quality-parens: کیفیت holds 720",
            anyField(parsed, "کیفیت", "720")
        )
        assertFalse(
            "quality-parens: no مدت card shows the quality",
            fieldsOf(parsed, "مدت زمان").any { "720" in it }
        )
    }

    @Test
    fun durationBrandFragmentGoesToCompany() {
        // Batman v Superman (2734): "دی سی" glued onto the مدت
        // value (the bare-line case is already covered by the
        // TRANSLITERATED_BRANDS rule).
        val raw = """
            نام پارسی: بتمن علیه سوپرمن
            مدت زمان: 151 دقیقه دی سی
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals("brand-fragment: مدت is clean", listOf("151 دقیقه"), fieldsOf(parsed, "مدت زمان"))
        assertTrue(
            "brand-fragment: شرکت تولید holds دی سی",
            anyField(parsed, "شرکت تولید", "دی سی")
        )
    }

    @Test
    fun durationProseFragmentGoesToPlot() {
        // The Trial of the Chicago 7 (9125): the prose tail "می
        // شوند" (from "پخش می شوند") glued onto the مدت value.
        val raw = """
            نام پارسی فیلم: محاکمه 7 شیکاگویی
            مدت زمان: می شوند؛ 129 دقیقه
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals("prose-fragment: مدت is clean", listOf("129 دقیقه"), fieldsOf(parsed, "مدت زمان"))
        assertTrue(
            "prose-fragment: the verb phrase survives in the plot",
            "می شوند" in parsed.plot
        )
    }

    @Test
    fun durationJunkTailStaysDropped() {
        // Guard: a junk tail ("103 دقیقه اره") is not content —
        // it stays dropped and must not pollute the plot.
        val raw = """
            نام پارسی: تست
            مدت زمان: 103 دقیقه اره
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals("junk-tail: مدت is clean", listOf("103 دقیقه"), fieldsOf(parsed, "مدت زمان"))
        assertFalse("junk-tail: no 'اره' in the plot", "اره" in parsed.plot)
    }

    @Test
    fun durationDuplicateDurationFirstWins() {
        // Princess Mononoke (3896): "134 دقیقه؛ ۱۳۳ دقیقه" — the
        // first fragment is the real runtime (134); the second is
        // a stale infobox value and is dropped (Worker C's
        // severalDurationsFirstFragmentWins pins the same rule).
        // The census flags the dropped 133 as a token-drop, not a
        // genuine loss.
        val raw = """
            نام پارسی: شاهزاده مونونوکه
            مدت زمان: 134 دقیقه؛ ۱۳۳ دقیقه
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals("dup-duration: مدت is the first", listOf("134 دقیقه"), fieldsOf(parsed, "مدت زمان"))
        assertFalse(
            "dup-duration: no second duration in the plot",
            "۱۳۳" in parsed.plot
        )
    }

    @Test
    fun durationLabelFragmentGoesToItsCard() {
        // Kota Factory (11764): a bare "بازیگران ..." line glued
        // onto the مدت value — the fragment is itself a "label
        // value" pair and goes to that label's card (better than
        // the round-42 plot placement).
        val raw = """
            نام اصلی: Kota Factory
            مدت زمان: 45 دقیقه
            بازیگران Jitendra Kumar , Mayur More , Ranjan Raj , Revathi Pillai
            نویسنده : Saurabh Khanna
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals("label-fragment: مدت is clean", listOf("45 دقیقه"), fieldsOf(parsed, "مدت زمان"))
        assertTrue(
            "label-fragment: بازیگران holds the cast",
            anyField(parsed, "بازیگران", "Jitendra Kumar")
        )
        assertFalse(
            "label-fragment: cast is not in the plot",
            "Jitendra Kumar" in parsed.plot
        )
    }

    @Test
    fun durationAverageQualifierStaysVerbatim() {
        // Fargo (4668): "53 دقیقه میانگین هر قسمت" — the average /
        // per-episode qualifier belongs to the duration and stays
        // verbatim (it is not a side fragment).
        val raw = """
            نام اصلی: Fargo
            مدت زمان :53 دقیقه میانگین هر قسمت
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals(
            "average-qualifier: مدت keeps the qualifier",
            listOf("53 دقیقه میانگین هر قسمت"),
            fieldsOf(parsed, "مدت زمان")
        )
    }

    @Test
    fun durationPlotLineGoesToPlot() {
        // Detective Chinatown 2 (3619) / Buffalo Boys (2366): a bare
        // plot line right after a مدت line (no خلاصه label) glues
        // onto the مدت value — the long prose remainder is the plot,
        // not junk to drop.
        val raw = """
            نام اصلی: Detective Chinatown 2
            مدت زمان : 121 دقیقه
            تیم دونفره تنگ و کوین درگیر حل یک پرونده قتل در محله چینی های نیویورک هست که…
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals("plot-line: مدت is clean", listOf("121 دقیقه"), fieldsOf(parsed, "مدت زمان"))
        assertTrue(
            "plot-line: the plot holds the story",
            "تیم دونفره تنگ و کوین" in parsed.plot
        )
        assertFalse(
            "plot-line: no plot text in the مدت card",
            fieldsOf(parsed, "مدت زمان").any { "تیم دونفره" in it }
        )
    }

    @Test
    fun durationEpisodeCountAndAnnotationRouted() {
        // Serie 4568 (Ask Laftan Anlamaz): two version lines merge
        // into one مدت value — "103 قسمت 40 دقیقه؛ 31 قسمت 100 دقیقه
        // کامل بدون حذفیات". The episode counts go to تعداد قسمت ها,
        // the release annotation to یادداشت, the first runtime stays
        // in مدت زمان, and only the stale second runtime (100) is
        // dropped (first-fragment-wins).
        val raw = """
            نام اصلی: تست
            مدت زمان: 103 قسمت 40 دقیقه؛ 31 قسمت 100 دقیقه کامل بدون حذفیات
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals("episode-count: مدت keeps the first runtime", listOf("40 دقیقه"), fieldsOf(parsed, "مدت زمان"))
        assertEquals(
            "episode-count: both counts in تعداد قسمت ها",
            listOf("103 قسمت؛ 31 قسمت"), fieldsOf(parsed, "تعداد قسمت ها")
        )
        assertEquals(
            "episode-count: the annotation goes to یادداشت",
            listOf("کامل بدون حذفیات"), fieldsOf(parsed, "یادداشت")
        )
    }

    @Test
    fun durationVersionPrefixFragmentStaysDropped() {
        // Serie 4568: the version prefix "تعداد قسمت های زیرنویس
        // چسبیده فارسی و" glues into the merged مدت value. Its
        // detached plural suffix + kind words are not a value — the
        // fragment is dropped, not routed to any card (its tokens
        // are already shown in the زیرنویس و دوبله card and the
        // episode count).
        val raw = """
            نام اصلی: تست
            مدت زمان: 103 قسمت 40 دقیقه تعداد قسمت های زیرنویس چسبیده فارسی و؛ 31 قسمت 100 دقیقه کامل بدون حذفیات
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals("version-prefix: مدت keeps the first runtime", listOf("40 دقیقه"), fieldsOf(parsed, "مدت زمان"))
        assertEquals(
            "version-prefix: only real counts in تعداد قسمت ها",
            listOf("103 قسمت؛ 31 قسمت"), fieldsOf(parsed, "تعداد قسمت ها")
        )
        assertFalse(
            "version-prefix: no 'های زیرنویس' junk in any field",
            parsed.fields.any { "های زیرنویس" in it.value }
        )
        assertEquals(
            "version-prefix: the annotation still goes to یادداشت",
            listOf("کامل بدون حذفیات"), fieldsOf(parsed, "یادداشت")
        )
    }
}
