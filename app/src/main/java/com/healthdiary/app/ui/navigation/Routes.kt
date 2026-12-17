package com.healthdiary.app.ui.navigation

object Routes {
    // 底部 4 个主页面
    const val HOME = "home"
    const val DIET = "diet"
    const val EXERCISE = "exercise"
    const val PROFILE = "profile"
    const val DIET_REVIEW = "record/diet"
    const val EXERCISE_REVIEW = "record/exercise"
    const val EXERCISE_PLANS = "exercise/plans"

    // 子页面
    const val DIET_ADD = "diet/add"               // ?mealType=&date=
    const val DIET_SCAN = "diet/scan"             // 拍照识别 ?mealType=&date=
    const val DIET_CAMERA = "diet/camera"         // Direct viewfinder; recognition starts after confirmation.
    const val DAILY_STICKER = "notes/daily-sticker"
    /** 通用整屏拍照目的地 ?kind=food|label|sticker；结果经上一个返回栈条目的 SavedStateHandle 回传。 */
    const val CAMERA_RESULT = "camera/result"
    const val CAMERA_RESULT_URI = "camera.result.uri"
    /** 饮食分享海报预览 ?date= */
    const val DIET_POSTER = "diet/poster"
    const val EXERCISE_ADD = "exercise/add"
    const val EXERCISE_PLAN_EDIT = "exercise/plan/edit"   // ?planId=
    const val WELCOME = "profile/welcome"
    const val PROFILE_EDIT = "profile/edit"
    const val HEALTH_TRENDS = "profile/health-trends"
    const val BODY = "profile/body"
    const val BLOOD_SUGAR = "profile/blood-sugar"
    const val WATER = "profile/water"
    const val SLEEP = "profile/sleep"
    const val NOTES = "profile/notes"
    /** 写/改一条笔记。`noteId = -1` 表示新写一条（见 [noteEdit]） */
    const val NOTE_EDIT = "profile/notes/edit"
    /** 我的本子（书架）。由笔记按月实时统计出来，没有自己的表 */
    const val NOTE_BOOKS = "profile/notes/books"
    /** 翻开某一本。`?month=2026-10` */
    const val NOTE_BOOK_READ = "profile/notes/books/read"
    const val RECIPES = "profile/recipes"
    fun recipeEdit(recipeId: Long): String = "$RECIPE_EDIT?recipeId=$recipeId"

    const val RECIPE_EDIT = "recipe/edit"
    /**
     * 食谱推荐（内置方案）。
     *
     * ⚠️ **和上面的 `RECIPES` 不是一回事**：那个是「用户自己收藏的菜谱」。
     * 代码里这套叫 meal plan，只有界面文案才写「食谱」。
     */
    const val MEAL_PLANS = "mealplan/list"
    const val CUSTOM_MEAL_PLAN = "mealplan/custom"
    const val EATING_WINDOW = "diet/eating-window"
    const val MEAL_PLAN_DETAIL = "mealplan/detail"
    const val DAILY_ASSESSMENT = "assessment/daily"
    const val WEEKLY_REPORT = "assessment/weekly"
    /**
     * 今日行程：一天要做什么的**总览与入口**。
     *
     * 带日期参数是因为首页可以翻到过去某天（那张卡跟着首页的日期走），
     * 进了这一页之后还可以左右翻天。
     */
    const val AGENDA = "agenda"                        // ?date=
    /** 未来 7 天的概况（哪几天有安排）。**不带日期**——永远是「从今天起」 */
    const val AGENDA_WEEK = "agenda/week"
    const val MEDICINE = "profile/medicine"
    const val PLAN = "plan"                            // 专属减肥计划
    const val PLAN_HISTORY = "plan/history"            // 近 7 天执行（从计划页进）
    const val PLAN_PREFS = "plan/prefs"                // AI 推荐设置（原「选你喜欢的菜和运动」）
    // 首页各张数据卡点进来的详情页（首页只展示，编辑都在这些页面里）
    const val CALORIE_DETAIL = "plan/calories"         // 热量详情：缺口是怎么算出来的
    const val WEIGHT_CHANGE = "plan/weight-change"     // 体重变化：初始 → 当前 → 目标
    const val TARGET_WEIGHT = "plan/target"            // 目标体重：改目标值
    const val TODAY_EXERCISE = "plan/today-exercise"   // 今日运动详情 ?date=
    const val STICKER = "sticker"
    const val STICKER_CALENDAR = "sticker/calendar"

    /**
     * 分享卡片。`?month=yyyy-MM-dd`（该月任意一天，进来会归一到 1 号）。
     *
     * ⚠️ 做成**路由**而不是「页面内叠一层全屏」：后面笔记 / 周报 / 减重进度都要接进来，
     * 统一走这一条路，各自只要把自己的内容包成 `ShareCardSource` 就行。
     */
    const val SHARE_CARD = "share/card"

    /** 分享卡片路由。`month` 传该月任意一天即可，页面内部会归一 */
    fun shareCard(month: String): String = "$SHARE_CARD?month=$month"

    /** 分享卡片的**笔记**版。和 [SHARE_CARD] 同一页，只是卡片内容换成当月笔记 */
    const val SHARE_NOTES = "share/notes"

    fun shareNotes(month: String): String = "$SHARE_NOTES?month=$month"
    const val APP_FONT = "settings/app-font"
    const val COLLAGE = "collage"
    const val EXPENSES = "profile/expenses"
    /** 全部明细：当月完整流水（从每日开销的「最近明细」标题右侧进） */
    const val EXPENSE_DETAILS = "profile/expenses/all"
    /** 减重详情：点首页「减重进度」升起的面板（Dialog 目的页，样式同热量透视） */
    const val WEIGHT_DETAIL = "plan/weight-detail"
    const val REPORTS = "profile/reports"
    const val SETTINGS = "profile/settings"
    // ---- 设置的四个二级页 ----
    // 2026-10-03：设置首页精简成六张卡（每行只有标题 + 当前值），
    // 原来挤在一级页上的细节全部下沉到这四个页面
    const val SETTINGS_APPEARANCE = "profile/settings/appearance"  // 外观模式 · 配色主题
    const val SETTINGS_BACKGROUND = "profile/settings/background"  // 首页显示设置（保留旧路由用于恢复已保存的导航栈）
    const val SETTINGS_PRIVACY = "profile/settings/privacy"
    const val SETTINGS_REMINDERS = "profile/settings/reminders"
    const val SETTINGS_DATA = "profile/settings/data"              // 导出 / 导入 / 重置
    const val SETTINGS_AI = "profile/settings/ai"
    const val NUTRITION_SOURCES = "profile/settings/nutrition"   // 营养数据服务（USDA 等）                  // AI 开关 · 识别 · 经期状态
    const val AI_SETTINGS = "profile/ai"        // AI 服务（服务商 / Key / 模型，运行时配置）
    const val SCAN_FEEDBACK = "profile/scanfeedback"  // 识别反馈汇总（哪类菜最常认错）
    const val CHAT = "chat"                     // 与 AI 对话（只读，基于本地数据摘要）
    const val FOODBOOK = "foodbook"
    const val GUIDE = "profile/guide"        // 使用指南（功能地图，每项直接跳转）
    const val PRIVACY = "profile/privacy"
    const val TERMS = "profile/terms"
    /**
     * 隐私政策 + 使用条款**合并成一页两个标签**。
     *
     * 设置首页原来占两行（各带一句灰说明），两页内容又都不长；
     * 合成一行入口之后，[PRIVACY] / [TERMS] 两条老路由仍然可用（各自落到对应标签），
     * 「关于 Ease」弹窗里那个「隐私政策」按钮也还指着它们。
     */
    const val LEGAL = "profile/legal"
    const val FAVORITES = "favorites"              // ?mealType=&date=（我的常吃）
    const val BADGES = "profile/badges"            // 我的徽章
    const val AVATAR_CROP = "settings/avatar_crop" // 头像裁剪（复用同一页的 avatarMode）

    // 便便模块（记录 / 方案 两个页内 tab）
    const val STOOL = "stool"
    const val STOOL_ADD = "stool/add"              // ?date=
    const val STOOL_GUT = "stool/gut"              // 肠道健康评测
    const val BLOOD_PRESSURE = "blood_pressure"    // 血压与静息心率
    const val MEDICAL_EXAM = "medical_exam"        // 体检报告与化验单档案
    // 亲密记录模块（月历主页 + 统计子页）
    // ⚠️ 它的入口**不在**「我的」页，而是下沉在「设置 → 隐私」分组里——
    // 见 `ToolRegistry` 里那条 ToolDef 上方的说明
    const val INTIMACY = "intimacy"
    const val INTIMACY_ADD = "intimacy/add"        // ?date=
    const val INTIMACY_STATS = "intimacy/stats"


    // 本机那套「账号作用域 / 设备全局」的二分法表达不了「属于双方」这件事）。
    // 所以它必须联网才能用，也必须在未登录时明确说清楚。

    // 周期记录（生理期）模块：月历主页 + 统计子页。
    // 入口在「我的」页靠后位置（ToolCatalog 的 STATS 分组末尾），命名取中性的「周期记录」。
    // **没有独立的「新建」页**：日历上点一下就是标记/取消，长按在**底部 Sheet** 里改细节
    // （需求原文是「长按弹出详情编辑」，而且没有「新建记录」这个动作）
    // ⚠️ 统计**不是**独立路由，而是主页里的一个页内 tab（见 `PageBottomTabs`）——
    // 底部导航切页比「顶栏点一下跳到另一个全屏页」更符合这个模块的浏览节奏，
    // 也和便便模块的结构一致。所以这里只有两条路由
    const val PERIOD = "period"
    // 首次进入的一步设置：问一下周期/经期天数，可以直接跳过
    const val PERIOD_SETUP = "period/setup"

    // ---- 「知行」学习模块 ----
    // 独立模块：计划 / 记录 / 计时 / 统计 / 提醒 五条子路由。
    // 入口在「我的」页的工具列表（`ToolRegistry`），**不动底部导航**。
    // ⚠️ 原来的 `study/calendar` 已经并进 `study/stats`（那一页顶部有「统计 / 日历」切换），
    // 所以这里没有单独的日历路由了。
    const val STUDY = "study"
    const val STUDY_PLANS = "study/plans"
    const val STUDY_PLAN_EDIT = "study/plan/edit"    // ?planId=（0 = 新建）
    const val STUDY_RECORDS = "study/records"        // ?planId=（可选，从计划详情进来时带）
    const val STUDY_TIMER = "study/timer"
    const val STUDY_STATS = "study/stats"
    const val STUDY_REMINDER = "study/reminder"

    /** 新建 / 编辑学习计划。`planId = 0` 表示新建 */
    fun studyPlanEdit(planId: Long = 0L): String = "$STUDY_PLAN_EDIT?planId=$planId"

    /**
     * 学习记录历史，可带计划过滤来源，也可带一个分类。
     *
     * [category] 是统计页「学习分类」那一行点进来的钻取目标 —— 不带它的话，
     * 点「英语」和点「数学」都会落到「全部记录」，看着像筛过了其实没有。
     * 分类名是中文自由文本，必须编码后再拼进 URL。
     */
    fun studyRecords(planId: Long = 0L, category: String = ""): String =
        "$STUDY_RECORDS?planId=$planId" +
            if (category.isBlank()) "" else "&category=" + android.net.Uri.encode(category)

    val mainTabs = setOf(HOME, DIET, EXERCISE, PROFILE)

    fun mealPlanDetail(planId: String, day: Int = 1): String =
        "$MEAL_PLAN_DETAIL?planId=$planId&day=$day"

    /**
     * 饮食分享海报的**预览页**。`date` 是海报要出的那一天。
     *
     * ⚠️ 进这一页**不写相册** —— 用户在预览页按「保存到相册」才写。
     * 手动入口和「截图自动触发」都走这里（见 `DietPosterScreen` 的说明）。
     */
    fun dietPoster(date: String): String = "$DIET_POSTER?date=$date"

    fun dietAdd(mealType: String, date: String): String =
        "$DIET_ADD?mealType=$mealType&date=$date"

    fun dietScan(mealType: String, date: String, photoUri: String? = null): String =
        "$DIET_SCAN?mealType=$mealType&date=$date" +
            (photoUri?.let { "&photoUri=${android.net.Uri.encode(it)}" } ?: "")

    fun dietCamera(mealType: String, date: String): String =
        "$DIET_CAMERA?mealType=$mealType&date=$date"

    fun cameraResult(kind: String): String = "$CAMERA_RESULT?kind=$kind"

    fun dailySticker(photoUri: String): String = "$DAILY_STICKER?photoUri=${android.net.Uri.encode(photoUri)}"

    fun exerciseAdd(date: String): String = "$EXERCISE_ADD?date=$date"

    fun exercisePlanEdit(planId: Long): String =
        "$EXERCISE_PLAN_EDIT?planId=$planId"

    fun favorites(mealType: String, date: String): String =
        "$FAVORITES?mealType=$mealType&date=$date"

    /** 带着日历上选中的日期进添加页；没选就是今天 */
    fun stoolAdd(date: String): String = "$STOOL_ADD?date=$date"

    fun intimacyAdd(date: String): String = "$INTIMACY_ADD?date=$date"

    /**
     * 写一条笔记。
     *
     * [noteId] 传 [NO_NOTE]（-1）= 新写一条，[date] 是它落在哪一天
     * （首页点某个空日子的加号就是走这条，把那天带进去）。
     * 传具体 id = 改那条既有的笔记，此时 [date] 由库里那条决定。
     */
    fun noteEdit(noteId: Long, date: String): String = "$NOTE_EDIT?noteId=$noteId&date=$date"

    /** [noteEdit] 里「新写一条」的 id 哨兵。和 [NO_ITEM] 是两回事，别混用 */
    const val NO_NOTE = -1L

    /** 翻开某个月的本子。[month] 形如 `2026-10` */
    fun noteBookRead(month: String): String = "$NOTE_BOOK_READ?month=$month"


    /** 今日运动详情带着首页正在查看的日期进去——首页可以翻到过去某天，「今日」得跟着变 */
    fun todayExercise(date: String): String = "$TODAY_EXERCISE?date=$date"

    /** 今日行程。理由同 [todayExercise]：「今日」要跟着首页查看的日期走 */
    fun agenda(date: String): String = "$AGENDA?date=$date"

    /**
     * 热量详情。
     *
     * ⚠️ 必须带上首页正在查看的日期：这一页是首页那张卡的展开，首页翻到前天时点进来，
     * 账也得是前天的——不带日期的话它会永远按「今天」算，正是「切换日期后仍然显示上一日期的数据」。
     */
    fun calorieDetail(date: String): String = "$CALORIE_DETAIL?date=$date"

    /**
     * 带某一条进去的行程页 —— 提醒通知点开走这个，**落地就展开那一条的编辑面板**。
     *
     * [itemId] 用 `-1` 表示「不带」。[Routes.AGENDA] 那条路由的 itemId 参数默认值也是 -1，
     * 所以老的 `agenda(date)` 调用不受影响。
     */
    fun agendaItem(date: String, itemId: Long): String = "$AGENDA?date=$date&itemId=$itemId"

    const val ARG_ITEM_ID = "itemId"
    const val NO_ITEM = -1L
}
