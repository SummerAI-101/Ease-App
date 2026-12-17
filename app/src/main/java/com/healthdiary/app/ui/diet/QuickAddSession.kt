package com.healthdiary.app.ui.diet

import com.healthdiary.app.data.FoodUnit

/**
 * 本次进入「添加食物」页之后记下的一条。
 *
 * 存 id 而不是只存个数：连点两次加的是**两条记录**，增减和撤销都要按 id 落到
 * **具体那一条**上，光有计数是找不到它的。
 *
 * [grams] / [kcalPer100g] 一起存着，是为了让「已添加」面板能**离线算出**改份量之后
 * 的热量 —— 面板要实时更新合计，而每次点加减都去查一遍库既慢又会让数字跳一下。
 * 真正落库仍然由 `AddFoodViewModel.resizeAdded` 按比例写回。
 *
 * [unit] 为 null = 这个食物没有单位，按克数走（步长 50g）。
 */
internal data class SessionAdd(
    val id: Long,
    val name: String,
    val grams: Float,
    /** 每 100g 的热量。改克数时按它重算，不必回表 */
    val kcalPer100g: Float,
    val unit: FoodUnit? = null,
    val gramsPerServing: Float = 0f,
    val mealType: String = "",
    val imagePath: String? = null,
    val category: String? = null
) {
    val kcal: Float get() = kcalPer100g * grams / 100f

    /** 有单位就是几份；没单位就是克数本身（面板上「数量」那一格显示的就是它） */
    val count: Float get() = if (unit != null && gramsPerServing > 0f) grams / gramsPerServing else grams

    /** 面板里 +/− 一次动多少：单位跟着 `FoodUnit.step`，没单位是 50g */
    val step: Float get() = unit?.step ?: 50f
}

/**
 * 「这一轮加了什么」的账本。**纯函数**，不碰 Compose 也不碰数据库。
 *
 * ## 为什么要单独拎出来
 *
 * 这几条规则全是需求里明确写死的，而且错了都不报错、只在真机上看得出来：
 *
 * 1. 连点两次 → 圆圈里显示 **2**（不是「已添加」）；
 * 2. 撤销 → 只回退**最后加的那一条**，不是整行清零；
 * 3. 撤到底（这一行一条都不剩）→ 从表里**整个摘掉**，否则结算栏的项数会永远多算一行；
 * 4. 改份量只动那一条，其余各行不受影响。
 *
 * 混在 Composable 里就只能靠人肉点，所以拆成可以单测的形状。
 *
 * ⚠️ key 是 `FoodHit.key`（`room:<id>` / `lib:<名字>`）——
 * **同名的食物在 Room 和营养库里是两个 key**，合并列表只显示其中一条，
 * 但账本按 key 记，不会串。
 */
internal object QuickAddSession {

    /** 记一笔。同一个 key 累加，不覆盖 */
    fun add(
        current: Map<String, List<SessionAdd>>,
        key: String,
        add: SessionAdd
    ): Map<String, List<SessionAdd>> =
        current + (key to (current[key].orEmpty() + add))

    /**
     * 撤销一笔。**只认 id**，不认「最后一个」——
     * 界面上点的是那一条提示上的「撤销」，而提示可能已经不是最新的那条了。
     *
     * 撤到一条不剩就把这个 key 整个摘掉（规则 3）；id 对不上则原样返回。
     */
    fun undo(
        current: Map<String, List<SessionAdd>>,
        key: String,
        id: Long
    ): Map<String, List<SessionAdd>> {
        val rest = current[key].orEmpty().filterNot { it.id == id }
        return if (rest.isEmpty()) current - key else current + (key to rest)
    }

    /**
     * 改某一条的克数。**克数 <= 0 等同删除**（需求：「减到 0 等同于删除」）——
     * 这里返回的就是删除后的表，调用方不用自己再判一次，
     * 免得出现「界面以为删了、表里还留着一条 0g」这种对不上的状态。
     */
    fun resize(
        current: Map<String, List<SessionAdd>>,
        key: String,
        id: Long,
        newGrams: Float
    ): Map<String, List<SessionAdd>> {
        if (newGrams <= 0f) return undo(current, key, id)
        val list = current[key] ?: return current
        val updated = list.map { if (it.id == id) it.copy(grams = newGrams) else it }
        return current + (key to updated)
    }

    /** 这一行加了几份 —— 圆圈里的数字 */
    fun countOf(current: Map<String, List<SessionAdd>>, key: String): Int =
        current[key].orEmpty().size

    /** 结算栏的「已添加 N 项」 */
    fun totalCount(current: Map<String, List<SessionAdd>>): Int =
        current.values.sumOf { it.size }

    /** 结算栏与「合计」的总热量 */
    fun totalKcal(current: Map<String, List<SessionAdd>>): Float =
        current.values.flatten().sumOf { it.kcal.toDouble() }.toFloat()
}
