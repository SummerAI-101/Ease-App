@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.sticker

import com.healthdiary.app.ui.components.EaseActivityDots
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import com.healthdiary.app.ui.components.rememberMotionEnabled
import com.healthdiary.app.ui.icons.EaseIcons

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import com.healthdiary.app.ui.components.EaseLazyRow as LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.diet.DietNavigation
import com.healthdiary.app.ui.diet.CutoutEditor
import com.healthdiary.app.ui.collage.CollageNavigation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.FoodBookEntity
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.data.entity.StickerPlacementEntity
import com.healthdiary.app.ui.components.IconBadge
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.dashedBorder
import com.healthdiary.app.ui.diet.PriceInput
import com.healthdiary.app.ui.diet.UploadAreaShape
import com.healthdiary.app.ui.diet.UploadCorner
import com.healthdiary.app.ui.diet.defaultExpenseCategory
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.FoodCategory
import com.healthdiary.app.util.MealType
import com.healthdiary.app.util.Cutout
import com.healthdiary.app.util.StickerArt
import java.io.File
import kotlinx.coroutines.launch
import com.healthdiary.app.ui.components.EaseFilterChip
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseAlertDialog
import com.healthdiary.app.ui.theme.InputFieldShape
import com.healthdiary.app.ui.notes.NoteCanvasDocument
import com.healthdiary.app.ui.notes.NotePhotoEntry
import com.healthdiary.app.ui.notes.NotePhotos
import kotlinx.coroutines.NonCancellable

/** 拍照贴纸：两入口选图 → 后台自动 AI 抠图 → 成品贴纸预览 → 保存/插入三餐/加日历 */
@Composable
fun StickerScreen(
    container: AppContainer,
    navController: NavController,
    dailyNote: Boolean = false,
    initialPhotoUri: String? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var photo by remember { mutableStateOf<ImageBitmap?>(null) }
    var cutout by remember(photo) { mutableStateOf<Bitmap?>(null) }
    var editingCutout by remember(photo) { mutableStateOf(false) }
    var editedManually by remember(photo) { mutableStateOf(false) }
    var cutoutBusy by remember(photo) { mutableStateOf(photo != null) }
    var aiError by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var kcal by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var carb by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }
    var showInfo by remember { mutableStateOf(!dailyNote) }
    var showMealDialog by remember { mutableStateOf(false) }
    var showDateDialog by remember { mutableStateOf(false) }
    var showFoodBookDialog by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    fun useSticker(action: suspend (Bitmap) -> Unit) {
        val bitmap = cutout ?: return
        if (saving || cutoutBusy) return
        saving = true
        scope.launch {
            try { action(bitmap) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { EaseToast.showError("保存失败 · 请重试 · 填写内容已保留") }
            finally { saving = false }
        }
    }

    // 选图后后台自动抠图：本地模型优先（离线可用），配置了云端服务时会依次尝试
    var cutoutError by remember { mutableStateOf<String?>(null) }
    var cutoutSource by remember { mutableStateOf<Cutout.Source?>(null) }
    LaunchedEffect(photo) {
        val bmp = photo?.asAndroidBitmap()
        if (bmp != null) {
            cutoutBusy = true
            aiError = false
            cutoutError = null
            val result = if (dailyNote) Cutout.run(context, bmp) else Cutout.run(context, bmp, container.cutoutPrefsOnce())
            cutout = result?.bitmap
            cutoutSource = result?.source
            cutoutBusy = false
            aiError = cutout == null
            if (cutout == null) cutoutError = "没能识别出主体 · 可手动修改或换张照片"
        } else {
            cutout = null
            cutoutSource = null
            cutoutBusy = false
            aiError = false
            cutoutError = null
        }
    }

    // 预览与导出一致：showInfo 开时显示名称+热量，关时只有食物主体
    var previewSticker by remember(if (dailyNote) cutout else null) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(cutout,if(showInfo) name else "",if(showInfo) kcal else "",showInfo) {
        var generated: Bitmap?=null
        try {
            withContext(Dispatchers.IO) {
                generated=cutout?.let { if(showInfo) StickerArt.renderMaster(it,name,kcal) else StickerArt.renderMaster(it) }
            }
            previewSticker=generated?.asImageBitmap();generated=null
        } finally { generated?.recycle() }
    }
    androidx.compose.runtime.DisposableEffect(previewSticker) {
        val previous=previewSticker
        onDispose { previous?.asAndroidBitmap()?.recycle() }
    }
    var readJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun loadPhoto(uri: Uri) {
        readJob?.cancel()
        readJob=scope.launch {
            val decoded=decodePhoto(context,uri)
            if(decoded!=null) photo=decoded else EaseToast.showError("照片无法读取 请重新选择")
        }
    }

    val pickLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) loadPhoto(uri)
    }
    val storageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            scope.launch {
                doSave(context, cutout, name, kcal, showInfo) { msg, isError ->
                    if (isError) EaseToast.showError(msg) else EaseToast.showSuccess(msg)
                }
            }
        } else {
            EaseToast.showError("需要存储权限才能保存到相册")
        }
    }

    fun startPhotoCapture() {
        navController.navigate(Routes.cameraResult(if (dailyNote) "daily_sticker" else "sticker")) {
            launchSingleTop = true
        }
    }
    CameraResultEffect(navController,::loadPhoto)
    LaunchedEffect(initialPhotoUri) {
        initialPhotoUri?.takeIf { it.isNotBlank() }?.let { loadPhoto(Uri.parse(it)) }
    }

    fun saveDailyNote() = useSticker { bitmap ->
        val date = DateUtils.today()
        val noteId = withContext(Dispatchers.IO + NonCancellable) {
            container.repository.requireEditableRecords()
            val sticker = StickerArt.renderMaster(bitmap)
            val path = try { NotePhotos.writeSticker(context, sticker) } finally { sticker.recycle() }
            try {
                container.repository.appendDailyNoteAttachment(date, com.healthdiary.app.ui.notes.ActiveNoteTemplateIds.first()) { note ->
                    val entries = NotePhotos.entries(note.photosJson)
                    val document = NoteCanvasDocument.read(note.photosJson)
                        ?: NoteCanvasDocument.fromLegacy(note.content, entries)
                    val next = NoteCanvasDocument.photo(NotePhotoEntry(path), entries.size)
                    NoteCanvasDocument.encode(entries + next, document)
                }
            } catch (error: Exception) {
                NotePhotos.file(context, path).delete()
                throw error
            }
        }
        EaseToast.showSuccess("已存入今天的笔记")
        navController.navigate(Routes.noteEdit(noteId, date)) {
            popUpTo(Routes.DAILY_STICKER + "?photoUri={photoUri}") { inclusive = true }
            launchSingleTop = true
        }
    }

    // 存入食物本：保存贴纸图（是否显示名称与热量跟随当前开关）+ 完整营养（每 100g 折算，默认份量 100g）
    suspend fun saveToFoodBook(category: String) {
        container.repository.requireEditableRecords()
        val bmp = cutout ?: return
        val imagePath = withContext(Dispatchers.IO) {
            val sticker=StickerArt.renderMaster(bmp)
            try { saveFoodBookImage(context,sticker) } finally { sticker.recycle() }
        } ?: error("image save")
        val parsed = { s: String -> s.toFloatOrNull() ?: 0f }
        container.repository.foodBookDao.insert(
            FoodBookEntity(
                name = name.trim().ifBlank { "餐食贴纸" },
                category = category,
                kcalPer100g = parsed(kcal),
                proteinPer100g = parsed(protein),
                carbPer100g = parsed(carb),
                fatPer100g = parsed(fat),
                imagePath = imagePath,
                defaultGrams = 100f
            )
        )
        EaseToast.showSuccess("已存入常吃食物")
    }

    val motion = rememberMotionEnabled()
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(previewSticker, motion) {
        if (previewSticker != null) {
            reveal.snapTo(if (motion) 0f else 1f)
            if (motion) reveal.animateTo(1f, tween(850, easing = FastOutSlowInEasing))
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        SubTopBar(if (dailyNote) "日常贴纸" else "拍照贴纸",
            onBack = { if (!saving) navController.popBackStack() })

        if (photo == null) {
            // ① 上传区 + 两个入口按钮，直接让用户选图。
            // 原来这里只有一行文案和两个按钮，上半屏整个是空的；补一个和「拍照识别」页
            // 同款（同形状同虚线）的上传区，两页看起来才是同一个功能的两面。
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(UploadAreaShape)
                        .dashedBorder(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                            corner = UploadCorner
                        )
                        .clickable { startPhotoCapture() }
                        .padding(vertical = 26.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    IconBadge(
                        icon = EaseIcons.PhotoCamera,
                        accent = MaterialTheme.colorScheme.primary,
                        size = 64.dp,
                        corner = 32.dp,
                        iconSize = 30.dp
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (dailyNote) "拍一张照片，做成今天的笔记贴纸" else "拍摄或选择食物照片 · 自动生成透明贴纸",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "拍照",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    EasePrimaryButton(onClick = { startPhotoCapture() }, modifier = Modifier.weight(1f).height(52.dp)) {
                        Icon(EaseIcons.PhotoCamera, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("拍照")
                    }
                    EasePrimaryButton(
                        onClick = {
                            pickLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) {
                        Text("从相册选择图片")
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (!dailyNote) Text("优先在本机抠图；启用云端抠图服务后 失败时会发送照片继续处理", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else if (dailyNote) {
            DailyStickerPreview(
                bitmap = previewSticker,
                loading = cutoutBusy || (cutout != null && previewSticker == null),
                saving = saving,
                onAdjust = { editingCutout = true },
                onRetake = ::startPhotoCapture,
                onReplace = { pickLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onSave = ::saveDailyNote,
                modifier = Modifier.weight(1f)
            )
        } else {
            // 预览区
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(245.dp).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = .35f)),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            cutoutBusy -> {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    EaseActivityDots()
                                    Spacer(Modifier.height(10.dp))
                                    Text("正在生成贴纸…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            aiError -> {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("抠图失败", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    cutoutError?.let {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            it,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                            previewSticker != null -> {
                                Image(
                                    bitmap = previewSticker!!,
                                    contentDescription = "贴纸预览",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize().graphicsLayer {
                                        scaleX = .88f + .12f * reveal.value; scaleY = scaleX
                                    }.drawWithContent { clipRect(bottom = size.height * reveal.value) { this@drawWithContent.drawContent() } }
                                )
                            }
                        }
                    }
                }

                if (!cutoutBusy) item {
                    TextButton(onClick = { editingCutout = true }, enabled = !saving) {
                        Icon(EaseIcons.Edit, null, Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("手动修改")
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("显示名称与热量", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                if (editedManually) "已手动调整" else
                                    cutoutSource?.let { "抠图来源：${it.label}" } ?: "本地模型抠图 · 离线可用",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = showInfo, onCheckedChange = { showInfo = it })
                    }
                }

                if (showInfo) {
                    item {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("餐食名称") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = InputFieldShape
                        )
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NutritionField(kcal, { kcal = it }, "热量 kcal", Modifier.weight(1f))
                            NutritionField(protein, { protein = it }, "蛋白质 g", Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NutritionField(carb, { carb = it }, "碳水 g", Modifier.weight(1f))
                            NutritionField(fat, { fat = it }, "脂肪 g", Modifier.weight(1f))
                        }
                    }
                }
                item { DesignSection("这张贴纸用在哪") }
                item { DesignRow(EaseIcons.Restaurant, "插入本餐饮食", "核对营养后保存到今天的记录") { if (!saving && cutout != null && !cutoutBusy) showMealDialog = true } }
                item { DesignRow(EaseIcons.CalendarToday, "添加到饮食日历", "只放置贴纸 · 不重复计入热量") { if (!saving && cutout != null && !cutoutBusy) showDateDialog = true } }
                item { DesignRow(EaseIcons.PhotoLibrary, "放进今日拼贴", "自由摆放 · 让餐桌成为作品") {
                    useSticker { bitmap ->
                        val file = withContext(Dispatchers.IO) { saveStickerFile(context, StickerArt.renderMaster(bitmap)) } ?: error("sticker save")
                        CollageNavigation.pendingStickerPath.value = file
                        navController.navigate(Routes.COLLAGE)
                    }
                } }
                item { DesignRow(EaseIcons.MenuBook, "存入常吃食物", "保存营养和贴纸 · 下次按份量复用") { if (!saving && cutout != null && !cutoutBusy) showFoodBookDialog = true } }
                item { DesignRow(EaseIcons.SaveAlt, "导出透明贴纸", "保存 PNG 图片到相册") {
                    if (!saving && cutout != null && !cutoutBusy) {
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) storageLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        else scope.launch { doSave(context, cutout, name, kcal, showInfo) { msg, error -> if (error) EaseToast.showError(msg) else EaseToast.showSuccess(msg) } }
                    }
                } }
                if (saving) item { EaseActivityDots(Modifier.size(22.dp)) }
            }
        }
    }

    val editorPhoto = photo
    if (editingCutout && editorPhoto != null) {
        val original = editorPhoto.asAndroidBitmap()
        CutoutEditor(original, cutout ?: original, onApply = { edited ->
            check(photo === editorPhoto) { "照片已更换，请重新调整" }
            cutout = checkNotNull(edited.copy(Bitmap.Config.ARGB_8888, false))
            aiError = false
            cutoutError = null
            editedManually = true
        }, onDismiss = { editingCutout = false })
    }

    if (showMealDialog) {
        var meal by remember { mutableStateOf(DietNavigation.visibleMeal.value ?: when (java.time.LocalTime.now().hour) { in 5..10 -> MealType.BREAKFAST; in 11..14 -> MealType.LUNCH; in 17..21 -> MealType.DINNER; else -> MealType.SNACK }) }
        var stickerPrice by remember { mutableStateOf("") }
        var stickerCategory by remember(meal) { mutableStateOf(defaultExpenseCategory(meal)) }
        // 底部面板（原来是居中对话框）：全 App 只有「多行必须读完」才用对话框，
        // 选餐次 + 填花费属于普通选择型录入，该走面板
        AppBottomSheet(
            onDismiss = { if (!saving) showMealDialog = false },
            scrollable = true
        ) {
            SheetHeader("插入今日饮食记录", { if (!saving) showMealDialog = false })
            Column(Modifier.padding(horizontal = 20.dp)) {
                SheetSectionLabel("选择餐次")
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MealType.all.forEach { m ->
                        item {
                            EaseFilterChip(selected = meal == m, onClick = { meal = m }, label = { Text(MealType.label(m)) })
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                // 花费（可选）+ 分类：与其他录入方式一致
                PriceInput(
                    priceText = stickerPrice,
                    onPriceChange = { stickerPrice = it },
                    category = stickerCategory,
                    onCategoryChange = { stickerCategory = it }
                )
                Spacer(Modifier.height(16.dp))
                // 写入中禁止关闭 / 重复提交：useSticker 自己有 saving 闸门，
                // 这里再挡一次「点遮罩/返回键」，否则面板先没了、写入还在路上
                SheetActions(
                    confirmText = if (saving) "保存中…" else "插入",
                    confirmEnabled = !saving,
                    onConfirm = {
                        useSticker { bitmap ->
                            val parsed = { value: String -> value.toFloatOrNull()?.takeIf { it.isFinite() && it >= 0f } ?: 0f }
                            val path = withContext(Dispatchers.IO) { saveStickerFile(context, StickerArt.renderMaster(bitmap)) } ?: error("sticker save")
                            container.repository.recordFood(FoodRecordEntity(
                                date = DateUtils.today(), mealType = meal, foodName = name.trim().ifBlank { "餐食贴纸" },
                                grams = 0f, kcal = parsed(kcal), protein = parsed(protein), carb = parsed(carb), fat = parsed(fat),
                                imagePath = path, price = stickerPrice.trim().trimEnd('.').toDoubleOrNull(), expenseCategory = stickerCategory))
                            showMealDialog = false
                            EaseToast.showSuccess("已插入今日" + MealType.label(meal))
                        }
                    },
                    onDismiss = { if (!saving) showMealDialog = false }
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showDateDialog) {
        var date by remember { mutableStateOf(DateUtils.today()) }
        // 同样改成底部面板：日期选择本来就是面板化的交互（UnifiedDateBar 也是）
        AppBottomSheet(
            onDismiss = { if (!saving) showDateDialog = false },
            scrollable = true
        ) {
            SheetHeader("添加到日历", { if (!saving) showDateDialog = false })
            Column(Modifier.padding(horizontal = 20.dp)) {
                SheetSectionLabel("选哪一天")
                Spacer(Modifier.height(8.dp))
                DesignDateField(date = date, onDateChange = { date = it })
                Spacer(Modifier.height(16.dp))
                SheetActions(
                    confirmText = if (saving) "保存中…" else "添加",
                    confirmEnabled = !saving,
                    onConfirm = {
                        useSticker { bitmap ->
                            container.repository.requireEditableRecords()
                            val path = withContext(Dispatchers.IO) { saveStickerFile(context, StickerArt.renderMaster(bitmap)) } ?: error("sticker save")
                            container.repository.stickerPlacementDao.insert(StickerPlacementEntity(date = date, imagePath = path, name = name.trim().ifBlank { "餐食贴纸" }))
                            showDateDialog = false
                            EaseToast.showSuccess("已添加到日历（" + DateUtils.display(date) + "）")
                        }
                    },
                    onDismiss = { if (!saving) showDateDialog = false }
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showFoodBookDialog) {
        FoodBookCategoryDialog(
            saving = saving,
            onConfirm = { category ->
                useSticker { saveToFoodBook(category); showFoodBookDialog = false }
            },
            onDismiss = { showFoodBookDialog = false }
        )
    }

}

/** 存入食物本前选择分类：常见食物分类 + 自定义。底部面板，不是居中对话框 */
@Composable
private fun FoodBookCategoryDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    saving: Boolean = false
) {
    var category by remember { mutableStateOf("其他") }
    var custom by remember { mutableStateOf("") }
    var isCustom by remember { mutableStateOf(false) }

    AppBottomSheet(
        onDismiss = { if (!saving) onDismiss() },
        scrollable = true
    ) {
        SheetHeader("存入常吃食物", { if (!saving) onDismiss() })
        Column(
            Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SheetSectionLabel("选择分类")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(FoodCategory.all) { c ->
                    EaseFilterChip(
                        selected = !isCustom && category == c,
                        onClick = { isCustom = false; category = c },
                        label = { Text(c) }
                    )
                }
                item {
                    EaseFilterChip(
                        selected = isCustom,
                        onClick = { isCustom = true },
                        label = { Text("自定义") }
                    )
                }
            }
            if (isCustom) {
                OutlinedTextField(
                    value = custom,
                    onValueChange = { custom = it.take(12) },
                    label = { Text("自定义分类") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = InputFieldShape
                )
            }
            Spacer(Modifier.height(6.dp))
            SheetActions(
                confirmText = if (saving) "保存中…" else "存入",
                confirmEnabled = (!isCustom || custom.isNotBlank()) && !saving,
                onConfirm = { onConfirm(if (isCustom) custom.trim().ifBlank { "其他" } else category) },
                onDismiss = { if (!saving) onDismiss() }
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun NutritionField(value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.filter { c -> c.isDigit() || c == '.' }) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = modifier,
        shape = InputFieldShape
    )
}

private suspend fun decodePhoto(context: Context, uri: Uri): ImageBitmap? =
    com.healthdiary.app.util.ScanPhoto.prepare(context,uri)?.preview

/**
 * 保存贴纸到相册（透明背景 PNG）。
 * showInfo 开：食物主体 + 柔和阴影 + 名称与热量；关：只有食物主体。
 */
private suspend fun doSave(
    context: Context,
    cutout: Bitmap?,
    name: String,
    kcal: String,
    showInfo: Boolean,
    /**
     * 第二个参数是**这次是不是失败**。成功与失败混走同一个回调（抠图不可用 /
     * 写不进相册 / 已保存到相册），由这里直接标出来，别让调用方去猜文案。
     */
    onResult: (String, Boolean) -> Unit
) {
    if (cutout == null) {
        onResult("AI抠图暂时不可用", true)
        return
    }
    val ok = withContext(Dispatchers.IO) {
      val bitmap = if (showInfo) StickerArt.renderMaster(cutout, name, kcal) else StickerArt.renderMaster(cutout)
      try {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "餐食贴纸_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/HealthDiary")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return@withContext false
        context.contentResolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        } ?: false
      } catch (_: Exception) {
        false
      } finally { bitmap.recycle() }
    }
    onResult(if (ok) "贴纸已保存到相册" else "保存失败 · 请重试", !ok)
}

/** 保存贴纸位图到内部存储（供日历放置使用），返回路径 */
private fun saveStickerFile(context: Context, bitmap: Bitmap): String? = try {
    val dir = File(context.filesDir, "stickers").apply { mkdirs() }
    val file = File(dir, "sticker_${System.currentTimeMillis()}.png")
    file.outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
    file.absolutePath
} catch (_: Exception) {
    null
} finally { bitmap.recycle() }

/** 保存食物本用的贴纸图到内部存储（透明底 PNG），返回路径 */
private fun saveFoodBookImage(context: Context, cutout: Bitmap): String? = try {
    val dir = File(context.filesDir, "foodbook").apply { mkdirs() }
    val file = File(dir, "food_${System.currentTimeMillis()}.png")
    file.outputStream().use { out -> cutout.compress(Bitmap.CompressFormat.PNG, 100, out) }
    file.absolutePath
} catch (_: Exception) {
    null
}

