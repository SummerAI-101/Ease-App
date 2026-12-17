package com.healthdiary.app.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 一团背景柔光。
 *
 * 中心与半径都按**屏宽/屏高比例**给，不写绝对像素——按高算的话，长屏手机上
 * 两团光会拉成两块巨大的糊斑（`EaseBackground` 的老注释里记着这个教训）。
 */
data class EaseGlow(
    val color: Color,
    /** 圆心 X，相对**屏宽**（0 最左 / 1 最右） */
    val centerX: Float,
    /** 圆心 Y，相对**屏高** */
    val centerY: Float,
    /** 半径，相对**屏宽** */
    val radius: Float
)

/**
 * **浮在一整个页面之上的东西**（底部面板、对话框、提示条、结算栏、菜单）用的那套颜色。
 *
 * ## 唯一规则：一律不透明
 *
 * 这些组件下面压着的是**有内容的页面**，不是纯渐变底。底色只要带一点 alpha，
 * 下层的文字就会透上来和浮层自己的字叠在一起 —— 用户报的「看不清」就是这件事。
 *
 * ⚠️ 所以**不要**用 `Color.White.copy(alpha = …)` 做浮层底色，也不要指望
 * 「反正只有 8% 看不出来」：压着的如果是深色文字，8% 也够把一层影子透出来。
 *
 * ⚠️ 深色下 [elevation] 给 0、影色给黑：黑压黑等于没有影，靠描边分层
 * （和卡片同一套理由）。
 *
 * ## 2026-10-11：**按主题分开**，不再是「三套浅色共用一个白壳」
 *
 * 原来这里只有 `OverlayLight` / `OverlayDark` 两套，三套浅色主题的浮层长得一模一样。
 * 后果正是用户报的「页面是纸感、弹窗却还是默认风格」——纸感的页面已经换成暖纸材质，
 * 弹窗却还是冷蓝白 + 蓝灰影，两块东西在同一个屏幕上打架。
 *
 * 现在**每套主题有自己的浮层**：
 *
 * | 主题 | 浮层 |
 * |---|---|
 * | 液态玻璃 | 白高光边 + 冷底 + 更散的冷影（[OverlayGlassLight]），菜单可真半透明 |
 * | 纸感 | 暖白纸面 + 暖灰发丝边 + 暖影（[OverlayPaperLight]） |
 * | 暖白 / 纯白 | 中性纯白 + 发丝边 + 蓝灰影（[OverlayNeutralLight]） |
 *
 * 加新主题时**一定要顺手给一套浮层**，否则新主题的弹窗会退回默认那套。
 */
data class EaseOverlayStyle(
    val fill: Color,
    val border: Color,
    val shadow: Color,
    val shadowAmbient: Float,
    val shadowSpot: Float,
    val elevation: Dp,

    // ---- 浮层**内部**的小块。同样必须实色：浮层不透明之后，
    //      内部再用 alpha 叠加就会和浮层底色混出一层「脏色」，
    //      而且深浅模式下混出来的结果不一样，等于同一个组件两副面孔。
    /** 数量卡片那种「一块淡底」 */
    val tile: Color,
    /** 圆形加减按钮的底 */
    val stepButton: Color,
    /** 浮层内部的分隔线 */
    val divider: Color,
    /** 输入框底 */
    val field: Color,
    val fieldBorder: Color,

    /**
     * **菜单 / 下拉这类小浮层**的底色。默认 = [fill]。
     *
     * ## 为什么要和 [fill] 分开
     *
     * 这两类浮层「背后压着的东西」根本不同，能承受的透明度也就不同：
     *
     * - **对话框 / 底部面板**背后是一层**遮罩**（黑 40%）。底色一透，透上来的就是
     *   「页面 × 0.6」——**变暗**，而不是变通透。所以这两样必须接近不透明，
     *   玻璃主题也不能例外。
     * - **菜单 / 下拉菜单**背后**只有页面**，没有遮罩。这里才谈得上「真的透一点」，
     *   也才有真正的玻璃感。
     *
     * 2026-10-11 加这个字段就是为了让玻璃主题在**能透的地方**透：菜单是真半透明，
     * 对话框仍然是实底（不然会发灰）。其余主题两者相同，一个字都不用改。
     */
    val popupFill: Color = fill
)

/** 浅色毛玻璃的浮层配色。实色底也供系统模糊关闭时使用。 */
private val OverlayGlassLight = EaseOverlayStyle(
    fill = Color(0xFFFFFFFF),
    // 白色高光边 —— 玻璃感的第一信号，**不要换成灰**
    border = Color.White.copy(alpha = 0.90f),
    shadow = Color(0xFF424242),
    shadowAmbient = 0.10f,
    shadowSpot = 0.18f,
    elevation = 20.dp,
    tile = Color(0xFFF0F0F0),
    stepButton = Color(0xFFE7E7E7),
    divider = Color(0xFFE5E5E5),
    field = Color(0xFFF4F4F4),
    fieldBorder = Color(0xFFE4E4E4),
    // 菜单背后只有页面，这里可以真的透一点 → 唯一「真玻璃」的地方
    popupFill = Color.White.copy(alpha = 0.80f)
)

/**
 * 浅色：**中性偏冷**那一套浮层（暖白 / 纯白共用）。
 *
 * 2026-10-11 重调：底色是不透明的纯白（纸片感），描边压到几乎看不见的发丝级，
 * 影色从原来的亮蓝 `#6C8CFF` 换成**低饱和的蓝灰**并降了一档不透明度 ——
 * 彩色影是这个 App 里最容易显廉价的一笔（影子里透出蓝，看着像荧光笔晕开）。
 */
private val OverlayNeutralLight = EaseOverlayStyle(
    fill = Color(0xFFFFFFFF),
    border = Color(0xFFEDF0F5),
    shadow = Color(0xFF39445C),
    shadowAmbient = 0.06f,
    shadowSpot = 0.11f,
    elevation = 14.dp,
    tile = Color(0xFFF4F6FA),
    stepButton = Color(0xFFE9EDF6),
    divider = Color(0xFFE9EDF4),
    field = Color(0xFFF7F8FB),
    fieldBorder = Color(0xFFE6EAF2)
)

/**
 * 浅色：**纸感**那一套浮层。
 *
 * 材质和页面的纸是同一族：暖白 + 暖灰发丝边 + 暖影。中心思想是「一叠更厚的纸」——
 * 它比页面上的卡片更亮、圆角更大、影更散，所以压在页面上是「浮起来的纸片」
 * 而不是「页面底色的另一块」。
 */
private val OverlayPaperLight = EaseOverlayStyle(
    // 纯白。纸是**不透**的，弹窗是「一叠更厚的纸」而不是一页玻璃
    fill = Color(0xFFFFFFFF),
    // 暖灰发丝边。2026-10-11 再压淡一档（#EFE9DF → #F1ECE4）：
    // 上一版在纯白面板上还能看出一条边，而「边看得见」就是老气感的来源之一
    border = Color(0xFFF1ECE4),
    shadow = Color(0xFF6B5B4C),
    // 影再柔一档、抬得更高：纸面悬浮层次靠的是**影的范围**而不是深度
    shadowAmbient = 0.07f,
    shadowSpot = 0.11f,
    elevation = 20.dp,
    tile = Color(0xFFF7F4EE),
    stepButton = Color(0xFFEFEAE1),
    divider = Color(0xFFEDE8E0),
    field = Color(0xFFF8F6F1),
    fieldBorder = Color(0xFFE9E3D8)
)

/** 深色：对应的一整套实色。**没有任何一项是 alpha** */
private val OverlayDark = EaseOverlayStyle(
    fill = Color(0xFF1C2128),
    border = Color(0xFF2B3138),
    shadow = Color.Black,
    shadowAmbient = 0f,
    shadowSpot = 0f,
    elevation = 0.dp,
    tile = Color(0xFF232A38),
    stepButton = Color(0xFF2A3346),
    divider = Color(0xFF333C4E),
    field = Color(0xFF232830),
    fieldBorder = Color(0xFF333A45)
)

/**
 * 一套主题的**视觉外壳**。
 *
 * ## 为什么要有它
 *
 * 在它之前，「主题」只喂了 `MaterialTheme` 的 colorScheme（文字色、主色、轨道色），
 * 而**真正决定观感的五层**——页面底、卡片底、弹窗底、提示底、底部导航底——全是写死的。
 * 表现就是用户报的「切换暖白没有变化」：背景永远是同一张蓝紫渐变，
 * 卡片永远是同一种白，主题切换只改了字的颜色。
 *
 * 现在这五层统一从这里取。页面里**不要再写死底色**。
 *
 * ## 三个主题只在**浅色**下生效
 *
 * 深色是另一套（[EaseTokensDark]），选哪个主题都一样——深色下暖白和纯白没有意义，
 * 硬做只会得到三套都很别扭的暗色。
 */
data class EaseThemeTokens(
    /** 页面底的垂直渐变 */
    val bgGradient: List<Color>,
    /**
     * 页面背景**最底部**那一档的颜色（= [bgGradient] 的最后一档）。
     *
     * 贴在屏幕底部的栏和它上面那条 28dp 渐隐（`bottomFadeScrim`）用它：
     * 渐隐的「实」端接上底栏背后透出来的页面底色，才不会在底栏顶上多出一道分界。
     * ⚠️ **不要写死白色**：三套浅色主题的底分别是偏蓝紫 / 奶油 / 中性灰，深色更不是白的。
     */
    val pageBottomColor: Color,
    val glows: List<EaseGlow>,

    /**
     * 页面底铺**哪一种纸张颗粒**（见 [BgTexture]，代码绘制、无素材文件）。
     *
     * ⚠️ **只有纸感不是 [BgTexture.NONE]**。默认主题（液态玻璃）从 2026-10-11 起
     * **不再铺任何纹理**：那套色斑 + 渐变已经是满屏的视觉信息，再叠颗粒只会显脏。
     * 颗粒这套语汇整体**迁移**进了纸感主题。
     *
     * 和它配套的规则：纸感的 [glows] 必须是**空表**。颗粒和柔光圆是两套语汇，
     * 同时出现就成了「一张洒了彩色光斑的纸」。
     */
    val grain: BgTexture = BgTexture.NONE,

    /**
     * 颗粒层的整体不透明度。**1.0 = 纹理自身出厂的不透明度**，往下就是整体压淡。
     *
     * ⚠️ 这里用的是**倍数**而不是绝对 alpha：颗粒的单点 alpha 记在 [BgTexture] 自己身上
     * （每种纸不一样，0.008~0.05），在这里再乘一道就是「这套主题用几分力」。
     * 纸感给 0.6 —— 比出厂值再柔四成，刚好是「凑近看得出是纸，读字时完全感觉不到」。
     *
     * ⚠️ 关系到 0.1 以下就等于没有：那些颗粒本身就只有 1~3% 的 alpha。
     */
    val grainAlpha: Float = 0f,

    /** 卡片底、描边 */
    val cardFill: Color,
    val cardBorder: Color,

    /**
     * **卡片内部的「浅底块」**：次要按钮底、输入框底、分段控件底轨。
     *
     * 它解决的是「一块内容要**凹**进卡片里」这个需求。2026-10-11 之前，
     * 次要按钮底写死 `Color.White.copy(alpha = 0.70f)`、输入框底写死 60% ——
     * 那在**暖白 / 玻璃**主题上没问题（卡片本身是半透明的白，再叠一层白看得见边界），
     * 但**纯白**和新的**纸感**卡片是**不透明纯白**：白 70% 压在不透明纯白上等于没有，
     * 按钮和输入框会整块消失、只剩一圈描边。
     *
     * 所以这一档按主题给：玻璃/暖白维持原来的半透明白，
     * 纯白和纸感给一个**看得出来的浅色**（纸感给暖灰，纯白给中性灰）。
     */
    val wellFill: Color,

    /** 卡片顶部一条 1dp 高光。**只有液态玻璃有**（那是玻璃的语汇），其它主题为 null */
    val cardTopHighlight: Color?,

    /** 卡片投影：颜色 + ambient/spot 两档透明度 + 高度 */
    val cardShadow: Color,
    val shadowAmbient: Float,
    val shadowSpot: Float,
    val shadowElevation: Dp,

    /**
     * 浮层那一整套（面板 / 对话框 / 提示条 / 结算栏 / 菜单）。
     *
     * ⚠️ 浮层底色一律走它，**不要再单独给 dialogFill 写一个半透明的白** ——
     * 那正是「面板后面的字透上来」的成因。详见 [EaseOverlayStyle]。
     */
    val overlay: EaseOverlayStyle,
    /** 弹窗底。等价于 `overlay.fill`，保留是为了不惊动已有的调用方 */
    val dialogFill: Color,
    /** 提示胶囊底 */
    val toastFill: Color,
    /** 底部导航底。**必须接近不透明**：它是页面级底栏，透了滚动内容会从底下钻上来和标签叠字 */
    val navFill: Color,

    /**
     * **悬浮胶囊导航**里「选中项那一块」的底色。null = 不做悬浮胶囊，走贴底的 [AppBottomBar]。
     *
     * ⚠️ 这个字段同时是**开关**：非 null 就是在告诉 `AppBottomBar`
     * 「这一套主题的导航是悬浮胶囊」，底色和选中块都由它给。
     * 只有纸感是非 null。其余四套传默认的 null，一个字都不用改。
     */
    val navSelectedFill: Color? = null,

    /**
     * 导航**选中态那枚小底块**的底色（贴底导航用）。
     *
     * 2026-10-11 加：导航栏从「只有图标变色」升级成「图标变色 + 一小块柔和的底色」，
     * 选中项在五个图标里一眼能认出来。null = 用 `colorScheme.primary` 兑 10%（浅色）/ 16%（深色）。
     */
    val navItemSelectedFill: Color? = null,

    /**
     * 导航**选中态**的图标/文字色。null = 用 `colorScheme.primary`。
     *
     * 纸感需要单独给：它的主色是金棕，压在暖白纸面上对比度刚好；而玻璃/纯白/暖白
     * 用的品牌蓝 `#5B7CFA` 和 primary 略有出入（历史遗留），所以也允许显式指定。
     */
    val navSelectedColor: Color? = null
)

// ---------------------------------------------------------------------------
// 液态玻璃
// ---------------------------------------------------------------------------

/** Theme preview uses the same neutral glass lighting as the app. */
private val GlassGlows = listOf(
    EaseGlow(Color(0x386EA0FF), 0.92f, 0.06f, 0.82f),
    EaseGlow(Color(0x30FF9B7E), 0.08f, 0.42f, 0.78f),
    EaseGlow(Color(0x2E5AD2A8), 0.78f, 0.88f, 0.84f)
)

internal val EaseTokensGlass = EaseThemeTokens(
    bgGradient = listOf(Color(0xFFF8F8F8), Color(0xFFF3F3F3), Color(0xFFEDEDED)),
    pageBottomColor = Color(0xFFEDEDED),
    glows = GlassGlows,
    // ⚠️ 默认主题**不铺纹理**（2026-10-11）。原来「设置 → 背景」里那套内置纹理是
    // 全局生效的，默认主题上也会铺一层；现在纹理整体迁进了纸感，见 [EaseTokensPaper]。
    grain = BgTexture.NONE,
    cardFill = Color.White.copy(alpha = 0.60f),
    cardBorder = Color.White.copy(alpha = 0.46f),
    wellFill = Color.White.copy(alpha = 0.60f),
    cardTopHighlight = Color.White.copy(alpha = 0.90f),
    cardShadow = Color(0xFF363636),
    shadowAmbient = 0.07f,
    shadowSpot = 0.13f,
    shadowElevation = 10.dp,
    // 玻璃**自己那一套**浮层：白高光边 + 冷底 + 更散的冷影（见 OverlayGlassLight）
    overlay = OverlayGlassLight,
    dialogFill = OverlayGlassLight.fill,
    // 提示胶囊是**浮在页面上、没有遮罩**的，所以它可以真的半透明 ——
    // 白 88% 压在蓝紫渐变上正好是磨砂白。其余主题仍是实心白
    toastFill = Color.White.copy(alpha = 0.88f),
    navFill = Color.White.copy(alpha = 0.72f),
    // 底部导航的选中块：玻璃主题给一块**半透明白**（=磨砂选中块），
    // 而不是像别的主题那样拿主色兑 10%。见 NavTabItem
    navItemSelectedFill = Color.White.copy(alpha = 0.60f),
    navSelectedColor = Color(0xFF4C6FE0)
)

// ---------------------------------------------------------------------------
// 暖白
// ---------------------------------------------------------------------------

internal val EaseTokensWarm = EaseThemeTokens(
    bgGradient = listOf(Color(0xFFFFF6EC), Color(0xFFFBF3EA), Color(0xFFF7EEF2)),
    pageBottomColor = Color(0xFFF7EEF2),
    glows = listOf(
        EaseGlow(Color(0x55FFB878), 0.95f, 0.05f, 0.80f),
        EaseGlow(Color(0x33FFD6E0), 0.05f, 0.85f, 0.90f)
    ),
    cardFill = Color.White.copy(alpha = 0.82f),
    cardBorder = Color.White,
    wellFill = Color.White.copy(alpha = 0.70f),
    cardTopHighlight = null,
    // 影色跟着底色走暖，别用中性的蓝灰——那会在奶油底上显出一圈冷边
    cardShadow = Color(0xFFE0A070),
    shadowAmbient = 0.10f,
    shadowSpot = 0.16f,
    shadowElevation = 18.dp,
    overlay = OverlayNeutralLight,
    dialogFill = OverlayNeutralLight.fill,
    toastFill = OverlayNeutralLight.fill,
    navFill = Color(0xFFFDF7F0)
)

// ---------------------------------------------------------------------------
// 纯白
// ---------------------------------------------------------------------------

internal val EaseTokensPure = EaseThemeTokens(
    bgGradient = listOf(Color(0xFFF5F8FD), Color(0xFFFAFBFD), Color(0xFFF8FAFE)),
    pageBottomColor = Color(0xFFF8FAFE),
    glows = listOf(
        EaseGlow(Color(0x1E5B8BFF), 0.90f, 0.04f, 0.80f),
        EaseGlow(Color(0x10FFA284), 0.08f, 0.48f, 0.70f),
        EaseGlow(Color(0x106FD6B3), 0.86f, 0.90f, 0.74f)
    ),
    cardFill = Color.White,
    cardBorder = Color(0xFFE9EEF7),
    wellFill = Color(0xFFF2F5FA),
    cardTopHighlight = null,
    cardShadow = Color(0xFF2C3E66),
    shadowAmbient = 0.045f,
    shadowSpot = 0.075f,
    shadowElevation = 12.dp,
    overlay = OverlayNeutralLight,
    dialogFill = OverlayNeutralLight.fill,
    toastFill = OverlayNeutralLight.fill,
    navFill = Color.White
)

// ---------------------------------------------------------------------------
// 纸感
// ---------------------------------------------------------------------------

/**
 * 纸感的视觉外壳 —— 2026-10-11 整体重做。
 *
 * ## 这一版要解决什么
 *
 * 上一版纸感只是「把底色换成米黄、卡片换成白、强调色换成金棕」，也就是用户说的
 * **「只是把界面的颜色换了一遍」**。它的问题不在色相，在于**材质关系没有变**：
 * 页面、卡片、弹窗还是默认主题那三层关系，只是换了三个颜色。
 *
 * ## 这一版的材质关系
 *
 * 三层，从上到下**越来越白、越来越亮、影越来越散**：
 *
 * | 层 | 材质 | 影 | 边 |
 * |---|---|---|---|
 * | 浮层（弹窗 / 面板） | 最亮的白 | 最散最柔（18dp，暖影） | 暖灰发丝边 |
 * | 卡片 | 纯白（**不透明**） | 柔和（16dp，暖影） | 暖灰发丝边 |
 * | 页面 | 温润的近白暖灰 + 极淡颗粒 | 无 | 无 |
 *
 * 关键的三处和上一版不同：
 *
 * 1. **卡片底改成不透明纯白**。上一版是「白 94%」——那层透明度让卡片**半透出纸底**，
 *    结果是卡片和页面之间没有一条清晰的分界，整块糊在一起。纸是**不透明**的，
 *    一叠纸压在一起靠的是**影和边**分层，不是靠透明度。
 * 2. **卡片描边从「透明」改成暖灰发丝边**。上一版刻意给透明描边，于是白色卡片
 *    在浅暖底上只剩一圈影；影一淡（浅色小屏）卡片就彻底糊进页面里。
 *    现在有一条几乎看不见但确实存在的边给它「切」出来。
 * 3. **浮层按主题分开**（见 [OverlayPaperLight]）。上一版弹窗还是冷白 + 蓝灰影，
 *    压在暖纸页面上就是「两块不属于同一个界面的东西」。
 *
 * ## 刻意不做的事
 *
 * - **不铺柔光圆**（[glows] 空表）：纸的语汇里没有光斑。
 * - **不用米黄做页面底**。用户明确说「纸感不等于米黄色」。下面给的是一个**温润的近白**
 *   （`#F8F6F2` 一带），它读起来是「好纸」而不是「旧纸」——饱和度极低，
 *   远看几乎是白的，只有和纯白卡片并排时才看得出那一点点温度。
 * - **不把颗粒铺满**：[grainAlpha] 只给 0.6（出厂值的六成），颗粒自身又只差几十个色阶。
 */
internal val EaseTokensPaper = EaseThemeTokens(
    // 三档**微微**渐深的暖白：保留一点纵向层次（上面更亮 = 受光面），
    // 但明度差只有 2~3 个色阶，远看是「一张平铺的纸」而不是「一段渐变」
    bgGradient = listOf(
        Color(0xFFFAF8F5), Color(0xFFF8F6F2), Color(0xFFF4F1EC)
    ),
    pageBottomColor = Color(0xFFF4F1EC),
    // 空表：纸感的背景不铺任何柔光圆
    glows = emptyList(),
    // ⚠️ 纹理**在这一版从全局设置迁进了纸感主题**。默认值仍是「宣纸」——
    // 它是五种里最细、最没有方向感的一种，铺在近白底上只增加一点「手感」，
    // 不会读出任何图案。设置页里仍可换（只在纸感主题下出现）。
    grain = BgTexture.XUAN,
    grainAlpha = 0.6f,
    // 不透明纯白。见类注释第 1 条：纸是不透的
    cardFill = Color(0xFFFFFFFF),
    // 暖灰发丝边。足够淡（和卡片只差 3~4 个色阶），但确实存在
    cardBorder = Color(0xFFEFEAE2),
    // 凹槽给暖灰而不是灰：灰块压在暖白纸上会显脏（见 Color.kt 的 PaperWell）
    wellFill = PaperWell,
    cardTopHighlight = null,
    // 暖影。**不要换成中性黑**：黑影压在暖白纸上会显出一圈冷边
    cardShadow = Color(0xFF6B5B4C),
    // 影要「大而柔」而不是「小而硬」：高度给到 16dp，两档不透明度都很低。
    // 小硬影是廉价感的主要来源
    shadowAmbient = 0.06f,
    shadowSpot = 0.10f,
    shadowElevation = 16.dp,
    // 浮层是**纸感自己的那一套**（暖白纸面 + 暖发丝边 + 暖影），不再是共用的冷白壳
    overlay = OverlayPaperLight,
    dialogFill = OverlayPaperLight.fill,
    toastFill = OverlayPaperLight.fill,
    // 悬浮导航栏的底：比页面底再亮一档的暖白，才托得住上面的选中块
    navFill = Color(0xFFFDFCFA),
    // 悬浮胶囊导航的选中块：一层**很淡的暖金**，而不是上一版那块灰扑扑的 #E1DDD6。
    // 选中态要和这套主题的强调色（金棕）是一家人
    navSelectedFill = Color(0xFFF2E9DC),
    navSelectedColor = PaperAccent
)

// ---------------------------------------------------------------------------
// 深色（三个主题共用）
// ---------------------------------------------------------------------------

/**
 * 深色下的外壳。**与选了哪个主题无关**——深色就只有这一套。
 *
 * 注意卡片的 [EaseThemeTokens.cardFill] 在深色下必须是**暗底**：
 * 在这之前 `EaseCard` 不读深色，深色模式下卡片是「白 78% 压在暗底上」，
 * 也就是一片刺眼的白。这次一并修掉。
 */
internal val EaseTokensDark = EaseThemeTokens(
    bgGradient = listOf(Color(0xFF1B2030), Color(0xFF20222C), Color(0xFF23212E)),
    pageBottomColor = Color(0xFF23212E),
    glows = listOf(
        EaseGlow(Color(0x336C8CFF), 0.95f, 0.05f, 0.80f),
        EaseGlow(Color(0x22FFC7A6), 0.05f, 0.85f, 0.90f)
    ),
    cardFill = Color(0xFF1E232A).copy(alpha = 0.92f),
    cardBorder = Color.White.copy(alpha = 0.08f),
    wellFill = Color.White.copy(alpha = 0.08f),
    cardTopHighlight = null,
    // 黑压黑等于没有影，投影高度给 0，靠描边分层
    cardShadow = Color.Black,
    shadowAmbient = 0f,
    shadowSpot = 0f,
    shadowElevation = 0.dp,
    overlay = OverlayDark,
    dialogFill = OverlayDark.fill,
    // 提示胶囊在深色下**仍然是白的**：它是一枚浮起来的胶囊，白底 + 深字最清楚，
    // 换成暗底反而会沉进背景里。⚠️ 这里去掉了原来的 8% 透明度 ——
    // 「浮层一律不透明」是硬规则，白底照样能透出下层的字
    toastFill = Color.White,
    navFill = Color(0xFF14181E)
)

private val EaseTokensGlassDark = EaseTokensDark.copy(
    bgGradient = listOf(Color(0xFF242424), Color(0xFF151515), Color(0xFF1C1C1C)),
    pageBottomColor = Color(0xFF1C1C1C),
    cardFill = Color(0xFF242424).copy(alpha = .68f),
    cardBorder = Color.White.copy(alpha = .12f),
    cardTopHighlight = Color.White.copy(alpha = .28f),
    navFill = Color(0xFF242424).copy(alpha = .82f),
    overlay = OverlayDark.copy(
        fill = Color(0xFF222222), border = Color(0xFF363636), tile = Color(0xFF292929),
        stepButton = Color(0xFF333333), divider = Color(0xFF393939), field = Color(0xFF292929),
        fieldBorder = Color(0xFF393939), popupFill = Color(0xFF262626)
    ),
    dialogFill = Color(0xFF222222),
    toastFill = Color(0xFF262626)
)

/** 按主题与明暗提供背景、卡片和浮层的外观。 */
fun easeTokens(theme: AppTheme, dark: Boolean): EaseThemeTokens {
    if (theme == AppTheme.GLASS && dark) return EaseTokensGlassDark
    val base = if (dark) EaseTokensDark else when (theme) {
        AppTheme.WARM -> EaseTokensWarm
        AppTheme.PURE -> EaseTokensPure
        AppTheme.GLASS -> EaseTokensGlass
        AppTheme.PAPER -> EaseTokensPaper
    }
    if (theme == AppTheme.GLASS) return base
    val palette = if (dark) theme.dark else theme.light
    val bg = if (dark) palette.background else when (theme) {
        AppTheme.WARM -> Color(0xFFF6F4F0)
        AppTheme.PURE -> Color(0xFFF5F6F8)
        AppTheme.GLASS -> base.pageBottomColor
        AppTheme.PAPER -> PaperBackground
    }
    val fill = if (dark) palette.surface else when (theme) {
        AppTheme.WARM -> Color(0xFFFFFEFB)
        AppTheme.PURE -> Color.White
        AppTheme.GLASS -> base.cardFill
        AppTheme.PAPER -> Color.White
    }
    val tile = if (dark) palette.surfaceVariant else when (theme) {
        AppTheme.WARM -> Color(0xFFF1EEE7)
        AppTheme.PURE -> Color(0xFFF0F2F6)
        AppTheme.GLASS -> base.wellFill
        AppTheme.PAPER -> PaperWell
    }
    val overlay = base.overlay.copy(fill = fill, popupFill = fill, tile = tile,
        field = tile, stepButton = tile, divider = palette.outlineVariant,
        fieldBorder = palette.outlineVariant, elevation = 0.dp)
    return base.copy(
        bgGradient = listOf(bg, bg), pageBottomColor = bg, glows = emptyList(),
        grain = if (theme == AppTheme.PAPER && !dark) BgTexture.COTTON else BgTexture.NONE,
        grainAlpha = if (theme == AppTheme.PAPER && !dark) .30f else 0f,
        cardFill = fill, cardBorder = palette.outlineVariant.copy(alpha = .5f),
        wellFill = tile, cardTopHighlight = null,
        shadowElevation = 0.dp, shadowAmbient = 0f, shadowSpot = 0f,
        overlay = overlay, dialogFill = fill, toastFill = fill, navFill = fill,
        navSelectedFill = tile, navItemSelectedFill = tile
    )
}

/**
 * 全 App 的统一外壳 tokens。由 `HealthDiaryTheme` 提供。
 *
 * ⚠️ 页面里**不要**再写 `Color.White.copy(alpha = …)` 当底色——那正是「切了主题没反应」的成因。
 * 兜底值与 AppTheme 的默认主题保持一致。
 */
val LocalEaseTokens = staticCompositionLocalOf { easeTokens(AppTheme.fromId(AppTheme.DEFAULT_ID), dark = false) }
