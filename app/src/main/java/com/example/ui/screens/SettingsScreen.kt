package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppSettings
import com.example.ui.components.PlasmaCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.BreezeCyan
import com.example.ui.theme.BreezeCyanContainer
import com.example.ui.theme.LinuxEmerald
import com.example.ui.theme.LinuxEmeraldContainer
import com.example.ui.theme.PlasmaObsidian
import com.example.ui.theme.PlasmaOutline
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onResetSettings: () -> Unit
) {
    var mirror by remember(settings.debianMirrorUrl) { mutableStateOf(settings.debianMirrorUrl) }
    var customUrl by remember(settings.customTarballUrl) { mutableStateOf(settings.customTarballUrl) }
    var chrootPath by remember(settings.chrootTargetPath) { mutableStateOf(settings.chrootTargetPath) }
    var linuxUser by remember(settings.linuxUsername) { mutableStateOf(settings.linuxUsername) }
    var dpi by remember(settings.displayDpi) { mutableFloatStateOf(settings.displayDpi.toFloat()) }
    var touchScale by remember(settings.touchScalingPercent) { mutableFloatStateOf(settings.touchScalingPercent.toFloat()) }
    var timeout by remember(settings.rootTimeoutSeconds) { mutableFloatStateOf(settings.rootTimeoutSeconds.toFloat()) }
    var savedFeedback by remember { mutableStateOf(false) }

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
                SectionHeader("Debian Distribution & Mirror")
                PlasmaCard {
                    Text("Release Channel", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("trixie", "bookworm", "testing").forEach { rel ->
                            FilterChip(
                                selected = settings.debianRelease == rel,
                                onClick = { onUpdateSettings { it.copy(debianRelease = rel) } },
                                label = { Text(rel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BreezeCyanContainer,
                                    selectedLabelColor = BreezeCyan
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = mirror,
                        onValueChange = { mirror = it; savedFeedback = false },
                        label = { Text("Debian APT Mirror URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BreezeCyan, unfocusedBorderColor = PlasmaOutline)
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customUrl,
                        onValueChange = { customUrl = it; savedFeedback = false },
                        label = { Text("Default Custom Rootfs Tarball URL (HTTPS)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BreezeCyan, unfocusedBorderColor = PlasmaOutline)
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = chrootPath,
                        onValueChange = { chrootPath = it; savedFeedback = false },
                        label = { Text("Target Chroot Path (locked under /data/local/)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BreezeCyan, unfocusedBorderColor = PlasmaOutline)
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = linuxUser,
                        onValueChange = { linuxUser = it; savedFeedback = false },
                        label = { Text("Default Debian Username (non-root)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BreezeCyan, unfocusedBorderColor = PlasmaOutline)
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Include xfce4-goodies", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Text("Adds extra panel plugins & utilities (larger install).", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Switch(
                            checked = settings.installXfceExtras,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(installXfceExtras = checked) } }
                        )
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier.widthIn(max = 920.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionHeader("Display & Touch Scaling (800×1340 Tablet Target)")
                PlasmaCard {
                    Text("XFCE Xft.dpi: ${dpi.toInt()}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Slider(
                        value = dpi,
                        onValueChange = { dpi = it; savedFeedback = false },
                        valueRange = 96f..300f,
                        colors = SliderDefaults.colors(thumbColor = BreezeCyan, activeTrackColor = BreezeCyan)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("Touch Control Scale: ${touchScale.toInt()}%", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Slider(
                        value = touchScale,
                        onValueChange = { touchScale = it; savedFeedback = false },
                        valueRange = 100f..200f,
                        colors = SliderDefaults.colors(thumbColor = BreezeCyan, activeTrackColor = BreezeCyan)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("Root Prompt / Command Timeout: ${timeout.toInt()} s", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Slider(
                        value = timeout,
                        onValueChange = { timeout = it; savedFeedback = false },
                        valueRange = 10f..120f,
                        colors = SliderDefaults.colors(thumbColor = BreezeCyan, activeTrackColor = BreezeCyan)
                    )
                }
            }
        }

        item {
            Column(
                modifier = Modifier.widthIn(max = 920.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionHeader("Root Safety & Partition Guards")
                PlasmaCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Confirm every privileged command", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = TextPrimary)
                            Text("Displays an auditable command preview before any su invocation.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Switch(
                            checked = settings.confirmEveryRootCommand,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(confirmEveryRootCommand = checked) } }
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    LockedGuardRow("Never modify /boot or recovery partitions")
                    LockedGuardRow("Never attempt bootloader unlocking")
                    LockedGuardRow("Never write to /system or /vendor")
                    LockedGuardRow("No PRoot, Termux, or VNC masquerading")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            onUpdateSettings {
                                it.copy(
                                    debianMirrorUrl = mirror,
                                    customTarballUrl = customUrl,
                                    chrootTargetPath = chrootPath,
                                    linuxUsername = linuxUser,
                                    displayDpi = dpi.toInt(),
                                    touchScalingPercent = touchScale.toInt(),
                                    rootTimeoutSeconds = timeout.toInt()
                                )
                            }
                            savedFeedback = true
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_save_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = BreezeCyan)
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (savedFeedback) "Saved ✓" else "Save Settings")
                    }
                    OutlinedButton(
                        onClick = {
                            onResetSettings()
                            savedFeedback = false
                        },
                        modifier = Modifier.testTag("settings_reset_button")
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Reset")
                    }
                }
            }
        }
    }
}

@Composable
private fun LockedGuardRow(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = LinuxEmerald)
            Text(text, style = MaterialTheme.typography.bodySmall, color = TextTertiary)
        }
        StatusPill("ENFORCED", LinuxEmerald, LinuxEmeraldContainer)
    }
}
