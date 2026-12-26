package com.example.data.ai

import com.example.data.model.ModelCapability
import com.example.data.model.ModelEntry
import com.example.data.model.ProviderId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class ChatTurn(
    val role: String,
    val content: String
)

class ProviderException(
    val statusCode: Int,
    val provider: ProviderId,
    val retryableForFallback: Boolean,
    override val message: String
) : Exception(message)

/**
 * Unified adapter for OpenAI-compatible inference gateways:
 * - Kilo AI Gateway (https://ai-gateway.kilo.ai/api/v1)
 * - OpenRouter (https://openrouter.ai/api/v1)
 * - Hugging Face Inference Providers (https://router.huggingface.co/v1)
 * - Ollama local server (/v1/chat/completions + /api/tags)
 *
 * Security: API keys are never logged and are transmitted strictly over the
 * provider's Authorization header.
 */
class OpenAiCompatibleAdapter {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun fetchLiveModels(
        provider: ProviderId,
        apiKey: String = "",
        ollamaBaseUrl: String = ""
    ): Result<List<ModelEntry>> = withContext(Dispatchers.IO) {
        try {
            val url = when (provider) {
                ProviderId.KILO -> provider.catalogUrl
                ProviderId.OPENROUTER -> provider.catalogUrl
                ProviderId.OLLAMA -> {
                    val clean = validateOllamaUrl(ollamaBaseUrl)
                    "$clean/api/tags"
                }
                ProviderId.HUGGING_FACE -> return@withContext Result.success(emptyList())
            }
            val reqBuilder = Request.Builder().url(url).get()
            if (apiKey.isNotBlank() && !provider.localProvider) {
                reqBuilder.header("Authorization", "Bearer $apiKey")
            }
            reqBuilder.header("Accept", "application/json")
            client.newCall(reqBuilder.build()).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        ProviderException(
                            statusCode = response.code,
                            provider = provider,
                            retryableForFallback = response.code in listOf(429, 502, 503, 504),
                            message = "${provider.displayName} catalog returned HTTP ${response.code}"
                        )
                    )
                }
                val parsed = when (provider) {
                    ProviderId.OLLAMA -> parseOllamaTags(bodyStr)
                    else -> parseOpenAiCatalog(provider, bodyStr)
                }
                Result.success(parsed)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun testConnection(
        provider: ProviderId,
        apiKey: String,
        ollamaBaseUrl: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (provider.localProvider) {
                val clean = validateOllamaUrl(ollamaBaseUrl)
                val req = Request.Builder().url("$clean/api/tags").get().build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) {
                        return@withContext Result.failure(IOException("Ollama returned HTTP ${res.code}"))
                    }
                    val count = parseOllamaTags(res.body?.string().orEmpty()).size
                    Result.success("Connected to Ollama ($count local model${if (count == 1) "" else "s"} found).")
                }
            } else {
                if (apiKey.isBlank()) {
                    return@withContext Result.failure(IllegalArgumentException("Enter an API key first."))
                }
                val url = when (provider) {
                    ProviderId.HUGGING_FACE -> "https://huggingface.co/api/whoami-v2"
                    else -> provider.catalogUrl
                }
                val req = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $apiKey")
                    .get()
                    .build()
                client.newCall(req).execute().use { res ->
                    when (res.code) {
                        in 200..299 -> Result.success("${provider.displayName} key verified and reachable.")
                        401, 403 -> Result.failure(IOException("${provider.displayName} rejected the key (HTTP ${res.code})."))
                        429 -> Result.failure(IOException("${provider.displayName} is rate-limiting requests (HTTP 429)."))
                        else -> Result.failure(IOException("${provider.displayName} returned HTTP ${res.code}."))
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun streamChatCompletion(
        provider: ProviderId,
        modelId: String,
        messages: List<ChatTurn>,
        systemPrompt: String,
        temperature: Double,
        maxTokens: Int,
        apiKey: String,
        ollamaBaseUrl: String
    ): Flow<String> = flow {
        val endpoint = if (provider == ProviderId.OLLAMA) {
            "${validateOllamaUrl(ollamaBaseUrl)}/v1/chat/completions"
        } else {
            "${provider.baseUrl}/chat/completions"
        }

        val jsonMessages = JSONArray()
        if (systemPrompt.isNotBlank()) {
            jsonMessages.put(
                JSONObject()
                    .put("role", "system")
                    .put("content", systemPrompt)
            )
        }
        messages.forEach { turn ->
            jsonMessages.put(
                JSONObject()
                    .put("role", turn.role)
                    .put("content", turn.content)
            )
        }

        val payload = JSONObject()
            .put("model", modelId)
            .put("messages", jsonMessages)
            .put("stream", true)
            .put("temperature", temperature.coerceIn(0.0, 2.0))
            .put("max_tokens", maxTokens.coerceIn(64, 16384))
            .toString()

        val reqBuilder = Request.Builder()
            .url(endpoint)
            .post(payload.toRequestBody(jsonMediaType))
            .header("Accept", "text/event-stream")
            .header("Content-Type", "application/json")

        if (!provider.localProvider && apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer $apiKey")
        }
        if (provider == ProviderId.OPENROUTER) {
            reqBuilder.header("HTTP-Referer", "https://openforge.ai")
            reqBuilder.header("X-Title", "OpenForge AI Android")
        }

        val call = client.newCall(reqBuilder.build())
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val errText = response.body?.string().orEmpty()
                    val detail = extractErrorMessage(errText)
                    val retryable = response.code in listOf(408, 429, 500, 502, 503, 504)
                    val friendly = when (response.code) {
                        401, 403 -> "${provider.displayName}: Invalid or unauthorized API key."
                        429 -> "${provider.displayName}: Free-tier rate limit reached (HTTP 429). ${detail.ifBlank { "Please retry later or switch models." }}"
                        503, 504 -> "${provider.displayName}: Model temporarily unavailable (HTTP ${response.code})."
                        else -> "${provider.displayName} error (HTTP ${response.code}): ${detail.ifBlank { "Request failed." }}"
                    }
                    throw ProviderException(response.code, provider, retryable, friendly)
                }

                val body = response.body ?: throw ProviderException(
                    500, provider, true, "${provider.displayName} returned an empty stream."
                )
                val reader = body.byteStream().bufferedReader(Charsets.UTF_8)
                val contentType = response.header("Content-Type").orEmpty()

                if (!contentType.contains("event-stream", ignoreCase = true)) {
                    val raw = reader.readText()
                    val nonStreamText = parseNonStreamChoice(raw)
                    if (nonStreamText.isNotEmpty()) emit(nonStreamText)
                    return@use
                }

                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = reader.readLine() ?: break
                    if (line.isBlank() || line.startsWith(":")) continue
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data == "[DONE]") break
                    val delta = parseStreamDelta(data)
                    if (delta.isNotEmpty()) emit(delta)
                }
            }
        } catch (e: CancellationException) {
            call.cancel()
            throw e
        } catch (e: ProviderException) {
            throw e
        } catch (e: IOException) {
            throw ProviderException(
                statusCode = 0,
                provider = provider,
                retryableForFallback = true,
                message = "${provider.displayName} network error: ${e.localizedMessage ?: "Connection failed"}"
            )
        }
    }.flowOn(Dispatchers.IO)

    private fun validateOllamaUrl(rawUrl: String): String {
        val clean = rawUrl.trim().trimEnd('/')
        require(clean.startsWith("http://") || clean.startsWith("https://")) {
            "Ollama endpoint must start with http:// or https://"
        }
        return clean
    }

    private fun parseStreamDelta(jsonLine: String): String {
        return runCatching {
            val obj = JSONObject(jsonLine)
            val choices = obj.optJSONArray("choices") ?: return ""
            if (choices.length() == 0) return ""
            val first = choices.getJSONObject(0)
            val delta = first.optJSONObject("delta")
            if (delta != null) {
                val content = delta.optString("content", "")
                if (content.isNotEmpty()) return content
                val reasoning = delta.optString("reasoning", "")
                if (reasoning.isNotEmpty()) return reasoning
            }
            val message = first.optJSONObject("message")
            message?.optString("content", "").orEmpty()
        }.getOrDefault("")
    }

    private fun parseNonStreamChoice(raw: String): String {
        return runCatching {
            val obj = JSONObject(raw)
            obj.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content", "")
                .orEmpty()
        }.getOrDefault("")
    }

    private fun extractErrorMessage(raw: String): String {
        return runCatching {
            val obj = JSONObject(raw)
            obj.optJSONObject("error")?.optString("message").orEmpty()
                .ifBlank { obj.optString("message", "") }
        }.getOrDefault("").take(180)
    }

    private fun parseOpenAiCatalog(provider: ProviderId, body: String): List<ModelEntry> {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
        val data = root.optJSONArray("data") ?: return emptyList()
        val results = mutableListOf<ModelEntry>()
        for (i in 0 until data.length()) {
            val obj = data.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            if (id.isBlank()) continue
            val name = obj.optString("name").ifBlank { id.substringAfterLast("/") }
            val pricing = obj.optJSONObject("pricing")
            val promptPrice = pricing?.optString("prompt")?.toDoubleOrNull()
            val completionPrice = pricing?.optString("completion")?.toDoubleOrNull()
            val isZeroCost = (promptPrice == 0.0 && completionPrice == 0.0) ||
                id.contains(":free", ignoreCase = true) ||
                id.equals("openrouter/free", ignoreCase = true)
            if (!isZeroCost) continue

            val ctx = obj.optInt("context_length", obj.optInt("context_window", 32_768))
            val description = obj.optString("description")
                .replace(Regex("\\s+"), " ")
                .take(180)
                .ifBlank { "Live zero-cost model discovered via ${provider.displayName}." }

            val lower = "$id $name $description".lowercase()
            val caps = buildSet {
                add(ModelCapability.TEXT)
                if ("code" in lower || "coder" in lower || "dev" in lower || "qwen" in lower) add(ModelCapability.CODING)
                if ("r1" in lower || "reason" in lower || "think" in lower || "70b" in lower) add(ModelCapability.REASONING)
                if ("mini" in lower || "flash" in lower || "8b" in lower || "3b" in lower || "fast" in lower) add(ModelCapability.FAST)
                if (ctx >= 100_000) add(ModelCapability.LONG_CONTEXT)
            }
            val openWeight = listOf("llama", "qwen", "deepseek", "mistral", "gemma", "phi", "codestral").any { it in lower }

            results.add(
                ModelEntry(
                    id = id,
                    displayName = name.take(48),
                    provider = provider,
                    description = description,
                    contextWindow = ctx.coerceAtLeast(4096),
                    freeTier = true,
                    openWeight = openWeight,
                    noSubscriptionRequired = true,
                    capabilities = caps,
                    codingScore = if (ModelCapability.CODING in caps) 86 else 72,
                    reasoningScore = if (ModelCapability.REASONING in caps) 87 else 74,
                    speedScore = if (ModelCapability.FAST in caps) 90 else 73,
                    restrictionNote = provider.documentedLimit,
                    liveFromCatalog = true
                )
            )
            if (results.size >= 40) break
        }
        return results
    }

    private fun parseOllamaTags(body: String): List<ModelEntry> {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
        val models = root.optJSONArray("models") ?: return emptyList()
        val results = mutableListOf<ModelEntry>()
        for (i in 0 until models.length()) {
            val obj = models.optJSONObject(i) ?: continue
            val name = obj.optString("name").trim()
            if (name.isBlank()) continue
            val sizeBytes = obj.optLong("size", 0L)
            val sizeLabel = if (sizeBytes > 0) "${"%.1f".format(sizeBytes / 1_073_741_824.0)} GB" else "Local"
            val lower = name.lowercase()
            results.add(
                ModelEntry(
                    id = name,
                    displayName = name,
                    provider = ProviderId.OLLAMA,
                    description = "Locally installed Ollama model ($sizeLabel on device/host).",
                    contextWindow = 32_768,
                    freeTier = true,
                    openWeight = true,
                    noSubscriptionRequired = true,
                    capabilities = buildSet {
                        add(ModelCapability.TEXT)
                        if ("code" in lower || "qwen" in lower) add(ModelCapability.CODING)
                        if ("r1" in lower || "think" in lower) add(ModelCapability.REASONING)
                        if ("3b" in lower || "7b" in lower || "8b" in lower) add(ModelCapability.FAST)
                    },
                    codingScore = if ("code" in lower) 82 else 68,
                    reasoningScore = if ("r1" in lower) 84 else 69,
                    speedScore = 80,
                    restrictionNote = "Runs on your local hardware. No cloud API limits.",
                    parameterSize = sizeLabel,
                    liveFromCatalog = true
                )
            )
        }
        return results
    }
}
