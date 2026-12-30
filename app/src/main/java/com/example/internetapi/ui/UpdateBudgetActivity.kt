package com.example.internetapi.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import com.example.internetapi.ui.theme.InternetApiTheme
import com.example.internetapi.config.formatMoney
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.viewModels
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.internetapi.config.MoneyFormatter.df
import com.example.internetapi.functions.getSerializableCompat
import com.example.internetapi.models.InvoiceDetails
import com.example.internetapi.models.*
import com.example.internetapi.ui.viewModel.BudgetViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.math.BigDecimal

@AndroidEntryPoint
class UpdateBudgetActivity : AppCompatActivity() {
    private val TAG: String = "UpdateBudgetActivity"

    private val budgetViewModel: BudgetViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val budget = intent.extras?.getSerializableCompat("budget", MonthBudget::class.java)
        if (budget == null) {
            Log.e(TAG, "Missing MonthBudget in extras under key 'budget'")
            setResult(RESULT_CANCELED)
            finish()
            return
        }

        setContent {
            InternetApiTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    UpdateBudgetScreen(
                        viewModel = budgetViewModel,
                        budget = budget,
                        onFinished = { result ->
                            if (result != null) {
                                val data = Intent().apply { putExtra("result", result) }
                                setResult(RESULT_OK, data)
                            } else {
                                setResult(RESULT_CANCELED)
                            }
                            finish()
                        }
                    )
                }
            }
        }
    }
}

private object UpdateBudgetDefaults {
    const val CardPadding = 14
}

@Composable
internal fun UpdateBudgetScreen(
    viewModel: BudgetViewModel,
    budget: MonthBudget,
    onFinished: (UpdateBudgetResponse?) -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val failedUpdateBudgetMessage = stringResource(id = com.example.internetapi.R.string.error_failed_update_budget_data)

    fun showMessage(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    val itemsLiveData = remember(budget.budgetId) { viewModel.getBudgetItems(budget.budgetId) }
    val itemsResource = observeResource(itemsLiveData)

    var plannedDialogOpen by rememberSaveable(budget.budgetId) { mutableStateOf(false) }
    var plannedText by rememberSaveable(budget.budgetId) { mutableStateOf(df.format(budget.planned)) }

    var updateKey by rememberSaveable(budget.budgetId) { mutableStateOf(0) }
    var updatePlanned by remember { mutableStateOf<BigDecimal?>(null) }
    val updateLiveData = remember(updateKey) {
        val planned = updatePlanned
        if (updateKey == 0 || planned == null) null
        else viewModel.updateBudget(UpdateBudgetRequest(budget.budgetId, planned))
    }
    val updateResource = observeResource(updateLiveData)

    LaunchedEffect(itemsResource?.status) {
        if (itemsResource?.status == Status.ERROR) showMessage("Nie udało się wczytać pozycji budżetu")
    }

    LaunchedEffect(updateResource?.status) {
        when (updateResource?.status) {
            Status.ERROR -> showMessage(failedUpdateBudgetMessage)
            Status.SUCCESS -> onFinished(updateResource.data)
            else -> Unit
        }
    }

    val listItems = itemsResource?.data ?: emptyList()
    val isLoadingItems = itemsResource?.status == Status.LOADING
    val isUpdating = updateResource?.status == Status.LOADING

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(AppSpacing.Screen),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.Item)
            ) {
                item {
                    BudgetHeader(
                        budget = budget,
                        onEditPlanned = {
                            plannedText = df.format(budget.planned)
                            plannedDialogOpen = true
                        }
                    )
                }

                items(listItems, key = { it.invoiceItemId }) { item ->
                    BudgetItemCard(item = item)
                }
            }

            if (isLoadingItems || isUpdating) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }
    }

    if (plannedDialogOpen) {
        AlertDialog(
            onDismissRequest = { plannedDialogOpen = false },
            title = { Text(text = "Zmień planowaną kwotę") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(text = "Wydane: ${formatMoney(budget.spent)}")
                    OutlinedTextField(
                        value = plannedText,
                        onValueChange = { plannedText = it },
                        label = { Text(text = "Plan") },
                        trailingIcon = { Text("zł") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isUpdating
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val raw = plannedText.trim()
                        val value = raw.replace(',', '.').toBigDecimalOrNull()
                        if (value == null) {
                            showMessage("Wartość $raw nie jest liczbą")
                            return@TextButton
                        }
                        updatePlanned = value
                        updateKey += 1
                        plannedDialogOpen = false
                    },
                    enabled = !isUpdating
                ) {
                    Text(text = stringResource(id = com.example.internetapi.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { plannedDialogOpen = false },
                    enabled = !isUpdating
                ) {
                    Text(text = stringResource(id = com.example.internetapi.R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun BudgetHeader(
    budget: MonthBudget,
    onEditPlanned: () -> Unit,
) {
    AppCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(UpdateBudgetDefaults.CardPadding.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CategoryBadge(budget.category, 36.dp)
                Text(
                    text = budget.category,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeaderColumn(
                    stringResource(id = com.example.internetapi.R.string.money_spend),
                    formatMoney(budget.spent),
                    Modifier.weight(1f)
                )
                HeaderColumn(
                    stringResource(id = com.example.internetapi.R.string.money_planned),
                    formatMoney(budget.planned),
                    Modifier.weight(1f)
                )
                HeaderColumn("Wykorzystano", "${budget.percentage}%", Modifier.weight(1f))
            }

            TextButton(onClick = onEditPlanned, modifier = Modifier.align(Alignment.End)) {
                Text(text = stringResource(id = com.example.internetapi.R.string.edit))
            }
        }
    }
}

@Composable
private fun HeaderColumn(label: String, value: String, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(text = label, style = MaterialTheme.typography.bodySmall)
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun BudgetItemCard(item: InvoiceDetails) {
    ProductRow(item.productName, item.totalPrice, item.quantity, item.price, item.discount)
}
