package com.namaplay.app.components

import android.content.Context
import com.namaplay.app.data.model.Country

/**
 * Round 79, item 4 — reorderable countries row in Search (the flag
 * row under the Search filters, phone + TV), like the round-48
 * filter pills and the round-76 Live TV category chips.
 *
 * Ids are the catalogue country ids as strings ("35" = Iran), so
 * the shared drag math ([FilterPillOrder.chipStep] /
 * [FilterPillOrder.move] / [FilterPillOrder.merge]) is reused
 * unchanged: centre-entry swaps, RTL sign flip, nothing pinned —
 * Iran can be dragged away from the front like every other country.
 *
 * Default (nothing stored, or an old backup without the field):
 * Iran first, then the catalogue order — the list
 * CountryRepository already returns (round 68). [orderedCountries]
 * re-applies Iran-first itself, so the default holds even if a
 * caller hands it an unpartitioned list, and also when Iran joins
 * the feed after the user already reordered a list that had no Iran
 * in it. Once the user has moved Iran (its id is in the stored
 * order), the stored position wins — Iran is never forced back.
 *
 * Merge rules, as [LiveTvFilterOrder]: the stored order is
 * restricted to the countries the feed currently offers, unknown /
 * duplicated stored ids are ignored, and a country the feed added
 * since the order was stored appends at the end (Iran excepted,
 * above) — a stored order can never drop or duplicate a country.
 * Reordering folds the visible row back into the stored order
 * ([foldVisibleIntoStored]), so a country the feed temporarily
 * dropped keeps its slot and returns where the user left it.
 */
internal object SearchCountryOrder {

    /** Catalogue id of Iran (the Lion and Sun flag country). */
    const val IRAN_ID = 35

    private fun isIran(country: Country): Boolean =
        country.id == IRAN_ID || isIranCountryName(country.title)

    /**
     * The default country order: Iran first (stable — every other
     * country keeps its catalogue relative order), de-duplicated by
     * id (first entry wins; the row keys items by id).
     */
    fun defaultCountries(countries: List<Country>): List<Country> {
        val unique = countries.distinctBy { it.id }
        val (iran, rest) = unique.partition { isIran(it) }
        return iran + rest
    }

    /**
     * The countries to show for [stored] ids over the feed's
     * current [countries]: stored order where known, new countries
     * appended in default order — except Iran, which goes first
     * while it is absent from [stored] (fresh install, old backup,
     * or Iran only just joined the feed). A stored order that
     * contains Iran keeps Iran exactly where the user put it.
     */
    fun orderedCountries(
        stored: List<String>,
        countries: List<Country>
    ): List<Country> {
        val defaults = defaultCountries(countries)
        val byId = defaults.associateBy { it.id.toString() }
        val mergedIds = FilterPillOrder.merge(
            stored, defaults.map { it.id.toString() })
        val iranIds = defaults.filter { isIran(it) }
            .map { it.id.toString() }
        val orderedIds = if (iranIds.isNotEmpty() &&
            iranIds.none { it in stored }
        ) {
            iranIds + mergedIds.filter { it !in iranIds }
        } else {
            mergedIds
        }
        return orderedIds.mapNotNull { byId[it] }
    }

    /**
     * Fold a reordered visible row back into the stored order:
     * stored ids the feed does not currently offer keep their exact
     * slots, visible ids the stored order predates append first
     * (so they have a slot to fold into). Same rule as
     * [LiveTvFilterOrder.foldVisibleIntoStored].
     */
    fun foldVisibleIntoStored(
        stored: List<String>,
        visibleOrder: List<String>,
        knownIds: List<String>
    ): List<String> {
        val base = stored.distinct() + knownIds.filter { it !in stored }
        return FilterPillOrder.mergeVisibleIntoStored(base, visibleOrder)
    }

    /** Stored form: comma-joined country ids, e.g. "35,12,7,...". */
    fun encode(ids: List<String>): String = FilterPillOrder.encode(ids)

    /**
     * Inverse of [encode]; tolerant of blanks, spaces, duplicates
     * and non-numeric junk (a hand-edited / corrupted value can
     * never invent a country — [orderedCountries] would ignore it
     * anyway, this just keeps the stored form clean).
     */
    fun decode(raw: String?): List<String> =
        FilterPillOrder.decode(raw).filter { it.toIntOrNull() != null }
}

/**
 * Persistence for the Search countries order, following the
 * [FilterPillOrderStore] one-purpose-SharedPreferences-file pattern.
 * Backup integration reads/writes exactly this — preferences file
 * [PREFS_NAME], key [KEY], a String of comma-joined country ids in
 * [SearchCountryOrder] encoding. An absent key means the default
 * order (Iran first, then catalogue order).
 */
internal object SearchCountryOrderStore {
    const val PREFS_NAME = "search_country_order"
    const val KEY = "search_country_order"

    fun load(context: Context): List<String> = try {
        SearchCountryOrder.decode(
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY, null)
        )
    } catch (e: Exception) {
        emptyList()
    }

    fun save(context: Context, ids: List<String>) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(KEY, SearchCountryOrder.encode(ids)).apply()
        } catch (e: Exception) {
            // Order is a convenience; a failed write keeps the old one.
        }
    }
}
