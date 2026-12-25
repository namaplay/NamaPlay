package com.namaplay.app.utils

import android.content.Context
import androidx.compose.runtime.mutableStateOf

/**
 * Round 70, item 2 — card display settings; round 75, item 4:
 * consolidated into the «شخصی‌سازی کارت‌ها» / Card
 * personalisation section (front of Settings in round 75, inside
 * «پیشرفته»/Advanced since round 76, item 3): how much metadata
 * a card carries.
 *
 * - [CardCountryDisplay]: production country on cards — flag + name,
 *   flag only, name only, or hidden.
 * - show/hide the production year, the rating badge and the
 *   movie/series type badge on cards.
 * - show/hide the country flag(s) in the opened card's (details)
 *   header; the country names and year text there always stay.
 * - round 75: show/hide the logo, name and category/country line
 *   on Live TV channel cards (all shown by default, as before).
 *
 * Defaults reproduce the pre-round-70 look exactly (country flag +
 * name, year, rating, type and the details flag all shown), so an
 * upgrade — or an old backup, which carries none of these fields —
 * changes nothing until the user opts in.
 *
 * Live state follows the [BottomBarSettings] pattern: snapshot state
 * here, every update persists and publishes at once, so cards behind
 * the Settings screen (and a backup import) react immediately with
 * no restart. Every card composable reads this state directly after
 * [ensureLoaded], which is what makes the settings apply everywhere
 * cards render (grid / Home rows / Similar / Favourites / search /
 * Genre / Country / list rows / Continue Watching / history)
 * without threading parameters through every call site.
 */

/** How the production country appears on a card. */
enum class CardCountryDisplay {
    /** Flag + localised name (the pre-round-70 look, default). */
    FLAG_AND_NAME,

    /** Flag only (plus «+N» when there are more countries). */
    FLAG_ONLY,

    /** Localised name only, no flag. */
    NAME_ONLY,

    /** No country on cards at all. */
    NONE;

    val showsFlag: Boolean
        get() = this == FLAG_AND_NAME || this == FLAG_ONLY

    val showsName: Boolean
        get() = this == FLAG_AND_NAME || this == NAME_ONLY

    companion object {
        /** Stored/backup form is the enum name; anything else is the default. */
        fun fromStored(raw: String?): CardCountryDisplay =
            entries.firstOrNull { it.name == raw } ?: CardDisplaySettings.DEFAULT_COUNTRY_DISPLAY
    }
}

/** One resolved set of card display values (pure, unit-testable). */
data class CardDisplayValues(
    val countryDisplay: CardCountryDisplay = CardDisplaySettings.DEFAULT_COUNTRY_DISPLAY,
    val showYear: Boolean = true,
    val showRating: Boolean = true,
    val showType: Boolean = true,
    val showDetailsFlag: Boolean = true,
    // Round 75, item 4: Live TV channel cards (all shown = the
    // pre-round-75 channel card exactly).
    val showChannelLogo: Boolean = true,
    val showChannelName: Boolean = true,
    val showChannelCategory: Boolean = true
)

/**
 * Pure card-display logic, free of Compose/Android types so it is
 * unit-testable (CardDisplayRound70Test).
 */
object CardDisplayLogic {

    /**
     * Round 70, item 1 — the guaranteed gap (dp) between the year
     * and the country group on a card's year line. Long country
     * names used to stick to the year (fa and en): the row had no
     * weights, so each child was measured against the full row
     * width and the country name never ellipsised before touching
     * the year. The year now keeps its intrinsic width, this gap
     * is reserved next to it, and the country group takes only the
     * width left over ([countryMaxWidthDp]) and ellipsises inside
     * it — the name gives way, never the year or the gap.
     */
    const val YEAR_COUNTRY_GAP_DP = 8f

    /**
     * Width (dp) the country group may take on a year line
     * [rowWidthDp] wide whose year takes [yearWidthDp]: everything
     * except the year and the guaranteed gap, never negative. A
     * hidden/absent year passes 0 and no gap is reserved, so the
     * country can use the whole line.
     */
    fun countryMaxWidthDp(
        rowWidthDp: Float,
        yearWidthDp: Float,
        gapDp: Float = YEAR_COUNTRY_GAP_DP
    ): Float {
        val reserved = if (yearWidthDp > 0f) yearWidthDp + gapDp else 0f
        return (rowWidthDp - reserved).coerceAtLeast(0f)
    }

    /**
     * Backup resolution: every field is nullable in the backup — a
     * backup written before round 70 carries none of them, and null
     * restores the default for that field (the bottom-bar pattern),
     * so a restore lands exactly as the backup describes. Unknown
     * country-display names fall back to flag + name.
     */
    fun valuesFromBackup(
        countryDisplay: String?,
        showYear: Boolean?,
        showRating: Boolean?,
        showType: Boolean?,
        showDetailsFlag: Boolean?,
        // Round 75: nullable like the rest; a pre-round-75 backup
        // carries none of them and restores channel cards as before.
        showChannelLogo: Boolean? = null,
        showChannelName: Boolean? = null,
        showChannelCategory: Boolean? = null
    ): CardDisplayValues = CardDisplayValues(
        countryDisplay = CardCountryDisplay.fromStored(countryDisplay),
        showYear = showYear ?: true,
        showRating = showRating ?: true,
        showType = showType ?: true,
        showDetailsFlag = showDetailsFlag ?: true,
        showChannelLogo = showChannelLogo ?: true,
        showChannelName = showChannelName ?: true,
        showChannelCategory = showChannelCategory ?: true
    )
}

/**
 * Persisted card display settings as live state, in their own
 * one-purpose preferences file (the [GridColumnsStore] /
 * [BottomBarSettings] pattern). An absent key means the default.
 */
object CardDisplaySettings {
    val DEFAULT_COUNTRY_DISPLAY = CardCountryDisplay.FLAG_AND_NAME

    const val PREFS_NAME = "card_display"
    private const val KEY_COUNTRY_DISPLAY = "country_display"
    private const val KEY_SHOW_YEAR = "show_year"
    private const val KEY_SHOW_RATING = "show_rating"
    private const val KEY_SHOW_TYPE = "show_type"
    private const val KEY_SHOW_DETAILS_FLAG = "show_details_flag"
    // Round 75, item 4: Live TV channel-card parts.
    private const val KEY_SHOW_CHANNEL_LOGO = "show_channel_logo"
    private const val KEY_SHOW_CHANNEL_NAME = "show_channel_name"
    private const val KEY_SHOW_CHANNEL_CATEGORY = "show_channel_category"

    val countryDisplay = mutableStateOf(DEFAULT_COUNTRY_DISPLAY)
    val showYear = mutableStateOf(true)
    val showRating = mutableStateOf(true)
    val showType = mutableStateOf(true)
    val showDetailsFlag = mutableStateOf(true)
    val showChannelLogo = mutableStateOf(true)
    val showChannelName = mutableStateOf(true)
    val showChannelCategory = mutableStateOf(true)
    /** Round 84, item 3: whether the card-personalisation card in
     *  Settings -> Advanced is expanded. In-memory only, closed by
     *  default, and reset when Settings is left — expanded sections
     *  no longer stay open across section switches. Not persisted,
     *  not in backups. */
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
                    countryDisplay.value = CardCountryDisplay.fromStored(
                        prefs.getString(KEY_COUNTRY_DISPLAY, null)
                    )
                    showYear.value = prefs.getBoolean(KEY_SHOW_YEAR, true)
                    showRating.value = prefs.getBoolean(KEY_SHOW_RATING, true)
                    showType.value = prefs.getBoolean(KEY_SHOW_TYPE, true)
                    showDetailsFlag.value =
                        prefs.getBoolean(KEY_SHOW_DETAILS_FLAG, true)
                    showChannelLogo.value =
                        prefs.getBoolean(KEY_SHOW_CHANNEL_LOGO, true)
                    showChannelName.value =
                        prefs.getBoolean(KEY_SHOW_CHANNEL_NAME, true)
                    showChannelCategory.value =
                        prefs.getBoolean(KEY_SHOW_CHANNEL_CATEGORY, true)
                } catch (e: Exception) {
                    // Defaults stand; display choice is a convenience.
                }
                loaded = true
            }
        }
        return true
    }

    private fun persist(context: Context) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(KEY_COUNTRY_DISPLAY, countryDisplay.value.name)
                .putBoolean(KEY_SHOW_YEAR, showYear.value)
                .putBoolean(KEY_SHOW_RATING, showRating.value)
                .putBoolean(KEY_SHOW_TYPE, showType.value)
                .putBoolean(KEY_SHOW_DETAILS_FLAG, showDetailsFlag.value)
                .putBoolean(KEY_SHOW_CHANNEL_LOGO, showChannelLogo.value)
                .putBoolean(KEY_SHOW_CHANNEL_NAME, showChannelName.value)
                .putBoolean(KEY_SHOW_CHANNEL_CATEGORY, showChannelCategory.value)
                .apply()
        } catch (e: Exception) {
            // A failed write keeps the previous persisted values.
        }
        loaded = true
    }

    fun updateCountryDisplay(context: Context, display: CardCountryDisplay) {
        countryDisplay.value = display
        persist(context)
    }

    fun updateShowYear(context: Context, show: Boolean) {
        showYear.value = show
        persist(context)
    }

    fun updateShowRating(context: Context, show: Boolean) {
        showRating.value = show
        persist(context)
    }

    fun updateShowType(context: Context, show: Boolean) {
        showType.value = show
        persist(context)
    }

    fun updateShowDetailsFlag(context: Context, show: Boolean) {
        showDetailsFlag.value = show
        persist(context)
    }

    fun updateShowChannelLogo(context: Context, show: Boolean) {
        showChannelLogo.value = show
        persist(context)
    }

    fun updateShowChannelName(context: Context, show: Boolean) {
        showChannelName.value = show
        persist(context)
    }

    fun updateShowChannelCategory(context: Context, show: Boolean) {
        showChannelCategory.value = show
        persist(context)
    }

    /** Round 71, item 5: collapsible Settings card. Round 84,
     *  item 3: in-memory only (see [settingsCardExpanded]); the
     *  context parameter stays for the existing call sites. */
    fun updateSettingsCardExpanded(context: Context, expanded: Boolean) {
        settingsCardExpanded.value = expanded
    }

    /** Round 84, item 3: leaving Settings closes the card again. */
    fun resetSettingsCardExpanded() {
        settingsCardExpanded.value = false
    }

    /**
     * Backup import. Null fields (pre-round-70 backup) restore the
     * defaults; see [CardDisplayLogic.valuesFromBackup].
     */
    fun applyImported(
        context: Context,
        importedCountryDisplay: String?,
        importedShowYear: Boolean?,
        importedShowRating: Boolean?,
        importedShowType: Boolean?,
        importedShowDetailsFlag: Boolean?,
        // Round 75: null (pre-round-75 backup) restores shown.
        importedShowChannelLogo: Boolean? = null,
        importedShowChannelName: Boolean? = null,
        importedShowChannelCategory: Boolean? = null
    ) {
        val values = CardDisplayLogic.valuesFromBackup(
            importedCountryDisplay,
            importedShowYear,
            importedShowRating,
            importedShowType,
            importedShowDetailsFlag,
            importedShowChannelLogo,
            importedShowChannelName,
            importedShowChannelCategory
        )
        countryDisplay.value = values.countryDisplay
        showYear.value = values.showYear
        showRating.value = values.showRating
        showType.value = values.showType
        showDetailsFlag.value = values.showDetailsFlag
        showChannelLogo.value = values.showChannelLogo
        showChannelName.value = values.showChannelName
        showChannelCategory.value = values.showChannelCategory
        persist(context)
    }
}
