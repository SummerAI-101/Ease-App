package com.healthdiary.app.ui.profile

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.healthdiary.app.data.SettingsStore
import com.healthdiary.app.ui.components.DashboardBottomBar
import com.healthdiary.app.ui.components.EaseText
import com.healthdiary.app.ui.home.HomeDashboard
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.theme.*
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.delay
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.haze

/** Real dashboard at the device's logical size, reduced only after layout. */
@Composable
internal fun WallpaperHomePreview(image: ImageBitmap, opacity: Float, overlay: Float,
    scale: String, x: Float, y: Float) {
    val config = LocalConfiguration.current
    val view = LocalView.current
    val density = LocalDensity.current.density
    val width = (view.width.takeIf { it > 0 }?.div(density) ?: config.screenWidthDp.toFloat()).dp
    val height = (view.height.takeIf { it > 0 }?.div(density) ?: config.screenHeightDp.toFloat()).dp
    val appearance = LocalCustomWallpaper.current
    val previewAnalysis = remember(image) {
        analyzeWallpaper(image.asAndroidBitmap())
    }
    val previewAppearance = (appearance ?: CustomWallpaperAppearance(previewAnalysis)).copy(
        analysis = previewAnalysis, imageWidth = image.width, imageHeight = image.height,
        fitInside = scale == SettingsStore.BgScale.INSIDE, alignmentX = x, alignmentY = y)
    var previewViewport by remember { mutableStateOf<WallpaperViewport?>(null) }
    val previewHaze = remember(image) { HazeState() }
    val blur = LocalGlassBlur.current
    BoxWithConstraints(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
        .clearAndSetSemantics { contentDescription = "首页效果预览，使用示例数据" }) {
        val reduction = minOf(maxWidth / width, (config.screenHeightDp * .38f).coerceIn(210f, 320f).dp / height)
        Box(Modifier.fillMaxWidth().height(height * reduction).onGloballyPositioned { coordinates ->
            val origin = coordinates.localToWindow(Offset.Zero)
            val drawnWidth = width.value * density * reduction
            val drawnHeight = height.value * density * reduction
            val left = origin.x + (coordinates.size.width - drawnWidth) / 2f
            previewViewport = WallpaperViewport(Rect(left, origin.y, left + drawnWidth, origin.y + drawnHeight),
                width.value * density, height.value * density)
        }, contentAlignment = Alignment.TopCenter) {
            CompositionLocalProvider(LocalHazeState provides previewHaze, LocalGlassBlur provides blur,
                LocalCustomWallpaper provides previewAppearance, LocalWallpaperViewport provides previewViewport,
                LocalWallpaperGroup provides false) {
                Box(Modifier.size(width * reduction, height * reduction).wrapContentSize(Alignment.TopStart, unbounded = true)
                    .requiredSize(width, height).graphicsLayer {
                        scaleX = reduction; scaleY = reduction
                        transformOrigin = TransformOrigin(0f, 0f)
                    }.background(if (appearance?.analysis?.dark == true) Color(0xFF242522) else Color(0xFFFAFCFF))) {
                    val imageWidth = image.width
                    val imageHeight = image.height
                    val fit = minOf(1f, width.value * density / imageWidth, height.value * density / imageHeight)
                    val imageModifier = if (scale == SettingsStore.BgScale.INSIDE)
                        Modifier.size((imageWidth * fit / density).dp, (imageHeight * fit / density).dp).align(Alignment.Center)
                        else Modifier.fillMaxSize()
                    Image(image, null, imageModifier.haze(previewHaze, HazeStyle(tint = Color.Transparent, blurRadius = 0.dp, noiseFactor = 0f)),
                        contentScale = if (scale == SettingsStore.BgScale.INSIDE) ContentScale.FillBounds else ContentScale.Crop,
                        alignment = if (scale == SettingsStore.BgScale.INSIDE) Alignment.Center else BiasAlignment(x * 2 - 1, y * 2 - 1))
                    com.healthdiary.app.ui.theme.OpenWallpaperPage {
                    HomeDashboard(state = rememberLazyListState(), date = DateUtils.today(),
                        loading = false, needsProfile = false, intake = 1280f, target = 1800f, gap = 520f,
                        weight = 62.5f, initialWeight = 65f, targetWeight = 60f,
                        water = 1200, waterGoal = 2000, meals = 3, agenda = emptyList(),
                        onDate = {}, onSetup = {}, onFood = {}, onWater = {}, onExercise = {}, onWeight = {},
                        onWeightDetail = {}, onWaterDetail = {}, onCalorieDetail = {}, onAgenda = {},
                        onAgendaEntry = {}, onAgendaToggle = {}, onChat = {}, footer = {})
                    }
                    Box(Modifier.align(Alignment.BottomCenter)) {
                        DashboardBottomBar(Routes.HOME) {}
                    }
                }
            }
            // Keep preview controls from opening real dialogs or navigating.
            Box(Modifier.matchParentSize().clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null) {})
        }
    }
}

/** Coalesce drags; no stream of disk writes for every pointer sample. */
@Composable
internal fun WallpaperAdjustment(label: String, value: Float, range: ClosedFloatingPointRange<Float> = 0f..1f,
    onChange: (Float) -> Unit) {
    var draft by remember { mutableFloatStateOf(value.coerceIn(range)) }
    var dragging by remember { mutableStateOf(false) }
    val update by rememberUpdatedState(onChange)
    LaunchedEffect(value) { if (!dragging) draft = value.coerceIn(range) }
    LaunchedEffect(dragging) {
        while (dragging) { update(draft); delay(80) }
    }
    EaseText(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp))
    Slider(value = draft, onValueChange = { dragging = true; draft = it }, valueRange = range,
        onValueChangeFinished = { dragging = false; update(draft) })
}
