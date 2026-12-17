package com.healthdiary.app.data

import com.healthdiary.app.util.encodePreferences
import com.healthdiary.app.util.decodePreferences
import com.healthdiary.app.util.putPortable
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.healthdiary.app.ui.theme.AppTheme
import com.healthdiary.app.data.ai.ChatPreferences
import com.healthdiary.app.data.ai.PreferenceChange
import com.healthdiary.app.util.FoodCategory
import com.healthdiary.app.util.MealPlan
import com.healthdiary.app.util.recommend.DEFAULT_EXERCISE_TAGS
import com.healthdiary.app.util.recommend.ExerciseDuration
import com.healthdiary.app.util.recommend.ExerciseMatcher
import com.healthdiary.app.util.recommend.FoodBudget
import com.healthdiary.app.util.recommend.FoodRules
import com.healthdiary.app.util.recommend.RecommendPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")
private val guestTrialLock = Any()

/** 「AI 推荐设置」的存储版本。以后字段语义变了就 +1，让 `recommendPrefs` 重新走一次迁移分支 */
private const val REC_PREFS_VERSION = 1

/** 用户在本机填写的 AI 运行时配置（明文存 DataStore，卸载即清；未填则回落编译期 BuildConfig） */
data class AiRuntimePrefs(
    val provider: String = "",
    val apiKey: String = "",
    val baseUrl: String = "",
    val model: String = ""
)

/**
 * 「今日行程」自动任务的偏好快照。
 *
 * 打包成一个对象而不是三个独立的 Flow：那条合成 Flow 已经要接日期、运动计划、
 * 计划条目、完成记录，`combine` 最多接 5 个，三个输入拆开就超了。
 *
 * ⚠️ 默认值**必须**与 [SettingsStore.agendaWeightEnabled] / [SettingsStore.agendaCheckinEnabled]
 * 里 `?:` 的兜底一致，否则首帧（DataStore 还没读出来时）界面会闪一下。
 */
data class AgendaAutoPrefs(
    val weightEnabled: Boolean = true,
    val checkinEnabled: Boolean = true,
    val exerciseTime: String = MealPlan.DEFAULT_EXERCISE_TIME
)

/** 云端抠图配置快照（火山引擎视觉智能） */
data class CutoutPrefs(
    val accessKey: String = "",
    val secretKey: String = "",
    val reqKey: String = "",
    /**
     * 云端分割开关：true = 优先走云端（失败回退本地），false = 始终本地模型。
     * 默认 false，保持「抠图默认在本机完成」的隐私承诺。
     */
    val cloudFirst: Boolean = false
) {
    /** AK/SK 都填了才算配置完成——只填一半时云端那条路必然失败 */
    val isConfigured: Boolean get() = accessKey.isNotBlank() && secretKey.isNotBlank()
}

/**
 * 今日安排快照（date 为存储日，foods=可吃清单，todos=运动待办）。
 *
 * [mealVariant] 是四餐套餐文案取第几套。**必须存下来**，否则计划页换过几组之后
 * 显示第 N 套、而饮食页/每日评估还在读第 0 套——同一顿饭两个页面两个说法，
 * 这正是 [com.healthdiary.app.util.MealPlan] 注释里反复警告过的那类不一致。
 */
data class PlanTodayBox(
    val date: String,
    val mealVariant: Int = 0,
    /**
     * 今天哪几餐已经吃过了（[com.healthdiary.app.util.MealSlot.id] 的集合）。
     *
     * 计划页的「已吃 X / 4 餐」就靠它，**跨天由 [date] 自动失效**（读的时候日期对不上
     * 一律当空，见 [SettingsStore.planToday]）——所以不用额外写「每天清一次」的逻辑。
     *
     * 以前这里存的是 `foods` / `todos`（用户勾选的可吃清单和运动待办）。
     * 清单下线后两个字段都没人读了，一并删掉；老值里那两个键会被忽略，
     * 读出来就是「一餐都没吃」，正是我们要的语义。
     */
    val mealsDone: List<String> = emptyList()
)

/**
 * 搭子自定义名称的长度上限。
 *
 * 比服务端给「我的状态」的 60 字短得多：它只用来在卡片上占一行，
 * 太长会挤掉后面的状态标签。**放文件级而不是 companion**：SettingsStore 已经有一个
 * private companion object（放 DataStore 的 key），Kotlin 一个类只允许一个。
 */
const val MAX_BUDDY_NAME = 12

/** 本地设置：主题模式、喝水目标、AI 服务配置（全部保存在设备本地） */
internal data class HomeContentVisibility(val weightProgress: Boolean, val agenda: Boolean)

class SettingsStore(private val context: Context, private val store: DataStore<Preferences> = context.dataStore) {
    internal fun routinePreferences() = RoutineContext.preferences(context)
    // Session identity, credentials and device authentication never travel with content.
    private val localPrivacyKeys = setOf("intimacy_intro_seen", "lock_intimacy", "lock_period")
    private fun portableSetting(name: String) = name !in localPrivacyKeys && name != "data_owner" &&
        !name.startsWith("sync_") && !name.startsWith("member_") &&
        name !in setOf("ai_api_key", "ai_keys_map", "cutout_ak", "cutout_sk")

    suspend fun exportPortablePreferences(): JSONObject = encodePreferences(
        store.data.first().asMap().entries.filter { portableSetting(it.key.name) && !retiredHomeSetting(it.key.name) }
            .associate { it.key.name to it.value })

    suspend fun restorePortablePreferences(data: JSONObject) {
        val values = decodePreferences(data).filterKeys { it !in localPrivacyKeys }
        require(values.keys.all(::portableSetting)) { "备份包含不可迁移的账号凭证" }
        store.edit { target ->
            target.asMap().keys.filter { portableSetting(it.name) }.forEach { target.remove(it) }
            values.forEach { (name, value) -> if (!retiredHomeSetting(name)) target.putPortable(name, value) }
        }
    }

    private fun retiredHomeSetting(name: String): Boolean = name.startsWith("greet_") ||
        name.startsWith("ai_feedback_") || name == "home_greeting_visible" || name == "custom_feedback_lines"

    private val reminderStateKey = stringPreferencesKey("global_reminder_states_v1")

    private fun reminderScope(d: Preferences): String =
        d[KEY_DATA_OWNER].orEmpty()

    private fun reminderStorageId(d: Preferences, event: ReminderEvent): String =
        ReminderState.storageId(reminderScope(d), event)

    fun reminderStatus(event: ReminderEvent): Flow<ReminderStatus?> = store.data.map { d ->
        val all = JSONObject(d[reminderStateKey] ?: "{}")
        all.optJSONObject(reminderStorageId(d, event))?.let { ReminderState.decode(event, it) }
    }

    /**
     * 合并一次提醒状态更新。编解码与合并语义都在 [ReminderState] 里（纯函数、有单测），
     * 这里只负责「读出来 → 合并 → 写回去」这件 DataStore 的事。
     *
     * ⚠️ `edit` 里是**串行**的：并发的两次 update 不会互相覆盖（后一次从刚落盘的 JSON 里
     * 重新取 previous）。所以调用方不需要自己去防重入。
     */
    suspend fun updateReminder(event: ReminderEvent, view: Boolean = false,
        handled: Boolean = false, completed: Boolean = false, posted: Boolean = false) {
        store.edit { d ->
            val all = JSONObject(d[reminderStateKey] ?: "{}")
            val key = reminderStorageId(d, event)
            val previous = all.optJSONObject(key)?.let { ReminderState.decode(event, it) }
            val next = ReminderState.merge(
                event = event, previous = previous,
                view = view, handled = handled, completed = completed, posted = posted,
                now = System.currentTimeMillis()
            )
            all.put(key, ReminderState.encode(next))
            d[reminderStateKey] = all.toString()
        }
    }


    object ThemeMode {
        const val SYSTEM = "system"
        const val LIGHT = "light"
        const val DARK = "dark"
    }

    object BgScale {
        const val CROP = "crop"      // 填充裁剪并居中
        const val INSIDE = "inside"  // 完整显示并居中
    }

    private companion object {
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_THEME_ID = stringPreferencesKey("theme_id")

        val KEY_CHAT_INTRO_SEEN = booleanPreferencesKey("chat_intro_seen")
        val KEY_WATER_GOAL = intPreferencesKey("water_goal_ml")
        val KEY_BG_IMAGE_PATH = stringPreferencesKey("bg_image_path")
        val KEY_BG_VERSION = intPreferencesKey("bg_version")
        val KEY_BG_OPACITY = floatPreferencesKey("bg_opacity")
        val KEY_BG_OVERLAY = floatPreferencesKey("bg_overlay")
        val KEY_BG_SCALE = stringPreferencesKey("bg_scale")
        // 全局背景的内置纹理（BgTexture.id，代码绘制、无素材文件）；"none" = 不铺纹理
        val KEY_BG_TEXTURE = stringPreferencesKey("bg_texture")
        val KEY_PAPER_STRENGTH = stringPreferencesKey("paper_strength")
        val KEY_WALLPAPER_STYLE = stringPreferencesKey("wallpaper_style_v2")
        val KEY_WALLPAPER_X = floatPreferencesKey("wallpaper_x")
        val KEY_WALLPAPER_Y = floatPreferencesKey("wallpaper_y")
        val KEY_WALLPAPER_SMART = booleanPreferencesKey("wallpaper_smart")
        val KEY_WALLPAPER_ALPHA = floatPreferencesKey("wallpaper_alpha")
        val KEY_WALLPAPER_SOFT = booleanPreferencesKey("wallpaper_soft")
        val KEY_WALLPAPER_TEXT = booleanPreferencesKey("wallpaper_text")
        val KEY_COLLAGE_TEMPLATE_ORIGINAL = stringPreferencesKey("collage_template_original")
        val KEY_APP_FONT = stringPreferencesKey("app_font_id")
        val KEY_HOME_WEIGHT_PROGRESS = booleanPreferencesKey("home_weight_progress_visible")
        val KEY_HOME_AGENDA = booleanPreferencesKey("home_agenda_visible")
        val KEY_HOME_LAYOUT_JSON = stringPreferencesKey("home_layout_json")
        val KEY_HEALTH_AUTO_SYNC = booleanPreferencesKey("health_auto_sync")
        val KEY_COLLAGE_DRAFT = stringPreferencesKey("collage_draft")
        val KEY_AVATAR_SET = booleanPreferencesKey("avatar_set")
        // 头像版本号：头像文件是固定名，只能靠版本号让界面知道「图换了」（同 bg_version 的思路）
        val KEY_AVATAR_VERSION = intPreferencesKey("avatar_version")
        val KEY_AI_ADVICE = booleanPreferencesKey("ai_advice")

        /** 每日行程提醒开关 */
        val KEY_REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")

        /** 提醒时间，`HH:mm` **必须补零** —— 和 MealPlan.isValidTime 同一口径 */
        val KEY_REMINDER_TIME = stringPreferencesKey("reminder_time")
        // 「今日行程」里两个系统任务是否显示。缺省开（见下面 Flow 的 KDoc）——
        // 这一页默认要有东西，不能一打开就是空的
        val KEY_AGENDA_WEIGHT = booleanPreferencesKey("agenda_weight")
        val KEY_AGENDA_CHECKIN = booleanPreferencesKey("agenda_checkin")
        val KEY_PHOTO_SCAN = booleanPreferencesKey("photo_scan")
        // 隐私模块（亲密记录）进入验证开关。
        // ⚠️ 刻意**不**进 BackupManager 的设置段：备份文件是用户可分享的，
        // 「这个模块开了锁」本身就是一条隐私元数据（同 AI Key 的排除理由）。
        val KEY_INTIMACY_INTRO = booleanPreferencesKey("intimacy_intro_seen")
        val KEY_LOCK_INTIMACY = booleanPreferencesKey("lock_intimacy")
        // 周期记录（生理期）进入验证开关。与亲密记录**各自独立**：
        // 共用一个的话，在亲密记录里验证过就能直接进周期记录，等于两个模块互相漏。
        // ⚠️ 同样刻意不进 BackupManager 的设置段，理由同 KEY_LOCK_INTIMACY
        val KEY_LOCK_PERIOD = booleanPreferencesKey("lock_period")
        // 是否允许周期记录页使用 AI 点评。
        // **默认关**：关着的时候走本地兜底句，一个字节都不发出去。
        // 开了之后也**只发这一个 bit**——日期、症状、经量一律不上行。
        val KEY_PERIOD_IN_AI = booleanPreferencesKey("period_in_ai")
        // 周期记录的第一步设置：用户自报的周期/经期天数（0 = 没填 / 跳过了）。
        // 只在「记录不足 3 个周期」时用作先验，够 3 个周期后自动改用实测数据。
        // 同 KEY_LOCK_PERIOD，不进备份的设置白名单
        val KEY_PERIOD_CYCLE_DAYS = intPreferencesKey("period_cycle_days")
        val KEY_PERIOD_PERIOD_DAYS = intPreferencesKey("period_period_days")
        // 是否走过（或跳过了）那一步设置。只用来决定首次进入要不要弹
        val KEY_PERIOD_SETUP_DONE = booleanPreferencesKey("period_setup_done")
        // AI 运行时服务配置（用户在 App 内填写；优于编译期 local.properties 配置）
        val KEY_AI_PROVIDER = stringPreferencesKey("ai_provider")
        val KEY_AI_API_KEY = stringPreferencesKey("ai_api_key")
        val KEY_AI_BASE_URL = stringPreferencesKey("ai_base_url")
        val KEY_AI_MODEL = stringPreferencesKey("ai_model")
        val KEY_AI_KEYS_MAP = stringPreferencesKey("ai_keys_map")   // JSON：各服务商各自保存的 Key
        // 识别页专用模型覆盖："providerId|modelId"；空 = 跟随「设置→AI 服务」的全局模型。
        // 单独存一份，是为了不让「为识别换个模型」把 AI 建议/报表的模型一起改掉。
        val KEY_SCAN_MODEL = stringPreferencesKey("scan_model_choice")
        // 精细识别：送 AI 的图长边 900→1600、画质 82→88。默认关（更慢更费），
        // 多菜/小碟/包装标签字小时才值得开。
        val KEY_SCAN_FINE = booleanPreferencesKey("scan_fine_detail")
        // 云端抠图（火山引擎视觉智能）：AK/SK 与分割模式
        val KEY_CUTOUT_AK = stringPreferencesKey("cutout_ak")
        val KEY_CUTOUT_SK = stringPreferencesKey("cutout_sk")
        val KEY_CUTOUT_REQ_KEY = stringPreferencesKey("cutout_req_key")
        val KEY_CUTOUT_CLOUD_FIRST = booleanPreferencesKey("cutout_cloud_first")

        // ⚠️ 和 AI Key、火山 AK/SK 同一条规矩：**绝不进备份**。
        // 备份文件是用户会存到本地、发给自己的一份快照，而 token 等价于账号密码，
        // 泄漏等于别人能读写这个账号的全部健康数据（见 BackupManager 设置段的白名单）。
        val KEY_SYNC_EMAIL = stringPreferencesKey("sync_email")

        // ---- 会员 ----
        // 缓存的是**服务端签过名的凭证原文**（`credential`）与签名。两者一起存、一起用：
        // 客户端的验签是拿公钥验这段原文，所以拆开存没有意义。
        // ⚠️ 同样**不进备份**：带上它等于把「会员」一起送给别人。



        /**
         * 本机这份数据**属于谁**（见 [DataOwner]）。
         *
         * ⚠️ 它和上面两个键的规矩不同：**退出登录时不清**。
         * 那两项描述「现在登录着谁」，这一项描述「本机数据是谁的」——退出登录后
         * 数据还在本机，归属就没变。界面据此进入只读态（`归属 != Guest && token 为空`）。
         *
         * 值形如 `bound:foo@bar.com` / `pending:foo@bar.com`，空 = 游客。
         */
        val KEY_DATA_OWNER = stringPreferencesKey("data_owner")

        /** [KEY_DATA_OWNER] 的两个前缀。改它们等于换存储格式，要考虑老值怎么办 */
        const val OWNER_BOUND = "bound:"
        const val OWNER_PENDING = "pending:"
        // 「**曾经**登录成功过」。和 token 分开存是刻意的：
        // 退出登录会清 token，但「这个用户已经知道有云同步这回事了」不该被抹掉——
        // 首页那条「建议登录」的提醒就是靠它永久闭嘴的。用 token 判的话，
        // 用户一退出登录提醒就又冒出来，等于在逼人重新登录。

        // 上次点「暂不」的时间（epoch 毫秒，0 = 从没点过）。
        // 存时间点而不是布尔值：「隔 7 天再提一次」就只是改一个比较常数，
        // 不用再维护一套「第几次提醒」的状态机。


        // 首页「上周回顾」卡：用户关掉的是**哪一周**的那张卡（存上周一的 yyyy-MM-dd，空串 = 没关过）。
        // 存「周」而不是时间戳：关掉只对那一周有效，下周那张是全新的卡、该出现就出现，
        // 不必再维护「隔几天再提一次」的状态机（对比上面那个存时间戳的同步提醒）。
        val KEY_WEEKLY_REVIEW_DISMISSED_WEEK = stringPreferencesKey("weekly_review_dismissed_week")


        // 授权关系一概不存本机（本机镜像会分叉，且分叉方向是「开关显示关、实际开着」，
        // 隐私设置显示错误的状态比没有这个设置更糟），全部现读服务端。



        // 列表当前用的筛选 / 排序（存枚举名）。见 SettingsStore.buddyFilter 的说明
        val KEY_STUDY_CATEGORIES = stringPreferencesKey("study_categories")
        val KEY_PROFILE_TOOL_ORDER = stringPreferencesKey("profile_tool_order")



        val KEY_BADGE_MILESTONE_SHOWN = intPreferencesKey("badge_milestone_shown")
        val KEY_NICKNAME = stringPreferencesKey("nickname")
        val KEY_EQUIPPED_BADGE = stringPreferencesKey("equipped_badge")
        // 佩戴中的徽章（**旧格式**）：JSON 对象 {"nickname":"badgeId",...}，一个位置最多一个。
        // 只作为迁移来源保留，迁移跑过一次之后不再写入。
        val KEY_WORN_BADGES = stringPreferencesKey("worn_badges")
        // 佩戴中的徽章（**当前格式**）：JSON 数组 ["badgeA","badgeB"]，**顺序就是佩戴顺序**。
        // 数量不限（2026-10-14 起从「三个固定位置」改成有序列表）。
        val KEY_WORN_BADGE_ORDER = stringPreferencesKey("worn_badge_order")
        // 专属减肥计划参数（0/默认=未设置，沿用档案）
        val KEY_PLAN_DEFICIT = intPreferencesKey("plan_deficit_kcal")
        val KEY_PLAN_WEEKS = intPreferencesKey("plan_weeks")
        val KEY_PLAN_EXERCISE_LEVEL = intPreferencesKey("plan_exercise_level")
        // 四餐制的时间偏好：JSON {"breakfast":"07:30","lunch":"12:00","dinner":"18:30",
        // "bedtime":"21:30","exercise":"19:30"}。缺项/坏值一律回落到默认时间（见 MealPlan）
        val KEY_PLAN_MEAL_TIMES = stringPreferencesKey("plan_meal_times")
        // 每日开销：按月生活费预算，JSON {"yyyy-MM": 金额}
        val KEY_MONTH_BUDGET = stringPreferencesKey("month_budget_json")
        val KEY_EXPENSE_CURRENCY = stringPreferencesKey("expense_currency")
        val KEY_EXPENSE_RECORD_CURRENCY = stringPreferencesKey("expense_record_currency")
        /**
         * 「我的本子」：**已经拿到手的月份**，CSV（`2026-09,2026-10`）。
         *
         * ⚠️ 这**不是**一笔可重算的缓存。它是「只要拿到就永远算数」的账：
         * 用户把某个月的笔记删到不足 8 篇之后，本子仍然要在书架上。
         * 光靠笔记实时统计做不到这一点（删掉的行查不回来），所以必须落到这里。
         * 规则与并集语义见 `NoteBooks.mergeEarned`，那里的单测把「删了也还在」钉死了。
         *
         * 不新建表是需求要求的；DataStore 里存两个 CSV 既满足「不加表」，
         * 又不会随笔记增删而漂。
         */
        val KEY_NOTE_BOOK_EARNED = stringPreferencesKey("note_book_earned")
        /** 「我的本子」：**红点已经消掉的月份**，CSV。红点 = 已获得 − 已看过 */
        val KEY_NOTE_BOOK_SEEN = stringPreferencesKey("note_book_seen")
        /**
         * 写笔记时**上次选的版式与纸张颜色**。
         *
         * 需求要求「新建笔记默认使用上一次选择的版式和颜色」—— 这是一个**跨笔记**记忆，
         * 不属于任何一条笔记，所以放设置里而不是放 `note` 表。
         */
        val KEY_NOTE_LAST_TEMPLATE = intPreferencesKey("note_last_template")
        val KEY_NOTE_LAST_COLOR = intPreferencesKey("note_last_color")
        // 每日步数（截图/识别写入；不占首页、不进备份），JSON {"yyyy-MM-dd": 步数}
        val KEY_STEPS_MAP = stringPreferencesKey("steps_map")
        // 专属计划“口味偏好”：喜欢的食物分类 / 运动名（JSON 字符串数组）
        val KEY_PLAN_FAV_CATEGORIES = stringPreferencesKey("plan_fav_categories")
        val KEY_PLAN_FAV_EXERCISES = stringPreferencesKey("plan_fav_exercises")
        // 自定义菜 / 运动
        val KEY_PLAN_FAV_CUSTOM_FOODS = stringPreferencesKey("plan_fav_custom_foods")
        val KEY_PLAN_FAV_CUSTOM_EXERCISES = stringPreferencesKey("plan_fav_custom_exercises")
        // 今日安排（可吃清单 + 运动待办）：JSON {"date":"yyyy-MM-dd","foods":[...],"todos":[...]}
        val KEY_PLAN_TODAY = stringPreferencesKey("plan_today")
        // ---- 「AI 推荐设置」----
        // 「我平时有什么条件」——取代上面那对 plan_fav_*（那是「我喜欢什么」，语义完全不同）。
        // 除 saved_at / version 外全是 JSON 字符串数组或档位 id 字符串
        val KEY_PLAN_REC_DINING = stringPreferencesKey("plan_rec_dining")
        val KEY_PLAN_REC_BUDGET = stringPreferencesKey("plan_rec_budget")
        val KEY_PLAN_REC_FOODS = stringPreferencesKey("plan_rec_foods")
        val KEY_PLAN_REC_FOOD_CUSTOM = stringPreferencesKey("plan_rec_food_custom")
        val KEY_PLAN_REC_AVOID = stringPreferencesKey("plan_rec_avoid")
        val KEY_PLAN_REC_AVOID_TEXT = stringPreferencesKey("plan_rec_avoid_text")
        val KEY_PLAN_REC_EXERCISE = stringPreferencesKey("plan_rec_exercise")
        val KEY_PLAN_REC_EXE_CUSTOM = stringPreferencesKey("plan_rec_exe_custom")
        val KEY_PLAN_REC_DURATION = stringPreferencesKey("plan_rec_duration")
        val KEY_PLAN_REC_SAVED_AT = longPreferencesKey("plan_rec_saved_at")
        // 液态玻璃主题：是否做实时高斯模糊。false = 降级成半透明叠加（低端机省 GPU）
        val KEY_GLASS_BLUR = booleanPreferencesKey("glass_blur")
        // 迁移标记：**只要它非空就永不迁移**。刻意用独立键而不是 savedAt——
        // 迁移产物的 savedAt=0（用户还没点过保存），拿它当判据会导致每次读都重算迁移
        val KEY_PLAN_REC_VERSION = intPreferencesKey("plan_rec_version")
        // 我的页侧滑抽屉的快捷入口（用户可增删/拖拽排序）：JSON 字符串数组，**有序**
        val KEY_PROFILE_SHORTCUTS = stringPreferencesKey("profile_shortcuts")
        // 已经放过烟花的「减满 N kg」里程碑（N 是 5 的倍数）。见 weightMilestoneShown
        val KEY_WEIGHT_MILESTONE_SHOWN = intPreferencesKey("weight_milestone_shown")
        // 最后一次弹「解锁徽章」恭喜弹窗的日期：同一天最多弹一次
        val KEY_BADGE_POPUP_DATE = stringPreferencesKey("badge_popup_date")
        // 昵称颜色：空 = 不变（默认）。见 NicknameColor
        val KEY_NICKNAME_COLOR = stringPreferencesKey("nickname_color")
        // 「我的」页「所有工具」里用户挑出来的功能：JSON 字符串数组，**有序**
        val KEY_ALL_TOOLS = stringPreferencesKey("all_tools")
        val KEY_LIFE_TOOLS_ADDED = booleanPreferencesKey("life_tools_added_v1")
        // 「全部工具」列表里用户拖出来的顺序。和 `all_tools`（常用工具有哪些、什么顺序）
        // 是**两套**，需求明确要求两者互不干扰。
        val KEY_DISCOVERY_TOOLS = stringPreferencesKey("discovery_tools")
        val KEY_ALL_TOOLS_ORDER = stringPreferencesKey("all_tools_order")
        val KEY_TOOLS_EXPANDED = booleanPreferencesKey("profile_tools_expanded")
        val KEY_ACTIVITY_GOALS = stringPreferencesKey("activity_goals")
        val KEY_ACTIVITY_RINGS_COMPACT = booleanPreferencesKey("activity_rings_compact")
        val KEY_BADGE_DATES = stringPreferencesKey("badge_earned_dates")
        val KEY_BADGE_ALBUM_SEEN = stringPreferencesKey("badge_album_seen")
        val KEY_REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
    }

    val themeMode: Flow<String> = store.data.map { it[KEY_THEME_MODE] ?: SceneDefaults.THEME_MODE }
    // 兜底值指向 AppTheme 的默认项，别再写死字符串：
    // 这里以前写的是 "green"，那套主题早删了，新装用户会拿到一个解析不出来的 id
    val themeId: Flow<String> = store.data.map { it[KEY_THEME_ID] ?: SceneDefaults.THEME_ID }
    internal val chatIntroSeen: Flow<Boolean> = store.data.map { it[KEY_CHAT_INTRO_SEEN] ?: false }

    internal suspend fun markChatIntroSeen() {
        store.edit { it[KEY_CHAT_INTRO_SEEN] = true }
    }

    val waterGoalMl: Flow<Int> = store.data.map { it[KEY_WATER_GOAL] ?: 2000 }

    val bgImagePath: Flow<String> = store.data.map { it[KEY_BG_IMAGE_PATH] ?: "" }
    val bgVersion: Flow<Int> = store.data.map { it[KEY_BG_VERSION] ?: 0 }
    val bgOpacity: Flow<Float> = store.data.map { it[KEY_BG_OPACITY] ?: SceneDefaults.BG_OPACITY }
    val bgOverlay: Flow<Float> = store.data.map { it[KEY_BG_OVERLAY] ?: SceneDefaults.BG_OVERLAY }
    val bgScale: Flow<String> = store.data.map { it[KEY_BG_SCALE] ?: SceneDefaults.BG_SCALE }

    /** 全局背景纹理的 id（见 `ui/theme/BgTextures.kt`）；默认 "none" */
    val paperStrength = store.data.map { it[KEY_PAPER_STRENGTH] ?: "standard" }
    suspend fun setPaperStrength(id: String) { store.edit { it[KEY_PAPER_STRENGTH] = id } }
    val bgTexture: Flow<String> = store.data.map { it[KEY_BG_TEXTURE] ?: SceneDefaults.BG_TEXTURE }

    internal val homeContentVisibility: Flow<HomeContentVisibility> = store.data.map { prefs ->
        HomeContentVisibility(weightProgress = prefs[KEY_HOME_WEIGHT_PROGRESS] ?: true,
            agenda = prefs[KEY_HOME_AGENDA] ?: true)
    }.distinctUntilChanged()

    val homeWeightProgressVisible: Flow<Boolean> = homeContentVisibility.map { it.weightProgress }
    suspend fun setHomeWeightProgressVisible(visible: Boolean) {
        store.edit { it[KEY_HOME_WEIGHT_PROGRESS] = visible }
        BootSnapshot.putHomeVisibility(context, "home_weight_progress_visible", visible)
    }
    val homeAgendaVisible: Flow<Boolean> = homeContentVisibility.map { it.agenda }
    suspend fun setHomeAgendaVisible(visible: Boolean) {
        store.edit { it[KEY_HOME_AGENDA] = visible }
        BootSnapshot.putHomeVisibility(context, "home_agenda_visible", visible)
    }

    /** 首页自定义卡片排布（模块开关、横条/方形尺寸与顺序，JSON 持久化）。 */
    val homeLayoutJson: Flow<String> = store.data.map { it[KEY_HOME_LAYOUT_JSON] ?: "" }.distinctUntilChanged()
    suspend fun setHomeLayoutJson(json: String) {
        store.edit { it[KEY_HOME_LAYOUT_JSON] = json }
    }

    val wallpaperStyle = store.data.map { it[KEY_WALLPAPER_STYLE] ?: "auto" }
    val wallpaperX = store.data.map { (it[KEY_WALLPAPER_X] ?: .5f).coerceIn(0f, 1f) }
    val wallpaperY = store.data.map { (it[KEY_WALLPAPER_Y] ?: .5f).coerceIn(0f, 1f) }
    suspend fun setWallpaperStyle(value: String) { store.edit { it[KEY_WALLPAPER_STYLE] = value }; BootSnapshot.putWallpaperStyle(context, value) }
    suspend fun setWallpaperPosition(x: Float, y: Float) { store.edit { it[KEY_WALLPAPER_X] = x.coerceIn(0f, 1f); it[KEY_WALLPAPER_Y] = y.coerceIn(0f, 1f) }; BootSnapshot.putWallpaperPosition(context, x.coerceIn(0f, 1f), y.coerceIn(0f, 1f)) }
    val wallpaperSmart = store.data.map { it[KEY_WALLPAPER_SMART] ?: true }
    val wallpaperAlpha = store.data.map { it[KEY_WALLPAPER_ALPHA] ?: .86f }
    val wallpaperSoft = store.data.map { it[KEY_WALLPAPER_SOFT] ?: false }
    val wallpaperText = store.data.map { it[KEY_WALLPAPER_TEXT] ?: true }
    suspend fun setWallpaperSmart(value: Boolean) { store.edit { it[KEY_WALLPAPER_SMART] = value } }
    suspend fun setWallpaperAlpha(value: Float) { store.edit { it[KEY_WALLPAPER_ALPHA] = value.coerceIn(.25f, .95f) }; BootSnapshot.putWallpaperAlpha(context, value.coerceIn(.25f, .95f)) }
    suspend fun setWallpaperSoft(value: Boolean) { store.edit { it[KEY_WALLPAPER_SOFT] = value }; BootSnapshot.putWallpaperSoft(context, value) }
    suspend fun setWallpaperText(value: Boolean) { store.edit { it[KEY_WALLPAPER_TEXT] = value } }
    val collageTemplateOriginal = store.data.map { it[KEY_COLLAGE_TEMPLATE_ORIGINAL] ?: "" }
    suspend fun setCollageTemplateOriginal(value: String) { store.edit { it[KEY_COLLAGE_TEMPLATE_ORIGINAL] = value } }
    val appFontId = store.data.map { it[KEY_APP_FONT] ?: com.healthdiary.app.data.fonts.BundledFonts.NEOXIHEI }
    suspend fun setAppFontId(value: String) { store.edit { it[KEY_APP_FONT] = value } }
    suspend fun resetAppFontIfSelected(id: String) {
        store.edit { if (it[KEY_APP_FONT] == id) it.remove(KEY_APP_FONT) }
    }

    /** 是否已设置自定义头像（图片存于本地 avatar_custom 文件） */
    val hasAvatar: Flow<Boolean> = store.data.map { it[KEY_AVATAR_SET] ?: false }

    /** 头像版本号：重新裁剪后自增，用来触发界面重新解码（文件是固定名，内容变了看不出来） */
    val customAvatarVersion: Flow<Int?> = store.data.map { prefs ->
        (prefs[KEY_AVATAR_VERSION] ?: 0).takeIf { prefs[KEY_AVATAR_SET] == true }
    }

    suspend fun bumpAvatarVersion() {
        store.edit { it[KEY_AVATAR_VERSION] = (it[KEY_AVATAR_VERSION] ?: 0) + 1 }
    }

    val healthAutoSync: Flow<Boolean> = store.data.map { it[KEY_HEALTH_AUTO_SYNC] ?: false }

    val collageDraft: Flow<String> = store.data.map { it[KEY_COLLAGE_DRAFT] ?: "" }

    /** 「AI 建议」开关（默认开启）：关闭后不再发起 AI 调用，首页也不展示该卡片 */
    val aiAdvice: Flow<Boolean> = store.data.map { it[KEY_AI_ADVICE] ?: true }

    val reminderEnabled: Flow<Boolean> =
        store.data.map { it[KEY_REMINDER_ENABLED] ?: false }

    /** 默认早上 8:00 */
    val reminderTime: Flow<String> =
        store.data.map { it[KEY_REMINDER_TIME] ?: "08:00" }

    /**
     * 「今日行程」里是否自动出现「记录体重」/「今日打卡」。
     *
     * **默认开**：今日行程是每日入口，一打开就该有事可做，而不是先让用户去某个角落里
     * 把功能打开。不想要的人在页面右上角的「自动任务」里关掉即可。
     *
     * ⚠️ 关闭**不是删除**。关掉之后数据库里那一行还在（用户改过的时间也在），
     * 只是渲染时被滤掉；重新打开就原样回来。理由见 `AgendaPlan.entriesFor`。
     */
    val agendaWeightEnabled: Flow<Boolean> =
        store.data.map { it[KEY_AGENDA_WEIGHT] ?: true }
    val agendaCheckinEnabled: Flow<Boolean> =
        store.data.map { it[KEY_AGENDA_CHECKIN] ?: true }

    suspend fun setAgendaWeightEnabled(enabled: Boolean) {
        store.edit { it[KEY_AGENDA_WEIGHT] = enabled }
    }

    suspend fun setAgendaCheckinEnabled(enabled: Boolean) {
        store.edit { it[KEY_AGENDA_CHECKIN] = enabled }
    }

    /** 当日是否已尝试过 AI 反馈（成功或失败），用于”同一天只调用一次”去重 */

    /** 「拍照识别」开关（默认开）：关闭后饮食页不显示「拍照识别」入口，也不会上传图片 */
    val photoScan: Flow<Boolean> = store.data.map { it[KEY_PHOTO_SCAN] ?: true }

    /** 「进入隐私模块需要验证」开关（默认关）：开启后进亲密记录要先过系统锁屏验证 */
    val intimacyIntroSeen = store.data.map { it[KEY_INTIMACY_INTRO] ?: false }

    suspend fun acknowledgeIntimacyIntro() { store.edit { it[KEY_INTIMACY_INTRO] = true } }

    val lockIntimacy: Flow<Boolean> = store.data.map { it[KEY_LOCK_INTIMACY] ?: false }

    /** 周期记录的进入验证开关（默认关）。与 [lockIntimacy] 独立，各有各的宽限期 */
    val lockPeriod: Flow<Boolean> = store.data.map { it[KEY_LOCK_PERIOD] ?: false }

    /** 是否让「当前在经期」参与 AI 反馈措辞（默认**关**，关着时零外发） */
    val periodInAi: Flow<Boolean> = store.data.map { it[KEY_PERIOD_IN_AI] ?: false }

    /** 用户自报的周期天数；0 = 没填 / 跳过了设置 */
    val periodCycleDays: Flow<Int> = store.data.map { it[KEY_PERIOD_CYCLE_DAYS] ?: 0 }

    /** 用户自报的经期天数；0 = 没填 / 跳过了设置 */
    val periodPeriodDays: Flow<Int> = store.data.map { it[KEY_PERIOD_PERIOD_DAYS] ?: 0 }

    /** 是否走过（或跳过了）首次设置。三态语义在 UI 侧：null = 还没读到 */
    val periodSetupDone: Flow<Boolean> = store.data.map { it[KEY_PERIOD_SETUP_DONE] ?: false }

    /** 同步账号邮箱（空 = 未登录）。只用来显示，真正的凭证是 token */
    // Earlier installs keyed schedules by email. Keep the local namespace without authenticating.
    val localOwner = store.data.map { it[KEY_SYNC_EMAIL].orEmpty() }
    suspend fun localOwnerKey() = localOwner.first()
    private fun editableIdentity(prefs: Preferences): String? = "guest"

    /** Atomic owner/session snapshot for background ledger writes. Null pauses capture. */
    val paymentLedgerIdentity: Flow<String?> = store.data.map(::editableIdentity)

    private val healthSetupSkippedKey = stringSetPreferencesKey("sync_health_setup_skipped")

    /** Reads the current owner and their choice from the same preferences snapshot. */
    val healthSetupOffer: Flow<String?> = store.data.map { prefs ->
        editableIdentity(prefs)?.takeIf { it == "guest" && it !in prefs[healthSetupSkippedKey].orEmpty() }
    }.distinctUntilChanged()

    suspend fun markHealthProfileOffered(identity: String) {
        store.edit { prefs ->
            if (editableIdentity(prefs) == identity) {
                prefs[healthSetupSkippedKey] = prefs[healthSetupSkippedKey].orEmpty() + identity
            }
        }
    }

    private fun healthSetupPlanKey(identity: String) = stringPreferencesKey("sync_health_setup_plan_$identity")

    val healthSetupPlan: Flow<String?> = store.data.map { prefs ->
        editableIdentity(prefs)?.let { prefs[healthSetupPlanKey(it)] }
    }.distinctUntilChanged()

    private val customMealPlansKey = stringPreferencesKey("custom_meal_plans_v1")

    val customMealPlans: Flow<String> = store.data.map { it[customMealPlansKey] ?: "[]" }.distinctUntilChanged()

    suspend fun addCustomMealPlan(identity: String, item: JSONObject) {
        store.edit { prefs ->
            check(editableIdentity(prefs) == identity)
            val existing = runCatching { JSONArray(prefs[customMealPlansKey] ?: "[]") }.getOrDefault(JSONArray())
            val result = JSONArray()
            for (index in 0 until existing.length()) {
                val saved = existing.optJSONObject(index) ?: continue
                if (saved.optString("id") != item.optString("id")) result.put(saved)
            }
            prefs[customMealPlansKey] = result.put(item).toString()
        }
    }

    /** One DataStore snapshot prevents pairing a new account with the previous token. */

    val workoutTimerJson: Flow<String> = store.data.map { it[stringPreferencesKey("workout_timer_v1")] ?: "" }

    suspend fun setWorkoutTimerJson(json: String) {
        store.edit { it[stringPreferencesKey("workout_timer_v1")] = json }
    }

    /**
     * 是否已登录。UI 只关心"登没登录"，不该各自去对 token 判空——
     * 那样每处都要记得 token 是 String 而不是 Boolean，
     * 很容易写出 `collectAsStateWithLifecycle(initialValue = false)` 这种
     * 类型对不上的代码（String 和 Boolean 会被推出一个交集类型，报错信息还很难懂）。
     */

    val accountAchievements = kotlinx.coroutines.flow.flowOf(JSONObject())



    /** 用户关掉的那张「上周回顾」卡属于哪一周（空串 = 没关过） */
    val weeklyReviewDismissedWeek: Flow<String> =
        store.data.map { it[KEY_WEEKLY_REVIEW_DISMISSED_WEEK] ?: "" }

    suspend fun setWeeklyReviewDismissedWeek(weekStart: String) {
        store.edit { it[KEY_WEEKLY_REVIEW_DISMISSED_WEEK] = weekStart }
    }

    /**
     * **「我的」页面的功能排序**。和 [allToolIds]（图标墙的内容与顺序）是**两套范围**：
     *
     * - `allToolIds` 只管「所有工具」图标墙里有哪些、按什么顺序排；
     * - 这一份管「我的」页分组里那些行的先后。
     *
     * 两个列表几乎不重叠——进了图标墙的功能**会从分组里摘掉**（同一个功能不在一页出现两次），
     * 所以「各自排序会不会互相覆盖」这件事从数据结构上就不会发生。
     *
     * `null`（从没排过）= 按统一顺序排（`orderedToolIds`），也就是这次改动之前的行为，
     * 老用户不会因为升级而看到顺序乱掉。
     */
    val profileToolOrder: Flow<List<String>?> = store.data.map { d ->
        val raw = d[KEY_PROFILE_TOOL_ORDER] ?: ""
        if (raw.isBlank()) null
        else runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
        }.getOrNull()
    }

    suspend fun setProfileToolOrder(ids: List<String>) {
        store.edit { it[KEY_PROFILE_TOOL_ORDER] = JSONArray(ids).toString() }
    }

    /**
     * 「知行」的自定义学习分类（**只存自定义的那几个**，内置九类写死在 `StudyCategory.presets`）。
     *
     * 存成一串 JSON 数组而不是建一张表：分类只是一组名字，
     * 而**记录里存的就是名字**（见 `StudyRecordEntity.category`），
     * 所以删掉一个分类不需要动任何一条历史记录 —— 也就没有外键、没有级联、没有迁移。
     * 代价是重命名分类不回填历史，那是有意的：记录记的是当时的事实。
     */
    val studyCategories: Flow<List<String>> = store.data.map { d ->
        val raw = d[KEY_STUDY_CATEGORIES] ?: ""
        if (raw.isBlank()) emptyList()
        else runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
        }.getOrDefault(emptyList())
    }

    suspend fun setStudyCategories(list: List<String>) {
        val cleaned = list.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        store.edit { it[KEY_STUDY_CATEGORIES] = JSONArray(cleaned).toString() }
    }

    // ------------------------------------------------------------------
    // 本机数据的归属（见 DataOwner）
    // ------------------------------------------------------------------

    /** 本机数据归属。读不到 / 空 = 游客 */
    val dataOwner: Flow<DataOwner> = store.data.map { decodeOwner(it[KEY_DATA_OWNER]) }

    /** 归属快照，给非 UI 代码用（Flow 在后台任务里收集很别扭） */
    suspend fun dataOwnerOnce(): DataOwner =
        decodeOwner(store.data.first()[KEY_DATA_OWNER])

    /** Device guest trial survives account logout and portable setting restores. */
    suspend fun guestTrialDeadline(): Long = withContext(Dispatchers.IO) {
        synchronized(guestTrialLock) {
            val prefs = context.getSharedPreferences("guest_trial", Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            val started = prefs.getLong("started_at", 0L).takeIf { it > 0L } ?: now
            val observed = maxOf(now, prefs.getLong("last_seen", started))
            prefs.edit().putLong("started_at", started).putLong("last_seen", observed).commit()
            (started + 3L * 86_400_000L) - observed
        }
    }

    suspend fun setDataOwner(owner: DataOwner) {
        store.edit {
            val v = encodeOwner(owner)
            if (v.isEmpty()) it.remove(KEY_DATA_OWNER) else it[KEY_DATA_OWNER] = v
        }
    }

    private fun encodeOwner(owner: DataOwner): String = when (owner) {
        DataOwner.Guest -> ""
        is DataOwner.Bound -> OWNER_BOUND + owner.email.trim()
        is DataOwner.Pending -> OWNER_PENDING + owner.email.trim()
    }

    /**
     * 认不出来的值一律当**游客**。
     *
     * 想清楚这个兜底的后果：值只有本类会写、DataStore 的写又是原子的，所以现实中
     * 解析不出前缀只有一种来源——用户装了**更新**的版本（写了新格式）之后又装回旧版。
     * 那本来就不是受支持的路径（数据库版本也是单向的，见 `AppDatabase` 的迁移说明），
     * 这里不额外为它设计状态。
     */
    private fun decodeOwner(raw: String?): DataOwner = DataOwner.Guest

    /** AI 运行时服务配置（空 = 未在 App 内填写，回落编译期 BuildConfig） */
    val aiProvider: Flow<String> = store.data.map { it[KEY_AI_PROVIDER] ?: "" }
    val aiApiKey: Flow<String> = store.data.map { it[KEY_AI_API_KEY] ?: "" }
    val aiBaseUrl: Flow<String> = store.data.map { it[KEY_AI_BASE_URL] ?: "" }
    val aiModel: Flow<String> = store.data.map { it[KEY_AI_MODEL] ?: "" }

    /** 今日安排流（date/mealVariant/mealsDone）；随 DataStore 变化即时推送 */
    val planTodayFlow: Flow<PlanTodayBox> = store.data.map { d ->
        parsePlanToday(d[KEY_PLAN_TODAY] ?: "", date = null)
    }

    /** 一次读取当前 AI 运行时配置（快照，避免多次读文件） */
    suspend fun aiRuntimePrefs(): AiRuntimePrefs {
        val d = store.data.first()
        return AiRuntimePrefs(
            provider = d[KEY_AI_PROVIDER] ?: "",
            apiKey = d[KEY_AI_API_KEY] ?: "",
            baseUrl = d[KEY_AI_BASE_URL] ?: "",
            model = com.healthdiary.app.data.ai.AiProviders.canonicalModelId(d[KEY_AI_PROVIDER] ?: "", d[KEY_AI_MODEL] ?: "")
        )
    }

    // ---- 云端抠图（火山引擎视觉智能） ----

    val cutoutAk: Flow<String> = store.data.map { it[KEY_CUTOUT_AK] ?: "" }
    val cutoutSk: Flow<String> = store.data.map { it[KEY_CUTOUT_SK] ?: "" }
    val cutoutReqKey: Flow<String> = store.data.map { it[KEY_CUTOUT_REQ_KEY] ?: "" }

    /** 一次读取抠图配置（快照） */
    suspend fun cutoutPrefs(): CutoutPrefs {
        val d = store.data.first()
        return CutoutPrefs(
            accessKey = d[KEY_CUTOUT_AK] ?: "",
            secretKey = d[KEY_CUTOUT_SK] ?: "",
            reqKey = d[KEY_CUTOUT_REQ_KEY] ?: "",
            cloudFirst = d[KEY_CUTOUT_CLOUD_FIRST] ?: false
        )
    }

    suspend fun setCutoutConfig(accessKey: String, secretKey: String, reqKey: String) {
        store.edit {
            it[KEY_CUTOUT_AK] = accessKey.trim()
            it[KEY_CUTOUT_SK] = secretKey.trim()
            it[KEY_CUTOUT_REQ_KEY] = reqKey.trim()
        }
    }

    /** 云端分割开关（默认关：抠图默认本机完成） */
    val cutoutCloudFirst: Flow<Boolean> = store.data.map { it[KEY_CUTOUT_CLOUD_FIRST] ?: false }

    suspend fun setCutoutCloudFirst(enabled: Boolean) {
        store.edit { it[KEY_CUTOUT_CLOUD_FIRST] = enabled }
    }

    /**
     * 已弹出过徽章的里程碑数（连续打卡 7/30/100），保证每个里程碑只弹一次。
     *
     * ⚠️ 读它的地方**不要用 `initialValue = 0`**：DataStore 还没发射出真实值之前，
     * 「7 > 0」是成立的，于是每进一次首页就弹一次恭喜弹窗。用 [Int.MAX_VALUE] 当初始值，
     * 加载完成之前一律不具备弹出条件。
     */
    val badgeMilestoneShown: Flow<Int> = store.data.map { it[KEY_BADGE_MILESTONE_SHOWN] ?: 0 }

    /**
     * 已经放过烟花的「减满 N kg」里程碑（N 是 5 的倍数，如 10 = 减满 10kg 那发已放过）。
     *
     * 存**最大**的那个而不是集合：里程碑只会往上走，一个 Int 够用，
     * 而且「比它大的都还没放过」这个判断天然正确，不会因为漏写一条就重复放。
     */
    val weightMilestoneShown: Flow<Int> = store.data.map { it[KEY_WEIGHT_MILESTONE_SHOWN] ?: 0 }

    suspend fun setWeightMilestoneShown(kg: Int) {
        store.edit { it[KEY_WEIGHT_MILESTONE_SHOWN] = kg }
    }

    /** 最后一次弹徽章恭喜弹窗的日期（yyyy-MM-dd）：同一天最多弹一次 */
    val badgePopupDate: Flow<String> = store.data.map { it[KEY_BADGE_POPUP_DATE] ?: "" }

    suspend fun setBadgePopupDate(date: String) {
        store.edit { it[KEY_BADGE_POPUP_DATE] = date }
    }

    /** 昵称颜色：空 = 不变。可选值见 `NicknameColor` */
    val nicknameColor: Flow<String> = store.data.map { it[KEY_NICKNAME_COLOR] ?: "" }

    suspend fun setNicknameAppearance(name: String, colorId: String) {
        store.edit {
            it[KEY_NICKNAME] = name.trim()
            it[KEY_NICKNAME_COLOR] = colorId
        }
    }

    suspend fun setThemeMode(mode: String) {
        store.edit { it[KEY_THEME_MODE] = mode }
        BootSnapshot.putThemeMode(context, mode)
    }

    suspend fun setAiAdvice(enabled: Boolean) {
        store.edit { it[KEY_AI_ADVICE] = enabled }
    }

    suspend fun setReminderEnabled(enabled: Boolean) {
        store.edit { it[KEY_REMINDER_ENABLED] = enabled }
    }

    suspend fun setReminderTime(hhmm: String) {
        store.edit { it[KEY_REMINDER_TIME] = hhmm }
    }

    suspend fun setPhotoScan(enabled: Boolean) {
        store.edit { it[KEY_PHOTO_SCAN] = enabled }
    }

    suspend fun setLockIntimacy(enabled: Boolean) {
        store.edit { it[KEY_LOCK_INTIMACY] = enabled }
    }

    suspend fun setLockPeriod(enabled: Boolean) {
        store.edit { it[KEY_LOCK_PERIOD] = enabled }
    }

    suspend fun setPeriodInAi(enabled: Boolean) {
        store.edit { it[KEY_PERIOD_IN_AI] = enabled }
    }

    /** 保存用户自报的周期/经期天数，并标记设置这一步已完成 */
    suspend fun setPeriodInitial(cycleDays: Int, periodDays: Int) {
        store.edit {
            it[KEY_PERIOD_CYCLE_DAYS] = cycleDays
            it[KEY_PERIOD_PERIOD_DAYS] = periodDays
            it[KEY_PERIOD_SETUP_DONE] = true
        }
    }

    /** 「跳过」：不写任何数值，只标记这一步不再弹 */
    suspend fun skipPeriodInitial() {
        store.edit { it[KEY_PERIOD_SETUP_DONE] = true }
    }

    /** 保存 AI 运行时配置（provider 可选；base/model 留空可回落默认） */
    suspend fun setAiRuntime(provider: String, apiKey: String, baseUrl: String, model: String) {
        store.edit {
            it[KEY_AI_PROVIDER] = provider
            it[KEY_AI_API_KEY] = apiKey.trim()
            it[KEY_AI_BASE_URL] = baseUrl.trim()
            it[KEY_AI_MODEL] = model.trim()
        }
    }

    /** 精细识别开关（更高分辨率 + 更高画质，更慢更费） */
    val scanFineDetail: Flow<Boolean> = store.data.map { it[KEY_SCAN_FINE] ?: false }

    suspend fun setScanFineDetail(value: Boolean) {
        store.edit { it[KEY_SCAN_FINE] = value }
    }

    /** 识别页当前选中的模型："providerId|modelId"；空 = 跟随全局设置 */
    suspend fun scanModelChoice(): String =
        store.data.first()[KEY_SCAN_MODEL] ?: ""

    /** 传空字符串 = 清除覆盖、回到「跟随设置」 */
    suspend fun setScanModelChoice(value: String) {
        store.edit { it[KEY_SCAN_MODEL] = value }
    }

    /** 各家服务商分别保存的 Key（JSON map：providerId → key），切换服务商时自动带回 */
    suspend fun aiKeysMap(): Map<String, String> {
        val raw = store.data.first()[KEY_AI_KEYS_MAP] ?: return emptyMap()
        return try {
            val o = JSONObject(raw)
            val out = HashMap<String, String>()
            val keys = o.keys()
            while (keys.hasNext()) {
                val k = keys.next().toString()
                out[k] = o.optString(k)
            }
            out
        } catch (_: Exception) {
            emptyMap()
        }
    }

    /** 记录某个服务商的 Key（key 为空则移除该条） */
    suspend fun setAiKeyForProvider(provider: String, key: String) {
        if (provider.isBlank()) return
        store.edit { p ->
            val o = try {
                JSONObject(p[KEY_AI_KEYS_MAP] ?: "{}")
            } catch (_: Exception) {
                JSONObject()
            }
            if (key.isBlank()) o.remove(provider) else o.put(provider, key)
            p[KEY_AI_KEYS_MAP] = o.toString()
        }
    }

    /** 某天步数（缺省 0） */
    suspend fun stepsForDate(date: String): Int {
        val raw = store.data.first()[KEY_STEPS_MAP] ?: return 0
        return try {
            val o = JSONObject(raw)
            o.optInt(date, 0)
        } catch (_: Exception) {
            0
        }
    }

    /** 写入某天步数（截图识别用；不占首页、不进备份） */
    suspend fun setSteps(date: String, steps: Int) {
        if (steps <= 0) return
        store.edit { p ->
            val o = try {
                JSONObject(p[KEY_STEPS_MAP] ?: "{}")
            } catch (_: Exception) {
                JSONObject()
            }
            o.put(date, steps)
            p[KEY_STEPS_MAP] = o.toString()
        }
    }

    /** 计划口味偏好：喜欢的食物分类（空=默认推荐三分类） */
    suspend fun planFavCategories(): List<String> = readStringList(KEY_PLAN_FAV_CATEGORIES)

    /** 计划口味偏好：喜欢的运动名 */
    suspend fun planFavExercises(): List<String> = readStringList(KEY_PLAN_FAV_EXERCISES)

    /** 自定义爱吃的菜 */
    suspend fun planFavCustomFoods(): List<String> = readStringList(KEY_PLAN_FAV_CUSTOM_FOODS)

    /** 自定义爱做的运动 */
    suspend fun planFavCustomExercises(): List<String> = readStringList(KEY_PLAN_FAV_CUSTOM_EXERCISES)

    suspend fun setPlanFavs(
        categories: List<String>,
        exercises: List<String>,
        customFoods: List<String> = emptyList(),
        customExercises: List<String> = emptyList()
    ) {
        store.edit { p ->
            p[KEY_PLAN_FAV_CATEGORIES] = JSONArray(categories).toString()
            p[KEY_PLAN_FAV_EXERCISES] = JSONArray(exercises).toString()
            p[KEY_PLAN_FAV_CUSTOM_FOODS] = JSONArray(customFoods).toString()
            p[KEY_PLAN_FAV_CUSTOM_EXERCISES] = JSONArray(customExercises).toString()
        }
    }

    // -----------------------------------------------------------------------
    // 「AI 推荐设置」
    // -----------------------------------------------------------------------

    /**
     * 推荐偏好。**读的时候做旧数据迁移，但绝不在这里写盘**。
     *
     * ⚠️ 为什么不在 `map` 里 `edit`：`DataStore.data` 的发射是由 `edit` 触发的，
     * 在这里写会形成「读 → 写 → 再发射 → 再读」的环，轻则多一次无用发射，重则自激。
     * 这也是 `wornBadges` 当初只读不写的原因。真正的落盘发生在用户点「保存推荐设置」时
     * （[setRecommendPrefs]）。
     *
     * ⚠️ 迁移判定用 [KEY_PLAN_REC_VERSION] 是否存在，**不能用 `savedAt`**：
     * 迁移产物的 `savedAt = 0`（用户还没点过保存），拿它当判据会每次读都重算一遍迁移。
     * 更要紧的是：**任何人日后在这里加一句 `edit`（哪怕「顺手保存一下」），
     * 老用户第一次进页面就会把迁移结果固化、旧键被清，之后再也无法重新迁移。**
     */
    val recommendPrefs: Flow<RecommendPrefs> = store.data.map { d ->
        if (d[KEY_PLAN_REC_VERSION] != null) decodeRecommendPrefs(d) else migrateLegacyPrefs(d)
    }

    suspend fun recommendPrefsOnce(): RecommendPrefs = recommendPrefs.first()

    /**
     * 保存推荐设置。**一个 `edit` 事务里写全部新键 + 删掉被取代的旧键**——
     * `edit` 是原子的，不存在「新键写了一半、旧键已经删了」的中间态。
     *
     * 保留 `plan_deficit_kcal` / `plan_weeks` / `plan_exercise_level` / `plan_today`：
     * 它们没有被新结构取代，继续用旧键（见「调整计划」弹窗与今日安排）。
     */
    suspend fun setRecommendPrefs(p: RecommendPrefs) {
        store.edit { d ->
            d[KEY_PLAN_REC_DINING] = JSONArray(p.diningMethods).toString()
            d[KEY_PLAN_REC_BUDGET] = p.dailyFoodBudget
            d[KEY_PLAN_REC_FOODS] = JSONArray(p.availableFoods).toString()
            d[KEY_PLAN_REC_FOOD_CUSTOM] = JSONArray(p.customFoods).toString()
            d[KEY_PLAN_REC_AVOID] = JSONArray(p.avoidRules).toString()
            d[KEY_PLAN_REC_AVOID_TEXT] = p.otherRequests
            d[KEY_PLAN_REC_EXERCISE] = JSONArray(p.exerciseTypes).toString()
            d[KEY_PLAN_REC_EXE_CUSTOM] = JSONArray(p.customExercises).toString()
            d[KEY_PLAN_REC_DURATION] = p.exerciseDuration
            d[KEY_PLAN_REC_SAVED_AT] = p.savedAt
            d[KEY_PLAN_REC_VERSION] = REC_PREFS_VERSION

            // 旧键一旦被新格式取代就清掉——留着只会在以后被人误读回旧值。
            // 代价是降级安装旧版会丢偏好，但降级本来就不是受支持的路径
            d.remove(KEY_PLAN_FAV_CATEGORIES)
            d.remove(KEY_PLAN_FAV_EXERCISES)
            d.remove(KEY_PLAN_FAV_CUSTOM_FOODS)
            d.remove(KEY_PLAN_FAV_CUSTOM_EXERCISES)
        }
    }

    private fun decodeRecommendPrefs(d: androidx.datastore.preferences.core.Preferences): RecommendPrefs =
        RecommendPrefs(
            diningMethods = d[KEY_PLAN_REC_DINING].toJsonList(),
            dailyFoodBudget = d[KEY_PLAN_REC_BUDGET] ?: FoodBudget.ANY,
            availableFoods = d[KEY_PLAN_REC_FOODS].toJsonList(),
            customFoods = d[KEY_PLAN_REC_FOOD_CUSTOM].toJsonList(),
            avoidRules = d[KEY_PLAN_REC_AVOID].toJsonList(),
            otherRequests = d[KEY_PLAN_REC_AVOID_TEXT] ?: "",
            exerciseTypes = d[KEY_PLAN_REC_EXERCISE].toJsonList(),
            customExercises = d[KEY_PLAN_REC_EXE_CUSTOM].toJsonList(),
            exerciseDuration = d[KEY_PLAN_REC_DURATION] ?: ExerciseDuration.M20_30,
            savedAt = d[KEY_PLAN_REC_SAVED_AT] ?: 0L
        )

    /**
     * 旧偏好（「我喜欢什么」）→ 新偏好（「我有什么条件」）。**纯函数、只读不写、幂等**。
     *
     * 映射规则见 [FoodRules.LEGACY_CATEGORY_EXPANSION]（那里解释了为什么
     * 「饮品/零食/坚果/调味」刻意丢弃）。
     */
    private fun migrateLegacyPrefs(p: androidx.datastore.preferences.core.Preferences): RecommendPrefs {
        val oldCategories = p[KEY_PLAN_FAV_CATEGORIES].toJsonList()
        val foods = LinkedHashSet<String>()
        val dining = LinkedHashSet<String>()
        oldCategories.forEach { c ->
            FoodRules.LEGACY_CATEGORY_EXPANSION[c]?.let { foods.addAll(it) }
            if (c == FoodCategory.CANTEEN) dining.addAll(FoodRules.LEGACY_CANTEEN_DINING)
        }

        val types = LinkedHashSet<String>()
        val customExercises = LinkedHashSet<String>()
        p[KEY_PLAN_FAV_EXERCISES].toJsonList().forEach { raw ->
            // 旧值可能是内置模板名（「骑行」「爬楼梯」），先归一到用户看得懂的标签
            val tag = when {
                raw in DEFAULT_EXERCISE_TAGS -> raw
                else -> ExerciseMatcher.typeForTemplate(raw)
            }
            if (tag != null) types += tag else customExercises += raw
        }
        p[KEY_PLAN_FAV_CUSTOM_EXERCISES].toJsonList().forEach { customExercises += it }

        return RecommendPrefs(
            diningMethods = dining.toList(),
            availableFoods = foods.toList(),
            // 旧「自定义爱吃的菜」原样带过来，**不做任何解析**
            customFoods = p[KEY_PLAN_FAV_CUSTOM_FOODS].toJsonList().distinct(),
            exerciseTypes = types.toList(),
            customExercises = customExercises.filter { it.isNotBlank() }.distinct()
            // savedAt 保持 0：迁移过不等于用户点过保存
        )
    }

    private fun String?.toJsonList(): List<String> {
        if (this.isNullOrBlank()) return emptyList()
        return try {
            val a = JSONArray(this)
            (0 until a.length()).mapNotNull { i -> a.optString(i).takeIf { it.isNotBlank() } }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * 我的页抽屉快捷入口的有序 id 列表。
     *
     * **键不存在 = 从未自定义过 → 返回 null**，由调用方回落到预置列表；
     * 存了 `[]` 则返回空列表（用户真的把条目全删了），二者语义不同，别合并。
     */
    val profileShortcutIds: Flow<List<String>?> = store.data.map { d ->
        val raw = d[KEY_PROFILE_SHORTCUTS] ?: return@map null
        try {
            val a = JSONArray(raw)
            (0 until a.length()).mapNotNull { i -> a.optString(i).takeIf { it.isNotEmpty() } }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun setProfileShortcuts(ids: List<String>) {
        store.edit { it[KEY_PROFILE_SHORTCUTS] = JSONArray(ids).toString() }
    }

    /**
     * 「我的」页「所有工具」里用户挑出来的功能。
     *
     * 和 [profileShortcutIds] 一样：**键不存在 = 从未自定义过 → 返回 null**，
     * 由调用方回落到预置列表；存了 `[]` 表示用户真的清空了。两者语义不同，别合并。
     */
    data class ToolPreferences(val favorites: List<String>?, val order: List<String>?)
    /** One DataStore emission supplies both lists, so a frame never mixes two orders. */
    val profileTools: Flow<ToolPreferences> = store.data.map { d ->
        fun list(key: Preferences.Key<String>): List<String>? = d[key]?.let { raw ->
            runCatching { val a = JSONArray(raw); (0 until a.length()).mapNotNull { i -> a.optString(i).takeIf { it.isNotBlank() } }.distinct() }.getOrNull()
        }
        ToolPreferences(list(KEY_ALL_TOOLS), list(KEY_PROFILE_TOOL_ORDER))
    }

    val allToolIds: Flow<List<String>?> = store.data.map { d ->
        val raw = d[KEY_ALL_TOOLS] ?: return@map null
        try {
            val a = JSONArray(raw)
            (0 until a.length()).mapNotNull { i -> a.optString(i).takeIf { it.isNotEmpty() } }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun setAllTools(ids: List<String>) {
        store.edit { it[KEY_ALL_TOOLS] = JSONArray(ids.distinct()).toString()
            if (com.healthdiary.app.BuildConfig.LIFE_COMPANION_ENABLED) it[KEY_LIFE_TOOLS_ADDED] = true
        }
    }

    internal suspend fun ensureLifeToolEntrypoints(defaults: List<String>, additions: List<String>, storage: DataStore<Preferences> = store) {
        if (!com.healthdiary.app.BuildConfig.LIFE_COMPANION_ENABLED) return
        storage.edit { prefs ->
            if (prefs[KEY_LIFE_TOOLS_ADDED] == true) return@edit
            val existing = prefs[KEY_ALL_TOOLS]?.let { raw ->
                val a = JSONArray(raw); (0 until a.length()).map { a.getString(it) }
            } ?: defaults
            prefs[KEY_ALL_TOOLS] = JSONArray(appendToolEntrypoints(existing, additions)).toString()
            prefs[KEY_LIFE_TOOLS_ADDED] = true
        }
    }

    /**
     * 「全部工具」那一列的顺序。`null` = 从没排过 → 调用方按 [ToolCatalog] 的书写顺序排，
     * 老用户升级后看到的顺序和以前一模一样。
     */
    val allToolsOrder: Flow<List<String>?> = store.data.map { d ->
        val raw = d[KEY_ALL_TOOLS_ORDER] ?: return@map null
        runCatching {
            val a = JSONArray(raw)
            (0 until a.length()).mapNotNull { i -> a.optString(i).takeIf { s -> s.isNotBlank() } }
        }.getOrNull()
    }

    suspend fun setAllToolsOrder(ids: List<String>) {
        store.edit { it[KEY_ALL_TOOLS_ORDER] = JSONArray(ids).toString() }
    }

    val discoveryTools: Flow<List<String>?> = store.data.map { prefs ->
        prefs[KEY_DISCOVERY_TOOLS]?.let { raw -> runCatching {
            val a = JSONArray(raw)
            (0 until a.length()).map { a.getString(it) }.distinct()
        }.getOrNull() }
    }
    suspend fun setDiscoveryTools(ids: List<String>) {
        require(ids.distinct().size == 3)
        store.edit { it[KEY_DISCOVERY_TOOLS] = JSONArray(ids.distinct()).toString() }
    }

    val toolsExpanded: Flow<Boolean> = store.data.map { it[KEY_TOOLS_EXPANDED] ?: false }
    suspend fun setToolsExpanded(expanded: Boolean) {
        store.edit { it[KEY_TOOLS_EXPANDED] = expanded }
    }

    /** Unset goals stay zero: activity rings never imply an invented target. */
    val activityGoals: Flow<List<Int>> = store.data.map { decodeActivityGoals(it[KEY_ACTIVITY_GOALS]) }

    private fun decodeActivityGoals(raw: String?): List<Int> = runCatching {
        val values = JSONArray(raw ?: "[]")
        List(3) { values.optInt(it).coerceAtLeast(0) }
    }.getOrDefault(listOf(0, 0, 0))

    suspend fun setActivityGoals(goals: List<Int>) {
        require(goals.size == 3 && goals.all { it >= 0 })
        store.edit { it[KEY_ACTIVITY_GOALS] = JSONArray(goals).toString() }
    }

    suspend fun setActivityKcalGoal(kcal: Int) {
        require(kcal >= 0)
        store.edit { prefs ->
            val goals = decodeActivityGoals(prefs[KEY_ACTIVITY_GOALS])
            prefs[KEY_ACTIVITY_GOALS] = JSONArray(listOf(kcal, goals[1], goals[2])).toString()
        }
    }
    val activityRingsCompact: Flow<Boolean> = store.data.map { it[KEY_ACTIVITY_RINGS_COMPACT] ?: false }
    suspend fun setActivityRingsCompact(compact: Boolean) {
        store.edit { it[KEY_ACTIVITY_RINGS_COMPACT] = compact }
    }

    val badgeAlbumSeen: Flow<Pair<Boolean, Set<String>>> = store.data.map { prefs ->
        val raw = prefs[KEY_BADGE_ALBUM_SEEN]
        val ids = runCatching { val a = JSONArray(raw ?: "[]"); (0 until a.length()).map { a.getString(it) }.toSet() }.getOrDefault(emptySet())
        (raw != null) to ids
    }
    // Keep the first known date even if the underlying diary entries are later removed.
    internal suspend fun rememberBadgeDates(dates: Map<String, String>): Map<String, String> {
        val prefs = store.edit { p ->
            val saved = runCatching { JSONObject(p[KEY_BADGE_DATES] ?: "{}") }.getOrElse { JSONObject() }
            for ((id, date) in dates) if (!saved.has(id)) saved.put(id, date)
            p[KEY_BADGE_DATES] = saved.toString()
        }
        val saved = JSONObject(prefs[KEY_BADGE_DATES] ?: "{}")
        return saved.keys().asSequence().associateWith { saved.optString(it) }
    }

    suspend fun setBadgeAlbumSeen(ids: Set<String>) {
        store.edit { it[KEY_BADGE_ALBUM_SEEN] = JSONArray(ids.toList()).toString() }
    }
    val reducedMotion: Flow<Boolean> = store.data.map { it[KEY_REDUCED_MOTION] ?: false }
    suspend fun setReducedMotion(enabled: Boolean) { store.edit { it[KEY_REDUCED_MOTION] = enabled } }

    /**
     * 今日安排（仅当天有效）：可吃清单 + 运动待办 + 套餐文案套号。
     *
     * 不是当天就返回**空 box**（而不是报错/返回旧值）——调用方据此判断「今天还没安排过」，
     * 于是去生成一份新的。
     */
    suspend fun planToday(date: String): PlanTodayBox =
        parsePlanToday(store.data.first()[KEY_PLAN_TODAY] ?: "", date)

    suspend fun setPlanToday(
        date: String,
        mealVariant: Int = 0,
        mealsDone: List<String> = emptyList()
    ) {
        store.edit { p ->
            val o = JSONObject()
                .put("date", date)
                .put("mealVariant", mealVariant)
                .put("mealsDone", JSONArray(mealsDone))
            p[KEY_PLAN_TODAY] = o.toString()
        }
    }

    /**
     * 解析 `plan_today`。[date] 非空时要求存的那天和它一致，不一致当空（跨天失效）。
     *
     * 抽出来是为了让 [planToday] 与 [planTodayFlow] **只留一份解析** ——
     * 两处各写一遍的话，将来加字段必然漏掉一处，而表现是「页面里对、另一处不对」。
     */
    private fun parsePlanToday(raw: String, date: String?): PlanTodayBox {
        val empty = PlanTodayBox(date.orEmpty())
        if (raw.isEmpty()) return empty
        return try {
            val o = JSONObject(raw)
            val stored = o.optString("date")
            if (date != null && stored != date) return empty
            PlanTodayBox(
                date = stored,
                mealVariant = o.optInt("mealVariant", 0),
                mealsDone = jsonArrayToList(o.optJSONArray("mealsDone"))
            )
        } catch (_: Exception) {
            empty
        }
    }

    private fun jsonArrayToList(a: JSONArray?): List<String> {
        if (a == null) return emptyList()
        return (0 until a.length()).mapNotNull { i -> a.optString(i).takeIf { it.isNotEmpty() } }
    }

    private suspend fun readStringList(key: androidx.datastore.preferences.core.Preferences.Key<String>): List<String> {
        val raw = store.data.first()[key] ?: return emptyList()
        return try {
            val a = JSONArray(raw)
            (0 until a.length()).mapNotNull { idx -> a.optString(idx).takeIf { it.isNotEmpty() } }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** 档案昵称（与账号/档案分开存本机，不涉及账号体系） */
    val nickname: Flow<String> = store.data.map { it[KEY_NICKNAME] ?: "" }
    val xiaoyiName: Flow<String> = store.data.map { it[stringPreferencesKey("xiaoyi_name")] ?: "" }
    suspend fun setXiaoyiName(value: String) { store.edit { it[stringPreferencesKey("xiaoyi_name")] = value.trim().take(20) } }
    private fun xiaoyiOwner(prefs: Preferences) =
        com.healthdiary.app.data.accountStorageKey(prefs[KEY_SYNC_EMAIL].orEmpty())
    private fun xiaoyiBirthdayKey(prefs: Preferences) = stringPreferencesKey("xiaoyi_birthday_${xiaoyiOwner(prefs)}")
    val xiaoyiBirthday: Flow<java.time.MonthDay?> = store.data.map { prefs ->
        prefs[xiaoyiBirthdayKey(prefs)]?.let { runCatching { java.time.MonthDay.parse(it) }.getOrNull() }
    }.distinctUntilChanged()
    suspend fun setXiaoyiBirthday(birthday: java.time.MonthDay?) {
        store.edit { prefs ->
            val key = xiaoyiBirthdayKey(prefs)
            if (birthday == null) prefs.remove(key) else prefs[key] = birthday.toString()
        }
    }
    val xiaoyiCareEnabled: Flow<Boolean> = store.data.map { it[booleanPreferencesKey("xiaoyi_care_enabled")] ?: true }
    suspend fun setXiaoyiCareEnabled(value: Boolean) { store.edit { it[booleanPreferencesKey("xiaoyi_care_enabled")] = value } }
    val xiaoyiCareDailyCount: Flow<Int> = store.data.map { (it[intPreferencesKey("xiaoyi_care_daily_count")] ?: 2).coerceIn(1, 8) }
    suspend fun setXiaoyiCareDailyCount(value: Int) {
        store.edit { it[intPreferencesKey("xiaoyi_care_daily_count")] = value.coerceIn(1, 8) }
    }

    private fun xiaoyiRecommendationKey(prefs: Preferences, topic: String) =
        booleanPreferencesKey("xiaoyi_care_${topic}_${xiaoyiOwner(prefs)}")

    val xiaoyiDietCare = store.data.map { it[xiaoyiRecommendationKey(it, "diet")] ?: false }.distinctUntilChanged()
    val xiaoyiExerciseCare = store.data.map { it[xiaoyiRecommendationKey(it, "exercise")] ?: false }.distinctUntilChanged()
    val xiaoyiWaterCare = store.data.map { it[xiaoyiRecommendationKey(it, "water")] ?: true }.distinctUntilChanged()
    val xiaoyiEveningCare = store.data.map { it[xiaoyiRecommendationKey(it, "evening")] ?: false }.distinctUntilChanged()

    /** 小易交流与关心风格：warm（温柔陪伴）/ energetic（元气打气）/ playful（俏皮黏人）/ concise（清爽少话） */
    val xiaoyiCareStyle: Flow<String> = store.data.map {
        it[stringPreferencesKey("xiaoyi_care_style")]?.takeIf { s -> s in setOf("warm", "energetic", "playful", "concise") } ?: "warm"
    }.distinctUntilChanged()

    val xiaoyiChatVoice: Flow<String> = store.data.map { it[stringPreferencesKey("xiaoyi_chat_voice")].orEmpty() }

    suspend fun setXiaoyiDietCare(value: Boolean) {
        store.edit { it[xiaoyiRecommendationKey(it, "diet")] = value }
    }

    suspend fun setXiaoyiExerciseCare(value: Boolean) {
        store.edit { it[xiaoyiRecommendationKey(it, "exercise")] = value }
    }
    suspend fun setXiaoyiWaterCare(value: Boolean) {
        store.edit { it[xiaoyiRecommendationKey(it, "water")] = value }
    }
    suspend fun setXiaoyiEveningCare(value: Boolean) {
        store.edit { it[xiaoyiRecommendationKey(it, "evening")] = value }
    }

    /**
     * 小易长期记得的事（一行一条，最多 20 条）。
     * 只存长期有效的偏好/习惯/在意的事，不存身体数据、不存亲密内容。
     */
    val xiaoyiMemories: Flow<List<String>> = store.data.map { d ->
        d[stringPreferencesKey("xiaoyi_memories")].orEmpty()
            .split('\n').map { it.trim() }.filter { it.isNotEmpty() }
    }

    suspend fun rememberXiaoyiMemory(text: String) {
        val clean = text.replace('\n', ' ').trim().take(40)
        if (clean.isEmpty()) return
        store.edit { prefs ->
            val list = prefs[stringPreferencesKey("xiaoyi_memories")].orEmpty()
                .split('\n').map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
            if (clean !in list) {
                list.add(clean)
                while (list.size > 20) list.removeAt(0)
            }
            prefs[stringPreferencesKey("xiaoyi_memories")] = list.joinToString("\n")
        }
    }

    internal suspend fun applyChatPreferences(changes: List<PreferenceChange>): String {
        val name = stringPreferencesKey("xiaoyi_name")
        val tone = stringPreferencesKey("xiaoyi_care_style")
        val voice = stringPreferencesKey("xiaoyi_chat_voice")
        val memories = stringPreferencesKey("xiaoyi_memories")
        val replies = mutableListOf<String>()
        store.edit { prefs ->
            val original = ChatPreferences(prefs[name].orEmpty(), prefs[tone] ?: "warm",
                prefs[voice].orEmpty(), prefs[memories].orEmpty().lineSequence().map(String::trim).filter(String::isNotEmpty).toList())
            val result = changes.fold(original) { current, change ->
                val (next, reply) = current.apply(change, prefs[KEY_NICKNAME].orEmpty())
                replies.add(reply)
                next
            }
            if (result.name != original.name) prefs[name] = result.name
            if (result.tone != original.tone) prefs[tone] = result.tone
            if (result.voice != original.voice) prefs[voice] = result.voice
            if (result.memories != original.memories) prefs[memories] = result.memories.joinToString("\n")
        }
        return replies.joinToString("\n")
    }

    /** 佩戴中的徽章 id（空=未佩戴）；取 BadgeCatalog 里已解锁的一项 */
    val equippedBadge: Flow<String> = store.data.map { it[KEY_EQUIPPED_BADGE] ?: "" }

    /**
     * 旧「位置」的声明顺序。迁移到有序列表时按它排，**不能按 JSON 键的顺序**
     * （JSONObject 的 key 顺序不保证，会让同一部手机每次冷启动排出不同的顺序）。
     * 这三串是旧模型里那三个「位置」的 id，值不允许改——老用户的 DataStore 里存的
     * 就是它们，改了就读不出来了。
     */
    private val LEGACY_SLOT_ORDER = listOf("nickname", "avatarCorner", "avatarFrame")

    /**
     * **佩戴中的徽章 id，按佩戴顺序排列**。数量不限。
     *
     * ## 为什么从 `Map<slot, badge>` 改成了 `List<badge>`
     *
     * 旧模型是「三个固定位置各挂一枚」。用户要的是
     * 「想戴几枚戴几枚、能拖动排顺序」，而**位置**这个概念在新模型里是多余的：
     * 顺序本身就能表达它。留着一个没人读的 slot id 只会让以后每次改动都要多想一层。
     *
     * ## 三层兼容（老用户升级后佩戴的徽章一枚都不能丢）
     *
     * 1. 有 `worn_badge_order` → 直接用；
     * 2. 只有旧的 `worn_badges` 对象 → 按旧位置的声明顺序（昵称旁 / 头像角 / 头像框）
     *    摊成一个列表。**按槽位顺序而不是 JSON 键的顺序**：JSONObject 的 key 顺序是不保证的，
     *    直接遍历会让同一部手机每次冷启动排出不同的顺序；
     * 3. 只有更旧的 `equipped_badge` 单键 → 单元素列表。
     */
    val wornBadgeIds: Flow<List<String>> = store.data.map { d ->
        fun ids(raw: String?): List<String>? = raw?.let {
            runCatching {
                val a = JSONArray(it)
                (0 until a.length()).mapNotNull { i ->
                    a.optString(i).takeIf { s -> s.isNotEmpty() }
                }.distinct()
            }.getOrNull()
        }
        ids(d[KEY_WORN_BADGE_ORDER])
            ?: run {
                val legacy = d[KEY_WORN_BADGES]
                if (legacy != null) {
                    runCatching {
                        val o = JSONObject(legacy)
                        LEGACY_SLOT_ORDER
                            .mapNotNull { slot -> o.optString(slot).takeIf { it.isNotEmpty() } }
                    }.getOrNull()
                } else {
                    d[KEY_EQUIPPED_BADGE]?.takeIf { it.isNotEmpty() }?.let { listOf(it) }
                }
            }
            ?: emptyList()
    }

    /**
     * 写回整份佩戴列表（顺序即佩戴顺序）。
     *
     * 顺带把两个旧键清掉：留着它们，以后任何一处误读回旧值都会让用户看到
     * 「刚拖好的顺序又变回去了」。
     */
    suspend fun setWornBadgeIds(ids: List<String>) {
        store.edit { p ->
            p[KEY_WORN_BADGE_ORDER] = JSONArray(ids.distinct()).toString()
            p.remove(KEY_WORN_BADGES)
            p.remove(KEY_EQUIPPED_BADGE)
        }
    }

    /** 戴上 / 摘下一枚。戴新的追加在**末尾**（用户刚选的排在最后，符合直觉） */
    suspend fun toggleWornBadge(badgeId: String, worn: Boolean) {
        val current = wornBadgeIds.first()
        setWornBadgeIds(if (worn) current + badgeId else current - badgeId)
    }

    /** 专属减肥计划自设参数：每日缺口 kcal（0=跟随档案） */
    val planDeficitKcal: Flow<Int> = store.data.map { it[KEY_PLAN_DEFICIT] ?: 0 }

    /** 目标减重周数（0=按每周约 0.5kg 自动估算） */
    val planWeeks: Flow<Int> = store.data.map { it[KEY_PLAN_WEEKS] ?: 0 }

    /** 运动目标强度：0=跟随建议(中) / 1=低 / 2=中 / 3=高 */
    val planExerciseLevel: Flow<Int> = store.data.map { it[KEY_PLAN_EXERCISE_LEVEL] ?: 0 }

    suspend fun setPlanDeficitKcal(v: Int) {
        store.edit { it[KEY_PLAN_DEFICIT] = v }
    }

    suspend fun setPlanWeeks(v: Int) {
        store.edit { it[KEY_PLAN_WEEKS] = v }
    }

    suspend fun setPlanExerciseLevel(v: Int) {
        store.edit { it[KEY_PLAN_EXERCISE_LEVEL] = v }
    }

    /**
     * 四餐 + 运动的时间偏好。**只返回用户真正改过的那些键**（没改过的项缺失），
     * 默认值由 [com.healthdiary.app.util.MealPlan.timeOf] 兜底——
     * 在这里补齐默认值的话，以后改默认时间对老用户就不生效了。
     */
    val planMealTimesFlow: Flow<Map<String, String>> = store.data.map { d ->
        MealPlan.parseTimes(d[KEY_PLAN_MEAL_TIMES] ?: "")
    }

    suspend fun planMealTimesOnce(): Map<String, String> = planMealTimesFlow.first()

    /**
     * 「今日行程」那两个开关 + 运动时间的**快照**。
     *
     * 打成一个包是为了压住 `combine` 的参数个数（上限 5）——今日行程那条 Flow 已经要接
     * 日期、运动计划、计划条目、完成记录，再拆成三个输入就超了。顺带给界面一个整体状态。
     *
     * ⚠️ **必须声明在 [planMealTimesFlow] 之后**。Kotlin 的成员属性按书写顺序初始化，
     * 挪到上面去会编译不过（报 `must be initialized`）——看着像「顺序无所谓」，
     * 实际上不行。
     */
    val agendaAutoPrefs: Flow<AgendaAutoPrefs> = combine(
        agendaWeightEnabled, agendaCheckinEnabled, planMealTimesFlow
    ) { weight, checkin, times ->
        AgendaAutoPrefs(
            weightEnabled = weight,
            checkinEnabled = checkin,
            exerciseTime = MealPlan.timeOf(times, MealPlan.KEY_EXERCISE)
        )
    }

    /** 改一项时间（[key] 取 [MealPlan.defaults] 的键：四餐 id 或 "exercise"）。坏值直接忽略 */
    suspend fun setPlanMealTime(key: String, time: String) {
        if (key !in MealPlan.defaults || !MealPlan.isValidTime(time)) return
        store.edit { d ->
            val merged = MealPlan.parseTimes(d[KEY_PLAN_MEAL_TIMES] ?: "").toMutableMap()
            merged[key] = time.trim()
            d[KEY_PLAN_MEAL_TIMES] = MealPlan.encodeTimes(merged)
        }
    }

    /** 一次性写多项（「调整时间」弹窗保存时用，避免多次 edit 事务） */
    suspend fun setPlanMealTimes(times: Map<String, String>) {
        val valid = times.filterKeys { it in MealPlan.defaults }
            .filterValues { MealPlan.isValidTime(it) }
        if (valid.isEmpty()) return
        store.edit { d ->
            val merged = MealPlan.parseTimes(d[KEY_PLAN_MEAL_TIMES] ?: "").toMutableMap()
            merged.putAll(valid)
            d[KEY_PLAN_MEAL_TIMES] = MealPlan.encodeTimes(merged)
        }
    }

    /** 每月生活费预算（JSON 字符串：{"yyyy-MM": 金额}） */
    val monthBudgetJson: Flow<String> = store.data.map { it[KEY_MONTH_BUDGET] ?: "" }

    val expenseCurrency: Flow<ExpenseCurrency> = store.data.map {
        ExpenseCurrency.fromCode(it[KEY_EXPENSE_CURRENCY])
    }

    suspend fun setExpenseCurrency(currency: ExpenseCurrency) {
        store.edit { it[KEY_EXPENSE_CURRENCY] = currency.name }
    }

    val expenseRecordCurrency: Flow<ExpenseCurrency> = store.data.map {
        ExpenseCurrency.fromCode(it[KEY_EXPENSE_RECORD_CURRENCY])
    }

    suspend fun setExpenseRecordCurrency(currency: ExpenseCurrency) {
        store.edit { it[KEY_EXPENSE_RECORD_CURRENCY] = currency.name }
    }

    suspend fun setMonthBudgetJson(json: String) {
        store.edit { it[KEY_MONTH_BUDGET] = json }
    }

    /** 已拿到的本子月份（CSV）。理由与并集语义见 [KEY_NOTE_BOOK_EARNED] */
    val noteBookEarned: Flow<String> = store.data.map { it[KEY_NOTE_BOOK_EARNED] ?: "" }

    suspend fun setNoteBookEarned(csv: String) {
        store.edit { it[KEY_NOTE_BOOK_EARNED] = csv }
    }

    /** 已看过（红点消掉）的本子月份（CSV） */
    val noteBookSeen: Flow<String> = store.data.map { it[KEY_NOTE_BOOK_SEEN] ?: "" }

    suspend fun setNoteBookSeen(csv: String) {
        store.edit { it[KEY_NOTE_BOOK_SEEN] = csv }
    }

    /** 上次用过的版式 / 颜色编号。新建笔记的默认值，见 [KEY_NOTE_LAST_TEMPLATE] */
    val noteLastTemplate: Flow<Int> = store.data.map { it[KEY_NOTE_LAST_TEMPLATE] ?: 0 }

    val noteLastColor: Flow<Int> = store.data.map { it[KEY_NOTE_LAST_COLOR] ?: 0 }

    /** Per-book paper choice stays separate from the individual notes' stationery. */
    fun noteBookStamp(book: String): Flow<Int> = store.data.map {
        it[intPreferencesKey("note_book_stamp_$book")] ?: 0
    }

    suspend fun setNoteBookStamp(book: String, style: Int) {
        store.edit { it[intPreferencesKey("note_book_stamp_$book")] = style }
    }

    suspend fun setNoteLastStyle(templateId: Int, colorId: Int) {
        store.edit {
            it[KEY_NOTE_LAST_TEMPLATE] = templateId
            it[KEY_NOTE_LAST_COLOR] = colorId
        }
    }

    suspend fun setNickname(value: String) {
        store.edit { it[KEY_NICKNAME] = value.trim() }
    }

    suspend fun setBadgeMilestoneShown(streak: Int) {
        store.edit { it[KEY_BADGE_MILESTONE_SHOWN] = streak }
    }

    suspend fun setThemeId(id: String) {
        store.edit { it[KEY_THEME_ID] = id }
        // ⚠️ 快照必须跟着写：只写 DataStore 的话，冷启动首帧会一直用旧主题
        BootSnapshot.putThemeId(context, id)
    }

    suspend fun setWaterGoal(ml: Int) {
        store.edit { it[KEY_WATER_GOAL] = ml }
    }

    suspend fun setBgImagePath(path: String) {
        store.edit {
            it[KEY_BG_IMAGE_PATH] = path
            it[KEY_BG_VERSION] = (it[KEY_BG_VERSION] ?: 0) + 1
        }
        BootSnapshot.putBgImagePath(context, path)
    }

    suspend fun setBgOpacity(v: Float) {
        store.edit { it[KEY_BG_OPACITY] = v }
        BootSnapshot.putBgOpacity(context, v)
    }

    suspend fun setBgOverlay(v: Float) {
        store.edit { it[KEY_BG_OVERLAY] = v }
        BootSnapshot.putBgOverlay(context, v)
    }

    suspend fun setBgScale(scale: String) {
        store.edit { it[KEY_BG_SCALE] = scale }
        BootSnapshot.putBgScale(context, scale)
    }

    suspend fun setBgTexture(id: String) {
        store.edit { it[KEY_BG_TEXTURE] = id }
        BootSnapshot.putBgTexture(context, id)
    }

    suspend fun setAvatarSet(v: Boolean) {
        store.edit { it[KEY_AVATAR_SET] = v }
    }

    suspend fun setHealthAutoSync(enabled: Boolean) {
        store.edit { it[KEY_HEALTH_AUTO_SYNC] = enabled }
    }

    suspend fun setCollageDraft(json: String) {
        store.edit { it[KEY_COLLAGE_DRAFT] = json }
    }

    /**
     * 液态玻璃主题要做实时高斯模糊吗。
     *
     * 默认开。关掉 = **降级模式**：不做 RenderEffect，只用半透明色 + 高光描边。
     * 低端机上实时模糊是逐帧的 GPU 开销，掉帧很明显；而这套背景本来就是柔和色斑，
     * 不做模糊的观感损失很小。API < 31 的机器在 MainActivity 里**自动**降级，
     * 这个开关留给「机器够新但就是卡」的情况。
     */
    val glassBlur: Flow<Boolean> = store.data.map { it[KEY_GLASS_BLUR] ?: SceneDefaults.GLASS_BLUR }

    suspend fun setGlassBlur(enabled: Boolean) {
        store.edit { it[KEY_GLASS_BLUR] = enabled }
        BootSnapshot.putGlassBlur(context, enabled)
    }

    /** 三组血糖目标范围（餐前空腹 / 餐后2小时随机 / 凌晨睡前），单位 mmol/L */
    val bloodSugarTargets: Flow<com.healthdiary.app.data.entity.BloodSugarTargets> = store.data.map { p ->
        com.healthdiary.app.data.entity.BloodSugarTargets(
            fastingMin = p[floatPreferencesKey("bs_fasting_min")] ?: 4.4f,
            fastingMax = p[floatPreferencesKey("bs_fasting_max")] ?: 7.0f,
            postMealMin = p[floatPreferencesKey("bs_post_min")] ?: 4.4f,
            postMealMax = p[floatPreferencesKey("bs_post_max")] ?: 10.0f,
            nightMin = p[floatPreferencesKey("bs_night_min")] ?: 4.4f,
            nightMax = p[floatPreferencesKey("bs_night_max")] ?: 10.0f
        )
    }

    suspend fun setBloodSugarTargets(t: com.healthdiary.app.data.entity.BloodSugarTargets) {
        store.edit { p ->
            p[floatPreferencesKey("bs_fasting_min")] = t.fastingMin
            p[floatPreferencesKey("bs_fasting_max")] = t.fastingMax
            p[floatPreferencesKey("bs_post_min")] = t.postMealMin
            p[floatPreferencesKey("bs_post_max")] = t.postMealMax
            p[floatPreferencesKey("bs_night_min")] = t.nightMin
            p[floatPreferencesKey("bs_night_max")] = t.nightMax
        }
    }

    /** 餐后 2 小时测血糖提醒开关与当前待触发时刻 */
    val postMealSugarAutoPrompt: Flow<Boolean> = store.data.map { p ->
        p[booleanPreferencesKey("bs_post_meal_auto_prompt")] ?: false
    }

    suspend fun setPostMealSugarAutoPrompt(enabled: Boolean) {
        store.edit { it[booleanPreferencesKey("bs_post_meal_auto_prompt")] = enabled }
    }

    val postMealSugarRemindAtMs: Flow<Long> = store.data.map { p ->
        p[longPreferencesKey("bs_post_meal_remind_at_ms")] ?: 0L
    }

    val postMealSugarMealLabel: Flow<String> = store.data.map { p ->
        p[stringPreferencesKey("bs_post_meal_label")] ?: ""
    }

    suspend fun setPostMealSugarReminder(triggerAtMs: Long, mealLabel: String) {
        store.edit { p ->
            p[longPreferencesKey("bs_post_meal_remind_at_ms")] = triggerAtMs
            p[stringPreferencesKey("bs_post_meal_label")] = mealLabel
        }
    }

    suspend fun clearPostMealSugarReminder() {
        store.edit { p ->
            p[longPreferencesKey("bs_post_meal_remind_at_ms")] = 0L
            p[stringPreferencesKey("bs_post_meal_label")] = ""
        }
    }

    /** 场景模式预设：all / fat_loss / glucose / daily */
    val scenePreset: Flow<String> = store.data.map { p ->
        p[stringPreferencesKey("app_scene_preset")] ?: "all"
    }

    suspend fun setScenePreset(preset: String) {
        store.edit { it[stringPreferencesKey("app_scene_preset")] = preset }
    }

    /** Health Connect 最近一次同步时间戳（毫秒） */
    val healthConnectLastSyncMs: Flow<Long> = store.data.map { p ->
        p[longPreferencesKey("hc_last_sync_ms")] ?: 0L
    }

    suspend fun setHealthConnectLastSyncMs(ms: Long) {
        store.edit { it[longPreferencesKey("hc_last_sync_ms")] = ms }
    }

    // ⚠️ 2026-10-11：「截屏后提示生成分享卡片」这个开关**连同整条功能一起删掉了**。
    // 相关的 `screenshotCardPrompt` flow / `setScreenshotCardPrompt` / `KEY_SCREENSHOT_CARD_PROMPT`
    // 都不再存在。分享卡片的**生成能力与入口一点没动**（饮食日历、笔记页顶栏各有一颗），
    // 删掉的只是「截屏 → 弹提示」这条主动引导。
    //
    // DataStore 里残留的旧键不用清：它没有任何读取方，下一次 `edit` 也不会保留它。
}

