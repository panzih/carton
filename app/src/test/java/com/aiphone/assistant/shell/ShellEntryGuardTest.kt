package com.aiphone.assistant.shell

import android.content.Context
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * 入口纵深防御：非法包名/组件必须在**调用 ShizukuBridge.run 之前**被挡下。
 *
 * 这里没有装 Shizuku：一旦校验被绕过，返回的会是「还没装 Shizuku…」之类的
 * 状态文案（或卡在绑定等待），断言「包名格式不对 / 组件格式不对」就会失败。
 * 也就是说，这组用例能在不 mock Shizuku 的前提下证明校验发生在 shell 之前。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShellEntryGuardTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Test
    fun `AdbShell 拒绝非法包名且不调 Shizuku`() = runBlocking {
        val out = AdbShell.startAppOnDisplay(context, 1, "com.x; id")
        assertTrue(out, out.contains("包名格式不对"))
    }

    @Test
    fun `AdbShell 拒绝非法 component 且不调 Shizuku`() = runBlocking {
        val out = AdbShell.startAppOnDisplay(
            context, 1, "com.example.app", "com.example.app/.MainActivity; id",
        )
        assertTrue(out, out.contains("组件格式不对"))
    }

    @Test
    fun `AdbShell 对空 component 也不放行`() = runBlocking {
        val out = AdbShell.startAppOnDisplay(context, 1, "com.example.app", "")
        assertTrue(out, out.contains("组件格式不对"))
    }

    @Test
    fun `ShellService 跨进程入口拒绝非法 component 不 exec`() {
        val out = ShellService().startOnDisplay("com.example.app/.MainActivity; id", 1)
        assertTrue(out, out.contains("组件格式不对"))
    }
}