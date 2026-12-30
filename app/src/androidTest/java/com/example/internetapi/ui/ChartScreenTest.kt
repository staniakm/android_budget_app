package com.example.internetapi.ui

import android.view.WindowManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.internetapi.api.BudgetApiHelper
import com.example.internetapi.config.formatMoney
import com.example.internetapi.global.MonthSelector
import com.example.internetapi.models.Budget
import com.example.internetapi.models.InvoiceDetails
import com.example.internetapi.models.MonthBudget
import com.example.internetapi.models.UpdateBudgetRequest
import com.example.internetapi.models.UpdateBudgetResponse
import com.example.internetapi.repository.BudgetRepository
import com.example.internetapi.ui.viewModel.BudgetViewModel
import kotlinx.coroutines.CompletableDeferred
import okhttp3.ResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Response
import java.math.BigDecimal
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Runs the chart screen on a fake API helper, so no server is contacted. */
@RunWith(AndroidJUnit4::class)
class ChartScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val budgets = ChartBudgets()

    @Before
    fun prepare() {
        MonthSelector.month = 0
        budgets.items[0] = listOf(budget("Fuel", "75.00"), budget("Food", "125.00"), budget("Zero", "0.00"))
        budgets.items[-1] = listOf(budget("Home", "300.00"), budget("Press", "10.00"))
    }

    @After
    fun resetGlobals() {
        MonthSelector.month = 0
    }

    @Test
    fun totalAndLegend_showTheSlices() {
        openScreen()

        composeRule.waitForText("Food")
        composeRule.onNodeWithText("Razem", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText(money("200.00"), useUnmergedTree = true).assertIsDisplayed()
        assertLegendRow("Food", "125.00", "63%")
        assertLegendRow("Fuel", "75.00", "38%")
        assertTrue(top("Razem") < top("Food"))
        assertTrue(top("Food") < top("Fuel"))
        composeRule.onNodeWithText("Zero", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText(EMPTY).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Następny").assertIsNotEnabled()
        assertEquals(listOf(0), budgets.months.toList())
    }

    @Test
    fun legendRows_haveTheBadgesOfTheirCategories() {
        budgets.items[0] = listOf(budget("Food", "125.00"), budget("PALIWO", "75.00"), budget("Press", "10.00"))
        openScreen()
        composeRule.waitForText("Food")

        listOf("Food", "PALIWO", "Reszta").forEach { name ->
            val badge = composeRule.onNodeWithTag("category-badge-$name", useUnmergedTree = true)
                .assertIsDisplayed().fetchSemanticsNode()
            val y = badge.positionInRoot.y + badge.size.height / 2f
            assertTrue("Badge of $name in its row", abs(centre(name) - y) < composeRule.density.density * 16)
            assertTrue("Badge of $name before the name", badge.positionInRoot.x < node(name).positionInRoot.x)
        }
    }

    @Test
    fun monthChange_showsOnlyTheNewMonth() {
        openScreen()
        composeRule.waitForText("Food")

        previous()

        composeRule.waitForText("Home")
        assertLegendRow("Home", "300.00", "97%")
        assertLegendRow("Reszta", "10.00", "3%")
        composeRule.onNodeWithText(money("310.00"), useUnmergedTree = true).assertIsDisplayed()
        assertFirstMonthGone()
        assertEquals(listOf(0, -1), budgets.months.toList())
    }

    @Test
    fun whileTheNewMonthLoads_theOldOneIsNotShown() {
        openScreen()
        composeRule.waitForText("Food")
        budgets.gates[-1] = CompletableDeferred()

        previous()
        composeRule.waitUntil(TIMEOUT) { budgets.months.size == 2 }
        composeRule.waitForIdle()

        assertFirstMonthGone()
        composeRule.onNodeWithText("Razem", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText(EMPTY).assertDoesNotExist()
    }

    @Test
    fun failedMonthChange_showsTheMessageAndNotTheOldMonth() {
        openScreen()
        composeRule.waitForText("Food")
        budgets.failing += -1

        previous()

        composeRule.waitForText(LOAD_ERROR)
        assertFirstMonthGone()
        composeRule.onNodeWithText("Razem", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText(EMPTY).assertDoesNotExist()
    }

    @Test
    fun loadError_staysWithRetryUntilALoadSucceeds() {
        budgets.failing += 0
        openScreen()
        composeRule.awaitLoadError(LOAD_ERROR)
        composeRule.onNodeWithText(EMPTY).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Poprzedni").assertIsDisplayed()

        val gate = CompletableDeferred<Unit>().also { budgets.gates[0] = it }
        budgets.failing -= 0
        composeRule.retry { budgets.months.size }
        composeRule.assertNoLoadError(LOAD_ERROR)

        gate.complete(Unit)
        composeRule.waitForText("Food")
        composeRule.assertNoLoadError(LOAD_ERROR)
    }

    @Test
    fun monthChange_dropsTheLoadError() {
        budgets.failing += 0
        openScreen()
        composeRule.awaitLoadError(LOAD_ERROR)

        previous()

        composeRule.waitForText("Home")
        composeRule.assertNoLoadError(LOAD_ERROR)
    }

    @Test
    fun monthWithoutExpenses_saysSoWithoutATotal() {
        budgets.items[0] = listOf(budget("Zero", "0.00"), budget("Return", "-5.00"))
        openScreen()

        composeRule.waitForText(EMPTY)
        composeRule.onNodeWithText("Razem", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText(money("0"), useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("Zero", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun emptyMessage_waitsForTheLoad() {
        budgets.items[0] = emptyList()
        val gate = CompletableDeferred<Unit>().also { budgets.gates[0] = it }
        openScreen()
        composeRule.onNodeWithText(EMPTY).assertDoesNotExist()

        gate.complete(Unit)

        composeRule.waitForText(EMPTY)
    }

    @Test
    fun donut_drawsProportionalSlicesClockwiseFromTheTop() {
        budgets.items[0] = listOf(budget("PALIWO", "75.00"), budget("DOM", "125.00"))
        openScreen()
        composeRule.waitForText("DOM")
        assertNotEquals(colourOf("DOM"), colourOf("PALIWO"))

        val donut = donut()

        // DOM takes 0-225 degrees, PALIWO the rest.
        assertRing(donut, colourOf("DOM"), 20, 110, 200)
        assertRing(donut, colourOf("PALIWO"), 250, 290, 340)
    }

    @Test
    fun donut_leavesTheHoleAndTheOutsideUnpainted() {
        budgets.items[0] = listOf(budget("PALIWO", "75.00"), budget("DOM", "125.00"))
        openScreen()
        composeRule.waitForText("DOM")

        val donut = donut()

        val colours = listOf(colourOf("DOM"), colourOf("PALIWO"))
        for (angle in listOf(20, 110, 200, 290, 340)) {
            // The hole ends at 0.66 and the ring at 1 of the outer radius.
            listOf(0.5f, 0.6f, 1.06f).forEach { radius ->
                val pixel = donut.at(angle, radius)
                assertTrue("Painted at $angle deg, radius $radius", colours.none { pixel.isClose(it) })
            }
        }
    }

    @Test
    fun donut_withOneSlice_isAFullRing() {
        budgets.items[0] = listOf(budget("DOM", "125.00"))
        openScreen()
        composeRule.waitForText("DOM")

        assertRing(donut(), colourOf("DOM"), *IntArray(12) { it * 30 })
    }

    @Test
    fun donut_isRedrawnAfterAMonthChange() {
        budgets.items[0] = listOf(budget("DOM", "125.00"))
        openScreen()
        composeRule.waitForText("DOM")
        assertRing(donut(), colourOf("DOM"), 45, 135, 225, 315)

        previous()
        composeRule.waitForText("Home")

        // Home takes 0-348 degrees, the collected rest the last 12.
        val donut = donut()
        assertRing(donut, colourOf("Home"), 45, 135, 225, 315)
        assertRing(donut, colourOf("Reszta"), 354)
    }

    @Test
    fun legendBadges_haveTheColoursOfTheSlices() {
        budgets.items[0] = listOf(
            budget("JEDZENIE DOM", "125.00"), budget("JEDZENIE MIASTO", "75.00"), budget("Press", "10.00")
        )
        openScreen()
        composeRule.waitForText("JEDZENIE DOM")

        listOf("JEDZENIE DOM", "JEDZENIE MIASTO", "Reszta").forEach { name ->
            val badge = composeRule.onNodeWithTag("category-badge-$name", useUnmergedTree = true)
                .captureToImage().toPixelMap()
            // Above the icon or the letter, still inside the circle.
            val pixel = badge[badge.width / 2, badge.height / 10]
            assertTrue("$pixel instead of ${colourOf(name)} for $name", pixel.isClose(colourOf(name)))
        }
    }

    @Test
    fun legendRow_isSelectedAndDeselectedByTapping() {
        openScreen()
        composeRule.waitForText("Food")
        row("Food").assertIsNotSelected()
        row("Fuel").assertIsNotSelected()
        assertTotalInTheCentre("200.00")

        tapRow("Food")

        row("Food").assertIsSelected()
        row("Fuel").assertIsNotSelected()
        assertSliceInTheCentre("Food", "125.00", "63%")

        tapRow("Fuel")

        row("Food").assertIsNotSelected()
        row("Fuel").assertIsSelected()
        assertSliceInTheCentre("Fuel", "75.00", "38%")

        tapRow("Fuel")

        row("Food").assertIsNotSelected()
        row("Fuel").assertIsNotSelected()
        assertTotalInTheCentre("200.00")
    }

    @Test
    fun ringTap_selectsTheSliceUnderTheFinger() {
        openTwoSlices()

        tapDonut(20, 0.7f)

        row("DOM").assertIsSelected()
        row("PALIWO").assertIsNotSelected()
        assertSliceInTheCentre("DOM", "125.00", "63%")

        tapDonut(340, 0.95f)

        row("DOM").assertIsNotSelected()
        row("PALIWO").assertIsSelected()
        assertSliceInTheCentre("PALIWO", "75.00", "38%")

        tapDonut(200, 0.83f)

        row("DOM").assertIsSelected()
        row("PALIWO").assertIsNotSelected()
    }

    @Test
    fun secondTapOnTheSlice_deselectsIt() {
        openTwoSlices()
        tapDonut(290, 0.83f)
        row("PALIWO").assertIsSelected()

        tapDonut(250, 0.83f)

        row("PALIWO").assertIsNotSelected()
        row("DOM").assertIsNotSelected()
        assertTotalInTheCentre("200.00")
    }

    @Test
    fun tapInTheHole_deselects() {
        openTwoSlices()

        // The middle of the hole and a place near the ring.
        listOf(0f, 0.55f).forEach { radius ->
            tapDonut(20, 0.83f)
            row("DOM").assertIsSelected()

            tapDonut(180, radius)

            row("DOM").assertIsNotSelected()
            row("PALIWO").assertIsNotSelected()
            assertTotalInTheCentre("200.00")
        }
    }

    @Test
    fun ringTap_scrollsTheLegendToTheSelectedRow() {
        budgets.items[0] = manyCategories()
        openScreen()
        composeRule.waitForText("C00")
        row("C19").assertDoesNotExist()
        val before = donutNode().positionInRoot

        // The smallest category is the last slice, just before 12 o'clock.
        tapDonut(352, 0.83f)

        row("C19").assertIsDisplayed().assertIsSelected()
        assertEquals(before, donutNode().positionInRoot)
    }

    @Test
    fun selection_fadesTheOtherSlices() {
        openTwoSlices()

        tapRow("DOM")

        var donut = donut()
        assertRing(donut, colourOf("DOM"), 20, 110, 200)
        assertFaded(donut, colourOf("PALIWO"), 250, 290, 340)

        tapDonut(290, 0.83f)

        donut = donut()
        assertRing(donut, colourOf("PALIWO"), 250, 290, 340)
        assertFaded(donut, colourOf("DOM"), 20, 110, 200)

        tapRow("PALIWO")

        donut = donut()
        assertRing(donut, colourOf("DOM"), 20, 110, 200)
        assertRing(donut, colourOf("PALIWO"), 250, 290, 340)
    }

    @Test
    fun monthChange_clearsTheSelection() {
        budgets.items[-1] = listOf(budget("Food", "300.00"), budget("Home", "100.00"))
        openScreen()
        composeRule.waitForText("Food")
        tapRow("Food")
        row("Food").assertIsSelected()

        previous()
        composeRule.waitForText("Home")

        row("Food").assertIsNotSelected()
        row("Home").assertIsNotSelected()
        assertTotalInTheCentre("400.00")
        assertRing(donut(), colourOf("Home"), 290, 340)
    }

    @Test
    fun donut_staysInPlaceWhileTheLegendScrolls() {
        budgets.items[0] = manyCategories()
        openScreen()
        composeRule.waitForText("C00")
        val before = donutNode().positionInRoot

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("chart-legend-C19"))
        composeRule.waitForIdle()

        row("C19").assertIsDisplayed()
        composeRule.onNodeWithTag("chart-donut", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(before, donutNode().positionInRoot)
    }

    @Test
    fun donut_isNotTallerThan280dp() {
        openScreen()
        composeRule.waitForText("Food")

        val height = donutNode().size.height / composeRule.density.density

        assertTrue("Height $height dp", height > 0f && height <= 280.5f)
    }

    private fun openTwoSlices() {
        budgets.items[0] = listOf(budget("PALIWO", "75.00"), budget("DOM", "125.00"))
        openScreen()
        composeRule.waitForText("DOM")
    }

    /** Twenty slices of similar size, C00 the biggest. */
    private fun manyCategories() = List(20) { budget("C%02d".format(it), "${119 - it}.00") }

    private fun row(category: String) = composeRule.onNodeWithTag("chart-legend-$category")

    private fun tapRow(category: String) {
        row(category).performClick()
        composeRule.waitForIdle()
    }

    private fun donutNode() =
        composeRule.onNodeWithTag("chart-donut", useUnmergedTree = true).fetchSemanticsNode()

    /** Angle and radius as in [at]. */
    private fun tapDonut(angle: Int, radius: Float) {
        composeRule.onNodeWithTag("chart-donut", useUnmergedTree = true).performTouchInput {
            val distance = min(width, height) / 2f * radius
            val radians = Math.toRadians(angle.toDouble())
            click(
                Offset(
                    width / 2f + distance * sin(radians).toFloat(),
                    height / 2f - distance * cos(radians).toFloat()
                )
            )
        }
        composeRule.waitForIdle()
    }

    private fun inTheCentre(text: String) = composeRule.onNode(
        hasText(text) and hasAnyAncestor(hasTestTag("chart-center")),
        useUnmergedTree = true
    )

    private fun assertTotalInTheCentre(total: String) {
        inTheCentre("Razem").assertIsDisplayed()
        inTheCentre(money(total)).assertIsDisplayed()
    }

    private fun assertSliceInTheCentre(category: String, spent: String, percent: String) {
        listOf(category, money(spent), percent).forEach { inTheCentre(it).assertIsDisplayed() }
        inTheCentre("Razem").assertDoesNotExist()
    }

    /** Still visible, but not in the full colour. */
    private fun assertFaded(donut: PixelMap, colour: Color, vararg angles: Int) {
        val background = donut.at(0, 0.6f)
        for (angle in angles) {
            listOf(0.7f, 0.83f, 0.95f).forEach { radius ->
                val pixel = donut.at(angle, radius)
                assertTrue("Full colour at $angle deg, radius $radius", !pixel.isClose(colour))
                assertTrue("Nothing drawn at $angle deg, radius $radius", !pixel.isClose(background))
            }
        }
    }

    private fun donut() = composeRule.onNodeWithTag("chart-donut", useUnmergedTree = true)
        .apply { assertExists() }
        .captureToImage().toPixelMap()

    /** The colour of the slice in the shown month. */
    private fun colourOf(category: String): Color {
        val slices = chartSlices(budgets.items[MonthSelector.month].orEmpty())
        return chartColors(slices)[slices.indexOfFirst { it.category == category }]
    }

    /** Angle clockwise from 12 o'clock, radius as a part of the outer radius of the ring. */
    private fun PixelMap.at(angle: Int, radius: Float): Color {
        val distance = min(width, height) / 2f * radius
        val radians = Math.toRadians(angle.toDouble())
        return this[
            (width / 2f + distance * sin(radians).toFloat()).toInt(),
            (height / 2f - distance * cos(radians).toFloat()).toInt()
        ]
    }

    private fun Color.isClose(other: Color) =
        abs(red - other.red) < 0.02f && abs(green - other.green) < 0.02f && abs(blue - other.blue) < 0.02f

    private fun assertRing(donut: PixelMap, colour: Color, vararg angles: Int) {
        for (angle in angles) {
            listOf(0.7f, 0.83f, 0.95f).forEach { radius ->
                val pixel = donut.at(angle, radius)
                assertTrue("$pixel instead of $colour at $angle deg, radius $radius", pixel.isClose(colour))
            }
        }
    }

    private fun openScreen() {
        val viewModel = BudgetViewModel(BudgetRepository(budgets))
        composeRule.setContent { MaterialTheme { ChartScreen(viewModel) } }
        composeRule.waitUntil(TIMEOUT) { budgets.months.isNotEmpty() }
    }

    private fun previous() {
        composeRule.onNodeWithContentDescription("Poprzedni").performClick()
        composeRule.waitForIdle()
    }

    private fun node(text: String) =
        composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()

    private fun top(text: String) = node(text).positionInRoot.y

    private fun centre(text: String) = node(text).let { it.positionInRoot.y + it.size.height / 2f }

    /** Category, amount and percent are separate texts of one row. */
    private fun assertLegendRow(category: String, spent: String, percent: String) {
        val limit = composeRule.density.density * 16
        listOf(money(spent), percent).forEach {
            assertTrue("$category and $it", abs(centre(category) - centre(it)) < limit)
        }
    }

    private fun assertFirstMonthGone() {
        listOf("Food", "Fuel", money("200.00"), money("125.00"), "63%").forEach {
            assertEquals(it, 0, composeRule.onAllNodesWithText(it, useUnmergedTree = true).fetchSemanticsNodes().size)
        }
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.waitForText(value: String) {
        waitUntil(TIMEOUT) { onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun money(value: String) = formatMoney(BigDecimal(value))

    private fun budget(category: String, spent: String) =
        MonthBudget(category.hashCode(), category, BigDecimal(spent), BigDecimal.ZERO, 0)

    private companion object {
        const val TIMEOUT = 5_000L
        const val EMPTY = "Brak wydatków w tym miesiącu"
        const val LOAD_ERROR = "Nie udało się wczytać danych"
    }
}

/** Launches the real activity, which only reads from the configured server. */
@RunWith(AndroidJUnit4::class)
class ChartActivityBarTest {

    @Test
    fun activity_hasTheActionBarAndIsNotFullscreen() {
        ActivityScenario.launch(ChartActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val bar = activity.supportActionBar
                assertTrue("No action bar", bar != null && bar.isShowing)
                assertEquals("Wykresy", bar!!.title.toString())
                assertEquals(0, activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_FULLSCREEN)
            }
        }
    }
}

/** The month is read when a request is made, as the real helper does. */
private class ChartBudgets : BudgetApiHelper {
    val items = ConcurrentHashMap<Int, List<MonthBudget>>()
    val gates = ConcurrentHashMap<Int, CompletableDeferred<Unit>>()
    val failing: MutableSet<Int> = ConcurrentHashMap.newKeySet()
    val months = CopyOnWriteArrayList<Int>()

    override suspend fun getBudgets(): Response<Budget> {
        val month = MonthSelector.month
        months += month
        gates[month]?.await()
        if (month in failing) {
            return Response.error(500, ResponseBody.create(null, """{"code":"INTERNAL_ERROR","message":"Down"}"""))
        }
        return Response.success(
            Budget(
                totalSpend = BigDecimal("9999.00"),
                totalPlanned = BigDecimal.ZERO,
                totalEarned = BigDecimal.ZERO,
                budgets = items[month].orEmpty()
            )
        )
    }

    override suspend fun recalculateBudgets(): Response<Budget> = error("Not used by the chart")

    override suspend fun updateBudget(updateBudgetRequest: UpdateBudgetRequest): Response<UpdateBudgetResponse> =
        error("Not used by the chart")

    override suspend fun getBudgetItems(budgetId: Int): Response<List<InvoiceDetails>> =
        error("Not used by the chart")
}
