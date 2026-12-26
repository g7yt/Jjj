package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalForgeColors
import kotlinx.coroutines.delay

private sealed interface MdBlock {
    data class TextBlock(val text: String) : MdBlock
    data class CodeBlock(val language: String, val code: String) : MdBlock
}

@Composable
fun MarkdownMessageText(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.TextBlock -> RenderRichParagraphs(block.text)
                is MdBlock.CodeBlock -> SyntaxCodeCard(language = block.language, code = block.code)
            }
        }
    }
}

@Composable
private fun RenderRichParagraphs(text: String) {
    val lines = text.trimEnd().lines()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        lines.forEach { rawLine ->
            val line = rawLine.trimEnd()
            when {
                line.isBlank() -> Spacer(Modifier.height(2.dp))
                line.startsWith("### ") -> Text(
                    text = line.removePrefix("### "),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                line.startsWith("## ") -> Text(
                    text = line.removePrefix("## "),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                line.startsWith("# ") -> Text(
                    text = line.removePrefix("# "),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                line.startsWith("- ") || line.startsWith("* ") -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("•", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = formatInlineMarkdown(line.drop(2), MaterialTheme.colorScheme.primary),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                else -> Text(
                    text = formatInlineMarkdown(line, MaterialTheme.colorScheme.primary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun SyntaxCodeCard(
    language: String,
    code: String,
    modifier: Modifier = Modifier
) {
    val forge = LocalForgeColors.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(forge.codeBackground)
            .border(1.dp, forge.borderSubtle, RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF16161C))
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = language.ifBlank { "code" }.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFA1A1AA)
            )
            IconButton(
                onClick = {
                    clipboard.setText(AnnotatedString(code))
                    copied = true
                }
            ) {
                Icon(
                    imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = stringResource(R.string.cd_copy_code),
                    tint = if (copied) Color(0xFF10B981) else Color(0xFFA1A1AA),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        val highlighted = remember(code, language) { highlightSyntax(code, language) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(12.dp)
        ) {
            Text(
                text = highlighted,
                fontFamily = JetBrainsMono,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = Color(0xFFE4E4E7)
            )
        }
    }
}

private fun parseMarkdownBlocks(raw: String): List<MdBlock> {
    val result = mutableListOf<MdBlock>()
    val regex = Regex("```([a-zA-Z0-9_+\\-]*)\\s*\\n([\\s\\S]*?)(```|$)")
    var lastIndex = 0
    regex.findAll(raw).forEach { match ->
        if (match.range.first > lastIndex) {
            val prose = raw.substring(lastIndex, match.range.first)
            if (prose.isNotBlank()) result.add(MdBlock.TextBlock(prose))
        }
        result.add(MdBlock.CodeBlock(match.groupValues[1], match.groupValues[2].trimEnd()))
        lastIndex = match.range.last + 1
    }
    if (lastIndex < raw.length) {
        val tail = raw.substring(lastIndex)
        if (tail.isNotBlank()) result.add(MdBlock.TextBlock(tail))
    }
    return if (result.isEmpty()) listOf(MdBlock.TextBlock(raw)) else result
}

private fun formatInlineMarkdown(input: String, accent: Color): AnnotatedString = buildAnnotatedString {
    val regex = Regex("(\\*\\*[^*]+\\*\\*|`[^`]+`|\\*[^*]+\\*)")
    var idx = 0
    regex.findAll(input).forEach { match ->
        append(input.substring(idx, match.range.first))
        val token = match.value
        when {
            token.startsWith("**") && token.endsWith("**") -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                append(token.removeSurrounding("**"))
                pop()
            }
            token.startsWith("`") && token.endsWith("`") -> {
                pushStyle(
                    SpanStyle(
                        fontFamily = JetBrainsMono,
                        color = accent,
                        background = accent.copy(alpha = 0.14f),
                        fontSize = 12.5.sp
                    )
                )
                append(" ${token.removeSurrounding("`")} ")
                pop()
            }
            token.startsWith("*") && token.endsWith("*") -> {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                append(token.removeSurrounding("*"))
                pop()
            }
        }
        idx = match.range.last + 1
    }
    if (idx < input.length) append(input.substring(idx))
}

fun highlightSyntax(code: String, language: String): AnnotatedString = buildAnnotatedString {
    append(code)
    val kwColor = Color(0xFFC4B5FD)
    val strColor = Color(0xFF86EFAC)
    val numColor = Color(0xFFFCD34D)
    val commentColor = Color(0xFF71717A)
    val tagColor = Color(0xFF60A5FA)

    val keywords = when (language.lowercase()) {
        "html", "htm" -> emptyList()
        "css" -> listOf("display", "flex", "grid", "background", "color", "border", "padding", "margin", "font-family", "position", "border-radius", "transition")
        "python", "py" -> listOf("def", "class", "import", "from", "return", "if", "elif", "else", "for", "in", "while", "try", "except", "with", "as", "async", "await", "True", "False", "None")
        else -> listOf("val", "var", "fun", "const", "let", "function", "return", "if", "else", "for", "while", "class", "import", "export", "from", "async", "await", "try", "catch", "new", "true", "false", "null", "document", "window", "println", "console")
    }

    if (keywords.isNotEmpty()) {
        val kwRegex = Regex("\\b(${keywords.joinToString("|")})\\b")
        kwRegex.findAll(code).forEach {
            addStyle(SpanStyle(color = kwColor, fontWeight = FontWeight.Medium), it.range.first, it.range.last + 1)
        }
    }
    if (language.lowercase() in listOf("html", "htm", "jsx", "tsx")) {
        Regex("</?[a-zA-Z0-9\\-]+").findAll(code).forEach {
            addStyle(SpanStyle(color = tagColor), it.range.first, it.range.last + 1)
        }
    }
    Regex("\\b\\d+(\\.\\d+)?\\b").findAll(code).forEach {
        addStyle(SpanStyle(color = numColor), it.range.first, it.range.last + 1)
    }
    Regex("(\"[^\"\\n]*\"|'[^'\\n]*')").findAll(code).forEach {
        addStyle(SpanStyle(color = strColor), it.range.first, it.range.last + 1)
    }
    Regex("(//[^\\n]*|#[^\\n]*|/\\*[\\s\\S]*?\\*/)").findAll(code).forEach {
        addStyle(SpanStyle(color = commentColor, fontStyle = FontStyle.Italic), it.range.first, it.range.last + 1)
    }
}
