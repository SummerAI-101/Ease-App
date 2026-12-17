package com.healthdiary.app.ui.share

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import com.healthdiary.app.ui.components.ShareText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.data.entity.NoteEntity
import com.healthdiary.app.ui.notes.NotePhoto
import com.healthdiary.app.ui.notes.NotePhotos

private val JournalInk=Color(0xFF494236)
private val JournalFaint=Color(0xFF8E826D)
private val JournalHand=com.healthdiary.app.data.fonts.BundledFonts.milk

/** Monthly sharing has its own stationery, rather than the generic white share card. */
@Composable
internal fun NotesJournalCard(source: ShareCardSource.Notes, style: Int, page: Int, modifier: Modifier=Modifier) {
    val pages=remember(source.notes) { NoteShareLayout.pages(source.notes) }
    val index=page.coerceIn(0,pages.lastIndex)
    val notes=pages[index]
    val accent=when(style) { 1 -> Color(0xFF7B8D74); 2 -> Color(0xFF9E6B53); else -> Color(0xFF9A7750) }
    Column(modifier.fillMaxWidth().heightIn(min=440.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp))
        .drawBehind { noteSharePaper(style) }.padding(horizontal=22.dp,vertical=26.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
        if(style==2) {
            Text("LETTERS TO MYSELF",fontSize=9.sp,letterSpacing=2.sp,color=accent,modifier=Modifier.fillMaxWidth(),textAlign=TextAlign.Center)
            Text("写给这个月的自己",fontFamily=com.healthdiary.app.data.fonts.BundledFonts.milk,fontSize=26.sp,color=JournalInk,modifier=Modifier.fillMaxWidth(),textAlign=TextAlign.Center)
            Text(source.monthStart.take(7).replace('-', '.')+"   /   "+source.notes.size+" 则记忆",fontSize=10.sp,color=JournalFaint,modifier=Modifier.fillMaxWidth(),textAlign=TextAlign.Center)
        } else {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                Text(source.monthStart.drop(5).take(2),fontFamily=FontFamily.Serif,fontSize=52.sp,lineHeight=54.sp,color=accent)
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    Text(if(style==1) "把生活贴进手账" else "把日子写成回忆",fontFamily=com.healthdiary.app.data.fonts.BundledFonts.milk,fontSize=23.sp,color=JournalInk)
                    Text(source.monthStart.take(4)+"  /  MONTHLY JOURNAL",fontSize=8.sp,letterSpacing=1.sp,color=JournalFaint)
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                Text("${source.notes.size} 则笔记 · ${source.notes.map { it.date }.distinct().size} 天有记录",fontSize=10.sp,color=JournalFaint)
                Text("生活的碎片 都值得收藏",fontSize=9.sp,color=accent)
            }
        }
        Canvas(Modifier.fillMaxWidth().height(1.dp)) { drawLine(accent.copy(alpha=.35f),Offset.Zero,Offset(size.width,0f),1.dp.toPx()) }
        if(notes.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(190.dp),contentAlignment=Alignment.Center) {
                Text("留一页空白，\n等生活慢慢写满。",fontFamily=JournalHand,fontSize=20.sp,lineHeight=32.sp,color=JournalFaint,textAlign=TextAlign.Center)
            }
        }
        Column(Modifier.fillMaxWidth().then(if(style==0) Modifier.drawBehind {
            drawLine(accent.copy(alpha=.18f),Offset(44.dp.toPx(),0f),Offset(44.dp.toPx(),size.height),.7.dp.toPx())
        } else Modifier),verticalArrangement=Arrangement.spacedBy(if(style==1) 24.dp else 18.dp)) {
            notes.forEachIndexed { entryIndex,note ->
                if(style==2) {
                    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text(note.date.drop(5).replace('-', '.')+"  /  生活片段",fontSize=10.sp,letterSpacing=1.sp,color=accent)
                        JournalEntry(note,style,entryIndex)
                    }
                } else Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                    Column(Modifier.width(40.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                        Text(note.date.takeLast(2),fontSize=23.sp,color=accent,titleRole=false)
                        Text(note.date.drop(5).take(2)+" 月",fontSize=8.sp,color=JournalFaint)
                    }
                    Column(Modifier.weight(1f)) { JournalEntry(note,style,entryIndex) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            Text("EASE  /  日子慢慢 记忆长长",fontSize=8.sp,letterSpacing=.5.sp,color=accent)
            Text("${index+1} / ${pages.size}",fontSize=9.sp,fontFamily=FontFamily.Serif,color=JournalFaint)
        }
    }
}

@Composable
private fun JournalEntry(note: NoteEntity, style: Int, index: Int) {
    if(com.healthdiary.app.ui.notes.NoteCanvasDocument.read(note.photosJson)!=null) {
        com.healthdiary.app.ui.notes.NoteCanvasPage(note,Modifier.fillMaxWidth().aspectRatio(com.healthdiary.app.ui.notes.NoteCanvasDocument.ASPECT));return
    }
    val photos=remember(note.photosJson) { NotePhotos.paths(note.photosJson) }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        if(style==1 && photos.isNotEmpty()) JournalPhoto(photos,index,true)
        if(note.content.isNotBlank()) com.healthdiary.app.ui.components.EaseText(
            NoteShareLayout.excerpt(note.content),fontSize=12.sp,lineHeight=21.sp,color=JournalInk)
        if(style!=1 && photos.isNotEmpty()) JournalPhoto(photos,index,false)
    }
}

@Composable
private fun JournalPhoto(photos: List<String>, index: Int, collage: Boolean) {
    Box(Modifier.fillMaxWidth().padding(horizontal=if(collage) 6.dp else 0.dp,vertical=4.dp)
        .graphicsLayer { rotationZ=if(collage) if(index%2==0) -2f else 2f else 0f }) {
        NotePhoto(photos.first(),Modifier.fillMaxWidth().height(if(collage) 170.dp else 138.dp),background=Color.Transparent)
        Canvas(Modifier.align(Alignment.TopCenter).offset(y=(-6).dp).size(48.dp,12.dp)) {
            drawRect(Color(0x99C5CBAE))
        }
        if(photos.size>1) Text("+${photos.size-1} 张照片",fontSize=9.sp,color=JournalFaint,modifier=Modifier.align(Alignment.BottomEnd).padding(5.dp))
    }
}

private fun DrawScope.noteSharePaper(style: Int) {
    drawRect(when(style) { 1 -> Color(0xFFF0F1E7); 2 -> Color(0xFFFFF8EB); else -> Color(0xFFF5EDDB) })
    val line=Color(0x149B8F73)
    if(style==0) {
        val step=12.dp.toPx()
        var x=0f; while(x<size.width) { drawLine(line,Offset(x,0f),Offset(x,size.height),.5.dp.toPx()); x+=step }
        var y=0f; while(y<size.height) { drawLine(line,Offset(0f,y),Offset(size.width,y),.5.dp.toPx()); y+=step }
        drawRect(Color(0x88ACB79C),Offset(size.width*.64f,0f),Size(size.width*.22f,9.dp.toPx()))
    } else if(style==2) {
        var y=172.dp.toPx(); while(y<size.height-45.dp.toPx()) { drawLine(line,Offset(20.dp.toPx(),y),Offset(size.width-20.dp.toPx(),y),.5.dp.toPx()); y+=21.dp.toPx() }
        drawLine(Color(0x33B27F68),Offset(14.dp.toPx(),0f),Offset(14.dp.toPx(),size.height),.6.dp.toPx())
    } else {
        repeat(220) { i ->
            val x=((i*137)%997)/997f*size.width; val y=((i*251)%991)/991f*size.height
            drawCircle(Color(0x0C66745A),.55.dp.toPx(),Offset(x,y))
        }
        val corner=Path().apply { moveTo(size.width-27.dp.toPx(),0f); lineTo(size.width-27.dp.toPx(),27.dp.toPx()); lineTo(size.width,27.dp.toPx()); close() }
        drawPath(corner,Color(0xFFDDE0CD))
    }
}
