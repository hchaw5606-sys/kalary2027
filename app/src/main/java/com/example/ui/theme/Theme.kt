package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemeMode(val key: String) {
    RECEIVER("receiver"),
    DARK("dark"),
    AMOLED("amoled"),
    LIGHT("light");

    companion object {
        fun fromKey(key: String): ThemeMode = when (key) {
            "receiver", "openatv" -> RECEIVER
            "dark" -> DARK
            "amoled" -> AMOLED
            "light" -> LIGHT
            else -> RECEIVER
        }
    }
}

enum class AccentOption(val key: String) {
    PURPLE("purple"),
    BLUE("blue"),
    RED("red"),
    GREEN("green");

    companion object {
        fun fromKey(key: String): AccentOption = entries.firstOrNull { it.key == key } ?: PURPLE
    }
}

enum class KurdishFontOption(val key: String) {
    AMIRI_NASKH("amiri_naskh"),
    NOTO_NASKH("noto_naskh"),
    NOTO_SANS("noto_sans");

    companion object {
        fun fromKey(key: String): KurdishFontOption = entries.firstOrNull { it.key == key } ?: AMIRI_NASKH
    }
}

private val ReceiverShapes = Shapes(
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(10.dp),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

private fun resolveColorScheme(themeMode: ThemeMode, accent: AccentOption): ColorScheme {
    val primaryDark = when (accent) {
        AccentOption.PURPLE -> if (themeMode == ThemeMode.RECEIVER) RxPurpleNeon else AccentPurple
        AccentOption.BLUE -> AccentBlue
        AccentOption.RED -> AccentRed
        AccentOption.GREEN -> AccentGreen
    }
    val primaryLight = when (accent) {
        AccentOption.PURPLE -> AccentPurpleDark
        AccentOption.BLUE -> AccentBlueDark
        AccentOption.RED -> AccentRedDark
        AccentOption.GREEN -> AccentGreenDark
    }
    val primaryContainerDark = when (accent) {
        AccentOption.PURPLE -> if (themeMode == ThemeMode.RECEIVER) RxPurpleSelectedTop else AccentPurpleContainer
        AccentOption.BLUE -> AccentBlueContainer
        AccentOption.RED -> AccentRedContainer
        AccentOption.GREEN -> AccentGreenContainer
    }
    val onPrimaryDark = when {
        themeMode == ThemeMode.RECEIVER -> Color.White
        accent == AccentOption.PURPLE -> Color.White
        else -> Color(0xFF04131E)
    }

    return when (themeMode) {
        ThemeMode.RECEIVER -> darkColorScheme(
            primary = primaryDark,
            onPrimary = onPrimaryDark,
            primaryContainer = primaryContainerDark,
            onPrimaryContainer = RxTextPrimary,
            secondary = RxPurpleBright,
            onSecondary = Color(0xFF1A0730),
            secondaryContainer = RxVioletDeep,
            onSecondaryContainer = RxTextPrimary,
            tertiary = RxGreenOnline,
            onTertiary = Color(0xFF04200F),
            background = RxBlack,
            onBackground = RxTextPrimary,
            surface = RxSurfacePanel,
            onSurface = RxTextPrimary,
            surfaceVariant = RxSurfaceAlt,
            onSurfaceVariant = RxTextMuted,
            surfaceContainerLowest = RxBlack,
            surfaceContainerLow = RxCarbonBase,
            surfaceContainer = RxSurfacePanel,
            surfaceContainerHigh = RxSurfaceAlt,
            surfaceContainerHighest = RxSurfaceGlossTop,
            outline = RxSilverHairline,
            outlineVariant = Color(0xFF1F2433),
            error = RxRedOffline,
            onError = Color.White,
        )
        ThemeMode.DARK -> darkColorScheme(
            primary = primaryDark,
            onPrimary = onPrimaryDark,
            primaryContainer = primaryContainerDark,
            onPrimaryContainer = TextLightPrimary,
            secondary = WarmGold,
            onSecondary = Color(0xFF1F1402),
            secondaryContainer = WarmGoldContainer,
            onSecondaryContainer = TextLightPrimary,
            background = DeepNavyBg,
            onBackground = TextLightPrimary,
            surface = DeepNavySurface,
            onSurface = TextLightPrimary,
            surfaceVariant = DeepNavySurfaceVariant,
            onSurfaceVariant = TextLightMuted,
            outline = DeepNavyOutline,
            outlineVariant = Color(0xFF1E293B),
            error = Color(0xFFF87171),
            onError = Color(0xFF2B0707),
        )
        ThemeMode.AMOLED -> darkColorScheme(
            primary = primaryDark,
            onPrimary = onPrimaryDark,
            primaryContainer = primaryContainerDark,
            onPrimaryContainer = TextLightPrimary,
            secondary = WarmGold,
            onSecondary = Color(0xFF1F1402),
            secondaryContainer = WarmGoldContainer,
            onSecondaryContainer = TextLightPrimary,
            background = AmoledBg,
            onBackground = TextLightPrimary,
            surface = AmoledSurface,
            onSurface = TextLightPrimary,
            surfaceVariant = AmoledSurfaceVariant,
            onSurfaceVariant = TextLightMuted,
            outline = AmoledOutline,
            outlineVariant = Color(0xFF141821),
            error = Color(0xFFF87171),
            onError = Color(0xFF2B0707),
        )
        ThemeMode.LIGHT -> lightColorScheme(
            primary = primaryLight,
            onPrimary = Color.White,
            primaryContainer = primaryLight.copy(alpha = 0.14f),
            onPrimaryContainer = LightOnSurface,
            secondary = Color(0xFF9333EA),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFF3E8FF),
            onSecondaryContainer = Color(0xFF3B0764),
            background = LightBg,
            onBackground = LightOnSurface,
            surface = LightSurface,
            onSurface = LightOnSurface,
            surfaceVariant = LightSurfaceVariant,
            onSurfaceVariant = LightOnSurfaceMuted,
            outline = LightOutline,
            outlineVariant = Color(0xFFE2E8F0),
            error = Color(0xFFDC2626),
            onError = Color.White,
        )
    }
}

@Composable
fun KurdishIptvTheme(
    themeMode: ThemeMode = ThemeMode.RECEIVER,
    accent: AccentOption = AccentOption.PURPLE,
    fontOption: KurdishFontOption = KurdishFontOption.AMIRI_NASKH,
    content: @Composable () -> Unit,
) {
    val colorScheme = resolveColorScheme(themeMode, accent)
    val fontFamily = when (fontOption) {
        KurdishFontOption.AMIRI_NASKH -> AmiriNaskhFamily
        KurdishFontOption.NOTO_NASKH -> NotoNaskhArabicFamily
        KurdishFontOption.NOTO_SANS -> NotoSansArabicFamily
    }
    val appTypography = buildAppTypography(fontFamily)
    val shapes = if (themeMode == ThemeMode.RECEIVER) ReceiverShapes else AppShapes
    MaterialTheme(
        colorScheme = colorScheme,
        typography = appTypography,
        shapes = shapes,
    ) {
        ProvideTextStyle(value = appTypography.bodyLarge, content = content)
    }
}
