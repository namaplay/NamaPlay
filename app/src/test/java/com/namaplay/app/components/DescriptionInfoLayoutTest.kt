package com.namaplay.app.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * توضیحات order + redesign: names first, important
 * facts up front in pairs (episode count | average
 * episode duration, date | network, language | age,
 * status | format); collapsed card = three rows — the
 * original + Persian names in the first row (paired
 * when both short, own full rows when long), then at
 * most four priority facts for the type (series
 * episode/average/network/status, movie
 * duration/date/language/rating) filled from the next
 * priorities; format/rank/awards/subtitle/other titles
 * expanded-only; format and age rating pair instead of
 * wasting a row alone; long values degrade to
 * full-width; and the computed average folds in
 * without duplicating a provider مدت زمان row.
 */
class DescriptionInfoLayoutTest {

    private fun field(label: String, value: String = "x") =
        DescriptionField(label, value)

    private fun labels(fields: List<DescriptionField>) =
        fields.map { it.label }

    @Test
    fun seriesOrderNamesThenPairedFacts() {
        val ordered = orderDescriptionInfoFields(
            listOf(
                field("فرمت", "mkv"),
                field("وضعیت سریال", "به پایان رسیده است"),
                field("نام پارسی سریال", "بهتره با ساول تماس بگیری"),
                field("زیرنویس و دوبله", "زیرنویس چسبیده پارسی"),
                field("رده سنی", "۱۷"),
                field("شبکه", "ای‌ام‌سی · AMC"),
                field("جوایز", "برنده ۲۷ جایزه"),
                field("زبان", "انگلیسی"),
                field("تاریخ انتشار", "۲۰۱۶"),
                field(AVERAGE_EPISODE_DURATION_LABEL_FA, "۴۵ دقیقه"),
                field("تعداد قسمت ها", "۶۳ قسمت"),
                field("نام اصلی سریال", "Better Call Saul"),
                field("رتبه", "رتبه ۸۳ از ۲۵۰ سریال برتر")
            )
        )
        assertEquals(
            listOf(
                "نام اصلی سریال", "نام پارسی سریال",
                "تعداد قسمت ها",
                AVERAGE_EPISODE_DURATION_LABEL_FA,
                "تاریخ انتشار", "شبکه",
                "زبان", "رده سنی",
                "وضعیت سریال", "فرمت",
                "رتبه", "جوایز", "زیرنویس و دوبله"
            ),
            labels(ordered)
        )
        // Pairing falls out of the order; the short
        // original + Persian names share the first row.
        val rows = descriptionInfoRows(ordered)
        assertEquals(
            listOf("نام اصلی سریال", "نام پارسی سریال"),
            labels(rows[0])
        )
        assertEquals(
            listOf("تعداد قسمت ها", AVERAGE_EPISODE_DURATION_LABEL_FA),
            labels(rows[1])
        )
        assertEquals(
            listOf("تاریخ انتشار", "شبکه"), labels(rows[2])
        )
        assertEquals(listOf("زبان", "رده سنی"), labels(rows[3]))
        assertEquals(
            listOf("وضعیت سریال", "فرمت"), labels(rows[4])
        )
    }

    @Test
    fun collapsedSeriesIsNamesThenFourPriorityFacts() {
        val ordered = orderDescriptionInfoFields(
            listOf(
                field("نام اصلی سریال", "Adultery"),
                field("نام پارسی سریال", "خیانت"),
                field("تاریخ انتشار", "۲۰۲۶"),
                field("پخش از شبکه", "ITV1"),
                field("تعداد قسمت ها", "۶ قسمت"),
                field(AVERAGE_EPISODE_DURATION_LABEL_FA, "۵۴ دقیقه"),
                field("زبان", "انگلیسی"),
                field("رده سنی", "۱۷"),
                field("زیرنویس و دوبله", "زیرنویس چسبیده پارسی"),
                field("فرمت", "mkv"),
                field("وضعیت مینی سریال", "درحال پخش")
            )
        )
        val (collapsed, extra) =
            splitDescriptionInfoFields(ordered, isSeries = true)
        // Names first, then exactly the four series
        // priorities in pair order — date/language/age
        // wait expanded even though they sat earlier in
        // source order. Three rows in total.
        assertEquals(
            listOf(
                "نام اصلی سریال", "نام پارسی سریال",
                "تعداد قسمت ها",
                AVERAGE_EPISODE_DURATION_LABEL_FA,
                "پخش از شبکه", "وضعیت مینی سریال"
            ),
            labels(collapsed)
        )
        val rows = descriptionInfoRows(collapsed)
        assertEquals(3, rows.size)
        assertEquals(
            listOf("نام اصلی سریال", "نام پارسی سریال"),
            labels(rows[0])
        )
        assertEquals(
            listOf("تعداد قسمت ها", AVERAGE_EPISODE_DURATION_LABEL_FA),
            labels(rows[1])
        )
        assertEquals(
            listOf("پخش از شبکه", "وضعیت مینی سریال"),
            labels(rows[2])
        )
        // Expanded-only and lower priorities are all in
        // the extra block; the names are not repeated.
        assertFalse(labels(extra).any { it.startsWith("نام") })
        assertTrue(
            labels(extra).containsAll(
                listOf(
                    "تاریخ انتشار", "زبان", "رده سنی",
                    "فرمت", "زیرنویس و دوبله"
                )
            )
        )
    }

    @Test
    fun collapsedMovieIsNamesDurationDateLanguageCountry() {
        // Jason's examples: names + language/age/format/
        // subtitle/other titles showed collapsed and the
        // duration did not. Now duration leads.
        val ordered = orderDescriptionInfoFields(
            listOf(
                field("نام اصلی", "Home Delivery"),
                field("نام پارسی", "تحویل در خانه"),
                field("سایر عناوین", "Other Title"),
                field("زیرنویس و دوبله", "زیرنویس چسبیده پارسی"),
                field("فرمت", "mkv"),
                field("جوایز", "نامزد ۲ جایزه"),
                field("رتبه", "رتبه ۸۳ از ۲۵۰ فیلم برتر"),
                field("رده سنی", "۱۳"),
                field("زبان", "انگلیسی"),
                field("محصول کشور", "انگلستان"),
                field("تاریخ انتشار", "۲۰۲۵"),
                field("مدت زمان", "۱ ساعت و ۳۵ دقیقه")
            )
        )
        val (collapsed, extra) =
            splitDescriptionInfoFields(ordered, isSeries = false)
        // Age rating is expanded-only now: country fills
        // the fourth collapsed slot instead.
        assertEquals(
            listOf(
                "نام اصلی", "نام پارسی",
                "مدت زمان", "تاریخ انتشار", "زبان",
                "محصول کشور"
            ),
            labels(collapsed)
        )
        val rows = descriptionInfoRows(collapsed)
        assertEquals(3, rows.size)
        assertEquals(
            listOf("نام اصلی", "نام پارسی"), labels(rows[0])
        )
        assertEquals(
            listOf("مدت زمان", "تاریخ انتشار"), labels(rows[1])
        )
        assertEquals(
            listOf("زبان", "محصول کشور"), labels(rows[2])
        )
        // Expanded: age rating + subtitle/dub share one
        // row (half + half) and format pairs with rank —
        // neither age nor format wastes a row alone.
        val extraRows = descriptionInfoRows(extra)
        assertEquals(
            listOf("رده سنی", "زیرنویس و دوبله"),
            labels(extraRows[0])
        )
        assertEquals(
            listOf("فرمت", "رتبه"), labels(extraRows[1])
        )
        assertTrue(
            labels(extra).containsAll(
                listOf(
                    "سایر عناوین", "فرمت", "جوایز", "رتبه",
                    "رده سنی", "زیرنویس و دوبله"
                )
            )
        )
    }

    @Test
    fun collapsedFillsFromNextPrioritiesNeverExpandedOnly() {
        // Series without network/status: date then
        // language fill the two free slots, still four.
        val series = orderDescriptionInfoFields(
            listOf(
                field("نام اصلی سریال", "Show"),
                field("فرمت", "mkv"),
                field("رده سنی", "۱۷"),
                field("زبان", "انگلیسی"),
                field("تاریخ انتشار", "۲۰۲۴"),
                field(AVERAGE_EPISODE_DURATION_LABEL_FA, "۴۵ دقیقه"),
                field("تعداد قسمت ها", "۱۰ قسمت")
            )
        )
        assertEquals(
            listOf(
                "نام اصلی سریال",
                "تعداد قسمت ها",
                AVERAGE_EPISODE_DURATION_LABEL_FA,
                "تاریخ انتشار", "زبان"
            ),
            labels(
                splitDescriptionInfoFields(series, true).first
            )
        )
        // Movie without duration: date/language/age, then
        // rating fills before country.
        val movie = orderDescriptionInfoFields(
            listOf(
                field("محصول کشور", "آمریکا"),
                field("امتیاز", "۸٫۱/۱۰"),
                field("رده سنی", "۱۷"),
                field("زبان", "انگلیسی"),
                field("تاریخ انتشار", "۲۰۲۴"),
                field("نام اصلی", "Film")
            )
        )
        assertEquals(
            listOf(
                "نام اصلی",
                "تاریخ انتشار", "زبان", "امتیاز",
                "محصول کشور"
            ),
            labels(
                splitDescriptionInfoFields(movie, false).first
            )
        )
        // Nothing but expanded-only facts beside two
        // priorities: the card would collapse to two rows,
        // so rank fills the third row (format stays hidden,
        // awards/subtitle/other titles stay expanded).
        val sparse = orderDescriptionInfoFields(
            listOf(
                field("نام اصلی", "Film"),
                field("نام پارسی", "فیلم"),
                field("سایر عناوین", "Other"),
                field("فرمت", "mkv"),
                field("رتبه", "رتبه ۱ از ۲۵۰ فیلم برتر"),
                field("جوایز", "برنده ۱ جایزه"),
                field("زیرنویس و دوبله", "دوبله پارسی"),
                field("زبان", "انگلیسی"),
                field("مدت زمان", "۹۰ دقیقه")
            )
        )
        val (collapsedSparse, extraSparse) =
            splitDescriptionInfoFields(sparse, isSeries = false)
        assertEquals(
            listOf(
                "نام اصلی", "نام پارسی", "مدت زمان", "زبان",
                "رتبه"
            ),
            labels(collapsedSparse)
        )
        assertEquals(4, extraSparse.size)
        // Two date rows are one category: only one takes a
        // collapsed slot, language fills instead.
        val twoDates = orderDescriptionInfoFields(
            listOf(
                field("سال تولید", "۲۰۲۳"),
                field("تاریخ انتشار", "۲۰۲۴"),
                field("زبان", "انگلیسی"),
                field("رده سنی", "۱۳"),
                field("مدت زمان", "۹۰ دقیقه")
            )
        )
        val (collapsedDates, extraDates) =
            splitDescriptionInfoFields(twoDates, false)
        // The card is two rows (duration|date, language
        // alone), so age rating fills beside language
        // instead of language moving to the end; the other
        // date row stays expanded.
        assertEquals(4, collapsedDates.size)
        assertEquals(listOf("تاریخ انتشار"), labels(extraDates))
        assertEquals(
            1,
            collapsedDates.count {
                it.label.startsWith("تاریخ") ||
                    it.label.startsWith("سال")
            }
        )
        assertTrue(labels(collapsedDates).contains("زبان"))
    }

    @Test
    fun longNamesAndAgeRatingNeverWasteOrSqueezeRows() {
        // Short original + Persian names share one row…
        val shortNames = descriptionInfoRows(
            listOf(
                field("نام اصلی", "Dune"),
                field("نام پارسی", "تل‌ماسه"),
                field("مدت زمان", "۹۰ دقیقه")
            )
        )
        assertEquals(
            listOf("نام اصلی", "نام پارسی"), labels(shortNames[0])
        )
        // …long names each keep their own full row instead
        // of being squeezed into one row.
        val longNames = descriptionInfoRows(
            listOf(
                field(
                    "نام اصلی",
                    "The Lord of the Rings: The Fellowship " +
                        "of the Ring Extended Edition"
                ),
                field(
                    "نام پارسی",
                    "ارباب حلقه‌ها: یاران حلقه نسخهٔ طولانی " +
                        "و کامل با صحنه‌های اضافه"
                ),
                field("مدت زمان", "۹۰ دقیقه")
            )
        )
        assertEquals(listOf("نام اصلی"), labels(longNames[0]))
        assertEquals(listOf("نام پارسی"), labels(longNames[1]))
        // Age rating never takes a full row alone: it
        // pairs with a long language list (which wraps in
        // its half cell) instead of sitting under it.
        assertFalse(
            descriptionInfoFieldIsFullWidth(field("رده سنی", "۱۷"))
        )
        val ageRows = descriptionInfoRows(
            listOf(
                field("مدت زمان", "۹۰ دقیقه"),
                field("تاریخ انتشار", "۲۰۲۴"),
                field(
                    "زبان",
                    "انگلیسی، فرانسوی، آلمانی، اسپانیایی، " +
                        "ایتالیایی، ژاپنی، کره‌ای"
                ),
                field("رده سنی", "۱۷")
            )
        )
        assertEquals(2, ageRows.size)
        assertEquals(listOf("زبان", "رده سنی"), labels(ageRows[1]))
        // The screenshot shape: age, then format, rank,
        // awards, subtitle/dub. Age pulls subtitle/dub
        // into its row; format pairs with rank.
        val shotRows = descriptionInfoRows(
            listOf(
                field("رده سنی", "۱۶"),
                field("فرمت", "mkv"),
                field("رتبه", "رتبه ۸۳ از ۲۵۰ فیلم برتر"),
                field("جوایز", "نامزد ۲ جایزه"),
                field(
                    "زیرنویس و دوبله",
                    "زیرنویس چسبیده پارسی + دوبله پارسی"
                )
            )
        )
        assertEquals(
            listOf("رده سنی", "زیرنویس و دوبله"),
            labels(shotRows[0])
        )
        assertEquals(listOf("فرمت", "رتبه"), labels(shotRows[1]))
    }

    @Test
    fun loneCollapsedLanguagePullsPartnerUp() {
        // Screenshot shape: names, duration|date, then
        // language alone in the collapsed card while age,
        // subtitle/dub and other titles wait expanded.
        // Language pulls other titles up beside it; age
        // keeps its subtitle/dub pairing expanded.
        val ordered = orderDescriptionInfoFields(
            listOf(
                field("نام اصلی", "The Unknown"),
                field("نام پارسی", "ناشناخته"),
                field("مدت زمان", "۹۰ دقیقه"),
                field("تاریخ انتشار", "۲۰۲۴"),
                field("زبان", "فرانسوی"),
                field("رده سنی", "۱۶"),
                field(
                    "زیرنویس و دوبله",
                    "زیرنویس چسبیده پارسی"
                ),
                field("سایر عناوین", "Linconnue")
            )
        )
        val (collapsed, extra) =
            splitDescriptionInfoFields(ordered, isSeries = false)
        val rows = descriptionInfoRows(collapsed)
        assertEquals(3, rows.size)
        assertEquals(
            listOf("زبان", "سایر عناوین"), labels(rows[2])
        )
        assertEquals(
            listOf("رده سنی", "زیرنویس و دوبله"),
            labels(descriptionInfoRows(extra)[0])
        )
    }

    @Test
    fun languagePairsWithOtherNameInOneRow() {
        // Screenshot 1: language alone, نام دیگر فیلم alone,
        // age|subtitle. Language + other name share a row.
        val ordered = orderDescriptionInfoFields(
            listOf(
                field("نام اصلی", "Jumanji"),
                field("نام پارسی", "جومانجی"),
                field("مدت زمان", "۹۰ دقیقه"),
                field("تاریخ انتشار", "۲۰۱۷"),
                field("زبان", "انگلیسی"),
                field("نام دیگر فیلم", "جومانجی جهان آزاد"),
                field("رده سنی", "۱۶"),
                field("زیرنویس و دوبله", "زیرنویس چسبیده پارسی")
            )
        )
        val (collapsed, extra) =
            splitDescriptionInfoFields(ordered, isSeries = false)
        assertEquals(
            listOf("زبان", "نام دیگر فیلم"),
            labels(descriptionInfoRows(collapsed)[2])
        )
        assertEquals(
            listOf("رده سنی", "زیرنویس و دوبله"),
            labels(descriptionInfoRows(extra)[0])
        )
    }

    @Test
    fun loneLanguageWithNoPartnerMovesToEnd() {
        // Screenshot 2: language is the only lone row and
        // nothing can pair with it (age keeps subtitle/dub),
        // so language moves to the end of the description.
        val ordered = orderDescriptionInfoFields(
            listOf(
                field("نام اصلی", "Jumanji"),
                field("نام پارسی", "جومانجی"),
                field("مدت زمان", "۹۰ دقیقه"),
                field("تاریخ انتشار", "۲۰۱۷"),
                field("زبان", "انگلیسی"),
                field("رده سنی", "۱۶"),
                field("زیرنویس و دوبله", "زیرنویس چسبیده پارسی")
            )
        )
        val (collapsed, extra) =
            splitDescriptionInfoFields(ordered, isSeries = false)
        assertTrue(collapsed.none { it.label == "زبان" })
        assertEquals("زبان", extra.last().label)
        // Subtitle/dub fills the third collapsed row so the
        // card does not drop to two rows; age rating pairs
        // with the moved language in the extra block.
        assertTrue(
            collapsed.any { it.label == "زیرنویس و دوبله" }
        )
        assertEquals(
            listOf("رده سنی", "زبان"),
            labels(descriptionInfoRows(extra)[0])
        )
    }

    @Test
    fun formatPairsInsteadOfWastingARowAlone() {
        // Format before the full-width tail pairs with the
        // short rank value instead of sitting alone.
        val rows = descriptionInfoRows(
            listOf(
                field("فرمت", "mkv"),
                field("رتبه", "رتبه ۸۳ از ۲۵۰ فیلم برتر"),
                field("جوایز", "برنده ۲۷ جایزه و نامزد ۴۰ جایزه دیگر در جشنواره‌های مختلف"),
                field("زیرنویس و دوبله", "زیرنویس چسبیده پارسی + دوبله پارسی")
            )
        )
        assertEquals(listOf("فرمت", "رتبه"), labels(rows[0]))
        // A long other-titles row between format and the
        // next short fact: format looks ahead and pairs
        // with the rating, the skipped row follows.
        val lookahead = descriptionInfoRows(
            listOf(
                field("فرمت", "mkv"),
                field(
                    "سایر عناوین",
                    "A Very Long Alternative Title, Another One, And A Third One Too"
                ),
                field("امتیاز", "۸٫۱/۱۰")
            )
        )
        assertEquals(listOf("فرمت", "امتیاز"), labels(lookahead[0]))
        assertEquals(listOf("سایر عناوین"), labels(lookahead[1]))
        // A container list wraps in a half cell: it pairs
        // like any short fact instead of going full-width.
        assertFalse(
            descriptionInfoFieldIsFullWidth(
                field("فرمت", "mkv, mp4, avi, mov, wmv")
            )
        )
        // Even a very long container list never takes a
        // full row alone: it wraps in its half cell and
        // still pairs with the next short fact.
        val longFormat = field(
            "فرمت",
            "mkv, mp4, avi, mov, wmv, flv, webm, m4v, ts, " +
                "mpg, mpeg, 3gp, ogv, rmvb, vob, asf, divx"
        )
        assertFalse(descriptionInfoFieldIsFullWidth(longFormat))
        val longRows = descriptionInfoRows(
            listOf(longFormat, field("امتیاز", "۸٫۱/۱۰"))
        )
        assertEquals(listOf("فرمت", "امتیاز"), labels(longRows[0]))
        // The partner search is not capped at a few fields:
        // many full-width rows between format and the next
        // short fact still pair.
        val farRows = descriptionInfoRows(
            listOf(field("فرمت", "mkv")) +
                (1..6).map {
                    field(
                        "سایر عناوین",
                        "A Very Long Alternative Title, Number $it, " +
                            "With Even More Words After It"
                    )
                } +
                field("امتیاز", "۸٫۱/۱۰")
        )
        assertEquals(listOf("فرمت", "امتیاز"), labels(farRows[0]))
    }

    @Test
    fun fullWidthRulesAndFontScaleDegrade() {
        assertTrue(
            descriptionInfoFieldIsFullWidth(
                field("نام اصلی", "Better Call Saul")
            )
        )
        assertTrue(
            descriptionInfoFieldIsFullWidth(
                field("رتبه", "رتبه ۸۳ از ۲۵۰ سریال برتر")
            )
        )
        assertTrue(
            descriptionInfoFieldIsFullWidth(
                field(
                    "زیرنویس و دوبله",
                    "زیرنویس چسبیده پارسی + دوبله پارسی"
                )
            )
        )
        assertTrue(
            descriptionInfoFieldIsFullWidth(
                field("سایر عناوین", "Other Title")
            )
        )
        assertTrue(
            descriptionInfoFieldIsFullWidth(
                field("یادداشت", "یادداشت")
            )
        )
        // Short facts pair at the default font size…
        assertFalse(
            descriptionInfoFieldIsFullWidth(
                field("شبکه", "ای‌ام‌سی · AMC")
            )
        )
        assertFalse(
            descriptionInfoFieldIsFullWidth(
                field(
                    AVERAGE_EPISODE_DURATION_LABEL_EN, "54m"
                )
            )
        )
        // …a long value degrades to full-width…
        assertTrue(
            descriptionInfoFieldIsFullWidth(
                field(
                    "محصول کشور",
                    "آمریکا، انگلستان، کانادا، استرالیا، آلمان"
                )
            )
        )
        // …and a larger font scale lowers the budget.
        val medium = field("زبان", "انگلیسی، فرانسوی، آلمانی، اسپانیایی")
        assertFalse(descriptionInfoFieldIsFullWidth(medium, 1f))
        assertTrue(descriptionInfoFieldIsFullWidth(medium, 1.6f))
    }

    @Test
    fun averageFoldsInAfterEpisodeCountWithoutDuplicating() {
        val base = listOf(
            field("نام اصلی سریال", "Breaking Bad"),
            field("نام پارسی سریال", "بریکینگ بد"),
            field("تعداد قسمت ها", "۶۲ قسمت"),
            field("مدت زمان", "۴۹ دقیقه"),
            field("فرمت", "mkv")
        )
        val folded = withAverageEpisodeDuration(
            base, 54,
            AVERAGE_EPISODE_DURATION_LABEL_FA, "۵۴ دقیقه"
        )
        // Provider مدت زمان relabelled, not duplicated; the
        // average sits right after the episode count (its
        // copy-text position too).
        assertEquals(
            listOf(
                "نام اصلی سریال", "نام پارسی سریال",
                "تعداد قسمت ها",
                AVERAGE_EPISODE_DURATION_LABEL_FA, "فرمت"
            ),
            labels(folded)
        )
        assertEquals("۵۴ دقیقه", folded[3].value)

        // No provider duration: inserted after episode count.
        val inserted = withAverageEpisodeDuration(
            base.filterNot { it.label == "مدت زمان" }, 54,
            AVERAGE_EPISODE_DURATION_LABEL_EN, "54m"
        )
        assertEquals(
            AVERAGE_EPISODE_DURATION_LABEL_EN, inserted[3].label
        )

        // Unknown average changes nothing.
        assertEquals(
            base,
            withAverageEpisodeDuration(
                base, null,
                AVERAGE_EPISODE_DURATION_LABEL_FA, ""
            )
        )
        assertEquals(
            base,
            withAverageEpisodeDuration(
                base, 0,
                AVERAGE_EPISODE_DURATION_LABEL_FA, "۰ دقیقه"
            )
        )
    }

    @Test
    fun averageInCopyTextAfterEpisodeCount() {
        val fields = withAverageEpisodeDuration(
            listOf(
                field("نام اصلی سریال", "Breaking Bad"),
                field("تعداد قسمت ها", "62 قسمت"),
                field("فرمت", "mkv")
            ),
            54, AVERAGE_EPISODE_DURATION_LABEL_FA, "۵۴ دقیقه"
        )
        val copied = buildDescriptionCopyText(
            title = "Breaking Bad",
            fields = fields,
            plot = "",
            plotHeading = "خلاصه سریال",
            language = "fa"
        )
        val lines = copied.lines()
        val episodeAt = lines.indexOfFirst {
            it.startsWith("تعداد قسمت ها:")
        }
        val averageAt = lines.indexOfFirst {
            it.startsWith("$AVERAGE_EPISODE_DURATION_LABEL_FA:")
        }
        assertTrue(episodeAt >= 0)
        assertEquals(episodeAt + 1, averageAt)
        assertTrue(lines[averageAt].contains("۵۴ دقیقه"))
    }

    @Test
    fun subtitleDubBreakGuardKeepsLastWordWithItsPair() {
        val guarded = subtitleDubBreakGuard(
            "زیرنویس چسبیده پارسی + دوبله پارسی"
        )
        // Non-breaking space before each segment's last word:
        // «پارسی» can no longer orphan on its own line.
        assertEquals(
            "زیرنویس چسبیده\u00A0پارسی + دوبله\u00A0پارسی",
            guarded
        )
        assertEquals(
            "زیرنویس چسبیده\u00A0پارسی",
            subtitleDubBreakGuard("زیرنویس چسبیده پارسی")
        )
        assertEquals("دوبله", subtitleDubBreakGuard("دوبله"))
    }

    @Test
    fun singleNameRowPullsExpandedFactsUpToThreeRows() {
        // Before Sunrise shape: only the original name is a
        // collapsed fact; rank/awards/subtitle/other titles
        // are expanded-only. The card must not collapse to
        // the single name row behind the toggle.
        val fields = orderDescriptionInfoFields(
            listOf(
                field("نام اصلی", "Before Sunrise 1995"),
                field("رتبه", "رتبه ۲۳۷ از ۲۵۰ فیلم برتر"),
                field("جوایز", "نامزد دریافت ۱ جایزه اسکار"),
                field("زیرنویس و دوبله", "زیرنویس چسبیده پارسی"),
                field("سایر عناوین", "پیش از غروب ۲۰۰۴")
            )
        )
        val (collapsed, extra) =
            splitDescriptionInfoFields(fields, isSeries = false)
        assertEquals(
            listOf("نام اصلی", "رتبه", "جوایز"),
            labels(collapsed)
        )
        assertEquals(
            listOf("زیرنویس و دوبله", "سایر عناوین"),
            labels(extra)
        )
    }

    @Test
    fun shortFactBeforeLongValuePullsPartnerForward() {
        // Jumanji shape: تاریخ انتشار alone in its row
        // because the next field (a long زبان list) is
        // full-width; زیرنویس و دوبله fits a half card and
        // pairs with the date instead.
        val fields = orderDescriptionInfoFields(
            listOf(
                field("نام اصلی", "Jumanji: Welcome to the Jungle"),
                field("نام پارسی", "جومانجی: به جنگل خوش آمدید"),
                field("تاریخ انتشار", "۲۰۱۷"),
                field(
                    "زبان",
                    "چسبیده فارسی، انگلیسی | زیرنویس چسبیده فارسی: دارد"
                ),
                field("زیرنویس و دوبله", "زیرنویس چسبیده پارسی"),
                field(
                    "یادداشت",
                    "برای تماشای تمام قسمت‌های فیلم این کلمه را سرچ کنید: Jumanji"
                )
            )
        )
        val rows = descriptionInfoRows(fields)
        assertEquals(
            listOf("تاریخ انتشار", "زیرنویس و دوبله"),
            rows[1].map { it.label }
        )
        assertEquals(listOf("زبان"), rows[2].map { it.label })
    }

    @Test
    fun loneLanguageMoveDoesNotDropCardBelowThreeRows() {
        // Sherlock shape: names, average|status, language
        // stranded alone with no partner (awards too long,
        // subtitle/dub keeps its expanded pairing). Moving
        // language to the end must pull awards up so the
        // collapsed card stays three rows, not two.
        val fields = orderDescriptionInfoFields(
            listOf(
                field("نام اصلی سریال", "Sherlock"),
                field("نام پارسی", "شرلوک"),
                field("مدت میانگین هر قسمت", "۱ ساعت و ۲۹ دقیقه"),
                field("وضعیت سریال", "تمدید شده است"),
                field(
                    "جوایز",
                    "نامزد و برنده جوایز متعددی همچون جایزه امی، " +
                        "جایزه گلدن گلوب و بفتا شد؛ برنده جایزه پیبادی شد"
                ),
                field(
                    "زیرنویس و دوبله",
                    "دوبله پارسی + زیرنویس چسبیده پارسی"
                ),
                field("زبان", "انگلیسی")
            )
        )
        val (collapsed, extra) =
            splitDescriptionInfoFields(fields, isSeries = true)
        assertEquals(
            listOf(
                "نام اصلی سریال", "نام پارسی",
                "مدت میانگین هر قسمت", "وضعیت سریال", "جوایز"
            ),
            labels(collapsed)
        )
        assertEquals(
            listOf("زیرنویس و دوبله", "زبان"),
            labels(extra)
        )
    }
}
