package com.aiphone.assistant.skill

import android.content.Context
import com.aiphone.assistant.ChannelController
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * ReadSettingSkill 的入口校验：非法 namespace/key 要在碰 Shizuku 之前直接返回。
 *
 * 测试环境没装 Shizuku：如果校验被绕过、走到 ShizukuBridge.state，
 * 返回文案会是「Shizuku 未就绪…」而不是参数错误，断言会失败。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReadSettingSkillGuardTest {

    private fun skillContext(): SkillContext {
        val app = RuntimeEnvironment.getApplication() as Context
        return SkillContext(app, ChannelController(app, browserForeground = { false }))
    }

    @Test
    fun `非法 namespace 直接返回 不跑 Shizuku`() = runBlocking {
        val out = ReadSettingSkill.run(
            skillContext(),
            JSONObject().put("namespace", "global; id").put("key", "wifi_on"),
        )
        assertTrue(out, out.contains("namespace"))
        assertTrue(out, out.contains("未执行任何命令"))
        assertFalse(out, out.contains("Shizuku 未就绪"))
    }

    @Test
    fun `非法 key 直接返回 不跑 Shizuku`() = runBlocking {
        val out = ReadSettingSkill.run(
            skillContext(),
            JSONObject().put("namespace", "global").put("key", "wifi_on; id"),
        )
        assertTrue(out, out.contains("key 格式不对"))
        assertTrue(out, out.contains("未执行任何命令"))
        assertFalse(out, out.contains("Shizuku 未就绪"))
    }

    @Test
    fun `缺少 key 直接返回`() = runBlocking {
        val out = ReadSettingSkill.run(skillContext(), JSONObject().put("namespace", "global"))
        assertTrue(out, out.contains("缺少参数"))
    }
}