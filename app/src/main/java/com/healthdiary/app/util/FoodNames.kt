package com.healthdiary.app.util

/**
 * 饮食记录名字的**显示**规整。只改显示，不改数据 —— 库里存的仍是用户/识别当时写下的原名，
 * 编辑、改克数、导出 CSV 走的都还是同一条记录。
 *
 * ## 它解决的是什么
 *
 * 「一键并入套餐」（`ScanFoodScreen.oneKeyMerge`）会把一整餐并成**一条**记录，名字写成
 * 「米饭 + 青菜 等3项」（≤3 项时是「米饭 + 青菜 + 汤套餐」）。这个名字在任何一行里都会
 * 被省略号截成「米饭 + ···」——**读不出到底吃了几样**。用户点名的就是这一条。
 *
 * 折回人读得懂的形式：**首项 + 等 N 样**。
 *
 * ⚠️ 单一食材的记录（绝大多数）原样返回，不受影响。
 */
fun shortFoodName(name: String): String {
    val trimmed = name.trim()

    // 「A + B 等4项」/「A + B 等 4 样」——数量写在名字里，直接用
    Regex("^(.+?)\\s*\\+.*?等\\s*(\\d+)\\s*[项样]\\s*$").find(trimmed)?.let { m ->
        return "${m.groupValues[1].trim()}等 ${m.groupValues[2]} 样"
    }

    // 「A + B + C套餐」——没有显式数量，按「 + 」的段数自己数
    if (trimmed.endsWith("套餐") && trimmed.contains(" + ")) {
        val parts = trimmed.removeSuffix("套餐").split(" + ").filter { it.isNotBlank() }
        if (parts.size >= 2) return "${parts.first()}等 ${parts.size} 样"
    }

    return trimmed
}
