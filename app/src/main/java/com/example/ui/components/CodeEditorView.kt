package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ForgeViolet
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalForgeColors

@Composable
fun CodeEditorView(
    code: String,
    language: String,
    onCodeChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val forge = LocalForgeColors.current
    val lineCount = remember(code) { code.count { it == '\n' } + 1 }
    val visualTransformation = remember(language) {
        VisualTransformation { text ->
            TransformedText(
                highlightSyntax(text.text, language),
                OffsetMapping.Identity
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(forge.codeBackground)
            .border(1.dp, forge.borderSubtle, RoundedCornerShape(12.dp))
    ) {
        val vScroll = rememberScrollState()
        val hScroll = rememberScrollState()

        Row(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(vScroll)
                .padding(vertical = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .width(42.dp)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.Top
            ) {
                for (n in 1..lineCount) {
                    Text(
                        text = n.toString(),
                        fontFamily = JetBrainsMono,
                        fontSize = 11.5.sp,
                        lineHeight = 19.sp,
                        color = Color(0xFF52525B),
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(hScroll)
                    .padding(end = 16.dp)
            ) {
                BasicTextField(
                    value = code,
                    onValueChange = onCodeChange,
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMono,
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                        color = Color(0xFFE4E4E7)
                    ),
                    cursorBrush = SolidColor(ForgeViolet),
                    visualTransformation = visualTransformation,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
