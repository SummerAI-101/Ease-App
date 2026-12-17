package com.healthdiary.app.ui.notes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.R
import com.healthdiary.app.ui.components.EaseText as Text
import java.text.SimpleDateFormat
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

fun monthNumber(monthKey: String): Int = monthKey.substringAfter('-').toIntOrNull()?.coerceIn(1, 12) ?: 1
fun monthEnglishName(monthKey: String): String = if (NoteBooks.isYear(monthKey)) "Yearbook" else Month.of(monthNumber(monthKey)).getDisplayName(TextStyle.FULL, Locale.ENGLISH)
fun monthShortName(monthKey: String): String = if (NoteBooks.isYear(monthKey)) "全年合订本" else try {
    val locale = Locale.getDefault()
    val day = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).parse("$monthKey-01") ?: return monthKey
    SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(locale, "MMM"), locale).format(day)
} catch (_: Exception) { monthNumber(monthKey).toString() }

private val clothColours = listOf(0xFF788A9A, 0xFFAA8991, 0xFF8C9B7C, 0xFF98A17E, 0xFF78978A, 0xFF7D9EA3,
    0xFFC5A56B, 0xFF889C99, 0xFFB18B67, 0xFFB77653, 0xFF96848B, 0xFF7D909D).map { Color(it) }

internal fun notebookClothColour(key: String): Color = if (NoteBooks.isYear(key)) Color(0xFF304D40) else clothColours[monthNumber(key) - 1]
internal fun notebookBotanicalResource(key: String): Int = when (monthNumber(key)) {
    in 3..5 -> R.drawable.notebook_botanical_spring
    in 6..8 -> R.drawable.notebook_botanical_summer
    in 9..11 -> R.drawable.notebook_botanical_autumn
    else -> R.drawable.notebook_botanical_winter
}

const val NOTEBOOK_PAGE_ASPECT = 300f/420f

/** Printed seasonal cloth covers, with live date labels and a gold annual edition. */
@Composable
fun NoteBookCover(monthKey: String, locked: Boolean, modifier: Modifier = Modifier, corner: Dp = 12.dp, showBookmark: Boolean = true) {
    val context=androidx.compose.ui.platform.LocalContext.current
    val shape=RoundedCornerShape(topStart=corner*.3f,bottomStart=corner*.3f,topEnd=corner,bottomEnd=corner)
    Box(modifier.shadow(5.dp,shape).clip(shape).semantics { contentDescription="本子封面" }) {
        Canvas(Modifier.fillMaxSize()) {
            drawContext.canvas.nativeCanvas.let { NotebookCoverArt.draw(context,it,monthKey,size.width,size.height,locked) }
        }
    }
}
