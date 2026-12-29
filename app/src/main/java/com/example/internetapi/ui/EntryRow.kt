package com.example.internetapi.ui

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Card
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** A one-line entry of an account: what it is and how much. */
@Composable
internal fun EntryRow(
    name: String,
    amount: String,
    modifier: Modifier = Modifier,
    leading: @Composable () -> Unit = {},
    amountColor: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
    trailing: (@Composable () -> Unit)? = null,
) {
    AppCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // The menu button brings its own space.
                .padding(start = 12.dp, end = if (trailing == null) 12.dp else 0.dp)
                .padding(vertical = if (trailing == null) 12.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            leading()
            Text(text = name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.body1)
            Text(text = amount, color = amountColor, style = MaterialTheme.typography.body1, fontWeight = FontWeight.SemiBold)
            trailing?.invoke()
        }
    }
}

@Composable
internal fun DayHeader(date: String) {
    Text(text = formatDay(date), style = MaterialTheme.typography.subtitle2)
}
