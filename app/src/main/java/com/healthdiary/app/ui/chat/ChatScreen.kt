@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.healthdiary.app.ui.chat

import com.healthdiary.app.ui.components.EaseToolbarButton
import com.healthdiary.app.ui.components.glassBackdrop

import androidx.compose.ui.res.stringResource
import com.healthdiary.app.R
import androidx.activity.compose.BackHandler
import androidx.compose.material3.Checkbox
import com.healthdiary.app.ui.components.ConfirmDialog
import com.healthdiary.app.ui.navigation.navigateToRecordPage
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.data.ai.ChatTimeContext
import com.healthdiary.app.ui.theme.LocalMemberSkin
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.QuickAddPanel
import com.healthdiary.app.ui.components.MessageDialog

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.components.EaseCard
import com.healthdiary.app.ui.components.appCard
import com.healthdiary.app.data.entity.ChatMessageEntity
import com.healthdiary.app.ui.components.RollingNumber
import com.healthdiary.app.ui.components.SwipeRevealRow
import com.healthdiary.app.ui.components.pressScale
import com.healthdiary.app.ui.components.LocalCardTone
import com.healthdiary.app.ui.theme.InputFieldShape
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.LocalEaseTokens

// 输入示例的**目录**不在这里 —— 它在 `data/record/RecordExamples.kt`。
// 这个页面只负责把它渲染成可滑动的胶囊；加一种 AI 能力时改的是那个文件，
// 不用动这一页（需求六）。

/**
 * 这一轮「问了但没拿到回答」的那条用户消息是哪个；没有就是 null。
 *
 * 抽成纯函数是因为它依赖一个**别处看不见的约定**：发送失败的那一轮**不落 AI 消息行**
 * （见 `ChatViewModel.send`：失败时只写提示、直接 return）。
 * 所以「最后一条消息是用户自己发的」就等价于「这一轮没成功」——
 * 这个等式一旦哪天不成立（比如失败也落一条 AI 消息），这里的判断会**静默失效**：
 * 重发按钮该出现的时候不出现，而且不会报错。所以要有测试把它钉住。
 *
 * [busy] 时返回 null：请求还在路上，「还没回答」不等于「没回答成功」，
 * 这时候把重发按钮亮出来是误报。
 */
internal fun unansweredUserMessageId(
    messages: List<ChatMessageEntity>,
    busy: Boolean
): Long? = if (busy) null else messages.lastOrNull()?.takeIf { it.isUser }?.id


/**
 * 小易：用户提问，AI 依据**本地算好的数据摘要**回答；用户陈述一件事，AI 解析成待确认的记录。
 *
 * ⚠️ 它**仍然不是**「AI 帮用户写数据」：AI 只能产出一份草稿，
 * 落库只发生在用户点「确认添加」的那一刻（`ChatViewModel.confirmDrafts`）。
 * 这条是这个功能唯一的安全边界——模型听错了、算错了，用户看得见、改得动、可以不勾。
 * （这里原来写的是「只读 / 刻意不做写入」，那是加记录卡**之前**的情况，已经不成立了。）
 *
 * 视觉上刻意保持与其它页同一套语言：米白底 + 蓝色主调 + 白卡 + 极轻描边，
 * **不做深色科技风、不用大面积紫色、不加霓虹/粒子**。
 */
@Composable
fun ChatScreen(
    container: AppContainer,
    navController: NavController
) {
    val vm: ChatViewModel = viewModel { ChatViewModel(container) }
    val memberSkin = LocalMemberSkin.current
    var careSettingsOpen by rememberSaveable { mutableStateOf(false) }
    if (careSettingsOpen) com.healthdiary.app.ui.profile.XiaoyiCareSheet(container) { careSettingsOpen = false }
    val messages by vm.messages.collectAsStateWithLifecycle()
    val messagesLoaded by vm.messagesLoaded.collectAsStateWithLifecycle()
    val introSeen by container.settingsStore.chatIntroSeen.collectAsStateWithLifecycle(initialValue = true)
    var showFirstHint by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(messagesLoaded, introSeen) {
        if (messagesLoaded && !introSeen) {
            showFirstHint = messages.isEmpty()
            container.settingsStore.markChatIntroSeen()
        }
    }
    val busy by vm.busy.collectAsStateWithLifecycle()
    val note by vm.note.collectAsStateWithLifecycle()
    val configured by vm.configured.collectAsStateWithLifecycle()
    val adviceEnabled by vm.adviceEnabled.collectAsStateWithLifecycle()
    // 待确认的记录卡：按消息 id 索引，跟在各自那条回答下面
    val drafts by vm.drafts.collectAsStateWithLifecycle()
    val confirming by vm.confirming.collectAsStateWithLifecycle()
    // 分类表现查：用户刚新建的分类要能立刻在卡片里选到
    val categories by container.repository.expenseCategoryDao.observeByUsage()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val expenseCategories = remember(categories) {
        categories.filter { it.isIncome == 0 }
            .map { it.name }
    }

    var input by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    var editingMessageId by rememberSaveable { mutableStateOf<Long?>(null) }
    var inputBeforeEditing by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    val keyboard = LocalSoftwareKeyboardController.current
    // 点「你可以这样记录」里的示例 → 填词 + **把光标放进输入框**。
    // 不这么做的话用户得再点一下输入框才能改字，而示例本来就是给他改的。
    // ⚠️ 声明放在语音那块**之前**：语音识别完也要把光标放进输入框
    val inputFocus = remember { FocusRequester() }
    fun cancelEditing() {
        input = inputBeforeEditing
        inputBeforeEditing = TextFieldValue()
        editingMessageId = null
    }
    LaunchedEffect(editingMessageId) {
        if (editingMessageId != null) {
            inputFocus.requestFocus()
            keyboard?.show()
        }
    }
    // ⚠️ 2026-10-14：AI 语音输入**暂时下线**。
    //
    // 语音那一套（`ui/chat/VoiceInput.kt`：SpeechRecognizer、按住说话手势、录音浮层）
    // **代码还在、没有删**，但这里不再引用它 —— 没有引用就不会创建 SpeechRecognizer、
    // 不会碰麦克风、也不会占任何资源。等哪天要恢复，把下面这段接回去即可。
    //
    // 下线的原因：真机上识别链路始终没能稳定跑通（拿到的是 ERROR_CLIENT），
    // 与其让一个按下去不一定有反应的按钮留在页面上，不如先撤掉。

    /** 输入栏那个「＋」开的快速记录面板 */
    var quickAddOpen by remember { mutableStateOf(false) }
    /** 哪一条消息的操作菜单开着（长按弹出）。null = 没开 */
    var menuFor by remember { mutableStateOf<Long?>(null) }
    /**
     * 哪一条消息被左滑露出删除条了。null = 都收着。
     *
     * 和 [menuFor] 一样放在这里而不是行内部：**一次只允许开一行**，
     * 「滑开这条、上一条自己收回」必须有一个单一来源。
     *
     * ⚠️ 左滑删除是**点了就删、不弹确认**（需求要求的「直接删除」）。
     * 长按菜单那条路仍然弹确认弹窗——那是「精确删除」的入口，留着那道关。
     * 对话气泡的删除不会动已经写进饮食/开销的真实记录，误删的代价只是少一条对话。
     */
    var revealedId by remember { mutableStateOf<Long?>(null) }
    var deleteTargets by remember { mutableStateOf<List<ChatMessageEntity>?>(null) }
    var selectedUids by remember { mutableStateOf<Set<String>?>(null) }
    val selecting = selectedUids != null
    val selectedMessages = messages.filter { it.uid in selectedUids.orEmpty() }
    fun toggleSelection(message: ChatMessageEntity) {
        val selection = selectedUids ?: return
        selectedUids = if (message.uid in selection) selection - message.uid else selection + message.uid
    }
    BackHandler(selecting) { selectedUids = null }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchTarget by remember { mutableStateOf<Long?>(null) }
    var initialPositioned by remember { mutableStateOf(false) }
    var inputFocused by remember { mutableStateOf(false) }
    var viewportHeight by remember { mutableStateOf(0) }
    val keyboardHeight = WindowInsets.ime.getBottom(LocalDensity.current)
    val chatView = androidx.compose.ui.platform.LocalView.current
    // 同步捕获首屏基线 ID：新消息在进入组合的**第一帧**即被判定为 isNewInSession，
    // 避免 LaunchedEffect 晚一帧触发导致「先整段闪现再重头逐字打字」的画面跳变。
    val sessionBaselineIds = remember { mutableStateOf<Set<Long>?>(null) }
    val baselineIds: Set<Long>? = sessionBaselineIds.value ?: if (messagesLoaded) {
        messages.map { it.id }.toSet().also { sessionBaselineIds.value = it }
    } else null
    val finishedRevealIds = remember { androidx.compose.runtime.mutableStateListOf<Long>() }
    val finishedEntranceIds = remember { mutableSetOf<Long>() }
    val hapticFiredIds = remember { mutableSetOf<Long>() }
    val replyReactions = remember { androidx.compose.runtime.mutableStateMapOf<Long, Int>() }
    LaunchedEffect(messagesLoaded, messages.lastOrNull()?.id) {
        val base = sessionBaselineIds.value ?: return@LaunchedEffect
        val latest = messages.lastOrNull() ?: return@LaunchedEffect
        if (!latest.isUser && latest.id !in base && hapticFiredIds.add(latest.id)) {
            chatView.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
        }
    }
    // 这一轮没拿到回答的那条用户消息（发送失败 → 它旁边亮出重发按钮）
    val unansweredId = remember(messages, busy) { unansweredUserMessageId(messages, busy) }

    fun isNearBottom(): Boolean {
        val info = listState.layoutInfo
        val lastVisible = info.visibleItemsInfo.lastOrNull() ?: return true
        return lastVisible.index >= info.totalItemsCount - 2
    }

    // 有新消息就滚到底
    suspend fun scrollToLatest() {
        if (messages.isEmpty() && !busy && note == null) return
        if (messages.isEmpty()) {
            listState.scrollToItem(if (busy && note != null) 1 else 0)
            return
        }
        val last = messages.lastIndex + (if (busy) 1 else 0) + (if (note != null) 1 else 0)
        listState.scrollToItem(last)
        // A long final bubble must show its bottom, rather than just its first line.
        listState.layoutInfo.visibleItemsInfo.lastOrNull { it.index == last }?.let {
            listState.scrollBy(it.size.toFloat())
        }
    }
    LaunchedEffect(messagesLoaded, messages.lastOrNull()?.id, busy, note) {
        if (messagesLoaded && !selecting) {
            scrollToLatest()
            initialPositioned = true
        }
    }
    // Follow each actual viewport resize during IME animation and multi-line typing.
    // Manual history browsing remains available once the viewport stops changing.
    LaunchedEffect(keyboardHeight, viewportHeight, inputFocused, searchOpen) {
        if (messagesLoaded && inputFocused && keyboardHeight > 0 && viewportHeight > 0 && !searchOpen) {
            scrollToLatest()
        }
    }

    com.healthdiary.app.ui.components.ScrollingGlassHeader(
        state = listState,
        heading = {
            Column(Modifier.fillMaxWidth()) {
                if (selecting) {
                    SubTopBar("已选 ${selectedMessages.size} 条", onBack = { selectedUids = null }) {
                        EaseToolbarButton(EaseIcons.DeleteOutline, "删除", { deleteTargets = selectedMessages },
                            enabled = selectedMessages.isNotEmpty(), tint = MaterialTheme.colorScheme.error)
                    }
                } else SubTopBar(stringResource(R.string.tool_chat), onBack = { navController.popBackStack() }) {
                    EaseToolbarButton(EaseIcons.CareMessage, "关心", { careSettingsOpen = true })
                    EaseToolbarButton(EaseIcons.Search, "搜索", { searchOpen = true })
                }

                // ⚠️ 开关关掉时**只说这一句**，不再叠下面那句「去填 Key」：
                // 两件事同时成立时，让用户去填 Key 是把他往错的方向指 —— 填了也不会通。
                if (!adviceEnabled) {
                    ChatNoticeBanner("已关闭「AI 建议」：这里不会把你的数据发给 AI。可在「设置 → AI 与识别」里重新打开。")
                } else if (!configured) {
                    ChatNoticeBanner("还没配置 AI：去「设置 → AI 服务」填好 Key 就能提问了。")
                }

            }
        }
    ) { topInset ->
        val density = LocalDensity.current
        val canSampleBottom = com.healthdiary.app.ui.theme.LocalGlassBlur.current && chatView.isHardwareAccelerated
        val inputBackdrop = remember { dev.chrisbanes.haze.HazeState() }.takeIf { canSampleBottom }
        var floatingInputPx by remember { mutableIntStateOf(0) }
        val navBottomInset = com.healthdiary.app.ui.components.navigationBarBottomInset()
        val imeBottomDp = with(density) { keyboardHeight.toDp() }
        val measuredInputDp = if (floatingInputPx > 0) with(density) { floatingInputPx.toDp() } else 84.dp
        val listBottomPadding = (if (selecting) navBottomInset + 16.dp else measuredInputDp + maxOf(navBottomInset, imeBottomDp) + 8.dp)

        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (inputBackdrop != null) Modifier.glassBackdrop(inputBackdrop) else Modifier)
                    .semantics { contentDescription = "聊天消息列表" }
                    .onSizeChanged { viewportHeight = it.height }
                    .graphicsLayer { alpha = if (initialPositioned) 1f else 0f },
                contentPadding = PaddingValues(start = 16.dp, top = topInset, end = 16.dp, bottom = listBottomPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

            itemsIndexed(messages, key = { _, message -> message.id }) { index, m ->
                // 菜单锚点：抓被长按那条气泡在窗口里的位置，浮层据此贴上去。
                // **必须抓气泡自己的位置**（不是整个列表项）——列表项是整屏宽，
                // 拿它居中会让菜单飘到屏幕正中，而不是贴在那条消息上方
                var anchor by remember(m.id) { mutableStateOf(IntRect.Zero) }
                // 重发按钮只挂在这一轮真正没拿到回答的那条上（见 [unansweredUserMessageId]）
                val forceResend = m.id == unansweredId
                val menuActions = remember(m, busy) {
                    buildList {
                        // 「AI 答了、但答得不对」走这里（需求：「回答不满意时出现刷新按钮」）。
                        // 只有用户消息能重发——重发一句 AI 的话没有意义
                        if (m.isUser) {
                            if (!busy) add(MessageAction("重新编辑", EaseIcons.Edit) {
                                if (editingMessageId == null) inputBeforeEditing = input
                                editingMessageId = m.id
                                input = TextFieldValue(m.text, selection = TextRange(m.text.length))
                                menuFor = null
                                revealedId = null
                                // Selecting another source while editing should also restore focus.
                                runCatching { inputFocus.requestFocus() }
                                keyboard?.show()
                            })
                            add(MessageAction("重新发送", EaseIcons.Refresh) { menuFor = null; vm.resend(m) })
                        }
                        add(MessageAction("多选", EaseIcons.CheckCircle) {
                            menuFor = null
                            revealedId = null
                            keyboard?.hide()
                            selectedUids = setOf(m.uid)
                        })
                        add(MessageAction("删除这条", EaseIcons.DeleteOutline, destructive = true) {
                            menuFor = null
                            deleteTargets = listOf(m)
                        })
                    }
                }

                val selected = m.uid in selectedUids.orEmpty()
                val isNewInSession = baselineIds != null && m.id !in baselineIds
                val isFreshReply = !m.isUser && isNewInSession && m.id !in finishedRevealIds
                val isFreshEntrance = isNewInSession && m.id !in finishedEntranceIds
                val reactionIndex = replyReactions[m.id]
                val bubble: @Composable () -> Unit = {
                    Bubble(
                        m = m,
                        highlighted = selected || menuFor == m.id || searchTarget == m.id,
                        fresh = isFreshEntrance,
                        animateTypewriter = isFreshReply,
                        reactionIndex = reactionIndex,
                        onDoubleTapReact = if (!m.isUser && !selecting) {
                            {
                                val next = when (val cur = replyReactions[m.id]) {
                                    null -> 0
                                    0 -> 1
                                    1 -> 2
                                    else -> null
                                }
                                if (next == null) replyReactions.remove(m.id) else replyReactions[m.id] = next
                                val haptic = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R)
                                    android.view.HapticFeedbackConstants.CONFIRM
                                else android.view.HapticFeedbackConstants.CLOCK_TICK
                                chatView.performHapticFeedback(haptic)
                            }
                        } else null,
                        onEntranceDone = { finishedEntranceIds.add(m.id) },
                        onRevealStep = {
                            if (!selecting && !searchOpen && !listState.isScrollInProgress && isNearBottom()) {
                                scope.launch { scrollToLatest() }
                            }
                        },
                        onRevealDone = {
                            if (m.id !in finishedRevealIds) finishedRevealIds.add(m.id)
                            if (!selecting && !searchOpen && !listState.isScrollInProgress && isNearBottom()) {
                                scope.launch { scrollToLatest() }
                            }
                        },
                        onBounds = { anchor = it },
                        onLongPress = {
                            if (selecting) toggleSelection(m) else {
                                menuFor = m.id
                                revealedId = null
                            }
                        },
                        onClick = {
                            if (selecting) toggleSelection(m)
                            else if (revealedId == m.id) revealedId = null
                        },
                        onResend = { vm.resend(m) },
                        showResend = forceResend && !selecting
                    )
                }
                Column {
                    val previousAt = messages.getOrNull(index - 1)?.createdAt
                    val timestamp = remember(m.createdAt, m.uid, previousAt) {
                        ChatTimeContext.timelineLabel(m, previousAt, java.time.ZoneId.systemDefault())
                    }
                    if (timestamp != null) {
                        Text(
                            timestamp,
                            modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    // 左滑这条气泡 → 露出删除条。**只包气泡、不包记录卡**：
                    // 卡片里有输入框，横向拖动在输入框里是挪光标/选文字的意思，
                    // 在外层再挂一个横向手势会和它抢。
                    if (selecting) Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = selected,
                            onCheckedChange = { toggleSelection(m) },
                            modifier = Modifier.semantics { contentDescription = "选择消息" }
                        )
                        Box(Modifier.weight(1f)) { bubble() }
                    } else SwipeRevealRow(
                        revealed = revealedId == m.id,
                        onReveal = {
                            revealedId = m.id
                            menuFor = null   // 两个浮层不同时开
                        },
                        onClose = { if (revealedId == m.id) revealedId = null },
                        onDelete = {
                            revealedId = null
                            vm.deleteMessages(listOf(m))
                        },
                        content = {
                            bubble()
                        }
                    )
                    // 记录卡紧跟在它那条回答下面（同一轮里 AI 说「识别到…」，
                    // 下一轮才是别的话题，卡片飘到别处就对不上了）；新回复打字完成后平滑展开
                    drafts[m.id]?.takeIf { it.status != com.healthdiary.app.data.record.DraftStatus.CANCELLED }?.let { box ->
                        AnimatedVisibility(
                            visible = !isFreshReply,
                            enter = fadeIn(tween(200)) + expandVertically(tween(220))
                        ) {
                        Column {
                        Spacer(Modifier.height(6.dp))
                        Box(
                            Modifier
                                .onGloballyPositioned { anchor = it.boundsInWindow().roundToIntRect() }
                                .longPressable {
                                    if (!selecting) {
                                        menuFor = m.id
                                        revealedId = null
                                    }
                                }
                        ) {
                            RecordDraftCard(
                                box = box,
                                confirming = m.id in confirming,
                                categories = expenseCategories,
                                messageTime = m.createdAt,
                                onToggle = { d, checked -> vm.toggleDraft(m.id, d.key, checked) },
                                onEdit = { d -> vm.updateDraft(m.id, d) },
                                onConfirm = { vm.confirmDrafts(m) },
                                onCancel = { vm.cancelDrafts(m) },
                                onView = { d ->
                                    if (d.kind == com.healthdiary.app.data.record.RecordKind.STEPS && !d.dateResolved) vm.prepareLegacySteps(m, d)
                                    else {
                                    val route = when (d.kind) {
                                        com.healthdiary.app.data.record.RecordKind.FOOD -> { com.healthdiary.app.ui.diet.DietNavigation.pendingDate.value = d.date; com.healthdiary.app.ui.navigation.Routes.DIET }
                                        com.healthdiary.app.data.record.RecordKind.STEPS, com.healthdiary.app.data.record.RecordKind.EXERCISE -> { com.healthdiary.app.ui.exercise.ExerciseNavigation.pendingDate.value = d.date; com.healthdiary.app.ui.navigation.Routes.EXERCISE }
                                        com.healthdiary.app.data.record.RecordKind.AGENDA -> "agenda?date=${d.date}"
                                        com.healthdiary.app.data.record.RecordKind.WATER -> { com.healthdiary.app.ui.navigation.RecordNavigation.waterDate.value = d.date; com.healthdiary.app.ui.navigation.Routes.WATER }
                                        com.healthdiary.app.data.record.RecordKind.SLEEP, com.healthdiary.app.data.record.RecordKind.NAP -> com.healthdiary.app.ui.navigation.Routes.SLEEP
                                        com.healthdiary.app.data.record.RecordKind.WEIGHT, com.healthdiary.app.data.record.RecordKind.HEIGHT -> com.healthdiary.app.ui.navigation.Routes.BODY
                                        com.healthdiary.app.data.record.RecordKind.EXPENSE -> { com.healthdiary.app.ui.navigation.RecordNavigation.expenseRecord.value = d; com.healthdiary.app.ui.navigation.RecordNavigation.expenseDate.value = d.date; com.healthdiary.app.ui.navigation.Routes.EXPENSES }
                                        com.healthdiary.app.data.record.RecordKind.STUDY -> com.healthdiary.app.ui.navigation.Routes.STUDY_RECORDS
                                        com.healthdiary.app.data.record.RecordKind.NOTE -> com.healthdiary.app.ui.navigation.Routes.NOTES
                                        com.healthdiary.app.data.record.RecordKind.GYM -> { com.healthdiary.app.ui.exercise.ExerciseNavigation.pendingDate.value = d.date; com.healthdiary.app.ui.navigation.Routes.EXERCISE }
            com.healthdiary.app.data.record.RecordKind.BLOOD_SUGAR -> com.healthdiary.app.ui.navigation.Routes.BLOOD_SUGAR
            com.healthdiary.app.data.record.RecordKind.BLOOD_PRESSURE -> com.healthdiary.app.ui.navigation.Routes.BLOOD_PRESSURE
                                    }
                                    navController.navigateToRecordPage(route)
                                    }
                                }
                            )
                            if (selecting) {
                                Box(Modifier.matchParentSize().clickable { toggleSelection(m) })
                            }
                        }
                        }
                        }
                    }
                }

                MessageActionMenu(
                    expanded = menuFor == m.id,
                    anchor = anchor,
                    onDismiss = { menuFor = null },
                    actions = menuActions
                )
            }

            if (busy) {
                val latestUserText = messages.lastOrNull { it.isUser }?.text.orEmpty()
                item(key = "thinking") {
                    SkinReplyBubble(memberSkin, thinking = true) { ThinkingRow(latestUserText) }
                }
            }
            note?.let { n -> item(key = "notice") {
                SkinReplyBubble(memberSkin) {
                    Text(n, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            } }

        }

        if (!selecting) Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .onSizeChanged { if (it.height > 0) floatingInputPx = it.height }
        ) {
            if (showFirstHint && messages.isEmpty() && keyboardHeight == 0) {
                SkinReplyBubble(memberSkin, Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Text("说「以后叫我小满」让我记住你的称呼 也可以说「午饭吃了鸡腿和米饭」记一餐",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            if (editingMessageId != null) {
                val dark = com.healthdiary.app.ui.theme.LocalDarkTheme.current
                val editShape = RoundedCornerShape(18.dp)
                Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                    com.healthdiary.app.ui.components.LiquidGlassSurface(
                        shape = editShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                0.75.dp,
                                if (dark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.08f),
                                editShape
                            ),
                        backdrop = inputBackdrop,
                        elevation = 0.dp,
                        fillAlpha = 0.16f,
                        blurRadius = 5.dp,
                        refraction = 0.dp,
                        showRim = false
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("重新编辑", style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary)
                                Text("修改后作为新消息发送 保留原对话", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { cancelEditing() }) { Text("取消编辑") }
                        }
                    }
                }
            }
            InputBar(
                input = input,
                focusRequester = inputFocus,
                onInputChange = { input = it },
                onFocusChange = { inputFocused = it },
                busy = busy,
                editing = editingMessageId != null,
                backdrop = inputBackdrop,
                onSend = {
                    if (input.text.isNotBlank() && !busy) {
                        val q = input.text
                        input = if (editingMessageId != null) inputBeforeEditing else TextFieldValue()
                        inputBeforeEditing = TextFieldValue()
                        editingMessageId = null
                        vm.ask(q)
                    }
                }
            )
        }
        }
    }

    if (searchOpen) {
        val results = remember(messages, searchQuery) {
            searchChatHistory(messages, searchQuery)
        }
        AppBottomSheet(onDismiss = { searchOpen = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).imePadding()) {
                Text("搜索聊天记录", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(searchQuery, { searchQuery = it }, singleLine = true,
                    placeholder = { Text("搜索聊天内容或日期") },
                    leadingIcon = { Icon(EaseIcons.Search, null) }, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), shape = InputFieldShape)
                Text(if (searchQuery.isBlank()) "支持关键词、11月2日、2026-11-02、今天、昨天" else "找到 ${results.size} 条记录 · 点击定位原文",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
                    items(results, key = { it.id }) { message ->
                        Column(Modifier.fillMaxWidth().clickable {
                            searchOpen = false
                            searchTarget = message.id
                            scope.launch {
                                val index = messages.indexOfFirst { it.id == message.id }
                                if (index >= 0) listState.scrollToItem(index)
                            }
                        }.padding(vertical = 12.dp)) {
                            Text((if (message.isUser) "我" else "小易") + " · " +
                                java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.CHINA).format(java.util.Date(message.createdAt)),
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(if (message.isUser) message.text else com.healthdiary.app.util.AppCopy.concise(message.text), maxLines = 3, overflow = TextOverflow.Ellipsis, translate = !message.isUser,
                                style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
    deleteTargets?.let { targets ->
        ConfirmDialog(
            title = if (selecting) "删除选中的 ${targets.size} 条对话？" else "删除这条对话？",
            message = "已保存的饮食、开销等记录仍可在对应页面查看和管理",
            confirmText = "删除",
            danger = true,
            onConfirm = {
                val selection = selectedUids
                deleteTargets = null
                vm.deleteMessages(targets) {
                    if (selectedUids == selection) selectedUids = null
                    if (targets.any { it.id == editingMessageId }) cancelEditing()
                }
            },
            onDismiss = { deleteTargets = null }
        )
    }
}

@Composable
private fun ChatNoticeBanner(text: String) {
    SkinReplyBubble(LocalMemberSkin.current, Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

private fun thinkingWhispersFor(userText: String): List<String> {
    val q = userText.trim()
    val isRecordRequest = listOf(
        "帮我记", "记一下", "记下", "记录", "记一笔", "吃了", "喝了", "跑了", "爬坡",
        "花了", "体重", "睡了", "步数", "打卡", "支出", "开销", "早餐", "午餐", "晚餐", "夜宵"
    ).any { it in q }
    val isHealthReview = listOf(
        "今天", "这周", "本周", "最近", "热量", "缺口", "怎么吃", "食谱",
        "计划", "减脂", "运动", "饮食", "睡眠", "趋势", "复盘", "体重"
    ).any { it in q }
    return when {
        isRecordRequest -> listOf("正在整理记录…", "核对一下细节…", "马上就好…")
        isHealthReview -> listOf("小易正在想…", "结合近况看看…", "组织一下回复…")
        else -> listOf("小易正在想…", "组织一下回复…", "马上就好…")
    }
}

@Composable
private fun ThinkingRow(latestUserText: String = "") {
    val colors = MaterialTheme.colorScheme
    val motion = !com.healthdiary.app.ui.components.LocalReducedMotion.current
    val whispers = remember(latestUserText) { thinkingWhispersFor(latestUserText) }
    var whisperIdx by remember(whispers) { mutableIntStateOf(0) }
    LaunchedEffect(motion, whispers) {
        if (!motion || whispers.size <= 1) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(2600)
            whisperIdx = (whisperIdx + 1) % whispers.size
        }
    }
    val phase = if (motion) {
        val infinite = rememberInfiniteTransition(label = "xiaoyiThinking")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * kotlin.math.PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(1150, easing = LinearEasing), RepeatMode.Restart),
            label = "xiaoyiWavePhase"
        ).value
    } else 0f

    Row(
        Modifier
            .semantics { contentDescription = "小易正在回复" }
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(18.dp)
        ) {
            val dotColors = listOf(
                colors.primary.copy(alpha = 0.85f),
                lerp(colors.primary, colors.tertiary, 0.45f).copy(alpha = 0.85f),
                colors.tertiary.copy(alpha = 0.85f)
            )
            repeat(3) { index ->
                val raw = kotlin.math.sin(phase - index * 0.9f).toFloat()
                val lift = if (motion) -maxOf(0f, raw) * 3.8f else 0f
                val scale = if (motion) 0.88f + maxOf(0f, raw) * 0.24f else 1f
                val dotAlpha = if (motion) 0.42f + maxOf(0f, raw) * 0.58f else 0.78f
                Box(
                    Modifier
                        .size(5.dp)
                        .graphicsLayer {
                            translationY = lift.dp.toPx()
                            scaleX = scale
                            scaleY = scale
                            alpha = dotAlpha
                        }
                        .clip(CircleShape)
                        .background(dotColors[index])
                )
            }
        }
        androidx.compose.animation.AnimatedContent(
            targetState = whispers[whisperIdx],
            transitionSpec = {
                (androidx.compose.animation.slideInVertically(tween(220)) { it / 2 } + fadeIn(tween(180)))
                    .togetherWith(
                        androidx.compose.animation.slideOutVertically(tween(160)) { -it / 2 } +
                            androidx.compose.animation.fadeOut(tween(140))
                    )
            },
            label = "xiaoyiWhisper"
        ) { line ->
            Text(
                line,
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant.copy(alpha = 0.82f)
            )
        }
    }
}

/**
 * 输入框与发送按钮的**共同高度**（2026-10-11）。
 *
 * 两个值必须一起取它，才有「上下边缘对齐」可言：之前输入框是 OutlinedTextField
 * 自己的 56dp 下限，按钮写死 46dp —— 空输入时两个东西一高一矮，
 * 底边对上了、顶边差 10dp，看着像没对齐。
 *
 * 56 → 60：需求要「稍微饱满一点」，只加 4dp，不是把输入区加高。
 */
private val InputRowHeight = 60.dp

/**
 * 底部输入区：**[输入框] [拍照] [＋] [发送]**。
 *
 * ```
 *  想记录什么？直接告诉小易……        ( 📷 ) ( ＋ ) ( ➤ )
 * ```
 *
 * ## 为什么这里会有拍照和加号
 *
 * 聊天页是**二级页**，全局那颗悬浮的「拍照 + 加号」组合在这一页**不显示**
 * （见 `HealthDiaryRoot` 里 `showBottomBar = visibleMainRoute in Routes.mainTab`）。
 * 所以在这一页要拍照 / 快捷记录，就得把这两个入口放在输入栏里 ——
 * 它们去的还是**原来那两个地方**，没有新开路径：
 * 拍照 → 食物拍照识别；加号 → 复用同一个 `QuickAddPanel`。
 *
 * 视觉上四个元素**垂直居中**、按钮统一 44dp 圆，和全局那两颗浮动键是同一套语言。
 */
@Composable
internal fun InputBar(
    input: TextFieldValue,
    focusRequester: FocusRequester,
    onInputChange: (TextFieldValue) -> Unit,
    onFocusChange: (Boolean) -> Unit,
    busy: Boolean,
    editing: Boolean = false,
    backdrop: dev.chrisbanes.haze.HazeState? = null,
    onSend: () -> Unit
) {
    val canSend = input.text.isNotBlank() && !busy
    val colors = MaterialTheme.colorScheme
    val dark = com.healthdiary.app.ui.theme.LocalDarkTheme.current
    val inputStyle = com.healthdiary.app.ui.components.measuredTextStyle(
        input.text.ifBlank { "和小易说点什么…" },
        MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface, lineHeight = 22.sp),
        compact = true
    )
    val capsuleShape = RoundedCornerShape(28.dp)
    Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
        com.healthdiary.app.ui.components.LiquidGlassSurface(
            shape = capsuleShape,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    0.75.dp,
                    if (dark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.08f),
                    capsuleShape
                ),
            backdrop = backdrop,
            elevation = 0.dp,
            fillAlpha = 0.14f,
            blurRadius = 5.dp,
            refraction = 0.dp,
            showRim = false
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                androidx.compose.foundation.text.BasicTextField(
                    value = input,
                    onValueChange = onInputChange,
                    maxLines = 4,
                    textStyle = inputStyle,
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSend = { if (canSend) onSend() }),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp, max = 136.dp)
                        .focusRequester(focusRequester)
                        .onFocusChanged { onFocusChange(it.isFocused) },
                    decorationBox = { inner ->
                        Box(Modifier.heightIn(min = 48.dp).padding(vertical = 12.dp), contentAlignment = Alignment.CenterStart) {
                            if (input.text.isEmpty()) com.healthdiary.app.ui.components.EaseText(
                                "和小易说点什么…",
                                style = inputStyle,
                                color = colors.onSurfaceVariant
                            )
                            inner()
                        }
                    }
                )
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = onSend, enabled = canSend, modifier = Modifier.size(48.dp)) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (canSend) colors.primary else colors.onSurface.copy(alpha = .08f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            EaseIcons.SendUp,
                            if (editing) "修改并发送" else "发送",
                            tint = if (canSend) colors.onPrimary else colors.onSurfaceVariant.copy(alpha = .5f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

/** 麦克风与发送键共用的尺寸 */
private val IconButtonSize = 44.dp

/** 气泡最宽占这一行多少。比这更长的文字换行，比这更短的气泡就贴着文字收窄 */
private const val BubbleMaxWidthFraction = 0.86f

/**
 * 一条消息气泡：用户靠右、AI 靠左。
 *
 * AI 回答**淡入 + 上移 8dp**（约 280ms），像"回答是刚写出来的"；
 * 这个动画只作用在这一条气泡上，页面其它区域完全不动。
 *
 * ## 宽度跟着文字走
 *
 * 气泡（有底色的那块）宽度 = **文字实际长度**，"好"/ "hi" 就是一个小方块；
 * 上限是这一行的 [BubbleMaxWidthFraction]，超了就换行。
 *
 * 实现上不能直接给 Text 挂 `fillMaxWidth(0.86f)` —— 那会让每条气泡不管几个字都撑满 86%。
 * 用 `BoxWithConstraints` 读出这一行的可用宽度、算成上限、挂 `widthIn(max = …)`：
 * 这样盒子**跟着文字收**，两侧再没有多余空间 ——
 * [ResendButton] 因此能紧贴着气泡（需求点名），气泡和屏幕边缘的距离也不会莫名变宽。
 */
@Composable
internal fun Bubble(
    m: ChatMessageEntity,
    /** 正被长按（菜单开着）：轻微放大 + 底色加深，提示「刚才按的是这条」 */
    highlighted: Boolean,
    onBounds: (IntRect) -> Unit,
    onLongPress: () -> Unit,
    /** 点气泡本体。目前只用来收起左滑露出的删除条或跳过打字机动画 */
    onClick: () -> Unit,
    onResend: () -> Unit,
    showResend: Boolean,
    fresh: Boolean = false,
    animateTypewriter: Boolean = false,
    reactionIndex: Int? = null,
    onDoubleTapReact: (() -> Unit)? = null,
    onEntranceDone: () -> Unit = {},
    onRevealStep: () -> Unit = {},
    onRevealDone: () -> Unit = {}
) {
    val isUser = m.isUser
    val skin = LocalMemberSkin.current
    val motion = !com.healthdiary.app.ui.components.LocalReducedMotion.current
    val bubbleShape = remember(isUser) { ChatBubbleShape(isUser) }
    val base = chatBubbleColor(MaterialTheme.colorScheme, isUser, com.healthdiary.app.ui.theme.LocalDarkTheme.current)
    val bg by animateColorAsState(
        targetValue = if (highlighted) lerp(base, Color.Black, 0.10f) else base,
        animationSpec = tween(140),
        label = "bubbleHighlight"
    )
    // 实时新到达的气泡轻柔浮现，不因过强缩放与逐字展开打架
    val entranceScale = remember(m.id) { Animatable(if (fresh && motion) 0.95f else 1f) }
    val entranceAlpha = remember(m.id) { Animatable(if (fresh && motion) 0f else 1f) }
    val entranceOffsetY = remember(m.id) { Animatable(if (fresh && motion) 10f else 0f) }
    val reactBounce = remember(m.id) { Animatable(1f) }
    val burstProgress = remember(m.id) { Animatable(0f) }
    var skipTypewriterSignal by remember(m.id) { mutableIntStateOf(0) }

    LaunchedEffect(m.id, fresh) {
        if (fresh && motion) {
            try {
                kotlinx.coroutines.coroutineScope {
                    launch { entranceAlpha.animateTo(1f, tween(210, easing = FastOutSlowInEasing)) }
                    launch {
                        entranceScale.animateTo(
                            1f,
                            androidx.compose.animation.core.spring(dampingRatio = 0.56f, stiffness = 420f)
                        )
                    }
                    launch {
                        entranceOffsetY.animateTo(
                            0f,
                            androidx.compose.animation.core.spring(dampingRatio = 0.68f, stiffness = 400f)
                        )
                    }
                }
            } finally {
                onEntranceDone()
            }
        } else if (fresh) {
            onEntranceDone()
        }
    }

    LaunchedEffect(reactionIndex) {
        if (reactionIndex != null && motion) {
            kotlinx.coroutines.coroutineScope {
                launch {
                    reactBounce.snapTo(0.95f)
                    reactBounce.animateTo(1.04f, tween(110, easing = FastOutSlowInEasing))
                    reactBounce.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = 460f))
                }
                launch {
                    burstProgress.snapTo(0f)
                    burstProgress.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
                    burstProgress.snapTo(0f)
                }
            }
        }
    }

    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = entranceAlpha.value
                translationY = entranceOffsetY.value.dp.toPx()
                val s = entranceScale.value * reactBounce.value
                scaleX = s
                scaleY = s
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(
                    pivotFractionX = if (isUser) 0.94f else 0.06f,
                    pivotFractionY = 0.88f
                )
            },
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isUser && showResend) {
            ResendButton(onClick = onResend)
            Spacer(Modifier.width(6.dp))
        }
        BoxWithConstraints {
            val maxBubbleWidth = maxWidth * BubbleMaxWidthFraction
            val handleTap = {
                if (animateTypewriter) skipTypewriterSignal++
                onClick()
            }
            val touch = Modifier
                .onGloballyPositioned { onBounds(it.boundsInWindow().roundToIntRect()) }
                .longPressable(
                    onClick = handleTap,
                    onLongPress = onLongPress,
                    // 打字机进行中不挂双击监听，确保单击立刻跳过逐字动画（0ms 响应）；完成后恢复双击彩蛋
                    onDoubleClick = if (animateTypewriter) null else onDoubleTapReact
                )
            val style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 22.sp)
            if (!isUser) {
                val reactionEmoji = when (reactionIndex) {
                    0 -> "♥"
                    1 -> "✨"
                    2 -> "👍"
                    else -> null
                }
                val colors = MaterialTheme.colorScheme
                Box(Modifier.padding(bottom = if (reactionEmoji != null) 8.dp else 0.dp)) {
                    SkinReplyBubble(skin, Modifier.widthIn(max = maxBubbleWidth), highlighted, bubbleModifier = touch) {
                        AssistantReplyText(
                            text = m.text,
                            animateReveal = animateTypewriter,
                            skipSignal = skipTypewriterSignal,
                            onRevealStep = onRevealStep,
                            onRevealDone = onRevealDone
                        )
                    }
                    // 双击彩蛋：绽放星点微光 + 贴在气泡右下角的小表情贴纸
                    if (burstProgress.value > 0.01f && burstProgress.value < 0.99f) {
                        androidx.compose.foundation.Canvas(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .size(54.dp)
                        ) {
                            val p = burstProgress.value
                            val fade = (1f - p).coerceIn(0f, 1f)
                            val cx = size.width * 0.65f
                            val cy = size.height * 0.65f
                            val sparkColors = listOf(colors.primary, colors.tertiary, Color(0xFFF08A6C))
                            for (i in 0 until 6) {
                                val angle = (i * 60.0 - 25.0) * kotlin.math.PI / 180.0
                                val dist = (8f + 22f * p).dp.toPx()
                                val sx = cx + (kotlin.math.cos(angle) * dist).toFloat()
                                val sy = cy + (kotlin.math.sin(angle) * dist).toFloat()
                                drawCircle(
                                    color = sparkColors[i % sparkColors.size].copy(alpha = fade * 0.85f),
                                    radius = (3.4f * (1f - p * 0.45f)).dp.toPx(),
                                    center = androidx.compose.ui.geometry.Offset(sx, sy)
                                )
                            }
                        }
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = reactionEmoji != null,
                        enter = androidx.compose.animation.scaleIn(
                            androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 500f)
                        ) + fadeIn(tween(150)),
                        exit = androidx.compose.animation.scaleOut(tween(120)) + androidx.compose.animation.fadeOut(tween(120)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 10.dp)
                            .graphicsLayer { translationY = 8.dp.toPx() }
                    ) {
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(colors.surface)
                                .border(0.85.dp, colors.primary.copy(alpha = 0.28f), CircleShape)
                                .clickable { onDoubleTapReact?.invoke() }
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                reactionEmoji.orEmpty(),
                                fontSize = 11.sp,
                                color = if (reactionIndex == 0) Color(0xFFE05A6E) else colors.primary
                            )
                        }
                    }
                }
            } else {
                Text(m.text, style = style, color = MaterialTheme.colorScheme.onSurface, translate = false,
                    modifier = Modifier.widthIn(max = maxBubbleWidth).clip(bubbleShape).background(bg)
                        .then(touch).padding(horizontal = 16.dp, vertical = 12.dp))
            }
        }
    }
}

/**
 * 重发：把这条消息原样再发给 AI 一次。
 *
 * ## 什么时候才出现
 *
 * **不是常显**（需求：「发送失败或者回答不满意时才出现」）。它只在
 * 「这条用户消息是最后一条、且 AI 没给出回答」时冒出来——发送失败的那一轮
 * 不落 AI 消息行，所以失败之后最后一条正好就是那句用户消息，这个条件等价于「这一轮没成功」。
 *
 * 常显的坏处很实在：每一句用户消息旁边都挂个图标，而它 99% 的时候用不上，
 * 白白把气泡左侧挤出一块空白（气泡本来就要「文字多长就多长」，见 [Bubble]）。
 * 「AI 答得不对，但确实答了」那种情况走长按菜单里的「重新发送」。
 *
 * ## 为什么在**左侧**
 *
 * 用户的气泡本来就贴着屏幕右边缘（`Arrangement.End`），再往右就出屏了；
 * 左侧是这条气泡旁边唯一空着的地方。
 */
@Composable
private fun ResendButton(onClick: () -> Unit) {
    val tap = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(30.dp)
            .clip(CircleShape)
            .clickable(interactionSource = tap, indication = null, onClick = onClick)
            .pressScale(0.88f, tap),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            EaseIcons.Refresh,
            contentDescription = "重新发送这条",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
    }
}

/**
 * 长按（+ 可选的点击）手势。
 *
 * 用 `combinedClickable` 而不是自己写 `pointerInput`：
 * 它自带涟漪与无障碍的「长按」动作，而且**onClick 必须给一个**——
 * 少了它就没有 combinedClickable 可用，只能用 detectTapGestures 手搓一套，
 * 那套在气泡里还会和文字选择打架。
 *
 * 气泡的 onClick 只用来收起左滑露出的删除条（没有别的点击行为），
 * 记录卡那个调用点仍然传空实现。
 */
@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.longPressable(
    onClick: () -> Unit = {},
    onDoubleClick: (() -> Unit)? = null,
    onLongPress: () -> Unit
): Modifier = combinedClickable(onClick = onClick, onLongClick = onLongPress, onDoubleClick = onDoubleClick)

