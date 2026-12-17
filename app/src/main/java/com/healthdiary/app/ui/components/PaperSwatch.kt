package com.healthdiary.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.theme.BgTexture
import com.healthdiary.app.ui.theme.PaperGrainInk
import com.healthdiary.app.ui.theme.PaperStrength
import com.healthdiary.app.ui.theme.renderTexturePreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun PaperSwatch(texture: BgTexture, selected: Boolean, modifier: Modifier = Modifier,
    strength: PaperStrength = PaperStrength.STANDARD, onClick: () -> Unit) {
    @Suppress("ProduceStateDoesNotAssignValue")
    val bitmap by produceState<ImageBitmap?>(null, texture, strength) {
        value = if (texture.isPaper) withContext(Dispatchers.Default) {
            renderTexturePreview(texture, PaperGrainInk, 256, strength)
        } else null
    }
    val colors = MaterialTheme.colorScheme
    val outer = RoundedCornerShape(14.dp)
    val sample = RoundedCornerShape(9.dp)
    Column(
        modifier.clip(outer).background(if (selected) colors.primaryContainer.copy(alpha = .56f) else colors.surface)
            .border(1.dp, if (selected) colors.primary else colors.outlineVariant.copy(alpha = .45f), outer)
            .selectable(selected, role = Role.RadioButton, onClick = onClick).padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.fillMaxWidth().height(52.dp).clip(sample).background(texture.paperColor)
            .border(1.dp, colors.outlineVariant.copy(alpha = .4f), sample)) {
            bitmap?.let { Image(it, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop) }
            if (selected) Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(18.dp)
                .background(colors.primary, CircleShape), contentAlignment = Alignment.Center) {
                Icon(EaseIcons.Check, null, Modifier.size(12.dp), tint = colors.onPrimary)
            }
        }
        EaseText(if (texture.isPaper) texture.label else "无纹理", Modifier.align(Alignment.CenterHorizontally).padding(bottom = 2.dp),
            style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (selected) colors.primary else colors.onSurface)
    }
}
