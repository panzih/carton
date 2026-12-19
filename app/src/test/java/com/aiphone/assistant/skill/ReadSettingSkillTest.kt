package com.aiphone.assistant.skill

import com.aiphone.assistant.shell.ShellArgs
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ReadSettingSkill 的参数校验（2026-12-10 代码审查第 1 条 附带同类）。
 *
 * namespace/key 会被拼进 `settings get ...`，所以只允许白名单/安全字符。
 * 纯函数测试：validateArgs 不依赖 Android/Shizuku。
 */
class ReadSettingSkillTest {

    @Test
    fun `合法 namespace 和 key 通过`() {
        assertNull(ReadSettingSkill.validateArgs("global", "wifi_on"))
        assertNull(ReadSettingSkill.validateArgs("system", "screen_brightness"))
        assertNull(ReadSettingSkill.validateArgs("secure", "a.b_1"))
    }

    @Test
    fun `非法 namespace 被拒绝`() {
        listOf("global; id", "vendor", "GLOBAL", "global\n", "").forEach {
            val msg = ReadSettingSkill.validateArgs(it, "wifi_on")
            assertNotNull("应拒绝 namespace: <$it>", msg)
            assertTrue("应说明 namespace: $msg", msg!!.contains("namespace"))
        }
    }

    @Test
    fun `非法 key 被拒绝`() {
        val bad = listOf(
            "wifi_on; id",
            "wifi on",
            "wifi\$(id)",
            "wifi`id`",
            "wifi'",
            "wifi\n_on",
            "wifi_on|",
            "a".repeat(ShellArgs.MAX_SETTING_KEY_LENGTH + 1),
        )
        bad.forEach {
            val msg = ReadSettingSkill.validateArgs("global", it)
            assertNotNull("应拒绝 key: <$it>", msg)
            val text = msg.orEmpty()
            assertTrue("应说明 key 格式: $text", text.contains("key") && text.contains("格式不对"))
        }
    }

    @Test
    fun `缺少 key 仍是原来的说明`() {
        val msg = ReadSettingSkill.validateArgs("global", "")
        assertNotNull(msg)
        assertTrue(msg!!.contains("缺少参数"))
    }
}