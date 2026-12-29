package com.example.internetapi.ui

import android.os.Bundle
import androidx.compose.foundation.lazy.items
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.internetapi.config.formatMoney
import com.example.internetapi.global.MonthSelector
import com.example.internetapi.models.MonthBudget
import com.example.internetapi.models.Status
import com.example.internetapi.ui.theme.InternetApiTheme
import com.example.internetapi.ui.viewModel.BudgetViewModel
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
private const val HOLE_SHARE = 0.66f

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

@Composable
internal fun ChartScreen(viewModel: BudgetViewModel) {
    val scaffoldState = rememberScaffoldState()

    var refreshKey by rememberSaveable { mutableStateOf(0) }
    val budgetsLiveData = remember(refreshKey) { viewModel.getBudgets() }
    val budgetsResource = observeResource(budgetsLiveData)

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
                if (budgetsResource?.status == Status.ERROR) {
                    ErrorState("Nie udało się wczytać danych", onRetry = { reload() })
                } else if (slices != null && slices.isEmpty()) {
                    EmptyState("Brak wydatków w tym miesiącu")
                } else if (slices != null) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(AppSpacing.Screen),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.Item)
                    ) {
                        item { Donut(slices) }
                        items(slices) { slice -> LegendRow(slice) }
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
        // The legend below names the slices, so the chart draws no text of its own.
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("chart-donut")
        ) {
            val outer = size.minDimension / 2f
            val thickness = outer * (1f - HOLE_SHARE)
            // The arc is stroked along the middle of the ring.
            val radius = outer - thickness / 2f
            val gap = if (slices.size > 1) Math.toDegrees((2.dp.toPx() / radius).toDouble()).toFloat() else 0f
            val total = slices.sumOf { it.spent }.toFloat()
            var start = -90f
            slices.forEach { slice ->
                val sweep = slice.spent.toFloat() / total * 360f
                // A slice thinner than the gap is drawn whole, so it does not disappear.
                val cut = if (sweep > gap) gap else 0f
                drawArc(
                    color = categoryStyle(slice.category).color,
                    startAngle = start + cut / 2f,
                    sweepAngle = sweep - cut,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = thickness)
                )
                start += sweep
            }
        }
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
private fun LegendRow(slice: ChartSlice) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CategoryBadge(slice.category, 28.dp)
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
