package com.healthdiary.app.ui.life

import com.healthdiary.app.ui.navigation.Routes

/** Widget taps open the feature, without assuming a meal or creating a record. */
internal fun widgetDestination(target: String, date: String, dayId: String = ""): String? = when (target) {
    "food" -> Routes.DIET
    "exercise" -> Routes.EXERCISE
    "agenda" -> Routes.agenda(date)
    "ai" -> Routes.CHAT
    "life", "review" -> "profile/life"
    "days" -> lifeRoute("days", id = dayId.takeIf { it.matches(Regex("[a-zA-Z0-9_-]{1,80}")) }.orEmpty())
    else -> null
}
