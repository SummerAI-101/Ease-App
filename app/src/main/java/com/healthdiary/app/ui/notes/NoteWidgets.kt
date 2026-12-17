package com.healthdiary.app.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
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
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.R

/**
 * 笔记模块里那两个反复出现的小控件。
 *
 * 首页、写笔记页、本子页三处都要用同一对按钮，所以收在这里 ——
 * 前面两个页面曾经各写了一份，参数已经开始分叉（一个有红点一个没有）。
 */

/** 需求里那对固定色：淡蓝底 + 蓝字。做「次要动作」（导出 PDF 这类）的统一配色 */
val NoteSoftBlueFill = Color(0xFFE8ECFF)
val NoteSoftBlueInk = Color(0xFF3D5BD9)

/** 小红点。全 App 只有这一个危险/提醒红 */
val NoteBadgeRed = Color(0xFFE5484D)

/**
 * 把 PDF 要印的字在**组合里**取齐，交给 [NotePdf]。
 *
 * 这一层的意义就是把「只能在组合里做的事」（`stringResource`）和
 * 「只能在 IO 线程做的事」（画 PDF）隔开——[NotePdf] 拿到的全是普通字符串。
 */
@Composable
fun rememberBookPdfTexts(monthKey: String, noteCount: Int): NotePdf.Texts {
    val year = monthKey.substringBefore('-').toIntOrNull() ?: 0
    val monthName = monthShortName(monthKey)
    return NotePdf.Texts(
        monthLabel = monthName,
        headerLabel = stringResource(R.string.notebook_page_notes),
        fileName = stringResource(
            R.string.notebook_pdf_name,
            stringResource(R.string.notebook_year_month, year, monthName)
        ),
        coverCount = stringResource(R.string.notebook_cover_count, noteCount),
        pageFormat = stringResource(R.string.notebook_page_of)
    )
}

/** 心情按钮选中态 / 胶囊打开态的底色。需求指定 #E4E9FF */
val NoteAccentFill = Color(0xFFE4E9FF)

/**
 * 36dp 的圆形图标按钮。[painterRes] 和 [vector] 二选一。
 *
 * @param badge 右上角一颗小红点。它只回答「有没有新东西」，**不做数字角标**
 */
@Composable
fun NoteCircleButton(
    description: String,
    background: Color,
    tint: Color,
    modifier: Modifier = Modifier,
    painterRes: Int? = null,
    vector: EaseGlyph? = null,
    badge: Boolean = false,
    onClick: () -> Unit
) {
    Box(modifier.size(36.dp)) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(background)
                // 语义只挂这一层：图标自己不再重复朗读一遍
                .clickable(onClickLabel = description, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            if (vector != null) {
                Icon(vector, contentDescription = null, modifier = Modifier.size(18.dp), tint = tint)
            } else if (painterRes != null) {
                Icon(painterResource(painterRes), contentDescription = null, modifier = Modifier.size(18.dp), tint = tint)
            }
        }
        if (badge) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(NoteBadgeRed)
            )
        }
    }
}

/**
 * 胶囊按钮，高 40dp。
 *
 * @param soft true = 淡蓝底蓝字（次要动作）；false = accent 实心白字（主动作）
 */
@Composable
fun NotePillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    soft: Boolean = true,
    leadingIcon: EaseGlyph? = null
) {
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val bg = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
        soft -> NoteSoftBlueFill
        else -> accent
    }
    val fg = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        soft -> NoteSoftBlueInk
        else -> onAccent
    }

    Row(
        modifier
            .height(40.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(bg)
            // 不可点时**不挂 clickable**：和选项胶囊不同，这两个按钮置灰就是真的没得点，
            // 点了也不需要解释（原因已经写在旁边那行小字里了）
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = fg, maxLines = 1)
    }
}
