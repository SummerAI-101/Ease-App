package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.components.EaseText as Text

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.healthdiary.app.ui.theme.InputFieldShape
import com.healthdiary.app.ui.theme.LocalEaseTokens
import com.healthdiary.app.ui.theme.LocalGlassTheme
import com.healthdiary.app.ui.theme.LocalHazeState
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.SheetState
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import com.healthdiary.app.ui.components.EaseFilterChip
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors

/**
 * 底部弹层的统一外观。所有 BottomSheet 都从这里出发，
 * 免得「弹窗底色」「输入框样式」「选中态」各写各的、越改越散。
 */

/**
 * 弹层顶部圆角。
 *
 * 2026-10-11 从 24dp 提到 **28dp** —— 和卡片、对话框用的是同一个值
 * （`MaterialTheme.shapes.extraLarge`）。在这之前弹层是 24、对话框是 28、卡片是 28，
 * 三样「浮起来的东西」三种圆角，同一屏里先开面板再弹确认框就能看出对不上。
 */
private val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

/** 共用底部弹层，使用实色面板和轻遮罩，保持背景内容清晰。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppBottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState? = null,
    scrollable: Boolean = false,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    scrollState: ScrollState? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current) {
        com.healthdiary.app.ui.theme.WallpaperOverlay {
            AppBottomSheet(onDismiss, modifier, sheetState, scrollable, dismissOnBackPress, dismissOnClickOutside, scrollState, content)
        }
        return
    }
    val tokens = LocalEaseTokens.current
    val mayDismiss by androidx.compose.runtime.rememberUpdatedState(dismissOnClickOutside)
    val defaultState = rememberModalBottomSheetState(skipPartiallyExpanded = true,
        confirmValueChange = { target ->
            target != androidx.compose.material3.SheetValue.Hidden || mayDismiss
        })
    val activeState = sheetState ?: defaultState
    DisposableEffect(Unit) {
        AppSheetVisibility.opened()
        onDispose { AppSheetVisibility.closed() }
    }
    val maxHeight = LocalConfiguration.current.screenHeightDp.dp * .86f
    CompositionLocalProvider(LocalOverlayStyle provides tokens.overlay, LocalCardTone provides CardTone.Blue,
        com.healthdiary.app.ui.theme.LocalWallpaperGroup provides (com.healthdiary.app.ui.theme.LocalCustomWallpaper.current != null)) {
        ModalBottomSheet(
            onDismissRequest = { if (dismissOnClickOutside) onDismiss() },
            properties = androidx.compose.material3.ModalBottomSheetProperties(shouldDismissOnBackPress = dismissOnBackPress),
            sheetState = activeState,
            shape = SheetShape,
            tonalElevation = 0.dp,
            // 拖动条换成需求指定的 36dp × 4dp 浅灰。M3 默认那根是 32×4 且颜色跟主题走，
            // 三个「+」面板要长得一模一样，就得固定下来。
            dragHandle = sheetDragHandle(),
            containerColor = tokens.overlay.fill,
            scrimColor = OverlayScrim,
            modifier = modifier,
            content = {
                val scrolling = if (scrollable) {
                    Modifier.heightIn(max = maxHeight).imePadding().verticalScroll(scrollState ?: rememberScrollState())
                } else Modifier
                // The sheet owns the entrance. Animating its content/height as well
                // changes the anchors while it is moving and produces a visible hitch.
                Column(Modifier.fillMaxWidth().heightIn(max = maxHeight).then(scrolling)) {
                    CompositionLocalProvider(LocalHazeState provides null, LocalShowCardOutlines provides false) { content() }
                }
            }
        )
    }
}

/** 弹层正文的标准内边距，避免每个弹层各写一套撑不满/贴太紧 */
val SheetContentPadding = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 28.dp)

/**
 * 带彩色底色的功能图标（首页那套「图标底 + 语义色」的做法）。
 *
 * 纯灰线性图标在一排选项里几乎没法做视觉锚点：眼睛扫过去全是灰线。
 * 底色用 `accent.copy(alpha = 0.14f)`——**只铺图标底这一小块**，
 * 不做大色块，保证和首页统计卡是同一套语言。
 */
@Composable
fun IconBadge(
    icon: EaseGlyph,
    accent: Color,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    corner: Dp = 14.dp,
    iconSize: Dp = 20.dp
) {
    val theme = com.healthdiary.app.ui.theme.LocalAppTheme.current
    val ink = when(theme) {
        com.healthdiary.app.ui.theme.AppTheme.PAPER, com.healthdiary.app.ui.theme.AppTheme.WARM -> MaterialTheme.colorScheme.primary
        com.healthdiary.app.ui.theme.AppTheme.GLASS -> androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.primary, accent, .22f)
        else -> accent
    }
    val shape = when(theme) {
        com.healthdiary.app.ui.theme.AppTheme.PAPER -> RoundedCornerShape(7.dp)
        com.healthdiary.app.ui.theme.AppTheme.GLASS -> androidx.compose.foundation.shape.CircleShape
        else -> RoundedCornerShape(corner)
    }
    Box(modifier.size(size).clip(shape).background(ink.copy(alpha = if(theme == com.healthdiary.app.ui.theme.AppTheme.PAPER) .07f else .12f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = ink, modifier = Modifier.size(iconSize))
    }
}

/**
 * 输入框。
 *
 * **白 70% 底 + 1dp 当前 tone 的描边（未聚焦 25%、聚焦拉满）。**
 *
 * ## 这份文档曾经和实现是反的
 *
 * 它长期写着「透明底 + 1dp 浅灰描边」，而代码早就改成了「浅灰实心填充、描边默认透明」。
 * 2026-10-02 按**实现**为准重定，并把文档改对——照文档改会把 27 个调用点的观感全变一遍。
 *
 * ## 为什么底色用「白 70%」而不是 surfaceVariant
 *
 * surfaceVariant 是**灰**的。这个 App 反复栽在「拿一大块灰色当分隔/强调」上
 * （导航栏底、识别页卡片、并入套餐行、身体数据输入框…），灰块把
 * 「这里有一块区域」和「这里可以输入」两件事混成一个视觉信号，满屏灰块时
 * 真正的可交互区反而找不出来。
 *
 * 白 70% 既能让输入框从卡片上「凹」下去，又不引入第二个灰色层级；
 * 它和 tone 的描边一起构成「可输入」这一个信号。
 *
 * ⚠️ 描边宽度**恒为 1dp**，只换颜色：宽度一旦随状态变，聚焦前后内容会横向挪位。
 */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: EaseGlyph? = null,
    suffix: String? = null,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    /**
     * 密码框用 `PasswordVisualTransformation()`。
     *
     * 之所以要有这个参数：登录表单也要走这个组件（全 App 输入框必须长得一样），
     * 而密码是唯一需要遮字符的场景——没有它就只能在登录页另写一个输入框，
     * 那正是「两处样式迟早长歪」的开端。
     */
    visualTransformation: VisualTransformation = VisualTransformation.None,
    /** 尾部插槽（搜索框的清空按钮这类）。不传就什么都不占 */
    trailing: (@Composable () -> Unit)? = null,
    /** 多行输入（笔记、做法步骤）用；>1 时不再强制单行 */
    minLines: Int = 1
) {
    if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current) {
        com.healthdiary.app.ui.theme.WallpaperOverlay {
            AppTextField(value, onValueChange, placeholder, modifier, leadingIcon, suffix, singleLine,
                keyboardOptions, visualTransformation, trailing, minLines)
        }
        return
    }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()

    val shape = InputFieldShape
    // 2026-10-02：描边和光标一律跟当前页面的 tone 走，不再是主题蓝
    val accent = LocalCardTone.current.accentNow
    // 未聚焦 25%、聚焦拉满 —— 边界恒在，只是深浅变，所以聚焦时不会有东西「冒出来」
    val borderColor by animateColorAsState(
        targetValue = if (focused) accent.copy(alpha = .65f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f),
        animationSpec = tween(180),
        label = "fieldBorder"
    )
    // ⚠️ 2026-10-11：底色不再写死白 60% / 白 8%，而是取**主题的 `wellFill`**。
    //
    // 写死白 60% 在暖白 / 玻璃上没问题（那两套卡片本身就是半透的白），
    // 但纯白和纸感的卡片是**不透明纯白**——白 60% 压上去等于没有，输入框会整块消失、
    // 只剩一圈描边，用户看不出「这里可以打字」。
    // 深色那一支主题令牌里也是白 8%，行为和原来一模一样。
    //
    // 在**浮层里**（弹窗 / 底部面板）时优先用浮层自己的输入框底色：
    // 浮层底是不透明实色，`wellFill` 的 alpha 叠上去会和浮层底色混出一层脏色，
    // 而且深浅模式下混出来的结果还不一样。这套实色令牌一直都在，只是之前没接上。
    val containerColor = LocalOverlayStyle.current?.field ?: LocalEaseTokens.current.wellFill

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        minLines = minLines,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(accent),
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        interactionSource = interaction,
        decorationBox = { innerTextField ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(containerColor)
                    .border(1.dp, borderColor, shape)
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (leadingIcon != null) {
                    Icon(
                        leadingIcon, null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(
                            placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            // 比正文浅一大截：既能当提示，又不会在视觉上冒充已填内容
                            color = FieldPlaceholderColor
                        )
                    }
                    innerTextField()
                }
                if (suffix != null) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        suffix,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (trailing != null) trailing()
            }
        }
    )
}

/** placeholder 专用浅灰。写死是因为它就是「比正文浅」这一件事，不该随主题变深浅 */
private val FieldPlaceholderColor = Color(0xFFB0B0B0)

/**
 * 胶囊长什么样。
 *
 * **未选中态两种完全一样：透明底 + 1dp 浅灰描边。**（原来是「浅灰实心 + 去描边」，
 * 那是「拿灰色块当分隔」那一套，已经废掉了——见 [AppTextField] 上面那段。）
 *
 * 两种 style 的区别只在**选中态**，按"这块东西有多重要"挑：
 * - [Solid] 全站默认：选中 = 实心主题蓝 + 白字。主选项、克重预设用它
 * - [Soft] 选中 = 浅蓝底 + 蓝字，最轻的一档。给"金额分类"这种和主操作无关、
 *   只是顺手标一下的选项用——一整排实心蓝会把真正要点的确认按钮淹没掉
 */
enum class ChipStyle {
    Solid,
    Soft,
    /**
     * 未选中态是**浅灰底 + 灰字**（而不是软态的透明底 + 描边）。
     * 给「全部 / 已收藏」这种并排的分段选择用：一整排都是实心底，
     * 只有选中的那个是蓝的，扫一眼就知道当前在哪一档。
     */
    Muted
}

/**
 * 胶囊选项按钮（运动类型、分类标签这类）。
 *
 * 未选中一律是**透明底 + 1dp 浅灰描边**，选中才有底色（见 [ChipStyle]）。
 * 也就是说，一排胶囊里"有颜色的那个"就是当前选中的那个——靠底色而不是靠边框粗细，
 * 不需要凑近看边框深浅。
 *
 * 点击反馈照搬底部导航那套：按下 `tween(90)` 缩到 0.94，再 `spring` 弹回，
 * 靠 MediumBouncy 的过冲给一点弹性。**不动尺寸，只动 transform。**
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ChipStyle = ChipStyle.Solid,
    /**
     * 文字右边的插槽（自定义分类的「⋯」编辑入口这类）。
     *
     * 里面的图标自带 clickable，比胶囊本身更靠内，会**先**吃掉点击——
     * 所以点它不会顺带触发选中。这是 Compose 的 Main 事件传递规则（子先于父），
     * 不用另加 stopped 判断。
     */
    trailing: (@Composable () -> Unit)? = null,
    /**
     * 小一号：矮一点、字小一点。
     *
     * 给**快捷值**这类辅助胶囊用（「半盒 / 1盒 / 2盒」）。主选择控件别开它 ——
     * 一整排都缩下去之后，这一屏就没有「主控件」了。
     * 默认 false，所以已有的调用方一个都没变。
     */
    compact: Boolean = false,
    onLongClick: (() -> Unit)? = null
) {
    if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current && selected) {
        com.healthdiary.app.ui.theme.WallpaperOverlay {
            AppChip(label, selected, onClick, modifier, style, trailing, compact, onLongClick)
        }
        return
    }
    // 2026-10-02：整支胶囊改用当前页面的 tone.accent，不再是主题蓝。
    // 未选中 = accent 15% 底 + accent 字；选中 = accent 实心 + 白字。
    // 靠「浓淡」而不是「有边没边」区分选中，一排胶囊里深浅一目了然。
    val accent = LocalCardTone.current.accentNow
    val soft = style == ChipStyle.Soft
    val muted = style == ChipStyle.Muted
    // 浮层里用**实色**块：浮层底已经不透明，再叠 15% 的 accent 会和白底混出
    // 一层说不清的浅蓝，深色下混出来又是另一个颜色
    val overlay = LocalOverlayStyle.current
    val bg by animateColorAsState(
        targetValue = when {
            selected -> accent
            overlay != null -> overlay.tile
            else -> accent.copy(alpha = 0.15f)
        },
        animationSpec = tween(180),
        label = "chipBg"
    )
    val content by animateColorAsState(
        targetValue = if (selected) Color.White else accent,
        animationSpec = tween(180),
        label = "chipText"
    )
    // 边界一律交给底色表达，不描边：底色深浅已经把选中态说清了，
    // 再加一圈边就是同一个信息说两遍
    val borderColor = Color.Transparent

    var pressed by remember { mutableStateOf(false) }
    val scale = animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = if (pressed) tween(90, easing = FastOutSlowInEasing)
        else spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "chipScale"
    )
    LaunchedEffect(pressed) {
        if (pressed) {
            delay(100)
            pressed = false
        }
    }

    Box(
        modifier
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .clip(CircleShape)          // 胶囊：和圆角矩形一眼区分开
            .background(bg)
            .border(1.dp, borderColor, CircleShape)
            // 水波纹也去掉：缩放本身就是反馈，再来一圈涟漪会打架
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onLongClick = onLongClick,
                onClick = {
                    onClick()
                    pressed = true
                }
            )
            .padding(
                horizontal = if (compact) 12.dp else 16.dp,
                vertical = if (compact) 5.dp else 9.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = (if (compact) MaterialTheme.typography.labelMedium
                else MaterialTheme.typography.labelLarge).copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = content,
                softWrap = true
            )
            if (trailing != null) {
                Spacer(Modifier.width(5.dp))
                trailing()
            }
        }
    }
}

/**
 * 侧滑抽屉的不透明度。
 *
 * ⚠️ 原来定义在 `SwipeActionDrawer.kt`（那个组件 2026-10-01 已整体删除）。
 * 现在只剩「我的」页的快捷入口抽屉还在用它，就挪到真正的消费点旁边。
 */
const val DRAWER_ALPHA = 0.78f

/**
 * 侧滑抽屉 / 下拉面板的底色。
 *
 * 非玻璃主题下就是原来的 `surface.copy(alpha = DRAWER_ALPHA)`（0.78）——
 * 那点透明度在纯白/暖白下看不出来：页面底色本来就是一片浅色，78% 的白盖上去
 * 几乎就是白的。但**玻璃主题下页面本身是半透明的**，底下还压着渐变色斑和
 * 半透明卡片，再叠一层 78% 就变成「抽屉文字和页面文字互相压字」。
 *
 * ⚠️ 玻璃主题**跑在自己的窗口里**，Haze 取不到背景像素（跨窗口），
 * 所以它做不了真正的背景模糊——半透明在这里只剩「看得见下层」这一个后果。
 * 抽屉使用主题浮层底色。
 */
@Composable
fun drawerSurfaceColor(): Color = if (LocalGlassTheme.current) {
    LocalEaseTokens.current.overlay.fill
} else {
    MaterialTheme.colorScheme.surface.copy(alpha = DRAWER_ALPHA)
}

/**
 * 弹层底部的操作区：**主操作实心蓝底白字，次操作纯文字**。
 *
 * 两个 TextButton 并排是最容易犯的错——权重完全一样，用户得读完字才知道点哪个。
 */
@Composable
fun SheetActions(
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmEnabled: Boolean = true,
    dismissText: String = "取消",
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EaseSecondaryButton(
            label = dismissText,
            onClick = onDismiss,
            modifier = Modifier.weight(1f),
            accent = MaterialTheme.colorScheme.onSurfaceVariant
        )
        EasePrimaryButton(
            label = confirmText,
            onClick = onConfirm,
            modifier = Modifier.weight(1.45f),
            enabled = confirmEnabled
        )
    }
}

/** 弹层里的分区标题（左侧一小段说明文字） */
@Composable
fun SheetSectionLabel(text: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (trailing != null) {
            Spacer(Modifier.weight(1f))
            Text(
                trailing,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}

/** 竖向占位，弹层里用得很多 */
@Composable
fun SheetGap(height: Dp = 12.dp) = Spacer(Modifier.height(height))

/** 弹层里的纵向内容列，统一间距 */
@Composable
fun SheetColumn(
    modifier: Modifier = Modifier,
    spacing: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing), content = content)
}

/** Quiet selection colors; category filters opt into text-only treatment. */
@Composable
fun EaseFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    category: Boolean = false
) {
    if (category) {
        val ink = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides ink) {
            androidx.compose.material3.ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(color = ink,
                fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal)) {
                Row(modifier.heightIn(min = 48.dp).clickable(enabled = enabled, onClick = onClick)
                    .semantics { this.selected = selected }.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    leadingIcon?.invoke()
                    label()
                }
            }
        }
        return
    }
    if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current && selected) {
        com.healthdiary.app.ui.theme.WallpaperOverlay {
            EaseFilterChip(selected, onClick, label, modifier, leadingIcon, enabled)
        }
        return
    }
    val accent = LocalCardTone.current.accentNow
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier,
        leadingIcon = leadingIcon,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = MaterialTheme.colorScheme.onSurface,
            selectedContainerColor = accent.copy(alpha = 0.10f),
            selectedLabelColor = accent,
            selectedLeadingIconColor = accent
        )
    )
}

/**
 * 裸 `OutlinedTextField` 的统一配色：白 60% 底 + accent 描边（未聚焦 25%、聚焦拉满）。
 *
 * ## 为什么不是把它们都换成 AppTextField
 *
 * 全 App 还有约 20 处直接用 M3 `OutlinedTextField`。它们和 `AppTextField`
 * （`BasicTextField` + 自绘 decoration）**不是同一个控件**：换过去要重写每处的
 * 边框、占位符、label 逻辑，而它们的 `label`、`keyboardOptions`、
 * `visualTransformation` 又各不相同——逐个改既慢又容易把某一处的行为改掉。
 *
 * 这个函数让它们在**一行之内**拿到同一套配色，layout 和行为一行不动。
 * 新写的输入框仍然应该用 [AppTextField]。
 */
@Composable
fun easeFieldColors(): TextFieldColors {
    val accent = LocalCardTone.current.accentNow
    // 在浮层里就换成**实色**（#F6F7FB + #E1E5F0）：浮层底已经不透明，
    // 输入框再铺一层 60% 的白会和白底混成一块看不出边界的灰，
    // 而且深色下混出来的结果完全不一样。见 `LocalOverlayStyle`。
    // ⚠️ 2026-10-11：页面上那一支也不再写死白 60%，改取主题的 `wellFill` ——
    // 纯白 / 纸感的卡片是不透明纯白，白 60% 压上去等于没有，输入框会整块消失。
    // 理由和 `AppTextField` 完全相同，两处必须给同一个值
    val overlay = LocalOverlayStyle.current
    val fill = overlay?.field ?: LocalEaseTokens.current.wellFill
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = fill,
        unfocusedContainerColor = fill,
        focusedBorderColor = accent.copy(alpha = .65f),
        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f),
        cursorColor = accent,
        focusedLabelColor = accent,
        unfocusedLabelColor = accent.copy(alpha = 0.75f)
    )
}
