package com.example.ui.state

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.ChatTurn
import com.example.data.ai.ModelCatalogRegistry
import com.example.data.ai.OpenAiCompatibleAdapter
import com.example.data.ai.ProviderException
import com.example.data.ai.SmartAiRouter
import com.example.data.firebase.OpenForgeRepository
import com.example.data.model.AppDestination
import com.example.data.model.ChatMode
import com.example.data.model.ConsoleDiagnostic
import com.example.data.model.ConversationDoc
import com.example.data.model.MessageDoc
import com.example.data.model.ModelCapability
import com.example.data.model.ModelEntry
import com.example.data.model.ModelFilter
import com.example.data.model.ModelSort
import com.example.data.model.ModelStatus
import com.example.data.model.ProjectCategory
import com.example.data.model.ProjectDoc
import com.example.data.model.ProjectFileDoc
import com.example.data.model.ProjectTemplate
import com.example.data.model.ProviderId
import com.example.data.model.TemplateFileSpec
import com.example.data.model.UserProfileDoc
import com.example.data.projects.AiCodeParser
import com.example.data.projects.ProjectBundler
import com.example.data.projects.ProjectTemplates
import com.example.data.security.ProviderQuotaInfo
import com.example.data.security.SecureKeyVault
import com.example.data.security.SessionQuotaTracker
import com.example.ui.theme.ThemeMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface StreamState {
    data object Idle : StreamState
    data class Streaming(
        val modelId: String,
        val modelName: String,
        val providerName: String,
        val text: String,
        val fallbackNotice: String? = null,
        val demoMode: Boolean = false
    ) : StreamState
    data class Error(val modelId: String, val message: String) : StreamState
}

data class VibeChatEntry(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val content: String,
    val appliedFiles: List<String> = emptyList(),
    val demoMode: Boolean = false,
    val fallbackNotice: String? = null
)

data class AttachedFile(
    val name: String,
    val content: String
)

data class ProviderTestResult(
    val provider: ProviderId,
    val success: Boolean,
    val message: String
)

@OptIn(ExperimentalCoroutinesApi::class)
class OpenForgeViewModel(
    private val uid: String,
    private val repository: OpenForgeRepository,
    private val keyVault: SecureKeyVault,
    private val quotaTracker: SessionQuotaTracker,
    private val adapter: OpenAiCompatibleAdapter = OpenAiCompatibleAdapter()
) : ViewModel() {

    private val _destination = MutableStateFlow(AppDestination.HOME)
    val destination: StateFlow<AppDestination> = _destination.asStateFlow()

    private val _snackbar = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbar: SharedFlow<String> = _snackbar.asSharedFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    // --- Profile & Preferences (Firestore synced) ---
    val profile: StateFlow<UserProfileDoc?> = repository.observeProfile(uid)
        .catch { err ->
            handleStreamError(err, "Unable to sync profile")
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val themeMode: StateFlow<ThemeMode> = profile
        .let { flow ->
            val mapped = MutableStateFlow(ThemeMode.OBSIDIAN)
            viewModelScope.launch {
                flow.collect { doc ->
                    val name = doc?.themeMode ?: "OBSIDIAN"
                    mapped.value = ThemeMode.entries.firstOrNull { it.name == name } ?: ThemeMode.OBSIDIAN
                }
            }
            mapped.asStateFlow()
        }

    // --- Provider Keys (On-device Encrypted Vault only) ---
    private val _configuredProviders = MutableStateFlow(keyVault.configuredProviders())
    val configuredProviders: StateFlow<Set<ProviderId>> = _configuredProviders.asStateFlow()

    private val _ollamaUrl = MutableStateFlow(keyVault.getOllamaBaseUrl())
    val ollamaUrl: StateFlow<String> = _ollamaUrl.asStateFlow()

    private val _providerTestResults = MutableStateFlow<Map<ProviderId, ProviderTestResult>>(emptyMap())
    val providerTestResults: StateFlow<Map<ProviderId, ProviderTestResult>> = _providerTestResults.asStateFlow()

    val quotas: StateFlow<Map<ProviderId, ProviderQuotaInfo>> = quotaTracker.quotas

    // --- Model Catalog & Discovery ---
    private val _catalog = MutableStateFlow(ModelCatalogRegistry.baselineModels)
    val catalog: StateFlow<List<ModelEntry>> = _catalog.asStateFlow()

    private val _catalogLoading = MutableStateFlow(false)
    val catalogLoading: StateFlow<Boolean> = _catalogLoading.asStateFlow()

    private val _catalogStatusNote = MutableStateFlow("Showing curated free-tier catalog. Pull or tap refresh for live API listings.")
    val catalogStatusNote: StateFlow<String> = _catalogStatusNote.asStateFlow()

    private val _modelSearch = MutableStateFlow("")
    val modelSearch: StateFlow<String> = _modelSearch.asStateFlow()

    private val _modelFilter = MutableStateFlow(ModelFilter.ALL)
    val modelFilter: StateFlow<ModelFilter> = _modelFilter.asStateFlow()

    private val _modelSort = MutableStateFlow(ModelSort.AVAILABILITY)
    val modelSort: StateFlow<ModelSort> = _modelSort.asStateFlow()

    private val _compareIds = MutableStateFlow<List<String>>(emptyList())
    val compareIds: StateFlow<List<String>> = _compareIds.asStateFlow()

    // --- Conversations & Chat ---
    val conversations: StateFlow<List<ConversationDoc>> = repository.observeConversations(uid)
        .catch { err ->
            handleStreamError(err, "Unable to sync conversations")
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    val activeMessages: StateFlow<List<MessageDoc>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeMessages(uid, convId)
                .catch { err ->
                    handleStreamError(err, "Unable to sync messages")
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _chatMode = MutableStateFlow(ChatMode.SINGLE)
    val chatMode: StateFlow<ChatMode> = _chatMode.asStateFlow()

    private val _selectedChatModelIds = MutableStateFlow(listOf("openrouter/free"))
    val selectedChatModelIds: StateFlow<List<String>> = _selectedChatModelIds.asStateFlow()

    private val _useSmartRouter = MutableStateFlow(true)
    val useSmartRouter: StateFlow<Boolean> = _useSmartRouter.asStateFlow()

    private val _systemPromptDraft = MutableStateFlow("You are OpenForge AI, a concise, accurate senior software engineer and helpful assistant.")
    val systemPromptDraft: StateFlow<String> = _systemPromptDraft.asStateFlow()

    private val _temperatureDraft = MutableStateFlow(0.7)
    val temperatureDraft: StateFlow<Double> = _temperatureDraft.asStateFlow()

    private val _maxTokensDraft = MutableStateFlow(2048)
    val maxTokensDraft: StateFlow<Int> = _maxTokensDraft.asStateFlow()

    private val _attachedFile = MutableStateFlow<AttachedFile?>(null)
    val attachedFile: StateFlow<AttachedFile?> = _attachedFile.asStateFlow()

    private val _multiStreams = MutableStateFlow<Map<String, StreamState>>(emptyMap())
    val multiStreams: StateFlow<Map<String, StreamState>> = _multiStreams.asStateFlow()

    private val _isStreamingChat = MutableStateFlow(false)
    val isStreamingChat: StateFlow<Boolean> = _isStreamingChat.asStateFlow()

    private val _chatFallbackBanner = MutableStateFlow<String?>(null)
    val chatFallbackBanner: StateFlow<String?> = _chatFallbackBanner.asStateFlow()

    private var activeChatJobs: MutableList<Job> = mutableListOf()

    // --- Projects & Vibe Coding Studio ---
    val projects: StateFlow<List<ProjectDoc>> = repository.observeProjects(uid)
        .catch { err ->
            handleStreamError(err, "Unable to sync projects")
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _activeProjectId = MutableStateFlow<String?>(null)
    val activeProjectId: StateFlow<String?> = _activeProjectId.asStateFlow()

    val activeProjectFiles: StateFlow<List<ProjectFileDoc>> = _activeProjectId
        .flatMapLatest { projId ->
            if (projId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeProjectFiles(uid, projId)
                .catch { err ->
                    handleStreamError(err, "Unable to sync project files")
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _openFilePaths = MutableStateFlow<List<String>>(emptyList())
    val openFilePaths: StateFlow<List<String>> = _openFilePaths.asStateFlow()

    private val _activeFilePath = MutableStateFlow<String?>(null)
    val activeFilePath: StateFlow<String?> = _activeFilePath.asStateFlow()

    private val _unsavedDrafts = MutableStateFlow<Map<String, String>>(emptyMap())
    val unsavedDrafts: StateFlow<Map<String, String>> = _unsavedDrafts.asStateFlow()

    private val _vibeChat = MutableStateFlow<List<VibeChatEntry>>(emptyList())
    val vibeChat: StateFlow<List<VibeChatEntry>> = _vibeChat.asStateFlow()

    private val _vibeGenerating = MutableStateFlow(false)
    val vibeGenerating: StateFlow<Boolean> = _vibeGenerating.asStateFlow()

    private val _previewRevision = MutableStateFlow(0)
    val previewRevision: StateFlow<Int> = _previewRevision.asStateFlow()

    private val _diagnostics = MutableStateFlow<List<ConsoleDiagnostic>>(emptyList())
    val diagnostics: StateFlow<List<ConsoleDiagnostic>> = _diagnostics.asStateFlow()

    private val _pendingChatPrompt = MutableStateFlow("")
    val pendingChatPrompt: StateFlow<String> = _pendingChatPrompt.asStateFlow()

    private val _pendingVibePrompt = MutableStateFlow("")
    val pendingVibePrompt: StateFlow<String> = _pendingVibePrompt.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile().onFailure {
                _syncError.value = it.localizedMessage ?: "Failed to initialize cloud profile"
            }
        }
        refreshLiveCatalog()
    }

    private fun handleStreamError(error: Throwable, fallbackMessage: String) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        _syncError.value = fsError?.message ?: fallbackMessage
    }

    fun dismissSyncError() {
        _syncError.value = null
    }

    fun navigate(dest: AppDestination) {
        _destination.value = dest
    }

    fun consumePendingChatPrompt(): String {
        val value = _pendingChatPrompt.value
        _pendingChatPrompt.value = ""
        return value
    }

    fun consumePendingVibePrompt(): String {
        val value = _pendingVibePrompt.value
        _pendingVibePrompt.value = ""
        return value
    }

    fun routeFromDashboard(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return
        if (SmartAiRouter.isBuildProjectIntent(trimmed)) {
            _pendingVibePrompt.value = trimmed
            _destination.value = AppDestination.VIBE
            if (_activeProjectId.value == null) {
                createAndOpenBlankProject(
                    name = trimmed.split(" ").take(4).joinToString(" ").replaceFirstChar { it.uppercase() }.take(40),
                    description = trimmed,
                    category = ProjectCategory.WEB_APPS
                ) {
                    sendVibePrompt(trimmed)
                }
            } else {
                sendVibePrompt(trimmed)
            }
        } else {
            _pendingChatPrompt.value = trimmed
            _destination.value = AppDestination.CHAT
        }
    }

    // --- Catalog Actions ---

    fun refreshLiveCatalog() {
        if (_catalogLoading.value) return
        viewModelScope.launch {
            _catalogLoading.value = true
            val liveEntries = mutableListOf<ModelEntry>()
            val statuses = mutableListOf<String>()

            val kiloResult = adapter.fetchLiveModels(ProviderId.KILO, keyVault.getApiKey(ProviderId.KILO))
            kiloResult.onSuccess {
                liveEntries.addAll(it)
                if (it.isNotEmpty()) statuses.add("Kilo: ${it.size} free")
            }.onFailure {
                statuses.add("Kilo: offline")
            }

            val orResult = adapter.fetchLiveModels(ProviderId.OPENROUTER, keyVault.getApiKey(ProviderId.OPENROUTER))
            orResult.onSuccess {
                liveEntries.addAll(it)
                if (it.isNotEmpty()) statuses.add("OpenRouter: ${it.size} free")
            }.onFailure {
                statuses.add("OpenRouter: offline")
            }

            if (_ollamaUrl.value.isNotBlank()) {
                val ollamaResult = adapter.fetchLiveModels(ProviderId.OLLAMA, ollamaBaseUrl = _ollamaUrl.value)
                ollamaResult.onSuccess {
                    liveEntries.addAll(it)
                    if (it.isNotEmpty()) statuses.add("Ollama: ${it.size} local")
                }
            }

            _catalog.value = ModelCatalogRegistry.mergeWithLive(liveEntries)
            _catalogStatusNote.value = if (statuses.isEmpty()) {
                "Showing curated free-tier catalog (tap refresh to retry live APIs)."
            } else {
                "Live catalog synced • ${statuses.joinToString(" | ")}"
            }
            _catalogLoading.value = false
        }
    }

    fun setModelSearch(query: String) {
        _modelSearch.value = query
    }

    fun setModelFilter(filter: ModelFilter) {
        _modelFilter.value = filter
    }

    fun setModelSort(sort: ModelSort) {
        _modelSort.value = sort
    }

    fun toggleFavoriteModel(modelId: String) {
        val current = profile.value?.favoriteModelIds.orEmpty().toMutableList()
        if (current.contains(modelId)) current.remove(modelId) else current.add(0, modelId)
        viewModelScope.launch {
            repository.updatePreferences(mapOf("favoriteModelIds" to current.take(100)))
                .onFailure { _snackbar.tryEmit("Couldn't save favorite: ${it.localizedMessage}") }
        }
    }

    fun toggleCompareModel(modelId: String) {
        val current = _compareIds.value.toMutableList()
        if (current.contains(modelId)) {
            current.remove(modelId)
        } else {
            if (current.size >= 4) {
                _snackbar.tryEmit("Compare up to 4 models side by side.")
                return
            }
            current.add(modelId)
        }
        _compareIds.value = current
    }

    fun clearCompareSelection() {
        _compareIds.value = emptyList()
    }

    fun startChatWithModel(modelId: String) {
        _selectedChatModelIds.value = listOf(modelId)
        _chatMode.value = ChatMode.SINGLE
        _useSmartRouter.value = false
        _activeConversationId.value = null
        _destination.value = AppDestination.CHAT
    }

    // --- Chat Actions ---

    fun setChatMode(mode: ChatMode) {
        _chatMode.value = mode
        if (mode == ChatMode.MULTI && _selectedChatModelIds.value.size < 2) {
            val defaults = _catalog.value.take(2).map { it.id }
            _selectedChatModelIds.value = (_selectedChatModelIds.value + defaults).distinct().take(2)
        } else if (mode == ChatMode.SINGLE && _selectedChatModelIds.value.size > 1) {
            _selectedChatModelIds.value = listOf(_selectedChatModelIds.value.first())
        }
    }

    fun toggleSelectedChatModel(modelId: String) {
        val current = _selectedChatModelIds.value.toMutableList()
        if (_chatMode.value == ChatMode.SINGLE) {
            _selectedChatModelIds.value = listOf(modelId)
            _useSmartRouter.value = false
        } else {
            if (current.contains(modelId) && current.size > 1) {
                current.remove(modelId)
            } else if (!current.contains(modelId)) {
                if (current.size >= 3) {
                    _snackbar.tryEmit("Multi-Model Chat supports up to 3 models simultaneously.")
                    return
                }
                current.add(modelId)
            }
            _selectedChatModelIds.value = current
        }
    }

    fun setUseSmartRouter(enabled: Boolean) {
        _useSmartRouter.value = enabled
    }

    fun updateChatConfig(systemPrompt: String, temperature: Double, maxTokens: Int) {
        _systemPromptDraft.value = systemPrompt
        _temperatureDraft.value = temperature.coerceIn(0.0, 2.0)
        _maxTokensDraft.value = maxTokens.coerceIn(128, 16384)
        val convId = _activeConversationId.value
        if (!convId.isNullOrBlank()) {
            viewModelScope.launch {
                repository.updateConversation(
                    convId,
                    mapOf(
                        "systemPrompt" to systemPrompt.take(8000),
                        "temperature" to _temperatureDraft.value,
                        "maxTokens" to _maxTokensDraft.value.toLong()
                    )
                )
            }
        }
    }

    fun startNewConversation() {
        stopStreaming()
        _activeConversationId.value = null
        _chatFallbackBanner.value = null
        _multiStreams.value = emptyMap()
        _attachedFile.value = null
    }

    fun selectConversation(conv: ConversationDoc) {
        stopStreaming()
        _activeConversationId.value = conv.id
        _chatMode.value = if (conv.mode == "MULTI") ChatMode.MULTI else ChatMode.SINGLE
        _selectedChatModelIds.value = conv.modelIds.ifEmpty { listOf("openrouter/free") }
        _systemPromptDraft.value = conv.systemPrompt ?: profile.value?.defaultSystemPrompt.orEmpty()
        _temperatureDraft.value = conv.temperature ?: profile.value?.defaultTemperature ?: 0.7
        _maxTokensDraft.value = (conv.maxTokens ?: profile.value?.defaultMaxTokens ?: 2048L).toInt()
        _chatFallbackBanner.value = conv.fallbackNotice
        _destination.value = AppDestination.CHAT
    }

    fun deleteConversation(conversationId: String) {
        if (_activeConversationId.value == conversationId) {
            _activeConversationId.value = null
        }
        viewModelScope.launch {
            repository.deleteConversation(conversationId)
                .onFailure { _snackbar.tryEmit("Delete failed: ${it.localizedMessage}") }
        }
    }

    fun attachDocument(context: Context, uri: Uri, displayName: String) {
        viewModelScope.launch {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.bufferedReader(Charsets.UTF_8).readText().take(15_000)
                }.orEmpty()
            }.onSuccess { content ->
                if (content.isBlank()) {
                    _snackbar.tryEmit("Selected file is empty.")
                } else {
                    _attachedFile.value = AttachedFile(name = displayName.take(80), content = content)
                    _snackbar.tryEmit("Attached $displayName")
                }
            }.onFailure {
                _snackbar.tryEmit("Couldn't read file: ${it.localizedMessage}")
            }
        }
    }

    fun clearAttachment() {
        _attachedFile.value = null
    }

    fun stopStreaming() {
        activeChatJobs.forEach { it.cancel() }
        activeChatJobs.clear()
        _isStreamingChat.value = false
    }

    fun sendChatMessage(rawPrompt: String, editMessageId: String? = null) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _isStreamingChat.value) return
        val attachment = _attachedFile.value
        _attachedFile.value = null
        _chatFallbackBanner.value = null

        viewModelScope.launch {
            val convId = _activeConversationId.value ?: run {
                val created = repository.createConversation(
                    title = prompt.take(56),
                    modelIds = _selectedChatModelIds.value,
                    mode = _chatMode.value.name,
                    systemPrompt = _systemPromptDraft.value,
                    temperature = _temperatureDraft.value,
                    maxTokens = _maxTokensDraft.value.toLong()
                )
                created.getOrElse {
                    _snackbar.tryEmit("Failed to start conversation: ${it.localizedMessage}")
                    return@launch
                }.also { _activeConversationId.value = it }
            }

            if (editMessageId != null) {
                repository.updateMessageContent(convId, editMessageId, prompt)
            } else {
                repository.addMessage(
                    conversationId = convId,
                    role = "user",
                    content = prompt,
                    attachmentName = attachment?.name,
                    attachmentPreview = attachment?.content?.take(1200)
                )
            }

            val historyTurns = activeMessages.value
                .takeLast(14)
                .map { ChatTurn(role = it.role, content = it.content) } +
                listOf(
                    ChatTurn(
                        role = "user",
                        content = if (attachment != null) {
                            "$prompt\n\n[Attached file: ${attachment.name}]\n```\n${attachment.content.take(8000)}\n```"
                        } else {
                            prompt
                        }
                    )
                )

            val fallbackEnabled = profile.value?.fallbackEnabled ?: true
            val configured = _configuredProviders.value
            val targets: List<ModelEntry> = if (_chatMode.value == ChatMode.MULTI) {
                _selectedChatModelIds.value.mapNotNull { id -> _catalog.value.firstOrNull { it.id == id } }
                    .ifEmpty { _catalog.value.take(2) }
            } else {
                val route = SmartAiRouter.selectRoute(
                    prompt = prompt,
                    attachmentLength = attachment?.content?.length ?: 0,
                    catalog = _catalog.value,
                    configuredProviders = configured,
                    preferredModelId = _selectedChatModelIds.value.firstOrNull(),
                    preferredCodingModelId = profile.value?.preferredCodingModelId,
                    fallbackEnabled = fallbackEnabled,
                    respectManualSelection = !_useSmartRouter.value
                )
                listOf(route.primaryModel)
            }

            _isStreamingChat.value = true
            _multiStreams.value = targets.associate { model ->
                model.id to StreamState.Streaming(
                    modelId = model.id,
                    modelName = model.displayName,
                    providerName = model.provider.displayName,
                    text = "",
                    demoMode = model.resolveStatus(configured) != ModelStatus.AVAILABLE
                )
            }

            activeChatJobs.clear()
            targets.forEach { targetModel ->
                val job = viewModelScope.launch {
                    streamSingleReply(
                        convId = convId,
                        prompt = prompt,
                        targetModel = targetModel,
                        historyTurns = historyTurns,
                        attachmentLength = attachment?.content?.length ?: 0,
                        fallbackEnabled = fallbackEnabled
                    )
                }
                activeChatJobs.add(job)
            }
            activeChatJobs.forEach { it.join() }
            _isStreamingChat.value = false
        }
    }

    fun regenerateLastReply() {
        val lastUser = activeMessages.value.lastOrNull { it.role == "user" } ?: return
        val lastAssistant = activeMessages.value.lastOrNull { it.role == "assistant" }
        val convId = _activeConversationId.value ?: return
        viewModelScope.launch {
            if (lastAssistant != null) {
                repository.deleteMessage(convId, lastAssistant.id)
            }
            sendChatMessage(lastUser.content)
        }
    }

    private suspend fun streamSingleReply(
        convId: String,
        prompt: String,
        targetModel: ModelEntry,
        historyTurns: List<ChatTurn>,
        attachmentLength: Int,
        fallbackEnabled: Boolean
    ) {
        val configured = _configuredProviders.value
        val route = SmartAiRouter.selectRoute(
            prompt = prompt,
            attachmentLength = attachmentLength,
            catalog = _catalog.value,
            configuredProviders = configured,
            preferredModelId = targetModel.id,
            preferredCodingModelId = profile.value?.preferredCodingModelId,
            fallbackEnabled = fallbackEnabled,
            respectManualSelection = true
        )

        val candidates = listOf(targetModel) + route.fallbackCandidates.filter { it.id != targetModel.id }
        val availableCandidates = candidates.filter { it.resolveStatus(configured) == ModelStatus.AVAILABLE }

        if (availableCandidates.isEmpty()) {
            // Clearly labeled Demo Mode response when no key is stored
            val sb = StringBuilder()
            SmartAiRouter.streamDemoResponse(prompt, targetModel, route.intent, isVibeCoding = false)
                .collect { delta ->
                    sb.append(delta)
                    updateStreamSlot(
                        targetModel.id,
                        StreamState.Streaming(
                            modelId = targetModel.id,
                            modelName = targetModel.displayName,
                            providerName = "${targetModel.provider.displayName} (Demo)",
                            text = sb.toString(),
                            demoMode = true
                        )
                    )
                }
            repository.addMessage(
                conversationId = convId,
                role = "assistant",
                content = sb.toString(),
                modelId = targetModel.id,
                providerName = targetModel.provider.displayName,
                demoMode = true
            )
            updateStreamSlot(targetModel.id, StreamState.Idle)
            return
        }

        var lastError: Exception? = null
        for ((idx, model) in availableCandidates.withIndex()) {
            val isFallback = idx > 0
            val notice = if (isFallback) {
                "Primary model unavailable — switched to fallback ${model.displayName} (${model.provider.displayName})."
            } else null
            if (notice != null) {
                _chatFallbackBanner.value = notice
                repository.updateConversation(convId, mapOf("fallbackNotice" to notice))
            }

            val sb = StringBuilder()
            try {
                quotaTracker.recordRequest(model.provider)
                adapter.streamChatCompletion(
                    provider = model.provider,
                    modelId = model.id,
                    messages = historyTurns,
                    systemPrompt = _systemPromptDraft.value,
                    temperature = _temperatureDraft.value,
                    maxTokens = _maxTokensDraft.value,
                    apiKey = keyVault.getApiKey(model.provider),
                    ollamaBaseUrl = _ollamaUrl.value
                ).collect { delta ->
                    sb.append(delta)
                    updateStreamSlot(
                        targetModel.id,
                        StreamState.Streaming(
                            modelId = model.id,
                            modelName = model.displayName,
                            providerName = model.provider.displayName,
                            text = sb.toString(),
                            fallbackNotice = notice,
                            demoMode = false
                        )
                    )
                }
                if (sb.isNotBlank()) {
                    repository.addMessage(
                        conversationId = convId,
                        role = "assistant",
                        content = sb.toString(),
                        modelId = model.id,
                        providerName = model.provider.displayName,
                        fallbackUsed = isFallback,
                        demoMode = false
                    )
                    updateStreamSlot(targetModel.id, StreamState.Idle)
                    return
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ProviderException) {
                if (e.statusCode == 429) quotaTracker.recordRateLimit(model.provider)
                lastError = e
                if (!e.retryableForFallback || !fallbackEnabled) break
            } catch (e: Exception) {
                lastError = e
                if (!fallbackEnabled) break
            }
        }

        val errMsg = lastError?.localizedMessage ?: "Generation failed across available providers."
        updateStreamSlot(targetModel.id, StreamState.Error(targetModel.id, errMsg))
        _snackbar.tryEmit(errMsg)
    }

    private fun updateStreamSlot(slotId: String, state: StreamState) {
        val current = _multiStreams.value.toMutableMap()
        if (state is StreamState.Idle) {
            current.remove(slotId)
        } else {
            current[slotId] = state
        }
        _multiStreams.value = current
    }

    // --- Projects & Vibe Coding Studio ---

    fun openTemplate(template: ProjectTemplate) {
        viewModelScope.launch {
            repository.createProjectWithFiles(
                name = template.name,
                description = template.description,
                category = template.category.label,
                techStack = template.techStack,
                templateId = template.id,
                entryFile = template.entryFile,
                files = template.files
            ).onSuccess { projId ->
                openProject(projId, template.entryFile)
                _vibeChat.value = listOf(
                    VibeChatEntry(
                        isUser = false,
                        content = "Loaded **${template.name}** starter (${template.files.size} files). Ask me to customize styles, add features, or fix bugs!",
                        appliedFiles = template.files.map { it.path }
                    )
                )
            }.onFailure {
                _snackbar.tryEmit("Failed to create project: ${it.localizedMessage}")
            }
        }
    }

    fun createAndOpenBlankProject(
        name: String,
        description: String,
        category: ProjectCategory,
        onCreated: (() -> Unit)? = null
    ) {
        val starterFiles = listOf(
            TemplateFileSpec(
                path = "index.html",
                language = "html",
                content = """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>${name.ifBlank { "OpenForge App" }}</title>
  <link rel="stylesheet" href="styles.css" />
</head>
<body>
  <main class="container">
    <h1>${name.ifBlank { "OpenForge App" }}</h1>
    <p>$description</p>
  </main>
  <script src="app.js"></script>
</body>
</html>"""
            ),
            TemplateFileSpec("styles.css", "css", "body { background:#09090B; color:#FAFAFA; font-family:system-ui,sans-serif; padding:24px; } .container { max-width:640px; margin:0 auto; }"),
            TemplateFileSpec("app.js", "javascript", "console.log('OpenForge workspace ready.');")
        )
        viewModelScope.launch {
            repository.createProjectWithFiles(
                name = name.ifBlank { "New Forge Project" },
                description = description.ifBlank { "Built with OpenForge AI Vibe Coding Studio" },
                category = category.label,
                techStack = "HTML, CSS, JavaScript",
                templateId = null,
                entryFile = "index.html",
                files = starterFiles
            ).onSuccess { projId ->
                openProject(projId, "index.html")
                onCreated?.invoke()
            }.onFailure {
                _snackbar.tryEmit("Failed to create project: ${it.localizedMessage}")
            }
        }
    }

    fun openProject(projectId: String, initialFile: String = "index.html") {
        _activeProjectId.value = projectId
        _activeFilePath.value = initialFile
        _openFilePaths.value = listOf(initialFile)
        _unsavedDrafts.value = emptyMap()
        _diagnostics.value = emptyList()
        _previewRevision.value += 1
        _destination.value = AppDestination.VIBE
    }

    fun deleteProject(projectId: String) {
        if (_activeProjectId.value == projectId) {
            _activeProjectId.value = null
            _openFilePaths.value = emptyList()
            _activeFilePath.value = null
        }
        viewModelScope.launch {
            repository.deleteProject(projectId)
                .onFailure { _snackbar.tryEmit("Delete failed: ${it.localizedMessage}") }
        }
    }

    fun selectFileTab(path: String) {
        _activeFilePath.value = path
        if (!_openFilePaths.value.contains(path)) {
            _openFilePaths.value = _openFilePaths.value + path
        }
    }

    fun closeFileTab(path: String) {
        val next = _openFilePaths.value.filter { it != path }
        _openFilePaths.value = next
        if (_activeFilePath.value == path) {
            _activeFilePath.value = next.lastOrNull()
        }
    }

    fun updateFileDraft(path: String, newContent: String) {
        val updated = _unsavedDrafts.value.toMutableMap()
        updated[path] = newContent
        _unsavedDrafts.value = updated
    }

    fun saveActiveFile() {
        val projectId = _activeProjectId.value ?: return
        val path = _activeFilePath.value ?: return
        val draft = _unsavedDrafts.value[path] ?: return
        val existing = activeProjectFiles.value.firstOrNull { it.path == path }
        viewModelScope.launch {
            repository.upsertProjectFile(
                projectId = projectId,
                existingFileId = existing?.id,
                filePath = path,
                language = existing?.language ?: AiCodeParser.inferLanguage(path),
                content = draft
            ).onSuccess {
                val next = _unsavedDrafts.value.toMutableMap()
                next.remove(path)
                _unsavedDrafts.value = next
                _previewRevision.value += 1
                _snackbar.tryEmit("Saved $path")
            }.onFailure {
                _snackbar.tryEmit("Save failed: ${it.localizedMessage}")
            }
        }
    }

    fun createNewFile(rawPath: String, isFolder: Boolean = false) {
        val projectId = _activeProjectId.value ?: return
        val clean = AiCodeParser.sanitizePath(rawPath) ?: run {
            _snackbar.tryEmit("Invalid file path.")
            return
        }
        viewModelScope.launch {
            repository.upsertProjectFile(
                projectId = projectId,
                existingFileId = null,
                filePath = clean,
                language = if (isFolder) "folder" else AiCodeParser.inferLanguage(clean),
                content = if (isFolder) "" else "// Created in OpenForge AI\n",
                entryType = if (isFolder) "FOLDER" else "FILE"
            ).onSuccess {
                if (!isFolder) selectFileTab(clean)
                _snackbar.tryEmit("Created $clean")
            }.onFailure {
                _snackbar.tryEmit("Couldn't create file: ${it.localizedMessage}")
            }
        }
    }

    fun deleteFile(file: ProjectFileDoc) {
        val projectId = _activeProjectId.value ?: return
        viewModelScope.launch {
            repository.deleteProjectFile(projectId, file.id)
                .onSuccess {
                    closeFileTab(file.path)
                    _previewRevision.value += 1
                }
                .onFailure { _snackbar.tryEmit("Couldn't delete file: ${it.localizedMessage}") }
        }
    }

    fun addConsoleDiagnostic(level: String, message: String, source: String, line: Int) {
        val entry = ConsoleDiagnostic(
            id = UUID.randomUUID().toString(),
            level = level,
            message = message.take(300),
            source = source.take(120),
            lineNumber = line
        )
        _diagnostics.value = (listOf(entry) + _diagnostics.value).take(40)
    }

    fun clearDiagnostics() {
        _diagnostics.value = emptyList()
    }

    fun refreshPreview() {
        _previewRevision.value += 1
    }

    fun exportProjectZip(context: Context, uri: Uri) {
        viewModelScope.launch {
            val files = mergedProjectFiles()
            ProjectBundler.exportZipToUri(context, uri, files)
                .onSuccess { count -> _snackbar.tryEmit("Exported $count file${if (count == 1) "" else "s"} to ZIP archive.") }
                .onFailure { _snackbar.tryEmit("ZIP export failed: ${it.localizedMessage}") }
        }
    }

    fun mergedProjectFiles(): List<ProjectFileDoc> {
        val drafts = _unsavedDrafts.value
        return activeProjectFiles.value.map { file ->
            val draft = drafts[file.path]
            if (draft != null) file.copy(content = draft) else file
        }
    }

    fun sendVibePrompt(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        val projectId = _activeProjectId.value ?: return
        if (prompt.isEmpty() || _vibeGenerating.value) return

        _vibeChat.value = _vibeChat.value + VibeChatEntry(isUser = true, content = prompt)
        _vibeGenerating.value = true

        viewModelScope.launch {
            val currentFiles = mergedProjectFiles()
            val fileListSummary = currentFiles.joinToString("\n") { "- ${it.path} (${it.language})" }
            val activeFile = _activeFilePath.value?.let { p -> currentFiles.firstOrNull { it.path == p } }
            val contextBlock = buildString {
                appendLine("Existing project files:")
                appendLine(fileListSummary.ifBlank { "- (empty)" })
                if (activeFile != null) {
                    appendLine("\nActive file (${activeFile.path}):")
                    appendLine("```\n${activeFile.content.take(4000)}\n```")
                }
                appendLine("\nUser request: $prompt")
                appendLine("\nRespond briefly, then output ONLY changed or new files using this exact format:")
                appendLine("=== FILE: relative/path.ext ===")
                appendLine("<complete file contents>")
                appendLine("=== END ===")
            }

            val sysPrompt = "You are OpenForge AI Vibe Coding Architect. Build clean, modern, mobile-responsive HTML/CSS/JS web apps with dark obsidian aesthetics unless requested otherwise. Modify existing files incrementally and preserve untouched files. Always wrap each file in === FILE: path === ... === END ===."

            val configured = _configuredProviders.value
            val route = SmartAiRouter.selectRoute(
                prompt = prompt,
                attachmentLength = contextBlock.length,
                catalog = _catalog.value,
                configuredProviders = configured,
                preferredModelId = profile.value?.preferredCodingModelId,
                preferredCodingModelId = profile.value?.preferredCodingModelId,
                fallbackEnabled = profile.value?.fallbackEnabled ?: true,
                respectManualSelection = false
            )

            val available = (listOf(route.primaryModel) + route.fallbackCandidates)
                .filter { it.resolveStatus(configured) == ModelStatus.AVAILABLE }

            val sb = StringBuilder()
            var usedDemo = false
            var fallbackNotice: String? = null

            if (available.isEmpty()) {
                usedDemo = true
                SmartAiRouter.streamDemoResponse(prompt, route.primaryModel, route.intent, isVibeCoding = true)
                    .collect { sb.append(it) }
            } else {
                var succeeded = false
                for ((idx, model) in available.withIndex()) {
                    sb.clear()
                    if (idx > 0) fallbackNotice = "Switched to fallback ${model.displayName}"
                    try {
                        quotaTracker.recordRequest(model.provider)
                        adapter.streamChatCompletion(
                            provider = model.provider,
                            modelId = model.id,
                            messages = listOf(ChatTurn("user", contextBlock)),
                            systemPrompt = sysPrompt,
                            temperature = 0.4,
                            maxTokens = 4096,
                            apiKey = keyVault.getApiKey(model.provider),
                            ollamaBaseUrl = _ollamaUrl.value
                        ).collect { sb.append(it) }
                        if (sb.isNotBlank()) {
                            succeeded = true
                            break
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: ProviderException) {
                        if (e.statusCode == 429) quotaTracker.recordRateLimit(model.provider)
                    } catch (_: Exception) {
                    }
                }
                if (!succeeded) {
                    usedDemo = true
                    _snackbar.tryEmit("Live provider unavailable — showing Demo Mode preview.")
                    SmartAiRouter.streamDemoResponse(prompt, route.primaryModel, route.intent, isVibeCoding = true)
                        .collect { sb.append(it) }
                }
            }

            val parsedFiles = AiCodeParser.extractFiles(sb.toString())
            val appliedPaths = mutableListOf<String>()
            parsedFiles.forEach { spec ->
                val existing = activeProjectFiles.value.firstOrNull { it.path.equals(spec.path, ignoreCase = true) }
                repository.upsertProjectFile(
                    projectId = projectId,
                    existingFileId = existing?.id,
                    filePath = spec.path,
                    language = spec.language,
                    content = spec.content
                ).onSuccess { appliedPaths.add(spec.path) }
            }

            if (appliedPaths.isNotEmpty()) {
                _unsavedDrafts.value = _unsavedDrafts.value - appliedPaths.toSet()
                selectFileTab(appliedPaths.first())
                _previewRevision.value += 1
                repository.updateProjectMeta(projectId, mapOf("fileCount" to (activeProjectFiles.value.size.toLong())))
            }

            val summary = sb.toString().substringBefore("=== FILE:").trim()
                .ifBlank { if (appliedPaths.isNotEmpty()) "Updated ${appliedPaths.size} file(s)." else "No file edits detected in response." }

            _vibeChat.value = _vibeChat.value + VibeChatEntry(
                isUser = false,
                content = summary,
                appliedFiles = appliedPaths,
                demoMode = usedDemo,
                fallbackNotice = fallbackNotice
            )
            _vibeGenerating.value = false
        }
    }

    // --- Settings Actions ---

    fun maskedKeyFor(provider: ProviderId): String = keyVault.maskedKey(provider)

    fun saveProviderKey(provider: ProviderId, rawKey: String) {
        keyVault.saveApiKey(provider, rawKey)
        _configuredProviders.value = keyVault.configuredProviders()
        _snackbar.tryEmit("${provider.displayName} key encrypted on-device.")
        refreshLiveCatalog()
    }

    fun removeProviderKey(provider: ProviderId) {
        keyVault.removeApiKey(provider)
        _configuredProviders.value = keyVault.configuredProviders()
        _snackbar.tryEmit("${provider.displayName} key removed.")
    }

    fun saveOllamaUrl(url: String) {
        keyVault.saveOllamaBaseUrl(url)
        _ollamaUrl.value = keyVault.getOllamaBaseUrl()
        _configuredProviders.value = keyVault.configuredProviders()
        _snackbar.tryEmit("Ollama endpoint updated.")
        refreshLiveCatalog()
    }

    fun testProvider(provider: ProviderId) {
        viewModelScope.launch {
            val res = adapter.testConnection(
                provider = provider,
                apiKey = keyVault.getApiKey(provider),
                ollamaBaseUrl = _ollamaUrl.value
            )
            val mapped = res.fold(
                onSuccess = { ProviderTestResult(provider, true, it) },
                onFailure = { ProviderTestResult(provider, false, it.localizedMessage ?: "Connection failed.") }
            )
            _providerTestResults.value = _providerTestResults.value + (provider to mapped)
        }
    }

    fun updateTheme(mode: ThemeMode) {
        viewModelScope.launch {
            repository.updatePreferences(mapOf("themeMode" to mode.name))
        }
    }

    fun updateDefaultModel(modelId: String) {
        viewModelScope.launch {
            repository.updatePreferences(mapOf("defaultModelId" to modelId))
            _snackbar.tryEmit("Default model updated.")
        }
    }

    fun updatePreferredCodingModel(modelId: String) {
        viewModelScope.launch {
            repository.updatePreferences(mapOf("preferredCodingModelId" to modelId))
            _snackbar.tryEmit("Preferred coding model updated.")
        }
    }

    fun updateFallbackEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updatePreferences(mapOf("fallbackEnabled" to enabled))
        }
    }

    fun updateDefaultChatPrefs(systemPrompt: String, temperature: Double, maxTokens: Int) {
        _systemPromptDraft.value = systemPrompt
        _temperatureDraft.value = temperature
        _maxTokensDraft.value = maxTokens
        viewModelScope.launch {
            repository.updatePreferences(
                mapOf(
                    "defaultSystemPrompt" to systemPrompt.take(8000),
                    "defaultTemperature" to temperature.coerceIn(0.0, 2.0),
                    "defaultMaxTokens" to maxTokens.coerceIn(64, 32768).toLong()
                )
            )
            _snackbar.tryEmit("Chat defaults saved to cloud.")
        }
    }

    fun resetLocalQuotaCounters() {
        quotaTracker.resetToday()
        _snackbar.tryEmit("Local session counters reset.")
    }

    fun filteredModels(): List<ModelEntry> {
        val query = _modelSearch.value.trim().lowercase()
        val filter = _modelFilter.value
        val sort = _modelSort.value
        val configured = _configuredProviders.value

        val filtered = _catalog.value.filter { model ->
            val matchesQuery = query.isBlank() ||
                model.displayName.lowercase().contains(query) ||
                model.id.lowercase().contains(query) ||
                model.provider.displayName.lowercase().contains(query) ||
                model.description.lowercase().contains(query)
            val matchesFilter = when (filter) {
                ModelFilter.ALL -> true
                ModelFilter.FREE_API -> model.freeTier && !model.provider.localProvider
                ModelFilter.OPEN_WEIGHT -> model.openWeight
                ModelFilter.CODING -> ModelCapability.CODING in model.capabilities
                ModelFilter.REASONING -> ModelCapability.REASONING in model.capabilities
                ModelFilter.FAST -> ModelCapability.FAST in model.capabilities
                ModelFilter.LOCAL -> model.provider.localProvider
                ModelFilter.NO_SUBSCRIPTION -> model.noSubscriptionRequired
            }
            matchesQuery && matchesFilter
        }

        return when (sort) {
            ModelSort.AVAILABILITY -> filtered.sortedWith(
                compareBy<ModelEntry> { it.resolveStatus(configured).ordinal }
                    .thenByDescending { it.liveFromCatalog }
                    .thenByDescending { it.codingScore }
            )
            ModelSort.CODING -> filtered.sortedByDescending { it.codingScore }
            ModelSort.REASONING -> filtered.sortedByDescending { it.reasoningScore }
            ModelSort.SPEED -> filtered.sortedByDescending { it.speedScore }
        }
    }
}
