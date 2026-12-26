package com.example.data.model

enum class ProviderId(
    val displayName: String,
    val baseUrl: String,
    val catalogUrl: String,
    val requiresApiKey: Boolean,
    val localProvider: Boolean,
    val documentedLimit: String,
    val restrictionSummary: String,
    val keyHint: String,
    val portalUrl: String
) {
    KILO(
        displayName = "Kilo AI Gateway",
        baseUrl = "https://ai-gateway.kilo.ai/api/v1",
        catalogUrl = "https://ai-gateway.kilo.ai/api/v1/models",
        requiresApiKey = true,
        localProvider = false,
        documentedLimit = "Fair-use dynamic free tier ($0 models)",
        restrictionSummary = "Select ':free' or $0 models. Availability and RPM caps vary by upstream host.",
        keyHint = "kilo_...",
        portalUrl = "https://kilo.ai"
    ),
    OPENROUTER(
        displayName = "OpenRouter",
        baseUrl = "https://openrouter.ai/api/v1",
        catalogUrl = "https://openrouter.ai/api/v1/models",
        requiresApiKey = true,
        localProvider = false,
        documentedLimit = "50 req/day free (1,000 req/day w/ 10+ credits)",
        restrictionSummary = "Free ':free' models & openrouter/free router have strict daily and per-minute rate limits.",
        keyHint = "sk-or-v1-...",
        portalUrl = "https://openrouter.ai/keys"
    ),
    HUGGING_FACE(
        displayName = "Hugging Face Router",
        baseUrl = "https://router.huggingface.co/v1",
        catalogUrl = "https://huggingface.co/api/models",
        requiresApiKey = true,
        localProvider = false,
        documentedLimit = "Monthly free inference allowance per account",
        restrictionSummary = "Uses HF User Access Token. Append ':fastest' or ':cheapest' for routing policy.",
        keyHint = "hf_...",
        portalUrl = "https://huggingface.co/settings/tokens"
    ),
    OLLAMA(
        displayName = "Ollama (Local)",
        baseUrl = "http://10.0.2.2:11434/v1",
        catalogUrl = "http://10.0.2.2:11434/api/tags",
        requiresApiKey = false,
        localProvider = true,
        documentedLimit = "Limited only by local hardware RAM/GPU",
        restrictionSummary = "Requires running Ollama server locally (LAN or emulator host loopback). No cloud quota.",
        keyHint = "No key required",
        portalUrl = "https://ollama.com/download"
    )
}

enum class ModelCapability(val label: String) {
    TEXT("Text"),
    CODING("Coding"),
    REASONING("Reasoning"),
    FAST("Fast"),
    IMAGE("Image"),
    LONG_CONTEXT("Long Context")
}

enum class ModelStatus(val label: String) {
    AVAILABLE("Available"),
    REQUIRES_KEY("Requires API key"),
    RATE_LIMITED("Rate limited"),
    UNAVAILABLE("Temporarily unavailable"),
    LOCAL_REQUIRED("Local installation required")
}

enum class ModelFilter(val label: String) {
    ALL("All"),
    FREE_API("Free API"),
    OPEN_WEIGHT("Open-Weight"),
    CODING("Coding"),
    REASONING("Reasoning"),
    FAST("Fast"),
    LOCAL("Local"),
    NO_SUBSCRIPTION("No Subscription")
}

enum class ModelSort(val label: String) {
    AVAILABILITY("Availability"),
    CODING("Coding ability"),
    REASONING("Reasoning"),
    SPEED("Speed")
}

data class ModelEntry(
    val id: String,
    val displayName: String,
    val provider: ProviderId,
    val description: String,
    val contextWindow: Int,
    val freeTier: Boolean,
    val openWeight: Boolean,
    val noSubscriptionRequired: Boolean,
    val capabilities: Set<ModelCapability>,
    val codingScore: Int,
    val reasoningScore: Int,
    val speedScore: Int,
    val restrictionNote: String,
    val parameterSize: String = "",
    val temporarilyUnavailable: Boolean = false,
    val rateLimited: Boolean = false,
    val liveFromCatalog: Boolean = false
) {
    fun resolveStatus(configuredProviders: Set<ProviderId>): ModelStatus = when {
        temporarilyUnavailable -> ModelStatus.UNAVAILABLE
        rateLimited -> ModelStatus.RATE_LIMITED
        provider.localProvider && provider !in configuredProviders -> ModelStatus.LOCAL_REQUIRED
        provider.localProvider -> ModelStatus.AVAILABLE
        provider.requiresApiKey && provider !in configuredProviders -> ModelStatus.REQUIRES_KEY
        else -> ModelStatus.AVAILABLE
    }

    val contextLabel: String
        get() = when {
            contextWindow >= 1_000_000 -> "${contextWindow / 1_000_000}M ctx"
            contextWindow >= 1_000 -> "${contextWindow / 1_000}K ctx"
            contextWindow > 0 -> "$contextWindow ctx"
            else -> "Unknown ctx"
        }
}

enum class ChatMode(val label: String) {
    SINGLE("Single"),
    MULTI("Multi-Model")
}

enum class ProjectCategory(val label: String, val iconKey: String) {
    WEBSITES("Websites", "web"),
    LANDING_PAGES("Landing Pages", "rocket"),
    SAAS_DASHBOARDS("SaaS Dashboards", "dashboard"),
    WEB_APPS("Web Apps", "apps"),
    AI_TOOLS("AI Tools", "spark"),
    PORTFOLIO("Portfolio", "person"),
    ADMIN_PANELS("Admin Panels", "admin"),
    ECOMMERCE("E-commerce", "cart"),
    INTERACTIVE_TOOLS("Interactive Tools", "tool"),
    SIMPLE_GAMES("Simple Games", "game")
}

data class TemplateFileSpec(
    val path: String,
    val language: String,
    val content: String
)

data class ProjectTemplate(
    val id: String,
    val name: String,
    val description: String,
    val category: ProjectCategory,
    val techStack: String,
    val entryFile: String = "index.html",
    val files: List<TemplateFileSpec>
)

data class ConsoleDiagnostic(
    val id: String,
    val level: String,
    val message: String,
    val source: String = "",
    val lineNumber: Int = 0
)

enum class AppDestination(val label: String) {
    HOME("Home"),
    CHAT("AI Chat"),
    MODELS("Discover Models"),
    VIBE("Vibe Coding"),
    BUILDER("Project Builder"),
    PROJECTS("My Projects"),
    COMPARE("Model Comparison"),
    SETTINGS("Settings")
}
