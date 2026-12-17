package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.theme.LocalDarkTheme

private data class AnalysisSectionBlock(
    val heading: String?,
    val lines: List<String>
)

private fun splitAnalysisSections(text: String): List<AnalysisSectionBlock> {
    val rawLines = text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
    val blocks = mutableListOf<AnalysisSectionBlock>()
    var currentHeading: String? = null
    val currentLines = mutableListOf<String>()
    fun flush() {
        if (currentHeading != null || currentLines.isNotEmpty()) {
            blocks += AnalysisSectionBlock(currentHeading, currentLines.toList())
            currentLines.clear()
        }
    }
    for (line in rawLines) {
        if (line.startsWith("【") && line.endsWith("】") && line.length <= 14) {
            flush()
            currentHeading = line.removePrefix("【").removeSuffix("】")
        } else {
            currentLines += line
        }
    }
    flush()
    return blocks
}

/**
 * 报表/周报共用的深度 AI 分析卡（支持「过去回顾 / 现在怎么样 / 未来怎么做」结构化分段）。
 */
@Composable
fun AiAnalysisCard(
    title: String,
    aiText: String?,
    aiBusy: Boolean,
    aiNote: String?,
    fallbackLines: List<String>,
    onAnalyze: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    SoftCard(tone = CardTone.Blue, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(title, modifier = Modifier.weight(1f))
            if (aiBusy) {
                EaseActivityDots(modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
            }
            TextButton(onClick = onAnalyze, enabled = !aiBusy) {
                Icon(
                    EaseIcons.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(if (aiText == null) "AI 深度分析" else "重新分析")
            }
        }
        Spacer(Modifier.height(6.dp))

        if (aiText != null) {
            aiNote?.let { note ->
                Text(
                    "$note（以下仍是上一次的结果）",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.error
                )
                Spacer(Modifier.height(6.dp))
            }
            val sections = splitAnalysisSections(aiText)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                sections.forEach { block ->
                    if (block.heading != null) {
                        val accent = when {
                            "未来" in block.heading -> if (dark) Color(0xFF68C49A) else Color(0xFF2E9A62)
                            "现在" in block.heading -> colors.primary
                            else -> colors.onSurfaceVariant
                        }
                        val tint = accent.copy(alpha = if (dark) .13f else .075f)
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(tint)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    Modifier
                                        .size(width = 4.dp, height = 14.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(accent)
                                )
                                Text(
                                    block.heading,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                            }
                            block.lines.forEach { line ->
                                Text(
                                    "· $line",
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                    color = colors.onSurface
                                )
                            }
                        }
                    } else {
                        block.lines.forEach { line ->
                            Text(
                                "· $line",
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                color = colors.onSurface
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "AI 深度分析（过去 · 现在 · 未来）· 仅供参考",
                style = MaterialTheme.typography.labelSmall,
                color = colors.outline
            )
        } else {
            if (aiBusy) {
                Text(
                    "小易正在结合你的时段数据生成「过去 · 现在 · 未来」深度报告…",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.primary
                )
                Spacer(Modifier.height(8.dp))
            }
            fallbackLines.forEach { line ->
                Text("· $line", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
            }
            aiNote?.let { note ->
                Text(
                    note,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.error
                )
            }
        }
    }
}
