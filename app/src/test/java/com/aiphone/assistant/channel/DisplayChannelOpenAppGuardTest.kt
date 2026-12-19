package com.aiphone.assistant.channel

import android.content.Context
import com.aiphone.assistant.touch.TouchAction
import com.aiphone.assistant.touch.TouchKind
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * DisplayChannel 的 OPEN_APP 入口守卫（2026-12-10 代码审查第 1 条）。
 *
 * 非法包名必须在 openAppOnDisplay 入口直接返回：不能去 AdbShell（虽然那里
 * 也会拦），更不能白等一轮 900ms/1500ms + 探测。直接返回的文案以
 * 「「打开应用」」开头；绕过入口后会变成「应用没能起在副屏上…」的通用失败文案。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DisplayChannelOpenAppGuardTest {

    @Test
    fun `非法包名的 open_app 在副屏入口直接返回`() = runBlocking {
        val app = RuntimeEnvironment.getApplication() as Context
        val channel = DisplayChannel(app, displayId = 1, size = 1080 to 1920)
        val out = channel.perform(
            TouchAction(kind = TouchKind.OPEN_APP, packageName = "com.x; id"),
            null,
            null,
        )
        assertTrue("应直接返回包名格式不对: $out", out.orEmpty().contains("包名格式不对"))
        assertTrue("应是入口校验文案而不是两轮失败文案: $out", out.orEmpty().startsWith("「打开应用」"))
    }
}