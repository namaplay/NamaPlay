package com.namaplay.app.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.namaplay.app.R
import com.namaplay.app.components.ColorPickerDialog
import com.namaplay.app.components.ColorPickerSheet
import com.namaplay.app.components.ColorSheetChoice
import com.namaplay.app.components.SettingsOptionRow
import com.namaplay.app.components.SettingsCardShape
import com.namaplay.app.components.SettingsRowShape
import com.namaplay.app.components.SettingsSectionTitle
import com.namaplay.app.components.SettingsSubPage
import com.namaplay.app.components.settingsFocusBorder
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.data.model.AppFont
import com.namaplay.app.data.model.EnglishFontType
import com.namaplay.app.data.model.FontSettings
import com.namaplay.app.data.model.FontType
import com.namaplay.app.navigation.bottomBarClearance
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.ui.theme.FontManager
import com.namaplay.app.ui.theme.colorOptionNames
import com.namaplay.app.ui.theme.colorOptions
import com.namaplay.app.ui.theme.glassDialogColor
import com.namaplay.app.ui.theme.chromePillColor
import com.namaplay.app.ui.theme.glassFill
import com.namaplay.app.utils.AppFontSize
import com.namaplay.app.utils.AppFontSizeState
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.utils.localizeDigits
import com.namaplay.app.utils.rememberAppFontSize
import kotlin.math.roundToInt
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Visibility
import com.namaplay.app.ui.theme.AppModalBottomSheet

/**
 * Round 30 — Font settings redesigned to the same modern pattern as
 * the subtitle settings (round 27) and the player-settings sections:
 * a live preview on top, then one clean row per setting. The font
 * size is a two-by-two grid (all 4 sizes, one tap each); each
 * language's font family is a single tap row (label + current font
 * name + chevron) opening a bottom sheet with the full option list.
 * Every setting, font choice and size option is unchanged — only the
 * layout moved. Saved values and the [FontSettings] model are untouched.
 *
 * Round 59, item 7 — a font colour row joins the page (presets +
 * custom picker, Default resets to the theme text colours); the
 * preview at the top recolours live with the pick.
 */
@Composable
fun FontSettingsScreen(
    navController: NavController?,
    onFontSettingsChanged: (FontSettings) -> Unit = {}
) {
    val context = LocalContext.current
    val language = LanguageUtils.getSavedLanguage(context)
    var fontSettings by remember { mutableStateOf(StorageUtils.loadFontSettings(context)) }
    val isPersian = fontSettings.forLanguage(language) is AppFont.Persian
    // App-wide UI text size; changing it recomposes the whole themed tree at once.
    val appFontSize by rememberAppFontSize()
    var showPersianFontSheet by remember { mutableStateOf(false) }
    var showEnglishFontSheet by remember { mutableStateOf(false) }
    // Round 59, item 7 — font colour grid sheet / custom picker.
    var showFontColorSheet by remember { mutableStateOf(false) }
    var showFontColorPicker by remember { mutableStateOf(false) }

    fun update(newSettings: FontSettings) {
        fontSettings = newSettings
        StorageUtils.saveFontSettings(context, newSettings)
        onFontSettingsChanged(newSettings)
    }

    val persianSample = stringResource(R.string.font_preview_fa)
    val englishSample = stringResource(R.string.font_preview_en)

    // Round 59, item 7 — preview text in the picked font colour,
    // derived exactly as the theme renders it (FontManager helper:
    // legible shade for the current surfaces; round 76, item 6:
    // the whole preview is content, so no softened variant grey).
    // Unset = the scheme's own text colours, as
    // before. Surfaces are composited over the background so glass
    // translucency counts toward the contrast check.
    val scheme = MaterialTheme.colorScheme
    val pickedFontColor = FontManager.fontColor(fontSettings)
    val previewSurfaces = listOf(
        scheme.background,
        scheme.surface.compositeOver(scheme.background),
        scheme.surfaceVariant.compositeOver(scheme.background)
    )
    val previewTextColor = pickedFontColor?.let {
        FontManager.readableFontColor(
            it, dark = scheme.background.luminance() <= 0.5f, surfaces = previewSurfaces
        )
    } ?: scheme.onSurface

    SettingsSubPage(
        title = stringResource(R.string.font_settings),
        navController = navController,
        icon = Icons.Default.TextFields
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                // Round 54, item 1: + navigation-bar clearance inside
                // the scroll (see bottomBarClearance).
                .padding(start = 16.dp, end = 16.dp, bottom = bottomBarClearance())
        ) {
            Text(
                text = stringResource(R.string.font_active_language,
                    stringResource(if (isPersian) R.string.font_language_persian
                        else R.string.font_language_english)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            // ---------- Live preview (moved to the top) ----------
            // Shows the currently selected fonts and sizes as they will
            // look, so every row below shows its effect immediately.
            SettingsSectionTitle(stringResource(R.string.font_preview), Icons.Default.Visibility)
            Column(
                modifier = Modifier.fillMaxWidth().clip(SettingsCardShape)
                    // Round 10: the font preview is a panel on the glass
                    // page — one uniform glass fill, not a solid variant slab.
                    .background(glassFill(MaterialTheme.colorScheme.surfaceVariant)).padding(16.dp)
            ) {
                Text(persianSample, style = MaterialTheme.typography.titleMedium,
                    color = previewTextColor,
                    fontFamily = FontManager.loadFontFamily(context, fontSettings.fontType)
                        ?: FontFamily.Default)
                Spacer(modifier = Modifier.height(8.dp))
                Text(englishSample, style = MaterialTheme.typography.bodyLarge,
                    color = previewTextColor,
                    fontFamily = FontManager.loadFontFamily(context, fontSettings.englishFontType)
                        ?: FontFamily.Default)
                Spacer(modifier = Modifier.height(8.dp))
                // Round 76, item 6: the digits are preview content
                // like the samples above, not a caption — primary
                // text colour (exact black for a black pick on
                // light surfaces), not the softened variant grey
                // (round-73 class).
                Text("0 1 2 3 4 5 6 7 8 9  ۰ ۱ ۲ ۳ ۴ ۵ ۶ ۷ ۸ ۹",
                    style = MaterialTheme.typography.bodyMedium,
                    color = previewTextColor,
                    fontFamily = FontManager.loadFontFamily(context, fontSettings,
                        if (isPersian) LanguageUtils.LANGUAGE_FARSI else LanguageUtils.LANGUAGE_ENGLISH)
                        ?: FontFamily.Default)
            }

            Spacer(Modifier.height(24.dp))

            // ---------- App font size ----------
            // Scales all interface text (not the font family above,
            // and not subtitles — those have their own size in Player
            // settings). A two-by-two grid with all 4 sizes; the whole
            // screen resizes live as soon as one is picked, and the
            // caption below names the current size and its scale.
            SettingsSectionTitle(stringResource(R.string.font_size_section), Icons.Default.FormatSize)
            FontSizeGrid(
                selected = appFontSize,
                onSelect = { AppFontSizeState.update(context, it) }
            )
            Text(
                text = fontSizeName(appFontSize) + " · " +
                    // Display-time only: Persian digits + ٪ in FA, Latin digits + % in EN.
                    "${appFontSize.scale.times(100).roundToInt()}${if (language == LanguageUtils.LANGUAGE_FARSI) "٪" else "%"}"
                        .localizeDigits(language),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )

            Spacer(Modifier.height(24.dp))

            // ---------- Font families: one tap row per language ----------
            // The row label is the language (with the "Current language"
            // badge on the active one, as before) and the value is the
            // saved font name, rendered in that font. Tapping opens the
            // bottom sheet with the full option list; the per-option
            // preview samples live there now instead of inline.
            FontSettingRow(
                label = stringResource(R.string.font_persian_section) +
                    if (isPersian) " · ${stringResource(R.string.font_active_badge)}" else "",
                value = fontTypeName(fontSettings.fontType),
                valueFontFamily = FontManager.loadFontFamily(context, fontSettings.fontType),
                onClick = { showPersianFontSheet = true },
                focusKey = "font-fa-row"
            )

            Spacer(Modifier.height(12.dp))

            FontSettingRow(
                label = stringResource(R.string.font_english_section) +
                    if (!isPersian) " · ${stringResource(R.string.font_active_badge)}" else "",
                value = englishFontTypeName(fontSettings.englishFontType),
                valueFontFamily = FontManager.loadFontFamily(context, fontSettings.englishFontType),
                onClick = { showEnglishFontSheet = true },
                focusKey = "font-en-row"
            )
            if (!FontManager.isAvailable(context, fontSettings.englishFontType)) {
                Text(stringResource(R.string.font_english_missing_selection),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp))
            }

            Spacer(Modifier.height(24.dp))

            // ---------- Font colour (round 59, item 7) ----------
            // Same tap row + colour grid sheet as the theme colours:
            // the current pick as a circle on the right, the unset
            // dash until a colour is picked (theme text colours apply
            // unchanged), presets + custom hex/RGB picker in the
            // sheet, and a Default swatch there to reset. The preview
            // above recolours live on every pick.
            FontColorRow(
                label = stringResource(R.string.font_color),
                colorArgb = fontSettings.fontColorArgb
                    ?.takeIf { (it ushr 24) != 0 }
                    ?: Color.Transparent.toArgb(),
                onClick = { showFontColorSheet = true },
                focusKey = "font-color-row"
            )
            Text(
                text = stringResource(R.string.font_color_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))

            if (showPersianFontSheet) {
                FontPickerSheet(
                    title = stringResource(R.string.font_persian_section),
                    entries = FontType.entries.map { type ->
                        FontPickerEntry(
                            name = fontTypeName(type),
                            description = if (type == FontType.VAZIRMATN)
                                stringResource(R.string.font_vazirmatn_desc) else null,
                            previewText = persianSample,
                            family = FontManager.loadFontFamily(context, type),
                            isSelected = fontSettings.fontType == type,
                            onSelect = { update(fontSettings.copy(fontType = type)) },
                            focusKey = "font-fa-${type.name}"
                        )
                    },
                    previewPersianText = persianSample,
                    previewEnglishText = englishSample,
                    onDismiss = { showPersianFontSheet = false }
                )
            }
            if (showEnglishFontSheet) {
                FontPickerSheet(
                    title = stringResource(R.string.font_english_section),
                    // There are no English TTFs in a normal checkout. Hide unavailable
                    // families rather than implying they can be rendered as previews.
                    entries = EnglishFontType.entries
                        .filter { FontManager.isAvailable(context, it) }.map { type ->
                            FontPickerEntry(
                                name = englishFontTypeName(type),
                                description = null,
                                previewText = englishSample,
                                family = FontManager.loadFontFamily(context, type),
                                isSelected = fontSettings.englishFontType == type,
                                onSelect = { update(fontSettings.copy(englishFontType = type)) },
                                focusKey = "font-en-${type.name}"
                            )
                        },
                    previewPersianText = persianSample,
                    previewEnglishText = englishSample,
                    onDismiss = { showEnglishFontSheet = false }
                )
            }
            if (showFontColorSheet) {
                // Presets: white/black (the plain text colours) plus
                // the ten theme swatches, then Default (unset/reset,
                // drawn with the dash). No transparency slider: the
                // stored colour is opaque ARGB. Picks apply live, so
                // the preview and the whole screen recolour at once.
                val fontColorChoices = listOf(
                    ColorSheetChoice(
                        Color.White.toArgb(), stringResource(R.string.color_white)
                    ),
                    ColorSheetChoice(
                        Color.Black.toArgb(), stringResource(R.string.color_black)
                    )
                ) + colorOptions.mapIndexed { index, color ->
                    ColorSheetChoice(color.toArgb(), stringResource(colorOptionNames[index]))
                } + ColorSheetChoice(
                    Color.Transparent.toArgb(), stringResource(R.string.font_color_default),
                    showEmptyIndicator = true
                )
                ColorPickerSheet(
                    title = stringResource(R.string.font_color),
                    colors = fontColorChoices,
                    selectedColor = fontSettings.fontColorArgb
                        ?.takeIf { (it ushr 24) != 0 }
                        ?: Color.Transparent.toArgb(),
                    onColorSelected = { argb ->
                        // The Default swatch resets to unset; any
                        // other swatch stores its opaque ARGB.
                        update(fontSettings.copy(
                            fontColorArgb = if (argb == Color.Transparent.toArgb()) null
                                else Color(argb).copy(alpha = 1f).toArgb()
                        ))
                    },
                    onCustomColorClick = {
                        showFontColorSheet = false
                        showFontColorPicker = true
                    },
                    onDismiss = { showFontColorSheet = false }
                )
            }
            if (showFontColorPicker) {
                ColorPickerDialog(
                    // No pick yet: start from the text colour on screen.
                    initialColor = (pickedFontColor ?: scheme.onSurface).toArgb(),
                    onDismiss = { showFontColorPicker = false },
                    onColorSelected = { argb ->
                        // The dialog's "None" (transparent) resets to
                        // unset, like the Default swatch; a real pick
                        // is stored opaque.
                        update(fontSettings.copy(
                            fontColorArgb = if ((argb ushr 24) == 0) null
                                else Color(argb).copy(alpha = 1f).toArgb()
                        ))
                        showFontColorPicker = false
                    }
                )
            }
        }
    }
}

/** Localised name of one app font size (Small / Default / Large / Extra large). */
@Composable
private fun fontSizeName(size: AppFontSize): String = stringResource(when (size) {
    AppFontSize.SMALL -> R.string.font_size_small
    AppFontSize.DEFAULT -> R.string.font_size_default
    AppFontSize.LARGE -> R.string.font_size_large
    AppFontSize.EXTRA_LARGE -> R.string.font_size_extra_large
})

/** Localised name of one Persian font family. */
@Composable
private fun fontTypeName(type: FontType): String = stringResource(when (type) {
    FontType.DEFAULT -> R.string.font_system_default
    FontType.VAZIRMATN -> R.string.font_vazirmatn
    FontType.SAMIM -> R.string.font_samim
    FontType.SHABNAM -> R.string.font_shabnam
    FontType.SAHEL -> R.string.font_sahel
    FontType.GANDOM -> R.string.font_gandom
})

/** Localised name of one English font family. */
@Composable
private fun englishFontTypeName(type: EnglishFontType): String = stringResource(when (type) {
    EnglishFontType.DEFAULT -> R.string.font_system_default
    EnglishFontType.INTER -> R.string.font_inter
    EnglishFontType.POPPINS -> R.string.font_poppins
    EnglishFontType.MONTSERRAT -> R.string.font_montserrat
    EnglishFontType.NUNITO -> R.string.font_nunito
    EnglishFontType.LATO -> R.string.font_lato
})

/**
 * The four app font sizes as a two-by-two grid in a single glass
 * panel, one cell per size. A single row of four would squeeze the
 * longest names ("Extra large") on narrow phones; the grid gives
 * every name room. The selected cell is a filled primary pill;
 * every cell is its own focus target so a TV remote can move across
 * them with the D-pad and pick with OK.
 */
@Composable
private fun FontSizeGrid(
    selected: AppFontSize,
    onSelect: (AppFontSize) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SettingsCardShape)
            .background(glassFill(MaterialTheme.colorScheme.surfaceVariant))
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AppFontSize.entries.chunked(2).forEach { rowSizes ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                rowSizes.forEach { size ->
                    FontSizeSegment(
                        name = fontSizeName(size),
                        isSelected = selected == size,
                        focusKey = "font-size-${size.name}",
                        onSelect = { onSelect(size) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun FontSizeSegment(
    name: String,
    isSelected: Boolean,
    focusKey: String,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    Box(
        modifier = modifier
            .tvFocusItem(focusKey)
            .settingsFocusBorder(isFocused, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(
                when {
                    isSelected -> MaterialTheme.colorScheme.primary
                    isFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    else -> Color.Transparent
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) { onSelect() }
            .padding(vertical = 10.dp, horizontal = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color = if (isSelected)
                MaterialTheme.colorScheme.onPrimary
            else
                MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * One font-family setting as a single row: label on the left, the
 * current font name (rendered in that font) on the right, with a
 * chevron. Tapping opens the font picker sheet for that language.
 * Mirrors the subtitle colour rows' sheet-opening row in Player settings.
 */
@Composable
private fun FontSettingRow(
    label: String,
    value: String,
    valueFontFamily: FontFamily?,
    onClick: () -> Unit,
    focusKey: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(SettingsRowShape)
            .background(chromePillColor())
            .then(if (focusKey != null) Modifier.tvFocusItem(focusKey) else Modifier)
            .tvFocusBorder(SettingsRowShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            // The label takes the space the value + chevron leave;
            // it wraps to a second line rather than pushing them out
            // (the "Current language" badge makes it long).
            modifier = Modifier.weight(1f)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = valueFontFamily ?: FontFamily.Default,
                // Round 76, item 6: the current font name is the
                // row's content, not a caption — primary text
                // colour, not the softened variant grey.
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 12.dp)
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Round 59, item 7 — the font colour setting as a single row: label
 * on the left, the current pick as a circle plus a chevron on the
 * right. Tapping opens the colour grid sheet. Transparent [colorArgb]
 * is the unset state (theme text colours), drawn with the same dash
 * as the theme background/surface rows; the circle shows the raw
 * pick, while rendering uses its legible shade (see
 * FontManager.readableFontColor) — the preview above shows that.
 */
@Composable
private fun FontColorRow(
    label: String,
    colorArgb: Int,
    onClick: () -> Unit,
    focusKey: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(SettingsRowShape)
            .background(chromePillColor())
            .then(if (focusKey != null) Modifier.tvFocusItem(focusKey) else Modifier)
            .tvFocusBorder(SettingsRowShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (colorArgb == Color.Transparent.toArgb())
                            Color.Gray.copy(alpha = 0.3f)
                        else Color(colorArgb)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (colorArgb == Color.Transparent.toArgb()) {
                    Text(
                        text = "—",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** One option inside a [FontPickerSheet]: the same row the screen used to show inline. */
private data class FontPickerEntry(
    val name: String,
    val description: String?,
    val previewText: String,
    val family: FontFamily?,
    val isSelected: Boolean,
    val onSelect: () -> Unit,
    val focusKey: String
)

/**
 * Bottom sheet listing every font family for one language, each row
 * with its name and a preview sample in that font (the rows the
 * screen used to show inline). Selecting applies live — the sheet
 * stays open, like the colour sheets — and Close dismisses it.
 * Same sheet frame as the colour picker / links sheets:
 * glass dialog colour, drag handle, 70% height cap, scrollable list.
 *
 * Round 31 — a live preview panel sits at the top of the sheet,
 * outside the scrollable list, so it never scrolls away: it shows
 * the Persian + English samples in the currently selected font (with
 * that font's name), and updates on every tap because it reads the
 * selected entry from the same live state the rows write. The user
 * sees the result the moment they tap, without closing the sheet or
 * scrolling back up to the page preview.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FontPickerSheet(
    title: String,
    entries: List<FontPickerEntry>,
    previewPersianText: String,
    previewEnglishText: String,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    // The selected entry is derived from the same live state the rows
    // write (fontSettings), so this panel recomposes on every tap.
    val selectedEntry = entries.firstOrNull { it.isSelected }
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = glassDialogColor(),
        dragHandle = { BottomSheetDefaults.DragHandle() },
        contentWindowInsets = { WindowInsets.navigationBars }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.7f)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(16.dp))
            // Sticky live preview — outside the scrollable list below,
            // so it stays pinned at the top while options scroll under it.
            FontPickerSheetPreview(
                fontName = selectedEntry?.name,
                family = selectedEntry?.family,
                persianText = previewPersianText,
                englishText = previewEnglishText
            )
            Spacer(modifier = Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                entries.forEach { entry ->
                    SettingsOptionRow(
                        label = entry.name,
                        description = entry.description,
                        isSelected = entry.isSelected,
                        onSelect = entry.onSelect,
                        previewText = entry.previewText,
                        previewFontFamily = entry.family,
                        focusKey = entry.focusKey
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.close))
                }
            }
        }
    }
}

/**
 * Round 31 — live preview panel for a font picker sheet: the
 * selected font's name plus the Persian and English samples rendered
 * in that font (same samples as the page preview above the rows).
 * The panel is a plain composable; it is the caller that keeps it
 * outside the sheet's scrollable list, so it stays visible while
 * the option list scrolls. Null family (system default) falls back
 * to FontFamily.Default, like the rows do.
 */
@Composable
private fun FontPickerSheetPreview(
    fontName: String?,
    family: FontFamily?,
    persianText: String,
    englishText: String
) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(SettingsCardShape)
            .background(glassFill(MaterialTheme.colorScheme.surfaceVariant)).padding(16.dp)
    ) {
        if (fontName != null) {
            Text(
                text = fontName,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                // Round 76, item 6: selected font name is content,
                // not a caption — primary text colour.
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        Text(
            text = persianText,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontFamily = family ?: FontFamily.Default
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = englishText,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontFamily = family ?: FontFamily.Default
        )
    }
}
