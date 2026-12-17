package com.healthdiary.app.ui.collage

import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap

data class CanvasHistory(val first: List<CollageItem>, val second: CollageBg, val aspect: Float, val template: String)

enum class ItemType { STICKER, TEXT, SHAPE }

/** 拼贴元素：统一模型，变换字段用 state 支撑（graphicsLayer 高效读取，不触发整树重组） */
class CollageItem(
    val id: String,
    val type: ItemType,
    val imageUri: String? = null
) {
    var animatePlacement = false // transient; restored drafts never replay insertion
    var offsetX by mutableFloatStateOf(0f)
    var offsetY by mutableFloatStateOf(0f)
    var scale by mutableFloatStateOf(1f)
    var rotation by mutableFloatStateOf(0f)
    var price by mutableStateOf<String?>(null)
    var text by mutableStateOf("")
    var fontSize by mutableFloatStateOf(24f)
    var textColor by mutableLongStateOf(0xFF000000L)
    var fontWeight by mutableIntStateOf(400)
    var italic by mutableStateOf(false)
    var arcRadius by mutableFloatStateOf(0f)
    var linkedId by mutableStateOf("")
    var doodlePoints by mutableStateOf<List<androidx.compose.ui.geometry.Offset>>(emptyList())
    var brushWidth by mutableFloatStateOf(4f)
    var brushStyle by mutableStateOf("solid")
    var shapeKind by mutableStateOf("ring")
    var artWidth by mutableFloatStateOf(80f)
    var artHeight by mutableFloatStateOf(80f)
    var arrowDx by mutableFloatStateOf(0f)
    var arrowDy by mutableFloatStateOf(0f)
    var fontId by mutableStateOf("legacy")
    var letterSpacing by mutableFloatStateOf(0f)
    var lineSpacing by mutableFloatStateOf(1f)
    var textOpacity by mutableFloatStateOf(1f)
    var textAlignIndex by mutableIntStateOf(1)
    var fontFamilyIndex by mutableIntStateOf(0)
    var textShape by mutableIntStateOf(0)
    var textEffect by mutableIntStateOf(0)
}

/** 拼贴画布背景：纯色 / 图片 */
sealed class CollageBg {
    data class Solid(val color: Long) : CollageBg()
    data class Image(val bitmap: ImageBitmap) : CollageBg()
    data class Paper(val texture: String) : CollageBg()
}

internal fun CollageItem.snapshotCopy(newId: String = id) = CollageItem(newId, type, imageUri).also { copy ->
    copy.offsetX = offsetX; copy.offsetY = offsetY; copy.scale = scale; copy.rotation = rotation
    copy.doodlePoints = doodlePoints.toList(); copy.brushWidth = brushWidth; copy.brushStyle = brushStyle
    copy.price = price; copy.text = text; copy.fontSize = fontSize; copy.textColor = textColor
    copy.fontWeight = fontWeight; copy.italic = italic; copy.fontFamilyIndex = fontFamilyIndex
    copy.arcRadius = arcRadius; copy.linkedId = linkedId; copy.shapeKind = shapeKind; copy.artWidth = artWidth; copy.artHeight = artHeight; copy.arrowDx = arrowDx; copy.arrowDy = arrowDy
    copy.fontId = fontId; copy.letterSpacing = letterSpacing; copy.lineSpacing = lineSpacing; copy.textOpacity = textOpacity; copy.textAlignIndex = textAlignIndex
    copy.textShape = textShape; copy.textEffect = textEffect
}
