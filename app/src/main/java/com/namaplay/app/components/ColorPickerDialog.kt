package com.namaplay.app.components

import com.namaplay.app.utils.cachedRegex

import android.graphics.Color as AndroidColor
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.namaplay.app.R
import com.namaplay.app.ui.theme.PlayerAlertDialog as AlertDialog
import com.namaplay.app.ui.theme.contrastingOn
import com.namaplay.app.ui.theme.glassDialogColor
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.localizeDigits
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Palette
import com.namaplay.app.ui.theme.AppModalBottomSheet

private val HEX_REGEX = cachedRegex("^#?[0-9a-fA-F]{6}$")

private fun toHex(red: Int, green: Int, blue: Int): String =
    String.format("#%02X%02X%02X", red, green, blue)

private fun parseHex(hex: String): Triple<Int, Int, Int>? {
    val clean = hex.trim().removePrefix("#")
    if (!HEX_REGEX.matches(hex.trim())) return null
    return try {
        Triple(
            clean.substring(0, 2).toInt(16),
            clean.substring(2, 4).toInt(16),
            clean.substring(4, 6).toInt(16)
        )
    } catch (_: NumberFormatException) {
        null
    }
}

/**
 * Shared colour picker: hex input (#RRGGBB, validated) plus RGB sliders.
 *
 * The initial colour's alpha is preserved in the result; only the RGB
 * channels are edited. "None" selects a fully transparent colour.
 */
@Composable
fun ColorPickerDialog(
    initialColor: Int,
    onDismiss: () -> Unit,
    onColorSelected: (Int) -> Unit
) {
    val initialAlpha = AndroidColor.alpha(initialColor)
    var red by remember { mutableIntStateOf(AndroidColor.red(initialColor)) }
    var green by remember { mutableIntStateOf(AndroidColor.green(initialColor)) }
    var blue by remember { mutableIntStateOf(AndroidColor.blue(initialColor)) }
    var hexText by remember { mutableStateOf(toHex(red, green, blue)) }
    var hexError by remember { mutableStateOf(false) }

    fun applyHex(text: String) {
        hexText = text
        val parsed = parseHex(text)
        if (parsed != null) {
            red = parsed.first
            green = parsed.second
            blue = parsed.third
            hexError = false
        } else {
            // Only flag an error once the text looks like a finished code;
            // partial input while typing stays editable.
            hexError = text.trim().length >= 6
        }
    }

    fun applyChannel(channel: Int, value: Int) {
        when (channel) {
            0 -> red = value
            1 -> green = value
            else -> blue = value
        }
        hexText = toHex(red, green, blue)
        hexError = false
    }

    val selectedArgb = AndroidColor.argb(initialAlpha, red, green, blue)
    val hexValid = parseHex(hexText) != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Palette, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.color_custom_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Live preview of the colour being built.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(selectedArgb)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = toHex(red, green, blue),
                        color = if ((red * 299 + green * 587 + blue * 114) / 1000 < 128)
                            Color.White else Color.Black,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = hexText,
                    onValueChange = ::applyHex,
                    label = { Text(stringResource(R.string.color_hex)) },
                    placeholder = { Text(stringResource(R.string.color_hex_hint)) },
                    singleLine = true,
                    isError = hexError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                ColorChannelSlider(
                    label = stringResource(R.string.color_red_channel),
                    value = red,
                    onValueChange = { applyChannel(0, it) }
                )
                ColorChannelSlider(
                    label = stringResource(R.string.color_green_channel),
                    value = green,
                    onValueChange = { applyChannel(1, it) }
                )
                ColorChannelSlider(
                    label = stringResource(R.string.color_blue_channel),
                    value = blue,
                    onValueChange = { applyChannel(2, it) }
                )
            }
        },
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
                TextButton(onClick = {
                    onColorSelected(AndroidColor.TRANSPARENT)
                    onDismiss()
                }) {
                    Text(stringResource(R.string.color_none))
                }
                TextButton(
                    onClick = {
                        onColorSelected(selectedArgb)
                        onDismiss()
                    },
                    enabled = hexValid
                ) {
                    Text(stringResource(R.string.color_apply))
                }
            }
        }
    )
}

@Composable
private fun ColorChannelSlider(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.size(width = 64.dp, height = 24.dp),
            color = MaterialTheme.colorScheme.onSurface
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = 0f..255f,
            modifier = Modifier.weight(1f)
        )
        Text(
            // RGB channel values (0-255) render in Persian digits in FA
            // locale; the hex code above stays Latin (it is an editable
            // #RRGGBB code, not a display number).
            text = value.toString().localizeDigits(
                LanguageUtils.getSavedLanguage(LocalContext.current)
            ),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.size(width = 32.dp, height = 24.dp),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * One colour offered in a [ColorPickerSheet]: the raw ARGB value plus the
 * spoken label used for accessibility. [showEmptyIndicator] marks the
 * fully transparent "no colour" choice, drawn with a dash.
 */
data class SubtitleColorChoice(
    val argb: Int,
    val label: String,
    val showEmptyIndicator: Boolean = false
)

/** Generic alias for a colour offered in a [ColorPickerSheet]. */
typealias ColorSheetChoice = SubtitleColorChoice

/**
 * Bottom sheet for picking one colour: a grid of colour circles and a
 * "Custom colour…" entry that opens the full hex/RGB picker
 * ([ColorPickerDialog]). When [opacity] and [onOpacityChange] are
 * supplied, an Adjust Transparency slider for that colour is shown too.
 *
 * The colour (and the transparency, when present) are applied live as
 * they change, so the preview behind the sheet updates immediately. The
 * colours are the same presets the settings screen used to show inline;
 * only the layout moved here.
 *
 * Theme colours use this sheet with no opacity: the theme model stores
 * opaque ARGB colours and has no per-colour transparency to wire the
 * slider to, so the slider is omitted for them rather than inventing a
 * new stored value.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColorPickerSheet(
    title: String,
    colors: List<SubtitleColorChoice>,
    selectedColor: Int,
    onColorSelected: (Int) -> Unit,
    opacity: Float? = null,
    onOpacityChange: ((Float) -> Unit)? = null,
    onCustomColorClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val language = LanguageUtils.getSavedLanguage(LocalContext.current)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Palette, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            colors.chunked(5).forEach { rowColors ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    rowColors.forEach { choice ->
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            SheetColorSwatch(
                                color = Color(choice.argb),
                                label = choice.label,
                                isSelected = selectedColor == choice.argb,
                                showEmptyIndicator = choice.showEmptyIndicator,
                                onClick = { onColorSelected(choice.argb) }
                            )
                        }
                    }
                    repeat(5 - rowColors.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (opacity != null && onOpacityChange != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.subtitle_color_transparency),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(
                            R.string.subtitle_opacity_value,
                            (opacity * 100).roundToInt()
                        ).localizeDigits(language),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Slider(
                    value = opacity,
                    onValueChange = onOpacityChange,
                    valueRange = 0f..1f,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onCustomColorClick) {
                    Text(stringResource(R.string.color_custom))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.close))
                }
            }
        }
    }
}

/**
 * Subtitle flavour of [ColorPickerSheet]: same grid + "Custom colour…"
 * entry, always with the transparency slider wired to the subtitle
 * colour's stored opacity. Kept with its round-27 signature so the
 * subtitle screens and the player dialog call it unchanged.
 */
@Composable
fun SubtitleColorSheet(
    title: String,
    colors: List<SubtitleColorChoice>,
    selectedColor: Int,
    onColorSelected: (Int) -> Unit,
    opacity: Float,
    onOpacityChange: (Float) -> Unit,
    onCustomColorClick: () -> Unit,
    onDismiss: () -> Unit
) {
    ColorPickerSheet(
        title = title,
        colors = colors,
        selectedColor = selectedColor,
        onColorSelected = onColorSelected,
        opacity = opacity,
        onOpacityChange = onOpacityChange,
        onCustomColorClick = onCustomColorClick,
        onDismiss = onDismiss
    )
}

/** Focusable colour circle inside a [ColorPickerSheet]. */
@Composable
private fun SheetColorSwatch(
    color: Color,
    label: String,
    isSelected: Boolean,
    showEmptyIndicator: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val size = if (DeviceUtils.isTv(LocalContext.current)) 48.dp else 44.dp
    Box(
        modifier = Modifier
            .size(size)
            .settingsFocusBorder(isFocused, CircleShape)
            .clip(CircleShape)
            .background(
                if (color == Color.Transparent) Color.Gray.copy(alpha = 0.3f) else color
            )
            .semantics {
                contentDescription = label
                selected = isSelected
                role = Role.RadioButton
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = contrastingOn(
                    if (color == Color.Transparent)
                        MaterialTheme.colorScheme.surfaceVariant else color
                ),
                modifier = Modifier.size(20.dp)
            )
        } else if (showEmptyIndicator && color == Color.Transparent) {
            Text(
                text = "—",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}
