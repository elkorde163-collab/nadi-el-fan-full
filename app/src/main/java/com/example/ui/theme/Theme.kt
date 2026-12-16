package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp

private val NadiDarkColorScheme = darkColorScheme(
    primary = PrimaryViolet,
    onPrimary = PrimaryIvory,
    primaryContainer = DeepRoyalViolet,
    onPrimaryContainer = PrimaryIvory,
    secondary = ChampagneGold,
    onSecondary = ObsidianBg,
    secondaryContainer = ElevatedAubergine,
    onSecondaryContainer = ChampagneGold,
    tertiary = SoftOrchid,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = PrimaryIvory,
    surface = AubergineSurface,
    onSurface = PrimaryIvory,
    surfaceVariant = ElevatedAubergine,
    onSurfaceVariant = SecondaryMist,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = MidnightViolet,
    surfaceContainer = AubergineSurface,
    surfaceContainerHigh = ElevatedAubergine,
    outline = VelvetBorder,
    outlineVariant = VelvetBorder,
    error = LiveCrimson,
    onError = PrimaryIvory
)

private val NadiLightColorScheme = lightColorScheme(
    primary = RoyalPurple,
    onPrimary = ChampagneLightSurface,
    primaryContainer = ChampagneLightContainer,
    onPrimaryContainer = DeepObsidianText,
    secondary = BurnishedGold,
    onSecondary = ChampagneLightSurface,
    secondaryContainer = ChampagneLightContainer,
    onSecondaryContainer = DeepObsidianText,
    tertiary = PrimaryViolet,
    onTertiary = ChampagneLightSurface,
    background = ChampagneLightBg,
    onBackground = DeepObsidianText,
    surface = ChampagneLightSurface,
    onSurface = DeepObsidianText,
    surfaceVariant = ChampagneLightContainer,
    onSurfaceVariant = MutedSlateText,
    surfaceContainerLowest = ChampagneLightBg,
    surfaceContainerLow = ChampagneLightSurface,
    surfaceContainer = ChampagneLightSurface,
    surfaceContainerHigh = ChampagneLightContainer,
    outline = LightBorder,
    outlineVariant = LightBorder,
    error = LiveCrimson,
    onError = ChampagneLightSurface
)

val NadiShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun NadiElFanTheme(
    darkTheme: Boolean = true,
    isArabic: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) NadiDarkColorScheme else NadiLightColorScheme
    val typography = remember(isArabic) { nadiTypography(isArabic) }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        shapes = NadiShapes,
        content = content
    )
}
