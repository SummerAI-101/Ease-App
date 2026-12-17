package com.healthdiary.app.ui

import com.healthdiary.app.ui.navigation.recordReviewRoutes
import com.healthdiary.app.ui.icons.EaseIcons

import android.provider.Settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import com.healthdiary.app.ui.theme.LocalEaseTokens
import androidx.compose.foundation.selection.selectable
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.material3.Scaffold
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import com.healthdiary.app.ui.navigation.exclusiveComposable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.dialog
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.annotation.StringRes
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import com.healthdiary.app.data.entity.WaterLogEntity
import com.healthdiary.app.ui.components.QuickAddPanel
import com.healthdiary.app.ui.diet.DietNavigation
import com.healthdiary.app.ui.navigation.navigateToMainTab
import com.healthdiary.app.ui.navigation.MainTabPage
import com.healthdiary.app.ui.navigation.pageEnter
import com.healthdiary.app.ui.navigation.pageExit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.healthdiary.app.ui.navigation.AddButtonState
import com.healthdiary.app.ui.navigation.HomeFocus
import com.healthdiary.app.ui.navigation.QuickAddContext
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.EaseToastHost
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.ProfileQuickPanel
import kotlinx.coroutines.flow.first
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import dev.chrisbanes.haze.hazeChild
import com.healthdiary.app.ui.theme.LocalDarkTheme
import androidx.compose.foundation.border
import com.healthdiary.app.ui.agenda.AgendaScreen
import com.healthdiary.app.ui.agenda.AgendaWeekScreen
import com.healthdiary.app.ui.assessment.DailyAssessmentScreen
import com.healthdiary.app.ui.badges.BadgesScreen
import com.healthdiary.app.ui.collage.CollageScreen
import com.healthdiary.app.ui.diet.AddFoodScreen
import com.healthdiary.app.ui.diet.DietScreen
import com.healthdiary.app.ui.diet.DietPosterScreen
import com.healthdiary.app.ui.diet.ScreenShotPosterHook
import com.healthdiary.app.ui.diet.ScanFoodScreen
import com.healthdiary.app.ui.components.cameraResultDestination
import com.healthdiary.app.ui.diet.foodCameraDestination
import com.healthdiary.app.ui.exercise.ExercisePlanDetailScreen
import com.healthdiary.app.ui.exercise.ExerciseScreen
import com.healthdiary.app.ui.expenses.ExpensesScreen
import com.healthdiary.app.ui.expenses.ExpenseDetailsScreen
import com.healthdiary.app.ui.favorites.FavoritesScreen
import com.healthdiary.app.ui.foodbook.FoodBookScreen
import com.healthdiary.app.ui.home.HomeScreen
import com.healthdiary.app.ui.icons.TabIcons
import com.healthdiary.app.ui.legal.LegalScreen
import com.healthdiary.app.ui.legal.PrivacyPolicyScreen
import com.healthdiary.app.ui.legal.TermsScreen
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.viewmodel.compose.viewModel
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.chat.ChatScreen
import com.healthdiary.app.ui.profile.AiSettingsScreen
import com.healthdiary.app.ui.profile.NutritionSourcesScreen
import com.healthdiary.app.ui.profile.BodyDataScreen
import com.healthdiary.app.ui.profile.HealthSetupOffer
import com.healthdiary.app.ui.profile.HealthTrendsScreen
import com.healthdiary.app.ui.profile.ScanFeedbackScreen
import com.healthdiary.app.ui.notes.NoteBookReaderScreen
import com.healthdiary.app.ui.notes.NoteBooksScreen
import com.healthdiary.app.ui.notes.NoteEditorScreen
import com.healthdiary.app.ui.notes.NotesScreen
import com.healthdiary.app.ui.profile.ProfileEditScreen
import com.healthdiary.app.ui.profile.ProfileScreen
import com.healthdiary.app.ui.profile.RecipeEditScreen
import com.healthdiary.app.ui.calendar.FoodCalendarScreen
import com.healthdiary.app.ui.share.ShareCardScreen
import com.healthdiary.app.ui.share.ShareCardSource
import com.healthdiary.app.ui.sticker.StickerScreen
import com.healthdiary.app.ui.profile.RecipesScreen
import com.healthdiary.app.ui.recipes.MealPlanDetailScreen
import com.healthdiary.app.ui.recipes.MealPlanListScreen
import com.healthdiary.app.ui.recipes.CustomMealPlanScreen
import com.healthdiary.app.ui.profile.ReportsScreen
import com.healthdiary.app.ui.profile.AvatarCropScreen
import com.healthdiary.app.ui.profile.GuideScreen
import com.healthdiary.app.ui.profile.SettingsAiScreen
import com.healthdiary.app.ui.profile.SettingsAppearanceScreen
import com.healthdiary.app.ui.profile.SettingsDataScreen
import com.healthdiary.app.ui.profile.SettingsScreen
import com.healthdiary.app.ui.profile.SleepScreen
import com.healthdiary.app.ui.stool.StoolCalendarScreen
import com.healthdiary.app.ui.stool.StoolAddScreen
import com.healthdiary.app.ui.stool.GutAssessmentScreen
import com.healthdiary.app.ui.plan.WeightDetailScreen
import com.healthdiary.app.ui.plan.PlanHistoryScreen
import com.healthdiary.app.ui.plan.RecommendPrefsScreen
import com.healthdiary.app.ui.plan.CalorieDetailScreen
import com.healthdiary.app.ui.plan.TargetWeightScreen
import com.healthdiary.app.ui.plan.TodayExerciseScreen
import com.healthdiary.app.ui.plan.WeightChangeScreen
import com.healthdiary.app.ui.intimacy.IntimacyCalendarScreen
import com.healthdiary.app.ui.intimacy.IntimacyAddWithGate
import com.healthdiary.app.ui.intimacy.IntimacyStatsScreen
import com.healthdiary.app.ui.privacy.PrivateRecordPage
import com.healthdiary.app.ui.privacy.PrivacyScope
import com.healthdiary.app.ui.study.StudyHomeScreen
import com.healthdiary.app.ui.study.StudyPlanEditScreen
import com.healthdiary.app.ui.study.StudyPlanListScreen
import com.healthdiary.app.ui.study.StudyRecordScreen
import com.healthdiary.app.ui.study.StudyReminderScreen
import com.healthdiary.app.ui.study.StudyStatsScreen
import com.healthdiary.app.ui.study.StudyTimerScreen
import com.healthdiary.app.ui.period.PeriodCalendarScreen
import com.healthdiary.app.ui.period.PeriodSetupScreen
import com.healthdiary.app.ui.profile.WaterScreen
import com.healthdiary.app.ui.plan.WeightLossPlanScreen
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.ui.components.CardTone
import com.healthdiary.app.ui.components.CardToneScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime

data class NavItem(
    val route: String,
    /** 显示名。**存资源 id**——跟语言走 */
    @StringRes val labelRes: Int,
    /** 未选中：描边版 */
    val icon: EaseGlyph,
    /** 选中：实心版。取同一套 Material 图标族的 Filled/Outlined 配对，四个 tab 风格才一致 */
    val filledIcon: EaseGlyph
)

private val navItems = listOf(
    NavItem(Routes.HOME, R.string.nav_home, TabIcons.HomeOutline, TabIcons.HomeFilled),
    NavItem(Routes.DIET, R.string.nav_diet, TabIcons.DietOutline, TabIcons.DietFilled),
    NavItem(Routes.EXERCISE, R.string.nav_exercise, TabIcons.ExerciseOutline, TabIcons.ExerciseFilled),
    NavItem(Routes.PROFILE, R.string.nav_profile, TabIcons.ProfileOutline, TabIcons.ProfileFilled)
)

/** 未选中态的图标色：浅色 #8A94A8 / 深色 #7F88AE（2026-10-08 按规格分了两档） */
private val NavUnselectedGray = Color(0xFF8A94A8)
private val NavUnselectedGrayDark = Color(0xFF7F88AE)

/** 选中/未选中之间的颜色过渡时长 */
private const val NAV_COLOR_ANIM_MS = 220

/** 悬浮胶囊的高度。需求指定 64dp */
private val CapsuleHeight = 64.dp

/** 胶囊离屏幕左右各留多少。留出来的是「浮起来」的观感，不是安全边距 */
private val CapsuleMargin = 16.dp

/** 选中块的内缩。块比整格小一圈，四周才看得见胶囊自己的底色 */
private val CapsuleItemInset = 5.dp

/**
 * 纸感的**悬浮胶囊**导航。
 *
 * ## 和 [AppBottomBar] 的关系
 *
 * 两者是**并列的两套画法**，不是参数化的同一个组件 —— 布局根本不同：
 * 那一套是「五格等分、加号占中间一格、容器全宽透明」，
 * 这一套是「四个 Tab 装进一枚胶囊 + 右侧一个独立的圆形加号」。
 * 硬合成一个函数只会得到一棵到处是分支的树。
 *
 * ⚠️ **只在纸感 + 浅色下走这里**。判据是 `tokens.navSelectedFill`（见 [AppBottomBar]），
 * 所以深色下的纸感自动落回原来那套。
 *
 * ## 为什么「贴底的整条背景」不需要额外去掉
 *
 * 2026-10-08 起底下那条就已经是全透明的了（见 [AppBottomBar] 的注释）。
 * 这里要做的只是**别把它加回来**：胶囊自己有底色，胶囊以外的区域仍然是页面渐变。
 * 内容与栏之间的衔接照旧交给 Scaffold 那层 `bottomFadeScrim`，本组件不参与。
 *
 * ⚠️ **高度是 64 + 上下留白，不等于 [NavBarHeight]（72dp）**。差的那几 dp
 * 由 Scaffold 的 `innerPadding` 兜着，内容不会钻到胶囊底下——前提是
 * 这个组件仍然挂在 Scaffold 的 `bottomBar` 槽里，别改成浮在 Box 里。
 */
@Composable
private fun PaperBottomBar(
    currentRoute: String?,
    onSelect: (String) -> Unit,
    quickAddOpen: Boolean,
    onQuickAdd: () -> Unit,
    showQuickAdd: Boolean,
    selectedFill: Color
) {
    val tokens = LocalEaseTokens.current
    // 悬浮栏自己的柔软阴影。用**纸感那套暖影**（`tokens.cardShadow`），
    // 不是中性黑——黑影压在暖白纸面上会显出一圈冷边。
    // ⚠️ 刻意不重：悬浮感来自「影比卡片更散」，不是「影更深」
    val capsuleShape = RoundedCornerShape(CapsuleHeight / 2)
    val floatShadow = Modifier.shadow(
        elevation = 10.dp,
        shape = capsuleShape,
        clip = false,
        ambientColor = tokens.cardShadow.copy(alpha = 0.10f),
        spotColor = tokens.cardShadow.copy(alpha = 0.14f)
    )
    Row(
        Modifier
            .fillMaxWidth()
            // 手势条留白由这里负责：原来那套是 M3 的 NavigationBar 代劳的，
            // 这一套不用 M3 容器，就得自己加，否则胶囊会被手势条啃掉半截
            .navigationBarsPadding()
            .padding(
                start = CapsuleMargin, end = CapsuleMargin,
                top = 8.dp, bottom = 10.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier
                .weight(1f)
                .height(CapsuleHeight)
                // 影要在底色**下面**，所以排在 clip/background 之前
                .then(floatShadow)
                .clip(capsuleShape)
                .background(tokens.navFill),
            verticalAlignment = Alignment.CenterVertically
        ) {
            navItems.forEach { item ->
                PaperNavItem(
                    item = item,
                    selected = currentRoute == item.route,
                    selectedFill = selectedFill,
                    onClick = { onSelect(item.route) }
                )
            }
        }
        if (showQuickAdd) {
            Spacer(Modifier.width(10.dp))
            PaperQuickAdd(open = quickAddOpen, onClick = onQuickAdd)
        }
    }
}

/**
 * 胶囊里的一格。选中时**在图标 + 文字底下垫一块圆角块** —— 这一套不用「图标换实心」
 * 之外的第二种选中语言，块是额外的第三层，所以两者可以同时成立（别去掉任一个）。
 *
 * ## 2026-10-11 重做的两点
 *
 * 1. **块从「整格铺满」收成「刚好裹住图标 + 文字」**。上一版是在整格（四分之一胶囊宽）
 *    上铺一块 20dp 圆角块，四周只留 5dp —— 五格并排看过去是「四块砖」。
 *    现在块的宽度由内容决定，外面那层 `CapsuleItemInset` 只是一道外边界。
 * 2. **块的颜色换成该主题的 `navSelectedFill`（淡暖金）**，不再是中性的 #E1DDD6。
 *    选中态要和这套主题的强调色是一家人，而不是一块和谁都不搭的灰。
 */
@Composable
private fun RowScope.PaperNavItem(
    item: NavItem,
    selected: Boolean,
    selectedFill: Color,
    onClick: () -> Unit
) {
    val color by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else NavUnselectedGray,
        animationSpec = tween(NAV_COLOR_ANIM_MS),
        label = "paperNavColor"
    )
    // 选中块和贴底导航同一条规则：**淡入 + 轻微放大**，不做滑动指示块
    val fillAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(NAV_COLOR_ANIM_MS),
        label = "paperNavFillAlpha"
    )
    val fillScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.82f,
        animationSpec = tween(NAV_COLOR_ANIM_MS),
        label = "paperNavFillScale"
    )
    Box(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .padding(CapsuleItemInset)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        // ⚠️ **底块和内容是兄弟，不是父子。**
        //
        // 踩过的坑：一开始底块是**包着** Column（图标 + 文字）的，于是
        // `graphicsLayer { alpha = fillAlpha }` 作用到了整块内容上 ——
        // 未选中项 fillAlpha = 0，连图标带文字一起隐形，五个 Tab 只剩当前选中的那一个。
        // 底块只能管底色，内容必须自己活一条命。
        //
        // `matchParentSize()` 让它**跟内容一样大**（它自己不参与父节点测量，
        // 所以外面的 Box 尺寸仍由 Column 决定）：这正是「刚好裹住图标 + 文字」，
        // 而不是整格铺满。
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    alpha = fillAlpha
                    scaleX = fillScale
                    scaleY = fillScale
                }
                .clip(RoundedCornerShape(18.dp))
                .background(selectedFill)
        )
        Column(
            // 内边距加在内容上：底块 matchParentSize，会自动把这段留白一起裹进去
            Modifier.padding(horizontal = 15.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                glyph = if (selected) item.filledIcon else item.icon,
                contentDescription = stringResource(item.labelRes),
                tint = color,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                stringResource(item.labelRes),
                style = MaterialTheme.typography.labelSmall,
                color = color,
                maxLines = 1
            )
        }
    }
}

/**
 * 胶囊**右侧那个独立的圆形加号**（64dp）。
 *
 * 它与「我的」页的关系：`showQuickAdd` 为假时整个按钮不发出来 ——
 * 这和 [AppBottomBar] 里「那一格必须整格不发射」是同一条规矩，
 * 只是这里连空位都不留（胶囊自己会撑满剩下的宽度）。
 *
 * 旋转动画、按下缩放、以及尊重系统「移除动画」开关这三件事**与中间那格加号完全一致**
 * （见 [QuickAddNavItem]），差别只有容器形状。
 */
@Composable
private fun PaperQuickAdd(open: Boolean, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val animate = remember(ctx) {
        runCatching {
            Settings.Global.getFloat(
                ctx.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) > 0f
        }.getOrDefault(true)
    }
    val rotation by animateFloatAsState(
        targetValue = if (open) 45f else 0f,
        animationSpec = if (animate) {
            spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium)
        } else {
            snap()
        },
        label = "paperQuickAddRotation"
    )
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = tween(110),
        label = "paperQuickAddScale"
    )
    val tokens = LocalEaseTokens.current
    Box(
        Modifier
            .size(CapsuleHeight)
            // 和左边那条胶囊**同一套柔软暖影**：两个东西并排浮着，
            // 一个有影一个没影会显得其中一个是贴上去的
            .shadow(
                elevation = 10.dp,
                shape = CircleShape,
                clip = false,
                ambientColor = tokens.cardShadow.copy(alpha = 0.10f),
                spotColor = tokens.cardShadow.copy(alpha = 0.14f)
            )
            .clip(CircleShape)
            .background(tokens.navFill)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            EaseIcons.Add,
            contentDescription = if (open) "关闭" else "记一笔",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .size(NavIconSize)
                .graphicsLayer {
                    rotationZ = rotation
                    scaleX = pressScale
                    scaleY = pressScale
                }
        )
    }
}

/**
 * 导航栏高度。2026-10-01 两次调整：56dp → 64dp（用户反馈 56dp 不太好点）→ **72dp**。
 *
 * ⚠️ 这个值**不等于看得见的图标带高度**。`NavigationBarDefaults.windowInsets` 会把
 * 系统手势条的留白（这台机器上约 18dp）从底部扣掉，所以 64dp 时真正放图标的只有
 * **约 46dp**，图标还被压在带子的上半部——用户报的「导航栏矮了」是这个。
 * 72dp 对应的图标带约 54dp，接近一整套 Material 的舒适尺寸。
 *
 * 想再调时记住这条换算：**图标带 ≈ NavBarHeight − 手势条留白**，
 * 而不是 `NavBarHeight` 本身。
 */
internal val NavBarHeight = 72.dp

/**
 * 滚动内容末尾该留的**额外**空白。
 *
 * ⚠️ 它**不含**导航栏本身的高度——`Scaffold` 已经把含底栏高度的 `innerPadding`
 * 整个套在 `NavHost` 上（见下面 Scaffold 那段注释），页面内容是**天然**落在导航栏上方的。
 * 这里给的是内容滚到底之后、最后一项和导航栏之间还要留多少呼吸。
 *
 * 所以它取 `NavBarHeight`（=72dp）不是「再补一个导航栏」，而是「末项下面留一段和导航栏
 * 同高的空白」——一个手感上的值，不是一个几何补偿。2026-10-02 之前这里各页写死
 * 96 / 100 / 132 三个不同的数，同一个 App 里三套手感。
 */
val BottomContentPadding = NavBarHeight

/**
 * 中间那一格的加号。
 *
 * **和四个导航键完全同一套**：同样的 `weight(1f)`、同样占满栏高、同样 26dp 图标、
 * 同样按下缩放。区别只有两点——图标是加号，颜色恒为主色（导航键是选中才变蓝）。
 *
 * [open] 为真时图标转 45°，加号自然变成叉。
 */
@Composable
private fun RowScope.QuickAddNavItem(open: Boolean, onClick: () -> Unit) {
    // 「移除动画」开着时（开发者选项 / 无障碍里把动画时长调成 0）**直接切图标**，
    // 不播旋转和缩放。
    //
    // ⚠️ 直接读系统设置而不是用 Compose 的 `LocalMotionDurationScale`：那个 CompositionLocal
    // 在 1.7.6 里还不是公开 API（`ui-release.aar` 里根本没有这个类），引不到。
    // 读一次就够——这个开关不会在页面开着的时候变。读不到（极少数 ROM 会拦）时按「有动画」处理
    val ctx = LocalContext.current
    val animate = remember(ctx) {
        runCatching {
            Settings.Global.getFloat(
                ctx.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) > 0f
        }.getOrDefault(true)
    }

    // 展开时转 45°，加号自然变成叉。弹性曲线：转到头会轻微过冲再回落，
    // 是「啪」地一下弹到位，而不是匀速平移过去
    val rotation by animateFloatAsState(
        targetValue = if (open) 45f else 0f,
        animationSpec = if (animate) {
            spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium)
        } else {
            snap()
        },
        label = "quickAddRotation"
    )
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = tween(110),
        label = "quickAddScale"
    )

    // 翻转时的一次轻微回弹：1.0 → 0.96 → 1.0。
    // 写成「先缩下去、再弹回来」两段，而不是让 spring 从 0.96 冲到 1.0——
    // 后者是「从小的弹到大的」，而要求的是「先缩一下再弹回来」，方向相反。
    // 首次组合不播（同 NavTabItem 的 bounce）：否则冷启动时加号会无端缩一下
    val pulse = remember { Animatable(1f) }
    var firstRun by remember { mutableStateOf(true) }
    LaunchedEffect(open) {
        if (firstRun) { firstRun = false; return@LaunchedEffect }
        if (!animate) return@LaunchedEffect
        pulse.animateTo(0.96f, tween(durationMillis = 70, easing = FastOutSlowInEasing))
        pulse.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium))
    }

    Box(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            EaseIcons.Add,
            contentDescription = if (open) "关闭" else "记一笔",
            tint = NavSelectedBlue,
            modifier = Modifier
                .size(NavIconSize)
                .graphicsLayer {
                    rotationZ = rotation
                    // 两处缩放相乘：按下的反馈（0.86）和翻转的回弹（0.96）互不覆盖。
                    // 按下的那一刻两者会同时生效，这正是想要的——手指压着时再缩一档
                    val s = pressScale * pulse.value
                    scaleX = s
                    scaleY = s
                }
        )
    }
}

/** 导航图标尺寸（需求：26dp） */
private val NavIconSize = 26.dp

/**
 * 选中态图标色。
 *
 * ⚠️ 需求写的是 `#4C6FE0`，而全 App 的主色（`BluePrimary`）是 `#3D6FE0`——
 * 两者肉眼几乎分不出，但确实是两个值。这里**按需求用 4C6FE0**；
 * 如果想让导航和别处的主色完全一致，把 `Color.kt` 的 `BluePrimary` 也改成 4C6FE0 即可。
 */
private val NavSelectedBlue = Color(0xFF5B7CFA)   // 2026-10-02 按规格换（原 #4C6FE0）


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthDiaryRoot(container: AppContainer) {
    val navController = rememberNavController()

    // Both cold and warm notification taps consume the exact persisted occurrence.
    val rootCtx = LocalContext.current
    LaunchedEffect(rootCtx) {
        androidx.compose.runtime.withFrameNanos { }
        launch(kotlinx.coroutines.Dispatchers.IO) { runCatching { container.nutritionDb.all() } }
        com.healthdiary.app.ui.water.drinkPresets.forEach {
            com.healthdiary.app.ui.water.DrinkPhotos.load(rootCtx, it)
        }
    }
    val activity = rootCtx as? com.healthdiary.app.MainActivity
    val incomingIntent by (activity?.incomingReminderIntent ?: remember {
        kotlinx.coroutines.flow.MutableStateFlow<android.content.Intent?>(null)
    }).collectAsStateWithLifecycle()
    LaunchedEffect(incomingIntent) {
        val incoming = incomingIntent ?: return@LaunchedEffect
        val d = incoming.data ?: return@LaunchedEffect
        if (d.scheme != "ease") return@LaunchedEffect
        if (d.host == "payment") {
            val eventUid = d.getQueryParameter("event")
            val identity = container.settingsStore.paymentLedgerIdentity.first()
            if (identity != null && d.getQueryParameter("owner") == com.healthdiary.app.data.payments.paymentOwnerKey(identity) && eventUid != null) {
                while (navController.currentDestination == null) kotlinx.coroutines.delay(100)
                navController.navigate(Routes.EXPENSES) { launchSingleTop = true }
                com.healthdiary.app.ui.navigation.RecordNavigation.paymentEvent.value = eventUid
            } else com.healthdiary.app.ui.components.EaseToast.showError("无法打开此记录")
            activity?.incomingReminderIntent?.value = null
            incoming.data = null
            return@LaunchedEffect
        }
        if (d.host == "xiaoyi") {
            while (navController.currentDestination == null) kotlinx.coroutines.delay(100)
            navController.navigate(Routes.CHAT) { launchSingleTop = true }
            activity?.incomingReminderIntent?.value = null
            return@LaunchedEffect
        }
        if (d.host == "eating-window") {
            while (navController.currentDestination == null) kotlinx.coroutines.delay(100)
            navController.navigate(Routes.EATING_WINDOW) { launchSingleTop = true }
            activity?.incomingReminderIntent?.value = null
            return@LaunchedEffect
        }
        if (d.host == "blood-sugar") {
            while (navController.currentDestination == null) kotlinx.coroutines.delay(100)
            navController.navigate(Routes.BLOOD_SUGAR) { launchSingleTop = true }
            activity?.incomingReminderIntent?.value = null
            return@LaunchedEffect
        }
        if (d.host == "blood-pressure") {
            while (navController.currentDestination == null) kotlinx.coroutines.delay(100)
            navController.navigate(Routes.BLOOD_PRESSURE) { launchSingleTop = true }
            activity?.incomingReminderIntent?.value = null
            return@LaunchedEffect
        }
        if (d.host == "water") {
            while (navController.currentDestination == null) kotlinx.coroutines.delay(100)
            navController.navigate(Routes.WATER) { launchSingleTop = true }
            activity?.incomingReminderIntent?.value = null
            return@LaunchedEffect
        }
        if (d.host == "companion") {
            if (!com.healthdiary.app.BuildConfig.LIFE_COMPANION_ENABLED) return@LaunchedEffect
            val target = d.getQueryParameter("target") ?: return@LaunchedEffect
            val today = DateUtils.today()
            val destination = com.healthdiary.app.ui.life.widgetDestination(target, today, d.getQueryParameter("id").orEmpty())
                ?: return@LaunchedEffect

            while (navController.currentDestination == null) kotlinx.coroutines.delay(100)
            if (destination in Routes.mainTabs) navController.navigateToMainTab(destination)
            else navController.navigate(destination) { launchSingleTop = true }
            if (target == "exercise") {
                com.healthdiary.app.ui.exercise.ExerciseNavigation.pendingDate.value = today
                com.healthdiary.app.ui.navigation.AddButtonState.set(true)
            }
            if (target in listOf("food", "exercise", "agenda", "review")) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.healthdiary.app.ui.life.LifeStore(rootCtx).preference(target + "_viewed_date", today)
                }
                androidx.core.app.NotificationManagerCompat.from(rootCtx).cancel(7500 + listOf("food", "exercise", "agenda", "review").indexOf(target))
            }
            com.healthdiary.app.ui.life.LifeCompanion.refresh(rootCtx)
            activity?.incomingReminderIntent?.value = null
            incoming.data = null
            return@LaunchedEffect
        }
        val event = com.healthdiary.app.ui.notify.ReminderIntents.event(incoming)
        if (event != null) {
            try { container.settingsStore.updateReminder(event, view = true) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { EaseToast.showError("提醒状态未保存 · 请重试"); return@LaunchedEffect }
            androidx.core.app.NotificationManagerCompat.from(rootCtx).cancel(incoming.getIntExtra("ease.event.notification", 0))
            if (event.type == "agenda") {
                com.healthdiary.app.ui.notify.AgendaReminder.dismissItem(rootCtx, event.recordId,
                    incoming.getStringExtra(com.healthdiary.app.ui.notify.AgendaReminder.EXTRA_DATE) ?: DateUtils.today())
            }
        }
        val route = when (d.host) {
            "home" -> Routes.HOME
            "study" -> Routes.STUDY
            "agenda" -> {
                val date = d.getQueryParameter("date") ?: return@LaunchedEffect
                val itemId = d.getQueryParameter(Routes.ARG_ITEM_ID)?.toLongOrNull() ?: Routes.NO_ITEM
                if (itemId > 0) Routes.agendaItem(date, itemId) else Routes.agenda(date)
            }
            else -> return@LaunchedEffect
        }
        if (d.host == "home") HomeFocus.requestAgenda()
        runCatching { navController.navigate(route) { launchSingleTop = true } }
        activity?.incomingReminderIntent?.value = null
        incoming.data = null
    }
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val calorieDialog = backStack?.destination is androidx.navigation.FloatingWindow
    val visibleMainRoute = if (calorieDialog) navController.previousBackStackEntry?.destination?.route ?: Routes.HOME else currentRoute
    val checkingProfile = HealthSetupOffer(container, navController, currentRoute)
    val showBottomBar = !checkingProfile && visibleMainRoute in Routes.mainTabs

    // 「在饮食页截图 → 自动生成分享海报并存相册」。挂在导航层是因为它要**看当前路由**，
    // 只有饮食页截屏才响应（见 ScreenShotPosterHook 的说明）。API 34 以下它自己会静默跳过。
    ScreenShotPosterHook(container, navController)


    // ---- 底部正中的「+」----
    //
    // 按**当前页面**分派（需求二.3）：
    //   首页 / 我的 → 弹「记一笔」面板（四个大按钮）
    //   饮食页     → 直接打开添加食物流程
    //   运动页     → 直接打开添加运动流程
    // 记到哪一天由 [QuickAddContext] 决定（各页自己发布正在查看的日期，
    // 所以「翻到 9/28 再记一笔」会写进 9/28，不是今天）。
    var quickAddOpen by remember { mutableStateOf(false) }
    // 「+」展没展开**只有一份状态**（导航层的 `AddButtonState`）。这里读出来喂给导航栏，
    // 三个页面的面板各自跟随它——不再各存一份，那样必然对不齐
    val addButtonOpen by AddButtonState.open.collectAsStateWithLifecycle()
    // 「快捷记录」面板里「今日打卡」那一行要显示连续天数 / 已打卡状态
    val todayCheckin by container.repository.checkinDao
        .observeByDate(DateUtils.today())
        .collectAsStateWithLifecycle(initialValue = null)
    val quickAddSheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val quickAddScope = rememberCoroutineScope()
    val quickAddDate by QuickAddContext.date.collectAsStateWithLifecycle()
    var quickWeightDate by remember { mutableStateOf<String?>(null) }
    var quickWaterDate by remember { mutableStateOf<String?>(null) }

    /**
     * 收起首页那个「记一笔」面板：先播完收起动画再摘掉。
     * 直接把 open 置 false 会让它「啪」地消失，所以不能偷懒。
     */
    fun dismissQuickAdd(afterClose: (() -> Unit)? = null) {
        AddButtonState.set(false)
        quickAddScope.launch {
            quickAddSheet.hide()
            quickAddOpen = false
            afterClose?.invoke()
        }
    }

    /**
     * **马上要切页面**时用它：不播收起动画，直接摘掉。
     *
     * ⚠️ 这一支是给「点『记饮食』→ 跳饮食页」这类交接用的。用 [dismissQuickAdd] 的话，
     * 那 250ms 的收起动画会压在新页面上——用户看到的就是「都跳到饮食页了，弹窗还在」。
     * 交接时**不复位加号**：下一个页面会立刻把它的面板打开，中间复位一次会让加号白转一圈。
     */
    fun handOffQuickAdd() {
        AddButtonState.set(true)
        quickAddOpen = false
    }

    // 「+」按一下 = 翻转共享状态。**先翻转再分派**：图标立刻开始转，不等面板打开（需求二.3）。
    // 返回 false 说明这是一次「关闭」请求 —— 已经开着的面板要收起来，不许再开第二个（需求二.4）。
    //
    // 三个页面里只有首页的「记一笔」是**根级渲染**的，需要在这里跟着开/关；
    // 饮食「添加食物」和运动「添加运动」长在各自页面里，它们自己跟随 `AddButtonState.open`。
    val onQuickAdd: () -> Unit = {
        if (container.readOnly.value) com.healthdiary.app.ui.components.showCannotEdit()
        else if (quickAddOpen) dismissQuickAdd() else {
            AddButtonState.set(false)
            quickAddOpen = true
        }
    }
    fun launchQuickRecord(index: Int) {
        if (container.readOnly.value) {
            com.healthdiary.app.ui.components.showCannotEdit()
            return
        }
        val day = quickAddDate
        quickAddOpen = false
        when (index) {
            0 -> {
                AddButtonState.set(false)
                val meal = com.healthdiary.app.util.MealTime.at(System.currentTimeMillis())
                navController.navigate(Routes.dietAdd(meal, day)) { launchSingleTop = true }
            }
            1 -> { AddButtonState.set(false); quickWaterDate = day }
            2 -> {
                com.healthdiary.app.ui.exercise.ExerciseNavigation.pendingDate.value = day
                AddButtonState.set(true)
                navController.navigateToMainTab(Routes.EXERCISE)
            }
            3 -> { AddButtonState.set(false); quickWeightDate = day }
            // 第 5 项：AI 记录。语音下线后这个位置换成了「跟小易说一句话」，
            // 去的就是原来那个聊天页 —— 识别成待确认草稿、用户确认后才落库，
            // 和语音那条链路本来就是同一个出口。
            4 -> { AddButtonState.set(false); navController.navigate(Routes.CHAT) { launchSingleTop = true } }
        }
    }


    val reduceMotion by container.settingsStore.reducedMotion.collectAsStateWithLifecycle(initialValue = false)
    val selectMainTab = com.healthdiary.app.ui.navigation.rememberMainTabNavigator(navController, reduceMotion)
    androidx.compose.runtime.CompositionLocalProvider(com.healthdiary.app.ui.components.LocalReducedMotion provides reduceMotion) {
    Box(Modifier.fillMaxSize()) {
    quickWeightDate?.let { d -> com.healthdiary.app.ui.components.QuickWeightSheet(container, d) { quickWeightDate = null } }
    quickWaterDate?.let { d -> com.healthdiary.app.ui.components.QuickWaterSheet(container, d) { quickWaterDate = null } }
    val activeAppSheets by com.healthdiary.app.ui.components.AppSheetVisibility.active.collectAsStateWithLifecycle()
    val keyboardVisible = androidx.compose.foundation.layout.WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
    val showFloatingActions = !calorieDialog && showBottomBar && currentRoute == Routes.HOME && !quickAddOpen && !addButtonOpen && quickWaterDate == null && quickWeightDate == null && !keyboardVisible && activeAppSheets == 0
    // Keep clearance constant for HomeScreen so navigating to subpages or opening sheets never
    // shrinks LazyColumn bottom contentPadding mid-transition and clamps scroll position.
    val homeActionClearance = com.healthdiary.app.ui.components.QuickActionsHeight +
        com.healthdiary.app.ui.components.QuickActionsGapAboveBar + 36.dp
    val otherTabActionClearance = 0.dp
    Scaffold(
        // 透明导航容器由 MainActivity 绘制主题底色。
        containerColor = Color.Transparent,
        // ⚠️ 2026-10-02：**必须显式清零**。
        // Scaffold 的默认 contentWindowInsets 含 systemBars，会把状态栏高度算进 innerPadding
        // 给到 NavHost；而各页面**又各自**套了 statusBarsPadding() ——
        // 两处相加就是「顶部多留一层」这个既存 bug。清零之后系统栏留白**只由页面负责一处**。
        contentWindowInsets = WindowInsets(0)
    ) { padding ->
        com.healthdiary.app.ui.components.GlassBottomLayout(
            showBar = showBottomBar,
            floatOverContent = true,
            bar = {
                Column(
                    modifier = Modifier.fillMaxWidth().graphicsLayer { clip = false },
                    horizontalAlignment = Alignment.End
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showFloatingActions,
                        enter = androidx.compose.animation.fadeIn(tween(180)) +
                            androidx.compose.animation.scaleIn(
                                initialScale = 0.86f,
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.88f, 0.9f),
                                animationSpec = spring(dampingRatio = 0.68f, stiffness = 420f)
                            ),
                        exit = androidx.compose.animation.fadeOut(tween(140)) +
                            androidx.compose.animation.scaleOut(
                                targetScale = 0.86f,
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.88f, 0.9f),
                                animationSpec = tween(140)
                            )
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().graphicsLayer { clip = false },
                            horizontalAlignment = Alignment.End
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = com.healthdiary.app.ui.components.LiquidGlassBarDefaults.HorizontalMargin)
                                    .graphicsLayer { clip = false }
                            ) {
                                com.healthdiary.app.ui.components.DualQuickActions(
                                    currentRoute = currentRoute,
                                    open = false,
                                    onAdd = onQuickAdd,
                                    onCamera = {
                                        if (container.readOnly.value) com.healthdiary.app.ui.components.showCannotEdit()
                                        else navController.navigate(Routes.dietCamera("auto", QuickAddContext.date.value)) { launchSingleTop = true }
                                    },
                                    onRecord = ::launchQuickRecord
                                )
                            }
                            Spacer(
                                Modifier.height(
                                    (com.healthdiary.app.ui.components.QuickActionsGapAboveBar -
                                        com.healthdiary.app.ui.components.LiquidGlassBarDefaults.LensBleedVertical)
                                        .coerceAtLeast(0.dp)
                                )
                            )
                        }
                    }
                    com.healthdiary.app.ui.components.DashboardBottomBar(visibleMainRoute) { selected ->
                        AddButtonState.set(false)
                        quickAddOpen = false
                        selectMainTab(selected)
                    }
                }
            }
        ) {
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).clipToBounds(),
            enterTransition = { pageEnter(initialState.destination.route, targetState.destination.route, reduceMotion) },
            exitTransition = { pageExit(initialState.destination.route, targetState.destination.route, reduceMotion) },
            popEnterTransition = { pageEnter(initialState.destination.route, targetState.destination.route, reduceMotion, pop = true) },
            popExitTransition = { pageExit(initialState.destination.route, targetState.destination.route, reduceMotion, pop = true) }
        ) {
            // 四个主 Tab 页也显式挂 tone。首页/饮食/我的页内的卡片本来就各自传了 tone，
            // 这里挂上是为了让**页级**元素（按钮、进度条、表单强调色）也能取到 accent，
            // 而不是靠 LocalCardTone 的默认值碰运气。
            exclusiveComposable(navController, Routes.HOME) {
                if (!checkingProfile) MainTabPage {
                    Box(Modifier.fillMaxSize()) {
                        CardToneScope(CardTone.Blue) { HomeScreen(container, navController, homeActionClearance) }
                    }
                }
            }
            exclusiveComposable(navController, Routes.DIET) {
                MainTabPage {
                    androidx.compose.runtime.CompositionLocalProvider(
                        com.healthdiary.app.ui.components.LocalQuickActionClearance provides otherTabActionClearance
                    ) { CardToneScope(CardTone.Blue) { DietScreen(container, navController) } }
                }
            }
            exclusiveComposable(navController, Routes.EXERCISE) {
                MainTabPage {
                    androidx.compose.runtime.CompositionLocalProvider(
                        com.healthdiary.app.ui.components.LocalQuickActionClearance provides otherTabActionClearance
                    ) { CardToneScope(CardTone.Blue) { ExerciseScreen(container, navController) } }
                }
            }
            exclusiveComposable(navController,
                route = "${Routes.EXERCISE_ADD}?date={date}",
                arguments = listOf(navArgument("date") { defaultValue = "" })
            ) { entry ->
                val date = entry.arguments?.getString("date")?.takeIf { it.isNotBlank() } ?: DateUtils.today()
                com.healthdiary.app.ui.exercise.ExerciseCatalogScreen(container, date) { navController.popBackStack() }
            }
            recordReviewRoutes(container, navController)
            exclusiveComposable(navController, Routes.PROFILE) {
                MainTabPage {
                    CardToneScope(CardTone.Blue) {
                        ProfileScreen(container, navController)
                    }
                }
            }

            exclusiveComposable(navController, 
                route = "${Routes.DIET_ADD}?mealType={mealType}&date={date}",
                arguments = listOf(
                    navArgument("mealType") { defaultValue = "snack" },
                    navArgument("date") { defaultValue = "" }
                )
            ) { entry ->
                val mealType = entry.arguments?.getString("mealType") ?: "snack"
                val date = entry.arguments?.getString("date")?.takeIf { it.isNotBlank() } ?: DateUtils.today()
                AddFoodScreen(container, navController, mealType, date)
            }

            exclusiveComposable(navController, 
                route = "${Routes.FAVORITES}?mealType={mealType}&date={date}",
                arguments = listOf(
                    navArgument("mealType") { defaultValue = "snack" },
                    navArgument("date") { defaultValue = "" }
                )
            ) { entry ->
                val mealType = entry.arguments?.getString("mealType") ?: "snack"
                val date = entry.arguments?.getString("date")?.takeIf { it.isNotBlank() } ?: DateUtils.today()
                FavoritesScreen(container, navController, mealType, date)
            }

            foodCameraDestination(navController, container.settingsStore.photoScan)
            cameraResultDestination(navController)

            exclusiveComposable(navController, 
                route = "${Routes.DIET_SCAN}?mealType={mealType}&date={date}&photoUri={photoUri}",
                arguments = listOf(
                    navArgument("mealType") { defaultValue = "snack" },
                    navArgument("date") { defaultValue = "" },
                    navArgument("photoUri") { type = NavType.StringType; nullable = true; defaultValue = null }
                )
            ) { entry ->
                val mealType = entry.arguments?.getString("mealType") ?: "snack"
                val date = entry.arguments?.getString("date")?.takeIf { it.isNotBlank() } ?: DateUtils.today()
                ScanFoodScreen(container, navController, mealType, date, initialPhotoUri = entry.arguments?.getString("photoUri"))
            }

            // 饮食分享海报预览。手动入口和「截图自动触发」都导到这里 ——
            // **进这一页不写相册**，用户在页里按「保存到相册」才写
            exclusiveComposable(navController, 
                route = "${Routes.DIET_POSTER}?date={date}",
                arguments = listOf(navArgument("date") { defaultValue = "" })
            ) { entry ->
                val date = entry.arguments?.getString("date")?.takeIf { it.isNotBlank() } ?: DateUtils.today()
                DietPosterScreen(container, navController, date)
            }

            exclusiveComposable(navController, 
                route = "${Routes.EXERCISE_PLAN_EDIT}?planId={planId}",
                arguments = listOf(navArgument("planId") { type = NavType.LongType })
            ) { entry ->
                val planId = entry.arguments?.getLong("planId") ?: 0L
                ExercisePlanDetailScreen(container, navController, planId)
            }

            exclusiveComposable(navController, Routes.WELCOME) {
                ProfileEditScreen(container, navController, onboarding = true)
            }
            exclusiveComposable(navController, Routes.PROFILE_EDIT) { ProfileEditScreen(container, navController) }
            exclusiveComposable(navController, Routes.BADGES) { BadgesScreen(container, navController) }
            exclusiveComposable(navController, Routes.BODY) { CardToneScope(CardTone.Blue) { BodyDataScreen(container, navController) } }
            exclusiveComposable(navController, Routes.HEALTH_TRENDS) {
                CardToneScope(CardTone.Blue) { HealthTrendsScreen(container, navController) }
            }
            exclusiveComposable(navController, Routes.WATER) { CardToneScope(CardTone.Sky) { WaterScreen(container, navController) } }
            exclusiveComposable(navController, Routes.SLEEP) { CardToneScope(CardTone.Blue) { SleepScreen(container, navController) } }
            exclusiveComposable(navController, Routes.NOTES) { CardToneScope(CardTone.Sky) { NotesScreen(container, navController) } }
            exclusiveComposable(navController, 
                route = "${Routes.NOTE_EDIT}?noteId={noteId}&date={date}",
                arguments = listOf(
                    navArgument("noteId") { type = NavType.LongType; defaultValue = Routes.NO_NOTE },
                    navArgument("date") { defaultValue = "" }
                )
            ) { entry ->
                NoteEditorScreen(
                    container = container,
                    navController = navController,
                    noteId = entry.arguments?.getLong("noteId") ?: Routes.NO_NOTE,
                    initialDate = entry.arguments?.getString("date").orEmpty()
                )
            }
            exclusiveComposable(navController, Routes.NOTE_BOOKS) { NoteBooksScreen(container, navController) }
            exclusiveComposable(navController, 
                route = "${Routes.NOTE_BOOK_READ}?month={month}",
                arguments = listOf(navArgument("month") { defaultValue = "" })
            ) { entry ->
                NoteBookReaderScreen(
                    container = container,
                    navController = navController,
                    monthKey = entry.arguments?.getString("month").orEmpty()
                )
            }
            exclusiveComposable(navController, Routes.RECIPES) { CardToneScope(CardTone.Blue) { RecipesScreen(container, navController) } }
            exclusiveComposable(navController, Routes.MEAL_PLANS) { CardToneScope(CardTone.Blue) { MealPlanListScreen(container, navController) } }
            exclusiveComposable(navController, Routes.CUSTOM_MEAL_PLAN) {
                CardToneScope(CardTone.Blue) { CustomMealPlanScreen(container, navController) }
            }
            exclusiveComposable(navController, Routes.EATING_WINDOW) { CardToneScope(CardTone.Blue) { com.healthdiary.app.ui.fasting.EatingWindowScreen(container, navController) } }
            exclusiveComposable(navController, 
                route = "${Routes.MEAL_PLAN_DETAIL}?planId={planId}&day={day}",
                arguments = listOf(
                    navArgument("planId") { defaultValue = "" },
                    navArgument("day") { type = NavType.IntType; defaultValue = 1 }
                )
            ) { entry ->
                MealPlanDetailScreen(
                    container,
                    navController,
                    entry.arguments?.getString("planId").orEmpty(),
                    entry.arguments?.getInt("day") ?: 1
                )
            }
            exclusiveComposable(navController, "${Routes.RECIPE_EDIT}?recipeId={recipeId}", arguments = listOf(navArgument("recipeId") { type = NavType.LongType; defaultValue = 0L })) { entry ->
                RecipeEditScreen(container, navController, entry.arguments?.getLong("recipeId") ?: 0L)
            }

            exclusiveComposable(navController, Routes.DAILY_ASSESSMENT) { CardToneScope(CardTone.Blue) { DailyAssessmentScreen(container, navController) } }
            exclusiveComposable(navController, Routes.WEEKLY_REPORT) { CardToneScope(CardTone.Blue) { ReportsScreen(container, navController) } }
            exclusiveComposable(navController, Routes.PLAN) { CardToneScope(CardTone.Blue) { WeightLossPlanScreen(container, navController) } }
            exclusiveComposable(navController, Routes.PLAN_HISTORY) { CardToneScope(CardTone.Blue) { PlanHistoryScreen(container, navController) } }
            exclusiveComposable(navController, Routes.PLAN_PREFS) { CardToneScope(CardTone.Blue) { RecommendPrefsScreen(container, navController) } }
            // 首页各张数据卡点进来的详情页
            // ?date= 是首页那张卡正在查看的日期（理由同 AGENDA / TODAY_EXERCISE），缺省即今天
            dialog(
                route = "${Routes.CALORIE_DETAIL}?date={date}",
                dialogProperties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
                arguments = listOf(navArgument("date") { defaultValue = "" })
            ) { entry ->
                val date = entry.arguments?.getString("date")?.takeIf { it.isNotBlank() }
                    ?: DateUtils.today()
                CardToneScope(CardTone.Blue) { CalorieDetailScreen(container, navController, date) }
            }
            exclusiveComposable(navController, Routes.NUTRITION_SOURCES) { NutritionSourcesScreen(container, navController) }
            exclusiveComposable(navController, Routes.WEIGHT_CHANGE) { CardToneScope(CardTone.Blue) { WeightChangeScreen(container, navController) } }
            // ⚠️ 必须是 `dialog(...)`，**不能**是 `exclusiveComposable(navController, ...)`。
            // 「减重详情」和上面的「热量透视」是同一类东西：从底部升起、
            // 背景模糊、压在首页之上的浮层。写成 composable 的话它和首页在**同一个窗口**里，
            // 于是两条一起坏掉：
            //   1. `setRenderEffect` 挂到 decorView 上会把**面板自己**一起糊掉
            //      （整个窗口都被糊，浮层当然跑不掉）→ 灰蒙蒙一坨看不清字；
            //   2. 它变成一整屏，不像浮层，也不再有对话框那层窗口语义。
            // 用 dialog 之后面板落在**独立窗口**，模糊只糊它背后的首页，自身保持清晰——
            // 这正是热量透视一直以来的效果。
            dialog(
                route = Routes.WEIGHT_DETAIL,
                dialogProperties = androidx.compose.ui.window.DialogProperties(
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false
                )
            ) {
                WeightDetailScreen(container, navController)
            }
            exclusiveComposable(navController, Routes.TARGET_WEIGHT) { CardToneScope(CardTone.Blue) { TargetWeightScreen(container, navController) } }
            exclusiveComposable(navController, 
                route = "${Routes.TODAY_EXERCISE}?date={date}",
                arguments = listOf(navArgument("date") { defaultValue = "" })
            ) { entry ->
                val date = entry.arguments?.getString("date")?.takeIf { it.isNotBlank() } ?: DateUtils.today()
                TodayExerciseScreen(container, navController, date)
            }
            exclusiveComposable(navController, 
                route = "${Routes.AGENDA}?date={date}&${Routes.ARG_ITEM_ID}={${Routes.ARG_ITEM_ID}}",
                arguments = listOf(
                    navArgument("date") { defaultValue = "" },
                    // 有默认值的 query 参数可省 —— 老的 `agenda(date)` 少传一个照样匹配
                    navArgument(Routes.ARG_ITEM_ID) {
                        type = NavType.LongType
                        defaultValue = Routes.NO_ITEM
                    }
                )
            ) { entry ->
                val date = entry.arguments?.getString("date")?.takeIf { it.isNotBlank() } ?: DateUtils.today()
                val itemId = entry.arguments?.getLong(Routes.ARG_ITEM_ID) ?: Routes.NO_ITEM
                AgendaScreen(container, navController, date, itemId)
            }
            exclusiveComposable(navController, Routes.AGENDA_WEEK) { CardToneScope(CardTone.Sky) { AgendaWeekScreen(container, navController) } }
            exclusiveComposable(navController, Routes.MEDICINE) {
                CardToneScope(CardTone.Sky) {
                    com.healthdiary.app.ui.agenda.MedicineScreen(container, navController)
                }
            }
            exclusiveComposable(navController, Routes.STICKER) { StickerScreen(container, navController) }
            exclusiveComposable(
                navController, "${Routes.DAILY_STICKER}?photoUri={photoUri}",
                arguments = listOf(navArgument("photoUri") { defaultValue = "" })
            ) { entry ->
                StickerScreen(container, navController, dailyNote = true,
                    initialPhotoUri = entry.arguments?.getString("photoUri"))
            }
            exclusiveComposable(navController, Routes.STICKER_CALENDAR) { CardToneScope(CardTone.Blue) { FoodCalendarScreen(container, navController) } }
            // 分享卡片。`month` 传该月任意一天，这里归一到 1 号再取整月记录
            exclusiveComposable(navController, 
                route = "${Routes.SHARE_CARD}?month={month}",
                arguments = listOf(navArgument("month") { defaultValue = "" })
            ) { entry ->
                val raw = entry.arguments?.getString("month").orEmpty()
                val monthStart = DateUtils.startOfMonth(raw.ifBlank { DateUtils.today() })
                val monthEnd = DateUtils.addDays(monthStart, DateUtils.daysInMonth(monthStart) - 1)
                val records by container.repository.foodRecordDao
                    .observeByRange(monthStart, monthEnd)
                    .collectAsStateWithLifecycle(initialValue = emptyList())
                ShareCardScreen(
                    source = ShareCardSource.FoodCalendar(monthStart, records),
                    onClose = { navController.popBackStack() }
                )
            }
            // 分享卡片（笔记版）。NoteDao 只有 observeAll，所以取全量再按日期筛
            exclusiveComposable(navController, 
                route = "${Routes.SHARE_NOTES}?month={month}",
                arguments = listOf(navArgument("month") { defaultValue = "" })
            ) { entry ->
                val raw = entry.arguments?.getString("month").orEmpty()
                val monthStart = DateUtils.startOfMonth(raw.ifBlank { DateUtils.today() })
                val monthEnd = DateUtils.addDays(monthStart, DateUtils.daysInMonth(monthStart) - 1)
                val allNotes by container.repository.noteDao
                    .observeAll()
                    .collectAsStateWithLifecycle(initialValue = emptyList())
                val monthNotes = remember(allNotes, monthStart) {
                    allNotes.filter { it.date >= monthStart && it.date <= monthEnd }
                        .sortedBy { it.date }
                }
                ShareCardScreen(
                    source = ShareCardSource.Notes(monthStart, monthNotes),
                    onClose = { navController.popBackStack() }
                )
            }
            exclusiveComposable(navController, Routes.APP_FONT) { com.healthdiary.app.ui.fonts.AppFontScreen(container, navController) }
            exclusiveComposable(navController, "profile/life?section={section}&date={date}&id={id}&period={period}", arguments = listOf(
                navArgument("section") { defaultValue = "home" }, navArgument("date") { defaultValue = "" },
                navArgument("id") { defaultValue = "" }, navArgument("period") { defaultValue = "day" }
            )) { entry ->
                if (!com.healthdiary.app.BuildConfig.LIFE_COMPANION_ENABLED) {
                    LaunchedEffect(Unit) { navController.navigate(Routes.PROFILE) { popUpTo("profile/life") { inclusive = true } } }
                } else com.healthdiary.app.ui.life.LifeScreen(container, navController,
                    entry.arguments?.getString("section") ?: "home", entry.arguments?.getString("date").orEmpty(),
                    entry.arguments?.getString("id").orEmpty(), entry.arguments?.getString("period") ?: "day")
            }
            exclusiveComposable(navController, "profile/life/editor?date={date}&id={id}&period={period}", arguments = listOf(
                navArgument("date") { defaultValue = "" }, navArgument("id") { defaultValue = "" }, navArgument("period") { defaultValue = "day" }
            )) { entry ->
                if (!com.healthdiary.app.BuildConfig.LIFE_COMPANION_ENABLED) {
                    LaunchedEffect(Unit) { navController.navigate(Routes.PROFILE) { popUpTo(Routes.HOME) } }
                } else com.healthdiary.app.ui.life.LifeEditorScreen(container, navController,
                    entry.arguments?.getString("date").orEmpty().ifBlank { DateUtils.today() },
                    entry.arguments?.getString("id").orEmpty(), entry.arguments?.getString("period") ?: "day")
            }
            exclusiveComposable(navController, Routes.COLLAGE) { CollageScreen(container, navController) }
            exclusiveComposable(navController, Routes.EXPENSES) { CardToneScope(CardTone.Sky) { ExpensesScreen(container, navController) } }
            exclusiveComposable(navController, Routes.EXPENSE_DETAILS) { CardToneScope(CardTone.Sky) { ExpenseDetailsScreen(container, navController) } }
            exclusiveComposable(navController, Routes.REPORTS) { CardToneScope(CardTone.Blue) { ReportsScreen(container, navController) } }
            exclusiveComposable(navController, Routes.SETTINGS) { SettingsScreen(container, navController) }
            // 设置的四个二级页（2026-10-03 从设置首页下沉）
            exclusiveComposable(navController, Routes.SETTINGS_APPEARANCE) { SettingsAppearanceScreen(container, navController) }
            exclusiveComposable(navController, Routes.SETTINGS_BACKGROUND) { SettingsAppearanceScreen(container, navController) }
            exclusiveComposable(navController, Routes.SETTINGS_PRIVACY) { com.healthdiary.app.ui.profile.SettingsPrivacyScreen(container, navController) }
            exclusiveComposable(navController, Routes.SETTINGS_REMINDERS) { com.healthdiary.app.ui.profile.SettingsRemindersScreen(container, navController) }
            exclusiveComposable(navController, Routes.SETTINGS_DATA) { SettingsDataScreen(container, navController) }
            exclusiveComposable(navController, Routes.SETTINGS_AI) { SettingsAiScreen(container, navController) }
            exclusiveComposable(navController, Routes.GUIDE) { GuideScreen(container, navController) }
            exclusiveComposable(navController, Routes.AI_SETTINGS) { AiSettingsScreen(container, navController) }
            exclusiveComposable(navController, Routes.SCAN_FEEDBACK) { ScanFeedbackScreen(container, navController) }
            exclusiveComposable(navController, Routes.CHAT) { CardToneScope(CardTone.Blue) { ChatScreen(container, navController) } }
            exclusiveComposable(navController, Routes.AVATAR_CROP) { AvatarCropScreen(container, navController) }
            // Old saved back stacks may still point to the retired home appearance editor.
            exclusiveComposable(navController, "settings/greet_crop") {
                LaunchedEffect(Unit) {
                    if (!navController.popBackStack()) navController.navigate(Routes.SETTINGS_APPEARANCE)
                }
            }
            exclusiveComposable(navController, Routes.FOODBOOK) { CardToneScope(CardTone.Blue) { FoodBookScreen(container, navController) } }
            // 隐私政策 + 使用条款合并成一页两个标签；两条老路由各自落到对应标签
            exclusiveComposable(navController, Routes.LEGAL) { LegalScreen(container, navController, initialTab = 0) }
            exclusiveComposable(navController, Routes.PRIVACY) { PrivacyPolicyScreen(container, navController) }
            exclusiveComposable(navController, Routes.TERMS) { TermsScreen(container, navController) }

            // ---- 便便模块 ----
            exclusiveComposable(navController, Routes.BLOOD_SUGAR) {
                CardToneScope(CardTone.Blue) { com.healthdiary.app.ui.bloodsugar.BloodSugarScreen(container, navController) }
            }
            exclusiveComposable(navController, Routes.BLOOD_PRESSURE) {
                CardToneScope(CardTone.Blue) { com.healthdiary.app.ui.bloodpressure.BloodPressureScreen(container, navController) }
            }
            exclusiveComposable(navController, Routes.MEDICAL_EXAM) {
                CardToneScope(CardTone.Blue) { com.healthdiary.app.ui.medicalexam.MedicalExamScreen(container, navController) }
            }
            exclusiveComposable(navController, Routes.STOOL) { CardToneScope(CardTone.Stool) { StoolCalendarScreen(container, navController) } }
            exclusiveComposable(navController, 
                route = "${Routes.STOOL_ADD}?date={date}",
                arguments = listOf(navArgument("date") { defaultValue = "" })
            ) { entry ->
                val date = entry.arguments?.getString("date")?.takeIf { it.isNotBlank() }
                    ?: DateUtils.today()
                CardToneScope(CardTone.Stool) { StoolAddScreen(container, navController, date) }
            }
            exclusiveComposable(navController, Routes.STOOL_GUT) { CardToneScope(CardTone.Stool) { GutAssessmentScreen(container, navController) } }

            // ---- 亲密记录模块 ----
            exclusiveComposable(navController, Routes.INTIMACY) { PrivateRecordPage(container, PrivacyScope.INTIMACY) {
                    CardToneScope(CardTone.Intimacy) { IntimacyCalendarScreen(container, navController) }
                } }
            exclusiveComposable(navController, 
                route = "${Routes.INTIMACY_ADD}?date={date}",
                arguments = listOf(navArgument("date") { defaultValue = "" })
            ) { entry ->
                val date = entry.arguments?.getString("date")?.takeIf { it.isNotBlank() }
                    ?: DateUtils.today()
                // 走带验证门的版本：冷启动直达本页时也要先验证
                PrivateRecordPage(container, PrivacyScope.INTIMACY) {
                    CardToneScope(CardTone.Intimacy) { IntimacyAddWithGate(container, navController, date) }
                }
            }
            exclusiveComposable(navController, Routes.INTIMACY_STATS) { PrivateRecordPage(container, PrivacyScope.INTIMACY) {
                    CardToneScope(CardTone.Intimacy) { IntimacyStatsScreen(container, navController) }
                } }

            // ---- 周期记录（生理期）模块 ----
            // 只有两页：月历主页（详情编辑在页内的底部弹层里）+ 统计页。
            // 两页**各自**套了 PrivacyGate——进程被杀后系统直接恢复到统计页时，
            // 只守主页会让那一瞬间的数字直接露出来

            exclusiveComposable(navController, Routes.PERIOD) { PrivateRecordPage(container, PrivacyScope.PERIOD) {
                    CardToneScope(CardTone.Period) { PeriodCalendarScreen(container, navController) }
                } }
            exclusiveComposable(navController, Routes.PERIOD_SETUP) { PrivateRecordPage(container, PrivacyScope.PERIOD) {
                    CardToneScope(CardTone.Period) { PeriodSetupScreen(container, navController) }
                } }


            // ---- 知行（学习模块）：六条子路由，入口在「我的」页的工具列表 ----
            // 整个模块自成一套（自己的表、自己的仓库、自己的统计口径），
            // 和饮食/运动/体重没有任何数据交集，所以不需要 CardToneScope 之外的任何接线
            exclusiveComposable(navController, Routes.STUDY) {
                CardToneScope(CardTone.Blue) { StudyHomeScreen(container, navController) }
            }
            exclusiveComposable(navController, Routes.STUDY_PLANS) {
                CardToneScope(CardTone.Blue) { StudyPlanListScreen(container, navController) }
            }
            exclusiveComposable(navController, 
                route = "${Routes.STUDY_PLAN_EDIT}?planId={planId}",
                arguments = listOf(navArgument("planId") { type = NavType.LongType; defaultValue = 0L })
            ) { entry ->
                val planId = entry.arguments?.getLong("planId") ?: 0L
                CardToneScope(CardTone.Blue) { StudyPlanEditScreen(container, navController, planId) }
            }
            exclusiveComposable(navController, 
                route = "${Routes.STUDY_RECORDS}?planId={planId}&new={new}&category={category}",
                arguments = listOf(
                    navArgument("planId") { type = NavType.LongType; defaultValue = 0L },
                    // 「进来就打开记录表单」：首页那三个快捷操作里的「记录学习」走它。
                    // 用路由参数而不是全局状态：全局那份会在返回时残留，表现为「退回来又弹一次表单」。
                    //
                    // ⚠️ 类型**必须是 String 不能是 BoolType**：`NavType.BoolType` 只认字面量
                    // `true`/`false`，传 `1` 会被解析成 false（实测：表单不弹，页面正常打开，
                    // 一点报错都没有）。用 "1" 作哨兵最不容易踩这种坑。
                    navArgument("new") { defaultValue = "" },
                    // 统计页点某个分类钻取过来时带它；导航框架会自己解一次 URL 编码
                    navArgument("category") { defaultValue = "" }
                )
            ) { entry ->
                val planId = entry.arguments?.getLong("planId") ?: 0L
                val openNew = entry.arguments?.getString("new") == "1"
                val category = entry.arguments?.getString("category").orEmpty()
                CardToneScope(CardTone.Blue) { StudyRecordScreen(container, navController, planId, openNew, category) }
            }
            exclusiveComposable(navController, Routes.STUDY_TIMER) {
                CardToneScope(CardTone.Blue) { StudyTimerScreen(container, navController) }
            }
            exclusiveComposable(navController, Routes.STUDY_STATS) {
                CardToneScope(CardTone.Blue) { StudyStatsScreen(container, navController) }
            }
            exclusiveComposable(navController, Routes.STUDY_REMINDER) {
                CardToneScope(CardTone.Blue) { StudyReminderScreen(container, navController) }
            }
        }

        }

        // 全 App **唯一**的操作反馈 host。和 NavHost 平级挂在内容槽里——
        // M3 的 Scaffold 会把内容槽的多个子项都放在同一个原点，所以它是**叠在页面之上**的一层：
        // 既不推动页面内容，二级页的返回栏也照旧在最顶上，胶囊浮在它上面。
        // ⚠️ 它是覆盖层但**不吃触摸**：这一层没有任何 pointerInput，事件会穿透到下面的 NavHost；
        // 只有胶囊自己挂了手势（向上滑 = 提前关掉）。
        EaseToastHost()
    }

    // 「记一笔」面板（首页）


    if (quickAddOpen) {
        AppBottomSheet(
            // 点面板外 / 系统返回：这两条关闭路径都得把加号复位，否则它会卡在 × 上
            onDismiss = {
                AddButtonState.set(false)
                quickAddOpen = false
            },
            sheetState = quickAddSheet,
            scrollable = true
        ) {
            if (currentRoute == Routes.PROFILE) {
                // 「我的」页没有日期概念，五个入口都是「现在记一笔」
                val progress by container.checkinProgress.collectAsStateWithLifecycle(
                    initialValue = com.healthdiary.app.data.CheckinProgress()
                )
                ProfileQuickPanel(
                    streakDays = progress.current,
                    checkedIn = todayCheckin?.hasLogged == true,
                    onBody = {
                        dismissQuickAdd()
                        navController.navigate(Routes.BODY) { launchSingleTop = true }
                    },
                    onExpense = {
                        dismissQuickAdd()
                        navController.navigate(Routes.EXPENSES) { launchSingleTop = true }
                    },
                    onWater = {
                        val d = quickAddDate
                        quickAddScope.launch {
                            container.repository.waterDao.insert(WaterLogEntity(date = d, amountMl = 250))
                            AddButtonState.set(false)
                            quickAddOpen = false
                        }
                        // 「撤销」走回调（不是阻塞等结果）：带按钮的提示停 4 秒，够点
                        EaseToast.showSuccess("已记录 +250 ml", actionLabel = "撤销") {
                            quickAddScope.launch {
                                // ⚠️ 撤销走仓库的 `deleteWater`（会写同步墓碑），不能直接删 DAO——
                                // 那样另一台设备下次同步会把它又传回来
                                container.repository.waterDao.observeByDate(d).first().lastOrNull()
                                    ?.let { container.repository.deleteWater(it) }
                            }
                        }
                    },
                    onChat = {
                        dismissQuickAdd()
                        navController.navigate(Routes.CHAT) { launchSingleTop = true }
                    },
                    onCheckin = {
                        quickAddScope.launch {
                            // 打卡**只对今天有效**：它是饮食记录的派生表，补不了历史
                            container.repository.checkInToday()
                            AddButtonState.set(false)
                            quickAddOpen = false
                            EaseToast.showSuccess("已打卡")
                        }
                    },
                    onClose = { dismissQuickAdd() }
                )
            } else {
            QuickAddPanel(
                onDiet = {
                    // 直接跳文字搜食记录页，不再二次弹窗选择餐次/方式
                    val d = quickAddDate
                    val meal = com.healthdiary.app.util.MealTime.at(DateUtils.nowMillis())
                    dismissQuickAdd {
                        navController.navigate(Routes.dietAdd(meal, d)) { launchSingleTop = true }
                    }
                },
                onWeight = {
                    val d = quickAddDate
                    dismissQuickAdd { quickWeightDate = d }
                },
                onWater = {
                    val d = quickAddDate
                    dismissQuickAdd { quickWaterDate = d }
                },
                onExercise = {
                    // 直达运动记录页，免二次操作
                    val d = quickAddDate
                    dismissQuickAdd {
                        navController.navigate(Routes.exerciseAdd(d)) { launchSingleTop = true }
                    }
                },
                onAi = {
                    dismissQuickAdd { navController.navigate(Routes.CHAT) { launchSingleTop = true } }
                },
                onExpense = {
                    dismissQuickAdd { navController.navigate(Routes.EXPENSES) { launchSingleTop = true } }
                },
                onSleep = {
                    dismissQuickAdd { navController.navigate(Routes.SLEEP) { launchSingleTop = true } }
                },
                onNote = {
                    val d = quickAddDate
                    dismissQuickAdd { navController.navigate(Routes.noteEdit(-1L, d)) { launchSingleTop = true } }
                },
                onAgenda = {
                    val d = quickAddDate
                    dismissQuickAdd { navController.navigate(Routes.agenda(d)) { launchSingleTop = true } }
                },
                onClose = { dismissQuickAdd() }
            )
            }
        }
    }

    }

    }

}

/** 选中态那枚小底块的尺寸。**只托住图标**，不是整格、也不是大胶囊 */
private val NavPillWidth = 44.dp
private val NavPillHeight = 30.dp

/**
 * 底部导航的一格。**没有文字、没有圆点**，只有一枚图标。
 *
 * 选中/未选中靠**三件事**一起表达（2026-10-11 重做时加了第三件）：
 * 1. 颜色：选中走主题的导航强调色、未选中 #8A94A8、220ms 渐变；
 * 2. 形状：选中用实心图标、未选中用线条图标；
 * 3. **一枚很小的柔和底块**：44×30 的圆角块，只罩住图标那一小块。
 *
 * ## 为什么加第 3 件，以及为什么它必须「小」
 *
 * 只有「变色 + 换实心图标」时，选中项在余光里几乎认不出来——五个图标里你得**逐个比对形状**
 * 才知道现在在哪儿。加一块底之后「在哪儿」变成一眼的事。
 *
 * ⚠️ 但它**必须小**：整格铺底会变成「大胶囊选中块」，那是另一个 App 的语汇；
 * 而且五个 Tab 各占 1/5 宽，整格铺底会让导航栏看起来是五块方砖拼起来的。
 * 这里只给 44×30 —— 比图标大一圈，四周留得住气。
 *
 * 切换时另加一个「1.0 → 1.08 → 1.0」的小弹跳（幅度 8%），首次组合不播——
 * 否则冷启动时首页图标会无端弹一下。
 */
@Composable
private fun RowScope.NavTabItem(
    item: NavItem,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tokens = LocalEaseTokens.current
    // 选中色：优先用主题给的（纸感是金棕），没有就用导航自己那支蓝
    val selectedColor = tokens.navSelectedColor ?: NavSelectedBlue
    val tint by animateColorAsState(
        targetValue = if (selected) selectedColor
        else if (LocalDarkTheme.current) NavUnselectedGrayDark else NavUnselectedGray,
        animationSpec = tween(NAV_COLOR_ANIM_MS),
        label = "navTint"
    )
    // 底块：**淡入淡出 + 轻微放大**，而不是滑来滑去。
    // 滑动指示块（像 SegmentedTabs 那样）在底栏这种「五个等宽格」的场合很好看，
    // 但它会把注意力引到「块在移动」上；这里要的是「我在这」。
    //
    // ⚠️ 2026-10-11 两种底：
    // - `navItemSelectedFill` 非空（**只有液态玻璃**给）→ 直接用它，那本身就是一块
    //   半透明白 = 磨砂选中块，再压一层透明度反而看不见了；
    // - 其余主题 → 主色兑 10%（浅色）/ 18%（深色）。
    val pillOverride = tokens.navItemSelectedFill
    val darkNow = LocalDarkTheme.current
    val pillFill = pillOverride
        ?: MaterialTheme.colorScheme.primary.copy(alpha = if (darkNow) 0.18f else 0.10f)
    val pillShape = RoundedCornerShape(NavPillHeight / 2)
    val pillAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(NAV_COLOR_ANIM_MS),
        label = "navPillAlpha"
    )
    val pillScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.72f,
        animationSpec = tween(NAV_COLOR_ANIM_MS),
        label = "navPillScale"
    )

    val bounce = remember { Animatable(1f) }
    var firstRun by remember { mutableStateOf(true) }
    LaunchedEffect(selected) {
        if (firstRun) { firstRun = false; return@LaunchedEffect }
        if (selected) {
            bounce.snapTo(1f)
            bounce.animateTo(1.08f, tween(durationMillis = 110))
            bounce.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        } else {
            bounce.snapTo(1f)
        }
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = tween(110),
        label = "navIconScale"
    )
    Box(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        // 选中底块。和图标**共用一个中心**，所以两者叠在同一个 Box 的对齐点上
        Box(
            Modifier
                .size(NavPillWidth, NavPillHeight)
                .graphicsLayer {
                    alpha = pillAlpha
                    scaleX = pillScale
                    scaleY = pillScale
                }
                .clip(pillShape)
                // 底色带 alpha 是刻意的：这是**一块柔和的强调**，不是实体块。
                // 10% 在浅色下刚好「看得出来但说不出是什么」，深色下要更亮一档才看得见
                .background(pillFill)
                // 给了 `navItemSelectedFill` 的主题（玻璃）再加一圈**白色高光边** ——
                // 这是玻璃语汇里最关键的一笔：边缘发亮才是玻璃，暗边会读成塑料
                .then(
                    if (pillOverride != null) {
                        Modifier.border(1.dp, Color.White.copy(alpha = 0.85f), pillShape)
                    } else {
                        Modifier
                    }
                )
        )
        Icon(
            glyph = if (selected) item.filledIcon else item.icon,
            contentDescription = stringResource(item.labelRes),
            tint = tint,
            modifier = Modifier
                .size(NavIconSize)
                .graphicsLayer {
                    val sc = pressScale * bounce.value
                    scaleX = sc
                    scaleY = sc
                }
        )
    }
}

