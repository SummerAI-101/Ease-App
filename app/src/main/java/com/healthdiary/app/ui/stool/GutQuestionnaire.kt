package com.healthdiary.app.ui.stool

import com.healthdiary.app.data.entity.GutLevels
import com.healthdiary.app.data.entity.GutLevel

/** 一个选项。分数越高越接近「对肠道友好」的一端 */
data class GutOption(val label: String, val score: Int)

data class GutQuestion(
    val id: String,
    val text: String,
    val hint: String? = null,
    val options: List<GutOption>
)

/**
 * 肠道健康自评题库（**纯本地静态数据**，不上传、不参与任何 AI 流程）。
 *
 * ⚠️ 面向的是**大学生**这个受众，所以刻意不含孕产/生育史、以及任何需要
 * 「有伴侣 / 有孩子」才成立的问题——那些题目问了也答不上来，还会让人觉得
 * 这份问卷不是给自己做的。留下的都是这个人群真正会遇到的：饮食结构、
 * 饮水、外卖与油炸、排便习惯、久坐与运动、熬夜、压力、憋便。
 *
 * 结果只作参考，**不是医疗建议**。
 */
val GutQuestions: List<GutQuestion> = listOf(
    GutQuestion(
        "veg", "你吃蔬菜的频率",
        options = listOf(
            GutOption("几乎不吃", 0),
            GutOption("每天 1 份左右", 1),
            GutOption("每天 2 份以上", 2)
        )
    ),
    GutQuestion(
        "wholegrain", "吃粗粮 / 全谷物（燕麦、糙米、玉米、杂豆）的频率",
        options = listOf(
            GutOption("很少", 0),
            GutOption("每周几次", 1),
            GutOption("几乎每天", 2)
        )
    ),
    GutQuestion(
        "fruit", "吃水果的频率",
        options = listOf(
            GutOption("很少", 0),
            GutOption("每周几次", 1),
            GutOption("几乎每天", 2)
        )
    ),
    GutQuestion(
        "water", "每天喝水量（不含饮料）",
        options = listOf(
            GutOption("少于 1L", 0),
            GutOption("1~1.5L", 1),
            GutOption("1.5L 以上", 2)
        )
    ),
    GutQuestion(
        "frequency", "排便频率",
        options = listOf(
            GutOption("一周不到 3 次", 0),
            GutOption("一天超过 3 次", 1),
            GutOption("每 2~3 天一次", 1),
            GutOption("每天 1~3 次", 2)
        )
    ),
    GutQuestion(
        "straining", "排便时的感受",
        options = listOf(
            GutOption("经常很费力、要很久", 0),
            GutOption("偶尔费力", 1),
            GutOption("比较顺畅", 2)
        )
    ),
    GutQuestion(
        "bloating", "腹胀 / 胀气的频率",
        options = listOf(
            GutOption("几乎每天", 0),
            GutOption("每周几次", 1),
            GutOption("很少", 2)
        )
    ),
    GutQuestion(
        "takeout", "吃外卖 / 油炸食品的频率",
        options = listOf(
            GutOption("几乎每天", 0),
            GutOption("每周几次", 1),
            GutOption("很少", 2)
        )
    ),
    GutQuestion(
        "exercise", "运动频率（每次 30 分钟以上）",
        options = listOf(
            GutOption("几乎不运动", 0),
            GutOption("每周 1~2 次", 1),
            GutOption("每周 3 次以上", 2)
        )
    ),
    GutQuestion(
        "sleep", "平时的睡眠时长",
        options = listOf(
            GutOption("通常不足 6 小时", 0),
            GutOption("6~7 小时", 1),
            GutOption("7 小时以上", 2)
        )
    ),
    GutQuestion(
        "stress", "近期的压力水平",
        options = listOf(
            GutOption("经常很紧张", 0),
            GutOption("一般", 1),
            GutOption("比较放松", 2)
        )
    ),
    GutQuestion(
        "hold", "因为上课 / 考试 / 不方便而憋便",
        options = listOf(
            GutOption("经常", 0),
            GutOption("偶尔", 1),
            GutOption("基本不会", 2)
        )
    )
)

/** 满分（各题最高分之和）。新增题目时不用手改阈值 */
val GutMaxScore: Int = GutQuestions.sumOf { q -> q.options.maxOf { it.score } }

/**
 * 分数 → 档位。**按比例分档而不是写死绝对分**：
 * 以后往题库里加题、或删掉某题，阈值不用跟着重算。
 */
fun gutLevelFor(score: Int): GutLevel {
    val ratio = if (GutMaxScore > 0) score.toFloat() / GutMaxScore else 0f
    val code = when {
        ratio >= 0.75f -> "good"
        ratio >= 0.50f -> "fair"
        else -> "watch"
    }
    return GutLevels.first { it.code == code }
}
