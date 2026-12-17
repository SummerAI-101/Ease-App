package com.healthdiary.app.ui.notes

import android.content.Context
import androidx.annotation.ArrayRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.healthdiary.app.R
import kotlin.random.Random

/**
 * 5 个心情等级，从低落到特别开心。
 *
 * [level] 是**落库的值**（1..5），不是数组下标 —— `NoteEntity.moodLevel` 存的就是它。
 * 之所以不用 0 起头：0 要留给「没有心情」，而 `moodLevel` 是可空列，
 * `null` 才是「没选」，两者不能混。见 [byLevel]。
 */
enum class NoteMood(
    val level: Int,
    @StringRes val nameRes: Int,
    /** 本地本地 PNG 图标。没有对应的 `mascot_*_mood_*` 图片时用它，见 [NoteArt] */
    @DrawableRes val iconRes: Int,
    /** 预设短文案，见 [randomLine] */
    @ArrayRes val linesRes: Int
) {
    DOWN(1, R.string.note_mood_1, R.drawable.glyph_sentiment_very_dissatisfied, R.array.note_mood_1_lines),
    SAD(2, R.string.note_mood_2, R.drawable.glyph_sentiment_dissatisfied, R.array.note_mood_2_lines),
    CALM(3, R.string.note_mood_3, R.drawable.glyph_sentiment_neutral, R.array.note_mood_3_lines),
    HAPPY(4, R.string.note_mood_4, R.drawable.glyph_mood, R.array.note_mood_4_lines),
    ELATED(5, R.string.note_mood_5, R.drawable.glyph_sentiment_very_satisfied, R.array.note_mood_5_lines);

    companion object {
        /** 从低落到开心，界面按这个顺序排 */
        val all: List<NoteMood> = entries.toList()

        /**
         * 按等级取心情。
         *
         * ⚠️ `null` 和越界值一律回 `null`（「没选心情」），**不要兜到 [CALM]** ——
         * 那会把「用户当时没记」悄悄变成「用户当时很平静」，是一条编造出来的记录。
         */
        fun byLevel(level: Int?): NoteMood? = level?.let { l -> entries.firstOrNull { it.level == l } }
    }
}

/**
 * 随机挑一句该心情的预设文案。
 *
 * **纯本机字符串**：不联网、不走 AI、不调用任何服务 —— 这是需求里明确要求的，
 * 所以这里刻意没有 suspend、没有 IO。
 *
 * 取不到（数组被裁掉、语言包缺条目）时返回空串，调用方自行跳过那一行。
 */
fun NoteMood.randomLine(context: Context): String {
    val lines = context.resources.getStringArray(linesRes)
    if (lines.isEmpty()) return ""
    return lines[Random.nextInt(lines.size)]
}

/**
 * 按名找 drawable 的「可选素材」解析。
 *
 * ## 它存在的唯一理由
 *
 * 需求要求：如果 `res/drawable-nodpi/` 下**存在** `mascot_0_mood_1` .. `mascot_0_mood_5`，
 * 就优先显示这些图片，否则用本地 PNG 图标。也就是说这些图**现在不存在**，
 * 但将来会有 —— 所以代码不能写死 `R.drawable.mascot_0_mood_1`（那样今天根本编译不过）。
 * 只能按名字查。
 *
 * ## 两条硬约束
 *
 * 1. **查不到就是 0，不抛异常、不留占位框**。调用方看到 0 就退回本地 PNG 图标；
 *    心情图标随 App 一起打包。
 * 2. **必须缓存**。`getIdentifier` 是按名反射扫资源表，很慢；一周圆点条每次重组
 *    都会问 7 次，不缓存的话滚动时能明显掉帧。</br>
 *    缓存 key 只有资源名：同一个进程里资源表不会变，所以不需要带 Context。
 */
object NoteArt {

    private val cache = HashMap<String, Int>()

    /** 找不到返回 0（`@DrawableRes` 的「无」）。这是**预期路径**，不是错误路径 */
    @DrawableRes
    fun optional(context: Context, name: String): Int = cache.getOrPut(name) {
        context.resources.getIdentifier(name, "drawable", context.packageName)
    }

    /**
     * 某个小角色 + 某心情的图片。没图片（或没选心情）返回 0。
     *
     * [mascotId] 当前恒为 0（`NoteEntity.mascotId` 是预留列），
     * 但函数签名收它，将来接第二个角色时不用改调用点。
     */
    @DrawableRes
    fun mascotMood(context: Context, mascotId: Int, mood: NoteMood?): Int {
        // 「没选心情」没有对应的图片素材：素材只有 1..5。显示空心图标
        val m = mood ?: return 0
        return optional(context, "mascot_${mascotId}_mood_${m.level}")
    }
}
