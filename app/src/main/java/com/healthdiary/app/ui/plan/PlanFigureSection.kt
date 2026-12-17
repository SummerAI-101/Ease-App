@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.healthdiary.app.ui.plan

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.healthdiary.app.data.PlanFigurePhotoStore
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.util.DailyAdvice
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.recommend.exerciseLevelFactor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.healthdiary.app.ui.theme.InputFieldShape

@Composable
internal fun PlanFigureSection(p: WeightLossPlan, owner: String, photoStore: PlanFigurePhotoStore,
    readOnly: Boolean, modifier: Modifier = Modifier,
    onSave: suspend (PlanFigureMetric, Float) -> Unit) {
    key(owner) { PlanFigureSectionContent(p,owner,photoStore,readOnly,modifier,onSave) }
}

@Composable
// The producer assigns value; the Compose lint detector misses this setter.
@android.annotation.SuppressLint("ProduceStateDoesNotAssignValue")
private fun PlanFigureSectionContent(p: WeightLossPlan, owner: String, photoStore: PlanFigurePhotoStore,
    readOnly: Boolean, modifier: Modifier,
    onSave: suspend (PlanFigureMetric, Float) -> Unit) {
    val scope = rememberCoroutineScope()
    val revision by photoStore.revision.collectAsStateWithLifecycle()
    val mode = remember(owner,revision) { photoStore.mode(owner) }
    val image by produceState<ImageBitmap?>(null,owner,revision) {
        value=withContext(Dispatchers.IO) { runCatching {
            if(mode=="custom") photoStore.decode(owner)?.asImageBitmap() else null
        }.getOrNull() }
    }
    var metric by remember { mutableStateOf<PlanFigureMetric?>(null) }
    var appearance by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(readOnly) { if(readOnly) {metric=null;appearance=false} }
    fun selectAppearance(choice: String) {
        if(readOnly || busy) return
        scope.launch {
            busy=true
            try {withContext(Dispatchers.IO) {photoStore.select(owner,choice)};appearance=false}
            catch(e: CancellationException) {throw e}
            catch(e: Exception) {EaseToast.showError("形象未保存 请重试")}
            finally {busy=false}
        }
    }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if(uri!=null && !readOnly && !busy) scope.launch {
            busy=true
            try {
                val saved=withContext(Dispatchers.IO) { photoStore.save(owner,uri) }
                if(saved) { appearance=false; EaseToast.showSuccess("已换成你的图片") }
                else EaseToast.showError("这张图片暂时无法使用 请换一张")
            } catch(e: CancellationException) { throw e }
            catch(e: Exception) { EaseToast.showError("图片未保存 请重试") }
            finally { busy=false }
        }
    }
    PlanFigureOverview(p,modifier,customImage=image,figureMode=mode,enabled=!readOnly && !busy,
        onMetricClick={metric=it},onImageClick={appearance=true})
    metric?.let { selected ->
        PlanFigureEditDialog(selected,p,busy,onDismiss={if(!busy) metric=null},onSave={value ->
            if(!readOnly && !busy) scope.launch {
                busy=true
                try { onSave(selected,value); metric=null; EaseToast.showSuccess("${selected.label}已更新") }
                catch(e: CancellationException) { throw e }
                catch(e: Exception) { EaseToast.showError(e.message ?: "保存失败，请重试") }
                finally { busy=false }
            }
        })
    }
    if(appearance) AppBottomSheet(onDismiss={if(!busy) appearance=false},scrollable=true) {
        SheetHeader("计划形象",{if(!busy) appearance=false})
        Column(Modifier.fillMaxWidth().padding(horizontal=20.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text("换成你喜欢的样子",style=MaterialTheme.typography.titleMedium)
            Text("轻点人物即可更换 透明背景的人物图片会更自然；普通照片也会完整显示",
                style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                listOf("auto" to "跟随档案","male" to "男生","female" to "女生").forEach { (choice,label) ->
                    EaseFilterChip(selected=mode==choice,enabled=!busy && !readOnly,onClick={selectAppearance(choice)},label={Text(label)})
                }
            }
            EasePrimaryButton(enabled=!busy,onClick={picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))},
                modifier=Modifier.fillMaxWidth()) { Text(if(busy) "正在保存图片…" else "从相册选择图片") }
            if(photoStore.exists(owner) && mode!="custom") TextButton(enabled=!busy && !readOnly,onClick={selectAppearance("custom")}) { Text("使用上次的自定义图片") }
            Text("图片只保存在本机 更换内置形象会保留你的自定义图片",style=MaterialTheme.typography.bodySmall,
                color=MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
internal fun PlanFigureEditDialog(metric: PlanFigureMetric,p: WeightLossPlan,busy: Boolean,
    onDismiss: () -> Unit,onSave: (Float) -> Unit) {
    var text by remember(metric) { mutableStateOf(if(metric==PlanFigureMetric.CURRENT_WEIGHT || metric==PlanFigureMetric.TARGET_WEIGHT)
        Format.weight(metric.value(p)) else metric.value(p).toInt().toString()) }
    var level by remember { mutableIntStateOf(p.levelSetting.let { if(it==1 || it==3) it else 0 }) }
    val value=if(metric==PlanFigureMetric.EXERCISE) level.toFloat() else text.toFloatOrNull()
    val error=metric.error(value,p)
    EaseAlertDialog(onDismissRequest={if(!busy) onDismiss()},title={Text("修改${metric.label}")},text={
        Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
            if(metric==PlanFigureMetric.EXERCISE) {
                Text("选择适合自己的运动强度",
                    style=MaterialTheme.typography.bodyMedium)
                listOf(1 to "轻松",0 to "适中",3 to "积极").forEach { (choice,label) ->
                    val kcal=(DailyAdvice.exerciseTargetKcal(p.actualDeficit)*exerciseLevelFactor(choice)).coerceIn(100f,700f)
                    EaseFilterChip(selected=level==choice,enabled=!busy,onClick={level=choice},
                        label={Text("$label · ${Format.kcal(kcal)} kcal / 天")})
                }
            } else {
                OutlinedTextField(value=text,onValueChange={text=it.take(8)},enabled=!busy,
                    label={Text(metric.label)},suffix={Text(metric.unit)},singleLine=true,
                    isError=error!=null,keyboardOptions=KeyboardOptions(keyboardType=if(metric==PlanFigureMetric.CURRENT_WEIGHT || metric==PlanFigureMetric.TARGET_WEIGHT) KeyboardType.Decimal else KeyboardType.Number),
                    colors=easeFieldColors(),modifier=Modifier.fillMaxWidth(), shape = InputFieldShape)
                if(error!=null) Text(error,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
                val explanation=when(metric) {
                    PlanFigureMetric.CURRENT_WEIGHT -> "保存为今天的体重记录，体重曲线也会更新。"
                    PlanFigureMetric.TARGET_WEIGHT -> "同时更新个人档案中的目标体重。"
                    PlanFigureMetric.INTAKE -> "与热量缺口联动。启用食谱当天，餐单摄入目标跟随食谱。"
                    PlanFigureMetric.DEFICIT -> "更新基础摄入和运动参考量。"
                    PlanFigureMetric.WEEKS -> "按你设定的周数更新计划参考完成日。"
                    else -> ""
                }
                Text(explanation,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    },confirmButton={TextButton(enabled=!busy && error==null,onClick={value?.let(onSave)}) {Text("保存")}},
        dismissButton={TextButton(enabled=!busy,onClick=onDismiss) {Text("取消")}})
}
