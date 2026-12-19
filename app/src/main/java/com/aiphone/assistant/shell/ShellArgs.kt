package com.aiphone.assistant.shell

/**
 * shell 命令里「外部数据」的格式校验。
 *
 * 模型看到的屏幕/网页文字不可信，而 `open_app` 的包名、解析出来的启动组件、
 * `read_setting` 的 key 最终会被拼进 `sh -c` 的命令串（`am start -n $component`、
 * `settings get $namespace $key` …）。字符串里只要出现分号、`&&`、`|`、
 * 反引号、引号或换行，就能从参数里跳出去，以 shell（uid=2000）身份执行任意命令。
 *
 * 所以**任何拼 shell 命令的入口**都必须先过这里 —— 解析层（ActionParser）
 * 的拒绝只是给模型的可读反馈，不能当作唯一防线。
 *
 * 纯 Kotlin（不依赖 Android），方便 JVM 单测；规则取「宁严勿松」。
 */
object ShellArgs {

    /** 包名长度上限（PackageParser 的常量上限是 255） */
    const val MAX_PACKAGE_LENGTH = 255

    /** 完整组件（`包名/Activity`）的长度上限 */
    const val MAX_COMPONENT_LENGTH = 512

    /** Activity 类名的长度上限 */
    const val MAX_ACTIVITY_LENGTH = 255

    /** settings key 的长度上限 */
    const val MAX_SETTING_KEY_LENGTH = 128

    /** `settings get` 允许的 namespace */
    val SETTING_NAMESPACES: Set<String> = setOf("global", "system", "secure")

    /**
     * 包名：字母开头，至少两段（必须带 `.`），每段只允许字母/数字/下划线。
     * 与审查清单给的 `^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z0-9_]+)+$` 一致。
     */
    private val PACKAGE_PATTERN = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")

    /**
     * Activity 名允许的字符。`$` 是 Java 内部类的分隔符（如 `Outer$Inner`），
     * Android 真实的组件里会出现，所以放行 —— 注意它只在被 shell 引号包住时才安全，
     * 拼命令时仍会对校验过的值加单引号。
     */
    private val ACTIVITY_PATTERN = Regex("^[A-Za-z0-9_.${'$'}]+$")

    /** settings key：字母/数字/下划线/点 */
    private val SETTING_KEY_PATTERN = Regex("^[A-Za-z0-9_.]+$")

    /**
     * 包名是否合法。
     *
     * 拒绝：空串、单段名（`com`）、`com..x`、`1com.x`、以及带分号/空格/`&&`/`|`/
     * `$()`/引号/反斜杠/斜杠/换行的任何输入。
     */
    fun isValidPackage(pkg: String): Boolean =
        pkg.length in 1..MAX_PACKAGE_LENGTH && PACKAGE_PATTERN.matches(pkg)

    /**
     * 完整组件名是否合法：`包名/Activity`。
     *
     * - 包名部分必须通过 [isValidPackage]；
     * - Activity 允许相对名（`.MainActivity` / `.ui.MainActivity`）或全限定名
     *   （`com.example.app.MainActivity`），只允许 `[A-Za-z0-9_.$]`；
     * - 不能有第二个 `/`、空段、`..`，总长不超过 [MAX_COMPONENT_LENGTH]。
     */
    fun isValidComponent(component: String): Boolean {
        if (component.length > MAX_COMPONENT_LENGTH) return false
        val slash = component.indexOf('/')
        if (slash <= 0 || slash != component.lastIndexOf('/')) return false
        val pkg = component.substring(0, slash)
        val activity = component.substring(slash + 1)
        if (!isValidPackage(pkg)) return false
        if (activity.isEmpty() || activity.length > MAX_ACTIVITY_LENGTH) return false
        if (!ACTIVITY_PATTERN.matches(activity)) return false
        // 相对名必须真的以 . 开头（".MainActivity"），且不能有空的路径段。
        if (activity.startsWith('.')) {
            val rest = activity.substring(1)
            return rest.isNotEmpty() && !rest.startsWith('.') &&
                !rest.endsWith('.') && !rest.contains("..")
        }
        // 非相对名必须是全限定名（至少带一个点）。
        return activity.contains('.') && !activity.endsWith('.') && !activity.contains("..")
    }

    /** `settings get` 的 namespace 只允许 global/system/secure */
    fun isValidSettingNamespace(namespace: String): Boolean = namespace in SETTING_NAMESPACES

    /** `settings get` 的 key：只允许字母/数字/下划线/点，最多 [MAX_SETTING_KEY_LENGTH] 个字符 */
    fun isValidSettingKey(key: String): Boolean =
        key.length in 1..MAX_SETTING_KEY_LENGTH && SETTING_KEY_PATTERN.matches(key)

    /**
     * 给用户/模型看的中文原因；合法返回 null。
     * （校验逻辑与 [isValidPackage] 完全同一份，只是多了一句可读的说明。）
     */
    fun validatePackage(pkg: String): String? =
        if (isValidPackage(pkg)) null
        else "包名格式不对（${preview(pkg)}）：需要形如 com.example.app 的包名"

    /** 给用户/模型看的中文原因；合法返回 null。 */
    fun validateComponent(component: String): String? =
        if (isValidComponent(component)) null
        else "组件格式不对（${preview(component)}）：需要形如 com.example.app/.MainActivity 的组件"

    /** 把非法输入压成一行、限长，避免把几百字的换行 payload 原样回显进日志/提示。 */
    private fun preview(value: String): String {
        if (value.isEmpty()) return "空"
        val oneLine = value.replace("\n", "\\n").replace("\r", "\\r")
        return if (oneLine.length <= 60) oneLine else oneLine.take(60) + "…"
    }
}