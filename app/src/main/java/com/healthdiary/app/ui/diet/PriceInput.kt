package com.healthdiary.app.ui.diet

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import com.healthdiary.app.ui.components.EaseLazyRow as LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.healthdiary.app.data.entity.ExpenseCategories
import com.healthdiary.app.ui.components.AppChip
import com.healthdiary.app.ui.components.AppTextField
import com.healthdiary.app.ui.components.ChipStyle
import kotlinx.coroutines.delay

/**
 * 可选花费金额输入过滤：仅保留数字与**单个**小数点。
 *
 * ⚠️ 原来写的是 `substringBefore('.') + "." + substringAfter('.')`，那个只保证
 * 「第一个点还在最前面」，**第二个点之后的字符串原样接了回来**——
 * 输入「11.628.50」会原封不动留下来，`toDoubleOrNull()` 解析成 null，
 * 用户明明填了钱、写库时却被静默丢掉（还看不出为什么）。
 * 现在把第一个点之后的所有点全部剔除。
 */
fun priceInputFilter(raw: String): String {
    val digits = raw.filter { it.isDigit() || it == '.' }
    val first = digits.indexOf('.')
    if (first < 0) return digits
    return digits.substring(0, first + 1) + digits.substring(first + 1).filter { it.isDigit() }
}

/** 未填分类时按餐次默认：加餐→零食，其余→正餐（与「文字录入」一致） */
fun defaultExpenseCategory(mealType: String, foodCategory: String? = null): String = when {
    // 食物自己的类目优先：一杯奶茶不管什么时候喝都是「饮品」，
    // 按餐次判会给它记成「正餐」，月度饼图里那一格就错了
    foodCategory == "饮品" -> "饮品"
    foodCategory == "零食" || foodCategory == "坚果" -> "零食"
    mealType == "snack" -> "零食"
    else -> "正餐"
}

/**
 * 可选「花费 + 分类」录入区：金额留空表示未填；
 * 分类为单选项，默认 chips 传 ExpenseCategories。
 *
 * ## 两个控件都换成了全 App 统一的那套
 *
 * - 金额框用 [AppTextField]（和运动记录弹层、登录页是同一个组件）：浅灰填充、
 *   胶囊圆角、**聚焦时才描主题蓝边**。原来是 `OutlinedTextField`，
 *   一条常驻的细线边框，夹在这排控件里又硬又旧。
 * - 分类用 [AppChip] 的 [ChipStyle.Soft]：选中浅蓝底蓝字、未选中浅灰底灰字。
 *   原来是 `FilterChip` + **1.5dp 主色粗描边 + 2dp 投影**——那圈"发光边框"
 *   在浅色主题下看着就是脏，而且和克重预设的胶囊不是同一套语言。
 */
@Composable
fun PriceInput(
    priceText: String,
    onPriceChange: (String) -> Unit,
    category: String,
    onCategoryChange: (String) -> Unit,
    categories: List<String> = ExpenseCategories,
    label: String = "花费（可选 · 元）",
    modifier: Modifier = Modifier,
    /**
     * 传了才会在 chip 末尾追加「+ 自定义」入口。
     * **不传 = 与以前完全一致**，饮食页那几处调用方不受任何影响。
     */
    onAddCustom: (() -> Unit)? = null,
    /** 点某个自定义分类右侧的「⋯」（只有 [editableCategories] 里的名字会出现这个入口） */
    onEditCategory: ((String) -> Unit)? = null,
    /** 允许长按编辑/删除的分类名——只放**自定义**那些；预置分类不在里面，免得被误删 */
    editableCategories: Set<String> = emptySet(),
    /** 打开时自动聚焦并弹数字键盘 */
    autoFocus: Boolean = false,
    /**
     * 分类那一排上方的小标题（如「分类」）。null = 不显示 ——
     * 默认就是 null，所以另外 4 个调用方一行都不用改。
     */
    categoryLabel: String? = null
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    if (autoFocus) {
        // 等一帧再请求焦点：弹窗刚组合时焦点系统还没就绪，直接 requestFocus 会落空
        LaunchedEffect(Unit) {
            delay(180)
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }

    // 金额位数那套「字越大」的动态字号去掉了：它和 AppTextField 的统一字号打架，
    // 而且输入过程中字号跳变会让光标跟着抖。金额框现在是"和其它输入框长得一样"。
    AppTextField(
        value = priceText,
        onValueChange = { onPriceChange(priceInputFilter(it)) },
        placeholder = label,
        // 用图标而不是打个「¥」字：图标跟着 onSurfaceVariant 走，
        // 换主题、换深浅色都不会剩一个颜色不对的文字符号
        leadingIcon = EaseIcons.Payments,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
            .fillMaxWidth()
            .then(if (autoFocus) Modifier.focusRequester(focusRequester) else Modifier)
    )
    Spacer(Modifier.height(10.dp))
    if (categoryLabel != null) {
        Text(
            categoryLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(categories) { c ->
            val editable = onEditCategory != null && c in editableCategories
            AppChip(
                label = c,
                selected = category == c,
                onClick = { onCategoryChange(c) },
                style = ChipStyle.Soft,
                // 编辑/删除入口做成胶囊内的一个「⋯」。它比胶囊本身更靠内，
                // Compose 的事件传递是子先于父，所以点它不会顺带把分类选中
                trailing = if (editable) {
                    {
                        Icon(
                            EaseIcons.MoreHoriz,
                            contentDescription = "$c 的更多操作",
                            tint = if (category == c) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(17.dp)
                                .clip(CircleShape)
                                .clickable { onEditCategory?.invoke(c) }
                        )
                    }
                } else null
            )
        }
        if (onAddCustom != null) {
            item {
                AppChip(
                    label = "+ 自定义",
                    selected = false,
                    onClick = onAddCustom,
                    style = ChipStyle.Soft
                )
            }
        }
    }
}
