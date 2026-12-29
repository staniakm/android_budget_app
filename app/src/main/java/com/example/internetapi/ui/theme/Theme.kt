package com.example.internetapi.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.MaterialTheme
import androidx.compose.material.darkColors
import androidx.compose.material.lightColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColors(
    primary = Color(0xFF1F3A5F),
    primaryVariant = Color(0xFF142944),
    secondary = Color(0xFF00796B),
    onSecondary = Color.White,
    // Slightly grey, so the white cards stand out.
    background = Color(0xFFF2F4F7)
)

private val DarkColors = darkColors(
    primary = Color(0xFF90CAF9),
    primaryVariant = Color(0xFF142944),
    secondary = Color(0xFF80CBC4)
)

@Composable
fun InternetApiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(colors = if (darkTheme) DarkColors else LightColors, content = content)
}
