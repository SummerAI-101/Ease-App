package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.theme.SkinHeading
import com.healthdiary.app.ui.components.EaseText as Text

import com.healthdiary.app.ui.theme.wallpaperTextProtection

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Main pages share title rhythm, action placement and a single descriptive line.
 *
 * [titleSp] 只在需要偏离全 App 字号梯度时给（首页的「Ease」是 28sp 品牌字）。
 * 其余页面一律留 null 走 24 / 22（[compact]）这个统一梯度，别各自传数字——
 * 那样标题会一页一个大小。
 */
@Composable
fun PageHeading(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    titleSp: androidx.compose.ui.unit.TextUnit? = null,
    /**
     * 标题**左边**的一块内容，和标题垂直居中。
     *
     * 目前只有首页在用（把 App 图标放到「Ease」左边）。默认 null = 什么都不画，
     * 其余页面一个字节都不变。
     */
    leading: (@Composable RowScope.() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current && !com.healthdiary.app.ui.theme.LocalWallpaperGroup.current) {
        com.healthdiary.app.ui.theme.OpenWallpaperRegion(modifier) {
            PageHeading(title, subtitle, Modifier, compact, titleSp, leading, actions)
        }
        return
    }
    Row(modifier.wallpaperTextProtection().fillMaxWidth().padding(top = if (compact) 6.dp else 8.dp, bottom = if (compact) 6.dp else 14.dp), verticalAlignment = Alignment.CenterVertically) {
        leading?.invoke(this)
        SkinHeading(Modifier.weight(1f)) { titleModifier ->
            Column(titleModifier) {
                Text(title, style = MaterialTheme.typography.headlineMedium.copy(fontSize = titleSp ?: if (compact) 24.sp else 26.sp), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                if (subtitle.isNotBlank()) {
                    Spacer(Modifier.height(5.dp))
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        actions()
    }
}
