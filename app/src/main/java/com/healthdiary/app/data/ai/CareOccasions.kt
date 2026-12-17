package com.healthdiary.app.data.ai

import android.icu.util.Calendar
import android.icu.util.ChineseCalendar
import android.icu.util.TimeZone
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.MonthDay
import java.time.ZoneId

internal object CareOccasions {
    private val birthdayCommand = Regex(
        "^(?:小易[，,、\\s]*)?(?:请)?(?:帮我)?(?:记住|记一下)?[，,\\s]*(?:我(?:的)?)?生日\\s*(?:是|在|[:：])?\\s*" +
            "(?:(\\d{4})\\s*[-/.年]\\s*)?(\\d{1,2})\\s*[-/.月]\\s*(\\d{1,2})\\s*[日号]?[。！!～~\\s]*$"
    )
    private val chinaZone = ZoneId.of("Asia/Shanghai")
    private val fixedFestivals = mapOf(
        MonthDay.of(1, 1) to "元旦",
        MonthDay.of(2, 14) to "情人节",
        MonthDay.of(3, 8) to "妇女节",
        MonthDay.of(5, 1) to "劳动节",
        MonthDay.of(6, 1) to "儿童节",
        MonthDay.of(10, 1) to "国庆节",
        MonthDay.of(10, 31) to "万圣夜",
        MonthDay.of(11, 1) to "万圣节",
        MonthDay.of(12, 24) to "平安夜",
        MonthDay.of(12, 25) to "圣诞节"
    )

    fun birthdayIn(text: String): MonthDay? {
        val match = birthdayCommand.matchEntire(text.trim()) ?: return null
        val (year, month, day) = match.destructured
        return runCatching {
            val birthday = MonthDay.of(month.toInt(), day.toInt())
            if (year.isNotEmpty()) LocalDate.of(year.toInt(), birthday.month, birthday.dayOfMonth)
            birthday
        }.getOrNull()
    }

    fun greeting(day: LocalDate, birthday: MonthDay?): String? {
        return buildList {
            if (birthday?.atYear(day.year) == day) {
                add("生日快乐呀 愿你今天有时间做一件只为自己开心的事")
            }
            festivals(day).forEach { add(festivalGreeting(it)) }
            SolarTerms.on(day)?.let { add("今天是${it.name}\n\n${it.wish}") }
        }.takeIf { it.isNotEmpty() }?.joinToString("\n\n")
    }

    private fun festivalGreeting(name: String): String = when (name) {
        "除夕" -> "除夕好呀 愿你今晚吃到一道喜欢的菜 把这一年轻轻收好"
        "春节" -> "春节快乐呀 新的一年愿你惦记的人都平安 想做的事都慢慢有着落\n\n今晚先吃顿好饭睡个好觉 来日还长咱们慢慢过"
        "元旦" -> "元旦快乐呀 新的一页愿你把去年的辛苦轻轻放下 把还舍不得的喜欢带上\n\n今年也记得多偏心自己一点 喜欢的事一件件做"
        "元宵节" -> "元宵节快乐呀 想吃点甜的今晚就给自己留一碗热乎的汤圆"
        "端午节" -> "端午节安康 愿你牵挂的人都平安 今天也歇口气慢慢吃个喜欢的粽子"
        "七夕" -> "七夕快乐呀 今天也想把一句温柔的话留给你 愿你过得舒舒服服"
        "中秋节" -> "中秋节快乐呀 愿你想见的人有空相见 暂时见不到的也能说上几句想说的话\n\n今晚要是看得见月亮就替小易多看一会儿"
        "国庆节" -> "国庆节快乐呀 出门的话愿你一路顺心把喜欢的风景看够 留在家里睡个懒觉也特别好"
        "重阳节" -> "今天是重阳节 有空给牵挂的人捎句问候 也给自己留一点清闲"
        "腊八节" -> "腊八节到啦 想吃热乎的就给自己盛一小碗喜欢的粥吧"
        "情人节" -> "情人节快乐呀 今天也记得疼自己一点 给自己留件喜欢的东西"
        "平安夜" -> "平安夜好呀 愿你今晚安心回家 做点喜欢的事舒舒服服休息"
        "圣诞节" -> "圣诞节快乐呀 今天想把一点暖意送给你 路过亮灯的街口替我多看一眼"
        else -> "${name}快乐呀 有空就做件自己喜欢的小事 让今天过得称心些"
    }

    private fun festivals(day: LocalDate): List<String> = buildList {
        fixedFestivals[MonthDay.from(day)]?.let(::add)
        when {
            day.monthValue == 5 && day.dayOfMonth in 8..14 && day.dayOfWeek == DayOfWeek.SUNDAY -> add("母亲节")
            day.monthValue == 6 && day.dayOfMonth in 15..21 && day.dayOfWeek == DayOfWeek.SUNDAY -> add("父亲节")
            day.monthValue == 11 && day.dayOfMonth in 22..28 && day.dayOfWeek == DayOfWeek.THURSDAY -> add("感恩节")
        }
        val calendar = ChineseCalendar(TimeZone.getTimeZone(chinaZone.id))
        fun regularLunarDate(date: LocalDate): Pair<Int, Int>? {
            calendar.timeInMillis = date.atTime(12, 0).atZone(chinaZone).toInstant().toEpochMilli()
            if (calendar.get(Calendar.IS_LEAP_MONTH) != 0) return null
            return (calendar.get(Calendar.MONTH) + 1) to calendar.get(Calendar.DAY_OF_MONTH)
        }
        val lunarFestival = when (regularLunarDate(day)) {
            1 to 1 -> "春节"
            1 to 15 -> "元宵节"
            2 to 2 -> "龙抬头"
            5 to 5 -> "端午节"
            7 to 7 -> "七夕"
            8 to 15 -> "中秋节"
            9 to 9 -> "重阳节"
            12 to 8 -> "腊八节"
            else -> if (regularLunarDate(day.plusDays(1)) == (1 to 1)) "除夕" else null
        }
        lunarFestival?.let(::add)
    }
}
