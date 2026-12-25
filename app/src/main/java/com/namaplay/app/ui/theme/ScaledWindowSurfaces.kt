package com.namaplay.app.ui.theme

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.PopupProperties
import com.namaplay.app.utils.dismissWindowWhenAppLocked
import com.namaplay.app.utils.rememberAppFontSize

/**
 * Round 110 — the app font-size setting inside separate windows.
 *
 * NamaPlayTheme applies the setting by providing a scaled
 * [LocalDensity] (system fontScale x app scale). Dialogs,
 * menus and sheets live in their own window: Compose creates
 * a fresh AndroidComposeView for them, which re-provides
 * LocalDensity from the window configuration — silently
 * clobbering the scaled density, so dialog/menu/sheet text
 * ignored the font-size setting while the main UI obeyed it.
 *
 * These wrappers are drop-in replacements for the Material /
 * foundation window surfaces: identical parameters and
 * defaults, but every content slot is wrapped in
 * [WithAppFontSize], which re-provides the scaled density
 * inside the window. The density is computed in the wrapper
 * (outside the window, where the theme's density and the
 * reactive font-size state are readable), so changing the
 * setting while a dialog is open re-scales it live too.
 * GlassAlertDialog / GlassDropdownMenu (GlassSurfaces.kt)
 * apply the same wrapping to their slots.
 */

/** System density with fontScale multiplied by the app font-size scale. */
@Composable
fun rememberAppScaledDensity(): Density {
    val context = LocalContext.current
    val appFontSize by rememberAppFontSize()
    return Density(
        density = LocalDensity.current.density,
        fontScale = context.resources.configuration.fontScale *
            appFontSize.scale
    )
}

/** Re-provide the app-scaled density for [content] (window slots). */
@Composable
fun WithAppFontSize(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalDensity provides rememberAppScaledDensity()
    ) {
        content()
    }
}

@Composable
fun AppAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    shape: Shape = MaterialTheme.shapes.extraLarge,
    containerColor: Color = AlertDialogDefaults.containerColor,
    iconContentColor: Color = AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor,
    tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
    properties: DialogProperties = DialogProperties()
) {
    // Round 112: no window above the app lock (see
    // dismissWindowWhenAppLocked).
    if (dismissWindowWhenAppLocked(onDismissRequest)) return
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = { WithAppFontSize(confirmButton) },
        modifier = modifier,
        dismissButton = dismissButton?.let { slot ->
            { WithAppFontSize(slot) }
        },
        icon = icon?.let { slot -> { WithAppFontSize(slot) } },
        title = title?.let { slot -> { WithAppFontSize(slot) } },
        text = text?.let { slot -> { WithAppFontSize(slot) } },
        shape = shape,
        containerColor = containerColor,
        iconContentColor = iconContentColor,
        titleContentColor = titleContentColor,
        textContentColor = textContentColor,
        tonalElevation = tonalElevation,
        properties = properties
    )
}

@Composable
fun AppDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset.Zero,
    scrollState: ScrollState = rememberScrollState(),
    properties: PopupProperties = PopupProperties(focusable = true),
    shape: Shape = MaterialTheme.shapes.extraSmall,
    containerColor: Color = MenuDefaults.containerColor,
    tonalElevation: Dp = MenuDefaults.TonalElevation,
    shadowElevation: Dp = MenuDefaults.ShadowElevation,
    border: androidx.compose.foundation.BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    // Round 112: no window above the app lock.
    if (dismissWindowWhenAppLocked { if (expanded) onDismissRequest() }) return
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        offset = offset,
        scrollState = scrollState,
        properties = properties,
        shape = shape,
        containerColor = containerColor,
        tonalElevation = tonalElevation,
        shadowElevation = shadowElevation,
        border = border
    ) {
        WithAppFontSize { content() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    sheetMaxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    contentColor: Color = contentColorFor(containerColor),
    tonalElevation: Dp = 0.dp,
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    dragHandle: @Composable (() -> Unit)? = { BottomSheetDefaults.DragHandle() },
    contentWindowInsets: @Composable () -> WindowInsets = {
        BottomSheetDefaults.windowInsets
    },
    properties: ModalBottomSheetProperties = ModalBottomSheetProperties(),
    content: @Composable ColumnScope.() -> Unit
) {
    // Round 112: no window above the app lock.
    if (dismissWindowWhenAppLocked(onDismissRequest)) return
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        sheetMaxWidth = sheetMaxWidth,
        shape = shape,
        containerColor = containerColor,
        contentColor = contentColor,
        tonalElevation = tonalElevation,
        scrimColor = scrimColor,
        dragHandle = dragHandle,
        contentWindowInsets = contentWindowInsets,
        properties = properties
    ) {
        WithAppFontSize { content() }
    }
}

@Composable
fun AppDialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit
) {
    // Round 112: no window above the app lock.
    if (dismissWindowWhenAppLocked(onDismissRequest)) return
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = properties
    ) {
        WithAppFontSize(content)
    }
}
