package com.example.internetapi.ui

import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.Icons
import androidx.compose.material.IconButton
import androidx.compose.material.Icon
import androidx.compose.ui.res.stringResource
import com.example.internetapi.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Card
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate

data class MonthSwitcherLabels(
    val current: String,
    val isCurrentMonth: Boolean,
)

// Listed here, because the standalone month form is not available for every locale.
private val monthNames = listOf(
    "Styczeń", "Luty", "Marzec", "Kwiecień", "Maj", "Czerwiec",
    "Lipiec", "Sierpień", "Wrzesień", "Październik", "Listopad", "Grudzień"
)

fun monthSwitcherLabels(baseDate: LocalDate = LocalDate.now(), monthOffset: Int): MonthSwitcherLabels {
    val date = baseDate.withDayOfMonth(1).plusMonths(monthOffset.toLong())
    return MonthSwitcherLabels(
        current = "${monthNames[date.monthValue - 1]} ${date.year}",
        isCurrentMonth = monthOffset == 0,
    )
}

@Composable
fun UnifiedMonthSwitcher(
    labels: MonthSwitcherLabels,
    onPrevious: () -> Unit,
    onCurrent: () -> Unit,
    onNext: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth(), elevation = 4.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPrevious) {
                Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.previous_month))
            }
            TextButton(onClick = onCurrent) {
                Text(text = labels.current, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.button)
            }
            IconButton(onClick = onNext, enabled = !labels.isCurrentMonth) {
                Icon(Icons.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.next_month))
            }
        }
    }
}
