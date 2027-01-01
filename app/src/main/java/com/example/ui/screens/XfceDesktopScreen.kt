package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TouchApp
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AppSettings
import com.example.data.model.DeviceReport
import com.example.data.model.RootDetectionResult
import com.example.engine.ScriptGenerator
import com.example.ui.components.HonestyCallout
import com.example.ui.components.MonoCodeBlock
import com.example.ui.components.PlasmaCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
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
fun XfceDesktopScreen(
    settings: AppSettings,
    report: DeviceReport?,
    rootState: RootDetectionResult,
    lastAttemptOutput: String?,
    onAttemptLaunch: () -> Unit,
    onInstallXfcePackages: () -> Unit,
    onPreviewScript: (title: String, script: String) -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_xfce_wallpaper)
    } else null

    val display = report?.displayProbe
    val hasDirectDisplay = display != null && (display.x11Sockets.isNotEmpty() || display.waylandSockets.isNotEmpty() || display.drmNodes.isNotEmpty())

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PlasmaObsidian),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier.widthIn(max = 920.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HonestyCallout(
                    title = "Desktop Session Not Running — No Simulated XFCE or VNC",
                    body = "NativeLinux will NEVER render a fake taskbar/window mockup or start VNC pretending to be native Linux. This screen probes real DRM/framebuffer/X11/Wayland interfaces and launches genuine startxfce4 inside your root chroot when hardware display handoff exists.",
                    accentColor = BreezeAmber
                )

                // Wallpaper Asset Preview (clearly labeled as static wallpaper asset, NOT running desktop)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, PlasmaOutline)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    ) {
                        AsyncImage(
                            model = R.drawable.img_xfce_wallpaper,
                            contentDescription = "Planned Debian XFCE desktop wallpaper asset",
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            PlasmaObsidian.copy(alpha = 0.2f),
                                            PlasmaObsidian.copy(alpha = 0.85f)
                                        )
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusPill("WALLPAPER ASSET ONLY", BreezeCyan, BreezeCyanContainer.copy(alpha = 0.88f))
                            StatusPill("SESSION STOPPED", BreezeCoral, BreezeCoralContainer.copy(alpha = 0.88f))
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp)
                        ) {
                            Text(
                                text = "XFCE 4 · LightDM Target Profile",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = if (display != null) {
                                    "Panel: ${display.widthPx}×${display.heightPx} @ ${display.refreshRateHz.toInt()}Hz · Target DPI: ${settings.displayDpi} · Touch scale: ${settings.touchScalingPercent}%"
                                } else {
                                    "Target DPI: ${settings.displayDpi} · Touch scale: ${settings.touchScalingPercent}%"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Live Display Backend Probe
        item {
            Column(
                modifier = Modifier.widthIn(max = 920.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeader(
                    title = "Native Display Handoff Probe",
                    subtitle = "Checked directly on /dev/dri, /dev/graphics, GPU nodes, and local sockets"
                )
                PlasmaCard {
                    DisplayProbeRow("DRM / KMS (/dev/dri)", display?.drmNodes?.joinToString().orEmpty().ifBlank { "None visible" }, display?.drmNodes?.isNotEmpty() == true)
                    Spacer(Modifier.height(8.dp))
                    DisplayProbeRow("Framebuffer (/dev/graphics)", display?.fbNodes?.joinToString().orEmpty().ifBlank { "None visible" }, display?.fbNodes?.isNotEmpty() == true)
                    Spacer(Modifier.height(8.dp))
                    DisplayProbeRow("GPU Device Nodes", display?.gpuNodes?.joinToString().orEmpty().ifBlank { "None visible" }, display?.gpuNodes?.isNotEmpty() == true)
                    Spacer(Modifier.height(8.dp))
                    DisplayProbeRow("Local X11 Sockets", display?.x11Sockets?.joinToString().orEmpty().ifBlank { "None" }, display?.x11Sockets?.isNotEmpty() == true)
                    Spacer(Modifier.height(8.dp))
                    DisplayProbeRow("Local Wayland Sockets", display?.waylandSockets?.joinToString().orEmpty().ifBlank { "None" }, display?.waylandSockets?.isNotEmpty() == true)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = display?.nativeDisplayHandoffExplanation ?: "Run a device probe first.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Genuine Session Launch Controls
        item {
            Column(
                modifier = Modifier.widthIn(max = 920.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeader("Real Session Controller")
                PlasmaCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onAttemptLaunch,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("attempt_xfce_launch_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (rootState.isGranted && hasDirectDisplay) BreezeCyan else PlasmaSurfaceHigh
                            )
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Launch startxfce4", color = if (rootState.isGranted && hasDirectDisplay) PlasmaObsidian else TextPrimary)
                        }
                        OutlinedButton(
                            onClick = {
                                onPreviewScript("start-xfce.sh", ScriptGenerator.startXfceSessionScript(settings))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Inspect Script")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onInstallXfcePackages,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Install / Repair XFCE + LightDM via APT (Root Chroot)")
                    }
                    if (!lastAttemptOutput.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text("Last Session Output", style = MaterialTheme.typography.labelMedium, color = BreezeCyan)
                        Spacer(Modifier.height(6.dp))
                        MonoCodeBlock(code = lastAttemptOutput, maxHeightDp = 180)
                    }
                }
            }
        }

        // Configured Debian XFCE Component Profile
        item {
            Column(
                modifier = Modifier.widthIn(max = 920.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeader(
                    title = "Configured XFCE Stack",
                    subtitle = "Packages installed by configure-apt-xfce.sh (real Debian ARM64 packages)"
                )
                PlasmaCard {
                    ComponentItem(Icons.Rounded.DesktopWindows, "xfce4-panel & Applications Menu", "Top panel configured for touch targets (${settings.touchScalingPercent}% scale).")
                    Spacer(Modifier.height(10.dp))
                    ComponentItem(Icons.Rounded.Folder, "Thunar File Manager", "Lightweight native ARM64 GTK file manager.")
                    Spacer(Modifier.height(10.dp))
                    ComponentItem(Icons.Rounded.Terminal, "xfce4-terminal", "Hardware-independent Debian terminal emulator.")
                    Spacer(Modifier.height(10.dp))
                    ComponentItem(Icons.Rounded.Settings, "xfce4-settings & xfwm4", "Window management & DPI (${settings.displayDpi}) via ~/.Xresources.")
                    Spacer(Modifier.height(10.dp))
                    ComponentItem(Icons.Rounded.TouchApp, "LightDM Display Manager", "Installed for seat management; note systemd PID 1 conflicts with Android init.")
                }
            }
        }
    }
}

@Composable
private fun DisplayProbeRow(label: String, value: String, available: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = TextPrimary)
            Text(value, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
        StatusPill(
            text = if (available) "PRESENT" else "ABSENT",
            color = if (available) LinuxEmerald else TextTertiary,
            containerColor = if (available) LinuxEmeraldContainer else PlasmaSurfaceHigh
        )
    }
}

@Composable
private fun ComponentItem(icon: ImageVector, title: String, subtitle: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = BreezeCyan, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}
