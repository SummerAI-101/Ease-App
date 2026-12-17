package com.healthdiary.app.data

/**
 * 「这些数据是谁的」——每一张表要么属于某个账号，要么属于这台手机。**没有第三种**。
 *
 * ## 为什么要把这件事写成一个显式的清单
 *
 * 换账号时要把本机缓存整体重建（清空 + 用云端那份填回来），而**清哪些表**是个
 * 后果不可逆的决定：漏清一张，上一个账号的数据就会留在新账号名下、还会被同步上去
 * （等于把 A 的记录写进 B 的云端）；多清一张，用户自建的食材/运动模板/记账分类
 * 会凭空消失。
 *
 * 靠人工在代码里维护清空列表是会漂移的——`HealthRepository.clearAllData()`
 * 就漏掉了 `scan_feedback`：`ScanFeedbackDao.clearAll()` 早就写好了，却从来没被调用过。
 * 所以这里把两份清单集中成**唯一来源**，并由 `tools/verify_sync_scope.py` 强制校验
 * 「所有表 ⊆ 账号作用域 ∪ 设备全局，且两者不相交」。加了新表却忘了归类，校验会红。
 *
 * ## 判断标准
 *
 * - **账号作用域**：内容描述的是「这个人」——他的记录、他的档案、他为自己的数据生成的
 *   AI 分析。换个人登录，这些就不该再显示。
 * - **设备全局**：内容描述的是「这台手机的词典和偏好」——食物库、运动项目词典、
 *   记账分类、喝水槽位。换个人登录，这些照旧可用；它们更像输入法词库，不像个人记录。
 *
 * ⚠️ 不要因为「反正是本机的」就把某张表塞进设备全局。判据是**内容描述的是谁**，
 * 不是它存不存云端。
 */
object SyncScope {

    /**
     * 账号作用域：换账号时整体清掉、用云端那份重建。
     *
     * 含 `sync_tombstone`——**这条最容易漏，漏了会删掉别人账号的数据**：
     * 墓碑是「这条被删了」的指令，上一个账号留下的墓碑如果跟着上传，
     * 会把新账号云端里 uid 相同的记录标成删除。
     */
    val accountScoped: List<String> = listOf(
        // ---- 参与同步的记录 ----
        "water_log", "body_record", "stool_record", "food_record", "exercise_record",
        "sleep_record", "sleep_nap", "intimacy_record", "intimacy_photo",
        "exercise_plan", "exercise_plan_item", "exercise_plan_done",
        "recipe", "recipe_ingredient",
        "food_book", "favorite_food", "note", "expense_entry", "payment_event",
        "sticker_placement", "chat_message", "profile",

        // ---- 旧逐条协议未覆盖；V5 完整同步与备份均包含这些表 ----
        // 身高：profile.heightCm 是会同步的，而 height_record 是它的历史。不同步的话
        // 换账号后 `resolveMetrics()` 会拿旧账号的身高当基准，用户一保存就写进新账号。
        "height_record",
        "blood_sugar_record",
        "blood_pressure_record",
        "medical_exam_record",
        // 包含饮食记录触发的签到和独立的手动签到
        "checkin_record",
        "gym_checkin",
        // 按日期缓存的 AI 文案与报表，都带着上一个账号的数据上下文
        "daily_feedback", "ai_analysis",
        // 识别准确率反馈：记的是「这个人的哪些菜被认错了」，还带着他当时用的模型
        "scan_feedback",
        // 日签卡片：按日期 + 本机图片路径
        "day_card",
        // 肠道自评
        "gut_assessment",

        // ---- 周期记录（生理期）----
        // 三张表都**刻意没有 uid / updatedAt 列**，即永不上传云端（走 gut_assessment 同一条路）。
        // 但它们描述的是「这个人」的身体数据，换账号必须清掉。
        //
        // ⚠️ `period_symptom` 放这边是**刻意偏离** `expense_category` / `drink_shortcut`
        // 那两张配置表的 deviceGlobal 归类：症状名本身就是隐私内容（用户自建的「偏头痛」
        // 之类），不该在换账号后留给下一个账号看见。代价是换账号会清掉自定义标签，
        // 由 `seedPeriodSymptomsIfEmpty()` 重新灌回 8 个预置。
        "period_record",
        "period_symptom",
        "period_record_symptom",

        // ---- 今日行程 ----
        // 自动项（运动/体重/打卡）本身是从账号下的记录推出来的，自建项和
        // 「改过时间 / 删掉某条」更是这个人自己的安排，换账号必须清掉。
        // ⚠️ 它有 `uid` 列（给将来的同步留路），但**没有对应的 `SyncModule`**——
        // v1 只存本机，所以归到「不参与同步，但同样属于这个人」这一档。
        "agenda_item",
        // ⚠️ 提醒设置必须跟 `agenda_item` 同档：它的键是 `c:<行程 id>` / `d:<refKey>`，
        // 指的正是上面那条「这个人自己的安排」。换账号时只清行程、不清提醒，
        // 会留下一批指向别人数据的孤儿键。**这一条是补的**——
        // v37 新增这张表时漏了归类，`tools/verify_sync_scope.py` 一直在报。
        "agenda_reminder",
        "agenda_task",
        "medicine",
        "medicine_log",

        // 学习计划、记录、计时与提醒都描述当前用户，不能留给下一个账号。
        "study_plan", "study_record", "study_timer", "study_reminder",

        // ---- 不是业务数据，但必须跟着账号走 ----
        "sync_tombstone",
    )

    /**
     * 设备全局：换账号**不清**。理由见文件头。
     *
     * ⚠️ 这里的 `food` 还牵着一条外键：`recipe_ingredient -> food` 是
     * `ON DELETE CASCADE`。清 `food` 会连带删光所有菜谱配料，而且 `SyncEngine`
     * 落地菜谱时是按**食物名**反查 `food.id` 的，查不到就静默跳过那条配料——
     * 结果是一份菜谱只剩名字、配料全没了，且没有任何报错。
     */
    val deviceGlobal: List<String> = listOf(
        "food",             // 食物库（内置 + 用户自建）
        "food_override",    // 用户按成分表做的营养校正
        "exercise_template",// 运动项目词典
        "expense_category", // 记账分类（内置 + 用户自建）
        "drink_shortcut",   // 喝水快捷槽位
        // 食谱方案套用后的「计划餐」。**是"本机进行中的临时状态"，不是用户数据**：
        // V5 完整备份与同步保留计划餐；这里的设备分类仅约束旧版账号清理逻辑。
        "planned_meal",
        "meal_plan_target",
    )
}
