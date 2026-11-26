package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = ForestGreen,
    onPrimary = SolarYellowBright,
    primaryContainer = SageContainer,
    onPrimaryContainer = OnSageContainer,
    secondary = AmberGold,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFEF08A),
    onSecondaryContainer = Color(0xFF3F2B00),
    tertiary = Color(0xFF15803D),
    onTertiary = Color.White,
    background = OffWhiteCanvas,
    onBackground = TextCharcoal,
    surface = WarmSurface,
    onSurface = TextCharcoal,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = TextMuted,
    outline = OutlineStone,
    error = CrimsonAlert,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = OnCrimsonContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = SolarYellow,
    onPrimary = Color(0xFF141102),
    primaryContainer = GoldContainerDark,
    onPrimaryContainer = OnGoldContainerDark,
    secondary = AmberGoldBright,
    onSecondary = Color(0xFF1A1002),
    secondaryContainer = Color(0xFF2B2006),
    onSecondaryContainer = Color(0xFFFDE68A),
    tertiary = SuccessEmerald,
    onTertiary = Color(0xFF042410),
    tertiaryContainer = Color(0xFF0B3B1E),
    onTertiaryContainer = Color(0xFFBBF7D0),
    background = ObsidianBlack,
    onBackground = CarbonTextPrimary,
    surface = CarbonSurface,
    onSurface = CarbonTextPrimary,
    surfaceVariant = CarbonSurfaceVariant,
    onSurfaceVariant = CarbonTextMuted,
    outline = CarbonOutline,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF5C1515),
    onErrorContainer = Color(0xFFFEE2E2)
)

val EquiShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun EquiGestaoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = EquiTypography,
        shapes = EquiShapes,
        content = content
    )
}
