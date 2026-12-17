package com.healthdiary.app.ui.plan

import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.R
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.util.Format

/** Open page layout: small editable annotations surround the full-body image without a panel. */
@Composable
internal fun PlanFigureOverview(p: WeightLossPlan, modifier: Modifier = Modifier,
    customImage: ImageBitmap? = null, figureMode: String = "auto", enabled: Boolean = true,
    onMetricClick: (PlanFigureMetric) -> Unit = {}, onImageClick: () -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    val stageHeight = (320f * LocalDensity.current.fontScale.coerceAtLeast(1f)).dp
    val female = figureMode == "female" || (figureMode !in listOf("male","female") && p.gender == "女")
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
            Canvas(Modifier.fillMaxWidth().height(stageHeight)) {
                val stroke = colors.onSurfaceVariant.copy(alpha = .24f)
                val ys = listOf(.22f,.51f,.80f)
                ys.forEach { y ->
                    val leftY = size.height*y
                    val rightY = size.height*(y-.035f)
                    drawLine(stroke,Offset(size.width*.25f,leftY),Offset(size.width*.32f,leftY),1.dp.toPx())
                    drawLine(stroke,Offset(size.width*.68f,rightY),Offset(size.width*.75f,rightY),1.dp.toPx())
                    drawCircle(colors.primary.copy(alpha=.35f),2.dp.toPx(),Offset(size.width*.32f,leftY))
                    drawCircle(colors.primary.copy(alpha=.35f),2.dp.toPx(),Offset(size.width*.68f,rightY))
                }
            }
            Row(Modifier.fillMaxWidth().height(stageHeight).padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(.30f).fillMaxHeight().padding(top=26.dp,bottom=10.dp),
                    verticalArrangement = Arrangement.SpaceEvenly) {
                    FigureMetric(PlanFigureMetric.CURRENT_WEIGHT, Format.weight(p.currentWeight), enabled=enabled, onClick=onMetricClick)
                    FigureMetric(PlanFigureMetric.INTAKE, Format.kcal(p.targetIntake), enabled=enabled, onClick=onMetricClick)
                    FigureMetric(PlanFigureMetric.DEFICIT, p.actualDeficit.toString(), enabled=enabled, onClick=onMetricClick)
                }
                val pictureModifier = Modifier.weight(.40f).fillMaxHeight().padding(horizontal=4.dp)
                    .clickable(enabled=enabled,role=Role.Button,onClickLabel="更换计划形象",onClick=onImageClick)
                if(customImage != null && figureMode == "custom") {
                    Image(customImage,"自定义计划形象",pictureModifier,contentScale=ContentScale.Fit)
                } else {
                    Image(painterResource(if(female) R.drawable.plan_figure_female_v211 else R.drawable.plan_figure_male_v211),
                        contentDescription=if(female) "女性健身形象示意" else "男性健身形象示意",
                        modifier=pictureModifier,contentScale=ContentScale.Fit)
                }
                Column(Modifier.weight(.30f).fillMaxHeight().padding(top=0.dp,bottom=34.dp),
                    verticalArrangement = Arrangement.SpaceEvenly) {
                    FigureMetric(PlanFigureMetric.TARGET_WEIGHT, Format.weight(p.targetWeight), highlight=true, right=true, enabled=enabled,onClick=onMetricClick)
                    FigureMetric(PlanFigureMetric.WEEKS, if(p.weeks>0) p.weeks.toString() else "保持", right=true, enabled=enabled,onClick=onMetricClick)
                    FigureMetric(PlanFigureMetric.EXERCISE, Format.kcal(p.exerciseTarget), right=true, enabled=enabled,onClick=onMetricClick)
                }
            }
        }
        Text(if(enabled) "轻点人物 · 更换自己的图片" else "计划形象", fontSize=11.sp,
            color=colors.primary,modifier=Modifier.clickable(enabled=enabled,role=Role.Button,onClick=onImageClick)
                .padding(horizontal=12.dp,vertical=8.dp))
        p.targetEndLabel?.let {
            Text("计划参考完成日 $it", fontSize = 11.sp, color = colors.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun FigureMetric(metric: PlanFigureMetric, value: String, highlight: Boolean = false,
    right: Boolean = false, enabled: Boolean, onClick: (PlanFigureMetric) -> Unit) {
    val align = if(right) Alignment.End else Alignment.Start
    val textAlign = if(right) TextAlign.End else TextAlign.Start
    Column(Modifier.fillMaxWidth().semantics { contentDescription="修改${metric.label}" }
        .clickable(enabled=enabled,role=Role.Button,onClick={onClick(metric)}).padding(vertical=6.dp), horizontalAlignment=align,
        verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(metric.label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign=textAlign)
        Text(value, fontSize = if (highlight) 25.sp else 20.sp, fontWeight = FontWeight.SemiBold,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            textAlign=textAlign)
        Text(if(metric==PlanFigureMetric.WEEKS && value=="保持") "当前目标" else metric.unit,
            fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign=textAlign)
    }
}
