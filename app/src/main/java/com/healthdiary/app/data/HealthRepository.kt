package com.healthdiary.app.data

import com.healthdiary.app.data.entity.AgendaTaskEntity
import com.healthdiary.app.data.entity.MedicineEntity
import com.healthdiary.app.data.entity.MedicineLogEntity
import com.healthdiary.app.data.entity.AgendaReminderEntity
import java.time.LocalDate

import androidx.room.withTransaction
import com.healthdiary.app.data.dao.AiAnalysisDao
import com.healthdiary.app.data.dao.BodyDao
import com.healthdiary.app.data.dao.BloodPressureDao
import com.healthdiary.app.data.dao.BloodSugarDao
import com.healthdiary.app.data.dao.MedicalExamDao
import com.healthdiary.app.data.dao.ChatMessageDao
import com.healthdiary.app.data.dao.GymCheckinDao
import com.healthdiary.app.data.dao.PlannedMealDao
import com.healthdiary.app.data.dao.ScanFeedbackDao
import com.healthdiary.app.data.dao.CheckinDao
import com.healthdiary.app.data.dao.DayCardDao
import com.healthdiary.app.data.dao.DailyFeedbackDao
import com.healthdiary.app.data.dao.ExerciseDao
import com.healthdiary.app.data.dao.ExercisePlanDao
import com.healthdiary.app.data.dao.ExpenseCategoryDao
import com.healthdiary.app.data.dao.ExpenseDao
import com.healthdiary.app.data.dao.FavoriteFoodDao
import com.healthdiary.app.data.dao.FoodBookDao
import com.healthdiary.app.data.dao.FoodDao
import com.healthdiary.app.data.dao.FoodOverrideDao
import com.healthdiary.app.data.dao.FoodRecordDao
import com.healthdiary.app.data.dao.HeightDao
import com.healthdiary.app.data.dao.NoteDao
import com.healthdiary.app.data.dao.ProfileDao
import com.healthdiary.app.data.dao.RecipeDao
import com.healthdiary.app.data.dao.RecipeIngredientDao
import com.healthdiary.app.data.dao.SleepDao
import com.healthdiary.app.data.dao.SleepNapDao
import com.healthdiary.app.data.dao.StickerPlacementDao
import com.healthdiary.app.data.dao.WaterDao
import com.healthdiary.app.data.dao.DrinkShortcutDao
import com.healthdiary.app.data.dao.StoolDao
import com.healthdiary.app.data.dao.GutAssessmentDao
import com.healthdiary.app.data.dao.IntimacyDao
import com.healthdiary.app.data.dao.PeriodRecordDao
import com.healthdiary.app.data.dao.PeriodRecordSymptomDao
import com.healthdiary.app.data.dao.PeriodSymptomDao
import com.healthdiary.app.data.dao.SyncTombstoneDao
import com.healthdiary.app.data.dao.AgendaItemDao
import com.healthdiary.app.data.dao.AgendaReminderDao
import com.healthdiary.app.data.entity.AgendaItemEntity
import com.healthdiary.app.data.entity.BodyRecordEntity
import com.healthdiary.app.data.entity.BloodPressureRecordEntity
import com.healthdiary.app.data.entity.BloodSugarRecordEntity
import com.healthdiary.app.data.entity.MedicalExamRecordEntity
import com.healthdiary.app.data.entity.bodyRecordOrder
import com.healthdiary.app.data.entity.CategoryIcons
import com.healthdiary.app.data.entity.ChatMessageEntity
import com.healthdiary.app.data.entity.CheckinRecordEntity
import com.healthdiary.app.data.entity.ExercisePlanEntity
import com.healthdiary.app.data.entity.ExerciseRecordEntity
import com.healthdiary.app.data.entity.ExpenseCategoryEntity
import com.healthdiary.app.data.entity.PlannedMealEntity
import com.healthdiary.app.data.entity.MealPlanTargetEntity
import com.healthdiary.app.data.entity.ExpenseEntryEntity
import com.healthdiary.app.data.entity.FoodBookEntity
import com.healthdiary.app.data.entity.defaultDrinkShortcuts
import com.healthdiary.app.data.entity.FavoriteFoodEntity
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.data.entity.HeightRecordEntity
import com.healthdiary.app.data.entity.IntimacyRecordEntity
import com.healthdiary.app.data.entity.NoteEntity
import com.healthdiary.app.data.entity.PeriodRecordEntity
import com.healthdiary.app.data.entity.PeriodRecordSymptomEntity
import com.healthdiary.app.data.entity.defaultPeriodSymptoms
import com.healthdiary.app.data.entity.ProfileEntity
import com.healthdiary.app.data.entity.RecipeEntity
import com.healthdiary.app.data.entity.RecipeIngredientEntity
import com.healthdiary.app.data.entity.StickerPlacementEntity
import com.healthdiary.app.data.entity.SleepNapEntity
import com.healthdiary.app.data.entity.SleepRecordEntity
import com.healthdiary.app.data.entity.StoolRecordEntity
import com.healthdiary.app.data.entity.SyncTombstoneEntity
import com.healthdiary.app.data.entity.WaterLogEntity
import com.healthdiary.app.data.sync.SyncModule
import com.healthdiary.app.data.sync.nowMs
import com.healthdiary.app.util.AgendaKind
import com.healthdiary.app.util.AgendaPlan
import com.healthdiary.app.util.AgendaSeed
import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.GymStreak
import com.healthdiary.app.util.recommend.workoutDates
import com.healthdiary.app.util.recommend.workoutStatsOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class BodyMeasurementPatch(
    val recordId: Long,
    val recordUid: String,
    val bodyFatPct: Float?,
    val chestCm: Float?,
    val waistCm: Float?
)

/** 数据仓库：暴露全部 DAO，并提供种子数据初始化、当前身高体重解析与整库清理 */
class HealthRepository(
    private val db: AppDatabase,
    private val editAllowed: () -> Boolean = { true }
) {
    /** Checked at user save boundaries, including pages that bypass shared buttons. */
    fun canEditRecords(): Boolean {
        if (editAllowed()) return true
        com.healthdiary.app.ui.components.showCannotEdit()
        return false
    }

    fun requireEditableRecords() {
        check(canEditRecords()) { "暂时无法编辑 · 请重新打开页面" }
    }


    val profileDao: ProfileDao = db.profileDao()
    val foodDao: FoodDao = db.foodDao()
    val foodBookDao: FoodBookDao = db.foodBookDao()
    val foodRecordDao: FoodRecordDao = db.foodRecordDao()
    val foodOverrideDao: FoodOverrideDao = db.foodOverrideDao()
    val dayCardDao: DayCardDao = db.dayCardDao()
    val expenseDao: ExpenseDao = db.expenseDao()
    val expenseCategoryDao: ExpenseCategoryDao = db.expenseCategoryDao()
    val aiAnalysisDao: AiAnalysisDao = db.aiAnalysisDao()
    val scanFeedbackDao: ScanFeedbackDao = db.scanFeedbackDao()
    val chatMessageDao: ChatMessageDao = db.chatMessageDao()
    val gymCheckinDao: GymCheckinDao = db.gymCheckinDao()
    val exerciseDao: ExerciseDao = db.exerciseDao()
    val exercisePlanDao: ExercisePlanDao = db.exercisePlanDao()
    val bodyDao: BodyDao = db.bodyDao()
    val bloodSugarDao: BloodSugarDao = db.bloodSugarDao()
    val bloodPressureDao: BloodPressureDao = db.bloodPressureDao()
    val medicalExamDao: MedicalExamDao = db.medicalExamDao()
    val heightDao: HeightDao = db.heightDao()
    val waterDao: WaterDao = db.waterDao()
    val sleepDao: SleepDao = db.sleepDao()
    val sleepNapDao: SleepNapDao = db.sleepNapDao()
    val stickerPlacementDao: StickerPlacementDao = db.stickerPlacementDao()
    val noteDao: NoteDao = db.noteDao()
    val studyDao = db.studyDao()
    val recipeDao: RecipeDao = db.recipeDao()
    val recipeIngredientDao: RecipeIngredientDao = db.recipeIngredientDao()
    val favoriteFoodDao: FavoriteFoodDao = db.favoriteFoodDao()
    val dailyFeedbackDao: DailyFeedbackDao = db.dailyFeedbackDao()
    val checkinDao: CheckinDao = db.checkinDao()
    val drinkShortcutDao: DrinkShortcutDao = db.drinkShortcutDao()
    val stoolDao: StoolDao = db.stoolDao()
    val gutAssessmentDao: GutAssessmentDao = db.gutAssessmentDao()
    val intimacyDao: IntimacyDao = db.intimacyDao()
    val periodRecordDao: PeriodRecordDao = db.periodRecordDao()
    val periodSymptomDao: PeriodSymptomDao = db.periodSymptomDao()
    val periodRecordSymptomDao: PeriodRecordSymptomDao = db.periodRecordSymptomDao()
    val syncTombstoneDao: SyncTombstoneDao = db.syncTombstoneDao()
    val agendaItemDao: AgendaItemDao = db.agendaItemDao()

    /** 逐条行程提醒的设置。**调度器观察它，用户改一条就重排一次** */
    val agendaReminderDao: AgendaReminderDao = db.agendaReminderDao()
    val agendaTaskDao = db.agendaTaskDao()

    /** 食谱方案套用后的「计划餐」（还没吃的那一份）。见 [PlannedMealEntity] */
    val plannedMealDao: PlannedMealDao = db.plannedMealDao()
    val mealPlanTargetDao = db.mealPlanTargetDao()

    // ----------------------------------------------------------------------
    // 同步相关的写入口
    //
    // 这三张表的删除**必须**走下面这几个方法，不能直接调 DAO 的 delete——
    // 直接删的话本地是干净了，但云端不知道，另一台设备下次同步会把记录当"新数据"传回来，
    // 用户看到的是「删掉的东西自己长回来了」。墓碑就是那次删除的凭证。
    // ----------------------------------------------------------------------

    /** 记下一条删除。用 [SyncModule.wire] 存模块名，和服务端协议保持一致 */
    private suspend fun markDeleted(module: SyncModule, uid: String) {
        if (uid.isBlank()) return   // 迁移前的老数据理论上都有 uid；空值直接跳过，别写一条谁都匹配不上的墓碑
        syncTombstoneDao.mark(SyncTombstoneEntity(module = module.wire, uid = uid, deletedAt = nowMs()))
    }

    /**
     * 删一条喝水记录（同时写墓碑）。
     *
     * ⚠️ 如果以后做了「删掉 → Snackbar 撤销 → 把同一条插回来」这种交互，
     * 插回来之后必须调 `syncTombstoneDao.clear(module, uid)` 把墓碑清掉：
     * 记录回到本地了、墓碑还留着的话，下次上传会告诉服务端「这条被删了」，
     * 服务端标删 → 再同步回来本地又删一次，用户看到的是「撤销根本不生效」。
     * （现在喝水页的「撤销一次」是纯删除、不会插回来，所以没有这个问题。）
     */
    suspend fun deleteWater(record: WaterLogEntity) {
        requireEditableRecords()
        db.withTransaction {
            markDeleted(SyncModule.WATER, record.uid)
            waterDao.delete(record)
        }
    }

    /** 删一条便便记录（同时写墓碑） */
    suspend fun deleteStool(record: StoolRecordEntity) {
        requireEditableRecords()
        db.withTransaction {
            markDeleted(SyncModule.STOOL, record.uid)
            stoolDao.delete(record)
        }
    }

    /**
     * 写回一条身体记录。**只给「撤销删除」用**：实体里带着原来的 uid，
     * 所以插回去就是同一行，不会变成新的一条；墓碑也一并被覆盖。
     */
    suspend fun restoreBody(record: BodyRecordEntity) {
        requireEditableRecords()
        db.withTransaction {
            syncTombstoneDao.unmark(SyncModule.BODY.wire, record.uid)
            bodyDao.insert(record)
        }
    }

    internal suspend fun saveBodyMeasurements(updates: List<BodyMeasurementPatch>, newRecord: BodyRecordEntity?) {
        requireEditableRecords()
        db.withTransaction {
            val updatedAt = nowMs()
            updates.forEach { patch ->
                check(bodyDao.updateMeasurements(
                    patch.recordId, patch.recordUid, patch.bodyFatPct, patch.chestCm, patch.waistCm, updatedAt
                ) == 1) { "原记录已变化，请重新打开后再编辑" }
            }
            newRecord?.let { bodyDao.insert(it) }
        }
    }

    /** 删一条身体数据（同时写墓碑） */
    suspend fun deleteBody(record: BodyRecordEntity) {
        requireEditableRecords()
        db.withTransaction {
            markDeleted(SyncModule.BODY, record.uid)
            bodyDao.delete(record)
        }
    }

    /** 删一条饮食记录（同时写墓碑） */
    suspend fun deleteFood(record: FoodRecordEntity) {
        requireEditableRecords()
        db.withTransaction {
            markDeleted(SyncModule.FOOD, record.uid)
            foodRecordDao.delete(record)
        }
    }

    /**
     * 改一条饮食记录（目前只有「已添加」面板里加减份量会走）。
     *
     * ⚠️ **必须盖 `updatedAt`**：同步按它做「新的覆盖旧的」。不盖的话本机改的克数
     * 传上去会被云端那份旧的顶回来 —— 表现是「改完退出去再进来又变回去了」。
     */
    suspend fun updateFood(record: FoodRecordEntity, editLinkedExpense: Boolean = false) {
        requireEditableRecords()
        db.withTransaction {
            check(foodRecordDao.byId(record.id)?.uid == record.uid) { "这条记录已不存在，请刷新后重试" }
            val linked = expenseDao.byUid("food-expense-${record.uid}")
            if (editLinkedExpense) {
                check(linked != null) { "关联开销已变化，请重新打开记录" }
                val amount = record.price
                require(amount != null && amount.isFinite() && amount > 0) { "关联开销金额需大于 0；移除开销请在开销页操作" }
                expenseDao.update(linked.copy(amount = amount, category = record.expenseCategory,
                    date = record.date, updatedAt = nowMs()))
            } else check(linked == null || record.price == null) { "这条记录已有关联开销，请重新打开后修改金额" }
            foodRecordDao.update(record.copy(price = if (linked != null) null else record.price, updatedAt = nowMs()))
        }
    }

    /** 删一条运动记录（同时写墓碑） */
    suspend fun deleteExercise(record: ExerciseRecordEntity) {
        requireEditableRecords()
        db.withTransaction {
            markDeleted(SyncModule.EXERCISE, record.uid)
            exerciseDao.deleteRecord(record)
        }
    }

    /**
     * 按来源批量删运动记录（同时写墓碑）。
     *
     * 「拍照记数据」每次保存前会清掉今天由它自己写下的那几笔再重算，
     * 这里必须逐条留墓碑——批量 `DELETE FROM ...` 走的是 DAO，
     * 云端不知道这些记录没了，下次同步会原样送回来。
     */
    suspend fun deleteExercisesBySource(source: String, from: String, to: String) {
        requireEditableRecords()
        db.withTransaction {
            exerciseDao.byRange(from, to).filter { it.source == source }.forEach { record ->
                markDeleted(SyncModule.EXERCISE, record.uid)
                exerciseDao.deleteRecord(record)
            }
        }
    }

    /** 删一条睡眠记录（同时写墓碑） */
    suspend fun deleteSleep(record: SleepRecordEntity) {
        requireEditableRecords()
        db.withTransaction {
            markDeleted(SyncModule.SLEEP, record.uid)
            sleepDao.delete(record)
        }
    }

    /** 删一条小睡记录（同时写墓碑） */
    suspend fun deleteNap(record: SleepNapEntity) {
        requireEditableRecords()
        db.withTransaction {
            markDeleted(SyncModule.NAP, record.uid)
            sleepNapDao.delete(record)
        }
    }

    /** 删一条亲密记录（同时写墓碑） */
    suspend fun deleteIntimacy(record: IntimacyRecordEntity) {
        requireEditableRecords()
        db.withTransaction {
            markDeleted(SyncModule.INTIMACY, record.uid)
            intimacyDao.delete(record)
        }
    }

    /**
     * 删一整份运动计划（连同条目与打卡记录，同时写墓碑）。
     *
     * 计划的同步单元是**一整个计划**，所以墓碑打在 `plan.uid` 上即可——
     * 对端拉到这条 `deleted:true` 会把整份计划连同子行一起删掉，
     * 不用（也不该）给条目和打卡记录单独写墓碑。
     */
    suspend fun deletePlan(plan: ExercisePlanEntity) {
        requireEditableRecords()
        db.withTransaction {
            markDeleted(SyncModule.PLAN, plan.uid)
            exercisePlanDao.deletePlan(plan)   // 条目级联删除
        }
    }


    /** 当前身高/体重（响应式）：最新记录优先，其次档案基线 */
    val currentMetrics: Flow<BodyMetrics> =
        combine(profileDao.observe(), heightDao.observeAll(), bodyDao.observeAll()) { p, heights, weights ->
            resolveMetrics(p, heights, weights)
        }

    /** 一次取当前身高/体重（挂起） */
    suspend fun currentMetricsOnce(): BodyMetrics =
        resolveMetrics(profileDao.get(), heightDao.getAllAsc(), bodyDao.getAllAsc())

    private fun resolveMetrics(
        p: ProfileEntity?,
        heights: List<HeightRecordEntity>,
        weights: List<BodyRecordEntity>
    ): BodyMetrics {
        // 身高按日期和录入顺序，体重优先按称重时间。
        val latestHeight = heights.maxWithOrNull(compareBy({ it.date }, { it.id }))?.heightCm
        val latestWeight = weights.maxWithOrNull(bodyRecordOrder)?.weightKg
        return BodyMetrics(
            heightCm = latestHeight?.takeIf { it > 0f } ?: p?.heightCm ?: 0f,
            weightKg = latestWeight?.takeIf { it > 0f } ?: p?.weightKg ?: 0f
        )
    }

    /** 初始化内置食物库，并给已有数据库补齐新版运动模板。 */
    suspend fun seedIfEmpty() {
        if (foodDao.count() == 0) {
            db.withTransaction { SeedData.foods.forEach { foodDao.insert(it) } }
        }
        db.withTransaction {
            val builtInNames = exerciseDao.getAllTemplates().filterNot { it.isCustom }.mapTo(mutableSetOf()) { it.name }
            val missing = SeedData.exercises.filterNot { it.name in builtInNames }
            if (missing.isNotEmpty()) exerciseDao.insertAllTemplates(missing)
        }
    }

    /**
     * 内置食物库补齐（幂等）：按名字查缺补漏。
     *
     * 为什么必须有这一步：[seedIfEmpty] 是 `count() == 0` 才灌，
     * **已装机用户永远拿不到后续版本新增的内置食物**——库里只要有一条，新条目就再也进不来。
     *
     * 为什么按名字补齐、而不是记一个「种子版本号」：版本号要额外存进 DataStore，
     * 而它会在三条路径上和 food 表的真实内容脱节——①「重置全部数据」清表但不清 DataStore，
     * 版本号停在新值、食物库再也回不来（今天靠 `count()==0` 反而能自愈，加版本号是**引入回归**）；
     * ②备份导入会整表 `clearAll() + insertAll()`，表内容回退而版本号不回退；
     * ③还得同步 `SettingsViewModel`。按名字补齐没有这些坑，代价只是每次启动多一次 `getAll()`。
     *
     * 已有的行原样保留（含用户自定义食物），同名不再插入，所以重复调用无副作用。
     */
    suspend fun seedMissingBuiltInFoods() {
        val existing = foodDao.getAll().mapTo(HashSet()) { it.name }
        val missing = SeedData.foods.filterNot { it.name in existing }
        if (missing.isEmpty()) return
        db.withTransaction { missing.forEach { foodDao.insert(it) } }
    }

    /** User recipes and legacy presets the user explicitly saved or edited. */
    fun observePersonalRecipes(): Flow<List<RecipeEntity>> =
        recipeDao.observeAll().map { recipes -> recipes.filterNot(SeedData::isUntouchedRecipePreset) }

    /**
     * 保存档案。身高/体重不再作为永久固定值：
     * 与当前记录不同时写为当日记录（身高→height_record，体重→body_record），否则仅更新档案其余字段。
     */
    suspend fun saveProfileWithMetrics(profile: ProfileEntity, enteredHeightCm: Float, enteredWeightKg: Float) {
        requireEditableRecords()
        val cur = currentMetricsOnce()
        db.withTransaction {
            if (enteredHeightCm > 0f && abs(enteredHeightCm - cur.heightCm) > 0.01f) {
                heightDao.insert(HeightRecordEntity(date = DateUtils.today(), heightCm = enteredHeightCm))
            }
            if (enteredWeightKg > 0f && abs(enteredWeightKg - cur.weightKg) > 0.01f) {
                bodyDao.insert(BodyRecordEntity(date = DateUtils.today(), weightKg = enteredWeightKg, timeHhmm = DateUtils.currentTime()))
            }
            // 盖同步时间戳：不盖的话改完档案的 updatedAt 还是建档那一刻，同步时会输给云端那份旧档案
            profileDao.insert(profile.copy(updatedAt = nowMs()))
        }
    }

    // ---------- 常吃收藏 ----------

    /**
     * 收藏食物（同名去重）：name 已存在则更新份量与营养快照（保留 useCount），否则新建。
     * 营养值对应 defaultGrams 一整份。
     */
    suspend fun upsertFavorite(
        name: String,
        defaultGrams: Float,
        calories: Float,
        protein: Float,
        carbs: Float,
        fat: Float,
        refreshLastUsed: Boolean,
        /** 收进常吃时那一餐。空串 = 不知道，保留已有的值 */
        meal: String = ""
    ) {
        db.withTransaction {
            val now = if (refreshLastUsed) DateUtils.nowMillis() else 0L
            val existing = favoriteFoodDao.byName(name)
            if (existing != null) {
                favoriteFoodDao.update(
                    existing.copy(
                        defaultGrams = defaultGrams,
                        calories = calories,
                        protein = protein,
                        carbs = carbs,
                        fat = fat,
                        lastUsedAt = if (refreshLastUsed) now else existing.lastUsedAt,
                        // ⚠️ **只在带进来一个真餐次时才覆盖**：取消收藏再收藏、或从
                        // 「不知道餐次」的入口进来时，不能把已经知道的餐次擦成空串
                        meal = meal.ifBlank { existing.meal },
                        // 改收藏也是「改」，要盖时间戳，否则这份新营养快照同步不出去
                        updatedAt = nowMs()
                    )
                )
            } else {
                favoriteFoodDao.insert(
                    FavoriteFoodEntity(
                        name = name,
                        defaultGrams = defaultGrams,
                        calories = calories,
                        protein = protein,
                        carbs = carbs,
                        fat = fat,
                        useCount = 0,
                        lastUsedAt = if (refreshLastUsed) now else 0L,
                        meal = meal
                    )
                )
            }
        }
    }

    /** 从常吃加入成功后：使用次数 +1 并刷新最近使用时间 */
    suspend fun touchFavorite(entry: FavoriteFoodEntity) {
        db.withTransaction {
            favoriteFoodDao.update(
                entry.copy(
                    useCount = entry.useCount + 1,
                    lastUsedAt = DateUtils.nowMillis(),
                    updatedAt = nowMs()
                )
            )
        }
    }

    // ---------- 同步用的「带时间戳的修改」 ----------
    //
    // Room 的 `@Update` 会把传入实体**原样**写回，`updatedAt` 不会自己变。
    // 于是「改一条记录」如果不显式盖时间戳，它的 updatedAt 还停在创建那一刻——
    // 同步时服务端那份同时间的旧版本会被判成「不比本地旧」，改动永远传不出去。
    // 下面这几个方法就是为了堵这个口子，改这几张表请走它们。

    /** 改一条笔记（盖时间戳） */
    suspend fun updateNote(note: NoteEntity) {
        requireEditableRecords()
        noteDao.update(note.copy(updatedAt = nowMs()))
    }

    suspend fun appendDailyNoteAttachment(date: String, templateId: Int, extend: (NoteEntity) -> String): Long = db.withTransaction {
        requireEditableRecords()
        val existing = noteDao.latestOn(date)
        val now = nowMs()
        val note = existing ?: NoteEntity(date = date, content = "", createdAt = now, templateId = templateId)
        val updated = note.copy(
            templateId = if (note.templateId == 0 && note.content.isBlank()) templateId else note.templateId,
            photosJson = extend(note),
            updatedAt = now
        )
        if (existing == null) noteDao.insert(updated) else {
            noteDao.update(updated)
            updated.id
        }
    }

    /** 改一份菜谱（盖时间戳）。配料子表由调用方在同一个事务里处理 */
    /** Persist the recipe and its ingredient rows atomically, preserving identity on edits. */
    suspend fun saveRecipeWithIngredients(recipe: RecipeEntity, ingredients: List<RecipeIngredientEntity>): Long = db.withTransaction {
        requireEditableRecords()
        val saved = recipe.copy(updatedAt = nowMs())
        val id = if (saved.id == 0L) recipeDao.insert(saved) else {
            check(recipeDao.getAll().any { it.id == saved.id }) { "recipe removed" }
            recipeDao.update(saved)
            recipeIngredientDao.clearForRecipe(saved.id)
            saved.id
        }
        recipeIngredientDao.insertAll(ingredients.map { it.copy(id = 0L, recipeId = id) })
        id
    }

    suspend fun updateIntimacy(record: IntimacyRecordEntity, photoChanged: Boolean = false, photo: ByteArray? = null) {
        requireEditableRecords()
        db.withTransaction {
            intimacyDao.update(record.copy(updatedAt = nowMs()))
            if (photoChanged) {
                if (photo == null) intimacyDao.removePhoto(record.id)
                else intimacyDao.putPhoto(com.healthdiary.app.data.entity.IntimacyPhoto(record.id, photo))
            }
        }
    }

    suspend fun updateRecipe(recipe: RecipeEntity) {
        requireEditableRecords()
        recipeDao.update(recipe.copy(updatedAt = nowMs()))
    }

    /** 改一条手动开销（盖时间戳） */
    suspend fun updateExpense(entry: ExpenseEntryEntity) {
        requireEditableRecords()
        expenseDao.update(entry.copy(updatedAt = nowMs()))
    }

    /** Do not let an editor opened before a refund overwrite the newly reduced amount. */
    suspend fun updateExpenseIfUnchanged(original: ExpenseEntryEntity, entry: ExpenseEntryEntity) = db.withTransaction {
        requireEditableRecords()
        check(expenseDao.byId(original.id) == original) { "这笔账刚被更新或退款，请重新打开后再保存" }
        expenseDao.update(entry.copy(updatedAt = nowMs()))
    }

    // ---------- 收藏 / 文本 / 配置类模块的删除 ----------
    //
    // 和上面 deleteWater 那三个是同一个道理：**删除必须留墓碑**，
    // 否则本地删干净了、云端还留着，下次同步原样送回来（用户看到「删了又回来」）。

    /** 删一条食物本条目（同时写墓碑） */
    suspend fun deleteFoodBook(entry: FoodBookEntity) {
        requireEditableRecords()
        db.withTransaction {
            markDeleted(SyncModule.FOOD_BOOK, entry.uid)
            foodBookDao.delete(entry)
        }
    }

    /** 删一条常吃收藏（同时写墓碑） */
    suspend fun deleteFavorite(entry: FavoriteFoodEntity) {
        requireEditableRecords()
        db.withTransaction {
            markDeleted(SyncModule.FAVORITE, entry.uid)
            favoriteFoodDao.delete(entry)
        }
    }

    /** 删一条笔记（同时写墓碑） */
    suspend fun deleteNote(note: NoteEntity) {
        requireEditableRecords()
        db.withTransaction {
            markDeleted(SyncModule.NOTE, note.uid)
            noteDao.delete(note)
        }
    }

    /** 撤销删除一条笔记：插回、盖新时间戳、抹掉墓碑，三件事缺一不可，理由同 [restoreExpense] */
    suspend fun restoreNote(note: NoteEntity) {
        requireEditableRecords()
        db.withTransaction {
            noteDao.insert(note.copy(updatedAt = nowMs()))
            syncTombstoneDao.clear(SyncModule.NOTE.wire, note.uid)
        }
    }

    /** 删一条手动开销（同时写墓碑） */
    suspend fun deleteExpense(entry: ExpenseEntryEntity) {
        requireEditableRecords()
        db.withTransaction {
            markDeleted(SyncModule.EXPENSE, entry.uid)
            expenseDao.delete(entry)
        }
    }

    /**
     * 撤销删除一笔开销：把**原来那条**插回去（id/uid/内容不变），并把墓碑抹掉。
     *
     * 两个地方缺一不可，少任何一个都会「撤销不生效」：
     * ① 抹墓碑——留着的话下次上传会告诉服务端「这条被删了」。
     * ② **盖新时间戳**——服务端的 upsert 条件是
     *    `excluded.updated_at >= sync_record.updated_at`，撤销回来的记录若还用原时间戳，
     *    就会输给刚传上去的墓碑（墓碑时间是删除那一刻），服务端保持 deleted=1，
     *    下次同步又把它删掉一次。盖成"现在"才赢得过墓碑。
     */
    /** Save a linked food expense independently so every accounting field remains editable. */
    suspend fun saveLinkedFoodExpense(foodId: Long, entry: ExpenseEntryEntity) {
        requireEditableRecords()
        db.withTransaction {
            val food = foodRecordDao.byId(foodId) ?: error("饮食记录已不存在")
            val uid = "food-expense-${food.uid}"
            val existing = expenseDao.byUid(uid)
            if (existing == null) expenseDao.insert(entry.copy(id = 0, uid = uid, updatedAt = nowMs()))
            else expenseDao.update(entry.copy(id = existing.id, uid = uid, updatedAt = nowMs()))
            foodRecordDao.update(food.copy(price = null, updatedAt = nowMs()))
        }
    }

    suspend fun clearFoodExpense(original: FoodRecordEntity) = db.withTransaction {
        requireEditableRecords()
        val current = foodRecordDao.byId(original.id)
        check(current != null && current.uid == original.uid && current.price == original.price &&
            expenseDao.byUid("food-expense-${original.uid}") == null) { "这笔开销已变化，请重新打开后再删除" }
        foodRecordDao.update(current.copy(price = null, updatedAt = nowMs()))
    }

    suspend fun restoreExpense(entry: ExpenseEntryEntity) {
        requireEditableRecords()
        db.withTransaction {
            expenseDao.insert(entry.copy(updatedAt = nowMs()))
            syncTombstoneDao.clear(SyncModule.EXPENSE.wire, entry.uid)
        }
    }

    /** 删一条贴纸日历放置（同时写墓碑） */
    suspend fun deleteStickerPlacement(entry: StickerPlacementEntity) {
        requireEditableRecords()
        db.withTransaction {
            markDeleted(SyncModule.STICKER, entry.uid)
            stickerPlacementDao.delete(entry)
        }
    }

    /** 撤销删除一条贴纸放置：插回、盖新时间戳、抹掉墓碑，三件事缺一不可，理由同 [restoreExpense] */
    suspend fun restoreStickerPlacement(entry: StickerPlacementEntity) {
        requireEditableRecords()
        db.withTransaction {
            stickerPlacementDao.insert(entry.copy(updatedAt = nowMs()))
            syncTombstoneDao.clear(SyncModule.STICKER.wire, entry.uid)
        }
    }

    /** 删一份菜谱（配料随外键级联删除，同时写墓碑） */
    suspend fun deleteRecipe(recipe: RecipeEntity) {
        requireEditableRecords()
        db.withTransaction {
            markDeleted(SyncModule.RECIPE, recipe.uid)
            recipeDao.delete(recipe)
        }
    }

    /** Remove selected messages and record their deletions for sync in a single transaction. */
    suspend fun deleteChatMessages(uids: Set<String>) {
        requireEditableRecords()
        db.withTransaction {
            for (uid in uids) {
                val message = chatMessageDao.byUid(uid) ?: continue
                markDeleted(SyncModule.CHAT, uid)
                chatMessageDao.delete(message)
            }
        }
    }

    // ---------- 连续打卡 ----------

    /**
     * 写入一条饮食记录并返回自增 id。
     * 若这是某天首条记录，先维护当天打卡（昨天有记录则 streak=昨日+1，否则 1）。
     *
     * **「添加时间」在这里统一盖章**，不在 7 个调用点各盖一次：调用点散落在手动录入、
     * 菜谱、拍照识别、常吃、食物本、贴纸六个模块，漏一个就有一条记录永远没有时间，
     * 而且不报错。已经带了非 0 时间的（备份恢复）原样保留。
     */
    /** Atomic scan save: a failed item cannot leave half a meal and cause duplicates on retry. */
    suspend fun recordScanMeal(records: List<FoodRecordEntity>, favorites: Set<Int>,
                               card: com.healthdiary.app.data.entity.DayCardEntity?,
                               photoCategories: List<String?> = emptyList(),
                               saveRecords: Boolean = true): Unit = db.withTransaction {
        requireEditableRecords()
        val saved = foodBookDao.getAll().associateBy {
            com.healthdiary.app.data.nutrition.NutritionNormalizer.normalize(it.name)
        }.toMutableMap()
        val sharedMealPhotos = records.filter { !it.imagePath.isNullOrBlank() }
            .groupBy { it.imagePath!! }.filterValues { group ->
                group.map { com.healthdiary.app.data.nutrition.NutritionNormalizer.normalize(it.foodName) }.distinct().size > 1
            }
        // Persist a shared plate photo only for the complete meal; ingredients keep their own thumbnails.
        val completeMeals = sharedMealPhotos.map { (path, group) ->
            group.first().copy(foodName = group.joinToString("、") { it.foodName },
                grams = group.sumOf { it.grams.toDouble() }.toFloat(),
                kcal = group.sumOf { it.kcal.toDouble() }.toFloat(),
                protein = group.sumOf { it.protein.toDouble() }.toFloat(),
                carb = group.sumOf { it.carb.toDouble() }.toFloat(),
                fat = group.sumOf { it.fat.toDouble() }.toFloat(), imagePath = path)
        }
        val originals = records.map { if (it.imagePath in sharedMealPhotos) it.copy(imagePath = null) else it }
        originals.forEachIndexed { index, record ->

            if (index in favorites) upsertFavorite(name = record.foodName, defaultGrams = record.grams,
                calories = record.kcal, protein = record.protein, carbs = record.carb, fat = record.fat,
                refreshLastUsed = true)
            if (saveRecords) recordFood(record)
            if (!record.imagePath.isNullOrBlank() && record.grams.isFinite() && record.grams > 0f &&
                listOf(record.kcal, record.protein, record.carb, record.fat).all { it.isFinite() && it >= 0f }) {
                val key = com.healthdiary.app.data.nutrition.NutritionNormalizer.normalize(record.foodName)
                val previous = saved[key]
                val per100 = listOf(record.kcal, record.protein, record.carb, record.fat)
                    .map { (it.toDouble() * 100.0 / record.grams).toFloat() }
                if (per100.any { !it.isFinite() }) return@forEachIndexed
                val entry = (previous ?: FoodBookEntity(
                    name = record.foodName.trim(), category = photoCategories.getOrNull(index) ?: "其他",
                    kcalPer100g = 0f, proteinPer100g = 0f, carbPer100g = 0f, fatPer100g = 0f
                )).copy(
                    kcalPer100g = per100[0], proteinPer100g = per100[1],
                    carbPer100g = per100[2], fatPer100g = per100[3],
                    imagePath = record.imagePath, defaultGrams = record.grams,
                    createdAt = DateUtils.nowMillis(), updatedAt = nowMs()
                )
                if (previous == null) {
                    val id = foodBookDao.insert(entry)
                    saved[key] = entry.copy(id = id)
                } else {
                    foodBookDao.update(entry)
                    saved[key] = entry
                }
            }
        }
        if (completeMeals.isNotEmpty()) recordScanMeal(completeMeals, emptySet(), null,
            completeMeals.map { "套餐贴纸" }, saveRecords = false)
        if (card != null) dayCardDao.upsert(card)
    }

    var onTodayMealRecorded: ((mealType: String) -> Unit)? = null

    suspend fun recordFood(record: FoodRecordEntity): Long = db.withTransaction {
        requireEditableRecords()
        if (foodRecordDao.countForDate(record.date) == 0) maintainCheckin(record.date)
        foodRecordDao.insert(
            if (record.createdAt > 0L) record else record.copy(createdAt = DateUtils.nowMillis())
        )
    }.also {
        if (record.date == DateUtils.today()) {
            onTodayMealRecorded?.invoke(record.mealType)
        }
    }

    /**
     * 写入一条运动记录并返回自增 id。时间戳的盖章理由同 [recordFood]——
     * 运动有 5 个写入点（手动、计划打卡、首页计划勾选、截图导入、手动导入），一律走这里。
     */
    suspend fun recordExercise(record: ExerciseRecordEntity): Long =
        exerciseDao.insertRecord(
            if (record.also { requireEditableRecords() }.createdAt > 0L) record else record.copy(createdAt = DateUtils.nowMillis())
        )

    /** A recovered timer may retry after saving; its stable uid prevents a duplicate. */
    suspend fun recordTimedExercise(record: ExerciseRecordEntity, gymCheckin: Boolean = false) = db.withTransaction {
        requireEditableRecords()
        val id = exerciseDao.recordByUid(record.uid)?.id ?: recordExercise(record)
        if (gymCheckin && gymCheckinDao.getByDate(record.date) == null) {
            gymCheckinDao.insert(com.healthdiary.app.data.entity.GymCheckinEntity(record.date, DateUtils.nowMillis()))
        }
        id
    }

    val gymDates = kotlinx.coroutines.flow.combine(gymCheckinDao.observeAll(), exerciseDao.observeLegacyGymDates()) { checkins, legacy ->
        (checkins.map { it.date } + legacy).toSet()
    }

    /**
     * 覆盖式更新一条运动记录（「日常」每天只有一条，改了就是改这一条）。
     *
     * ⚠️ **必须把 `updatedAt` 盖上当前时间**：同步靠它做「新的覆盖旧的」，
     * 不盖章的话这次修改在另一台设备上永远赢不了旧值。
     */
    suspend fun updateExercise(record: ExerciseRecordEntity) =
        exerciseDao.updateRecord(record.also { requireEditableRecords() }.copy(updatedAt = DateUtils.nowMillis()))

    // ----------------------------------------------------------------------
    // 计划餐：食谱方案套用之后、「还没吃」的那一份
    //
    // ⚠️ 表里**只有没吃的** —— 点「已吃」会在同一个事务里把它搬成正式的饮食记录并删行。
    // 所以「替换方案时清掉未吃的、保留已吃的」落地就是一句 clearAll()，
    // 已吃的早就不在这张表里了。
    // ----------------------------------------------------------------------

    /** 某天的计划餐。饮食页每餐下方就靠它 */
    fun observePlannedMeals(date: String) = plannedMealDao.observeByDate(date)

    /** Active schedules retain their targets even after all of today's meals are logged. */
    fun observeActiveMealPlan() = mealPlanTargetDao.observeActive(DateUtils.today())

    fun observeRecipeReference() = mealPlanTargetDao.observeReference(DateUtils.today())

    suspend fun setRecipeReference(days: List<MealPlanTargetEntity>) = db.withTransaction {
        requireEditableRecords()
        val start = days.minOf { it.date }
        mealPlanTargetDao.clearFrom(minOf(start, DateUtils.today()))
        mealPlanTargetDao.insertAll(days)
    }

    suspend fun clearRecipeReference(planId: String) = db.withTransaction {
        requireEditableRecords()
        mealPlanTargetDao.clearPlanFrom(planId, DateUtils.today())
    }

    /**
     * 套用一套方案：先把表里剩下的（＝还没吃的）全清掉，再铺开新的。
     *
     * 因为同一时间只允许有一套进行中的食谱，这里**不按 planId 过滤** ——
     * 反正整张表都该被这次套用覆盖。调用方负责在替换前弹确认框。
     */
    suspend fun replacePlannedMeals(rows: List<PlannedMealEntity>) = db.withTransaction {
        requireEditableRecords()
        plannedMealDao.clearAll()
        plannedMealDao.insertAll(rows)
        val firstDay = rows.minOfOrNull { it.date }
        val today = DateUtils.today()
        mealPlanTargetDao.clearFrom(firstDay?.let { minOf(it, today) } ?: today)
        mealPlanTargetDao.insertAll(rows.groupBy { it.date }.map { (date, meals) ->
            val first = meals.first()
            MealPlanTargetEntity(
                date, first.planId, first.startDate,
                kcal = meals.sumOf { it.kcal.toDouble() }.toFloat(),
                protein = meals.sumOf { it.protein.toDouble() }.toFloat(),
                carb = meals.sumOf { it.carb.toDouble() }.toFloat(),
                fat = meals.sumOf { it.fat.toDouble() }.toFloat()
            )
        })
    }

    /**
     * 停止使用某套方案：把它**还没吃**的计划餐清掉，饮食页那一堆计划餐和首页的
     * 「今日食谱」一行随之消失。
     *
     * **已吃的记录不受影响** —— 点「已吃」时它们就已经搬进 `food_record` 了，早不在这张表里。
     *
     * 按 planId 收，而不是像 [replacePlannedMeals] 那样清空整表：语义就是「不再使用这一套」。
     * 现在同一时间只可能有一套进行中，两种写法结果一样；按 planId 收是将来万一允许
     * 并存多套时不会误伤别的那套。
     */
    suspend fun stopPlannedMeals(planId: String) = db.withTransaction {
        requireEditableRecords()
        plannedMealDao.clearPlan(planId)
        mealPlanTargetDao.clearPlanFrom(planId, DateUtils.today())
    }

    /**
     * 点「已吃」：**一个事务里**搬成正式饮食记录 + 删掉计划餐。
     *
     * 拆成两步的话，中间任何一次失败都会留下「吃了两次」或者「两边都没有」——
     * 而这两边的数字都直接影响用户的热量判断。
     *
     * 走 [recordFood] 而不是直接 insert：那条路负责盖时间戳、以及当天首条时补打卡记录。
     */
    suspend fun markPlannedMealEaten(row: PlannedMealEntity) = db.withTransaction {
        requireEditableRecords()
        if (plannedMealDao.delete(row) == 0) return@withTransaction
        recordFood(
            FoodRecordEntity(
                date = row.date,
                mealType = row.mealType,
                foodName = row.foodName,
                grams = row.grams,
                kcal = row.kcal,
                protein = row.protein,
                carb = row.carb,
                fat = row.fat
            )
        )
    }

    /** 改克数。营养值由调用方按新克数重算后一起传进来（见 `MealPlanScaler.scaleItem`） */
    suspend fun updatePlannedMeal(row: PlannedMealEntity) = plannedMealDao.update(row)

    suspend fun deletePlannedMeal(row: PlannedMealEntity) = plannedMealDao.delete(row)

    private suspend fun maintainCheckin(date: String) {
        val yesterday = checkinDao.getByDate(DateUtils.addDays(date, -1))
        val streak = if (yesterday != null) yesterday.streakDays + 1 else 1
        checkinDao.insert(CheckinRecordEntity(date = date, hasLogged = true, streakDays = streak))
    }

    /**
     * 手动今日打卡（独立于记饮食）：写 CheckinRecord(今天, hasLogged=true)，streak=昨天+1 或 1。
     * 幂等——与「当天记饮食」各自触发也只计一次（都只按昨天推算，不叠加今天自身）。
     * @return 打卡后的 streakDays（供 UI 即时提示）
     */
    suspend fun checkInToday(date: String = DateUtils.today()): Int {
        var streak = 1
        db.withTransaction {
            maintainCheckin(date)
            streak = checkinDao.getByDate(date)?.streakDays ?: 1
        }
        return streak
    }

    /**
     * 取消今日打卡：删掉这一天的打卡记录，并按最近有记录的日期重算连续天数。
     *
     * ⚠️ 打卡表本来是 `food_record` 的派生表（记一笔饮食也会点亮当天打卡），
     * 所以「取消」只对**手动点亮的那次**有意义；只要当天还有饮食记录，
     * 下次记饮食时 `maintainCheckin` 会把它重新点亮——这是刻意的，
     * 否则会出现「今天记了三顿饭，但打卡是未完成」的矛盾状态。
     */
    suspend fun cancelCheckInToday() {
        db.withTransaction { checkinDao.deleteByDate(DateUtils.today()) }
    }

    /** 补齐旧饮食记录对应的签到，并保留已有签到（包括没有饮食记录的手动签到）。 */
    suspend fun rebuildCheckins() {
        db.withTransaction {
            val existing = checkinDao.getAll().associateBy { it.date }
            val dates = (existing.keys + foodRecordDao.getAll().map { it.date }).sorted()
            var previousDate: String? = null
            var streak = 0
            dates.forEach { date ->
                streak = if (previousDate == DateUtils.addDays(date, -1)) streak + 1 else 1
                val row = CheckinRecordEntity(date = date, hasLogged = true, streakDays = streak)
                if (existing[date] != row) checkinDao.insert(row)
                previousDate = date
            }
        }
    }

    // ---------- 今日行程 ----------

    /**
     * 补插当天**缺失的**自动项（运动计划条目 / 记录体重 / 今日打卡）。
     *
     * ⚠️ 传进来的 [seeds] 只包含**当前生效**的那些项（开关关掉的不会在里面）。
     * 但这里**不会**去删/隐藏任何已存在的行：开关关掉只是「不再补插 + 渲染时滤掉」，
     * 行还在，用户改过的时间也还在，开关打开就原样回来。
     *
     * 「只补不改」是这一整套设计的支点：
     * - 已经存在的行一律不动 → 用户改过的时间、标题留得住，不会被下一次打开覆盖回去；
     * - 判重时**连 `hidden = 1` 的行也算已存在** → 用户删掉的那条不会原地复活。
     *
     * 幂等，调用点可以有多个（首页与行程页各有一个观察者），代价只是多一次按日期的查询。
     * 事务包起来是因为「查已有 + 插缺失」之间不能插进另一个调用者的写入，否则会插重。
     */
    suspend fun ensureAgendaSeeded(seeds: List<AgendaSeed>) {
        if (seeds.isEmpty()) return
        db.withTransaction {
            seeds.groupBy { it.date }.forEach { (date, list) ->
                val existing = agendaItemDao.byDate(date).mapTo(HashSet()) { it.refKey }
                val missing = list
                    .filter { it.refKey.isNotBlank() && it.refKey !in existing }
                    .map {
                        AgendaItemEntity(
                            date = it.date,
                            type = it.type,
                            timeHhmm = it.timeHhmm,
                            title = it.title,
                            note = it.note,
                            source = AgendaPlan.SOURCE_AUTO,
                            refKey = it.refKey
                        )
                    }
                if (missing.isNotEmpty()) agendaItemDao.insertAll(missing)
            }
        }
    }

    /**
     * 新建一条自建行程。时间由调用方校验过（`MealPlan.isValidTime`）再进来。
     *
     * ⚠️ [type] 只接受 [AgendaKind.pickable] 里的值，其余一律按 `CUSTOM` 存。
     * 放进来一个系统类型（`exercise`/`weight`/`checkin`）就等于造出一条「长得像自动项、
     * 实际是自建项」的行：它的勾选会被路由进「写运动计划打卡」那条分支，
     * 而 `planItemId` 解析出来是 0 —— **点了没反应且不报错**。
     */
    suspend fun addAgendaItem(
        date: String,
        title: String,
        timeHhmm: String,
        note: String,
        type: AgendaKind = AgendaKind.CUSTOM
    ): Long =
        agendaItemDao.insert(
            AgendaItemEntity(
                date = date,
                type = if (type in AgendaKind.pickable) type.id else AgendaKind.CUSTOM.id,
                timeHhmm = timeHhmm,
                title = title.trim(),
                note = note.trim(),
                source = AgendaPlan.SOURCE_CUSTOM
            )
        )

    suspend fun addAgendaPlan(date: String, title: String, time: String, note: String,
        kind: AgendaKind, reminder: Int?, repeatWeekly: Boolean? = null) = db.withTransaction {
        requireEditableRecords()
        require(title.isNotBlank() && AgendaPlan.minutesOf(time) != null) { "请填写事项和有效时间" }
        if (repeatWeekly == null) {
            val id = addAgendaItem(date, title, time, note, kind)
            if (reminder != null) agendaReminderDao.upsert(AgendaReminderEntity(AgendaReminderEntity.forCustom(id), reminder))
        } else {
            val task = AgendaTaskEntity(startDate = date, title = title.trim(), timeHhmm = time,
                note = note.trim(), type = kind.id, weekly = repeatWeekly)
            agendaTaskDao.insertTasks(listOf(task))
            if (reminder != null) agendaReminderDao.upsert(AgendaReminderEntity(AgendaReminderEntity.forAuto(task.refKey), reminder))
        }
    }

    suspend fun importAgendaWeek(start: LocalDate, items: List<AgendaItemEntity>, repeat: Boolean = false): Int = db.withTransaction {
        val allowed = (0L..6L).map { start.plusDays(it).toString() }
        require(items.isNotEmpty() && items.size <= 100 && items.all {
            it.date in allowed && it.title.isNotBlank() && AgendaPlan.minutesOf(it.timeHhmm) != null
        }) { "请检查七天内的日期、事项和时间" }
        val existing = allowed.flatMap { agendaItemDao.byDate(it) }
            .filter { it.hidden == 0 }.mapTo(HashSet()) { it.agendaSlot() }
        if (repeat) {
            agendaTaskDao.weeklyTasksStartingThrough(allowed.last()).forEach { task ->
                val weekday = LocalDate.parse(task.startDate).dayOfWeek
                val sameDay = allowed.first { LocalDate.parse(it).dayOfWeek == weekday }
                if (sameDay >= task.startDate) existing += Triple(sameDay, task.timeHhmm, task.title.trim())
            }
        }
        val rows = items.filter { existing.add(it.agendaSlot()) }
        if (rows.isNotEmpty()) {
            if (repeat) agendaTaskDao.insertTasks(rows.map {
                AgendaTaskEntity(startDate = it.date, title = it.title, timeHhmm = it.timeHhmm,
                    note = it.note, type = it.type, weekly = true)
            }) else agendaItemDao.insertAll(rows)
        }
        rows.size
    }

    internal suspend fun copyRoutineToAgenda(table: RoutineTimetable): Int = db.withTransaction {
        requireEditableRecords()
        (1..table.weekCount).sumOf { week ->
            val monday = table.mondayOf(week)
            val items = table.agendaEntriesIn(week)
            if (items.isEmpty()) 0 else importAgendaWeek(monday, items)
        }
    }

    internal suspend fun setRoutineOccurrenceDone(occurrence: AgendaItemEntity, checked: Boolean): Unit = db.withTransaction {
        requireEditableRecords()
        val now = java.time.LocalDateTime.now()
        if (AgendaPlan.routineFinished(occurrence, now)) return@withTransaction
        val existing = agendaItemDao.byDate(occurrence.date).firstOrNull {
            it.source == AgendaPlan.SOURCE_CUSTOM && it.hidden == 0 && it.agendaSlot() == occurrence.agendaSlot()
        }
        if (existing != null) setAgendaDone(existing, checked)
        else if (checked) agendaItemDao.insert(occurrence.copy(done = 1, updatedAt = nowMs()))
    }

    suspend fun deleteAgendaTask(task: AgendaTaskEntity) = db.withTransaction {
        requireEditableRecords()
        agendaTaskDao.deleteTask(task.id)
        agendaReminderDao.delete(AgendaReminderEntity.forAuto(task.refKey))
    }

    suspend fun saveMedicine(medicine: MedicineEntity) = db.withTransaction {
        requireEditableRecords()
        require(medicine.name.isNotBlank() && medicine.strength.isNotBlank()) { "请填写药名和药盒规格" }
        agendaTaskDao.saveMedicine(medicine)
        agendaTaskDao.updateMedicineTasks(medicine.id, medicine.name, medicine.reminderNote())
        agendaItemDao.updatePendingTaskDetails(medicine.id, medicine.name, medicine.reminderNote())
    }

    suspend fun deleteMedicine(medicine: MedicineEntity) = db.withTransaction {
        requireEditableRecords()
        agendaTaskDao.medicineTasks(medicine.id).forEach { deleteAgendaTask(it) }
        agendaTaskDao.deleteMedicine(medicine.id)
    }

    suspend fun addMedicineReminder(medicine: MedicineEntity, start: String, time: String, weekly: Boolean) =
        db.withTransaction {
        requireEditableRecords()
            require(AgendaPlan.minutesOf(time) != null) { "请输入有效的提醒时间" }
            val current = checkNotNull(agendaTaskDao.medicine(medicine.id)) { "这项用药已移除" }
            val task = AgendaTaskEntity(startDate = start, title = current.name, timeHhmm = time,
                note = current.reminderNote(), type = AgendaKind.MEDICINE.id, weekly = weekly,
                medicineId = current.id)
            require(agendaTaskDao.medicineTasks(current.id).none {
                it.timeHhmm == time && it.weekly == weekly &&
                    (!weekly || LocalDate.parse(it.startDate).dayOfWeek == LocalDate.parse(start).dayOfWeek)
            }) { "已有同一时间的用药提醒，可在自动任务里查看或恢复" }
            agendaTaskDao.insertTasks(listOf(task))
            agendaReminderDao.upsert(AgendaReminderEntity(AgendaReminderEntity.forAuto(task.refKey), 0))
        }

    suspend fun recordMedicine(log: MedicineLogEntity) {
        requireEditableRecords()
        db.withTransaction {
            require(log.amount.isNotBlank() && AgendaPlan.minutesOf(log.timeHhmm) != null)
            require(LocalDate.parse(log.date) <= LocalDate.now()) { "用药记录不能填未来日期" }
            check(agendaTaskDao.medicine(log.medicineId) != null) { "这项用药已移除" }
            agendaTaskDao.insertMedicineLog(log)
        }
    }

    suspend fun setRecurringAgendaDone(item: AgendaItemEntity, checked: Boolean) = db.withTransaction {
        requireEditableRecords()
        val row = agendaItemDao.find(item.id) ?: return@withTransaction
        if (row.hidden != 0 || (row.done == 1) == checked) return@withTransaction
        val logId = "${row.refKey}:${row.date}"
        if (checked) {
            val task = checkNotNull(agendaTaskDao.task(row.refKey.removePrefix(AgendaTaskEntity.PREFIX))) {
                "这项自动任务已删除"
            }
            check(task.seed(row.date) != null) { "这项自动任务已停止" }
            task.medicineId?.let { id ->
                val medicine = checkNotNull(agendaTaskDao.medicine(id)) { "这项用药已移除" }
                val now = System.currentTimeMillis()
                require(row.date <= LocalDate.now().toString()) { "到用药当天再记录" }
                agendaTaskDao.insertMedicineLog(MedicineLogEntity(
                    id = logId, medicineId = id, name = medicine.name, strength = medicine.strength,
                    amount = "", date = row.date, timeHhmm = DateUtils.hhmm(now), taskRef = row.refKey
                ))
            }
        } else {
            agendaTaskDao.deleteMedicineLog(logId)
        }
        setAgendaDone(row, checked)
    }

    suspend fun deleteMedicineRecord(log: MedicineLogEntity) = db.withTransaction {
        requireEditableRecords()
        log.taskRef?.let { ref ->
            agendaItemDao.clearTaskCompletion(ref, log.id.substringAfterLast(':'))
        }
        agendaTaskDao.deleteMedicineLog(log.id)
    }

    private fun MedicineEntity.reminderNote(): String =
        listOf(strength, instructions).filter { it.isNotBlank() }.joinToString(" · ")

    /**
     * 改标题 / 时间 / 备注 / 类型。
     *
     * ⚠️ **只有自建项能改类型**。自动项的 `type` 决定完成状态怎么算、勾选写哪张表，
     * 让它被一次编辑改掉，等于把「记录体重」变成一条普通待办——而这不会报任何错。
     */
    suspend fun updateAgendaItem(
        item: AgendaItemEntity,
        title: String,
        timeHhmm: String,
        note: String,
        type: AgendaKind? = null
    ) {
        requireEditableRecords()
        val newType = if (item.source == AgendaPlan.SOURCE_CUSTOM && type != null && type in AgendaKind.pickable) {
            type.id
        } else {
            item.type
        }
        agendaItemDao.update(
            item.copy(
                type = newType,
                title = title.trim().ifBlank { AgendaKind.of(newType).label },
                timeHhmm = timeHhmm,
                refKey = AgendaPlan.rescheduleRoutine(item, timeHhmm),
                note = note.trim(),
                updatedAt = nowMs()
            )
        )
    }

    suspend fun moveAgendaItem(item: AgendaItemEntity, date: String, title: String,
        time: String, note: String, kind: AgendaKind) = db.withTransaction {
        requireEditableRecords()
        val current = checkNotNull(agendaItemDao.find(item.id)) { "行程已删除" }
        check(current.hidden == 0 && current.date == item.date) { "行程已变更，请重新打开" }
        require(date == current.date || (!AgendaKind.of(current.type).isSystem &&
            current.type != AgendaKind.MEDICINE.id)) { "这条行程的日期不可修改" }
        LocalDate.parse(date)
        if (date == current.date || current.source == AgendaPlan.SOURCE_CUSTOM) {
            updateAgendaItem(current.copy(date = date), title, time, note, kind)
        } else {
            val id = addAgendaItem(date, title, time, note, kind)
            val moved = checkNotNull(agendaItemDao.find(id))
            if (current.done == 1) setAgendaDone(moved, true)
            agendaReminderDao.find(AgendaReminderEntity.forAuto(current.refKey))?.let {
                agendaReminderDao.upsert(AgendaReminderEntity(AgendaReminderEntity.forCustom(id), it.offsetMin))
            }
            deleteAgendaItem(current)
        }
    }

    /**
     * 删一条行程。
     *
     * ⚠️ 自动项是**软删**（`hidden = 1`）：真删了下次打开会被 [ensureAgendaSeeded] 补插回来，
     * 用户会看到「删掉的东西自己长回来了」。行留着还兼作「这条已经处理过」的标记。
     */
    suspend fun deleteAgendaItem(item: AgendaItemEntity) {
        requireEditableRecords()
        db.withTransaction {
            if (item.source == AgendaPlan.SOURCE_CUSTOM || item.refKey.isBlank()) {
                agendaItemDao.delete(item)
                agendaReminderDao.delete(AgendaReminderEntity.forCustom(item.id))
            } else {
                agendaItemDao.update(item.copy(hidden = 1, updatedAt = nowMs()))
            }
        }
    }

    /** 勾选 / 取消自建项。自动项的完成状态从记录推导，**不要**调这个去改它 */
    suspend fun setAgendaDone(item: AgendaItemEntity, done: Boolean) {
        requireEditableRecords()
        if (AgendaPlan.routineFinished(item, java.time.LocalDateTime.now())) return
        agendaItemDao.updateCompletion(item.id, item.date, if (done) 1 else 0, nowMs())
    }

    /** 重置全部数据（含档案） */
    suspend fun clearAllData() {
        db.withTransaction {
            profileDao.clear()
            foodDao.clearAll()
            foodBookDao.clearAll()
            foodRecordDao.clearAll()
            foodOverrideDao.clearAll()
            dayCardDao.clearAll()
            expenseDao.clearAll()
            db.paymentEventDao().clearAll()
            exerciseDao.clearRecords()
            exerciseDao.clearTemplates()
            exercisePlanDao.clearPlans()   // 级联清空计划条目与完成记录
            bodyDao.clearAll()
            bloodSugarDao.clearAll()
            bloodPressureDao.clearAll()
            medicalExamDao.clearAll()
            heightDao.clearAll()
            waterDao.clearAll()
            sleepDao.clearAll()
            sleepNapDao.clearAll()
            stickerPlacementDao.clearAll()
            noteDao.clearAll()
            recipeDao.clearAll()
            recipeIngredientDao.clearAll()
            favoriteFoodDao.clearAll()
            dailyFeedbackDao.clearAll()
            aiAnalysisDao.clearAll()   // 记录都没了，基于旧数据的 AI 分析不该留着
            chatMessageDao.clearAll()
            // ⚠️ 这张表以前漏了：`ScanFeedbackDao.clearAll()` 早就写好了，却从来没被调用过，
            // 于是「重置全部数据」会把识别反馈悄悄留下。表的归类见 [SyncScope.accountScoped]。
            scanFeedbackDao.clearAll()
            gymCheckinDao.clearAll()
            checkinDao.clearAll()
            expenseCategoryDao.clearAll()
            expenseCategoryDao.ensurePresets()
            stoolDao.clearAll()
            gutAssessmentDao.clearAll()
            intimacyDao.clearAll()
            // 周期记录：关联表先清（它引用另外两张表），再清记录表。
            // 标签是「配置」不是「记录」——清完立刻补回 8 个预置，理由同 drink_shortcut
            periodRecordSymptomDao.clearAll()
            periodRecordDao.clearAll()
            periodSymptomDao.clearAll()
            seedPeriodSymptomsIfEmpty()
            // 今日行程：自建项真的没了（「清空本机所有记录」的字面含义），
            // 自动项会在下次打开首页/行程页时由 ensureAgendaSeeded 补插回来
            agendaItemDao.clearAll()
            agendaReminderDao.clearAll()
            agendaTaskDao.clearLogs()
            agendaTaskDao.clearTasks()
            agendaTaskDao.clearMedicines()
            db.studyDao().clearTimer()
            db.studyDao().clearReminders()
            db.studyDao().clearRecords()
            db.studyDao().clearPlans()
            plannedMealDao.clearAll()
            mealPlanTargetDao.clearAll()
            // 快捷槽位是「配置」不是「记录」：清完立刻补回预置槽 1，
            // 否则「重置全部数据」会把水杯槽位永久清空（同 expense_category）
            drinkShortcutDao.clearAll()
            seedDrinkShortcutsIfEmpty()

            // ⚠️ 墓碑一起清掉，而且**不给这些被清空的记录补墓碑**。
            //
            // 「重置全部数据」的文案是「清除**本机**所有记录与档案」——只清本机。
            // 补墓碑的话，下次同步会把这些删除上传，**云端副本连带其它设备的记录一起没**，
            // 那是个用户没同意过的跨设备破坏性操作。反过来，墓碑留着不补删除也有问题：
            // 本地记录都没了，旧墓碑就成了无主数据，将来同步会把服务端上同 uid 的记录也标删。
            //
            // 后果要说清楚：重置后如果还登录着，下一次同步会把云端那份重新拉回来。
            // 这符合「云端是备份」的直觉，但和「我都清空了怎么又回来了」的期待相冲——
            // 真要做「连云端一起清」，应该是独立的一个动作（带明确二次确认），不是重置的副作用。
            syncTombstoneDao.clearTable()
        }
        // 食物库和预置分类一样是「配置」不是「记录」：清完立刻补回来，
        // 否则要等下次冷启动 AppContainer.init 才恢复，中间这段搜索页是空的
        seedMissingBuiltInFoods()
        rebuildCheckins()
    }

    /**
     * 预置喝水快捷槽位（只有槽 1「水 250ml」）。
     * 迁移 `MIGRATION_23_24` 里那段 INSERT **只服务老库升级**，全新安装由 Room 直接建表、
     * 不走迁移，所以必须在这里再补一次——漏了的话干净安装的槽 1 会是空的，
     * 而升级过的测试机一切正常，这种差异极难在自测中发现。
     *
     * 幂等：表里有东西就直接返回，不会覆盖用户自己配的槽位。
     */
    suspend fun seedDrinkShortcutsIfEmpty() {
        if (drinkShortcutDao.count() > 0) return
        drinkShortcutDao.insertAll(defaultDrinkShortcuts())
    }

    // ---------- 便便 / 亲密记录（纯本地，均不进任何 AI 通路）----------

    /**
     * 写入一条便便记录并盖章时间。时间戳统一在这里盖，理由同 [recordFood]。
     */
    suspend fun recordStool(record: StoolRecordEntity): Long =
        stoolDao.insert(
            if (record.also { requireEditableRecords() }.createdAt > 0L) record else record.copy(createdAt = DateUtils.nowMillis())
        )

    /**
     * 写入一条亲密记录并盖章时间。时间戳统一在这里盖，理由同 [recordFood]。
     *
     * ⚠️ 这张表**不参与任何 AI 流程**：`DataDigest` 是手写白名单，这里不要往里加。
     */
    suspend fun recordIntimacy(record: IntimacyRecordEntity, photo: ByteArray? = null): Long {
        requireEditableRecords()
        return db.withTransaction {
            val id = intimacyDao.insert(if (record.createdAt > 0L) record else record.copy(createdAt = DateUtils.nowMillis()))
            if (photo != null) intimacyDao.putPhoto(com.healthdiary.app.data.entity.IntimacyPhoto(id, photo))
            id
        }
    }

    // ---------- 周期记录（本地专属：不上传、不进 AI 白名单）----------

    /**
     * 写/改某天的周期记录（**按日期 upsert**）。
     *
     * 刻意**不**照 `recordStool` 只做 insert：周期记录的交互是「点一下标一天、
     * 长按改细节」，同一天反复编辑是常态。
     *
     * ⚠️ 更新路径必须走 [PeriodRecordDao.updateByDate]（UPDATE），
     * **绝不能** `deleteByDate` + `insert`：`period_record_symptom` 以 `recordId`
     * 外键 CASCADE 指向本表，删一行会连带把当天勾的症状全清掉。
     *
     * 症状集合是**整体替换**（先删关联再插），语义为「这次编辑后勾的就是这些」。
     */
    suspend fun upsertPeriod(
        date: String,
        flowCode: String,
        colorCode: String,
        crampCode: String,
        moodCode: String?,
        note: String?,
        symptomIds: List<Long>
    ) {
        requireEditableRecords()
        db.withTransaction {
            val existing = periodRecordDao.getByDate(date)
            val recordId = if (existing == null) {
                periodRecordDao.insert(
                    PeriodRecordEntity(
                        date = date,
                        flowCode = flowCode,
                        colorCode = colorCode,
                        crampCode = crampCode,
                        moodCode = moodCode,
                        note = note,
                        createdAt = DateUtils.nowMillis()
                    )
                )
            } else {
                periodRecordDao.updateByDate(date, flowCode, colorCode, crampCode, moodCode, note)
                existing.id
            }
            periodRecordSymptomDao.deleteByRecord(recordId)
            if (symptomIds.isNotEmpty()) {
                periodRecordSymptomDao.insertAll(
                    symptomIds.distinct().map { PeriodRecordSymptomEntity(recordId, it) }
                )
            }
        }
    }

    /**
     * 快速标记某天为经期日（只有日期，不填量/心情/症状）。
     *
     * 已存在就**什么都不做**——快速点一下不该把用户长按填过的细节冲掉。
     */
    suspend fun markPeriodDay(date: String) {
        requireEditableRecords()
        if (periodRecordDao.getByDate(date) != null) return
        periodRecordDao.insert(
            PeriodRecordEntity(date = date, createdAt = DateUtils.nowMillis())
        )
    }

    /**
     * 取消某天的经期标记。当天勾的症状由外键 CASCADE 自动清掉。
     *
     * ⚠️ **刻意不写同步墓碑**（和上面 `deleteStool` / `deleteIntimacy` 相反）：
     * 这张表没有 `uid`、也不在 [SyncModule] 里，本地删就是真的删。
     * 照抄那两处补一条墓碑，只会往 `sync_tombstone` 里塞永远匹配不上任何模块的垃圾。
     */
    suspend fun clearPeriodDay(date: String) {
        requireEditableRecords()
        periodRecordDao.deleteByDate(date)
    }

    /**
     * 预置症状标签。补种理由同 [seedDrinkShortcutsIfEmpty]：
     * 迁移 `MIGRATION_28_29` 里那段 INSERT **只服务老库升级**，
     * 全新安装由 Room 直接建表、不走迁移，不补种的话干净安装的用户一个标签都没有。
     *
     * 幂等：表里有东西就直接返回，不会覆盖用户自建的标签。
     */
    suspend fun seedPeriodSymptomsIfEmpty() {
        if (periodSymptomDao.count() > 0) return
        periodSymptomDao.insertAll(defaultPeriodSymptoms())
    }

    /**
     * 这天有没有**真锻炼**（严口径，只认运动记录，步数记录不算）。
     *
     * ⚠️ 这个函数以前是**宽口径**（真锻炼 ∪ 最小行动）：最小行动 kcal 恒为 0，
     * 所以它当时只用在「今天动过了」这类**鼓励性**判断上（搭子上报、首页周报），
     * 与热量账的严口径是两个东西。最小行动下线后两个口径塌成一个，
     * 这里就只剩严口径了——叫 `hasWorkoutOn` 而不叫 `hasRealWorkoutOn`，
     * 是因为现在已经没有「另一种动过」需要区分。
     *
     * 留下的后果：搭子那边「今天已打卡」对只做过最小行动的人会变成 false。
     */
    suspend fun hasWorkoutOn(date: String): Boolean =
        workoutStatsOf(exerciseDao.byRange(date, date)).hasWorkout

    // 这里原本有个 `dailyTargetKcalForHome()`（首页环的目标值），它自己现算
    // `BMR × 活动系数 − 档案缺口`，和计划页那套 `planDeficit` 优先的口径能差 200 kcal。
    // 现在首页走 `EnergyService`（口径见 `util/DailyEnergy.kt`，单一来源），
    // 那一份重复实现已经删掉——**不要再加回来**，要目标摄入就取 `container.energy`。

    /** 某天已摄入（kcal）。与首页环同一个求和口径。 */
    suspend fun intakeKcalOn(date: String): Float =
        foodRecordDao.byRange(date, date).sumOf { it.kcal.toDouble() }.toFloat()

    /** 目标体重。没设过就是 0——调用方要把它当「没有值」，别当「目标 0 公斤」。 */
    suspend fun targetWeightOnce(): Float =
        profileDao.observe().first()?.targetWeightKg ?: 0f

    /**
     * 打卡统计：`累计天数 to 连续天数`。口径与 `HomeViewModel.checkinStats` **完全一致**。
     *
     * 连续天数取「今天有记录就用今天的，否则用昨天的」——今天还没记不该算断，
     * 否则每天凌晨会先归零一次、当天记了再跳回来。
     *
     * ⚠️ 别和下面 [gymStatsOnce] 合并：那套是 [GymStreak] 从日期集合现算的，
     * **两套规则故意不同**（原注释：「各算各的，健身房断了不该拖累主打卡」）。
     */
    suspend fun checkinStatsOnce(): Pair<Int, Int> {
        val list = checkinDao.getAll()
        val today = DateUtils.today()
        val streak = list.firstOrNull { it.date == today }?.streakDays
            ?: list.firstOrNull { it.date == DateUtils.addDays(today, -1) }?.streakDays
            ?: 0
        return list.size to streak
    }

    /** 健身房打卡统计，口径与 `HomeViewModel.gymStats` 一致。**别和上面合并**，见它的说明。 */
    suspend fun gymStatsOnce(): Pair<Int, Int> {
        val dates = (gymCheckinDao.getAll().map { it.date } + exerciseDao.legacyGymDates()).toSet()
        return dates.size to GymStreak.currentStreak(dates, DateUtils.today())
    }

    /**
     * 近 [days] 天有**真锻炼**的天数（去重）。
     *
     * 口径见 [workoutDates]。最小行动下线前这里用的是宽口径（真锻炼 ∪ 最小行动），
     * 现在塌成了严口径——「只做了最小行动」的那些天不再计入。搭子看到的
     * 「近 7 天运动天数」会因此对部分用户变小，那是这次功能下线的既定代价。
     */
    suspend fun workoutDayCountIn(days: Int): Int {
        val today = DateUtils.today()
        val from = DateUtils.addDays(today, -(days - 1))
        return workoutDates(exerciseDao.byRange(from, today)).size
    }

    /** 重置全部记录但保留食物库、运动模板、菜谱与个人档案（用于「清空记录」类操作时） */
    suspend fun clearOnlyRecords() {
        db.withTransaction {
            agendaTaskDao.clearLogs()
            agendaItemDao.clearMedicineCompletions()
            foodRecordDao.clearAll()
            foodBookDao.clearAll()
            expenseDao.clearAll()
            db.paymentEventDao().clearAll()
            exerciseDao.clearRecords()
            exercisePlanDao.clearDone()   // 保留计划，仅清完成记录
            bodyDao.clearAll()
            bloodSugarDao.clearAll()
            bloodPressureDao.clearAll()
            medicalExamDao.clearAll()
            heightDao.clearAll()
            waterDao.clearAll()
            sleepDao.clearAll()
            sleepNapDao.clearAll()
            stickerPlacementDao.clearAll()
            noteDao.clearAll()
            favoriteFoodDao.clearAll()
            dailyFeedbackDao.clearAll()
            aiAnalysisDao.clearAll()
            chatMessageDao.clearAll()
            gymCheckinDao.clearAll()
            checkinDao.clearAll()
            // 便便 / 肠道自评 / 亲密记录都是「记录」，跟着一起清
            stoolDao.clearAll()
            gutAssessmentDao.clearAll()
            intimacyDao.clearAll()
            // 周期记录是「记录」，跟着一起清；但 `period_symptom` 是「配置」，
            // 和食物库/记账分类/喝水槽位一样**不参与**「清空记录」（只有 clearAllData 才连它一起重置）
            periodRecordSymptomDao.clearAll()
            periodRecordDao.clearAll()
            // 识别反馈同理（同 clearAllData，见 [SyncScope.accountScoped]）
            scanFeedbackDao.clearAll()
            // ⚠️ 刻意不清 drink_shortcut：它是「配置」，和食物库/预置分类同类

            // 墓碑一并清掉，理由同 clearAllData：这里也是「只清本机」，不补上传删除
            syncTombstoneDao.clearTable()
        }
        rebuildCheckins()
    }

    /**
     * 账号作用域的表 → 各自的清空方法。**表名必须与 [SyncScope.accountScoped] 完全一致**，
     * 由 `tools/verify_sync_scope.py` 强制校验。
     *
     * ## 为什么写成显式清单，而不是照着 [clearAllData] 抄一遍
     *
     * ① **[clearAllData] 是「恢复出厂」，不是「换账号」**——它会连用户自建的食材、
     *    运动词典、记账分类一起清，那几样在换账号时必须留着。
     * ② **顺序**：子表在前、父表在后。虽然有 `ON DELETE CASCADE` 兜着，
     *    但显式删比依赖级联更不容易在将来改动外键时静默失效。
     * ③ **靠人工维护清空列表一定会漂移**：`clearAllData` 就漏了 `scan_feedback`
     *    （`ScanFeedbackDao.clearAll()` 早就写好，却从来没被调用过）。
     *    写成清单之后，加表忘了加清空，脚本会红。
     *
     * ⚠️ **绝不能把 `food` 加进来**：`recipe_ingredient -> food` 是 `ON DELETE CASCADE`，
     * 清 `food` 会连带删光所有菜谱配料；而重建时 `applyRecipes` 是按**食物名**反查
     * `food.id` 的，查不到就 `continue` 跳过那条配料——结果是菜谱只剩名字、配料全没，
     * 而且不报任何错。`food` 属于 [SyncScope.deviceGlobal]。
     */
    private val accountScopedClearers: List<Pair<String, suspend () -> Unit>> = listOf(
        // ---- 子表在前 ----
        "intimacy_photo" to { intimacyDao.clearPhotos() },
        "exercise_plan_done" to { exercisePlanDao.clearDone() },
        "exercise_plan_item" to { exercisePlanDao.clearItems() },
        "recipe_ingredient" to { recipeIngredientDao.clearAll() },
        // 关联表引用 period_record / period_symptom 两边，必须最先清
        "period_record_symptom" to { periodRecordSymptomDao.clearAll() },
        // ---- 记录类 ----
        "water_log" to { waterDao.clearAll() },
        "body_record" to { bodyDao.clearAll() },
        "stool_record" to { stoolDao.clearAll() },
        "food_record" to { foodRecordDao.clearAll() },
        "exercise_record" to { exerciseDao.clearRecords() },
        "sleep_record" to { sleepDao.clearAll() },
        "sleep_nap" to { sleepNapDao.clearAll() },
        "intimacy_record" to { intimacyDao.clearAll() },
        "height_record" to { heightDao.clearAll() },
        "blood_sugar_record" to { bloodSugarDao.clearAll() },
        "blood_pressure_record" to { bloodPressureDao.clearAll() },
        "medical_exam_record" to { medicalExamDao.clearAll() },
        "checkin_record" to { checkinDao.clearAll() },
        "gym_checkin" to { gymCheckinDao.clearAll() },
        "day_card" to { dayCardDao.clearAll() },
        "gut_assessment" to { gutAssessmentDao.clearAll() },
        "scan_feedback" to { scanFeedbackDao.clearAll() },
        "period_record" to { periodRecordDao.clearAll() },
        "period_symptom" to { periodSymptomDao.clearAll() },
        "agenda_item" to { agendaItemDao.clearAll() },
        // 必须与 SyncScope.accountScoped 成对：少一条，countAccountScoped() 会拿表名
        // 去跑 SELECT COUNT(*) 直接崩
        "agenda_reminder" to { agendaReminderDao.clearAll() },
        "agenda_task" to { agendaTaskDao.clearTasks() },
        "medicine" to { agendaTaskDao.clearMedicines() },
        "medicine_log" to { agendaTaskDao.clearLogs() },
        "study_timer" to { db.studyDao().clearTimer() },
        "study_reminder" to { db.studyDao().clearReminders() },
        "study_record" to { db.studyDao().clearRecords() },
        "study_plan" to { db.studyDao().clearPlans() },
        // ---- 计划 / 菜谱 / 收藏 / 文本 ----
        "exercise_plan" to { exercisePlanDao.clearPlans() },
        "recipe" to { recipeDao.clearAll() },
        "food_book" to { foodBookDao.clearAll() },
        "favorite_food" to { favoriteFoodDao.clearAll() },
        "note" to { noteDao.clearAll() },
        "expense_entry" to { expenseDao.clearAll() },
        "payment_event" to { db.paymentEventDao().clearAll() },
        "sticker_placement" to { stickerPlacementDao.clearAll() },
        "chat_message" to { chatMessageDao.clearAll() },
        "daily_feedback" to { dailyFeedbackDao.clearAll() },
        "ai_analysis" to { aiAnalysisDao.clearAll() },
        "profile" to { profileDao.clear() },
        // ---- 墓碑必须跟着清 ----
        // 留着的话，上一个账号的删除指令会被推给新账号，把新账号云端里
        // uid 相同的记录标成删除（见 SyncScope.accountScoped 的注释）
        "sync_tombstone" to { syncTombstoneDao.clearTable() },
    )

    /**
     * 清空「账号作用域」的全部数据（见 [SyncScope.accountScoped]）。
     *
     * 只给换账号的整体重建用。**它删掉的是这台手机上属于上一个账号的全部记录**，
     * 调用方必须先拿到新账号的数据、并让用户确认过，再调这个。
     *
     * 不在这里做「先备份」：备份要写文件，而文件写入不能回滚，
     * 混进这个事务里会让「失败了就什么都没变」这个保证失效。备份是调用方在事务**之前**的事。
     */
    suspend fun clearAccountScoped() {
        db.withTransaction {
            accountScopedClearers.forEach { (_, clear) -> clear() }
        }
    }

    /**
     * 账号作用域表的记录总数。给「换账号」的确认框显示「本机有 N 条记录」用。
     *
     * 用原生 COUNT 而不是给 29 个 DAO 各加一个 `count()`：表名来自
     * [accountScopedClearers] 这个内部常量（不是用户输入），拼进 SQL 没有注入面；
     * 而 29 个只为显示一个数字的 DAO 方法会把接口撑得很脏。
     */
    suspend fun countAccountScoped(): Int = withContext(Dispatchers.IO) {
        accountScopedClearers.sumOf { (table, _) ->
            db.query("SELECT COUNT(*) FROM `$table`", null).use { c ->
                if (c.moveToFirst()) c.getInt(0) else 0
            }
        }
    }
}
