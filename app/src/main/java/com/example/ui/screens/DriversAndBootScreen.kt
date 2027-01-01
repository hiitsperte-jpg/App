package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppSettings
import com.example.data.model.BootSessionState
import com.example.data.model.BootStageStatus
import com.example.data.model.DriverAvailability
import com.example.data.model.DriverPackageGroup
import com.example.data.model.DriverReport
import com.example.data.model.NamespaceConfig
import com.example.data.model.RootDetectionResult
import com.example.engine.DeviceProbeEngine
import com.example.engine.ScriptGenerator
import com.example.ui.components.HonestyCallout
import com.example.ui.components.MonoCodeBlock
import com.example.ui.components.PlasmaCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.navigation.AppDestination
import com.example.ui.theme.BreezeAmber
import com.example.ui.theme.BreezeAmberContainer
import com.example.ui.theme.BreezeCoral
import com.example.ui.theme.BreezeCoralContainer
import com.example.ui.theme.BreezeCyan
import com.example.ui.theme.BreezeCyanContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LinuxEmerald
import com.example.ui.theme.LinuxEmeraldContainer
import com.example.ui.theme.PlasmaObsidian
import com.example.ui.theme.PlasmaOutline
import com.example.ui.theme.PlasmaSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun DriversAndBootScreen(
    settings: AppSettings,
    rootState: RootDetectionResult,
    driverReport: DriverReport?,
    namespaceConfig: NamespaceConfig,
    bootState: BootSessionState,
    driverGroups: List<DriverPackageGroup>,
    onUpdateNamespaceConfig: ((NamespaceConfig) -> NamespaceConfig) -> Unit,
    onBootLinux: () -> Unit,
    onStopLinux: () -> Unit,
    onRequestRoot: () -> Unit,
    onInstallDriverGroup: (DriverPackageGroup) -> Unit,
    onPreviewScript: (title: String, script: String) -> Unit,
    onNavigate: (AppDestination) -> Unit
) {
    var moduleFilter by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PlasmaObsidian),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Primary Boot Linux Control Card
        item {
            Column(
                modifier = Modifier.widthIn(max = 920.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PlasmaCard(
                    borderColor = when {
                        bootState.isRunning -> LinuxEmerald.copy(alpha = 0.6f)
                        bootState.isBooting -> BreezeCyan.copy(alpha = 0.6f)
                        bootState.lastError != null -> BreezeCoral.copy(alpha = 0.5f)
                        else -> BreezeCyan.copy(alpha = 0.45f)
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Linux Namespace Boot Engine",
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "Target: ${settings.chrootTargetPath}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        StatusPill(
                            text = when {
                                bootState.isRunning -> "PID ${bootState.activePid}"
                                bootState.isBooting -> "BOOTING"
                                rootState.isGranted -> "READY"
                                else -> "ROOT NEEDED"
                            },
                            color = when {
                                bootState.isRunning -> LinuxEmerald
                                bootState.isBooting -> BreezeCyan
                                rootState.isGranted -> BreezeCyan
                                else -> BreezeAmber
                            },
                            containerColor = when {
                                bootState.isRunning -> LinuxEmeraldContainer
                                bootState.isBooting -> BreezeCyanContainer
                                rootState.isGranted -> BreezeCyanContainer
                                else -> BreezeAmberContainer
                            }
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Method: ${bootState.bootMethod} · Runs genuine Debian ARM64 inside Linux namespaces (unshare + chroot) on top of the existing Android kernel.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!bootState.isRunning) {
                            Button(
                                onClick = onBootLinux,
                                enabled = !bootState.isBooting,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("boot_linux_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = BreezeCyan)
                            ) {
                                if (bootState.isBooting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = PlasmaObsidian
                                    )
                                } else {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (bootState.isBooting) "Booting…" else "Boot Linux",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        } else {
                            Button(
                                onClick = onStopLinux,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("stop_linux_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = BreezeCoral)
                            ) {
                                Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Shutdown Linux",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                onPreviewScript(
                                    "boot-linux-ns.sh",
                                    ScriptGenerator.bootLinuxNamespaceScript(settings, namespaceConfig)
                                )
                            },
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("inspect_boot_script_button")
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Script")
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!rootState.isGranted) {
                            OutlinedButton(
                                onClick = onRequestRoot,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.VpnKey, contentDescription = null, tint = BreezeAmber)
                                Spacer(Modifier.width(6.dp))
                                Text("Request Root", color = TextPrimary)
                            }
                        }
                        OutlinedButton(
                            onClick = { onNavigate(AppDestination.TERMINAL) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Terminal, contentDescription = null, tint = BreezeCyan)
                            Spacer(Modifier.width(6.dp))
                            Text("Open Shell", color = TextPrimary)
                        }
                        OutlinedButton(
                            onClick = { onNavigate(AppDestination.INSTALL) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Rootfs", color = TextPrimary)
                        }
                    }
                }

                // Live 6-Stage Boot Pipeline
                if (bootState.stages.isNotEmpty()) {
                    PlasmaCard {
                        SectionHeader(
                            title = "Boot Pipeline Results",
                            subtitle = "Actual exit results from each boot stage — zero simulated progress"
                        )
                        Spacer(Modifier.height(10.dp))
                        bootState.stages.forEach { stage ->
                            val (icon, color) = when (stage.status) {
                                BootStageStatus.OK -> Icons.Rounded.CheckCircle to LinuxEmerald
                                BootStageStatus.RUNNING -> Icons.Rounded.PlayArrow to BreezeCyan
                                BootStageStatus.WARN -> Icons.Rounded.WarningAmber to BreezeAmber
                                BootStageStatus.FAILED -> Icons.Rounded.ErrorOutline to BreezeCoral
                                BootStageStatus.SKIPPED, BootStageStatus.PENDING -> Icons.Rounded.Schedule to TextTertiary
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${stage.index}. ${stage.title}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = stage.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                StatusPill(
                                    text = stage.status.name,
                                    color = color,
                                    containerColor = color.copy(alpha = 0.14f)
                                )
                            }
                        }
                        if (!bootState.lastOutput.isNullOrBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text("Raw Boot Output", style = MaterialTheme.typography.labelMedium, color = BreezeCyan)
                            Spacer(Modifier.height(6.dp))
                            MonoCodeBlock(code = bootState.lastOutput, maxHeightDp = 190)
                        }
                    }
                }

                HonestyCallout(
                    title = "Shared Kernel Namespace Isolation (Not a Flashed Kernel)",
                    body = "Linux namespaces (mount, uts, ipc, pid, optional net/cgroup/user) provide real process & filesystem isolation using the existing Android kernel. Locked bootloaders still prevent flashing a separate custom kernel.",
                    accentColor = BreezeCyan,
                    containerColor = BreezeCyanContainer.copy(alpha = 0.35f)
                )
            }
        }

        // Namespace & Tooling Configuration
        item {
            Column(
                modifier = Modifier.widthIn(max = 920.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeader(
                    title = "Namespace & Hardware Binds",
                    subtitle = "unshare: ${driverReport?.unshareBinaryPath ?: "not visible"} · nsenter: ${driverReport?.nsenterBinaryPath ?: "not visible"}"
                )
                PlasmaCard {
                    if (driverReport != null && driverReport.supportedUnshareFlags.isNotEmpty()) {
                        Text(
                            text = "Detected unshare flags: ${driverReport.supportedUnshareFlags.joinToString(" ")}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = LinuxEmerald
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    OutlinedTextField(
                        value = namespaceConfig.hostname,
                        onValueChange = { v -> onUpdateNamespaceConfig { it.copy(hostname = v) } },
                        label = { Text("Isolated UTS Hostname") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BreezeCyan,
                            unfocusedBorderColor = PlasmaOutline
                        )
                    )
                    Spacer(Modifier.height(8.dp))
                    NsToggleRow("Mount Namespace (-m)", "Isolate Debian bind-mounts from Android (--make-rprivate)", namespaceConfig.useMountNs) { v ->
                        onUpdateNamespaceConfig { it.copy(useMountNs = v) }
                    }
                    NsToggleRow("PID Namespace (-p -f)", "Dedicated PID 1 inside container tree", namespaceConfig.usePidNs) { v ->
                        onUpdateNamespaceConfig { it.copy(usePidNs = v) }
                    }
                    NsToggleRow("UTS Namespace (-u)", "Separate hostname from Android", namespaceConfig.useUtsNs) { v ->
                        onUpdateNamespaceConfig { it.copy(useUtsNs = v) }
                    }
                    NsToggleRow("IPC Namespace (-i)", "Isolated SysV/POSIX IPC & semaphores", namespaceConfig.useIpcNs) { v ->
                        onUpdateNamespaceConfig { it.copy(useIpcNs = v) }
                    }
                    NsToggleRow("Network Namespace (-n)", "Isolate network stack (OFF = share Android Wi-Fi & DNS)", namespaceConfig.useNetNs) { v ->
                        onUpdateNamespaceConfig { it.copy(useNetNs = v) }
                    }
                    NsToggleRow("Cgroup Namespace (-C)", "Enable if kernel supports cgroup2 delegation", namespaceConfig.useCgroupNs) { v ->
                        onUpdateNamespaceConfig { it.copy(useCgroupNs = v) }
                    }
                    NsToggleRow("User Namespace (-U)", "Often disabled in Android kernels — leave OFF unless tested", namespaceConfig.useUserNs) { v ->
                        onUpdateNamespaceConfig { it.copy(useUserNs = v) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("DRIVER & DEVICE NODE BIND-MOUNTS", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                    NsToggleRow("Bind GPU & DRM (/dev/dri, kgsl, mali0)", "Expose host graphics acceleration nodes", namespaceConfig.bindDrmGpu) { v ->
                        onUpdateNamespaceConfig { it.copy(bindDrmGpu = v) }
                    }
                    NsToggleRow("Bind Framebuffer (/dev/graphics)", "Expose fb0 when present", namespaceConfig.bindFramebuffer) { v ->
                        onUpdateNamespaceConfig { it.copy(bindFramebuffer = v) }
                    }
                    NsToggleRow("Bind Audio (/dev/snd)", "Expose ALSA sound card nodes", namespaceConfig.bindAudioSnd) { v ->
                        onUpdateNamespaceConfig { it.copy(bindAudioSnd = v) }
                    }
                    NsToggleRow("Bind Touch & Input (/dev/input)", "Expose evdev input nodes for libinput", namespaceConfig.bindInputEvents) { v ->
                        onUpdateNamespaceConfig { it.copy(bindInputEvents = v) }
                    }
                    NsToggleRow("Mount POSIX SHM (/dev/shm)", "Required by X11, GTK, XFCE & Chromium", namespaceConfig.bindDevShm) { v ->
                        onUpdateNamespaceConfig { it.copy(bindDevShm = v) }
                    }
                    NsToggleRow("Start D-Bus System Bus", "Required for XFCE settings, Thunar & desktop IPC", namespaceConfig.startDbus) { v ->
                        onUpdateNamespaceConfig { it.copy(startDbus = v) }
                    }
                    NsToggleRow("Probe XFCE Display on Boot", "Checks native DRM/FB/X11 handoff (never starts VNC)", namespaceConfig.autoAttemptXfce) { v ->
                        onUpdateNamespaceConfig { it.copy(autoAttemptXfce = v) }
                    }
                }
            }
        }

        // Userspace Debian Driver Package Groups
        item {
            Column(
                modifier = Modifier.widthIn(max = 920.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeader(
                    title = "Debian ARM64 Userspace Drivers",
                    subtitle = "Install genuine Debian Mesa/Vulkan, Xorg, libinput, ALSA/PipeWire, and udev packages inside chroot"
                )
                driverGroups.forEach { group ->
                    PlasmaCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(group.categoryTag, style = MaterialTheme.typography.labelSmall, color = BreezeCyan)
                                Text(group.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            }
                            Icon(Icons.Rounded.DeveloperBoard, contentDescription = null, tint = BreezeCyan)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(group.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Spacer(Modifier.height(8.dp))
                        MonoCodeBlock(code = group.packages.joinToString(" "), maxHeightDp = 72)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onInstallDriverGroup(group) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (rootState.isGranted) BreezeCyan else PlasmaSurfaceHigh
                                )
                            ) {
                                Text(
                                    text = if (rootState.isGranted) "Install via APT" else "Needs Root",
                                    color = if (rootState.isGranted) PlasmaObsidian else TextPrimary
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    onPreviewScript(
                                        "install-${group.id}.sh",
                                        ScriptGenerator.installDriversScript(settings, group.packages)
                                    )
                                }
                            ) {
                                Icon(Icons.Rounded.Code, contentDescription = null)
                            }
                        }
                    }
                }
            }
        }

        // Real Hardware Driver Nodes
        item {
            Column(
                modifier = Modifier.widthIn(max = 920.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeader(
                    title = "Detected Kernel Driver Nodes",
                    subtitle = "${driverReport?.driverNodes?.size ?: 0} hardware interfaces inspected directly"
                )
                PlasmaCard {
                    driverReport?.driverNodes?.forEach { node ->
                        val (label, fg, bg) = when (node.availability) {
                            DriverAvailability.AVAILABLE -> Triple("VISIBLE", LinuxEmerald, LinuxEmeraldContainer)
                            DriverAvailability.ROOT_REQUIRED -> Triple("ROOT / DENIED", BreezeAmber, BreezeAmberContainer)
                            DriverAvailability.USERSPACE_PKG -> Triple("USERSPACE", BreezeCyan, BreezeCyanContainer)
                            DriverAvailability.NOT_FOUND -> Triple("ABSENT", TextTertiary, PlasmaSurfaceHigh)
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = PlasmaSurfaceHigh,
                            border = BorderStroke(1.dp, PlasmaOutline)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${node.subsystem} · ${node.name}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = TextPrimary)
                                    Text(node.devicePath, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = BreezeCyan)
                                    Text(node.details, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                Spacer(Modifier.width(8.dp))
                                StatusPill(label, fg, bg)
                            }
                        }
                    }
                }
            }
        }

        // Loaded Kernel Modules (/proc/modules)
        item {
            Column(
                modifier = Modifier.widthIn(max = 920.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeader(
                    title = "Loaded Kernel Modules (/proc/modules)",
                    subtitle = if (driverReport?.modulesReadable == true) {
                        "${driverReport.loadedModules.size} live module(s)"
                    } else {
                        "Unreadable in unprivileged sandbox"
                    }
                )
                PlasmaCard {
                    if (driverReport?.modulesReadable == true && driverReport.loadedModules.isNotEmpty()) {
                        OutlinedTextField(
                            value = moduleFilter,
                            onValueChange = { moduleFilter = it },
                            label = { Text("Filter kernel modules…") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BreezeCyan,
                                unfocusedBorderColor = PlasmaOutline
                            )
                        )
                        Spacer(Modifier.height(10.dp))
                        val shown = driverReport.loadedModules.filter {
                            moduleFilter.isBlank() || it.name.contains(moduleFilter, true)
                        }.take(60)
                        val table = shown.joinToString("\n") {
                            "${it.name.padEnd(22)} ${DeviceProbeEngine.formatBytes(it.sizeBytes).padStart(8)}  ref=${it.refCount}  [${it.state}]"
                        }
                        MonoCodeBlock(code = table.ifBlank { "No modules match '$moduleFilter'." }, maxHeightDp = 280)
                    } else {
                        Text(
                            "/proc/modules is restricted by SELinux in the unprivileged Android app sandbox. Grant KernelSU / root access and run `lsmod` in the Root Shell tab to inspect live kernel modules.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
