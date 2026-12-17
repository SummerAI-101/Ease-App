package com.healthdiary.app.ui.posters

import com.healthdiary.app.ui.components.EaseActivityDots
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.healthdiary.app.data.fonts.BundledFonts
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.EaseGlassDropdownMenu
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseSecondaryButton
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.PosterShare
import com.healthdiary.app.util.saveReceiptToGallery
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val PREVIEW_TILE_MAX_HEIGHT = 2048

private data class RenderedPosterPreview(
    val food: EnergyFood,
    val fullBitmap: Bitmap,
    val tiles: List<ImageBitmap>
)

private fun slicePreviewTiles(bitmap: Bitmap): List<ImageBitmap> {
    if (bitmap.height <= PREVIEW_TILE_MAX_HEIGHT) {
        return listOf(bitmap.asImageBitmap())
    }
    return buildList {
        var top = 0
        while (top < bitmap.height) {
            val h = minOf(PREVIEW_TILE_MAX_HEIGHT, bitmap.height - top)
            add(Bitmap.createBitmap(bitmap, 0, top, bitmap.width, h).asImageBitmap())
            top += h
        }
    }
}

/**
 * 极简无边框「健康报告海报」预览与分享面板：
 * - 顶栏仅保留标题与右上角紧凑食物单位胶囊（去掉多余关闭叉号，下滑或点空白即可关闭）；
 * - 中部使用高画质分片纹理 + FilterQuality.High 直接通栏展示完整海报，无外框与底色边距；
 * - 底部保留「保存到相册 / 系统分享」双按钮。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReportShareSheet(data: ReportArtwork, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val foods = EnergyFood.entries
    var foodIndex by remember { mutableIntStateOf(0) }
    var foodMenuOpen by remember { mutableStateOf(false) }
    val food = foods[foodIndex]
    val titleFont = BundledFonts.shareTitleId
    val bodyFont = BundledFonts.shareBodyId
    val scheme = MaterialTheme.colorScheme
    val skin = com.healthdiary.app.ui.theme.LocalMemberSkin.current
    val palette = remember(scheme) { ReportPosterPalette.from(scheme) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var preview by remember(data, titleFont, bodyFont, palette, skin) {
        mutableStateOf<RenderedPosterPreview?>(null)
    }

    LaunchedEffect(data, food, titleFont, bodyFont, palette, skin) {
        failed = false
        try {
            val rendered = withContext(Dispatchers.Default) {
                val image = renderJournalReport(data, food, context, titleFont, bodyFont, palette, skin, ReportPosterStyle.EDITORIAL)
                RenderedPosterPreview(food, image, slicePreviewTiles(image))
            }
            preview = rendered
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }

    val selectedImage = preview?.takeIf { it.food == food }?.fullBitmap
    val enabled = selectedImage != null && !busy

    AppBottomSheet(onDismiss = onDismiss, scrollable = false) {
        // 顶栏：左侧标题 + 右上角紧凑食物换算切换胶囊（去掉关闭叉号）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "分享健康海报",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Box {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(scheme.primary.copy(alpha = 0.10f))
                        .border(0.75.dp, scheme.primary.copy(alpha = 0.24f), CircleShape)
                        .clickable { foodMenuOpen = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Image(painterResource(energyFoodIllustration(food)), null, Modifier.size(16.dp))
                    Text(
                        food.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(EaseIcons.KeyboardArrowDown, "切换食物单位", Modifier.size(15.dp), tint = scheme.primary)
                }
                EaseGlassDropdownMenu(
                    expanded = foodMenuOpen,
                    onDismissRequest = { foodMenuOpen = false }
                ) {
                    foods.forEachIndexed { idx, item ->
                        val active = idx == foodIndex
                        DropdownMenuItem(
                            text = {
                                Text(
                                    item.label,
                                    color = if (active) scheme.primary else scheme.onSurface,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            leadingIcon = {
                                Image(painterResource(energyFoodIllustration(item)), null, Modifier.size(20.dp))
                            },
                            trailingIcon = if (active) {
                                { Icon(EaseIcons.Check, null, Modifier.size(16.dp), tint = scheme.primary) }
                            } else null,
                            onClick = {
                                foodIndex = idx
                                foodMenuOpen = false
                            }
                        )
                    }
                }
            }
        }

        // 中部通栏直接纯净展示高清海报，无外框与多余描边（分片高画质采样避免长图纹理压缩变糊）
        Box(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter
        ) {
            val tiles = preview?.tiles
            when {
                !tiles.isNullOrEmpty() -> Column(modifier = Modifier.fillMaxWidth()) {
                    tiles.forEachIndexed { index, tile ->
                        Image(
                            bitmap = tile,
                            contentDescription = if (index == 0) "健康报告完整海报" else null,
                            contentScale = ContentScale.FillWidth,
                            filterQuality = FilterQuality.High,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                failed -> Text(
                    "海报未能生成，请关闭后重试",
                    modifier = Modifier.padding(vertical = 84.dp),
                    color = scheme.error
                )
                else -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 88.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EaseActivityDots(modifier = Modifier.size(32.dp))
                }
            }
        }

        HorizontalDivider(
            thickness = 0.6.dp,
            color = scheme.outlineVariant.copy(alpha = 0.28f)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            EaseSecondaryButton(
                onClick = {
                    selectedImage?.let { image ->
                        busy = true
                        scope.launch {
                            val saved = runCatching {
                                withContext(Dispatchers.IO) {
                                    saveReceiptToGallery(
                                        context = context,
                                        bitmap = image,
                                        filenameTag = "${data.title}-${DateUtils.today()}",
                                        filePrefix = "Ease_健康海报"
                                    )
                                }
                            }.getOrDefault(false)
                            busy = false
                            if (saved) EaseToast.showSuccess("已保存到相册")
                            else EaseToast.showError("保存失败 请检查相册权限")
                        }
                    }
                },
                enabled = enabled,
                modifier = Modifier.weight(1f)
            ) { Text("保存到相册") }

            EasePrimaryButton(
                label = "系统分享",
                onClick = {
                    selectedImage?.let { image ->
                        busy = true
                        scope.launch {
                            val file = withContext(Dispatchers.IO) {
                                PosterShare.writeToCache(context, image, "Ease-${data.title}-${DateUtils.today()}")
                            }
                            val ok = file != null && PosterShare.shareCached(context, file)
                            busy = false
                            if (!ok) EaseToast.showError("未找到可用的分享应用")
                        }
                    }
                },
                enabled = enabled,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
