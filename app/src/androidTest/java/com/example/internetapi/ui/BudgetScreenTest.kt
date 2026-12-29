package com.example.internetapi.ui

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Response
import java.math.BigDecimal
import java.util.concurrent.CopyOnWriteArrayList

/** The layout of the budget screen, on a fake API helper, so no server is contacted. */
@RunWith(AndroidJUnit4::class)
class BudgetScreenLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val budgets = LayoutBudgets()
    private val opened = CopyOnWriteArrayList<MonthBudget>()
    private val launched = CopyOnWriteArrayList<Int>()
    private val registry = object : ActivityResultRegistry(), ActivityResultRegistryOwner {
        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?
        ) {
            launched += requestCode
        }

        override val activityResultRegistry: ActivityResultRegistry get() = this
    }

    @Before
    fun resetMonth() {
        MonthSelector.month = 0
    }

    @After
    fun restoreMonth() {
        MonthSelector.month = 0
    }

    @Test
    fun summary_hasThreeColumnsWithLabelAboveValue() {
        openScreen()

        val labels = listOf("Zarobione", "Zaplanowane", "Wydane").map { bounds(it) }
        val values = listOf("5000.00", "900.00", "170.00").map { bounds(money(it)) }
        labels.forEach { assertEquals(labels[0].top, it.top, 1f) }
        values.forEach { assertEquals(values[0].top, it.top, 1f) }
        labels.zip(values).forEach { (label, value) -> assertTrue(label.bottom <= value.top) }
        (0..1).forEach {
            assertTrue(maxOf(labels[it].right, values[it].right) <= minOf(labels[it + 1].left, values[it + 1].left))
        }
    }

    @Test
    fun recalculateButton_isInsideTheSummaryCard() {
        openScreen()

        composeRule.onNode(hasText("Przelicz") and hasClickAction())
            .assert(hasParent(hasAnyDescendant(hasText("Zarobione"))))
            .assert(hasParent(hasAnyDescendant(hasText(FOOD))).not())
    }

    @Test
    fun unknownTotals_areDashesWhileLoadingAndAfterAnError() {
        val gate = CompletableDeferred<Unit>().also { budgets.gate = it }
        budgets.failure = true
        openScreen(waitFor = null)
        assertEquals(3, count("-"))

        gate.complete(Unit)

        composeRule.waitForText(LOAD_ERROR)
        assertEquals(3, count("-"))
        composeRule.onNodeWithText(EMPTY).assertDoesNotExist()
    }

    @Test
    fun loadError_staysWithRetryUntilALoadSucceeds() {
        budgets.failure = true
        openScreen(waitFor = null)
        composeRule.awaitLoadError(LOAD_ERROR)
        composeRule.onNodeWithText(EMPTY).assertDoesNotExist()
        composeRule.onNodeWithText("Zarobione").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Poprzedni").assertIsDisplayed()

        val gate = CompletableDeferred<Unit>().also { budgets.gate = it }
        budgets.failure = false
        composeRule.retry { budgets.loads }
        composeRule.assertNoLoadError(LOAD_ERROR)

        gate.complete(Unit)
        composeRule.waitForText(FOOD)
        composeRule.assertNoLoadError(LOAD_ERROR)
    }

    @Test
    fun loading_showsAProgressIndicatorInsteadOfText() {
        val gate = CompletableDeferred<Unit>().also { budgets.gate = it }
        openScreen(waitFor = null)

        composeRule.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertExists()
        composeRule.onNodeWithText("Wczytywanie", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText(EMPTY).assertDoesNotExist()

        gate.complete(Unit)

        composeRule.waitForText(FOOD)
        composeRule.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertDoesNotExist()
    }

    @Test
    fun emptyBudget_isToldOnlyInTheContent() {
        budgets.items = emptyList()
        openScreen(waitFor = EMPTY)
        composeRule.waitForIdle()

        // A snackbar would be a second node with this text.
        assertEquals(1, count(EMPTY))
    }

    @Test
    fun categoryCard_showsSpentOfPlannedPercentAndProgress() {
        budgets.items = listOf(item(1, FOOD, spent = "20.00", planned = "100.00", percentage = 20))
        openScreen()

        listOf(FOOD, spentOf("20.00", "100.00"), "20%").forEach {
            composeRule.onNodeWithText(it, useUnmergedTree = true).assertExists()
        }
        assertEquals(listOf(0.2f), progressValues())
        listOf("Zap:", "Wyd:", "Przekroczono").forEach {
            composeRule.onNodeWithText(it, substring = true, useUnmergedTree = true).assertDoesNotExist()
        }
        composeRule.onNodeWithText(EMPTY).assertDoesNotExist()
    }

    @Test
    fun spendingAboveThePlan_saysByHowMuch() {
        budgets.items = listOf(item(1, FOOD, spent = "150.50", planned = "100.00", percentage = 150))
        openScreen()

        composeRule.onNodeWithText(spentOf("150.50", "100.00"), useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Przekroczono o ${money("50.50")}", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("150%", useUnmergedTree = true).assertExists()
        assertEquals(listOf(1f), progressValues())
    }

    @Test
    fun spendingExactlyThePlan_isNotAboveIt() {
        budgets.items = listOf(item(1, FOOD, spent = "100.00", planned = "100.00", percentage = 100))
        openScreen()

        composeRule.onNodeWithText("Przekroczono", substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun eachCard_hasTheBadgeOfItsCategory() {
        openScreen()

        listOf(FOOD, FUEL).forEach { name ->
            composeRule.onNode(
                hasClickAction() and hasAnyDescendant(hasText(name)) and
                    hasAnyDescendant(hasTestTag("category-badge-$name")),
                useUnmergedTree = true
            ).assertExists()
            composeRule.onNodeWithTag("category-badge-$name", useUnmergedTree = true).assertIsDisplayed()
        }
        composeRule.onNodeWithText("F", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun cardTap_opensItsCategory() {
        openScreen()

        composeRule.onNodeWithText(FUEL).performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(2), opened.map { it.budgetId })
    }

    @Test
    fun changedPlan_updatesTheCardAndTheTotal() {
        openScreen()
        composeRule.onNodeWithText(FOOD).performClick()
        composeRule.waitUntil(TIMEOUT) { launched.size == 1 }

        composeRule.runOnUiThread {
            val result = UpdateBudgetResponse(
                budgetId = 1,
                category = FOOD,
                spent = BigDecimal("150.00"),
                planned = BigDecimal("300.00"),
                monthPlanned = BigDecimal("1100.00"),
                percentage = 50
            )
            registry.dispatchResult(launched.single(), Activity.RESULT_OK, Intent().putExtra("result", result))
        }

        composeRule.waitForText(money("1100.00"))
        composeRule.onNodeWithText(spentOf("150.00", "300.00"), useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Przekroczono", substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    private fun openScreen(waitFor: String? = FOOD) {
        val viewModel = BudgetViewModel(BudgetRepository(budgets))
        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registry) {
                MaterialTheme {
                    BudgetScreen(
                        viewModel = viewModel,
                        onOpenUpdateBudget = { item, launcher ->
                            opened += item
                            launcher.launch(Intent())
                        }
                    )
                }
            }
        }
        composeRule.waitUntil(TIMEOUT) { budgets.loads > 0 }
        waitFor?.let { composeRule.waitForText(it) }
        composeRule.waitForIdle()
    }

    private fun bounds(text: String) =
        composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun count(text: String) =
        composeRule.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().size

    /** The values of the bars which show a share, not of the loading indicator. */
    private fun progressValues() =
        composeRule.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo),
            useUnmergedTree = true
        ).fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.ProgressBarRangeInfo] }
            .filter { it != ProgressBarRangeInfo.Indeterminate }
            .map { it.current }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.waitForText(value: String) {
        waitUntil(TIMEOUT) { onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun money(value: String) = formatMoney(BigDecimal(value))

    private fun spentOf(spent: String, planned: String) = "${money(spent)} z ${money(planned)}"

    private fun item(id: Int, category: String, spent: String, planned: String, percentage: Int) =
        MonthBudget(id, category, BigDecimal(spent), BigDecimal(planned), percentage)

    private companion object {
        const val TIMEOUT = 5_000L
        const val FOOD = "Food"
        const val FUEL = "Fuel"
        const val EMPTY = "Brak budżetu na ten miesiąc"
        const val LOAD_ERROR = "Nie udało się wczytać budżetu"
    }
}

private class LayoutBudgets : BudgetApiHelper {
    @Volatile var loads = 0
    @Volatile var failure = false

    /** Holds the loads until completed. */
    @Volatile var gate: CompletableDeferred<Unit>? = null
    @Volatile var items = listOf(
        MonthBudget(1, "Food", BigDecimal("150.00"), BigDecimal("100.00"), 150),
        MonthBudget(2, "Fuel", BigDecimal("20.00"), BigDecimal("800.00"), 2)
    )

    override suspend fun getBudgets(): Response<Budget> {
        loads += 1
        gate?.await()
        if (failure) {
            return Response.error(500, ResponseBody.create(null, """{"code":"INTERNAL_ERROR","message":"Down"}"""))
        }
        return Response.success(
            Budget(
                totalSpend = BigDecimal("170.00"),
                totalPlanned = BigDecimal("900.00"),
                totalEarned = BigDecimal("5000.00"),
                budgets = items
            )
        )
    }

    override suspend fun recalculateBudgets(): Response<Budget> = error("Not used by these tests")

    override suspend fun updateBudget(updateBudgetRequest: UpdateBudgetRequest): Response<UpdateBudgetResponse> =
        error("Not used by these tests")

    override suspend fun getBudgetItems(budgetId: Int): Response<List<InvoiceDetails>> =
        error("Not used by these tests")
}
