package com.healthdiary.app.data.ai

/**
 * 报表/周报的 AI 分析提示词与缓存键。
 *
 * 铁律：**聚合数字一律在 Kotlin 侧算好再喂给模型**，绝不让它自己去算——
 * 模型做算术必错，而用户看到的是「基于我自己数据」的分析，错了会误导减脂决策。
 * 这里只负责把已经算准的结论转成有洞察、可执行的话。
 */
object AnalysisPrompts {

    /** 深度分析输出行数上限（含「过去回顾 / 现在怎么样 / 未来怎么做」小节标题与分点正文） */
    const val ANALYSIS_LINE_LIMIT = 36

    /**
     * 「重新分析」时轮换的重点深入视角。
     * 每次都会保留完整的「过去 · 现在 · 未来」三段结构，但优先把当前聚焦维度剖析得更透彻。
     */
    val FOCUS_AREAS = listOf(
        "饮食结构与餐次配比",
        "运动执行与恢复节奏",
        "热量缺口与体重趋势",
        "睡眠、饮水与作息习惯",
        "饮食开销与可持续性",
        "整体节奏与下阶段突破"
    )

    private val COMMON_RULES = """
        输出结构与要求（非常重要，请给出具体、翔实、有价值的完整解读，绝不要只敷衍三五句）：
        1. 严格按以下三个小节标题分段输出，行首不要使用 markdown 星号（**）或井号（#）：
           【过去回顾】
           【现在怎么样】
           【未来怎么做】
        2. 篇幅权重分配（重点放在「现在怎么样」与「未来怎么做」）：
           - 【过去回顾】（约占 20%，输出 2~3 条）：提炼这段时间最关键的变化轨迹、记录覆盖度以及前半段与后半段的走势差异，用给定数据说话，不要写成机械流水账；
           - 【现在怎么样】（核心重点之一，约占 35%，输出 3~4 条，每条 45~90 字）：深入诊断目前所处的真实状态——当前能量缺口是否稳健可持续、三大营养素（蛋白质/碳水/脂肪）与餐次结构是否失衡、运动频次与睡眠/饮水恢复是否匹配，明确肯定当前做得好的地方，并点出眼下最值得解决的 1~2 个关键瓶颈；
           - 【未来怎么做】（最核心重点，约占 45%，输出 4~6 条，每条 50~100 字）：给出具体、可量化、明天就能落地的分维度行动方案——
             a) 饮食调整：具体到早/午/晚或加餐怎么搭配、蛋白质/主食/油脂如何微调，不鼓励极端节食或跳餐；
             b) 运动与恢复：结合当前已完成量和节奏给出下阶段频次、时长与强度安排；
             c) 习惯微调：结合饮水、睡眠或饮食开销给出 1~2 个低门槛做法；
             d) 下阶段目标：给出未来 7 天或下一个周期清晰可检验的阶段目标与观察指标。
        3. 语气像真诚可靠的健康同伴，不指责、不喊口号、不用「失败」「太差」这类贬损词；不堆砌感叹号与 emoji。
        4. 没记录或数据不足的维度如实略过或说明记录覆盖不足，绝不硬编数字，也绝不把「未记录」等同于「没吃/没运动」。
        5. **直接输出最终报告**，第一行就是【过去回顾】，不要输出思考过程、开场白或自我解释。
        6. **看情况说话，别说不合时宜的话**：
           - 已经运动过、或运动量已达到建议量 → **绝对不要**再催促「多运动 / 加练」，改为肯定已完成量并给拉伸、补水、睡眠恢复及下周期保持节奏的建议；
           - 现在是**晚上或深夜** → 不要建议今晚去运动或去健身房，当天建议聚焦拉伸、避免夜宵、早点休息，运动安排放到明天或下周；
           - 统计天数只有 1 天时 → **不要拿单日体重波动下趋势结论**（一天内波动多为水分变化）。
        7. 本次在保持三段完整结构的同时，请优先围绕「{focus}」这一视角展开更细致的剖析与建议；如果提供了「上一次的分析」，请换新角度补充更深入的洞察，避免照搬旧句。
    """.trimIndent()

    val WEEKLY_TEMPLATE = """
        你是一个温和、专业、不说教的减脂与健康生活顾问。这是用户本周期的完整记录汇总，请基于这些已算好的真实数据，输出一份详实、具体、重点落在「现在怎么样」和「未来怎么做」的深度周期报告。
        现在时间：{timeOfDay}
        统计区间：{from} ~ {to}（共 {days} 天）
        体重：{weightLine}
        日均热量缺口：{gapAvg} kcal（算法：当天全天总消耗（基础代谢 + 日常活动 + 专项运动）− 当天摄入，逐日算再平均；缺口为正=在减）
        日均摄入：{intakeAvg} kcal（建议目标 {targetIntake} kcal）
        日均蛋白质：{proteinAvg} g
        运动情况：{exerciseNote}（合计消耗 {exerciseTotal} kcal，{exerciseDays} 天有运动，完成计划 {planDone} 项）
        睡眠：日均夜间 {sleepAvg}，平均质量 {sleepQuality}/5
        开支 ¥{expense}，收入 ¥{income}，结余 {net}
        {extraContext}
        {previousBlock}

        $COMMON_RULES
    """.trimIndent()

    val REPORT_TEMPLATE = """
        你是一个温和、专业、不说教的减脂与健康生活顾问。这是用户选定时段的完整数据报表汇总，请基于这些已算好的真实数据，输出一份详实、具体、重点落在「现在怎么样」和「未来怎么做」的深度数据解读。
        现在时间：{timeOfDay}
        统计区间：{from} ~ {to}（共 {days} 天，粒度：{rangeLabel}）
        体重：{weightLine}
        日均热量缺口：{gapAvg} kcal（算法：当天全天总消耗（基础代谢 + 日常活动 + 专项运动）− 当天摄入，逐日算再平均；缺口为正=在减）
        日均摄入：{intakeAvg} kcal；日均运动消耗 {exerciseAvg} kcal
        运动情况：{exerciseNote}
        日均蛋白质/碳水/脂肪：{proteinAvg}/{carbAvg}/{fatAvg} g
        日均喝水：{waterL} L
        开支 ¥{expense}，收入 ¥{income}，结余 {net}
        {extraContext}
        {previousBlock}

        $COMMON_RULES
    """.trimIndent()

    /**
     * 人格标签：把这段日子的**记录习惯**压成一个 4~6 字的标签 + 一句出处。
     *
     * 和 [WEEKLY_TEMPLATE] 的区别：那个是「给建议」，这个是「让人看见自己的样子」。
     * 所以刻意锁死 2 行，并且明确不许用「自律型」「佛系」这类谁都能套的空话——
     * 那种标签用户看一眼就忘了，等于没做。
     */
    val PERSONA_TEMPLATE = """
        根据真实记录，给这段生活写一个轻松、口语化的「人格标签」。这只是近期记录的小印象，不是性格诊断。
        统计区间：{from} ~ {to}（{days} 天）
        记录覆盖：饮食 {foodDays} 天 / 运动 {exerciseDays} 天 / 体重 {weightDays} 天 / 睡眠 {sleepDays} 天
        餐次记录：{mealHabit}
        实际记录的运动名称：{topExercise}
        日均已记录摄入：{intakeAvg} kcal（计划目标 {targetIntake} kcal）
        日均记录口径的热量缺口：{gapAvg} kcal；记录不完整时不能推断实际吃多吃少。
        已记录运动消耗：{exerciseTotal} kcal
        体重记录：{weightLine}

        只输出两行：第一行标签，4—6字；第二行依据，不超过30字。
        用干净、现代、有呼吸感的杂志风中文短语（偏向状态词、节奏感、生活切片感）。
        绝对禁止使用「XX人」「XX者」「XX家」「XX派」「XX官」「XX管家」「追风人」「小能手」「达人」这类老套土气后缀，也避免古风句式和堆叠形容词。
        风格参考：例如「坡度节奏」「微风步频」「山野步调」「轻步日常」「三餐有味」「轻盈轨迹」「好眠时刻」「稳态节奏」「生活切片」，只有相应记录存在时才贴合使用。
        不使用「小日常」「小手账」「小记录」「观察中」这种流水账标题，不用「王者」「自律」夸大能力，不评价人的身材和外貌。
        每个标签必须能在给定记录里找到直接依据。没有举铁、哑铃或杠铃记录，就绝不能写举铁、撸铁；去健身房、打卡、爬坡或跑步都不等于举铁。
        不能从一种运动推断另一种，不能把记录天数推成每天坚持、爱好或能力，也不因缺失记录推断没做。
        不编造食物喜好、睡眠规律、减重成效或心理性格。数据少就说「生活切片」。
        不赞美挨饿或过度运动。不要序号、Markdown、前缀、思考过程和开场白。
    """.trimIndent()

    /** 人格标签只取 2 行：标签 + 出处 */
    const val PERSONA_LINE_LIMIT = 2

    /** 现在几点——决定能不能建议「去运动」 */
    fun timeOfDay(hour: Int): String = when (hour) {
        in 5..10 -> "早上 $hour 点"
        in 11..13 -> "中午 $hour 点"
        in 14..17 -> "下午 $hour 点"
        in 18..21 -> "晚上 $hour 点"
        else -> "深夜 $hour 点"
    }

    /**
     * 运动情况**要说清楚已完成的量**，否则模型会对着一个「有运动」的布尔值
     * 继续劝你去运动（用户实测踩过：「今天运动好多了还提示要多运动」）。
     */
    fun exerciseNote(exerciseKcal: Float, targetKcal: Float?): String = when {
        exerciseKcal <= 0f -> "本时段还没有运动记录"
        targetKcal != null && targetKcal > 0f && exerciseKcal >= targetKcal ->
            "已运动消耗 ${exerciseKcal.toInt()} kcal，**已达到**本时段建议量 ${targetKcal.toInt()} kcal"
        targetKcal != null && targetKcal > 0f ->
            "已运动消耗 ${exerciseKcal.toInt()} kcal（本时段建议量约 ${targetKcal.toInt()} kcal）"
        else -> "已运动消耗 ${exerciseKcal.toInt()} kcal"
    }

    /** 把上一次的分析包成一段「换个角度」的输入；首次分析时为空 */
    fun previousBlock(previous: List<String>): String =
        if (previous.isEmpty()) ""
        else "上一次的分析（这次请换个角度，不要重复）：\n" + previous.joinToString("\n") { "· $it" }

    fun weeklyPrompt(
        from: String,
        to: String,
        days: Int,
        weightLine: String,
        gapAvg: String,
        intakeAvg: String,
        targetIntake: String,
        proteinAvg: String,
        exerciseTotal: String,
        exerciseDays: Int,
        planDone: Int,
        sleepAvg: String,
        sleepQuality: String,
        expense: String,
        income: String,
        net: String,
        timeOfDay: String,
        exerciseNote: String,
        focus: String,
        previous: List<String> = emptyList(),
        extraContext: String = ""
    ): String = WEEKLY_TEMPLATE
        .replace("{focus}", focus)
        .replace("{count}", ANALYSIS_LINE_LIMIT.toString())
        .replace("{from}", from).replace("{to}", to).replace("{days}", days.toString())
        .replace("{timeOfDay}", timeOfDay)
        .replace("{exerciseNote}", exerciseNote)
        .replace("{extraContext}", extraContext)
        .replace("{previousBlock}", previousBlock(previous))
        .replace("{weightLine}", weightLine)
        .replace("{gapAvg}", gapAvg)
        .replace("{intakeAvg}", intakeAvg)
        .replace("{targetIntake}", targetIntake)
        .replace("{proteinAvg}", proteinAvg)
        .replace("{exerciseTotal}", exerciseTotal)
        .replace("{exerciseDays}", exerciseDays.toString())
        .replace("{planDone}", planDone.toString())
        .replace("{sleepAvg}", sleepAvg)
        .replace("{sleepQuality}", sleepQuality)
        .replace("{expense}", expense).replace("{income}", income).replace("{net}", net)

    fun reportPrompt(
        from: String,
        to: String,
        days: Int,
        rangeLabel: String,
        weightLine: String,
        gapAvg: String,
        intakeAvg: String,
        exerciseAvg: String,
        proteinAvg: String,
        carbAvg: String,
        fatAvg: String,
        waterL: String,
        expense: String,
        income: String,
        net: String,
        timeOfDay: String,
        exerciseNote: String,
        focus: String,
        previous: List<String> = emptyList(),
        extraContext: String = ""
    ): String = REPORT_TEMPLATE
        .replace("{focus}", focus)
        .replace("{count}", ANALYSIS_LINE_LIMIT.toString())
        .replace("{from}", from).replace("{to}", to).replace("{days}", days.toString())
        .replace("{rangeLabel}", rangeLabel)
        .replace("{timeOfDay}", timeOfDay)
        .replace("{exerciseNote}", exerciseNote)
        .replace("{extraContext}", extraContext)
        .replace("{previousBlock}", previousBlock(previous))
        .replace("{weightLine}", weightLine)
        .replace("{gapAvg}", gapAvg)
        .replace("{intakeAvg}", intakeAvg)
        .replace("{exerciseAvg}", exerciseAvg)
        .replace("{proteinAvg}", proteinAvg)
        .replace("{carbAvg}", carbAvg)
        .replace("{fatAvg}", fatAvg)
        .replace("{waterL}", waterL)
        .replace("{expense}", expense).replace("{income}", income).replace("{net}", net)

    fun personaPrompt(
        from: String,
        to: String,
        days: Int,
        foodDays: Int,
        exerciseDays: Int,
        weightDays: Int,
        sleepDays: Int,
        mealHabit: String,
        topExercise: String,
        intakeAvg: String,
        targetIntake: String,
        gapAvg: String,
        exerciseTotal: String,
        weightLine: String
    ): String = PERSONA_TEMPLATE
        .replace("{from}", from).replace("{to}", to).replace("{days}", days.toString())
        .replace("{foodDays}", foodDays.toString())
        .replace("{exerciseDays}", exerciseDays.toString())
        .replace("{weightDays}", weightDays.toString())
        .replace("{sleepDays}", sleepDays.toString())
        .replace("{mealHabit}", mealHabit)
        .replace("{topExercise}", topExercise)
        .replace("{intakeAvg}", intakeAvg)
        .replace("{targetIntake}", targetIntake)
        .replace("{gapAvg}", gapAvg)
        .replace("{exerciseTotal}", exerciseTotal)
        .replace("{weightLine}", weightLine)

    /**
     * 人格标签按行切：最多 [PERSONA_LINE_LIMIT] 行。
     * 顺手剥掉模型爱加的前后缀（「1.」「标签：」「「」」）——第一行要当成大字直接打在卡上，
     * 带一个「标签：」前缀会很难看。
     */
    fun parsePersona(raw: String): List<String> =
        AiText.clean(raw).split('\n').asSequence()
            .map { it.trim() }
            .map { it.removePrefix("-").trim() }
            .map { it.replace(Regex("^[0-9０-９]+[.、)）:：]\\s*"), "").trim() }
            .map { it.replace(Regex("^(标签|说明|解释|理由)[:：]\\s*"), "").trim() }
            .map { it.trim('「', '」', '“', '”', '"', '\'') }
            .filter { it.isNotEmpty() }
            .take(PERSONA_LINE_LIMIT)
            .toList()

    /**
     * 按行切分模型输出，保留【过去回顾】【现在怎么样】【未来怎么做】结构小节，
     * 顺手剥除 markdown 粗体/标题符号与多余序号。
     */
    fun parse(raw: String): List<String> =
        AiText.clean(raw).split('\n').asSequence()
            .map { it.trim() }
            .map { it.replace("**", "").replace(Regex("^#+\\s*"), "").trim() }
            .map { line ->
                val normalizedHeader = when {
                    Regex("^(?:[一二三123][.、:：\\s]*)?【?过去(?:回顾|表现|总结)?】?[:：]?$").matches(line) -> "【过去回顾】"
                    Regex("^(?:[一二三123][.、:：\\s]*)?【?现在(?:怎么样|状态|诊断|分析)?】?[:：]?$").matches(line) -> "【现在怎么样】"
                    Regex("^(?:[一二三123][.、:：\\s]*)?【?未来(?:怎么做|建议|行动|计划)?】?[:：]?$").matches(line) -> "【未来怎么做】"
                    else -> line
                        .removePrefix("-").removePrefix("·").removePrefix("•").trim()
                        .replace(Regex("^[0-9０-９]+[.、)）:：]\\s*"), "").trim()
                }
                normalizedHeader
            }
            .filter { it.isNotEmpty() }
            .take(ANALYSIS_LINE_LIMIT)
            .toList()

    /**
     * 体重那一行。
     * - **单日直接不谈体重**：一天内的波动基本是水分，分析了只会误导（用户实测反馈过）
     * - 样本太少时如实说明，别让模型对着 1 个点编趋势
     */
    fun weightLine(start: Float?, end: Float?, change: Float?, samples: Int, days: Int): String = when {
        days <= 1 -> "（单日不分析体重，一天内的波动属正常水分变化）"
        start == null || end == null -> "本时段没有体重记录"
        samples < 2 -> "本时段只有 1 次体重记录（${"%.1f".format(end)} kg），无法判断趋势"
        else -> "期初 %.1f kg → 期末 %.1f kg，变化 %+.1f kg（共 %d 次记录）"
            .format(start, end, change ?: 0f, samples)
    }

    /**
     * 存储版本，与 `AiPrompts` 的反馈格式**分开**。
     * 改过输出结构（a4：过去·现在·未来 深度长报告）后 +1，旧的 5 行短缓存自动失效重算。
     */
    private const val STORED_VERSION = "a4"

    fun storedText(lines: List<String>): String =
        (listOf(STORED_VERSION) + lines).joinToString("\n")

    /** 读缓存；版本不符（老数据，可能含思考过程）返回 null = 当作没缓存，让用户重新分析 */
    fun readStored(text: String): String? {
        val parts = text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.firstOrNull() != STORED_VERSION) return null
        return parts.drop(1).joinToString("\n")
    }

    // ---- 缓存键：同区间结果稳定，不设 TTL，靠「重新分析」强制刷新 ----

    /**
     * 缓存键 = **区间 + 数据指纹**。
     *
     * 带上指纹是为了让「数据变了」这件事**自己把缓存作废**：报告里的数字一变，
     * 键就变，读不到缓存 → 自动重新生成；数字没变则命中同一个键，一次多余的请求都不发。
     *
     * 指纹由 `WeeklyReportViewModel.fingerprint()` 算，**只取真正会进提示词的那几个数**，
     * 而且要粗粒度取整 —— 摄入从 1502 变到 1503 kcal 不该重算一份分析。
     */
    fun weeklyKey(from: String, to: String, fingerprint: String = ""): String =
        "weekly:${from}_$to:$fingerprint"

    fun reportKey(range: String, from: String, to: String): String = "report:$range:${from}_$to"

    /** 人格标签与「总结建议」分开缓存：两者提示词与解析规则都不同，共用一个键会互相覆盖 */
    fun personaKey(from: String, to: String, fingerprint: String = ""): String =
        "persona:${from}_$to:single-persona-v7:$fingerprint"

    // =======================================================================
    // 「专属减脂计划 → 近7天」页顶部的 AI 本周小结
    // =======================================================================

    /**
     * 与 [WEEKLY_TEMPLATE] 是**两条不同的提示词**，别合并：
     * 那条服务「每周周报」页，输出 5 行、要覆盖饮食/运动/睡眠/开销多方向；
     * 这里的诉求是**一段话、极短**（文档原话：「非常简短」），放在计划页顶部当摘要。
     * 混用会让摘要变成一段长分析，把下面的数据卡片挤没了。
     *
     * 用户给的硬要求：不制造夸张的鼓励、不根据单日数据过度判断、不用「失败/太差」这类负面词。
     */
    private val PLAN_WEEKLY_TEMPLATE = """
        你是一个温和、不说教的减脂助手。下面是用户最近 7 天的执行情况，请写一句简短的小结。
        统计区间：{from} ~ {to}（共 {days} 天）
        饮食记录：{dietDays} 天有记录；运动：{exerciseDays} 天达标；记录完整（饮食+运动都有）：{fullDays} 天
        平均摄入：{intakeAvg} kcal/天（建议目标 {targetIntake} kcal）
        平均蛋白质：{proteinAvg} g/天
        运动合计：{exerciseTotal} kcal，{exerciseCount} 次，共 {exerciseMinutes} 分钟
        体重变化：{weightLine}

        要求：
        1. **只输出一段话，40~60 字**，不要分行、不要序号、不要 markdown、不要开场白；
        2. 只说数据支持的事实 + 一个可执行的小建议，不要复述我给你的每个数字；
        3. 像同伴而不是教练：不喊口号、不夸张地表扬、**绝对不要用「失败」「太差」「糟糕」这类负面词**；
        4. **不要根据单日数据下结论**（一天内的体重和摄入波动没有参考价值）；
        5. 做得好的地方就肯定，没什么可说的就简短收尾，不要硬找问题；
        6. **直接输出最终结果**，不要输出思考过程或解释。
    """.trimIndent()

    fun planWeeklyPrompt(
        from: String,
        to: String,
        days: Int,
        dietDays: Int,
        exerciseDays: Int,
        fullDays: Int,
        intakeAvg: String,
        targetIntake: String,
        proteinAvg: String,
        exerciseTotal: String,
        exerciseCount: Int,
        exerciseMinutes: Int,
        weightLine: String
    ): String = PLAN_WEEKLY_TEMPLATE
        .replace("{from}", from).replace("{to}", to).replace("{days}", days.toString())
        .replace("{dietDays}", dietDays.toString())
        .replace("{exerciseDays}", exerciseDays.toString())
        .replace("{fullDays}", fullDays.toString())
        .replace("{intakeAvg}", intakeAvg).replace("{targetIntake}", targetIntake)
        .replace("{proteinAvg}", proteinAvg)
        .replace("{exerciseTotal}", exerciseTotal)
        .replace("{exerciseCount}", exerciseCount.toString())
        .replace("{exerciseMinutes}", exerciseMinutes.toString())
        .replace("{weightLine}", weightLine)

    /** 计划页周小结的缓存键。与 `weekly:` 前缀区分开，`deleteByPrefix` 时互不误伤 */
    fun planWeeklyKey(to: String): String = "planweekly:$to"
}
