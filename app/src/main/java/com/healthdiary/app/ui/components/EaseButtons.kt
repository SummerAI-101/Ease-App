package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.components.EaseText as Text

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import com.healthdiary.app.ui.icons.EaseGlyph
import com.healthdiary.app.ui.icons.EaseIcons
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.LocalEaseTokens
import kotlinx.coroutines.coroutineScope
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

@Composable
internal fun Modifier.buttonPress(source: MutableInteractionSource, downScale: Float): Modifier {
    if (!rememberMotionEnabled()) return this
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) downScale else 1f,
        animationSpec = spring(dampingRatio = .72f, stiffness = if (pressed) 2200f else 700f),
        label = "buttonPressScale"
    )
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

@Composable
internal fun EaseToolbarButton(
    icon: EaseGlyph,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    emphasized: Boolean = false,
    tint: Color = MaterialTheme.colorScheme.primary,
    badge: (@Composable () -> Unit)? = null
) {
    val ink = tint.copy(alpha = if (enabled) 1f else .38f)
    val interaction = remember { MutableInteractionSource() }
    val view = LocalView.current
    IconButton(
        onClick = {
            if (emphasized) performSelectionTick(view)
            onClick()
        },
        enabled = enabled,
        interactionSource = interaction,
        modifier = modifier.size(48.dp).buttonPress(interaction, .92f)
    ) {
        Box(
            Modifier.size(36.dp).background(ink.copy(alpha = if (emphasized) .16f else .08f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            EaseIcon(icon, description, Modifier.size(22.dp), tint = ink)
            if (badge != null) Box(Modifier.align(Alignment.TopEnd)) { badge() }
        }
    }
}

@Composable
internal fun EaseActionButton(
    label: String,
    icon: EaseGlyph,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    enabled: Boolean = true,
    tint: Color = Color.Unspecified,
    fill: Color = Color.Unspecified,
    iconRotation: Float = 0f,
    showLabel: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val ink = tint.takeUnless { it == Color.Unspecified }
        ?: if (emphasized) colors.onPrimaryContainer else colors.primary
    val visibleInk = if (enabled) ink else colors.onSurface.copy(alpha = .38f)
    val background = when {
        !enabled -> colors.onSurface.copy(alpha = .04f)
        fill != Color.Unspecified -> fill
        emphasized -> colors.primaryContainer
        else -> ink.copy(alpha = .08f)
    }
    val shape = RoundedCornerShape(12.dp)
    val interaction = remember { MutableInteractionSource() }
    val touchSize = if (showLabel) Modifier.heightIn(min = 48.dp) else Modifier.size(48.dp)
    val plateSize = if (showLabel) Modifier.heightIn(min = 36.dp) else Modifier.size(36.dp)
    Box(
        modifier.then(touchSize).buttonPress(interaction, .94f).clip(shape)
            .then(if (onClick == null) Modifier else Modifier.clickable(
                interactionSource = interaction,
                indication = androidx.compose.foundation.LocalIndication.current,
                enabled = enabled, role = Role.Button, onClick = onClick
            )),
        contentAlignment = Alignment.Center
    ) {
        Row(
            plateSize.background(background, shape).then(if (showLabel) Modifier.padding(horizontal = 12.dp) else Modifier),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EaseIcon(icon, label.takeUnless { showLabel }, Modifier.size(22.dp).graphicsLayer { rotationZ = iconRotation }, tint = visibleInk)
            if (showLabel) EaseCompactText(label, color = visibleInk, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
internal fun CheckInButton(
    label: String,
    checked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    reversible: Boolean = false,
    onCheckedClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val view = LocalView.current
    val motion = rememberMotionEnabled()
    val shape = CircleShape
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val checkedInk = if (dark) Color(0xFF7BE8B8) else Color(0xFF17845A)
    val checkedBgTop = if (dark) checkedInk.copy(alpha = .22f) else checkedInk.copy(alpha = .13f)
    val checkedBgBottom = if (dark) checkedInk.copy(alpha = .11f) else checkedInk.copy(alpha = .07f)
    val animationSpec = if (motion) tween<Color>(280, easing = FastOutSlowInEasing) else snap()
    val background by animateColorAsState(
        targetValue = when {
            checked -> checkedBgTop
            enabled -> colors.primary
            else -> colors.onSurface.copy(alpha = .06f)
        },
        animationSpec = animationSpec,
        label = "checkInBackground"
    )
    val backgroundBottom by animateColorAsState(
        targetValue = when {
            checked -> checkedBgBottom
            enabled -> androidx.compose.ui.graphics.lerp(colors.primary, Color.Black, if (dark) .12f else .08f)
            else -> colors.onSurface.copy(alpha = .04f)
        },
        animationSpec = animationSpec,
        label = "checkInBackgroundBottom"
    )
    val ink by animateColorAsState(
        targetValue = when {
            checked -> checkedInk
            enabled -> colors.onPrimary
            else -> colors.onSurfaceVariant
        },
        animationSpec = animationSpec,
        label = "checkInText"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            checked -> checkedInk.copy(alpha = if (dark) .42f else .28f)
            enabled -> Color.White.copy(alpha = if (dark) .22f else .34f)
            else -> Color.Transparent
        },
        animationSpec = animationSpec,
        label = "checkInBorder"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && motion) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 700f),
        label = "checkInPressScale"
    )
    val settleScale = remember { Animatable(1f) }
    val glintProgress = remember { Animatable(0f) }
    val haloProgress = remember { Animatable(0f) }
    var previousChecked by remember { mutableStateOf(checked) }
    val idleCycle = if (!checked && enabled && motion) {
        val infinite = androidx.compose.animation.core.rememberInfiniteTransition(label = "checkInIdle")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = androidx.compose.animation.core.LinearEasing),
                repeatMode = androidx.compose.animation.core.RepeatMode.Restart
            ),
            label = "checkInIdleGlint"
        ).value
    } else 1f
    val idleGlint = if (!checked && enabled && motion && idleCycle < 0.24f) idleCycle / 0.24f else -1f

    LaunchedEffect(checked) {
        val newlyChecked = checked && !previousChecked
        val newlyUnchecked = !checked && previousChecked
        previousChecked = checked
        if (newlyChecked && motion) {
            coroutineScope {
                launch {
                    settleScale.snapTo(0.90f)
                    settleScale.animateTo(1.06f, tween(135, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)))
                    settleScale.animateTo(1f, spring(dampingRatio = 0.48f, stiffness = 420f))
                }
                launch {
                    glintProgress.snapTo(0f)
                    glintProgress.animateTo(1f, tween(460, easing = CubicBezierEasing(0.18f, 0.9f, 0.25f, 1f)))
                    glintProgress.snapTo(0f)
                }
                launch {
                    haloProgress.snapTo(0f)
                    haloProgress.animateTo(1f, tween(420, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)))
                    haloProgress.snapTo(0f)
                }
            }
        } else if (newlyUnchecked && motion) {
            settleScale.snapTo(0.95f)
            settleScale.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = 500f))
        }
    }

    val interactive = enabled || (checked && onCheckedClick != null)
    val handleClick = {
        if (checked && !reversible && onCheckedClick != null) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            onCheckedClick()
        } else {
            val haptic = if (!checked) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
                else HapticFeedbackConstants.LONG_PRESS
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
            view.performHapticFeedback(haptic)
            onClick()
        }
    }
    val action = if (reversible) {
        Modifier.toggleable(
            value = checked,
            interactionSource = interaction,
            indication = null,
            enabled = interactive,
            role = Role.Checkbox
        ) { handleClick() }
    } else {
        Modifier.clickable(
            interactionSource = interaction,
            indication = null,
            enabled = interactive,
            role = Role.Button,
            onClick = handleClick
        )
    }
    Box(
        modifier.heightIn(min = 44.dp).then(action),
        contentAlignment = Alignment.Center
    ) {
        val pillElevation = if (!checked && enabled) {
            Modifier.shadow(
                elevation = 4.dp,
                shape = shape,
                clip = false,
                ambientColor = colors.primary.copy(alpha = if (dark) 0.18f else 0.14f),
                spotColor = colors.primary.copy(alpha = if (dark) 0.28f else 0.24f)
            )
        } else Modifier
        Box(
            Modifier
                .graphicsLayer {
                    val s = pressScale * settleScale.value
                    scaleX = s
                    scaleY = s
                    clip = false
                },
            contentAlignment = Alignment.Center
        ) {
            // 打卡/签到完成的瞬间：向外轻柔扩散一圈翡翠光环，随后柔和淡出
            if (haloProgress.value > 0.01f && haloProgress.value < 0.99f) {
                Canvas(Modifier.matchParentSize()) {
                    val p = haloProgress.value
                    val expand = 10.dp.toPx() * p
                    val alpha = (1f - p) * (1f - p) * (if (dark) 0.55f else 0.42f)
                    val corner = (size.height / 2f) + expand
                    drawRoundRect(
                        color = checkedInk.copy(alpha = alpha),
                        topLeft = Offset(-expand, -expand),
                        size = androidx.compose.ui.geometry.Size(size.width + expand * 2f, size.height + expand * 2f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(corner, corner),
                        style = Stroke(width = (2.2f - 1.2f * p).dp.toPx())
                    )
                }
            }
            Box(
                Modifier
                    .then(pillElevation)
                    .defaultMinSize(minWidth = 76.dp, minHeight = 36.dp)
                    .clip(shape)
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(background, backgroundBottom)
                        ),
                        shape
                    )
                    .then(
                        if (pressed && interactive) {
                            Modifier.background(
                                if (checked) checkedInk.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.09f),
                                shape
                            )
                        } else Modifier
                    )
                    .border(if (checked) 0.95.dp else 0.65.dp, borderColor, shape),
                contentAlignment = Alignment.Center
            ) {
                // 未签到时的克制周期性柔光扫过 / 完成瞬间的镜面高光
                val activeGlint = when {
                    glintProgress.value in 0.01f..0.99f -> glintProgress.value to (if (dark) 0.24f else 0.48f)
                    idleGlint in 0.01f..0.99f -> idleGlint to (if (dark) 0.16f else 0.26f)
                    else -> null
                }
                if (activeGlint != null) {
                    val (p, maxAlpha) = activeGlint
                    Canvas(Modifier.matchParentSize()) {
                        val bandW = size.width * 0.44f
                        val startX = -bandW + (size.width + bandW * 2f) * p
                        val fade = kotlin.math.sin(p * kotlin.math.PI).toFloat().coerceIn(0f, 1f)
                        val glintColor = Color.White.copy(alpha = maxAlpha * fade)
                        drawRect(
                            brush = androidx.compose.ui.graphics.Brush.linearGradient(
                                colors = listOf(Color.Transparent, glintColor, Color.Transparent),
                                start = Offset(startX, 0f),
                                end = Offset(startX + bandW, size.height)
                            )
                        )
                    }
                }
                Box(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = checked to label,
                        transitionSpec = {
                            val dir = if (targetState.first && !initialState.first) -1 else 1
                            (slideInVertically(tween(220, easing = FastOutSlowInEasing)) { dir * it / 2 } + fadeIn(tween(180)))
                                .togetherWith(slideOutVertically(tween(160, easing = FastOutSlowInEasing)) { -dir * it / 2 } + fadeOut(tween(120)))
                        },
                        label = "checkInContent"
                    ) { (_, text) ->
                        EaseCompactText(
                            text,
                            color = ink,
                            style = MaterialTheme.typography.labelMedium.copy(
                                letterSpacing = androidx.compose.ui.unit.TextUnit(0.35f, androidx.compose.ui.unit.TextUnitType.Sp)
                            ),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

/**
 * 全 App 的**主按钮**：实心 accent 底 + 白字 + 20dp 圆角 + 48dp 高。
 *
 * ## 为什么底色取的是 tone 而不是写死一个蓝
 *
 * 规格里「主按钮用 accent」，而 accent 有 Blue / Green / Sky 三档，归属看这一页属于哪一类
 * （见 [CardTone]）。默认值读 [LocalCardTone]，所以页面只要在根节点挂了
 * `CardToneScope(...)`，页内所有主按钮自动是对的颜色，**不用逐处传色**。
 *
 * ## [accent] 这个参数是给谁留的
 *
 * 便便（棕）/ 经期（珊瑚）/ 亲密（雾紫）/ 搭子（青）这四个模块**不在 accent 三档里**，
 * 它们的主按钮必须保持自己的语义色——这是「语义色全留」那条口径的一部分，
 * 不是漏改。这些页面显式传 `accent = StoolBrown` 即可。
 *
 * ## 和 [SheetPrimaryButton] 的关系
 *
 * 后者是底部面板专用的同款按钮，转发到这里，两者**外观必须一致**；
 * 改外观只改这一个文件。
 */
@Composable
fun EasePrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    EasePrimaryButton(onClick, modifier, enabled, accent) {
        Text(
            label,
            style = MaterialTheme.typography.titleSmall.copy(
                letterSpacing = androidx.compose.ui.unit.TextUnit(0.25f, androidx.compose.ui.unit.TextUnitType.Sp)
            ),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

/**
 * 内容槽版本。给「按钮里除了文字还有图标 / 进度点」的少数几处用。
 *
 * 统一全 App 主操作条按钮的视觉质感：16dp 柔润圆角、48dp 触控高度、微光垂直渐变、
 * 极细内高光描边、浅色柔和投影与按压微缩回弹 + 轻触觉反馈。
 */
@Composable
fun EasePrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = MaterialTheme.colorScheme.primary,
    content: @Composable RowScope.() -> Unit
) {
    if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current) {
        com.healthdiary.app.ui.theme.WallpaperOverlay {
            EasePrimaryButton(onClick, modifier, enabled, accent, content)
        }
        return
    }
    val dark = LocalDarkTheme.current
    val view = LocalView.current
    val pressSource = remember { MutableInteractionSource() }
    val pressed by pressSource.collectIsPressedAsState()
    val shape = RoundedCornerShape(16.dp)
    val foreground = if (accent == MaterialTheme.colorScheme.primary) MaterialTheme.colorScheme.onPrimary else Color.White
    val contentColor = if (enabled) foreground else foreground.copy(alpha = 0.72f)
    val topColor = if (enabled) accent else accent.copy(alpha = 0.28f)
    val bottomColor = if (enabled) {
        androidx.compose.ui.graphics.lerp(accent, Color.Black, if (dark) 0.11f else 0.07f)
    } else {
        accent.copy(alpha = 0.24f)
    }
    val borderColor = if (enabled) {
        Color.White.copy(alpha = if (dark) 0.16f else 0.28f)
    } else {
        accent.copy(alpha = 0.12f)
    }
    val liftModifier = if (enabled && !dark) {
        Modifier.shadow(
            elevation = 5.dp,
            shape = shape,
            clip = false,
            ambientColor = accent.copy(alpha = 0.08f),
            spotColor = accent.copy(alpha = 0.20f)
        )
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .buttonPress(pressSource, .965f)
            .then(liftModifier)
            .defaultMinSize(minWidth = 64.dp, minHeight = 48.dp)
            .clip(shape)
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(topColor, bottomColor)), shape)
            .then(
                if (pressed && enabled) Modifier.background(Color.Black.copy(alpha = 0.08f), shape)
                else Modifier
            )
            .border(0.75.dp, borderColor, shape)
            .clickable(
                interactionSource = pressSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onClick()
                }
            )
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides contentColor,
            androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = androidx.compose.ui.unit.TextUnit(0.25f, androidx.compose.ui.unit.TextUnitType.Sp)
            )
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }
    }
}

@Composable
fun EaseSecondaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    EaseSecondaryButton(onClick, modifier, enabled, accent) {
        Text(
            label,
            style = MaterialTheme.typography.titleSmall.copy(
                letterSpacing = androidx.compose.ui.unit.TextUnit(0.2f, androidx.compose.ui.unit.TextUnitType.Sp)
            ),
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

/** 内容槽版本，与 [EasePrimaryButton] 保持同款圆角、高度与轻盈按压手感。 */
@Composable
fun EaseSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = MaterialTheme.colorScheme.primary,
    content: @Composable RowScope.() -> Unit
) {
    if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current) {
        com.healthdiary.app.ui.theme.WallpaperOverlay {
            EaseSecondaryButton(onClick, modifier, enabled, accent, content)
        }
        return
    }
    val dark = LocalDarkTheme.current
    val view = LocalView.current
    val pressSource = remember { MutableInteractionSource() }
    val pressed by pressSource.collectIsPressedAsState()
    val shape = RoundedCornerShape(16.dp)
    val container = LocalEaseTokens.current.wellFill
    val contentColor = if (enabled) accent else accent.copy(alpha = 0.38f)
    val borderColor = accent.copy(
        alpha = when {
            !enabled -> 0.08f
            dark -> 0.24f
            else -> 0.16f
        }
    )
    Box(
        modifier = modifier
            .buttonPress(pressSource, .965f)
            .defaultMinSize(minWidth = 64.dp, minHeight = 48.dp)
            .clip(shape)
            .background(container, shape)
            .then(
                if (pressed && enabled) Modifier.background(accent.copy(alpha = 0.07f), shape)
                else Modifier
            )
            .border(0.8.dp, borderColor, shape)
            .clickable(
                interactionSource = pressSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onClick()
                }
            )
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides contentColor,
            androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Medium,
                letterSpacing = androidx.compose.ui.unit.TextUnit(0.2f, androidx.compose.ui.unit.TextUnitType.Sp)
            )
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }
    }
}
