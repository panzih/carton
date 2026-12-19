package com.aiphone.assistant.text

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoAnswerTest {

    @Test
    fun `无的各种后缀都算否定回答`() {
        listOf(
            "无",
            "无。",
            "无，这次只是简单验证",
            "无 —— 没方向",
            "无（重复）",
            "无(重复)",
            "无：没有新的记忆",
            "  无  \n原因",
        ).forEach { assertTrue("应判为无：$it", NoAnswer.matches(it)) }
    }

    @Test
    fun `以无为开头的实质内容不算否定回答`() {
        listOf(
            "无法打开设置时怎么办",
            "无糖饮料在哪里买",
            "无锡有什么好玩的",
            "",
            "   ",
        ).forEach { assertFalse("不应判为无：$it", NoAnswer.matches(it)) }
    }
}
