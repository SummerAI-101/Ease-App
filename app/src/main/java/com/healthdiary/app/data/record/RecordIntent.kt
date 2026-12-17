package com.healthdiary.app.data.record

import android.util.Log
import kotlin.math.abs

/**
 * 「用户是在**问**，还是在**说**」——记录卡片的第二道闸。
 *
 * ## 为什么提示词之外还要有这么一层代码
 *
 * 提示词里写清楚了「问句不产生记录」，也确实有用，但**不能只靠它**：
 * 真机上实测过，问「这个月钱花在哪里了？」时模型不但没听，还把自己回答里的
 * 汇总数字（购物 605.53、正餐 540.66、总支出 2131.22）当成了「待新增的开销记录」。
 * 用户随手一点「确认添加」，这些**已经存在**的历史数据就会被重复计入一遍——
 * 而重复的数字不会报错，只会让账目悄悄错掉，用户对不上账时根本找不到原因。
 *
 * 所以这里加一道**确定性的**判断：用户的问句一律不产出记录。
 *
 * ## 判据（两侧刻意不重叠）
 *
 * | | 特征 | 结论 |
 * |---|---|---|
 * | **在说** | 陈述 + 具体数值 + 具体对象（见 [looksLikeRecordStatement]） | [Intent.RECORD] |
 * | **在问** | 疑问形式（问号 / 疑问词 / 句尾语气词）**且**没有「新增一笔」这类陈述性动作 | [Intent.QUERY] |
 * | 其它 | 都不命中 | [Intent.UNCLEAR]（交给模型） |
 *
 * 关键在**「在问」那条多了个「且」**：只要句子里有明确的记录动作（「记一下」「帮我记」），
 * 哪怕它同时带着问号，也不算问句——这正是需求里说的「查询意图不包含新增一笔这种
 * 明确的陈述性动作描述」。
 *
 * ⚠️ 时间词（「今天」「刚才」）**不参与判断**。需求点名的那句
 * 「我今天中午花了15块3吃了半只烤鸭和一碗米饭」有具体数值（15块3）和具体对象
 * （烤鸭、米饭），无论带不带时间词都是记录意图。
 *
 * ## 已知取舍
 *
 * [Intent.UNCLEAR] 一律**放行**（退回给模型判断）。误判的后果是用户记的东西
 * 被无声丢掉，比漏判严重：漏判只是「这次没用上这道闸」，下一轮还有机会。
 */
object RecordIntent {

    /**
     * 强疑问标记。命中任意一个就**可能是**问句（还要看有没有记录动作，见 [classify]）。
     *
     * 刻意**不含**「什么」和单独的「几」：「没什么胃口，就喝了点粥」是陈述句，
     * 把这类句子判成问句会让用户的记录无声地丢掉。宁可漏判（退回给模型判断），
     * 也不要误判——漏判的后果是「这次没用上这道闸」，误判的后果是「用户记的东西没了」。
     */
    private val QUERY_MARKERS = listOf(
        "多少", "怎么样", "怎样", "如何",
        "哪里", "哪儿", "哪个", "哪些", "哪几",
        "是不是", "有没有", "够不够", "超没超", "超标了", "合理吗",
        "花在哪", "用在哪", "吃了多少", "摄入了多少"
    )

    /** 句尾的这些语气词 + 问号，都是「在问」的形态标记 */
    private val QUESTION_TAILS = listOf("吗", "呢", "么", "?", "？")

    /**
     * 「新增一笔」这类**明确的陈述性动作**。
     *
     * 需求里点名：「查询意图……且不包含『新增一笔』这种明确的陈述性动作描述」。
     * 所以只要命中这里，哪怕句尾挂着问号也不按问句处理——
     * 「帮我记一下午饭18块，这个月花了多少了？」里那笔 18 块是要留下的。
     */
    private val RECORD_ACTIONS = listOf(
        "帮我记", "记一下", "记下", "记录一下", "记上", "记下来", "记一笔",
        "补记", "添加一", "新增一", "存一下", "记个账", "记账", "记开销", "记支出"
    )

    private val EN_RECORD_ACTION = Regex(
        """(?:^|[.!?;]\s*)(?:(?:please|help me|can you|could you)\s+)?(?:log|record|add|save|track)\s+(?:my\b|that\b|a\b|an?\s+\d|\d|this\b|(?:breakfast|lunch|dinner|water|steps|exercise|weight|expense)\b)""",
        RegexOption.IGNORE_CASE
    )
    private val EN_RECORD_OBJECT = Regex(
        """\b(?:ate|drank|had|breakfast|lunch|dinner|snack|walked|ran|cycled|worked out|trained|spent|paid|bought|weighed|slept|studied|grams?|kilograms?|kg|liters?|steps|workout|glucose|blood sugar|blood pressure|heart rate|bpm)\b""",
        RegexOption.IGNORE_CASE
    )
    private val EN_QUERY = Regex(
        """^(?:what|when|where|which|why|how|do|does|did|is|are|should|would|could|can)\b""",
        RegexOption.IGNORE_CASE
    )

    /** 阿拉伯数字——最硬的一个「具体数值」信号 */
    private val ARABIC_DIGIT = Regex("""\d""")

    /**
     * 中文数量词：「半只」「一碗」「两公里」「半小时」。
     *
     * 光靠阿拉伯数字会漏掉「昨天跑步半小时」这类口语说法，而它明确是记录意图。
     * 单位表刻意**不含**「天」和单独的「米」「里」：它们太泛，
     * 「这一天」「三米外」这类跟记账没关系的话会被误判成数值。
     */
    private val CN_QUANTITY = Regex(
        """[半一二两三四五六七八九十百千万]+""" +
            """(个|只|碗|杯|瓶|份|斤|克|片|块|根|颗|勺|盒|袋|条|张|次|口|支|层|""" +
            """公里|千米|分钟|小时|步|毫升|升|卡|度)"""
    )

    /**
     * 「具体对象」——能被这个 App 记下来的东西或动作。
     *
     * 按记录的六种类型分组，和 `RecordDraft` 的 kind 一一对应，加新类型时照着补。
     * 不追求穷举食物名（那是不可能的），只要覆盖「用户会说出口的动作词」就够——
     * 判据是「数值 **且** 对象」，两个都命中才下结论，单靠关键词表本来就不稳。
     */
    private val RECORD_OBJECTS = listOf(
        // 饮食
        "吃", "喝", "餐", "饭", "菜", "肉", "鱼", "蛋", "奶", "粥", "面", "汤",
        "零食", "水果", "饮料", "奶茶", "咖啡", "茶", "酒", "外卖", "食堂", "火锅", "烧烤",
        "鸡", "鸭", "牛", "猪", "羊", "虾", "包", "饼", "粉", "米", "水",
        // 运动
        "跑", "走", "骑", "游", "健身", "瑜伽", "力量", "有氧", "训练", "运动", "拉伸",
        "深蹲", "俯卧撑", "跳绳", "爬山", "爬坡", "爬楼", "坡走", "登山", "徒步", "单车",
        // 开销
        "花", "买", "消费", "支付", "付款", "支出", "开销", "账",
        "结账", "充值", "缴费", "打车", "地铁", "公交",
        // 体重 / 身高 / 身体围度
        "体重", "称重", "公斤", "斤", "kg", "KG",
        "身高", "腰围", "体脂", "体测",
        // 步数
        "步",
        // 睡眠 / 小睡
        "睡", "起床", "入睡", "午休", "小睡", "打盹", "眯",
        // 学习（知行）—— 「记一下背单词40分钟」「看书一小时」
        // ⚠️ 刻意**不含**光秃秃的「学」：它是「同学」「数学」「觉得」的一部分，
        // 命中面太宽，会把一堆闲聊推进 RECORD，而 RECORD 是会触发重问模型的（多花钱）。
        "学习", "背单词", "单词", "看书", "读书", "复习", "刷题", "做题", "上课", "网课",
        // 笔记
        "笔记",
        // 行程 —— 「下午三点开会」「明天十点面试」
        // ⚠️ 同样不含「约」：它一半的用法是「大约3点」这种模糊量词，不是约会
        "开会", "会议", "面试", "日程", "行程", "体检", "复诊", "挂号",
        // 排便
        "排便", "大便", "厕所",
        // 血糖 / 血压 / 心率
        "血糖", "空腹血糖", "餐后血糖", "测糖", "mmol",
        "血压", "高压", "低压", "收缩压", "舒张压", "心率", "脉搏", "mmHg"
    )

    /** 用户这句话的意图。三分类而不是布尔值：投不投票都说不清的句子有独立的好处（见类注释） */
    enum class Intent { RECORD, QUERY, UNCLEAR }

    /** 疑问**形态**：问号 / 句尾语气词 / 疑问词。只判形态，不管有没有记录动作 */
    private fun looksLikeQuestionForm(t: String): Boolean {
        if (t.endsWith("？") || t.endsWith("?")) return true
        if (QUESTION_TAILS.any { t.endsWith(it) }) return true
        return QUERY_MARKERS.any { t.contains(it) }
    }

    /**
     * 是不是在**说**一件刚发生、可以记下来的事：**具体数值 + 具体对象**。
     *
     * 两个条件都要满足，缺一不可：
     * - 只有数值（「这个月2131」）→ 多半是在看汇总，不是一笔新记录；
     * - 只有对象（「我吃了烤鸭」）→ 没有可提取的量，记不了，退化给模型当闲聊。
     */
    fun looksLikeRecordStatement(text: String): Boolean {
        val t = text.trim()
        if (t.isEmpty()) return false
        val hasValue = ARABIC_DIGIT.containsMatchIn(t) || CN_QUANTITY.containsMatchIn(t)
        if (!hasValue) return false
        return RECORD_OBJECTS.any { t.contains(it) } || EN_RECORD_OBJECT.containsMatchIn(t)
    }

    /**
     * 意图判定。这是「问 / 说」的**唯一入口**，[looksLikeQuery] 只是它的一个视图。
     *
     * 顺序有意义：
     * 1. 疑问形态 **且** 没有记录动作 → 问句。两个条件缺一不可，
     *    所以「帮我记一下午饭18块，这个月花了多少了？」不会被判成问句（那 18 块要留下）；
     * 2. 否则只要够得上「陈述 + 数值 + 对象」→ 记录；
     * 3. 都不命中 → 说不清，交给模型。
     */
    fun classify(text: String): Intent {
        val t = text.trim()
        if (t.isEmpty()) return Intent.UNCLEAR
        val hasAction = RECORD_ACTIONS.any { t.contains(it) } || EN_RECORD_ACTION.containsMatchIn(t)
        // Questions and hypothetical plans can contain meal, money and duration numbers.
        // Keep those out of the record/retry path; explicit saving and reminders still take precedence.
        if (!hasAction && !t.contains("提醒") && (
            Regex("(?:帮我|请|给我).{0,8}(?:规划|制定|安排|解释|分析|计算|求解|解答|翻译|写)").containsMatchIn(t) ||
            Regex("^(?:规划|制定|计算|求解|证明|翻译|解释|解答)").containsMatchIn(t) ||
            listOf("这道题", "旅游攻略", "旅行攻略", "怎么使用", "怎么用", "如何使用").any { t.contains(it) }
        )) return Intent.QUERY
        if (!hasAction && (looksLikeQuestionForm(t) || EN_QUERY.containsMatchIn(t))) return Intent.QUERY
        if (looksLikeRecordStatement(t) || hasAction) return Intent.RECORD
        return Intent.UNCLEAR
    }

    /**
     * 判断用户这句话是不是在**问**。
     *
     * 判据刻意简单（疑问形态 + 有没有记录动作），因为简单的东西**可测、可解释、不会漂移**。
     */
    fun looksLikeQuery(text: String): Boolean = classify(text) == Intent.QUERY

    /**
     * 该不该为了「一条记录都没拿到」重问一次模型。
     *
     * 这是**正向**那道闸的触发条件，和 [filter] 的「丢弃」方向相反：
     * 判据是「用户在陈述一件有数值有对象的事，模型却什么都没给」——
     * 真机上复现过：这句话被答成了「记录里没有这项」。
     *
     * 两个条件都必要：
     * - 只看着「没拿到记录」就重问 → 每一句闲聊都要多花一次调用；
     * - 只看着「用户在陈述」就重问 → 模型已经答对的时候也白问一遍。
     *
     * ⚠️ 触发的时机是「模型**一条都没给**」，而不是「给了但被 [filter] 丢了」。
     * 后一种说明模型本来就给错了方向，闸门也没变，重问一遍是同样的结果。
     */
    fun shouldRetryForMissingRecords(userText: String, drafts: List<RecordDraft>): Boolean =
        drafts.isEmpty() && classify(userText) == Intent.RECORD

    /** 明显是「统计结果」而不是「一笔具体交易」的词 */
    private val STAT_WORDS = listOf(
        "总支出", "总收入", "总计", "合计", "累计", "汇总", "平均",
        "单笔最大", "最大支出", "占比", "总额", "总开销", "总花销"
    )

    /** 日期区间，例如「2026-09-01 至 2026-09-30」。单个日期不算——那可能是一笔的日期 */
    private val DATE_RANGE = Regex("""\d{1,4}[-/年]\d{1,2}[-/月]?\d{0,2}\s*[至到~]\s*\d""")

    /**
     * 这一项看起来是不是「回答里的统计数字」而不是「用户说的一笔」。
     *
     * 需求里点名了两种情况：时间是一个区间、描述是「总支出」「单笔最大支出」这类。
     *
     * 这一条和「问句」是**两个独立的维度**：问句过滤的是「整句话的意图」，
     * 这里过滤的是「单条草稿长什么样」。哪怕用户在陈述，混进来的汇总项也照丢。
     */
    fun looksLikeStatistic(d: RecordDraft): Boolean {
        val hay = listOfNotNull(
            d.foodName, d.exerciseName, d.category, d.note, d.drinkName,
            // 加了新类型就要跟着加：行程/学习/笔记的正文里同样可能混进「总支出 2131」
            // 这类回答里的汇总数字，漏掉一个字段就是漏掉一条重复记账的路
            d.agendaTitle, d.studyContent, d.noteContent
        ).joinToString(" ")
        if (STAT_WORDS.any { hay.contains(it) }) return true
        // 步数/体重/喝水这几类的名字是固定文案，只看它们自己的描述字段有没有区间
        return DATE_RANGE.containsMatchIn(hay)
    }

    /** 金额比对的容差：一分钱。浮点相等不能直接 `==` */
    private const val MONEY_EPSILON = 0.01

    private val EXPENSE_ONLY = Regex(
        "(?:只(?:想|要|需(?:要)?)?|就(?:想|要)|仅(?:仅|需(?:要)?)?|单独|光)(?:帮我|给我)?(?:补)?" +
            "(?:记(?:个|一笔)?账|记(?:录)?(?:这笔)?(?:开销|支出|费用))"
    )

    /** 只处理明确的录入范围；普通的饮食加价格仍走原来的单条饮食记录。 */
    fun isExpenseOnly(text: String): Boolean {
        val compact = text.replace(Regex("\\s+"), "")
        if (Regex("(?:不想|不要|不用|不需要|别)(?:再|重复)?(?:登记|记录|记|添加)?饮食").containsMatchIn(compact) &&
            listOf("记账", "记开销", "记支出").any { compact.contains(it) }) return true
        return EXPENSE_ONLY.findAll(compact).any { match ->
            val prefix = compact.substring(0, match.range.first)
            listOf("不", "不是", "不要", "别", "不想", "不需要").none { prefix.endsWith(it) }
        }
    }

    /** 模型仍给了饮食时，把明确要补记的饭钱转为开销，避免再次增加摄入。 */
    private fun expensesWithoutFood(drafts: List<RecordDraft>): List<RecordDraft> {
        val expenses = drafts.filter { it.kind == RecordKind.EXPENSE }
        return drafts.mapNotNull { d ->
            if (d.kind != RecordKind.FOOD) return@mapNotNull d
            if (d.price <= 0.0) return@mapNotNull null
            if (expenses.any { it.date == d.date && abs(it.amount - d.price) < MONEY_EPSILON }) {
                return@mapNotNull null
            }
            RecordDraft(
                kind = RecordKind.EXPENSE, id = d.id, date = d.date, dateResolved = d.dateResolved,
                amount = d.price, category = d.expenseCategoryOrDefault,
                note = d.foodName.takeIf { it.isNotBlank() }
            ).withWarnings()
        }
    }

    /**
     * 丢掉「和某条**带价格的饮食草稿**同额的独立开销草稿」。
     *
     * 带价格的饮食记录在开销页里**本身就是一条支出行**（`ExpensesViewModel` 把
     * `food_record.price` 当支出读）。模型如果既给了「饮食 ¥18」又给了「开销 ¥18」，
     * 用户一点确认，同一顿饭就被算了两次——而重复的数字不会报错，只会让账悄悄错掉。
     * 提示词里已经写明「这笔钱只给一条饮食」，但真机上模型两个都给过。
     *
     * 判定只看**金额相等**，不看文字：模型给的两条描述通常一个说「宫保鸡丁」、
     * 一个说「午饭」，靠文字匹配必然漏。金额相等就够说明是同一笔——
     * 用户在同一句话里说出两个一模一样的金额、而其中一笔还不是这顿饭，这不太可能。
     *
     * ⚠️ 只在**同一批次**内比。跨批次要去查库，而这里是个纯函数（也因此可测）。
     */
    private fun dropFoodExpenseDuplicates(drafts: List<RecordDraft>): List<RecordDraft> {
        val foodPrices = drafts
            .filter { it.kind == RecordKind.FOOD && it.price > 0.0 }
            .map { it.price }
        if (foodPrices.isEmpty()) return drafts
        return drafts.filterNot { d ->
            d.kind == RecordKind.EXPENSE &&
                foodPrices.any { abs(it - d.amount) < MONEY_EPSILON }
        }
    }

    /** 过滤结果。[droppedAsQuery] / [droppedStats] / [droppedDuplicates] 只用于日志与可观测性 */
    data class Result(
        val drafts: List<RecordDraft>,
        val droppedAsQuery: Int = 0,
        val droppedStats: Int = 0,
        val droppedDuplicates: Int = 0
    ) {
        val allDropped: Boolean get() = drafts.isEmpty()
    }

    /**
     * 按用户原话过滤一遍模型给出的草稿。
     *
     * @param userText 用户这一轮**原话**（不是模型的回答）
     */
    fun filter(userText: String, drafts: List<RecordDraft>): Result {
        if (drafts.isEmpty()) return Result(emptyList())

        if (classify(userText) == Intent.QUERY) {
            // 问句一律不产出记录。这里不做「只留下看起来像记录的」那种折中——
            // 折中就等于把判断权又交回给了模型，而这道闸存在的全部意义就是**不交给它**
            Log.w("EaseChatIntent", "用户是在提问，丢弃 ${drafts.size} 条草稿：「${userText.take(30)}」")
            return Result(emptyList(), droppedAsQuery = drafts.size)
        }

        val kept = drafts.filterNot { looksLikeStatistic(it) }
        val dropped = drafts.size - kept.size
        if (dropped > 0) {
            Log.w("EaseChatIntent", "丢弃 $dropped 条疑似统计结果的草稿：「${userText.take(30)}」")
        }

        // 第三道：同一笔钱被「带价饮食 + 开销」记两遍
        val scoped = if (isExpenseOnly(userText)) expensesWithoutFood(kept) else kept
        val deduped = dropFoodExpenseDuplicates(scoped)
        val dup = scoped.size - deduped.size
        if (dup > 0) {
            Log.w("EaseChatIntent", "丢弃 $dup 条与带价饮食重复的开销草稿：「${userText.take(30)}」")
        }

        return Result(deduped, droppedStats = dropped, droppedDuplicates = dup)
    }
}
