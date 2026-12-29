package com.namaplay.app.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 45 — three screenshot items (La La Land 3058, The Big Short
 * 5506, How to Make a Killing 32757) plus Jason's mixed-title note:
 *
 * - A scraped web-header line ("La La Land 18 تیر 1398 0 نظر 417
 *   بازدید") glued its date/comment/view counts into the نام card.
 * - A bare title heading between awards lines ("لالالند") glued
 *   into جوایز.
 * - English + Persian titles mixed in one نام card ("The Big
 *   Short، رکود بزرگ") instead of نام اصلی / نام پارسی.
 * - A درباره essay (one long line with internal headings) was
 *   shredded at every label inside it: بازیگران held the essay,
 *   فیلم held prose, نام held trivia, and the plot held the
 *   essay's tail. The essay also routed whole to بازیگران via
 *   the unguarded "در نقش" cast-line check.
 *
 * Descriptions are minimal reproductions shaped like the live
 * provider lines, not copies of the full live text.
 */
class ParserMixedTitleFixTest {

    private fun fieldsOf(parsed: ParsedDescription, label: String): List<String> =
        parsed.fields.filter { it.label == label }.map { it.value }

    // ---- La La Land: scrape header + awards heading ----

    @Test
    fun scrapeHeaderTailStrippedTitleInOriginalField() {
        val raw = """
            La La Land      18 تیر 1398    0 نظر    417 بازدید
            BluRay 8.0/10
            ژانر : درام، کمدی، موزیکال
            کشور : آمریکا
            مدت زمان : 128 دقیقه
            کارگردان : Damien Chazelle ستارگان : Emma Stone ،Rosemarie DeWitt ،Ryan Gosling

             فیلم : لا لا لند 2016

             برنده 6 جایزه اسکار .. برنده 232 جایزه و نامزد 267 جایزه دیگر

            لالالند
             جایزه اسکار بهترین موسیقی متن
            جایزه اسکار بهترین فیلمبرداری
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals(listOf("La La Land"), fieldsOf(parsed, "نام اصلی"))
        assertEquals(listOf("لا لا لند 2016"), fieldsOf(parsed, "نام پارسی"))
        assertTrue("no mixed نام card", fieldsOf(parsed, "نام").isEmpty())
        assertTrue(
            "no date/comment/view chrome anywhere",
            parsed.fields.none {
                "بازدید" in it.value || "1398" in it.value || "نظر" in it.value
            }
        )
        val awards = fieldsOf(parsed, "جوایز").single()
        assertTrue("awards keep the wins line", "برنده 6 جایزه اسکار" in awards)
        assertTrue(
            "awards keep the categories",
            "جایزه اسکار بهترین موسیقی متن" in awards
        )
        assertFalse(
            "bare title heading does not glue into awards",
            "دیگر لالالند" in awards
        )
        assertEquals(listOf("128 دقیقه"), fieldsOf(parsed, "مدت زمان"))
    }

    // ---- The Big Short: mixed titles split ----

    @Test
    fun mixedNameCardSplitsIntoOriginalAndPersian() {
        val raw = """
            The Big Short     نام : رکود بزرگ

            امتیاز : 7.8 از 10

            مدت زمان: 130 دقیقه

            کارگردان : Adam McKay

            بازیگران : Christian Bale , Steve Carell , Ryan Gosling

            خلاصه داستان :

            چهار شخص خارج از نظام سرمایه داری که شکست قیمت خانه را پیش بینی کرده اند، تصمیم به مبارزه با بانک ها می گیرند…
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals(listOf("The Big Short"), fieldsOf(parsed, "نام اصلی"))
        assertEquals(listOf("رکود بزرگ"), fieldsOf(parsed, "نام پارسی"))
        assertTrue("no mixed نام card", fieldsOf(parsed, "نام").isEmpty())
        assertEquals(listOf("130 دقیقه"), fieldsOf(parsed, "مدت زمان"))
    }

    @Test
    fun mixedTitleShapesSplit() {
        // Persian-first comma, Persian-first no comma, Latin-first
        // no comma, dash join, generic نام فیلم label.
        val cases = listOf(
            "نام : خشم اژدها، The Chinese Connection" to
                ("The Chinese Connection" to "خشم اژدها"),
            "نام فیلم: لوگان Logan" to ("Logan" to "لوگان"),
            "نام : موانا Moana" to ("Moana" to "موانا"),
            "نام اصلی: Hardcore Henry هنری سرسخت" to
                ("Hardcore Henry" to "هنری سرسخت"),
            "نام فیلم: جنگنده ی سایه – Shadow Fighter 2018" to
                ("Shadow Fighter 2018" to "جنگنده ی سایه"),
            "نام پارسی: خوش گذرانی The Binge" to ("The Binge" to "خوش گذرانی")
        )
        for ((line, expected) in cases) {
            val parsed = parseDescriptionSections("$line\n\nژانر : درام")
            assertEquals(
                "$line -> نام اصلی",
                listOf(expected.first), fieldsOf(parsed, "نام اصلی")
            )
            assertEquals(
                "$line -> نام پارسی",
                listOf(expected.second), fieldsOf(parsed, "نام پارسی")
            )
        }
    }

    @Test
    fun singleScriptGenericNameRenamedToProperField() {
        val latin = parseDescriptionSections("نام فیلم: Logan\n\nژانر : اکشن")
        assertEquals(listOf("Logan"), fieldsOf(latin, "نام اصلی"))
        assertTrue(fieldsOf(latin, "نام فیلم").isEmpty())

        val persian = parseDescriptionSections("نام فیلم: لا لا لند\n\nژانر : درام")
        assertEquals(listOf("لا لا لند"), fieldsOf(persian, "نام پارسی"))
        assertTrue(fieldsOf(persian, "نام فیلم").isEmpty())

        // Series labels keep the سریال variants.
        val series = parseDescriptionSections("نام سریال: بازی تاج و تخت\n\nژانر : درام")
        assertEquals(listOf("بازی تاج و تخت"), fieldsOf(series, "نام پارسی سریال"))
    }

    @Test
    fun alternateTitleCardKeepsItsLabel() {
        // نام دیگر is an alternate-title list, not the main title
        // pair — it is not split into نام اصلی/نام پارسی.
        val parsed = parseDescriptionSections(
            "نام اصلی: How to Make a Killing\n\nنام دیگر فیلم: Un ours dans le Jura\n\nژانر : کمدی"
        )
        assertEquals(listOf("How to Make a Killing"), fieldsOf(parsed, "نام اصلی"))
        assertEquals(
            listOf("Un ours dans le Jura"), fieldsOf(parsed, "نام دیگر فیلم")
        )
    }

    @Test
    fun junkFragmentAfterOriginalTitleDoesNotMintPersianCard() {
        val parsed = parseDescriptionSections(
            "نام اصلی: Death Note نام های دیگر\n\nژانر : انیمیشن"
        )
        assertTrue(fieldsOf(parsed, "نام پارسی").isEmpty())
        assertEquals(
            listOf("Death Note نام های دیگر"), fieldsOf(parsed, "نام اصلی")
        )
    }

    // ---- How to Make a Killing: درباره essay stays prose ----

    @Test
    fun aboutEssayIsNotShreddedIntoFieldCards() {
        val essay = "فیلم چگونه آدم بکشیم (How to Make a Killing) که با عنوان " +
            "هانتینگتون نیز شناخته می‌شود، یک فیلم کمدی سیاه محصول سال 2026 است که " +
            "توسط دو کمپانی تولید شد؛ فیلمنامه این فیلم را نیز کارگردان به نگارش " +
            "درآورده و هنرمندانی همچون گلن پاول و مارگارت کوالی در آن به ایفای نقش " +
            "پرداخته‌اند؛ این فیلم اولین بار در سینماهای آمریکا اکران شد، سپس در " +
            "سایر کشورها همزمان به صورت اینترنتی منتشر گردید؛ بازیگری: دوران اوج " +
            "گلن پاول است؛ او که معمولا در نقش‌های مثبت دیده می‌شد، اینجا در نقش " +
            "یک آنتی‌هیرو ظاهر شده است؛ شیمی میان بازیگران: حضور مارگارت کوالی در " +
            "کنار پاول انرژی مضاعفی به فیلم بخشیده است؛ نکات مهم و کلیدی فیلم: " +
            "پیام اجتماعی: فیلم یک نقد تند به شعار Eat the Rich است؛ تغییر نام: " +
            "جالب است بدانید نام فیلم ابتدا هانتینگتون بود، اما استودیو برای " +
            "جذابیت بیشتر در گیشه، آن را تغییر داد."
        val raw = """
            نام اصلی:      How to Make a Killing

            نام پارسی:      چطور قتل کنیم

            کارگردان:     John Patton Ford

            ستارگان:  Glen Powell, Margaret Qualley, Jessica Henwick

            خلاصه داستان :

            بکت ردفلو فرزند خانواده‌ای ثروتمند است که از ارث محروم شده و برای بازپس‌گیری میراث خود دست به هر کاری می‌زند…

            درباره فیلم:

            $essay

            زیرنویس چسبیده پارسی
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals(listOf("How to Make a Killing"), fieldsOf(parsed, "نام اصلی"))
        assertEquals(listOf("چطور قتل کنیم"), fieldsOf(parsed, "نام پارسی"))
        assertEquals(
            listOf("Glen Powell، Margaret Qualley، Jessica Henwick"),
            fieldsOf(parsed, "ستارگان")
        )
        assertTrue("no بازیگران essay card", fieldsOf(parsed, "بازیگران").isEmpty())
        assertTrue("no فیلم prose card", fieldsOf(parsed, "فیلم").isEmpty())
        assertTrue("no نام trivia card", fieldsOf(parsed, "نام").isEmpty())
        assertTrue("essay is the about text", essay in parsed.about)
        assertTrue(
            "plot is only the plot",
            "بکت ردفلو" in parsed.plot && "Eat the Rich" !in parsed.plot
        )
    }

    @Test
    fun structuredMultiLabelLineStillSplits() {
        // The prose guard must not stop a real structured line:
        // short values, several labels, no sentence terminators.
        val parsed = parseDescriptionSections(
            "نام اصلی: Logan امتیاز فیلم: 8.1/10 ژانر : اکشن، درام کارگردان : James Mangold"
        )
        assertEquals(listOf("Logan"), fieldsOf(parsed, "نام اصلی"))
        assertEquals(listOf("James Mangold"), fieldsOf(parsed, "کارگردان"))
        assertTrue(fieldsOf(parsed, "ژانر").any { "اکشن" in it })
    }

    @Test
    fun aboutEssayAfterCastLineIsNotCastContinuation() {
        // Sharmaji Namkeen (15033) shape: the درباره essay mentions
        // "MacGuffin Pictures" — the lowercase→uppercase join made
        // the concatenated-names branch append the whole essay to
        // بازیگران. It is about text; the cast card keeps names.
        val essay = "فیلم سینمایی شارماجی نامکین (Sharmaji Namkeen) یک فیلم " +
            "کمدی و خانوادگی محصول سال 2022 کشور هندوستان است که توسط کمپانی " +
            "MacGuffin Pictures تولید و منتشر شد؛ هنرمندانی چون ریشی کاپور و " +
            "پارش راوال در آن به ایفای نقش پرداخته‌اند و فیلم با بازخوردهای " +
            "مثبت فراوانی از سوی منتقدین روبرو شد."
        val raw = """
            نام اصلی: Sharmaji Namkeen

            بازیگران : Juhi Chawla, Rishi Kapoor, Paresh Rawal

            خلاصه داستان :

            داستانی ساده در مورد یک پیرمرد دوست داشتنی و مهربان که هر روز به بازار می رود و با همسایه ها صحبت می کند.

            درباره فیلم:

            $essay
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertEquals(
            listOf("Juhi Chawla، Rishi Kapoor، Paresh Rawal"),
            fieldsOf(parsed, "بازیگران")
        )
        assertTrue("essay is about text", essay in parsed.about)
    }

    @Test
    fun labelFragmentInsideNameValueStripped() {
        val cases = listOf(
            "نام : نام برزیلی : Central do Brasil" to "Central do Brasil",
            "نام : نام فیلم La Strada" to "La Strada",
            "نام : نام اصلیVishwaroopam" to "Vishwaroopam",
            "نام اصلی: Enter the Fat Dragon نام صای" to "Enter the Fat Dragon"
        )
        for ((line, expected) in cases) {
            val parsed = parseDescriptionSections("$line\n\nژانر : درام")
            assertEquals(
                "$line -> نام اصلی",
                listOf(expected), fieldsOf(parsed, "نام اصلی")
            )
        }
        // A real title starting with نام survives.
        val persian = parseDescriptionSections("نام فیلم: نام من خان است\n\nژانر : درام")
        assertEquals(listOf("نام من خان است"), fieldsOf(persian, "نام پارسی"))
    }

    @Test
    fun labelInsideParenthesesInProseIsNotAField() {
        // Jumong (serie 5363) shape: "(با نام اصلی: …)" inside a
        // plot sentence must not swallow the sentence into نام اصلی.
        val raw = """
            نام سریال: افسانه جومونگ – Jumong

            خلاصه داستان:

            جومونگ وقتی متوجه می شود که برادرانش قصد کشتن او را دارند تلاش می کند تا انتظارات پدرش را برآورده کند و به یک قهرمان تبدیل شود.

            جومونگ (با نام اصلی: کتابچه سه امپراطوری) سریال تلویزیونی تاریخی است که از آوریل 2006 تا مارس 2007 در شبکه کره ای به نمایش درآمد و داستان زندگی او را روایت می کند.
        """.trimIndent()
        val parsed = parseDescriptionSections(raw)
        assertTrue(
            "no prose نام اصلی card",
            fieldsOf(parsed, "نام اصلی").none { it.length > 60 }
        )
        assertTrue(
            "sentence stays in the plot",
            "سریال تلویزیونی تاریخی است" in parsed.plot
        )
    }

    @Test
    fun shortCastRoleLineStillCastEntry() {
        // The round-42 cast role line keeps working at its real
        // (short) length.
        val parsed = parseDescriptionSections(
            "نام اصلی: Backstreet Rookie\n\nLee Joon-gi در نقش Choi Dae-hyun\n\nژانر : کمدی"
        )
        assertTrue(
            fieldsOf(parsed, "بازیگران").any { "Lee Joon-gi" in it }
        )
    }
}
