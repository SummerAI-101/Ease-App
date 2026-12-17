package com.healthdiary.app.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.healthdiary.app.ui.icons.EaseGlyph
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.theme.AccentGap
import com.healthdiary.app.ui.theme.CaffeineColor
import com.healthdiary.app.ui.theme.CarbColor
import com.healthdiary.app.ui.theme.WaterColor

/** 饮品类别。用户填的是自由文本，靠关键词判类，判不出就落到 [OTHER] */
enum class DrinkKind { WATER, COLA, COFFEE, TEA, JUICE, SODA, MILK, OTHER }

/**
 * 饮品 → 图标 + 固有色。
 *
 * **没有新增数据库列**：饮品的名字是用户随手填的自由文本（「可乐」「肥宅快乐水」都可能），
 * 所以按关键词判类、判不出就用通用杯。好处是**已有的槽位不用迁移**就自动获得图标，
 * 以后新增饮品也不用改表结构。
 *
 * 三处共用同一份（快捷记录卡 / 编辑信息 / 今日明细列表），保证同一个饮品在哪个页面
 * 都是同一个图标同一个颜色。
 */
object DrinkVisuals {

    /**
     * 关键词表，**顺序即优先级**。几个必须靠前的：
     * - `可乐/汽水` 要排在 `水` 前面，否则「汽水」会被 `水` 抢走
     * - `咖啡/拿铁` 要排在 `奶` 前面，否则「拿铁」会变成牛奶
     * - `苏打水/气泡水` 也要排在 `水` 前面
     */
    private val KEYWORDS: List<Pair<DrinkKind, List<String>>> = listOf(
        DrinkKind.COLA to listOf("可乐", "雪碧", "芬达", "汽水", "气泡饮料", "cola", "sprite", "fanta", "coke", "百事"),
        DrinkKind.COFFEE to listOf("咖啡", "美式", "拿铁", "摩卡", "卡布", "espresso", "latte", "coffee"),
        DrinkKind.JUICE to listOf("果汁", "橙汁", "苹果汁", "葡萄汁", "juice"),
        DrinkKind.TEA to listOf("茶", "tea", "东方树叶", "茉莉", "乌龙"),
        DrinkKind.SODA to listOf("苏打水", "气泡水", "苏打", "soda water", "sparkling"),
        DrinkKind.MILK to listOf("奶", "豆浆", "milk"),
        DrinkKind.WATER to listOf("水", "白开", "矿泉水", "water", "农夫山泉", "怡宝", "百岁山")
    )

    fun kindOf(name: String): DrinkKind {
        val n = name.trim().lowercase()
        if (n.isEmpty()) return DrinkKind.OTHER
        return KEYWORDS.firstOrNull { (_, keys) -> keys.any { n.contains(it) } }?.first
            ?: DrinkKind.OTHER
    }

    fun icon(name: String): EaseGlyph = iconOf(kindOf(name))

    fun iconOf(kind: DrinkKind): EaseGlyph = when (kind) {
        DrinkKind.WATER -> EaseIcons.WaterDrop
        DrinkKind.COLA -> EaseIcons.SodaBottle
        DrinkKind.COFFEE -> EaseIcons.LocalCafe
        DrinkKind.TEA -> EaseIcons.TeaCup
        DrinkKind.JUICE -> EaseIcons.JuiceGlass
        DrinkKind.SODA -> EaseIcons.SparklingGlass
        DrinkKind.MILK -> EaseIcons.MilkCarton
        DrinkKind.OTHER -> EaseIcons.Cup
    }

    /**
     * 饮品固有色。这些不是「主题语义色」而是**实物固有色**（可乐是褐的、茶是绿的），
     * 所以刻意不完全跟主题走——但都在中低饱和度上，不会把页面拽成彩虹。
     */
    fun colorOf(kind: DrinkKind): Color = when (kind) {
        DrinkKind.WATER -> WaterColor
        DrinkKind.COLA -> ColaBrown
        DrinkKind.COFFEE -> CaffeineColor
        DrinkKind.TEA -> TeaGreen
        DrinkKind.JUICE -> AccentGap
        DrinkKind.SODA -> CarbColor
        DrinkKind.MILK -> MilkTan
        DrinkKind.OTHER -> Color.Unspecified   // 交给调用方取 onSurfaceVariant
    }

    @Composable
    @ReadOnlyComposable
    fun color(name: String): Color =
        colorOf(kindOf(name)).takeIf { it != Color.Unspecified } ?: MaterialTheme.colorScheme.onSurfaceVariant
}

/** 可乐的深褐 */
private val ColaBrown = Color(0xFF6B4423)
private val TeaGreen = Color(0xFF6B9E5A)
private val MilkTan = Color(0xFFA1887F)
