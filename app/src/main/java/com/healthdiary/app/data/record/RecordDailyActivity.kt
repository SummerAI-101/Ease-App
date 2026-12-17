package com.healthdiary.app.data.record

/** 全天步数与活动消耗属于同一条日常记录，不要求一次运动的时长。 */
object RecordDailyActivity {
    fun normalize(question: String, drafts: List<RecordDraft>): List<RecordDraft> {
        val count = Regex("(\\d+)\\s*步").find(question)?.groupValues?.get(1)?.toIntOrNull() ?: return drafts
        if (Regex("\\d+\\s*(?:分钟|小时)|[半一二两三四五六七八九十]+(?:小时|分钟)").containsMatchIn(question)) return drafts
        val walking = drafts.filter { it.kind == RecordKind.EXERCISE && it.minutes <= 0f &&
            Regex("走|步行|日常|全天|活动|消耗").containsMatchIn(it.exerciseName) }
        val existing = drafts.firstOrNull { it.kind == RecordKind.STEPS }
        val source = existing ?: walking.firstOrNull()
        val daily = (source ?: RecordDraft(RecordKind.STEPS, id = "daily-steps")).copy(
            kind = RecordKind.STEPS, steps = count, minutes = 0f, selected = true
        ).withWarnings()
        // 消耗稍后由 RecordCalories 从用户原话绑定，不能再留下要求分钟的重复卡。
        return drafts.filterNot { it.kind == RecordKind.STEPS || it in walking } + daily
    }
}
