package com.example.data.ai

import com.example.data.model.ModelCapability
import com.example.data.model.ModelEntry
import com.example.data.model.ProviderId

/**
 * Curated free-first model baseline merged with live catalogs fetched from
 * Kilo AI Gateway, OpenRouter, and local Ollama servers.
 * Restrictions and rate-limit notices are always explicit and never claim unlimited access.
 */
object ModelCatalogRegistry {

    val baselineModels: List<ModelEntry> = listOf(
        // --- Kilo AI Gateway Free Models ---
        ModelEntry(
            id = "kilo/auto-free",
            displayName = "Kilo Free Auto",
            provider = ProviderId.KILO,
            description = "Routes automatically across currently active $0 models hosted on Kilo AI Gateway.",
            contextWindow = 128_000,
            freeTier = true,
            openWeight = true,
            noSubscriptionRequired = true,
            capabilities = setOf(ModelCapability.TEXT, ModelCapability.CODING, ModelCapability.FAST, ModelCapability.LONG_CONTEXT),
            codingScore = 88,
            reasoningScore = 84,
            speedScore = 86,
            restrictionNote = "Fair-use rate limits apply; model pool rotates with upstream availability.",
            parameterSize = "Router"
        ),
        ModelEntry(
            id = "qwen/qwen3-coder:free",
            displayName = "Qwen3 Coder (Kilo Free)",
            provider = ProviderId.KILO,
            description = "Code-specialized open-weight model tuned for multi-file generation and debugging.",
            contextWindow = 128_000,
            freeTier = true,
            openWeight = true,
            noSubscriptionRequired = true,
            capabilities = setOf(ModelCapability.TEXT, ModelCapability.CODING, ModelCapability.LONG_CONTEXT),
            codingScore = 93,
            reasoningScore = 85,
            speedScore = 81,
            restrictionNote = "Subject to Kilo AI Gateway free-tier RPM caps.",
            parameterSize = "Open-weight"
        ),
        ModelEntry(
            id = "deepseek/deepseek-r1:free",
            displayName = "DeepSeek R1 (Kilo Free)",
            provider = ProviderId.KILO,
            description = "Step-by-step reasoning model suited for architecture design, math, and tough bugs.",
            contextWindow = 64_000,
            freeTier = true,
            openWeight = true,
            noSubscriptionRequired = true,
            capabilities = setOf(ModelCapability.TEXT, ModelCapability.REASONING, ModelCapability.CODING),
            codingScore = 89,
            reasoningScore = 95,
            speedScore = 64,
            restrictionNote = "Slower thinking output; free tier enforces per-minute request caps.",
            parameterSize = "671B MoE"
        ),

        // --- OpenRouter Free Models ---
        ModelEntry(
            id = "openrouter/free",
            displayName = "OpenRouter Free Router",
            provider = ProviderId.OPENROUTER,
            description = "Meta-router selecting a healthy $0 model supporting your request features.",
            contextWindow = 128_000,
            freeTier = true,
            openWeight = true,
            noSubscriptionRequired = true,
            capabilities = setOf(ModelCapability.TEXT, ModelCapability.CODING, ModelCapability.FAST, ModelCapability.LONG_CONTEXT),
            codingScore = 86,
            reasoningScore = 82,
            speedScore = 88,
            restrictionNote = "50 req/day without credits; 1,000 req/day with 10+ credits.",
            parameterSize = "Router"
        ),
        ModelEntry(
            id = "qwen/qwen-2.5-coder-32b-instruct:free",
            displayName = "Qwen 2.5 Coder 32B",
            provider = ProviderId.OPENROUTER,
            description = "Strong open-weight coding model for HTML/CSS/JS, Python, TypeScript, and refactoring.",
            contextWindow = 32_768,
            freeTier = true,
            openWeight = true,
            noSubscriptionRequired = true,
            capabilities = setOf(ModelCapability.TEXT, ModelCapability.CODING),
            codingScore = 91,
            reasoningScore = 83,
            speedScore = 79,
            restrictionNote = "50 req/day free tier on OpenRouter; may return 429 during peak hours.",
            parameterSize = "32B"
        ),
        ModelEntry(
            id = "meta-llama/llama-3.3-70b-instruct:free",
            displayName = "Llama 3.3 70B Instruct",
            provider = ProviderId.OPENROUTER,
            description = "Balanced general-purpose open-weight flagship for writing, synthesis, and code review.",
            contextWindow = 131_072,
            freeTier = true,
            openWeight = true,
            noSubscriptionRequired = true,
            capabilities = setOf(ModelCapability.TEXT, ModelCapability.REASONING, ModelCapability.CODING, ModelCapability.LONG_CONTEXT),
            codingScore = 85,
            reasoningScore = 88,
            speedScore = 76,
            restrictionNote = "Free tier capped at 50 req/day (no credits) and 20 req/min.",
            parameterSize = "70B"
        ),
        ModelEntry(
            id = "google/gemma-3-27b-it:free",
            displayName = "Gemma 3 27B IT",
            provider = ProviderId.OPENROUTER,
            description = "Compact, fast open-weight instruct model with long context for docs and chat.",
            contextWindow = 96_000,
            freeTier = true,
            openWeight = true,
            noSubscriptionRequired = true,
            capabilities = setOf(ModelCapability.TEXT, ModelCapability.FAST, ModelCapability.LONG_CONTEXT),
            codingScore = 79,
            reasoningScore = 80,
            speedScore = 89,
            restrictionNote = "OpenRouter free quota applies; shared pool capacity varies.",
            parameterSize = "27B"
        ),
        ModelEntry(
            id = "mistralai/mistral-small-3.1-24b-instruct:free",
            displayName = "Mistral Small 3.1 24B",
            provider = ProviderId.OPENROUTER,
            description = "Low-latency European open-weight model ideal for quick answers and editing.",
            contextWindow = 128_000,
            freeTier = true,
            openWeight = true,
            noSubscriptionRequired = true,
            capabilities = setOf(ModelCapability.TEXT, ModelCapability.FAST, ModelCapability.CODING, ModelCapability.LONG_CONTEXT),
            codingScore = 82,
            reasoningScore = 79,
            speedScore = 92,
            restrictionNote = "OpenRouter free-tier limits apply (no credit card required).",
            parameterSize = "24B"
        ),

        // --- Hugging Face Inference Providers ---
        ModelEntry(
            id = "deepseek-ai/DeepSeek-R1:fastest",
            displayName = "DeepSeek R1 (HF Router)",
            provider = ProviderId.HUGGING_FACE,
            description = "Routed via Hugging Face Inference Providers to the highest-throughput host.",
            contextWindow = 64_000,
            freeTier = true,
            openWeight = true,
            noSubscriptionRequired = true,
            capabilities = setOf(ModelCapability.TEXT, ModelCapability.REASONING, ModelCapability.CODING),
            codingScore = 89,
            reasoningScore = 94,
            speedScore = 72,
            restrictionNote = "Uses HF monthly free inference allowance; requires HF User Access Token.",
            parameterSize = "671B MoE"
        ),
        ModelEntry(
            id = "meta-llama/Llama-3.1-8B-Instruct:fastest",
            displayName = "Llama 3.1 8B (HF Fast)",
            provider = ProviderId.HUGGING_FACE,
            description = "Ultra-responsive lightweight model great for chat, summaries, and quick Q&A.",
            contextWindow = 128_000,
            freeTier = true,
            openWeight = true,
            noSubscriptionRequired = true,
            capabilities = setOf(ModelCapability.TEXT, ModelCapability.FAST, ModelCapability.LONG_CONTEXT),
            codingScore = 74,
            reasoningScore = 72,
            speedScore = 96,
            restrictionNote = "HF monthly free tier credits apply; use ':cheapest' to conserve quota.",
            parameterSize = "8B"
        ),
        ModelEntry(
            id = "Qwen/Qwen2.5-Coder-32B-Instruct:cheapest",
            displayName = "Qwen2.5 Coder 32B (HF)",
            provider = ProviderId.HUGGING_FACE,
            description = "Cost-optimized HF router endpoint for high-accuracy code generation.",
            contextWindow = 32_768,
            freeTier = true,
            openWeight = true,
            noSubscriptionRequired = true,
            capabilities = setOf(ModelCapability.TEXT, ModelCapability.CODING),
            codingScore = 91,
            reasoningScore = 82,
            speedScore = 77,
            restrictionNote = "Requires HF token with Inference Providers permission.",
            parameterSize = "32B"
        ),

        // --- Local Ollama Models ---
        ModelEntry(
            id = "qwen2.5-coder:7b",
            displayName = "Qwen2.5 Coder 7B (Local)",
            provider = ProviderId.OLLAMA,
            description = "Private offline coding assistant running directly on your workstation via Ollama.",
            contextWindow = 32_768,
            freeTier = true,
            openWeight = true,
            noSubscriptionRequired = true,
            capabilities = setOf(ModelCapability.TEXT, ModelCapability.CODING, ModelCapability.FAST),
            codingScore = 80,
            reasoningScore = 73,
            speedScore = 84,
            restrictionNote = "Requires Ollama installed locally (~4.7 GB RAM/VRAM). Zero cloud quota.",
            parameterSize = "7B Q4"
        ),
        ModelEntry(
            id = "deepseek-r1:8b",
            displayName = "DeepSeek R1 8B (Local)",
            provider = ProviderId.OLLAMA,
            description = "Distilled local reasoning model for offline debugging and logic exploration.",
            contextWindow = 32_768,
            freeTier = true,
            openWeight = true,
            noSubscriptionRequired = true,
            capabilities = setOf(ModelCapability.TEXT, ModelCapability.REASONING),
            codingScore = 75,
            reasoningScore = 81,
            speedScore = 78,
            restrictionNote = "Requires Ollama server reachable from device (~5 GB RAM).",
            parameterSize = "8B Q4"
        )
    )

    fun mergeWithLive(live: List<ModelEntry>): List<ModelEntry> {
        val byKey = LinkedHashMap<String, ModelEntry>()
        baselineModels.forEach { byKey["${it.provider.name}:${it.id}"] = it }
        live.forEach { item ->
            val key = "${item.provider.name}:${item.id}"
            val existing = byKey[key]
            byKey[key] = if (existing != null) {
                existing.copy(
                    contextWindow = maxOf(existing.contextWindow, item.contextWindow),
                    liveFromCatalog = true,
                    temporarilyUnavailable = false
                )
            } else {
                item
            }
        }
        return byKey.values.toList()
    }
}
