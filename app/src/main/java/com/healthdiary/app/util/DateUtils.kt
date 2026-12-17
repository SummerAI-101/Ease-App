package com.healthdiary.app.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** 统一以 yyyy-MM-dd 字符串表示日期，本地时区计算 */
object DateUtils {
    private const val PATTERN = "yyyy-MM-dd"
    // SimpleDateFormat 非线程安全，IO 协程 / 主线程 / 广播接收器并发调用会污染内部 Calendar；
    // 用 ThreadLocal 隔离各线程实例，零行为变化且彻底线程安全。
    private val fmtLocal = ThreadLocal.withInitial { SimpleDateFormat(PATTERN, Locale.CHINA) }
    private val fmt: SimpleDateFormat get() = fmtLocal.get() ?: SimpleDateFormat(PATTERN, Locale.CHINA)
    private val minutePattern = Regex("(?:[01][0-9]|2[0-3]):[0-5][0-9]")

    fun today(): String = fmt.format(Date())

    fun format(date: Date): String = fmt.format(date)

    /**
     * 解析 `yyyy-MM-dd`，坏输入/空串返回 null。
     *
     * ⚠️ 别用 `fmt.parse(s) ?: Date()` 兜底 —— `SimpleDateFormat.parse(String)` 解析失败是
     * **抛 ParseException**，不是返回 null（返回 null 的是 `parse(String, ParsePosition)` 重载）。
     * 那个 `?:` 是死代码，异常会直接抛穿调用方。消费日历首帧拿到空串就是这么崩的。
     */
    private fun parseOrNull(dateStr: String): Date? = try {
        fmt.parse(dateStr)
    } catch (_: Exception) {
        null
    }

    fun addDays(dateStr: String, days: Int): String {
        val c = Calendar.getInstance().apply { time = parseOrNull(dateStr) ?: Date() }
        c.add(Calendar.DAY_OF_MONTH, days)
        return fmt.format(c.time)
    }

    /** 本周一（周一开始） */
    fun startOfWeek(dateStr: String = today()): String {
        val c = Calendar.getInstance().apply { time = parseOrNull(dateStr) ?: Date() }
        c.firstDayOfWeek = Calendar.MONDAY
        c.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        return fmt.format(c.time)
    }

    /**
     * 本周日（含）。
     *
     * ⚠️ 必须由 [startOfWeek] 加 6 天得到，**不要自己 `set(DAY_OF_WEEK, SUNDAY)`** ——
     * 那个写法在「本周日已经过去」的锚点上会落到下周，和 [startOfWeek] 分叉。
     */
    fun endOfWeek(dateStr: String = today()): String = addDays(startOfWeek(dateStr), 6)

    /**
     * 上周一。首页「上周回顾」卡的时间窗起点。
     *
     * 周界沿用 [startOfWeek] 的「周一开始」，别再单独写一份 Calendar 计算——
     * 两处口径一旦分叉，卡片会在周日晚上和周一一早各错一天。
     */
    fun lastWeekStart(dateStr: String = today()): String = addDays(startOfWeek(dateStr), -7)

    /** 本月 1 号 */
    fun startOfMonth(dateStr: String = today()): String {
        val c = Calendar.getInstance().apply { time = parseOrNull(dateStr) ?: Date() }
        c.set(Calendar.DAY_OF_MONTH, 1)
        return fmt.format(c.time)
    }

    /** 本月最后一天 */
    fun endOfMonth(dateStr: String = today()): String =
        addDays(startOfMonth(dateStr), daysInMonth(dateStr) - 1)

    /** 本年 1 月 1 日 */
    fun startOfYear(dateStr: String = today()): String {
        val c = Calendar.getInstance().apply { time = parseOrNull(dateStr) ?: Date() }
        c.set(Calendar.DAY_OF_YEAR, 1)
        return fmt.format(c.time)
    }

    /** 本年 12 月 31 日。用 `getActualMaximum` 而不是「+1 年 −1 天」，闰年自然正确 */
    fun endOfYear(dateStr: String = today()): String {
        val c = Calendar.getInstance().apply { time = parseOrNull(dateStr) ?: Date() }
        c.set(Calendar.DAY_OF_YEAR, c.getActualMaximum(Calendar.DAY_OF_YEAR))
        return fmt.format(c.time)
    }

    /** 含首尾的天数 */
    fun daysBetween(from: String, to: String): Int {
        val a = Calendar.getInstance().apply { time = parseOrNull(from) ?: Date() }
        val b = Calendar.getInstance().apply { time = parseOrNull(to) ?: Date() }
        return ((b.timeInMillis - a.timeInMillis) / (1000L * 60 * 60 * 24)).toInt() + 1
    }

    /**
     * 今天/昨天/明天 的相对说法。
     *
     * ⚠️ 这一条**没有本地化**，也没有调用点（已核）。留着是因为它表达的是
     * 「今天/昨天/明天」这种**必须走资源**的文案，而 DateUtils 是 util、拿不到
     * Context —— 谁要用它，请把 `date_yesterday/today/tomorrow` 那三条资源
     * 从 UI 层传进来，或者在 @Composable 里按「相对今天」自己拼（`UnifiedDateBar` 就是这么做的）。
     */
    fun friendly(dateStr: String): String = when (dateStr) {
        today() -> "今天"
        addDays(today(), -1) -> "昨天"
        addDays(today(), 1) -> "明天"
        else -> display(dateStr)
    }

    /**
     * 「10月4日」/「Oct 4」——**按当前语言**。
     *
     * ⚠️ 这里原来写死 `Locale.CHINA` + `"M月d日"`。App 语言切成英文之后，
     * 界面上会变成「英文界面 + 中文日期」，非常刺眼。改用 Android 的
     * `getBestDateTimePattern`（它会按语言给最合适的骨架），中文仍是「10月4日」、
     * 英文是「Oct 4」。`Locale.getDefault()` 由 `AppLanguage.wrap` 设好。
     */
    fun display(dateStr: String): String = try {
        val d = parseOrNull(dateStr) ?: return dateStr
        val locale = java.util.Locale.getDefault()
        SimpleDateFormat(bestPattern(locale, "MMMd"), locale).format(d)
    } catch (_: Exception) {
        dateStr
    }

    fun display(dateStr: String, timeHhmm: String?): String =
        display(dateStr) + (timeHhmm?.let { " $it" } ?: "")

    /** 星期缩写（「周一」/「Mon」）。理由同 [display]：不能写死 Locale */
    fun weekdayShort(dateStr: String): String = try {
        val d = parseOrNull(dateStr) ?: return ""
        val locale = java.util.Locale.getDefault()
        SimpleDateFormat(bestPattern(locale, "EEE"), locale).format(d)
    } catch (_: Exception) {
        ""
    }

    /**
     * 按当前语言取日期骨架，**取不到时退到一张手写的小表**。
     *
     * ## 为什么要兜底
     *
     * `android.text.format.DateFormat.getBestDateTimePattern` 是 **Android 独有**的 API。
     * 纯 JVM 单测里它返回 null（`testOptions.unitTests.isReturnDefaultValues = true`），
     * 于是 `SimpleDateFormat(null, …)` 抛异常、被上面那两个 catch 吞掉，
     * **`display()` 静默退回 ISO 原串**——整个单测环境里日期全变成「2026-09-28」。
     *
     * ⚠️ 真正值得修的不是测试变红，而是那个 catch **把两件不同的事吞成了一样**：
     * 「骨架取不到」和「日期没解析出来」都表现为返回原串。真机上取不到骨架时不会有任何提示，
     * 用户只会看到一列 ISO 日期。兜底之后这条路上至少还是个人话格式。
     */
    private fun bestPattern(locale: java.util.Locale, skeleton: String): String {
        runCatching { android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton) }
            .getOrNull()?.takeIf { it.isNotBlank() }
            ?.let { return it }
        val zh = locale.language.startsWith("zh")
        return when (skeleton) {
            "MMMd" -> if (zh) "M月d日" else "MMM d"
            else -> skeleton
        }
    }

    fun nowMillis(): Long = System.currentTimeMillis()

    fun currentTime(): String = hhmm(nowMillis())

    fun isMinuteTime(timeHhmm: String): Boolean = minutePattern.matches(timeHhmm)

    /**
     * epoch 毫秒 → 「19:28」，给「添加时间」用。**<= 0 返回空串**。
     *
     * 空串而不是「00:00」：`createdAt = 0` 是「这条记录没有记录过时间」（老数据、旧备份导入），
     * 显示成半夜十二点是在编造信息。调用方拿到空串自然会跳过不显示。
     *
     * 时区跟项目其余部分一致——存的是 epoch（UTC 定义），按**设备本地时区**解释。
     */
    fun hhmm(millis: Long): String = if (millis <= 0L) "" else try {
        SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(millis))
    } catch (_: Exception) {
        ""
    }

    /**
     * epoch 毫秒 → 小时（0-23，设备本地时区）。**<= 0 返回 -1**（「没记录过时间」）。
     *
     * 不返回 0：「半夜十二点」在趋势分析里会被当成一次货真价实的夜宵，
     * 而 `createdAt = 0` 的真实含义是「老数据/旧备份，不知道几点」。
     */
    fun hourOf(millis: Long): Int = if (millis <= 0L) -1 else try {
        Calendar.getInstance().apply { timeInMillis = millis }.get(Calendar.HOUR_OF_DAY)
    } catch (_: Exception) {
        -1
    }

    /**
     * epoch **秒** → 带日期的具体时刻，四档：
     *
     * | 什么时候 | 显示 |
     * |---|---|
     * | 今天 | `今天 20:35` |
     * | 昨天 | `昨天 18:42` |
     * | 更早、同年 | `10月6日 14:25` |
     * | 跨年 | `2025年12月28日 09:16` |
     *
     * 日期部分走 [display] / [fullDate]，**不自己写 `M月d日`**：
     * 那两条是按当前语言给格式的（英文界面会显示成 `Oct 6`），写死了就等于给
     * i18n 留一个死角。
     *
     * ## 为什么不再用「3 天前」
     *
     * 相对时间**过一天就变**：用户昨天看到的「1 天前」和今天看到的「1 天前」是两个时刻，
     * 回头对账对不上。搭子页「最近互动」要的是**这件事发生在什么时候**，所以要具体时刻。
     *
     * ## 拿不到时间时
     *
     * `null` / `<= 0` / `NaN` → 返回**空串**，调用方据此显示「时间未知」。
     * 绝不退回 `0` 或「刚刚」：那是在编一个不存在的时间（同 [hhmm] 的约定）。
     */
    /**
     * **只有日期、没有时刻**的事件 → 「今天」/「昨天」/「10月6日」/「2025年12月28日」。
     *
     * ## 什么时候用它
     *
     * 搭子时间线上的「打卡」：服务端存的是 `buddy_daily.date`（一个 `yyyy-MM-dd`），
     * 换算成 epoch 时按**当天 00:00 UTC** 解释（见服务端 `parse_ts` 对无时区输入的处理）。
     * 所以它表达的是一个**日期**，不是某一刻。给它硬套一个 `HH:mm`，
     * 界面上就会冒出一个「今天 08:00」——那是在编一个用户从没产生过的时间。
     *
     * ## ⚠️ 这里按 UTC 取日期，不能按设备本地时区
     *
     * 正因为那个 epoch 是「当天 00:00 UTC」，用本地时区去格式化**会把日期挪走**
     * （西半球时区会退回前一天）。按 UTC 取才能原样拿回服务端存的那一天。
     * 拿回来的日期再跟**用户本地的今天**比，决定说不说「今天 / 昨天」。
     *
     * 拿不到（null / <= 0 / NaN）时返回空串，调用方显示「时间未知」，不编。
     */
    fun dateLabel(epochSeconds: Double?): String {
        if (epochSeconds == null || epochSeconds.isNaN() || epochSeconds <= 0.0) return ""
        val date = try {
            SimpleDateFormat("yyyy-MM-dd", Locale.CHINA)
                .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
                .format(Date((epochSeconds * 1000).toLong()))
        } catch (_: Exception) {
            return ""
        }
        val today = today()
        return when (date) {
            today -> "今天"
            addDays(today, -1) -> "昨天"
            else -> if (date.substringBefore('-') == today.substringBefore('-')) display(date)
            else fullDate(date)
        }
    }

    fun dateTime(epochSeconds: Double?): String {
        if (epochSeconds == null || epochSeconds.isNaN() || epochSeconds <= 0.0) return ""
        val millis = (epochSeconds * 1000).toLong()
        val clock = hhmm(millis)
        if (clock.isBlank()) return ""
        val date = try {
            format(Date(millis))
        } catch (_: Exception) {
            return ""
        }
        val today = today()
        return when (date) {
            today -> "今天 $clock"
            addDays(today, -1) -> "昨天 $clock"
            else -> {
                // 「今年」比的是**当前这一年**，跨年才补年份（否则每行都多四个字）
                val sameYear = date.substringBefore('-') == today.substringBefore('-')
                "${if (sameYear) display(date) else fullDate(date)} $clock"
            }
        }
    }

    /**
     * 星期几（1=周一 .. 7=周日）。
     *
     * 坏输入（空串/格式不对）**不抛异常**，退化成「今天」的星期——调用方全是日历网格，
     * 崩掉整页远比网格错位严重。
     */
    fun dayOfWeek(dateStr: String): Int {
        val c = Calendar.getInstance().apply { time = parseOrNull(dateStr) ?: Date() }
        val d = c.get(Calendar.DAY_OF_WEEK)  // 1=周日 ... 7=周六
        return (d + 5) % 7 + 1
    }

    /**
     * 星期名称（1=周一 .. 7=周日）。**按当前语言**：「周一」/「Mon」。
     *
     * 走 `java.time.DayOfWeek` 的本地化名称，不手写七个常量——
     * 手写就意味着以后加一种语言要再补七个。
     */
    fun weekdayName(dayOfWeek: Int, locale: Locale = Locale.getDefault()): String = try {
        java.time.DayOfWeek.of(dayOfWeek.coerceIn(1, 7))
            .getDisplayName(java.time.format.TextStyle.SHORT, locale)
    } catch (_: Exception) {
        ""
    }

    /** 该月天数 */
    fun daysInMonth(dateStr: String): Int {
        val c = Calendar.getInstance().apply { time = parseOrNull(dateStr) ?: Date() }
        return c.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    /** 月份标题，如 2026年8月 */
    fun monthLabel(dateStr: String): String = try {
        val d = parseOrNull(dateStr) ?: return dateStr
        SimpleDateFormat("yyyy年M月", Locale.CHINA).format(d)
    } catch (_: Exception) {
        dateStr
    }

    /**
     * 完整日期，如 2026年9月29日。
     *
     * 和 [display] 的区别是**带年份** —— 小票这类会跨年、会被单独保存转发的产物上，
     * 「9月29日」是歧义的。屏内展示继续用 [display]（短，够用）。
     */
    fun fullDate(dateStr: String): String = try {
        val d = parseOrNull(dateStr) ?: return dateStr
        SimpleDateFormat("yyyy年M月d日", Locale.CHINA).format(d)
    } catch (_: Exception) {
        dateStr
    }

    /** 年份标题，如 2026年 */
    fun yearLabel(dateStr: String): String = try {
        val d = parseOrNull(dateStr) ?: return dateStr
        SimpleDateFormat("yyyy年", Locale.CHINA).format(d)
    } catch (_: Exception) {
        dateStr
    }

    /**
     * 极简日期，如 9.28。
     *
     * 专给「9.28–10.4」这种区间标题用 —— [display] 的「9月28日」连起来太长，
     * 而且区间标题里月份重复出现两次很啰嗦。
     */
    fun shortDate(dateStr: String): String = try {
        val d = parseOrNull(dateStr) ?: return dateStr
        SimpleDateFormat("M.d", Locale.CHINA).format(d)
    } catch (_: Exception) {
        dateStr
    }
}
