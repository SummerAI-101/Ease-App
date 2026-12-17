package com.healthdiary.app.ui.notes

import com.healthdiary.app.ui.icons.EaseIcons

import android.graphics.Typeface
import android.text.TextPaint
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.NoteEntity
import com.healthdiary.app.ui.components.EaseToast
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.sin

private val LineH = 14.sp
private val BodyIndent = 0.dp
private val PaperFaint = Color(0xFF9A8F76)
private val BodySize = 9.sp

/** Compact turning journal with continuous entries and independent landmark paper. */
@Composable
fun NoteBookReaderScreen(container: AppContainer, navController: NavController, monthKey: String, previewNotes: List<NoteEntity>? = null) {
    val vm: NoteBooksViewModel = viewModel {
        NoteBooksViewModel(container.repository, container.settingsStore)
    }
    val notes by vm.notes.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val stampStyle = 0 // Legacy preference stays stored, decorative stamps are retired.

    val bookNotes = remember(notes, previewNotes, monthKey) {
        NoteBooks.notesOf(monthKey, previewNotes ?: notes)
    }

    val exportedMsg = stringResource(R.string.notebook_exported)
    val exportFailMsg = stringResource(R.string.notebook_export_failed)
    val pageFormat = stringResource(R.string.notebook_page_of)
    val headerNotes = stringResource(R.string.notebook_page_notes)
    val monthLabel = monthShortName(monthKey)

    Box(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Column(Modifier.fillMaxSize()) {
            // ---------- 顶栏（全站统一规范） ----------
            com.healthdiary.app.ui.components.SubTopBar(
                title = stringResource(
                    R.string.notebook_year_month,
                    monthKey.substringBefore('-').toIntOrNull() ?: 0,
                    monthLabel
                ),
                onBack = { navController.popBackStack() }
            ) {
                NotePillButton(
                    label = stringResource(R.string.notebook_export_pdf),
                    onClick = {
                        val texts = NotePdf.Texts(
                            monthLabel = monthLabel,
                            headerLabel = headerNotes,
                            fileName = context.getString(
                                R.string.notebook_pdf_name,
                                context.getString(
                                    R.string.notebook_year_month,
                                    monthKey.substringBefore('-').toIntOrNull() ?: 0,
                                    monthLabel
                                )
                            ),
                            coverCount = context.getString(R.string.notebook_cover_count, bookNotes.size),
                            pageFormat = pageFormat
                        )
                        scope.launch {
                            val ok = NotePdf.exportAndShare(context, monthKey, bookNotes, texts, stampStyle)
                            if (ok) EaseToast.showSuccess(exportedMsg) else EaseToast.showError(exportFailMsg)
                        }
                    },
                    soft = true
                )
            }

            // ---------- 纸张 ----------
            BoxWithConstraints(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                // The closed book and open leaves share the original compact proportions.
                val bookAvailableWidth=maxWidth
                // 双页展开：一页占可用宽度的一半，左右两页并排像一本摊开的书
                val pageW = minOf(260.dp, ((maxWidth-40.dp)/2).coerceAtLeast(100.dp))
                val pageH = pageW / NOTEBOOK_PAGE_ASPECT
                val rowH = with(density) { LineH.toDp() }
                // Only the book header/footer consume space; daily templates stay outside it.
                val linesPerPage = ((pageH - 58.dp) / rowH)
                    .toInt().coerceAtLeast(2)
                val pages = remember(bookNotes, linesPerPage, pageW, density) {
                    val paint = TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = Typeface.DEFAULT
                        textSize = with(density) { BodySize.toPx() }
                    }
                    val widthPx = with(density) { (pageW - 28.dp).roundToPx().coerceAtLeast(1) }
                    val readingNotes=if(NoteBooks.isYear(monthKey)) bookNotes.map { n -> n.copy(photosJson=NotePhotos.encodeEntries(NotePhotos.entries(n.photosJson).map {it.copy(layout="")})) } else bookNotes
                    val blocks = NoteBookPager.blocksOf(readingNotes,
                        photoRows=if(NoteBooks.isYear(monthKey)) 3 else (((pageW-28.dp)/NoteCanvasDocument.ASPECT)/rowH).toInt().coerceIn(1,(linesPerPage-1).coerceAtLeast(1)), singlePhotoRows=if(NoteBooks.isYear(monthKey)) 2 else (linesPerPage-2).coerceIn(1,4),
                        canvasPages={ note -> NoteCanvasDocument.read(note.photosJson)?.let { NoteCanvasNative.pageCount(context,it,NotePhotos.entries(note.photosJson)) } ?: 1 },
                        wrapPhoto={ value,fraction -> value.lines().flatMap { wrapTextLines(it,paint,(widthPx*fraction).toInt().coerceAtLeast(1)) } }) { n ->
                        NoteBookPager.trimTrailingBlank(n.content.split("\n")).flatMap { wrapTextLines(it,paint,widthPx) }
                    }
                    NoteBookPager.journalPages(blocks,linesPerPage,compact=NoteBooks.isYear(monthKey)).ifEmpty { listOf(emptyList()) }
                }

                val contentPages = pages.size
                // 一次翻一张纸 = 两个页码；最后一个单页也要占满一个展开
                val spreads = (contentPages + 1) / 2
                val pagerState = rememberPagerState(pageCount = { spreads + 1 })
                // Warm the current and neighbouring leaves before their faces are swapped.
                // Use the settled spread, not the animated offset, to avoid restarting IO per frame.
                LaunchedEffect(pages, pagerState.settledPage, stampStyle) {
                    val first=(pagerState.settledPage-2).coerceAtLeast(0)
                    val last=(pagerState.settledPage+1).coerceAtMost(pages.lastIndex)
                    withContext(Dispatchers.IO) {
                        for(index in first..last) {
                            pages[index].filterIsInstance<BookLine.Photo>().forEach { row ->
                                (row.paths+row.cells.flatMap { it.paths }).distinct().forEach { path ->
                                    runCatching { NotePhotoCache.load(context,path) }
                                }
                            }
                        }
                    }
                }
                Box(Modifier.fillMaxSize().padding(bottom=52.dp),contentAlignment=Alignment.Center) {
                    // 只当手势驱动，画面交给 BookTurnScene：纸页从右往左折过去，能看到背面
                    HorizontalPager(pagerState,Modifier.fillMaxSize(),pageSpacing=0.dp) { }
                    val position = pagerState.currentPage + pagerState.currentPageOffsetFraction
                    BookTurnScene(
                        monthKey,
                        NoteBookTurn.at(position, spreads),
                        pages,
                        pageW,
                        pageH,
                        headerNotes,
                        monthLabel,
                        pageFormat,
                        stampStyle,
                        Modifier.size(pageW * 2, pageH)
                    )
                }
                Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    androidx.compose.material3.TextButton(enabled = pagerState.currentPage > 0, onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } }) { Text("上一页") }
                    Text(if (pagerState.currentPage == 0) "封面 · 向左翻开" else "${pagerState.currentPage} / $spreads", fontSize = 12.sp)
                    androidx.compose.material3.TextButton(enabled = pagerState.currentPage < spreads, onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } }) { Text("下一页") }
                }
            }
            androidx.compose.material3.TextButton(onClick = {
                val today = com.healthdiary.app.util.DateUtils.today()
                val writingDate = if (NoteBooks.contains(monthKey, today)) today else if (NoteBooks.isYear(monthKey)) "${monthKey.take(4)}-12-31" else "$monthKey-01"
                navController.navigate(com.healthdiary.app.ui.navigation.Routes.noteEdit(com.healthdiary.app.ui.navigation.Routes.NO_NOTE, writingDate))
            }, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).navigationBarsPadding()) { Text("写一篇笔记") }
        }
    }
}

/** Cover, inside cover and content share one spine, including a reversed/cancelled drag. */
@Composable
private fun BookTurnScene(monthKey: String,turn: NoteBookTurn,pages: List<List<BookLine>>,
    pageW: androidx.compose.ui.unit.Dp,pageH: androidx.compose.ui.unit.Dp,
    headerNotes: String,monthLabel: String,pageFormat: String,stampStyle: Int,modifier: Modifier) {
    val spine=pageW+pageW*turn.spineShift
    @Composable fun paper(index: Int) {
        PaperPage(pages.getOrElse(index) { emptyList() },index+1,pages.size,headerNotes,monthLabel,pageFormat,stampStyle,NoteBooks.isYear(monthKey))
    }
    Box(modifier) {
        turn.leftPage?.let { index ->
            Box(Modifier.offset(x=spine-pageW).size(pageW,pageH).shadow(4.dp,RoundedCornerShape(8.dp))) { paper(index) }
        }
        if(!turn.opening || turn.progress>0f) {
            Box(Modifier.offset(x=spine).size(pageW,pageH).shadow(4.dp,RoundedCornerShape(8.dp))) { paper(turn.rightPage) }
        }
        if(turn.turning) {
            Box(Modifier.offset(x=spine).size(pageW,pageH).zIndex(1f).graphicsLayer {
                transformOrigin=androidx.compose.ui.graphics.TransformOrigin(0f,.5f)
                rotationY=turn.rotation
                // Camera distance must exceed the leaf width, otherwise a half turn
                // projects corners through the camera and beyond the book.
                cameraDistance=size.width*12f
                shadowElevation=sin(turn.progress*Math.PI).toFloat()*8.dp.toPx()
            }.drawWithContent {
                drawContent()
                drawRect(Color.Black.copy(alpha=sin(turn.progress*Math.PI).toFloat().coerceAtLeast(0f)*.12f))
            }) {
                if(turn.backVisible) {
                    // Back face is mirrored by the parent rotation; correct its text.
                    Box(Modifier.fillMaxSize().graphicsLayer { scaleX=-1f }) { paper(turn.backPage) }
                } else if(turn.frontPage==null) {
                    NoteBookCover(monthKey,false,Modifier.fillMaxSize())
                } else paper(turn.frontPage)
            }
        }
        if(!turn.opening || turn.progress>.05f) {
            Box(Modifier.offset(x=spine-5.dp).width(10.dp).height(pageH).zIndex(2f)
                .graphicsLayer { alpha=if(turn.opening) (turn.progress*3).coerceAtMost(1f) else 1f }
                .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color.Transparent,Color(0x22000000),Color.Transparent))))
        }
    }
}

/** 一张奶油纸的内容页 */
@Composable
private fun PaperPage(
    lines: List<BookLine>,
    pageIndex: Int,
    totalPages: Int,
    headerNotes: String,
    monthLabel: String,
    pageFormat: String,
    stampStyle: Int, annual: Boolean=false
) {
    val context = LocalContext.current
    val collagePhoto=lines.filterIsInstance<BookLine.Photo>().singleOrNull { NoteCanvasDocument.read(it.note.photosJson)!=null }
    if(!annual && collagePhoto!=null && collagePhoto.note.templateId in ActiveNoteTemplateIds &&
        lines.none { it is BookLine.Body || (it is BookLine.Head && it.note.id!=collagePhoto.note.id) }) {
        NoteTemplateCard(collagePhoto.note.templateId,collagePhoto.note.colorId,collagePhoto.note.date,
            Modifier.fillMaxSize().semantics { contentDescription="本子内页" }) { m ->
            NoteCanvasPage(collagePhoto.note,m,page=collagePhoto.canvasPage)
        }
        return
    }
    if (lines.isEmpty()) {
        Box(
            Modifier
                .fillMaxSize()
                .semantics { contentDescription = "本子内页" }
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFFFFDF9))
        )
        return
    }
    Box(Modifier.fillMaxSize().semantics { contentDescription="本子内页" }.clip(RoundedCornerShape(12.dp)).background(Color(0xFFFCF8EF))
        .drawBehind {
            val note=lines.filterIsInstance<BookLine.Photo>().firstOrNull { NoteCanvasDocument.read(it.note.photosJson)!=null }?.note
            val paperNote=note ?: lines.filterIsInstance<BookLine.Head>().firstOrNull()?.note
            val template=if(annual) 11 else paperNote?.templateId ?: 0
            NoteAiPaper.draw(context,drawContext.canvas.nativeCanvas,template,size.width,size.height)
        }) {
        Column(Modifier.fillMaxSize().padding(horizontal=14.dp,vertical=12.dp)) {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                Text(headerNotes,fontSize=8.sp,color=PaperFaint)
                Text(monthLabel,fontSize=8.sp,color=PaperFaint)
            }
            Spacer(Modifier.height(9.dp))
            Column(Modifier.weight(1f).fillMaxWidth()) {
                var photosRemaining=lines.count { it is BookLine.Photo }
                lines.forEach { line ->
                    PaperLine(line)
                    if(line is BookLine.Photo && --photosRemaining>0) Spacer(Modifier.weight(1f))
                }
            }
            if (pageIndex <= totalPages) Text("$pageIndex / $totalPages",fontSize=8.sp,color=PaperFaint,modifier=Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

/** 一格。**高度严格等于 [LineH]**，这是整套分页的地基 */
@Composable
private fun PaperLine(line: BookLine) {
    Box(Modifier.fillMaxWidth().height(with(LocalDensity.current) { LineH.toDp() } * line.units), contentAlignment = Alignment.CenterStart) {
        when (line) {
            is BookLine.Head -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    noteMonthDay(line.note.date),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium,
                    color = PaperFaint
                )
                Spacer(Modifier.width(6.dp))
                MoodGlyph(
                    mood = NoteMood.byLevel(line.note.moodLevel),
                    size = 11.dp,
                    tint = PaperFaint
                )
            }

            is BookLine.Body -> Text(
                line.text,
                fontSize = BodySize,
                lineHeight = LineH,
                color = Color(0xFF403D37),
                // ⚠️ 不许再折行：这一格的高度是固定的，折了就把整页的格子数顶乱
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.padding(start = BodyIndent)
            )

            is BookLine.Photo -> BookPhotoRow(line)
            is BookLine.Gap -> Unit
        }
    }
}

@Composable
private fun BookPhotoRow(row: BookLine.Photo) {
    if(NoteCanvasDocument.read(row.note.photosJson)!=null) { NoteCanvasPage(row.note,Modifier.fillMaxSize(),page=row.canvasPage);return }
    var selected by remember { mutableStateOf<String?>(null) }
    val allPhotos=remember(row.note.photosJson) { NotePhotos.paths(row.note.photosJson).ifEmpty { row.paths } }
    val rowH=with(LocalDensity.current) { LineH.toDp() }
    @Composable fun cell(photo: BookLine.Photo, modifier: Modifier, paired: Boolean) {
        val index=allPhotos.indexOf(photo.paths.first())
        val right=index%2!=0
        Column(modifier) {
            @Composable fun caption(text: String) {
                Row(Modifier.fillMaxWidth().height(rowH),verticalAlignment=Alignment.CenterVertically) {
                    if(!paired) Spacer(Modifier.weight(if(right) .25f else .05f))
                    Text(text,fontSize=BodySize,lineHeight=LineH,color=Color(0xFF403D37),maxLines=1,
                        textAlign=androidx.compose.ui.text.style.TextAlign.Center,modifier=Modifier.weight(if(paired) 1f else .7f))
                    if(!paired) Spacer(Modifier.weight(if(right) .05f else .25f))
                }
            }
            photo.topLines.forEach { caption(it) }
            Row(Modifier.fillMaxWidth().height(rowH*photo.printRows),verticalAlignment=Alignment.CenterVertically) {
                val leftFraction=if(right) .38f else .18f
                if(!paired) Box(Modifier.weight(leftFraction),contentAlignment=Alignment.CenterStart) {
                    if(photo.leftLines.isNotEmpty()) Text(photo.leftLines.joinToString("\n"),fontSize=BodySize,lineHeight=LineH,color=Color(0xFF403D37))
                }
                Box(Modifier.weight(if(paired) 1f else .44f).fillMaxHeight(),contentAlignment=Alignment.Center) {
                    val path=photo.paths.first()
                    NotePhotoPrint(path,Modifier.fillMaxSize().clickable { selected=path },index,photo.note.date,uniform=true)
                }
                if(!paired) Box(Modifier.weight(if(right) .18f else .38f),contentAlignment=Alignment.CenterEnd) {
                    if(photo.rightLines.isNotEmpty()) Text(photo.rightLines.joinToString("\n"),fontSize=BodySize,lineHeight=LineH,color=Color(0xFF403D37))
                }
            }
            photo.bottomLines.forEach { caption(it) }
        }
    }
    val free=NotePhotos.entries(row.note.photosJson).firstOrNull { it.path==row.paths.first() && it.layout.isNotBlank() }
    if(free!=null) NoteFreePhotoPreview(free,row.note.date)
    else if(row.cells.isEmpty()) cell(row,Modifier.fillMaxSize(),false)
    else Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        row.cells.forEach { cell(it,Modifier.weight(1f),true) }
    }
    selected?.let { path -> NotePhotoViewer(allPhotos,allPhotos.indexOf(path)) { selected=null } }
}
