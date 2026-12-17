package com.namaplay.app.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.namaplay.app.ui.theme.GlassAlertDialog as AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.namaplay.app.R
import com.namaplay.app.data.model.Source
import com.namaplay.app.utils.DownloadUtils
import com.namaplay.app.navigation.tvDialogInitialFocus
import com.namaplay.app.ui.theme.DialogShape
import com.namaplay.app.ui.theme.LocalVisualStyle
import com.namaplay.app.ui.theme.VisualStyle
import com.namaplay.app.ui.theme.glassBorder
import com.namaplay.app.ui.theme.glassFill
import com.namaplay.app.ui.theme.LargeCardShape
import com.namaplay.app.ui.theme.PillShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector

/** The same download/play actions work for movie links and episode links. */
@Composable
fun SourceDownloadOptions(
    source: Source, onDismiss: () -> Unit
) {
    val context = LocalContext.current
    DownloadOptionsDialog(
        onDismiss = onDismiss,
        onCopyLink = { DownloadUtils.copyToClipboard(context, source.url) },
        onDownloadWithBrowser = { DownloadUtils.openUrl(context, source.url) },
        onDownloadWithADM = { DownloadUtils.openWithADM(context, source.url) }
    )
}

@Composable
fun DownloadOptionsDialog(
    onDismiss: () -> Unit,
    onCopyLink: () -> Unit,
    onDownloadWithBrowser: () -> Unit,
    onDownloadWithADM: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { DialogTitle(stringResource(R.string.download_options_title),
            Icons.Default.Download) },
        text = { Text(stringResource(R.string.download_options_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant) },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DownloadAction(R.string.download_options_copy_link, onDismiss, onCopyLink,
                    icon = Icons.Default.ContentCopy,
                    modifier = Modifier.tvDialogInitialFocus())
                SectionHeading(stringResource(R.string.movie_download_options),
                    Icons.Default.Download)
                DownloadAction(R.string.download_options_browser, onDismiss, onDownloadWithBrowser,
                    icon = Icons.Default.Public)
                DownloadAction(R.string.download_options_adm, onDismiss, onDownloadWithADM,
                    icon = Icons.Default.Download)
                TextButton(onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().tvFocusBorder(PillShape)) {
                    Text(stringResource(R.string.cancel))
                }
            }
        },
        // Round 48, item 2 — no explicit fill, exactly like the movie
        // SourceOptionsDialog: GlassAlertDialog's glassDialogColor()
        // applies (0.68 floor in glass styles, opaque surface in
        // DEFAULT). The old explicit scheme.surface was the bare
        // translucent surface in glass (28–32% since round 48 item 4) —
        // far more see-through than every other dialog, with the
        // details screen colliding with the text.
        shape = DialogShape, tonalElevation = 6.dp
    )
}

@Composable
private fun DownloadAction(label: Int, onDismiss: () -> Unit, onAction: () -> Unit,
                           secondary: Boolean = false, modifier: Modifier = Modifier,
                           icon: ImageVector? = null) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    // Round 48, item 2 — in glass styles primary/secondaryContainer are
    // transparent (round 11, no highlight fills), so these actions were
    // bare text floating on the dialog. They now get the same neutral
    // glass fill + plain faint border as the sheet buttons (round
    // 27/28), with onSurface text. DEFAULT keeps the container colours
    // exactly as before. (With a picked card colour, glassFill follows
    // the tinted surface — round 48 item 3.)
    val glass = LocalVisualStyle.current != VisualStyle.DEFAULT
    Button(
        onClick = { onAction(); onDismiss() },
        interactionSource = interaction,
        modifier = modifier.fillMaxWidth().settingsFocusBorder(focused, LargeCardShape)
            .glassBorder(LargeCardShape),
        shape = LargeCardShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = when {
                glass -> glassFill(MaterialTheme.colorScheme.surfaceVariant)
                secondary -> MaterialTheme.colorScheme.secondaryContainer
                else -> MaterialTheme.colorScheme.primaryContainer
            },
            contentColor = when {
                glass -> MaterialTheme.colorScheme.onSurface
                secondary -> MaterialTheme.colorScheme.onSecondaryContainer
                else -> MaterialTheme.colorScheme.onPrimaryContainer
            }
        )
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(stringResource(label))
    }
}
