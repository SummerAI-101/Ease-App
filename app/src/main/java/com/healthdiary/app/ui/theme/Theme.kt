package com.healthdiary.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 卡片的轻投影高度，由当前主题的 [ThemePalette.cardElevation] 提供。
 *
 * 卡片和页面底色同色时才需要（纯白主题），其余主题是 0dp。用 CompositionLocal 而不是
 * 塞进 ColorScheme：ColorScheme 只装颜色，硬塞一个 Dp 进去得靠魔法值兜，反而更难懂。
 */
val LocalCardElevation = staticCompositionLocalOf { 0.dp }

internal fun themePalette(appTheme: AppTheme, darkTheme: Boolean): ThemePalette {
    val basePalette = if (darkTheme) appTheme.dark else appTheme.light
    return if (appTheme == AppTheme.GLASS) basePalette.copy(
        primary = if (darkTheme) Color(0xFFA5C6C5) else Color(0xFF4F7779),
        background = if (darkTheme) Color(0xFF172324) else Color(0xFFEDF3F2),
        surface = if (darkTheme) Color(0xFF223132) else Color(0xFFFAFDFC),
        onSurface = if (darkTheme) Color(0xFFEBEFFA) else Color(0xFF263247),
        onSurfaceVariant = if (darkTheme) Color(0xFFA0ACC2) else Color(0xFF737E91),
        primaryContainer = if (darkTheme) Color(0xFF30494A) else Color(0xFFDDEBE8),
        outlineVariant = if (darkTheme) Color(0xFF3A5151) else Color(0xFFDCE8E5)
    ) else basePalette
}

/**
 * 按明暗模式构建全局配色，并用统一圆角与字体层级。
 *
 * ⚠️ **这个 ColorScheme 必须把所有会画在界面上的槽位都填满**，一个都不能漏。
 * M3 的 `lightColorScheme()/darkColorScheme()` 有二十多个参数，**没显式指定的会落到
 * Material 基线调色板上**——那是一套**带紫调**的中性色（`surfaceContainerHigh` ≈ #ECE6F0）。
 * 后果是「没被点名」的组件会自己泛出一层和主题无关的淡紫：
 *   - `AlertDialog`（本 App 的确认框/提示框全走它）用 `surfaceContainerHigh`
 *   - Snackbar / 菜单用 `inverseSurface`、`surfaceContainer`
 *   - 各种 tonal elevation 用 `surfaceTint`
 * 这类泄漏在暖白主题下只是「有点脏」，切到纯白主题就非常刺眼——满屏纯白里突然冒出一块淡紫。
 * 所以下面把中性槽位全部从主题调色板推出来：**加新主题时不用动这里**，它只认 ThemePalette。
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun HealthDiaryTheme(
    appTheme: AppTheme = AppTheme.fromId(AppTheme.DEFAULT_ID),
    darkTheme: Boolean = isSystemInDarkTheme(),
    memberSkin: MemberSkin? = null,
    content: @Composable () -> Unit
) {
    val fontContext = androidx.compose.ui.platform.LocalContext.current
    val fontRepository = androidx.compose.runtime.remember { com.healthdiary.app.data.fonts.FontRepository.get(fontContext) }
    val fontStore = androidx.compose.runtime.remember { com.healthdiary.app.data.SettingsStore(fontContext) }
    val storedAppFont by fontStore.appFontId.collectAsState(initial = com.healthdiary.app.data.fonts.BundledFonts.NEOXIHEI)
    val appFont=com.healthdiary.app.data.fonts.FontChoicePolicy.interfaceId(storedAppFont)
    val fontVersion by fontRepository.changes.collectAsState()
    androidx.compose.runtime.LaunchedEffect(appFont) { com.healthdiary.app.data.fonts.FontRepository.interfaceFontId=appFont; fontRepository.refresh(appFont) }
    val selectedFamily = androidx.compose.runtime.remember(appFont, fontVersion) { fontRepository.family(appFont) }
    val p = memberSkin?.palette(darkTheme) ?: themePalette(appTheme, darkTheme)
    val brandPalette = p

    // 玻璃主题的「半透明化」不止卡片：弹窗、输入框、底部弹层、导航栏都走 colorScheme，
    // 上面那些 surfaceContainer* 就是给它们的。这里只判一次，避免到处散落主题名比较
    val glass = appTheme == AppTheme.GLASS && (memberSkin == null || memberSkin == MemberSkin.XIAOYI)
    // ⚠️ 弹窗/底部弹层**不能用卡片那档透明度**（见下面 surfaceContainer* 的用法）。
    // 卡片的背景是「页面底色」，透一点无所谓；而弹窗背后压的是**一整个页面**——
    // 用半透明就会让下层文字透上来和弹窗内容叠在一起，看着像错位。用户报的就是这个。
    // 所以这里是接近不透明：弹窗内部永远是一块干净的底。
    // 浮层（菜单 / 日期选择器 / 弹层）的一律不透明实底。取自 tokens，
    // 和底部面板、对话框用的是**同一个值**，见 EaseOverlayStyle
    val themeTokens = easeTokens(appTheme, darkTheme)
    val baseTokens = if (memberSkin == null || memberSkin == MemberSkin.XIAOYI) themeTokens else memberSkinTokens(themeTokens, p)
    val overlayFill = baseTokens.overlay.fill
    val baseScheme = if (darkTheme) {
        darkColorScheme(
            primary = brandPalette.primary,
            onPrimary = brandPalette.onPrimary,
            primaryContainer = brandPalette.primaryContainer,
            onPrimaryContainer = brandPalette.onPrimaryContainer,
            secondary = p.secondary,
            onSecondary = Color.White,
            secondaryContainer = p.secondaryContainer,
            onSecondaryContainer = brandPalette.onPrimaryContainer,
            tertiary = WaterColor,
            onTertiary = Color.White,
            tertiaryContainer = brandPalette.primaryContainer,
            onTertiaryContainer = brandPalette.onPrimaryContainer,
            background = p.background,
            onBackground = p.onSurface,
            surface = p.surface,
            onSurface = p.onSurface,
            surfaceVariant = p.surfaceVariant,
            onSurfaceVariant = p.onSurfaceVariant,
            outline = p.outline,
            outlineVariant = p.outlineVariant,
            error = Color(0xFFF2B8B5),
            errorContainer = Color(0xFF93000A),
            onErrorContainer = Color(0xFFFFDAD6),
            // ---- 中性槽位（不填就是 Material 基线的淡紫）----
            // 卡片层：本设计不用海拔投影，所以 low/普通/high 三档一律 = 卡片色，
            // 弹窗与底部弹层因此和卡片同色，靠遮罩区分层级。
            // ⚠️ 这五档服务的是**菜单 / 日期选择器 / 底部弹层**这类 M3 组件 ——
            // 全都浮在内容上方，所以一律给**不透明实底**（overlay.fill）。
            // 原先是 p.surface / p.surfaceVariant，而玻璃主题的 surface 是「白 40%」：
            // 下拉菜单和日期选择器因此是半透的，下层的字直接透上来。
            // 全仓库没有任何一处直接读 surfaceContainer*，都是 M3 组件在用，所以改这里不会波及别处。
            surfaceContainerLowest = overlayFill,
            surfaceContainerLow = overlayFill,
            surfaceContainer = overlayFill,
            surfaceContainerHigh = overlayFill,
            surfaceContainerHighest = overlayFill,
            surfaceDim = p.background,
            surfaceBright = p.surface,
            // Snackbar 用反色面板：深色主题下是浅底深字
            inverseSurface = p.onSurface,
            inverseOnSurface = p.surface,
            inversePrimary = brandPalette.primary,
            surfaceTint = brandPalette.primary,
            // 遮罩加深：默认 0.32 在自定义背景图这种花色底上压不住下层内容
            scrim = Color.Black.copy(alpha = 0.55f)
        )
    } else {
        lightColorScheme(
            primary = brandPalette.primary,
            onPrimary = brandPalette.onPrimary,
            primaryContainer = brandPalette.primaryContainer,
            onPrimaryContainer = brandPalette.onPrimaryContainer,
            secondary = p.secondary,
            onSecondary = Color.White,
            secondaryContainer = p.secondaryContainer,
            onSecondaryContainer = brandPalette.onPrimaryContainer,
            tertiary = WaterColor,
            onTertiary = Color.White,
            tertiaryContainer = brandPalette.primaryContainer,
            onTertiaryContainer = brandPalette.onPrimaryContainer,
            background = p.background,
            onBackground = p.onSurface,
            surface = p.surface,
            onSurface = p.onSurface,
            surfaceVariant = p.surfaceVariant,
            onSurfaceVariant = p.onSurfaceVariant,
            outline = p.outline,
            outlineVariant = p.outlineVariant,
            error = Color(0xFFB3261E),
            errorContainer = Color(0xFFFFDAD6),
            onErrorContainer = Color(0xFF410002),
            // ---- 中性槽位（不填就是 Material 基线的淡紫）----
            // ⚠️ 这五档服务的是**菜单 / 日期选择器 / 底部弹层**这类 M3 组件 ——
            // 全都浮在内容上方，所以一律给**不透明实底**（overlay.fill）。
            // 原先是 p.surface / p.surfaceVariant，而玻璃主题的 surface 是「白 40%」：
            // 下拉菜单和日期选择器因此是半透的，下层的字直接透上来。
            // 全仓库没有任何一处直接读 surfaceContainer*，都是 M3 组件在用，所以改这里不会波及别处。
            surfaceContainerLowest = overlayFill,
            surfaceContainerLow = overlayFill,
            surfaceContainer = overlayFill,
            surfaceContainerHigh = overlayFill,
            surfaceContainerHighest = overlayFill,
            surfaceDim = p.background,
            surfaceBright = p.surface,
            inverseSurface = p.onSurface,
            inverseOnSurface = p.surface,
            inversePrimary = brandPalette.primary,
            surfaceTint = brandPalette.primary,
            scrim = Color.Black
        )
    }
    val wallpaper = LocalCustomWallpaper.current
    val wallpaperPalette = wallpaper?.let { memberSkin?.palette(it.dark) ?: themePalette(appTheme, it.dark) }
    val scheme = if (wallpaper == null) baseScheme else baseScheme.copy(
        background = wallpaper.surface, onBackground = wallpaper.ink,
        surface = wallpaper.overlay, onSurface = wallpaper.ink,
        onSurfaceVariant = wallpaper.secondary, surfaceVariant = wallpaper.overlay,
        primary = wallpaperPalette!!.primary,
        onPrimary = wallpaperPalette.onPrimary,
        primaryContainer = wallpaperPalette.primaryContainer, onPrimaryContainer = wallpaperPalette.onPrimaryContainer,
        secondary = wallpaperPalette.secondary,
        secondaryContainer = wallpaperPalette.secondaryContainer, onSecondaryContainer = wallpaperPalette.onPrimaryContainer,
        error = if (wallpaper.dark) Color(0xFFF2B8B5) else Color(0xFFB3261E),
        outline = wallpaper.secondary, outlineVariant = wallpaper.ink.copy(alpha = .12f),
        surfaceContainerLowest = wallpaper.overlay, surfaceContainerLow = wallpaper.overlay,
        surfaceContainer = wallpaper.overlay, surfaceContainerHigh = wallpaper.overlay, surfaceContainerHighest = wallpaper.overlay
    )
    val tokens = if (wallpaper == null) baseTokens else baseTokens.copy(
        cardFill = wallpaper.surface.copy(alpha = .86f), cardBorder = wallpaper.ink.copy(alpha = .12f),
        wellFill = wallpaperPalette!!.surfaceVariant.copy(alpha = .70f), cardTopHighlight = null,
        overlay = baseTokens.overlay.copy(fill = wallpaper.overlay, tile = wallpaper.surface,
            field = wallpaper.surface, stepButton = wallpaper.surface, divider = wallpaper.ink.copy(alpha = .12f),
            border = wallpaper.ink.copy(alpha = .12f), fieldBorder = wallpaper.ink.copy(alpha = .12f), popupFill = wallpaper.overlay),
        dialogFill = wallpaper.overlay, toastFill = wallpaper.overlay, navFill = wallpaper.surface.copy(alpha = .84f),
        navSelectedColor = scheme.primary, navItemSelectedFill = scheme.primary.copy(alpha = .14f)
    )
    // ⚠️ 纹理不在这里铺：`MainActivity` 已经有一套「底色 + 可选纹理」的完整处理
    // （含自定义背景图、透明度、缩放）。两处都铺会叠两层纹理，纹理还会重一份。
    CompositionLocalProvider(
        androidx.compose.material3.LocalContentColor provides scheme.onSurface,
        androidx.compose.material3.LocalRippleConfiguration provides null,
        androidx.compose.foundation.LocalIndication provides com.healthdiary.app.ui.components.QuietIndication,
        LocalCardElevation provides 0.dp,
        LocalAppTheme provides appTheme,
        LocalMemberSkin provides memberSkin,
        // 玻璃相关的三块状态一次提供完：卡片靠它决定要不要走磨砂分支（见 SoftCard / appCard）。
        // LocalDarkTheme 传的是**这里拿到的 darkTheme**，而不是再读一次系统设置——
        // 否则「App 深色 + 系统浅色」时玻璃会按浅色取色
        LocalGlassTheme provides glass,
        LocalDarkTheme provides (wallpaper?.dark ?: darkTheme),
        // 主题的**视觉外壳**（页面底 / 卡片底 / 弹窗底 / 提示底 / 导航底）。
        // 在这之前这几层全是写死的，所以「切主题」等于没切——见 EaseThemeTokens 的说明
        LocalEaseTokens provides tokens
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = androidx.compose.runtime.remember(appFont, fontVersion) { typographyWithFamily(selectedFamily, fontRepository.typeface(appFont)) },
            shapes = when (appTheme) {
                AppTheme.WARM -> AppShapes.copy(extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(28.dp), large = androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
                AppTheme.PAPER -> AppShapes.copy(extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(28.dp), large = androidx.compose.foundation.shape.RoundedCornerShape(24.dp), medium = androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                AppTheme.PURE -> AppShapes.copy(extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                else -> AppShapes
            },
            content = content
        )
    }
}
