package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.DeveloperBoard
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.ui.graphics.vector.ImageVector

enum class AppDestination(
    val route: String,
    val title: String,
    val shortTitle: String,
    val subtitle: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val isPrimaryBottomNav: Boolean
) {
    DASHBOARD(
        route = "dashboard",
        title = "Dashboard",
        shortTitle = "Home",
        subtitle = "System overview & Boot Linux control",
        selectedIcon = Icons.Rounded.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        isPrimaryBottomNav = true
    ),
    DRIVERS(
        route = "drivers",
        title = "Boot & Drivers",
        shortTitle = "Boot",
        subtitle = "Namespace boot, kernel modules & driver binds",
        selectedIcon = Icons.Rounded.DeveloperBoard,
        unselectedIcon = Icons.Outlined.DeveloperBoard,
        isPrimaryBottomNav = true
    ),
    COMPATIBILITY(
        route = "compatibility",
        title = "Device Compatibility",
        shortTitle = "Compat",
        subtitle = "Live hardware, kernel & SELinux probe",
        selectedIcon = Icons.Rounded.Memory,
        unselectedIcon = Icons.Outlined.Memory,
        isPrimaryBottomNav = false
    ),
    INSTALL(
        route = "install",
        title = "Install Debian",
        shortTitle = "Install",
        subtitle = "ARM64 rootfs download, SHA-256 & staging",
        selectedIcon = Icons.Rounded.Download,
        unselectedIcon = Icons.Outlined.Download,
        isPrimaryBottomNav = true
    ),
    XFCE(
        route = "xfce",
        title = "XFCE Desktop",
        shortTitle = "XFCE",
        subtitle = "Session & native display handoff controller",
        selectedIcon = Icons.Rounded.DesktopWindows,
        unselectedIcon = Icons.Outlined.DesktopWindows,
        isPrimaryBottomNav = true
    ),
    TERMINAL(
        route = "terminal",
        title = "Terminal",
        shortTitle = "Shell",
        subtitle = "Real Android / Root / NS / Chroot shell",
        selectedIcon = Icons.Rounded.Terminal,
        unselectedIcon = Icons.Outlined.Terminal,
        isPrimaryBottomNav = true
    ),
    STORAGE(
        route = "storage",
        title = "Storage & Recovery",
        shortTitle = "Storage",
        subtitle = "Partitions, active mounts & safe cleanup",
        selectedIcon = Icons.Rounded.Storage,
        unselectedIcon = Icons.Outlined.Storage,
        isPrimaryBottomNav = false
    ),
    LOGS(
        route = "logs",
        title = "Logs",
        shortTitle = "Logs",
        subtitle = "Persistent device-local audit journal",
        selectedIcon = Icons.Rounded.ReceiptLong,
        unselectedIcon = Icons.Outlined.ReceiptLong,
        isPrimaryBottomNav = false
    ),
    SETTINGS(
        route = "settings",
        title = "Settings",
        shortTitle = "Settings",
        subtitle = "Repositories, DPI, root & safety guards",
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        isPrimaryBottomNav = false
    );

    companion object {
        val primaryTabs: List<AppDestination> = entries.filter { it.isPrimaryBottomNav }
    }
}
