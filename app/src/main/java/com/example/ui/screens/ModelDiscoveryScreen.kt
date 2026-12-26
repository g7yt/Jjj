package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AppDestination
import com.example.data.model.ModelEntry
import com.example.data.model.ModelFilter
import com.example.data.model.ModelSort
import com.example.ui.components.ForgeCard
import com.example.ui.components.ForgePillTag
import com.example.ui.components.GradientForgeButton
import com.example.ui.components.ModelStatusBadge
import com.example.ui.components.ShimmerLine
import com.example.ui.state.OpenForgeViewModel
import com.example.ui.theme.ForgeViolet

@Composable
fun ModelDiscoveryScreen(viewModel: OpenForgeViewModel) {
    val search by viewModel.modelSearch.collectAsStateWithLifecycle()
    val filter by viewModel.modelFilter.collectAsStateWithLifecycle()
    val sort by viewModel.modelSort.collectAsStateWithLifecycle()
    val isLoading by viewModel.catalogLoading.collectAsStateWithLifecycle()
    val statusNote by viewModel.catalogStatusNote.collectAsStateWithLifecycle()
    val configured by viewModel.configuredProviders.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val compareIds by viewModel.compareIds.collectAsStateWithLifecycle()
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()

    val favorites = profile?.favoriteModelIds.orEmpty().toSet()
    val models = remember(catalog, search, filter, sort, configured) { viewModel.filteredModels() }
    var sortMenuOpen by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 920.dp)
                .align(Alignment.TopCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Discover Free Models",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = statusNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row {
                        Box {
                            IconButton(
                                onClick = { sortMenuOpen = true },
                                modifier = Modifier.testTag("model_sort_button")
                            ) {
                                Icon(Icons.Rounded.Sort, contentDescription = "Sort models")
                            }
                            DropdownMenu(
                                expanded = sortMenuOpen,
                                onDismissRequest = { sortMenuOpen = false }
                            ) {
                                ModelSort.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.label) },
                                        onClick = {
                                            viewModel.setModelSort(option)
                                            sortMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = { viewModel.refreshLiveCatalog() },
                            modifier = Modifier.testTag("model_refresh_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh live catalog")
                        }
                    }
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = viewModel::setModelSearch,
                    placeholder = { Text("Search Kilo, OpenRouter, HF, Ollama models...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("model_search_input")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ModelFilter.entries) { chip ->
                        FilterChip(
                            selected = filter == chip,
                            onClick = { viewModel.setModelFilter(chip) },
                            label = { Text(chip.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
            }

            if (isLoading && models.isEmpty()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    repeat(4) {
                        ForgeCard {
                            ShimmerLine(height = 18.dp, modifier = Modifier.fillMaxWidth(0.55f))
                            Spacer(Modifier.height(8.dp))
                            ShimmerLine(height = 13.dp, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = if (compareIds.isNotEmpty()) 96.dp else 20.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(models, key = { "${it.provider.name}:${it.id}" }) { model ->
                        ModelDiscoveryCard(
                            model = model,
                            configured = configured,
                            isFavorite = model.id in favorites,
                            isSelectedForCompare = model.id in compareIds,
                            onToggleFavorite = { viewModel.toggleFavoriteModel(model.id) },
                            onToggleCompare = { viewModel.toggleCompareModel(model.id) },
                            onChatClick = { viewModel.startChatWithModel(model.id) }
                        )
                    }
                    if (models.isEmpty()) {
                        item {
                            ForgeCard(modifier = Modifier.fillMaxWidth()) {
                                Text("No models match these filters.", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Try clearing your search or switching back to All.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = compareIds.isNotEmpty(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 8.dp,
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            "${compareIds.size} selected to compare",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            "Clear",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.clickable { viewModel.clearCompareSelection() }
                        )
                    }
                    GradientForgeButton(
                        text = "Compare",
                        icon = Icons.Rounded.CompareArrows,
                        modifier = Modifier.testTag("open_compare_button"),
                        onClick = { viewModel.navigate(AppDestination.COMPARE) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ModelDiscoveryCard(
    model: ModelEntry,
    configured: Set<com.example.data.model.ProviderId>,
    isFavorite: Boolean,
    isSelectedForCompare: Boolean,
    onToggleFavorite: () -> Unit,
    onToggleCompare: () -> Unit,
    onChatClick: () -> Unit
) {
    ForgeCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                ModelStatusBadge(status = model.resolveStatus(configured))
                if (model.liveFromCatalog) {
                    ForgePillTag(label = "LIVE", tint = MaterialTheme.colorScheme.secondary)
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = stringResource(R.string.cd_favorite_model),
                    tint = if (isFavorite) ForgeViolet else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Text(
            text = model.displayName,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
        )
        Text(
            text = "${model.provider.displayName} • ${model.id}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = model.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { ForgePillTag(label = model.contextLabel) }
            if (model.parameterSize.isNotBlank()) item { ForgePillTag(label = model.parameterSize) }
            if (model.openWeight) item { ForgePillTag(label = "Open-weight") }
            items(model.capabilities.toList()) { cap -> ForgePillTag(label = cap.label) }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ScoreBadge("Code", model.codingScore, Modifier.weight(1f))
            ScoreBadge("Reason", model.reasoningScore, Modifier.weight(1f))
            ScoreBadge("Speed", model.speedScore, Modifier.weight(1f))
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = "Quota note: ${model.restrictionNote}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onToggleCompare,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Icon(Icons.Rounded.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text(if (isSelectedForCompare) "Selected" else "Compare")
            }
            GradientForgeButton(
                text = "Chat",
                icon = Icons.Rounded.ChatBubbleOutline,
                modifier = Modifier.weight(1f),
                onClick = onChatClick
            )
        }
    }
}

@Composable
private fun ScoreBadge(label: String, score: Int, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("$score", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(4.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = (score / 100f).coerceIn(0.05f, 1f))
                    .height(4.dp)
                    .background(ForgeViolet, RoundedCornerShape(4.dp))
            )
        }
    }
}
