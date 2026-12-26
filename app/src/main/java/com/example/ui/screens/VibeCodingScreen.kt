package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AppDestination
import com.example.data.model.ConsoleDiagnostic
import com.example.data.model.ProjectFileDoc
import com.example.data.projects.ProjectBundler
import com.example.ui.components.CodeEditorView
import com.example.ui.components.ForgeCard
import com.example.ui.components.ForgePillTag
import com.example.ui.components.GradientForgeButton
import com.example.ui.components.InfoBanner
import com.example.ui.components.MarkdownMessageText
import com.example.ui.components.SandboxWebView
import com.example.ui.state.OpenForgeViewModel
import com.example.ui.state.VibeChatEntry
import com.example.ui.theme.ForgeViolet
import com.example.ui.theme.LocalForgeColors

private enum class StudioTab(val label: String) {
    CHAT("AI"),
    FILES("Files"),
    CODE("Code"),
    PREVIEW("Preview")
}

@Composable
fun VibeCodingScreen(viewModel: OpenForgeViewModel) {
    val context = LocalContext.current
    val forge = LocalForgeColors.current

    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val activeProjectId by viewModel.activeProjectId.collectAsStateWithLifecycle()
    val files by viewModel.activeProjectFiles.collectAsStateWithLifecycle()
    val openTabs by viewModel.openFilePaths.collectAsStateWithLifecycle()
    val activePath by viewModel.activeFilePath.collectAsStateWithLifecycle()
    val drafts by viewModel.unsavedDrafts.collectAsStateWithLifecycle()
    val vibeChat by viewModel.vibeChat.collectAsStateWithLifecycle()
    val generating by viewModel.vibeGenerating.collectAsStateWithLifecycle()
    val previewRevision by viewModel.previewRevision.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()

    val activeProject = remember(projects, activeProjectId) {
        projects.firstOrNull { it.id == activeProjectId }
    }
    val mergedFiles = remember(files, drafts) { viewModel.mergedProjectFiles() }
    val sandboxHtml = remember(mergedFiles, activeProject?.entryFile, previewRevision) {
        ProjectBundler.buildSandboxedHtml(mergedFiles, activeProject?.entryFile ?: "index.html")
    }

    var selectedTab by rememberSaveable { mutableStateOf(StudioTab.CHAT) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var isNewFolder by remember { mutableStateOf(false) }
    var showSearchDialog by remember { mutableStateOf(false) }

    val zipExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) viewModel.exportProjectZip(context, uri)
    }

    if (activeProject == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Rounded.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp))
            Spacer(Modifier.height(14.dp))
            Text("Vibe Coding Studio", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                "Pick a starter template or open an existing project to start coding with AI and live WebView previews.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(20.dp))
            GradientForgeButton(
                text = "Browse Templates",
                modifier = Modifier.testTag("vibe_open_templates"),
                onClick = { viewModel.navigate(AppDestination.BUILDER) }
            )
            if (projects.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = { viewModel.openProject(projects.first().id, projects.first().entryFile) }) {
                    Text("Resume ${projects.first().name}")
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Workspace Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(activeProject.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${mergedFiles.count { it.entryType != "FOLDER" }} files • ${if (drafts.isEmpty()) "Synced" else "Unsaved edits"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                IconButton(onClick = { showSearchDialog = true }) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search across files")
                }
                if (drafts.containsKey(activePath)) {
                    IconButton(
                        onClick = { viewModel.saveActiveFile() },
                        modifier = Modifier.testTag("vibe_save_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = "Save file", tint = ForgeViolet)
                    }
                }
                IconButton(
                    onClick = {
                        viewModel.refreshPreview()
                        selectedTab = StudioTab.PREVIEW
                    },
                    modifier = Modifier.testTag("vibe_preview_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.cd_run_preview))
                }
                IconButton(
                    onClick = {
                        val slug = activeProject.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "openforge_project" }
                        zipExporter.launch("$slug.zip")
                    },
                    modifier = Modifier.testTag("vibe_export_zip_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = stringResource(R.string.cd_export_zip))
                }
            }
        }
        HorizontalDivider(color = forge.borderSubtle)

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 820.dp

            if (isWide) {
                // Canonical 3-panel desktop/tablet layout: Files | Code + AI | Live Preview
                Row(modifier = Modifier.fillMaxSize()) {
                    FilesPane(
                        files = mergedFiles,
                        activePath = activePath,
                        onSelect = { viewModel.selectFileTab(it) },
                        onNewFile = { isNewFolder = false; showNewFileDialog = true },
                        onNewFolder = { isNewFolder = true; showNewFileDialog = true },
                        onDelete = { viewModel.deleteFile(it) },
                        modifier = Modifier.width(210.dp).fillMaxHeight()
                    )
                    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(forge.borderSubtle))
                    Column(modifier = Modifier.weight(1.2f).fillMaxHeight()) {
                        CodePane(
                            files = mergedFiles,
                            openTabs = openTabs,
                            activePath = activePath,
                            drafts = drafts,
                            onSelectTab = viewModel::selectFileTab,
                            onCloseTab = viewModel::closeFileTab,
                            onEdit = viewModel::updateFileDraft,
                            modifier = Modifier.weight(1f)
                        )
                        HorizontalDivider(color = forge.borderSubtle)
                        VibeChatPane(
                            entries = vibeChat,
                            generating = generating,
                            onSend = viewModel::sendVibePrompt,
                            modifier = Modifier.height(220.dp)
                        )
                    }
                    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(forge.borderSubtle))
                    PreviewPane(
                        html = sandboxHtml,
                        revision = previewRevision,
                        diagnostics = diagnostics,
                        onConsole = viewModel::addConsoleDiagnostic,
                        onClearDiagnostics = viewModel::clearDiagnostics,
                        onFixWithAi = { err ->
                            viewModel.sendVibePrompt("Fix this runtime error in the app: $err")
                        },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            } else {
                // Mobile tabbed workspace
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StudioTab.entries.forEach { tab ->
                            FilterChip(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                label = { Text(tab.label) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (selectedTab) {
                            StudioTab.CHAT -> VibeChatPane(
                                entries = vibeChat,
                                generating = generating,
                                onSend = viewModel::sendVibePrompt,
                                modifier = Modifier.fillMaxSize()
                            )
                            StudioTab.FILES -> FilesPane(
                                files = mergedFiles,
                                activePath = activePath,
                                onSelect = {
                                    viewModel.selectFileTab(it)
                                    selectedTab = StudioTab.CODE
                                },
                                onNewFile = { isNewFolder = false; showNewFileDialog = true },
                                onNewFolder = { isNewFolder = true; showNewFileDialog = true },
                                onDelete = { viewModel.deleteFile(it) },
                                modifier = Modifier.fillMaxSize()
                            )
                            StudioTab.CODE -> CodePane(
                                files = mergedFiles,
                                openTabs = openTabs,
                                activePath = activePath,
                                drafts = drafts,
                                onSelectTab = viewModel::selectFileTab,
                                onCloseTab = viewModel::closeFileTab,
                                onEdit = viewModel::updateFileDraft,
                                modifier = Modifier.fillMaxSize()
                            )
                            StudioTab.PREVIEW -> PreviewPane(
                                html = sandboxHtml,
                                revision = previewRevision,
                                diagnostics = diagnostics,
                                onConsole = viewModel::addConsoleDiagnostic,
                                onClearDiagnostics = viewModel::clearDiagnostics,
                                onFixWithAi = { err ->
                                    selectedTab = StudioTab.CHAT
                                    viewModel.sendVibePrompt("Fix this runtime error in the app: $err")
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewFileDialog) {
        var newPath by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text(if (isNewFolder) "New Folder" else "New File") },
            text = {
                OutlinedTextField(
                    value = newPath,
                    onValueChange = { newPath = it },
                    placeholder = { Text(if (isNewFolder) "components" else "components/card.js") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createNewFile(newPath, isFolder = isNewFolder)
                        showNewFileDialog = false
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFileDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showSearchDialog) {
        var query by remember { mutableStateOf("") }
        val matches = remember(mergedFiles, query) {
            if (query.isBlank()) emptyList()
            else mergedFiles.filter { it.entryType != "FOLDER" && it.content.contains(query, ignoreCase = true) }
        }
        AlertDialog(
            onDismissRequest = { showSearchDialog = false },
            title = { Text("Search Across Files") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Find symbol or text...") },
                        singleLine = true
                    )
                    matches.take(8).forEach { file ->
                        Text(
                            text = file.path,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.selectFileTab(file.path)
                                    selectedTab = StudioTab.CODE
                                    showSearchDialog = false
                                }
                                .padding(vertical = 6.dp)
                        )
                    }
                    if (query.isNotBlank() && matches.isEmpty()) {
                        Text("No matches found.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSearchDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun FilesPane(
    files: List<ProjectFileDoc>,
    activePath: String?,
    onSelect: (String) -> Unit,
    onNewFile: () -> Unit,
    onNewFolder: () -> Unit,
    onDelete: (ProjectFileDoc) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.background(MaterialTheme.colorScheme.surface)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("EXPLORER", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row {
                IconButton(onClick = onNewFile) {
                    Icon(Icons.Rounded.NoteAdd, contentDescription = stringResource(R.string.cd_new_file), modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onNewFolder) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Create folder", modifier = Modifier.size(18.dp))
                }
            }
        }
        LazyColumn(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
            items(files, key = { it.id.ifBlank { it.path } }) { file ->
                val isSelected = file.path == activePath
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surface)
                        .clickable { if (file.entryType != "FOLDER") onSelect(file.path) }
                        .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (file.entryType == "FOLDER") Icons.Rounded.Folder else Icons.Rounded.Description,
                        contentDescription = null,
                        tint = if (isSelected) ForgeViolet else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = file.path,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { onDelete(file) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete file", modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CodePane(
    files: List<ProjectFileDoc>,
    openTabs: List<String>,
    activePath: String?,
    drafts: Map<String, String>,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onEdit: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (openTabs.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                openTabs.forEach { tabPath ->
                    val active = tabPath == activePath
                    val dirty = drafts.containsKey(tabPath)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { onSelectTab(tabPath) }
                            .padding(start = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${tabPath.substringAfterLast("/")}${if (dirty) " •" else ""}",
                            style = MaterialTheme.typography.labelMedium
                        )
                        IconButton(onClick = { onCloseTab(tabPath) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close tab", modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }

        val currentFile = files.firstOrNull { it.path == activePath }
        if (currentFile != null) {
            CodeEditorView(
                code = drafts[currentFile.path] ?: currentFile.content,
                language = currentFile.language,
                onCodeChange = { onEdit(currentFile.path, it) },
                modifier = Modifier.weight(1f)
            )
        } else {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Select a file from Explorer to edit.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun VibeChatPane(
    entries: List<VibeChatEntry>,
    generating: Boolean,
    onSend: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var prompt by rememberSaveable { mutableStateOf("") }
    Column(modifier = modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (entries.isEmpty()) {
                item {
                    ForgeCard(contentPadding = 12.dp) {
                        Text("Describe your change in plain English", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Try: \"Add a dark/light toggle\", \"Make the layout more modern\", or \"Add a search filter\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            items(entries, key = { it.id }) { entry ->
                ForgeCard(contentPadding = 12.dp) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (entry.isUser) "You" else "OpenForge AI",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (entry.isUser) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                        )
                        if (entry.demoMode) ForgePillTag("DEMO", tint = LocalForgeColors.current.statusWarning)
                    }
                    Spacer(Modifier.height(4.dp))
                    MarkdownMessageText(entry.content)
                    if (entry.appliedFiles.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            entry.appliedFiles.forEach { path -> ForgePillTag("Updated: $path") }
                        }
                    }
                }
            }
            if (generating) {
                item {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("Forging incremental edits...", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                placeholder = { Text("Ask AI to build or modify files...") },
                maxLines = 2,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).testTag("vibe_prompt_input")
            )
            IconButton(
                onClick = {
                    val value = prompt
                    prompt = ""
                    onSend(value)
                },
                enabled = prompt.isNotBlank() && !generating,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (prompt.isNotBlank() && !generating) ForgeViolet else MaterialTheme.colorScheme.surfaceContainerHighest)
                    .testTag("vibe_send_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Apply AI edit")
            }
        }
    }
}

@Composable
private fun PreviewPane(
    html: String,
    revision: Int,
    diagnostics: List<ConsoleDiagnostic>,
    onConsole: (String, String, String, Int) -> Unit,
    onClearDiagnostics: () -> Unit,
    onFixWithAi: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val forge = LocalForgeColors.current
    Column(modifier = modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ForgePillTag("Isolated Sandbox Preview", tint = forge.statusAvailable)
            if (diagnostics.isNotEmpty()) {
                Text(
                    "Clear logs (${diagnostics.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable(onClick = onClearDiagnostics)
                )
            }
        }

        SandboxWebView(
            htmlPayload = html,
            revision = revision,
            onConsoleMessage = onConsole,
            modifier = Modifier.weight(1f).fillMaxWidth()
        )

        if (diagnostics.isNotEmpty()) {
            val latestErr = diagnostics.firstOrNull { it.level.equals("ERROR", ignoreCase = true) }
            if (latestErr != null) {
                InfoBanner(
                    text = latestErr.message,
                    accentColor = forge.statusError,
                    backgroundColor = forge.statusErrorBg,
                    icon = Icons.Rounded.AutoFixHigh,
                    actionLabel = "Fix w/ AI",
                    onAction = { onFixWithAi(latestErr.message) }
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(forge.codeBackground)
                    .border(1.dp, forge.borderSubtle, RoundedCornerShape(10.dp))
                    .padding(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.BugReport, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                    Text("Console Diagnostics", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                diagnostics.take(3).forEach { entry ->
                    Text(
                        text = "[${entry.level}] ${entry.message}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (entry.level == "ERROR") forge.statusError else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
