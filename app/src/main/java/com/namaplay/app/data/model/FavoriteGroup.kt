package com.namaplay.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class FavoriteGroup(
    val id: String, // UUID or unique identifier
    val name: String,
    val isDefault: Boolean = false,
    val movieIds: MutableList<Int> = mutableListOf(),
    val seriesIds: MutableList<Int> = mutableListOf()
) {
    // Helper functions to check if a favorite is in this group
    fun containsMovie(movieId: Int): Boolean = movieIds.contains(movieId)
    fun containsSeries(seriesId: Int): Boolean = seriesIds.contains(seriesId)
    
    // Helper functions to add/remove favorites from this group
    fun addMovie(movieId: Int) {
        if (!movieIds.contains(movieId)) {
            movieIds.add(movieId)
        }
    }
    
    fun addSeries(seriesId: Int) {
        if (!seriesIds.contains(seriesId)) {
            seriesIds.add(seriesId)
        }
    }
    
    fun removeMovie(movieId: Int) {
        movieIds.remove(movieId)
    }
    
    fun removeSeries(seriesId: Int) {
        seriesIds.remove(seriesId)
    }
    
    // Copy function for renaming
    fun copy(name: String = this.name): FavoriteGroup {
        return FavoriteGroup(
            id = this.id,
            name = name,
            isDefault = this.isDefault,
            movieIds = this.movieIds.toMutableList(),
            seriesIds = this.seriesIds.toMutableList()
        )
    }
}

/**
 * Round 46 — playlist ordering rules (pure, unit-tested).
 *
 * Playlist order IS the list order in favorite_groups.json. The built-in
 * default group («همه» / All) is pinned first and can never move; every
 * other playlist keeps the order the user dragged it into. All functions
 * here return a NEW list and never mutate their inputs' order, so callers
 * can assign the result straight to Compose state.
 */
object FavoriteGroupOrder {

    const val DEFAULT_GROUP_ID = "default"

    fun newDefaultGroup(): FavoriteGroup =
        FavoriteGroup(id = DEFAULT_GROUP_ID, name = "Favorites", isDefault = true)

    /**
     * Canonical form of a playlist list:
     * - duplicate ids collapse to their first occurrence,
     * - exactly one default group, pinned at index 0 (the first default in
     *   the list wins; any later "default" is demoted to a normal playlist
     *   so it stays visible/renamable instead of showing a second «همه»),
     * - a group with id "default" but isDefault=false is promoted back,
     * - with [ensureDefault] a missing default is inserted at the front.
     * Relative order of the non-default playlists is preserved.
     */
    fun normalize(groups: List<FavoriteGroup>, ensureDefault: Boolean = true): List<FavoriteGroup> {
        val deduped = groups.distinctBy { it.id }
        val default = deduped.firstOrNull { it.isDefault }
            ?: deduped.firstOrNull { it.id == DEFAULT_GROUP_ID }
        val rest = deduped.filter { it !== default }.map { group ->
            if (group.isDefault) group.withIsDefault(false) else group
        }
        return when {
            default != null -> listOf(
                if (default.isDefault) default else default.withIsDefault(true)
            ) + rest
            ensureDefault -> listOf(newDefaultGroup()) + rest
            else -> rest
        }
    }

    /**
     * Insert-or-replace keeping position: an existing playlist (rename,
     * member change) stays exactly where it was — the old
     * remove-then-append save silently moved it to the end and destroyed
     * the user's order. A genuinely new playlist appends at the end.
     */
    fun upsert(groups: List<FavoriteGroup>, group: FavoriteGroup): List<FavoriteGroup> {
        val current = normalize(groups)
        val index = current.indexOfFirst { it.id == group.id }
        val updated = if (index >= 0) {
            current.toMutableList().also { it[index] = group }
        } else {
            current + group
        }
        return normalize(updated)
    }

    /**
     * Move the playlist at [fromIndex] to [toIndex]. The default group
     * (index 0 after normalization) is immovable, and the target is
     * clamped into the non-default range 1..lastIndex, so a drag can
     * never push anything in front of «همه» or past the end.
     */
    fun move(groups: List<FavoriteGroup>, fromIndex: Int, toIndex: Int): List<FavoriteGroup> {
        val current = normalize(groups)
        if (fromIndex !in 1..current.lastIndex) return current
        val target = toIndex.coerceIn(1, current.lastIndex)
        if (target == fromIndex) return current
        val updated = current.toMutableList()
        val moved = updated.removeAt(fromIndex)
        updated.add(target, moved)
        return updated
    }

    /**
     * Round 60 (item 4) — a write must never silently drop playlists.
     *
     * Every playlist write is a read-modify-write of the whole file. If
     * the read half transiently came back empty/default-only (or the
     * in-memory list was still unloaded), persisting that list would
     * erase every user playlist. So before writing, any non-default
     * playlist that exists on disk but is missing from [incoming] is
     * preserved (appended in its on-disk relative order) — unless its
     * id is in [allowDroppingIds], which only the explicit
     * delete-playlist path passes. Renames, creates, member changes,
     * drag reorders and backup merges therefore cannot lose a playlist
     * even when they started from a bad read.
     *
     * Round 63 (item 1) — the same guard for membership: a playlist
     * present in [incoming] but carrying fewer member ids than on
     * disk (a stale/empty in-memory copy, e.g. a chip-drag order
     * captured before members were added) used to persist back with
     * its count wiped to ۰ while the chip itself survived. Member
     * ids are therefore unioned with the on-disk ones, unless the
     * playlist id is in [allowShrinkingIds] — which only the
     * explicit remove-from-playlist path passes, so unchecking a
     * playlist in the move/chooser dialogs still removes the title.
     */
    fun preserveMissing(
        existing: List<FavoriteGroup>,
        incoming: List<FavoriteGroup>,
        allowDroppingIds: Set<String> = emptySet(),
        allowShrinkingIds: Set<String> = emptySet()
    ): List<FavoriteGroup> {
        val onDisk = normalize(existing)
        val existingById = onDisk.associateBy { it.id }
        val guarded = incoming.map { group ->
            val disk = existingById[group.id]
            if (disk == null || group.id in allowShrinkingIds) group
            else unionMembers(group, disk)
        }
        val incomingIds = guarded.map { it.id }.toSet()
        val preserved = onDisk.filter { group ->
            !group.isDefault && group.id !in incomingIds &&
                group.id !in allowDroppingIds
        }
        return normalize(guarded + preserved)
    }

    /**
     * Round 63 (item 1) — which playlist list the Favourites screen
     * shows after a chip switch re-reads favorite_groups.json.
     *
     * Switching chips re-reads the file so the chips/counts always
     * match disk (and any earlier in-memory loss heals on the next
     * tap). But a fresh read that comes back default-only while the
     * screen already holds user playlists is the unreadable-file
     * signature (see StorageUtils.loadAllFavoriteGroups) — adopting
     * it would wipe the chips to «همه»/۰ in memory even though the
     * file on disk is intact, so the in-memory list wins then. In
     * every other case the fresh disk list is adopted as-is.
     */
    fun groupsAfterSwitch(
        current: List<FavoriteGroup>,
        freshFromDisk: List<FavoriteGroup>
    ): List<FavoriteGroup> {
        val fresh = normalize(freshFromDisk)
        val freshHasPlaylists = fresh.any { !it.isDefault }
        val currentHasPlaylists = current.any { !it.isDefault }
        return if (!freshHasPlaylists && currentHasPlaylists) current else fresh
    }

    /**
     * Round 74 (item 1) — how many titles a playlist ACTUALLY holds.
     *
     * The chip count used to be the raw member-id count
     * (`movieIds.size + seriesIds.size`), while the playlist itself
     * shows the intersection with favorites.json
     * (StorageUtils.getFavoritesInGroup). Any member id whose
     * favourite was deleted without pruning the membership (delete
     * all, bulk remove, the Favourites/TV single remove) therefore
     * kept counting forever: «فیلم ۲» / «سریال ۲» over an empty
     * «هنوز علاقه‌مندی‌ای ندارید». The count is now derived from
     * the live favourites — distinct member ids that still exist
     * as a favourite of the matching type — so it can never
     * disagree with what opening the playlist shows, including
     * for memberships orphaned before this fix. Display only:
     * deriving a count never writes, so a failed decode or a
     * subset list can never wipe a playlist through here.
     */
    fun liveMemberCount(group: FavoriteGroup, favorites: List<FavoriteItem>): Int {
        val liveKeys = favorites.map { favoriteItemKey(it) }.toSet()
        return liveMemberCount(group, liveKeys)
    }

    /** [liveMemberCount] for every playlist, keyed by playlist id. */
    fun liveMemberCounts(
        groups: List<FavoriteGroup>,
        favorites: List<FavoriteItem>
    ): Map<String, Int> {
        val liveKeys = favorites.map { favoriteItemKey(it) }.toSet()
        return groups.associate { it.id to liveMemberCount(it, liveKeys) }
    }

    private fun liveMemberCount(group: FavoriteGroup, liveKeys: Set<String>): Int =
        group.movieIds.distinct().count { "movie:$it" in liveKeys } +
            group.seriesIds.distinct().count { "series:$it" in liveKeys }

    /**
     * Round 75 (item 1) — total favourites, for the «همه» (All) chip.
     *
     * The All view shows every favourite regardless of any stored
     * membership on the default group, so its count is simply how
     * many distinct titles exist (the same id as a movie and as a
     * series is two titles). Derived from the live list like the
     * playlist counts, so deleting titles — or delete-all — drops
     * it in the same frame and it can never count a title that is
     * gone. Display only, never written.
     */
    fun allFavoritesCount(favorites: List<FavoriteItem>): Int =
        favorites.map { favoriteItemKey(it) }.distinct().size

    /**
     * Round 75 (item 1) — the count every playlist chip renders,
     * keyed by playlist id: [liveMemberCounts] for user playlists,
     * [allFavoritesCount] for the default («همه») group, whose chip
     * previously carried no count at all. One map, so phone and TV
     * chips render every count in exactly the same style.
     */
    fun chipCounts(
        groups: List<FavoriteGroup>,
        favorites: List<FavoriteItem>
    ): Map<String, Int> {
        val counts = liveMemberCounts(groups, favorites).toMutableMap()
        val total = allFavoritesCount(favorites)
        groups.filter { it.isDefault }.forEach { counts[it.id] = total }
        return counts
    }

    /**
     * Round 74 (item 1) — the playlist list with the explicitly
     * deleted favourites ([removedKeys], "type:id") taken out of
     * every playlist's membership. Playlists themselves are never
     * dropped, renamed or reordered — an emptied playlist stays,
     * with count ۰ — and groups that did not contain a removed
     * title are returned as the same objects. Pure: callers persist
     * the result through the guarded write path with every group
     * in allowShrinkingIds, because this removal is exactly the
     * explicit-delete shrink the round-60/63 guards allow. It must
     * only ever be fed keys the user explicitly deleted — never
     * "everything missing from a list we happened to load", which
     * is how a failed decode or subset write would wipe membership.
     */
    fun withoutMembers(
        groups: List<FavoriteGroup>,
        removedKeys: Set<String>
    ): List<FavoriteGroup> {
        if (removedKeys.isEmpty()) return groups
        val removedMovieIds = removedKeys.mapNotNull { key ->
            key.removePrefix("movie:").toIntOrNull()
                .takeIf { key.startsWith("movie:") }
        }.toSet()
        val removedSeriesIds = removedKeys.mapNotNull { key ->
            key.removePrefix("series:").toIntOrNull()
                .takeIf { key.startsWith("series:") }
        }.toSet()
        if (removedMovieIds.isEmpty() && removedSeriesIds.isEmpty()) return groups
        return groups.map { group ->
            val movieIds = group.movieIds.filterNot { it in removedMovieIds }
            val seriesIds = group.seriesIds.filterNot { it in removedSeriesIds }
            if (movieIds == group.movieIds && seriesIds == group.seriesIds) group
            else FavoriteGroup(
                id = group.id,
                name = group.name,
                isDefault = group.isDefault,
                movieIds = movieIds.toMutableList(),
                seriesIds = seriesIds.toMutableList()
            )
        }
    }

    /**
     * Round 74 (item 1) — delete-all-favourites: every playlist
     * keeps existing (name, order, the pinned «همه») with its
     * membership emptied, so every chip count resets to ۰ instead
     * of counting titles that no longer exist.
     */
    fun withClearedMembers(groups: List<FavoriteGroup>): List<FavoriteGroup> =
        groups.map { group ->
            if (group.movieIds.isEmpty() && group.seriesIds.isEmpty()) group
            else FavoriteGroup(
                id = group.id,
                name = group.name,
                isDefault = group.isDefault
            )
        }

    /** Result of [mergeForBackup]: the merged list plus how many playlists were new. */
    data class BackupMergeResult(val groups: List<FavoriteGroup>, val added: Int)

    /**
     * Backup-import merge for playlists (round 46: order round-trips).
     *
     * - Imported relative order wins: playlists named in the backup come
     *   first, in backup order (default pinned first as always).
     * - Local-only playlists are kept, after the imported ones, in their
     *   existing relative order — import never deletes.
     * - A playlist that already exists keeps its local name/isDefault and
     *   gains any member ids it was missing (round-38 merge semantics).
     * - The default group is a singleton: an imported default matches the
     *   local default even if the ids somehow differ, so a restore can
     *   never produce two «همه» chips.
     */
    fun mergeForBackup(
        existing: List<FavoriteGroup>,
        imported: List<FavoriteGroup>
    ): BackupMergeResult {
        val local = normalize(existing)
        // Do not synthesize a default for the imported side: a backup
        // without one must not invent (or steal) the local default.
        val incoming = normalize(imported, ensureDefault = false)
        val localById = local.associateBy { it.id }
        val localDefault = local.firstOrNull { it.isDefault }

        var added = 0
        val merged = mutableListOf<FavoriteGroup>()
        val consumedLocalIds = mutableSetOf<String>()
        for (group in incoming) {
            val match = localById[group.id]
                ?: if (group.isDefault) localDefault else null
            if (match == null) {
                merged.add(group)
                added++
            } else {
                consumedLocalIds.add(match.id)
                merged.add(unionMembers(match, group))
            }
        }
        // Local-only playlists survive, in their existing relative order.
        merged.addAll(local.filter { it.id !in consumedLocalIds })
        return BackupMergeResult(normalize(merged), added)
    }

    /** [base] keeps name/isDefault; member ids union in base-then-extra order. */
    private fun unionMembers(base: FavoriteGroup, extra: FavoriteGroup): FavoriteGroup {
        val movieIds = (base.movieIds + extra.movieIds).distinct().toMutableList()
        val seriesIds = (base.seriesIds + extra.seriesIds).distinct().toMutableList()
        if (movieIds == base.movieIds && seriesIds == base.seriesIds) return base
        return FavoriteGroup(
            id = base.id,
            name = base.name,
            isDefault = base.isDefault,
            movieIds = movieIds,
            seriesIds = seriesIds
        )
    }

    private fun FavoriteGroup.withIsDefault(value: Boolean): FavoriteGroup = FavoriteGroup(
        id = id,
        name = name,
        isDefault = value,
        movieIds = movieIds.toMutableList(),
        seriesIds = seriesIds.toMutableList()
    )
}