@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.profile

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.components.DesignSection
import com.healthdiary.app.ui.components.DesignToggle
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.components.ConfirmDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import com.healthdiary.app.ui.components.EaseLazyRow as LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.ai.AiProviders
import com.healthdiary.app.data.vision.VolcVisionClient
import com.healthdiary.app.ui.components.MessageDialog
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.EaseFilterChip
import com.healthdiary.app.ui.components.easeFieldColors
import com.healthdiary.app.ui.components.EaseSecondaryButton
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.theme.InputFieldShape

/**
 * 「设置 → AI 服务」：运行时配置 OpenAI 兼容服务商（拍照识别与 AI 建议共用）。
 * 支持内置预设 + 自定义 base_url/model；Key 明文存本机 DataStore，空则回落构建期 BuildConfig。
 */
@Composable
fun AiSettingsScreen(container: AppContainer, navController: NavController) {
    var valueGuide by remember { mutableStateOf(false) }
    val uri = LocalUriHandler.current
    if (valueGuide) AiValueGuide { valueGuide = false }
    val vm: AiSettingsViewModel = viewModel { AiSettingsViewModel(container) }
    val provider by vm.provider.collectAsStateWithLifecycle()
    val apiKey by vm.apiKey.collectAsStateWithLifecycle()
    val baseUrl by vm.baseUrl.collectAsStateWithLifecycle()
    val model by vm.model.collectAsStateWithLifecycle()
    val testing by vm.testing.collectAsStateWithLifecycle()
    val notice by vm.notice.collectAsStateWithLifecycle()
    val offerChangeModel by vm.offerChangeModel.collectAsStateWithLifecycle()
    val savedKeys by vm.savedKeys.collectAsStateWithLifecycle()
    val cutoutAk by vm.cutoutAk.collectAsStateWithLifecycle()
    val cutoutSk by vm.cutoutSk.collectAsStateWithLifecycle()
    val cutoutReqKey by vm.cutoutReqKey.collectAsStateWithLifecycle()
    val cutoutTesting by vm.cutoutTesting.collectAsStateWithLifecycle()
    val cutoutCloudFirst by vm.cutoutCloudFirst.collectAsStateWithLifecycle()
    // 输入框里的值优先于已保存值：刚粘贴进去还没点保存时也该算「填了」
    val cutoutConfigured = cutoutAk.isNotBlank() && cutoutSk.isNotBlank()

    // Key 明文/掩码显示（用普通键盘而非密码键盘，避开 vivo 安全键盘带来的粘贴问题）
    var showProviders by remember { mutableStateOf(false) }
    var showModels by remember { mutableStateOf(false) }
    var showCloud by remember { mutableStateOf(false) }
    var clearCloud by remember { mutableStateOf(false) }
    var keyVisible by remember { mutableStateOf(false) }
    var cutoutSkVisible by remember { mutableStateOf(false) }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = stringResource(R.string.set_ai_service),
        onBack = { navController.popBackStack() },
        listState = listState
    ) { topInset ->
        Column(Modifier.fillMaxSize().imePadding()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = 16.dp)
            ) {
            val preset = AiProviders.byId(provider)
            val textOnly = AiProviders.knownTextOnly(provider, model)
            item { Text(stringResource(R.string.set_ai_service_sub),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item { DesignRow(EaseIcons.TipsAndUpdates, "模型选择指南", "看图、文字、费用和配置步骤") { valueGuide = true } }
            item { DesignRow(EaseIcons.Settings, "AI 服务商", "选择预设或自填兼容地址", preset?.label ?: "自定义") { showProviders = true } }
            preset?.docsUrl?.takeIf { it.isNotEmpty() }?.let { docsUrl ->
                item {
                    DesignRow(EaseIcons.OpenInNew, "官方模型说明", "查询可用模型、权限和计费") {
                        runCatching { uri.openUri(docsUrl) }
                            .onFailure { com.healthdiary.app.ui.components.EaseToast.showError("无法打开链接") }
                    }
                }
            }
            item {
Column(Modifier.fillMaxWidth()) {
                    SectionTitle("连接参数")
                    Spacer(Modifier.height(10.dp))
                    com.healthdiary.app.ui.theme.WallpaperControl {
OutlinedTextField(
                        colors = easeFieldColors(),
                        value = apiKey,
                        onValueChange = vm::setApiKey,
                        label = { Text("API Key") },
                        placeholder = { Text("sk-…") },
                        singleLine = true,
                        visualTransformation = if (keyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        trailingIcon = {
                            IconButton(onClick = { keyVisible = !keyVisible }) {
                                Icon(
                                    glyph = if (keyVisible) EaseIcons.VisibilityOff else EaseIcons.Visibility,
                                    contentDescription = if (keyVisible) "隐藏 Key" else "显示 Key"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = InputFieldShape
                    )
}
                    Spacer(Modifier.height(10.dp))
                    com.healthdiary.app.ui.theme.WallpaperControl {
OutlinedTextField(
                        colors = easeFieldColors(),
                        value = baseUrl,
                        onValueChange = vm::setBaseUrl,
                        label = { Text("Base URL（OpenAI 兼容）") },
                        placeholder = { Text("填写服务商提供的 HTTPS API 地址") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth(),
                        shape = InputFieldShape
                    )
}
                    Spacer(Modifier.height(10.dp))
                    com.healthdiary.app.ui.theme.WallpaperControl {
OutlinedTextField(
                        colors = easeFieldColors(),
                        value = model,
                        onValueChange = vm::setModel,
                        label = { Text("模型 ID") },
                        placeholder = { Text("model-id") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = InputFieldShape
                    )
}
                    Spacer(Modifier.height(12.dp))
                    EaseSecondaryButton(onClick = vm::testConnection, modifier = Modifier.fillMaxWidth(), enabled = !testing) {
                        if (com.healthdiary.app.ui.components.showPending(testing)) {
                            com.healthdiary.app.ui.components.ActionActivity("测试中")
                        } else Text(if (textOnly) "测试文字" else "测试文字与图片")
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (textOnly) "当前模型仅支持文字。拍照时可另选支持图片的模型。"
                        else "测试会发送一句示例文字和一张测试图，服务商可能按用量计费。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item { DesignRow(EaseIcons.Settings, "模型列表与已存密钥", "查看模型用途、图片支持和计费方式") { showModels = true } }
            item { DesignSection("食物抠图") }
            item { DesignToggle("优先使用云端分割", "关闭优先后，本地失败仍可能回退已配置云服务", cutoutCloudFirst, vm::setCutoutCloudFirst) }
            item { DesignRow(EaseIcons.PhotoCamera, "分割服务配置", "服务凭证、分割模式与连接测试", if (cutoutConfigured) "已填写" else "未填写") { showCloud = true } }
            item { DesignRow(EaseIcons.Lock, "清除云端配置", "希望全程本地时 · 同时清除服务凭证") { clearCloud = true } }
            item { Text("关闭云优先不等于绝不上传 未配置云端凭证时使用本机模型", fontSize = 10.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 10.dp)) }
            }
            EasePrimaryButton(
                "保存设置",
                vm::save,
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            )
        }
    }
    if (showProviders) AppBottomSheet({ showProviders = false }, scrollable = true) { SheetHeader("选择服务商", { showProviders = false }); Column(Modifier.padding(horizontal = 20.dp)) {
Column(Modifier.fillMaxWidth()) {
                    SectionTitle("服务商预设")
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AiProviders.list.forEach { preset ->
                            item {
                                EaseFilterChip(
                                    selected = provider == preset.id,
                                    onClick = { vm.applyPreset(preset); showProviders = false },
                                    label = { Text(preset.label) }
                                )
                            }
                        }
                    }
                    AiProviders.byId(provider)?.takeIf { it.note.isNotEmpty() }?.let { active ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            active.note,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
    } }
    if (showModels) AppBottomSheet({ showModels = false }, scrollable = true) { SheetHeader("模型列表与已存密钥", { showModels = false }); Column(Modifier.padding(horizontal = 20.dp)) {
Column(Modifier.fillMaxWidth()) {
                    SectionTitle("模型推荐（${AiProviders.byId(provider)?.label ?: "当前服务商"}）")
                    Spacer(Modifier.height(8.dp))
                    val recs = AiProviders.modelOptions(provider)
                    if (recs.isEmpty()) {
                        Text(
                            "自定义服务可直接在「模型 ID」填写服务商提供的型号。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        // 当前服务商 / 当前模型 / Key 状态：挑模型之前要先说清「在给谁挑」
                        Text(
                            "当前填写 " + model.ifBlank { "未设置" } + " · 选择后需保存设置",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )
                        ModelPickerList(
                            models = recs,
                            selectedId = model,
                            onPick = { vm.chooseModel(it) }
                        )
                    }
                }
Column(Modifier.fillMaxWidth()) {
                    SectionTitle("已存 Key")
                    Spacer(Modifier.height(6.dp))
                    if (savedKeys.none { it.keyTail != null }) {
                        Text(
                            "还没有保存过 Key；在某服务商下填 Key 并保存后会自动记录到这里。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        savedKeys.forEach { info ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        AiProviders.byId(info.id)?.let { vm.applyPreset(it) }
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    info.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                if (info.keyTail != null) {
                                    Text(
                                        "已存 ${info.keyTail}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    Text("未存", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
                                }
                            }
                        }
                    }
                }
    } }
    if (showCloud) AppBottomSheet({ showCloud = false }, scrollable = true) { SheetHeader("分割服务配置", { showCloud = false }); Column(Modifier.padding(horizontal = 20.dp)) {
Column(Modifier.fillMaxWidth()) {
                    SectionTitle("抠图服务（可选）")
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "抠图默认用内置模型在本机完成，离线可用、照片不上传，无需配置这里。\n" +
                            "若你希望改用云端分割，可在火山引擎控制台开通「视觉智能」并创建 AccessKey 填入下方。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))

                    // 云端分割开关：决定 [Cutout] 走哪条链路
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("云端分割", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "开启：优先用云端分割，失败自动回退本地模型；关闭：本地优先，失败仍可能回退已配置云服务",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Switch(checked = cutoutCloudFirst, onCheckedChange = vm::setCutoutCloudFirst)
                    }
                    // 没配 AK/SK 时开关打开也无路可走，明确讲清楚，别让用户以为没生效
                    if (cutoutCloudFirst && !cutoutConfigured) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "尚未填写 AccessKey / SecretKey，开启后仍会回退本地模型。填好并保存后云端才会真正生效。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    com.healthdiary.app.ui.theme.WallpaperControl {
OutlinedTextField(
                        colors = easeFieldColors(),
                        value = cutoutAk,
                        onValueChange = vm::setCutoutAk,
                        label = { Text("AccessKey ID") },
                        placeholder = { Text("AKLT…") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        modifier = Modifier.fillMaxWidth(),
                        shape = InputFieldShape
                    )
}
                    Spacer(Modifier.height(10.dp))
                    com.healthdiary.app.ui.theme.WallpaperControl {
OutlinedTextField(
                        colors = easeFieldColors(),
                        value = cutoutSk,
                        onValueChange = vm::setCutoutSk,
                        label = { Text("Secret Access Key") },
                        singleLine = true,
                        visualTransformation = if (cutoutSkVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        trailingIcon = {
                            IconButton(onClick = { cutoutSkVisible = !cutoutSkVisible }) {
                                Icon(
                                    glyph = if (cutoutSkVisible) EaseIcons.VisibilityOff else EaseIcons.Visibility,
                                    contentDescription = if (cutoutSkVisible) "隐藏" else "显示"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = InputFieldShape
                    )
}
                    Spacer(Modifier.height(12.dp))
                    Text("分割模式", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(VolcVisionClient.REQ_KEYS) { (key, label) ->
                            EaseFilterChip(
                                selected = cutoutReqKey == key,
                                onClick = { vm.setCutoutReqKey(key) },
                                label = { Text(label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        EaseSecondaryButton(
                            onClick = vm::testCutout,
                            enabled = !cutoutTesting,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (com.healthdiary.app.ui.components.showPending(cutoutTesting)) {
                                com.healthdiary.app.ui.components.ActionActivity("连接中")
                            } else Text("测试连接")
                        }
                        EasePrimaryButton(onClick = vm::saveCutout, modifier = Modifier.weight(1f)) {
                            Text("保存")
                        }
                    }
                }
    } }
    if (clearCloud) ConfirmDialog("清除云端配置", "清除分割凭证并关闭云优先。已有贴纸和记录保留。", onConfirm = { vm.setCutoutCloudFirst(false); vm.setCutoutAk(""); vm.setCutoutSk(""); vm.saveCutout(); clearCloud = false }, onDismiss = { clearCloud = false })

    // 模型本身有问题时，提示里直接给「更换模型」——用户看到「当前模型不可用」之后，
    // 下一步要点的就是它，不该让他自己去满屏找入口。
    // 其余情况（Key 错 / 网络 / 余额）保持单按钮：那些要去的地方不在这块面板上。
    notice?.let { msg ->
        if (offerChangeModel) {
            ConfirmDialog(
                title = "AI 服务",
                message = msg,
                confirmText = "更换模型",
                dismissText = "知道了",
                onConfirm = { vm.clearNotice(); showModels = true },
                onDismiss = vm::clearNotice
            )
        } else {
            MessageDialog(title = "AI 服务", message = msg, onDismiss = vm::clearNotice)
        }
    }

}

/**
 * 模型选择列表：**按档位分组 + 一行简介 + 点开看详情**。
 *
 * ## 2026-10-14 这次重做修的是什么
 *
 * 上一版是**平铺**的：每个模型把 `note`（可以有三行那么长）直接铺在列表里，
 * 再加上「推荐」「较慢」「免费期限」各种角标，结果一屏只能放下两三个模型，
 * 而且「哪个免费」这件最要紧的事被淹没在段落里。
 *
 * 现在：
 * - 按 [ModelTier] 分四组（免费优先 / 经济实用 / 识别增强 / 高精度）——
 *   用户挑模型问的第一个问题永远是「有没有免费的」；
 * - 列表行**只放一行简介**，价格档和能力标签收到右侧；
 * - 详细说明（`note`）挪到**点开之后**，那里才有空间讲清楚。
 *
 * ⚠️ 点一行是**展开**，不是直接选中。选模型是个有后果的动作（可能要花钱），
 * 展开之后看到价格和能力、再点「用这个模型」才生效；已经选中的那一项点一下可以收起。
 */
@Composable
private fun ModelPickerList(
    models: List<com.healthdiary.app.data.ai.AiModelOption>,
    selectedId: String,
    onPick: (String) -> Unit
) {
    var expanded by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth()) {
        com.healthdiary.app.data.ai.ModelTier.entries.forEach { tier ->
            val group = models.filter { it.tier == tier }
            if (group.isEmpty()) return@forEach
            SectionTitle(tier.label)
            group.forEach { m ->
                ModelRow(
                    m = m,
                    selected = selectedId == m.id,
                    expanded = expanded == m.id,
                    onToggle = { expanded = if (expanded == m.id) null else m.id },
                    onUse = { expanded = null; onPick(m.id) }
                )
            }
        }
    }
}

@Composable
private fun ModelRow(
    m: com.healthdiary.app.data.ai.AiModelOption,
    selected: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onUse: () -> Unit
) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onToggle)
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        m.label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (selected) c.primary else c.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (selected) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "已选",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.onPrimaryContainer,
                            modifier = Modifier
                                .background(c.primaryContainer, RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    (if (m.isLegacy && !m.short.startsWith("旧版")) "旧版 · " else "") + m.short.ifBlank { m.note.take(24) },
                    style = MaterialTheme.typography.labelSmall,
                    color = c.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            // 能力标签放右边、固定两个位置：一列扫下来能直接比「免不免费、支不支持看图」
            CapTag(if (m.priceTag.length <= 6) m.priceTag else m.tier.label, primary = true)
            Spacer(Modifier.width(4.dp))
            CapTag(if (m.vision) "看图" else "纯文本", primary = m.vision)
            Spacer(Modifier.width(6.dp))
            Icon(
                if (expanded) EaseIcons.ExpandLess else EaseIcons.ExpandMore,
                contentDescription = if (expanded) "收起" else "展开详情",
                tint = c.outline,
                modifier = Modifier.size(16.dp)
            )
        }

        if (expanded) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surfaceVariant.copy(alpha = .45f))
                    .padding(12.dp)
            ) {
                if (m.note.isNotEmpty()) {
                    Text(m.note, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                }
                DetailLine("适合用途", usageOf(m))
                DetailLine("模型 ID", m.id)
                DetailLine("输入类型", if (m.vision) "图片与文字" else "仅文字")
                DetailLine("计费参考", m.priceTag + if (m.freeUntil.isNotEmpty()) "（" + m.freeUntil + "）" else "")
                if (m.forcedThinking) DetailLine("推理模式", "始终开启，耗时和用量可能增加")
                Spacer(Modifier.height(10.dp))
                EasePrimaryButton(
                    label = if (selected) "已选此模型" else "选择此模型",
                    onClick = onUse,
                    enabled = !selected,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        HorizontalDivider(color = c.outlineVariant.copy(alpha = .5f))
    }
}

/** 右侧的能力/价格小标签。**两个字的短标签**，多了会把模型名挤没 */
@Composable
private fun CapTag(text: String, primary: Boolean) {
    val c = MaterialTheme.colorScheme
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = if (primary) c.primary else c.onSurfaceVariant,
        maxLines = 1,
        modifier = Modifier
            .background(
                (if (primary) c.primary else c.outline).copy(alpha = .10f),
                RoundedCornerShape(4.dp)
            )
            .padding(horizontal = 5.dp, vertical = 2.dp)
    )
}

/** 详情里的一行「标签 …… 值」 */
@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.width(72.dp)
        )
        Text(value, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** 「适合用途」：从能力推出来的，**不编造具体结论** */
private fun usageOf(m: com.healthdiary.app.data.ai.AiModelOption): String = when {
    !m.vision -> "文字记录、报告分析（不能拍照识别）"
    m.tier == com.healthdiary.app.data.ai.ModelTier.FREE -> "日常餐食拍照识别"
    m.tier == com.healthdiary.app.data.ai.ModelTier.ECONOMY -> "日常餐食拍照识别 · 量大时更划算"
    m.tier == com.healthdiary.app.data.ai.ModelTier.ENHANCED -> "多人聚餐、菜色相近等难认的场景"
    else -> "中文菜单与文档 OCR、最难的识别场景"
}
