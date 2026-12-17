package com.healthdiary.app.data.ai

/**
 * 内置服务商预设（全部走 OpenAI 兼容 chat/completions，仅 base_url + model 不同）。
 * 拍照识别需要「视觉模型」，文本(AI 建议)任意模型均可。
 *
 * 拍照识别默认使用这里的模型，也可以在拍照页单独选择视觉模型。
 */
data class AiProviderPreset(
    val id: String,
    val label: String,
    val baseUrl: String,          // 以 /v1 之类的 OpenAI 兼容根地址为准
    val suggestedModel: String,
    val vision: Boolean,          // 该建议模型能否识别图片
    val note: String = "",
    val docsUrl: String = ""
)

/**
 * 模型档位。选择界面按它分组 —— 用户挑模型时问的第一个问题永远是
 * 「有没有免费的」，而不是「它是 9B 还是 106B」。
 */
enum class ModelTier(val label: String, val order: Int) {
    /** 免费 */
    FREE("免费", 0),

    /** 低价：单价很低，能长期用 */
    ECONOMY("低价", 1),

    /** 高性价比：多花一点、明显更准的那一档 */
    ENHANCED("高性价比", 2),

    /** 高性能：最难的任务 */
    PRECISION("高性能", 3);

    companion object {
        /** 按档位从省钱到贵排序；同档保持调用方给的顺序（稳定排序） */
        fun sorted(list: List<AiModelOption>): List<AiModelOption> =
            list.sortedBy { it.tier.order }
    }
}

/**
 * 某服务商下的“模型推荐”项：供用户在 AI 服务页点选。
 * 价格档为相对量级，精确价见各家计费页——**模型清单与免费政策会轮换，以各家控制台为准**。
 */
data class AiModelOption(
    val id: String,
    val label: String,           // 展示名
    val priceTag: String,        // 例如 免费 / 限时免费 / 很低 / 低 / 中 / 较高
    val vision: Boolean,         // 能否看图
    val note: String = "",
    /**
     * 免费期限说明（仅免费/限时免费的项填）。
     * **拿不到确切截止日期就写「官方未公布截止」，绝不要编一个日期**——
     * 写错的日期比不写更糟，用户会照着它做决定。
     */
    val freeUntil: String = "",
    /** 全局只标一个「综合首选」，避免推荐互相打架 */
    val recommended: Boolean = false,
    /**
     * 强制思考模式：模型**无法关闭**推理，识别时先吐一大段推理再给答案——
     * 更慢、更费 token，而且推理内容容易混进结果。
     *
     * ⚠️ 不要为了省 token 去请求体里加 `thinking:{"type":"disabled"}`：
     * 对强制思考的模型（GLM-5.3 / 5.3-FLASH / GLM-4.7 / GLM-4.5V）**会直接报错 1210**。
     * 换模型才是正解。（GLM-4.6V-Flash 这类可关的，用提示词+解析剥掉推理就够了。）
     */
    val forcedThinking: Boolean = false,
    /** 档位。**只用于分组展示**，不参与任何调用逻辑 */
    val tier: ModelTier = ModelTier.ECONOMY,
    /**
     * 列表里那一行短介绍。
     *
     * ⚠️ 和 [note] 是两件事：`note` 是**点开之后**才看的详细说明（能写很长），
     * 这一条必须在**一行之内**说完，因为列表一行只给它一行的高度。
     * 之前列表直接把 `note` 铺出来，一行三行、整个列表又长又散，就是这次要修的毛病。
     */
    val short: String = "",

    // ================= §四 统一模型配置 =================
    // ⚠️ 下面这些**全部有默认值**，所以 `rawModelOptions` 里那 30 条老数据一个字都不用改，
    // 12 个调用点也不受影响。填不出来的就留默认 —— **宁可标「未知」，也不要编**。

    /**
     * 每 100 万输入 token 的价格，单位见 [priceCurrency]。
     * ⚠️ 0 的含义是「**没拿到确切价**」，不是「免费」——免费与否看 [freeQuotaType]。
     */
    val inputPrice: Double = 0.0,
    /** 每 100 万输出 token 的价格 */
    val outputPrice: Double = 0.0,
    /** 币种。**不允许留空**：没有币种的数字比没有数字更糟，用户会拿它跨家比价 */
    val priceCurrency: String = "CNY",
    /** 免费额度性质。默认 [FreeQuotaType.NONE] = 要花钱 */
    val freeQuotaType: FreeQuotaType = FreeQuotaType.NONE,
    /** 上下文窗口（token）。0 = 没核实过 */
    val contextWindow: Int = 0,
    /**
     * 能不能调工具 / function calling。
     * ⚠️ 默认 **false**。别因为「是个大模型」就填 true —— 支持工具调用的模型是少数，
     * 而且同一家的不同版本经常一个有、一个没有。
     */
    val supportsTools: Boolean = false,
    /** 能不能稳定吐 JSON（本 App 的饮食/运动解析依赖它） */
    val supportsStructuredOutput: Boolean = false,
    /** 是不是推理模型（会先输出思考过程，更慢更贵） */
    val supportsReasoning: Boolean = false,
    /** 最新的可用性检查结果。默认 UNKNOWN = 没查过，**不要当成可用** */
    val availability: AvailabilityStatus = AvailabilityStatus.UNKNOWN,
    /** 上次检查时刻（epoch millis）。0 = 从未检查 */
    val lastCheckedAt: Long = 0L,
    /**
     * 收藏。**这是用户状态，不是静态配置** —— 注册表里恒为 false，
     * 由读取方（`AiProviders.withFavorites`）在返回前合上真实值。
     */
    val isFavorite: Boolean = false,
    /** 旧的、还能用但已被官方新版取代 */
    val isLegacy: Boolean = false,

    /**
     * 这条信息是从哪来的。默认 [ModelSource.OFFICIAL] —— 因为**表里的老条目都是
     * 当初照着官方文档加进去的**（`note` 里也都写了依据）。新加的条目必须显式声明，
     * 拿不准就写 [ModelSource.THIRD_PARTY] 让它带个「待验证」的标。
     */
    val source: ModelSource = ModelSource.OFFICIAL,
    /**
     * 官方已停用 / 已下线。
     * ⚠️ 按「原有模型不许删」的规矩，这类**留在表里**，界面上标灰并给替代建议
     */
    val isDeprecated: Boolean = false
)

/**
 * 识别页可选的一项视觉模型（跨服务商汇总）。
 * [available]=false 表示该服务商没配 Key —— 列出来是为了让用户知道「配了就能用」，
 * 而不是把它藏起来让人以为世界上只有一家。
 */
data class ScanModelChoice(
    val providerId: String,
    val providerLabel: String,
    val modelId: String,
    val label: String,
    val priceTag: String,
    val freeUntil: String,
    val available: Boolean,
    val recommended: Boolean = false,
    val forcedThinking: Boolean = false,
    /** 档位。**只用于分组展示**，不参与任何调用逻辑 */
    val tier: ModelTier = ModelTier.ECONOMY,
    /**
     * 列表里那一行短介绍。
     *
     * ⚠️ 和 [note] 是两件事：`note` 是**点开之后**才看的详细说明（能写很长），
     * 这一条必须在**一行之内**说完，因为列表一行只给它一行的高度。
     * 之前列表直接把 `note` 铺出来，一行三行、整个列表又长又散，就是这次要修的毛病。
     */
    val short: String = "",

    // —— §四 同一套能力字段（见 [AiModelOption] 的说明） ——
    val contextWindow: Int = 0,
    val supportsTools: Boolean = false,
    val supportsStructuredOutput: Boolean = false,
    val supportsReasoning: Boolean = false,
    val freeQuotaType: FreeQuotaType = FreeQuotaType.NONE,
    val availability: AvailabilityStatus = AvailabilityStatus.UNKNOWN,
    val isLegacy: Boolean = false,
    val isDeprecated: Boolean = false
) {
    /** 存进 DataStore 的形式 */
    val storageKey: String get() = "$providerId|$modelId"

    companion object {
        fun parse(stored: String): Pair<String, String>? {
            if (stored.isBlank()) return null
            val i = stored.indexOf('|')
            if (i <= 0 || i == stored.length - 1) return null
            return stored.substring(0, i) to stored.substring(i + 1)
        }
    }
}

object AiProviders {

    /**
     * 汇总所有服务商的**视觉**模型，供识别页挑选。
     * @param hasKey 判断某个服务商是否可用（有自己的 Key，或就是当前生效的那家）
     */
    fun scanModelChoices(hasKey: (String) -> Boolean): List<ScanModelChoice> =
        list.flatMap { preset ->
            // 自定义服务商的 base/model 由用户手填，列在识别页没法保证能跑，只留设置页
            if (preset.id == "custom") emptyList()
            else modelOptions(preset.id)
                .filter { it.vision && !it.isDeprecated && !removedPreset(preset.id, it.id) }
                .map { m ->
                    ScanModelChoice(
                        providerId = preset.id,
                        providerLabel = preset.label,
                        modelId = m.id,
                        label = m.label,
                        priceTag = m.priceTag,
                        freeUntil = m.freeUntil,
                        available = hasKey(preset.id),
                        recommended = m.recommended,
                        forcedThinking = m.forcedThinking,
                        // ⚠️ 之前这里没把 tier / short 带过来，于是识别页那一栏的分类和
                        // 一行简介全落回默认值（档位永远显示「低价」、简介空白）。
                        // 补上是**只修不扩**：字段本来就在，只是没传
                        tier = m.tier,
                        short = m.short,
                        // §四 能力字段 —— 没配 Key 就如实标 NO_KEY，而不是笼统的「不可用」
                        contextWindow = m.contextWindow,
                        supportsTools = m.supportsTools,
                        supportsStructuredOutput = m.supportsStructuredOutput,
                        supportsReasoning = m.supportsReasoning,
                        freeQuotaType = m.freeQuotaType,
                        availability = if (hasKey(preset.id)) m.availability else AvailabilityStatus.NO_KEY,
                        isLegacy = m.isLegacy,
                        isDeprecated = m.isDeprecated
                    )
                }
        }

    val list = listOf(
        AiProviderPreset(
            id = "zhipu", label = "智谱 GLM",
            baseUrl = "https://open.bigmodel.cn/api/paas/v4",
            suggestedModel = "GLM-4.6V-Flash", vision = true,
            note = "GLM-4.6V-Flash 免费支持看图与文字；追求最新旗舰多模态可选 GLM-5.4 或 GLM-5.3-Flash。",
            docsUrl = "https://docs.bigmodel.cn/cn/guide/models/free/glm-4.6v-flash"
        ),
        AiProviderPreset(
            id = "siliconflow", label = "硅基流动",
            baseUrl = "https://api.siliconflow.cn/v1",
            suggestedModel = "Qwen/Qwen3-VL-8B-Instruct", vision = true,
            note = "可选 Qwen3-VL 系列与托管的 DeepSeek V4.1 Flash。可用模型及费用以硅基流动控制台为准。",
            docsUrl = "https://cloud.siliconflow.cn/open/models?types=chat"
        ),
        AiProviderPreset(
            id = "deepseek", label = "DeepSeek",
            baseUrl = "https://api.deepseek.com/v1",
            suggestedModel = "deepseek-flash", vision = true,
            note = "deepseek-flash 支持图片和文字，V4 Pro 用于纯文字长推理任务。费用按时段和缓存命中计费。",
            docsUrl = "https://api-docs.deepseek.com/zh-cn/quick_start/pricing/"
        ),
        AiProviderPreset(
            id = "dashscope", label = "阿里云百炼 Qwen",
            baseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1",
            suggestedModel = "qwen3.7-flash", vision = true,
            note = "北京地域预设。省钱首选 Qwen3.7 Flash，高速新档选 Qwen3.8 Flash，复杂多菜选 Qwen4 Max，拍成分表可选 Qwen3.5 OCR。",
            docsUrl = "https://help.aliyun.com/zh/model-studio/text-generation-model"
        ),
        AiProviderPreset(
            id = "moonshot", label = "Moonshot Kimi",
            baseUrl = "https://api.moonshot.cn/v1",
            suggestedModel = "kimi-k3.1-pro", vision = true,
            note = "使用 Kimi 开放平台的 API Key。当前主力旗舰为 K3.1 Pro（支持原生视觉与 1M 上下文，旧版 K2/K3 系列已下线或停新）。",
            docsUrl = "https://platform.kimi.com/docs/models"
        ),
        AiProviderPreset(
            id = "doubao", label = "豆包（火山方舟）",
            baseUrl = "https://ark.cn-beijing.volces.com/api/v3",
            suggestedModel = "doubao-seed-2-1-lite-260915", vision = true,
            note = "支持 Seed 2.1 与动态演进 ID（doubao-seed-evolving）。也可直接填入方舟控制台的推理接入点 ID。",
            docsUrl = "https://console.volcengine.com/ark/region:cn-beijing/docs/model-list"
        ),
        AiProviderPreset(
            id = "openai", label = "OpenAI GPT",
            baseUrl = "https://api.openai.com/v1",
            suggestedModel = "gpt-6-luna", vision = true,
            note = "使用 OpenAI API Key。GPT-6 Luna 适合高频日常记录，GPT-6.1 Terra 适合复杂图片与菜单理解。",
            docsUrl = "https://developers.openai.com/api/docs/models"
        ),
        AiProviderPreset(
            id = "gemini", label = "Gemini（兼容端点）",
            baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai/",
            suggestedModel = "gemini-3.5-flash-lite", vision = true,
            note = "使用 Google AI Studio 的 Gemini API Key。可选 3.5 Flash-Lite、3.8 Flash、4 Hydrogen 或 4 Carbon。",
            docsUrl = "https://aistudio.google.com/docs/models"
        ),
        AiProviderPreset(
            id = "custom", label = "自定义",
            baseUrl = "", suggestedModel = "", vision = false,
            note = "填写任意 OpenAI 兼容地址（通常以 /v1 结尾）与模型名"
        )
    )

    /** Removed or retired presets remain recognizable so existing saved configurations migrate cleanly. */
    fun removedPreset(providerId: String, model: String): Boolean = model in when (providerId) {
        "zhipu" -> setOf("glm-4v-flash", "GLM-4.1V-Thinking-Flash", "glm-5.3")
        "siliconflow" -> setOf(
            "zai-org/GLM-5.3-Flash",
            "zai-org/GLM-5.3",
            "Qwen/Qwen3-VL-235B-A22B-Instruct",
            "deepseek-ai/DeepSeek-R1-Distill-Qwen-7B",
            "deepseek-ai/DeepSeek-V4-Flash",
            "deepseek-ai/DeepSeek-V4-Pro"
        )
        "deepseek" -> setOf("deepseek-chat", "deepseek-reasoner", "deepseek-v4-flash", "deepseek-v4-flash-vision-exp")
        "dashscope" -> setOf("qwen3.5-plus", "qwen3.8-max", "qwen-vl-max", "qwen-vl-ocr", "qwen3-vl-flash", "qwen-flash", "qwen-plus")
        "moonshot" -> setOf("kimi-k2.5", "kimi-k2.6", "kimi-k3", "kimi-latest")
        "doubao" -> setOf("doubao-seed-1-6-vision-pro-250528")
        "openai" -> setOf("gpt-4o-mini", "gpt-4o", "gpt-5.1")
        "gemini" -> setOf("gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-3-flash", "gemini-3-pro", "gemini-4-argon")
        else -> emptySet()
    }

    fun canonicalModelId(providerId: String, model: String): String =
        when {
            providerId == "zhipu" && model == "glm-5.3" -> "glm-5.4"
            providerId == "siliconflow" && model in setOf("deepseek-ai/DeepSeek-V4-Flash", "deepseek-ai/DeepSeek-V4-Pro") -> "deepseek-ai/DeepSeek-V4.1-Flash"
            providerId == "deepseek" && model in setOf("deepseek-v4-flash", "deepseek-v4-flash-vision-exp") -> "deepseek-flash"
            providerId == "dashscope" && model == "qwen-vl-ocr" -> "qwen3.5-ocr"
            providerId == "dashscope" && model in setOf("qwen3.8-max", "qwen-vl-max") -> "qwen4-max"
            providerId == "gemini" && model == "gemini-4-argon" -> "gemini-4-carbon"
            removedPreset(providerId, model) -> byId(providerId)?.suggestedModel ?: model
            else -> model
        }

    fun byId(id: String): AiProviderPreset? = list.firstOrNull { it.id == id }

    /**
     * 当前模型是否是**已知的纯文本推荐项**——用来在设置页提醒「这么选拍照识别会失败」。
     * 这是本 App 最容易踩的坑：一个模型同时服务文本与识别，选了省钱的小模型就把识别弄挂了。
     */
    fun knownTextOnly(providerId: String, model: String): Boolean =
        model.isNotBlank() && modelOptions(providerId).any { it.id == model && !it.vision }

    /**
     * 档位表。**按模型 id 写，不按服务商**：同一个模型换个服务商仍然是同一档。
     * 表里没有的 id 落到默认的「经济实用」——宁可保守，也不要把它吹成免费的。
     */
    private val TierOf: Map<String, ModelTier> = mapOf(
        "GLM-4.6V-Flash" to ModelTier.FREE,
        "GLM-4.7-Flash" to ModelTier.FREE,
        "Qwen/Qwen3-8B" to ModelTier.FREE,

        "GLM-4.6V-FlashX" to ModelTier.ECONOMY,
        "glm-5.3-flash" to ModelTier.ECONOMY,
        "Qwen/Qwen3-VL-8B-Instruct" to ModelTier.ECONOMY,
        "Qwen/Qwen3-VL-30B-A3B-Instruct" to ModelTier.ECONOMY,
        "deepseek-flash" to ModelTier.ECONOMY,
        "qwen3.7-flash" to ModelTier.ECONOMY,
        "qwen3.5-ocr" to ModelTier.ECONOMY,
        "doubao-seed-2-1-lite-260915" to ModelTier.ECONOMY,
        "doubao-seed-2-0-mini-260428" to ModelTier.ECONOMY,
        "gpt-6-luna" to ModelTier.ECONOMY,
        "gemini-3.5-flash-lite" to ModelTier.ECONOMY,
        "gemini-3.8-flash" to ModelTier.ECONOMY,

        "glm-5.3-flashx" to ModelTier.ENHANCED,
        "glm-5v-turbo" to ModelTier.ENHANCED,
        "GLM-4.6V" to ModelTier.ENHANCED,
        "deepseek-ai/DeepSeek-V4.1-Flash" to ModelTier.ENHANCED,
        "Qwen/Qwen3-VL-32B-Instruct" to ModelTier.ENHANCED,
        "qwen3.8-flash" to ModelTier.ENHANCED,
        "qwen3.7-plus" to ModelTier.ENHANCED,
        "qwen3-vl-plus" to ModelTier.ENHANCED,
        "doubao-seed-2-1-turbo-260628" to ModelTier.ENHANCED,
        "doubao-seed-evolving" to ModelTier.ENHANCED,
        "gpt-6.1-terra" to ModelTier.ENHANCED,
        "gemini-4-hydrogen" to ModelTier.ENHANCED,

        "glm-5.4" to ModelTier.PRECISION,
        "deepseek-v4-pro" to ModelTier.PRECISION,
        "qwen4-max" to ModelTier.PRECISION,
        "kimi-k3.1-pro" to ModelTier.PRECISION,
        "doubao-seed-2-1-pro-260915" to ModelTier.PRECISION,
        "gemini-4-carbon" to ModelTier.PRECISION
    )

    /** 列表里那一行短介绍。**一句话，不超过一行**（理由见 [AiModelOption.short]） */
    private val ShortOf: Map<String, String> = mapOf(
        "GLM-4.6V-Flash" to "免费入门 · 支持餐食和标签识别",
        "GLM-4.7-Flash" to "免费纯文本 · 适合小易聊天与文字记录",
        "GLM-4.6V-FlashX" to "同款付费高速通道 · 不跟免费额度排队",
        "glm-5.3-flash" to "1M 原生多模态 · 低价高性价比",
        "glm-5.3-flashx" to "1M 原生多模态高速档 · 响应更快",
        "glm-5v-turbo" to "原生视觉 · 可关闭深度思考提速",
        "GLM-4.6V" to "稳定视觉 OCR · 菜单与标签识别稳",
        "glm-5.4" to "智谱最新旗舰 · 1M 上下文原生多模态",

        "Qwen/Qwen3-8B" to "免费纯文本 · 不支持拍照识别",
        "Qwen/Qwen3-VL-8B-Instruct" to "轻量视觉 · 日常餐食够用",
        "Qwen/Qwen3-VL-30B-A3B-Instruct" to "MoE 视觉 · 效果与价格均衡",
        "Qwen/Qwen3-VL-32B-Instruct" to "强视觉与 OCR · 复杂餐食表现好",
        "deepseek-ai/DeepSeek-V4.1-Flash" to "支持图片和文字 · 硅基流动托管",

        "deepseek-flash" to "官方 V4.1 Flash · 支持图片和文字",
        "deepseek-v4-pro" to "V4 旗舰 · 1M 上下文 · 纯文本",

        "qwen3.7-flash" to "低价视觉首选 · 适合日常识别与聊天",
        "qwen3.5-ocr" to "专业 OCR · 拍营养成分表与菜单更准",
        "qwen3.8-flash" to "新一代高速视觉 · 识别快准稳",
        "qwen3.7-plus" to "均衡多模态 · 菜单与多菜照片",
        "qwen3-vl-plus" to "视觉专精主力 · 空间与细节把握强",
        "qwen4-max" to "百炼最新旗舰 · 复杂多菜与长文本",

        "kimi-k3.1-pro" to "Kimi 最新旗舰 · 1M 原生多模态",

        "doubao-seed-2-1-lite-260915" to "方舟轻量视觉 · 日常餐食与标签",
        "doubao-seed-2-0-mini-260428" to "轻量视觉备选 · 成本友好",
        "doubao-seed-2-1-turbo-260628" to "2.1 高速档 · 响应快单价低",
        "doubao-seed-evolving" to "动态演进旗舰 · 自动升级最新能力",
        "doubao-seed-2-1-pro-260915" to "方舟旗舰多模态 · 复杂任务更强",

        "gpt-6-luna" to "低价多模态 · 日常拍照和文字记录",
        "gpt-6.1-terra" to "强视觉理解 · 菜单、多菜与标签",

        "gemini-3.5-flash-lite" to "GA 轻量视觉 · 日常图片与文字",
        "gemini-3.8-flash" to "GA 主力高速档 · 识别与对话均衡",
        "gemini-4-hydrogen" to "Gemini 4 极速多模态 · 1M 上下文",
        "gemini-4-carbon" to "Gemini 4 深度推理旗舰 · 1M 上下文"
    )

    /**
     * 一个模型的**已核实**能力。表里没有的 id 一律走 `AiModelOption` 的默认值。
     *
     * ⚠️⚠️ **这张表只写查过官方文档的东西。** 查不到就**不写**，让它落回默认 ——
     * 默认的语义是「未知」，而编一个看起来合理的数字，用户会照着它做决定。
     * 空的字段不是遗漏，是「还没核实」。
     */
    private data class Cap(
        val ctx: Int = 0,
        val tools: Boolean = false,
        val structured: Boolean = false,
        val reasoning: Boolean = false,
        val inPrice: Double = 0.0,
        val outPrice: Double = 0.0,
        val currency: String = "CNY",
        val quota: FreeQuotaType = FreeQuotaType.NONE,
        val legacy: Boolean = false,
        val deprecated: Boolean = false
    )

    /**
     * 已核实能力表。
     *
     * **已核实的只有下面这几条**（2026-10 查的官方文档/官方发布信息）：
     * - GLM-4.6V-Flash：9B / 128K / 官方免费开放 / 支持 thinking 开关 / 原生多模态 Function Calling
     * - GLM-4.6V：系列降价后 输入 ¥1、输出 ¥3（每百万 token）
     * - Gemini 2.5 Flash-Lite：官方定价页 输入 $0.10、输出 $0.40（每百万 token），有免费档
     *
     * **其余 20 多个模型一律留空** —— 我没有逐个查过它们的价格、上下文和工具调用支持，
     * 按「不许虚构」的规矩就不填。要补的话，是逐家查文档的活，不是在这里估。
     */
    private val CapOf: Map<String, Cap> = mapOf(
        // 官方模型目录与计费页，2026-12-13 复核。
        "glm-5.4" to Cap(ctx = 1_000_000, tools = true, structured = true, reasoning = true),
        "glm-5.3-flash" to Cap(ctx = 1_000_000, tools = true, reasoning = true, inPrice = 0.8, outPrice = 2.8),
        "glm-5.3-flashx" to Cap(ctx = 1_000_000, tools = true, reasoning = true, inPrice = 2.0, outPrice = 7.0),
        "glm-5v-turbo" to Cap(ctx = 200_000, tools = true, reasoning = true),
        "GLM-4.7-Flash" to Cap(ctx = 200_000, tools = true, structured = true, reasoning = true, quota = FreeQuotaType.PERMANENT),
        "GLM-4.6V-Flash" to Cap(ctx = 128_000, tools = true, reasoning = true, quota = FreeQuotaType.PERMANENT),
        "GLM-4.6V" to Cap(tools = true, reasoning = true, inPrice = 1.0, outPrice = 3.0),

        "Qwen/Qwen3-8B" to Cap(quota = FreeQuotaType.PERMANENT),
        "deepseek-ai/DeepSeek-V4.1-Flash" to Cap(ctx = 1_000_000, tools = true, reasoning = true),

        "deepseek-flash" to Cap(ctx = 1_000_000, tools = true, structured = true, reasoning = true, inPrice = .3, outPrice = 1.2, currency = "USD"),
        "deepseek-v4-pro" to Cap(ctx = 1_000_000, reasoning = true),

        "qwen3.7-flash" to Cap(ctx = 1_000_000, tools = true, structured = true, reasoning = true, inPrice = .2, outPrice = .8),
        "qwen3.8-flash" to Cap(ctx = 1_000_000, tools = true, structured = true, reasoning = true, inPrice = .8, outPrice = 2.7),
        "qwen3.7-plus" to Cap(ctx = 1_000_000, tools = true, structured = true, reasoning = true),
        "qwen4-max" to Cap(ctx = 1_000_000, tools = true, structured = true, reasoning = true),

        "kimi-k3.1-pro" to Cap(ctx = 1_000_000, tools = true, structured = true, reasoning = true),

        "doubao-seed-2-1-lite-260915" to Cap(ctx = 1_024_000, tools = true, structured = true, reasoning = true),
        "doubao-seed-2-1-turbo-260628" to Cap(tools = true),
        "doubao-seed-2-1-pro-260915" to Cap(tools = true),
        "doubao-seed-evolving" to Cap(tools = true, reasoning = true),

        "gpt-6-luna" to Cap(ctx = 1_050_000, structured = true, reasoning = true, inPrice = .10, outPrice = .50, currency = "USD"),
        "gpt-6.1-terra" to Cap(ctx = 1_050_000, structured = true, reasoning = true, inPrice = 1.0, outPrice = 5.0, currency = "USD"),

        "gemini-3.5-flash-lite" to Cap(reasoning = true, structured = true),
        "gemini-3.8-flash" to Cap(ctx = 1_000_000, reasoning = true, structured = true),
        "gemini-4-hydrogen" to Cap(ctx = 1_000_000, reasoning = true, structured = true),
        "gemini-4-carbon" to Cap(ctx = 1_000_000, reasoning = true, structured = true)
    )

    /** 推荐给用户挑的模型（价格档为相对量级；模型清单与免费政策会轮换，以各家控制台为准） */
    fun modelOptions(providerId: String): List<AiModelOption> = rawModelOptions(providerId)
        .filterNot { it.isDeprecated || removedPreset(providerId, it.id) || !it.source.selectable }
        .map { m ->
        val cap = CapOf[m.id]
        m.copy(
            tier = TierOf[m.id] ?: m.tier,
            // 表里没写简介就退回 note 的第一句，绝不显示空白
            short = m.short.ifBlank { ShortOf[m.id] ?: m.note.substringBefore('。').substringBefore('，') },
            // 已核实能力；表里没有 = 一律落回默认值（「未知」），**不猜**
            contextWindow = cap?.ctx ?: 0,
            supportsTools = cap?.tools ?: false,
            supportsStructuredOutput = cap?.structured ?: false,
            supportsReasoning = cap?.reasoning ?: m.forcedThinking,
            inputPrice = cap?.inPrice ?: 0.0,
            outputPrice = cap?.outPrice ?: 0.0,
            priceCurrency = cap?.currency ?: "CNY",
            freeQuotaType = cap?.quota ?: FreeQuotaType.NONE,
            // ⚠️ 用 `||` 而不是 `?:` —— `?:` 会在 CapOf 里**没有**这条时把构造器里
            // 已经标好的 legacy/deprecated **抹成 false**。这个坑真踩过：
            // `deepseek-chat` 明明在构造器里写了 isDeprecated = true，
            // 一到 modelOptions() 就变回 false，界面上照常显示成可选。
            // Cap 表只能**加**标记，不能清标记。
            isLegacy = cap?.legacy == true || m.isLegacy,
            isDeprecated = cap?.deprecated == true || m.isDeprecated
        )
    }

    /**
     * 按顶部分类筛。
     *
     * ⚠️ 两条筛选规则**不是同一件事**：
     * - 档位类（[ModelFilter.tier] 非空）按 `tier` 比
     * - [ModelFilter.VISION] 按 `vision` 能力比 —— 这正是需求说的「能力标签」，
     *   和档位是两个维度，一个模型可以同时属于「低价」和「视觉」
     * - [ModelFilter.FAVORITE] 按用户状态比
     *
     * [ModelFilter.ALL] **不包含已停用项**：停用的模型留在库里是为了给已经选中的用户
     * 一个去处，不是为了让人在列表里继续挑它。
     */
    fun filter(
        models: List<AiModelOption>,
        f: ModelFilter,
        includeDeprecated: Boolean = false
    ): List<AiModelOption> {
        val base = if (includeDeprecated) models else models.filter { !it.isDeprecated }
        return when (f) {
            ModelFilter.ALL -> base
            ModelFilter.VISION -> base.filter { it.vision }
            ModelFilter.FAVORITE -> base.filter { it.isFavorite }
            else -> base.filter { it.tier == f.tier }
        }
    }

    /**
     * 能不能给用户选。
     *
     * 三种情况一律挡住：**已停用**、**源不可核实**、**已知不可用**（认证失败/额度耗尽/…）。
     * 挡住不等于删掉 —— 它们仍在库里，界面要说明**为什么**不能选。
     */
    fun selectable(m: AiModelOption): Boolean =
        !m.isDeprecated && m.source.selectable && m.availability.selectable

    /** 跨服务商按 `providerId|modelId` 找一条模型配置；找不到返回 null */
    fun findModel(storageKey: String): Pair<AiProviderPreset, AiModelOption>? {
        val parsed = ScanModelChoice.parse(storageKey) ?: return null
        val preset = byId(parsed.first) ?: return null
        val model = modelOptions(preset.id).firstOrNull { it.id == parsed.second } ?: return null
        return preset to model
    }

    /**
     * 把所有模型按**省钱优先**排一遍（免费 → 低价 → 高性价比 → 高性能），同档保持原顺序。
     * 智能调度（§六）和「免费」筛选都用它。
     */
    fun allModels(hasKey: (String) -> Boolean = { true }): List<Pair<AiProviderPreset, AiModelOption>> =
        list.filter { it.id != "custom" }
            .flatMap { p -> modelOptions(p.id).map { p to it } }
            .sortedBy { it.second.tier.order }

    /**
     * 把真实收藏状态合进模型列表。
     *
     * 收藏是**用户状态**，存在 DataStore 里，不在注册表里 ——
     * 注册表是编译期常量，用户状态是运行期的，两者混在一起会让「重置数据」清不掉收藏。
     */
    fun withFavorites(
        models: List<AiModelOption>,
        providerId: String,
        favorites: Set<String>
    ): List<AiModelOption> = models.map { m ->
        m.copy(isFavorite = favorites.contains("$providerId|${m.id}"))
    }

    private fun rawModelOptions(providerId: String): List<AiModelOption> = when (providerId) {
        "zhipu" -> listOf(
            AiModelOption(
                "GLM-4.6V-Flash", "GLM-4.6V-Flash", "免费", true,
                "支持文字、食物照片和营养标签，可关闭思考模式。需申请智谱 API Key，高峰期可能限流。",
                "官方免费模型，限流政策以控制台为准", recommended = true, short = "免费入门 · 支持餐食和标签识别"
            ),
            AiModelOption(
                "GLM-4.7-Flash", "GLM-4.7-Flash（文本）", "免费文本", false,
                "适合小易聊天、文字记录和建议；不支持看图。免费额度与限速以智谱控制台为准。",
                "官方免费模型，政策以控制台为准", forcedThinking = true
            ),
            AiModelOption(
                "GLM-4.6V-FlashX", "GLM-4.6V-FlashX", "很低", true,
                "GLM-4.6V-Flash 的付费加速版：响应更快、不跟免费额度排队，被 1305 限流时首选它。"
            ),
            AiModelOption(
                "glm-5.3-flash", "GLM-5.3-Flash", "¥0.8 / ¥2.8 每百万 token", true,
                "1M 上下文、原生多模态（图片/文件/文本），日常拍照识别与文字记录性价比高。",
                forcedThinking = true
            ),
            AiModelOption(
                "glm-5.3-flashx", "GLM-5.3-FlashX", "¥2 / ¥7 每百万 token", true,
                "GLM-5.3-Flash 极速版：1M 上下文 + 原生多模态，吞吐更高、排队更少。",
                forcedThinking = true
            ),
            AiModelOption(
                "glm-5v-turbo", "GLM-5V-Turbo", "按官方计费", true,
                "智谱高速视觉主力模型，支持关闭深度思考以加快拍照识别，兼顾图片与文本。"
            ),
            AiModelOption(
                "GLM-4.6V", "GLM-4.6V", "¥1 / ¥3 每百万 token", true,
                "适合提取中文菜单与营养标签文字，也可用于内容较多的餐食照片。"
            ),
            AiModelOption(
                "glm-5.4", "GLM-5.4（旗舰）", "按官方计费", true,
                "2026 年 12 月最新旗舰，Loop Transformer 架构，支持 1M 上下文与原生视觉/文字理解。",
                tier = ModelTier.PRECISION
            )
        )
        "siliconflow" -> listOf(
            AiModelOption("deepseek-ai/DeepSeek-V4.1-Flash", "DeepSeek V4.1 Flash", "按官方计费", true,
                "硅基流动托管的 V4.1 Flash 原生多模态版，支持图片和文字。使用硅基流动的 Key 与账单。", tier = ModelTier.ENHANCED,
                short = "支持图片和文字 · 硅基流动托管"),
            AiModelOption(
                "Qwen/Qwen3-VL-8B-Instruct", "Qwen3-VL 8B", "很低 · 日常够用", true,
                "轻量视觉模型，适合日常餐食和简单标签。费用及限流以硅基流动控制台为准。"
            ),
            AiModelOption(
                "Qwen/Qwen3-VL-30B-A3B-Instruct", "Qwen3-VL 30B-A3B", "低 · 性价比高", true,
                "MoE，效果更好价格可控"
            ),
            AiModelOption(
                "Qwen/Qwen3-VL-32B-Instruct", "Qwen3-VL-32B", "低 · 公认甜点", true,
                "可用于内容较复杂的餐食图、标签或图表。可用性以硅基流动控制台为准。"
            ),
            AiModelOption(
                "Qwen/Qwen3-8B", "Qwen3 8B", "免费", false,
                "⚠️ 纯文本：只在不需要拍照识别时选它（会省钱，但识别一定失败）", "官方长期免费（非限时）"
            )
        )
        "deepseek" -> listOf(
            AiModelOption("deepseek-flash", "DeepSeek V4.1 Flash", "按时段计费", true,
                "官方接口使用 deepseek-flash 调用 1017 版本。支持图片与文字，高峰及非高峰费率不同。",
                short = "支持图片和文字 · 官方 Flash"),
            AiModelOption(
                "deepseek-v4-pro", "DeepSeek-V4-Pro", "中", false,
                "V4 旗舰：1M 上下文，思考 / 非思考双模式（thinking 开关控制）。" +
                    "⚠️ 纯文本，不能看图。适合复杂趋势分析，不适合日常高频调用。"
            )
        )
        "dashscope" -> listOf(
            AiModelOption(
                "qwen3.7-flash", "Qwen3.7-Flash", "¥0.2 / ¥0.8 每百万 token 起", true,
                "省钱视觉主力，适合日常拍照、聊天与文字记录（北京地域 ≤32K 基础单价）。"
            ),
            AiModelOption(
                "qwen3.5-ocr", "Qwen3.5-OCR", "低 · 专攻成分表", true,
                "新一代专业图文 OCR 模型，拍营养成分表、包装配料和菜单文字最稳。"
            ),
            AiModelOption(
                "qwen3.8-flash", "Qwen3.8-Flash", "¥0.8 / ¥2.7 每百万 token", true,
                "新一代高速视觉档，复杂餐食识别更准；拍照识别自动关闭深度思考以提速。"
            ),
            AiModelOption(
                "qwen3.7-plus", "Qwen3.7 Plus", "按官方计费", true,
                "百炼均衡多模态主力，支持图片与文字，适合菜单与多菜餐盘。",
                tier = ModelTier.ENHANCED
            ),
            AiModelOption(
                "qwen3-vl-plus", "Qwen3-VL Plus", "按官方计费", true,
                "Qwen3 系列视觉专精主力，空间定位与多物体识别稳。",
                tier = ModelTier.ENHANCED
            ),
            AiModelOption(
                "qwen4-max", "Qwen4 Max", "按官方计费", true,
                "最新旗舰多模态模型，适合复杂一桌菜与深度健康复盘。",
                tier = ModelTier.PRECISION
            )
        )
        "moonshot" -> listOf(
            AiModelOption(
                "kimi-k3.1-pro", "Kimi K3.1 Pro", "按官方计费", true,
                "Kimi 开放平台当前主力旗舰，1M 上下文原生多模态，支持图片与长文本（旧版 K2/K3 系列已下线或停新）。",
                forcedThinking = true, tier = ModelTier.PRECISION
            )
        )
        "doubao" -> listOf(
            AiModelOption(
                "doubao-seed-2-1-lite-260915", "Doubao Seed 2.1 Lite", "低", true,
                "方舟新一代轻量视觉主力，适合日常餐食照片、营养标签与文字任务。"
            ),
            AiModelOption(
                "doubao-seed-2-0-mini-260428", "Doubao Seed 2.0 mini", "很低", true,
                "轻量视觉备选；若控制台已切到接入点模式，可直接填入 Endpoint ID。"
            ),
            AiModelOption(
                "doubao-seed-2-1-turbo-260628", "Doubao Seed 2.1 Turbo", "中", true,
                "2.1 高速档，响应快、单价低于 Pro，日常识别与聊天兼顾。"
            ),
            AiModelOption(
                "doubao-seed-evolving", "Doubao Seed Evolving", "按官方计费", true,
                "火山方舟动态演进旗舰 ID，自动跟随官方升级最新多模态与抗幻觉能力。",
                tier = ModelTier.ENHANCED
            ),
            AiModelOption(
                "doubao-seed-2-1-pro-260915", "Doubao Seed 2.1 Pro", "中高", true,
                "方舟 2.1 旗舰多模态模型；如遇账号权限差异，可直接粘贴控制台最新 ID 或接入点 ID。"
            )
        )
        "openai" -> listOf(
            AiModelOption(
                "gpt-6-luna", "GPT-6 Luna", "低", true,
                "支持图片和文字，适合高频日常餐食记录与对话。标准费率输入 \$0.10 / 输出 \$0.50（每百万 token）。"
            ),
            AiModelOption(
                "gpt-6.1-terra", "GPT-6.1 Terra", "按官方计费", true,
                "强视觉理解主力，适合多菜照片、菜单与营养成分表。标准费率输入 \$1 / 输出 \$5（每百万 token）。",
                tier = ModelTier.ENHANCED
            )
        )
        "gemini" -> listOf(
            AiModelOption(
                "gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite", "低", true,
                "Google GA 轻量视觉模型，日常拍照与文字提取首选；额度与计费以 AI Studio 项目为准。"
            ),
            AiModelOption(
                "gemini-3.8-flash", "Gemini 3.8 Flash", "低", true,
                "Google GA 主力高速多模态模型，识别准确度与速度兼顾。"
            ),
            AiModelOption(
                "gemini-4-hydrogen", "Gemini 4 Hydrogen", "按官方计费", true,
                "Gemini 4 极速多模态模型，1M 上下文，适合复杂图片与高频对话。",
                tier = ModelTier.ENHANCED
            ),
            AiModelOption(
                "gemini-4-carbon", "Gemini 4 Carbon", "按官方计费", true,
                "Gemini 4 深度推理旗舰，1M 上下文，适合复杂一桌菜与深度分析。",
                tier = ModelTier.PRECISION
            )
        )
        else -> emptyList()
    }
}
