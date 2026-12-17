package com.healthdiary.app.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.healthdiary.app.ui.components.EaseText as Text

// IDs remain unchanged so existing notes keep their selection and content.
const val T_SLIP = 0
const val T_CALENDAR = 1
const val T_RULED = 2
const val T_POSTMARK = 3
const val T_STICKY = 4
const val T_RECEIPT = 5
const val T_QUOTE = 6
const val T_GRID = 7
const val NOTE_TEMPLATE_COUNT = 9
fun normalizeTemplateId(id: Int) = if (id in 0..11 || id in ActiveNoteTemplateIds) id else 0
fun templateUsesPaperColor(templateId: Int) = false

data class NotePaper(val fill: Color, val ink: Color, val faint: Color, val strong: Color,
    val rule: Color, val bodySize: TextUnit, val bodyLineHeight: TextUnit, val bodyAlign: TextAlign)

private fun paperFor(id: Int): NotePaper {
    val tone = stationeryTone(id)
    return NotePaper(tone.fill, Color(0xFF403D37), tone.faint, Color(0xFF776453), tone.rule,
        if(id == T_QUOTE) 20.sp else 15.sp, if(id == T_QUOTE) 32.sp else 27.sp,
        if(id == T_QUOTE) TextAlign.Center else TextAlign.Start)
}
val LocalNotePaper = staticCompositionLocalOf { paperFor(0) }
@Composable fun notePaper() = LocalNotePaper.current
@Composable fun NotePaper.bodyTextStyle() = TextStyle(color=ink, fontSize=bodySize,
    lineHeight=bodyLineHeight, textAlign=bodyAlign)
data class NoteCardMeta(val text: String, val mood: NoteMood?)

/** Full-page, borderless ink impression. It belongs to the paper, beneath the writing. */
@Composable
fun NoteTemplateCard(templateId: Int, colorId: Int, date: String, modifier: Modifier = Modifier,
    meta: NoteCardMeta? = null, footer: (@Composable (Modifier) -> Unit)? = null,
    body: @Composable (Modifier) -> Unit) {
    if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current) {
        com.healthdiary.app.ui.theme.WallpaperOverlay { NoteTemplateCard(templateId,colorId,date,modifier,meta,footer,body) }
        return
    }
    val id = normalizeTemplateId(templateId)
    val p = paperFor(id)
    val context = LocalContext.current
    Box(modifier.clip(RoundedCornerShape(3.dp)).background(p.fill).drawBehind {
        NoteAiPaper.draw(context,drawContext.canvas.nativeCanvas,id,size.width,size.height)
    }) {
        CompositionLocalProvider(LocalNotePaper provides p) {
            if (id in ActiveNoteTemplateIds) CollageLayout(id, date, footer, body)
            else DestinationLayout(id, date, footer, body)
        }
    }
}

@Composable private fun Caption(value: String, modifier: Modifier = Modifier) {
    Text(value, modifier, fontSize=9.sp, letterSpacing=1.2.sp, color=notePaper().faint, maxLines=1)
}

@Composable private fun DestinationLayout(id: Int, date: String,
    footer: (@Composable (Modifier) -> Unit)?, body: @Composable (Modifier) -> Unit) {
    val p = notePaper()
    val day = date.takeLast(2)
    Column(Modifier.fillMaxSize().padding(horizontal=22.dp, vertical=20.dp)) {
        Caption("EASE / ${noteStyleName(id)}")
        Caption(date,Modifier.padding(top=8.dp))
        Spacer(Modifier.height(if(id==6) 30.dp else 22.dp))
        Box(Modifier.fillMaxWidth().weight(1f).then(if(id==2 || id==7) Modifier.drawBehind {
            val step = 27.sp.toPx()
            var y = step - 3.dp.toPx()
            while(y<size.height) { drawLine(p.rule.copy(alpha=.35f), Offset(0f,y), Offset(size.width,y), .5.dp.toPx()); y+=step }
        } else Modifier), contentAlignment=if(id==6) Alignment.Center else Alignment.TopStart) {
            body(Modifier.fillMaxSize())
        }
        footer?.let { Spacer(Modifier.height(8.dp)); it(Modifier.fillMaxWidth()) }
    }
}

fun quoteFontSize(text: String): TextUnit = when(text.count { !it.isWhitespace() }) {
    in 0..12 -> 30.sp
    in 13..28 -> 25.sp
    in 29..60 -> 21.sp
    in 61..120 -> 17.sp
    else -> 15.sp
}

@Composable fun NoteBodyPreview(templateId: Int, text: String, modifier: Modifier = Modifier, maxLines: Int = 8) {
    val p = notePaper()
    Text(text, modifier=modifier, style=if(normalizeTemplateId(templateId)==T_QUOTE)
        p.bodyTextStyle().copy(fontSize=quoteFontSize(text)) else p.bodyTextStyle(),
        maxLines=maxLines, overflow=TextOverflow.Ellipsis)
}
