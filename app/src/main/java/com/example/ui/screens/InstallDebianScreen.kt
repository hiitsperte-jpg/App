package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import com.example.data.model.InstallStepState
import com.example.data.model.RootDetectionResult
import com.example.data.model.RootfsPreset
import com.example.data.model.StagedArtifact
import com.example.engine.DeviceProbeEngine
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
import com.example.ui.theme.PlasmaSurface
import com.example.ui.theme.PlasmaSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun InstallDebianScreen(
    settings: AppSettings,
    report: DeviceReport?,
    rootState: RootDetectionResult,
    presets: List<RootfsPreset>,
    selectedPreset: RootfsPreset,
    installState: InstallStepState,
    artifacts: List<StagedArtifact>,
    onSelectPreset: (RootfsPreset) -> Unit,
    onStartDownload: (url: String, expectedSha256: String) -> Unit,
    onImportLocalUri: (uri: android.net.Uri, expectedSha256: String) -> Unit,
    onCancelInstall: () -> Unit,
    onGenerateScripts: () -> Unit,
    onPreviewScript: (title: String, script: String) -> Unit,
    onRunStageRootfs: (artifactPath: String) -> Unit,
    onRunMountChroot: () -> Unit,
    onRunAptXfce: () -> Unit
) {
    var urlInput by remember(selectedPreset.id, settings.customTarballUrl) {
        mutableStateOf(
            if (selectedPreset.id == "custom-https") settings.customTarballUrl else selectedPreset.url
        )
    }
    var shaInput by remember(settings.expectedSha256) {
        mutableStateOf(settings.expectedSha256)
    }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportLocalUri(uri, shaInput)
        }
    }

    val isRunning = installState is InstallStepState.Running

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
                    title = "Real HTTPS Download & SHA-256 Verification",
                    body = "Files are streamed straight to app-private storage with real byte counters and SHA-256 hashing. Extraction into ${settings.chrootTargetPath} runs ONLY after you grant legitimate root and confirm the script preview.",
                    accentColor = BreezeCyan,
                    containerColor = BreezeCyanContainer.copy(alpha = 0.42f)
                )

                // Preset Picker
                PlasmaCard {
                    SectionHeader(
                        title = "1. Choose Debian ARM64 Source",
                        subtitle = "Release channel: ${settings.debianRelease} · Free space: ${DeviceProbeEngine.formatBytes(report?.storage?.dataAvailableBytes ?: 0L)}"
                    )
                    Spacer(Modifier.height(10.dp))
                    presets.forEach { preset ->
                        val selected = preset.id == selectedPreset.id
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable { onSelectPreset(preset) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) BreezeCyanContainer.copy(alpha = 0.45f) else PlasmaSurfaceHigh,
                            border = BorderStroke(1.dp, if (selected) BreezeCyan else PlasmaOutline)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RadioButton(selected = selected, onClick = { onSelectPreset(preset) })
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(preset.label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = TextPrimary)
                                    Text(preset.notes, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("HTTPS Tarball / Image URL") },
                        placeholder = { Text("https://deb.debian.org/...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rootfs_url_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BreezeCyan,
                            unfocusedBorderColor = PlasmaOutline
                        )
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = shaInput,
                        onValueChange = { shaInput = it },
                        label = { Text("Expected SHA-256 Checksum (optional but recommended)") },
                        placeholder = { Text("64-character hex digest from SHA256SUMS") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rootfs_sha256_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BreezeCyan,
                            unfocusedBorderColor = PlasmaOutline
                        )
                    )
                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onStartDownload(urlInput, shaInput) },
                            enabled = !isRunning && urlInput.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("download_rootfs_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = BreezeCyan)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Download & Hash")
                        }
                        OutlinedButton(
                            onClick = {
                                openDocLauncher.launch(arrayOf("*/*"))
                            },
                            enabled = !isRunning,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_local_tarball_button")
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Import Local")
                        }
                    }
                    if (isRunning) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onCancelInstall,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Cancel, contentDescription = null, tint = BreezeCoral)
                            Spacer(Modifier.width(6.dp))
                            Text("Cancel Transfer", color = BreezeCoral)
                        }
                    }
                }
            }
        }

        // Live Progress / Status Panel
        item {
            Box(modifier = Modifier.widthIn(max = 920.dp)) {
                PlasmaCard(
                    borderColor = when (installState) {
                        is InstallStepState.Completed -> LinuxEmerald.copy(alpha = 0.5f)
                        is InstallStepState.Failed -> BreezeCoral.copy(alpha = 0.5f)
                        is InstallStepState.Running -> BreezeCyan.copy(alpha = 0.5f)
                        else -> PlasmaOutline
                    }
                ) {
                    SectionHeader(title = "2. Real Transfer & Checksum Status")
                    Spacer(Modifier.height(8.dp))
                    when (installState) {
                        InstallStepState.Idle -> {
                            Text(
                                "Idle. No download or extraction is currently running.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        is InstallStepState.Running -> {
                            Text(installState.stage, style = MaterialTheme.typography.titleSmall, color = BreezeCyan)
                            Spacer(Modifier.height(6.dp))
                            if (installState.progress != null) {
                                LinearProgressIndicator(
                                    progress = { installState.progress },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = BreezeCyan
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = BreezeCyan
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(installState.detail, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        is InstallStepState.Completed -> {
                            StatusPill("VERIFIED / DONE", LinuxEmerald, LinuxEmeraldContainer, Icons.Rounded.CheckCircle)
                            Spacer(Modifier.height(6.dp))
                            Text(installState.summary, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            if (!installState.sha256.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                MonoCodeBlock(code = "SHA-256: ${installState.sha256}\nPath: ${installState.artifactPath}", maxHeightDp = 90)
                            }
                        }
                        is InstallStepState.Failed -> {
                            StatusPill("FAILED: ${installState.stage}", BreezeCoral, BreezeCoralContainer)
                            Spacer(Modifier.height(6.dp))
                            MonoCodeBlock(code = installState.reason, maxHeightDp = 130)
                        }
                        InstallStepState.Cancelled -> {
                            StatusPill("CANCELLED", BreezeAmber, BreezeAmberContainer)
                            Spacer(Modifier.height(4.dp))
                            Text("Transfer cancelled by user. Partial .part file removed.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }
        }

        // Staged Artifacts List
        item {
            Column(
                modifier = Modifier.widthIn(max = 920.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeader(
                    title = "3. Downloaded / Imported Archives",
                    subtitle = "App-private storage (${artifacts.size} file(s))"
                )
                if (artifacts.isEmpty()) {
                    PlasmaCard {
                        Text(
                            "No Debian archives staged yet. Download from an official HTTPS URL or import a local rootfs tarball via the Android document picker.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                } else {
                    artifacts.forEach { artifact ->
                        PlasmaCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(artifact.fileName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = TextPrimary)
                                    Text(DeviceProbeEngine.formatBytes(artifact.sizeBytes), style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                                }
                                StatusPill(
                                    text = when (artifact.checksumMatched) {
                                        true -> "SHA OK"
                                        false -> "MISMATCH"
                                        null -> "HASHED"
                                    },
                                    color = when (artifact.checksumMatched) {
                                        true -> LinuxEmerald
                                        false -> BreezeCoral
                                        null -> BreezeCyan
                                    },
                                    containerColor = when (artifact.checksumMatched) {
                                        true -> LinuxEmeraldContainer
                                        false -> BreezeCoralContainer
                                        null -> BreezeCyanContainer
                                    },
                                    icon = Icons.Rounded.VerifiedUser
                                )
                            }
                            if (artifact.sha256 != null) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = artifact.sha256,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = { onRunStageRootfs(artifact.absolutePath) },
                                enabled = artifact.checksumMatched != false,
                                modifier = Modifier.testTag("stage_rootfs_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = if (rootState.isGranted) BreezeCyan else PlasmaSurfaceHigh)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (rootState.isGranted) "Stage to Chroot (Root)" else "Requires Root to Extract")
                            }
                        }
                    }
                }
            }
        }

        // Transparent Script Bundle & Chroot Setup
        item {
            Column(
                modifier = Modifier.widthIn(max = 920.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeader(
                    title = "4. Auditable Provisioning Scripts",
                    subtitle = "Inspect every privileged command before execution. systemd PID 1 is NOT forced onto Android init."
                )
                val latestPath = artifacts.firstOrNull()?.absolutePath ?: "/path/to/debian-arm64-rootfs.tar.xz"
                PlasmaCard {
                    ScriptActionRow(
                        label = "Prepare Rootfs Script",
                        subtitle = "Extracts tarball safely under /data/local/",
                        onPreview = { onPreviewScript("prepare-rootfs.sh", ScriptGenerator.prepareRootfsScript(latestPath, settings)) }
                    )
                    Spacer(Modifier.height(8.dp))
                    ScriptActionRow(
                        label = "Mount Chroot Script",
                        subtitle = "Bind-mounts /dev, devpts, /proc, /sys, tmpfs",
                        onPreview = { onPreviewScript("mount-chroot.sh", ScriptGenerator.mountChrootScript(settings)) }
                    )
                    Spacer(Modifier.height(8.dp))
                    ScriptActionRow(
                        label = "Configure APT & XFCE Script",
                        subtitle = "Sets ${settings.debianRelease} sources.list, user '${settings.linuxUsername}', xfce4 & lightdm",
                        onPreview = { onPreviewScript("configure-apt-xfce.sh", ScriptGenerator.configureAptAndXfceScript(settings)) }
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onGenerateScripts,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("generate_scripts_button")
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Save Scripts")
                        }
                        Button(
                            onClick = onRunMountChroot,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = BreezeCyan)
                        ) {
                            Text("Mount Chroot")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = onRunAptXfce,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = PlasmaSurfaceHigh)
                    ) {
                        Text("Run APT & Install XFCE (Root Chroot)", color = TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScriptActionRow(
    label: String,
    subtitle: String,
    onPreview: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPreview),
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
                Text(label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium), color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Spacer(Modifier.width(8.dp))
            StatusPill("INSPECT", BreezeCyan, BreezeCyanContainer)
        }
    }
}
