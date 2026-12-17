package com.healthdiary.app.util

import com.healthdiary.app.util.recommend.FoodRules
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * 四餐制的一餐。
 *
 * 为什么是**四餐**而不是「三餐 + 加餐」：三餐制下「加餐」是个模糊口袋，
 * 用户不知道它算哪一顿、该吃多少，晚上饿了要么硬扛到第二天，要么随手吃点什么、
 * 直接破坏当天的热量账。把「睡前加餐」提升成一等公民之后，
 * 它是**计划内**的一餐（有额度、有推荐、有勾选），而不是破例。
 *
 * [ratio] 是全天热量占比。四者相加 = 1，但 [BEDTIME] 实际取值会被
 * [MealPlan.BEDTIME_MIN_KCAL]..[MealPlan.BEDTIME_MAX_KCAL] 夹住——
 * 目标摄入很低时 10% 不够 150 kcal，很高时又用不着 250 kcal 以上，
 * 差额由另外三餐按比例分摊（见 [MealPlan.slots]）。
 */
enum class MealSlot(
    val id: String,
    val label: String,
    /** 默认建议时间。用户可在「调整时间」里改，改完记进偏好 */
    val defaultTime: String,
    val ratio: Float
) {
    BREAKFAST("breakfast", "早餐", "07:30", 0.25f),
    LUNCH("lunch", "午餐", "12:00", 0.35f),
    DINNER("dinner", "晚餐", "18:30", 0.30f),
    BEDTIME("bedtime", "加餐", "21:30", 0.10f);

    companion object {
        fun of(id: String?): MealSlot? = entries.firstOrNull { it.id == id }

        // ⚠️ 这里原有一个 `ofMealType(mealType)`（饮食模块的 breakfast/lunch/dinner/snack
        // → 四餐），唯一的调用者是「今日行程」里把饮食记录算成「这一餐已吃」。
        // 四餐不再进今日行程之后它就没人用了，一并删掉——留着的话，
        // 下一个人会以为行程还在按餐次推导完成状态。
    }
}

/** 一餐的建议：几点吃、吃多少、吃什么（都是食堂/外卖/超市买得到的） */
data class MealSlotPlan(
    val slot: MealSlot,
    val time: String,
    val kcal: Int,
    val suggestion: String,
    val dishName: String? = null
) {
    val label: String get() = slot.label
}

/**
 * 四餐制 + 时间安排的纯逻辑。不碰 Room / DataStore / Android，可单测。
 *
 * **所有推荐的食物都是「食堂 / 外卖 / 超市 / 便利店能直接买到的成品或简单组合」**——
 * 不出现「买生鸡胸自己腌」「需要烤箱」这类要求。用户要的是今天中午点什么，
 * 不是一份需要备菜的菜谱。
 */
object MealPlan {

    /** 时间偏好里「运动」那一项的键。它和四餐同源同存，但不是一个 [MealSlot] */
    const val KEY_EXERCISE = "exercise"

    /** 运动默认时间。**刻意晚于晚餐**：饭后立刻练既不舒服也不合常识 */
    const val DEFAULT_EXERCISE_TIME = "19:30"

    /** 睡前加餐的额度区间。低于 150 顶不住饿，高于 250 就不叫加餐了 */
    const val BEDTIME_MIN_KCAL = 150
    const val BEDTIME_MAX_KCAL = 250

    /**
     * 每个「餐次 × 档位」备了几套等价文案。
     *
     * 「换一组」要连着点很多次，只有一套文案的话点完菜单看着没变，
     * 用户会以为按钮坏了（`WeightLossPlanScreen` 里早就有过这个担心）。
     * 想加变体只需往下面几张表里追加，别的地方不用动——但**新文案必须同时改 `MealPlanTest`
     * 那组「买得到」的断言能覆盖到的范围**，它会把每一套都过一遍。
     */
    const val VARIANT_COUNT = 3

    /** 全部可调时间的默认值（4 餐 + 运动） */
    val defaults: Map<String, String> =
        MealSlot.entries.associate { it.id to it.defaultTime } + (KEY_EXERCISE to DEFAULT_EXERCISE_TIME)

    private val TIME_RE = Regex("""^([01]\d|2[0-3]):[0-5]\d$""")

    /** 合法的 HH:mm。**不合法一律当没设**，而不是存下去等 UI 显示出一个「25:70」 */
    fun isValidTime(s: String): Boolean = TIME_RE.matches(s.trim())

    /**
     * 手动输入时间时的过滤：仅保留数字与冒号，最多 5 位；
     * 纯 4 位数字自动补冒号（`0730` → `07:30`）。
     *
     * 从 `SleepScreen` 的 private 副本搬过来——两个页面各有一份的话，
     * 迟早出现「睡眠页能打 0730、计划页不行」这种没人说得清的不一致。
     */
    fun maskTimeInput(input: String): String {
        val raw = input.filter { it.isDigit() || it == ':' }.take(5)
        val digits = raw.filter { it.isDigit() }
        return if (digits.length == 4 && !raw.contains(':')) {
            "${digits.take(2)}:${digits.takeLast(2)}"
        } else {
            raw
        }
    }

    fun timeOf(times: Map<String, String>, slot: MealSlot): String = timeOf(times, slot.id)

    /** 取时间偏好；缺项/坏值回落到默认值，界面上永远不会出现空白时间 */
    fun timeOf(times: Map<String, String>, key: String): String =
        times[key]?.trim()?.takeIf { isValidTime(it) } ?: defaults[key] ?: ""

    // ---- 时间偏好的持久化 ----

    /**
     * 解析时间偏好 JSON。**坏值逐项丢弃**（退回默认），不是整份作废——
     * 一项格式不对就抹掉用户其余四项的调整，那是更大的损失。
     */
    fun parseTimes(json: String): Map<String, String> = try {
        if (json.isBlank()) emptyMap() else {
            val o = JSONObject(json)
            defaults.keys.mapNotNull { k ->
                val v = o.optString(k, "")
                if (isValidTime(v)) k to v.trim() else null
            }.toMap()
        }
    } catch (_: Exception) {
        emptyMap()
    }

    fun encodeTimes(times: Map<String, String>): String {
        val o = JSONObject()
        defaults.keys.forEach { k ->
            val v = times[k]?.trim()
            if (v != null && isValidTime(v)) o.put(k, v)
        }
        return o.toString()
    }

    // ---- 四餐结构 ----

    /**
     * 按目标摄入切出四餐：时间 + 该餐热量 + 买得到的组合。
     *
     * 睡前加餐先按 10% 算、再夹到 [BEDTIME_MIN_KCAL]..[BEDTIME_MAX_KCAL]，
     * **差额由三餐按各自比例分摊**（而不是从某一餐里扣）——
     * 目标 1400 时睡前加餐是 150 而不是 140，多出来的 10 kcal 摊到三餐里谁也看不出来，
     * 但「睡前加餐不能低于 150」这条守住了。
     *
     * [variant] 只影响文案取第几套（见 [suggestionFor]），不影响热量分配。
     */
    fun slots(
        targetKcal: Float,
        times: Map<String, String> = emptyMap(),
        variant: Int = 0
    ): List<MealSlotPlan> {
        if (targetKcal <= 0f) return emptyList()
        val bedtime = (targetKcal * MealSlot.BEDTIME.ratio).roundToInt()
            .coerceIn(BEDTIME_MIN_KCAL, BEDTIME_MAX_KCAL)
        val rest = (targetKcal - bedtime).coerceAtLeast(0f)
        val restRatio = MealSlot.entries
            .filter { it != MealSlot.BEDTIME }
            .sumOf { it.ratio.toDouble() }
            .toFloat()
        return MealSlot.entries.map { slot ->
            val kcal = if (slot == MealSlot.BEDTIME) bedtime
            else (rest * (slot.ratio / restRatio)).roundToInt()
            MealSlotPlan(
                slot = slot,
                time = timeOf(times, slot),
                kcal = kcal,
                suggestion = suggestionFor(slot, kcal, variant)
            )
        }
    }

    /** 全天分配说明（一句话，用于「饮食结构建议」底部） */
    fun breakdownNote(targetKcal: Float): String {
        val bedtime = (targetKcal * MealSlot.BEDTIME.ratio).roundToInt()
            .coerceIn(BEDTIME_MIN_KCAL, BEDTIME_MAX_KCAL)
        return "建议全天约 ${Format.kcal(targetKcal)} kcal：早餐 25% · 午餐 35% · 晚餐 30% · " +
            "加餐约 $bedtime kcal，已计入全天额度。"
    }

    /**
     * 某一餐的建议。**分三档**（小/中/大份），让「调整计划」改完缺口后建议跟着变；
     * 每一项都是食堂、外卖或超市/便利店能直接买到的东西。
     *
     * [variant] 决定取这一档的第几套文案（超出范围按模数绕回，负数也安全）。
     * **变体 0 是规范文案**：首次生成、以及任何拿不到变体的地方都用它。
     *
     * ⚠️ 早/午/晚的每一套都必须是**完整套餐**（主食 + 蛋白质，午/晚再加蔬菜），
     * 不能退回成单个食材——用户正是因为默认推荐里出现了"面条（煮）""鸡蛋"
     * 这种孤立食材才报的这个 bug。睡前加餐是零食，不受这条约束。
     */
    fun suggestionFor(slot: MealSlot, kcal: Int, variant: Int = 0): String {
        // 睡前加餐恒在 150-250 区间、不分档，且文案里要嵌实际额度，所以单独走一套
        if (slot == MealSlot.BEDTIME) return bedtimeFor(kcal, variant)
        val list = variantsOf(slot, tier(kcal))
        return list[Math.floorMod(variant, list.size)]
    }

    /** 早/午/晚的文案表：外层是档位（0/1/2），内层是 [VARIANT_COUNT] 套等价搭配 */
    private fun variantsOf(slot: MealSlot, tier: Int): List<String> = when (slot) {
        MealSlot.BREAKFAST -> BREAKFAST_VARIANTS[tier]
        MealSlot.LUNCH -> LUNCH_VARIANTS[tier]
        MealSlot.DINNER -> DINNER_VARIANTS[tier]
        MealSlot.BEDTIME -> error("睡前加餐走 bedtimeFor")
    }

    private val BREAKFAST_VARIANTS: List<List<String>> = listOf(
        listOf(
            "便利店：全麦面包 1 片 + 无糖豆浆 1 杯 + 水煮蛋 1 个",
            "便利店/食堂：菜包子 1 个 + 无糖豆浆 1 杯 + 茶叶蛋 1 个",
            "便利店：即食燕麦片 1 小袋（热水冲开）+ 牛奶 1 盒 + 香蕉 1 根"
        ),
        listOf(
            "便利店/食堂：全麦三明治 1 个（或包子 2 个）+ 牛奶或无糖豆浆 1 盒 + 水煮蛋 1 个",
            "食堂：小米粥 1 碗 + 全麦馒头 1 个 + 鸡蛋 1 个 + 凉拌黄瓜 1 份",
            "便利店/食堂：全麦三明治 1 个 + 无糖酸奶 1 杯 + 水煮蛋 1 个 + 小番茄 1 盒"
        ),
        listOf(
            "食堂/便利店：粥 1 碗 + 包子 2 个 + 鸡蛋 2 个 + 牛奶 1 盒",
            "食堂：豆浆 1 碗 + 煎饼果子 1 个 + 鸡蛋 2 个 + 凉拌小菜 1 份",
            "食堂/便利店：牛奶燕麦 1 碗 + 全麦面包 2 片 + 水煮蛋 2 个 + 香蕉 1 根"
        )
    )

    private val LUNCH_VARIANTS: List<List<String>> = listOf(
        listOf(
            "食堂小份或轻食外卖：米饭 1 小碗 + 鸡胸/瘦肉 1 掌 + 绿叶菜 1 份",
            "轻食外卖：鸡胸蔬菜沙拉 1 份（酱汁另放）+ 全麦面包 1 片 + 无糖酸奶 1 杯",
            "食堂小份：米饭半碗 + 番茄炒蛋 1 份 + 清炒时蔬 1 份"
        ),
        listOf(
            "食堂两荤一素或外卖盖饭：米饭 1 碗 + 鸡胸/瘦牛肉 1 掌 + 蔬菜 1 份，少油少芡",
            "食堂标准餐或外卖盖饭：米饭 1 碗 + 番茄炒蛋 1 份 + 清炒时蔬 1 份 + 紫菜蛋花汤 1 碗",
            "外卖：照烧鸡腿饭 1 份（去皮）+ 白灼菜心 1 份，酱汁少放"
        ),
        listOf(
            "食堂标准餐或外卖盖饭：米饭 1 大碗 + 鸡胸/瘦牛肉 1 大份 + 蔬菜 1 份，配无糖饮品",
            "食堂两荤一素：米饭 1 大碗 + 红烧牛肉 1 份 + 清蒸鱼 1 份 + 炒青菜 1 份",
            "外卖盖饭：米饭 1 大碗 + 鸡腿 2 个（去皮）+ 时蔬 1 大份 + 无糖豆浆 1 杯"
        )
    )

    private val DINNER_VARIANTS: List<List<String>> = listOf(
        listOf(
            "食堂/外卖：米饭半碗（或红薯 1 个）+ 鱼虾/豆腐 1 份 + 蔬菜 1 份",
            "食堂/外卖：杂粮饭半碗 + 清蒸鱼 1 份 + 白灼西兰花 1 份",
            "便利店：关东煮——豆腐 2 块 + 海带结 2 串 + 白萝卜 1 块 + 玉米 1 段，配无糖酸奶 1 杯"
        ),
        listOf(
            "食堂/外卖：米饭 1 小碗 + 鱼虾或豆腐 1 份 + 蔬菜 1 份，汤菜优先",
            "食堂/外卖：米饭 1 碗 + 番茄牛腩 1 份 + 清炒时蔬 1 份 + 紫菜汤 1 碗",
            "食堂/外卖：杂粮饭 1 碗 + 香煎鸡胸 1 份 + 凉拌木耳 1 份"
        ),
        listOf(
            "食堂/外卖：米饭 1 碗 + 鱼虾/鸡腿（去皮）1 大份 + 蔬菜 1 份",
            "食堂/外卖：米饭 1 大碗 + 清蒸鲈鱼 1 条 + 炒青菜 1 份 + 番茄蛋汤 1 碗",
            "外卖：糙米饭 1 大碗 + 卤牛肉 1 份 + 蒜蓉西兰花 1 份"
        )
    )

    /**
     * 睡前加餐：三样都能直接买到，重点是**高蛋白、低热量、拆开可选**。
     *
     * 三套的正文必须**都**含酸奶/水煮蛋/坚果（`MealPlanTest` 盯着这三样），
     * 差别放在末尾那句怎么挑——那才是「换一组」该换的信息量。
     */
    private fun bedtimeFor(kcal: Int, variant: Int): String {
        val picks = "无糖酸奶 1 杯（约 100 kcal）/ 水煮蛋 1 个（约 70 kcal）/ 原味坚果 1 小把 10g（约 60 kcal）"
        val tails = listOf(
            "——挑 1-2 样，合计控制在 $kcal kcal 以内。",
            "——不太饿就只吃水煮蛋，合计压在 $kcal kcal 以内。",
            "——从三样里挑最想吃的 1-2 样，别超过 $kcal kcal。"
        )
        return picks + tails[Math.floorMod(variant, tails.size)]
    }

    /** 份量档次：<450 小份 / 450-800 中份 / >800 大份 */
    private fun tier(kcal: Int): Int = when {
        kcal < 450 -> 0
        kcal > 800 -> 2
        else -> 1
    }

    // ---- 食物 → 餐次 ----

    /**
     * 早餐专属词。**刻意收得很窄**：只在信号足够强时才下判断，
     * 判断不了就交给 [assignSlots] 按顺序铺开，而不是硬猜一个错的位置。
     */
    private val BREAKFAST_WORDS = listOf(
        "粥", "燕麦", "麦片", "面包", "吐司", "包子", "馒头", "豆浆",
        "三明治", "煎饼", "油条", "小笼", "肠粉", "玉米", "鸡蛋灌饼"
    )

    /**
     * 单看名字/分类猜它更适合哪一餐。返回 null = 猜不出来。
     *
     * 只认早餐词：午/晚两餐的边界本来就模糊（同一份盖饭中午晚上都能吃），
     * 硬分反而会出现「这份饭被排到晚餐、但用户中午就想吃」的别扭。
     */
    fun slotFor(name: String, category: String): MealSlot? {
        val n = name.trim()
        if (n.isEmpty()) return null
        if (BREAKFAST_WORDS.any { n.contains(it) }) return MealSlot.BREAKFAST
        return null
    }

    /**
     * 给没标餐次的食物铺上餐次：先按名字猜（[slotFor]），猜不出来的按
     * **午餐 → 晚餐 → 早餐** 循环铺。
     *
     * 起点是午餐而不是早餐：一顿正经的饭更可能出现在午/晚，早餐通常有自己固定的搭配。
     * 铺不满四餐是正常的——没铺到的那一餐由 [suggestionFor] 给出参考搭配。
     */
    fun assignSlots(foods: List<PlanItem>): List<String> {
        val cycle = listOf(MealSlot.LUNCH, MealSlot.DINNER, MealSlot.BREAKFAST)
        var i = 0
        return foods.map { f ->
            if (f.mealId.isNotBlank()) f.mealId
            else (slotFor(f.name, f.category) ?: cycle[i++ % cycle.size]).id
        }
    }

    /**
     * [assignSlots] 只用到这三样。抽成接口是为了不让 `util` 反向依赖 `ui.plan`——
     * `ui.plan` 的 `PlanFood` 直接实现它即可。
     */
    interface PlanItem {
        val name: String
        val category: String
        val mealId: String
    }

    // ---- 今日安排的编解码 ----

    /**
     * 落库形态的一条可吃食物。
     *
     * 编解码放在这里而不是 ViewModel：`DailyAssessmentScreen` 也要按餐次拆同一条记录，
     * 两处各写一份解析迟早漂移，而解析漂移**不会有任何编译错误提醒**，只会让两页显示不一样。
     */
    data class StoredFood(
        override val name: String,
        val grams: Int,
        override val category: String,
        val done: Boolean,
        /** 四餐槽位 id；空 = 没定过，由 [assignSlots] 现场铺 */
        override val mealId: String = ""
    ) : PlanItem

    /** 当前格式：`name|grams|category|done|mealId` */
    fun encodeFood(f: StoredFood): String =
        "${f.name}|${f.grams}|${f.category}|${if (f.done) 1 else 0}|${f.mealId}"

    /**
     * 反序列化可吃清单。**四代格式都要能读**，不能因为格式变了就把用户当天已经存好的安排丢掉：
     * - `"鸡胸肉 ~120g"`（最老的裸串）→ 正则抠克数 + 关键词表推分类
     * - `name|grams|category`（三段）→ 勾选 false、餐次待定
     * - `name|grams|category|done`（四段）→ 读第 4 段
     * - `name|grams|category|done|mealId`（五段，当前）→ 读第 5 段
     */
    fun decodeFood(s: String): StoredFood {
        val parts = s.split('|')
        if (parts.size >= 3) {
            val name = parts[0].trim().ifBlank { s.trim() }
            return StoredFood(
                name = name,
                grams = parts[1].toIntOrNull() ?: 120,
                category = parts[2].ifBlank { FoodRules.inferCategory(name) },
                done = parts.getOrNull(3) == "1",
                mealId = parts.getOrNull(4).orEmpty().trim().takeIf { MealSlot.of(it) != null }.orEmpty()
            )
        }
        val m = Regex("""^(.*?)\s*~\s*(\d+)\s*g?$""").find(s.trim())
        val name = m?.groupValues?.get(1)?.trim().orEmpty().ifBlank { s.trim() }
        val grams = m?.groupValues?.get(2)?.toIntOrNull() ?: 120
        return StoredFood(name, grams, FoodRules.inferCategory(name), false)
    }
}
