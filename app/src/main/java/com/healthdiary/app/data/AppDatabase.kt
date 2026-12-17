package com.healthdiary.app.data

import com.healthdiary.app.data.dao.AgendaTaskDao
import com.healthdiary.app.data.entity.AgendaTaskEntity
import com.healthdiary.app.data.entity.MedicineEntity
import com.healthdiary.app.data.entity.MedicineLogEntity

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.healthdiary.app.data.dao.AiAnalysisDao
import com.healthdiary.app.data.dao.ScanFeedbackDao
import com.healthdiary.app.data.dao.ChatMessageDao
import com.healthdiary.app.data.dao.GymCheckinDao
import com.healthdiary.app.data.dao.BodyDao
import com.healthdiary.app.data.dao.BloodPressureDao
import com.healthdiary.app.data.dao.BloodSugarDao
import com.healthdiary.app.data.dao.MedicalExamDao
import com.healthdiary.app.data.dao.CheckinDao
import com.healthdiary.app.data.dao.DailyFeedbackDao
import com.healthdiary.app.data.dao.ExerciseDao
import com.healthdiary.app.data.dao.ExercisePlanDao
import com.healthdiary.app.data.dao.ExpenseCategoryDao
import com.healthdiary.app.data.dao.ExpenseDao
import com.healthdiary.app.data.dao.FavoriteFoodDao
import com.healthdiary.app.data.dao.FoodBookDao
import com.healthdiary.app.data.dao.DayCardDao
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
import com.healthdiary.app.data.entity.AiAnalysisEntity
import com.healthdiary.app.data.entity.ScanFeedbackEntity
import com.healthdiary.app.data.entity.ChatMessageEntity
import com.healthdiary.app.data.entity.ExpenseCategoryEntity
import com.healthdiary.app.data.entity.defaultExpenseCategories
import com.healthdiary.app.data.entity.GymCheckinEntity
import com.healthdiary.app.data.entity.BodyRecordEntity
import com.healthdiary.app.data.entity.BloodPressureRecordEntity
import com.healthdiary.app.data.entity.BloodSugarRecordEntity
import com.healthdiary.app.data.entity.MedicalExamRecordEntity
import com.healthdiary.app.data.entity.CheckinRecordEntity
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
import com.healthdiary.app.data.entity.FoodOverrideEntity
import com.healthdiary.app.data.entity.DayCardEntity
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.data.entity.HeightRecordEntity
import com.healthdiary.app.data.entity.NoteEntity
import com.healthdiary.app.data.entity.PlannedMealEntity
import com.healthdiary.app.data.entity.MealPlanTargetEntity
import com.healthdiary.app.data.entity.ProfileEntity
import com.healthdiary.app.data.entity.RecipeEntity
import com.healthdiary.app.data.entity.RecipeIngredientEntity
import com.healthdiary.app.data.entity.SleepNapEntity
import com.healthdiary.app.data.entity.SleepRecordEntity
import com.healthdiary.app.data.entity.StickerPlacementEntity
import com.healthdiary.app.data.entity.WaterLogEntity
import com.healthdiary.app.data.entity.DrinkShortcutEntity
import com.healthdiary.app.data.entity.defaultDrinkShortcuts
import com.healthdiary.app.data.entity.StoolRecordEntity
import com.healthdiary.app.data.entity.GutAssessmentEntity
import com.healthdiary.app.data.dao.PlannedMealDao
import com.healthdiary.app.data.dao.MealPlanTargetDao
import com.healthdiary.app.data.dao.StudyDao
import com.healthdiary.app.data.entity.IntimacyRecordEntity
import com.healthdiary.app.data.entity.PeriodRecordEntity
import com.healthdiary.app.data.entity.PeriodRecordSymptomEntity
import com.healthdiary.app.data.entity.PeriodSymptomEntity
import com.healthdiary.app.data.entity.defaultPeriodSymptoms
import com.healthdiary.app.data.entity.SyncTombstoneEntity
import com.healthdiary.app.data.entity.AgendaItemEntity
import com.healthdiary.app.data.entity.AgendaReminderEntity
import com.healthdiary.app.data.entity.StudyPlanEntity
import com.healthdiary.app.data.entity.StudyRecordEntity
import com.healthdiary.app.data.entity.StudyTimerEntity
import com.healthdiary.app.data.entity.StudyReminderEntity

@Database(
    entities = [
        ProfileEntity::class,
        FoodEntity::class,
        FoodBookEntity::class,
        FoodRecordEntity::class,
        FoodOverrideEntity::class,
        DayCardEntity::class,
        ExerciseTemplateEntity::class,
        ExerciseRecordEntity::class,
        ExercisePlanEntity::class,
        ExercisePlanItemEntity::class,
        ExercisePlanDoneEntity::class,
        BodyRecordEntity::class,
        HeightRecordEntity::class,
        WaterLogEntity::class,
        SleepRecordEntity::class,
        SleepNapEntity::class,
        StickerPlacementEntity::class,
        NoteEntity::class,
        RecipeEntity::class,
        RecipeIngredientEntity::class,
        FavoriteFoodEntity::class,
        DailyFeedbackEntity::class,
        CheckinRecordEntity::class,
        ExpenseEntryEntity::class,
        AiAnalysisEntity::class,
        ScanFeedbackEntity::class,
        ChatMessageEntity::class,
        GymCheckinEntity::class,
        ExpenseCategoryEntity::class,
        DrinkShortcutEntity::class,
        StoolRecordEntity::class,
        GutAssessmentEntity::class,
        IntimacyRecordEntity::class,
        com.healthdiary.app.data.entity.IntimacyPhoto::class,
        PeriodRecordEntity::class,
        PeriodSymptomEntity::class,
        PeriodRecordSymptomEntity::class,
        SyncTombstoneEntity::class,
        AgendaItemEntity::class,
        AgendaTaskEntity::class,
        MedicineEntity::class,
        MedicineLogEntity::class,
        AgendaReminderEntity::class,
        PlannedMealEntity::class,
        MealPlanTargetEntity::class,
        StudyPlanEntity::class,
        StudyRecordEntity::class,
        StudyTimerEntity::class,
        StudyReminderEntity::class,
        BloodSugarRecordEntity::class,
        BloodPressureRecordEntity::class,
        MedicalExamRecordEntity::class,
        com.healthdiary.app.data.payments.PaymentEventEntity::class
    ],
    version = 57,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun bloodSugarDao(): BloodSugarDao
    abstract fun bloodPressureDao(): BloodPressureDao
    abstract fun medicalExamDao(): MedicalExamDao
    abstract fun foodDao(): FoodDao
    abstract fun plannedMealDao(): PlannedMealDao
    abstract fun mealPlanTargetDao(): MealPlanTargetDao
    abstract fun studyDao(): StudyDao
    abstract fun foodBookDao(): FoodBookDao
    abstract fun foodRecordDao(): FoodRecordDao
    abstract fun foodOverrideDao(): FoodOverrideDao
    abstract fun dayCardDao(): DayCardDao
    abstract fun paymentEventDao(): com.healthdiary.app.data.payments.PaymentEventDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun aiAnalysisDao(): AiAnalysisDao
    abstract fun scanFeedbackDao(): ScanFeedbackDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun gymCheckinDao(): GymCheckinDao
    abstract fun expenseCategoryDao(): ExpenseCategoryDao
    abstract fun agendaTaskDao(): AgendaTaskDao
    abstract fun exerciseDao(): ExerciseDao
    abstract fun exercisePlanDao(): ExercisePlanDao
    abstract fun bodyDao(): BodyDao
    abstract fun heightDao(): HeightDao
    abstract fun waterDao(): WaterDao
    abstract fun sleepDao(): SleepDao
    abstract fun sleepNapDao(): SleepNapDao
    abstract fun stickerPlacementDao(): StickerPlacementDao
    abstract fun noteDao(): NoteDao
    abstract fun recipeDao(): RecipeDao
    abstract fun recipeIngredientDao(): RecipeIngredientDao
    abstract fun favoriteFoodDao(): FavoriteFoodDao
    abstract fun dailyFeedbackDao(): DailyFeedbackDao
    abstract fun checkinDao(): CheckinDao
    abstract fun drinkShortcutDao(): DrinkShortcutDao
    abstract fun stoolDao(): StoolDao
    abstract fun gutAssessmentDao(): GutAssessmentDao
    abstract fun intimacyDao(): IntimacyDao
    abstract fun periodRecordDao(): PeriodRecordDao
    abstract fun periodSymptomDao(): PeriodSymptomDao
    abstract fun periodRecordSymptomDao(): PeriodRecordSymptomDao
    abstract fun syncTombstoneDao(): SyncTombstoneDao
    abstract fun agendaItemDao(): AgendaItemDao

    abstract fun agendaReminderDao(): AgendaReminderDao

    companion object {
        /** v1 -> v2：新增运动计划三张表（保留原有数据） */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `exercise_plan` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`mode` TEXT NOT NULL, " +
                        "`isEnabled` INTEGER NOT NULL, " +
                        "`isSystem` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `exercise_plan_item` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`planId` INTEGER NOT NULL, " +
                        "`dayOfWeek` INTEGER, " +
                        "`exerciseName` TEXT NOT NULL, " +
                        "`met` REAL NOT NULL, " +
                        "`minutes` REAL NOT NULL, " +
                        "FOREIGN KEY(`planId`) REFERENCES `exercise_plan`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_exercise_plan_item_planId` " +
                        "ON `exercise_plan_item` (`planId`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `exercise_plan_done` (" +
                        "`planItemId` INTEGER NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "PRIMARY KEY(`planItemId`, `date`), " +
                        "FOREIGN KEY(`planItemId`) REFERENCES `exercise_plan_item`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
            }
        }

        /** v2 -> v3：身高记录表、菜谱宏量列+配料表、睡眠记录表 */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `height_record` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "`heightCm` REAL NOT NULL)"
                )
                db.execSQL("ALTER TABLE `recipe` ADD COLUMN `protein` REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `recipe` ADD COLUMN `carb` REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `recipe` ADD COLUMN `fat` REAL NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `recipe_ingredient` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`recipeId` INTEGER NOT NULL, " +
                        "`foodId` INTEGER NOT NULL, " +
                        "`grams` REAL NOT NULL, " +
                        "FOREIGN KEY(`recipeId`) REFERENCES `recipe`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE, " +
                        "FOREIGN KEY(`foodId`) REFERENCES `food`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_recipe_ingredient_recipeId` " +
                        "ON `recipe_ingredient` (`recipeId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_recipe_ingredient_foodId` " +
                        "ON `recipe_ingredient` (`foodId`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sleep_record` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "`sleepTime` TEXT NOT NULL, " +
                        "`wakeTime` TEXT NOT NULL, " +
                        "`quality` INTEGER NOT NULL, " +
                        "`durationMinutes` INTEGER NOT NULL)"
                )
            }
        }

        /** v3 -> v4：新增零星小睡表 sleep_nap */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sleep_nap` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "`startTime` TEXT NOT NULL, " +
                        "`endTime` TEXT NOT NULL, " +
                        "`durationMinutes` INTEGER NOT NULL)"
                )
            }
        }

        /** v4 -> v5：步数表 + 运动记录来源标记（健康导入去重用） */
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `step_record` (" +
                        "`date` TEXT NOT NULL, " +
                        "`steps` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`date`))"
                )
                db.execSQL(
                    "ALTER TABLE `exercise_record` ADD COLUMN `source` TEXT NOT NULL DEFAULT 'manual'"
                )
            }
        }

        /** v5 -> v6：贴纸日历放置表 */
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sticker_placement` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "`imagePath` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL)"
                )
            }
        }

        /** v6 -> v7：移除健康步数表（不再提供步数同步模块） */
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `step_record`")
            }
        }

        /** v7 -> v8：饮食记录新增可选「花费」与「消费分类」列 */
        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `food_record` ADD COLUMN `price` REAL")
                db.execSQL("ALTER TABLE `food_record` ADD COLUMN `expenseCategory` TEXT")
            }
        }

        /** v8 -> v9：新增食物本收藏表 */
        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `food_book` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`category` TEXT NOT NULL, " +
                        "`kcalPer100g` REAL NOT NULL, " +
                        "`proteinPer100g` REAL NOT NULL, " +
                        "`carbPer100g` REAL NOT NULL, " +
                        "`fatPer100g` REAL NOT NULL, " +
                        "`imagePath` TEXT, " +
                        "`defaultGrams` REAL NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
            }
        }

        /** v9 -> v10：饮食记录新增可选贴纸图标路径（贴纸/食物本来源） */
        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `food_record` ADD COLUMN `imagePath` TEXT")
            }
        }

        /** v11 -> v12：body_record 增加 6 个体成分可选列（体测拍照识别/手动录入用） */
        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `body_record` ADD COLUMN `fatMassKg` REAL")
                db.execSQL("ALTER TABLE `body_record` ADD COLUMN `boneMassKg` REAL")
                db.execSQL("ALTER TABLE `body_record` ADD COLUMN `waterKg` REAL")
                db.execSQL("ALTER TABLE `body_record` ADD COLUMN `proteinKg` REAL")
                db.execSQL("ALTER TABLE `body_record` ADD COLUMN `subcutFatPct` REAL")
                db.execSQL("ALTER TABLE `body_record` ADD COLUMN `visceralFat` REAL")
            }
        }

        /** v10 -> v11：常吃收藏表 + 每日 AI 反馈缓存表 + 连续打卡表 */
        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `favorite_food` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`defaultGrams` REAL NOT NULL, " +
                        "`calories` REAL NOT NULL, " +
                        "`protein` REAL NOT NULL, " +
                        "`carbs` REAL NOT NULL, " +
                        "`fat` REAL NOT NULL, " +
                        "`useCount` INTEGER NOT NULL, " +
                        "`lastUsedAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_favorite_food_name` " +
                        "ON `favorite_food` (`name`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `daily_feedback` (" +
                        "`date` TEXT NOT NULL, " +
                        "`feedbackText` TEXT NOT NULL, " +
                        "`generatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`date`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `checkin_record` (" +
                        "`date` TEXT NOT NULL, " +
                        "`hasLogged` INTEGER NOT NULL, " +
                        "`streakDays` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`date`))"
                )
            }
        }

        /** v12 -> v13：新增手动开销记账表（与 food_record 上的饮食价格相互独立） */
        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `expense_entry` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "`amount` REAL NOT NULL, " +
                        "`category` TEXT, " +
                        "`note` TEXT, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
            }
        }

        /** v13 -> v14：营养成分表用户校正表（food_override，name 为归一化主键） */
        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `food_override` (" +
                        "`name` TEXT NOT NULL, " +
                        "`displayName` TEXT NOT NULL, " +
                        "`kcalPer100g` REAL NOT NULL, " +
                        "`proteinPer100g` REAL NOT NULL, " +
                        "`carbPer100g` REAL NOT NULL, " +
                        "`fatPer100g` REAL NOT NULL, " +
                        "`source` TEXT NOT NULL, " +
                        "PRIMARY KEY(`name`))"
                )
            }
        }

        /** v14 -> v15：餐食日记（每天一张识别餐卡） */
        private val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `day_card` (" +
                        "`date` TEXT NOT NULL, " +
                        "`imagePath` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`date`))"
                )
            }
        }

        /** v15 -> v16：运动记录带上「当日步数」（截图/手动导入的步数，用于显示「N 步」而非「0 分钟」） */
        private val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercise_record ADD COLUMN steps INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * v16 -> v17：手动记账条目加「收支方向」。
         * DEFAULT 0 = 老数据全部按支出解释，语义正好正确（加收入功能之前不存在收入）。
         */
        private val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expense_entry ADD COLUMN isIncome INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v17 -> v18：报表/周报的 AI 分析缓存表（按键缓存，免去每次切窗口都发请求） */
        private val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `ai_analysis` (" +
                        "`cacheKey` TEXT NOT NULL, " +
                        "`text` TEXT NOT NULL, " +
                        "`generatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`cacheKey`))"
                )
            }
        }

        /** v18 -> v19：识别准确率反馈表（纯本地，用来看出「哪类菜最常认错」） */
        private val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `scan_feedback` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "`recognizedName` TEXT NOT NULL, " +
                        "`matchedName` TEXT, " +
                        "`source` TEXT NOT NULL, " +
                        "`reason` TEXT NOT NULL, " +
                        "`model` TEXT, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
            }
        }

        /** v19 -> v20：与 AI 的对话消息表（纯本地；只有提问时才把摘要发给用户自己配的服务商） */
        private val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `chat_message` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`role` TEXT NOT NULL, " +
                        "`text` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
            }
        }

        /** v20 -> v21：健身房打卡表（轻量：只记「今天去了」，与 App 打卡分开算） */
        private val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `gym_checkin` (" +
                        "`date` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`date`))"
                )
            }
        }

        /**
         * v21 -> v22：新增自定义记账分类表 `expense_category`，并把原来**硬编码**的两套固定分类
         * （支出 7 项 / 收入 8 项）作为 `isDefault = 1` 的记录灌进去，
         * 让升级后的行为与升级前完全一致。
         *
         * ⚠️ 历史记录里存的分类是**名字字符串**，这条迁移只补分类表、不碰任何记录。
         * 注意：新建库不会走迁移（Room 直接按实体建表），预置数据由
         * `ExpenseCategoryDao.ensurePresets()` 在启动时补。
         */
        private val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `expense_category` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`icon` TEXT NOT NULL, " +
                        "`color` INTEGER NOT NULL, " +
                        "`isDefault` INTEGER NOT NULL, " +
                        "`sortOrder` INTEGER NOT NULL, " +
                        "`isIncome` INTEGER NOT NULL DEFAULT 0)"
                )
                // 从 defaultExpenseCategories() 生成，**不在这里手抄第二份**——
                // 迁移、新建库补种、备份兜底三处必须一模一样，分头写迟早走样，
                // 而且走样了不报错，只会默默少几个分类。
                // 颜色用 Kotlin 十六进制字面量让编译器算，不手抄十进制。
                defaultExpenseCategories().forEach { c ->
                    db.execSQL(
                        "INSERT INTO `expense_category` " +
                            "(`name`,`icon`,`color`,`isDefault`,`sortOrder`,`isIncome`) VALUES " +
                            "('${c.name}','${c.icon}',${c.color},1,${c.sortOrder},${c.isIncome})"
                    )
                }
            }
        }

        /**
         * v22 -> v23：饮食记录与运动记录加「添加时间」。
         *
         * 和 `expense_entry.createdAt` 是同一个东西（那张表早就有），这里只是把另外两张补齐，
         * 好让开销/饮食/运动三处的列表能显示一致的「19:28」。
         *
         * `DEFAULT 0` = 老数据全部没有时间，界面据此**不显示**时间，
         * 而不是显示一个 1970 年。真正的值由 `HealthRepository.recordFood/recordExercise`
         * 在写入时盖章。三条路径必须一致：迁移的 DEFAULT、实体的 `@ColumnInfo(defaultValue)`、
         * 备份反序列化的 `optLong` 缺省 —— Room 启动时会拿前两者做校验，对不上直接报错。
         */
        private val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE food_record ADD COLUMN createdAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE exercise_record ADD COLUMN createdAt INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * v23 -> v24：喝水（饮品身份 + 咖啡因 + 时间 + 快捷槽位）、便便、肠道自评、亲密记录。
         *
         * 三个容易踩的点：
         * 1. `water_log.drinkName` 是 TEXT 且带默认值，SQL 里**必须写成 `'水'`（含内层单引号）**——
         *    `defaultValue` 是原始 SQL 字面量，写成 `水` 会与 Room 从
         *    `PRAGMA table_info` 读回来的 `'水'` 对不上，启动时抛
         *    `Migration didn't properly handle water_log`，App 直接打不开。
         * 2. **新建的表一律不写 DEFAULT**（`createdAt` 是裸 `INTEGER NOT NULL`）——
         *    本仓库只有「给老表 ALTER 加列」才用 `@ColumnInfo(defaultValue)`，
         *    新表多写一个 DEFAULT 同样会导致 TableInfo 校验失败。
         * 3. `intimacy_record.note` 可空 → 只有 `note TEXT`，**不带 NOT NULL 也不带 DEFAULT**。
         *
         * 预置槽位从 `defaultDrinkShortcuts()` 生成，**不在这里手抄第二份**——
         * 迁移、新建库补种、备份兜底三处必须一模一样。注意本条只服务**老库升级**，
         * 全新安装由 Room 直接建表、不走迁移，预置数据靠
         * `HealthRepository.seedDrinkShortcutsIfEmpty()` 在启动时补。
         */
        private val MIGRATION_23_24 = object : Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // ---- 喝水：给已有记录补三列（老数据全是水，DEFAULT '水' 语义正好正确）----
                db.execSQL("ALTER TABLE water_log ADD COLUMN drinkName TEXT NOT NULL DEFAULT '水'")
                db.execSQL("ALTER TABLE water_log ADD COLUMN caffeineMg INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE water_log ADD COLUMN createdAt INTEGER NOT NULL DEFAULT 0")

                // ---- 喝水快捷槽位（配置表）----
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `drink_shortcut` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`slot` INTEGER NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`volumeMl` INTEGER NOT NULL, " +
                        "`caffeineMg` INTEGER NOT NULL, " +
                        "`sortOrder` INTEGER NOT NULL, " +
                        "`isPreset` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
                // 索引名必须是 Room 自动生成的 `index_<表>_<列>`，否则 TableInfo 校验不过
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_drink_shortcut_slot` " +
                        "ON `drink_shortcut` (`slot`)"
                )
                defaultDrinkShortcuts().forEach { s ->
                    db.execSQL(
                        "INSERT INTO `drink_shortcut` " +
                            "(`slot`,`name`,`volumeMl`,`caffeineMg`,`sortOrder`,`isPreset`,`createdAt`) VALUES " +
                            "(${s.slot},'${s.name}',${s.volumeMl},${s.caffeineMg},${s.sortOrder},1,0)"
                    )
                }

                // ---- 便便记录（纯本地，不进任何 AI 通路）----
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `stool_record` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "`colorCode` TEXT NOT NULL, " +
                        "`shapeCode` TEXT NOT NULL, " +
                        "`timeHhmm` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )

                // ---- 肠道健康自评（纯本地）----
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `gut_assessment` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "`score` INTEGER NOT NULL, " +
                        "`levelCode` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )

                // ---- 亲密记录（纯本地；note 可空 → 不写 NOT NULL / DEFAULT）----
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `intimacy_record` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "`protection` INTEGER NOT NULL, " +
                        "`durationCode` TEXT NOT NULL, " +
                        "`feelingCode` TEXT NOT NULL, " +
                        "`note` TEXT, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
            }
        }

        /**
         * v24 -> v25：云端同步的地基——给参与同步的表补 `uid` + `updatedAt`，并建删除墓碑表。
         *
         * 老数据怎么拿到 uid：SQLite 没有 `uuid()` 函数，用
         * `lower(hex(randomblob(16)))` 生成 32 位随机十六进制。够用——
         * 碰撞概率和 UUID 一个量级，而且这里只需要「同一批历史记录互不相同」。
         *
         * ⚠️ `updatedAt` 老数据一律补 0（= "不知道什么时候改的"），**不填当前时间**：
         * 填了的话，用户第一次登录同步时，这些历史记录会被当成"刚刚改过"而覆盖掉
         * 服务端上更新的版本。0 表示最旧，让服务端那份赢——这正是我们要的。
         *
         * ⚠️ 新表 `sync_tombstone` **不写任何 DEFAULT**（本仓库约定：只有给老表
         * ALTER 加列才用 `@ColumnInfo(defaultValue)`，新表多写一个 DEFAULT 会让
         * Room 的 TableInfo 校验对不上、App 直接打不开）。
         *
         * 没给 uid 建索引：这几张表撑死几千行，全表扫描是微秒级，
         * 而索引名必须精确匹配 Room 生成的 `index_<表>_<列>`，多一个出错点不划算。
         */
        private val MIGRATION_24_25 = object : Migration(24, 25) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 逐条同步的三张表
                listOf("water_log", "body_record", "stool_record").forEach { table ->
                    db.execSQL("ALTER TABLE $table ADD COLUMN uid TEXT NOT NULL DEFAULT ''")
                    db.execSQL("ALTER TABLE $table ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("UPDATE $table SET uid = lower(hex(randomblob(16))) WHERE uid = ''")
                }

                // 计划表：uid 是整份计划文档的同步 key（子表不参与，见 ExercisePlanEntity 注释）
                db.execSQL("ALTER TABLE exercise_plan ADD COLUMN uid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE exercise_plan ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE exercise_plan SET uid = lower(hex(randomblob(16))) WHERE uid = ''")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sync_tombstone` (" +
                        "`module` TEXT NOT NULL, " +
                        "`uid` TEXT NOT NULL, " +
                        "`deletedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`module`, `uid`))"
                )
            }
        }

        /**
         * v25 -> v26：把同步范围从 4 个模块扩到记录类模块——饮食 / 运动 / 睡眠（含零星小睡）/ 亲密记录。
         *
         * 和 v25 用的是同一套做法，理由也一样：老数据补 `lower(hex(randomblob(16)))` 当 uid，
         * `updatedAt` 补 0（= 最旧，让云端那份赢）。
         *
         * ⚠️ `food_record` 有 `imagePath` 列，指向**本机文件**。这一列照常存在、照常进本地备份，
         * 但**同步时不带上**（`SyncEngine` 里显式跳过）——图片文件没法靠 JSON 传，
         * 真要传得另开一个上传接口。表现为"记录在另一台设备上看得到，贴纸图只有拍它的那台有"，
         * 这是刻意接受的取舍，不是漏了。
         */
        private val MIGRATION_25_26 = object : Migration(25, 26) {
            override fun migrate(db: SupportSQLiteDatabase) {
                listOf(
                    "food_record", "exercise_record", "sleep_record", "sleep_nap", "intimacy_record"
                ).forEach { table ->
                    db.execSQL("ALTER TABLE $table ADD COLUMN uid TEXT NOT NULL DEFAULT ''")
                    db.execSQL("ALTER TABLE $table ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("UPDATE $table SET uid = lower(hex(randomblob(16))) WHERE uid = ''")
                }
            }
        }

        /**
         * v26 -> v27：同步范围再扩一批「配置 / 收藏 / 文本」类模块——
         * 食物本、常吃、笔记、手动开销、贴纸日历、AI 对话、菜谱、个人档案。
         *
         * 做法与 v25 / v26 完全一致：`uid` 补 `lower(hex(randomblob(16)))`、
         * `updatedAt` 补 0（= 最旧，让云端那份赢）。
         *
         * ⚠️ `profile` 是**唯一的例外**：它是单例表，uid 必须写成固定常量
         * （`SyncModule.PROFILE_UID` = `profile-singleton`），不能随机——随机的话
         * 两台设备的档案会被当成两条不同的记录，各改各的、永远合不到一起。
         * 这里的字面量必须和 `SyncModule.PROFILE_UID` 保持一致（Kotlin 常量进不了 SQL 字符串）。
         *
         * ⚠️ 这段**故意不写成 `listOf(...).forEach { }` 循环**（v25/v26 是那么写的）：
         * `tools/verify_migration.py` 只提取**字面量** SQL，遇到 `$table` 模板会整条跳过，
         * 于是这段迁移在脚本眼里是「零条语句」、什么都没校验到。展开写虽然啰嗦，
         * 但每次跑校验都真的在验。
         */
        private val MIGRATION_26_27 = object : Migration(26, 27) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // ---- food_book ----
                db.execSQL("ALTER TABLE food_book ADD COLUMN uid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE food_book ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE food_book SET uid = lower(hex(randomblob(16))) WHERE uid = ''")
                // ---- favorite_food ----
                db.execSQL("ALTER TABLE favorite_food ADD COLUMN uid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE favorite_food ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE favorite_food SET uid = lower(hex(randomblob(16))) WHERE uid = ''")
                // ---- note ----
                db.execSQL("ALTER TABLE note ADD COLUMN uid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE note ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE note SET uid = lower(hex(randomblob(16))) WHERE uid = ''")
                // ---- expense_entry ----
                db.execSQL("ALTER TABLE expense_entry ADD COLUMN uid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE expense_entry ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE expense_entry SET uid = lower(hex(randomblob(16))) WHERE uid = ''")
                // ---- sticker_placement ----
                db.execSQL("ALTER TABLE sticker_placement ADD COLUMN uid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE sticker_placement ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE sticker_placement SET uid = lower(hex(randomblob(16))) WHERE uid = ''")
                // ---- chat_message ----
                db.execSQL("ALTER TABLE chat_message ADD COLUMN uid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE chat_message ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE chat_message SET uid = lower(hex(randomblob(16))) WHERE uid = ''")
                // ---- recipe ----
                db.execSQL("ALTER TABLE recipe ADD COLUMN uid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE recipe ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE recipe SET uid = lower(hex(randomblob(16))) WHERE uid = ''")
                // ---- profile（单例，uid 固定）----
                db.execSQL("ALTER TABLE profile ADD COLUMN uid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE profile ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE profile SET uid = 'profile-singleton'")
            }
        }

        /**
         * 内置菜谱改用**确定性 uid**（见 [com.healthdiary.app.data.sync.builtinRecipeUid]）。
         *
         * ## 为什么必须迁
         *
         * 内置菜谱是每台设备新装时各自灌进去的，而 v27 之前它们的 uid 是随机 UUID。
         * 服务端按 uid 合并 ⇒ 同一份「番茄鸡蛋汤」在手机和平板上是两条互不相干的记录 ⇒
         * **每装一次新设备，云端就多攒一份**。已装机的用户库里也已经是这样了，
         * 只改新代码救不了存量。
         *
         * ## 三步的顺序是有讲究的
         *
         * ① 先补墓碑，再改名。反过来的话，旧 uid 在云端仍然存在，下次下载会把那份
         *    当新菜谱插回本机，重复问题原样复发。
         * ② 去重要在改名之前：两条同名记录改成同一个 uid 会撞车（同一张表里出现两个
         *    相同的 uid，`associateBy` 会静默丢掉一条，行为很难预料）。
         * ③ 最后才把存活那条改成确定性 uid。
         *
         * ⚠️ 这里**硬编码菜名**，不引用 `SeedData`：迁移是某个时间点的快照，
         * 引用了会随 `SeedData` 一起漂移，同一份旧库在不同版本上迁出不同结果。
         *
         * ⚠️ `createdAt = 0` 是「内置」的结构化判据（`SeedData` 灌入时从不盖时间戳，
         * 用户建的一律会盖）。两个条件同时用是刻意的：只按菜名会误伤用户自建的同名菜谱，
         * 只按 createdAt 会误伤「备份导入丢了时间戳」的菜谱。
         */
        private val MIGRATION_27_28 = object : Migration(27, 28) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val builtinNames = "'鸡胸肉蔬菜沙拉','燕麦牛奶杯','番茄鸡蛋汤','清蒸鲈鱼'," +
                    "'全麦三明治','杂粮粥','清炒西兰花','水煮蛋'"
                val isBuiltin = "createdAt = 0 AND name IN ($builtinNames)"

                // ① 给内置菜谱的**旧随机 uid** 补墓碑，让云端那份也被删掉。
                //    deletedAt 取迁移时刻：必须晚于云端那条的 updated_at，
                //    否则服务端按 LWW 判它过期、拒绝删除（app.py 的 `>=` 比较）。
                db.execSQL(
                    "INSERT OR REPLACE INTO sync_tombstone (module, uid, deletedAt) " +
                        "SELECT 'recipe', uid, CAST(strftime('%s','now') AS INTEGER) * 1000 " +
                        "FROM recipe WHERE $isBuiltin AND uid <> '' " +
                        "AND uid NOT LIKE 'builtin-recipe-%'"
                )

                // ② 同名只留一条（id 最小的，即最早灌进来的那份）。
                //    被删掉的会级联清掉它的 recipe_ingredient（外键 ON DELETE CASCADE）。
                db.execSQL(
                    "DELETE FROM recipe WHERE $isBuiltin AND id NOT IN " +
                        "(SELECT MIN(id) FROM recipe WHERE $isBuiltin GROUP BY name)"
                )

                // ③ 改成确定性 uid，时间戳压到最旧：任何跟用户改动的冲突都该输
                db.execSQL(
                    "UPDATE recipe SET uid = 'builtin-recipe-' || name, updatedAt = 0 " +
                        "WHERE $isBuiltin"
                )
            }
        }

        /**
         * v28 -> v29：「周期记录」模块——记录表 + 症状标签字典 + 两者的关联表。
         *
         * 三张表都是**新建表**，所以 `CREATE TABLE` 里**一个字都不能带 DEFAULT**：
         * 新建表多写一个 DEFAULT 会让 Room 打开库时的 `TableInfo` 校验对不上、
         * App 直接打不开（只有「给老表 ALTER 加列」才用 `@ColumnInfo(defaultValue)`）。
         * 可空列（`moodCode` / `note`）写裸 `TEXT`，不带 NOT NULL 也不带 DEFAULT。
         *
         * ⚠️ 三条索引 SQL **必须手写**：Room 不会替你建，漏了同样过不了校验。
         * 索引名必须精确等于 Room 生成的 `index_<表>_<列>`。
         *
         * ⚠️ 建表语句是从 KSP 生成的 `29.json` 里**逐字抄**来的，别手改——
         * `tools/verify_migration.py` 拿它跟 schema 逐字比对。
         *
         * ⚠️ 预置症状那条 INSERT 用**硬编码中文字面量**（不引用 `defaultPeriodSymptoms()`）：
         * 迁移是某个时间点的快照，引用 Kotlin 函数会随它一起漂移，同一份旧库在不同版本上
         * 会迁出不同结果（同 `MIGRATION_27_28` 硬编码菜名、`MIGRATION_23_24` 灌快捷槽的理由）。
         * 启动补种 `seedPeriodSymptomsIfEmpty()` 是它的第二道保险（新建库不走迁移）。
         */
        private val MIGRATION_28_29 = object : Migration(28, 29) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // ---- period_record ----
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `period_record` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "`flowCode` TEXT NOT NULL, " +
                        "`moodCode` TEXT, " +
                        "`note` TEXT, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_period_record_date` " +
                        "ON `period_record` (`date`)"
                )

                // ---- period_symptom ----
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `period_symptom` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`sortOrder` INTEGER NOT NULL, " +
                        "`isPreset` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_period_symptom_name` " +
                        "ON `period_symptom` (`name`)"
                )

                // ---- period_record_symptom（关联表，两个外键都是 CASCADE）----
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `period_record_symptom` (" +
                        "`recordId` INTEGER NOT NULL, " +
                        "`symptomId` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`recordId`, `symptomId`), " +
                        "FOREIGN KEY(`recordId`) REFERENCES `period_record`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE , " +
                        "FOREIGN KEY(`symptomId`) REFERENCES `period_symptom`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_period_record_symptom_symptomId` " +
                        "ON `period_record_symptom` (`symptomId`)"
                )

                // ---- 预置症状 8 条（硬编码字面量，理由见本迁移的 KDoc）----
                db.execSQL(
                    "INSERT INTO period_symptom (name, sortOrder, isPreset, createdAt) VALUES " +
                        "('痛经',0,1,0),('腰酸',1,1,0),('乳房胀痛',2,1,0),('头痛',3,1,0)," +
                        "('情绪波动',4,1,0),('疲倦',5,1,0),('腹胀',6,1,0),('长痘',7,1,0)"
                )
            }
        }

        /**
         * v29 -> v30：周期记录补两列——经血颜色与痛经程度。
         *
         * 这两列是**给老表 ALTER 加出来的**，所以**必须**有 DEFAULT（`''` = 未填），
         * 和 [MIGRATION_28_29] 那种「新建表一个字都不能带 DEFAULT」的规矩**正好相反**。
         * 两边写法不一致会抛 `Migration didn't properly handle xxx`，App 直接打不开。
         *
         * 存量行一律落成空串「未填」，而不是某个默认档位——
         * 把老记录猜成「中度 / 深红」等于替用户编数据。
         */
        private val MIGRATION_29_30 = object : Migration(29, 30) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE period_record ADD COLUMN colorCode TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE period_record ADD COLUMN crampCode TEXT NOT NULL DEFAULT ''")
            }
        }

        /**
         * v30 -> v31：嘴馋记录 + 最小行动（候选项 + 完成记录）三张新表。
         *
         * 三张都是**新建表**，所以 `CREATE TABLE` 里**一个字都不能带 DEFAULT**
         * （同 [MIGRATION_28_29] 的规矩；只有给老表 ALTER 加列才用 DEFAULT）。
         * 索引 SQL 也必须手写，索引名要精确等于 Room 生成的 `index_<表>_<列>`。
         *
         * ⚠️ 建表语句从 KSP 生成的 `31.json` 里**逐字抄**，别手改——
         * `tools/verify_migration.py` 拿它跟 schema 逐字比对。
         *
         * ⚠️ 预置最小行动那条 INSERT 用**硬编码字面量**（不引用 `defaultMinimumActions()`）：
         * 迁移是某个时间点的快照，引用 Kotlin 函数会随它一起漂移。
         */
        private val MIGRATION_30_31 = object : Migration(30, 31) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // ---- craving_log（嘴馋记录）----
                // ⚠️ 这张表在 v32 已被**删除**（`MIGRATION_31_32`），但这里**不能删掉这段**。
                // 迁移是一段已经发出去的历史：停在 v30 的设备升级时会依次跑 30→31→32，
                // 少了这条 CREATE，后面那条 DROP 就作用在一个不存在的表上。
                // （v31_32 用的是 `DROP TABLE IF EXISTS`，就算这里被清理掉也不会崩，
                //  但保持历史原样是更重要的规矩——改历史迁移会让「同一版本号两种库结构」。）
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `craving_log` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "`whatText` TEXT NOT NULL, " +
                        "`reasonCode` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`followUpAnswered` INTEGER NOT NULL, " +
                        "`ateIt` INTEGER NOT NULL)"
                )

                // ---- minimum_action（候选项字典）----
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `minimum_action` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`code` TEXT NOT NULL, " +
                        "`label` TEXT NOT NULL, " +
                        "`emoji` TEXT NOT NULL, " +
                        "`sortOrder` INTEGER NOT NULL, " +
                        "`isPreset` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_minimum_action_code` " +
                        "ON `minimum_action` (`code`)"
                )

                // ---- minimum_action_log（完成记录）----
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `minimum_action_log` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "`actionCode` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_minimum_action_log_date` " +
                        "ON `minimum_action_log` (`date`)"
                )

                // ---- 预置 4 个最小行动（硬编码字面量，理由见本迁移的 KDoc）----
                db.execSQL(
                    "INSERT INTO minimum_action (code, label, emoji, sortOrder, isPreset, createdAt) " +
                        "VALUES ('shoes','穿上运动鞋','👟',0,1,0)," +
                        "('pushup','做 1 个俯卧撑','💪',1,1,0)," +
                        "('stretch','做 1 分钟拉伸','🤸',2,1,0)," +
                        "('downstairs','出门走到楼下','🚶',3,1,0)"
                )
            }
        }

        /**
         * v31 → v32：**删掉嘴馋记录功能**。
         *
         * 用户明确要求「不保留废弃字段」，所以是 DROP 而不是留着不管。
         *
         * ⚠️ `IF EXISTS` 不能省：停在 v30 的设备会先跑 `MIGRATION_30_31` 把表建出来再删，
         * 那是存在的；但万一以后有人清理了 30_31 里那段 CREATE，没有 IF EXISTS 就会崩在升级路上。
         * 一个 DROP 语句多三个词，换的是「这条升级路不可能崩」。
         *
         * ⚠️ 表里的数据**不可恢复**。这是刻意的——功能整个删掉了，数据留着也没有任何入口能读。
         * 发版前已经导出的备份文件里仍然带着它（那份 json 是历史快照，导入时会被忽略）。
         */
        private val MIGRATION_31_32 = object : Migration(31, 32) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `craving_log`")
            }
        }

        /**
         * v32 -> v33：「问问 AI」的对话式记录——assistant 消息上多一列待确认的记录草稿。
         *
         * **给老表 ALTER 加列，所以必须带 DEFAULT `''`**（同 [MIGRATION_26_27]，
         * 与新建表那条「一个字都不能带 DEFAULT」的规矩相反）。
         *
         * 存量行一律落成空串「没有待确认记录」——这正是老消息的真实含义，
         * 不会让任何一条历史回答突然长出一张记录卡。
         */
        private val MIGRATION_32_33 = object : Migration(32, 33) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE chat_message ADD COLUMN draftJson TEXT NOT NULL DEFAULT ''")
            }
        }

        /**
         * v33 -> v34：「最小行动」整个功能下线，两张表一并删除。
         *
         * 和 [MIGRATION_31_32] 删 `craving_log` 是同一套做法（那份 KDoc 里列的几条约定照抄）：
         * 用 `IF EXISTS`、数据**不可恢复**、**不要**回头去动 [MIGRATION_30_31] 里那几句
         * CREATE/INSERT —— 停在 v30 的设备要重放 30→31→32→33→34。
         *
         * 删表而不是留空表：这两张表没有 uid/updatedAt、本来就永不上传云端，
         * `SyncModule` 里也从来没有它们，所以留着只有坏处（读代码的人会以为功能还在）。
         * 真正必须一起清掉的是引用：`SyncScope.accountScoped` 与
         * `HealthRepository.accountScopedClearers` —— 那两处必须**成对**删，
         * 因为 `countAccountScoped()` 会拿表名去跑 `SELECT COUNT(*)`，
         * 留一条就会在每次切账号 / 同步时报错。
         *
         * 旧备份文件里仍带着 `minimumActions` / `minimumActionLogs` 两个键，导入时按未知键
         * 忽略即可（读取一律 `optJSONArray(...) ?: JSONArray()`）。**不要**为此加未知键校验，
         * 那会把老备份变成导不进来。
         */
        private val MIGRATION_33_34 = object : Migration(33, 34) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `minimum_action_log`")
                db.execSQL("DROP TABLE IF EXISTS `minimum_action`")
            }
        }

        /**
         * v35 -> v36：「今日行程」不再把四餐算成行程，删掉那批自动生成的行。
         *
         * ## 为什么只删四餐，不顺手把 `source='auto'` 全删掉
         *
         * 「全删掉让文案重刷、保证全新安装与升级后完全一致」看着更干净，实则是错的：
         *
         * 1. **`hidden = 1` 的体重/打卡行是「用户删过它」的墓碑**。删掉等于升级之后
         *    用户删过的卡自己长回来——而那正是 `ensureAgendaSeeded`「只补不改」
         *    整套设计要保护的不变量，重装/重开都躲不过。
         * 2. 那两行还可能带着**用户改过的时间/标题**。自动项落库的全部意义就是留住这些改动。
         *
         * 代价是升级过的机器上「记录体重」还叫「称体重」、备注还是旧文案，而全新安装是新的。
         * 那只是两行字符串，没有任何代码依赖它（渲染读的是库里的值，常量只影响新补的行），
         * 不值得拿上面两条去换。
         *
         * ⚠️ 也**不要**在这里写 `UPDATE ... SET note = ...` 去把文案刷成新的：
         * 迁移里静默改用户数据是个坏先例，而这个仓库的迁移一直是纯结构性的。
         *
         * 判据用 `refKey`（代码真正用来绑定那一行的身份）**加上** `type`：
         * 单看 `type` 会漏掉理论上 refKey 是 `meal:*` 但 type 被写坏的行，单看 refKey
         * 又读起来不像人话。两个条件都写，SQL 才是它字面上的意思。
         * **不带 `hidden = 0`**：被删掉的那条四餐行也是死键，一起清掉。
         *
         * 全新安装不跑迁移，这里是空操作。
         */
        /**
         * v37：新增 `agenda_reminder`（逐条行程提醒设置）。
         *
         * 纯新增表，**没有数据要搬** —— 老库里这个功能不存在，建空表即可。
         * ⚠️ 字段和 [com.healthdiary.app.data.entity.AgendaReminderEntity] 必须逐个对上，
         * 对不上 Room 的 schema 校验会在启动时直接抛，不是静默降级。
         */
        /**
         * v38：新增 `planned_meal`（食谱方案套用后的「计划餐」）。
         *
         * 纯新增表，没有数据要搬。⚠️ 建表 SQL 是**逐字**从 KSP 生成的 `38.json` 里抄的
         * （只把 `${TABLE_NAME}` 换成实际表名）—— 字段、类型、NOT NULL、DEFAULT
         * 只要有一个字对不上，Room 的 schema 校验就会在启动时直接抛。
         *
         * `createdAt` 带 `DEFAULT 0` 是因为实体上写了 `@ColumnInfo(defaultValue = "0")`；
         * 其余列都不带 DEFAULT，两边必须一致。校验：`python tools/verify_migration.py 37 38`
         */
        private val MIGRATION_37_38 = object : Migration(37, 38) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `planned_meal` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "`dayIndex` INTEGER NOT NULL, " +
                        "`planId` TEXT NOT NULL, " +
                        "`startDate` TEXT NOT NULL, " +
                        "`mealType` TEXT NOT NULL, " +
                        "`foodName` TEXT NOT NULL, " +
                        "`grams` REAL NOT NULL, " +
                        "`kcal` REAL NOT NULL, " +
                        "`protein` REAL NOT NULL, " +
                        "`carb` REAL NOT NULL, " +
                        "`fat` REAL NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL DEFAULT 0)"
                )
            }
        }

        /**
         * v38 -> v39：给 `note` 加三列（模板编号 / 心情等级 / 小角色编号）。
         *
         * **给老表 ALTER 加列，所以非空列必须带 DEFAULT**
         * （同 [MIGRATION_26_27]、[MIGRATION_32_33]；与「新建表一个字都不能带 DEFAULT」
         * 那条规矩正好相反）。两列的 `DEFAULT 0` 也**正是实体上 `@ColumnInfo(defaultValue = "0")`
         * 要求 Room 生成的表结构里就有的值**，两边写法必须逐字一致，否则 Room 打开库时会因
         * schema 差异直接抛 `Migration didn't properly handle: note`。
         * 校验：`python tools/verify_migration.py 38 39`
         *
         * `moodLevel` 是**可空列，不带 DEFAULT** —— 它的 `NULL` 有真实含义（「这条没选心情」），
         * 不是「心情 0 级」。给可空列硬塞一个 DEFAULT 反而会让「没选」和「选了第 0 级」混淆
         * （而且实体那边没声明 defaultValue，两边就对不上了）。
         *
         * **数据零丢失**：三条 ALTER 都是纯加列，不碰任何既有行的既有列。
         * 存量笔记自动变成「模板 0（纸条）+ 无心情 + 角色 0」，条数一行不少。
         * 这也是本次需求「旧笔记自动使用默认模板、无心情」的落点。
         */
        private val MIGRATION_38_39 = object : Migration(38, 39) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `note` ADD COLUMN `templateId` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `note` ADD COLUMN `moodLevel` INTEGER")
                db.execSQL("ALTER TABLE `note` ADD COLUMN `mascotId` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * v39 -> v40：给 `note` 加 `colorId`（纸张颜色编号）。
         *
         * 和 [MIGRATION_38_39] 同一套做法：**给老表 ALTER 加列，非空列必须带 DEFAULT**，
         * 且 `DEFAULT 0` 正是实体上 `@ColumnInfo(defaultValue = "0")` 要求 Room 生成的
         * 表结构里就有的值，两边逐字一致才不会在打开库时被 schema 校验拒掉。
         * 校验：`python tools/verify_migration.py 39 40`
         *
         * `templateId` **这一版不需要改**：它本来就是个 INTEGER，
         * 从「0..3」扩到「0..7」是取值范围的变化，不是表结构的变化。
         * 老笔记的值原样保留 —— 也就是说升级后旧笔记的版式一点没动。
         *
         * **数据零丢失**：纯加列，不碰既有行的既有列。存量笔记一律落成
         * 「颜色 0 = 奶油」，也就是需求说的「旧笔记保持原来的版式，颜色为默认奶油」。
         */
        /**
         * v40 -> v41：「知行」学习模块的四张表。
         *
         * 四张都是**新建表**，所以按本文件的规矩：**一个字都不能带 DEFAULT**
         * （与「给老表 ALTER 加列必须带 DEFAULT」正好相反，见 [MIGRATION_38_39]）。
         * 建表语句要和 Room 依据实体生成的 schema 逐字一致，否则打开库时会被
         * `Migration didn't properly handle` 挡下来。
         * 校验：`python tools/verify_migration.py 40 41`
         *
         * **数据零丢失**：纯新建，不碰任何既有表。没有学习数据的用户升级后
         * 只是多了四张空表。
         *
         * 索引：`study_record` 的 `date` / `planId`（记录是这几张表里唯一会长到几千行的，
         * 今日/本周/日历/计划详情全从这两个入口查）。
         */
        /** v56 -> v57：给 `intimacy_record` 增加多选玩法/道具标签列 `tags` */
        internal val MIGRATION_56_57 = object : Migration(56, 57) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `intimacy_record` ADD COLUMN `tags` TEXT NOT NULL DEFAULT ''")
            }
        }

        internal val MIGRATION_55_56 = object : Migration(55, 56) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE intimacy_photo (recordId INTEGER NOT NULL PRIMARY KEY, ciphertext BLOB NOT NULL, FOREIGN KEY(recordId) REFERENCES intimacy_record(id) ON DELETE CASCADE)")
            }
        }

        /** v54 -> v55：新增血压心率记录表 `blood_pressure_record` 与体检报告档案表 `medical_exam_record` */
        internal val MIGRATION_54_55 = object : Migration(54, 55) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `blood_pressure_record` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "`timeHhmm` TEXT NOT NULL, " +
                        "`systolic` INTEGER NOT NULL, " +
                        "`diastolic` INTEGER NOT NULL, " +
                        "`heartRate` INTEGER, " +
                        "`periodCode` TEXT NOT NULL, " +
                        "`arm` TEXT NOT NULL, " +
                        "`note` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`uid` TEXT NOT NULL DEFAULT '', " +
                        "`updatedAt` INTEGER NOT NULL DEFAULT 0)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_blood_pressure_record_date` " +
                        "ON `blood_pressure_record` (`date`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `medical_exam_record` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`hospital` TEXT NOT NULL, " +
                        "`category` TEXT NOT NULL, " +
                        "`imagePath` TEXT NOT NULL, " +
                        "`summary` TEXT NOT NULL, " +
                        "`itemsJson` TEXT NOT NULL, " +
                        "`abnormalCount` INTEGER NOT NULL, " +
                        "`note` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`uid` TEXT NOT NULL DEFAULT '', " +
                        "`updatedAt` INTEGER NOT NULL DEFAULT 0)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_medical_exam_record_date` " +
                        "ON `medical_exam_record` (`date`)"
                )
            }
        }

        /** v53 -> v54：新增血糖记录表 `blood_sugar_record`（含日期索引） */
        internal val MIGRATION_53_54 = object : Migration(53, 54) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `blood_sugar_record` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "`timeHhmm` TEXT NOT NULL, " +
                        "`slotCode` TEXT NOT NULL, " +
                        "`valueMmol` REAL NOT NULL, " +
                        "`note` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`uid` TEXT NOT NULL DEFAULT '', " +
                        "`updatedAt` INTEGER NOT NULL DEFAULT 0)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_blood_sugar_record_date` " +
                        "ON `blood_sugar_record` (`date`)"
                )
            }
        }

        internal val MIGRATION_52_53 = object : Migration(52, 53) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `food_record` ADD COLUMN `booheeNutrientsJson` TEXT")
            }
        }

        internal val MIGRATION_51_52 = object : Migration(51, 52) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `food_record` ADD COLUMN `booheeCode` TEXT")
            }
        }

        /** 旧体重记录没有称重时间，升级后该列保留为空。 */
        internal val MIGRATION_50_51 = object : Migration(50, 51) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `exercise_record` ADD COLUMN `distanceKm` REAL")
            }
        }

        internal val MIGRATION_49_50 = object : Migration(49, 50) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `meal_plan_target` (`date` TEXT NOT NULL, " +
                        "`planId` TEXT NOT NULL, `startDate` TEXT NOT NULL, `kcal` REAL NOT NULL, " +
                        "`protein` REAL NOT NULL, `carb` REAL NOT NULL, `fat` REAL NOT NULL, PRIMARY KEY(`date`))"
                )
            }
        }

        internal val MIGRATION_48_49 = object : Migration(48, 49) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `body_record` ADD COLUMN `timeHhmm` TEXT")
            }
        }

        /**
         * v42：`favorite_food` 加 `meal` 列（给「我的常吃」按餐次筛用）。
         *
         * **纯加列、不动任何既有数据**：老收藏的 `meal` 落成空串，
         * 在「全部」里照常显示，不被单餐筛选命中 —— 不编一个默认餐次顶上去。
         *
         * ⚠️ `NOT NULL DEFAULT ''` 里的 DEFAULT **不能省**：SQLite 给已有数据的表
         * 加 NOT NULL 列时必须给默认值，否则 ALTER TABLE 直接失败、应用打不开
         * （本项目刻意没有 fallbackToDestructiveMigration，见 build() 上的注释）。
         */
        internal val MIGRATION_47_48 = object : Migration(47, 48) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `agenda_task` (`id` TEXT NOT NULL, `startDate` TEXT NOT NULL, `title` TEXT NOT NULL, `timeHhmm` TEXT NOT NULL, `note` TEXT NOT NULL, `type` TEXT NOT NULL, `weekly` INTEGER NOT NULL, `enabled` INTEGER NOT NULL, `medicineId` TEXT, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `medicine` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `strength` TEXT NOT NULL, `instructions` TEXT NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `medicine_log` (`id` TEXT NOT NULL, `medicineId` TEXT NOT NULL, `name` TEXT NOT NULL, `strength` TEXT NOT NULL, `amount` TEXT NOT NULL, `date` TEXT NOT NULL, `timeHhmm` TEXT NOT NULL, `taskRef` TEXT, PRIMARY KEY(`id`))")
            }
        }

        internal val MIGRATION_46_47 = object : Migration(46, 47) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `body_record` ADD COLUMN `chestCm` REAL")
            }
        }

        internal val MIGRATION_45_46 = object : Migration(45, 46) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `payment_event` (`uid` TEXT NOT NULL, `source` TEXT NOT NULL, `kind` TEXT NOT NULL, `amountCents` INTEGER NOT NULL, `occurredAt` INTEGER NOT NULL, `notificationKey` TEXT NOT NULL, `signature` TEXT NOT NULL, `orderId` TEXT, `merchant` TEXT, `expenseUid` TEXT, `state` TEXT NOT NULL, `refundedCents` INTEGER NOT NULL, PRIMARY KEY(`uid`))")
            }
        }

        private val MIGRATION_44_45 = object : Migration(44, 45) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `food_record` ADD COLUMN `portionReferenceGrams` REAL DEFAULT NULL")
            }
        }

        private val MIGRATION_43_44 = object : Migration(43, 44) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `expense_entry` ADD COLUMN `currency` TEXT NOT NULL DEFAULT 'CNY'")
            }
        }

        private val MIGRATION_42_43 = object : Migration(42, 43) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `note` ADD COLUMN `photosJson` TEXT NOT NULL DEFAULT '[]'")
            }
        }

        private val MIGRATION_41_42 = object : Migration(41, 42) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `favorite_food` ADD COLUMN `meal` TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_40_41 = object : Migration(40, 41) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `study_plan` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`category` TEXT NOT NULL, " +
                        "`goal` TEXT NOT NULL, " +
                        "`dailyMinutes` INTEGER NOT NULL, " +
                        "`startDate` TEXT NOT NULL, " +
                        "`endDate` TEXT NOT NULL, " +
                        "`repeat` TEXT NOT NULL, " +
                        "`repeatDays` TEXT NOT NULL, " +
                        "`customDates` TEXT NOT NULL, " +
                        "`paused` INTEGER NOT NULL, " +
                        "`note` TEXT NOT NULL, " +
                        "`uid` TEXT NOT NULL DEFAULT '', " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL DEFAULT 0)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `study_record` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "`planId` INTEGER NOT NULL, " +
                        "`planName` TEXT NOT NULL, " +
                        "`category` TEXT NOT NULL, " +
                        "`startHhmm` TEXT NOT NULL, " +
                        "`endHhmm` TEXT NOT NULL, " +
                        "`minutes` INTEGER NOT NULL, " +
                        "`content` TEXT NOT NULL, " +
                        "`chapter` TEXT NOT NULL, " +
                        "`note` TEXT NOT NULL, " +
                        "`source` TEXT NOT NULL, " +
                        "`uid` TEXT NOT NULL DEFAULT '', " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL DEFAULT 0)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_record_date` ON `study_record` (`date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_study_record_planId` ON `study_record` (`planId`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `study_timer` (" +
                        "`id` INTEGER NOT NULL, " +
                        "`planId` INTEGER NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`startedAt` INTEGER NOT NULL, " +
                        "`startDate` TEXT NOT NULL, " +
                        "`accumulatedMs` INTEGER NOT NULL, " +
                        "`resumedAt` INTEGER NOT NULL, " +
                        "`paused` INTEGER NOT NULL, " +
                        "`saved` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `study_reminder` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`type` TEXT NOT NULL, " +
                        "`timeHhmm` TEXT NOT NULL, " +
                        "`weekdays` TEXT NOT NULL, " +
                        "`enabled` INTEGER NOT NULL, " +
                        "`planId` INTEGER NOT NULL, " +
                        "`label` TEXT NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL DEFAULT 0)"
                )
            }
        }

        private val MIGRATION_39_40 = object : Migration(39, 40) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `note` ADD COLUMN `colorId` INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_36_37 = object : Migration(36, 37) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `agenda_reminder` (" +
                        "`key` TEXT NOT NULL, " +
                        "`offsetMin` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`key`))"
                )
            }
        }

        private val MIGRATION_35_36 = object : Migration(35, 36) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "DELETE FROM `agenda_item` WHERE `source` = 'auto' " +
                        "AND (`refKey` LIKE 'meal:%' " +
                        "OR `type` IN ('breakfast', 'lunch', 'dinner', 'bedtime'))"
                )
            }
        }

        /**
         * v34 -> v35：「今日行程」新表。
         *
         * **新建表，所以一个字都不能带 DEFAULT**（同 [MIGRATION_28_29]、[MIGRATION_29_30]
         * 的规矩；只有给老表 ALTER 加列才用 DEFAULT）。下面 `uid` / `updatedAt` 两列的
         * `DEFAULT ''` / `DEFAULT 0` 是**实体上的 `@ColumnInfo(defaultValue=...)` 要求 Room
         * 生成的表结构里就有**，不是这里额外加的——两边写法必须逐字一致，否则 Room 打开库时
         * 会因 schema 不匹配直接抛错（`verify_migration.py` 会比对）。
         *
         * 它是一张**纯本机**的表：没有对应的 `SyncModule`，永不上传云端。
         * 但换账号时必须清（内容描述的是「这个人」），所以 `SyncScope.accountScoped`
         * 与 `HealthRepository.accountScopedClearers` 两处都登记了 `agenda_item`。**
         * 老用户升级**零丢失**：新表是空的，用户在旧版本里没有任何行程数据。
         */
        private val MIGRATION_34_35 = object : Migration(34, 35) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `agenda_item` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "`type` TEXT NOT NULL, " +
                        "`timeHhmm` TEXT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`note` TEXT NOT NULL, " +
                        "`source` TEXT NOT NULL, " +
                        "`refKey` TEXT NOT NULL, " +
                        "`done` INTEGER NOT NULL, " +
                        "`hidden` INTEGER NOT NULL, " +
                        "`uid` TEXT NOT NULL DEFAULT '', " +
                        "`updatedAt` INTEGER NOT NULL DEFAULT 0)"
                )
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "health_diary.db")
                .addMigrations(
                    MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5,
                    MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10,
                    MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15,
                    MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19,
                    MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23,
                    MIGRATION_23_24, MIGRATION_24_25, MIGRATION_25_26, MIGRATION_26_27,
                    MIGRATION_27_28, MIGRATION_28_29, MIGRATION_29_30, MIGRATION_30_31,
                    MIGRATION_31_32, MIGRATION_32_33, MIGRATION_33_34, MIGRATION_34_35,
                    MIGRATION_35_36, MIGRATION_36_37, MIGRATION_37_38, MIGRATION_38_39,
                    MIGRATION_39_40, MIGRATION_40_41, MIGRATION_41_42, MIGRATION_42_43, MIGRATION_43_44, MIGRATION_44_45,
                    MIGRATION_45_46, MIGRATION_46_47, MIGRATION_47_48, MIGRATION_48_49, MIGRATION_49_50, MIGRATION_50_51, MIGRATION_51_52, MIGRATION_52_53, MIGRATION_53_54, MIGRATION_54_55, MIGRATION_55_56, MIGRATION_56_57
                )
                // ⚠️ 刻意**不**调 fallbackToDestructiveMigration()。
                //
                // 它的语义是「找不到升级路径时，把库整个删掉重建」——静默丢数据，
                // 用户只会发现记录没了，不会有任何报错。对本 App（纯本地、无云同步、
                // 丢了就是永久丢失）这是最坏的一种失败方式。
                //
                // 去掉之后，若哪天改了表结构却忘了写 Migration，Room 会在打开时直接抛
                // `IllegalStateException: A migration from X to Y was required but not found`，
                // 应用**打不开**。这是故意的：崩得响亮，且数据还在；补一条 Migration 就好。
                // 静默清空 vs 打不开 —— 后者可恢复，前者不可逆。
                //
                // 同理不加 fallbackToDestructiveMigrationOnDowngrade()：装到更低版本的包时
                // 宁可报错，也不要为了「能跑起来」把用户数据抹了。
                .build()
    }
}
