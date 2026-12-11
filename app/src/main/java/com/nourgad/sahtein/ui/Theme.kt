package com.nourgad.sahtein.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

val Lime = Color(0xFFC6F432)
val Green = Color(0xFF3FBF6F)
val Amber = Color(0xFFFFB547)
val Red = Color(0xFFFF5D5D)
val Blue = Color(0xFF4DA3FF)
val Purple = Color(0xFFA98BFF)
val Grey = Color(0xFF9AA0A6)

private val Dark = darkColorScheme(
    primary = Lime,
    onPrimary = Color(0xFF111507),
    primaryContainer = Color(0xFF26300D),
    onPrimaryContainer = Color(0xFFE6FFA3),
    secondary = Color(0xFF9FD86B),
    onSecondary = Color(0xFF111507),
    secondaryContainer = Color(0xFF232A1A),
    onSecondaryContainer = Color(0xFFDDF0C8),
    tertiary = Amber,
    background = Color(0xFF0C0E0D),
    onBackground = Color(0xFFF1F4F0),
    surface = Color(0xFF0C0E0D),
    onSurface = Color(0xFFF1F4F0),
    surfaceVariant = Color(0xFF181C1A),
    onSurfaceVariant = Color(0xFF9BA49F),
    surfaceContainer = Color(0xFF131614),
    surfaceContainerHigh = Color(0xFF1C201E),
    surfaceContainerHighest = Color(0xFF232826),
    outline = Color(0xFF2F3532),
    outlineVariant = Color(0xFF242927),
    error = Red,
)

private val Light = lightColorScheme(
    primary = Color(0xFF4A7300),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDF59A),
    onPrimaryContainer = Color(0xFF172300),
    secondary = Color(0xFF55703A),
    secondaryContainer = Color(0xFFE3EED6),
    tertiary = Color(0xFFB86E00),
    background = Color(0xFFF4F6F1),
    onBackground = Color(0xFF141714),
    surface = Color(0xFFF4F6F1),
    onSurface = Color(0xFF141714),
    surfaceVariant = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFF5E6660),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEDF1E8),
    outline = Color(0xFFD5DCD2),
    outlineVariant = Color(0xFFE3E8E0),
    error = Color(0xFFD64545),
)

private val base = Typography()
private val AppType = Typography(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
)

@Composable
fun isDarkTheme(mode: String): Boolean = mode == "dark" || (mode == "system" && isSystemInDarkTheme())

@Composable
fun SahteinTheme(mode: String = "dark", content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isDarkTheme(mode)) Dark else Light,
        typography = AppType,
        shapes = Shapes(small = RoundedCornerShape(14.dp), medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(28.dp)),
        content = content,
    )
}
