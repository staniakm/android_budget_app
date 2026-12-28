package com.example.internetapi.ui

import androidx.compose.material.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
internal fun incomeColor(): Color =
    if (MaterialTheme.colors.isLight) Color(0xFF2E7D32) else Color(0xFF81C784)

@Composable
internal fun outcomeColor(): Color = MaterialTheme.colors.error
