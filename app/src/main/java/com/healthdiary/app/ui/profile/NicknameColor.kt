package com.healthdiary.app.ui.profile

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.healthdiary.app.ui.badges.BadgeCatalog
import kotlin.math.roundToInt

/**
 * 昵称颜色：攒够徽章才解锁的「称号感」。
 *
 * 沿用原来 23 枚徽章时的解锁比例：金色 5/23、红色 12/23，鎏金需要集齐。
 */
enum class NicknameColor(
    val id: String,
    val label: String,
    private val requiredFraction: Double,
    private val colors: List<Color>
) {
    /** 默认：不改颜色。永远可选——「不变」也是一个正经选项 */
    DEFAULT("", "不变", 0.0, emptyList()),
    GOLD("gold", "金色", 5.0 / 23, listOf(Color(0xFFD4A017), Color(0xFFF0C24B))),
    RED("red", "红色", 12.0 / 23, listOf(Color(0xFFC62828), Color(0xFFE85D4A))),
    /** 全部解锁：红 → 金渐变 */
    GRADIENT(
        "gradient", "鎏金", 1.0,
        listOf(Color(0xFFC62828), Color(0xFFD4A017), Color(0xFFF0C24B))
    );

    val requiredBadges: Int get() = (BadgeCatalog.all.size * requiredFraction).roundToInt()

    /** 单色直接取第一个；渐变交给 [brush] */
    val color: Color get() = colors.firstOrNull() ?: Color.Unspecified

    /** 用 Brush 而不是 Color 上色：渐变和纯色同一套代码，调用处不用分支 */
    val brush: Brush? get() = if (colors.isEmpty()) null else Brush.linearGradient(colors)

    companion object {
        fun fromId(id: String): NicknameColor =
            entries.firstOrNull { it.id == id } ?: DEFAULT

        /** 当前已解锁数量下，哪些颜色可选 */
        fun available(unlockedBadges: Int): List<NicknameColor> =
            entries.filter { unlockedBadges >= it.requiredBadges }
    }
}
