package com.healthdiary.app.ui.collage

import kotlinx.coroutines.flow.MutableStateFlow

/** One-shot insertion consumed only after the saved canvas has been restored. */
object CollageNavigation {
    val pendingPoster = MutableStateFlow<EditablePoster?>(null)
    data class DietImport(val date: String, val records: List<com.healthdiary.app.data.entity.FoodRecordEntity>)
    val pendingDiet = MutableStateFlow<DietImport?>(null)
    val pendingStickerPath = MutableStateFlow<String?>(null)
}
