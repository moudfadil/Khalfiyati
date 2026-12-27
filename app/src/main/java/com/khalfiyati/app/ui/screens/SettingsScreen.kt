package com.khalfiyati.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.khalfiyati.app.BuildConfig
import com.khalfiyati.app.R
import com.khalfiyati.app.data.local.HistoryEntity
import com.khalfiyati.app.domain.model.AppSettings
import com.khalfiyati.app.domain.model.ScaleMode
import com.khalfiyati.app.ui.UpdateUiState
import com.khalfiyati.app.ui.components.SystemPermissions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    history: List<HistoryEntity>,
    updateState: UpdateUiState,
    onCheckUpdatesNow: () -> Unit,
    onUpdateNotifyOnAppUpdate: (Boolean) -> Unit,
    onUpdateScaleMode: (ScaleMode) -> Unit,
    onUpdateNotify: (Boolean) -> Unit,
    onReopenOnboarding: () -> Unit,
    onClearHistory: () -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var exactAlarmOk by remember { mutableStateOf(SystemPermissions.checkExactAlarm(context)) }
    var notificationsOk by remember { mutableStateOf(SystemPermissions.checkNotifications(context)) }
    var batteryOk by remember { mutableStateOf(SystemPermissions.checkBatteryIgnored(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                exactAlarmOk = SystemPermissions.checkExactAlarm(context)
                notificationsOk = SystemPermissions.checkNotifications(context)
                batteryOk = SystemPermissions.checkBatteryIgnored(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_updates_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(
                                    R.string.settings_current_version,
                                    BuildConfig.VERSION_NAME,
                                    BuildConfig.GITHUB_OWNER,
                                    BuildConfig.GITHUB_REPO
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (!updateState.statusText.isNullOrBlank()) {
                        Text(
                            text = updateState.statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (updateState.availableUpdate != null) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = if (updateState.availableUpdate != null) FontWeight.Bold else FontWeight.Normal
                        )
                    } else if (settings.lastUpdateCheckAt > 0L) {
                        val fmt = remember { SimpleDateFormat("dd/MM - hh:mm a", Locale.getDefault()) }
                        Text(
                            text = stringResource(R.string.settings_last_check, fmt.format(Date(settings.lastUpdateCheckAt))),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.settings_notify_update_toggle), style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = settings.notifyOnAppUpdate,
                            onCheckedChange = onUpdateNotifyOnAppUpdate
                        )
                    }

                    Button(
                        onClick = onCheckUpdatesNow,
                        enabled = !updateState.isChecking && !updateState.isDownloading,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (updateState.isChecking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.settings_check_update_loading))
                        } else {
                            Text(
                                if (updateState.availableUpdate != null) {
                                    stringResource(
                                        R.string.settings_check_update_available,
                                        updateState.availableUpdate.versionName
                                    )
                                } else {
                                    stringResource(R.string.settings_check_update_now)
                                }
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_readiness_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    PermissionRow(
                        title = stringResource(R.string.settings_perm_exact_title),
                        subtitle = if (exactAlarmOk) {
                            stringResource(R.string.settings_perm_exact_ok)
                        } else {
                            stringResource(R.string.settings_perm_exact_missing)
                        },
                        granted = exactAlarmOk,
                        onFix = { SystemPermissions.openExactAlarmSettings(context) }
                    )

                    HorizontalDivider()

                    PermissionRow(
                        title = stringResource(R.string.settings_perm_notify_title),
                        subtitle = if (notificationsOk) {
                            stringResource(R.string.settings_perm_notify_ok)
                        } else {
                            stringResource(R.string.settings_perm_notify_missing)
                        },
                        granted = notificationsOk,
                        onFix = onRequestNotificationPermission
                    )

                    HorizontalDivider()

                    PermissionRow(
                        title = stringResource(R.string.settings_perm_battery_title),
                        subtitle = if (batteryOk) {
                            stringResource(R.string.settings_perm_battery_ok)
                        } else {
                            stringResource(R.string.settings_perm_battery_missing)
                        },
                        granted = batteryOk,
                        onFix = { SystemPermissions.openBatterySettings(context) }
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_display_prefs_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        stringResource(R.string.settings_scale_mode_label),
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ScaleMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.scaleMode == mode,
                                onClick = { onUpdateScaleMode(mode) },
                                label = { Text(mode.labelAr) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.settings_notify_on_change), style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = settings.notifyOnChange, onCheckedChange = onUpdateNotify)
                    }

                    HorizontalDivider()

                    OutlinedButton(
                        onClick = onReopenOnboarding,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.settings_reopen_onboarding))
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.settings_history_title, history.size),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (history.isNotEmpty()) {
                    TextButton(onClick = onClearHistory) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_clear))
                    }
                }
            }
        }

        if (history.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.settings_history_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        } else {
            items(history, key = { it.id }) { entry ->
                HistoryRowCard(entry)
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onFix: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = if (granted) Color(0xFF2A9D8F) else Color(0xFFE76F51)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!granted) {
            TextButton(onClick = onFix) {
                Text(stringResource(R.string.action_enable))
            }
        }
    }
}

@Composable
private fun HistoryRowCard(entry: HistoryEntity) {
    val formatter = remember { SimpleDateFormat("dd/MM - hh:mm a", Locale.getDefault()) }
    val timeStr = formatter.format(Date(entry.timestamp))

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (entry.success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = if (entry.success) Color(0xFF2A9D8F) else MaterialTheme.colorScheme.error
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(entry.title, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "${entry.sourceSummary} • ${entry.targetEnum().shortLabelAr}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!entry.success) {
                    Text(
                        text = entry.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            Text(
                text = timeStr,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
