package com.healthdiary.app.ui.collage

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.PaperSwatch
import com.healthdiary.app.ui.fonts.FontChoice
import com.healthdiary.app.ui.theme.BgTexture

@Composable
internal fun BackgroundTools(current: CollageBg, onSolid: (Long) -> Unit, onPaper: (String) -> Unit, onPhoto: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(when (current) {
        is CollageBg.Solid -> 0
        is CollageBg.Paper -> 1
        is CollageBg.Image -> 2
    }) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row { listOf("纯色", "纸张", "图片").forEachIndexed { index, title -> FontChoice(title, tab == index, appearance = com.healthdiary.app.ui.fonts.ChoiceAppearance.TEXT) { tab = index } } }
        when (tab) {
            0 -> FlowColors(EditorColors, (current as? CollageBg.Solid)?.color, onSolid)
            1 -> Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BgTexture.entries.filter { it.isPaper }.forEach { texture ->
                    PaperSwatch(texture, (current as? CollageBg.Paper)?.texture == texture.id, Modifier.width(84.dp)) {
                        onPaper(texture.id)
                    }
                }
            }
            2 -> {
                TextButton(onPhoto) { Text("从相册选择背景") }
                if (current is CollageBg.Image) Image(current.bitmap, "当前背景", Modifier.fillMaxWidth().height(100.dp), contentScale = ContentScale.Crop)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowColors(colors: List<Long>, selected: Long?, onPick: (Long) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        colors.forEach { color -> Box(Modifier.size(48.dp).padding(4.dp).clip(RoundedCornerShape(12.dp)).background(Color(color))
            .border(if (color == selected) 3.dp else .5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
            .clickable { onPick(color) }) }
    }
}

