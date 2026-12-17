package com.healthdiary.app.data.record

import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import org.json.JSONArray
import org.json.JSONObject

/**
 * 把模型给的时间串规范成 `HH:mm`；**不是合法时刻就返回空串**。
 *
 * 为什么不用 `Calculations.normalizeHm`：那个函数遇到坏值是**原样返回**的，
 * 因为它要服务手动输入框——用户看得见自己输的那串字，原样留着才能接着改。
 * 草稿里没有「用户正在输到一半」这个状态，坏值留着只会变成一条 00:00 的假记录，
 * 所以这里坏值一律塌成空串（= 没填），由 `warnings()` 拦住。
 */
internal fun hmOrEmpty(raw: String): String {
    val t = raw.trim()
    val m = Regex("""^(\d{1,2}):(\d{1,2})$""").find(t) ?: return ""
    val h = m.groupValues[1].toIntOrNull() ?: return ""
    val min = m.groupValues[2].toIntOrNull() ?: return ""
    if (h !in 0..23 || min !in 0..59) return ""
    return String.format(java.util.Locale.CHINA, "%02d:%02d", h, min)
}

/**
 * 睡眠质量 1..5。与「睡眠」模块手动录入用的是同一套档位和文案。
 *
 * 草稿里的默认值是 **3「一般」**而不是 5：模型没提质量时，替用户打高分等于
 * 悄悄美化了他的睡眠数据，而那个数字他多半不会回头改。
 */
object SleepQuality {
    val ALL = listOf(
        1 to "很差", 2 to "较差", 3 to "一般", 4 to "较好", 5 to "很好"
    )

    fun label(level: Int): String = ALL.firstOrNull { it.first == level }?.second ?: "一般"

    /** 越界的值一律塌回 3，**不要** coerce 到边界——5 分和「没听清」是两回事 */
    fun of(level: Int): Int = if (ALL.any { it.first == level }) level else 3
}

/**
 * 「对话式记录」能落到的记录类型。
 *
 * 一句话可以同时涉及多种类型——「午饭花了18块吃了宫保鸡丁」既是饮食又是开销，
 * 所以草稿是**一个列表**而不是单条。
 */
enum class RecordKind(val wire: String, val label: String) {
    FOOD("food", "饮食"),
    EXERCISE("exercise", "运动"),
    EXPENSE("expense", "开销"),
    STEPS("steps", "步数"),
    WEIGHT("weight", "体重"),
    WATER("water", "喝水"),
    SLEEP("sleep", "睡眠"),
    NAP("nap", "小睡"),
    HEIGHT("height", "身高"),
    AGENDA("agenda", "行程"),
    STUDY("study", "学习"),
    NOTE("note", "笔记"),
    GYM("gym", "健身打卡"),
    BLOOD_SUGAR("blood_sugar", "血糖"),
    BLOOD_PRESSURE("blood_pressure", "血压");

    companion object {
        fun of(wire: String?): RecordKind? = entries.firstOrNull { it.wire == wire?.trim() }
    }
}

/**
 * 一条**待用户确认**的记录。
 *
 * ## 为什么是一个「大字段袋」而不是 sealed class
 *
 * 每种类型的字段都要能被用户在卡片上就地改，而改了之后还要原样写回对应的表。
 * sealed class 的好处是类型安全，代价是「改一个字段」要写 6 个分支的 copy，
 * 每个分支都要重新构造一遍——而这里的字段总数是固定的、
 * 字段名与表列的对应关系在 [RecordDraftWriter] 里**集中校验一次**，
 * 漏一个编译期就会发现（`when` 是穷尽的）。
 *
 * ## AI 永远不直接写库
 *
 * 这个类只是**提案**。[selected] 决定用户确认时是否写入；
 * 真正落库只发生在用户点「确认添加」的那一刻（见 `ChatViewModel.confirmDrafts`）。
 * 这是这个功能的全部安全边界：AI 算错了，用户看得见、改得动、可以不勾。
 */
data class RecordDraft(
    val kind: RecordKind,
    /**
     * 同一轮里的稳定身份。
     *
     * ⚠️ **不能只用 [kind]**：真机上实测过模型给出「体重 122.5 / 体重 122.8」两条，
     * 两条的 kind 都是 weight —— key 一撞车，勾一个把另一个也勾上、改一个把另一个也改了，
     * Compose 的 `key()` 还会把两行的展开状态串在一起。由 [listFromJson] 按下标分配。
     */
    val id: String = "",
    /** 记在哪一天。根据用户原话解析并在确认卡片中展示 */
    val date: String = DateUtils.today(),
    val dateResolved: Boolean = false,
    val saved: Boolean = false,
    val savedAt: Long = 0L,
    val savedRecordId: Long? = null,
    val savedRecordUid: String = "",
    val failure: String = "",
    val stepsBefore: Int = -1,

    // ---- 饮食 ----
    val foodName: String = "",
    val grams: Float = 0f,
    val kcal: Float = 0f,
    /** 用户明确提供的总热量；null 才使用食物库或运动公式预估。 */
    val userKcal: Float? = null,
    val protein: Float = 0f,
    val carb: Float = 0f,
    val fat: Float = 0f,
    /** 区分缺失值与食物库确认的零热量，避免把未提供的营养当成 0。 */
    val nutritionMissing: Boolean = kcal <= 0f && protein <= 0f && carb <= 0f && fat <= 0f,
    val nutritionSource: String = "AI 估算",
    /** breakfast / lunch / dinner / snack */
    val mealType: String = "lunch",
    /**
     * 这顿花了多少钱（元）。`> 0` 才会写进 `food_record.price`。
     *
     * ⚠️ **它和 [RecordKind.EXPENSE] 是互斥的两条路，不能同时产出**：
     * 带了价格的饮食记录在开销页里**本身就会显示成一行**（`ExpensesViewModel` 把
     * `food_record.price` 当支出行读），再给同一笔钱配一张开销草稿就是记两遍。
     * 这条由 [RecordDraftWriter.writeAll] 出口处兜底，见那里的去重。
     */
    val price: Double = 0.0,
    /** Internal, locally resolved edit target; never accepted from the model's JSON. */
    val priceUpdateUid: String = "",
    val priceBefore: Double? = null,
    /** 消费分类（正餐/饮品/零食…）。只有 [price] > 0 才有意义，取值同手动录入的 [defaultExpenseCategory] */
    val expenseCategory: String? = null,

    // ---- 运动 ----
    val exerciseName: String = "",
    val minutes: Float = 0f,

    // ---- 开销 ----
    val amount: Double = 0.0,
    val category: String? = null,
    val note: String? = null,

    // ---- 步数 / 体重 / 喝水 ----
    val steps: Int = 0,
    val weightKg: Float = 0f,
    val weightTime: String = "",
    val waterMl: Int = 0,
    /** 腰围（cm）。0 = 没量，不写库（`body_record.waistCm` 是可空列） */
    val waistCm: Float = 0f,
    /** 体脂率（%）。0 = 没测，不写库 */
    val bodyFatPct: Float = 0f,
    /** 饮品名快照（水 / 咖啡 / 奶茶…）。与 `water_log.drinkName` 同义 */
    val drinkName: String = "水",
    /** 本次咖啡因（mg）。0 = 不含 */
    val caffeineMg: Int = 0,

    // ---- 睡眠 / 小睡 ----
    /** HH:mm 入睡时刻。脏值（不是 HH:mm）一律当成没填，见 [hmOrEmpty] */
    val sleepTime: String = "",
    /** HH:mm 起床时刻 */
    val wakeTime: String = "",
    /** 睡眠质量 1..5（很好→很差）。默认 3「一般」——模型没提时不该替用户打高分 */
    val quality: Int = 3,
    /** HH:mm 小睡开始 */
    val napStart: String = "",
    /** HH:mm 小睡结束 */
    val napEnd: String = "",

    // ---- 身高 ----
    val heightCm: Float = 0f,

    // ---- 行程 ----
    val agendaTitle: String = "",
    /** HH:mm。空串 = 没定时间，落库时补 09:00（和行程页新建弹层的默认值一致） */
    val agendaTime: String = "",
    /** 提前多少分钟提醒；null = 不提醒（0 = 准时） */
    val agendaReminderMin: Int? = null,

    // ---- 学习 ----
    /** 这次学了什么（必填，`study_record.content`） */
    val studyContent: String = "",
    /** 实际学习时长（分钟），`> 0` 是硬约束 */
    val studyMinutes: Int = 0,

    // ---- 笔记 ----
    /** 笔记正文。与开销的 [note]（备注）是两码事，所以另起一个字段名 */
    val noteContent: String = "",

    // ---- 血糖 ----
    val bloodSugarMmol: Float = 0f,
    val bloodSugarSlot: String = "",
    val bloodSugarTime: String = "",

    // ---- 血压 / 心率 ----
    val systolic: Int = 0,
    val diastolic: Int = 0,
    val heartRate: Int = 0,
    val bpTime: String = "",

    /** 用户是否勾选了这一项（默认全选；异常值会给 false，见 [withWarnings]） */
    val selected: Boolean = true,

    /**
     * 当前的体重（kg）。用于把运动时长折算成消耗，随聊天草稿保存。
     * 由 ViewModel 从档案里带进来——草稿本身不碰数据库。
     */
    val bodyWeightKg: Float = 0f
) {

    /** 稳定身份。手搓的草稿（测试、其它调用方）没给 id 时退回类型，行为与以前一致 */
    val key: String get() = id.ifBlank { kind.wire }

    /** 用户直接选择只记账，不依赖模型再判断，也不沿用餐次作为消费分类。 */
    fun asExpenseOnly(): RecordDraft = RecordDraft(
        kind = RecordKind.EXPENSE, id = key, date = date, dateResolved = dateResolved,
        amount = price, category = expenseCategory?.takeIf { it.isNotBlank() } ?: "其他",
        note = foodName.takeIf { it.isNotBlank() }
    ).withWarnings()

    /** 卡片上的标题行 */
    val title: String
        get() = when (kind) {
            RecordKind.FOOD -> (if (priceUpdateUid.isNotBlank()) "更正价格 · " else "") + foodName.ifBlank { "饮食记录" }
            RecordKind.EXERCISE -> exerciseName.ifBlank { "运动记录" }
            RecordKind.EXPENSE -> note?.takeIf { it.isNotBlank() } ?: (category ?: "开销")
            RecordKind.STEPS -> "日常活动"
            RecordKind.WEIGHT -> "体重记录"
            RecordKind.WATER -> drinkName.ifBlank { "喝水" }
            RecordKind.SLEEP -> "睡眠"
            RecordKind.NAP -> "小睡"
            RecordKind.HEIGHT -> "身高记录"
            RecordKind.AGENDA -> agendaTitle.ifBlank { "行程安排" }
            RecordKind.STUDY -> studyContent.ifBlank { "学习记录" }
            RecordKind.NOTE -> noteContent.lineSequence().firstOrNull()?.take(20)?.ifBlank { "笔记" } ?: "笔记"
            RecordKind.GYM -> "健身房打卡"
            RecordKind.BLOOD_SUGAR -> com.healthdiary.app.data.entity.BloodSugarSlot.of(bloodSugarSlot).label + "血糖"
            RecordKind.BLOOD_PRESSURE -> "血压心率"
        }

    /** 卡片上的明细行（已经算好的展示文本，UI 不再拼数字） */
    val detail: String
        get() = when (kind) {
            RecordKind.FOOD -> buildString {
                if (priceUpdateUid.isNotBlank()) {
                    append("${priceBefore?.let { "原¥${Format.money(it)}" } ?: "原价格未记录"} → ¥${Format.money(price)} · 份量与营养不变")
                    return@buildString
                }
                append(MealType.label(mealType))
                if (grams > 0f) append(" · 约 ${Format.grams(grams)} g")
                if (userKcal != null) append(" · ${Format.kcal(userKcal)} kcal（按你提供）")
                else if (kcal > 0f) append(" · 约 ${Format.kcal(kcal)} kcal")
                if (nutritionMissing) append(" · 营养待补充")
                // 花了钱就标出来：这笔钱在开销页里是一条记录，用户得知道它会被记上
                if (price > 0.0) append(" · ¥${Format.money(price)}")
            }
            RecordKind.EXERCISE -> buildString {
                append("${Format.num(minutes, 0)} 分钟")
                // 消耗按 MET×体重×时长 现场算，不让模型报一个它算不准的数
                exerciseKcal()?.let { append(if (userKcal != null) " · ${Format.kcal(it)} kcal（按你提供）" else " · 约 ${Format.kcal(it)} kcal") }
                    ?: append(" · 补充体重后估算消耗")
            }
            RecordKind.EXPENSE -> "¥${Format.money(amount)}" + (category?.let { " · $it" } ?: "")
            RecordKind.STEPS -> "${Format.num(steps.toFloat(), 0)} 步" +
                (userKcal?.let { " · ${Format.kcal(it)} kcal（按你提供）" } ?: "")
            RecordKind.WEIGHT -> buildString {
                append("${Format.weight(weightKg)} kg")
                if (weightTime.isNotBlank()) append(" · $weightTime")
                if (waistCm > 0f) append(" · 腰围 ${Format.num(waistCm, 1)} cm")
                if (bodyFatPct > 0f) append(" · 体脂 ${Format.num(bodyFatPct, 1)}%")
            }
            RecordKind.WATER -> buildString {
                append("${waterMl} ml")
                if (drinkName.isNotBlank() && drinkName != "水") append(" · $drinkName")
                if (caffeineMg > 0) append(" · 咖啡因 ${caffeineMg} mg")
            }
            RecordKind.SLEEP -> buildString {
                append("${sleepTime} → ${wakeTime}")
                append(" · ${durationText(sleepDurationMinutes())}")
                append(" · 质量${SleepQuality.label(quality)}")
            }
            RecordKind.NAP -> "${napStart} → ${napEnd} · ${durationText(sleepDurationMinutes())}"
            RecordKind.HEIGHT -> "${Format.num(heightCm, 1)} cm"
            RecordKind.AGENDA -> if (agendaTime.isBlank()) "今天" else agendaTime
            // 学了什么已经在标题行上了，明细只说时长——两边都写一遍是同义反复，
            // 真机上看着就是「学习 · 背单词 / 40 分钟 · 背单词」
            RecordKind.STUDY -> "$studyMinutes 分钟"
            RecordKind.NOTE -> {
                // 标题已经吃掉了第一行，这里给第二行；只有一行就退回报字数
                val rest = noteContent.lineSequence().drop(1).firstOrNull()?.trim()?.take(30).orEmpty()
                if (rest.isNotEmpty()) rest else "今天 · ${noteContent.length} 字"
            }
            RecordKind.GYM -> "今天去过健身房"
            RecordKind.BLOOD_SUGAR -> buildString {
                append("${Format.num(bloodSugarMmol, 1)} mmol/L")
                append(" · ${com.healthdiary.app.data.entity.BloodSugarSlot.of(bloodSugarSlot).label}")
                if (bloodSugarTime.isNotBlank()) append(" · $bloodSugarTime")
            }
            RecordKind.BLOOD_PRESSURE -> buildString {
                append("$systolic/$diastolic mmHg")
                if (heartRate > 0) append(" · 心率 $heartRate 次/分")
                if (bpTime.isNotBlank()) append(" · $bpTime")
            }
        }

    /** 睡眠时长（分钟）。时刻不合法时返回 0，界面就不显示时长 */
    private fun sleepDurationMinutes(): Int = when (kind) {
        RecordKind.SLEEP -> Calculations.sleepDurationMinutes(sleepTime, wakeTime)
        RecordKind.NAP -> Calculations.sleepDurationMinutes(napStart, napEnd)
        else -> 0
    }

    /** 时长文案：「7 小时 40 分」/「40 分钟」。0 显示成「时长待补」而不是「0 分钟」 */
    private fun durationText(minutes: Int): String = when {
        minutes <= 0 -> "时长待补"
        minutes < 60 -> "$minutes 分钟"
        minutes % 60 == 0 -> "${minutes / 60} 小时"
        else -> "${minutes / 60} 小时 ${minutes % 60} 分"
    }

    /** 运动消耗（需要体重，拿不到就返回 null，界面就不显示这一截） */
    fun exerciseKcal(weightKg: Float = bodyWeightKg): Float? {
        userKcal?.let { return it }
        if (minutes <= 0f || weightKg <= 0f) return null
        return Calculations.exerciseKcal(ExerciseMet.of(exerciseName), weightKg, minutes)
    }

    /**
     * 落库用的消费分类。**只在 [price] > 0 时有意义。**
     *
     * 模型给了就用它的；没给就按餐次推（加餐→零食、其余→正餐）。
     *
     * ⚠️ 这里**不复刻**手动录入里那一步「按食物类目判饮品」
     * （`defaultExpenseCategory(mealType, foodCategory)`）——聊天里只有一个食物名，
     * 没有食物库里的类目；靠名字猜「奶茶=饮品」猜错的比猜对的多，
     * 而饼图上那一格错了用户是对不上账的。饮品就交给提示词，让它显式给 `cat`。
     */
    val expenseCategoryOrDefault: String
        get() = expenseCategory?.takeIf { it.isNotBlank() }
            ?: if (mealType == "snack") "零食" else "正餐"

    // ---- 校验 ----

    /**
     * 数值明显不合理的地方。返回空列表 = 这一项看着正常。
     *
     * 「跑了10小时」这类值**必须被拦住**：模型偶尔会把「10 公里」听成「10 小时」，
     * 而一条 10 小时的运动记录会直接把当天的热量账冲成负的，
     * 用户第二天看到「今天已经超额完成」就再也不会信这个功能了。
     */
    fun warnings(): List<String> = buildList {
        if (userKcal != null && (!userKcal.isFinite() || userKcal < 0f || userKcal > MAX_KCAL)) add("请核对填写的卡路里")
        when (kind) {
            RecordKind.FOOD -> {
                if (foodName.isBlank()) add("没听清吃了什么")
                if (grams > MAX_GRAMS) add("克重 ${Format.grams(grams)} g 看着不对")
                if (kcal > MAX_KCAL) add("热量 ${Format.kcal(kcal)} kcal 看着不对")
                if (grams <= 0f) add("缺少食物份量（克重）")
                if (nutritionMissing) add("营养数据尚未补全")
                if (price > MAX_AMOUNT) add("金额 ¥${Format.money(price)} 看着不对")
            }
            RecordKind.EXERCISE -> {
                if (exerciseName.isBlank()) add("没听清练的是什么")
                if (minutes > MAX_MINUTES) add("${Format.num(minutes, 0)} 分钟看着不对")
                if (minutes <= 0f) add("缺少时长")
            }
            RecordKind.EXPENSE -> {
                if (amount <= 0.0) add("没听清金额")
                if (amount > MAX_AMOUNT) add("金额 ¥${Format.money(amount)} 看着不对")
            }
            RecordKind.STEPS -> {
                if (steps > MAX_STEPS) add("$steps 步看着不对")
                if (steps <= 0 && userKcal == null) add("缺少步数或活动消耗")
            }
            RecordKind.WEIGHT -> {
                if (weightKg !in MIN_WEIGHT..MAX_WEIGHT) add("${Format.weight(weightKg)} kg 看着不对")
                if (waistCm > MAX_WAIST) add("腰围 ${Format.num(waistCm, 1)} cm 看着不对")
                if (bodyFatPct > MAX_BODY_FAT) add("体脂 ${Format.num(bodyFatPct, 1)}% 看着不对")
            }
            RecordKind.WATER -> {
                if (waterMl > MAX_WATER_ML) add("$waterMl ml 看着不对")
                if (caffeineMg > MAX_CAFFEINE_MG) add("咖啡因 ${caffeineMg} mg 看着不对")
            }
            RecordKind.SLEEP -> {
                if (hmOrEmpty(sleepTime).isEmpty() || hmOrEmpty(wakeTime).isEmpty()) {
                    add("缺少入睡或起床时间")
                } else if (sleepDurationMinutes() > MAX_SLEEP_MINUTES) {
                    // 「睡了 20 小时」多半是把「20:00」听成了时长。一条这样的记录不报错，
                    // 但会让睡眠统计彻底失真，而且用户找不到是哪天开始错的
                    add("睡了 ${durationText(sleepDurationMinutes())}，看着不对")
                }
            }
            RecordKind.NAP -> {
                if (hmOrEmpty(napStart).isEmpty() || hmOrEmpty(napEnd).isEmpty()) {
                    add("缺少开始或结束时间")
                } else if (sleepDurationMinutes() > MAX_NAP_MINUTES) {
                    add("小睡 ${durationText(sleepDurationMinutes())}，看着不对")
                }
            }
            RecordKind.HEIGHT -> if (heightCm !in MIN_HEIGHT..MAX_HEIGHT) {
                add("${Format.num(heightCm, 1)} cm 看着不对")
            }
            RecordKind.AGENDA -> {
                if (agendaTitle.isBlank()) add("没听清要安排什么")
            }
            RecordKind.STUDY -> {
                if (studyContent.isBlank()) add("没听清学的是什么")
                if (studyMinutes <= 0) add("缺少学习时长")
                if (studyMinutes > MAX_MINUTES) add("$studyMinutes 分钟看着不对")
            }
            RecordKind.NOTE -> if (noteContent.isBlank()) add("笔记是空的")
            RecordKind.GYM -> Unit
            RecordKind.BLOOD_SUGAR -> {
                if (bloodSugarMmol !in MIN_BLOOD_SUGAR..MAX_BLOOD_SUGAR) {
                    add("${Format.num(bloodSugarMmol, 1)} mmol/L 看着不对")
                }
            }
            RecordKind.BLOOD_PRESSURE -> {
                if (systolic !in MIN_SYSTOLIC..MAX_SYSTOLIC || diastolic !in MIN_DIASTOLIC..MAX_DIASTOLIC) {
                    add("$systolic/$diastolic mmHg 看着不对")
                } else if (systolic <= diastolic) {
                    add("收缩压应高于舒张压")
                }
                if (heartRate != 0 && heartRate !in MIN_HEART_RATE..MAX_HEART_RATE) {
                    add("心率 $heartRate 次/分看着不对")
                }
            }
        }
    }

    /**
     * 有异常值的项**默认取消勾选**。
     *
     * 只标红是不够的：用户很可能直接点「确认添加」，异常值照样进库。
     * 取消勾选之后，即使他看都不看就确认，错的也只是「少记了一条」——
     * 而少记一条他能发现、能补；记错一条要等他发现账不对才可能回头找。
     */
    fun withWarnings(): RecordDraft = if (warnings().isEmpty()) this else copy(selected = false)

    companion object {
        // 阈值都是「明显不可能」而不是「不常见」——判断常见与否是用户的活，
        // 我们只拦那些一眼假的数（10 小时跑步、9000 大卡一顿饭）
        const val MAX_GRAMS = 3000f
        const val MAX_KCAL = 5000f
        const val MAX_MINUTES = 300f
        const val MAX_AMOUNT = 100_000.0
        const val MAX_STEPS = 100_000
        const val MIN_WEIGHT = 20f
        const val MAX_WEIGHT = 300f
        const val MAX_WATER_ML = 5000
        /** 一杯浓缩约 60mg、一份大杯美式约 300mg。超过 1000 多半是把「mg」听成了别的单位 */
        const val MAX_CAFFEINE_MG = 1000
        const val MAX_WAIST = 250f
        const val MAX_BODY_FAT = 70f
        const val MIN_HEIGHT = 50f
        const val MAX_HEIGHT = 250f
        /** 16 小时。再长就不是「睡了一觉」而是把某个时刻听成了时长 */
        const val MAX_SLEEP_MINUTES = 16 * 60
        /** 5 小时。小睡比这个长，说明用户其实是在记夜间睡眠 */
        const val MAX_NAP_MINUTES = 5 * 60
        const val MIN_BLOOD_SUGAR = 1.0f
        const val MAX_BLOOD_SUGAR = 35.0f
        const val MIN_SYSTOLIC = 50
        const val MAX_SYSTOLIC = 260
        const val MIN_DIASTOLIC = 30
        const val MAX_DIASTOLIC = 160
        const val MIN_HEART_RATE = 30
        const val MAX_HEART_RATE = 220

        // ---- JSON ----

        /**
         * 解析模型给出的 `records` 数组。
         *
         * **单项坏掉只丢这一项**，不整份作废：模型偶尔会把某一项的字段写成字符串
         * （`"grams":"250"`），为这个丢掉用户其余几条记录没有道理。
         */
        fun listFromJson(arr: JSONArray?): List<RecordDraft> {
            if (arr == null) return emptyList()
            // 带下标：同类型的多条（「体重122.5 / 体重122.8」）必须各有各的身份
            return (0 until arr.length()).mapIndexedNotNull { i, _ ->
                arr.optJSONObject(i)?.let { o ->
                    fromJson(o)?.copy(id = o.optString("id").takeIf { it.isNotBlank() } ?: "${o.optString("kind")}-$i")
                }
            }.let { parsed ->
                if (parsed.map { it.key }.distinct().size == parsed.size) parsed
                else parsed.mapIndexed { index, d -> d.copy(id = "${d.kind.wire}-$index") }
            }
        }

        fun fromJson(o: JSONObject): RecordDraft? {
            val kind = RecordKind.of(o.optString("kind")) ?: return null
            val d = when (kind) {
                RecordKind.FOOD -> RecordDraft(
                    kind = kind,
                    foodName = o.optString("name").trim().take(40),
                    grams = o.optDouble("grams", 0.0).toFloat().coerceAtLeast(0f),
                    kcal = o.optDouble("kcal", 0.0).toFloat().coerceAtLeast(0f),
                    protein = o.optDouble("protein", 0.0).toFloat().coerceAtLeast(0f),
                    carb = o.optDouble("carb", 0.0).toFloat().coerceAtLeast(0f),
                    fat = o.optDouble("fat", 0.0).toFloat().coerceAtLeast(0f),
                    nutritionMissing = o.optBoolean("nutritionMissing", !listOf("kcal", "protein", "carb", "fat").all {
                        o.optDouble(it, Double.NaN).let { n -> n.isFinite() && n >= 0.0 }
                    } || listOf("kcal", "protein", "carb", "fat").all { o.optDouble(it, 0.0) == 0.0 }),
                    nutritionSource = o.optString("nutritionSource").ifBlank { "AI 估算" },
                    mealType = MealType.of(o.optString("meal")),
                    price = o.optDouble("price", 0.0).coerceAtLeast(0.0),
                    expenseCategory = o.optString("cat").trim().takeIf { it.isNotEmpty() }
                )
                RecordKind.EXERCISE -> RecordDraft(
                    kind = kind,
                    exerciseName = o.optString("name").trim().take(30),
                    minutes = o.optDouble("minutes", 0.0).toFloat().coerceAtLeast(0f)
                )
                RecordKind.EXPENSE -> RecordDraft(
                    kind = kind,
                    amount = o.optDouble("amount", 0.0),
                    category = o.optString("category").trim().takeIf { it.isNotEmpty() },
                    note = o.optString("note").trim().takeIf { it.isNotEmpty() }?.take(20)
                )
                RecordKind.STEPS -> RecordDraft(
                    kind = kind,
                    steps = o.optDouble("steps", 0.0).toInt().coerceAtLeast(0)
                )
                RecordKind.WEIGHT -> RecordDraft(
                    kind = kind,
                    weightKg = o.optDouble("kg", 0.0).toFloat().coerceAtLeast(0f),
                    weightTime = hmOrEmpty(o.optString("time")),
                    waistCm = o.optDouble("waist", 0.0).toFloat().coerceAtLeast(0f),
                    bodyFatPct = o.optDouble("bodyFat", 0.0).toFloat().coerceAtLeast(0f)
                )
                RecordKind.WATER -> RecordDraft(
                    kind = kind,
                    waterMl = o.optDouble("ml", 0.0).toInt().coerceAtLeast(0),
                    drinkName = o.optString("drink").trim().takeIf { it.isNotEmpty() } ?: "水",
                    caffeineMg = o.optDouble("caffeine", 0.0).toInt().coerceAtLeast(0)
                )
                RecordKind.SLEEP -> RecordDraft(
                    kind = kind,
                    sleepTime = hmOrEmpty(o.optString("sleep")),
                    wakeTime = hmOrEmpty(o.optString("wake")),
                    quality = SleepQuality.of(o.optInt("quality", 3))
                )
                RecordKind.NAP -> RecordDraft(
                    kind = kind,
                    napStart = hmOrEmpty(o.optString("start")),
                    napEnd = hmOrEmpty(o.optString("end"))
                )
                RecordKind.HEIGHT -> RecordDraft(
                    kind = kind,
                    heightCm = o.optDouble("cm", 0.0).toFloat().coerceAtLeast(0f)
                )
                RecordKind.AGENDA -> RecordDraft(
                    kind = kind,
                    agendaTitle = o.optString("title").trim().take(30),
                    agendaTime = hmOrEmpty(o.optString("time")),
                    agendaReminderMin = o.optInt("reminder", -1).takeIf { it in 0..1440 }
                )
                RecordKind.STUDY -> RecordDraft(
                    kind = kind,
                    studyContent = o.optString("content").trim().take(40),
                    studyMinutes = o.optDouble("minutes", 0.0).toInt().coerceAtLeast(0)
                )
                RecordKind.NOTE -> RecordDraft(
                    kind = kind,
                    noteContent = o.optString("text").trim().take(500)
                )
                RecordKind.GYM -> RecordDraft(kind = kind)
                RecordKind.BLOOD_SUGAR -> RecordDraft(
                    kind = kind,
                    bloodSugarMmol = o.optDouble("mmol", o.optDouble("value", 0.0)).toFloat().coerceAtLeast(0f),
                    bloodSugarSlot = parseBloodSugarSlot(o.optString("slot")),
                    bloodSugarTime = hmOrEmpty(o.optString("time"))
                )
                RecordKind.BLOOD_PRESSURE -> RecordDraft(
                    kind = kind,
                    systolic = o.optInt("systolic", o.optInt("high", 0)).coerceAtLeast(0),
                    diastolic = o.optInt("diastolic", o.optInt("low", 0)).coerceAtLeast(0),
                    heartRate = o.optInt("heartRate", o.optInt("pulse", 0)).coerceAtLeast(0),
                    bpTime = hmOrEmpty(o.optString("time"))
                )
            }
            return d.copy(date = o.optString("date"),
                userKcal = o.optDouble("userKcal", Double.NaN).toFloat().takeIf { it.isFinite() && it >= 0f }).withWarnings()
        }

        fun toJson(d: RecordDraft): JSONObject = JSONObject().apply {
            put("kind", d.kind.wire)
            if (d.id.isNotEmpty()) put("id", d.id)
            put("selected", d.selected)
            put("date", d.date)
            put("dateResolved", d.dateResolved)
            put("saved", d.saved)
            put("savedAt", d.savedAt)
            d.savedRecordId?.let { put("savedRecordId", it) }
            if(d.savedRecordUid.isNotBlank()) put("savedRecordUid",d.savedRecordUid)
            if (d.priceUpdateUid.isNotBlank()) {
                put("priceUpdateUid", d.priceUpdateUid)
                d.priceBefore?.let { put("priceBefore", it) }
            }
            put("failure", d.failure)
            put("stepsBefore", d.stepsBefore)
            put("bodyWeightKg", d.bodyWeightKg.toDouble())
            d.userKcal?.let { put("userKcal", it.toDouble()) }
            when (d.kind) {
                RecordKind.FOOD -> {
                    put("name", d.foodName); put("grams", d.grams.toDouble())
                    put("kcal", d.kcal.toDouble()); put("protein", d.protein.toDouble())
                    put("carb", d.carb.toDouble()); put("fat", d.fat.toDouble())
                    put("nutritionMissing", d.nutritionMissing)
                    put("nutritionSource", d.nutritionSource)
                    put("meal", d.mealType)
                    if (d.price > 0.0) put("price", d.price)
                    d.expenseCategory?.let { put("cat", it) }
                }
                RecordKind.EXERCISE -> {
                    put("name", d.exerciseName); put("minutes", d.minutes.toDouble())
                }
                RecordKind.EXPENSE -> {
                    put("amount", d.amount)
                    d.category?.let { put("category", it) }
                    d.note?.let { put("note", it) }
                }
                RecordKind.STEPS -> put("steps", d.steps)
                RecordKind.WEIGHT -> {
                    put("kg", d.weightKg.toDouble())
                    if (d.weightTime.isNotBlank()) put("time", d.weightTime)
                    if (d.waistCm > 0f) put("waist", d.waistCm.toDouble())
                    if (d.bodyFatPct > 0f) put("bodyFat", d.bodyFatPct.toDouble())
                }
                RecordKind.WATER -> {
                    put("ml", d.waterMl)
                    if (d.drinkName.isNotBlank()) put("drink", d.drinkName)
                    if (d.caffeineMg > 0) put("caffeine", d.caffeineMg)
                }
                RecordKind.SLEEP -> {
                    put("sleep", d.sleepTime); put("wake", d.wakeTime); put("quality", d.quality)
                }
                RecordKind.NAP -> {
                    put("start", d.napStart); put("end", d.napEnd)
                }
                RecordKind.HEIGHT -> put("cm", d.heightCm.toDouble())
                RecordKind.AGENDA -> {
                    put("title", d.agendaTitle); if (d.agendaTime.isNotBlank()) put("time", d.agendaTime)
                    d.agendaReminderMin?.let { put("reminder", it) }
                }
                RecordKind.STUDY -> {
                    put("content", d.studyContent); put("minutes", d.studyMinutes)
                }
                RecordKind.NOTE -> put("text", d.noteContent)
                RecordKind.GYM -> Unit
                RecordKind.BLOOD_SUGAR -> {
                    put("mmol", d.bloodSugarMmol.toDouble())
                    if (d.bloodSugarSlot.isNotBlank()) put("slot", d.bloodSugarSlot)
                    if (d.bloodSugarTime.isNotBlank()) put("time", d.bloodSugarTime)
                }
                RecordKind.BLOOD_PRESSURE -> {
                    put("systolic", d.systolic)
                    put("diastolic", d.diastolic)
                    if (d.heartRate > 0) put("heartRate", d.heartRate)
                    if (d.bpTime.isNotBlank()) put("time", d.bpTime)
                }
            }
        }

        private fun parseBloodSugarSlot(raw: String?): String {
            val s = raw?.trim().orEmpty()
            val direct = com.healthdiary.app.data.entity.BloodSugarSlot.entries.firstOrNull {
                it.code.equals(s, ignoreCase = true) || it.label == s
            }
            if (direct != null) return direct.code
            return when {
                s.contains("空腹") || s.contains("早餐前") -> com.healthdiary.app.data.entity.BloodSugarSlot.BREAKFAST_FASTING.code
                s.contains("早餐后") || s.contains("早饭后") -> com.healthdiary.app.data.entity.BloodSugarSlot.BREAKFAST_AFTER.code
                s.contains("午餐前") || s.contains("午饭前") -> com.healthdiary.app.data.entity.BloodSugarSlot.LUNCH_BEFORE.code
                s.contains("午餐后") || s.contains("午饭后") -> com.healthdiary.app.data.entity.BloodSugarSlot.LUNCH_AFTER.code
                s.contains("晚餐前") || s.contains("晚饭前") -> com.healthdiary.app.data.entity.BloodSugarSlot.DINNER_BEFORE.code
                s.contains("晚餐后") || s.contains("晚饭后") -> com.healthdiary.app.data.entity.BloodSugarSlot.DINNER_AFTER.code
                s.contains("凌晨") -> com.healthdiary.app.data.entity.BloodSugarSlot.DAWN.code
                s.contains("睡前") -> com.healthdiary.app.data.entity.BloodSugarSlot.BEDTIME.code
                else -> com.healthdiary.app.data.entity.BloodSugarSlot.suggestForHour(DateUtils.hourOf(DateUtils.nowMillis())).code
            }
        }
    }
}

/**
 * 待确认记录的处置状态。
 *
 * 确认/取消之后**不把草稿删掉**，而是把状态改掉：卡片要留在那儿告诉用户
 * 「刚才那两条已经记上了 / 已经取消了」。直接清空的话，那条回答就只剩一句
 * 「识别到 2 条记录」——用户回头翻对话时完全看不出后来到底记没记。
 */
enum class DraftStatus(val wire: String) {
    /** 还等用户点「确认添加」。**这是唯一允许写库的状态** */
    PENDING("pending"),

    /** 用户确认过，且**至少有一条真的写进了库** */
    ADDED("added"),

    /**
     * 用户确认了，但`writer.writeAll` 一条都没写进去。
     *
     * ⚠️ 2026-10-11 新加。在这之前这里没有失败态：写库返回空表时仍然落到 [ADDED]，
     * 卡片头部于是显示「已处理」，每一行却是「未添加」——用户读到的第一句仍然是
     * 「已经帮你处理好了」。**失败必须有自己的状态**，不能借成功的壳。
     */
    FAILED("failed"),

    /** 用户点了取消（或本轮消息已被撤掉），**一条都没有写入** */
    CANCELLED("cancelled");

    companion object {
        fun of(wire: String?): DraftStatus = entries.firstOrNull { it.wire == wire } ?: PENDING
    }
}

/** 存进 `chat_message.draftJson` 的那一整块 */
data class DraftBox(val status: DraftStatus, val items: List<RecordDraft>) {

    val hasPending: Boolean get() = status != DraftStatus.CANCELLED && items.any { !it.saved }

    fun encode(): String = JSONObject().apply {
        put("status", status.wire)
        put("items", JSONArray().apply { items.forEach { put(RecordDraft.toJson(it)) } })
    }.toString()

    companion object {
        val EMPTY = DraftBox(DraftStatus.PENDING, emptyList())

        /**
         * 解码。坏数据一律返回 [EMPTY]——**老消息里这一段是空串**，
         * 而空串必须落成「没有记录卡」而不是一张空卡。
         */
        fun decode(json: String?): DraftBox {
            if (json.isNullOrBlank()) return EMPTY
            return try {
                val o = JSONObject(json)
                val arr = o.optJSONArray("items") ?: return EMPTY
                val items = (0 until arr.length()).mapNotNull { i ->
                    val item = arr.optJSONObject(i) ?: return@mapNotNull null
                    RecordDraft.fromJson(item)?.copy(
                        date = if (item.has("date")) item.optString("date") else DateUtils.today(),
                        // 存的时候带了 selected，读回来要认它：用户改过勾选态就得留住
                        selected = item.optBoolean("selected", true),
                        dateResolved = item.optBoolean("dateResolved", false),
                        saved = item.optBoolean("saved", o.optString("status") == "added" && item.optBoolean("selected", true)),
                        savedAt = item.optLong("savedAt", 0L),
                        savedRecordId = item.optLong("savedRecordId",0).takeIf { it>0 },
                        savedRecordUid = item.optString("savedRecordUid"),
                        priceUpdateUid = item.optString("priceUpdateUid"),
                        priceBefore = if (item.has("priceBefore")) item.optDouble("priceBefore").takeIf { it.isFinite() } else null,
                        failure = item.optString("failure"),
                        stepsBefore = item.optInt("stepsBefore", -1),
                        bodyWeightKg = item.optDouble("bodyWeightKg", 0.0).toFloat().takeIf { it.isFinite() && it > 0f } ?: 0f
                    )?.let { it.copy(id = item.optString("id").takeIf { s -> s.isNotBlank() } ?: it.key) }
                }
                DraftBox(DraftStatus.of(o.optString("status")), items)
            } catch (_: Exception) {
                EMPTY
            }
        }
    }
}

/** 餐次：与饮食模块的 `mealType` 同一套取值 */
object MealType {
    val ALL = listOf("breakfast" to "早餐", "lunch" to "午餐", "dinner" to "晚餐", "snack" to "加餐")

    fun label(id: String): String = ALL.firstOrNull { it.first == id }?.second ?: "午餐"

    /**
     * 模型可能给中文（「午餐」）也可能给英文 id，两种都认。
     *
     * 认不出时**按当前钟点落到最近的一餐**，而不是写死午餐——
     * 晚上十点说「吃了碗面」，写成午餐会让用户在错误的位置找这条记录。
     */
    fun of(raw: String?): String {
        val s = raw?.trim().orEmpty()
        ALL.firstOrNull { it.first == s }?.let { return it.first }
        ALL.firstOrNull { it.second == s }?.let { return it.first }
        if (s.contains("早")) return "breakfast"
        if (s.contains("午") || s.contains("中")) return "lunch"
        if (s.contains("晚")) return "dinner"
        if (s.contains("加餐") || s.contains("夜宵") || s.contains("宵夜")) return "snack"
        return when (DateUtils.hourOf(DateUtils.nowMillis())) {
            in 5..9 -> "breakfast"
            in 10..14 -> "lunch"
            in 15..20 -> "dinner"
            else -> "snack"
        }
    }
}

/**
 * 运动名 → MET。
 *
 * 只认最常见的几种，认不出给一个保守的 5.0（中等强度）。
 * **写死一张小表是有意的**：MET 值是常识，而让模型报消耗数字它就会开始编，
 * 用户还会发现同一个「跑步30分钟」在运动页和这里显示不同的 kcal。
 */
object ExerciseMet {
    private val TABLE = listOf(
        "走" to 4.3f, "跑" to 8.0f, "慢跑" to 8.0f, "快走" to 4.3f, "散步" to 3.0f,
        "骑行" to 6.8f, "单车" to 6.8f, "游泳" to 7.0f, "跳绳" to 11.0f,
        "力量" to 5.0f, "撸铁" to 5.0f, "健身房" to 5.5f, "瑜伽" to 3.0f,
        "拉伸" to 2.3f, "跳操" to 7.0f, "爬" to 6.0f, "球" to 6.0f, "操" to 6.0f
    )

    fun of(name: String): Float =
        TABLE.firstOrNull { name.contains(it.first) }?.second ?: 5.0f
}
