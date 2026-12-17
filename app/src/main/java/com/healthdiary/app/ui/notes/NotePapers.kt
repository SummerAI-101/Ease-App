package com.healthdiary.app.ui.notes

import androidx.compose.ui.graphics.Color

/**
 * 5 支纸张颜色。
 *
 * ## 它们只改三样东西
 *
 * **底色、装饰线、很淡的小字**。正文的墨色**不跟着变** —— 需求要求
 * 「文字颜色保持深色保证可读」，两支浅色的纸上都要能看清，
 * 所以墨色是每个版式固定的深色，不参与换色。
 *
 * ## 为什么色块还要单独一个字段
 *
 * [fill] 是给纸用的，[swatch] 是给编辑页那排 32dp 色块用的。
 * 现在两者取同一个值，但**分开写**：将来若为了让奶油色在浅底上更明显而给
 * 色块加一层描边或稍微加深，改的是 swatch，不会连带把纸也改深。
 */
data class NotePaperTone(
    val id: Int,
    val fill: Color,
    /** 装饰线：横线、点状线、细边 */
    val rule: Color,
    /** 很淡的小字（页眉、日期、页码那类） */
    val faint: Color,
    /** 色块预览色 */
    val swatch: Color
)

/** 5 支，顺序就是编辑页色块从左到右的顺序。**0 是默认**，老笔记落在这里 */
val NotePaperTones: List<NotePaperTone> = listOf(
    // 0 奶油（默认）
    NotePaperTone(0, Color(0xFFFCF7ED), Color(0xFFD9CDAE), Color(0xFF9A8F76), Color(0xFFFCF7ED)),
    // 1 薄荷
    NotePaperTone(1, Color(0xFFEDF2E8), Color(0xFFB4D9C6), Color(0xFF74A48B), Color(0xFFEDF2E8)),
    // 2 雾蓝
    NotePaperTone(2, Color(0xFFEEF1F8), Color(0xFFB6CBE4), Color(0xFF7589A6), Color(0xFFEEF1F8)),
    // 3 淡粉
    NotePaperTone(3, Color(0xFFF9EEE9), Color(0xFFE7BFCC), Color(0xFFAB7F8E), Color(0xFFF9EEE9)),
    // 4 暖灰
    NotePaperTone(4, Color(0xFFF1EEE6), Color(0xFFCFC9BE), Color(0xFF8E887E), Color(0xFFF1EEE6))
)

/** 颜色编号 → 色调。**越界一律回默认**，不做取模：坏数据画成奶油，别画成别的色 */
fun notePaperTone(colorId: Int): NotePaperTone =
    NotePaperTones.firstOrNull { it.id == colorId } ?: NotePaperTones.first()
