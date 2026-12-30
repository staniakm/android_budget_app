package com.example.internetapi.ui

import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
internal fun incomeColor(): Color =
    if (MaterialTheme.colorScheme.background.luminance() > 0.5f) Color(0xFF2E7D32) else Color(0xFF81C784)

@Composable
internal fun outcomeColor(): Color = MaterialTheme.colorScheme.error
