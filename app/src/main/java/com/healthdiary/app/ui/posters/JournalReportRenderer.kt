package com.healthdiary.app.ui.posters

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.healthdiary.app.R
import com.healthdiary.app.data.fonts.BundledFonts
import com.healthdiary.app.ui.theme.MemberSkin
import com.healthdiary.app.util.AppCopy
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** 健康报告分享海报主题枚举（保持外部调用兼容，统一使用清爽无外框长图） */
internal enum class ReportPosterStyle(val label: String, val swatch: Long) {
    EDITORIAL("清爽票根", 0xFF52B771),
    AURORA("清爽票根", 0xFF52B771),
    JOURNAL("清爽票根", 0xFF52B771)
}

internal data class ReportPosterPalette(
    val paper: Int, val ink: Int, val muted: Int, val primary: Int, val accent: Int, val line: Int
) {
    companion object {
        val Default = ReportPosterPalette(
            0xFFFFFFFF.toInt(), 0xFF1D2220.toInt(), 0xFF6B7370.toInt(),
            0xFF4EB36C.toInt(), 0xFF34A89B.toInt(), 0xFFD8E0DC.toInt()
        )

        fun from(scheme: ColorScheme): ReportPosterPalette {
            val paper = ColorUtils.compositeColors(scheme.surface.toArgb(), scheme.background.copy(alpha = 1f).toArgb())
            val ink = scheme.onSurface.toArgb()
            fun readable(color: Int): Int {
                if (ColorUtils.calculateContrast(color, paper) >= 4.5) return color
                return (1..10).asSequence().map { ColorUtils.blendARGB(color, ink, it / 10f) }
                    .firstOrNull { ColorUtils.calculateContrast(it, paper) >= 4.5 } ?: ink
            }
            return ReportPosterPalette(
                paper, ink, readable(scheme.onSurfaceVariant.toArgb()),
                readable(scheme.primary.toArgb()), readable(scheme.tertiary.toArgb()), scheme.outlineVariant.toArgb()
            )
        }
    }
}

private fun foodUnit(food: EnergyFood): String = when (food) {
    EnergyFood.RICE -> "碗"
    EnergyFood.TEA -> "杯"
    EnergyFood.CAKE -> "块"
    EnergyFood.CHICKEN -> "份"
}

private fun shortDateLabel(iso: String): String {
    val parts = iso.split("-")
    if (parts.size < 3) return iso
    val m = parts[1].toIntOrNull() ?: return iso.drop(5)
    val d = parts[2].toIntOrNull() ?: return iso.drop(5)
    return "$m/$d"
}

private fun dayOfMonthLabel(iso: String): String {
    val parts = iso.split("-")
    return parts.getOrNull(2)?.toIntOrNull()?.toString() ?: iso.takeLast(2)
}

private fun chineseWeekdayLabel(iso: String): String {
    val parsed = runCatching { LocalDate.parse(iso) }.getOrNull() ?: return shortDateLabel(iso)
    return when (parsed.dayOfWeek) {
        DayOfWeek.MONDAY -> "周一"
        DayOfWeek.TUESDAY -> "周二"
        DayOfWeek.WEDNESDAY -> "周三"
        DayOfWeek.THURSDAY -> "周四"
        DayOfWeek.FRIDAY -> "周五"
        DayOfWeek.SATURDAY -> "周六"
        DayOfWeek.SUNDAY -> "周日"
    }
}

private fun formatDateRangeBanner(from: String, to: String): String {
    if (from == to) return from.drop(5).replace('-', '/')
    return "${from.drop(5).replace('-', '/')} - ${to.drop(5).replace('-', '/')}"
}

private fun <T> sampleAtMost(items: List<T>, limit: Int): List<T> {
    if (items.size <= limit || limit <= 1) return items
    return List(limit) { idx ->
        val pos = (idx * (items.size - 1).toFloat() / (limit - 1)).roundToInt().coerceIn(0, items.lastIndex)
        items[pos]
    }
}

/**
 * 为 Hero 副标题提炼更具情绪价值的 1-2 行短句：
 * 保留已有诗意 AI 评语，仅将干巴巴的纯计数型副标题（如“1天 · 2次运动记录”）或空文案升级为温暖短句。
 */
private fun resolveHeroSubtitle(rawNote: String?, personaTag: String, mood: ReportMood): String {
    val cleaned = rawNote?.trim().orEmpty()
    val isDryCounter = cleaned.isBlank() ||
        Regex("""^\d+\s*天\s*[·•\-]\s*\d+\s*次.*""").matches(cleaned) ||
        Regex("""^这段时间有\d+天.*记录.*""").matches(cleaned)
    if (!isDryCounter) return cleaned

    return when {
        "步频" in personaTag || "微风" in personaTag || "跑" in personaTag -> "迎着风往前迈步，每一次呼吸都在悄悄蓄力。"
        "坡" in personaTag || "山" in personaTag || "登" in personaTag -> "一步步往上走，好状态都在坚持的坡度里。"
        "单车" in personaTag || "骑" in personaTag -> "把烦恼甩在车轮后面，轻盈奔赴下一段风景。"
        "舒展" in personaTag || "瑜伽" in personaTag -> "在一呼一吸之间，把温柔和松弛还给身体。"
        "节拍" in personaTag || "跳绳" in personaTag -> "踩着自己的节奏起跳，轻盈感会慢慢累积。"
        mood == ReportMood.ACTIVITY -> "让汗水带走疲惫，每一次出发都在点亮更轻盈的自己。"
        mood == ReportMood.FOOD -> "认真吃好每一餐烟火，是送给身体最踏实的偏爱。"
        mood == ReportMood.REST -> "慢下来好好充个电，安稳的休息会接住所有忙碌。"
        else -> "不慌不忙地记录生活，时间会把每次认真酿成惊喜。"
    }
}

/**
 * 温暖、有陪伴感的明信片收尾寄语（减少干巴巴的数据重复罗列）。
 */
private fun composeWarmClosingMessage(data: ReportArtwork, weightDelta: Float, hasWeightTrend: Boolean): String {
    val activeDays = max(data.foodDays, data.exerciseDays)
    val opening = when {
        hasWeightTrend && weightDelta < -0.15f && data.exerciseDays > 0 ->
            "这一段日子，能明显感受到你在很认真地照顾自己。体重轻盈了一点，迈开腿流下的每一滴汗，也都在悄悄变成身体里的底气。"
        hasWeightTrend && weightDelta < -0.15f ->
            "你的节奏一直很稳，身体也在用更轻盈的状态回应你的耐心。那些看似平常的三餐和记录，其实都在默默发光。"
        data.exerciseDays >= 3 ->
            "哪怕生活再忙，你还是为自己留出了流汗和舒展的时间。这份说动就动的行动力，本身就特别了不起。"
        data.foodDays >= 4 ->
            "这一期你把日常饮食照顾得很用心，好好吃饭、慢慢感受身体的反馈，就是最温柔也最长久的自律。"
        activeDays > 0 ->
            "你已经把好习惯悄悄种进日常里啦，哪怕只有几天的小小坚持，也比什么都不做更靠近理想的自己。"
        else ->
            "全新的记录才刚刚翻开，不必追求一步到位，从下一杯温水或下一顿舒心的饭开始就好。"
    }
    val closing = when {
        data.waterMl >= data.days.coerceAtLeast(1) * 1400 ->
            "继续按自己舒服的步调往前走吧，累了就歇一歇，小易会一直陪你把每个平常日子过得闪闪发光。"
        data.exerciseDays > 0 ->
            "不用急着追赶任何标准，保持这份松弛又有力量的节奏，下一段旅程小易依然在这里陪着你。"
        else ->
            "偶尔松懈也没关系，照顾好情绪和胃口同样重要。接下来的一周，我们一起轻装前行。"
    }
    return "$opening$closing"
}

/**
 * 高清无外框「健康周报 / 月报 / 日报」分享长图：
 * - 纯净无外框全幅铺满（零外边距、零灰色外底盒），展示与导出分享完全一致；
 * - 1.5× Retina 超清光栅化（1620px 宽，自动封顶高度保护内存）+ 亚像素抗锯齿文字，缩放不糊；
 * - 运动记录自动按周期长度切换两种呈现：
 *   1) 短周期（<= 10 天）：点阵白卡 + 单列纵向时间轴 + 双色胶囊明细；
 *   2) 长周期（> 10 天）：点阵白卡 + 周一至周日 7 列月历网格 + 火苗标记与热量/时长/项目微标签。
 */
internal fun renderJournalReport(
    data: ReportArtwork,
    food: EnergyFood,
    context: Context,
    titleFont: String = BundledFonts.shareTitleId,
    bodyFont: String = BundledFonts.shareBodyId,
    @Suppress("UNUSED_PARAMETER") palette: ReportPosterPalette = ReportPosterPalette.Default,
    skin: MemberSkin? = null,
    @Suppress("UNUSED_PARAMETER") style: ReportPosterStyle = ReportPosterStyle.EDITORIAL
): Bitmap {
    val logicalW = 1080
    val cardL = 0f
    val cardR = logicalW.toFloat()
    val cardW = cardR - cardL
    val centerX = logicalW / 2f

    // 纯净通透色彩体系（零灰底外框，纯白全幅长海报）
    val cardBg = 0xFFFFFFFF.toInt()
    val gridLine = 0xFFF2F5F3.toInt()
    val perfDash = 0xFFD9E2DD.toInt()
    val bannerStart = 0xFF47B167.toInt()
    val bannerMid = 0xFF56BD75.toInt()
    val bannerEnd = 0xFF66C882.toInt()
    val ink = 0xFF1A211E.toInt()
    val bodyInk = 0xFF222222.toInt()
    val heroSubInk = 0xFF3A4641.toInt()
    val muted = 0xFF67716D.toInt()
    val faint = 0xFF8C9792.toInt()
    val green = 0xFF3FA35C.toInt()
    val greenTop = 0xFF86E29D.toInt()
    val teal = 0xFF279F93.toInt()
    val blue = 0xFF4A8FE2.toInt()

    // 运动详情点阵白卡色彩（对齐短周期时间轴 & 长周期月历设计）
    val exBoxBg = 0xFFFFFFFF.toInt()
    val exBoxBorder = 0xFFE6F0FA.toInt()
    val exBoxShadow = 0x164A8FE2
    val exDotMatrix = 0xFFEAF1F8.toInt()
    val timelineLineColor = 0xFFD2DCE6.toInt()
    val timelineDotColor = 0xFF5A6572.toInt()
    val timelinePillBg = 0xFFEAF3FE.toInt()
    val timelinePillNum = 0xFF448EE2.toInt()
    val timelinePillLabel = 0xFF3A4652.toInt()
    val calKcalBg = 0xFFFFF1DF.toInt()
    val calKcalText = 0xFFD9822B.toInt()
    val calDurBg = 0xFFE6F3FE.toInt()
    val calDurText = 0xFF3684D6.toInt()
    val calSportBg = 0xFFEEF4FC.toInt()
    val calSportText = 0xFF4E78B0.toInt()
    val flameOuter = 0xFFE85D3F.toInt()
    val flameInner = 0xFFFFBA42.toInt()

    val ribbonBg = 0xFF1A1F24.toInt()
    val ribbonText = 0xFFFFFFFF.toInt()
    val stampColor = 0xC85E8973.toInt()

    val mood = reportMood(data.tag, data.exerciseDays, data.foodDays, data.sleepMinutes)
    val sans = Typeface.create("sans-serif", Typeface.NORMAL)
    val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    val bold = Typeface.create("sans-serif-bold", Typeface.BOLD)
    val titleFace = BundledFonts.typeface(context, titleFont) ?: bold
    val titleBoldFace = runCatching { Typeface.create(titleFace, Typeface.BOLD) }.getOrDefault(bold)
    val paint = Paint(
        Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.DITHER_FLAG
    ).apply {
        hinting = Paint.HINTING_ON
    }

    fun setFont(size: Float, face: Typeface, spacing: Float = 0f, fakeBold: Boolean = false) {
        paint.textSize = size
        paint.typeface = face
        paint.letterSpacing = spacing
        paint.isFakeBoldText = fakeBold
    }

    fun wrap(value: String, size: Float, width: Float, face: Typeface, spacing: Float = 0f): List<String> {
        setFont(size, face, spacing)
        return AppCopy.forApp(value).trim().lines().flatMap { paragraph ->
            buildList {
                var rest = paragraph.trim()
                while (rest.isNotEmpty()) {
                    var count = paint.breakText(rest, true, width, null).coerceAtLeast(1)
                    if (count < rest.length && Character.isHighSurrogate(rest[count - 1])) {
                        count = if (count > 1) count - 1 else 2
                    }
                    add(rest.take(count))
                    rest = rest.drop(count).trimStart()
                }
            }
        }
    }

    // ---- 准备数据 ----
    val personaTag = data.tag?.takeIf { it.isNotBlank() } ?: when (mood) {
        ReportMood.ACTIVITY -> "活力频率"
        ReportMood.FOOD -> "三餐有味"
        ReportMood.REST -> "好眠时刻"
        ReportMood.CONSISTENCY -> "稳态节奏"
    }
    val personaNote = resolveHeroSubtitle(data.note, personaTag, mood)
    val noteLines = wrap(personaNote, 25.5f, 590f, medium).take(2)

    val ribbonTags = data.traitTags.ifEmpty {
        listOfNotNull(
            if (data.exerciseDays > 0) "坚持运动" else null,
            if (data.foodDays > 0) "认真饮食" else null,
            if (data.onTargetDays > 0) "热量达标" else null,
            if (data.waterMl > 0) "日常补水" else null
        ).ifEmpty { listOf("健康打卡", "稳步前行", "活力日常") }
    }.take(4)

    val weightPoints = sampleAtMost(data.weights, 7)
    val hasWeightCard = weightPoints.isNotEmpty()
    val weightDelta = if (weightPoints.size >= 2) weightPoints.last().second - weightPoints.first().second else 0f

    val dietBars = if (data.calories.size <= 7) data.calories else sampleAtMost(data.calories, 7)
    val hasDietCard = data.foodDays > 0 || dietBars.any { it.second > 0f }

    val hasExerciseCard = data.exerciseCount > 0 || data.exerciseDays > 0 || data.exerciseTotal > 0f || data.exerciseByDay.isNotEmpty()
    val useMonthlyCalendar = data.days > 10

    // ---- 运动明细盒坐标 ----
    val detailBoxL = cardL + 42f
    val detailBoxR = cardR - 42f
    val detailBoxW = detailBoxR - detailBoxL

    // ---- 模式一（短周期 <= 10 天）：单列点阵纵向时间轴 ----
    data class TimelinePill(val leadNum: String, val tailLabel: String, val width: Float)
    data class TimelineDayRow(
        val dateIso: String,
        val label: String,
        val lines: List<List<TimelinePill>>,
        val rowHeight: Float
    )

    val timelinePadL = 34f
    val timelinePadR = 28f
    val timelineDotXOffset = 10f
    val timelineLabelOffset = 34f
    val timelineFlowOffset = 128f
    val timelineFlowMaxW = (detailBoxW - timelinePadL - timelinePadR - timelineFlowOffset).coerceAtLeast(360f)
    val pillH = 48f
    val pillNumSize = 24f
    val pillLabelSize = 21.5f
    val pillPadH = 28f
    val pillHGap = 12f
    val pillVGap = 12f

    val sortedExerciseDays = data.exerciseByDay.entries.sortedBy { it.key }
    val exerciseTimelineRows: List<TimelineDayRow> = if (!useMonthlyCalendar) {
        sortedExerciseDays.map { (iso, summary) ->
            val rawPills = buildList<Pair<String, String>> {
                if (summary.entries.isNotEmpty()) {
                    summary.entries.forEach { entry ->
                        val cleanName = entry.name.trim()
                        when {
                            entry.steps > 0 && entry.minutes <= 0f -> {
                                val genericStep = cleanName.isBlank() || cleanName in setOf("步数", "步行", "走路", "散步")
                                val tail = if (genericStep) " 步数" else " 步/$cleanName"
                                add(entry.steps.toString() to tail)
                            }
                            entry.minutes > 0f -> {
                                val tail = if (cleanName.isNotBlank()) " 分钟/$cleanName" else " 分钟"
                                add(entry.minutes.roundToInt().toString() to tail)
                            }
                            entry.kcal > 0f -> {
                                val tail = if (cleanName.isNotBlank()) " kcal/$cleanName" else " kcal"
                                add(entry.kcal.roundToInt().toString() to tail)
                            }
                            cleanName.isNotBlank() -> add("" to cleanName)
                        }
                    }
                } else {
                    val primaryName = summary.names.firstOrNull()?.takeIf { it.isNotBlank() } ?: "运动"
                    when {
                        summary.minutes > 0f -> add(summary.minutes.roundToInt().toString() to " 分钟/$primaryName")
                        summary.kcal > 0f -> add(summary.kcal.roundToInt().toString() to " kcal/$primaryName")
                        else -> add("" to primaryName)
                    }
                    summary.names.drop(1).filter { it.isNotBlank() }.forEach { extra ->
                        add("" to extra)
                    }
                }
            }.ifEmpty { listOf("" to "已完成运动") }

            val measured = rawPills.map { (lead, tail) ->
                val leadW = if (lead.isNotEmpty()) {
                    setFont(pillNumSize, bold)
                    paint.measureText(AppCopy.forApp(lead))
                } else 0f
                val tailW = if (tail.isNotEmpty()) {
                    setFont(pillLabelSize, medium)
                    paint.measureText(AppCopy.forApp(tail))
                } else 0f
                val totalW = (leadW + tailW + pillPadH).coerceAtMost(timelineFlowMaxW)
                TimelinePill(lead, tail, totalW)
            }

            val lines = mutableListOf<MutableList<TimelinePill>>()
            var curLine = mutableListOf<TimelinePill>()
            var curX = 0f
            measured.forEach { pill ->
                val need = if (curLine.isEmpty()) pill.width else pillHGap + pill.width
                if (curLine.isNotEmpty() && curX + need > timelineFlowMaxW) {
                    lines.add(curLine)
                    curLine = mutableListOf(pill)
                    curX = pill.width
                } else {
                    curLine.add(pill)
                    curX += need
                }
            }
            if (curLine.isNotEmpty()) lines.add(curLine)

            val contentH = lines.size * pillH + (lines.size - 1).coerceAtLeast(0) * pillVGap
            val rowH = max(56f, contentH) + 28f
            val dayLabel = if (data.days <= 7) chineseWeekdayLabel(iso) else shortDateLabel(iso)
            TimelineDayRow(iso, dayLabel, lines, rowH)
        }
    } else emptyList()

    // ---- 模式二（长周期 > 10 天）：点阵 7 列月历网格 ----
    data class CalendarPill(val text: String, val bg: Int, val fg: Int)
    data class CalendarDayCell(
        val date: LocalDate?,
        val label: String,
        val hasWorkout: Boolean,
        val pills: List<CalendarPill>
    )
    data class CalendarWeekRow(
        val cells: List<CalendarDayCell>,
        val rowHeight: Float
    )

    val calHeaderH = 62f
    val calPadH = 18f
    val calColW = (detailBoxW - calPadH * 2f) / 7f
    val calPillH = 29f
    val calPillGap = 5.5f
    val calDayTopSpace = 44f

    val exerciseCalendarWeeks: List<CalendarWeekRow> = if (useMonthlyCalendar && hasExerciseCard) {
        val start = runCatching { LocalDate.parse(data.from) }.getOrNull()
        val end = runCatching { LocalDate.parse(data.to) }.getOrNull()
        if (start != null && end != null && !end.isBefore(start)) {
            val spansMultipleMonths = start.monthValue != end.monthValue || start.year != end.year
            val leadEmpty = start.dayOfWeek.value - 1 // MONDAY=1 -> 0
            val allCells = mutableListOf<CalendarDayCell>()
            repeat(leadEmpty) {
                allCells.add(CalendarDayCell(null, "", false, emptyList()))
            }
            var cur: LocalDate = start
            while (!cur.isAfter(end)) {
                val iso = cur.toString()
                val summary = data.exerciseByDay[iso]
                val dayLabel = if (spansMultipleMonths && cur.dayOfMonth == 1) {
                    "${cur.monthValue}/1"
                } else {
                    cur.dayOfMonth.toString()
                }
                val pills = if (summary != null) {
                    buildList {
                        if (summary.kcal > 0f) {
                            add(CalendarPill("${summary.kcal.roundToInt()}kcal", calKcalBg, calKcalText))
                        }
                        val totalSteps = summary.entries.sumOf { it.steps }
                        when {
                            summary.minutes > 0f -> add(CalendarPill("${summary.minutes.roundToInt()}分钟", calDurBg, calDurText))
                            totalSteps > 0 -> add(CalendarPill("${totalSteps}步", calDurBg, calDurText))
                        }
                        val distinctNames = summary.names
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                            .distinct()
                            .take(2)
                        distinctNames.forEach { n ->
                            add(CalendarPill(n, calSportBg, calSportText))
                        }
                    }
                } else emptyList()
                allCells.add(CalendarDayCell(cur, dayLabel, summary != null, pills))
                cur = cur.plusDays(1)
            }
            while (allCells.size % 7 != 0) {
                allCells.add(CalendarDayCell(null, "", false, emptyList()))
            }
            allCells.chunked(7).map { week ->
                val maxPills = week.maxOf { it.pills.size }
                val rowH = if (maxPills == 0) 64f else calDayTopSpace + maxPills * calPillH + (maxPills - 1) * calPillGap + 24f
                CalendarWeekRow(week, rowH)
            }
        } else emptyList()
    } else emptyList()

    // ---- 底部「小易 · 本期总结」温暖明信片文案 ----
    val closingText = if (data.adviceIsAi && data.advice.isNotEmpty()) {
        data.advice
            .map { it.trim().removePrefix("•").removePrefix("-").removePrefix("·").replace("**", "").trim() }
            .filter { it.isNotBlank() && !(it.startsWith("【") && it.endsWith("】")) }
            .joinToString(" ")
            .replace(Regex("\\s+"), " ")
            .ifBlank { composeWarmClosingMessage(data, weightDelta, weightPoints.size >= 2) }
    } else {
        composeWarmClosingMessage(data, weightDelta, weightPoints.size >= 2)
    }
    val summaryFontSize = 28.5f
    val summaryLineHeight = 48f
    val adviceLines = wrap(closingText, summaryFontSize, cardW - 116f, medium, spacing = 0.015f).take(8)

    // ---- 精确计算每段内容高度（零外框留白，纯粹内容） ----
    val heroBannerH = 104f
    val heroBodyH = 594f
    val heroCardH = heroBannerH + heroBodyH

    val weightCardH = if (hasWeightCard) (if (weightPoints.size >= 2) 556f else 306f) else 0f
    val dietCardH = if (hasDietCard) 574f else 0f

    val exerciseDetailBoxH = when {
        useMonthlyCalendar && exerciseCalendarWeeks.isNotEmpty() ->
            24f + calHeaderH + exerciseCalendarWeeks.sumOf { it.rowHeight.toDouble() }.toFloat() + 18f
        !useMonthlyCalendar && exerciseTimelineRows.isNotEmpty() ->
            32f + exerciseTimelineRows.sumOf { it.rowHeight.toDouble() }.toFloat() + 10f
        else -> 0f
    }
    val exerciseCardH = if (hasExerciseCard) {
        var h = 398f
        if (exerciseDetailBoxH > 0f) h += exerciseDetailBoxH + 22f
        h += 92f
        h
    } else 0f

    val aiCardH = 132f + adviceLines.size * summaryLineHeight + 68f

    data class CardSlot(val id: String, val height: Float)
    val slots = buildList {
        add(CardSlot("hero", heroCardH))
        if (hasWeightCard) add(CardSlot("weight", weightCardH))
        if (hasDietCard) add(CardSlot("diet", dietCardH))
        if (hasExerciseCard) add(CardSlot("exercise", exerciseCardH))
        add(CardSlot("ai", aiCardH))
    }

    val totalH = slots.sumOf { it.height.toDouble() }.toFloat()
    // 1.5× Retina 超清渲染（1620px 宽，高度自适应封顶 7600px），彻底告别糊图
    val renderScale = min(1.5f, 7600f / totalH.coerceAtLeast(1f)).coerceAtLeast(1f)
    val outW = (logicalW * renderScale).roundToInt()
    val outH = (totalH * renderScale).roundToInt()
    val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.scale(renderScale, renderScale)

    // ---- 绘图辅助函数 ----
    fun text(
        value: String,
        x: Float,
        y: Float,
        size: Float,
        color: Int,
        face: Typeface = sans,
        align: Paint.Align = Paint.Align.LEFT,
        spacing: Float = 0f,
        maxWidth: Float = 0f,
        fakeBold: Boolean = false
    ) {
        val clean = AppCopy.forApp(value)
        setFont(size, face, spacing, fakeBold)
        paint.style = Paint.Style.FILL
        paint.color = color
        paint.textAlign = align
        var out = clean
        if (maxWidth > 0f && paint.measureText(out) > maxWidth) {
            val ell = "…"
            val count = paint.breakText(out, true, (maxWidth - paint.measureText(ell)).coerceAtLeast(14f), null)
            out = out.take(count).trimEnd() + ell
        }
        canvas.drawText(out, x, y, paint)
        paint.isFakeBoldText = false
    }

    data class TextSpan(
        val text: String,
        val size: Float,
        val color: Int,
        val face: Typeface,
        val yOffset: Float = 0f,
        val fakeBold: Boolean = false
    )

    fun drawCenteredSpans(cx: Float, baselineY: Float, spans: List<TextSpan>, leadingWidth: Float = 0f): Float {
        val widths = spans.map { span ->
            setFont(span.size, span.face, fakeBold = span.fakeBold)
            paint.measureText(AppCopy.forApp(span.text))
        }
        val totalW = leadingWidth + widths.sum()
        val startX = cx - totalW / 2f
        var x = startX + leadingWidth
        spans.forEachIndexed { idx, span ->
            text(
                value = span.text,
                x = x,
                y = baselineY + span.yOffset,
                size = span.size,
                color = span.color,
                face = span.face,
                align = Paint.Align.LEFT,
                fakeBold = span.fakeBold
            )
            x += widths[idx]
        }
        return startX
    }

    fun decodeDrawable(resId: Int): Bitmap? = runCatching {
        val opts = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        BitmapFactory.decodeResource(context.resources, resId, opts)
    }.getOrNull()

    fun drawPicture(resId: Int, dst: RectF, alpha: Int = 255, roundRadius: Float = 0f) {
        val bmp = decodeDrawable(resId) ?: return
        val scale = min(dst.width() / bmp.width, dst.height() / bmp.height)
        val dw = bmp.width * scale
        val dh = bmp.height * scale
        val left = dst.centerX() - dw / 2f
        val top = dst.centerY() - dh / 2f
        val out = RectF(left, top, left + dw, top + dh)
        val prevAlpha = paint.alpha
        paint.alpha = alpha.coerceIn(0, 255)
        if (roundRadius > 0f) {
            canvas.save()
            val clip = Path().apply { addRoundRect(out, roundRadius, roundRadius, Path.Direction.CW) }
            canvas.clipPath(clip)
            canvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), out, paint)
            canvas.restore()
        } else {
            canvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), out, paint)
        }
        paint.alpha = prevAlpha
    }

    fun drawPerforation(y: Float) {
        paint.style = Paint.Style.STROKE
        paint.color = perfDash
        paint.strokeWidth = 2.0f
        paint.pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
        canvas.drawLine(cardL + 36f, y, cardR - 36f, y, paint)
        paint.pathEffect = null
        paint.style = Paint.Style.FILL
    }

    /** 绘制点阵白卡容器（供运动时间轴与运动月历共用） */
    fun drawDotMatrixContainer(rect: RectF) {
        paint.style = Paint.Style.FILL
        paint.color = exBoxBg
        paint.setShadowLayer(18f, 0f, 6f, exBoxShadow)
        canvas.drawRoundRect(rect, 24f, 24f, paint)
        paint.clearShadowLayer()

        canvas.save()
        val clip = Path().apply { addRoundRect(rect, 24f, 24f, Path.Direction.CW) }
        canvas.clipPath(clip)
        paint.color = exDotMatrix
        val dotStep = 24f
        var dy = rect.top + 18f
        while (dy < rect.bottom - 8f) {
            var dx = rect.left + 18f
            while (dx < rect.right - 8f) {
                canvas.drawCircle(dx, dy, 1.9f, paint)
                dx += dotStep
            }
            dy += dotStep
        }
        canvas.restore()

        paint.style = Paint.Style.STROKE
        paint.color = exBoxBorder
        paint.strokeWidth = 1.4f
        canvas.drawRoundRect(rect, 24f, 24f, paint)
        paint.style = Paint.Style.FILL
    }

    /** 精致矢量小火苗（月历运动打卡日标记） */
    fun drawFlameIcon(cx: Float, cy: Float, radius: Float = 8.5f) {
        val outer = Path().apply {
            moveTo(cx, cy - radius * 1.15f)
            cubicTo(cx + radius * 0.75f, cy - radius * 0.35f, cx + radius * 0.95f, cy + radius * 0.45f, cx, cy + radius * 0.95f)
            cubicTo(cx - radius * 0.95f, cy + radius * 0.45f, cx - radius * 0.75f, cy - radius * 0.35f, cx, cy - radius * 1.15f)
            close()
        }
        paint.style = Paint.Style.FILL
        paint.color = flameOuter
        canvas.drawPath(outer, paint)

        val inner = Path().apply {
            val ir = radius * 0.48f
            val iy = cy + radius * 0.22f
            moveTo(cx, iy - ir * 1.05f)
            cubicTo(cx + ir * 0.8f, iy - ir * 0.2f, cx + ir * 0.85f, iy + ir * 0.5f, cx, iy + ir * 0.95f)
            cubicTo(cx - ir * 0.85f, iy + ir * 0.5f, cx - ir * 0.8f, iy - ir * 0.2f, cx, iy - ir * 1.05f)
            close()
        }
        paint.color = flameInner
        canvas.drawPath(inner, paint)
    }

    /** 立体高光徽章 */
    fun drawPolishedMedal(cx: Float, cy: Float, topColor: Int, botColor: Int, coreColor: Int) {
        val outer = Path().apply {
            moveTo(cx, cy - 36f)
            lineTo(cx + 32f, cy - 19f)
            lineTo(cx + 28f, cy + 16f)
            quadTo(cx, cy + 38f, cx, cy + 38f)
            quadTo(cx, cy + 38f, cx - 28f, cy + 16f)
            lineTo(cx - 32f, cy - 19f)
            close()
        }
        val midColor = ColorUtils.blendARGB(topColor, botColor, 0.45f)
        paint.style = Paint.Style.FILL
        paint.shader = LinearGradient(
            cx - 22f, cy - 36f, cx + 24f, cy + 38f,
            intArrayOf(topColor, midColor, botColor),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )
        paint.setShadowLayer(13f, 0f, 6f, ColorUtils.setAlphaComponent(botColor, 96))
        canvas.drawPath(outer, paint)
        paint.clearShadowLayer()
        paint.shader = null

        canvas.save()
        canvas.clipPath(outer)
        paint.shader = LinearGradient(
            cx - 24f, cy - 36f, cx + 14f, cy + 8f,
            intArrayOf(0x66FFFFFF, 0x1AFFFFFF, 0x00FFFFFF),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(cx - 36f, cy - 38f, cx + 36f, cy + 6f, paint)
        paint.shader = null
        canvas.restore()

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.6f
        paint.shader = LinearGradient(
            cx, cy - 36f, cx, cy + 38f,
            0xE6FFFFFF.toInt(), 0x55FFFFFF, Shader.TileMode.CLAMP
        )
        canvas.drawPath(outer, paint)
        paint.shader = null

        paint.style = Paint.Style.FILL
        val coreLight = ColorUtils.blendARGB(coreColor, 0xFFFFFFFF.toInt(), 0.28f)
        val coreDark = ColorUtils.blendARGB(coreColor, 0xFF000000.toInt(), 0.14f)
        paint.shader = RadialGradient(
            cx - 4f, cy - 4f, 19f,
            intArrayOf(coreLight, coreColor, coreDark),
            floatArrayOf(0f, 0.65f, 1f),
            Shader.TileMode.CLAMP
        )
        paint.setShadowLayer(5f, 0f, 2.5f, 0x44000000)
        canvas.drawCircle(cx, cy + 1f, 16.5f, paint)
        paint.clearShadowLayer()
        paint.shader = null

        val star = Path().apply {
            val r = 10.5f
            val ir = 4.4f
            for (i in 0 until 10) {
                val ang = Math.toRadians(-90.0 + i * 36.0)
                val rad = if (i % 2 == 0) r else ir
                val px = cx + (cos(ang) * rad).toFloat()
                val py = cy + 1f + (sin(ang) * rad).toFloat()
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        paint.color = 0xFFFFFFFF.toInt()
        paint.setShadowLayer(3f, 0f, 1.5f, 0x33000000)
        canvas.drawPath(star, paint)
        paint.clearShadowLayer()
    }

    fun drawSectionHeader(cardTop: Float, title: String, iconKind: String, badgeTop: Int, badgeBot: Int, badgeCore: Int) {
        val headerY = cardTop + 66f
        setFont(32f, bold)
        val tw = paint.measureText(title)
        val iconSize = 26f
        val startX = centerX - (tw + iconSize + 12f) / 2f

        val ix = startX + iconSize / 2f
        val iy = headerY - 10f
        paint.color = ink
        paint.style = Paint.Style.FILL
        when (iconKind) {
            "weight" -> {
                canvas.drawCircle(ix, iy - 9f, 4.4f, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 3f
                paint.strokeCap = Paint.Cap.ROUND
                canvas.drawLine(ix - 8f, iy - 2f, ix + 8f, iy - 2f, paint)
                canvas.drawLine(ix, iy - 2f, ix, iy + 6f, paint)
                canvas.drawLine(ix - 5f, iy + 12f, ix, iy + 5f, paint)
                canvas.drawLine(ix + 5f, iy + 12f, ix, iy + 5f, paint)
                paint.style = Paint.Style.FILL
            }
            "diet" -> {
                canvas.drawCircle(ix, iy + 2f, 10f, paint)
                paint.color = cardBg
                canvas.drawCircle(ix + 3f, iy - 1f, 3f, paint)
                paint.color = ink
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2.6f
                canvas.drawLine(ix, iy - 12f, ix + 4f, iy - 8f, paint)
                paint.style = Paint.Style.FILL
            }
            "exercise" -> {
                canvas.drawCircle(ix + 3f, iy - 9f, 4f, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 3f
                paint.strokeCap = Paint.Cap.ROUND
                canvas.drawLine(ix - 6f, iy - 1f, ix + 6f, iy - 3f, paint)
                canvas.drawLine(ix + 1f, iy - 2f, ix - 3f, iy + 6f, paint)
                canvas.drawLine(ix - 3f, iy + 6f, ix - 9f, iy + 11f, paint)
                canvas.drawLine(ix - 2f, iy + 4f, ix + 7f, iy + 11f, paint)
                paint.style = Paint.Style.FILL
            }
        }
        text(title, startX + iconSize + 12f, headerY, 32f, ink, bold)
        drawPolishedMedal(cardR - 84f, cardTop + 62f, badgeTop, badgeBot, badgeCore)
    }

    fun drawFiveFoodIcons(centerXRow: Float, centerYRow: Float, portions: Float) {
        val iconRes = energyFoodIllustration(food)
        val iconSize = 48f
        val gap = 14f
        val totalW = iconSize * 5 + gap * 4
        val startL = centerXRow - totalW / 2f
        val litCount = when {
            portions <= 0f -> 0
            portions >= 5f -> 5
            else -> ceil(portions.toDouble()).toInt().coerceIn(1, 5)
        }
        for (i in 0 until 5) {
            val l = startL + i * (iconSize + gap)
            val dst = RectF(l, centerYRow - iconSize / 2f, l + iconSize, centerYRow + iconSize / 2f)
            drawPicture(iconRes, dst, alpha = if (i < litCount) 255 else 68)
        }
    }

    /** 复古盖章质感圆形认证印章 */
    fun drawVintageStamp(cx: Float, cy: Float) {
        canvas.save()
        canvas.rotate(-14f, cx, cy)

        paint.style = Paint.Style.FILL
        paint.color = ColorUtils.setAlphaComponent(stampColor, 18)
        canvas.drawCircle(cx, cy, 69f, paint)

        paint.style = Paint.Style.STROKE
        paint.color = stampColor
        paint.strokeWidth = 3.8f
        canvas.drawCircle(cx, cy, 69f, paint)
        paint.strokeWidth = 1.4f
        canvas.drawCircle(cx, cy, 62f, paint)
        paint.strokeWidth = 1.6f
        paint.pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f)
        canvas.drawCircle(cx, cy, 55f, paint)
        paint.pathEffect = null

        paint.strokeWidth = 1.5f
        canvas.drawLine(cx - 46f, cy - 13f, cx + 46f, cy - 13f, paint)
        canvas.drawLine(cx - 46f, cy + 16f, cx + 46f, cy + 16f, paint)
        paint.style = Paint.Style.FILL

        text("★ EASE ★", cx, cy - 22f, 14f, stampColor, bold, Paint.Align.CENTER, spacing = 0.14f)
        text("健康生活认证", cx, cy + 8f, 16.5f, stampColor, bold, Paint.Align.CENTER, fakeBold = true)
        text("WELLNESS", cx, cy + 35f, 12.5f, stampColor, medium, Paint.Align.CENTER, spacing = 0.14f)

        paint.color = ColorUtils.setAlphaComponent(cardBg, 140)
        val specks = arrayOf(
            -44f to -46f, 38f to -52f, -58f to 10f, 56f to -18f,
            -26f to 58f, 44f to 42f, 14f to -64f, -62f to -22f,
            -12f to -14f, 30f to 16f, -38f to 15f, 60f to 22f
        )
        specks.forEachIndexed { idx, (ox, oy) ->
            canvas.drawCircle(cx + ox, cy + oy, if (idx % 2 == 0) 2.2f else 1.5f, paint)
        }
        canvas.restore()
    }

    // ---- 1. 全幅纯白画布（零灰底外框，零底部多余边框） ----
    canvas.drawColor(cardBg)

    var cursorY = 0f

    slots.forEachIndexed { slotIdx, slot ->
        val rect = RectF(cardL, cursorY, cardR, cursorY + slot.height)

        when (slot.id) {
            // =================================================================
            // 卡 1：顶部翠绿方格横幅 + Hero 人格主标题 + 复古印章 + 大插画 + 右贴边标签
            // =================================================================
            "hero" -> {
                canvas.save()
                canvas.clipRect(rect)

                val bodyTop = rect.top + heroBannerH
                paint.style = Paint.Style.STROKE
                paint.color = gridLine
                paint.strokeWidth = 1.4f
                val step = 30f
                var gx = cardL + step
                while (gx < cardR) {
                    canvas.drawLine(gx, bodyTop, gx, rect.bottom, paint)
                    gx += step
                }
                var gy = bodyTop + step
                while (gy < rect.bottom) {
                    canvas.drawLine(cardL, gy, cardR, gy, paint)
                    gy += step
                }
                paint.style = Paint.Style.FILL

                paint.shader = LinearGradient(
                    0f, bodyTop, 0f, bodyTop + 110f,
                    intArrayOf(0x205AC478, 0x0A5AC478, 0x00FFFFFF),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(cardL, bodyTop, cardR, bodyTop + 110f, paint)
                paint.shader = null

                val bannerRect = RectF(cardL, rect.top, cardR, bodyTop)
                paint.shader = LinearGradient(
                    cardL, rect.top, cardR, bodyTop,
                    intArrayOf(bannerStart, bannerMid, bannerEnd),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(bannerRect, paint)
                paint.shader = null

                paint.style = Paint.Style.STROKE
                paint.color = 0x1DFFFFFF
                paint.strokeWidth = 1.3f
                var bgx = cardL + 26f
                while (bgx < cardR) {
                    canvas.drawLine(bgx, rect.top, bgx, bodyTop, paint)
                    bgx += 26f
                }
                var bgy = rect.top + 26f
                while (bgy < bodyTop) {
                    canvas.drawLine(cardL, bgy, cardR, bgy, paint)
                    bgy += 26f
                }
                paint.style = Paint.Style.FILL

                val titleText = data.title.ifBlank { "健康周报" }
                text(titleText, cardL + 44f, rect.top + 66f, 34f, 0xFFFFFFFF.toInt(), bold)
                setFont(34f, bold)
                val titleW = paint.measureText(AppCopy.forApp(titleText))
                text(formatDateRangeBanner(data.from, data.to), cardL + 44f + titleW + 16f, rect.top + 64f, 22f, 0xEEFFFFFF.toInt(), medium)

                setFont(30f, bold)
                val brandW = paint.measureText("Ease")
                val brandRight = cardR - 44f
                text("Ease", brandRight, rect.top + 65f, 30f, 0xFFFFFFFF.toInt(), bold, Paint.Align.RIGHT)
                val logoSize = 44f
                val logoL = brandRight - brandW - 12f - logoSize
                val logoT = rect.top + (heroBannerH - logoSize) / 2f
                val logoRect = RectF(logoL, logoT, logoL + logoSize, logoT + logoSize)
                val logoRadius = logoSize * 0.24f
                // 使用与全应用一致的正式品牌图标 ease_brand_icon（避免 ic_launcher_fg 自适应前景的边缘拉伸条纹），
                // 并轻微内切外缘 + 柔影白描边，在翠绿顶栏上利落清晰。
                decodeDrawable(R.drawable.ease_brand_icon)?.let { iconBmp ->
                    try {
                        paint.style = Paint.Style.FILL
                        paint.color = 0xFFFFFFFF.toInt()
                        paint.setShadowLayer(8f, 0f, 3f, 0x29000000)
                        canvas.drawRoundRect(logoRect, logoRadius, logoRadius, paint)
                        paint.clearShadowLayer()

                        val inset = (min(iconBmp.width, iconBmp.height) * 0.025f).roundToInt()
                        val src = Rect(inset, inset, iconBmp.width - inset, iconBmp.height - inset)
                        canvas.save()
                        val clip = Path().apply { addRoundRect(logoRect, logoRadius, logoRadius, Path.Direction.CW) }
                        canvas.clipPath(clip)
                        canvas.drawBitmap(iconBmp, src, logoRect, paint)
                        canvas.restore()

                        paint.style = Paint.Style.STROKE
                        paint.color = 0x70FFFFFF
                        paint.strokeWidth = 1.6f
                        canvas.drawRoundRect(logoRect, logoRadius, logoRadius, paint)
                        paint.style = Paint.Style.FILL
                    } finally {
                        iconBmp.recycle()
                    }
                }

                var heroTitleSize = 84f
                val maxTitleW = 700f
                val cleanTag = AppCopy.forApp(personaTag)
                while (heroTitleSize > 66f) {
                    setFont(heroTitleSize, titleBoldFace, spacing = -0.045f, fakeBold = true)
                    if (paint.measureText(cleanTag) <= maxTitleW) break
                    heroTitleSize -= 4f
                }
                text(
                    value = personaTag,
                    x = cardL + 48f,
                    y = bodyTop + 104f,
                    size = heroTitleSize,
                    color = green,
                    face = titleBoldFace,
                    spacing = -0.045f,
                    maxWidth = maxTitleW,
                    fakeBold = true
                )
                noteLines.forEachIndexed { idx, line ->
                    text(line, cardL + 50f, bodyTop + 150f + idx * 36f, 25.5f, heroSubInk, medium)
                }

                drawVintageStamp(cardR - 128f, bodyTop + 102f)

                val artRes = skin?.let { it.scenes.forTrait(personaScene(data.tag, data.note, data.exerciseDays, data.foodDays, data.sleepMinutes).traitKind) }
                    ?: personaScene(data.tag, data.note, data.exerciseDays, data.foodDays, data.sleepMinutes).reportIllustration
                drawPicture(artRes, RectF(cardL + 8f, bodyTop + 178f, cardL + 716f, bodyTop + 608f))

                val ribbonH = 52f
                val ribbonGap = 16f
                val totalRibbonsH = ribbonTags.size * ribbonH + (ribbonTags.size - 1) * ribbonGap
                val ribbonStartY = bodyTop + 228f + (310f - totalRibbonsH).coerceAtLeast(0f) * 0.35f
                ribbonTags.forEachIndexed { idx, tagLabel ->
                    val ry = ribbonStartY + idx * (ribbonH + ribbonGap)
                    setFont(24f, bold)
                    val tw = paint.measureText(AppCopy.forApp(tagLabel))
                    val stairNudge = when (idx % 4) {
                        0 -> 6f
                        1 -> 18f
                        2 -> 0f
                        else -> 12f
                    }
                    val pillW = (tw + 70f + stairNudge).coerceIn(152f, 356f)
                    val pl = cardR - pillW
                    val pr = cardR
                    val rPath = Path().apply {
                        addRoundRect(
                            RectF(pl, ry, pr, ry + ribbonH),
                            floatArrayOf(26f, 26f, 0f, 0f, 0f, 0f, 26f, 26f),
                            Path.Direction.CW
                        )
                    }
                    paint.style = Paint.Style.FILL
                    paint.color = ribbonBg
                    paint.setShadowLayer(10f, -3f, 4f, 0x26000000)
                    canvas.drawPath(rPath, paint)
                    paint.clearShadowLayer()

                    paint.color = greenTop
                    canvas.drawCircle(pl + 22f, ry + ribbonH / 2f, 4.5f, paint)

                    text(tagLabel, cardR - 26f, ry + 34.5f, 24f, ribbonText, bold, Paint.Align.RIGHT)
                }

                canvas.restore()
            }

            // =================================================================
            // 卡 2：体重趋势
            // =================================================================
            "weight" -> {
                canvas.save()
                canvas.clipRect(rect)

                if (weightPoints.size >= 2) {
                    paint.shader = LinearGradient(
                        0f, rect.top, 0f, rect.bottom,
                        intArrayOf(
                            cardBg,
                            cardBg,
                            0xFFF6FCFB.toInt(),
                            0xFFF1FAF8.toInt(),
                            0xFFF8FDFC.toInt(),
                            cardBg
                        ),
                        floatArrayOf(0f, 0.24f, 0.48f, 0.70f, 0.90f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(cardL, rect.top, cardR, rect.bottom, paint)
                    paint.shader = null
                }

                drawSectionHeader(
                    cardTop = rect.top,
                    title = "体重趋势",
                    iconKind = "weight",
                    badgeTop = 0xFF708DFF.toInt(),
                    badgeBot = 0xFF3E56CC.toInt(),
                    badgeCore = 0xFFFFB547.toInt()
                )

                val sumY = rect.top + 184f
                val leftCenter = cardL + 224f
                val eqX = cardL + 432f
                val rightCenter = cardL + 756f

                val deltaNumText = if (weightPoints.size >= 2) {
                    val sign = if (weightDelta > 0.04f) "+" else if (weightDelta < -0.04f) "-" else ""
                    "$sign${String.format(Locale.ROOT, "%.1f", abs(weightDelta))}"
                } else {
                    String.format(Locale.ROOT, "%.1f", weightPoints.first().second)
                }
                val deltaCaption = if (weightPoints.size >= 2) "体重变化" else "最新体重"
                setFont(68f, bold, spacing = -0.03f, fakeBold = true)
                val numW = paint.measureText(deltaNumText)
                setFont(25f, medium)
                val unitW = paint.measureText(" kg")
                val numStart = leftCenter - (numW + unitW) / 2f
                text(deltaNumText, numStart, sumY, 68f, teal, bold, spacing = -0.03f, fakeBold = true)
                text(" kg", numStart + numW, sumY - 4f, 25f, muted, medium)
                text(deltaCaption, leftCenter, sumY + 38f, 21f, muted, sans, Paint.Align.CENTER)

                text("≈", eqX, sumY - 8f, 40f, teal, bold, Paint.Align.CENTER)

                val weightEqKcal = if (weightPoints.size >= 2 && abs(weightDelta) >= 0.05f) {
                    abs(weightDelta) * 7700f
                } else {
                    data.intakeAvg.coerceAtLeast(food.kcal)
                }
                val weightPortions = energyPortions(weightEqKcal, food)
                drawFiveFoodIcons(rightCenter, sumY - 22f, weightPortions)
                val portionLabel = if (weightPortions >= 10f) "${weightPortions.roundToInt()}" else String.format(Locale.ROOT, "%.1f", weightPortions)
                drawCenteredSpans(
                    cx = rightCenter,
                    baselineY = sumY + 38f,
                    spans = listOf(
                        TextSpan("热量约 ", 21f, muted, medium),
                        TextSpan(portionLabel, 34f, teal, bold, yOffset = 2f, fakeBold = true),
                        TextSpan(" ${foodUnit(food)}${food.label}", 21f, muted, medium)
                    )
                )

                if (weightPoints.size >= 2) {
                    val chartL = cardL + 86f
                    val chartR = cardR - 86f
                    val chartT = rect.top + 340f
                    val chartB = rect.bottom - 96f
                    val minW = weightPoints.minOf { it.second }
                    val maxW = weightPoints.maxOf { it.second }
                    val span = (maxW - minW).coerceAtLeast(0.4f)

                    paint.style = Paint.Style.STROKE
                    paint.color = ColorUtils.setAlphaComponent(teal, 20)
                    paint.strokeWidth = 1.4f
                    paint.pathEffect = DashPathEffect(floatArrayOf(6f, 6f), 0f)
                    canvas.drawLine(chartL - 12f, (chartT + chartB) * 0.5f, chartR + 12f, (chartT + chartB) * 0.5f, paint)
                    paint.pathEffect = null
                    paint.color = ColorUtils.setAlphaComponent(teal, 38)
                    paint.strokeWidth = 1.6f
                    canvas.drawLine(chartL - 16f, chartB + 22f, chartR + 16f, chartB + 22f, paint)
                    paint.style = Paint.Style.FILL

                    val coords = weightPoints.mapIndexed { idx, pair ->
                        val t = if (weightPoints.size == 1) 0.5f else idx.toFloat() / (weightPoints.size - 1)
                        val x = chartL + (chartR - chartL) * t
                        val y = chartB - ((pair.second - minW) / span) * (chartB - chartT)
                        Triple(x, y, pair)
                    }

                    val n = coords.size
                    val tangents = FloatArray(n)
                    for (i in 0 until n) {
                        tangents[i] = when {
                            i == 0 -> (coords[1].second - coords[0].second) / max(coords[1].first - coords[0].first, 1f)
                            i == n - 1 -> (coords[n - 1].second - coords[n - 2].second) / max(coords[n - 1].first - coords[n - 2].first, 1f)
                            else -> {
                                val mPrev = (coords[i].second - coords[i - 1].second) / max(coords[i].first - coords[i - 1].first, 1f)
                                val mNext = (coords[i + 1].second - coords[i].second) / max(coords[i + 1].first - coords[i].first, 1f)
                                if (mPrev * mNext <= 0f) 0f else (mPrev + mNext) * 0.5f
                            }
                        }
                    }

                    val linePath = Path()
                    coords.forEachIndexed { idx, (x, y, _) ->
                        if (idx == 0) {
                            linePath.moveTo(x, y)
                        } else {
                            val prev = coords[idx - 1]
                            val dx = (x - prev.first) / 3f
                            val c1x = prev.first + dx
                            val c1y = (prev.second + tangents[idx - 1] * dx).coerceIn(chartT - 12f, chartB + 8f)
                            val c2x = x - dx
                            val c2y = (y - tangents[idx] * dx).coerceIn(chartT - 12f, chartB + 8f)
                            linePath.cubicTo(c1x, c1y, c2x, c2y, x, y)
                        }
                    }

                    val areaPath = Path(linePath).apply {
                        lineTo(coords.last().first, chartB + 22f)
                        lineTo(coords.first().first, chartB + 22f)
                        close()
                    }
                    paint.style = Paint.Style.FILL
                    paint.shader = LinearGradient(
                        0f, chartT - 10f, 0f, chartB + 22f,
                        ColorUtils.setAlphaComponent(teal, 36),
                        0x00000000, Shader.TileMode.CLAMP
                    )
                    canvas.drawPath(areaPath, paint)
                    paint.shader = null

                    paint.style = Paint.Style.STROKE
                    paint.color = teal
                    paint.strokeWidth = 5.0f
                    paint.strokeCap = Paint.Cap.ROUND
                    paint.strokeJoin = Paint.Join.ROUND
                    paint.setShadowLayer(8f, 0f, 4f, ColorUtils.setAlphaComponent(teal, 56))
                    canvas.drawPath(linePath, paint)
                    paint.clearShadowLayer()
                    paint.style = Paint.Style.FILL

                    coords.forEach { (x, y, pair) ->
                        paint.color = ColorUtils.setAlphaComponent(teal, 64)
                        canvas.drawRect(x - 1f, chartB + 22f, x + 1f, chartB + 28f, paint)

                        paint.color = ColorUtils.setAlphaComponent(teal, 34)
                        canvas.drawCircle(x, y, 14.5f, paint)
                        paint.color = cardBg
                        canvas.drawCircle(x, y, 11.2f, paint)
                        paint.color = teal
                        canvas.drawCircle(x, y, 7.6f, paint)

                        text(String.format(Locale.ROOT, "%.1f", pair.second), x, y - 24f, 22f, ink, bold, Paint.Align.CENTER)
                        text(shortDateLabel(pair.first), x, rect.bottom - 34f, 20f, muted, medium, Paint.Align.CENTER)
                    }
                }
                canvas.restore()
            }

            // =================================================================
            // 卡 3：饮食记录
            // =================================================================
            "diet" -> {
                canvas.save()
                canvas.clipRect(rect)

                paint.shader = LinearGradient(
                    0f, rect.top, 0f, rect.bottom,
                    intArrayOf(
                        cardBg,
                        cardBg,
                        0xFFF7FCF8.toInt(),
                        0xFFF2FAF4.toInt(),
                        0xFFF9FDF9.toInt(),
                        cardBg
                    ),
                    floatArrayOf(0f, 0.24f, 0.50f, 0.72f, 0.90f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(cardL, rect.top, cardR, rect.bottom, paint)
                paint.shader = null

                drawSectionHeader(
                    cardTop = rect.top,
                    title = "饮食记录",
                    iconKind = "diet",
                    badgeTop = 0xFFFFD464.toInt(),
                    badgeBot = 0xFFEC8F2A.toInt(),
                    badgeCore = 0xFFE3721E.toInt()
                )

                val statY = rect.top + 184f
                fun drawGreenDayStat(cx: Float, num: Int, label: String) {
                    val ns = num.toString()
                    setFont(68f, bold, spacing = -0.02f, fakeBold = true)
                    val nw = paint.measureText(ns)
                    setFont(24f, medium)
                    val uw = paint.measureText(" 天")
                    val sx = cx - (nw + uw) / 2f
                    text(ns, sx, statY, 68f, green, bold, spacing = -0.02f, fakeBold = true)
                    text(" 天", sx + nw, statY - 4f, 24f, muted, medium)
                    text(label, cx, statY + 40f, 21f, muted, sans, Paint.Align.CENTER)
                }
                drawGreenDayStat(centerX - 156f, data.foodDays, "饮食记录")
                drawGreenDayStat(centerX + 156f, data.onTargetDays, "热量达标")

                if (dietBars.isNotEmpty()) {
                    val chartL = cardL + 68f
                    val chartR = cardR - 68f
                    val chartT = rect.top + 300f
                    val chartB = rect.bottom - 84f
                    val maxChartH = (chartB - chartT).coerceAtLeast(160f)
                    val maxK = (dietBars.maxOfOrNull { it.second } ?: 1800f).coerceAtLeast(800f)
                    val minPositiveK = dietBars.filter { it.second > 0f }.minOfOrNull { it.second } ?: 0f
                    val slotW = (chartR - chartL) / dietBars.size
                    val barW = min(56f, slotW * 0.44f)
                    val barRad = min(barW * 0.40f, 22f)
                    val minActiveBarH = max(barW * 1.82f, 102f).coerceAtMost(maxChartH * 0.62f)

                    paint.style = Paint.Style.STROKE
                    paint.color = 0xFFE6ECE8.toInt()
                    paint.strokeWidth = 1.6f
                    canvas.drawLine(chartL - 8f, chartB + 1f, chartR + 8f, chartB + 1f, paint)
                    paint.style = Paint.Style.FILL

                    dietBars.forEachIndexed { idx, (dayIso, kcal) ->
                        val bx = chartL + slotW * idx + slotW / 2f
                        if (kcal > 0f) {
                            val norm = if (maxK - minPositiveK > 80f) {
                                val floorK = (minPositiveK * 0.55f).coerceAtLeast(0f)
                                ((kcal - floorK) / (maxK - floorK)).coerceIn(0f, 1f)
                            } else {
                                (kcal / maxK).coerceIn(0.45f, 1f)
                            }
                            val barH = minActiveBarH + (maxChartH - minActiveBarH) * norm
                            val barRect = RectF(bx - barW / 2f, chartB - barH, bx + barW / 2f, chartB)
                            val barPath = Path().apply {
                                addRoundRect(
                                    barRect,
                                    floatArrayOf(barRad, barRad, barRad, barRad, 12f, 12f, 12f, 12f),
                                    Path.Direction.CW
                                )
                            }
                            paint.style = Paint.Style.FILL
                            paint.shader = LinearGradient(
                                0f, barRect.top, 0f, barRect.bottom,
                                greenTop, green, Shader.TileMode.CLAMP
                            )
                            canvas.drawPath(barPath, paint)
                            paint.shader = null

                            paint.style = Paint.Style.STROKE
                            paint.color = 0x55FFFFFF
                            paint.strokeWidth = 1.5f
                            canvas.drawPath(barPath, paint)
                            paint.style = Paint.Style.FILL

                            text(kcal.roundToInt().toString(), bx, barRect.top - 16f, 21.5f, ink, bold, Paint.Align.CENTER)
                        } else {
                            val stubH = 34f
                            val stubRect = RectF(bx - barW / 2f, chartB - stubH, bx + barW / 2f, chartB)
                            val stubPath = Path().apply {
                                addRoundRect(
                                    stubRect,
                                    floatArrayOf(14f, 14f, 14f, 14f, 10f, 10f, 10f, 10f),
                                    Path.Direction.CW
                                )
                            }
                            paint.style = Paint.Style.FILL
                            paint.color = 0xFFF1F4F2.toInt()
                            canvas.drawPath(stubPath, paint)
                            paint.style = Paint.Style.STROKE
                            paint.color = 0xFFCFD8D3.toInt()
                            paint.strokeWidth = 1.8f
                            paint.pathEffect = DashPathEffect(floatArrayOf(6f, 5f), 0f)
                            canvas.drawPath(stubPath, paint)
                            paint.pathEffect = null
                            paint.style = Paint.Style.FILL
                        }
                        text(dayOfMonthLabel(dayIso), bx, rect.bottom - 34f, 20f, muted, medium, Paint.Align.CENTER)
                    }
                }
                canvas.restore()
            }

            // =================================================================
            // 卡 4：运动记录（短周期点阵时间轴 / 长周期点阵月历网格）
            // =================================================================
            "exercise" -> {
                canvas.save()
                canvas.clipRect(rect)

                paint.shader = LinearGradient(
                    0f, rect.top, 0f, rect.bottom,
                    intArrayOf(
                        cardBg,
                        cardBg,
                        0xFFF7FBFF.toInt(),
                        0xFFF3F8FE.toInt(),
                        0xFFF9FCFF.toInt(),
                        cardBg
                    ),
                    floatArrayOf(0f, 0.18f, 0.44f, 0.72f, 0.90f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(cardL, rect.top, cardR, rect.bottom, paint)
                paint.shader = null

                drawSectionHeader(
                    cardTop = rect.top,
                    title = "运动记录",
                    iconKind = "exercise",
                    badgeTop = 0xFFA5EA65.toInt(),
                    badgeBot = 0xFF4AC065.toInt(),
                    badgeCore = 0xFFFFBA42.toInt()
                )

                // 核心汇总三指标
                val statY = rect.top + 184f
                val colXs = listOf(cardL + cardW * 0.21f, centerX, cardL + cardW * 0.79f)
                val exStats = listOf(
                    Triple(data.exerciseDays.toString(), "天", "运动天数"),
                    Triple(data.exerciseCount.toString(), "次", "运动次数"),
                    Triple((data.exerciseMinutes ?: 0f).roundToInt().toString(), "分钟", "运动时长")
                )
                exStats.forEachIndexed { idx, (num, unit, caption) ->
                    val cx = colXs[idx]
                    setFont(64f, bold, spacing = -0.03f, fakeBold = true)
                    val nw = paint.measureText(num)
                    setFont(23f, medium)
                    val uw = paint.measureText(" $unit")
                    val sx = cx - (nw + uw) / 2f
                    text(num, sx, statY, 64f, blue, bold, spacing = -0.03f, fakeBold = true)
                    text(" $unit", sx + nw, statY - 4f, 23f, muted, medium)
                    text(caption, cx, statY + 38f, 21f, muted, sans, Paint.Align.CENTER)
                }

                // 消耗卡路里 ≈ 食物换算行
                val calY = rect.top + 322f
                val calLeftCenter = cardL + 228f
                val calEqX = cardL + 436f
                val calRightCenter = cardL + 758f

                val exKcalStr = data.exerciseTotal.roundToInt().toString()
                setFont(58f, bold, spacing = -0.02f, fakeBold = true)
                val ekW = paint.measureText(exKcalStr)
                setFont(23f, medium)
                val euW = paint.measureText(" kcal")
                val ekStart = calLeftCenter - (ekW + euW) / 2f
                text(exKcalStr, ekStart, calY, 58f, ink, bold, spacing = -0.02f, fakeBold = true)
                text(" kcal", ekStart + ekW, calY - 3f, 23f, muted, medium)
                text("消耗卡路里", calLeftCenter, calY + 36f, 20.5f, muted, sans, Paint.Align.CENTER)

                text("≈", calEqX, calY - 6f, 40f, blue, bold, Paint.Align.CENTER)

                val exPortions = energyPortions(data.exerciseTotal, food)
                drawFiveFoodIcons(calRightCenter, calY - 22f, exPortions)
                val exPortionStr = if (exPortions >= 10f) "${exPortions.roundToInt()}" else String.format(Locale.ROOT, "%.1f", exPortions)
                drawCenteredSpans(
                    cx = calRightCenter,
                    baselineY = calY + 36f,
                    spans = listOf(
                        TextSpan("热量约 ", 20.5f, muted, medium),
                        TextSpan(exPortionStr, 32f, blue, bold, yOffset = 2f, fakeBold = true),
                        TextSpan(" ${foodUnit(food)}${food.label}", 20.5f, muted, medium)
                    )
                )

                // 明细区域：短周期 -> 点阵纵向时间轴；长周期 -> 点阵 7 列月历网格
                var footTop = rect.top + 394f
                if (exerciseDetailBoxH > 0f) {
                    val boxT = rect.top + 394f
                    val boxB = boxT + exerciseDetailBoxH
                    val boxRect = RectF(detailBoxL, boxT, detailBoxR, boxB)
                    drawDotMatrixContainer(boxRect)

                    if (useMonthlyCalendar && exerciseCalendarWeeks.isNotEmpty()) {
                        // ---- 长周期：7 列月历网格 ----
                        val weekTitles = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
                        val headerBaseline = boxT + 24f + 32f
                        weekTitles.forEachIndexed { colIdx, label ->
                            val cx = detailBoxL + calPadH + calColW * colIdx + calColW / 2f
                            text(label, cx, headerBaseline, 21.5f, muted, medium, Paint.Align.CENTER)
                        }

                        var rowY = boxT + 24f + calHeaderH
                        exerciseCalendarWeeks.forEach { week ->
                            week.cells.forEachIndexed { colIdx, cell ->
                                if (cell.date != null) {
                                    val cellL = detailBoxL + calPadH + calColW * colIdx
                                    val cellCx = cellL + calColW / 2f
                                    val dayBaseline = rowY + 26f
                                    if (cell.hasWorkout) {
                                        setFont(22f, bold)
                                        val dw = paint.measureText(cell.label)
                                        val flameW = 16f
                                        val gapF = 5f
                                        val startX = cellCx - (dw + gapF + flameW) / 2f
                                        text(cell.label, startX, dayBaseline, 22f, ink, bold, Paint.Align.LEFT)
                                        drawFlameIcon(startX + dw + gapF + flameW / 2f, dayBaseline - 8.5f, 8.2f)
                                    } else {
                                        text(cell.label, cellCx, dayBaseline, 22f, ink, medium, Paint.Align.CENTER)
                                    }

                                    var py = rowY + calDayTopSpace
                                    val pL = cellL + 6f
                                    val pR = cellL + calColW - 6f
                                    val pMaxTextW = (pR - pL - 10f).coerceAtLeast(36f)
                                    cell.pills.forEach { pill ->
                                        val pRect = RectF(pL, py, pR, py + calPillH)
                                        paint.style = Paint.Style.FILL
                                        paint.color = pill.bg
                                        canvas.drawRoundRect(pRect, 7.5f, 7.5f, paint)
                                        text(
                                            value = pill.text,
                                            x = cellCx,
                                            y = py + 20.5f,
                                            size = 16.5f,
                                            color = pill.fg,
                                            face = medium,
                                            align = Paint.Align.CENTER,
                                            maxWidth = pMaxTextW
                                        )
                                        py += calPillH + calPillGap
                                    }
                                }
                            }
                            rowY += week.rowHeight
                        }
                    } else if (exerciseTimelineRows.isNotEmpty()) {
                        // ---- 短周期：单列纵向时间轴 ----
                        val dotX = detailBoxL + timelinePadL + timelineDotXOffset
                        val labelX = detailBoxL + timelinePadL + timelineLabelOffset
                        val flowL = detailBoxL + timelinePadL + timelineFlowOffset

                        val rowTops = mutableListOf<Float>()
                        var ryCursor = boxT + 32f
                        exerciseTimelineRows.forEach { row ->
                            rowTops.add(ryCursor)
                            ryCursor += row.rowHeight
                        }

                        if (exerciseTimelineRows.size >= 2) {
                            val firstDotY = rowTops.first() + pillH / 2f
                            val lastDotY = rowTops.last() + pillH / 2f
                            paint.style = Paint.Style.STROKE
                            paint.color = timelineLineColor
                            paint.strokeWidth = 2.0f
                            canvas.drawLine(dotX, firstDotY, dotX, lastDotY, paint)
                            paint.style = Paint.Style.FILL
                        }

                        exerciseTimelineRows.forEachIndexed { rowIdx, row ->
                            val rowTop = rowTops[rowIdx]
                            val dotY = rowTop + pillH / 2f

                            paint.style = Paint.Style.FILL
                            paint.color = timelineDotColor
                            canvas.drawCircle(dotX, dotY, 5.4f, paint)

                            text(row.label, labelX, dotY + 8f, 24f, ink, bold)

                            var lineY = rowTop
                            row.lines.forEach { linePills ->
                                var tx = flowL
                                linePills.forEach { pill ->
                                    val pRect = RectF(tx, lineY, tx + pill.width, lineY + pillH)
                                    paint.style = Paint.Style.FILL
                                    paint.color = timelinePillBg
                                    canvas.drawRoundRect(pRect, 11f, 11f, paint)

                                    val baselineY = lineY + 32.5f
                                    val innerX = tx + pillPadH / 2f
                                    val maxInnerW = (pill.width - pillPadH).coerceAtLeast(24f)
                                    if (pill.leadNum.isNotEmpty()) {
                                        setFont(pillNumSize, bold)
                                        val numStr = AppCopy.forApp(pill.leadNum)
                                        val leadW = paint.measureText(numStr)
                                        text(numStr, innerX, baselineY, pillNumSize, timelinePillNum, bold)
                                        if (pill.tailLabel.isNotEmpty()) {
                                            text(
                                                value = pill.tailLabel,
                                                x = innerX + leadW,
                                                y = baselineY - 0.5f,
                                                size = pillLabelSize,
                                                color = timelinePillLabel,
                                                face = medium,
                                                maxWidth = (maxInnerW - leadW).coerceAtLeast(20f)
                                            )
                                        }
                                    } else {
                                        text(
                                            value = pill.tailLabel,
                                            x = innerX,
                                            y = baselineY - 0.5f,
                                            size = pillLabelSize,
                                            color = timelinePillLabel,
                                            face = medium,
                                            maxWidth = maxInnerW
                                        )
                                    }
                                    tx += pill.width + pillHGap
                                }
                                lineY += pillH + pillVGap
                            }
                        }
                    }

                    footTop = boxB + 18f
                }

                // 底部打卡成就文案
                val footY = footTop + 48f
                val activeDaysTotal = max(data.foodDays, data.exerciseDays)
                val highlightDays = "$activeDaysTotal/${data.days.coerceAtLeast(1)}"
                val footSpans = buildList {
                    add(TextSpan("本期已坚持打卡 ", 22f, muted, medium))
                    add(TextSpan(highlightDays, 40f, blue, bold, yOffset = 3f, fakeBold = true))
                    if (data.waterMl >= 500) {
                        val waterStr = "${String.format(Locale.ROOT, "%.1f", data.waterMl / 1000f)} L"
                        add(TextSpan(" 天 · 累计饮水 ", 22f, muted, medium))
                        add(TextSpan(waterStr, 36f, green, bold, yOffset = 2f, fakeBold = true))
                    } else {
                        add(TextSpan(" 天 · 节奏很稳", 22f, muted, medium))
                    }
                }
                val startFootX = drawCenteredSpans(centerX, footY, footSpans, leadingWidth = 30f)

                val tx = startFootX + 10f
                val ty = footY - 11f
                paint.color = blue
                paint.style = Paint.Style.FILL
                canvas.drawRoundRect(RectF(tx - 7.5f, ty - 8.5f, tx + 7.5f, ty + 3f), 3f, 3f, paint)
                canvas.drawRect(tx - 2.2f, ty + 3f, tx + 2.2f, ty + 8.5f, paint)
                canvas.drawRoundRect(RectF(tx - 6.5f, ty + 8.5f, tx + 6.5f, ty + 11.5f), 1.5f, 1.5f, paint)

                canvas.restore()
            }

            // =================================================================
            // 卡 5：小易 · 本期总结
            // =================================================================
            "ai" -> {
                canvas.save()
                canvas.clipRect(rect)

                paint.shader = LinearGradient(
                    0f, rect.top, 0f, rect.bottom,
                    intArrayOf(cardBg, 0xFFFAFDF9.toInt(), 0xFFF2F9F1.toInt()),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(cardL, rect.top, cardR, rect.bottom, paint)
                paint.shader = null

                val titleText = if (data.adviceIsAi) "小易 · AI总结" else "小易 · 本期总结"
                val headY = rect.top + 72f
                setFont(31f, bold)
                val tw = paint.measureText(titleText)
                val starX = centerX - tw / 2f - 22f
                val starY = headY - 10f
                val star = Path().apply {
                    moveTo(starX, starY - 14f)
                    quadTo(starX, starY, starX + 14f, starY)
                    quadTo(starX, starY, starX, starY + 14f)
                    quadTo(starX, starY, starX - 14f, starY)
                    quadTo(starX, starY, starX, starY - 14f)
                    close()
                }
                paint.style = Paint.Style.FILL
                paint.color = green
                canvas.drawPath(star, paint)
                text(titleText, centerX + 12f, headY, 31f, green, bold, Paint.Align.CENTER)

                text("“", cardL + 42f, rect.top + 132f, 54f, ColorUtils.setAlphaComponent(green, 52), bold)

                val bodyStartY = rect.top + 138f
                adviceLines.forEachIndexed { idx, line ->
                    text(
                        value = line,
                        x = cardL + 58f,
                        y = bodyStartY + idx * summaryLineHeight,
                        size = summaryFontSize,
                        color = bodyInk,
                        face = medium,
                        spacing = 0.015f
                    )
                }

                val signY = bodyStartY + adviceLines.size * summaryLineHeight + 12f
                text(
                    value = "— 小易陪你记录的每一天",
                    x = cardR - 58f,
                    y = signY,
                    size = 21f,
                    color = ColorUtils.setAlphaComponent(green, 195),
                    face = medium,
                    align = Paint.Align.RIGHT
                )

                canvas.restore()
            }
        }

        if (slotIdx > 0) {
            drawPerforation(rect.top)
        }
        cursorY += slot.height
    }

    return bitmap
}
