package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.data.model.DeviceReport
import com.example.engine.DeviceProbeEngine
import com.example.engine.IntegrityReport
import com.example.engine.ScriptGenerator
import com.example.ui.components.MonoCodeBlock
import com.example.ui.components.PlasmaCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.BreezeAmber
import com.example.ui.theme.BreezeAmberContainer
import com.example.ui.theme.BreezeCoral
import com.example.ui.theme.BreezeCoralContainer
import com.example.ui.theme.BreezeCyan
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LinuxEmerald
import com.example.ui.theme.LinuxEmeraldContainer
import com.example.ui.theme.PlasmaObsidian
import com.example.ui.theme.PlasmaSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun StorageScreen(
    settings: AppSettings,
    report: DeviceReport?,
    integrity: IntegrityReport?,
    lastRecoveryMessage: String?,
    onSafeUnmount: () -> Unit,
    onClearLocalCache: () -> Unit,
    onRemoveRootInstall: () -> Unit,
    onPreviewScript: (title: String, script: String) -> Unit
) {
    var showClearCacheConfirm by remember { mutableStateOf(false) }

    if (showClearCacheConfirm) {
        AlertDialog(
            onDismissRequest = { showClearCacheConfirm = false },
            containerColor = PlasmaSurfaceHigh,
            title = { Text("Clear Local Cache & Scripts?") },
            text = {
                Text(
                    "Deletes downloaded archives and generated shell scripts inside app-private storage only. Android data and root chroot files are untouched.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearCacheConfirm = false
                        onClearLocalCache()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BreezeCoral)
                ) { Text("Clear Cache") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showClearCacheConfirm = false }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PlasmaObsidian),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val storage = report?.storage

        // Real Data Partition Bar
        item {
            Column(
                modifier = Modifier.widthIn(max = 920.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionHeader("Storage Breakdown", "Measured via StatFs and app-private directory walk")
                PlasmaCard {
                    if (storage != null) {
                        val used = (storage.dataTotalBytes - storage.dataAvailableBytes).coerceAtLeast(0L)
                        val fraction = if (storage.dataTotalBytes > 0L) {
                            (used.toFloat() / storage.dataTotalBytes.toFloat()).coerceIn(0f, 1f)
                        } else 0f

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("/data Partition", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            StatusPill(
                                text = if (storage.isSufficientForDebianXfce) "SUFFICIENT (>=6 GB)" else "LOW SPACE",
                                color = if (storage.isSufficientForDebianXfce) LinuxEmerald else BreezeAmber,
                                containerColor = if (storage.isSufficientForDebianXfce) LinuxEmeraldContainer else BreezeAmberContainer
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp),
                            color = if (fraction > 0.88f) BreezeCoral else BreezeCyan,
                            trackColor = PlasmaSurfaceHigh
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Used: ${DeviceProbeEngine.formatBytes(used)}", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text("Free: ${DeviceProbeEngine.formatBytes(storage.dataAvailableBytes)}", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = LinuxEmerald)
                        }

                        Spacer(Modifier.height(14.dp))
                        StorageRow("App-private files", DeviceProbeEngine.formatBytes(storage.appFilesBytes))
                        StorageRow("Downloaded archives", DeviceProbeEngine.formatBytes(storage.downloadCacheBytes))
                        StorageRow("Persistent logs DB", DeviceProbeEngine.formatBytes(storage.logDbBytes))
                        StorageRow(
                            "Root chroot (${storage.chrootTargetPath})",
                            when {
                                !storage.chrootDirExists -> "Not present / unreadable"
                                storage.chrootSizeBytes != null -> DeviceProbeEngine.formatBytes(storage.chrootSizeBytes)
                                else -> "Exists (root required to measure)"
                            }
                        )
                        StorageRow("Staged scripts", "${integrity?.stagingScriptsCount ?: 0} file(s)")
                    } else {
                        Text("Scanning storage partitions…", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }

        // Recovery Console
        item {
            Column(
                modifier = Modifier.widthIn(max = 920.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionHeader("Recovery & Safe Unmount", "Stop Linux processes, unmount cleanly, and preserve Android data")
                PlasmaCard {
                    if (integrity != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = LinuxEmerald)
                            Text(
                                text = "Android Data Integrity Guard Active",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = LinuxEmerald
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = integrity.androidDataPreservedNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(12.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onSafeUnmount,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("recovery_unmount_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = BreezeCyan)
                        ) {
                            Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Stop & Unmount")
                        }
                        OutlinedButton(
                            onClick = {
                                onPreviewScript("unmount-recovery.sh", ScriptGenerator.unmountRecoveryScript(settings))
                            }
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = null)
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showClearCacheConfirm = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("clear_cache_button")
                        ) {
                            Icon(Icons.Rounded.CleaningServices, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Clear App Cache")
                        }
                        Button(
                            onClick = onRemoveRootInstall,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("remove_root_install_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = BreezeCoralContainer)
                        ) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = BreezeCoral)
                            Spacer(Modifier.width(6.dp))
                            Text("Remove Chroot", color = BreezeCoral)
                        }
                    }

                    if (!lastRecoveryMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text("Last Recovery Output", style = MaterialTheme.typography.labelMedium, color = BreezeCyan)
                        Spacer(Modifier.height(6.dp))
                        MonoCodeBlock(code = lastRecoveryMessage, maxHeightDp = 160)
                    }
                }
            }
        }

        // Active /proc/mounts
        item {
            Column(
                modifier = Modifier.widthIn(max = 920.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val related = report?.activeMounts?.filter { it.isLinuxChrootRelated }.orEmpty()
                val sample = report?.activeMounts?.take(25).orEmpty()
                SectionHeader(
                    title = "Active Mounts (/proc/mounts)",
                    subtitle = "${related.size} Debian/chroot mount(s) · ${report?.activeMounts?.size ?: 0} total readable"
                )
                PlasmaCard {
                    val toShow = if (related.isNotEmpty()) related else sample
                    if (toShow.isEmpty()) {
                        Text(
                            "/proc/mounts is not readable from the current sandbox context.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    } else {
                        val formatted = toShow.joinToString("\n") { "${it.mountPoint} (${it.fsType}) <- ${it.device}" }
                        MonoCodeBlock(code = formatted, maxHeightDp = 260)
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary, modifier = Modifier.weight(1f))
        Text(value, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
    }
}
