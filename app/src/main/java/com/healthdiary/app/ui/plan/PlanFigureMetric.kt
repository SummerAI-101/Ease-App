package com.healthdiary.app.ui.plan

internal enum class PlanFigureMetric(val label: String, val unit: String) {
    CURRENT_WEIGHT("当前体重", "kg"), TARGET_WEIGHT("目标体重", "kg"),
    INTAKE("基础摄入", "kcal / 天"), DEFICIT("热量缺口", "kcal / 天"),
    WEEKS("预计周期", "周"), EXERCISE("运动参考", "kcal / 天");

    fun value(p: WeightLossPlan): Float = when(this) {
        CURRENT_WEIGHT -> p.currentWeight
        TARGET_WEIGHT -> p.targetWeight
        INTAKE -> p.targetIntake
        DEFICIT -> p.actualDeficit.toFloat()
        WEEKS -> p.weeks.toFloat()
        EXERCISE -> p.levelSetting.toFloat()
    }

    fun error(value: Float?, p: WeightLossPlan): String? {
        if (value == null || !value.isFinite()) return "请填写有效数字"
        if(this != CURRENT_WEIGHT && this != TARGET_WEIGHT && value % 1f != 0f) return "请填写整数"
        return when(this) {
            CURRENT_WEIGHT -> if(value !in 20f..300f) "请填写 20～300 kg" else null
            TARGET_WEIGHT -> if(value !in 30f..200f) "请填写 30～200 kg" else null
            INTAKE -> if(value < 1000f || p.tdeeInt-value !in 100f..800f)
                "可设置 ${maxOf(1000,p.tdeeInt-800)}～${p.tdeeInt-100} kcal，与每日缺口联动" else null
            DEFICIT -> if(value !in 100f..800f) "请填写 100～800 kcal" else null
            WEEKS -> if(value !in 1f..104f || value % 1f != 0f) "请填写 1～104 的整数周数" else null
            EXERCISE -> if(value !in listOf(0f,1f,3f)) "请选择运动强度" else null
        }
    }
}
