package com.healthdiary.app.ui.profile

import com.healthdiary.app.data.SettingsStore

/**
 * 场景化模式预设：按用户当前核心目标自动整理「我的」页高频入口与提醒，
 * 把无关杂项收进底部「所有工具」墙，避免一上来面对几十个工具的认知过载。
 * 用户之后随时仍可手动微调或切回「全功能」。
 */
enum class ScenePreset(
    val code: String,
    val title: String,
    val subtitle: String,
    /** 该模式下最核心、应常驻主列表的工具 id（其余可收进「所有工具」墙） */
    val primaryToolIds: List<String>,
    val enablePostMealSugarAuto: Boolean = false
) {
    FAT_LOSS(
        code = "fat_loss",
        title = "减脂塑形",
        subtitle = "聚焦体重、饮水、睡眠、减脂计划、健康报告与小易",
        primaryToolIds = listOf("body", "water", "sleep", "plan", "reports", "chat", "foodbook", "recipes")
    ),
    GLUCOSE(
        code = "glucose",
        title = "控糖与慢病管理",
        subtitle = "突出血糖、血压心率、体检档案 并开启餐后 2h 测糖提醒",
        primaryToolIds = listOf("blood_sugar", "blood_pressure", "medical_exam", "body", "water", "reports", "chat"),
        enablePostMealSugarAuto = true
    ),
    DAILY(
        code = "daily",
        title = "日常轻健康",
        subtitle = "保留体重、饮水、睡眠、生理期、排便、笔记与小易",
        primaryToolIds = listOf("body", "water", "sleep", "period", "stool", "notes", "reports", "chat")
    ),
    ALL(
        code = "all",
        title = "全功能模式",
        subtitle = "恢复默认工具排布 完整展示健康、记账与生活模块",
        primaryToolIds = emptyList()
    );

    companion object {
        fun of(code: String?): ScenePreset =
            entries.firstOrNull { it.code == code } ?: ALL

        /** 计算该预设下应收入「所有工具」折叠墙的工具 id 与全局排序。 */
        fun computeToolConfig(preset: ScenePreset): Pair<List<String>, List<String>> {
            val allGridIds = GridTools.map { it.id }
            if (preset == ALL) {
                return DefaultToolIds to ToolCatalog.map { it.id }
            }
            val primarySet = preset.primaryToolIds.toSet()
            val tucked = allGridIds.filter { it !in primarySet }
            val order = (preset.primaryToolIds + ToolCatalog.map { it.id }).distinct()
            return tucked to order
        }

        suspend fun apply(preset: ScenePreset, settings: SettingsStore) {
            val (tucked, order) = computeToolConfig(preset)
            settings.setScenePreset(preset.code)
            settings.setAllTools(tucked)
            settings.setProfileToolOrder(order)
            if (preset == GLUCOSE) {
                settings.setPostMealSugarAutoPrompt(true)
            }
        }
    }
}
