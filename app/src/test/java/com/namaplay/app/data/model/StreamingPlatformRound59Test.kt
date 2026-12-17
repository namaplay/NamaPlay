package com.namaplay.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 59 items 11/13/14: network list redesigned by measured
 * popularity (empty Crunchyroll/Discovery+/DAZN removed, missing
 * popular networks added), Persian display names in fa UI,
 * matching still on original names. Round 60 item 7: fa display
 * is Persian + English together («نتفلیکس · Netflix»); en is
 * English only.
 */
class StreamingPlatformRound59Test {

    @Test
    fun `empty networks removed, popular missing networks added`() {
        val ids = StreamingPlatforms.all.map { it.id }
        assertFalse("crunchyroll" in ids)
        assertFalse("discovery-plus" in ids)
        assertFalse("dazn" in ids)
        for (id in listOf(
            "tencent-video", "iqiyi", "mango-tv", "youku", "bbc", "tvn",
            "showtime", "starz", "itv", "channel-4", "abc", "cbs", "nbc"
        )) {
            assertTrue("$id must be offered", id in ids)
        }
        // Ordered by measured popularity: Netflix first, the
        // one-title networks (RTL+/MUBI) last.
        assertEquals("netflix", ids.first())
        assertEquals(listOf("rtl-plus", "mubi"), ids.takeLast(2))
        assertEquals(ids.distinct(), ids)
    }

    @Test
    fun `every network has a Persian display name`() {
        for (platform in StreamingPlatforms.all) {
            assertTrue(platform.persianName.isNotBlank())
            // Round 60 item 7: fa = Persian + English together.
            assertEquals(
                "${platform.persianName} · ${platform.latinName}",
                platform.displayName("fa")
            )
            assertEquals(platform.latinName, platform.displayName("en"))
        }
        assertEquals(
            "نتفلیکس · Netflix",
            StreamingPlatforms.platform("netflix")!!.displayName("fa")
        )
        assertEquals(
            "کانال ۴ · Channel 4",
            StreamingPlatforms.platform("channel-4")!!.displayName("fa")
        )
        assertEquals(
            "Netflix",
            StreamingPlatforms.platform("netflix")!!.displayName("en")
        )
    }

    @Test
    fun `matching still works on original names`() {
        assertEquals(
            setOf("netflix"),
            StreamingPlatforms.platformsIn("پخش از شبکه: Netflix")
        )
        assertEquals(
            setOf("tencent-video", "iqiyi"),
            StreamingPlatforms.platformsIn("شبکه پخش: Tencent Video , iQiyi")
        )
        assertEquals(
            setOf("bbc"),
            StreamingPlatforms.platformsIn("پخش از شبکه: BBC One")
        )
        assertEquals(
            setOf("hbo-max"),
            StreamingPlatforms.platformsIn("پخش از شبکه: HBO")
        )
        // Whole-token equality: no substring false positives.
        assertTrue(
            StreamingPlatforms.platformsIn(
                "ستارگان: Max Greenfield, Sky Katz\nخلاصه: در جنگل‌های آمازون"
            ).isEmpty()
        )
        // Bare "disney" / "paramount" are distinct networks.
        assertTrue(
            StreamingPlatforms.platformsIn("پخش از شبکه: Disney").isEmpty()
        )
        assertTrue(
            StreamingPlatforms.platformsIn("پخش از شبکه: Paramount Network")
                .isEmpty()
        )
    }

    @Test
    fun `details network list displays Persian in fa, original in en`() {
        // Round 60 item 7: Persian + English together in fa.
        assertEquals(
            "نتفلیکس · Netflix، اچ‌بی‌او · HBO",
            StreamingPlatforms.displayNetworkList("Netflix، HBO", "fa")
        )
        assertEquals(
            "اچ‌بی‌او مکس · HBO Max",
            StreamingPlatforms.displayNetworkList("HBO Max", "fa")
        )
        // A token more specific than the platform keeps its own
        // English form ("BBC One", not just "BBC").
        assertEquals(
            "بی‌بی‌سی وان · BBC One",
            StreamingPlatforms.displayNetworkList("BBC One", "fa")
        )
        // A Persian-written token still gains its English name.
        assertEquals(
            "نتفلیکس · Netflix",
            StreamingPlatforms.displayNetworkList("نتفلیکس", "fa")
        )
        // Unknown networks pass through, never dropped.
        assertEquals(
            "نتفلیکس · Netflix، Some Obscure TV",
            StreamingPlatforms.displayNetworkList("Netflix, Some Obscure TV", "fa")
        )
        assertEquals(
            "Netflix، HBO",
            StreamingPlatforms.displayNetworkList("Netflix، HBO", "en")
        )
    }
}
