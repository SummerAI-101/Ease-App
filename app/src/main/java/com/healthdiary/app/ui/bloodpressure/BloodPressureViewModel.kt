package com.healthdiary.app.ui.bloodpressure

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.entity.BloodPressureLevel
import com.healthdiary.app.data.entity.BloodPressurePeriod
import com.healthdiary.app.data.entity.BloodPressureRecordEntity
import com.healthdiary.app.util.DateUtils
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class BloodPressureTab(val label: String) {
    DAY("日"),
    MONTH("月"),
    ALL("全部")
}

data class BloodPressureStats(
    val count: Int,
    val avgSystolic: Int?,
    val avgDiastolic: Int?,
    val avgHeartRate: Int?,
    val normalCount: Int,
    val elevatedCount: Int,
    val highCount: Int,
    val lowCount: Int
)

data class BloodPressureUiState(
    val tab: BloodPressureTab = BloodPressureTab.DAY,
    val selectedDate: String = DateUtils.today(),
    val selectedMonth: String = DateUtils.today().substring(0, 7),
    val allRecords: List<BloodPressureRecordEntity> = emptyList(),
    val dayRecords: List<BloodPressureRecordEntity> = emptyList(),
    val monthRecords: List<BloodPressureRecordEntity> = emptyList(),
    val dayStats: BloodPressureStats = BloodPressureStats(0, null, null, null, 0, 0, 0, 0),
    val monthStats: BloodPressureStats = BloodPressureStats(0, null, null, null, 0, 0, 0, 0)
)

class BloodPressureViewModel(
    private val repo: HealthRepository
) : ViewModel() {

    private val _tab = MutableStateFlow(BloodPressureTab.DAY)
    private val _date = MutableStateFlow(DateUtils.today())
    private val _month = MutableStateFlow(DateUtils.today().substring(0, 7))

    val state: StateFlow<BloodPressureUiState> = combine(
        _tab,
        _date,
        _month,
        repo.bloodPressureDao.observeAll()
    ) { tab, date, month, all ->
        val dayList = all.filter { it.date == date }.sortedBy { it.timeHhmm }
        val monthList = all.filter { it.date.startsWith(month) }
        BloodPressureUiState(
            tab = tab,
            selectedDate = date,
            selectedMonth = month,
            allRecords = all,
            dayRecords = dayList,
            monthRecords = monthList,
            dayStats = computeStats(dayList),
            monthStats = computeStats(monthList)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BloodPressureUiState())

    fun selectTab(tab: BloodPressureTab) { _tab.value = tab }

    fun shiftDate(deltaDays: Int) {
        val next = runCatching { LocalDate.parse(_date.value).plusDays(deltaDays.toLong()) }
            .getOrElse { LocalDate.now() }
        if (!next.isAfter(LocalDate.now())) {
            _date.value = next.toString()
            _month.value = next.toString().substring(0, 7)
        }
    }

    fun shiftMonth(deltaMonths: Int) {
        val next = runCatching { YearMonth.parse(_month.value).plusMonths(deltaMonths.toLong()) }
            .getOrElse { YearMonth.now() }
        if (!next.isAfter(YearMonth.now())) {
            _month.value = next.toString()
        }
    }

    fun save(
        existingId: Long = 0L,
        date: String,
        timeHhmm: String,
        systolic: Int,
        diastolic: Int,
        heartRate: Int?,
        periodCode: String,
        arm: String,
        note: String
    ) {
        if (systolic !in 50..260 || diastolic !in 30..160 || systolic <= diastolic) return
        viewModelScope.launch {
            val now = DateUtils.nowMillis()
            val entity = BloodPressureRecordEntity(
                id = existingId,
                date = date,
                timeHhmm = timeHhmm.ifBlank { DateUtils.currentTime() },
                systolic = systolic,
                diastolic = diastolic,
                heartRate = heartRate?.takeIf { it in 30..220 },
                periodCode = BloodPressurePeriod.of(periodCode).code,
                arm = if (arm == "right") "right" else "left",
                note = note.trim(),
                createdAt = now,
                updatedAt = now
            )
            if (existingId > 0L) repo.bloodPressureDao.update(entity)
            else repo.bloodPressureDao.insert(entity)
        }
    }

    fun delete(record: BloodPressureRecordEntity) {
        viewModelScope.launch { repo.bloodPressureDao.delete(record) }
    }

    companion object {
        fun computeStats(records: List<BloodPressureRecordEntity>): BloodPressureStats {
            if (records.isEmpty()) return BloodPressureStats(0, null, null, null, 0, 0, 0, 0)
            var normal = 0
            var elevated = 0
            var high = 0
            var low = 0
            records.forEach { r ->
                when (BloodPressureLevel.classify(r.systolic, r.diastolic)) {
                    BloodPressureLevel.NORMAL -> normal++
                    BloodPressureLevel.ELEVATED -> elevated++
                    BloodPressureLevel.STAGE1, BloodPressureLevel.STAGE2 -> high++
                    BloodPressureLevel.LOW -> low++
                }
            }
            val hrs = records.mapNotNull { it.heartRate }
            return BloodPressureStats(
                count = records.size,
                avgSystolic = records.map { it.systolic }.average().toInt(),
                avgDiastolic = records.map { it.diastolic }.average().toInt(),
                avgHeartRate = if (hrs.isNotEmpty()) hrs.average().toInt() else null,
                normalCount = normal,
                elevatedCount = elevated,
                highCount = high,
                lowCount = low
            )
        }
    }
}
