package com.healthdiary.app.ui.diet

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.AppChip
import com.healthdiary.app.ui.components.ChipStyle
import com.healthdiary.app.ui.components.WheelNumberPicker
import com.healthdiary.app.util.Format

/** 克重滚轮的上下界。1g 起（0g 没有意义），上限沿用原来那个 2000——大套餐够得着 */
val GramRange = 1..2000

/** 预设档位。和「拍照识别」页保持同一组，两处点出来的数字应该是一样的 */
val GramPresets = listOf(50, 100, 150, 250)

/**
 * 克重选择区：预设胶囊 + 数字滚轮。**当前值只在滚轮中心显示一处**。
 *
 * ## 只有两个入口，职责不重叠
 *
 * 预设胶囊管"常见值"（一片面包大概 100g，一下点完），滚轮管"任意值"。
 * 之前这里还叠过 ＋/− 步进和顶部大字标题，都删了：
 * ＋/− 和滚轮改的是同一个数、标题和滚轮中心显示的是同一个数，
 * 两处做同一件事的结果是用户先要花一秒判断"我该看/点哪个"，
 * 然后发现都一样——那一秒是白花的，界面还为此多占将近一百 dp 的高度。
 *
 * ## 精确到 1g 的入口在滚轮中心那个数字上
 *
 * 点一下中心的大数字，它就变成输入框，直接敲。这条不能省：
 * 滚轮量程 1~2000，从 100 甩到 873 要甩十几下。
 */
@Composable
fun GramPicker(
    grams: Float,
    onGramsChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    range: IntRange = GramRange
) {
    val clamped = grams.toInt().coerceIn(range.first, range.last)

    Column(modifier.fillMaxWidth()) {
        // ---- 预设胶囊：选中=实心主题蓝白字，未选中=透明底+浅灰描边 ----
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GramPresets.forEach { preset ->
                AppChip(
                    label = "${Format.grams(preset.toFloat())}g",
                    // 按整克比：grams 是 Float，可能带着 137.0 这种小数尾巴，
                    // 直接 == 比较在浮点下迟早出一次「明明点的是 100 却没亮」
                    selected = clamped == preset,
                    onClick = { onGramsChange(preset.toFloat()) },
                    style = ChipStyle.Solid
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // ---- 滚轮：透明底 + 1dp 浅灰描边圈出范围，不铺灰块 ----
        //
        // 容器只比中心那个大数字高一点点：上下各留一行陪衬（3 行 × 34dp = 102dp），
        // 不是之前那种把弹窗顶掉一半的大框
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                .padding(vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            WheelNumberPicker(
                value = clamped,
                onValueChange = { onGramsChange(it.toFloat()) },
                range = range,
                accent = MaterialTheme.colorScheme.primary,
                suffix = "g",
                // 点中心那个大数字 → 变成输入框，精确到 1g 的唯一入口
                editable = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
