package com.nourgad.sahtein.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

val Green = Color(0xFF1F7A5A)
val Amber = Color(0xFFE59E1A)
val Red = Color(0xFFD64545)
val Blue = Color(0xFF3B7DD8)
val Purple = Color(0xFF8A5CD1)
val Grey = Color(0xFF9AA0A6)

private val Light = lightColorScheme(
    primary = Color(0xFF07684E), onPrimary = Color.White,
    primaryContainer = Color(0xFFDDF4E6), onPrimaryContainer = Color(0xFF124B36),
    secondary = Color(0xFF52675A), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE5EBE4), onSecondaryContainer = Color(0xFF233B2F),
    tertiary = Color(0xFF685890), tertiaryContainer = Color(0xFFEDE7FB), onTertiaryContainer = Color(0xFF3A2B59),
    background = Color(0xFFF4F7F3), onBackground = Color(0xFF17251D),
    surface = Color.White, onSurface = Color(0xFF17251D),
    surfaceVariant = Color(0xFFE7EEE8), onSurfaceVariant = Color(0xFF485B4D),
    outline = Color(0xFF75877B), outlineVariant = Color(0xFFDCE6DE),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFCAFA65), onPrimary = Color(0xFF233500),
    primaryContainer = Color(0xFF293C20), onPrimaryContainer = Color(0xFFDBF9B6),
    secondary = Color(0xFFAEC8B4), onSecondary = Color(0xFF1A3624),
    secondaryContainer = Color(0xFF28372E), onSecondaryContainer = Color(0xFFD5E9DB),
    tertiary = Color(0xFFD3BDFF), tertiaryContainer = Color(0xFF3A3052), onTertiaryContainer = Color(0xFFEFE4FF),
    background = Color(0xFF101713), onBackground = Color(0xFFE8F0E9),
    surface = Color(0xFF1C2620), onSurface = Color(0xFFE8F0E9),
    surfaceVariant = Color(0xFF2A3830), onSurfaceVariant = Color(0xFFBCCDC0),
    outline = Color(0xFF8B9F90), outlineVariant = Color(0xFF35463A),
)

private val baseTypography = Typography()
private val BentoTypography = baseTypography.copy(
    headlineLarge = baseTypography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
    headlineSmall = baseTypography.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLarge = baseTypography.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = baseTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = baseTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
)

@Composable
fun bentoDark(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.3f

@Composable
fun SahteinTheme(mode: String = "system", content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (mode == "dark" || (mode == "system" && isSystemInDarkTheme())) Dark else Light,
        typography = BentoTypography,
        shapes = Shapes(small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(26.dp), extraLarge = RoundedCornerShape(30.dp)),
        content = content,
    )
}
