package com.healthdiary.app.util

import com.healthdiary.app.data.entity.ExerciseRecordEntity

/**
 * 「日常」记录：**不是一次锻炼**，是走了一整天 / 日常活动的那部分消耗。
 *
 * ## 为什么它和普通运动存在同一张表
 *
 * 它本来就在 `exercise_record` 里——「拍照记数据」当年就是这么写的，历史数据也在那儿，
 * 字段完全够用（`steps` 存步数、`kcal` 存日常消耗、`minutes` 恒为 0）。
 * 所以 2026-10-01 补回这个功能时**没有加表、没有加列、没有 Migration**：
 * 动 schema 要连带改同步层，而这件事的收益只是「判定更显式」，不值。
 *
 * 代价是判定要靠一个谓词而不是一个显式列，就是下面这个 [isDailyActivity]。
 */
const val SOURCE_DAILY = "daily"

/**
 * 旧「拍照记数据」（`MetricScanViewModel.SOURCE_METRIC`）写出的 source 标记。
 *
 * 那个入口 2026-10-01 随首页左滑面板一起没了（`Routes.METRIC_SCAN` 成了死路由），
 * 但**设备上的历史日常记录全是它**，所以它必须继续被认作日常——否则那批数据
 * 会突然变成「运动」，混进运动统计里。
 */
const val SOURCE_METRIC_IMPORT = "metric"

/**
 * 这条记录是不是「日常」。
 *
 * 三个分支覆盖三种来源，一条都不能少：
 * - `steps > 0` —— 实体注释里既有的语义：「> 0 表示这条记录代表一整天的走路步数，
 *   而不是一次运动，这种记录 minutes 恒为 0」。**历史 16 条日常记录全部命中这一支**
 *   （已核实：全表只有这 16 条 steps > 0），所以老数据不用迁移也不会漏。
 * - `source == "daily"` —— 运动页「日常」面板写出的新记录，覆盖「只填了消耗、没填步数」
 *   那种 steps 为 0 的情况。
 * - `source == "metric"` —— 旧截图导入。它在 `MetricScanViewModel` 里两步都会写：
 *   截图那条带 steps，但**手动填写那条允许留空步数**，会写出 steps=0 的记录。
 *
 * ⚠️ 现在没有任何写入路径会给一次真实锻炼塞 steps，所以这三个分支不会误伤。
 * **以后要是给普通运动加了「步数」输入，这个谓词就失效了**——那时应该加一个显式的
 * `kind` 列，而不是继续往这里堆条件。
 */
val ExerciseRecordEntity.isDailyActivity: Boolean
    get() = steps > 0 || source == SOURCE_DAILY || source == SOURCE_METRIC_IMPORT

/** 反过来：真正的一次锻炼。**所有「运动统计」都该用它筛**，别各自写 `steps <= 0` */
val ExerciseRecordEntity.isWorkout: Boolean
    get() = !isDailyActivity

/** 列表里那一行日常记录的名字。历史数据里有「运动消耗」「日常活动消耗」两个旧名字，统一显示成这个 */
const val DAILY_ACTIVITY_LABEL = "日常活动"
