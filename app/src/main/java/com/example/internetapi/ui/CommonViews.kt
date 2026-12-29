package com.example.internetapi.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.Card
import androidx.compose.material.ContentAlpha
import androidx.compose.material.Icon
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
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
    Card(modifier = modifier.fillMaxWidth(), elevation = 3.dp) {
        Box(modifier = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)) {
            content()
        }
    }
}

/** Said in place of a list which was loaded and has nothing in it. */
@Composable
internal fun EmptyState(message: String, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colors.onBackground.copy(alpha = ContentAlpha.medium)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Decorative, the message says it all.
        Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(40.dp), tint = color)
        Text(text = message, color = color, style = MaterialTheme.typography.body1, textAlign = TextAlign.Center)
    }
}
