package com.example.internetapi.ui

import android.graphics.Color
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.Card
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Scaffold
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.rememberScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.internetapi.config.formatMoney
import com.example.internetapi.global.MonthSelector
import com.example.internetapi.models.MonthBudget
import com.example.internetapi.models.Status
import com.example.internetapi.ui.theme.InternetApiTheme
import com.example.internetapi.ui.viewModel.BudgetViewModel
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import dagger.hilt.android.AndroidEntryPoint
import java.math.BigDecimal
import java.math.RoundingMode

@AndroidEntryPoint
class ChartActivity : AppCompatActivity() {
    private val viewModel: BudgetViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            InternetApiTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colors.background
                ) {
                    ChartScreen(viewModel = viewModel)
                }
            }
        }
    }
}

internal data class ChartSlice(val category: String, val spent: BigDecimal, val percent: Int)

private val SMALL_SPENDING = BigDecimal(40)

/** Categories from the biggest one, with the small ones collected at the end. */
internal fun chartSlices(budgets: List<MonthBudget>): List<ChartSlice> {
    val spent = budgets.filter { it.spent > BigDecimal.ZERO }
    val (big, small) = spent.partition { it.spent > SMALL_SPENDING }
    val amounts = big.sortedByDescending { it.spent }.map { it.category to it.spent } +
        if (small.isEmpty()) emptyList() else listOf("Reszta" to small.sumOf { it.spent })
    val total = amounts.sumOf { it.second }
    return amounts.map { (category, amount) ->
        val percent = amount.multiply(BigDecimal(100)).divide(total, 0, RoundingMode.HALF_UP).toInt()
        ChartSlice(category, amount, percent)
    }
}

// Readable on both the light and the dark background; repeated when there are more slices.
private val sliceColors = listOf(
    0xFF3F6FB5, 0xFF26A69A, 0xFFF2A93B, 0xFFE06C75, 0xFF8E7CC3,
    0xFF7CB342, 0xFF4FC3F7, 0xFFB07D62, 0xFFEC7FB0, 0xFF90A4AE
)

private fun sliceColor(index: Int) = androidx.compose.ui.graphics.Color(sliceColors[index % sliceColors.size])

@Composable
internal fun ChartScreen(viewModel: BudgetViewModel) {
    val scaffoldState = rememberScaffoldState()

    var refreshKey by rememberSaveable { mutableStateOf(0) }
    val budgetsLiveData = remember(refreshKey) { viewModel.getBudgets() }
    val budgetsResource = observeResource(budgetsLiveData)

    LaunchedEffect(budgetsResource?.status) {
        if (budgetsResource?.status == Status.ERROR) {
            scaffoldState.snackbarHostState.showSnackbar("Nie udało się wczytać danych")
        }
    }

    val budgets = budgetsResource?.data?.budgets
    val slices = remember(budgets) { budgets?.let(::chartSlices) }

    fun reload() {
        refreshKey += 1
    }

    Scaffold(scaffoldState = scaffoldState) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            UnifiedMonthSwitcher(
                labels = monthSwitcherLabels(monthOffset = MonthSelector.month),
                onPrevious = {
                    MonthSelector.previous()
                    reload()
                },
                onCurrent = {
                    if (MonthSelector.month != 0) {
                        MonthSelector.current()
                        reload()
                    }
                },
                onNext = {
                    if (MonthSelector.month < 0) {
                        MonthSelector.next()
                        reload()
                    }
                }
            )

            Box(modifier = Modifier.fillMaxSize()) {
                if (slices != null && slices.isEmpty()) {
                    EmptyState("Brak wydatków w tym miesiącu")
                } else if (slices != null) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(AppSpacing.Screen),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.Item)
                    ) {
                        item { Donut(slices) }
                        itemsIndexed(slices) { index, slice -> LegendRow(slice, sliceColor(index)) }
                    }
                }
                if (budgetsResource?.status == Status.LOADING) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
            }
        }
    }
}

@Composable
private fun Donut(slices: List<ChartSlice>) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(280.dp),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                // The legend below names the slices, so the chart draws no text of its own.
                PieChart(context).apply {
                    description.isEnabled = false
                    legend.isEnabled = false
                    setDrawEntryLabels(false)
                    isDrawHoleEnabled = true
                    setHoleColor(Color.TRANSPARENT)
                    holeRadius = 66f
                    transparentCircleRadius = 0f
                    isRotationEnabled = false
                    isHighlightPerTapEnabled = false
                }
            },
            update = { chart ->
                val dataSet = PieDataSet(slices.map { PieEntry(it.spent.toFloat(), it.category) }, "").apply {
                    colors = slices.indices.map { sliceColors[it % sliceColors.size].toInt() }
                    sliceSpace = 2f
                    selectionShift = 0f
                    setDrawValues(false)
                }
                chart.data = PieData(dataSet)
                chart.invalidate()
            }
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = "Razem", style = MaterialTheme.typography.caption)
            Text(
                text = formatMoney(slices.sumOf { it.spent }),
                style = MaterialTheme.typography.h6,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun LegendRow(slice: ChartSlice, color: androidx.compose.ui.graphics.Color) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .background(color, CircleShape)
            )
            Text(text = slice.category, modifier = Modifier.weight(1f))
            Text(text = formatMoney(slice.spent), fontWeight = FontWeight.SemiBold)
            Text(
                text = "${slice.percent}%",
                modifier = Modifier.width(44.dp),
                style = MaterialTheme.typography.caption
            )
        }
    }
}
