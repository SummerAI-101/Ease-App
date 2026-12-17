package com.healthdiary.app.ui.profile

import com.healthdiary.app.ui.components.EaseText as Text

import com.healthdiary.app.ui.theme.wallpaperTextProtection
import com.healthdiary.app.ui.theme.WallpaperGroup
import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.EaseCard
import com.healthdiary.app.ui.components.cardTitleColor

/**
 * 设置类页面的**共用版式**：设置首页与四个二级页都用这一套。
 *
 * 版式只有一条规矩——**一行只放「标题 + 右侧当前值/开关」**。
 * 原来那些灰色长说明（「深色下所有卡片会自动跟随」之类）要么删、要么下沉到
 * 二级页卡片底部的一行小字（[CardFootnote]）。设置页是「扫」的页面，
 * 每行多两行灰字，一屏就少看三四个设置项。
 */

/** 设置卡片：统一用 [EaseCard]，卡内第一行是分组标题 */
@Composable
internal fun SettingCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.wallpaperTextProtection().padding(top = 14.dp, bottom = 8.dp)
        )
        if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current) {
            Column(Modifier.fillMaxWidth()) { content() }
        } else WallpaperGroup { Column(Modifier.fillMaxWidth()) { content() } }
    }
}

/** 卡内分隔线。从**标题文字左侧**起画（让开图标），不是整条通栏 */
@Composable
internal fun CardDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant,
        thickness = 0.5.dp,
        modifier = Modifier.padding(start = ROW_ICON_INSET)
    )
}

/** 图标 20dp + 间距 12dp —— 分隔线要与标题左对齐就得让开这么多 */
private val ROW_ICON_INSET = 32.dp

/**
 * 可点行：**图标 + 标题 +（右侧当前值）+ 箭头**，没有副标题。
 */
@Composable
internal fun NavSettingRow(
    icon: EaseGlyph,
    title: String,
    value: String? = null,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            null,
            tint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            title,
            style = MaterialTheme.typography.bodyLarge,
            color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (!value.isNullOrBlank()) {
            Spacer(Modifier.width(10.dp))
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(6.dp))
        Icon(
            EaseIcons.KeyboardArrowRight,
            null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * 带一行小字的可点行。
 *
 * ⚠️ 只在**这一行光看标题不知道要干什么**时才用（现在只有两处系统权限引导：
 * 「允许后台运行」「允许精确提醒」）。正常设置项一律用 [NavSettingRow]——
 * 设置页塞满灰字正是这次要改掉的东西。
 */
@Composable
internal fun ActionSettingRow(
    icon: EaseGlyph,
    title: String,
    caption: String,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(
                caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(6.dp))
        Icon(
            EaseIcons.KeyboardArrowRight,
            null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * 开关行：与 [NavSettingRow] 同一左边界。
 *
 * 竖向内边距比 [NavSettingRow] 小 6dp，是因为 `Switch` 自己带一段高度——
 * 两者并排时**行高必须一致**，否则一眼就看得出是拼出来的。
 */
@Composable
internal fun ToggleSettingRow(
    icon: EaseGlyph,
    title: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

/** 「标题 + 一排选项」的行（外观模式 / 配色主题 / 背景纹理 / 横幅高度） */
@Composable
internal fun ChoiceSettingRow(title: String, options: @Composable () -> Unit) {
    Column(Modifier.padding(vertical = 14.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(10.dp))
        options()
    }
}

/**
 * 卡片底部的一行小字。
 *
 * 说明文字搬去二级页之后的落脚点：**必要的才写，一行说完**。
 */
@Composable
internal fun CardFootnote(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 10.dp, bottom = 14.dp)
    )
}
