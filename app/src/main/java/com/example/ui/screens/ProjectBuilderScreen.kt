package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ProjectCategory
import com.example.data.projects.ProjectTemplates
import com.example.ui.components.ForgeCard
import com.example.ui.components.ForgePillTag
import com.example.ui.components.GradientForgeButton
import com.example.ui.state.OpenForgeViewModel

@Composable
fun ProjectBuilderScreen(viewModel: OpenForgeViewModel) {
    var selectedCategory by remember { mutableStateOf<ProjectCategory?>(null) }
    var projectName by rememberSaveable { mutableStateOf("") }
    var projectGoal by rememberSaveable { mutableStateOf("") }

    val templates = remember(selectedCategory) {
        if (selectedCategory == null) ProjectTemplates.all
        else ProjectTemplates.all.filter { it.category == selectedCategory }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 880.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("AI Project Builder", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Describe a new software project or launch a runnable starter template directly in Vibe Coding Studio.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            ForgeCard(
                modifier = Modifier.fillMaxWidth().widthIn(max = 880.dp),
                contentPadding = 16.dp
            ) {
                Text("Create Custom Project with AI", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = projectName,
                    onValueChange = { projectName = it },
                    label = { Text("Project name") },
                    placeholder = { Text("e.g., Nova Habit Tracker") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("builder_name_input")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = projectGoal,
                    onValueChange = { projectGoal = it },
                    label = { Text("What should it build?") },
                    placeholder = { Text("Describe features, layout, and style...") },
                    minLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("builder_goal_input")
                )
                Spacer(Modifier.height(12.dp))
                GradientForgeButton(
                    text = "Generate Project",
                    icon = Icons.Rounded.AutoAwesome,
                    enabled = projectName.isNotBlank() || projectGoal.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().testTag("builder_generate_button"),
                    onClick = {
                        val name = projectName.ifBlank { "Forge App" }
                        val goal = projectGoal.ifBlank { "Modern responsive web app" }
                        val cat = selectedCategory ?: ProjectCategory.WEB_APPS
                        projectName = ""
                        projectGoal = ""
                        viewModel.createAndOpenBlankProject(name, goal, cat) {
                            viewModel.sendVibePrompt(goal)
                        }
                    }
                )
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 880.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Categories", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("All") }
                        )
                    }
                    items(ProjectCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Runnable Starter Templates",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.fillMaxWidth().widthIn(max = 880.dp)
            )
        }

        items(templates.ifEmpty { ProjectTemplates.all }, key = { it.id }) { tpl ->
            ForgeCard(
                modifier = Modifier.fillMaxWidth().widthIn(max = 880.dp),
                contentPadding = 16.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ForgePillTag(tpl.category.label, tint = MaterialTheme.colorScheme.primary)
                    ForgePillTag("${tpl.files.size} files")
                }
                Spacer(Modifier.height(8.dp))
                Text(tpl.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Spacer(Modifier.height(4.dp))
                Text(
                    tpl.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Text("Stack: ${tpl.techStack}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                GradientForgeButton(
                    text = "Launch in Studio",
                    icon = Icons.Rounded.RocketLaunch,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { viewModel.openTemplate(tpl) }
                )
            }
        }
    }
}
