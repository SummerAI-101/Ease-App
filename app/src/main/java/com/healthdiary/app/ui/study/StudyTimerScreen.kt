package com.healthdiary.app.ui.study

import com.healthdiary.app.ui.icons.EaseIcons
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.StudyPlanEntity
import com.healthdiary.app.data.entity.StudyTimerEntity
import com.healthdiary.app.ui.components.AppChip
import com.healthdiary.app.ui.components.ConfirmDialog
import com.healthdiary.app.ui.components.SheetChipGap
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.StudyCategory
import com.healthdiary.app.ui.components.EaseToast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 学习计时器。
 *
 * ## 时长是算出来的，界面只是它的一个视图
 *
 * 秒表每秒重画的那个数字，来自 `StudyRepository.effectiveMs(库里那一行, now)` ——
 * 而库里那一行是**持久化**的（开始时刻 + 已结算时长 + 本段恢复时刻）。
 * 所以：退到后台、切页面、进程被杀再回来，时长都还是对的；
 * 「每秒给计数器 +1」那种写法一掉帧就会越走越慢，最后记下来的和真实学习时间对不上。
 *
 * ## 一次只允许有一个
 *
 * 库里那张表是**单行**的（`id = 1`），`startTimer` 遇到没保存过的旧计时会原样返回它。
 * 所以「再点一次开始」是恢复，不是新开一个。
 */
class StudyTimerViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.study

    val timer: StateFlow<StudyTimerEntity?> =
        repo.timer.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val plans: StateFlow<List<StudyPlanEntity>> =
        repo.plans.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * 结束计时时弹出的那个记录表单要用它。
     *
     * 以前这里给的是 `emptyList()` —— 结果是「计时结束」这条路上分类胶囊一个都没有，
     * 而从记录页手动记的那条却有。两条路走的是同一个表单，选项就不该不一样。
     */
    val categories: StateFlow<List<String>> =
        container.settingsStore.studyCategories
            .map { custom -> (StudyCategory.presets + custom).distinct() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudyCategory.presets)

    /**
     * 计时启动 / 暂停 / 继续 / 丢弃。
     *
     * ⚠️ 这四处原来都是 `runCatching { ... }` —— **结果被整个丢掉**：
     * 写库失败时界面没有任何反应，用户以为点上了。现在统一回告，
     * 由页面决定是弹提示还是别退页（[discard] 失败时绝不能 pop，
     * 否则用户以为计时丢了、其实它还在库里跑）。
     */
    private fun timerWrite(onResult: ((Boolean, String?) -> Unit)?, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                onResult?.invoke(true, null)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                onResult?.invoke(false, t.message ?: "操作失败 · 请重试")
            }
        }
    }

    fun start(planId: Long, title: String, onResult: ((Boolean, String?) -> Unit)? = null) =
        timerWrite(onResult) { repo.startTimer(planId, title) }

    fun pause(onResult: ((Boolean, String?) -> Unit)? = null) =
        timerWrite(onResult) { repo.pauseTimer() }

    fun resume(onResult: ((Boolean, String?) -> Unit)? = null) =
        timerWrite(onResult) { repo.resumeTimer() }

    fun discard(onResult: ((Boolean, String?) -> Unit)? = null) =
        timerWrite(onResult) { repo.discardTimer() }

    /**
     * 结束并保存。失败原因回给记录表单（**不关表单、不清计时**）。
     *
     * 转给 [finishStudyTimer] —— 首页那颗「结束学习」走的是同一个实现。
     */
    fun finish(
        content: String,
        chapter: String,
        note: String,
        onResult: (Boolean, String?) -> Unit
    ) = finishStudyTimer(repo, viewModelScope, content, chapter, note, onResult)

    fun effectiveMinutes(timer: StudyTimerEntity?, now: Long): Int =
        (repo.effectiveSeconds(timer, now) / 60L).toInt()

    /** 秒数口径见 [StudyRepository.effectiveSeconds]（定义只有那一处） */
    fun effectiveSeconds(timer: StudyTimerEntity?, now: Long): Long =
        repo.effectiveSeconds(timer, now)
}

/**
 * 学习计时页。
 *
 * 整体垂直居中、充足留白：任务名 → 环形计时（环内是时分秒 + 开始时刻）→
 * 【暂停/继续】圆钮 + 【结束学习】胶囊 → 最底部弱化的「丢掉这次计时」。
 *
 * 首页那块面板已经能完成同一套操作（见 [StudyTimerPanel]），这一页是它的**详情视图**。
 */
@Composable
fun StudyTimerScreen(container: AppContainer, navController: NavController) {
    val vm: StudyTimerViewModel = viewModel { StudyTimerViewModel(container) }
    val timer by vm.timer.collectAsStateWithLifecycle()
    val plans by vm.plans.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val p = studyPalette()

    val now = rememberTimerNow(timer)
    var finishing by remember { mutableStateOf(false) }
    var discarding by remember { mutableStateOf(false) }
    var pickedPlanId by remember { mutableStateOf(0L) }

    val running = timer?.takeIf { it.saved == 0 && it.startedAt > 0 }
    val elapsedSeconds = vm.effectiveSeconds(running, now)
    val paused = running?.paused == 1

    // 关联计划今天的每日目标。0 = 自由学习 / 计划没设目标 → 环不谎报进度
    val targetMinutes = running?.planId
        ?.takeIf { it != 0L }
        ?.let { id -> plans.firstOrNull { it.id == id }?.dailyMinutes }
        ?: 0

    StudyPageScaffold {
        StudyTopBar("学习计时", onBack = { navController.popBackStack() })

        if (running == null) {
            IdleTimer(
                plans = plans,
                pickedPlanId = pickedPlanId,
                onPick = { pickedPlanId = it },
                onStart = {
                    val plan = plans.firstOrNull { it.id == pickedPlanId }
                    vm.start(pickedPlanId, plan?.name ?: "自由学习") { ok, msg ->
                        if (!ok) EaseToast.showError(msg ?: "计时启动失败 · 请重试")
                    }
                }
            )
            return@StudyPageScaffold
        }

        // ---- 计时中 / 已暂停 ----
        Column(
            Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(1f))

            Text(
                running.title.ifBlank { "自由学习" },
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = p.textPrimary,
                maxLines = 1
            )
            Spacer(Modifier.height(20.dp))

            StudyRing(
                size = 260.dp,
                progress = studyRingProgress(elapsedSeconds, targetMinutes),
                ringColor = when {
                    targetMinutes <= 0 -> p.accent.copy(alpha = 0.32f)
                    paused -> p.textTertiary
                    else -> p.accent
                }
            ) {
                Text(
                    clockText(elapsedSeconds),
                    style = clockTextStyle(48.sp, if (paused) p.textSecondary else p.accent),
                    maxLines = 1
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "${DateUtils.hhmm(running.startedAt)} 开始",
                    fontSize = 13.sp,
                    color = p.textTertiary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (targetMinutes > 0) "目标 ${targetMinutes} 分钟" else "未设目标",
                    fontSize = 12.sp,
                    color = p.textTertiary
                )
            }

            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!paused) {
                    BreathingDot(color = p.accent)
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    if (paused) "已暂停 · 暂停的时间不计入" else "学习中",
                    fontSize = 13.sp,
                    color = p.textSecondary
                )
            }

            Spacer(Modifier.height(32.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                StudyCircleButton(
                    icon = if (paused) EaseIcons.PlayArrow else EaseIcons.Pause,
                    highlighted = paused,
                    size = 52.dp,
                    onClick = {
                        val toResume = paused
                        val cb: (Boolean, String?) -> Unit = { ok, msg ->
                            if (!ok) EaseToast.showError(msg ?: "操作失败 · 请重试")
                        }
                        if (toResume) vm.resume(cb) else vm.pause(cb)
                    }
                )
                StudyPrimaryButton(
                    text = "结束学习",
                    onClick = { finishing = true },
                    modifier = Modifier.weight(1f),
                    height = 52.dp
                )
            }

            Spacer(Modifier.weight(1.15f))

            // 弱化的破坏性操作：整行都可点，触区 48dp
            Text(
                "不要了 · 丢掉这次计时",
                fontSize = 13.sp,
                color = p.textTertiary,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { discarding = true }
                    .padding(vertical = 15.dp)
            )
            Spacer(Modifier.navigationBarsPadding())
        }
    }

    if (finishing && running != null) {
        StudyRecordSheet(
            initial = null,
            presetMinutes = vm.effectiveMinutes(running, System.currentTimeMillis()),
            plans = plans,
            categories = categories,
            onSave = { record, cb ->
                // 计时结束走的是**同一个表单**，但落库走 finishTimer：
                // 它带着防重复保存的标记，并且会按实际时间区间做跨日拆分
                vm.finish(record.content, record.chapter, record.note) { ok, why -> cb(ok, why) }
            },
            onDismiss = { finishing = false }
        )
    }

    if (discarding) {
        ConfirmDialog(
            title = "丢掉这次计时？",
            message = "这次已经学了 ${vm.effectiveMinutes(running, System.currentTimeMillis())} 分钟，" +
                "丢掉之后不会留下任何学习记录",
            confirmText = "丢掉",
            danger = true,
            onConfirm = {
                discarding = false
                // 只有真丢了才退页：写库失败还 pop 的话，用户以为计时没了，
                // 其实它还在库里跑着，下次进来会看到「莫名其妙还在计时」
                vm.discard { ok, msg ->
                    if (ok) navController.popBackStack() else EaseToast.showError(msg ?: "操作失败 · 请重试")
                }
            },
            onDismiss = { discarding = false }
        )
    }
}

/** 还没开始时的那一屏：选一个计划（可不选）然后开始。同样垂直居中 */
@Composable
private fun IdleTimer(
    plans: List<StudyPlanEntity>,
    pickedPlanId: Long,
    onPick: (Long) -> Unit,
    onStart: () -> Unit
) {
    val p = studyPalette()
    Column(
        Modifier.fillMaxSize().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(1f))

        StudyRing(size = 200.dp, progress = 0f, ringColor = p.accent, empty = true) {
            Text("未在计时", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
            Spacer(Modifier.height(6.dp))
            Text("选一个任务 · 或直接自由学习", fontSize = 12.sp, color = p.textTertiary)
        }

        Spacer(Modifier.height(28.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = SheetChipGap,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppChip("自由学习", pickedPlanId == 0L, compact = true, onClick = { onPick(0L) })
            plans.filter { it.paused == 0 }.take(3).forEach { plan ->
                AppChip(plan.name.take(6), pickedPlanId == plan.id, compact = true, onClick = { onPick(plan.id) })
            }
        }

        Spacer(Modifier.height(24.dp))
        StudyPrimaryButton("开始学习", onStart)
        Spacer(Modifier.weight(1f))
    }
}
