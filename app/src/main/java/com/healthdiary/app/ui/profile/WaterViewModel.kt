package com.healthdiary.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.dao.DrinkShare
import com.healthdiary.app.data.dao.WaterDailyTotal
import com.healthdiary.app.data.entity.DrinkShortcutEntity
import com.healthdiary.app.data.entity.WaterLogEntity
import com.healthdiary.app.data.entity.withCurrentPresetName
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class WaterViewModel(container: AppContainer) : ViewModel() {
    private val repo = container.repository
    private val settings = container.settingsStore
    private val _pours = kotlinx.coroutines.flow.MutableSharedFlow<com.healthdiary.app.ui.water.WaterPourEvent>(extraBufferCapacity = 16)
    val pours = _pours.asSharedFlow()


    private val _date = MutableStateFlow(DateUtils.today())
    val date: StateFlow<String> = _date.asStateFlow()

    /** 统计区间的档位：7 天 / 30 天 */
    private val _rangeDays = MutableStateFlow(7)
    val rangeDays: StateFlow<Int> = _rangeDays.asStateFlow()

    // ---------- 记录页 ----------

    val entries: StateFlow<List<WaterLogEntity>> =
        _date.flatMapLatest { repo.waterDao.observeByDate(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val total: StateFlow<Int> =
        _date.flatMapLatest { repo.waterDao.observeTotalByDate(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val goal: StateFlow<Int> =
        settings.waterGoalMl.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 2000)

    val nearbyTotals = _date.flatMapLatest { day ->
        repo.waterDao.observeTotalsByRange(DateUtils.addDays(day, -3), DateUtils.addDays(day, 3))
    }.map { totals -> totals.associate { it.date to it.total } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** 按用户顺序显示已配置饮品，末尾保留一个添加入口。 */
    val slots: StateFlow<List<DrinkShortcutEntity?>> =
        repo.drinkShortcutDao.observeAll()
            .map { rows -> rows.map { it.withCurrentPresetName() } + listOf(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ---------- 统计页 ----------

    /** 统计区间：最近 N 天（含今天）。切档位只改这个 flow，下面几个查询跟着重订阅 */
    private fun rangeOf(days: Int): Pair<String, String> {
        val today = DateUtils.today()
        return DateUtils.addDays(today, -(days - 1)) to today
    }

    val frequency: StateFlow<List<WaterDailyTotal>> =
        _rangeDays.flatMapLatest { repo.waterDao.observeTotalsByRange(rangeOf(it).first, rangeOf(it).second) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dailyCaffeine: StateFlow<List<WaterDailyTotal>> =
        _rangeDays.flatMapLatest { repo.waterDao.observeDailyCaffeine(rangeOf(it).first, rangeOf(it).second) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shares: StateFlow<List<DrinkShare>> =
        _rangeDays.flatMapLatest { repo.waterDao.observeDrinkShares(rangeOf(it).first, rangeOf(it).second) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 区间内记录条数：为 0 时统计页整体走空态，不留几张空白图 */
    val rangeCount: StateFlow<Int> =
        _rangeDays.flatMapLatest { repo.waterDao.observeCountByRange(rangeOf(it).first, rangeOf(it).second) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // ---------- 操作 ----------

    fun setDate(d: String) {
        _date.value = d
    }

    fun setRangeDays(days: Int) {
        _rangeDays.value = days
    }

    /** 记录一次水（快捷按钮 +250 / +500 走这里，与饮品槽位无关） */
    fun add(ml: Int) {
        if (!repo.canEditRecords()) return
        val recordedDate = _date.value
        viewModelScope.launch {
            try {
            repo.waterDao.insert(
                WaterLogEntity(
                    date = recordedDate,
                    amountMl = ml,
                    drinkName = "水",
                    caffeineMg = 0,
                    createdAt = DateUtils.nowMillis()
                )
            )
            _pours.emit(com.healthdiary.app.ui.water.WaterPourEvent("水", ml, recordedDate))
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) { com.healthdiary.app.ui.components.EaseToast.showError("饮水记录保存失败 请重试") }
        }
    }

    /**
     * 记录一次某个饮品槽位。
     *
     * 咖啡因按**实际份量等比折算**：槽位存的是「默认份量对应的咖啡因」，
     * 用户在弹窗里把 250ml 改成 400ml 时，咖啡因也要跟着变成 1.6 倍，
     * 否则统计页的咖啡因曲线会明显偏低。
     */
    fun record(slot: DrinkShortcutEntity, ml: Int) {
        if (!repo.canEditRecords()) return
        if (ml <= 0) return
        val caffeine = if (slot.volumeMl > 0) {
            (slot.caffeineMg.toFloat() * ml / slot.volumeMl).roundToInt()
        } else slot.caffeineMg
        val recordedDate = _date.value
        viewModelScope.launch {
            try {
            repo.waterDao.insert(
                WaterLogEntity(
                    date = recordedDate,
                    amountMl = ml,
                    drinkName = slot.name,
                    caffeineMg = caffeine,
                    createdAt = DateUtils.nowMillis()
                )
            )
            _pours.emit(com.healthdiary.app.ui.water.WaterPourEvent(slot.name, ml, recordedDate))
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) { com.healthdiary.app.ui.components.EaseToast.showError("饮品记录保存失败 请重试") }
        }
    }

    // 两处都走 repo.deleteWater：删除要写同步墓碑，直接调 DAO 的话
    // 云端不知道这条没了，另一台设备同步时会把它传回来
    fun undoLast() {
        if (!repo.canEditRecords()) return
        val last = entries.value.lastOrNull() ?: return
        viewModelScope.launch { repo.deleteWater(last) }
    }

    fun delete(entry: WaterLogEntity) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch { repo.deleteWater(entry) }
    }

    fun setGoal(ml: Int) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch { settings.setWaterGoal(ml) }
    }

    /** 写入/更新一个槽位。带原 id 时是更新，id = 0 时是新建 */
    fun saveSlot(existing: DrinkShortcutEntity?, name: String, volumeMl: Int, caffeineMg: Int) {
        if (!repo.canEditRecords()) return
        val slot = existing?.slot ?: return
        viewModelScope.launch {
            repo.drinkShortcutDao.upsert(
                DrinkShortcutEntity(
                    id = existing.id,
                    slot = slot,
                    name = name.trim().ifBlank { "饮品" },
                    volumeMl = volumeMl,
                    caffeineMg = caffeineMg,
                    sortOrder = existing.sortOrder,
                    isPreset = existing.isPreset,
                    createdAt = existing.createdAt
                )
            )
        }
    }

    /** 在指定槽位新建一个饮品（空槽点击「点击设置」时用） */
    fun createSlot(slotNumber: Int, name: String, volumeMl: Int, caffeineMg: Int) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch { repo.drinkShortcutDao.add(name.trim().ifBlank { "饮品" }, volumeMl, caffeineMg) }
    }

    fun moveSlot(slot: Int, targetSlot: Int) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch { repo.drinkShortcutDao.moveTo(slot, targetSlot) }
    }

    fun clearSlot(slot: Int) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch { repo.drinkShortcutDao.deleteBySlot(slot) }
    }
}
