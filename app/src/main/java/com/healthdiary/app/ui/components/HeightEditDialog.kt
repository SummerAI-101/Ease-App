package com.healthdiary.app.ui.components

import androidx.compose.foundation.text.KeyboardOptions
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType

/**
 * 身高入口与个人档案共用的对话框。
 *
 * ## 为什么必须共用
 *
 * 身高在本 App 里**只有一份数据**（`height_record` 表，`metrics.heightCm` 取最新一条；
 * 档案页保存时也是往同一张表插记录）。既然数据是一份，编辑入口就不能有两套长得不一样、
 * 行为也不一样的控件——那迟早会出现「在这边改完、那边看着没变」。
 *
 * ## 只有输入框 + 取消/保存
 *
 * 刻意**没有**日期选择器：身高是低频设置，写「今天」就够了（调用方传进来的保存逻辑负责）。
 * 原来的「记录身高」整卡带一个日期切换器，是把「设置身高」当成了「记录身高」。
 */
@Composable
fun HeightEditDialog(
    /** 当前身高（cm）。<= 0 表示还没设置过，输入框留空 */
    currentHeightCm: Float,
    onDismiss: () -> Unit,
    onSave: (Float) -> Unit
) {
    // 用当前值预填，用户改小数点比从头敲快。
    // key 用 currentHeightCm：外部值变了就重新预填（弹窗一般当场就关了，这是兜底）
    var input by remember(currentHeightCm) {
        mutableStateOf(if (currentHeightCm.isFinite() && currentHeightCm > 0f) currentHeightCm.toString().removeSuffix(".0") else "")
    }
    val value = input.toFloatOrNull()?.takeIf { it.isFinite() && it > 0f }

    EaseAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("修改身高") },
        text = {
            AppTextField(
                value = input,
                onValueChange = { s -> input = s.filter { c -> c.isDigit() || c == '.' } },
                placeholder = "身高 (cm)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    value?.let {
                        onSave(it)
                        // 身高填完就是「存好了」，这一下以前什么反馈都没有
                        EaseToast.showSuccess("已保存")
                    }
                    onDismiss()
                },
                enabled = value != null
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
