package com.healthdiary.app.ui.assessment

import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.util.MealType
import com.healthdiary.app.data.nutrition.ReportFoodNames

/**
 * 周报 / 月报里的三块**客观统计**。
 *
 * ## 这个文件的规矩：只统计，不评价
 *
 * 这里输出的每一个数都必须是「记录里本来就有的东西」的直接汇总，
 * **不允许出现任何判断**——不说「偏多」「不健康」「建议」，也不生成任何因果结论。
 * 命名同样要中性：是「加餐记录 8 条」，不是「宵夜过多」。
 *
 * 理由：这些数据看的人自己会解读，而 App 一旦替他把「零食」和「体重上涨」
 * 连成一条线，就是在用统计口径讲一个它证明不了的故事。用户要的是原材料。
 */

/** 一个餐次的记录条数 */
data class MealShare(val meal: String, val label: String, val count: Int)

/**
 * 按餐次统计记录条数（早 / 午 / 晚 / 加餐）。
 *
 * ⚠️ 只能按**餐次**分，不能按钟点分：`food_record` 里根本没有「几点吃的」这个字段。
 * 界面上也不要写成「时间分布」暗示有具体时刻——那是我们没存的东西。
 * **四个餐次全部返回**（含 0 条的），否则柱状图会随数据长短不一、看不出「哪一档是空的」。
 */
fun mealSharesOf(foods: List<FoodRecordEntity>): List<MealShare> {
    val counts = foods.groupingBy { it.mealType }.eachCount()
    return MealType.all.map { m ->
        MealShare(meal = m, label = MealType.label(m), count = counts[m] ?: 0)
    }
}

/** 高频食物的一行 */
data class FrequentFood(val name: String, val count: Int)

/**
 * 吃得最多、但**不在计划候选池里**的食物，按次数倒序取前 [top] 个。
 *
 * 「不在候选池里」= 专属减肥计划当初压根不会推荐它（池子由食物库 / 自建食材 /
 * 食物本 / 常吃 / 自定义食物五路来源构成，见 `FoodCandidatePool`）。
 *
 * 按报告专用名称合并别名与份量写法。计划候选使用相同规则。
 * 每条记录计一次。候选池为空时不推断计划外食物。
 */
fun frequentOutsidePlan(
    foods: List<FoodRecordEntity>,
    planNames: Set<String>,
    top: Int = 5
): List<FrequentFood> {
    if (planNames.isEmpty() || foods.isEmpty()) return emptyList()
    val normalizedPlan = planNames.mapTo(HashSet()) { ReportFoodNames.key(it) }

    return foods
        .groupBy { ReportFoodNames.key(it.foodName) }
        .filterKeys { it.isNotBlank() && it !in normalizedPlan }
        .map { (_, list) ->
            // 显示名取**最早那条的原始写法**：用户自己怎么写的就怎么显示，
            // 归一化只用于比对，不该把「水煮蛋(1个)」改写成别的样子
            val display = list.minByOrNull { it.id }?.foodName?.trim().orEmpty()
            FrequentFood(display, list.size)
        }
        .filter { it.name.isNotBlank() }
        .sortedWith(compareByDescending<FrequentFood> { it.count }.thenBy { it.name })
        .take(top)
}

/**
 * 「当天有没有零食 / 饮品分类的记录」——只回答有没有，不回答多少。
 *
 * ⚠️ 用的是 `food_record.expenseCategory`（正餐 / 饮品 / 零食三选一），
 * 那是**用户在记账时自己选的分类**。App 里**没有「外卖」这个分类**，
 * 所以别把它写成「外卖」——那会是我们凭空加的语义。
 *
 * 返回有这些记录的日期集合，供体重折线在对应日期下标一个小点。
 * **只标点，不给结论**：同一天有零食记录又涨了体重，可能有关也可能无关，
 * 那是看的人自己判断的事。
 */
fun treatDaysOf(foods: List<FoodRecordEntity>): Set<String> =
    foods.filter { it.expenseCategory == TREAT_CATEGORY_SNACK || it.expenseCategory == TREAT_CATEGORY_DRINK }
        .mapTo(LinkedHashSet()) { it.date }

/** 记账分类里的「零食」 */
const val TREAT_CATEGORY_SNACK = "零食"

/** 记账分类里的「饮品」 */
const val TREAT_CATEGORY_DRINK = "饮品"
