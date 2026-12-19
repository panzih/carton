package com.aiphone.assistant.agent

import android.graphics.Rect
import com.aiphone.assistant.a11y.UiNode
import com.aiphone.assistant.touch.TouchAction
import com.aiphone.assistant.touch.TouchKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 高风险动作闸门的纯函数测试。
 *
 * 背景（2026-10-27 评估 P0-4）：屏幕/网页内容是模型输入的一部分，
 * 恶意页面可以诱导模型去点支付/删除。这里钉住"执行层能识别"，
 * 以及"确认输出无法解析时按不通过处理"。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RiskGateTest {

    private fun node(text: String, index: Int = 1) = UiNode(
        index = index,
        className = "Button",
        text = text,
        contentDesc = "",
        viewId = "",
        bounds = Rect(0, 0, 100, 100),
        clickable = true,
        longClickable = false,
        scrollable = false,
        editable = false,
        enabled = true,
        checked = false,
    )

    private fun tap(label: String, index: Int = 1): Pair<TouchAction, UiNode> =
        TouchAction(kind = TouchKind.TAP, targetIndex = index) to node(label, index)

    private fun inputNode(
        text: String = "",
        index: Int = 1,
        contentDesc: String = "",
        editable: Boolean = true,
        isPassword: Boolean = false,
    ) = UiNode(
        index = index,
        className = "EditText",
        text = text,
        contentDesc = contentDesc,
        viewId = "",
        bounds = Rect(0, 0, 100, 100),
        clickable = true,
        longClickable = false,
        scrollable = false,
        editable = editable,
        enabled = true,
        checked = false,
        isPassword = isPassword,
    )

    @Test
    fun `支付转账删除发送授权都会命中`() {
        listOf("确认支付", "立即转账", "删除记录", "发送消息", "授权登录").forEach { label ->
            val (action, target) = tap(label)
            assertNotNull("应命中：$label", AgentLimits.highRiskReason(action, listOf(target), target))
        }
    }

    @Test
    fun `通用确认按钮不算高风险`() {
        listOf("确定", "确认", "好的", "完成", "保存").forEach { label ->
            val (action, target) = tap(label)
            assertNull("不应命中：$label", AgentLimits.highRiskReason(action, listOf(target), target))
        }
    }

    @Test
    fun `英文按整词匹配，book 不会命中 ok`() {
        val (bookAction, book) = tap("book")
        assertNull(AgentLimits.highRiskReason(bookAction, listOf(book), book))

        val (payAction, pay) = tap("Pay now")
        assertNotNull(AgentLimits.highRiskReason(payAction, listOf(pay), pay))
    }

    @Test
    fun `中文高风险词被空白或零宽拆开也命中`() {
        listOf("支 付", "转\n账", "删\u200B除", "发\u202E送").forEach { label ->
            val (action, target) = tap(label)
            assertNotNull(
                "应命中：$label",
                AgentLimits.highRiskReason(action, listOf(target), target),
            )
        }
    }

    @Test
    fun `输入 4 到 8 位数字按验证码处理`() {
        // 用中性标签，确保命中的是 OTP 形态而不是「验证码」三个字（#3 后标签也会命中）
        val target = node("搜索", index = 3)
        val action = TouchAction(kind = TouchKind.INPUT_TEXT, targetIndex = 3, text = "123456")
        assertNotNull(AgentLimits.highRiskReason(action, listOf(target), target))

        val normal = TouchAction(kind = TouchKind.INPUT_TEXT, targetIndex = 3, text = "你好")
        assertNull(AgentLimits.highRiskReason(normal, listOf(target), target))
    }

    @Test
    fun `验证码数字和密码标签被空白拆开也命中`() {
        val target = node("密 码", index = 3)
        val spacedOtp = TouchAction(
            kind = TouchKind.INPUT_TEXT,
            targetIndex = 3,
            text = "1 2 3 4 5 6",
        )
        assertNotNull(AgentLimits.highRiskReason(spacedOtp, listOf(target), target))
    }

    @Test
    fun `获取验证码按钮不算高风险`() {
        val (action, target) = tap("获取验证码")
        assertNull(AgentLimits.highRiskReason(action, listOf(target), target))
    }

    @Test
    fun `二次确认只认 CONFIRM 或 ABORT，其它一律解析失败`() {
        assertEquals(true, RiskReview.parse("CONFIRM: 用户明确要求转账")?.confirmed)
        assertEquals(false, RiskReview.parse("ABORT: 任务里没有要求")?.confirmed)
        assertNull(RiskReview.parse("好的，可以执行"))
        assertNull(RiskReview.parse(""))
        assertTrue(RiskReview.parse("confirm：没空格")?.confirmed == true)
        assertFalse(RiskReview.parse("ABORT")?.confirmed ?: true)
    }

    @Test
    fun `INPUT_TEXT 不传 hint 也能从 nodes 认出密码输入框`() {
        val target = inputNode(text = "密 码", index = 7)
        val action = TouchAction(kind = TouchKind.INPUT_TEXT, targetIndex = 7, text = "hunter2")
        assertNotNull("不传 hint 也要靠 nodes 里的标签命中", AgentLimits.highRiskReason(action, listOf(target)))
    }

    @Test
    fun `INPUT_TEXT 的敏感标签覆盖四个词（含 contentDesc 和零宽）`() {
        val cases = listOf("密 码" to "", "验\u200B证码" to "", "" to "卡号", "身份证" to "")
        cases.forEachIndexed { i, (text, desc) ->
            val target = inputNode(text = text, index = i + 1, contentDesc = desc)
            val action = TouchAction(kind = TouchKind.INPUT_TEXT, targetIndex = i + 1, text = "abc")
            assertNotNull(
                "应命中：${text.ifBlank { desc }}",
                AgentLimits.highRiskReason(action, listOf(target)),
            )
        }
    }

    @Test
    fun `INPUT_TEXT 掩码密码框靠 isPassword 命中`() {
        val target = inputNode(text = UiNode.PASSWORD_MASK, index = 4, isPassword = true)
        val action = TouchAction(kind = TouchKind.INPUT_TEXT, targetIndex = 4, text = "hunter2")
        assertNotNull(
            "•••• 标签没有敏感词，必须看 isPassword",
            AgentLimits.highRiskReason(action, listOf(target)),
        )
    }

    @Test
    fun `INPUT_TEXT 未给编号和坐标时回退到 editable 或 isPassword 节点`() {
        val plain = inputNode(text = "搜索", index = 1)
        val masked = inputNode(text = UiNode.PASSWORD_MASK, index = 2, isPassword = true)
        val action = TouchAction(kind = TouchKind.INPUT_TEXT, text = "hunter2")
        assertNotNull(
            "没有 index/坐标时通道写当前焦点框或第一个 editable；密码框要覆盖到",
            AgentLimits.highRiskReason(action, listOf(plain, masked)),
        )
    }

    @Test
    fun `普通输入框里输入普通文字不算高风险`() {
        val target = inputNode(text = "搜索", index = 2)
        val action = TouchAction(kind = TouchKind.INPUT_TEXT, targetIndex = 2, text = "hunter2")
        assertNull(AgentLimits.highRiskReason(action, listOf(target)))
        // target 为空（nodes 为空）时不崩溃、也不误报
        assertNull(AgentLimits.highRiskReason(action, emptyList()))
    }

    @Test
    fun `INPUT_TEXT 用坐标命中带敏感标签的输入框也命中`() {
        val target = inputNode(text = "密码", index = 9)
        val action = TouchAction(kind = TouchKind.INPUT_TEXT, x = 50, y = 50, text = "hunter2")
        assertNotNull(AgentLimits.highRiskReason(action, listOf(target)))
    }

    @Test
    fun `点击有命中节点但所有节点都没有标签时判高风险并带 className bounds`() {
        val icon = UiNode(
            index = 5,
            className = "ImageButton",
            text = "",
            contentDesc = "",
            viewId = "",
            bounds = Rect(10, 20, 110, 120),
            clickable = true,
            longClickable = false,
            scrollable = false,
            editable = false,
            enabled = true,
            checked = false,
        )
        val action = TouchAction(kind = TouchKind.TAP, x = 50, y = 50)
        val why = AgentLimits.highRiskReason(action, listOf(icon))
        assertNotNull("无标签控件无法确认语义，应判高风险", why)
        assertTrue("reason 应带 className：$why", why!!.contains("ImageButton"))
        assertTrue("reason 应带 bounds：$why", why.contains("10") && why.contains("120"))
    }

    @Test
    fun `点击没有命中任何节点时保持 null 不拦副屏坐标点击`() {
        val action = TouchAction(kind = TouchKind.TAP, x = 999, y = 999)
        assertNull(AgentLimits.highRiskReason(action, listOf(node("确定"))))
        assertNull(AgentLimits.highRiskReason(action, emptyList()))
    }

    @Test
    fun `多个命中节点里只要有一个有标签就不按无标签处理`() {
        val labeled = node("好的", 1)
        val silent = node("", 2)
        val action = TouchAction(kind = TouchKind.TAP, x = 50, y = 50)
        assertNull(AgentLimits.highRiskReason(action, listOf(silent, labeled)))
    }

    @Test
    fun `OPEN_APP 非空包名返回高风险 reason，空包名返回 null`() {
        val action = TouchAction(kind = TouchKind.OPEN_APP, packageName = "com.tencent.mm")
        val why = AgentLimits.highRiskReason(action, emptyList())
        assertNotNull(why)
        assertTrue(why!!.contains("com.tencent.mm"))
        assertNull(
            AgentLimits.highRiskReason(
                TouchAction(kind = TouchKind.OPEN_APP, packageName = ""),
                emptyList(),
            ),
        )
    }

    @Test
    fun `只有 OPEN_APP 跳过未开启即拦而总是走二次确认`() {
        assertTrue(AgentLimits.alwaysConfirm(TouchKind.OPEN_APP))
        assertFalse(AgentLimits.alwaysConfirm(TouchKind.TAP))
        assertFalse(AgentLimits.alwaysConfirm(TouchKind.INPUT_TEXT))
        assertFalse(AgentLimits.alwaysConfirm(TouchKind.BROWSER_EVAL))
    }
}
