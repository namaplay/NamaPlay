package com.namaplay.app.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 40 reproduction: 5 titles whose Description section shows NO
 * summary (خلاصه) even though the raw server data HAS a real plot
 * ("خلاصه داستان:" + full text) for all 5. Diagnosis only — no fix.
 *
 * Raw descriptions live in src/test/resources/parser-missing-plot/. Each test prints the FULL parsed output
 * (fields with labels+values, plot, about) to stdout, then asserts.
 * Plot-blank assertions are EXPECTED TO FAIL pre-fix — that failure
 * IS the reproduction.
 */
class ParserMissingPlotReproTest {

    private fun load(name: String): String =
        javaClass.classLoader!!.getResourceAsStream("parser-missing-plot/$name")!!
            .bufferedReader(Charsets.UTF_8).readText()

    private fun dump(title: String, parsed: ParsedDescription): String {
        val sb = StringBuilder()
        sb.appendLine("===== $title =====")
        sb.appendLine("--- fields (${parsed.fields.size}) ---")
        for (f in parsed.fields) sb.appendLine("[${f.label}] = ${f.value}")
        sb.appendLine("--- plot (${parsed.plot.length} chars) ---")
        sb.appendLine(parsed.plot.ifBlank { "<BLANK>" })
        sb.appendLine("--- about (${parsed.about.length} chars) ---")
        sb.appendLine(parsed.about.ifBlank { "<BLANK>" })
        sb.appendLine("===== end $title =====")
        val out = sb.toString()
        println(out)
        return out
    }

    private fun parse(name: String): ParsedDescription {
        val raw = load(name)
        println("----- raw $name (${raw.length} chars) -----")
        println(raw)
        val parsed = parseDescriptionSections(raw)
        dump(name, parsed)
        return parsed
    }

    private val titles = listOf(
        "Baki.txt",
        "Dont_Look_Up.txt",
        "Raya_and_the_Last_Dragon.txt",
        "Los_Vencedores.txt",
        "Dasher.txt"
    )

    @Test
    fun plotNonBlankForAllFive() {
        // Soft assert: parse + print ALL five before failing, so the
        // report has the full parsed output for every title.
        val failures = mutableListOf<String>()
        for (name in titles) {
            val parsed = parse(name)
            if (parsed.plot.isBlank()) failures += name
        }
        assertTrue("plot must be non-blank for all 5 (raw HAS a خلاصه داستان block); blank for: $failures", failures.isEmpty())
    }

    /**
     * Round 40 fix: the narrowed titleRepeat guard must NOT fire on
     * plot/about prose that merely mentions its own title — those
     * lines are prose by definition (inPlot / wasAboutPending) and
     * are long sentences, not title-shaped lines. Re-evaluates the
     * NEW guard condition (short, <= 60 chars, and (near-)equal to
     * a نام value or contained in one) against each title's plot
     * prose line and each about prose line. The old guard fired on
     * all of these (that was the round-40 plot bug); the new one
     * must fire on none.
     */
    @Test
    fun titleRepeatGuardFiresOnPlotLines() {
        val plotByTitle = mapOf(
            "Baki.txt" to "یک قهرمان هنرهای رزمی به نام باکی هانما سخت تمرین می‌کند",
            "Dont_Look_Up.txt" to "فیلم بالا رو نگاه نکن Don’t Look Up 2021 در مورد دو ستاره شناس تازه کار است",
            "Raya_and_the_Last_Dragon.txt" to "رایا و آخرین اژدها ، نام فیلمی انیمیشنی محصول ۲۰۲۱",
            "Los_Vencedores.txt" to "برندگان، ماجرای یک فیلم ساز آرژانتینی",
            "Dasher.txt" to "داستان گوزن شمالی شجاعی به نام دشر است که در یک سیرک دوره‌گرد زندگی می‌کند"
        )
        for ((name, plotStart) in plotByTitle) {
            val raw = load(name)
            val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val plotLine = lines.first { it.startsWith(plotStart.take(20)) }
            val parsed = parseDescriptionSections(raw)
            val titleRepeat = plotLine
                .removePrefix("سریال").removePrefix("فیلم").removePrefix("انیمیشن")
                .trim().trim('"', '”', '“', '«', '»', ' ').trim()
            val fires = titleRepeat.isNotEmpty() && titleRepeat.length <= 60 &&
                parsed.fields.any { f ->
                    f.label.startsWith("نام") &&
                        (f.value.trim() == titleRepeat ||
                            f.value.contains(titleRepeat))
                }
            println("GUARD $name: narrowed titleRepeat guard fires=$fires (must be false) plotLen=${plotLine.length}")
            assertTrue("$name: narrowed titleRepeat guard must NOT fire on the plot line", !fires)
            // The round-20 plot-head rule strips a leading run of
            // exact title parts from the plot ("رایا و آخرین اژدها ،"
            // opens Raya's plot but the title is already in the نام
            // card), so assert on the prose tail, which must survive
            // whole. Round 41: normalise the tail the same way the
            // parser does — Baki's about ends "شده ‌است" with a
            // stray ZWNJ after the space, which the parser strips,
            // so the raw tail (with ZWNJ) is not in the parsed text.
            assertTrue("$name: plot must actually contain the prose tail", stripStrayZeroWidth(plotLine).takeLast(40) in parsed.plot)
        }
        val aboutByTitle = mapOf(
            "Dont_Look_Up.txt" to "فیلم سینمایی بالا رو نگاه نکن یا دونت لوک آپ",
            "Baki.txt" to "انیمه باکی سریال انیمه‌ای اکشن و ورزشی"
        )
        for ((name, aboutStart) in aboutByTitle) {
            val raw = load(name)
            val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val aboutLine = lines.first { it.startsWith(aboutStart.take(20)) }
            val parsed = parseDescriptionSections(raw)
            val titleRepeat = aboutLine
                .removePrefix("سریال").removePrefix("فیلم").removePrefix("انیمیشن")
                .trim().trim('"', '”', '“', '«', '»', ' ').trim()
            val fires = titleRepeat.isNotEmpty() && titleRepeat.length <= 60 &&
                parsed.fields.any { f ->
                    f.label.startsWith("نام") &&
                        (f.value.trim() == titleRepeat ||
                            f.value.contains(titleRepeat))
                }
            println("GUARD-ABOUT $name: narrowed titleRepeat guard fires=$fires (must be false) aboutLen=${aboutLine.length}")
            assertTrue("$name: narrowed titleRepeat guard must NOT fire on the about line", !fires)
            assertTrue("$name: about must actually contain the prose tail", stripStrayZeroWidth(aboutLine).takeLast(40) in parsed.about)
        }
        // The guard's legitimate target still works: a short
        // repeated title line outside any prose block is dropped,
        // never lands in the plot or a نام card.
        val repeatRaw = "نام پارسی: دوستان\nنام اصلی: Friends\nسریال ”دوستان”\nخلاصه داستان:\nداستان چند دوست در نیویورک است که در یک کافه دور هم جمع می‌شوند و ماجراهای خنده‌داری را تجربه می‌کنند."
        val repeatParsed = parseDescriptionSections(repeatRaw)
        assertTrue(
            "short repeated title line must be dropped, not kept as plot/field; fields=${repeatParsed.fields} plot=${repeatParsed.plot}",
            repeatParsed.fields.none { "دوستان”" in it.value || it.value == "سریال ”دوستان”" } &&
                "سریال ”دوستان”" !in repeatParsed.plot
        )
        assertTrue("plot of the repeat case must still parse", repeatParsed.plot.isNotBlank())
    }

    @Test
    fun dontLookUpLanguageIsExactlyEnglish() {
        val parsed = parse("Dont_Look_Up.txt")
        val lang = parsed.fields.filter { it.label == "زبان" }
        assertEquals("Dont_Look_Up: exactly one زبان field", 1, lang.size)
        assertEquals("Dont_Look_Up: زبان value must be exactly انگلیسی", "انگلیسی", lang[0].value)
        val rel = parsed.fields.filter { it.label == "تاریخ انتشار" }
        assertTrue("Dont_Look_Up: تاریخ انتشار must not contain انگلیسی", rel.none { "انگلیسی" in it.value })
    }

    @Test
    fun rayaNoNameFieldWithQualitySentence() {
        val parsed = parse("Raya_and_the_Last_Dragon.txt")
        val bad = parsed.fields.filter { it.label.startsWith("نام") && "هر دو کیفیت" in it.value }
        assertTrue("Raya: no نام field may hold 'هر دو کیفیت…'", bad.isEmpty())
        val whole = buildString {
            for (f in parsed.fields) appendLine("${f.label}=${f.value}")
            appendLine(parsed.plot)
            appendLine(parsed.about)
        }
        val count = whole.split("هر دو کیفیت دوبله پارسی با لود پخش می شوند").size - 1
        // Round 40 fix: the chrome line is routed to a یادداشت once
        // (leading + trailing occurrences merge), so it appears at
        // most once in total — and never in a نام field.
        assertTrue("Raya: the 'هر دو کیفیت…' sentence must appear at most once (found $count)", count <= 1)
        assertEquals(
            "Raya: the chrome sentence must be kept exactly once, as a یادداشت",
            1, parsed.fields.filter { it.label == "یادداشت" }
                .sumOf { it.value.split("هر دو کیفیت دوبله پارسی با لود پخش می شوند").size - 1 }
        )
    }

    @Test
    fun bakiStatusNetworkCountryStillWorks() {
        val parsed = parse("Baki.txt")
        assertTrue(
            "Baki: وضعیت field containing تمدید شده must render; fields=${parsed.fields}",
            parsed.fields.any { it.label.startsWith("وضعیت") && "تمدید شده" in it.value }
        )
        assertTrue(
            "Baki: شبکه field containing Netflix must render; fields=${parsed.fields}",
            parsed.fields.any { it.label == "شبکه" && "Netflix" in it.value }
        )
        val country = parsed.fields.filter { it.label == "محصول کشور" || it.label == "کشور" }
        assertTrue(
            "Baki: country must be ژاپن; country fields=$country",
            country.any { it.value == "ژاپن" }
        )
    }

    @Test
    fun dontLookUpAboutNonBlank() {
        val parsed = parse("Dont_Look_Up.txt")
        assertTrue("Dont_Look_Up: about must be non-blank (raw HAS a درباره فیلم block)", parsed.about.isNotBlank())
    }

    @Test
    fun rayaRatingDirectorsDuration() {
        val parsed = parse("Raya_and_the_Last_Dragon.txt")
        assertTrue(
            "Raya: امتیاز must render; fields=${parsed.fields}",
            parsed.fields.any { it.label.startsWith("امتیاز") && "8.0" in it.value }
        )
        assertTrue(
            "Raya: کارگردانان must render; fields=${parsed.fields}",
            parsed.fields.any { it.label.startsWith("کارگردان") && it.value.isNotBlank() }
        )
        assertTrue(
            "Raya: مدت زمان must render ۱۰۷ دقیقه; fields=${parsed.fields}",
            parsed.fields.any { it.label == "مدت زمان" && "۱۰۷ دقیقه" in it.value }
        )
    }
}
