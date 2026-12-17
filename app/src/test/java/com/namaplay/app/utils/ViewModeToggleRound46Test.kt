package com.namaplay.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** Round 46 — the grid-view and list-view toolbar buttons became ONE
 * toggle button (Jason: «دکمه grid view و اون یکی به یک دکمه تبدیل بشن
 * تا خیلی شلوغ نشه»). The button shows the current mode's icon and a tap
 * calls onChange(current.toggled()), so these tests pin the pure switch
 * logic and confirm the persisted form is unchanged: a mode chosen
 * before the merge still reads back as the same mode, and unknown or
 * missing stored values still fall back to GRID. There is no Compose
 * UI-test harness in this repo, so the single-button layout itself
 * (one 40dp IconButton in ViewModeToggle) is verified by code, not here.
 */
class ViewModeToggleRound46Test {

    @Test fun `tapping in grid view switches to list view`() {
        assertEquals(ViewMode.LIST, ViewMode.GRID.toggled())
    }

    @Test fun `tapping in list view switches to grid view`() {
        assertEquals(ViewMode.GRID, ViewMode.LIST.toggled())
    }

    @Test fun `toggle always changes the mode and twice returns to start`() {
        for (mode in ViewMode.entries) {
            assertNotEquals(mode, mode.toggled())
            assertEquals(mode, mode.toggled().toggled())
        }
    }

    @Test fun `stored value round-trips for both modes`() {
        // Persistence semantics must not change with the button merge:
        // what setViewMode stored before still reads back identically.
        assertEquals("GRID", ViewMode.GRID.storedValue())
        assertEquals("LIST", ViewMode.LIST.storedValue())
        for (mode in ViewMode.entries) {
            assertEquals(mode, viewModeFromStored(mode.storedValue()))
        }
    }

    @Test fun `toggled mode also round-trips through storage form`() {
        // Tap once, persist, restart: the new mode is what comes back.
        assertEquals(ViewMode.LIST, viewModeFromStored(ViewMode.GRID.toggled().storedValue()))
        assertEquals(ViewMode.GRID, viewModeFromStored(ViewMode.LIST.toggled().storedValue()))
    }

    @Test fun `unknown or missing stored values still fall back to grid`() {
        assertEquals(ViewMode.GRID, viewModeFromStored(null))
        assertEquals(ViewMode.GRID, viewModeFromStored(""))
        assertEquals(ViewMode.GRID, viewModeFromStored("carousel"))
        // Existing lenient parsing is preserved too.
        assertEquals(ViewMode.LIST, viewModeFromStored(" list "))
        assertEquals(ViewMode.GRID, viewModeFromStored("Grid"))
    }
}
