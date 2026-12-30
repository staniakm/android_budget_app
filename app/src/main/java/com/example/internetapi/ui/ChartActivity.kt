package com.example.internetapi.ui

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.launch
import kotlin.math.atan2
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
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
                    color = MaterialTheme.colorScheme.background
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
private const val FADED = 0.3f

// Ordered so that neighbours differ in hue.
private val slicePalette = listOf(
    Color(0xFF1F77B4), Color(0xFFFF7F0E), Color(0xFF2CA02C), Color(0xFF9467BD), Color(0xFFE6B800),
    Color(0xFFD62728), Color(0xFF17BECF), Color(0xFFE377C2), Color(0xFF8C564B)
)

/** Colours by position on the ring, so that the slices of one month can be told apart. */
internal fun chartColors(slices: List<ChartSlice>): List<Color> = slices.mapIndexed { index, slice ->
    when {
        slice.category == "Reszta" -> categoryStyle(slice.category).color
        // The last slice would otherwise get the colour of the first one, next to it.
        index > 0 && index == slices.lastIndex && index % slicePalette.size == 0 -> slicePalette[4]
        else -> slicePalette[index % slicePalette.size]
    }
}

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
    var refreshKey by rememberSaveable { mutableStateOf(0) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val budgetsLiveData = remember(refreshKey) { viewModel.getBudgets() }
    val budgetsResource = observeResource(budgetsLiveData)

    val budgets = budgetsResource?.data?.budgets
    val slices = remember(budgets) { budgets?.let(::chartSlices) }

    fun reload() {
        refreshKey += 1
        selected = null
    }

    Scaffold { innerPadding ->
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

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                // Half of a low screen is left for the legend.
                val donutHeight = minOf(280.dp, maxHeight / 2)
                if (budgetsResource?.status == Status.ERROR) {
                    ErrorState("Nie udało się wczytać danych", onRetry = { reload() })
                } else if (slices != null && slices.isEmpty()) {
                    EmptyState("Brak wydatków w tym miesiącu")
                } else if (slices != null) {
                    SlicesWithLegend(
                        slices = slices,
                        donutHeight = donutHeight,
                        selected = selected,
                        onSelect = { selected = it }
                    )
                }
                if (budgetsResource?.status == Status.LOADING) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
            }
        }
    }
}

/** The donut stays in place, the legend scrolls below it. */
@Composable
private fun SlicesWithLegend(
    slices: List<ChartSlice>,
    donutHeight: Dp,
    selected: String?,
    onSelect: (String?) -> Unit
) {
    val colors = remember(slices) { chartColors(slices) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    fun toggle(category: String?) = onSelect(category.takeIf { it != selected })

    Column(modifier = Modifier.fillMaxSize()) {
        Donut(
            slices = slices,
            colors = colors,
            selected = selected,
            height = donutHeight,
            onTap = { index ->
                toggle(index?.let { slices[it].category })
                if (index != null) scope.launch { listState.animateScrollToItem(index) }
            }
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            state = listState,
            contentPadding = PaddingValues(AppSpacing.Screen),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.Item)
        ) {
            itemsIndexed(slices) { index, slice ->
                LegendRow(
                    slice = slice,
                    color = colors[index],
                    selected = slice.category == selected,
                    onClick = { toggle(slice.category) }
                )
            }
        }
    }
}

@Composable
private fun Donut(
    slices: List<ChartSlice>,
    colors: List<Color>,
    selected: String?,
    height: Dp,
    onTap: (Int?) -> Unit
) {
    val currentOnTap by rememberUpdatedState(onTap)
    val chosen = slices.firstOrNull { it.category == selected }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
        contentAlignment = Alignment.Center
    ) {
        // The legend below names the slices, so the chart draws no text of its own.
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("chart-donut")
                .pointerInput(slices) {
                    detectTapGestures { position ->
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val outer = minOf(size.width, size.height) / 2f
                        currentOnTap(sliceAt(slices, position - center, outer))
                    }
                }
        ) {
            val outer = size.minDimension / 2f
            val thickness = outer * (1f - HOLE_SHARE)
            // The arc is stroked along the middle of the ring.
            val radius = outer - thickness / 2f
            val gap = if (slices.size > 1) Math.toDegrees((2.dp.toPx() / radius).toDouble()).toFloat() else 0f
            val total = slices.sumOf { it.spent }.toFloat()
            var start = -90f
            slices.forEachIndexed { index, slice ->
                val sweep = slice.spent.toFloat() / total * 360f
                // A slice thinner than the gap is drawn whole, so it does not disappear.
                val cut = if (sweep > gap) gap else 0f
                drawArc(
                    color = if (chosen == null || chosen == slice) colors[index] else colors[index].copy(alpha = FADED),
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
        // Narrow enough to stay inside the hole.
        Column(
            modifier = Modifier
                .width(height * 0.56f)
                .testTag("chart-center"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = chosen?.category ?: "Razem",
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = formatMoney(chosen?.spent ?: slices.sumOf { it.spent }),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            if (chosen != null) {
                Text(text = "${chosen.percent}%", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** The slice under a tap, given from the centre of the ring; none in the hole or outside. */
private fun sliceAt(slices: List<ChartSlice>, tap: Offset, outer: Float): Int? {
    val distance = tap.getDistance()
    if (distance < outer * HOLE_SHARE || distance > outer) return null
    // Clockwise from 12 o'clock.
    val angle = (Math.toDegrees(atan2(tap.x, -tap.y).toDouble()) + 360.0) % 360.0
    val total = slices.sumOf { it.spent }.toDouble()
    var end = 0.0
    val index = slices.indexOfFirst {
        end += it.spent.toDouble() / total * 360.0
        angle < end
    }
    return if (index < 0) slices.lastIndex else index
}

@Composable
private fun LegendRow(slice: ChartSlice, color: Color, selected: Boolean, onClick: () -> Unit) {
    val border = if (selected) {
        Modifier.border(2.dp, color, CardDefaults.elevatedShape)
    } else {
        Modifier
    }
    AppCard(modifier = Modifier.fillMaxWidth().then(border)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("chart-legend-${slice.category}")
                .selectable(selected = selected, onClick = onClick)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CategoryBadge(slice.category, 28.dp, color)
            Text(text = slice.category, modifier = Modifier.weight(1f))
            Text(text = formatMoney(slice.spent), fontWeight = FontWeight.SemiBold)
            Text(
                text = "${slice.percent}%",
                modifier = Modifier.width(44.dp),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
