package com.example.ui.screens

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AppDestination
import com.example.data.model.ChatMode
import com.example.data.model.MessageDoc
import com.example.ui.components.ForgeCard
import com.example.ui.components.ForgePillTag
import com.example.ui.components.GradientForgeButton
import com.example.ui.components.InfoBanner
import com.example.ui.components.MarkdownMessageText
import com.example.ui.components.StreamingCursorDot
import com.example.ui.state.OpenForgeViewModel
import com.example.ui.state.StreamState
import com.example.ui.theme.ForgeViolet
import com.example.ui.theme.LocalForgeColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(viewModel: OpenForgeViewModel) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val forge = LocalForgeColors.current

    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val messages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val multiStreams by viewModel.multiStreams.collectAsStateWithLifecycle()
    val isStreaming by viewModel.isStreamingChat.collectAsStateWithLifecycle()
    val chatMode by viewModel.chatMode.collectAsStateWithLifecycle()
    val selectedIds by viewModel.selectedChatModelIds.collectAsStateWithLifecycle()
    val useSmartRouter by viewModel.useSmartRouter.collectAsStateWithLifecycle()
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val configured by viewModel.configuredProviders.collectAsStateWithLifecycle()
    val attachment by viewModel.attachedFile.collectAsStateWithLifecycle()
    val fallbackBanner by viewModel.chatFallbackBanner.collectAsStateWithLifecycle()
    val sysPrompt by viewModel.systemPromptDraft.collectAsStateWithLifecycle()
    val temperature by viewModel.temperatureDraft.collectAsStateWithLifecycle()
    val maxTokens by viewModel.maxTokensDraft.collectAsStateWithLifecycle()

    var inputText by rememberSaveable { mutableStateOf("") }
    var editingMessageId by remember { mutableStateOf<String?>(null) }
    var showModelSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                } ?: "document.txt"
            viewModel.attachDocument(context, uri, name)
        }
    }

    LaunchedEffect(Unit) {
        val pending = viewModel.consumePendingChatPrompt()
        if (pending.isNotBlank()) {
            viewModel.sendChatMessage(pending)
        }
    }

    LaunchedEffect(messages.size, multiStreams.size) {
        val total = messages.size + multiStreams.size
        if (total > 0) {
            listState.animateScrollToItem((total - 1).coerceAtLeast(0))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Toolbar: History | Model Selector | Multi-Model | Settings | New
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = { showHistorySheet = true },
                modifier = Modifier.testTag("chat_history_button")
            ) {
                Icon(Icons.Rounded.History, contentDescription = "Conversation history")
            }

            Surface(
                onClick = { showModelSheet = true },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("chat_model_picker")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    val label = if (chatMode == ChatMode.MULTI) {
                        "Multi-Model (${selectedIds.size})"
                    } else if (useSmartRouter) {
                        "Smart Router"
                    } else {
                        catalog.firstOrNull { it.id == selectedIds.firstOrNull() }?.displayName ?: "Select Model"
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            IconButton(onClick = { showSettingsSheet = true }) {
                Icon(Icons.Rounded.Tune, contentDescription = "Chat generation settings")
            }
            IconButton(
                onClick = { viewModel.startNewConversation() },
                modifier = Modifier.testTag("chat_new_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "New conversation")
            }
        }

        // Mode Chips + Notices
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = chatMode == ChatMode.SINGLE,
                onClick = { viewModel.setChatMode(ChatMode.SINGLE) },
                label = { Text("Single Chat") }
            )
            FilterChip(
                selected = chatMode == ChatMode.MULTI,
                onClick = { viewModel.setChatMode(ChatMode.MULTI) },
                label = { Text("Multi-Model Compare") }
            )
        }

        if (configured.none { !it.localProvider }) {
            InfoBanner(
                text = "Demo Mode: simulated responses shown until you add a Kilo, OpenRouter, or HF key.",
                accentColor = forge.statusWarning,
                backgroundColor = forge.statusWarningBg,
                actionLabel = "Keys",
                onAction = { viewModel.navigate(AppDestination.SETTINGS) },
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
            )
        }
        if (!fallbackBanner.isNullOrBlank()) {
            InfoBanner(
                text = fallbackBanner.orEmpty(),
                accentColor = forge.statusLocal,
                backgroundColor = forge.statusLocalBg,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
            )
        }

        // Message List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.isEmpty() && multiStreams.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = if (chatMode == ChatMode.MULTI) "Multi-Model Side-by-Side" else "Universal AI Chat",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = if (chatMode == ChatMode.MULTI) {
                                "Send one prompt to compare responses from ${selectedIds.size} models at once."
                            } else {
                                "Ask anything, attach code files, or let Smart Router pick the best free model."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            items(messages, key = { it.id.ifBlank { "${it.role}_${it.content.hashCode()}" } }) { msg ->
                ChatMessageBubble(
                    message = msg,
                    onCopy = { clipboard.setText(AnnotatedString(msg.content)) },
                    onEdit = if (msg.role == "user") {
                        {
                            inputText = msg.content
                            editingMessageId = msg.id
                        }
                    } else null,
                    onRegenerate = if (msg.role == "assistant" && msg.id == messages.lastOrNull()?.id) {
                        { viewModel.regenerateLastReply() }
                    } else null
                )
            }

            // Live Streaming Slot(s)
            if (multiStreams.isNotEmpty()) {
                if (chatMode == ChatMode.MULTI && multiStreams.size > 1) {
                    item(key = "multi_stream_row") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            multiStreams.values.forEach { st ->
                                StreamingBubbleCard(
                                    state = st,
                                    modifier = Modifier.width(300.dp)
                                )
                            }
                        }
                    }
                } else {
                    items(multiStreams.entries.toList(), key = { "stream_${it.key}" }) { (_, st) ->
                        StreamingBubbleCard(state = st, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        // Attachment chip
        if (attachment != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Attached: ${attachment!!.name}",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { viewModel.clearAttachment() }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Remove attachment", modifier = Modifier.size(16.dp))
                }
            }
        }

        // Composer Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .border(0.5.dp, forge.borderSubtle)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = { filePicker.launch(arrayOf("text/*", "application/json", "application/javascript")) },
                modifier = Modifier.testTag("chat_attach_button")
            ) {
                Icon(Icons.Rounded.AttachFile, contentDescription = stringResource(R.string.cd_attach_file))
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        if (editingMessageId != null) "Edit message..." else "Message OpenForge AI..."
                    )
                },
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_input")
            )

            if (isStreaming) {
                IconButton(
                    onClick = { viewModel.stopStreaming() },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(forge.statusErrorBg)
                        .testTag("chat_stop_button")
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = stringResource(R.string.cd_stop_streaming), tint = forge.statusError)
                }
            } else {
                IconButton(
                    onClick = {
                        val toSend = inputText
                        val editId = editingMessageId
                        inputText = ""
                        editingMessageId = null
                        viewModel.sendChatMessage(toSend, editMessageId = editId)
                    },
                    enabled = inputText.isNotBlank(),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (inputText.isNotBlank()) ForgeViolet
                            else MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                        .testTag("chat_send_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.cd_send_prompt),
                        tint = if (inputText.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    // Model Selector Bottom Sheet
    if (showModelSheet) {
        ModalBottomSheet(
            onDismissRequest = { showModelSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (chatMode == ChatMode.MULTI) "Select 2–3 Models to Compare" else "Select Active Model",
                    style = MaterialTheme.typography.headlineSmall
                )
                if (chatMode == ChatMode.SINGLE) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Smart AI Router", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Auto-pick best free model for coding, reasoning, or speed.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = useSmartRouter, onCheckedChange = viewModel::setUseSmartRouter)
                    }
                    HorizontalDivider()
                }
                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(catalog, key = { "${it.provider.name}:${it.id}" }) { model ->
                        val checked = model.id in selectedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable {
                                    viewModel.toggleSelectedChatModel(model.id)
                                    if (chatMode == ChatMode.SINGLE) showModelSheet = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    viewModel.toggleSelectedChatModel(model.id)
                                    if (chatMode == ChatMode.SINGLE) showModelSheet = false
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(model.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${model.provider.displayName} • ${model.contextLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Generation Settings Sheet
    if (showSettingsSheet) {
        var draftSys by remember(sysPrompt) { mutableStateOf(sysPrompt) }
        var draftTemp by remember(temperature) { mutableDoubleStateOf(temperature) }
        var draftTokens by remember(maxTokens) { mutableIntStateOf(maxTokens) }
        ModalBottomSheet(onDismissRequest = { showSettingsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Generation Settings", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(
                    value = draftSys,
                    onValueChange = { draftSys = it },
                    label = { Text("System Prompt") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Temperature: ${"%.2f".format(draftTemp)}", style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = draftTemp.toFloat(),
                    onValueChange = { draftTemp = it.toDouble() },
                    valueRange = 0f..1.5f
                )
                Text("Max Output Tokens: $draftTokens", style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = draftTokens.toFloat(),
                    onValueChange = { draftTokens = it.toInt() },
                    valueRange = 256f..8192f
                )
                GradientForgeButton(
                    text = "Apply Settings",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        viewModel.updateChatConfig(draftSys, draftTemp, draftTokens)
                        showSettingsSheet = false
                    }
                )
            }
        }
    }

    // History Search Sheet
    if (showHistorySheet) {
        var histQuery by remember { mutableStateOf("") }
        val filtered = remember(conversations, histQuery) {
            if (histQuery.isBlank()) conversations
            else conversations.filter {
                it.title.contains(histQuery, true) ||
                    it.lastMessagePreview.orEmpty().contains(histQuery, true)
            }
        }
        ModalBottomSheet(onDismissRequest = { showHistorySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Conversations", style = MaterialTheme.typography.headlineSmall)
                    TextButton(onClick = {
                        viewModel.startNewConversation()
                        showHistorySheet = false
                    }) { Text("+ New") }
                }
                OutlinedTextField(
                    value = histQuery,
                    onValueChange = { histQuery = it },
                    placeholder = { Text("Search history...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier.height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.id }) { conv ->
                        ForgeCard(
                            onClick = {
                                viewModel.selectConversation(conv)
                                showHistorySheet = false
                            },
                            contentPadding = 12.dp
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(conv.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        conv.lastMessagePreview.orEmpty().ifBlank { "${conv.mode} • ${conv.modelIds.size} model(s)" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteConversation(conv.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete conversation", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    if (filtered.isEmpty()) {
                        item {
                            Text(
                                "No conversations found.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: MessageDoc,
    onCopy: () -> Unit,
    onEdit: (() -> Unit)?,
    onRegenerate: (() -> Unit)?
) {
    val isUser = message.role == "user"
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (isUser) {
            Surface(
                shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.widthIn(max = 320.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    if (!message.attachmentName.isNullOrBlank()) {
                        ForgePillTag(label = "File: ${message.attachmentName}", tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        } else {
            ForgeCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = message.providerName ?: "OpenForge AI",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (!message.modelId.isNullOrBlank()) {
                        ForgePillTag(label = message.modelId.substringAfterLast("/").take(24))
                    }
                    if (message.demoMode) {
                        ForgePillTag(label = "DEMO", tint = LocalForgeColors.current.statusWarning)
                    }
                    if (message.fallbackUsed) {
                        ForgePillTag(label = "FALLBACK", tint = LocalForgeColors.current.statusLocal)
                    }
                }
                Spacer(Modifier.height(8.dp))
                MarkdownMessageText(markdown = message.content)
            }
        }

        Row(horizontalArrangement = Arrangement.End) {
            IconButton(onClick = onCopy) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy message", modifier = Modifier.size(15.dp))
            }
            if (onEdit != null) {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit message", modifier = Modifier.size(15.dp))
                }
            }
            if (onRegenerate != null) {
                IconButton(onClick = onRegenerate) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Regenerate reply", modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

@Composable
private fun StreamingBubbleCard(
    state: StreamState,
    modifier: Modifier = Modifier
) {
    val forge = LocalForgeColors.current
    when (state) {
        is StreamState.Idle -> Unit
        is StreamState.Error -> {
            InfoBanner(
                text = "${state.modelId}: ${state.message}",
                accentColor = forge.statusError,
                backgroundColor = forge.statusErrorBg,
                modifier = modifier
            )
        }
        is StreamState.Streaming -> {
            ForgeCard(modifier = modifier, contentPadding = 14.dp) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StreamingCursorDot()
                    Text(
                        text = state.modelName,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (state.demoMode) ForgePillTag("DEMO", tint = forge.statusWarning)
                }
                Spacer(Modifier.height(8.dp))
                if (state.text.isEmpty()) {
                    Text(
                        text = "Streaming from ${state.providerName}...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    MarkdownMessageText(markdown = state.text)
                }
            }
        }
    }
}
