package com.example

import android.app.Activity
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.engine.DeviceSecurityAuditor
import com.example.model.PreSaleSettingsAction
import com.example.ui.WipeViewModel
import com.example.ui.screens.HistorySettingsScreen
import com.example.ui.screens.PreSaleGuideScreen
import com.example.ui.screens.WipeConsoleScreen
import com.example.ui.theme.SpaceWiperTheme

private enum class AppTab {
    CONSOLE,
    PRE_SALE,
    HISTORY_SETTINGS,
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SpaceWiperApp()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpaceWiperApp(
    viewModel: WipeViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var currentTab by rememberSaveable { mutableStateOf(AppTab.CONSOLE) }
    val snackbarHostState = remember { SnackbarHostState() }

    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Auto-refresh storage & security diagnostics whenever returning to the app (e.g., from System Settings)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSecurityAudit(showToast = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Sync system bar icon contrast with theme
    DisposableEffect(uiState.darkTheme, view) {
        val window = (context as? Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !uiState.darkTheme
            controller.isAppearanceLightNavigationBars = !uiState.darkTheme
        }
        onDispose {}
    }

    // Keep screen awake while actively wiping if enabled
    val shouldKeepScreenOn = uiState.telemetry.phase.isActive && uiState.config.keepScreenOn
    DisposableEffect(shouldKeepScreenOn) {
        val window = (context as? Activity)?.window
        if (shouldKeepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Show snackbar notifications
    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    // Back from secondary tabs returns to Console
    BackHandler(enabled = currentTab != AppTab.CONSOLE) {
        currentTab = AppTab.CONSOLE
    }

    SpaceWiperTheme(darkTheme = uiState.darkTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    text = stringResource(R.string.app_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = viewModel::toggleDarkTheme,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("toggle_theme_button"),
                            ) {
                                Icon(
                                    imageVector = if (uiState.darkTheme) {
                                        Icons.Outlined.LightMode
                                    } else {
                                        Icons.Outlined.DarkMode
                                    },
                                    contentDescription = stringResource(R.string.action_toggle_theme),
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground,
                        ),
                    )
                },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            NavigationBarItem(
                                selected = currentTab == AppTab.CONSOLE,
                                onClick = { currentTab = AppTab.CONSOLE },
                                icon = {
                                    Icon(
                                        imageVector = if (currentTab == AppTab.CONSOLE) {
                                            Icons.Rounded.Speed
                                        } else {
                                            Icons.Outlined.Speed
                                        },
                                        contentDescription = stringResource(R.string.nav_console),
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_console)) },
                                modifier = Modifier.testTag("nav_tab_console"),
                            )
                            NavigationBarItem(
                                selected = currentTab == AppTab.PRE_SALE,
                                onClick = { currentTab = AppTab.PRE_SALE },
                                icon = {
                                    Icon(
                                        imageVector = if (currentTab == AppTab.PRE_SALE) {
                                            Icons.Rounded.Shield
                                        } else {
                                            Icons.Outlined.Shield
                                        },
                                        contentDescription = stringResource(R.string.nav_presale),
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_presale)) },
                                modifier = Modifier.testTag("nav_tab_presale"),
                            )
                            NavigationBarItem(
                                selected = currentTab == AppTab.HISTORY_SETTINGS,
                                onClick = { currentTab = AppTab.HISTORY_SETTINGS },
                                icon = {
                                    Icon(
                                        imageVector = if (currentTab == AppTab.HISTORY_SETTINGS) {
                                            Icons.Rounded.History
                                        } else {
                                            Icons.Outlined.History
                                        },
                                        contentDescription = stringResource(R.string.nav_history),
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_history)) },
                                modifier = Modifier.testTag("nav_tab_history"),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useNavRail) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            NavigationRailItem(
                                selected = currentTab == AppTab.CONSOLE,
                                onClick = { currentTab = AppTab.CONSOLE },
                                icon = {
                                    Icon(
                                        imageVector = if (currentTab == AppTab.CONSOLE) {
                                            Icons.Rounded.Speed
                                        } else {
                                            Icons.Outlined.Speed
                                        },
                                        contentDescription = stringResource(R.string.nav_console),
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_console)) },
                                modifier = Modifier.testTag("nav_rail_console"),
                            )
                            NavigationRailItem(
                                selected = currentTab == AppTab.PRE_SALE,
                                onClick = { currentTab = AppTab.PRE_SALE },
                                icon = {
                                    Icon(
                                        imageVector = if (currentTab == AppTab.PRE_SALE) {
                                            Icons.Rounded.Shield
                                        } else {
                                            Icons.Outlined.Shield
                                        },
                                        contentDescription = stringResource(R.string.nav_presale),
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_presale)) },
                                modifier = Modifier.testTag("nav_rail_presale"),
                            )
                            NavigationRailItem(
                                selected = currentTab == AppTab.HISTORY_SETTINGS,
                                onClick = { currentTab = AppTab.HISTORY_SETTINGS },
                                icon = {
                                    Icon(
                                        imageVector = if (currentTab == AppTab.HISTORY_SETTINGS) {
                                            Icons.Rounded.History
                                        } else {
                                            Icons.Outlined.History
                                        },
                                        contentDescription = stringResource(R.string.nav_history),
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_history)) },
                                modifier = Modifier.testTag("nav_rail_history"),
                            )
                        }
                    }

                    when (currentTab) {
                        AppTab.CONSOLE -> {
                            WipeConsoleScreen(
                                uiState = uiState,
                                onRefreshStorage = viewModel::refreshStorage,
                                onSelectPassPreset = viewModel::updatePassPreset,
                                onAdjustCustomPasses = viewModel::adjustCustomPasses,
                                onSelectPattern = viewModel::updatePattern,
                                onSelectScope = viewModel::updateScope,
                                onRequestStart = viewModel::requestStartWipe,
                                onConfirmStart = viewModel::confirmAndStartWipe,
                                onDismissConfirm = viewModel::dismissConfirmDialog,
                                onTogglePauseResume = viewModel::togglePauseResume,
                                onStopWipe = viewModel::stopWipe,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        AppTab.PRE_SALE -> {
                            PreSaleGuideScreen(
                                uiState = uiState,
                                onRefreshAudit = { viewModel.refreshSecurityAudit(showToast = true) },
                                onToggleChecklistItem = viewModel::togglePreSaleChecklistItem,
                                onResetChecklist = viewModel::resetPreSaleChecklist,
                                onOpenSettingsAction = { action ->
                                    if (action == PreSaleSettingsAction.GO_WIPE_CONSOLE) {
                                        if (viewModel.applyPreSaleRecommendedPreset()) {
                                            currentTab = AppTab.CONSOLE
                                        }
                                    } else {
                                        val opened = DeviceSecurityAuditor.openSystemSettings(context, action)
                                        if (!opened) {
                                            viewModel.showMessage("未能直接跳转系统设置，请手动进入手机“设置”操作")
                                        }
                                    }
                                },
                                onApplyRecommendedPresetAndGo = {
                                    if (viewModel.applyPreSaleRecommendedPreset()) {
                                        currentTab = AppTab.CONSOLE
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }

                        AppTab.HISTORY_SETTINGS -> {
                            HistorySettingsScreen(
                                uiState = uiState,
                                onUpdateSafetyReserveMb = viewModel::updateSafetyReserveMb,
                                onUpdateForceFsync = viewModel::updateForceFsync,
                                onUpdateKeepScreenOn = viewModel::updateKeepScreenOn,
                                onCleanResidual = viewModel::cleanResidualManually,
                                onClearHistory = viewModel::clearHistory,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}
