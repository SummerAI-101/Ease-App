package com.healthdiary.app.util

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 最近一段时间体重的走向。
 *
 * [UNKNOWN] 不是「没问题」，而是**还判断不了**（称重次数不够）——
 * 它和 [PLATEAU] 必须分开：把「只称过 1 次」说成「你在平台期」是编造结论。
 */
enum class TrendKind { DOWN, UP, PLATEAU, UNKNOWN }

/** 一次称重。同一天有多条时由调用方取当天最新那条 */
data class TrendPoint(val date: String, val weightKg: Float)

/**
 * 趋势分析要看的**逐日执行数据**。
 *
 * 之所以连摄入/运动的明细一起要，是因为「体重不降反增」光看体重是分析不出原因的——
 * 得能指出「这几天正餐之外记了不少」还是「这几天没练」，否则那句建议就是空话。
 */
data class TrendDay(
    val date: String,
    val intake: Float,
    /** 只算真锻炼的热量（口径同 `workoutStatsOf`） */
    val workoutKcal: Float,
    /** 正餐之外（加餐/零食/饮品）的热量 */
    val snackKcal: Float,
    /** 21 点之后才记录的进食热量——夜宵大多落在这一档 */
    val lateKcal: Float
)

data class TrendInput(
    val weights: List<TrendPoint>,
    val days: List<TrendDay>,
    val targetIntake: Float,
    val exerciseTargetKcal: Float,
    val proteinTargetG: Float = 0f,
    /**
     * 减重起点体重（最早那条体重记录）。
     *
     * 平台期要重算基础代谢时用的是**它**，而不是窗口内第一天的体重——
     * 平台期的定义就是「窗口内基本没变」，拿窗口首尾去算代谢变化永远是 0，
     * 而用户真正需要知道的是「从 90 减到 80 之后，代谢已经比开始时低了多少」。
     */
    val startWeightKg: Float? = null,
    /** 下面三项只用于平台期重算基础代谢；档案不全时留 0，那一条建议会自动省略 */
    val heightCm: Float = 0f,
    val age: Int = 0,
    val gender: String = "男"
)

/**
 * 「最近趋势与建议」的全部内容。
 *
 * [reasons]（为什么会这样）和 [actions]（明天怎么调）**分开存**，不合成一段文字：
 * 界面上它们是两组不同层级的信息，拼成一段就只能整段涂灰，
 * 「原因」和「该做什么」的差别会被完全抹掉。
 */
data class TrendAnalysis(
    val kind: TrendKind,
    val windowDays: Int,
    val weighInCount: Int,
    /** 末次 - 首次，负 = 下降 */
    val deltaKg: Float = 0f,
    /** 平均每天变化（kg/天） */
    val perDayKg: Float = 0f,
    val headline: String = "",
    val detail: String = "",
    val reasons: List<String> = emptyList(),
    val actions: List<String> = emptyList()
) {
    val hasContent: Boolean get() = headline.isNotBlank()
}

/**
 * 体重趋势与应对建议。纯函数，不碰数据库。
 *
 * ## 判据为什么是「首尾差值」而不是斜率
 *
 * 减重场景的天数太少（5-7 天、3-5 个点），单日 ±0.5 kg 的水分波动足以把最小二乘斜率
 * 翻个符号，而斜率翻号之后**用户看到的那句话就完全相反了**。
 * 首尾差值虽然也怕离群点，但它和用户自己心里的算法（「这周从 80.2 掉到 79.4」）
 * 是一致的——不一致的解释再精细也没用，用户对不上就不信。
 */
object PlanTrend {

    /** 超过这个幅度才算「真的在动」，小于它一律按平台期看 */
    private const val DELTA_THRESHOLD_KG = 0.2f

    /** 判定趋势至少要几次称重。两次之间只能连出直线，说明不了「持续」 */
    private const val MIN_WEIGH_INS = 3

    /** 健康掉速上限（kg/周）。超了要提示，但不否定成绩 */
    private const val FAST_LOSS_PER_WEEK = 1.2f

    private fun dailyWeights(weights: List<TrendPoint>): List<TrendPoint> =
        weights.filter { it.weightKg.isFinite() && it.weightKg > 0f }
            .sortedBy { it.date }
            .fold(mutableListOf<TrendPoint>()) { acc, p ->
                if (acc.isNotEmpty() && acc.last().date == p.date) acc[acc.size - 1] = p else acc.add(p)
                acc
            }

    private fun classify(delta: Float): TrendKind = when {
        delta <= -DELTA_THRESHOLD_KG -> TrendKind.DOWN
        delta >= DELTA_THRESHOLD_KG -> TrendKind.UP
        else -> TrendKind.PLATEAU
    }

    fun classify(weights: List<TrendPoint>): TrendKind {
        val days = dailyWeights(weights)
        if (days.size < MIN_WEIGH_INS) return TrendKind.UNKNOWN
        return classify(days.last().weightKg - days.first().weightKg)
    }

    fun analyze(input: TrendInput): TrendAnalysis {
        val windowDays = input.days.size
        val w = dailyWeights(input.weights)

        if (w.size < MIN_WEIGH_INS) {
            val left = MIN_WEIGH_INS - w.size
            return TrendAnalysis(
                kind = TrendKind.UNKNOWN,
                windowDays = windowDays,
                weighInCount = w.size,
                headline = if (w.isEmpty()) "这段时间还没有体重记录" else "再记 $left 次体重就能看出趋势",
                detail = "体重要连着看才有意义：单次数字受水分和进食影响，会有 0.5 kg 上下的正常波动。",
                actions = listOf("固定在早上起床、上完厕所后称，条件一致才可比")
            )
        }

        val first = w.first()
        val last = w.last()
        val delta = last.weightKg - first.weightKg
        // daysBetween 含首尾，跨了 N 天实际只过了 N-1 天
        val elapsed = (DateUtils.daysBetween(first.date, last.date) - 1).coerceAtLeast(1)
        val perDay = delta / elapsed
        val spanLabel = if (windowDays > 1) "近 $windowDays 天" else "这段时间"

        val kind = classify(delta)
        val detail = "${DateUtils.display(first.date)} ${Format.weight(first.weightKg)} kg → " +
            "${DateUtils.display(last.date)} ${Format.weight(last.weightKg)} kg · 共 $elapsed 天，" +
            "平均每天 ${signed(perDay)} kg"

        return when (kind) {
            TrendKind.DOWN -> down(input, first, last, delta, elapsed, spanLabel, detail, windowDays, w.size)
            TrendKind.UP -> up(input, delta, spanLabel, detail, windowDays, w.size)
            else -> plateau(input, first, last, spanLabel, detail, windowDays, w.size)
        }
    }

    // ---- 持续下降 ----

    private fun down(
        input: TrendInput,
        first: TrendPoint,
        last: TrendPoint,
        delta: Float,
        elapsed: Int,
        spanLabel: String,
        detail: String,
        windowDays: Int,
        count: Int
    ): TrendAnalysis {
        val lost = abs(delta)
        val perWeek = lost * 7f / elapsed
        val headline = "$spanLabel 稳定下降 ${Format.weight(lost)} kg，保持现在的节奏就好"
        val actions = mutableListOf<String>()
        if (perWeek > FAST_LOSS_PER_WEEK) {
            val protein = if (input.proteinTargetG > 0f) {
                "，蛋白质别低于 ${Format.grams(input.proteinTargetG)} g"
            } else ""
            actions += "掉速约 ${Format.weight(perWeek)} kg/周，比常见的 0.5-1 kg 快一些$protein" +
                "——吃够肉蛋豆 · 掉的才是脂肪不是肌肉"
        } else {
            actions += "掉速约 ${Format.weight(perWeek)} kg/周，在健康区间内，不用额外加码"
        }
        actions += "方案维持不变，四餐按现在的额度和时间安排"
        return TrendAnalysis(
            kind = TrendKind.DOWN,
            windowDays = windowDays,
            weighInCount = count,
            deltaKg = delta,
            perDayKg = (last.weightKg - first.weightKg) / elapsed,
            headline = headline,
            detail = detail,
            reasons = emptyList(),
            actions = actions
        )
    }

    // ---- 不降反增 ----

    private fun up(
        input: TrendInput,
        delta: Float,
        spanLabel: String,
        detail: String,
        windowDays: Int,
        count: Int
    ): TrendAnalysis {
        val days = input.days
        val target = input.targetIntake
        val gapDays = days.count { it.intake <= 0f }
        val overDays = if (target > 0f) days.count { it.intake > target * 1.1f } else 0
        val snackTotal = days.sumOf { it.snackKcal.toDouble() }.toFloat()
        val lateTotal = days.sumOf { it.lateKcal.toDouble() }.toFloat()
        val lateDays = days.count { it.lateKcal > 0f }
        val workoutDays = days.count {
            input.exerciseTargetKcal > 0f && it.workoutKcal >= input.exerciseTargetKcal * 0.9f
        }

        val reasons = mutableListOf<String>()
        val actions = mutableListOf<String>()

        // 原因按「最能解释这次上升」的顺序排，最多说三条——再多就变成数落人了
        if (gapDays >= 2) {
            reasons += "有 $gapDays 天没有饮食记录。没记进账的那部分照样会变成体重，先怀疑漏记。"
            actions += "明天把每一餐都记上（含加餐），记全了才判断得准"
        }
        if (overDays >= 2) {
            reasons += "有 $overDays 天摄入超出建议（超出的先看当天有没有大餐或外卖）"
            actions += "明天午餐、晚餐的米饭各减半碗，外卖备注「少油少芡」"
        }
        if (target > 0f && snackTotal > target * 0.15f) {
            val pct = (snackTotal / days.sumOf { it.intake.toDouble() }.toFloat() * 100f)
            reasons += "正餐之外的加餐/零食/饮品合计 ${Format.kcal(snackTotal)} kcal" +
                if (pct.isFinite() && pct > 0f) "，约占总摄入 ${pct.roundToInt()}%" else ""
            actions += "明天的加餐压到 150 kcal 以内：无糖酸奶 1 杯或水煮蛋 1 个，先别选坚果（热量密度太高）"
        }
        if (lateDays >= 2) {
            reasons += "有 $lateDays 天在 21 点之后还有进食记录（合计 ${Format.kcal(lateTotal)} kcal），夜里那顿基本用不掉"
            actions += "21 点后只喝水或无糖茶；真饿就吃一个水煮蛋，不碰主食和甜饮"
        }
        if (input.exerciseTargetKcal > 0f && workoutDays <= windowDays / 3) {
            reasons += "这 $windowDays 天只有 $workoutDays 天完成了运动目标"
            actions += "明天补一次 30 分钟快走（约 ${Format.kcal(input.exerciseTargetKcal * 0.8f)} kcal 的消耗），别攒到周末一次性补"
        }
        if (reasons.isEmpty()) {
            reasons += "记录里看不出明显超标：单次上升 0.5-1 kg 多是水分、盐分或排便造成的正常波动。"
            actions += "同一时间、同样条件下再称 2-3 天，用三天的走向判断，别被单日数字带着改方案"
        }

        return TrendAnalysis(
            kind = TrendKind.UP,
            windowDays = windowDays,
            weighInCount = count,
            deltaKg = delta,
            headline = "$spanLabel 体重上升 ${Format.weight(delta)} kg，先别急着推翻方案",
            detail = detail,
            // 上限 4 条而不是 3：「摄入超标」「正餐之外」「夜宵」「没运动」是四个独立成因，
            // 砍到 3 条时最常被砍掉的恰好是运动——而它是这里面唯一能靠一次行动立刻改掉的
            reasons = reasons.take(4),
            actions = actions.take(4)
        )
    }

    // ---- 平台期 ----

    private fun plateau(
        input: TrendInput,
        first: TrendPoint,
        last: TrendPoint,
        spanLabel: String,
        detail: String,
        windowDays: Int,
        count: Int
    ): TrendAnalysis {
        val reasons = mutableListOf<String>()
        val actions = mutableListOf<String>()

        reasons += "体重连续持平是减重过程中很常见的平台期：身体适应了新的能量平衡，" +
            "同样的吃法和练法不再产生同样的缺口。这不是你做错了什么。"

        // 体重掉了 → 基础代谢跟着掉。这条是**可算**的，所以给具体数字而不是「记得重算」。
        // 起点取 [TrendInput.startWeightKg]（减重开始时），不是窗口第一天——
        // 平台期窗口首尾本来就相等，拿它算出来永远是「没变化」。
        val from = input.startWeightKg?.takeIf { it > last.weightKg } ?: first.weightKg
        if (input.heightCm > 0f && input.age > 0 && from > last.weightKg) {
            val bmrStart = Calculations.bmr(from, input.heightCm, input.age, input.gender)
            val bmrNow = Calculations.bmr(last.weightKg, input.heightCm, input.age, input.gender)
            val drop = (bmrStart - bmrNow).roundToInt()
            if (drop >= 10) {
                reasons += "从 ${Format.weight(from)} kg 减到 ${Format.weight(last.weightKg)} kg，" +
                    "基础代谢也跟着降了约 $drop kcal（现在约 ${bmrNow.roundToInt()} kcal/天）——" +
                    "摄入目标还按旧体重算的话，缺口其实已经变小了。"
                actions += "回「调整计划」把每日缺口或摄入目标重新核对一次，" +
                    "按现在的体重重新算 · 别继续用开始时的数字"
            }
        }
        actions += "运动换个刺激：把快走换成慢跑或间歇，或每项多加 5-10 分钟——身体对熟悉的强度会越来越省力"
        if (input.proteinTargetG > 0f) {
            actions += "蛋白质守住每天 ${Format.grams(input.proteinTargetG)} g（每公斤体重 1.2 g），" +
                "平台期最容易掉的是肌肉，肌肉掉了代谢会更低"
        }

        val gapDays = input.days.count { it.intake <= 0f }
        if (gapDays >= 2) {
            reasons += "另外有 $gapDays 天没有饮食记录，平台期也可能是「记少了」而不是「吃少了」。"
        }

        return TrendAnalysis(
            kind = TrendKind.PLATEAU,
            windowDays = windowDays,
            weighInCount = count,
            deltaKg = last.weightKg - first.weightKg,
            headline = "$spanLabel 体重基本持平（${Format.weight(last.weightKg)} kg），这是常见的平台期",
            detail = detail,
            reasons = reasons.take(3),
            actions = actions.take(3)
        )
    }

    /** 带符号的数字，用来显示「平均每天 -0.11 kg」 */
    private fun signed(v: Float): String {
        val s = Format.num(v, 2)
        return if (v > 0f) "+$s" else s
    }
}
