package com.healthdiary.app.ui.intimacy

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.DesignDateField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.DurationOptions
import com.healthdiary.app.data.entity.FeelingOptions
import com.healthdiary.app.data.entity.IntimacyModeOptions
import com.healthdiary.app.data.entity.PartnerTagGroups
import com.healthdiary.app.data.entity.ProtectionOptions
import com.healthdiary.app.data.entity.SoloTagGroups
import com.healthdiary.app.ui.components.AppTextField
import com.healthdiary.app.ui.components.MessageDialog
import com.healthdiary.app.ui.components.SaveButton
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.enterStagger
import com.healthdiary.app.ui.components.rememberEnterProgressState
import com.healthdiary.app.ui.theme.LotusPink
import com.healthdiary.app.ui.theme.MistPurple
import com.healthdiary.app.util.DateUtils

/**
 * 记录一次。三项选择 + 一个**默认折叠**的备注。
 *
 * 备注默认不展开是有意的：多数时候用户只想记一下三个选项，
 * 每次都弹出一个空的输入框会让人觉得「这功能很麻烦」；
 * 想写的人点一下「添加备注」就行。
 *
 * 三项都选了才能保存——不预设任何默认值，避免不小心把一次默认值当成真实记录存进去。
 */
@Composable
fun IntimacyAddScreen(container: AppContainer, navController: NavController, date: String) {
    val vm: IntimacyAddViewModel = viewModel { IntimacyAddViewModel(container, date) }
    val readOnly by container.readOnly.collectAsStateWithLifecycle()
    val saving by vm.saving.collectAsStateWithLifecycle()
    val saved by vm.saved.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()

    var recordDate by remember { mutableStateOf(date) }
    var mode by remember { mutableStateOf<String?>(null) }
    var protection by remember { mutableStateOf<String?>(null) }
    var soloTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    var partnerTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    var duration by remember { mutableStateOf<String?>(null) }
    var feeling by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<ByteArray?>(null) }
    var processing by remember { mutableStateOf(false) }
    var noteOpen by remember { mutableStateOf(false) }

    val isSolo = mode == "solo"
    val complete = mode != null && (isSolo || protection != null) && duration != null && feeling != null
    val enter = rememberEnterProgressState(identity = Unit)

    LaunchedEffect(saved) {
        if (saved) {
            navController.popBackStack()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        SubTopBar("记录一次", onBack = { navController.popBackStack() })

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(Modifier.fillMaxWidth().enterStagger(enter, index = 0, riseDp = 8.dp)) {
                    DesignDateField(recordDate, { recordDate = it })
                    Spacer(Modifier.height(14.dp))
                    EmojiOptionRow(
                        label = "方式",
                        options = IntimacyModeOptions,
                        selectedCode = mode ?: "",
                        onSelect = {
                            mode = it
                            if (it == "solo") protection = null
                        },
                        accent = MistPurple
                    )
                    AnimatedVisibility(
                        visible = mode == "solo",
                        enter = expandVertically(tween(200)) + fadeIn(tween(160)),
                        exit = shrinkVertically(tween(150)) + fadeOut(tween(100))
                    ) {
                        Column {
                            Spacer(Modifier.height(18.dp))
                            IntimacyTagGroupSelector(
                                title = "方式与器具",
                                groups = SoloTagGroups,
                                selectedTags = soloTags,
                                onToggle = { code ->
                                    soloTags = if (code in soloTags) soloTags - code else soloTags + code
                                },
                                onAddCustom = { code -> soloTags = soloTags + code },
                                accent = MistPurple
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = mode == "partner",
                        enter = expandVertically(tween(200)) + fadeIn(tween(160)),
                        exit = shrinkVertically(tween(150)) + fadeOut(tween(100))
                    ) {
                        Column {
                            Spacer(Modifier.height(18.dp))
                            EmojiOptionRow(
                                label = "是否采取保护措施",
                                options = ProtectionOptions,
                                selectedCode = protection ?: "",
                                onSelect = { protection = it },
                                accent = MistPurple
                            )
                            Spacer(Modifier.height(18.dp))
                            IntimacyTagGroupSelector(
                                title = "玩法与情趣",
                                groups = PartnerTagGroups,
                                selectedTags = partnerTags,
                                onToggle = { code ->
                                    partnerTags = if (code in partnerTags) partnerTags - code else partnerTags + code
                                },
                                onAddCustom = { code -> partnerTags = partnerTags + code },
                                accent = LotusPink
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    EmojiOptionRow(
                        label = "时长",
                        options = DurationOptions,
                        selectedCode = duration ?: "",
                        onSelect = { duration = it },
                        accent = MistPurple
                    )
                    Spacer(Modifier.height(18.dp))
                    EmojiOptionRow(
                        label = "事后感受",
                        options = FeelingOptions,
                        selectedCode = feeling ?: "",
                        onSelect = { feeling = it },
                        accent = LotusPink
                    )
                }
            }

            item {
                Column(Modifier.fillMaxWidth().enterStagger(enter, index = 3, riseDp = 8.dp)) {
                    val interaction = remember { MutableInteractionSource() }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = interaction,
                                indication = null
                            ) { noteOpen = !noteOpen }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            EaseIcons.EditNote,
                            null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (noteOpen) "收起备注" else "添加备注",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "选填",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AnimatedVisibility(
                        visible = noteOpen,
                        enter = expandVertically(tween(220)) + fadeIn(tween(160)),
                        exit = shrinkVertically(tween(180)) + fadeOut(tween(120))
                    ) {
                        Column {
                            Spacer(Modifier.height(8.dp))
                            AppTextField(
                                value = note,
                                onValueChange = { note = it.take(200) },
                                placeholder = "备注选填 · 记录可随账号同步",
                                singleLine = false
                            )
                            PrivatePhotoEditor(photo, !readOnly && !saving, { photo = it }, { processing = it })
                        }
                    }
                }
            }
        }

        SaveButton(
            label = if (complete) "保存" else "请完成上方选择",
            accent = MistPurple,
            enabled = complete && !processing && !saving && !saved && !readOnly,
            saving = saving,
            onClick = {
                val m = mode
                val p = protection
                val d = duration
                val f = feeling
                if (m != null && (m == "solo" || p != null) && d != null && f != null) {
                    val code = when {
                        m == "solo" -> 2
                        p == "yes" -> 1
                        else -> 0
                    }
                    vm.save(
                        protectionCode = code,
                        durationCode = d,
                        feelingCode = f,
                        note = note, date = recordDate, photo = photo,
                        tags = if (m == "solo") soloTags else partnerTags
                    )
                }
            },
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp)
        )
    }

    error?.let {
        MessageDialog(title = "保存失败", message = it, onDismiss = vm::dismissError)
    }
}

@Composable
fun IntimacyAddWithGate(
    container: AppContainer,
    navController: NavController,
    date: String
) {
    IntimacyAddScreen(container, navController, date)
}
