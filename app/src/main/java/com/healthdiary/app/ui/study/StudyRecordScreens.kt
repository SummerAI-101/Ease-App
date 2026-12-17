package com.healthdiary.app.ui.study

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.rememberScrollState
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.StudyPlanEntity
import com.healthdiary.app.data.entity.StudyRecordEntity
import com.healthdiary.app.ui.components.EaseFilterChip
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.EmptyState
import com.healthdiary.app.ui.components.SheetChipGap
import com.healthdiary.app.ui.components.SwipeRevealRow
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.StudyCategory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 历史页的筛选条件。**空串 = 不筛** */
data class StudyFilter(val category: String = "", val planId: Long = 0L)

/**
 * 学习记录历史。
 *
 * 筛选在**内存里**做：记录总量是「一天几条」这个量级，本地 filter 比每次换筛选条件
 * 都去查一次库快得多，也不会因为筛选条件变来变去而反复订阅 Room。
 */
class StudyRecordViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.study

    /** VM 里要出提示文案时用它。字符串资源不在 Compose 作用域里也能取 */
    private fun s(resId: Int) = container.appContext.getString(resId)

    val records: StateFlow<List<StudyRecordEntity>> = repo.allRecords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val plans: StateFlow<List<StudyPlanEntity>> = repo.plans
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<String>> =
        container.settingsStore.studyCategories
            .map { custom -> (StudyCategory.presets + custom).distinct() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudyCategory.presets)

    /** 保存。返回是否成功 —— 表单据此决定关不关（失败要留着内容） */
    fun save(record: StudyRecordEntity, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            repo.saveRecord(record).fold(
                onSuccess = {
                    EaseToast.showSuccess(s(R.string.study_record_saved))
                    onResult(true, null)
                },
                onFailure = { onResult(false, it.message ?: s(R.string.study_record_save_failed)) }
            )
        }
    }

    /**
     * 删除一条记录，删完弹一条**带「撤销」**的提示。
     *
     * [restore] 是它的逆操作：拿**同一条**记录（`id = 0` 重新入库，等价于原样放回）。
     * 删除本身没有二次确认弹窗，撤销就是那道后悔药 —— 所以这两件事必须成对出现。
     */
    fun delete(record: StudyRecordEntity) {
        viewModelScope.launch {
            try {
                repo.deleteRecord(record)
                EaseToast.showSuccess(s(R.string.study_record_deleted), s(R.string.action_undo)) { restore(record) }
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (failure: Exception) { EaseToast.showError("删除失败 · 请重试") }
        }
    }

    /** 撤销删除：**原样放回**。id 清零让 Room 重新分配一个即可（内容/时间/时长都不变） */
    fun restore(record: StudyRecordEntity) {
        viewModelScope.launch {
            try { repo.saveRecord(record.copy(id = 0L)); EaseToast.showSuccess("已恢复记录") }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (failure: Exception) { EaseToast.showError("恢复失败 · 请重试") }
        }
    }

    fun addCustomCategory(name: String) {
        val n = name.trim()
        if (n.isBlank()) return
        viewModelScope.launch {
            val cur = runCatching { container.settingsStore.studyCategories.first() }.getOrDefault(emptyList())
            container.settingsStore.setStudyCategories(cur + n)
        }
    }

    fun removeCustomCategory(name: String) {
        viewModelScope.launch {
            val cur = runCatching { container.settingsStore.studyCategories.first() }.getOrDefault(emptyList())
            container.settingsStore.setStudyCategories(cur.filterNot { it == name })
        }
    }
}

/**
 * 学习记录页。
 *
 * 三块：标题栏 → **一行**筛选（分类胶囊 + 计划下拉）→ 按日期分组的记录卡。
 *
 * 分组标题带当天总时长；行样式和首页「最近学习记录」完全一样，所以日期只出现一次
 * （在分组标题里），行里不再重复。点击进编辑，左滑或长按删除（带撤销）。
 */
@Composable
fun StudyRecordScreen(
    container: AppContainer,
    navController: NavController,
    initialPlanId: Long,
    openNew: Boolean,
    /** 从统计页「学习分类」那一行点进来时带上的分类；空 = 不筛 */
    initialCategory: String = ""
) {
    val vm: StudyRecordViewModel = viewModel { StudyRecordViewModel(container) }
    val records by vm.records.collectAsStateWithLifecycle()
    val plans by vm.plans.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()

    var filter by remember { mutableStateOf(StudyFilter(planId = initialPlanId, category = initialCategory)) }
    var editing by remember { mutableStateOf<StudyRecordEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    var managingCategories by remember { mutableStateOf(false) }
    var planMenuOpen by remember { mutableStateOf(false) }
    /** 一次只允许滑开一行。开着的那条 id，0 = 都关着 */
    var revealedId by remember { mutableLongStateOf(0L) }

    // 从首页「补记学习」进来时直接开表单。**只消费一次**，否则用户关掉表单又被弹出来
    var consumed by remember { mutableStateOf(false) }
    LaunchedEffect(openNew) {
        if (openNew && !consumed) {
            consumed = true
            creating = true
        }
    }

    val filtered = records.filter { r ->
        // 空分类在界面上叫「未分类」（统计页和分类胶囊都这么显示）。
        // 这里必须**先归一化再比**：否则从统计页点「未分类」钻取过来，
        // 筛的是字面量 "未分类"，而库里存的是空串 —— 结果是「点了 7 条、进去一条都没有」。
        val normalized = r.category.ifBlank { StudyCategory.UNCATEGORIZED }
        (filter.category.isBlank() || normalized == filter.category) &&
            (filter.planId == 0L || r.planId == filter.planId)
    }.sortedWith(compareByDescending<StudyRecordEntity> { it.date }.thenByDescending { it.id })

    val pickedPlanName = plans.firstOrNull { it.id == filter.planId }?.name
        ?: stringResource(R.string.study_all_plans)

    StudyPageScaffold {
        StudyTopBar(
            title = stringResource(R.string.study_records_title),
            onBack = { navController.popBackStack() },
            actions = {
                StudyCircleIconButton(
                    EaseIcons.MenuBook,
                    stringResource(R.string.study_manage_categories)
                ) { managingCategories = true }
                Spacer(Modifier.width(8.dp))
                StudyPlusButton(
                    description = stringResource(R.string.study_log_record),
                    size = 36.dp,
                    iconSize = 16.dp
                ) { creating = true }
            }
        )

        // ---- 筛选：**只占一行**。左边分类横向滚，右边计划下拉 ----
        Row(
            Modifier.fillMaxWidth().padding(start = StudyContentInset, end = StudyContentInset, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = SheetChipGap,
                verticalAlignment = Alignment.CenterVertically
            ) {
                EaseFilterChip(
                    selected = filter.category.isBlank(),
                    onClick = { filter = filter.copy(category = "") },
                    label = { Text(stringResource(R.string.study_all_categories)) }
                )
                categories.forEach { c ->
                    EaseFilterChip(
                        selected = filter.category == c,
                        onClick = { filter = filter.copy(category = c) },
                        label = { Text(c) }
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Box {
                StudySelectPill(
                    label = pickedPlanName,
                    onClick = { planMenuOpen = true }
                )
                StudyDropdown(
                    expanded = planMenuOpen,
                    onDismiss = { planMenuOpen = false }
                ) {
                    StudyDropdownItem(
                        stringResource(R.string.study_all_plans),
                        selected = filter.planId == 0L
                    ) {
                        filter = filter.copy(planId = 0L)
                        planMenuOpen = false
                    }
                    plans.forEach { plan ->
                        StudyDropdownItem(plan.name, selected = filter.planId == plan.id) {
                            filter = filter.copy(planId = plan.id)
                            planMenuOpen = false
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            EmptyState(
                icon = EaseIcons.MenuBook,
                text = stringResource(
                    if (records.isEmpty()) R.string.study_records_empty
                    else R.string.study_records_no_match
                )
            )
            return@StudyPageScaffold
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 按日期分组：同一天记了三条不会散开
            filtered.groupBy { it.date }.forEach { (date, list) ->
                item(key = "h-$date") {
                    val p = studyPalette()
                    Row(
                        Modifier.fillMaxWidth().padding(start = 2.dp, end = 2.dp, top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (date == DateUtils.today()) {
                                "${stringResource(R.string.date_today)} · ${DateUtils.display(date)}"
                            } else {
                                DateUtils.display(date)
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = p.textSecondary
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            studyMinutes(list.sumOf { it.minutes }),
                            fontSize = 12.sp,
                            color = p.textTertiary
                        )
                    }
                }
                item(key = "g-$date") {
                    StudyListCard {
                        list.forEachIndexed { index, r ->
                            if (index > 0) StudyRowDivider()
                            SwipeRevealRow(
                                revealed = revealedId == r.id,
                                onReveal = { revealedId = r.id },
                                onClose = { if (revealedId == r.id) revealedId = 0L },
                                onDelete = {
                                    revealedId = 0L
                                    vm.delete(r)
                                }
                            ) {
                                StudyRecordRow(
                                    record = r,
                                    // 日期在上面的分组标题里，行里不再重复
                                    showDate = false,
                                    onClick = {
                                        // 滑开状态下点一下先收回，不要直接进编辑
                                        if (revealedId == r.id) revealedId = 0L else editing = r
                                    },
                                    onLongClick = {
                                        revealedId = 0L
                                        vm.delete(r)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (creating || editing != null) {
        StudyRecordSheet(
            initial = editing,
            plans = plans,
            categories = categories,
            onSave = { record, cb -> vm.save(record, cb) },
            onDelete = { vm.delete(it) },
            onDismiss = { creating = false; editing = null }
        )
    }

    if (managingCategories) {
        StudyCategorySheet(
            categories = categories.filterNot { it in StudyCategory.presets },
            onAdd = { vm.addCustomCategory(it) },
            onRemove = { vm.removeCustomCategory(it) },
            onDismiss = { managingCategories = false }
        )
    }
}
