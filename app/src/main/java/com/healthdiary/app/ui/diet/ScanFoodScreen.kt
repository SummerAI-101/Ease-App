package com.healthdiary.app.ui.diet

import com.healthdiary.app.ui.components.EaseActivityDots
import com.healthdiary.app.data.nutrition.source.BooheeNutrient

import com.healthdiary.app.ui.components.EaseToolbarButton

import com.healthdiary.app.ui.navigation.navigateToMainTab
import com.healthdiary.app.ui.navigation.navigateToRecordPage

import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.components.AppTextField
import com.healthdiary.app.ui.icons.EaseIcons

import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.BuildConfig
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.FoodUnit
import com.healthdiary.app.data.FoodUnitSpec
import com.healthdiary.app.data.FoodUnitStore
import com.healthdiary.app.data.FoodUnits
import com.healthdiary.app.data.oneServingText
import com.healthdiary.app.data.servingsApproxText
import com.healthdiary.app.data.entity.DayCardEntity
import com.healthdiary.app.data.entity.FoodEntity
import com.healthdiary.app.data.entity.ScanFeedbackReasons
import com.healthdiary.app.data.ai.ScanModelChoice
import com.healthdiary.app.data.foodscan.ScanFailure
import com.healthdiary.app.data.foodscan.ScanFailureKind
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.healthdiary.app.ui.components.EaseCard
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.pressScale
import com.healthdiary.app.ui.components.rememberIntroFloatState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.SolidColor
import com.healthdiary.app.ui.components.IconBadge
import com.healthdiary.app.ui.components.MessageDialog
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.dashedBorder
import java.util.Locale
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.CameraResultEffect
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.util.DayCard
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.MealType
import com.healthdiary.app.util.PreparedPhoto
import com.healthdiary.app.util.ScanPhoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import com.healthdiary.app.ui.components.CardTone
import com.healthdiary.app.ui.components.LocalCardTone
import com.healthdiary.app.ui.components.EaseSecondaryButton
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseAlertDialog
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.theme.InputFieldShape

private val GRAMS_PRESETS = listOf(50f, 100f, 150f, 250f)

/** 按份计量条目的快捷份数 */
private val SERVING_PRESETS = listOf(0.5f, 1f, 2f)

/** 0.5 → "0.5"、1.0 → "1"，避免显示成 "1.0 份" */
private fun trimCount(v: Float): String =
    if (v % 1f == 0f) v.toInt().toString() else String.format("%.1f", v)

/**
 * 识别失败的三类原因。以前它们共用一句文案，用户分不清是食物库太小、
 * 模型太弱，还是自己配错了模型。
 */
private sealed interface ScanError {
    /** 模型明确回了「图里没有可识别的食物」——重拍或换个角度 */
    data object NothingFound : ScanError

    /** 模型有响应但输出不是约定的 JSON——多半是配了无视觉的文本模型，或输出被截断 */
    data object Unparsable : ScanError

    /** 服务/网络层失败，带状态码与服务端原文 */
    data class Service(val failure: ScanFailure) : ScanError
}

/**
 * 拍照识别食物：拍照/相册 → 预览 → 开始识别 → 可编辑结果 → 确认写入饮食记录。
 * 结果支持：勾选多道合并成一个“套餐”（自动收藏到常吃）、弹窗手动补项。
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ScanFoodScreen(
    container: AppContainer,
    navController: NavController,
    mealType: String,
    date: String,
    viewModelOverride: ScanFoodViewModel? = null,
    initialPhotoUri: String? = null
) {
    var selectedMeal by androidx.compose.runtime.saveable.rememberSaveable(mealType) { mutableStateOf(mealType) }
    var mealPickerOpen by remember { mutableStateOf(false) }
    val vm: ScanFoodViewModel = viewModelOverride ?: viewModel { ScanFoodViewModel(container) }
    val items by vm.items.collectAsStateWithLifecycle()
    val extraNutrients by vm.extraNutrients.collectAsStateWithLifecycle()
    val foodTips by vm.foodTips.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val labelBusy by vm.labelBusy.collectAsStateWithLifecycle()
    val labelNotice by vm.labelNotice.collectAsStateWithLifecycle()
    val lastModelUsed by vm.lastModelUsed.collectAsStateWithLifecycle()
    val retryNotice by vm.retryNotice.collectAsStateWithLifecycle()
    val scanModelLabel by vm.scanModelLabel.collectAsStateWithLifecycle()
    val scanModelKey by vm.scanModelKey.collectAsStateWithLifecycle()
    val scanModelChoices by vm.scanModelChoices.collectAsStateWithLifecycle()
    val fineDetail by vm.fineDetail.collectAsStateWithLifecycle()
    val photoScanEnabled by vm.photoScanEnabled.collectAsStateWithLifecycle()
    val sticker by vm.sticker.collectAsStateWithLifecycle()
    val cutoutSubject by vm.cutoutSubject.collectAsStateWithLifecycle()
    var cutoutEditorOpen by remember { mutableStateOf(false) }
    val stickerBusy by vm.stickerBusy.collectAsStateWithLifecycle()
    val stickerFailed by vm.stickerFailed.collectAsStateWithLifecycle()
    var modelPickerOpen by remember { mutableStateOf(false) }
    var tipsOpen by remember { mutableStateOf(false) }
    var wrongTarget by remember { mutableStateOf<ScanItem?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val prepared by vm.photo.collectAsStateWithLifecycle()
    val photoPreview by vm.photoPreview.collectAsStateWithLifecycle()
    val displayPhoto = prepared ?: photoPreview?.let { com.healthdiary.app.util.PreparedPhoto(it, byteArrayOf(), "") }
    if (cutoutEditorOpen && cutoutSubject != null && displayPhoto != null) {
        CutoutEditor(displayPhoto!!.preview.asAndroidBitmap(), cutoutSubject!!, vm::applySubjectEdits,
            onDismiss = { cutoutEditorOpen = false })
    }
    var cameraForLabel by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val reading by vm.reading.collectAsStateWithLifecycle()
    val readFailed by vm.readFailed.collectAsStateWithLifecycle()
    val problem by vm.problem.collectAsStateWithLifecycle()
    val scanError: ScanError? = when (val p = problem) {
        ScanProblem.NothingFound -> ScanError.NothingFound
        ScanProblem.Malformed -> ScanError.Unparsable
        is ScanProblem.Service -> ScanError.Service(p.failure)
        null -> null
    }
    var manualOpen by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf(false) }
    var justSaved by remember { mutableStateOf(false) }
    var labelTarget by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Long?>(null) }
    var labelPickerOpen by remember { mutableStateOf<Long?>(null) }


    // ⚠️ 写完库 `vm.confirm` 会**先**把 items 清空、**再**发 savedCount。
    // 那两个动作之间会重组一次，`items.isNotEmpty()` 当场变假 → ResultBlock 整个被卸载，
    // 成功态根本没机会渲染（表现就是点完确认页面一闪、直接回到拍照页）。
    // 留一份「最后一次非空的结果」，让成功态在清空之后仍然画得出来。
    var heldItems by remember { mutableStateOf<List<ScanItem>>(emptyList()) }
    LaunchedEffect(items) {
        if (items.isNotEmpty()) heldItems = items
    }
    val shownItems = if (items.isEmpty() && justSaved) heldItems else items

    fun handleImage(uri: Uri) {
        if (mealType !in MealType.all) uri.getQueryParameter("easeCapturedAt")?.toLongOrNull()?.let { capturedAt ->
            selectedMeal = com.healthdiary.app.util.MealTime.at(capturedAt)
        }
        vm.preparePhoto(uri)
    }
    LaunchedEffect(initialPhotoUri) {
        initialPhotoUri?.takeIf(vm::consumeInitialPhoto)?.let { handleImage(Uri.parse(it)) }
    }

    val pickLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) handleImage(uri) }

    fun startCapture() {
        if (!photoScanEnabled) return
        cameraForLabel = false
        navController.navigate(Routes.cameraResult("food")) { launchSingleTop = true }
    }

    fun pickGallery() {
        pickLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    val launchCameraOnEntry = remember {
        DietNavigation.pendingCamera.also { DietNavigation.pendingCamera = false }
    }
    LaunchedEffect(Unit) {
        if (launchCameraOnEntry && container.settingsStore.photoScan.first()) {
            runCatching { startCapture() }.onFailure {
                com.healthdiary.app.ui.components.EaseToast.showError("相机暂时无法打开 · 可以改用相册")
            }
        }
    }

    fun loadLabel(uri: Uri) {
        val id = labelTarget ?: return
        scope.launch {
            val p = ScanPhoto.prepare(context, uri)
            if (p != null) {
                vm.applyLabelToItem(id, Base64.encodeToString(p.jpegBytes, Base64.NO_WRAP))
            } else {
                vm.reportReadFailure()
            }
        }
    }
    val labelPickLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) loadLabel(uri)
    }
    fun startLabelCapture(id: Long) {
        if (!photoScanEnabled) return
        labelTarget = id
        cameraForLabel = true
        navController.navigate(Routes.cameraResult("label")) { launchSingleTop = true }
    }
    fun startLabelPick(id: Long) {
        labelTarget = id
        labelPickLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    fun goTextEntry() {
        vm.cancelProcessing()
        navController.popBackStack()
        navController.navigate(Routes.dietAdd(selectedMeal, date))
    }

    /** 格式异常时直接把人送到 AI 服务设置页换模型，省得自己找 */
    fun goAiSettings() {
        navController.navigate(Routes.AI_SETTINGS)
    }

    fun startRecognize() {
        prepared?.let { p ->
            val b64 = Base64.encodeToString(p.jpegBytes, Base64.NO_WRAP)
            vm.recognize(b64)
        }
    }

    /** 确认：抠图生成一张“识别贴纸”（与拍照贴纸同款：透明主体+热量+名称），写入餐食日记与饮食记录缩略图 */
    fun confirmAll() {
        if (confirming) return
        if (prepared == null) return
        confirming = true
        scope.launch {
            try {
                val path = vm.imageForSave()
                if (vm.confirm(selectedMeal, date, path) > 0) {
                    EaseToast.showSuccess("已加入饮食记录")
                    DietNavigation.pendingDate.value = date
                    navController.popBackStack()
                    when (navController.currentDestination?.route) {
                        Routes.DIET, Routes.DIET_REVIEW -> Unit
                        in Routes.mainTabs -> navController.navigateToMainTab(Routes.DIET)
                        else -> navController.navigateToRecordPage(Routes.DIET)
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { EaseToast.showError(e.message ?: "保存失败 · 编辑内容已保留 · 请重试") }
            finally { confirming = false }
        }
    }

    // AI 是否已配置（App 内「AI 服务」优先，否则 BuildConfig）
    val runtimeAiKey by container.settingsStore.aiApiKey
        .collectAsStateWithLifecycle(initialValue = BuildConfig.AI_API_KEY)
    val scannerConfigured = runtimeAiKey.isNotBlank()

    androidx.activity.compose.BackHandler { vm.cancelProcessing(); navController.popBackStack() }
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        SubTopBar(
            "拍照识别",
            onBack = { vm.cancelProcessing(); navController.popBackStack() },
            actions = {
                EaseToolbarButton(EaseIcons.Restaurant, "修改餐次", { mealPickerOpen = true },
                    modifier = Modifier.semantics { stateDescription = MealType.label(selectedMeal) })
                EaseToolbarButton(EaseIcons.TipsAndUpdates, "拍照识别小贴士", { tipsOpen = true })
            }
        )
        if (mealPickerOpen) AppBottomSheet(onDismiss = { mealPickerOpen = false }, scrollable = true) {
            com.healthdiary.app.ui.components.SheetHeader("记录到哪一餐", { mealPickerOpen = false })
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                MealType.all.forEach { meal ->
                    TextButton(onClick = { selectedMeal = meal; mealPickerOpen = false }, modifier = Modifier.fillMaxWidth()) {
                        Text(MealType.label(meal))
                    }
                }
            }
        }

        when {
            // ⚠️ 开关关掉时**整页降级成一句说明**，连「拍照 / 相册」都不给：
            // 让用户拍完再说「不行」是最差的做法（照片已经出过设备了）。
            // 这一条必须排在最前——`reading`/`prepared` 那些状态在关掉开关后都不该有机会出现。
            // ViewModel 里的闸是第二道，挡的是「页面开着的时候开关被关掉」。
            !photoScanEnabled -> ScanOffBlock(
                onOpenSwitches = { navController.navigate(Routes.SETTINGS_AI) },
                onTextEntry = { goTextEntry() }
            )
            reading && displayPhoto == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ScanRecognizingPanel(reading = true, retryNotice = null)
                    TextButton(onClick = { goTextEntry() }) { Text("停止识别并用文字录入") }
                }
            }
            displayPhoto == null -> PickBlock(
                configured = scannerConfigured,
                onCapture = { startCapture() },
                onPickGallery = { pickGallery() },
                onTextEntry = { goTextEntry() }
            )
            // ⚠️ 识别中和出结果**是同一页**。以前这里先走一个独立的转圈整屏、认完再跳到结果页，
            // 用户看到的是两次毫无必要的页面切换——明明位置没变、内容也还没出来。
            // 现在上传完就直接落到结果页的骨架上，识别状态在页面里显示（见 ResultBlock 的
            // `recognizing`），认完只是同一页的内容从「识别中」换成条目，不跳转、不闪。
            //
            // 这一条必须排在 ErrorBlock 前面：`busy` 期间上一步的 problem 可能还没清干净，
            // 落到错误页会把「正在识别」显示成「识别失败」
            reading || busy || shownItems.isNotEmpty() -> ResultBlock(
                extraNutrients = extraNutrients,
                photo = displayPhoto,
                items = shownItems,
                foodTips = foodTips,
                // 还在认、且一条都没出来 = 结果页的「识别中」形态
                reading = reading,
                recognizing = (reading || busy) && shownItems.isEmpty(),
                nutritionPending = busy && shownItems.isNotEmpty(),
                retryNotice = retryNotice,
                modelLabel = scanModelLabel,
                onTextEntry = { goTextEntry() },
                onRetake = { startCapture() },
                // Decode starts cutout immediately; nutrition recognition runs independently.
                sticker = sticker,
                stickerBusy = stickerBusy,
                stickerFailed = stickerFailed,
                onRetrySticker = vm::retrySticker,
                onEditSubject = { cutoutEditorOpen = true },
                onNameChanged = vm::onNameChanged,
                onGramsChanged = vm::onGramsChanged,
                onPriceChanged = vm::onPriceChanged,
                onRemove = vm::removeItem,
                onAddManual = { manualOpen = true },
                labelBusyId = labelBusy,
                onCaptureLabel = { labelPickerOpen = it },
                onSetMacros = vm::setItemMacros,
                onOfficialNutrition = vm::applyOfficialNutrition,
                onMarkWrong = { wrongTarget = it },
                confirming = confirming,
                justSaved = justSaved,
                onConfirm = { confirmAll() }
            )
            scanError != null && items.isEmpty() -> ErrorBlock(
                error = scanError!!,
                modelUsed = lastModelUsed,
                photo = displayPhoto,
                sticker = sticker,
                onRetry = { startRecognize() },
                onGallery = { pickGallery() },
                onRetake = { startCapture() },
                onTextEntry = { goTextEntry() },
                onOpenAiSettings = { goAiSettings() }
            )
            else -> PreviewBlock(
                sticker = sticker,
                photo = displayPhoto.preview,
                configured = scannerConfigured,
                onRecognize = { startRecognize() },
                onRetake = { startCapture() },
                onTextEntry = { goTextEntry() }
            )
        }
    }

    CameraResultEffect(navController) { uri ->
        if (cameraForLabel) loadLabel(uri) else handleImage(uri)
    }

    // 「识别不对」的原因选择：记下原因才知道该往哪改（补数据 or 换模型）
    wrongTarget?.let { item ->
        EaseAlertDialog(
            onDismissRequest = { wrongTarget = null },
            title = { Text("这条哪里不对？") },
            text = {
                Column {
                    Text(
                        "「${item.name}」记下来能看出哪类菜最常认错 · 后续才好修",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    ScanFeedbackReasons.forEach { reason ->
                        Text(
                            reason,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    vm.markWrong(item, reason)
                                    wrongTarget = null
                                    EaseToast.showSuccess("已记录 · 可在「设置 → 识别反馈」查看")
                                }
                                .padding(vertical = 12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { wrongTarget = null }) { Text("取消") }
            }
        )
    }

    if (tipsOpen) AppBottomSheet(onDismiss = { tipsOpen = false }, scrollable = true) {
        com.healthdiary.app.ui.components.SheetHeader("识别小贴士", { tipsOpen = false })
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(DateUtils.display(date) + " · " + MealType.label(selectedMeal), style = MaterialTheme.typography.bodyMedium)
            Text("尽量拍清整份食物 避免遮挡；多道菜放在同一张照片里也可以识别",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("照片中的份量不一定是实际吃下的份量 吃了一半、与人分食或有剩余时 在「编辑食物」里修改克数后再保存",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("包装食品可在编辑项中拍摄营养成分表 校正照片估算的营养数值",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            DesignRow(EaseIcons.AutoAwesome, "识别模型", scanModelLabel) {
                tipsOpen = false; modelPickerOpen = true
            }
            if (prepared != null) TextButton(onClick = { tipsOpen = false; pickGallery() }) { Text("从相册换图") }
        }
    }

    if (modelPickerOpen) {
        ScanModelSheet(
            choices = scanModelChoices,
            selectedKey = scanModelKey,
            fineDetail = fineDetail,
            onToggleFineDetail = { vm.setFineDetail(it) },
            onPick = { key ->
                vm.chooseScanModel(key)
                modelPickerOpen = false
            },
            onDismiss = { modelPickerOpen = false }
        )
    }

    if (readFailed) {
        MessageDialog(
            title = "图片无法读取",
            message = "请换一张照片",
            onDismiss = vm::clearReadFailure
        )
    }
    if (labelPickerOpen != null) {
        EaseAlertDialog(
            onDismissRequest = { labelPickerOpen = null },
            title = { Text("为该条校正成分表") },
            text = {
                Column {
                    Text("选这张食物的营养成分表图片 · 识别后会用它的每100g数值校正这一条 · 并记住该名称", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    EaseSecondaryButton(
                        onClick = { val id = labelPickerOpen!!; labelPickerOpen = null; startLabelCapture(id) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("拍照") }
                    Spacer(Modifier.height(8.dp))
                    EaseSecondaryButton(
                        onClick = { val id = labelPickerOpen!!; labelPickerOpen = null; startLabelPick(id) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("从相册选择") }
                }
            },
            confirmButton = { TextButton(onClick = { labelPickerOpen = null }) { Text("取消") } }
        )
    }
    labelNotice?.let {
        MessageDialog(title = "成分表校正", message = it, onDismiss = { vm.clearLabelNotice() })
    }
    if (manualOpen) {
        ManualAddDialog(
            container = container,
            onDismiss = { manualOpen = false },
            onAdd = { name, grams, food, k, p, c, f ->
                vm.addManualFood(name, grams, food?.toFoodEntity(), k, p, c, f, food?.source, food?.booheeCode)
                manualOpen = false
            }
        )
    }
}

/* ---------------- 选图 ---------------- */

/**
 * 「拍照识别」被关掉时的整页状态。
 *
 * 不给拍照/相册入口——**不是**「让他拍完再说不行」：照片一旦拍出来就可能已经离开设备，
 * 那种做法等于把开关变成一个事后通知。
 *
 * 文案要把话接上：用户很可能是从**新手指引**那条路走进来的，而那一页的介绍里
 * 就写着「在设置里可以整个关掉」，所以这里必须告诉他开关在哪、以及关掉意味着什么。
 */
@Composable
private fun ScanOffBlock(onOpenSwitches: () -> Unit, onTextEntry: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        IconBadge(
            icon = EaseIcons.Block,
            accent = MaterialTheme.colorScheme.outline,
            size = 64.dp,
            corner = 32.dp,
            iconSize = 28.dp
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "「拍照识别」已关闭",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "关闭后照片不会发给 AI 服务商 · 所以这个页面暂时用不了" +
                "可以到「设置 → AI 与识别」重新打开 · 或者先用文字录入",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        EasePrimaryButton(onClick = onOpenSwitches, modifier = Modifier.fillMaxWidth()) {
            Text("去打开「拍照识别」")
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onTextEntry) { Text("改用文字录入") }
    }
}

@Composable
private fun PickBlock(
    configured: Boolean,
    onCapture: () -> Unit,
    onPickGallery: () -> Unit,
    onTextEntry: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            Modifier.fillMaxWidth().clip(UploadAreaShape)
                .dashedBorder(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), corner = UploadCorner)
                .clickable { onCapture() }
                .padding(vertical = 24.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            IconBadge(icon = EaseIcons.PhotoCamera, accent = MaterialTheme.colorScheme.primary,
                size = 64.dp, corner = 32.dp, iconSize = 30.dp)
            Spacer(Modifier.height(12.dp))
            Text("拍一张餐食照片 · 自动识别并估算热量", style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(8.dp))
            Text("让整份餐食入镜", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!configured) {
            Spacer(Modifier.height(12.dp))
            Text("请先在设置中配置 AI 识别服务", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error, modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(16.dp))
        EasePrimaryButton(onClick = onCapture, modifier = Modifier.fillMaxWidth()) { Text("拍照") }
        Spacer(Modifier.height(8.dp))
        EaseSecondaryButton(onClick = onPickGallery, modifier = Modifier.fillMaxWidth()) {
            Text("从相册选择图片")
        }
        if (!configured) {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onTextEntry) { Text("改用文字录入") }
        }
        Spacer(Modifier.height(8.dp))
        Text("所选照片会发送至你配置的 AI 服务", style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 上传区几何：贴纸页复用同一组，两页的占位区看起来才是同一个东西 */
internal val UploadAreaShape = RoundedCornerShape(20.dp)
internal val UploadCorner = 20.dp

/* ---------------- 预览 + 开始识别 ---------------- */

@Composable
private fun PreviewBlock(
    photo: androidx.compose.ui.graphics.ImageBitmap,
    configured: Boolean,
    onRecognize: () -> Unit,
    onRetake: () -> Unit,
    onTextEntry: () -> Unit,
    sticker: android.graphics.Bitmap? = null
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(8.dp))
        ScanPhotoVisual(sticker, height = 300.dp, photo = photo)
        Spacer(Modifier.height(24.dp))
        if (configured) {
            EasePrimaryButton(onClick = onRecognize, modifier = Modifier.fillMaxWidth()) { Text("重新识别") }
        } else {
            Text("尚未配置 AI 识别服务 · 无法开始识别 · 请到 设置→AI 服务 填写 Key",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error,
                modifier = Modifier.fillMaxWidth())
            TextButton(onClick = onTextEntry) { Text("改用文字录入") }
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onRetake) { Text("重拍") }
    }
}

/* ---------------- 识别模型选择 ---------------- */

/**
 * 识别页顶部的模型条。识别常常会因为「模型选错」或「免费模型被限流」失败，
 * 把它放在这里，用户当场就能换一个再试，而不用退出去翻设置。
 */
@Composable
private fun ScanModelBar(label: String, onOpen: () -> Unit) {
    // 无底色，只靠底部一条细线和大内容区分开。
    // 上一版给它铺了浅灰卡底，结果和下面「饮食参考」的白卡叠出灰-白-灰的横条，
    // 整页看着像补丁；一条线足够说明「这是一条工具条」。
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpen)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                EaseIcons.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "识别模型",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(8.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                "更换 ▾",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        HorizontalDivider(
            thickness = DividerThickness,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

/** 模型选择弹窗：按服务商分组，标注价格档与免费期限；没配 Key 的也列出来但点不动 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScanModelSheet(
    choices: List<ScanModelChoice>,
    selectedKey: String,
    fineDetail: Boolean,
    onToggleFineDetail: (Boolean) -> Unit,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // 2026-10-02：原来这里是**裸** ModalBottomSheet，走 M3 默认外观（默认槽位色、
    // 默认拖动条），和 AppBottomSheet 那套磨砂白对不上。全仓库就这一处漏网的，
    // 换成 AppBottomSheet（AppBottomSheet 内部就是 ModalBottomSheet + 统一外观）
    AppBottomSheet(onDismiss = onDismiss, sheetState = sheetState, scrollable = true) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
        ) {
            Text("识别用哪个模型", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                "只影响拍照识别 · AI 建议与报表分析仍用「设置 → AI 服务」里的模型",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))

            // 精细识别：多菜/小碟/包装标签字小时值得开。放在这里是因为它属于「识别设置」，
            // 和换模型是一类决定（都要在按「开始识别」之前定）。
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("精细识别", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "送更高分辨率（长边 1600） · 一桌多菜 · 小碟 · 或要看清包装字时更准" +
                            "代价是更慢 · 更费额度 · 改了要重新拍照/选图才生效",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(checked = fineDetail, onCheckedChange = onToggleFineDetail)
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            Spacer(Modifier.height(8.dp))

            // 跟随设置
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onPick("") }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("跟随设置", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "用「设置 → AI 服务」里当前配置的模型",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (selectedKey.isBlank()) {
                    Icon(
                        EaseIcons.Check,
                        contentDescription = "已选中",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

            if (choices.isEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "没有可选的模型 · 请先到「设置 → AI 服务」配置至少一家服务商的 Key",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 按服务商分组
            choices.groupBy { it.providerId }.forEach { (_, group) ->
                val providerLabel = group.first().providerLabel
                val usable = group.any { it.available }
                Spacer(Modifier.height(16.dp))
                Text(
                    if (usable) providerLabel else "$providerLabel（未配置 Key）",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (usable) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.outline
                )
                group.forEach { c ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(enabled = c.available) { onPick(c.storageKey) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    c.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (c.available) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.outline
                                )
                                if (c.recommended) {
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "推荐",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier
                                            .background(
                                                MaterialTheme.colorScheme.primaryContainer,
                                                RoundedCornerShape(4.dp)
                                            )
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                                // 同上：标记要短，长文案会被挤成竖排
                                if (c.forcedThinking) {
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "较慢",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            if (c.freeUntil.isNotEmpty()) {
                                Text(
                                    c.freeUntil,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (c.available) c.priceTag else "未配 Key",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (c.available) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.outline
                        )
                        if (c.storageKey == selectedKey) {
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                EaseIcons.Check,
                                contentDescription = "已选中",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/* ---------------- 没认出来 / 服务失败 ---------------- */

@Composable
private fun ErrorBlock(
    error: ScanError,
    modelUsed: String?,
    onGallery: () -> Unit,
    onRetry: () -> Unit,
    onRetake: () -> Unit,
    onTextEntry: () -> Unit,
    onOpenAiSettings: () -> Unit,
    photo: PreparedPhoto? = null,
    sticker: android.graphics.Bitmap? = null
) {
    val failure = (error as? ScanError.Service)?.failure
    var showDetail by remember(error) { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (photo != null) {
            ScanPhotoVisual(sticker.takeUnless { error == ScanError.NothingFound }, height = 220.dp, photo = photo.preview)
            Spacer(Modifier.height(12.dp))
        }
        if (error != ScanError.NothingFound) {
            IconBadge(icon = EaseIcons.Warning, accent = MaterialTheme.colorScheme.onSurfaceVariant,
                size = 40.dp, corner = 20.dp, iconSize = 20.dp)
            Spacer(Modifier.height(12.dp))
        }
        Text(
            when (error) {
                ScanError.NothingFound -> "这张照片里没认出食物"
                ScanError.Unparsable -> "无法读取识别结果"
                is ScanError.Service -> failureTitle(failure!!)
            },
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface
        )
        val hint = when (error) {
            ScanError.NothingFound -> "可以换张照片或直接手动录入"
            ScanError.Unparsable -> "请换用支持图片的模型"
            is ScanError.Service -> failureHint(failure!!)
            else -> null
        }
        if (hint != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // ② 技术细节默认收起来。它以前是直接铺在页面上的（模型名 + 服务端返回的 JSON），
        // 对排查有用、对用户是噪声——所以留着，但要点一下才展开
        val model = failure?.model ?: modelUsed
        Spacer(Modifier.height(12.dp))
        if (error != ScanError.NothingFound) TextButton(onClick = { showDetail = !showDetail }) {
            Text(
                if (showDetail) "收起技术详情" else "查看技术详情",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        AnimatedVisibility(visible = showDetail) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(FieldShape)
                    .border(DividerThickness, MaterialTheme.colorScheme.outlineVariant, FieldShape)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.Start
            ) {
                if (!model.isNullOrBlank()) {
                    Text(
                        "本次模型：$model",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                failure?.let { f ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "错误类型：${f.kind.name}" + (f.httpCode?.let { " · HTTP $it" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        // describe() 里带状态码，是最该收进这里的那句
                        f.describe(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (f.detail.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "服务端返回：${f.detail}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        // 按原因给动作：Key/模型错了就引导改设置，别让用户去重试一件不会成功的事
        val showSettings = error == ScanError.Unparsable || failure?.settingsHelpful == true
        val showRetry = error != ScanError.NothingFound && (failure?.retryHelpful ?: true)
        if (showSettings) {
            EasePrimaryButton(onClick = onOpenAiSettings, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (failure?.kind == ScanFailureKind.UNAUTHORIZED) "去设置检查 Key"
                    else "去设置换模型"
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        if (showRetry) {
            if (showSettings) {
                EaseSecondaryButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text("重试") }
            } else {
                EasePrimaryButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text("重试") }
            }
            Spacer(Modifier.height(8.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EaseSecondaryButton(onClick = onRetake, modifier = Modifier.weight(1f)) { Text("重拍") }
            EaseSecondaryButton(onClick = onGallery, modifier = Modifier.weight(1f)) { Text("从相册换图") }
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onTextEntry) { Text("改用文字录入") }
    }
}

/**
 * 出错时的**标题**：一句人话，不带任何状态码。
 *
 * 原来标题直接就是 [ScanFailure.describe]（「服务端拒绝了这次请求（HTTP 400）」），
 * 把排查用的技术信息摆在了最显眼的位置。现在它退到「查看技术详情」里，
 * 标题只负责说清楚「哪一类问题」。
 */
// 映射本体在 ScanFailure.shortLabel —— 识别页和设置页的「测试连接」共用一份，
// 这里不再各写一套（同一故障两处措辞不一致，用户会以为是两个问题）
private fun failureTitle(f: ScanFailure): String = f.shortLabel

/**
 * 一句话告诉用户**下一步做什么**。
 *
 * ⚠️ 这里是**给普通用户看的**，不是给排查问题的人看的。上一版每条都写成两三句、
 * 带括号举例和「①②③」的处置清单（如「免费模型在高峰期很容易这样（智谱 1305…）·
 * 不是你配置错了
刚才已自动重试过两次 · 还是失败的话：① 错峰再试…」）——
 * 那段话的信息量对开发者有用，对用户是一条必须读完才能动的墙。
 *
 * 规范：一句话、8～18 个汉字、不用逗号和句号、只说「怎么办」不解释「为什么」。
 * 完整原因和**服务商原始返回**都还在下面可展开的技术详情里，排查时一样拿得到。
 */
private fun failureHint(f: ScanFailure): String = when (f.kind) {
    ScanFailureKind.UNAUTHORIZED -> "到设置里重新填写 Key"
    ScanFailureKind.MODEL_NOT_FOUND -> "换一个识别模型"
    ScanFailureKind.BAD_REQUEST -> "换一个能看图的模型"
    ScanFailureKind.RATE_LIMIT -> "稍后再试 或换个模型"
    ScanFailureKind.SERVER_ERROR -> "服务商侧问题 稍后重试"
    ScanFailureKind.NETWORK -> "检查网络后重试"
    // 和 BAD_REQUEST 同一句：从用户角度这就是同一件事（这个模型读不了图），
    // 分成两种说法只会让人以为遇到了两个不同的问题
    ScanFailureKind.EMPTY_CONTENT -> "换一个能看图的模型"
    ScanFailureKind.INSUFFICIENT_BALANCE -> "到服务商后台充值"
    ScanFailureKind.UNKNOWN -> "重试一次 仍失败请反馈"
}

/* ---------------- 可编辑结果 ---------------- */

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun ResultBlock(
    extraNutrients: Map<String, List<BooheeNutrient>>,
    photo: PreparedPhoto?,
    items: List<ScanItem>,
    foodTips: ScanFoodTipsState,
    reading: Boolean,
    /** 正在识别（结果还没出来）。这一页要出「识别中」的形态，而不是一条都没有的空页 */
    recognizing: Boolean,
    nutritionPending: Boolean,
    /** 仅在等待自动重试时提供 */
    retryNotice: String?,
    modelLabel: String,
    onTextEntry: () -> Unit,
    /** 认不动了想换张图 */
    onRetake: () -> Unit,
    sticker: android.graphics.Bitmap?,
    stickerBusy: Boolean,
    stickerFailed: Boolean,
    onRetrySticker: () -> Unit,
    onEditSubject: () -> Unit,
    onNameChanged: (Long, String) -> Unit,
    onMarkWrong: (ScanItem) -> Unit,
    onGramsChanged: (Long, Float) -> Unit,
    onPriceChanged: (Long, Double?) -> Unit,
    onRemove: (Long) -> Unit,
    onAddManual: () -> Unit,
    labelBusyId: Long?,
    onCaptureLabel: (Long) -> Unit,
    onSetMacros: (Long, Float, Float, Float, Float) -> Unit,
    onOfficialNutrition: (Long, com.healthdiary.app.data.nutrition.NutritionEntry) -> Unit,
    confirming: Boolean,
    justSaved: Boolean,
    onConfirm: () -> Unit
) {
    val mealItems = items
    val acceptedCount = mealItems.count { it.grams > 0f && it.name.isNotBlank() && it.hasNutrition }
    val known = mealItems.filter { it.hasNutrition && it.grams > 0f }
    val nutrition = known.takeIf { it.isNotEmpty() }?.let { rows ->
        com.healthdiary.app.data.nutrition.RecordedNutrition(
            rows.sumOf { it.kcal.toDouble() }.toFloat(), rows.sumOf { it.protein.toDouble() }.toFloat(),
            rows.sumOf { it.carb.toDouble() }.toFloat(), rows.sumOf { it.fat.toDouble() }.toFloat())
    }
    val complete = mealItems.isNotEmpty() && mealItems.all { it.hasNutrition }
    val totalGrams = mealItems.sumOf { it.grams.toDouble() }.toFloat()
    var editing by remember { mutableStateOf(false) }
    var expandedFoodId by remember { mutableStateOf<Long?>(null) }
    var portionTarget by remember { mutableStateOf<ScanItem?>(null) }
    var stickerMenuOpen by remember { mutableStateOf(false) }
    val enabled = !confirming && !justSaved
    if (stickerMenuOpen) StickerToolsSheet(
        onDismiss = { stickerMenuOpen = false },
        onEdit = { stickerMenuOpen = false; onEditSubject() },
        onRetry = { stickerMenuOpen = false; onRetrySticker() }
    )
    portionTarget?.let { target ->
        val whole = target.portionReferenceGrams.takeIf { it > 0f } ?: target.grams
        if (whole > 0f) FoodPortionSheet(target.name, whole, target.kcalPer100g * whole / 100f, target.grams,
            onApply = { onGramsChanged(target.id, it); portionTarget = null }, onDismiss = { portionTarget = null })
    }
    if (editing) AppBottomSheet(onDismiss = { editing = false }) {
        com.healthdiary.app.ui.components.SheetHeaderWithAction("编辑食物") {
            TextButton(onClick = { editing = false }) { Text("完成编辑") }
        }
        Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState())
            .navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items.forEach { food ->
                    androidx.compose.runtime.key(food.id) {
                        ScanItemCard(
                            nutrients = food.booheeCode?.let(extraNutrients::get).orEmpty(), item = food, nutritionPending = nutritionPending,
                            expanded = expandedFoodId == food.id,
                            onToggleExpanded = { expandedFoodId = if (expandedFoodId == food.id) null else food.id },
                            onNameChanged = { onNameChanged(food.id, it) },
                            onGramsChanged = { onGramsChanged(food.id, it) },
                            onPriceChanged = { onPriceChanged(food.id, it) }, onRemove = { onRemove(food.id) },
                            labelBusy = food.id == labelBusyId, onCaptureLabel = { onCaptureLabel(food.id) },
                            onSetMacros = { k, p, c, f -> onSetMacros(food.id, k, p, c, f) },
                            onOfficialNutrition = { onOfficialNutrition(food.id, it) }, onMarkWrong = { onMarkWrong(food) })
                }
            }
            TextButton(onClick = onAddManual, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Icon(EaseIcons.Add, null, Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("添加食物")
            }
        }
    }
    val scroll = androidx.compose.foundation.lazy.rememberLazyListState()
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            state = scroll, modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 0.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "photo") {
                Box(Modifier.clickable(enabled = sticker != null && !stickerBusy && enabled,
                    onClickLabel = "贴纸选项", onClick = { stickerMenuOpen = true })) {
                    ScanPhotoVisual(
                        sticker = sticker,
                        height = if (recognizing) 244.dp else 116.dp,
                        photo = photo?.preview,
                        scanning = recognizing,
                        paused = retryNotice != null
                    )
                }
            }
            if (recognizing) item(key = "recognition_panel") {
                Box(Modifier.animateItem()) {
                    ScanRecognizingPanel(reading = reading, retryNotice = retryNotice, modelLabel = modelLabel)
                }
            }
            if (!recognizing) {
                if (stickerFailed) item(key = "sticker_error") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("贴纸处理失败", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = onRetrySticker) { Text("重新处理") }
                    }
                }
                item(key = "meal_name") {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (mealItems.isEmpty()) "添加这餐的食物" else mealItems.joinToString("、") { it.name },
                            fontSize = 18.sp, lineHeight = 25.sp, textAlign = TextAlign.Center,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Text(Format.grams(totalGrams) + " g · 本餐合计", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(8.dp))
                            mealItems.singleOrNull()?.let { food ->
                                FoodPortionBadge(food.grams, food.portionReferenceGrams,
                                    enabled = enabled && food.grams > 0f, onClick = { portionTarget = food })
                            }
                        }
                    }
                }
                item(key = "nutrition_summary") {
                    MealNutritionPanel(nutrition, onEdit = { if (enabled) editing = true }, complete = complete,
                        extraNutrients = {
                            mealItems.singleOrNull()?.let { item ->
                                SavedFoodExtraNutrition(item.booheeCode?.let(extraNutrients::get).orEmpty(), item.grams)
                            }
                        })
                    if (!complete && mealItems.isNotEmpty()) Text(
                        if (nutritionPending) "正在补全营养数据…" else "部分营养数据待补充",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp))
                }
                item(key = "result_tips") { ScanFoodTipsCard(mealItems, foodTips) }
                if (items.size > 1) {
                    item(key = "foods_title") {
                        Text("餐食内容", style = MaterialTheme.typography.titleSmall)
                    }
                    item(key = "food_contents") {
                        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow,
                            RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 4.dp)) {
                            items.forEachIndexed { index, food ->
                                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .3f))
                                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(food.name, style = MaterialTheme.typography.bodyMedium)
                                        Text(if (food.hasNutrition) Format.kcal(food.kcal) + " kcal" else "营养待补充",
                                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(Format.grams(food.grams) + " g", style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    FoodPortionBadge(food.grams, food.portionReferenceGrams,
                                        enabled = enabled && food.grams > 0f, onClick = { portionTarget = food })
                                }
                            }
                        }
                    }
                }
            }
        }
        if (recognizing) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextButton(onClick = onTextEntry) { Text("改用文字录入") }
            TextButton(onClick = onRetake) { Text("换一张图") }
        } else Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
            EasePrimaryButton(
                enabled = acceptedCount == mealItems.size && acceptedCount > 0 && enabled,
                onClick = onConfirm, modifier = Modifier.fillMaxWidth()
            ) {
                if (confirming) {
                    EaseActivityDots(Modifier.size(16.dp), color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(8.dp))
                }
                Text(when {
                    justSaved -> "已记下"
                    confirming -> "正在记录"
                    nutritionPending && acceptedCount < mealItems.size -> "补全营养中"
                    else -> "记下这餐"
                })
            }
        }
    }
}

/** Only display available nutrition; don't invent extra nutrients to fill the layout. */
@Composable
private fun ScanNutritionGrid(items: List<ScanItem>, prominent: Boolean = true) {
    if (items.any { !it.hasNutrition }) return
    val measured = items.filter { it.grams > 0f }
    val nutrition = com.healthdiary.app.data.nutrition.RecordedNutrition(
        measured.sumOf { it.kcal.toDouble() }.toFloat(),
        measured.sumOf { it.protein.toDouble() }.toFloat(),
        measured.sumOf { it.carb.toDouble() }.toFloat(),
        measured.sumOf { it.fat.toDouble() }.toFloat()
    )
    MealMacroRow(nutrition, Modifier.padding(top = if (prominent) 12.dp else 4.dp, bottom = 4.dp), prominent = prominent)
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun ScanItemCard(
    item: ScanItem,
    nutritionPending: Boolean,
    nutrients: List<BooheeNutrient>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onNameChanged: (String) -> Unit,
    onGramsChanged: (Float) -> Unit,
    onPriceChanged: (Double?) -> Unit,
    onRemove: () -> Unit,
    labelBusy: Boolean,
    onCaptureLabel: () -> Unit,
    onSetMacros: (Float, Float, Float, Float) -> Unit,
    onOfficialNutrition: (com.healthdiary.app.data.nutrition.NutritionEntry) -> Unit,
    onMarkWrong: () -> Unit
) {
    val ctx = LocalContext.current
    val unitOverrides by FoodUnitStore.overrides.collectAsStateWithLifecycle()
    val spec = FoodUnits.resolve(unitOverrides, item.name)
        ?: item.servingLabel?.let { FoodUnit.ofLabel(it) }
            ?.takeIf { (item.servingGrams ?: 0f) > 0f }
            ?.let { FoodUnitSpec(it, item.servingGrams!!) }
    val unitText = spec?.let { stringResource(it.unit.labelRes) }.orEmpty()
    var showMore by remember(item.id, expanded) { mutableStateOf(false) }
    var showPortion by remember(item.id) { mutableStateOf(false) }
    var officialLookupOpen by remember(item.id) { mutableStateOf(false) }
    if (officialLookupOpen) ChinaFoodCompositionSheet(initialQuery = item.name, onSelect = {
        onOfficialNutrition(it); officialLookupOpen = false
    }, onDismiss = { officialLookupOpen = false })
    val wholeGrams = item.portionReferenceGrams.takeIf { it > 0f } ?: item.grams.takeIf { it > 0f } ?: 100f
    if (showPortion) FoodPortionSheet(item.name, wholeGrams, item.kcalPer100g * wholeGrams / 100f, item.grams,
        onApply = { onGramsChanged(it); showPortion = false }, onDismiss = { showPortion = false })
    var editMacros by remember(item.id) { mutableStateOf(false) }
    var kM by remember(item.id) { mutableStateOf("") }
    var pM by remember(item.id) { mutableStateOf("") }
    var cM by remember(item.id) { mutableStateOf("") }
    var fM by remember(item.id) { mutableStateOf("") }
    // Late nutrition may arrive after this editor opened; never overwrite active input.
    LaunchedEffect(item.dbPer100, item.aiPer100, editMacros) {
        if (!editMacros) {
            kM = if (item.hasNutrition) Format.num(item.kcalPer100g, 1) else ""
            pM = if (item.hasNutrition) Format.num(item.proteinPer100g, 1) else ""
            cM = if (item.hasNutrition) Format.num(item.carbPer100g, 1) else ""
            fM = if (item.hasNutrition) Format.num(item.fatPer100g, 1) else ""
        }
    }
    Column(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable(onClickLabel = if (expanded) "收起编辑" else "展开编辑", onClick = onToggleExpanded)
                .padding(vertical = 6.dp)) {
                Text(item.name.ifBlank { "食物名称" }, style = MaterialTheme.typography.titleSmall)
                val calories = if (item.hasNutrition) " · ${Format.kcal(item.kcal)} kcal" else " · 营养待补充"
                Text("${Format.grams(item.grams)} g" + calories, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onToggleExpanded, modifier = Modifier.size(40.dp)) {
                Icon(if (expanded) EaseIcons.ExpandLess else EaseIcons.ExpandMore, if (expanded) "收起编辑" else "展开编辑")
            }
            if (expanded) IconButton(onClick = onRemove, modifier = Modifier.size(40.dp)) {
                Icon(EaseIcons.DeleteOutline, "删除此项", modifier = Modifier.size(19.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("食物名称", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppTextField(value = item.name, onValueChange = onNameChanged, placeholder = "输入食物名称",
                        singleLine = false, modifier = Modifier.weight(1f))
                    FoodPortionBadge(item.grams, wholeGrams, onClick = { showPortion = true })
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("食用份量", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GramsField(item.grams, onGramsChanged)
                    Spacer(Modifier.width(10.dp))
                    Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (spec != null) {
                            SERVING_PRESETS.forEach { n ->
                                val g = spec.gramsPerServing * n
                                MeasureChip(
                                    if (n == 0.5f) stringResource(R.string.unit_half_serving, unitText)
                                    else stringResource(R.string.unit_count_label, trimCount(n), unitText),
                                    kotlin.math.abs(item.grams - g) <= 1f, { onGramsChanged(g) })
                            }
                        } else {
                            item.habitGrams?.let { g ->
                                MeasureChip("常吃 ${Format.grams(g)}g", kotlin.math.abs(item.grams - g) <= 1f, { onGramsChanged(g) })
                            }
                            GRAMS_PRESETS.forEach { g ->
                                MeasureChip("${Format.grams(g)}g", kotlin.math.abs(item.grams - g) <= 1f, { onGramsChanged(g) })
                            }
                        }
                    }
                }
                if (spec != null) Text(oneServingText(ctx, spec) + " · " + servingsApproxText(ctx, spec, item.grams),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ScanNutritionGrid(listOf(item), prominent = false)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { showMore = !showMore }) { Text(if (showMore) "收起更多" else "更多设置") }
            }
            if (showMore || !item.hasNutrition) {
                SourceBadge(item, pending = nutritionPending)
                SavedFoodExtraNutrition(nutrients, item.grams)
                PriceField(item.price, onPriceChanged)
                TextButton(onClick = { officialLookupOpen = true }) { Text("按中国疾控官网成分表核对营养") }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    if (labelBusy) {
                        EaseActivityDots(Modifier.size(16.dp))
                    } else TextButton(onClick = onCaptureLabel, contentPadding = PaddingValues(horizontal = 4.dp)) {
                        Text("拍营养表", style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(onClick = onMarkWrong, contentPadding = PaddingValues(horizontal = 4.dp)) {
                        Text("识别不对", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { editMacros = !editMacros }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                        Text(if (editMacros) "收起营养" else "修改营养", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (editMacros) {
                    Text("每 100 g 营养", style = MaterialTheme.typography.titleSmall)
                    Text("填写包装标注或核对后的数值 本份营养会随克数换算",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f)) { NumberField("热量 kcal", kM, { kM = it }, "0") }
                        Column(Modifier.weight(1f)) { NumberField("蛋白质 g", pM, { pM = it }, "0") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f)) { NumberField("碳水 g", cM, { cM = it }, "0") }
                        Column(Modifier.weight(1f)) { NumberField("脂肪 g", fM, { fM = it }, "0") }
                    }
                    EasePrimaryButton(onClick = {
                        val values = listOf(kM, pM, cM, fM).map { it.toFloatOrNull() }
                        if (values.all { it != null && it.isFinite() && it >= 0f }) {
                            onSetMacros(values[0]!!, values[1]!!, values[2]!!, values[3]!!)
                            editMacros = false
                        } else EaseToast.showError("请填写完整、有效的每100g营养数据")
                    }, modifier = Modifier.fillMaxWidth()) { Text("应用营养数据") }
                }
                item.matchedVia?.let { Text("营养按「$it」估算", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant) }
                item.entrySource?.let { Text("来源：$it", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant) }
                item.sizeHint?.let { Text("份量参考：$it", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant) }
                item.appliedCooking?.let { cooking ->
                    val parts = listOfNotNull(
                        cooking.oil.takeIf { it > 0f }?.let { "油约 ${Format.num(it * item.grams / 100f, 1)} g" },
                        cooking.seasoningCarb.takeIf { it > 0f }?.let { "调味碳水约 ${Format.num(it * item.grams / 100f, 1)} g" }
                    )
                    if (item.grams > 0f) Text("已计入烹调估算 · " + parts.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (item.grams <= 0f) Text("请填写实际食用克数", color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall)
                if (item.confidence < 0.6f && item.grams > 0f) Text("这次份量把握不大 建议核对一下",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (item.suggestions.isNotEmpty() && !nutritionPending) {
                    Text("也可以选择相近的食物替换", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item.suggestions.forEach { s -> AssistChip(onClick = { onNameChanged(s.name) }, label = { Text(s.name) }) }
                    }
                }
                if (item.macrosEdited) Text("已使用你修改的营养数据", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun NumberField(label: String, value: String, onChange: (String) -> Unit, placeholder: String) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { c -> c.isDigit() || c == '.' }) },
        singleLine = true,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
        shape = InputFieldShape
    )
}

/**
 * 三个依次跳动的小圆点。
 *
 * 每个点用 `delayMillis = i * 120` 错开，配上无限往返的 tween，看起来就是一串波浪。
 * `alpha` 在 draw 里读（deferred read），只失效绘制层，不会每帧重组这一块。
 */
@Composable
private fun ScanPending() { EaseActivityDots() }

@Composable
private fun AdviceCard(
    advice: String,
    aiText: String?,
    aiBusy: Boolean,
    onAskAi: () -> Unit,
    modifier: Modifier = Modifier
) {
    SoftCard(tone = CardTone.Blue, 
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp)
    ) {
        SectionTitle("饮食参考")
        Spacer(Modifier.height(8.dp))
        Text(advice, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(12.dp))
        when {
            // 按钮原地变成三个跳动的点：请求要等好几秒，光把按钮置灰会像是「点了没反应」。
            // 保留按钮的外形（高度/宽度都不变），只是内容换掉，布局不会跳。
            aiBusy -> EaseSecondaryButton(
                onClick = {},
                enabled = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                ScanPending()
            }
            aiText == null -> EaseSecondaryButton(onClick = onAskAi, modifier = Modifier.fillMaxWidth()) {
                Text("AI 点评这餐（偏多 / 合理 / 偏少）")
            }
            else -> Column {
                Text(aiText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = onAskAi) { Text("再问一次") }
            }
        }
    }
}

/**
 * 数据来源角标。**放在展开面板的标题行**（编辑食物 · 来源 · 收起），不在顶部摘要里。
 */
@Composable
private fun SourceBadge(item: ScanItem, modifier: Modifier = Modifier, pending: Boolean = false) {
    val bg: Color
    val fg: Color
    val label: String
    // 合并出来的「套餐」是自己几项之和，既不是库也不是 AI 估值，别误标
    if (!item.hasNutrition) {
        bg = MaterialTheme.colorScheme.surfaceVariant
        fg = MaterialTheme.colorScheme.onSurfaceVariant
        label = if (pending) "补全中" else "待补充"
    } else if (item.macrosEdited) {
        bg = MaterialTheme.colorScheme.surfaceVariant
        fg = MaterialTheme.colorScheme.onSurfaceVariant
        label = "手动校正"
    } else if (item.favorite && item.source != NutritionSource.DB) {
        bg = MaterialTheme.colorScheme.surfaceVariant
        fg = MaterialTheme.colorScheme.onSurfaceVariant
        label = "套餐合计"
    } else {
        val isDb = item.source == NutritionSource.DB
        bg = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
        fg = MaterialTheme.colorScheme.primary
        // 品牌数据来自公开营养信息整理、且有误差，标签要据实说，不能看起来像国标成分表。
        // 外部数据源（USDA）同理，而且**必须排在品牌之前**：它是网上查来的英文条目，
        // 用户有权第一眼就知道「这个数不是我们自己库里的」
        label = when {
            item.appliedCooking != null -> "含烹调估算"
            !isDb -> "AI 估算"
            item.entrySource == com.healthdiary.app.data.nutrition.SOURCE_HOMEMADE_ESTIMATE -> "本地估算"
            item.entrySource != null -> shortSourceName(item.entrySource)
            item.brandEstimate -> "食物库 · 品牌估算"
            else -> "本地食物库"
        }
    }
    Text(
        label,
        style = MaterialTheme.typography.labelSmall,
        color = fg,
        maxLines = 1,
        modifier = modifier
            .background(bg, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp)
    )
}

/**
 * 来源名太长，塞不进角标。
 *
 * `NutritionEntry.source` 是**给人读的完整来源**（如
 * 「USDA FoodData Central（美国农业部 · 英文条目）」），那份完整说明会出现在食物详情里；
 * 角标只有一行小字的位置，所以取括号前的主名。
 *
 * 取不到括号就原样返回 —— 加新的数据源时不需要回来改这里。
 */
internal fun shortSourceName(source: String): String =
    source.substringBefore("（").substringBefore("(").trim().ifEmpty { source }

/**
 * 克数/份量这一组控件的统一几何。
 *
 * 输入框和快捷按钮原来是两种语言：`OutlinedTextField`（4dp 圆角、56dp 高、灰色标签）
 * 配 M3 `FilterChip`（8dp 圆角、32dp 高）——并排放着高度差一半，看着就不像一套东西。
 * 现在两者共用圆角 / 边框宽度 / 高度，只有「选中没选中」的底色不同。
 */
/**
 * 本页统一几何。
 *
 * 分级靠**描边**而不是灰底色：整页底色一律跟着主题（浅色下就是白），
 * 需要区隔的地方用 1dp 细线；只有「可编辑的主要字段」给主题蓝浅描边，
 * 以此和「次要字段（价格）」「快捷按钮」拉开层次。
 */
private val CardShape = RoundedCornerShape(16.dp)      // 卡片
private val FieldShape = RoundedCornerShape(12.dp)     // 按钮
private val PillShape = CircleShape                    // 快捷按钮
private val MeasureHeight = 40.dp
private val DividerThickness = 1.dp

/** 主要输入框（名称 / 克重）的描边：平时是浅一档的主题蓝，聚焦时变实 */
private val FieldBorder = 1.5.dp
private const val FieldBorderAlpha = 0.45f

/** 次要素描边（价格）：浅灰，聚焦才转蓝 */
private val FieldBorderSubtle = 1.dp

/**
 * 快捷量按钮：**无边框**的胶囊，靠底色区分状态。
 *
 * 和左边的克重输入框刻意做成两种东西：输入框是「可编辑的主字段」（白底 + 蓝描边），
 * 这些是「一点就走」的快捷值（无边框 + 浅灰底）。上一轮曾把两者统一成同一种圆角矩形，
 * 那个方向读起来像「一排都是输入框」，反而分不出哪个能改。
 */
@Composable
private fun MeasureChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        else MaterialTheme.colorScheme.surfaceVariant,
        label = "measureChipBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "measureChipFg"
    )
    // 按压缩放反馈：照搬底部导航那套（按下 tween(90) 缩到 0.95，再 spring 带过冲弹回）。
    // 缩完 90ms 再复位，所以「点一下」的手感是弹一下而不是一直缩着
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = if (pressed) {
            tween(durationMillis = 90, easing = FastOutSlowInEasing)
        } else {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
        },
        label = "measureChipScale"
    )
    LaunchedEffect(pressed) {
        if (pressed) {
            delay(90)
            pressed = false
        }
    }
    Box(
        Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(MeasureHeight)
            .clip(PillShape)
            .background(bg)
            // indication = null：缩放本身就是反馈，再叠涟漪会打架
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                pressed = true
                onClick()
            }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
private fun GramsField(grams: Float, onGramsChanged: (Float) -> Unit) {
    var text by remember { mutableStateOf(Format.grams(grams)) }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(grams) {
        if (!focused) text = Format.grams(grams)
    }
    // 平时就是浅一档的蓝：这个框是「AI 给的克数，你可以改」的主字段，
    // 得和右边一排只读的快捷值区分开。聚焦时蓝加深，给一个正在输入的确认
    val border by animateColorAsState(
        targetValue = if (focused) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.primary.copy(alpha = FieldBorderAlpha),
        animationSpec = tween(150),
        label = "gramsBorder"
    )
    // 用 BasicTextField 自己拼外观：OutlinedTextField 的 56dp 最小高度压不下去，
    // 而这一行必须和 40dp 的快捷按钮对齐
    BasicTextField(
        value = text,
        onValueChange = { t ->
            text = t
            t.toFloatOrNull()?.let(onGramsChanged)
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        textStyle = MaterialTheme.typography.bodyMedium.copy(
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = Modifier
            .width(88.dp)
            .height(MeasureHeight)
            .onFocusChanged { focused = it.isFocused },
        decorationBox = { inner ->
            Row(
                Modifier
                    .fillMaxSize()
                    .clip(InputFieldShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(FieldBorder, border, InputFieldShape)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { inner() }
                Spacer(Modifier.width(8.dp))
                Text(
                    "g",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}

/**
 * 价格（选填）。写进 `FoodRecordEntity.price` 就会出现在「每日开销」的饮食支出里
 * （那里的 foodTotal 直接 SUM 这个字段），所以不需要、也不能再建一条记账。
 */
@Composable
private fun PriceField(price: Double?, onPriceChanged: (Double?) -> Unit) {
    // 用不带千分位的定长两位小数：输入框里出现「1,280.50」的话，
    // 边打字边被过滤器抹掉逗号，光标会跳
    fun fmt(v: Double?) = v?.let { String.format(Locale.US, "%.2f", it) } ?: ""

    var text by remember { mutableStateOf(fmt(price)) }
    var focused by remember { mutableStateOf(false) }
    // 外部把价格改掉时（合并套餐会求和）跟着刷新；正在输入时不打断
    LaunchedEffect(price) {
        if (!focused) text = fmt(price)
    }
    // 显式给 150ms：animateColorAsState 的默认是 spring()，颜色从灰到蓝会拖得偏久，
    // 而聚焦反馈要「立刻能感觉到」，150ms 是既看得见过渡又跟得上手速的档。
    // 平时是浅灰细描边（选填字段，权重低于名称/克重那条蓝的）
    val border by animateColorAsState(
        targetValue = if (focused) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
        else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(150),
        label = "priceBorder"
    )
    BasicTextField(
        value = text,
        onValueChange = { raw ->
            val filtered = priceInputFilter(raw)
            text = filtered
            onPriceChanged(filtered.trimEnd('.').toDoubleOrNull())
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        textStyle = MaterialTheme.typography.bodyMedium.copy(
            color = MaterialTheme.colorScheme.onSurface
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = Modifier
            .fillMaxWidth()
            .height(MeasureHeight)
            .onFocusChanged { focused = it.isFocused },
        decorationBox = { inner ->
            Row(
                Modifier
                    .fillMaxSize()
                    .clip(InputFieldShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(FieldBorderSubtle, border, InputFieldShape)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "¥",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (text.isEmpty()) {
                        Text(
                            "选填 · 用于每日开销联动",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFB0B0B0),
                            maxLines = 1
                        )
                    }
                    inner()
                }
            }
        }
    )
}

/* ---------------- 手动添加（弹窗：可搜食物库，也可直接输名字） ---------------- */

@Composable
private fun ManualAddDialog(
    container: AppContainer,
    onDismiss: () -> Unit,
    onAdd: (name: String, grams: Float, food: FoodHit?, kcal100: Float?, protein100: Float?, carb100: Float?, fat100: Float?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var gramsText by remember { mutableStateOf("100") }
    var kcalT by remember { mutableStateOf("") }
    var proteinT by remember { mutableStateOf("") }
    var carbT by remember { mutableStateOf("") }
    var fatT by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<FoodHit>>(emptyList()) }
    var selected by remember { mutableStateOf<FoodHit?>(null) }

    LaunchedEffect(name) {
        results = emptyList()
        if (name.isBlank() || selected?.name == name) return@LaunchedEffect
        delay(250)
        val query = name.trim()
        val remote = container.nutritionEngine.searchBoohee(query, 5).map { it.toHit() }
        results = remote.ifEmpty { container.repository.foodDao.observeSearch(query).first().map { it.toHit() } }
    }

    val grams = gramsText.toFloatOrNull() ?: 0f
    val validName = name.trim().isNotEmpty()

    EaseAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("手动添加食物") },
        text = {
            Column(
                Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    "搜索食物库选中可带出准确营养 · 搜不到就直接输名称 · 并在下面手动填每100g的热量/蛋白/碳水/脂肪",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; selected = null },
                    singleLine = true,
                    label = { Text("食物名称（可搜索）") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = InputFieldShape
                )
                results.take(5).forEach { food ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { selected = food; name = food.name; results = emptyList() }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(food.name, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${food.source.ifBlank { food.category }} · ${Format.kcal(food.kcalPer100g)} kcal/100g",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text("选用", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = gramsText,
                    onValueChange = { gramsText = it.filter { c -> c.isDigit() || c == '.' } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    label = { Text("份量（克）") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = InputFieldShape
                )
                Spacer(Modifier.height(8.dp))
                Text("每100g（识别不了/非库内时填 · 可为空）", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                NumberField("热量 kcal/100g", kcalT, { kcalT = it }, "")
                NumberField("蛋白质 g/100g", proteinT, { proteinT = it }, "")
                NumberField("碳水 g/100g", carbT, { carbT = it }, "")
                NumberField("脂肪 g/100g", fatT, { fatT = it }, "")
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val picked = selected ?: results.firstOrNull { it.name == name.trim() }
                    onAdd(name.trim(), grams, picked, kcalT.toFloatOrNull(), proteinT.toFloatOrNull(), carbT.toFloatOrNull(), fatT.toFloatOrNull())
                },
                enabled = validName && grams > 0f
            ) { Text("添加") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
