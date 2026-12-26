package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Web
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AppDestination
import com.example.data.model.ModelEntry
import com.example.data.model.ProjectDoc
import com.example.ui.components.ForgeCard
import com.example.ui.components.ForgePillTag
import com.example.ui.components.GradientForgeButton
import com.example.ui.components.InfoBanner
import com.example.ui.components.ModelStatusBadge
import com.example.ui.state.OpenForgeViewModel
import com.example.ui.theme.ForgeBlue
import com.example.ui.theme.ForgeViolet
import com.example.ui.theme.LocalForgeColors

@Composable
fun HomeDashboardScreen(viewModel: OpenForgeViewModel) {
    val models by viewModel.catalog.collectAsStateWithLifecycle()
    val configured by viewModel.configuredProviders.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val forge = LocalForgeColors.current
    var promptText by rememberSaveable { mutableStateOf("") }

    val displayName = profile?.displayName?.substringBefore(" ")?.ifBlank { "Builder" } ?: "Builder"

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 880.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(ForgeViolet.copy(alpha = 0.16f))
                            .border(0.5.dp, ForgeViolet.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Kilo AI • OpenRouter • HF • Ollama",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.welcome_headline),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Welcome back, $displayName. Route prompts to free-tier models, compare replies, or forge runnable apps.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (configured.none { !it.localProvider }) {
                    InfoBanner(
                        text = "No cloud API key saved yet. Demo Mode is active for previews — live model catalogs still browse free.",
                        accentColor = forge.statusWarning,
                        backgroundColor = forge.statusWarningBg,
                        icon = Icons.Rounded.Key,
                        actionLabel = "Add Key",
                        onAction = { viewModel.navigate(AppDestination.SETTINGS) }
                    )
                }

                // Large Prompt Composer
                ForgeCard(contentPadding = 14.dp, cornerRadius = 18.dp) {
                    OutlinedTextField(
                        value = promptText,
                        onValueChange = { promptText = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.composer_placeholder),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        minLines = 3,
                        maxLines = 5,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ForgeViolet,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_prompt_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Smart Router auto-selects",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        GradientForgeButton(
                            text = "Forge",
                            icon = Icons.AutoMirrored.Rounded.ArrowForward,
                            enabled = promptText.isNotBlank(),
                            modifier = Modifier.testTag("dashboard_submit_button"),
                            onClick = {
                                val value = promptText
                                promptText = ""
                                viewModel.routeFromDashboard(value)
                            }
                        )
                    }
                }
            }
        }

        // Quick Action Cards (2x2 grid)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 880.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Quick Actions",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionCard(
                        icon = Icons.Rounded.ChatBubbleOutline,
                        title = "Start an AI Chat",
                        subtitle = "Stream & compare models",
                        modifier = Modifier.weight(1f).testTag("qa_start_chat"),
                        onClick = {
                            viewModel.startNewConversation()
                            viewModel.navigate(AppDestination.CHAT)
                        }
                    )
                    QuickActionCard(
                        icon = Icons.Rounded.Web,
                        title = "Build a Website",
                        subtitle = "Live WebView sandbox",
                        modifier = Modifier.weight(1f).testTag("qa_build_website"),
                        onClick = { viewModel.navigate(AppDestination.BUILDER) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionCard(
                        icon = Icons.Rounded.RocketLaunch,
                        title = "Generate an App",
                        subtitle = "Vibe Coding Studio",
                        modifier = Modifier.weight(1f).testTag("qa_generate_app"),
                        onClick = { viewModel.navigate(AppDestination.VIBE) }
                    )
                    QuickActionCard(
                        icon = Icons.Rounded.Explore,
                        title = "Discover Free Models",
                        subtitle = "${models.size} models indexed",
                        modifier = Modifier.weight(1f).testTag("qa_discover_models"),
                        onClick = { viewModel.navigate(AppDestination.MODELS) }
                    )
                }
            }
        }

        // Available Models Carousel
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 880.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Free-Tier Spotlight",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "View all",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { viewModel.navigate(AppDestination.MODELS) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(models.take(6), key = { "${it.provider.name}:${it.id}" }) { model ->
                        SpotlightModelCard(
                            model = model,
                            configured = configured,
                            onClick = { viewModel.startChatWithModel(model.id) }
                        )
                    }
                }
            }
        }

        // Recently Opened Projects
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 880.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Projects",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Templates",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { viewModel.navigate(AppDestination.BUILDER) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
                if (projects.isEmpty()) {
                    ForgeCard(
                        onClick = { viewModel.navigate(AppDestination.BUILDER) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("No projects yet", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Launch a runnable starter template or describe an app above.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                        }
                    }
                } else {
                    projects.take(3).forEach { project ->
                        RecentProjectRow(
                            project = project,
                            onClick = { viewModel.openProject(project.id, project.entryFile) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    ForgeCard(
        onClick = onClick,
        modifier = modifier,
        contentPadding = 14.dp
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.linearGradient(
                        listOf(ForgeViolet.copy(alpha = 0.22f), ForgeBlue.copy(alpha = 0.22f))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SpotlightModelCard(
    model: ModelEntry,
    configured: Set<com.example.data.model.ProviderId>,
    onClick: () -> Unit
) {
    ForgeCard(
        onClick = onClick,
        modifier = Modifier.width(248.dp),
        contentPadding = 14.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ForgePillTag(label = model.provider.displayName.substringBefore(" "), tint = MaterialTheme.colorScheme.primary)
            ModelStatusBadge(status = model.resolveStatus(configured))
        }
        Spacer(Modifier.height(10.dp))
        Text(model.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Text(
            text = model.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ForgePillTag(label = model.contextLabel)
            if (model.freeTier) ForgePillTag(label = "$0 Free")
            if (model.openWeight) ForgePillTag(label = "Open")
        }
    }
}

@Composable
private fun RecentProjectRow(
    project: ProjectDoc,
    onClick: () -> Unit
) {
    ForgeCard(onClick = onClick, modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Code, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(project.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = "${project.category} • ${project.techStack}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            ForgePillTag(label = "${project.fileCount} files")
        }
    }
}
