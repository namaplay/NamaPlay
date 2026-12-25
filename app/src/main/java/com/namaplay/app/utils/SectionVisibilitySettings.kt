package com.namaplay.app.utils

import android.content.Context
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf

/**
 * Section visibility settings (Settings -> Advanced -> Section
 * display): hide/show whole sections without removing them.
 *
 * Round 71 added Similar titles (details), the Search countries
 * row and the Explore carousel. Round 72 (Worker A, as narrowed
 * by Jason) adds only the Live TV categories surfaces — the
 * categories main button in the top browse row
 * ([showLiveTvCategoryButton]) and the category chips under the
 * network search ([showLiveTvCategoryChips]), phone and TV —
 * and makes the Settings card itself collapsible
 * ([settingsCardExpanded]; round 84, item 3: in-memory only,
 * closed by default, reset when Settings is left). No other
 * sections are hideable.
 *
 * Defaults reproduce the previous look exactly (all shown), so an
 * upgrade — or an old backup, which carries none of the newer
 * fields — changes nothing until the user opts in.
 *
 * Live state follows the [CardDisplaySettings] pattern: snapshot
 * state here, every update persists and publishes at once, so the
 * gated surfaces (and a backup import) react immediately with no
 * restart. Each gated surface reads this state directly after
 * [ensureLoaded].
 */

/** One resolved set of section visibility values (pure, unit-testable). */
data class SectionVisibilityValues(
    val showSimilarTitles: Boolean = true,
    val showSearchCountries: Boolean = true,
    val showExploreCarousel: Boolean = true,
    val showLiveTvCategoryButton: Boolean = true,
    val showLiveTvCategoryChips: Boolean = true
)

/**
 * Pure section-visibility logic, free of Compose/Android types so
 * it is unit-testable (SectionVisibilityRound72Test).
 */
object SectionVisibilityLogic {

    /**
     * Backup resolution: every field is nullable in the backup — a
     * backup written before a field existed carries null for it,
     * and null restores the default (shown) for that field, the
     * card-display pattern, so a restore lands exactly as the
     * backup describes. The round-72 parameters default to null
     * so pre-round-72 call sites resolve the new sections shown.
     */
    fun valuesFromBackup(
        showSimilarTitles: Boolean?,
        showSearchCountries: Boolean?,
        showExploreCarousel: Boolean?,
        showLiveTvCategoryButton: Boolean? = null,
        showLiveTvCategoryChips: Boolean? = null
    ): SectionVisibilityValues = SectionVisibilityValues(
        showSimilarTitles = showSimilarTitles ?: true,
        showSearchCountries = showSearchCountries ?: true,
        showExploreCarousel = showExploreCarousel ?: true,
        showLiveTvCategoryButton = showLiveTvCategoryButton ?: true,
        showLiveTvCategoryChips = showLiveTvCategoryChips ?: true
    )
}

/**
 * Persisted section visibility settings as live state, in their
 * own one-purpose preferences file (the [CardDisplaySettings]
 * pattern). An absent key means the default (shown).
 */
object SectionVisibilitySettings {
    const val PREFS_NAME = "section_visibility"
    private const val KEY_SHOW_SIMILAR_TITLES = "show_similar_titles"
    private const val KEY_SHOW_SEARCH_COUNTRIES = "show_search_countries"
    private const val KEY_SHOW_EXPLORE_CAROUSEL = "show_explore_carousel"
    private const val KEY_SHOW_LIVE_TV_CATEGORY_BUTTON = "show_live_tv_category_button"
    private const val KEY_SHOW_LIVE_TV_CATEGORY_CHIPS = "show_live_tv_category_chips"

    val showSimilarTitles = mutableStateOf(true)
    val showSearchCountries = mutableStateOf(true)
    val showExploreCarousel = mutableStateOf(true)
    val showLiveTvCategoryButton = mutableStateOf(true)
    val showLiveTvCategoryChips = mutableStateOf(true)
    /** Round 84, item 3: in-memory only, closed by default, reset
     *  when Settings is left. Not persisted, not in backups. */
    val settingsCardExpanded = mutableStateOf(false)

    @Volatile
    private var loaded = false

    /** Loads the saved values once; later calls are no-ops. */
    fun ensureLoaded(context: Context): Boolean {
        if (loaded) return true
        synchronized(this) {
            if (!loaded) {
                try {
                    val prefs = context.getSharedPreferences(
                        PREFS_NAME, Context.MODE_PRIVATE
                    )
                    showSimilarTitles.value =
                        prefs.getBoolean(KEY_SHOW_SIMILAR_TITLES, true)
                    showSearchCountries.value =
                        prefs.getBoolean(KEY_SHOW_SEARCH_COUNTRIES, true)
                    showExploreCarousel.value =
                        prefs.getBoolean(KEY_SHOW_EXPLORE_CAROUSEL, true)
                    showLiveTvCategoryButton.value =
                        prefs.getBoolean(KEY_SHOW_LIVE_TV_CATEGORY_BUTTON, true)
                    showLiveTvCategoryChips.value =
                        prefs.getBoolean(KEY_SHOW_LIVE_TV_CATEGORY_CHIPS, true)
                } catch (e: Exception) {
                    // Defaults stand; visibility choice is a convenience.
                }
                loaded = true
            }
        }
        return true
    }

    private fun persist(context: Context) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_SHOW_SIMILAR_TITLES, showSimilarTitles.value)
                .putBoolean(KEY_SHOW_SEARCH_COUNTRIES, showSearchCountries.value)
                .putBoolean(KEY_SHOW_EXPLORE_CAROUSEL, showExploreCarousel.value)
                .putBoolean(KEY_SHOW_LIVE_TV_CATEGORY_BUTTON, showLiveTvCategoryButton.value)
                .putBoolean(KEY_SHOW_LIVE_TV_CATEGORY_CHIPS, showLiveTvCategoryChips.value)
                .apply()
        } catch (e: Exception) {
            // A failed write keeps the previous persisted values.
        }
        loaded = true
    }

    private fun update(context: Context, state: MutableState<Boolean>, show: Boolean) {
        state.value = show
        persist(context)
    }

    fun updateShowSimilarTitles(context: Context, show: Boolean) =
        update(context, showSimilarTitles, show)

    fun updateShowSearchCountries(context: Context, show: Boolean) =
        update(context, showSearchCountries, show)

    fun updateShowExploreCarousel(context: Context, show: Boolean) =
        update(context, showExploreCarousel, show)

    fun updateShowLiveTvCategoryButton(context: Context, show: Boolean) =
        update(context, showLiveTvCategoryButton, show)

    fun updateShowLiveTvCategoryChips(context: Context, show: Boolean) =
        update(context, showLiveTvCategoryChips, show)

    /** Round 84, item 3: in-memory only (see [settingsCardExpanded]);
     *  the context parameter stays for the existing call sites. */
    fun updateSettingsCardExpanded(context: Context, expanded: Boolean) {
        settingsCardExpanded.value = expanded
    }

    /** Round 84, item 3: leaving Settings closes the card again. */
    fun resetSettingsCardExpanded() {
        settingsCardExpanded.value = false
    }

    /**
     * Backup import. Null fields (a backup from before that field
     * existed) restore the defaults (shown); see
     * [SectionVisibilityLogic.valuesFromBackup]. The card's
     * expanded state is not part of a backup and is left alone.
     */
    fun applyImported(
        context: Context,
        importedShowSimilarTitles: Boolean?,
        importedShowSearchCountries: Boolean?,
        importedShowExploreCarousel: Boolean?,
        importedShowLiveTvCategoryButton: Boolean? = null,
        importedShowLiveTvCategoryChips: Boolean? = null
    ) {
        val values = SectionVisibilityLogic.valuesFromBackup(
            showSimilarTitles = importedShowSimilarTitles,
            showSearchCountries = importedShowSearchCountries,
            showExploreCarousel = importedShowExploreCarousel,
            showLiveTvCategoryButton = importedShowLiveTvCategoryButton,
            showLiveTvCategoryChips = importedShowLiveTvCategoryChips
        )
        showSimilarTitles.value = values.showSimilarTitles
        showSearchCountries.value = values.showSearchCountries
        showExploreCarousel.value = values.showExploreCarousel
        showLiveTvCategoryButton.value = values.showLiveTvCategoryButton
        showLiveTvCategoryChips.value = values.showLiveTvCategoryChips
        persist(context)
    }
}
