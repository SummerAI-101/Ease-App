package com.healthdiary.app.util.recommend

import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.DailyAdvice
import com.healthdiary.app.util.PlanItemDraft
import kotlin.math.ceil

/**
 * 运动目标强度档位（`SettingsStore.planExerciseLevel`）对应的倍率。
 *
 * 本来是 `WeightLossPlanViewModel` 里的顶层函数，挪到这里是因为**推荐引擎也要用它**——
 * 留在 UI 包里会让 `util` 反过来依赖 `ui`。挪的时候只改了包名，调用点靠 import 保持不变
 * （原样式是 `exerciseLevelFactor(level)`，现在是同名顶层函数）。
 */
fun exerciseLevelFactor(level: Int): Float = when (level) {
    1 -> 0.8f       // 低
    3 -> 1.3f       // 高
    else -> 1f      // 中（默认）
}

/**
 * 「运动条件」→ 具体运动项目与时长。
 *
 * ⚠️ **和 [DailyAdvice.exerciseRecommendation] 是并行保留的两条路，刻意不合并**：
 * - `DailyAdvice` 那条服务计划页顶部的运动目标卡：按体重分档、**不看用户偏好**，
 *   它的文件头写明了自己「纯参考建议、不参与任何计算逻辑」；
 * - 这条服务「今日可练」：**看用户偏好**。
 *
 * 合并会让 `DailyAdvice` 反过来依赖 `RecommendPrefs`，破坏它前面的定位。
 * 所以这里的体重分档**通过调用 `DailyAdvice` 复用**，不再抄一份——
 * 抄一份的话两张分档表迟早漂移，而且不会有任何编译错误提醒。
 */
object ExerciseMatcher {

    /**
     * 「运动条件」标签 → 内置运动模板名。
     *
     * ⚠️ 两边名字并不一一对应，这是必须维护这张表的原因：
     * 用户看到的是「骑车 / 爬楼 / 健身房」，而 `SeedData.exercises` 里叫
     * 「骑行 / 爬楼梯」，且**根本没有「健身房」这个模板**（得展开成力量训练等几项）。
     *
     * 这张表**双向使用**：正向做推荐，反向做旧数据迁移与设置页的勾选回显。
     */
    val TYPE_TO_TEMPLATES: Map<String, List<String>> = mapOf(
        "快走" to listOf("快走", "散步"),
        "跑步" to listOf("跑步", "慢跑"),
        "骑车" to listOf("骑行"),
        "爬楼" to listOf("爬楼梯"),
        "健身房" to listOf("力量训练", "健身操", "跑步", "骑行"),
        "游泳" to listOf("游泳"),
        // 「其他」自己没有模板，完全由用户自定义的运动承接
        "其他" to emptyList()
    )

    /** 反向：某个模板名归属于哪个「运动条件」标签（回显用）。查不到返回 null */
    fun typeForTemplate(templateName: String): String? =
        TYPE_TO_TEMPLATES.entries.firstOrNull { (_, names) -> templateName in names }?.key

    /**
     * 展开用户选的运动条件 + 自定义运动 → 可直接用于计算的 `(名称, MET)` 列表。
     *
     * @param templates 内置运动模板（名称 → MET），由调用方从 `exercise_template` 表读出
     */
    fun expand(
        exerciseTypes: List<String>,
        customExercises: List<String>,
        templates: Map<String, Float>
    ): List<Pair<String, Float>> {
        val out = LinkedHashMap<String, Float>()

        // 自定义项排前面：用户亲手写的，优先让他看见
        customExercises.map { it.trim() }.filter { it.isNotEmpty() }.forEach { name ->
            out.putIfAbsent(name, templates[name] ?: FoodRules.metOfExercise(name))
        }

        exerciseTypes.forEach { type ->
            if (type == "其他") return@forEach
            val names = TYPE_TO_TEMPLATES[type]
            if (names != null) {
                names.forEach { n -> templates[n]?.let { met -> out.putIfAbsent(n, met) } }
            } else {
                // 不在预置表里 = 用户自定义的运动条件标签
                out.putIfAbsent(type, templates[type] ?: FoodRules.metOfExercise(type))
            }
        }
        return out.map { it.key to it.value }
    }

    /**
     * 偏好与体重分档冲突时给一句提示，但**不硬拦**。
     *
     * 拦住等于推一个他不会做的运动，直接违反「现实中能不能执行」这条第一优先级。
     * 用户勾了「跑步」就是他真会去跑，我们能做的是提一句，不是替他决定。
     *
     * 由「每日推荐 / 一周推荐」弹窗逐条显示——那两个弹窗正对着「要不要保存成计划」，
     * 是提示最该出现的地方。
     */
    fun conflictNote(name: String, weightKg: Float): String? = when {
        weightKg >= 90f && (name.contains("跑") || name.contains("跳")) ->
            "体重较大，${name}对膝盖压力偏大，可随时换成快走"
        weightKg >= 90f && name.contains("爬") -> "体重较大，爬楼对膝盖压力偏大，量力而行"
        else -> null
    }

    /**
     * 单条运动的时长区间：低于 8 分钟没有锻炼意义，高于 45 分钟普通人一次很难安排 */
    private const val MIN_MINUTES = 8
    private const val MAX_MINUTES = 45f

    // -----------------------------------------------------------------------
    // 给「运动页 → 系统推荐 → 每日/一周推荐」用的计划草稿
    //
    // ⚠️ **只有用户真的填过运动条件时才走这里**，否则返回 null，由调用方回落到
    // `ExercisePlanner` 原来那套（按体重分档）。所以没设置过的用户看到的推荐
    // 和以前一模一样——这是刻意的：不能让「没填过设置」的人被改了行为。
    //
    // 为什么要有这条路：用户在「AI 推荐设置」里勾了「你平时方便做什么运动？」
    // 和「一次运动通常能安排多久？」，那两个答案如果对推荐毫无影响，那个设置就是在骗人。
    // -----------------------------------------------------------------------

    /** 用户是否填过运动条件。没填 = 不限制 = 走原来的体重分档 */
    fun hasCustomization(prefs: RecommendPrefs): Boolean =
        prefs.exerciseTypes.isNotEmpty() || prefs.customExercises.any { it.isNotBlank() }

    /**
     * 每日草稿：热身 + 主项 + 拉伸，总时长取用户在「运动时间」里选的那一档。
     * 结构照搬 `ExercisePlanner.recommendDay`，只把动作换成用户自己勾的那些。
     */
    fun suggestDay(
        prefs: RecommendPrefs,
        templates: Map<String, Float>,
        weightKg: Float
    ): List<PlanItemDraft>? {
        val pool = expand(prefs.exerciseTypes, prefs.customExercises, templates)
        if (pool.isEmpty()) return null
        val sorted = pool.sortedBy { it.second }
        val light = sorted.first()
        val heavy = sorted.last()

        val target = ExerciseDuration.targetMinutes(prefs.exerciseDuration)
        val cooldown = minOf(5f, target * .2f)
        val warmup = if (sorted.size > 1) minOf(5f, target * .2f) else 0f
        return buildList {
            if (warmup > 0) add(PlanItemDraft(null, light.first, light.second, warmup))
            add(PlanItemDraft(null, heavy.first, heavy.second, target - cooldown - warmup))
            add(PlanItemDraft(null, "拉伸放松", 2.5f, cooldown))
        }

    }

    /**
     * 一周草稿：**天/项数/时长结构与 `ExercisePlanner.recommendWeek` 完全一致**
     * （周一四力量、周二六有氧、周三柔韧、周日轻松走），只把动作名换成用户池里
     * 对应强度的项：最轻的当热身/柔韧，最重的当主有氧，中间的当力量/换项。
     *
     * 保持结构不变是有意的——用户换的是「做什么」，不该顺带把「一周练几天」也改掉。
     */
    fun suggestWeek(
        prefs: RecommendPrefs,
        templates: Map<String, Float>,
        weightKg: Float
    ): List<PlanItemDraft>? {
        val pool = expand(prefs.exerciseTypes, prefs.customExercises, templates)
        if (pool.isEmpty()) return null
        val sorted = pool.sortedBy { it.second }
        val light = sorted.first()
        val heavy = sorted.last()
        val mid = sorted[sorted.size / 2]

        val draft = listOf(
            PlanItemDraft(1, mid.first, mid.second, 25f),
            PlanItemDraft(1, light.first, light.second, 10f),
            PlanItemDraft(2, heavy.first, heavy.second, 30f),
            PlanItemDraft(2, "拉伸放松", 2.5f, 10f),
            PlanItemDraft(3, light.first, light.second, 30f),
            PlanItemDraft(4, mid.first, mid.second, 25f),
            PlanItemDraft(4, light.first, light.second, 10f),
            PlanItemDraft(5, heavy.first, heavy.second, 35f),
            PlanItemDraft(6, heavy.first, heavy.second, 30f),
            PlanItemDraft(6, "拉伸放松", 2.5f, 10f),
            PlanItemDraft(7, light.first, light.second, 30f)
        )
        val target = ExerciseDuration.targetMinutes(prefs.exerciseDuration).toFloat()
        val totals = draft.groupBy { it.dayOfWeek }.mapValues { (_, entries) -> entries.sumOf { it.minutes.toDouble() }.toFloat() }
        return draft.map { item -> item.copy(minutes = item.minutes * minOf(1f, target / totals.getValue(item.dayOfWeek))) }

    }
}
