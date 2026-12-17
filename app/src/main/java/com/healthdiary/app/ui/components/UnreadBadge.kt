package com.healthdiary.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 全 App **唯一的数字角标**（计数徽章）。
 *
 * ## 为什么要有它
 *
 * 2026-10-11 之前，各处的数字角标是**各写各的**，而且写法几乎都长这样：
 *
 * ```
 * Box(Modifier.size(13.dp).clip(CircleShape)) { Text("9+", fontSize = 6.sp) }
 * ```
 *
 * ——**固定尺寸的容器 + 一句"塞不下就把字号压小"**。这是「数字被裁切」的结构性原因：
 * 字号是压到能塞进 13dp 圆为止的，只要用户把系统字体调大一档（或者两位数），
 * 文字就顶出容器被裁掉一截；而且 `Text` 默认带字体上下留白（`includeFontPadding`），
 * 竖直方向本来就不是居中的，视觉上会偏下。
 *
 * 这个组件的规则是**反过来**的：**容器迁就文字**，不是文字迁就容器。
 *
 * ## 三条硬规则
 *
 * 1. **单位数 = 正圆，两位数及以上自动加宽成胶囊**。宽度由 `defaultMinSize(minWidth)`
 *    打底、再被「文字宽 + 左右留白」撑开 —— 所以「7」和「12」不会是一样宽的两块，
 *    但「7」一定是个圆。
 * 2. **永远水平 + 垂直居中**。`includeFontPadding = false` 关掉字体的上下留白，
 *    `lineHeight` 贴着 `fontSize`，`contentAlignment = Center` 再居中一次 ——
 *    这三点缺一个，数字看起来就会偏上或偏下。
 * 3. **不靠缩字号解决问题**。这里的字号是**参数**（默认 11sp），不会因为数字变长而变小。
 *    空间不够时是容器变大，不是字变小。
 *
 * ## 跟随系统字体缩放
 *
 * [minSize] 和左右留白都乘了 `LocalDensity.fontScale`：用户把系统字体调大时，
 * 圆的直径、胶囊的长度、里面的字**一起变大**，比例不变。这是「两位数自动扩展宽度」
 * 之外的另一半 —— 不然字号大了照样会顶出去。
 *
 * ## 换行 / 截断
 *
 * `maxLines = 1` + `softWrap = false`：数字永远不会折成两行。
 * 超过 [maxCount] 显示 `99+`（默认），三位数会把胶囊撑得很宽，而具体是 137 还是 138 没人关心。
 *
 * @param count ≤ 0 时**整个不渲染**，调用方不用自己判空
 * @param minSize 单位数时的直径基准（会乘系统字体缩放）
 * @param fontSize 数字字号。**想让它更小是调这里，不是让它在挤的时候自动变小**
 */
@Composable
fun CountBadge(
    count: Int,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    minSize: Dp = 18.dp,
    fontSize: TextUnit = 11.sp,
    maxCount: Int = 99
) {
    if (count <= 0) return
    val text = if (count > maxCount) "$maxCount+" else count.toString()

    val density = LocalDensity.current
    // 容器和留白都跟着系统字体缩放走，见 KDoc 的「跟随系统字体缩放」
    val scaledMin = minSize * density.fontScale
    // 左右留白按字号算（11sp → 约 5dp），这样单字符 + 两倍留白 ≈ 圆的直径
    val hPad = with(density) { (fontSize * 0.45f).toDp() }

    val style = remember(fontSize) {
        TextStyle(
            fontSize = fontSize,
            // 行高贴着字号。给默认行高（约 1.4 倍）的话，文字上下会多出半行空白，
            // 容器被顶高、数字看起来就不在正中
            lineHeight = fontSize * 1.1f,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            // ⚠️ 关掉字体的上下留白。Compose 默认会按字体行框给文字留白，
            // 那段留白上下不等，是「数字看着偏下」的另一个成因
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        )
    }

    Box(
        modifier
            // ⚠️ 是 **defaultMinSize** 不是 `size()`：前者是下限，内容大了容器跟着长；
            // 后者是定死，内容大了就被裁 —— 两个字面量长得很像，后果完全相反
            .defaultMinSize(minWidth = scaledMin, minHeight = scaledMin)
            .clip(CircleShape)
            .background(containerColor)
            .padding(horizontal = hPad),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = style,
            color = contentColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * 未读数字的小胶囊。**只是 [CountBadge] 的一层语义包装**，外观完全一致。
 *
 * 它原来是这个文件里唯一的实现，2026-10-11 把「怎么画一个不裁切的数字角标」抽成了
 * [CountBadge] 之后，这里就只剩「未读用什么颜色」这一件事。
 *
 * 全站目前只有「我的搭子」用它（别人给你加油了），所以刻意做得很小、很轻。
 * 用**主题色**而不是红色：这个 App 从头到尾没有用红色表示「有新内容」，
 * 红色在这套配色里是「错误/危险」（`colorScheme.error`），
 * 用它做未读会让用户以为出了什么问题。
 */
@Composable
fun UnreadBadge(count: Int, modifier: Modifier = Modifier) {
    CountBadge(count = count, modifier = modifier)
}
