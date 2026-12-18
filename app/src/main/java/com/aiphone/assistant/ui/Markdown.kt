package com.aiphone.assistant.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 一块 Markdown 的结构。解析与 Compose 渲染分开，纯解析可单测。 */
internal sealed interface MarkdownBlock {
    data class Paragraph(val text: String) : MarkdownBlock
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Bullet(val text: String, val depth: Int = 0) : MarkdownBlock
    data class Ordered(val number: Int, val text: String, val depth: Int = 0) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data class Code(val text: String, val language: String = "") : MarkdownBlock
    data object Rule : MarkdownBlock
}

private val MD_HEADING = Regex("^ {0,3}(#{1,6})\\s*(.*)$")
private val MD_FENCE = Regex("^ {0,3}(`{3,}|~{3,})\\s*(.*)$")
private val MD_BULLET = Regex("^(\\s*)[-*+•]\\s+(.*)$")
private val MD_ORDERED_DOT = Regex("^(\\s*)(\\d{1,3})\\.\\s+(.*)$")
private val MD_ORDERED_CN = Regex("^(\\s*)(\\d{1,3})[)、）]\\s*(.*)$")
private val MD_QUOTE = Regex("^ {0,3}> ?(.*)$")
private val MD_RULE = Regex("^ {0,3}((\\*[ \\t]*){3,}|(-[ \\t]*){3,}|(_[ \\t]*){3,})$")

private fun mdStartsBlock(line: String): Boolean =
    MD_FENCE.containsMatchIn(line) || MD_HEADING.containsMatchIn(line) ||
        MD_RULE.matches(line) || MD_BULLET.matches(line) ||
        MD_ORDERED_DOT.matches(line) || MD_ORDERED_CN.matches(line) || MD_QUOTE.matches(line)

/**
 * 把模型返回的 Markdown 拆成块级元素。
 *
 * 支持的语法来自日志里真实出现过的形态：**加粗**、`行内代码`、围栏代码块、
 * 标题、无序/有序列表、引用、分隔线、[链接](url)。不认识的写法按普通文字原样保留，
 * 绝不丢内容。之前界面层压根没有解析，模型打出的 **纸盒** 会原样露成星号。
 */
internal fun parseMarkdownBlocks(source: String): List<MarkdownBlock> {
    val lines = source.replace("\r\n", "\n").replace('\r', '\n').split('\n')
    val out = ArrayList<MarkdownBlock>()
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        if (line.isBlank()) { i++; continue }

        val fence = MD_FENCE.find(line)
        if (fence != null) {
            val marker = fence.groupValues[1]
            val ch = marker[0]
            val minLen = marker.length
            val language = fence.groupValues[2].trim()
            i++
            val code = StringBuilder()
            while (i < lines.size) {
                val t = lines[i].trim()
                if (t.length >= minLen && t.all { it == ch }) { i++; break }
                if (code.isNotEmpty()) code.append('\n')
                code.append(lines[i])
                i++
            }
            out += MarkdownBlock.Code(code.toString().trimEnd(), language)
            continue
        }

        val heading = MD_HEADING.matchEntire(line)
        if (heading != null) {
            val text = heading.groupValues[2].trim().trimEnd('#').trimEnd()
            if (text.isNotEmpty()) {
                out += MarkdownBlock.Heading(heading.groupValues[1].length, text)
            }
            i++
            continue
        }

        if (MD_RULE.matches(line)) { out += MarkdownBlock.Rule; i++; continue }

        if (MD_QUOTE.containsMatchIn(line)) {
            val quote = StringBuilder()
            while (i < lines.size) {
                val m = MD_QUOTE.find(lines[i]) ?: break
                if (quote.isNotEmpty()) quote.append('\n')
                quote.append(m.groupValues[1])
                i++
            }
            out += MarkdownBlock.Quote(quote.toString())
            continue
        }

        val bullet = MD_BULLET.matchEntire(line)
        if (bullet != null) {
            out += MarkdownBlock.Bullet(bullet.groupValues[2], bullet.groupValues[1].length / 2)
            i++
            continue
        }

        val ordered = MD_ORDERED_DOT.matchEntire(line) ?: MD_ORDERED_CN.matchEntire(line)
        if (ordered != null) {
            val num = ordered.groupValues[2].toIntOrNull() ?: 1
            out += MarkdownBlock.Ordered(num, ordered.groupValues[3], ordered.groupValues[1].length / 2)
            i++
            continue
        }

        val paragraph = StringBuilder()
        while (i < lines.size) {
            val l = lines[i]
            if (l.isBlank() || mdStartsBlock(l)) break
            if (paragraph.isNotEmpty()) paragraph.append('\n')
            paragraph.append(l.trimEnd())
            i++
        }
        out += MarkdownBlock.Paragraph(paragraph.toString().trim())
    }
    return out
}

/** 把一段文字里的行内 Markdown 变成带样式的 AnnotatedString。 */
internal fun buildMarkdownInline(
    text: String,
    linkStyles: TextLinkStyles,
    codeStyle: SpanStyle,
): AnnotatedString = buildAnnotatedString { appendMarkdownInline(text, linkStyles, codeStyle) }

private const val ESCAPABLE = "\\`*_{}[]()#+-.!>~|"

private fun AnnotatedString.Builder.appendMarkdownInline(
    text: String,
    linkStyles: TextLinkStyles,
    codeStyle: SpanStyle,
) {
    var i = 0
    while (i < text.length) {
        val c = text[i]
        if (c == '\\' && i + 1 < text.length && text[i + 1] in ESCAPABLE) {
            append(text[i + 1]); i += 2; continue
        }
        if (c == '`') {
            var ticks = 0
            while (i + ticks < text.length && text[i + ticks] == '`') ticks++
            val delim = "`".repeat(ticks)
            val close = text.indexOf(delim, i + ticks)
            if (close >= 0) {
                withStyle(codeStyle) { append(text.substring(i + ticks, close).trim()) }
                i = close + ticks
                continue
            }
        }
        if (c == '[') {
            val rb = text.indexOf(']', i + 1)
            if (rb > i + 1 && rb + 1 < text.length && text[rb + 1] == '(') {
                val rp = text.indexOf(')', rb + 2)
                if (rp > rb + 2) {
                    val label = text.substring(i + 1, rb)
                    val url = text.substring(rb + 2, rp).trim()
                    if (url.startsWith("http://") || url.startsWith("https://") || url.startsWith("mailto:")) {
                        withLink(LinkAnnotation.Url(url, linkStyles)) {
                            appendMarkdownInline(label, linkStyles, codeStyle)
                        }
                        i = rp + 1
                        continue
                    }
                }
            }
        }
        if (c == '~' && i + 1 < text.length && text[i + 1] == '~') {
            val close = text.indexOf("~~", i + 2)
            if (close > i + 2) {
                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                    appendMarkdownInline(text.substring(i + 2, close), linkStyles, codeStyle)
                }
                i = close + 2
                continue
            }
        }
        if (c == '*' || c == '_') {
            val double = i + 1 < text.length && text[i + 1] == c
            if (double) {
                val close = text.indexOf("" + c + c, i + 2)
                if (close > i + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        appendMarkdownInline(text.substring(i + 2, close), linkStyles, codeStyle)
                    }
                    i = close + 2
                    continue
                }
            } else {
                val close = text.indexOf(c, i + 1)
                if (close > i + 1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        appendMarkdownInline(text.substring(i + 1, close), linkStyles, codeStyle)
                    }
                    i = close + 1
                    continue
                }
            }
        }
        append(c)
        i++
    }
}

@Composable
private fun MarkdownRichText(
    text: String,
    style: TextStyle,
    color: Color,
    linkStyles: TextLinkStyles,
    codeStyle: SpanStyle,
    modifier: Modifier = Modifier,
) {
    val annotated = remember(text, linkStyles, codeStyle) {
        buildMarkdownInline(text, linkStyles, codeStyle)
    }
    Text(text = annotated, modifier = modifier, style = style, color = color)
}

/**
 * 模型消息的 Markdown 渲染。块级（列表/标题/代码块/引用）用 Column 排版，
 * 行内（粗体/斜体/行内代码/链接）用 AnnotatedString。
 */
@Composable
fun MarkdownText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = Color.Unspecified,
) {
    val blocks = remember(text) { parseMarkdownBlocks(text) }
    if (blocks.isEmpty()) {
        Text(text = text, modifier = modifier, style = style, color = color)
        return
    }
    val scheme = MaterialTheme.colorScheme
    val linkStyles = TextLinkStyles(style = SpanStyle(color = scheme.primary, textDecoration = TextDecoration.Underline))
    val codeStyle = SpanStyle(fontFamily = FontFamily.Monospace, background = scheme.surfaceContainerHighest, color = scheme.onSurface)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Paragraph -> MarkdownRichText(block.text, style, color, linkStyles, codeStyle)
                is MarkdownBlock.Heading -> {
                    val headingStyle = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge
                        2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall
                    }
                    MarkdownRichText(block.text, headingStyle.copy(fontWeight = FontWeight.Bold), color, linkStyles, codeStyle)
                }
                is MarkdownBlock.Bullet -> Row(
                    modifier = Modifier.fillMaxWidth().padding(start = (block.depth.coerceIn(0, 6) * 12).dp),
                ) {
                    Text(text = "•", modifier = Modifier.width(18.dp), style = style, color = color)
                    MarkdownRichText(block.text, style, color, linkStyles, codeStyle, Modifier.weight(1f))
                }
                is MarkdownBlock.Ordered -> Row(
                    modifier = Modifier.fillMaxWidth().padding(start = (block.depth.coerceIn(0, 6) * 12).dp),
                ) {
                    Text(text = "${block.number}.", modifier = Modifier.widthIn(min = 24.dp), style = style, color = color)
                    MarkdownRichText(block.text, style, color, linkStyles, codeStyle, Modifier.weight(1f))
                }
                is MarkdownBlock.Quote -> Row(modifier = Modifier.fillMaxWidth()) {
                    Text(text = "▎", style = style, color = scheme.primary)
                    MarkdownRichText(block.text, style, color, linkStyles, codeStyle, Modifier.weight(1f).padding(start = 4.dp))
                }
                is MarkdownBlock.Code -> Surface(
                    color = scheme.surfaceContainerHighest,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = block.text,
                        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(10.dp),
                        style = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                        ),
                        color = scheme.onSurface,
                        softWrap = false,
                    )
                }
                MarkdownBlock.Rule -> HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            }
        }
    }
}
