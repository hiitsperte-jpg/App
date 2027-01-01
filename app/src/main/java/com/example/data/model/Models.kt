package com.example.data.model

enum class CheckStatus {
    SUPPORTED,
    PARTIAL,
    UNSUPPORTED,
    BLOCKED,
    UNKNOWN
}

enum class CheckCategory(val label: String) {
    ROOT("Root & Privilege"),
    KERNEL("Kernel & Boot"),
    NAMESPACES("Namespaces & Caps"),
    FILESYSTEM("Filesystems"),
    DISPLAY("Display & GPU"),
    HARDWARE("Hardware & Storage")
}

data class CompatibilityCheck(
    val id: String,
    val category: CheckCategory,
    val title: String,
    val actualValue: String,
    val status: CheckStatus,
    val detail: String,
    val source: String
)

enum class ExecutionMode(val title: String, val shortLabel: String) {
    SEPARATE_KERNEL("Separate Linux Kernel Boot", "Native Kernel"),
    CHROOT_ANDROID_KERNEL("Chroot Linux (Android Kernel)", "Chroot (Shared Kernel)"),
    UNPRIVILEGED_BLOCKED("Blocked — Root Required", "Unprivileged / Blocked")
}

data class ExecutionModeAssessment(
    val mode: ExecutionMode,
    val available: Boolean,
    val summary: String,
    val blockers: List<String>
)

data class RootDetectionResult(
    val suBinaryPaths: List<String> = emptyList(),
    val kernelSuIndicators: List<String> = emptyList(),
    val magiskIndicators: List<String> = emptyList(),
    val permissionState: RootPermissionState = RootPermissionState.NOT_REQUESTED,
    val uidOutput: String? = null,
    val suVersion: String? = null,
    val rootMethodLabel: String = "None detected",
    val lastCheckedAt: Long = 0L,
    val lastError: String? = null
) {
    val hasCandidateRoot: Boolean
        get() = suBinaryPaths.isNotEmpty() || kernelSuIndicators.isNotEmpty() || magiskIndicators.isNotEmpty()

    val isGranted: Boolean
        get() = permissionState == RootPermissionState.GRANTED
}

enum class RootPermissionState {
    NOT_REQUESTED,
    CHECKING,
    GRANTED,
    DENIED,
    NOT_FOUND,
    ERROR
}

data class DisplayProbe(
    val widthPx: Int,
    val heightPx: Int,
    val densityDpi: Int,
    val refreshRateHz: Float,
    val drmNodes: List<String>,
    val fbNodes: List<String>,
    val gpuNodes: List<String>,
    val x11Sockets: List<String>,
    val waylandSockets: List<String>,
    val nativeDisplayHandoffExplanation: String
)

data class StorageBreakdown(
    val dataTotalBytes: Long,
    val dataAvailableBytes: Long,
    val appFilesBytes: Long,
    val downloadCacheBytes: Long,
    val logDbBytes: Long,
    val chrootTargetPath: String,
    val chrootDirExists: Boolean,
    val chrootSizeBytes: Long?, // Null when unreadable without root
    val stagingPath: String,
    val stagingFileCount: Int,
    val isSufficientForDebianXfce: Boolean
)

data class MountEntry(
    val device: String,
    val mountPoint: String,
    val fsType: String,
    val options: String,
    val isLinuxChrootRelated: Boolean
)

data class DeviceReport(
    val manufacturer: String,
    val model: String,
    val deviceCode: String,
    val board: String,
    val hardware: String,
    val androidVersion: String,
    val sdkInt: Int,
    val supportedAbis: List<String>,
    val kernelVersionRaw: String,
    val kernelRelease: String,
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val seLinuxStatus: String,
    val seLinuxReadable: Boolean,
    val bootloaderLockStatus: String,
    val verifiedBootState: String,
    val vbmetaState: String,
    val capEff: String?,
    val seccomp: String?,
    val noNewPrivs: String?,
    val supportedFilesystems: List<String>,
    val availableNamespaces: List<String>,
    val kernelConfigReadable: Boolean,
    val kernelConfigHighlights: Map<String, String>,
    val checks: List<CompatibilityCheck>,
    val assessments: List<ExecutionModeAssessment>,
    val displayProbe: DisplayProbe,
    val storage: StorageBreakdown,
    val activeMounts: List<MountEntry>,
    val scannedAt: Long
) {
    val isArm64: Boolean
        get() = supportedAbis.any { it.contains("arm64", ignoreCase = true) || it.contains("aarch64", ignoreCase = true) }

    val primaryMode: ExecutionMode
        get() = assessments.firstOrNull { it.available }?.mode ?: ExecutionMode.UNPRIVILEGED_BLOCKED

    val isTargetGalaxyTabA11: Boolean
        get() = model.contains("SM-X130", ignoreCase = true) || deviceCode.contains("x130", ignoreCase = true)
}

enum class LogSeverity(val label: String) {
    INFO("INFO"),
    OK("OK"),
    WARN("WARN"),
    ERROR("ERROR")
}

enum class LogCategory(val label: String) {
    PROBE("PROBE"),
    ROOT("ROOT"),
    INSTALL("INSTALL"),
    CHECKSUM("CHECKSUM"),
    CHROOT("CHROOT"),
    XFCE("XFCE"),
    TERMINAL("TERMINAL"),
    RECOVERY("RECOVERY"),
    SETTINGS("SETTINGS")
}

sealed class InstallStepState {
    data object Idle : InstallStepState()
    data class Running(val stage: String, val progress: Float?, val detail: String) : InstallStepState()
    data class Completed(val summary: String, val sha256: String?, val artifactPath: String) : InstallStepState()
    data class Failed(val stage: String, val reason: String) : InstallStepState()
    data object Cancelled : InstallStepState()
}

data class StagedArtifact(
    val fileName: String,
    val absolutePath: String,
    val sizeBytes: Long,
    val sha256: String?,
    val expectedSha256: String?,
    val checksumMatched: Boolean?,
    val verifiedAt: Long
)

data class RootfsPreset(
    val id: String,
    val label: String,
    val release: String,
    val arch: String,
    val url: String,
    val notes: String,
    val requiresManualChecksumOrMirrorCheck: Boolean
)

data class TerminalLine(
    val id: Long,
    val text: String,
    val stream: TerminalStream,
    val timestampMs: Long
)

enum class TerminalStream {
    COMMAND,
    STDOUT,
    STDERR,
    SYSTEM
}

enum class TerminalContext(val label: String, val promptPrefix: String) {
    ANDROID_SH("Android SH (unprivileged)", "android$"),
    ROOT_SH("Root SH (su)", "root#"),
    DEBIAN_CHROOT("Debian Chroot", "debian#")
}

data class AppSettings(
    val debianRelease: String = "trixie",
    val debianMirrorUrl: String = "https://deb.debian.org/debian",
    val customTarballUrl: String = "",
    val expectedSha256: String = "",
    val chrootTargetPath: String = "/data/local/nativelinux/debian-arm64",
    val linuxUsername: String = "debian",
    val displayDpi: Int = 192,
    val touchScalingPercent: Int = 125,
    val rootTimeoutSeconds: Int = 30,
    val confirmEveryRootCommand: Boolean = true,
    val installXfceExtras: Boolean = false
)

data class PendingPrivilegedAction(
    val title: String,
    val description: String,
    val commandPreview: String,
    val riskNotice: String = "Never touches /boot, bootloader, /system, or Android user data.",
    val onConfirm: () -> Unit
)

data class KernelModuleInfo(
    val name: String,
    val sizeBytes: Long,
    val refCount: Int,
    val dependencies: String,
    val state: String
)

enum class DriverAvailability {
    AVAILABLE,
    ROOT_REQUIRED,
    USERSPACE_PKG,
    NOT_FOUND
}

data class DriverNodeInfo(
    val id: String,
    val subsystem: String,
    val name: String,
    val devicePath: String,
    val availability: DriverAvailability,
    val details: String,
    val recommendedBind: Boolean
)

data class DriverPackageGroup(
    val id: String,
    val title: String,
    val description: String,
    val packages: List<String>,
    val categoryTag: String
)

data class NamespaceConfig(
    val hostname: String = "nativelinux",
    val useMountNs: Boolean = true,
    val useUtsNs: Boolean = true,
    val useIpcNs: Boolean = true,
    val usePidNs: Boolean = true,
    val useNetNs: Boolean = false,       // Off by default so container shares Android Wi-Fi/DNS
    val useCgroupNs: Boolean = false,    // Off by default on Android kernels without delegation
    val useUserNs: Boolean = false,      // Often disabled in Android kernels
    val bindDrmGpu: Boolean = true,
    val bindFramebuffer: Boolean = true,
    val bindAudioSnd: Boolean = true,
    val bindInputEvents: Boolean = true,
    val bindDevShm: Boolean = true,
    val startDbus: Boolean = true,
    val autoAttemptXfce: Boolean = true
)

enum class BootStageStatus {
    PENDING,
    RUNNING,
    OK,
    SKIPPED,
    WARN,
    FAILED
}

data class BootStage(
    val id: String,
    val index: Int,
    val title: String,
    val status: BootStageStatus,
    val detail: String
)

data class BootSessionState(
    val isBooting: Boolean = false,
    val isRunning: Boolean = false,
    val activePid: Int? = null,
    val activeNamespaces: List<String> = emptyList(),
    val bootMethod: String = "Not booted",
    val stages: List<BootStage> = emptyList(),
    val lastOutput: String? = null,
    val lastError: String? = null,
    val lastAttemptAt: Long? = null
)

data class DriverReport(
    val modulesReadable: Boolean,
    val loadedModules: List<KernelModuleInfo>,
    val driverNodes: List<DriverNodeInfo>,
    val unshareBinaryPath: String?,
    val nsenterBinaryPath: String?,
    val busyboxBinaryPath: String?,
    val supportedUnshareFlags: List<String>,
    val scannedAt: Long
)

