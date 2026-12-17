package com.healthdiary.app.data.foodscan

import android.util.Log

/**
 * 识别链路的**分阶段真实耗时**打点。
 *
 * ## 为什么必须先把这件事做了
 *
 * 「识别很慢」这四个字没法优化 —— 慢在图片处理、网络、JSON 解析、营养查询
 * 还是页面渲染，是**四种完全不同的修法**（换压缩参数 / 换模型 / 改解析 / 加缓存）。
 * 在拿到分阶段数字之前，任何「提速」都只是把某个常量调小然后宣称变快了。
 *
 * 所以这一条是后面所有性能工作的前提：先有可复现的数字，才谈得上前后对比。
 *
 * ## 怎么用
 *
 * 跑一次识别，然后
 * ```
 * adb logcat -s EasePerf
 * ```
 * 每一轮识别会打两行：AI 阶段的内部拆分、整条链路的汇总。
 * 对比优化前后时**必须用同一张照片、同一个模型**，否则数字没有可比性。
 *
 * ⚠️ 只打毫秒和阶段名。**不打任何识别内容**（菜名、克数、模型返回都是用户数据）。
 */
internal object ScanTiming {

    private const val TAG = "EasePerf"

    /** AI 请求与解析的拆分（由 [AiFoodScanner] 打） */
    fun aiPhases(aiMs: Long, parseMs: Long, rawLen: Int) {
        Log.i(TAG, "[scan] AI请求=${aiMs}ms 解析=${parseMs}ms 原始长度=$rawLen")
    }

    /** 整条链路（由 ScanFoodViewModel 打） */
    fun pipeline(
        model: String,
        imageMs: Long,
        aiMs: Long,
        nutritionMs: Long,
        totalMs: Long,
        itemCount: Int
    ) {
        Log.i(
            TAG,
            "[scan] 模型=$model 图片处理=${imageMs}ms AI=${aiMs}ms " +
                "营养查询=${nutritionMs}ms 总计=${totalMs}ms 条数=$itemCount"
        )
    }
}
