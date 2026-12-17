package com.healthdiary.app.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.healthdiary.app.R
import com.healthdiary.app.ui.theme.MemberSkin
import com.healthdiary.app.ui.theme.MemberSkinSceneArtwork
import com.healthdiary.app.util.Format
import kotlin.math.PI
import kotlin.math.sin

@Composable
internal fun MemberSkinWeighingScene(
    skin: MemberSkin, weight: Float?, kind: WeightResponseKind, saved: Boolean, date: String
) {
    val colors = MaterialTheme.colorScheme
    val description = "${skin.label}陪你记录体重"
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(132.dp, 112.dp).semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
            MemberSkinSceneArtwork(skin, skin.scenes.scale, Modifier.size(112.dp))
        }
        EaseText(
            weight?.takeIf { it.isFinite() && it in 20f..350f }?.let { "${Format.weight(it)} kg" } ?: "—",
            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                .background(colors.primaryContainer.copy(alpha = .52f), RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold,
            color = colors.primary, translate = false
        )
    }
}
