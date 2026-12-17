package com.healthdiary.app.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.healthdiary.app.data.entity.BloodPressureLevel
import com.healthdiary.app.data.entity.BloodPressurePeriod
import com.healthdiary.app.data.entity.BloodPressureRecordEntity
import com.healthdiary.app.data.entity.BloodSugarRecordEntity
import com.healthdiary.app.data.entity.BloodSugarSlot
import com.healthdiary.app.data.entity.BloodSugarStatus
import com.healthdiary.app.data.entity.BloodSugarTargets
import com.healthdiary.app.data.entity.PeriodRecordEntity
import java.io.File
import java.io.FileOutputStream
import java.time.YearMonth
import java.util.Locale

/**
 * 复诊 / 医疗归档向干净导出：
 * - 白底黑字、高可读矢量 A4 PDF（通过 Android 原生 [PdfDocument] 绘制）
 * - UTF-8 with BOM CSV（Excel / WPS 直接打开不乱码）
 * - 自动通过 `FileProvider`（`medical_exports/`）拉起系统分享/保存。
 */
object MedicalReportExporter {

    private const val A4_W = 595
    private const val A4_H = 842
    private const val MARGIN = 32f

    private fun exportDir(context: Context): File =
        File(context.cacheDir, "medical_exports").apply { mkdirs() }

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    // =========================================================================
    // 1. 血糖月度复诊报告（9 列临床网格 PDF + CSV）
    // =========================================================================

    fun exportBloodSugarPdf(
        context: Context,
        monthYm: String,
        records: List<BloodSugarRecordEntity>,
        targets: BloodSugarTargets
    ): File {
        val file = File(exportDir(context), "Ease_血糖月报_${monthYm}.pdf")
        val ym = runCatching { YearMonth.parse(monthYm) }.getOrElse { YearMonth.now() }
        val byDateSlot = records.groupBy { it.date to it.slotCode }

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(A4_W, A4_H, 1).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 24, 27); textSize = 16f; typeface = Typeface.DEFAULT_BOLD
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139); textSize = 9.5f
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59); textSize = 8.5f; textAlign = Paint.Align.CENTER
        }
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85); textSize = 8.5f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240); strokeWidth = 0.8f
        }
        val fillHeader = Paint().apply { color = Color.rgb(248, 250, 252) }
        val fillStripe = Paint().apply { color = Color.rgb(250, 251, 253) }

        var y = MARGIN + 12f
        c.drawText("血糖监测月度记录表 · ${ym.year}年${ym.monthValue}月", MARGIN, y, titlePaint)
        y += 15f

        val total = records.size
        val inRange = records.count { targets.evaluate(it.valueMmol, BloodSugarSlot.of(it.slotCode)) == BloodSugarStatus.NORMAL }
        val avg = if (total > 0) records.map { it.valueMmol }.average() else 0.0
        val maxVal = records.maxOfOrNull { it.valueMmol }
        val minVal = records.minOfOrNull { it.valueMmol }
        val summaryLine = if (total > 0) {
            String.format(
                Locale.CHINA,
                "共 %d 次 · 达标率 %d%% · 均值 %.1f · 最高 %.1f · 最低 %.1f mmol/L",
                total, (inRange * 100 / total), avg, maxVal ?: 0f, minVal ?: 0f
            )
        } else {
            "本月暂无血糖记录"
        }
        c.drawText(summaryLine, MARGIN, y, subPaint)
        y += 13f
        c.drawText(
            String.format(
                Locale.CHINA,
                "参考目标：空腹/餐前 %.1f~%.1f · 餐后2h/随机 %.1f~%.1f · 凌晨/睡前 %.1f~%.1f mmol/L（红=偏高 / 蓝=偏低）",
                targets.fastingMin, targets.fastingMax,
                targets.postMealMin, targets.postMealMax,
                targets.nightMin, targets.nightMax
            ),
            MARGIN, y, subPaint
        )
        y += 14f

        val slots = BloodSugarSlot.entries
        val tableW = A4_W - MARGIN * 2
        val dateColW = 42f
        val slotColW = (tableW - dateColW) / slots.size
        val headerH = 22f
        val rowH = 21.5f

        // Header
        c.drawRect(MARGIN, y, MARGIN + tableW, y + headerH, fillHeader)
        c.drawLine(MARGIN, y, MARGIN + tableW, y, linePaint)
        c.drawLine(MARGIN, y + headerH, MARGIN + tableW, y + headerH, linePaint)
        c.drawText("日期", MARGIN + dateColW / 2f, y + 14f, headerPaint)
        slots.forEachIndexed { idx, slot ->
            val x = MARGIN + dateColW + idx * slotColW
            c.drawText(slot.label.replace("早餐", "早").replace("午餐", "午").replace("晚餐", "晚"), x + slotColW / 2f, y + 14f, headerPaint)
        }
        y += headerH

        for (day in 1..ym.lengthOfMonth()) {
            val dateStr = String.format(Locale.CHINA, "%04d-%02d-%02d", ym.year, ym.monthValue, day)
            if (day % 2 == 0) {
                c.drawRect(MARGIN, y, MARGIN + tableW, y + rowH, fillStripe)
            }
            c.drawLine(MARGIN, y + rowH, MARGIN + tableW, y + rowH, linePaint)
            cellPaint.color = Color.rgb(71, 85, 105)
            c.drawText("${ym.monthValue}/$day", MARGIN + dateColW / 2f, y + 14f, cellPaint)
            slots.forEachIndexed { idx, slot ->
                val item = byDateSlot[dateStr to slot.code]?.lastOrNull()
                if (item != null) {
                    val status = targets.evaluate(item.valueMmol, slot)
                    cellPaint.color = when (status) {
                        BloodSugarStatus.HIGH -> Color.rgb(220, 38, 38)
                        BloodSugarStatus.LOW -> Color.rgb(37, 99, 235)
                        BloodSugarStatus.NORMAL -> Color.rgb(22, 163, 74)
                    }
                    val x = MARGIN + dateColW + idx * slotColW
                    c.drawText(String.format(Locale.CHINA, "%.1f", item.valueMmol), x + slotColW / 2f, y + 14f, cellPaint)
                }
            }
            y += rowH
        }

        // Vertical lines
        val tableTop = MARGIN + 54f
        c.drawLine(MARGIN, tableTop, MARGIN, y, linePaint)
        c.drawLine(MARGIN + dateColW, tableTop, MARGIN + dateColW, y, linePaint)
        for (i in 1..slots.size) {
            val x = MARGIN + dateColW + i * slotColW
            c.drawLine(x, tableTop, x, y, linePaint)
        }

        c.drawText("由 Ease 健康日记生成 · 仅供个人健康记录与医生复诊参考", MARGIN, A4_H - 18f, subPaint)
        doc.finishPage(page)
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun exportBloodSugarCsv(
        context: Context,
        label: String,
        records: List<BloodSugarRecordEntity>,
        targets: BloodSugarTargets
    ): File {
        val file = File(exportDir(context), "Ease_血糖记录_${label}.csv")
        val sb = StringBuilder("\uFEFF")
        sb.appendLine("日期,时间,时段,血糖(mmol/L),状态,备注")
        records.sortedWith(compareBy<BloodSugarRecordEntity> { it.date }.thenBy { it.timeHhmm }).forEach { r ->
            val slot = BloodSugarSlot.of(r.slotCode)
            val status = when (targets.evaluate(r.valueMmol, slot)) {
                BloodSugarStatus.HIGH -> "偏高"
                BloodSugarStatus.LOW -> "偏低"
                BloodSugarStatus.NORMAL -> "达标"
            }
            sb.appendLine(
                listOf(
                    r.date, r.timeHhmm, slot.label,
                    String.format(Locale.CHINA, "%.1f", r.valueMmol),
                    status, csvEscape(r.note)
                ).joinToString(",")
            )
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    // =========================================================================
    // 2. 血压与静息心率复诊报告（PDF + CSV）
    // =========================================================================

    fun exportBloodPressurePdf(
        context: Context,
        titleSuffix: String,
        records: List<BloodPressureRecordEntity>
    ): File {
        val file = File(exportDir(context), "Ease_血压记录_${titleSuffix}.pdf")
        val sorted = records.sortedWith(compareByDescending<BloodPressureRecordEntity> { it.date }.thenByDescending { it.timeHhmm })

        val doc = PdfDocument()
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 24, 27); textSize = 16f; typeface = Typeface.DEFAULT_BOLD
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139); textSize = 9.5f
        }
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85); textSize = 9f; typeface = Typeface.DEFAULT_BOLD
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59); textSize = 9f
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240); strokeWidth = 0.8f
        }
        val fillHeader = Paint().apply { color = Color.rgb(248, 250, 252) }

        val rowsPerPage = 28
        val pages = if (sorted.isEmpty()) listOf(emptyList()) else sorted.chunked(rowsPerPage)
        val avgSys = if (sorted.isNotEmpty()) sorted.map { it.systolic }.average() else 0.0
        val avgDia = if (sorted.isNotEmpty()) sorted.map { it.diastolic }.average() else 0.0
        val hrs = sorted.mapNotNull { it.heartRate }
        val avgHr = if (hrs.isNotEmpty()) hrs.average() else 0.0

        pages.forEachIndexed { pIdx, chunk ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(A4_W, A4_H, pIdx + 1).create())
            val c = page.canvas
            c.drawColor(Color.WHITE)

            var y = MARGIN + 12f
            c.drawText("血压与静息心率复诊记录 · $titleSuffix", MARGIN, y, titlePaint)
            y += 16f
            val summary = if (sorted.isNotEmpty()) {
                val hrPart = if (hrs.isNotEmpty()) String.format(Locale.CHINA, " · 平均心率 %.0f 次/分", avgHr) else ""
                String.format(Locale.CHINA, "共 %d 次 · 平均血压 %.0f/%.0f mmHg%s", sorted.size, avgSys, avgDia, hrPart)
            } else "暂无血压记录"
            c.drawText(summary, MARGIN, y, subPaint)
            y += 18f

            val tableW = A4_W - MARGIN * 2
            c.drawRect(MARGIN, y, MARGIN + tableW, y + 22f, fillHeader)
            c.drawLine(MARGIN, y, MARGIN + tableW, y, linePaint)
            c.drawLine(MARGIN, y + 22f, MARGIN + tableW, y + 22f, linePaint)

            val cols = floatArrayOf(MARGIN + 6f, MARGIN + 88f, MARGIN + 145f, MARGIN + 228f, MARGIN + 292f, MARGIN + 356f, MARGIN + 416f)
            val headers = listOf("日期", "时间", "血压(mmHg)", "心率", "分级", "时段/部位", "备注")
            headers.forEachIndexed { i, h -> c.drawText(h, cols[i], y + 14f, headerPaint) }
            y += 22f

            chunk.forEach { r ->
                val level = BloodPressureLevel.classify(r.systolic, r.diastolic)
                c.drawLine(MARGIN, y + 23f, MARGIN + tableW, y + 23f, linePaint)
                cellPaint.color = Color.rgb(30, 41, 59)
                c.drawText(r.date, cols[0], y + 15f, cellPaint)
                c.drawText(r.timeHhmm, cols[1], y + 15f, cellPaint)
                c.drawText("${r.systolic} / ${r.diastolic}", cols[2], y + 15f, cellPaint)
                c.drawText(r.heartRate?.let { "$it" } ?: "--", cols[3], y + 15f, cellPaint)
                cellPaint.color = when (level) {
                    BloodPressureLevel.NORMAL -> Color.rgb(22, 163, 74)
                    BloodPressureLevel.LOW -> Color.rgb(37, 99, 235)
                    BloodPressureLevel.ELEVATED -> Color.rgb(217, 119, 6)
                    BloodPressureLevel.STAGE1, BloodPressureLevel.STAGE2 -> Color.rgb(220, 38, 38)
                }
                c.drawText(level.label, cols[4], y + 15f, cellPaint)
                cellPaint.color = Color.rgb(71, 85, 105)
                val armLabel = if (r.arm == "right") "右臂" else "左臂"
                c.drawText("${BloodPressurePeriod.of(r.periodCode).label}·$armLabel", cols[5], y + 15f, cellPaint)
                c.drawText(r.note.take(18), cols[6], y + 15f, cellPaint)
                y += 23f
            }

            c.drawText(
                "第 ${pIdx + 1}/${pages.size} 页 · 由 Ease 健康日记生成 · 仅供个人健康记录与医生复诊参考",
                MARGIN, A4_H - 18f, subPaint
            )
            doc.finishPage(page)
        }

        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun exportBloodPressureCsv(
        context: Context,
        titleSuffix: String,
        records: List<BloodPressureRecordEntity>
    ): File {
        val file = File(exportDir(context), "Ease_血压记录_${titleSuffix}.csv")
        val sb = StringBuilder("\uFEFF")
        sb.appendLine("日期,时间,收缩压(mmHg),舒张压(mmHg),心率(次/分),分级,时段,部位,备注")
        records.sortedWith(compareBy<BloodPressureRecordEntity> { it.date }.thenBy { it.timeHhmm }).forEach { r ->
            val level = BloodPressureLevel.classify(r.systolic, r.diastolic).label
            sb.appendLine(
                listOf(
                    r.date, r.timeHhmm, r.systolic.toString(), r.diastolic.toString(),
                    r.heartRate?.toString().orEmpty(), level,
                    BloodPressurePeriod.of(r.periodCode).label,
                    if (r.arm == "right") "右臂" else "左臂",
                    csvEscape(r.note)
                ).joinToString(",")
            )
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    // =========================================================================
    // 3. 生理期复诊报告（PDF + CSV）
    // =========================================================================

    fun exportPeriodPdf(
        context: Context,
        records: List<PeriodRecordEntity>,
        symptomsByRecordId: Map<Long, List<String>> = emptyMap()
    ): File {
        val file = File(exportDir(context), "Ease_生理期记录_${DateUtils.today()}.pdf")
        val sorted = records.sortedByDescending { it.date }
        val doc = PdfDocument()
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 24, 27); textSize = 16f; typeface = Typeface.DEFAULT_BOLD
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139); textSize = 9.5f
        }
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85); textSize = 9f; typeface = Typeface.DEFAULT_BOLD
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59); textSize = 9f
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240); strokeWidth = 0.8f
        }
        val fillHeader = Paint().apply { color = Color.rgb(248, 250, 252) }

        val pages = if (sorted.isEmpty()) listOf(emptyList()) else sorted.chunked(28)
        pages.forEachIndexed { pIdx, chunk ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(A4_W, A4_H, pIdx + 1).create())
            val c = page.canvas
            c.drawColor(Color.WHITE)

            var y = MARGIN + 12f
            c.drawText("生理期记录汇总（复诊参考）", MARGIN, y, titlePaint)
            y += 16f
            c.drawText("导出日期：${DateUtils.today()} · 共 ${sorted.size} 天记录", MARGIN, y, subPaint)
            y += 18f

            val tableW = A4_W - MARGIN * 2
            c.drawRect(MARGIN, y, MARGIN + tableW, y + 22f, fillHeader)
            c.drawLine(MARGIN, y, MARGIN + tableW, y, linePaint)
            c.drawLine(MARGIN, y + 22f, MARGIN + tableW, y + 22f, linePaint)
            val cols = floatArrayOf(MARGIN + 6f, MARGIN + 92f, MARGIN + 150f, MARGIN + 210f, MARGIN + 355f)
            listOf("日期", "经量", "痛经程度", "记录症状", "备注").forEachIndexed { i, h ->
                c.drawText(h, cols[i], y + 14f, headerPaint)
            }
            y += 22f

            chunk.forEach { r ->
                c.drawLine(MARGIN, y + 23f, MARGIN + tableW, y + 23f, linePaint)
                c.drawText(r.date, cols[0], y + 15f, cellPaint)
                c.drawText(flowLabel(r.flowCode), cols[1], y + 15f, cellPaint)
                c.drawText(painLabel(r.crampCode), cols[2], y + 15f, cellPaint)
                val sym = symptomsByRecordId[r.id].orEmpty().joinToString("、").ifBlank { "--" }
                c.drawText(sym.take(18), cols[3], y + 15f, cellPaint)
                c.drawText(r.note.orEmpty().take(22), cols[4], y + 15f, cellPaint)
                y += 23f
            }

            c.drawText("第 ${pIdx + 1}/${pages.size} 页 · 由 Ease 健康日记生成", MARGIN, A4_H - 18f, subPaint)
            doc.finishPage(page)
        }
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun exportPeriodCsv(
        context: Context,
        records: List<PeriodRecordEntity>,
        symptomsByRecordId: Map<Long, List<String>> = emptyMap()
    ): File {
        val file = File(exportDir(context), "Ease_生理期记录_${DateUtils.today()}.csv")
        val sb = StringBuilder("\uFEFF")
        sb.appendLine("日期,经量,痛经程度,症状,备注")
        records.sortedBy { it.date }.forEach { r ->
            sb.appendLine(
                listOf(
                    r.date,
                    flowLabel(r.flowCode),
                    painLabel(r.crampCode),
                    csvEscape(symptomsByRecordId[r.id].orEmpty().joinToString("、")),
                    csvEscape(r.note.orEmpty())
                ).joinToString(",")
            )
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    private fun flowLabel(flowCode: String): String = when (flowCode) {
        "light" -> "偏少"
        "medium" -> "正常"
        "heavy" -> "偏多"
        else -> "--"
    }

    private fun painLabel(crampCode: String): String = when (crampCode) {
        "mild" -> "轻微"
        "moderate" -> "中度"
        "severe" -> "较重"
        "none", "" -> "无"
        else -> crampCode
    }

    private fun csvEscape(raw: String): String {
        val clean = raw.replace("\r", " ").replace("\n", " ")
        return if (clean.contains(',') || clean.contains('"')) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else clean
    }
}
