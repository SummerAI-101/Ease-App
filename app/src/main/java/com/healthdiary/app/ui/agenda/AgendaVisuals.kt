package com.healthdiary.app.ui.agenda

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.ui.graphics.Color
import com.healthdiary.app.ui.icons.EaseGlyph
import com.healthdiary.app.ui.theme.AccentGap
import com.healthdiary.app.ui.theme.AccentOk
import com.healthdiary.app.ui.theme.AccentWeight
import com.healthdiary.app.ui.theme.BlueSecondary
import com.healthdiary.app.ui.theme.FoodCatDrink
import com.healthdiary.app.ui.theme.FoodCatProtein
import com.healthdiary.app.ui.theme.MistPurple
import com.healthdiary.app.util.AgendaKind

/**
 * 行程类型 → 图标与配色。
 *
 * 单独一个文件而不是塞在 `AgendaScreen.kt` 里：首页那张卡也要用，
 * 而「一个卡片组件 import 一个 Screen 文件」是方向反的（改屏幕会牵动首页卡）。
 *
 * ## 规则
 *
 * - **一律线性图标**，不用 emoji 当正式 UI（emoji 只出现在正文里）。
 * - 配色沿用全站已有的语义色，不为这一页新造颜色——和食物/体重那几处对同一件事
 *   的印象要一致（体重就是那个蓝）。
 * - 两个 `when` **都不写 `else`**：新增一个类型时编译器会直接把这里标红，
 *   而不是悄悄回落到某个默认值。
 */
internal fun iconOf(kind: AgendaKind): EaseGlyph = when (kind) {
    AgendaKind.EXERCISE -> EaseIcons.FitnessCenter
    AgendaKind.WEIGHT -> EaseIcons.MonitorWeight
    AgendaKind.CHECKIN -> EaseIcons.CheckCircle
    AgendaKind.FITNESS -> EaseIcons.DirectionsRun
    AgendaKind.HEALTH -> EaseIcons.FavoriteBorder
    AgendaKind.STUDY -> EaseIcons.MenuBook
    AgendaKind.LIFE -> EaseIcons.Home
    AgendaKind.CUSTOM -> EaseIcons.EventNote
    AgendaKind.MEDICINE -> EaseIcons.LocalPharmacy
}

internal fun accentOf(kind: AgendaKind): Color = when (kind) {
    AgendaKind.EXERCISE -> AccentOk
    AgendaKind.WEIGHT -> AccentWeight
    AgendaKind.CHECKIN -> AccentGap
    AgendaKind.FITNESS -> AccentOk
    AgendaKind.HEALTH -> FoodCatProtein
    AgendaKind.STUDY -> FoodCatDrink
    AgendaKind.LIFE -> MistPurple
    AgendaKind.CUSTOM -> BlueSecondary
    AgendaKind.MEDICINE -> FoodCatProtein
}
