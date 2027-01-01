package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.LogEntryEntity
import com.example.data.model.LogCategory
import com.example.data.model.LogSeverity
import com.example.ui.components.MonoCodeBlock
import com.example.ui.components.PlasmaCard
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogsScreen(
    logs: List<LogEntryEntity>,
    onClearLogs: () -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedSeverity by remember { mutableStateOf<LogSeverity?>(null) }
    var selectedCategory by remember { mutableStateOf<LogCategory?>(null) }
    var detailEntry by remember { mutableStateOf<LogEntryEntity?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val timeFormat = remember { SimpleDateFormat("HH:mm:ss.SSS", Locale.US) }
    val fullFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US) }

    val filtered = remember(logs, searchQuery, selectedSeverity, selectedCategory) {
        logs.filter { entry ->
            (selectedSeverity == null || entry.severity == selectedSeverity?.name) &&
                (selectedCategory == null || entry.category == selectedCategory?.name) &&
                (searchQuery.isBlank() ||
                    entry.title.contains(searchQuery, true) ||
                    entry.message.contains(searchQuery, true) ||
                    entry.category.contains(searchQuery, true))
        }
    }

    if (detailEntry != null) {
        val entry = detailEntry!!
        AlertDialog(
            onDismissRequest = { detailEntry = null },
            containerColor = PlasmaSurfaceHigh,
            title = { Text(entry.title, style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${fullFormat.format(Date(entry.timestampMs))} · ${entry.category} · ${entry.severity}",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = BreezeCyan
                    )
                    MonoCodeBlock(code = entry.message, maxHeightDp = 280)
                }
            },
            confirmButton = {
                Button(onClick = { detailEntry = null }) { Text("Close") }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = PlasmaSurfaceHigh,
            title = { Text("Clear Persistent Logs?") },
            text = { Text("Removes all stored diagnostic and installation log entries from Room SQLite.", color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        onClearLogs()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BreezeCoral)
                ) { Text("Clear All") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PlasmaObsidian)
    ) {
        // Filter Toolbar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search logs…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("logs_search_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BreezeCyan,
                        unfocusedBorderColor = PlasmaOutline
                    )
                )
                IconButton(
                    onClick = {
                        val export = filtered.joinToString("\n") {
                            "[${fullFormat.format(Date(it.timestampMs))}] [${it.severity}] [${it.category}] ${it.title}\n${it.message}"
                        }.ifBlank { "No logs matching filter." }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "NativeLinux Logs")
                            putExtra(Intent.EXTRA_TEXT, export)
                        }
                        context.startActivity(Intent.createChooser(intent, "Export NativeLinux Logs"))
                    },
                    modifier = Modifier.testTag("logs_export_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Export logs", tint = BreezeCyan)
                }
                IconButton(
                    onClick = { showClearConfirm = true },
                    modifier = Modifier.testTag("logs_clear_button")
                ) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear logs", tint = TextSecondary)
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedSeverity == null,
                    onClick = { selectedSeverity = null },
                    label = { Text("All (${logs.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BreezeCyanContainer,
                        selectedLabelColor = BreezeCyan
                    )
                )
                LogSeverity.entries.forEach { sev ->
                    FilterChip(
                        selected = selectedSeverity == sev,
                        onClick = { selectedSeverity = if (selectedSeverity == sev) null else sev },
                        label = { Text(sev.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BreezeCyanContainer,
                            selectedLabelColor = BreezeCyan
                        )
                    )
                }
                LogCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text(cat.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BreezeCyanContainer,
                            selectedLabelColor = BreezeCyan
                        )
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (filtered.isEmpty()) {
                item {
                    PlasmaCard(modifier = Modifier.widthIn(max = 920.dp)) {
                        Text("No matching log entries.", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Real device probes, checksums, root prompts, shell executions, and recovery sweeps are recorded persistently here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { entry ->
                    val (fg, bg) = when (entry.severity) {
                        LogSeverity.OK.name -> LinuxEmerald to LinuxEmeraldContainer
                        LogSeverity.WARN.name -> BreezeAmber to BreezeAmberContainer
                        LogSeverity.ERROR.name -> BreezeCoral to BreezeCoralContainer
                        else -> BreezeCyan to BreezeCyanContainer
                    }
                    Box(modifier = Modifier.widthIn(max = 920.dp)) {
                        PlasmaCard(
                            modifier = Modifier.clickable { detailEntry = entry }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusPill(entry.severity, fg, bg)
                                    Text(
                                        entry.category,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextTertiary
                                    )
                                }
                                Text(
                                    timeFormat.format(Date(entry.timestampMs)),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextTertiary
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                entry.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = TextPrimary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                entry.message,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
