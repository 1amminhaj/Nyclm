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
    primary = RoyalNavy,
    onPrimary = Color.White,
    primaryContainer = RoyalNavyContainer,
    onPrimaryContainer = RoyalNavyDark,
    secondary = MissionEmerald,
    onSecondary = Color.White,
    secondaryContainer = MissionEmeraldContainer,
    onSecondaryContainer = MissionEmeraldDark,
    tertiary = SaffronAmber,
    onTertiary = Color.White,
    tertiaryContainer = SaffronAmberContainer,
    onTertiaryContainer = SaffronAmberDark,
    background = AlabasterBg,
    onBackground = InkPrimary,
    surface = SurfaceWhite,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceTinted,
    onSurfaceVariant = InkSecondary,
    outline = SurfaceBorder,
    outlineVariant = Color(0xFFE7ECF6),
    error = StatusError,
    onError = Color.White,
    errorContainer = StatusErrorContainer,
    onErrorContainer = Color(0xFF410002)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF9BB4FF),
    onPrimary = RoyalNavyDark,
    primaryContainer = Color(0xFF1D357A),
    onPrimaryContainer = RoyalNavyContainer,
    secondary = Color(0xFF7FD995),
    onSecondary = Color(0xFF063814),
    secondaryContainer = Color(0xFF114D22),
    onSecondaryContainer = MissionEmeraldContainer,
    tertiary = Color(0xFFFFB68A),
    onTertiary = Color(0xFF552100),
    tertiaryContainer = Color(0xFF783204),
    onTertiaryContainer = SaffronAmberContainer,
    background = MidnightBg,
    onBackground = DarkInkPrimary,
    surface = MidnightSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = MidnightSurfaceHigh,
    onSurfaceVariant = DarkInkSecondary,
    outline = MidnightBorder,
    outlineVariant = Color(0xFF1F2B47),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

val NyclmShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NyclmTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = NyclmShapes,
        content = content
    )
}
