package com.namaplay.app.utils

import android.content.Context

/**
 * User-chosen grid column count (2 or 3) for the Favourites and
 * Explore (Movies/Series) poster grids.
 *
 * Round 58 introduced one shared choice; round 59 (item 1) splits
 * it per [GridSection] — Favourites and Explore each remember their
 * own count (and their own grid/list [ViewMode]), while Movies,
 * Series and the poster screens reached from them share the
 * Explore choice. The old shared value seeds both sections on
 * upgrade (see [resolveSectionGridColumns]), so nothing changes
 * visually until the user picks differently in one section.
 *
 * The stored value is nullable on purpose — null means "never
 * picked", and each section then keeps the look it had before this
 * setting existed (Favourites 2 columns, Explore 3 on phones), so
 * an upgrade (or an old backup, which carries no value) changes
 * nothing until the user actually chooses.
 *
 * TV and wide/tablet screens are not governed by the choice: TV keeps
 * its 6 compact columns and tablets keep their existing wider counts
 * (Explore scales with width, Favourites 3), because 2–3 columns there
 * would make poster cards enormous. The 2/3 control is therefore only
 * shown where it has an effect (phones in grid view; see
 * [gridColumnsControlVisible]) — never as a decorative switch.
 */

/** Column counts the user can pick. */
val GRID_COLUMN_CHOICES: List<Int> = listOf(2, 3)

/** Phone defaults before any pick: the pre-round-58 look of each section. */
const val FAVORITES_DEFAULT_GRID_COLUMNS = 2
const val EXPLORE_DEFAULT_GRID_COLUMNS = 3

/** Width (dp) at/above which the existing wide-screen counts take over. */
const val GRID_COLUMNS_WIDE_WIDTH_DP = 600

/** A stored/backup value is a real choice only when it is 2 or 3. */
fun gridColumnsFromStored(value: Int?): Int? = value?.takeIf { it in GRID_COLUMN_CHOICES }

/**
 * Round 76, item 10 — the 2/3 control is ONE button: each tap
 * flips to the other count (2 → 3 → 2 …). Anything that is not a
 * real choice (never happens for the effective count, which is
 * always a section default or a stored pick) flips to 2.
 */
fun toggledGridColumns(current: Int): Int =
    if (current == GRID_COLUMN_CHOICES.first()) GRID_COLUMN_CHOICES.last()
    else GRID_COLUMN_CHOICES.first()

/**
 * Migration (round 59, item 1): a section that has never stored its
 * own pick inherits the old shared pick (null = never picked, the
 * section default applies). Once a section stores its own value —
 * including an explicit clear back to never-picked, which removes
 * its key but records that the section was touched, see
 * [GridColumnsStore] — the legacy value no longer applies to it.
 */
fun resolveSectionGridColumns(sectionStored: Int?, legacyStored: Int?): Int? =
    gridColumnsFromStored(sectionStored) ?: gridColumnsFromStored(legacyStored)

/**
 * Backup resolution (round 59, item 1): new backups carry one pick
 * per section, encoded as 2/3, or 0 for "never picked" so absence
 * stays distinguishable — both fields null means a backup written
 * before the split, whose shared [legacy] pick seeds both
 * sections (null legacy = never picked anywhere, section defaults
 * apply, exactly as round 58 restored old backups).
 *
 * Returns Favourites to Explore.
 */
fun sectionGridColumnsFromBackup(
    favorites: Int?,
    explore: Int?,
    legacy: Int?
): Pair<Int?, Int?> =
    if (favorites == null && explore == null) {
        val shared = gridColumnsFromStored(legacy)
        shared to shared
    } else {
        gridColumnsFromStored(favorites) to gridColumnsFromStored(explore)
    }

/**
 * Effective column count for one section.
 *
 * @param chosen this section's user pick, or null when never picked.
 * @param sectionDefault phone default for this section (2 Favourites,
 *   3 Explore), used only while [chosen] is null.
 * @param wideColumns the section's pre-existing count for
 *   tablet/wide screens, kept unchanged there.
 */
fun resolveGridColumns(
    chosen: Int?,
    sectionDefault: Int,
    widthDp: Int,
    isTv: Boolean,
    wideColumns: Int
): Int = when {
    isTv -> 6
    widthDp >= GRID_COLUMNS_WIDE_WIDTH_DP -> wideColumns
    else -> gridColumnsFromStored(chosen) ?: sectionDefault
}

/** The 2/3 control only appears where picking actually changes the grid. */
fun gridColumnsControlVisible(widthDp: Int, isTv: Boolean): Boolean =
    !isTv && widthDp in 1 until GRID_COLUMNS_WIDE_WIDTH_DP

/**
 * Persistence for the per-section choices, following the one-purpose
 * SharedPreferences-file pattern of the other small stores.
 *
 * Keys: `grid_columns_favorites` / `grid_columns_explore` hold each
 * section's pick (2/3, or 0 for an explicit never-picked clear —
 * storing 0 instead of removing the key is what stops the legacy
 * shared value from re-seeding a section the user, or a restored
 * backup, deliberately reset). The pre-round-59 shared key
 * `grid_columns` is only read as the migration seed and is never
 * written again.
 */
object GridColumnsStore {
    const val PREFS_NAME = "grid_columns"
    const val KEY = "grid_columns"

    private fun sectionKey(section: GridSection): String = when (section) {
        GridSection.FAVORITES -> "grid_columns_favorites"
        GridSection.EXPLORE -> "grid_columns_explore"
    }

    fun load(context: Context, section: GridSection): Int? = try {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = sectionKey(section)
        if (prefs.contains(key)) {
            gridColumnsFromStored(prefs.getInt(key, 0))
        } else {
            // Migration: seed from the old shared pick.
            resolveSectionGridColumns(
                sectionStored = null,
                legacyStored = if (prefs.contains(KEY)) prefs.getInt(KEY, 0) else null
            )
        }
    } catch (e: Exception) {
        null
    }

    /** Explore choice — the value the legacy shared key used to hold. */
    fun load(context: Context): Int? = load(context, GridSection.EXPLORE)

    fun save(context: Context, section: GridSection, columns: Int?) {
        try {
            val valid = gridColumnsFromStored(columns)
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                // 0 = explicitly never-picked (see class KDoc).
                .putInt(sectionKey(section), valid ?: 0)
                .apply()
        } catch (e: Exception) {
            // Column count is a convenience; a failed write keeps the old one.
        }
    }

    /** Explore choice — kept for callers that predate the split. */
    fun save(context: Context, columns: Int?) = save(context, GridSection.EXPLORE, columns)
}
