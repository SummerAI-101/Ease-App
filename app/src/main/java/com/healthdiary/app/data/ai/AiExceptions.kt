package com.healthdiary.app.data.ai

/**
 * HTTP 非 2xx：带上状态码与服务端原文。
 *
 * 存在的理由：以前所有失败都变成一个裸 `IOException("HTTP 401: ...")`，
 * 界面只能笼统显示「服务暂时不可用，请稍后再试」——而**401 永远不会「稍后再试」成功**，
 * 用户被引导去做一件无效的事。带上状态码，界面才能按原因给正确的动作。
 */
class AiHttpException(
    val code: Int,
    val body: String
) : Exception("HTTP $code: ${body.take(200)}")

/**
 * HTTP 200，但 `choices[0].message.content` 是空的。
 * 常见于：服务商静默丢弃了图片（模型其实不支持视觉）、触发内容审核、或返回结构不兼容。
 */
class AiEmptyContentException : Exception("服务商返回了空内容")
