package com.healthdiary.app.ui.diet

import com.healthdiary.app.util.FoodCategory

/**
 * 剩余额度低于目标的这个比例时，默认列表改成低卡优先。
 *
 * 取 20%：再高会在一天大半时间里都在重排（用户会觉得"我常吃的怎么不见了"），
 * 再低就只剩晚上最后一口时才生效，等于没有。
 */
const val LOW_REMAINING_RATIO = 0.2f

/**
 * 剩余可摄入额度是不是已经不多了。
 *
 * 目标 ≤ 0（没填档案 / 没算过目标）时一律返回 false——**没有目标就不该瞎猜**，
 * 这时候按常规列表展示，不做任何引导。
 */
fun isLowRemaining(remainingKcal: Float, targetKcal: Float): Boolean =
    targetKcal > 0f && remainingKcal < targetKcal * LOW_REMAINING_RATIO

/**
 * 要不要把默认列表重排成低卡优先。
 *
 * ## ⚠️ 只影响「用户还没主动搜」的那一屏
 *
 * 三个条件同时成立才重排：
 * 1. **搜索框是空的** —— 用户一旦输入了关键词，就是对某样东西有明确意图，
 *    这时候按热量重排、甚至把高卡的藏到后面，都是在跟用户较劲。
 *    需求原文写得很清楚：「尊重用户的主动选择」。
 * 2. **没选具体分类** —— 选了分类说明他已经把范围收窄好了，再动顺序是多余干预。
 * 3. **剩余额度不多**
 *
 * 这里刻意做成**纯函数**（不碰 Android、不碰 Compose），才能直接单测——
 * 排序这种"看起来显然"的逻辑最容易在边界上出错。
 */
fun shouldPreferLowCalorie(
    query: String,
    category: String,
    remainingKcal: Float,
    targetKcal: Float
): Boolean = query.isBlank() &&
    category == FoodCategory.ALL &&
    isLowRemaining(remainingKcal, targetKcal)
