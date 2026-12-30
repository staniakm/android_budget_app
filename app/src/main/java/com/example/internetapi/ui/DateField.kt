package com.example.internetapi.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import com.example.internetapi.R
import com.example.internetapi.functions.createDialogDatePicker
import com.example.internetapi.functions.toLocalDate
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("pl", "PL"))

/** "28 grudnia 2026"; text that is not yyyy-MM-dd is kept as it is. */
internal fun formatDay(date: String): String =
    runCatching { formatDay(LocalDate.parse(date)) }.getOrDefault(date)

internal fun formatDay(date: LocalDate): String = date.format(dayFormatter)

/** A field showing the chosen day, with the calendar in a dialog of its own. */
@Composable
internal fun DateField(date: LocalDate, onDateChange: (LocalDate) -> Unit) {
    var showPicker by rememberSaveable { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = formatDay(date),
            onValueChange = {},
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(id = R.string.label_date)) },
            readOnly = true,
            singleLine = true
        )
        // The read-only field consumes taps, so they are caught above it.
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { showPicker = true }
        )
    }

    if (showPicker) {
        var picked by rememberSaveable { mutableStateOf(date.toEpochDay()) }
        AlertDialog(
            onDismissRequest = { showPicker = false },
            text = {
                AndroidView(
                    modifier = Modifier.fillMaxWidth(),
                    factory = { context ->
                        val start = LocalDate.ofEpochDay(picked)
                        createDialogDatePicker(context).apply {
                            init(start.year, start.monthValue - 1, start.dayOfMonth) { picker, _, _, _ ->
                                picked = picker.toLocalDate().toEpochDay()
                            }
                        }
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDateChange(LocalDate.ofEpochDay(picked))
                    showPicker = false
                }) {
                    Text(text = stringResource(id = R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text(text = stringResource(id = R.string.cancel))
                }
            }
        )
    }
}
