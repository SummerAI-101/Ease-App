package com.healthdiary.app.data.record

import android.util.Log
import com.healthdiary.app.util.isDailyActivity
import com.healthdiary.app.util.SOURCE_DAILY
import com.healthdiary.app.util.DAILY_ACTIVITY_LABEL
import kotlinx.coroutines.CancellationException
import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.SettingsStore
import com.healthdiary.app.data.StudyRepository
import com.healthdiary.app.data.entity.BodyRecordEntity
import com.healthdiary.app.data.entity.ExerciseRecordEntity
import com.healthdiary.app.data.entity.ExpenseEntryEntity
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.data.entity.GymCheckinEntity
import com.healthdiary.app.data.entity.HeightRecordEntity
import com.healthdiary.app.data.entity.NoteEntity
import com.healthdiary.app.data.entity.SleepNapEntity
import com.healthdiary.app.data.entity.SleepRecordEntity
import com.healthdiary.app.data.entity.StudyRecordEntity
import com.healthdiary.app.data.entity.StudySource
import com.healthdiary.app.data.entity.WaterLogEntity
import com.healthdiary.app.util.AgendaKind
import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.DateUtils

/**
 * 把确认过的草稿写进各自的表。
 *
 * 单独一个类、而不是散在 ViewModel 的 `when` 里，是因为**这是 AI 数据唯一能进库的地方**。
 * 集中在一处，才能一眼看完「模型能碰哪些表、每个字段写到哪里」——
 * 这也是「AI 不直接写库」这条设计唯一需要被反复审的位置。
 *
 * ## 哪些走仓库方法、哪些直接走 DAO
 *
 * 判据只有一条：**这一步有没有「不写在方法里就会漏掉」的副作用**。
 *
 * - 饮食 → `repo.recordFood`：它要在当天第一条饮食时维护连续打卡，绕开就漏了；
 * - 学习 → `StudyRepository.saveRecord`：它有「时长 > 0、内容非空」的校验，
 *   而且学习数据是**独立仓库**（见 `StudyRepository` 的类注释）；
 * - 行程 → `repo.addAgendaItem`：它要把类型收进 `AgendaKind.pickable`、盖 `source = custom`，
 *   直接 insert 会造出一行「长得像自动项、实际是自建项」的数据；
 * - 其余（开销 / 体重 / 喝水 / 步数 / 睡眠 / 小睡 / 身高 / 笔记 / 打卡）→ 直接走 DAO：
 *   它们各自的页面也是这么写的，多包一层仓库方法只会多一份要同步维护的签名。
 *
 * ## 和手动录入的一致性
 *
 * 同一种记录，不管从哪个入口进来，落到的列必须一样。这里有两处是**刻意对齐**的：
 * 饮食的 `price`/`expenseCategory`（对齐 `AddFoodViewModel` 和 `ScanFoodViewModel`），
 * 以及睡眠/小睡的时长（对齐 `SleepViewModel`，用同一个 `Calculations.sleepDurationMinutes`）。
 */
class RecordDraftWriter(
    private val repo: HealthRepository,
    private val settings: SettingsStore,
    /**
     * 学习记录**必须**走它，不能走 `repo`：知行的数据入口是独立仓库，
     * `HealthRepository` 里根本没有 study 的 DAO，而且学习记录的校验规则只有那一份
     * （`StudyRepository.validateRecord`）。
     */
    private val study: StudyRepository
) {

    /**
     * 逐条写入，返回**真的写进去了**那些的类型。
     *
     * 返回类型而不是条数：卡片要在确认之后把「哪几条进了库、哪几条没进」如实标出来，
     * 只给一个数字的话界面只能整体显示「已添加」，而用户明明看到有一条是灰的。
     *
     * **一条失败不影响其余**：用户确认了饮食 + 开销两件事，不该因为其中一条写不进去
     * 就两条都没了。失败的那条记进日志，其余照写。
     */
    suspend fun writeAll(drafts: List<RecordDraft>): List<RecordKind> =
        drafts.mapNotNull { d ->
            runCatching { write(d) }
                .onFailure { if (it is CancellationException) throw it; Log.w("EaseChatRecord", "写入失败 kind=${d.kind.wire}", it) }
                .getOrDefault(false)
                .let { if (it) d.kind else null }
        }

    /**
     * 返回是否真的写了。
     *
     * 校验不过（名字空着、时长 0、金额 0）返回 false 而不是静默吞掉——
     * 上层据此把这一条标成「没写进去」，用户才知道要回去补。
     *
     * ⚠️ **这里是最后一道闸**：`RecordDraft.warnings()` 已经在解析时把异常值的草稿取消勾选，
     * 但用户可以自己勾回来（那是他的明确选择，不该被推翻）。所以这一层只做
     * 「写不进去」的判断（空值、零值），**不再**做「看着不对」的判断。
     */
    internal suspend fun writeLinked(d: RecordDraft): RecordDraft {
        val draft = if (d.kind == RecordKind.WEIGHT) d.copy(weightTime = weightTime(d).orEmpty()) else d
        var recordId: Long?=null
        check(write(draft) { recordId=it }) { "内容不完整 请修改后重试" }
        val uid = when(d.kind) {
            RecordKind.EXPENSE -> recordId?.let { repo.expenseDao.byId(it)?.uid }.orEmpty()
            RecordKind.FOOD -> recordId?.let { repo.foodRecordDao.byId(it)?.uid }.orEmpty()
            else -> ""
        }
        return draft.copy(savedRecordId=recordId,savedRecordUid=uid)
    }

    private fun weightTime(d: RecordDraft): String? = hmOrEmpty(d.weightTime).takeIf { it.isNotEmpty() }
        ?: DateUtils.currentTime().takeIf { d.date == DateUtils.today() }

    internal suspend fun write(d: RecordDraft, onSaved: (Long) -> Unit = {}): Boolean {
        require(listOf(d.grams, d.kcal, d.protein, d.carb, d.fat, d.minutes, d.bodyWeightKg, d.weightKg, d.heightCm, d.waistCm, d.bodyFatPct).all { it.isFinite() } && d.amount.isFinite() && d.price.isFinite()) { "请填写有效数值" }
        require(runCatching { java.time.LocalDate.parse(d.date) }.isSuccess) { "请先选择记录日期" }
        require(d.userKcal == null || (d.userKcal.isFinite() && d.userKcal >= 0f)) { "请填写有效的卡路里" }
        return when (d.kind) {
        RecordKind.FOOD -> {
            if (d.priceUpdateUid.isNotBlank()) {
                val existing = repo.foodRecordDao.byRange(d.date, d.date).singleOrNull { it.uid == d.priceUpdateUid }
                    ?: throw IllegalArgumentException("原饮食记录已不存在，请重新核对")
                require(existing.price == d.priceBefore) { "原价格已发生变化，请重新核对后再更正" }
                require(d.price > 0.0) { "请填写有效价格" }
                repo.updateFood(existing.copy(price=d.price, expenseCategory=existing.expenseCategory ?: d.expenseCategoryOrDefault))
                onSaved(existing.id)
                return true
            }
            require(!d.nutritionMissing) { "营养数据尚未补全 请补充具体食物和份量后重新发送" }
            if (d.foodName.isBlank() || d.grams <= 0f) return false
            val savedId = repo.recordFood(
                FoodRecordEntity(
                    date = d.date,
                    mealType = d.mealType,
                    foodName = d.foodName,
                    grams = d.grams,
                    kcal = d.userKcal ?: d.kcal,
                    protein = d.protein,
                    carb = d.carb,
                    fat = d.fat,
                    // ⚠️ 带了价格的饮食记录**本身就是一条支出**（开销页把 `food_record.price`
                    // 当支出行读，见 `ExpensesViewModel`）。所以这里和 `RecordKind.EXPENSE`
                    // 是互斥的两条路，同一笔钱不能两条都产出——那条去重在上游
                    // `RecordIntent.filter` 里做，这样用户根本看不到那张重复的卡片。
                    price = d.price.takeIf { it > 0.0 },
                    expenseCategory = if (d.price > 0.0) d.expenseCategoryOrDefault else null
                )
            )
            onSaved(savedId)
            true
        }

        RecordKind.EXERCISE -> {
            if (d.exerciseName.isBlank() || d.minutes <= 0f) return false
            val weight = repo.currentMetricsOnce().weightKg
            repo.recordExercise(
                ExerciseRecordEntity(
                    date = d.date,
                    exerciseName = d.exerciseName,
                    minutes = d.minutes,
                    // 明确提供的消耗优先；没有提供才按体重和时长预估。
                    kcal = d.exerciseKcal(weight) ?: 0f
                )
            )
            true
        }

        RecordKind.EXPENSE -> {
            if (d.amount <= 0.0) return false
            val recordId=repo.expenseDao.insert(
                ExpenseEntryEntity(
                    date = d.date,
                    amount = d.amount,
                    // 「其他」是查询层的兜底值，不落库——和编辑弹窗里同一套处理
                    category = d.category?.takeIf { it != "其他" },
                    note = d.note?.takeIf { it.isNotBlank() },
                    createdAt = DateUtils.nowMillis()
                )
            )
            onSaved(recordId)
            true
        }

        RecordKind.STEPS -> {
            if (d.steps <= 0 && d.userKcal == null) return false
            val all = repo.exerciseDao.byRange(d.date, d.date).filter { it.isDailyActivity }
            val before = all.sumOf { it.steps }
            require(before == 0 || before == d.stepsBefore) { "当日步数已变更 请重新核对后确认" }
            require(all.count { it.steps > 0 } <= 1) { "当天有多条步数记录 请到运动页核对" }
            val existing = all.firstOrNull { it.steps > 0 } ?: all.firstOrNull()
            if (existing == null) repo.recordExercise(ExerciseRecordEntity(date = d.date, exerciseName = DAILY_ACTIVITY_LABEL,
                minutes = 0f, kcal = d.userKcal ?: 0f, steps = d.steps, source = SOURCE_DAILY))
            else repo.updateExercise(existing.copy(steps = d.steps.takeIf { it > 0 } ?: existing.steps,
                kcal = d.userKcal ?: existing.kcal, source = SOURCE_DAILY, exerciseName = DAILY_ACTIVITY_LABEL))
            check(repo.exerciseDao.byRange(d.date, d.date).filter { it.isDailyActivity }.sumOf { it.steps } ==
                (d.steps.takeIf { it > 0 } ?: existing?.steps ?: 0))
            true
        }

        RecordKind.WEIGHT -> {
            if (d.weightKg <= 0f) return false
            repo.bodyDao.insert(
                BodyRecordEntity(
                    date = d.date,
                    weightKg = d.weightKg,
                    timeHhmm = weightTime(d),
                    // 0 = 没量 → 存 null。写成 0 的话，体重趋势里会多出一个 0 cm 的腰围点
                    waistCm = d.waistCm.takeIf { it > 0f },
                    bodyFatPct = d.bodyFatPct.takeIf { it > 0f }
                )
            )
            true
        }

        RecordKind.WATER -> {
            if (d.waterMl <= 0) return false
            repo.waterDao.insert(
                WaterLogEntity(
                    date = d.date,
                    amountMl = d.waterMl,
                    drinkName = d.drinkName.takeIf { it.isNotBlank() } ?: "水",
                    caffeineMg = d.caffeineMg.coerceAtLeast(0),
                    createdAt = DateUtils.nowMillis()
                )
            )
            true
        }

        RecordKind.SLEEP -> {
            // 用户在卡片上改过的时刻要和模型给的一样过一遍归一化：卡片上的输入框只滤字符，
            // 「23:3」这种半成品是能存进草稿的，不归一化就会原样进库
            val sleep = hmOrEmpty(d.sleepTime)
            val wake = hmOrEmpty(d.wakeTime)
            // 两个时刻必须都在（`fromJson` 已经把坏值塌成空串，这里再挡一次：
            // 用户可以在卡片上把时间改成空的，那时候算出来的 0 分钟不该进库）
            if (sleep.isBlank() || wake.isBlank()) return false
            val minutes = Calculations.sleepDurationMinutes(sleep, wake)
            if (minutes <= 0) return false
            repo.sleepDao.insert(
                SleepRecordEntity(
                    date = d.date,
                    sleepTime = sleep,
                    wakeTime = wake,
                    quality = SleepQuality.of(d.quality),
                    durationMinutes = minutes
                )
            )
            true
        }

        RecordKind.NAP -> {
            val start = hmOrEmpty(d.napStart)
            val end = hmOrEmpty(d.napEnd)
            if (start.isBlank() || end.isBlank()) return false
            val minutes = Calculations.sleepDurationMinutes(start, end)
            if (minutes <= 0) return false
            repo.sleepNapDao.insert(
                SleepNapEntity(
                    date = d.date,
                    startTime = start,
                    endTime = end,
                    durationMinutes = minutes
                )
            )
            true
        }

        RecordKind.HEIGHT -> {
            if (d.heightCm <= 0f) return false
            repo.heightDao.insert(HeightRecordEntity(date = d.date, heightCm = d.heightCm))
            true
        }

        RecordKind.AGENDA -> {
            if (d.agendaTitle.isBlank()) return false
            val itemId = repo.addAgendaItem(
                date = d.date,
                title = d.agendaTitle,
                // 没定时间就补 09:00：`addAgendaItem` 的契约是「时间由调用方校验过再进来」，
                // 空串进库会变成一行渲染时才回落的行，而那一行在提醒调度那边读到的还是空串
                timeHhmm = hmOrEmpty(d.agendaTime).also { require(it.isNotBlank()) { "请先补充行程时间" } },
                note = "",
                type = agendaKindOf(d.agendaTitle)
            )
            // 用户说了「提醒我」才建提醒；写进表后由 AppContainer 的全量重排自动排 Alarm
            d.agendaReminderMin?.let { minutes ->
                repo.agendaReminderDao.upsert(
                    com.healthdiary.app.data.entity.AgendaReminderEntity(
                        com.healthdiary.app.data.entity.AgendaReminderEntity.forCustom(itemId),
                        minutes.coerceIn(0, 1440)
                    )
                )
            }
            true
        }

        RecordKind.STUDY -> {
            if (d.studyContent.isBlank() || d.studyMinutes <= 0) return false
            // 走仓库：校验（日期/时长/内容）和写入都在它那里，失败原因也只有一份
            study.saveRecord(
                StudyRecordEntity(
                    date = d.date,
                    minutes = d.studyMinutes,
                    content = d.studyContent,
                    source = StudySource.MANUAL
                )
            ).isSuccess
        }

        RecordKind.NOTE -> {
            if (d.noteContent.isBlank()) return false
            repo.noteDao.insert(
                NoteEntity(
                    date = d.date,
                    content = d.noteContent,
                    createdAt = DateUtils.nowMillis()
                )
            )
            true
        }

        RecordKind.GYM -> {
            // 一天一条，主键就是日期：重复确认同一句不会写出两行
            if (repo.gymCheckinDao.getByDate(d.date) == null) repo.gymCheckinDao.insert(GymCheckinEntity(date = d.date, createdAt = DateUtils.nowMillis()))
            true
        }

        RecordKind.BLOOD_SUGAR -> {
            if (d.bloodSugarMmol !in RecordDraft.MIN_BLOOD_SUGAR..RecordDraft.MAX_BLOOD_SUGAR) return false
            val slot = com.healthdiary.app.data.entity.BloodSugarSlot.of(d.bloodSugarSlot)
            val time = hmOrEmpty(d.bloodSugarTime).ifBlank {
                if (d.date == DateUtils.today()) DateUtils.currentTime() else slot.defaultTime
            }
            val savedId = repo.bloodSugarDao.insert(
                com.healthdiary.app.data.entity.BloodSugarRecordEntity(
                    date = d.date,
                    timeHhmm = time,
                    slotCode = slot.code,
                    valueMmol = d.bloodSugarMmol,
                    createdAt = DateUtils.nowMillis()
                )
            )
            onSaved(savedId)
            true
        }

        RecordKind.BLOOD_PRESSURE -> {
            if (d.systolic <= d.diastolic || d.systolic !in RecordDraft.MIN_SYSTOLIC..RecordDraft.MAX_SYSTOLIC || d.diastolic !in RecordDraft.MIN_DIASTOLIC..RecordDraft.MAX_DIASTOLIC) return false
            val time = hmOrEmpty(d.bpTime).ifBlank {
                if (d.date == DateUtils.today()) DateUtils.currentTime() else "08:00"
            }
            val hour = time.substringBefore(":").toIntOrNull() ?: 8
            val savedId = repo.bloodPressureDao.insert(
                com.healthdiary.app.data.entity.BloodPressureRecordEntity(
                    date = d.date,
                    timeHhmm = time,
                    systolic = d.systolic,
                    diastolic = d.diastolic,
                    heartRate = d.heartRate.takeIf { it in RecordDraft.MIN_HEART_RATE..RecordDraft.MAX_HEART_RATE },
                    periodCode = com.healthdiary.app.data.entity.BloodPressurePeriod.suggestForHour(hour).code,
                    createdAt = DateUtils.nowMillis()
                )
            )
            onSaved(savedId)
            true
        }
    }
    }

    companion object {
        /** 行程草稿没带时间时的落点。和行程页新建弹层的默认值一致（`AgendaScreen`） */
        const val DEFAULT_AGENDA_TIME = "09:00"

        /**
         * 从行程标题猜一个类别。
         *
         * 只认最明显的几个词，认不出就是 [AgendaKind.CUSTOM]（「自定义」）。
         * **刻意不猜 [AgendaKind.EXERCISE] 等三个系统类型**：那几个的完成状态要从
         * 别的表推导，猜错了用户点勾会「没反应且不报错」——这正是 `AgendaKind.pickable`
         * 把它们排除在外的理由，这里沿用同一条规则。
         */
        fun agendaKindOf(title: String): AgendaKind = when {
            listOf("跑", "健身", "运动", "瑜伽", "游泳", "骑车", "锻炼").any { title.contains(it) } ->
                AgendaKind.FITNESS
            listOf("学", "背单词", "看书", "读书", "复习", "上课", "作业", "刷题").any { title.contains(it) } ->
                AgendaKind.STUDY
            listOf("体检", "吃药", "复诊", "看病", "挂号", "疫苗").any { title.contains(it) } ->
                AgendaKind.HEALTH
            else -> AgendaKind.CUSTOM
        }
    }
}
