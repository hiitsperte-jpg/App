package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppContainer
import com.example.data.db.LogEntryEntity
import com.example.data.model.AppSettings
import com.example.data.model.DeviceReport
import com.example.data.model.InstallStepState
import com.example.data.model.LogCategory
import com.example.data.model.LogSeverity
import com.example.data.model.PendingPrivilegedAction
import com.example.data.model.RootDetectionResult
import com.example.data.model.RootPermissionState
import com.example.data.model.RootfsPreset
import com.example.data.model.StagedArtifact
import com.example.data.model.TerminalContext
import com.example.data.model.TerminalLine
import com.example.data.model.TerminalStream
import com.example.engine.DeviceProbeEngine
import com.example.engine.IntegrityReport
import com.example.engine.ScriptGenerator
import com.example.ui.navigation.AppDestination
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

class NativeLinuxViewModel(private val container: AppContainer) : ViewModel() {

    private val _currentDestination = MutableStateFlow(AppDestination.DASHBOARD)
    val currentDestination: StateFlow<AppDestination> = _currentDestination.asStateFlow()

    private val _navBackStack = mutableListOf<AppDestination>()

    val settings: StateFlow<AppSettings> = container.settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val logs: StateFlow<List<LogEntryEntity>> = container.logRepository.logs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _deviceReport = MutableStateFlow<DeviceReport?>(null)
    val deviceReport: StateFlow<DeviceReport?> = _deviceReport.asStateFlow()

    private val _isProbing = MutableStateFlow(false)
    val isProbing: StateFlow<Boolean> = _isProbing.asStateFlow()

    private val _rootState = MutableStateFlow(RootDetectionResult())
    val rootState: StateFlow<RootDetectionResult> = _rootState.asStateFlow()

    private val _installState = MutableStateFlow<InstallStepState>(InstallStepState.Idle)
    val installState: StateFlow<InstallStepState> = _installState.asStateFlow()

    private val _artifacts = MutableStateFlow<List<StagedArtifact>>(emptyList())
    val artifacts: StateFlow<List<StagedArtifact>> = _artifacts.asStateFlow()

    private val _selectedPreset = MutableStateFlow(container.installEngine.presets.first())
    val selectedPreset: StateFlow<RootfsPreset> = _selectedPreset.asStateFlow()

    val rootfsPresets: List<RootfsPreset> = container.installEngine.presets

    private val _integrityReport = MutableStateFlow<IntegrityReport?>(null)
    val integrityReport: StateFlow<IntegrityReport?> = _integrityReport.asStateFlow()

    private val _lastXfceAttemptOutput = MutableStateFlow<String?>(null)
    val lastXfceAttemptOutput: StateFlow<String?> = _lastXfceAttemptOutput.asStateFlow()

    private val _lastRecoveryMessage = MutableStateFlow<String?>(null)
    val lastRecoveryMessage: StateFlow<String?> = _lastRecoveryMessage.asStateFlow()

    private val _pendingAction = MutableStateFlow<PendingPrivilegedAction?>(null)
    val pendingAction: StateFlow<PendingPrivilegedAction?> = _pendingAction.asStateFlow()

    private val _scriptPreview = MutableStateFlow<Pair<String, String>?>(null)
    val scriptPreview: StateFlow<Pair<String, String>?> = _scriptPreview.asStateFlow()

    private val _terminalContext = MutableStateFlow(TerminalContext.ANDROID_SH)
    val terminalContext: StateFlow<TerminalContext> = _terminalContext.asStateFlow()

    private val _isTerminalBusy = MutableStateFlow(false)
    val isTerminalBusy: StateFlow<Boolean> = _isTerminalBusy.asStateFlow()

    private val lineIdGen = AtomicLong(1L)
    private val _terminalLines = MutableStateFlow(
        listOf(
            TerminalLine(
                id = lineIdGen.getAndIncrement(),
                text = "NativeLinux Shell Ready — real process execution via /system/bin/sh.",
                stream = TerminalStream.SYSTEM,
                timestampMs = System.currentTimeMillis()
            ),
            TerminalLine(
                id = lineIdGen.getAndIncrement(),
                text = "Mode: unprivileged Android sandbox. Root SH & Debian Chroot require explicit KernelSU/su approval.",
                stream = TerminalStream.SYSTEM,
                timestampMs = System.currentTimeMillis()
            )
        )
    )
    val terminalLines: StateFlow<List<TerminalLine>> = _terminalLines.asStateFlow()

    private val _commandHistory = MutableStateFlow<List<String>>(emptyList())
    val commandHistory: StateFlow<List<String>> = _commandHistory.asStateFlow()

    private var activeInstallJob: Job? = null

    init {
        viewModelScope.launch {
            val initialSettings = container.settingsRepository.settings.first()
            runPassiveRootAndProbe(initialSettings.chrootTargetPath)
            refreshArtifacts()
            _integrityReport.value = container.recoveryEngine.verifyLocalIntegrity()
        }
    }

    fun navigateTo(destination: AppDestination) {
        if (destination == _currentDestination.value) return
        if (destination == AppDestination.DASHBOARD) {
            _navBackStack.clear()
        } else {
            _navBackStack.add(_currentDestination.value)
        }
        _currentDestination.value = destination
    }

    fun navigateBack(): Boolean {
        return if (_navBackStack.isNotEmpty()) {
            _currentDestination.value = _navBackStack.removeAt(_navBackStack.lastIndex)
            true
        } else if (_currentDestination.value != AppDestination.DASHBOARD) {
            _currentDestination.value = AppDestination.DASHBOARD
            true
        } else {
            false
        }
    }

    fun refreshProbe() {
        viewModelScope.launch {
            runPassiveRootAndProbe(settings.value.chrootTargetPath)
            refreshArtifacts()
            _integrityReport.value = container.recoveryEngine.verifyLocalIntegrity()
        }
    }

    private suspend fun runPassiveRootAndProbe(chrootTargetPath: String) {
        _isProbing.value = true
        try {
            val passiveRoot = container.rootManager.detectPassive(_rootState.value)
            _rootState.value = passiveRoot
            val report = container.probeEngine.runFullProbe(chrootTargetPath, passiveRoot)
            _deviceReport.value = report
            container.logRepository.log(
                category = LogCategory.PROBE,
                severity = LogSeverity.INFO,
                title = "Device probe completed",
                message = "Model=${report.model}, ABI=${report.supportedAbis.joinToString()}, Kernel=${report.kernelRelease}, SELinux=${report.seLinuxStatus}, Mode=${report.primaryMode.shortLabel}, Free=${DeviceProbeEngine.formatBytes(report.storage.dataAvailableBytes)}"
            )
        } catch (ex: Exception) {
            container.logRepository.log(
                category = LogCategory.PROBE,
                severity = LogSeverity.ERROR,
                title = "Device probe failed",
                message = ex.message ?: "Unexpected error during probe"
            )
        } finally {
            _isProbing.value = false
        }
    }

    fun requestRootAccessWithConfirmation() {
        val preview = "su -c \"id; su -v 2>/dev/null || true\""
        val action = PendingPrivilegedAction(
            title = "Request Root Permission",
            description = "NativeLinux will invoke your legitimate root manager (e.g. KernelSU Next / Magisk) to verify UID 0 access. No partitions or system files are touched.",
            commandPreview = preview,
            onConfirm = { performRootRequest() }
        )
        if (settings.value.confirmEveryRootCommand) {
            _pendingAction.value = action
        } else {
            performRootRequest()
        }
    }

    private fun performRootRequest() {
        viewModelScope.launch {
            _rootState.value = _rootState.value.copy(permissionState = RootPermissionState.CHECKING)
            container.logRepository.log(
                category = LogCategory.ROOT,
                severity = LogSeverity.INFO,
                title = "Requesting root permission",
                message = "Invoking su prompt with timeout=${settings.value.rootTimeoutSeconds}s"
            )
            val result = container.rootManager.requestRootPermission(settings.value.rootTimeoutSeconds)
            _rootState.value = result
            val severity = if (result.isGranted) LogSeverity.OK else LogSeverity.WARN
            container.logRepository.log(
                category = LogCategory.ROOT,
                severity = severity,
                title = "Root status: ${result.permissionState.name}",
                message = result.uidOutput ?: result.lastError ?: result.rootMethodLabel
            )
            val report = container.probeEngine.runFullProbe(settings.value.chrootTargetPath, result)
            _deviceReport.value = report
        }
    }

    fun selectPreset(preset: RootfsPreset) {
        _selectedPreset.value = preset
    }

    fun startDownloadAndVerify(url: String, expectedSha256: String) {
        if (activeInstallJob?.isActive == true) return
        activeInstallJob = viewModelScope.launch {
            container.logRepository.log(
                category = LogCategory.INSTALL,
                severity = LogSeverity.INFO,
                title = "Starting rootfs download",
                message = "URL: $url"
            )
            val (artifact, state) = container.installEngine.downloadAndVerify(
                url = url,
                expectedSha256 = expectedSha256,
                onState = { _installState.value = it }
            )
            if (artifact != null) {
                container.installEngine.writeRecoveryScriptBundle(artifact.absolutePath, settings.value)
                refreshArtifacts()
                container.logRepository.log(
                    category = LogCategory.CHECKSUM,
                    severity = if (artifact.checksumMatched == false) LogSeverity.ERROR else LogSeverity.OK,
                    title = "SHA-256 computed for ${artifact.fileName}",
                    message = "SHA256=${artifact.sha256} Matched=${artifact.checksumMatched ?: "manual check required"}"
                )
            }
            if (state is InstallStepState.Failed) {
                container.logRepository.log(
                    category = LogCategory.INSTALL,
                    severity = LogSeverity.ERROR,
                    title = "Install step failed: ${state.stage}",
                    message = state.reason
                )
            }
        }
    }

    fun importLocalArchive(uri: Uri, expectedSha256: String) {
        if (activeInstallJob?.isActive == true) return
        activeInstallJob = viewModelScope.launch {
            val (artifact, state) = container.installEngine.importLocalTarball(
                uri = uri,
                expectedSha256 = expectedSha256,
                onState = { _installState.value = it }
            )
            if (artifact != null) {
                container.installEngine.writeRecoveryScriptBundle(artifact.absolutePath, settings.value)
                refreshArtifacts()
                container.logRepository.log(
                    category = LogCategory.INSTALL,
                    severity = if (artifact.checksumMatched == false) LogSeverity.ERROR else LogSeverity.OK,
                    title = "Local archive imported: ${artifact.fileName}",
                    message = "Size=${DeviceProbeEngine.formatBytes(artifact.sizeBytes)} SHA256=${artifact.sha256}"
                )
            }
            if (state is InstallStepState.Failed) {
                container.logRepository.log(
                    category = LogCategory.CHECKSUM,
                    severity = LogSeverity.ERROR,
                    title = "Import failed: ${state.stage}",
                    message = state.reason
                )
            }
        }
    }

    fun cancelInstallJob() {
        activeInstallJob?.cancel()
        _installState.value = InstallStepState.Cancelled
        viewModelScope.launch {
            container.logRepository.log(
                category = LogCategory.INSTALL,
                severity = LogSeverity.WARN,
                title = "Operation cancelled",
                message = "User cancelled active download/import."
            )
        }
    }

    fun refreshArtifacts() {
        viewModelScope.launch {
            _artifacts.value = container.installEngine.computeExistingArtifacts()
            _deviceReport.value = _deviceReport.value?.copy(
                storage = container.probeEngine.probeStorage(settings.value.chrootTargetPath)
            )
        }
    }

    fun generateScriptsOnly() {
        viewModelScope.launch {
            val latestArtifact = _artifacts.value.firstOrNull()?.absolutePath
                ?: "${container.installEngine.downloadsDir.absolutePath}/debian-arm64-rootfs.tar.xz"
            val files = container.installEngine.writeRecoveryScriptBundle(latestArtifact, settings.value)
            container.logRepository.log(
                category = LogCategory.CHROOT,
                severity = LogSeverity.OK,
                title = "Generated ${files.size} shell scripts",
                message = "Saved to ${container.installEngine.stagingDir.absolutePath}"
            )
            _installState.value = InstallStepState.Completed(
                summary = "Generated ${files.size} auditable shell scripts inside app staging directory.",
                sha256 = null,
                artifactPath = container.installEngine.stagingDir.absolutePath
            )
            refreshProbe()
        }
    }

    fun previewScript(title: String, script: String) {
        _scriptPreview.value = title to script
    }

    fun dismissScriptPreview() {
        _scriptPreview.value = null
    }

    fun dismissPendingAction() {
        _pendingAction.value = null
    }

    fun executeScriptWithRootConfirmation(
        title: String,
        description: String,
        script: String,
        category: LogCategory,
        onResult: ((String) -> Unit)? = null
    ) {
        if (!_rootState.value.isGranted) {
            val msg = "Root permission is not granted. Go to Dashboard or Compatibility and request legitimate root access via KernelSU / su first."
            onResult?.invoke(msg)
            viewModelScope.launch {
                container.logRepository.log(category, LogSeverity.WARN, "$title blocked", msg)
            }
            return
        }
        val action = PendingPrivilegedAction(
            title = title,
            description = description,
            commandPreview = script,
            onConfirm = {
                viewModelScope.launch {
                    val res = container.rootManager.executeRootCommand(
                        command = script,
                        timeoutSeconds = settings.value.rootTimeoutSeconds.coerceAtLeast(60),
                        preferredSuPath = _rootState.value.suBinaryPaths.firstOrNull()
                    )
                    val combined = buildString {
                        appendLine("Exit code: ${res.exitCode}${if (res.timedOut) " (timed out)" else ""}")
                        if (res.stdout.isNotBlank()) appendLine(res.stdout)
                        if (res.stderr.isNotBlank()) appendLine("STDERR:\n${res.stderr}")
                    }.trim()
                    onResult?.invoke(combined)
                    container.logRepository.log(
                        category = category,
                        severity = if (res.exitCode == 0) LogSeverity.OK else LogSeverity.ERROR,
                        title = "$title (exit ${res.exitCode})",
                        message = combined.take(2000)
                    )
                    refreshProbe()
                }
            }
        )
        if (settings.value.confirmEveryRootCommand) {
            _pendingAction.value = action
        } else {
            action.onConfirm()
        }
    }

    fun attemptXfceLaunch() {
        val script = ScriptGenerator.startXfceSessionScript(settings.value)
        executeScriptWithRootConfirmation(
            title = "Launch Genuine XFCE Session",
            description = "Checks for a real DRM/KMS, framebuffer, or local native X11 socket (no VNC) and attempts startxfce4 inside the Debian chroot.",
            script = script,
            category = LogCategory.XFCE,
            onResult = { _lastXfceAttemptOutput.value = it }
        )
    }

    fun runMountChroot() {
        val script = ScriptGenerator.mountChrootScript(settings.value)
        executeScriptWithRootConfirmation(
            title = "Mount Debian Chroot",
            description = "Bind-mounts /dev, devpts, /proc, /sys, and tmpfs into ${settings.value.chrootTargetPath}. Android kernel remains active.",
            script = script,
            category = LogCategory.CHROOT,
            onResult = { _lastRecoveryMessage.value = it }
        )
    }

    fun runStageRootfs(artifactPath: String) {
        val script = ScriptGenerator.prepareRootfsScript(artifactPath, settings.value)
        executeScriptWithRootConfirmation(
            title = "Stage Debian ARM64 Rootfs",
            description = "Extracts the selected archive into ${settings.value.chrootTargetPath} using numeric owners.",
            script = script,
            category = LogCategory.INSTALL,
            onResult = { output ->
                if (output.startsWith("Exit code: 0")) {
                    _installState.value = InstallStepState.Completed(
                        summary = "Rootfs extracted to ${settings.value.chrootTargetPath}.",
                        sha256 = null,
                        artifactPath = settings.value.chrootTargetPath
                    )
                } else {
                    _installState.value = InstallStepState.Failed("Rootfs Extraction", output)
                }
            }
        )
    }

    fun runAptXfceInstall() {
        val script = ScriptGenerator.configureAptAndXfceScript(settings.value)
        executeScriptWithRootConfirmation(
            title = "Configure APT & Install XFCE",
            description = "Writes Debian ${settings.value.debianRelease} sources.list inside the chroot and installs xfce4, thunar, xfce4-terminal, and lightdm.",
            script = script,
            category = LogCategory.INSTALL,
            onResult = { _lastXfceAttemptOutput.value = it }
        )
    }

    fun runSafeUnmountRecovery() {
        val script = ScriptGenerator.unmountRecoveryScript(settings.value)
        executeScriptWithRootConfirmation(
            title = "Stop Processes & Unmount Chroot",
            description = "Terminates processes anchored inside ${settings.value.chrootTargetPath} and safely unmounts dev/pts, dev, proc, sys, and tmp.",
            script = script,
            category = LogCategory.RECOVERY,
            onResult = { _lastRecoveryMessage.value = it }
        )
    }

    fun runRemoveRootInstallation() {
        val script = ScriptGenerator.removeInstallationScript(settings.value)
        executeScriptWithRootConfirmation(
            title = "Remove Root Chroot Installation",
            description = "Deletes ${settings.value.chrootTargetPath} ONLY if completely unmounted. Android partitions and user data remain untouched.",
            script = script,
            category = LogCategory.RECOVERY,
            onResult = { _lastRecoveryMessage.value = it }
        )
    }

    fun clearLocalAppCache() {
        viewModelScope.launch {
            val freed = container.installEngine.clearDownloadsAndStaging()
            _lastRecoveryMessage.value = "Cleared app-private downloads & scripts cache (${DeviceProbeEngine.formatBytes(freed)} freed)."
            container.logRepository.log(
                category = LogCategory.RECOVERY,
                severity = LogSeverity.OK,
                title = "Cleared local staging cache",
                message = "Freed ${DeviceProbeEngine.formatBytes(freed)} inside app-private storage."
            )
            refreshProbe()
        }
    }

    // Terminal actions
    fun setTerminalContext(context: TerminalContext) {
        _terminalContext.value = context
        appendTerminalLine(
            "Switched shell context → ${context.label}",
            TerminalStream.SYSTEM
        )
    }

    fun runTerminalCommand(rawCommand: String) {
        val cmd = rawCommand.trim()
        if (cmd.isEmpty() || _isTerminalBusy.value) return
        val ctx = _terminalContext.value
        _commandHistory.value = (listOf(cmd) + _commandHistory.value.filter { it != cmd }).take(25)

        if (ctx != TerminalContext.ANDROID_SH) {
            if (!_rootState.value.isGranted) {
                appendTerminalLine("${ctx.promptPrefix} $cmd", TerminalStream.COMMAND)
                appendTerminalLine(
                    "BLOCKED: ${ctx.label} requires legitimate root access granted via KernelSU / su.",
                    TerminalStream.STDERR
                )
                return
            }
            if (settings.value.confirmEveryRootCommand) {
                _pendingAction.value = PendingPrivilegedAction(
                    title = "Execute in ${ctx.label}",
                    description = "You are about to run a privileged command through su.",
                    commandPreview = cmd,
                    onConfirm = { dispatchTerminalCommand(ctx, cmd) }
                )
                return
            }
        }
        dispatchTerminalCommand(ctx, cmd)
    }

    private fun dispatchTerminalCommand(ctx: TerminalContext, cmd: String) {
        viewModelScope.launch {
            _isTerminalBusy.value = true
            appendTerminalLine("${ctx.promptPrefix} $cmd", TerminalStream.COMMAND)
            val result = when (ctx) {
                TerminalContext.ANDROID_SH ->
                    container.terminalEngine.executeUnprivileged(cmd, settings.value.rootTimeoutSeconds)
                TerminalContext.ROOT_SH ->
                    container.terminalEngine.executeRoot(
                        cmd,
                        settings.value.rootTimeoutSeconds,
                        _rootState.value.suBinaryPaths.firstOrNull()
                    )
                TerminalContext.DEBIAN_CHROOT ->
                    container.terminalEngine.executeChroot(
                        settings.value.chrootTargetPath,
                        cmd,
                        settings.value.rootTimeoutSeconds,
                        _rootState.value.suBinaryPaths.firstOrNull()
                    )
            }
            if (result.stdout.isNotBlank()) {
                appendTerminalLine(result.stdout, TerminalStream.STDOUT)
            }
            if (result.stderr.isNotBlank()) {
                appendTerminalLine(result.stderr, TerminalStream.STDERR)
            }
            if (result.exitCode != 0 || (result.stdout.isBlank() && result.stderr.isBlank())) {
                appendTerminalLine("[exit ${result.exitCode}${if (result.timedOut) " timeout" else ""}]", TerminalStream.SYSTEM)
            }
            container.logRepository.log(
                category = LogCategory.TERMINAL,
                severity = if (result.exitCode == 0) LogSeverity.INFO else LogSeverity.WARN,
                title = "${ctx.label}: ${cmd.take(60)}",
                message = "exit=${result.exitCode}\n${result.stdout.take(400)}${if (result.stderr.isNotBlank()) "\nERR: ${result.stderr.take(300)}" else ""}"
            )
            _isTerminalBusy.value = false
        }
    }

    fun clearTerminal() {
        _terminalLines.value = listOf(
            TerminalLine(
                id = lineIdGen.getAndIncrement(),
                text = "Terminal buffer cleared. Active context: ${_terminalContext.value.label}",
                stream = TerminalStream.SYSTEM,
                timestampMs = System.currentTimeMillis()
            )
        )
    }

    private fun appendTerminalLine(text: String, stream: TerminalStream) {
        val updated = _terminalLines.value + TerminalLine(
            id = lineIdGen.getAndIncrement(),
            text = text,
            stream = stream,
            timestampMs = System.currentTimeMillis()
        )
        _terminalLines.value = updated.takeLast(300)
    }

    // Logs
    fun clearLogs() {
        viewModelScope.launch {
            container.logRepository.clearAll()
        }
    }

    // Settings
    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            container.settingsRepository.update(transform)
            container.logRepository.log(
                category = LogCategory.SETTINGS,
                severity = LogSeverity.INFO,
                title = "Settings updated",
                message = "Configuration persisted to local DataStore."
            )
        }
    }

    fun resetSettings() {
        viewModelScope.launch {
            container.settingsRepository.resetDefaults()
            container.logRepository.log(
                category = LogCategory.SETTINGS,
                severity = LogSeverity.INFO,
                title = "Settings reset to defaults",
                message = "Restored default Debian mirror, release, and safety guards."
            )
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return NativeLinuxViewModel(container) as T
                }
            }
    }
}
