package com.healthdiary.app.ui.period

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.ai.AiPrompts
import com.healthdiary.app.data.ai.AiRetry
import com.healthdiary.app.data.ai.OpenAiClient
import com.healthdiary.app.data.entity.PeriodRecordEntity
import com.healthdiary.app.data.entity.PeriodSymptomEntity
import com.healthdiary.app.data.entity.periodCrampOf
import com.healthdiary.app.data.entity.periodFlowLabel
import com.healthdiary.app.data.entity.periodMoodOf
import com.healthdiary.app.ui.components.DayMark
import com.healthdiary.app.ui.theme.PeriodCoral
import com.healthdiary.app.ui.theme.PeriodCoralSoft
import com.healthdiary.app.ui.theme.PeriodFertile
import com.healthdiary.app.ui.theme.PeriodOvulation
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.period.PeriodComment
import com.healthdiary.app.util.period.PeriodPrediction
import com.healthdiary.app.util.period.PeriodPredictor
import com.healthdiary.app.util.period.PeriodSpan
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * 日历主页要用的一整份状态。
 *
 * 做成一个 data class 而不是拆成四个 StateFlow：这四个字段来自**同一份记录**，
 * 拆开会让每加一次日历刷两遍预测。
 */
data class PeriodUiState(
    /** 日历查表：日期 → 该画什么。实际记录 / 预测经期 / 易孕期都在这里 */
    val marks: Map<String, DayMark> = emptyMap(),
    val prediction: PeriodPrediction = PeriodPrediction.InsufficientData(0, 4),
    val recordByDate: Map<String, PeriodRecordEntity> = emptyMap(),
    val symptomIdsByDate: Map<String, List<Long>> = emptyMap(),
    /** 推导出来的各段经期。AI 点评要据此算「经期第几天」 */
    val spans: List<PeriodSpan> = emptyList()
)

/**
 * 周期记录的月历主页。
 *
 * 与其它记录模块最大的不同：**这里的数据是「推导」出来的**。
 * 库里存的只是一天一条的 `period_record`，「一次经期」的起止、
 * 「平均周期多少天」「下次大概哪天」全部由 [PeriodPredictor] 现算（纯函数，有单测覆盖）。
 *
 * ⚠️ 这个模块的数据**不上传云端**（表里没有 uid），也**不在 `DataDigest` 的 AI 白名单里**。
 * 唯一可能外发的是「当前是否在经期」这一个布尔位，且要用户在设置里主动开启。
 */
class PeriodCalendarViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.repository

    /**
     * 会话开始时的「今天」。
     *
     * 刻意**只在构造时取一次**而不是每帧 `DateUtils.today()`：
     * 后者会让「今天」在跨零点的一瞬间变化，把整份预测和标记重算一遍，
     * 用户看到的是日历毫无缘由地闪一下。跨零点还开着的场景不值得为它付这个代价。
     */
    private val today = DateUtils.today()

    private val _monthAnchor = MutableStateFlow(DateUtils.startOfMonth(today))
    val monthAnchor: StateFlow<String> = _monthAnchor.asStateFlow()

    /** 症状标签字典（预置 + 用户自建） */
    val symptoms: StateFlow<List<PeriodSymptomEntity>> =
        repo.periodSymptomDao.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * 全量历史 + 全量症状关联，合成日历状态。
     *
     * 刻意取**全量**而不是当月切片：预测要跨年回溯（平均周期、异常值剔除都靠它），
     * 而这张表一天最多一条，十年也才 3650 行。
     */
    val uiState: StateFlow<PeriodUiState> =
        combine(
            repo.periodRecordDao.observeAll(),
            repo.periodRecordSymptomDao.observeAllRows(),
            container.settingsStore.periodCycleDays,
            container.settingsStore.periodPeriodDays
        ) { records, symptomRows, manualCycle, manualPeriod ->
            val dates = records.map { it.date }
            // 用户在设置页自报的值（0 = 跳过没填）。只在记录不足 3 个周期时生效，
            // 且预测结果会带上 fromManual 标记，界面据此说明「这是按你设置的算的」
            val prediction = PeriodPredictor.predict(
                dates = dates,
                today = today,
                fallbackCycleDays = manualCycle.takeIf { it > 0 },
                fallbackPeriodDays = manualPeriod.takeIf { it > 0 }
            )
            PeriodUiState(
                marks = buildMarks(dates, prediction),
                prediction = prediction,
                recordByDate = records.associateBy { it.date },
                symptomIdsByDate = symptomRows.groupBy({ it.date }, { it.symptomId }),
                spans = PeriodPredictor.groupIntoSpans(dates)
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PeriodUiState())

    fun setMonth(anchor: String) {
        _monthAnchor.value = DateUtils.startOfMonth(anchor)
    }

    /**
     * 日历上点一下：没标记过就标为经期日，已标记就取消。
     *
     * 走仓库而不是直接调 DAO——本模块**不同步**，所以仓库里那条删除路径
     * 刻意不写同步墓碑（见 [com.healthdiary.app.data.HealthRepository.clearPeriodDay]）。
     */
    fun toggleDay(date: String) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch {
            if (repo.periodRecordDao.getByDate(date) == null) repo.markPeriodDay(date)
            else repo.clearPeriodDay(date)
        }
    }

    /** 详情保存：经量 / 颜色 / 痛经程度 / 心情 / 备注 / 勾选的症状 */
    fun saveDetail(
        date: String,
        flowCode: String,
        colorCode: String,
        crampCode: String,
        moodCode: String?,
        note: String?,
        symptomIds: List<Long>
    ) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch {
            repo.upsertPeriod(date, flowCode, colorCode, crampCode, moodCode, note, symptomIds)
        }
    }

    /** 新增一个自定义症状标签。重名直接忽略，否则统计里会裂成两条 */
    fun addSymptom(name: String) {
        if (!repo.canEditRecords()) return
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val existing = repo.periodSymptomDao.getAll()
            if (existing.any { it.name == trimmed }) return@launch
            repo.periodSymptomDao.insert(
                PeriodSymptomEntity(
                    name = trimmed,
                    sortOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
                )
            )
        }
    }

    fun deleteSymptom(symptom: PeriodSymptomEntity) {
        if (!repo.canEditRecords()) return
        // 预置标签在 SQL 层就删不掉（`deleteCustom` 的谓词带 `isPreset = 0`），这里只是提前返回
        if (symptom.isPreset) return
        viewModelScope.launch { repo.periodSymptomDao.deleteCustom(symptom.id) }
    }

    // ------------------------------------------------------------------
    // AI 点评
    // ------------------------------------------------------------------

    private val _comment = MutableStateFlow<String?>(null)

    /** 选中日期的一句点评；null = 这天没有任何记录，不显示卡片 */
    val comment: StateFlow<String?> = _comment.asStateFlow()

    /**
     * 已经为「哪一天的哪一份内容」生成过。
     *
     * ⚠️ 必须带上记录内容的指纹，不能只记日期：用户在同一天里改了痛经程度，
     * 日期没变、缓存命中直接返回，文案就停在旧的那句上（真机实测撞到过——
     * 「痛经」已经选了「严重」，点评还写着「今天还没有填细节」）。
     */
    private var commentKey: String? = null

    /**
     * 为某天准备一句点评。
     *
     * **先立刻放上本地生成的那句**（零延迟、离线可用、一个字节都不外发），
     * 只有当用户在设置里主动打开「AI 反馈参考经期状态」、且 AI 配置可用时，
     * 才再调一次模型把那句换得更自然。开关默认关，关着时永远走本地。
     *
     * 这句文案是**描述性**的（第几天 / 流量 / 痛经 / 症状），不做医学诊断。
     */
    fun ensureComment(date: String) {
        val state = uiState.value
        val record = state.recordByDate[date]
        if (record == null) {
            _comment.value = null
            commentKey = null
            return
        }
        // 指纹要覆盖**所有**会进文案的字段，症状也不能漏：
        // 少了它，用户勾上「痛经」后点评还是旧的那句
        val key = buildString {
            append(date).append('|')
            append(record.flowCode).append('|')
            append(record.colorCode).append('|')
            append(record.crampCode).append('|')
            append(record.moodCode.orEmpty()).append('|')
            append(state.symptomIdsByDate[date].orEmpty().sorted().joinToString(","))
        }
        if (commentKey == key && _comment.value != null) return
        commentKey = key

        viewModelScope.launch {

            val span = state.spans.firstOrNull { date >= it.start && date <= it.end }
            val dayIndex = span?.let { s ->
                (epochDayOf(date) - epochDayOf(s.start)).toInt() + 1
            } ?: 1
            val names = state.symptomIdsByDate[date].orEmpty()
                .mapNotNull { id -> symptoms.value.firstOrNull { it.id == id }?.name }

            val flowLabel = periodFlowLabel(record.flowCode)
            val crampLabel = periodCrampOf(record.crampCode)?.label
            _comment.value = PeriodComment.local(dayIndex, flowLabel, crampLabel, names)

            // 下面这一段**只有用户主动开了开关才会走到**——
            // 这是整个周期记录模块里唯一可能外发数据的地方
            if (!container.settingsStore.periodInAi.first()) return@launch
            val cfg = container.aiClientConfigOnce()
            if (!cfg.isConfigured) return@launch

            val prompt = AiPrompts.periodCommentPrompt(
                dayIndex = dayIndex,
                flowLabel = flowLabel,
                crampLabel = crampLabel,
                symptomNames = names,
                moodLabel = periodMoodOf(record.moodCode)?.label
            )
            val text = AiRetry.withRetry {
                OpenAiClient(cfg.apiKey, cfg.baseUrl, cfg.model).completeText(prompt)
            }.getOrNull()?.trim()?.lineSequence()?.firstOrNull()?.trim()
            // 失败就保留本地那句，卡片不会空着
            if (!text.isNullOrBlank()) _comment.value = text
        }
    }

    private fun epochDayOf(date: String): Long = LocalDate.parse(date).toEpochDay()

    /**
     * 把预测结果铺成日历查表。
     *
     * 叠加顺序即优先级（后写的盖前面）：
     * 易孕期淡底 → 预测经期虚线框 → **实际记录实心填充**。
     * 实际记录放最后是因为它是事实，其余两条都是推测，冲突时事实赢。
     * 注意「实心填充」和「虚线框」用的是 DayMark 的不同字段，可以同时出现——
     * 一天既被实际记录、又落在预测区间里时，两个都会画出来（这正是该有的样子）。
     */
    private fun buildMarks(dates: List<String>, prediction: PeriodPrediction): Map<String, DayMark> {
        val marks = mutableMapOf<String, DayMark>()
        val sets = PeriodPredictor.daySets(prediction)

        sets.fertileDays.forEach { marks[it] = DayMark(tintColor = PeriodFertile) }
        // 排卵日压深一档盖在易孕期上：它本来就在易孕期**之内**，
        // 同色的话图例上那两项看起来像重复标注
        sets.ovulationDays.forEach { marks[it] = DayMark(tintColor = PeriodOvulation) }
        sets.predictedPeriodDays.forEach {
            val prev = marks[it] ?: DayMark.None
            marks[it] = prev.copy(dashedBorderColor = PeriodCoralSoft)
        }
        dates.forEach {
            val prev = marks[it] ?: DayMark.None
            marks[it] = prev.copy(fillColor = PeriodCoral)
        }
        return marks
    }
}
