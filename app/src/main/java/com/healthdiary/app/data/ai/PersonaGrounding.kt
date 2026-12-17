package com.healthdiary.app.data.ai

/** Never let a generated label introduce a sport or habit absent from the source records. */
data class PersonaEvidence(
    val foodDays: Int = 0, val exerciseDays: Int = 0, val weightDays: Int = 0, val sleepDays: Int = 0,
    val exercises: List<String> = emptyList(), val foods: List<String> = emptyList()
)

object PersonaGrounding {
    private val sports = listOf(
        listOf("举铁", "撸铁", "哑铃", "杠铃", "负重训练"),
        listOf("力量训练", "抗阻", "力量频率"),
        listOf("跑步", "晨跑", "夜跑", "慢跑", "马拉松", "微风步频", "跑向微风"),
        listOf("骑行", "骑车", "自行车", "单车", "单车微风", "两轮漫游"),
        listOf("游泳", "蛙泳", "自由泳"),
        listOf("瑜伽", "普拉提", "舒展频率"),
        listOf("散步", "步行", "走路", "轻步日常", "轻步漫游"),
        listOf("爬坡", "坡度", "坡走", "坡度节奏", "爬山", "登山", "山野步调"),
        listOf("跳绳", "轻盈节拍", "踩拍轻跳"),
        listOf("羽毛球"), listOf("乒乓球"), listOf("网球"), listOf("篮球"),
        listOf("舞蹈", "跳舞", "跳操"), listOf("健身房")
    )
    private val foodClaims = listOf(listOf("奶茶", "茶饮"), listOf("咖啡", "拿铁", "美式"),
        listOf("炸鸡", "鸡腿"), listOf("蛋糕", "甜品"))
    private val bannedClichés = listOf(
        "有度", "履风", "听风", "知节", "起居有常", "初笺", "笃行",
        "追风人", "践行者", "收藏家", "观察家", "观察员", "行动官",
        "打卡人", "拾味人", "拾光人", "漫游者", "小能手", "日常派", "达人"
    )

    fun grounded(lines: List<String>, evidence: PersonaEvidence): List<String> {
        val label = lines.firstOrNull().orEmpty()
        val text = lines.joinToString(" ")
        val exerciseSource = evidence.exercises.joinToString(" ")
        val foodSource = evidence.foods.joinToString(" ")
        val hasTackySuffix = label.endsWith("人") || label.endsWith("者") || label.endsWith("家") ||
            label.endsWith("派") || label.endsWith("官") || label.endsWith("管家")
        val unsupported = sports.any { group -> group.any { it in text } && group.none { it in exerciseSource } } ||
            foodClaims.any { group -> group.any { it in text } && group.none { it in foodSource } } ||
            (evidence.sleepDays == 0 && listOf("睡眠", "早起", "熬夜", "作息").any { it in text }) ||
            (evidence.exerciseDays == 0 && listOf("运动", "健身", "锻炼").any { it in text }) ||
            bannedClichés.any { it in text } || hasTackySuffix
        return if (lines.size == 2 && label.length in 2..10 && !unsupported) lines else fallback(evidence)
    }

    fun fallback(e: PersonaEvidence): List<String> = when {
        e.foodDays > 0 && e.exerciseDays > 0 && e.sleepDays > 0 -> listOf("稳态节奏", "饮食、运动和睡眠都照顾到了，日常步调很稳。")
        e.exerciseDays > 0 && e.exercises.isNotEmpty() -> {
            val source = e.exercises.joinToString(" ")
            val name = when {
                listOf("爬坡", "坡度", "坡走").any { it in source } -> "坡度节奏"
                listOf("登山", "爬山", "徒步").any { it in source } -> "山野步调"
                listOf("散步", "步行", "走路").any { it in source } -> "轻步日常"
                listOf("跑步", "慢跑", "晨跑", "夜跑").any { it in source } -> "微风步频"
                listOf("骑行", "骑车", "单车", "自行车").any { it in source } -> "单车微风"
                listOf("瑜伽", "普拉提", "拉伸").any { it in source } -> "舒展频率"
                "跳绳" in source -> "轻盈节拍"
                listOf("哑铃", "杠铃", "力量", "抗阻").any { it in source } -> "力量频率"
                else -> "活力频率"
            }
            listOf(name, "这段时间有${e.exerciseDays}天运动记录，包含${e.exercises.first().take(10)}。")
        }
        e.foodDays > 0 -> listOf("三餐有味", "${e.foodDays}天的饮食记录，认真记下每一顿烟火。")
        e.weightDays > 0 -> listOf("轻盈轨迹", "留下${e.weightDays}天体重记录，慢慢看见自己的变化。")
        e.sleepDays > 0 -> listOf("好眠时刻", "${e.sleepDays}天睡眠记录，安稳接住每一段休息。")
        else -> listOf("生活切片", "故事刚开场，等你的日常再多一点。")
    }
}
