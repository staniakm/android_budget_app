package com.example.internetapi.ui

import androidx.compose.material3.ElevatedCard
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Spacing shared by the screens. */
internal object AppSpacing {
    val Screen = 16.dp
    val Item = 12.dp
}

/** The one card style of the app. A click is drawn inside the card, so the ripple keeps its corners. */
@Composable
internal fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    ElevatedCard(modifier = modifier.fillMaxWidth()) {
        Box(modifier = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)) {
            content()
        }
    }
}

/** Said in place of a list which was loaded and has nothing in it. */
@Composable
internal fun EmptyState(message: String, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Decorative, the message says it all.
        Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(40.dp), tint = color)
        Text(text = message, color = color, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    }
}

/** A form field which opens a list of options on a tap anywhere on it. */
@Composable
internal fun <T> SelectField(
    label: String,
    value: String,
    options: List<T>,
    onSelect: (T) -> Unit,
    option: @Composable (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            modifier = Modifier.fillMaxWidth(),
            label = { Text(text = label) },
            readOnly = true,
            singleLine = true
        )
        // The read-only field consumes taps, so they are caught above it.
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { expanded = true }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { item ->
                DropdownMenuItem(
                    onClick = {
                        onSelect(item)
                        expanded = false
                    },
                    text = {
                        option(item)
                    }
                )
            }
        }
    }
}

/** Said in place of a list which failed to load, until it is loaded again. */
@Composable
internal fun ErrorState(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Decorative, the message says it all.
        Icon(
            Icons.Filled.Warning,
            contentDescription = null,
            modifier = Modifier.size(40.dp),
            tint = MaterialTheme.colorScheme.error
        )
        Text(text = message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        Button(onClick = onRetry) { Text(text = "Spróbuj ponownie") }
    }
}
