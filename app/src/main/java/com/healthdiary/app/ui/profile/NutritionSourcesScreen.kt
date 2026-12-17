@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.profile

import androidx.compose.ui.res.stringResource
import com.healthdiary.app.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.nutrition.source.NutritionSourceId
import com.healthdiary.app.data.nutrition.source.NutritionSourceState
import com.healthdiary.app.data.nutrition.source.NutritionSourceStore
import com.healthdiary.app.data.nutrition.source.SourceStatus
import com.healthdiary.app.data.nutrition.source.UsdaFoodDataClient
import com.healthdiary.app.data.nutrition.source.UnifiedNutritionEngine
import com.healthdiary.app.data.nutrition.source.booheeDailyLimitReached
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.AppTextField
import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.components.DesignSection
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseSecondaryButton
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.SheetBodyPadding
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.icons.EaseIcons
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 「营养数据服务」页。
 *
 * ## 这一页的立场
 *
 * 用户在这里**只需要做一次**：填一把 Key、点一下测试、开开关。
 * 之后识别食物时引擎自动按顺序问各个源（见 `UnifiedNutritionEngine`），
 * 不再需要用户每次选数据源。
 *
 * ## 「中国食物成分数据」为什么点不开配置
 *
 * 因为它**没有公开的官方 API**（详见 `NutritionSourceId.CN_OFFICIAL` 的注释）。
 * 需求里明确要求「不得虚构 API 地址或接入方式」——
 * 所以这一行**照常显示**、把情况说清楚，而不是藏起来或者编个地址让用户填。
 * 一个填了也永远连不上的 Key 输入框，比不显示更糟。
 */
class NutritionSourcesViewModel(
    private val store: NutritionSourceStore,
    private val engine: UnifiedNutritionEngine
) : ViewModel() {

    private val _loaded = MutableStateFlow(false)
    val loaded = _loaded.asStateFlow()
    private val _states = MutableStateFlow<Map<NutritionSourceId, NutritionSourceState>>(emptyMap())
    val states: StateFlow<Map<NutritionSourceId, NutritionSourceState>> = _states.asStateFlow()

    /** 正在测试连接的源（界面上显示进度，避免用户连点） */
    private val _testing = MutableStateFlow<NutritionSourceId?>(null)
    val testing: StateFlow<NutritionSourceId?> = _testing.asStateFlow()

    init {
        viewModelScope.launch { store.states.collect { _states.value = it; _loaded.value = true } }
    }

    /** 界面显示的脱敏 Key。**明文只在这一刻存在于内存里，不进 UI 状态** */
    private val _masked = MutableStateFlow<Map<NutritionSourceId, String>>(emptyMap())
    val masked: StateFlow<Map<NutritionSourceId, String>> = _masked.asStateFlow()

    suspend fun refreshMasked(id: NutritionSourceId) {
        _masked.value = _masked.value + (id to store.maskedKey(id))
    }

    fun saveKey(id: NutritionSourceId, plain: String) {
        viewModelScope.launch {
            val ok = store.saveKey(id, plain)
            if (ok) {
                EaseToast.showSuccess("已加密保存")
                refreshMasked(id)
            } else {
                // ⚠️ 加密失败就是失败，**不降级成明文** —— 这正是这条分支存在的意义
                EaseToast.showError("保存失败 · 未能加密 · 请重试")
            }
        }
    }

    fun deleteKey(id: NutritionSourceId) {
        viewModelScope.launch {
            store.deleteKey(id)
            _masked.value = _masked.value - id
            EaseToast.showSuccess("已删除 · 该数据源已停用")
        }
    }

    fun setEnabled(id: NutritionSourceId, on: Boolean) {
        viewModelScope.launch { store.setEnabled(id, on) }
    }

    /** 测试连接。**只在用户主动点的时候发这一次请求** —— 不做后台轮询，那会白烧配额 */
    fun test(id: NutritionSourceId) {
        if (_testing.value != null) return
        viewModelScope.launch {
            _testing.value = id
            val status = when (id) {
                NutritionSourceId.BOOHEE -> engine.testBoohee()
                NutritionSourceId.USDA -> {
                    val key = store.plainKey(id)
                    if (key.isBlank() && !store.stateOf(id).hasKey) {
                        // 没填 Key 也可以拿 DEMO_KEY 试 —— 让用户先确认「这条路通不通」
                        UsdaFoodDataClient("").testConnection()
                    } else {
                        UsdaFoodDataClient(key).testConnection()
                    }
                }
                // 其余源没有可测的远端（本地库离线、AI 复用已有配置、中国库没有 API）
                else -> SourceStatus.UNTESTED
            }
            if (id != NutritionSourceId.BOOHEE) store.setStatus(id, status, System.currentTimeMillis())
            _testing.value = null
            when (status) {
                SourceStatus.OK -> EaseToast.showSuccess("连接正常")
                else -> EaseToast.showError(status.label)
            }
        }
    }
}

@Composable
fun NutritionSourcesScreen(container: AppContainer, navController: NavController) {
    val vm: NutritionSourcesViewModel = viewModel {
        NutritionSourcesViewModel(container.nutritionSources, container.nutritionEngine)
    }
    val loaded by vm.loaded.collectAsStateWithLifecycle()
    val states by vm.states.collectAsStateWithLifecycle()
    val masked by vm.masked.collectAsStateWithLifecycle()
    val testing by vm.testing.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val c = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current
    var officialSnapshot by remember { mutableStateOf<com.healthdiary.app.data.nutrition.ChinaFoodSnapshot?>(null) }
    var officialLoaded by remember { mutableStateOf(false) }
    var officialOpen by remember { mutableStateOf(false) }
    var officialQuery by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(container) {
        try { officialSnapshot = com.healthdiary.app.data.nutrition.ChinaFoodComposition.load(container.appContext) }
        catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { EaseToast.showError("官方成分表快照暂时无法读取") }
        finally { officialLoaded = true }
    }

    var configTarget by remember { mutableStateOf<NutritionSourceId?>(null) }
    var whoReferenceOpen by remember { mutableStateOf(false) }

    // 进页面时把已存 Key 的脱敏形式算出来（每源一次，不反复解密）
    LaunchedEffect(Unit) {
        NutritionSourceId.entries.forEach { vm.refreshMasked(it) }
    }

    if (!loaded || !officialLoaded) return
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = stringResource(R.string.set_nutrition_sources),
        onBack = { navController.popBackStack() },
        listState = listState
    ) { topInset ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = 32.dp + navBottom),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item {
                Text(
                    "配置薄荷科学 Key 后，拍照识别和搜索食物会优先查询薄荷健康。额度用完会自动使用本地食物库。",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            NutritionSourceId.entries.forEach { id ->
                val st = states[id] ?: NutritionSourceState()
                item(key = id.name) {
                    DesignRow(
                        icon = iconOf(id),
                        title = id.label,
                        detail = detailOf(id, st),
                        value = if (id == NutritionSourceId.CN_OFFICIAL) "已导入" else statusLabel(id, st, testing == id),
                        danger = false,
                        onClick = { if (id == NutritionSourceId.CN_OFFICIAL) officialOpen = true else configTarget = id }
                    )
                }
            }

            item(key = "chinese_table_reference") {
                Spacer(Modifier.height(12.dp))
                DesignSection("中国疾控官网食物成分表")
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(officialSnapshot?.let { "${it.foods.size} 条官网食物 · ${it.calculableCount} 条核心营养完整" }
                        ?: "成分表快照暂时无法读取", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    AppTextField(officialQuery, { officialQuery = it.take(80) }, "输入食物名、别名或编号",
                        modifier = Modifier.fillMaxWidth(), leadingIcon = EaseIcons.Search,
                        trailing = if (officialQuery.isEmpty()) null else {
                            { IconButton(onClick = { officialQuery = "" }) { Icon(EaseIcons.Close, "清空查询") } }
                        })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EasePrimaryButton(if (officialQuery.isBlank()) "浏览成分表" else "查询成分", { officialOpen = true }, Modifier.weight(1f))
                        EaseSecondaryButton("查看官方平台", { uriHandler.openUri("https://nlc.chinanutri.cn/fq/") }, Modifier.weight(1f))
                    }
                }
            }

            item(key = "who_reference") {
                Spacer(Modifier.height(12.dp))
                DesignSection("营养参考")
                DesignRow(icon = EaseIcons.MenuBook, title = "WHO 营养参考",
                    detail = "世界卫生组织 · 成人膳食建议", value = "查看",
                    onClick = { whoReferenceOpen = true })
            }

            item {
                Spacer(Modifier.height(12.dp))
                DesignSection(stringResource(R.string.nutrition_third_party))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.nutrition_boohee_source), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(R.string.nutrition_boohee_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onSurfaceVariant,
                            lineHeight = 19.sp
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("USDA FoodData Central", style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(R.string.nutrition_usda_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onSurfaceVariant,
                            lineHeight = 19.sp
                        )
                    }
                    Text(
                        stringResource(R.string.nutrition_source_privacy),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.onSurfaceVariant,
                        lineHeight = 19.sp
                    )
                }
            }
        }
    }

    if (whoReferenceOpen) com.healthdiary.app.ui.components.WhoNutritionReferenceSheet {
        whoReferenceOpen = false
    }
    if (officialOpen) com.healthdiary.app.ui.diet.ChinaFoodCompositionSheet(initialQuery = officialQuery, onDismiss = { officialOpen = false })

    configTarget?.let { id ->
        SourceConfigSheet(
            id = id,
            state = states[id] ?: NutritionSourceState(),
            maskedKey = masked[id].orEmpty(),
            testing = testing == id,
            onSave = { vm.saveKey(id, it) },
            onDelete = { vm.deleteKey(id) },
            onTest = { vm.test(id) },
            onToggle = { vm.setEnabled(id, it) },
            onDismiss = { configTarget = null }
        )
    }
}

private fun iconOf(id: NutritionSourceId) = when (id) {
    NutritionSourceId.BOOHEE -> EaseIcons.Search
    NutritionSourceId.LOCAL -> EaseIcons.MenuBook
    NutritionSourceId.USDA -> EaseIcons.VerifiedUser
    NutritionSourceId.CN_OFFICIAL -> EaseIcons.Info
    NutritionSourceId.AI_ESTIMATE -> EaseIcons.AutoAwesome
}

private fun detailOf(id: NutritionSourceId, st: NutritionSourceState): String = when {
    !id.hasPublicApi -> id.purpose
    id.needsKey && !st.hasKey -> id.purpose + " · 尚未配置"
    else -> id.purpose
}

private fun statusLabel(id: NutritionSourceId, st: NutritionSourceState, testing: Boolean): String = when {
    testing -> "测试中…"
    !id.hasPublicApi -> "需授权"
    id == NutritionSourceId.LOCAL -> "内置"
    id == NutritionSourceId.AI_ESTIMATE -> if (st.enabled) "已启用" else "已停用"
    !st.hasKey -> "未配置"
    id == NutritionSourceId.BOOHEE && !st.enabled -> "已停用"
    id == NutritionSourceId.BOOHEE && st.lastStatus == SourceStatus.DAILY_LIMIT &&
        !st.booheeDailyLimitReached(System.currentTimeMillis()) -> "已启用"
    st.lastStatus == SourceStatus.UNTESTED -> "未测试"
    else -> shortStatusLabel(st.lastStatus)
}

/**
 * 列表右侧这一列只放**短状态词**，和「内置 / 连接正常 / 已导入 / 已启用」保持一致。
 *
 * ⚠️ 不能直接用 `SourceStatus.label`：DesignRow 里左侧是 `Modifier.weight(1f)`，
 * 右侧 value 没有宽度上限，长文案会先占掉大半行宽，把左边的标题和说明挤成竖排窄条
 * （v426 真机上「今日配额已用完 · 正在使用本地食物库」就是这样）。
 * 完整解释不丢：左侧说明里已经写了「达到每日额度后自动使用本地食物库」，
 * 点开配置弹层、以及测试连接时的 Toast 仍然用完整 label。
 */
private fun shortStatusLabel(status: SourceStatus): String = when (status) {
    SourceStatus.UNTESTED -> "未测试"
    SourceStatus.OK -> "连接正常"
    SourceStatus.BAD_KEY -> "Key 无效"
    SourceStatus.RATE_LIMITED -> "稍后再试"
    SourceStatus.DAILY_LIMIT -> "额度已用完"
    SourceStatus.NETWORK -> "网络不通"
    SourceStatus.SERVER_ERROR -> "服务端异常"
    SourceStatus.NO_KEY -> "未配置"
    SourceStatus.NO_PUBLIC_API -> "需授权"
}

/**
 * 单个数据源的配置面板（**底部弹层**，和「选择服务商 / 模型与已存服务」那几处同款）。
 *
 * ## 为什么是弹层而不是对话框
 *
 * 这一页的交互和 AI 设置页是同一类：填一个值 → 就地试 → 存。
 * AI 设置页那三处（选服务商、选模型、分割服务配置）走的都是 `AppBottomSheet`，
 * 这里再用 `AlertDialog` 就成了「同一个 App 两种浮层语汇」——
 * 用户刚在 AI 设置里习惯「下面升起来一块」，换到营养服务又变成中间弹个框。
 *
 * 随之丢掉的东西都是有意的：**没有「关闭」按钮**——
 * 弹层本来就能下滑 / 点遮罩关掉，再放一个关闭键是在替用户重复一遍手势。
 *
 * ## 没有公开 API 的源走只读分支
 *
 * 中国食物成分数据**不给输入框、不给测试按钮**，只解释为什么。
 * 给了输入框却不给可用的地址，是在骗用户填。
 */
@Composable
private fun SourceConfigSheet(
    id: NutritionSourceId,
    state: NutritionSourceState,
    maskedKey: String,
    testing: Boolean,
    onSave: (String) -> Unit,
    onDelete: () -> Unit,
    onTest: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val c = MaterialTheme.colorScheme
    var input by remember(id) { mutableStateOf("") }

    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        SheetHeader(id.label, onDismiss)

        Column(Modifier.fillMaxWidth().then(SheetBodyPadding)) {
            Text(
                id.purpose,
                style = MaterialTheme.typography.bodyMedium,
                color = c.onSurfaceVariant
            )

            if (!id.hasPublicApi) {
                // ⚠️ 如实说明，不编接口 —— 这一段就是这一行存在的全部意义
                Spacer(Modifier.height(12.dp))
                Text(
                    "国家级食物成分库确实存在（中国疾控中心 · 覆盖 31 省 1.2 万种食物）· " +
                        "但它没有面向公众的开放 API · 也没有公开的申请方式和计费页",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.onSurfaceVariant,
                    lineHeight = 22.sp
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "所以这里不提供填写入口 —— 编一个连不上的地址让你填，比不显示更糟。\n" +
                        "如需官方数据 · 正规路径是联系中国疾病预防控制中心营养与健康所获取授权。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.onSurfaceVariant,
                    lineHeight = 22.sp
                )
                Spacer(Modifier.height(14.dp))
                // ⚠️ 这一段刻意**做成不可点的文字**，不做成一行带箭头的列表项。
                // 做成列表项就会暗示「点一下能去到某个页面」，而这里没有那个页面可去 ——
                // 点了只是关掉面板。给一个通往空处的入口，比不给更糟。
                Text(
                    "替代方案：本地食物库已内置中文菜名数据 · 匹配不上时可用 AI 估算兜底",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.onSurface,
                    lineHeight = 22.sp
                )
            } else if (id.needsKey) {
                Spacer(Modifier.height(16.dp))
                if (state.hasKey) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "已保存 ",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onSurfaceVariant
                        )
                        Text(
                            maskedKey.ifBlank { "••••" },
                            style = MaterialTheme.typography.bodySmall,
                            color = c.primary
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
                // 走全 App 统一的输入框：弹层里它会自动切到实色底（LocalOverlayStyle），
                // 直接用 M3 的 OutlinedTextField 在浅色模式下会是一圈飘着的描边
                AppTextField(
                    value = input,
                    onValueChange = { input = it },
                    // 用密码遮罩：这里是明文输入，肩窥一下就漏了
                    visualTransformation = PasswordVisualTransformation(),
                    placeholder = if (state.hasKey) "填入新 Key 以替换" else "API Key"
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (id == NutritionSourceId.BOOHEE) "在 ai.boohee.com 控制台创建 API Key。保存后自动启用。"
                    else "免费申请 · api.data.gov · 留空直接点「测试连接」会用官方 DEMO_KEY 试（限 30 次/小时 · 50 次/天）",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.onSurfaceVariant,
                    lineHeight = 17.sp
                )
                Spacer(Modifier.height(6.dp))
                // ⚠️ 这个开关**必须存在**。2026-10-15 真机上发现：填了 Key、测试也通了，
                // 但状态一直是「已停用」且没有任何地方能打开它 —— 存 Key 不会顺手启用，
                // 而配置面板里只有「保存 / 测试 / 删除」。等于这个数据源**永远用不上**，
                // 界面上却一切正常（Key 在、状态 OK）。识别流程只问 `enabled`，
                // 不看 `lastStatus`，所以「测通了」和「会被调用」是两件事。
                ToggleSettingRow(
                    icon = EaseIcons.CloudQueue,
                    title = "启用这个数据源",
                    checked = state.enabled,
                    // 没 Key 就不给开：开了只会拿 DEMO_KEY 去烧官方额度，
                    // 用户还以为在用自己那把。先存 Key 再开。
                    enabled = state.hasKey,
                    onCheckedChange = onToggle
                )
                if (!state.hasKey) {
                    Text(
                        "先保存 Key 才能启用",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.outline
                    )
                }
            }
        }

        if (id.hasPublicApi) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                if (id.needsKey) {
                    EasePrimaryButton(
                        label = "保存 Key",
                        onClick = { onSave(input); input = "" },
                        enabled = input.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        TextButton(enabled = !testing && (id != NutritionSourceId.BOOHEE || state.hasKey), onClick = onTest) {
                            if (com.healthdiary.app.ui.components.showPending(testing)) {
                                com.healthdiary.app.ui.components.ActionActivity("连接中")
                            } else Text("测试连接", style = MaterialTheme.typography.labelMedium)
                        }
                        if (state.hasKey) {
                            // 和 AccountConfirmDialog 的「丢弃本机」同款：不可逆的那颗用 error 色
                            TextButton(onClick = onDelete) {
                                Text(
                                    "删除 Key",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.error
                                )
                            }
                        }
                    }
                } else {
                    // LOCAL / AI_ESTIMATE：这个开关就是这块面板唯一的动作
                    EasePrimaryButton(
                        label = if (state.enabled) "停用" else "启用",
                        onClick = { onToggle(!state.enabled) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
