package com.healthdiary.app.ui.notes

import android.graphics.RectF
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.components.EaseText as Text

/** Stable IDs and per-design writing areas, shared with the image export. */
internal fun collageWritingArea(id: Int): RectF = when(id) {
    100 -> RectF(.05f, .09f, .95f, .97f)
    101 -> RectF(.07f, .12f, .94f, .96f)
    102 -> RectF(.06f, .17f, .94f, .97f)
    103 -> RectF(.14f, .09f, .96f, .97f)
    104 -> RectF(.07f, .13f, .93f, .94f)
    105 -> RectF(.05f, .09f, .95f, .95f)
    106 -> RectF(.07f, .09f, .94f, .96f)
    107 -> RectF(.07f, .15f, .94f, .96f)
    else -> RectF(.07f, .10f, .94f, .94f)
}

@Composable
internal fun CollageLayout(id: Int, date: String, footer: (@Composable (Modifier) -> Unit)?,
    body: @Composable (Modifier) -> Unit) {
    val area = collageWritingArea(id)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(Modifier.offset(x = maxWidth * area.left, y = maxHeight * area.top)
            .width(maxWidth * area.width()).height(maxHeight * area.height()).padding(5.dp)) {
            Text(date, fontSize = 10.sp, color = notePaper().faint)
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().weight(1f)) { body(Modifier.fillMaxSize()) }
            footer?.let { Spacer(Modifier.height(6.dp)); it(Modifier.fillMaxWidth()) }
        }
    }
}
