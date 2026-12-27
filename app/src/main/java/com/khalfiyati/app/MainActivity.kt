package com.khalfiyati.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.khalfiyati.app.data.local.ScheduleEntity
import com.khalfiyati.app.scheduler.NotificationHelper
import com.khalfiyati.app.ui.MainViewModel
import com.khalfiyati.app.ui.components.AddOnlineDialog
import com.khalfiyati.app.ui.components.ScheduleEditorDialog
import com.khalfiyati.app.ui.components.UpdateDialog
import com.khalfiyati.app.ui.screens.LibraryScreen
import com.khalfiyati.app.ui.screens.OnboardingScreen
import com.khalfiyati.app.ui.screens.SchedulesScreen
import com.khalfiyati.app.ui.screens.SettingsScreen
import com.khalfiyati.app.ui.theme.KhalfiyatiTheme
import kotlinx.coroutines.flow.collectLatest

private enum class AppTab(val titleRes: Int, val headerRes: Int, val icon: ImageVector) {
    SCHEDULES(R.string.tab_schedules, R.string.tab_schedules_header, Icons.Rounded.Schedule),
    LIBRARY(R.string.tab_library, R.string.tab_library_header, Icons.Rounded.PhotoLibrary),
    SETTINGS(R.string.tab_settings, R.string.tab_settings_header, Icons.Rounded.Tune)
}

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val openedFromUpdateNotification =
            intent?.getBooleanExtra(NotificationHelper.EXTRA_CHECK_UPDATE, false) == true

        setContent {
            KhalfiyatiTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    KhalfiyatiRoot(
                        viewModel = viewModel,
                        openedFromUpdateNotification = openedFromUpdateNotification
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KhalfiyatiRoot(
    viewModel: MainViewModel,
    openedFromUpdateNotification: Boolean
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    var currentTab by remember {
        mutableStateOf(if (openedFromUpdateNotification) AppTab.SETTINGS else AppTab.SCHEDULES)
    }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<ScheduleEntity?>(null) }
    var showAddOnlineDialog by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importLocalImages(uris)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    // Check for updates automatically after initialization when onboarding is not active
    LaunchedEffect(state.isInitialized, state.showOnboarding) {
        if (state.isInitialized && !state.showOnboarding) {
            viewModel.checkForUpdates(manual = openedFromUpdateNotification)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshInstallPermissionState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (!state.isInitialized) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    if (state.showOnboarding) {
        OnboardingScreen(
            onSkip = viewModel::skipOnboarding,
            onComplete = { presets, localUris, target, plan, applyNow ->
                viewModel.completeOnboarding(presets, localUris, target, plan, applyNow)
            },
            onRequestNotificationPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        )
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(currentTab.headerRes),
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                when (currentTab) {
                    AppTab.SCHEDULES -> ExtendedFloatingActionButton(
                        onClick = {
                            editingSchedule = null
                            showScheduleDialog = true
                        },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text(stringResource(R.string.fab_new_schedule), fontWeight = FontWeight.Bold) }
                    )
                    AppTab.LIBRARY -> ExtendedFloatingActionButton(
                        onClick = { showAddOnlineDialog = true },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text(stringResource(R.string.fab_add_online), fontWeight = FontWeight.Bold) }
                    )
                    AppTab.SETTINGS -> Unit
                }
            },
            bottomBar = {
                NavigationBar {
                    AppTab.entries.forEach { tab ->
                        val label = stringResource(tab.titleRes)
                        NavigationBarItem(
                            selected = currentTab == tab,
                            onClick = { currentTab = tab },
                            icon = { Icon(tab.icon, contentDescription = label) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (currentTab) {
                    AppTab.SCHEDULES -> SchedulesScreen(
                        state = state,
                        onChangeNow = viewModel::changeToNextNow,
                        onUpdatePeriodic = viewModel::updatePeriodicConfig,
                        onToggleSchedule = viewModel::toggleSchedule,
                        onEditSchedule = { sch ->
                            editingSchedule = sch
                            showScheduleDialog = true
                        },
                        onDeleteSchedule = viewModel::deleteSchedule,
                        onAddScheduleClick = {
                            editingSchedule = null
                            showScheduleDialog = true
                        }
                    )
                    AppTab.LIBRARY -> LibraryScreen(
                        wallpapers = state.wallpapers,
                        onPickLocalPhotos = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onAddOnlineClick = { showAddOnlineDialog = true },
                        onAddQuickPresets = viewModel::addAllQuickPresets,
                        onApplyNow = viewModel::applyWallpaperNow,
                        onUpdateTarget = viewModel::updateWallpaperTarget,
                        onDelete = viewModel::deleteWallpaper
                    )
                    AppTab.SETTINGS -> SettingsScreen(
                        settings = state.settings,
                        history = state.history,
                        updateState = state.updateState,
                        onCheckUpdatesNow = { viewModel.checkForUpdates(manual = true) },
                        onUpdateNotifyOnAppUpdate = viewModel::updateNotifyOnAppUpdate,
                        onUpdateScaleMode = viewModel::updateScaleMode,
                        onUpdateNotify = viewModel::updateNotifyOnChange,
                        onReopenOnboarding = viewModel::reopenOnboarding,
                        onClearHistory = viewModel::clearHistory,
                        onRequestNotificationPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                }
            }
        }

        if (showScheduleDialog) {
            ScheduleEditorDialog(
                initial = editingSchedule,
                wallpapers = state.wallpapers,
                onDismiss = {
                    showScheduleDialog = false
                    editingSchedule = null
                },
                onSave = { schedule ->
                    viewModel.saveSchedule(schedule)
                    showScheduleDialog = false
                    editingSchedule = null
                }
            )
        }

        if (showAddOnlineDialog) {
            AddOnlineDialog(
                onDismiss = { showAddOnlineDialog = false },
                onAddCustom = { title, url, isApi, jsonField, target ->
                    viewModel.addOnlineWallpaper(title, url, isApi, jsonField, target)
                },
                onAddPreset = { preset, target ->
                    viewModel.addPreset(preset, target)
                }
            )
        }

        val updateInfo = state.updateState.availableUpdate
        if (state.updateState.showDialog && updateInfo != null) {
            UpdateDialog(
                info = updateInfo,
                isDownloading = state.updateState.isDownloading,
                downloadProgress = state.updateState.downloadProgress,
                errorMessage = state.updateState.errorMessage,
                needsInstallPermission = state.updateState.needsInstallPermission,
                onUpdateClick = viewModel::startUpdateDownloadAndInstall,
                onOpenPermissionSettings = viewModel::openInstallPermissionSettings,
                onDismiss = viewModel::dismissUpdateDialog
            )
        }

        if (state.isBusy) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    tonalElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text(state.busyText ?: stringResource(R.string.busy_default))
                    }
                }
            }
        }
    }
}
