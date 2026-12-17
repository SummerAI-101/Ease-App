package com.healthdiary.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.entity.SleepNapEntity
import com.healthdiary.app.data.entity.SleepRecordEntity
import com.healthdiary.app.util.Calculations
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SleepViewModel(private val repo: HealthRepository) : ViewModel() {

    /** 夜间睡眠记录（倒序，最新在前） */
    val records: StateFlow<List<SleepRecordEntity>> =
        repo.sleepDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 零星小睡记录（倒序，最新在前） */
    val napRecords: StateFlow<List<SleepNapEntity>> =
        repo.sleepNapDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * 记录夜间睡眠，时长由入睡/起床时间自动计算（手动输入的时间保存前规范为 HH:mm）。
     * 挂起而不是 fire-and-forget：保存按钮要显示「保存中 → 成功」，得知道写入真的完成了。
     */
    suspend fun add(date: String, sleepTime: String, wakeTime: String, quality: Int) {
        repo.requireEditableRecords()
        val sleep = Calculations.normalizeHm(sleepTime)
        val wake = Calculations.normalizeHm(wakeTime)
        repo.sleepDao.insert(
            SleepRecordEntity(
                date = date,
                sleepTime = sleep,
                wakeTime = wake,
                quality = quality,
                durationMinutes = Calculations.sleepDurationMinutes(sleep, wake)
            )
        )
    }

    fun delete(record: SleepRecordEntity, onResult: ((Boolean, String?) -> Unit)? = null) {
        if (!repo.canEditRecords()) return
        // 走仓库而不是直接 sleepDao.delete：删除要留下同步墓碑（同喝水页的注释）
        write(onResult) { repo.deleteSleep(record) }
    }

    /** 记录零星小睡，时长由开始/结束时间自动计算（手动输入的时间保存前规范为 HH:mm） */
    suspend fun addNap(date: String, startTime: String, endTime: String) {
        repo.requireEditableRecords()
        val start = Calculations.normalizeHm(startTime)
        val end = Calculations.normalizeHm(endTime)
        repo.sleepNapDao.insert(
            SleepNapEntity(
                date = date,
                startTime = start,
                endTime = end,
                durationMinutes = Calculations.sleepDurationMinutes(start, end)
            )
        )
    }

    suspend fun updateNap(record: SleepNapEntity, date: String, startTime: String, endTime: String) {
        repo.requireEditableRecords()
        val start = Calculations.normalizeHm(startTime)
        val end = Calculations.normalizeHm(endTime)
        repo.sleepNapDao.update(record.copy(date = date, startTime = start, endTime = end,
            durationMinutes = Calculations.sleepDurationMinutes(start, end), updatedAt = com.healthdiary.app.data.sync.nowMs()))
    }

    fun deleteNap(record: SleepNapEntity, onResult: ((Boolean, String?) -> Unit)? = null) {
        if (!repo.canEditRecords()) return
        write(onResult) { repo.deleteNap(record) }
    }

    /** 写入包装：成功 true / 异常 false + 原因；[CancellationException] 原样抛出（取消不是失败） */
    private fun write(
        onResult: ((Boolean, String?) -> Unit)?,
        block: suspend () -> Unit
    ) {
        viewModelScope.launch {
            try {
                block()
                onResult?.invoke(true, null)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                onResult?.invoke(false, t.message ?: "删除失败 · 请重试")
            }
        }
    }
}
