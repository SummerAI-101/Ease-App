package com.healthdiary.app.ui.legal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.components.EaseLazyColumn
import com.healthdiary.app.ui.components.EaseText

private val sectionNumber = Regex("^(?:[一二三四五六七八九十]+、|[A-Z]\\. )")
private val subsectionNumber = Regex("^\\d+\\. ")

private data class LegalBlock(val kind: Kind, val text: String) {
    enum class Kind { TITLE, DATE, SECTION, SUBSECTION, BULLET, PARAGRAPH }
}

private fun parseLegalDocument(document: String): List<LegalBlock> = buildList {
    val lines = document.lines()
    lines.forEachIndexed { index, raw ->
        val line = raw.trim()
        if (line.isEmpty()) return@forEachIndexed
        val kind = when {
            index == 0 -> LegalBlock.Kind.TITLE
            line.startsWith("更新及生效日期：") || line.startsWith("Last updated and effective:") -> LegalBlock.Kind.DATE
            sectionNumber.containsMatchIn(line) || line.endsWith("补充说明") -> LegalBlock.Kind.SECTION
            subsectionNumber.containsMatchIn(line) -> LegalBlock.Kind.SUBSECTION
            line.startsWith("- ") -> LegalBlock.Kind.BULLET
            else -> LegalBlock.Kind.PARAGRAPH
        }
        val previous = lastOrNull()
        if (kind == LegalBlock.Kind.PARAGRAPH && previous != null &&
            (previous.kind == LegalBlock.Kind.PARAGRAPH || previous.kind == LegalBlock.Kind.BULLET) &&
            lines[index - 1].isNotBlank() &&
            (raw.startsWith(' ') || previous.text.lastOrNull() !in listOf('。', '！', '？', '：', '；'))) {
            val separator = if (previous.text.last().isLetterOrDigit() && previous.text.last().code < 128 &&
                line.first().code < 128) " " else ""
            this[lastIndex] = previous.copy(text = previous.text + separator + line)
        } else {
            add(LegalBlock(kind, if (kind == LegalBlock.Kind.BULLET) line.removePrefix("- ") else line))
        }
    }
}

@Composable
internal fun LegalDocument(document: String) {
    val blocks = remember(document) { parseLegalDocument(document) }
    val colors = MaterialTheme.colorScheme
    val mainTitle = blocks.firstOrNull { it.kind == LegalBlock.Kind.TITLE }
    val effectiveDate = blocks.firstOrNull { it.kind == LegalBlock.Kind.DATE }
    Box(Modifier.fillMaxSize().navigationBarsPadding(), contentAlignment = Alignment.TopCenter) {
        key(document) {
            EaseLazyColumn(
                modifier = Modifier.widthIn(max = 656.dp).fillMaxSize(),
                contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 16.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column(
                        Modifier.fillMaxWidth()
                            .background(colors.primaryContainer.copy(alpha = .54f), RoundedCornerShape(22.dp))
                            .padding(horizontal = 18.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        mainTitle?.let {
                            EaseText(it.text, Modifier.semantics { heading() },
                                style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold,
                                color = colors.onPrimaryContainer, translate = false)
                        }
                        effectiveDate?.let {
                            EaseText(it.text, style = MaterialTheme.typography.bodySmall,
                                color = colors.onPrimaryContainer, translate = false)
                        }
                    }
                }
                blocks.filterNot { it.kind == LegalBlock.Kind.TITLE || it.kind == LegalBlock.Kind.DATE }.forEach { block ->
                    item {
                        when (block.kind) {
                            LegalBlock.Kind.SECTION -> Column(Modifier.padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                HorizontalDivider(color = colors.outlineVariant)
                                EaseText(block.text, Modifier.semantics { heading() },
                                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, lineHeight = 27.sp),
                                    fontWeight = FontWeight.SemiBold, color = colors.onSurface, translate = false)
                            }
                            LegalBlock.Kind.SUBSECTION -> EaseText(block.text,
                                Modifier.padding(top = 6.dp).semantics { heading() },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold, color = colors.primary, translate = false)
                            LegalBlock.Kind.BULLET -> Row(Modifier.padding(start = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                EaseText("•", style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 26.sp),
                                    color = colors.primary)
                                LegalParagraph(block.text, Modifier.weight(1f))
                            }
                            else -> LegalParagraph(block.text)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegalParagraph(text: String, modifier: Modifier = Modifier) {
    EaseText(text, modifier, style = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 15.sp, lineHeight = 26.sp, lineBreak = LineBreak.Paragraph),
        color = MaterialTheme.colorScheme.onSurface, translate = false)
}
