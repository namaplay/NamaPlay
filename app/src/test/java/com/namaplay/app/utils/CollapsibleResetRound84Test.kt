package com.namaplay.app.utils

import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 84, item 3 — in-page collapsibles reset to closed when
 * their section/screen is left, instead of staying open on return.
 *
 * The singleton-backed cards (card personalisation, bottom bar,
 * section visibility — all in Settings -> Advanced) and the
 * player-settings Buffer & network section are in-memory only and
 * closed by default; SettingsScreen/PlayerSettingsScreen call the
 * reset functions from onDispose, and a Settings-search result
 * expands its target card on arrival (the same state write the
 * header tap makes), which the next leave resets again.
 *
 * Advanced itself and the Backup card are plain `remember` state
 * in SettingsScreen (closed on entry, disposed on leave), so they
 * have no singleton to assert here.
 */
class CollapsibleResetRound84Test {

    @After
    fun resetAll() {
        CardDisplaySettings.resetSettingsCardExpanded()
        BottomBarSettings.resetSettingsCardExpanded()
        SectionVisibilitySettings.resetSettingsCardExpanded()
        PlayerSettingsUiState.resetBufferSectionExpanded()
    }

    @Test
    fun collapsiblesStartClosed() {
        resetAll()
        assertFalse(CardDisplaySettings.settingsCardExpanded.value)
        assertFalse(BottomBarSettings.settingsCardExpanded.value)
        assertFalse(SectionVisibilitySettings.settingsCardExpanded.value)
        assertFalse(PlayerSettingsUiState.bufferSectionExpanded.value)
    }

    @Test
    fun leavingResetsEveryExpandedCardToClosed() {
        // Expanded in-session (header tap or search arrival writes
        // exactly this state).
        CardDisplaySettings.settingsCardExpanded.value = true
        BottomBarSettings.settingsCardExpanded.value = true
        SectionVisibilitySettings.settingsCardExpanded.value = true
        PlayerSettingsUiState.bufferSectionExpanded.value = true

        // Leaving Settings / player settings.
        CardDisplaySettings.resetSettingsCardExpanded()
        BottomBarSettings.resetSettingsCardExpanded()
        SectionVisibilitySettings.resetSettingsCardExpanded()
        PlayerSettingsUiState.resetBufferSectionExpanded()

        assertFalse(CardDisplaySettings.settingsCardExpanded.value)
        assertFalse(BottomBarSettings.settingsCardExpanded.value)
        assertFalse(SectionVisibilitySettings.settingsCardExpanded.value)
        assertFalse(PlayerSettingsUiState.bufferSectionExpanded.value)
    }

    @Test
    fun searchArrivalExpansionSurvivesUntilLeave() {
        // A search result expands only its own card on arrival;
        // the others stay closed, and the expanded one resets on
        // the next leave like any other.
        BottomBarSettings.settingsCardExpanded.value = true
        assertTrue(BottomBarSettings.settingsCardExpanded.value)
        assertFalse(CardDisplaySettings.settingsCardExpanded.value)
        assertFalse(SectionVisibilitySettings.settingsCardExpanded.value)

        BottomBarSettings.resetSettingsCardExpanded()
        assertFalse(BottomBarSettings.settingsCardExpanded.value)
    }

    @Test
    fun resetIsIdempotent() {
        CardDisplaySettings.resetSettingsCardExpanded()
        CardDisplaySettings.resetSettingsCardExpanded()
        assertFalse(CardDisplaySettings.settingsCardExpanded.value)
        PlayerSettingsUiState.resetBufferSectionExpanded()
        PlayerSettingsUiState.resetBufferSectionExpanded()
        assertFalse(PlayerSettingsUiState.bufferSectionExpanded.value)
    }
}
