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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ProviderId
import com.example.ui.components.ForgeCard
import com.example.ui.components.ForgePillTag
import com.example.ui.components.GradientForgeButton
import com.example.ui.components.InfoBanner
import com.example.ui.state.OpenForgeViewModel
import com.example.ui.theme.LocalForgeColors
import com.example.ui.theme.ThemeMode

@Composable
fun SettingsScreen(
    viewModel: OpenForgeViewModel,
    onSignOut: () -> Unit
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val configured by viewModel.configuredProviders.collectAsStateWithLifecycle()
    val ollamaUrl by viewModel.ollamaUrl.collectAsStateWithLifecycle()
    val testResults by viewModel.providerTestResults.collectAsStateWithLifecycle()
    val quotas by viewModel.quotas.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val forge = LocalForgeColors.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 880.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Settings", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Manage encrypted on-device API keys, Smart Router preferences, local Ollama, and usage quotas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Security Notice
        item {
            InfoBanner(
                text = "Your Kilo AI, OpenRouter, and Hugging Face API keys are encrypted locally with the Android Keystore and are never uploaded to Firestore.",
                accentColor = forge.statusAvailable,
                backgroundColor = forge.statusAvailableBg,
                icon = Icons.Rounded.Lock,
                modifier = Modifier.widthIn(max = 880.dp)
            )
        }

        // Cloud Provider Key Cards
        listOf(ProviderId.KILO, ProviderId.OPENROUTER, ProviderId.HUGGING_FACE).forEach { provider ->
            item(key = "provider_${provider.name}") {
                var keyInput by remember { mutableStateOf("") }
                var reveal by remember { mutableStateOf(false) }
                val isConfigured = provider in configured
                val masked = remember(configured) { viewModel.maskedKeyFor(provider) }
                val testResult = testResults[provider]

                ForgeCard(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 880.dp),
                    contentPadding = 16.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(provider.displayName, style = MaterialTheme.typography.titleMedium)
                        }
                        ForgePillTag(
                            label = if (isConfigured) "Key Saved" else "Missing Key",
                            tint = if (isConfigured) forge.statusAvailable else forge.statusWarning
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${provider.documentedLimit}\n${provider.restrictionSummary}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isConfigured && masked.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text("Stored: $masked", style = MaterialTheme.typography.labelSmall, color = forge.statusAvailable)
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it },
                        placeholder = { Text("Enter key (${provider.keyHint})") },
                        singleLine = true,
                        visualTransformation = if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { reveal = !reveal }) {
                                Icon(
                                    if (reveal) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle key visibility"
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("api_key_input_${provider.name.lowercase()}")
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GradientForgeButton(
                            text = "Save Key",
                            enabled = keyInput.isNotBlank(),
                            modifier = Modifier.weight(1f).testTag("save_key_${provider.name.lowercase()}"),
                            onClick = {
                                viewModel.saveProviderKey(provider, keyInput)
                                keyInput = ""
                            }
                        )
                        OutlinedButton(
                            onClick = { viewModel.testProvider(provider) },
                            enabled = isConfigured,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) { Text("Test") }
                        if (isConfigured) {
                            IconButton(onClick = { viewModel.removeProviderKey(provider) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove key", tint = forge.statusError)
                            }
                        }
                    }
                    if (testResult != null) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                if (testResult.success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = if (testResult.success) forge.statusAvailable else forge.statusError,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = testResult.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (testResult.success) forge.statusAvailable else forge.statusError
                            )
                        }
                    }
                }
            }
        }

        // Local Ollama Configuration
        item {
            var draftOllama by remember(ollamaUrl) { mutableStateOf(ollamaUrl) }
            val testResult = testResults[ProviderId.OLLAMA]
            ForgeCard(
                modifier = Modifier.fillMaxWidth().widthIn(max = 880.dp),
                contentPadding = 16.dp
            ) {
                Text("Ollama (Local Models)", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Connect to a local Ollama instance (e.g. http://10.0.2.2:11434 from Android emulator). For remote devices use an HTTPS tunnel.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = draftOllama,
                    onValueChange = { draftOllama = it },
                    label = { Text("Base URL") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GradientForgeButton(
                        text = "Save URL",
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.saveOllamaUrl(draftOllama) }
                    )
                    OutlinedButton(
                        onClick = { viewModel.testProvider(ProviderId.OLLAMA) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) { Text("Test") }
                }
                if (testResult != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = testResult.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (testResult.success) forge.statusAvailable else forge.statusError
                    )
                }
            }
        }

        // Smart Router & Theme Preferences
        item {
            ForgeCard(
                modifier = Modifier.fillMaxWidth().widthIn(max = 880.dp),
                contentPadding = 16.dp
            ) {
                Text("Routing & Appearance", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Automatic Fallback Routing", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Switch to another eligible free model on 429/503 or timeouts and notify you.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = profile?.fallbackEnabled ?: true,
                        onCheckedChange = viewModel::updateFallbackEnabled
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text("Theme", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { viewModel.updateTheme(mode) },
                            label = { Text(mode.label.substringBefore(" ")) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Preferred Coding Model", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = catalog.firstOrNull { it.id == profile?.preferredCodingModelId }?.displayName
                        ?: profile?.preferredCodingModelId
                        ?: "Qwen 2.5 Coder 32B",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Default Chat Preferences
        item {
            var sysDraft by remember(profile?.defaultSystemPrompt) {
                mutableStateOf(
                    profile?.defaultSystemPrompt
                        ?: "You are OpenForge AI, a concise, accurate senior software engineer and helpful assistant."
                )
            }
            var tempDraft by remember(profile?.defaultTemperature) {
                mutableDoubleStateOf(profile?.defaultTemperature ?: 0.7)
            }
            var maxTokDraft by remember(profile?.defaultMaxTokens) {
                mutableIntStateOf((profile?.defaultMaxTokens ?: 2048L).toInt())
            }
            ForgeCard(
                modifier = Modifier.fillMaxWidth().widthIn(max = 880.dp),
                contentPadding = 16.dp
            ) {
                Text("Default Chat Preferences", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = sysDraft,
                    onValueChange = { sysDraft = it },
                    label = { Text("System Prompt") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text("Temperature: ${"%.2f".format(tempDraft)}", style = MaterialTheme.typography.bodySmall)
                Slider(value = tempDraft.toFloat(), onValueChange = { tempDraft = it.toDouble() }, valueRange = 0f..1.5f)
                Text("Max Tokens: $maxTokDraft", style = MaterialTheme.typography.bodySmall)
                Slider(value = maxTokDraft.toFloat(), onValueChange = { maxTokDraft = it.toInt() }, valueRange = 256f..8192f)
                GradientForgeButton(
                    text = "Save Defaults",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { viewModel.updateDefaultChatPrefs(sysDraft, tempDraft, maxTokDraft) }
                )
            }
        }

        // Transparent Usage & Quota Tracker
        item {
            ForgeCard(
                modifier = Modifier.fillMaxWidth().widthIn(max = 880.dp),
                contentPadding = 16.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Usage & Free-Tier Quotas", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { viewModel.resetLocalQuotaCounters() }) { Text("Reset") }
                }
                Spacer(Modifier.height(6.dp))
                ProviderId.entries.forEach { p ->
                    val q = quotas[p]
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.displayName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                p.documentedLimit,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            "${q?.requestsToday ?: 0} req • ${q?.rateLimitHits ?: 0} 429s",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    HorizontalDivider(color = forge.borderSubtle)
                }
            }
        }

        // Account & Sign Out
        item {
            ForgeCard(
                modifier = Modifier.fillMaxWidth().widthIn(max = 880.dp),
                contentPadding = 16.dp
            ) {
                Text("Account", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    profile?.displayName ?: "Signed in",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
                if (!profile?.email.isNullOrBlank()) {
                    Text(
                        profile?.email.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Sign Out")
                }
            }
        }
    }
}
