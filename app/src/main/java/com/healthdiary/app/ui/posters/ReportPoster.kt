package com.healthdiary.app.ui.posters

import android.content.Context
import android.graphics.Bitmap
import com.healthdiary.app.ui.profile.ReportData

fun renderReportPoster(r:ReportData,rangeTitle:String,context:Context):Bitmap =
    renderJournalReport(r.artwork(rangeTitle),EnergyFood.RICE,context)
