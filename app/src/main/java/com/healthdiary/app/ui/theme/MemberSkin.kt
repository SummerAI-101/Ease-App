package com.healthdiary.app.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.Image
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.healthdiary.app.R
import com.healthdiary.app.ui.navigation.Routes

private fun skinPalette(accent: Color, secondary: Color, dark: Boolean): ThemePalette {
    val paper = if (dark) Color(0xFF101115) else Color.White
    val ink = if (dark) Color(0xFFF8F7FA) else Color(0xFF18191D)
    fun tone(color: Color, amount: Float) = lerp(paper, color, amount)
    return ThemePalette(
        primary = accent, onPrimary = paper,
        primaryContainer = tone(accent, if (dark) .23f else .15f),
        onPrimaryContainer = lerp(ink, accent, .53f),
        secondary = secondary, secondaryContainer = tone(secondary, if (dark) .24f else .15f),
        background = tone(accent, .043f), surface = tone(accent, if (dark) .095f else .009f),
        onSurface = lerp(ink, accent, .13f), onSurfaceVariant = lerp(ink, accent, .55f),
        surfaceVariant = tone(accent, if (dark) .16f else .083f),
        outline = tone(ink, .55f), outlineVariant = tone(accent, .21f), cardElevation = 0.dp
    )
}

private class SkinTabs(val home: Int, val diet: Int, val exercise: Int, val profile: Int)

internal class SkinScenes(
    @DrawableRes val food: Int,
    @DrawableRes val coffee: Int,
    @DrawableRes val body: Int,
    @DrawableRes val sleep: Int,
    @DrawableRes val water: Int,
    @DrawableRes val study: Int,
    @DrawableRes val expense: Int,
    @DrawableRes val journal: Int,
    @DrawableRes val notes: Int,
    @DrawableRes val exercise: Int,
    @DrawableRes val yoga: Int,
    @DrawableRes val incline: Int,
    @DrawableRes val hike: Int,
    @DrawableRes val rope: Int,
    @DrawableRes val cycling: Int,
    @DrawableRes val stool: Int,
    @DrawableRes val intimacy: Int,
    @DrawableRes val scale: Int
) {
    @DrawableRes
    fun forTrait(kind: String): Int = when (kind) {
        "food" -> food
        "coffee" -> coffee
        "body" -> body
        "sleep" -> sleep
        "water" -> water
        "study" -> study
        "expense" -> expense
        "journal" -> journal
        "exercise" -> exercise
        "yoga" -> yoga
        "incline" -> incline
        "hike" -> hike
        "rope" -> rope
        "cycling" -> cycling
        "stool" -> stool
        "intimacy" -> intimacy
        "scale" -> scale
        else -> notes
    }
}

internal data class SkinLook(@DrawableRes val art: Int, val title: String, val english: String)

enum class MemberSkin(
    val id: String,
    val label: String,
    @DrawableRes internal val navigation: Int,
    @DrawableRes internal val greeting: Int,
    @DrawableRes internal val peek: Int,
    @DrawableRes internal val reply: Int,
    collection: List<SkinLook>,
    private val tabs: SkinTabs,
    internal val scenes: SkinScenes,
    internal val light: ThemePalette,
    internal val night: ThemePalette
) {
    XIAOYI(
        id = "xiaoyi", label = "小易",
        navigation = R.drawable.face_ease_smile, greeting = R.drawable.diary_write, peek = R.drawable.xiaoyi_peek,
        reply = R.drawable.face_ease_wave,
        collection = listOf(
            SkinLook(R.drawable.ease_hero_cozy, "经典水手服", "Classic"),
            SkinLook(R.drawable.diary_write, "手账日记", "Journal"),
            SkinLook(R.drawable.diary_done, "打卡完成", "Check-in"),
            SkinLook(R.drawable.diary_listen, "认真倾听", "Listening"),
            SkinLook(R.drawable.diary_denim, "休闲针织", "Casual"),
            SkinLook(R.drawable.diary_summer, "夏日向日葵", "Summer walk"),
            SkinLook(R.drawable.diary_swim, "自在畅游", "Swimming"),
            SkinLook(R.drawable.ease_hero_peek, "清润补水", "Hydrate")
        ),
        tabs = SkinTabs(
            R.drawable.face_ease_wave,
            R.drawable.diary_meal,
            R.drawable.diary_run,
            R.drawable.face_ease_smile
        ),
        scenes = SkinScenes(
            food = R.drawable.diary_meal,
            coffee = R.drawable.diary_study,
            body = R.drawable.diary_scale,
            sleep = R.drawable.diary_sleep,
            water = R.drawable.ease_hero_peek,
            study = R.drawable.diary_study,
            expense = R.drawable.diary_shop,
            journal = R.drawable.diary_write,
            notes = R.drawable.diary_done,
            exercise = R.drawable.diary_run,
            yoga = R.drawable.diary_yoga,
            incline = R.drawable.diary_run,
            hike = R.drawable.diary_summer,
            rope = R.drawable.diary_run,
            cycling = R.drawable.diary_denim,
            stool = R.drawable.face_ease_calm,
            intimacy = R.drawable.face_ease_wink,
            scale = R.drawable.diary_scale
        ),
        light = AppTheme.PURE.light,
        night = AppTheme.PURE.dark
    );

    internal val looks = (collection + listOf(
        SkinLook(scenes.food, "饮食", "Meals"),
        SkinLook(scenes.coffee, "咖啡", "Coffee"),
        SkinLook(scenes.body, "身体数据", "Measurements"),
        SkinLook(scenes.sleep, "睡眠", "Sleep"),
        SkinLook(scenes.water, "饮水", "Water"),
        SkinLook(scenes.study, "阅读", "Reading"),
        SkinLook(scenes.expense, "记账", "Expenses"),
        SkinLook(scenes.journal, "日记", "Journal"),
        SkinLook(scenes.notes, "便签", "Notes"),
        SkinLook(scenes.exercise, "力量训练", "Strength"),
        SkinLook(scenes.yoga, "瑜伽", "Yoga"),
        SkinLook(scenes.incline, "爬坡", "Incline"),
        SkinLook(scenes.hike, "徒步", "Hiking"),
        SkinLook(scenes.rope, "跳绳", "Skipping"),
        SkinLook(scenes.cycling, "骑行", "Cycling"),
        SkinLook(scenes.stool, "放松", "Rest"),
        SkinLook(scenes.intimacy, "抱心", "Heart"),
        SkinLook(scenes.scale, "体重", "Weight")
    )).distinctBy { it.art }
    internal val gallery = looks.map { it.art }
    internal val dawn get() = gallery[1]
    internal val twilight get() = gallery[3]

    internal fun tabIcon(route: String): Int? = when (route) {
        Routes.HOME -> tabs.home
        Routes.DIET -> tabs.diet
        Routes.EXERCISE -> tabs.exercise
        Routes.PROFILE -> tabs.profile
        else -> null
    }

    internal fun palette(dark: Boolean): ThemePalette = if (dark) night else light

    companion object {
        internal fun fromId(id: String?): MemberSkin? = if (id == null) null else XIAOYI
    }
}

enum class MemberSkinPage(val route: String, val title: String) {
    HOME(Routes.HOME, "首页"), DIET(Routes.DIET, "饮食"), EXERCISE(Routes.EXERCISE, "运动"),
    PROFILE(Routes.PROFILE, "我的"), CHAT(Routes.CHAT, "小易");

    companion object {
        fun fromRoute(route: String) = entries.firstOrNull { it.route == route } ?: HOME
    }
}

internal val LocalMemberSkin = staticCompositionLocalOf<MemberSkin?> { MemberSkin.XIAOYI }

internal fun memberSkinTokens(base: EaseThemeTokens, palette: ThemePalette): EaseThemeTokens =
    base.copy(
        bgGradient = listOf(
            androidx.compose.ui.graphics.lerp(palette.background, palette.primaryContainer, .44f),
            palette.background, palette.background
        ),
        pageBottomColor = palette.background,
        glows = emptyList(),
        grain = BgTexture.NONE,
        grainAlpha = 0f,
        cardFill = palette.surface,
        cardBorder = palette.outlineVariant,
        wellFill = palette.surfaceVariant,
        overlay = base.overlay.copy(
            fill = palette.surface, popupFill = palette.surface, tile = palette.surfaceVariant,
            field = palette.surfaceVariant, stepButton = palette.primaryContainer,
            divider = palette.outlineVariant, border = palette.outlineVariant, fieldBorder = palette.outlineVariant
        ),
        dialogFill = palette.surface, toastFill = palette.surface, navFill = palette.surface,
        navSelectedColor = palette.primary, navSelectedFill = palette.primaryContainer,
        navItemSelectedFill = palette.primaryContainer
    )

@Composable
internal fun MemberSkinSceneArtwork(skin: MemberSkin, resource: Int, modifier: Modifier) {
    Image(painterResource(resource), skin.label, modifier)
}
