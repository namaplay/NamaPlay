package com.namaplay.app.components

import android.widget.Toast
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.namaplay.app.R
import com.namaplay.app.data.model.Source
import com.namaplay.app.downloads.DownloadCatalogueRef
import com.namaplay.app.downloads.DownloadItem
import com.namaplay.app.downloads.DownloadManager
import com.namaplay.app.downloads.DownloadStatus
import com.namaplay.app.downloads.downloadQualityLabel
import com.namaplay.app.downloads.refreshSourceBeforeDownload
import kotlinx.coroutines.launch
import com.namaplay.app.utils.CacheUtils
import com.namaplay.app.utils.DownloadUtils
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.formatSourceQualityLabel
import com.namaplay.app.utils.rememberExactSourceSize
import com.namaplay.app.utils.shouldProbeExactSize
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

/**
 * The same download actions work for movie links and episode links.
 * [title] / [posterUrl] identify the title in the Downloads section
 * when the user picks «دانلود در نما‌پلی» (round 100); the movie and
 * series callers thread them through (episode title for series).
 */
@Composable
fun SourceDownloadOptions(
    source: Source,
    // Round 122: true when [source] is one episode's link, so
    // its approximate per-quality size refines to exact here.
    episodeContext: Boolean = false,
    title: String,
    posterUrl: String?,
    // Round 100 (addition): catalogue identity from the movie /
    // series caller, for the Downloads tabs + View details;
    // null keeps the download under All only.
    catalogueRef: DownloadCatalogueRef? = null,
    // Opens the Downloads section (duplicate dialog action).
    onOpenDownloads: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var duplicate by remember { mutableStateOf<DownloadItem?>(null) }
    // Round 106: a favourite movie's stored link can be dead
    // (HTTP 404) while the catalogue holds a fresh one, so every
    // action below first re-resolves the link (see
    // FreshDownloadLink). The dialog stays open, actions disabled,
    // while that runs; a failed refresh falls back to the original
    // link inside refreshSourceBeforeDownload — it never dismisses
    // the dialog, navigates, or breaks the Favourites tab behind it.
    var refreshing by remember(source.url) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun withFreshSource(action: (Source) -> Unit) {
        if (refreshing) return
        refreshing = true
        scope.launch {
            val fresh = refreshSourceBeforeDownload(
                context, source, catalogueRef
            )
            refreshing = false
            action(fresh)
        }
    }
    duplicate?.let { existing ->
        val statusText = stringResource(
            when (existing.status) {
                DownloadStatus.COMPLETED ->
                    R.string.downloads_status_completed
                DownloadStatus.PAUSED -> R.string.downloads_status_paused
                DownloadStatus.QUEUED -> R.string.downloads_status_queued
                else -> R.string.downloads_status_downloading
            }
        )
        AlertDialog(
            onDismissRequest = { duplicate = null; onDismiss() },
            title = {
                Text(stringResource(R.string.downloads_duplicate_title))
            },
            text = {
                Text(
                    if (downloadQualityLabel(existing.quality) == null) {
                        stringResource(
                            R.string.downloads_duplicate_message_no_quality,
                            existing.title, statusText
                        )
                    } else {
                        stringResource(
                            R.string.downloads_duplicate_message,
                            existing.title,
                            downloadQualityLabel(existing.quality) ?: "",
                            statusText
                        )
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    duplicate = null
                    onDismiss()
                    onOpenDownloads()
                }) {
                    Text(stringResource(R.string.downloads_duplicate_open))
                }
            },
            dismissButton = {
                TextButton(onClick = { duplicate = null; onDismiss() }) {
                    Text(stringResource(R.string.close))
                }
            },
            shape = DialogShape, tonalElevation = 6.dp
        )
        return
    }
    // Round 122: the dialog names what is being downloaded —
    // quality (a teaser's numeric quality when reliably known)
    // and size: exact when probed, otherwise the existing
    // approximate per-quality size/range (≈, never hidden
    // while probing or on failure).
    val language = LanguageUtils.getSavedLanguage(context)
    val exactSize = rememberExactSourceSize(
        source, shouldProbeExactSize(source, episodeContext)
    )
    val sizeText = CacheUtils.formatSourceSize(source, language, exactSize)
    val qualityText = formatSourceQualityLabel(source, language)
        .takeIf { it.isNotBlank() }
    val detailText = listOfNotNull(qualityText, sizeText)
        .joinToString(" · ").takeIf { it.isNotBlank() }
    DownloadOptionsDialog(
        onDismiss = onDismiss,
        busy = refreshing,
        detailText = detailText,
        onDownloadInApp = {
            withFreshSource { fresh ->
                when (val result = DownloadManager.enqueueResult(
                    context = context,
                    url = fresh.url,
                    // Round 105: never fall back to a literal
                    // "null" quality as the download's title.
                    title = title.ifBlank {
                        downloadQualityLabel(fresh.quality).orEmpty()
                    },
                    posterUrl = posterUrl,
                    quality = downloadQualityLabel(fresh.quality),
                    sourceType = fresh.type.takeIf { it.isNotBlank() },
                    catalogueRef = catalogueRef
                )) {
                    is DownloadManager.EnqueueResult.Started -> {
                        Toast.makeText(
                            context,
                            context.getString(R.string.download_started),
                            Toast.LENGTH_SHORT
                        ).show()
                        // Round 101: go straight to Downloads showing
                        // this title (enqueue set pendingFocusId; the
                        // screen expands/scrolls to it). Dismiss first,
                        // like the duplicate dialog's open action.
                        onDismiss()
                        onOpenDownloads()
                    }
                    is DownloadManager.EnqueueResult.Duplicate -> {
                        // Blocked: show the duplicate dialog instead
                        // of dismissing.
                        duplicate = result.existing
                    }
                    DownloadManager.EnqueueResult.Rejected -> {
                        Toast.makeText(
                            context,
                            context.getString(
                                R.string.download_start_failed
                            ),
                            Toast.LENGTH_SHORT
                        ).show()
                        onDismiss()
                    }
                }
            }
            // Async (refresh first): never dismiss synchronously.
            false
        },
        onCopyLink = {
            withFreshSource { fresh ->
                DownloadUtils.copyToClipboard(context, fresh.url)
                onDismiss()
            }
        },
        onDownloadWithBrowser = {
            withFreshSource { fresh ->
                DownloadUtils.openUrl(context, fresh.url)
                onDismiss()
            }
        },
        onDownloadWithADM = {
            withFreshSource { fresh ->
                DownloadUtils.openWithADM(context, fresh.url)
                onDismiss()
            }
        }
    )
}

@Composable
fun DownloadOptionsDialog(
    onDismiss: () -> Unit,
    // Returns true when the dialog should dismiss afterwards
    // (false while the duplicate dialog replaces it, and while
    // the round-106 fresh-link refresh runs before the action).
    onDownloadInApp: () -> Boolean,
    onCopyLink: () -> Unit,
    onDownloadWithBrowser: () -> Unit,
    onDownloadWithADM: () -> Unit,
    // Round 106: true while the chosen link is being refreshed;
    // actions and dismissal wait so no tap can consume the stale
    // link or strand the refresh half-done.
    busy: Boolean = false,
    // Round 122: "720 · ≈627 MB" / «تیزر · ۷۲۰ · ۴۵ MB» line
    // under the hint; null keeps the old hint-only dialog.
    detailText: String? = null
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { DialogTitle(stringResource(R.string.download_options_title),
            Icons.Default.Download) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(
                    if (busy) R.string.download_refreshing_link
                    else R.string.download_options_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!detailText.isNullOrBlank()) {
                    Text(detailText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface)
                }
            }
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DownloadAction(R.string.download_options_copy_link, onDismiss, onCopyLink,
                    icon = Icons.Default.ContentCopy, enabled = !busy,
                    dismissAfterAction = false)
                SectionHeading(stringResource(R.string.movie_download_options),
                    Icons.Default.Download)
                // Round 100: in-app download first, beside the
                // existing browser / ADM options (never replacing
                // them), and the dialog's initial TV focus.
                DownloadAction(R.string.download_options_in_app, onDismiss,
                    { if (onDownloadInApp()) onDismiss() },
                    icon = Icons.Default.Download,
                    modifier = Modifier.tvDialogInitialFocus(),
                    enabled = !busy,
                    dismissAfterAction = false)
                DownloadAction(R.string.download_options_browser, onDismiss, onDownloadWithBrowser,
                    icon = Icons.Default.Public, enabled = !busy,
                    dismissAfterAction = false)
                DownloadAction(R.string.download_options_adm, onDismiss, onDownloadWithADM,
                    icon = Icons.Default.Download, enabled = !busy,
                    dismissAfterAction = false)
                TextButton(onClick = onDismiss, enabled = !busy,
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
                           icon: ImageVector? = null,
                           enabled: Boolean = true,
                           dismissAfterAction: Boolean = true) {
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
        onClick = { onAction(); if (dismissAfterAction) onDismiss() },
        enabled = enabled,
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
