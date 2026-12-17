package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.ui.graphics.Color
import com.healthdiary.app.ui.icons.EaseGlyph
import com.healthdiary.app.ui.theme.FoodCatBean
import com.healthdiary.app.ui.theme.FoodCatCanteen
import com.healthdiary.app.ui.theme.FoodCatDrink
import com.healthdiary.app.ui.theme.FoodCatFruit
import com.healthdiary.app.ui.theme.FoodCatNut
import com.healthdiary.app.ui.theme.FoodCatOther
import com.healthdiary.app.ui.theme.FoodCatProtein
import com.healthdiary.app.ui.theme.FoodCatSeasoning
import com.healthdiary.app.ui.theme.FoodCatSnack
import com.healthdiary.app.ui.theme.FoodCatStaple
import com.healthdiary.app.ui.theme.FoodCatVeggie
import com.healthdiary.app.util.FoodCategory

/**
 * 食物分类 → 图标 / 底色的**唯一出处**。
 *
 * 之前只有 `WeightLossPlanScreen.foodIcon()` 一份按名字猜图标的实现，搜索页要用就得再抄一份，
 * 抄歪了不会报错、只会两页显示不同的图标。凡是「按 FoodCategory 取视觉」的地方都从这里走。
 *
 * 用法配 [IconBadge]：`IconBadge(icon, color, size = 38.dp, corner = 19.dp)`——
 * `corner = size / 2` 就是正圆，不需要再给 IconBadge 加参数。
 */
object FoodCategoryVisuals {

    /** 认不出的分类（含用户自定义字符串）落到「其他」那一套 */
    fun icon(category: String): EaseGlyph = when (category) {
        FoodCategory.CANTEEN -> EaseIcons.TakeoutDining
        "主食" -> EaseIcons.RiceBowl
        "肉蛋奶" -> EaseIcons.Egg
        "蔬菜" -> EaseIcons.Eco
        "水果" -> EaseIcons.EmojiNature
        "豆制品" -> EaseIcons.Grain
        "饮品" -> EaseIcons.LocalDrink
        "零食" -> EaseIcons.Cookie
        // Material 图标库里没有像样的「坚果」，和零食共用一个就好——
        // 硬凑一个相近的（Grain 是麦穗、Eco 是叶子）反而会让人以为是别的分类
        "坚果" -> EaseIcons.Cookie
        "调味" -> EaseIcons.Blender
        else -> EaseIcons.Restaurant
    }

    /** 底色一律按 `copy(alpha = 0.14f)` 铺在图标底上，见 Color.kt 里的说明 */
    fun color(category: String): Color = when (category) {
        FoodCategory.CANTEEN -> FoodCatCanteen
        "主食" -> FoodCatStaple
        "肉蛋奶" -> FoodCatProtein
        "蔬菜" -> FoodCatVeggie
        "水果" -> FoodCatFruit
        "豆制品" -> FoodCatBean
        "饮品" -> FoodCatDrink
        "零食" -> FoodCatSnack
        "坚果" -> FoodCatNut
        "调味" -> FoodCatSeasoning
        else -> FoodCatOther
    }
}
