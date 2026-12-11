package com.kxin.classtable.domain

/**
 * 全应用共享的默认值。
 */
object Defaults {
    /** 默认强调色「梅」；渲染用 ARGB 从同一值派生。 */
    const val ACCENT_HEX = "#C56473"
    val accentArgb: Long = ACCENT_HEX.removePrefix("#").toLong(16) or 0xFF000000L

    /** 设置页与助手共用的和色选项，不依赖任何 UI 框架。 */
    val accentOptions: List<Pair<String, String>> = listOf(
        "梅" to ACCENT_HEX,
        "縹" to "#3D6896",
        "若竹" to "#5E9F7E",
        "朽葉" to "#A87A3D",
        "蘇芳" to "#A64953",
        "空色" to "#6A96C7",
    )
}
