package com.healthdiary.app.ui.diet

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 供其他页面跳转到「饮食记录」指定日期的轻量信号：
 * 开销明细点击 → 写入待看日期 → 导航回饮食 Tab → DietScreen 消费并清空。
 * StateFlow 保留最后值，页面重新进入组合时仍能收到。
 */
object DietNavigation {
    val pendingDate = MutableStateFlow<String?>(null)

    /**
     * 饮食页**当前正在看的那一天**（页面离开时清空）。
     *
     * 给「截屏自动生成分享海报」用：用户在饮食页截图，要出的必须是**他此刻看到的这一天**，
     * 不是今天。页面的日期状态本来在 ViewModel 里，外部拿不到，所以在这里发布一份。
     */
    val visibleDate = MutableStateFlow<String?>(null)
    /** Last explicitly selected meal, reused by the independent camera shortcut. */
    val visibleMeal = MutableStateFlow<String?>(null)
    var pendingCamera: Boolean = false
    val recipePickerRequest = MutableStateFlow<Long?>(null)

    // ⚠️ 这里**曾经还有一个 `openAdd`**（「+」在饮食页打开添加食物弹层的信号），
    // 2026-10-01 删掉了：那个弹层的开关现在统一由 `AddButtonState` 驱动——
    // 一个状态既管加号转不转、也管弹层开不开，不再需要单独一条「请求打开」消息。
}
