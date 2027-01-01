package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.data.model.RootDetectionResult
import com.example.data.model.TerminalContext
import com.example.data.model.TerminalLine
import com.example.data.model.TerminalStream
import com.example.ui.theme.BreezeAmber
import com.example.ui.theme.BreezeCoral
import com.example.ui.theme.BreezeCyan
import com.example.ui.theme.BreezeCyanContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LinuxEmerald
import com.example.ui.theme.PlasmaObsidian
import com.example.ui.theme.PlasmaOutline
import com.example.ui.theme.PlasmaSurfaceLow
import com.example.ui.theme.PlasmaVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun TerminalScreen(
    context: TerminalContext,
    rootState: RootDetectionResult,
    lines: List<TerminalLine>,
    history: List<String>,
    isBusy: Boolean,
    onSelectContext: (TerminalContext) -> Unit,
    onExecuteCommand: (String) -> Unit,
    onClear: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    val quickCommands = remember(context) {
        when (context) {
            TerminalContext.ANDROID_SH -> listOf(
                "uname -a",
                "id",
                "getenforce",
                "cat /proc/version",
                "df -h",
                "free -h",
                "ls -la /proc/self/ns",
                "cat /proc/filesystems"
            )
            TerminalContext.ROOT_SH -> listOf(
                "id",
                "getenforce",
                "ls -la /data/local/nativelinux",
                "mount | grep nativelinux || true",
                "ls -la /dev/dri /dev/graphics 2>&1"
            )
            TerminalContext.DEBIAN_CHROOT -> listOf(
                "cat /etc/os-release",
                "dpkg --print-architecture",
                "uname -r",
                "which startxfce4 lightdm apt",
                "whoami"
            )
        }
    }

    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) {
            listState.animateScrollToItem(lines.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PlasmaObsidian)
            .imePadding()
    ) {
        // Context switcher bar
        Surface(
            color = PlasmaSurfaceLow,
            border = BorderStroke(1.dp, PlasmaOutline)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TerminalContext.entries.forEach { ctx ->
                            val selected = ctx == context
                            val locked = ctx != TerminalContext.ANDROID_SH && !rootState.isGranted
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectContext(ctx) },
                                label = {
                                    Text(
                                        text = if (locked) "${ctx.label} (no root)" else ctx.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BreezeCyanContainer,
                                    selectedLabelColor = BreezeCyan
                                )
                            )
                        }
                    }
                    Row {
                        IconButton(
                            onClick = {
                                val fullText = lines.joinToString("\n") { it.text }
                                clipboard.setText(AnnotatedString(fullText))
                            },
                            modifier = Modifier.testTag("terminal_copy_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy terminal output", tint = TextSecondary)
                        }
                        IconButton(
                            onClick = onClear,
                            modifier = Modifier.testTag("terminal_clear_button")
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear terminal output", tint = TextSecondary)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickCommands.forEach { qCmd ->
                        AssistChip(
                            onClick = { input = qCmd },
                            label = {
                                Text(
                                    qCmd,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
            }
        }

        // Terminal Scrollback
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(PlasmaVoid),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(lines, key = { it.id }) { line ->
                val color = when (line.stream) {
                    TerminalStream.COMMAND -> BreezeCyan
                    TerminalStream.STDOUT -> TextPrimary
                    TerminalStream.STDERR -> BreezeCoral
                    TerminalStream.SYSTEM -> BreezeAmber
                }
                Text(
                    text = line.text,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = if (line.stream == TerminalStream.COMMAND) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    color = color
                )
            }
        }

        // History strip
        if (history.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PlasmaSurfaceLow)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("History:", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                history.take(8).forEach { h ->
                    AssistChip(
                        onClick = { input = h },
                        label = {
                            Text(
                                h.take(28),
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                }
            }
        }

        // Command input bar
        Surface(
            color = PlasmaSurfaceLow,
            border = BorderStroke(1.dp, PlasmaOutline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = context.promptPrefix,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelMedium,
                    color = when (context) {
                        TerminalContext.ANDROID_SH -> LinuxEmerald
                        TerminalContext.ROOT_SH -> BreezeCoral
                        TerminalContext.DEBIAN_CHROOT -> BreezeCyan
                    }
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Enter shell command…", style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        color = TextPrimary
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (input.isNotBlank() && !isBusy) {
                                onExecuteCommand(input)
                                input = ""
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("terminal_command_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BreezeCyan,
                        unfocusedBorderColor = PlasmaOutline
                    )
                )
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = BreezeCyan
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = BreezeCyan
                    ) {
                        IconButton(
                            onClick = {
                                if (input.isNotBlank()) {
                                    onExecuteCommand(input)
                                    input = ""
                                }
                            },
                            modifier = Modifier.testTag("terminal_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Execute command",
                                tint = PlasmaVoid
                            )
                        }
                    }
                }
            }
        }
    }
}
