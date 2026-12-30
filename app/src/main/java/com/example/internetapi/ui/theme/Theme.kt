package com.example.internetapi.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Every surface role is set, because the Material 3 defaults are tinted violet.
private val LightColors = lightColorScheme(
    primary = Color(0xFF1F3A5F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3E4F7),
    onPrimaryContainer = Color(0xFF142944),
    inversePrimary = Color(0xFF90CAF9),
    secondary = Color(0xFF00796B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC4E8E3),
    onSecondaryContainer = Color(0xFF00201C),
    tertiary = Color(0xFF00796B),
    onTertiary = Color.White,
    // Slightly grey, so the white cards stand out.
    background = Color(0xFFF2F4F7),
    onBackground = Color(0xFF1B1C1E),
    surface = Color.White,
    onSurface = Color(0xFF1B1C1E),
    surfaceVariant = Color(0xFFE7E9ED),
    onSurfaceVariant = Color(0xFF55585E),
    surfaceTint = Color(0xFF1F3A5F),
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFDDDFE3),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFE9EBEF),
    inverseSurface = Color(0xFF303133),
    inverseOnSurface = Color(0xFFF1F1F3),
    outline = Color(0xFF75787E),
    outlineVariant = Color(0xFFC6C8CD)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF90CAF9),
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF1F3A5F),
    onPrimaryContainer = Color(0xFFD3E4F7),
    inversePrimary = Color(0xFF1F3A5F),
    secondary = Color(0xFF80CBC4),
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF00504A),
    onSecondaryContainer = Color(0xFFC4E8E3),
    tertiary = Color(0xFF80CBC4),
    onTertiary = Color.Black,
    background = Color(0xFF121212),
    onBackground = Color(0xFFE4E4E6),
    surface = Color(0xFF1C1C1C),
    onSurface = Color(0xFFE4E4E6),
    surfaceVariant = Color(0xFF333436),
    onSurfaceVariant = Color(0xFFC4C6CA),
    surfaceTint = Color(0xFF90CAF9),
    surfaceBright = Color(0xFF393939),
    surfaceDim = Color(0xFF121212),
    surfaceContainerLowest = Color(0xFF0D0D0D),
    surfaceContainerLow = Color(0xFF1C1C1C),
    surfaceContainer = Color(0xFF222222),
    surfaceContainerHigh = Color(0xFF292929),
    surfaceContainerHighest = Color(0xFF343434),
    inverseSurface = Color(0xFFE4E4E6),
    inverseOnSurface = Color(0xFF303133),
    outline = Color(0xFF8E9196),
    outlineVariant = Color(0xFF45474B)
)

@Composable
fun InternetApiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
}
