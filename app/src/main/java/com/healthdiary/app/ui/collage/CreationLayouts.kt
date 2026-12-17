package com.healthdiary.app.ui.collage

/** Reflows a copy of every element, retaining content and image references. Undo restores positions. */
internal fun arrangeCreation(original: List<CollageItem>, width: Float, height: Float, density: Float, style: Int): List<CollageItem> {
    val items = original.map { it.snapshotCopy() }.ifEmpty {
        listOf(CollageItem("starter-title", ItemType.TEXT).apply { text = "今天的小美好"; fontSize = 30f; fontWeight = 600; fontId = "system" },
            CollageItem("starter-body", ItemType.TEXT).apply { text = "把今天的小美好，留给以后的自己。"; fontSize = 16f; fontId = "system" })
    }
    val photos = items.filter { it.type == ItemType.STICKER }
    val texts = items.filter { it.type == ItemType.TEXT }
    val contentTop = -height * .22f
    val available = height * .52f
    val columns = if (style == 0 || photos.size == 1) 1 else 2
    val rows = ((photos.size + columns - 1) / columns).coerceAtLeast(1)
    photos.forEachIndexed { index, item ->
        item.offsetX = if (columns == 1) 0f else if (index % 2 == 0) -width * .23f else width * .23f
        item.offsetY = contentTop + (index / columns + .5f) * available / rows
        item.scale = (minOf(width * (if (columns == 1) .62f else .37f), available / rows * .8f) / (120f * density)).coerceIn(.1f, 8f)
        item.rotation = if (style == 1) if (index % 2 == 0) -4f else 4f else 0f
    }
    texts.forEachIndexed { index, item ->
        item.offsetX = 0f; item.rotation = 0f; item.scale = 1f; item.arcRadius = 0f; item.textShape = 0
        item.offsetY = if (index == 0) -height * .36f else if (photos.isEmpty()) -height * .10f + (index - 1) * 72f * density
            else height * .34f + (index - 1) * 44f * density
        item.fontSize = if (index == 0) if (style == 2) 34f else 28f else 16f
        item.text = item.text.lines().flatMap { it.chunked(if (index == 0) 12 else 22).ifEmpty { listOf("") } }.joinToString("\n")
    }
    return items
}
