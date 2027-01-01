package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "nativelinux_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val DEBIAN_RELEASE = stringPreferencesKey("debian_release")
        val DEBIAN_MIRROR_URL = stringPreferencesKey("debian_mirror_url")
        val CUSTOM_TARBALL_URL = stringPreferencesKey("custom_tarball_url")
        val EXPECTED_SHA256 = stringPreferencesKey("expected_sha256")
        val CHROOT_TARGET_PATH = stringPreferencesKey("chroot_target_path")
        val LINUX_USERNAME = stringPreferencesKey("linux_username")
        val DISPLAY_DPI = intPreferencesKey("display_dpi")
        val TOUCH_SCALING_PERCENT = intPreferencesKey("touch_scaling_percent")
        val ROOT_TIMEOUT_SECONDS = intPreferencesKey("root_timeout_seconds")
        val CONFIRM_EVERY_ROOT_CMD = booleanPreferencesKey("confirm_every_root_cmd")
        val INSTALL_XFCE_EXTRAS = booleanPreferencesKey("install_xfce_extras")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            debianRelease = prefs[Keys.DEBIAN_RELEASE] ?: "trixie",
            debianMirrorUrl = prefs[Keys.DEBIAN_MIRROR_URL] ?: "https://deb.debian.org/debian",
            customTarballUrl = prefs[Keys.CUSTOM_TARBALL_URL] ?: "",
            expectedSha256 = prefs[Keys.EXPECTED_SHA256] ?: "",
            chrootTargetPath = prefs[Keys.CHROOT_TARGET_PATH] ?: "/data/local/nativelinux/debian-arm64",
            linuxUsername = prefs[Keys.LINUX_USERNAME] ?: "debian",
            displayDpi = prefs[Keys.DISPLAY_DPI] ?: 192,
            touchScalingPercent = prefs[Keys.TOUCH_SCALING_PERCENT] ?: 125,
            rootTimeoutSeconds = prefs[Keys.ROOT_TIMEOUT_SECONDS] ?: 30,
            confirmEveryRootCommand = prefs[Keys.CONFIRM_EVERY_ROOT_CMD] ?: true,
            installXfceExtras = prefs[Keys.INSTALL_XFCE_EXTRAS] ?: false
        )
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val current = AppSettings(
                debianRelease = prefs[Keys.DEBIAN_RELEASE] ?: "trixie",
                debianMirrorUrl = prefs[Keys.DEBIAN_MIRROR_URL] ?: "https://deb.debian.org/debian",
                customTarballUrl = prefs[Keys.CUSTOM_TARBALL_URL] ?: "",
                expectedSha256 = prefs[Keys.EXPECTED_SHA256] ?: "",
                chrootTargetPath = prefs[Keys.CHROOT_TARGET_PATH] ?: "/data/local/nativelinux/debian-arm64",
                linuxUsername = prefs[Keys.LINUX_USERNAME] ?: "debian",
                displayDpi = prefs[Keys.DISPLAY_DPI] ?: 192,
                touchScalingPercent = prefs[Keys.TOUCH_SCALING_PERCENT] ?: 125,
                rootTimeoutSeconds = prefs[Keys.ROOT_TIMEOUT_SECONDS] ?: 30,
                confirmEveryRootCommand = prefs[Keys.CONFIRM_EVERY_ROOT_CMD] ?: true,
                installXfceExtras = prefs[Keys.INSTALL_XFCE_EXTRAS] ?: false
            )
            val updated = transform(current)
            prefs[Keys.DEBIAN_RELEASE] = updated.debianRelease.trim().ifEmpty { "trixie" }
            prefs[Keys.DEBIAN_MIRROR_URL] = updated.debianMirrorUrl.trim().ifEmpty { "https://deb.debian.org/debian" }
            prefs[Keys.CUSTOM_TARBALL_URL] = updated.customTarballUrl.trim()
            prefs[Keys.EXPECTED_SHA256] = updated.expectedSha256.trim().lowercase()
            prefs[Keys.CHROOT_TARGET_PATH] = sanitizeChrootPath(updated.chrootTargetPath)
            prefs[Keys.LINUX_USERNAME] = sanitizeUsername(updated.linuxUsername)
            prefs[Keys.DISPLAY_DPI] = updated.displayDpi.coerceIn(96, 360)
            prefs[Keys.TOUCH_SCALING_PERCENT] = updated.touchScalingPercent.coerceIn(100, 200)
            prefs[Keys.ROOT_TIMEOUT_SECONDS] = updated.rootTimeoutSeconds.coerceIn(10, 120)
            prefs[Keys.CONFIRM_EVERY_ROOT_CMD] = updated.confirmEveryRootCommand
            prefs[Keys.INSTALL_XFCE_EXTRAS] = updated.installXfceExtras
        }
    }

    suspend fun resetDefaults() {
        context.dataStore.edit { it.clear() }
    }

    companion object {
        // Strictly restrict chroot target inside /data/local/ to prevent accidental Android partition targets
        fun sanitizeChrootPath(raw: String): String {
            val cleaned = raw.trim().replace(Regex("/{2,}"), "/").trimEnd('/')
            return if (cleaned.startsWith("/data/local/") && !cleaned.contains("..")) {
                cleaned
            } else {
                "/data/local/nativelinux/debian-arm64"
            }
        }

        fun sanitizeUsername(raw: String): String {
            val cleaned = raw.trim().lowercase().replace(Regex("[^a-z0-9_-]"), "")
            return if (cleaned.isEmpty() || cleaned == "root") "debian" else cleaned.take(24)
        }
    }
}
