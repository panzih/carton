package com.aiphone.assistant.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `ShellArgs` 的格式校验（2026-12-10 代码审查第 1 条：命令注入）。
 *
 * 这些字符串最终会进 `sh -c`，所以重点不是「正常包名能过」，而是
 * 「任何可能改变 shell 语法的字符都过不了」。纯 Kotlin，不用 Robolectric。
 */
class ShellArgsTest {

    // ---- 包名 ----

    @Test
    fun `常见合法包名通过`() {
        listOf(
            "com.example.app",
            "com.aiphone.assistant",
            "com.android.settings",
            "tv.danmaku.bili",
            "a.b",
            "com.My_App2.test",
            "A.B",
        ).forEach { assertTrue("应通过: $it", ShellArgs.isValidPackage(it)) }
    }

    @Test
    fun `包名注入载荷一律拒绝`() {
        val bad = listOf(
            "",
            "com",
            "com.",
            ".com.x",
            "1com.x",
            "com..x",
            "com.x.",
            "com.x; rm -rf /",
            "com.x && id",
            "com.x|id",
            "com.x||id",
            "\$(id)",
            "com.x\$(id)",
            "com.x`id`",
            "com.x\nid",
            "com.x\r\nid",
            "com.x\n",
            "com.x\r",
            "com.x id",
            "com.x\tid",
            " com.x",
            "com.x ",
            "com.x'",
            "com.x\"",
            "com.x\\",
            "com.x/y",
            "com.x-1",
            "com.x:1",
            "com.x=1",
            "com.x>1",
        )
        bad.forEach { assertFalse("应拒绝: <$it>", ShellArgs.isValidPackage(it)) }
    }

    @Test
    fun `包名有长度上限`() {
        val atLimit = "a." + "b".repeat(ShellArgs.MAX_PACKAGE_LENGTH - 2)
        assertEquals(ShellArgs.MAX_PACKAGE_LENGTH, atLimit.length)
        assertTrue(ShellArgs.isValidPackage(atLimit))
        assertFalse(ShellArgs.isValidPackage(atLimit + "c"))
    }

    // ---- 组件 ----

    @Test
    fun `合法组件和相对组件通过`() {
        listOf(
            "com.android.settings/.Settings",
            "com.example.app/.MainActivity",
            "com.example.app/.ui.MainActivity",
            "com.example.app/com.example.app.MainActivity",
            "com.example.app/com.example.app.Outer\$Inner",
            "com.example.app/.Outer\$Inner",
            "com.example.app/com.other.Activity",
            "a.b/.C",
        ).forEach { assertTrue("应通过: $it", ShellArgs.isValidComponent(it)) }
    }

    @Test
    fun `组件注入载荷一律拒绝`() {
        val bad = listOf(
            "",
            "/",
            "com.a",
            "com.a/",
            "com.a//.MainActivity",
            "com.a/.MainActivity/extra",
            "com.a/MainActivity",
            "com.a/..MainActivity",
            "com.a/.MainActivity.",
            "com.a/com..MainActivity",
            "com.a/.MainActivity; id",
            "com.a/.MainActivity && id",
            "com.a/.MainActivity|id",
            "com.a/.MainActivity\$(id)",
            "com.a/.MainActivity`id`",
            "com.a/.Main Activity",
            "com.a/.Main\nActivity",
            "com.a/.MainActivity'",
            "com.a/.MainActivity\"",
            "com.a/.MainActivity\\",
            "com.a/.MainActivity#x",
            "com.a/.MainActivity:x",
            "com.a/.MainActivity%00",
            "com.a/.MainActivity\u0000",
            "com.a/.MainActivity&",
            "com.a/.MainActivity>",
            "; id / .Main",
            "com.a; id/.MainActivity",
        )
        bad.forEach { assertFalse("应拒绝: <$it>", ShellArgs.isValidComponent(it)) }
    }

    @Test
    fun `组件的 activity 段有长度上限`() {
        assertFalse(ShellArgs.isValidComponent("a.b/." + "A".repeat(ShellArgs.MAX_ACTIVITY_LENGTH)))
        assertTrue(ShellArgs.isValidComponent("a.b/." + "A".repeat(ShellArgs.MAX_ACTIVITY_LENGTH - 1)))
    }

    // ---- settings get ----

    @Test
    fun `settings namespace 只认 global system secure`() {
        listOf("global", "system", "secure").forEach {
            assertTrue("应通过: $it", ShellArgs.isValidSettingNamespace(it))
        }
        listOf("", "GLOBAL", "global ", " global", "global; id", "vendor", "system\n", "secure\$(id)").forEach {
            assertFalse("应拒绝: <$it>", ShellArgs.isValidSettingNamespace(it))
        }
    }

    @Test
    fun `settings key 只允许安全字符且限长`() {
        listOf("wifi_on", "screen_brightness", "zen_mode", "accelerometer_rotation", "a.b", "A_1").forEach {
            assertTrue("应通过: $it", ShellArgs.isValidSettingKey(it))
        }
        listOf(
            "", "wifi on", "wifi_on; id", "wifi_on&&id", "wifi_on|id", "wifi\$(id)",
            "wifi`id`", "wifi'", "wifi\"", "wifi\non", "wifi_on:", "wifi_on/", "wifi_on*",
        ).forEach { assertFalse("应拒绝: <$it>", ShellArgs.isValidSettingKey(it)) }
        val atLimit = "a".repeat(ShellArgs.MAX_SETTING_KEY_LENGTH)
        assertTrue(ShellArgs.isValidSettingKey(atLimit))
        assertFalse(ShellArgs.isValidSettingKey(atLimit + "b"))
    }

    // ---- 给用户/模型看的中文原因 ----

    @Test
    fun `validatePackage 返回带包名格式不对的中文原因`() {
        assertNull(ShellArgs.validatePackage("com.example.app"))
        val msg = ShellArgs.validatePackage("com.x; id")
        assertNotNull(msg)
        assertTrue(msg!!.contains("包名格式不对"))
        val multiline = ShellArgs.validatePackage("com.x\nid")
        assertTrue(multiline!!.contains("包名格式不对"))
        assertFalse(multiline.contains("\n"))
    }

    @Test
    fun `validateComponent 返回带组件格式不对的中文原因`() {
        assertNull(ShellArgs.validateComponent("com.example.app/.MainActivity"))
        val msg = ShellArgs.validateComponent("com.a/.MainActivity; id")
        assertNotNull(msg)
        assertTrue(msg!!.contains("组件格式不对"))
    }
}