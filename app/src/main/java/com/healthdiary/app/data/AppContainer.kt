package com.healthdiary.app.data

import android.content.Context
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.healthdiary.app.BuildConfig
import com.healthdiary.app.data.ai.AiClientConfig
import com.healthdiary.app.data.ai.AiProviders
import com.healthdiary.app.data.ai.ScanModelChoice
import com.healthdiary.app.data.energy.EnergyService
import com.healthdiary.app.data.entity.AgendaReminderEntity
import com.healthdiary.app.data.entity.AgendaTaskEntity
import com.healthdiary.app.data.foodscan.AiFoodScanner
import com.healthdiary.app.data.foodscan.FoodScanner
import com.healthdiary.app.data.nutrition.AssetNutritionDb
import com.healthdiary.app.data.nutrition.NutritionDb
import com.healthdiary.app.data.nutrition.OverrideNutritionDb
import com.healthdiary.app.data.nutrition.source.NutritionSourceStore
import com.healthdiary.app.data.nutrition.source.UnifiedNutritionEngine
import com.healthdiary.app.data.vision.VolcVisionClient
import com.healthdiary.app.util.BackupManager
import com.healthdiary.app.ui.notify.AgendaReminder
import com.healthdiary.app.ui.notify.notificationKey
import com.healthdiary.app.ui.theme.MemberSkin
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.AgendaPlan
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.delay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 手动依赖注入容器（单机单用户 App，不引入 Hilt 等框架） */
class AppContainer(context: Context) {
    /** 给提醒调度用的 application context（AlarmManager / 通知都要它） */
    val appContext = context.applicationContext
    init { com.healthdiary.app.data.fonts.BundledFonts.restoreShareFonts(appContext) }

    /**
     * 冷启动首帧要用的那几项设置的**同步快照**。
     *
     * 在 Application 建容器时读一次（**早于任何 Activity**），`MainActivity` 和
     * 首页都从这里取，不再各读一遍。同步读的理由见 [BootSnapshot] 的类注释。
     */
    val boot: BootSnapshot.Value = BootSnapshot.read(appContext)
    private val database = AppDatabase.build(appContext)
    fun startXiaoyiCareSync() {
        appScope.launch {
            combine(settingsStore.xiaoyiCareEnabled, settingsStore.localOwner) { on, email ->
                com.healthdiary.app.ui.notify.CareConfig(on, email)
            }.combine(settingsStore.planMealTimesFlow.distinctUntilChanged()) { config, _ -> config }
                .collect { com.healthdiary.app.ui.notify.XiaoyiCare.sync(appContext, it) }
        }
    }
    val xiaoyiCareNotice = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    suspend fun queueXiaoyiCare(uid: String, text: String, now: Long): Boolean {
        val fresh=com.healthdiary.app.ui.notify.XiaoyiCare.enqueue(database, uid, text, now)
        if(fresh) xiaoyiCareNotice.value=text
        return fresh
    }

    val repository: HealthRepository = HealthRepository(database, editAllowed = { !readOnly.value })
    val settingsStore: SettingsStore = SettingsStore(appContext)

    init {
        repository.onTodayMealRecorded = { mealType ->
            if (mealType in listOf("breakfast", "lunch", "dinner")) {
                appScope.launch(Dispatchers.IO) {
                    if (settingsStore.postMealSugarAutoPrompt.first()) {
                        val label = com.healthdiary.app.util.MealType.label(mealType)
                        com.healthdiary.app.ui.notify.PostMealSugarReminder.schedule(appContext, settingsStore, label)
                    }
                }
            }
        }
    }
    internal val checkinProgress = combine(repository.checkinDao.observeAll(), settingsStore.accountAchievements) { records, carryover ->
        carryover.regularCheckinProgress(records, DateUtils.today())
    }
    internal val gymCheckinProgress = combine(repository.gymDates, settingsStore.accountAchievements) { dates, carryover ->
        carryover.gymCheckinProgress(dates, DateUtils.today())
    }

    internal fun startBackgroundNotifications() {
        appScope.launch { com.healthdiary.app.ui.notify.PaymentCaptureNotifications.prepare(appContext) }
        appScope.launch(Dispatchers.IO) {
            com.healthdiary.app.ui.notify.PostMealSugarReminder.restoreIfPending(appContext, settingsStore)
        }
    }

    val paymentCapture by lazy { com.healthdiary.app.data.payments.PaymentCaptureStore(appContext) }
    val paymentLedger by lazy { com.healthdiary.app.data.payments.PaymentLedger(database, settingsStore, paymentCapture) }
    val dailyActivityCapture by lazy { com.healthdiary.app.data.activity.DailyActivityCaptureStore(appContext) }
    val dailyActivityRecorder by lazy { com.healthdiary.app.data.activity.DailyActivityCapture(database, settingsStore, dailyActivityCapture) }
    val expenseExchangeRates: ExpenseExchangeRates by lazy { ExpenseExchangeRates(appContext) }
    val eatingWindow by lazy { com.healthdiary.app.data.fasting.EatingWindowStore(appContext) }
    private val exactAlarmRevision = kotlinx.coroutines.flow.MutableStateFlow(0L)

    fun refreshReminderAlarms() {
        exactAlarmRevision.value++
        syncStudyRemindersOnce()
        if (com.healthdiary.app.BuildConfig.LIFE_COMPANION_ENABLED) com.healthdiary.app.ui.life.LifeCompanion.refresh(appContext)
    }

    fun startEatingWindowSync() {
        appScope.launch {
            val schedule = settingsStore.localOwner.distinctUntilChanged()
                .flatMapLatest { email -> eatingWindow.observe(email).map { email to it } }
            combine(schedule, exactAlarmRevision) { value, _ -> value }
                .collect { (email, window) -> com.healthdiary.app.ui.notify.EatingWindowReminder.sync(appContext,email,window) }
        }
    }

    /**
     * 热量账的唯一入口（全天总消耗 / 摄入 / 缺口 / 目标摄入 / 还可吃 / 日常活动 / 专项运动 / 步数）。
     * 口径本体在 `util/DailyEnergy.kt`。**页面不要自己再拼公式**——首页、运动页、热量详情页、
     * 周报月报、报表、AI 摘要都从这一个服务取数，见 [EnergyService] 的类注释。
     */
    val energy: EnergyService = EnergyService(repository, settingsStore)

    /**
     * 「知行」学习模块的数据入口。**独立仓库**：学习数据和饮食/运动/体重没有任何交集
     * （需求要求学习时长不进运动统计），见 [StudyRepository] 的类注释。
     */
    val study: StudyRepository = StudyRepository(database)

    val chatRecords = com.healthdiary.app.data.record.ChatRecordCommitter(database,
        com.healthdiary.app.data.record.RecordDraftWriter(repository, settingsStore, study))

    val backupManager: BackupManager = BackupManager(database, settingsStore)
    val avatarStore: BackgroundStore = BackgroundStore(appContext, "avatar_custom")            // 个人头像槽位（本地存储）

    // 拍照识别：可插拔的图片识别服务 + 内置营养库（换模型/后端/营养源只改这里）
    // 用 scanClientConfigOnce：识别页可以单独指定模型，不影响 AI 建议/报表用的全局模型
    val foodScanner: FoodScanner by lazy {
        AiFoodScanner(configProvider = { scanClientConfigOnce() })
    }
    // 营养库：用户成分表校正优先 → 内置 assets 兜底（校正立即对识别/查询生效）
    val nutritionDb: NutritionDb by lazy {
        OverrideNutritionDb(repository.foodOverrideDao, AssetNutritionDb(appContext))
    }

    /**
     * 第三方营养数据源的配置（Key 密文 / 开关 / 上次测试结果 / 查询缓存）。独立的 DataStore。
     * 设置页和识别流程共用这**唯一一个**实例 —— 两处各 new 一个会各读各的缓存。
     */
    val nutritionSources: NutritionSourceStore by lazy { NutritionSourceStore(appContext) }

    /**
     * 统一营养数据引擎：薄荷健康 → 本地库 → USDA → 缓存。
     * 识别流程通过它取营养值。**引擎只回答「这个菜名每 100g 是多少、哪来的」，不落库** ——
     * 写记录仍是既有流程的事（见 `ScanFoodViewModel` 的 toDraft / confirm）。
     */
    val nutritionEngine: UnifiedNutritionEngine by lazy {
        UnifiedNutritionEngine(nutritionDb, nutritionSources)
    }

    /** 当前 AI 客户端配置：App 内「设置→AI 服务」填写的运行时配置优先，空回落 local.properties→BuildConfig */
    suspend fun aiClientConfigOnce(): AiClientConfig {
        val p = settingsStore.aiRuntimePrefs()
        return AiClientConfig(
            provider = p.provider,
            apiKey = if (AiProviders.removedPreset(p.provider, p.model)) "" else p.apiKey.ifBlank { BuildConfig.AI_API_KEY },
            baseUrl = p.baseUrl.ifBlank { BuildConfig.AI_BASE_URL },
            model = p.model.ifBlank { BuildConfig.AI_MODEL }
        )
    }

    /**
     * 识别页可选的全部视觉模型（跨服务商），并标注哪些「有 Key 可用」。
     * 一家 Key 都没配时，当前生效的那家也算可用（它可能来自 local.properties 的 BuildConfig）。
     */
    suspend fun scanModelChoicesOnce(): List<ScanModelChoice> {
        val prefs = settingsStore.aiRuntimePrefs()
        val keys = settingsStore.aiKeysMap().toMutableMap()
        if (prefs.provider.isNotBlank() && prefs.apiKey.isNotBlank()) {
            keys.putIfAbsent(prefs.provider, prefs.apiKey)
        }
        return AiProviders.scanModelChoices { pid ->
            pid == prefs.provider || !keys[pid].isNullOrBlank()
        }
    }

    /** 当前识别用的配置摘要，供识别页显示「现在用的是哪个模型」 */
    suspend fun scanModelLabelOnce(): String {
        val choice = settingsStore.scanModelChoice()
        val parsed = ScanModelChoice.parse(choice)
            ?: return settingsStore.aiRuntimePrefs().let { p ->
                if (p.provider.isBlank() && p.model.isBlank()) "跟随设置" else "跟随设置 · ${p.model.ifBlank { "默认" }}"
            }
        val preset = AiProviders.byId(parsed.first)
        val canonical = AiProviders.canonicalModelId(parsed.first, parsed.second)
        val opt = AiProviders.modelOptions(parsed.first).firstOrNull { it.id == canonical }
        return "${preset?.label ?: parsed.first} · ${opt?.label ?: canonical}"
    }

    /**
     * 识别用配置：识别页选了模型就用它（含该服务商自己的 Key 与 Base），
     * 否则回落 [aiClientConfigOnce]。
     *
     * **选的服务商没配 Key 时一律回落到全局配置**——宁可静默用回原来能跑的那个，
     * 也不要发一个必然 401 的请求，那只会让用户看到「Key 被拒绝」而不知道为什么。
     */
    suspend fun scanClientConfigOnce(): AiClientConfig {
        val fallback = aiClientConfigOnce()
        val parsed = ScanModelChoice.parse(settingsStore.scanModelChoice()) ?: return fallback
        val pid = parsed.first
        val model = AiProviders.canonicalModelId(pid, parsed.second)
        if (AiProviders.removedPreset(pid, model)) return fallback
        val preset = AiProviders.byId(pid) ?: return fallback

        val prefs = settingsStore.aiRuntimePrefs()
        val key = settingsStore.aiKeysMap()[pid]?.takeIf { it.isNotBlank() }
            ?: prefs.apiKey.takeIf { it.isNotBlank() && pid == prefs.provider }
            ?: BuildConfig.AI_API_KEY.takeIf { it.isNotBlank() && pid == prefs.provider }
            ?: return fallback

        val base = prefs.baseUrl.takeIf { pid == prefs.provider && it.isNotBlank() } ?: preset.baseUrl
        return AiClientConfig(provider = pid, apiKey = key, baseUrl = base, model = model)
    }

    /**
     * 抠图偏好快照：本地/云端的 AK/SK、分割模式，以及「云端分割优先」开关。
     * 一次读齐交给 [com.healthdiary.app.util.Cutout.run] 决定走哪条链路，
     * 避免调用方连读两次 DataStore。未配置 AK/SK 时开关即使打开也会回退本地。
     */
    suspend fun cutoutPrefsOnce(): CutoutPrefs = settingsStore.cutoutPrefs()


    /**
     * 知行的学习提醒：**进程一起来就按库里当前启用的配置重排一遍**。
     *
     * 为什么每次启动都要重排：AlarmManager 里的闹钟在**重启、强制停止、清后台**之后
     * 就没了。只在下设置那一刻排一次的话，用户第二天早上重启手机，提醒就再也不响了 ——
     * 而这种「设置看起来还开着、其实永远不会响」是最难查的一类。
     *
     * 只做一次（不是常驻流）：配置改的时候由 `StudyReminderViewModel` 自己再排。
     */
    fun syncStudyRemindersOnce() {
        appScope.launch {
            runCatching {
                val enabled = study.enabledReminders()
                com.healthdiary.app.ui.notify.StudyReminder.sync(appContext, enabled, study.allPlansOnce())
            }
        }
    }


    /** 报表 AI 解读与画像在自在与相伴下均可用（配置好 AI Key 即可）。 */
    internal suspend fun canGenerateMemberReports(): Boolean = true


    internal suspend fun checkInForRewards(): Int {
        repository.requireEditableRecords()
        val day = java.time.LocalDate.now()
        repository.checkInToday(day.toString())
        return 0
    }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    internal val homeContentVisibility: StateFlow<HomeContentVisibility?> = settingsStore.homeContentVisibility
        .stateIn(appScope, SharingStarted.Eagerly, null)

    internal val activeMemberSkin = kotlinx.coroutines.flow.MutableStateFlow(MemberSkin.XIAOYI)

    val activityRingsCompact: StateFlow<Boolean?> = settingsStore.activityRingsCompact
        .stateIn(appScope, SharingStarted.Eagerly, null)

    fun setActivityRingsCompact(compact: Boolean) {
        appScope.launch {
            try {
                settingsStore.setActivityRingsCompact(compact)
            } catch (_: java.io.IOException) {
                com.healthdiary.app.ui.components.EaseToast.showError("三环状态未保存 · 请重试")
            }
        }
    }

    data class AvatarPreview(val image: ImageBitmap?)

    // Both screens keep the last decoded avatar across navigation.
    // 头像裁剪输出为 1200×1200 PNG；这里按原分辨率解码（仅超大原图按像素上限安全缩放），避免缩略采样把高分屏与放大预览压糊。
    val avatarPreview: StateFlow<AvatarPreview?> = settingsStore.customAvatarVersion
        .distinctUntilChanged()
        .map { version -> AvatarPreview(version?.let { avatarStore.decode(maxPixels = 1_600_000L)?.asImageBitmap() }) }
        .stateIn(appScope, SharingStarted.Eagerly, null)

    /** App lifetime write: navigating away cannot cancel acknowledgement persistence. */
    fun viewReminder(event: ReminderEvent, onFailed: () -> Unit = {}, onViewed: () -> Unit) {
        appScope.launch {
            try {
                settingsStore.updateReminder(event, view = true)
                kotlinx.coroutines.withContext(Dispatchers.Main) { onViewed() }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e
            } catch (e: Exception) {
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    onFailed()
                    com.healthdiary.app.ui.components.EaseToast.showError("提醒状态未保存 · 请重试")
                }
            }
        }
    }

    /** Undo survives the quick-record sheet being dismissed and deletes its exact synced row. */
    fun undoWaterRecord(record: com.healthdiary.app.data.entity.WaterLogEntity) {
        appScope.launch { repository.deleteWater(record) }
    }

    /** Observe and schedule upcoming reminders independently of whether an agenda screen is open. */
    private val reminderSyncStarted = java.util.concurrent.atomic.AtomicBoolean(false)
    fun startReminderSync() {
        if (!reminderSyncStarted.compareAndSet(false, true)) return
        appScope.launch {
            // ⚠️ 日期**必须在每轮收集时重取**，不能在建成流的时候定死一次。
            //
            // 定死的话，App 跨过零点还活着时它仍在盯「昨天」的行 ——
            // 昨天那些行的触发时刻全部落在过去，被 `at <= now` 一条条跳过，
            // **结果是排不出任何 alarm**。症状就是「昨天还响，今天彻底不响了」，
            // 而且和「后台被杀」长得一模一样，极容易查错方向。
            //
            // 一分钟轮询一次：跨零点最多迟一分钟，代价可以忽略。
            val agendaSchedule = flow {
                while (true) {
                    emit(DateUtils.today())
                    delay(60_000)
                }
            }.distinctUntilChanged().flatMapLatest(::agendaReminderSchedule).distinctUntilChanged()
            combine(agendaSchedule, exactAlarmRevision) { schedule, _ -> schedule }.collect(::applyAgendaSchedule)
        }
    }

    internal suspend fun syncAgendaRemindersNow() {
        applyAgendaSchedule(agendaReminderSchedule(DateUtils.today()).first())
    }

    private fun agendaReminderSchedule(today: String): kotlinx.coroutines.flow.Flow<Pair<List<AgendaReminderEntity>, List<AgendaReminder.Item>>?> {
        val dates = (0 until 8).map { DateUtils.addDays(today, it) }
        val automatic = combine(dates.take(2).map { autoSpecFor(repository, settingsStore, it) }) { specs ->
            specs.flatMap { it.seeds }
        }
        return combine(
            repository.agendaReminderDao.observeAll(),
            repository.agendaTaskDao.observeTasks(),
            automatic,
            combine(settingsStore.reminderEnabled, localReadOnly) { enabled, readOnly -> enabled && !readOnly }
        ) { reminders, tasks, seeds, enabled ->
            if (!enabled || reminders.isEmpty()) return@combine null
            val keys = reminders.mapTo(HashSet()) { it.key }
            val activeSeeds = (seeds.filterNot { it.refKey.startsWith(AgendaTaskEntity.PREFIX) } +
                dates.flatMap { date -> tasks.mapNotNull { it.seed(date) } })
                .filter { "d:${it.refKey}" in keys }
            repository.ensureAgendaSeeded(activeSeeds)
            Triple(reminders, keys, activeSeeds.mapTo(HashSet()) { it.date to it.refKey })
        }.flatMapLatest { schedule ->
            if (schedule == null) flowOf(null)
            else {
                val (reminders, keys, active) = schedule
                repository.agendaItemDao.observeByRange(dates.first(), dates.last()).map { rows ->
                    reminders to rows.mapNotNull { row ->
                        val custom = row.source == AgendaPlan.SOURCE_CUSTOM
                        val key = if (custom) "c:${row.id}" else "d:${row.refKey}"
                        if (row.hidden != 0 || row.done != 0 || key !in keys ||
                            (!custom && (row.date to row.refKey) !in active)) null
                        else AgendaReminder.Item(key, row.date, row.timeHhmm, row.title, row.note, row.type)
                    }
                }
            }
        }
    }

    private fun applyAgendaSchedule(schedule: Pair<List<AgendaReminderEntity>, List<AgendaReminder.Item>>?) {
        if (schedule == null) AgendaReminder.cancelAll(appContext)
        else AgendaReminder.sync(appContext, schedule.first, schedule.second)
    }

    /**
     * 通知栏的联动：**用户把某条行程做完了，就把对应的通知撤掉**。
     *
     * ## 为什么单独一条 Flow
     *
     * [startReminderSync] 盯的是「排期」（`agenda_item` + `agenda_reminder`），
     * 而完成状态是**推导出来的**——看运动计划打卡、`body_record`、`checkin_record`。
     * 那三张表里任何一张变了，`agenda_item` 这一行都纹丝不动，
     * 所以排期那条 Flow 根本不会被唤醒。
     *
     * 表现如果不管：用户在行程页勾掉了「记录体重」，通知栏上那条「07:00 记录体重」
     * 还挂着 —— 而且点进去再勾一次也还是撤不掉。
     *
     * ## 为什么复用 agendaFlow
     *
     * 它已经被首页那张卡和行程页共用，「这条做完了没有」只有这一个定义。
     * 这里再写一套「查三张表」的判断，两边迟早对不上（而且不会报错）。
     */
    private val reminderDismissStarted = java.util.concurrent.atomic.AtomicBoolean(false)
    fun startAgendaNotificationDismiss() {
        if (!reminderDismissStarted.compareAndSet(false, true)) return
        appScope.launch {
            // 跨零点要重取日期，理由同 [startReminderSync] 里那段注释
            flow {
                while (true) {
                    emit(DateUtils.today())
                    delay(60_000)
                }
            }.distinctUntilChanged().flatMapLatest { today ->
                combine(
                    agendaFlow(repository, settingsStore, flowOf(today)),
                    repository.agendaReminderDao.observeAll()
                ) { entries, reminders -> today to Pair(entries, reminders) }
            }.collect { (today, data) ->
                val (entries, reminders) = data
                // 只处理**设了提醒**的那些：没设提醒的行程本来就没有通知可撤
                val keys = reminders.mapTo(HashSet()) { it.key }
                entries.filter { it.done }.forEach { e ->
                    val key = e.notificationKey()
                    if (key in keys) AgendaReminder.cancelItem(appContext, key, today)
                }
            }
        }
    }

    init {
        // 食物的个人默认单位（份数/克数换算）。同步读一次进内存 ——
        // 放到首次用的时候再读，录入弹窗会先渲染成内置默认值再跳一下
        FoodUnitStore.init(appContext)
        // 首次启动写入内置食物库与运动模板。
        appScope.launch {
            repository.seedIfEmpty()
            // 老库补齐新增的内置食物（幂等）。必须在 seedIfEmpty 之后：那个只在空库时灌，
            // 升级上来的用户拿不到新条目
            repository.seedMissingBuiltInFoods()
            repository.expenseCategoryDao.ensurePresets()
            // 喝水快捷槽位同理（MIGRATION_23_24 只管老库升级）
            repository.seedDrinkShortcutsIfEmpty()
            // 周期记录的症状标签同理（MIGRATION_28_29 只管老库升级）
            repository.seedPeriodSymptomsIfEmpty()
        }
    }

    /**
     * 隐私模块的解锁状态。
     *
     * **只活在进程内存里**——不落盘、不进 DataStore、不进备份：进程被系统回收后
     * 再进来必须重新验证，这正是隐私模块想要的语义。所以它刻意不放进 `SettingsStore`。
     */
    val privacyUnlock: PrivacyUnlockState = PrivacyUnlockState()

    /**
     * 只读态：本机这份数据属于某个账号，但现在**没有以它的身份登录**。
     *
     * 两种情况会进只读——
     * - 用户主动「退出登录」：数据按约定保留在本机，但不再属于当前会话
     * - 登录了**另一个**账号：本机数据是上一个账号的，不属于现在登录的人
     *
     * 为什么由这三个值**派生**、而不是单独存一个布尔位：单独存就会有第二个真相来源，
     * 迟早和实际状态对不上（退出登录改了它、换账号忘了改它……）。派生出来的永远一致。
     *
     * ⚠️ 归属是 [DataOwner.Guest]（从没登录过）时**不是**只读——那是正常的游客模式，
     * 用户可以随便记。
     */
    internal val localReadOnly = kotlinx.coroutines.flow.flowOf(false)
    val readOnly: StateFlow<Boolean> = kotlinx.coroutines.flow.MutableStateFlow(false)
}

/**
 * 隐私模块的解锁时刻，**按模块分开记**（系统启动后的毫秒数）。
 *
 * ⚠️ 以前这里只有一个 `intimacyUnlockedAt`。加第二个隐私模块（周期记录）时若沿用它，
 * 会出现「在亲密记录里验证过，120 秒内直接进周期记录就不用再验证」——
 * 两个模块的内容彼此露给对方，是个实打实的安全洞。
 *
 * ⚠️ [markUnlocked] / [isFresh] 的 `scope` **刻意不给默认值**：
 * 强制每个调用点显式选边，将来加第三个隐私模块时不会「默认继承」某一个模块的宽限期。
 */
class PrivacyUnlockState {
    private val unlockedAt = java.util.concurrent.ConcurrentHashMap<String, Long>()

    fun clear(scope: String) { unlockedAt.remove(scope) }

    fun markUnlocked(scope: String) {
        unlockedAt[scope] = android.os.SystemClock.elapsedRealtime()
    }

    /** 宽限期内视为已解锁，避免「主页 → 统计」连着弹两次验证（**同一个模块内**） */
    fun isFresh(scope: String, graceMs: Long = GRACE_MS): Boolean {
        val at = unlockedAt[scope] ?: return false
        return android.os.SystemClock.elapsedRealtime() - at < graceMs
    }

    companion object {
        const val GRACE_MS = 120_000L
    }
}
