package com.namaplay.app.components

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Round 67, item 2 — Jason (screenshot 3): the رتبه card read
 * «سریال برتر دنیا ۲۵۰»; it must read «۲۵۰ سریال برتر دنیا», number
 * first.
 *
 * Two shapes are pinned here:
 *  - the extracted no-rank clause ("جزء 250 سریال برتر دنیا") is
 *    stored number-first ("250 سریال برتر دنیا"); the card renders
 *    Persian ranking values as an RTL paragraph so the number stays
 *    first on screen (display fix in DescriptionFieldCard — the old
 *    forced-LTR block put it last);
 *  - a provider-labelled line whose value carries the number last
 *    ("رتبه: سریال برتر دنیا 250") is reordered in the merge funnel
 *    (normalizeRankingValue), for movies/series/animation and any
 *    total/scope.
 *
 * Rank-bearing values ("رتبه 85 از 250 فیلم برتر IMDB") are unchanged.
 */
class ParserRound67RankOrderTest {

    private fun syntheticDescription(tailLine: String): String =
        "نام اصلی: Test\n\nژانر : درام\n\nخلاصه داستان :\n\n" +
            "یک داستان کوتاه درباره یک اثر.\n\n\nزیرنویس چسبیده پارسی\n\n\n$tailLine"

    private fun rankingOf(tailLine: String): List<String> =
        parseDescriptionSections(syntheticDescription(tailLine)).fields
            .filter { it.label == "رتبه" }.map { it.value }

    @Test
    fun extractedNoRankClauseIsNumberFirst() {
        assertEquals(
            listOf("250 سریال برتر دنیا"),
            rankingOf("جزء 250 سریال برتر دنیا")
        )
        assertEquals(
            listOf("250 فیلم برتر دنیا"),
            rankingOf("جزو ۲۵۰ فیلم برتر دنیا")
        )
        assertEquals(
            listOf("100 فیلم برتر جهان"),
            rankingOf("در بین 100 فیلم برتر جهان")
        )
    }

    @Test
    fun labelledTrailingNumberIsReorderedNumberFirst() {
        // Jason's screenshot shape, series + movie, fa and ascii digits.
        assertEquals(
            listOf("250 سریال برتر دنیا"),
            rankingOf("رتبه: سریال برتر دنیا ۲۵۰")
        )
        assertEquals(
            listOf("250 فیلم برتر دنیا"),
            rankingOf("رتبه: فیلم برتر دنیا 250")
        )
        // Any total, other scopes, no kind word, جزء prefix kept out.
        assertEquals(
            listOf("100 برتر جهان"),
            rankingOf("رتبه: برتر جهان 100")
        )
        assertEquals(
            listOf("50 انیمیشن برتر تاریخ سینما"),
            rankingOf("رتبه: انیمیشن برتر تاریخ سینما 50")
        )
        assertEquals(
            listOf("250 سریال برتر"),
            rankingOf("رتبه: سریال برتر 250")
        )
    }

    @Test
    fun rankBearingValuesUnchanged() {
        assertEquals(
            listOf("رتبه 85 از 250 فیلم برتر IMDB"),
            rankingOf("جز ۲۵۰ فیلم برتر IMDB با رتبه ۸۵")
        )
        assertEquals(
            listOf("رتبه 131 از 250 سریال برتر"),
            rankingOf("رتبه 131 از 250 سریال برتر")
        )
    }
}
