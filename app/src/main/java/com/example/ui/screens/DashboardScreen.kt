package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.TabletAndroid
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.BootSessionState
import com.example.data.model.DeviceReport
import com.example.data.model.ExecutionMode
import com.example.data.model.RootDetectionResult
import com.example.data.model.RootPermissionState
import com.example.data.model.StagedArtifact
import com.example.engine.DeviceProbeEngine
import com.example.ui.components.HonestyCallout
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
import com.example.ui.theme.DebianCrimson
import com.example.ui.theme.DebianCrimsonContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LinuxEmerald
import com.example.ui.theme.LinuxEmeraldContainer
import com.example.ui.theme.PlasmaObsidian
import com.example.ui.theme.PlasmaOutline
import com.example.ui.theme.PlasmaSurface
import com.example.ui.theme.PlasmaSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun DashboardScreen(
    report: DeviceReport?,
    rootState: RootDetectionResult,
    bootState: BootSessionState,
    artifacts: List<StagedArtifact>,
    onBootLinux: () -> Unit,
    onStopLinux: () -> Unit,
    onRequestRoot: () -> Unit,
    onNavigate: (AppDestination) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PlasmaObsidian),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Box(modifier = Modifier.widthIn(max = 920.dp)) {
                DashboardHeroBanner(
                    report = report,
                    rootState = rootState,
                    bootState = bootState,
                    onBootLinux = onBootLinux,
                    onStopLinux = onStopLinux,
                    onNavigate = onNavigate
                )
            }
        }

        item {
            Box(modifier = Modifier.widthIn(max = 920.dp)) {
                HonestyCallout(
                    title = "No PRoot · No Termux · No VNC · No Fake Desktop",
                    body = "Every metric below is probed directly from this device. NativeLinux never spoofs root, kernel capabilities, installation progress, or a running XFCE desktop, and never modifies /boot, /system, or bootloader locks.",
                    accentColor = BreezeCyan,
                    containerColor = BreezeCyanContainer.copy(alpha = 0.42f)
                )
            }
        }

        // Execution mode honesty matrix
        if (report != null) {
            item {
                Column(
                    modifier = Modifier.widthIn(max = 920.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(
                        title = "Execution Mode Reality Check",
                        subtitle = "Strict distinction between separate kernel boot, chroot, and unprivileged sandbox"
                    )
                    report.assessments.forEach { assessment ->
                        val (accent, container, icon) = when {
                            assessment.mode == ExecutionMode.SEPARATE_KERNEL ->
                                Triple(BreezeCoral, BreezeCoralContainer.copy(alpha = 0.5f), Icons.Rounded.ErrorOutline)
                            assessment.mode == ExecutionMode.CHROOT_ANDROID_KERNEL && assessment.available ->
                                Triple(LinuxEmerald, LinuxEmeraldContainer.copy(alpha = 0.5f), Icons.Rounded.CheckCircle)
                            assessment.mode == ExecutionMode.CHROOT_ANDROID_KERNEL ->
                                Triple(BreezeAmber, BreezeAmberContainer.copy(alpha = 0.5f), Icons.Rounded.WarningAmber)
                            else ->
                                Triple(DebianCrimson, DebianCrimsonContainer.copy(alpha = 0.45f), Icons.Rounded.Security)
                        }
                        PlasmaCard(
                            containerColor = PlasmaSurface,
                            borderColor = accent.copy(alpha = 0.45f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = assessment.mode.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = assessment.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                StatusPill(
                                    text = if (assessment.available && assessment.mode != ExecutionMode.UNPRIVILEGED_BLOCKED) "READY" else "BLOCKED",
                                    color = accent,
                                    containerColor = container
                                )
                            }
                            if (assessment.blockers.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                assessment.blockers.forEach { blocker ->
                                    Text(
                                        text = "• $blocker",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextTertiary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Real Telemetry Grid
            item {
                Column(
                    modifier = Modifier.widthIn(max = 920.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(
                        title = "Live Device Telemetry",
                        subtitle = "Measured directly from ${report.manufacturer} ${report.model}"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TelemetryTile(
                            title = "KERNEL",
                            value = report.kernelRelease,
                            detail = "Android ${report.androidVersion} (API ${report.sdkInt})",
                            icon = Icons.Rounded.Memory,
                            accent = BreezeCyan,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryTile(
                            title = "ARCHITECTURE",
                            value = report.supportedAbis.firstOrNull() ?: "Unknown",
                            detail = if (report.isArm64) "Native Debian arm64 OK" else "Incompatible ABI",
                            icon = Icons.Rounded.TabletAndroid,
                            accent = if (report.isArm64) LinuxEmerald else BreezeCoral,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TelemetryTile(
                            title = "RAM AVAILABLE",
                            value = DeviceProbeEngine.formatBytes(report.availableRamBytes),
                            detail = "of ${DeviceProbeEngine.formatBytes(report.totalRamBytes)} total",
                            icon = Icons.Rounded.Memory,
                            accent = BreezeCyan,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryTile(
                            title = "DATA STORAGE FREE",
                            value = DeviceProbeEngine.formatBytes(report.storage.dataAvailableBytes),
                            detail = "of ${DeviceProbeEngine.formatBytes(report.storage.dataTotalBytes)} total",
                            icon = Icons.Rounded.Storage,
                            accent = if (report.storage.isSufficientForDebianXfce) LinuxEmerald else BreezeAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    PlasmaCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Rounded.VpnKey, contentDescription = null, tint = if (rootState.isGranted) LinuxEmerald else BreezeAmber)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Root & SELinux Status",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Method: ${rootState.rootMethodLabel} · SELinux: ${report.seLinuxStatus}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                                if (rootState.lastError != null) {
                                    Text(
                                        text = rootState.lastError,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BreezeCoral
                                    )
                                }
                            }
                            if (!rootState.isGranted) {
                                Button(
                                    onClick = onRequestRoot,
                                    enabled = rootState.permissionState != RootPermissionState.CHECKING,
                                    modifier = Modifier.testTag("request_root_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = BreezeCyan)
                                ) {
                                    Text(if (rootState.permissionState == RootPermissionState.CHECKING) "Checking…" else "Request Root")
                                }
                            } else {
                                StatusPill("UID 0", LinuxEmerald, LinuxEmeraldContainer)
                            }
                        }
                    }
                }
            }
        }

        // Quick Module Navigation Grid (all pages reachable directly)
        item {
            Column(
                modifier = Modifier.widthIn(max = 920.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeader(
                    title = "Workstation Modules",
                    subtitle = "${artifacts.size} staged archive(s) in app-private downloads"
                )
                val pairs = AppDestination.entries.filter { it != AppDestination.DASHBOARD }.chunked(2)
                pairs.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { dest ->
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onNavigate(dest) }
                                    .testTag("dashboard_card_${dest.route}"),
                                shape = RoundedCornerShape(12.dp),
                                color = PlasmaSurface,
                                border = BorderStroke(1.dp, PlasmaOutline)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = dest.selectedIcon,
                                            contentDescription = null,
                                            tint = BreezeCyan,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = null,
                                            tint = TextTertiary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = dest.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = dest.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextTertiary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (rowItems.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardHeroBanner(
    report: DeviceReport?,
    rootState: RootDetectionResult,
    bootState: BootSessionState,
    onBootLinux: () -> Unit,
    onStopLinux: () -> Unit,
    onNavigate: (AppDestination) -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_kde_hero_banner)
    } else null

    Surface(
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, PlasmaOutline),
        color = PlasmaSurface
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        ) {
            AsyncImage(
                model = R.drawable.img_kde_hero_banner,
                contentDescription = "Dark geometric Linux console banner",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                PlasmaObsidian.copy(alpha = 0.94f),
                                PlasmaObsidian.copy(alpha = 0.72f),
                                Color.Transparent
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        text = if (report?.isTargetGalaxyTabA11 == true) "SM-X130 MATCH" else (report?.model ?: "SCANNING"),
                        color = BreezeCyan,
                        containerColor = BreezeCyanContainer.copy(alpha = 0.85f)
                    )
                    StatusPill(
                        text = when {
                            bootState.isRunning -> "NS PID ${bootState.activePid}"
                            rootState.isGranted -> "CHROOT CAPABLE"
                            else -> "SANDBOXED"
                        },
                        color = when {
                            bootState.isRunning || rootState.isGranted -> LinuxEmerald
                            else -> BreezeAmber
                        },
                        containerColor = when {
                            bootState.isRunning || rootState.isGranted -> LinuxEmeraldContainer.copy(alpha = 0.85f)
                            else -> BreezeAmberContainer.copy(alpha = 0.85f)
                        }
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "NativeLinux",
                        style = MaterialTheme.typography.displaySmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "Debian ARM64 · Namespaces · Drivers · XFCE Console",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!bootState.isRunning) {
                            Button(
                                onClick = {
                                    onNavigate(AppDestination.DRIVERS)
                                    onBootLinux()
                                },
                                modifier = Modifier.testTag("hero_boot_linux_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = BreezeCyan)
                            ) {
                                Text("Boot Linux")
                            }
                        } else {
                            Button(
                                onClick = onStopLinux,
                                modifier = Modifier.testTag("hero_stop_linux_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = BreezeCoral)
                            ) {
                                Text("Shutdown")
                            }
                        }
                        OutlinedButton(
                            onClick = { onNavigate(AppDestination.DRIVERS) },
                            modifier = Modifier.testTag("hero_drivers_button"),
                            border = BorderStroke(1.dp, PlasmaOutline)
                        ) {
                            Text("Drivers & NS", color = TextPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryTile(
    title: String,
    value: String,
    detail: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = PlasmaSurfaceHigh.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, PlasmaOutline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
