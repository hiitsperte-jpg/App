package com.example.engine

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.util.DisplayMetrics
import android.view.Display
import com.example.data.model.CheckCategory
import com.example.data.model.CheckStatus
import com.example.data.model.CompatibilityCheck
import com.example.data.model.DeviceReport
import com.example.data.model.DisplayProbe
import com.example.data.model.ExecutionMode
import com.example.data.model.ExecutionModeAssessment
import com.example.data.model.MountEntry
import com.example.data.model.RootDetectionResult
import com.example.data.model.StorageBreakdown
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream

class DeviceProbeEngine(private val context: Context) {

    suspend fun runFullProbe(
        chrootTargetPath: String,
        rootState: RootDetectionResult
    ): DeviceReport = withContext(Dispatchers.IO) {
        val supportedAbis = Build.SUPPORTED_ABIS?.toList().orEmpty()
        val kernelRaw = readFirstLine("/proc/version")
            ?: runUnprivilegedCommand(listOf("uname", "-a"))
            ?: System.getProperty("os.version")
            ?: "Unavailable"
        val kernelRelease = runUnprivilegedCommand(listOf("uname", "-r"))
            ?: System.getProperty("os.version")
            ?: "Unknown"

        val am = context.getSystemService(ActivityManager::class.java)
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalRam = if (memInfo.totalMem > 0L) memInfo.totalMem else parseMemInfoKb("MemTotal:") * 1024L
        val availRam = if (memInfo.availMem > 0L) memInfo.availMem else parseMemInfoKb("MemAvailable:") * 1024L

        val (seLinuxStatus, seLinuxReadable) = probeSeLinux()
        val bootLocked = getProp("ro.boot.flash.locked")
        val verifiedBoot = getProp("ro.boot.verifiedbootstate") ?: "Unknown"
        val vbmetaState = getProp("ro.boot.vbmeta.device_state") ?: "Unknown"
        val bootloaderLabel = when (bootLocked) {
            "1" -> "LOCKED (ro.boot.flash.locked=1)"
            "0" -> "UNLOCKED (ro.boot.flash.locked=0)"
            else -> if (verifiedBoot.equals("green", ignoreCase = true)) {
                "Likely LOCKED (verifiedboot=green)"
            } else {
                "Unknown (property restricted)"
            }
        }

        val procStatus = readProcStatusMap()
        val filesystems = readSupportedFilesystems()
        val namespaces = readAvailableNamespaces()
        val (configReadable, configHighlights) = probeKernelConfig()
        val mounts = readActiveMounts(chrootTargetPath)
        val storage = probeStorage(chrootTargetPath)
        val displayProbe = probeDisplay()

        val isArm64 = supportedAbis.any { it.contains("arm64", true) || it.contains("aarch64", true) }
        val isBootloaderLocked = bootLocked == "1" || (bootLocked == null && verifiedBoot.equals("green", true))
        val hasLoopOrExt4 = filesystems.any { it == "ext4" || it == "f2fs" || it == "overlay" }
        val hasChrootNs = namespaces.contains("mnt") && namespaces.contains("pid")

        val checks = buildList {
            // ROOT
            add(
                CompatibilityCheck(
                    id = "root_detection",
                    category = CheckCategory.ROOT,
                    title = "Root Binary / KernelSU",
                    actualValue = when {
                        rootState.isGranted -> "Granted (${rootState.rootMethodLabel})"
                        rootState.hasCandidateRoot -> "Detected (${rootState.rootMethodLabel}) — not yet granted"
                        else -> "No su / KernelSU binary visible"
                    },
                    status = when {
                        rootState.isGranted -> CheckStatus.SUPPORTED
                        rootState.hasCandidateRoot -> CheckStatus.PARTIAL
                        else -> CheckStatus.BLOCKED
                    },
                    detail = if (rootState.isGranted) {
                        "Legitimate root session confirmed (${rootState.uidOutput ?: "uid=0"}). Chroot bind-mounts require explicit user confirmation."
                    } else if (rootState.hasCandidateRoot) {
                        "Found candidate root indicators. Tap Request Root to trigger your root manager prompt."
                    } else {
                        "No su or KernelSU indicators are visible from the unprivileged app sandbox. On KernelSU Next with hide/grant lists, grant this app in KernelSU Manager first."
                    },
                    source = "Filesystem check + su/ksud"
                )
            )
            add(
                CompatibilityCheck(
                    id = "selinux_status",
                    category = CheckCategory.ROOT,
                    title = "SELinux Mode",
                    actualValue = seLinuxStatus,
                    status = when {
                        seLinuxStatus.contains("Permissive", true) -> CheckStatus.SUPPORTED
                        seLinuxStatus.contains("Enforcing", true) -> CheckStatus.PARTIAL
                        else -> CheckStatus.UNKNOWN
                    },
                    detail = if (seLinuxReadable) {
                        "Direct read succeeded. Enforcing mode blocks unprivileged chroot/mount and restricts DRM/TTY handoff even with UID 0 unless policy allows."
                    } else {
                        "Direct read of /sys/fs/selinux/enforce was denied by Android sandbox — expected under SELinux Enforcing."
                    },
                    source = "/sys/fs/selinux/enforce, getenforce"
                )
            )

            // KERNEL & BOOT
            add(
                CompatibilityCheck(
                    id = "kernel_version",
                    category = CheckCategory.KERNEL,
                    title = "Running Kernel",
                    actualValue = kernelRelease,
                    status = CheckStatus.SUPPORTED,
                    detail = "Running Android kernel: $kernelRaw. This app never replaces or flashes a separate Linux kernel.",
                    source = "/proc/version, uname -r"
                )
            )
            add(
                CompatibilityCheck(
                    id = "bootloader_lock",
                    category = CheckCategory.KERNEL,
                    title = "Bootloader & Verified Boot",
                    actualValue = bootloaderLabel,
                    status = if (isBootloaderLocked) CheckStatus.BLOCKED else CheckStatus.SUPPORTED,
                    detail = "verifiedbootstate=$verifiedBoot, vbmeta=$vbmetaState. A locked bootloader strictly prevents booting a separate custom Linux kernel. This app never attempts bootloader unlocking or boot partition writes.",
                    source = "ro.boot.flash.locked, ro.boot.verifiedbootstate"
                )
            )
            add(
                CompatibilityCheck(
                    id = "kernel_config",
                    category = CheckCategory.KERNEL,
                    title = "Kernel Config (/proc/config.gz)",
                    actualValue = if (configReadable) "${configHighlights.size} flags read" else "Unreadable (sandbox/disabled)",
                    status = if (configReadable) CheckStatus.SUPPORTED else CheckStatus.UNKNOWN,
                    detail = if (configReadable) {
                        configHighlights.entries.joinToString("\n") { "${it.key}=${it.value}" }
                    } else {
                        "/proc/config.gz is not readable from this process (either disabled or SELinux-restricted). Re-check inside a confirmed root shell."
                    },
                    source = "/proc/config.gz"
                )
            )

            // NAMESPACES & CAPS
            add(
                CompatibilityCheck(
                    id = "namespaces",
                    category = CheckCategory.NAMESPACES,
                    title = "Linux Namespaces (/proc/self/ns)",
                    actualValue = if (namespaces.isNotEmpty()) namespaces.joinToString(", ") else "Restricted",
                    status = when {
                        hasChrootNs -> CheckStatus.SUPPORTED
                        namespaces.isNotEmpty() -> CheckStatus.PARTIAL
                        else -> CheckStatus.UNKNOWN
                    },
                    detail = "Exposes which namespace descriptors exist for this process. Using unshare/chroot still requires CAP_SYS_ADMIN / CAP_SYS_CHROOT.",
                    source = "/proc/self/ns/*"
                )
            )
            add(
                CompatibilityCheck(
                    id = "capabilities",
                    category = CheckCategory.NAMESPACES,
                    title = "Effective Capabilities (App Process)",
                    actualValue = procStatus["CapEff"] ?: "Unavailable",
                    status = if ((procStatus["CapEff"] ?: "0").trimStart('0').isEmpty()) {
                        CheckStatus.BLOCKED
                    } else {
                        CheckStatus.PARTIAL
                    },
                    detail = "NoNewPrivs=${procStatus["NoNewPrivs"] ?: "?"}, Seccomp=${procStatus["Seccomp"] ?: "?"}. Normal Android apps hold zero effective capabilities; privileged mount/chroot must run through an approved root context.",
                    source = "/proc/self/status"
                )
            )

            // FILESYSTEMS
            add(
                CompatibilityCheck(
                    id = "fs_support",
                    category = CheckCategory.FILESYSTEM,
                    title = "Kernel Filesystems (/proc/filesystems)",
                    actualValue = if (filesystems.isNotEmpty()) "${filesystems.size} entries detected" else "Unreadable",
                    status = when {
                        hasLoopOrExt4 -> CheckStatus.SUPPORTED
                        filesystems.isNotEmpty() -> CheckStatus.PARTIAL
                        else -> CheckStatus.UNKNOWN
                    },
                    detail = if (filesystems.isNotEmpty()) {
                        val key = listOf("ext4", "f2fs", "overlay", "tmpfs", "devtmpfs", "squashfs", "btrfs", "proc", "sysfs", "devpts")
                        val found = key.filter { filesystems.contains(it) }
                        "Relevant detected: ${found.ifEmpty { filesystems.take(10) }.joinToString(", ")}"
                    } else {
                        "Kernel filesystem list could not be read from the app sandbox."
                    },
                    source = "/proc/filesystems"
                )
            )
            add(
                CompatibilityCheck(
                    id = "devtmpfs_check",
                    category = CheckCategory.FILESYSTEM,
                    title = "devtmpfs / cgroup2 / systemd",
                    actualValue = "devtmpfs=${filesystems.contains("devtmpfs")}, cgroup2=${filesystems.contains("cgroup2")}",
                    status = if (filesystems.contains("cgroup2")) CheckStatus.PARTIAL else CheckStatus.UNSUPPORTED,
                    detail = "systemd as PID 1 generally cannot run directly on a shared Android kernel because Android init owns PID 1 and cgroup hierarchies. Use direct shell/service commands in chroot unless full PID-ns delegation is verified.",
                    source = "/proc/filesystems"
                )
            )

            // DISPLAY & GPU
            add(
                CompatibilityCheck(
                    id = "display_metrics",
                    category = CheckCategory.DISPLAY,
                    title = "Display Panel",
                    actualValue = "${displayProbe.widthPx} × ${displayProbe.heightPx} @ ${displayProbe.refreshRateHz.toInt()} Hz (${displayProbe.densityDpi} dpi)",
                    status = CheckStatus.SUPPORTED,
                    detail = "Real panel dimensions queried from DisplayManager. XFCE touch-scaling profile adapts DPI cleanly for compact tablet panels.",
                    source = "DisplayManager"
                )
            )
            add(
                CompatibilityCheck(
                    id = "display_handoff",
                    category = CheckCategory.DISPLAY,
                    title = "Native DRM / FB / X11 / Wayland",
                    actualValue = "DRM=${displayProbe.drmNodes.size}, FB=${displayProbe.fbNodes.size}, X11=${displayProbe.x11Sockets.size}, WL=${displayProbe.waylandSockets.size}",
                    status = if (displayProbe.x11Sockets.isNotEmpty() || displayProbe.waylandSockets.isNotEmpty() || displayProbe.drmNodes.isNotEmpty()) {
                        CheckStatus.PARTIAL
                    } else {
                        CheckStatus.BLOCKED
                    },
                    detail = displayProbe.nativeDisplayHandoffExplanation,
                    source = "/dev/dri, /dev/graphics, /tmp/.X11-unix"
                )
            )

            // HARDWARE & STORAGE
            add(
                CompatibilityCheck(
                    id = "cpu_arch",
                    category = CheckCategory.HARDWARE,
                    title = "CPU Architecture",
                    actualValue = supportedAbis.joinToString(", ").ifEmpty { "Unknown" },
                    status = if (isArm64) CheckStatus.SUPPORTED else CheckStatus.UNSUPPORTED,
                    detail = if (isArm64) {
                        "ARM64 (aarch64) supported — matches Debian arm64 rootfs binaries natively without emulation."
                    } else {
                        "Device does not report arm64-v8a ABI support. Native Debian arm64 binaries cannot run."
                    },
                    source = "Build.SUPPORTED_ABIS"
                )
            )
            add(
                CompatibilityCheck(
                    id = "ram_available",
                    category = CheckCategory.HARDWARE,
                    title = "Memory (RAM)",
                    actualValue = "${formatBytes(availRam)} free / ${formatBytes(totalRam)} total",
                    status = when {
                        totalRam >= 3L * 1024 * 1024 * 1024 -> CheckStatus.SUPPORTED
                        totalRam >= 2L * 1024 * 1024 * 1024 -> CheckStatus.PARTIAL
                        else -> CheckStatus.UNSUPPORTED
                    },
                    detail = "Debian arm64 base chroot needs ~512 MB RAM; full XFCE desktop comfortably uses 1.5–2.5 GB available RAM alongside Android.",
                    source = "ActivityManager.MemoryInfo"
                )
            )
            add(
                CompatibilityCheck(
                    id = "storage_available",
                    category = CheckCategory.HARDWARE,
                    title = "Data Storage Free",
                    actualValue = "${formatBytes(storage.dataAvailableBytes)} free / ${formatBytes(storage.dataTotalBytes)} total",
                    status = when {
                        storage.isSufficientForDebianXfce -> CheckStatus.SUPPORTED
                        storage.dataAvailableBytes >= 2L * 1024 * 1024 * 1024 -> CheckStatus.PARTIAL
                        else -> CheckStatus.BLOCKED
                    },
                    detail = "Recommended >= 6 GB free for Debian arm64 base tarball, extracted rootfs, APT cache, and XFCE packages.",
                    source = "StatFs(/data)"
                )
            )
        }

        val assessments = listOf(
            ExecutionModeAssessment(
                mode = ExecutionMode.SEPARATE_KERNEL,
                available = false,
                summary = if (isBootloaderLocked) {
                    "Blocked: bootloader is locked and Verified Boot is active."
                } else {
                    "Not performed by this app: separate Linux kernel boot requires a device-specific custom boot image and unlocked bootloader."
                },
                blockers = buildList {
                    if (isBootloaderLocked) add("Bootloader locked ($bootloaderLabel)")
                    add("Verified Boot / vbmeta ($verifiedBoot / $vbmetaState)")
                    add("NativeLinux strictly refuses to modify /boot or unlock bootloaders.")
                }
            ),
            ExecutionModeAssessment(
                mode = ExecutionMode.CHROOT_ANDROID_KERNEL,
                available = rootState.isGranted && isArm64,
                summary = when {
                    rootState.isGranted && isArm64 ->
                        "Available via root chroot on the existing Android kernel ($kernelRelease). Note: Android kernel remains running."
                    !isArm64 ->
                        "Blocked: device ABI (${supportedAbis.joinToString()}) is not arm64-v8a."
                    else ->
                        "Requires confirmed KernelSU / su root access to run mount --bind and chroot."
                },
                blockers = buildList {
                    if (!isArm64) add("CPU architecture is not ARM64")
                    if (!rootState.isGranted) add("Root permission not granted yet")
                    if (seLinuxStatus.contains("Enforcing", true)) {
                        add("SELinux Enforcing may restrict mount, exec, or DRM display access even with root")
                    }
                    if (!storage.isSufficientForDebianXfce) {
                        add("Less than 6 GB free storage (${formatBytes(storage.dataAvailableBytes)})")
                    }
                }
            ),
            ExecutionModeAssessment(
                mode = ExecutionMode.UNPRIVILEGED_BLOCKED,
                available = !rootState.isGranted,
                summary = "Without root, genuine native Linux chroot cannot execute. This app does NOT fall back to PRoot, Termux, or VNC simulations.",
                blockers = listOf(
                    "CAP_SYS_CHROOT and CAP_SYS_ADMIN unavailable in Android app sandbox",
                    "Cannot mount /proc, /sys, /dev bind-mounts without root",
                    "PRoot / VNC / fake desktop fallbacks are intentionally prohibited"
                )
            )
        )

        DeviceReport(
            manufacturer = Build.MANUFACTURER ?: "Unknown",
            model = Build.MODEL ?: "Unknown",
            deviceCode = Build.DEVICE ?: "Unknown",
            board = Build.BOARD ?: "Unknown",
            hardware = Build.HARDWARE ?: "Unknown",
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            sdkInt = Build.VERSION.SDK_INT,
            supportedAbis = supportedAbis,
            kernelVersionRaw = kernelRaw,
            kernelRelease = kernelRelease,
            totalRamBytes = totalRam,
            availableRamBytes = availRam,
            seLinuxStatus = seLinuxStatus,
            seLinuxReadable = seLinuxReadable,
            bootloaderLockStatus = bootloaderLabel,
            verifiedBootState = verifiedBoot,
            vbmetaState = vbmetaState,
            capEff = procStatus["CapEff"],
            seccomp = procStatus["Seccomp"],
            noNewPrivs = procStatus["NoNewPrivs"],
            supportedFilesystems = filesystems,
            availableNamespaces = namespaces,
            kernelConfigReadable = configReadable,
            kernelConfigHighlights = configHighlights,
            checks = checks,
            assessments = assessments,
            displayProbe = displayProbe,
            storage = storage,
            activeMounts = mounts,
            scannedAt = System.currentTimeMillis()
        )
    }

    fun probeDisplay(): DisplayProbe {
        val dm = context.getSystemService(DisplayManager::class.java)
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        display?.getRealMetrics(metrics)
        val width = if (metrics.widthPixels > 0) metrics.widthPixels else context.resources.displayMetrics.widthPixels
        val height = if (metrics.heightPixels > 0) metrics.heightPixels else context.resources.displayMetrics.heightPixels
        val dpi = if (metrics.densityDpi > 0) metrics.densityDpi else context.resources.displayMetrics.densityDpi
        val refresh = display?.refreshRate ?: 60f

        val drmNodes = listSafe("/dev/dri")
        val fbNodes = listSafe("/dev/graphics")
        val gpuNodes = listOf("/dev/kgsl-3d0", "/dev/mali0", "/dev/mali", "/dev/pvr_sync").filter {
            File(it).exists()
        }
        val x11Sockets = listSafe("/tmp/.X11-unix")
        val waylandSockets = listSafe("/data/local/tmp").filter { it.startsWith("wayland-", true) }

        val explanation = when {
            x11Sockets.isNotEmpty() || waylandSockets.isNotEmpty() ->
                "A local compositor socket was detected. If it belongs to a direct native compositor (non-VNC), XFCE can target DISPLAY/WAYLAND_DISPLAY."
            drmNodes.isNotEmpty() ->
                "DRM device nodes are visible (${drmNodes.joinToString()}), but Android SurfaceFlinger holds DRM master on a running Android UI. Direct LightDM/Xorg handoff requires stopping SurfaceFlinger or using a native nested compositor."
            fbNodes.isNotEmpty() ->
                "Framebuffer nodes exist (${fbNodes.joinToString()}), though Android SELinux Enforcing normally blocks direct writes while SurfaceFlinger is active."
            else ->
                "No readable /dev/dri, /dev/graphics, X11, or Wayland sockets are exposed to the app sandbox. Direct XFCE rendering cannot start without root access and a valid display handoff (without VNC)."
        }

        return DisplayProbe(
            widthPx = width,
            heightPx = height,
            densityDpi = dpi,
            refreshRateHz = refresh,
            drmNodes = drmNodes,
            fbNodes = fbNodes,
            gpuNodes = gpuNodes,
            x11Sockets = x11Sockets,
            waylandSockets = waylandSockets,
            nativeDisplayHandoffExplanation = explanation
        )
    }

    fun probeStorage(chrootTargetPath: String): StorageBreakdown {
        val dataStat = StatFs(Environment.getDataDirectory().path)
        val total = dataStat.totalBytes
        val avail = dataStat.availableBytes
        val stagingDir = File(context.filesDir, "debian-staging")
        val downloadDir = File(context.filesDir, "downloads")
        val logDbFile = context.getDatabasePath("nativelinux.db")
        val chrootDir = File(chrootTargetPath)
        val chrootExists = runCatching { chrootDir.exists() }.getOrDefault(false)
        val chrootSize = if (chrootExists && chrootDir.canRead()) {
            directorySize(chrootDir)
        } else {
            null
        }
        return StorageBreakdown(
            dataTotalBytes = total,
            dataAvailableBytes = avail,
            appFilesBytes = directorySize(context.filesDir),
            downloadCacheBytes = directorySize(downloadDir),
            logDbBytes = if (logDbFile.exists()) logDbFile.length() else 0L,
            chrootTargetPath = chrootTargetPath,
            chrootDirExists = chrootExists,
            chrootSizeBytes = chrootSize,
            stagingPath = stagingDir.absolutePath,
            stagingFileCount = stagingDir.listFiles()?.size ?: 0,
            isSufficientForDebianXfce = avail >= 6L * 1024 * 1024 * 1024
        )
    }

    fun readActiveMounts(chrootTargetPath: String): List<MountEntry> {
        val file = File("/proc/mounts")
        if (!file.canRead()) return emptyList()
        return runCatching {
            file.readLines().mapNotNull { line ->
                val parts = line.split(Regex("\\s+"))
                if (parts.size < 4) return@mapNotNull null
                val mp = parts[1]
                val related = mp.startsWith(chrootTargetPath) ||
                    mp.contains("nativelinux", true) ||
                    mp.contains("debian", true)
                MountEntry(
                    device = parts[0],
                    mountPoint = mp,
                    fsType = parts[2],
                    options = parts[3],
                    isLinuxChrootRelated = related
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun probeSeLinux(): Pair<String, Boolean> {
        val enforceFile = File("/sys/fs/selinux/enforce")
        if (enforceFile.canRead()) {
            val content = runCatching { enforceFile.readText().trim() }.getOrNull()
            return when (content) {
                "1" -> "Enforcing" to true
                "0" -> "Permissive" to true
                else -> (content ?: "Unknown") to false
            }
        }
        val cmd = runUnprivilegedCommand(listOf("getenforce"))
        return if (!cmd.isNullOrBlank()) {
            cmd to true
        } else {
            "Restricted (likely Enforcing)" to false
        }
    }

    private fun probeKernelConfig(): Pair<Boolean, Map<String, String>> {
        val cfg = File("/proc/config.gz")
        if (!cfg.canRead()) return false to emptyMap()
        val wanted = setOf(
            "CONFIG_NAMESPACES",
            "CONFIG_PID_NS",
            "CONFIG_UTS_NS",
            "CONFIG_IPC_NS",
            "CONFIG_NET_NS",
            "CONFIG_USER_NS",
            "CONFIG_CGROUPS",
            "CONFIG_CGROUP_PIDS",
            "CONFIG_DEVTMPFS",
            "CONFIG_OVERLAY_FS",
            "CONFIG_EXT4_FS",
            "CONFIG_F2FS_FS",
            "CONFIG_BLK_DEV_LOOP",
            "CONFIG_SYSVIPC",
            "CONFIG_BINFMT_ELF",
            "CONFIG_DRM",
            "CONFIG_VT"
        )
        val result = linkedMapOf<String, String>()
        runCatching {
            GZIPInputStream(FileInputStream(cfg)).bufferedReader().useLines { lines ->
                lines.forEach { line ->
                    for (flag in wanted) {
                        if (line.startsWith("$flag=")) {
                            result[flag] = line.substringAfter('=')
                        } else if (line == "# $flag is not set") {
                            result[flag] = "n"
                        }
                    }
                }
            }
        }
        return (result.isNotEmpty()) to result
    }

    private fun readSupportedFilesystems(): List<String> {
        val f = File("/proc/filesystems")
        if (!f.canRead()) return emptyList()
        return runCatching {
            f.readLines()
                .map { it.substringAfter('\t', it.substringAfterLast(' ')).trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .sorted()
        }.getOrDefault(emptyList())
    }

    private fun readAvailableNamespaces(): List<String> {
        val dir = File("/proc/self/ns")
        if (!dir.canRead() || !dir.isDirectory) return emptyList()
        return runCatching {
            dir.list()?.sorted().orEmpty()
        }.getOrDefault(emptyList())
    }

    private fun readProcStatusMap(): Map<String, String> {
        val f = File("/proc/self/status")
        if (!f.canRead()) return emptyMap()
        return runCatching {
            f.readLines().mapNotNull { line ->
                val idx = line.indexOf(':')
                if (idx <= 0) null else line.substring(0, idx).trim() to line.substring(idx + 1).trim()
            }.toMap()
        }.getOrDefault(emptyMap())
    }

    private fun parseMemInfoKb(prefix: String): Long {
        val f = File("/proc/meminfo")
        if (!f.canRead()) return 0L
        return runCatching {
            f.readLines().firstOrNull { it.startsWith(prefix) }
                ?.replace(Regex("[^0-9]"), "")
                ?.toLongOrNull() ?: 0L
        }.getOrDefault(0L)
    }

    private fun getProp(name: String): String? {
        return runUnprivilegedCommand(listOf("getprop", name))?.takeIf { it.isNotBlank() }
    }

    private fun readFirstLine(path: String): String? {
        val f = File(path)
        if (!f.canRead()) return null
        return runCatching { f.bufferedReader().use { it.readLine()?.trim() } }.getOrNull()
    }

    private fun listSafe(path: String): List<String> {
        val f = File(path)
        return runCatching {
            if (f.exists() && f.isDirectory) f.list()?.sorted().orEmpty() else emptyList()
        }.getOrDefault(emptyList())
    }

    private fun directorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return runCatching {
            dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }.getOrDefault(0L)
    }

    private fun runUnprivilegedCommand(args: List<String>): String? {
        return runCatching {
            val process = ProcessBuilder(args).redirectErrorStream(true).start()
            val output = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText().trim() }
            process.waitFor()
            output.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    companion object {
        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 B"
            val units = arrayOf("B", "KB", "MB", "GB", "TB")
            var value = bytes.toDouble()
            var unit = 0
            while (value >= 1024.0 && unit < units.lastIndex) {
                value /= 1024.0
                unit++
            }
            return if (unit == 0) "${bytes} B" else String.format(java.util.Locale.US, "%.1f %s", value, units[unit])
        }
    }
}
