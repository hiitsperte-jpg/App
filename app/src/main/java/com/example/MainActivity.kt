package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.ConfirmPrivilegedActionDialog
import com.example.ui.components.ScriptPreviewDialog
import com.example.ui.navigation.AppDestination
import com.example.ui.navigation.NativeLinuxScaffold
import com.example.ui.screens.CompatibilityScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DriversAndBootScreen
import com.example.ui.screens.InstallDebianScreen
import com.example.ui.screens.LogsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StorageScreen
import com.example.ui.screens.TerminalScreen
import com.example.ui.screens.XfceDesktopScreen
import com.example.ui.theme.NativeLinuxTheme
import com.example.ui.viewmodel.NativeLinuxViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        val container = (application as NativeLinuxApp).container
        setContent {
            NativeLinuxTheme {
                val vm: NativeLinuxViewModel = viewModel(
                    factory = NativeLinuxViewModel.factory(container)
                )
                NativeLinuxRootHost(viewModel = vm)
            }
        }
    }
}

@Composable
private fun NativeLinuxRootHost(viewModel: NativeLinuxViewModel) {
    val destination by viewModel.currentDestination.collectAsStateWithLifecycle()
    val report by viewModel.deviceReport.collectAsStateWithLifecycle()
    val isProbing by viewModel.isProbing.collectAsStateWithLifecycle()
    val rootState by viewModel.rootState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val installState by viewModel.installState.collectAsStateWithLifecycle()
    val artifacts by viewModel.artifacts.collectAsStateWithLifecycle()
    val selectedPreset by viewModel.selectedPreset.collectAsStateWithLifecycle()
    val driverReport by viewModel.driverReport.collectAsStateWithLifecycle()
    val namespaceConfig by viewModel.namespaceConfig.collectAsStateWithLifecycle()
    val bootState by viewModel.bootState.collectAsStateWithLifecycle()
    val integrity by viewModel.integrityReport.collectAsStateWithLifecycle()
    val lastXfceOutput by viewModel.lastXfceAttemptOutput.collectAsStateWithLifecycle()
    val lastRecoveryMessage by viewModel.lastRecoveryMessage.collectAsStateWithLifecycle()
    val pendingAction by viewModel.pendingAction.collectAsStateWithLifecycle()
    val scriptPreview by viewModel.scriptPreview.collectAsStateWithLifecycle()
    val terminalContext by viewModel.terminalContext.collectAsStateWithLifecycle()
    val terminalLines by viewModel.terminalLines.collectAsStateWithLifecycle()
    val terminalHistory by viewModel.commandHistory.collectAsStateWithLifecycle()
    val isTerminalBusy by viewModel.isTerminalBusy.collectAsStateWithLifecycle()

    NativeLinuxScaffold(
        currentDestination = destination,
        onNavigate = viewModel::navigateTo,
        onNavigateBack = viewModel::navigateBack,
        isProbing = isProbing,
        rootState = rootState,
        onRefreshProbe = viewModel::refreshProbe
    ) {
        Crossfade(targetState = destination, label = "screen_crossfade") { screen ->
            when (screen) {
                AppDestination.DASHBOARD -> DashboardScreen(
                    report = report,
                    rootState = rootState,
                    bootState = bootState,
                    artifacts = artifacts,
                    onBootLinux = viewModel::bootLinuxWithNamespaces,
                    onStopLinux = viewModel::stopLinuxNamespace,
                    onRequestRoot = viewModel::requestRootAccessWithConfirmation,
                    onNavigate = viewModel::navigateTo
                )
                AppDestination.DRIVERS -> DriversAndBootScreen(
                    settings = settings,
                    rootState = rootState,
                    driverReport = driverReport,
                    namespaceConfig = namespaceConfig,
                    bootState = bootState,
                    driverGroups = viewModel.driverPackageGroups,
                    onUpdateNamespaceConfig = viewModel::updateNamespaceConfig,
                    onBootLinux = viewModel::bootLinuxWithNamespaces,
                    onStopLinux = viewModel::stopLinuxNamespace,
                    onRequestRoot = viewModel::requestRootAccessWithConfirmation,
                    onInstallDriverGroup = viewModel::installDriverPackageGroup,
                    onPreviewScript = viewModel::previewScript,
                    onNavigate = viewModel::navigateTo
                )
                AppDestination.COMPATIBILITY -> CompatibilityScreen(
                    report = report,
                    rootState = rootState,
                    isProbing = isProbing,
                    onRefreshProbe = viewModel::refreshProbe,
                    onRequestRoot = viewModel::requestRootAccessWithConfirmation
                )
                AppDestination.INSTALL -> InstallDebianScreen(
                    settings = settings,
                    report = report,
                    rootState = rootState,
                    presets = viewModel.rootfsPresets,
                    selectedPreset = selectedPreset,
                    installState = installState,
                    artifacts = artifacts,
                    onSelectPreset = viewModel::selectPreset,
                    onStartDownload = viewModel::startDownloadAndVerify,
                    onImportLocalUri = viewModel::importLocalArchive,
                    onCancelInstall = viewModel::cancelInstallJob,
                    onGenerateScripts = viewModel::generateScriptsOnly,
                    onPreviewScript = viewModel::previewScript,
                    onRunStageRootfs = viewModel::runStageRootfs,
                    onRunMountChroot = viewModel::runMountChroot,
                    onRunAptXfce = viewModel::runAptXfceInstall
                )
                AppDestination.XFCE -> XfceDesktopScreen(
                    settings = settings,
                    report = report,
                    rootState = rootState,
                    lastAttemptOutput = lastXfceOutput,
                    onAttemptLaunch = viewModel::attemptXfceLaunch,
                    onInstallXfcePackages = viewModel::runAptXfceInstall,
                    onPreviewScript = viewModel::previewScript
                )
                AppDestination.TERMINAL -> TerminalScreen(
                    context = terminalContext,
                    rootState = rootState,
                    lines = terminalLines,
                    history = terminalHistory,
                    isBusy = isTerminalBusy,
                    onSelectContext = viewModel::setTerminalContext,
                    onExecuteCommand = viewModel::runTerminalCommand,
                    onClear = viewModel::clearTerminal
                )
                AppDestination.STORAGE -> StorageScreen(
                    settings = settings,
                    report = report,
                    integrity = integrity,
                    lastRecoveryMessage = lastRecoveryMessage,
                    onSafeUnmount = viewModel::runSafeUnmountRecovery,
                    onClearLocalCache = viewModel::clearLocalAppCache,
                    onRemoveRootInstall = viewModel::runRemoveRootInstallation,
                    onPreviewScript = viewModel::previewScript
                )
                AppDestination.LOGS -> LogsScreen(
                    logs = logs,
                    onClearLogs = viewModel::clearLogs
                )
                AppDestination.SETTINGS -> SettingsScreen(
                    settings = settings,
                    onUpdateSettings = viewModel::updateSettings,
                    onResetSettings = viewModel::resetSettings
                )
            }
        }
    }

    pendingAction?.let { action ->
        ConfirmPrivilegedActionDialog(
            action = action,
            onDismiss = viewModel::dismissPendingAction
        )
    }

    scriptPreview?.let { (title, script) ->
        ScriptPreviewDialog(
            title = title,
            script = script,
            onDismiss = viewModel::dismissScriptPreview
        )
    }
}
