package com.aiphone.assistant.agent

import com.aiphone.assistant.touch.TouchKind
import org.json.JSONArray
import org.json.JSONObject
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
 * 解析层：OPEN_APP 的 package 必须是合法包名（2026-12-10 代码审查第 1 条）。
 *
 * 非法包名要给出可读 warning 并丢掉这条动作 —— 它只是给模型的第一层反馈，
 * 真正的防线还在 AdbShell / ShellService / ChannelMigration 入口（见 ShellArgsTest）。
 * 解析用到 org.json，沿用 ActionParserTest 的 Robolectric + SDK 34。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ActionParserOpenAppSecurityTest {

    private val w = 1080
    private val h = 2400

    private fun parseOpenApp(packageName: String): ActionParser.Parsed {
        val item = JSONObject()
            .put("action", "open_app")
            .put("package", packageName)
        val raw = JSONObject().put("actions", JSONArray().put(item)).toString()
        return ActionParser.parse(raw, w, h)
    }

    @Test
    fun `合法包名的 open_app 照常解析`() {
        val p = parseOpenApp("com.example.app")
        assertEquals(1, p.actions.size)
        assertEquals(TouchKind.OPEN_APP, p.actions[0].kind)
        assertEquals("com.example.app", p.actions[0].packageName)
        assertNull(p.warning)
    }

    @Test
    fun `OPEN_APP 非法包名被丢弃并回传包名格式不对的 warning`() {
        val bad = listOf(
            "com.x; rm -rf /",
            "com.x && id",
            "com.x|id",
            "\$(id)",
            "com.x id",
            "com.x\nid",
            "com.x' OR 1=1--",
            "com.x\"; id",
            "com.x\\",
            "com.x/y",
        )
        for (pkg in bad) {
            val p = parseOpenApp(pkg)
            assertTrue("非法包名应被丢弃: <$pkg>", p.actions.isEmpty())
            val warning = p.warning
            assertNotNull("应给出可读 warning: <$pkg>", warning)
            val text = warning.orEmpty()
            assertTrue("warning 应说明包名格式不对: $text", text.contains("包名格式不对"))
            assertTrue("warning 应提到打开应用: $text", text.contains("打开应用"))
        }
    }

    @Test
    fun `package_name 别名同样走包名校验`() {
        val item = JSONObject().put("action", "launch_app").put("package_name", "com.x; id")
        val raw = JSONObject().put("actions", JSONArray().put(item)).toString()
        val p = ActionParser.parse(raw, w, h)
        assertTrue(p.actions.isEmpty())
        assertNotNull(p.warning)
        assertTrue(p.warning!!.contains("包名格式不对"))
    }

    @Test
    fun `非法的 open_app 不拖累同批其他动作`() {
        val bad = JSONObject().put("action", "open_app").put("package", "com.x; id")
        val good = JSONObject().put("action", "tap").put("index", 3)
        val raw = JSONObject().put("actions", JSONArray().put(bad).put(good)).toString()
        val p = ActionParser.parse(raw, w, h)
        assertEquals(1, p.actions.size)
        assertEquals(TouchKind.TAP, p.actions[0].kind)
        assertNotNull(p.warning)
        assertTrue(p.warning!!.contains("包名格式不对"))
        assertFalse(p.actions.any { it.kind == TouchKind.OPEN_APP })
    }
}