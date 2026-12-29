package com.namaplay.app.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round 132, slice B — cast photo source chain after IMDb's
 * removal: fa Wikipedia -> the fa article's English langlink
 * -> en Wikipedia -> TVMaze (Latin names as written, Persian
 * names under the langlink title). These tests pin the
 * langlink URL/parser guards, the TVMaze candidate name, the
 * v3 cache, and that no IMDb/Amazon photo source remains.
 */
class PersonPhotoFallbackTest {

    private fun source(path: String): String {
        val candidates = listOf(File(path), File("app/$path"), File("../$path"))
        return candidates.first { it.exists() }.readText()
    }

    private val personPhoto by lazy {
        source(
            "src/main/java/com/namaplay/app/data/repository/" +
                "PersonPhoto.kt"
        )
    }

    // ---- Langlink query ----

    @Test
    fun langlinkUrlAsksFaForEnglishTitles() {
        val url = wikipediaEnglishLanglinkUrl(
            listOf("اصغر فرهادی", "تام کروز")
        )
        assertTrue(url.startsWith("https://fa.wikipedia.org/w/api.php?"))
        assertTrue(url.contains("prop=langlinks%7Cpageprops"))
        assertTrue(url.contains("lllang=en"))
        assertTrue(url.contains("lllimit=500"))
        assertTrue(url.contains("redirects=1"))
    }

    @Test
    fun langlinkParsesEnglishTitle() {
        val json = """
        {"query":{"pages":[
          {"pageid":1,"title":"اصغر فرهادی",
           "langlinks":[{"lang":"en","title":"Asghar Farhadi"}]},
          {"pageid":2,"title":"بازیگر گمنام",
           "langlinks":[{"lang":"de","title":"Unbekannt"}]},
          {"title":"بدون مقاله","missing":true}
        ]}}
        """.trimIndent()
        assertEquals(
            mapOf("اصغر فرهادی" to "Asghar Farhadi"),
            wikipediaEnglishTitlesFromJson(
                json,
                listOf("اصغر فرهادی", "بازیگر گمنام", "بدون مقاله")
            )
        )
    }

    @Test
    fun langlinkKeepsQualifierAndFollowsRedirects() {
        // The fa article disambiguating («John Smith
        // (actor)») is kept for the en query; a normalised /
        // redirected fa title still maps back to the credit.
        val json = """
        {"query":{
          "normalized":[{"from":"جان اسمیت","to":"جان اسمیت"}],
          "redirects":[{"from":"جان اسمیت","to":"جان اسمیت (بازیگر)"}],
          "pages":[
            {"pageid":1,"title":"جان اسمیت (بازیگر)",
             "langlinks":[{"lang":"en",
               "title":"John Smith (actor)"}]}
          ]}}
        """.trimIndent()
        // Redirect to a differently-titled page is a
        // different topic: no bridge is built from it.
        assertTrue(
            wikipediaEnglishTitlesFromJson(json, listOf("جان اسمیت"))
                .isEmpty()
        )
        val direct = """
        {"query":{"pages":[
          {"pageid":1,"title":"جان اسمیت",
           "langlinks":[{"lang":"en",
             "title":"John Smith (actor)"}]}
        ]}}
        """.trimIndent()
        assertEquals(
            mapOf("جان اسمیت" to "John Smith (actor)"),
            wikipediaEnglishTitlesFromJson(direct, listOf("جان اسمیت"))
        )
    }

    @Test
    fun langlinkRejectsDisambiguationAndListPages() {
        val json = """
        {"query":{"pages":[
          {"pageid":1,"title":"محمد رضایی",
           "pageprops":{"disambiguation":""},
           "langlinks":[{"lang":"en","title":"Mohammad Rezaei"}]},
          {"pageid":2,"title":"فهرست بازیگران",
           "langlinks":[{"lang":"en","title":"List of actors"}]}
        ]}}
        """.trimIndent()
        assertTrue(
            wikipediaEnglishTitlesFromJson(
                json, listOf("محمد رضایی", "فهرست بازیگران")
            ).isEmpty()
        )
        assertTrue(
            wikipediaEnglishTitlesFromJson("{}", listOf("اصغر فرهادی"))
                .isEmpty()
        )
        assertTrue(
            wikipediaEnglishTitlesFromJson(
                "not json", listOf("اصغر فرهادی")
            ).isEmpty()
        )
    }

    // ---- TVMaze candidate from the langlink title ----

    @Test
    fun tvmazeCandidateDropsQualifier() {
        assertEquals("Asghar Farhadi", tvmazeCandidateName("Asghar Farhadi"))
        assertEquals(
            "John Smith", tvmazeCandidateName("John Smith (actor)")
        )
        assertNull(tvmazeCandidateName("اصغر فرهادی"))
        assertNull(tvmazeCandidateName("(actor)"))
        assertNull(tvmazeCandidateName("  "))
    }

    // ---- Chain shape: no IMDb, cache v3, order ----

    @Test
    fun chainIsWikipediaLanglinkThenTvmazeOnly() {
        // IMDb/Amazon is gone as a photo source.
        assertFalse(personPhoto.contains("m.media-amazon.com"))
        assertFalse(personPhoto.contains("media-imdb"))
        assertFalse(personPhoto.contains("ImdbRepository"))
        // The endpoint path, not the word: a comment names the
        // removed IMDb suggestion endpoint as history.
        assertFalse(personPhoto.contains("suggestion/"))
        // Cache bumped so v2 IMDb URLs / pre-langlink
        // negatives never serve again.
        assertTrue(personPhoto.contains("person-photo-cache-v5.json"))
        assertFalse(personPhoto.contains("person-photo-cache-v2.json"))
        // Order in the resolver: Wikipedia, langlink bridge,
        // en Wikipedia, then capped TVMaze.
        val wiki = personPhoto.indexOf("wikipediaPersonPhotoUrl(lang, chunk)")
        val langlink = personPhoto.indexOf("wikipediaEnglishLanglinkUrl(chunk)")
        val english = personPhoto.indexOf(
            "wikipediaPersonPhotoUrl(\"en\", chunk)"
        )
        val tvmaze = personPhoto.indexOf("tvmazePersonSearchUrl(candidate)")
        assertTrue(wiki in 0 until langlink)
        assertTrue(langlink < english)
        assertTrue(english < tvmaze)
        assertTrue(personPhoto.contains("TVMAZE_LOOKUP_CAP"))
        // The Imdb.kt photo source file itself is deleted.
        val imdbFile = listOf(
            File(
                "src/main/java/com/namaplay/app/data/" +
                    "repository/Imdb.kt"
            ),
            File(
                "app/src/main/java/com/namaplay/app/data/" +
                    "repository/Imdb.kt"
            )
        )
        assertTrue(imdbFile.none { it.exists() })
    }

    @Test
    fun noticesCreditRemainingSourcesOnly() {
        val notices = source("../THIRD_PARTY_NOTICES.md")
        val notice = source("../NOTICE")
        for (text in listOf(notices, notice)) {
            assertTrue(text.contains("Wikipedia"))
            assertTrue(text.contains("Wikimedia"))
            assertTrue(text.contains("TVMaze"))
            assertFalse(text.contains("m.media-amazon.com"))
            assertFalse(text.contains("media-imdb"))
        }
    }
}
