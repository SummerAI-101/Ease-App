package com.healthdiary.app.data

import com.healthdiary.app.data.dao.StudyDao
import com.healthdiary.app.data.entity.StudyPlanEntity
import com.healthdiary.app.data.entity.StudyRecordEntity
import com.healthdiary.app.data.entity.StudyReminderEntity
import com.healthdiary.app.data.entity.StudySource
import com.healthdiary.app.data.entity.StudyTimerEntity
import com.healthdiary.app.data.sync.nowMs
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.StudyStats
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

/**
 * 「知行」的数据入口。**独立于 `HealthRepository`**，不是从它里面长出来的一节。
 *
 * ## 为什么另起一个仓库而不是塞进 HealthRepository
 *
 * `HealthRepository` 已经 1200 多行、被饮食/运动/体重/报表/搭子各条线共同修改。
 * 学习模块和它们**没有任何数据交集**（需求明确：学习时长不进运动统计、
 * 学习记录不写进运动记录），塞进去只会让两边的改动互相踩。
 * 独立的仓库同时也是一道边界：这里碰不到 `exercise_*` / `food_*` 任何一张表。
 *
 * ## 写入路径都带校验
 *
 * [saveRecord] 和 [finishTimer] 都会挡下「时长为 0」「日期非法」这类输入并返回失败原因，
 * 而不是先乐观地让界面报成功、再悄悄丢掉数据（需求点名的那个坑）。
 */
class StudyRepository(private val db: AppDatabase) {

    private val dao: StudyDao = db.studyDao()

    // ------------------------------------------------------------------
    // 计划
    // ------------------------------------------------------------------

    val plans: Flow<List<StudyPlanEntity>> = dao.observePlans()

    fun plan(id: Long): Flow<StudyPlanEntity?> = dao.observePlan(id)

    suspend fun planOnce(id: Long): StudyPlanEntity? = dao.planById(id)

    suspend fun allPlansOnce(): List<StudyPlanEntity> = dao.allPlans()

    suspend fun createPlan(plan: StudyPlanEntity): Long = dao.insertPlan(plan)

    suspend fun updatePlan(plan: StudyPlanEntity) = dao.updatePlan(plan.copy(updatedAt = nowMs()))

    suspend fun setPlanPaused(id: Long, paused: Boolean) =
        dao.setPlanPaused(id, if (paused) 1 else 0, nowMs())

    /**
     * 删除计划：**先摘关联、再删计划**，最后顺手删掉它的「结束提醒」。
     *
     * ⚠️ 顺序不能反。先删计划的话，`detachRecordsOfPlan` 就再也找不到那批记录了
     * （`planId` 指向一个已经不存在的 id），历史学习记录会变成孤儿：
     * 界面上还能看到（不 join 计划表），但「按计划筛选」永远查不出它们。
     *
     * 记录本身**一条都不删**——学习成果是用户的，计划只是归属。
     */
    suspend fun deletePlan(id: Long) {
        val at = nowMs()
        dao.detachRecordsOfPlan(id, at)
        dao.deleteRemindersOfPlan(id)
        dao.deletePlan(id)
    }

    // ------------------------------------------------------------------
    // 记录
    // ------------------------------------------------------------------

    fun recordsByDate(date: String): Flow<List<StudyRecordEntity>> = dao.observeByDate(date)

    fun recordsByRange(from: String, to: String): Flow<List<StudyRecordEntity>> =
        dao.observeByRange(from, to)

    fun allRecords(): Flow<List<StudyRecordEntity>> = dao.observeAll()

    fun recordsOfPlan(planId: Long): Flow<List<StudyRecordEntity>> = dao.observeByPlan(planId)

    fun recentRecords(limit: Int): Flow<List<StudyRecordEntity>> = dao.observeRecent(limit)

    suspend fun recordsByRangeOnce(from: String, to: String): List<StudyRecordEntity> =
        dao.byRange(from, to)

    suspend fun record(id: Long): StudyRecordEntity? = dao.recordById(id)

    /**
     * 保存一条学习记录。**校验在写之前**，失败返回一句能读懂的中文原因。
     *
     * 校验的三条：日期格式、时长 > 0、内容非空。
     * 时长这一条是需求点名的（「学习时长必须大于零」）——0 分钟的记录进了库，
     * 统计里是一条什么也不贡献的行，日历上却会亮一个点，那是在骗人。
     */
    suspend fun saveRecord(record: StudyRecordEntity): Result<Long> {
        validateRecord(record)?.let { return Result.failure(IllegalArgumentException(it)) }
        return runCatching {
            if (record.id == 0L) dao.insertRecord(record)
            else {
                val old = dao.recordById(record.id)
                // 新建时刻不许被界面覆盖：编辑一条记录不该改它的 createdAt
                dao.updateRecord(record.copy(createdAt = old?.createdAt ?: record.createdAt, updatedAt = nowMs()))
                record.id
            }
        }
    }

    /**
     * 一次写多条（计时器跨日拆分用）。**要么都进去、要么都不进**：
     * 中间失败的话统计里会只多半天，用户对不上账。
     */
    suspend fun insertRecordsAtomically(records: List<StudyRecordEntity>): Result<Int> {
        if (records.isEmpty()) return Result.failure(IllegalArgumentException("没有要保存的内容"))
        records.forEach { validateRecord(it)?.let { msg -> return Result.failure(IllegalArgumentException(msg)) } }
        return runCatching {
            dao.insertRecords(records)
            records.size
        }
    }

    suspend fun deleteRecord(record: StudyRecordEntity) = dao.deleteRecord(record)

    /** 一条记录的校验。返回 null = 通过；否则是给用户看的原因 */
    fun validateRecord(record: StudyRecordEntity): String? = when {
        record.date.length != 10 -> "日期不对 · 请重新选择"
        record.minutes <= 0 -> "学习时长要大于 0 分钟"
        record.content.isBlank() -> "写一句这次学了什么吧"
        else -> null
    }

    // ------------------------------------------------------------------
    // 计时器
    // ------------------------------------------------------------------

    val timer: Flow<StudyTimerEntity?> = dao.observeTimer()

    suspend fun timerOnce(): StudyTimerEntity? = dao.timer()

    /**
     * 开一个新的计时。
     *
     * ⚠️ **先看有没有在跑的那一个**：需求要求「已有活动计时任务时再次点击开始应恢复原任务，
     * 而不是创建第二个」。这里直接返回已有的那行，调用方据此跳到计时页 ——
     * 这一条比「覆盖」安全：覆盖会把已经学掉的 25 分钟丢掉。
     */
    suspend fun startTimer(planId: Long, title: String, now: Long = nowMs()): StudyTimerEntity {
        dao.timer()?.let { if (it.saved == 0 && it.startedAt > 0) return it }
        val fresh = StudyTimerEntity(
            planId = planId,
            title = title,
            startedAt = now,
            startDate = DateUtils.today(),
            accumulatedMs = 0L,
            resumedAt = now,
            paused = 0,
            saved = 0
        )
        dao.upsertTimer(fresh)
        return fresh
    }

    /** 暂停：把当前这一段结算进 accumulatedMs，并把 resumedAt 清零（之后不再累计） */
    suspend fun pauseTimer(now: Long = nowMs()) {
        val t = dao.timer() ?: return
        if (t.paused == 1) return
        dao.upsertTimer(
            t.copy(
                accumulatedMs = t.accumulatedMs + (now - t.resumedAt).coerceAtLeast(0L),
                resumedAt = 0L,
                paused = 1
            )
        )
    }

    /** 继续：只把 resumedAt 设成现在，accumulatedMs 不动 */
    suspend fun resumeTimer(now: Long = nowMs()) {
        val t = dao.timer() ?: return
        if (t.paused == 0) return
        dao.upsertTimer(t.copy(resumedAt = now, paused = 0))
    }

    /** 有效学习毫秒：已结算的 + 当前这一段（暂停期间 resumedAt = 0，加进去是 0） */
    fun effectiveMs(timer: StudyTimerEntity, now: Long): Long =
        timer.accumulatedMs + if (timer.paused == 0 && timer.resumedAt > 0) {
            (now - timer.resumedAt).coerceAtLeast(0L)
        } else 0L

    /**
     * 结束计时：算出总时长 → 生成学习记录 → 标记已保存。
     *
     * ## 防重复保存
     *
     * 两条防线：
     * 1. [StudyTimerEntity.saved] 已经是 1 就直接返回失败 —— 「结束」按钮连点两下、
     *    或者确认页被系统重建后再次提交，都不会写出第二条记录；
     * 2. 保存成功后才把 `saved` 置 1（**先写记录、再改标记**）。
     *    反过来的话，中间失败就会留下一个「标记说存过了、其实没有」的计时器，
     *    那 40 分钟的学习再也找不回来。
     *
     * 跨午夜时 [StudyStats.splitAcrossDays] 会把时长按实际区间拆到各天，
     * 一次写多条 —— 不拆的话昨天学的那两个小时会全部记到今天，
     * 连续天数也会跟着错一天。
     */
    suspend fun finishTimer(
        now: Long,
        content: String,
        chapter: String,
        note: String,
        startedAtOverride: Long? = null
    ): Result<List<StudyRecordEntity>> {
        val t = dao.timer() ?: return Result.failure(IllegalStateException("没有正在进行的计时"))
        if (t.saved == 1) return Result.failure(IllegalStateException("这次计时已经保存过了"))
        val effective = effectiveMs(t, now)
        val minutes = (effective / 60000L).toInt()
        if (minutes <= 0) {
            return Result.failure(IllegalArgumentException("不足 1 分钟 · 这次先不计入记录"))
        }
        if (content.isBlank()) return Result.failure(IllegalArgumentException("写一句这次学了什么吧"))

        val startMs = startedAtOverride ?: t.startedAt
        val plan = if (t.planId != 0L) dao.planById(t.planId) else null
        val parts = StudyStats.splitAcrossDays(startMs, now, minutes)

        val records = parts.map { (date, mins) ->
            StudyRecordEntity(
                date = date,
                planId = t.planId,
                planName = plan?.name ?: t.title,
                category = plan?.category.orEmpty(),
                startHhmm = if (date == parts.first().first) DateUtils.hhmm(startMs) else "",
                endHhmm = if (date == parts.last().first) DateUtils.hhmm(now) else "",
                minutes = mins,
                content = content,
                chapter = chapter,
                note = note,
                source = StudySource.TIMER
            )
        }
        return runCatching {
            // ⚠️ **必须同一个事务**：分成两次独立写的话，Room 的失效通知可能分两趟发出来，
            // 首页的 combine(todayFlow, timerFlow) 就会有一瞬间同时看到
            // 「新记录已经在了」和「计时器还没标记 saved」—— 那一帧把同一段时长**算了两遍**，
            // 「今日已学」上会闪一下双倍的数字。
            db.withTransaction {
                dao.insertRecords(records)
                dao.upsertTimer(t.copy(saved = 1))
            }
            records
        }.recoverCatching { throw it }
    }

    /** 放弃这次计时（不留记录）。页面上是「不要了，直接丢掉」 */
    suspend fun discardTimer() = dao.clearTimer()

    // ------------------------------------------------------------------
    // 提醒
    // ------------------------------------------------------------------

    val reminders: Flow<List<StudyReminderEntity>> = dao.observeReminders()

    suspend fun enabledReminders(): List<StudyReminderEntity> = dao.enabledReminders()

    suspend fun saveReminder(reminder: StudyReminderEntity): Long =
        if (reminder.id == 0L) dao.insertReminder(reminder)
        else {
            dao.updateReminder(reminder.copy(updatedAt = nowMs()))
            reminder.id
        }

    suspend fun deleteReminder(reminder: StudyReminderEntity) = dao.deleteReminder(reminder)
}
