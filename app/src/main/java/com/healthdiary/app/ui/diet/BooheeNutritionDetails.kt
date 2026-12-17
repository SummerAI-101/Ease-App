package com.healthdiary.app.ui.diet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.healthdiary.app.data.nutrition.source.BooheeNutrient
import com.healthdiary.app.data.nutrition.source.UnifiedNutritionEngine
import com.healthdiary.app.ui.components.EaseIcon
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.util.Format
import java.math.BigDecimal
import java.math.RoundingMode

@Composable
internal fun FoodExtraNutrition(
    code: String?,
    grams: Float,
    engine: UnifiedNutritionEngine,
    prominent: Boolean = false
) {
    var nutrients by remember(code, engine) { mutableStateOf<List<BooheeNutrient>?>(null) }
    var loading by remember(code, engine) { mutableStateOf(code != null) }
    var retries by remember(code, engine) { mutableStateOf(0) }
    LaunchedEffect(code, engine, retries) {
        if (code != null) {
            loading = true
            nutrients = engine.booheeDetail(code)?.getOrNull()
            loading = false
        }
    }

    NutritionDetails(grams, nutrients, prominent, showMore = code != null, loading = loading) {
        if (nutrients == null && !loading) retries++
    }
}

@Composable
internal fun SavedFoodExtraNutrition(nutrients: List<BooheeNutrient>, grams: Float) {
    if (nutrients.isNotEmpty()) NutritionDetails(grams, nutrients, showMore = true)
}

@Composable
private fun NutritionDetails(
    grams: Float,
    nutrients: List<BooheeNutrient>?,
    prominent: Boolean = false,
    showMore: Boolean,
    loading: Boolean = false,
    onExpand: () -> Unit = {}
) {
    var expanded by remember(showMore) { mutableStateOf(false) }
    val portion = grams.takeIf { it.isFinite() && it > 0f }
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FoodNutrientRow(
            cells = keyNutrients.map { (label, names) ->
                val nutrient = nutrients?.firstOrNull { it.name in names }
                label to (portion?.let { nutrient?.forPortion(it) } ?: "—")
            },
            prominent = prominent
        )
        if (showMore) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp))
                    .background(colors.primary.copy(alpha = .08f))
                    .clickable(role = Role.Button) {
                        expanded = !expanded
                        if (expanded) onExpand()
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (expanded) "收起营养详情" else "更多营养素", Modifier.weight(1f),
                    style = type.labelLarge, color = colors.primary)
                Text("薄荷健康", style = type.labelSmall, color = colors.onSurfaceVariant)
                EaseIcon(if (expanded) EaseIcons.ExpandLess else EaseIcons.ExpandMore,
                    null, Modifier.size(18.dp), tint = colors.primary)
            }
        }
        if (expanded && showMore) {
            val sections = remember(nutrients) {
                nutrients?.mapNotNull { row -> sectionOf(row.name)?.let { it to row } }
                    ?.groupBy({ it.first }, { it.second })
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                when {
                    loading -> Text("正在查询薄荷健康…", style = type.bodySmall, color = colors.onSurfaceVariant)
                    sections == null -> Text("暂时无法查询薄荷健康 收起后可重新查询", style = type.bodySmall, color = colors.onSurfaceVariant)
                    sections.isEmpty() -> Text("薄荷健康未提供更多营养数据", style = type.bodySmall, color = colors.onSurfaceVariant)
                    portion == null -> Text("填写份量后显示营养数据", style = type.bodySmall, color = colors.onSurfaceVariant)
                    else -> {
                        Text("按 ${Format.grams(portion)} 克换算", style = type.labelSmall, color = colors.onSurfaceVariant)
                        NutrientSection.entries.forEach { section ->
                            val nutrients = sections[section].orEmpty()
                            if (nutrients.isNotEmpty()) {
                                Text(section.label, style = type.labelLarge, modifier = Modifier.padding(top = 6.dp))
                                nutrients.forEach { nutrient ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Text(nutrient.name, Modifier.weight(1f), style = type.bodySmall, color = colors.onSurfaceVariant)
                                        Text(nutrient.forPortion(portion), style = type.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun FoodNutrientRow(
    cells: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
    prominent: Boolean = false
) {
    val type = MaterialTheme.typography
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        cells.forEach { (label, value) ->
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(label, style = type.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Text(value, fontSize = if (prominent) 20.sp else 15.sp,
                    fontWeight = if (prominent) FontWeight.SemiBold else FontWeight.Medium,
                    textAlign = TextAlign.Center)
            }
        }
    }
}

private val keyNutrients = listOf(
    "膳食纤维" to setOf("膳食纤维", "总膳食纤维", "纤维素", "纤维"),
    "钠" to setOf("钠"),
    "钙" to setOf("钙")
)

private enum class NutrientSection(val label: String) {
    VITAMINS("维生素"),
    MINERALS("矿物质"),
    OTHER("其他营养素")
}

private val mainNutrients = setOf("热量", "能量", "卡路里", "蛋白质", "碳水", "碳水化合物", "总碳水化合物", "脂肪", "总脂肪")
private val vitaminAliases = setOf("叶酸", "生物素", "烟酸", "烟碱酸", "硫胺素", "核黄素", "泛酸", "抗坏血酸", "视黄醇", "胡萝卜素", "β-胡萝卜素")
private val minerals = setOf("钠", "钾", "钙", "镁", "磷", "铁", "锌", "铜", "锰", "硒", "碘", "铬", "钼", "氯", "氟")

private fun sectionOf(name: String): NutrientSection? = when {
    name in mainNutrients -> null
    name.startsWith("维生素") || name in vitaminAliases -> NutrientSection.VITAMINS
    name in minerals -> NutrientSection.MINERALS
    else -> NutrientSection.OTHER
}

private fun BooheeNutrient.forPortion(grams: Float): String {
    val amount = BigDecimal.valueOf(value) * BigDecimal.valueOf(grams.toDouble()).movePointLeft(2)
    val rounded = amount.setScale(3, RoundingMode.HALF_UP)
    val display = if (amount.signum() > 0 && rounded.signum() == 0) "<0.001" else rounded.stripTrailingZeros().toPlainString()
    return "$display $unit"
}

