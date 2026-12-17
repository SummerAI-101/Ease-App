package com.healthdiary.app.ui.life

import android.graphics.*
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.EaseText as Text
import kotlinx.coroutines.*
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LifePhotoCrop(path: String,store: LifeStore,close: ()->Unit,done: (String)->Unit) {
    val context=LocalContext.current;val scope=rememberCoroutineScope()
    var image by remember(path) { mutableStateOf<Bitmap?>(null) }
    var zoom by remember { mutableFloatStateOf(1f) };var x by remember { mutableFloatStateOf(.5f) };var y by remember { mutableFloatStateOf(.5f) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(path) { image=withContext(Dispatchers.IO) { com.healthdiary.app.ui.collage.decodeFile(store.resolve(path),1600,context) } }
    fun draw(c: android.graphics.Canvas,w: Float,h: Float) { image?.let { b ->
        val scale=maxOf(w/b.width,h/b.height)*zoom;val iw=b.width*scale;val ih=b.height*scale
        c.drawBitmap(b,null,RectF((w-iw)*x,(h-ih)*y,(w-iw)*x+iw,(h-ih)*y+ih),Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    } }
    AppBottomSheet(onDismiss = { if (!busy) close() }, scrollable = true) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Text("裁剪背景",style=MaterialTheme.typography.titleMedium)
            Canvas(Modifier.fillMaxWidth().aspectRatio(1.5f).clipToBounds()) { drawIntoCanvas { draw(it.nativeCanvas,size.width,size.height) } }
            Text("缩放");Slider(zoom,{zoom=it},valueRange=1f..4f)
            Text("左右位置");Slider(x,{x=it})
            Text("上下位置");Slider(y,{y=it})
            TextButton(enabled=image!=null && !busy,onClick={ scope.lifeJob {
                busy=true
                try {
                    val output=withContext(Dispatchers.IO) {
                        val bitmap=Bitmap.createBitmap(1500,1000,Bitmap.Config.ARGB_8888)
                        val file=File.createTempFile("ease-crop-",".png",context.cacheDir)
                        try { draw(android.graphics.Canvas(bitmap),1500f,1000f);file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) };store.importAsset(Uri.fromFile(file)) }
                        finally { bitmap.recycle();file.delete() }
                    };done(output)
                } finally { busy=false }
            } }) { Text(if(busy) "保存中…" else "使用裁剪后的图片") }
        }
    }
}
