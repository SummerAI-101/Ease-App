package com.healthdiary.app.ui.notes

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.EaseText

@Composable
internal fun NoteTemplatePicker(ids: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(9.dp)
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ids.chunked(3).forEachIndexed { rowIndex, row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEachIndexed { col, id ->
                    val active = id == selected
                    Column(Modifier.weight(1f).clip(shape).selectable(active, role = Role.RadioButton) {
                        onSelect(rowIndex * 3 + col)
                    }.padding(3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.fillMaxWidth().aspectRatio(1.4f).clip(shape).drawBehind {
                            drawRect(stationeryTone(id).fill)
                            NoteAiPaper.draw(context, drawContext.canvas.nativeCanvas, id, size.width, size.height)
                        }.border(if (active) 2.dp else 1.dp, if (active) colors.primary else colors.outlineVariant, shape))
                        EaseText(noteStyleName(id), Modifier.padding(top = 4.dp), maxLines = 1,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) colors.primary else colors.onSurfaceVariant)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
