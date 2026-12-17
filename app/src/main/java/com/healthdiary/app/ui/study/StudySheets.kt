package com.healthdiary.app.ui.study

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.data.entity.StudyPlanEntity
import com.healthdiary.app.data.entity.StudyRecordEntity
import com.healthdiary.app.data.entity.StudySource
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.AppChip
import com.healthdiary.app.ui.components.AppTextField
import com.healthdiary.app.ui.components.ConfirmDialog
import com.healthdiary.app.ui.components.DesignDateField
import com.healthdiary.app.ui.components.SheetActions
import com.healthdiary.app.ui.components.SheetChipGap
import com.healthdiary.app.ui.components.SheetContentPadding
import com.healthdiary.app.ui.components.SheetGap
import com.healthdiary.app.util.DateUtils

/**
 * 学习记录表单。**手动记和计时结束确认共用这一个** —— 两者的字段完全一样
 * （内容/章节/心得/时长），各写一份迟早会出现「手动记能填章节、计时记的填不了」。
 *
 * ⚠️ **只有保存成功才关闭**。保存失败（时长为 0、内容为空、写库异常）时表单留在原地、
 * 用户填的东西一个字不丢，错误显示在按钮上面。这是需求点名的「不得先显示保存成功，
 * 再静默丢弃数据」。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyRecordSheet(
    initial: StudyRecordEntity?,
    /** 预填的时长（计时结束那一刻算出来的实际分钟数） */
    presetMinutes: Int? = null,
    plans: List<StudyPlanEntity>,
    categories: List<String>,
    onSave: (StudyRecordEntity, (Boolean, String?) -> Unit) -> Unit,
    onDelete: ((StudyRecordEntity) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var date by rememberSaveable { mutableStateOf(initial?.date ?: DateUtils.today()) }
    var planId by rememberSaveable { mutableStateOf(initial?.planId ?: 0L) }
    var category by rememberSaveable { mutableStateOf(initial?.category.orEmpty()) }
    var content by rememberSaveable { mutableStateOf(initial?.content.orEmpty()) }
    var chapter by rememberSaveable { mutableStateOf(initial?.chapter.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(initial?.note.orEmpty()) }
    var start by rememberSaveable { mutableStateOf(initial?.startHhmm.orEmpty()) }
    var end by rememberSaveable { mutableStateOf(initial?.endHhmm.orEmpty()) }
    var minutesText by rememberSaveable {
        mutableStateOf((initial?.minutes ?: presetMinutes)?.toString().orEmpty())
    }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    if (confirmDelete && initial != null) {
        ConfirmDialog(
            title = "删除这条学习记录？",
            message = "删除后不计入学习统计和日历 这条记录的学习成果会被撤掉 无法恢复",
            confirmText = "删除",
            danger = true,
            onConfirm = { confirmDelete = false; onDelete?.invoke(initial); onDismiss() },
            onDismiss = { confirmDelete = false }
        )
    }

    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        Column(SheetContentPadding) {
            Text(
                if (initial == null) "记录学习" else "修改记录",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            SheetGap(4.dp)
            Text(
                "不关联计划也能记 —— 随手学的一段也值得留下来。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SheetGap()

            // 日期：复用全 App 那条日期条（左右翻天），不另造日期选择器
            SheetLabel("学习日期")
            DesignDateField(date = date, onDateChange = { date = it })
            SheetGap()

            SheetLabel("学习内容")
            AppTextField(
                value = content,
                onValueChange = { content = it.take(60); error = null },
                placeholder = "这次学了什么",
                modifier = Modifier.fillMaxWidth()
            )
            SheetGap()

            SheetLabel("关联计划（可不选）")
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = SheetChipGap,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppChip("不关联", planId == 0L, compact = true, onClick = { planId = 0L })
                plans.forEach { p ->
                    AppChip(p.name.take(6), planId == p.id, compact = true, onClick = {
                        planId = p.id
                        if (category.isBlank()) category = p.category
                    })
                }
            }
            SheetGap()

            SheetLabel("分类")
            CategoryChips(categories = categories, selected = category, onSelect = { category = it })
            SheetGap()

            SheetLabel("学习时长（分钟）")
            AppTextField(
                value = minutesText,
                onValueChange = { minutesText = it.filter { c -> c.isDigit() }.take(4); error = null },
                placeholder = "例如 45",
                suffix = "分钟",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            SheetGap()

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    SheetLabel("开始时间（可选）")
                    AppTextField(
                        value = start,
                        onValueChange = { start = it.take(5) },
                        placeholder = "20:00",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(Modifier.weight(1f)) {
                    SheetLabel("结束时间（可选）")
                    AppTextField(
                        value = end,
                        onValueChange = { end = it.take(5) },
                        placeholder = "20:45",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            SheetGap()

            SheetLabel("章节 / 知识点（可选）")
            AppTextField(
                value = chapter,
                onValueChange = { chapter = it.take(40) },
                placeholder = "第 3 章 · 虚拟语气",
                modifier = Modifier.fillMaxWidth()
            )
            SheetGap()

            SheetLabel("心得（可选）")
            AppTextField(
                value = note,
                onValueChange = { note = it.take(200) },
                placeholder = "今天卡在哪、想通了什么",
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            error?.let {
                SheetGap(8.dp)
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            SheetGap()

            val planName = plans.firstOrNull { it.id == planId }?.name.orEmpty()
            val editable = initial ?: StudyRecordEntity(
                date = date,
                planId = planId,
                planName = planName,
                category = category,
                startHhmm = start,
                endHhmm = end,
                minutes = minutesText.toIntOrNull() ?: 0,
                content = content.trim(),
                chapter = chapter.trim(),
                note = note.trim(),
                source = StudySource.MANUAL
            )

            SheetActions(
                confirmText = if (initial == null) "保存记录" else "保存修改",
                onConfirm = {
                    onSave(
                        editable.copy(
                            date = date,
                            planId = planId,
                            planName = planName,
                            category = category,
                            startHhmm = start,
                            endHhmm = end,
                            minutes = minutesText.toIntOrNull() ?: 0,
                            content = content.trim(),
                            chapter = chapter.trim(),
                            note = note.trim()
                        )
                    ) { ok, why ->
                        if (ok) onDismiss() else error = why
                    }
                },
                onDismiss = onDismiss
            )
            if (initial != null && onDelete != null) {
                SheetGap(6.dp)
                Text(
                    "删除这条记录",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp)
                        .clickable { confirmDelete = true }
                )
            }
        }
    }
}

/** 分类胶囊：内置 + 自定义，横向可滚 */
@Composable
fun CategoryChips(categories: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = SheetChipGap,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppChip("未分类", selected.isBlank(), compact = true, onClick = { onSelect("") })
        categories.forEach { c ->
            AppChip(c, selected == c, compact = true, onClick = { onSelect(c) })
        }
    }
}

/**
 * 分类管理：看、加、改名、删。
 *
 * ⚠️ 删除**只动分类本身**，历史记录一条不动（记录里存的是名字）。
 * 界面上把这句话写出来，否则用户不敢点。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyCategorySheet(
    categories: List<String>,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf("") }
    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        Column(SheetContentPadding) {
            Text("学习分类", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            SheetGap(4.dp)
            Text(
                "内置九类始终可用。自定义分类可以随时删——已经记过的学习记录不会受影响，" +
                    "它们仍然带着当时的分类名留在统计里",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SheetGap()
            AppTextField(
                value = text,
                onValueChange = { text = it.take(8) },
                placeholder = "新分类名 · 例如「法语」",
                modifier = Modifier.fillMaxWidth()
            )
            SheetGap(8.dp)
            if (categories.isEmpty()) {
                Text(
                    "还没有自定义分类",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.outline
                )
            } else {
                categories.forEach { c ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(c, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Text(
                            "删除",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.clickable { onRemove(c) }
                        )
                    }
                }
            }
            SheetGap()
            SheetActions(
                confirmText = "添加",
                confirmEnabled = text.isNotBlank(),
                onConfirm = { onAdd(text); text = "" },
                onDismiss = onDismiss,
                dismissText = "完成"
            )
        }
    }
}

@Composable
fun SheetLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

// ⚠️ 这里原本有四个给「旧 RecordRow」用的辅助函数（recordTimeLabel / recordMinutesLabel /
// isToday / nowHhmm）。2026-10-09 记录行改成 `StudyRecordRow`（副标题在 StudyComponents 里拼）
// 之后它们一个调用点都没有了，已删 —— 留着只会被下一个人当成真源。
