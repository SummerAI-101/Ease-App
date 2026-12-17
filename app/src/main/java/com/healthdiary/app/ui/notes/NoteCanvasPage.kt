package com.healthdiary.app.ui.notes

import androidx.compose.foundation.Image
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.healthdiary.app.data.entity.NoteEntity
import kotlinx.coroutines.*

@Composable
internal fun NoteCanvasPage(note: NoteEntity,modifier: Modifier=Modifier,page: Int=0) {
    val context=LocalContext.current
    val font=com.healthdiary.app.data.fonts.FontRepository.interfaceFontId
    val bitmap = remember(note,font,page) {
        NoteCanvasPreviewCache.get(context,note,font,page)
    }
    bitmap?.let { Image(it.asImageBitmap(),"笔记完整排版",modifier,contentScale=ContentScale.Fit) }
}

private object NoteCanvasPreviewCache {
    private val images=object: android.util.LruCache<String,android.graphics.Bitmap>(16*1024*1024) {
        override fun sizeOf(key: String,value: android.graphics.Bitmap)=value.allocationByteCount
    }
    @Synchronized fun get(context: android.content.Context,note: NoteEntity,font: String,page: Int): android.graphics.Bitmap {
        val key="${note.hashCode()}|$font|$page"
        return images.get(key) ?: NoteCanvasNative.preview(context,note,page).also { images.put(key,it) }
    }
}
