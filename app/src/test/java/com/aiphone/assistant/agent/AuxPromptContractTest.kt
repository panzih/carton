package com.aiphone.assistant.agent

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2026-12-10 审查 #4：归纳 / 建议 / 复盘复用主 system prompt，但主 prompt 结尾
 * 硬性要求「只输出一个 JSON 对象」，与纯文本输出格式直接冲突。
 * 这里钉住两端：非任务指令以「【这不是新任务】」开头；系统提示词的「输出」一节
 * 声明这种 user 消息是 JSON 要求的唯一例外。
 */
class AuxPromptContractTest {

    @Test
    fun `三类非任务指令都以这不是新任务开头`() {
        listOf(
            AgentPrompt.REVIEW_INSTRUCTION,
            AgentPrompt.SUGGEST_INSTRUCTION,
            AgentPrompt.DISTILL_INSTRUCTION,
        ).forEach { instruction ->
            assertTrue(
                "非任务指令必须以【这不是新任务】开头，否则系统提示词的例外不生效：${instruction.take(30)}",
                instruction.startsWith("【这不是新任务"),
            )
        }
    }

    @Test
    fun `系统提示词为非任务回合声明纯文本例外`() {
        val prompt = AgentPrompt.system(skillCatalog = "（测试目录）", memory = null, modelName = "")
        assertTrue("输出一节应明确提到【这不是新任务】这个例外", prompt.contains("【这不是新任务】"))
        assertTrue("例外应明确说不要输出 JSON", prompt.contains("不要输出 JSON"))
    }
}
