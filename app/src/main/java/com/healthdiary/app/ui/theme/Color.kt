package com.healthdiary.app.ui.theme

import androidx.compose.ui.graphics.Color

// ===========================================================================
// 2026-10-01 统一视觉规范（用户给的定稿）
//
// 这一组是**全 App 卡片与文字的基准色**，具体页面不要再各自发明灰阶。
// 明/暗两套都要给：暗色下不能直接套用亮色值（对比度会塌）。
// ===========================================================================

/** 卡片底：一律纯白。只有「今日摄入」允许极淡蓝（[CardTintBlue]） */
val CardWhite = Color(0xFFFFFFFF)
val CardWhiteDark = Color(0xFF171B21)

/** 卡片描边。1dp，比正文浅得多，只负责把卡片从页面底色上「切」出来 */
val CardStroke = Color(0xFFE7EAF1)
val CardStrokeDark = Color(0xFF2A3038)

/** 页面底色：冷调浅灰。白卡必须压在**中性偏冷**的底上才不会显脏 */
val PageBg = Color(0xFFF4F6FA)
val PageBgDark = Color(0xFF0F1216)

/** 卡片标题 / 主数字：深灰，不用纯黑（纯黑在浅底上发硬） */
val TextPrimary = Color(0xFF1D2330)
val TextPrimaryDark = Color(0xFFE6E8EC)

/** 次要文字：标签、说明、右侧辅助文字 */
val TextSecondary = Color(0xFF6B7385)
val TextSecondaryDark = Color(0xFFA4ABB6)

/**
 * 三级文字：**最小号的辅助说明**（「基于身高 182 cm」这种附注、底部导航未选中态）。
 *
 * 比 [TextSecondary] 再淡一档——它不是「要读的内容」，是「点开才知道的补充」。
 * 2026-10-02 从 `HealthDiaryRoot` 里那个 private 的 `NavUnselectedGray` 提上来的：
 * 底部导航未选中色和卡片里的附注本来就是同一个灰，不该在两边各写一遍字面量。
 */
val TextTertiary = Color(0xFF8A94A8)
val TextTertiaryDark = Color(0xFF949BAA)

/** 卡片内部的分隔线 / 进度条底轨 */
val SubtleFill = Color(0xFFF1F3F7)
val SubtleFillDark = Color(0xFF22272E)

/** 「今日摄入」卡专用：极淡蓝底。**全 App 唯一允许有底色的卡** */
val CardTintBlue = Color(0xFFF6F8FF)
val CardTintBlueDark = Color(0xFF1B2130)

// ---- 品牌蓝（克制：仅用于进度环 / 关键数字 / 选中态，不做大面积铺色）----
val BluePrimary = Color(0xFF5577E8)
val BlueOnPrimary = Color(0xFFFFFFFF)
val BlueContainer = Color(0xFFE3EAFB)
val BlueOnContainer = Color(0xFF1B3A7A)
val BlueSecondary = Color(0xFF6E8FC9)

// ---- 浅色（米白纸底 + 暖白卡片）----
// 底色带一点暖 + 上面那层极淡的纸纹，才是「纸」而不是「灰」
val LightBackground = Color(0xFFF7F3EA)
// 卡片必须跟着一起转暖：米白底配纯白卡，卡片会显得发蓝、像浮在纸上面
val LightSurface = Color(0xFFFFFDF8)
val LightSurfaceVariant = Color(0xFFF1ECE1)
val LightOnSurface = Color(0xFF17181B)
val LightOnSurfaceVariant = Color(0xFF5C6169)
val LightOutline = Color(0xFFE3E5EA)          // 极细卡片边框

// ---- 纯白主题（#FFFFFF 底 + #FFFFFF 卡片，靠描边 + 轻投影分层）----
// 只换「中性色」：背景/卡片/轨道/边框。主色、语义色、图表色两套主题完全共用，
// 所以加新主题时也只需要给出这几个中性色，不用碰任何页面代码。
//
// ⚠️ 这套的卡片和页面底色**完全相同**（都是纯白），区分只能靠
// 「1dp 描边 + 2dp 投影」——见 ThemePalette.cardElevation。
// 所以这里的 outlineVariant 必须真的看得见（#EBEBEB），而 surfaceVariant
// 要留出足够反差（#EAEAEA），否则卡片里的进度环轨道/胶囊会糊在白色里。
val PureBackground = Color(0xFFFFFFFF)
val PureSurface = Color(0xFFFFFFFF)
val PureSurfaceVariant = Color(0xFFEAEAEA)
val PureOutlineVariant = Color(0xFFEBEBEB)   // 极细卡片边框

// ---- 深色 ----
val DarkBackground = Color(0xFF0F1216)
val DarkSurface = Color(0xFF171B21)
val DarkSurfaceVariant = Color(0xFF22272E)
val DarkOnSurface = Color(0xFFE6E8EC)
val DarkOnSurfaceVariant = Color(0xFFA4ABB6)
val DarkOutline = Color(0xFF2A3038)

// 纯白主题的深色版：中性灰阶（上面的深色带一点冷调，两套在深色下也要能分辨出来，
// 否则用户开着深色模式切主题会觉得「没反应」）
val PureDarkBackground = Color(0xFF121212)
val PureDarkSurface = Color(0xFF1E1E1E)
val PureDarkSurfaceVariant = Color(0xFF2A2A2A)
val PureDarkOutline = Color(0xFF3A3A3A)
val PureDarkOutlineVariant = Color(0xFF333333)

// ---- 图表固定色（数据可视化用）----
// 2026-09-29 整组提高了一档饱和度：原来那组（#4A90E2 / #57A6A0 / #93A1B4）三者灰度接近，
// 缩成首页那几根细条之后几乎分不出谁是谁。**脂肪从灰蓝换成橙**是这次拉开色相的关键一步。
// ⚠️ 这三个是**全 App 共用**的：饮食页的营养素饼图也读它们，改这里两处一起变。
val ProteinColor = Color(0xFF4C6FE0)   // 蛋白质 · 蓝
val CarbColor = Color(0xFF2FA58A)      // 碳水 · 绿
val FatColor = Color(0xFFE79A3C)       // 脂肪 · 橙

internal val ActivityGreenLight = Color(0xFF61A899)
internal val ActivityGreenDark = Color(0xFF7FC4B4)
internal val ActivityPurpleLight = Color(0xFF9D8CC8)
internal val ActivityPurpleDark = Color(0xFFB7A7DC)
val WaterColor = Color(0xFF3E8FD1)     // 水 · 水蓝

// ---- 首页「今日摄入」卡专用 ----
// 极浅蓝渐变底：这张卡是首页的主视觉，用底色把它从其余白卡里抬出来。
// （项目原本的规定是「卡底一律不动」，见下面那段注释；这里是**用户明确要求**的例外，只此一张卡。）
val IntakeCardFrom = Color(0xFFF3F6FF)
val IntakeCardTo = Color(0xFFFFFFFF)
val IntakeCardFromDark = Color(0xFF1B2130)
val IntakeCardToDark = Color(0xFF171B24)
/** 进度圈 / 营养素条的底轨：极浅灰蓝 */
val IntakeTrack = Color(0xFFE8ECF5)
val IntakeTrackDark = Color(0xFF2A3038)

// ---- 首页「减重进度」卡专用：极浅绿渐变底 ----
val WeightCardFrom = Color(0xFFF4FAF5)
val WeightCardTo = Color(0xFFFFFFFF)
val WeightCardFromDark = Color(0xFF16211A)
val WeightCardToDark = Color(0xFF141A17)
/** 弧线底轨：**中性浅灰，不带绿**（带绿的底轨会和已完成的绿弧糊成一片） */
val ArcTrack = Color(0xFFE4E7EA)
val ArcTrackDark = Color(0xFF2B3033)
/** 弧线已完成部分：饱和一档的浅绿 → 深绿 */
val ArcGreenLight = Color(0xFF7ED9A0)
val ArcGreenDark = Color(0xFF2FB36B)
/** 半圆内侧的半球光晕中心色。透明度由调用方按明暗模式给 */
val ArcInnerGlow = Color(0xFFCFF0DC)

// ---- 首页卡片强调色（语义上色）----
// 只落在**图标底 + 关键数字**上，卡底/边框一律不动。
// 理由：本 App 有纸底纸纹 + 深色模式 + 自定义背景图三种叠加，彩色卡底每种组合都要单独适配，
// 而且会跟米白纸底的调性打架——那正是 V26 特意躲开的坑。
val AccentGap = Color(0xFFE08A2E)      // 热量缺口 · 琥珀
val AccentWeight = Color(0xFF3D6FE0)   // 当前体重 · 蓝（同主色）
val AccentTarget = Color(0xFF8B6FD1)   // 目标体重 · 紫
val AccentOk = Color(0xFF34A853)       // 达成 · 绿
val AccentOver = Color(0xFFE5533D)     // 超标 · 橙红

// ---- 食物分类色（搜索页/计划页列表左侧那个圆形图标底用）----
// 和上面的强调色同一个约定：**只落在图标底 + 关键数字**，不做卡底铺色。
// 底色一律 accent.copy(alpha = 0.14f)，所以这里选的是「拉开色相」的中低饱和色，
// 十一个分类都要能一眼分开；深浅由 alpha 决定，不靠本身明暗。
// 分类名 → 色的映射在 ui/components/FoodCategoryVisuals.kt。
val FoodCatCanteen = Color(0xFFE08A2E)   // 食堂外卖 · 橙
val FoodCatStaple = Color(0xFFE0B93E)    // 主食 · 金黄
val FoodCatProtein = Color(0xFFD9736B)   // 肉蛋奶 · 珊瑚红
val FoodCatVeggie = Color(0xFF4CAF8D)    // 蔬菜 · 绿
val FoodCatFruit = Color(0xFFE58BA8)     // 水果 · 粉
val FoodCatBean = Color(0xFF57A6A0)      // 豆制品 · 青
val FoodCatDrink = Color(0xFF5B8DEF)     // 饮品 · 蓝
val FoodCatSnack = Color(0xFF9C7BDD)     // 零食 · 紫
val FoodCatNut = Color(0xFFC49A6C)       // 坚果 · 杏棕
val FoodCatSeasoning = Color(0xFF8D6E63) // 调味 · 深棕
val FoodCatOther = Color(0xFFB0BEC5)     // 其他 · 灰

/**
 * 「添加食物」列表行里那个热量数字的暖珊瑚色。
 *
 * ⚠️ 和 [AccentGap]（琥珀，全 App 的「热量缺口」语义色）**是两个色，不是笔误**：
 * AccentGap 回答的是「今天还能吃多少」，只出现在首页进度环 / 热量缺口卡 / 热量详情；
 * 这个颜色只是列表行里一个**要跳出来的数字**（一列食物里被横向比较的就是它）。
 * 哪天有人想把两者合一，先想清楚这件事。
 */
val FoodKcal = Color(0xFFD85A30)

/**
 * 「淡蓝底 + 蓝字」的小控件（数量徽章 / 编辑胶囊 / 分段胶囊容器 / 时间胶囊…）。
 *
 * ⚠️ 三个浅色值刻意给得很近（#E4E9FF / #E8ECFF / #EBEFFF）—— 它们分别对应
 * 徽章、胶囊、胶囊容器三种体量，叠在一起时深浅差一点才分得出层次。
 * 深色下换成实色，**不是把浅色加透明度**：浮层内部用 alpha 会混出一层脏色。
 *
 * 字色浅色下是 #3D5BD9；深色下必须换成更亮的一支，否则蓝字压深蓝底读不出来。
 */
val SoftBlueLight = Color(0xFFE4E9FF)
val SoftBlueCapsuleLight = Color(0xFFE8ECFF)
val SoftBlueTrackLight = Color(0xFFEBEFFF)
val SoftBlueTextLight = Color(0xFF3D5BD9)
val SoftBlueDark = Color(0xFF2A3346)
val SoftBlueCapsuleDark = Color(0xFF2C3549)
val SoftBlueTrackDark = Color(0xFF232A38)
val SoftBlueTextDark = Color(0xFFA8BCFF)

// ---- 便便模块 ----
// 主题棕只落在「今天」的实心圆底、日历上的记录小圆点、保存按钮上，
// 不做卡底铺色（同上面的强调色约定）。
val StoolBrown = Color(0xFF9C6B4A)       // 主题棕
val StoolBrownSoft = Color(0xFFC9A183)   // 浅棕（次要文字/图标）
// 颜色选择器里深棕/棕/浅棕三颗是相邻色，必须各自带一圈浅灰描边才不会糊成一片。
// 用 outlineVariant 在深色主题下会太暗，所以单独给一个中性偏亮的描边色。
val StoolSwatchStroke = Color(0xFFD8D3CC)

// ---- 首页「上周回顾」卡 ----
// 暖琥珀。暖色而不是红色——这张卡是「这周可以补回来」，不是警告。
// 底色不另给常量：用 `lerp(surface, WeeklyWarm, 低比例)` 现配，
// 深色主题才不会顶着一块发亮的米黄（和 AI 卡同一套做法）。
//
// （原来这里还有一个给「嘴馋记录」用的暖橘 `CravingAccent`，那个功能已整体删除。）
val WeeklyWarm = Color(0xFFD99A3C)

// 青绿。和「记录」分组里「今日拼贴」那个 0xFF14B8A6 是同一个色——

// 哪天改了一个，另一个不该跟着变。这里显式重复一遍是为了断开这层耦合。
val BuddyAccent = Color(0xFF14B8A6)

/**
 * 「我今天」卡上那枚**分享状态小胶囊**的底与字（「对搭子可见」）。
 *
 * 与 [SoftBlueLight] / [SoftBlueTextLight] 同一套做法：浅色给淡底 + 深字，
 * 深色给**实色暗底 + 亮字**（不是把浅色加透明度——那会混出一层脏色）。
 */
val SoftGreenLight = Color(0xFFE1F5EE)
val SoftGreenTextLight = Color(0xFF0F6E56)
val SoftGreenDark = Color(0xFF1F3A31)
val SoftGreenTextDark = Color(0xFF8FE0C4)

// ---- 周期记录模块 ----
// 同样刻意低饱和：入口在「我的」页靠后位置，模块自己也不该在日历上抢眼。
// ⚠️ 刻意**不复用** `LotusPink`（藕粉）：那是亲密记录的语义色，
// 两个模块的入口会并列出现在「设置 → 隐私」同一张卡上，
// 色相太近会让人以为是同一个功能。
val PeriodCoral = Color(0xFFE08A93)      // 实际经期日 · 低饱和珊瑚粉（实心填充）
val PeriodCoralSoft = Color(0xFFEFB8BE)  // 预测经期 · 浅红（虚线框 / 图例）
val PeriodFertile = Color(0xFFB9A6D9)    // 预测易孕期 · 雾紫（与 MistPurple 同调性、略调亮）
// 排卵日单独一色：它落在易孕期**之内**，同色的话图例上「易孕期 / 排卵日」两项
// 看起来是同一个东西，用户会以为是重复标注。用同色系压深一档，既不跳出调性又能分辨
val PeriodOvulation = Color(0xFF8272B8)

// ---- 亲密记录模块 ----
// 刻意低饱和：这个模块要「低调、不显眼」，配色只作区分，不做视觉强调。
// 图标一律月亮/星星/纯几何，**不出现心形或任何暧昧图形**。
val LotusPink = Color(0xFFD98CA6)        // 藕粉
val MistPurple = Color(0xFF9B8AC4)       // 雾紫

// ---- 喝水统计 ----
val CaffeineColor = Color(0xFF8D6E63)    // 咖啡因 · 深棕（和水的蓝拉开）

// ===========================================================================
// 纸感（2026-10-10 新增，2026-10-11 整体重做）
//
// 一套「温润好纸」语汇：近白暖底 + 纯白纸卡 + 金棕强调色。
//
// ⚠️ **纸感不等于米黄色。** 上一版的底是 #F6F3EC（明显的米黄），配上金棕强调色，
// 整体读起来是「牛皮纸 / 旧书页」——用户明确否掉了这个方向。
// 这一版把页面底压到**几乎中性**的近白暖灰（#FAF8F5 → #F4F1EC），
// 只在和纯白卡片并排时才看得出那一点点温度，观感是「好纸」而不是「旧纸」。
//
// ⚠️ 文字三级在这里**全部转暖**（#2E2A26 / #6F6862），不能复用 `TextPrimary` 那套冷灰：
// 冷字压在暖底上会显出「脏」。但**不要把棕色调加得太重**——上一版 #3A2A25 已经偏红了。
//
// 三层材质（页面 / 卡片 / 浮层）的关系在 `EaseThemeTokens` 里，这里只给颜色。
// ===========================================================================

/**
 * 纸张底。整个主题的基调色，也是没有卡片处的「本色」。
 *
 * 刻意取**近白暖灰**而不是米黄：饱和度极低，远看几乎是白的。
 */
val PaperBackground = Color(0xFFFAF7F0)

val PaperTextPrimary = Color(0xFF382B27)
val PaperTextSecondary = Color(0xFF88817A)
/** 三级文字（附注 / 未选中态）。比次要再淡一档 */
val PaperTextTertiary = Color(0xFF9A9289)

/**
 * 金棕强调色。**这一套里它代替品牌蓝**：进度条、选中态、链接、图标全部走它。
 *
 * 2026-10-11 从 #C48A4A 压深到 #A87340：原来那支在近白底上偏「粉金」，
 * 压深一档之后更像**墨**，和「纸」的搭配更稳，对比度也够（对白字 4.6:1）。
 *
 * ⚠️ 它是有意**偏离全 App 蓝主色**的唯一一处。改它的调用点全在 `ThemePalette.primary`，
 * 页面代码不需要知道这件事——所以别在页面里写 `BluePrimary`。
 */
val PaperAccent = Color(0xFFC58B4C)

/**
 * 卡片内部的「浅底块」（分段控件底轨 / 输入框底 / 图标底）。
 *
 * 纸感里不要用灰色块：灰块压在暖白纸上会显脏。这里给一个**比页面底再暖半档**的
 * 极浅暖灰，读起来是「纸的阴影面」。
 */
val PaperWell = Color(0xFFF0EEE8)

/** 顶栏那排圆形小按钮的底。比 [PaperWell] 略深一档 */
val PaperButtonFill = Color(0xFFEFEBE4)

/** 描边。极淡的暖灰，只负责把控件从纸底上「切」出来 */
val PaperStroke = Color(0xFFF1EEE8)

/**
 * 纸张颗粒的**基准墨色**。
 *
 * 纹理绘制器（`BgTextures.kt` 的 `drawPaperGrain`）以它为基准，一半颗粒往暗处偏、
 * 一半往亮处偏，撒到页面上就是一层很细的噪点。
 *
 * ⚠️ 给的是**暖棕**而不是中性黑：黑基色撒出来的是一层灰噪点，在近白纸上读起来是「脏」；
 * 暖棕撒出来的是「纸浆里的纤维」，和这套主题的调子是一家人。
 * 上一版用的是淡米黄 + 淡灰两种纯色块，在近白底上会显出一层灰，已经换掉。
 *
 * ⚠️ **不透明度由 `EaseThemeTokens.grainAlpha` 统一控制**，这里给满不透明即可
 * （纹理绘制器会把低于 78% 的 alpha 一律抬到 78%，在那里调 alpha 是无效的）。
 */
val PaperGrainInk = Color(0xFF6B5B4C)
