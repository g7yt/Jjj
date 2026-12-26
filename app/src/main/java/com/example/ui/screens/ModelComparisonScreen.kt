package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppDestination
import com.example.data.model.ModelEntry
import com.example.ui.components.ForgeCard
import com.example.ui.components.ForgePillTag
import com.example.ui.components.GradientForgeButton
import com.example.ui.components.ModelStatusBadge
import com.example.ui.state.OpenForgeViewModel
import com.example.ui.theme.LocalForgeColors

@Composable
fun ModelComparisonScreen(viewModel: OpenForgeViewModel) {
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val compareIds by viewModel.compareIds.collectAsStateWithLifecycle()
    val configured by viewModel.configuredProviders.collectAsStateWithLifecycle()
    val forge = LocalForgeColors.current

    val selected: List<ModelEntry> = if (compareIds.isNotEmpty()) {
        compareIds.mapNotNull { id -> catalog.firstOrNull { it.id == id } }
    } else {
        catalog.take(3)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Model Comparison", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = if (compareIds.isNotEmpty()) {
                        "Side-by-side matrix of your ${selected.size} selected models."
                    } else {
                        "Comparing top 3 free-tier models. Select any models in Discover Models to customize."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                selected.forEach { model ->
                    ForgeCard(modifier = Modifier.width(240.dp), contentPadding = 16.dp) {
                        ModelStatusBadge(status = model.resolveStatus(configured))
                        Spacer(Modifier.height(10.dp))
                        Text(model.displayName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        Text(model.provider.displayName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = forge.borderSubtle)
                        Spacer(Modifier.height(12.dp))

                        CompareMetricRow("Context", model.contextLabel)
                        CompareMetricRow("Coding", "${model.codingScore} / 100")
                        CompareMetricRow("Reasoning", "${model.reasoningScore} / 100")
                        CompareMetricRow("Speed", "${model.speedScore} / 100")
                        CompareMetricRow("Open-Weight", if (model.openWeight) "Yes" else "Hosted")
                        CompareMetricRow("Subscription", if (model.noSubscriptionRequired) "None" else "Required")
                        CompareMetricRow("Size", model.parameterSize.ifBlank { "—" })

                        Spacer(Modifier.height(10.dp))
                        Text("Limits", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(model.restrictionNote, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            model.capabilities.take(3).forEach { ForgePillTag(it.label) }
                        }
                        Spacer(Modifier.height(14.dp))
                        GradientForgeButton(
                            text = "Start Chat",
                            icon = Icons.Rounded.ChatBubbleOutline,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { viewModel.startChatWithModel(model.id) }
                        )
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = { viewModel.navigate(AppDestination.MODELS) },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Select Different Models in Discovery")
            }
        }
    }
}

@Composable
private fun CompareMetricRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}
