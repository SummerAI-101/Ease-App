package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.theme.wallpaperSurface
import com.healthdiary.app.ui.theme.LocalCustomWallpaper

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.theme.CardStroke
import com.healthdiary.app.ui.theme.CardStrokeDark
import com.healthdiary.app.ui.theme.CardWhite
import com.healthdiary.app.ui.theme.CardWhiteDark
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.LocalEaseTokens
import com.healthdiary.app.ui.theme.LocalGlassTheme
import com.healthdiary.app.ui.theme.MistPurple
import com.healthdiary.app.ui.theme.PeriodCoral
import com.healthdiary.app.ui.theme.StoolBrown

/**
 * 卡片的**语义色档**。全 App 只有这三档，新增前先想清楚它归哪一类。
 *
 * | tone | 用来表示 | 典型卡片 |
 * |---|---|---|
 * | [Blue] | 饮食 / 热量 / 评估 | 今日摄入、今日评估、专属计划 |
 * | [Green] | 身体 / 运动 | 减重进度、今日运动 |
 * | [Sky] | 喝水 / 待办 / 记账 | 今日喝水、今日计划 |
 * | [Stool] | 便便模块 | 便便记录、肠道评测 |
 * | [Period] | 周期（生理期）模块 | 经期日历、经期统计 |
 * | [Intimacy] | 亲密记录模块 | 亲密日历、亲密统计 |
 *
 * 后三档是**模块色**，不是第四/五/六种功能分类——规格里的 accent 只有前三档。
 * 加它们是因为便便/经期/亲密三个模块本来就各有自己的语义色（棕 / 珊瑚 / 雾紫），
 * 落在按钮和日历圆点上；卡片内部若固定用 Blue，同一页就会「绿点缀 + 棕按钮」两套色系。
 * 这三档的 [accent] **直接引用 `theme/Color.kt` 里那支模块色**——
 * 刻意建立这层耦合：模块色改了，卡片点缀要跟着改，不该各走各的。
 *
 * 每档两套值：亮色一套（规格原文）、深色一套（**按同样色相派生**，规格没给）。
 * 深色那套不是简单地把亮色调暗——深色底上要**提亮强调色**才看得见，
 * 所以 [darkAccent] 比 [accent] 浅。
 *
 * ⚠️ [top] / [bottom] / [darkTop] / [darkBottom] 这四个**目前是死字段**：
 * 2026-10-02 第二轮把卡片底统一成磨砂白之后，没有任何代码再读它们。
 * 留着是因为「卡片浮不起来」那件事的三个候选方向之一是「把卡底改回带色调」，
 * 到时要用的就是这四个值。**新增档位时照填即可，但别以为它们会生效。**
 */
enum class CardTone(
    val top: Color,
    val bottom: Color,
    val accent: Color,
    val darkTop: Color,
    val darkBottom: Color,
    val darkAccent: Color
) {
    /** 主色：饮食 / 热量 */
    Blue(
        top = Color(0xFFEEF2FF), bottom = Color(0xFFE3E9FF), accent = Color(0xFF5B7CFA),
        darkTop = Color(0xFF252A3B), darkBottom = Color(0xFF1E2330), darkAccent = Color(0xFF8CA5FF)
    ),

    /** 健康：身体 / 运动 */
    Green(
        top = Color(0xFFEDF9F1), bottom = Color(0xFFDDF3E6), accent = Color(0xFF4CAF7A),
        darkTop = Color(0xFF20302A), darkBottom = Color(0xFF1A2620), darkAccent = Color(0xFF6FCF9B)
    ),

    /** 日常：喝水 / 待办 / 记账 */
    Sky(
        top = Color(0xFFEAF6FF), bottom = Color(0xFFD9EEFC), accent = Color(0xFF4AA8E8),
        darkTop = Color(0xFF20303C), darkBottom = Color(0xFF19262F), darkAccent = Color(0xFF6FC0F0)
    ),

    /** 便便模块。accent 引用 `StoolBrown` —— 和该模块按钮/日历圆点同一支色 */
    Stool(
        top = Color(0xFFF7F2EE), bottom = Color(0xFFF1E9E3), accent = StoolBrown,
        darkTop = Color(0xFF2A2320), darkBottom = Color(0xFF221C19), darkAccent = Color(0xFFC9A183)
    ),

    /** 周期（生理期）模块。accent 引用 `PeriodCoral` */
    Period(
        top = Color(0xFFFDF1F2), bottom = Color(0xFFFBE6E9), accent = PeriodCoral,
        darkTop = Color(0xFF2E2224), darkBottom = Color(0xFF251C1E), darkAccent = Color(0xFFEFB8BE)
    ),

    /** 亲密记录模块。accent 引用 `MistPurple` */
    Intimacy(
        top = Color(0xFFF5F2FB), bottom = Color(0xFFEDE8F7), accent = MistPurple,
        darkTop = Color(0xFF272334), darkBottom = Color(0xFF201D2A), darkAccent = Color(0xFFC0AEE0)
    );

    /**
     * 当前模式下的**强调色**。进度条、强调数字、按钮都用它。
     *
     * ⚠️ 是个 `@Composable` 取值器而不是普通属性：它要读 [LocalDarkTheme]。
     * 写成普通属性的话调用点会在非 Composable 上下文里读主题，直接编译不过。
     */
    val accentNow: Color
        @Composable get() = when {
            this == Blue -> MaterialTheme.colorScheme.primary
            com.healthdiary.app.ui.theme.LocalAppTheme.current in listOf(com.healthdiary.app.ui.theme.AppTheme.PAPER, com.healthdiary.app.ui.theme.AppTheme.WARM) &&
                (this == Green || this == Sky) -> MaterialTheme.colorScheme.primary
            LocalDarkTheme.current -> darkAccent
            else -> accent
        }
}

// ⚠️ 这里原来有两个写死的常量：`CardSurfaceWhite`（卡片底，白 78%）和
// `CardShadowColor`（投影色 #6C8CFF）。2026-10-04 主题外壳统一之后，
// 底色/描边/影色全部改从 `EaseThemeTokens` 取（暖白 82%、纯白 96%、玻璃 55%），
// 这两个常量已经没有引用，删掉——**留着一个没人用的旧值只会被下一个人当成真源**。

/**
 * 卡片标题色。配合 `fontWeight = SemiBold` 用。
 *
 * ## 2026-10-11：从写死的深蓝灰改成**跟随主题**
 *
 * 原来是 `Color(0xFF1F2A44)`（深蓝灰）写死，理由是「它只有亮/暗两态、不随主题变」。
 * 那个理由在**纸感**加进来之后就不成立了：纸感的文字三级全部转暖
 * （`PaperTextPrimary` = `#2E2A26`），而写死的深蓝灰压在暖白卡上会显出一层冷调，
 * 同一张卡片里「标题是冷的、正文是暖的」。
 *
 * 现在直接取 `colorScheme.onSurface`——它就是「内容表面上的正文色」这个语义槽位，
 * 六套主题各自给过值，深色也在里面。三套旧主题的实际变化肉眼几乎看不出
 * （#1F2A44 → #1D2330，都是深蓝灰）。
 */
@Composable
fun cardTitleColor(): Color = MaterialTheme.colorScheme.onSurface

/**
 * **这一页的默认 tone**。
 *
 * 页面在根节点用 `CompositionLocalProvider(LocalCardTone provides CardTone.Blue) { … }`
 * 定一次，页内所有没显式传 tone 的卡片就都是绿的了。
 *
 * 为什么要有它：一整页的卡片通常同一类语义（身体数据页全是身体、开销页全是记账），
 * 逐张传 tone 是几十处机械修改、还一定会漏。**单个卡片要不一样时仍然显式传 `tone =`**，
 * 显式值优先。
 */
val LocalCardTone = compositionLocalOf { CardTone.Blue }
internal val LocalShowCardOutlines = compositionLocalOf { true }

/**
 * 给**一个页面**定默认 tone。页内所有没显式传 `tone` 的卡片都用它。
 *
 * 调用点集中在 `HealthDiaryRoot` 的路由注册里（一处包一个页面），
 * 而不是让每个页面自己去改根节点——那样要动二十几个文件的根 composable，
 * 而且页面里嵌套的子组件容易漏。
 */
@Composable
fun CardToneScope(tone: CardTone, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalCardTone provides tone) { content() }
}

/**
 * 全 App 统一的卡片：**28dp 圆角 + tone 渐变底 + 1dp 白描边 + 彩色投影 + 20dp 内边距**。
 *
 * ## 玻璃主题下不铺 tone
 *
 * 玻璃主题的底由 `glassSurface` 决定（模糊 + 半透明白），再铺一层渐变就等于把玻璃糊死。
 * 这和 `SoftCard` 里 `containerBrush` / `tint` 已有的规矩是同一条。因此
 * **玻璃主题下看不到 Blue/Green/Sky 的区分**，也**不加彩影**（投影会把磨砂边描出来）。
 *
 * ## 投影
 *
 * 18dp，`ambientColor` / `spotColor` 用 tone 的 accent 兑 12% / 22% —— 阴影带一点卡片自己的色，
 * 三层同色卡叠着时不会糊成一片灰。这两个参数只有 API 28+ 生效，低版本回落成普通黑影。
 */
@Composable
fun EaseCard(
    /** 不传时跟随本页的 [LocalCardTone]（默认 Blue） */
    tone: CardTone = LocalCardTone.current,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    /**
     * ⚠️ 想让卡片有「按压缩放」时**必须传它**：`Modifier.pressScale()` 不传源
     * 就会自己再挂一个 `pointerInput`，和 Card 内部的 `clickable` 抢同一批事件。
     * 详见 `SoftCard` 的同名参数。
     */
    interactionSource: MutableInteractionSource? = null,
    /**
     * **不透明卡片**，给「固定纯白页面」用（知行两页）。
     *
     * `tokens.cardFill` 是**半透**的，压在纯白页面上等于没有底 —— 玻璃主题白 55%、
     * 暖白白 82%、纯白主题白 96%，前两档在纯白底上只剩一条描边，卡片就「浮」不起来了。
     *
     * 走这一档时**底 / 描边 / 投影全部绕过主题**（直接取 `theme/Color.kt` 的
     * `CardWhite` / `CardStroke`，深色取对应的 Dark 值），并且**不走玻璃**：
     * 知行那两页是定死的「纯白 + 品牌蓝」，本来就不打算随主题变。
     * 默认 `false`，现有调用方行为一个字节都不变。
     */
    solid: Boolean = false,
    wallpaperRole: com.healthdiary.app.ui.theme.WallpaperRole = com.healthdiary.app.ui.theme.LocalWallpaperRole.current,
    content: @Composable ColumnScope.() -> Unit
) {
    if (solid && com.healthdiary.app.ui.theme.LocalOpenWallpaper.current) {
        com.healthdiary.app.ui.theme.WallpaperOverlay {
            EaseCard(tone, modifier, contentPadding, onClick, interactionSource, solid, wallpaperRole, content)
        }
        return
    }
    if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current) {
        com.healthdiary.app.ui.theme.WallpaperOverlay {
            EaseCard(tone, modifier, contentPadding, onClick, interactionSource, solid, wallpaperRole, content)
        }
        return
    }
    val dark = LocalDarkTheme.current
    val pressSource = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by pressSource.collectIsPressedAsState()
    val compression by animateFloatAsState(if (pressed) .98f else 1f, spring(dampingRatio = .8f, stiffness = 550f), label = "cardPress")
    val glass = LocalGlassTheme.current
    // 28dp 就是 AppShapes.extraLarge —— 卡片圆角在这里定死，全 App 一个值
    val shape = MaterialTheme.shapes.extraLarge

    // ⚠️ 2026-10-02 第二轮：**卡片底不再随 tone 变**。
    // 上一版每档 tone 铺一层渐变底（Blue/Green/Sky 的浅色），这一版全 App 统一成
    // 「磨砂白」——卡片是同一件东西，颜色只留给卡片**内部的小面积点缀**
    // （标题条、进度条、强调数字、胶囊），见 CardTone 的注释。
    // tone 参数保留，因为卡片内部还要读它取 accent。
    // 底、描边、投影全部从主题 tokens 取（玻璃主题另走 glassSurface，它内部也读 tokens）。
    // ⚠️ 不要再在这里写 Color.White.copy(alpha = …)——那正是「切主题没反应」的成因
    val tokens = LocalEaseTokens.current
    // solid 档：整条链子绕过主题与玻璃，取 Color.kt 里的定值（见 solid 的注释）
    val fill = if (solid) (if (dark) CardWhiteDark else CardWhite) else tokens.cardFill
    val stroke = if (solid) (if (dark) CardStrokeDark else CardStroke) else tokens.cardBorder
    val shadowColor = if (solid) Color.Black else tokens.cardShadow
    val shadowElevation = if (solid) 4.dp else tokens.shadowElevation
    val shadowAmbient = if (solid) 0.04f else tokens.shadowAmbient
    val shadowSpot = if (solid) 0.06f else tokens.shadowSpot

    val hasWallpaper = LocalCustomWallpaper.current != null
    val liquid = glass && !solid && !hasWallpaper && LocalShowCardOutlines.current
    val showOutline = LocalShowCardOutlines.current
    val surface: Modifier = if (!showOutline) {
        Modifier.clip(shape).background(fill, shape)
    } else if (liquid) {
        Modifier
    } else {
        Modifier
            // 投影要在底色**下面**，所以排在链子最前
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                clip = false,
                ambientColor = shadowColor.copy(alpha = shadowAmbient),
                spotColor = shadowColor.copy(alpha = shadowSpot)
            )
            .clip(shape)
            .background(fill, shape)
            .border(1.dp, stroke, shape)
    }

    val colors = CardDefaults.cardColors(containerColor = Color.Transparent)

    val surfaceModifier = if (showOutline && hasWallpaper && !solid) {
        Modifier.wallpaperSurface(shape, role = wallpaperRole)
    } else surface
    val body: @Composable () -> Unit = {
        CompositionLocalProvider(LocalCardTone provides tone,
            com.healthdiary.app.ui.theme.LocalWallpaperGroup provides (hasWallpaper || com.healthdiary.app.ui.theme.LocalWallpaperGroup.current)) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    }
    val card: @Composable (Modifier) -> Unit = { decoration ->
        if (onClick != null) {
            Card(
                onClick = onClick,
                modifier = decoration,
                shape = shape,
                colors = colors,
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                interactionSource = pressSource
            ) { body() }
        } else {
            Card(modifier = decoration, shape = shape, colors = colors,
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) { body() }
        }
    }
    val pressedModifier = if (onClick == null) Modifier
    else Modifier.graphicsLayer { scaleX = compression; scaleY = compression }
    if (liquid) {
        LiquidGlassSurface(shape, modifier = modifier.then(pressedModifier),
            backdrop = null, elevation = shadowElevation, fillAlpha = .42f) {
            card(Modifier)
        }
    } else {
        card(modifier.then(surfaceModifier).then(pressedModifier))
    }
}
