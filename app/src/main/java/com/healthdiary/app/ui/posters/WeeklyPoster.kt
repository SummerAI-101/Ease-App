package com.healthdiary.app.ui.posters

import android.content.Context
import android.graphics.Bitmap
import com.healthdiary.app.ui.assessment.WeeklyReport

fun renderWeeklyPoster(r:WeeklyReport,windowLabel:String,personaTag:String?,personaNote:String?,
    adviceLines:List<String>,adviceIsAi:Boolean,context:Context):Bitmap =
    renderJournalReport(r.artwork("${windowLabel}生活报告",personaTag,personaNote,adviceLines,adviceIsAi),EnergyFood.RICE,context)
