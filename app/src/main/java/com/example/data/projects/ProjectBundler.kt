package com.example.data.projects

import android.content.Context
import android.net.Uri
import com.example.data.model.ProjectFileDoc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Bundles project files into an isolated, self-contained HTML payload for
 * sandboxed WebView preview and exports safe .zip archives via Android SAF.
 */
object ProjectBundler {

    fun buildSandboxedHtml(files: List<ProjectFileDoc>, entryFile: String = "index.html"): String {
        val realFiles = files.filter { it.entryType != "FOLDER" }
        val entry = realFiles.firstOrNull { it.path.equals(entryFile, ignoreCase = true) }
            ?: realFiles.firstOrNull { it.path.endsWith(".html", ignoreCase = true) }
            ?: return """
                <!DOCTYPE html>
                <html><body style="background:#09090B;color:#A1A1AA;font-family:system-ui;display:flex;align-items:center;justify-content:center;height:100vh;margin:0;padding:24px;text-align:center;">
                <div><h3 style="color:#FAFAFA;margin:0 0 8px;">No HTML entry file yet</h3><p style="font-size:13px;">Create <code>index.html</code> or generate a project in Vibe Coding Studio to preview it here.</p></div>
                </body></html>
            """.trimIndent()

        var html = entry.content

        // Inline local CSS references
        val cssRegex = Regex("""<link[^>]+href=["']([^"']+\.css)["'][^>]*>""", RegexOption.IGNORE_CASE)
        html = cssRegex.replace(html) { match ->
            val target = match.groupValues[1].trimStart('/').removePrefix("./")
            val cssFile = realFiles.firstOrNull { it.path.equals(target, ignoreCase = true) }
            if (cssFile != null) "<style>\n${cssFile.content}\n</style>" else match.value
        }

        // Inline local JS script references
        val jsRegex = Regex("""<script[^>]+src=["']([^"']+\.js)["'][^>]*>\s*</script>""", RegexOption.IGNORE_CASE)
        html = jsRegex.replace(html) { match ->
            val target = match.groupValues[1].trimStart('/').removePrefix("./")
            val jsFile = realFiles.firstOrNull { it.path.equals(target, ignoreCase = true) }
            if (jsFile != null) "<script>\n${jsFile.content}\n</script>" else match.value
        }

        // Inject strict CSP blocking remote arbitrary fetches/iframes while permitting inline scripts/styles
        val cspMeta = """<meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src data:; font-src data:;">"""
        val errorHook = """
            <script>
              window.onerror = function(msg, src, line) {
                console.error("[SandboxError] " + msg + " (line " + line + ")");
                return false;
              };
            </script>
        """.trimIndent()

        return if (html.contains("<head>", ignoreCase = true)) {
            html.replaceFirst(Regex("<head>", RegexOption.IGNORE_CASE), "<head>\n$cspMeta\n$errorHook")
        } else {
            "<!DOCTYPE html><html><head>$cspMeta\n$errorHook</head><body>$html</body></html>"
        }
    }

    suspend fun exportZipToUri(
        context: Context,
        uri: Uri,
        files: List<ProjectFileDoc>
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            var count = 0
            val out = context.contentResolver.openOutputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Unable to open destination file."))
            out.use { stream ->
                ZipOutputStream(stream).use { zip ->
                    val usedEntries = mutableSetOf<String>()
                    files.filter { it.entryType != "FOLDER" }.forEach { file ->
                        val safeEntry = AiCodeParser.sanitizePath(file.path) ?: return@forEach
                        if (!usedEntries.add(safeEntry)) return@forEach
                        zip.putNextEntry(ZipEntry(safeEntry))
                        zip.write(file.content.toByteArray(Charsets.UTF_8))
                        zip.closeEntry()
                        count++
                    }
                }
            }
            Result.success(count)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
