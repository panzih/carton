package com.aiphone.assistant.ui

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 回归 2026-12-18：模型输出 `**纸盒**` 原样露出、列表变成星号。 */
class MarkdownTest {

    @Test
    fun `粗体标记被解析成样式而不是原样显示`() {
        val marked = buildMarkdownInline(
            "我是**纸盒**，一个安卓手机操作助手。",
            TextLinkStyles(),
            SpanStyle(fontFamily = FontFamily.Monospace),
        )
        assertEquals("我是纸盒，一个安卓手机操作助手。", marked.text)
        val bold = marked.spanStyles.firstOrNull { it.item.fontWeight == FontWeight.Bold }
        assertNotNull("粗体应带 fontWeight=Bold 的 SpanStyle", bold)
        assertEquals("纸盒", marked.text.substring(bold!!.start, bold.end))
        assertFalse(marked.text.contains("**"))
    }

    @Test
    fun `有序列表支持点号和中文括号`() {
        val blocks = parseMarkdownBlocks("先做两件事：\n1. 打开设置\n2）找到日志\n3、点导出")
        assertEquals(MarkdownBlock.Paragraph("先做两件事："), blocks[0])
        assertEquals(MarkdownBlock.Ordered(1, "打开设置"), blocks[1])
        assertEquals(MarkdownBlock.Ordered(2, "找到日志"), blocks[2])
        assertEquals(MarkdownBlock.Ordered(3, "点导出"), blocks[3])
    }

    @Test
    fun `无序列表标题引用和分隔线`() {
        val blocks = parseMarkdownBlocks("# 结果\n- 第一项\n- 第二项\n> 备注\n---")
        assertEquals(MarkdownBlock.Heading(1, "结果"), blocks[0])
        assertEquals(MarkdownBlock.Bullet("第一项"), blocks[1])
        assertEquals(MarkdownBlock.Bullet("第二项"), blocks[2])
        assertEquals(MarkdownBlock.Quote("备注"), blocks[3])
        assertEquals(MarkdownBlock.Rule, blocks[4])
    }

    @Test
    fun `围栏代码块内部内容原样保留`() {
        val blocks = parseMarkdownBlocks("看这段：\n```json\n{\"a\": \"**x**\"}\n```\n结束")
        assertEquals(MarkdownBlock.Paragraph("看这段："), blocks[0])
        val code = blocks[1] as MarkdownBlock.Code
        assertEquals("json", code.language)
        assertEquals("{\"a\": \"**x**\"}", code.text)
        assertEquals(MarkdownBlock.Paragraph("结束"), blocks[2])
    }

    @Test
    fun `行内代码和链接标签里的星号不会被当作强调`() {
        val marked = buildMarkdownInline(
            "用 `a**b**c` 打开 [设置](https://example.com)**页**",
            TextLinkStyles(),
            SpanStyle(fontFamily = FontFamily.Monospace),
        )
        assertTrue(marked.text.contains("a**b**c"))
        assertTrue(marked.text.contains("设置"))
        assertTrue(marked.text.contains("页"))
        assertFalse(marked.text.contains("**页**"))
    }

    @Test
    fun `没有 Markdown 的普通文字不解掉任何字符`() {
        val text = "已完成：屏幕出现「发送成功」。耗时 1.2 秒。"
        val blocks = parseMarkdownBlocks(text)
        assertEquals(listOf(MarkdownBlock.Paragraph(text)), blocks)
    }
}
