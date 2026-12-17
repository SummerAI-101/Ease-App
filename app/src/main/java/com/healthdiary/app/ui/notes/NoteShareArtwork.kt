package com.healthdiary.app.ui.notes

val NoteStyleNames = listOf("素白留笺", "蓝晒方格", "柑橘封面", "时间轴", "航空信纸", "湖畔水色", "点阵手记", "黑白刊页", "春日来信")
val ActiveNoteTemplateIds: List<Int> = (100..108).toList()
private val LegacyNoteStyleNames = listOf("奶油拼贴", "蓝色旅行", "植物标本", "素纸手记", "草莓野餐", "猫咪日常", "夜空来信", "复古书页", "春日花园", "海风来信", "咖啡时光", "年度手帐")
fun noteStyleName(id: Int): String = if (id in ActiveNoteTemplateIds) NoteStyleNames[id - 100]
    else LegacyNoteStyleNames.getOrElse(id) { NoteStyleNames.first() }
