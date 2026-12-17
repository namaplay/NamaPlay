package com.namaplay.app.screens.settings

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.AutoMode
import com.namaplay.app.ui.theme.GlassCard as Card
import com.namaplay.app.ui.theme.chromePillColor
import com.namaplay.app.ui.theme.glassFill
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.namaplay.app.R
import com.namaplay.app.data.model.ConnectionTimeoutPreset
import com.namaplay.app.navigation.bottomBarClearance
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.components.tvFocusBorder
import com.namaplay.app.components.SettingsCardShape
import com.namaplay.app.components.SettingsSectionTitle
import com.namaplay.app.components.SettingsToggleCard
import com.namaplay.app.components.SettingsSubPage
import com.namaplay.app.components.settingsFocusBorder
import com.namaplay.app.ui.settings.ServerProbeResult
import com.namaplay.app.ui.settings.ServerSettingsViewModel
import com.namaplay.app.utils.localizeDigits
import java.util.Locale
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Timer

/** Only server labels, never their hosts, are shown. Auto can still fail over from the chosen server. */
@Composable
fun ServerSettingsScreen(
    navController: NavController?,
    viewModel: ServerSettingsViewModel = viewModel()
) {
    val settings by viewModel.settings.collectAsState()
    val testResults by viewModel.testResults.collectAsState()
    val isTesting by viewModel.isTesting.collectAsState()
    val labels = listOf(R.string.server_1, R.string.server_2, R.string.server_3)
    val timeoutLabels = mapOf(
        ConnectionTimeoutPreset.FAST to R.string.server_timeout_fast,
        ConnectionTimeoutPreset.NORMAL to R.string.server_timeout_normal,
        ConnectionTimeoutPreset.SLOW to R.string.server_timeout_slow
    )

    SettingsSubPage(
        title = stringResource(R.string.server_settings),
        navController = navController,
        icon = Icons.Default.Dns
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    // Round 54, item 1: + navigation-bar clearance
                    // inside the scroll (see bottomBarClearance).
                    .padding(
                        start = 16.dp, top = 8.dp, end = 16.dp,
                        bottom = 8.dp + bottomBarClearance()
                    )
            ) {
                SettingsToggleCard(
                    icon = Icons.Default.AutoMode,
                    title = stringResource(R.string.server_auto),
                    summary = stringResource(R.string.server_auto_hint),
                    checked = settings.automatic,
                    focusKey = "server-auto",
                    onToggle = { viewModel.setAutomatic(!settings.automatic) }
                )

                Spacer(Modifier.height(24.dp))
                SettingsSectionTitle(stringResource(R.string.server_choice), Icons.Default.Dns)
                // Keep all three visible, including in Auto mode. Each card is a single
                // D-pad focus target and selecting one changes the starting server only.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (1..3).forEach { number ->
                        val serverInteraction = remember(number) { MutableInteractionSource() }
                        val serverFocused by serverInteraction.collectIsFocusedAsState()
                        val selected = settings.currentServer == number
                        Card(
                            onClick = { viewModel.selectServer(number) },
                            interactionSource = serverInteraction,
                            modifier = Modifier.tvFocusItem("server-choice-$number")
                                .weight(1f)
                                .heightIn(min = 56.dp)
                                .settingsFocusBorder(serverFocused)
                                .then(
                                    if (selected) Modifier.border(
                                        1.5.dp,
                                        MaterialTheme.colorScheme.primary,
                                        SettingsCardShape
                                    ) else Modifier
                                ),
                            shape = SettingsCardShape,
                            colors = CardDefaults.cardColors(
                                // Round 10: the selected card keeps its
                                // translucent primaryContainer state tint;
                                // the unselected card is the single glass
                                // fill, not a solid variant slab.
                                containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else glassFill(MaterialTheme.colorScheme.surfaceVariant)
                            )
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    stringResource(labels[number - 1]),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                // The highlight already marks the active server; this line states it
                // explicitly and updates live when failover promotes another server,
                // since it reads settings.currentServer.
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(
                        R.string.server_currently_active,
                        stringResource(labels[settings.currentServer - 1])
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(24.dp))
                SettingsSectionTitle(stringResource(R.string.server_test_connection), Icons.Default.NetworkCheck)
                Button(
                    onClick = { viewModel.testConnections() },
                    enabled = !isTesting,
                    shape = CircleShape,
                    modifier = Modifier.tvFocusItem("server-test").fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    Text(
                        if (isTesting) stringResource(R.string.server_test_testing)
                        else stringResource(R.string.server_test_connection)
                    )
                }
                // Results are transient: shown only once a test has run.
                if (testResults.any { it != ServerProbeResult.Unknown }) {
                    Spacer(Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..3).forEach { number ->
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .clip(SettingsCardShape)
                                    .background(chromePillColor())
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    stringResource(labels[number - 1]),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = when (val result = testResults[number - 1]) {
                                        ServerProbeResult.Unknown -> ""
                                        ServerProbeResult.Testing ->
                                            stringResource(R.string.server_test_testing)
                                        is ServerProbeResult.Reachable ->
                                            stringResource(
                                                R.string.server_test_reachable,
                                                result.latencyMs.toString()
                                                    .localizeDigits(Locale.getDefault().language)
                                            )
                                        ServerProbeResult.Unreachable ->
                                            stringResource(R.string.server_test_unreachable)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = when (testResults[number - 1]) {
                                        is ServerProbeResult.Reachable ->
                                            MaterialTheme.colorScheme.primary
                                        ServerProbeResult.Unreachable ->
                                            MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
                SettingsSectionTitle(stringResource(R.string.server_timeout), Icons.Default.Timer)
                // Same selectable-card style as the server-choice row.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConnectionTimeoutPreset.values().forEach { preset ->
                        val presetInteraction = remember(preset) { MutableInteractionSource() }
                        val presetFocused by presetInteraction.collectIsFocusedAsState()
                        val selected = settings.timeoutPreset == preset
                        Card(
                            onClick = { viewModel.setTimeoutPreset(preset) },
                            interactionSource = presetInteraction,
                            modifier = Modifier.tvFocusItem("server-timeout-${preset.name.lowercase()}")
                                .weight(1f)
                                .heightIn(min = 56.dp)
                                .settingsFocusBorder(presetFocused)
                                .then(
                                    if (selected) Modifier.border(
                                        1.5.dp,
                                        MaterialTheme.colorScheme.primary,
                                        SettingsCardShape
                                    ) else Modifier
                                ),
                            shape = SettingsCardShape,
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else glassFill(MaterialTheme.colorScheme.surfaceVariant)
                            )
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    stringResource(timeoutLabels.getValue(preset)),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.server_timeout_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(24.dp))
                TextButton(onClick = viewModel::reset,
                    modifier = Modifier.tvFocusItem("server-reset").tvFocusBorder(CircleShape)) {
                    Text(stringResource(R.string.server_reset_all))
                }
            }
        }
    }
}
