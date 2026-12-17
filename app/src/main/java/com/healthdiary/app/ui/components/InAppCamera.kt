package com.healthdiary.app.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


/** A shared in-app still camera. No system camera activity and no health-record writes. */
@Composable
fun InAppCameraDialog(
    title: String = "拍下这一餐",
    guide: String = "把整份食物放进框里",
    mode: String? = null,
    onDismiss: () -> Unit,
    onPhoto: (Uri) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        val dark = com.healthdiary.app.ui.theme.LocalDarkTheme.current
        EdgeToEdgeDialogWindow(
            lightStatusBars = !dark,
            lightNavigationBars = !dark,
            dimBehind = false,
            clearWindowAnimations = true
        )
        val insets = rememberDialogSystemBarInsets()
        Box(Modifier.fillMaxSize()) {
            InAppCameraScreen(
                title = title,
                guide = guide,
                selectedMode = mode,
                onDismiss = onDismiss,
                onPhoto = onPhoto,
                contentInsets = insets,
                gateRevealOnStream = true
            )
        }
    }
}

@Composable
internal fun InAppCameraScreen(
    title: String,
    guide: String,
    onDismiss: () -> Unit,
    onPhoto: (Uri) -> Unit,
    selectedMode: String? = null,
    onModeChange: ((String) -> Unit)? = null,
    contentInsets: PaddingValues? = null,
    gateRevealOnStream: Boolean = false
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val deliver by rememberUpdatedState(onPhoto)
    val controller = remember(context) {
        CameraWarmup.obtain(context.applicationContext).apply {
            cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            setEnabledUseCases(CameraController.IMAGE_CAPTURE)
            imageCaptureMode = ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
            imageCaptureFlashMode = ImageCapture.FLASH_MODE_OFF
            isTapToFocusEnabled = true
            isPinchToZoomEnabled = true
        }
    }
    val preview = remember { PreviewView(context).apply {
        // 使用 TextureView (COMPATIBLE) 替代 SurfaceView：彻底消除进入拍照页时 SurfaceView 硬件挖洞导致的“先黑一下再打开”现象，
        // 同时完美支持圆角裁剪与首帧流畅淡入；返回时由 CameraPreviewReleases 延后 220ms 释放，避免退场闪烁。
        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        setBackgroundColor(android.graphics.Color.TRANSPARENT)
        clipToOutline = true
        outlineProvider = object : android.view.ViewOutlineProvider() {
            override fun getOutline(view: android.view.View, outline: android.graphics.Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, 34f * context.resources.displayMetrics.density)
            }
        }
        scaleType = PreviewView.ScaleType.FILL_CENTER
    } }
    var permission by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var requested by rememberSaveable { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    var streamSettled by remember { mutableStateOf(false) }
    LaunchedEffect(ready) {
        if (ready) {
            // 等待 2 帧 vsync + 70ms 让硬件 ISP 自动曝光首帧稳定，避免刚出流时的瞬间过曝/黑帧闪一下
            withFrameNanos { }
            withFrameNanos { }
            kotlinx.coroutines.delay(70)
            streamSettled = true
        } else {
            streamSettled = false
        }
    }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var capturing by remember { mutableStateOf(false) }
    var pendingCapture by remember { mutableStateOf(false) }
    var front by remember { mutableStateOf(false) }
    var canSwitch by remember { mutableStateOf(false) }
    var hasFlash by remember { mutableStateOf(false) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var minZoom by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(1f) }
    var flash by rememberSaveable { mutableIntStateOf(ImageCapture.FLASH_MODE_OFF) }
    var pendingPhotoPath by remember { mutableStateOf<String?>(null) }
    val alive = remember { AtomicBoolean(true) }
    var handedOff by remember { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permission = it }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) deliver(uri)
    }
    LaunchedEffect(Unit) {
        if (!permission && !requested) { requested = true; request.launch(Manifest.permission.CAMERA) }
    }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    DisposableEffect(Unit) {
        onDispose {
            alive.set(false)
            // Keep a handed-off capture for the downstream async image reader.
            val activity = generateSequence(context) { (it as? android.content.ContextWrapper)?.baseContext }
                .filterIsInstance<android.app.Activity>().firstOrNull()
            if (!handedOff && activity?.isChangingConfigurations != true) pendingPhotoPath?.let { File(it).delete() }
        }
    }
    DisposableEffect(permission, retry, owner) {
        var active = true
        if (permission) CameraPreviewReleases.prepare(preview) else CameraPreviewReleases.releaseNow(preview)
        ready = false
        val observer = Observer<PreviewView.StreamState> {
            ready = it == PreviewView.StreamState.STREAMING
            if (ready) error = null
        }
        var cameraState: androidx.lifecycle.LiveData<CameraState>? = null
        val cameraObserver = Observer<CameraState> { state ->
            if (state.error != null) { ready = false; error = "相机暂时不可用" }
        }
        if (permission) {
            preview.previewStreamState.observe(owner, observer)
            // 立刻绑定后置镜头与 PreviewView，不等初始化回调多绕一帧；CameraX 已在进程启动时预热
            runCatching {
                controller.cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
                preview.controller = controller
                controller.bindToLifecycle(owner)
            }
            val future = controller.initializationFuture
            future.addListener({
                if (active) runCatching {
                    future.get()
                    val back = controller.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                    val selfie = controller.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                    check(back || selfie)
                    if (!back && selfie) {
                        front = true
                        controller.cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        front = false
                    }
                    canSwitch = back && selfie
                    hasFlash = controller.cameraInfo?.hasFlashUnit() == true
                    cameraState = controller.cameraInfo?.cameraState
                    cameraState?.observe(owner, cameraObserver)
                    error = null
                }.onFailure { error = "相机暂时不可用" }
            }, ContextCompat.getMainExecutor(context))
        }
        onDispose {
            active = false
            preview.previewStreamState.removeObserver(observer)
            cameraState?.removeObserver(cameraObserver)
            // PreviewView.setController(null) already unbinds this controller's use cases.
            // A second controller.unbind() calls unbindAll() and can also interrupt a
            // newly opened camera. Finish returning before releasing the old preview.
            CameraPreviewReleases.afterReturn(preview)
        }
    }
    LaunchedEffect(permission, retry, ready) {
        if (permission && !ready) {
            kotlinx.coroutines.delay(12000)
            if (!ready && error == null) error = "相机启动较慢"
        }
    }
    DisposableEffect(ready, front, owner) {
        val state = controller.cameraInfo?.zoomState
        val observer = Observer<androidx.camera.core.ZoomState> {
            zoomRatio = it.zoomRatio
            minZoom = it.minZoomRatio
            maxZoom = it.maxZoomRatio
        }
        state?.observe(owner, observer)
        onDispose { state?.removeObserver(observer) }
    }
    val motionEnabled = rememberMotionEnabled()
    var closing by remember { mutableStateOf(false) }
    var revealTimedOut by remember { mutableStateOf(false) }
    val revealProgress = remember { Animatable(if (gateRevealOnStream) 0f else 1f) }
    LaunchedEffect(gateRevealOnStream, permission) {
        if (gateRevealOnStream && permission) {
            kotlinx.coroutines.delay(520)
            revealTimedOut = true
        }
    }
    val shouldReveal = !closing && (!gateRevealOnStream || !permission || ready || error != null || revealTimedOut)
    LaunchedEffect(shouldReveal, motionEnabled) {
        if (shouldReveal) {
            // 等 1 帧 vsync 确保首帧实时相机画面已提交到 TextureView，再整体柔和显现，彻底消除“先空色再变画面”
            if (gateRevealOnStream && ready) withFrameNanos { }
            if (motionEnabled && gateRevealOnStream) {
                revealProgress.animateTo(1f, tween(160, easing = FastOutSlowInEasing))
            } else {
                revealProgress.snapTo(1f)
            }
        }
    }
    fun closeSmoothly() {
        if (capturing || closing) return
        if (!gateRevealOnStream || !motionEnabled) {
            onDismiss()
            return
        }
        closing = true
        scope.launch {
            revealProgress.animateTo(0f, tween(110, easing = FastOutSlowInEasing))
            onDismiss()
        }
    }

    BackHandler { closeSmoothly() }
    fun takePhoto() {
        if (capturing || !permission) return
        if (!ready) {
            pendingCapture = true
            return
        }
        pendingCapture = false
        capturing = true
        val capturedAt = System.currentTimeMillis()
        error = null
        val file = runCatching {
            val dir = File(context.cacheDir, "foodscan").apply { mkdirs() }
            File.createTempFile("camera_", ".jpg", dir)
        }.getOrElse { capturing = false; error = "暂时无法保存照片 请重试"; return }
        pendingPhotoPath = file.absolutePath
        runCatching {
            controller.imageCaptureFlashMode = if (hasFlash) flash else ImageCapture.FLASH_MODE_OFF
            controller.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(),
                ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                        if (!alive.get()) { file.delete(); return }
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) { normalizeCameraPhoto(file) }
                                if (!alive.get()) { file.delete(); return@launch }
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                    .buildUpon().appendQueryParameter("easeCapturedAt", capturedAt.toString()).build()
                                handedOff = true
                                deliver(uri)
                            } catch (cancelled: kotlinx.coroutines.CancellationException) { file.delete(); throw cancelled }
                            catch (_: Exception) { file.delete(); error = "照片没有保存成功 请再拍一次" }
                            finally { capturing = false }
                        }
                    }
                    override fun onError(exception: ImageCaptureException) {
                        file.delete()
                        if (alive.get()) { capturing = false; error = "这次没拍成功 请再试一次" }
                    }
                })
        }.onFailure { file.delete(); capturing = false; error = "拍照暂时不可用 请重试" }
    }
    LaunchedEffect(ready, pendingCapture) {
        if (ready && pendingCapture && !capturing && permission) {
            takePhoto()
        }
    }
    val mode = selectedMode ?: when {
        title.contains("成分") || guide.contains("数据") -> "营养表"
        title.contains("贴纸") -> "贴纸"
        else -> "食物"
    }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                if (gateRevealOnStream) {
                    val p = revealProgress.value.coerceIn(0f, 1f)
                    // 0.002f 人眼不可见（< 1/255），但能保证各厂商 ROM 的 HWUI 照常完成 TextureView 挂载与首帧出流
                    alpha = if (closing) p else p.coerceAtLeast(0.002f)
                    val s = 0.985f + 0.015f * p
                    scaleX = s
                    scaleY = s
                }
            }
    ) {
        CameraCaptureLayout(
            state = CameraCaptureState(mode, permission, streamSettled, capturing, error, flash, hasFlash,
                canSwitch, zoomRatio, minZoom, maxZoom),
            onClose = ::closeSmoothly,
            onFlash = {
                flash = when (flash) {
                    ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_AUTO
                    ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
                    else -> ImageCapture.FLASH_MODE_OFF
                }
            },
            onGallery = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onFlip = {
                runCatching {
                    val next = !front
                    controller.cameraSelector = if (next) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                    front = next
                    hasFlash = controller.cameraInfo?.hasFlashUnit() == true
                }.onFailure { error = "暂时无法切换摄像头" }
            },
            onZoom = { controller.setZoomRatio(it) },
            onCapture = ::takePhoto,
            onModeChange = onModeChange,
            contentInsets = contentInsets,
            onRetry = {
                if (!permission) {
                    val activity = generateSequence(context) { (it as? android.content.ContextWrapper)?.baseContext }
                        .filterIsInstance<android.app.Activity>().firstOrNull()
                    if (requested && activity != null && !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA))
                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                    else { requested = true; request.launch(Manifest.permission.CAMERA) }
                } else { error = null; retry++ }
            }
        ) {
            if (permission) {
                AndroidView(factory = { preview }, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

/** Normalize EXIF rotation before handing a JPEG to the existing bitmap-only scan pipeline. */
internal fun normalizeCameraPhoto(file: File) {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    check(bounds.outWidth > 0 && bounds.outHeight > 0)
    val options = BitmapFactory.Options().apply {
        inSampleSize = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (inSampleSize * 2) >= 2400) inSampleSize *= 2
    }
    val bitmap = checkNotNull(BitmapFactory.decodeFile(file.path, options))
    val matrix = Matrix()
    when (ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.setRotate(90f); matrix.postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
        ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.setRotate(270f); matrix.postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
    }
    var upright: Bitmap? = null
    var output: Bitmap? = null
    try {
        upright = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        val scale=minOf(1f,2400f/maxOf(upright.width,upright.height))
        output=if(scale<1f) Bitmap.createScaledBitmap(upright,(upright.width*scale).toInt().coerceAtLeast(1),
            (upright.height*scale).toInt().coerceAtLeast(1),true) else upright
        file.outputStream().use { check(output.compress(Bitmap.CompressFormat.JPEG, 97, it)) }
    } finally {
        if(output!==upright && output!==bitmap) output?.recycle()
        if (upright !== bitmap) upright?.recycle(); bitmap.recycle()
    }
}

/** 进程级 CameraX 控制器预热池：应用启动时提前完成 CameraProvider 初始化，进拍照页直绑零等待。 */
internal object CameraWarmup {
    @Volatile
    private var cached: LifecycleCameraController? = null

    fun prewarm(appContext: android.content.Context) {
        obtain(appContext.applicationContext)
    }

    fun obtain(appContext: android.content.Context): LifecycleCameraController {
        return cached ?: synchronized(this) {
            cached ?: LifecycleCameraController(appContext.applicationContext).apply {
                cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
                setEnabledUseCases(CameraController.IMAGE_CAPTURE)
                imageCaptureMode = ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
                imageCaptureFlashMode = ImageCapture.FLASH_MODE_OFF
                isTapToFocusEnabled = true
                isPinchToZoomEnabled = true
            }.also { cached = it }
        }
    }
}

/** CameraX requires main-thread calls. Only closed previews are queued, never a global unbind. */
internal object CameraPreviewReleases {
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private val pending = linkedMapOf<PreviewView, Runnable>()
    @Volatile internal var lastReleaseMs: Long = 0
        private set
    private fun detach(preview: PreviewView) {
        val start = android.os.SystemClock.uptimeMillis()
        preview.controller = null
        if (com.healthdiary.app.BuildConfig.DEBUG) lastReleaseMs = android.os.SystemClock.uptimeMillis() - start
    }
    fun prepare(preview: PreviewView) {
        pending.remove(preview)?.let(main::removeCallbacks)
        // A rapid reopen must free the previous session before binding a new one.
        val stale = pending.keys.toList()
        stale.forEach(::releaseNow)
    }
    fun afterReturn(preview: PreviewView) {
        pending.remove(preview)?.let(main::removeCallbacks)
        val release = Runnable { pending.remove(preview); detach(preview) }
        pending[preview] = release
        main.postDelayed(release, 220L)
    }
    fun releaseNow(preview: PreviewView) {
        pending.remove(preview)?.let(main::removeCallbacks)
        detach(preview)
    }
}
