package com.example.internetapi.ui

import androidx.compose.material3.TextButton
import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.internetapi.R
import com.example.internetapi.config.formatMoney
import com.example.internetapi.models.Account
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId

internal object InvestmentDefaults {
    val ScreenPadding = AppSpacing.Screen
    val ItemSpacing = AppSpacing.Item
    val CardPadding = 16.dp
    val LineSpacing = 6.dp
    val FabSpace = 88.dp
}

internal fun BigDecimal.asMoney(): String = formatMoney(this)

@Composable
internal fun accountName(accounts: List<Account>, accountId: Int): String =
    accounts.firstOrNull { it.id == accountId }?.name
        ?: stringResource(id = R.string.deposit_account_unknown, accountId)

@Composable
internal fun <T> InvestmentList(
    items: List<T>?,
    emptyMessage: Int,
    key: (T) -> Any,
    error: String?,
    onRetry: () -> Unit,
    state: LazyListState = rememberLazyListState(),
    card: @Composable (T) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = state,
        contentPadding = PaddingValues(
            start = InvestmentDefaults.ScreenPadding,
            top = InvestmentDefaults.ScreenPadding,
            end = InvestmentDefaults.ScreenPadding,
            bottom = InvestmentDefaults.FabSpace
        ),
        verticalArrangement = Arrangement.spacedBy(InvestmentDefaults.ItemSpacing)
    ) {
        // The list loaded before stays under the error.
        if (error != null) {
            item { ErrorState(error, onRetry = onRetry) }
        } else if (items != null && items.isEmpty()) {
            item { EmptyState(stringResource(id = emptyMessage)) }
        }
        items(items.orEmpty(), key = key) { card(it) }
    }
}

@Composable
internal fun InvestmentCard(content: @Composable () -> Unit) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(InvestmentDefaults.CardPadding),
            verticalArrangement = Arrangement.spacedBy(InvestmentDefaults.LineSpacing)
        ) {
            content()
        }
    }
}

@Composable
internal fun LabelValue(label: Int, value: String, bold: Boolean = false) {
    LabelValue(label = stringResource(id = label), value = value, bold = bold)
}

@Composable
internal fun LabelValue(label: String, value: String, bold: Boolean = false) {
    val weight = if (bold) FontWeight.Bold else FontWeight.Normal
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = label, modifier = Modifier.weight(1f), fontWeight = weight)
        // A long value may not squeeze the label out on narrow screens or with large fonts.
        Text(
            text = value,
            modifier = Modifier.layout { measurable, constraints ->
                val maxWidth = (constraints.maxWidth * 0.6f).toInt()
                val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = maxWidth))
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            },
            fontWeight = weight,
            textAlign = TextAlign.End
        )
    }
}

@Composable
internal fun SwitchRow(
    label: Int,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text = stringResource(id = label), modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled, modifier = modifier)
    }
}

@Composable
internal fun AccountSelector(
    accounts: List<Account>,
    selectedId: Int?,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    OptionSelector(
        label = R.string.deposit_account,
        options = accounts,
        selected = accounts.firstOrNull { it.id == selectedId },
        text = { accountOption(it) },
        enabled = enabled,
        onSelect = { onSelect(it.id) },
        modifier = modifier
    )
}

/** The [modifier] is applied to the button. */
@Composable
internal fun <T> OptionSelector(
    label: Int,
    options: List<T>,
    selected: T?,
    text: @Composable (T) -> String,
    enabled: Boolean,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text = stringResource(id = label), modifier = Modifier.weight(1f))
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                enabled = enabled && options.isNotEmpty(),
                modifier = modifier
            ) {
                Text(text = selected?.let { text(it) } ?: stringResource(id = R.string.deposit_choose))
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        onClick = {
                            onSelect(option)
                            expanded = false
                        },
                        text = {
                            Text(text = text(option))
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun accountOption(account: Account): String =
    stringResource(id = R.string.deposit_account_option, account.name, account.moneyAmount.asMoney())

@Composable
internal fun DecimalField(label: Int, value: String, enabled: Boolean, onValueChange: (String) -> Unit) {
    DecimalField(label = stringResource(id = label), value = value, enabled = enabled, onValueChange = onValueChange)
}

@Composable
internal fun DecimalField(
    label: String,
    value: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = true,
        label = { Text(text = label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    )
}

@Composable
internal fun DateRow(
    label: Int,
    date: LocalDate?,
    placeholder: Int,
    enabled: Boolean,
    initial: LocalDate,
    onSelect: (LocalDate) -> Unit,
    min: LocalDate? = null,
    max: LocalDate? = null
) {
    val context = LocalContext.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text = stringResource(id = label), modifier = Modifier.weight(1f))
        OutlinedButton(
            onClick = {
                val shown = date ?: initial
                DatePickerDialog(
                    context,
                    { _, year, month, day -> onSelect(LocalDate.of(year, month + 1, day)) },
                    shown.year,
                    shown.monthValue - 1,
                    shown.dayOfMonth
                ).apply {
                    min?.let { datePicker.minDate = it.toEpochMillis() }
                    max?.let { datePicker.maxDate = it.toEpochMillis() }
                }.show()
            },
            enabled = enabled
        ) {
            Text(text = date?.let(::formatDay) ?: stringResource(id = placeholder))
        }
    }
}

private fun LocalDate.toEpochMillis(): Long = atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

@Composable
internal fun DetailsToggle(expanded: Boolean, onToggle: () -> Unit) {
    TextButton(onClick = onToggle) {
        Text(text = stringResource(id = if (expanded) R.string.hide_details else R.string.show_details))
    }
}
