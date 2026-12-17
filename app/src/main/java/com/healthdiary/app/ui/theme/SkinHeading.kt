package com.healthdiary.app.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavBackStackEntry
import com.healthdiary.app.R
import com.healthdiary.app.ui.navigation.Routes

@DrawableRes
internal fun MemberSkin.headingArt(route: String?): Int? {
    val page = route?.substringBefore('?')
    val look = when (this) {
        MemberSkin.XIAOYI -> when (page) {
            Routes.AGENDA -> R.drawable.diary_done
            Routes.AGENDA_WEEK -> R.drawable.diary_write
            Routes.EXPENSE_DETAILS -> R.drawable.diary_shop
            Routes.REPORTS -> R.drawable.diary_done
            Routes.EXERCISE_PLANS -> R.drawable.diary_run
            Routes.RECIPES, Routes.MEAL_PLANS -> R.drawable.diary_meal
            Routes.HEALTH_TRENDS -> R.drawable.diary_summer
            Routes.NOTE_BOOKS -> R.drawable.diary_write
            else -> null
        }
    }
    return look ?: scenes.forPage(page)
}

@DrawableRes
internal fun MemberSkin.exerciseArt(name: String): Int {
    val sport = name.lowercase()
    fun matches(vararg terms: String) = terms.any { it in sport }
    return when {
        this == MemberSkin.XIAOYI && matches("泳", "swim") -> R.drawable.diary_swim
        matches("瑜伽", "普拉提", "yoga", "pilates") ->
            scenes.yoga
        matches("骑行", "骑车", "单车", "自行车", "cycling", "bike") -> scenes.cycling
        matches("徒步", "登山", "爬山", "hiking") -> scenes.hike
        matches("爬坡", "坡度", "incline") -> scenes.incline
        matches("跳绳", "skipping", "jump rope") -> scenes.rope
        else -> scenes.exercise
    }
}

@DrawableRes
private fun SkinScenes.forPage(page: String?): Int? = when (page) {
    Routes.DIET, Routes.DIET_REVIEW, Routes.RECIPES, Routes.MEAL_PLANS,
    Routes.MEAL_PLAN_DETAIL, Routes.CALORIE_DETAIL -> food
    Routes.EATING_WINDOW -> coffee
    Routes.EXERCISE, Routes.EXERCISE_REVIEW, Routes.EXERCISE_PLANS,
    Routes.TODAY_EXERCISE -> exercise
    Routes.WATER -> water
    Routes.SLEEP -> sleep
    Routes.WEIGHT_CHANGE, Routes.TARGET_WEIGHT, Routes.WEIGHT_DETAIL -> scale
    Routes.BODY, Routes.HEALTH_TRENDS, Routes.PLAN -> body
    Routes.NOTES, Routes.NOTE_EDIT, Routes.NOTE_BOOKS, Routes.NOTE_BOOK_READ -> journal
    Routes.STUDY, Routes.STUDY_PLANS, Routes.STUDY_RECORDS, Routes.STUDY_STATS -> study
    Routes.AGENDA, Routes.AGENDA_WEEK, Routes.REPORTS, Routes.WEEKLY_REPORT,
    Routes.DAILY_ASSESSMENT -> notes
    Routes.EXPENSES, Routes.EXPENSE_DETAILS -> expense
    Routes.STOOL, Routes.STOOL_GUT -> stool
    Routes.INTIMACY, Routes.INTIMACY_STATS -> intimacy
    else -> null
}

@Composable
internal fun pageHeadingArt(): Int? {
    val skin = LocalMemberSkin.current ?: return null
    val entry = LocalViewModelStoreOwner.current as? NavBackStackEntry
    return skin.headingArt(entry?.destination?.route)
}

/** The title keeps its full allocation. Only use space left over after measuring real text. */
@Composable
internal fun SkinHeading(
    modifier: Modifier,
    @DrawableRes art: Int? = pageHeadingArt(),
    content: @Composable (Modifier) -> Unit
) {
    if (art == null) {
        content(modifier)
        return
    }
    val tint = MaterialTheme.colorScheme.primary
    Layout(modifier = modifier, content = {
        content(Modifier)
        Image(painterResource(art), null, Modifier.drawBehind {
            drawOval(
                Brush.horizontalGradient(listOf(Color.Transparent, tint.copy(.17f), Color.Transparent)),
                topLeft = Offset(0f, size.height * .89f), size = Size(size.width, size.height * .12f)
            )
        })
    }) { children, constraints ->
        val title = children.first().measure(constraints.copy(minWidth = 0))
        val width = maxOf(title.width, constraints.minWidth)
        val gap = 9.dp.roundToPx()
        val artWidth = 52.dp.roundToPx()
        val fits = title.width + gap + artWidth <= width
        val artHeight = minOf(42.dp.roundToPx(), title.height + 14.dp.roundToPx(), constraints.maxHeight)
        val picture = children.last().measure(Constraints.fixed(artWidth, artHeight))
        val height = if (fits) maxOf(title.height, artHeight) else title.height
        layout(width, height) {
            title.placeRelative(0, (height - title.height) / 2)
            if (fits) picture.placeRelative(title.width + gap, (height - artHeight) / 2)
        }
    }
}
