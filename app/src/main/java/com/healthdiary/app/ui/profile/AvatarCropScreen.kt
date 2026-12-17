package com.healthdiary.app.ui.profile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.SubTopBar
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.healthdiary.app.ui.components.EaseSecondaryButton
import com.healthdiary.app.ui.components.EasePrimaryButton

internal object AvatarCropNav {
    var uri: String? = null
}

@Composable
internal fun AvatarCropScreen(container: AppContainer, navController: NavController) {
    val uri = remember { AvatarCropNav.uri }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var bmp by remember { mutableStateOf<Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(uri) {
        val u = uri ?: return@LaunchedEffect
        bmp = withContext(Dispatchers.IO) { decodeUriSampled(context, u, 3072) }
        failed = bmp == null
    }

    var scaleF by remember { mutableStateOf(1f) }
    var txF by remember { mutableStateOf(0f) }
    var tyF by remember { mutableStateOf(0f) }
    var boxW by remember { mutableStateOf(0) }
    var boxH by remember { mutableStateOf(0) }

    fun clampTransform() {
        val image = bmp ?: return
        if (boxW <= 0 || boxH <= 0) return
        val cover = max(boxW.toFloat() / image.width, boxH.toFloat() / image.height)
        val drawW = image.width * cover
        val drawH = image.height * cover
        val maxX = max(0f, (drawW * scaleF - boxW) / 2f)
        val maxY = max(0f, (drawH * scaleF - boxH) / 2f)
        txF = txF.coerceIn(-maxX, maxX)
        tyF = tyF.coerceIn(-maxY, maxY)
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        SubTopBar("调整头像", onBack = {
            AvatarCropNav.uri = null
            navController.popBackStack()
        })

        when {
            bmp == null && !failed -> Unit
            failed -> {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text("图片读取失败 · 请返回重选")
                    Spacer(Modifier.height(8.dp))
                    EaseSecondaryButton(onClick = { AvatarCropNav.uri = null; navController.popBackStack() }) { Text("返回") }
                }
            }
            else -> {
                val image = bmp!!
                Text(
                    "拖动调整位置 · 双指缩放",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .aspectRatio(1f)
                        .clip(CircleShape)
                        .background(Color(0xFFE8EAED))
                        .border(
                            1.dp, MaterialTheme.colorScheme.primary,
                            CircleShape
                        )
                        .onSizeChanged { size ->
                            boxW = size.width
                            boxH = size.height
                            clampTransform()
                        }
                        .pointerInput(image) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scaleF = (scaleF * zoom).coerceIn(1f, 4f)
                                txF += pan.x
                                tyF += pan.y
                                clampTransform()
                            }
                        }
                ) {
                    val previewPaint = remember {
                        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
                    }
                    Canvas(Modifier.fillMaxSize()) {
                        if (boxW <= 0 || boxH <= 0) return@Canvas
                        val cover = max(boxW.toFloat() / image.width, boxH.toFloat() / image.height)
                        val matrix = Matrix().apply {
                            setTranslate(boxW / 2f + txF, boxH / 2f + tyF)
                            preScale(cover * scaleF, cover * scaleF)
                            preTranslate(-image.width / 2f, -image.height / 2f)
                        }
                        drawIntoCanvas { c -> c.nativeCanvas.drawBitmap(image, matrix, previewPaint) }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EaseSecondaryButton(onClick = { scaleF = 1f; txF = 0f; tyF = 0f }, modifier = Modifier.weight(1f)) {
                        Text("重置")
                    }
                    EasePrimaryButton(
                        onClick = {
                            val out = cropRegion(image, 1f, boxW, boxH, scaleF, txF, tyF)
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    val saved = out != null && container.avatarStore.saveBitmap(out)
                                    out?.recycle()
                                    saved
                                }
                                if (ok) {
                                    container.settingsStore.setAvatarSet(true)
                                    container.settingsStore.bumpAvatarVersion()
                                    AvatarCropNav.uri = null
                                    navController.popBackStack()
                                } else {
                                    com.healthdiary.app.ui.components.EaseToast.showError("图片保存失败 · 请重试")
                                }
                            }
                        },
                        modifier = Modifier.weight(2f)
                    ) { Text("使用此区域") }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

/** 由「画布裁框 + 当前变换」反推出源图裁剪区域，启用双线性高质量重采样导出高清头像 */
private fun cropRegion(
    image: Bitmap,
    aspect: Float,
    boxW: Int,
    boxH: Int,
    scale: Float,
    tx: Float,
    ty: Float
): Bitmap? {
    if (boxW <= 0 || boxH <= 0) return null
    val cover = max(boxW.toFloat() / image.width, boxH.toFloat() / image.height)
    val outW = 1200
    val outH = (outW / aspect).toInt().coerceAtLeast(1)
    val boxToOutX = outW.toFloat() / boxW
    val boxToOutY = outH.toFloat() / boxH
    val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    val matrix = Matrix().apply {
        setTranslate((boxW / 2f + tx) * boxToOutX, (boxH / 2f + ty) * boxToOutY)
        preScale(cover * scale * boxToOutX, cover * scale * boxToOutY)
        preTranslate(-image.width / 2f, -image.height / 2f)
    }
    c.drawBitmap(image, matrix, paint)
    return out
}

/** 采样解码 uri（内容选择器/相册），自动校正 EXIF 方向并保留高分辨率以保证裁剪清晰度 */
private fun decodeUriSampled(context: Context, uriString: String, maxDim: Int): Bitmap? {
    return try {
        val uri = Uri.parse(uriString)
        val resolver = context.contentResolver
        var sample = 1
        val opened = resolver.openInputStream(uri)?.use { s ->
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(s, null, bounds)
            while (max(bounds.outWidth, bounds.outHeight) / sample > maxDim) sample *= 2
        }
        if (opened == null) return null
        val decoded = resolver.openInputStream(uri)?.use { s ->
            BitmapFactory.decodeStream(s, null, BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            })
        } ?: return null
        val exif = runCatching {
            resolver.openInputStream(uri)?.use { ExifInterface(it) }
        }.getOrNull() ?: return decoded
        if (exif.rotationDegrees == 0 && !exif.isFlipped) return decoded
        val matrix = Matrix().apply {
            if (exif.isFlipped) postScale(-1f, 1f)
            postRotate(exif.rotationDegrees.toFloat())
        }
        Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
            if (it !== decoded) decoded.recycle()
        }
    } catch (_: Exception) {
        null
    }
}
