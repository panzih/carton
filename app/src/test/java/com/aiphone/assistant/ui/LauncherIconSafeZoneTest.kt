package com.aiphone.assistant.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.hypot

/**
 * 钉住启动图标的"别撑满"这条线。
 *
 * ## 之前错在哪
 *
 * 自适应图标的前景是 108dp 画布，但启动器只显示中间 72dp（半径 36dp），
 * 而且**保证不裁的只有半径 33dp 的安全圆**。
 *
 * `ic_box_logo` 是按 108dp 画满的：外轮廓顶点离中心 48.08dp，
 * 加描边 49.78dp —— 比可见半径还大一截。圆形/圆角遮罩下四个角直接被切掉，
 * 看起来就是"图标太大、撑满了"。
 *
 * 当时那句注释（"内容范围 20..88，落在安全区 18..90 之内"）把**可见正方形**
 * 当成了安全区，所以问题一直没被发现。这个用例就是防这个误读。
 *
 * ## 为什么是几何断言而不是看图
 *
 * 切角是个纯几何问题：顶点到中心的距离 vs 33dp。直接读资源里的
 * pathData 和 inset 算距离，比截图比对稳定得多，也不用模拟器。
 */
class LauncherIconSafeZoneTest {

    private val resDir: File by lazy { findResDir() }

    private fun findResDir(): File {
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        while (dir != null) {
            val candidate = File(dir, "src/main/res")
            if (candidate.isDirectory) return candidate
            val nested = File(dir, "app/src/main/res")
            if (nested.isDirectory) return nested
            dir = dir.parentFile
        }
        throw IllegalStateException("找不到 src/main/res（user.dir=${System.getProperty("user.dir")}）")
    }

    private fun read(relative: String): String {
        val f = File(resDir, relative)
        assertTrue("资源不存在：$f", f.isFile)
        return f.readText()
    }

    /** 矢量图里的 viewport 尺寸（正方形，取 viewportWidth） */
    private fun viewportOf(xml: String): Double =
        Regex("""android:viewportWidth="([\d.]+)"""").find(xml)
            ?.groupValues?.get(1)?.toDouble()
            ?: error("读不到 viewportWidth")

    private fun strokeWidthOf(xml: String): Double =
        Regex("""android:strokeWidth="([\d.]+)"""").find(xml)
            ?.groupValues?.get(1)?.toDouble()
            ?: 0.0

    /** 从 pathData 里取出所有顶点（M/L 后面的坐标对） */
    private fun verticesOf(xml: String): List<Pair<Double, Double>> {
        val pathData = Regex("""android:pathData="([^"]+)"""", RegexOption.DOT_MATCHES_ALL)
            .find(xml)?.groupValues?.get(1)
            ?: error("读不到 pathData")

        val points = mutableListOf<Pair<Double, Double>>()
        var pending: Double? = null
        Regex("""[MLZmlz]|-?\d+(?:\.\d+)?""").findAll(pathData).forEach { m ->
            val token = m.value
            if (token.first().isLetter()) {
                pending = null
                return@forEach
            }
            val v = token.toDouble()
            if (pending == null) {
                pending = v
            } else {
                points += pending!! to v
                pending = null
            }
        }
        return points
    }

    /** foreground 层的内缩量（dp）；没写 android:inset 就是 0 */
    private fun insetOf(xml: String): Double =
        Regex("""android:inset="([\d.]+)dp"""").find(xml)
            ?.groupValues?.get(1)?.toDouble()
            ?: 0.0

    private val safeRadiusDp = 33.0
    private val visibleRadiusDp = 36.0  // 72dp 可见正方形的一半

    @Test
    fun `启动图标前景把图形收在安全圆之内`() {
        val logo = read("drawable/ic_box_logo.xml")
        val foreground = read("drawable/ic_launcher_foreground.xml")

        val canvas = viewportOf(logo)
        val center = canvas / 2
        val stroke = strokeWidthOf(logo)
        val inset = insetOf(foreground)

        // <inset> 是把整幅图（含描边）一起缩放的
        val scale = (canvas - 2 * inset) / canvas

        val farthest = verticesOf(logo).maxOf { (x, y) -> hypot(x - center, y - center) }
        // 顶点在描边中心线上，实际边缘还要多出半个描边（描边也随 inset 缩放）
        val farthestEdge = (farthest + stroke / 2) * scale

        assertTrue(
            "启动图标仍会出界：图形最远 ${"%.2f".format(farthestEdge)}dp，" +
                "超过安全圆 ${safeRadiusDp}dp（可见半径 $visibleRadiusDp dp）——" +
                "启动器遮罩会把角切掉，看起来就是'撑满'。",
            farthestEdge <= safeRadiusDp,
        )
    }

    @Test
    fun `两个自适应图标都走内缩后的前景`() {
        listOf("mipmap-anydpi-v26/ic_launcher.xml", "mipmap-anydpi-v26/ic_launcher_round.xml")
            .forEach { name ->
                val xml = read(name)
                assertTrue(
                    "$name 仍然直接引用 ic_box_logo —— 那是铺满 108dp 的原图，会撑出安全区。",
                    xml.contains("@drawable/ic_launcher_foreground"),
                )
                assertTrue(
                    "$name 的 monochrome 层也要用内缩后的图（主题图标同样会被遮罩切角）。",
                    Regex("""<monochrome[^>]*@drawable/ic_launcher_foreground""").containsMatchIn(xml),
                )
                assertTrue(
                    "$name 不该再出现 @drawable/ic_box_logo",
                    !xml.contains("@drawable/ic_box_logo"),
                )
            }
    }

    @Test
    fun `内缩不能缩到看不见`() {
        val logo = read("drawable/ic_box_logo.xml")
        val foreground = read("drawable/ic_launcher_foreground.xml")

        val canvas = viewportOf(logo)
        val center = canvas / 2
        val stroke = strokeWidthOf(logo)
        val inset = insetOf(foreground)
        val scale = (canvas - 2 * inset) / canvas

        val farthest = verticesOf(logo).maxOf { (x, y) -> hypot(x - center, y - center) }
        val farthestEdge = (farthest + stroke / 2) * scale

        // 外轮廓至少占到可见半径的六成，否则图标在桌面上显得又小又空
        assertTrue(
            "图标缩得太小了：外轮廓只到 ${"%.2f".format(farthestEdge)}dp，" +
                "在 $visibleRadiusDp dp 可见区里显得过小。",
            farthestEdge >= visibleRadiusDp * 0.6,
        )
    }
}
