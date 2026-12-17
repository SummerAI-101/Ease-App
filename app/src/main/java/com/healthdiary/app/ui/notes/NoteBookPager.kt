package com.healthdiary.app.ui.notes

import com.healthdiary.app.data.entity.NoteEntity

/**
 * 翻开本子时的**分页**。
 *
 * ## 为什么把排版简化成「一行一格」
 *
 * 本子的内容页是**有横线的纸**（点状线），所以页面上每一样东西都落在同一条行高上：
 * 笔记的日期行、正文的每一行、两篇之间那道空行，**各占一格**。
 * 这样「一页能放几格」就是个整数，分页只需要数格子——可以在单测里逐条钉死，
 * 不需要真的渲染一遍再量高度。
 *
 * 换行本身（一段长文断成几行）需要量文字宽度，那一步在界面层用 `StaticLayout` 做，
 * 做完全都变成 [BookLine]，再交给这里。
 */
sealed interface BookLine {
    /** 这条内容属于哪篇笔记。分页时用它保证同一篇的格子连在一起 */
    val noteId: Long
    val units: Int get() = 1

    /** 笔记的头一格：日期 + 小号心情图标 */
    data class Head(val note: NoteEntity) : BookLine {
        override val noteId: Long get() = note.id
    }

    /** 正文的一行 */
    data class Body(val note: NoteEntity, val text: String) : BookLine {
        override val noteId: Long get() = note.id
    }

    /** One complete photograph, kept together during pagination. */
    data class Photo(val note: NoteEntity, val paths: List<String>, override val units: Int = 3, val leftLines: List<String> = emptyList(), val rightLines: List<String> = emptyList(), val topLines: List<String> = emptyList(), val bottomLines: List<String> = emptyList(), val printRows: Int = 3, val cells: List<Photo> = emptyList(), val canvasPage: Int=0) : BookLine {
        override val noteId: Long get() = note.id
        constructor(note: NoteEntity,path: String,units: Int=3): this(note,listOf(path),units)
    }

    /** 两篇之间的一道空行。它属于前一篇，只是内容为空 */
    data class Gap(override val noteId: Long) : BookLine
}

object NoteBookPager {
    fun photoColumns(count: Int) = 1

    /** Multiple dates share a leaf. Trim only trailing separators to avoid empty pages. */
    const val PRINT_ASPECT = 4f / 3f
    /** Flow continuously; only the date and first content block, and each captioned print, stay together. */
    fun journalPages(blocks: List<List<BookLine>>, linesPerPage: Int, compact: Boolean=false): List<List<BookLine>> {
        val packed=blocks.map { block ->
            val result=ArrayList<BookLine>();var i=0
            fun pairable(photo: BookLine.Photo) = NoteCanvasDocument.read(photo.note.photosJson)==null && NotePhotos.entries(photo.note.photosJson).none { it.path in photo.paths && it.layout.isNotBlank() } && photo.cells.isEmpty() && photo.paths.size==1 && photo.leftLines.isEmpty() && photo.rightLines.isEmpty() &&
                (photo.topLines+photo.bottomLines).all { it.length<=8 }
            while(i<block.size) {
                val first=block[i];val second=block.getOrNull(i+1)
                if(first is BookLine.Photo && second is BookLine.Photo && pairable(first) && pairable(second)) {
                    result+=first.copy(paths=first.paths+second.paths,units=maxOf(first.units,second.units),cells=listOf(first,second));i+=2
                } else { result+=first;i++ }
            }
            result
        }
        return (if(compact) listOf(packed) else packed.groupBy { block -> (block.firstOrNull() as? BookLine.Head)?.note?.date.orEmpty() }.values).flatMap { dayBlocks ->
        val flow=dayBlocks.flatMap { block ->
            if(block.size>1 && block.first() is BookLine.Head && block[0].units+block[1].units<=linesPerPage)
                listOf(block.take(2))+block.drop(2).map { listOf(it) }
            else block.map { listOf(it) }
        }
        paginate(flow,linesPerPage).map { page ->
            page.dropWhile { it is BookLine.Gap }.dropLastWhile { it is BookLine.Gap }
        }.filter { it.isNotEmpty() }
        }
    }

    /**
     * 一篇笔记被拆页时，落在页尾的**最少格数**。
     *
     * 只剩 1 格的话，页尾会出现一个孤零零的日期行、正文全在下一页——那正是需求
     * 里说的「一篇笔记不拆到两页之间太难看」。所以宁可让页面短一行，把整篇挪走。
     */
    const val MIN_KEEP = 2

    /**
     * 把 [BookLine] 按页切开。
     *
     * 三条规则，按优先级：
     * 1. **放得下就放**（整篇一起）；
     * 2. 放不下、但**单独一页放得下** → 整篇挪到下一页（需求原话：整篇移到下一页）；
     * 3. 比一整页还长 → 只能拆，逐格灌；但页尾至少留 [MIN_KEEP] 格，
     *    否则宁可先换页，避免「日期在这一页、正文在下一页」。
     *
     * 纯函数，边界由 `NoteBookPagerTest` 钉。
     */
    fun paginate(blocks: List<List<BookLine>>, linesPerPage: Int): List<List<BookLine>> {
        require(linesPerPage >= MIN_KEEP) { "一页至少要放得下 $MIN_KEEP 格" }
        val pages = ArrayList<List<BookLine>>()
        var current = ArrayList<BookLine>()
        var used = 0
        fun flush() { if (current.isNotEmpty()) { pages += current; current=ArrayList(); used=0 } }
        for (block in blocks) {
            if (block.isEmpty()) continue
            val units=block.sumOf { it.units }
            val room=linesPerPage-used
            if (units > room && (units <= linesPerPage || room < MIN_KEEP)) flush()
            block.forEach { line ->
                require(line.units in 1..linesPerPage) { "照片高度超过页面" }
                if (used+line.units > linesPerPage) flush()
                current += line; used += line.units
            }
        }
        flush()
        return pages
    }

    /**
     * 把若干篇笔记拼成 [paginate] 要的块。
     *
     * @param wrap 把一个 [NoteEntity] 的正文断成若干行。**传进来而不是在这里实现**，
     *   是因为断行要量字宽（界面层用 `StaticLayout`），而这一层要保持可单测。
     *   单测里传 `{ note, _ -> listOf(note.content) }` 就够了。
     */
    fun blocksOf(notes: List<NoteEntity>, photoRows: Int = 3, singlePhotoRows: Int = photoRows, wrapPhoto: ((String, Float) -> List<String>)? = null, canvasPages: (NoteEntity)->Int = {1}, wrap: (NoteEntity) -> List<String>): List<List<BookLine>> =
        notes.map { n ->
            val lines = ArrayList<BookLine>(4)
            lines += BookLine.Head(n)
            if(NoteCanvasDocument.read(n.photosJson)!=null) {
                repeat(canvasPages(n).coerceAtLeast(1)) { page ->
                    if(page>0) lines+=BookLine.Head(n)
                    lines+=BookLine.Photo(n,NotePhotos.paths(n.photosJson),photoRows,printRows=photoRows,canvasPage=page)
                }
                lines+=BookLine.Gap(n.id)
                return@map lines
            }
            if(n.content.isNotBlank()) wrap(n).forEach { lines += BookLine.Body(n, it) }
            NotePhotos.entries(n.photosJson).forEach { entry ->
                if(entry.layout.isNotBlank()) {
                    lines += BookLine.Photo(n,listOf(entry.path),photoRows,printRows=photoRows)
                    return@forEach
                }
                fun full(text: String) = if(text.isBlank()) emptyList() else wrapPhoto?.invoke(text,.7f) ?: wrap(n.copy(content=text))
                val top=full(entry.top); val bottom=full(entry.bottom)
                val captionRows=if(singlePhotoRows<3) 0 else 1
                fun side(text: String) = if(text.isBlank()) emptyList() else
                    wrapPhoto?.invoke(text,.18f) ?: text.lines().flatMap { it.chunked(6) }
                val left=side(entry.left); val right=side(entry.right)
                // A common bounding square keeps prints small while preserving their original orientation.
                // One top and bottom line stay with the photograph; longer writing continues below it.
                top.dropLast(captionRows).forEach { lines += BookLine.Body(n,it) }
                lines += BookLine.Photo(n,listOf(entry.path),singlePhotoRows+minOf(captionRows,top.size)+minOf(captionRows,bottom.size),
                    left.take(singlePhotoRows),right.take(singlePhotoRows),top.takeLast(captionRows),bottom.take(captionRows),singlePhotoRows)
                (left.drop(singlePhotoRows)+right.drop(singlePhotoRows)+bottom.drop(captionRows)).forEach { lines += BookLine.Body(n,it) }

            }
            lines += BookLine.Gap(n.id)
            lines
        }

    /** 把正文断行，并**去掉尾部多余的空行**（用户习惯在结尾多敲一个换行） */
    fun trimTrailingBlank(lines: List<String>): List<String> {
        var end = lines.size
        while (end > 0 && lines[end - 1].isBlank()) end--
        return if (end == 0) listOf("") else lines.subList(0, end)
    }
}
