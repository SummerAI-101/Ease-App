package com.healthdiary.app.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.R

/** 一套明/暗色板 */
data class ThemePalette(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val secondaryContainer: Color,
    val background: Color,
    val surface: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val surfaceVariant: Color,
    val outline: Color,
    val outlineVariant: Color,
    /**
     * 卡片的轻投影高度。
     *
     * 卡片和页面底色**同色**时才需要它（纯白主题就是这种情况）：没投影就只剩一根
     * 1dp 细线兜底，卡片会显得「贴」在背景上。暖白主题的卡片比底色亮，
     * 靠颜色差就能分层，所以是 0dp——**不要因为「加了更好看」就给它也加上**，
     * 那会推翻 V26「去投影、改 1dp 细边框」的整套克制风格。
     */
    val cardElevation: Dp
)

/**
 * 全局主题。两套主题**只差中性色**（背景 / 卡片 / 轨道 / 边框），
 * 主色、语义色、图表色、装饰图与鼓励语完全共用——所以再加一套主题，
 * 只需要在这里补一个枚举项和 Color.kt 里那几个中性色，不用碰任何页面代码。
 *
 * ⚠️ 主题只经由 `ThemePalette` → `HealthDiaryTheme` 的 ColorScheme 下发。
 * 页面上任何一处写死的底色，都会变成「切了主题这里还是旧配色」的漏网之鱼，
 * 所以新增颜色请一律加进 palette，不要在页面里写 Color(0xFF…)。
 */
enum class AppTheme(
    val id: String,
    val label: String,
    /** 设置页色卡上的一句话说明 */
    val hint: String,
    val light: ThemePalette,
    val dark: ThemePalette,
    val decoRes: Int,
    val encouragement: String,
    val encouragementWeight: FontWeight,
    val encouragementSize: TextUnit
) {
    /** 暖白：奶油色底 + 暖色调柔光与投影 */
    WARM(
        id = "warm",
        label = "暖白",
        hint = "偏暖的奶油色",
        light = ThemePalette(
            primary = Color(0xFF8C553B),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFF1DECB),
            onPrimaryContainer = Color(0xFF50321F),
            secondary = Color(0xFF74805A),
            secondaryContainer = Color(0xFFEDF2FC),
            // 2026-10-01 统一视觉：冷调浅灰底 + 纯白卡 + 1dp 浅描边。
            // 原来的米黄纸底（#F7F3EA）配纯白卡会「卡片发蓝、像浮在纸上」，
            // 所以底色跟着一起换成中性冷灰
            background = Color(0xFFF7F1E7),
            surface = Color(0xFFFFFBF4),
            onSurface = TextPrimary,
            onSurfaceVariant = TextSecondary,
            surfaceVariant = Color(0xFFF0E7D9),
            outline = Color(0xFFB6A28D),
            outlineVariant = Color(0xFFE2D4C1),
            // 白卡压在浅灰底上：1dp 描边负责「切边」，1dp 轻投影负责「浮起」
            cardElevation = 1.dp
        ),
        dark = ThemePalette(
            primary = Color(0xFFE6B99A),
            onPrimary = Color(0xFF482A19),
            primaryContainer = Color(0xFF634331),
            onPrimaryContainer = Color(0xFFFFDFC9),
            secondary = Color(0xFFA9C0E8),
            secondaryContainer = Color(0xFF25344F),
            background = PageBgDark,
            surface = CardWhiteDark,
            onSurface = TextPrimaryDark,
            onSurfaceVariant = TextSecondaryDark,
            surfaceVariant = SubtleFillDark,
            outline = Color(0xFF55606E),
            outlineVariant = CardStrokeDark,
            // 深色下的投影是黑压黑，等于没有——靠描边就够，别白付一份渲染开销
            cardElevation = 0.dp
        ),
        decoRes = R.drawable.bg_deco_blue,
        encouragement = "每天进步一点点",
        encouragementWeight = FontWeight.Medium,
        encouragementSize = 16.sp
    ),

    /** 蓝白主主题：全站唯一招牌底壳（清透蓝白骨架 + 各模块克制语义彩点缀） */
    PURE(
        id = "pure",
        label = "蓝白",
        hint = "清透蓝白与多彩模块点缀",
        light = ThemePalette(
            primary = Color(0xFF4B74F5),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFEAF0FF),
            onPrimaryContainer = Color(0xFF1A3A9C),
            secondary = BlueSecondary,
            secondaryContainer = Color(0xFFEDF2FC),
            background = Color(0xFFF6F8FC),
            surface = Color.White,
            onSurface = TextPrimary,
            onSurfaceVariant = TextSecondary,
            surfaceVariant = Color(0xFFF1F4FA),
            outline = Color(0xFFC7CFE0),
            outlineVariant = Color(0xFFE7ECF5),
            cardElevation = 1.dp
        ),
        dark = ThemePalette(
            primary = Color(0xFF8AAEFF),
            onPrimary = Color(0xFF102A63),
            primaryContainer = Color(0xFF243B73),
            onPrimaryContainer = Color(0xFFDDE8FF),
            secondary = Color(0xFFA9C0E8),
            secondaryContainer = Color(0xFF25344F),
            background = Color(0xFF0F1218),
            surface = Color(0xFF171C26),
            onSurface = TextPrimaryDark,
            onSurfaceVariant = TextSecondaryDark,
            surfaceVariant = Color(0xFF202634),
            outline = PureDarkOutline,
            outlineVariant = Color(0xFF272E3D),
            cardElevation = 0.dp
        ),
        decoRes = R.drawable.bg_deco_blue,
        encouragement = "每天进步一点点",
        encouragementWeight = FontWeight.Medium,
        encouragementSize = 16.sp
    ),

    /**
     * 液态玻璃：动态渐变背景 + 毛玻璃卡片。
     *
     * ⚠️ **这个主题的调色板和另外两套不是一回事**：它的 `background` 是**透明**的，
     * 因为真正铺底的是 `GlassBackground` 那三个漂移色斑（画在整个 App 的底层）。
     * `surface` / `surfaceVariant` 一律带 alpha——卡片、输入框、弹窗都靠半透明
     * 让背景透上来，这正是「玻璃」的定义。所以：
     * - 想改玻璃的观感，改的是 [com.healthdiary.app.ui.theme.GlassDefaults] 和
     *   `GlassBackground` 里的色斑，**不是这里**；这里只保证「文字仍然读得清」。
     * - 中性槽位（弹窗用的 surfaceContainer* 等）在 `Theme.kt` 里统一从这里推出来，
     *   并且**比卡片更不透明**：弹窗下面压着的是内容而不只是背景，太透会糊成一片。
     */
    GLASS(
        id = "glass",
        label = "液态玻璃",
        hint = "透亮底色 · 折射与边缘高光",
        light = ThemePalette(
            primary = Color(0xFF4F7779),
            onPrimary = BlueOnPrimary,
            primaryContainer = Color(0xFFDCE7FB).copy(alpha = 0.85f),
            onPrimaryContainer = BlueOnContainer,
            secondary = BlueSecondary,
            secondaryContainer = Color(0xFFEDF2FC).copy(alpha = 0.8f),
            // 透明：底下是 GlassBackground 画的色斑，这里再铺一层纯色就把它盖住了
            background = Color.Transparent,
            // 卡片底色。真正的模糊由 SoftCard 的 hazeChild 做，这个 alpha 只是
            // 「降级模式」（低端机不做实时模糊）和「没挂背景时」的兜底
            surface = Color.White.copy(alpha = 0.40f),
            onSurface = LightOnSurface,
            onSurfaceVariant = LightOnSurfaceVariant,
            surfaceVariant = Color.White.copy(alpha = 0.30f),
            // outline 也用于未选中控件和操作图标，不能沿用白色玻璃高光。
            outline = Color(0xFF737E91),
            outlineVariant = Color.White.copy(alpha = 0.42f),
            cardElevation = 0.dp
        ),
        dark = ThemePalette(
            primary = Color(0xFF9DB9F2),
            onPrimary = Color(0xFF12336B),
            primaryContainer = Color(0xFF2A4A8A).copy(alpha = 0.85f),
            onPrimaryContainer = Color(0xFFDCE7FB),
            secondary = Color(0xFFA9C0E8),
            secondaryContainer = Color(0xFF25344F).copy(alpha = 0.8f),
            background = Color.Transparent,
            surface = Color(0xFF1E232A).copy(alpha = 0.88f),
            onSurface = DarkOnSurface,
            onSurfaceVariant = DarkOnSurfaceVariant,
            surfaceVariant = Color.White.copy(alpha = 0.14f),
            outline = Color(0xFFA0ACC2),
            outlineVariant = Color.White.copy(alpha = 0.22f),
            cardElevation = 0.dp
        ),
        decoRes = R.drawable.bg_deco_blue,
        encouragement = "每天进步一点点",
        encouragementWeight = FontWeight.Medium,
        encouragementSize = 16.sp
    ),

    /**
     * 纸感：**温润近白纸底 + 纯白纸卡 + 金棕墨强调色**。
     *
     * ⚠️ 2026-10-11 整体重做。上一版是「米黄底 + 白卡 + 金棕」，用户评价是
     * 「只是把原有界面的颜色换了一遍」——所以这一版改的是**材质关系**，
     * 不只是色相：页面 / 卡片 / 浮层三层的明度、影、边都重新定过，
     * 见 `EaseThemeTokens` 的 `EaseTokensPaper` 和 `OverlayPaperLight`。
     *
     * ⚠️ **这是唯一一套 `primary` 不是品牌蓝的主题**。金棕要真的落到进度条、选中态、
     * 链接、图标上，唯一正确的做法就是把它写进 `primary` —— M3 那些组件全从
     * `colorScheme.primary` 取色。**不要在纸感里额外给页面写 `PaperAccent`**，
     * 那会绕开 ColorScheme，以后换主题这几处就不会跟着变。
     *
     * 文字三级全部跟着转暖，不能复用冷灰 [TextPrimary] 那套（见 Color.kt 的纸感段落）。
     *
     * 深色：**沿用标准深色**，不做纸感的暗色版。暗底上「纸」的语义不成立，
     * 硬做只会得到一块发黄的脏底。
     */
    PAPER(
        id = "paper",
        label = "纸感",
        hint = "温润纸面 + 金棕墨",
        light = ThemePalette(
            primary = PaperAccent,
            onPrimary = Color.White,
            // 主色的浅色容器：选中态、次级强调底。跟着新强调色一起压深了一点
            primaryContainer = Color(0xFFF4E9DA),
            onPrimaryContainer = Color(0xFF4A3016),
            secondary = Color(0xFF8A6E52),
            secondaryContainer = Color(0xFFF2EDE6),
            background = PaperBackground,
            surface = Color.White,
            onSurface = PaperTextPrimary,
            onSurfaceVariant = PaperTextSecondary,
            // 「卡片内部的浅底块」的语义槽位。纸感下给 [PaperWell]（比纸底再暖半档的极浅暖灰），
            // 而不是灰——灰块压在暖白纸上会显脏
            surfaceVariant = PaperWell,
            outline = Color(0xFFD6CEC3),
            outlineVariant = PaperStroke,
            // 白卡压在纸底上：卡比底亮，靠颜色差就能分层，
            // 但纸感要的是「一张压上去的纸片」，那圈暖灰柔影是这套语汇的一部分
            cardElevation = 0.dp
        ),
        dark = ThemePalette(
            primary = Color(0xFFD9A96B),
            onPrimary = Color(0xFF3A2A10),
            primaryContainer = Color(0xFF4A3820),
            onPrimaryContainer = Color(0xFFF3E7D6),
            secondary = Color(0xFFC0A98E),
            secondaryContainer = Color(0xFF31291F),
            background = PageBgDark,
            surface = CardWhiteDark,
            onSurface = TextPrimaryDark,
            onSurfaceVariant = TextSecondaryDark,
            surfaceVariant = SubtleFillDark,
            outline = Color(0xFF5A5148),
            outlineVariant = CardStrokeDark,
            cardElevation = 0.dp
        ),
        decoRes = R.drawable.bg_deco_blue,
        encouragement = "每天进步一点点",
        encouragementWeight = FontWeight.Medium,
        encouragementSize = 16.sp
    );

    companion object {
        /** 全站统一采用精调「蓝白」单一主题；皮肤由主题皮肤独立提供。 */
        val DEFAULT_ID: String = PURE.id

        /** 统一收敛至精调蓝白主题，兼容旧版本保存的任意主题 id。 */
        fun fromId(@Suppress("UNUSED_PARAMETER") id: String): AppTheme = PURE
    }
}

/** 当前主题（由 MainActivity 注入，供首页等读取装饰与鼓励语样式） */
val LocalAppTheme = staticCompositionLocalOf { AppTheme.fromId(AppTheme.DEFAULT_ID) }
