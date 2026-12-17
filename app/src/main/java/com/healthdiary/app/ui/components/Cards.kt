package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.theme.wallpaperSurface
import com.healthdiary.app.ui.theme.LocalCustomWallpaper

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import dev.chrisbanes.haze.hazeChild
import dev.chrisbanes.haze.HazeStyle
import com.healthdiary.app.ui.theme.LocalEaseTokens
import com.healthdiary.app.ui.theme.LocalHazeState
import com.healthdiary.app.ui.theme.LocalGlassTheme
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.LocalGlassBlur
import com.healthdiary.app.ui.theme.GlassDefaults
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.theme.LocalCardElevation
import com.healthdiary.app.ui.components.CardTone

/**
 * 卡片外观的唯一出处：「描边 + 主题决定的轻投影 + surface 底色」。
 *
 * 手写 `clip(shape).background(colorScheme.surface)` 的地方**都该换成它**。
 * 纯白主题下卡片和页面底色同为 #FFFFFF，**漏掉描边的地方会整块消失**——
 * 日历格、聊天卡片这类「不是用 SoftCard 画的卡片」最容易漏。
 *
 * 和 [SoftCard] 的差别只有一个：那个走 M3 的 `Card`（自带点击/涟漪），
 * 这个给「自己拼布局」的场景用。
 */
@Composable
fun Modifier.appCard(shape: Shape = MaterialTheme.shapes.large): Modifier {
    if (LocalCustomWallpaper.current != null) return this.wallpaperSurface(shape, strong = true)
    if (LocalGlassTheme.current) return this.glassSurface(shape)
    // ⚠️⚠️ **非玻璃主题这条分支一度被我删掉过，是个真 bug**：
    // 当时把整个函数体换成 `= this.glassSurface(shape)`，而 glassSurface 在非玻璃主题
    // 会直接 `return this` —— 于是 appCard 在暖白/纯白下变成**彻底的空操作**：
    // 没底色、没描边、没阴影。用它的卡片（首页那四张统计卡、日历格、聊天卡）
    // 在整个 App 里就是一排「透明文字浮在背景上」，而且**换任何主题都不会变**——
    // 因为那条分支根本不存在。SoftCard 没受影响，它的底色是 M3 Card 自己画的，
    // 这也正是当时没被发现的原因。
    //
    // 所以这里必须**保留完整的非玻璃实现**，不能只留一个玻璃分支。
    val lift = LocalCardElevation.current
    return this
        // 投影要画在底色下面，所以放在链子最前面
        .then(if (lift > 0.dp) Modifier.shadow(lift, shape, clip = false) else Modifier)
        .clip(shape)
        .background(MaterialTheme.colorScheme.surface, shape)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
}

/**
 * 玻璃主题下的卡片表面：**模糊 + 半透明白**。
 *
 * ⚠️ 只有 `appCard` 与 `SoftCard` 会调它，而且**调用方必须自己保证
 * 非玻璃主题下另有一条完整的分支**（见 `appCard` 上面那段）。这个函数
 * 在非玻璃主题直接 `return this`，是「什么都不加」而不是「加了个透明的东西」——
 * 谁把调用点写成 `= this.glassSurface(shape)`，谁的卡片就会在那两个主题下消失。
 */
@Composable
internal fun Modifier.glassSurface(
    shape: Shape,
    fill: Color = LocalEaseTokens.current.cardFill,
    blurRadius: androidx.compose.ui.unit.Dp = 5.dp
): Modifier {
    if (LocalCustomWallpaper.current != null) return this.wallpaperSurface(shape, strong = true)
    if (!LocalGlassTheme.current) return this
    val tokens = LocalEaseTokens.current
    val haze = LocalHazeState.current
    val blur = LocalGlassBlur.current

    // ⚠️ **半透明白永远由我们自己画，不交给 Haze 的 tint**。
    //
    // 之前是把 tint 塞进 HazeStyle 里、不再自己画底，结果是：**Haze 一旦没解析出
    // 模糊源，这个节点就什么都不画**——卡片变成一个完全透明的洞，背景直接透上来
    // （首页那四张统计卡片就是这个症状：圆环卡和提示条正常，四张小卡几乎没有底）。
    // 现在拆成两层：hazeChild 只负责「把背后的像素糊上来」，白底由 background 兜住。
    // 顺序不能反——background 排在后面 = 画在模糊层**之上**，
    // 正好就是「磨砂玻璃 = 糊掉的背景 + 一层半透明白」。
    val frosted = if (haze != null && blur) {
        hazeChild(
            state = haze,
            shape = shape,
            style = HazeStyle(
                tint = Color.Transparent,
                blurRadius = blurRadius,
                noiseFactor = GlassDefaults.noiseFactor
            )
        )
    } else {
        Modifier
    }

    // 玻璃卡片的三件套：透底 + 白描边 + **顶部 1dp 高光**。
    // 高光用垂直渐变描边实现——亮在顶、化到透明，正是玻璃边缘那道反光；
    // 一圈等亮度的实线只会像「贴了个边框」。
    val base = this
        .shadow(tokens.shadowElevation, shape, clip = false,
            ambientColor = tokens.cardShadow.copy(alpha = tokens.shadowAmbient),
            spotColor = tokens.cardShadow.copy(alpha = tokens.shadowSpot))
        .clip(shape)
        .then(frosted)
        // 兜底且是主体：无论 Haze 有没有生效，卡片一定有一层半透明白
        .background(Brush.verticalGradient(listOf(fill.copy(alpha = .58f), fill.copy(alpha = .32f))), shape)
        .liquidGlassRim(shape, com.healthdiary.app.ui.theme.LocalDarkTheme.current)
    val highlight = tokens.cardTopHighlight
    return if (highlight == null) {
        base
    } else {
        base.border(
            1.dp,
            Brush.verticalGradient(listOf(highlight, Color.Transparent)),
            shape
        )
    }
}

/**
 * 大卡片的**旧名字**，2026-10-02 起是 [EaseCard] 的转发。
 *
 * ## 为什么保留这个名字
 *
 * 全 App 有 **90 处** `SoftCard(tone = CardTone.Blue, ...)`。逐个改成 `EaseCard(...)` 是纯粹的机械劳动、
 * 还一定会漏几个，结果是「有的页面新样式、有的页面旧样式」——那正是这次要消灭的东西。
 * 让它转发之后，**全 App 一次性**拿到统一的 28dp 圆角 / 白描边 / 彩影 / 20dp 内边距，
 * 真正需要人判断的只剩「这张卡该用哪一档 tone」。
 *
 * ## 删掉了三个参数
 *
 * `containerColor` / `containerBrush` / `shape`：
 * - 前两个是「各页面自己指定卡片底色」的出口，正是规格第 7 条要清理的**样式混用源头**；
 * - `shape` 之前各页传 20dp / 16dp 不等，现在统一由 [EaseCard] 定成 28dp。
 *
 * 底色请改用 [tone]，三个语义档见 [CardTone]。
 */
@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    /**
     * 可点卡片的交互源。
     *
     * ⚠️ 想让卡片有「按压缩放」时**必须传它**：`Modifier.pressScale()` 不传源
     * 就会自己再挂一个 `pointerInput`，和 Card 内部的 `clickable` **抢同一批事件**，
     * 表现是「要点得重、点得准才触发」。传进来两边共用一个源就没有这个问题。
     */
    interactionSource: MutableInteractionSource? = null,
    /** 不传时跟随本页的 [LocalCardTone]；页面没设过就是 [CardTone.Blue] */
    tone: CardTone = LocalCardTone.current,
    wallpaperRole: com.healthdiary.app.ui.theme.WallpaperRole = com.healthdiary.app.ui.theme.LocalWallpaperRole.current,
    content: @Composable ColumnScope.() -> Unit
) = EaseCard(
    tone = tone,
    wallpaperRole = wallpaperRole,
    modifier = modifier,
    contentPadding = contentPadding,
    onClick = onClick,
    interactionSource = interactionSource,
    content = content
)

/** 指标卡：标签 + 数值 + 单位 + 说明 */
@Composable
fun StatCard(
    label: String,
    value: String,
    unit: String = "",
    sub: String? = null,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    icon: EaseGlyph? = null,
    modifier: Modifier = Modifier
) {
    SoftCard(tone = CardTone.Blue, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(
                    icon, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = MaterialTheme.typography.displaySmall, color = valueColor)
            if (unit.isNotEmpty()) {
                Spacer(Modifier.width(4.dp))
                Text(unit, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (sub != null) {
            Spacer(Modifier.height(4.dp))
            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * 区块标题：标题 + 右侧补充。
 *
 * 2026-10-01 统一视觉：**标题前那枚彩色圆点去掉了**。卡片标题一律「纯文字 + 标题字级」，
 * 层级靠字号和留白拉开，不靠装饰件——一枚圆点既表达不了任何语义，又让 90 个调用点
 * 各自挑一个颜色，最后整页变成一堆彩色小点。
 *
 * ⚠️ 原来的 `dotColor` 参数**已删除**，不是留着不画：留一个画不出东西的参数，
 * 下一个调用方还会以为它有用。语义色应该落在**图标或数字**上（见 `Color.kt` 里
 * 「强调色只落在图标底 + 关键数字」那条约定）。
 */
@Composable
fun SectionTitle(
    title: String,
    trailing: String? = null,
    modifier: Modifier = Modifier
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        if (trailing != null) {
            Spacer(Modifier.weight(1f))
            Text(trailing, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 收藏图标（食谱用） */
@Composable
fun FavoriteIcon(favorite: Boolean, tint: Color = FavRed, modifier: Modifier = Modifier) {
    // 收藏时弹一下（0.8 → 过冲 → 1.0）。**首次组合不弹**：
    // 列表滚回来、或者整页重进时，所有已收藏的爱心会一起蹦一下，非常吵
    val scale = remember { Animatable(1f) }
    var seen by remember { mutableStateOf(false) }
    LaunchedEffect(favorite) {
        if (!seen) { seen = true; return@LaunchedEffect }
        if (favorite) {
            scale.snapTo(0.8f)
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }
    Icon(
        // 未收藏 = 空心灰描边，已收藏 = 实心填充。**只靠颜色区分是不够的**——
        // 描边/实心的形状差异在余光里也认得出来
        glyph = if (favorite) EaseIcons.Favorite else EaseIcons.FavoriteBorder,
        contentDescription = if (favorite) "已收藏" else "未收藏",
        tint = if (favorite) tint else MaterialTheme.colorScheme.outline,
        modifier = modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
    )
}

/** 收藏成功的暖红。比纯红轻、比橙色更「已收藏」，在两个主题下都够醒目 */
private val FavRed = Color(0xFFE5484D)
