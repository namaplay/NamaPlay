package com.namaplay.app.screens.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.namaplay.app.R
import com.namaplay.app.components.ColorPickerDialog
import com.namaplay.app.components.ColorPickerSheet
import com.namaplay.app.components.ColorSheetChoice
import com.namaplay.app.components.SettingsOptionRow
import com.namaplay.app.components.SettingsRowShape
import com.namaplay.app.components.SettingsGroupCard
import com.namaplay.app.components.SettingsSectionTitle
import com.namaplay.app.components.SettingsToggleRow
import com.namaplay.app.components.SettingsSubPage
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.navigation.bottomBarClearance
import com.namaplay.app.utils.CustomBackgroundLogic
import com.namaplay.app.utils.CustomBackgroundSettings
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.localizeDigits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.ui.theme.ThemeManager
import com.namaplay.app.ui.theme.chromePillColor
import com.namaplay.app.ui.theme.ThemeMode
import com.namaplay.app.ui.theme.ThemeSettings
import com.namaplay.app.ui.theme.VisualStyle
import com.namaplay.app.ui.theme.defaultSecondaryColor
import com.namaplay.app.ui.theme.colorOptions
import com.namaplay.app.ui.theme.colorOptionNames
import com.namaplay.app.ui.theme.defaultPrimaryColor
import com.namaplay.app.ui.theme.effectivePrimaryColor
import com.namaplay.app.ui.theme.effectiveSecondaryColor
import com.namaplay.app.ui.theme.effectiveBackgroundColor
import com.namaplay.app.ui.theme.effectiveSurfaceColor
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SettingsBrightness

/**
 * Full-page Theme settings (theme mode + primary colour).
 *
 * Replaces the previous inline drop-down card so that it can be
 * navigated comfortably with an Android TV remote.
 */
@Composable
fun ThemeSettingsScreen(
    navController: NavController?,
    onThemeSettingsChanged: (ThemeSettings) -> Unit = {}
) {
    val context = LocalContext.current
    val themeManager = remember { ThemeManager(context) }
    var themeSettings by remember { mutableStateOf(themeManager.loadThemeSettings()) }
    // Which colour the grid sheet is open for, if any.
    var colorSheetTarget by remember { mutableStateOf<ThemeColorTarget?>(null) }
    // Which custom colour the picker dialog is open for, if any.
    var customPickerTarget by remember { mutableStateOf<ThemeColorTarget?>(null) }

    // The ten named preset swatches, offered in the colour sheets;
    // the same swatches the screen used to show inline.
    val themeColorChoices = colorOptions.mapIndexed { index, color ->
        ColorSheetChoice(color.toArgb(), stringResource(colorOptionNames[index]))
    }

    fun update(newSettings: ThemeSettings) {
        themeSettings = newSettings
        themeManager.saveThemeSettings(newSettings)
        onThemeSettingsChanged(newSettings)
    }

    SettingsSubPage(
        title = stringResource(R.string.theme_settings),
        navController = navController,
        icon = Icons.Default.FormatColorFill
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            // Round 54, item 1: navigation-bar clearance (bottomBarClearance).
            contentPadding = PaddingValues(bottom = bottomBarClearance())
        ) {
            // ---------- Theme mode ----------
            item(key = "theme-mode-title") {
                SettingsSectionTitle(stringResource(R.string.theme_mode), Icons.Default.SettingsBrightness)
            }
            item(key = "theme-mode-light") {
                SettingsOptionRow(
                    label = stringResource(R.string.theme_light),
                    icon = Icons.Default.LightMode,
                    isSelected = themeSettings.themeMode == ThemeMode.LIGHT,
                    onSelect = { update(themeSettings.copy(themeMode = ThemeMode.LIGHT)) }
                )
            }
            item(key = "theme-mode-dark") {
                SettingsOptionRow(
                    label = stringResource(R.string.theme_dark),
                    icon = Icons.Default.DarkMode,
                    isSelected = themeSettings.themeMode == ThemeMode.DARK,
                    onSelect = { update(themeSettings.copy(themeMode = ThemeMode.DARK)) }
                )
            }
            item(key = "theme-mode-system") {
                SettingsOptionRow(
                    label = stringResource(R.string.theme_system),
                    icon = Icons.Default.PhoneAndroid,
                    isSelected = themeSettings.themeMode == ThemeMode.SYSTEM,
                    onSelect = { update(themeSettings.copy(themeMode = ThemeMode.SYSTEM)) }
                )
            }

            item(key = "theme-mode-space") { Spacer(modifier = Modifier.height(20.dp)) }
            item(key = "theme-style-title") { SettingsSectionTitle(stringResource(R.string.theme_style), Icons.Default.Palette) }
            items(VisualStyle.entries, key = { "theme-style-${it.name}" }) { style ->
                SettingsOptionRow(
                    label = stringResource(when (style) {
                        VisualStyle.DEFAULT -> R.string.style_default
                        VisualStyle.GLASS -> R.string.style_glass
                        VisualStyle.NEON_GLASS -> R.string.style_neon_glass
                    }),
                    description = stringResource(when (style) {
                        VisualStyle.DEFAULT -> R.string.style_default_hint
                        VisualStyle.GLASS -> R.string.style_glass_hint
                        VisualStyle.NEON_GLASS -> R.string.style_neon_glass_hint
                    }),
                    isSelected = themeSettings.style == style,
                    icon = when (style) {
                        VisualStyle.DEFAULT -> Icons.Default.Apps
                        VisualStyle.GLASS -> Icons.Default.BlurOn
                        VisualStyle.NEON_GLASS -> Icons.Default.AutoAwesome
                    },
                    onSelect = { update(themeSettings.copy(style = style)) }
                )
            }
            item(key = "theme-style-space") { Spacer(modifier = Modifier.height(24.dp)) }

            // ---------- Primary colour ----------
            // One tap row: the current colour as a circle on the right.
            // Tapping opens the colour grid sheet; the full hex/RGB
            // picker is reached from inside that sheet.
            item(key = "theme-primary-row") {
                ThemeColorRow(
                    label = stringResource(R.string.primary_color),
                    colorArgb = themeSettings.effectivePrimaryColor.toArgb(),
                    onClick = { colorSheetTarget = ThemeColorTarget.PRIMARY },
                    focusKey = "theme-primary-row"
                )
            }

            item(key = "theme-primary-space") { Spacer(modifier = Modifier.height(12.dp)) }

            // ---------- Secondary colour / glow ----------
            item(key = "theme-secondary-row") {
                ThemeColorRow(
                    label = stringResource(R.string.secondary_color),
                    colorArgb = themeSettings.effectiveSecondaryColor.toArgb(),
                    onClick = { colorSheetTarget = ThemeColorTarget.SECONDARY },
                    focusKey = "theme-secondary-row"
                )
            }

            item(key = "theme-secondary-space") { Spacer(modifier = Modifier.height(12.dp)) }

            // ---------- Background colour ----------
            // Same tap row as the other colour sections. Until a colour is
            // picked the style's own background applies, shown as the
            // unset dash in the circle; the sheet offers a Default swatch
            // to go back to it.
            item(key = "theme-background-row") {
              Column(Modifier.fillMaxWidth()) {
                // Round 75, item 6: while a custom background image
                // is on it replaces this colour — the row is
                // disabled (saved colour kept, restored when the
                // image is removed) and says so underneath.
                remember(context) { CustomBackgroundSettings.ensureLoaded(context) }
                val customBackgroundActive = CustomBackgroundSettings.isActive
                ThemeColorRow(
                    label = stringResource(R.string.background_color),
                    colorArgb = themeSettings.effectiveBackgroundColor?.toArgb()
                        ?: Color.Transparent.toArgb(),
                    onClick = { colorSheetTarget = ThemeColorTarget.BACKGROUND },
                    focusKey = "theme-background-row",
                    enabled = !customBackgroundActive
                )
                if (customBackgroundActive) {
                    Text(
                        text = stringResource(
                            R.string.background_color_overridden
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                    )
                }
              }
            }
            item(key = "theme-background-space") { Spacer(modifier = Modifier.height(12.dp)) }

            // ---------- Custom background image (round 75, item 6) ----------
            item(key = "theme-custom-background") {
                CustomBackgroundSection()
            }
            item(key = "theme-custom-background-space") {
                Spacer(modifier = Modifier.height(12.dp))
            }

            // ---------- Card & button colour (round 48, item 3) ----------
            // Fourth theme colour, same tap row + unset dash pattern as
            // the background: until picked, the style's own surface
            // applies to cards/buttons/chips; the sheet offers a Default
            // swatch to go back to it.
            item(key = "theme-surface-row") {
                ThemeColorRow(
                    label = stringResource(R.string.surface_color),
                    colorArgb = themeSettings.effectiveSurfaceColor?.toArgb()
                        ?: Color.Transparent.toArgb(),
                    onClick = { colorSheetTarget = ThemeColorTarget.SURFACE },
                    focusKey = "theme-surface-row"
                )
            }
            item(key = "theme-surface-space") { Spacer(modifier = Modifier.height(24.dp)) }
            item(key = "theme-style-reset") {
                SettingsOptionRow(
                    label = stringResource(R.string.theme_reset_style),
                    icon = Icons.Default.Refresh,
                    isSelected = false,
                    onSelect = { update(themeSettings.copy(style = VisualStyle.DEFAULT,
                        primaryColor = defaultPrimaryColor, secondaryColor = defaultSecondaryColor,
                        customPrimaryColor = null, customSecondaryColor = null,
                        backgroundColor = null, customBackgroundColor = null,
                        surfaceColor = null, customSurfaceColor = null)) }
                )
            }
            item(key = "theme-bottom-hint") {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.theme_color_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }

    // ---------- Colour grid sheets ----------
    // No transparency slider: the theme model stores opaque ARGB
    // colours and has no per-colour transparency to wire it to.
    colorSheetTarget?.let { target ->
        // The background section also offers a Default swatch (the
        // transparent "no colour" choice, drawn with a dash): picking it
        // clears the tint and goes back to the style's own background.
        // Primary/secondary always hold a real colour, so they get no
        // such swatch.
        val sheetChoices = if (target == ThemeColorTarget.BACKGROUND ||
            target == ThemeColorTarget.SURFACE) {
            themeColorChoices + ColorSheetChoice(
                Color.Transparent.toArgb(), stringResource(R.string.color_default),
                showEmptyIndicator = true
            )
        } else themeColorChoices
        ColorPickerSheet(
            title = stringResource(when (target) {
                ThemeColorTarget.PRIMARY -> R.string.primary_color
                ThemeColorTarget.SECONDARY -> R.string.secondary_color
                ThemeColorTarget.BACKGROUND -> R.string.background_color
                ThemeColorTarget.SURFACE -> R.string.surface_color
            }),
            colors = sheetChoices,
            selectedColor = when (target) {
                ThemeColorTarget.PRIMARY -> themeSettings.effectivePrimaryColor.toArgb()
                ThemeColorTarget.SECONDARY -> themeSettings.effectiveSecondaryColor.toArgb()
                ThemeColorTarget.BACKGROUND -> themeSettings.effectiveBackgroundColor?.toArgb()
                    ?: Color.Transparent.toArgb()
                ThemeColorTarget.SURFACE -> themeSettings.effectiveSurfaceColor?.toArgb()
                    ?: Color.Transparent.toArgb()
            },
            onColorSelected = { argb ->
                update(when (target) {
                    ThemeColorTarget.PRIMARY -> themeSettings.copy(
                        primaryColor = Color(argb), customPrimaryColor = null
                    )
                    ThemeColorTarget.SECONDARY -> themeSettings.copy(
                        secondaryColor = Color(argb), customSecondaryColor = null
                    )
                    // The Default swatch clears the tint; any other swatch sets it.
                    ThemeColorTarget.BACKGROUND -> if (argb == Color.Transparent.toArgb()) {
                        themeSettings.copy(backgroundColor = null, customBackgroundColor = null)
                    } else themeSettings.copy(
                        backgroundColor = Color(argb), customBackgroundColor = null
                    )
                    // The Default swatch clears the tint; any other swatch sets it.
                    ThemeColorTarget.SURFACE -> if (argb == Color.Transparent.toArgb()) {
                        themeSettings.copy(surfaceColor = null, customSurfaceColor = null)
                    } else themeSettings.copy(
                        surfaceColor = Color(argb), customSurfaceColor = null
                    )
                })
            },
            onCustomColorClick = {
                colorSheetTarget = null
                customPickerTarget = target
            },
            onDismiss = { colorSheetTarget = null }
        )
    }

    // ---------- Custom colour picker ----------
    customPickerTarget?.let { target ->
        val initial = when (target) {
            ThemeColorTarget.PRIMARY -> themeSettings.customPrimaryColor ?: themeSettings.primaryColor
            ThemeColorTarget.SECONDARY -> themeSettings.customSecondaryColor ?: themeSettings.secondaryColor
            // No pick yet: start from the background actually on screen.
            ThemeColorTarget.BACKGROUND -> themeSettings.customBackgroundColor
                ?: themeSettings.backgroundColor ?: MaterialTheme.colorScheme.background
            // No pick yet: start from the surface actually on screen.
            ThemeColorTarget.SURFACE -> themeSettings.customSurfaceColor
                ?: themeSettings.surfaceColor ?: MaterialTheme.colorScheme.surface
        }
        ColorPickerDialog(
            initialColor = initial.toArgb(),
            onDismiss = { customPickerTarget = null },
            onColorSelected = { argb ->
                update(when (target) {
                    ThemeColorTarget.PRIMARY -> themeSettings.copy(customPrimaryColor = Color(argb))
                    ThemeColorTarget.SECONDARY -> themeSettings.copy(customSecondaryColor = Color(argb))
                    ThemeColorTarget.BACKGROUND -> themeSettings.copy(customBackgroundColor = Color(argb))
                    ThemeColorTarget.SURFACE -> themeSettings.copy(customSurfaceColor = Color(argb))
                })
                customPickerTarget = null
            }
        )
    }
}

private enum class ThemeColorTarget { PRIMARY, SECONDARY, BACKGROUND, SURFACE }

/**
 * One theme colour setting as a single row: label on the left, the
 * current colour as a circle plus a chevron on the right. Tapping opens
 * the colour grid sheet for that colour. Same pattern as the subtitle
 * colour rows in PlayerSettingsScreen.
 */
@Composable
private fun ThemeColorRow(
    label: String,
    colorArgb: Int,
    onClick: () -> Unit,
    focusKey: String? = null,
    // Round 75: the background-colour row is disabled while a
    // custom background image replaces it.
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(SettingsRowShape)
            .background(chromePillColor())
            .then(if (focusKey != null) Modifier.tvFocusItem(focusKey) else Modifier)
            .tvFocusBorder(SettingsRowShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant,
            // Round 76, item 8 sweep: the label takes the space
            // the swatch + chevron leave and wraps inside it,
            // never squeezing into the circle.
            modifier = Modifier.weight(1f).padding(end = 8.dp)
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
                    )
                    .border(
                        1.dp, MaterialTheme.colorScheme.outlineVariant,
                        CircleShape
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

/**
 * Round 75, item 6 — custom background image controls, under the
 * background-colour row it overrides. Photo picker (no storage
 * permission); the pick is copied/downscaled into app storage by
 * [CustomBackgroundSettings]. Phone only, like Backup: TV has no
 * photo picker to launch. While the image is on it replaces the
 * background colour (row above disabled + note) and the poster
 * ambient background; removing it restores both, saved colour kept.
 */
@Composable
private fun CustomBackgroundSection() {
    val context = LocalContext.current
    if (DeviceUtils.isTv(context)) return
    remember(context) { CustomBackgroundSettings.ensureLoaded(context) }
    val enabled = CustomBackgroundSettings.enabled.value
    val hasImage = CustomBackgroundSettings.hasImage.value
    val dimPercent = CustomBackgroundSettings.dimPercent.value
    val blurEnabled = CustomBackgroundSettings.blurEnabled.value
    val language = LanguageUtils.getSavedLanguage(context)
    val scope = rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }

    // Round 76, item 1: GetContent, not PickVisualMedia — on
    // Jason's A26 every photo-picker pick failed to import
    // («استفاده از آن تصویر ممکن نشد»); the gallery GetContent
    // contract is the one the in-player subtitle picker already
    // proves on his phone, and its read grant is reliable. The
    // import copies the pick immediately, so the temporary grant
    // is enough and no storage permission is needed.
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        importing = true
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                CustomBackgroundSettings.importImage(context, uri)
            }
            importing = false
            if (!ok) {
                Toast.makeText(
                    context,
                    context.getString(R.string.custom_background_failed),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    SettingsGroupCard {
        SettingsSectionTitle(
            stringResource(R.string.custom_background_title),
            Icons.Default.Image
        )
        Text(
            text = stringResource(R.string.custom_background_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
        if (enabled && !hasImage) {
            // Enabled by a restored backup, but the image itself is
            // device-only and is not on this device (yet).
            Text(
                text = stringResource(R.string.custom_background_missing),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        if (hasImage && enabled) {
            Text(
                text = stringResource(R.string.custom_background_override_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { picker.launch("image/*") },
                enabled = !importing,
                modifier = Modifier.weight(1f).tvFocusBorder(CircleShape)
            ) {
                Text(
                    stringResource(
                        if (hasImage) R.string.custom_background_change
                        else R.string.custom_background_pick
                    )
                )
            }
            if (hasImage) {
                OutlinedButton(
                    onClick = { CustomBackgroundSettings.removeImage(context) },
                    enabled = !importing,
                    modifier = Modifier.weight(1f).tvFocusBorder(CircleShape)
                ) {
                    Text(stringResource(R.string.custom_background_remove))
                }
            }
        }
        if (hasImage) {
            SettingsToggleRow(
                title = stringResource(R.string.custom_background_enabled_title),
                hint = stringResource(R.string.custom_background_enabled_hint),
                checked = enabled,
                focusKey = "theme-custom-background-enabled",
                icon = Icons.Default.Image
            ) { CustomBackgroundSettings.updateEnabled(context, it) }
            if (enabled) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            stringResource(R.string.custom_background_dim_title),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            stringResource(R.string.custom_background_dim_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        stringResource(
                            R.string.custom_background_dim_value, dimPercent
                        ).localizeDigits(language),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clip(CircleShape)
                            .background(chromePillColor())
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
                Slider(
                    value = dimPercent.toFloat(),
                    onValueChange = {
                        CustomBackgroundSettings.updateDimPercent(
                            context, it.toInt()
                        )
                    },
                    valueRange = CustomBackgroundLogic.MIN_DIM_PERCENT.toFloat()..
                        CustomBackgroundLogic.MAX_DIM_PERCENT.toFloat(),
                    steps = 15,
                    modifier = Modifier.fillMaxWidth()
                        .tvFocusItem("theme-custom-background-dim")
                )
                SettingsToggleRow(
                    title = stringResource(R.string.custom_background_blur_title),
                    hint = stringResource(R.string.custom_background_blur_hint),
                    checked = blurEnabled,
                    focusKey = "theme-custom-background-blur",
                    icon = Icons.Default.BlurOn
                ) { CustomBackgroundSettings.updateBlurEnabled(context, it) }
            }
        }
    }
}
