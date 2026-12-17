package com.healthdiary.app.data.ai

import com.healthdiary.app.data.nutrition.ReportFoodNames

import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.energy.EnergyService
import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.MealType
import com.healthdiary.app.util.isWorkout
import com.healthdiary.app.util.isDailyActivity
import kotlinx.coroutines.flow.first

/**
 * 把用户的记录压成一段**紧凑、已算好**的数据摘要，供 AI 对话使用。
 *
 * 两条铁律：
 * 1. **算术全在本地做**——模型做算术必错，而用户会把这些回答当成「基于我自己数据」的结论。
 * 2. **只给摘要不给原始记录**——几百条 food_record 塞不进上下文，也没必要；
 *    给「日均、分布、Top N、趋势」这类结论就够了。
 *
 * ⚠️ 这段文本会随提问发给用户自己配置的 AI 服务商（和拍照识别是同一家）。
 */
object DataDigest {

    /** 近 7 天逐日一行；再长就只给汇总，避免摘要过长 */
    private const val RECENT_DAYS = 7

    suspend fun build(repo: HealthRepository, energy: EnergyService, question: String = "", referenceDate: java.time.LocalDate = java.time.LocalDate.now(), study: com.healthdiary.app.data.StudyRepository? = null, clockNow: java.time.LocalDateTime = java.time.LocalDateTime.now()): String {
        val today = referenceDate.toString()
        val weekAgo = DateUtils.addDays(today, -6)
        val monthStart = DateUtils.startOfMonth(today)

        val profile = repo.profileDao.get()
        val metrics = repo.currentMetricsOnce()
        // 今天的账走统一口径（`util/DailyEnergy.kt`）：摘要里给 AI 的每个热量数
        // 都必须和用户屏幕上看到的一致，否则 AI 会对着一个界面里不存在的数字说教
        val todayEnergy = runCatching { energy.once(today) }.getOrNull()
        val sb = StringBuilder()
        sb.appendLine("当前本地时钟：${clockNow.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))}，时区 ${java.time.ZoneId.systemDefault()}；下方记录日期：$today")

        // ---- 个人情况 ----
        sb.appendLine("【个人情况】")
        if (profile != null && metrics.isComplete) {
            val bmr = Calculations.bmr(metrics.weightKg, metrics.heightCm, profile.age, profile.gender)
            val target = todayEnergy?.takeIf { it.ready }?.targetIntake ?: 0f
            val deficit = todayEnergy?.takeIf { it.ready }?.deficitTarget ?: profile.dailyDeficit
            val bodyRecords = repo.bodyDao.getAllAsc()
            val startWeight = bodyRecords.firstOrNull()?.weightKg
            val bmi = metrics.weightKg / ((metrics.heightCm / 100f) * (metrics.heightCm / 100f))
            sb.appendLine(
                "性别 ${profile.gender}，身高 ${Format.num(metrics.heightCm, 0)}cm，当前体重 ${Format.weight(metrics.weightKg)}kg，" +
                    "目标 ${Format.weight(profile.targetWeightKg)}kg，BMI ${Format.num(bmi, 1)}"
            )
            // 身体数据页里的体成分也要带上：只给体重/BMI 会让模型说「没填体脂率」
            bodyRecords.lastOrNull()?.let { b ->
                val comp = buildList {
                    b.bodyFatPct?.let { add("体脂 ${Format.num(it, 1)}%") }
                    b.waistCm?.let { add("腰围 ${Format.num(it, 1)}cm") }
                    b.fatMassKg?.let { add("脂肪量 ${Format.weight(it)}kg") }
                    b.boneMassKg?.let { add("骨量 ${Format.weight(it)}kg") }
                    b.waterKg?.let { add("体水分 ${Format.weight(it)}kg") }
                    b.proteinKg?.let { add("蛋白质 ${Format.weight(it)}kg") }
                    b.subcutFatPct?.let { add("皮下脂肪 ${Format.num(it, 1)}%") }
                    b.visceralFat?.let { add("内脏脂肪 ${Format.num(it, 1)}") }
                }
                if (comp.isNotEmpty()) {
                    sb.appendLine("最近一次身体成分（${b.date}）：" + comp.joinToString("、"))
                }
            }
            repo.heightDao.getAllAsc().lastOrNull()?.let { h ->
                sb.appendLine("最近身高记录（${h.date}）：${Format.num(h.heightCm, 1)}cm")
            }
            sb.appendLine(
                "基础代谢约 ${Format.kcal(bmr)} kcal，今日目标摄入 ${Format.kcal(target)} kcal，" +
                    "设定缺口 ${Format.kcal(deficit.toFloat())} kcal"
            )
            // 全天总消耗的拆解也一并给出：AI 引用「今天消耗了多少」时不能自己另算一个。
            // ⚠️ 措辞必须跟着模型走：记了「日常」的那天，它填的就是全天活动消耗、
            // 并且**已经含了专项运动**——不能写成「日常 + 运动」两份，那会诱导 AI 重复计算
            if (todayEnergy != null && todayEnergy.ready) {
                val activity = if (todayEnergy.dailyFromRecord) {
                    "全天活动消耗 ${Format.kcal(todayEnergy.dailyActivityKcal)}" +
                        "（来自「日常」记录，已包含当天的专项运动 ${Format.kcal(todayEnergy.workoutKcal)} kcal，" +
                        "不要重复相加）"
                } else {
                    "日常活动估算 ${Format.kcal(todayEnergy.dailyActivityKcal - todayEnergy.workoutKcal)}" +
                        " + 专项运动 ${Format.kcal(todayEnergy.workoutKcal)}"
                }
                sb.appendLine(
                    "今天全天总消耗约 ${Format.kcal(todayEnergy.expenditure)} kcal" +
                        "（基础代谢 ${Format.kcal(todayEnergy.bmr)} + $activity）"
                )
            }
            if (startWeight != null && startWeight > metrics.weightKg) {
                sb.appendLine("累计已减 ${Format.weight(startWeight - metrics.weightKg)}kg（起始 ${Format.weight(startWeight)}kg）")
            }
        } else {
            sb.appendLine("档案未填写完整（身高/体重/年龄缺项），无法计算代谢与目标")
        }

        // ---- 今天 ----
        val todayFoods = repo.foodRecordDao.byRange(today, today)
        sb.appendLine(DietEvidenceContext.savedFoods(todayFoods))
        // ⚠️ 只算真锻炼：这份摘要原样喂给 AI，写「运动 N 次」时不能把「日常」算进去，
        // 否则 AI 会对着一个只走了路的人说「你今天运动了」
        val todayActivity = repo.exerciseDao.byRange(today, today)
        val todayEx = todayActivity.filter { it.isWorkout }
        sb.appendLine()
        sb.appendLine("【今天 $today】")
        val recordedIntake = todayFoods.sumOf { it.kcal.toDouble() }.toFloat()
        sb.appendLine(DietEvidenceContext.intake(todayFoods.size, recordedIntake,
            todayFoods.sumOf { it.protein.toDouble() }.toFloat(),
            todayFoods.sumOf { it.carb.toDouble() }.toFloat(),
            todayFoods.sumOf { it.fat.toDouble() }.toFloat()))
        DietEvidenceContext.allowance(question, todayFoods.size, recordedIntake,
            todayEnergy?.takeIf { it.ready }?.targetIntake)?.let { sb.appendLine(it) }
        if (todayFoods.isNotEmpty()) {
            val byMeal = todayFoods.groupBy { it.mealType }
                .map { (m, list) -> "${MealType.label(m)} ${Format.kcal(list.sumOf { it.kcal.toDouble() }.toFloat())}" }
            sb.appendLine("各餐分布：" + byMeal.joinToString("，"))
            sb.appendLine("今天已记录的食物：" + todayFoods.take(12).joinToString("、") { it.foodName })
        }
        // 「此刻 + 已记录哪几餐」：模型据此决定还能不能问「吃没吃」，
        // 也避免下午说「早点休息」这类和当前时段对不上的关心。
        if (referenceDate == java.time.LocalDate.now()) {
            val now = clockNow.toLocalTime()
            val period = when (now.hour) {
                in 5..10 -> "早上"
                in 11..13 -> "中午"
                in 14..17 -> "下午"
                in 18..21 -> "晚上"
                else -> "深夜"
            }
            sb.appendLine("此刻：${now.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))}（$period）")
        }
        val recordedMeals = todayFoods.map { it.mealType }.distinct()
        val mealRows = listOf(MealType.BREAKFAST to "早餐", MealType.LUNCH to "午餐", MealType.DINNER to "晚餐")
        sb.appendLine(
            "已记录的餐次：" + mealRows.filter { it.first in recordedMeals }.joinToString("、") { it.second }.ifBlank { "无" } +
                "；还没记录：" + mealRows.filter { it.first !in recordedMeals }.joinToString("、") { it.second }.ifBlank { "无" }
        )
        sb.appendLine(
            if (todayEx.isEmpty()) "今天暂无专项运动记录"
            else "运动 ${todayEx.size} 次，合计 ${Format.kcal(todayEx.sumOf { it.kcal.toDouble() }.toFloat())} kcal（" +
                todayEx.take(6).joinToString("、") { it.exerciseName } + "）"
        )
        val todaySteps = todayActivity.filter { it.isDailyActivity }.sumOf { it.steps }
        if (todaySteps > 0) sb.appendLine("今天已记录 $todaySteps 步")
        // 今天的水和昨晚的睡眠也进摘要：模型不能一边看着「今天喝水 800ml」一边问「喝水了吗」
        val todayWater = runCatching { repo.waterDao.getAll().filter { it.date == today }.sumOf { it.amountMl } }.getOrDefault(0)
        val lastNight = runCatching { repo.sleepDao.byRange(today, today).maxByOrNull { it.id } }.getOrNull()
        sb.appendLine(if (todayWater > 0) "今天喝水 $todayWater ml" else "今天还没有喝水记录")
        sb.appendLine(
            if (lastNight == null) "昨晚没有睡眠记录"
            else "昨晚睡眠 ${Format.hm(lastNight.durationMinutes)}（${lastNight.sleepTime}–${lastNight.wakeTime}，质量 ${lastNight.quality}/5）"
        )
        // 今天的行程与饮食计划：生活助手要能顺口提到「下午三点开会」「晚饭计划吃什么」
        val agenda = runCatching { repo.agendaItemDao.byDate(today).filter { it.hidden == 0 } }.getOrDefault(emptyList())
        if (agenda.isNotEmpty()) {
            sb.appendLine("$today 行程（时间已过与已完成分开判断）：" + agenda.sortedBy { it.timeHhmm }.take(20).joinToString("；") {
                "${it.timeHhmm} ${it.title}（${ChatTimeContext.agendaStatus(today, it.timeHhmm, it.source == "custom" && it.done != 0, clockNow)}）" +
                    it.note.take(160).takeIf { note -> note.isNotBlank() }?.let { note -> "，备注：$note" }.orEmpty()
            })
        }
        val plannedMeals = runCatching { repo.plannedMealDao.byDate(today) }.getOrDefault(emptyList())
        if (plannedMeals.isNotEmpty()) {
            sb.appendLine("今日饮食计划：" + plannedMeals.groupBy { it.mealType }.map { (meal, list) ->
                "${MealType.label(meal)} " + list.joinToString("、") { it.foodName }
            }.joinToString("；"))
        }

        // ---- 近 7 天 ----
        val week = repo.foodRecordDao.byRange(weekAgo, today)
        val weekEx = repo.exerciseDao.byRange(weekAgo, today).filter { it.isWorkout }
        val weekWater = repo.waterDao.getAll().filter { it.date in weekAgo..today }
        val weekSleep = repo.sleepDao.byRange(weekAgo, today)
        sb.appendLine()
        sb.appendLine("【近 7 天（$weekAgo ~ $today）】")
        val days = RECENT_DAYS
        sb.appendLine(
            "按区间日历天数平均的已记录摄入 ${Format.kcal(week.sumOf { it.kcal.toDouble() }.toFloat() / days)} kcal（未记录日实际摄入未知），" +
                "日均运动 ${Format.kcal(weekEx.sumOf { it.kcal.toDouble() }.toFloat() / days)} kcal，" +
                "运动 ${weekEx.map { it.date }.distinct().size} 天"
        )
        // 逐日摄入，让模型能看出「哪天吃多了」这类模式
        val intakeByDate = week.groupBy { it.date }.mapValues { (_, l) -> l.sumOf { it.kcal.toDouble() }.toFloat() }
        sb.appendLine("逐日摄入：" + (0 until days).joinToString("，") { i ->
            val d = DateUtils.addDays(weekAgo, i)
            "${d.takeLast(5)} ${DietEvidenceContext.dayAmount(intakeByDate[d])}"
        })
        if (week.isNotEmpty()) {
            val top = ReportFoodNames.counts(week.map { it.foodName })
                .entries.sortedByDescending { it.value }.take(6)
            sb.appendLine("出现最多的食物：" + top.joinToString("、") { "${it.key}(${it.value}次)" })
        }
        sb.appendLine("日均喝水 ${Format.num(weekWater.sumOf { it.amountMl }.toFloat() / 1000f / days, 2)} L")
        if (weekSleep.isNotEmpty()) {
            sb.appendLine(
                "平均睡眠 ${Format.hm((weekSleep.sumOf { it.durationMinutes }.toFloat() / weekSleep.size).toInt())}，" +
                    "平均质量 ${Format.num(weekSleep.map { it.quality }.average().toFloat(), 1)}/5"
            )
        }

        // 体重趋势：**必须给**，否则「我这周为什么没掉秤」这种最常问的问题它答不了
        val weekBodies = repo.bodyDao.getAllAsc().filter { it.date in weekAgo..today }
        if (weekBodies.size >= 2) {
            val w0 = weekBodies.first().weightKg
            val w1 = weekBodies.last().weightKg
            sb.appendLine(
                "体重：${Format.weight(w0)}kg → ${Format.weight(w1)}kg（${"%.1f".format(w1 - w0)}kg，${weekBodies.size} 次记录）"
            )
        } else {
            sb.appendLine("体重：本时段体重记录不足 2 次，看不出趋势")
        }

        // ---- 本月开销 ----
        val monthManual = repo.expenseDao.byRange(monthStart, today, 0)
        val monthIncome = repo.expenseDao.byRange(monthStart, today, 1)
        val monthFoods = repo.foodRecordDao.byRange(monthStart, today)
        val monthFoodPrices = monthFoods.mapNotNull { it.price }
        val manualExpense = monthManual.sumOf { it.amount }
        val foodExpense = monthFoodPrices.sumOf { it }
        val expense = manualExpense + foodExpense
        val income = monthIncome.sumOf { it.amount }
        sb.appendLine()
        sb.appendLine("【本月 $monthStart ~ $today】")
        sb.appendLine(
            "支出 ¥${Format.money(expense)}，收入 ¥${Format.money(income)}，结余 ${Format.signedMoney(expense - income)}"
        )
        // ⚠️ 光给总额不够：用户问「钱花在哪了」问的就是**分类**，
        // 没有分类它会照实回答「没有记录」（实测踩过），而那是我的摘要缺东西、不是它不会答。
        val catMap = HashMap<String, Double>()
        monthManual.forEach { e ->
            val k = e.category?.takeIf { it.isNotBlank() } ?: "其他"
            catMap[k] = (catMap[k] ?: 0.0) + e.amount
        }
        monthFoods.filter { it.price != null }.forEach { r ->
            val k = r.expenseCategory?.takeIf { it.isNotBlank() } ?: "其他"
            catMap[k] = (catMap[k] ?: 0.0) + (r.price ?: 0.0)
        }
        if (catMap.isNotEmpty()) {
            val top = catMap.entries.sortedByDescending { it.value }.take(6)
            sb.appendLine("花在哪：" + top.joinToString("、") { "${it.key} ¥${Format.money(it.value)}" })
        }
        sb.appendLine("其中饮食相关 ¥${Format.money(foodExpense)}，手动记账 ¥${Format.money(manualExpense)}")
        // 最大的一笔，问「哪笔花得多」时用得上
        val biggestManual = monthManual.maxByOrNull { it.amount }?.let { e ->
            (e.note?.takeIf { n -> n.isNotBlank() } ?: (e.category ?: "开销")) to e.amount
        }
        val biggestFood = monthFoods.filter { it.price != null }
            .maxByOrNull { it.price ?: 0.0 }
            ?.let { it.foodName to (it.price ?: 0.0) }
        val biggest = listOfNotNull(biggestManual, biggestFood).maxByOrNull { it.second }
        if (biggest != null && biggest.second > 0.0) {
            sb.appendLine("单笔最大：${biggest.first} ¥${Format.money(biggest.second)}")
        }

        // ---- 打卡 ----
        val checkin = repo.checkinDao.getByDate(today)
        // observeBestStreak 是 Flow，要 first() 取值
        val best = runCatching { repo.checkinDao.observeBestStreak().first() }.getOrNull()
        sb.appendLine()
        sb.appendLine(
            "连续打卡 " + (checkin?.streakDays ?: 0) + " 天" +
                (if (checkin == null) "（今天还没记录，记录一次即算打卡）" else "")
        )
        if (best != null && best > 0) sb.appendLine("历史最高连续 $best 天")

        // ---- 其它模块：问什么都要能查到 ----
        sb.appendLine()
        sb.appendLine("【其它记录】")
        val stools = runCatching { repo.stoolDao.getAll() }.getOrDefault(emptyList())
        val todayStools = stools.filter { it.date == today }
        val lastStool = stools.maxByOrNull { it.date + it.timeHhmm }
        sb.appendLine(
            if (todayStools.isNotEmpty()) "今天排便 ${todayStools.size} 次（${todayStools.joinToString("、") { it.timeHhmm }}）"
            else "今天没有排便记录" + (lastStool?.let { "（最近 ${it.date}）" } ?: "")
        )
        val gymAll = runCatching { repo.gymCheckinDao.getAll() }.getOrDefault(emptyList())
        sb.appendLine(
            if (gymAll.any { it.date == today }) "今天已健身打卡"
            else "今天没有健身打卡" + (gymAll.maxByOrNull { it.date }?.let { "（最近 ${it.date}）" } ?: "")
        )
        val notes = runCatching { repo.noteDao.getAll() }.getOrDefault(emptyList())
        if (notes.isNotEmpty()) {
            val recentNotes = notes.sortedByDescending { it.date + it.createdAt }.take(3)
            sb.appendLine("最近笔记：" + recentNotes.joinToString("；") { n ->
                "${n.date} " + n.content.lineSequence().firstOrNull()?.take(18).orEmpty()
            })
        } else {
            sb.appendLine("笔记：没有记录")
        }
        val studyRecords = study?.let { runCatching { it.recordsByRangeOnce(weekAgo, today) }.getOrNull() }.orEmpty()
        sb.appendLine(
            if (studyRecords.isEmpty()) "学习：近 7 天没有记录"
            else "学习：今天 ${studyRecords.filter { it.date == today }.sumOf { it.minutes }} 分钟，" +
                "近 7 天 ${studyRecords.sumOf { it.minutes }} 分钟（${studyRecords.size} 条）"
        )
        // 经期 / 亲密属于敏感记录：只在用户问到时才放进摘要
        val askPeriod = listOf("经期", "月经", "姨妈", "周期", "安全期", "排卵", "生理期").any { question.contains(it) }
        if (askPeriod) {
            val periods = runCatching { repo.periodRecordDao.getAll() }.getOrDefault(emptyList())
            val lastPeriod = periods.maxByOrNull { it.date }
            sb.appendLine(
                if (lastPeriod == null) "生理期：没有记录"
                else "生理期：最近记录 ${lastPeriod.date}（${lastPeriod.flowCode}），共 ${periods.size} 天记录"
            )
        }
        if (listOf("亲密", "同房", "做爱", "性生活", "性行为").any { question.contains(it) }) {
            val intimacy = runCatching { repo.intimacyDao.observeByRange(monthStart, today).first() }.getOrDefault(emptyList())
            sb.appendLine(
                "性生活：本月 ${intimacy.size} 次" + (intimacy.maxByOrNull { it.date }?.let { "，最近 ${it.date}" } ?: "")
            )
        }

        // ---- 血糖 / 血压 / 体检档案 ----
        val recentSugars = runCatching { repo.bloodSugarDao.getAll().filter { it.date in weekAgo..today } }.getOrDefault(emptyList())
        if (recentSugars.isNotEmpty()) {
            val todaySugars = recentSugars.filter { it.date == today }
            val avgSugar = recentSugars.map { it.valueMmol }.average()
            val todayText = if (todaySugars.isNotEmpty()) {
                "今天 ${todaySugars.joinToString("、") { "${com.healthdiary.app.data.entity.BloodSugarSlot.of(it.slotCode).label} ${Format.num(it.valueMmol, 1)}" }} mmol/L；"
            } else ""
            sb.appendLine("血糖：${todayText}近 7 天 ${recentSugars.size} 次，均值 ${Format.num(avgSugar.toFloat(), 1)} mmol/L")
        }
        val recentBps = runCatching { repo.bloodPressureDao.byRange(weekAgo, today) }.getOrDefault(emptyList())
        if (recentBps.isNotEmpty()) {
            val lastBp = recentBps.last()
            val avgSys = recentBps.map { it.systolic }.average().toInt()
            val avgDia = recentBps.map { it.diastolic }.average().toInt()
            val hrPart = lastBp.heartRate?.let { "，心率 $it" } ?: ""
            sb.appendLine("血压：最近 ${lastBp.date} ${lastBp.systolic}/${lastBp.diastolic} mmHg$hrPart；近 7 天均值 $avgSys/$avgDia mmHg（${recentBps.size} 次）")
        }
        val recentExams = runCatching { repo.medicalExamDao.getAll().take(2) }.getOrDefault(emptyList())
        if (recentExams.isNotEmpty()) {
            val examLines = recentExams.joinToString("；") { exam ->
                val abnormals = com.healthdiary.app.data.entity.MedicalExamCodec.decode(exam.itemsJson)
                    .filter { it.isAbnormal }.take(3)
                    .joinToString("、") { "${it.name}${it.value}${it.unit}(${it.flag.label})" }
                "${exam.date} ${exam.title}" + if (abnormals.isNotBlank()) " 异常项：$abnormals" else "（无标红异常项）"
            }
            sb.appendLine("体检档案：$examLines")
        }

        // ---- 跨维度本地统计洞察 ----
        val crossInsights = runCatching {
            CrossMetricInsights.computeFromRepo(
                repo = repo,
                includePeriod = askPeriod,
                referenceDate = today,
                lookbackDays = 30
            )
        }.getOrDefault(emptyList())
        if (crossInsights.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("【跨维度数据规律（本机已核对）】")
            crossInsights.forEach { item ->
                sb.appendLine("- [${item.badge}] ${item.title}：${item.detail}")
            }
        }

        val stepDates = ((0 until RECENT_DAYS).map { DateUtils.addDays(today, -it) } +
            com.healthdiary.app.data.record.RecordDates.mentionedDates(question, referenceDate)).distinct().sorted()
        sb.appendLine()
        sb.appendLine("【步数记录】")
        sb.appendLine(stepsSummary(repo, stepDates))

        val periodDigest = runCatching {
            PeriodReportDigest.buildIfRequested(repo, energy, question, referenceDate)
        }.getOrDefault("")
        if (periodDigest.isNotBlank()) {
            sb.appendLine()
            sb.appendLine(periodDigest)
        }
        return sb.toString().trim()
    }

    internal suspend fun stepsSummary(repo: HealthRepository, dates: List<String>): String = dates.map { date ->
        val values = repo.exerciseDao.byRange(date, date).filter { it.isDailyActivity && it.steps > 0 }
        if (values.isEmpty()) "$date 未记录步数" else "$date ${values.sumOf { it.steps }}步"
    }.joinToString("\n")
}
