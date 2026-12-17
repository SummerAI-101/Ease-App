package com.healthdiary.app.ui.medicalexam

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.ai.OpenAiVisionClient
import com.healthdiary.app.data.entity.ExamIndicatorFlag
import com.healthdiary.app.data.entity.MedicalExamCategory
import com.healthdiary.app.data.entity.MedicalExamCodec
import com.healthdiary.app.data.entity.MedicalExamItem
import com.healthdiary.app.data.entity.MedicalExamRecordEntity
import com.healthdiary.app.util.AiJson
import com.healthdiary.app.util.DateUtils
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

enum class ExamArchiveTab(val label: String) {
    RECORDS("报告档案"),
    COMPARE("历年对比")
}

data class IndicatorTrendPoint(
    val date: String,
    val examTitle: String,
    val value: String,
    val unit: String,
    val flag: ExamIndicatorFlag,
    val numericValue: Double?
)

data class IndicatorTrendGroup(
    val name: String,
    val unit: String,
    val refRange: String,
    val points: List<IndicatorTrendPoint>,
    val latestAbnormal: Boolean
)

data class ExamScanDraft(
    val title: String = "",
    val date: String = DateUtils.today(),
    val hospital: String = "",
    val category: String = MedicalExamCategory.GENERAL.code,
    val imagePath: String = "",
    val summary: String = "",
    val items: List<MedicalExamItem> = emptyList(),
    val note: String = ""
)

data class MedicalExamUiState(
    val tab: ExamArchiveTab = ExamArchiveTab.RECORDS,
    val records: List<MedicalExamRecordEntity> = emptyList(),
    val trendGroups: List<IndicatorTrendGroup> = emptyList(),
    val scanning: Boolean = false,
    val scanningPhotoFile: String? = null,
    val scanError: String? = null
)

class MedicalExamViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val repo = container.repository
    private val _tab = MutableStateFlow(ExamArchiveTab.RECORDS)
    private val _scanning = MutableStateFlow(false)
    private val _scanningPhotoFile = MutableStateFlow<String?>(null)
    private val _scanError = MutableStateFlow<String?>(null)

    val state: StateFlow<MedicalExamUiState> = combine(
        _tab,
        repo.medicalExamDao.observeAll(),
        _scanning,
        _scanningPhotoFile,
        _scanError
    ) { tab, records, scanning, scanningPhotoFile, scanError ->
        MedicalExamUiState(
            tab = tab,
            records = records,
            trendGroups = buildTrendGroups(records),
            scanning = scanning,
            scanningPhotoFile = scanningPhotoFile,
            scanError = scanError
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MedicalExamUiState())

    fun selectTab(tab: ExamArchiveTab) { _tab.value = tab }

    fun clearScanError() { _scanError.value = null }

    fun saveRecord(
        existingId: Long = 0L,
        draft: ExamScanDraft
    ) {
        if (draft.title.isBlank()) return
        viewModelScope.launch {
            val now = DateUtils.nowMillis()
            val cleanItems = draft.items.filter { it.name.isNotBlank() }
            val entity = MedicalExamRecordEntity(
                id = existingId,
                date = draft.date.ifBlank { DateUtils.today() },
                title = draft.title.trim(),
                hospital = draft.hospital.trim(),
                category = MedicalExamCategory.of(draft.category).code,
                imagePath = draft.imagePath,
                summary = draft.summary.trim(),
                itemsJson = MedicalExamCodec.encode(cleanItems),
                abnormalCount = cleanItems.count { it.isAbnormal },
                note = draft.note.trim(),
                createdAt = now,
                updatedAt = now
            )
            if (existingId > 0L) repo.medicalExamDao.update(entity)
            else repo.medicalExamDao.insert(entity)
        }
    }

    fun deleteRecord(record: MedicalExamRecordEntity) {
        viewModelScope.launch {
            repo.medicalExamDao.delete(record)
            if (record.imagePath.isNotBlank()) {
                withContext(Dispatchers.IO) {
                    runCatching { File(container.appContext.filesDir, "exam_photos/${record.imagePath}").delete() }
                }
            }
        }
    }

    /**
     * 把相册图片压缩存入 `filesDir/exam_photos/`，并用小易视觉模型抽取结构化检验指标。
     * 未配置 AI 时只存图，允许用户手动录入指标。
     */
    fun importAndExtractPhoto(
        context: Context,
        uri: Uri,
        onReady: (ExamScanDraft) -> Unit
    ) {
        viewModelScope.launch {
            _scanning.value = true
            _scanningPhotoFile.value = null
            _scanError.value = null
            try {
                val (fileName, base64) = withContext(Dispatchers.IO) {
                    saveAndEncodeExamImage(context, uri)
                }
                _scanningPhotoFile.value = fileName
                val cfg = container.scanClientConfigOnce()
                if (!cfg.isConfigured) {
                    onReady(ExamScanDraft(title = "化验单 / 体检报告", imagePath = fileName))
                    return@launch
                }
                val vision = OpenAiVisionClient(cfg.apiKey, cfg.baseUrl, cfg.model)
                val prompt = """
                    请识别这张体检报告或化验单照片，提取关键指标，严格只输出一个 JSON 对象（不要 markdown 代码块）：
                    {
                      "title": "报告名称（如血常规、生化全项、年度体检）",
                      "date": "yyyy-MM-dd（图上看不出就留空字符串）",
                      "hospital": "医院或体检机构名（看不出留空）",
                      "category": "general 或 blood 或 imaging 或 specialty",
                      "summary": "2句以内客观总结：重点指出异常项与需要复查的方向，不吓唬人、不替代医生诊断",
                      "items": [
                        {"name":"指标名","value":"测量值","unit":"单位","refRange":"参考范围","flag":"normal 或 high 或 low 或 attention"}
                      ]
                    }
                    要求：只输出图片上清晰可见的指标，最多 25 项；不要编造看不清的数字。
                """.trimIndent()
                val res = vision.completeVision(prompt, base64, maxTokens = 1600)
                val parsed = res.getOrNull()?.let { parseVisionJson(it, fileName) }
                if (parsed != null) {
                    onReady(parsed)
                } else {
                    _scanError.value = "图片已保存，自动提取未完成，你可以手动补充关键指标"
                    onReady(ExamScanDraft(title = "体检 / 化验记录", imagePath = fileName))
                }
            } catch (e: Exception) {
                _scanError.value = "读取图片失败：${e.message ?: "请重试"}"
            } finally {
                _scanning.value = false
                _scanningPhotoFile.value = null
            }
        }
    }

    private fun saveAndEncodeExamImage(context: Context, uri: Uri): Pair<String, String> {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("无法打开所选图片")
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
            ?: error("图片格式不受支持")
        val maxSide = 1280
        val scale = minOf(1f, maxSide.toFloat() / maxOf(decoded.width, decoded.height).coerceAtLeast(1))
        val resized = if (scale < 0.99f) {
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else decoded
        val dir = File(context.filesDir, "exam_photos").apply { mkdirs() }
        val fileName = "exam_${UUID.randomUUID().toString().take(12)}.jpg"
        val outFile = File(dir, fileName)
        val baos = ByteArrayOutputStream()
        resized.compress(Bitmap.CompressFormat.JPEG, 86, baos)
        val jpegBytes = baos.toByteArray()
        FileOutputStream(outFile).use { it.write(jpegBytes) }
        if (resized !== decoded) resized.recycle()
        decoded.recycle()
        return fileName to Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
    }

    companion object {
        fun parseVisionJson(raw: String, imagePath: String): ExamScanDraft? {
            val extracted = AiJson.extractObject(raw) ?: return null
            val obj = runCatching { JSONObject(extracted) }.getOrNull() ?: return null
            val arr = obj.optJSONArray("items")
            val items = if (arr != null) {
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val name = o.optString("name").trim()
                        if (name.isEmpty()) continue
                        add(
                            MedicalExamItem(
                                name = name,
                                value = o.optString("value").trim(),
                                unit = o.optString("unit").trim(),
                                refRange = o.optString("refRange").trim(),
                                flag = ExamIndicatorFlag.of(o.optString("flag"))
                            )
                        )
                    }
                }
            } else emptyList()
            val rawDate = obj.optString("date").trim()
            val validDate = if (Regex("""^\d{4}-\d{2}-\d{2}$""").matches(rawDate)) rawDate else DateUtils.today()
            return ExamScanDraft(
                title = obj.optString("title").trim().ifBlank { "体检 / 化验记录" },
                date = validDate,
                hospital = obj.optString("hospital").trim(),
                category = MedicalExamCategory.of(obj.optString("category")).code,
                imagePath = imagePath,
                summary = obj.optString("summary").trim(),
                items = items
            )
        }

        fun buildTrendGroups(records: List<MedicalExamRecordEntity>): List<IndicatorTrendGroup> {
            val buckets = linkedMapOf<String, MutableList<Pair<MedicalExamRecordEntity, MedicalExamItem>>>()
            records.sortedBy { it.date }.forEach { rec ->
                MedicalExamCodec.decode(rec.itemsJson).forEach { item ->
                    val key = normalizeIndicatorName(item.name)
                    if (key.isNotEmpty()) {
                        buckets.getOrPut(key) { mutableListOf() }.add(rec to item)
                    }
                }
            }
            return buckets.values.map { list ->
                val latest = list.last().second
                IndicatorTrendGroup(
                    name = latest.name,
                    unit = latest.unit,
                    refRange = latest.refRange,
                    points = list.map { (rec, item) ->
                        IndicatorTrendPoint(
                            date = rec.date,
                            examTitle = rec.title,
                            value = item.value,
                            unit = item.unit,
                            flag = item.flag,
                            numericValue = item.numericValue
                        )
                    },
                    latestAbnormal = latest.isAbnormal
                )
            }.sortedWith(
                compareByDescending<IndicatorTrendGroup> { it.points.size >= 2 }
                    .thenByDescending { it.latestAbnormal }
                    .thenByDescending { it.points.size }
            )
        }

        private fun normalizeIndicatorName(name: String): String =
            name.trim().replace(" ", "").replace("（", "(").replace("）", ")").lowercase()
    }
}
