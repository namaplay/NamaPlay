package com.namaplay.app.utils

/**
 * Which part of the app a poster-presentation choice belongs to
 * (round 59, item 1). Grid/list mode and the 2/3 grid column count
 * used to be one shared choice for the whole app, so switching
 * Favourites to list (or 3 columns) also switched Explore. Each
 * section now remembers its own:
 *
 * - [FAVORITES] — the Favourites section only.
 * - [EXPLORE] — Explore as one section: Movies, Series and the
 *   poster screens reached from them (Search, Country, Genre
 *   results) share the Explore choice, so browsing keeps one
 *   consistent presentation. Live TV has no grid/list toggle and
 *   keeps its fixed channel grid.
 * Downloads is list-only grouped cards (round 100) and has no
 * grid/list choice.
 */
enum class GridSection { FAVORITES, EXPLORE }

/**
 * Grid or list presentation for poster collections. Persisted per
 * [GridSection] in SharedPreferences (see
 * [StorageUtils.getViewMode] / [StorageUtils.setViewMode]) so a
 * choice made in Favourites no longer changes Explore, and the
 * other way round.
 */
enum class ViewMode {
    GRID, LIST
}

/** Unknown or missing stored values safely become GRID instead of crashing. */
fun viewModeFromStored(value: String?): ViewMode =
    ViewMode.entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) }
        ?: ViewMode.GRID

/** Stored form of a mode (the enum name). */
fun ViewMode.storedValue(): String = name

/**
 * Migration (round 59, item 1): a section that has never stored its
 * own mode inherits the old shared value, so upgrading seeds both
 * sections with whatever the user had picked before the split and
 * nothing visibly changes. Once a section stores its own value the
 * legacy value is ignored for that section.
 */
fun resolveSectionViewMode(sectionStored: String?, legacyStored: String?): ViewMode =
    viewModeFromStored(sectionStored ?: legacyStored)

/**
 * Backup resolution (round 59, item 1): new backups carry one mode
 * per section; a backup written before the split carries only the
 * shared [legacy] value, which seeds both sections exactly like
 * the on-device migration. Both per-section fields null is the
 * old-backup signal (export always writes them now); a single null
 * in a hand-edited file falls back to GRID for that section.
 *
 * Returns Favourites to Explore.
 */
fun sectionViewModesFromBackup(
    favorites: String?,
    explore: String?,
    legacy: String?
): Pair<ViewMode, ViewMode> =
    if (favorites == null && explore == null) {
        val shared = viewModeFromStored(legacy)
        shared to shared
    } else {
        viewModeFromStored(favorites) to viewModeFromStored(explore)
    }

/**
 * The other presentation mode. Round 46 merged the side-by-side grid and
 * list toolbar buttons into one toggle button; tapping it switches to
 * [toggled] of the current mode. Pure, so the switch is unit-testable
 * without Compose.
 */
fun ViewMode.toggled(): ViewMode = when (this) {
    ViewMode.GRID -> ViewMode.LIST
    ViewMode.LIST -> ViewMode.GRID
}
