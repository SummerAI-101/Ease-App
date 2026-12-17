package com.healthdiary.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.BodyMetrics
import com.healthdiary.app.data.BodyMeasurementPatch
import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.entity.BodyRecordEntity
import com.healthdiary.app.data.entity.HeightRecordEntity
import com.healthdiary.app.data.entity.ProfileEntity
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal enum class BodyMeasurement(val label: String, val unit: String, val max: Float) {
    FAT("体脂率", "%", 100f),
    CHEST("胸围", "cm", 300f),
    WAIST("腰围", "cm", Float.MAX_VALUE);

    fun value(record: BodyRecordEntity?): Float? = when (this) {
        FAT -> record?.bodyFatPct
        CHEST -> record?.chestCm
        WAIST -> record?.waistCm
    }

    fun isValid(value: Float): Boolean = value.isFinite() && value > 0f && value <= max
}

class BodyViewModel(private val repo: HealthRepository) : ViewModel() {

    /** 倒序（最新在前） */
    val records: StateFlow<List<BodyRecordEntity>> =
        repo.bodyDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val profile: StateFlow<ProfileEntity?> =
        repo.profileDao.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** 当前身高/体重（最新记录优先） */
    val metrics: StateFlow<BodyMetrics> =
        repo.currentMetrics.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BodyMetrics(0f, 0f))

    /**
     * 挂起而不是 fire-and-forget：保存按钮要显示「保存中 → 成功」，
     * 得知道写入**真的**完成了。写入本身几十毫秒，不做假延迟。
     */
    suspend fun add(date: String, weightKg: Float, waistCm: Float?, bodyFatPct: Float?, chestCm: Float? = null,
                    timeHhmm: String? = DateUtils.currentTime().takeIf { date == DateUtils.today() }) {
        repo.requireEditableRecords()
        require(weightKg.isFinite() && weightKg > 0f) { "请填写有效体重" }
        require(chestCm == null || (chestCm.isFinite() && chestCm > 0f && chestCm <= 300f)) { "请填写有效胸围（0—300 cm）" }
        require(timeHhmm == null || DateUtils.isMinuteTime(timeHhmm)) { "请选择有效的称重时间" }
        repo.bodyDao.insert(
            BodyRecordEntity(
                date = date,
                weightKg = weightKg,
                waistCm = waistCm,
                bodyFatPct = bodyFatPct,
                chestCm = chestCm,
                timeHhmm = timeHhmm
            )
        )
    }

    internal suspend fun saveMeasurements(
        values: Map<BodyMeasurement, Float>,
        targets: Map<BodyMeasurement, BodyRecordEntity?>,
        weightKg: Float
    ) {
        require(values.all { (field, value) -> field.isValid(value) }) { "请检查测量数值" }
        val (existing, fresh) = values.entries.partition { targets[it.key] != null }
        val updates = existing.groupBy { requireNotNull(targets[it.key]) }.map { (record, changes) ->
            val measurements = changes.associate { it.key to it.value }
            BodyMeasurementPatch(record.id, record.uid, measurements[BodyMeasurement.FAT],
                measurements[BodyMeasurement.CHEST], measurements[BodyMeasurement.WAIST])
        }
        val newRecord = fresh.takeIf { it.isNotEmpty() }?.let { changes ->
            require(weightKg.isFinite() && weightKg > 0f) { "请填写有效体重" }
            val measurements = changes.associate { it.key to it.value }
            BodyRecordEntity(date = DateUtils.today(), weightKg = weightKg, waistCm = measurements[BodyMeasurement.WAIST],
                chestCm = measurements[BodyMeasurement.CHEST], bodyFatPct = measurements[BodyMeasurement.FAT],
                timeHhmm = DateUtils.currentTime())
        }
        repo.saveBodyMeasurements(updates, newRecord)
    }

    // 走仓库：删除要留下同步墓碑，直接调 DAO 云端不会知道
    fun delete(record: BodyRecordEntity) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch { repo.deleteBody(record) }
    }

    suspend fun addHeight(date: String, heightCm: Float) {
        repo.requireEditableRecords()
        repo.heightDao.insert(HeightRecordEntity(date = date, heightCm = heightCm))
    }

}
