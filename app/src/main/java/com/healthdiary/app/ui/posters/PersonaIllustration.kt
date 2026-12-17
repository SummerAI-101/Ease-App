package com.healthdiary.app.ui.posters

import androidx.annotation.DrawableRes
import com.healthdiary.app.R
import com.healthdiary.app.ui.assessment.personaTraitIllustration

/** Unified Xiaoyi chibi character set — all legacy boy persona assets removed. */
internal enum class PersonaScene(@DrawableRes val illustration: Int) {
    RUN(R.drawable.diary_run),
    STRENGTH(R.drawable.diary_run),
    TEA(R.drawable.ease_hero_peek),
    CAKE(R.drawable.diary_meal),
    CHICKEN(R.drawable.diary_meal),
    NIGHT(R.drawable.diary_meal),
    WEIGHT(R.drawable.diary_scale),
    OUTDOOR(R.drawable.diary_summer),
    BALANCE(R.drawable.diary_write),
    FOOD(R.drawable.diary_meal),
    CONSISTENCY(R.drawable.diary_done),
    REST(R.drawable.diary_sleep),
    WATER(R.drawable.ease_hero_peek),
    COFFEE(R.drawable.diary_study),
    FRUIT(R.drawable.diary_meal),
    PROTEIN(R.drawable.diary_meal),
    KITCHEN(R.drawable.diary_meal),
    MORNING(R.drawable.diary_summer),
    NIGHTOWL(R.drawable.diary_sleep),
    CYCLING(R.drawable.diary_denim),
    SWIM(R.drawable.diary_swim),
    YOGA(R.drawable.diary_yoga),
    RACKET(R.drawable.diary_run),
    DANCE(R.drawable.diary_run),
    INCLINE(R.drawable.diary_run),
    ROPE(R.drawable.diary_run),
    STUDY(R.drawable.diary_study),
    EXPENSE(R.drawable.diary_shop),
    NOTES(R.drawable.diary_done),
    WALK(R.drawable.diary_summer),
    HIKE(R.drawable.diary_summer),
    BREAKFAST(R.drawable.diary_meal),
    STOOL(R.drawable.face_ease_calm),
    INTIMACY(R.drawable.face_ease_wink),
    LOUNGE(R.drawable.diary_sleep)
}

/** Specific persona imagery wins over broad habits, e.g. milk tea beats 'collector'. */
internal fun personaScene(tag: String?, note: String? = null, exerciseDays: Int = 0, foodDays: Int = 0, sleepMinutes: Float = 0f): PersonaScene {
    fun specific(text: String): PersonaScene? {
        fun has(vararg words: String) = words.any { it in text }
        return when {
            has("三餐有味") -> PersonaScene.FOOD
            has("活力频率") -> PersonaScene.RUN
            has("通畅日常") -> PersonaScene.STOOL
            has("心动时刻") -> PersonaScene.INTIMACY
            has("摆烂", "躺平", "沙发瘫", "葛优躺") -> PersonaScene.LOUNGE
            has("奶茶", "珍珠", "茶饮", "快乐水") -> PersonaScene.TEA
            has("咖啡", "拿铁", "美式", "浓缩", "卡布奇诺") -> PersonaScene.COFFEE
            has("饮水", "喝水", "补水", "水杯", "水瓶", "吨吨", "白开水", "清泉打卡", "清润日常", "水润") -> PersonaScene.WATER
            has("蛋糕", "甜品", "甜点", "烘焙", "甜食", "甜蜜") -> PersonaScene.CAKE
            has("炸鸡", "鸡腿", "脆皮") -> PersonaScene.CHICKEN
            has("夜宵", "宵夜", "深夜食堂", "夜食") -> PersonaScene.NIGHT
            has("水果", "果盘", "果篮", "苹果", "草莓", "香蕉", "橙子") -> PersonaScene.FRUIT
            has("蛋白", "鸡胸", "鸡蛋", "增肌餐") -> PersonaScene.PROTEIN
            has("下厨", "掌勺", "做饭", "厨房", "烹饪", "便当", "自炊") -> PersonaScene.KITCHEN
            has("骑行", "骑车", "单车", "自行车", "骑手", "两轮漫游", "单车微风") -> PersonaScene.CYCLING
            has("跳绳", "轻跳", "轻盈节拍") -> PersonaScene.ROPE
            has("登山", "爬山", "徒步", "户外爬坡", "山间漫游", "山野步调") -> PersonaScene.HIKE
            has("爬坡", "坡度", "坡走", "向上漫步", "坡度节奏") -> PersonaScene.INCLINE
            has("专注", "学习", "读书", "心流") -> PersonaScene.STUDY
            has("花销", "记账", "账单", "小账本", "清爽账单") -> PersonaScene.EXPENSE
            has("日常收藏家", "日常拾光", "生活切片", "笔记", "随笔") -> PersonaScene.NOTES
            has("游泳", "泳池", "泳者", "泳道", "蛙泳", "自由泳", "水波") -> PersonaScene.SWIM
            has("瑜伽", "普拉提", "拉伸", "冥想", "舒展频率") -> PersonaScene.YOGA
            has("羽毛球", "网球", "乒乓", "球拍", "球场", "挥拍", "球友") -> PersonaScene.RACKET
            has("跳舞", "舞蹈", "舞动", "舞步", "街舞", "尊巴", "跳操", "健身操") -> PersonaScene.DANCE
            has("举铁", "撸铁", "力量", "肌肉", "健身房", "铁人", "力量频率") -> PersonaScene.STRENGTH
            has("跑向微风", "微风步频", "跑步", "跑者", "跑团", "马拉松", "晨跑", "夜跑", "慢跑", "奔跑") -> PersonaScene.RUN
            has("健走", "通勤步行", "饭后散步", "散步打卡", "轻步漫游", "轻步日常") -> PersonaScene.WALK
            has("散步", "步行", "步数", "户外", "徒步", "漫游", "漫步", "走路", "溜达", "登山", "爬山", "爬坡") -> PersonaScene.OUTDOOR
            has("早餐", "早饭") -> PersonaScene.BREAKFAST
            has("体重", "称重", "秤", "刻度", "曲线", "变化观察员", "轻盈轨迹") -> PersonaScene.WEIGHT
            has("熬夜", "夜猫", "晚睡", "不睡", "通宵", "守夜", "夜行") -> PersonaScene.NIGHTOWL
            has("早起", "晨光", "清晨", "晨型", "早鸟", "日出") -> PersonaScene.MORNING
            has("睡", "晚安", "好眠", "休息", "恢复", "被窝") -> PersonaScene.REST
            has("均衡", "平衡", "兼顾", "双修", "四边形", "稳态") -> PersonaScene.BALANCE
            has("舒展") -> PersonaScene.YOGA
            else -> null
        }
    }
    fun broad(text: String): PersonaScene? {
        fun has(vararg words: String) = words.any { it in text }
        return when {
            has("汗水", "燃脂", "健身", "运动", "活力", "动起来") -> PersonaScene.RUN
            has("吃", "饮食", "餐", "三餐", "饭", "营养", "光盘", "厨房") -> PersonaScene.FOOD
            has("节奏") -> PersonaScene.BALANCE
            has("充电") -> PersonaScene.REST
            has("打卡", "手账", "记录", "自律", "数据", "收藏") -> PersonaScene.CONSISTENCY
            else -> null
        }
    }
    if ("汗水邪教徒" in tag.orEmpty()) return PersonaScene.STRENGTH
    return specific(tag.orEmpty()) ?: specific(note.orEmpty())
        ?: broad(tag.orEmpty()) ?: broad(note.orEmpty())
        ?: when (reportMood(null, exerciseDays, foodDays, sleepMinutes)) {
            ReportMood.ACTIVITY -> PersonaScene.RUN
            ReportMood.FOOD -> PersonaScene.FOOD
            ReportMood.REST -> PersonaScene.REST
            else -> PersonaScene.CONSISTENCY
        }
}

internal val PersonaScene.reportIllustration: Int get() = illustration

internal val PersonaScene.traitKind: String get() = when (this) {
    PersonaScene.RUN, PersonaScene.STRENGTH, PersonaScene.SWIM, PersonaScene.RACKET, PersonaScene.DANCE -> "exercise"
    PersonaScene.CYCLING -> "cycling"
    PersonaScene.INCLINE -> "incline"
    PersonaScene.WALK, PersonaScene.OUTDOOR, PersonaScene.HIKE -> "hike"
    PersonaScene.ROPE -> "rope"
    PersonaScene.STUDY -> "study"
    PersonaScene.EXPENSE -> "expense"
    PersonaScene.NOTES -> "notes"
    PersonaScene.YOGA -> "yoga"
    PersonaScene.WEIGHT -> "body"
    PersonaScene.STOOL -> "stool"
    PersonaScene.INTIMACY -> "intimacy"
    PersonaScene.LOUNGE, PersonaScene.REST, PersonaScene.NIGHTOWL, PersonaScene.MORNING -> "sleep"
    PersonaScene.WATER -> "water"
    PersonaScene.COFFEE, PersonaScene.TEA -> "coffee"
    PersonaScene.CONSISTENCY, PersonaScene.BALANCE -> "journal"
    else -> "food"
}
