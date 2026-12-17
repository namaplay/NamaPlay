package com.namaplay.app.data.repository

import com.namaplay.app.data.model.Country
import org.junit.Assert.assertEquals
import org.junit.Test

/** Round 68, item 2 — Jason: «در همه قسمت های مربوطه به جای
 * آذربایجان، میتونه ایران اول نمایش داده بشه؟» Iran heads every
 * displayed country list instead of Azerbaijan, the rest of the
 * order unchanged. [CountryNames.iranFirst] is the one stable
 * partition both list sources apply (CountryRepository for the
 * catalogue lists — Search flag rows, filter country options;
 * LiveTvViewModel for the Live TV country picker). */
class IranFirstRound68Test {

    @Test fun `catalogue order - Iran first, rest in server order`() {
        // Server order is Persian alphabetical: آذربایجان first.
        val server = listOf(
            Country(1, "آذربایجان", ""),
            Country(2, "آرژانتین", ""),
            Country(3, "آلمان", ""),
            Country(35, "ایران", ""),
            Country(4, "ژاپن", "")
        )
        val result = CountryNames.iranFirst(server) { it.title }
        assertEquals(
            listOf("ایران", "آذربایجان", "آرژانتین", "آلمان", "ژاپن"),
            result.map { it.title })
        // Same entries, ids untouched (navigation/filter ids stable).
        assertEquals(server.map { it.id }.toSet(), result.map { it.id }.toSet())
        assertEquals(35, result.first().id)
    }

    @Test fun `live tv picker order - Iran first, rest alphabetical`() {
        val sorted = listOf(
            "Afghanistan", "Azerbaijan", "Germany", "International",
            "Iran", "Japan", "Undefined"
        )
        assertEquals(
            listOf("Iran", "Afghanistan", "Azerbaijan", "Germany",
                "International", "Japan", "Undefined"),
            CountryNames.iranFirst(sorted) { it })
    }

    @Test fun `already first stays put`() {
        val list = listOf("ایران", "آذربایجان", "ژاپن")
        assertEquals(list, CountryNames.iranFirst(list) { it })
    }

    @Test fun `no Iran - order untouched`() {
        val list = listOf("آذربایجان", "آلمان", "ژاپن")
        assertEquals(list, CountryNames.iranFirst(list) { it })
        assertEquals(
            emptyList<String>(),
            CountryNames.iranFirst(emptyList<String>()) { it })
    }

    @Test fun `lookalikes are not Iran`() {
        // ایرانشهر / Iraq must not jump the queue (isIranName is exact).
        val list = listOf("آذربایجان", "ایرانشهر", "Iraq", "ایران")
        assertEquals(
            listOf("ایران", "آذربایجان", "ایرانشهر", "Iraq"),
            CountryNames.iranFirst(list) { it })
    }

    @Test fun `idempotent - applying twice changes nothing`() {
        // The filter options receive the repository list; if a
        // consumer partitions again the result must be identical.
        val once = CountryNames.iranFirst(
            listOf("آذربایجان", "ایران", "ژاپن")) { it }
        assertEquals(once, CountryNames.iranFirst(once) { it })
    }
}
