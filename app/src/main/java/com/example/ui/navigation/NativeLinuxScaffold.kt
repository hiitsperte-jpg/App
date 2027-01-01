package com.example.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.RootDetectionResult
import com.example.ui.components.StatusPill
import com.example.ui.theme.BreezeAmber
import com.example.ui.theme.BreezeAmberContainer
import com.example.ui.theme.BreezeCyan
import com.example.ui.theme.BreezeCyanContainer
import com.example.ui.theme.DebianCrimson
import com.example.ui.theme.LinuxEmerald
import com.example.ui.theme.LinuxEmeraldContainer
import com.example.ui.theme.PlasmaObsidian
import com.example.ui.theme.PlasmaOutline
import com.example.ui.theme.PlasmaSurface
import com.example.ui.theme.PlasmaSurfaceHigh
import com.example.ui.theme.PlasmaSurfaceLow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NativeLinuxScaffold(
    currentDestination: AppDestination,
    onNavigate: (AppDestination) -> Unit,
    onNavigateBack: () -> Boolean,
    isProbing: Boolean,
    rootState: RootDetectionResult,
    onRefreshProbe: () -> Unit,
    content: @Composable () -> Unit
) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    BackHandler(enabled = drawerState.isOpen || currentDestination != AppDestination.DASHBOARD) {
        if (drawerState.isOpen) {
            scope.launch { drawerState.close() }
        } else {
            onNavigateBack()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(PlasmaObsidian)
    ) {
        val isWideTabletLayout = maxWidth >= 700.dp

        if (isWideTabletLayout) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                PlasmaSidebar(
                    currentDestination = currentDestination,
                    rootState = rootState,
                    onSelect = onNavigate,
                    modifier = Modifier
                        .width(236.dp)
                        .fillMaxHeight()
                )
                VerticalDivider(color = PlasmaOutline, thickness = 1.dp)
                Scaffold(
                    containerColor = PlasmaObsidian,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    topBar = {
                        PlasmaTopBar(
                            destination = currentDestination,
                            showMenuButton = false,
                            isProbing = isProbing,
                            onMenuClick = {},
                            onRefresh = onRefreshProbe
                        )
                    }
                ) { padding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        content()
                    }
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = PlasmaSurfaceLow,
                        drawerContentColor = TextPrimary,
                        modifier = Modifier.width(280.dp)
                    ) {
                        PlasmaSidebar(
                            currentDestination = currentDestination,
                            rootState = rootState,
                            onSelect = { dest ->
                                onNavigate(dest)
                                scope.launch { drawerState.close() }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            ) {
                Scaffold(
                    containerColor = PlasmaObsidian,
                    contentWindowInsets = WindowInsets.statusBars,
                    topBar = {
                        PlasmaTopBar(
                            destination = currentDestination,
                            showMenuButton = true,
                            isProbing = isProbing,
                            onMenuClick = { scope.launch { drawerState.open() } },
                            onRefresh = onRefreshProbe
                        )
                    },
                    bottomBar = {
                        Surface(
                            color = PlasmaSurfaceLow,
                            border = BorderStroke(1.dp, PlasmaOutline)
                        ) {
                            NavigationBar(
                                containerColor = PlasmaSurfaceLow,
                                windowInsets = WindowInsets.navigationBars,
                                tonalElevation = 0.dp
                            ) {
                                AppDestination.primaryTabs.forEach { dest ->
                                    val selected = dest == currentDestination
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { onNavigate(dest) },
                                        modifier = Modifier.testTag("bottom_nav_${dest.route}"),
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.title
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = dest.shortTitle,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = BreezeCyan,
                                            selectedTextColor = BreezeCyan,
                                            indicatorColor = BreezeCyanContainer,
                                            unselectedIconColor = TextSecondary,
                                            unselectedTextColor = TextSecondary
                                        )
                                    )
                                }
                            }
                        }
                    }
                ) { padding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        content()
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlasmaTopBar(
    destination: AppDestination,
    showMenuButton: Boolean,
    isProbing: Boolean,
    onMenuClick: () -> Unit,
    onRefresh: () -> Unit
) {
    Column {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = PlasmaSurfaceLow,
                titleContentColor = TextPrimary,
                actionIconContentColor = TextSecondary,
                navigationIconContentColor = TextPrimary
            ),
            navigationIcon = {
                if (showMenuButton) {
                    IconButton(
                        onClick = onMenuClick,
                        modifier = Modifier.testTag("open_drawer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = "Open navigation menu"
                        )
                    }
                }
            },
            title = {
                Column {
                    Text(
                        text = destination.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = destination.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = onRefresh,
                    enabled = !isProbing,
                    modifier = Modifier.testTag("refresh_probe_button")
                ) {
                    if (isProbing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = BreezeCyan
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh device diagnostics",
                            tint = BreezeCyan
                        )
                    }
                }
            }
        )
        HorizontalDivider(color = PlasmaOutline, thickness = 1.dp)
    }
}

@Composable
private fun PlasmaSidebar(
    currentDestination: AppDestination,
    rootState: RootDetectionResult,
    onSelect: (AppDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(PlasmaSurfaceLow)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 16.dp)
    ) {
        // Brand Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(BreezeCyan.copy(alpha = 0.9f), DebianCrimson.copy(alpha = 0.85f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Terminal,
                    contentDescription = "NativeLinux emblem",
                    tint = PlasmaObsidian,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column {
                Text(
                    text = "NativeLinux",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                Text(
                    text = "Debian ARM64 · XFCE",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        StatusPill(
            text = when {
                rootState.isGranted -> "ROOT GRANTED"
                rootState.hasCandidateRoot -> "ROOT DETECTED"
                else -> "UNPRIVILEGED"
            },
            color = when {
                rootState.isGranted -> LinuxEmerald
                rootState.hasCandidateRoot -> BreezeAmber
                else -> TextSecondary
            },
            containerColor = when {
                rootState.isGranted -> LinuxEmeraldContainer
                rootState.hasCandidateRoot -> BreezeAmberContainer
                else -> PlasmaSurface
            },
            modifier = Modifier.padding(horizontal = 6.dp)
        )

        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = PlasmaOutline, thickness = 1.dp)
        Spacer(Modifier.height(12.dp))

        Text(
            text = "WORKSTATION",
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )

        AppDestination.primaryTabs.forEach { dest ->
            SidebarItem(
                destination = dest,
                selected = dest == currentDestination,
                onClick = { onSelect(dest) }
            )
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = "SYSTEM & RECOVERY",
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )

        AppDestination.entries.filterNot { it.isPrimaryBottomNav }.forEach { dest ->
            SidebarItem(
                destination = dest,
                selected = dest == currentDestination,
                onClick = { onSelect(dest) }
            )
        }
    }
}

@Composable
private fun SidebarItem(
    destination: AppDestination,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("drawer_nav_${destination.route}"),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) BreezeCyanContainer else PlasmaSurfaceLow,
        border = if (selected) BorderStroke(1.dp, BreezeCyan.copy(alpha = 0.45f)) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                contentDescription = null,
                tint = if (selected) BreezeCyan else TextSecondary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = destination.title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) TextPrimary else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
