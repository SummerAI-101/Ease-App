package com.healthdiary.app.data.ai

import com.healthdiary.app.util.Format
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.data.nutrition.RecordedNutrition
import com.healthdiary.app.data.nutrition.focus

/** A missing food log is missing evidence, not evidence of fasting or spare calories. */
object DietEvidenceContext {
    private val allowanceQuestion = Regex("还能吃多少|还可以吃多少|还剩多少|剩余.*(?:热量|卡路里|额度)|(?:热量|卡路里|额度).*(?:剩余|剩下|还剩)|(?:摄入|热量).*(?:超标|超过)|(?:超标|超过).*(?:摄入|热量)")

    fun intake(recordCount: Int, kcal: Float, protein: Float, carb: Float, fat: Float): String =
        if (recordCount == 0) "今天暂无饮食记录，实际摄入未知；未记录不等于未进食，也不能判断额度宽裕。用户明确说尚未吃时，以用户说明为准，按正常一餐建议，不夸奖少吃。"
        else "已记录摄入 ${Format.kcal(kcal)} kcal（蛋白 ${Format.grams(protein)}g / 碳水 ${Format.grams(carb)}g / 脂肪 ${Format.grams(fat)}g）；仅代表已记录部分，不保证涵盖全部实际进食。"

    fun allowance(question: String, recordCount: Int, recordedKcal: Float, target: Float?): String? {
        if (!allowanceQuestion.containsMatchIn(question)) return null
        if (recordCount == 0) return "无法从空饮食记录确认实际剩余热量；不能把全天目标当成已核实的剩余额度，也不要催用户记账。"
        if (target == null || !target.isFinite() || target <= 0) return "目标摄入未确定，不能计算目标差额。"
        return "仅按已记录数据计算：目标 ${Format.kcal(target)} − 已记录 ${Format.kcal(recordedKcal)} = ${Format.kcal(target - recordedKcal)} kcal（负数表示已记录量超出目标）。这是记录口径的差额，不是已核实的实际剩余，也不是一餐建议量。"
    }

    fun dayAmount(recordedKcal: Float?): String =
        recordedKcal?.let { "已记录 ${Format.kcal(it)} kcal" } ?: "未记录，实际摄入未知"

    fun savedFoods(foods: List<FoodRecordEntity>): String = buildString {
        appendLine("【当前数据库已保存饮食，优先于小易旧回复和待确认草稿】")
        if (foods.isEmpty()) { append("无已保存饮食；不能据此断定没吃。"); return@buildString }
        foods.sortedWith(compareBy<FoodRecordEntity> { it.createdAt }.thenBy { it.id }).take(60).forEachIndexed { index, food ->
            appendLine("第${index+1}条：${food.date} ${com.healthdiary.app.util.MealType.label(food.mealType)}；${food.foodName.take(160)}；${Format.grams(food.grams)}g；${Format.kcal(food.kcal)}kcal；蛋白质 ${Format.grams(food.protein)}g / 碳水 ${Format.grams(food.carb)}g / 脂肪 ${Format.grams(food.fat)}g；${food.price?.let { "已记价格¥${Format.money(it)}" } ?: "价格未记录，不是零元"}。已保存，不可重复新增。")
        }
        if (foods.size > 60) appendLine("当天共${foods.size}条，此处仅展示前60条，不可把未展示的当作未记录。")
        appendLine("涉及搭配时，先结合整餐和当天已记录营养。${RecordedNutrition.total(foods).focus().periodAdvice}")
    }
}
