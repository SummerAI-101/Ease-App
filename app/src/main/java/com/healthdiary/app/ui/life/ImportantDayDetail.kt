@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.healthdiary.app.ui.life

import com.healthdiary.app.ui.components.EaseActivityDots
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseSecondaryButton
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.EdgeToEdgeDialogWindow
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.components.rememberDialogSystemBarInsets
import com.healthdiary.app.ui.icons.EaseGlyph
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.util.PosterShare
import kotlinx.coroutines.*
import java.time.LocalDate

internal val ImportantDayColorSwatches = listOf(
    "经典蓝" to 0xFFE8EEF8L,
    "暖阳橙" to 0xFFFAF5E9L,
    "森系绿" to 0xFFE4F0E8L,
    "樱花粉" to 0xFFFBECEFL,
    "暮色紫" to 0xFFF3EEFAL
)

@Composable
internal fun ImportantDayFace(
    day: ImportantDay,
    store: LifeStore,
    modifier: Modifier = Modifier,
    aspect: Float = 1.18f,
    backdropOverride: String? = null,
    onClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val designChanges by LifeStore.changes.collectAsState()
    val today by produceState(LocalDate.now()) { while (true) { delay(30000); value = LocalDate.now() } }
    val resolvedBackdrop = backdropOverride ?: remember(day.id, designChanges) { dayBackdropId(store, day.id) }
    var image by remember { mutableStateOf<Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(day, aspect, today, designChanges, resolvedBackdrop) {
        try {
            image = withContext(Dispatchers.IO) {
                if (backdropOverride != null) {
                    val bmp = Bitmap.createBitmap(900, (900 / aspect).toInt().coerceAtLeast(100), Bitmap.Config.ARGB_8888)
                    val canvas = android.graphics.Canvas(bmp)
                    val w = bmp.width.toFloat()
                    val h = bmp.height.toFloat()
                    val photoBmp = day.photo.takeIf { it.isNotBlank() }
                        ?.let { runCatching { com.healthdiary.app.ui.collage.decodeFile(store.resolve(it), 1200, context) }.getOrNull() }
                    if (photoBmp != null) {
                        try {
                            PortraitWidgetArtwork.photo(canvas, photoBmp, w, h, 0.5f, false)
                        } finally {
                            photoBmp.recycle()
                        }
                    } else {
                        drawDayBackdrop(canvas, w, h, resolvedBackdrop)
                    }
                    val (_, dist) = day.caption(today)
                    val cardW = if (h >= w) w * 0.80f else w * 0.68f
                    val cardH = if (h >= w) minOf(cardW * 0.92f, h * 0.64f) else h * 0.78f
                    val left = (w - cardW) / 2f
                    val top = (h - cardH) / 2f
                    drawFlipCalendarCard(
                        canvas = canvas,
                        cardRect = android.graphics.RectF(left, top, left + cardW, top + cardH),
                        headerText = dayBannerText(day, today),
                        numberText = if (dist == 0L) "今天" else dist.toString(),
                        footerText = dayTargetLine(day, today),
                        accentColor = dayAccent(day.color),
                        withShadow = true
                    )
                    bmp
                } else {
                    dayCardArtwork(context, store, day, 900, (900 / aspect).toInt().coerceAtLeast(100), today)
                }
            }
            failed = false
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }
    val count = day.caption(today)
    val description = "${day.title} ${count.first} ${if (count.second == 0L) "" else "${count.second}天"} ${dayDateLabel(day)}"
    Box(
        modifier
            .aspectRatio(aspect)
            .shadow(4.dp, RoundedCornerShape(20.dp), ambientColor = Color.Black.copy(alpha = .10f), spotColor = Color.Black.copy(alpha = .10f))
            .clip(RoundedCornerShape(20.dp))
            .background(Color(day.color))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) { text = AnnotatedString(description) },
        contentAlignment = Alignment.Center
    ) {
        image?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
            ?: if (failed) Text("卡片暂未生成 重新打开可重试", color = MaterialTheme.colorScheme.onSurfaceVariant)
            else EaseActivityDots(Modifier.size(24.dp))
    }
}

/**
 * 编辑器顶部使用的轻量矢量翻页日历卡预览（即时响应名称、日期、主题色变化）。
 */
@Composable
internal fun FlipCalendarCardPreview(
    day: ImportantDay,
    today: LocalDate,
    modifier: Modifier = Modifier
) {
    val (_, distance) = remember(day, today) { day.caption(today) }
    val accent = Color(dayAccent(day.color))
    val accentTop = lerp(accent, Color.White, 0.08f)
    val accentBottom = lerp(accent, Color.Black, 0.05f)
    val cardShape = RoundedCornerShape(16.dp)

    Column(
        modifier = modifier
            .shadow(6.dp, cardShape, ambientColor = Color.Black.copy(alpha = 0.14f), spotColor = Color.Black.copy(alpha = 0.14f))
            .clip(cardShape)
            .background(Color.White)
            .border(0.6.dp, Color.Black.copy(alpha = 0.06f), cardShape)
    ) {
        // 顶部主题色条
        Box(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(accentTop, accentBottom)))
                .padding(horizontal = 16.dp, vertical = 11.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                dayBannerText(day, today),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // 中部纯白居中大数字
        Box(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (distance == 0L) "今天" else distance.toString(),
                fontSize = if (distance == 0L) 36.sp else 54.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF22252A),
                lineHeight = 56.sp
            )
        }

        // 虚线 + 底部柔灰目标日条
        Canvas(Modifier.fillMaxWidth().height(1.dp)) {
            drawLine(
                color = Color(0xFFE2E5EA),
                start = Offset(0f, 0.5f),
                end = Offset(size.width, 0.5f),
                strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .background(Color(0xFFF5F6F8))
                .padding(horizontal = 14.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                dayTargetLine(day, today),
                fontSize = 12.sp,
                color = Color(0xFF7B828D),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 纪念日与倒数全屏沉浸详情页（参考倒数日经典木纹/质感背景 + 居中翻页日历卡 + 底部胶囊操作台）。
 *
 * 使用原生全屏 [Dialog]（非嵌套滚动 BottomSheet），确保流畅无闪退。
 */
@Composable
internal fun ImportantDayDetail(day: ImportantDay, store: LifeStore, back: () -> Unit, edit: () -> Unit, widget: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val changes by LifeStore.changes.collectAsState()
    var busy by remember { mutableStateOf(false) }
    var background by remember { mutableStateOf(false) }
    var sharePreview by remember { mutableStateOf(false) }
    val today = remember { LocalDate.now() }
    val backdropStyle = remember(day.id, changes) { dayBackdropId(store, day.id) }
    var customPhoto by remember(day.photo) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(day.photo) {
        customPhoto = if (day.photo.isNotBlank()) {
            withContext(Dispatchers.IO) {
                runCatching { com.healthdiary.app.ui.collage.decodeFile(store.resolve(day.photo), 1440, context) }.getOrNull()
            }
        } else null
    }

    // 深暖木纹或自定义照片用高对比白字；浅蓝/奶白格/森绿/粉底用深炭字
    val useLightChrome = customPhoto != null || backdropStyle == "wood"
    val chromeInk = if (useLightChrome) Color.White else Color(0xFF2B313B)
    val pillBg = if (useLightChrome) Color(0x3D6E481F).takeIf { customPhoto == null } ?: Color.Black.copy(alpha = 0.34f)
    else Color.White.copy(alpha = 0.84f)
    val pillBorder = if (useLightChrome) Color.White.copy(alpha = 0.34f) else Color.Black.copy(alpha = 0.09f)

    val (_, distance) = remember(day, today) { day.caption(today) }
    val accent = Color(dayAccent(day.color))
    val accentTop = lerp(accent, Color.White, 0.08f)
    val accentBottom = lerp(accent, Color.Black, 0.05f)

    Dialog(
        onDismissRequest = { if (!busy) back() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        EdgeToEdgeDialogWindow(
            lightStatusBars = !useLightChrome,
            lightNavigationBars = !useLightChrome,
            dimBehind = false
        )
        val safeBarInsets = rememberDialogSystemBarInsets()
        Box(Modifier.fillMaxSize()) {
            // 1. 全屏背景层（质感暖木纹 / 奶白格 / 柔色渐变 / 相册照片，铺满至顶部状态栏与底部手势区）
            val photoBmp = customPhoto
            if (photoBmp != null) {
                Image(
                    bitmap = photoBmp.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.28f),
                                    Color.Black.copy(alpha = 0.14f),
                                    Color.Black.copy(alpha = 0.36f)
                                )
                            )
                        )
                )
            } else {
                Canvas(Modifier.fillMaxSize()) {
                    drawIntoCanvas { canvas ->
                        drawDayBackdrop(canvas.nativeCanvas, size.width, size.height, backdropStyle)
                    }
                }
            }

            // 2. 前景：全站统一规范顶栏 + 居中经典翻页日历卡 + 胶囊操作按钮组
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(
                        top = safeBarInsets.calculateTopPadding(),
                        bottom = safeBarInsets.calculateBottomPadding()
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 顶部透明导航栏（统一靠边距离 start=6dp、40dp/24dp 左箭头、19sp SemiBold 左对齐标题）
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .padding(start = 6.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    com.healthdiary.app.ui.components.PageBackButton(
                        onBack = { if (!busy) back() },
                        tint = chromeInk
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(
                        "纪念日 · 倒数",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = chromeInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                    )
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 44.dp, minHeight = 40.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !busy, onClick = edit)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "编辑",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = chromeInk.copy(alpha = 0.85f)
                        )
                    }
                }

                Column(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                Spacer(Modifier.weight(0.75f))

                // 核心居中翻页日历卡（高清晰矢量渲染）
                val cardShape = RoundedCornerShape(18.dp)
                Column(
                    Modifier
                        .widthIn(max = 336.dp)
                        .fillMaxWidth()
                        .shadow(16.dp, cardShape, ambientColor = Color.Black.copy(alpha = 0.22f), spotColor = Color.Black.copy(alpha = 0.22f))
                        .clip(cardShape)
                        .background(Color.White)
                        .border(0.6.dp, Color.Black.copy(alpha = 0.06f), cardShape)
                ) {
                    // 顶部彩色横幅
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(accentTop, accentBottom)))
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            dayBannerText(day, today),
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }

                    // 纯白居中大数字区
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 176.dp)
                            .padding(horizontal = 16.dp, vertical = 26.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (distance == 0L) "今天" else distance.toString(),
                            fontSize = when {
                                distance == 0L -> 54.sp
                                distance >= 10000L -> 68.sp
                                distance >= 1000L -> 82.sp
                                else -> 104.sp
                            },
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF22252A),
                            maxLines = 1
                        )
                    }

                    // 虚线分割 + 柔灰底部日期栏
                    Canvas(Modifier.fillMaxWidth().height(1.dp)) {
                        drawLine(
                            color = Color(0xFFE0E4EA),
                            start = Offset(0f, 0.5f),
                            end = Offset(size.width, 0.5f),
                            strokeWidth = 2.2f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), 0f)
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFF5F6F8))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            dayTargetLine(day, today),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF7B828D),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.height(26.dp))

                // 卡片下方胶囊操作台（左存相册，右系统分享 + 背景 + 放桌面）
                Row(
                    Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DetailPillAction(
                        label = if (busy) "保存中" else "存图片",
                        icon = EaseIcons.Download,
                        bg = pillBg,
                        border = pillBorder,
                        ink = chromeInk,
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) {
                        scope.lifeJob {
                            busy = true
                            try {
                                withContext(Dispatchers.IO) {
                                    val bitmap = dayPosterArtwork(context, store, day)
                                    try {
                                        check(com.healthdiary.app.ui.collage.saveCollageToGallery(context, bitmap)) { "保存失败，请重试" }
                                    } finally {
                                        bitmap.recycle()
                                    }
                                }
                                EaseToast.showSuccess("已保存到相册")
                            } finally {
                                busy = false
                            }
                        }
                    }

                    DetailPillAction(
                        label = "分享",
                        icon = EaseIcons.Share,
                        bg = pillBg,
                        border = pillBorder,
                        ink = chromeInk,
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) { sharePreview = true }

                    DetailPillAction(
                        label = "背景",
                        icon = EaseIcons.PhotoLibrary,
                        bg = pillBg,
                        border = pillBorder,
                        ink = chromeInk,
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) { background = true }

                    DetailPillAction(
                        label = "放桌面",
                        icon = EaseIcons.GridView,
                        bg = pillBg,
                        border = pillBorder,
                        ink = chromeInk,
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) { widget() }
                }

                if (busy) {
                    Spacer(Modifier.height(14.dp))
                    EaseActivityDots(Modifier.size(22.dp), color = chromeInk)
                }

                Spacer(Modifier.weight(1.25f))
                }
            }

            if (background) DayBackgroundSheet(day, store) { background = false }
            if (sharePreview) DayPosterPreview(day, store) { sharePreview = false }
            com.healthdiary.app.ui.components.EaseToastHost(ignoreExistingOnMount = true)
        }
    }
}

@Composable
private fun DetailPillAction(
    label: String,
    icon: EaseGlyph,
    bg: Color,
    border: Color,
    ink: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(CircleShape)
            .background(bg)
            .border(0.9.dp, border, CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, Modifier.size(15.dp), tint = ink)
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = ink,
            maxLines = 1
        )
    }
}

@Composable
private fun DayPosterPreview(day: ImportantDay, store: LifeStore, close: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var failed by remember(day) { mutableStateOf(false) }
    val bitmap by produceState<Bitmap?>(null, day) {
        try {
            value = withContext(Dispatchers.IO) { dayPosterArtwork(context, store, day) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
        }
    }
    com.healthdiary.app.ui.components.AppBottomSheet(onDismiss = { if (!busy) close() }, scrollable = true) {
        SheetHeader("分享海报预览", { if (!busy) close() })
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val poster = bitmap
            Box(Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 390.dp), contentAlignment = Alignment.Center) {
                if (poster != null) Image(
                    poster.asImageBitmap(),
                    "重要日子的分享图",
                    Modifier.heightIn(max = 390.dp).aspectRatio(.75f).clip(RoundedCornerShape(16.dp))
                )
                else if (failed) Text("分享图暂未生成 请重新打开")
                else EaseActivityDots(Modifier.size(24.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EaseSecondaryButton(
                    onClick = {
                        if (poster != null && !busy) {
                            busy = true
                            scope.lifeJob {
                                try {
                                    withContext(Dispatchers.IO) {
                                        check(com.healthdiary.app.ui.collage.saveCollageToGallery(context, poster)) { "保存失败，请重试" }
                                    }
                                    EaseToast.showSuccess("已保存到相册")
                                } finally { busy = false }
                            }
                        }
                    },
                    enabled = poster != null && !busy,
                    modifier = Modifier.weight(1f)
                ) { Text("保存到相册") }
                EasePrimaryButton(
                    label = "系统分享",
                    onClick = {
                        if (poster != null && !busy) {
                            busy = true
                            scope.lifeJob {
                                try {
                                    val file = withContext(Dispatchers.IO) {
                                        checkNotNull(PosterShare.writeToCache(context, poster, "Ease_重要日子"))
                                    }
                                    check(PosterShare.shareCached(context, file)) { "分享未完成，请重试" }
                                } finally { busy = false }
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = poster != null && !busy
                )
            }
        }
    }
}

@Composable
private fun DayBackgroundSheet(day: ImportantDay, store: LifeStore, close: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    var color by remember(day.id) { mutableLongStateOf(day.color) }
    var photo by remember(day.id) { mutableStateOf(day.photo) }
    var backdrop by remember(day.id) { mutableStateOf(dayBackdropId(store, day.id)) }
    var crop by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.lifeJob {
            busy = true
            try { crop = withContext(Dispatchers.IO) { store.importAsset(uri) } } finally { busy = false }
        }
    }
    if (crop.isNotBlank()) LifePhotoCrop(crop, store, { crop = "" }) { photo = it; crop = "" }
    com.healthdiary.app.ui.components.AppBottomSheet(onDismiss = { if (!busy) close() }, scrollable = true) {
        SheetHeader("更换配色与背景", { if (!busy) close() })
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ImportantDayFace(
                day = day.copy(color = color, photo = photo),
                store = store,
                modifier = Modifier.fillMaxWidth(),
                aspect = 1.50f,
                backdropOverride = backdrop
            )

            Text("卡片顶部配色", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ImportantDayColorSwatches.forEach { (label, tint) ->
                    val selected = color == tint
                    val dotColor = Color(dayAccent(tint))
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) dotColor.copy(alpha = 0.12f) else colors.surfaceContainerLow)
                            .border(
                                width = if (selected) 1.5.dp else 0.8.dp,
                                color = if (selected) dotColor else colors.outlineVariant.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { color = tint }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Text(label, fontSize = 11.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }

            Text("背景质感", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DayBackdropStyles.forEach { style ->
                    val selected = photo.isBlank() && backdrop == style.id
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) colors.primaryContainer.copy(alpha = 0.55f) else colors.surfaceContainerLow)
                            .border(
                                width = if (selected) 1.5.dp else 0.8.dp,
                                color = if (selected) colors.primary else colors.outlineVariant.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { photo = ""; backdrop = style.id }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(Brush.verticalGradient(listOf(Color(style.previewTop), Color(style.previewBottom))))
                                .border(0.8.dp, colors.outlineVariant, RoundedCornerShape(7.dp))
                        )
                        Text(style.label, fontSize = 10.5.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }

            OutlinedButton(
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                shape = RoundedCornerShape(14.dp),
                enabled = !busy
            ) {
                Icon(EaseIcons.PhotoLibrary, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (busy) "正在处理…" else if (photo.isNotBlank()) "更换相册照片背景" else "从相册选择照片背景")
            }

            EasePrimaryButton(
                label = "应用背景",
                onClick = {
                    scope.lifeJob {
                        busy = true
                        try {
                            withContext(Dispatchers.IO) {
                                store.save(day.copy(color = color, photo = photo, updated = System.currentTimeMillis()))
                                store.preference(dayBackdropKey(day.id), backdrop)
                                ImportantDayWidget.updateAll(context)
                            }
                            EaseToast.showSuccess("已更换背景")
                            close()
                        } finally { busy = false }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}
