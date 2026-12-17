package com.healthdiary.app.data.nutrition.source

/** Nutrition sources. The Chinese CDC entry is an offline snapshot of the named
 * public website, not a developer API or the app's older reference compilation. */
enum class NutritionSourceId(
    val label: String,
    /** 一句话用途，列表里显示 */
    val purpose: String,
    /** 要不要用户填 Key */
    val needsKey: Boolean,
    /** 有没有**可核实的**公开 API */
    val hasPublicApi: Boolean,
    /** 是否默认启用 */
    val defaultEnabled: Boolean
) {
    BOOHEE(
        label = "薄荷科学 · 薄荷健康",
        purpose = "配置 Key 后优先查询 · 达到每日额度后自动使用本地食物库",
        needsKey = true,
        hasPublicApi = true,
        defaultEnabled = false
    ),

    /** 内置食物库（`AssetNutritionDb`，随包发的那份） */
    LOCAL(
        label = "本地食物库",
        purpose = "含中国食物成分表参考数据、菜品配方估算 · 离线可查",
        needsKey = false,
        hasPublicApi = true,
        defaultEnabled = true
    ),

    /**
     * 美国农业部开放数据。数据是 **CC0 公有领域**，可以自由使用。
     * 免费 Key 在 api.data.gov 申请；没申请也能用 `DEMO_KEY` 试（限 30 次/小时）。
     */
    USDA(
        label = "USDA FoodData Central",
        purpose = "美国农业部开放数据 · 英文食物名与品牌食品更全",
        needsKey = true,
        hasPublicApi = true,
        defaultEnabled = false
    ),

    /** Official website snapshot, loaded through AssetNutritionDb; no API key is needed. */
    CN_OFFICIAL(
        label = "中国疾控食物成分表（官网快照）",
        purpose = "官网原始条目快照 · 原始单位和来源可核对 · 离线可用",
        needsKey = false,
        hasPublicApi = false,
        defaultEnabled = false
    ),

    /**
     * 复用**已经配好的** AI 服务。不单独存 Key ——
     * 用户在这一页被要求「再填一次 AI 的 Key」是纯添堵（需求里明确说了不要求重复填写）。
     */
    AI_ESTIMATE(
        label = "AI 智能营养估算",
        purpose = "复用已有的 AI 服务 · 数据库都匹配不上时兜底",
        needsKey = false,
        hasPublicApi = true,
        defaultEnabled = true
    );

    /** 能不能在界面上「启用」它 —— 没有公开 API 的源，开关要置灰并说明 */
    val configurable: Boolean get() = hasPublicApi
}

/**
 * 一个数据源的**可变状态**。
 *
 * @param enabled      用户是否启用。没有公开 API 的源恒为 false
 * @param keyCipher    加密后的 Key（[SecureKeyStore.encrypt] 的产物）。
 *                     **绝不存明文**；空串 = 没配
 * @param lastCheckedAt 上次测试连接的时刻（epoch millis），0 = 从没测过
 * @param lastStatus   上次测试连接的结果
 */
data class NutritionSourceState(
    val enabled: Boolean = false,
    val keyCipher: String = "",
    val lastCheckedAt: Long = 0L,
    val lastStatus: SourceStatus = SourceStatus.UNTESTED
) {
    val hasKey: Boolean get() = keyCipher.isNotBlank()
}

/**
 * 数据源的连接状态。**故意和 AI 那套 [com.healthdiary.app.data.ai.AvailabilityStatus] 分开** ——
 * 那边是「模型能不能用」，这边是「这个数据源通不通」，两者的失败原因对用户的意义不一样。
 */
enum class SourceStatus(val label: String) {
    /** 没测过。**不是「可用」** */
    UNTESTED("未测试"),

    OK("连接正常"),

    /** Key 不对 / 被吊销 */
    BAD_KEY("Key 无效或已失效"),

    /** 429 */
    RATE_LIMITED("请求过于频繁 · 稍后再试"),

    DAILY_LIMIT("今日配额已用完 · 正在使用本地食物库"),

    /** 连不上 */
    NETWORK("网络不通"),

    /** 服务端 5xx */
    SERVER_ERROR("服务端异常"),

    /** 没配 Key 就想启用 */
    NO_KEY("尚未配置 Key"),

    /** 这一项没有公开 API，永远开不了 */
    NO_PUBLIC_API("无公开 API · 暂不可用");

    /** 能不能真的拿它去查数据 */
    val usable: Boolean get() = this == OK
}
