package com.namaplay.app.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.namaplay.app.R
import com.namaplay.app.data.model.FavoriteGroup
import com.namaplay.app.navigation.tvDialogInitialFocus
import com.namaplay.app.ui.theme.GlassAlertDialog as AlertDialog
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.utils.StorageUtils
import com.namaplay.app.utils.localizeTitleDigits
import com.namaplay.app.ui.theme.PillShape
import java.util.UUID
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme

/**
 * Playlist chooser shown after tapping the heart on a movie/series
 * detail screen. This is the Favorites "Move to playlist" dialog
 * generalised to one item: it lists the existing (non-default)
 * playlists with checkboxes pre-checked for the playlists that already
 * contain this item, plus an inline create-new field. Save applies the
 * membership changes (checked playlists gain the item, unchecked ones
 * lose it). The item itself must already be saved as a Favorite before
 * this opens — cancelling therefore still leaves it in Favorites, just
 * in no playlist. The default "Favorites" group is not listed: it is
 * the all-favorites view, not a playlist.
 */
@Composable
fun PlaylistChooserDialog(
    itemId: Int,
    itemType: String,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    var groups by remember { mutableStateOf(StorageUtils.loadAllFavoriteGroups(context)) }
    val playlists = groups.filter { !it.isDefault }
    var selectedIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var newName by remember { mutableStateOf("") }

    // Pre-check the playlists that already contain this item.
    // Round 65 (item 4): from the groups already loaded above —
    // isFavoriteInGroup re-read + re-decoded the groups file
    // once per playlist here.
    LaunchedEffect(itemId, itemType) {
        selectedIds = playlists.filter { group ->
            if (itemType == "movie") group.containsMovie(itemId)
            else group.containsSeries(itemId)
        }.map { it.id }
    }
    val saveScope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.PlaylistPlay, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.favorite_save_to_playlists))
            }
        },
        text = {
            Column(Modifier.fillMaxWidth()) {
                if (playlists.isEmpty()) {
                    Text(stringResource(R.string.playlist_none_yet))
                } else {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                        items(playlists, key = { it.id }) { group ->
                            val checked = selectedIds.contains(group.id)
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .tvFocusBorder()
                                    .clickable {
                                        selectedIds = if (checked) selectedIds - group.id
                                        else selectedIds + group.id
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // The row is the only focus target; OK on the checkbox toggles the row.
                                Checkbox(checked = checked, onCheckedChange = null)
                                Icon(Icons.Default.PlaylistPlay, contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 4.dp).size(18.dp))
                                Text(
                                    group.name.localizeTitleDigits(
                                        LanguageUtils.getSavedLanguage(
                                            LocalContext.current
                                        )
                                    ),
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text(stringResource(R.string.playlist_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = {
                        val trimmed = newName.trim()
                        if (trimmed.isEmpty()) return@TextButton
                        if (groups.any {
                                it.name.equals(trimmed, ignoreCase = true) && !it.isDefault
                            }
                        ) return@TextButton
                        val created = FavoriteGroup(
                            id = UUID.randomUUID().toString(), name = trimmed
                        )
                        // Round 65 (item 4): write on IO.
                        selectedIds = selectedIds + created.id
                        newName = ""
                        saveScope.launch {
                            withContext(Dispatchers.IO) {
                                StorageUtils.saveFavoriteGroup(context, created)
                            }
                            groups = withContext(Dispatchers.IO) {
                                StorageUtils.loadAllFavoriteGroups(context)
                            }
                        }
                    },
                    enabled = newName.isNotBlank(),
                    modifier = Modifier.tvFocusBorder(PillShape)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null,
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.create_playlist))
                }
            }
        },
        confirmButton = {
            TextButton(
                modifier = Modifier.tvFocusBorder(PillShape),
                onClick = {
                    // Round 65 (item 4): one batched membership
                    // write on IO instead of a decode + write per
                    // playlist on the tap; the dialog closes when
                    // it lands, as before.
                    val selected = selectedIds.toSet()
                    saveScope.launch {
                        withContext(Dispatchers.IO) {
                            StorageUtils.setFavoriteGroupMemberships(
                                context, itemId, itemType, selected
                            )
                        }
                        onSaved()
                    }
                }
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.tvDialogInitialFocus().tvFocusBorder(PillShape)
            ) { Text(stringResource(R.string.cancel)) }
        }
    )
}
