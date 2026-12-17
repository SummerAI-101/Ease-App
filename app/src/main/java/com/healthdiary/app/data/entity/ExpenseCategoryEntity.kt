package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 记账分类（可自定义）。
 *
 * 表名用 `expense_category` 而不是 `category`：后者太泛，将来若出现「食物分类表」之类
 * 会撞名，也难 grep。
 *
 * ⚠️ **记录里存的是分类「名」字符串**（`expense_entry.category` / `food_record.expenseCategory`），
 * 不是外键 id。所以删掉一个分类不会让历史记录的字段失效——名字还在，只是颜色/图标回退成默认灰。
 * 这也是为什么预置分类不允许删：它们的名字被大量历史数据引用，删了会让整个饼图变得没有区分度。
 */
@Entity(tableName = "expense_category")
data class ExpenseCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    /** 图标**键**（如 "restaurant"），UI 侧映射成 EaseGlyph——Room 存不了矢量图 */
    val icon: String,
    /** ARGB 颜色值，存 Long */
    val color: Long,
    /** 预置分类：不可删除、不可改图标（避免历史记录的分类显示突然变样） */
    val isDefault: Boolean = false,
    val sortOrder: Int = 0,
    /**
     * 0=支出 1=收入。原有的两套固定分类是分开的（「工资」不该混进支出饼图），
     * 自定义分类同样要分边，否则收入那边会冒出一堆支出分类。
     */
    @ColumnInfo(defaultValue = "0") val isIncome: Int = 0
)

/** 图标键：UI 侧 `expenseCategoryIcon(key)` 映射。预置分类用到的就是这几个 */
object CategoryIcons {
    const val RESTAURANT = "restaurant"
    const val DRINK = "drink"
    const val COOKIE = "cookie"
    const val BUS = "bus"
    const val BAG = "bag"
    const val HOME = "home"
    const val PAYMENTS = "payments"

    // ---- 2026-09 扩充：7 → 26 ----
    // ⚠️ 这些 key **存在数据库里**（`ExpenseCategoryEntity.icon` 是字符串）。
    // 所以：**只能加，不能删也不能改**——删/改会让老分类解析不出来
    // （好在 `expenseCategoryIcon` 有 `else` 兜底，不会崩，只是图标回退成默认）。
    const val FASTFOOD = "fastfood"        // 快餐
    const val CAFE = "cafe"                // 咖啡
    const val GROCERY = "grocery"          // 买菜
    const val CAR = "car"                  // 用车
    const val TAXI = "taxi"                // 打车
    const val TRAIN = "train"              // 公交/地铁
    const val FLIGHT = "flight"            // 出行
    const val SCHOOL = "school"            // 学习
    const val BOOK = "book"                // 书籍
    const val GAME = "game"                // 娱乐
    const val MOVIE = "movie"              // 影音
    const val SPORT = "sport"              // 运动
    const val MEDICAL = "medical"          // 医疗
    const val PHARMACY = "pharmacy"        // 药品
    const val PET = "pet"                  // 宠物
    const val GIFT = "gift"                // 礼物
    const val BEAUTY = "beauty"            // 美容
    const val CLOTHES = "clothes"          // 服饰
    const val PHONE = "phone"              // 通讯
    const val WIFI = "wifi"                // 网费
    const val BOLT = "bolt"                // 水电
    const val LAUNDRY = "laundry"          // 日用
    const val SAVINGS = "savings"          // 储蓄
    const val BANK = "bank"                // 还款/理财
    const val WORK = "work"                // 工作/收入
    const val SUBSCRIPTIONS = "subscriptions"
    const val AI = "ai"
    const val HOTEL = "hotel"
    const val AWARD = "award"
    const val PART_TIME = "part_time"
    const val SUBSIDY = "subsidy"
    const val REIMBURSEMENT = "reimbursement"
    const val INVESTMENT = "investment"
    const val WALLET = "wallet"
    const val MUSIC = "music"
    const val CAMERA = "camera"
    const val BABY = "baby"
    const val BICYCLE = "bicycle"
    const val REPAIR = "repair"
    const val COMPUTER = "computer"
    const val LAUNDRY_BASKET = "laundry_basket"
    const val GARDEN = "garden"
    const val INSURANCE = "insurance"
    const val DONATION = "donation"
    const val DELIVERY = "delivery"
    const val PALETTE = "palette"

    /**
     * 自定义分类可选的全部图标。
     * ⚠️ 顺序即弹窗里的排列顺序，**新加的往后追**，别插在中间——
     * 插在中间会让老用户"习惯点的位置"变掉。
     */
    val all = listOf(
        // 吃
        RESTAURANT, DRINK, COOKIE, FASTFOOD, CAFE, GROCERY,
        // 行
        BUS, CAR, TAXI, TRAIN, FLIGHT,
        // 购物与生活
        BAG, CLOTHES, BEAUTY, GIFT, LAUNDRY,
        // 居家
        HOME, BOLT, WIFI, PHONE,
        // 休闲与成长
        SCHOOL, BOOK, GAME, MOVIE, SPORT,
        // 健康
        MEDICAL, PHARMACY, PET,
        // 钱
        SAVINGS, BANK, WORK, PAYMENTS,
        SUBSCRIPTIONS, AI, HOTEL, AWARD, PART_TIME, SUBSIDY, REIMBURSEMENT, INVESTMENT, WALLET,
        MUSIC, CAMERA, BABY, BICYCLE, REPAIR, COMPUTER, LAUNDRY_BASKET, GARDEN, INSURANCE, DONATION,
        DELIVERY, PALETTE
    )
}

/** 色板包含预设色和给自定义分类预留的颜色。 */
val CategoryColorChoices = listOf(
    // 原有 8 个，顺序不动（老用户挑惯的位置不变）
    0xFFF0A546, 0xFF6B9E9B, 0xFFE58BA8, 0xFF5B8DEF,
    0xFF9C7BDD, 0xFF4CAF8D, 0xFF7E9E5B, 0xFFB0BEC5,
    // 2026-09 扩充到 18：一律取 Material 300 档那种**柔和的**，
    // 守住上面那条「避免出现刺眼的纯色」的调性
    0xFFE57373, 0xFFF06292, 0xFFBA68C8, 0xFF7986CB,
    0xFF4FC3F7, 0xFF4DB6AC, 0xFF81C784, 0xFFFFD54F,
    0xFFA1887F, 0xFF90A4AE,
    0xFFC77842, 0xFF497D96, 0xFF9B5A8A, 0xFFAA6353, 0xFF567F52, 0xFF8062AD,
    0xFF478D7F, 0xFFC07990, 0xFF6B72A8, 0xFFB68647, 0xFF4F86A0, 0xFFA06840,
    0xFFB45B75, 0xFF627892, 0xFFC4655F, 0xFF75943F, 0xFFA46CB5, 0xFF6D8C98,
    0xFF377F81, 0xFFD08D7A, 0xFF938253, 0xFF6578C3, 0xFF668F6D, 0xFFCE7A60,
    0xFF9587B8, 0xFFAF8E68, 0xFF597766, 0xFFB2759D, 0xFF6C8ABA, 0xFFC19654,
    0xFF7775A0, 0xFFB36D67, 0xFF418A9C, 0xFF9B805E, 0xFF867A96, 0xFF568897
)

/** 预设分类用收支方向与名称关联账目，已发布的名称应保持稳定。 */
private val expenseCategoryPresets = run {
    fun row(name: String, icon: String, color: Long, order: Int, income: Int) =
        ExpenseCategoryEntity(
            name = name, icon = icon, color = color,
            isDefault = true, sortOrder = order, isIncome = income
        )
    listOf(
        // 支出
        row("正餐", CategoryIcons.RESTAURANT, 0xFFF0A546, 0, 0),
        row("饮品", CategoryIcons.DRINK, 0xFF6B9E9B, 1, 0),
        row("购物", CategoryIcons.BAG, 0xFF9C7BDD, 2, 0),
        row("零食", CategoryIcons.COOKIE, 0xFFE58BA8, 3, 0),
        row("交通", CategoryIcons.BUS, 0xFF5B8DEF, 4, 0),
        row("日用", CategoryIcons.LAUNDRY, 0xFF4CAF8D, 5, 0),
        row("娱乐", CategoryIcons.MOVIE, 0xFFBA68C8, 6, 0),
        row("运动", CategoryIcons.SPORT, 0xFF7E9E5B, 7, 0),
        row("通信", CategoryIcons.PHONE, 0xFF497D96, 8, 0),
        row("学习", CategoryIcons.SCHOOL, 0xFFB68647, 9, 0),
        row("药物", CategoryIcons.PHARMACY, 0xFF7986CB, 10, 0),
        row("医疗", CategoryIcons.MEDICAL, 0xFFE57373, 11, 0),
        row("买菜", CategoryIcons.GROCERY, 0xFF81C784, 12, 0),
        row("服饰", CategoryIcons.CLOTHES, 0xFFF06292, 13, 0),
        row("美妆", CategoryIcons.BEAUTY, 0xFF9B5A8A, 14, 0),
        row("住房", CategoryIcons.HOME, 0xFFA1887F, 15, 0),
        row("水电", CategoryIcons.BOLT, 0xFFFFD54F, 16, 0),
        row("出游", CategoryIcons.FLIGHT, 0xFF4FC3F7, 17, 0),
        row("住宿", CategoryIcons.HOTEL, 0xFFAA6353, 18, 0),
        row("宠物", CategoryIcons.PET, 0xFF567F52, 19, 0),
        row("礼物", CategoryIcons.GIFT, 0xFFC77842, 20, 0),
        row("游戏", CategoryIcons.GAME, 0xFF8062AD, 21, 0),
        row("会员订阅", CategoryIcons.SUBSCRIPTIONS, 0xFF4DB6AC, 22, 0),
        row("AI工具", CategoryIcons.AI, 0xFF6B72A8, 23, 0),
        row("其他", CategoryIcons.PAYMENTS, 0xFFB0BEC5, 24, 0),
        // 收入
        row("工资", CategoryIcons.WORK, 0xFF478D7F, 0, 1),
        row("奖金", CategoryIcons.AWARD, 0xFFA06840, 1, 1),
        row("兼职", CategoryIcons.PART_TIME, 0xFF4F86A0, 2, 1),
        row("补贴", CategoryIcons.SUBSIDY, 0xFF627892, 3, 1),
        row("红包", CategoryIcons.WALLET, 0xFFC4655F, 4, 1),
        row("报销", CategoryIcons.REIMBURSEMENT, 0xFFA46CB5, 5, 1),
        row("理财", CategoryIcons.INVESTMENT, 0xFF75943F, 6, 1),
        row("其他", CategoryIcons.SAVINGS, 0xFF90A4AE, 7, 1)
    )
}

fun defaultExpenseCategories(): List<ExpenseCategoryEntity> = expenseCategoryPresets

/** 历史条目可使用旧名取样式，统计仍按原始分类名分组。 */
fun expenseCategoryPreset(name: String?, isIncome: Boolean = false): ExpenseCategoryEntity? {
    val presetName = if (isIncome) name else when (name?.lowercase()) {
        "电话费", "话费", "通讯" -> "通信"
        "学习用品" -> "学习"
        "药品" -> "药物"
        "游戏氪金", "游戏充值" -> "游戏"
        "ai" -> "AI工具"
        else -> name
    }
    return expenseCategoryPresets.firstOrNull { it.name == presetName && (it.isIncome == 1) == isIncome }
}
