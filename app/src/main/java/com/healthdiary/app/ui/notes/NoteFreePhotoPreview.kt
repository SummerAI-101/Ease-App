package com.healthdiary.app.ui.notes

import android.graphics.Bitmap
import android.graphics.Canvas
import android.text.TextPaint
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*

@Composable
// The producer assigns value; the Compose lint detector misses this setter.
@android.annotation.SuppressLint("ProduceStateDoesNotAssignValue")
internal fun NoteFreePhotoPreview(entry: NotePhotoEntry,date: String) {
    val context=LocalContext.current
    val bitmap by produceState<Bitmap?>(null,entry,date) {
        value=withContext(Dispatchers.Default) {
            Bitmap.createBitmap(680,800,Bitmap.Config.ARGB_8888).also {
                NotePhotoCanvas.drawStory(context,Canvas(it),entry,0f,0f,680f,TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG),date,0)
            }
        }
    }
    bitmap?.let { Image(it.asImageBitmap(),"笔记照片与文字",Modifier.fillMaxSize(),contentScale=ContentScale.Fit) }
}
