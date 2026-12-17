package com.healthdiary.app.util

import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.entity.ExercisePlanDoneEntity
import com.healthdiary.app.data.entity.ExercisePlanEntity
import com.healthdiary.app.data.entity.ExercisePlanItemEntity
import com.healthdiary.app.data.entity.ExerciseRecordEntity

/**
 * 某一天该做的一项运动——**来自启用中的运动计划**（`exercise_plan`）。
 *
 * 首页「今日运动计划」和「专属减肥计划」页的「今日运动」都渲染这一份数据。
 */
data class TodayPlanEntry(
    val planItemId: Long,
    val planName: String,
    val exerciseName: String,
    val met: Float,
    val minutes: Float,
    val kcal: Float,
    val done: Boolean
)

/**
 * 「今天的运动安排」的唯一口径。
 *
 * ⚠️ **这个文件存在的意义就是消灭两套数据**。以前「专属减肥计划」页有自己的运动待办
 * （存在 DataStore 的 `plan_today.todos`，勾选时又按 `date+名称+时长` 去 `exercise_record`
 * 里捞记录删），而首页读的是 Room 的 `exercise_plan`。同一个「今天该练什么」，
 * 两处各算各的：首页说快走、计划页说游泳，勾了一个另一个不动——
 * 表现就是「内容重复但数据对不上」，这是最伤信任的一类不一致。
 *
 * 现在两边都只能走这两个函数：一个算清单，一个改状态。**不要再在别处复制一份**。
 */
object TodayExercisePlan {

    /**
     * 某天该做哪些运动：启用计划里「每日」的全部条目 + 「一周」里那一天那一列。
     *
     * @param date      yyyy-MM-dd
     * @param weightKg  预估消耗用；拿不到就传 60（与仓库里其它地方的兜底一致）
     */
    fun entries(
        plans: List<ExercisePlanEntity>,
        items: List<ExercisePlanItemEntity>,
        done: List<ExercisePlanDoneEntity>,
        date: String,
        weightKg: Float
    ): List<TodayPlanEntry> {
        val weight = weightKg.takeIf { it > 0f } ?: 60f
        val doneIds = done.mapTo(HashSet()) { it.planItemId }
        val dow = DateUtils.dayOfWeek(date)
        val enabled = plans.filter { it.isEnabled }.associateBy { it.id }

        return items.asSequence()
            .filter { it.planId in enabled }
            .filter { item ->
                enabled[item.planId]?.let { p -> p.mode == PlanMode.DAY || item.dayOfWeek == dow } ?: false
            }
            .map { item ->
                TodayPlanEntry(
                    planItemId = item.id,
                    planName = enabled[item.planId]?.name ?: "",
                    exerciseName = item.exerciseName,
                    met = item.met,
                    minutes = item.minutes,
                    kcal = Calculations.exerciseKcal(item.met, weight, item.minutes),
                    done = item.id in doneIds
                )
            }
            // 做完的排到后面：清单的意义是「还剩什么没做」
            .sortedWith(compareBy<TodayPlanEntry> { it.done }.thenBy { it.planName }.thenBy { it.exerciseName })
            .toList()
    }

    /**
     * 勾选 / 取消勾选一项。
     *
     * 副作用**只有这一份**：勾选 = 写一条运动记录（计入当日消耗）+ 写计划打卡；
     * 取消 = 删掉那条运动记录 + 删打卡。首页和专属计划页共用，所以两边的勾选状态
     * 与当日运动热量永远一致。
     *
     * ⚠️ 取消时按 `date + 名称 + 时长` 找记录删，这是既有的匹配方式（`ExerciseDao.findRecord`）。
     * 同一天手动记过同名同时长的运动时可能删错那一条——已知限制，不在本次改动范围内。
     */
    suspend fun toggle(
        repo: HealthRepository,
        entry: TodayPlanEntry,
        date: String,
        weightKg: Float,
        checked: Boolean
    ) {
        val weight = weightKg.takeIf { it > 0f } ?: 60f
        if (checked) {
            repo.recordExercise(
                ExerciseRecordEntity(
                    date = date,
                    exerciseName = entry.exerciseName,
                    minutes = entry.minutes,
                    kcal = Calculations.exerciseKcal(entry.met, weight, entry.minutes)
                )
            )
            repo.exercisePlanDao.insertDone(
                ExercisePlanDoneEntity(planItemId = entry.planItemId, date = date)
            )
        } else {
            repo.exerciseDao.findRecord(date, entry.exerciseName, entry.minutes)
                ?.let { repo.deleteExercise(it) }
            repo.exercisePlanDao.deleteDone(
                ExercisePlanDoneEntity(planItemId = entry.planItemId, date = date)
            )
        }
    }
}
