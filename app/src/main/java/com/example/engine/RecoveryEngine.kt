package com.example.engine

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class IntegrityReport(
    val appPrivateDirOk: Boolean,
    val downloadsCount: Int,
    val stagingScriptsCount: Int,
    val androidDataPreservedNote: String,
    val checkedAt: Long
)

class RecoveryEngine(private val context: Context) {

    suspend fun verifyLocalIntegrity(): IntegrityReport = withContext(Dispatchers.IO) {
        val downloadsDir = File(context.filesDir, "downloads")
        val stagingDir = File(context.filesDir, "debian-staging")
        IntegrityReport(
            appPrivateDirOk = context.filesDir.exists() && context.filesDir.canWrite(),
            downloadsCount = downloadsDir.listFiles()?.count { it.isFile } ?: 0,
            stagingScriptsCount = stagingDir.listFiles()?.count { it.isFile && it.name.endsWith(".sh") } ?: 0,
            androidDataPreservedNote = "NativeLinux operates exclusively inside app-private storage and (only when rooted and confirmed) /data/local/nativelinux/. Android /boot, /system, /vendor, and user data are never modified.",
            checkedAt = System.currentTimeMillis()
        )
    }
}
