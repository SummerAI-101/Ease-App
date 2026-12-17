@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.bloodpressure

import android.graphics.Paint
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.BloodPressureLevel
import com.healthdiary.app.data.entity.BloodPressurePeriod
import com.healthdiary.app.data.entity.BloodPressureRecordEntity
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.AppTextField
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.EaseToolbarButton
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.components.SheetRowDivider
import com.healthdiary.app.ui.components.SheetRowGroup
import com.healthdiary.app.ui.components.SubPageGlassScroll
import com.healthdiary.app.ui.components.navigationBarBottomInset
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.LocalEaseTokens
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.MedicalReportExporter
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val BpCoral = Color(0xFFEB6F63)
private val BpCoralDark = Color(0xFFF0857A)
private val BpDiastolic = Color(0xFF3B82F6)
private val BpNormal = Color(0xFF2BAE78)
private val BpElevated = Color(0xFFE09124)
private val BpHigh = Color(0xFFE05252)
private val BpLow = Color(0xFF3B82F6)

private fun levelColor(level: BloodPressureLevel): Color = when (level) {
    BloodPressureLevel.NORMAL -> BpNormal
    BloodPressureLevel.ELEVATED -> BpElevated
    BloodPressureLevel.STAGE1, BloodPressureLevel.STAGE2 -> BpHigh
    BloodPressureLevel.LOW -> BpLow
}

@Composable
fun BloodPressureScreen(container: AppContainer, navController: NavController) {
    val vm: BloodPressureViewModel = viewModel { BloodPressureViewModel(container.repository) }
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dark = LocalDarkTheme.current
    val tokens = LocalEaseTokens.current
    val accent = if (dark) BpCoralDark else BpCoral
    val cardBg = tokens.cardFill
    val softTileBg = if (dark) MaterialTheme.colorScheme.surfaceContainer else Color(0xFFF6F7FA)

    var editing by remember { mutableStateOf<BloodPressureRecordEntity?>(null) }
    var editorOpen by remember { mutableStateOf(false) }
    var exportSheetOpen by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val navBottom = navigationBarBottomInset()
    val allStats = remember(state.allRecords) { BloodPressureViewModel.computeStats(state.allRecords) }

    SubPageGlassScroll(
        title = "血压心率",
        onBack = { navController.popBackStack() },
        listState = listState,
        actions = {
            EaseToolbarButton(
                icon = EaseIcons.Share,
                description = "复诊导出",
                onClick = { exportSheetOpen = true }
            )
            EaseToolbarButton(
                icon = EaseIcons.Add,
                description = "记录血压",
                onClick = { editing = null; editorOpen = true },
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
                item(key = "bp-seg") {
                    BpSegmentBar(state.tab, accent = accent, onSelect = vm::selectTab)
                }

                when (state.tab) {
                    BloodPressureTab.DAY -> {
                        item(key = "bp-day-nav") {
                            val d = runCatching { LocalDate.parse(state.selectedDate) }.getOrElse { LocalDate.now() }
                            DateNavBar(
                                prevText = "前一天",
                                centerText = "${d.monthValue}月%02d日".format(d.dayOfMonth),
                                nextText = "后一天",
                                canNext = state.selectedDate < DateUtils.today(),
                                onPrev = { vm.shiftDate(-1) },
                                onNext = { vm.shiftDate(1) }
                            )
                        }
                        item(key = "bp-day-chart") {
                            BpChartAndKpiCard(
                                stats = state.dayStats,
                                records = state.dayRecords,
                                cardBg = cardBg,
                                softTileBg = softTileBg,
                                accent = accent
                            )
                        }
                        item(key = "bp-ref") {
                            BpReferenceAndTipCard(
                                cardBg = cardBg,
                                softTileBg = softTileBg,
                                onOpenChat = { navController.navigate(Routes.CHAT) }
                            )
                        }
                        if (state.dayRecords.isNotEmpty()) {
                            item(key = "bp-day-hdr") {
                                Text(
                                    "当日记录 · ${state.dayRecords.size} 次",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 2.dp, start = 4.dp)
                                )
                            }
                            items(state.dayRecords, key = { "day-${it.id}" }) { r ->
                                BpRecordRow(r, cardBg = cardBg, onClick = { editing = r; editorOpen = true })
                            }
                        }
                    }

                    BloodPressureTab.MONTH -> {
                        val ym = runCatching { YearMonth.parse(state.selectedMonth) }.getOrElse { YearMonth.now() }
                        item(key = "bp-month-nav") {
                            DateNavBar(
                                prevText = "上个月",
                                centerText = "${ym.year}年${ym.monthValue}月",
                                nextText = "下个月",
                                canNext = ym < YearMonth.now(),
                                onPrev = { vm.shiftMonth(-1) },
                                onNext = { vm.shiftMonth(1) }
                            )
                        }
                        item(key = "bp-month-chart") {
                            BpChartAndKpiCard(
                                stats = state.monthStats,
                                records = state.monthRecords,
                                cardBg = cardBg,
                                softTileBg = softTileBg,
                                accent = accent
                            )
                        }
                        if (state.monthRecords.isEmpty()) {
                            item(key = "bp-month-empty") {
                                BpEmptyCard("本月还没有血压记录，持续记录晨起与睡前血压即可查看月度曲线。", cardBg)
                            }
                        } else {
                            items(state.monthRecords, key = { "month-${it.id}" }) { r ->
                                BpRecordRow(r, cardBg = cardBg, showDate = true, onClick = { editing = r; editorOpen = true })
                            }
                        }
                    }

                    BloodPressureTab.ALL -> {
                        item(key = "bp-all-chart") {
                            BpChartAndKpiCard(
                                stats = allStats,
                                records = state.allRecords,
                                cardBg = cardBg,
                                softTileBg = softTileBg,
                                accent = accent
                            )
                        }
                        if (state.allRecords.isEmpty()) {
                            item(key = "bp-all-empty") {
                                BpEmptyCard("还没有血压记录。点右上角「+」记录血压，或直接跟小易报出高压/低压与心率即可入账。", cardBg)
                            }
                        } else {
                            items(state.allRecords, key = { "all-${it.id}" }) { r ->
                                BpRecordRow(r, cardBg = cardBg, showDate = true, onClick = { editing = r; editorOpen = true })
                            }
                        }
                    }
                }
            }
        }
    }

    if (editorOpen) {
        BpEditorSheet(
            initial = editing,
            defaultDate = state.selectedDate,
            accent = accent,
            onDismiss = { editorOpen = false },
            onSave = { id, date, time, sys, dia, hr, period, arm, note ->
                vm.save(id, date, time, sys, dia, hr, period, arm, note)
                editorOpen = false
            },
            onDelete = { r ->
                vm.delete(r)
                editorOpen = false
            }
        )
    }

    if (exportSheetOpen) {
        AppBottomSheet(onDismiss = { exportSheetOpen = false }) {
            SheetHeader("导出复诊血压记录") { exportSheetOpen = false }
            val exportList = if (state.tab == BloodPressureTab.MONTH) state.monthRecords else state.allRecords
            val suffix = if (state.tab == BloodPressureTab.MONTH) state.selectedMonth else DateUtils.today()
            Column(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                Text(
                    "白底黑字干净排版，适合直接发给医生或打印留档（当前范围共 ${exportList.size} 条）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                SheetRowGroup {
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            exportSheetOpen = false
                            scope.launch {
                                val file = withContext(Dispatchers.IO) {
                                    MedicalReportExporter.exportBloodPressurePdf(context, suffix, exportList)
                                }
                                MedicalReportExporter.shareFile(context, file, "application/pdf", "分享血压复诊 PDF")
                            }
                        }.padding(horizontal = 16.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(EaseIcons.BarChart, null, tint = accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("导出复诊 PDF", fontWeight = FontWeight.Medium)
                            Text("A4 矢量排版 · 含均值、分级与备注", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    SheetRowDivider()
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            exportSheetOpen = false
                            scope.launch {
                                val file = withContext(Dispatchers.IO) {
                                    MedicalReportExporter.exportBloodPressureCsv(context, suffix, exportList)
                                }
                                MedicalReportExporter.shareFile(context, file, "text/csv", "分享血压 CSV 表格")
                            }
                        }.padding(horizontal = 16.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(EaseIcons.EditNote, null, tint = BpDiastolic, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("导出 CSV 表格", fontWeight = FontWeight.Medium)
                            Text("UTF-8 编码 · Excel / WPS 直接打开", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun BpSegmentBar(selected: BloodPressureTab, accent: Color, onSelect: (BloodPressureTab) -> Unit) {
    val trackBg = if (LocalDarkTheme.current) MaterialTheme.colorScheme.surfaceContainerHigh else Color(0xFFECEEF3)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(trackBg)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        BloodPressureTab.entries.forEach { tab ->
            val active = tab == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (active) accent else Color.Transparent)
                    .clickable { onSelect(tab) }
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

@Composable
private fun DateNavBar(
    prevText: String,
    centerText: String,
    nextText: String,
    canNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    val activeInk = MaterialTheme.colorScheme.onSurfaceVariant
    val disabledInk = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier
                .clip(CircleShape)
                .clickable(onClick = onPrev)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("‹  $prevText", fontSize = 13.sp, color = activeInk)
        }
        Text(centerText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        Row(
            Modifier
                .clip(CircleShape)
                .clickable(enabled = canNext, onClick = onNext)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("$nextText  ›", fontSize = 13.sp, color = if (canNext) activeInk else disabledInk)
        }
    }
}

@Composable
private fun BpChartAndKpiCard(
    stats: BloodPressureStats,
    records: List<BloodPressureRecordEntity>,
    cardBg: Color,
    softTileBg: Color,
    accent: Color
) {
    val chartPoints = remember(records) {
        records.sortedWith(compareBy<BloodPressureRecordEntity> { it.date }.thenBy { it.timeHhmm }).takeLast(14)
    }
    val cardShape = RoundedCornerShape(22.dp)
    val cardBorder = LocalEaseTokens.current.cardBorder
    Column(
        Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(cardBg)
            .border(0.75.dp, cardBorder, cardShape)
            .padding(16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("mmHg", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            if (stats.avgSystolic != null && stats.avgDiastolic != null) {
                val lv = BloodPressureLevel.classify(stats.avgSystolic, stats.avgDiastolic)
                val c = levelColor(lv)
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(c.copy(alpha = 0.12f))
                        .padding(horizontal = 9.dp, vertical = 2.dp)
                ) {
                    Text(lv.label, fontSize = 11.sp, color = c, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Text("理想区间 90-120 / 60-80", style = MaterialTheme.typography.labelSmall, color = BpNormal)
            }
        }

        Spacer(Modifier.height(8.dp))

        Box(Modifier.fillMaxWidth().height(156.dp), contentAlignment = Alignment.Center) {
            BpGridChart(points = chartPoints, accent = accent)
            if (chartPoints.isEmpty()) {
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(softTileBg.copy(alpha = 0.92f))
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        "记录后自动绘制高压 / 低压曲线",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (chartPoints.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot(accent, "收缩压 (高压)")
                LegendDot(BpDiastolic, "舒张压 (低压)")
                LegendDot(BpNormal.copy(alpha = 0.4f), "正常范围")
            }
        }

        Spacer(Modifier.height(14.dp))

        // 4 格指标概览条（与血糖日视图 4 格统计条统一语言）
        val normalPct = if (stats.count > 0) "${stats.normalCount * 100 / stats.count}%" else "--"
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(softTileBg)
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            KpiCell("平均高压", stats.avgSystolic?.toString() ?: "--", Modifier.weight(1f))
            KpiCell("平均低压", stats.avgDiastolic?.toString() ?: "--", Modifier.weight(1f))
            KpiCell("平均心率", stats.avgHeartRate?.toString() ?: "--", Modifier.weight(1f))
            KpiCell("正常占比", normalPct, Modifier.weight(1f))
        }
    }
}

@Composable
private fun KpiCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun BpGridChart(points: List<BloodPressureRecordEntity>, accent: Color) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val labelArgb = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f).toArgb()
    Canvas(Modifier.fillMaxSize()) {
        val leftPad = 30.dp.toPx()
        val topPad = 8.dp.toPx()
        val bottomPad = 12.dp.toPx()
        val plotW = (size.width - leftPad - 8.dp.toPx()).coerceAtLeast(1f)
        val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

        val minY = 50f
        val maxY = 180f
        fun yFor(v: Int): Float = topPad + plotH * (1f - ((v.coerceIn(50, 180) - minY) / (maxY - minY)))

        // 绿色正常区间带 60..120
        drawRect(
            color = BpNormal.copy(alpha = 0.09f),
            topLeft = Offset(leftPad, yFor(120)),
            size = Size(plotW, (yFor(60) - yFor(120)).coerceAtLeast(1f))
        )

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = labelArgb
            textSize = 10.sp.toPx()
            textAlign = Paint.Align.RIGHT
        }
        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
        listOf(60, 80, 120, 140, 180).forEach { ref ->
            val ry = yFor(ref)
            drawLine(gridColor, Offset(leftPad, ry), Offset(leftPad + plotW, ry), strokeWidth = 1f, pathEffect = dash)
            drawContext.canvas.nativeCanvas.drawText(ref.toString(), leftPad - 6.dp.toPx(), ry + 3.5.dp.toPx(), textPaint)
        }

        if (points.isNotEmpty()) {
            val stepX = if (points.size > 1) plotW / (points.size - 1) else 0f
            val sysPath = Path()
            val diaPath = Path()
            points.forEachIndexed { idx, r ->
                val x = if (points.size == 1) leftPad + plotW / 2f else leftPad + idx * stepX
                val sy = yFor(r.systolic)
                val dy = yFor(r.diastolic)
                if (idx == 0) {
                    sysPath.moveTo(x, sy)
                    diaPath.moveTo(x, dy)
                } else {
                    sysPath.lineTo(x, sy)
                    diaPath.lineTo(x, dy)
                }
            }
            if (points.size >= 2) {
                drawPath(sysPath, accent, style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round))
                drawPath(diaPath, BpDiastolic, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
            }
            points.forEachIndexed { idx, r ->
                val x = if (points.size == 1) leftPad + plotW / 2f else leftPad + idx * stepX
                drawCircle(Color.White, radius = 5.dp.toPx(), center = Offset(x, yFor(r.systolic)))
                drawCircle(accent, radius = 3.5.dp.toPx(), center = Offset(x, yFor(r.systolic)))
                drawCircle(Color.White, radius = 4.5.dp.toPx(), center = Offset(x, yFor(r.diastolic)))
                drawCircle(BpDiastolic, radius = 3.dp.toPx(), center = Offset(x, yFor(r.diastolic)))
            }
        }
    }
}

@Composable
private fun BpReferenceAndTipCard(
    cardBg: Color,
    softTileBg: Color,
    onOpenChat: () -> Unit
) {
    val cardShape = RoundedCornerShape(20.dp)
    val cardBorder = LocalEaseTokens.current.cardBorder
    Column(
        Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(cardBg)
            .border(0.75.dp, cardBorder, cardShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("参考分级", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RefPill(BpNormal, "正常", "<120/80", softTileBg, Modifier.weight(1f))
            RefPill(BpElevated, "正常高值", "120-139", softTileBg, Modifier.weight(1f))
            RefPill(BpHigh, "偏高", "≥140/90", softTileBg, Modifier.weight(1f))
            RefPill(BpLow, "偏低", "<90/60", softTileBg, Modifier.weight(1f))
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(softTileBg)
                .clickable(onClick = onOpenChat)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(EaseIcons.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "也可直接告诉小易「刚测血压 118/76 心率 68」自动记录",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
        }
    }
}

@Composable
private fun RefPill(color: Color, label: String, range: String, bg: Color, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(4.dp))
            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(2.dp))
        Text(range, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun BpRecordRow(
    record: BloodPressureRecordEntity,
    cardBg: Color,
    showDate: Boolean = false,
    onClick: () -> Unit
) {
    val level = BloodPressureLevel.classify(record.systolic, record.diastolic)
    val c = levelColor(level)
    val rowShape = RoundedCornerShape(18.dp)
    val cardBorder = LocalEaseTokens.current.cardBorder
    Row(
        Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(cardBg)
            .border(0.75.dp, cardBorder, rowShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(c))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${record.systolic} / ${record.diastolic}", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(4.dp))
                Text("mmHg", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 2.dp))
                record.heartRate?.let { hr ->
                    Spacer(Modifier.width(12.dp))
                    Text("心率 $hr", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 1.dp))
                }
            }
            Spacer(Modifier.height(3.dp))
            val prefix = if (showDate) "${record.date} " else ""
            val armText = if (record.arm == "right") "右臂" else "左臂"
            val meta = "$prefix${record.timeHhmm} · ${BloodPressurePeriod.of(record.periodCode).label} · $armText" +
                (if (record.note.isNotBlank()) " · ${record.note}" else "")
            Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(
            Modifier
                .clip(CircleShape)
                .background(c.copy(alpha = 0.12f))
                .padding(horizontal = 9.dp, vertical = 3.dp)
        ) {
            Text(level.shortLabel, fontSize = 11.sp, color = c, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun BpEmptyCard(text: String, cardBg: Color) {
    val cardShape = RoundedCornerShape(18.dp)
    val cardBorder = LocalEaseTokens.current.cardBorder
    Box(
        Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(cardBg)
            .border(0.75.dp, cardBorder, cardShape)
            .padding(16.dp)
    ) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun BpEditorSheet(
    initial: BloodPressureRecordEntity?,
    defaultDate: String,
    accent: Color,
    onDismiss: () -> Unit,
    onSave: (Long, String, String, Int, Int, Int?, String, String, String) -> Unit,
    onDelete: (BloodPressureRecordEntity) -> Unit
) {
    val context = LocalContext.current
    var sysText by remember(initial) { mutableStateOf(initial?.systolic?.toString() ?: "") }
    var diaText by remember(initial) { mutableStateOf(initial?.diastolic?.toString() ?: "") }
    var hrText by remember(initial) { mutableStateOf(initial?.heartRate?.toString() ?: "") }
    var timeText by remember(initial) { mutableStateOf(initial?.timeHhmm ?: DateUtils.currentTime()) }
    var period by remember(initial) {
        mutableStateOf(
            initial?.periodCode ?: BloodPressurePeriod.suggestForHour(DateUtils.hourOf(DateUtils.nowMillis())).code
        )
    }
    var arm by remember(initial) { mutableStateOf(initial?.arm ?: "left") }
    var note by remember(initial) { mutableStateOf(initial?.note ?: "") }
    val date = initial?.date ?: defaultDate

    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        SheetHeader(if (initial != null) "编辑血压记录" else "记录血压心率", onDismiss)
        Column(Modifier.padding(horizontal = 20.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTextField(
                    value = sysText,
                    onValueChange = { sysText = it.filter(Char::isDigit).take(3) },
                    placeholder = "收缩压 (高压)",
                    suffix = "mmHg",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                AppTextField(
                    value = diaText,
                    onValueChange = { diaText = it.filter(Char::isDigit).take(3) },
                    placeholder = "舒张压 (低压)",
                    suffix = "mmHg",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTextField(
                    value = hrText,
                    onValueChange = { hrText = it.filter(Char::isDigit).take(3) },
                    placeholder = "心率 (选填)",
                    suffix = "次/分",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                AppTextField(
                    value = timeText,
                    onValueChange = { timeText = it.filter { ch -> ch.isDigit() || ch == ':' }.take(5) },
                    placeholder = "时间 HH:mm",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text("测量时段", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BloodPressurePeriod.entries.forEach { p ->
                    val active = p.code == period
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(if (active) accent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                            .clickable { period = p.code }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(p.label, fontSize = 13.sp, color = if (active) Color.White else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("测量部位", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(4.dp))
                listOf("left" to "左臂", "right" to "右臂").forEach { (code, label) ->
                    val active = arm == code
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(if (active) BpDiastolic else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                            .clickable { arm = code }
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(label, fontSize = 13.sp, color = if (active) Color.White else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            AppTextField(
                value = note,
                onValueChange = { note = it.take(80) },
                placeholder = "备注（如静坐 5 分钟、服药后等）",
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (initial != null) {
                    TextButton(onClick = { onDelete(initial) }) {
                        Text("删除", color = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(Modifier.weight(1f))
                EasePrimaryButton(
                    onClick = {
                        val s = sysText.toIntOrNull()
                        val d = diaText.toIntOrNull()
                        if (s == null || d == null || s !in 50..260 || d !in 30..160 || s <= d) {
                            Toast.makeText(context, "请填写有效血压（高压应大于低压）", Toast.LENGTH_SHORT).show()
                            return@EasePrimaryButton
                        }
                        onSave(initial?.id ?: 0L, date, timeText, s, d, hrText.toIntOrNull(), period, arm, note)
                    }
                ) {
                    Text("保存")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
