package com.example.engine

import com.example.data.model.DriverAvailability
import com.example.data.model.DriverNodeInfo
import com.example.data.model.DriverPackageGroup
import com.example.data.model.DriverReport
import com.example.data.model.KernelModuleInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

class DriversEngine {

    val driverPackageGroups: List<DriverPackageGroup> = listOf(
        DriverPackageGroup(
            id = "gpu-mesa",
            title = "GPU & Mesa 3D / Vulkan Drivers",
            description = "ARM64 OpenGL, Gallium/Zink, Panfrost/Freedreno/Turnip Vulkan, and software fallback (llvmpipe) for XFCE compositing.",
            packages = listOf("mesa-vulkan-drivers", "libgl1-mesa-dri", "libegl1-mesa", "mesa-utils", "vulkan-tools"),
            categoryTag = "GRAPHICS"
        ),
        DriverPackageGroup(
            id = "xorg-display",
            title = "Xorg Display & Input Drivers",
            description = "Framebuffer (fbdev), KMS modesetting, libinput touchscreen/pointer, and evdev drivers for X11.",
            packages = listOf("xserver-xorg-core", "xserver-xorg-video-fbdev", "xserver-xorg-video-all", "xserver-xorg-input-libinput", "xserver-xorg-input-evdev"),
            categoryTag = "DISPLAY / INPUT"
        ),
        DriverPackageGroup(
            id = "audio-pipewire",
            title = "Audio (ALSA + PipeWire)",
            description = "Userspace audio stack binding to /dev/snd/* PCM devices when exposed by the Android kernel.",
            packages = listOf("alsa-utils", "pipewire", "pipewire-pulse", "wireplumber", "libasound2t64"),
            categoryTag = "AUDIO"
        ),
        DriverPackageGroup(
            id = "system-bus",
            title = "System Bus, Udev & Network Utilities",
            description = "D-Bus daemon, namespace utilities (util-linux), device enumeration, and network diagnostics.",
            packages = listOf("dbus", "dbus-x11", "udev", "usbutils", "pciutils", "iproute2", "iputils-ping", "ca-certificates"),
            categoryTag = "CORE"
        ),
        DriverPackageGroup(
            id = "fonts-desktop",
            title = "Desktop Fonts & Firmware Metadata",
            description = "Crisp UI/monospace fonts and free Linux firmware definitions for ARM64 tablets.",
            packages = listOf("fonts-dejavu", "fonts-noto-core", "firmware-linux-free", "libinput-tools"),
            categoryTag = "DESKTOP"
        )
    )

    suspend fun scanDrivers(hasRoot: Boolean): DriverReport = withContext(Dispatchers.IO) {
        val (modulesReadable, modules) = readProcModules()
        val unsharePath = findExecutable("unshare", listOf("/system/bin/unshare", "/vendor/bin/unshare", "/data/adb/ksu/bin/unshare"))
        val nsenterPath = findExecutable("nsenter", listOf("/system/bin/nsenter", "/vendor/bin/nsenter", "/data/adb/ksu/bin/nsenter"))
        val busyboxPath = findExecutable("busybox", listOf("/data/adb/ksu/bin/busybox", "/system/xbin/busybox", "/data/adb/magisk/busybox"))
        val supportedFlags = if (unsharePath != null) probeUnshareFlags(unsharePath) else emptyList()

        val nodes = buildList {
            // Graphics / DRM
            add(inspectNode("drm", "Graphics / DRM", "Direct Rendering Manager", "/dev/dri", hasRoot, true))
            add(inspectNode("fb", "Graphics / DRM", "Framebuffer Device", "/dev/graphics", hasRoot, true))
            add(inspectNode("kgsl", "GPU Acceleration", "Qualcomm Adreno KGSL", "/dev/kgsl-3d0", hasRoot, true))
            add(inspectNode("mali", "GPU Acceleration", "ARM Mali GPU", "/dev/mali0", hasRoot, true))
            add(inspectNode("pvr", "GPU Acceleration", "PowerVR / Vendor GPU", "/dev/dri/renderD128", hasRoot, true))

            // Input & Touch
            add(inspectNode("input", "Touch & Input", "Linux evdev Input Devices", "/dev/input", hasRoot, true))
            add(inspectNode("uinput", "Touch & Input", "Virtual Input (uinput)", "/dev/uinput", hasRoot, false))

            // Audio
            add(inspectNode("snd", "Audio", "ALSA Sound Cards", "/dev/snd", hasRoot, true))

            // Shared Memory & IPC
            add(inspectNode("shm", "IPC / Memory", "POSIX Shared Memory", "/dev/shm", hasRoot, true))
            add(inspectNode("ashmem", "IPC / Memory", "Android Binder / Ashmem", "/dev/binder", hasRoot, false))

            // Network
            val netIfaces = listDirSafe("/sys/class/net")
            add(
                DriverNodeInfo(
                    id = "net",
                    subsystem = "Network",
                    name = "Kernel Network Interfaces",
                    devicePath = "/sys/class/net",
                    availability = if (netIfaces.isNotEmpty()) DriverAvailability.AVAILABLE else DriverAvailability.ROOT_REQUIRED,
                    details = if (netIfaces.isNotEmpty()) "Detected: ${netIfaces.joinToString(", ")}" else "Restricted by sandbox. Sharing host net namespace inherits Android Wi-Fi/DNS automatically.",
                    recommendedBind = false
                )
            )

            // USB & Storage
            add(inspectNode("usb", "USB / OTG", "USB Host Bus", "/dev/bus/usb", hasRoot, false))
            add(inspectNode("loop", "Storage", "Block Loop Devices", "/dev/block/loop0", hasRoot, false))
            add(inspectNode("tty", "Console / TTY", "Virtual Console / PTY", "/dev/pts", hasRoot, true))

            // Power & Thermal
            val powerSupplies = listDirSafe("/sys/class/power_supply")
            add(
                DriverNodeInfo(
                    id = "power",
                    subsystem = "Power / Thermal",
                    name = "Battery & Power Supply",
                    devicePath = "/sys/class/power_supply",
                    availability = if (powerSupplies.isNotEmpty()) DriverAvailability.AVAILABLE else DriverAvailability.ROOT_REQUIRED,
                    details = if (powerSupplies.isNotEmpty()) "Nodes: ${powerSupplies.joinToString(", ")}" else "Readable only in privileged contexts.",
                    recommendedBind = false
                )
            )
            val thermalZones = listDirSafe("/sys/class/thermal")
            add(
                DriverNodeInfo(
                    id = "thermal",
                    subsystem = "Power / Thermal",
                    name = "Thermal Sensors",
                    devicePath = "/sys/class/thermal",
                    availability = if (thermalZones.isNotEmpty()) DriverAvailability.AVAILABLE else DriverAvailability.ROOT_REQUIRED,
                    details = if (thermalZones.isNotEmpty()) "${thermalZones.size} thermal zone(s) visible" else "Restricted by sandbox.",
                    recommendedBind = false
                )
            )
        }

        DriverReport(
            modulesReadable = modulesReadable,
            loadedModules = modules,
            driverNodes = nodes,
            unshareBinaryPath = unsharePath,
            nsenterBinaryPath = nsenterPath,
            busyboxBinaryPath = busyboxPath,
            supportedUnshareFlags = supportedFlags,
            scannedAt = System.currentTimeMillis()
        )
    }

    private fun inspectNode(
        id: String,
        subsystem: String,
        name: String,
        path: String,
        hasRoot: Boolean,
        recommendedBind: Boolean
    ): DriverNodeInfo {
        val f = File(path)
        val exists = runCatching { f.exists() }.getOrDefault(false)
        val children = if (exists && f.isDirectory) listDirSafe(path) else emptyList()
        val canRead = runCatching { f.canRead() }.getOrDefault(false)
        val availability = when {
            exists && canRead -> DriverAvailability.AVAILABLE
            exists && !canRead -> DriverAvailability.ROOT_REQUIRED
            !exists && !hasRoot -> DriverAvailability.ROOT_REQUIRED
            else -> DriverAvailability.NOT_FOUND
        }
        val details = when {
            exists && f.isDirectory && children.isNotEmpty() -> "Entries: ${children.take(8).joinToString(", ")}${if (children.size > 8) " (+${children.size - 8})" else ""}"
            exists && !canRead -> "Node present, permission denied to app sandbox (requires root bind-mount)."
            exists -> "Present at $path"
            else -> "Not visible from current sandbox (may not exist on this kernel or hidden by SELinux)."
        }
        return DriverNodeInfo(
            id = id,
            subsystem = subsystem,
            name = name,
            devicePath = path,
            availability = availability,
            details = details,
            recommendedBind = recommendedBind
        )
    }

    private fun readProcModules(): Pair<Boolean, List<KernelModuleInfo>> {
        val f = File("/proc/modules")
        if (!f.canRead()) return false to emptyList()
        val list = runCatching {
            f.readLines().mapNotNull { line ->
                val parts = line.trim().split(Regex("\\s+"))
                if (parts.size < 5) return@mapNotNull null
                KernelModuleInfo(
                    name = parts[0],
                    sizeBytes = parts[1].toLongOrNull() ?: 0L,
                    refCount = parts[2].toIntOrNull() ?: 0,
                    dependencies = parts[3].trimEnd(',').ifBlank { "-" },
                    state = parts[4]
                )
            }.sortedBy { it.name }
        }.getOrDefault(emptyList())
        return true to list
    }

    private fun findExecutable(name: String, candidates: List<String>): String? {
        for (path in candidates) {
            val f = File(path)
            if (runCatching { f.exists() && f.canExecute() }.getOrDefault(false)) return path
        }
        return runCatching {
            val p = ProcessBuilder("which", name).redirectErrorStream(true).start()
            val out = BufferedReader(InputStreamReader(p.inputStream)).use { it.readText().trim() }
            if (p.waitFor() == 0 && out.startsWith("/")) out else null
        }.getOrNull()
    }

    private fun probeUnshareFlags(unsharePath: String): List<String> {
        val help = runCatching {
            val p = ProcessBuilder(unsharePath, "--help").redirectErrorStream(true).start()
            val out = BufferedReader(InputStreamReader(p.inputStream)).use { it.readText() }
            p.waitFor()
            out
        }.getOrDefault("")
        val known = listOf("--mount", "--uts", "--ipc", "--pid", "--fork", "--mount-proc", "--net", "--cgroup", "--user", "--propagation")
        return known.filter { help.contains(it) }
    }

    private fun listDirSafe(path: String): List<String> {
        val f = File(path)
        return runCatching {
            if (f.exists() && f.isDirectory) f.list()?.sorted().orEmpty() else emptyList()
        }.getOrDefault(emptyList())
    }
}
