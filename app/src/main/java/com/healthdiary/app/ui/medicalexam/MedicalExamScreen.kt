@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)

package com.healthdiary.app.ui.medicalexam

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.ExamIndicatorFlag
import com.healthdiary.app.data.entity.MedicalExamCategory
import com.healthdiary.app.data.entity.MedicalExamCodec
import com.healthdiary.app.data.entity.MedicalExamItem
import com.healthdiary.app.data.entity.MedicalExamRecordEntity
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.AppTextField
import com.healthdiary.app.ui.components.CameraResultEffect
import com.healthdiary.app.ui.components.EaseGlassDropdownMenu
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.EaseToolbarButton
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.components.SubPageGlassScroll
import com.healthdiary.app.ui.components.navigationBarBottomInset
import com.healthdiary.app.ui.components.rememberMotionEnabled
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.LocalEaseTokens
import java.io.File
import kotlinx.coroutines.delay

private val ExamAccent = Color(0xFF0EA5E9)
private val FlagHigh = Color(0xFFE05252)
private val FlagLow = Color(0xFF3B82F6)
private val FlagNormal = Color(0xFF2BAE78)
private val FlagAttention = Color(0xFFE09124)

private fun flagColor(flag: ExamIndicatorFlag): Color = when (flag) {
    ExamIndicatorFlag.HIGH -> FlagHigh
    ExamIndicatorFlag.LOW -> FlagLow
    ExamIndicatorFlag.ATTENTION -> FlagAttention
    ExamIndicatorFlag.NORMAL -> FlagNormal
}

@Composable
fun MedicalExamScreen(container: AppContainer, navController: NavController) {
    val vm: MedicalExamViewModel = viewModel { MedicalExamViewModel(container) }
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val dark = LocalDarkTheme.current
    val tokens = LocalEaseTokens.current
    val cardBg = tokens.cardFill
    val cardBorder = tokens.cardBorder
    val softTileBg = if (dark) MaterialTheme.colorScheme.surfaceContainer else Color(0xFFF5F7FB)

    var editorDraft by remember { mutableStateOf<ExamScanDraft?>(null) }
    var editingId by remember { mutableStateOf(0L) }
    var detailRecord by remember { mutableStateOf<MedicalExamRecordEntity?>(null) }
    var activeCategoryFilter by remember { mutableStateOf<String?>(null) }
    var scanMenuOpen by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            vm.importAndExtractPhoto(context, uri) { draft ->
                editingId = 0L
                editorDraft = draft
            }
        }
    }

    // 支持直接用应用内无闪烁相机拍摄化验单并自动 AI 提取
    CameraResultEffect(navController) { uri ->
        vm.importAndExtractPhoto(context, uri) { draft ->
            editingId = 0L
            editorDraft = draft
        }
    }

    val listState = rememberLazyListState()
    val navBottom = navigationBarBottomInset()
    val filteredRecords = remember(state.records, activeCategoryFilter) {
        if (activeCategoryFilter == null) state.records
        else state.records.filter { it.category == activeCategoryFilter }
    }
    val totalAbnormal = remember(state.records) { state.records.sumOf { it.abnormalCount } }

    SubPageGlassScroll(
        title = "体检与化验档案",
        onBack = { navController.popBackStack() },
        listState = listState,
        actions = {
            Box {
                EaseToolbarButton(
                    icon = EaseIcons.PhotoCamera,
                    description = "拍照或相册 AI 提取",
                    onClick = { scanMenuOpen = true },
                    enabled = !state.scanning
                )
                EaseGlassDropdownMenu(
                    expanded = scanMenuOpen,
                    onDismissRequest = { scanMenuOpen = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("拍化验单") },
                        leadingIcon = { Icon(EaseIcons.PhotoCamera, null, Modifier.size(18.dp)) },
                        onClick = {
                            scanMenuOpen = false
                            navController.navigate(Routes.cameraResult("exam"))
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("相册 AI 提取") },
                        leadingIcon = { Icon(EaseIcons.PhotoLibrary, null, Modifier.size(18.dp)) },
                        onClick = {
                            scanMenuOpen = false
                            imagePicker.launch("image/*")
                        }
                    )
                }
            }
            EaseToolbarButton(
                icon = EaseIcons.Add,
                description = "手动录入",
                onClick = { editingId = 0L; editorDraft = ExamScanDraft() },
                enabled = !state.scanning,
                emphasized = true
            )
        }
    ) { topInset ->
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = topInset + 4.dp,
                    bottom = 28.dp + navBottom
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "exam-seg") {
                    val trackBg = if (dark) MaterialTheme.colorScheme.surfaceContainerHigh else Color(0xFFECEEF3)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(trackBg)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ExamArchiveTab.entries.forEach { tab ->
                            val active = tab == state.tab
                            Box(
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(if (active) ExamAccent else Color.Transparent)
                                    .clickable { vm.selectTab(tab) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    tab.label,
                                    fontSize = 14.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (state.scanning) {
                    item(key = "exam-scanning") {
                        ExamScanningCard(
                            photoFile = state.scanningPhotoFile,
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            softTileBg = softTileBg
                        )
                    }
                }

                state.scanError?.let { err ->
                    item(key = "exam-err") {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(FlagAttention.copy(alpha = 0.12f))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(err, style = MaterialTheme.typography.bodySmall, color = FlagAttention, modifier = Modifier.weight(1f))
                            TextButton(onClick = vm::clearScanError) { Text("知道了") }
                        }
                    }
                }

                when (state.tab) {
                    ExamArchiveTab.RECORDS -> {
                        item(key = "exam-summary") {
                            ExamOverviewCard(
                                archiveCount = state.records.size,
                                indicatorCount = state.trendGroups.size,
                                abnormalCount = totalAbnormal,
                                cardBg = cardBg,
                                cardBorder = cardBorder,
                                softTileBg = softTileBg
                            )
                        }
                        item(key = "exam-cats") {
                            ExamCategoryGrid(
                                activeCategory = activeCategoryFilter,
                                counts = state.records.groupingBy { it.category }.eachCount(),
                                cardBg = cardBg,
                                cardBorder = cardBorder,
                                softTileBg = softTileBg,
                                onSelect = { code ->
                                    if (state.records.isEmpty()) {
                                        editingId = 0L
                                        editorDraft = ExamScanDraft(
                                            title = MedicalExamCategory.of(code).label,
                                            category = code
                                        )
                                    } else {
                                        activeCategoryFilter = if (activeCategoryFilter == code) null else code
                                    }
                                }
                            )
                        }
                        if (filteredRecords.isEmpty()) {
                            item(key = "exam-empty") {
                                ExamGuideCard(
                                    cardBg = cardBg,
                                    cardBorder = cardBorder,
                                    softTileBg = softTileBg,
                                    hasFilter = activeCategoryFilter != null,
                                    onClearFilter = { activeCategoryFilter = null }
                                )
                            }
                        } else {
                            items(filteredRecords, key = { it.id }) { rec ->
                                ExamRecordCard(rec, cardBg = cardBg, cardBorder = cardBorder, onClick = { detailRecord = rec })
                            }
                        }
                    }

                    ExamArchiveTab.COMPARE -> {
                        if (state.trendGroups.isEmpty()) {
                            item(key = "compare-empty") {
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(cardBg)
                                        .border(0.75.dp, cardBorder, RoundedCornerShape(20.dp))
                                        .padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("跨年指标趋势对比", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "上传或录入带结构化数值的化验单后，相同指标（如空腹血糖、尿酸、总胆固醇、TSH 等）会自动按时间排列对比涨跌，复诊时一眼看清变化。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            items(state.trendGroups, key = { it.name }) { group ->
                                IndicatorTrendCard(group, cardBg = cardBg, cardBorder = cardBorder)
                            }
                        }
                    }
                }
            }
        }
    }

    detailRecord?.let { rec ->
        ExamDetailSheet(
            record = rec,
            softTileBg = softTileBg,
            onDismiss = { detailRecord = null },
            onEdit = {
                detailRecord = null
                editingId = rec.id
                editorDraft = ExamScanDraft(
                    title = rec.title,
                    date = rec.date,
                    hospital = rec.hospital,
                    category = rec.category,
                    imagePath = rec.imagePath,
                    summary = rec.summary,
                    items = MedicalExamCodec.decode(rec.itemsJson),
                    note = rec.note
                )
            },
            onDelete = {
                vm.deleteRecord(rec)
                detailRecord = null
            }
        )
    }

    editorDraft?.let { draft ->
        ExamEditorSheet(
            initial = draft,
            isEdit = editingId > 0L,
            onDismiss = { editorDraft = null },
            onSave = { updated ->
                if (updated.title.isBlank()) {
                    Toast.makeText(context, "请填写报告名称", Toast.LENGTH_SHORT).show()
                    return@ExamEditorSheet
                }
                vm.saveRecord(editingId, updated)
                editorDraft = null
            }
        )
    }
}

@Composable
private fun ExamScanningCard(
    photoFile: String?,
    cardBg: Color,
    cardBorder: Color,
    softTileBg: Color
) {
    val context = LocalContext.current
    val motion = rememberMotionEnabled()
    val preview = remember(photoFile) {
        if (photoFile.isNullOrBlank()) null
        else runCatching {
            val f = File(context.filesDir, "exam_photos/$photoFile")
            if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
        }.getOrNull()
    }
    val stages = remember {
        listOf(
            "正在识别报告版面与医院信息",
            "小易正在逐项提取化验数值与单位",
            "正在比对参考区间与需关注指标"
        )
    }
    var stageIdx by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2200)
            stageIdx = (stageIdx + 1) % stages.size
        }
    }
    val transition = rememberInfiniteTransition(label = "examScan")
    val sweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Reverse),
        label = "examBeam"
    )
    val shimmer by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "examPulse"
    )
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardBg)
            .border(1.dp, ExamAccent.copy(alpha = 0.32f), shape)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(width = 64.dp, height = 82.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(softTileBg),
            contentAlignment = Alignment.Center
        ) {
            if (preview != null) {
                Image(
                    bitmap = preview,
                    contentDescription = "待识别报告",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(EaseIcons.AutoAwesome, null, Modifier.size(24.dp), tint = ExamAccent)
            }
            if (motion) {
                Canvas(Modifier.fillMaxSize()) {
                    val beamY = size.height * sweep
                    val bandH = (size.height * 0.28f).coerceAtLeast(10f)
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, ExamAccent.copy(alpha = 0.36f), Color.Transparent),
                            startY = beamY - bandH / 2f,
                            endY = beamY + bandH / 2f
                        ),
                        topLeft = Offset(0f, beamY - bandH / 2f),
                        size = Size(size.width, bandH)
                    )
                    drawLine(
                        color = ExamAccent.copy(alpha = 0.9f),
                        start = Offset(0f, beamY),
                        end = Offset(size.width, beamY),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(ExamAccent.copy(alpha = if (motion) shimmer else 1f))
                )
                Text(
                    "小易 AI 识别中",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ExamAccent
                )
            }
            AnimatedContent(
                targetState = stages[stageIdx],
                transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
                label = "examStage"
            ) { msg ->
                Text(
                    msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(ExamAccent.copy(alpha = 0.14f))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(if (motion) 0.28f + 0.52f * sweep else 0.55f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(ExamAccent)
                )
            }
        }
    }
}

@Composable
private fun ExamOverviewCard(
    archiveCount: Int,
    indicatorCount: Int,
    abnormalCount: Int,
    cardBg: Color,
    cardBorder: Color,
    softTileBg: Color
) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardBg)
            .border(0.75.dp, cardBorder, shape)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OverviewPill("归档报告", "$archiveCount 份", ExamAccent, softTileBg, Modifier.weight(1f))
        OverviewPill("追踪指标", "$indicatorCount 项", FlagNormal, softTileBg, Modifier.weight(1f))
        OverviewPill("需关注项", "$abnormalCount 项", if (abnormalCount > 0) FlagHigh else MaterialTheme.colorScheme.onSurfaceVariant, softTileBg, Modifier.weight(1f))
    }
}

@Composable
private fun OverviewPill(label: String, value: String, valueColor: Color, bg: Color, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = valueColor, maxLines = 1)
        Spacer(Modifier.height(3.dp))
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun ExamCategoryGrid(
    activeCategory: String?,
    counts: Map<String, Int>,
    cardBg: Color,
    cardBorder: Color,
    softTileBg: Color,
    onSelect: (String) -> Unit
) {
    val entries = listOf(
        Triple(MedicalExamCategory.GENERAL, "年度 / 入职常规体检", Color(0xFF0EA5E9)),
        Triple(MedicalExamCategory.BLOOD, "血常规 · 肝肾功 · 血脂", Color(0xFFEB6F63)),
        Triple(MedicalExamCategory.IMAGING, "B超 · CT · 胸片报告", Color(0xFF8B5CF6)),
        Triple(MedicalExamCategory.SPECIALTY, "甲功 · 激素 · 复查项", Color(0xFF2BAE78))
    )
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardBg)
            .border(0.75.dp, cardBorder, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("按类别归档", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (activeCategory != null) {
                Text(
                    "查看全部",
                    style = MaterialTheme.typography.labelSmall,
                    color = ExamAccent,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onSelect(activeCategory) }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        entries.chunked(2).forEach { rowItems ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowItems.forEach { (cat, desc, tint) ->
                    val active = activeCategory == cat.code
                    val cnt = counts[cat.code] ?: 0
                    val tileShape = RoundedCornerShape(14.dp)
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(tileShape)
                            .background(if (active) tint.copy(alpha = 0.14f) else softTileBg)
                            .border(
                                width = if (active) 1.dp else 0.dp,
                                color = if (active) tint.copy(alpha = 0.45f) else Color.Transparent,
                                shape = tileShape
                            )
                            .clickable { onSelect(cat.code) }
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(tint))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                cat.label,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (cnt > 0) {
                                Spacer(Modifier.width(4.dp))
                                Text("$cnt", fontSize = 11.sp, color = tint, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            desc,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExamGuideCard(
    cardBg: Color,
    cardBorder: Color,
    softTileBg: Color,
    hasFilter: Boolean,
    onClearFilter: () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardBg)
            .border(0.75.dp, cardBorder, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (hasFilter) {
            Text("该分类下暂时没有归档报告", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = onClearFilter) { Text("查看全部分类") }
        } else {
            Text("如何建立你的长期体检档案", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            listOf(
                "1" to "点右上角相机图标可「拍化验单」或「相册 AI 提取」，点「+」可手动录入",
                "2" to "偏高 / 偏低指标会自动标色汇总，同步计入小易健康对话上下文",
                "3" to "以后复查同一项目，切到顶部「历年对比」自动生成跨年趋势对照"
            ).forEach { (num, text) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(softTileBg)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(20.dp).clip(CircleShape).background(ExamAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(num, fontSize = 11.sp, color = ExamAccent, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ExamRecordCard(
    record: MedicalExamRecordEntity,
    cardBg: Color,
    cardBorder: Color,
    onClick: () -> Unit
) {
    val items = remember(record.itemsJson) { MedicalExamCodec.decode(record.itemsJson) }
    val abnormalItems = remember(items) { items.filter { it.isAbnormal } }
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardBg)
            .border(0.75.dp, cardBorder, shape)
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    record.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                val meta = buildList {
                    add(record.date)
                    add(MedicalExamCategory.of(record.category).label)
                    if (record.hospital.isNotBlank()) add(record.hospital)
                }.joinToString(" · ")
                Text(
                    meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val badgeColor = if (record.abnormalCount > 0) FlagHigh else FlagNormal
            val badgeText = if (record.abnormalCount > 0) "${record.abnormalCount} 项关注" else if (items.isNotEmpty()) "指标正常" else "已归档"
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(badgeColor.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    badgeText,
                    fontSize = 11.sp,
                    color = badgeColor,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
        if (record.summary.isNotBlank()) {
            Spacer(Modifier.height(9.dp))
            Text(
                record.summary,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (abnormalItems.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            val maxShown = 4
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                abnormalItems.take(maxShown).forEach { item ->
                    val c = flagColor(item.flag)
                    val valueUnit = if (item.unit.isNotBlank()) "${item.value} ${item.unit}" else item.value
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(c.copy(alpha = 0.10f))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            "${item.name} $valueUnit",
                            fontSize = 11.5.sp,
                            color = c,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (abnormalItems.size > maxShown) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            "+${abnormalItems.size - maxShown} 项",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IndicatorTrendCard(group: IndicatorTrendGroup, cardBg: Color, cardBorder: Color) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardBg)
            .border(0.75.dp, cardBorder, shape)
            .padding(16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                group.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (group.refRange.isNotBlank()) {
                Text(
                    "参考 ${group.refRange}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        group.points.forEachIndexed { idx, pt ->
            val prev = group.points.getOrNull(idx - 1)?.numericValue
            val curr = pt.numericValue
            val deltaText = if (prev != null && curr != null) {
                val d = curr - prev
                when {
                    d > 0.001 -> " ↑"
                    d < -0.001 -> " ↓"
                    else -> " →"
                }
            } else ""
            val c = flagColor(pt.flag)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    pt.date,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.widthIn(min = 84.dp)
                )
                Text(
                    "${pt.value} ${pt.unit}$deltaText".trim(),
                    fontWeight = FontWeight.Medium,
                    color = c,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(c.copy(alpha = 0.10f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(pt.flag.label, fontSize = 11.sp, color = c, fontWeight = FontWeight.Medium)
                }
            }
            if (idx < group.points.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            }
        }
    }
}

@Composable
private fun ExamDetailSheet(
    record: MedicalExamRecordEntity,
    softTileBg: Color,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val items = remember(record.itemsJson) { MedicalExamCodec.decode(record.itemsJson) }
    val photoBitmap = remember(record.imagePath) {
        if (record.imagePath.isBlank()) null
        else runCatching {
            val f = File(context.filesDir, "exam_photos/${record.imagePath}")
            if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
        }.getOrNull()
    }

    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        SheetHeader(record.title, onDismiss)
        Column(Modifier.padding(horizontal = 20.dp)) {
            val meta = listOfNotNull(
                record.date,
                MedicalExamCategory.of(record.category).label,
                record.hospital.takeIf { it.isNotBlank() }
            ).joinToString(" · ")
            Text(meta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            if (photoBitmap != null) {
                Spacer(Modifier.height(12.dp))
                Image(
                    bitmap = photoBitmap,
                    contentDescription = record.title,
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                )
            }

            if (record.summary.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(softTileBg).padding(14.dp)
                ) {
                    Text("摘要", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(record.summary, style = MaterialTheme.typography.bodySmall)
                }
            }

            if (items.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text("结构化指标（${items.size} 项）", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                items.forEach { item ->
                    val c = flagColor(item.flag)
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                item.name,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (item.refRange.isNotBlank()) {
                                Text(
                                    "参考：${item.refRange}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            "${item.value} ${item.unit}".trim(),
                            fontWeight = FontWeight.SemiBold,
                            color = c,
                            maxLines = 1
                        )
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(c.copy(alpha = 0.10f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(item.flag.label, fontSize = 11.sp, color = c, fontWeight = FontWeight.Medium)
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                }
            }

            if (record.note.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text("备注：${record.note}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDelete) { Text("删除", color = MaterialTheme.colorScheme.error) }
                Spacer(Modifier.weight(1f))
                EasePrimaryButton(onClick = onEdit) { Text("编辑") }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ExamEditorSheet(
    initial: ExamScanDraft,
    isEdit: Boolean,
    onDismiss: () -> Unit,
    onSave: (ExamScanDraft) -> Unit
) {
    var title by remember(initial) { mutableStateOf(initial.title) }
    var date by remember(initial) { mutableStateOf(initial.date) }
    var hospital by remember(initial) { mutableStateOf(initial.hospital) }
    var category by remember(initial) { mutableStateOf(initial.category) }
    var summary by remember(initial) { mutableStateOf(initial.summary) }
    var note by remember(initial) { mutableStateOf(initial.note) }
    val items = remember(initial) { mutableStateListOf<MedicalExamItem>().apply { addAll(initial.items) } }

    var newName by remember { mutableStateOf("") }
    var newValue by remember { mutableStateOf("") }
    var newUnit by remember { mutableStateOf("") }
    var newFlag by remember { mutableStateOf(ExamIndicatorFlag.NORMAL) }

    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        SheetHeader(if (isEdit) "编辑体检档案" else "保存体检档案", onDismiss)
        Column(Modifier.padding(horizontal = 20.dp)) {
            AppTextField(value = title, onValueChange = { title = it.take(40) }, placeholder = "报告名称（如 2026 年度体检）", modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextField(value = date, onValueChange = { date = it.take(10) }, placeholder = "日期 yyyy-MM-dd", modifier = Modifier.weight(1f))
                AppTextField(value = hospital, onValueChange = { hospital = it.take(30) }, placeholder = "机构/医院（选填）", modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MedicalExamCategory.entries.forEach { cat ->
                    val active = cat.code == category
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(if (active) ExamAccent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                            .clickable { category = cat.code }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(cat.label, fontSize = 12.sp, color = if (active) Color.White else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            AppTextField(value = summary, onValueChange = { summary = it.take(300) }, placeholder = "异常摘要 / 医生建议（选填）", singleLine = false, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            Text("关键指标（${items.size} 项）", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            items.forEachIndexed { idx, item ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${item.name}  ${item.value}${item.unit}", modifier = Modifier.weight(1f), fontSize = 13.sp, color = flagColor(item.flag))
                    TextButton(onClick = { items.removeAt(idx) }) { Text("移除", fontSize = 12.sp) }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AppTextField(value = newName, onValueChange = { newName = it.take(24) }, placeholder = "指标名", modifier = Modifier.weight(1.2f))
                AppTextField(value = newValue, onValueChange = { newValue = it.take(16) }, placeholder = "数值", modifier = Modifier.weight(0.8f))
                AppTextField(value = newUnit, onValueChange = { newUnit = it.take(12) }, placeholder = "单位", modifier = Modifier.weight(0.7f))
            }
            Spacer(Modifier.height(6.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ExamIndicatorFlag.entries.forEach { fl ->
                    val active = fl == newFlag
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(if (active) flagColor(fl) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                            .clickable { newFlag = fl }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(fl.label, fontSize = 11.5.sp, color = if (active) Color.White else MaterialTheme.colorScheme.onSurface)
                    }
                }
                OutlinedButton(
                    onClick = {
                        if (newName.isNotBlank() && newValue.isNotBlank()) {
                            items.add(MedicalExamItem(newName.trim(), newValue.trim(), newUnit.trim(), "", newFlag))
                            newName = ""; newValue = ""; newUnit = ""; newFlag = ExamIndicatorFlag.NORMAL
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text("添加指标", fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            AppTextField(value = note, onValueChange = { note = it.take(120) }, placeholder = "个人备注（选填）", modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                EasePrimaryButton(
                    onClick = {
                        onSave(
                            initial.copy(
                                title = title.trim(),
                                date = date.trim(),
                                hospital = hospital.trim(),
                                category = category,
                                summary = summary.trim(),
                                items = items.toList(),
                                note = note.trim()
                            )
                        )
                    }
                ) { Text("保存档案") }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
