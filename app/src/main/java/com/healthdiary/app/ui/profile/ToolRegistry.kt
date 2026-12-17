package com.healthdiary.app.ui.profile

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.healthdiary.app.ui.icons.EaseGlyph
import com.healthdiary.app.R
import com.healthdiary.app.ui.icons.TabIcons
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.theme.BluePrimary
import com.healthdiary.app.ui.theme.BlueSecondary
import com.healthdiary.app.ui.theme.BuddyAccent
import com.healthdiary.app.ui.theme.MistPurple
import com.healthdiary.app.ui.theme.PeriodCoral
import com.healthdiary.app.ui.theme.StoolBrown

/**
 * 「我的」页里一个功能项的**唯一定义**。
 *
 * 这一份清单同时喂三处：
 * 1. 「我的」页分组里的行（按 [section] 归组）
 * 2. 「所有工具」图标墙（勾选过的那些）
 * 3. 「所有工具」的编辑弹层（可选的全部）
 *
 * 以前分组是手写死的、图标墙走的是抽屉那份 `ShortcutCatalog`，**同一件事存了两份**，
 * 结果是新功能加进分组后编辑弹层里能勾、图标墙里却查不到（`ToolCatalog` 里没有它）。
 * 现在加减功能只改 [ToolCatalog] 一处，三处自动跟着变。
 */
internal data class ToolDef(
    val id: String,
    /** 显示名。**存资源 id**——名字是文案，要跟语言走 */
    @StringRes val labelRes: Int,
    val icon: EaseGlyph,
    val route: String,
    /** 落在「我的」页哪个分组；[ToolSection.NONE] = 不进分组 */
    val section: ToolSection,
    /** 分组行右侧的副标题。⚠️ 别超 ~180dp（CJK 约 11dp/字）：过长会在窄屏折行，反而把页面撑高 */
    val sub: String = "",
    /**
     * 能不能被「所有工具」图标墙收走。
     *
     * 为 false 的项**不进编辑弹层**——不是「默认不勾」而是「根本不给勾」，
     * 免得用户勾了却永远等不到它出现。
     */
    val inGrid: Boolean = true,
    /**
     * 淡色底的强调色（图标底色 = 它 12~14% 透明度）。
     *
     * 刻意压着饱和度用：全局是「单一蓝 + 去饱和」的设计，一整页高饱和彩块会把它掀翻。
     * 只在图标底这一小块上给颜色，页面还是干净，但功能之间一眼能分辨。
     */
    val accent: Color = FallbackAccent
)

/** 目录里没写颜色的项的兜底色（和「身体数据」「小易」同一档蓝） */
internal val FallbackAccent = Color(0xFF3B82F6)

/** 「我的」页主列表的分组 */
internal enum class ToolSection(val title: String) {
    RECORD("记录"),
    STATS("计划与统计"),

    /** 永远落在页面最下方：备份 / 重置 / 主题都在里面，不能被收进一个默认折叠的分组 */
    SETTINGS("设置"),

    /** 不进「我的」页的任何分组（页面上另有入口） */
    NONE("")
}

/**
 * 「我的」页主列表从上到下的分组顺序。
 *
 * ⚠️ 顺序和条数变了必须同步 [ProfileSectionAnchor] 里的下标。
 * 「设置」不在这里——它排在「所有工具」之后，位置是写死的。
 */
internal val GridSections = listOf(ToolSection.RECORD, ToolSection.STATS)

/**
 * 全部功能。**这是唯一的工具清单**，分组顺序 = 这里的书写顺序。
 *
 * 每项都必须是能直接跳页的（区块锚点这类东西放进来没有意义）。
 */
internal val ToolCatalog: List<ToolDef> = listOf(
    // ---- 记录 ----
    ToolDef(
        "body", R.string.tool_body, EaseIcons.MonitorWeight, Routes.BODY, ToolSection.RECORD,
        sub = "身高 · 体重 · 腰围 · 体脂率 · 日历视图",
        accent = Color(0xFF3B82F6)
    ),
    ToolDef(
        "water", R.string.tool_water, EaseIcons.WaterDrop, Routes.WATER, ToolSection.RECORD,
        sub = "快捷加水、饮水目标与统计",
        accent = Color(0xFF06B6D4)
    ),
    ToolDef(
        "sleep", R.string.tool_sleep, EaseIcons.Nightlight, Routes.SLEEP, ToolSection.RECORD,
        sub = "入睡起床时间 · 时长 · 质量",
        accent = Color(0xFF8B5CF6)
    ),
    // 「餐食日记」已并入这一页（2026-10）：两页本来就是同一个问题
    // 「这个月每天吃了什么」，留着只会让人在两个相似页面之间犹豫
    ToolDef(
        "sticker_calendar", R.string.tool_sticker_calendar, EaseIcons.FoodCalendar, Routes.STICKER_CALENDAR,
        ToolSection.RECORD, sub = "按日期回看餐食和贴纸",
        accent = Color(0xFFEC4899)
    ),
    // 便便模块：新增项**追加在列表尾部**——在既有分组内部增删行不会改变 LazyColumn 的
    // item 数量，ProfileSectionAnchor 的 2/3/4 因此不受影响
    ToolDef(
        "stool", R.string.tool_stool, EaseIcons.GutDiary, Routes.STOOL, ToolSection.RECORD,
        sub = "日历视图 · 颜色形态 · 肠道测评",
        accent = StoolBrown
    ),
    ToolDef(
        "blood_sugar", R.string.tool_blood_sugar, EaseIcons.HealthAndSafety, Routes.BLOOD_SUGAR, ToolSection.RECORD,
        sub = "日 / 月 / 全部 · 血糖目标与趋势",
        accent = Color(0xFFEB6F63)
    ),
    ToolDef(
        "blood_pressure", R.string.tool_blood_pressure, EaseIcons.FavoriteBorder, Routes.BLOOD_PRESSURE, ToolSection.RECORD,
        sub = "收缩压 · 舒张压 · 静息心率 · 复诊导出",
        accent = Color(0xFFE05A5A)
    ),
    ToolDef(
        "medical_exam", R.string.tool_medical_exam, EaseIcons.EditNote, Routes.MEDICAL_EXAM, ToolSection.RECORD,
        sub = "化验单 AI 提取 · 历年指标趋势对比",
        accent = Color(0xFF0EA5E9)
    ),

    // 原来这四项单独占一个「更多记录」分组，默认又被图标墙收走了，于是那个分组
    // 长期只剩「亲密记录」一行——**一个分组标题只挂着一条内容**，反而最扎眼。
    // 分组撤掉，这几项并入「记录」；亲密记录则整体移出「我的」页（见下）。
    ToolDef(
        "foodbook", R.string.tool_foodbook, EaseIcons.FoodLibrary, Routes.FOODBOOK, ToolSection.RECORD,
        sub = "收藏常吃的食物 · 一键加入今日饮食",
        accent = Color(0xFFEF4444)
    ),
    ToolDef(
        "collage", R.string.tool_collage, EaseIcons.Collage, Routes.dietPoster(com.healthdiary.app.util.DateUtils.today()), ToolSection.RECORD,
        sub = "换模板、做食物贴纸和分享图",
        accent = Color(0xFF14B8A6)
    ),
    ToolDef(
        "notes", R.string.tool_notes, EaseIcons.EditNote, Routes.NOTES, ToolSection.RECORD,
        sub = "用文字、照片和贴纸记生活",
        accent = Color(0xFF6366F1)
    ),
    ToolDef(
        "recipes", R.string.tool_recipes, EaseIcons.MenuBook, Routes.RECIPES, ToolSection.RECORD,
        sub = "收藏、查看和编辑食谱",
        accent = Color(0xFF84CC16)
    ),

    ToolDef(
        "life_collection", R.string.tool_life_collection, EaseIcons.PhotoLibrary, "profile/life", ToolSection.RECORD,
        sub = "收藏照片和生活片段", accent = BluePrimary
    ),
    ToolDef("important_days", R.string.tool_important_days, EaseIcons.ImportantDays, "profile/life?section=days", ToolSection.RECORD,
        sub = "记录纪念日和剩余天数", accent = BluePrimary),
    ToolDef("life_calendar", R.string.tool_life_calendar, EaseIcons.LifeCalendar, "profile/life?section=calendar", ToolSection.RECORD,
        sub = "按时间翻看照片与生活记录", accent = BluePrimary),
    // ---- 计划与统计 ----
    ToolDef(
        "plan", R.string.tool_plan, EaseIcons.Flag, Routes.PLAN, ToolSection.STATS,
        sub = "目标 · 计划内容 · 每日执行",
        accent = Color(0xFFF59E0B)
    ),
    ToolDef(
        "expenses", R.string.tool_expenses, EaseIcons.Payments, Routes.EXPENSES, ToolSection.STATS,
        sub = "收支记账 · 饮食价格 · 趋势分类",
        accent = Color(0xFF10B981)
    ),
    ToolDef(
        "reports", R.string.tool_reports, EaseIcons.BarChart, Routes.REPORTS, ToolSection.STATS,
        sub = "周月报告 · 记录统计 · 小易解读",
        accent = Color(0xFF0EA5E9)
    ),
    ToolDef(
        "chat", R.string.tool_chat, EaseIcons.SkinChat, Routes.CHAT, ToolSection.STATS,
        sub = "用聊天记录或查询数据",
        accent = Color(0xFF3B82F6)
    ),
    // ⚠️ 新增项**追加在分组尾部**：在既有分组内部加一行不改变 LazyColumn 的 item 数量，
    // `ProfileSectionAnchor` 的 2/3 是**分组下标**，因此不受影响。
    // 千万不要为它新开一个分组——那会让锚点整体错位一格。
    //
    // 命名取中性的「周期记录」（不用更直白的说法），图标用循环箭头、
    // 配色用低饱和珊瑚粉：需求就是「低调、不在首页常驻展示」，
    // 但入口本人在「我的」页靠后位置要能找到。
    ToolDef(
        "period", R.string.tool_period, EaseIcons.Loop, Routes.PERIOD, ToolSection.STATS,
        sub = "周期 · 症状 · 预测",
        accent = PeriodCoral
    ),
    // 今日行程：主入口在首页那张卡，这里只是「所有工具」里能找到它。
    // **追加在分组尾部**（见周期记录那条的说明：新增分组会让 ProfileSectionAnchor 整体错位）。
    //
    // route 用不带日期的 `Routes.AGENDA`：日期是**可选**参数、缺省即今天，
    // 所以这里不能在目录里写死一个日期——ToolCatalog 是进程级的常量，
    // 写死的话开着 App 跨过零点，点进去就变成昨天了。
    ToolDef(
        "agenda", R.string.tool_agenda, EaseIcons.EventNote, Routes.AGENDA, ToolSection.STATS,
        sub = "安排日程、课程、排班和任务",
        accent = BlueSecondary
    ),
    ToolDef(
        "medicine", R.string.tool_medicine, EaseIcons.LocalPharmacy, Routes.MEDICINE, ToolSection.NONE,
        sub = "用药记录与提醒",
        accent = BlueSecondary
    ),

    ToolDef(
        "study", R.string.tool_study, EaseIcons.School, Routes.STUDY, ToolSection.STATS,
        sub = "学习计划、专注计时与统计",
        // 主色取项目主题蓝（`BluePrimary`），和其余工具同一个规矩：**一枚低饱和色 + 淡底圆牌**。
        // 上一版用的是 `BlueSecondary`（那支偏灰的蓝，只有「今日行程」在用），
        // 摆在其它工具中间明显比人家淡一档 —— 图标系统里不该有第二种"淡"。
        // 图形留在 EaseIcons.School（线性、学士帽 → 学习/成长），和其余工具同一套线性图标。
        accent = BluePrimary
    ),

    // ---- 页面上另有入口：不占「我的」页的分组、也不进「所有工具」 ----

    // 亲密记录**刻意不在「我的」页露脸**。
    // 它原来挂在「更多记录」分组里，可那个分组默认只剩它一条——等于专门为它立了个标题，
    // 「低调」的初衷正好落空。现在入口下沉到「设置 → 隐私」里的一行纯文字，
    // 和「进入验证」开关放在同一张卡上：想开锁的人正好在那儿。
    //
    // 进入验证（系统指纹/密码/图案）在 `ui/privacy/PrivacyGate.kt`，
    // 亲密记录的三个页面都套了它，开关是设置页那个「进入隐私模块需要验证」。
    // 图标用月亮（不用心形），配色用低饱和雾紫——万一以后要在这里画出来，配色是现成的。
    ToolDef(
        "intimacy", R.string.tool_intimacy, TabIcons.MoonFilled, Routes.INTIMACY, ToolSection.NONE,
        inGrid = false,
        accent = MistPurple
    ),

    // 「编辑档案」点档案卡就是，「我的徽章」点连续打卡卡就是——两处都有更顺手的位置，
    // 摆成一行反而多占地方。放在这里只是为了抽屉里那份清单能引用到同一个定义。
    ToolDef(
        "profile_edit", R.string.tool_profile_edit, EaseIcons.Edit, Routes.PROFILE_EDIT, ToolSection.NONE,
        inGrid = false
    ),
    ToolDef(
        "badges", R.string.tool_badges, EaseIcons.EmojiEvents, Routes.BADGES, ToolSection.NONE,
        inGrid = false
    ),

    // ---- 设置 ----
    // 底色原来和「编辑档案」共用 0xFF64748B 板岩灰——那个色在 14% 透明度下铺到暖白卡面上
    // 只剩一点点灰，看着像「没有底色」。换成一组深的蓝：14% 铺出来正好是浅蓝底，
    // 图标本身是深蓝，和用户想要的「浅蓝底 + 深蓝图标」是同一个效果。
    // 刻意比 body/chat 的 0xFF3B82F6 深一档，避免和「身体数据」「小易」撞成一片。
    ToolDef(
        "settings", R.string.tool_settings, EaseIcons.Settings, Routes.SETTINGS, ToolSection.SETTINGS,
        sub = "主题 · 背景 · 备份 · 重置",
        inGrid = false,
        accent = Color(0xFF1D4ED8)
    )
).filter { com.healthdiary.app.BuildConfig.LIFE_COMPANION_ENABLED || it.id !in LifeToolIds }

internal val LifeToolIds: List<String> get() = listOf("life_collection", "important_days", "life_calendar")
internal val NewFavoriteToolIds: List<String> get() = if (com.healthdiary.app.BuildConfig.LIFE_COMPANION_ENABLED) listOf("life_collection", "important_days") else emptyList()

/** 能被「所有工具」收走的功能（编辑弹层列的就是这些） */
internal val GridTools: List<ToolDef> = ToolCatalog.filter { it.inGrid }

/** 按 id 取定义；找不到返回 null（历史配置里可能存着已经删掉的功能） */
internal fun toolById(id: String): ToolDef? = ToolCatalog.firstOrNull { it.id == id }

/**
 * 「所有工具」的预置内容：平时藏在各分组里、不常翻的那些。
 *
 * ⚠️ 这里只放 id，标签/图标/路由一律回到 [ToolCatalog] 取，
 * 免得改了分组里的名字、图标墙上还是旧的。
 */
internal val DefaultToolIds: List<String> = listOf(
    "body", "water", "sleep", "sticker_calendar", "foodbook",
    "collage", "notes", "recipes"
) + NewFavoriteToolIds

/** 已经在「所有工具」里的 id：上面的分组要按它把对应的行摘掉，避免同一个功能出现两次 */
internal fun toolIdSet(ids: List<String>): Set<String> = ids.toSet()

/**
 * **全 App 唯一的工具顺序。**「我的」页的分组、「所有工具」的图标墙、编辑弹层
 * 三处都按它排，不允许任何一处另存一份。
 *
 * 规则：用户存下来的顺序在前（那就是他在编辑弹层里拖出来的次序），
 * 剩下还没被他编排过的工具按 [ToolCatalog] 的书写顺序接在后面。
 *
 * 两条性质：
 * - **认不出的 id 直接丢掉**（功能下线、老配置残留），否则拖拽的下标会整体错位一格——
 *   表现是「拖第一行、第二行跟着动」；
 * - **结果永远包含全部目录项**，所以在编辑弹层里勾一下、拖一下，分组那边立刻是同一个顺序。
 *
 * ⚠️ 以前「我的」页分组是直接 `ToolCatalog.filter { section }` 的：那是**目录书写顺序**，
 * 和用户在图标墙上排出来的顺序是两套。用户把「笔记」拖到最前面，分组里它还在原位——
 * 「两个页面各排各的」说的就是这件事。
 */
internal fun orderedToolIds(stored: List<String>): List<String> {
    val known = ToolCatalog.map { it.id }
    val seen = mutableSetOf<String>()
    val out = ArrayList<String>(known.size)
    stored.forEach { id -> if (id in known && seen.add(id)) out += id }
    known.forEach { id -> if (seen.add(id)) out += id }
    return out
}

/** [orderedToolIds] 的下标表：分组按它排序，比每次 `indexOf` 快也更好读 */
internal fun toolOrderIndex(stored: List<String>): Map<String, Int> =
    orderedToolIds(stored).withIndex().associate { (i, id) -> id to i }
