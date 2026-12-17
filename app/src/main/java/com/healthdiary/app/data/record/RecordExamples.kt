package com.healthdiary.app.data.record

/**
 * 输入示例的分组。**只影响「怎么摆」，不影响「支不支持」**。
 *
 * 三个标签是从用户的表达方式切的，不是从功能切的：
 * 说一件事、一口气说几件同类的、一口气说几件不同类的。
 */
enum class ExampleGroup(val label: String) {
    /** 一句话一件事 */
    SINGLE("单条"),

    /** 一句话里几件同类的事 */
    MULTI("多条"),

    /** 一句话里跨功能的事（记 + 花 + 计划） */
    MIXED("混合"),
}

/**
 * 一条输入示例。
 *
 * @param text  用户会照着说的话。**必须是自然口语**，不要写成「体重:65kg」这种字段格式——
 *              小易的卖点就是不用学格式，示例写成格式就等于在教格式。
 * @param kinds 这句话**应当**被解析出的记录类型。
 *              ⚠️ 这里只声明「这句示例是用来演示哪几种能力的」，不是解析结果的精确断言
 *              —— 真解析交给模型。它的用处有两个：
 *              1. 单测据此检查 [RecordKind] 有没有被漏掉（见 `RecordExamplesTest`）；
 *              2. 界面上拿 `kinds.first()` 去取图标，保证示例和记录卡用的是同一套图标。
 */
data class RecordExample(val text: String, val kinds: List<RecordKind>)

/**
 * **小易的输入示例目录 —— 唯一出处。**
 *
 * ## 为什么单独一个文件
 *
 * 在这之前示例是写死在聊天页面里的一个 `private val`：加一种 AI 能力要动聊天页的源码，
 * 而且很容易只加功能、忘了加示例（或者反过来，示例里写着其实解析不了的能力）。
 * 现在示例在这里，聊天页面只负责**渲染**它，加能力时改的是这个文件。
 *
 * ## 硬规则
 *
 * 1. **每一句都必须是真能解析的。** 小易目前支持的类型就是 [RecordKind] 那 13 种
 *    （饮食 / 运动 / 开销 / 步数 / 体重 / 喝水 / 睡眠 / 小睡 / 身高 / 行程 / 学习 / 笔记 / 健身打卡）。
 *    写一个解析不了的例子，等于教用户白试一次——**比不展示更伤**。
 *    `RecordExamplesTest` 会检查这 13 种有没有至少各被覆盖一次：将来加了新类型却忘了加示例，
 *    测试会红，而不是等用户在真机上试出来。
 * 2. **不要写「预计 / 大概花了多少钱」当成已经花掉的钱。** 模型那边有「计划不算已完成」的规则
 *    （见 `RecordPrompts`），示例也不该给出反例。
 * 3. 一餐饭的钱**不要再单列一条开销**：模型会把它折进饮食的价格里（同一条规则），
 *    所以 [RecordKind.EXPENSE] 的示例用的是「打车 / 买水果」这类**不是饭**的支出。
 */
object RecordExamples {

    /** 单条：一句话一件事。**这里是 13 种类型各一条**，是「能力清单」的展示面 */
    private val SINGLE = listOf(
        RecordExample("早餐吃了两个鸡蛋", listOf(RecordKind.FOOD)),
        RecordExample("刚刚跑步30分钟", listOf(RecordKind.EXERCISE)),
        RecordExample("打车花了25元", listOf(RecordKind.EXPENSE)),
        RecordExample("今天走了8000步", listOf(RecordKind.STEPS)),
        RecordExample("今天体重65公斤", listOf(RecordKind.WEIGHT)),
        RecordExample("今天喝了500毫升水", listOf(RecordKind.WATER)),
        RecordExample("昨晚睡了7个小时", listOf(RecordKind.SLEEP)),
        RecordExample("中午小睡了30分钟", listOf(RecordKind.NAP)),
        RecordExample("我的身高是182厘米", listOf(RecordKind.HEIGHT)),
        RecordExample("明天下午3点去图书馆", listOf(RecordKind.AGENDA)),
        RecordExample("今天学了2小时英语", listOf(RecordKind.STUDY)),
        RecordExample("记一条笔记：今天状态不错", listOf(RecordKind.NOTE)),
        RecordExample("今天去健身房打卡了", listOf(RecordKind.GYM)),
        RecordExample("早上空腹血糖5.4", listOf(RecordKind.BLOOD_SUGAR)),
        RecordExample("刚刚测血压118/76，心率68", listOf(RecordKind.BLOOD_PRESSURE)),
    )

    /** 多条：一句话里几件同类的事，看的是「拆得开、不重不漏」 */
    private val MULTI = listOf(
        RecordExample("早餐吃了鸡蛋和牛奶，午餐吃了米饭和青菜", listOf(RecordKind.FOOD)),
        RecordExample("今天买水果花了18元，买文具花了12元", listOf(RecordKind.EXPENSE)),
        RecordExample("明天上午9点开会，下午3点去健身", listOf(RecordKind.AGENDA)),
        RecordExample("今天喝了500毫升水，跑步30分钟", listOf(RecordKind.WATER, RecordKind.EXERCISE)),
    )

    /** 混合：一句话里跨功能的事，看的是「记的、花的、计划的各归各位」 */
    private val MIXED = listOf(
        RecordExample("今天午餐吃了米饭和红烧肉，晚上7点去跑步", listOf(RecordKind.FOOD, RecordKind.AGENDA)),
        RecordExample("今天体重65公斤，早餐吃了鸡蛋和牛奶", listOf(RecordKind.WEIGHT, RecordKind.FOOD)),
        RecordExample("今天学了2小时英语，去健身房打卡了，还记了一条笔记",
            listOf(RecordKind.STUDY, RecordKind.GYM, RecordKind.NOTE)),
    )

    /** 全部示例，按分组顺序 */
    val all: List<Pair<ExampleGroup, List<RecordExample>>> = listOf(
        ExampleGroup.SINGLE to SINGLE,
        ExampleGroup.MULTI to MULTI,
        ExampleGroup.MIXED to MIXED,
    )

    /** 某一组下的示例 */
    fun of(group: ExampleGroup): List<RecordExample> =
        all.first { it.first == group }.second
}
