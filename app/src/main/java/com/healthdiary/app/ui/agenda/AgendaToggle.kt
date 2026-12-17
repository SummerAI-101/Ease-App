package com.healthdiary.app.ui.agenda

import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.util.AgendaEntry
import com.healthdiary.app.util.AgendaKind
import com.healthdiary.app.util.TodayExercisePlan
import com.healthdiary.app.util.TodayPlanEntry
import kotlinx.coroutines.flow.first

/**
 * 勾选 / 取消一条行程 —— **全 App 唯一的实现**。
 *
 * 行程页（`AgendaViewModel.toggle`）和首页「今日计划」都要改这个状态。
 * 各写一份的话，两处对「体重能不能勾上」「打卡取消算不算断签」这些判断
 * 迟早会分岔，而且**不会报错**——只会表现成「首页勾了、行程页没勾」。
 *
 * ## 三个必须记住的规则
 *
 * 1. **先按 `source` 分派，再按类型分派。** 反过来的话，一条自建的运动项
 *    （`source=custom` 但 kind 碰巧是系统类型）会被路由进「写运动计划打卡」那条分支，
 *    `planItemId` 解析出来是 0，表现是点了没反应。
 * 2. **打卡可以双向**：勾上 = 写打卡记录，取消 = 删掉当天那条。
 *    ⚠️ 当天有饮食记录时，下次记饮食会把打卡重新点亮——这是刻意的（打卡是饮食的派生表）。
 * 3. **体重只能取消、不能凭空勾上**：勾上需要一条真实体重值，凭空造等于往趋势图里
 *    塞假数据。所以 `checked = true` 时这里什么都不做，由界面负责「跳去身体数据页记一笔」。
 */
suspend fun setAgendaChecked(
    repo: HealthRepository,
    date: String,
    /** 当天的运动计划条目（`TodayExercisePlan.entries`）。勾运动要用它换算消耗 */
    dayPlan: List<TodayPlanEntry>,
    weightKg: Float,
    entry: AgendaEntry,
    checked: Boolean
) {
    if (entry.completedByTime) return
    if (entry.isRecurring) {
        repo.agendaItemDao.find(entry.id)?.takeIf { it.date == date }
            ?.let { repo.setRecurringAgendaDone(it, checked) }
        return
    }
    // ---- 规则 1：自建项先走，不参与下面的类型分派 ----
    if (entry.isCustom) {
        // 查询限定在**当前查看的那一天**，避免碰到别的日期的同 id 行
        repo.agendaItemDao.byDate(date).firstOrNull { it.id == entry.id }
            ?.let { repo.setAgendaDone(it, checked) }
        return
    }

    when (entry.kind) {
        AgendaKind.EXERCISE -> {
            // 计划条目已经不在了（计划被改掉/停用）就勾不动，也不该崩
            val planEntry = dayPlan.firstOrNull { it.planItemId == entry.planItemId } ?: return
            TodayExercisePlan.toggle(repo, planEntry, date, weightKg, checked)
        }

        AgendaKind.CHECKIN ->
            if (checked) repo.checkInToday() else repo.cancelCheckInToday()

        // ---- 规则 3：只处理「取消」，勾上交给界面跳页 ----
        AgendaKind.WEIGHT -> if (!checked) {
            // 走仓库的删除（会写墓碑），不能直接 DAO 批量删——
            // 那样云端那份下次同步会「长回来」
            repo.bodyDao.observeAll().first()
                .filter { it.date == date }
                .forEach { repo.deleteBody(it) }
        }

        else -> Unit
    }
}
