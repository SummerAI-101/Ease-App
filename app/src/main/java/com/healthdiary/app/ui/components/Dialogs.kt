package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.components.EaseText as Text

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.DialogProperties
import com.healthdiary.app.ui.theme.LocalEaseTokens

/**
 * 对话框里**标题**的统一字号与字重。
 *
 * 为什么要有它：M3 的 `AlertDialog` 会把 title 槽塞进 `headlineSmall`（24sp），
 * 那在手机上是一行很大的字——一个「确认删除吗」用 24sp 报出来，视觉重量和
 * 一个整页标题一样，是这套界面里最容易显得「老气 / 用力过猛」的一笔。
 *
 * 统一收到 `titleMedium` + `SemiBold`：够醒目、又和卡片标题是同一个层级。
 * 全 App 所有走 `EaseAlertDialog` 的标题都该用它。
 */
@Composable
fun dialogTitleStyle() =
    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)

/** 对话框里**正文**的统一字号。比标题轻一档，颜色也降一级（不是正文色） */
@Composable
fun dialogBodyStyle() = MaterialTheme.typography.bodyMedium.copy(
    color = MaterialTheme.colorScheme.onSurfaceVariant
)

/** All confirmations and notices use the shared bottom sheet, including guarded dismissal. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EaseAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    iconContentColor: Color = AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = MaterialTheme.colorScheme.onSurface,
    textContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
    properties: DialogProperties = DialogProperties()
) {
    if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current) {
        com.healthdiary.app.ui.theme.WallpaperOverlay {
            EaseAlertDialog(onDismissRequest, confirmButton, modifier, dismissButton, icon,
                title, text, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onSurface,
                MaterialTheme.colorScheme.onSurfaceVariant, tonalElevation, properties)
        }
        return
    }
    val overlay = LocalEaseTokens.current.overlay
    // 浮层里的共用组件（AppChip / AppTextField）靠它切到实色
    CompositionLocalProvider(LocalOverlayStyle provides overlay,
        com.healthdiary.app.ui.theme.LocalWallpaperGroup provides (com.healthdiary.app.ui.theme.LocalCustomWallpaper.current != null)) {
        AppBottomSheet(onDismiss = onDismissRequest, scrollable = true,
            dismissOnBackPress = properties.dismissOnBackPress,
            dismissOnClickOutside = properties.dismissOnClickOutside) {
            androidx.compose.foundation.layout.Column(
                modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)
            ) {
                if (icon != null) CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides iconContentColor) { icon() }
                if (title != null) CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides titleContentColor) {
                    androidx.compose.material3.ProvideTextStyle(dialogTitleStyle()) { title() }
                }
                if (text != null) CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides textContentColor) {
                    androidx.compose.material3.ProvideTextStyle(dialogBodyStyle()) { text() }
                }
                FlowRow(
                    Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, androidx.compose.ui.Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    dismissButton?.invoke()
                    confirmButton()
                }
            }
        }
    }
}

/**
 * 通用确认对话框。
 *
 * [danger] = true 时确认键是**红色实心按钮**，不是红色文字：
 * 删除 / 重置这类不可逆操作，主键得让人一眼看出「按下去会出事」——
 * 一排同样大小的文字按钮里认不出哪个是危险的那个。取消键保持普通文字，权重更低。
 *
 * ## 2026-10-11 的三处调整
 *
 * 1. 标题/正文改用 [dialogTitleStyle] / [dialogBodyStyle]（M3 默认给标题 24sp，太重）；
 * 2. 危险键的圆角从写死的 12dp 换成 **14dp 小胶囊**，和它并排的取消键视觉重量对得上；
 * 3. 危险键的高度显式压到 40dp：默认 40dp+ 的实心按钮在对话框里会把整块撑得很大，
 *    而需求要的是「删除确认简洁明确，不要做成复杂的大型弹窗」。
 */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String = "确认",
    dismissText: String = "取消",
    danger: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    EaseAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = dialogTitleStyle()) },
        text = { Text(message, style = dialogBodyStyle()) },
        confirmButton = {
            if (danger) {
                Button(
                    onClick = onConfirm,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    Text(confirmText, fontWeight = FontWeight.Medium)
                }
            } else {
                TextButton(onClick = onConfirm) {
                    Text(confirmText, fontWeight = FontWeight.Medium)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(dismissText, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

/**
 * 单按钮提示对话框。
 *
 * 圆角与 [ConfirmDialog] 一致（`shapes.extraLarge`，28dp）。这里原先**没有**指定 shape，
 * 于是落到 M3 默认的 28dp 上——同一屏里先弹一个确认框、再弹一个提示框，
 * 两个框的圆角肉眼可见地不一样，而这两个都是"对话框"。
 *
 * ⚠️ 它只适合承载**需要用户知晓并确认**的一两句话（读取失败、AI 未配置这类）。
 * 「已经保存好了」这种成功回执请用 [EaseToast]：Modal 白框去报告一件已经完成的事，
 * 视觉重量和「请确认删除吗」一样重，还得让用户点一下才能继续。
 */
@Composable
fun MessageDialog(
    title: String,
    message: String,
    confirmText: String = "知道了",
    onDismiss: () -> Unit
) {
    EaseAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = dialogTitleStyle()) },
        text = { Text(message, style = dialogBodyStyle()) },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(confirmText, fontWeight = FontWeight.Medium)
            }
        }
    )
}

