package com.example.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

class TerminalSessionEngine(private val rootManager: RootManager) {

    suspend fun executeUnprivileged(
        command: String,
        timeoutSeconds: Int = 30
    ): ShellResult = withContext(Dispatchers.IO) {
        runCatching {
            val process = ProcessBuilder("/system/bin/sh", "-c", command).start()
            val stdout = StringBuilder()
            val stderr = StringBuilder()

            val outThread = Thread {
                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                    reader.forEachLine { stdout.appendLine(it) }
                }
            }
            val errThread = Thread {
                BufferedReader(InputStreamReader(process.errorStream)).use { reader ->
                    reader.forEachLine { stderr.appendLine(it) }
                }
            }
            outThread.start()
            errThread.start()

            val finished = process.waitFor(timeoutSeconds.toLong().coerceIn(5L, 120L), TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                outThread.join(500)
                errThread.join(500)
                return@runCatching ShellResult(-1, stdout.toString().trimEnd(), "Command timed out after ${timeoutSeconds}s.", timedOut = true)
            }
            outThread.join(1000)
            errThread.join(1000)
            ShellResult(
                exitCode = process.exitValue(),
                stdout = stdout.toString().trimEnd(),
                stderr = stderr.toString().trimEnd()
            )
        }.getOrElse { ex ->
            ShellResult(exitCode = -1, stdout = "", stderr = ex.message ?: "Failed to execute shell command.")
        }
    }

    suspend fun executeRoot(
        command: String,
        timeoutSeconds: Int,
        preferredSuPath: String?
    ): ShellResult = rootManager.executeRootCommand(command, timeoutSeconds, preferredSuPath)

    suspend fun executeChroot(
        chrootPath: String,
        command: String,
        timeoutSeconds: Int,
        preferredSuPath: String?
    ): ShellResult {
        val escaped = command.replace("'", "'\"'\"'")
        val wrapped = """
            if [ ! -d "$chrootPath/bin" ] && [ ! -L "$chrootPath/bin" ]; then
              echo "ERROR: Debian rootfs not found at $chrootPath" >&2
              exit 2
            fi
            chroot "$chrootPath" /usr/bin/env -i HOME=/root TERM=xterm-256color PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin /bin/sh -c '$escaped'
        """.trimIndent()
        return rootManager.executeRootCommand(wrapped, timeoutSeconds, preferredSuPath)
    }

    suspend fun executeInNamespaceOrChroot(
        nsPid: Int?,
        chrootPath: String,
        command: String,
        timeoutSeconds: Int,
        preferredSuPath: String?
    ): ShellResult {
        if (nsPid == null || nsPid <= 0) {
            return executeChroot(chrootPath, command, timeoutSeconds, preferredSuPath)
        }
        val escaped = command.replace("'", "'\"'\"'")
        val wrapped = """
            if kill -0 $nsPid 2>/dev/null && command -v nsenter >/dev/null 2>&1; then
              nsenter -t $nsPid -m -u -i -p -- chroot "$chrootPath" /usr/bin/env -i HOME=/root TERM=xterm-256color PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin /bin/sh -c '$escaped'
            else
              chroot "$chrootPath" /usr/bin/env -i HOME=/root TERM=xterm-256color PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin /bin/sh -c '$escaped'
            fi
        """.trimIndent()
        return rootManager.executeRootCommand(wrapped, timeoutSeconds, preferredSuPath)
    }
}
