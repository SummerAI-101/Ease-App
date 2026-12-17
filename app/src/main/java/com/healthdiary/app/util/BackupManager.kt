package com.healthdiary.app.util

import com.healthdiary.app.data.dao.stageIntimacyPhotos
import com.healthdiary.app.data.dao.reattachIntimacyPhotos

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.healthdiary.app.data.AppDatabase
import com.healthdiary.app.data.SettingsStore
import com.healthdiary.app.data.entity.AiAnalysisEntity
import com.healthdiary.app.data.entity.ChatMessageEntity
import com.healthdiary.app.data.entity.GymCheckinEntity
import com.healthdiary.app.data.entity.ScanFeedbackEntity
import com.healthdiary.app.data.entity.BodyRecordEntity
import com.healthdiary.app.data.entity.DayCardEntity
import com.healthdiary.app.data.entity.DailyFeedbackEntity
import com.healthdiary.app.data.entity.ExercisePlanDoneEntity
import com.healthdiary.app.data.entity.ExercisePlanEntity
import com.healthdiary.app.data.entity.ExercisePlanItemEntity
import com.healthdiary.app.data.entity.ExerciseRecordEntity
import com.healthdiary.app.data.entity.ExerciseTemplateEntity
import com.healthdiary.app.data.entity.ExpenseEntryEntity
import com.healthdiary.app.data.entity.FavoriteFoodEntity
import com.healthdiary.app.data.entity.FoodBookEntity
import com.healthdiary.app.data.entity.FoodEntity
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.data.entity.HeightRecordEntity
import com.healthdiary.app.data.entity.NoteEntity
import com.healthdiary.app.data.entity.ProfileEntity
import com.healthdiary.app.data.entity.RecipeEntity
import com.healthdiary.app.data.entity.RecipeIngredientEntity
import com.healthdiary.app.data.entity.SleepNapEntity
import com.healthdiary.app.data.entity.SleepRecordEntity
import com.healthdiary.app.data.entity.StickerPlacementEntity
import com.healthdiary.app.data.entity.WaterLogEntity
import com.healthdiary.app.data.sync.SyncModule
import com.healthdiary.app.data.sync.newSyncId
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.flow.first
import com.healthdiary.app.data.entity.ExpenseCategoryEntity
import com.healthdiary.app.data.entity.DrinkShortcutEntity
import com.healthdiary.app.data.entity.defaultDrinkShortcuts
import com.healthdiary.app.data.entity.StoolRecordEntity
import com.healthdiary.app.data.entity.AgendaItemEntity
import com.healthdiary.app.data.entity.GutAssessmentEntity
import com.healthdiary.app.data.entity.IntimacyRecordEntity
import com.healthdiary.app.data.entity.PeriodRecordEntity
import com.healthdiary.app.data.entity.PeriodRecordSymptomEntity
import com.healthdiary.app.data.entity.PeriodSymptomEntity
import com.healthdiary.app.data.entity.BloodSugarRecordEntity
import com.healthdiary.app.data.entity.BloodSugarTargets
import com.healthdiary.app.data.entity.BloodPressureRecordEntity
import com.healthdiary.app.data.entity.MedicalExamRecordEntity
import com.healthdiary.app.data.entity.defaultPeriodSymptoms
import com.healthdiary.app.ui.theme.AppTheme
import org.json.JSONArray
import org.json.JSONObject

data class ImportResult(val success: Boolean, val message: String, val complete: Boolean = false)

/** 备份文件格式版本：1 = 纯 JSON（无图片）；2 = zip 容器（manifest + images/） */
private const val BACKUP_VERSION = 4

/** 参与备份的图片子目录（相对 filesDir）。整目录打包，避免漏掉只被「拼贴草稿」引用的文件 */
private val IMAGE_DIRS = listOf("stickers", "foodbook", "foodscan_thumbs", "collage", "font-library", "note_photos", "exam_photos")

/** 写在 filesDir 根目录、固定文件名的背景与头像槽位 */
private val ROOT_IMAGE_FILES = listOf("bg_custom", "avatar_custom")

/**
 * 数据备份：把全部本地数据 + **图片文件**打成**一个 zip**，通过系统文件选择器
 * （SAF，无需存储权限）导出/导入。纯本地文件，不接入任何云端。
 *
 * ### 为什么是 zip 而不是把图片 base64 塞进 JSON
 * 数百张 720px 透明 PNG（单张 200KB–1MB）base64 后是 200MB–700MB 的字符串，
 * 而导入端要 `readText()` + `JSONObject(text)` 全量解析，峰值内存数倍于文件体积，
 * 中低端机必然 OOM；中途失败还会留下一个「看起来像备份、导入却报格式错误」的截断文件。
 * zip + 流式拷贝全程只持有一个 8KB 缓冲。
 *
 * ### 换机后路径怎么办
 * DB 里存的是 `filesDir` 的**绝对路径**，换机/重装必然失效。所以导入时会按
 * 「目录名/文件名」把每条路径**重映射到本机的 filesDir**（见 [remapPath]）。
 *
 * ### 不写进备份的东西
 * AI apiKey、火山 AK/SK 等**明文密钥一律排除**——备份文件是用户随手就能分享出去的。
 */
class BackupManager(private val db: AppDatabase, private val settings: SettingsStore) {

    /**
     * 导出为 zip：`manifest.json` + `images/<目录>/<文件名>`。
     * 逐文件流式拷贝，整份数据从不驻留内存。
     */
    suspend fun exportTo(uri: Uri, context: Context): Boolean = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val temp = File(context.cacheDir, "complete_backup_" + java.util.UUID.randomUUID() + ".zip")
        try {
            CompleteDataArchive(context, db, settings).create(temp)
            val output = context.contentResolver.openOutputStream(uri, "wt") ?: return@withContext false
            output.use { out -> temp.inputStream().use { it.copyTo(out) } }
            true
        } catch (_: Exception) { false } finally { temp.delete() }
    }

    /**
     * 要打包的图片：**按物理文件去重**。
     * 一张食物本图会被 N 条饮食记录共享引用、一天一张的识别贴纸同样被 N 条共用，
     * 不去重会导出几十倍的冗余。
     *
     * @return 有序的 (zip 里的目录名, 磁盘文件)；找不到的文件直接跳过
     */
    private fun collectImageFiles(context: Context): List<Pair<String, File>> {
        val result = LinkedHashMap<String, Pair<String, File>>()   // key = 绝对路径，天然去重
        for (dir in IMAGE_DIRS) {
            val base = File(context.filesDir, dir)
            base.walkTopDown().filter { it.isFile && it.length() > 0 && it.canonicalPath.startsWith(base.canonicalPath + File.separator) }.forEach { f ->
                val parent = f.relativeTo(base).parent?.replace('\\', '/')
                result[f.absolutePath] = (if (parent == null) dir else "$dir/$parent") to f
            }
        }
        val lifeAssets = File(context.filesDir, "life/assets")
        lifeAssets.walkTopDown().filter { it.isFile && it.length() > 0 && it.canonicalPath.startsWith(lifeAssets.canonicalPath + File.separator) }.forEach { file ->
            result[file.absolutePath] = "life/assets" to file
        }
        for (name in ROOT_IMAGE_FILES) {
            val f = File(context.filesDir, name)
            if (f.isFile && f.length() > 0) result[f.absolutePath] = "" to f
        }
        return result.values.toList()
    }

    /** zip 里的条目名：根目录文件是 `images/<文件名>`，子目录是 `images/<目录>/<文件名>` */
    private fun entryName(dir: String, file: File): String =
        if (dir.isEmpty()) "images/${file.name}" else "images/$dir/${file.name}"

    suspend fun buildJson(): JSONObject = db.withTransaction { buildJsonSnapshot() }

    private suspend fun buildJsonSnapshot(): JSONObject {
        val root = JSONObject()
        root.put("app", "健康日记")
        root.put("version", BACKUP_VERSION)
        root.put("exportedAt", DateUtils.today())

        db.profileDao().get()?.let { root.put("profile", profileToJson(it)) }

        root.put("foods", jsonArray(db.foodDao().getAll()) { foodToJson(it) })
        root.put("foodBooks", jsonArray(db.foodBookDao().getAll()) { foodBookToJson(it) })
        root.put("foodRecords", jsonArray(db.foodRecordDao().getAll()) { recordToJson(it) })
        root.put("expenseEntries", jsonArray(db.expenseDao().getAll()) { expenseToJson(it) })
        root.put("expenseCategories", jsonArray(db.expenseCategoryDao().getAll()) { expenseCategoryToJson(it) })
        root.put("exerciseTemplates", jsonArray(db.exerciseDao().getAllTemplates()) { exTemplateToJson(it) })
        root.put("exerciseRecords", jsonArray(db.exerciseDao().getAllRecords()) { exRecordToJson(it) })
        root.put("exercisePlans", jsonArray(db.exercisePlanDao().getAllPlans()) { planToJson(it) })
        root.put("exercisePlanItems", jsonArray(db.exercisePlanDao().getAllItems()) { planItemToJson(it) })
        root.put("exercisePlanDone", jsonArray(db.exercisePlanDao().getAllDone()) { planDoneToJson(it) })
        root.put("bodyRecords", jsonArray(db.bodyDao().getAllAsc()) { bodyToJson(it) })
        root.put("heightRecords", jsonArray(db.heightDao().getAllAsc()) { heightToJson(it) })
        root.put("bloodSugarRecords", jsonArray(db.bloodSugarDao().getAll()) { bloodSugarToJson(it) })
        root.put("bloodPressureRecords", jsonArray(db.bloodPressureDao().getAll()) { bloodPressureToJson(it) })
        root.put("medicalExamRecords", jsonArray(db.medicalExamDao().getAll()) { medicalExamToJson(it) })
        root.put("waterLogs", jsonArray(db.waterDao().getAll()) { waterToJson(it) })
        root.put("drinkShortcuts", jsonArray(db.drinkShortcutDao().getAll()) { drinkShortcutToJson(it) })
        root.put("stoolRecords", jsonArray(db.stoolDao().getAll()) { stoolToJson(it) })
        root.put("agendaItems", jsonArray(db.agendaItemDao().getAll()) { agendaToJson(it) })
        root.put("gutAssessments", jsonArray(db.gutAssessmentDao().getAll()) { gutAssessmentToJson(it) })
        // 亲密记录也进备份：它是用户主动导出、纯本地（SAF，无云）的文件，
        // 排除掉会让「换机 / 重置」变成不可逆的静默丢失。它不进任何 AI 通路。
        root.put("intimacyRecords", jsonArray(db.intimacyDao().getAll()) { intimacyToJson(it) })
        // 周期记录进备份，理由同亲密记录：用户主动导出的本地文件（SAF，无云），
        // 排除掉会让「换机 / 重置」变成不可逆的静默丢失。
        // ⚠️ 三张表的 `id` **必须原样往返**——`periodRecordSymptoms` 的两个外键指着它们
        root.put("periodRecords", jsonArray(db.periodRecordDao().getAll()) { periodRecordToJson(it) })
        root.put("periodSymptoms", jsonArray(db.periodSymptomDao().getAll()) { periodSymptomToJson(it) })
        root.put("periodRecordSymptoms", jsonArray(db.periodRecordSymptomDao().getAll()) { periodRecordSymptomToJson(it) })
        root.put("sleepRecords", jsonArray(db.sleepDao().getAll()) { sleepToJson(it) })
        root.put("sleepNaps", jsonArray(db.sleepNapDao().getAll()) { napToJson(it) })
        root.put("stickerPlacements", jsonArray(db.stickerPlacementDao().getAll()) { placementToJson(it) })
        root.put("notes", jsonArray(db.noteDao().getAll()) { noteToJson(it) })
        root.put("recipes", jsonArray(db.recipeDao().getAll()) { recipeToJson(it) })
        root.put("recipeIngredients", jsonArray(db.recipeIngredientDao().getAll()) { ingredientToJson(it) })
        root.put("favoriteFoods", jsonArray(db.favoriteFoodDao().getAll()) { favoriteToJson(it) })
        root.put("dailyFeedbacks", jsonArray(db.dailyFeedbackDao().getAll()) { feedbackToJson(it) })
        root.put("scanFeedbacks", jsonArray(db.scanFeedbackDao().getAll()) { scanFeedbackToJson(it) })
        root.put("chatMessages", jsonArray(db.chatMessageDao().getAll()) { chatMessageToJson(it) })
        root.put("gymCheckins", jsonArray(db.gymCheckinDao().getAll()) { gymCheckinToJson(it) })
        // 报表/周报的 AI 分析缓存：换机后不必重新花钱调用一遍
        root.put("aiAnalyses", jsonArray(db.aiAnalysisDao().getAll()) { aiAnalysisToJson(it) })
        // 餐食日记：以前整张表都没导出，导入后连行都没了（不只是图丢）
        root.put("dayCards", jsonArray(db.dayCardDao().getAll()) { dayCardToJson(it) })
        root.put("settings", buildSettingsJson())
        root.put("supplemental", exportSupplementalBackup(db))
        return root
    }

    /**
     * 备份的设置项。**只放外观/偏好，绝不放密钥**——
     * AI apiKey 与火山 AK/SK 都是明文存在 DataStore 里的，写进备份就等于随备份外流。
     */
    private suspend fun buildSettingsJson(): JSONObject = JSONObject().apply {
        put("appFontId", settings.appFontId.first())
        put("bgTexture", settings.bgTexture.first())
        // 主题（暖白/纯白）：不同步的话，导入备份后外观会悄悄退回默认
        put("themeId", settings.themeId.first())
        put("avatarSet", settings.hasAvatar.first())
        // 佩戴中的徽章：**有序 id 数组**。老版本这里是「位置 → 徽章」的对象，
        // 导入端仍然认那个格式（见下方 importSettings），所以升级不会丢佩戴记录
        put("wornBadgeIds", JSONArray(settings.wornBadgeIds.first()))
        // 月预算 JSON（{"yyyy-MM": 金额}）——以前整份漏了，换机后预算会丢
        put("monthBudgetJson", settings.monthBudgetJson.first())
        put("expenseCurrency", settings.expenseCurrency.first().name)
        put("expenseRecordCurrency", settings.expenseRecordCurrency.first().name)
        // 今日行程里两个自动任务的开关。不导的话，用户关掉「记录体重」、
        // 导出再导入，那张卡会自己回来——一个他明确关掉过的东西
        put("agendaWeightEnabled", settings.agendaWeightEnabled.first())
        put("agendaCheckinEnabled", settings.agendaCheckinEnabled.first())
        val bsTargets = settings.bloodSugarTargets.first()
        put("bloodSugarTargets", JSONObject().apply {
            put("fastingMin", bsTargets.fastingMin.toDouble())
            put("fastingMax", bsTargets.fastingMax.toDouble())
            put("postMealMin", bsTargets.postMealMin.toDouble())
            put("postMealMax", bsTargets.postMealMax.toDouble())
            put("nightMin", bsTargets.nightMin.toDouble())
            put("nightMax", bsTargets.nightMax.toDouble())
        })
        put("postMealSugarAutoPrompt", settings.postMealSugarAutoPrompt.first())
        put("scenePreset", settings.scenePreset.first())
    }

    /** Restore settings that still have a user-facing control. */
    private suspend fun applySettings(context: Context, o: JSONObject) {
        if (o.has("expenseRecordCurrency")) settings.setExpenseRecordCurrency(
            com.healthdiary.app.data.ExpenseCurrency.fromCode(o.optString("expenseRecordCurrency")))
        if (o.has("expenseCurrency")) settings.setExpenseCurrency(
            com.healthdiary.app.data.ExpenseCurrency.fromCode(o.optString("expenseCurrency")))
        if (o.has("appFontId")) settings.setAppFontId(o.getString("appFontId"))
        settings.setBgTexture(o.optString("bgTexture", "none"))
        // 旧备份里没有这个字段 → 回落到默认主题（fromId 会把认不出的 id 也兜住）
        settings.setThemeId(o.optString("themeId", AppTheme.DEFAULT_ID))


        // 头像只有布尔开关，文件按固定名恢复；文件不在就别把开关打开，否则界面是空的
        settings.setAvatarSet(o.optBoolean("avatarSet", false) && File(context.filesDir, "avatar_custom").exists())

        // ⚠️ 今日行程的两个开关**必须判 `has` 才写**：老备份里没有这两个键，
        // 无条件写默认值（true）会把用户自己关掉的开关又打开——
        // 和分类/快捷槽位那几处「只在备份确实带了的时候才覆盖」是同一条规矩。
        if (o.has("agendaWeightEnabled")) {
            settings.setAgendaWeightEnabled(o.optBoolean("agendaWeightEnabled", true))
        }
        if (o.has("agendaCheckinEnabled")) {
            settings.setAgendaCheckinEnabled(o.optBoolean("agendaCheckinEnabled", true))
        }
        o.optJSONObject("bloodSugarTargets")?.let { bs ->
            settings.setBloodSugarTargets(
                BloodSugarTargets(
                    fastingMin = bs.optDouble("fastingMin", 4.4).toFloat(),
                    fastingMax = bs.optDouble("fastingMax", 7.0).toFloat(),
                    postMealMin = bs.optDouble("postMealMin", 4.4).toFloat(),
                    postMealMax = bs.optDouble("postMealMax", 10.0).toFloat(),
                    nightMin = bs.optDouble("nightMin", 4.4).toFloat(),
                    nightMax = bs.optDouble("nightMax", 10.0).toFloat()
                )
            )
        }
        if (o.has("postMealSugarAutoPrompt")) {
            settings.setPostMealSugarAutoPrompt(o.optBoolean("postMealSugarAutoPrompt", false))
        }
        if (o.has("scenePreset")) {
            settings.setScenePreset(o.optString("scenePreset", "all"))
        }

        // 佩戴中的徽章（旧备份没有这个节点，跳过即可）。
        // 新格式是有序数组；旧备份是「位置 → 徽章」的对象，按位置声明顺序摊平——
        // 遍历 JSON 键的顺序不保证，用它排会让同一份备份每次导入出不同的顺序。
        val wornArray = o.optJSONArray("wornBadgeIds")
        if (wornArray != null) {
            settings.setWornBadgeIds(
                (0 until wornArray.length()).mapNotNull { i ->
                    wornArray.optString(i).takeIf { it.isNotEmpty() }
                }
            )
        } else {
            o.optJSONObject("wornBadges")?.let { worn ->
                val ids = listOf("nickname", "avatarCorner", "avatarFrame")
                    .mapNotNull { slot -> worn.optString(slot).takeIf { it.isNotEmpty() } }
                if (ids.isNotEmpty()) settings.setWornBadgeIds(ids)
            }
        }

        // 月预算：空串/缺键就**不写**，免得导入一份旧备份把用户现有的预算清掉
        o.optString("monthBudgetJson").takeIf { it.isNotBlank() }
            ?.let { settings.setMonthBudgetJson(it) }
    }

    /**
     * 把备份里的旧绝对路径重映射到**本机**的 filesDir。
     * 取路径的最后一段（文件名）与倒数第二段（目录名）重组——
     * 不依赖旧机的包名与用户目录，换机/重装后依然指向正确的文件。
     */
    private fun remapPath(context: Context, old: String?): String? {
        if (old.isNullOrBlank()) return null
        val f = File(old)
        val name = f.name
        if (name.isBlank()) return null
        val parent = f.parentFile?.name
        // 背景/头像直接躺在 filesDir 根下，没有子目录
        val target = if (parent.isNullOrBlank() || parent == "files") File(context.filesDir, name)
        else File(File(context.filesDir, parent), name)
        return target.absolutePath
    }

    /** 解析备份文件并恢复：清空现有数据后整体导入（调用前需用户二次确认） */
    suspend fun importFrom(uri: Uri, context: Context): ImportResult = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val temp = File(context.cacheDir, "import_probe_" + java.util.UUID.randomUUID() + ".zip")
        try {
            val input = context.contentResolver.openInputStream(uri) ?: return@withContext ImportResult(false, "无法读取备份文件")
            input.use { ins -> temp.outputStream().use { out ->
                val buffer = ByteArray(65536); var size = 0L
                while (true) { val n = ins.read(buffer); if (n < 0) break; size += n; require(size <= 2L * 1024 * 1024 * 1024) { "备份文件过大" }; out.write(buffer, 0, n) }
            } }
            val isZip = temp.inputStream().use { it.read() == 80 && it.read() == 75 }
            if (isZip) {
                val archive = CompleteDataArchive(context, db, settings)
                if (archive.manifest(temp).optInt("version") == CompleteDataArchive.VERSION) {
                    val count = archive.restore(temp)
                    return@withContext ImportResult(true, "完整恢复成功 · $count 条数据，图片与设置已恢复", complete = true)
                }
            }
            importLegacyFrom(uri, context)
        } catch (e: Exception) { ImportResult(false, "恢复失败：${e.message}") }
        finally { temp.delete() }
    }

    private suspend fun importLegacyFrom(uri: Uri, context: Context): ImportResult {
        // 嗅探格式：zip 以 "PK" 开头，v1 老备份是纯 JSON（以 '{' 开头）。
        // 先只读 2 字节判断，避免把几百 MB 的包整个读进内存。
        val isZip = context.contentResolver.openInputStream(uri)?.use { ins ->
            val head = ByteArray(2)
            ins.read(head) == 2 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()
        } ?: return ImportResult(false, "无法读取备份文件")

        val manifestText: String
        if (isZip) {
            val opened = context.contentResolver.openInputStream(uri)
                ?: return ImportResult(false, "无法读取备份文件")
            val (text, ok) = try { opened.use { extractZip(it, context) } }
                catch (e: Exception) { return ImportResult(false, "备份校验失败：${e.message}") }
            if (!ok) return ImportResult(false, "备份包已损坏或缺少 manifest.json")
            manifestText = text
        } else {
            manifestText = context.contentResolver.openInputStream(uri)
                ?.bufferedReader()?.use { it.readText() }
                ?: return ImportResult(false, "无法读取备份文件")
        }

        val root = try {
            JSONObject(manifestText)
        } catch (_: Exception) {
            return ImportResult(false, "文件格式不正确 · 不是有效的备份文件")
        }
        if (root.optString("app") != "健康日记") {
            return ImportResult(false, "这不是健康日记的备份文件")
        }
        val version = root.optInt("version", -1)
        if (version !in 1..BACKUP_VERSION) {
            return ImportResult(false, "备份版本不受支持")
        }
        try {
            root.optJSONObject("lifeCompanion")?.let { life ->
                com.healthdiary.app.ui.life.validateLifeBackup(life) { path -> File(context.filesDir, path).isFile }
                com.healthdiary.app.ui.life.LifeStore(context).snapshot()
            }
        } catch (e: Exception) { return ImportResult(false, "生活备份校验失败：${e.message}") }

        val foods = (root.optJSONArray("foods") ?: JSONArray()).toList { foodFromJson(it) }
        val foodBooks = (root.optJSONArray("foodBooks") ?: JSONArray()).toList { foodBookFromJson(it) }
        val records = (root.optJSONArray("foodRecords") ?: JSONArray()).toList { recordFromJson(it) }
        val expenseEntries = (root.optJSONArray("expenseEntries") ?: JSONArray()).toList { expenseFromJson(it) }
        val expenseCategories = (root.optJSONArray("expenseCategories") ?: JSONArray()).toList { expenseCategoryFromJson(it) }
        val templates = (root.optJSONArray("exerciseTemplates") ?: JSONArray()).toList { exTemplateFromJson(it) }
        val exRecords = (root.optJSONArray("exerciseRecords") ?: JSONArray()).toList { exRecordFromJson(it) }
        val plans = (root.optJSONArray("exercisePlans") ?: JSONArray()).toList { planFromJson(it) }
        val planItems = (root.optJSONArray("exercisePlanItems") ?: JSONArray()).toList { planItemFromJson(it) }
        val planDone = (root.optJSONArray("exercisePlanDone") ?: JSONArray()).toList { planDoneFromJson(it) }
        val bodies = (root.optJSONArray("bodyRecords") ?: JSONArray()).toList { bodyFromJson(it) }
        val heights = (root.optJSONArray("heightRecords") ?: JSONArray()).toList { heightFromJson(it) }
        val waters = (root.optJSONArray("waterLogs") ?: JSONArray()).toList { waterFromJson(it) }
        val drinkShortcuts = (root.optJSONArray("drinkShortcuts") ?: JSONArray()).toList { drinkShortcutFromJson(it) }
        val stoolRecords = (root.optJSONArray("stoolRecords") ?: JSONArray()).toList { stoolFromJson(it) }
        val bloodSugarRecords = (root.optJSONArray("bloodSugarRecords") ?: JSONArray()).toList { bloodSugarFromJson(it) }
        val bloodPressureRecords = (root.optJSONArray("bloodPressureRecords") ?: JSONArray()).toList { bloodPressureFromJson(it) }
        val medicalExamRecords = (root.optJSONArray("medicalExamRecords") ?: JSONArray()).toList { medicalExamFromJson(it) }
        // 老备份里没有这一段 → 空列表，什么都不做（自动项会在下次打开时补插，
        // 自建项确实恢复不了，但那是老备份本来就没存过的东西）
        val agendaItems = (root.optJSONArray("agendaItems") ?: JSONArray()).toList { agendaFromJson(it) }
        val gutAssessments = (root.optJSONArray("gutAssessments") ?: JSONArray()).toList { gutAssessmentFromJson(it) }
        val intimacyRecords = (root.optJSONArray("intimacyRecords") ?: JSONArray()).toList { intimacyFromJson(it) }
        val periodRecords = (root.optJSONArray("periodRecords") ?: JSONArray()).toList { periodRecordFromJson(it) }
        val periodSymptoms = (root.optJSONArray("periodSymptoms") ?: JSONArray()).toList { periodSymptomFromJson(it) }
        val periodRecordSymptoms = (root.optJSONArray("periodRecordSymptoms") ?: JSONArray()).toList { periodRecordSymptomFromJson(it) }
        val sleeps = (root.optJSONArray("sleepRecords") ?: JSONArray()).toList { sleepFromJson(it) }
        val naps = (root.optJSONArray("sleepNaps") ?: JSONArray()).toList { napFromJson(it) }
        val placements = (root.optJSONArray("stickerPlacements") ?: JSONArray()).toList { placementFromJson(it) }
        val notes = (root.optJSONArray("notes") ?: JSONArray()).toList { noteFromJson(it) }
        val recipes = (root.optJSONArray("recipes") ?: JSONArray()).toList { recipeFromJson(it) }
        val ingredients = (root.optJSONArray("recipeIngredients") ?: JSONArray()).toList { ingredientFromJson(it) }
        val favorites = (root.optJSONArray("favoriteFoods") ?: JSONArray()).toList { favoriteFromJson(it) }
        val feedbacks = (root.optJSONArray("dailyFeedbacks") ?: JSONArray()).toList { feedbackFromJson(it) }
        val scanFeedbacks = (root.optJSONArray("scanFeedbacks") ?: JSONArray()).toList { scanFeedbackFromJson(it) }
        val chatMessages = (root.optJSONArray("chatMessages") ?: JSONArray()).toList { chatMessageFromJson(it) }
        val gymCheckins = (root.optJSONArray("gymCheckins") ?: JSONArray()).toList { gymCheckinFromJson(it) }
        val aiAnalyses = (root.optJSONArray("aiAnalyses") ?: JSONArray()).toList { aiAnalysisFromJson(it) }
        val profile = root.optJSONObject("profile")?.let { profileFromJson(it) }
        val dayCards = (root.optJSONArray("dayCards") ?: JSONArray()).toList { dayCardFromJson(it) }

        // 路径重映射：备份里存的是**旧机**的绝对路径，直接入库会导致所有图片指向不存在的文件。
        // 按「目录名/文件名」重挂到本机 filesDir，图丢失不了。
        fun remapRecordsPath(list: List<FoodRecordEntity>) =
            list.map { it.copy(imagePath = remapPath(context, it.imagePath)) }
        fun remapBookPath(list: List<FoodBookEntity>) =
            list.map { it.copy(imagePath = remapPath(context, it.imagePath)) }
        fun remapPlacements(list: List<StickerPlacementEntity>) =
            list.map { it.copy(imagePath = remapPath(context, it.imagePath) ?: it.imagePath) }
        fun remapDayCards(list: List<DayCardEntity>) =
            list.map { it.copy(imagePath = remapPath(context, it.imagePath) ?: it.imagePath) }

        val recordsFixed = remapRecordsPath(records)
        val foodBooksFixed = remapBookPath(foodBooks)
        val placementsFixed = remapPlacements(placements)
        val dayCardsFixed = remapDayCards(dayCards)

        var supplementalCount = 0
        return try {
            db.withTransaction {
                supplementalCount = restoreSupplementalBackup(db, root.optJSONObject("supplemental"))
                db.profileDao().clear()
                db.foodDao().clearAll()
                db.foodBookDao().clearAll()
                db.foodRecordDao().clearAll()
                db.expenseDao().clearAll()
                db.exerciseDao().clearRecords()
                db.exerciseDao().clearTemplates()
                db.exercisePlanDao().clearPlans()   // 级联清空条目与完成记录
                db.bodyDao().clearAll()
                db.bloodSugarDao().clearAll()
                db.bloodPressureDao().clearAll()
                db.medicalExamDao().clearAll()
                db.heightDao().clearAll()
                db.waterDao().clearAll()
                db.stoolDao().clearAll()
                db.gutAssessmentDao().clearAll()
                db.openHelper.writableDatabase.stageIntimacyPhotos()
                db.intimacyDao().clearAll()
                // 周期记录：关联表先清（它同时引用记录表与标签表）。
                // ⚠️ 标签表 `period_symptom` 刻意**不在这里清**——它是「配置」不是「记录」，
                // 同 expense_category：只在备份确实带了的时候才覆盖（见下方条件块）
                db.periodRecordSymptomDao().clearAll()
                db.periodRecordDao().clearAll()
                // 恢复出来的是备份里那批 uid，和本地旧墓碑对不上号了：
                // 留着的话，下次同步会把服务端上同 uid 的记录标成删除——那些记录
                // 恰好就是这次要恢复的，等于刚恢复就被自己删掉
                db.syncTombstoneDao().clearTable()
                db.sleepDao().clearAll()
                db.sleepNapDao().clearAll()
                db.stickerPlacementDao().clearAll()
                db.noteDao().clearAll()
                db.recipeDao().clearAll()
                db.recipeIngredientDao().clearAll()
                db.favoriteFoodDao().clearAll()
                db.dailyFeedbackDao().clearAll()
                db.scanFeedbackDao().clearAll()
                db.chatMessageDao().clearAll()
                db.gymCheckinDao().clearAll()
                db.aiAnalysisDao().clearAll()
                db.checkinDao().clearAll()
                db.dayCardDao().clearAll()
                db.agendaItemDao().clearAll()

                profile?.let { db.profileDao().insert(it) }
                if (foods.isNotEmpty()) db.foodDao().insertAll(foods)
                if (foodBooksFixed.isNotEmpty()) db.foodBookDao().insertAll(foodBooksFixed)
                if (recordsFixed.isNotEmpty()) db.foodRecordDao().insertAll(recordsFixed)
                if (expenseEntries.isNotEmpty()) db.expenseDao().insertAll(expenseEntries)
                if (templates.isNotEmpty()) db.exerciseDao().insertAllTemplates(templates)
                if (exRecords.isNotEmpty()) db.exerciseDao().insertAllRecords(exRecords)
                if (plans.isNotEmpty()) db.exercisePlanDao().insertAllPlans(plans)
                if (planItems.isNotEmpty()) db.exercisePlanDao().insertAllItems(planItems)
                if (planDone.isNotEmpty()) db.exercisePlanDao().insertAllDone(planDone)
                if (bodies.isNotEmpty()) db.bodyDao().insertAll(bodies)
                bloodSugarRecords.forEach { db.bloodSugarDao().insert(it) }
                bloodPressureRecords.forEach { db.bloodPressureDao().insert(it) }
                medicalExamRecords.forEach { db.medicalExamDao().insert(it) }
                if (heights.isNotEmpty()) db.heightDao().insertAll(heights)
                if (waters.isNotEmpty()) db.waterDao().insertAll(waters)
                if (stoolRecords.isNotEmpty()) db.stoolDao().insertAll(stoolRecords)
                if (agendaItems.isNotEmpty()) db.agendaItemDao().insertAll(agendaItems)
                if (gutAssessments.isNotEmpty()) db.gutAssessmentDao().insertAll(gutAssessments)
                if (intimacyRecords.isNotEmpty()) db.intimacyDao().insertAll(intimacyRecords)
                db.openHelper.writableDatabase.reattachIntimacyPhotos()
                if (periodRecords.isNotEmpty()) {
                    db.periodRecordDao().insertAll(periodRecords)
                }
                if (sleeps.isNotEmpty()) db.sleepDao().insertAll(sleeps)
                if (naps.isNotEmpty()) db.sleepNapDao().insertAll(naps)
                if (placementsFixed.isNotEmpty()) {
                    db.stickerPlacementDao().insertAll(placementsFixed)
                }
                if (notes.isNotEmpty()) db.noteDao().insertAll(notes)
                if (recipes.isNotEmpty()) db.recipeDao().insertAll(recipes)
                if (ingredients.isNotEmpty()) db.recipeIngredientDao().insertAll(ingredients)
                if (favorites.isNotEmpty()) db.favoriteFoodDao().insertAll(favorites)
                if (feedbacks.isNotEmpty()) db.dailyFeedbackDao().insertAll(feedbacks)
                if (scanFeedbacks.isNotEmpty()) db.scanFeedbackDao().insertAll(scanFeedbacks)
                if (chatMessages.isNotEmpty()) db.chatMessageDao().insertAll(chatMessages)
                if (gymCheckins.isNotEmpty()) db.gymCheckinDao().insertAll(gymCheckins)
                if (aiAnalyses.isNotEmpty()) db.aiAnalysisDao().insertAll(aiAnalyses)
                if (dayCardsFixed.isNotEmpty()) db.dayCardDao().insertAll(dayCardsFixed)
                // ⚠️ 分类**只在备份确实带的时候**才覆盖。
                // 老备份里没有这一段，若照其它表「先清后插」的惯例写，导入一次老备份
                // 就会把用户自建的分类清空——正是这轮在防的那类静默丢失。
                if (expenseCategories.isNotEmpty()) {
                    db.expenseCategoryDao().clearAll()
                    db.expenseCategoryDao().insertAll(expenseCategories)
                }
                // 快捷槽位同理，**只在备份确实带的时候**才覆盖：老备份里没有这一段，
                // 无条件先清后插会把用户配好的饮品卡片全清空。
                if (drinkShortcuts.isNotEmpty()) {
                    db.drinkShortcutDao().clearAll()
                    db.drinkShortcutDao().insertAll(drinkShortcuts)
                }
                // 周期症状标签同理，**只在备份确实带的时候**才覆盖：老备份里没有这一段，
                // 无条件先清后插会把用户自建的「偏头痛」之类清空。
                // ⚠️ 这一段必须排在下面插 `periodRecordSymptoms` **之前**——关联表的外键指着它
                if (periodSymptoms.isNotEmpty()) {
                    db.periodSymptomDao().clearAll()
                    db.periodSymptomDao().insertAll(periodSymptoms)
                }
                if (periodRecordSymptoms.isNotEmpty()) {
                    // 防御：关联行的 symptomId 必须能在本机找到对应标签，否则外键会让
                    // **整个导入**失败——用户丢的不是周期数据，而是所有数据的恢复结果。
                    // 正常的备份走不到这里（有勾选就必然有标签），但代价只有一次查询
                    val knownIds = db.periodSymptomDao().getAll().map { it.id }.toSet()
                    val resolvable = periodRecordSymptoms.filter { it.symptomId in knownIds }
                    if (resolvable.isNotEmpty()) db.periodRecordSymptomDao().insertAll(resolvable)
                }
            }
            db.expenseCategoryDao().ensurePresets()
            // 快捷槽位同理：老备份没带、本机也没配过时，补回预置的「水」
            if (db.drinkShortcutDao().count() == 0) {
                db.drinkShortcutDao().insertAll(defaultDrinkShortcuts())
            }
            // 周期症状标签同理：老备份没带、本机也没种过时，补回 8 个预置
            if (db.periodSymptomDao().count() == 0) {
                db.periodSymptomDao().insertAll(defaultPeriodSymptoms())
            }
            // 设置在事务外：DataStore 与 Room 不是一个存储，回滚不了，放最后做、
            // 且失败不影响已经恢复好的主数据
            runCatching { root.optJSONObject("settings")?.let { applySettings(context, it) } }
            root.optJSONObject("lifeCompanion")?.let { com.healthdiary.app.ui.life.LifeStore(context).restore(it) }
            com.healthdiary.app.ui.life.LifeCompanion.refresh(context)
            val count = foods.size + foodBooks.size + records.size + expenseEntries.size +
                templates.size + exRecords.size + plans.size + planItems.size + planDone.size +
                bodies.size + heights.size + waters.size + sleeps.size + naps.size + placements.size +
                notes.size + recipes.size + ingredients.size + favorites.size + feedbacks.size +
                aiAnalyses.size + scanFeedbacks.size + chatMessages.size + gymCheckins.size +
                expenseCategories.size + drinkShortcuts.size + stoolRecords.size +
                gutAssessments.size + intimacyRecords.size +
                periodRecords.size + periodSymptoms.size + periodRecordSymptoms.size +
                dayCards.size +  // 以前漏了这一项，导入餐食日记后条数会少算
                bloodSugarRecords.size + bloodPressureRecords.size + medicalExamRecords.size +
                agendaItems.size + supplementalCount
            ImportResult(true, "恢复成功 · 共导入 $count 条记录")
        } catch (e: Exception) {
            ImportResult(false, "恢复失败：${e.message}")
        }
    }

    // ---- 序列化辅助 ----

    private fun <T> jsonArray(list: List<T>, mapper: (T) -> JSONObject): JSONArray =
        JSONArray().apply { list.forEach { put(mapper(it)) } }

    private fun <T> JSONArray.toList(mapper: (JSONObject) -> T): List<T> =
        (0 until length()).map { mapper(getJSONObject(it)) }

    private fun profileToJson(p: ProfileEntity) = JSONObject().apply {
        put("id", p.id); put("heightCm", p.heightCm); put("weightKg", p.weightKg)
        put("age", p.age); put("gender", p.gender); put("targetWeightKg", p.targetWeightKg)
        put("activityLevel", p.activityLevel); put("dailyDeficit", p.dailyDeficit); put("createdAt", p.createdAt)
        put("uid", p.uid); put("updatedAt", p.updatedAt)   // 理由同 waterToJson
    }

    private fun profileFromJson(o: JSONObject) = ProfileEntity(
        id = o.optInt("id", 1),
        heightCm = o.optDouble("heightCm").toFloat(),
        weightKg = o.optDouble("weightKg").toFloat(),
        age = o.optInt("age"),
        gender = o.optString("gender", "男"),
        targetWeightKg = o.optDouble("targetWeightKg").toFloat(),
        activityLevel = o.optInt("activityLevel", 1),
        dailyDeficit = o.optInt("dailyDeficit", 500),
        createdAt = o.optLong("createdAt"),
        // ⚠️ 档案的 uid 是**固定常量**，这里不能像别的表那样 `?: newSyncId()`——
        // 随机 uid 会让「手机 A 的档案」和「平板 B 的档案」变成两条互不相干的记录。
        // 老备份没有这一列（或值为空）时一律补成常量。
        uid = o.optString("uid").takeIf { it.isNotBlank() } ?: SyncModule.PROFILE_UID,
        updatedAt = o.optLong("updatedAt", 0L)
    )

    private fun foodToJson(f: FoodEntity) = JSONObject().apply {
        put("id", f.id); put("name", f.name); put("category", f.category)
        put("kcalPer100g", f.kcalPer100g); put("proteinPer100g", f.proteinPer100g)
        put("carbPer100g", f.carbPer100g); put("fatPer100g", f.fatPer100g); put("isCustom", f.isCustom)
    }

    private fun foodFromJson(o: JSONObject) = FoodEntity(
        id = o.optLong("id"), name = o.optString("name"), category = o.optString("category"),
        kcalPer100g = o.optDouble("kcalPer100g").toFloat(),
        proteinPer100g = o.optDouble("proteinPer100g").toFloat(),
        carbPer100g = o.optDouble("carbPer100g").toFloat(),
        fatPer100g = o.optDouble("fatPer100g").toFloat(),
        isCustom = o.optBoolean("isCustom")
    )

    private fun foodBookToJson(f: FoodBookEntity) = JSONObject().apply {
        put("id", f.id); put("name", f.name); put("category", f.category)
        put("kcalPer100g", f.kcalPer100g); put("proteinPer100g", f.proteinPer100g)
        put("carbPer100g", f.carbPer100g); put("fatPer100g", f.fatPer100g)
        put("imagePath", f.imagePath ?: JSONObject.NULL)
        put("defaultGrams", f.defaultGrams); put("createdAt", f.createdAt)
        put("uid", f.uid); put("updatedAt", f.updatedAt)   // 理由同 waterToJson
    }

    private fun foodBookFromJson(o: JSONObject) = FoodBookEntity(
        id = o.optLong("id"), name = o.optString("name"), category = o.optString("category", "其他"),
        kcalPer100g = o.optDouble("kcalPer100g").toFloat(),
        proteinPer100g = o.optDouble("proteinPer100g").toFloat(),
        carbPer100g = o.optDouble("carbPer100g").toFloat(),
        fatPer100g = o.optDouble("fatPer100g").toFloat(),
        imagePath = if (o.isNull("imagePath")) null else o.optString("imagePath"),
        defaultGrams = o.optDouble("defaultGrams", 100.0).toFloat(),
        createdAt = o.optLong("createdAt"),
        // optString 缺省会给 ""，直接传进去会顶掉实体默认值，所以必须显式判空；updatedAt 给 0 = 最旧
        uid = o.optString("uid").takeIf { it.isNotBlank() } ?: newSyncId(),
        updatedAt = o.optLong("updatedAt", 0L)
    )

    private fun recordToJson(r: FoodRecordEntity) = JSONObject().apply {
        put("id", r.id); put("date", r.date); put("mealType", r.mealType); put("foodName", r.foodName)
        put("grams", r.grams); put("kcal", r.kcal); put("protein", r.protein); put("carb", r.carb); put("fat", r.fat)
        put("portionReferenceGrams", r.portionReferenceGrams ?: JSONObject.NULL)
        r.booheeCode?.let { put("booheeCode", it) }
        r.booheeNutrientsJson?.let { put("booheeNutrientsJson", it) }
        put("price", r.price ?: JSONObject.NULL)
        put("expenseCategory", r.expenseCategory ?: JSONObject.NULL)
        put("imagePath", r.imagePath ?: JSONObject.NULL)
        put("createdAt", r.createdAt)
        // ⚠️ uid 必须进备份：恢复后 uid 变了的话，同一批记录在服务端会被当成新记录，
        // 下次同步就变成「本地一份 + 云端一份」的重复
        put("uid", r.uid); put("updatedAt", r.updatedAt)
    }

    private fun recordFromJson(o: JSONObject) = FoodRecordEntity(
        id = o.optLong("id"), date = o.optString("date"), mealType = o.optString("mealType"),
        foodName = o.optString("foodName"), grams = o.optDouble("grams").toFloat(),
        portionReferenceGrams = o.optDouble("portionReferenceGrams",Double.NaN).toFloat().takeIf { it.isFinite() && it>0f },
        booheeCode = o.optString("booheeCode", "").takeIf { it.isNotBlank() && !o.isNull("booheeCode") },
        booheeNutrientsJson = o.optString("booheeNutrientsJson", "").takeIf { it.isNotBlank() && !o.isNull("booheeNutrientsJson") },
        kcal = o.optDouble("kcal").toFloat(), protein = o.optDouble("protein").toFloat(),
        carb = o.optDouble("carb").toFloat(), fat = o.optDouble("fat").toFloat(),
        price = if (o.isNull("price")) null else o.optDouble("price"),
        expenseCategory = if (o.isNull("expenseCategory")) null else o.optString("expenseCategory"),
        imagePath = if (o.isNull("imagePath")) null else o.optString("imagePath"),
        // 老备份没有这个键 → 0，界面就不显示时间，语义正确（那时也没记过时间）
        createdAt = o.optLong("createdAt", 0L),
        // 老备份没有这两个字段：uid 现生成（optString 缺省会给 ""，直接传进去会顶掉
        // 实体默认值，所以必须显式判空），updatedAt 给 0 = 最旧，让云端那份赢
        uid = o.optString("uid").takeIf { it.isNotBlank() } ?: newSyncId(),
        updatedAt = o.optLong("updatedAt", 0L)
    )

    private fun expenseToJson(e: ExpenseEntryEntity) = JSONObject().apply {
        put("id", e.id); put("date", e.date); put("amount", e.amount)
        put("category", e.category ?: JSONObject.NULL)
        put("note", e.note ?: JSONObject.NULL)
        put("createdAt", e.createdAt)
        put("isIncome", e.isIncome)
        put("currency", e.currency)
        put("uid", e.uid); put("updatedAt", e.updatedAt)   // 理由同 waterToJson
    }

    private fun expenseFromJson(o: JSONObject) = ExpenseEntryEntity(
        id = o.optLong("id"), date = o.optString("date"), amount = o.optDouble("amount"),
        category = if (o.isNull("category")) null else o.optString("category"),
        note = if (o.isNull("note")) null else o.optString("note"),
        createdAt = o.optLong("createdAt"),
        // 老备份没有这个键 → 0（支出），语义正好正确：加收入功能之前不存在收入
        isIncome = o.optInt("isIncome", 0),
        currency = o.optString("currency", "CNY"),
        uid = o.optString("uid").takeIf { it.isNotBlank() } ?: newSyncId(),
        updatedAt = o.optLong("updatedAt", 0L)
    )

    private fun expenseCategoryToJson(c: ExpenseCategoryEntity) = JSONObject().apply {
        put("id", c.id); put("name", c.name); put("icon", c.icon)
        put("color", c.color); put("isDefault", c.isDefault)
        put("sortOrder", c.sortOrder); put("isIncome", c.isIncome)
    }

    private fun expenseCategoryFromJson(o: JSONObject) = ExpenseCategoryEntity(
        id = o.optLong("id"), name = o.optString("name"), icon = o.optString("icon"),
        color = o.optLong("color"),
        isDefault = o.optBoolean("isDefault", false),
        sortOrder = o.optInt("sortOrder", 0),
        isIncome = o.optInt("isIncome", 0)
    )

    private fun exTemplateToJson(t: ExerciseTemplateEntity) = JSONObject().apply {
        put("id", t.id); put("name", t.name); put("met", t.met); put("isCustom", t.isCustom)
    }

    private fun exTemplateFromJson(o: JSONObject) = ExerciseTemplateEntity(
        id = o.optLong("id"), name = o.optString("name"),
        met = o.optDouble("met").toFloat(), isCustom = o.optBoolean("isCustom")
    )

    private fun exRecordToJson(r: ExerciseRecordEntity) = JSONObject().apply {
        put("id", r.id); put("date", r.date); put("exerciseName", r.exerciseName)
        put("minutes", r.minutes); put("kcal", r.kcal); put("source", r.source)
        r.distanceKm?.let { put("distanceKm", it.toDouble()) }
        put("steps", r.steps)
        put("createdAt", r.createdAt)
        put("uid", r.uid); put("updatedAt", r.updatedAt)
    }

    private fun exRecordFromJson(o: JSONObject) = ExerciseRecordEntity(
        id = o.optLong("id"), date = o.optString("date"), exerciseName = o.optString("exerciseName"),
        minutes = o.optDouble("minutes").toFloat(), kcal = o.optDouble("kcal").toFloat(),
        source = o.optString("source", "manual"),
        // 旧备份里没有这一列，optInt 缺省 0
        steps = o.optInt("steps", 0),
        // 同上：旧备份没有添加时间 → 0，界面不显示
        createdAt = o.optLong("createdAt", 0L),
        uid = o.optString("uid").takeIf { it.isNotBlank() } ?: newSyncId(),
        updatedAt = o.optLong("updatedAt", 0L),
        distanceKm = o.optDouble("distanceKm").toFloat().takeIf { it.isFinite() && it > 0f }
    )

    private fun dayCardToJson(c: DayCardEntity) = JSONObject().apply {
        put("date", c.date); put("imagePath", c.imagePath); put("createdAt", c.createdAt)
    }

    private fun dayCardFromJson(o: JSONObject) = DayCardEntity(
        date = o.optString("date"), imagePath = o.optString("imagePath"),
        createdAt = o.optLong("createdAt")
    )

    /**
     * 流式解包：`manifest.json` 读进内存（很小），`images/` 下的文件直接落盘到 filesDir。
     * 全程只有一个 8KB 缓冲，不把整包读进内存。
     *
     * ⚠️ 注释里别写 `images` 加两个星号：Kotlin 的块注释**可以嵌套**，
     * 那个斜杠星号会开一个嵌套注释，把剩下的注释全吞掉（报 Unclosed comment）。
     *
     * @return (manifest 文本, 是否拿到了 manifest)
     */
    private fun extractZip(ins: InputStream, context: Context): Pair<String, Boolean> {
        val staged = File(context.cacheDir, "backup_stage_" + java.util.UUID.randomUUID()).apply { mkdirs() }
        try {
            var manifest: String? = null
            var total = 0L
            val names = HashSet<String>()
            ZipInputStream(BufferedInputStream(ins)).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val name = entry.name
                    require(names.add(name) && names.size <= 50000) { "备份存在重复条目或内容过多" }
                    require(!name.contains('\\') && !name.startsWith('/') && name.split('/').none { it == ".." || it == "." }) { "备份路径无效" }
                    if (!entry.isDirectory && (name == "manifest.json" || name.startsWith("images/"))) {
                        val relative = if (name == "manifest.json") name else name.removePrefix("images/")
                        val retiredBanner = relative == "greet_bg_custom"
                        val allowed = name == "manifest.json" || IMAGE_DIRS.any { relative.startsWith("$it/") } || relative.startsWith("life/assets/") || relative in ROOT_IMAGE_FILES || retiredBanner
                        require(allowed) { "备份素材目录不支持" }
                        val target = File(staged, relative)
                        require(target.canonicalPath.startsWith(staged.canonicalPath + File.separator)) { "备份路径越界" }
                        target.parentFile?.mkdirs()
                        (if (retiredBanner) null else target.outputStream()).use { out ->
                            val buffer = ByteArray(8192); var size = 0L
                            while (true) { val count = zip.read(buffer); if (count < 0) break
                                size += count; total += count
                                require(size <= if (name == "manifest.json") 64L * 1024 * 1024 else 256L * 1024 * 1024) { "备份单条内容过大" }
                                require(total <= 2L * 1024 * 1024 * 1024) { "备份解包内容过大" }
                                out?.write(buffer, 0, count)
                            }
                        }
                        if (name == "manifest.json") manifest = target.readText(Charsets.UTF_8)
                    }
                    zip.closeEntry(); entry = zip.nextEntry
                }
            }
            val text = manifest ?: return "" to false
            val parsed = JSONObject(text)
            require(parsed.optString("app") == "健康日记" && parsed.optInt("version") in 1..BACKUP_VERSION) { "备份格式或版本不支持" }
            parsed.optJSONObject("lifeCompanion")?.let { life ->
                com.healthdiary.app.ui.life.validateLifeBackup(life) { path ->
                    File(staged, path).isFile || File(context.filesDir, path).isFile
                }
                // A corrupt existing store must not be replaced implicitly by restore.
                com.healthdiary.app.ui.life.LifeStore(context).snapshot()
            }
            staged.walkTopDown().filter { it.isFile && it.name != "manifest.json" }.forEach { source ->
                val target = File(context.filesDir, source.relativeTo(staged).path)
                require(target.canonicalPath.startsWith(context.filesDir.canonicalPath + File.separator))
                target.parentFile?.mkdirs(); source.copyTo(target, overwrite = true)
            }
            return text to true
        } finally {
            // This directory was created above with a random name inside cacheDir only.
            if (staged.canonicalFile.parentFile == context.cacheDir.canonicalFile) staged.deleteRecursively()
        }
    }

    private fun placementToJson(p: StickerPlacementEntity) = JSONObject().apply {
        put("id", p.id); put("date", p.date); put("imagePath", p.imagePath); put("name", p.name)
        put("uid", p.uid); put("updatedAt", p.updatedAt)   // 理由同 waterToJson
    }

    private fun placementFromJson(o: JSONObject) = StickerPlacementEntity(
        id = o.optLong("id"), date = o.optString("date"),
        imagePath = o.optString("imagePath"), name = o.optString("name"),
        uid = o.optString("uid").takeIf { it.isNotBlank() } ?: newSyncId(),
        updatedAt = o.optLong("updatedAt", 0L)
    )

    private fun planToJson(p: ExercisePlanEntity) = JSONObject().apply {
        put("id", p.id); put("name", p.name); put("mode", p.mode)
        put("isEnabled", p.isEnabled); put("isSystem", p.isSystem); put("createdAt", p.createdAt)
        put("uid", p.uid); put("updatedAt", p.updatedAt)
    }

    private fun planFromJson(o: JSONObject) = ExercisePlanEntity(
        id = o.optLong("id"), name = o.optString("name"), mode = o.optString("mode", "day"),
        isEnabled = o.optBoolean("isEnabled", true), isSystem = o.optBoolean("isSystem"),
        createdAt = o.optLong("createdAt"),
        uid = o.optString("uid").takeIf { it.isNotBlank() } ?: newSyncId(),
        updatedAt = o.optLong("updatedAt", 0L)
    )

    private fun planItemToJson(i: ExercisePlanItemEntity) = JSONObject().apply {
        put("id", i.id); put("planId", i.planId)
        put("dayOfWeek", i.dayOfWeek ?: JSONObject.NULL)
        put("exerciseName", i.exerciseName); put("met", i.met); put("minutes", i.minutes)
    }

    private fun planItemFromJson(o: JSONObject) = ExercisePlanItemEntity(
        id = o.optLong("id"), planId = o.optLong("planId"),
        dayOfWeek = o.optInt("dayOfWeek").takeIf { !o.isNull("dayOfWeek") },
        exerciseName = o.optString("exerciseName"),
        met = o.optDouble("met").toFloat(), minutes = o.optDouble("minutes").toFloat()
    )

    private fun planDoneToJson(d: ExercisePlanDoneEntity) = JSONObject().apply {
        put("planItemId", d.planItemId); put("date", d.date)
    }

    private fun planDoneFromJson(o: JSONObject) = ExercisePlanDoneEntity(
        planItemId = o.optLong("planItemId"), date = o.optString("date")
    )

    private fun bodyToJson(b: BodyRecordEntity) = JSONObject().apply {
        put("id", b.id); put("date", b.date); put("weightKg", b.weightKg)
        b.timeHhmm?.let { put("timeHhmm", it) }
        put("waistCm", b.waistCm ?: JSONObject.NULL); put("bodyFatPct", b.bodyFatPct ?: JSONObject.NULL)
        put("chestCm", b.chestCm ?: JSONObject.NULL)
        put("fatMassKg", b.fatMassKg ?: JSONObject.NULL)
        put("boneMassKg", b.boneMassKg ?: JSONObject.NULL)
        put("waterKg", b.waterKg ?: JSONObject.NULL)
        put("proteinKg", b.proteinKg ?: JSONObject.NULL)
        put("subcutFatPct", b.subcutFatPct ?: JSONObject.NULL)
        put("visceralFat", b.visceralFat ?: JSONObject.NULL)
        put("uid", b.uid); put("updatedAt", b.updatedAt)
    }

    private fun bodyFromJson(o: JSONObject) = BodyRecordEntity(
        id = o.optLong("id"), date = o.optString("date"), weightKg = o.optDouble("weightKg").toFloat(),
        waistCm = o.optDouble("waistCm").takeIf { !o.isNull("waistCm") }?.toFloat(),
        chestCm = o.optDouble("chestCm").takeIf { o.has("chestCm") && !o.isNull("chestCm") && it.isFinite() }?.toFloat(),
        bodyFatPct = o.optDouble("bodyFatPct").takeIf { !o.isNull("bodyFatPct") }?.toFloat(),
        fatMassKg = o.optDouble("fatMassKg").takeIf { !o.isNull("fatMassKg") }?.toFloat(),
        boneMassKg = o.optDouble("boneMassKg").takeIf { !o.isNull("boneMassKg") }?.toFloat(),
        waterKg = o.optDouble("waterKg").takeIf { !o.isNull("waterKg") }?.toFloat(),
        proteinKg = o.optDouble("proteinKg").takeIf { !o.isNull("proteinKg") }?.toFloat(),
        subcutFatPct = o.optDouble("subcutFatPct").takeIf { !o.isNull("subcutFatPct") }?.toFloat(),
        visceralFat = o.optDouble("visceralFat").takeIf { !o.isNull("visceralFat") }?.toFloat(),
        uid = o.optString("uid").takeIf { it.isNotBlank() } ?: newSyncId(),
        updatedAt = o.optLong("updatedAt", 0L),
        timeHhmm = o.optString("timeHhmm").takeIf(DateUtils::isMinuteTime)
    )

    private fun waterToJson(w: WaterLogEntity) = JSONObject().apply {
        put("id", w.id); put("date", w.date); put("amountMl", w.amountMl)
        put("drinkName", w.drinkName); put("caffeineMg", w.caffeineMg); put("createdAt", w.createdAt)
        // ⚠️ uid 必须进备份：恢复后 uid 变了的话，同一批记录在服务端会被当成新记录，
        // 下次同步就变成「本地一份 + 云端一份」的重复数据
        put("uid", w.uid); put("updatedAt", w.updatedAt)
    }

    // 三个新字段都带缺省值：v1/v2 老备份里没有它们，
    // 导入后应是「水、无咖啡因、无时间」，而不是空字符串或 0 点
    private fun waterFromJson(o: JSONObject) = WaterLogEntity(
        id = o.optLong("id"), date = o.optString("date"), amountMl = o.optInt("amountMl"),
        drinkName = o.optString("drinkName", "水"), caffeineMg = o.optInt("caffeineMg", 0),
        createdAt = o.optLong("createdAt", 0L),
        // 老备份没有这两个字段：uid 现生成一个（optString 的默认值会给 ""，
        // 直接传进去会顶掉实体默认值，所以这里必须显式判空），
        // updatedAt 给 0 = 最旧，让云端那份赢
        uid = o.optString("uid").takeIf { it.isNotBlank() } ?: newSyncId(),
        updatedAt = o.optLong("updatedAt", 0L)
    )

    private fun drinkShortcutToJson(s: DrinkShortcutEntity) = JSONObject().apply {
        put("id", s.id); put("slot", s.slot); put("name", s.name); put("volumeMl", s.volumeMl)
        put("caffeineMg", s.caffeineMg); put("sortOrder", s.sortOrder)
        put("isPreset", s.isPreset); put("createdAt", s.createdAt)
    }

    private fun drinkShortcutFromJson(o: JSONObject) = DrinkShortcutEntity(
        id = o.optLong("id"), slot = o.optInt("slot"), name = o.optString("name"),
        volumeMl = o.optInt("volumeMl"), caffeineMg = o.optInt("caffeineMg", 0),
        sortOrder = o.optInt("sortOrder"), isPreset = o.optBoolean("isPreset", false),
        createdAt = o.optLong("createdAt", 0L)
    )

    /**
     * 今日行程也进备份。
     *
     * 导出的是**整张表**（连 `hidden = 1` 的软删行一起）：那些行是「这一条已经被用户删过」
     * 的凭据，丢了的话导入后当天打开，被删的自动项会全部复活——用户会以为恢复备份
     * 把自己的删除操作一起回滚了。`refKey` 同样必须原样往返。
     */
    private fun agendaToJson(a: AgendaItemEntity) = JSONObject().apply {
        put("id", a.id); put("date", a.date); put("type", a.type)
        put("timeHhmm", a.timeHhmm); put("title", a.title); put("note", a.note)
        put("source", a.source); put("refKey", a.refKey)
        put("done", a.done); put("hidden", a.hidden)
        put("uid", a.uid); put("updatedAt", a.updatedAt)
    }

    private fun agendaFromJson(o: JSONObject) = AgendaItemEntity(
        id = o.optLong("id"), date = o.optString("date"), type = o.optString("type"),
        timeHhmm = o.optString("timeHhmm"), title = o.optString("title"),
        note = o.optString("note", ""), source = o.optString("source"),
        refKey = o.optString("refKey", ""), done = o.optInt("done"),
        hidden = o.optInt("hidden"),
        uid = o.optString("uid").takeIf { it.isNotBlank() } ?: newSyncId(),
        updatedAt = o.optLong("updatedAt", 0L)
    )

    private fun stoolToJson(s: StoolRecordEntity) = JSONObject().apply {
        put("id", s.id); put("date", s.date); put("colorCode", s.colorCode)
        put("shapeCode", s.shapeCode); put("timeHhmm", s.timeHhmm); put("createdAt", s.createdAt)
        put("uid", s.uid); put("updatedAt", s.updatedAt)
    }

    private fun stoolFromJson(o: JSONObject) = StoolRecordEntity(
        id = o.optLong("id"), date = o.optString("date"), colorCode = o.optString("colorCode"),
        shapeCode = o.optString("shapeCode"), timeHhmm = o.optString("timeHhmm"),
        createdAt = o.optLong("createdAt", 0L),
        uid = o.optString("uid").takeIf { it.isNotBlank() } ?: newSyncId(),
        updatedAt = o.optLong("updatedAt", 0L)
    )

    private fun gutAssessmentToJson(a: GutAssessmentEntity) = JSONObject().apply {
        put("id", a.id); put("date", a.date); put("score", a.score)
        put("levelCode", a.levelCode); put("createdAt", a.createdAt)
    }

    private fun gutAssessmentFromJson(o: JSONObject) = GutAssessmentEntity(
        id = o.optLong("id"), date = o.optString("date"), score = o.optInt("score"),
        levelCode = o.optString("levelCode"), createdAt = o.optLong("createdAt", 0L)
    )

    private fun intimacyToJson(r: IntimacyRecordEntity) = JSONObject().apply {
        put("id", r.id); put("date", r.date); put("protection", r.protection)
        put("durationCode", r.durationCode); put("feelingCode", r.feelingCode)
        put("note", r.note ?: JSONObject.NULL); put("createdAt", r.createdAt)
        put("uid", r.uid); put("updatedAt", r.updatedAt)
        put("tags", r.tags)
    }

    private fun intimacyFromJson(o: JSONObject) = IntimacyRecordEntity(
        id = o.optLong("id"), date = o.optString("date"), protection = o.optInt("protection", 0),
        durationCode = o.optString("durationCode"), feelingCode = o.optString("feelingCode"),
        note = if (o.isNull("note")) null else o.optString("note"),
        createdAt = o.optLong("createdAt", 0L),
        uid = o.optString("uid").takeIf { it.isNotBlank() } ?: newSyncId(),
        updatedAt = o.optLong("updatedAt", 0L),
        tags = o.optString("tags", "")
    )

    // ---- 周期记录 ----
    // 这三张表**没有** uid / updatedAt——它们不上传云端，所以这里也没有那两行。
    // ⚠️ 两张父表的 `id` 必须原样往返：`period_record_symptom` 的两个外键指着它们，
    // id 一变，所有症状关联就都指空了。

    private fun periodRecordToJson(r: PeriodRecordEntity) = JSONObject().apply {
        put("id", r.id); put("date", r.date); put("flowCode", r.flowCode)
        put("moodCode", r.moodCode ?: JSONObject.NULL)
        put("note", r.note ?: JSONObject.NULL)
        put("createdAt", r.createdAt)
    }

    private fun periodRecordFromJson(o: JSONObject) = PeriodRecordEntity(
        id = o.optLong("id"), date = o.optString("date"), flowCode = o.optString("flowCode"),
        moodCode = if (o.isNull("moodCode")) null else o.optString("moodCode"),
        note = if (o.isNull("note")) null else o.optString("note"),
        createdAt = o.optLong("createdAt", 0L)
    )

    private fun periodSymptomToJson(s: PeriodSymptomEntity) = JSONObject().apply {
        put("id", s.id); put("name", s.name); put("sortOrder", s.sortOrder)
        put("isPreset", s.isPreset); put("createdAt", s.createdAt)
    }

    private fun periodSymptomFromJson(o: JSONObject) = PeriodSymptomEntity(
        id = o.optLong("id"), name = o.optString("name"), sortOrder = o.optInt("sortOrder", 0),
        isPreset = o.optBoolean("isPreset", false), createdAt = o.optLong("createdAt", 0L)
    )

    private fun periodRecordSymptomToJson(rs: PeriodRecordSymptomEntity) = JSONObject().apply {
        put("recordId", rs.recordId); put("symptomId", rs.symptomId)
    }

    private fun periodRecordSymptomFromJson(o: JSONObject) = PeriodRecordSymptomEntity(
        recordId = o.optLong("recordId"), symptomId = o.optLong("symptomId")
    )

    private fun noteToJson(n: NoteEntity) = JSONObject().apply {
        put("id", n.id); put("date", n.date); put("content", n.content); put("createdAt", n.createdAt)
        put("uid", n.uid); put("updatedAt", n.updatedAt)   // 理由同 waterToJson
        // v39 新增的模板 / 心情 / 角色。写进备份是为了「换机后笔记长得一样」：
        // 不写的话导入回来全变成默认纸条，用户挑的模板和心情就白设了。
        put("templateId", n.templateId)
        put("moodLevel", n.moodLevel ?: JSONObject.NULL)
        put("mascotId", n.mascotId)
        put("colorId", n.colorId)
        put("photosJson", n.photosJson)
    }

    private fun noteFromJson(o: JSONObject) = NoteEntity(
        id = o.optLong("id"), date = o.optString("date"), content = o.optString("content"),
        createdAt = o.optLong("createdAt"),
        uid = o.optString("uid").takeIf { it.isNotBlank() } ?: newSyncId(),
        updatedAt = o.optLong("updatedAt", 0L),
        // ⚠️ 全部带兜底：v39 之前导出的备份里根本没有这三个键，
        // 那时必须按「模板 0 + 无心情」读，否则老备份会导入失败或者笔记串味。
        templateId = o.optInt("templateId", 0),
        moodLevel = if (o.isNull("moodLevel")) null else o.optInt("moodLevel"),
        mascotId = o.optInt("mascotId", 0),
        // 同 templateId：老备份里没有这个键，按 0（奶油）读
        colorId = o.optInt("colorId", 0),
        photosJson = o.optString("photosJson", "[]")
    )

    private fun recipeToJson(r: RecipeEntity) = JSONObject().apply {
        put("id", r.id); put("name", r.name); put("ingredients", r.ingredients)
        put("steps", r.steps); put("kcal", r.kcal)
        put("protein", r.protein); put("carb", r.carb); put("fat", r.fat)
        put("isFavorite", r.isFavorite); put("createdAt", r.createdAt)
        put("uid", r.uid); put("updatedAt", r.updatedAt)   // 理由同 waterToJson
    }

    private fun recipeFromJson(o: JSONObject) = RecipeEntity(
        id = o.optLong("id"), name = o.optString("name"), ingredients = o.optString("ingredients"),
        steps = o.optString("steps"), kcal = o.optInt("kcal"),
        protein = o.optDouble("protein").toFloat(), carb = o.optDouble("carb").toFloat(),
        fat = o.optDouble("fat").toFloat(),
        isFavorite = o.optBoolean("isFavorite"), createdAt = o.optLong("createdAt"),
        uid = o.optString("uid").takeIf { it.isNotBlank() } ?: newSyncId(),
        updatedAt = o.optLong("updatedAt", 0L)
    )

    private fun heightToJson(h: HeightRecordEntity) = JSONObject().apply {
        put("id", h.id); put("date", h.date); put("heightCm", h.heightCm)
    }

    private fun heightFromJson(o: JSONObject) = HeightRecordEntity(
        id = o.optLong("id"), date = o.optString("date"), heightCm = o.optDouble("heightCm").toFloat()
    )

    private fun sleepToJson(s: SleepRecordEntity) = JSONObject().apply {
        put("id", s.id); put("date", s.date); put("sleepTime", s.sleepTime)
        put("wakeTime", s.wakeTime); put("quality", s.quality); put("durationMinutes", s.durationMinutes)
        put("uid", s.uid); put("updatedAt", s.updatedAt)
    }

    private fun sleepFromJson(o: JSONObject) = SleepRecordEntity(
        id = o.optLong("id"), date = o.optString("date"), sleepTime = o.optString("sleepTime"),
        wakeTime = o.optString("wakeTime"), quality = o.optInt("quality"),
        durationMinutes = o.optInt("durationMinutes"),
        uid = o.optString("uid").takeIf { it.isNotBlank() } ?: newSyncId(),
        updatedAt = o.optLong("updatedAt", 0L)
    )

    private fun napToJson(n: SleepNapEntity) = JSONObject().apply {
        put("id", n.id); put("date", n.date); put("startTime", n.startTime)
        put("endTime", n.endTime); put("durationMinutes", n.durationMinutes)
        put("uid", n.uid); put("updatedAt", n.updatedAt)
    }

    private fun napFromJson(o: JSONObject) = SleepNapEntity(
        id = o.optLong("id"), date = o.optString("date"), startTime = o.optString("startTime"),
        endTime = o.optString("endTime"), durationMinutes = o.optInt("durationMinutes"),
        uid = o.optString("uid").takeIf { it.isNotBlank() } ?: newSyncId(),
        updatedAt = o.optLong("updatedAt", 0L)
    )

    private fun ingredientToJson(i: RecipeIngredientEntity) = JSONObject().apply {
        put("id", i.id); put("recipeId", i.recipeId); put("foodId", i.foodId); put("grams", i.grams)
    }

    private fun ingredientFromJson(o: JSONObject) = RecipeIngredientEntity(
        id = o.optLong("id"), recipeId = o.optLong("recipeId"), foodId = o.optLong("foodId"),
        grams = o.optDouble("grams").toFloat()
    )

    private fun favoriteToJson(f: FavoriteFoodEntity) = JSONObject().apply {
        put("id", f.id); put("name", f.name); put("defaultGrams", f.defaultGrams)
        put("calories", f.calories); put("protein", f.protein)
        put("carbs", f.carbs); put("fat", f.fat)
        put("useCount", f.useCount); put("lastUsedAt", f.lastUsedAt)
        // v42 新增：不写进备份的话，恢复之后「我的常吃」的餐次筛选会全空
        put("meal", f.meal)
        put("uid", f.uid); put("updatedAt", f.updatedAt)   // 理由同 waterToJson
    }

    private fun favoriteFromJson(o: JSONObject) = FavoriteFoodEntity(
        id = o.optLong("id"), name = o.optString("name"),
        defaultGrams = o.optDouble("defaultGrams").toFloat(),
        calories = o.optDouble("calories").toFloat(), protein = o.optDouble("protein").toFloat(),
        carbs = o.optDouble("carbs").toFloat(), fat = o.optDouble("fat").toFloat(),
        useCount = o.optInt("useCount"), lastUsedAt = o.optLong("lastUsedAt"),
        // 老备份里没有这个键 → 空串，和 v41 老数据一致
        meal = o.optString("meal"),
        uid = o.optString("uid").takeIf { it.isNotBlank() } ?: newSyncId(),
        updatedAt = o.optLong("updatedAt", 0L)
    )

    private fun feedbackToJson(f: DailyFeedbackEntity) = JSONObject().apply {
        put("date", f.date); put("feedbackText", f.feedbackText); put("generatedAt", f.generatedAt)
    }

    private fun aiAnalysisToJson(a: AiAnalysisEntity) = JSONObject().apply {
        put("cacheKey", a.cacheKey); put("text", a.text); put("generatedAt", a.generatedAt)
    }

    private fun aiAnalysisFromJson(o: JSONObject) = AiAnalysisEntity(
        cacheKey = o.optString("cacheKey"), text = o.optString("text"),
        generatedAt = o.optLong("generatedAt")
    )

    private fun scanFeedbackToJson(f: ScanFeedbackEntity) = JSONObject().apply {
        put("id", f.id); put("date", f.date); put("recognizedName", f.recognizedName)
        put("matchedName", f.matchedName ?: JSONObject.NULL)
        put("source", f.source); put("reason", f.reason)
        put("model", f.model ?: JSONObject.NULL)
        put("createdAt", f.createdAt)
    }

    private fun chatMessageToJson(m: ChatMessageEntity) = JSONObject().apply {
        put("id", m.id); put("role", m.role); put("text", m.text); put("createdAt", m.createdAt)
        put("draftJson", m.draftJson)
        put("uid", m.uid); put("updatedAt", m.updatedAt)   // 理由同 waterToJson
    }

    private fun gymCheckinToJson(g: GymCheckinEntity) = JSONObject().apply {
        put("date", g.date); put("createdAt", g.createdAt)
    }

    private fun gymCheckinFromJson(o: JSONObject) = GymCheckinEntity(
        date = o.optString("date"), createdAt = o.optLong("createdAt")
    )

    private fun chatMessageFromJson(o: JSONObject) = ChatMessageEntity(
        id = o.optLong("id"), role = o.optString("role"), text = o.optString("text"),
        createdAt = o.optLong("createdAt"),
        uid = o.optString("uid").takeIf { it.isNotBlank() } ?: newSyncId(),
        updatedAt = o.optLong("updatedAt", 0L),
        draftJson = o.optString("draftJson")
    )

    private fun scanFeedbackFromJson(o: JSONObject) = ScanFeedbackEntity(
        id = o.optLong("id"), date = o.optString("date"),
        recognizedName = o.optString("recognizedName"),
        matchedName = if (o.isNull("matchedName")) null else o.optString("matchedName"),
        source = o.optString("source"), reason = o.optString("reason"),
        model = if (o.isNull("model")) null else o.optString("model"),
        createdAt = o.optLong("createdAt")
    )

    private fun feedbackFromJson(o: JSONObject) = DailyFeedbackEntity(
        date = o.optString("date"), feedbackText = o.optString("feedbackText"),
        generatedAt = o.optLong("generatedAt")
    )

    private fun bloodSugarToJson(r: BloodSugarRecordEntity) = JSONObject().apply {
        put("id", r.id); put("date", r.date); put("timeHhmm", r.timeHhmm)
        put("slotCode", r.slotCode); put("valueMmol", r.valueMmol.toDouble())
        put("note", r.note); put("createdAt", r.createdAt)
        put("uid", r.uid); put("updatedAt", r.updatedAt)
    }

    private fun bloodSugarFromJson(o: JSONObject) = BloodSugarRecordEntity(
        id = o.optLong("id"), date = o.optString("date"), timeHhmm = o.optString("timeHhmm"),
        slotCode = o.optString("slotCode"), valueMmol = o.optDouble("valueMmol").toFloat(),
        note = o.optString("note"), createdAt = o.optLong("createdAt"),
        uid = o.optString("uid").takeIf { it.isNotBlank() } ?: newSyncId(),
        updatedAt = o.optLong("updatedAt", 0L)
    )

    private fun bloodPressureToJson(r: BloodPressureRecordEntity) = JSONObject().apply {
        put("id", r.id); put("date", r.date); put("timeHhmm", r.timeHhmm)
        put("systolic", r.systolic); put("diastolic", r.diastolic)
        put("heartRate", r.heartRate ?: JSONObject.NULL)
        put("periodCode", r.periodCode); put("arm", r.arm)
        put("note", r.note); put("createdAt", r.createdAt)
        put("uid", r.uid); put("updatedAt", r.updatedAt)
    }

    private fun bloodPressureFromJson(o: JSONObject) = BloodPressureRecordEntity(
        id = o.optLong("id"), date = o.optString("date"), timeHhmm = o.optString("timeHhmm"),
        systolic = o.optInt("systolic"), diastolic = o.optInt("diastolic"),
        heartRate = if (o.isNull("heartRate")) null else o.optInt("heartRate"),
        periodCode = o.optString("periodCode", "morning"), arm = o.optString("arm", "left"),
        note = o.optString("note"), createdAt = o.optLong("createdAt"),
        uid = o.optString("uid").takeIf { it.isNotBlank() } ?: newSyncId(),
        updatedAt = o.optLong("updatedAt", 0L)
    )

    private fun medicalExamToJson(r: MedicalExamRecordEntity) = JSONObject().apply {
        put("id", r.id); put("date", r.date); put("title", r.title)
        put("hospital", r.hospital); put("category", r.category)
        put("imagePath", r.imagePath); put("summary", r.summary)
        put("itemsJson", r.itemsJson); put("abnormalCount", r.abnormalCount)
        put("note", r.note); put("createdAt", r.createdAt)
        put("uid", r.uid); put("updatedAt", r.updatedAt)
    }

    private fun medicalExamFromJson(o: JSONObject) = MedicalExamRecordEntity(
        id = o.optLong("id"), date = o.optString("date"), title = o.optString("title"),
        hospital = o.optString("hospital"), category = o.optString("category", "general"),
        imagePath = o.optString("imagePath"), summary = o.optString("summary"),
        itemsJson = o.optString("itemsJson", "[]"), abnormalCount = o.optInt("abnormalCount", 0),
        note = o.optString("note"), createdAt = o.optLong("createdAt"),
        uid = o.optString("uid").takeIf { it.isNotBlank() } ?: newSyncId(),
        updatedAt = o.optLong("updatedAt", 0L)
    )
}
