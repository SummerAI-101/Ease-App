package com.healthdiary.app.ui.bloodsugar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.BloodSugarRecordEntity
import com.healthdiary.app.data.entity.BloodSugarSlot
import com.healthdiary.app.data.entity.BloodSugarStatus
import com.healthdiary.app.data.entity.BloodSugarTargets
import com.healthdiary.app.data.sync.nowMs
import com.healthdiary.app.util.DateUtils
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BloodSugarSummary(
    val count: Int = 0,
    val inRangeCount: Int = 0,
    val inRangePercent: Int? = null,
    val average: Float? = null,
    val max: Float? = null,
    val min: Float? = null,
    val fluctuation: Float? = null
)

internal fun computeBloodSugarSummary(
    records: List<BloodSugarRecordEntity>,
    targets: BloodSugarTargets
): BloodSugarSummary {
    if (records.isEmpty()) return BloodSugarSummary()
    val values = records.map { it.valueMmol }
    val maxVal = values.max()
    val minVal = values.min()
    val avg = (values.sum() / values.size)
    val inRange = records.count {
        targets.evaluate(it.valueMmol, BloodSugarSlot.of(it.slotCode)) == BloodSugarStatus.NORMAL
    }
    val pct = ((inRange * 100f) / records.size).roundToInt()
    val diff = if (records.size >= 2) (maxVal - minVal).coerceAtLeast(0f) else 0f
    return BloodSugarSummary(
        count = records.size,
        inRangeCount = inRange,
        inRangePercent = pct,
        average = avg,
        max = maxVal,
        min = minVal,
        fluctuation = diff
    )
}

internal fun parseMinutesOfDay(hhmm: String): Int {
    val parts = hhmm.split(":")
    val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 12
    val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
    return h * 60 + m
}

data class BloodSugarUiState(
    val selectedDate: String = DateUtils.today(),
    val selectedMonth: String = DateUtils.startOfMonth(DateUtils.today()),
    val targets: BloodSugarTargets = BloodSugarTargets(),
    val allRecords: List<BloodSugarRecordEntity> = emptyList(),
    val dayRecords: List<BloodSugarRecordEntity> = emptyList(),
    val daySummary: BloodSugarSummary = BloodSugarSummary(),
    val monthRecords: List<BloodSugarRecordEntity> = emptyList(),
    val monthSummary: BloodSugarSummary = BloodSugarSummary(),
    val allSummary: BloodSugarSummary = BloodSugarSummary()
)

class BloodSugarViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.repository
    private val settings = container.settingsStore

    private val _selectedDate = MutableStateFlow(DateUtils.today())
    private val _selectedMonth = MutableStateFlow(DateUtils.startOfMonth(DateUtils.today()))

    val uiState: StateFlow<BloodSugarUiState> = combine(
        _selectedDate,
        _selectedMonth,
        settings.bloodSugarTargets,
        repo.bloodSugarDao.observeAll()
    ) { date, monthStart, targets, all ->
        val dayList = all
            .filter { it.date == date }
            .sortedWith(compareBy<BloodSugarRecordEntity> { parseMinutesOfDay(it.timeHhmm) }.thenBy { it.id })
        val ym = runCatching { YearMonth.from(LocalDate.parse(monthStart)) }.getOrDefault(YearMonth.now())
        val monthPrefix = "%04d-%02d-".format(ym.year, ym.monthValue)
        val monthList = all.filter { it.date.startsWith(monthPrefix) }
        BloodSugarUiState(
            selectedDate = date,
            selectedMonth = monthStart,
            targets = targets,
            allRecords = all,
            dayRecords = dayList,
            daySummary = computeBloodSugarSummary(dayList, targets),
            monthRecords = monthList,
            monthSummary = computeBloodSugarSummary(monthList, targets),
            allSummary = computeBloodSugarSummary(all, targets)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BloodSugarUiState())

    fun setDate(date: String) {
        val today = DateUtils.today()
        _selectedDate.value = if (date > today) today else date
    }

    fun shiftDate(deltaDays: Int) {
        val next = DateUtils.addDays(_selectedDate.value, deltaDays)
        val today = DateUtils.today()
        _selectedDate.value = if (next > today) today else next
    }

    fun setMonth(monthAnchor: String) {
        val normalized = DateUtils.startOfMonth(monthAnchor)
        val latest = DateUtils.startOfMonth(DateUtils.today())
        _selectedMonth.value = if (normalized > latest) latest else normalized
    }

    fun shiftMonth(deltaMonths: Long) {
        val cur = runCatching { LocalDate.parse(_selectedMonth.value) }.getOrDefault(LocalDate.now().withDayOfMonth(1))
        val shifted = cur.plusMonths(deltaMonths).withDayOfMonth(1).toString()
        setMonth(shifted)
    }

    fun saveRecord(
        existingId: Long,
        existingUid: String?,
        existingCreatedAt: Long?,
        date: String,
        timeHhmm: String,
        slot: BloodSugarSlot,
        valueMmol: Float,
        note: String,
        onDone: () -> Unit = {}
    ) {
        if (!repo.canEditRecords()) return
        val rounded = (valueMmol * 10f).roundToInt() / 10f
        if (rounded <= 0f || rounded > 40f) return
        viewModelScope.launch {
            val now = nowMs()
            val entity = if (existingId > 0L) {
                BloodSugarRecordEntity(
                    id = existingId,
                    date = date,
                    timeHhmm = timeHhmm,
                    slotCode = slot.code,
                    valueMmol = rounded,
                    note = note.trim(),
                    createdAt = existingCreatedAt ?: now,
                    uid = existingUid?.takeIf { it.isNotBlank() } ?: com.healthdiary.app.data.sync.newSyncId(),
                    updatedAt = now
                )
            } else {
                BloodSugarRecordEntity(
                    date = date,
                    timeHhmm = timeHhmm,
                    slotCode = slot.code,
                    valueMmol = rounded,
                    note = note.trim(),
                    createdAt = now,
                    updatedAt = now
                )
            }
            repo.bloodSugarDao.insert(entity)
            onDone()
        }
    }

    fun deleteRecord(record: BloodSugarRecordEntity, onDone: () -> Unit = {}) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch {
            repo.bloodSugarDao.delete(record)
            onDone()
        }
    }

    fun saveTargets(targets: BloodSugarTargets, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            settings.setBloodSugarTargets(targets)
            onDone()
        }
    }
}
