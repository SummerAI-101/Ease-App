package com.healthdiary.app.ui.profile

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.R
import com.healthdiary.app.ui.components.CheckInButton
import com.healthdiary.app.ui.components.EaseIcon
import com.healthdiary.app.ui.components.EaseText
import com.healthdiary.app.ui.components.rememberMotionEnabled
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.LocalOpenWallpaper
import com.healthdiary.app.ui.theme.LocalWallpaperGroup
import com.healthdiary.app.ui.theme.OpenWallpaperRegion
import com.healthdiary.app.ui.theme.wallpaperSurface
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun ProfileCheckInStrip(
    streak: Int,
    logged: Boolean,
    onOpen: () -> Unit,
    onCheckIn: () -> Unit,
    pointsEntry: @Composable () -> Unit
) {
    if (LocalOpenWallpaper.current && !LocalWallpaperGroup.current) {
        OpenWallpaperRegion { ProfileCheckInStrip(streak, logged, onOpen, onCheckIn, pointsEntry) }
        return
    }
    val open = LocalOpenWallpaper.current
    val dark = LocalDarkTheme.current
    val colors = MaterialTheme.colorScheme
    val view = LocalView.current
    val motion = rememberMotionEnabled()
    val shape = RoundedCornerShape(18.dp)

    val litAmber = if (dark) Color(0xFFF6B959) else Color(0xFFE48922)
    val litEmber = if (dark) Color(0xFFFF7B54) else Color(0xFFE65C32)
    val flameColor by animateColorAsState(
        targetValue = if (logged) litAmber else colors.primary,
        animationSpec = tween(260),
        label = "checkInFlameTint"
    )
    val flameBg by animateColorAsState(
        targetValue = if (logged) litAmber.copy(alpha = if (dark) .24f else .16f) else colors.primaryContainer,
        animationSpec = tween(260),
        label = "checkInFlameBg"
    )
    val stripBorder by animateColorAsState(
        targetValue = if (logged) litAmber.copy(alpha = if (dark) .28f else .22f) else colors.primary.copy(alpha = if (dark) .22f else .14f),
        animationSpec = tween(260),
        label = "checkInStripBorder"
    )

    // 活火微呼吸 / 未签到轻柔微光与微微摇曳（无障碍减弱动效时关闭）
    val infinite = rememberInfiniteTransition(label = "checkInFlameLife")
    val breath by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (logged) 1900 else 2100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "checkInFlameBreath"
    )
    val idleSheenPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "checkInIdleSheen"
    )
    val livingScale = if (motion) {
        if (logged) (0.97f + 0.06f * breath) else (0.98f + 0.045f * breath)
    } else 1f
    val unlitTilt = if (motion && !logged) (-3.2f + 6.4f * breath) else 0f
    val unlitFloatDp = if (motion && !logged) (-1.1f * breath) else 0f
    val livingGlowAlpha = if (motion && logged) (0.16f + 0.16f * breath) else 0f
    val unlitAuraAlpha = if (motion && !logged) (0.09f + 0.14f * breath) else 0f
    val unlitSheen = if (motion && !logged && idleSheenPhase < 0.28f) (idleSheenPhase / 0.28f) else -1f

    // 火焰点击与点燃的并行交互动效
    val flameScale = remember { Animatable(1f) }
    val flameTilt = remember { Animatable(0f) }
    val sparkProgress = remember { Animatable(0f) }
    val plusOneProgress = remember { Animatable(0f) }
    var pokeNonce by remember { mutableIntStateOf(0) }
    var prevLogged by remember { mutableStateOf(logged) }

    // 真正完成今日签到时：并行点燃（火焰弹跳 + 摇曳 + 8颗火花粒子飞溅 + 扩散光环 + "+1" 浮起）
    LaunchedEffect(logged) {
        if (logged && !prevLogged && motion) {
            coroutineScope {
                launch {
                    flameScale.snapTo(0.80f)
                    flameScale.animateTo(1.28f, tween(130, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)))
                    flameScale.animateTo(1f, spring(dampingRatio = 0.40f, stiffness = 360f))
                }
                launch {
                    flameTilt.snapTo(-9f)
                    flameTilt.animateTo(7f, tween(110, easing = FastOutSlowInEasing))
                    flameTilt.animateTo(-3f, tween(90, easing = FastOutSlowInEasing))
                    flameTilt.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 420f))
                }
                launch {
                    sparkProgress.snapTo(0f)
                    sparkProgress.animateTo(1f, tween(560, easing = CubicBezierEasing(0.16f, 1f, 0.30f, 1f)))
                    sparkProgress.snapTo(0f)
                }
                launch {
                    plusOneProgress.snapTo(0f)
                    plusOneProgress.animateTo(1f, tween(780, easing = CubicBezierEasing(0.18f, 0.9f, 0.25f, 1f)))
                    plusOneProgress.snapTo(0f)
                }
            }
        }
        prevLogged = logged
    }

    // 已签到时轻戳火花：触发轻巧的「火星溅射 + 火焰俏皮抖动」微交互
    LaunchedEffect(pokeNonce) {
        if (pokeNonce > 0 && motion) {
            coroutineScope {
                launch {
                    flameScale.snapTo(0.86f)
                    flameScale.animateTo(1.18f, tween(110, easing = FastOutSlowInEasing))
                    flameScale.animateTo(1f, spring(dampingRatio = 0.44f, stiffness = 420f))
                }
                launch {
                    val dir = if (pokeNonce % 2 == 0) 1f else -1f
                    flameTilt.snapTo(dir * 8f)
                    flameTilt.animateTo(-dir * 5f, tween(95, easing = FastOutSlowInEasing))
                    flameTilt.animateTo(0f, spring(dampingRatio = 0.52f, stiffness = 440f))
                }
                launch {
                    sparkProgress.snapTo(0f)
                    sparkProgress.animateTo(1f, tween(460, easing = CubicBezierEasing(0.18f, 1f, 0.30f, 1f)))
                    sparkProgress.snapTo(0f)
                }
            }
        }
    }

    val flameInteraction = remember { MutableInteractionSource() }
    val flamePressed by flameInteraction.collectIsPressedAsState()
    val flamePressScale by animateFloatAsState(
        targetValue = if (flamePressed && motion) 0.85f else 1f,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = 680f),
        label = "checkInFlamePress"
    )

    Row(
        Modifier
            .fillMaxWidth()
            .wallpaperSurface(shape)
            .graphicsLayer { clip = false }
            .then(
                if (open) Modifier
                else Modifier
                    .background(
                        if (logged) litAmber.copy(alpha = if (dark) .12f else .08f)
                        else colors.primary.copy(alpha = .065f),
                        shape
                    )
                    .border(0.75.dp, stripBorder, shape)
            )
            .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 独立可互动的「火花」徽章：
            // - 未签到时：点火花直接点燃今日签到（直觉操作！）
            // - 已签到时：点火花播放火星飞溅与火焰抖动小彩蛋（不再误跳走）
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .graphicsLayer { clip = false }
                    .semantics {
                        contentDescription = if (logged) "今日火花已点燃，点击拨动火花" else "点击点燃今日签到火花"
                    }
                    .clickable(
                        interactionSource = flameInteraction,
                        indication = null,
                        role = Role.Button
                    ) {
                        if (!logged) {
                            val h = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                HapticFeedbackConstants.CONFIRM
                            } else {
                                HapticFeedbackConstants.LONG_PRESS
                            }
                            view.performHapticFeedback(h)
                            onCheckIn()
                        } else {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            pokeNonce++
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                // 火星粒子 & 柔和光晕层（未签到改用贴合圆角方形的柔光底晕，不再画突兀的细圆圈）
                if (sparkProgress.value > 0.005f || livingGlowAlpha > 0.01f || unlitAuraAlpha > 0.01f) {
                    Canvas(Modifier.size(52.dp)) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val sp = sparkProgress.value

                        // 已点亮时的柔和暖光晕
                        if (livingGlowAlpha > 0.01f) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(litAmber.copy(alpha = livingGlowAlpha), Color.Transparent),
                                    center = Offset(cx, cy),
                                    radius = 24.dp.toPx()
                                ),
                                radius = 24.dp.toPx(),
                                center = Offset(cx, cy)
                            )
                        }

                        // 未签到时贴合 11dp 圆角方徽标的柔光呼吸晕，与徽标几何完全一致
                        if (unlitAuraAlpha > 0.01f) {
                            val pad = (1.5f + 2.2f * breath).dp.toPx()
                            val tileSize = 34.dp.toPx() + pad * 2f
                            val corner = 11.dp.toPx() + pad * 0.6f
                            drawRoundRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        colors.primary.copy(alpha = unlitAuraAlpha),
                                        colors.primary.copy(alpha = 0f)
                                    ),
                                    center = Offset(cx, cy),
                                    radius = tileSize * 0.68f
                                ),
                                topLeft = Offset(cx - tileSize / 2f, cy - tileSize / 2f),
                                size = Size(tileSize, tileSize),
                                cornerRadius = CornerRadius(corner, corner)
                            )
                        }

                        // 点燃 / 轻戳瞬间：扩散暖金冲击波 + 8 颗飞溅火星
                        if (sp > 0.005f && sp < 0.995f) {
                            val ringAlpha = (1f - sp) * (1f - sp) * 0.65f
                            drawCircle(
                                color = litAmber.copy(alpha = ringAlpha),
                                radius = 16.dp.toPx() + 14.dp.toPx() * sp,
                                center = Offset(cx, cy),
                                style = Stroke(width = (2.2f - 1.4f * sp).dp.toPx())
                            )
                            val sparkCount = 8
                            for (i in 0 until sparkCount) {
                                val angle = (2.0 * PI * i / sparkCount) - PI / 2.0 + (if (i % 2 == 0) 0.12 else -0.10)
                                val dist = 12.dp.toPx() + (13.dp.toPx() + (i % 3) * 3.dp.toPx()) * sp
                                // 轻微向上飘浮感（火星往上窜）
                                val lift = -3.dp.toPx() * sp * sp
                                val sx = cx + cos(angle).toFloat() * dist
                                val sy = cy + sin(angle).toFloat() * dist + lift
                                val alpha = (1f - sp * sp).coerceIn(0f, 1f)
                                val r = (2.6f - 1.5f * sp).coerceAtLeast(0.8f).dp.toPx()
                                val emberColor = if (i % 2 == 0) litAmber else litEmber
                                drawCircle(
                                    color = emberColor.copy(alpha = alpha),
                                    radius = r,
                                    center = Offset(sx, sy)
                                )
                            }
                        }
                    }
                }

                // 火焰徽标本体（未签到自带轻柔微浮摇曳与周期性斜向扫光，待点亮质感更精致）
                val badgeTop = if (logged) flameBg else colors.primaryContainer.copy(alpha = if (dark) 0.92f else 1f)
                val badgeBot = if (logged) litEmber.copy(alpha = if (dark) 0.14f else 0.08f) else colors.primary.copy(alpha = if (dark) 0.20f else 0.14f)
                Box(
                    Modifier
                        .size(34.dp)
                        .graphicsLayer {
                            val s = flameScale.value * flamePressScale * livingScale
                            scaleX = s
                            scaleY = s
                            translationY = unlitFloatDp.dp.toPx()
                            rotationZ = flameTilt.value + unlitTilt
                        }
                        .clip(RoundedCornerShape(11.dp))
                        .then(
                            if (open) Modifier
                            else Modifier
                                .background(Brush.verticalGradient(listOf(badgeTop, badgeBot)))
                                .border(
                                    width = if (logged) 0.9.dp else 0.8.dp,
                                    color = flameColor.copy(alpha = if (logged) 0.35f else (0.20f + 0.14f * breath)),
                                    shape = RoundedCornerShape(11.dp)
                                )
                        )
                        .drawWithContent {
                            drawContent()
                            if (unlitSheen in 0.01f..0.99f) {
                                val band = size.width * 0.55f
                                val sx = -band + (size.width + band * 2f) * unlitSheen
                                val alpha = sin(unlitSheen * PI).toFloat().coerceIn(0f, 1f) * (if (dark) 0.24f else 0.45f)
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(Color.Transparent, Color.White.copy(alpha = alpha), Color.Transparent),
                                        start = Offset(sx, 0f),
                                        end = Offset(sx + band, size.height)
                                    )
                                )
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    EaseIcon(
                        EaseIcons.LocalFireDepartment,
                        null,
                        Modifier.size(20.dp),
                        tint = flameColor
                    )
                }

                // 签到瞬间向上漂浮的「+1」暖金提示
                if (plusOneProgress.value > 0.01f && plusOneProgress.value < 0.99f) {
                    val pp = plusOneProgress.value
                    val fade = when {
                        pp < 0.22f -> pp / 0.22f
                        pp > 0.65f -> (1f - pp) / 0.35f
                        else -> 1f
                    }.coerceIn(0f, 1f)
                    EaseText(
                        text = "+1",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = litEmber,
                        modifier = Modifier.graphicsLayer {
                            alpha = fade
                            translationY = (-14.dp - 18.dp * pp).toPx()
                            val sc = 0.85f + 0.25f * fade
                            scaleX = sc
                            scaleY = sc
                        }
                    )
                }
            }

            // 连续签到天数入口：点这里查看勋章与打卡记录
            Row(
                Modifier
                    .weight(1f, fill = false)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onOpen)
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedContent(
                    targetState = streak,
                    transitionSpec = {
                        (slideInVertically(tween(240, easing = FastOutSlowInEasing)) { -it / 2 } + fadeIn(tween(180)))
                            .togetherWith(slideOutVertically(tween(180)) { it / 2 } + fadeOut(tween(140)))
                    },
                    label = "profileStreakText"
                ) { days ->
                    EaseText(
                        stringResource(R.string.member_points_streak, days),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (logged) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
                EaseIcon(
                    EaseIcons.ChevronRight,
                    null,
                    Modifier.size(14.dp),
                    tint = colors.onSurfaceVariant.copy(alpha = 0.55f)
                )
            }
            pointsEntry()
        }

        CheckInButton(
            stringResource(if (logged) R.string.profile_checkin_done else R.string.profile_checkin_action),
            checked = logged,
            onClick = onCheckIn,
            enabled = !logged,
            onCheckedClick = onOpen
        )
    }
}

@Composable
internal fun ProfilePointsButton(label: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 560f),
        label = "pointsBtnScale"
    )
    Row(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(colors.primary.copy(alpha = 0.09f))
            .border(0.75.dp, colors.primary.copy(alpha = 0.20f), CircleShape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        EaseIcon(EaseIcons.Points, null, Modifier.size(13.dp), tint = colors.primary)
        EaseText(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.primary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}
