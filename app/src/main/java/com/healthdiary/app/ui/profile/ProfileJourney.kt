package com.healthdiary.app.ui.profile

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.navigation.NavController
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.EaseBackground
import com.healthdiary.app.ui.components.EaseHomeBrand
import com.healthdiary.app.ui.components.EaseIcon
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.WheelNumberPicker
import com.healthdiary.app.ui.components.rememberMotionEnabled
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.icons.EaseGlyph
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.LocalMemberSkin
import com.healthdiary.app.ui.theme.MemberSkin
import com.healthdiary.app.util.ActivityLevel
import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.Format
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val questions = listOf(
    "欢迎来到 Ease",
    "你的性别是？",
    "今年几岁了？",
    "你有多高？",
    "现在体重多少？",
    "想保持还是改变？",
    "平时活动多吗？",
    "每日热量缺口",
    "每天想运动多少？",
    "你的专属健康档案"
)

private val questionHints = listOf(
    "",
    "用于更准确地估算基础代谢与相关记录",
    "基础代谢会随着年龄柔和变化",
    "左右滑动刻度尺即可精确调节",
    "记录当下起点，之后随时可以更新",
    "定个舒服的长期方向，也可以保持现状",
    "结合日常作息估算每日总消耗",
    "温和稳定的节奏最容易长期坚持",
    "只统计专项运动消耗，单位为千卡",
    ""
)

@DrawableRes
private fun onboardingArt(index: Int, skin: MemberSkin): Int = when (skin) {
    MemberSkin.XIAOYI -> when (index) {
        0 -> R.drawable.diary_write
        1 -> R.drawable.face_ease_wave
        2 -> R.drawable.diary_denim
        3 -> R.drawable.diary_summer
        4 -> R.drawable.diary_scale
        5, 9 -> R.drawable.diary_done
        6 -> R.drawable.diary_yoga
        7 -> R.drawable.diary_meal
        8 -> R.drawable.diary_run
        else -> R.drawable.diary_listen
    }
}

private fun onboardingName(skin: MemberSkin): String = when (skin) {
    MemberSkin.XIAOYI -> "小易"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProfileJourney(
    container: AppContainer,
    vm: ProfileViewModel,
    nav: NavController,
    nickname: String,
    colorId: String,
    activityGoal: Int
) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    var gender by rememberSaveable { mutableStateOf("") }
    var age by rememberSaveable { mutableIntStateOf(25) }
    var height by rememberSaveable { mutableFloatStateOf(170f) }
    var weight by rememberSaveable { mutableFloatStateOf(65f) }
    var resetRuler by remember { mutableIntStateOf(0) }
    var target by rememberSaveable { mutableStateOf<Float?>(null) }
    var activity by rememberSaveable { mutableIntStateOf(ActivityLevel.LIGHT) }
    var deficit by rememberSaveable { mutableIntStateOf(0) }
    var workout by rememberSaveable { mutableIntStateOf(activityGoal) }
    var ready by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val skin = LocalMemberSkin.current ?: MemberSkin.XIAOYI
    val companionName = onboardingName(skin)
    val english = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language == "en"
    val name = nickname.ifBlank { if (english) "Max" else "小满" }
    val motion = rememberMotionEnabled()

    LaunchedEffect(Unit) {
        if (ready) return@LaunchedEffect
        val p = container.repository.profileDao.get()
        val m = container.repository.currentMetrics.first()
        height = m.heightCm.takeIf { it > 0 } ?: p?.heightCm?.takeIf { it > 0 } ?: height
        weight = m.weightKg.takeIf { it > 0 } ?: p?.weightKg?.takeIf { it > 0 } ?: weight
        if (p != null && p.age > 0) {
            age = p.age
            gender = p.gender
            target = p.targetWeightKg.takeIf { it > 0 }
            activity = p.activityLevel
            deficit = p.dailyDeficit
        }
        ready = true
    }

    fun back() {
        if (saving) return
        if (page == 0) nav.popBackStack() else page--
    }
    BackHandler { back() }

    fun advance() {
        if (page < questions.lastIndex) {
            page++
            return
        }
        if (saving) return
        saving = true
        scope.launch {
            try {
                if (nickname.isBlank()) vm.saveNickname(name, colorId)
                if (workout != activityGoal) vm.saveActivityKcalGoal(workout)
                vm.save(age, gender, target ?: weight, activity, deficit, height, weight) { ok ->
                    saving = false
                    if (ok) nav.popBackStack() else EaseToast.showError("档案未保存 请重试")
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                saving = false
                EaseToast.showError("档案未保存 请重试")
            }
        }
    }

    Box(Modifier.fillMaxSize().background(colors.background)) {
        EaseBackground()
        // Soft ambient top glow behind onboarding content
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.primary.copy(alpha = if (dark) .13f else .09f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * .82f, size.height * .16f),
                    radius = size.width * .72f
                ),
                radius = size.width * .72f,
                center = Offset(size.width * .82f, size.height * .16f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.secondary.copy(alpha = if (dark) .10f else .07f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * .18f, size.height * .78f),
                    radius = size.width * .62f
                ),
                radius = size.width * .62f,
                center = Offset(size.width * .18f, size.height * .78f)
            )
        }

        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (page > 0) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(colors.surface.copy(alpha = if (dark) .85f else .92f))
                            .border(0.75.dp, colors.outlineVariant.copy(alpha = .6f), CircleShape)
                            .clickable(onClick = ::back),
                        contentAlignment = Alignment.Center
                    ) {
                        EaseIcon(EaseIcons.ChevronLeft, "上一步", Modifier.size(19.dp), tint = colors.onSurface)
                    }
                    val fraction by animateFloatAsState(
                        targetValue = page.toFloat() / questions.lastIndex,
                        animationSpec = tween(if (motion) 320 else 0, easing = FastOutSlowInEasing),
                        label = "profileProgress"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 14.dp)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(colors.onSurface.copy(alpha = if (dark) 0.14f else 0.08f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fraction.coerceIn(0.06f, 1f))
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(listOf(colors.primary, lerp(colors.primary, colors.secondary, .45f)))
                                )
                        )
                    }
                    Text(
                        "$page / ${questions.lastIndex}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.width(12.dp))
                } else {
                    EaseHomeBrand(compact = true)
                    Spacer(Modifier.weight(1f))
                }
                Box(
                    Modifier
                        .heightIn(min = 40.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !saving, role = Role.Button) { nav.popBackStack() }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "暂时跳过",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            // Main step content with direction-aware animated transition
            Box(Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                    targetState = page,
                    transitionSpec = {
                        if (!motion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            val forward = targetState > initialState
                            (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { if (forward) it / 5 else -it / 5 } +
                                fadeIn(tween(200))) togetherWith
                                (slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { if (forward) -it / 6 else it / 6 } +
                                    fadeOut(tween(150)))
                        }
                    },
                    label = "onboardingStep"
                ) { index ->
                    val scroll = key(index) { rememberScrollState() }
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(scroll)
                            .padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (index == 0) {
                            WelcomeStep(companionName = companionName, skin = skin, dark = dark)
                        } else if (index == questions.lastIndex) {
                            SummaryStep(
                                skin = skin,
                                dark = dark,
                                english = english,
                                name = name,
                                gender = gender,
                                age = age,
                                height = height,
                                weight = weight,
                                target = target,
                                activity = activity,
                                deficit = deficit
                            )
                        } else {
                            // Step header: section badge + question + gentle hint + companion art
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 18.dp),
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(
                                    Modifier.weight(1f).padding(bottom = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val section = when (index) {
                                        1, 2 -> "认识你"
                                        3, 4, 5 -> "身体数据"
                                        else -> "日常目标"
                                    }
                                    Box(
                                        Modifier
                                            .clip(CircleShape)
                                            .background(colors.primaryContainer.copy(alpha = if (dark) .75f else .85f))
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            section,
                                            color = colors.onPrimaryContainer,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Text(
                                        questions[index],
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface
                                    )
                                    val hint = questionHints[index]
                                    if (hint.isNotBlank()) {
                                        Text(
                                            hint,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                }
                                Box(
                                    Modifier.size(if (index == 1) 124.dp else 112.dp),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Box(
                                        Modifier
                                            .size(if (index == 1) 96.dp else 88.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.radialGradient(
                                                    listOf(
                                                        colors.primary.copy(alpha = if (dark) .22f else .12f),
                                                        Color.Transparent
                                                    )
                                                )
                                            )
                                    )
                                    Image(
                                        painter = painterResource(onboardingArt(index, skin)),
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize(),
                                        alignment = Alignment.BottomCenter,
                                        contentScale = ContentScale.Fit
                                    )
                                }
                            }

                            // Clean surface container for the step's interactive control
                            val cardShape = RoundedCornerShape(24.dp)
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(cardShape)
                                    .background(colors.surface)
                                    .border(1.dp, colors.outlineVariant.copy(alpha = if (dark) .55f else .75f), cardShape)
                                    .padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                when (index) {
                                    1 -> {
                                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            GenderSelectCard("女", "可记录生理期，按女性公式估算基础代谢", gender == "女", Modifier.fillMaxWidth()) {
                                                gender = "女"
                                            }
                                            GenderSelectCard("男", "按男性公式估算基础代谢与能量目标", gender == "男", Modifier.fillMaxWidth()) {
                                                gender = "男"
                                            }
                                        }
                                    }

                                    2 -> {
                                        WheelNumberPicker(
                                            value = age,
                                            onValueChange = { age = it },
                                            range = 1..maxOf(120, age),
                                            accent = colors.primary,
                                            modifier = Modifier.fillMaxWidth(),
                                            visibleCount = 5,
                                            itemHeight = 44.dp,
                                            suffix = "岁",
                                            editable = false,
                                            hapticTicks = true
                                        )
                                    }

                                    3, 4, 5 -> {
                                        val value = when (index) {
                                            3 -> height
                                            4 -> weight
                                            else -> target ?: weight
                                        }
                                        Row(verticalAlignment = Alignment.Bottom) {
                                            Text(
                                                Format.num(value, 1),
                                                style = MaterialTheme.typography.displayMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.primary
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                if (index == 3) "cm" else "kg",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = colors.onSurfaceVariant,
                                                modifier = Modifier.padding(bottom = 7.dp)
                                            )
                                        }
                                        if (index == 5) {
                                            val diff = value - weight
                                            val deltaLabel = when {
                                                abs(diff) < 0.05f -> "保持当前体重"
                                                diff < 0f -> "较当前轻 ${Format.num(-diff, 1)} kg"
                                                else -> "较当前重 ${Format.num(diff, 1)} kg"
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            Box(
                                                Modifier
                                                    .clip(CircleShape)
                                                    .background(colors.primaryContainer.copy(alpha = if (dark) .65f else .75f))
                                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    deltaLabel,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = colors.onPrimaryContainer,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(14.dp))
                                        key(resetRuler) {
                                            ProfileMetricRuler(value, index == 3, 1f) {
                                                when (index) {
                                                    3 -> height = it
                                                    4 -> weight = it
                                                    else -> target = it
                                                }
                                            }
                                        }
                                        if (index == 5 && target != null && abs((target ?: weight) - weight) >= 0.05f) {
                                            Spacer(Modifier.height(10.dp))
                                            TextButton(onClick = { target = null; resetRuler++ }) {
                                                Text("改回保持当前体重 (${Format.num(weight, 1)} kg)")
                                            }
                                        }
                                    }

                                    6 -> {
                                        Column(
                                            Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            (1..5).forEach { level ->
                                                ActivityLevelRow(
                                                    label = ActivityLevel.label(level),
                                                    subtitle = ActivityLevel.desc(level),
                                                    selected = activity == level,
                                                    onClick = { activity = level }
                                                )
                                            }
                                        }
                                    }

                                    7 -> {
                                        val options = (listOf(0, 300, 400, 500, 600, 800) + deficit).distinct().sorted()
                                        Column(
                                            Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            options.chunked(2).forEach { levels ->
                                                Row(
                                                    Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    levels.forEach { kcal ->
                                                        val hint = when (kcal) {
                                                            0 -> "自在保持"
                                                            300 -> "温和轻减"
                                                            400 -> "舒缓减脂"
                                                            500 -> "均衡推荐"
                                                            600 -> "进阶节奏"
                                                            800 -> "较强控制"
                                                            else -> "自定义"
                                                        }
                                                        JourneyChoice(
                                                            label = if (kcal == 0) "不设缺口" else "$kcal kcal",
                                                            subtitle = hint,
                                                            selected = deficit == kcal,
                                                            modifier = Modifier.weight(1f)
                                                        ) { deficit = kcal }
                                                    }
                                                    if (levels.size == 1) Spacer(Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }

                                    8 -> {
                                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Row(verticalAlignment = Alignment.Bottom) {
                                                Text(
                                                    if (workout == 0) "暂不设目标" else "$workout",
                                                    style = MaterialTheme.typography.displaySmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.primary
                                                )
                                                if (workout > 0) {
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        "kcal",
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = colors.onSurfaceVariant,
                                                        modifier = Modifier.padding(bottom = 5.dp)
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.height(8.dp))
                                            Slider(
                                                value = workout.toFloat(),
                                                onValueChange = { workout = (it / 10).roundToInt() * 10 },
                                                valueRange = 0f..maxOf(1000, activityGoal).toFloat(),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                listOf(0, 150, 300, 450).forEach { kcal ->
                                                    JourneyChoice(
                                                        label = if (kcal == 0) "不设" else "$kcal",
                                                        subtitle = null,
                                                        selected = workout == kcal,
                                                        modifier = Modifier.weight(1f)
                                                    ) { workout = kcal }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            val enabled = ready && !saving && (page != 1 || gender.isNotBlank())
            val ctaLabel = when (page) {
                0 -> "开始建立档案"
                questions.lastIndex -> "开启我的 Ease"
                else -> "继续"
            }
            Button(
                onClick = ::advance,
                enabled = enabled,
                shape = CircleShape,
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                contentPadding = PaddingValues(horizontal = 24.dp)
            ) {
                Text(ctaLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (!saving) {
                    Spacer(Modifier.width(8.dp))
                    EaseIcon(
                        if (page == questions.lastIndex) EaseIcons.Check else EaseIcons.ArrowForward,
                        "下一步",
                        Modifier.size(19.dp),
                        tint = colors.onPrimary
                    )
                }
            }
            if (page == 0) {
                TextButton(onClick = { nav.navigate(Routes.LEGAL) }) {
                    Text(
                        "隐私政策与使用条款",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant
                    )
                }
            } else {
                Spacer(Modifier.height(14.dp))
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WelcomeStep(companionName: String, skin: MemberSkin, dark: Boolean) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(colors.primaryContainer.copy(alpha = if (dark) .75f else .85f))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    "Ease · 日常健康陪伴",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onPrimaryContainer
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "你好呀，",
                fontSize = 32.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface
            )
            Text(
                "我是$companionName",
                fontSize = 38.sp,
                lineHeight = 46.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colors.primary
            )
            Text(
                "花 1 分钟认识你，一起定个轻松好坚持的小目标。",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(20.dp))

        // Clean floating hero artwork with soft shadow and luminous stage
        Box(
            Modifier
                .fillMaxWidth()
                .height(232.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.matchParentSize()) {
                val haloR = size.minDimension * .46f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.primary.copy(alpha = if (dark) .22f else .13f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * .5f, size.height * .48f),
                        radius = haloR
                    ),
                    radius = haloR,
                    center = Offset(size.width * .5f, size.height * .48f)
                )
                // Soft elliptical ground shadow
                drawOval(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            colors.primary.copy(alpha = if (dark) .22f else .14f),
                            Color.Transparent
                        )
                    ),
                    topLeft = Offset(size.width * .18f, size.height * .88f),
                    size = Size(size.width * .64f, 14.dp.toPx())
                )
            }
            Image(
                painter = painterResource(onboardingArt(0, skin)),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxWidth(.82f)
                    .fillMaxHeight(.94f)
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp),
                alignment = Alignment.BottomCenter,
                contentScale = ContentScale.Fit
            )
        }

        Spacer(Modifier.height(16.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            WelcomePill(EaseIcons.Lock, "本机隐私优先")
            WelcomePill(EaseIcons.Edit, "随时可修改")
            WelcomePill(EaseIcons.AutoAwesome, "约 1 分钟")
        }
    }
}

@Composable
private fun WelcomePill(icon: EaseGlyph, label: String) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    Row(
        Modifier
            .clip(CircleShape)
            .background(colors.surface.copy(alpha = if (dark) .85f else .92f))
            .border(0.75.dp, colors.outlineVariant.copy(alpha = .65f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        EaseIcon(icon, null, Modifier.size(14.dp), tint = colors.primary)
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun SummaryStep(
    skin: MemberSkin,
    dark: Boolean,
    english: Boolean,
    name: String,
    gender: String,
    age: Int,
    height: Float,
    weight: Float,
    target: Float?,
    activity: Int,
    deficit: Int
) {
    val colors = MaterialTheme.colorScheme
    val bmi = if (height > 0f) weight * 10000f / (height * height) else 0f
    val effectiveTarget = target ?: weight
    val bmr = if (gender.isNotBlank() && height > 0f && weight > 0f && age > 0) {
        Calculations.bmr(weight, height, age, gender)
    } else 0f
    val dailyTargetKcal = if (bmr > 0f) {
        Calculations.dailyTargetKcal(Calculations.tdee(bmr, activity), deficit)
    } else 0f

    val cardShape = RoundedCornerShape(26.dp)
    val peekTop = if (skin == MemberSkin.XIAOYI) 56.dp else 64.dp
    val peekW = if (skin == MemberSkin.XIAOYI) 108.dp else 94.dp
    val peekH = if (skin == MemberSkin.XIAOYI) 80.dp else 82.dp

    Box(Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = peekTop)
                .clip(cardShape)
                .background(colors.surface)
                .border(1.dp, colors.primary.copy(alpha = if (dark) .28f else .18f), cardShape)
                .padding(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    "已为你生成专属健康档案",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    if (english) "Nickname: $name · Edit anytime in Profile"
                    else "昵称 $name · 随时可在个人空间修改",
                    translate = false,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryMetricTile("身高", "${Format.num(height, 1)} cm", Modifier.weight(1f))
                SummaryMetricTile("当前体重", "${Format.num(weight, 1)} kg", Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryMetricTile("目标体重", "${Format.num(effectiveTarget, 1)} kg", Modifier.weight(1f))
                SummaryMetricTile("活动水平", ActivityLevel.label(activity), Modifier.weight(1f))
            }
            BmiSpectrumBlock(bmi = bmi)
            if (dailyTargetKcal > 0f) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    colors.primary.copy(alpha = if (dark) 0.22f else 0.11f),
                                    colors.primaryContainer.copy(alpha = if (dark) 0.35f else 0.55f)
                                )
                            )
                        )
                        .border(0.75.dp, colors.primary.copy(alpha = .22f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "建议每日摄入参考",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        Text(
                            "基础代谢约 ${Format.kcal(bmr)} kcal · 缺口 $deficit kcal",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Text(
                        "${Format.kcal(dailyTargetKcal)} kcal",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.primary
                    )
                }
            }
        }
        Image(
            painter = painterResource(skin.peek),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(peekW, peekH)
                .zIndex(2f),
            alignment = Alignment.BottomCenter,
            contentScale = ContentScale.Fit
        )
    }
}

@Composable
private fun GenderSelectCard(
    label: String,
    subtitle: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val bg by animateColorAsState(
        if (selected) colors.primary.copy(alpha = if (dark) 0.22f else 0.10f)
        else colors.surfaceVariant.copy(alpha = if (dark) 0.55f else 0.45f),
        tween(180),
        label = "genderBg"
    )
    val borderColor by animateColorAsState(
        if (selected) colors.primary else colors.outlineVariant.copy(alpha = 0.45f),
        tween(180),
        label = "genderBorder"
    )
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier
            .clip(shape)
            .background(bg)
            .border(if (selected) 1.5.dp else 0.75.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(if (selected) colors.primary else colors.surface),
            contentAlignment = Alignment.Center
        ) {
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (selected) colors.onPrimary else colors.onSurface
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                if (label == "女") "女生" else "男生",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) colors.primary else colors.onSurface
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
        SelectionDot(selected)
    }
}

@Composable
private fun ActivityLevelRow(
    label: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val bg by animateColorAsState(
        if (selected) colors.primary.copy(alpha = if (dark) 0.22f else 0.10f)
        else colors.surfaceVariant.copy(alpha = if (dark) 0.45f else 0.42f),
        tween(180),
        label = "activityBg"
    )
    val border by animateColorAsState(
        if (selected) colors.primary else Color.Transparent,
        tween(180),
        label = "activityBorder"
    )
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(if (selected) 1.25.dp else 0.dp, border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) colors.primary else colors.onSurface
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
        SelectionDot(selected)
    }
}

@Composable
private fun SelectionDot(selected: Boolean) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (selected) colors.primary else Color.Transparent)
            .border(1.5.dp, if (selected) colors.primary else colors.outline.copy(alpha = .5f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            EaseIcon(EaseIcons.Check, null, Modifier.size(13.dp), tint = colors.onPrimary)
        }
    }
}

@Composable
private fun SummaryMetricTile(label: String, value: String, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceVariant.copy(alpha = if (dark) 0.55f else 0.50f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.onSurface)
    }
}

@Composable
private fun BmiSpectrumBlock(bmi: Float) {
    val colors = MaterialTheme.colorScheme
    val (tag, tagColor, advice) = when {
        bmi < 18.5f -> Triple("偏轻", Color(0xFF42A5F5), "可以适当补充优质蛋白和健康碳水，稳步增肌。")
        bmi < 24.0f -> Triple("理想范围", Color(0xFF2CB685), "你的 BMI 在健康区间，保持均衡饮食和作息就很好。")
        bmi < 28.0f -> Triple("略偏高", Color(0xFFF59E0B), "温柔控制每日热量节奏，配合轻运动就能慢慢看到变化。")
        else -> Triple("建议关注", Color(0xFFE55353), "别着急，从每天记录饮食和饮水开始，一步步稳稳改善。")
    }
    val pointerFraction = ((bmi - 15f) / 18f).coerceIn(0.03f, 0.97f)

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("当前 BMI 指数", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(Format.num(bmi, 1), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.onSurface)
                Text(
                    tag,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = tagColor,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(tagColor.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(18.dp)
        ) {
            val barH = 8.dp.toPx()
            val barTop = (size.height - barH) / 2f
            val r = CornerRadius(barH / 2f, barH / 2f)
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF56B4F9), Color(0xFF34C78A), Color(0xFFF6B73C), Color(0xFFEC5B5B))
                ),
                topLeft = Offset(0f, barTop),
                size = Size(size.width, barH),
                cornerRadius = r
            )
            val px = size.width * pointerFraction
            drawCircle(Color.White, radius = 7.dp.toPx(), center = Offset(px, size.height / 2f))
            drawCircle(tagColor, radius = 4.5.dp.toPx(), center = Offset(px, size.height / 2f))
        }
        Text(advice, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun JourneyChoice(
    label: String,
    selected: Boolean,
    modifier: Modifier,
    subtitle: String? = null,
    choose: () -> Unit
) {
    val c = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val bg by animateColorAsState(
        if (selected) c.primary else c.surfaceVariant.copy(alpha = if (dark) 0.55f else 0.50f),
        tween(180),
        label = "choiceBg"
    )
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .clip(shape)
            .background(bg)
            .border(
                width = if (selected) 0.dp else 0.75.dp,
                color = if (selected) Color.Transparent else c.outlineVariant.copy(alpha = 0.45f),
                shape = shape
            )
            .clickable(onClick = choose)
            .heightIn(min = 54.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            label,
            color = if (selected) c.onPrimary else c.onSurface,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                color = if (selected) c.onPrimary.copy(alpha = 0.85f) else c.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center
            )
        }
    }
}
