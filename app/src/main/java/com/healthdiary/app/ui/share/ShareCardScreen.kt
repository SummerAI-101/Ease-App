package com.healthdiary.app.ui.share

import com.healthdiary.app.ui.components.EaseToolbarButton

import com.healthdiary.app.ui.icons.EaseIcons

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.ShareText as ArtText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import com.healthdiary.app.ui.components.DesignSection
import com.healthdiary.app.ui.components.DesignSegments
import com.healthdiary.app.ui.components.SubTopBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.healthdiary.app.R
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.data.entity.NoteEntity
import com.healthdiary.app.ui.components.FoodSticker
import com.healthdiary.app.ui.components.CountBadge
import com.healthdiary.app.ui.components.EaseBackground
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseSecondaryButton
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.theme.LocalEaseTokens
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.MealType
import com.healthdiary.app.util.Format
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/** 保存出来的图宽。需求指定 1080px */
private const val OUT_WIDTH = 1080

/** 卡片底纹那行字的透明度（需求：约 12%） */
private const val WATERMARK_ALPHA = 0.12f

/** 卡片的高宽比。导出高度由它和 [OUT_WIDTH] 算出来（导出尺寸要在界面上显示给用户） */
private const val CARD_ASPECT = 0.72f

/**
 * 卡片里日期格的高。
 *
 * ⚠️ 为了放大日期和徽章，从 36dp 一路放到 44dp。卡片要放得下整月 + 页脚，
 * 再高就得挤页脚了。**改这三个数要一起改**，单独调一个就会挤在一起。
 */
private val CardCellHeight = 44.dp

/**
 * 卡片里日期格的字号。
 *
 * ⚠️ 从 9sp 提上来的：9sp 在屏幕上就已经很小，卡片导出再缩到 1080px 宽之后
 * 只剩几个灰点（用户报的「那个数字能出来吗」）。**12sp 是能读出来的下限**，
 * 别再往下调。
 */
private val CardDayFont = 12.sp

/**
 * 卡片里餐数徽章的直径 + 圈里那个数字的字号。
 *
 * ⚠️ **这两个数一起定，别再单独调小**：卡片导出会被缩到 1080px 宽，
 * 12dp/8sp 那一档缩完全是糊的，只剩一个实心圆点。14dp/9sp 试过，用户还是说
 * 「小圆圈里面的数字没有完整显示出来」——所以直接放到 18dp/11sp。
 */
private val CardBadgeSize = 18.dp
private val CardBadgeFont = 11.sp

/**
 * 分享卡片页。
 *
 * ## 为什么用 `GraphicsLayer` 截，而不是照 `FoodCalendarExport` 那样手画 Canvas
 *
 * 那一套要把每个元素的坐标手算一遍（`gridTop()` / `cellAt()` 一堆常量），
 * 卡片和页面就得维护两份几何 —— 改一处忘一处，导出的图和屏幕上看到的迟早不一样。
 * 这里直接**截屏幕上那张卡片**：所见即所得，页面怎么改，导出的图跟着变。
 *
 * ⚠️ 截的是**卡片自身**（`Column` 里那个 Box），不是整页 —— 所以状态栏、导航栏、
 * 关闭/保存按钮都不会进图（需求原话：「导出图片不含状态栏和导航栏」）。
 *
 * ## 先接入了谁
 *
 * 目前只有**饮食日历**。笔记 / 周报 / 减重进度的接口留在 [ShareCardSource]：
 * 新增一处只要实现它，页面和保存逻辑都不用动。
 */
@Composable
fun ShareCardScreen(
    source: ShareCardSource,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    val isCalendar = source is ShareCardSource.FoodCalendar
    var shareOpen by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var style by remember { mutableStateOf(0) }
    var foodPage by rememberSaveable { mutableStateOf(0) }
    val foodPages=remember(source) { if(source is ShareCardSource.FoodCalendar) foodAlbumPages(source.records) else emptyList() }
    val currentFoodPage=foodPage.coerceIn(0,(foodPages.size-1).coerceAtLeast(0))
    var notePage by rememberSaveable { mutableStateOf(0) }
    val notePages = remember(source) { if(source is ShareCardSource.Notes) NoteShareLayout.pages(source.notes) else emptyList() }
    val currentNotePage = notePage.coerceIn(0,(notePages.size-1).coerceAtLeast(0))

    val savedMsg = stringResource(R.string.share_card_saved)
    val failMsg = stringResource(R.string.share_card_failed)
    val shareTitle = stringResource(R.string.share_card_title)

    fun capture(onReady: suspend (Bitmap) -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val bmp = layer.toImageBitmap().asAndroidBitmap()
                try {
                    val resized = withContext(Dispatchers.Default) { scaleToWidth(bmp, OUT_WIDTH) }
                    try { onReady(resized) } finally { if (resized !== bmp) resized.recycle() }
                } finally {
                    bmp.recycle()
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                Log.e("EaseShareCard", "卡片生成失败", error)
                EaseToast.showError(failMsg)
            } finally {
                busy = false
            }
        }
    }

    fun sendCard() = capture { bitmap ->
        val file = withContext(Dispatchers.IO) { writeShareFile(ctx, bitmap, source.fileStem()) }
        if (file == null || !launchShare(ctx, file, shareTitle)) EaseToast.showError(failMsg)
    }

    fun saveCard() = capture { bitmap ->
        if (withContext(Dispatchers.IO) { saveToGallery(ctx, bitmap, source.fileStem()) }) {
            EaseToast.showSuccess(savedMsg)
        } else {
            EaseToast.showError(failMsg)
        }
    }

    Box(Modifier.fillMaxSize()) {
        // 页面底**跟随当前主题**。
        //
        // ⚠️ 以前这里写死纸张底，于是「主题设成纯白、点开分享卡片却跳出一张奶油色的纸」——
        // 页面一套皮、卡片另一套皮，用户一眼就看出不对。卡片是**这个 App 的**卡片，
        // 它该长得像这个 App，而不是像某一个特定主题。
        EaseBackground()

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            SubTopBar(if (isCalendar) "饮食日历分享" else "手记分享", onBack = onClose) {
                if (isCalendar) Box {
                    EaseToolbarButton(EaseIcons.Share, shareTitle, { shareOpen = true }, enabled = !busy)
                    com.healthdiary.app.ui.components.EaseGlassDropdownMenu(expanded = shareOpen, onDismissRequest = { shareOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("系统分享") },
                            leadingIcon = { Icon(EaseIcons.Share, null) },
                            onClick = { shareOpen = false; sendCard() }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.share_card_save)) },
                            leadingIcon = { Icon(EaseIcons.Download, null) },
                            onClick = { shareOpen = false; saveCard() }
                        )
                    }
                }
            }

            Column(Modifier.weight(1f).padding(horizontal = 20.dp).padding(bottom = 12.dp)) {
                Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
                    ShareCardBody(
                        source = source,
                        style = style,
                        notePage = if(source is ShareCardSource.FoodCalendar) currentFoodPage else currentNotePage,
                        modifier = Modifier
                            // 先把这一帧画进 layer，再把 layer 画到屏幕上。
                            // ⚠️ 两句都必须在 drawWithContent 里（先 record 后 drawLayer），
                            // 少了 drawLayer 卡片就不会显示
                            .drawWithContent {
                                layer.record { this@drawWithContent.drawContent() }
                                drawLayer(layer)
                            }
                    )
                }

                if (source is ShareCardSource.FoodCalendar) {
                    Spacer(Modifier.height(8.dp))
                    DesignSegments(listOf("月历画报", "餐桌相册", "一月菜单"), style, { style = it;foodPage=0 })
                    if(style==1 && foodPages.size>1) Row(Modifier.fillMaxWidth().height(36.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                        androidx.compose.material3.TextButton(enabled=currentFoodPage>0,onClick={foodPage=currentFoodPage-1}) {Text("上一页")}
                        Text("相册 ${currentFoodPage+1} / ${foodPages.size}",fontSize=12.sp)
                        androidx.compose.material3.TextButton(enabled=currentFoodPage<foodPages.lastIndex,onClick={foodPage=currentFoodPage+1}) {Text("下一页")}
                    }
                } else {
                    DesignSection("手账样式")
                    DesignSegments(listOf("格子月记", "照片手账", "时光信纸"), style, { style = it })
                    if(notePages.size>1) Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                        androidx.compose.material3.TextButton(enabled=currentNotePage>0,onClick={ notePage=currentNotePage-1 }) { Text("上一页") }
                        Text("${currentNotePage+1} / ${notePages.size}",fontSize=12.sp)
                        androidx.compose.material3.TextButton(enabled=currentNotePage<notePages.lastIndex,onClick={ notePage=currentNotePage+1 }) { Text("下一页") }
                    }
                }
                if(source is ShareCardSource.Notes) {
                    Spacer(Modifier.height(14.dp))
                    Text("月度摘录 · 保存当前页",style=MaterialTheme.typography.labelSmall,
                        color=MaterialTheme.colorScheme.onSurfaceVariant,textAlign=TextAlign.Center,modifier=Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        EaseSecondaryButton(onClick = ::saveCard, enabled = !busy, modifier = Modifier.weight(1f)) {
                            Icon(EaseIcons.Download, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.share_card_save))
                        }
                        EasePrimaryButton(onClick = ::sendCard, enabled = !busy, modifier = Modifier.weight(1f)) {
                            Icon(EaseIcons.Share, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(shareTitle)
                        }
                    }
                }
            }
        }
    }
}

/** 导出图的高。由 [OUT_WIDTH] 和卡片的高宽比算出来，界面上直接显示给用户看 */
private fun exportHeight(): Int = (OUT_WIDTH / CARD_ASPECT).toInt()

/**
 * 分享卡片能有哪些来源。
 *
 * ⚠️ **新增一处只实现这个接口**，页面、截图、保存、分享这四件事都不用改。
 * 周报 / 减重进度照这个补即可。
 */
sealed interface ShareCardSource {
    /**
     * 文件名前缀（**不含时间戳和扩展名**）。
     *
     * ⚠️ 月份写成「2026年10月」而不是 `monthStart.take(7)` 的「2026-10」：
     * 后者拼上时间戳会连成 `Ease饮食日历-2026-10-20261010-2150`，
     * 一整串数字读不出哪一段是月份、哪一段是导出时刻（真机上导出后一眼看出来的）。
     */
    fun fileStem(): String

    /** 饮食日历：当前月视图 */
    data class FoodCalendar(
        val monthStart: String,
        val records: List<FoodRecordEntity>
    ) : ShareCardSource {
        override fun fileStem(): String = "Ease饮食日历-${DateUtils.monthLabel(monthStart)}"
    }

    /**
     * 笔记：当前月的笔记。
     *
     * ⚠️ 只放**日期 + 正文首行**，不放心情/纸张/模板那些外观属性 ——
     * 笔记自己的配色是给笔记详情页用的，搬进卡片会和卡片打架。
     */
    data class Notes(
        val monthStart: String,
        val notes: List<NoteEntity>
    ) : ShareCardSource {
        override fun fileStem(): String = "Ease笔记-${DateUtils.monthLabel(monthStart)}"
    }
}

/**
 * 导出文件名的**唯一**生成处：`<来源>-<导出时刻>.png`。
 *
 * ⚠️ 保存和分享**必须共用它**。以前分享那条路只用了 `fileStem()`，
 * 于是分享出去的文件叫「Ease饮食日历-2026-10.png」——没有导出时刻，
 * 同一个月导第二次就分不清哪张是哪张（用户报的「名字不完全」就是它）。
 */
private fun exportFileName(stem: String): String {
    val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.CHINA)
        .format(java.util.Date())
    return "$stem-$stamp.png"
}

/**
 * 卡片本体。**只有这块进导出图**。
 *
 * 底纹和页脚都在这个 Box **内部**：需求明确要求导出的图里带上它们。
 * 反过来，关闭/保存按钮在这个 Box **外面**，所以不会进图。
 */
@Composable
private fun ShareCardBody(source: ShareCardSource, style: Int = 0, notePage: Int = 0, modifier: Modifier = Modifier) {
    if(source is ShareCardSource.Notes) {
        NotesJournalCard(source,style,notePage,modifier)
        return
    }
    if(source is ShareCardSource.FoodCalendar) {
        FoodCalendarShareArt(source,style,modifier,albumPage=notePage)
        return
    }
    val tokens = LocalEaseTokens.current
    Box(
        modifier
            .fillMaxWidth()
            .then(if (style == 0) Modifier.aspectRatio(CARD_ASPECT) else Modifier)
            .clip(RoundedCornerShape(24.dp))
            // 卡片底取**当前主题**的卡片色 + 描边，和 App 里别的卡片是同一层皮。
            // 写死纸张色的话，纯白主题下这一张会突然变奶油色
            .background(tokens.cardFill)
            .border(1.dp, tokens.cardBorder, RoundedCornerShape(24.dp))
    ) {
        // 角落那行超大的 App 名字底纹：**被卡片边界裁切**（需求原话），
        // 所以它先画、且不 clip，靠外层 Box 已经 clip 过一遍来实现「切掉一半」
        ArtText(
            text = stringResource(R.string.app_name),
            fontSize = 96.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary.copy(alpha = WATERMARK_ALPHA),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .graphicsLayer { rotationZ = -8f; transformOrigin = TransformOrigin(1f, 0f) }
                .padding(top = 24.dp)
        )

        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 48.dp)) {
            when (source) {
                is ShareCardSource.FoodCalendar -> if (style == 0) FoodCalendarCardContent(source) else FoodCalendarAlternative(source, style)
                is ShareCardSource.Notes -> Unit // Rendered by NotesJournalCard above.
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
        ) {
            com.healthdiary.app.ui.components.EaseAppIcon(size = 18.dp, animated = false, interactive = false)
            ArtText(
                stringResource(R.string.share_card_footer),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 卡片里的月视图：月份 + 统计 + 七列日期格。比页面上的精简一档（没有贴纸点击等交互） */
@Composable
private fun FoodCalendarCardContent(src: ShareCardSource.FoodCalendar) {
    val days = DateUtils.daysInMonth(src.monthStart)
    val leading = DateUtils.dayOfWeek(src.monthStart) - 1
    val byDate = remember(src.records) { src.records.groupBy { it.date } }
    val today = DateUtils.today()
    // 「餐数」= 不同餐次个数，不是记录条数（见 FoodCalendarScreen 里同样的说明）
    val mealsOfMonth = byDate.values.sumOf { recs -> recs.map { it.mealType }.distinct().size }

    ArtText(
        DateUtils.monthLabel(src.monthStart),
        fontSize = 20.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
        titleRole = true
    )
    Spacer(Modifier.height(2.dp))
    ArtText(
        stringResource(
            R.string.foodcal_summary_meals,
            mealsOfMonth,
            byDate.size,
            Format.kcalGrouped(
                if (byDate.isEmpty()) 0f
                else (src.records.sumOf { it.kcal.toDouble() } / byDate.size).toFloat()
            )
        ),
        fontSize = 11.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(10.dp))

    Row(Modifier.fillMaxWidth()) {
        (1..7).forEach { dow ->
            ArtText(
                DateUtils.weekdayName(dow),
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
        }
    }
    Spacer(Modifier.height(4.dp))

    val rows = (leading + days + 6) / 7
    repeat(rows) { r ->
        Row(Modifier.fillMaxWidth()) {
            repeat(7) { c ->
                val d = r * 7 + c - leading + 1
                val key = if (d in 1..days) DateUtils.addDays(src.monthStart, d - 1) else null
                val isToday = key == today
                Box(
                    Modifier
                        .weight(1f)
                        .height(CardCellHeight)
                        .padding(1.5.dp)
                        .clip(RoundedCornerShape(9.dp))
                        // 格子底色和今天描边都**必须带上**：卡片是「当前月视图」，
                        // 少了这两样就只剩一排数字，跟页面上看到的是两回事。
                        // 取值和日历页那一版**逐项对齐**（`surfaceVariant` / `primary`），
                        // 卡片才不会在某个主题下突然和页面长得不一样
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .then(
                            if (isToday) {
                                Modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(9.dp))
                            } else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (key == null) return@Box
                    val recs = byDate[key].orEmpty()
                    val hero = recs.filter { !it.imagePath.isNullOrBlank() }.maxByOrNull { it.kcal }
                    val meals = recs.map { it.mealType }.distinct().size
                    if (hero != null) {
                        FoodSticker(
                            path = hero.imagePath,
                            seed = hero.id,
                            maxWidth = 24.dp,
                            maxHeight = 18.dp
                        )
                    }
                    ArtText(
                        "$d",
                        fontSize = CardDayFont,
                        // `onSurface` 而不是某个写死的深色：它和 `surfaceVariant` 是一对
                        // 由主题保证对比度的搭档，换成别的主题也不会变成灰底灰字
                        color = if (isToday) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 4.dp, top = 2.dp)
                    )
                    if (meals > 0) {
                        // 同 FoodCalendarScreen：原来也是 `size(18.dp)` 的固定圆 + 11sp，
                        // 十几餐的两位数会被挤到贴边。改走统一的 `CountBadge`
                        CountBadge(
                            count = meals,
                            minSize = CardBadgeSize,
                            fontSize = CardBadgeFont,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(end = 3.dp, top = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * 圆形淡底图标按钮。现在只剩「关闭」在用 —— 保存/分享已经换成下面那两粒带字的按钮。
 *
 * 去掉 `accent` 分支不是顺手清理：留着它就是在暗示「这里还可以有一颗金色的圆按钮」，
 * 而那正是用户看出来的「大小和颜色都不对」的那一对。
 */
@Composable
private fun RoundIconButton(
    icon: com.healthdiary.app.ui.icons.EaseGlyph,
    label: String,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

/** Match the declared export width regardless of the preview device resolution. */
private fun scaleToWidth(src: Bitmap, width: Int): Bitmap {
    if (src.width != width) {
        val h = (src.height.toFloat() * width / src.width).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, width, h, true)
    }
    return src
}

/**
 * 存进相册 `Pictures/Ease`（需求指定）。
 *
 * - API 29+：走 MediaStore，**不需要任何存储权限**（分区存储）。
 * - API 26~28：只能直接写公共 Pictures 目录，那条路要 `WRITE_EXTERNAL_STORAGE`。
 *   清单里已经声明了它，但**限定了 `maxSdkVersion="28"`** —— 新系统上不会多要一个
 *   运行时权限。写完再 `MediaScannerConnection` 扫一次，否则相册要等媒体库自己刷新才看得到。
 */
private fun saveToGallery(ctx: Context, bmp: Bitmap, stem: String): Boolean {
  // ⚠️ 用块体 + `return try`，**不能写成 `= try { … }` 表达式体**：
  // 里面那条 `return false`（目录建不出来时）在表达式体函数里是编译错误。
  return try {
    // 名字由 [exportFileName] 统一生成：分享那条路也用同一个，
    // 否则「存到相册的叫 A、分享出去的叫 B」——用户拿到两张同月的图分不清
    val name = exportFileName(stem)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Ease")
        }
        val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return false
        ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    } else {
        @Suppress("DEPRECATION")
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            "Ease"
        )
        if (!dir.exists() && !dir.mkdirs()) return false
        val file = File(dir, name)
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        // 让相册**立刻**能看到。不扫的话要等媒体库自己刷，用户会以为没保存成功
        MediaScannerConnection.scanFile(ctx, arrayOf(file.absolutePath), arrayOf("image/png"), null)
    }
    true
  } catch (t: Throwable) {
    Log.e("EaseShareCard", "保存失败", t)
    false
  }
}

/**
 * 把图写进 cache 供分享用。**纯 IO，可以在 Dispatchers.IO 上调**。
 *
 * 拆出来的理由：[shareBitmap] 原来把「PNG 压缩写盘」和「startActivity」捆在一起，
 * 而调用方是在 `withContext(Dispatchers.IO)` 里调它的 —— 于是 `startActivity`
 * 跑在了后台线程上。Android 要求它必须在主线程（要往主 Looper 投递），
 * 在真机上表现为「点了分享没反应」，而且异常被 catch 吞掉、界面没有任何提示。
 */
private fun writeShareFile(ctx: Context, bmp: Bitmap, stem: String): File? = try {
    val dir = File(ctx.cacheDir, "sharecard").apply { mkdirs() }
    // 和保存走同一个命名（带导出时刻），否则分享出去的文件名是不完整的
    val file = File(dir, exportFileName(stem))
    FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    file
} catch (t: Throwable) {
    Log.e("EaseShareCard", "分享文件写入失败", t)
    null
}

/**
 * 调起系统分享。走 cache 目录 + FileProvider（和导出那份同一个 authority）。
 *
 * ⚠️ **必须在主线程调用**：里面是 `startActivity`。
 */
private fun launchShare(ctx: Context, file: File, title: String): Boolean = try {
    val uri: Uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    ctx.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (t: Throwable) {
    Log.e("EaseShareCard", "分享失败", t)
    false
}

/** Alternative layouts render the complete real month, and the very same layer is exported. */
@Composable
private fun FoodCalendarAlternative(src: ShareCardSource.FoodCalendar, style: Int) {
    ArtText(DateUtils.monthLabel(src.monthStart) + " · 饮食日历", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    ArtText(if (style == 1) "一月的餐桌" else "一天一天收好", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp, bottom = 20.dp))
    val groups = src.records.groupBy { it.date }.toSortedMap()
    if (groups.isEmpty()) ArtText("这个月还没有饮食记录", fontSize = 12.sp)
    groups.forEach { (date, records) ->
        ArtText(DateUtils.display(date), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
        if (style == 1) records.chunked(3).forEach { line ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                line.forEach { food ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        FoodSticker(path = food.imagePath, seed = food.id, foodName = food.foodName, maxWidth = 80.dp, maxHeight = 68.dp)
                        ArtText(food.foodName, fontSize = 10.sp, textAlign = TextAlign.Center)
                        ArtText(MealType.label(food.mealType) + " · " + Format.kcal(food.kcal) + " kcal", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                repeat(3 - line.size) { Spacer(Modifier.weight(1f)) }
            }
        } else records.forEach { food ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ArtText(MealType.label(food.mealType), fontSize = 10.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(30.dp))
                ArtText(food.foodName + if (food.grams > 0f) " · " + Format.grams(food.grams) + "g" else "", fontSize = 11.sp, modifier = Modifier.weight(1f))
                ArtText(Format.kcal(food.kcal) + " kcal", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    ArtText(groups.size.toString() + "天有记录 · " + src.records.size + "项饮食", fontSize = 10.sp, modifier = Modifier.padding(top = 20.dp))
}
