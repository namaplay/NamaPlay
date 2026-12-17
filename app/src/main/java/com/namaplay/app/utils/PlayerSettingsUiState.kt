package com.namaplay.app.utils

import android.content.Context
import androidx.compose.runtime.mutableStateOf

/**
 * Round 58, item 11 — UI state for the video-player settings page
 * (screens/settings/PlayerSettingsScreen.kt).
 *
 * Round 84, item 3: the expanded state is in-memory only, closed
 * by default, and reset when the player-settings screen is left —
 * expanded sections no longer stay open across section switches.
 * It is not persisted and not part of backups, same as the other
 * Settings cards' expanded states.
 */
object PlayerSettingsUiState {

    /** Whether the «بافر و شبکه» (Buffer & network) section in the
     *  video-player settings is expanded. Closed on entry; a
     *  Settings-search result for the buffer section expands it on
     *  arrival, and leaving the screen closes it again. */
    val bufferSectionExpanded = mutableStateOf(false)

    /** In-memory only; the context parameter stays for the
     *  existing call sites. */
    fun updateBufferSectionExpanded(context: Context, expanded: Boolean) {
        bufferSectionExpanded.value = expanded
    }

    /** Round 84, item 3: leaving player settings closes it again. */
    fun resetBufferSectionExpanded() {
        bufferSectionExpanded.value = false
    }
}
