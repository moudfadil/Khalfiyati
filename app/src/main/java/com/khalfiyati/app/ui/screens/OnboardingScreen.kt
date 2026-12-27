package com.khalfiyati.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.khalfiyati.app.R
import com.khalfiyati.app.domain.FirstScheduleMode
import com.khalfiyati.app.domain.FirstSchedulePlan
import com.khalfiyati.app.domain.OnboardingStarterLogic
import com.khalfiyati.app.domain.ScheduleTimeCalculator
import com.khalfiyati.app.domain.model.TargetScreen
import com.khalfiyati.app.ui.components.SystemPermissions
import com.khalfiyati.app.wallpaper.OnlinePresets
import com.khalfiyati.app.wallpaper.PresetOnlineSource

private val ONBOARDING_TIME_PRESETS = listOf(
    7 to 0,
    8 to 0,
    12 to 0,
    18 to 0,
    22 to 0
)

private val ONBOARDING_INTERVAL_PRESETS = listOf(
    15 to "15 د",
    30 to "30 د",
    60 to "1 س",
    120 to "2 س",
    360 to "6 س",
    1440 to "24 س"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    onSkip: () -> Unit,
    onComplete: (
        selectedPresets: List<PresetOnlineSource>,
        localUris: List<Uri>,
        targetScreen: TargetScreen,
        plan: FirstSchedulePlan,
        applyFirstNow: Boolean
    ) -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val presets = remember { OnlinePresets.SUGGESTIONS }

    var currentStep by remember { mutableIntStateOf(0) }
    var selectedPresetUrls by remember {
        mutableStateOf(OnboardingStarterLogic.defaultSelectedPresetUrls(presets))
    }
    var pickedLocalUris by remember { mutableStateOf<List<Uri>>(emptyList()) }

    var scheduleMode by remember { mutableStateOf(FirstScheduleMode.DAILY_TIME) }
    var selectedHour by remember { mutableIntStateOf(8) }
    var selectedMinute by remember { mutableIntStateOf(0) }
    var selectedIntervalMinutes by remember { mutableIntStateOf(60) }
    var selectedTarget by remember { mutableStateOf(TargetScreen.BOTH) }
    var applyFirstNow by remember { mutableStateOf(false) }
    var showTimePickerDialog by remember { mutableStateOf(false) }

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

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { uris ->
        if (uris.isNotEmpty()) {
            pickedLocalUris = (pickedLocalUris + uris).distinct()
        }
    }

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.onboarding_step_indicator, currentStep + 1, 3),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
                StepDots(currentStep = currentStep, totalSteps = 3)
                TextButton(onClick = onSkip) {
                    Text(stringResource(R.string.action_skip))
                }
            }
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentStep > 0) {
                        OutlinedButton(
                            onClick = { currentStep-- },
                            modifier = Modifier.weight(0.4f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(stringResource(R.string.action_back))
                        }
                    }

                    Button(
                        onClick = {
                            if (currentStep < 2) {
                                currentStep++
                            } else {
                                val chosenPresets = presets.filter { it.url in selectedPresetUrls }
                                onComplete(
                                    chosenPresets,
                                    pickedLocalUris,
                                    selectedTarget,
                                    FirstSchedulePlan(
                                        mode = scheduleMode,
                                        hour = selectedHour,
                                        minute = selectedMinute,
                                        intervalMinutes = selectedIntervalMinutes
                                    ),
                                    applyFirstNow
                                )
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = when (currentStep) {
                                0 -> stringResource(R.string.onboarding_start_button)
                                1 -> stringResource(R.string.action_next)
                                else -> stringResource(R.string.onboarding_finish_button)
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        AnimatedContent(
            targetState = currentStep,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            label = "onboarding_step"
        ) { step ->
            when (step) {
                0 -> WelcomeStep()
                1 -> StarterPackStep(
                    presets = presets,
                    selectedUrls = selectedPresetUrls,
                    pickedLocalCount = pickedLocalUris.size,
                    onTogglePreset = { url ->
                        selectedPresetUrls = if (url in selectedPresetUrls) {
                            selectedPresetUrls - url
                        } else {
                            selectedPresetUrls + url
                        }
                    },
                    onPickLocalPhotos = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
                else -> FirstScheduleAndPermissionsStep(
                    scheduleMode = scheduleMode,
                    selectedHour = selectedHour,
                    selectedMinute = selectedMinute,
                    selectedIntervalMinutes = selectedIntervalMinutes,
                    selectedTarget = selectedTarget,
                    applyFirstNow = applyFirstNow,
                    exactAlarmOk = exactAlarmOk,
                    notificationsOk = notificationsOk,
                    batteryOk = batteryOk,
                    onModeChange = { scheduleMode = it },
                    onTimePresetSelect = { h, m ->
                        selectedHour = h
                        selectedMinute = m
                    },
                    onOpenCustomTime = { showTimePickerDialog = true },
                    onIntervalSelect = { selectedIntervalMinutes = it },
                    onTargetSelect = { selectedTarget = it },
                    onApplyFirstNowChange = { applyFirstNow = it },
                    onRequestExactAlarm = { SystemPermissions.openExactAlarmSettings(context) },
                    onRequestNotifications = onRequestNotificationPermission,
                    onRequestBattery = { SystemPermissions.openBatterySettings(context) }
                )
            }
        }
    }

    if (showTimePickerDialog) {
        val pickerState = rememberTimePickerState(
            initialHour = selectedHour,
            initialMinute = selectedMinute,
            is24Hour = false
        )
        Dialog(onDismissRequest = { showTimePickerDialog = false }) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TimePicker(state = pickerState)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showTimePickerDialog = false }) {
                            Text(stringResource(R.string.action_cancel))
                        }
                        Button(
                            onClick = {
                                selectedHour = pickerState.hour
                                selectedMinute = pickerState.minute
                                showTimePickerDialog = false
                            }
                        ) {
                            Text(stringResource(R.string.action_save))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepDots(currentStep: Int, totalSteps: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(totalSteps) { index ->
            val active = index == currentStep
            Box(
                modifier = Modifier
                    .height(8.dp)
                    .width(if (active) 22.dp else 8.dp)
                    .clip(CircleShape)
                    .background(
                        if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
            )
        }
    }
}

@Composable
private fun WelcomeStep() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        val gradient = Brush.linearGradient(
            colors = listOf(
                MaterialTheme.colorScheme.primary,
                MaterialTheme.colorScheme.secondary
            )
        )
        Box(
            modifier = Modifier
                .size(104.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(gradient),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Wallpaper,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(54.dp)
            )
        }

        Text(
            text = stringResource(R.string.onboarding_welcome_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.onboarding_welcome_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(4.dp))

        FeatureCard(
            icon = Icons.Rounded.Schedule,
            title = stringResource(R.string.onboarding_feature_schedule_title),
            description = stringResource(R.string.onboarding_feature_schedule_desc)
        )
        FeatureCard(
            icon = Icons.Rounded.CloudQueue,
            title = stringResource(R.string.onboarding_feature_sources_title),
            description = stringResource(R.string.onboarding_feature_sources_desc)
        )
        FeatureCard(
            icon = Icons.Rounded.Lock,
            title = stringResource(R.string.onboarding_feature_privacy_title),
            description = stringResource(R.string.onboarding_feature_privacy_desc)
        )
    }
}

@Composable
private fun FeatureCard(
    icon: ImageVector,
    title: String,
    description: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StarterPackStep(
    presets: List<PresetOnlineSource>,
    selectedUrls: Set<String>,
    pickedLocalCount: Int,
    onTogglePreset: (String) -> Unit,
    onPickLocalPhotos: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.onboarding_starter_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = stringResource(R.string.onboarding_starter_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        presets.forEach { preset ->
            val checked = preset.url in selectedUrls
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onTogglePreset(preset.url) },
                shape = RoundedCornerShape(16.dp),
                border = if (checked) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                colors = CardDefaults.cardColors(
                    containerColor = if (checked) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { onTogglePreset(preset.url) }
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = preset.title,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        if (preset.isDefaultStarter) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = stringResource(R.string.onboarding_default_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = preset.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (selectedUrls.isEmpty()) {
            Text(
                text = stringResource(R.string.onboarding_starter_none_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text(
                text = stringResource(R.string.onboarding_starter_selected_count, selectedUrls.size),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }

        OutlinedButton(
            onClick = onPickLocalPhotos,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                if (pickedLocalCount > 0) {
                    stringResource(R.string.onboarding_pick_local_button, pickedLocalCount)
                } else {
                    stringResource(R.string.onboarding_pick_local_empty)
                }
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FirstScheduleAndPermissionsStep(
    scheduleMode: FirstScheduleMode,
    selectedHour: Int,
    selectedMinute: Int,
    selectedIntervalMinutes: Int,
    selectedTarget: TargetScreen,
    applyFirstNow: Boolean,
    exactAlarmOk: Boolean,
    notificationsOk: Boolean,
    batteryOk: Boolean,
    onModeChange: (FirstScheduleMode) -> Unit,
    onTimePresetSelect: (Int, Int) -> Unit,
    onOpenCustomTime: () -> Unit,
    onIntervalSelect: (Int) -> Unit,
    onTargetSelect: (TargetScreen) -> Unit,
    onApplyFirstNowChange: (Boolean) -> Unit,
    onRequestExactAlarm: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestBattery: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = stringResource(R.string.onboarding_schedule_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = stringResource(R.string.onboarding_schedule_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = scheduleMode == FirstScheduleMode.DAILY_TIME,
                        onClick = { onModeChange(FirstScheduleMode.DAILY_TIME) },
                        label = { Text(stringResource(R.string.onboarding_mode_daily)) }
                    )
                    FilterChip(
                        selected = scheduleMode == FirstScheduleMode.PERIODIC,
                        onClick = { onModeChange(FirstScheduleMode.PERIODIC) },
                        label = { Text(stringResource(R.string.onboarding_mode_periodic)) }
                    )
                }

                if (scheduleMode == FirstScheduleMode.DAILY_TIME) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ONBOARDING_TIME_PRESETS.forEach { (h, m) ->
                            val text = ScheduleTimeCalculator.formatTime12hAr(h, m)
                            FilterChip(
                                selected = selectedHour == h && selectedMinute == m,
                                onClick = { onTimePresetSelect(h, m) },
                                label = { Text(text) }
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenCustomTime,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            stringResource(
                                R.string.onboarding_custom_time_button,
                                ScheduleTimeCalculator.formatTime12hAr(selectedHour, selectedMinute)
                            )
                        )
                    }
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ONBOARDING_INTERVAL_PRESETS.forEach { (minutes, label) ->
                            FilterChip(
                                selected = selectedIntervalMinutes == minutes,
                                onClick = { onIntervalSelect(minutes) },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.target_apply_on),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TargetScreen.entries.forEach { screen ->
                        FilterChip(
                            selected = selectedTarget == screen,
                            onClick = { onTargetSelect(screen) },
                            label = { Text(screen.labelAr) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_apply_now_toggle),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = applyFirstNow, onCheckedChange = onApplyFirstNowChange)
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.onboarding_permissions_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.onboarding_permissions_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OnboardingPermissionItem(
                    title = stringResource(R.string.settings_perm_exact_title),
                    description = stringResource(R.string.onboarding_perm_exact_desc),
                    granted = exactAlarmOk,
                    onEnable = onRequestExactAlarm
                )
                HorizontalDivider()
                OnboardingPermissionItem(
                    title = stringResource(R.string.settings_perm_notify_title),
                    description = stringResource(R.string.onboarding_perm_notify_desc),
                    granted = notificationsOk,
                    onEnable = onRequestNotifications
                )
                HorizontalDivider()
                OnboardingPermissionItem(
                    title = stringResource(R.string.settings_perm_battery_title),
                    description = stringResource(R.string.onboarding_perm_battery_desc),
                    granted = batteryOk,
                    onEnable = onRequestBattery
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun OnboardingPermissionItem(
    title: String,
    description: String,
    granted: Boolean,
    onEnable: () -> Unit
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
            Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!granted) {
            TextButton(onClick = onEnable) {
                Text(stringResource(R.string.action_enable))
            }
        }
    }
}
