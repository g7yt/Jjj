package com.example.data.projects

import com.example.data.model.TemplateFileSpec

/**
 * Parses AI-generated incremental file updates from Vibe Coding prompts.
 * Supports explicit `=== FILE: path === ... === END ===` blocks and gracefully
 * falls back to fenced code blocks labeled with filenames.
 */
object AiCodeParser {

    private val fileBlockRegex = Regex(
        """===\s*FILE:\s*([^\n=]+?)\s*===\s*\r?\n([\s\S]*?)\r?\n===\s*END\s*===""",
        RegexOption.IGNORE_CASE
    )

    private val fencedRegex = Regex(
        """```([a-zA-Z0-9_.\-/]+)\s*\r?\n([\s\S]*?)```"""
    )

    fun extractFiles(rawOutput: String): List<TemplateFileSpec> {
        val explicit = fileBlockRegex.findAll(rawOutput).mapNotNull { match ->
            val path = sanitizePath(match.groupValues[1]) ?: return@mapNotNull null
            val content = match.groupValues[2].trimEnd()
            TemplateFileSpec(
                path = path,
                language = inferLanguage(path),
                content = content
            )
        }.toList()

        if (explicit.isNotEmpty()) return explicit

        val fallback = mutableListOf<TemplateFileSpec>()
        fencedRegex.findAll(rawOutput).forEachIndexed { idx, match ->
            val tag = match.groupValues[1].trim().lowercase()
            val content = match.groupValues[2].trimEnd()
            val path = when {
                tag.contains('.') -> sanitizePath(tag)
                tag == "html" -> "index.html"
                tag == "css" -> "styles.css"
                tag == "js" || tag == "javascript" -> "app.js"
                tag == "ts" || tag == "typescript" -> "main.ts"
                tag == "py" || tag == "python" -> "main.py"
                tag == "json" -> "data.json"
                else -> "snippet_${idx + 1}.txt"
            } ?: return@forEachIndexed
            fallback.add(TemplateFileSpec(path = path, language = inferLanguage(path), content = content))
        }
        return fallback
    }

    fun inferLanguage(path: String): String = when (path.substringAfterLast('.', "").lowercase()) {
        "html", "htm" -> "html"
        "css" -> "css"
        "js", "mjs", "cjs" -> "javascript"
        "jsx" -> "jsx"
        "ts" -> "typescript"
        "tsx" -> "tsx"
        "json" -> "json"
        "py" -> "python"
        "md" -> "markdown"
        "kt" -> "kotlin"
        else -> "text"
    }

    fun sanitizePath(raw: String): String? {
        val cleaned = raw.trim().replace("\\", "/").trimStart('/')
        if (cleaned.isBlank() || cleaned.contains("..") || cleaned.contains('\u0000')) return null
        return cleaned.take(240)
    }
}
