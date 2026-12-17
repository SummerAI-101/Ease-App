package com.healthdiary.app.ui.assessment

/** Local record counts, including private categories, never enter AI prompts. */
data class PersonaTrait(val kind: String, val title: String, val detail: String, val days: Int, val count: Int,
    val private: Boolean = false)

internal fun sportPersona(name: String): Pair<String, String> = when {
    listOf("瑜伽", "普拉提", "拉伸").any { it in name } -> "yoga" to "舒展频率"
    "跳绳" in name -> "rope" to "轻盈节拍"
    listOf("登山", "爬山", "徒步", "户外爬坡").any { it in name } -> "hike" to "山野步调"
    listOf("爬坡", "坡度", "坡走").any { it in name } -> "incline" to "坡度节奏"
    listOf("骑行", "骑车", "自行车", "单车").any { it in name } -> "cycling" to "单车微风"
    listOf("跑步", "晨跑", "夜跑", "慢跑").any { it in name } -> "exercise" to "微风步频"
    else -> "exercise" to "活力频率"
}

internal fun personaTraits(foodDays: Int, foodCount: Int, exerciseDays: Int, exerciseCount: Int,
    bodyDays: Int, sleepDays: Int, waterDays: Int, studyDays: Int, noteDays: Int, expenseDays: Int,
    stoolDays: Int, stoolCount: Int, intimacyDays: Int, intimacyCount: Int,
    exerciseNames: List<String> = emptyList()): List<PersonaTrait> = buildList {
    fun add(kind: String, title: String, days: Int, count: Int, noun: String, private: Boolean = false) {
        if (days > 0 && count > 0) add(PersonaTrait(kind, title, "${days}天 · ${count}次${noun}记录", days, count, private))
    }
    add("food", "三餐有味", foodDays, foodCount, "饮食")
    val sport = sportPersona(exerciseNames.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key.orEmpty())
    add(sport.first, sport.second, exerciseDays, exerciseCount, "运动")
    add("body", "轻盈轨迹", bodyDays, bodyDays, "体重")
    add("sleep", "好眠时刻", sleepDays, sleepDays, "睡眠")
    add("water", "清润日常", waterDays, waterDays, "饮水")
    add("study", "专注心流", studyDays, studyDays, "学习")
    add("notes", "生活切片", noteDays, noteDays, "手记")
    add("expense", "清爽账单", expenseDays, expenseDays, "记账")
    add("stool", "通畅日常", stoolDays, stoolCount, "如厕")
    add("intimacy", "心动时刻", intimacyDays, intimacyCount, "亲密", true)
}.sortedWith(compareByDescending<PersonaTrait> { it.days }.thenByDescending { it.count }.thenBy { it.kind })
