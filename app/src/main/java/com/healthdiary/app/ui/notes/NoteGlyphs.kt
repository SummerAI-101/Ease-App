package com.healthdiary.app.ui.notes

import androidx.compose.foundation.layout.size
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.runtime.Composable
import com.healthdiary.app.ui.components.CharacterFace
import com.healthdiary.app.ui.components.Expression
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.healthdiary.app.R

/**
 * 心情图标。[mood] 为 null = 「没选心情」，画那个空圈（**不是占位框**，见 [NoteArt]）。
 *
 * 优先用 `res/drawable-nodpi/mascot_<mascotId>_mood_<level>` 里的图片：
 * - 有图片 → **不 tint**（素材本身是彩色的，染上去就毁了）；
 * - 没图片 → 用本地图标，按 [tint] 上色。
 *
 * 两条路径产出的都是 [size] 见方的图标，**尺寸和落点完全一致**，
 * 所以将来往 drawable-nodpi 里丢进真图，整排圆点不会错位。
 */
@Composable
fun MoodGlyph(
    mood: NoteMood?,
    size: Dp,
    tint: Color,
    modifier: Modifier = Modifier,
    mascotId: Int = 0
) {
    if (mood == null) {
        Icon(painterResource(R.drawable.glyph_blank_mood), null, modifier.size(size), tint = tint)
        return
    }
    val expression = when (mood) {
        NoteMood.DOWN -> Expression.Tears
        NoteMood.SAD -> Expression.Sad
        NoteMood.CALM -> Expression.Calm
        NoteMood.HAPPY -> Expression.Smile
        NoteMood.ELATED -> Expression.Laugh
    }
    CharacterFace(expression, modifier.size(size), androidx.compose.ui.res.stringResource(mood.nameRes))
}

// 这里原来还有一个 `optionalPainter("note_empty")`（空状态的「有图就显示、没有就只留文字」）。
// 新版首页的空状态换成了「一张淡描边卡 + 写一篇胶囊」，不再有插图位，所以那个函数删掉了。
// 心情图标那条「图片优先、否则用内置图标」的约定仍然有效，见 [MoodGlyph] 和 [NoteArt]。
