package com.healthdiary.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Shared text roles. Preserve information hierarchy and system font scaling across families. */
private const val TabularNums = "tnum"

private val InterfaceFont: FontFamily = FontFamily.Default

private val BaseTypography = Typography(
    displayMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        fontFeatureSettings = TabularNums
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontFeatureSettings = TabularNums
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontFeatureSettings = TabularNums
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontFeatureSettings = TabularNums
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 24.sp
    ),
    // 2026-10-01 统一视觉：15sp → 16sp。卡片标题统一用这一档
    titleSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = TabularNums
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = TabularNums
    )
)

/** Neutral interface typography; decorative handwriting is reserved for diary artwork. */
val Typography = BaseTypography.copy(
    displayLarge = BaseTypography.displayLarge.copy(fontFamily = InterfaceFont),
    displayMedium = BaseTypography.displayMedium.copy(fontFamily = InterfaceFont),
    displaySmall = BaseTypography.displaySmall.copy(fontFamily = InterfaceFont),
    headlineLarge = BaseTypography.headlineLarge.copy(fontFamily = InterfaceFont),
    headlineMedium = BaseTypography.headlineMedium.copy(fontFamily = InterfaceFont),
    headlineSmall = BaseTypography.headlineSmall.copy(fontFamily = InterfaceFont),
    titleLarge = BaseTypography.titleLarge.copy(fontFamily = InterfaceFont),
    titleMedium = BaseTypography.titleMedium.copy(fontFamily = InterfaceFont),
    titleSmall = BaseTypography.titleSmall.copy(fontFamily = InterfaceFont),
    bodyLarge = BaseTypography.bodyLarge.copy(fontFamily = InterfaceFont),
    bodyMedium = BaseTypography.bodyMedium.copy(fontFamily = InterfaceFont),
    bodySmall = BaseTypography.bodySmall.copy(fontFamily = InterfaceFont),
    labelLarge = BaseTypography.labelLarge.copy(fontFamily = InterfaceFont),
    labelMedium = BaseTypography.labelMedium.copy(fontFamily = InterfaceFont),
    labelSmall = BaseTypography.labelSmall.copy(fontFamily = InterfaceFont)
)

fun typographyWithFamily(family: FontFamily, typeface: android.graphics.Typeface? = null): Typography {
    // Font identity belongs here; per-text metrics are resolved once by EaseText.
    // Expanding every role from font-wide ascent/descent also expands single labels.
    fun adapt(style: TextStyle): TextStyle = style.copy(
        fontFamily = family,
        fontSynthesis = if (typeface == null) androidx.compose.ui.text.font.FontSynthesis.All else androidx.compose.ui.text.font.FontSynthesis.None
    )
    return Typography.copy(
        displayLarge = adapt(Typography.displayLarge),
        displayMedium = adapt(Typography.displayMedium),
        displaySmall = adapt(Typography.displaySmall),
        headlineLarge = adapt(Typography.headlineLarge),
        headlineMedium = adapt(Typography.headlineMedium),
        headlineSmall = adapt(Typography.headlineSmall),
        titleLarge = adapt(Typography.titleLarge),
        titleMedium = adapt(Typography.titleMedium),
        titleSmall = adapt(Typography.titleSmall),
        bodyLarge = adapt(Typography.bodyLarge),
        bodyMedium = adapt(Typography.bodyMedium),
        bodySmall = adapt(Typography.bodySmall),
        labelLarge = adapt(Typography.labelLarge),
        labelMedium = adapt(Typography.labelMedium),
        labelSmall = adapt(Typography.labelSmall)
    )
}
