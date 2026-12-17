package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.camera.core.ImageCapture
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.icons.EaseGlyph
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.theme.LocalDarkTheme
import kotlin.math.roundToInt

internal val CaptureInk = Color(0xFF2B2420)
internal val CameraStudioBlack = Color(0xFF14161A)

internal data class CameraCaptureState(
    val mode: String = "食物", val permission: Boolean = true, val ready: Boolean = false,
    val capturing: Boolean = false, val error: String? = null,
    val flash: Int = ImageCapture.FLASH_MODE_OFF, val hasFlash: Boolean = false,
    val canSwitch: Boolean = false, val zoomRatio: Float = 1f, val minZoom: Float = 1f, val maxZoom: Float = 1f,
)

/**
 * 温润留白极简拍照页（自适应深浅主题，呼应 Ease 温柔纸感语言）：
 * - 顶部居中轻盈胶囊切换，无多余按钮干扰；
 * - 中部大圆角（38dp）柔润取景画框 + 半透明柔和虚线框，闪光灯与变焦低调浮在画面角落；
 * - 底部舒展三键：左纯白轻影圆键（×）｜中「柔润虚线环 + 主题墨韵圆心」快门｜右纯白轻影圆键（相册）。
 */
@Composable
internal fun CameraCaptureLayout(
    state: CameraCaptureState,
    onClose: () -> Unit, onFlash: () -> Unit, onGallery: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onFlip: () -> Unit,
    onZoom: (Float) -> Unit, onCapture: () -> Unit, onRetry: () -> Unit,
    onModeChange: ((String) -> Unit)? = null,
    contentInsets: PaddingValues? = null,
    preview: @Composable BoxScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val haptic = LocalHapticFeedback.current

    val accent = colors.primary
    val canvasBg = if (dark) Color(0xFF14161A) else Color(0xFFF7F6F2)
    val trackBg = if (dark) Color(0xFF22262E) else Color(0xFFEBEAE4)
    val pillActiveBg = if (dark) Color(0xFF323742) else Color.White
    val sideBtnBg = if (dark) Color(0xFF22262E) else Color.White
    val sideBtnInk = if (dark) Color(0xFFF2F4F8) else Color(0xFF1F2328)
    val mutedInk = if (dark) Color(0xFF9AA3B0) else Color(0xFF8B8A84)
    // 视觉上只要有权限且无异常即保持满态，避免刚打开拍照页时快门从暗闪到亮；
    // 点击时若硬件流尚在首帧唤醒中，由 InAppCameraScreen 自动排队出片。
    val canInteract = state.permission && state.error == null && !state.capturing

    val shutterFlash = remember { Animatable(0f) }
    LaunchedEffect(state.capturing) {
        if (state.capturing) {
            shutterFlash.snapTo(0.38f)
            shutterFlash.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(canvasBg)
            .then(if (contentInsets != null) Modifier.padding(contentInsets) else Modifier.safeDrawingPadding())
    ) {
        val compact = maxHeight < 610.dp

        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. 顶部纯居中柔和胶囊（紧凑精致，给取景画面留出更大视野）
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(if (compact) 46.dp else 54.dp),
                contentAlignment = Alignment.Center
            ) {
                if (onModeChange == null) {
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(trackBg)
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                    ) {
                        Text(
                            state.mode,
                            color = sideBtnInk,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp
                        )
                    }
                } else {
                    Row(
                        Modifier
                            .clip(CircleShape)
                            .background(trackBg)
                            .padding(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        listOf("食物", "日常").forEach { option ->
                            val active = state.mode == option
                            val fill by animateColorAsState(
                                targetValue = if (active) pillActiveBg else Color.Transparent,
                                animationSpec = tween(180),
                                label = "warmModeFill"
                            )
                            val ink by animateColorAsState(
                                targetValue = if (active) sideBtnInk else mutedInk,
                                animationSpec = tween(180),
                                label = "warmModeInk"
                            )
                            Box(
                                Modifier
                                    .then(
                                        if (active && !dark) Modifier.shadow(2.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.08f), spotColor = Color.Black.copy(alpha = 0.08f))
                                        else Modifier
                                    )
                                    .clip(CircleShape)
                                    .background(fill)
                                    .clickable(enabled = !state.capturing, role = Role.Tab) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onModeChange(option)
                                    }
                                    .padding(horizontal = 22.dp, vertical = 8.dp)
                                    .semantics { selected = active },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    option,
                                    color = ink,
                                    fontSize = 14.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // 2. 宽大柔润圆角取景画框：底板采用深灰哑光，相机首帧曝光稳定后再由遮罩 220ms 柔和淡出，零白闪/黑闪
            val frameShape = RoundedCornerShape(34.dp)
            val veilAlpha by animateFloatAsState(
                targetValue = if (state.ready && state.permission && state.error == null) 0f else 1f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                label = "cameraVeilAlpha"
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 2.dp)
                    .shadow(
                        elevation = if (dark) 0.dp else 10.dp,
                        shape = frameShape,
                        ambientColor = Color.Black.copy(alpha = 0.08f),
                        spotColor = Color.Black.copy(alpha = 0.08f)
                    )
                    .clip(frameShape)
                    .background(CameraStudioBlack)
                    .semantics { contentDescription = "相机取景画面"; stateDescription = "${state.mode}拍摄" }
            ) {
                preview()

                // 首帧稳定前盖住未初始化的 TextureView，稳定后丝滑淡出，杜绝亮白/纯黑闪屏
                if (veilAlpha > 0.005f) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(CameraStudioBlack.copy(alpha = veilAlpha))
                    )
                }

                // 柔和白色圆角虚线框（与实时画面同步保持稳态，不闪现）
                if (state.permission && state.error == null) {
                    PlayfulCameraGuide(
                        mode = state.mode,
                        accent = accent,
                        secondary = colors.tertiary,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // 闪光灯低调轻浮在取景框右上角，平滑渐现不突兀
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.hasFlash && state.permission && state.ready && state.error == null,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(120)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                ) {
                    val flashIcon = when (state.flash) {
                        ImageCapture.FLASH_MODE_ON -> EaseIcons.FlashOn
                        ImageCapture.FLASH_MODE_AUTO -> EaseIcons.FlashAuto
                        else -> EaseIcons.FlashOff
                    }
                    val flashLit = state.flash != ImageCapture.FLASH_MODE_OFF
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (flashLit) Color(0xFFFFD166).copy(alpha = 0.88f) else Color.Black.copy(alpha = 0.30f))
                            .clickable(enabled = !state.capturing, role = Role.Button) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onFlash()
                            }
                            .semantics { contentDescription = "切换闪光灯" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            flashIcon,
                            null,
                            Modifier.size(17.dp),
                            tint = if (flashLit) Color(0xFF231F18) else Color.White.copy(alpha = 0.90f)
                        )
                    }
                }

                // 底部轻透变焦胶囊平滑渐现
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.permission && state.ready && state.error == null,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(120)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp)
                ) {
                    WarmZoomRail(
                        state = state,
                        onZoom = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onZoom(it)
                        }
                    )
                }

                // 快门白闪
                if (shutterFlash.value > 0.01f) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color.White.copy(alpha = shutterFlash.value))
                    )
                }

                // 无权限或异常提示（暗色柔雾底板保证高对比度）
                if (!state.permission || state.error != null) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color(0xFF1A1C20).copy(alpha = 0.84f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(EaseIcons.PhotoCamera, null, Modifier.size(30.dp), tint = Color.White.copy(alpha = 0.78f))
                            Text(
                                if (!state.permission) "需要相机权限来拍照" else state.error.orEmpty(),
                                color = Color.White.copy(alpha = 0.92f),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Button(
                                onClick = onRetry,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1E2228)),
                                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 9.dp)
                            ) {
                                Text(if (!state.permission) "允许使用相机" else "再试一次", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // 3. 底部舒展三键：左纯白圆键（×）｜中柔润虚线圆点快门｜右纯白圆键（相册）
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(if (compact) 96.dp else 108.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                SoftCircleSideButton(
                    icon = EaseIcons.Close,
                    description = "关闭拍照",
                    enabled = !state.capturing,
                    dark = dark,
                    fill = sideBtnBg,
                    tint = sideBtnInk,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClose()
                    }
                )

                WarmDashedShutterButton(
                    enabled = canInteract,
                    capturing = state.capturing,
                    dark = dark,
                    accent = accent,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onCapture()
                    }
                )

                SoftCircleSideButton(
                    icon = EaseIcons.Image,
                    description = "从相册选择",
                    enabled = !state.capturing,
                    dark = dark,
                    fill = sideBtnBg,
                    tint = sideBtnInk,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onGallery()
                    }
                )
            }
        }
    }
}

/**
 * 温润柔弧虚线环 + 主题墨韵触感圆心快门：
 * - 外圈采用 10 段饱满圆头短虚线（松弛温润，不生硬、不细碎），颜色融入极淡主题色暖灰；
 * - 中心圆点采用低饱和主题墨色（深浅主题自适应）配极细内环柔光，比纯灰更有温度与品牌辨识度；
 * - 按下时圆心柔软回弹并透出主题色微亮，外圈轻旋 18°，手感轻盈治愈。
 */
@Composable
private fun WarmDashedShutterButton(
    enabled: Boolean,
    capturing: Boolean,
    dark: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var spin by remember { mutableFloatStateOf(0f) }

    val animatedSpin by animateFloatAsState(
        targetValue = spin,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 300f),
        label = "warmShutterSpin"
    )
    val coreScale by animateFloatAsState(
        targetValue = when {
            pressed && enabled -> 0.87f
            capturing -> 0.89f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.54f, stiffness = 520f),
        label = "warmShutterCore"
    )
    val ringScale by animateFloatAsState(
        targetValue = if (pressed && enabled) 1.04f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 460f),
        label = "warmShutterRing"
    )

    val dashColor = if (dark) {
        lerp(Color(0xFF7B828E), accent, 0.28f).copy(alpha = if (enabled) 0.72f else 0.30f)
    } else {
        lerp(Color(0xFFC5C3BC), accent, 0.24f).copy(alpha = if (enabled) 0.92f else 0.45f)
    }

    val coreBase = if (dark) {
        lerp(Color(0xFFEBECEF), accent, 0.16f)
    } else {
        lerp(Color(0xFF474A4E), accent, 0.26f)
    }
    val corePressed = if (dark) lerp(Color.White, accent, 0.32f) else lerp(Color(0xFF3A3E44), accent, 0.46f)
    val coreFill by animateColorAsState(
        targetValue = when {
            !enabled -> coreBase.copy(alpha = 0.38f)
            pressed || capturing -> corePressed
            else -> coreBase
        },
        animationSpec = tween(160),
        label = "warmShutterColor"
    )

    Box(
        Modifier
            .size(84.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    spin += 18f
                    onClick()
                }
            )
            .semantics {
                contentDescription = "拍照"
                stateDescription = if (capturing) "拍摄中" else if (enabled) "可拍摄" else "相机准备中"
            },
        contentAlignment = Alignment.Center
    ) {
        // 外圈：10 段饱满柔和圆头虚线环（参考温润节奏，但更舒展克制）
        Canvas(
            Modifier
                .size(78.dp)
                .graphicsLayer {
                    scaleX = ringScale
                    scaleY = ringScale
                    rotationZ = animatedSpin
                }
        ) {
            val strokeW = 3.4.dp.toPx()
            val inset = strokeW
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val count = 10
            val stepDeg = 360f / count
            val sweepDeg = stepDeg * 0.46f
            val stroke = Stroke(width = strokeW, cap = StrokeCap.Round)

            for (i in 0 until count) {
                val startDeg = i * stepDeg - 90f - sweepDeg / 2f
                drawArc(
                    color = dashColor,
                    startAngle = startDeg,
                    sweepAngle = sweepDeg,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = stroke
                )
            }
        }

        // 中心：温润质感圆点（轻微顶光渐变 + 极细柔和内描边）
        Box(
            Modifier
                .size(54.dp)
                .graphicsLayer {
                    scaleX = coreScale
                    scaleY = coreScale
                }
                .shadow(
                    elevation = if (dark || !enabled) 0.dp else 4.dp,
                    shape = CircleShape,
                    ambientColor = coreFill.copy(alpha = 0.25f),
                    spotColor = coreFill.copy(alpha = 0.25f)
                )
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            lerp(coreFill, Color.White, if (dark) 0.08f else 0.14f),
                            coreFill
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = if (dark) 0.22f else 0.26f),
                    shape = CircleShape
                )
        )
    }
}

@Composable
private fun SoftCircleSideButton(
    icon: EaseGlyph,
    description: String,
    enabled: Boolean,
    dark: Boolean,
    fill: Color,
    tint: Color,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.60f, stiffness = 560f),
        label = "softSideScale"
    )
    Box(
        Modifier
            .size(54.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(
                elevation = if (dark) 0.dp else 6.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.07f),
                spotColor = Color.Black.copy(alpha = 0.07f)
            )
            .clip(CircleShape)
            .background(fill)
            .then(
                if (dark) Modifier.border(0.8.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                else Modifier
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = tint.copy(alpha = if (enabled) 0.92f else 0.35f), modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun WarmZoomRail(
    state: CameraCaptureState,
    onZoom: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val choices = remember(state.minZoom, state.maxZoom) {
        buildList {
            if (state.minZoom < .95f) add(maxOf(.5f, state.minZoom))
            if (state.minZoom <= 1f && state.maxZoom >= 1f) add(1f)
            if (state.maxZoom >= 2f) add(2f)
            if (isEmpty()) add(state.minZoom)
        }.distinct()
    }
    if (choices.size <= 1) return
    val active = choices.minBy { kotlin.math.abs(it - state.zoomRatio) }
    Row(
        modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.34f))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        choices.forEach { zoom ->
            val selected = zoom == active
            val value = if (selected) state.zoomRatio else zoom
            val label = if (kotlin.math.abs(value - value.roundToInt()) < .05f) "${value.roundToInt()}×"
            else "${(value * 10).roundToInt() / 10f}×"
            Box(
                Modifier
                    .size(36.dp, 26.dp)
                    .clip(CircleShape)
                    .background(if (selected) Color.White.copy(alpha = 0.92f) else Color.Transparent)
                    .clickable(enabled = !state.capturing, role = Role.Button, onClick = { onZoom(zoom) })
                    .semantics { contentDescription = "切换至${zoom}倍"; this.selected = selected },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    color = if (selected) Color(0xFF1F2328) else Color.White.copy(alpha = 0.88f),
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}
