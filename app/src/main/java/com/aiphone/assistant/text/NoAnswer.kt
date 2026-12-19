package com.aiphone.assistant.text

/**
 * 模型回答「无」的判定（记忆归纳与下一步建议共用）。
 *
 * ## 为什么不能只判断四个写死的前缀
 *
 * 模型被要求「没有内容就只写一个字：无」，但它经常在后面补一句理由：
 * 「无。」「无，这次只是简单验证」「无 —— 看不出方向」。旧判定只覆盖
 * 「无」「无\n…」「无（…）」「无(…)」四种，这些回答会被当成一条正文
 * 建议/记忆，甚至写进 memory.md 或显示在「接下来可能想做什么」里
 * （2026-12-10 审查 #11）。
 *
 * ## 为什么不能直接 startsWith("无")
 *
 * 「无法打开设置时怎么办」本身是一条正常建议：只有「无」后面紧跟的是
 * 结尾 / 空白 / 标点（说明句已结束或转入解释）才算否定回答。
 */
object NoAnswer {

    /** 「无」后面允许紧跟的分隔符（全角为主，兼容模型常写的半角）。 */
    private const val SEPARATORS = "。．.，,、;；:：!！?？—–-…~～（(【[《<"

    /**
     * 这段文本是否表示「没有」。
     *
     * 只看第一行非空文本：它以「无」开头，且「无」之后是结尾、空白或
     * 标点 —— 这样「无。」「无 —— 没方向」「无（重复）」「无\n原因」都命中，
     * 而「无法打开设置…」这类真正有内容的回答不受影响。
     */
    fun matches(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        val firstLine = trimmed.lineSequence().firstOrNull { it.isNotBlank() }?.trim()
            ?: return false
        if (firstLine == "无") return true
        if (!firstLine.startsWith("无")) return false
        val next = firstLine[1]
        return next.isWhitespace() || SEPARATORS.indexOf(next) >= 0
    }
}
