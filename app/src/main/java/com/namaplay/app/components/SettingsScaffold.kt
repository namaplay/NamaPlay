package com.namaplay.app.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.foundation.selection.selectable
import com.namaplay.app.ui.theme.GlassCard as Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.namaplay.app.R
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.namaplay.app.ui.theme.LargeCardShape
import com.namaplay.app.ui.theme.chromePillColor
import com.namaplay.app.ui.theme.contrastingOn
import com.namaplay.app.ui.theme.glassFill
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.utils.DeviceUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Shared building blocks for the settings screens.
 *
 * Each settings category (Theme / Player / Font / …) is now a real
 * full-screen page instead of an inline drop-down, which is much easier
 * to operate with an Android TV remote (the same pattern used by the
 * "About" page).
 */

/** Kept for existing settings/control call sites; delegates to the one gold focus renderer. */
@Composable
fun Modifier.settingsFocusBorder(
    isFocused: Boolean,
    shape: Shape = SettingsCardShape
): Modifier = this.goldFocus(isFocused, shape)

/**
 * Round 76, items 8+9 — font size (sp) that fits a measured
 * single line into the available width: unchanged when it
 * already fits, scaled down proportionally when it does not,
 * never below [minSp]. Pure, so the fit maths is unit-tested
 * (SettingsTextFitRound76Test); the measuring is the caller's.
 */
fun fittedFontSizeSp(
    baseSp: Float,
    measuredWidthPx: Float,
    availableWidthPx: Float,
    minSp: Float
): Float {
    if (baseSp <= 0f || measuredWidthPx <= 0f || availableWidthPx <= 0f) {
        return baseSp
    }
    if (measuredWidthPx <= availableWidthPx) return baseSp
    return (baseSp * availableWidthPx / measuredWidthPx)
        .coerceAtLeast(minSp)
        .coerceAtMost(baseSp)
}

/**
 * One line of text that always shows in full: at [style]'s size
 * when it fits the width it is given, shrunk just enough (never
 * below [minFontSizeSp]) when it does not — instead of wrapping
 * awkwardly (the player-settings header «تنظیمات پخش‌کننده
 * ویدیو» broke with «ویدیو» alone on line two) or clipping (the
 * «بدون برچسب» chip showed «دون برچسب»). Used by the sub-page
 * header title and the choice chips, so every settings title /
 * chip label gets the same guarantee in fa and en, at any app
 * font size.
 */
@Composable
fun AutoFitSingleLineText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    minFontSizeSp: Float = 10f
) {
    BoxWithConstraints(modifier = modifier) {
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val effectiveStyle = if (fontWeight != null) {
            style.copy(fontWeight = fontWeight)
        } else {
            style
        }
        val baseSp = effectiveStyle.fontSize.value
        val measuredWidthPx = remember(text, effectiveStyle) {
            measurer.measure(
                AnnotatedString(text),
                effectiveStyle,
                maxLines = 1,
                softWrap = false
            ).size.width.toFloat()
        }
        val availableWidthPx = with(density) { maxWidth.toPx() }
        val fittedSp = fittedFontSizeSp(
            baseSp, measuredWidthPx, availableWidthPx, minFontSizeSp
        )
        Text(
            text = text,
            style = effectiveStyle,
            fontSize = fittedSp.sp,
            color = color,
            maxLines = 1,
            softWrap = false,
            textAlign = textAlign,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Round 75 (Worker D) — Settings design language, shared by the hub
 * and every sub-page so they read as one modern surface instead of
 * plain stacked rows:
 *
 *  - Cards sit on the app's large-card radius ([LargeCardShape],
 *    16dp — the round-47 scale's large tappable surface) with the
 *    one glass fill in glass/neon styles and the opaque surface in
 *    DEFAULT (via [glassFill] / GlassCard, unchanged).
 *  - Every card/row leads with an icon disc: a soft accent-tinted
 *    squircle (error-tinted for destructive actions) holding a
 *    semantically apt, distinct glyph — the same disc on the hub,
 *    in section titles and inside grouped cards.
 *  - Rows inside a grouped card are inset panels on the concentric
 *    inner radius (12dp), so a group reads as one card with clear
 *    sub-rows rather than loose text lines.
 *  - Titles are neutral onSurface (accent reserved for discs,
 *    selection and focus), summaries muted bodySmall — scannable
 *    at a glance without growing taller.
 *
 * Display only: focus keys, click targets, order and every setting
 * are exactly as before.
 */
val SettingsCardShape: Shape = LargeCardShape
val SettingsRowShape: Shape = RoundedCornerShape(12.dp)

/** Soft accent (or error) squircle behind a settings icon. */
@Composable
fun SettingsIconDisc(
    icon: ImageVector,
    destructive: Boolean = false,
    discSize: Dp = 40.dp,
    iconSize: Dp = 22.dp
) {
    val accent = if (destructive) MaterialTheme.colorScheme.error
        else MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier.size(discSize)
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(iconSize)
        )
    }
}

/** Title + muted summary column shared by settings rows. */
@Composable
private fun SettingsRowTexts(
    title: String,
    summary: String?,
    destructive: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (destructive) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurface
        )
        if (!summary.isNullOrBlank()) {
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

/**
 * A whole-card toggle (icon disc, title, summary, switch): the one
 * focus/click target is the card, the switch is visual only, so a
 * TV remote toggles with OK exactly as the hand-built cards did.
 */
@Composable
fun SettingsToggleCard(
    icon: ImageVector,
    title: String,
    summary: String?,
    checked: Boolean,
    focusKey: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    Card(
        onClick = onToggle,
        interactionSource = interactionSource,
        modifier = modifier.tvFocusItem(focusKey)
            .fillMaxWidth().tvBringIntoViewOnFocus()
            .settingsFocusBorder(isFocused),
        shape = SettingsCardShape,
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (isFocused) 6.dp else 1.dp
        ),
        colors = CardDefaults.cardColors(
            containerColor = glassFill(
                if (isFocused) MaterialTheme.colorScheme.surfaceVariant
                else MaterialTheme.colorScheme.surface
            )
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingsIconDisc(icon)
            SettingsRowTexts(
                title, summary,
                modifier = Modifier.weight(1f).padding(start = 12.dp, end = 12.dp)
            )
            Switch(checked = checked, onCheckedChange = null)
        }
    }
}

/**
 * A grouped settings card (several controls under one header).
 * Content is padded once here; rows inside use [SettingsToggleRow]
 * / [SettingsChoiceChip] / [SettingsSubSectionLabel].
 */
@Composable
fun SettingsGroupCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = SettingsCardShape,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(
            containerColor = glassFill(MaterialTheme.colorScheme.surface)
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            content = content
        )
    }
}

/**
 * Header row of a grouped card: icon disc, title, summary and an
 * optional trailing control (chevron for collapsible cards, switch
 * for whole-card toggles with extra controls). When [onClick] is
 * set the header alone is the focus/click target (collapsible
 * cards keep their exact focus key).
 */
@Composable
fun SettingsCardHeader(
    icon: ImageVector,
    title: String,
    summary: String?,
    focusKey: String? = null,
    expanded: Boolean? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .then(
                if (focusKey != null) Modifier.tvFocusItem(focusKey)
                    .tvFocusBorder(SettingsRowShape)
                else Modifier
            )
            .then(
                if (onClick != null) Modifier.clip(SettingsRowShape)
                    .clickable { onClick() }
                else Modifier
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconDisc(icon)
        SettingsRowTexts(
            title, summary,
            modifier = Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)
        )
        if (trailing != null) trailing()
        if (expanded != null) {
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess
                    else Icons.Default.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

/**
 * One toggle row inside a grouped card: inset panel, optional small
 * icon disc, title + hint, switch. The row is the one focus/click
 * target; the switch is visual only.
 */
@Composable
fun SettingsToggleRow(
    title: String,
    hint: String?,
    checked: Boolean,
    focusKey: String,
    icon: ImageVector? = null,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(vertical = 3.dp)
            .tvFocusItem(focusKey)
            .tvFocusBorder(SettingsRowShape)
            .clip(SettingsRowShape)
            .background(chromePillColor())
            .clickable { onToggle(!checked) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            SettingsIconDisc(icon, discSize = 32.dp, iconSize = 18.dp)
            Spacer(modifier = Modifier.width(10.dp))
        }
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!hint.isNullOrBlank()) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 1.dp)
                )
            }
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

/**
 * One choice pill inside a grouped card (country mode, bottom-bar
 * label/shape…): solid accent when selected, matte chrome fill
 * otherwise — the same pill language as the app's filter chips.
 */
@Composable
fun SettingsChoiceChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier.height(38.dp)
            // Round 119: disabled chips (subtitle lock in app
            // settings) dim and take no tap/focus action.
            .alpha(if (enabled) 1f else 0.45f)
            .clip(CircleShape)
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else chromePillColor()
            )
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
                CircleShape
            )
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick
            )
            .tvFocusBorder(CircleShape)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        // Round 76, item 9: the label always shows in full —
        // auto-fit shrinks it just enough instead of clipping
        // («بدون برچسب» showed «دون برچسب» in a quarter-width
        // chip). Unselected labels are the control's content, so
        // primary text colour, not the variant grey (item 6).
        AutoFitSingleLineText(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold
                else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            minFontSizeSp = 9f
        )
    }
}

/** Small sub-section label inside a grouped card. */
@Composable
fun SettingsSubSectionLabel(
    text: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}


/**
 * Standard page frame for a settings sub-page: a back button + title header
 * and a scrollable content area.
 */
@Composable
fun SettingsSubPage(
    title: String,
    navController: NavController?,
    icon: ImageVector? = null,
    content: @Composable () -> Unit
) {
    val backInteractionSource = remember { MutableInteractionSource() }
    val isBackFocused by backInteractionSource.collectIsFocusedAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { navController?.popBackStack() },
                interactionSource = backInteractionSource,
                modifier = Modifier
                    .tvFocusItem("settings-back", initial = true)
                    .size(if (DeviceUtils.isTv(LocalContext.current)) 48.dp else 44.dp)
                    .settingsFocusBorder(isBackFocused, CircleShape)
                    .clip(CircleShape)
                    .background(chromePillColor())
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = if (isBackFocused) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface
                )
            }

            if (icon != null) {
                Spacer(modifier = Modifier.width(10.dp))
                SettingsIconDisc(icon)
            }

            // Round 76, item 8: one line, auto-fit — the longest
            // title («تنظیمات پخش‌کننده ویدیو» / "Video Player
            // Settings") wrapped with its last word alone on line
            // two; it now shrinks just enough to sit on one line,
            // and shorter titles keep headlineSmall exactly.
            AutoFitSingleLineText(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                minFontSizeSp = 16f,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp)
            )
        }

        Box(modifier = Modifier.fillMaxSize()) {
            content()
        }
    }
}

/**
 * A tappable row in the settings list that navigates to a sub-page.
 * Shows the title, an optional current-value summary and a chevron.
 */
@Composable
fun SettingsNavigationCard(
    icon: ImageVector,
    title: String,
    summary: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    Card(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier.fillMaxWidth().tvBringIntoViewOnFocus()
            .settingsFocusBorder(isFocused),
        shape = SettingsCardShape,
        elevation = CardDefaults.cardElevation(defaultElevation = if (isFocused) 6.dp else 1.dp),
        // Round 10: the focused surfaceVariant (and the unfocused surface)
        // must not stack a second, more opaque fill inside the glass card
        // — glassFill() maps both to the single glass surface in glass
        // styles and returns the legacy colour untouched in DEFAULT.
        colors = CardDefaults.cardColors(
            containerColor = glassFill(if (isFocused)
                MaterialTheme.colorScheme.surfaceVariant
            else
                MaterialTheme.colorScheme.surface)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingsIconDisc(icon, destructive = destructive)
            SettingsRowTexts(
                title, summary, destructive = destructive,
                modifier = Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
                    .copy(alpha = 0.7f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/**
 * A single-choice option row (radio style) used inside settings sub-pages.
 * The whole row is one focus target so a TV remote can select it with OK.
 */
@Composable
fun SettingsOptionRow(
    label: String,
    isSelected: Boolean,
    description: String? = null,
    onSelect: () -> Unit,
    previewText: String? = null,
    previewFontFamily: FontFamily? = null,
    focusKey: String? = null,
    // Round 69 (item 11): optional row icon (theme mode/style).
    icon: ImageVector? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    Row(
        modifier = Modifier.tvFocusItem(focusKey ?: "settings-option-$label")
            .fillMaxWidth()
            .tvBringIntoViewOnFocus()
            .padding(vertical = 3.dp)
            .settingsFocusBorder(isFocused, SettingsRowShape)
            .clip(SettingsRowShape)
            .background(
                when {
                    isFocused ->
                        glassFill(MaterialTheme.colorScheme.surfaceVariant)
                    isSelected ->
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                    else -> Color.Transparent
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) { onSelect() }
            .padding(vertical = 10.dp, horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // onClick = null keeps the RadioButton purely visual so the whole row
        // is a single focus target for the TV remote.
        RadioButton(selected = isSelected, onClick = null)
        if (icon != null) {
            Spacer(modifier = Modifier.width(4.dp))
            SettingsIconDisc(icon, discSize = 32.dp, iconSize = 18.dp)
        }
        Column(modifier = Modifier.padding(start = 8.dp).weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.onSurface
            )
            if (!description.isNullOrBlank()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (previewText != null) {
                // The current app theme can be a different font: override the
                // family for *this* row's sample, even for System Default.
                Text(
                    text = previewText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = previewFontFamily ?: FontFamily.Default,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

/** Section title inside a settings sub-page. Round 69: optional
 * heading icon, same treatment as SectionHeading. */
@Composable
fun SettingsSectionTitle(text: String, icon: ImageVector? = null) {
    Row(
        modifier = Modifier.padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            SettingsIconDisc(icon, discSize = 32.dp, iconSize = 18.dp)
            Spacer(modifier = Modifier.width(10.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * Round 28 — hold-to-repeat timing for stepper − / + buttons,
 * fixed in round 29 (see [stepperHoldRepeat]).
 *
 * One scheme, shared by the Settings steppers ([SettingsStepperRow]) and
 * the in-player subtitle steppers ([stepperHoldRepeat] in
 * VideoPlayerActivity): a tap steps once (via `clickable` — the pointer
 * input deliberately leaves the down unconsumed so `clickable` sees it);
 * holding the button past [HOLD_REPEAT_INITIAL_DELAY_MS] starts
 * auto-repeating, with the interval shrinking by 4/5 after every step
 * until [HOLD_REPEAT_MIN_INTERVAL_MS]. The value therefore moves slowly
 * at first, then faster and faster the longer the button is held.
 *
 * 400 ms delay → gaps of 180, 144, 115, 92, 73, 58, 50, 50, … ms between
 * steps (≈5 steps/s ramping to 20 steps/s). A full seek sweep (5→60 s)
 * takes ~3.5 s of holding. The step SIZE never changes (seek 1 s,
 * subtitle size/offset/thickness 1 unit) — only the rate accelerates.
 */
private const val HOLD_REPEAT_INITIAL_DELAY_MS = 400L
private const val HOLD_REPEAT_START_INTERVAL_MS = 180L
private const val HOLD_REPEAT_MIN_INTERVAL_MS = 50L
private const val HOLD_REPEAT_INTERVAL_NUMERATOR = 4L
private const val HOLD_REPEAT_INTERVAL_DENOMINATOR = 5L

/**
 * Per-button state shared between a stepper button's `clickable` handler
 * and its [stepperHoldRepeat] pointer input.
 *
 * `clickable` fires `onClick` on release even after a long hold, which
 * would add one extra step on top of the steps the repeat loop already
 * fired. The loop sets [repeatStepped] on its first step of the press;
 * the click handler asks [consumeReleaseClick] and skips the step when
 * the flag is set. The flag belongs to one press only: it is cleared at
 * the next press down ([onPressStarted]), so a tap made right after a
 * hold is never eaten, and a cancelled press (finger slid off, no
 * release click at all) leaves no stale suppression behind.
 *
 * Round 29: this used to be a timestamp plus a 300 ms window. The window
 * could eat a genuine tap made within 300 ms after a hold's last repeat
 * step, and it was not the tap bug anyway — see [stepperHoldRepeat].
 */
class StepperHoldRepeatState internal constructor() {
    private var repeatStepped: Boolean = false

    /** A new press started; any suppression belongs to the previous press. */
    internal fun onPressStarted() {
        repeatStepped = false
    }

    /** The repeat loop fired a step in the current press. */
    internal fun onRepeatStep() {
        repeatStepped = true
    }

    /**
     * True when this click is the release click of a hold that already
     * stepped — the caller must skip its step. Consumes the flag, so a
     * later genuine tap is unaffected.
     */
    fun consumeReleaseClick(): Boolean {
        if (!repeatStepped) return false
        repeatStepped = false
        return true
    }
}

@Composable
fun rememberStepperHoldRepeatState(): StepperHoldRepeatState =
    remember { StepperHoldRepeatState() }

/**
 * Round 28 — hold-to-repeat pointer input for a stepper − / + button,
 * fixed in round 29 (see below). Attach AFTER `clickable` in the
 * modifier chain: the pointer input is then hit before `clickable`.
 *
 * Behaviour: a tap (release before the initial delay) does nothing here
 * — `clickable` steps once on release. A hold past the delay fires
 * [onStep] on an accelerating interval until the pointer is released,
 * the gesture is cancelled, the button is disabled, or [canStep] turns
 * false (the bound is reached). [onStep] and [canStep] are read through
 * [rememberUpdatedState], so the loop always sees the current value even
 * though the pointer-input coroutine outlives the composition that
 * started the press. The repeat job is a child of the press scope, so
 * release, cancellation, disposal or a mid-press disable all end it —
 * it cannot keep repeating on its own.
 *
 * Round 29 — why the tap was dead: this used `detectTapGestures`,
 * which consumes the pointer down (`down.consume()`). `clickable`
 * (Compose 1.7.2 `ClickableNode` → `detectTapAndPress`) awaits an
 * *unconsumed* down (`awaitFirstDown(requireUnconsumed = true)`), so
 * with the down already consumed it never observed the press at all —
 * its `onTap` never ran and no tap ever stepped. Only the hold worked,
 * because the repeat loop calls [onStep] directly and never needs
 * `clickable`. The fix is to run the press by hand ([awaitEachGesture]
 * + [awaitFirstDown] + an [awaitPointerEvent] release wait) and
 * deliberately NOT consume the down, so `clickable` still sees it
 * and fires the tap. The repeat job is launched in the remembered
 * composition scope (the gesture block is a restricted suspend
 * scope, so `coroutineScope` / `waitForUpOrCancellation` do not
 * compile inside it — round-29 build failure) and cancelled in a
 * finally when the pointer lifts or the gesture is cancelled.
 * The release click of a hold is still suppressed — exactly, via the
 * per-press flag in [StepperHoldRepeatState], not a time window.
 *
 * Key / D-pad input never reaches this pointer input: a remote OK press
 * is still exactly one step via `clickable`. Focus and the focus border
 * are untouched (this modifier adds no focus handling).
 */
@Composable
fun Modifier.stepperHoldRepeat(
    holdState: StepperHoldRepeatState,
    enabled: Boolean,
    canStep: Boolean,
    onStep: () -> Unit
): Modifier {
    val latestOnStep by rememberUpdatedState(onStep)
    val latestCanStep by rememberUpdatedState(canStep)
    val pressScope = rememberCoroutineScope()
    if (!enabled) return this
    return this.then(
        Modifier.pointerInput(enabled) {
            awaitEachGesture {
                val down = awaitFirstDown()
                // Round 29: do NOT consume the down. clickable is hit
                // after this pointer input and needs the unconsumed down
                // to fire the tap — consuming it here starved clickable
                // and made every tap dead (the round-28 bug).
                holdState.onPressStarted()
                // The repeat job cannot run in the gesture block itself:
                // awaitEachGesture's block is a restricted suspend scope
                // (only awaitPointerEvent-family calls are allowed), so
                // launch it in the remembered composition scope and
                // await the pointer-up here with awaitPointerEvent.
                // The finally cancels the job on release, cancellation,
                // disposal, or a mid-press disable (pointerInput restart).
                val repeatJob = pressScope.launch {
                    delay(HOLD_REPEAT_INITIAL_DELAY_MS)
                    var interval = HOLD_REPEAT_START_INTERVAL_MS
                    while (isActive) {
                        if (!latestCanStep) break
                        holdState.onRepeatStep()
                        latestOnStep()
                        delay(interval)
                        interval = (interval * HOLD_REPEAT_INTERVAL_NUMERATOR /
                            HOLD_REPEAT_INTERVAL_DENOMINATOR)
                            .coerceAtLeast(HOLD_REPEAT_MIN_INTERVAL_MS)
                    }
                }
                try {
                    var released = false
                    while (!released) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change != null && !change.pressed) released = true
                    }
                } finally {
                    repeatJob.cancel()
                }
            }
        }
    )
}

/**
 * A numeric value row with focusable "−" / "+" buttons.
 *
 * A plain Slider is very hard to operate with a TV remote, so every numeric
 * setting is adjusted through discrete steps instead.
 */
@Composable
fun SettingsStepperRow(
    label: String,
    valueText: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    canDecrease: Boolean = true,
    canIncrease: Boolean = true,
    focusKey: String? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StepperButton(
                symbol = "−",
                enabled = canDecrease,
                focusKey = focusKey?.let { "$it-decrease" },
                onClick = onDecrease
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(SettingsRowShape)
                    // Round 10: the value box is a panel inside the settings
                    // page, not a card — in glass styles it must use the
                    // same single glass fill, not a solid surfaceVariant slab.
                    .background(glassFill(MaterialTheme.colorScheme.surfaceVariant))
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            StepperButton(
                symbol = "+",
                enabled = canIncrease,
                focusKey = focusKey?.let { "$it-increase" },
                onClick = onIncrease
            )
        }
    }
}

@Composable
private fun StepperButton(
    symbol: String,
    enabled: Boolean,
    focusKey: String? = null,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    // Round 28: hold-to-repeat state, shared with stepperHoldRepeat below.
    val holdState = rememberStepperHoldRepeatState()

    Box(
        modifier = (if (enabled && focusKey != null) Modifier.tvFocusItem(focusKey)
            else Modifier).size(48.dp)
            .settingsFocusBorder(isFocused, CircleShape)
            .clip(CircleShape)
            .background(
                when {
                    // Round 10: same single-fill rule as the stepper value
                    // box above — a disabled button must not be a solid slab
                    // in glass styles.
                    !enabled -> glassFill(MaterialTheme.colorScheme.surfaceVariant)
                    isFocused -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled
            ) {
                // The release click of a hold already stepped via the
                // repeat loop; it must not add one more step.
                if (!holdState.consumeReleaseClick()) onClick()
            }
            // Round 28: holding − / + repeats with acceleration. After
            // clickable so the pointer input sees the down first — and
            // (round 29) it must NOT consume the down, or clickable
            // never sees the tap.
            .stepperHoldRepeat(holdState, enabled = enabled, canStep = enabled, onStep = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = when {
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                isFocused -> MaterialTheme.colorScheme.onPrimary
                // The idle button has only a 25% accent fill. Use surface text
                // rather than accent-on-accent so +/− remain readable in dark mode.
                else -> MaterialTheme.colorScheme.onSurface
            }
        )
    }
}

/**
 * A focusable colour swatch used by the theme / subtitle colour pickers.
 */
@Composable
fun SettingsColorSwatch(
    color: Color,
    isSelected: Boolean,
    onSelect: () -> Unit,
    label: String? = null,
    swatchSize: Int = 48,
    showEmptyIndicator: Boolean = false,
    focusKey: String? = null,
    accessibilityLabel: String? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val size = if (DeviceUtils.isTv(LocalContext.current)) swatchSize.coerceAtLeast(48)
        else swatchSize

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = (if (focusKey != null) Modifier.tvFocusItem(focusKey) else Modifier)
                .size(size.dp).tvBringIntoViewOnFocus()
                .settingsFocusBorder(isFocused, CircleShape)
                .clip(CircleShape)
                .background(
                    if (color == Color.Transparent) Color.Gray.copy(alpha = 0.3f) else color
                )
                .border(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                    shape = CircleShape
                )
                .semantics {
                    contentDescription = accessibilityLabel ?: label ?: color.toString()
                    selected = isSelected
                    role = Role.RadioButton
                }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null
                ) { onSelect() },
            contentAlignment = Alignment.Center
        ) {
            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = contrastingOn(if (color == Color.Transparent)
                        MaterialTheme.colorScheme.surfaceVariant else color),
                    modifier = Modifier.size((size / 2).dp)
                )
            } else if (showEmptyIndicator && color == Color.Transparent) {
                Text(
                    text = "—",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }

        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = if (isFocused || isSelected)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}
