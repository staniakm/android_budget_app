package com.example.internetapi.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.Box
import com.example.internetapi.ui.theme.InternetApiTheme
import com.example.internetapi.config.formatMoney
import androidx.lifecycle.LiveData
import com.example.internetapi.api.Resource
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.activity.result.contract.ActivityResultContracts
import com.example.internetapi.functions.getSerializableExtraCompat
import com.example.internetapi.global.MonthSelector
import com.example.internetapi.models.Budget
import com.example.internetapi.models.MonthBudget
import com.example.internetapi.models.Status
import com.example.internetapi.models.UpdateBudgetResponse
import com.example.internetapi.ui.viewModel.BudgetViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class BudgetActivity : AppCompatActivity() {
    private val viewModel: BudgetViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            InternetApiTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    BudgetScreen(
                        viewModel = viewModel,
                        onOpenUpdateBudget = { item, launcher ->
                            Intent(this, UpdateBudgetActivity::class.java).apply {
                                putExtra("budget", item)
                            }.let { launcher.launch(it) }
                        }
                    )
                }
            }
        }
    }
}

private object BudgetDefaults {
    const val CardPadding = 16
    const val CardInnerSpacing = 10
}

@Composable
internal fun BudgetScreen(
    viewModel: BudgetViewModel,
    onOpenUpdateBudget: (MonthBudget, androidx.activity.result.ActivityResultLauncher<Intent>) -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var refreshKey by rememberSaveable { mutableStateOf(0) }
    var overrides by remember { mutableStateOf<Map<Int, UpdateBudgetResponse>>(emptyMap()) }
    var totalPlannedOverride by remember { mutableStateOf<java.math.BigDecimal?>(null) }

    val budgetsLiveData = remember(refreshKey) { viewModel.getBudgets() }
    val budgetsResource = observeResource(budgetsLiveData)

    // Not saved, so a recreated screen does not send the recalculation again.
    var recalcLiveData by remember { mutableStateOf<LiveData<Resource<Budget>>?>(null) }
    val recalcResource = observeResource(recalcLiveData)
    // The recalculation response replaces the loaded budget until the month changes.
    var recalculated by remember { mutableStateOf<Budget?>(null) }

    // A late result of the previous month must not be shown.
    fun dropMonthData() {
        overrides = emptyMap()
        totalPlannedOverride = null
        recalculated = null
        recalcLiveData = null
    }

    fun showMessage(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val updated = result.data?.getSerializableExtraCompat("result", UpdateBudgetResponse::class.java)
            if (updated != null) {
                overrides = overrides + (updated.budgetId to updated)
                totalPlannedOverride = updated.monthPlanned
            }
        }
    }

    LaunchedEffect(recalcResource?.status) {
        when (recalcResource?.status) {
            Status.SUCCESS -> {
                overrides = emptyMap()
                totalPlannedOverride = null
                recalculated = recalcResource.data
                recalcLiveData = null
            }
            Status.ERROR -> {
                recalcLiveData = null
                showMessage("Nie udało się przeliczyć budżetu")
            }
            else -> Unit
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            UnifiedMonthSwitcher(
                labels = monthSwitcherLabels(monthOffset = MonthSelector.month),
                onPrevious = {
                    MonthSelector.previous()
                    dropMonthData()
                    refreshKey += 1
                },
                onCurrent = {
                    if (MonthSelector.month != 0) {
                        MonthSelector.current()
                        dropMonthData()
                        refreshKey += 1
                    }
                },
                onNext = {
                    if (MonthSelector.month < 0) {
                        MonthSelector.next()
                        dropMonthData()
                        refreshKey += 1
                    }
                }
            )

            val budget = recalculated ?: budgetsResource?.data
            val displayedBudgets = budget?.budgets
                ?.map { item ->
                    overrides[item.budgetId]?.let { updated ->
                        item.copy(planned = updated.planned, percentage = updated.percentage)
                    } ?: item
                }
                ?: emptyList()

            val totalEarned = budget?.totalEarned
            val totalSpend = budget?.totalSpend
            val totalPlanned = totalPlannedOverride ?: budget?.totalPlanned

            BudgetTotals(
                totalEarned = totalEarned?.let(::formatMoney) ?: "-",
                totalPlanned = totalPlanned?.let(::formatMoney) ?: "-",
                totalSpend = totalSpend?.let(::formatMoney) ?: "-",
                onRecalculate = {
                    // Overlapping requests for one month may collide on the server.
                    if (recalcLiveData == null) recalcLiveData = viewModel.recalculateBudgets()
                }
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(AppSpacing.Screen),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.Item)
            ) {
                // A successful recalculation after a failed load has brought the data.
                if (budgetsResource?.status == Status.ERROR && recalculated == null) {
                    item { ErrorState("Nie udało się wczytać budżetu", onRetry = { refreshKey += 1 }) }
                }
                if (budgetsResource?.status == Status.LOADING) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                } else if (budget != null && displayedBudgets.isEmpty()) {
                    item {
                        EmptyState("Brak budżetu na ten miesiąc")
                    }
                }

                items(displayedBudgets) { item ->
                    MonthBudgetCard(
                        budget = item,
                        onClick = { onOpenUpdateBudget(item, launcher) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BudgetTotals(
    totalEarned: String,
    totalPlanned: String,
    totalSpend: String,
    onRecalculate: () -> Unit
) {
    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, top = 12.dp, end = 12.dp)
    ) {
        Column(modifier = Modifier.padding(start = 12.dp, top = 12.dp, end = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TotalColumn(com.example.internetapi.R.string.money_earned, totalEarned, Modifier.weight(1f))
                TotalColumn(com.example.internetapi.R.string.money_planned, totalPlanned, Modifier.weight(1f))
                TotalColumn(com.example.internetapi.R.string.money_spend, totalSpend, Modifier.weight(1f))
            }
            TextButton(onClick = onRecalculate, modifier = Modifier.align(Alignment.End)) {
                Text(text = stringResource(id = com.example.internetapi.R.string.recalculate))
            }
        }
    }
}

@Composable
private fun TotalColumn(label: Int, value: String, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(text = stringResource(id = label), style = MaterialTheme.typography.bodySmall)
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun MonthBudgetCard(
    budget: MonthBudget,
    onClick: () -> Unit
) {
    val spendIsOverPlanned = budget.spent > budget.planned
    val progressColor = if (spendIsOverPlanned) outcomeColor() else categoryStyle(budget.category).color

    AppCard(onClick = onClick) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryBadge(budget.category, 28.dp)
                Text(
                    text = budget.category,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(text = "${budget.percentage}%", style = MaterialTheme.typography.bodyMedium)
            }
            LinearProgressIndicator(
                progress = { budget.percentage.coerceIn(0, 100) / 100f },
                modifier = Modifier.fillMaxWidth(),
                color = progressColor
            )
            Text(
                text = "${formatMoney(budget.spent)} z ${formatMoney(budget.planned)}",
                style = MaterialTheme.typography.bodyMedium
            )
            if (spendIsOverPlanned) {
                Text(
                    text = "Przekroczono o ${formatMoney(budget.spent - budget.planned)}",
                    color = outcomeColor(),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
