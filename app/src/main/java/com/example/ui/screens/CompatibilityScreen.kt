package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import com.example.data.model.CheckCategory
import com.example.data.model.CheckStatus
import com.example.data.model.DeviceReport
import com.example.data.model.RootDetectionResult
import com.example.ui.components.CheckStatusPill
import com.example.ui.components.HonestyCallout
import com.example.ui.components.MonoCodeBlock
import com.example.ui.components.PlasmaCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.BreezeAmber
import com.example.ui.theme.BreezeCoral
import com.example.ui.theme.BreezeCyan
import com.example.ui.theme.BreezeCyanContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LinuxEmerald
import com.example.ui.theme.PlasmaObsidian
import com.example.ui.theme.PlasmaSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun CompatibilityScreen(
    report: DeviceReport?,
    rootState: RootDetectionResult,
    isProbing: Boolean,
    onRefreshProbe: () -> Unit,
    onRequestRoot: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf<CheckCategory?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PlasmaObsidian),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (report == null) {
            item {
                PlasmaCard(modifier = Modifier.widthIn(max = 920.dp)) {
                    Text("Running live device & kernel probe…", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Reading Build info, /proc/version, /proc/filesystems, /proc/self/ns, StatFs, and DisplayManager.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            return@LazyColumn
        }

        // Summary Bar
        item {
            Column(
                modifier = Modifier.widthIn(max = 920.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val supported = report.checks.count { it.status == CheckStatus.SUPPORTED }
                val partial = report.checks.count { it.status == CheckStatus.PARTIAL }
                val blocked = report.checks.count { it.status == CheckStatus.BLOCKED || it.status == CheckStatus.UNSUPPORTED }
                val unknown = report.checks.count { it.status == CheckStatus.UNKNOWN }

                PlasmaCard {
                    Text(
                        text = "${report.manufacturer} ${report.model} (${report.deviceCode})",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Board: ${report.board} · Hardware: ${report.hardware} · Android ${report.androidVersion} (API ${report.sdkInt})",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryCount("OK", supported, LinuxEmerald, Modifier.weight(1f))
                        SummaryCount("PARTIAL", partial, BreezeAmber, Modifier.weight(1f))
                        SummaryCount("BLOCKED", blocked, BreezeCoral, Modifier.weight(1f))
                        SummaryCount("RESTRICT", unknown, BreezeCyan, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onRefreshProbe,
                            enabled = !isProbing,
                            modifier = Modifier.testTag("compat_rescan_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = BreezeCyan)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(Modifier.padding(start = 6.dp))
                            Text(if (isProbing) "Scanning…" else "Re-scan Device")
                        }
                        if (!rootState.isGranted) {
                            OutlinedButton(
                                onClick = onRequestRoot,
                                modifier = Modifier.testTag("compat_request_root_button")
                            ) {
                                Icon(Icons.Rounded.VpnKey, contentDescription = null, tint = BreezeAmber)
                                Spacer(Modifier.padding(start = 6.dp))
                                Text("Request Root", color = TextPrimary)
                            }
                        }
                    }
                }

                if (!report.isTargetGalaxyTabA11) {
                    HonestyCallout(
                        title = "Running on ${report.model} (Target profile: SM-X130)",
                        body = "Results reflect the actual hardware executing this app right now, not hardcoded Samsung Galaxy Tab A11 specs. On a rooted SM-X130 (Android 17, Linux 6.12, locked bootloader), expect Separate Kernel Boot = BLOCKED and Chroot = PARTIAL/READY once KernelSU grants UID 0.",
                        accentColor = BreezeAmber
                    )
                }

                // Category Filters
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All (${report.checks.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BreezeCyanContainer,
                            selectedLabelColor = BreezeCyan
                        )
                    )
                    CheckCategory.entries.forEach { cat ->
                        val count = report.checks.count { it.category == cat }
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text("${cat.label} ($count)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BreezeCyanContainer,
                                selectedLabelColor = BreezeCyan
                            )
                        )
                    }
                }
            }
        }

        val filtered = report.checks.filter { selectedCategory == null || it.category == selectedCategory }
        items(filtered, key = { it.id }) { check ->
            Box(modifier = Modifier.widthIn(max = 920.dp)) {
                PlasmaCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = check.category.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextTertiary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = check.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                        CheckStatusPill(check.status)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = check.actualValue,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = BreezeCyan
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = check.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Source: ${check.source}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                }
            }
        }

        // Raw kernel & filesystem details
        item {
            Column(
                modifier = Modifier.widthIn(max = 920.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeader("Raw Kernel & Filesystem Dump")
                PlasmaCard {
                    Text("/proc/version", style = MaterialTheme.typography.labelMedium, color = BreezeCyan)
                    Spacer(Modifier.height(6.dp))
                    MonoCodeBlock(code = report.kernelVersionRaw, maxHeightDp = 120)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "/proc/filesystems (${report.supportedFilesystems.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = BreezeCyan
                    )
                    Spacer(Modifier.height(6.dp))
                    MonoCodeBlock(
                        code = if (report.supportedFilesystems.isNotEmpty()) {
                            report.supportedFilesystems.joinToString(", ")
                        } else {
                            "Unreadable from unprivileged sandbox."
                        },
                        maxHeightDp = 120
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Boot & Root Evidence",
                        style = MaterialTheme.typography.labelMedium,
                        color = BreezeCyan
                    )
                    Spacer(Modifier.height(6.dp))
                    MonoCodeBlock(
                        code = buildString {
                            appendLine("bootloader: ${report.bootloaderLockStatus}")
                            appendLine("verifiedboot: ${report.verifiedBootState}")
                            appendLine("vbmeta: ${report.vbmetaState}")
                            appendLine("su_binaries: ${rootState.suBinaryPaths.ifEmpty { listOf("none visible") }}")
                            appendLine("kernelsu_indicators: ${rootState.kernelSuIndicators.ifEmpty { listOf("none visible") }}")
                            appendLine("namespaces: ${report.availableNamespaces.ifEmpty { listOf("restricted") }}")
                        }.trim(),
                        maxHeightDp = 180
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryCount(
    label: String,
    count: Int,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(PlasmaSurfaceHigh, MaterialTheme.shapes.small)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary
        )
    }
}
