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

private val StudyLightColorScheme = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = Color.White,
    primaryContainer = IndigoContainerLight,
    onPrimaryContainer = IndigoDeep,
    secondary = TealAccent,
    onSecondary = Color.White,
    secondaryContainer = TealContainerLight,
    onSecondaryContainer = Color(0xFF064E47),
    tertiary = AmberWarning,
    onTertiary = Color(0xFF2B1900),
    tertiaryContainer = AmberContainerLight,
    error = CrimsonDanger,
    onError = Color.White,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceMuted,
    outline = LightOutline
)

private val StudyDarkColorScheme = darkColorScheme(
    primary = IndigoLight,
    onPrimary = IndigoDeep,
    primaryContainer = IndigoContainerDark,
    onPrimaryContainer = Color(0xFFE4E6FF),
    secondary = TealBright,
    onSecondary = Color(0xFF042F2B),
    secondaryContainer = TealContainerDark,
    onSecondaryContainer = Color(0xFFB3F7EE),
    tertiary = AmberWarning,
    onTertiary = Color(0xFF2B1900),
    error = CrimsonLight,
    onError = Color(0xFF450909),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceMuted,
    outline = DarkOutline
)

val StudyPlannerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun StudyPlannerTheme(
    darkThemePreference: String = "system",
    content: @Composable () -> Unit
) {
    val useDark = when (darkThemePreference) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (useDark) StudyDarkColorScheme else StudyLightColorScheme,
        typography = StudyPlannerTypography,
        shapes = StudyPlannerShapes,
        content = content
    )
}
