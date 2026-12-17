package com.healthdiary.app.ui.components

import androidx.compose.ui.res.stringResource
import com.healthdiary.app.R
import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.theme.AccentOk

/**
 * 「我的」页底部「+」弹出的**「快捷记录」面板**。
 *
 * ```
 * 快捷记录                                  ✕
 * ┌────────────────────────────────────┐
 * │ ⚖ 记身体数据  体重、腰围、体脂率      › │
 * │ 💰 记一笔开销  收支记账，记录饮食花费   › │
 * │ 💧 喝水打卡    +250 ml，点一下就记     › │
 * │ 💬 小易        说一句话就能记          › │
 * │ ✓ 今日打卡    连续打卡 24 天        ✓ │
 * └────────────────────────────────────┘
 * ```
 *
 * 「我的」页没有可浏览的日期数据，所以这里的动作**都是「现在记一笔」**，
 * 记入日期由 `QuickAddContext` 给出（进这一页时已重置回今天）。
 *
 * ## 已打卡那一行为什么不置灰
 *
 * 需求明确：「点击没有反应也不要变灰」。灰掉会让人以为这一行坏了或者功能被禁用了，
 * 而它其实是**做完了**——那是好消息，该用绿色对勾表达，不是用灰色。
 * 所以 [checkedIn] 为真时右侧换成绿对勾、副标题改文案，点击交给调用方判空。
 */
@Composable
fun ProfileQuickPanel(
    /** 连续打卡天数。已打卡时显示「连续 N 天」，没打卡时显示引导语 */
    streakDays: Int,
    checkedIn: Boolean,
    onBody: () -> Unit,
    onExpense: () -> Unit,
    onWater: () -> Unit,
    onChat: () -> Unit,
    onCheckin: () -> Unit,
    onClose: () -> Unit
) {
    SheetHeader("快捷记录", onClose)
    Spacer(Modifier.height(12.dp))
    Column(SheetBodyPadding) {
        SheetRowGroup {
            SheetRow(
                icon = EaseIcons.MonitorWeight,
                title = "记身体数据",
                subtitle = "体重、腰围、体脂率",
                onClick = onBody
            )
            SheetRowDivider()
            SheetRow(
                icon = EaseIcons.AccountBalanceWallet,
                title = "记一笔开销",
                subtitle = "收支记账 · 记录饮食花费",
                onClick = onExpense
            )
            SheetRowDivider()
            SheetRow(
                icon = EaseIcons.WaterDrop,
                title = stringResource(R.string.tool_water),
                subtitle = "+250 ml · 点一下就记",
                onClick = onWater
            )
            SheetRowDivider()
            SheetRow(
                icon = EaseIcons.Forum,
                title = "小易",
                subtitle = "说一句话就能记",
                onClick = onChat
            )
            SheetRowDivider()
            SheetRow(
                icon = EaseIcons.CheckCircle,
                title = "今日打卡",
                subtitle = if (checkedIn) "今天已打卡"
                else if (streakDays > 0) "连续打卡 $streakDays 天"
                else "点一下就行",
                // 已打卡时点了也不做事（但**不置灰**，见类注释）
                onClick = { if (!checkedIn) onCheckin() },
                trailing = if (checkedIn) {
                    {
                        Icon(
                            EaseIcons.CheckCircle,
                            contentDescription = "今天已打卡",
                            tint = AccentOk,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else null
            )
        }
    }
    Spacer(Modifier.height(16.dp))
}
