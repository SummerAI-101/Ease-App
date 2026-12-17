package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.util.DateUtils

/**
 * 「添加时间」专用浅灰。
 *
 * 刻意不跟随主题的 onSurfaceVariant：它在两套主题下都不够「轻」——
 * 浅色下偏深会跟主信息抢，深色下又不够。中灰 #B0B0B0 在两种底色上都读得清、
 * 但都明显弱于正文，正好是「弱提示」要的分量。
 */
val RecordTimeColor = Color(0xFFB0B0B0)

/**
 * 记录行的次要信息行：**基础信息 + 末尾一个更轻的添加时间**。
 *
 * 开销 / 饮食 / 运动三处共用这一个组件，样式不会各写各的：
 * 时间用小一号字 + [RecordTimeColor]，前面带「· 」和主信息连成一行，
 * 但视觉权重明显更低，扫列表时不会跟时长/金额抢注意力。
 *
 * [createdAt] <= 0（老数据、旧备份导入）时**整段时间都不画**，
 * 连分隔点都不留，避免出现「· 」这样的悬空尾巴。
 */
@Composable
fun RecordMetaText(
    base: String,
    createdAt: Long,
    modifier: Modifier = Modifier
) {
    val time = DateUtils.hhmm(createdAt)
    Text(
        text = if (time.isEmpty()) {
            AnnotatedString(base)
        } else {
            buildAnnotatedString {
                append(base)
                withStyle(SpanStyle(color = RecordTimeColor, fontSize = 10.sp)) {
                    append(" · $time")
                }
            }
        },
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/**
 * 只有时间的那一截（「· 19:28」），给「次要信息由多个控件拼成」的列表行用。
 *
 * 饮食页那条是「名称 | 克重 | 热量 | 价格 | 删除」横排，插不进 [RecordMetaText] 的
 * 单串拼接，所以样式单独拆出来复用——**颜色和字号仍然只有这一处定义**，
 * 三处看起来才是同一个东西。`createdAt <= 0` 时整个不渲染（连「·」都不留）。
 */
@Composable
fun RecordTimeText(createdAt: Long, modifier: Modifier = Modifier) {
    val time = DateUtils.hhmm(createdAt)
    if (time.isEmpty()) return
    Text(
        text = "· $time",
        style = MaterialTheme.typography.labelSmall,
        color = RecordTimeColor,
        fontSize = 10.sp,
        maxLines = 1,
        modifier = modifier
    )
}

/**
 * 「刚刚已记录过类似内容」的轻提示条。
 *
 * 刻意做得不像警告：细描边 + 淡琥珀底，不是红/黄那种报错色——
 * 分次进食本来就可能连记两笔，用报错的口气会让人以为自己做错了什么。
 * 整行可点，点了跳到那条已有记录，由用户自己判断要不要处理。
 *
 * **不打断操作**：它不是弹窗、不挡内容、不自动消失，也不会自己触发任何写操作。
 */
@Composable
fun DuplicateHintBar(
    event: com.healthdiary.app.data.ReminderEvent,
    text: String = "刚刚已记录过类似内容",
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    PersistentReminder(event) { view ->
    val accent = MaterialTheme.colorScheme.tertiary
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.08f))
            .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(12.dp))
            .clickable { view(onClick) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            "点击查看",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = accent,
            maxLines = 1
        )
        Icon(
            EaseIcons.ArrowForward,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(14.dp)
        )
    }
    }
}
