package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HeaderAutoHideRound95Test {
    @Test fun `header width restored to 16dp both`() {
        assertEquals(16f, HeaderOrderLogic.sideMarginDp(false), 0.001f)
        assertEquals(16f, HeaderOrderLogic.sideMarginDp(true), 0.001f)
    }
    @Test fun `tracker hides down shows up`() {
        val t = BottomBarScrollTracker(100f)
        assertFalse(t.onScroll(-120f))
        assertTrue(t.onScroll(120f))
    }
    @Test fun `setting wired default off`() {
        val root = listOf(File("app/src/main/java"), File("src/main/java"))
            .firstOrNull { it.exists() } ?: return
        val storage = File(root, "com/namaplay/app/utils/StorageUtils.kt").readText()
        assertTrue(storage.contains("hide_header_on_scroll_enabled"))
        assertTrue(storage.contains("HIDE_HEADER_ON_SCROLL_KEY, false"))
        val settings = File(root, "com/namaplay/app/screens/SettingsScreen.kt").readText()
        assertTrue(settings.contains("settings-hide-header-on-scroll"))
    }
}
