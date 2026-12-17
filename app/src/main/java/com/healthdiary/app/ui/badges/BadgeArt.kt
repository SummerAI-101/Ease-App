package com.healthdiary.app.ui.badges

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.healthdiary.app.R

private val InkRed = Color(0xFFA8453A)
private val InkBlue = Color(0xFF3A5A8C)
private val InkViolet = Color(0xFF705A8C)
private val InkGreen = Color(0xFF3F6B52)

/** Metric families remain compatible with saved achievements. */
enum class BadgeTheme(val id: String, val drawable: Int, val ink: Color) {
    STREAK("streak", R.drawable.ic_badge_streak, InkRed),
    TOTAL("total", R.drawable.ic_badge_total, InkBlue),
    WEIGHT("weight", R.drawable.ic_badge_weight, InkGreen),
    MOVE("move", R.drawable.ic_badge_move, InkRed),
    WEEK5("week5", R.drawable.ic_badge_week5, InkViolet),
    GYM("gym", R.drawable.ic_badge_gym, InkBlue),
    FOOD("food", R.drawable.ic_badge_food, InkGreen),
    BODY("body", R.drawable.ic_badge_body, InkViolet),
    NOTE("note", R.drawable.ic_badge_note, InkBlue),
    WATER("water", R.drawable.ic_badge_water, InkBlue),
    SLEEP("sleep", R.drawable.ic_badge_sleep, InkViolet);

    companion object {
        fun fromId(id: String): BadgeTheme? = entries.firstOrNull { it.id == id }
    }
}

/** All sizes retain the same distinctive silhouette and illustration. */
enum class BadgeTier { FULL, WORN, SIMPLE }

internal val BadgeIllustrations: Map<String, Int> = mapOf(
    "firstBody" to R.drawable.badge_collectible_firstbody,
    "move50" to R.drawable.badge_collectible_move50,
    "note10" to R.drawable.badge_collectible_note10,
    "lose10" to R.drawable.badge_collectible_lose10,
    "body30" to R.drawable.badge_collectible_body30,
    "food100" to R.drawable.badge_collectible_food100,
    "firstFood" to R.drawable.badge_collectible_firstfood,
    "firstMove" to R.drawable.badge_collectible_firstmove,
    "water7" to R.drawable.badge_collectible_water7,
    "firstSleep" to R.drawable.badge_collectible_firstsleep,
    "gym20" to R.drawable.badge_collectible_gym20,
    "lose1" to R.drawable.badge_collectible_lose1,
    "streak14" to R.drawable.badge_collectible_streak14,
    "total50" to R.drawable.badge_collectible_total50,
    "total200" to R.drawable.badge_collectible_total200,
    "sleep7" to R.drawable.badge_collectible_sleep7,
    "gym50" to R.drawable.badge_collectible_gym50,
    "total100" to R.drawable.badge_collectible_total100,
    "total10" to R.drawable.badge_collectible_total10,
    "food30" to R.drawable.badge_collectible_food30,
    "sleep30" to R.drawable.badge_collectible_sleep30,
    "exercise10" to R.drawable.badge_collectible_exercise10,
    "lose3" to R.drawable.badge_collectible_lose3,
    "week5" to R.drawable.badge_collectible_week5,
    "month" to R.drawable.badge_collectible_month,
    "year" to R.drawable.badge_collectible_year,
    "lose5" to R.drawable.badge_collectible_lose5,
    "week" to R.drawable.badge_collectible_week,
    "total30" to R.drawable.badge_collectible_total30,
    "hundred" to R.drawable.badge_collectible_hundred,
    "sleep100" to R.drawable.badge_collectible_sleep100,
    "exercise100" to R.drawable.badge_collectible_exercise100,
    "note30" to R.drawable.badge_collectible_note30,
    "note100" to R.drawable.badge_collectible_note100,
    "gym100" to R.drawable.badge_collectible_gym100,
    "checkin500" to R.drawable.badge_collectible_checkin500,
)

@Composable
fun BadgeArt(badge: Badge, tier: BadgeTier, size: Dp, modifier: Modifier = Modifier,
             ink: Color = badge.theme.ink) {
    val resource = BadgeIllustrations[badge.id] ?: return
    val locked = ink.alpha < .8f
    val matrix = ColorMatrix().apply { setToSaturation(if (locked) .35f else 1f) }
    Image(painterResource(resource), badge.name,
        colorFilter = if (locked) ColorFilter.colorMatrix(matrix) else null,
        alpha = if (locked) .65f else 1f,
        contentScale = ContentScale.Fit, modifier = modifier.size(size))
}
