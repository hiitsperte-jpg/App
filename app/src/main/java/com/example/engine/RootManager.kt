package com.example.engine

import com.example.data.model.RootDetectionResult
import com.example.data.model.RootPermissionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

data class ShellResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
    val timedOut: Boolean = false
)

class RootManager {

    private val candidateSuPaths = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/su/bin/su",
        "/system/sd/xbin/su",
        "/system/bin/failsafe/su",
        "/data/local/su",
        "/data/local/bin/su",
        "/data/local/xbin/su",
        "/vendor/bin/su"
    )

    private val kernelSuIndicators = listOf(
        "/data/adb/ksu",
        "/data/adb/ksud",
        "/data/adb/ksu/bin/ksud",
        "/data/adb/ksu/bin/su",
        "/debug_ramdisk/su"
    )

    private val magiskIndicators = listOf(
        "/data/adb/magisk",
        "/data/adb/magisk.db",
        "/sbin/.magisk"
    )

    /**
     * Passive check ONLY. Never invokes `su` or executes privileged commands silently.
     */
    suspend fun detectPassive(previous: RootDetectionResult = RootDetectionResult()): RootDetectionResult =
        withContext(Dispatchers.IO) {
            val foundSu = candidateSuPaths.filter { runCatching { File(it).exists() }.getOrDefault(false) }
                .toMutableList()

            val whichSu = runCatching {
                val p = ProcessBuilder("which", "su").redirectErrorStream(true).start()
                val text = p.inputStream.bufferedReader().use { it.readText().trim() }
                val code = p.waitFor()
                if (code == 0 && text.startsWith("/")) text else null
            }.getOrNull()
            if (whichSu != null && whichSu !in foundSu) {
                foundSu.add(whichSu)
            }

            val foundKsu = kernelSuIndicators.filter { runCatching { File(it).exists() }.getOrDefault(false) }
            val foundMagisk = magiskIndicators.filter { runCatching { File(it).exists() }.getOrDefault(false) }

            val method = when {
                foundKsu.isNotEmpty() -> "KernelSU / KernelSU Next"
                foundMagisk.isNotEmpty() -> "Magisk / compatible su"
                foundSu.isNotEmpty() -> "Generic su (${foundSu.first()})"
                else -> "None visible (sandboxed)"
            }

            RootDetectionResult(
                suBinaryPaths = foundSu,
                kernelSuIndicators = foundKsu,
                magiskIndicators = foundMagisk,
                permissionState = previous.permissionState,
                uidOutput = previous.uidOutput,
                suVersion = previous.suVersion,
                rootMethodLabel = method,
                lastCheckedAt = System.currentTimeMillis(),
                lastError = previous.lastError
            )
        }

    /**
     * Explicit user-initiated root permission request via legitimate `su` / KernelSU prompt.
     */
    suspend fun requestRootPermission(timeoutSeconds: Int): RootDetectionResult =
        withContext(Dispatchers.IO) {
            val passive = detectPassive()
            val suBinary = passive.suBinaryPaths.firstOrNull() ?: "su"
            val result = executeWithBinary(
                binary = suBinary,
                args = listOf("-c", "id; su -v 2>/dev/null || true"),
                timeoutSeconds = timeoutSeconds
            )
            when {
                result.timedOut -> passive.copy(
                    permissionState = RootPermissionState.ERROR,
                    lastError = "Root prompt timed out after ${timeoutSeconds}s.",
                    lastCheckedAt = System.currentTimeMillis()
                )
                result.exitCode == 0 && result.stdout.contains("uid=0") -> {
                    val lines = result.stdout.lines().filter { it.isNotBlank() }
                    passive.copy(
                        permissionState = RootPermissionState.GRANTED,
                        uidOutput = lines.firstOrNull { it.contains("uid=0") } ?: "uid=0(root)",
                        suVersion = lines.drop(1).firstOrNull(),
                        lastError = null,
                        lastCheckedAt = System.currentTimeMillis()
                    )
                }
                result.exitCode == 127 || result.stderr.contains("not found", true) ||
                    result.stderr.contains("No such file", true) -> passive.copy(
                    permissionState = RootPermissionState.NOT_FOUND,
                    lastError = "No executable `su` binary found. On KernelSU Next, grant root to this app in the manager first.",
                    lastCheckedAt = System.currentTimeMillis()
                )
                else -> passive.copy(
                    permissionState = RootPermissionState.DENIED,
                    lastError = result.stderr.ifBlank { result.stdout }.ifBlank { "Root request denied (exit ${result.exitCode})." },
                    lastCheckedAt = System.currentTimeMillis()
                )
            }
        }

    /**
     * Executes a user-confirmed privileged command via `su -c`.
     * Caller MUST obtain explicit user confirmation when safety mode is enabled.
     */
    suspend fun executeRootCommand(
        command: String,
        timeoutSeconds: Int,
        preferredSuPath: String? = null
    ): ShellResult = withContext(Dispatchers.IO) {
        val binary = preferredSuPath?.takeIf { it.isNotBlank() } ?: "su"
        executeWithBinary(binary, listOf("-c", command), timeoutSeconds)
    }

    private fun executeWithBinary(
        binary: String,
        args: List<String>,
        timeoutSeconds: Int
    ): ShellResult {
        return runCatching {
            val cmd = listOf(binary) + args
            val process = ProcessBuilder(cmd).start()
            val stdoutBuilder = StringBuilder()
            val stderrBuilder = StringBuilder()
            val outThread = Thread {
                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                    reader.forEachLine { stdoutBuilder.appendLine(it) }
                }
            }
            val errThread = Thread {
                BufferedReader(InputStreamReader(process.errorStream)).use { reader ->
                    reader.forEachLine { stderrBuilder.appendLine(it) }
                }
            }
            outThread.start()
            errThread.start()

            val finished = process.waitFor(timeoutSeconds.toLong().coerceIn(5L, 180L), TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                outThread.join(500)
                errThread.join(500)
                return@runCatching ShellResult(-1, stdoutBuilder.toString().trim(), stderrBuilder.toString().trim(), timedOut = true)
            }
            outThread.join(1000)
            errThread.join(1000)
            ShellResult(
                exitCode = process.exitValue(),
                stdout = stdoutBuilder.toString().trim(),
                stderr = stderrBuilder.toString().trim()
            )
        }.getOrElse { ex ->
            ShellResult(
                exitCode = 127,
                stdout = "",
                stderr = ex.message ?: "Failed to invoke $binary"
            )
        }
    }
}
