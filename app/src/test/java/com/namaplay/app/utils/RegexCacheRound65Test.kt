package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 65 (item 4) — [cachedRegex] must be a drop-in
 * replacement for the [Regex] constructor: same pattern and
 * options match identically, each distinct pattern compiles
 * once, and different options never share an instance.
 */
class RegexCacheRound65Test {

    @Test
    fun samePatternAndOptionsReturnSameInstance() {
        assertSame(cachedRegex("""\d+"""), cachedRegex("""\d+"""))
        assertSame(
            cachedRegex("abc", RegexOption.IGNORE_CASE),
            cachedRegex("abc", RegexOption.IGNORE_CASE)
        )
    }

    @Test
    fun differentOptionsDoNotShareInstance() {
        assertNotSame(cachedRegex("abc"), cachedRegex("abc", RegexOption.IGNORE_CASE))
        assertTrue(cachedRegex("abc", RegexOption.IGNORE_CASE).matches("ABC"))
        assertTrue(!cachedRegex("abc").matches("ABC"))
    }

    @Test
    fun matchingBehaviourMatchesPlainRegex() {
        val pattern = """(?<![\u0600-\u06FF])(نام اصلی|نام)\s*[:：]"""
        val text = "نام اصلی: The Shawshank Redemption"
        assertEquals(
            Regex(pattern).find(text)?.value,
            cachedRegex(pattern).find(text)?.value
        )
        assertEquals(
            Regex("""\s+""").split("a  b c"),
            cachedRegex("""\s+""").split("a  b c")
        )
    }
}
