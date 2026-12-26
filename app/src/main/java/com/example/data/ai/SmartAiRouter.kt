package com.example.data.ai

import com.example.data.model.ModelCapability
import com.example.data.model.ModelEntry
import com.example.data.model.ModelStatus
import com.example.data.model.ProviderId
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

enum class TaskIntent(val label: String) {
    CODING("Coding"),
    REASONING("Reasoning"),
    LONG_CONTEXT("Long Context"),
    FAST_QA("Fast Q&A")
}

data class RoutingDecision(
    val intent: TaskIntent,
    val primaryModel: ModelEntry,
    val fallbackCandidates: List<ModelEntry>,
    val reason: String
)

/**
 * Intelligent rule-based routing engine that chooses the best available
 * free-tier model matching prompt intent, user preferences, and configured keys.
 * Falls back cleanly on 429/503/timeout errors without bypassing rate limits.
 */
object SmartAiRouter {

    private val codingKeywords = listOf(
        "code", "function", "bug", "error", "html", "css", "javascript", "typescript",
        "react", "next.js", "python", "kotlin", "compose", "api", "sql", "build", "app",
        "website", "dashboard", "refactor", "component", "landing page", "game", "portfolio"
    )
    private val reasoningKeywords = listOf(
        "why", "prove", "architecture", "trade-off", "tradeoff", "compare", "analyze",
        "strategy", "algorithm", "complexity", "debug", "step by step", "math", "design system"
    )

    fun classifyIntent(prompt: String, attachmentLength: Int = 0): TaskIntent {
        val lower = prompt.lowercase()
        val totalLen = prompt.length + attachmentLength
        if (totalLen > 12_000) return TaskIntent.LONG_CONTEXT
        val codingHits = codingKeywords.count { it in lower }
        val reasoningHits = reasoningKeywords.count { it in lower }
        return when {
            codingHits >= 2 || lower.startsWith("build ") || lower.startsWith("create ") -> TaskIntent.CODING
            reasoningHits >= 2 -> TaskIntent.REASONING
            codingHits == 1 -> TaskIntent.CODING
            totalLen < 120 -> TaskIntent.FAST_QA
            else -> TaskIntent.REASONING
        }
    }

    fun isBuildProjectIntent(prompt: String): Boolean {
        val lower = prompt.trim().lowercase()
        val triggers = listOf(
            "build a ", "build an ", "create a website", "create an app", "generate a ",
            "make a dashboard", "landing page", "portfolio", "web app", "task manager",
            "kanban", "e-commerce", "admin panel", "pomodoro", "game"
        )
        return triggers.any { it in lower }
    }

    fun selectRoute(
        prompt: String,
        attachmentLength: Int,
        catalog: List<ModelEntry>,
        configuredProviders: Set<ProviderId>,
        preferredModelId: String?,
        preferredCodingModelId: String?,
        fallbackEnabled: Boolean,
        respectManualSelection: Boolean
    ): RoutingDecision {
        val intent = classifyIntent(prompt, attachmentLength)
        val available = catalog.filter { it.resolveStatus(configuredProviders) == ModelStatus.AVAILABLE }

        val ranked = when (intent) {
            TaskIntent.CODING -> catalog.sortedWith(
                compareByDescending<ModelEntry> { it.resolveStatus(configuredProviders) == ModelStatus.AVAILABLE }
                    .thenByDescending { it.id == preferredCodingModelId }
                    .thenByDescending { ModelCapability.CODING in it.capabilities }
                    .thenByDescending { it.codingScore }
            )
            TaskIntent.REASONING -> catalog.sortedWith(
                compareByDescending<ModelEntry> { it.resolveStatus(configuredProviders) == ModelStatus.AVAILABLE }
                    .thenByDescending { ModelCapability.REASONING in it.capabilities }
                    .thenByDescending { it.reasoningScore }
            )
            TaskIntent.LONG_CONTEXT -> catalog.sortedWith(
                compareByDescending<ModelEntry> { it.resolveStatus(configuredProviders) == ModelStatus.AVAILABLE }
                    .thenByDescending { it.contextWindow }
            )
            TaskIntent.FAST_QA -> catalog.sortedWith(
                compareByDescending<ModelEntry> { it.resolveStatus(configuredProviders) == ModelStatus.AVAILABLE }
                    .thenByDescending { it.speedScore }
            )
        }

        val manualMatch = preferredModelId?.let { id -> catalog.firstOrNull { it.id == id } }
        val primary = when {
            respectManualSelection && manualMatch != null -> manualMatch
            intent == TaskIntent.CODING && available.any { it.id == preferredCodingModelId } ->
                available.first { it.id == preferredCodingModelId }
            else -> ranked.firstOrNull() ?: ModelCatalogRegistry.baselineModels.first()
        }

        val fallbacks = if (fallbackEnabled) {
            ranked.filter {
                it.id != primary.id && it.resolveStatus(configuredProviders) == ModelStatus.AVAILABLE
            }.take(3)
        } else {
            emptyList()
        }

        val reason = when {
            respectManualSelection && manualMatch != null ->
                "Manual selection: ${primary.displayName}"
            primary.resolveStatus(configuredProviders) != ModelStatus.AVAILABLE ->
                "No API key configured for ${intent.label}; Demo Mode available"
            else -> "Smart Router matched ${intent.label} → ${primary.displayName}"
        }

        return RoutingDecision(
            intent = intent,
            primaryModel = primary,
            fallbackCandidates = fallbacks,
            reason = reason
        )
    }

    /**
     * Clearly labeled Demo Mode response stream used strictly when a user has not
     * yet added an API key for the selected provider. Never disguised as live inference.
     */
    fun streamDemoResponse(
        prompt: String,
        model: ModelEntry,
        intent: TaskIntent,
        isVibeCoding: Boolean
    ): Flow<String> = flow {
        val text = if (isVibeCoding) {
            buildDemoProjectResponse(prompt)
        } else {
            buildDemoChatResponse(prompt, model, intent)
        }
        val words = text.split(Regex("(?<=\\s)"))
        val chunkBuilder = StringBuilder()
        for (i in words.indices) {
            chunkBuilder.append(words[i])
            if (i % 3 == 2 || i == words.lastIndex) {
                emit(chunkBuilder.toString())
                chunkBuilder.clear()
                delay(28)
            }
        }
    }

    private fun buildDemoChatResponse(prompt: String, model: ModelEntry, intent: TaskIntent): String {
        val snippet = prompt.trim().take(90)
        return """
**Simulated Demo Mode Response** *(Add a Kilo AI, OpenRouter, or Hugging Face API key in Settings for live inference)*

I received your prompt: `"$snippet"`

**Routing Preview**
- **Detected Task:** ${intent.label}
- **Target Model:** `${model.id}` (${model.provider.displayName})
- **Context Window:** ${model.contextLabel}
- **Tier Note:** ${model.restrictionNote}

Here is an example response structure showing Markdown & syntax-highlighted code rendering:

```kotlin
// Sample adapter call once your API key is stored in the on-device Keystore vault
val route = SmartAiRouter.selectRoute(
    prompt = "$snippet",
    intent = TaskIntent.${intent.name}
)
println("Streaming from: ${'$'}{route.primaryModel.id}")
```

Open **Settings → Provider Connections** to add your free-tier key and stream real answers from **Kilo AI Gateway**, **OpenRouter**, **Hugging Face**, or your local **Ollama** server.
        """.trimIndent()
    }

    private fun buildDemoProjectResponse(prompt: String): String {
        val cleanTitle = prompt.trim()
            .replace(Regex("[^a-zA-Z0-9 ]"), "")
            .split(" ")
            .filter { it.length > 2 }
            .take(4)
            .joinToString(" ")
            .ifBlank { "Forge Interactive App" }

        return """
Simulated Demo Mode build complete for **$cleanTitle**. Add a provider key in **Settings** for live AI generation.

=== FILE: index.html ===
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>$cleanTitle</title>
  <link rel="stylesheet" href="styles.css" />
</head>
<body>
  <main class="shell">
    <header class="hero">
      <span class="badge">OpenForge Demo Sandbox</span>
      <h1>$cleanTitle</h1>
      <p>Interactive starter generated locally in Demo Mode. Connect a Kilo AI, OpenRouter, or Hugging Face key for live code edits.</p>
      <div class="actions">
        <button id="addBtn" class="btn primary">+ Add Item</button>
        <button id="themeBtn" class="btn ghost">Toggle Glow</button>
      </div>
    </header>
    <section class="stats">
      <div class="card"><span class="label">Items</span><strong id="countVal">3</strong></div>
      <div class="card"><span class="label">Completed</span><strong id="doneVal">1</strong></div>
      <div class="card"><span class="label">Status</span><strong class="ok">Live</strong></div>
    </section>
    <section id="list" class="list"></section>
  </main>
  <script src="app.js"></script>
</body>
</html>
=== END ===

=== FILE: styles.css ===
:root { --bg:#09090B; --panel:#18181B; --border:#27272A; --text:#FAFAFA; --muted:#A1A1AA; --accent:#8B5CF6; --blue:#3B82F6; }
* { box-sizing: border-box; margin: 0; padding: 0; font-family: system-ui, -apple-system, sans-serif; }
body { background: var(--bg); color: var(--text); min-height: 100vh; padding: 20px; transition: background 0.3s ease; }
body.glow { background: radial-gradient(circle at top right, rgba(139,92,246,0.22), #09090B 55%); }
.shell { max-width: 680px; margin: 0 auto; display: flex; flex-direction: column; gap: 18px; }
.badge { display: inline-block; padding: 4px 10px; border-radius: 999px; font-size: 11px; letter-spacing: .04em; background: rgba(139,92,246,0.18); color: #C4B5FD; border: 1px solid rgba(139,92,246,0.4); }
.hero h1 { font-size: 28px; margin: 10px 0 6px; letter-spacing: -0.02em; }
.hero p { color: var(--muted); font-size: 14px; line-height: 1.5; }
.actions { display: flex; gap: 10px; margin-top: 14px; }
.btn { padding: 10px 16px; border-radius: 10px; font-weight: 600; font-size: 13px; border: 1px solid var(--border); cursor: pointer; }
.btn.primary { background: linear-gradient(135deg, var(--accent), var(--blue)); color: white; border: none; }
.btn.ghost { background: var(--panel); color: var(--text); }
.stats { display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px; }
.card { background: var(--panel); border: 1px solid var(--border); border-radius: 14px; padding: 14px; display: flex; flex-direction: column; gap: 4px; }
.label { font-size: 11px; color: var(--muted); text-transform: uppercase; }
.card strong { font-size: 20px; }
.ok { color: #10B981; }
.list { display: flex; flex-direction: column; gap: 8px; }
.row { display: flex; align-items: center; justify-content: space-between; background: var(--panel); border: 1px solid var(--border); border-radius: 12px; padding: 12px 14px; cursor: pointer; }
.row.done span { text-decoration: line-through; color: var(--muted); }
.dot { width: 10px; height: 10px; border-radius: 50%; background: var(--accent); margin-right: 10px; display: inline-block; }
.row.done .dot { background: #10B981; }
=== END ===

=== FILE: app.js ===
const items = [
  { title: "Review generated layout", done: true },
  { title: "Connect free-tier API key in Settings", done: false },
  { title: "Customize colors and interactions", done: false }
];
const list = document.getElementById("list");
const countVal = document.getElementById("countVal");
const doneVal = document.getElementById("doneVal");
function render() {
  list.innerHTML = "";
  items.forEach((item, idx) => {
    const row = document.createElement("div");
    row.className = "row" + (item.done ? " done" : "");
    row.innerHTML = '<div><span class="dot"></span><span>' + item.title + '</span></div><small>' + (item.done ? "Done" : "Tap") + '</small>';
    row.onclick = () => { items[idx].done = !items[idx].done; render(); };
    list.appendChild(row);
  });
  countVal.textContent = items.length;
  doneVal.textContent = items.filter(x => x.done).length;
}
document.getElementById("addBtn").onclick = () => {
  items.unshift({ title: "New task #" + (items.length + 1), done: false });
  render();
};
document.getElementById("themeBtn").onclick = () => document.body.classList.toggle("glow");
render();
=== END ===
        """.trimIndent()
    }
}
