package com.kagzio.doc.presentation.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Bullet(val indentLevel: Int, val text: String) : MdBlock
    data class Numbered(val indentLevel: Int, val number: String, val text: String) : MdBlock
    data class CodeBlock(val code: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
}

/**
 * Lightweight Compose Markdown renderer supporting headings, bold/italic,
 * inline code, fenced code blocks, bullet lists, and numbered lists.
 */
@Composable
fun MarkdownText(
    markdown: String,
    color: Color,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 14.sp,
    lineHeight: TextUnit = 20.sp,
) {
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> {
                    val headingSize = when (block.level) {
                        1 -> 18.sp
                        2 -> 16.sp
                        else -> 15.sp
                    }
                    Text(
                        text = parseInlineMarkdown(block.text),
                        color = color,
                        fontSize = headingSize,
                        fontWeight = FontWeight.Bold,
                        lineHeight = (headingSize.value + 5).sp,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }

                is MdBlock.Bullet -> {
                    Row(
                        modifier = Modifier.padding(start = (block.indentLevel * 12).dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "•",
                            color = color,
                            fontSize = fontSize,
                            fontWeight = FontWeight.Bold,
                            lineHeight = lineHeight,
                        )
                        Text(
                            text = parseInlineMarkdown(block.text),
                            color = color,
                            fontSize = fontSize,
                            lineHeight = lineHeight,
                        )
                    }
                }

                is MdBlock.Numbered -> {
                    Row(
                        modifier = Modifier.padding(start = (block.indentLevel * 12).dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "${block.number}.",
                            color = color,
                            fontSize = fontSize,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = lineHeight,
                        )
                        Text(
                            text = parseInlineMarkdown(block.text),
                            color = color,
                            fontSize = fontSize,
                            lineHeight = lineHeight,
                        )
                    }
                }

                is MdBlock.CodeBlock -> {
                    Text(
                        text = block.code,
                        color = Color(0xFF1F2937),
                        fontSize = 12.5.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 18.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFE5E7EB), RoundedCornerShape(8.dp))
                            .padding(10.dp),
                    )
                }

                is MdBlock.Paragraph -> {
                    Text(
                        text = parseInlineMarkdown(block.text),
                        color = color,
                        fontSize = fontSize,
                        lineHeight = lineHeight,
                    )
                }
            }
        }
    }
}

private fun parseMarkdownBlocks(markdown: String): List<MdBlock> {
    val result = mutableListOf<MdBlock>()
    val lines = markdown.replace("\r\n", "\n").lines()
    var i = 0
    val paragraphBuffer = mutableListOf<String>()

    fun flushParagraph() {
        if (paragraphBuffer.isNotEmpty()) {
            result += MdBlock.Paragraph(paragraphBuffer.joinToString("\n"))
            paragraphBuffer.clear()
        }
    }

    val headingRegex = Regex("""^(#{1,4})\s+(.+)$""")
    val bulletRegex = Regex("""^(\s*)[-*•]\s+(.+)$""")
    val numberedRegex = Regex("""^(\s*)(\d+)\.\s+(.+)$""")

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        if (trimmed.startsWith("```")) {
            flushParagraph()
            val codeLines = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                codeLines += lines[i]
                i++
            }
            result += MdBlock.CodeBlock(codeLines.joinToString("\n"))
            i++
            continue
        }

        if (trimmed.isEmpty()) {
            flushParagraph()
            i++
            continue
        }

        headingRegex.matchEntire(trimmed)?.let { match ->
            flushParagraph()
            result += MdBlock.Heading(match.groupValues[1].length, match.groupValues[2].trim())
            i++
            continue
        }

        bulletRegex.matchEntire(line)?.let { match ->
            flushParagraph()
            val indent = (match.groupValues[1].length / 2).coerceAtMost(3)
            result += MdBlock.Bullet(indent, match.groupValues[2].trim())
            i++
            continue
        }

        numberedRegex.matchEntire(line)?.let { match ->
            flushParagraph()
            val indent = (match.groupValues[1].length / 2).coerceAtMost(3)
            result += MdBlock.Numbered(indent, match.groupValues[2], match.groupValues[3].trim())
            i++
            continue
        }

        paragraphBuffer += trimmed
        i++
    }

    flushParagraph()
    return result
}

private fun parseInlineMarkdown(text: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("***", i) -> {
                val end = text.indexOf("***", i + 3)
                if (end != -1) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic))
                    append(parseInlineMarkdown(text.substring(i + 3, end)))
                    pop()
                    i = end + 3
                } else {
                    append("***")
                    i += 3
                }
            }

            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end != -1) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    append(parseInlineMarkdown(text.substring(i + 2, end)))
                    pop()
                    i = end + 2
                } else {
                    append("**")
                    i += 2
                }
            }

            text.startsWith("__", i) -> {
                val end = text.indexOf("__", i + 2)
                if (end != -1) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    append(parseInlineMarkdown(text.substring(i + 2, end)))
                    pop()
                    i = end + 2
                } else {
                    append("__")
                    i += 2
                }
            }

            text.startsWith("`", i) -> {
                val end = text.indexOf('`', i + 1)
                if (end != -1) {
                    pushStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = Color(0xFFE5E7EB),
                        )
                    )
                    append(text.substring(i + 1, end))
                    pop()
                    i = end + 1
                } else {
                    append('`')
                    i++
                }
            }

            text[i] == '*' && (i + 1 >= text.length || text[i + 1] != ' ') -> {
                val end = text.indexOf('*', i + 1)
                if (end != -1 && end > i + 1) {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(parseInlineMarkdown(text.substring(i + 1, end)))
                    pop()
                    i = end + 1
                } else {
                    append('*')
                    i++
                }
            }

            else -> {
                append(text[i])
                i++
            }
        }
    }
}
