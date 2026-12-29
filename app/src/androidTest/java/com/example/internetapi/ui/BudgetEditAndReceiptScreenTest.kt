package com.example.internetapi.ui

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.internetapi.R
import com.example.internetapi.api.BudgetApiHelper
import com.example.internetapi.api.InvoiceApiHelper
import com.example.internetapi.api.ShopApiHelper
import com.example.internetapi.config.formatMoney
import com.example.internetapi.config.formatQuantity
import com.example.internetapi.models.AccountInvoice
import com.example.internetapi.models.Budget
import com.example.internetapi.models.CreateInvoiceResponse
import com.example.internetapi.models.CreateShopItemRequest
import com.example.internetapi.models.CreateShopRequest
import com.example.internetapi.models.InvoiceDetails
import com.example.internetapi.models.MonthBudget
import com.example.internetapi.models.NewInvoiceRequest
import com.example.internetapi.models.Shop
import com.example.internetapi.models.ShopItem
import com.example.internetapi.models.UpdateBudgetRequest
import com.example.internetapi.models.UpdateBudgetResponse
import com.example.internetapi.models.UpdateInvoiceAccountRequest
import com.example.internetapi.repository.BudgetRepository
import com.example.internetapi.repository.InvoiceRepository
import com.example.internetapi.repository.ShopRepository
import com.example.internetapi.ui.viewModel.AccountOutcomeViewModel
import com.example.internetapi.ui.viewModel.BudgetViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Response
import java.math.BigDecimal
import java.time.LocalDate
import java.util.concurrent.CopyOnWriteArrayList

private const val WAIT = 5_000L

private fun money(value: String) = formatMoney(BigDecimal(value))

private fun times(quantity: String, price: String) = "${formatQuantity(BigDecimal(quantity))} × ${money(price)}"

private fun ComposeContentTestRule.bounds(text: String) =
    onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

private fun ComposeContentTestRule.awaitNode(text: String) {
    waitUntil(WAIT) { onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
}

/** A click action is not blocked by the keyboard, unlike a touch. */
private fun ComposeContentTestRule.press(text: String) {
    onNode(hasText(text) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
    waitForIdle()
}

/** The planned amount of one budget category, on a fake API helper. */
@RunWith(AndroidJUnit4::class)
class UpdateBudgetScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val budgets = EditBudgets()
    private val finished = CopyOnWriteArrayList<UpdateBudgetResponse>()

    @Test
    fun header_showsCategoryAndThreeLabelledColumns() {
        openScreen()

        composeRule.onNodeWithText("Food", useUnmergedTree = true).assertIsDisplayed()
        val labels = listOf("Wydane", "Zaplanowane", "Wykorzystano").map { composeRule.bounds(it) }
        val values = listOf(money("20.00"), money("100.00"), "20%").map { composeRule.bounds(it) }
        labels.forEach { assertEquals(labels[0].top, it.top, 1f) }
        values.forEach { assertEquals(values[0].top, it.top, 1f) }
        labels.zip(values).forEach { (label, value) -> assertTrue(label.bottom <= value.top) }
        (0..1).forEach {
            assertTrue(maxOf(labels[it].right, values[it].right) <= minOf(labels[it + 1].left, values[it + 1].left))
        }
    }

    @Test
    fun header_showsTheBadgeOfTheCategory() {
        openScreen()

        val badge = composeRule.onNodeWithTag("category-badge-Food", useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val name = composeRule.bounds("Food")
        assertTrue("Badge $badge beside the name $name", badge.center.y > name.top && badge.center.y < name.bottom)
        assertTrue("Badge $badge before the name $name", badge.right <= name.left)
        assertTrue(badge.bottom <= composeRule.bounds("Wydane").top)
    }

    @Test
    fun items_showNameTotalAndQuantityTimesPrice() {
        openScreen()

        val name = composeRule.bounds("Bread")
        val total = composeRule.bounds(money("19.00"))
        val line = composeRule.bounds(times("2", "10.00"))
        assertTrue(total.center.y >= name.top && total.center.y <= line.bottom)
        assertTrue(name.bottom <= line.top)
    }

    @Test
    fun changedPlan_isSentAndReturned() {
        openScreen()
        composeRule.press(context.getString(R.string.edit))
        val field = composeRule.onNode(hasSetTextAction() and hasText("Plan")).fetchSemanticsNode()
        val suffix = composeRule.onNode(hasText("zł") and hasAnyAncestor(isDialog()), useUnmergedTree = true)
            .fetchSemanticsNode()
        assertTrue(field.boundsInRoot.contains(suffix.boundsInRoot.center))

        composeRule.onNode(hasSetTextAction() and hasText("Plan")).performTextReplacement("350,5")
        composeRule.press(context.getString(R.string.ok))

        composeRule.waitUntil(WAIT) { finished.size == 1 }
        assertEquals(listOf(UpdateBudgetRequest(1, BigDecimal("350.5"))), budgets.updates.toList())
    }

    private fun openScreen() {
        val viewModel = BudgetViewModel(BudgetRepository(budgets))
        composeRule.setContent {
            MaterialTheme {
                UpdateBudgetScreen(
                    viewModel = viewModel,
                    budget = MonthBudget(1, "Food", BigDecimal("20.00"), BigDecimal("100.00"), 20),
                    onFinished = { result -> result?.let { finished += it } }
                )
            }
        }
        composeRule.awaitNode("Bread")
        composeRule.waitForIdle()
    }
}

/** A new receipt, on fake API helpers, so nothing is saved on a server. */
@RunWith(AndroidJUnit4::class)
class ReceiptRegisterScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val shops = ReceiptShops()
    private val invoices = ReceiptInvoices()
    private val today = LocalDate.now()

    @Test
    fun withoutAReceipt_onlyItsCreationIsOffered() {
        openScreen()

        composeRule.press(context.getString(R.string.cancel))

        composeRule.onNodeWithText(context.getString(R.string.create_outcome)).assertIsDisplayed()
        listOf(context.getString(R.string.cancel_outcome), context.getString(R.string.save_outcome), ADD_PRODUCT, "+")
            .forEach { composeRule.onNodeWithText(it).assertDoesNotExist() }
    }

    @Test
    fun receipt_hasAHeaderAndItsActionsWithoutAFloatingButton() {
        createReceipt()

        composeRule.onNodeWithText("Lidl", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText(polishDate(today), useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Razem", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText(money("0"), useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText(today.toString(), substring = true).assertDoesNotExist()
        listOf(ADD_PRODUCT, context.getString(R.string.save_outcome), context.getString(R.string.cancel_outcome))
            .forEach { composeRule.onNode(hasText(it) and hasClickAction()).assertIsDisplayed() }
        composeRule.onNodeWithText(context.getString(R.string.create_outcome)).assertDoesNotExist()
        composeRule.onNodeWithText("+").assertDoesNotExist()
    }

    @Test
    fun items_showTotalQuantityTimesPriceAndOnlyARealDiscount() {
        createReceipt()

        addProduct("Bread", price = "10", quantity = "2")
        addProduct("Milk", price = "1", quantity = "4", discount = "0,5")

        listOf("Bread", money("20.00"), times("2", "10"), "Milk", money("3.50"), times("4", "1")).forEach {
            composeRule.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed()
        }
        composeRule.onNodeWithText("Rabat: ${money("0.50")}", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(
            1,
            composeRule.onAllNodesWithText("Rabat:", substring = true, useUnmergedTree = true)
                .fetchSemanticsNodes().size
        )
        composeRule.onNodeWithText(money("23.50"), useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun swipe_removesTheItemAndItsAmount() {
        createReceipt()
        addProduct("Bread", price = "10", quantity = "2")
        addProduct("Milk", price = "1", quantity = "4")

        composeRule.onNodeWithText("Bread").performTouchInput { swipeLeft() }

        composeRule.waitUntil(WAIT) {
            composeRule.onAllNodesWithText("Bread").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithText("Milk").assertIsDisplayed()
        composeRule.onNodeWithText(money("24.00"), useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun save_sendsTheItemsWithTheChosenDate() {
        val date = today.minusDays(40)
        createReceipt(date)
        composeRule.onNodeWithText(polishDate(date), useUnmergedTree = true).assertIsDisplayed()
        addProduct("Bread", price = "10", quantity = "2")

        composeRule.press(context.getString(R.string.save_outcome))

        composeRule.waitUntil(WAIT) { invoices.created.size == 1 }
        val request = invoices.created.single()
        assertEquals(2, request.accountId)
        assertEquals(5, request.shopId)
        assertEquals(date.toString(), request.date)
        assertEquals(0, BigDecimal("20").compareTo(request.sum))
        assertEquals(listOf("Bread"), request.items.map { it.shopItem.name })
    }

    @Test
    fun cancelReceipt_returnsToItsCreation() {
        createReceipt()
        addProduct("Bread", price = "10", quantity = "2")

        composeRule.press(context.getString(R.string.cancel_outcome))

        composeRule.onNodeWithText(context.getString(R.string.create_outcome)).assertIsDisplayed()
        composeRule.onNodeWithText("Bread").assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.cancel_outcome)).assertDoesNotExist()
        assertEquals(0, invoices.created.size)
    }

    private fun openScreen() {
        val viewModel = AccountOutcomeViewModel(ShopRepository(shops), InvoiceRepository(invoices))
        composeRule.setContent {
            MaterialTheme {
                AccountOutcomeRegisterScreen(
                    viewModel = viewModel,
                    accountId = 2,
                    accountName = "Main",
                    failedToLoadShops = "Shops failed",
                    failedToCreateShop = "Shop failed"
                )
            }
        }
        composeRule.awaitNode("Main")
        composeRule.waitForIdle()
    }

    private fun field(label: String) =
        composeRule.onNode(hasSetTextAction() and hasText(label) and hasAnyAncestor(isDialog()))

    private fun createReceipt(date: LocalDate? = null) {
        openScreen()
        date?.let { composeRule.pickDate(it, context.getString(R.string.ok)) }
        field(context.getString(R.string.shop)).performTextReplacement("Lidl")
        composeRule.press(context.getString(R.string.ok))
        composeRule.waitUntil(WAIT) { shops.itemLoads > 0 }
        composeRule.waitForIdle()
    }

    private fun addProduct(name: String, price: String, quantity: String, discount: String? = null) {
        // The title of the dialog repeats the text of the button.
        composeRule.onAllNodes(hasText(ADD_PRODUCT) and hasClickAction()).onFirst()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        field(context.getString(R.string.product)).performTextReplacement(name)
        field(context.getString(R.string.price)).performTextReplacement(price)
        field(context.getString(R.string.amount)).performTextReplacement(quantity)
        discount?.let { field(context.getString(R.string.discount)).performTextReplacement(it) }
        composeRule.press(context.getString(R.string.ok))
    }

    private companion object {
        const val ADD_PRODUCT = "Dodaj produkt"
    }
}

private class EditBudgets : BudgetApiHelper {
    val updates = CopyOnWriteArrayList<UpdateBudgetRequest>()

    override suspend fun getBudgetItems(budgetId: Int): Response<List<InvoiceDetails>> =
        Response.success(
            listOf(
                InvoiceDetails(
                    1, "Bread", BigDecimal("2"), BigDecimal("10.00"), BigDecimal("1.00"), BigDecimal("19.00")
                )
            )
        )

    override suspend fun updateBudget(updateBudgetRequest: UpdateBudgetRequest): Response<UpdateBudgetResponse> {
        updates += updateBudgetRequest
        return Response.success(
            UpdateBudgetResponse(
                budgetId = 1,
                category = "Food",
                spent = BigDecimal("20.00"),
                planned = updateBudgetRequest.planned,
                monthPlanned = updateBudgetRequest.planned,
                percentage = 6
            )
        )
    }

    override suspend fun getBudgets(): Response<Budget> = error("Not used by these tests")
    override suspend fun recalculateBudgets(): Response<Budget> = error("Not used by these tests")
}

private class ReceiptShops : ShopApiHelper {
    @Volatile var itemLoads = 0

    override suspend fun getShops(): Response<List<Shop>> = Response.success(listOf(Shop(5, "Lidl")))

    override suspend fun getShopItems(shopId: Int): Response<List<ShopItem>> {
        itemLoads += 1
        return Response.success(listOf(ShopItem(11, "Bread"), ShopItem(12, "Milk")))
    }

    override suspend fun createShop(shopRequest: CreateShopRequest): Response<Shop> =
        error("Not used by these tests")

    override suspend fun createNewShopItem(createShopItemRequest: CreateShopItemRequest): Response<ShopItem> =
        error("Not used by these tests")
}

private class ReceiptInvoices : InvoiceApiHelper {
    val created = CopyOnWriteArrayList<NewInvoiceRequest>()

    override suspend fun createNewInvoice(newInvoiceRequest: NewInvoiceRequest): Response<CreateInvoiceResponse> {
        created += newInvoiceRequest
        return Response.success(
            CreateInvoiceResponse(1, newInvoiceRequest.date, "", newInvoiceRequest.sum, "", 2, 5)
        )
    }

    override suspend fun getInvoiceDetails(invoiceId: Long): Response<List<InvoiceDetails>> =
        error("Not used by these tests")

    override suspend fun updateInvoiceAccount(
        updateInvoiceAccountRequest: UpdateInvoiceAccountRequest
    ): Response<AccountInvoice> = error("Not used by these tests")

    override suspend fun deleteInvoice(invoiceId: Long): Response<Void> = error("Not used by these tests")
}
