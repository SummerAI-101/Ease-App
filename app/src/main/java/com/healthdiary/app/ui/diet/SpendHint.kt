package com.healthdiary.app.ui.diet

/** 超过这个热量才算「高卡」。300 kcal 大致是一顿正餐的下限 */
const val HIGH_KCAL_THRESHOLD = 300f

/**
 * 值不值得给用户补一行「这顿花费 ¥XX，摄入 XXX kcal」。
 *
 * ## 为什么是**两个条件同时满足**
 *
 * 只有热量高（一份 300 kcal 的沙拉）或只有花费高（一杯 45 元的手冲）时，
 * 单独看都不算「亏」。真正值得提醒的是**又贵又高卡**那一类——
 * 用户的懊悔通常也正来自这种组合。只满足一个就弹，会很快变成噪音。
 *
 * ## 为什么不做拦截
 *
 * 这一行**只是信息呈现**：不加确认、不改默认、不阻止提交。
 * 需求原文写的是「帮助用户同时看到金钱和热量两个维度的成本」——
 * 看到了还决定要吃，那是用户的自由。
 *
 * 抽成纯函数是为了能直接单测：这类「看起来显然」的多条件判断，
 * 边界（null / 0 / 恰好等于阈值）最容易写错。
 */
fun shouldShowSpendHint(
    price: Double?,
    kcal: Float,
    averagePrice: Double?
): Boolean {
    // 没填价格就不提花钱的事
    if (price == null || price <= 0.0) return false
    if (kcal <= HIGH_KCAL_THRESHOLD) return false
    // 没有可比基准（一笔记录都没有）时闭嘴。用 0 当基准会让**每一笔**都"超均价"
    if (averagePrice == null || averagePrice <= 0.0) return false
    return price > averagePrice
}
