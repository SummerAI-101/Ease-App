package com.healthdiary.app.ui.plan

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.shape.CircleShape
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import com.healthdiary.app.ui.components.DesignSection
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.AppChip
import com.healthdiary.app.ui.components.ChipStyle
import com.healthdiary.app.ui.components.SaveButton
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.enterStagger
import com.healthdiary.app.ui.components.rememberEnterProgressState
import com.healthdiary.app.util.recommend.AvoidRule
import com.healthdiary.app.util.recommend.DiningMethod
import com.healthdiary.app.util.recommend.ExerciseDuration
import com.healthdiary.app.util.recommend.FoodBudget
import com.healthdiary.app.util.recommend.RecommendPrefs
import com.healthdiary.app.ui.components.CardTone
import com.healthdiary.app.ui.components.easeFieldColors
import com.healthdiary.app.ui.theme.InputFieldShape

/**
 * 「AI 推荐设置」——原「选你喜欢的菜和运动」。
 *
 * 页面要回答的问题变了：**不问「你喜欢什么」，只问「你平时有什么条件」**。
 * 因为「喜欢吃」不等于买得到、食堂有、外卖点得到、买得起、有条件做——
 * 按喜好推出来的往往是一份完美的减脂餐，而不是今天真能吃到的饭。
 *
 * 七个区块的量比原来那个四选项的弹窗大得多，所以从 `AlertDialog` 改成了整页
 * （文档里也写的是「关闭当前弹窗/页面」）。底部固定一个主按钮，
 * 中间是 `LazyColumn(weight(1f))`——本仓库的业务页一律不用 `Scaffold`。
 */
@Composable
fun RecommendPrefsScreen(container: AppContainer, navController: NavController) {
    val vm: RecommendPrefsViewModel = viewModel { RecommendPrefsViewModel(container) }
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val migrated by vm.migrated.collectAsStateWithLifecycle()
    val saving by vm.saving.collectAsStateWithLifecycle()
    val enter = rememberEnterProgressState(Unit)

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        SubTopBar("AI 推荐设置", onBack = { navController.popBackStack() })

        val p = prefs
        if (p != null) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Text(
                        "告诉我你的真实生活，我会尽量推荐你能做到的方案",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.enterStagger(enter, index = 0, riseDp = 8.dp)
                    )
                }

                if (migrated) {
                    item { MigratedHint(Modifier.enterStagger(enter, index = 0, riseDp = 8.dp)) }
                }

                item {
                    PrefSection("饮食条件", 1, enter) {
                        Text(
                            "你平时主要在哪里吃？（可多选）",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        TagFlow(
                            tags = DiningMethod.all,
                            selected = p.diningMethods,
                            custom = emptyList(),
                            labelOf = { DiningMethod.label(it) },
                            onToggle = { vm.toggleDining(it) },
                            onDelete = {}
                        )
                    }
                }

                item {
                    PrefSection("饮食预算", 2, enter) {
                        Text(
                            "你每天大概愿意花多少钱吃饭？（单选）\n这只是一个约束，不用精确记账。",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        TagFlow(
                            tags = FoodBudget.all,
                            selected = listOf(p.dailyFoodBudget),
                            custom = emptyList(),
                            labelOf = { FoodBudget.label(it) },
                            onToggle = { vm.setBudget(it) },
                            onDelete = {}
                        )
                    }
                }

                item {
                    PrefSection("容易获得的食物", 3, enter) {
                        Text(
                            "这些食物你平时容易买到（可多选，一个都不选 = 都行）\n" +
                                "AI 会优先从这些食物里帮你安排",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        TagFlow(
                            tags = p.allFoodTags,
                            selected = p.availableFoods,
                            custom = p.customFoods,
                            labelOf = { it },
                            onToggle = { vm.toggleFood(it) },
                            onDelete = { vm.removeCustomFood(it) }
                        )
                        Spacer(Modifier.height(4.dp))
                        CustomInputRow(
                            hint = "＋ 自定义食物",
                            placeholder = "如：宫保鸡丁、家乡米粉",
                            onAdd = { vm.addCustomFood(it) }
                        )
                    }
                }

                item {
                    PrefSection("AI 尽量避开", 4, enter) {
                        Text(
                            "不是绝对禁止，但 AI 制定计划时尽量不要安排（可多选）",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        TagFlow(
                            tags = AvoidRule.all,
                            selected = p.avoidRules,
                            custom = emptyList(),
                            labelOf = { AvoidRule.label(it) },
                            onToggle = { vm.toggleAvoid(it) },
                            onDelete = {}
                        )
                        Spacer(Modifier.height(4.dp))
                        FreeTextRow(
                            buttonLabel = "＋ 添加其他要求",
                            placeholder = "如：不要连续两天吃一样的东西",
                            value = p.otherRequests,
                            onChange = { vm.setOtherRequests(it) }
                        )
                    }
                }

                item {
                    PrefSection("运动条件", 5, enter) {
                        Text(
                            "你平时方便做什么运动？（可多选）",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        TagFlow(
                            tags = p.allExerciseTags,
                            selected = p.exerciseTypes,
                            custom = p.customExercises,
                            labelOf = { it },
                            onToggle = { vm.toggleExercise(it) },
                            onDelete = { vm.removeCustomExercise(it) }
                        )
                        Spacer(Modifier.height(4.dp))
                        CustomInputRow(
                            hint = "＋ 自定义运动",
                            placeholder = "如：羽毛球、跳绳、宿舍操",
                            onAdd = { vm.addCustomExercise(it) }
                        )
                    }
                }

                item {
                    PrefSection("运动时间", 6, enter) {
                        Text(
                            "一次运动通常能安排多久？（单选）",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        TagFlow(
                            tags = ExerciseDuration.all,
                            selected = listOf(p.exerciseDuration),
                            custom = emptyList(),
                            labelOf = { ExerciseDuration.label(it) },
                            onToggle = { vm.setDuration(it) },
                            onDelete = {}
                        )
                    }
                }

                item {
                    Text(
                        "这些条件用于本地推荐；主动使用AI制定方案时，会随请求发送给已配置的AI服务。实际饮食与运动仍以保存的记录为准。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }

            SaveButton(
                label = "保存推荐设置",
                accent = MaterialTheme.colorScheme.primary,
                enabled = !saving,
                saving = saving,
                onClick = { vm.save { navController.popBackStack() } },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp)
            )
        }
    }
}

/** 一个区块：卡片 + 标题 + 内容（七个区块共用同一套壳，不各写各的间距） */
@Composable
private fun PrefSection(
    title: String,
    index: Int,
    enter: State<Float>,
    content: @Composable () -> Unit
) {
    Column(Modifier.enterStagger(enter, index = index, riseDp = 8.dp)) {
        DesignSection(title)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

/**
 * 旧数据迁移提示。
 *
 * ⚠️ 这一行**不能省**：迁移时「饮品/零食/坚果/调味」这些旧分类是被**刻意丢弃**的
 * （旧语义是「多推这类」，新语义是「我能买到什么」，硬映射会让引擎给减脂用户推零食）。
 * 用户不被告知的话，只会觉得「我明明设过，怎么全没了」。
 */
@Composable
private fun MigratedHint(modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.07f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            EaseIcons.Info,
            null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp).padding(top = 1.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            "已按你原来的偏好预填。这次问的是「你平时有什么条件」而不是「你喜欢什么」，" +
                "所以原来的分类被换算成了具体食物，可随时调整。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * 标签流式布局。
 *
 * 用 `FlowRow` 而**不是** `Row(horizontalScroll)`：七个区块里的标签最多 14 个，
 * 横滑会让用户以为下面没有了。也**不能用 `weight`**——那会强制等分，
 * 标签宽度不齐时会非常难看。
 *
 * 自定义标签长按后显示删除按钮，平时与预置标签使用相同的内边距。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagFlow(
    tags: List<String>,
    selected: List<String>,
    custom: List<String>,
    labelOf: (String) -> String,
    onToggle: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    var deleting by remember { mutableStateOf<String?>(null) }
    BackHandler(enabled = deleting != null) { deleting = null }

    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tags.forEach { tag ->
            val isSelected = tag in selected
            val deletable = tag in custom
            val showDelete = deletable && deleting == tag
            AppChip(
                label = labelOf(tag),
                selected = isSelected,
                modifier = Modifier.semantics { this.selected = isSelected },
                onClick = {
                    if (deleting != null) deleting = null
                    else onToggle(tag)
                },
                onLongClick = if (deletable) { { deleting = tag } } else null,
                style = ChipStyle.Soft,
                trailing = if (showDelete) {
                    {
                        Box(
                            Modifier.size(24.dp)
                                .clip(CircleShape)
                                .clickable {
                                    deleting = null
                                    onDelete(tag)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                EaseIcons.Close,
                                "删除 ${labelOf(tag)}",
                                tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else null
            )
        }
    }
}

/**
 * 「＋ 自定义食物 / ＋ 自定义运动」：点一下展开输入行，加完不收起（用户常常一次加好几个）。
 *
 * 添加成功后立刻显示为标签（`ViewModel.addCustomFood` 会同时写进「全集」和「已选中」），
 * 长按标签后可点击 ✕ 删除。
 */
@Composable
private fun CustomInputRow(
    hint: String,
    placeholder: String,
    onAdd: (String) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }

    if (!open) {
        TextButton(
            onClick = { open = true },
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
        ) { Text(hint, style = MaterialTheme.typography.labelMedium) }
        return
    }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        com.healthdiary.app.ui.theme.WallpaperControl {
OutlinedTextField(
            colors = easeFieldColors(),
            value = text,
            onValueChange = { text = it.take(20) },
            singleLine = true,
            label = { Text(placeholder) },
            modifier = Modifier.weight(1f),
            shape = InputFieldShape
        )
}
        Spacer(Modifier.width(8.dp))
        TextButton(
            enabled = text.isNotBlank(),
            onClick = { onAdd(text); text = "" }
        ) { Text("添加") }
    }
}

/**
 * 「＋ 添加其他要求」：自由文本。
 *
 * ⚠️ 这段文本**不做严格校验**。引擎只认它能解析出来的两种（「不做饭」→ 只推外食、
 * 「不要连续两天」→ 拉长去重窗口），其余的原样喂给 AI 当约束——
 * 「我想吃点热乎的」这种解析不出结构，但 AI 可能懂。
 */
@Composable
private fun FreeTextRow(
    buttonLabel: String,
    placeholder: String,
    value: String,
    onChange: (String) -> Unit
) {
    var open by remember { mutableStateOf(false) }

    if (!open && value.isBlank()) {
        TextButton(
            onClick = { open = true },
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
        ) { Text(buttonLabel, style = MaterialTheme.typography.labelMedium) }
        return
    }

    com.healthdiary.app.ui.theme.WallpaperControl {
OutlinedTextField(
        colors = easeFieldColors(),
        value = value,
        onValueChange = { onChange(it.take(120)) },
        minLines = 2,
        maxLines = 4,
        label = { Text(placeholder) },
        modifier = Modifier.fillMaxWidth(),
        shape = InputFieldShape
    )
}
}
