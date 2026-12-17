package com.healthdiary.app.ui.life

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.util.SizeF
import android.widget.RemoteViews
import kotlin.math.sqrt

internal fun widgetBounds(context: Context, id: Int): Pair<Int, Int> {
    if (id <= 0) return 240 to 170
    val options = AppWidgetManager.getInstance(context).getAppWidgetOptions(id)
    val landscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val width = options.getInt(if (landscape) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
    val height = options.getInt(if (landscape) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
    return (if (width > 0) width else 240) to (if (height > 0) height else 170)
}

/** Preserve the exact host aspect ratio while bounding bitmap memory. */
internal fun widgetPixels(width: Int, height: Int, density: Float = 2f, pixelBudget: Int = 1048576): Pair<Int, Int> {
    val w = width.coerceAtLeast(1).toFloat(); val h = height.coerceAtLeast(1).toFloat()
    // Render at device density rather than stretching a fixed 600px face across a launcher.
    val scale = minOf(density.coerceIn(.5f, 4f), 1536f / w, 1536f / h, sqrt(pixelBudget.coerceIn(1, 1048576).toFloat() / (w * h)))
    return (w * scale).toInt().coerceAtLeast(1) to (h * scale).toInt().coerceAtLeast(1)
}

/** Android 12+ launchers supply their actual supported sizes, including orientation changes. */
internal fun responsiveWidgetViews(context: Context, id: Int, preview: Pair<Int, Int>, render: (Pair<Int, Int>, Int) -> RemoteViews): RemoteViews {
    if (id <= 0) return render(preview, 1048576)
    val options = AppWidgetManager.getInstance(context).getAppWidgetOptions(id)
    if (Build.VERSION.SDK_INT >= 31) {
        @Suppress("DEPRECATION")
        val sizes = options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            .orEmpty().filter { it.width.isFinite() && it.height.isFinite() && it.width >= 1f && it.height >= 1f }
            .distinct().take(16)
        if (sizes.isNotEmpty()) {
            val display = context.resources.displayMetrics
            // RemoteViews counts all alternatives against one bitmap memory budget.
            val totalPixels = (display.widthPixels.toLong() * display.heightPixels * 1.2).toLong().coerceIn(262144L, 2097152L)
            val budget = (totalPixels / sizes.size).toInt().coerceAtLeast(1)
            return RemoteViews(sizes.associateWith { render(it.width.toInt() to it.height.toInt(), budget) })
        }
    }
    return render(widgetBounds(context, id), 1048576)
}

internal fun widgetSizeKey(context: Context, id: Int): String {
    val options = AppWidgetManager.getInstance(context).getAppWidgetOptions(id)
    @Suppress("DEPRECATION")
    val sizes = if (Build.VERSION.SDK_INT >= 31) options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES).orEmpty().toString() else ""
    return listOf(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,
        AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        .joinToString(",") { options.getInt(it).toString() } + "|$sizes|${context.resources.configuration.orientation}"
}
