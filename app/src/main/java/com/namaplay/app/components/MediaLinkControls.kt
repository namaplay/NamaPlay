package com.namaplay.app.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.namaplay.app.ui.theme.GlassDropdownMenu as DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.namaplay.app.R
import com.namaplay.app.navigation.tvDialogInitialFocus
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.ui.theme.glassBorder
import com.namaplay.app.ui.theme.glassFill
import com.namaplay.app.ui.theme.LargeCardShape
import kotlinx.coroutines.launch

/** Reused for real movie qualities and series season/track + quality, with TV focus. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun <T> MediaLinkSelector(
    options: List<T>, selected: T?, placeholder: String, description: String,
    label: @Composable (T) -> String, onSelect: (T) -> Unit,
    modifier: Modifier = Modifier, focusKey: String? = null
) {
    var expanded by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = LargeCardShape
    // One fixed height for every selector (season, quality)
    // and the copy button beside them, growing only with the
    // font scale: a long season/track label used to wrap to
    // two lines inside a min-height button and stand taller
    // than its quality twin and the copy button. The label is
    // single-line auto-fit below instead of wrapping.
    val selectorHeight = mediaLinkControlHeight()
    Box(modifier) {
        OutlinedButton(
            onClick = { expanded = true }, enabled = options.isNotEmpty(),
            interactionSource = interaction,
            modifier = (if (focusKey != null && options.isNotEmpty())
                Modifier.tvFocusItem(focusKey) else Modifier)
                .fillMaxWidth().height(selectorHeight)
                .settingsFocusBorder(focused, shape).glassBorder(shape)
                .semantics { contentDescription = description },
            shape = shape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
            colors = ButtonDefaults.outlinedButtonColors(
                // Round 10: this button already carries a glassBorder, so
                // a raw surfaceVariant fill would be a second, more opaque
                // layer inside the glass outline. One fill only.
                containerColor = glassFill(MaterialTheme.colorScheme.surfaceVariant),
                contentColor = MaterialTheme.colorScheme.primary,
                disabledContainerColor = glassFill(MaterialTheme.colorScheme.surfaceVariant),
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        ) {
            // Single line, auto-fit: a long season/track title
            // («فصل اول ۷۲۰ زیرنویس اصلاح‌شده») shrinks instead
            // of wrapping into a taller selector; only at the
            // floor size does it ellipsise, and the full label
            // stays in the semantics description and the menu.
            // The fit resets whenever the label, placeholder,
            // font scale or screen width changes, so a size
            // shrunk for one season/language never sticks.
            val labelText = selected?.let { label(it) } ?: placeholder
            val baseFontSize = MaterialTheme.typography.labelLarge.fontSize
            val fontScale = LocalDensity.current.fontScale
            val screenWidthDp = LocalConfiguration.current.screenWidthDp
            var fontSize by remember(
                labelText, baseFontSize, fontScale, screenWidthDp
            ) { mutableStateOf(baseFontSize) }
            Text(labelText,
                modifier = Modifier.weight(1f), textAlign = TextAlign.Start,
                fontSize = fontSize,
                maxLines = 1, softWrap = false,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { result ->
                    if (result.hasVisualOverflow &&
                        fontSize > 11.sp
                    ) {
                        fontSize = maxOf(fontSize.value - 1f, 11f).sp
                    }
                })
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
        }
        // Round 67, item 4: the menu itself is height-capped and
        // readable now (GlassDropdownMenu), but a long season/track
        // list still opened at the top with the current selection
        // scrolled out of sight. Bring the selected row into view
        // when the menu opens (the menu's internal scroll does the
        // moving; on TV the initial-focus row already does this,
        // and both agree on the same row). Short lists and a
        // selection at the top are untouched.
        val selectedIndex = options.indexOfFirst { it == selected }
        val selectedRequester = remember { BringIntoViewRequester() }
        // Armed on each open, consumed by the selected row's first
        // layout inside the popup (bringIntoView is a no-op before
        // the row is attached, and the popup attaches a frame after
        // `expanded` flips, so a plain LaunchedEffect races it).
        var bringSelectedIntoView by remember { mutableStateOf(false) }
        LaunchedEffect(expanded, selectedIndex) {
            bringSelectedIntoView = expanded && selectedIndex > 0
        }
        val selectorScope = rememberCoroutineScope()
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            val initialIndex = selectedIndex.takeIf { it >= 0 } ?: 0
            options.forEachIndexed { index, option ->
                val isSelected = option == selected
                DropdownMenuItem(
                    text = {
                        Text(label(option), maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            // Round 67, item 4: selected row reads at
                            // a glance in a long list — primary +
                            // semibold, the same selected language
                            // the genre/filter menus already use,
                            // on top of the check icon.
                            color = if (isSelected)
                                MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (isSelected)
                                FontWeight.SemiBold else FontWeight.Normal)
                    },
                    onClick = { expanded = false; onSelect(option) },
                    modifier = (if (index == initialIndex) Modifier.tvDialogInitialFocus()
                        else Modifier)
                        .then(if (isSelected)
                            Modifier.bringIntoViewRequester(selectedRequester)
                                .onGloballyPositioned {
                                    if (bringSelectedIntoView) {
                                        bringSelectedIntoView = false
                                        selectorScope.launch {
                                            runCatching {
                                                selectedRequester.bringIntoView()
                                            }
                                        }
                                    }
                                }
                            else Modifier)
                        .tvFocusBorder(),
                    leadingIcon = if (isSelected) {
                        { Icon(Icons.Default.Check, contentDescription = stringResource(R.string.selected)) }
                    } else null
                )
            }
        }
    }
}

/** The one height season/quality selectors and the copy
 * button beside them share, at any font scale. */
@Composable
private fun mediaLinkControlHeight() =
    (36f * LocalDensity.current.fontScale).dp
        .coerceAtLeast(56.dp)

@Composable
fun MediaCopyAllButton(enabled: Boolean, onClick: () -> Unit,
                       modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = LargeCardShape
    val description = stringResource(R.string.copy_all)
    Button(
        onClick = onClick, enabled = enabled, interactionSource = interaction,
        modifier = modifier.size(width = 56.dp, height = mediaLinkControlHeight())
            .settingsFocusBorder(focused, shape).glassBorder(shape)
            .semantics { contentDescription = description },
        shape = shape, contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(26.dp))
    }
}

@Composable
fun MediaLinkBadge() {
    Box(Modifier.size(48.dp).clip(CircleShape)
        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center) {
        Icon(Icons.Default.HighQuality, contentDescription = null,
            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(27.dp))
    }
}

@Composable
fun MediaLinkArrow() {
    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null,
        tint = MaterialTheme.colorScheme.primary)
}
