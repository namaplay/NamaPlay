package com.namaplay.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.namaplay.app.components.headerDiscBorderColor
import com.namaplay.app.components.headerDiscFill
import com.namaplay.app.data.model.EnglishFontType
import com.namaplay.app.data.model.FontSettings
import com.namaplay.app.data.model.FontType
import com.namaplay.app.ui.search.InstantSearchLogic
import com.namaplay.app.ui.theme.ThemeSettings
import com.namaplay.app.ui.theme.VisualStyle
import com.namaplay.app.ui.theme.colorOptions
import com.namaplay.app.ui.theme.contrastRatio
import com.namaplay.app.ui.theme.defaultPrimaryColor
import com.namaplay.app.ui.theme.defaultSecondaryColor
import com.namaplay.app.ui.theme.normalizeStoredThemeColors
import com.namaplay.app.ui.theme.readableAccent
import com.namaplay.app.ui.theme.supportedThemeColor
import com.namaplay.app.utils.BackupUtils
import com.namaplay.app.utils.HeaderOrderLogic
import com.namaplay.app.utils.SettingsDestination
import com.namaplay.app.utils.SettingsSearchIndex
import com.namaplay.app.utils.StorageUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fresh-install defaults, header disc and instant search:
 *  - default header order puts the logo immediately before the
 *    app name in reading order, saved orders untouched;
 *  - fresh fonts are Vazirmatn (fa) + Inter (en), the fresh
 *    primary accent is indigo and the fresh secondary is slate,
 *    while explicitly saved choices survive;
 *  - the language/theme disc draws in every visual style;
 *  - instant search defaults on (the previous behaviour), off
 *    waits for an explicit submit, and it round-trips through
 *    backup + the settings-search index.
 */
class FreshDefaultsHeaderDiscInstantSearchTest {

    // ---- Header logo beside the app name ----

    @Test fun `fresh header order puts logo immediately before the app name`() {
        assertEquals(
            listOf("logo", "title", "language", "theme"),
            HeaderOrderLogic.DEFAULT_ORDER
        )
        // No saved order at all resolves to the same default.
        assertEquals(
            HeaderOrderLogic.DEFAULT_ORDER,
            HeaderOrderLogic.sanitize(emptyList())
        )
    }

    @Test fun `logo is right of the name in persian and left of it in english`() {
        val widths = HeaderOrderLogic.elementWidths(
            titlePx = 120f, logoPx = 48f, buttonPx = 40f)
        val starts = HeaderOrderLogic.slotStarts(
            HeaderOrderLogic.DEFAULT_ORDER, widths,
            clusterGapPx = 8f, widthPx = 360f)
        fun physical(id: String, rtl: Boolean) = HeaderOrderLogic.physicalX(
            starts.getValue(id), widths.getValue(id), 360f, rtl)
        // English (LTR): logo at the left edge, name right after it.
        assertEquals(0f, physical("logo", rtl = false), 0.001f)
        assertEquals(56f, physical("title", rtl = false), 0.001f)
        // Persian (RTL): logo flush right, name immediately to its left.
        assertEquals(360f - 48f, physical("logo", rtl = true), 0.001f)
        assertEquals(
            360f - 48f - 8f - 120f, physical("title", rtl = true), 0.001f)
    }

    @Test fun `a saved header order is preserved exactly`() {
        val saved = listOf("title", "theme", "logo", "language")
        assertEquals(saved, HeaderOrderLogic.sanitize(saved))
        assertEquals(
            saved,
            HeaderOrderLogic.sanitize(
                HeaderOrderLogic.decode(HeaderOrderLogic.encode(saved)))
        )
    }

    // ---- Fresh font defaults ----

    @Test fun `fresh font defaults are vazirmatn for persian and inter for english`() {
        assertEquals(FontType.VAZIRMATN, FontSettings().fontType)
        assertEquals(EnglishFontType.INTER, FontSettings().englishFontType)
        assertEquals(FontSettings(), FontSettings.DEFAULT)
    }

    @Test fun `explicitly saved font choices survive decoding`() {
        // A user who deliberately picked the system font keeps it.
        val savedSystem = StorageUtils.savedJson.decodeFromString<FontSettings>(
            """{"fontType":"DEFAULT","englishFontType":"DEFAULT"}""")
        assertEquals(FontType.DEFAULT, savedSystem.fontType)
        assertEquals(EnglishFontType.DEFAULT, savedSystem.englishFontType)
        // Any other explicit pair is likewise untouched.
        val savedOther = StorageUtils.savedJson.decodeFromString<FontSettings>(
            """{"fontType":"SAMIM","englishFontType":"LATO"}""")
        assertEquals(FontType.SAMIM, savedOther.fontType)
        assertEquals(EnglishFontType.LATO, savedOther.englishFontType)
        // Only an absent field lands on the fresh default.
        val absent = StorageUtils.savedJson.decodeFromString<FontSettings>("{}")
        assertEquals(FontType.VAZIRMATN, absent.fontType)
        assertEquals(EnglishFontType.INTER, absent.englishFontType)
    }

    // ---- Fresh visual style default ----

    @Test fun `fresh visual style is neon glass not plain default`() {
        assertEquals(VisualStyle.NEON_GLASS, ThemeSettings().style)
        // Absent/unknown stored style (first launch) too…
        assertEquals(VisualStyle.NEON_GLASS, VisualStyle.fromStored(null))
        assertEquals(VisualStyle.NEON_GLASS, VisualStyle.fromStored("?"))
        // …while an explicitly saved style is kept.
        assertEquals(VisualStyle.DEFAULT, VisualStyle.fromStored("DEFAULT"))
        assertEquals(VisualStyle.GLASS, VisualStyle.fromStored("GLASS"))
    }

    // ---- Fresh accent default ----

    @Test fun `fresh accent default is indigo primary and slate secondary`() {
        assertEquals(Color(0xFF4F46E5), defaultPrimaryColor)
        assertEquals(Color(0xFF536878), defaultSecondaryColor)
        assertEquals(defaultPrimaryColor, colorOptions.first())
        assertEquals(defaultSecondaryColor, colorOptions[2])
        // Absent stored colours resolve to the fresh default.
        var persisted = false
        val (primary, secondary) = normalizeStoredThemeColors(null, null) { _, _ ->
            persisted = true
        }
        assertEquals(defaultPrimaryColor, primary)
        assertEquals(defaultSecondaryColor, secondary)
        assertFalse(persisted)
    }

    @Test fun `a saved former purple accent is kept unchanged`() {
        val formerPurple = Color(0xFF838FDA)
        assertEquals(formerPurple, supportedThemeColor(formerPurple))
        var persisted = false
        val (primary, _) = normalizeStoredThemeColors(
            formerPurple.toArgb(), formerPurple.toArgb()) { _, _ ->
            persisted = true
        }
        assertEquals(formerPurple, primary)
        assertFalse("saved colour must not be rewritten", persisted)
    }

    @Test fun `a saved indigo secondary is kept not migrated to slate`() {
        // Existing installs that saved the old fresh secondary
        // (indigo) keep it exactly; slate is fresh-install only.
        val savedIndigo = Color(0xFF4F46E5)
        var persisted = false
        val (primary, secondary) = normalizeStoredThemeColors(
            savedIndigo.toArgb(), savedIndigo.toArgb()) { _, _ ->
            persisted = true
        }
        assertEquals(savedIndigo, primary)
        assertEquals(savedIndigo, secondary)
        assertFalse("saved secondary must not be rewritten", persisted)
    }

    @Test fun `indigo accent is readable in light dark and glass surfaces`() {
        // The surfaces NamaPlayTheme passes to readableAccent,
        // per mode/style (background, surface, surfaceVariant).
        val lightSurfaces = listOf(
            // DEFAULT light slate, then Glass, then Neon (unchanged).
            listOf(Color(0xFFF7F9FC), Color(0xFFFFFFFF), Color(0xFFE9EEF5)),
            listOf(Color(0xFFE5EEFA), Color(0x52F7FAFF), Color(0x5CDAE7F5)),
            listOf(Color(0xFFEAF0FF), Color(0x52F2F5FF), Color(0x5CDCE3F9))
        )
        val darkSurfaces = listOf(
            // DEFAULT dark slate, then Glass, then Neon (unchanged).
            listOf(Color(0xFF0B0E13), Color(0xFF1C2534), Color(0xFF2A3548)),
            listOf(Color(0xFF101624), Color(0x47273249), Color(0x52384560)),
            listOf(Color(0xFF060919), Color(0x47142039), Color(0x521C2A49))
        )
        for (surfaces in lightSurfaces) {
            val accent = readableAccent(defaultPrimaryColor, dark = false, surfaces)
            for (surface in surfaces) {
                assertTrue(
                    "light accent $accent on $surface",
                    contrastRatio(accent, surface) >= 4.5f)
            }
        }
        for (surfaces in darkSurfaces) {
            val accent = readableAccent(defaultPrimaryColor, dark = true, surfaces)
            for (surface in surfaces) {
                assertTrue(
                    "dark accent $accent on $surface",
                    contrastRatio(accent, surface) >= 4.5f)
            }
        }
        // White text on the raw indigo (filled buttons) is legible too.
        assertTrue(contrastRatio(Color.White, defaultPrimaryColor) >= 4.5f)
    }

    // ---- Language/theme header discs ----

    @Test fun `header disc draws in every visual style light and dark`() {
        for (style in VisualStyle.entries) {
            for (onSurface in listOf(Color.White, Color(0xFF1C1B1F))) {
                // With a known backing the disc is fully opaque
                // (no double-draw flash) in every style.
                val backing = if (onSurface == Color.White)
                    Color(0xFF1C2534) else Color(0xFFFFFFFF)
                val disc = headerDiscFill(style, onSurface, backing)
                assertEquals("$style disc alpha", 1f, disc.alpha, 0.001f)
                // The disc is visibly distinct from its backing.
                assertTrue(
                    "$style disc distinct from backing",
                    contrastRatio(disc, backing) > 1.05f)
                // Without a backing (Search headers) it is the
                // translucent tonal fill, still drawn. Packed sRGB
                // alpha is 8-bit, so 0.08 quantizes to 20/255 =
                // 0.0784 (and the 0.15 edge to 38/255 = 0.1490):
                // the tolerance must cover that quantization step,
                // not demand the unquantized float.
                val floating = headerDiscFill(style, onSurface, null)
                assertEquals(0.08f, floating.alpha, 0.005f)
                // The defining edge is present in both modes.
                assertEquals(
                    0.15f, headerDiscBorderColor(onSurface).alpha, 0.005f)
            }
        }
    }

    // ---- Instant search ----

    @Test fun `instant search defaults on preserving search while typing`() {
        assertTrue(StorageUtils.INSTANT_SEARCH_DEFAULT)
        assertEquals(
            InstantSearchLogic.QueryChangeAction.DEBOUNCED_SEARCH,
            InstantSearchLogic.onQueryChanged(
                instantSearchEnabled = true, trimmedQuery = "avatar")
        )
        assertEquals(300L, InstantSearchLogic.DEBOUNCE_MS)
    }

    @Test fun `instant search off waits for an explicit submit`() {
        assertEquals(
            InstantSearchLogic.QueryChangeAction.WAIT_FOR_SUBMIT,
            InstantSearchLogic.onQueryChanged(
                instantSearchEnabled = false, trimmedQuery = "avatar")
        )
        // A filter tap must not search unsubmitted text either.
        assertFalse(InstantSearchLogic.filterChangeMaySearch(
            instantSearchEnabled = false, hasSearched = true))
        assertTrue(InstantSearchLogic.filterChangeMaySearch(
            instantSearchEnabled = true, hasSearched = true))
        assertFalse(InstantSearchLogic.filterChangeMaySearch(
            instantSearchEnabled = true, hasSearched = false))
    }

    @Test fun `clearing the query clears in both instant modes`() {
        for (enabled in listOf(true, false)) {
            assertEquals(
                InstantSearchLogic.QueryChangeAction.CLEAR,
                InstantSearchLogic.onQueryChanged(enabled, "")
            )
        }
    }

    @Test fun `instant search backup field round trips and absence keeps current`() {
        assertEquals(false, InstantSearchLogic.resolveBackup(false, current = true))
        assertEquals(true, InstantSearchLogic.resolveBackup(true, current = false))
        assertEquals(false, InstantSearchLogic.resolveBackup(null, current = false))
        assertEquals(true, InstantSearchLogic.resolveBackup(null, current = true))

        val encoded = BackupUtils.encodeBackupData(
            BackupUtils.BackupData(
                preferences = BackupUtils.BackupPreferences(
                    instantSearchEnabled = false)
            )
        )
        assertTrue(encoded.contains("\"instantSearchEnabled\": false"))
        val parsed = BackupUtils.parseBackupData(encoded)
        assertTrue(parsed is BackupUtils.BackupParseResult.Ok)
        assertEquals(
            false,
            (parsed as BackupUtils.BackupParseResult.Ok)
                .data.preferences?.instantSearchEnabled
        )
    }

    @Test fun `instant search is findable from settings search in both languages`() {
        val entry = SettingsSearchIndex.ENTRIES
            .firstOrNull { it.id == "instant-search" }
        assertTrue("instant-search entry exists", entry != null)
        assertEquals(SettingsDestination.ADVANCED, entry!!.destination)
        assertEquals(R.string.instant_search, entry.titleRes)
        assertEquals(R.string.instant_search_hint, entry.hintRes)
        // The card lives in the search section the index scrolls to.
        assertEquals("settings-search-history", entry.itemKey)
        assertTrue(entry.keywords.contains("جستجو"))
        assertTrue(entry.keywords.contains("instant"))
    }
}
