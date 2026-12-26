package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AppDestination
import com.example.ui.components.InfoBanner
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.ModelComparisonScreen
import com.example.ui.screens.ModelDiscoveryScreen
import com.example.ui.screens.MyProjectsScreen
import com.example.ui.screens.ProjectBuilderScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VibeCodingScreen
import com.example.ui.state.OpenForgeViewModel
import com.example.ui.theme.LocalForgeColors
import kotlinx.coroutines.launch

private val bottomDestinations = listOf(
    AppDestination.HOME,
    AppDestination.CHAT,
    AppDestination.MODELS,
    AppDestination.VIBE,
    AppDestination.PROJECTS
)

private fun iconForDestination(dest: AppDestination): ImageVector = when (dest) {
    AppDestination.HOME -> Icons.Rounded.Home
    AppDestination.CHAT -> Icons.Rounded.ChatBubbleOutline
    AppDestination.MODELS -> Icons.Rounded.Explore
    AppDestination.VIBE -> Icons.Rounded.Code
    AppDestination.BUILDER -> Icons.Rounded.RocketLaunch
    AppDestination.PROJECTS -> Icons.Rounded.FolderOpen
    AppDestination.COMPARE -> Icons.Rounded.CompareArrows
    AppDestination.SETTINGS -> Icons.Rounded.Settings
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpenForgeApp(
    viewModel: OpenForgeViewModel,
    onSignOut: () -> Unit
) {
    val destination by viewModel.destination.collectAsStateWithLifecycle()
    val syncError by viewModel.syncError.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val forge = LocalForgeColors.current

    LaunchedEffect(viewModel) {
        viewModel.snackbar.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Handle system Back on secondary destinations
    BackHandler(enabled = destination != AppDestination.HOME) {
        viewModel.navigate(AppDestination.HOME)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        if (useRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Spacer(Modifier.height(10.dp))
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = stringResource(R.string.cd_openforge_logo),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.height(16.dp))
                    AppDestination.entries.forEach { dest ->
                        NavigationRailItem(
                            selected = destination == dest,
                            onClick = { viewModel.navigate(dest) },
                            icon = { Icon(iconForDestination(dest), contentDescription = dest.label) },
                            label = { Text(dest.label.substringBefore(" "), maxLines = 1) }
                        )
                    }
                }
                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(forge.borderSubtle))
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    modifier = Modifier.weight(1f)
                ) { padding ->
                    Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                        SyncErrorStrip(syncError, onDismiss = viewModel::dismissSyncError)
                        DestinationContent(destination, viewModel, onSignOut)
                    }
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text("OpenForge AI", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                    Text("Free-first AI Workspace", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        HorizontalDivider(color = forge.borderSubtle)
                        Spacer(Modifier.height(8.dp))
                        AppDestination.entries.forEach { dest ->
                            NavigationDrawerItem(
                                selected = destination == dest,
                                onClick = {
                                    viewModel.navigate(dest)
                                    scope.launch { drawerState.close() }
                                },
                                icon = { Icon(iconForDestination(dest), contentDescription = null) },
                                label = { Text(dest.label) },
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }
                }
            ) {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            navigationIcon = {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("nav_drawer_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.Menu,
                                        contentDescription = stringResource(R.string.cd_open_drawer)
                                    )
                                }
                            },
                            title = {
                                Text(
                                    text = if (destination == AppDestination.HOME) "OpenForge AI" else destination.label,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                            },
                            actions = {
                                IconButton(
                                    onClick = { viewModel.navigate(AppDestination.SETTINGS) },
                                    modifier = Modifier.testTag("topbar_settings_button")
                                ) {
                                    Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                                }
                            }
                        )
                    },
                    bottomBar = {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            bottomDestinations.forEach { dest ->
                                val shortLabel = when (dest) {
                                    AppDestination.HOME -> "Home"
                                    AppDestination.CHAT -> "Chat"
                                    AppDestination.MODELS -> "Models"
                                    AppDestination.VIBE -> "Vibe"
                                    AppDestination.PROJECTS -> "Projects"
                                    else -> dest.label
                                }
                                NavigationBarItem(
                                    selected = destination == dest,
                                    onClick = { viewModel.navigate(dest) },
                                    icon = { Icon(iconForDestination(dest), contentDescription = dest.label) },
                                    label = { Text(shortLabel, maxLines = 1) }
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        SyncErrorStrip(syncError, onDismiss = viewModel::dismissSyncError)
                        DestinationContent(destination, viewModel, onSignOut)
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncErrorStrip(error: String?, onDismiss: () -> Unit) {
    if (!error.isNullOrBlank()) {
        val forge = LocalForgeColors.current
        InfoBanner(
            text = error,
            accentColor = forge.statusError,
            backgroundColor = forge.statusErrorBg,
            actionLabel = "Dismiss",
            onAction = onDismiss,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun DestinationContent(
    destination: AppDestination,
    viewModel: OpenForgeViewModel,
    onSignOut: () -> Unit
) {
    when (destination) {
        AppDestination.HOME -> HomeDashboardScreen(viewModel)
        AppDestination.CHAT -> ChatScreen(viewModel)
        AppDestination.MODELS -> ModelDiscoveryScreen(viewModel)
        AppDestination.VIBE -> VibeCodingScreen(viewModel)
        AppDestination.BUILDER -> ProjectBuilderScreen(viewModel)
        AppDestination.PROJECTS -> MyProjectsScreen(viewModel)
        AppDestination.COMPARE -> ModelComparisonScreen(viewModel)
        AppDestination.SETTINGS -> SettingsScreen(viewModel, onSignOut = onSignOut)
    }
}
