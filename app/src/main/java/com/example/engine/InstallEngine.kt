package com.example.engine

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.AppSettings
import com.example.data.model.InstallStepState
import com.example.data.model.RootfsPreset
import com.example.data.model.StagedArtifact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

class InstallEngine(private val context: Context) {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    val downloadsDir: File
        get() = File(context.filesDir, "downloads").apply { mkdirs() }

    val stagingDir: File
        get() = File(context.filesDir, "debian-staging").apply { mkdirs() }

    val presets: List<RootfsPreset> = listOf(
        RootfsPreset(
            id = "debian-trixie-arm64",
            label = "Debian 13 (Trixie) ARM64 Rootfs",
            release = "trixie",
            arch = "arm64",
            url = "https://deb.debian.org/debian/dists/trixie/main/installer-arm64/current/images/netboot/mini.iso",
            notes = "Official Debian ARM64 installer endpoint. For direct chroot tarballs, prefer importing a verified Debian arm64 rootfs.tar.xz via local file picker or custom HTTPS URL.",
            requiresManualChecksumOrMirrorCheck = true
        ),
        RootfsPreset(
            id = "debian-bookworm-arm64",
            label = "Debian 12 (Bookworm) ARM64 Rootfs",
            release = "bookworm",
            arch = "arm64",
            url = "https://deb.debian.org/debian/dists/bookworm/main/installer-arm64/current/images/netboot/mini.iso",
            notes = "Official Debian Bookworm ARM64 mirror endpoint. Verify exact SHA256 against SHA256SUMS from your trusted Debian mirror before extraction.",
            requiresManualChecksumOrMirrorCheck = true
        ),
        RootfsPreset(
            id = "custom-https",
            label = "Custom HTTPS Rootfs Tarball (.tar.xz / .tar.gz)",
            release = "custom",
            arch = "arm64",
            url = "",
            notes = "Supply a direct HTTPS link to an official Debian ARM64 rootfs tarball (e.g., debuerreotype / Debian cloud rootfs) plus its published SHA256 checksum.",
            requiresManualChecksumOrMirrorCheck = true
        )
    )

    suspend fun downloadAndVerify(
        url: String,
        expectedSha256: String,
        onState: (InstallStepState) -> Unit
    ): Pair<StagedArtifact?, InstallStepState> = withContext(Dispatchers.IO) {
        val trimmedUrl = url.trim()
        if (!trimmedUrl.startsWith("https://", ignoreCase = true)) {
            val fail = InstallStepState.Failed(
                stage = "URL Validation",
                reason = "Only HTTPS URLs are permitted for rootfs downloads to prevent tampering."
            )
            onState(fail)
            return@withContext null to fail
        }

        val fileName = trimmedUrl.substringAfterLast('/').substringBefore('?')
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .ifBlank { "debian-arm64-rootfs.tar.xz" }
            .take(80)
        val outFile = File(downloadsDir, fileName)
        val tempFile = File(downloadsDir, "$fileName.part")

        try {
            onState(InstallStepState.Running("Connecting", null, "GET $trimmedUrl"))
            val request = Request.Builder()
                .url(trimmedUrl)
                .header("User-Agent", "NativeLinux-Android/1.0")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val fail = InstallStepState.Failed(
                        stage = "HTTP Download",
                        reason = "Server returned HTTP ${response.code} ${response.message}"
                    )
                    onState(fail)
                    return@withContext null to fail
                }

                val body = response.body ?: run {
                    val fail = InstallStepState.Failed("HTTP Download", "Empty response body from mirror.")
                    onState(fail)
                    return@withContext null to fail
                }

                val totalBytes = body.contentLength()
                val digest = MessageDigest.getInstance("SHA-256")
                var bytesReadTotal = 0L
                val buffer = ByteArray(32 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        var read: Int
                        var lastEmit = 0L
                        while (input.read(buffer).also { read = it } != -1) {
                            coroutineContext.ensureActive()
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            bytesReadTotal += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmit > 150L) {
                                lastEmit = now
                                val progress = if (totalBytes > 0L) {
                                    (bytesReadTotal.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                } else null
                                val detail = if (totalBytes > 0L) {
                                    "${DeviceProbeEngine.formatBytes(bytesReadTotal)} / ${DeviceProbeEngine.formatBytes(totalBytes)}"
                                } else {
                                    DeviceProbeEngine.formatBytes(bytesReadTotal)
                                }
                                onState(InstallStepState.Running("Downloading", progress, detail))
                            }
                        }
                    }
                }

                if (tempFile.exists()) {
                    if (outFile.exists()) outFile.delete()
                    tempFile.renameTo(outFile)
                }

                val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                val expected = expectedSha256.trim().lowercase().takeIf { it.isNotEmpty() }
                val matched = expected?.let { it == actualSha }

                if (matched == false) {
                    val fail = InstallStepState.Failed(
                        stage = "SHA-256 Verification",
                        reason = "Checksum mismatch!\nExpected: $expected\nActual:   $actualSha\nArtifact kept for inspection; do NOT extract."
                    )
                    onState(fail)
                    val artifact = StagedArtifact(
                        fileName = outFile.name,
                        absolutePath = outFile.absolutePath,
                        sizeBytes = outFile.length(),
                        sha256 = actualSha,
                        expectedSha256 = expected,
                        checksumMatched = false,
                        verifiedAt = System.currentTimeMillis()
                    )
                    return@withContext artifact to fail
                }

                val artifact = StagedArtifact(
                    fileName = outFile.name,
                    absolutePath = outFile.absolutePath,
                    sizeBytes = outFile.length(),
                    sha256 = actualSha,
                    expectedSha256 = expected,
                    checksumMatched = matched,
                    verifiedAt = System.currentTimeMillis()
                )
                val summary = if (matched == true) {
                    "Downloaded and SHA-256 verified (${DeviceProbeEngine.formatBytes(outFile.length())}). Ready for root-confirmed staging."
                } else {
                    "Downloaded (${DeviceProbeEngine.formatBytes(outFile.length())}). Actual SHA-256 computed — compare against Debian SHA256SUMS before extracting."
                }
                val done = InstallStepState.Completed(summary, actualSha, outFile.absolutePath)
                onState(done)
                artifact to done
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            tempFile.delete()
            onState(InstallStepState.Cancelled)
            null to InstallStepState.Cancelled
        } catch (ex: Exception) {
            tempFile.delete()
            val fail = InstallStepState.Failed("Download Error", ex.message ?: "Unknown network or I/O error")
            onState(fail)
            null to fail
        }
    }

    /**
     * Zero-permission import via Android SAF OpenDocument. Computes real SHA-256 checksum.
     */
    suspend fun importLocalTarball(
        uri: Uri,
        expectedSha256: String,
        onState: (InstallStepState) -> Unit
    ): Pair<StagedArtifact?, InstallStepState> = withContext(Dispatchers.IO) {
        val rawName = resolveDisplayName(uri) ?: "imported-debian-arm64.tar.xz"
        val safeName = rawName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80)
        val outFile = File(downloadsDir, safeName)

        try {
            onState(InstallStepState.Running("Importing Local Archive", null, safeName))
            val digest = MessageDigest.getInstance("SHA-256")
            var totalBytes = 0L
            val buffer = ByteArray(32 * 1024)

            val inputStream = context.contentResolver.openInputStream(uri)
                ?: return@withContext null to InstallStepState.Failed("File Read", "Could not open selected document.")

            inputStream.use { input ->
                FileOutputStream(outFile).use { output ->
                    var read: Int
                    var lastEmit = 0L
                    while (input.read(buffer).also { read = it } != -1) {
                        coroutineContext.ensureActive()
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        totalBytes += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmit > 150L) {
                            lastEmit = now
                            onState(
                                InstallStepState.Running(
                                    "Copying & Hashing",
                                    null,
                                    DeviceProbeEngine.formatBytes(totalBytes)
                                )
                            )
                        }
                    }
                }
            }

            val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
            val expected = expectedSha256.trim().lowercase().takeIf { it.isNotEmpty() }
            val matched = expected?.let { it == actualSha }
            val artifact = StagedArtifact(
                fileName = outFile.name,
                absolutePath = outFile.absolutePath,
                sizeBytes = outFile.length(),
                sha256 = actualSha,
                expectedSha256 = expected,
                checksumMatched = matched,
                verifiedAt = System.currentTimeMillis()
            )
            val resultState = if (matched == false) {
                InstallStepState.Failed(
                    "SHA-256 Verification",
                    "Mismatch!\nExpected: $expected\nActual:   $actualSha"
                )
            } else {
                InstallStepState.Completed(
                    summary = if (matched == true) {
                        "Local archive verified against expected SHA-256 (${DeviceProbeEngine.formatBytes(outFile.length())})."
                    } else {
                        "Local archive copied (${DeviceProbeEngine.formatBytes(outFile.length())}). Compare SHA-256 before staging."
                    },
                    sha256 = actualSha,
                    artifactPath = outFile.absolutePath
                )
            }
            onState(resultState)
            artifact to resultState
        } catch (ce: kotlinx.coroutines.CancellationException) {
            outFile.delete()
            onState(InstallStepState.Cancelled)
            null to InstallStepState.Cancelled
        } catch (ex: Exception) {
            val fail = InstallStepState.Failed("Import Error", ex.message ?: "Failed to import archive.")
            onState(fail)
            null to fail
        }
    }

    suspend fun writeRecoveryScriptBundle(
        artifactPath: String,
        settings: AppSettings
    ): List<File> = withContext(Dispatchers.IO) {
        val files = listOf(
            "prepare-rootfs.sh" to ScriptGenerator.prepareRootfsScript(artifactPath, settings),
            "mount-chroot.sh" to ScriptGenerator.mountChrootScript(settings),
            "configure-apt-xfce.sh" to ScriptGenerator.configureAptAndXfceScript(settings),
            "start-xfce.sh" to ScriptGenerator.startXfceSessionScript(settings),
            "unmount-recovery.sh" to ScriptGenerator.unmountRecoveryScript(settings),
            "remove-installation.sh" to ScriptGenerator.removeInstallationScript(settings)
        )
        files.map { (name, content) ->
            val f = File(stagingDir, name)
            f.writeText(content + "\n")
            f
        }
    }

    suspend fun computeExistingArtifacts(): List<StagedArtifact> = withContext(Dispatchers.IO) {
        downloadsDir.listFiles()
            ?.filter { it.isFile && !it.name.endsWith(".part") }
            ?.sortedByDescending { it.lastModified() }
            ?.map { file ->
                val sha = if (file.length() <= 250L * 1024 * 1024) computeSha256(file) else null
                StagedArtifact(
                    fileName = file.name,
                    absolutePath = file.absolutePath,
                    sizeBytes = file.length(),
                    sha256 = sha,
                    expectedSha256 = null,
                    checksumMatched = null,
                    verifiedAt = file.lastModified()
                )
            }
            .orEmpty()
    }

    suspend fun clearDownloadsAndStaging(): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        listOf(downloadsDir, stagingDir).forEach { dir ->
            dir.listFiles()?.forEach { f ->
                freed += if (f.isFile) f.length() else f.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                f.deleteRecursively()
            }
            dir.mkdirs()
        }
        freed
    }

    private fun computeSha256(file: File): String? {
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(16 * 1024)
            FileInputStream(file).use { input ->
                var read: Int
                while (input.read(buf).also { read = it } != -1) {
                    digest.update(buf, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }
}
